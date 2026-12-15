"""Which parameter of a neuropathy moves which measure of the ankle exams, and which no measure sees:
the global sensitivity analysis of issue #131, with the screening of Morris and the indices of Sobol
of ``pyremoto.sensitivity``.

**The exams.** Two scenarios are built from ``projectfr-h-reflex-m-wave`` (seed, step of 0.05 ms and
model parameters as published):

- ``cmap``: a supramaximal pulse (25 mA, 1 ms) at 5 ms on the posterior tibial nerve (PTN) and on the
  common peroneal nerve (CPN), with the motoneurons of the tibialis anterior switched on: the M wave
  of the soleus and that of the tibialis anterior. 70 ms, since the slowest axon of the ranges below
  (5 m/s) needs 40 ms from the PTN to the end plate of the soleus.
- ``h``: the H reflex of the soleus alone. The pulse (20 mA at 5 ms on the PTN, above the threshold of
  every Ia afferent of the soleus and the lateral gastrocnemius, 9 to 18 mA) cannot reach the motor
  axons of the soleus, whose thresholds are raised to 1000 mA, so the EMG holds the reflex and no M
  wave, whatever the velocities: in ReMoto the M wave comes with the reflex or before it (the
  threshold of the reflex is 0.97 to 1.27 of that of the M wave, ``MODEL-NOTES.md``, section 14), and
  a slow M wave would overlap it. 200 ms, the slowest axon over the 0.8 m from the cord to the muscle.

Each response is measured from the pulse to the end of the run, with the baseline before the pulse,
by the functions of ``remoto sweep``: ``latency``, ``duration``, ``amp`` and ``area`` of the first
phase (Cardoso de Oliveira et al., 2022; issue #120), and ``p2p``.

**The parameters**, each the same in the soleus and in the tibialis anterior (a neuropathy of both
nerves), with the source of each range:

- ``loss``, the fraction of the motoneurons lost from the largest one down (``motoneuronLoss``,
  issue #80), and ``reinnervation``, the fraction of their fibres that the units that stay adopt
  (``reinnervation``, issue #91): 0 to 100 % in the muscle model of loss and collateral
  reinnervation of Sleutjes et al. (2023, J Neural Eng, doi:10.1088/1741-2552/acfe9d), the reference
  of issue #91; the loss stops at 90 %, so that every run keeps units to measure.
- ``velocity_mean`` and ``velocity_sd``, the truncated Gaussian of the conduction velocities of the
  motor axons (``axonVelocityDistribution``, issue #86): from the healthy subject to the slowest one
  of the three of the ``aidp-*`` scenarios (Cardoso de Oliveira, Watanabe and Kohn, 2022): mean 13
  to 48.5 m/s and standard deviation 3.3 to 7.5 m/s, truncated at 5 and 53 m/s, the lowest and the
  highest bound of the three.
- ``block``, the fraction of the axons that stay that is blocked, from the slowest one: 0 to 0.65,
  that of the subject with the block (``aidp-*-s2``) of the same study. It is the block as an exam
  measures it, the share of the M wave lost between a distal and a proximal stimulus, so the run
  gets ``axonConductionBlock`` = ``block`` × (1 − ``loss``): the block of the scenario counts over
  the whole pool from the slowest axon, which is that of the smallest unit, and the loss takes the
  largest ones, so over the whole pool a loss and a block that together reach 1 leave no unit (48 of
  the 120 runs of a first screening of Morris had no response).

The Ia afferents keep their velocities, as in the ``aidp-*`` scenarios.

**The seed.** In the Sobol design the seed of each run is a factor (``pyremoto.sensitivity``), so
its total index is the share of the variance that comes from the draws of the run. In the Morris
design each trajectory has a seed of its own (1, 2, ...).

Run::

    python python/examples/disease_sensitivity.py run --method morris --trajectories 20 --out results/sensitivity
    python python/examples/disease_sensitivity.py run --method sobol --n 256 --out results/sensitivity
    python python/examples/disease_sensitivity.py report --out results/sensitivity

``run`` keeps the design and the measures of each exam under ``OUT/METHOD``, in parts of
``--chunk`` rows that run ``--jobs`` at a time; a part that is there is not run again, so ``run``
can be stopped and started again with the same arguments. ``report`` writes ``indices.csv`` and
``report.md`` from what is there. It needs pyremoto and ``remoto-cli.jar`` (``REMOTO_JAR``, or built
in the repository).
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

from pyremoto import Scenario, sweep_local
from pyremoto.sensitivity import SEED, Design, morris, morris_design, sobol, sobol_design

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / "scenarios" / "projectfr-h-reflex-m-wave.json"
POOLS = ("SOL", "TA")

#: The parameters of the disease: their range and the addresses each one sets, in both pools.
PARAMETERS = {
    "loss": ((0.0, 0.9), [f"settings.motoneuronLoss.{p}" for p in POOLS]),
    "reinnervation": ((0.0, 1.0), [f"settings.reinnervation.{p}" for p in POOLS]),
    "velocity_mean": ((13.0, 48.5), [f"settings.axonVelocityDistribution.{p}.mean" for p in POOLS]),
    "velocity_sd": ((3.3, 7.5), [f"settings.axonVelocityDistribution.{p}.sd" for p in POOLS]),
    "block": ((0.0, 0.65), [f"settings.axonConductionBlock.{p}" for p in POOLS]),
}

#: The velocities of a healthy subject (``aidp-*-s0``), with the truncation of the study's ranges.
HEALTHY_VELOCITIES = {"mean": 48.5, "sd": 3.3, "min": 5.0, "max": 53.0}

PULSE_MS = 5.0


def _measures(prefix: str, output: str, end_ms: float) -> dict[str, str]:
    window = f"{output},{PULSE_MS:g},{end_ms:g}"
    return {f"{prefix}_{f}": f"{f}({window},{PULSE_MS:g})" for f in ("latency", "duration", "amp", "area")} | {
        f"{prefix}_p2p": f"p2p({window})"}


EXAMS = {
    "cmap": {"duration_ms": 70.0,
             "measures": _measures("M_SOL", "emg-bruto-SOL", 70.0) | _measures("M_TA", "emg-bruto-TA", 70.0)},
    "h": {"duration_ms": 200.0, "measures": _measures("H_SOL", "emg-bruto-SOL", 200.0)},
}


def exam_scenario(exam: str) -> Scenario:
    """The scenario of one exam, healthy: the parameters of the disease at zero and the velocities of
    the healthy subject, so that every address of ``PARAMETERS`` exists."""
    s = Scenario.load(BASE)
    s.name = f"{s.name}: {exam} of issue #131"
    s.duration_ms = EXAMS[exam]["duration_ms"]
    nerves = s.table("NERVE")
    neurons = s.table("NEURON_TYPE")
    if exam == "cmap":
        for nerve in ("PTN", "CPN"):
            nerves.set({"ACTIVE": 1, "START": PULSE_MS, "STOP": s.duration_ms, "PEAK": 25.0, "FREQUENCY": 5.0},
                       CD_NERVE=nerve)
        for kind in ("S", "FR", "FF"):
            neurons.set({"ACTIVE": 1}, CD_NUCLEUS="TA", CD_NEURON_TYPE=kind)
    else:
        nerves.set({"START": PULSE_MS, "STOP": s.duration_ms, "PEAK": 20.0}, CD_NERVE="PTN")
        for kind in ("S", "FR", "FF"):
            neurons.set({"AXON_THRESHOLD1": 1000.0, "AXON_THRESHOLD2": 1000.0}, CD_NUCLEUS="SOL", CD_NEURON_TYPE=kind)
    settings = s.data["legacy"].setdefault("settings", {})
    settings["motoneuronLoss"] = {p: 0.0 for p in POOLS}
    settings["reinnervation"] = {p: 0.0 for p in POOLS}
    settings["axonVelocityDistribution"] = {p: dict(HEALTHY_VELOCITIES) for p in POOLS}
    settings["axonConductionBlock"] = {p: 0.0 for p in POOLS}
    return s


def runs(design: Design) -> list[dict[str, float]]:
    """The rows of ``sweep_local``: each parameter of the design at each of its addresses, the block
    over the axons that the loss leaves."""
    rows = []
    for row in design.rows:
        out = {}
        for name, (_, addresses) in PARAMETERS.items():
            v = row[name] * (1 - row["loss"]) if name == "block" else row[name]
            out |= {address: v for address in addresses}
        out[SEED] = row[SEED]
        rows.append(out)
    return rows


def save_design(design: Design, path: Path) -> None:
    path.write_text(json.dumps({
        "method": design.method, "names": design.names, "bounds": design.bounds, "n": design.n,
        "levels": design.levels, "seed_factor": design.seed_factor, "unit": design.unit.tolist(),
        "rows": design.rows}, indent=1), encoding="utf-8")


def load_design(path: Path) -> Design:
    d = json.loads(path.read_text(encoding="utf-8"))
    return Design(d["method"], tuple(d["names"]), tuple(tuple(b) for b in d["bounds"]), np.asarray(d["unit"]),
                  d["rows"], d["n"], d["levels"], d["seed_factor"])


def run(args: argparse.Namespace) -> None:
    folder = Path(args.out) / args.method
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / "design.json"
    bounds = {name: limits for name, (limits, _) in PARAMETERS.items()}
    if args.method == "morris":
        design = morris_design(bounds, args.trajectories, levels=args.levels, seed=args.design_seed)
    else:
        design = sobol_design(bounds, args.n, seed=args.design_seed)
    if path.exists():
        kept = load_design(path)
        if kept.rows != design.rows:
            sys.exit(f"{path} holds another design: give the arguments it was made with, or another --out")
    else:
        save_design(design, path)
    rows = runs(design)
    parts = [(exam, start) for exam in args.exams for start in range(0, len(rows), args.chunk)]
    todo = [(exam, start) for exam, start in parts if not _part(folder, exam, start).exists()]
    print(f"{args.method}: {len(rows)} runs per exam, {len(parts) - len(todo)} of {len(parts)} parts done", flush=True)

    def one(part: tuple[str, int]) -> str:
        exam, start = part
        scenario = exam_scenario(exam)
        chunk = rows[start:start + args.chunk]
        result = sweep_local(scenario, measures=EXAMS[exam]["measures"], design=chunk, threads=args.threads)
        measured = [{k: (None if isinstance(v, float) and math.isnan(v) else v) for k, v in row.items()}
                    for row in result]
        _part(folder, exam, start).write_text(json.dumps(measured), encoding="utf-8")
        return f"{exam} {start}..{start + len(chunk) - 1}"

    with ThreadPoolExecutor(args.jobs) as pool:
        for done in pool.map(one, todo):
            print("done", done, flush=True)


def _part(folder: Path, exam: str, start: int) -> Path:
    return folder / f"{exam}-{start:06d}.json"


def measured(folder: Path, exam: str, runs_count: int) -> list[dict] | None:
    rows: list[dict] = []
    for path in sorted(folder.glob(f"{exam}-*.json")):
        rows += json.loads(path.read_text(encoding="utf-8"))
    return rows if len(rows) == runs_count else None


def value(row: dict, measure: str) -> float:
    """The measure of a run. With no unit left to respond (a loss and a block that together reach the
    whole pool: the loss counts from the largest motoneuron, the block from the slowest axon, which
    is that of the smallest), the EMG stays flat, ``p2p`` is 0 and the sweep leaves the other
    measures empty: the amplitude and the area of an absent response are then 0, as an exam reports
    it, and its latency and duration do not exist."""
    v = row[measure]
    if v is None and measure.endswith(("_amp", "_area")) and row[measure.rsplit("_", 1)[0] + "_p2p"] == 0:
        return 0.0
    return math.nan if v is None else float(v)


def report(args: argparse.Namespace) -> None:
    out = Path(args.out)
    lines, table, conditions = [], [], {}
    for method in ("morris", "sobol"):
        folder = out / method
        if not (folder / "design.json").exists():
            continue
        design = load_design(folder / "design.json")
        seeds = [row[SEED] for row in design.rows]
        size = (f"{design.n} trajectories of {len(design.names) + 1} runs, a grid of {design.levels} levels"
                if method == "morris" else
                f"n = {design.n} rows of A and B, {len(design.factors)} factors with the seed, "
                f"{len(design.rows)} runs")
        conditions[method] = [f"{size}; seeds {min(seeds)} to {max(seeds)}"]
        for exam in EXAMS:
            rows = measured(folder, exam, len(design.rows))
            if rows is None:
                print(f"{method} {exam}: not every run is there; run it first", file=sys.stderr)
                continue
            for row, wanted in zip(rows, design.rows):
                if row[SEED] != wanted[SEED]:
                    sys.exit(f"{method} {exam}: the runs are not in the order of the design")
            engines = sorted({row["engineVersion"] for row in rows})
            conditions[method].append(f"`{exam}`: {EXAMS[exam]['duration_ms']:g} ms, step "
                                      f"{exam_scenario(exam).step_ms:g} ms, engine {', '.join(engines)}")
            for measure in EXAMS[exam]["measures"]:
                values = [value(row, measure) for row in rows]
                missing = sum(1 for v in values if math.isnan(v))
                if method == "morris":
                    for name, index in morris(design, values).items():
                        table.append({"method": method, "exam": exam, "measure": measure, "factor": name,
                                      "mu": index.mu, "mu_star": index.mu_star, "sigma": index.sigma, "n": index.n,
                                      "missing": missing, "engine": " ".join(engines)})
                else:
                    for name, index in sobol(design, values, bootstrap=args.bootstrap, seed=1).items():
                        table.append({"method": method, "exam": exam, "measure": measure, "factor": name,
                                      "first": index.first, "first_low": index.first_ci[0],
                                      "first_high": index.first_ci[1], "total": index.total,
                                      "total_low": index.total_ci[0], "total_high": index.total_ci[1],
                                      "n": index.n, "missing": missing, "engine": " ".join(engines)})
    if not table:
        sys.exit("nothing to report: run a design first")
    columns = ["method", "exam", "measure", "factor", "mu", "mu_star", "sigma", "first", "first_low", "first_high",
               "total", "total_low", "total_high", "n", "missing", "engine"]
    with (out / "indices.csv").open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, columns)
        writer.writeheader()
        for row in table:
            writer.writerow({k: (f"{v:.6g}" if isinstance(v, float) else v) for k, v in row.items()})
    lines.append("# Sensitivity of the ankle exams to the parameters of a neuropathy (issue #131)\n")
    for method in ("morris", "sobol"):
        rows = [r for r in table if r["method"] == method]
        if not rows:
            continue
        factors = list(dict.fromkeys(r["factor"] for r in rows))
        lines.append(f"\n## {method.capitalize()}\n")
        what = ("mu* (sigma), per the whole range of the parameter, in the unit of the measure"
                if method == "morris" else "total [95% CI] · first-order [95% CI]")
        lines.append("Condition: " + "; ".join(conditions[method]) + ".\n")
        lines.append(f"| Measure | {' | '.join(factors)} | missing |")
        lines.append("|---|" + "---|" * (len(factors) + 1))
        for measure in dict.fromkeys(r["measure"] for r in rows):
            cells = []
            for factor in factors:
                r = next(x for x in rows if x["measure"] == measure and x["factor"] == factor)
                if method == "morris":
                    cells.append(f"{r['mu_star']:.3g} ({r['sigma']:.3g})")
                else:
                    cells.append(f"{r['total']:.2f} [{r['total_low']:.2f}, {r['total_high']:.2f}] · "
                                 f"{r['first']:.2f} [{r['first_low']:.2f}, {r['first_high']:.2f}]")
            missing = next(x for x in rows if x["measure"] == measure)["missing"]
            lines.append(f"| {measure} | {' | '.join(cells)} | {missing} |")
        lines.append(f"\nEach cell: {what}.\n")
    (out / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"wrote {out / 'indices.csv'} and {out / 'report.md'}")


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)
    r = sub.add_parser("run", help="run a design")
    r.add_argument("--method", choices=("morris", "sobol"), required=True)
    r.add_argument("--out", required=True)
    r.add_argument("--trajectories", type=int, default=20, help="Morris: trajectories (default 20)")
    r.add_argument("--levels", type=int, default=4, help="Morris: levels of the grid (default 4)")
    r.add_argument("--n", type=int, default=256, help="Sobol: rows of A and B (default 256)")
    r.add_argument("--design-seed", type=int, default=131, help="the seed that draws the design (default 131)")
    r.add_argument("--exams", nargs="+", choices=tuple(EXAMS), default=list(EXAMS))
    r.add_argument("--chunk", type=int, default=64, help="rows per sweep (default 64)")
    r.add_argument("--jobs", type=int, default=1, help="sweeps at a time (default 1)")
    r.add_argument("--threads", type=int, default=1, help="engine threads of each sweep (default 1)")
    p = sub.add_parser("report", help="the indices of what has run")
    p.add_argument("--out", required=True)
    p.add_argument("--bootstrap", type=int, default=1000)
    args = parser.parse_args(argv)
    (run if args.command == "run" else report)(args)


if __name__ == "__main__":
    main()
