"""Can the reciprocal inhibition of the soleus grow with the strength of the pulse? The search of issue #211.

The grid, the bands and the order are those of section 45.4 of ``MODEL-NOTES.md``, written before the first run; this
program only runs them. The protocol, the scenario and the motor threshold are those of ``spinal_inhibition.py reciprocal``.

- ``one``: each parameter alone, the others at the value of the profile.
- ``together``: the synapse of the fibres, the thresholds of the interneurons and of the fibres, and the noise.
- ``reflex``: the conditioned reflex of the sets ahead, with the strength of ``IN IaIn-MN`` that gives the size of people.
- ``roots``: the posterior root reflexes, from which the thresholds of the fibres of the TA come, with those of the sets.
- ``steps``: not a step of the rule; the reflex with the time step at 0.05, 0.025 and 0.0125 ms.
- ``test``: not a step of the rule; the H reflex with no conditioning pulse, by current, seed and time step.

The first two count the interneurons that fire, with the motoneurons off, so they do not depend on the H reflex. Writes
``<stage>.csv`` (one line per run) and ``<stage>.md`` under ``--out``.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/reciprocal_strength.py one --out ../strength
"""

import argparse
import csv
import importlib.util
import itertools
import json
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
ROOT_MA, PAIRS = (4, 5, 5.8, 7, 9, 12, 16, 20), (25, 50, 100, 200, 400)  # posterior roots: currents (mA), intervals (ms)
OUTPUT = (10, 15, 20, 30, 40, 60)  # IN IaIn-MN (nS)
SYNAPSE = "CONDUCTANCE_TYPE:CD_NUCLEUS=IN_ext,CD_NUCLEUS_PRE=TA,CD_CONDUCTANCE_TYPE=AF Ia-IN IaIn:"
CELL, FIBRE = "NEURON_TYPE:CD_NUCLEUS=IN_ext,CD_NEURON_TYPE=IaIn:", "NEURON_TYPE:CD_NUCLEUS=TA,CD_NEURON_TYPE=Ia:"
CURRENT = "INJECTED_CURRENT:CD_NUCLEUS=IN_ext,CD_NEURON_TYPE=IaIn:"
#: The changes that made B14 as release 4.14.0 had it. The public scenario was made again with version 5 of the profile (issue #194),
#: and the numbers of the model notes are of the former one.
ROOTS = Path(__file__).with_name("posterior-root-reflexes.diff.json")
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
    if getattr(args, "same_pulse", False):
        # a pulse is on at every step within its width of its start, both ends included, so one of 1 ms lasts 1.05 ms
        # with a step of 0.05 and 1.025 with 0.025 (section 14.3); this width gives it 1.05 ms with each of the three steps
        for nerve in ("PTN", "CPN"):
            s.settings["nerveStimulus"].setdefault(nerve, {})["pulseWidth"] = 1.05 - step_ms / 2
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


def calibrate(args, seeds, step_ms: float) -> dict[int, dict]:
    """Of each seed, as in ``spinal_inhibition.py``: its maximal M wave, its test current and its motor threshold."""
    empty = types.SimpleNamespace(circuit="reciprocal", set={})
    currents, tests = [round(10 * 1.02 ** i, 2) for i in range(9)], (si.SUPRAMAXIMAL_MA, *si.CURVE_MA)
    rows = [si.pulses(seed, empty, **kind) for seed in seeds for kind in [{"ptn": c} for c in tests] + [{"cpn": c} for c in currents]]
    got = runs(base(args, step_ms, False), rows, {**si.REFLEX, "wave": "p2p(emg-TA,42,60)"}, args.jobs)
    out = {}
    for n, seed in enumerate(seeds):
        of = got[n * 20:n * 20 + 20]
        m_max = of[0]["m"]
        test = min(zip(si.CURVE_MA, of[1:11]), key=lambda x: abs(x[1]["h"] / m_max - si.TEST_SHARE))[0]
        out[seed] = {"m_max": m_max, "test": test, "limit": si.motor_threshold(currents, [r["wave"] for r in of[11:]])}
    return out


def ratios(args, point: dict, step_ms: float, of: dict[int, dict], wanted: list[tuple]) -> list[dict]:
    """The reflex over the test alone of the same seed, for each ``(strength, interval, IN IaIn-MN)``."""
    empty = types.SimpleNamespace(circuit="reciprocal", set={})
    keys = [(seed, w) for seed in of for w in [None, *wanted]]
    rows = []
    for seed, w in keys:
        strength, interval, output = w or (0, 0, OUTPUT[0])
        rows.append({**si.pulses(seed, empty, ptn=of[seed]["test"], cpn=of[seed]["limit"] * strength, interval=interval),
                     **changes(point, step_ms), **{f"CONDUCTANCE_TYPE:CD_NUCLEUS=SOL,CD_CONDUCTANCE_TYPE=IN IaIn-MN {k}:GMAX": output
                                                   for k in si.MOTOR}})
    got = runs(base(args, step_ms, bool(point["I"] or point["N"])), rows,
               {**si.REFLEX, "ia": "units(spikes-stimulus-TA-Ia,0,95)", "fired": "units(spikes-IN_ext-IaIn,0,95)"}, args.jobs)
    alone = {seed: r["h"] for (seed, w), r in zip(keys, got) if w is None}
    return [{"set": name(point), "step_ms": step_ms, "seed": seed, "strength": w[0], "interval_ms": w[1], "output_ns": w[2],
             "test_ma": of[seed]["test"], "test_mv": alone[seed], "h_over_test": r["h"] / alone[seed], "units": r["units"],
             "ia": r["ia"], "fired": r["fired"]} for (seed, w), r in zip(keys, got) if w]


def mean_of(rows: list[dict], **where) -> float:
    return statistics.mean(r["h_over_test"] for r in rows if all(r[k] == v for k, v in where.items()))


def reflex(args) -> tuple[list[dict], str]:
    """Step 3 of the rule, for the sets of ``--sets``, which are the first of ``together``."""
    half = args.seeds[:3]
    whole, halved = calibrate(args, args.seeds, 0.05), calibrate(args, half, 0.025)
    known, rows, lines = {name(p): p for p in points("together")}, [], []
    for label in args.sets:
        point = known[label]
        size = ratios(args, point, 0.05, whole, [(1.0, 2, g) for g in OUTPUT])
        output = min(OUTPUT, key=lambda g: abs(mean_of(size, output_ns=g) - 0.85))
        wanted = [(x, 2, output) for x in CURVE] + [(1.0, i, output) for i in (3, 4, 5)]
        found = {0.05: ratios(args, point, 0.05, whole, wanted), 0.025: ratios(args, point, 0.025, halved, wanted)}
        rows += size + found[0.05] + found[0.025]
        lines += [f"## {label}", "", "`IN IaIn-MN` (nS) and the reflex at the motor threshold and 2 ms: "
                  + ", ".join(f"{g} {mean_of(size, output_ns=g):.3f}" for g in OUTPUT) + f". Taken: {output}.", ""]
        for step, seeds in ((0.05, args.seeds), (0.05, half), (0.025, half)):
            of = [r for r in found[step] if r["seed"] in seeds]
            reflexes = {x: mean_of(of, strength=x, interval_ms=2) for x in CURVE}
            shape = {x: (1 - v) / (1 - reflexes[1.0]) for x, v in reflexes.items()}
            course = {i: mean_of(of, strength=1.0, interval_ms=i) for i in HIRABAYASHI}
            misses = [f"shape at {x:g}" for x, (low, high) in BANDS.items() if not low <= shape[x] <= high]
            misses += [] if 0.82 <= reflexes[1.0] <= 0.88 else ["size"]
            misses += [f"{i} ms" for i, v in HIRABAYASHI.items() if abs(course[i] - v) > 0.05]
            fired = {x: statistics.mean(r["fired"] for r in of if r["strength"] == x and r["interval_ms"] == 2) for x in CURVE}
            lines += [f"Step {step} ms, seeds {seeds}. Outside: {', '.join(misses) or 'none'}. Time course at 2, 3, 4 and 5 ms: "
                      + ", ".join(f"{v:.3f}" for v in course.values()) + ".", "",
                      "| strength | " + " | ".join(f"{x:g}" for x in CURVE) + " |", "|" + "---|" * (len(CURVE) + 1),
                      "| people, shape | " + " | ".join(f"{PEOPLE[x]:.2f}" for x in CURVE) + " |",
                      "| shape | " + " | ".join(f"{shape[x]:.2f}" for x in CURVE) + " |",
                      "| reflex over the test | " + " | ".join(f"{reflexes[x]:.3f}" for x in CURVE) + " |",
                      "| interneurons | " + " | ".join(f"{fired[x]:.0f}" for x in CURVE) + " |", ""]
    return rows, "\n".join(lines) + "\n"


def test_alone(args) -> tuple[list[dict], str]:
    """Not a step of the rule: the H reflex with no conditioning pulse, in the present model, by current, seed and time step."""
    empty = types.SimpleNamespace(circuit="reciprocal", set={})
    keys = [(seed, c) for seed in args.seeds for c in (si.SUPRAMAXIMAL_MA, *si.CURVE_MA)]
    rows, sizes = [], (0.05, 0.025, 0.0125)
    for step in sizes:
        got = runs(base(args, step, False), [si.pulses(seed, empty, ptn=c) for seed, c in keys], si.REFLEX, args.jobs)
        top = {seed: r["m"] for (seed, c), r in zip(keys, got) if c == si.SUPRAMAXIMAL_MA}
        rows += [{"seed": seed, "current_ma": c, "step_ms": step, "m_max_mv": top[seed], "h_mv": r["h"], "m_mv": r["m"], "units": r["units"]}
                 for (seed, c), r in zip(keys, got)]
    lines = ["Present model, no conditioning pulse. In each cell: H reflex (mV); motoneurons of the soleus that fire; M wave (mV).", "",
             "| seed | current (mA) | " + " | ".join(f"{s:g} ms" for s in sizes) + " |", "|" + "---|" * (len(sizes) + 2)]
    for seed, c in keys:
        cells = [next(r for r in rows if (r["seed"], r["current_ma"], r["step_ms"]) == (seed, c, s)) for s in sizes]
        lines.append(f"| {seed} | {c:g} | " + " | ".join(f"{r['h_mv']:.2f}; {r['units']:.0f}; {r['m_mv']:.2f}" for r in cells) + " |")
    return rows, "\n".join(lines) + "\n"


def steps(args) -> tuple[list[dict], str]:
    """Not a step of the rule: how much the reflex depends on the time step, in the present model and in the first of ``--sets``."""
    known = {name(p): p for p in points("together")}
    wanted = [(0.8, 2, OUTPUT[0]), (1.25, 2, OUTPUT[0]), *((1.0, i, OUTPUT[0]) for i in (1, 2, 3, 4, 5))]
    rows, lines = [], ["`IN IaIn-MN` at 10 nS. The reflex over the test: mean of the seeds, and each seed.", "",
                       "| set | step (ms) | test (mV) | " + " | ".join(f"{x:g}, {i} ms" for x, i, _ in wanted) + " |",
                       "|" + "---|" * (len(wanted) + 3)]
    for step in (0.05, 0.025, 0.0125):
        of = calibrate(args, args.seeds, 0.05 if args.same_current else step)
        for point in (NOW, known[args.sets[0]]):
            got = ratios(args, point, step, of, wanted)
            rows += got
            tests = dict.fromkeys((r["seed"], r["test_mv"]) for r in got)
            cells = [[r["h_over_test"] for r in got if (r["strength"], r["interval_ms"]) == (x, i)] for x, i, _ in wanted]
            lines.append(f"| {name(point)} | {step} | " + ", ".join(f"{v:.2f}" for _, v in tests) + " | "
                         + " | ".join(f"{statistics.mean(c):.3f} ({', '.join(f'{v:.2f}' for v in c)})" for c in cells) + " |")
    return rows, "\n".join(lines) + "\n"


def roots(args) -> tuple[list[dict], str]:
    """The posterior root reflexes, from which the thresholds of the Ia fibres of the TA come (section 14.4), with the present
    ones and with those of ``--sets``: the first reflex by current, and the second over the first at 5.8 mA."""
    spec = importlib.util.spec_from_file_location("calibrated", si.ROOT / "scripts" / "calibrated-scenarios.py")
    calibrated = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(calibrated)
    diff = json.loads(ROOTS.read_text(encoding="utf-8"))
    s = si.Scenario.from_json(calibrated.build_text({**diff, "profile": args.profile}, "posterior-root-reflexes"))
    known = {name(p): p for p in points("together")}
    fibres = list(dict.fromkeys([NOW["F"], *(known[label]["F"] for label in args.sets)]))
    keys = [(f, seed, c, i) for f in fibres for seed in args.seeds for c, i in [(c, 0) for c in ROOT_MA] + [(5.8, i) for i in PAIRS]]
    rows, out = [], []
    for f, seed, c, i in keys:
        row = {"seed": seed, "durationMs": 60.0 + i, FIBRE + "AXON_THRESHOLD1": f[0], FIBRE + "AXON_THRESHOLD2": f[1]}
        for nerve in (si.PTN, si.CPN):
            row.update({nerve + "PEAK": c, nerve + "START": 5, nerve + "STOP": 8 + i, nerve + "FREQUENCY": 1000 / i if i else 0})
        rows.append(row)
    # the window of each response is from 11 to 35 ms after its pulse, so that those of 25 ms do not meet
    first = runs(s, rows, {m: f"p2p(emg-{m},16,40)" for m in ("SOL", "TA")}, args.jobs)
    second = {}
    for i in PAIRS:
        some = [n for n, k in enumerate(keys) if k[3] == i]
        got = runs(s, [rows[n] for n in some], {m: f"p2p(emg-{m},{16 + i},{40 + i})" for m in ("SOL", "TA")}, args.jobs)
        second.update(zip(some, got))
    for n, (f, seed, c, i) in enumerate(keys):
        for m in ("SOL", "TA"):
            out.append({"fibres": f"{f[1]:g}–{f[0]:g}", "seed": seed, "muscle": m, "current_ma": c, "interval_ms": i, "first_mv": first[n][m],
                        "second_over_first": second[n][m] / first[n][m] if n in second and first[n][m] > 0 else math.nan})
    lines = []
    for m, f in itertools.product(("SOL", "TA"), dict.fromkeys(r["fibres"] for r in out)):
        of = [r for r in out if r["muscle"] == m and r["fibres"] == f]
        top = {seed: max(r["first_mv"] for r in of if r["seed"] == seed) for seed in args.seeds}
        size = {c: [r["first_mv"] / top[r["seed"]] for r in of if r["current_ma"] == c and not r["interval_ms"]] for c in ROOT_MA}
        pair = {i: [r["second_over_first"] for r in of if r["interval_ms"] == i] for i in PAIRS}
        lines += [f"**{m}, fibres {f} mA.** Largest first reflex {si.mean_range(top.values())} mV. First reflex over the largest: "
                  + "; ".join(f"{c:g} mA {si.mean_range(v)}" for c, v in size.items()) + ". Second over first at 5.8 mA: "
                  + "; ".join(f"{i} ms {si.mean_range(v)}" for i, v in pair.items()) + ".", ""]
    return out, "\n".join(lines)


def points(stage: str) -> list[dict]:
    if stage == "one":
        return [dict(NOW)] + [{**NOW, k: v} for k, values in GRID.items() for v in values]
    return [{**NOW, "G": g, "T": t, "F": f, "N": n} for g, t, f, n in itertools.product(
        GRID["G"], (NOW["T"], *GRID["T"][:2]), (NOW["F"], *GRID["F"]), (0, 2))]


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("stage", choices=["one", "together", "reflex", "roots", "steps", "test"])
    p.add_argument("--out", required=True)
    p.add_argument("--profile", default="ankle-3")
    p.add_argument("--seeds", type=int, nargs="+", help="1 and 2; in reflex, 1 to 5; in roots and steps, 1 to 3; in test, 1 to 5")
    p.add_argument("--sets", nargs="+", default=["G 40, T 2–20, F 5–15", "G 30, T 2–20, F 5–15", "G 60, T 2–20, F 6–18"],
                   help="reflex: the sets, as the table of together names them")
    p.add_argument("--same-pulse", action="store_true",
                   help="the pulse lasts 1.05 ms with every step, as with 0.05 ms, and not one step more than 1 ms")
    p.add_argument("--same-current", action="store_true", help="steps: each seed keeps the test current that it has with 0.05 ms")
    p.add_argument("--jobs", type=int, default=2, help="runs at the same time")
    args = p.parse_args(argv)
    args.seeds = args.seeds or {"reflex": [1, 2, 3, 4, 5], "test": [1, 2, 3, 4, 5], "roots": [1, 2, 3], "steps": [1, 2, 3]}.get(args.stage, [1, 2])
    if args.stage in ("reflex", "roots", "steps", "test"):
        rows, text = {"reflex": reflex, "roots": roots, "steps": steps, "test": test_alone}[args.stage](args)
        write(args, rows, f"# {args.stage}: seeds {args.seeds}, profile {args.profile}\n\n" + text)
        return
    rows = count(points(args.stage), args)
    write(args, rows, f"# {args.stage}: seeds {args.seeds}, profile {args.profile}\n\nShape of the count of interneurons, over that "
          f"at the motor threshold.\n\n" + table(judge(rows)))


if __name__ == "__main__":
    main()
