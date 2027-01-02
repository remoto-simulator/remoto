"""The conditions of the twelve measures of the gate, as scenarios of ReMoto.

The protocol is section 42 of ``docs/model-notes/calibration-and-person.md``; the numbers of the
measures are those of its table. This module says which scenario each measure starts from, in the
calibrated model and in the model before the calibration, and writes on it only what the experiment
sets: the angle of the ankle, the command of the contraction, the stimulus of the nerve, the turn of the
ankle and the duration. No value of people is here, and none is needed to run it: the program that compares is
``compare.py``.
"""

from __future__ import annotations

import importlib.util
import json
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path
from types import ModuleType
from typing import Sequence

import numpy as np

from pyremoto import Scenario

REPO = Path(__file__).resolve().parents[2]
#: The changes that made the calibrated scenarios of the gate, as they were when it ran (release 4.14.0). The public scenarios
#: were made again with version 5 of the profile and other commands (issue #194), and the gate keeps the tasks of its protocol.
TASKS = Path(__file__).resolve().parent / "tasks"

CALIBRATED, COMPARATOR = "calibrated", "comparator"
MODELS = (CALIBRATED, COMPARATOR)
#: The command of the maximal contraction of the comparator, spikes/s: that of its publications, and not the lowest one
#: that fires its whole pool (section 42.5, the note of 2026-12-27).
COMPARATOR_MAXIMUM_HZ = 250.0
MEASURES = tuple(range(1, 13))
SEEDS = (1, 2, 3, 4, 5)
#: the step of the scenario, and half of it
STEP_FACTORS = (1.0, 0.5)
#: the engine takes no run with more steps than this (``ScenarioValidator``)
MAX_STEPS = 2_000_000

#: The scenario of each measure in the calibrated model (section 42.2) and in the comparator (section 42.5,
#: 2026-12-24). The first one gives its task, and the values of the calibration come from the profile
#: (:func:`_with_profile`).
SCENARIOS = {
    1: ("trapezoid-triceps", "legacy-trapezoid-triceps"),
    2: ("delta-f-ta", "legacy-delta-f-ta"),
    3: ("delta-f-ta", "legacy-delta-f-ta"),
    4: ("coherence-triceps-30-mvc-noise", "legacy-trapezoid-triceps"),
    5: ("coherence-triceps-30-mvc-noise", "legacy-trapezoid-triceps"),
    6: ("coherence-ta-20-mvc", "legacy-trapezoid-ta"),
    7: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    8: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    9: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    10: ("h-reflex-depression", "legacy-h-reflex-m-wave"),
    11: ("h-reflex-m-wave", "legacy-h-reflex-m-wave"),
    12: ("legacy-stretch-reflex", "legacy-stretch-reflex"),
}
#: The profile of the calibrated model, and the version of it that the gate tests (issues #202 and #230). It has the number in
#: the name, so that a later version of the profile (issue #269) does not change what the gate tests.
PROFILE, PROFILE_VERSION = "ankle-3", 3
#: The versions of the profile made after the gate that can be put on its measures, as a comparison and not as a gate (``seen.py``).
SEEN = {"ankle-5": 5}
#: The axons of each tract in the scenarios as they are published. Version 3 of the profile has 3 and 4.5 times as many, and a
#: command that gives about the same input is that many times lower.
PUBLISHED_AXONS = 400
#: How many times deeper the slow part of the common input is with version 3 of the profile, in the scenario of the tibialis
#: anterior that has one: the depth chosen again for the coherence of its units (section 37.10). Version 5 has the same tract there and
#: keeps it (section 37.15).
SLOW_INPUT, SLOW_BELOW_HZ = {"coherence-ta-20-mvc": 1.25}, 10.0
#: What a calibrated scenario keeps of its own: the settings and the tables of its task. So are the rows of the
#: tracts and of the noise, their synapses, and which neurons are on.
TASK_SETTINGS = ("tractSeries", "tractStd")
TASK_TABLES = ("CONFIGURATION", "DESCENDING_COMMANDS", "NERVE")

TRICEPS, TIBIALIS = ("SOL", "MG", "LG"), ("TA",)
#: The tracts that can drive each group: one for the three muscles, or one for each of them.
_TRACTS = {TRICEPS: ("CM_ext", "RBE_ext", "RBI_ext"), TIBIALIS: ("CM_flex",)}


@dataclass(frozen=True)
class Contraction:
    """A voluntary contraction of the protocol: its muscles, its posture and its level."""

    kind: str                   # "triangle", "hold" or "background"
    muscles: tuple[str, ...]
    #: the angle of the ankle in degrees, positive into dorsiflexion as in the engine; 0 is 90° between leg and foot
    angle_deg: float
    #: the level, as a fraction of the maximal torque of the model in this posture
    level: float
    #: the ramp up to the hold, in ms
    ramp_ms: float = 0.0
    #: the end of the run, in ms
    end_ms: float = 0.0
    #: the window whose mean torque is the level, in ms; a triangle has the largest mean over 500 ms instead
    window: tuple[float, float] = (0.0, 0.0)


#: The triangle: 1 s at the base of the command, 10 s up, 10 s down and 1 s at the base, as in ``delta-f-ta``.
TRIANGLE_START, TRIANGLE_PEAK, TRIANGLE_END, TRIANGLE_STOP = 1000.0, 11000.0, 21000.0, 22000.0
PEAK_WINDOW_MS = 500.0
#: A hold starts its ramp here, after the same second at the base.
RAMP_START = 1000.0

_HOLD_10 = RAMP_START + 1000.0      # 10% of the maximum at 10% per second
#: Measures 4 and 5: the middle 6 s of the hold of 10 s.
STEADY = (_HOLD_10 + 2000.0, _HOLD_10 + 8000.0)
#: Measure 6: from 11 to 14 s after the start of the ramp, and the two windows of 3 s that follow.
TORQUE_WINDOWS = tuple((RAMP_START + a, RAMP_START + a + 3000.0) for a in (11000.0, 14000.0, 17000.0))

CONTRACTIONS = {
    1: Contraction("triangle", TRICEPS, -10.0, 0.20, end_ms=TRIANGLE_STOP),
    2: Contraction("triangle", TIBIALIS, -10.0, 0.20, end_ms=TRIANGLE_STOP),
    3: Contraction("triangle", TIBIALIS, 0.0, 0.20, end_ms=TRIANGLE_STOP),
    4: Contraction("hold", TRICEPS, 0.0, 0.10, 1000.0, _HOLD_10 + 10000.0, STEADY),
    6: Contraction("hold", TIBIALIS, -10.0, 0.30, 1500.0, TORQUE_WINDOWS[-1][1] + 500.0,
                   (TORQUE_WINDOWS[0][0], TORQUE_WINDOWS[-1][1])),
    12: Contraction("background", TRICEPS, 90.0 - 79.0, 0.10, end_ms=6000.0, window=(4000.0, 6000.0)),
}
CONTRACTIONS[5] = CONTRACTIONS[4]

#: Measure 12: the mean course of the footplate, scaled to a peak of 9.7° (section 42.5): ms, degrees.
TURN = tuple(zip(range(0, 70, 5), (0.0, 0.1, 0.6, 1.3, 2.4, 3.7, 5.0, 6.3, 7.2, 8.0, 8.7, 9.3, 9.6, 9.7)))
TURNS = 20
#: The first turn, the time from one to the next, and how the plate comes back: held until 500 ms after the start
#: of the turn and then back in 700 ms. 20 turns 10 s apart, as in people, do not fit in the longest run of the engine
#: at half the step (50 s): this is the largest whole tenth of a second that does.
FIRST_TURN, TURN_PERIOD, TURN_HELD, TURN_BACK = 4000.0, 2300.0, 500.0, 700.0
TURN_STARTS = tuple(FIRST_TURN + k * TURN_PERIOD for k in range(TURNS))
STRETCH_END = TURN_STARTS[-1] + 200.0

#: The pulse of a nerve scenario starts here, and one run of a single pulse ends here.
PULSE_START, PULSE_END = 5.0, 60.0
NERVE = "PTN"
#: The windows of the M wave and of the H reflex, in ms after the start of the pulse: those of ``remoto sweep
#: --protocol hm`` (section 14).
M_WINDOW, H_WINDOW = (2.0, 20.0), (20.0, 50.0)
TWITCH_END = 500.0
#: Measure 10: the pairs, 15 s apart as in people. The longest run at half the step has room for 4 of the 10.
PAIRS, PAIR_PERIOD, PAIR_INTERVAL = 4, 15000.0, 100.0


# ---------------------------------------------------------------------------- the scenarios


def scenario_name(model: str, measure: int) -> str:
    """The scenario a measure starts from, as it is said to people."""
    return SCENARIOS[measure][MODELS.index(model)] + (" + profile" if model == CALIBRATED else "")


def base(model: str, measure: int, step_factor: float = 1.0, seed: int = 1) -> Scenario:
    """The scenario of a measure at one step and one seed: in the comparator as the repository has it, and in the
    calibrated model with the profile."""
    name = SCENARIOS[measure][MODELS.index(model)]
    if model == CALIBRATED:
        found = Scenario.from_json(_with_profile(name))
    else:
        found = Scenario.load(REPO / "scenarios" / f"{name}.json")
    if "subjectSeed" in found.settings:
        raise ValueError(f"{name}: subjectSeed is set, and each seed must be another person (section 42.3)")
    found.step_ms = found.step_ms * step_factor
    found.seed = seed
    return found


def model_of(scenario: Scenario) -> dict | None:
    """The profile and the version that a scenario says it was built with; None when it names none."""
    return scenario.data.get("origin", {}).get("model")


def use(profile: str) -> None:
    """Puts another version of the profile in the calibrated model of this process: that of the gate, or one of :data:`SEEN`."""
    global PROFILE, PROFILE_VERSION
    PROFILE, PROFILE_VERSION = profile, {"ankle-3": 3, **SEEN}[profile]
    _with_profile.cache_clear()


@lru_cache
def builder() -> ModuleType:
    """The script that writes the calibrated scenarios."""
    spec = importlib.util.spec_from_file_location("calibrated_scenarios", REPO / "scripts" / "calibrated-scenarios.py")
    built = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(built)
    return built


def diff_of(name: str) -> dict:
    """The changes that made a calibrated scenario of the gate from its original; none in a scenario that is an original."""
    path = TASKS / f"{name}{builder().SUFFIX}"
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else {"from": name}


def is_task(change: dict) -> bool:
    """Whether a change of a table is of the task of a scenario, and not a value of the calibration."""
    where = change["where"]
    return (change["table"] in TASK_TABLES or set(change["set"]) == {"ACTIVE"}
            or (change["table"] == "NEURON_TYPE" and where.get("CD_NUCLEUS") == "DT")
            or (change["table"] == "CONDUCTANCE_TYPE"
                and str(where.get("CD_CONDUCTANCE_TYPE", "")).startswith(("TR ", "Noise "))))


@lru_cache
def _with_profile(name: str) -> str:
    """The text of a calibrated scenario as the gate tests it: the original, the task, and then the profile.

    The file of ``tasks/`` has the values of the calibration of its day. Here none of them is used: of its changes only
    those of the task are, and the profile comes last. So a value that a version of the profile changes is that of the
    profile, and one that it gives up is that of the original."""
    built, diff = builder(), diff_of(name)
    task = {"from": diff["from"], "name": f"{name} with the profile of the ankle",
            "description": "A scenario of the gate (section 42 of the model notes).", "origin": {"source": "ReMoto 4"},
            "settings": {k: v for k, v in diff.get("settings", {}).items() if k in TASK_SETTINGS},
            "tables": [change for change in diff.get("tables", []) if is_task(change)]}
    if "durationMs" in diff:
        task["durationMs"] = diff["durationMs"]
    scenario, profile = json.loads(built.build_text(task, name)), built.profile(PROFILE)
    built._apply(scenario["legacy"], profile, f"{name} profile {PROFILE}", counted=False)
    _same_axons(scenario["legacy"]["tables"]["NEURON_TYPE"])
    if name in SLOW_INPUT:
        series = scenario["legacy"]["settings"]["tractSeries"]
        for tract in series:
            series[tract] = deeper(series[tract], SLOW_INPUT[name])
    scenario["origin"]["model"] = built.model(profile)
    return built.dumps(scenario)


def _same_axons(types: dict) -> None:
    """In a scenario with a tract for each muscle of the triceps surae, those of the gastrocnemii are copies of that of the
    soleus (section 11), so they have as many axons. The profile names only the tract of the soleus, because in the other
    scenarios the names of the two stand for interneurons."""
    kind, active, axons = (types["columns"].index(k) for k in ("CD_NEURON_TYPE", "ACTIVE", "QUANTITY"))
    on = {row[kind]: row for row in types["rows"] if row[kind] in _TRACTS[TRICEPS] and row[active]}
    if "CM_ext" in on:
        for row in on.values():
            row[axons] = on["CM_ext"][axons]


def deeper(points: Sequence[Sequence[float]], gain: float) -> list[list[float]]:
    """A command whose slow part, below 10 Hz, is ``gain`` times as deep around the same mean. The points are equally spaced."""
    given = np.asarray(points, dtype=float)
    mean, step_s = given[:, 1].mean(), (given[1, 0] - given[0, 0]) / 1000.0
    if not np.allclose(np.diff(given[:, 0]), 1000.0 * step_s):
        raise ValueError("the points of the command are not equally spaced")
    parts = np.fft.rfft(given[:, 1] / mean - 1.0)
    parts[np.fft.rfftfreq(len(given), step_s) < SLOW_BELOW_HZ] *= gain
    rates = np.maximum(0.0, mean * (1.0 + np.fft.irfft(parts, len(given))))
    return [[float(t), round(float(r), 4)] for t, r in zip(given[:, 0], rates)]


def times_the_axons(scenario: Scenario, muscles: Sequence[str]) -> float:
    """How many times the axons of the published scenarios the tracts of these muscles have."""
    counts = {int(r["QUANTITY"]) for t in tracts(scenario, muscles)
              for r in scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=t)}
    if len(counts) != 1:
        raise ValueError(f"the tracts of {list(muscles)} have different numbers of axons: {sorted(counts)}")
    return counts.pop() / PUBLISHED_AXONS


def tracts(scenario: Scenario, muscles: Sequence[str]) -> list[str]:
    """The active tracts that drive these muscles: one, or one for each muscle in a scenario that has them."""
    active = {r["CD_NEURON_TYPE"] for r in scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT") if r["ACTIVE"]}
    found = [t for t in _TRACTS[tuple(muscles)] if t in active]
    if not found:
        raise ValueError(f"no active tract drives {list(muscles)}; active: {sorted(active)}")
    return found


def rest_rate(scenario: Scenario, tract: str) -> float:
    """The rate of a tract before the ramp of a hold, in spikes/s: that of the mean interval of the scenario, and zero
    in one whose command is a series from the start, which has no rate at rest."""
    mean = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)[0]["MEAN"]
    return 1000.0 / mean if mean else 0.0


def triangle_from_zero(scenario: Scenario) -> bool:
    """Whether the command of a triangle starts from zero and comes back to it, and not to the base of the scenario:
    where the persistent calcium current is on, with ``gammaCa`` above 0, and lasts (``persistentCalcium`` ``"sustained"``).
    The rule alone does not say it: the public scenarios have it written, with the current off (issue #226).

    There the base of these scenarios, which is below the threshold of a pool without the current, keeps units firing
    before and after the triangle (sections 17 and 17.1 of the model notes)."""
    level = sum(float(row["VALUE"]) for row in scenario.table("MISCELLANEOUS").rows(PROPERTY="gammaCa"))
    return level > 0 and scenario.settings.get("persistentCalcium") == "sustained"


def set_duration(scenario: Scenario, duration_ms: float) -> Scenario:
    scenario.duration_ms = duration_ms
    if round(duration_ms / scenario.step_ms) > MAX_STEPS:
        raise ValueError(f"{duration_ms:g} ms at {scenario.step_ms:g} ms is more than the {MAX_STEPS} steps of a run")
    return scenario


def in_posture(scenario: Scenario, contraction: Contraction) -> Scenario:
    """The ankle at the angle of the experiment and still: the course of a turn comes later."""
    scenario.settings["jointAngle"] = contraction.angle_deg
    scenario.settings.pop("jointAngleSignal", None)
    return scenario


def set_series(scenario: Scenario, commands: dict[str, list[list[float]]], duration_ms: float) -> Scenario:
    """The rate of each tract as points ``[ms, spikes/s]``, with its process and its order as the scenario has them."""
    for tract, points in commands.items():
        where = {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": tract}
        scenario.table("NEURON_TYPE").set({"MEAN": 0}, **where)
        scenario.table("DESCENDING_COMMANDS").set(
            {"CD_SIGNAL": "series", "MOD_TYPE": "rate", "TINI": 0, "TFIN": duration_ms, "AMP": 0, "FREQ": 0,
             "WIDTH": 0, "DELAY": 0}, **where)
        scenario.settings.setdefault("tractSeries", {})[f"DT:{tract}"] = [[float(t), round(float(r), 4)] for t, r in points]
    return set_duration(scenario, duration_ms)


# ---------------------------------------------------------------------------- the commands


def constant(scenario: Scenario, muscles: Sequence[str], rate_hz: float, duration_ms: float) -> Scenario:
    """The same rate from the start to the end, in the process of the scenario."""
    return set_series(scenario, {t: [[0.0, rate_hz], [duration_ms, rate_hz]] for t in tracts(scenario, muscles)},
                      duration_ms)


def triangle_of(rates: Sequence[float], torques: Sequence[float], peak: float) -> list[list[float]]:
    """The points of a command whose torque goes up and down in straight lines to ``peak``.

    ``rates`` and ``torques`` are the constant commands and the torque each one holds, from the base up. Each rate
    is reached when the triangle passes its torque, as the series of ``delta-f-ta`` was made (section 17)."""
    held = np.maximum.accumulate(np.abs(np.asarray(torques, dtype=float)))
    held = held - held[0]
    goal = peak - abs(float(torques[0]))
    if not 0 < goal <= held[-1]:
        raise ValueError(f"the triangle peaks at {peak:g} N·m, outside the torques of the constant commands")
    top = float(np.interp(goal, held, rates))
    up = [(TRIANGLE_START + (TRIANGLE_PEAK - TRIANGLE_START) * float(h) / goal, float(r))
          for r, h in zip(rates, held) if 0 < h < goal and r < top]
    base_hz = float(rates[0])
    rising = [(0.0, base_hz), (TRIANGLE_START, base_hz)] + up + [(TRIANGLE_PEAK, top)]
    falling = [(2 * TRIANGLE_PEAK - t, r) for t, r in reversed(rising[1:-1])]
    points = [list(p) for p in rising + falling + [(TRIANGLE_STOP, base_hz)]]
    return [p for k, p in enumerate(points) if k == 0 or p[0] > points[k - 1][0]]


def scaled(points: Sequence[Sequence[float]], gain: float) -> list[list[float]]:
    """The points of a triangle with the part above its base multiplied by ``gain``."""
    base_hz = points[0][1]
    return [[t, base_hz + gain * (r - base_hz)] for t, r in points]


def own_triangle(scenario: Scenario, muscles: Sequence[str]) -> list[list[float]]:
    """The triangle that the scenario of the tibialis anterior already has. Where it has to start from zero, all of it
    comes down by its base, as in section 17.2."""
    (tract,) = tracts(scenario, muscles)
    points = [list(p) for p in scenario.settings["tractSeries"][f"DT:{tract}"]]
    top = max(points, key=lambda p: p[1])
    if (points[0][0], top[0], points[-1][0]) != (0.0, TRIANGLE_PEAK, TRIANGLE_STOP):
        raise ValueError(f"{scenario.name}: the command is not the triangle of the protocol")
    if triangle_from_zero(scenario):
        return [[t, r - points[0][1]] for t, r in points]
    return points


def triangle(scenario: Scenario, muscles: Sequence[str], points: Sequence[Sequence[float]], gain: float) -> Scenario:
    return set_series(scenario, {t: scaled(points, gain) for t in tracts(scenario, muscles)}, TRIANGLE_STOP)


def hold(scenario: Scenario, contraction: Contraction, rate_hz: float) -> Scenario:
    """A ramp from the base to ``rate_hz`` and the hold, with the slow input that the scenario puts on its command.

    The slow input is the series of the scenario over its mean. It multiplies the command here, as there."""
    commands = {}
    for tract in tracts(scenario, contraction.muscles):
        times, shape = _slow_input(scenario, tract, contraction)
        start = rest_rate(scenario, tract)
        rise = np.clip((times - RAMP_START) / contraction.ramp_ms, 0.0, 1.0)
        commands[tract] = np.column_stack([times, (start + (rate_hz - start) * rise) * shape]).tolist()
    return set_series(scenario, commands, contraction.end_ms)


def _slow_input(scenario: Scenario, tract: str, contraction: Contraction) -> tuple[np.ndarray, np.ndarray]:
    """The times of the points of a hold, and the factor of each: 1 without a slow input."""
    points = scenario.settings.get("tractSeries", {}).get(f"DT:{tract}")
    end_ms = contraction.end_ms
    if not points:
        return np.array([0.0, RAMP_START, RAMP_START + contraction.ramp_ms, end_ms]), np.ones(4)
    given = np.asarray(points, dtype=float)
    if given[-1, 0] < end_ms:
        raise ValueError(f"the series of {tract} ends at {given[-1, 0]:g} ms, before the contraction does")
    # the mean over time, by trapezoids
    mean = float(np.sum(np.diff(given[:, 0]) * (given[1:, 1] + given[:-1, 1]) / 2) / (given[-1, 0] - given[0, 0]))
    kept = given[given[:, 0] <= end_ms]
    return kept[:, 0], kept[:, 1] / mean


# ---------------------------------------------------------------------------- the turn of the ankle


def set_turns(scenario: Scenario) -> Scenario:
    """The 20 turns of the footplate of measure 12, on the angle that the scenario already has."""
    if scenario.settings.get("cdJointModel") != "imposed":
        raise ValueError("the turns need a scenario whose ankle follows an imposed angle")
    points = [[0.0, 0.0]]
    for start in TURN_STARTS:
        points += [[start + t, a] for t, a in TURN]
        if start != TURN_STARTS[-1]:
            points += [[start + TURN_HELD, TURN[-1][1]], [start + TURN_HELD + TURN_BACK, 0.0]]
    points.append([STRETCH_END, TURN[-1][1]])
    scenario.settings["jointAngleSignal"] = {
        "shape": "series", "tini": 0.0, "tfin": STRETCH_END, "amp": 0.0, "freq": 0.0, "width": 0.0, "delay": 0.0,
        "modFreq": 0.0, "modFactor": 0.0, "points": points}
    return set_duration(scenario, STRETCH_END)


# ---------------------------------------------------------------------------- the stimulus of the nerve


def pulse(scenario: Scenario, current_ma: float, *, width_ms: float = 1.0, end_ms: float = PULSE_END) -> Scenario:
    """One pulse at the start of the run, at rest: the train of ``h-reflex-m-wave``, which stops before its second pulse."""
    _stimulus(scenario, current_ma, 5.0, 50.0)
    if width_ms != 1.0:
        scenario.settings.setdefault("nerveStimulus", {}).setdefault(NERVE, {})["pulseWidth"] = width_ms
    return set_duration(scenario, end_ms)


def equal_pulses(scenario: Scenario) -> Scenario:
    """Every pulse lasts the same number of steps. By the rule of the original program the first pulse of a pair has
    one step more than the second, and two pulses of measure 10 are to be equal (issue #156)."""
    scenario.settings.setdefault("nerveStimulus", {}).setdefault(NERVE, {})["pulseSteps"] = "width"
    return scenario


def pairs(scenario: Scenario, current_ma: float) -> Scenario:
    """The pairs of measure 10: two equal pulses 100 ms apart, every 15 s."""
    end = PULSE_START + (PAIRS - 1) * PAIR_PERIOD + PAIR_INTERVAL + 55.0
    _stimulus(scenario, current_ma, 1000.0 / PAIR_PERIOD, end)
    equal_pulses(scenario).settings["nerveStimulus"][NERVE]["secondPulseInterval"] = PAIR_INTERVAL
    return set_duration(scenario, end)


def pair_starts() -> list[tuple[float, float]]:
    return [(PULSE_START + k * PAIR_PERIOD, PULSE_START + k * PAIR_PERIOD + PAIR_INTERVAL) for k in range(PAIRS)]


def _stimulus(scenario: Scenario, current_ma: float, frequency_hz: float, stop_ms: float) -> None:
    changed = scenario.table("NERVE").set(
        {"ACTIVE": 1, "START": PULSE_START, "STOP": stop_ms, "PEAK": round(float(current_ma), 4),
         "FREQUENCY": frequency_hz}, CD_NERVE=NERVE)
    if changed != 1:
        raise ValueError(f"the scenario has {changed} rows of the nerve {NERVE}")


def motor_axons(scenario: Scenario, muscle: str) -> int:
    """The motoneurons of a muscle in the scenario, each with its axon in the nerve."""
    rows = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS=muscle, CD_CATEGORY="MN")
    return sum(int(r["QUANTITY"]) for r in rows if r["ACTIVE"])


def gastrocnemii_on(scenario: Scenario) -> Scenario:
    """The motoneurons of the two gastrocnemii, which the twitch of the plantar flexors needs (measure 8) and which
    the comparator has off. The calibrated scenario has them on already."""
    for muscle in ("MG", "LG"):
        for kind in ("S", "FR", "FF"):
            scenario.table("NEURON_TYPE").set({"ACTIVE": 1}, CD_NUCLEUS=muscle, CD_NEURON_TYPE=kind)
    return scenario
