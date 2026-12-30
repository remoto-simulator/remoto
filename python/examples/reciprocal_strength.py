"""Can the reciprocal inhibition of the soleus grow with the strength of the pulse? The search of issue #211.

The grid, the bands and the order are those of section 45.4 of ``MODEL-NOTES.md``, written before the first run; this
program only runs them. The protocol, the scenario and the motor threshold are those of ``spinal_inhibition.py reciprocal``.

- ``one``: each parameter alone, the others at the value of the profile.
- ``together``: the synapse of the fibres, the thresholds of the interneurons and of the fibres, and the noise.
- ``reflex``: the conditioned reflex of the sets ahead, with the strength of ``IN IaIn-MN`` that gives the size of people.

The first two count the interneurons that fire, with the motoneurons off, so they do not depend on the H reflex. Writes
``<stage>.csv`` (one line per run) and ``<stage>.md`` under ``--out``.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/reciprocal_strength.py one --out ../strength
"""

import argparse
import csv
import itertools
import math
import statistics
import types
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import spinal_inhibition as si

STRENGTHS = (0.5, 0.6, 0.7, 0.8, 0.9, 1.0, 1.25, 1.6)
CURVE = (0.5, 0.6, 0.7, 0.8, 0.9, 1.0, 1.1, 1.25, 1.45, 1.6)
CRONE = dict(zip(CURVE, (105, 97, 91, 89, 78, 79, 73, 69, 66, 76)))  # Crone et al. (1987), Fig. 1B, % of the test
PEOPLE = {x: (100 - y) / (100 - CRONE[1.0]) for x, y in CRONE.items()}
HIRABAYASHI = {2: 0.85, 3: 0.85, 4: 0.88, 5: 0.89}
BANDS = {0.5: (-math.inf, 0.10), 0.6: (-math.inf, 0.35), 0.8: (0.30, 0.75), 1.25: (1.20, 1.80)}
INTERNEURONS = 350
NOW = {"G": 600, "C": 80, "T": (10, 20), "I": 0, "N": 0, "F": (6.3, 3.15)}  # F as the table has it: the slowest fibre first
GRID = {"G": (120, 60, 40, 30, 20), "C": (40, 20, 10), "T": ((5, 20), (2, 20), (10, 30)), "I": (0.67, 1.2), "N": (2, 4),
        "F": ((10, 5), (15, 5), (12, 6), (18, 6))}
OUTPUT = (10, 15, 20, 30, 40, 60)  # IN IaIn-MN (nS)
SYNAPSE = "CONDUCTANCE_TYPE:CD_NUCLEUS=IN_ext,CD_NUCLEUS_PRE=TA,CD_CONDUCTANCE_TYPE=AF Ia-IN IaIn:"
CELL, FIBRE = "NEURON_TYPE:CD_NUCLEUS=IN_ext,CD_NEURON_TYPE=IaIn:", "NEURON_TYPE:CD_NUCLEUS=TA,CD_NEURON_TYPE=Ia:"
CURRENT = "INJECTED_CURRENT:CD_NUCLEUS=IN_ext,CD_NEURON_TYPE=IaIn:"
RESISTANCE_MOHM, TAU_MS = 6280 / 84500e-8 / 1e6, 6.28  # of the interneuron: RM_SOMA1, TOTAL_AREA and CM


def random_amplitude(sd_mv: float, step_ms: float) -> float:
    """The width (nA) of a uniform current, one draw per step, that gives the membrane this standard deviation."""
    a = math.exp(-step_ms / TAU_MS)
    return sd_mv / (RESISTANCE_MOHM * math.sqrt((1 - a) / (1 + a))) * math.sqrt(12)


def changes(point: dict, step_ms: float) -> dict:
    row = {SYNAPSE + "GMAX": point["G"], SYNAPSE + "CONNECTIVITY": point["C"], CELL + "THRESHOLD1": point["T"][0],
           CELL + "THRESHOLD2": point["T"][1], FIBRE + "AXON_THRESHOLD1": point["F"][0], FIBRE + "AXON_THRESHOLD2": point["F"][1]}
    if point["I"] or point["N"]:
        width = random_amplitude(point["N"], step_ms)
        row.update({CURRENT + "IMAX": round(point["I"] - width / 2, 4), CURRENT + "AMP": round(width, 4)})
    return row


def base(args, step_ms: float, current: bool, motoneurons: bool = True):
    s = si.scenario(types.SimpleNamespace(circuit="reciprocal", profile=args.profile, renshaw="dense", step_ms=step_ms))
    if not motoneurons:
        for nucleus, kind in itertools.product(("SOL", "MG", "LG", "TA"), si.MOTOR):
            s.table("NEURON_TYPE").set({"ACTIVE": 0}, CD_NUCLEUS=nucleus, CD_NEURON_TYPE=kind)
    if current:
        s.table("INJECTED_CURRENT").set({"ACTIVE": 1, "CD_SIGNAL": "random", "TINI": 0, "TFIN": 1000},
                                        CD_NUCLEUS="IN_ext", CD_NEURON_TYPE="IaIn")
    return s


def name(point: dict) -> str:
    out = [f"{k} {'–'.join(f'{x:g}' for x in sorted(v)) if isinstance(v, tuple) else f'{v:g}'}" for k, v in point.items() if v != NOW[k]]
    return ", ".join(out) or "present"


def runs(s, rows: list[dict], measures: dict, jobs: int) -> list[dict]:
    parts = [rows[i::jobs] for i in range(jobs)]
    with ThreadPoolExecutor(jobs) as pool:
        done = list(pool.map(lambda p: si.sweep_local(s, design=p, measures=measures) if p else [], parts))
    return [done[i % jobs][i // jobs] for i in range(len(rows))]


def motor_thresholds(args) -> dict[int, float]:
    currents = [round(10 * 1.02 ** i, 2) for i in range(9)]
    empty = types.SimpleNamespace(circuit="reciprocal", set={})
    found = runs(base(args, 0.05, False), [si.pulses(seed, empty, cpn=c) for seed in args.seeds for c in currents],
                 {"wave": "p2p(emg-TA,42,60)"}, args.jobs)
    return {seed: si.motor_threshold(currents, [r["wave"] for r in found[n * 9:n * 9 + 9]]) for n, seed in enumerate(args.seeds)}


def count(points: list[dict], args) -> list[dict]:
    """The interneurons that fire after the pulse, by set, seed and strength; strength 0 is without a pulse."""
    limit, out = motor_thresholds(args), []
    for current in (False, True):
        some = [p for p in points if bool(p["I"] or p["N"]) == current]
        keys = [(p, seed, x) for p in some for seed in args.seeds for x in ((0,) if current else ()) + STRENGTHS]
        rows = [{"seed": seed, "durationMs": 60.0, si.PTN + "ACTIVE": 0, si.CPN + "ACTIVE": 1 if x else 0,
                 si.CPN + "PEAK": limit[seed] * x or 1, si.CPN + "START": 38, si.CPN + "STOP": 43, **changes(p, 0.05)} for p, seed, x in keys]
        if rows:
            got = runs(base(args, 0.05, current, motoneurons=False), rows,
                       {"ia": "units(spikes-stimulus-TA-Ia,0,60)", "fired": "units(spikes-IN_ext-IaIn,38,60)"}, args.jobs)
            out += [{"set": name(p), "changed": sum(p[k] != NOW[k] for k in NOW), "seed": seed, "strength": x, **r_}
                    for (p, seed, x), r in zip(keys, got) for r_ in [{"ia": r["ia"], "fired": r["fired"]}]]
    return out


def judge(rows: list[dict]) -> list[dict]:
    """Each set in the mean of its seeds: the shape by strength, and whether it is inside the bands of the rule."""
    out = []
    for label in dict.fromkeys(r["set"] for r in rows):
        of = [r for r in rows if r["set"] == label]
        mean = {x: statistics.mean(r["fired"] for r in of if r["strength"] == x) for x in {r["strength"] for r in of}}
        rest = mean.pop(0, 0)
        full = mean[1.0] - rest
        shape = {x: (v - rest) / full if full > 0 else math.nan for x, v in sorted(mean.items())}
        misses = [f"{x:g}" for x, (low, high) in BANDS.items() if not low <= shape[x] <= high]
        misses += [] if 0.3 <= mean[1.0] / INTERNEURONS <= 0.9 else ["size"]
        misses += [] if rest / INTERNEURONS <= 0.05 else ["rest"]
        out.append({"set": label, "changed": of[0]["changed"], "rest": rest, "at_1": mean[1.0], "shape": shape, "misses": misses,
                    "squares": sum((shape[x] - PEOPLE[x]) ** 2 for x in shape if 0.6 <= x <= 1.45)})
    return sorted(out, key=lambda r: (len(r["misses"]) > 0, r["changed"] if not r["misses"] else 0, r["squares"] if r["squares"] == r["squares"] else 9e9))


def table(found: list[dict]) -> str:
    cell = lambda v: "—" if math.isnan(v) else f"{v:.2f}"  # noqa: E731
    lines = ["| set | without a pulse | at 1.0 | " + " | ".join(f"{x:g}" for x in STRENGTHS) + " | squares | outside |",
             "|" + "---|" * (len(STRENGTHS) + 5)]
    for r in found:
        lines.append(f"| {r['set']} | {r['rest']:.0f} | {r['at_1']:.0f} | " + " | ".join(cell(r["shape"][x]) for x in STRENGTHS)
                     + f" | {cell(r['squares'])} | {', '.join(r['misses']) or 'none'} |")
    return "\n".join(lines) + "\n"


def write(args, rows: list[dict], text: str) -> None:
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    with (out / f"{args.stage}.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0]), lineterminator="\n")
        w.writeheader()
        w.writerows(rows)
    (out / f"{args.stage}.md").write_text(text, encoding="utf-8")
    print(text)


def points(stage: str) -> list[dict]:
    if stage == "one":
        return [dict(NOW)] + [{**NOW, k: v} for k, values in GRID.items() for v in values]
    return [{**NOW, "G": g, "T": t, "F": f, "N": n} for g, t, f, n in itertools.product(
        GRID["G"], (NOW["T"], *GRID["T"][:2]), (NOW["F"], *GRID["F"]), (0, 2))]


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("stage", choices=["one", "together"])
    p.add_argument("--out", required=True)
    p.add_argument("--profile", default="ankle-3")
    p.add_argument("--seeds", type=int, nargs="+", default=[1, 2])
    p.add_argument("--jobs", type=int, default=2, help="runs at the same time")
    args = p.parse_args(argv)
    rows = count(points(args.stage), args)
    write(args, rows, f"# {args.stage}: seeds {args.seeds}, profile {args.profile}\n\nShape of the count of interneurons, over that "
          f"at the motor threshold.\n\n" + table(judge(rows)))


if __name__ == "__main__":
    main()
