"""The conditions of the twelve measures of the second gate (13 to 24), as scenarios of ReMoto.

The protocol is section 42.6 of ``docs/model-notes/calibration-and-person.md``; the numbers of the measures are those of its
table, and they go on from the first gate. What the two gates share, the commands, the course of a triangle and the
duration of a run, is in ``conditions.py``. Nothing here has a value of people.

The scenarios are the public ones, as they are in the repository: release 4.15.0 has them with version 5 of the ankle
profile, which is the one that is tested. Only measure 24 starts from a scenario that the release does not have with the
profile, and it is built here.
"""

from __future__ import annotations

import json
from dataclasses import replace
from functools import lru_cache
from typing import Sequence

import conditions as c
from conditions import CALIBRATED, COMPARATOR, TIBIALIS, TRICEPS, Contraction
from pyremoto import Scenario

#: The calibrated model with the sensory fibres of the contracting muscles on. It is published beside 13 to 18, and does
#: not count.
FIBRES_ON = "fibres-on"
MEASURES = tuple(range(13, 25))
#: The measures of a voluntary contraction, which the condition with the fibres on repeats.
POOL = tuple(range(13, 19))
SEEDS = (11, 12, 13, 14, 15)
#: What each model runs.
ASKED = {CALIBRATED: MEASURES, COMPARATOR: MEASURES, FIBRES_ON: POOL}

#: The scenario of each measure in the calibrated model and in the comparator.
SCENARIOS = {
    13: ("coherence-triceps-30-mvc-noise", "legacy-trapezoid-triceps"),
    14: ("coherence-triceps-30-mvc-noise", "legacy-trapezoid-triceps"),
    15: ("trapezoid-triceps", "legacy-trapezoid-triceps"),
    16: ("trapezoid-triceps", "legacy-trapezoid-triceps"),
    17: ("delta-f-ta", "legacy-delta-f-ta"),
    18: ("coherence-triceps-30-mvc-noise", "legacy-trapezoid-triceps"),
    19: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    20: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    21: ("maximal-contraction-triceps", "legacy-trapezoid-triceps"),
    22: ("delta-f-ta", "legacy-delta-f-ta"),
    23: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    24: ("legacy-stretch-reflex", "legacy-stretch-reflex"),
}
PROFILE, PROFILE_VERSION = "ankle-5", 5
#: The release that is tested, and the SHA-256 of its runner, ``remoto-cli-4.15.0.jar``.
RELEASE = "v4.15.0"
JAR_SHA256 = "e9750a6e92f2041d6e2933e8756ef10292a7078eb3f7a0ff27e40bd4a0679f36"

#: With the fibres on, everything of a contraction is this much later: the ramp starts at 3 s and not at 1 s, after the
#: discharge with which the spindle starts.
LATER_MS = 2000.0
#: The fusimotor activity with the fibres on, in spikes/s.
GAMMA = {"gammaDynamic": 50.0, "gammaStatic": 48.0}

_START = c.RAMP_START
#: Measures 13 and 14: the 10 s of the hold at 40%, after a ramp of 10% of the maximum per second.
HOLD_40 = (_START + 4000.0, _START + 14000.0)
#: Measure 17: the 10 s of the hold at 50%, after a ramp of 5% per second.
HOLD_50 = (_START + 10000.0, _START + 20000.0)
#: Measure 18: from 7 to 11 s after the start of a contraction of 12 s, its ramp included.
HOLD_20 = (_START + 7000.0, _START + 11000.0)

#: The pulse of 22 comes in the middle of the window where the torque of its constant command is read.
CONTRACTION_PULSE = 2000.0
CONTRACTIONS = {
    13: Contraction("hold", TRICEPS, 0.0, 0.40, 4000.0, HOLD_40[1], HOLD_40),
    15: Contraction("triangle", TRICEPS, 0.0, 0.20, end_ms=c.TRIANGLE_STOP),
    17: Contraction("hold", TIBIALIS, 0.0, 0.50, 10000.0, HOLD_50[1], HOLD_50),
    18: Contraction("hold", TRICEPS, 5.0, 0.20, 2000.0, _START + 12000.0, HOLD_20),
    21: Contraction("maximal", TRICEPS, 0.0, 1.0),
    22: Contraction("background", TIBIALIS, 0.0, 0.125, end_ms=2500.0, window=(1500.0, 2500.0)),
}
CONTRACTIONS[14], CONTRACTIONS[16] = CONTRACTIONS[13], CONTRACTIONS[15]

#: The ankle of the measures with no voluntary contraction, in degrees of dorsiflexion.
ANGLES = {19: -20.0, 20: 0.0, 21: 0.0, 22: 0.0, 23: 0.0, 24: 0.0}
TIBIAL, FIBULAR = "PTN", "CPN"
#: The nerve of the curve at rest of each measure, and the width of its pulse in ms. The article of 19 does not give the width:
#: it is that of the scenario.
NERVES = {19: (FIBULAR, 1.0), 20: (TIBIAL, 0.2), 21: (TIBIAL, 1.0), 22: (FIBULAR, 1.0), 23: (TIBIAL, 1.0), 24: (TIBIAL, 1.0)}
#: The measures whose scenario has a command, which is zero in the curve at rest, and its muscles.
RESTS = {21: TRICEPS, 22: TIBIALIS, 24: TRICEPS}
#: The muscles whose nerve fibres or motoneurons an experiment switches on, and the nerve of its pulse.
MOTONEURONS = ("S", "FR", "FF")

#: Measure 21: six pulses 9 s apart.
V_PULSES = tuple(2000.0 + 9000.0 * k for k in range(6))
V_END = V_PULSES[-1] + 100.0
V_WINDOW = (30.0, 60.0)

#: Measure 24: the background, in % of the mean rectified EMG of the largest M wave, and how near to it is enough.
BACKGROUND_PERCENT, BACKGROUND_TOLERANCE = 1.4, 0.1
#: 6° in a straight line at 250°/s, held until 500 ms after the start and back in 700 ms.
TURN_DEG, TURN_MS = 6.0, 24.0
TURN_STARTS = tuple(4000.0 + 5000.0 * k for k in range(9))
TURNS_END = TURN_STARTS[-1] + 200.0
#: The run that looks for the background of 24: the EMG of its last 2 s, and then the pulse of the largest M wave.
BACKGROUND_WINDOW, BACKGROUND_PULSE, BACKGROUND_END = (4000.0, 5998.0), 6000.0, 6060.0


# ---------------------------------------------------------------------------- the scenarios


def scenario_name(model: str, measure: int) -> str:
    """The scenario a measure starts from, as it is said to people."""
    name = SCENARIOS[measure][model == COMPARATOR]
    if measure == 24 and model != COMPARATOR:
        name += " + profile"
    return name + (" with the sensory fibres on" if model == FIBRES_ON else "")


def base(model: str, measure: int, step_factor: float = 1.0, seed: int = SEEDS[0]) -> Scenario:
    """The scenario of a measure at one step and one seed, with what the experiment switches on. The angle, the command
    and the stimulus come later."""
    name = SCENARIOS[measure][model == COMPARATOR]
    if measure == 24 and model != COMPARATOR:
        found = Scenario.from_json(_stretch_with_profile())
    else:
        found = Scenario.load(c.REPO / "scenarios" / f"{name}.json")
    if "subjectSeed" in found.settings:
        raise ValueError(f"{name}: subjectSeed is set, and each seed must be another person (section 42.3)")
    found.step_ms = found.step_ms * step_factor
    found.seed = seed
    if measure in (17, 22):
        # the series of this scenario is its triangle, and not a slow input on the command
        found.settings.pop("tractSeries")
    if measure in (19, 22):
        _rule_of_the_width(found)
    for muscle, kinds in _switched_on(model, measure):
        switch_on(found, muscle, kinds)
    if model == FIBRES_ON:
        fibres_on(found, CONTRACTIONS[measure].muscles)
    return found


@lru_cache
def _stretch_with_profile() -> str:
    """The scenario of the stretch with the profile on it: none of its task is of the calibration."""
    built, name = c.builder(), SCENARIOS[24][0]
    scenario = json.loads(built.build_text({"from": name, "name": f"{name} with the profile of the ankle",
                                            "description": "A scenario of the second gate (section 42.6 of the model notes).",
                                            "origin": {"source": "ReMoto 4"}}, name))
    profile = built.profile(PROFILE)
    built._apply(scenario["legacy"], profile, f"{name} profile {PROFILE}", counted=False)
    scenario["origin"]["model"] = built.model(profile)
    return built.dumps(scenario)


def _rule_of_the_width(scenario: Scenario) -> None:
    """The rule that the profile gives for the width of a pulse on the tibial nerve, on the fibular one too. The comparator
    has none."""
    rules = scenario.settings.get("nerveStimulus")
    if rules:
        rules[FIBULAR] = dict(rules[TIBIAL])


def _switched_on(model: str, measure: int) -> list[tuple[str, tuple[str, ...]]]:
    """What the experiment switches on. The comparator gets the motoneurons too, where its scenario has them off and the
    calibrated one has them on."""
    found = {21: [(muscle, ("Ia",)) for muscle in TRICEPS], 22: [("TA", ("Ia",))], 23: [("MG", ("Ia",))]}.get(measure, [])
    if model == COMPARATOR:
        off = {19: TIBIALIS, 20: ("MG", "LG"), 23: ("MG", "LG")}.get(measure, ())
        found = found + [(muscle, MOTONEURONS) for muscle in off]
    return found


def switch_on(scenario: Scenario, nucleus: str, kinds: Sequence[str]) -> Scenario:
    for kind in kinds:
        if scenario.table("NEURON_TYPE").set({"ACTIVE": 1}, CD_NUCLEUS=nucleus, CD_NEURON_TYPE=kind) != 1:
            raise ValueError(f"the scenario has no row, or more than one, of {kind} in {nucleus}")
    return scenario


def fibres_on(scenario: Scenario, muscles: Sequence[str]) -> Scenario:
    """The Ia, Ib and II fibres of the muscles that contract, and the interneurons that take the Ib to their motoneurons.
    Without a muscle of the Hill type the spindle gets no length. The ``gII`` interneurons stay off, as with them on the
    model fires at rest (issue #281)."""
    for key in ("cdJointModel", "cdMuscleModel"):
        if scenario.settings.get(key) is not None:
            raise ValueError(f"the scenario already has a {key}")
    for muscle in muscles:
        switch_on(scenario, muscle, ("Ia", "Ib", "II"))
    switch_on(scenario, "IN_ext" if tuple(muscles) == TRICEPS else "IN_flex", ("IbIn",))
    scenario.settings.update(GAMMA, cdMuscleModel="hill")
    return scenario


def at_angle(scenario: Scenario, measure: int) -> Scenario:
    """The ankle of a measure with no voluntary contraction, still."""
    scenario.settings["jointAngle"] = ANGLES[measure]
    scenario.settings.pop("jointAngleSignal", None)
    return scenario


# ---------------------------------------------------------------------------- the commands


def later_ms(model: str) -> float:
    return LATER_MS if model == FIBRES_ON else 0.0


def of(model: str, measure: int) -> Contraction:
    """The contraction of a measure, with its times."""
    found, later = CONTRACTIONS[measure], later_ms(model)
    return replace(found, end_ms=found.end_ms + later, window=(found.window[0] + later, found.window[1] + later))


def write_command(scenario: Scenario, model: str, measure: int, points: Sequence[Sequence[float]] | None, size: float) -> Scenario:
    """The command of a contraction: the triangle, the hold or the constant rate, at one size. With the fibres on all of it,
    its slow input too, comes 2 s later, and what it starts from lasts that much longer."""
    asked = CONTRACTIONS[measure]
    if asked.kind == "triangle":
        c.triangle(scenario, asked.muscles, points, size)
    elif asked.kind == "hold":
        c.hold(scenario, asked, size)
    else:
        return c.constant(scenario, asked.muscles, size, of(model, measure).end_ms)
    later = later_ms(model)
    if later:
        series = scenario.settings["tractSeries"]
        c.set_series(scenario, {name.partition(":")[2]: [[0.0, given[0][1]]] + [[t + later, r] for t, r in given]
                                for name, given in series.items()}, scenario.duration_ms + later)
    return scenario


def at_rest(scenario: Scenario, muscles: Sequence[str], duration_ms: float = c.PULSE_END) -> Scenario:
    """No command at all, in a scenario that has a tract."""
    return c.constant(scenario, muscles, 0.0, duration_ms)


# ---------------------------------------------------------------------------- the pulses and the turns


def current_of(nerve: str) -> str:
    """The column of a design that holds the current of a nerve."""
    return f"NERVE:CD_NERVE={nerve}:PEAK"


def pulses(scenario: Scenario, nerve: str, current_ma: float, starts: Sequence[float] = (c.PULSE_START,), *,
           width_ms: float = 1.0, end_ms: float | None = None) -> Scenario:
    """One pulse, or several equally spaced, on one nerve, and none on the others: the scenario of the H reflex has its own on
    the tibial one. ``end_ms`` is the end of the run: that of the scenario if None."""
    period = starts[1] - starts[0] if len(starts) > 1 else 200.0        # a single pulse is that of the first gate
    for row in scenario.table("NERVE").rows():
        if row["CD_NERVE"] != nerve:
            scenario.table("NERVE").set({"ACTIVE": 0, "PEAK": 0.0}, CD_NERVE=row["CD_NERVE"])
    changed = scenario.table("NERVE").set(
        {"ACTIVE": 1, "START": starts[0], "STOP": starts[-1] + 45.0, "PEAK": round(float(current_ma), 4),
         "FREQUENCY": 1000.0 / period}, CD_NERVE=nerve)
    if changed != 1:
        raise ValueError(f"the scenario has {changed} rows of the nerve {nerve}")
    own = scenario.settings.setdefault("nerveStimulus", {}).setdefault(nerve, {}) if width_ms != 1.0 or len(starts) > 1 else {}
    if width_ms != 1.0:
        own["pulseWidth"] = width_ms
    if len(starts) > 1:
        own["pulseSteps"] = "width"     # every pulse lasts the same number of steps (issue #156)
    return scenario if end_ms is None else c.set_duration(scenario, end_ms)


def set_turns(scenario: Scenario) -> Scenario:
    """The nine turns of measure 24."""
    if scenario.settings.get("cdJointModel") != "imposed":
        raise ValueError("the turns need a scenario whose ankle follows an imposed angle")
    points = [[0.0, 0.0]]
    for start in TURN_STARTS:
        points += [[start, 0.0], [start + TURN_MS, TURN_DEG]]
        if start != TURN_STARTS[-1]:
            points += [[start + c.TURN_HELD, TURN_DEG], [start + c.TURN_HELD + c.TURN_BACK, 0.0]]
    points.append([TURNS_END, TURN_DEG])
    scenario.settings["jointAngleSignal"] = {
        "shape": "series", "tini": 0.0, "tfin": TURNS_END, "amp": 0.0, "freq": 0.0, "width": 0.0, "delay": 0.0,
        "modFreq": 0.0, "modFactor": 0.0, "points": points}
    return c.set_duration(scenario, TURNS_END)
