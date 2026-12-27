"""The median frequency of the surface EMG and the surface MUAPs of the four muscles of the ankle at
5, 10 and 20% MVC, against de Freitas and Kohn (2024): the comparison of issue #97, with pyremoto.

Running this file replicates, in ReMoto, the measures of de Freitas and Kohn (2024, PLOS ONE
19(4):e0302632; data and code OSF MXTQG, CC BY 4.0, ``datasets/defreitas2024.md``) with the
processing of the study, and regenerates the tables of section 21 of ``MODEL-NOTES.md``:

    python python/examples/ankle_emg_spectrum.py run    --out results/ankle-emg-spectrum
    python python/examples/ankle_emg_spectrum.py report --out results/ankle-emg-spectrum
    python python/examples/ankle_emg_spectrum.py people --out results/ankle-emg-spectrum --defreitas DATA

``run`` simulates what is missing and keeps one small JSON record per run (the measures, the seed,
the torque and the engine version); it can be stopped and started again, and it deletes each run
once measured unless ``--keep-runs`` (a run of the triceps surae takes about 0.25 GB). ``report``
reads the records and writes ``emg-MAXIMUM.csv``, ``muaps-MAXIMUM.csv`` and ``report-MAXIMUM.md``, with the values of the
people beside those of ReMoto. ``people`` computes the values of the people from the published
data, in the folder ``DATA`` where ``EMG_data.zip`` was downloaded (read in place by
``pyremoto.datasets.defreitas2024.load_defreitas2024``, which checks it against the record first),
writes them to ``people.json`` with their condition, and says whether each constant below matches
them; it needs no Java and takes about a minute (more the first time, to hash the zip of 1.1 GB).

**The people.** The surface EMG of the soleus, the medial and the lateral gastrocnemius and the
tibialis anterior of 20 people in isometric contractions of 30 s at 5, 10 and 20% MVC, and 294
surface MUAPs of 10 people per muscle. The values below (``PEOPLE_EMG`` and ``PEOPLE_MUAP``) are
those that ``people`` computes from the published data with the processing of the study, rounded;
they equal those of the paper apart from four standard deviations that the paper misprints
(section 21), and the durations measured by hand are those of the paper.

**The runs.** The public scenarios A11 and A12 (``legacy-trapezoid-ta`` and
``legacy-trapezoid-triceps``) with the rate of the descending tract held constant for 12 s at
the value that gives 5, 10 and 20% of the maximal torque of the model, seeds 1 to 5. Each level and
seed is one run of ``remoto run``.

**The maximum** (``--maximum``). By default the 100% in A12 is the maximal contraction of the whole pool,
the definition of section 46 of ``MODEL-NOTES.md``: 355.21 N·m. The pool of A11 has none: its 100% is
the torque with the tract at 2000 spikes/s, 48.42 N·m, where 38 to 44 of its 50 FF units fire. With
``--maximum 250`` the 100% is the torque with the tract at 250 spikes/s, 17.46 and 173.31 N·m, which
leaves most of the fast units silent: a level in % of it is 0.36 of that level in A11 and 0.49 in A12.
Each keeps its own records, runs and report.

These torques, and the rate of the tract at each level, are of the engine of 4.12.0. Until 4.11.0 they
were 51.33 and 346.89 N·m, and 18.97 and 180.7 with ``--maximum 250``: the first tables of section 21
were measured with the last two.

**The MUAPs** (``--muaps``):

- ``default``: the MUAP of the scenarios (configuration 24), the same in the four muscles;
- ``aidp``: the MUAP keys of the ReMoto_AIDP scenarios in the four muscles (issue #82): the
  ``AMP_EMG`` and ``DUR_EMG`` of the soleus of ``legacy-position-task``, a thickness of 18.4 mm and
  ``muapModel`` "fortran";
- ``aidp-ta-1.2`` and ``aidp-ta-1.4``: these with the ``DUR_EMG`` of the tibialis anterior alone
  multiplied by 1.2 and by 1.4 (run in the tibialis anterior only);
- ``aidp-drawn``: the keys of ``aidp`` with the positions of the units drawn again in each seed
  (``muDistribution`` 2, as the ReMoto_AIDP scenarios do), in place of the preset points of A11 and
  A12 (issue #149; not in the defaults).

**What it replicates, and what it does not.** With ``aidp`` the soleus and the lateral
gastrocnemius fall inside the spread of the people. The order of the muscles of the people, the
tibialis anterior the lowest, comes out only with ``aidp-ta-1.4``, a duration taken from these same
data: a fit, not a validation. The ratio of the MUAPs of the people (1.2) is not enough. In A11 and
A12 the positions of the units are a preset of the configuration and the same in every seed, so the
spread between seeds is smaller than that between people; ``aidp-drawn`` draws them again. Why the
tibialis anterior starts above the soleus with the same MUAP, and why the authors chose 1.4 for
it, is in section 21.1.

**The measures**, with the processing of the study (``emg_periodogram``):

- the EMG: ``emg-raw-<muscle>`` (without the noise and the filter of the amplifier) from 2 to 12
  s, through a zero-phase band-pass of 20 to 1000 Hz of order 4 and zero-phase notches of quality
  30 at ``DE_FREITAS_NOTCHES_HZ`` (the study gives neither the order nor the quality), one
  periodogram with a Hamming window, and the median frequency between 20 and 1000 Hz by the rule of
  ``medfreq`` of MATLAB (``centred=True``), with the mean frequency in the same band;
- the MUAPs, at the highest level: the two units that the scenario stores per type of motor unit
  (``emg-raw-mu-<muscle>-<unit>``; at these levels only the S units fire). The first MUAP of each
  that overlaps no other is cut from 30 ms before to 45 ms after the discharge, the window of the
  spike-triggered average of the study; its median frequency is taken after the band-pass and the
  notches, its duration without them: from the first to the last sample whose distance to the
  baseline (the median of the first and of the last 5 ms) reaches 5% of the peak;
- the people (``people``), as the study measured them: the recordings and the MUAPs as published,
  already through the filters of the study, each in one periodogram of the whole of it (30 s or
  75 ms) without another filter, and the same median frequency and duration; the median frequency
  of the EMG on its first 10 s too, the length of the windows of ReMoto.

The defaults are 90 runs; on a desktop of 12 threads, one at a time, a run of the tibialis anterior
takes about 50 s and one of the triceps surae about 110 s, about 1 h 45 min in all. It needs
pyremoto with the extra ``analysis`` (SciPy) and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the
repository).
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import shutil
import statistics
import sys
import time
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import DE_FREITAS_NOTCHES_HZ, Run, Scenario, emg_periodogram, run_local  # noqa: E402
from pyremoto.datasets.defreitas2024 import load_defreitas2024  # noqa: E402

SCENARIOS = Path(__file__).resolve().parents[2] / "scenarios"
DURATION_MS = 12000.0
WINDOW_MS = (2000.0, 12000.0)
BAND_HZ = (20.0, 1000.0)
FS_HZ = 20000.0
BEFORE, AFTER = 600, 900  # samples: 30 ms before and 45 ms after the discharge
AIDP_THICKNESS_MM = 18.4

# group: base scenario, descending tract, muscles
GROUPS = {
    "ta": ("legacy-trapezoid-ta", "CM_flex", ("TA",)),
    "triceps": ("legacy-trapezoid-triceps", "CM_ext", ("SOL", "MG", "LG")),
}
# maximum, group: the torque that is 100% (N·m), the tract rate (spikes/s) of each level
MAXIMA = {
    "whole": {"ta": (48.42, {5: 127.395, 10: 151.194, 20: 195.173}),
              "triceps": (355.21, {5: 86.681, 10: 103.359, 20: 130.406})},
    "250": {"ta": (17.46, {5: 106.361, 10: 120.334, 20: 138.598}),
            "triceps": (173.31, {5: 76.03, 10: 86.226, 20: 102.634})},
}
CALIBRATED_SINCE = "inj1"  # the last suffix of the engine of 4.12.0, which the calibration was made with
MUAPS = {"default": None, "aidp": 1.0, "aidp-ta-1.2": 1.2, "aidp-ta-1.4": 1.4, "aidp-drawn": 1.0}
DRAWN = {"aidp-drawn"}  # the positions of the units drawn in each seed (muDistribution 2)
DEFAULT_MUAPS = ["default", "aidp", "aidp-ta-1.2", "aidp-ta-1.4"]

# de Freitas and Kohn (2024), from the published data: the median frequency of the EMG (Hz) at each
# level, mean and SD of 20 people; of the MUAPs, the median frequency (Hz) and the duration at 5%
# of the peak (ms), mean and SD, the mean duration measured by hand in the paper and the number of
# MUAPs. `people` computes them again from the data and says whether each matches (people.json).
PEOPLE_EMG = {
    "SOL": {5: (121.4, 18.6), 10: (120.3, 21.2), 20: (130.3, 23.0)},
    "MG": {5: (122.9, 20.9), 10: (124.9, 20.4), 20: (135.7, 28.0)},
    "LG": {5: (133.5, 23.0), 10: (136.1, 25.9), 20: (141.1, 35.5)},
    "TA": {5: (96.5, 15.2), 10: (97.6, 18.0), 20: (99.8, 19.6)},
}
PEOPLE_MUAP = {
    "SOL": ((147.6, 45.6), (10.5, 3.0), 14.4, 101),
    "MG": ((139.5, 43.0), (10.4, 3.5), 14.0, 75),
    "LG": ((140.9, 50.8), (11.3, 4.4), 14.8, 69),
    "TA": ((102.7, 17.6), (12.9, 3.3), 17.0, 49),
}


def scenario(group: str, muap: str, level: int, maximum: str = "whole") -> Scenario:
    """A11 or A12 with the tract constant at the rate of the level, and the MUAP asked for."""
    base, tract, muscles = GROUPS[group]
    rates = MAXIMA[maximum][group][1]
    s = Scenario.load(SCENARIOS / f"{base}.json")
    s.duration_ms = DURATION_MS
    s.table("CONFIGURATION").set({"TFIN": DURATION_MS})
    if s.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0,
                                           "TFIN": DURATION_MS, "AMP": rates[level], "WIDTH": 0},
                                          CD_NUCLEUS="DT", CD_NEURON_TYPE=tract) != 1:
        raise SystemExit(f"{base} has no signal of the tract {tract}")
    s.table("NEURON_TYPE").set({"MEAN": 0}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    if MUAPS[muap] is not None:
        aidp_keys(s, muscles, MUAPS[muap])
    if muap in DRAWN:
        s.settings["muDistribution"] = 2
    return s


def aidp_keys(s: Scenario, muscles: tuple[str, ...], ta_factor: float) -> None:
    """The MUAP keys of the ReMoto_AIDP scenarios (issue #82), the DUR_EMG of the TA times ``ta_factor``."""
    aidp = Scenario.load(SCENARIOS / "legacy-position-task.json")
    for row in aidp.table("MOTORUNIT_TYPE").rows(CD_NUCLEUS="SOL"):
        for m in muscles:
            k = ta_factor if m == "TA" else 1.0
            values = {"AMP_EMG1": row["AMP_EMG1"], "AMP_EMG2": row["AMP_EMG2"],
                      "DUR_EMG1": round(row["DUR_EMG1"] * k, 6), "DUR_EMG2": round(row["DUR_EMG2"] * k, 6)}
            if s.table("MOTORUNIT_TYPE").set(values, CD_NUCLEUS=m, CD_MOTORUNIT_TYPE=row["CD_MOTORUNIT_TYPE"]) != 1:
                raise SystemExit(f"MOTORUNIT_TYPE has no row {m} {row['CD_MOTORUNIT_TYPE']}")
    for m in muscles:
        if s.table("MISCELLANEOUS").set({"VALUE": AIDP_THICKNESS_MM}, PROPERTY=f"thickness{m}") != 1:
            raise SystemExit(f"MISCELLANEOUS has no thickness{m}")
    model = dict(s.settings.get("muapModel", {}))
    model.update({m: "fortran" for m in muscles})
    s.settings["muapModel"] = model


def emg_measures(run: Run, muscle: str) -> dict:
    sp = emg_periodogram(run.series(f"emg-raw-{muscle}"), *WINDOW_MS, notch_hz=DE_FREITAS_NOTCHES_HZ)
    return {"mdf_hz": sp.median_frequency(BAND_HZ, centred=True), "mnf_hz": sp.mean_frequency(BAND_HZ)}


def isolated_muap(x: np.ndarray) -> np.ndarray | None:
    """The first MUAP that overlaps no other, in 1 s of zeros with its discharge at sample 10000.

    The MUAP of ReMoto is exactly zero outside its support, which starts at the discharge. The
    stretches that are not zero are split by more than 0.5 ms of zeros (a sample can fall exactly on
    a zero of the curve, inside the MUAP); the commonest length is that of a MUAP alone.
    """
    nz = np.flatnonzero(x != 0.0)
    if nz.size == 0:
        return None
    breaks = np.flatnonzero(np.diff(nz) > 10)
    starts, ends = np.r_[nz[0], nz[breaks + 1]], np.r_[nz[breaks], nz[-1]]
    lengths = ends - starts
    common = int(np.bincount(lengths).argmax())
    good = np.flatnonzero((np.abs(lengths - common) <= 2) & (starts > 0) & (ends < x.size - 1))
    if good.size == 0:
        return None
    stretch = x[starts[good[0]]:ends[good[0]] + 1]
    z = np.zeros(20001)
    z[10000:10000 + stretch.size] = stretch
    return z


def duration_ms(x: np.ndarray, fraction: float = 0.05) -> float:
    edge = int(round(0.005 * FS_HZ))
    a = np.abs(x - np.median(np.r_[x[:edge], x[-edge:]]))
    idx = np.flatnonzero(a >= fraction * a.max())
    return float((idx[-1] - idx[0]) / FS_HZ * 1000.0)


def muap_measures(run: Run, muscle: str) -> list[dict]:
    band = signal.butter(4, BAND_HZ, btype="band", fs=FS_HZ, output="sos")
    out = []
    for name in sorted(n for n in run if n.startswith(f"emg-raw-mu-{muscle}-")):
        z = isolated_muap(np.asarray(run.series(name).values, float))
        if z is None:
            continue  # the unit did not fire
        filtered = signal.sosfiltfilt(band, z)
        for f0 in DE_FREITAS_NOTCHES_HZ:
            b, a = signal.iirnotch(f0, 30.0, fs=FS_HZ)
            filtered = signal.filtfilt(b, a, filtered)
        cut = slice(10000 - BEFORE, 10000 + AFTER + 1)
        t = np.arange(BEFORE + AFTER + 1) / FS_HZ * 1000.0
        sp = emg_periodogram((t, filtered[cut]), 0.0, t[-1], bandpass_hz=None)
        out.append({"unit": int(name.rsplit("-", 1)[1]), "mdf_hz": sp.median_frequency(BAND_HZ, centred=True),
                    "duration_ms": duration_ms(z[cut])})
    return out


def record_name(group: str, muap: str, level: int, seed: int) -> str:
    return f"{group}-{muap}-l{level}-s{seed}"


def cases(args) -> list[tuple[str, str, int, int]]:
    out = []
    for group in args.groups:
        for muap in args.muaps:
            if muap.startswith("aidp-ta") and group != "ta":
                continue
            out += [(group, muap, level, seed) for level in args.levels for seed in args.seeds]
    return out


def current(path: Path) -> dict:
    """The record in ``path``, if its engine is one the calibration above is for (4.12.0 or later).

    A record of an earlier engine has other commands and is in % of another torque.
    """
    record = json.loads(path.read_text(encoding="utf-8"))
    if CALIBRATED_SINCE not in (record.get("engine") or "").split("-"):
        raise SystemExit(f"{path} is of an engine before 4.12.0, and the calibration of this example is not for it: "
                         "use another --out, or run with a jar of 4.12.0 or later")
    return record


def run(args) -> None:
    folder = Path(args.out)
    records = folder / f"records-{args.maximum}"
    records.mkdir(parents=True, exist_ok=True)
    top = max(args.levels)
    for group, muap, level, seed in cases(args):
        name = record_name(group, muap, level, seed)
        record = records / f"{name}.json"
        if record.exists():
            current(record)
            continue
        print(name, flush=True)
        muscles, max_torque = GROUPS[group][2], MAXIMA[args.maximum][group][0]
        result = run_local(scenario(group, muap, level, args.maximum), folder / f"runs-{args.maximum}" / name, seed=seed,
                           jar=args.jar, java=args.java)
        torque = result.series("torque")
        inside = (torque.times_ms >= WINDOW_MS[0]) & (torque.times_ms <= WINDOW_MS[1])
        data = {"group": group, "muap": muap, "level_pct": level, "seed": seed,
                "engine": result.manifest.get("engineVersion"),
                "torque_pct": 100.0 * abs(float(np.mean(torque.values[inside]))) / max_torque,
                "emg": {m: emg_measures(result, m) for m in muscles},
                "muaps": {m: muap_measures(result, m) for m in muscles} if level == top else {}}
        record.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
        if not args.keep_runs:
            shutil.rmtree(folder / f"runs-{args.maximum}" / name, ignore_errors=True)


def mean_sd(values: list[float]) -> str:
    if not values:
        return ""
    sd = statistics.stdev(values) if len(values) > 1 else 0.0
    return f"{statistics.mean(values):.1f} ± {sd:.1f}"


def report(args) -> None:
    folder = Path(args.out)
    kept = folder / f"records-{args.maximum}"
    records = [current(p) for p in sorted(kept.glob("*.json"))]
    if not records:
        raise SystemExit(f"no records in {kept}: run first")
    muaps = [m for m in MUAPS if any(r["muap"] == m for r in records)]
    emg_rows, muap_rows = [], []
    for r in records:
        for m, v in r["emg"].items():
            emg_rows.append({"muscle": m, "muap": r["muap"], "level_pct": r["level_pct"], "seed": r["seed"],
                             "torque_pct": r["torque_pct"], **v})
        for m, units in r["muaps"].items():
            muap_rows += [{"muscle": m, "muap": r["muap"], "seed": r["seed"], **u} for u in units]
    for name, rows in ((f"emg-{args.maximum}.csv", emg_rows), (f"muaps-{args.maximum}.csv", muap_rows)):
        if rows:
            with (folder / name).open("w", newline="", encoding="utf-8") as fh:
                w = csv.DictWriter(fh, fieldnames=list(rows[0]))
                w.writeheader()
                w.writerows(rows)

    engines = sorted({r["engine"] for r in records})
    seeds = sorted({r["seed"] for r in records})
    lines = ["# The spectrum of the EMG of the four muscles of the ankle against de Freitas and Kohn (2024)\n",
             f"ReMoto: A11 and A12 with a constant command, seeds {seeds}, engine {', '.join(engines)}; "
             "people: 20 (the EMG), and 294 MUAPs of 20, 10 per muscle. Mean ± standard deviation.\n",
             "The median frequency of the EMG (Hz):\n",
             "| muscle | level | people | " + " | ".join(muaps) + " |",
             "|---|---|---|" + "---|" * len(muaps)]
    for m in PEOPLE_EMG:
        for level in sorted({r["level_pct"] for r in emg_rows}):
            cells = [mean_sd([x["mdf_hz"] for x in emg_rows
                              if x["muscle"] == m and x["muap"] == u and x["level_pct"] == level]) for u in muaps]
            if any(cells):
                mean, sd = PEOPLE_EMG[m][level]
                lines.append(f"| {m} | {level}% | {mean:.1f} ± {sd:.1f} | " + " | ".join(cells) + " |")
    lines += ["\nThe MUAPs at the highest level: the median frequency (Hz); the duration at 5% of the peak (ms):\n",
              "| muscle | people | " + " | ".join(muaps) + " |", "|---|---|" + "---|" * len(muaps)]
    for m, ((fm, fs), (dm, ds), hand, n) in PEOPLE_MUAP.items():
        cells = []
        for u in muaps:
            g = [x for x in muap_rows if x["muscle"] == m and x["muap"] == u]
            cells.append(f"{mean_sd([x['mdf_hz'] for x in g])}; {mean_sd([x['duration_ms'] for x in g])} (n = {len(g)})"
                         if g else "")
        if any(cells):
            lines.append(f"| {m} | {fm:.1f} ± {fs:.1f}; {dm:.1f} ± {ds:.1f} (by hand {hand:.1f}; n = {n}) | "
                         + " | ".join(cells) + " |")
    torque = {(r["group"], r["level_pct"]): [] for r in records}
    for r in records:
        torque[(r["group"], r["level_pct"])].append(r["torque_pct"])
    lines.append("\nThe torque from 2 to 12 s, in % of the maximal torque of the model: "
                 + "; ".join(f"{g} at {lv}%: {statistics.mean(v):.2f}" for (g, lv), v in sorted(torque.items())) + ".")
    (folder / f"report-{args.maximum}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


PEOPLE_NAMES = {"SO": "SOL", "MG": "MG", "LG": "LG", "TA": "TA"}  # the dataset names the soleus SO


def summary(values: list[float]) -> dict:
    return {"mean": statistics.mean(values), "sd": statistics.stdev(values) if len(values) > 1 else 0.0,
            "n": len(values)}


def people(args) -> None:
    """The values of the people from the published data, in ``people.json``, against the constants."""
    if not args.defreitas:
        raise SystemExit("people needs --defreitas, the folder where EMG_data.zip was downloaded")
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    start = time.perf_counter()
    emg = []
    for rec in load_defreitas2024(args.defreitas, part="emg"):
        x = rec.series["emg"]
        half_step = 500.0 / rec.rate_hz
        whole = emg_periodogram(x, 0.0, float(x.times_ms[-1]), bandpass_hz=None)
        first = emg_periodogram(x, 0.0, 10000.0 - half_step, bandpass_hz=None)
        emg.append({"participant": int(rec.subject), "muscle": PEOPLE_NAMES[rec.muscle],
                    "level_pct": rec.info["level_pct"], "samples": int(x.values.size),
                    "mdf_hz": whole.median_frequency(BAND_HZ, centred=True),
                    "mnf_hz": whole.mean_frequency(BAND_HZ),
                    "mdf_first_10_s_hz": first.median_frequency(BAND_HZ, centred=True)})
    muaps = []
    for rec in load_defreitas2024(args.defreitas, part="muaps"):
        x = rec.series["muap"]
        if rec.rate_hz != FS_HZ:
            raise SystemExit(f"{rec.source}: {rec.rate_hz} Hz, not the {FS_HZ:g} Hz of the durations here")
        sp = emg_periodogram(x, 0.0, float(x.times_ms[-1]), bandpass_hz=None)
        muaps.append({"participant": int(rec.subject), "muscle": PEOPLE_NAMES[rec.muscle], "muap": rec.info["muap"],
                      "mdf_hz": sp.median_frequency(BAND_HZ, centred=True),
                      "duration_5pct_ms": duration_ms(x.values, 0.05), "duration_1pct_ms": duration_ms(x.values, 0.01)})
    seconds = time.perf_counter() - start

    out_emg = {m: {str(lv): {k: summary([r[k] for r in emg if r["muscle"] == m and r["level_pct"] == lv])
                             for k in ("mdf_hz", "mnf_hz", "mdf_first_10_s_hz")} for lv in (5, 10, 20)}
               for m in PEOPLE_EMG}
    out_muap = {}
    for m, (_, _, hand, _) in PEOPLE_MUAP.items():
        g = [r for r in muaps if r["muscle"] == m]
        out_muap[m] = {"muaps": len(g), "participants": len({r["participant"] for r in g}),
                       **{k: summary([r[k] for r in g]) for k in ("mdf_hz", "duration_5pct_ms", "duration_1pct_ms")},
                       "duration_by_hand_ms_paper": hand}
    mdf_means = {m: [out_emg[m][str(lv)]["mdf_hz"]["mean"] for lv in (5, 10, 20)] for m in out_emg}
    shift_10_s = [out_emg[m][str(lv)]["mdf_first_10_s_hz"]["mean"] - out_emg[m][str(lv)]["mdf_hz"]["mean"]
                  for m in out_emg for lv in (5, 10, 20)]
    triceps = statistics.mean(out_muap[m]["duration_5pct_ms"]["mean"] for m in ("SOL", "MG", "LG"))
    rms_to_hand = {k: math.sqrt(statistics.mean((out_muap[m][k]["mean"] - out_muap[m]["duration_by_hand_ms_paper"]) ** 2
                                                for m in out_muap)) for k in ("duration_1pct_ms", "duration_5pct_ms")}
    matrix = {
        "emg_mdf_range_hz": {m: [min(v), max(v)] for m, v in mdf_means.items()},
        "emg_mdf_range_all_hz": [min(min(v) for v in mdf_means.values()), max(max(v) for v in mdf_means.values())],
        "muap_mdf_range_hz": [min(v["mdf_hz"]["mean"] for v in out_muap.values()),
                              max(v["mdf_hz"]["mean"] for v in out_muap.values())],
        "muap_duration_5pct_range_ms": [min(v["duration_5pct_ms"]["mean"] for v in out_muap.values()),
                                        max(v["duration_5pct_ms"]["mean"] for v in out_muap.values())],
        "muaps": len(muaps), "participants_with_muaps": len({r["participant"] for r in muaps}),
        "participants_with_muaps_per_muscle": {m: v["participants"] for m, v in out_muap.items()},
        "emg_participants": len({r["participant"] for r in emg}),
        "emg_mdf_first_10_s_shift_hz": [min(shift_10_s), max(shift_10_s)],
        "muap_duration_5pct_ta_over_triceps": out_muap["TA"]["duration_5pct_ms"]["mean"] / triceps,
        "muap_duration_rms_to_hand_ms": rms_to_hand}

    checks = []
    for m, levels in PEOPLE_EMG.items():
        for lv, (mean, sd) in levels.items():
            got = out_emg[m][str(lv)]["mdf_hz"]
            checks += [(f"PEOPLE_EMG {m} {lv}% MDF mean (Hz)", mean, got["mean"]),
                       (f"PEOPLE_EMG {m} {lv}% MDF SD (Hz)", sd, got["sd"])]
    for m, ((fm, fs), (dm, ds), _, n) in PEOPLE_MUAP.items():
        got = out_muap[m]
        checks += [(f"PEOPLE_MUAP {m} MDF mean (Hz)", fm, got["mdf_hz"]["mean"]),
                   (f"PEOPLE_MUAP {m} MDF SD (Hz)", fs, got["mdf_hz"]["sd"]),
                   (f"PEOPLE_MUAP {m} duration at 5% mean (ms)", dm, got["duration_5pct_ms"]["mean"]),
                   (f"PEOPLE_MUAP {m} duration at 5% SD (ms)", ds, got["duration_5pct_ms"]["sd"]),
                   (f"PEOPLE_MUAP {m} MUAPs", n, got["muaps"])]
    constants = [{"constant": name, "value": c, "data": d, "matches": f"{c:.1f}" == f"{d:.1f}"}
                 for name, c, d in checks]

    result = {
        "dataset": "defreitas2024",
        "source": "de Freitas and Kohn (2024), PLOS ONE 19(4):e0302632; data OSF 10.17605/OSF.IO/MXTQG (CC BY 4.0), "
                  "EMG_data.zip, checked against datasets/defreitas2024.md and read in place",
        "condition": {
            "emg": f"{len(emg)} recordings of the interference pattern, {matrix['emg_participants']} participants, "
                   "SO (here SOL), MG, LG and TA at 5, 10 and 20% MVC, 30 s at 20 kHz as published (band-pass of "
                   "20 to 1000 Hz and notches at 60 to 900 Hz by the authors); one periodogram of the whole "
                   "recording with a symmetric Hamming window and no other filter (emg_periodogram with "
                   "bandpass_hz=None); MDF = median_frequency((20, 1000), centred=True), the rule of medfreq of "
                   "MATLAB; MNF in the same band; the first 10 s alike; mean and SD (n - 1) over the participants",
            "muaps": f"{len(muaps)} surface MUAPs of 75 ms (1501 samples at 20 kHz), spike-triggered averages "
                     "from 30 ms before to 45 ms after each discharge, as published; MDF as for the EMG, in one "
                     "periodogram of the 75 ms; duration from the first to the last sample whose distance to the "
                     "baseline (the median of the first and of the last 5 ms) reaches 5% (and 1%) of the peak; "
                     "mean and SD (n - 1) over the MUAPs of each muscle; the duration by hand is that of the paper",
        },
        "emg": out_emg, "muaps": out_muap, "matrix": matrix, "constants": constants,
        "per_recording": {"emg": emg, "muaps": muaps}, "seconds": round(seconds, 1)}
    (folder / "people.json").write_text(json.dumps(result, indent=1) + "\n", encoding="utf-8")

    print(f"de Freitas and Kohn (2024): {len(emg)} recordings of the EMG and {len(muaps)} MUAPs read and "
          f"measured in {seconds:.0f} s")
    for c in constants:
        print(f"  {c['constant']}: {c['value']:g}, the data {c['data']:.3f}: "
              + ("matches" if c["matches"] else "DIFFERS"))
    r = matrix
    print("The validity matrix: the MDF of the EMG, " + "; ".join(
        f"{m} {lo:.1f} to {hi:.1f}" for m, (lo, hi) in r["emg_mdf_range_hz"].items())
        + f" Hz ({r['emg_mdf_range_all_hz'][0]:.1f} to {r['emg_mdf_range_all_hz'][1]:.1f}); the MUAPs, "
        f"{r['muap_mdf_range_hz'][0]:.1f} to {r['muap_mdf_range_hz'][1]:.1f} Hz and "
        f"{r['muap_duration_5pct_range_ms'][0]:.1f} to {r['muap_duration_5pct_range_ms'][1]:.1f} ms at 5% of the "
        f"peak, {r['muaps']} MUAPs of {r['participants_with_muaps']} participants "
        f"({', '.join(f'{m} {n}' for m, n in r['participants_with_muaps_per_muscle'].items())} per muscle).")
    differ = sum(not c["matches"] for c in constants)
    print(f"{len(constants) - differ} of {len(constants)} constants match the data; {folder / 'people.json'}")
    if differ:
        raise SystemExit(1)


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "report", "people"])
    p.add_argument("--out", required=True)
    p.add_argument("--defreitas", help="people: the folder where EMG_data.zip of de Freitas and Kohn was downloaded")
    p.add_argument("--groups", nargs="+", choices=list(GROUPS), default=list(GROUPS))
    p.add_argument("--muaps", nargs="+", choices=list(MUAPS), default=DEFAULT_MUAPS)
    p.add_argument("--levels", type=int, nargs="+", choices=[5, 10, 20], default=[5, 10, 20])
    p.add_argument("--seeds", type=int, nargs="+", default=[1, 2, 3, 4, 5])
    p.add_argument("--maximum", choices=list(MAXIMA), default="whole",
                   help="the 100%% of ReMoto: the whole pool active (in A11 the tract at 2000 spikes/s), or the tract at 250 (%(default)s)")
    p.add_argument("--keep-runs", action="store_true")
    p.add_argument("--jar")
    p.add_argument("--java")
    args = p.parse_args(argv)
    {"run": run, "report": report, "people": people}[args.command](args)


if __name__ == "__main__":
    main()
