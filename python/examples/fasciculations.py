"""Fasciculations at rest on the surface EMG, the ectopic discharges of issue #129.

The soleus at rest, ``projectfr-h-reflex-m-wave`` with the nerve off, whose 900 motoneurons never
fire without the option, with the fasciculations of its pool (settings ``fasciculationRate``) at
``--rate`` Hz per motoneuron, from ``--origin`` (settings ``fasciculationOrigin``). Each run lasts
``--seconds`` s, with the seed of the run numbered and the seed of the subject fixed
(``--subject``, settings ``subjectSeed``).

At rest the EMG without noise (``emg-bruto-SOL``) is 0 but for the fasciculations. A potential starts
where the EMG leaves ``--threshold-uv`` after ``--quiet-ms`` or more within it. For each case:

- the discharges that reach the terminals, and the rate the scenario programs: the motoneurons that
  fasciculate times the rate, per minute, with the interval that holds 95% of the Poisson counts of
  that mean over the time of the runs;
- the potentials on the EMG and their rate per minute, and those that hold more than one discharge
  (two discharges closer than the potential lasts make one potential);
- the peak to peak of the potentials of one discharge alone, no other within ``--alone-ms``: median and
  quartiles, in µV.

With ``--loss`` the pool loses that fraction of its motoneurons, the largest ones (settings
``motoneuronLoss``), and the case is run twice, without and with the reinnervation ``--reinnervation``
by the rule ``--rule`` (settings ``reinnervation`` and ``reinnervationRule``, issues #91 and #122): the
units that stay fasciculate the same, and the fibers they adopt make their potentials larger.

Writes ``runs.csv``, ``summary.json`` and ``report.md`` under ``--out``; with ``--reuse`` a run already
under ``--out``/runs, finished, is read instead of run again. Section 30 of ``MODEL-NOTES.md`` has the
two measures made with it: ``--runs 4 --seconds 30``, and ``--rate 0.002 --runs 2 --seconds 30 --loss
0.5 --reinnervation 1 --rule neighbors``.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/fasciculations.py --out ../fasciculations
"""

import argparse
import csv
import json
import math
import statistics
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Run, Scenario, run_local  # noqa: E402

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "projectfr-h-reflex-m-wave.json"
POOL = "SOL"
UNITS = 900  # the motoneurons of the soleus in the scenario


def scenario(case: dict, seed: int, args) -> Scenario:
    s = Scenario.load(Path(args.base))
    s.seed = seed
    s.duration_ms = args.seconds * 1000
    settings = s.settings
    settings["subjectSeed"] = args.subject
    settings["fasciculationRate"] = {POOL: args.rate}
    if args.origin != "distal":
        settings["fasciculationOrigin"] = {POOL: args.origin}
    if case["loss"] > 0:
        settings["motoneuronLoss"] = {POOL: case["loss"]}
    if case["reinnervation"] > 0:
        settings["reinnervation"] = {POOL: case["reinnervation"]}
        if args.rule != "uniform":
            settings["reinnervationRule"] = {POOL: args.rule}
    s.table("NERVE").set({"ACTIVE": 0})
    return s


def run_of(case: dict, seed: int, folder: Path, args) -> Run:
    path = folder / f"{case['name']}-k{seed}"
    if args.reuse and (path / "manifest.json").exists():
        run = Run(path)
        if run.status == "DONE":
            return run
    return run_local(scenario(case, seed, args), path)


def potentials(times: np.ndarray, values: np.ndarray, threshold: float, quiet_ms: float) -> list[tuple[float, float]]:
    """Each potential as its start and its end: the EMG out of ``threshold`` after ``quiet_ms`` or more within it."""
    out = np.abs(values) > threshold
    found: list[tuple[float, float]] = []
    last_out = -math.inf
    for i in np.flatnonzero(out):
        t = float(times[i])
        if t - last_out > quiet_ms + 1e-9:
            found.append((t, t))
        found[-1] = (found[-1][0], t)
        last_out = t
    return found


def measure(case: dict, seed: int, folder: Path, args) -> dict:
    run = run_of(case, seed, folder, args)
    emg = run.series(f"emg-bruto-{POOL}")
    t, v = emg.times_ms, emg.values
    spikes = run.spikes(f"disparos-{POOL}")
    discharges = np.sort(np.concatenate([train for train in spikes.trains if train.size] or [np.empty(0)]))
    found = potentials(t, v, args.threshold_uv / 1000, args.quiet_ms)
    # the potentials of one discharge alone, no other within --alone-ms either side
    sizes = []
    for start, end in found:
        near = discharges[(discharges > start - args.alone_ms) & (discharges < end + args.alone_ms)]
        if near.size == 1:
            inside = (t >= start) & (t <= end)
            sizes.append(1000 * float(v[inside].max() - v[inside].min()))
    merged = sum(1 for start, end in found
                 if np.count_nonzero((discharges >= start - args.quiet_ms) & (discharges <= end)) > 1)
    return {"case": case["name"], "seed": seed, "seconds": args.seconds, "units": case["units"],
            "discharges": int(discharges.size), "potentials": len(found), "merged": merged,
            "alone": len(sizes), "pp_uv": sizes}


def poisson_interval(mean: float) -> tuple[int, int]:
    """The counts from the 2.5% to the 97.5% point of a Poisson distribution of this mean."""
    low = high = None
    total, k, p = 0.0, 0, math.exp(-mean)
    while high is None:
        total += p
        if low is None and total >= 0.025:
            low = k
        if total >= 0.975:
            high = k
        k += 1
        p *= mean / k
    return low, high


def summary(rows: list[dict], args) -> dict:
    minutes = sum(r["seconds"] for r in rows) / 60
    units = rows[0]["units"]
    programmed = units * args.rate * 60
    low, high = poisson_interval(programmed * minutes)
    sizes = sorted(x for r in rows for x in r["pp_uv"])
    q = statistics.quantiles(sizes, n=4) if len(sizes) >= 2 else [float("nan")] * 3
    return {"runs": len(rows), "minutes": minutes, "units": units,
            "programmed_per_min": programmed,
            "programmed_95_per_min": [low / minutes, high / minutes],
            "discharges_per_min": sum(r["discharges"] for r in rows) / minutes,
            "potentials_per_min": sum(r["potentials"] for r in rows) / minutes,
            "merged": sum(r["merged"] for r in rows), "potentials": sum(r["potentials"] for r in rows),
            "alone": len(sizes), "pp_uv_median": q[1], "pp_uv_quartiles": [q[0], q[2]]}


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True)
    p.add_argument("--base", default=str(BASE), help="the scenario the runs start from")
    p.add_argument("--rate", type=float, default=0.001, help="Hz per motoneuron")
    p.add_argument("--origin", default="distal", choices=["distal", "proximal"])
    p.add_argument("--seconds", type=float, default=20.0, help="the duration of each run")
    p.add_argument("--runs", type=int, default=6)
    p.add_argument("--subject", type=int, default=1)
    p.add_argument("--threshold-uv", type=float, default=0.1, help="the EMG out of this, a potential (µV)")
    p.add_argument("--quiet-ms", type=float, default=1.0)
    p.add_argument("--alone-ms", type=float, default=30.0)
    p.add_argument("--loss", type=float, default=0.0, help="the lost fraction of the pool")
    p.add_argument("--reinnervation", type=float, default=1.0, help="with --loss: the fibers adopted")
    p.add_argument("--rule", default="neighbors", choices=["uniform", "neighbors"])
    p.add_argument("--jobs", type=int, default=3)
    p.add_argument("--reuse", action="store_true", help="read the runs already under --out/runs instead of running them")
    args = p.parse_args(argv)
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)

    stay = UNITS - int(UNITS * args.loss)
    cases = [{"name": "pool", "loss": 0.0, "reinnervation": 0.0, "units": UNITS}]
    if args.loss > 0:
        cases = [{"name": "loss", "loss": args.loss, "reinnervation": 0.0, "units": stay},
                 {"name": "reinnervated", "loss": args.loss, "reinnervation": args.reinnervation, "units": stay}]
    jobs = [(c, k) for c in cases for k in range(1, args.runs + 1)]
    with ThreadPoolExecutor(args.jobs) as pool:
        rows = list(pool.map(lambda j: measure(j[0], j[1], folder / "runs", args), jobs))
    with (folder / "runs.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=[k for k in rows[0] if k != "pp_uv"])
        w.writeheader()
        w.writerows({k: v for k, v in r.items() if k != "pp_uv"} for r in rows)

    result = {"scenario": Path(args.base).stem, "pool": POOL, "rate_hz": args.rate, "origin": args.origin,
              "seconds_per_run": args.seconds, "subject": args.subject, "threshold_uv": args.threshold_uv,
              "quiet_ms": args.quiet_ms, "alone_ms": args.alone_ms, "loss": args.loss,
              "reinnervation": args.reinnervation if args.loss > 0 else 0.0, "rule": args.rule if args.loss > 0 else None,
              "cases": {c["name"]: summary([r for r in rows if r["case"] == c["name"]], args) for c in cases}}
    (folder / "summary.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")

    lines = ["# Fasciculations at rest on the surface EMG (issue #129)", "",
             f"Scenario: {result['scenario']} with the nerve off, the soleus at rest. Fasciculations at "
             f"{args.rate:g} Hz per motoneuron, from the {args.origin} end; {args.runs} runs of {args.seconds:g} s, "
             f"seeds 1 to {args.runs}, seed of the subject {args.subject}. EMG without noise; a potential starts "
             f"where it leaves {args.threshold_uv:g} µV after {args.quiet_ms:g} ms or more within it. Peak to peak of "
             f"the potentials of one discharge, no other within {args.alone_ms:g} ms.", "",
             "| Case | Motoneurons | Programmed (/min, 95%) | Discharges (/min) | Potentials (/min) "
             "| Potentials of more than one | Peak to peak alone (µV, median and quartiles) |",
             "|---|---|---|---|---|---|---|"]
    for name, g in result["cases"].items():
        lines.append(f"| {name} | {g['units']} | {g['programmed_per_min']:.1f} ({g['programmed_95_per_min'][0]:.1f} to "
                     f"{g['programmed_95_per_min'][1]:.1f}) | {g['discharges_per_min']:.1f} | "
                     f"{g['potentials_per_min']:.1f} | {g['merged']} of {g['potentials']} | "
                     f"{g['pp_uv_median']:.1f} ({g['pp_uv_quartiles'][0]:.1f} to {g['pp_uv_quartiles'][1]:.1f}) |")
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
