"""The calibration of a descending command: the cost, the edits of the scenario and the search.

The search runs here on a stand-in for the simulator, a formula from the command to the measures,
so that these tests need no engine; ``test_engine.py`` runs a short one on the engine itself.
"""

import copy
import math
import sys
from pathlib import Path

import numpy as np
import pytest

from pyremoto import Scenario, calibrate, common_modulation, rate_targets, relative_error, set_descending_command
from pyremoto.calibrate import DEFAULT_SPACE

REPO = Path(__file__).resolve().parents[2]
SOLEUS = REPO / "scenarios" / "legacy-soleus-contraction.json"
CONSTANT = REPO / "scenarios" / "legacy-force-variability.json"

#: The slow and the beta signal of seed 1 over 32 s, at 0, 10 and 32 s.
SLOW_1 = [-0.51371981, 0.99625335, -0.91275823]
BETA_1 = [-0.86371472, -0.98804903, 0.58519983]


@pytest.fixture()
def soleus():
    return Scenario.load(SOLEUS)


def _tract(scenario, name="CM_ext"):
    return scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=name)[0]


def _signal(scenario, name="CM_ext"):
    return scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=name)[0]


def _running_rate(scenario, name="CM_ext"):
    """The rate of the tract as the engine reads it: ``MEAN`` as an integer, plus the constant signal."""
    interval, signal = int(_tract(scenario, name)["MEAN"]), _signal(scenario, name)
    rate = 1000.0 / interval if interval else 0.0
    return rate + signal["AMP"] if signal["CD_SIGNAL"] == "constant" else rate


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


def test_a_target_of_zero_is_refused():
    with pytest.raises(ValueError, match="other than zero"):
        relative_error({"mean(forca-SOL)": 1.0}, {"mean(forca-SOL)": 0.0})
    with pytest.raises(ValueError, match="at least one target"):
        relative_error({}, {})


def test_a_target_has_the_weight_it_is_given_and_one_without_it():
    targets = {"mean(forca-SOL)": 100.0, "cv(forca-SOL)": 0.02, "units(disparos-SOL)": 50.0}
    measures = {"mean(forca-SOL)": 110.0, "cv(forca-SOL)": 0.03, "units(disparos-SOL)": 40.0}
    plain = relative_error(measures, targets)
    assert plain == pytest.approx(0.1 + 0.5 + 0.2)
    assert relative_error(measures, targets, weights={}) == plain
    assert relative_error(measures, targets, weights=dict.fromkeys(targets, 1)) == plain     # to the bit
    assert relative_error(measures, targets, weights={"cv(forca-SOL)": 3}) == pytest.approx(0.1 + 1.5 + 0.2)
    # a target of weight zero is measured and does not count, not even when it does not exist
    assert relative_error({**measures, "cv(forca-SOL)": math.nan}, targets, weights={"cv(forca-SOL)": 0}) \
        == pytest.approx(0.3)
    with pytest.raises(KeyError, match="not a target"):
        relative_error(measures, targets, weights={"sd(forca-SOL)": 2})
    for bad in (-1, math.nan, math.inf):
        with pytest.raises(ValueError, match="zero or more"):
            relative_error(measures, targets, weights={"cv(forca-SOL)": bad})
    with pytest.raises(ValueError, match="nothing to search"):
        relative_error(measures, targets, weights=dict.fromkeys(targets, 0))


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
    set_descending_command(soleus, axons=250, connectivity=0.4, rate_hz=50, order=2.5)
    row = _tract(soleus)
    assert row["QUANTITY"] == 250
    assert row["MEAN"] == 20 and _signal(soleus)["CD_SIGNAL"] == "none"     # the mean interval, ms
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


def test_the_rate_that_is_written_is_the_rate_that_runs(soleus):
    # the engine reads MEAN as a whole number of ms: 12.5 runs as 12, 83.3 spikes/s in place of 80,
    # and 1000 / 141.6 = 7.06 as 7, with every rate from 125 to 142.9 (issue #153)
    for rate in (80, 141.6, 143.3, 150, 7.3, 250.1):
        scenario = set_descending_command(soleus.copy(), rate_hz=rate)
        assert _running_rate(scenario) == pytest.approx(rate, rel=1e-12), rate
        assert _tract(scenario)["MEAN"] == 0
        signal = _signal(scenario)
        assert (signal["CD_SIGNAL"], signal["MOD_TYPE"], signal["TINI"]) == ("constant", "rate", 0)
        assert signal["TFIN"] > 1e8                    # a mean interval has no end, whatever the run lasts
    # a rate whose interval is a whole number of ms stays there, as before
    for interval in (1, 3, 4, 7, 20, 49):
        scenario = set_descending_command(soleus.copy(), rate_hz=1000 / interval)
        assert _tract(scenario)["MEAN"] == interval and _signal(scenario) == _signal(soleus)
    # and a second command takes the place of the first
    twice = set_descending_command(set_descending_command(soleus.copy(), rate_hz=80), rate_hz=50)
    assert _running_rate(twice) == 50


def test_a_rate_that_cannot_run_is_refused_with_the_nearest_that_can(soleus):
    rows = soleus.data["legacy"]["tables"]["DESCENDING_COMMANDS"]["rows"]
    rows[:] = [r for r in rows if "CM_ext" not in r]
    with pytest.raises(ValueError, match="76.9231 and 83.3333/s"):
        set_descending_command(soleus, rate_hz=80)
    set_descending_command(soleus, rate_hz=50)
    assert _tract(soleus)["MEAN"] == 20


def test_the_rate_goes_into_the_constant_signal_of_a_tract_that_has_one():
    # the engine adds the mean interval to the signal: 80/s written as an interval on top of the
    # 140/s of this scenario would be 220/s
    scenario = Scenario.load(CONSTANT)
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
    series = Scenario.load(REPO / "scenarios" / "legacy-force-task-demyelinated.json")
    with pytest.raises(ValueError, match="follows a signal over time"):
        set_descending_command(series, rate_hz=80)
    # the rest of the command can still be written
    set_descending_command(series, axons=300, order=3)
    assert _tract(series)["QUANTITY"] == 300


def test_what_is_not_given_stays_and_the_pools_can_be_chosen(soleus):
    original, settings = _tract(soleus), copy.deepcopy(soleus.data["legacy"].get("settings"))
    set_descending_command(soleus, connectivity=0.6, nuclei=["SOL"])
    assert _tract(soleus) == original and soleus.data["legacy"].get("settings") == settings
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


# ---------------------------------------------------------------------------- the common modulation


def test_the_two_signals_of_the_modulation_are_noise_in_their_bands():
    pytest.importorskip("scipy")
    times, slow, beta = common_modulation(1, 32000)
    assert times[0] == 0 and times[-1] == 32000 and set(np.diff(times)) == {2.0}
    frequencies = np.fft.rfftfreq(times.size, 0.002)
    for signal, low, high in ((slow, 0, 5), (beta, 15, 30)):
        assert signal.mean() == pytest.approx(0, abs=1e-12) and signal.std() == pytest.approx(1)
        power = np.abs(np.fft.rfft(signal)) ** 2
        assert power[(frequencies >= low) & (frequencies <= high)].sum() > 0.9 * power.sum()
    # the signals of the seed 1 over 32 s, those of the runs of section 26.3 of MODEL-NOTES.md
    assert slow[[0, 5000, 16000]] == pytest.approx(SLOW_1, abs=1e-6)
    assert beta[[0, 5000, 16000]] == pytest.approx(BETA_1, abs=1e-6)
    again, other = common_modulation(1, 32000), common_modulation(2, 32000)
    assert np.array_equal(again[1], slow) and not np.allclose(other[1], slow)
    with pytest.raises(ValueError, match="do not hold"):
        common_modulation(1, 1000, step_ms=20)


def test_a_modulated_command_is_the_rate_with_the_two_signals_on_it(soleus):
    pytest.importorskip("scipy")
    soleus.duration_ms = 4000
    soleus.seed = 3
    set_descending_command(soleus, rate_hz=141.6, slow_depth=0.01, beta_depth=0.025)
    times, slow, beta = common_modulation(3, 4000)
    series = np.array(soleus.settings["tractSeries"]["DT:CM_ext"])
    assert np.array_equal(series[:, 0], times)
    assert series[:, 1] == pytest.approx(141.6 * (1 + 0.01 * slow + 0.025 * beta), abs=1e-4)
    assert _tract(soleus)["MEAN"] == 0
    signal = _signal(soleus)
    assert (signal["CD_SIGNAL"], signal["MOD_TYPE"], signal["TINI"], signal["TFIN"]) == ("series", "rate", 0, 4000)

    # without a rate, the one the tract runs at: MEAN 3 is 333.3 spikes/s here
    plain = Scenario.load(SOLEUS)
    set_descending_command(plain, slow_depth=0)
    assert {v for _, v in plain.settings["tractSeries"]["DT:CM_ext"]} == {333.3333}
    constant = set_descending_command(Scenario.load(CONSTANT), beta_depth=0)
    assert {v for _, v in constant.settings["tractSeries"]["DT:CM_ext"]} == {140.0}
    for bad in (-0.1, math.nan):
        with pytest.raises(ValueError, match="fraction of the rate"):
            set_descending_command(plain, rate_hz=80, slow_depth=bad)
    with pytest.raises(ValueError, match="follows a signal over time"):
        set_descending_command(plain, slow_depth=0.1)


# ---------------------------------------------------------------------------- the search


def _stand_in(targets):
    """A pool whose rate grows with the drive it gets and whose spread falls with the order."""

    def simulate(scenario):
        row = _tract(scenario)
        probability = _connectivity(scenario)[("SOL", "TR CM_ext-MN S")] / 100
        order = scenario.data["legacy"].get("settings", {}).get("tractStd", {}).get("DT:CM_ext", 1.0)
        drive = row["QUANTITY"] * probability * _running_rate(scenario)   # spikes/s reaching a motoneuron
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


def test_a_call_of_before_searches_as_it_did(soleus):
    """One tract, no modulation and no weights: the search of pyremoto 0.8.0, written out here."""
    optuna = pytest.importorskip("optuna")
    scenario = Scenario.load(CONSTANT)                      # its rate goes into a constant signal
    targets = rate_targets("disparos-SOL", 12.0, 3.0)
    space = {**DEFAULT_SPACE, "order": (1.0, 9.0)}
    found = calibrate(scenario, targets, space=space, n_trials=20, simulate=_stand_in(targets))

    expected = []

    def objective(trial):
        params = {"axons": trial.suggest_int("axons", 100, 1000),
                  **{name: trial.suggest_float(name, *space[name]) for name in ("connectivity", "rate_hz", "order")}}
        candidate = scenario.copy()
        candidate.table("NEURON_TYPE").set({"QUANTITY": params["axons"], "MEAN": 0, "DISTRIBUTION": "Gm"},
                                           CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")
        candidate.table("DESCENDING_COMMANDS").set({"AMP": params["rate_hz"]}, CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")
        candidate.settings.setdefault("tractStd", {})["DT:CM_ext"] = params["order"]
        for row in candidate.table("CONDUCTANCE_TYPE").rows(CD_NUCLEUS_PRE="DT"):
            if row["CD_CONDUCTANCE_TYPE"].startswith("TR CM_ext-MN "):
                candidate.table("CONDUCTANCE_TYPE").set(
                    {"CONNECTIVITY": 100.0 * params["connectivity"]}, CD_NUCLEUS_PRE="DT",
                    CD_CONDUCTANCE_TYPE=row["CD_CONDUCTANCE_TYPE"], CD_NUCLEUS=row["CD_NUCLEUS"])
        measures = _stand_in(targets)(candidate)
        cost = 0.0
        for name, target in targets.items():
            if math.isnan(measures[name]):
                cost = 1000.0
                break
            cost += abs(target - measures[name]) / abs(target)
        expected.append((params, cost, candidate.to_json()))
        return cost

    study = optuna.create_study(direction="minimize", sampler=optuna.samplers.TPESampler(seed=42))
    study.optimize(objective, n_trials=20)
    assert [(t.params, t.cost) for t in found.trials] == [(p, c) for p, c, _ in expected]
    assert found.scenario.to_json() == min(expected, key=lambda e: e[1])[2]
    assert found.weights == dict.fromkeys(targets, 1.0)


def test_the_result_says_when_the_cost_stopped_falling_and_what_came_near(soleus):
    pytest.importorskip("optuna")
    target = "mean(forca-SOL)"
    found = calibrate(soleus, {target: 180.0}, space={"rate_hz": (10, 250), "axons": (100, 1000)}, n_trials=30,
                      simulate=lambda s: {target: _running_rate(s)})         # the axons change nothing
    costs = [t.cost for t in found.trials]
    assert found.best_so_far == [min(costs[:i + 1]) for i in range(30)]
    assert found.last_drop == costs.index(min(costs))
    assert found.best_so_far[found.last_drop] == found.cost and found.best_so_far[found.last_drop - 1] > found.cost
    near = found.near(0.2)
    assert near[0].cost == found.cost and [t.cost for t in near] == sorted(c for c in costs if c <= found.cost + 0.2)
    assert [t.params for t in found.near(0)] == [found.params]
    spread = found.spread(0.1)
    assert spread["rate_hz"][0] <= found.params["rate_hz"] <= spread["rate_hz"][1]
    # the target determines the rate and not the number of axons, and the spread says so
    width = {name: (spread[name][1] - spread[name][0]) / (high - low) for name, (low, high) in found.space.items()}
    assert width["rate_hz"] < 0.2 and width["axons"] > 2 * width["rate_hz"]
    assert found.candidate().to_json() == found.scenario.to_json()
    assert _running_rate(found.candidate(near[-1])) == pytest.approx(near[-1].params["rate_hz"])
    with pytest.raises(ValueError, match="zero or more"):
        found.near(-1)


def test_the_weights_move_the_best_candidate(soleus):
    pytest.importorskip("optuna")
    targets = {"mean(forca-SOL)": 100.0, "mean(forca-MG)": 200.0}      # one rate cannot give both
    simulate = lambda s: dict.fromkeys(targets, _running_rate(s))
    options = dict(space={"rate_hz": (50, 250)}, n_trials=40, simulate=simulate)
    low = calibrate(soleus, targets, weights={"mean(forca-SOL)": 10}, **options)
    high = calibrate(soleus, targets, weights={"mean(forca-MG)": 10}, **options)
    assert low.params["rate_hz"] == pytest.approx(100, rel=0.1)
    assert high.params["rate_hz"] == pytest.approx(200, rel=0.1)
    assert low.weights == {"mean(forca-SOL)": 10.0, "mean(forca-MG)": 1.0}


def _two_tracts():
    scenario = Scenario.load(SOLEUS)
    scenario.table("NEURON_TYPE").set({"ACTIVE": 1, "MEAN": 10}, CD_NUCLEUS="DT", CD_NEURON_TYPE="RBE_ext")
    return scenario


def test_several_tracts_are_searched_each_with_its_own_values():
    pytest.importorskip("optuna")
    target = "mean(forca-SOL)"
    seen = []

    def simulate(scenario):
        seen.append(scenario)
        return {target: _running_rate(scenario) + 2 * _running_rate(scenario, "RBE_ext")}

    found = calibrate(_two_tracts(), {target: 300.0}, tract=["CM_ext", "RBE_ext"], n_trials=8, simulate=simulate,
                      nuclei={"RBE_ext": ["SOL"]},
                      space={"rate_hz": (50, 150), "RBE_ext.rate_hz": (20, 60), "connectivity": (0.2, 0.9),
                             "CM_ext.axons": (100, 300)})
    assert list(found.params) == ["CM_ext.rate_hz", "RBE_ext.rate_hz", "CM_ext.connectivity", "RBE_ext.connectivity",
                                  "CM_ext.axons"]
    assert found.space["CM_ext.rate_hz"] == (50, 150) and found.space["RBE_ext.rate_hz"] == (20, 60)
    for trial, scenario in zip(found.trials, seen):
        assert _running_rate(scenario) == pytest.approx(trial.params["CM_ext.rate_hz"])
        assert _running_rate(scenario, "RBE_ext") == pytest.approx(trial.params["RBE_ext.rate_hz"])
        assert _tract(scenario)["QUANTITY"] == trial.params["CM_ext.axons"]
        assert _tract(scenario, "RBE_ext")["QUANTITY"] == 100
        before, after = _connectivity(_two_tracts(), "RBE_ext"), _connectivity(scenario, "RBE_ext")
        for key, value in after.items():
            mine = key[0] == "SOL" and key[1].startswith("TR RBE_ext-MN ")
            assert value == (100 * trial.params["RBE_ext.connectivity"] if mine else before[key])
    # without a space, the first three properties of each tract
    plain = calibrate(_two_tracts(), {target: 300.0}, tract=["CM_ext", "RBE_ext"], n_trials=1, simulate=simulate)
    assert list(plain.params) == [f"{t}.{p}" for p in DEFAULT_SPACE for t in ("CM_ext", "RBE_ext")]


def test_the_modulation_is_common_to_the_tracts_and_drawn_from_each_seed(monkeypatch):
    pytest.importorskip("optuna")
    pytest.importorskip("scipy")
    target = "coherence(disparos-SOL,500,3500,1,5,12)"
    calls = []

    def sweep(scenario, param, values, measures, *, duration_ms, **_):
        calls.append((scenario, values, duration_ms))
        assert param == "seed" and measures == [target]
        return [{target: 0.1 * v} for v in values]

    monkeypatch.setattr(sys.modules["pyremoto.calibrate"], "sweep_local", sweep)     # the name is the function
    found = calibrate(_two_tracts(), {target: 0.15}, tract=["CM_ext", "RBE_ext"], n_trials=2, seeds=[1, 2],
                      duration_ms=3500, space={"slow_depth": (0.0, 0.05), "beta_depth": (0.0, 0.1)})
    assert list(found.params) == ["slow_depth", "beta_depth"]
    assert found.measures[target] == pytest.approx(0.15) and found.cost == pytest.approx(0)
    assert [values for _, values, _ in calls] == [[1], [2], [1], [2]]
    for (scenario, (seed,), duration), trial in zip(calls, [t for t in found.trials for _ in range(2)]):
        assert scenario.seed == seed and duration == 3500 and scenario.duration_ms == 5000
        times, slow, beta = common_modulation(seed, 5000)      # the scenario lasts longer than the run
        shape = 1 + trial.params["slow_depth"] * slow + trial.params["beta_depth"] * beta
        for tract, rate in (("CM_ext", 1000 / 3), ("RBE_ext", 100)):
            series = np.array(scenario.settings["tractSeries"][f"DT:{tract}"])
            assert np.array_equal(series[:, 0], times) and series[:, 1] == pytest.approx(rate * shape, abs=1e-4)
    # the candidates of a seed are those that ran with it, and a longer run gets longer signals
    assert found.candidate(found.trials[1], seed=2).to_json() == calls[3][0].to_json()
    calls.clear()
    longer = calibrate(_two_tracts(), {target: 0.15}, n_trials=1, duration_ms=8000, space={"slow_depth": (0, 0.05)})
    assert calls[0][0].settings["tractSeries"]["DT:CM_ext"][-1][0] == 8000 and longer.scenario.duration_ms == 5000


def test_a_bad_space_or_target_is_refused_before_any_simulation(soleus):
    pytest.importorskip("optuna")
    targets = rate_targets("disparos-SOL", 12.0)

    def never(_):
        raise AssertionError("nothing should be simulated")

    for space in ({"gain": (1, 2)}, {"rate_hz": (50, 10)}, {"rate_hz": (0, 10)}, {"connectivity": (0, 2)},
                  {"axons": (0, 10)}, {}, {"slow_depth": (-0.1, 0.1)}, {"CM_ext.rate_hz": (50, 100)}):
        with pytest.raises((KeyError, ValueError)):
            calibrate(soleus, targets, space=space, simulate=never)
    for space in ({"CM_flex.rate_hz": (50, 100)}, {"CM_ext.slow_depth": (0, 0.1)}, {"CM_ext.gain": (1, 2)}):
        with pytest.raises(KeyError, match="unknown property"):
            calibrate(soleus, targets, tract=["CM_ext"], space=space, simulate=never)
    for tract in ([], ["CM_ext", "CM_ext"]):
        with pytest.raises(ValueError, match="each once"):
            calibrate(soleus, targets, tract=tract, simulate=never)
    with pytest.raises(KeyError, match="not searched"):
        calibrate(soleus, targets, nuclei={"RBE_ext": ["SOL"]}, simulate=never)
    with pytest.raises(KeyError, match="not a target"):
        calibrate(soleus, targets, weights={"mean(forca-SOL)": 1}, simulate=never)
    with pytest.raises(ValueError, match="other than zero"):
        calibrate(soleus, {"mean(forca-SOL)": 0}, simulate=never)
    with pytest.raises(ValueError, match="not active"):
        calibrate(soleus, targets, tract="CM_flex", simulate=never)
    with pytest.raises(ValueError, match="at least one trial"):
        calibrate(soleus, targets, n_trials=0, simulate=never)
