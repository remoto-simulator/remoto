"""The decomposition of pyremoto against the true discharges of a run (issue #165; "The EMG of a grid of
electrodes" in ``MODEL-NOTES.md``).

Running this file simulates steady contractions of the tibialis anterior, makes the EMG of a grid of
64 electrodes over it from the discharges of the run (``pyremoto.hdemg``), decomposes that EMG with
``pyremoto.decomposition`` and scores the units found against the true discharges:

    python python/examples/grid_emg_decomposition.py --out results/grid-emg

The contraction is A19 (``maximal-contraction-ta``, the tibialis anterior with the keys of
issue #159) as release 4.14.0 has it, with its tract at the constant rate of each level of section 15.2 (10% 153.0, 30% 231.6
and 50% 278.6 spikes/s), for ``--seconds`` (12 by default); the EMG is decomposed from 2 s to the end,
at 2048 Hz, with the settings of MUedit that the files of Avrillon et al. (2024) give (those of
``decompose``). ``--levels``, ``--seeds`` and ``--snr`` choose the runs; ``--runs DIR`` keeps them
(and reuses those already there).

A unit of the run and a unit found are paired one to one (the Hungarian assignment on the rate of
agreement, RoA, at the lag of up to 15 ms that gives the most common discharges), and a pair is a
match from a RoA of 0.3. For each match, the sensitivity is the common discharges over those of the
unit of the run in the window, the precision the common discharges over those of the unit found.
It writes ``units.csv``, one line per unit of the run that fired in the window (its type, depth,
fibres, discharges and its pair), ``found.csv``, one line per unit found (its discharges, SIL, CoV, its
pair and the unit of the run it agrees with most, paired or not), and ``levels.csv``, one line per
run, and prints the totals.

The public scenario was made again with version 5 of the profile of the ankle (issue #194): its tract has
1800 axons, and not 400, and these rates would be far above the levels they stand for. So this file makes
the former scenario from the legacy one.
"""

from __future__ import annotations

import argparse
import csv
import time
from pathlib import Path

import numpy as np

from pyremoto import Run, Scenario, run_local
from pyremoto.decomposition import agreement, common_discharges, decompose, rate_of_agreement
from pyremoto.hdemg import grid_emg

SCENARIOS = Path(__file__).resolve().parents[2] / "scenarios"
LEVELS = {10: 153.0, 30: 231.6, 50: 278.6}
#: the twitch tensions of A19 in release 4.14.0, from the first to the last unit of each type (section 23.6 of the model notes)
TWITCH = {"S": (0.008, 0.9025), "FR": (0.9025, 1.0087), "FF": (1.0087, 1.1414)}
MATCH = 0.3
FROM_MS = 2000.0


def scenario(level: int, seconds: float) -> Scenario:
    s = Scenario.load(SCENARIOS / "legacy-trapezoid-ta.json")
    ms = seconds * 1000.0
    s.duration_ms = ms
    s.settings["tractSizeWeight"] = {"TA": 1.75}
    s.table("CONFIGURATION").set({"TFIN": ms})
    command = {"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0, "TFIN": ms, "AMP": LEVELS[level], "WIDTH": 0}
    changed = [s.table("DESCENDING_COMMANDS").set(command, CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_flex"),
               s.table("NEURON_TYPE").set({"MEAN": 0, "DISTRIBUTION": "P"}, CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_flex")]
    changed += [s.table("MOTORUNIT_TYPE").set({"TWITCH_TENSION1": first, "TWITCH_TENSION2": last}, CD_NUCLEUS="TA", CD_MOTORUNIT_TYPE=kind)
                for kind, (first, last) in TWITCH.items()]
    if changed != [1] * 5:
        raise SystemExit(f"a change of A19 did not find its one row: {changed}")
    return s


def simulate(level: int, seed: int, seconds: float, runs: Path) -> Run:
    folder = runs / f"ta-{level}-s{seed}"
    if not (folder / "manifest.json").exists():
        run_local(scenario(level, seconds), folder, seed=seed)
    return Run(folder)


def score(run: Run, level: int, seed: int, snr_db: float | None) -> tuple[dict, list[dict], list[dict]]:
    g = grid_emg(run, "TA", from_ms=FROM_MS, snr_db=snr_db, seed=seed)
    t0 = time.perf_counter()
    d = decompose(g.emg, g.rate_hz)
    seconds = time.perf_counter() - t0
    active = g.active(minimum=2)
    reference = [g.discharges[i] for i in active]
    a = agreement(d.discharges, reference)
    pair = {j: (i, roa, lag) for i, j, roa, lag in a.pairs}
    table = {int(r["unidade"]): r for r in run.table("table-motor-units-TA")}
    units, sens, prec = [], [], []
    for j, u in enumerate(active):
        true = reference[j]
        row = {"level_pct": level, "seed": seed, "snr_db": snr_db, "unit": g.units[u],
               "type": table[g.units[u]]["tipo"], "depth_mm": g.depth_mm[u], "fibres": int(g.fibres[u]),
               "discharges": len(true), "rate_hz": round(len(true) / (g.emg.shape[1] / g.rate_hz), 2),
               "peak_to_peak_uv": round(1000 * float(np.ptp(g.muaps[u], axis=1).max()), 2),
               "roa": 0.0, "sensitivity": "", "precision": "", "lag_samples": ""}
        if j in pair and pair[j][1] >= MATCH:
            i, roa, lag = pair[j]
            common, _ = common_discharges(true, d.discharges[i], tolerance=1, max_lag=31)
            row.update(roa=round(roa, 4), sensitivity=round(common / len(true), 4),
                       precision=round(common / len(d.discharges[i]), 4), lag_samples=lag)
            sens.append(common / len(true))
            prec.append(common / len(d.discharges[i]))
        units.append(row)
    found = []
    paired = {i: j for j, (i, roa, _) in pair.items() if roa >= MATCH}
    seconds_emg = g.emg.shape[1] / g.rate_hz
    for i, spikes in enumerate(d.discharges):
        roa_all = [rate_of_agreement(spikes, t, tolerance=1, max_lag=31)[0] for t in reference]
        best = int(np.argmax(roa_all)) if roa_all else -1
        found.append({"level_pct": level, "seed": seed, "snr_db": snr_db, "found": i,
                      "discharges": len(spikes), "rate_hz": round(len(spikes) / seconds_emg, 2),
                      "sil": round(float(d.sil[i]), 4), "cov": round(float(d.cov[i]), 4),
                      "pair_unit": g.units[active[paired[i]]] if i in paired else "",
                      "pair_roa": round(pair[paired[i]][1], 4) if i in paired else "",
                      "best_unit": g.units[active[best]] if best >= 0 else "",
                      "best_roa": round(roa_all[best], 4) if best >= 0 else "",
                      "best_paired_elsewhere": best >= 0 and best in pair and pair[best][0] != i
                      and pair[best][1] >= MATCH})
    matched = [r for r in units if r["roa"] >= MATCH]
    summary = {"level_pct": level, "seed": seed, "snr_db": snr_db, "fired": len(active), "found": d.found,
               "kept": d.units, "matched": len(matched), "roa90": sum(r["roa"] >= 0.9 for r in matched),
               "median_roa": round(float(np.median([r["roa"] for r in matched])), 4) if matched else "",
               "median_sensitivity": round(float(np.median(sens)), 4) if sens else "",
               "median_precision": round(float(np.median(prec)), 4) if prec else "",
               "false_units": d.units - len(matched), "noise_uv": round(1000 * g.noise_mv, 3),
               "decompose_s": round(seconds, 1)}
    return summary, units, found


def main(argv=None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--runs", type=Path)
    p.add_argument("--levels", type=int, nargs="+", default=list(LEVELS))
    p.add_argument("--seeds", type=int, nargs="+", default=[1])
    p.add_argument("--seconds", type=float, default=12.0)
    p.add_argument("--snr", type=float, nargs="+", default=[20.0])
    a = p.parse_args(argv)
    a.out.mkdir(parents=True, exist_ok=True)
    runs = a.runs or a.out / "runs"
    levels, units, found = [], [], []
    for level in a.levels:
        for seed in a.seeds:
            run = simulate(level, seed, a.seconds, runs)
            for snr in a.snr:
                s, u, f = score(run, level, seed, snr)
                levels.append(s)
                units.extend(u)
                found.extend(f)
                print(", ".join(f"{k} {v}" for k, v in s.items()), flush=True)
    for name, table in (("levels.csv", levels), ("units.csv", units), ("found.csv", found)):
        with open(a.out / name, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=list(table[0]))
            w.writeheader()
            w.writerows(table)
    fired = sum(r["fired"] for r in levels)
    matched = [r for r in units if r["roa"] >= MATCH]
    print(f"{len(matched)} of {fired} units that fired were found (RoA >= {MATCH}); "
          f"median RoA {np.median([r['roa'] for r in matched]):.3f}, sensitivity "
          f"{np.median([r['sensitivity'] for r in matched]):.3f}, precision "
          f"{np.median([r['precision'] for r in matched]):.3f}; "
          f"{sum(r['false_units'] for r in levels)} units found with no unit of the run")


if __name__ == "__main__":
    main()
