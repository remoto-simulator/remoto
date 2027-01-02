"""The maximal contraction: the rule that finds its command, the units it counts, and the levels in % of it."""

import itertools
import math
import warnings
from contextlib import nullcontext
from pathlib import Path
from types import SimpleNamespace

import numpy as np
import pytest

from pyremoto import Scenario, maximal, maximal_contraction, measure_contraction, set_constant_command
from pyremoto.run import Neuron

REPO = Path(__file__).resolve().parents[2]


def contraction(rate, seed, active, total=350, torque=None):
    return maximal.Contraction(rate, seed, rate / 10 if torque is None else torque, {"TA": rate}, {"TA": {"S": (active, total)}},
                               {"TA": {"S": rate / 12}})


@pytest.fixture
def pool(monkeypatch):
    """A pool without the engine: ``pool.whole_from[seed]`` is the rate from which it fires whole."""
    asked = []
    fake = SimpleNamespace(whole_from={}, asked=asked)

    def run_local(scenario, out, *, seed, threads, jar, java):
        rate = scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_flex")[0]["AMP"]
        asked.append((rate, seed))
        return nullcontext(SimpleNamespace(seed=seed, engine_version="fake"))

    def measure(run, muscles, rate):
        # the units come in between half the rate of the whole pool and that rate
        last = fake.whole_from.get(run.seed, 400)
        return contraction(rate, run.seed, max(0, min(350, int(350 * (2 * rate / last - 1)))))

    monkeypatch.setattr(maximal, "run_local", run_local)
    monkeypatch.setattr(maximal, "measure_contraction", measure)
    return fake


def test_the_command_is_the_lowest_of_the_grid_with_the_whole_pool(pool):
    found = maximal_contraction("maximal-contraction-ta", ["TA"], tract="CM_flex")
    assert found.command_hz == 400
    assert found.torque == pytest.approx(40)
    assert found.percent(10) == pytest.approx(25)
    assert found.engine_version == "fake"
    assert [r.seed for r in found.at_command] == [1, 2, 3, 4, 5]


def test_most_of_the_seeds_decide(pool):
    # two late seeds of five do not move the command, three do
    pool.whole_from = {4: 475, 5: 475}
    assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex").command_hz == 400
    pool.whole_from = {3: 475, 4: 475, 5: 475}
    assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex").command_hz == 475


def test_a_first_seed_that_comes_late_does_not_hide_the_command(pool):
    # the strides use seed 1: with it whole only from 480 spikes/s, the others are still found at 400
    pool.whole_from = {1: 480}
    assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex").command_hz == 400
    # and a first seed never whole does not hide it either
    assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", to_hz=475).command_hz == 400


@pytest.mark.parametrize("n", [1, 2, 3, 4, 5])
def test_the_seeds_that_cannot_change_the_answer_are_not_run(pool, n):
    seeds, most = range(1, n + 1), n // 2 + 1
    for late in itertools.product((400, 475), repeat=n):
        pool.whole_from = dict(zip(seeds, late))
        pool.asked.clear()
        found = maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", seeds=seeds)
        # the definition, with every seed at every rate of the grid
        assert found.command_hz == next(rate for rate in range(100, 1001, 25) if 2 * sum(rate >= x for x in late) > n)
        assert [r.seed for r in found.at_command] == list(seeds)
        assert len(pool.asked) == len(set(pool.asked))
        # at 350 no seed fires whole: the last ones have nothing to decide
        assert {seed for rate, seed in pool.asked if rate == 350} <= set(seeds[:most])


def test_the_command_does_not_depend_on_how_many_run_at_once(pool):
    pool.whole_from = {1: 610, 2: 560, 3: 640, 4: 590, 5: 600}
    found = [maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", parallel=n) for n in (1, 3, 10)]
    assert {f.command_hz for f in found} == {600}
    assert {f.torque for f in found} == {60}


def test_a_run_made_ahead_that_fails_is_not_an_error(pool):
    def make(rate, seed):
        if rate > 500:
            raise RuntimeError(f"no run at {rate:g}")
        return contraction(rate, seed, 350 if rate >= pool_from else 0), "fake"

    pool_from = 400
    for n in (1, 10):
        assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", parallel=n, make=make).command_hz == 400
    # the search gets to this one
    pool_from = 700
    for n in (1, 10):
        with pytest.raises(RuntimeError, match="no run at 575"):
            maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", parallel=n, make=make)


def test_a_pool_whole_from_the_start_of_the_grid_is_warned_about(pool):
    with pytest.warns(UserWarning, match="500 spikes/s, the first rate of the grid: start lower"):
        assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", from_hz=500).command_hz == 500
    with warnings.catch_warnings():
        warnings.filterwarnings("error", message=".*the first rate of the grid")
        warnings.filterwarnings("ignore", message=".*asks each axon of the tract")
        assert maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", from_hz=375).command_hz == 400


def test_a_command_above_what_an_axon_sustains_is_warned_about(pool):
    with pytest.warns(UserWarning, match=r"asks each axon of the tract for 400 spikes/s.*more than some 100"):
        assert maximal_contraction("maximal-contraction-ta", ["TA"], tract="CM_flex").command_hz == 400
    pool.whole_from = dict.fromkeys(range(1, 6), 100)
    with warnings.catch_warnings():
        warnings.simplefilter("error")
        # at the limit there is nothing to say
        assert maximal_contraction("maximal-contraction-ta", ["TA"], tract="CM_flex", from_hz=25).command_hz == 100


def test_a_pool_never_whole_has_no_maximum(pool):
    pool.whole_from = dict.fromkeys(range(1, 6), 5000)
    found = maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", to_hz=500)
    assert found.command_hz is None
    assert max(rate for rate, _ in pool.asked) == 500
    with pytest.raises(ValueError, match="up to 500 spikes/s"):
        found.torque
    with pytest.raises(ValueError, match="no maximal contraction"):
        found.percent(3)


def test_a_level_does_not_depend_on_the_sign_of_the_direction():
    plantar = [contraction(300, seed, 350, torque=-200.0) for seed in (1, 2)]
    found = maximal.MaximalContraction(["TA"], "CM_ext", 300, plantar)
    assert found.torque == -200
    assert found.percent(50) == found.percent(-50) == pytest.approx(25)


def test_wrong_arguments_are_refused():
    with pytest.raises(ValueError, match="muscle"):
        maximal_contraction("maximal-contraction-ta", [], tract="CM_flex")
    with pytest.raises(ValueError, match="seed"):
        maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", seeds=[])
    with pytest.raises(ValueError, match="grid"):
        maximal_contraction("maximal-contraction-ta", "TA", tract="CM_flex", from_hz=500, to_hz=400)


def test_the_constant_command_replaces_the_one_of_the_scenario():
    scenario = Scenario.load("force-variability-triceps-5-mvc-ageing")  # a gamma tract at 12.8 spikes/s for 8 s
    set_constant_command(scenario, "CM_ext", 300, 2500)
    where = {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": "CM_ext"}
    row = scenario.table("DESCENDING_COMMANDS").rows(**where)[0]
    assert (row["CD_SIGNAL"], row["MOD_TYPE"], row["AMP"], row["TINI"], row["TFIN"]) == ("constant", "rate", 300, 0, 2500)
    assert scenario.table("NEURON_TYPE").rows(**where)[0]["DISTRIBUTION"] == "P"
    assert scenario.duration_ms == 2500
    with pytest.raises(KeyError, match="CM_ext"):
        set_constant_command(scenario, "CM_none", 300, 2500)
    with pytest.raises(ValueError, match="positive"):
        set_constant_command(scenario, "CM_ext", 0, 2500)


def test_a_unit_is_active_with_two_spikes_in_the_window():
    neurons = [Neuron("TA", "MN", kind, f"MN {kind} {i}", i, 0) for i, kind in enumerate(["S", "S", "S", "FF", "FF"])]
    trains = [np.arange(1500.0, 2500.0, 50), np.arange(1500.0, 2500.0, 100), np.array([1400.0, 1600.0, 2500.0]),
              np.array([1700.0]), np.array([])]
    times = np.array([1499.0, 1500.0, 2499.0, 2500.0])
    run = SimpleNamespace(seed=7, scenario={}, spikes=lambda name: SimpleNamespace(neurons=neurons, trains=trains),
                          series=lambda name: SimpleNamespace(times_ms=times, values=np.array([99.0, 2.0, 4.0, 99.0])))
    found = measure_contraction(run, ["TA"], 250)
    assert found.active == {"TA": {"S": (2, 3), "FF": (0, 2)}}
    assert found.share == pytest.approx(0.4)
    assert found.rates["TA"]["S"] == 15 and math.isnan(found.rates["TA"]["FF"])
    assert found.torque == 3 and found.forces == {"TA": 3}
    assert not found.whole


def test_a_muscle_with_no_spike_at_all():
    # the engine writes no output of spikes then, and the neurons are in the table of the run
    def spikes(name):
        raise KeyError(name)

    neurons = [Neuron("TA", "MN", "S", f"MN S {i}", i, 0) for i in range(3)] + [Neuron("TA", "IN", "RC", "RC 1", 0, 0)]
    run = SimpleNamespace(seed=1, scenario={}, spikes=spikes, neurons=neurons,
                          series=lambda name: SimpleNamespace(times_ms=np.array([2000.0]), values=np.array([0.0])))
    assert measure_contraction(run, ["TA"]).active == {"TA": {"S": (0, 3)}}
    with pytest.raises(KeyError):
        measure_contraction(run, ["SOL"])


def test_a_scenario_with_a_tract_for_each_muscle():
    scenario = Scenario.load(REPO / "scenarios" / "coherence-triceps-30-mvc-noise.json")
    tracts = ["CM_ext", "RBE_ext", "RBI_ext"]
    before = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="excitatory_MN")
    set_constant_command(scenario, tracts, 300.0, 2500.0)
    for tract in tracts:
        row = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)[0]
        command = scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)[0]
        assert (row["DISTRIBUTION"], row["MEAN"], command["CD_SIGNAL"], command["AMP"]) == ("P", 0, "constant", 300.0)
    # the noise of each motoneuron is not a command, and stays
    assert scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="excitatory_MN") == before
    with pytest.raises(ValueError, match="at least one tract"):
        set_constant_command(scenario, [], 300.0, 2500.0)


def test_the_types_come_in_the_order_of_recruitment():
    # the summary table of the engine has another order
    neurons = [Neuron("TA", "MN", kind, f"MN {kind} 1", i, 0) for i, kind in enumerate(["FF", "S", "FR"])]
    run = SimpleNamespace(seed=1, scenario={}, spikes=lambda name: SimpleNamespace(neurons=neurons, trains=[np.array([1600.0, 1700.0])] * 3),
                          series=lambda name: SimpleNamespace(times_ms=np.array([2000.0]), values=np.array([1.0])))
    found = measure_contraction(run, ["TA"])
    assert list(found.active["TA"]) == list(found.rates["TA"]) == ["S", "FR", "FF"]
    assert found.whole


def test_the_lost_motoneurons_are_not_waited_for():
    # the loss takes the largest units, whatever the order of the table: here the FF and one FR of two
    neurons = [Neuron("TA", "MN", kind, f"MN {kind} {i}", i, 0) for i, kind in enumerate(["FF", "S", "S", "FR", "FR"])]
    fires, silent = np.array([1600.0, 1700.0]), np.array([])
    run = SimpleNamespace(seed=1, scenario={"legacy": {"settings": {"motoneuronLoss": {"TA": 0.5}}}},
                          spikes=lambda name: SimpleNamespace(neurons=neurons, trains=[silent, fires, fires, fires, silent]),
                          series=lambda name: SimpleNamespace(times_ms=np.array([2000.0]), values=np.array([1.0])))
    found = measure_contraction(run, ["TA"])
    assert found.active == {"TA": {"S": (2, 2), "FR": (1, 1)}}
    assert found.whole
