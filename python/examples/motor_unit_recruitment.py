"""Recruitment thresholds and rate coding of motor units in a trapezoidal contraction, in people,
from the public decompositions read with ``pyremoto.datasets`` (issues #94 and #142).

Running this file measures the people of section 15 of ``MODEL-NOTES.md`` and of the rows of its
validity matrix that come from it (the recruitment threshold in a trapezoidal contraction; the rate
at recruitment, the rate–force slope and the plateau rate at the people's thresholds):

    python python/examples/motor_unit_recruitment.py people --out results/recruitment \\
        --caillet DIR --avrillon DIR --hug DIR

Each ``DIR`` is the folder where a record of ``datasets/`` was downloaded, as its source lays it out
(the zips are read in place); a dataset whose folder is not given is left out. It writes
``people.json``, with the condition of every number, and prints the numbers that the matrix quotes.

**The people.**

- Caillet et al. (2023; figshare 22149287, CC BY 4.0; ``datasets/caillet2023.md``): the tibialis
  anterior of 6 subjects at 30% MVC and of 4 at 50% MVC, the files of ``Final_datasets_4_64`` (the
  four grids merged), read by ``load_caillet2023``. The force is not calibrated.
- Avrillon et al. (2024; figshare 24640944, CC BY 4.0; ``datasets/avrillon2024.md``): the tibialis
  anterior of subject S1 from 10 to 80% MVC, read by ``load_avrillon2024``, the units found by two
  grids once. The force and the target are in % MVC.
- Hug et al. (2021, J Appl Physiol; figshare 12126627, CC BY 4.0; ``datasets/hug2021jap.md``): the
  soleus and the medial and lateral gastrocnemius of S1 to S6 at 10, 30 and 50% MVC, the raw files
  of ``Raw_S1_to_S6.zip``, read by ``load_hug2021``. Each file has three contractions (four in one),
  and each contraction is a record here: the force low-passed at 1 Hz above its 5th percentile plus
  half the way to its 99th marks the contractions (3 s or longer above), and a record goes from
  halfway between the previous contraction and this one to halfway between this one and the next
  (from the start, or to the end, of the file at the ends), with the units that discharge in it.
  The force is not calibrated.

**The measures**, those of ``recruitment`` of pyremoto, which reads a run in the same way:

- the phases of the trapezoid: from the target with ``trapezoid_phases`` (2% and 98% of its
  largest value) where the file has it (Avrillon et al.); otherwise from the force, as the
  trapezoid fitted by least squares to the force low-passed at 1 Hz less its median over the first
  second, sampled every 10 ms: its four corners start from ``trapezoid_phases`` at 5% and 80% of the
  largest value and are moved one at a time, by steps of 50 ms up to 3 s either way, four times
  over; its level is the mean of the force between the second and the third corner, and it is zero
  outside them;
- a force that is not calibrated is first turned the right way up (where, low-passed at 1 Hz, it
  goes further below the median of its first second than above it, from its 1st to its 99th
  percentile, its sign is inverted), then put in % MVC as the level of the file name times the
  force less its rest (the median before the rise) over the mean of the plateau less the rest: the
  plateau is the nominal level by construction;
- the force through a zero-phase Butterworth low-pass of order 4 at 10 Hz (``lowpass``), read at
  each discharge;
- a unit that discharges in the second before the rise starts is active before the ramp: it has no
  recruitment threshold, and it is left out of the measures (and counted);
- an interval longer than 250 ms is a pause (``max_isi_ms``); the rate at recruitment is that of
  the first three intervals.

**The summaries.** The units of the records of one muscle and level are a group. An individual is
a subject of a dataset (the contractions of a subject of Hug et al. at the level together); one
with 5 units with a threshold or more has its medians: of the threshold over the level, of the
plateau rate, of the rate at recruitment, of the rate–force slope, and the least-squares slope of
the plateau rate against the threshold (5 units with both or more). A group gives the median of
those over its individuals and their range. **At the people's thresholds**: only the units whose
threshold lies between the first and the third quartile of the thresholds of every unit of the
group, an individual with 5 such units or more, the same medians. ``k_units_per_record`` is the
median number of units measured per record (those active before the ramp left out), the K of the
largest units of a run that section 15 takes.

It needs pyremoto with the extra ``datasets`` (SciPy).
"""

from __future__ import annotations

import argparse
import json
import math
import sys
import time
from collections import defaultdict
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Trapezoid, __version__, recruitment, trapezoid_phases  # noqa: E402
from pyremoto.analysis import RECRUITMENT_INTERVALS, lowpass  # noqa: E402
from pyremoto.datasets import load_hug2021  # noqa: E402
from pyremoto.datasets.avrillon2024 import load_avrillon2024  # noqa: E402
from pyremoto.datasets.caillet2023 import load_caillet2023  # noqa: E402

#: The cutoff (Hz) of the low-pass of the force read at the discharges.
FORCE_CUTOFF_HZ = 10.0
#: The cutoff (Hz) of the low-pass of the force that gives the phases, the sign and the contractions.
PHASES_CUTOFF_HZ = 1.0
#: The longest interval that is still a rate (ms).
MAX_ISI_MS = 250.0
#: The window before the rise in which a discharge marks a unit as active before the ramp (ms).
BEFORE_MS = 1000.0
#: The fewest units with a threshold for an individual, and the fewest pairs for a slope.
MIN_UNITS = 5
#: The shortest plateau of a contraction of Hug et al. (ms).
MIN_PLATEAU_MS = 3000.0
HUG_LEVELS = ("10% MVC", "30% MVC", "50% MVC")
MUSCLES = ("TA", "SOL", "GM", "GL")


# ---------------------------------------------------------------------------- the force


def smooth(t: np.ndarray, values: np.ndarray, cutoff_hz: float) -> np.ndarray:
    return lowpass(values, cutoff_hz, step_ms=float(np.median(np.diff(t))))


def orient(t: np.ndarray, force: np.ndarray) -> tuple[np.ndarray, bool]:
    """The force with the sign that rises in the contraction, and whether it was inverted."""
    slow = smooth(t, force, PHASES_CUTOFF_HZ)
    base = float(np.median(slow[t <= t[0] + 1000.0]))
    low, high = np.percentile(slow, [1, 99])
    return (force, False) if high - base >= base - low else (-force, True)


def fit_trapezoid(t: np.ndarray, force: np.ndarray) -> Trapezoid:
    """The phases of a contraction without a target: the trapezoid fitted to the force (see the module)."""
    slow = smooth(t, force, PHASES_CUTOFF_HZ)
    base = float(np.median(slow[t <= t[0] + 1000.0]))
    step = max(1, int(round(10.0 / float(np.median(np.diff(t))))))
    tt, yy = t[::step], (slow - base)[::step]
    first = trapezoid_phases((tt, yy), low=0.05, high=0.8)
    corners = [first.rise[0], first.rise[1], first.fall[0], first.fall[1]]

    def cost(a: float, b: float, c: float, d: float) -> tuple[float, float]:
        plateau = (tt > b) & (tt <= c)
        if not (tt[0] <= a < b < c < d <= tt[-1]) or not plateau.any():
            return math.inf, math.nan
        level = float(yy[plateau].mean())
        model = np.zeros_like(yy)
        up, down = (tt > a) & (tt <= b), (tt > c) & (tt <= d)
        model[up] = level * (tt[up] - a) / (b - a)
        model[plateau] = level
        model[down] = level * (d - tt[down]) / (d - c)
        return float(np.sum((yy - model) ** 2)), level

    for _ in range(4):
        for k in range(4):
            best = (cost(*corners)[0], corners[k])
            for delta in np.arange(-3000.0, 3000.0 + 1, 50.0):
                trial = list(corners)
                trial[k] = corners[k] + delta
                c = cost(*trial)[0]
                if c < best[0]:
                    best = (c, trial[k])
            corners[k] = best[1]
    a, b, c, d = corners
    return Trapezoid((a, b), (b, c), (c, d), cost(a, b, c, d)[1])


def normalise(t: np.ndarray, force: np.ndarray, phases: Trapezoid, level: float) -> np.ndarray:
    """A force that is not calibrated in % MVC, its plateau taken as the nominal level."""
    rest = float(np.median(force[t <= phases.rise[0]]))
    p0, p1 = phases.plateau
    plateau = float(np.mean(force[(t > p0) & (t <= p1)]))
    return level * (force - rest) / (plateau - rest)


def contractions(t: np.ndarray, force: np.ndarray) -> list[tuple[int, int]]:
    """The windows (first and past-the-last sample) of each contraction of a file with several."""
    slow = smooth(t, force, PHASES_CUTOFF_HZ)
    base, top = np.percentile(slow, 5), np.percentile(slow, 99)
    above = (slow - base) > 0.5 * (top - base)
    edges = np.flatnonzero(np.diff(above.astype(np.int8)))
    if above[0]:
        edges = edges[1:]
    ups, downs = edges[0::2], edges[1::2]
    n = min(ups.size, downs.size)
    keep = [i for i in range(n) if t[downs[i]] - t[ups[i]] >= MIN_PLATEAU_MS]
    ups, downs = ups[keep], downs[keep]
    cuts = [0] + [int((downs[i] + ups[i + 1]) // 2) for i in range(len(keep) - 1)] + [t.size]
    return [(cuts[i], cuts[i + 1]) for i in range(len(keep))]


# ---------------------------------------------------------------------------- one record


def _number(x) -> float | None:
    x = float(x)
    return round(x, 4) if math.isfinite(x) else None


def measure(trains, t: np.ndarray, force_pct: np.ndarray, phases: Trapezoid) -> dict:
    """The recruitment of one contraction, the units active before the ramp left out."""
    trains = [np.sort(np.asarray(x, dtype=float)) for x in trains]
    force = smooth(t, force_pct, FORCE_CUTOFF_HZ)
    a = phases.rise[0]
    before = [bool(np.any((x > a - BEFORE_MS) & (x <= a))) for x in trains]
    used = [x for x, b in zip(trains, before) if not b]
    r = recruitment(used, (t, force), phases, max_isi_ms=MAX_ISI_MS)
    p0, p1 = phases.plateau
    plateau = force[(t > p0) & (t <= p1)]
    return {
        "phases_ms": {"rise": list(phases.rise), "plateau": list(phases.plateau), "fall": list(phases.fall)},
        "plateau_force_pct": {"mean": _number(plateau.mean()), "sd": _number(plateau.std(ddof=1))},
        "units": len(trains), "active_before_ramp": int(sum(before)),
        "summary": {k: _number(v) for k, v in r.summary().items()},
        "units_measured": {
            "threshold_pct": r.recruitment, "derecruitment_pct": r.derecruitment,
            "rate_at_recruitment_hz": r.recruitment_rate_hz, "plateau_rate_hz": r.plateau_rate_hz,
            "rate_force_slope_hz_per_pct": r.rate_slope, "on_plateau": r.on_plateau},
    }


def record(rec, *, dataset: str, source: str, t: np.ndarray, force: np.ndarray, trains, level: float,
           target=None, calibrated: bool, note: str = "") -> dict | None:
    """One contraction measured, or ``None`` with the reason printed when it cannot be."""
    flipped = False
    if not calibrated:
        force, flipped = orient(t, force)
    try:
        phases = trapezoid_phases(target) if target is not None else fit_trapezoid(t, force)
    except ValueError as e:
        print(f"  {source}: left out, phases: {e}", flush=True)
        return None
    force_pct = force if calibrated else normalise(t, force, phases, level)
    m = measure(trains, t, force_pct, phases)
    s = m["summary"]
    print(f"  {source:58s} {rec.muscle:3s} {level:3.0f}%  units {m['units']:3d}  before {m['active_before_ramp']:2d}"
          f"  recruited {s['recruited']:.0f}  threshold {s['recruitment_median']}"
          f"  plateau {s['plateau_rate_hz_median']} Hz",
          flush=True)
    return {"dataset": dataset, "source": source, "subject": rec.subject, "muscle": rec.muscle, "level_pct": level,
            "rate_hz": rec.rate_hz, "start_s": round(float(t[0]) / 1000, 3),
            "duration_s": round(float(t[-1] - t[0]) / 1000, 3),
            "phases_from": "target" if target is not None else "force",
            "force": "% MVC" if calibrated else "not calibrated, its plateau taken as the level",
            "force_sign_inverted": flipped, "note": note, **m}


def caillet(folder, check: str) -> list[dict]:
    out = []
    for rec in load_caillet2023(folder, check=check):
        f = rec.series["force"]
        r = record(rec, dataset="caillet2023", source=rec.source, t=f.times_ms, force=f.values,
                   trains=rec.spikes.trains, level=rec.info["level_pct"], calibrated=False)
        if r is not None:
            out.append(r)
    return out


def avrillon(folder, check: str) -> list[dict]:
    out = []
    for rec in load_avrillon2024(folder, check=check):
        f = rec.series["force"]
        note = (f"{sum(rec.info['units_per_grid'])} units in the four grids, "
                f"{len(rec.info['duplicates'])} found by two grids removed")
        r = record(rec, dataset="avrillon2024", source=rec.source, t=f.times_ms, force=f.values,
                   trains=rec.spikes.trains, level=rec.info["level_pct"], target=rec.series["target"],
                   calibrated=True, note=note)
        if r is not None:
            out.append(r)
    return out


def hug(folder, check: str) -> tuple[list[dict], list[dict]]:
    out, left = [], []
    for rec in load_hug2021(folder, part="raw", subjects=range(1, 7), conditions=HUG_LEVELS, check=check):
        f = rec.series["force"]
        t, force = f.times_ms, f.values
        level = float(rec.condition.split("%")[0])
        upright, _ = orient(t, force)
        for k, (a, b) in enumerate(contractions(t, upright)):
            inside = [u[(u > t[a]) & (u <= t[b - 1])] for u in rec.spikes.trains]
            firing = [u for u in inside if u.size]
            # the zip, the subject, the muscle and the level, not the name of the file, which codes the subject
            source = f"{rec.source.split(':')[0]}:{rec.subject} {rec.muscle} {rec.condition} #{k + 1}"
            note = (f"contraction {k + 1}, {t[a] / 1000:.1f} to {t[b - 1] / 1000:.1f} s; "
                    f"{len(inside) - len(firing)} of {len(inside)} units without a discharge in it")
            if not firing:
                left.append({"source": source, "muscle": rec.muscle, "subject": rec.subject, "level_pct": level,
                             "reason": "no unit discharges in it", "note": note})
                continue
            r = record(rec, dataset="hug2021jap", source=source, t=t[a:b], force=force[a:b], trains=firing,
                       level=level, calibrated=False, note=note)
            if r is None:
                left.append({"source": source, "reason": "no phases", "note": note})
            else:
                out.append(r)
    return out, left


# ---------------------------------------------------------------------------- the summaries


def finite(values) -> list[float]:
    return [float(v) for v in values if v is not None and math.isfinite(float(v))]


def median(values) -> float:
    v = finite(values)
    return float(np.median(v)) if v else math.nan


def spread(values) -> dict:
    """The median, the extremes and the number of the finite values: between individuals."""
    v = finite(values)
    if not v:
        return {"n": 0, "median": None, "min": None, "max": None}
    return {"n": len(v), "median": _number(np.median(v)), "min": _number(min(v)), "max": _number(max(v))}


def quartiles(values) -> dict:
    v = finite(values)
    if not v:
        return {"n": 0, "q1": None, "median": None, "q3": None}
    q1, md, q3 = np.percentile(v, [25, 50, 75])
    return {"n": len(v), "q1": _number(q1), "median": _number(md), "q3": _number(q3)}


def line_slope(x, y) -> float:
    x, y = np.asarray(x, dtype=float), np.asarray(y, dtype=float)
    ok = np.isfinite(x) & np.isfinite(y)
    x, y = x[ok], y[ok]
    if x.size < MIN_UNITS or np.ptp(x) == 0:
        return math.nan
    return float(np.polyfit(x, y, 1)[0])


FIELDS = {"threshold": "threshold_pct", "plateau": "plateau_rate_hz", "initial": "rate_at_recruitment_hz",
          "slope": "rate_force_slope_hz_per_pct"}


def individuals(records: list[dict]) -> dict:
    """The units of each individual of a group: its records together."""
    out: dict = defaultdict(lambda: {k: [] for k in FIELDS} | {"records": 0, "on_plateau": 0})
    for r in records:
        d = out[f"{r['dataset']} {r['subject']}"]
        d["records"] += 1
        d["on_plateau"] += int(np.sum(r["units_measured"]["on_plateau"]))
        for k, field in FIELDS.items():
            d[k] += [float(v) for v in r["units_measured"][field]]
    return dict(sorted(out.items()))


def every_unit(units: dict, level: float) -> dict:
    rows = []
    for name, d in units.items():
        n = len(finite(d["threshold"]))
        if n < MIN_UNITS:
            continue
        th = median(d["threshold"])
        rows.append({"individual": name, "records": d["records"], "units_with_threshold": n,
                     "threshold_median_pct": _number(th), "threshold_over_level": _number(th / level),
                     "plateau_rate_hz": _number(median(d["plateau"])),
                     "rate_at_recruitment_hz": _number(median(d["initial"])),
                     "rate_force_slope": _number(median(d["slope"])),
                     "plateau_rate_against_threshold": _number(line_slope(d["threshold"], d["plateau"]))})
    keys = ("threshold_over_level", "plateau_rate_hz", "rate_at_recruitment_hz", "rate_force_slope",
            "plateau_rate_against_threshold", "threshold_median_pct")
    return {"individuals": rows, "between_individuals": {k: spread([r[k] for r in rows]) for k in keys}}


def at_thresholds(units: dict, q1: float, q3: float) -> dict:
    rows = []
    for name, d in units.items():
        chosen = [j for j, v in enumerate(d["threshold"]) if math.isfinite(v) and q1 <= v <= q3]
        if len(chosen) < MIN_UNITS:
            continue
        rows.append({"individual": name, "units": len(chosen),
                     **{k: _number(median([d[f][j] for j in chosen]))
                        for k, f in (("plateau_rate_hz", "plateau"), ("rate_at_recruitment_hz", "initial"),
                                     ("rate_force_slope", "slope"))}})
    keys = ("plateau_rate_hz", "rate_at_recruitment_hz", "rate_force_slope")
    return {"thresholds_pct": [q1, q3], "individuals": rows,
            "between_individuals": {k: spread([r[k] for r in rows]) for k in keys}}


def groups(records: list[dict]) -> dict:
    by: dict = defaultdict(list)
    for r in records:
        by[(r["muscle"], r["level_pct"])].append(r)
    out = {}
    for (muscle, level), recs in sorted(by.items(), key=lambda kv: (MUSCLES.index(kv[0][0]), kv[0][1])):
        units = individuals(recs)
        thresholds = [v for d in units.values() for v in finite(d["threshold"])]
        recruited = len(thresholds)
        on_plateau = sum(d["on_plateau"] for d in units.values())
        q = quartiles(thresholds)
        exact_q1, exact_q3 = (np.percentile(thresholds, [25, 75]) if thresholds else (math.nan, math.nan))
        per_record = [len(r["units_measured"]["threshold_pct"]) for r in recs]
        out[f"{muscle} {level:g}"] = {
            "muscle": muscle, "level_pct": level, "datasets": sorted({r["dataset"] for r in recs}),
            "subjects": len(units), "records": len(recs),
            "units_per_record": spread(per_record),
            "k_units_per_record": int(round(float(np.median(per_record)))),
            "active_before_ramp": sum(r["active_before_ramp"] for r in recs),
            "threshold_pct": q,
            "fraction_recruited_on_plateau": (_number(on_plateau / (recruited + on_plateau))
                                              if recruited + on_plateau else None),
            "every_unit": every_unit(units, level),
            "at_the_people_thresholds": at_thresholds(units, float(exact_q1), float(exact_q3)) if thresholds else None,
        }
    return out


# ---------------------------------------------------------------------------- the rows of the matrix


def _range(values, digits: int) -> str:
    v = finite(values)
    return "—" if not v else f"{min(v):.{digits}f} to {max(v):.{digits}f}"


def _cell(group: dict | None, part: str, key: str, digits: int) -> str:
    if group is None or group[part] is None:
        return "—"
    s = group[part]["between_individuals"][key]
    if not s["n"]:
        return "—"
    if s["n"] == 1:
        return f"{s['median']:.{digits}f} (1 subject)"
    return f"{s['median']:.{digits}f} [{s['min']:.{digits}f}–{s['max']:.{digits}f}] ({s['n']} subjects)"


def matrix_rows(g: dict) -> dict:
    """The people's side of the rows of the validity matrix that section 15 gives."""
    def at(name, key):
        x = g.get(name)
        return None if x is None or x["at_the_people_thresholds"] is None else \
            x["at_the_people_thresholds"]["between_individuals"][key]

    ta = [f"TA {lv}" for lv in (30, 50, 70, 80)]
    sg = [f"{m} {lv}" for m in ("SOL", "GM") for lv in (10, 30, 50)]
    threshold = {k: v["every_unit"]["between_individuals"]["threshold_over_level"]["median"] for k, v in g.items()}
    return {
        "Recruitment threshold in a trapezoidal contraction": {
            "what": "median threshold over the level, the median of the individuals of each group",
            "by_group": threshold, "range": _range(threshold.values(), 2),
            "k_units_per_record": {k: v["k_units_per_record"] for k, v in g.items()}},
        "Rate at recruitment, SOL and GM, at the people's thresholds": {
            "what": "rate at recruitment (Hz), at the people's thresholds, the median of the individuals",
            "by_group": {k: at(k, "rate_at_recruitment_hz") for k in sg},
            "range": _range([(at(k, "rate_at_recruitment_hz") or {}).get("median") for k in sg], 1)},
        "Rate–force slope and plateau rate, SOL and GM, at the people's thresholds": {
            "what": "rate–force slope (Hz per % MVC) and plateau rate (Hz), at the people's thresholds, "
                    "the median of the individuals and their range",
            "slope": {k: at(k, "rate_force_slope") for k in sg},
            "plateau_rate_hz": {k: at(k, "plateau_rate_hz") for k in sg}},
        "Rate–force slope, TA, at the people's thresholds": {
            "what": "rate–force slope (Hz per % MVC), at the people's thresholds, the median of the individuals",
            "by_group": {k: at(k, "rate_force_slope") for k in ta}},
        "Rate at recruitment and plateau rate, TA, at the people's thresholds": {
            "what": "rate at recruitment and plateau rate (Hz), at the people's thresholds, "
                    "the median of the individuals",
            "rate_at_recruitment_hz": {k: at(k, "rate_at_recruitment_hz") for k in ta},
            "range_rate_at_recruitment": _range([(at(k, "rate_at_recruitment_hz") or {}).get("median") for k in ta], 1),
            "plateau_rate_hz": {k: at(k, "plateau_rate_hz") for k in ta}},
    }


def _json(x):
    if isinstance(x, dict):
        return {k: _json(v) for k, v in x.items()}
    if isinstance(x, (list, tuple)):
        return [_json(v) for v in x]
    if isinstance(x, np.ndarray):
        return [_json(v) for v in x.tolist()]
    if isinstance(x, (bool, np.bool_)):
        return bool(x)
    if isinstance(x, (float, np.floating)):
        return _number(x)
    if isinstance(x, np.integer):
        return int(x)
    return x


def people(args) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    records, left, read = [], [], {}
    started = time.time()
    if args.caillet:
        print("caillet2023", flush=True)
        records += caillet(args.caillet, args.check)
        read["caillet2023"] = "Final_datasets_4_64: TA, S1 to S6 at 30% MVC, S1, S3, S4 and S6 at 50% MVC"
    if args.avrillon:
        print("avrillon2024", flush=True)
        records += avrillon(args.avrillon, args.check)
        read["avrillon2024"] = "TA, S1, 10 to 80% MVC; the units found by two grids once"
    if args.hug:
        print("hug2021jap", flush=True)
        found, left = hug(args.hug, args.check)
        records += found
        read["hug2021jap"] = "Raw_S1_to_S6.zip: SOL, GM and GL, S1 to S6, 10, 30 and 50% MVC, each contraction a record"
    g = groups(records)
    rows = matrix_rows(g)
    out = {
        "condition": {
            "datasets": read, "pyremoto": __version__, "check": args.check,
            "phases": "the target (trapezoid_phases, 2% and 98%) where the file has it; otherwise the trapezoid "
                      "fitted by least squares to the force low-passed at 1 Hz",
            "force": "low-passed at 10 Hz (Butterworth of order 4, zero phase) and read at each discharge; a force "
                     "not calibrated is turned the right way up and its plateau taken as the nominal level",
            "force_cutoff_hz": FORCE_CUTOFF_HZ, "phases_cutoff_hz": PHASES_CUTOFF_HZ, "max_isi_ms": MAX_ISI_MS,
            "active_before_ramp_ms": BEFORE_MS, "recruitment_intervals": RECRUITMENT_INTERVALS,
            "min_units_per_individual": MIN_UNITS,
            "individual": "a subject of a dataset, its records at the level together",
            "spread": "the median of the individuals and their range",
            "at_the_people_thresholds": "the units with a threshold from the first to the third quartile of every "
                                        "unit of the group, an individual with 5 or more",
            "seconds": round(time.time() - started, 1)},
        "matrix": rows, "groups": g, "records": records, "left_out": left,
    }
    path = folder / "people.json"
    path.write_text(json.dumps(_json(out), ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"\n{path}: {len(records)} records, {len(left)} left out, {time.time() - started:.0f} s\n")
    report(g)


def report(g: dict) -> None:
    head = ("group", "subjects", "threshold / level", "plateau rate (Hz)", "rate at recruitment (Hz)",
            "rate–force slope", "plateau against threshold")
    print("Every unit with a threshold:\n| " + " | ".join(head) + " |")
    for k, v in g.items():
        print(f"| {k}% | {v['subjects']} | " + " | ".join(
            _cell(v, "every_unit", key, d) for key, d in (("threshold_over_level", 2), ("plateau_rate_hz", 1),
                                                          ("rate_at_recruitment_hz", 1), ("rate_force_slope", 2),
                                                          ("plateau_rate_against_threshold", 2))) + " |")
    print("\nAt the people's thresholds (first to third quartile of the group):")
    print("| group | thresholds (% MVC) | plateau rate (Hz) | rate at recruitment (Hz) | rate–force slope |")
    for k, v in g.items():
        a = v["at_the_people_thresholds"]
        if a is None:
            continue
        print(f"| {k}% | {a['thresholds_pct'][0]:.1f}–{a['thresholds_pct'][1]:.1f} | " + " | ".join(
            _cell(v, "at_the_people_thresholds", key, d) for key, d in (("plateau_rate_hz", 1),
                                                                        ("rate_at_recruitment_hz", 1),
                                                                        ("rate_force_slope", 2))) + " |")


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["people"])
    p.add_argument("--out", required=True)
    p.add_argument("--caillet", help="the folder of datasets/caillet2023.md")
    p.add_argument("--avrillon", help="the folder of datasets/avrillon2024.md")
    p.add_argument("--hug", help="the folder of datasets/hug2021jap.md")
    p.add_argument("--check", choices=["hash", "size", "none"], default="hash",
                   help="how the files are checked against the record (default: their size and hash)")
    args = p.parse_args(argv)
    if hasattr(sys.stdout, "reconfigure"):  # a console that cannot print "–" prints "?"
        sys.stdout.reconfigure(errors="replace")
    if not (args.caillet or args.avrillon or args.hug):
        p.error("give the folder of one dataset at least")
    people(args)


if __name__ == "__main__":
    main()
