"""Hug, Del Vecchio, Avrillon, Farina and Tucker (2021, J Appl Physiol 130:342; figshare 12126627,
CC BY 4.0; ``datasets/hug2021jap.md``): the motor units of the soleus and the two gastrocnemii.

Two parts of the record are read:

- ``"raw"``: the three ``Raw_S*_to_S*.zip``, the outputs of the DEMUSE decomposition, one file per
  subject, condition and muscle: the isometric plantarflexion at 10, 30 and 50% MVC (three
  trapezoidal contractions a file) and the standing heel raise with the toes neutral or in
  (``ToeNeutral``, ``ToeIn``). The discharges (``MUPulses``, in samples counted from 1) at the rate
  of the file (``fsamp``), the pulse-to-noise ratio of each unit (``PNR``, dB) and the force
  (``ref_signal``), **not calibrated**: counts with an offset, the same array in the files of the
  muscles of one subject and level. The lateral gastrocnemius at 10% MVC of S1 is named ``GLl``;
  it is read as ``GL``.
- ``"coherence"``: ``IntraCoH.zip``, the trains the article used for the coherence within a
  muscle, of the standing heel raise (``ToeNeutral``): ``firings_new``, one row of 0 and 1 per unit
  and one column per sample. **These files do not carry their rate**: 2048 Hz, the rate of every
  raw file, is assumed (``info["rate_assumed"]``).
- ``"pairs"``: the three ``Inter_COH_<A>-<B>.zip``, the trains of two muscles over the same interval
  of the heel raise, for the coherence between them; the same layout and the same assumption.
"""

from __future__ import annotations

import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetFolder, load_mat
from .recording import Recording, series, spike_output

__all__ = ["load_hug2021", "RATE_ASSUMED_HZ"]

KEY = "hug2021jap"
#: The rate of the raw files, assumed for the files of the coherence, which do not carry it.
RATE_ASSUMED_HZ = 2048.0

RAW_ZIPS = {"Raw_S1_to_S6.zip": range(1, 7), "Raw_S7_to_S12.zip": range(7, 13), "Raw_S13_to_S18.zip": range(13, 19)}
PAIR_ZIPS = ("Inter_COH_GM-SOL.zip", "Inter_COH_GM-GL.zip", "Inter_COH_GL-SOL.zip")
MUSCLES = ("SOL", "GM", "GL")

_RAW = re.compile(r"^(?:.*/)?S(\d+)/[^/]+_(10|30|50|ToeNeutral|ToeIn)_(SOL|GM|GLl|GL)\.mat$", re.IGNORECASE)
_COH = re.compile(r"^(?:.*/)?S(\d+)_(SOL|GM|GL)_[^/]*\.mat$", re.IGNORECASE)


def _condition(token: str) -> str:
    low = token.lower()
    if low in ("10", "30", "50"):
        return f"{low}% MVC"
    return "ToeNeutral" if low == "toeneutral" else "ToeIn"


def _muscle(token: str) -> str:
    up = token.upper()
    return "GL" if up == "GLL" else up


def _units(mu) -> list[np.ndarray]:
    """The units of a ``MUPulses`` read with ``squeeze_me``: a cell of several becomes an array of
    objects, and that of a single unit the array of its samples, which is one unit, not several."""
    if isinstance(mu, np.ndarray) and mu.dtype == object:
        return [np.asarray(u, dtype=float).ravel() for u in mu.ravel()]
    return [np.asarray(mu, dtype=float).ravel()]


def _wanted(value, allowed) -> bool:
    return allowed is None or value in allowed


def load_hug2021(folder, *, part: str = "raw", subjects: Iterable[int] | None = None,
                 muscles: Iterable[str] | None = None, conditions: Iterable[str] | None = None,
                 check: str = "hash") -> Iterator[Recording]:
    """The recordings of Hug et al. (2021) in ``folder``, one at a time.

    ``part`` is ``"raw"``, ``"coherence"`` or ``"pairs"`` (see the module). ``subjects`` (numbers),
    ``muscles`` (``"SOL"``, ``"GM"``, ``"GL"``) and ``conditions`` (``"10% MVC"``, ``"30% MVC"``,
    ``"50% MVC"``, ``"ToeNeutral"``, ``"ToeIn"``) choose the recordings; the zips that hold them are
    checked against the record first, and a missing or changed one is named in the error.
    """
    subjects = None if subjects is None else {int(s) for s in subjects}
    muscles = None if muscles is None else {m.upper() for m in muscles}
    conditions = None if conditions is None else set(conditions)
    d = DatasetFolder(KEY, folder, check=check)
    try:
        if part == "raw":
            zips = [z for z, rng in RAW_ZIPS.items() if subjects is None or subjects & set(rng)]
            d.require(zips)
            yield from _raw(d, zips, subjects, muscles, conditions)
        elif part in ("coherence", "pairs"):
            zips = ["IntraCoH.zip"] if part == "coherence" else list(PAIR_ZIPS)
            d.require(zips)
            if conditions is not None and "ToeNeutral" not in conditions:
                return
            yield from _coherence(d, zips, subjects, muscles)
        else:
            raise ValueError(f"part must be 'raw', 'coherence' or 'pairs', not {part!r}")
    finally:
        d.close()


def _raw(d: DatasetFolder, zips, subjects, muscles, conditions) -> Iterator[Recording]:
    for z in zips:
        for member in sorted(d.members(z)):
            m = _RAW.match(member)
            if not m:
                continue
            subject, condition, muscle = int(m.group(1)), _condition(m.group(2)), _muscle(m.group(3))
            if not (_wanted(subject, subjects) and _wanted(muscle, muscles) and _wanted(condition, conditions)):
                continue
            mat = load_mat(d.read_member(z, member),
                           variable_names=["MUPulses", "fsamp", "ref_signal", "PNR", "startSIGInt", "stopSIGInt"],
                           squeeze_me=True)
            rate = float(mat["fsamp"])
            trains = [(u - 1.0) * 1000.0 / rate for u in _units(mat["MUPulses"])]
            force = np.asarray(mat["ref_signal"], dtype=float).ravel()
            pnr = np.atleast_1d(np.asarray(mat.get("PNR", []), dtype=float)).ravel()
            yield Recording(
                dataset=KEY, source=f"{z}:{member}", subject=f"S{subject}", muscle=muscle, condition=condition,
                rate_hz=rate,
                spikes=spike_output(KEY, muscle, trains, label=f"{muscle} units, S{subject}, {condition}"),
                series={"force": series(KEY, "force", force, rate_hz=rate, unit="counts", nucleus=muscle,
                                        quantity="force", label="force, not calibrated")},
                info={"rate_assumed": False, "force_calibrated": False, "pnr_db": pnr,
                      "decomposed_s": (float(mat["startSIGInt"]), float(mat["stopSIGInt"]))
                      if "startSIGInt" in mat and "stopSIGInt" in mat else None})


def _coherence(d: DatasetFolder, zips, subjects, muscles) -> Iterator[Recording]:
    for z in zips:
        for member in sorted(d.members(z)):
            name = member.rsplit("/", 1)[-1]
            m = _COH.match(name)
            if not m:
                continue
            subject, muscle = int(m.group(1)), _muscle(m.group(2))
            if not (_wanted(subject, subjects) and _wanted(muscle, muscles)):
                continue
            mat = load_mat(d.read_member(z, member))
            firings = next((mat[k] for k in mat if k.lower().startswith("firings")), None)
            if firings is None:
                continue
            firings = np.atleast_2d(np.asarray(firings))
            rate = RATE_ASSUMED_HZ
            trains = [np.flatnonzero(row) * 1000.0 / rate for row in firings]
            ref = next((mat[k] for k in mat if k.lower().startswith("ref_signal")), None)
            out = {}
            if ref is not None:
                out["force"] = series(KEY, "force", np.asarray(ref, dtype=float).ravel(), rate_hz=rate,
                                      unit="counts", nucleus=muscle, quantity="force", label="force, not calibrated")
            yield Recording(
                dataset=KEY, source=f"{z}:{member}", subject=f"S{subject}", muscle=muscle, condition="ToeNeutral",
                rate_hz=rate,
                spikes=spike_output(KEY, muscle, trains, label=f"{muscle} units, S{subject}, heel raise"),
                series=out,
                info={"rate_assumed": True, "force_calibrated": False, "samples": int(firings.shape[1]),
                      "zip": z})
