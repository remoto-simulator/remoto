"""The calibration of a descending command: the cost, the edits of the scenario and the search.

The search runs here on a stand-in for the simulator, a formula from the command to the measures,
so that these tests need no engine; ``test_engine.py`` runs a short one on the engine itself.
"""

import importlib.util
import math
import sys
import types
from pathlib import Path

import pytest

from pyremoto import (Calibration, Convergence, Scenario, Trial, calibrate, rate_targets, relative_error,
                      set_common_modulation, set_descending_command)
from pyremoto.calibrate import DEFAULT_SPACE

REPO = Path(__file__).resolve().parents[2]
SOLEUS = REPO / "scenarios" / "remoto-17-default-soleus-contraction.json"
FULL = REPO / "scenarios" / "modelo-completo.json"  # CM_ext and CM_flex both active
TA_TRAPEZOID = REPO / "scenarios" / "recruitment-ta-trapezoid.json"


@pytest.fixture()
def soleus():
    return Scenario.load(SOLEUS)


def _tract(scenario, name="CM_ext"):
    return scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=name)[0]


def _signal(scenario, name="CM_ext"):
    return scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=name)[0]


def _rate(scenario, name="CM_ext"):
    """The rate of a tract written as these tests write it: a whole interval, or a constant signal."""
    mean = _tract(scenario, name)["MEAN"]
    return 1000 / mean if mean else _signal(scenario, name)["AMP"]


def _connectivity(scenario, tract="CM_ext"):
    return {(r["CD_NUCLEUS"], r["CD_CONDUCTANCE_TYPE"]): r["CONNECTIVITY"]
            for r in scenario.table("CONDUCTANCE_TYPE").rows(CD_NUCLEUS_PRE="DT")
            if r["CD_CONDUCTANCE_TYPE"].startswith(f"TR {tract}-")}


# ---------------------------------------------------------------------------- the cost


def test_the_cost_is_the_sum_of_the_relative_errors():
    targets = {"rate_mean(disparos-SOL)": 10.0, "rate_sd(disparos-SOL)": 2.0}
    assert relative_error({"rate_mean(disparos-SOL)": 12.0, "rate_sd(disparos-SOL)": 1.5}, targets) \
        == pytest.approx(2 / 10 + 0.5 / 2)
    assert relative_error({"rate_mean(disparos-SOL)": 10.0, "rate_sd(disparos-SOL)": 2.0}, targets) == 0


def test_a_measure_that_does_not_exist_is_not_an_error_of_zero():
    targets = {"rate_mean(disparos-SOL)": 10.0, "rate_sd(disparos-SOL)": 2.0}
    silent = {"rate_mean(disparos-SOL)": math.nan, "rate_sd(disparos-SOL)": math.nan}
    # a pool that does not fire must cost more than any pool that fires wrong
    assert relative_error(silent, targets) == 1000.0
    assert relative_error({"rate_mean(disparos-SOL)": 10.0}, targets, undefined=50.0) == 50.0
    assert relative_error({"rate_mean(disparos-SOL)": 500.0, "rate_sd(disparos-SOL)": 90.0}, targets) < 1000.0


def test_the_weights_multiply_the_relative_errors():
    targets = {"a": 10.0, "b": 2.0}
    measures = {"a": 11.0, "b": 1.0}
    assert relative_error(measures, targets, weights={"b": 0.2}) == pytest.approx(0.1 + 0.2 * 0.5)
    assert relative_error(measures, targets, weights={}) == relative_error(measures, targets) == 0.6
    with pytest.raises(KeyError, match="not a target"):
        relative_error(measures, targets, weights={"c": 1.0})
    for bad in (0, -1, math.inf, math.nan):
        with pytest.raises(ValueError, match="positive number"):
            relative_error(measures, targets, weights={"a": bad})


def test_the_convergence_and_the_candidates_near_the_best():
    costs = [1000.0, 0.50, 0.30, 0.32, 0.10, 0.40, 0.12, 0.90]
    trials = [Trial(i, {"axons": 100 + 10 * i, "rate_hz": 50.0 + i}, {"m": 1.0}, c) for i, c in enumerate(costs)]
    found = Calibration(trials[4].params, 0.10, {"m": 1.0}, {"m": 1.0}, None, trials)
    assert found.convergence() == Convergence(4, 3, [1000.0, 0.5, 0.3, 0.3, 0.1, 0.1, 0.1, 0.1])
    assert [t.number for t in found.near(0.05)] == [4, 6]
    assert [t.number for t in found.near(0.0)] == [4]
    assert found.ranges(0.05) == {"axons": (140, 160), "rate_hz": (54.0, 56.0)}
    assert found.ranges(0.25) == {"axons": (120, 160), "rate_hz": (52.0, 56.0)}
    with pytest.raises(ValueError):
        found.near(-0.1)
    with pytest.raises(ValueError):
        Calibration({}, 0, {}, {"m": 1.0}, None, []).convergence()


def test_a_target_of_zero_is_refused():
    with pytest.raises(ValueError, match="other than zero"):
        relative_error({"mean(forca-SOL)": 1.0}, {"mean(forca-SOL)": 0.0})
    with pytest.raises(ValueError, match="at least one target"):
        relative_error({}, {})


def test_rate_targets_writes_the_measures_of_the_sweep():
    assert rate_targets("disparos-SOL", 12, 3) == {"rate_mean(disparos-SOL)": 12.0, "rate_sd(disparos-SOL)": 3.0}
    assert rate_targets("disparos-SOL", 12, from_ms=1000, to_ms=3000.5) == {
        "rate_mean(disparos-SOL,1000,3000.5)": 12.0}
    assert list(rate_targets("disparos-SOL", 12, 3, from_ms=1000, to_ms=3000, max_isi_ms=300)) == [
        "rate_mean(disparos-SOL,1000,3000,300)", "rate_sd(disparos-SOL,1000,3000,300)"]
    with pytest.raises(ValueError, match="both ends"):
        rate_targets("disparos-SOL", 12, from_ms=1000)
    with pytest.raises(ValueError, match="after a window"):
        rate_targets("disparos-SOL", 12, max_isi_ms=300)


# ---------------------------------------------------------------------------- the scenario


def test_the_command_is_written_where_the_engine_reads_it(soleus):
    before = _connectivity(soleus)
    set_descending_command(soleus, axons=250, connectivity=0.4, rate_hz=80, order=2.5)
    row = _tract(soleus)
    assert row["QUANTITY"] == 250
    # 12.5 ms would run as 12 ms, 83.3 spikes/s: the rate goes into a constant signal on the rate,
    # over the whole run, with the mean interval at zero
    assert row["MEAN"] == 0
    assert {k: _signal(soleus)[k] for k in ("CD_SIGNAL", "MOD_TYPE", "TINI", "TFIN", "AMP")} == {
        "CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0, "TFIN": soleus.duration_ms, "AMP": 80}
    assert row["DISTRIBUTION"] == "Gm"
    # the order of a gamma tract is in the settings of the original engine, not in the STD column
    assert soleus.data["legacy"]["settings"]["tractStd"] == {"DT:CM_ext": 2.5}
    after = _connectivity(soleus)
    motoneurons = {k for k in after if k[1].startswith("TR CM_ext-MN ")}
    assert {k[0] for k in motoneurons} == {"SOL", "MG", "LG"} and len(motoneurons) == 9
    assert all(after[k] == 40.0 for k in motoneurons)
    # the synapses on the interneurons are not the probability the calibration searches
    assert all(after[k] == before[k] for k in after if k not in motoneurons)
    # and the other tracts are left alone
    assert _tract(soleus, "RBE_ext") == _tract(Scenario.load(SOLEUS), "RBE_ext")
    assert _connectivity(soleus, "RBE_ext") == _connectivity(Scenario.load(SOLEUS), "RBE_ext")


def test_a_rate_of_a_whole_interval_stays_in_the_mean_interval(soleus):
    set_descending_command(soleus, rate_hz=125)
    assert _tract(soleus)["MEAN"] == 8 and isinstance(_tract(soleus)["MEAN"], int)
    assert _signal(soleus)["CD_SIGNAL"] == "none"
    # once the rate is in a constant signal, it stays there
    set_descending_command(soleus, rate_hz=80.5)
    set_descending_command(soleus, rate_hz=125)
    assert (_tract(soleus)["MEAN"], _signal(soleus)["CD_SIGNAL"], _signal(soleus)["AMP"]) == (0, "constant", 125)


def test_a_rate_the_engine_cannot_run_without_a_signal_is_refused(soleus):
    commands = soleus.data["legacy"]["tables"]["DESCENDING_COMMANDS"]
    cd = commands["columns"].index("CD_NEURON_TYPE")
    commands["rows"] = [r for r in commands["rows"] if r[cd] != "CM_ext"]
    with pytest.raises(ValueError, match="would run at 83.33"):
        set_descending_command(soleus, rate_hz=80)
    set_descending_command(soleus, rate_hz=100)
    assert _tract(soleus)["MEAN"] == 10


def test_the_rate_goes_into_the_constant_signal_of_a_tract_that_has_one():
    # the engine adds the mean interval to the signal: 80/s written as an interval on top of the
    # 140/s of this scenario would be 220/s
    scenario = Scenario.load(REPO / "scenarios" / "projectfr-force-variability.json")
    signal = lambda s: s.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")[0]
    assert (signal(scenario)["CD_SIGNAL"], signal(scenario)["AMP"], _tract(scenario)["MEAN"]) == ("constant", 140.0, 0)
    window = (signal(scenario)["TINI"], signal(scenario)["TFIN"])
    set_descending_command(scenario, rate_hz=80)
    assert signal(scenario)["AMP"] == 80 and _tract(scenario)["MEAN"] == 0
    assert (signal(scenario)["TINI"], signal(scenario)["TFIN"]) == window
    # on the interval instead of on the rate, the signal carries the interval
    scenario.table("DESCENDING_COMMANDS").set({"MOD_TYPE": "ISI"}, CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")
    set_descending_command(scenario, rate_hz=80)
    assert signal(scenario)["AMP"] == pytest.approx(12.5) and _tract(scenario)["MEAN"] == 0


def test_a_rate_that_follows_a_signal_cannot_be_set():
    series = Scenario.load(REPO / "scenarios" / "aidp-force-task-s1.json")
    with pytest.raises(ValueError, match="follows a signal over time"):
        set_descending_command(series, rate_hz=80)
    # the rest of the command can still be written
    set_descending_command(series, axons=300, order=3)
    assert _tract(series)["QUANTITY"] == 300


def test_what_is_not_given_stays_and_the_pools_can_be_chosen(soleus):
    original = _tract(soleus)
    set_descending_command(soleus, connectivity=0.6, nuclei=["SOL"])
    assert _tract(soleus) == original and "settings" not in soleus.data["legacy"]
    after = _connectivity(soleus)
    assert {k[0]: v for k, v in after.items() if "-MN " in k[1]} == {"SOL": 60.0, "MG": 30, "LG": 30}


def test_a_tract_that_is_not_there_or_not_active_is_refused(soleus):
    with pytest.raises(KeyError, match="CM_ext"):
        set_descending_command(soleus, "CM_extensor", axons=10)
    with pytest.raises(ValueError, match="not active"):
        set_descending_command(soleus, "CM_flex", axons=10)
    with pytest.raises(KeyError, match="no synapse on the motoneurons"):
        set_descending_command(soleus, connectivity=0.5, nuclei=["TA"])
    for bad in ({"axons": 0}, {"rate_hz": 0}, {"order": 0}, {"connectivity": 1.5}):
        with pytest.raises(ValueError):
            set_descending_command(soleus, **bad)


# ---------------------------------------------------------------------------- the search


def _stand_in(targets):
    """A pool whose rate grows with the drive it gets and whose spread falls with the order."""

    def simulate(scenario):
        row = _tract(scenario)
        probability = _connectivity(scenario)[("SOL", "TR CM_ext-MN S")] / 100
        order = scenario.data["legacy"].get("settings", {}).get("tractStd", {}).get("DT:CM_ext", 1.0)
        drive = row["QUANTITY"] * probability * _rate(scenario)             # spikes/s reaching a motoneuron
        if drive < 500:
            return {name: math.nan for name in targets}                    # below it, nobody fires
        mean, sd = 4 + drive / 1500, 6 / math.sqrt(order)
        return {name: mean if name.startswith("rate_mean") else sd for name in targets}

    return simulate


def test_the_search_finds_the_command_and_leaves_the_scenario_alone(soleus):
    pytest.importorskip("optuna")
    targets = rate_targets("disparos-SOL", 12.0, 3.0, from_ms=1000, to_ms=3000)
    untouched = soleus.to_json()
    seen = []
    found = calibrate(soleus, targets, space={**DEFAULT_SPACE, "order": (1.0, 9.0)}, n_trials=60,
                      simulate=_stand_in(targets), progress=seen.append)

    assert soleus.to_json() == untouched
    assert len(found.trials) == 60 and seen == found.trials
    assert found.cost == min(t.cost for t in found.trials) < 0.15
    assert set(found.params) == {"axons", "connectivity", "rate_hz", "order"}
    assert isinstance(found.params["axons"], int) and 100 <= found.params["axons"] <= 1000
    assert found.measures["rate_mean(disparos-SOL,1000,3000)"] == pytest.approx(12.0, rel=0.15)
    # the scenario returned is the one of the best trial: simulating it gives its measures again
    assert _stand_in(targets)(found.scenario) == pytest.approx(found.measures)
    assert _tract(found.scenario)["QUANTITY"] == found.params["axons"]
    assert found.scenario.data["legacy"]["settings"]["tractStd"]["DT:CM_ext"] == found.params["order"]
    # a silent pool is in the trials with the cost of what does not exist, never as the best one
    assert all(t.cost == 1000.0 for t in found.trials if math.isnan(next(iter(t.measures.values()))))


def test_the_same_call_tries_the_same_candidates(soleus):
    pytest.importorskip("optuna")
    targets = rate_targets("disparos-SOL", 12.0, 3.0)
    a = calibrate(soleus, targets, n_trials=12, simulate=_stand_in(targets))
    b = calibrate(soleus, targets, n_trials=12, simulate=_stand_in(targets))
    c = calibrate(soleus, targets, n_trials=12, simulate=_stand_in(targets), sampler_seed=7)
    assert [t.params for t in a.trials] == [t.params for t in b.trials]
    assert [t.params for t in a.trials] != [t.params for t in c.trials]
    # without the order in the space, the tract keeps the process the scenario gives it
    assert set(a.params) == {"axons", "connectivity", "rate_hz"}
    assert _tract(a.scenario)["DISTRIBUTION"] == _tract(soleus)["DISTRIBUTION"]


def test_the_weights_reach_the_search_and_the_result_says_how_it_went(soleus):
    pytest.importorskip("optuna")
    targets = rate_targets("disparos-SOL", 12.0, 3.0, from_ms=1000, to_ms=3000)
    sd = "rate_sd(disparos-SOL,1000,3000)"
    found = calibrate(soleus, targets, weights={sd: 0.25}, n_trials=20, simulate=_stand_in(targets),
                      duration_ms=3000)
    assert found.weights == {sd: 0.25}
    assert all(t.cost == pytest.approx(relative_error(t.measures, targets, weights={sd: 0.25})) for t in found.trials)
    run = found.convergence()
    assert found.trials[len(found.trials) - 1 - run.trials_since].cost == found.cost == run.running_best[-1]
    assert found.near(0.0)[0].cost == found.cost
    # each candidate ran for duration_ms, and the scenario returned keeps the duration given
    assert found.scenario.duration_ms == soleus.duration_ms
    with pytest.raises(KeyError, match="not a target"):
        calibrate(soleus, targets, weights={"mean(forca-SOL)": 1.0}, simulate=lambda s: {})


def test_a_bad_space_or_target_is_refused_before_any_simulation(soleus):
    pytest.importorskip("optuna")
    targets = rate_targets("disparos-SOL", 12.0)

    def never(_):
        raise AssertionError("nothing should be simulated")

    for space in ({"gain": (1, 2)}, {"rate_hz": (50, 10)}, {"rate_hz": (0, 10)}, {"connectivity": (0, 2)},
                  {"axons": (0, 10)}, {}):
        with pytest.raises((KeyError, ValueError)):
            calibrate(soleus, targets, space=space, simulate=never)
    with pytest.raises(ValueError, match="other than zero"):
        calibrate(soleus, {"mean(forca-SOL)": 0}, simulate=never)
    with pytest.raises(ValueError, match="not active"):
        calibrate(soleus, targets, tract="CM_flex", simulate=never)
    with pytest.raises(ValueError, match="at least one trial"):
        calibrate(soleus, targets, n_trials=0, simulate=never)


# ---------------------------------------------------------------------------- several tracts and the modulation


class _Trial:
    """A trial of the stand-in for Optuna: fixed fractions of each range, and a record of what was asked."""

    FRACTIONS = (0.5, 0.25, 0.75, 0.1, 0.9)

    def __init__(self, number, calls):
        self.number, self.calls, self.asked = number, calls, 0

    def _fraction(self):
        self.asked += 1
        return self.FRACTIONS[(self.number + self.asked - 1) % len(self.FRACTIONS)]

    def suggest_int(self, name, low, high):
        self.calls.append((self.number, name, "int", low, high))
        return int(round(low + self._fraction() * (high - low)))

    def suggest_float(self, name, low, high):
        self.calls.append((self.number, name, "float", low, high))
        return low + self._fraction() * (high - low)


@pytest.fixture()
def stand_in_optuna(monkeypatch):
    """Optuna replaced by a sampler of fixed fractions, so that these tests run without it; returns
    the record of every suggestion asked, as (trial, name, kind, lowest, highest)."""
    calls = []

    class Study:
        def optimize(self, objective, n_trials):
            for number in range(n_trials):
                objective(_Trial(number, calls))

    module = types.ModuleType("optuna")
    module.create_study = lambda direction, sampler: Study()
    module.samplers = types.SimpleNamespace(TPESampler=lambda seed: None)
    module.logging = types.SimpleNamespace(set_verbosity=lambda level: None, WARNING=30)
    monkeypatch.setitem(sys.modules, "optuna", module)
    return calls


def test_a_call_of_one_tract_without_a_modulation_searches_as_before(soleus, stand_in_optuna):
    """The sampler is asked the same names, ranges and kinds, in the same order, as before #153, and
    each candidate is the scenario that set_descending_command writes from them: with the same
    sampler, the same call tries the same candidates and returns the same command."""
    targets = rate_targets("disparos-SOL", 12.0, 3.0)
    seen = []

    def simulate(scenario):
        seen.append(scenario.to_json())
        return {name: 10.0 for name in targets}

    found = calibrate(soleus, targets, space={**DEFAULT_SPACE, "order": (1.0, 9.0)}, n_trials=3, simulate=simulate)
    assert [call[1:] for call in stand_in_optuna if call[0] == 0] == [
        ("axons", "int", 100, 1000), ("connectivity", "float", 0.0, 1.0), ("rate_hz", "float", 10.0, 250.0),
        ("order", "float", 1.0, 9.0)]
    assert len(stand_in_optuna) == 12 and len(seen) == 3
    for trial, written in zip(found.trials, seen):
        assert written == set_descending_command(soleus.copy(), "CM_ext", **trial.params).to_json()
    assert found.scenario.to_json() == set_descending_command(soleus.copy(), "CM_ext", **found.params).to_json()
    assert set(found.params) == {"axons", "connectivity", "rate_hz", "order"}


def test_several_tracts_take_one_value_for_all_or_one_each(stand_in_optuna):
    full = Scenario.load(FULL)
    seen = []

    def simulate(scenario):
        seen.append(scenario)
        return {"mean(forca-SOL)": 1.0}

    found = calibrate(full, {"mean(forca-SOL)": 2.0}, tract=["CM_ext", "CM_flex"], n_trials=2, simulate=simulate,
                      space={"rate_hz": (100.0, 100.0), "CM_flex.axons": (100, 300), "CM_ext.connectivity": (0.2, 0.2)},
                      nuclei={"CM_ext": ["SOL"]})
    assert set(found.params) == {"rate_hz", "CM_flex.axons", "CM_ext.connectivity"}
    before = _connectivity(full, "CM_ext")
    for trial, scenario in zip(found.trials, seen):
        assert _rate(scenario, "CM_ext") == _rate(scenario, "CM_flex") == 100.0
        assert _tract(scenario, "CM_flex")["QUANTITY"] == trial.params["CM_flex.axons"]
        assert _tract(scenario, "CM_ext")["QUANTITY"] == _tract(full, "CM_ext")["QUANTITY"]
        after = _connectivity(scenario, "CM_ext")
        assert {k: v for k, v in after.items() if k[0] == "SOL"} == {k: 20.0 for k in before if k[0] == "SOL"}
        assert {k: v for k, v in after.items() if k[0] != "SOL"} == {k: v for k, v in before.items() if k[0] != "SOL"}
        assert _connectivity(scenario, "CM_flex") == _connectivity(full, "CM_flex")
    assert [call[1] for call in stand_in_optuna if call[0] == 0] == ["rate_hz", "CM_flex.axons", "CM_ext.connectivity"]
    assert [call[2] for call in stand_in_optuna if call[0] == 0] == ["float", "int", "float"]


def test_a_space_of_several_tracts_is_checked_before_any_simulation(soleus, stand_in_optuna):
    full = Scenario.load(FULL)
    target = {"mean(forca-SOL)": 2.0}

    def never(_):
        raise AssertionError("nothing should be simulated")

    with pytest.raises(ValueError, match="every tract and for one"):
        calibrate(full, target, tract=["CM_ext", "CM_flex"], space={"rate_hz": (10, 20), "CM_ext.rate_hz": (10, 20)},
                  simulate=never)
    with pytest.raises(KeyError, match="not searched"):
        calibrate(full, target, tract=["CM_ext"], space={"CM_flex.rate_hz": (10, 20)}, simulate=never)
    with pytest.raises(KeyError, match="not searched"):
        calibrate(full, target, tract=["CM_ext"], nuclei={"CM_flex": ["SOL"]}, simulate=never)
    with pytest.raises(ValueError, match="nothing to share"):
        calibrate(soleus, target, space={"rate_hz": (80, 90), "shared": (0, 1)}, simulate=never)
    with pytest.raises(ValueError, match="goes from 0 to 1"):
        calibrate(full, target, tract=["CM_ext", "CM_flex"], space={"shared": (0, 2)}, simulate=never)
    with pytest.raises(ValueError, match="starts too low"):
        calibrate(soleus, target, space={"slow": (-0.1, 0.1)}, simulate=never)
    with pytest.raises(ValueError, match="named twice"):
        calibrate(full, target, tract=["CM_ext", "CM_ext"], simulate=never)


def test_each_seed_runs_with_a_modulation_of_its_own(soleus, stand_in_optuna):
    pytest.importorskip("scipy")
    seen = []

    def simulate(scenario):
        seen.append(scenario)
        return {"mean(forca-SOL)": 1.0 + scenario.seed}

    found = calibrate(soleus, {"mean(forca-SOL)": 2.0}, n_trials=2, seeds=[1, 2], simulate=simulate, duration_ms=3000,
                      space={"rate_hz": (80.0, 80.0), "slow": (0.0, 0.04), "beta": (0.05, 0.05)})
    assert [scenario.seed for scenario in seen] == [1, 2, 1, 2]
    assert found.trials[0].measures == {"mean(forca-SOL)": 2.5}  # the mean of the two seeds
    for i, scenario in enumerate(seen):
        params = found.trials[i // 2].params
        base = soleus.copy()
        base.duration_ms = 3000
        expected = set_common_modulation(set_descending_command(base, rate_hz=80.0), slow=params["slow"], beta=0.05,
                                         seed=scenario.seed)
        assert scenario.settings["tractSeries"] == expected.settings["tractSeries"]
        assert scenario.duration_ms == 3000
    assert seen[0].settings["tractSeries"] != seen[1].settings["tractSeries"]
    # the scenario returned has the modulation of its own seed, over its own duration
    series = found.scenario.settings["tractSeries"]["DT:CM_ext"]
    assert series[-1][0] == soleus.duration_ms and found.scenario.duration_ms == soleus.duration_ms
    assert set(found.params) == {"rate_hz", "slow", "beta"}


def _example(name):
    spec = importlib.util.spec_from_file_location(name, REPO / "python" / "examples" / f"{name}.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def test_the_common_modulation_is_that_of_the_grid_of_section_26_3():
    """The series of a run of 32 s is, point for point, the one the grid of section 26.3 ran
    (``corticomuscular_coherence.py``): the same noise from the same seeds, the same filters."""
    np = pytest.importorskip("numpy")
    pytest.importorskip("scipy")
    example = _example("corticomuscular_coherence")
    for seed, (rate, d, b, order) in ((1, (141.6, 0.01, 0.025, 4.0)), (3, (136.0, 0.02, 0.1, 1.0))):
        theirs = example.scenario(rate, d, b, order, seed, example.RUN_MS)
        ours = Scenario.load(TA_TRAPEZOID)
        ours.duration_ms = example.RUN_MS
        ours.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0,
                                               "TFIN": example.RUN_MS, "AMP": rate},
                                              CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_flex")
        set_descending_command(ours, "CM_flex", order=order)
        set_common_modulation(ours, "CM_flex", slow=d, beta=b, seed=seed)
        a = np.array(theirs.settings["tractSeries"]["DT:CM_flex"])
        c = np.array(ours.settings["tractSeries"]["DT:CM_flex"])
        assert a.shape == c.shape == (16001, 2)
        assert np.array_equal(a, c)
        assert _signal(ours, "CM_flex") == _signal(theirs, "CM_flex")
        assert _tract(ours, "CM_flex")["MEAN"] == 0
        assert ours.settings["tractStd"]["DT:CM_flex"] == order


def test_several_tracts_share_the_fraction_of_the_modulation_given():
    np = pytest.importorskip("numpy")
    pytest.importorskip("scipy")
    full = Scenario.load(FULL)
    full.duration_ms = 32000
    rates = {name: _rate(full, name) for name in ("CM_ext", "CM_flex")}

    def parts(shared):
        s = set_common_modulation(full.copy(), ["CM_ext", "CM_flex"], slow=0.02, shared=shared, seed=4)
        return [np.array(s.settings["tractSeries"][f"DT:{name}"])[:, 1] / rates[name] - 1 for name in rates]

    same = parts(1.0)
    assert np.allclose(same[0], same[1], atol=1e-3)
    assert np.std(same[0]) == pytest.approx(0.02, rel=0.01)
    half = parts(0.5)
    assert np.corrcoef(*half)[0, 1] == pytest.approx(0.5, abs=0.15)
    assert np.std(half[1]) == pytest.approx(0.02, rel=0.01)
    apart = parts(0.0)
    assert abs(np.corrcoef(*apart)[0, 1]) < 0.15
    # the first tract with shared = 1 follows the common signal, and the seed decides it
    other = set_common_modulation(full.copy(), ["CM_ext", "CM_flex"], slow=0.02, seed=5)
    assert not np.allclose(np.array(other.settings["tractSeries"]["DT:CM_ext"])[:, 1] / rates["CM_ext"] - 1, same[0])


def test_a_modulation_that_cannot_be_written_is_refused(soleus):
    pytest.importorskip("scipy")
    with pytest.raises(ValueError, match="zero or more"):
        set_common_modulation(soleus.copy(), slow=-0.01)
    with pytest.raises(ValueError, match="nothing to share"):
        set_common_modulation(soleus.copy(), shared=0.5)
    with pytest.raises(ValueError, match="follows a signal over time"):
        set_common_modulation(Scenario.load(TA_TRAPEZOID), "CM_flex", slow=0.01)
    with pytest.raises(KeyError, match="no descending tract"):
        set_common_modulation(soleus.copy(), "CM_nada", slow=0.01)
