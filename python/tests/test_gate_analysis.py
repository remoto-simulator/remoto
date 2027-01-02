"""The programs of the gate (python/gate), on made-up data whose answer is known.

By section 42.3 of the model notes nobody compares ReMoto with the measures of the list before the gate, so no test
here measures the model: the engine is replaced by a made-up one, and the real one only says whether the scenarios of the
measures are valid.
"""
import ast
import hashlib
import json
import math
import re
import subprocess
import sys
from pathlib import Path

import numpy as np
import pytest

REPO = Path(__file__).resolve().parents[2]
GATE = REPO / "python" / "gate"
if not GATE.is_dir():
    pytest.skip("outside the repository", allow_module_level=True)
sys.path.insert(0, str(GATE))

import compare  # noqa: E402
import conditions as c  # noqa: E402
import experiment  # noqa: E402
import lab  # noqa: E402
import measures as m  # noqa: E402
import predict  # noqa: E402
from lab import Lab, NoValue, Pending, Record  # noqa: E402

from pyremoto import Scenario  # noqa: E402
from pyremoto.execute import _find_jar, _find_java  # noqa: E402
from pyremoto.maximal import Contraction  # noqa: E402

NOTES = REPO / "docs" / "model-notes" / "calibration-and-person.md"


# ---------------------------------------------------------------------------- the list, against the notes


def _notes(number):
    text = NOTES.read_text(encoding="utf-8").replace("\r\n", "\n")
    start = re.search(rf"^### {re.escape(number)} ", text, re.M).start()
    end = re.compile(r"^##", re.M).search(text, start + 4)
    return text[start:end.start() if end else None]


def test_the_people_are_those_of_the_notes():
    rows = re.findall(r"^\| (\d+) \| ([^|]+) \| ([^|]+) \|[^|]+\|[^|]+\| ([^|]+) \| ([^|]+) \| ([^|]+) \|$", _notes("42.2"), re.M)
    assert [int(r[0]) for r in rows] == list(c.MEASURES)
    for number, group, name, *quartiles in rows:
        people = compare.PEOPLE[int(number)]
        assert (people.group, people.name) == (group, name)
        if number == "12":
            continue        # the notes of section 42.5 changed it: below
        printed = [float(re.match(r"[\d.]+", q)[0]) for q in quartiles]
        assert [people.q1, people.median, people.q3] == printed, name
    twelve = compare.PEOPLE[12]
    assert f"is {twelve.q1} to {twelve.q3} ms, with a median of {twelve.median} ms" in _notes("42.5")
    assert [compare.ENOUGH[g] for g in ("motor pool", "nerve", "H reflex", "stretch reflex")] == [3, 1, 2, 1]


def test_the_scenarios_and_the_course_are_those_of_the_notes():
    listed, dated = _notes("42.2"), _notes("42.5")
    for measure in c.MEASURES:
        calibrated, comparator = c.SCENARIOS[measure]
        assert f"`{calibrated}`" in listed and f"`{comparator}`" in dated
    for measure, (_, count) in experiment.UNITS.items():
        part = re.search(rf"^- \*\*{measure}, .*?(?=^- \*\*\d+, )", listed, re.M | re.S)[0]
        assert f"K = {count}" in part
    angles = re.findall(r"\| Angle \(°\) \| (.+) \|", dated)[-1].split(" | ")
    assert [a for _, a in c.TURN] == [float(a) for a in angles]


def _imported(name, seen):
    for node in ast.walk(ast.parse((GATE / f"{name}.py").read_text(encoding="utf-8"))):
        found = [a.name for a in node.names] if isinstance(node, ast.Import) else \
            [node.module] if isinstance(node, ast.ImportFrom) else []
        for module in found:
            if (GATE / f"{module}.py").is_file() and module not in seen:
                seen.add(module)
                _imported(module, seen)
    return seen


def test_the_predictions_know_nothing_of_the_people():
    used = _imported("predict", set())
    assert used == {"conditions", "experiment", "lab", "measures"}
    assert "predict" in _imported("compare", set())


# ---------------------------------------------------------------------------- the conditions


@pytest.fixture(scope="module")
def ready():
    return {name: scenario.data for name, scenario in experiment.every_condition()}


def test_every_condition_fits_in_a_run(ready):
    assert len(ready) == 80
    for name, data in ready.items():
        steps = data["durationMs"] / data["stepMs"]
        assert steps <= c.MAX_STEPS and steps == pytest.approx(round(steps)), name
        assert data["stepMs"] == (0.05 if "-x1-" in name else 0.025)
        assert "subjectSeed" not in data["legacy"]["settings"]


@pytest.fixture
def engine():
    try:
        return _find_jar(None), _find_java(None)
    except FileNotFoundError as e:
        pytest.skip(str(e))


def test_the_real_runner_takes_every_condition(engine):
    jar, java = engine
    assert predict.check(jar, str(java)) == 0


def test_the_lab_on_the_real_engine(engine, tmp_path):
    """The outputs, the tables and the columns that the lab asks the engine for, in a scenario that is not of the list."""
    jar, java = engine
    scenario = Scenario.load(REPO / "scenarios" / "legacy-h-reflex.json")
    assert "legacy-h-reflex" not in {name for pair in c.SCENARIOS.values() for name in pair}
    # half the step, at which the engine keeps every other sample of the torque
    scenario.step_ms = 0.025
    c.pulse(scenario, 30.0, end_ms=30.0)
    lab = Lab(tmp_path, jar=jar, java=java)
    record = lab.run(scenario, "one", series=["torque", "emg-raw-SOL"], muscles=["SOL"])
    times, emg = record.series("emg-raw-SOL")
    trains, twitch = record.units("SOL")
    assert times[-1] == pytest.approx(30, abs=0.1) and times[1] == pytest.approx(0.025)
    assert record.series("torque")[0][-1] == pytest.approx(30, abs=0.1) and record.series("torque")[0][1] == pytest.approx(0.05)
    assert len(trains) == twitch.size == c.motor_axons(scenario, "SOL") and twitch.min() > 0
    assert all(c.PULSE_START < t[0] < c.PULSE_START + experiment.DIRECT_MS for t in trains if t.size)
    rows = lab.sweep(scenario, "two", experiment.CURRENT, [0.0, 30.0],
                     {"M": "p2p(emg-raw-SOL,7,25)", "direct": "units(spikes-SOL,5,20)"})
    assert [r["value"] for r in rows] == [0, 30] and rows[0]["M"] == rows[0]["direct"] == 0
    # the runner writes six digits, and the calculation of the gate gives the same size
    assert rows[1]["M"] == pytest.approx(m.peak_to_peak((times, emg), 7, 25), rel=1e-5) and rows[1]["M"] > 0
    assert rows[1]["direct"] == sum(t.size > 0 for t in trains)
    # a muscle in which nothing fires has units, and no spike
    scenario.table("NERVE").set({"PEAK": 0.0}, CD_NERVE="PTN")
    silent, _ = lab.run(scenario, "silent", muscles=["SOL"]).units("SOL")
    assert len(silent) == len(trains) and sum(t.size for t in silent) == 0
    scenario.table("NERVE").set({"PEAK": 30.0}, CD_NERVE="PTN")
    # all of it comes from the folder the second time
    kept = Lab(tmp_path, offline=True)
    assert np.array_equal(kept.run(scenario, "one", series=["torque", "emg-raw-SOL"], muscles=["SOL"]).series("torque")[1],
                          record.series("torque")[1])


def _published(name):
    """A scenario of the gate as release 4.14.0 had it: its original with the changes that the gate keeps, or the original."""
    if name.startswith("legacy-"):
        return json.loads((REPO / "scenarios" / f"{name}.json").read_text(encoding="utf-8"))["legacy"]
    return json.loads(c.builder().build_text(c.diff_of(name), name))["legacy"]


def test_the_gate_keeps_the_task_of_each_calibrated_scenario():
    calibrated = {name for name, _ in c.SCENARIOS.values() if not name.startswith("legacy-")}
    assert {p.name.removesuffix(c.builder().SUFFIX) for p in c.TASKS.iterdir()} == calibrated


def test_a_calibrated_scenario_is_its_task_with_the_profile():
    """Two ways to one scenario: the original, its task and the profile, or the scenario of release 4.14.0 and the profile.

    They are the same while the profile has every value of the calibration that those scenarios had. A version of the
    profile that gives one of them up fails here, and the difference is then written here with its reason."""
    built, names = c.builder(), sorted({calibrated for calibrated, _ in c.SCENARIOS.values()})
    assert len(names) == 7
    for name in names:
        other = _published(name)
        built._apply(other, built.profile(c.PROFILE), name, counted=False)
        ready = json.loads(c._with_profile(name))["legacy"]
        if name == "coherence-triceps-30-mvc-noise":
            # its tracts of the gastrocnemii are copies of that of the soleus, and take its axons
            types = Scenario({"legacy": other}).table("NEURON_TYPE")
            for tract in ("RBE_ext", "RBI_ext"):
                assert types.set({"QUANTITY": 1200}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract) == 1
        if name == "coherence-ta-20-mvc":
            # the slow part of its command is 1.25 times as deep (section 37.10)
            before, after = (np.array(x["settings"]["tractSeries"].pop("DT:CM_flex")) for x in (other, ready))
            assert np.array_equal(before[:, 0], after[:, 0]) and after[:, 1].mean() == pytest.approx(before[:, 1].mean(), rel=1e-6)
            slow = np.fft.rfftfreq(len(before), (before[1, 0] - before[0, 0]) / 1000) < 10
            slow[0] = False
            deep, shallow = (np.abs(np.fft.rfft(x[:, 1])) for x in (after, before))
            assert np.linalg.norm(deep[slow]) == pytest.approx(1.25 * np.linalg.norm(shallow[slow]), rel=1e-3)
            assert np.linalg.norm(deep[~slow][1:]) == pytest.approx(np.linalg.norm(shallow[~slow][1:]), rel=1e-3)
        assert ready == other, name
    # what the profile changed in them: the recurrent discharge of the soleus was fit again with all of it (section 37.3)
    assert _published("h-reflex-m-wave")["settings"]["recurrentDischarge"] == {"SOL": 0.023}
    assert c.base(c.CALIBRATED, 9).settings["recurrentDischarge"] == {"SOL": 0.009, "TA": 0.002}


@pytest.fixture
def next_version(monkeypatch):
    """A made-up version of the profile: the calcium current that lasts, on, other twitches in the soleus, another depression,
    and no weight of the tract by size, which version 1 has. Its numbers are of nobody."""
    built = c.builder()
    data = json.loads(json.dumps(built.profile(c.PROFILE)))
    data["version"] = c.PROFILE_VERSION
    data["settings"]["persistentCalcium"] = "sustained"
    del data["settings"]["tractSizeWeight"]
    for change in data["tables"]:
        if change["table"] == "MOTORUNIT_TYPE" and change["where"]["CD_NUCLEUS"] == "SOL" and "TWITCH_TENSION1" in change["set"]:
            change["set"] = {"TWITCH_TENSION1": 0.5, "TWITCH_TENSION2": 1.5}
        if change["table"] == "SYNAPTIC_DYNAMICS":
            change["set"] |= {"TAU": 1234, "VARIATION": 5}
    monkeypatch.setattr(built, "profile", lambda name: data)
    c._with_profile.cache_clear()
    yield data
    c._with_profile.cache_clear()


def test_the_values_of_a_new_version_are_those_that_run(next_version):
    assert predict.one_model()["version"] == c.PROFILE_VERSION
    for measure in (1, 4):
        scenario = c.base(c.CALIBRATED, measure)
        twitches = {r["TWITCH_TENSION1"] for r in scenario.table("MOTORUNIT_TYPE").rows(CD_NUCLEUS="SOL")}
        assert twitches == {0.5}, "the twitches of the published scenario are not those of the profile"
        assert "tractSizeWeight" not in scenario.settings, "a value that the profile gave up came from the published scenario"
    ia = [r for r in c.base(c.CALIBRATED, 10).table("SYNAPTIC_DYNAMICS").rows() if r["CD_CONDUCTANCE_TYPE"].startswith("AF Ia-MN")]
    assert ia and {(r["DYNAMIC_TYPE"], r["TAU"], r["VARIATION"]) for r in ia} == {("D", 1234, 5)}
    # and the comparator has nothing of it: its rule is that of every public scenario, with the current off (issue #226)
    comparator = c.base(c.COMPARATOR, 1)
    assert [r["VALUE"] for r in comparator.table("MISCELLANEOUS").rows(PROPERTY="gammaCa")] == [0]
    assert not c.triangle_from_zero(comparator) and c.triangle_from_zero(c.base(c.CALIBRATED, 1))


def test_a_triangle_starts_from_zero_where_the_current_lasts(next_version, coarse, tmp_path):
    published = _published("delta-f-ta")["settings"]["tractSeries"]["DT:CM_flex"]
    points = c.own_triangle(c.base(c.CALIBRATED, 2), c.TIBIALIS)
    assert points[0] == [0, 0] and points[1] == [1000, 0] and points[-2] == [21000, 0] and points[-1] == [22000, 0]
    assert points == [[t, r - 62.5] for t, r in published]
    assert c.own_triangle(c.base(c.COMPARATOR, 2), c.TIBIALIS)[0][1] == 62.5
    # that of the triceps surae is made from the constant commands, from zero in one model and from 40 in the other
    for model, rest in ((c.CALIBRATED, 0), (c.COMPARATOR, 40)):
        found = experiment.Experiment(MadeUp(tmp_path / model), model).command(1)
        assert (found["points"][0], found["points"][-1]) == ([0, rest], [22000, rest])
        assert found["level_percent"] == pytest.approx(20, abs=1)


def test_more_axons_ask_for_a_lower_command_and_as_many_steps_of_the_search(coarse, tmp_path):
    assert c.times_the_axons(c.base(c.CALIBRATED, 1), c.TRICEPS) == c.times_the_axons(c.base(c.CALIBRATED, 4), c.TRICEPS) == 3
    assert c.times_the_axons(c.base(c.CALIBRATED, 2), c.TIBIALIS) == 4.5
    assert c.times_the_axons(c.base(c.COMPARATOR, 2), c.TIBIALIS) == c.times_the_axons(c.base(c.COMPARATOR, 4), c.TRICEPS) == 1
    uneven = c.base(c.CALIBRATED, 4)
    uneven.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="DT", CD_NEURON_TYPE="RBE_ext")
    with pytest.raises(ValueError, match=r"different numbers of axons: \[400, 1200\]"):
        c.times_the_axons(uneven, c.TRICEPS)
    lab = {model: experiment.Experiment(MadeUp(tmp_path / model), model) for model in c.MODELS}
    # the made-up torque follows the impulses, and not the rate
    calibrated, comparator = (lab[model].command(6) for model in (c.CALIBRATED, c.COMPARATOR))
    assert calibrated["size"] == pytest.approx(comparator["size"] / 4.5, rel=0.06)
    rates, _ = lab[c.CALIBRATED]._map(6, 100.0, 20.0)
    assert np.diff(rates) == pytest.approx(np.full(len(rates) - 1, 20 / 4.5))
    # the triangle of the scenario is of a tract with its own axons, and is tried first at the same input
    assert lab[c.CALIBRATED].command(2)["seed_1"][0][0] == pytest.approx(1 / 4.5, abs=1e-4)


def test_the_posture():
    for measure, angle in ((1, -10), (2, -10), (3, 0), (4, 0), (6, -10), (12, 11)):
        scenario = c.in_posture(c.base(c.CALIBRATED, measure), c.CONTRACTIONS[measure])
        assert scenario.settings["jointAngle"] == angle


def test_the_torque_of_measure_6_has_no_passive_part():
    # the source takes the passive torque away; without the Hill muscle the model has none
    for model in c.MODELS:
        assert c.base(model, 6).settings.get("cdMuscleModel") is None


def test_a_triangle_of_torque_from_constant_commands():
    rates = [40.0, 60.0, 80.0, 100.0, 120.0]
    torques = [2.0, 3.0, 7.0, 15.0, 30.0]
    points = c.triangle_of(rates, torques, 20.0)
    times, command = np.array(points).T
    assert np.all(np.diff(times) > 0) and points[0] == [0.0, 40.0] and points[-1] == [22000.0, 40.0]
    # the torque that each rate holds draws the triangle, at the points and not between them
    held = np.interp(command, rates, torques)
    assert held == pytest.approx(np.interp(times, [1000, 11000, 21000], [2, 20, 2]))
    assert np.interp(11000 - 3000, times, command) == pytest.approx(np.interp(11000 + 3000, times, command))
    with pytest.raises(ValueError, match="outside"):
        c.triangle_of(rates, torques, 40.0)
    assert c.scaled(points, 1.0) == points
    assert max(r for _, r in c.scaled(points, 2.0)) == pytest.approx(2 * max(command) - 40)


def test_a_hold_keeps_the_slow_input_of_the_scenario():
    contraction = c.CONTRACTIONS[4]
    scenario = c.base(c.CALIBRATED, 4)
    given = {t: np.array(p) for t, p in scenario.settings["tractSeries"].items()}
    c.hold(scenario, contraction, 80.0)
    assert scenario.duration_ms == 12000
    for tract, before in given.items():
        after = np.array(scenario.settings["tractSeries"][tract])
        assert after[0, 1] == 0 and after[-1, 0] <= 12000
        steady = after[:, 0] >= 2000
        kept = before[:len(after)][steady, 1]
        assert after[steady, 1] / kept == pytest.approx(np.full(steady.sum(), 80 / before[:, 1].mean()), rel=1e-4)
        ramp = np.searchsorted(after[:, 0], 1500)
        assert after[ramp, 1] == pytest.approx(0.5 * 80 * before[ramp, 1] / before[:, 1].mean(), rel=1e-3)
    # the comparator has no slow input, and has a rate at rest
    scenario = c.hold(c.base(c.COMPARATOR, 4), contraction, 80.0)
    assert scenario.settings["tractSeries"]["DT:CM_ext"] == [[0, 40], [1000, 40], [2000, 80], [12000, 80]]
    command = scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")[0]
    assert (command["CD_SIGNAL"], command["AMP"]) == ("series", 0)


def test_the_turns_of_the_ankle():
    contraction = c.CONTRACTIONS[12]
    scenario = c.in_posture(c.base(c.COMPARATOR, 12), contraction)
    c.set_turns(c.constant(scenario, contraction.muscles, 90.0, c.STRETCH_END))
    times, angle = np.array(scenario.settings["jointAngleSignal"]["points"]).T
    assert np.all(np.diff(times) > 0) and scenario.duration_ms == c.STRETCH_END == times[-1]
    assert len(c.TURN_STARTS) == 20
    for start in c.TURN_STARTS:
        # still for the 100 ms before, and the course of the notes after
        assert np.interp([start - 100, start], times, angle).tolist() == [0, 0]
        assert np.interp(start + np.array([5, 7.5, 40, 65, 150]), times, angle) == pytest.approx([0.1, 0.35, 7.2, 9.7, 9.7])
    with pytest.raises(ValueError, match="imposed"):
        c.set_turns(c.base(c.CALIBRATED, 1))


def test_the_stimuli_of_the_nerve():
    scenario = c.pairs(c.base(c.CALIBRATED, 10, 0.5), 7.123456)
    row = scenario.table("NERVE").rows(CD_NERVE="PTN")[0]
    stimulus = scenario.settings["nerveStimulus"]["PTN"]
    assert row["PEAK"] == 7.1235 and 1000 / row["FREQUENCY"] == pytest.approx(15000)
    assert (stimulus["secondPulseInterval"], stimulus["pulseSteps"]) == (100, "width")
    assert c.pair_starts()[-1] == (45005, 45105) and scenario.duration_ms > 45105 + c.H_WINDOW[1]
    twitch = c.pulse(c.gastrocnemii_on(c.base(c.COMPARATOR, 8)), 30.0, width_ms=0.5, end_ms=500)
    assert twitch.settings["nerveStimulus"]["PTN"]["pulseWidth"] == 0.5
    assert all(c.motor_axons(twitch, x) > 0 for x in c.TRICEPS)
    assert c.motor_axons(c.base(c.COMPARATOR, 8), "MG") == 0


# ---------------------------------------------------------------------------- the calculations


def test_the_units_that_count():
    trains = [np.arange(n, dtype=float) for n in (12, 3, 20, 15, 11)]
    twitch = np.array([1.0, 9.0, 2.0, 5.0, 3.0])
    assert [t.size for t in m.that_fire(trains, twitch, 10)] == [15, 11, 20, 12]
    assert [t.size for t in m.that_fire(trains, twitch, 4, 10, 100)] == [15, 20]
    assert m.median([1.0, math.nan, 4.0, 2.0]) == (2.0, 3)
    assert math.isnan(m.median([math.nan])[0]) and m.median([])[1] == 0


def _spikes(rate_hz, from_ms, to_ms):
    """Spikes of an oscillator whose rate is ``rate_hz(t)``, by the integral of the rate."""
    t = np.arange(from_ms, to_ms)
    phase = np.cumsum(rate_hz(t)) / 1000
    return np.interp(np.arange(1, int(phase[-1]) + 1), phase, t)


def _triangle(t):
    return np.interp(t, [1000, 11000, 21000], [0, 1, 0])


def test_the_paired_units():
    control = _spikes(lambda t: 8 + 10 * _triangle(t), 1100, 21150)
    # recruited at 0.4 of the triangle and derecruited at 0.15: 10 × 0.25 = 2.5 pps
    test = _spikes(lambda t: 7 + 8 * (_triangle(t) - 0.15), 5000, 19500)
    # it stops about 1.1 s before the control, less than 1.5 s
    late = _spikes(lambda t: 7 + 8 * _triangle(t), 5000, 20000)
    found = m.delta_f_of_units([control, test, late])
    assert math.isnan(found[0]) and math.isnan(found[2])
    # the regression leaves alone the distances below its margin, 1/11 of the range of the rates
    assert found[1] == pytest.approx(2.5, abs=0.4)
    assert m.peak_rate_of_units([control]) == pytest.approx([18], abs=0.5)
    # a unit that fires for less than 2 s is not a test unit
    assert math.isnan(m.delta_f_of_units([control, _spikes(lambda t: 0 * t + 12, 10000, 11900)])[1])
    assert m.delta_f_of_units([]).size == 0


def test_the_threshold_in_percent_of_the_maximum():
    times = np.arange(0, 22000, 0.5)
    percent = 20 * _triangle(times)
    trains = [_spikes(lambda t: 0 * t + 10, 1000 + 500 * k, 18000) for k in (4, 8, 12)]
    expected = [20 * _triangle(t[0]) for t in trains]
    assert m.threshold_of_units(trains, times, percent, 11000.0) == pytest.approx(expected, abs=1e-6)
    # one that starts on the way down has no threshold on the way up
    assert math.isnan(m.threshold_of_units([_spikes(lambda t: 0 * t + 10, 13000, 18000)], times, percent, 11000.0)[0])


def test_the_rate_and_its_variation():
    intervals = np.tile([80.0, 125.0], 40)                       # 12.5 and 8 pps
    train = 4000.0 + np.concatenate([[0], np.cumsum(intervals)])
    assert m.mean_rate_of_units([train, train[:3]], 4000, 10000)[0] == pytest.approx(10.25, abs=0.05)
    assert m.rate_variation_of_units([train], 4000, 10000)[0] == pytest.approx(100 * 2.25 / 10.25, rel=0.03)
    assert math.isnan(m.mean_rate_of_units([train[:3]], 4000, 10000)[0])
    # the spikes outside the window do not count
    assert m.mean_rate_of_units([np.concatenate([[1.0, 2.0, 3.0], train])], 4000, 10000)[0] < 11


def test_the_variation_of_the_torque():
    times = np.arange(0, 21500, 0.5)
    slow, fast = np.sin(2 * np.pi * times / 1000), np.sin(2 * np.pi * times / 5)
    torque = -20 * (1 + 0.03 * slow + 0.5 * fast)                # 1 Hz stays, 200 Hz goes
    assert m.torque_variation((times, torque), c.TORQUE_WINDOWS) == pytest.approx(3 / math.sqrt(2), rel=1e-3)


def test_the_currents_of_the_curve():
    currents = [1.0, 2.0, 3.0, 4.0, 5.0, 6.0]
    assert m.motor_threshold(currents, [0, 0.1, 0.2, 1, 2, 3]) == 3
    assert math.isnan(m.motor_threshold(currents, [0.1] * 6))
    reflex = [0, 1.0, 3.0, 4.0, 2.0, 0.0]
    assert m.current_of_largest(currents, reflex) == 4
    assert m.current_of_reflex(currents, reflex, 2.5) == pytest.approx(2.75)       # and not the descending limb
    assert m.current_of_reflex(currents, reflex, 4.5) == 4                           # that of the largest
    assert math.isnan(m.current_of_reflex(currents, [0] * 6, 1)) and math.isnan(m.current_of_largest(currents, [0] * 6))


def test_the_time_to_the_peak_of_a_twitch():
    times = np.arange(0, 500, 0.05)
    after = np.clip(times - 5, 0, None)
    twitch = -12 * after / 110 * np.exp(1 - after / 110)          # it peaks 110 ms after the pulse
    assert m.time_to_peak((times, twitch), 5.0) == pytest.approx(110, abs=0.6)
    assert math.isnan(m.time_to_peak((times, np.zeros(times.size)), 5.0))


def _wave(times, start, size):
    return size * np.where((times >= start) & (times < start + 10), np.sin(2 * np.pi * (times - start) / 10), 0)


def test_the_two_reflexes_of_a_pair_and_the_latency():
    times = np.arange(0, 400, 0.05)
    emg = sum(_wave(times, t, size) for t, size in ((35, 4), (135, 1), (235, 6), (335, 2)))
    # the mean of the sizes and not the mean of the ratios: 3 / 10
    starts, spikes = [(5, 105), (205, 305)], np.array([9.0, 32.0, 109.0, 132.0, 209.0, 232.0, 309.0, 332.0])
    assert m.ratio_of_pairs((times, emg), spikes, starts, c.H_WINDOW, 15.0) == pytest.approx(0.3, abs=1e-6)
    # with the direct spike alone there is no second reflex, whatever the EMG has: 1 / 10 is left of the ratio
    assert m.ratio_of_pairs((times, emg), spikes[:-1], starts, c.H_WINDOW, 15.0) == pytest.approx(0.1, abs=1e-6)
    assert math.isnan(m.ratio_of_pairs((times, emg), spikes[[0, 2, 4, 6]], starts, c.H_WINDOW, 15.0))
    late = math.asin(0.05) * 10 / (2 * math.pi)                   # a sine reaches 5% of its peak a little later
    assert m.reflex_latency((times[times < 60], emg[times < 60]), 5.0, c.H_WINDOW) == pytest.approx(30 + late, abs=0.01)
    assert math.isnan(m.reflex_latency((times[times < 60], 0 * times[times < 60]), 5.0, c.H_WINDOW))


def test_the_latency_of_a_stretch():
    rng = np.random.default_rng(1)
    times = np.arange(0, 20500, 0.05)
    starts = 500.0 + 1000.0 * np.arange(20)
    emg = rng.normal(0, 1, times.size)
    assert math.isnan(m.stretch_latency((times, 0 * times), starts))
    for start in starts:
        emg[(times >= start + 44) & (times < start + 60)] *= 8
        emg[(times >= start + 30) & (times < start + 33)] *= 8    # before 40 ms it is not a response
    assert m.stretch_latency((times, emg), starts) == pytest.approx(44, abs=0.51)


# ---------------------------------------------------------------------------- the whole way, on a made-up engine


def _as_asked(scenario, *more):
    """What the gate writes on the scenario of a run, with no number that a search found, and the sum of these numbers."""
    settings, nerve = scenario.settings, scenario.data["legacy"]["tables"]["NERVE"]
    peak = nerve["columns"].index("PEAK")
    found = [v for points in settings.get("tractSeries", {}).values() for p in points for v in p]
    found += [row[peak] for row in nerve["rows"]]
    told = [scenario.seed, scenario.step_ms, scenario.duration_ms,
            [settings.get(k) for k in ("jointAngle", "jointAngleSignal", "nerveStimulus", "cdMuscleModel")],
            [[v for k, v in enumerate(row) if k != peak] for row in nerve["rows"]],
            sorted([r["CD_NUCLEUS"], r["CD_NEURON_TYPE"]] for r in scenario.table("NEURON_TYPE").rows(ACTIVE=1)), *more]
    return hashlib.sha256(json.dumps(told, sort_keys=True).encode("utf-8")).hexdigest(), float(sum(found))


class MadeUp(Lab):
    """A model with simple rules in the place of the engine. The torque is a tenth of the mean rate of the
    command, in % of the maximum; the unit ``k`` fires while it is 0.25% times ``k`` above that of the base; the waves
    follow the current."""

    calls = 0
    #: what was asked of it, by the name of each run: see :func:`_as_asked`
    asked: dict = {}

    def run(self, scenario, label, *, series=(), muscles=()):
        MadeUp.asked[label] = _as_asked(scenario, sorted(series), sorted(muscles))
        return super().run(scenario, label, series=series, muscles=muscles)

    def sweep(self, scenario, label, column, values, measures):
        MadeUp.asked[label] = _as_asked(scenario, column, list(values), measures)
        return super().sweep(scenario, label, column, values, measures)

    def maximal(self, scenario, label, muscles, tracts, seeds, at_hz=None):
        MadeUp.asked[label] = _as_asked(scenario, list(muscles), list(tracts), list(seeds), at_hz)
        return super().maximal(scenario, label, muscles, tracts, seeds, at_hz)

    def _maximal(self, scenario, muscles, *_):
        MadeUp.calls += 1
        sign = 1.0 if muscles == ["TA"] else -1.0
        return {"command_hz": 500.0, "whole_pool": True, "torque": sign * 100.0, "engine": "made up"}

    def _sweep(self, scenario, column, values, measures):
        MadeUp.calls += 1
        assert column == experiment.CURRENT
        rows = []
        for v in values:
            row = {"value": v, "M": 10.0 * min(1.0, max(0.0, (v - 4) / 4)), "reflex": 5.0,
                   "H": max(0.0, 4.0 - abs(v - 5.0) * 2), "direct-SOL": 0, "direct-MG": 0, "direct-LG": 0}
            for x in c.TRICEPS:
                row[f"direct-{x}"] = c.motor_axons(scenario, x) * min(1.0, max(0.0, (v - 4) / 4))
            rows.append({k: row[k] for k in ("value", *measures)})
        return rows

    def _simulate(self, scenario, series, muscles):
        MadeUp.calls += 1
        step = scenario.step_ms
        # like the engine, it keeps the torque every 1 ms at either step, and the EMG at every step
        sample = {name: 1.0 if name == "torque" else step for name in series}
        times = np.arange(round(scenario.duration_ms / sample[series[0]]) + 1) * sample[series[0]]
        arrays = {}
        stimulus = scenario.table("NERVE").rows(CD_NERVE="PTN")
        rates = [np.array(p) for t, p in scenario.settings.get("tractSeries", {}).items()]
        if "torque" in series:
            if rates:
                rate = np.mean([np.interp(times, p[:, 0], p[:, 1]) for p in rates], axis=0)
                # the anterior muscle pulls the other way
                sign = 1.0 if "DT:CM_flex" in scenario.settings["tractSeries"] else -1.0
                # with more axons the same force takes a lower rate
                axons = c.times_the_axons(scenario, c.TIBIALIS if sign > 0 else c.TRICEPS)
                torque = sign * 0.1 * (1 + 0.001 * scenario.seed) * rate * axons
            else:
                after = np.clip(times - 5, 0, None)
                torque = -after * np.exp(-after / 110)
            arrays["series:torque"] = torque
        if "emg-raw-SOL" in series:
            if "jointAngleSignal" in scenario.settings:
                starts = [(t + 42, 5.0) for t in c.TURN_STARTS]
            elif scenario.settings.get("nerveStimulus", {}).get("PTN", {}).get("secondPulseInterval"):
                starts = [(t + 30, size) for pair in c.pair_starts() for t, size in zip(pair, (2.0, 0.6))]
            else:
                starts = [(5 + 30, 2.0)]
                assert stimulus[0]["PEAK"] == 5.0
            arrays["series:emg-raw-SOL"] = sum(_wave(times, t, size) for t, size in starts)
            for muscle in muscles:
                arrays |= {f"twitch:{muscle}": np.ones(1), f"counts:{muscle}": np.array([len(starts)]),
                           f"spikes:{muscle}": np.array([t for t, _ in starts])}
            muscles = []
        for muscle in muscles:
            percent = np.abs(torque)
            trains = []
            for k in range(20):
                fires = times[percent >= percent[0] + 0.25 * k]
                rest = _spikes(lambda t: 2 + 0.2 * np.interp(t, times, percent), fires[0], fires[-1]) if fires.size > 1000 else []
                trains.append(np.concatenate([fires[:1], rest]))
            arrays[f"twitch:{muscle}"] = np.arange(20.0)
            arrays[f"counts:{muscle}"] = np.array([t.size for t in trains])
            arrays[f"spikes:{muscle}"] = np.concatenate(trains)
        return Record({"seed": scenario.seed, "step_ms": step, "sample_ms": sample}, arrays)


def _coarse(patch):
    """Three seeds and steps of 1 and 0.5 ms, which the made-up engine does not mind."""
    real = c.base
    patch.setattr(c, "base", lambda model, measure, factor=1.0, seed=1: real(model, measure, 20 * factor, seed))
    patch.setattr(c, "SEEDS", (1, 2, 3))


@pytest.fixture
def coarse(monkeypatch):
    _coarse(monkeypatch)


#: What the first gate asked of the made-up engine, filled by :func:`made`.
ASKED: dict = {}


@pytest.fixture(scope="module")
def made(tmp_path_factory):
    out = tmp_path_factory.mktemp("gate")
    with pytest.MonkeyPatch.context() as patch:
        _coarse(patch)
        MadeUp.asked = {}
        assert experiment.run(MadeUp(out, jobs=4)) == []
        ASKED.update(MadeUp.asked)
        values = experiment.predictions(MadeUp(out, offline=True))
    return out, {(v.model, v.measure, v.step_factor, v.seed): v for v in values}


@pytest.fixture
def filled(coarse, made):
    return made


def test_the_whole_way_gives_every_value(filled):
    out, values = filled
    assert len(values) == 2 * 12 * 2 * 3
    assert [v for v in values.values() if v.value is None] == []
    for (_, measure, factor, _), v in values.items():
        if measure in c.CONTRACTIONS:
            level = 100 * c.CONTRACTIONS[measure].level
            assert v.detail["level_percent"] == pytest.approx(level, abs=1.0), (measure, factor)
            assert abs(v.detail["maximum"]) == 100
        if measure in experiment.UNITS:
            assert v.detail["units"] == experiment.UNITS[measure][1] and v.all_units is not None

    def one(measure):
        return values[c.CALIBRATED, measure, 0.5, 2]

    assert one(7).detail["threshold_ma"] == 4.25 and one(7).value == pytest.approx(100 * (6.375 - 4) / 4)
    assert one(9).value == pytest.approx(100 * (4 - 2 * 1.375) / 10)
    assert one(8).detail["current_ma"] == pytest.approx(8.8) and one(8).value == pytest.approx(110, abs=2)
    assert one(10).value == pytest.approx(0.3, abs=1e-3) and one(10).detail["current_ma"] == pytest.approx(4.25)
    assert one(11).value == pytest.approx(30.1, abs=0.2)
    assert one(12).value == pytest.approx(42, abs=1.1)
    # the 18 largest of the 20 units have thresholds from 0.5 to 4.75% over the base, which is 6.25% where the triangle
    # starts from 62.5 spikes/s, as in the comparator, and zero in version 2, whose calcium current lasts
    assert one(3).value == pytest.approx(2.625, abs=0.05)
    assert one(3).all_units == pytest.approx(2.375, abs=0.05)
    assert values[c.COMPARATOR, 3, 0.5, 2].value == pytest.approx(8.875, abs=0.05)
    # at 10% of the maximum every unit fires at 2 + 0.2 × 10 pps, with a slow input in the calibrated model alone
    assert values[c.COMPARATOR, 5, 1.0, 1].value == pytest.approx(4, abs=0.05)
    assert values[c.COMPARATOR, 4, 1.0, 1].value < 0.1 < one(4).value
    assert values[c.COMPARATOR, 6, 1.0, 1].value < 0.1 < one(6).value


#: The sums over steps and seeds of the values of each measure on the made-up engine, with the code of the first gate.
AS_IT_WAS = {
    c.CALIBRATED: [-1.434415, 35.426599, 15.806293, 8.134298, 23.993157, 21.891707, 356.25, 660.0, 75.0, 1.8, 180.48541, 256.5],
    c.COMPARATOR: [-0.921854, 34.554441, 53.396678, 0.0, 24.011988, 0.0, 356.25, 660.0, 75.0, 1.8, 180.48541, 256.5]}


def test_the_second_gate_left_the_way_of_the_first_one_as_it_was(filled):
    """The second gate (section 42.6) runs on the same lab and the same searches. What the first one asks of the engine,
    and what it makes of the answers, were written down before the code was opened to it (issue #280)."""
    _, values = filled
    asked = "\n".join(f"{label} {ASKED[label][0]}" for label in sorted(ASKED))
    assert len(ASKED) == 266 and hashlib.sha256(asked.encode("utf-8")).hexdigest()[:16] == "75d56c36a8923264"
    assert math.fsum(total for _, total in ASKED.values()) == pytest.approx(1811157252.8701, rel=1e-9)
    for model, sums in AS_IT_WAS.items():
        assert [math.fsum(v.value for v in values.values() if (v.model, v.measure) == (model, k)) for k in c.MEASURES] \
            == pytest.approx(sums, abs=1e-5)


def test_a_command_is_found_by_the_torque_and_kept_at_half_the_step(filled):
    _, values = filled
    for model in c.MODELS:
        for measure in c.CONTRACTIONS:
            assert len({values[model, measure, f, s].detail["command"] for f in c.STEP_FACTORS for s in c.SEEDS}) == 1


def test_what_ran_is_not_run_again(filled):
    before = MadeUp.calls
    assert experiment.run(MadeUp(filled[0], jobs=4), [1, 7, 10, 12]) == [] and MadeUp.calls == before


def test_a_missing_run_is_said_and_not_made(coarse, tmp_path):
    missing = experiment.run(MadeUp(tmp_path, offline=True), measures=[7, 12], models=[c.COMPARATOR])
    assert missing == ["comparator-07-curve-s1-x0.5-001", "comparator-07-curve-s1-x1-001",
                                        "comparator-07-curve-s2-x0.5-001", "comparator-07-curve-s2-x1-001",
                                        "comparator-07-curve-s3-x0.5-001", "comparator-07-curve-s3-x1-001",
                                        "comparator-12-maximum"]
    with pytest.raises(predict.NotReady, match="14 runs are missing"):
        predict.write(MadeUp(tmp_path, offline=True), {}, [7, 12])


def test_what_the_model_does_not_give_and_what_failed(coarse, tmp_path):
    class NoMaximum(MadeUp):
        def _maximal(self, *_):
            MadeUp.calls += 1
            raise NoValue("no command fires the whole pool")

    first = experiment.Experiment(NoMaximum(tmp_path / "a"), c.CALIBRATED).value(6, 1.0, 1)
    assert first.value is None and first.why == "no command fires the whole pool"
    # it is a result of the model, so it is kept
    kept = experiment.Experiment(MadeUp(tmp_path / "a", offline=True), c.CALIBRATED).value(6, 1.0, 1)
    assert kept == first

    class Broken(MadeUp):
        def _maximal(self, *_):
            raise OSError("no space left")

    with pytest.raises(RuntimeError, match="6 of 6 values failed; the first: no space left"):
        experiment.run(Broken(tmp_path / "b"), [6], [c.CALIBRATED])
    with pytest.raises(Pending):
        experiment.Experiment(MadeUp(tmp_path / "b", offline=True), c.CALIBRATED).value(6, 1.0, 1)


def _pool(monkeypatch, whole_from: float, active_below: float = 0.5, fails=lambda rate, seed: None):
    """In the place of the simulation of a constant command: a pool of 100 units, whole from a rate up. It gives the
    list of what is asked of it."""
    asked = []

    def contraction_at(scenario, muscles, tract, rate, seed, jar, java):
        asked.append((rate, seed))
        error = fails(rate, seed)
        if error is not None:
            raise error
        n = 100 if rate >= whole_from else int(100 * active_below)
        return Contraction(rate, seed, -0.1 * rate - seed, {"SOL": 1.0}, {"SOL": {"S": (n, 100)}}, {"SOL": {"S": 10.0}}), "made up"

    monkeypatch.setattr(lab, "contraction_at", contraction_at)
    return asked


def _maximum(folder, jobs: int = 4):
    return Lab(folder, jobs=jobs).maximal(c.base(c.COMPARATOR, 1), "maximum", ["SOL"], ["CM_ext"], [1, 2, 3, 4, 5])


@pytest.mark.parametrize("active_below", [0.96, 0.5])
def test_a_pool_that_never_fires_whole_has_the_torque_of_the_last_command(tmp_path, monkeypatch, active_below):
    asked = _pool(monkeypatch, math.inf, active_below)
    found = _maximum(tmp_path)
    assert found["command_hz"] == lab.LAST_HZ == 2000.0 and found["whole_pool"] is False
    assert found["torque_of_each_seed"] == [-201.0, -202.0, -203.0, -204.0, -205.0] and found["torque"] == -203.0
    assert found["active_share"] == pytest.approx(active_below)
    # no run is made twice
    assert len(asked) == len(set(asked))


@pytest.mark.parametrize("whole_from", [1075.0, 1610.0, 60.0])
def test_a_pool_that_fires_whole_keeps_the_lowest_command(tmp_path, monkeypatch, whole_from):
    asked = _pool(monkeypatch, whole_from)
    found = _maximum(tmp_path)
    assert found["command_hz"] == 25.0 * math.ceil(whole_from / 25.0) and found["whole_pool"] and found["active_share"] == 1.0
    assert len(asked) == len(set(asked))


@pytest.mark.parametrize("whole_from", [math.inf, 200.0])
def test_a_maximum_at_a_given_command_looks_for_nothing(tmp_path, monkeypatch, whole_from):
    asked = _pool(monkeypatch, whole_from)
    found = Lab(tmp_path, jobs=4).maximal(c.base(c.COMPARATOR, 1), "maximum", ["SOL"], ["CM_ext"], [1, 2, 3, 4, 5], 250.0)
    assert sorted(asked) == [(250.0, s) for s in (1, 2, 3, 4, 5)]
    assert found["command_hz"] == 250.0 and found["whole_pool"] is (whole_from == 200.0) and found["torque"] == -28.0


def test_only_the_comparator_has_its_maximum_at_the_command_of_its_publications(tmp_path):
    class Asked(MadeUp):
        def _maximal(self, scenario, muscles, tracts, seeds, label, at_hz=None):
            given.append(at_hz)
            return super()._maximal(scenario, muscles)

    given = []
    for model in c.MODELS:
        experiment.Experiment(Asked(tmp_path), model).maximal(6)
    assert dict(zip(c.MODELS, given)) == {c.CALIBRATED: None, c.COMPARATOR: c.COMPARATOR_MAXIMUM_HZ} and c.COMPARATOR_MAXIMUM_HZ == 250.0


def test_a_search_that_is_stopped_goes_on_from_the_runs_it_made(tmp_path, monkeypatch):
    whole = _maximum(tmp_path / "whole") if _pool(monkeypatch, 1075.0) == [] else None
    before = _pool(monkeypatch, 1075.0, fails=lambda rate, seed: OSError("stopped") if (rate, seed) == (1050.0, 3) else None)
    with pytest.raises(OSError, match="stopped"):
        _maximum(tmp_path / "stopped")
    after = _pool(monkeypatch, 1075.0)
    assert _maximum(tmp_path / "stopped", jobs=2) == whole
    assert (1050.0, 3) in after and set(before) & set(after) == {(1050.0, 3)}


def test_a_maximum_is_the_same_with_any_number_of_runs_together(tmp_path, monkeypatch):
    # the model stops above the maximum, where the search only looks when it makes runs ahead
    stops = lambda rate, seed: lab.RunFailed(f"remoto run exited with {lab.MODEL_STOPPED}: too short") if rate > 600 else None
    _pool(monkeypatch, 500.0, fails=stops)
    found = [_maximum(tmp_path / str(jobs), jobs) for jobs in (1, 2, 5, 9)]
    assert found[0]["command_hz"] == 500.0 and all(f == found[0] for f in found)
    # and when it gets there, there is no value
    _pool(monkeypatch, 900.0, fails=stops)
    for jobs in (1, 5):
        with pytest.raises(NoValue, match="too short"):
            _maximum(tmp_path / f"no-{jobs}", jobs)


def test_a_calculation_that_fails_does_not_hold_the_others(coarse, filled, monkeypatch):
    def fails(*_):
        raise RuntimeError("did not converge")

    monkeypatch.setattr(m, "time_to_peak", fails)
    found = {v.measure: v for v in experiment.predictions(MadeUp(filled[0], offline=True), [7, 8], [c.CALIBRATED])}
    assert found[7].value is not None and found[8].value is None
    assert found[8].why == "defect of the analysis: RuntimeError: did not converge"

    def no_memory(*_):
        raise MemoryError

    monkeypatch.setattr(m, "time_to_peak", no_memory)
    with pytest.raises(MemoryError):
        experiment.predictions(MadeUp(filled[0], offline=True), [8], [c.CALIBRATED])


def test_the_units_of_the_paired_method_in_a_whole_pool():
    """50 units that come in one after the other: the 12 largest are the last ones, with no control among themselves."""
    def rate(k):
        return lambda t: 6 + 10 * np.maximum(_triangle(t) - 0.018 * k + 0.15, 0)

    # each stops when the triangle is 0.12 below its threshold
    trains = [_spikes(rate(k), 1000 + 180 * k, min(21000 - 180 * k + 1200, 21900)) for k in range(50)]
    twitch = 1.0 + np.arange(50)

    class Pool(Lab):
        def __init__(self):
            pass

    one = experiment.Experiment(Pool(), c.CALIBRATED)
    record = Record({}, {"twitch:SOL": twitch, "counts:SOL": np.array([t.size for t in trains]),
                         "spikes:SOL": np.concatenate(trains)})
    one._measured = lambda *_: (record, {})
    value, everyone, detail = one.ready(1, 1.0, 1)()
    assert detail["units"] == detail["units_with_value"] == 12 and detail["all_units"] == 50
    of_each = m.delta_f_of_units(m.that_fire(*record.units("SOL"), m.MIN_SPIKES))
    assert value == np.median(of_each[np.isfinite(of_each)][:12]) and 0.3 < value < 2.5
    # the 12 largest by themselves
    assert np.isfinite(m.delta_f_of_units(trains[-12:])).sum() < 6


def test_the_search_of_a_command():
    asked = []

    def torque(x):
        asked.append(x)
        return 0.01 * x ** 2

    size, tried = experiment._search(torque, 25.0, 0.5, 10.0)
    assert torque(size) == pytest.approx(25, abs=0.5) and len(tried) < 9 and tried[-1][0] == size
    with pytest.raises(NoValue, match="no command holds"):
        experiment._search(lambda x: 1.0, 25.0, 0.5, 10.0)


# ---------------------------------------------------------------------------- the file and what is frozen


def test_the_predictions_and_their_comparison(filled, tmp_path, monkeypatch, capsys):
    out, values = filled
    monkeypatch.setattr(experiment, "predictions", lambda *_: list(values.values()))      # they are calculated above
    version = {"tag": "v0", "commit": "0" * 40, "code_sha256": predict.code_sha256(), "model": {"version": 2}}
    path = predict.write(MadeUp(out, offline=True), version)
    data = json.loads(path.read_text(encoding="utf-8"))
    assert data["tag"] == "v0" and len(data["values"]) == 144
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    asked = [str(path), "--deposited", "https://example.org/1", "--sha256"]
    assert compare.main([*asked, "0" * 64]) == 2
    assert compare.main([*asked, digest]) == 0
    page = (out / "comparison.md").read_text(encoding="utf-8")
    assert "| 12 | latency of the first response, SOL |" in page and digest in page
    found = json.loads((out / "comparison.json").read_text(encoding="utf-8"))
    assert [r["measure"] for r in found["measures"]] == list(range(1, 13)) and len(found["groups"]) == 4
    monkeypatch.setattr(predict, "code_sha256", lambda: "another")
    assert compare.main([*asked, digest]) == 2
    assert "another version of the analysis" in capsys.readouterr().err


def test_the_parts_of_two_machines_make_one_file(filled, tmp_path, monkeypatch):
    out, values = filled
    monkeypatch.setattr(experiment, "predictions", lambda lab, measures: [v for v in values.values() if v.measure in measures])
    version = {"tag": "v0", "commit": "0" * 40, "jar_sha256": "1"}
    offline = MadeUp(out, offline=True)
    first = predict.write(offline, version, [6, 3, 2])
    second = predict.write(offline, version, [1, 4, 5, 7, 8, 9, 10, 11, 12])
    assert first.name == "predictions-part-2-3-6.json"
    whole = json.loads(predict.write(offline, version).read_text(encoding="utf-8"))
    path = predict.join([second, first], version, tmp_path)
    joined = json.loads(path.read_text(encoding="utf-8"))
    assert path.name == "predictions.json" and joined["values"] == whole["values"]
    assert joined["parts"][1] == {"measures": [2, 3, 6], "written": joined["parts"][1]["written"],
                                  "sha256": hashlib.sha256(first.read_bytes()).hexdigest()}
    for parts, why in (([first], "108 values are missing and 0"), ([first, second, first], "0 values are missing and 36")):
        with pytest.raises(predict.NotReady, match=why):
            predict.join(parts, version, tmp_path / "no")
    with pytest.raises(predict.NotReady, match=r"another version \(jar_sha256\)"):
        predict.join([first, second], {**version, "jar_sha256": "2"}, tmp_path / "no")
    assert not (tmp_path / "no").exists()


def _made(change=None):
    """Predictions in which the calibrated model is the median of the people, and the other one 1 range above it."""
    rows = {}
    for k, p in compare.PEOPLE.items():
        for model in c.MODELS:
            for f in c.STEP_FACTORS:
                for s in c.SEEDS:
                    value = p.median + (0 if model == c.CALIBRATED else p.q3 - p.q1)
                    rows[model, k, f, s] = {"model": model, "measure": k, "step_factor": f, "seed": s, "value": value,
                                            "all_units": None, "why": None}
    if change:
        change(rows)
    return {"values": list(rows.values())}


def test_the_comparison_names_a_maximum_that_is_not_of_the_whole_pool():
    head = {"tag": "v0", "deposited": "", "predictions_sha256": "", "code_sha256": ""}
    data = _made()
    assert "whole pool" not in compare.text(compare.compare(data), head)
    for row in data["values"]:
        if row["measure"] <= 6:
            partial = row["model"] == c.COMPARATOR and row["measure"] in (1, 4)
            row["detail"] = {"maximum_at_hz": 250.0 if partial else 300.0, "whole_pool": not partial}
    page = compare.text(compare.compare(data), head)
    assert (f"In 1, 4 the maximal torque of the {c.COMPARATOR} model is that at 250 spikes/s, the rate of its publications, above "
            "the limit of 100 of section 26.4. The whole pool does not fire there, so a level in % of it is a smaller part of the pool.") in page
    assert f"maximal torque of the {c.CALIBRATED} model" not in page


def test_the_rules_of_the_hits():
    found = compare.compare(_made())
    assert [g["hits"] for g in found["groups"].values()] == [6, 2, 3, 1] and all(g["passes"] for g in found["groups"].values())
    assert [g["hits_of_the_comparator"] for g in found["groups"].values()] == [0, 0, 0, 0]
    assert found["calibrated_closer"] == list(range(1, 13))
    assert found["measures"][0][c.COMPARATOR]["distance_iqr"] == pytest.approx(1)

    def change(rows):
        for s in c.SEEDS:
            rows[c.CALIBRATED, 12, 1.0, s]["value"] = 40.4                  # the limit is inside
            rows[c.CALIBRATED, 7, 0.5, s]["value"] = 64.5                   # out at half the step alone
            rows[c.CALIBRATED, 9, 1.0, s]["value"] = 80.0                   # further than the other model
        for s in (1, 2):
            rows[c.CALIBRATED, 8, 1.0, s]["value"] = 0.0                    # two seeds do not move the median
            rows[c.CALIBRATED, 10, 1.0, s] |= {"value": None, "why": "no reflex"}
        for s in (1, 2, 3):
            rows[c.CALIBRATED, 11, 1.0, s] |= {"value": None, "why": "no reflex"}

    found = compare.compare(_made(change))
    hits = [r["measure"] for r in found["measures"] if r[c.CALIBRATED]["hit"]]
    assert hits == [1, 2, 3, 4, 5, 6, 8, 10, 12]
    assert found["groups"]["H reflex"] == {"hits": 1, "of": 3, "enough": 2, "passes": False, "hits_of_the_comparator": 0}
    assert found["groups"]["nerve"]["passes"]
    assert found["comparator_closer"] == [9, 11] and found["decided_by_a_missing_value"] == [11]
    page = compare.text(found, {"tag": "v0", "deposited": "", "predictions_sha256": "", "code_sha256": ""})
    assert "closer to the people in 10 of 12 measures; in 11 one of the models gives no value" in page
    assert "- measure 11, calibrated: no reflex" in page
    # a reason of several lines stays whole
    found["measures"][0][c.COMPARATOR]["why"] = ["remoto run exited with 4:\nthe fiber is too short"]
    page = compare.text(found, {"tag": "v0", "deposited": "", "predictions_sha256": "", "code_sha256": ""})
    assert "- measure 1, comparator: remoto run exited with 4: the fiber is too short" in page


def test_predictions_that_are_not_those_of_the_protocol():
    data = _made()
    with pytest.raises(ValueError, match="1 values missing"):
        compare.compare({"values": data["values"][1:]})
    with pytest.raises(ValueError, match="two values"):
        compare.compare({"values": data["values"] + data["values"][:1]})


def _git(folder, *args):
    subprocess.run(["git", "-C", str(folder), "-c", "user.name=t", "-c", "user.email=t@example.org", *args], check=True,
                   capture_output=True)


def test_only_a_clean_tag_is_frozen(tmp_path):
    (tmp_path / "python" / "gate").mkdir(parents=True)
    code = tmp_path / "python" / "gate" / "a.py"
    code.write_bytes(b"x = 1\ny = 2\n")
    _git(tmp_path, "init")
    _git(tmp_path, "config", "core.autocrlf", "false")
    _git(tmp_path, "add", ".")
    _git(tmp_path, "commit", "-m", "one")
    with pytest.raises(predict.NotReady, match="has 0"):
        predict.frozen(tmp_path)
    _git(tmp_path, "tag", "v1")
    version = predict.frozen(tmp_path)
    assert version["tag"] == "v1" and len(version["commit"]) == 40
    code.write_bytes(b"x = 1\r\ny = 2\r\n")
    assert predict.code_sha256(tmp_path) == version["code_sha256"]             # the line ends do not count
    code.write_bytes(b"x = 1\ny = 3\n")
    assert predict.code_sha256(tmp_path) != version["code_sha256"]
    with pytest.raises(predict.NotReady, match="has changes"):
        predict.frozen(tmp_path)


def test_a_folder_has_the_runs_of_one_version(tmp_path):
    predict._same_folder(tmp_path, {"tag": "v1", "jar_sha256": "a"})
    predict._same_folder(tmp_path, {"tag": "v1", "jar_sha256": "a"})
    with pytest.raises(predict.NotReady, match="jar_sha256"):
        predict._same_folder(tmp_path, {"tag": "v1", "jar_sha256": "b"})


def test_the_calibrated_scenarios_must_be_of_one_model(monkeypatch):
    def base(models):
        def one(model, measure, *_):
            data = {"origin": {"model": models(measure)} if models(measure) else {}}
            return Scenario(data)
        return one

    last = {"name": "ankle", "version": 3}
    monkeypatch.setattr(c, "base", base(lambda k: last))
    assert predict.one_model() == last
    monkeypatch.setattr(c, "base", base(lambda k: last if k != 6 else {"name": "ankle", "version": 1}))
    with pytest.raises(predict.NotReady, match="one frozen model"):
        predict.one_model()
    monkeypatch.setattr(c, "base", base(lambda k: last if k != 6 else None))
    with pytest.raises(predict.NotReady, match="names no profile"):
        predict.one_model()
    monkeypatch.setattr(c, "base", base(lambda k: {"name": "ankle", "version": 1}))
    with pytest.raises(predict.NotReady, match="tests version 3 of the profile, and ankle-3 is version 1"):
        predict.one_model()
