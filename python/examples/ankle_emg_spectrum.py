"""The median frequency of the surface EMG and the surface MUAPs of the four muscles of the ankle at
5, 10 and 20% MVC, against de Freitas and Kohn (2024): the comparison of issue #97, with pyremoto.

Running this file replicates, in ReMoto, the measures of de Freitas and Kohn (2024, PLOS ONE
19(4):e0302632; data and code OSF MXTQG, CC BY 4.0, ``datasets/defreitas2024.md``) with the
processing of the study, and regenerates the tables of section 21 of ``MODEL-NOTES.md``:

    python python/examples/ankle_emg_spectrum.py run    --out results/ankle-emg-spectrum
    python python/examples/ankle_emg_spectrum.py report --out results/ankle-emg-spectrum

``run`` simulates what is missing and keeps one small JSON record per run (the measures, the seed,
the torque and the engine version); it can be stopped and started again, and it deletes each run
once measured unless ``--keep-runs`` (a run of the triceps surae takes about 0.25 GB). ``report``
reads the records and writes ``emg.csv``, ``muaps.csv`` and ``report.md``, with the values of the
people beside those of ReMoto.

**The people.** The surface EMG of the soleus, the medial and the lateral gastrocnemius and the
tibialis anterior of 20 people in isometric contractions of 30 s at 5, 10 and 20% MVC, and 294
surface MUAPs of 10 of them. The values below (``PEOPLE``) are computed from the published data with
the processing of the study, and equal those of the paper apart from four standard deviations that
the paper misprints (section 21).

**The runs.** The public scenarios A11 and A12 (``recruitment-ta-trapezoid`` and
``recruitment-triceps-trapezoid``) with the rate of the descending tract held constant for 12 s at
the value that gives 5, 10 and 20% of the maximal torque of the model (the calibration of section 15
of ``MODEL-NOTES.md``), seeds 1 to 5. Each level and seed is one run of ``remoto run``.

**The MUAPs** (``--muaps``):

- ``default``: the MUAP of the scenarios (configuration 24), the same in the four muscles;
- ``aidp``: the MUAP keys of the ``aidp-*`` scenarios in the four muscles (issue #82): the
  ``AMP_EMG`` and ``DUR_EMG`` of the soleus of ``aidp-position-task-s0``, a thickness of 18.4 mm and
  ``muapModel`` "fortran";
- ``aidp-ta-1.2`` and ``aidp-ta-1.4``: these with the ``DUR_EMG`` of the tibialis anterior alone
  multiplied by 1.2 and by 1.4 (run in the tibialis anterior only).

**What it replicates, and what it does not.** With ``aidp`` the soleus and the lateral
gastrocnemius fall inside the spread of the people. The order of the muscles of the people, the
tibialis anterior the lowest, comes out only with ``aidp-ta-1.4``, a duration taken from these same
data: a fit, not a validation. The ratio of the MUAPs of the people (1.2) is not enough. In A11 and
A12 the positions of the units are a preset of the configuration and the same in every seed, so the
spread between seeds is smaller than that between people.

**The measures**, with the processing of the study (``emg_periodogram``):

- the EMG: ``emg-bruto-<muscle>`` (without the noise and the filter of the amplifier) from 2 to 12
  s, through a zero-phase band-pass of 20 to 1000 Hz of order 4 and zero-phase notches of quality
  30 at ``DE_FREITAS_NOTCHES_HZ`` (the study gives neither the order nor the quality), one
  periodogram with a Hamming window, and the median frequency between 20 and 1000 Hz by the rule of
  ``medfreq`` of MATLAB (``centred=True``), with the mean frequency in the same band;
- the MUAPs, at the highest level: the two units that the scenario stores per type of motor unit
  (``emg-bruto-um-<muscle>-<unit>``; at these levels only the S units fire). The first MUAP of each
  that overlaps no other is cut from 30 ms before to 45 ms after the discharge, the window of the
  spike-triggered average of the study; its median frequency is taken after the band-pass and the
  notches, its duration without them: from the first to the last sample whose distance to the
  baseline (the median of the first and of the last 5 ms) reaches 5% of the peak.

The defaults are 90 runs; on a desktop of 12 threads, one at a time, a run of the tibialis anterior
takes about 50 s and one of the triceps surae about 110 s, about 1 h 45 min in all. It needs
pyremoto with the extra ``analysis`` (SciPy) and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the
repository).
"""

from __future__ import annotations

import argparse
import csv
import json
import shutil
import statistics
import sys
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import DE_FREITAS_NOTCHES_HZ, Run, Scenario, emg_periodogram, run_local  # noqa: E402

SCENARIOS = Path(__file__).resolve().parents[2] / "scenarios"
DURATION_MS = 12000.0
WINDOW_MS = (2000.0, 12000.0)
BAND_HZ = (20.0, 1000.0)
FS_HZ = 20000.0
BEFORE, AFTER = 600, 900  # samples: 30 ms before and 45 ms after the discharge
AIDP_THICKNESS_MM = 18.4

# group: base scenario, descending tract, muscles, maximal torque (N·m), tract rate (spikes/s) per level
GROUPS = {
    "ta": ("recruitment-ta-trapezoid", "CM_flex", ("TA",), 18.97,
           {5: 107.568, 10: 121.894, 20: 141.579}),
    "triceps": ("recruitment-triceps-trapezoid", "CM_ext", ("SOL", "MG", "LG"), 180.7,
                {5: 74.863, 10: 86.43, 20: 103.807}),
}
MUAPS = {"default": None, "aidp": 1.0, "aidp-ta-1.2": 1.2, "aidp-ta-1.4": 1.4}

# de Freitas and Kohn (2024), from the published data: the median frequency of the EMG (Hz) at each
# level, mean and SD of 20 people; of the MUAPs, the median frequency (Hz) and the duration at 5%
# of the peak (ms), mean and SD, and in brackets the mean duration measured by hand in the paper.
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


def scenario(group: str, muap: str, level: int) -> Scenario:
    """A11 or A12 with the tract constant at the rate of the level, and the MUAP asked for."""
    base, tract, muscles, _, rates = GROUPS[group]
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
    return s


def aidp_keys(s: Scenario, muscles: tuple[str, ...], ta_factor: float) -> None:
    """The MUAP keys of the aidp-* scenarios (issue #82), the DUR_EMG of the TA times ``ta_factor``."""
    aidp = Scenario.load(SCENARIOS / "aidp-position-task-s0.json")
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
    sp = emg_periodogram(run.series(f"emg-bruto-{muscle}"), *WINDOW_MS, notch_hz=DE_FREITAS_NOTCHES_HZ)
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
    for name in sorted(n for n in run.catalog if n.startswith(f"emg-bruto-um-{muscle}-")):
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


def run(args) -> None:
    folder = Path(args.out)
    (folder / "records").mkdir(parents=True, exist_ok=True)
    top = max(args.levels)
    for group, muap, level, seed in cases(args):
        name = record_name(group, muap, level, seed)
        record = folder / "records" / f"{name}.json"
        if record.exists():
            continue
        print(name, flush=True)
        _, _, muscles, max_torque, _ = GROUPS[group]
        result = run_local(scenario(group, muap, level), folder / "runs" / name, seed=seed,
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
            shutil.rmtree(folder / "runs" / name, ignore_errors=True)


def mean_sd(values: list[float]) -> str:
    if not values:
        return ""
    sd = statistics.stdev(values) if len(values) > 1 else 0.0
    return f"{statistics.mean(values):.1f} ± {sd:.1f}"


def report(args) -> None:
    folder = Path(args.out)
    records = [json.loads(p.read_text(encoding="utf-8")) for p in sorted((folder / "records").glob("*.json"))]
    if not records:
        raise SystemExit(f"no records in {folder / 'records'}: run first")
    muaps = [m for m in MUAPS if any(r["muap"] == m for r in records)]
    emg_rows, muap_rows = [], []
    for r in records:
        for m, v in r["emg"].items():
            emg_rows.append({"muscle": m, "muap": r["muap"], "level_pct": r["level_pct"], "seed": r["seed"],
                             "torque_pct": r["torque_pct"], **v})
        for m, units in r["muaps"].items():
            muap_rows += [{"muscle": m, "muap": r["muap"], "seed": r["seed"], **u} for u in units]
    for name, rows in (("emg.csv", emg_rows), ("muaps.csv", muap_rows)):
        if rows:
            with (folder / name).open("w", newline="", encoding="utf-8") as fh:
                w = csv.DictWriter(fh, fieldnames=list(rows[0]))
                w.writeheader()
                w.writerows(rows)

    engines = sorted({r["engine"] for r in records})
    seeds = sorted({r["seed"] for r in records})
    lines = ["# The spectrum of the EMG of the four muscles of the ankle against de Freitas and Kohn (2024)\n",
             f"ReMoto: A11 and A12 with a constant command, seeds {seeds}, engine {', '.join(engines)}; "
             "people: 20 (the EMG) and 294 MUAPs of 10 (the MUAPs). Mean ± standard deviation.\n",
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
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "report"])
    p.add_argument("--out", required=True)
    p.add_argument("--groups", nargs="+", choices=list(GROUPS), default=list(GROUPS))
    p.add_argument("--muaps", nargs="+", choices=list(MUAPS), default=list(MUAPS))
    p.add_argument("--levels", type=int, nargs="+", choices=[5, 10, 20], default=[5, 10, 20])
    p.add_argument("--seeds", type=int, nargs="+", default=[1, 2, 3, 4, 5])
    p.add_argument("--keep-runs", action="store_true")
    p.add_argument("--jar")
    p.add_argument("--java")
    args = p.parse_args(argv)
    (run if args.command == "run" else report)(args)


if __name__ == "__main__":
    main()
