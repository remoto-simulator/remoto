"""Can the Ib inhibition of the soleus at rest have the size and the time of people? The search of issue #215.

The grid, the bands and the order are those of section 45.6 of ``MODEL-NOTES.md``, written before the first run; this
program only runs them. The scenario and the motor threshold are those of ``spinal_inhibition.py ib``.

- ``count``: the thresholds of the Ib fibres, their synapse on the interneurons and the thresholds of these. It counts the
  interneurons that fire, with the motoneurons off, so it does not depend on the H reflex.
- ``reflex``: the conditioned reflex of ``--sets``, by strength and by interval, with the strength of ``IN IbIn-MN`` that gives
  the size of people. Each ratio is the mean of three test currents, the one of the seed and 0.1 mA to each side.
- ``keep``: the test reflex and the first posterior root reflex with the Ib fibres of the triceps surae on, over those without.

Writes ``<stage>.csv`` (one line per run) and ``<stage>.md`` under ``--out``.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/ib_strength.py count --out ../ib
"""

import argparse
import importlib.util
import itertools
import json
import math
import statistics
import types

import reciprocal_strength as rs
import spinal_inhibition as si

STRENGTHS = (0.5, 0.6, 0.7, 0.8, 0.9, 1.0)
BEYOND = (1.2, 1.5)  # told and not judged: no source has them
GRITTI = dict(zip(STRENGTHS, (100, 101, 100, 94, 88, 89)))  # Gritti and Schieppati (1989), Fig. 3, at 5 ms, % of the test
PEOPLE = {x: (100 - y) / 11.5 for x, y in GRITTI.items()}  # over the mean of the inhibitions at 0.9 and 1.0
BANDS = {0.5: (-math.inf, 0.20), 0.6: (-math.inf, 0.20), 0.7: (-math.inf, 0.25), 0.8: (0.25, 0.80), 0.9: (0.75, 1.25)}
INTERVALS = (2, 3, 4, 5, 6, 8, 10)
SIZE = (0.85, 0.92)  # of the test, at the motor threshold and 5 ms
NOW = {"F": (16, 10), "G": 300, "T": (10, 20), "D": 0.3}  # F as the table has it: the slowest fibre first
FIBRES = ((9, 6), (12, 6), (9, 7), (10, 7), (13, 7), (10, 8), (11, 8), (14, 8))
GRID = {"F": FIBRES, "G": (600, 300, 150, 75), "T": ((10, 20), (5, 20), (2, 20))}
OUTPUT = (10, 20, 30, 45, 60, 90, 120)  # IN IbIn-MN (nS)
SYNAPSE = "CONDUCTANCE_TYPE:CD_NUCLEUS=IN_ext,CD_NUCLEUS_PRE={},CD_CONDUCTANCE_TYPE=AF Ib-IN IbIn:"
CELL, FIBRE = "NEURON_TYPE:CD_NUCLEUS=IN_ext,CD_NEURON_TYPE=IbIn:", "NEURON_TYPE:CD_NUCLEUS={},CD_NEURON_TYPE=Ib:"
EMPTY = types.SimpleNamespace(circuit="ib", set={})


def changes(point: dict, output: float | None = None, muscles=("TA",)) -> dict:
    """``TA`` is the stand-in of the medial gastrocnemius on the common peroneal nerve."""
    row = {CELL + "THRESHOLD1": point["T"][0], CELL + "THRESHOLD2": point["T"][1]}
    for m in muscles:
        row.update({SYNAPSE.format(m) + "GMAX": point["G"], SYNAPSE.format(m) + "DELAY": point["D"],
                    FIBRE.format(m) + "AXON_THRESHOLD1": point["F"][0], FIBRE.format(m) + "AXON_THRESHOLD2": point["F"][1]})
    if output is not None:
        row.update({f"CONDUCTANCE_TYPE:CD_NUCLEUS=SOL,CD_CONDUCTANCE_TYPE=IN IbIn-MN {k}:GMAX": output for k in si.MOTOR})
    return row


def base(args, step_ms: float = 0.05, motoneurons: bool = True):
    s = si.scenario(types.SimpleNamespace(circuit="ib", profile=args.profile, ib_threshold="profile", renshaw="off", step_ms=step_ms))
    if not motoneurons:
        for nucleus, kind in itertools.product(("SOL", "MG", "LG", "TA"), si.MOTOR):
            s.table("NEURON_TYPE").set({"ACTIVE": 0}, CD_NUCLEUS=nucleus, CD_NEURON_TYPE=kind)
    s.settings["nerveStimulus"]["PTN"]["pulseWidth"] = 1.05 - step_ms / 2  # 1.05 ms with every step (section 45.5)
    return s


def name(point: dict) -> str:
    out = [f"{k} {'–'.join(f'{x:g}' for x in sorted(v)) if isinstance(v, tuple) else f'{v:g}'}" for k, v in point.items() if v != NOW[k]]
    return ", ".join(out) or "present"


def points() -> list[dict]:
    return [NOW] + [{**NOW, "F": f, "G": g, "T": t} for f, g, t in itertools.product(*GRID.values())]


def shape(inhibition: dict) -> dict:
    full = (inhibition[0.9] + inhibition[1.0]) / 2
    return {x: v / full if full > 0 else math.nan for x, v in inhibition.items()}


def outside(of: dict) -> list[str]:
    return [f"{x:g}" for x, (low, high) in BANDS.items() if not low <= of[x] <= high]


def calibrate(args, seeds) -> dict[int, dict]:
    """Of each seed: its maximal M wave, its test current and its motor threshold, as in ``spinal_inhibition.py``."""
    currents, tests = [round(10 * 1.02 ** i, 2) for i in range(9)], (si.SUPRAMAXIMAL_MA, *si.CURVE_MA)
    n = len(tests) + len(currents)
    rows = [si.pulses(seed, EMPTY, **kind) for seed in seeds for kind in [{"ptn": c} for c in tests] + [{"cpn": c} for c in currents]]
    got = rs.runs(base(args), rows, {**si.REFLEX, "wave": "p2p(emg-TA,42,60)"}, args.jobs)
    out = {}
    for k, seed in enumerate(seeds):
        of = got[k * n:k * n + n]
        test = min(zip(si.CURVE_MA, of[1:len(tests)]), key=lambda x: abs(x[1]["h"] / of[0]["m"] - si.TEST_SHARE))[0]
        out[seed] = {"m_max": of[0]["m"], "test": test, "limit": si.motor_threshold(currents, [r["wave"] for r in of[len(tests):]])}
    return out


def count(args) -> tuple[list[dict], str]:
    limit = {seed: v["limit"] for seed, v in calibrate(args, args.seeds).items()}
    keys = [(p, seed, x) for p in points() for seed in args.seeds for x in STRENGTHS + BEYOND]
    rows = [{"seed": seed, "durationMs": 60.0, si.PTN + "ACTIVE": 0, si.CPN + "ACTIVE": 1, si.CPN + "PEAK": limit[seed] * x,
             si.CPN + "START": 35, si.CPN + "STOP": 40, **changes(p)} for p, seed, x in keys]
    got = rs.runs(base(args, motoneurons=False), rows,
                  {"ib": "units(spikes-stimulus-TA-Ib,0,60)", "fired": "units(spikes-IN_ext-IbIn,35,60)"}, args.jobs)
    rows = [{"set": name(p), "changed": sum(p[k] != NOW[k] for k in NOW), "seed": seed, "strength": x, **r}
            for (p, seed, x), r in zip(keys, ({"ib": r["ib"], "fired": r["fired"]} for r in got))]
    found = []
    for label in dict.fromkeys(r["set"] for r in rows):
        of = [r for r in rows if r["set"] == label]
        fired, fibres = ({x: statistics.mean(r[k] for r in of if r["strength"] == x) for x in STRENGTHS + BEYOND} for k in ("fired", "ib"))
        form = shape(fired)
        misses = outside(form) + ([] if fired[1.0] >= 35 else ["size"])
        found.append((bool(misses), of[0]["changed"], sum((form[x] - PEOPLE[x]) ** 2 for x in STRENGTHS), label, form, fired, fibres, misses))
    found.sort(key=lambda r: (r[0], r[1] if not r[0] else 0, r[2] if r[2] == r[2] else 9e9))
    cell = lambda v: "—" if math.isnan(v) else f"{v:.2f}"  # noqa: E731
    lines = ["| set | fibres at 0.8, 0.9, 1.0 | interneurons at 1.0 | " + " | ".join(f"{x:g}" for x in STRENGTHS + BEYOND)
             + " | squares | outside |", "|" + "---|" * (len(STRENGTHS + BEYOND) + 5)]
    lines += [f"| {label} | {fibres[0.8]:.0f}, {fibres[0.9]:.0f}, {fibres[1.0]:.0f} | {fired[1.0]:.0f} | "
              + " | ".join(cell(form[x]) for x in STRENGTHS + BEYOND) + f" | {cell(squares)} | {', '.join(misses) or 'none'} |"
              for _, _, squares, label, form, fired, fibres, misses in found]
    return rows, "\n".join(lines) + "\n"


def ratios(args, point: dict, step_ms: float, of: dict, wanted: list[tuple], around=(-0.1, 0, 0.1)) -> list[dict]:
    """The reflex over the test alone, same seed and same test current, for each ``(strength, interval, IN IbIn-MN)``."""
    keys = [(seed, d, w) for seed in of for d in around for w in [None, *wanted]]
    rows = []
    for seed, d, w in keys:
        strength, interval, output = w or (0, 0, OUTPUT[0])
        rows.append({**si.pulses(seed, EMPTY, ptn=round(of[seed]["test"] + d, 2), cpn=of[seed]["limit"] * strength, interval=interval),
                     **changes(point, output)})
    got = rs.runs(base(args, step_ms), rows, {**si.REFLEX, "ib": "units(spikes-stimulus-TA-Ib,28,43)",  # the volley of the pulse, and not that of the twitch
                                              "fired": "units(spikes-IN_ext-IbIn,38,52)"}, args.jobs)
    alone = {(seed, d): r["h"] for (seed, d, w), r in zip(keys, got) if w is None}
    return [{"set": name(point), "step_ms": step_ms, "seed": seed, "strength": w[0], "interval_ms": w[1], "output_ns": w[2],
             "test_ma": round(of[seed]["test"] + d, 2), "test_mv": alone[seed, d], "h_over_test": r["h"] / alone[seed, d],
             "units": r["units"], "ib": r["ib"], "fired": r["fired"]} for (seed, d, w), r in zip(keys, got) if w]


def by_seed(rows: list[dict], **where) -> list[float]:
    of = [r for r in rows if all(r[k] == v for k, v in where.items())]
    return [statistics.mean(r["h_over_test"] for r in of if r["seed"] == seed) for seed in dict.fromkeys(r["seed"] for r in of)]


def time_misses(course: dict) -> list[str]:
    """The three things that the sources agree on, for the inhibition by interval over its largest."""
    lost = {i: 1 - v for i, v in course.items()}
    top = max(lost, key=lost.get)
    return ([] if lost[2] <= 0.5 * lost[top] else ["2 ms"]) + ([] if 4 <= top <= 6 else [f"largest at {top} ms"]) \
        + ([] if lost[10] <= 0.5 * lost[top] else ["10 ms"])


def reflex(args) -> tuple[list[dict], str]:
    of = calibrate(args, args.seeds)
    known, rows, lines = {name(p): p for p in points()}, [], []
    for label in args.sets:
        point = {**known[label], "D": args.delay}
        size = ratios(args, point, args.step_ms, of, [(1.0, 5, g) for g in ([args.output] if args.output else OUTPUT)], around=(0,))
        mean = {g: statistics.mean(by_seed(size, output_ns=g)) for g in dict.fromkeys(r["output_ns"] for r in size)}
        output = min(mean, key=lambda g: abs(mean[g] - 0.885))
        found = ratios(args, point, args.step_ms, of, [(x, 5, output) for x in STRENGTHS] + [(1.0, i, output) for i in INTERVALS if i != 5])
        rows += [{**r, "part": part} for part, some in (("size", size), ("curve", found)) for r in some]
        curve = {x: by_seed(found, strength=x, interval_ms=5) for x in STRENGTHS}
        course = {i: by_seed(found, strength=1.0, interval_ms=i) for i in INTERVALS}
        form = shape({x: 1 - statistics.mean(v) for x, v in curve.items()})
        means = {i: statistics.mean(v) for i, v in course.items()}
        misses = [f"shape at {x}" for x in outside(form)] + ([] if SIZE[0] <= means[5] <= SIZE[1] else ["size"]) + time_misses(means)
        error = lambda v: statistics.stdev(v) / math.sqrt(len(v)) if len(v) > 1 else math.nan  # noqa: E731
        lines += [f"## {name(point)}", "", f"Step {args.step_ms} ms, seeds {args.seeds}. `IN IbIn-MN` (nS) and the reflex at the motor threshold "
                  "and 5 ms: " + ", ".join(f"{g:g} {v:.3f}" for g, v in mean.items()) + f". Taken: {output:g}. Outside: {', '.join(misses) or 'none'}.", "",
                  "| strength, at 5 ms | " + " | ".join(f"{x:g}" for x in STRENGTHS) + " |", "|" + "---|" * (len(STRENGTHS) + 1),
                  "| shape, people | " + " | ".join(f"{PEOPLE[x]:.2f}" for x in STRENGTHS) + " |",
                  "| shape | " + " | ".join(f"{form[x]:.2f}" for x in STRENGTHS) + " |",
                  "| reflex over the test (standard error) | " + " | ".join(f"{statistics.mean(v):.3f} ({error(v):.3f})" for v in curve.values()) + " |",
                  "| interneurons | " + " | ".join(f"{statistics.mean(r['fired'] for r in found if (r['strength'], r['interval_ms']) == (x, 5)):.0f}"
                                                   for x in STRENGTHS) + " |", "",
                  "| interval (ms), at the motor threshold | " + " | ".join(map(str, INTERVALS)) + " |", "|" + "---|" * (len(INTERVALS) + 1),
                  "| reflex over the test (standard error) | " + " | ".join(f"{statistics.mean(v):.3f} ({error(v):.3f})" for v in course.values()) + " |", ""]
    return rows, "\n".join(lines) + "\n"


def keep(args) -> tuple[list[dict], str]:
    """The Ib fibres of the soleus and of the gastrocnemii with the thresholds of the set, on their own nerve."""
    known, triceps = {name(p): p for p in points()}, ("SOL", "MG", "LG")
    test = si.ankle("ib-of-the-triceps", args.profile)
    spec = importlib.util.spec_from_file_location("calibrated", si.ROOT / "scripts" / "calibrated-scenarios.py")
    calibrated = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(calibrated)
    diff = json.loads((si.ROOT / "scenarios/calibrated/posterior-root-reflexes.diff.json").read_text(encoding="utf-8"))
    roots = si.Scenario.from_json(calibrated.build_text({**diff, "profile": args.profile}, "posterior-root-reflexes"))
    rows = []
    for s in (test, roots):
        si.turn_on(s, "IN_ext", "IbIn")
        for m in triceps:
            si.turn_on(s, m, "Ib")
    off = {f"NEURON_TYPE:CD_NUCLEUS={m},CD_NEURON_TYPE=Ib:ACTIVE": 0 for m in triceps}
    sets = [("no Ib fibres", {**changes(NOW, OUTPUT[0], triceps), **off})]
    sets += [(label, {**changes(known[label], args.output, triceps), **{k: 1 for k in off}}) for label in args.sets]
    for (label, change), seed in itertools.product(sets, args.seeds):
        currents = (5.2, 5.5, 6, 7, 8, 10, 12)
        got = rs.runs(test, [{**si.pulses(seed, EMPTY, ptn=c), **change} for c in currents], si.REFLEX, args.jobs)
        rows += [{"set": label, "protocol": "H reflex", "seed": seed, "current_ma": c, "sol_mv": r["h"]} for c, r in zip(currents, got)]
        currents = (5, 5.8, 7, 9, 12)
        runs = [{"seed": seed, "durationMs": 60.0, **change, **{n + k: v for n in (si.PTN, si.CPN) for k, v in
                 (("PEAK", c), ("START", 5), ("STOP", 8), ("FREQUENCY", 0))}} for c in currents]
        got = rs.runs(roots, runs, {"sol": "p2p(emg-SOL,16,40)"}, args.jobs)
        rows += [{"set": label, "protocol": "posterior roots", "seed": seed, "current_ma": c, "sol_mv": r["sol"]} for c, r in zip(currents, got)]
    lines = ["The reflex of the soleus (mV), mean of the seeds, and over that with no Ib fibres.", "",
             "| protocol | current (mA) | " + " | ".join(label for label, _ in sets) + " |", "|" + "---|" * (len(sets) + 2)]
    for protocol, c in dict.fromkeys((r["protocol"], r["current_ma"]) for r in rows):
        of = [statistics.mean(r["sol_mv"] for r in rows if (r["set"], r["protocol"], r["current_ma"]) == (label, protocol, c)) for label, _ in sets]
        lines.append(f"| {protocol} | {c:g} | {of[0]:.2f} | " + " | ".join(f"{v:.2f}; {v / of[0]:.2f}" if of[0] else "—" for v in of[1:]) + " |")
    return rows, "\n".join(lines) + "\n"


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("stage", choices=["count", "reflex", "keep"])
    p.add_argument("--out", required=True)
    p.add_argument("--profile", default="ankle-3")
    p.add_argument("--seeds", type=int, nargs="+", help="1 and 2 in count, 1 to 5 in reflex, 1 to 3 in keep")
    p.add_argument("--sets", nargs="+", default=[], help="reflex and keep: the sets, as the table of count names them")
    p.add_argument("--output", type=float, help="IN IbIn-MN (nS): the one to use, in place of the one that gives the size of people")
    p.add_argument("--delay", type=float, default=0.3, help="reflex: the delay of the synapse of the Ib fibres on the interneurons (ms)")
    p.add_argument("--step-ms", type=float, default=0.05, help="reflex: the time step; the pulse lasts 1.05 ms with each")
    p.add_argument("--jobs", type=int, default=2, help="runs at the same time")
    args = p.parse_args(argv)
    args.seeds = args.seeds or {"count": [1, 2], "reflex": [1, 2, 3, 4, 5], "keep": [1, 2, 3]}[args.stage]
    if args.stage != "count" and not args.sets:
        p.error("reflex and keep need --sets")
    if args.stage == "keep" and args.output is None:
        p.error("keep needs --output")
    rs.write(args, *{"count": count, "reflex": reflex, "keep": keep}[args.stage](args))


if __name__ == "__main__":
    main()
