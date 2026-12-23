"""The Ia afferents of the cat and the rat on passive stretch, the measures of section 22 of
``MODEL-NOTES.md`` (issue #99), from the public data, with the readers of ``pyremoto.datasets``.

    python python/examples/spindle_stretch.py people --out results/spindle-stretch \\
        --blum2017 DIR --blum2020 DIR

``people`` reads the folders where the two datasets were downloaded (the zips as their records list
them; nothing is extracted), checks them against the records, measures the afferents and writes
``people.json``: each measure with its condition, the number of trials and of afferents, the value
of each afferent, and the numbers of the four rows of the validity matrix that come from them. One
dataset alone can be given; the other stays as it was in ``people.json``. The side of ReMoto, the
public scenario ``legacy-spindle-ramp-stretch`` and its variants, is not in this file.

**The people.**

- Blum et al. (2017; Zenodo 4963103, CC0; ``datasets/blum2017.md``): 12 Ia afferents of the triceps
  surae of the cat, the muscle at rest and its length imposed at the tendon, the length and the
  velocity of the file in mm and mm/s, the discharges in s. The ramps held for about 1 s and
  released (``trad_ramp`` and ``accel_ramp``), the ramps at 5 to 45 mm/s (``trad_series``) and the
  series of five triangles (``triangle_series``).
- Blum et al. (2020; Zenodo 4315453, CC0; ``datasets/blum2020.md``): the 11 healthy Ia afferents of
  the rat, the position of the motor read as mm. The series of triangles (``triangle_series``) and
  the pairs of triangles of 3 mm, 0, 1, 4 and 10 s apart (``timetri``).

**The phases of a stretch.** In the cat, from the velocity of the file: a rise where it is above 1
mm/s, a release where it is below −1 mm/s, a hold otherwise; a phase shorter than 10 ms joins the one
before it. A ramp trial counts if it has one rise and a release after it, a triangle series if it has
three rises or more. In the rat the length at 10 kHz is noisy: it is averaged over 20 ms (a moving
mean) and its velocity is the gradient of that; a rise is where the velocity is above 0.25 of its
maximum, the pieces less than 20 ms apart joined, if it lasts 50 ms or more and rises by 0.25 of the
range of the length or more; a release likewise, below −0.25 of the largest velocity of shortening.

**The rates.** In the cat, the rate in a window is the mean of the instantaneous rates (1/interval,
each at the later spike of its interval) of the spikes in it, 0 with none; the burst at the start
of a rise is the largest of those in its first 25 ms. Over the release, and in the last 100 ms of the
plateau that it is compared with, the rate is the count over the duration. In the rat, the rate on a
rise is the count over its duration.

**The measures.** The windows are those of section 22. On a ramp: the background, 40 ms before the
rise; the middle, 40 to 80% of the rise; the end, its last 20 ms; the plateau, 0.4 to 0.5 s after
the end of the rise (if the hold lasts 0.5 s); the burst; the longest silence over the release, as a
share of its duration; the rate over the release over that of the last 100 ms of the plateau. Over
velocity (``trad_series``): the exponent of the middle against the peak velocity of the ramp, the
slope of their logarithms in each afferent (``power_law``), and the burst over the middle and the
end of the ramp, the mean over the ramps of an afferent below 8 and above 38 mm/s; and, in the trials
0 to 7 of ``aff04_mn0_58``, the ramps of the variants of section 22, the velocity of the length in
the last 20 ms of the rise over that of its middle. On a series of triangles: the rate on the first
rise over the mean of the others (in the rat, the series whose three or more rises have the same
amplitude, within 10% of their median), and in the cat the burst of the first over that of the
second. On a pair (``timetri``): the rate on the second rise over that on the first; the interval is
from the end of the release of the first triangle to the start of the second rise, the nearest of 0,
1, 4 and 10 s. Each measure is the median of the trials of an afferent (for the burst and the end
of the ramp over velocity, their mean), then the median and the range of the afferents.

It needs pyremoto with the extras ``datasets`` and ``analysis`` (SciPy).
"""

from __future__ import annotations

import argparse
import json
import sys
from collections import defaultdict
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import power_law  # noqa: E402
from pyremoto.datasets.blum2017 import load_blum2017  # noqa: E402
from pyremoto.datasets.blum2020 import load_blum2020  # noqa: E402

RAMPS = ("trad_ramp", "accel_ramp", "trad_series")
RAMP_MEASURES = ("background", "burst", "middle", "end", "plateau", "end_minus_plateau", "end_over_plateau",
                 "silence", "release_over_plateau", "burst_over_middle")
#: The trials of the cat whose ramps the variants of section 22 follow.
VELOCITY_FILE = "aff04_mn0_58"
SLOW_MM_S, FAST_MM_S = 8.0, 38.0
PAIR_INTERVALS_S = (0, 1, 4, 10)


# ---------------------------------------------------------------------------- spikes


def _instantaneous(sp: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    return sp[1:], 1.0 / np.diff(sp)


def mean_rate(sp: np.ndarray, a: float, b: float) -> float:
    """The mean of the instantaneous rates of the spikes in [a, b] (s), 0 with none."""
    t, r = _instantaneous(sp)
    m = (t >= a) & (t <= b)
    return float(np.mean(r[m])) if m.any() else 0.0


def peak_rate(sp: np.ndarray, a: float, b: float) -> float:
    t, r = _instantaneous(sp)
    m = (t >= a) & (t <= b)
    return float(np.max(r[m])) if m.any() else 0.0


def count_rate(sp: np.ndarray, a: float, b: float, *, closed: bool = False) -> float:
    """The spikes in [a, b) (or [a, b]) over its duration."""
    n = np.sum((sp >= a) & ((sp <= b) if closed else (sp < b)))
    return float(n / (b - a))


def silence(sp: np.ndarray, a: float, b: float) -> float:
    """The longest interval with no spike in [a, b], over its duration."""
    marks = np.r_[a, sp[(sp > a) & (sp < b)], b]
    return float(np.max(np.diff(marks)) / (b - a))


def _ratio(x: float, y: float) -> float:
    return x / y if y > 0 else float("nan")


# ---------------------------------------------------------------------------- the cat


def phases(t: np.ndarray, v: np.ndarray, limit: float = 1.0) -> list[list]:
    """[start, end, sign] of the rises (+1), releases (−1) and holds (0), from the velocity."""
    s = np.where(v > limit, 1, np.where(v < -limit, -1, 0))
    idx = np.r_[0, np.flatnonzero(np.diff(s)) + 1, t.size]
    out: list[list] = []
    for a, b in zip(idx[:-1], idx[1:]):
        if t[b - 1] - t[a] >= 0.01 or not out:
            out.append([float(t[a]), float(t[b - 1]), int(s[a])])
        else:
            out[-1][1] = float(t[b - 1])
    return out


def ramp(ph: list[list], sp: np.ndarray) -> dict | None:
    """The measures of a ramp: its first rise, the hold after it and the first release after that."""
    rise = next((p for p in ph if p[2] == 1), None)
    if rise is None:
        return None
    release = next((p for p in ph if p[2] == -1 and p[0] >= rise[1] - 1e-9), None)
    if release is None:
        return None
    r0, r1 = rise[0], rise[1]
    d = r1 - r0
    m = {"background": mean_rate(sp, r0 - 0.04, r0), "burst": peak_rate(sp, r0, r0 + 0.025),
         "middle": mean_rate(sp, r0 + 0.4 * d, r0 + 0.8 * d), "end": mean_rate(sp, r1 - 0.02, r1),
         "plateau": mean_rate(sp, r1 + 0.4, r1 + 0.5) if release[0] - r1 >= 0.5 else float("nan"),
         "silence": silence(sp, release[0], release[1]), "ramp_s": d}
    over = count_rate(sp, release[0], release[1], closed=True)
    held = count_rate(sp, release[0] - 0.1, release[0])
    m["release_over_plateau"] = _ratio(over, held)
    m["burst_over_middle"] = _ratio(m["burst"], m["middle"])
    m["end_minus_plateau"] = m["end"] - m["plateau"]
    m["end_over_plateau"] = _ratio(m["end"], m["plateau"])
    return m


def triangles(ph: list[list], sp: np.ndarray) -> dict:
    rises = [p for p in ph if p[2] == 1]
    means = [mean_rate(sp, a, b) for a, b, _ in rises]
    bursts = [peak_rate(sp, a, a + 0.025) for a, b, _ in rises]
    return {"rises": len(rises), "first_over_rest": _ratio(means[0], float(np.mean(means[1:]))),
            "burst_first_over_second": _ratio(bursts[0], bursts[1])}


def across(per: dict[str, list[dict]], key: str, how=np.median) -> dict:
    """The value of each afferent (the median of its trials, those where the measure is defined),
    then their median and range."""
    each = {}
    for a, v in sorted(per.items()):
        xs = [x[key] for x in v if np.isfinite(x[key])]
        each[a] = float(how(xs)) if xs else None
    vals = [x for x in each.values() if x is not None]
    if not vals:
        return {"median": None, "min": None, "max": None, "afferents": 0, "per_afferent": each}
    return {"median": float(np.median(vals)), "min": float(np.min(vals)), "max": float(np.max(vals)),
            "afferents": len(vals), "per_afferent": each}


def _arrays(rec) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """Time (s), velocity (mm/s) and spikes (s) of a recording."""
    return (rec.series["length"].times_ms / 1000.0, rec.series["velocity"].values, rec.spikes.trains[0] / 1000.0)


def cat(folder: Path, check: str) -> dict:
    ramps: dict[str, dict[str, list[dict]]] = {k: defaultdict(list) for k in RAMPS}
    tri: dict[str, list[dict]] = defaultdict(list)
    deceleration = []
    for rec in load_blum2017(folder, trial_types=RAMPS + ("triangle_series",), check=check):
        t, v, sp = _arrays(rec)
        ph = phases(t, v)
        rises = sum(1 for p in ph if p[2] == 1)
        if rec.condition == "triangle_series":
            if rises >= 3:
                tri[rec.subject].append(triangles(ph, sp))
            continue
        if rises != 1:
            continue
        m = ramp(ph, sp)
        if m is None:
            continue
        m["peak_velocity_mm_s"] = float(np.max(v))
        ramps[rec.condition][rec.subject].append(m)
        if rec.condition == "trad_series" and rec.info["file"] == VELOCITY_FILE and rec.info["trial"] < 8:
            a, b, _ = next(p for p in ph if p[2] == 1)
            mid = float(np.mean(v[(t >= a + 0.4 * (b - a)) & (t < a + 0.8 * (b - a))]))
            end = float(np.mean(v[(t >= b - 0.02) & (t < b)]))
            deceleration.append({"trial": rec.info["trial"], "peak_velocity_mm_s": m["peak_velocity_mm_s"],
                                 "end_over_middle_velocity": end / mid, "ramp_ms": 1000.0 * (b - a)})
    out = {"condition": "Blum et al. (2017), Zenodo 4963103, CC0: Ia afferents of the triceps surae of the cat, "
                        "passive stretch; the median of the trials of each afferent, then the median and range of "
                        "the afferents; rates in spikes/s"}
    for kind in RAMPS:
        per = ramps[kind]
        out[kind] = {"trials": sum(len(x) for x in per.values()), "afferents": len(per),
                     **{k: across(per, k) for k in RAMP_MEASURES}}
    per = ramps["trad_series"]
    exponents = {}
    for a, v in sorted(per.items()):
        fit = power_law([x["peak_velocity_mm_s"] for x in v], [x["middle"] for x in v])
        exponents[a] = fit.slope
    vals = list(exponents.values())
    out["velocity"] = {
        "middle_exponent": {"condition": "trad_series: the slope of log(middle of the ramp) against log(peak "
                                         "velocity) in each afferent", "median": float(np.median(vals)),
                            "min": float(np.min(vals)), "max": float(np.max(vals)), "afferents": len(vals),
                            "per_afferent": exponents}}
    for key in ("burst_over_middle", "end"):
        split = {}
        for name, keep in ((f"below_{SLOW_MM_S:g}_mm_s", lambda x: x < SLOW_MM_S),
                           (f"above_{FAST_MM_S:g}_mm_s", lambda x: x > FAST_MM_S)):
            sel = {a: [x for x in v if keep(x["peak_velocity_mm_s"])] for a, v in per.items()}
            split[name] = across({a: v for a, v in sel.items() if v}, key, np.mean)
        out["velocity"][key] = {"condition": "trad_series: the mean over the ramps of each afferent at those peak "
                                             "velocities", **split}
    out["velocity"]["deceleration"] = {
        "condition": f"trad_series, {VELOCITY_FILE}, trials 0 to 7: the velocity of the length in the last 20 ms "
                     "of the rise over that from 40 to 80% of it",
        "trials": sorted(deceleration, key=lambda x: x["trial"])}
    out["triangle_series"] = {"trials": sum(len(x) for x in tri.values()), "afferents": len(tri),
                              "first_over_rest": across(tri, "first_over_rest"),
                              "burst_first_over_second": across(tri, "burst_first_over_second")}
    return out


# ---------------------------------------------------------------------------- the rat


def smooth(t: np.ndarray, x: np.ndarray, window_s: float = 0.020) -> np.ndarray:
    """A moving mean over ``window_s``, the ends held."""
    n = max(1, int(round(window_s / float(np.median(np.diff(t))))))
    if n == 1:
        return x
    return np.convolve(np.pad(x, (n // 2, n - 1 - n // 2), mode="edge"), np.ones(n) / n, mode="valid")


def _runs(t: np.ndarray, on: np.ndarray) -> list[list]:
    """The stretches where ``on`` holds, [start, end, first index, last index], those less than
    20 ms apart joined."""
    idx = np.r_[0, np.flatnonzero(np.diff(on.astype(int))) + 1, t.size]
    out: list[list] = []
    for a, b in zip(idx[:-1], idx[1:]):
        if not on[a]:
            continue
        if out and t[a] - out[-1][1] < 0.02:
            out[-1][1], out[-1][3] = float(t[b - 1]), b - 1
            continue
        out.append([float(t[a]), float(t[b - 1]), a, b - 1])
    return out


def rises_and_releases(t: np.ndarray, length: np.ndarray, *, share: float = 0.25, shortest_s: float = 0.05):
    """The rises [start, end, amplitude] and the releases [start, end] of a noisy length."""
    ls = smooth(t, length)
    v = np.gradient(ls, t)
    span = float(np.ptp(ls))
    rises = [(a, b, float(ls[j] - ls[i])) for a, b, i, j in _runs(t, v > share * float(np.max(v)))]
    rises = [r for r in rises if r[1] - r[0] >= shortest_s and r[2] >= share * span]
    releases = [(a, b) for a, b, _, _ in _runs(t, v < -share * float(np.max(-v))) if b - a >= shortest_s]
    return rises, releases


def rat(folder: Path, check: str) -> dict:
    firsts: dict[str, list[float]] = defaultdict(list)
    pairs: dict[str, dict[int, list[float]]] = defaultdict(lambda: defaultdict(list))
    skipped = {"triangle_series": 0, "timetri": 0}
    for rec in load_blum2020(folder, trial_types=["triangle_series", "timetri"], check=check):
        t = rec.series["length"].times_ms / 1000.0
        sp = rec.spikes.trains[0] / 1000.0
        rises, releases = rises_and_releases(t, rec.series["length"].values)
        if rec.condition == "triangle_series":
            amps = np.array([r[2] for r in rises])
            if len(rises) < 3 or np.any(np.abs(amps - np.median(amps)) > 0.1 * np.median(amps)):
                skipped["triangle_series"] += 1
                continue
            rates = [count_rate(sp, a, b) for a, b, _ in rises]
            firsts[rec.subject].append(_ratio(rates[0], float(np.mean(rates[1:]))))
        else:
            ends = [b for a, b in releases if len(rises) == 2 and b <= rises[1][0] + 1e-9]
            gap = rises[1][0] - max(ends) if ends else float("nan")  # from the end of the first release
            interval = min(PAIR_INTERVALS_S, key=lambda i: abs(i - gap)) if ends else None
            if interval is None or abs(interval - gap) > 0.5:
                skipped["timetri"] += 1
                continue
            first, second = (count_rate(sp, a, b) for a, b, _ in rises)
            pairs[rec.subject][interval].append(_ratio(second, first))
    out = {"condition": "Blum et al. (2020), Zenodo 4315453, CC0: healthy Ia afferents of the rat, passive "
                        "stretch, the length of the motor read as mm, averaged over 20 ms; the rate on a rise "
                        "is the count over its duration; the median of the trials of each afferent, then the "
                        "median and range of the afferents"}
    per = {a: [{"first_over_rest": x} for x in v] for a, v in firsts.items()}
    out["triangle_series"] = {"trials": sum(len(v) for v in firsts.values()), "afferents": len(firsts),
                              "skipped": skipped["triangle_series"],
                              "first_over_rest": across(per, "first_over_rest")}
    second = {}
    for i in PAIR_INTERVALS_S:
        per = {a: [{"r": x} for x in v[i]] for a, v in pairs.items() if v[i]}
        second[str(i)] = {"trials": sum(len(v[i]) for v in pairs.values()), **across(per, "r")}
    out["timetri"] = {"trials": sum(len(x) for v in pairs.values() for x in v.values()), "afferents": len(pairs),
                      "skipped": skipped["timetri"], "second_over_first": second}
    return out


# ---------------------------------------------------------------------------- the matrix


def _r(x, digits: int = 2):
    if x is None:
        return None
    return round(float(x), digits) if digits else int(round(float(x)))


def _span(m: dict, digits: int = 2) -> str:
    return f"{_r(m['median'], digits)} ({_r(m['min'], digits)}–{_r(m['max'], digits)})"


def matrix(out: dict) -> dict:
    """The numbers of the people in the four rows of section 22 of the validity matrix."""
    rows = {}
    c, r = out.get("blum2017"), out.get("blum2020")
    if c:
        tr = c["trad_ramp"]
        rows["Shape of the Ia response with no fusimotor drive to a ramp, a plateau and the release"] = {
            "release_over_plateau": _span(tr["release_over_plateau"]),
            "end_over_plateau": _span(tr["end_over_plateau"])}
        vel = c["velocity"]
        rows["Ia rate against the velocity of a ramp, 5 to 45 mm/s"] = {
            "middle_exponent": _span(vel["middle_exponent"]),
            "burst_over_middle_below_8_mm_s": _r(vel["burst_over_middle"]["below_8_mm_s"]["median"]),
            "burst_over_middle_above_38_mm_s": _r(vel["burst_over_middle"]["above_38_mm_s"]["median"]),
            "end_below_8_mm_s": _r(vel["end"]["below_8_mm_s"]["median"], 0),
            "end_above_38_mm_s": _r(vel["end"]["above_38_mm_s"]["median"], 0)}
        rows["Ia rates with no fusimotor drive, in spikes/s"] = {
            "end_of_ramp": _span(tr["end"], 0), "plateau": _span(tr["plateau"], 0)}
    history = {}
    if c:
        history["cat_first_over_rest"] = _span(c["triangle_series"]["first_over_rest"])
    if r:
        history["rat_first_over_rest"] = _span(r["triangle_series"]["first_over_rest"])
        history["rat_second_over_first_at_0_1_4_10_s"] = [
            _r(r["timetri"]["second_over_first"][str(i)]["median"]) for i in PAIR_INTERVALS_S]
    if history:
        rows["Dependence of the Ia response on the history of stretch"] = history
    return rows


def people(args) -> None:
    if not (args.blum2017 or args.blum2020):
        raise SystemExit("people needs --blum2017 or --blum2020, the folders where the datasets were downloaded")
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / "people.json"
    out = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}  # a dataset not given stays
    if args.blum2017:
        out["blum2017"] = cat(Path(args.blum2017), args.check)
    if args.blum2020:
        out["blum2020"] = rat(Path(args.blum2020), args.check)
    out["matrix"] = matrix(out)
    path.write_text(json.dumps(out, indent=1, ensure_ascii=False, default=float) + "\n", encoding="utf-8")
    for row, numbers in out["matrix"].items():
        print(row)
        for k, x in numbers.items():
            print(f"  {k}: {x}")
    print(path)


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["people"])
    p.add_argument("--out", required=True)
    p.add_argument("--blum2017", help="the folder of Blum et al. (2017), with PLoSCompBioData2018-09-14.zip")
    p.add_argument("--blum2020", help="the folder of Blum et al. (2020), with spindle_data.zip")
    p.add_argument("--check", choices=["hash", "size", "none"], default="hash",
                   help="how the files are checked against their records (default: size and hash)")
    args = p.parse_args(argv)
    if hasattr(sys.stdout, "reconfigure"):  # a console that cannot print "–" prints "?"
        sys.stdout.reconfigure(errors="replace")
    people(args)


if __name__ == "__main__":
    main()
