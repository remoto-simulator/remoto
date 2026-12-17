"""The regularity of pyramidal tract neurons of the monkey while the limb is held still (issue #101).

The descending command of ReMoto is a gamma process whose order sets how regular each axon fires.
No open recording measures that order in the human leg; the nearest are the pyramidal tract neurons
(PTNs) of the primary motor cortex of two macaques of Turner, Pasquereau and DeLong (DANDI:001636,
CC BY 4.0), identified by antidromic stimulation of the cerebral peduncle, recorded during a
step-tracking task of the wrist (monkey L) or the elbow (monkey V), before and after MPTP. This file
measures, in each PTN, the intervals between its spikes while the monkey holds the joint still in
the centre target, and gives the equivalent gamma order:

    python python/examples/pyramidal_tract_isi.py --dandi DIR --lindi DIR --out FOLDER

``--dandi`` is the folder of the dandiset as DANDI lays it out (``sub-Leu/``, ``sub-Venus/``);
``--lindi`` holds the LINDI index of each file, ``<asset_id>.lindi.json``, from
``https://lindi.neurosift.org/dandi/dandisets/001636/assets/<asset_id>/nwb.lindi.json``. The index
keeps the attributes and the small datasets of the NWB file and, for the large ones, their offset
and size in it, so the file is read with numpy and zlib alone, without h5py; the few datasets that
the index compresses with blosc (LZ4) are decoded here. ``FOLDER/ptn.json`` gets one record per
unit and ``FOLDER/ptn.md`` the table.

**The window.** In every trial the monkey brings the cursor to the centre target and holds it until
the lateral target appears (the go cue, ``lateral_target_appearance_time``). The window runs from
0.25 s after the last moment the joint moved faster than 10 °/s (or after the centre target
appeared, if it did not move) to the go cue, and counts if it lasts at least 1 s; in monkey V a
trial with a torque perturbation inside the window is left out. The files give no sustained load
in that hold: the torque of the motor is NaN in every file of monkey L before MPTP.

**The measures**, of the intervals with both spikes in one window, pooled over the windows of a
unit (at least 100 intervals): the rate (spikes over the time of the windows), the CV of the
intervals and the local variation LV (Shinomoto et al., 2003), the mean of 3((I_i − I_{i+1}) /
(I_i + I_{i+1}))² over consecutive intervals. A gamma process of order k has CV = 1/√k and LV =
3/(2k + 1), so k = 1/CV² and k = (3/LV − 1)/2. The CV also takes the changes of the rate between
trials and within a window; the LV compares only neighbouring intervals and hardly does. The spike
times have a resolution of 1 ms.
"""
from __future__ import annotations

import argparse
import base64
import itertools
import json
import math
import struct
import zlib
from pathlib import Path

import numpy as np

STILL_DEG_S = 10.0
SETTLE_S = 0.25
MIN_WINDOW_S = 1.0
MIN_ISIS = 100


# ---------------------------------------------------------------------------- LINDI


def lz4_block(src: bytes, size: int) -> bytes:
    """Decompress one LZ4 block (the format blosc uses)."""
    out = bytearray()
    i, n = 0, len(src)
    while i < n:
        tok = src[i]
        i += 1
        lit = tok >> 4
        if lit == 15:
            while True:
                b = src[i]
                i += 1
                lit += b
                if b != 255:
                    break
        out += src[i:i + lit]
        i += lit
        if i >= n:
            break
        off = src[i] | (src[i + 1] << 8)
        i += 2
        ml = tok & 15
        if ml == 15:
            while True:
                b = src[i]
                i += 1
                ml += b
                if b != 255:
                    break
        start = len(out) - off
        for k in range(ml + 4):
            out.append(out[start + k])
    if len(out) != size:
        raise ValueError(f"lz4: {len(out)} bytes, expected {size}")
    return bytes(out)


def unshuffle(buf: bytes, size: int) -> bytes:
    if size <= 1:
        return buf
    n = len(buf) // size
    a = np.frombuffer(buf[:n * size], dtype=np.uint8).reshape(size, n).T.reshape(-1)
    return a.tobytes() + buf[n * size:]


def blosc(src: bytes) -> bytes:
    """Decompress a blosc 1 buffer compressed with LZ4 and byte shuffle, the only kind in the indexes."""
    flags, size = src[2], src[3]
    nbytes, blocksize = struct.unpack("<II", src[4:12])
    if flags & 0x02:
        return src[16:16 + nbytes]
    if flags >> 5 != 1 or flags & 0x04:
        raise ValueError(f"blosc flags {flags:#x}: only LZ4 with byte shuffle is read")
    nblocks = -(-nbytes // blocksize)
    starts = struct.unpack(f"<{nblocks}i", src[16:16 + 4 * nblocks])
    out = bytearray()
    for b in range(nblocks):
        bsize = blocksize if b < nblocks - 1 or nbytes % blocksize == 0 else nbytes % blocksize
        nsplits = size if not flags & 0x10 and bsize == blocksize else 1
        p, block = starts[b], bytearray()
        for _ in range(nsplits):
            cs = struct.unpack("<i", src[p:p + 4])[0]
            chunk = src[p + 4:p + 4 + cs]
            p += 4 + cs
            block += chunk if cs == bsize // nsplits else lz4_block(chunk, bsize // nsplits)
        out += unshuffle(bytes(block), size) if flags & 0x01 else block
    return bytes(out)


class Nwb:
    """The datasets of an NWB file through its LINDI index."""

    def __init__(self, index: Path, nwb: Path):
        self.refs = json.loads(index.read_text(encoding="utf-8"))["refs"]
        self.nwb = nwb

    def _json(self, key: str) -> dict:
        v = self.refs.get(key, {})
        return json.loads(v) if isinstance(v, str) else v

    def has(self, key: str) -> bool:
        return f"{key}/.zarray" in self.refs

    def attrs(self, key: str) -> dict:
        return self._json(f"{key}/.zattrs")

    def _raw(self, ref) -> bytes:
        if isinstance(ref, list):
            with open(self.nwb, "rb") as f:
                f.seek(ref[1])
                return f.read(ref[2])
        return base64.b64decode(ref[7:]) if ref.startswith("base64:") else ref.encode("latin-1")

    def read(self, key: str):
        z = self._json(f"{key}/.zarray")
        shape, chunks, dtype = z["shape"], z["chunks"], z["dtype"]
        grid = [range(-(-s // c)) for s, c in zip(shape, chunks)]
        values, full = [], None if dtype == "|O" else np.zeros(shape, dtype=np.dtype(dtype))
        for idx in itertools.product(*grid):
            ref = self.refs.get(f"{key}/{'.'.join(map(str, idx)) or '0'}")
            if ref is None:
                continue
            raw = self._raw(ref)
            comp = z.get("compressor")
            if comp:
                raw = blosc(raw) if comp["id"] == "blosc" else zlib.decompress(raw)
            for f in reversed(z.get("filters") or []):
                if f["id"] == "zlib":
                    raw = zlib.decompress(raw)
                elif f["id"] == "shuffle":
                    raw = unshuffle(raw, f["elementsize"])
                elif f["id"] == "json2":
                    raw = json.loads(raw.decode("utf-8"))[:-2]
                else:
                    raise ValueError(f"filter {f['id']}")
            if full is None:
                values.extend(raw)
                continue
            a = np.frombuffer(raw, dtype=full.dtype)[:math.prod(chunks)].reshape(chunks)
            sl = tuple(slice(i * c, min((i + 1) * c, s)) for i, c, s in zip(idx, chunks, shape))
            full[sl] = a[tuple(slice(0, x.stop - x.start) for x in sl)]
        if full is None:
            return values[:math.prod(shape)]
        return [str(x) for x in full.reshape(-1)] if full.dtype.kind == "U" else full

    def ragged(self, key: str) -> list[np.ndarray]:
        data, index = self.read(key), np.asarray(self.read(f"{key}_index"), dtype=np.int64)
        return [data[a:b] for a, b in zip(np.r_[0, index[:-1]], index)]


# ---------------------------------------------------------------------------- the measures


def hold_windows(nwb: Nwb) -> list[tuple[float, float]]:
    """The windows in which the joint is held still in the centre target before the go cue (none in a
    file without the velocity of the joint or the trials)."""
    vel = next((k[:-len("/.zattrs")] for k in nwb.refs if k.endswith("Velocity/.zattrs")), None)
    if vel is None or not nwb.has("intervals/trials/lateral_target_appearance_time"):
        return []
    v, tv = np.abs(nwb.read(f"{vel}/data")), nwb.read(f"{vel}/timestamps")
    trials = "intervals/trials"
    centre = nwb.read(f"{trials}/center_target_appearance_time")
    go = nwb.read(f"{trials}/lateral_target_appearance_time")
    perturb = nwb.read(f"{trials}/torque_perturbation_onset_time") \
        if nwb.has(f"{trials}/torque_perturbation_onset_time") else np.full(len(go), np.nan)
    out = []
    for c, g, p in zip(centre, go, perturb):
        if not (np.isfinite(c) and np.isfinite(g)) or g <= c:
            continue
        k = (tv >= c) & (tv < g)
        moving = tv[k][v[k] > STILL_DEG_S]
        start = (moving.max() if moving.size else c) + SETTLE_S
        if g - start < MIN_WINDOW_S or (np.isfinite(p) and start <= p < g):
            continue
        out.append((float(start), float(g)))
    return out


def isi_measures(spikes: np.ndarray, windows: list[tuple[float, float]]) -> dict:
    isis, lv_terms, time, count = [], [], 0.0, 0
    for a, b in windows:
        s = spikes[(spikes >= a) & (spikes < b)]
        time += b - a
        count += s.size
        i = np.diff(s)
        i = i[i > 0]
        isis.extend(i)
        if i.size >= 2:
            lv_terms.extend(3 * ((i[:-1] - i[1:]) / (i[:-1] + i[1:])) ** 2)
    isis = np.asarray(isis)
    out = {"windows": len(windows), "time_s": round(time, 3), "isis": int(isis.size)}
    if isis.size < MIN_ISIS:
        return out
    cv, lv = float(np.std(isis) / np.mean(isis)), float(np.mean(lv_terms))
    out.update(rate=round(count / time, 2), cv=round(cv, 4),
               lv=round(lv, 4), order_cv=round(1 / cv ** 2, 3), order_lv=round((3 / lv - 1) / 2, 3))
    return out


def measure(dandi: Path, lindi: Path) -> list[dict]:
    records = []
    for index in sorted(lindi.glob("*.lindi.json")):
        meta = json.loads(index.read_text(encoding="utf-8"))["generationMetadata"]
        path = dandi / meta["assetPath"]
        if not path.exists():
            continue
        nwb = Nwb(index, path)
        types, post = nwb.read("units/neuron_projection_type"), nwb.read("units/is_post_mptp")
        names = nwb.read("units/unit_name")
        spikes = nwb.ragged("units/spike_times")
        if not any(t.startswith("pyramidal_tract") for t in types):
            continue
        windows = hold_windows(nwb)
        for t, p, n, s in zip(types, post, names, spikes):
            if t.startswith("pyramidal_tract"):
                records.append({"asset": meta["assetPath"], "unit": n, "type": t,
                                "monkey": meta["assetPath"].split("/")[0][4:], "post_mptp": bool(p),
                                **isi_measures(np.asarray(s, dtype=float), windows)})
    return records


# ---------------------------------------------------------------------------- the table


def span(values, digits: int = 2) -> str:
    v = np.asarray([x for x in values if x is not None and np.isfinite(x)], dtype=float)
    if not v.size:
        return "—"
    q1, med, q3 = np.percentile(v, [25, 50, 75])
    return f"{med:.{digits}f} [{q1:.{digits}f}–{q3:.{digits}f}; {v.min():.{digits}f}–{v.max():.{digits}f}]"


def report(records: list[dict]) -> str:
    lines = ["| monkey (joint) | MPTP | PTNs measured / recorded | rate (spikes/s) | CV | order from the CV "
             "| LV | order from the LV |", "|---|---|---|---|---|---|---|---|"]
    groups = [("Leu", "wrist"), ("Venus", "elbow"), (None, "both")]
    for post in (False, True):
        for monkey, joint in groups:
            rs = [r for r in records if r["post_mptp"] == post and (monkey is None or r["monkey"] == monkey)]
            ok = [r for r in rs if "cv" in r]
            lines.append(f"| {monkey or 'both'} ({joint}) | {'after' if post else 'before'} | {len(ok)} / {len(rs)} | "
                         f"{span([r['rate'] for r in ok], 1)} | {span([r['cv'] for r in ok])} | "
                         f"{span([r['order_cv'] for r in ok], 1)} | {span([r['lv'] for r in ok])} | "
                         f"{span([r['order_lv'] for r in ok], 1)} |")
    lines.append("")
    lines.append("Median [interquartile range; range] across the PTNs; a PTN counts with at least "
                 f"{MIN_ISIS} intervals in its windows.")
    return "\n".join(lines) + "\n"


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--dandi", type=Path, required=True)
    ap.add_argument("--lindi", type=Path, required=True)
    ap.add_argument("--out", type=Path, required=True)
    a = ap.parse_args()
    a.out.mkdir(parents=True, exist_ok=True)
    records = measure(a.dandi, a.lindi)
    (a.out / "ptn.json").write_text(json.dumps(records, indent=1), encoding="utf-8")
    (a.out / "ptn.md").write_text(report(records), encoding="utf-8")
    print(report(records))


if __name__ == "__main__":
    main()
