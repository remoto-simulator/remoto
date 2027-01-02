"""Reciprocal, recurrent and Ib inhibition of the soleus at rest, one protocol of people for each (issue #201).

Each circuit is measured as it was in people lying or sitting at rest, on ``legacy-h-reflex-conditioned``
with the profile of the ankle (``scenarios/calibrated/profiles/``) and the neurons the protocol needs turned on.
Nothing is fit here: the profile is used as it is. ``--profile`` chooses its version: ``ankle-3``, that
of the results in ``MODEL-NOTES.md``, ``ankle-1``, that of the tables of section 45, or ``ankle``, the current one.

- ``reciprocal``: a pulse of 1 ms on the common peroneal nerve at the motor threshold of the tibialis
  anterior, then the test reflex, at 0 to 10 ms (Crone et al., 1987; Hirabayashi et al., 2018). With ``--strengths``
  the pulse comes by 2 ms and changes in size, as in Fig. 1B of Crone et al. (1987) (issue #211).
- ``recurrent``: a pulse on the posterior tibial nerve that gives a reflex H1 with little or no M wave, then a
  supramaximal one 10 ms later, whose reflex H' comes only from the motoneurons of H1 (Bussel and
  Pierrot-Deseilligny, 1977, Fig. 6). ``--renshaw`` chooses the connections of the Renshaw cells: ``dense``
  (100%, ``legacy-full-model``), ``sparse`` (4 and 6%, ``legacy-recurrent-inhibition``) or ``off``.
- ``ib``: a pulse on the nerve of the medial gastrocnemius at the motor threshold of that muscle, then the
  test reflex, at 2 to 10 ms (Yanagawa et al., 1991; Delwaide and Oliver, 1988). ReMoto has no nerve of the
  medial gastrocnemius alone, so the common peroneal nerve stands for it: its Ib axons take the number,
  the velocities, the thresholds and the synapses of those of the medial gastrocnemius, its Ia axons are
  off, and it is as long as the tibial nerve. The Ia axons of the medial gastrocnemius have no synapse on
  the soleus in ReMoto, so what the pulse does below the motor threshold is the Ib pathway alone. With
  ``--ib-threshold ia`` the Ib axons take the thresholds of the Ia axons. With ``--strengths`` and
  ``--interval 5`` the pulse changes in size, as in Fig. 3 of Gritti and Schieppati (1989) (issue #215).

Each seed is a run with its own draws, and so with thresholds of its own: as each person, it has its motor threshold
(the smallest current with an M wave of 0.1 mV, in steps of 2%) and its test current (the reflex nearest
to 20% of the maximal M wave) found first. EMG without noise, peak to peak. The conditioned reflex is over
the test reflex alone of the same seed. With ``--set`` any number of the scenario changes, for a
diagnosis: ``--set "CONDUCTANCE_TYPE:CD_NUCLEUS=SOL,CD_CONDUCTANCE_TYPE=IN IaIn-MN S:GMAX=10"``.

Writes ``<circuit>.csv`` (one line per run) and ``<circuit>.md`` under ``--out``.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/spinal_inhibition.py reciprocal --out ../inhibition
"""

import argparse
import csv
import importlib.util
import math
import statistics
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python" / "src"))

from pyremoto import Scenario  # noqa: E402
from pyremoto.sweep import sweep_local  # noqa: E402

BASE = "legacy-h-reflex-conditioned"
TEST_MS = 40.0
MOTOR = ("S", "FR", "FF")
PTN, CPN = "NERVE:CD_NERVE=PTN:", "NERVE:CD_NERVE=CPN:"
SECOND = "settings.nerveStimulus.PTN.secondPulse"
SUPRAMAXIMAL_MA = 30.0
THRESHOLD_MV = 0.1  # an M wave
TEST_SHARE = 0.20  # of the maximal M wave
CURVE_MA = (4.8, 5.0, 5.1, 5.2, 5.3, 5.4, 5.5, 5.6, 5.8, 6.0)
RENSHAW = {"dense": (100, 100), "sparse": (4, 6)}  # to the motoneurons, from them (%)
REFLEX = {"m": "p2p(emg-SOL,42,60)", "h": "p2p(emg-SOL,60,85)", "units": "units(spikes-SOL,60,85)"}


def ankle(name: str, profile: str) -> Scenario:
    """The scenario of the H reflex with the profile of the ankle, as a calibrated clone has it."""
    spec = importlib.util.spec_from_file_location("calibrated", ROOT / "scripts" / "calibrated-scenarios.py")
    calibrated = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(calibrated)
    return Scenario.from_json(calibrated.build_text(
        {"from": BASE, "origin": {"name": name, "source": "ReMoto 4"}, "name": name,
         "description": __doc__.split("\n")[0], "profile": profile}, name))


def turn_on(s: Scenario, nucleus: str, *types: str) -> None:
    for kind in types:
        if s.table("NEURON_TYPE").set({"ACTIVE": 1}, CD_NUCLEUS=nucleus, CD_NEURON_TYPE=kind) != 1:
            raise KeyError(f"no {nucleus} {kind} in the scenario")


def scenario(args) -> Scenario:
    s = ankle(f"{args.circuit}-inhibition-at-rest", args.profile)
    if args.circuit == "reciprocal":
        turn_on(s, "TA", *MOTOR)
    elif args.circuit == "recurrent" and args.renshaw != "off":
        turn_on(s, "IN_ext", "RC")
        out, back = RENSHAW[args.renshaw]
        table = s.table("CONDUCTANCE_TYPE")
        for kind in MOTOR:
            table.set({"CONNECTIVITY": out}, CD_NUCLEUS="SOL", CD_CONDUCTANCE_TYPE=f"IN RC-MN {kind}")
            table.set({"CONNECTIVITY": back}, CD_NUCLEUS="IN_ext", CD_NUCLEUS_PRE="SOL",
                      CD_CONDUCTANCE_TYPE=f"MN {kind}-IN RC")
    elif args.circuit == "ib":
        turn_on(s, "TA", *MOTOR, "Ib")
        turn_on(s, "IN_ext", "IbIn")
        neurons = s.table("NEURON_TYPE")
        neurons.set({"ACTIVE": 0}, CD_NUCLEUS="TA", CD_NEURON_TYPE="Ia")
        of = neurons.rows(CD_NUCLEUS="MG", CD_NEURON_TYPE="Ib")[0]
        limits = neurons.rows(CD_NUCLEUS="MG", CD_NEURON_TYPE="Ia")[0] if args.ib_threshold == "ia" else of
        neurons.set({**{k: of[k] for k in ("QUANTITY", "AXON_VELOCITY1", "AXON_VELOCITY2")},
                     **{k: limits[k] for k in ("AXON_THRESHOLD1", "AXON_THRESHOLD2")}},
                    CD_NUCLEUS="TA", CD_NEURON_TYPE="Ib")
        if s.table("CONDUCTANCE_TYPE").set({"CD_NUCLEUS_PRE": "TA"}, CD_NUCLEUS="IN_ext", CD_NUCLEUS_PRE="MG",
                                           CD_CONDUCTANCE_TYPE="AF Ib-IN IbIn") != 1:
            raise KeyError("no synapse of the Ib axons of the MG on the Ib interneurons in the scenario")
        nerves = s.table("NERVE")
        nerves.set({"STIMULUS_SPINAL_ENTRY": nerves.rows(CD_NERVE="PTN")[0]["STIMULUS_SPINAL_ENTRY"]}, CD_NERVE="CPN")
    if args.circuit == "recurrent":
        s.settings["nerveStimulus"]["PTN"].update(secondPulseInterval=10, secondPulsePeak=0)
    s.step_ms = args.step_ms
    return s


def pulses(seed: int, args, ptn: float = 0, cpn: float = 0, interval: float = 0, first: float = 0) -> dict:
    """One run: the test of ``ptn`` mA at TEST_MS, and before it, by ``interval`` ms, ``cpn`` mA on the common
    peroneal nerve or, in ``recurrent``, by 10 ms, ``first`` mA on the posterior tibial nerve itself."""
    row = {"seed": seed, "durationMs": 95.0, CPN + "ACTIVE": 1 if cpn else 0, CPN + "PEAK": cpn or 1,
           CPN + "START": TEST_MS - interval, CPN + "STOP": TEST_MS - interval + 5,
           PTN + "STOP": TEST_MS + 5, PTN + "PEAK": ptn, PTN + "START": TEST_MS, **args.set}
    if args.circuit == "recurrent":
        row.update({PTN + "PEAK": first, PTN + "START": TEST_MS - 10, SECOND + "Peak": ptn})
    return row


def motor_threshold(currents, waves) -> float:
    return next((c for c, wave in zip(currents, waves) if wave >= THRESHOLD_MV), math.nan)


def conditioned(s: Scenario, seed: int, args, intervals, extra: dict, strengths=None) -> list[dict]:
    """The reflex by interval of one seed: its maximal M wave, its test, its motor threshold, then the curve,
    with the conditioning pulse at each of ``strengths`` times that threshold."""
    def run(rows, measures):
        return sweep_local(s, design=rows, measures=measures)
    strengths = strengths or [args.strength]
    level = run([pulses(seed, args, ptn=c) for c in (SUPRAMAXIMAL_MA, *CURVE_MA)], REFLEX)
    m_max = level[0]["m"]
    test = min(zip(CURVE_MA, level[1:]), key=lambda x: abs(x[1]["h"] / m_max - TEST_SHARE))[0]
    def threshold_in(steps):
        currents = [round(10 * 1.02 ** i, 2) for i in steps]
        found = run([pulses(seed, args, cpn=c) for c in currents], {"wave": "p2p(emg-TA,42,60)"})
        return motor_threshold(currents, [r["wave"] for r in found])
    threshold = threshold_in(range(9))
    if threshold == 10:  # the lowest of these: in version 5 of the profile the threshold is below it
        threshold = threshold_in(range(-35, 1))
    if math.isnan(threshold) or threshold == round(10 * 1.02 ** -35, 2):
        raise SystemExit(f"seed {seed}: the motor threshold, an M wave of {THRESHOLD_MV} mV, is not between 5 and 11.7 mA")
    points = [(math.nan, 0)] + [(i, x) for x in strengths for i in intervals]
    curve = run([pulses(seed, args, ptn=test, cpn=threshold * x, interval=0 if math.isnan(i) else i) for i, x in points],
                {**REFLEX, **extra})
    return [{"seed": seed, "strength": x, "interval_ms": i, "conditioning_ma": threshold * x, "test_ma": test,
             "m_max_mv": m_max, "h_mv": r["h"], "h_over_m_max": r["h"] / m_max, "h_over_test": r["h"] / curve[0]["h"],
             "units": r["units"], **{k: r[k] for k in extra}}
            for (i, x), r in zip(points, curve)]


def reciprocal(s: Scenario, seed: int, args) -> list[dict]:
    intervals = (args.interval,) if args.strengths else (0, 1, 2, 3, 4, 5, 6, 8, 10)
    return conditioned(s, seed, args, intervals, {"ia": "units(spikes-stimulus-TA-Ia,0,95)",
                                                  "interneurons": "units(spikes-IN_ext-IaIn,0,95)"}, args.strengths)


def ib(s: Scenario, seed: int, args) -> list[dict]:
    if not args.strengths:
        return conditioned(s, seed, args, (2, 3, 4, 5, 6, 8, 10),
                           {"ib": "units(spikes-stimulus-TA-Ib,0,95)", "interneurons": "units(spikes-IN_ext-IbIn,0,95)"})
    # above the motor threshold the twitch fires the tendon organs too, later: these windows have the volley of the pulse alone
    at = TEST_MS - args.interval
    return conditioned(s, seed, args, (args.interval,), {"ib": f"units(spikes-stimulus-TA-Ib,{at - 1:g},{at + 3:g})",
                                                         "interneurons": f"units(spikes-IN_ext-IbIn,{at + 8:g},{at + 17:g})"}, args.strengths)


def recurrent(s: Scenario, seed: int, args) -> list[dict]:
    """H1 of each current alone, then with the supramaximal pulse 10 ms later. The window of H' is the one
    after the M wave of that pulse, whose tail is still in it: ``tail_mv`` is what the pulse gives there alone, so
    ``h2_over_h1`` is an upper bound, and ``units_again`` is the share of the motoneurons of H1 that fire again."""
    measures = {"m1": "p2p(emg-SOL,32,50)", "h1": "p2p(emg-SOL,50,75)", "m": REFLEX["m"], "h2": "p2p(emg-SOL,66,92)",
                "fired": "units(spikes-soma-SOL,34,47)", "again": "units(spikes-SOL,64,95)"}
    currents = args.currents
    rows = sweep_local(s, design=[pulses(seed, args, ptn=SUPRAMAXIMAL_MA)]
                       + [pulses(seed, args, ptn=p, first=c) for c in currents for p in (0, SUPRAMAXIMAL_MA)],
                       measures=measures)
    m_max = rows[0]["m"]
    return [{"seed": seed, "first_ma": c, "m_max_mv": m_max, "m1_mv": a["m1"], "h1_mv": a["h1"],
             "h1_over_m_max": a["h1"] / m_max, "h1_units": a["fired"], "h2_mv": b["h2"], "tail_mv": rows[0]["h2"],
             "h2_over_h1": b["h2"] / a["h1"], "h2_units": b["again"], "tail_units": rows[0]["again"],
             "units_again": b["again"] / a["fired"] if a["fired"] else math.nan}
            for c, a, b in zip(currents, rows[1::2], rows[2::2])]


def mean_range(values) -> str:
    values = [v for v in values if not math.isnan(v)]
    return f"{statistics.mean(values):.2f} ({min(values):.2f} to {max(values):.2f})" if values else "—"


def report(rows: list[dict], args) -> str:
    key = "first_ma" if args.circuit == "recurrent" else "strength" if args.strengths else "interval_ms"
    shown = [k for k in rows[0] if k not in ("seed", "strength", "interval_ms", key)]
    pulse = f"by {args.interval:g} ms, at the strengths of the table" if args.strengths else f"at {args.strength:g}"
    lines = [f"# {args.circuit}, {len(args.seeds)} seeds, step {args.step_ms} ms", "",
             f"Mean (smallest to largest of the seeds). Renshaw: {args.renshaw}; Ib thresholds: {args.ib_threshold}; "
             f"conditioning {pulse} times the motor threshold; changed: {args.set or 'nothing'}.", "",
             "| " + " | ".join([key, *shown]) + " |", "|" + "---|" * (len(shown) + 1)]
    for value in dict.fromkeys(str(r[key]) for r in rows):
        group = [r for r in rows if str(r[key]) == value]
        lines.append("| " + " | ".join([value.replace("nan", "test alone"), *(mean_range([r[k] for r in group]) for k in shown)]) + " |")
    if args.circuit != "recurrent" and not args.strengths:
        best = [min(r["h_over_test"] for r in rows if r["seed"] == s and 1.5 <= r["interval_ms"] <= 10) for s in args.seeds]
        lines += ["", f"Smallest conditioned reflex of each seed from 2 ms on: {mean_range(best)} of the test."]
    return "\n".join(lines) + "\n"


def changed(text: str) -> tuple[str, float]:
    address, _, value = text.rpartition("=")
    return address, float(value)


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("circuit", choices=["reciprocal", "recurrent", "ib"])
    p.add_argument("--out", required=True)
    p.add_argument("--profile", default="ankle-3",
                   help="ankle-3 (that of the results in the notes), ankle (the current version), ankle-2 (section 37.9) or ankle-1 (section 45)")
    p.add_argument("--seeds", type=int, nargs="+", default=[1, 2, 3, 4, 5])
    p.add_argument("--step-ms", type=float, default=0.05)
    p.add_argument("--jobs", type=int, default=2, help="seeds at the same time")
    p.add_argument("--strength", type=float, default=1.0, help="the conditioning pulse over the motor threshold")
    p.add_argument("--strengths", type=float, nargs="+", metavar="TIMES",
                   help="reciprocal and ib: the curve by the strength of the conditioning pulse, at one interval, in place of the time course")
    p.add_argument("--interval", type=float, default=2.0, help="with --strengths, the interval (ms)")
    p.add_argument("--renshaw", choices=["dense", "sparse", "off"], default="dense")
    p.add_argument("--ib-threshold", choices=["profile", "ia"], default="profile")
    p.add_argument("--currents", type=float, nargs="+", default=[5.1, 5.3, 5.6, 6.0, 10.0],
                   help="recurrent: the first pulse (mA)")
    p.add_argument("--set", type=changed, action="append", default=[], metavar="ADDRESS=VALUE")
    args = p.parse_args(argv)
    if args.strengths and args.circuit == "recurrent":
        p.error("--strengths is only of reciprocal and ib")
    args.set = dict(args.set)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    s = scenario(args)
    with ThreadPoolExecutor(args.jobs) as pool:
        rows = [r for part in pool.map(lambda seed: globals()[args.circuit](s, seed, args), args.seeds) for r in part]
    with (out / f"{args.circuit}.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0]), lineterminator="\n")
        w.writeheader()
        w.writerows(rows)
    text = report(rows, args)
    (out / f"{args.circuit}.md").write_text(text, encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
