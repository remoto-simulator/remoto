"""The programs of the second gate (python/gate/second_*.py), on made-up data whose answer is known.

By section 42.6 of the model notes nobody compares ReMoto with the measures of the list, and no test here measures the
model: the engine is replaced by a made-up one, and the real one only says whether the scenarios are valid.
"""
import ast
import hashlib
import json
import math
import re
import sys
from pathlib import Path

import numpy as np
import pytest

REPO = Path(__file__).resolve().parents[2]
GATE = REPO / "python" / "gate"
if not GATE.is_dir():
    pytest.skip("outside the repository", allow_module_level=True)
sys.path.insert(0, str(GATE))

import compare as first_compare  # noqa: E402
import conditions as c  # noqa: E402
import predict as first_predict  # noqa: E402
import second_compare as compare  # noqa: E402
import second_conditions as s  # noqa: E402
import second_experiment as e  # noqa: E402
import second_measures as m  # noqa: E402
import second_predict as predict  # noqa: E402
from lab import Record  # noqa: E402

from pyremoto import Scenario  # noqa: E402
from pyremoto.execute import _find_jar, _find_java  # noqa: E402

NOTES = REPO / "docs" / "model-notes" / "calibration-and-person.md"

# ---------------------------------------------------------------------------- the units


class Pool:
    """A run of a made-up pool, with what ``grid_emg`` reads of a run."""

    duration_ms = 50.0

    def __init__(self, units):
        self.rows = [{"unidade": str(n), "pico_abalo[N]": str(f), "posicao_y[mm]": str(d), "posicao_z[mm]": str(s)}
                     for n, f, d, s in units]
        self.scenario = {"legacy": {"tables": {"MISCELLANEOUS": {
            "columns": ["PROPERTY", "VALUE"], "rows": [["skinLayer", 1.5]] + [[f"thickness{x}", 12.0] for x in ("SOL", "MG", "LG", "TA")]}}}}

    def table(self, _):
        return self.rows

    def spikes(self, _):
        class Silent:
            neurons, trains = [], []
        return Silent


def test_the_potential_on_the_skin_follows_the_force_and_the_place():
    # the number, the force of the twitch, the depth and the side: a strong, a weak and a deep one, and the rest of the pool
    pool = Pool([(3, 1.0, 5.0, 0.0), (1, 0.2, 5.0, 0.0), (2, 1.0, 13.0, 0.0)] + [(n, 1.0, 7.0, n % 5 - 2.0) for n in range(4, 25)])
    size = m.potentials(pool, "SOL", 11)
    assert sorted(size) == list(range(1, 25)) and min(size.values()) > 0
    assert size[3] > 2 * size[1] and size[3] > 1.2 * size[2]
    assert m.potentials(pool, "SOL", 11) == size != m.potentials(pool, "SOL", 12)       # the seed draws the fibres
    # the soleus has more tissue over it, and its potentials are smaller than those of the same units in the other muscles
    assert size[3] < m.potentials(pool, "MG", 11)[3] < m.potentials(pool, "TA", 11)[3]


def test_the_grid_is_that_of_the_studies():
    places = m.GRID.electrodes()
    assert len(places) == 64 and np.unique(np.diff(np.unique(places[:, 0]))).tolist() == [8.0]
    assert np.ptp(places[:, 0]) == 96 and np.ptp(places[:, 1]) == 32 and m.GRID.diameter_mm == 1


def test_the_units_that_count():
    trains = [np.arange(n, dtype=float) for n in (12, 3, 20, 15, 11)]
    fire = m.that_fire(trains, 10)
    assert fire == [0, 2, 3, 4] and m.that_fire(trains, 4, 10, 100) == [2, 3]
    potential = [0.1, 9.0, 0.4, 0.2, 0.4]
    assert m.largest(fire, potential, 3) == [2, 4, 3]           # the unit 1 is silent, and equal ones go by their number
    assert m.largest(fire, potential, 9) == [2, 4, 3, 0]
    assert m.mean([1.0, math.nan, 4.0, 1.0]) == (2.0, 3)
    assert math.isnan(m.mean([])[0]) and math.isnan(m.mean([math.nan])[0])


# ---------------------------------------------------------------------------- the motor pool


def _spikes(rate_hz, from_ms, to_ms):
    """Spikes of an oscillator whose rate is ``rate_hz(t)``, by the integral of the rate."""
    t = np.arange(from_ms, to_ms)
    phase = np.cumsum(rate_hz(t)) / 1000
    return np.interp(np.arange(1, int(phase[-1]) + 1), phase, t)


def test_the_intervals_of_a_hold():
    intervals = np.tile([80.0, 120.0], 20)
    train = 5000.0 + np.concatenate([[0], np.cumsum(intervals)])
    assert m.interval_variation(train, 5000, 15000) == pytest.approx(20, rel=0.02)          # 20 ms over 100
    assert m.mean_rate(train, 5000, 15000) == pytest.approx((1000 / 80 + 1000 / 120) / 2)
    # a pause leaves, and it is not two intervals: the spikes around it stay
    paused = np.concatenate([train, train[-1] + 300 + np.concatenate([[0], np.cumsum(intervals)])])
    assert m.intervals_in(paused, 5000, 15000).size == 80
    assert m.interval_variation(paused, 5000, 15000) == pytest.approx(m.interval_variation(train, 5000, 15000), rel=0.01)
    assert m.intervals_in(np.array([0.0, 250.0, 500.1]), 0, 1000).tolist() == [250]
    # the spikes out of the window do not count, and three intervals are the fewest
    assert math.isnan(m.mean_rate(train, 5000, 5250)) and math.isnan(m.interval_variation(train, 5000, 5250))


def test_the_threshold_is_the_torque_at_the_first_spike():
    times = np.arange(0, 21000, 1.0)
    percent = np.interp(times, [1000, 11000, 21000], [0, 50, 50])
    assert m.threshold(np.array([4000.0, 3000.0, 9000.0]), times, percent) == pytest.approx(10)
    assert m.threshold(np.array([12000.0]), times, percent) == 50           # one that comes in when the torque is there
    assert math.isnan(m.threshold(np.empty(0), times, percent))


def test_the_units_with_the_same_threshold():
    soleus, medial, lateral = [12.0, 20.0, 30.0, 10.5, math.nan], [12.9, 21.0, 35.0, 9.8], [11.1, 20.5, 29.5, 10.4]
    kept = m.same_threshold([soleus, medial, lateral])
    # 30 has a pair in only one muscle; 10.5 has one below 10 in the medial one, which does not enter itself
    assert [k.tolist() for k in kept] == [[True, True, False, True, False], [False, True, False, False], [False, True, False, True]]
    # a pair at the very limit is a pair, and one unit serves two
    both = m.same_threshold([[15.0, 15.5], [16.0], [15.2]])
    assert [k.tolist() for k in both] == [[True, True], [True], [True]]
    assert not any(k.any() for k in m.same_threshold([[15.0], [], [15.0]]))


TIMES = np.arange(0, 22000, 1.0)
PERCENT = np.interp(TIMES, [1000, 11000, 21000], [0, 20, 0])


def _bent(bend, top_ms=11000.0, lowest=6.0, highest=18.0, from_ms=3000.0):
    """A unit whose rate goes from ``lowest`` to ``highest`` in a straight line of torque with a bend of a parabola: ``bend``
    spikes/s above the line in its middle, up to a quarter of the range, where the peak is still at ``top_ms``. After it the
    rate falls."""
    def rate(t):
        x = np.interp(t, TIMES, PERCENT)
        x0, x1 = np.interp([from_ms, top_ms], TIMES, PERCENT)
        part = np.clip((x - x0) / (x1 - x0), 0, 1)
        return lowest + (highest - lowest) * part + np.where(t < top_ms, 4 * bend * part * (1 - part), -0.01 * (t - top_ms) / 100)
    return _spikes(rate, from_ms, 19000.0)


def test_the_bend_of_a_curve():
    # a line from (4, 6) to (20, 18), 20 long; a parabola 3 above its middle is 3 × 16 / 20 away from it, over a triangle of
    # height 16 × 12 / 20
    part = np.linspace(0, 1, 1001)
    x, line = 4 + 16 * part, 6 + 12 * part
    assert m.bend(x, line + 12 * part * (1 - part)) == pytest.approx((2.4, 25))
    assert m.bend(x, line - 12 * part * (1 - part)) == pytest.approx((-2.4, -25))
    # a curve on the two sides of the line counts on the side where it is farther from it
    assert m.bend(x, line + np.where(part < 0.5, 1.0, -2.0) * np.abs(np.sin(2 * np.pi * part)))[0] == pytest.approx(-1.6, rel=1e-3)
    # with the largest bend that a curve that rises can have the value is 100: the two sides of the triangle
    assert m.bend(np.array([4.0, 4.0, 20.0]), np.array([6.0, 18.0, 18.0]))[1] == pytest.approx(100)
    assert all(math.isnan(v) for v in m.bend(x, line[::-1]) + m.bend(0 * x, line))


def test_the_brace_height():
    def found(bend, **limits):
        value, why = m.brace_height(_bent(bend), TIMES, PERCENT, 11000.0, **limits)
        assert math.isnan(value) == (why is not None)
        return value

    # of the smoothed rate, which rounds the two ends of the curve: some points less than that of the rate itself, 24%
    assert 15 < found(2.9) < 24 and found(2.9) > found(2.0, smallest=0.1) + 4
    # the cut: this unit bends less than 1, and has a value without it
    assert math.isnan(found(1.0)) and 3 < found(1.0, smallest=0.1) < 8


def test_the_units_with_no_brace_height():
    def why(train, percent=PERCENT, **limits):
        value, reason = m.brace_height(train, TIMES, percent, 11000.0, **limits)
        assert math.isnan(value)
        return reason

    assert why(_bent(1.0)) == m.SMALL and why(_bent(-2.0, top_ms=10500.0)) == m.BELOW and why(_bent(2.9)[:9]) == m.FEW
    assert why(_spikes(lambda t: 8 + 0.0005 * (t - 3000), 3000, 15000)) == m.LATE
    assert why(_bent(2.9), np.full_like(PERCENT, 20.0)) == m.NO_RISE
    # the limit of 200%: the same curve, whose value is above a lower limit
    assert why(_bent(2.9), largest_percent=15.0) == m.LARGE


def test_the_line_of_the_brace_height_ends_at_the_peak_of_the_rate():
    # the peak of the rate at 9 s, where the torque is at 16%: what comes after it does not enter
    early = _bent(2.9, top_ms=9000.0)
    assert m.brace_height(early, TIMES, PERCENT, 11000.0)[0] == pytest.approx(100 * 2.9 / 12, abs=4)


def test_the_variation_of_the_torque():
    times = np.arange(0, 13000, 1.0)
    torque = -20 * (1 + 0.03 * np.sin(2 * np.pi * times / 1000) + 0.02 * np.sin(2 * np.pi * times / 20))
    torque[times < 8000] = 0                                     # out of the window
    # with no filter the 50 Hz stays
    assert m.variation((times, torque), 8000, 12000) == pytest.approx(100 * math.hypot(0.03, 0.02) / math.sqrt(2), rel=1e-3)


# ---------------------------------------------------------------------------- the nerve


def _twitch(times, start, contraction):
    after = np.clip(times - start, 0, None)
    return after / contraction * np.exp(1 - after / contraction)


def _wave(times, start, size, length=10.0):
    """One cycle of a sine from ``start``: ``size`` from peak to peak."""
    inside = (times >= start) & (times <= start + length)
    return np.where(inside, size / 2 * np.sin(2 * np.pi * (times - start) / length), 0.0)


def test_the_time_to_the_peak_from_the_m_wave():
    times = np.arange(0, 500, 0.05)
    for sign in (1, -1):
        torque = 3.0 + sign * 2 * _twitch(times, 12.0, 70.0)
        found = m.time_from_the_m_wave((times, torque), (times, _wave(times, 9.0, 4.0)), 5.0, (2.0, 20.0))
        assert found == pytest.approx(73, abs=0.2)
    assert math.isnan(m.time_from_the_m_wave((times, 0 * times), (times, _wave(times, 9.0, 4.0)), 5.0, (2.0, 20.0)))
    assert math.isnan(m.time_from_the_m_wave((times, torque), (times, 0 * times), 5.0, (2.0, 20.0)))


def test_the_half_relaxation():
    times = np.arange(0, 700, 0.1)
    # the half of x·exp(1 − x) after its peak is at x = 2.6783
    torque = -0.5 - 9 * _twitch(times, 10.0, 80.0)
    assert m.half_relaxation((times, torque), 5.0, mean_ms=0.0) == pytest.approx(80 * 1.67835, abs=0.05)
    # the mean of 10 ms moves it little, and takes a fast wave away
    shaken = torque + 0.3 * np.sin(2 * np.pi * times / 10)
    assert m.half_relaxation((times, shaken), 5.0) == pytest.approx(80 * 1.67835, abs=1.0)
    # a run that ends before the half has no value
    assert math.isnan(m.half_relaxation((times[:1500], torque[:1500]), 5.0))
    assert math.isnan(m.half_relaxation((times, 0 * times), 5.0))


# ---------------------------------------------------------------------------- the reflexes


def test_the_v_wave():
    times = np.arange(0, 20000, 0.1)
    pulses = [2000.0, 11000.0]
    emg = sum(_wave(times, p + 5, 10.0) + _wave(times, p + 35, v) for p, v in zip(pulses, (2.0, 4.0)))
    emg = emg + _wave(times, 2000 + 65, 50.0) + _wave(times, 1000.0, 50.0)          # out of the window, and before the pulse
    assert m.v_wave((times, emg), pulses, (2.0, 20.0)) == pytest.approx(0.3, rel=1e-3)
    # each pulse has its own M wave
    half = emg * np.where(times < 10000, 1.0, 0.5)
    assert m.v_wave((times, half), pulses, (2.0, 20.0)) == pytest.approx(0.3, rel=1e-3)
    assert math.isnan(m.v_wave((times, 0 * times), pulses, (2.0, 20.0)))


def test_the_largest_reflex_of_a_curve():
    reflexes, m_waves = [0.0, 1.0, 5.0, 4.0, 3.0, 1.0], [0.0, 0.0, 2.0, 15.0, 20.0, 19.0]
    assert m.largest_reflex(reflexes, m_waves) == 25
    assert m.largest_reflex(reflexes, m_waves, 3) == 20                 # the three largest: 5, 4 and 3
    assert m.largest_reflex([0.0, 0.0], [0.0, 3.0]) == 0
    assert math.isnan(m.largest_reflex([1.0], [0.0])) and math.isnan(m.largest_reflex([1.0], [2.0], 3))


TURNS = (4000.0, 9000.0, 14000.0)


def _standing(size, late=0.0, at=45.0):
    times = np.arange(0, 15000, 0.5)
    rng = np.random.default_rng(3)
    emg = 0.02 * rng.standard_normal(times.size)
    for k, start in enumerate(TURNS):
        emg += _wave(times, start + at, size) + _wave(times, start + 66, late)
    return times, emg


def test_the_size_of_the_response_to_a_stretch():
    assert m.stretch_size(_standing(1.0), TURNS, 50.0) == pytest.approx(2, rel=0.06)
    # what begins after 65 ms is not of the first response
    assert m.stretch_size(_standing(1.0, late=8.0), TURNS, 50.0) == pytest.approx(2, rel=0.06)
    # and with nothing above the background there is none
    assert m.stretch_size(_standing(0.0, late=8.0), TURNS, 50.0) == 0
    # the mean is that of the raw EMG: a response at another time in each turn is smaller in it
    times, emg = _standing(0.0)
    moved = emg + sum(_wave(times, t + 40 + 5 * k, 1.0) for k, t in enumerate(TURNS))
    assert 0 < m.stretch_size((times, moved), TURNS, 50.0) < 1.5


def test_the_background_of_a_stretch():
    times = np.arange(0, 15000, 0.5)
    emg = np.where((times * 2).astype(int) % 2, 0.3, -0.3)
    for start in TURNS:
        emg[(times > start - 1.9) & (times < start + 200)] = 9.0         # from 2 ms before the turn it does not count
        emg[(times < start - 52.1) & (times > start - 300)] = 9.0
    assert m.background((times, emg), TURNS) == pytest.approx(0.3)
    # the M wave, rectified, over 13 ms from its start: a sine of 10 ms and 3 ms of nothing
    wave = _wave(times, 2005.0, 8.0)
    assert m.size_of_the_m_wave((times, wave), 2000.0, (2.0, 20.0)) == pytest.approx(4 * 2 / math.pi * 10 / 13, rel=0.06)
    assert math.isnan(m.size_of_the_m_wave((times, 0 * times), 2000.0, (2.0, 20.0)))


def test_the_fibres_and_the_fat_are_those_of_the_notes():
    text = (REPO / "docs" / "model-notes" / "calibration-and-person.md").read_text(encoding="utf-8")
    table = text.split("#### The fibres and the fat of the triceps surae\n")[1].split("\n- ")[0]
    for muscle, name in (("SOL", "soleus"), ("MG", "medial gastrocnemius"), ("LG", "lateral gastrocnemius")):
        assert f"| {name} | {m.FIBRES_MM[muscle]:g} mm | {m.FAT_MM[muscle]:g} mm" in table
    assert f"| tibialis anterior | {m.FIBRES_MM['TA']:g} mm" in table and m.FAT_MM["TA"] is None

# ---------------------------------------------------------------------------- the conditions, against the notes


def _notes():
    text = NOTES.read_text(encoding="utf-8").replace("\r\n", "\n")
    start = text.index("### 42.6 The second gate")
    return text[start:text.index("\n## ", start)]


def test_the_scenarios_are_those_of_the_notes():
    part = _notes().split("#### The scenario of each measure")[1].split("####")[0]
    rows = re.findall(r"^\| ([\d, ]+) \| `([\w-]+)`", part, re.M)
    listed = {int(k): name for numbers, name in rows for k in numbers.split(",")}
    assert listed == {k: calibrated for k, (calibrated, _) in s.SCENARIOS.items()} and sorted(listed) == list(s.MEASURES)
    before = re.search(r"\*\*The comparator\*\*.+", part)[0]
    for name, numbers in re.findall(r"`(legacy-[\w-]+)`(?: without the profile)? \(([^)]+)\)", before):
        found = {k for text in re.split(r",| and ", numbers) for a, _, b in [text.strip().partition(" to ")] for k in range(int(a), int(b or a) + 1)}
        assert found == {k for k, (_, comparator) in s.SCENARIOS.items() if comparator == name}, name


def test_the_rules_are_those_of_the_notes():
    notes = _notes()
    assert f"| 1 to 5 | {s.SEEDS[0]} to {s.SEEDS[-1]}, for the maximal torque too |" in notes and len(s.SEEDS) == 5
    assert f"is {s.BACKGROUND_PERCENT}% of the mean rectified EMG of the largest M wave, to within {s.BACKGROUND_TOLERANCE}" in notes
    counts = e.UNITS[13]
    assert f"among the {counts['SOL']} units of the SOL, {counts['MG']} of the MG and {counts['LG']} of the LG" in notes
    assert "K = 5 in both" in notes and e.UNITS[15] == e.UNITS[16] == {"SOL": 5}
    assert "K = 15." in notes and e.UNITS[17] == {"TA": 15}
    assert "the fusimotor activity is 50 (dynamic) and 48 (static) spikes/s, and the ramp starts at 3 s and not at 1 s" in notes
    assert list(s.GAMMA.values()) == [50, 48] and c.RAMP_START + s.LATER_MS == 3000
    assert f"(tag `{s.RELEASE}`" in notes


def test_the_model_is_version_5_of_the_profile():
    for measure in s.MEASURES:
        model = c.model_of(s.base(s.CALIBRATED, measure))
        assert model["version"] == s.PROFILE_VERSION, measure
        assert c.model_of(s.base(s.COMPARATOR, measure)) is None
        if measure in s.POOL:
            assert c.model_of(s.base(s.FIBRES_ON, measure)) == model


@pytest.fixture(scope="module")
def conditions():
    return dict(e.every_condition())


def test_every_condition_fits_in_a_run(conditions):
    assert len(conditions) == 108
    for name, scenario in conditions.items():
        steps = scenario.duration_ms / scenario.step_ms
        assert steps <= c.MAX_STEPS and steps == pytest.approx(round(steps)), name
        assert scenario.step_ms == (0.05 if "-x1-" in name else 0.025)


def _on(scenario, nucleus):
    return {r["CD_NEURON_TYPE"] for r in scenario.table("NEURON_TYPE").rows(CD_NUCLEUS=nucleus) if r["ACTIVE"]}


def test_what_the_experiment_switches_on():
    motoneurons = {"S", "FR", "FF"}
    for model in c.MODELS:
        assert _on(s.base(model, 19), "TA") >= motoneurons
        for measure, muscles in ((13, s.TRICEPS), (20, s.TRICEPS), (21, s.TRICEPS), (23, ("MG",)), (22, ("TA",)), (17, ("TA",))):
            for muscle in muscles:
                found = _on(s.base(model, measure), muscle)
                assert found >= motoneurons and ("Ia" in found) == (measure in (21, 22, 23) or (measure == 20 and muscle != "MG")), (measure, muscle)
                assert not found & {"Ib", "II"}
    for measure, muscles, nucleus in ((13, s.TRICEPS, "IN_ext"), (17, s.TIBIALIS, "IN_flex")):
        scenario = s.base(s.FIBRES_ON, measure)
        assert all(_on(scenario, x) >= {"Ia", "Ib", "II"} for x in muscles)
        assert "IbIn" in _on(scenario, nucleus) and "gII" not in _on(scenario, nucleus)
        assert scenario.settings["cdMuscleModel"] == "hill" and scenario.settings["gammaDynamic"] == 50
        assert "cdMuscleModel" not in s.base(s.CALIBRATED, measure).settings
    with pytest.raises(ValueError, match="already has a cdJointModel"):
        s.fibres_on(s.base(s.CALIBRATED, 24), s.TRICEPS)


def test_the_pulse_is_on_one_nerve_alone():
    # the scenario of the H reflex has a pulse of its own on the tibial nerve
    scenario = s.pulses(s.base(s.CALIBRATED, 19), s.FIBULAR, 7.123456, end_ms=60.0)
    nerves = {r["CD_NERVE"]: r for r in scenario.table("NERVE").rows()}
    assert (nerves["CPN"]["ACTIVE"], nerves["CPN"]["PEAK"]) == (1, 7.1235)
    assert all((r["ACTIVE"], r["PEAK"]) == (0, 0) for name, r in nerves.items() if name != "CPN")
    # the rule of the width is that of the tibial nerve, and the comparator has none
    rules = scenario.settings["nerveStimulus"]
    assert rules["CPN"] == rules["PTN"] and "nerveStimulus" not in s.base(s.COMPARATOR, 19).settings
    # a single pulse on the tibial nerve is that of the first gate
    for width in (1.0, 0.2):
        given = s.base(s.CALIBRATED, 23)
        assert s.pulses(given.copy(), s.TIBIAL, 9.5, width_ms=width, end_ms=60.0).data == c.pulse(given.copy(), 9.5, width_ms=width).data


def test_the_pulses_of_the_v_wave():
    scenario = s.pulses(c.constant(s.base(s.CALIBRATED, 21), s.TRICEPS, 100.0, s.V_END), s.TIBIAL, 20.0, s.V_PULSES)
    row = scenario.table("NERVE").rows(CD_NERVE="PTN")[0]
    assert np.diff(s.V_PULSES).tolist() == [9000.0] * 5 and 1000 / row["FREQUENCY"] == 9000
    assert row["START"] == 2000 and s.V_PULSES[-1] < row["STOP"] < s.V_PULSES[-1] + 9000
    assert scenario.settings["nerveStimulus"]["PTN"]["pulseSteps"] == "width"
    assert scenario.duration_ms > s.V_PULSES[-1] + s.V_WINDOW[1]


def test_the_turns():
    scenario = s.set_turns(c.constant(s.at_angle(s.base(s.CALIBRATED, 24), 24), s.TRICEPS, 50.0, s.TURNS_END))
    times, angle = np.array(scenario.settings["jointAngleSignal"]["points"]).T
    assert np.all(np.diff(times) > 0) and scenario.duration_ms == times[-1] and len(s.TURN_STARTS) == 9
    assert np.diff(s.TURN_STARTS).min() == 5000 and s.TURN_DEG / s.TURN_MS * 1000 == 250
    for start in s.TURN_STARTS:
        assert np.interp(start + np.array([-100, 0, 12, 24, 150]), times, angle) == pytest.approx([0, 0, 3, 6, 6])
    with pytest.raises(ValueError, match="imposed"):
        s.set_turns(s.base(s.CALIBRATED, 13))


def test_with_the_fibres_on_the_contraction_comes_later():
    for measure, size in ((13, 30.0), (15, 1.5), (17, 30.0), (18, 30.0)):
        points = c.triangle_of([0.0, 60.0, 90.0], [0.0, 2.0, 4.0], 3.0)
        first, later = (s.write_command(s.base(model, measure), model, measure, points, size) for model in (s.CALIBRATED, s.FIBRES_ON))
        assert later.duration_ms == first.duration_ms + 2000
        for name, given in first.settings["tractSeries"].items():
            before, after = np.array(given), np.array(later.settings["tractSeries"][name])
            assert after[0].tolist() == [0, before[0, 1]] and np.array_equal(after[1:], before + [2000, 0])
        a, b = s.of(s.CALIBRATED, measure), s.of(s.FIBRES_ON, measure)
        assert (b.end_ms, b.level, b.angle_deg) == (a.end_ms + 2000, a.level, a.angle_deg)
        assert b.window == (a.window[0] + 2000, a.window[1] + 2000)


def test_the_grid_finds_the_thickness_of_every_muscle(conditions):
    for name, scenario in conditions.items():
        values = {r["PROPERTY"]: float(r["VALUE"]) for r in scenario.table("MISCELLANEOUS").rows()}
        measure = int(re.search(r"-(\d\d)-x", name)[1])
        assert values["skinLayer"] > 1 and all(values[f"thickness{x}"] > 0 for x in e.UNITS.get(measure, {})), name


# ---------------------------------------------------------------------------- the whole way, on a made-up engine

#: The made-up waves, in mV from peak to peak: the largest M wave, and the responses of the V wave and of the stretch.
M_MAX, V_SIZE, STRETCH = 10.0, 2.5, 0.8


def _sine(times, start, size, length=10.0):
    """One period of a sine with ``size`` from peak to peak."""
    return size / 2 * np.where((times >= start) & (times < start + length), np.sin(2 * np.pi * (times - start) / length), 0)


def _thresholds(muscle):
    """In % of the maximum: 30 units from 0.6% on, 1.2 apart; those of the MG half a % above, and the LG has one in two."""
    first = 0.6 + 1.2 * np.arange(30)
    return {"MG": first + 0.5, "LG": first[::2] + 0.1}.get(muscle, first)


def _potentials(muscle):
    # neither the order of recruitment nor the opposite one
    return 1.0 + (7 * np.arange(len(_thresholds(muscle)))) % 11


class MadeUp(e.GridLab):
    """A model with simple rules in the place of the engine: the torque is a tenth of the impulses of the command, in % of
    the maximum; a unit fires above its threshold; the waves follow the current. With the sensory fibres on, the run starts
    with a discharge and a large torque that are not of the contraction."""

    calls = 0

    def _maximal(self, scenario, muscles, *_):
        MadeUp.calls += 1
        return {"command_hz": 500.0, "whole_pool": True, "torque": 100.0 if muscles == ["TA"] else -100.0, "engine": "made up"}

    def _sweep(self, scenario, column, values, measures):
        MadeUp.calls += 1
        nerve = re.search("CD_NERVE=(...)", column)[1]
        assert [r["CD_NERVE"] for r in scenario.table("NERVE").rows() if r["ACTIVE"]] == [nerve]
        rows = []
        for v in values:
            part = min(1.0, max(0.0, (v - 4) / 4))
            row = {"M": M_MAX * part, "H": max(0.0, 4.0 - abs(v - 5.0) * 2), "reflex": 5.0, "before": 0.5}
            row |= {f"direct-{x}": c.motor_axons(scenario, x) * part * ((x == "TA") == (nerve == "CPN")) for x in ("SOL", "MG", "LG", "TA")}
            rows.append({"value": v, **{k: row[k] for k in measures}})
        return rows

    def _potentials_of(self, muscle):
        return _potentials(muscle)

    def _simulate(self, scenario, series, muscles):
        MadeUp.calls += 1
        step, settings = scenario.step_ms, scenario.settings
        times = np.arange(round(scenario.duration_ms / step) + 1) * step
        (nerve,) = [r for r in scenario.table("NERVE").rows() if r["ACTIVE"]] or [None]
        later = 2000.0 if "gammaDynamic" in settings else 0.0
        anterior = "TA" in str([*series, *muscles]) or "DT:CM_flex" in settings.get("tractSeries", {})
        percent = np.zeros(times.size)
        if settings.get("tractSeries"):
            rate = np.mean([np.interp(times, *np.array(p).T) for p in settings["tractSeries"].values()], axis=0)
            percent = 0.1 * (1 + 0.001 * scenario.seed) * rate * c.times_the_axons(scenario, c.TIBIALIS if anterior else c.TRICEPS)
            percent = np.minimum(percent, 100.0)
        arrays = {}
        torque = percent + np.where(times < min(later, 800.0), 60.0, 0.0)
        if nerve and "torque" in series and not settings.get("tractSeries"):
            after = np.clip(times - 5, 0, None)
            torque = after / 80 * np.exp(1 - after / 80)
        emg = 0.001 * percent * np.where(np.arange(times.size) % 2, 1.0, -1.0)
        if nerve:
            assert nerve["CD_NERVE"] == ("CPN" if anterior else "PTN")
            for start in s.V_PULSES if nerve["FREQUENCY"] < 1 else (nerve["START"],):
                emg = emg + _sine(times, start + 6, M_MAX) + _sine(times, start + 40, V_SIZE) * (nerve["FREQUENCY"] < 1)
        if "jointAngleSignal" in settings:
            emg = emg + sum(_sine(times, start + 45, STRETCH) for start in s.TURN_STARTS)
        for name in series:
            arrays[f"series:{name}"] = (1.0 if anterior else -1.0) * torque if name == "torque" else emg
            if name.startswith(e.DECOMPOSED):
                arrays[name] = np.array([3, 4, 5])
                del arrays[f"series:{name}"]
        for muscle in muscles:
            trains = [self._train(times, percent, one, k) for k, one in enumerate(_thresholds(muscle))]
            if later:
                trains = [np.concatenate([np.arange(20.0, 700.0, 15.0), t]) for t in trains]
            arrays[f"number:{muscle}"] = np.arange(1, len(trains) + 1)
            arrays[f"potential:{muscle}"] = self._potentials_of(muscle)
            arrays[f"twitch:{muscle}"] = np.ones(len(trains))
            arrays[f"counts:{muscle}"] = np.array([t.size for t in trains])
            arrays[f"spikes:{muscle}"] = np.concatenate(trains)
        return Record({"seed": scenario.seed, "step_ms": step, "sample_ms": dict.fromkeys(series, step)}, arrays)

    @staticmethod
    def _train(times, percent, threshold, k):
        """The first spike at the threshold. In a hold, 8 + 0.1 k spikes/s with intervals 10% longer and shorter by turns; in
        a triangle the rate goes from 6 to 16 + 0.1 k, most of it at the start, and is at its peak 0.2 s before the torque."""
        fires = np.flatnonzero(percent >= threshold)
        if fires.size < 100:
            return np.empty(0)
        first, last, top = times[fires[0]], times[fires[-1]], percent.max()
        if percent[-1] > 0.5 * top:
            mean = 1000.0 / (8 + 0.1 * k)
            return first + np.concatenate([[0], np.cumsum(np.tile([1.1 * mean, 0.9 * mean], int((last - first) / mean / 2)))])
        t = np.arange(first, last)
        part = np.clip((np.interp(t + 200, times, percent) - threshold) / (top - threshold), 0, 1)
        phase = np.cumsum(6 + (10 + 0.1 * k) * np.sin(np.pi / 2 * part)) / 1000
        return np.concatenate([[first], np.interp(np.arange(1, int(phase[-1]) + 1), phase, t)])


def _coarse(patch):
    """Two seeds and steps of 1 and 0.5 ms, which the made-up engine does not mind."""
    real = s.base
    patch.setattr(s, "base", lambda model, measure, factor=1.0, seed=11: real(model, measure, 20 * factor, seed))
    patch.setattr(s, "SEEDS", (11, 12))


@pytest.fixture
def coarse(monkeypatch):
    _coarse(monkeypatch)


@pytest.fixture(scope="module")
def made(tmp_path_factory):
    out = tmp_path_factory.mktemp("second")
    with pytest.MonkeyPatch.context() as patch:
        _coarse(patch)
        assert e.run(MadeUp(out, jobs=4)) == []
        calls = MadeUp.calls
        values = e.predictions(MadeUp(out, offline=True))
        assert MadeUp.calls == calls
    return out, {(v.model, v.measure, v.step_factor, v.seed): v for v in values}


@pytest.fixture
def filled(coarse, made):
    return made


def test_the_whole_way_gives_every_value(filled):
    _, values = filled
    assert len(values) == (2 * 12 + 6) * 2 * 2
    assert [(k, v.why) for k, v in values.items() if v.value is None] == []
    for (model, measure, factor, seed), v in values.items():
        if measure in s.CONTRACTIONS and measure != 21:
            assert v.detail["level_percent"] == pytest.approx(100 * s.CONTRACTIONS[measure].level, abs=1.0), (model, measure, factor)
            assert abs(v.detail["maximum"]) == 100
        if measure in (*s.CONTRACTIONS, 24) and measure != 21:
            assert v.detail["command"] == values[model, measure, 1.0, 11].detail["command"]


def _largest(muscle, count, fires):
    order = sorted(fires, key=lambda k: (-_potentials(muscle)[k], k))
    return order[:count]


def test_the_units_of_the_hold_are_matched_among_those_with_the_largest_potentials(filled):
    _, values = filled
    marks = {x: _thresholds(x) for x in s.TRICEPS}

    def expected(counts):
        chosen = {x: _largest(x, counts[x], np.flatnonzero(marks[x] < 38)) for x in s.TRICEPS}
        return {x: [k for k in own if marks[x][k] > 10 and all(any(abs(marks[x][k] - marks[y][j]) <= 1 for j in chosen[y])
                                                               for y in s.TRICEPS if y != x)] for x, own in chosen.items()}

    some, every = expected(e.UNITS[13]), expected(dict.fromkeys(s.TRICEPS, 99))
    assert 0 < len(some["SOL"]) < len(every["SOL"])
    for model in s.ASKED:
        for factor in c.STEP_FACTORS:
            v, w = values[model, 13, factor, 12], values[model, 14, factor, 12]
            assert v.detail["units"] == {"SOL": 12, "MG": 22, "LG": 10}
            assert v.detail["units_with_value"] == w.detail["units_with_value"] == {x: len(k) for x, k in some.items()}
            assert v.detail["all_units_with_value"] == {x: len(k) for x, k in every.items()}
            assert v.value == pytest.approx(10, abs=0.15)
            # the mean of 1 / (1.1 T) and 1 / (0.9 T), over the units and then over the muscles
            rate = lambda kept: np.mean([np.mean([8 + 0.1 * k for k in own]) for own in kept.values()]) / 0.99
            assert w.value == pytest.approx(rate(some), rel=2e-3) and w.all_units == pytest.approx(rate(every), rel=2e-3)


def test_the_triangle_has_the_peak_rate_and_the_brace_height(filled):
    _, values = filled
    fires = np.flatnonzero(_thresholds("SOL") < 19)
    chosen = _largest("SOL", 5, fires)
    for model in s.ASKED:
        v, w = values[model, 15, 0.5, 11], values[model, 16, 0.5, 11]
        assert v.detail["units"] == w.detail["units"] == 5 and v.detail["all_units"] >= 14
        assert v.value == pytest.approx(16 + 0.1 * np.mean(chosen), abs=0.5)
        assert w.detail["at_ms"] == pytest.approx(11000 + s.later_ms(model), abs=60)
        # a quarter of a sine is above its chord by 21% of its height at most, and the smoothing rounds its ends
        assert w.value == pytest.approx(21, abs=6) and 3 <= w.detail["units_with_value"] <= 5
        # every unit without a value has its reason, and those with fewer than ten spikes are in the count of all
        assert sum(w.detail["no_value"].values()) == 5 - w.detail["units_with_value"] and "no_value" not in v.detail
        lost = dict(w.detail["all_no_value"])
        few = lost.pop(m.FEW, 0)
        assert sum(lost.values()) == w.detail["all_units"] - w.detail["all_units_with_value"] and few == 1
        assert few + w.detail["all_units"] == np.count_nonzero(_thresholds("SOL") < 20)


def test_the_recruitment_and_the_torque(filled):
    _, values = filled
    marks = _thresholds("TA")
    for model in s.ASKED:
        v = values[model, 17, 1.0, 12]
        # the torque goes up by 1% of the maximum in 0.2 s: the first spike is less than one sample after the threshold
        assert v.value == pytest.approx(np.mean(marks[_largest("TA", 15, range(30))]), abs=0.02)
        assert v.all_units == pytest.approx(marks.mean(), abs=0.02) and v.detail["all_units"] == 30
        assert v.detail["decomposed"] == pytest.approx(marks[2:5].mean(), abs=0.02) and v.detail["decomposed_units"] == 3
    # the torque of the comparator is flat, and that of the other two has the slow input of the scenario
    assert values[s.COMPARATOR, 18, 1.0, 11].value < 1e-6 < 0.1 < values[s.CALIBRATED, 18, 1.0, 11].value
    assert values[s.FIBRES_ON, 18, 1.0, 11].value == pytest.approx(values[s.CALIBRATED, 18, 1.0, 11].value, rel=0.02)


def test_the_nerve_and_the_reflexes(filled):
    _, values = filled
    for model in c.MODELS:
        for factor in c.STEP_FACTORS:
            one = {k: values[model, k, factor, 11] for k in range(19, 25)}
            # from the M wave, 6 ms after the pulse, to the peak of the torque, 80 ms after it
            assert one[19].value == pytest.approx(74, abs=1) and one[19].detail["current_ma"] == pytest.approx(1.1 * 8)
            # x exp(1 - x) is 1/2 at x = 2.678
            assert one[20].value == pytest.approx(1.678 * 80, abs=1.5)
            # the EMG of the contraction is in the two windows, with a tenth of a mV on each side at the maximum
            force = 1.0 if model == s.CALIBRATED else 0.5
            assert one[21].value == pytest.approx((V_SIZE + 0.2 * force) / (M_MAX + 0.2 * force), abs=0.01)
            assert one[21].detail["current_ma"] == pytest.approx(1.5 * 8)
            assert one[21].detail["level_percent"] == pytest.approx(100 * force, rel=0.02)
            assert one[22].value == pytest.approx(100 * np.mean([4, 3.5, 3.5]) / M_MAX)
            assert one[22].detail["before_percent"] == pytest.approx(5)
            assert one[23].value == pytest.approx(100 * 4 / M_MAX) and one[23].detail["current_ma"] == 5
            assert one[24].detail["background_percent"] == pytest.approx(s.BACKGROUND_PERCENT, abs=s.BACKGROUND_TOLERANCE)
            # the made-up background does not change from turn to turn, so that the mean of the nine turns has it, 0.07 mV
            assert one[24].value == pytest.approx(100 * (STRETCH + 0.07) / (M_MAX + 0.07), rel=0.03)
            assert 45 <= one[24].detail["latency_ms"] <= 48


def test_the_file_of_a_command_names_no_seed_that_is_not_there(filled):
    out, _ = filled
    for path in (out / "commands").glob("*.json"):
        value = json.loads(path.read_text(encoding="utf-8"))["value"]
        assert {"first_seed", "every_seed"} <= set(value) and not [k for k in value if k.startswith("seed")], path.name


def test_a_response_that_is_not_there(coarse, monkeypatch, tmp_path):
    monkeypatch.setitem(globals(), "STRETCH", 0.0)
    found = e.SecondExperiment(MadeUp(tmp_path), s.CALIBRATED).value(24, 1.0, 11)
    # no response is a size of zero, and no latency: a result, and not a missing value
    assert found.value == 0 and found.detail["latency_ms"] is None


def test_a_pool_with_no_match_keeps_what_every_unit_gives(coarse, monkeypatch, tmp_path):
    monkeypatch.setattr(e, "UNITS", {**e.UNITS, 13: {"SOL": 1, "MG": 1, "LG": 1}})
    monkeypatch.setattr(sys.modules[__name__], "_potentials", lambda muscle: np.arange(30.0) if muscle == "SOL" else -np.arange(30.0)[:len(_thresholds(muscle))])
    found = e.SecondExperiment(MadeUp(tmp_path), s.COMPARATOR).value(13, 1.0, 11)
    assert found.value is None and found.why == e.NO_NUMBER[13] and found.all_units == pytest.approx(10, abs=0.15)


def test_a_silent_muscle_stops_nothing(coarse, monkeypatch, tmp_path):
    # the grid cannot be made of a muscle with no spikes, and it is not asked for
    silent = Record({"seed": 11}, {"number:LG": np.array([1, 2]), "counts:LG": np.array([0, 0])})
    monkeypatch.setattr(e, "record_of", lambda run, series, muscles: silent)
    monkeypatch.setattr(m, "_on_the_skin", lambda *_, **__: pytest.fail("there is no EMG to make"))
    found = e.GridLab(tmp_path)._record(None, [f"{e.DECOMPOSED}LG:0:100"], ["LG"])
    assert np.isnan(found.arrays["potential:LG"]).tolist() == [True, True] and found.arrays[f"{e.DECOMPOSED}LG:0:100"].size == 0
    # and the measures that need it have no value, with the reason
    real = _thresholds
    monkeypatch.setattr(sys.modules[__name__], "_thresholds", lambda muscle: real(muscle) + 1000 * (muscle == "LG"))
    monkeypatch.setattr(MadeUp, "_potentials_of", lambda self, muscle: np.full(len(real(muscle)), np.nan) if muscle == "LG" else _potentials(muscle))
    experiment = e.SecondExperiment(MadeUp(tmp_path / "made"), s.CALIBRATED)
    for k in (13, 14):
        value = experiment.value(k, 1.0, 11)
        assert value.value is None and value.why == e.NO_NUMBER[k] and value.detail["units"]["LG"] == 0


# ---------------------------------------------------------------------------- the real engine, in scenarios that are not of the list


@pytest.fixture
def engine():
    try:
        return _find_jar(None), _find_java(None)
    except FileNotFoundError as error:
        pytest.skip(str(error))


def test_the_real_runner_takes_every_condition(engine):
    jar, java = engine
    assert predict.check(jar, str(java)) == 0


def test_the_lab_keeps_the_grid_of_a_real_run(engine, tmp_path):
    jar, java = engine
    name = "legacy-trapezoid-ta"
    assert name not in {x for pair in s.SCENARIOS.values() for x in pair}
    scenario = c.constant(Scenario.load(REPO / "scenarios" / f"{name}.json"), s.TIBIALIS, 150.0, 1200.0)
    asked = {"series": ["torque", f"{e.DECOMPOSED}TA:200:1200"], "muscles": ["TA"]}
    record = e.GridLab(tmp_path, jar=jar, java=java).run(scenario, "one", **asked)
    trains, _ = record.units("TA")
    potential, number = record.arrays["potential:TA"], record.arrays["number:TA"]
    assert len(trains) == potential.size == number.size == c.motor_axons(scenario, "TA") and potential.min() > 0
    found = record.arrays[asked["series"][1]]
    # what is found fires, and is not made of the weakest potentials
    fires = {int(number[k]): potential[k] for k in m.that_fire(trains, 2, 200.0, 1200.0)}
    assert found.dtype.kind == "i" and set(found.tolist()) <= set(fires)
    if found.size:
        assert min(fires[n] for n in found.tolist()) > np.median(list(fires.values()))
    still = e.GridLab(tmp_path, jar=jar, java=java).run(c.constant(scenario, s.TIBIALIS, 0.0, 100.0), "still",
                                                        series=[f"{e.DECOMPOSED}TA:0:100"], muscles=["TA"])
    assert len(still.units("TA")[0]) == len(trains) and not any(t.size for t in still.units("TA")[0])
    c.constant(scenario, s.TIBIALIS, 150.0, 1200.0)
    kept = e.GridLab(tmp_path, offline=True).run(scenario, "one", **asked)
    assert np.array_equal(kept.arrays["potential:TA"], potential)


# ---------------------------------------------------------------------------- the predictions


def _imported(name, seen):
    for node in ast.walk(ast.parse((GATE / f"{name}.py").read_text(encoding="utf-8"))):
        found = [a.name for a in node.names] if isinstance(node, ast.Import) else [node.module] if isinstance(node, ast.ImportFrom) else []
        for module in found:
            if (GATE / f"{module}.py").is_file() and module not in seen:
                seen.add(module)
                _imported(module, seen)
    return seen


def test_the_predictions_know_nothing_of_the_people():
    assert not {x for x in _imported("second_predict", set()) if "compare" in x}
    # and the first gate does not depend on the second one
    assert not {x for name in ("predict", "compare") for x in _imported(name, set()) if x.startswith("second")}


def test_the_parts_make_the_whole(filled, tmp_path, monkeypatch):
    out, values = filled
    # they are calculated above
    monkeypatch.setattr(e, "predictions", lambda lab, measures, models: [values[k] for k in e.asked(measures, models)])
    version = {"tag": "v0", "commit": "0" * 40, "code_sha256": "1"}
    lab = MadeUp(out, offline=True)
    parts = [predict.write(lab, version, [19, 20, 23]), predict.write(lab, version, [13, 14, 15, 16, 17, 18, 21, 22, 24], list(c.MODELS)),
             predict.write(lab, version, models=[s.FIBRES_ON])]
    assert [p.name for p in parts] == ["predictions-part-19-20-23.json", "predictions-part-calibrated-comparator-13-14-15-16-17-18-21-22-24.json",
                                       "predictions-part-fibres-on-" + "-".join(map(str, s.MEASURES)) + ".json"]
    joined = json.loads(predict.join(parts, version, tmp_path).read_text(encoding="utf-8"))
    assert len(joined["values"]) == len(values) and joined["protocol"].endswith("42.6") and len(joined["parts"]) == 3
    assert all(v["value"] == values[v["model"], v["measure"], v["step_factor"], v["seed"]].value for v in joined["values"])
    with pytest.raises(first_predict.NotReady, match="24 values are missing and 0 are there twice"):
        predict.join(parts[:2], version, tmp_path / "no")
    with pytest.raises(first_predict.NotReady, match="0 values are missing and 24 are there twice"):
        predict.join([*parts, parts[2]], version, tmp_path / "no")
    with pytest.raises(first_predict.NotReady, match=r"another version \(code_sha256\)"):
        predict.join(parts, {**version, "code_sha256": "2"}, tmp_path / "no")


def test_a_missing_run_holds_the_file(coarse, tmp_path):
    with pytest.raises(first_predict.NotReady, match="runs are missing, such as calibrated-23-curve"):
        predict.write(MadeUp(tmp_path, offline=True), {}, [23])


def test_only_the_release_is_tested(tmp_path, monkeypatch):
    assert predict.one_model()["version"] == 5
    other = tmp_path / "other.jar"
    other.write_bytes(b"another runner")
    with pytest.raises(first_predict.NotReady, match="is not the runner of v4.15.0"):
        predict.version_of(other, "java")
    monkeypatch.setattr(predict, "prove", lambda *_: pytest.fail("the proof is of the release too"))
    assert predict.main(["prove", "--jar", str(other)]) == 2
    # the texts of a scenario may change after the release, and its values may not
    now = lambda path: json.loads((REPO / path).read_text(encoding="utf-8"))

    def released(root, command, where):
        assert command == "show" and where.startswith("v4.15.0:")
        data = now(where.partition(":")[2])
        data["description"] = "another text"
        if where.endswith(changed):
            (data["legacy"] if "legacy" in data else data)["settings"]["tractSizeWeight"] = {"SOL": 9.0}
        return json.dumps(data)

    monkeypatch.setattr(predict, "_git", released)
    changed = "none"
    predict.as_released()
    for changed in ("delta-f-ta.json", "ankle-5.profile.json"):
        with pytest.raises(first_predict.NotReady, match=re.escape(changed)):
            predict.as_released()


def test_the_plan_is_said(capsys, monkeypatch):
    monkeypatch.setattr(predict, "as_released", lambda: None)       # a shallow clone has no tag
    assert predict.main(["plan", "--jobs", "3"]) == 0
    said = capsys.readouterr().out
    assert "22  delta-f-ta, against legacy-delta-f-ta, background at 12.5% with the ankle at 0°" in said and "with 3 runs together" in said
    # every value asked for is in the count of the time
    counted = {(model, k) for k, model, seconds, hours in predict.cost() if seconds > 0 and hours > 0}
    assert counted == {(model, 13 if k == 14 else 15 if k == 16 else k) for model, k, *_ in e.asked()}
    assert predict.main(["check"]) == 2 and "remoto-cli-4.15.0.jar" in capsys.readouterr().err


def test_the_proof_of_two_machines_reads_nothing_of_the_list(monkeypatch):
    assert not set(predict.PROVED) & {name for pair in s.SCENARIOS.values() for name in pair}
    monkeypatch.setattr(MadeUp, "_sweep", lambda self, scenario, column, values, measures: [{"value": v, **dict.fromkeys(measures, v)} for v in values])
    monkeypatch.setattr(e, "GridLab", lambda out, jar, java: MadeUp(out))
    found = dict(predict.prove(Path("no.jar"), "java"))
    assert found == dict(predict.prove(Path("no.jar"), "java")) and {"curve", "potential:TA", "spikes:TA", "decomposed:TA:100:1600"} <= set(found)
    # the last digits of a calculation do not count, and the ninth does
    assert predict._digest([1 / 3, 2.0]) == predict._digest([1 / 3 + 1e-14, 2.0]) != predict._digest([1 / 3 + 1e-8, 2.0])


# ---------------------------------------------------------------------------- the comparison


def test_the_people_are_those_of_the_notes():
    notes = _notes()
    rows = re.findall(r"^\| (\d+) \| ([^|]+) \| ([^|]+) \| [^|]+\|[^|]+\| ([^|]+) \| ([^|]+) \| ([^|]+) \| ([^|]+) \|$",
                      notes.split("#### The list")[1].split("####")[0], re.M)
    near = {int(k): rest for k, *rest in re.findall(r"^\| (\d+) \| ([\d.]+) ± ([\d.]+)[ ᵈ]* \| ([\d.]+) \| ([\d.]+)", notes, re.M)}
    assert [int(r[0]) for r in rows] == list(s.MEASURES) == list(compare.PEOPLE) == list(near)
    for number, group, name, spread, *quartiles in rows:
        people = compare.PEOPLE[int(number)]
        assert (people.group, people.name) == (group, name)
        assert [people.q1, people.median, people.q3] == [float(re.match(r"[\d.]+", q)[0]) for q in quartiles], name
        mean, sd, low, high = near[int(number)]
        assert (people.mean, people.sd) == (float(mean), float(sd)) and (spread == "–" or spread == f"{mean} ± {sd}"), name
        places = len(low.partition(".")[2])
        assert (round(people.mean - people.sd, places), round(people.mean + people.sd, places)) == (float(low), float(high)), name
        assert ("**not blind**" in notes) and (people.group in compare.ENOUGH)
    assert f"Measures {compare.NOT_BLIND[0]}, {compare.NOT_BLIND[1]}, {compare.NOT_BLIND[2]} and {compare.NOT_BLIND[3]} are marked **not blind**" in notes
    for k, (low, middle, high) in compare.OTHER_RECORDING.items():
        assert re.search(rf"^\| {k}, .*\| {low}, {middle} and {high} \(13 people", notes, re.M)
    hits = dict(re.findall(r"^\| (motor pool|H reflex) \| \d \| (\d) \|", notes, re.M))
    assert hits == {"motor pool": "3", "H reflex": "2"} == {g: str(compare.ENOUGH[g]) for g in hits} and compare.ENOUGH["nerve"] is None


def _made(change=None):
    """Predictions in which the calibrated model is the median of the people, and the other two are 1 range above it."""
    rows = {}
    for model, k, f, seed in e.asked():
        p = compare.PEOPLE[k]
        rows[model, k, f, seed] = {"model": model, "measure": k, "step_factor": f, "seed": seed, "why": None, "all_units": 7.0,
                                   "value": p.median + (0 if model == s.CALIBRATED else p.q3 - p.q1),
                                   "detail": {"decomposed": 30.0, "latency_ms": 42.0}}
    if change:
        change(rows)
    return {"values": list(rows.values())}


HEAD = {"tag": "v0", "deposited": "", "predictions_sha256": "", "code_sha256": ""}


def test_the_words_and_the_verdicts():
    found = compare.compare(_made())
    groups = found["groups"]
    assert [(g["hits"], g["of"], g["passes"]) for g in groups.values()] == [(6, 6, True), (2, 2, None), (3, 3, True), (1, 1, True)]
    assert groups["motor pool"]["blind"] == {"of": 3, "hits": 3} and groups["nerve"]["blind"] == {"of": 1, "hits": 1}
    assert groups["motor pool"]["hits_with_the_fibres_on"] == 0 and {r[s.COMPARATOR]["word"] for r in found["measures"]} == {"far"}
    page = compare.text(found, HEAD)
    assert "| nerve | 2 of 2 | 0 | – | none: the hits only | 0 |" in page
    assert "closer to the people in 12 of 12 measures." in page and "maximal contraction of the" not in page
    assert "| motor pool | 6 of 6 | 0 | 3 | passes, with the sensory fibres off | 0 |" in page

    def change(rows):
        for seed in s.SEEDS:
            for f in c.STEP_FACTORS:
                rows[s.CALIBRATED, 13, f, seed]["value"] = 15.0 + 0.02              # within one SD of the mean
                rows[s.CALIBRATED, 16, f, seed]["value"] = 51.2
                rows[s.CALIBRATED, 24, f, seed]["detail"] = {"latency_ms": 49.0}
            rows[s.CALIBRATED, 14, 0.5, seed]["value"] = 11.7                       # out at half the step alone, by little
            rows[s.CALIBRATED, 15, 0.5, seed]["value"] = 11.6                       # a hit at one step, and far at the other
            rows[s.CALIBRATED, 21, 1.0, seed]["value"] = 0.34                       # the limit is inside
        for seed in s.SEEDS[:2]:
            rows[s.CALIBRATED, 22, 1.0, seed] |= {"value": None, "why": "no wave"}  # two seeds do not take the median away
        for seed in s.SEEDS[:3]:
            rows[s.CALIBRATED, 23, 1.0, seed] |= {"value": None, "why": "no wave"}
        for k in (18, 21):
            for f in c.STEP_FACTORS:
                for seed in s.SEEDS:
                    rows[s.COMPARATOR, k, f, seed]["detail"] = {"whole_pool": False, "maximum_at_hz": 250.0}
        rows[s.CALIBRATED, 17, 1.0, 11]["detail"] |= {"whole_pool": True, "maximum_at_hz": 300.0}

    found = compare.compare(_made(change))
    words = {r["measure"]: r[s.CALIBRATED]["word"] for r in found["measures"]}
    assert words == {**dict.fromkeys(s.MEASURES, "hit"), 13: "near", 14: "near", 15: "far", 16: "near", 23: "far"}
    groups = found["groups"]
    assert (groups["motor pool"]["hits"], groups["motor pool"]["near"], groups["motor pool"]["passes"]) == (2, 3, False)
    assert groups["H reflex"]["hits"] == 2 and groups["H reflex"]["passes"]
    # the size alone is not a pass of the stretch reflex
    assert groups["stretch reflex"]["hits"] == 1 and groups["stretch reflex"]["passes"] is False
    # the comparator has the value of 23, and it is the closer one there for that reason alone
    assert found["decided_by_a_missing_value"] == [23] == found["comparator_closer"] and len(found["calibrated_closer"]) == 11
    page = compare.text(found, HEAD)
    assert "closer to the people in 11 of 12 measures; in 23 one of the models gives no value" in page
    assert "In 18, 21 the maximal contraction of the comparator model is that at 250 spikes/s, the rate of its publications" in page
    assert "of the calibrated model is that at" not in page
    assert "| stretch reflex | 1 of 1 | 0 | 1 | does not pass: it needs the latency too | 0 |" in page
    assert "49 / 49 ms, outside the 40.4 to 43.3 ms of the people of measure 12" in page
    assert "15, 9.5 to 11.2, outside; 16, 38.9 to 50.5, outside" in page
    assert "- measure 23, calibrated: no wave" in page and "- measure 22, calibrated: no wave" in page


def test_predictions_that_are_not_those_of_the_protocol():
    data = _made()
    with pytest.raises(ValueError, match="1 values missing"):
        compare.compare({"values": data["values"][1:]})
    with pytest.raises(ValueError, match="two values"):
        compare.compare({"values": data["values"] + data["values"][:1]})


def test_the_comparison_takes_only_the_deposited_file(tmp_path, monkeypatch, capsys):
    path = tmp_path / "predictions.json"
    path.write_text(json.dumps({"tag": "v0", "commit": "0" * 40, "code_sha256": first_predict.code_sha256(), **_made()}), encoding="utf-8")
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    asked = [str(path), "--deposited", "https://example.org/1", "--sha256"]
    assert compare.main([*asked, "0" * 64]) == 2 and "not the deposited one" in capsys.readouterr().err
    assert compare.main([*asked, digest]) == 0
    page = (tmp_path / "comparison.md").read_text(encoding="utf-8")
    assert digest in page and "| 24 | size of the first response, SOL, standing |" in page
    assert len(json.loads((tmp_path / "comparison.json").read_text(encoding="utf-8"))["measures"]) == 12
    monkeypatch.setattr(first_predict, "code_sha256", lambda: "another")
    assert compare.main([*asked, digest]) == 2 and "another version of the analysis" in capsys.readouterr().err
    assert first_compare.PEOPLE.keys().isdisjoint(compare.PEOPLE)
