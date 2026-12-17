"""The common input to the motor units of the triceps surae in people: the coherence between the
cumulative spike trains of groups of units, their rate and regularity, and the fluctuation of the
force, from the decompositions of Hug et al. (2021), read with ``pyremoto.datasets``.

Running this file measures the people of section 11 of ``MODEL-NOTES.md`` (issue #95) from the
public data, with the readers of issue #142:

    python python/examples/triceps_coherence.py people --hug DIR --out results/triceps-coherence

``DIR`` is the folder where the record ``datasets/hug2021jap.md`` was downloaded (figshare 12126627,
CC BY 4.0): ``IntraCoH.zip`` and the three ``Inter_COH_*.zip`` for the standing heel raise, and the
three ``Raw_S*_to_S*.zip`` for the isometric plantar flexions at 10, 30 and 50% MVC. The zips are
read in place; ``--parts`` chooses which of ``heel-raise``, ``between`` and ``levels`` to measure
(all three by default; ``levels`` needs the 21 GB of the raw zips). It writes ``people.json`` and
prints the summaries that the tables of section 11 quote.

**The measures**, all with ``cumulative_coherence`` of pyremoto (the spikes counted in bins of 1 ms,
Hann windows of 1 s without overlap, 100 draws of the groups, seed 1), the mean coherence from 1 to
5 Hz, from 15 to 30 Hz and from 100 to 250 Hz:

- ``heel-raise``: the trains published for the coherence within a muscle (``IntraCoH.zip``), at the
  rate of the raw files, 2048 Hz, which these files do not carry: two groups of half the units, in
  the first 10 s and over the whole recording; the median rate and the median CV of the intervals
  of the units in the first 10 s (``discharge_statistics``).
- ``between``: the trains of two muscles over the same interval (``Inter_COH_<A>-<B>.zip``): between
  the two muscles and within each, with half the units of the smaller muscle in every group
  (``matched``), and between them with all the units of the smaller one (``min``); the first 10 s
  and the whole recording.
- ``levels``: each contraction of the raw files (three a file, four in one), found where the force
  low-passed at 1 Hz stays above rest plus half its height for 10 s or more (rest: the median of the
  force; height: its 99th percentile minus rest); the 10 s centred on it; the units that discharge
  in each of its ten seconds, half in each group, and, between two muscles, half the units of the
  smaller one; the force through ``steady`` (low-pass of 25 Hz, the regression line removed), its SD
  in % MVC taking the mean of the window above rest as the level named in the file (the force is not
  calibrated). A subject's value is the mean of its contractions; the summary, the median over the
  subjects.

It needs pyremoto with the extra ``datasets`` (SciPy).
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path

import numpy as np

from pyremoto import cumulative_coherence, discharge_statistics, steady
from pyremoto.datasets import load_hug2021

BANDS = {"1-5": (1, 5), "15-30": (15, 30), "100-250": (100, 250)}
DRAWS, SEED = 100, 1
FIRST_MS = 10000.0
LEVELS = (10, 30, 50)
MUSCLES = ("SOL", "GM", "GL")
PAIRS = (("SOL", "GM"), ("SOL", "GL"), ("GM", "GL"))
INTER_PAIRS = ("GM-SOL", "GM-GL", "GL-SOL")  # the zips of Hug et al.: Inter_COH_<A>-<B>.zip
WINDOW_S = 10.0
SPECTRUM_HZ = 60


def bands(c) -> dict:
    return {k: round(c.mean(*b), 4) for k, b in BANDS.items()}


def spectrum(c, top: int = SPECTRUM_HZ) -> list[float]:
    return [round(float(v), 4) for v in c.coherence[:top + 1]]


def coherence(trains, a, b, **kw):
    return cumulative_coherence(trains, a, b, draws=DRAWS, seed=SEED, **kw)


def subject_number(rec) -> int:
    return int(rec.subject[1:])


# ---------------------------------------------------------------------------- the heel raise


def heel_raise(folder: Path) -> list[dict]:
    out = []
    for rec in load_hug2021(folder, part="coherence"):
        trains = rec.spikes.trains
        duration = rec.info["samples"] / rec.rate_hz * 1000.0
        whole = coherence(trains, 0, duration)
        first = coherence(trains, 0, FIRST_MS)
        isi = np.concatenate([np.diff(t) for t in trains if t.size > 1])
        regularity = discharge_statistics(trains, 0, FIRST_MS).summary()
        out.append({"muscle": rec.muscle, "subject": subject_number(rec), "units": len(trains),
                    "isi_cv_median_10s": round(regularity["isi_cv_median"], 4),
                    "units_per_group": whole.units, "duration_s": round(duration / 1000, 2),
                    "median_rate_hz": round(1000.0 / float(np.median(isi)), 2),
                    "plateau": {"segments": whole.segments, **bands(whole)},
                    "first_10s": {"segments": first.segments, **bands(first)},
                    "spectrum_10s": spectrum(first)})
    return sorted(out, key=lambda r: (MUSCLES.index(r["muscle"]), r["subject"]))


def between(folder: Path) -> list[dict]:
    by_case: dict[tuple[str, int], dict] = {}
    for rec in load_hug2021(folder, part="pairs"):
        pair = rec.info["zip"].removeprefix("Inter_COH_").removesuffix(".zip")
        by_case.setdefault((pair, subject_number(rec)), {})[rec.muscle] = rec
    out = []
    for pair in INTER_PAIRS:
        a_name, b_name = pair.split("-")
        for subject in sorted(s for p, s in by_case if p == pair):
            recs = by_case[(pair, subject)]
            A, B = recs[a_name].spikes.trains, recs[b_name].spikes.trains
            duration = recs[a_name].info["samples"] / recs[a_name].rate_hz * 1000.0
            case = {"pair": pair, "subject": subject, "units": [len(A), len(B)], "duration_s": round(duration / 1000, 2)}
            n = min(len(A), len(B)) // 2
            for label, end in (("first_10s", FIRST_MS), ("whole", duration)):
                c = coherence(A, 0, end, other=B)
                part = {"segments": c.segments, "min": {"units_per_group": c.units, **bands(c)}}
                if n >= 1:
                    part["matched"] = {"units_per_group": n,
                                       "between": bands(coherence(A, 0, end, other=B, units=n)),
                                       "within_" + a_name: bands(coherence(A, 0, end, units=n)),
                                       "within_" + b_name: bands(coherence(B, 0, end, units=n))}
                case[label] = part
            out.append(case)
    return out


# ---------------------------------------------------------------------------- the levels of force


def contractions(force: np.ndarray, rate_hz: float) -> tuple[list[tuple[float, float]], float]:
    """(start, end) in s of each contraction, and the rest of the force (see the module)."""
    from scipy import signal
    b, a = signal.butter(4, 1.0 / (rate_hz / 2.0))
    f = signal.filtfilt(b, a, force)
    rest = float(np.median(f))
    height = float(np.percentile(f, 99)) - rest
    edges = np.flatnonzero(np.diff(np.r_[0, (f > rest + height / 2).astype(int), 0]))
    found = [(s / rate_hz, e / rate_hz) for s, e in zip(edges[::2], edges[1::2]) if (e - s) / rate_hz >= WINDOW_S]
    return found, rest


def continuous(trains, a_ms: float, b_ms: float) -> list[np.ndarray]:
    """The trains, cut to the window, of the units with a discharge in each second of it."""
    out = []
    for t in trains:
        t = t[(t >= a_ms) & (t < b_ms)]
        if t.size and np.all(np.bincount(((t - a_ms) // 1000).astype(int), minlength=int(WINDOW_S)) > 0):
            out.append(t)
    return out


def levels(folder: Path) -> tuple[list[dict], list[float]]:
    by_level: dict[tuple[int, int], dict] = {}
    rates = set()
    for rec in load_hug2021(folder, part="raw", conditions=[f"{v}% MVC" for v in LEVELS]):
        by_level.setdefault((subject_number(rec), int(rec.condition.split("%")[0])), {})[rec.muscle] = rec
        rates.add(rec.rate_hz)
    records = []
    for (subject, level), recs in sorted(by_level.items()):
        forces = [r.series["force"].values for r in recs.values()]
        if any(not np.array_equal(f, forces[0]) for f in forces[1:]):
            raise SystemExit(f"S{subject} at {level}%: the force differs between the muscles")
        first = next(iter(recs.values()))
        force, times, rate = forces[0], first.series["force"].times_ms, first.rate_hz
        found, rest = contractions(force, rate)
        for k, (s, e) in enumerate(found, start=1):
            a = ((s + e) / 2 - WINDOW_S / 2) * 1000.0
            b = a + WINDOW_S * 1000.0
            fl = steady((times, force), a, b)
            rec = {"subject": subject, "level": level, "contraction": k,
                   "window_s": [round(a / 1000, 3), round(b / 1000, 3)],
                   "force_sd_pct_mvc": round(fl.sd / (fl.mean - rest) * level, 4), "muscles": {}, "between": {}}
            kept = {m: continuous(r.spikes.trains, a, b) for m, r in recs.items()}
            for muscle, trains in kept.items():
                part = {"units_in_file": len(recs[muscle].spikes.trains), "units": len(trains)}
                if len(trains) >= 1:
                    st = discharge_statistics(trains, a, b).summary()
                    part.update(median_rate_hz=round(st["rate_hz_median"], 3), isi_cv_median=round(st["isi_cv_median"], 4))
                if len(trains) >= 2:
                    c = coherence(trains, a, b)
                    part.update(units_per_group=c.units, **bands(c), spectrum_0_60=spectrum(c))
                rec["muscles"][muscle] = part
            for x, y in PAIRS:
                if x in kept and y in kept:
                    n = min(len(kept[x]), len(kept[y])) // 2
                    if n >= 1:
                        rec["between"][f"{x}-{y}"] = {
                            "units_per_group": n,
                            "between": bands(coherence(kept[x], a, b, other=kept[y], units=n)),
                            "within_" + x: bands(coherence(kept[x], a, b, units=n)),
                            "within_" + y: bands(coherence(kept[y], a, b, units=n))}
            records.append(rec)
    return records, sorted(rates)


def per_subject(records, level, get) -> dict[int, float]:
    out: dict[int, list] = {}
    for r in records:
        if r["level"] == level and (v := get(r)) is not None:
            out.setdefault(r["subject"], []).append(v)
    return {s: float(np.mean(v)) for s, v in out.items()}


def median_spectrum(records, level, m):
    out: dict[int, list] = {}
    for r in records:
        s = r["muscles"].get(m, {}).get("spectrum_0_60") if r["level"] == level else None
        if s is not None:
            out.setdefault(r["subject"], []).append(s)
    if not out:
        return None
    return [round(float(v), 4) for v in np.median([np.mean(v, axis=0) for v in out.values()], axis=0)]


def levels_summary(records) -> dict:
    out = {}
    for level in LEVELS:
        lv = {"muscles": {}, "between": {}}
        for m in MUSCLES:
            n = per_subject(records, level, lambda r: r["muscles"].get(m, {}).get("units_per_group"))
            c = per_subject(records, level, lambda r: r["muscles"].get(m, {}).get("1-5"))
            rate = per_subject(records, level, lambda r: r["muscles"].get(m, {}).get("median_rate_hz"))
            cv = per_subject(records, level, lambda r: r["muscles"].get(m, {}).get("isi_cv_median"))
            lv["muscles"][m] = {
                "subjects": len(c),
                "contractions": sum(1 for r in records if r["level"] == level and "1-5" in r["muscles"].get(m, {})),
                "units_per_group_median": int(np.median(list(n.values()))) if n else None,
                "units_per_group_range": [int(min(n.values())), int(max(n.values()))] if n else None,
                "coherence_1_5_median": round(float(np.median(list(c.values()))), 4) if c else None,
                "coherence_1_5_quartiles": [round(float(q), 4) for q in np.percentile(list(c.values()), [25, 75])] if c else None,
                "median_rate_hz": round(float(np.median(list(rate.values()))), 2) if rate else None,
                "isi_cv_median": round(float(np.median(list(cv.values()))), 4) if cv else None,
                "spectrum_0_60_median": median_spectrum(records, level, m)}
        for x, y in PAIRS:
            key = f"{x}-{y}"
            n = per_subject(records, level, lambda r: r["between"].get(key, {}).get("units_per_group"))
            got = {}
            for part in ("between", "within_" + x, "within_" + y):
                v = per_subject(records, level, lambda r: r["between"].get(key, {}).get(part, {}).get("1-5"))
                got[part] = round(float(np.median(list(v.values()))), 4) if v else None
            lv["between"][key] = {"subjects": len(n),
                                  "units_per_group_median": int(np.median(list(n.values()))) if n else None,
                                  "coherence_1_5_median": got}
        f = per_subject(records, level, lambda r: r["force_sd_pct_mvc"])
        lv["force_sd_pct_mvc_median"] = round(float(np.median(list(f.values()))), 4) if f else None
        lv["force_sd_pct_mvc_quartiles"] = [round(float(q), 4) for q in np.percentile(list(f.values()), [25, 75])] if f else None
        lv["force_subjects"] = len(f)
        out[str(level)] = lv
    return out


# ---------------------------------------------------------------------------- what section 11 quotes


def _median_range(values) -> str:
    v = [x for x in values if x is not None]
    return f"{np.median(v):.2f} ({min(v):.2f}-{max(v):.2f})" if v else "-"


def report(data: dict) -> list[str]:
    lines = []
    if "heel_raise" in data:
        lines.append("Heel raise, within a muscle (first 10 s; whole recording), 1-5 Hz:")
        for m in MUSCLES:
            rows = [r for r in data["heel_raise"] if r["muscle"] == m]
            n = [r["units_per_group"] for r in rows]
            lines.append(f"  {m}: {len(rows)} subjects, {int(np.median(n))} ({min(n)}-{max(n)}) units per group, "
                         f"{_median_range([r['first_10s']['1-5'] for r in rows])}; "
                         f"{np.median([r['plateau']['1-5'] for r in rows]):.2f}; ISI CV "
                         f"{np.median([r['isi_cv_median_10s'] for r in rows]):.2f}; rate "
                         f"{np.median([r['median_rate_hz'] for r in rows]):.1f} spikes/s")
    if "between" in data:
        lines.append("Heel raise, between two muscles (first 10 s, half the units of the smaller one), 1-5 Hz:")
        below = cases = 0
        for pair in INTER_PAIRS:
            rows = [r for r in data["between"] if r["pair"] == pair and "matched" in r["first_10s"]]
            a, b = pair.split("-")
            m = [r["first_10s"]["matched"] for r in rows]
            lines.append(f"  {pair}: {len(rows)} cases, {int(np.median([x['units_per_group'] for x in m]))} per group, "
                         f"between {_median_range([x['between']['1-5'] for x in m])}, within "
                         f"{np.median([x['within_' + a]['1-5'] for x in m]):.2f} / {np.median([x['within_' + b]['1-5'] for x in m]):.2f}")
            for x in m:
                cases += 1
                below += x["between"]["1-5"] < min(x["within_" + a]["1-5"], x["within_" + b]["1-5"])
        lines.append(f"  between below both within: {below} of {cases} cases")
    if "levels_summary" in data:
        lines.append("Isometric plantar flexion (10 s on each plateau), medians over subjects:")
        for level, lv in data["levels_summary"].items():
            q = lv["force_sd_pct_mvc_quartiles"]
            parts = [f"{level}%: force SD {lv['force_sd_pct_mvc_median']:.2f} [{q[0]:.2f}, {q[1]:.2f}] % MVC ({lv['force_subjects']} subjects)"]
            for m, v in lv["muscles"].items():
                if v["coherence_1_5_median"] is not None:
                    parts.append(f"{m} {v['coherence_1_5_median']:.2f} ({v['units_per_group_median']}), "
                                 f"{v['subjects']} subjects, {v['median_rate_hz']:.1f} spikes/s, ISI CV {v['isi_cv_median']:.2f}")
            lines.append("  " + "; ".join(parts))
            for key, v in lv["between"].items():
                c = v["coherence_1_5_median"]
                if c["between"] is not None:
                    lines.append(f"    {key}: between {c['between']:.2f} ({v['units_per_group_median']} per group, "
                                 f"{v['subjects']} subjects)")
            below = total = 0
            for r in data["levels"]:
                if str(r["level"]) != level:
                    continue
                for key, v in r["between"].items():
                    x, y = key.split("-")
                    total += 1
                    below += v["between"]["1-5"] < min(v["within_" + x]["1-5"], v["within_" + y]["1-5"])
            lines.append(f"    between below both within: {below} of {total} contractions")
    return lines


def people(args) -> None:
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    folder = Path(args.hug)
    parts = args.parts.split(",")
    data = {"source": "Hug et al. (2021), figshare 12126627, CC BY 4.0 (datasets/hug2021jap.md)",
            "conditions": {"rate_hz_assumed_heel_raise": 2048.0, "draws": DRAWS, "seed": SEED,
                           "window": "1 s, Hann, no overlap", "bin_ms": 1.0, "bands_hz": BANDS,
                           "first_ms": FIRST_MS, "levels_window_s": WINDOW_S}}
    if "heel-raise" in parts:
        data["heel_raise"] = heel_raise(folder)
    if "between" in parts:
        data["between"] = between(folder)
    if "levels" in parts:
        data["levels"], data["conditions"]["rate_hz_read_levels"] = levels(folder)
        data["levels_summary"] = levels_summary(data["levels"])
    (out / "people.json").write_text(json.dumps(data, indent=1), encoding="utf-8")
    print("\n".join(report(data)))
    print("written", out / "people.json")


def main(argv=None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    sub = p.add_subparsers(dest="command", required=True)
    q = sub.add_parser("people", help="measure the people from the public data")
    q.add_argument("--hug", required=True, help="the folder of datasets/hug2021jap.md")
    q.add_argument("--out", required=True)
    q.add_argument("--parts", default="heel-raise,between,levels")
    args = p.parse_args(argv)
    people(args)


if __name__ == "__main__":
    main()
