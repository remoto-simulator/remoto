"""The package against the real engine: short runs of a public scenario with ``remoto run`` and
``remoto sweep``.

Skipped when ``remoto-cli.jar`` or Java 25 is not at hand (``REMOTO_JAR``, ``REMOTO_JAVA`` or
``JAVA_HOME``); the CI builds the jar and runs it.
"""

import json
import warnings
from pathlib import Path

import numpy as np
import pytest

from pyremoto import (ExamProtocol, Run, RunFailed, Scenario, Subject, calibrate, cumulative_coherence,
                      discharge_statistics, evoked_response, run_local, set_descending_command, sweep_local,
                      threshold_tracking, to_neo,
                      two_point_conduction, verify_visit, write_nwb)
from pyremoto.execute import _find_jar, _find_java
from pyremoto.output_names import output_group

REPO = Path(__file__).resolve().parents[2]
SOLEUS = REPO / "scenarios" / "legacy-soleus-contraction.json"
H_REFLEX = REPO / "scenarios" / "legacy-h-reflex-m-wave.json"


def _engine():
    try:
        return _find_jar(REPO / "remoto-cli" / "target" / "remoto-cli.jar"), _find_java(None)
    except FileNotFoundError as e:
        pytest.skip(str(e))


@pytest.fixture(scope="module")
def engine():
    return _engine()


@pytest.fixture(scope="module")
def soleus_run(engine, tmp_path_factory):
    jar, java = engine
    scenario = Scenario.load(SOLEUS)
    return run_local(scenario, tmp_path_factory.mktemp("run"), duration_ms=60, jar=jar, java=java)


def test_the_run_reads_back(soleus_run):
    run = soleus_run
    assert run.status == "DONE" and run.duration_ms == 60 and run.seed == Scenario.load(SOLEUS).seed
    mns = run.spikes("disparos-SOL")
    assert len(mns.neurons) == sum(1 for n in run.neurons if n.nucleus == "SOL" and n.category == "MN")
    assert mns.count == sum(n.spikes for n in mns.neurons) > 0
    force = run.series("forca-SOL")
    assert len(force.times_ms) == pytest.approx(60 / run.step_ms + 1, abs=1)


def test_same_seed_same_spikes_whatever_the_threads(engine, soleus_run, tmp_path):
    jar, java = engine
    again = run_local(SOLEUS, tmp_path / "again", duration_ms=60, threads=1, jar=jar, java=java)
    a, b = soleus_run.spikes("disparos-SOL"), again.spikes("disparos-SOL")
    assert all(np.array_equal(x, y) for x, y in zip(a.trains, b.trains))
    np.testing.assert_array_equal(soleus_run.series("forca-SOL").values, again.series("forca-SOL").values)


def test_a_run_the_model_has_no_value_for_says_why(engine, tmp_path):
    # issue #198: the soleus with 80 degrees of pennation has no angle at the length it starts from
    jar, java = engine
    scenario = Scenario.load(REPO / "scenarios" / "legacy-hill-muscle.json")
    table = scenario.data["legacy"]["tables"]["HILL_TYPE_MUSCULOTENDON_PARAMETERS"]
    muscle, angle = table["columns"].index("CD_MUSCLE"), table["columns"].index("PENNATION_ANGLE")
    for row in table["rows"]:
        if row[muscle] == "SOL":
            row[angle] = 80
    with pytest.raises(RunFailed, match="exited with 4") as failure:
        run_local(scenario, tmp_path / "stopped", duration_ms=20, jar=jar, java=java)
    assert "the Hill muscle SOL has no pennation angle at 0 ms" in str(failure.value)
    manifest = json.loads((tmp_path / "stopped" / "manifest.json").read_text(encoding="utf-8"))
    assert manifest["status"] == "FAILED"


def test_a_sweep_keeps_the_runs_the_model_did_not_stop(engine):
    # issue #198: 80 degrees of pennation stop the soleus, 28.3 do not
    jar, java = engine
    angle = "HILL_TYPE_MUSCULOTENDON_PARAMETERS:CD_MUSCLE=SOL:PENNATION_ANGLE"
    with pytest.warns(RuntimeWarning, match="^1 of 2 simulations stopped") as said:
        rows = sweep_local(REPO / "scenarios" / "legacy-hill-muscle.json", angle, [80, 28.3],
                           {"force": "mean(force-SOL)"}, duration_ms=20, jar=jar, java=java)
    assert "the Hill muscle SOL has no pennation angle at 0 ms" in str(said[0].message)
    assert np.isnan(rows[0]["force"])
    assert rows[1]["force"] > 0


def test_the_original_rule_of_the_calcium_is_warned_about(engine, tmp_path):
    """Issue #226: the warnings of the runner come to who called, and a run without them has none."""
    from pyremoto.execute import _ORIGINAL_CALCIUM

    jar, java = engine
    scenario = Scenario.load(SOLEUS)
    scenario.table("MISCELLANEOUS").set({"VALUE": 0.3}, PROPERTY="gammaCa")
    level = "MISCELLANEOUS:PROPERTY=gammaCa:VALUE"
    with warnings.catch_warnings():
        warnings.simplefilter("error")
        run_local(scenario, tmp_path / "article", duration_ms=20, jar=jar, java=java)
    del scenario.settings["persistentCalcium"]
    with pytest.warns(RuntimeWarning) as said:
        run_local(scenario, tmp_path / "original", duration_ms=20, jar=jar, java=java)
    assert [str(w.message) for w in said] == [_ORIGINAL_CALCIUM], "the client of the server says the same"
    assert said[0].filename == __file__
    with pytest.warns(RuntimeWarning) as said:
        sweep_local(scenario, level, [0, 0.3], {"force": "max(force-SOL)"}, duration_ms=20, jar=jar, java=java)
    assert [str(w.message) for w in said] == [_ORIGINAL_CALCIUM] and said[0].filename == __file__


def test_exports_of_a_real_run(soleus_run, tmp_path):
    pytest.importorskip("neo")
    pynwb = pytest.importorskip("pynwb")
    block = to_neo(soleus_run)
    assert block.annotations["engine_version"] == soleus_run.engine_version
    path = write_nwb(soleus_run, tmp_path / "soleus.nwb")
    assert not pynwb.validate(path=str(path))


def test_a_changed_scenario_changes_the_run(engine, tmp_path):
    jar, java = engine
    scenario = Scenario.load(SOLEUS)
    assert scenario.table("NEURON_TYPE").set({"QUANTITY": 10}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S") == 1
    run = run_local(scenario, tmp_path / "changed", duration_ms=5, jar=jar, java=java)
    assert sum(1 for n in run.neurons if n.nucleus == "SOL" and n.type == "S") == 10
    # the run keeps the scenario that ran, with the change
    assert run.scenario["legacy"]["tables"]["NEURON_TYPE"] == scenario.data["legacy"]["tables"]["NEURON_TYPE"]


def test_a_sweep_gives_the_measures_of_each_run(engine, tmp_path):
    jar, java = engine
    rows = sweep_local(SOLEUS, "seed", [1, 2], {"units": "units(disparos-SOL,100,400)",
                                                "rate": "rate(disparos-SOL,100,400)"},
                       tmp_path / "sweep", duration_ms=400, jar=jar, java=java)
    assert [row["seed"] for row in rows] == [1.0, 2.0] and (tmp_path / "sweep" / "sweep.csv").is_file()
    assert all(3 < row["rate"] < 40 for row in rows)
    assert rows[0] != {**rows[1], "seed": 1.0}          # another seed, another draw
    # the measure is the runner's, and it agrees with the spikes of the same run made on its own
    trains = run_local(SOLEUS, tmp_path / "run", duration_ms=400, seed=1, jar=jar, java=java).spikes(
        "disparos-SOL").trains
    assert rows[0]["units"] == sum(1 for t in trains if np.any((t > 100) & (t <= 400))) > 0


def test_the_english_names_give_what_the_names_of_the_files_give(engine, soleus_run, tmp_path):
    """Issue #199, on what the engine writes: every output of a run and a measure of each kind."""
    for output in soleus_run.outputs():
        assert output.english_name in soleus_run and soleus_run.catalog[output.english_name] is output
    assert len({o.english_name for o in soleus_run.outputs()}) == len(soleus_run.outputs())
    assert np.array_equal(soleus_run["force-SOL"].values, soleus_run.series("forca-SOL").values)
    jar, java = engine
    english = ["mean(force-SOL,10,60)", "count(spikes-SOL)", "p2p(emg-raw-SOL)"]
    files = ["mean(forca-SOL,10,60)", "count(disparos-SOL)", "p2p(emg-bruto-SOL)"]
    row = sweep_local(SOLEUS, "seed", [1], english + files, duration_ms=60, jar=jar, java=java)[0]
    assert list(row) == ["seed", *english, *files]          # each column is named as it was asked for
    assert [row[m] for m in english] == [row[m] for m in files] and row[english[0]] > 0


def test_a_run_without_some_outputs_is_the_complete_run_in_the_others(engine, soleus_run, tmp_path):
    jar, java = engine
    partial = run_local(Scenario.load(SOLEUS), tmp_path / "partial", duration_ms=60, without=("force", "emg", "membrane"),
                        jar=jar, java=java)
    assert partial.without == ("force", "emg", "membrane") and soleus_run.without == ()
    assert partial.scenario_sha256 == soleus_run.scenario_sha256 and partial.engine_version == soleus_run.engine_version
    saved = [o.name for o in soleus_run.outputs() if output_group(o.name) is None]
    assert [o.name for o in partial.outputs()] == saved and len(saved) < len(soleus_run.outputs())
    for name in saved:
        assert partial._text(name) == soleus_run._text(name), name
    with pytest.raises(KeyError, match="made without 'force'"):
        partial.series("force-SOL")


def test_a_sweep_with_seeds_repeats_each_value_and_summarises_it(engine, tmp_path):
    """Three seeds per value: the seed of each run, and the summary is that of its rows."""
    jar, java = engine
    measures = {"force": "mean(forca-SOL)", "spikes": "count(disparos-SOL)"}
    rows = sweep_local(SOLEUS, "durationMs", [60, 80], measures, tmp_path / "sweep", seeds=3, jar=jar, java=java)
    seed = Scenario.load(SOLEUS).seed
    assert [(row["durationMs"], row["seed"]) for row in rows] == [
        (60.0, seed), (60.0, seed + 1), (60.0, seed + 2), (80.0, seed), (80.0, seed + 1), (80.0, seed + 2)]
    assert (tmp_path / "sweep" / "sweep-summary.csv").is_file()
    assert [summary["durationMs"] for summary in rows.summary] == [60.0, 80.0]
    for summary in rows.summary:
        forces = [row["force"] for row in rows if row["durationMs"] == summary["durationMs"]]
        force = summary["force"]
        assert force["n"] == 3 and summary["spikes"]["n"] == 3
        # sweep.csv has six significant digits, the summary is computed before they are cut
        assert force["mean"] == pytest.approx(np.mean(forces), rel=1e-5)
        assert force["sd"] == pytest.approx(np.std(forces, ddof=1), rel=1e-3) and force["sd"] > 0
        assert force["se"] == pytest.approx(force["sd"] / np.sqrt(3), rel=1e-5)
        # Student's t at 0.975 with 2 degrees of freedom is 4.30265
        assert force["ci95_high"] - force["mean"] == pytest.approx(4.30265 * force["se"], rel=1e-4)
        assert force["mean"] - force["ci95_low"] == pytest.approx(4.30265 * force["se"], rel=1e-4)
    # the first seed of each value is the run without seeds
    plain = sweep_local(SOLEUS, "durationMs", [60], measures, jar=jar, java=java)
    assert plain[0] == {key: value for key, value in rows[0].items() if key != "seed"}
    assert plain.summary is None


def test_seeds_that_cannot_run_are_refused_before_running():
    with pytest.raises(ValueError, match="1 or more"):
        sweep_local(SOLEUS, "durationMs", [60], ["mean(forca-SOL)"], seeds=0)
    with pytest.raises(ValueError, match="already the seeds"):
        sweep_local(SOLEUS, "seed", [1, 2], ["mean(forca-SOL)"], seeds=2)
    with pytest.raises(ValueError, match="column of the seed"):
        sweep_local(SOLEUS, "durationMs", [60], {"seed": "mean(forca-SOL)"}, seeds=2)


TRACT = "NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"


def test_a_design_runs_each_row_as_its_scenario_alone(engine, tmp_path):
    """A design (issue #121): one run per row, each with its parameters and its seed, in its order.

    The intervals of the tract are whole, as the engine reads that column, and other than the 3 ms
    of the file. The third row is the first again and gives the same; the first measures what a
    sweep of that one value measures.
    """
    jar, java = engine
    measures = {"force": "mean(forca-SOL)", "spikes": "count(disparos-SOL)"}
    design = [{TRACT: 4, "durationMs": 60, "seed": 17}, {TRACT: 5, "durationMs": 80, "seed": 5},
              {TRACT: 4, "durationMs": 60, "seed": 17}]
    rows = sweep_local(SOLEUS, measures=measures, design=design, out=tmp_path / "design", jar=jar, java=java)
    assert [(row[TRACT], row["durationMs"], row["seed"]) for row in rows] == [
        (4.0, 60.0, 17), (5.0, 80.0, 5), (4.0, 60.0, 17)]
    assert rows[0] == rows[2] and rows[0] != rows[1] and rows.summary is None
    assert rows[0]["engineVersion"].startswith("remoto-legacy-")
    assert list(rows[0]) == [TRACT, "durationMs", "seed", "engineVersion", *measures]
    alone = sweep_local(SOLEUS, TRACT, [4], measures, duration_ms=60, seed=17, jar=jar, java=java)[0]
    assert {key: rows[0][key] for key in measures} == {key: alone[key] for key in measures}
    # the same design written as a file, as a spreadsheet would save it
    plan = tmp_path / "plan.csv"
    plan.write_text(f'"{TRACT}";durationMs;seed\n4;60;17\n5;80;5\n4;60;17\n', encoding="utf-8")
    assert sweep_local(SOLEUS, measures=measures, design=plan, jar=jar, java=java) == rows


def test_a_design_that_cannot_run_is_refused_before_running():
    measures = ["mean(forca-SOL)"]
    design = [{"durationMs": 60, "seed": 1}]
    with pytest.raises(ValueError, match="does not go with"):
        sweep_local(SOLEUS, "seed", [1], measures, design=design)
    with pytest.raises(ValueError, match="does not go with"):
        sweep_local(SOLEUS, measures=measures, design=design, seeds=2)
    with pytest.raises(ValueError, match="parameter and its values, or a design"):
        sweep_local(SOLEUS, measures=measures)
    with pytest.raises(ValueError, match="name of a column of the design"):
        sweep_local(SOLEUS, measures={"durationMs": "mean(forca-SOL)"}, design=design)
    with pytest.raises(ValueError, match="column of the engine of each run"):
        sweep_local(SOLEUS, measures={"engineVersion": "mean(forca-SOL)"}, design=design)
    with pytest.raises(ValueError, match="has the columns"):
        sweep_local(SOLEUS, measures=measures, design=[{"durationMs": 60, "seed": 1}, {"durationMs": 70}])
    with pytest.raises(ValueError, match="not a whole number"):
        sweep_local(SOLEUS, measures=measures, design=[{"durationMs": 60, "seed": 1.5}])
    with pytest.raises(ValueError, match="at least one row"):
        sweep_local(SOLEUS, measures=measures, design=[])


def test_the_statistics_in_python_are_the_ones_of_the_runner(engine, tmp_path):
    """One definition in two languages: a figure with a point per unit and a summary of the sweep agree."""
    jar, java = engine
    measures = {f"{quantity}{summary}": f"{quantity}{summary}(disparos-SOL,100,600,150)"
                for quantity in ("rate", "isicv", "cv2") for summary in ("", "_mean", "_sd")}
    measures["units"] = "units(disparos-SOL,100,600)"
    row = sweep_local(SOLEUS, "seed", [1], measures, duration_ms=600, jar=jar, java=java)[0]
    run = run_local(SOLEUS, tmp_path / "run", duration_ms=600, seed=1, jar=jar, java=java)
    found = discharge_statistics(run.spikes("disparos-SOL"), 100, 600, max_isi_ms=150)
    summary = found.summary()
    assert summary["active"] == row["units"] > 0 and summary["measured"] > 10
    for quantity, name in (("rate", "rate_hz"), ("isicv", "isi_cv"), ("cv2", "cv2")):
        # sweep.csv has six significant digits
        assert summary[name + "_median"] == pytest.approx(row[quantity], rel=1e-5)
        assert summary[name + "_mean"] == pytest.approx(row[quantity + "_mean"], rel=1e-5)
        assert summary[name + "_sd"] == pytest.approx(row[quantity + "_sd"], rel=1e-5)


def test_the_evoked_response_in_python_is_the_one_of_the_runner(engine, tmp_path):
    """The M wave and the H reflex of a pulse at 5 ms: latency, duration, amplitude and area agree in the two languages."""
    jar, java = engine
    windows = {"M": (5, 28), "H": (28, 50)}
    measures = {f"{wave}_{what}": f"{what}(emg-bruto-SOL,{a},{b},5)"
                for wave, (a, b) in windows.items() for what in ("latency", "duration", "amp", "area")}
    row = sweep_local(H_REFLEX, "seed", [1], measures, jar=jar, java=java)[0]
    run = run_local(H_REFLEX, tmp_path / "run", seed=1, jar=jar, java=java)
    for wave, (a, b) in windows.items():
        found = evoked_response(run.series("emg-bruto-SOL"), a, b, stimulus_ms=5)
        assert 0 < found.latency_ms == pytest.approx(row[f"{wave}_latency"], rel=1e-5)
        assert 0 < found.duration_ms == pytest.approx(row[f"{wave}_duration"], rel=1e-5)
        assert 0 < found.amplitude == pytest.approx(row[f"{wave}_amp"], rel=1e-5)
        assert 0 < found.area == pytest.approx(row[f"{wave}_area"], rel=1e-5)


def test_a_gamma_order_between_whole_numbers_fires_at_the_declared_rate(engine):
    """Until engine gam1 an order of 2.5 fired 1.25 times as fast as declared: 62.5 Hz here."""
    jar, java = engine
    scenario = set_descending_command(Scenario.load(SOLEUS), rate_hz=50, order=2.5)
    row = sweep_local(scenario, "seed", [1], {"rate": "rate_mean(disparos-DT-CM_ext,200,1000)",
                                              "cv": "isicv_mean(disparos-DT-CM_ext,200,1000)"},
                      duration_ms=1000, jar=jar, java=java)[0]
    assert row["rate"] == pytest.approx(50, rel=0.05)
    assert row["cv"] == pytest.approx(1 / np.sqrt(2.5), rel=0.08)      # and not the 0.707 of order 2


def test_a_calibration_runs_on_the_engine(engine):
    pytest.importorskip("optuna")
    jar, java = engine
    target = "rate_mean(disparos-SOL,100,400)"
    found = calibrate(SOLEUS, {target: 10.0}, n_trials=2, duration_ms=400, jar=jar, java=java,
                      space={"rate_hz": (150.0, 400.0)})
    assert len(found.trials) == 2 and found.cost == min(t.cost for t in found.trials) < 1000
    assert found.cost == pytest.approx(abs(10.0 - found.measures[target]) / 10.0)
    # the scenario returned gives the measure of the best trial again: same scenario, same seed
    again = sweep_local(found.scenario, "seed", [found.scenario.seed], [target], duration_ms=400,
                        jar=jar, java=java)[0]
    assert again[target] == found.measures[target]


def test_the_rate_written_is_the_rate_that_runs(engine):
    """Issue #153: 1000 / 130 = 7.69 and 1000 / 143.3 = 6.98 ms were written as mean intervals, which the
    engine cuts to 7 and 6: 142.9 and 166.7 spikes/s."""
    jar, java = engine
    for rate in (130, 143.3):
        scenario = set_descending_command(Scenario.load(SOLEUS), rate_hz=rate, order=25)
        measure = "rate_mean(disparos-DT-CM_ext,100,600)"
        row = sweep_local(scenario, "seed", [1], [measure], duration_ms=600, jar=jar, java=java)[0]
        assert row[measure] == pytest.approx(rate, rel=0.015)


def test_the_coherence_of_the_sweep_is_that_of_pyremoto(engine, tmp_path):
    """Issue #153: the same definition, with other draws of the groups. The second set is the axons of the
    tract, which the scenario has beside its one muscle."""
    jar, java = engine
    measures = {"within": "coherence(disparos-SOL,100,2100,1,5,12)",
                "between": "coherence(disparos-SOL+disparos-DT-CM_ext,100,2100,1,5,12)",
                "too many": "coherence(disparos-SOL,100,2100,1,5,5000)"}
    # a design of one row, whose kept run has its manifest
    row = sweep_local(SOLEUS, design=[{"seed": 1}], measures=measures, out=tmp_path / "sweep", duration_ms=2100,
                      keep_runs=True, jar=jar, java=java)[0]
    run = Run(tmp_path / "sweep" / "run-1")
    soleus, axons = run.spikes("disparos-SOL"), run.spikes("disparos-DT-CM_ext")
    draws = [[cumulative_coherence(soleus, 100, 2100, other=other, units=12, seed=seed).mean(1, 5)
              for seed in range(1, 21)] for other in (None, axons)]
    for name, values in zip(("within", "between"), draws):
        assert abs(row[name] - np.mean(values)) < 5 * np.std(values, ddof=1), (name, row[name], values)
    assert np.isnan(row["too many"])


def test_a_calibration_with_a_common_modulation_runs_on_the_engine(engine):
    pytest.importorskip("optuna")
    pytest.importorskip("scipy")
    jar, java = engine
    target = "rate_mean(disparos-SOL,100,400)"
    found = calibrate(SOLEUS, {target: 10.0}, n_trials=1, seeds=[1, 2], duration_ms=400, jar=jar, java=java,
                      space={"rate_hz": (300.0, 400.0), "slow_depth": (0.05, 0.1), "beta_depth": (0.0, 0.1)})
    # each seed runs with its own realization of the modulation, and gives its measure again
    again = [sweep_local(found.candidate(seed=seed), "seed", [seed], [target], duration_ms=400, jar=jar, java=java)[0]
             for seed in (1, 2)]
    assert again[0][target] != again[1][target]
    assert found.measures[target] == pytest.approx(np.mean([row[target] for row in again]))


def test_scaled_nerves_give_the_expected_latencies(engine, tmp_path):
    """Issue #124: with the distances of the nerves 25% longer, each motor unit of the M wave reaches
    the muscle later by its extra distance over its velocity, to the step of the run; in the H
    reflex, by that of its motor axon, from the spinal entry, plus that of the Ia volley."""
    jar, java = engine
    k = 1.25
    base = Scenario.load(H_REFLEX)
    scaled = base.copy()
    scaled.scale_nerves(k)
    runs = [run_local(s, tmp_path / name, jar=jar, java=java) for s, name in ((base, "base"), (scaled, "scaled"))]
    step = base.step_ms
    nerve = base.table("NERVE").rows(CD_NERVE="PTN")[0]
    spinal, end_plate = nerve["STIMULUS_SPINAL_ENTRY"], nerve["STIMULUS_END_PLATE"]
    velocity = {int(r["unidade"]): float(r["velocidade_axonio[m/s]"]) for r in runs[0].table("tabela-motoneuronios-SOL")}
    ia = [float(r["velocidade_axonio[m/s]"]) for r in runs[0].table("tabela-aferentes-SOL")
          if r.get("tipo", "Ia") == "Ia"]

    def latency(distance, v):  # ms, to the step, as the engine sets it
        return round(distance / v * 1000 / step) * step

    trains = [{n.index: t for n, t in zip(r.spikes("disparos-SOL").neurons, r.spikes("disparos-SOL").trains)}
              for r in runs]
    m_units = h_units = 0
    for unit, before in trains[0].items():
        after = trains[1].get(unit, np.array([]))
        m0, m1 = before[before < 20], after[after < 20]  # the stimulus is at 5 ms, the H after 20
        assert len(m0) == len(m1), f"unit {unit}: the scale changed who answers in the M wave"
        if len(m0):
            v = velocity[unit]
            assert m1[0] - m0[0] == pytest.approx(latency(k * end_plate, v) - latency(end_plate, v), abs=1e-9)
            m_units += 1
        h0, h1 = before[before >= 20], after[after >= 20]
        if len(h0) and len(h1):
            motor = (k - 1) * (spinal + end_plate) / velocity[unit] * 1000
            afferent = [(k - 1) * spinal / v * 1000 for v in (max(ia), min(ia))]
            assert afferent[0] - 2 * step <= h1[0] - h0[0] - motor <= afferent[1] + 2 * step, f"unit {unit}"
            h_units += 1
    assert m_units > 20 and h_units > 100


def test_two_points_find_the_block_between_them(engine, tmp_path):
    """Issue #126, as AxonSegmentOptionTest of the core: the soleus by the posterior tibial nerve at
    40 mA, every motor axon, from the popliteal fossa (0.2 m from the end plate) and 0.12 m below
    it. Half of the pool blocked between the points spares the distal M wave and takes 27% of the
    proximal one; blocked along the whole axon, as before the stretch, both fall and their ratio
    barely moves. Half the velocity in a third of the way between the points lowers the velocity
    measured there to 0.75."""
    jar, java = engine
    base = Scenario.load(H_REFLEX)
    base.duration_ms = 30
    base.table("NERVE").set({"PEAK": 40.0}, CD_NERVE="PTN")

    def two_points(name, settings):
        proximal = base.copy()
        proximal.settings.update(settings)
        distal = proximal.copy()
        distal.move_stimulus("PTN", end_plate=0.08)
        found = [evoked_response(run_local(s, tmp_path / f"{name}-{site}", jar=jar, java=java).series("emg-bruto-SOL"),
                                 5, 25, stimulus_ms=5) for s, site in ((distal, "distal"), (proximal, "proximal"))]
        return found[0], two_point_conduction(found[0], found[1], distance_m=0.12)

    healthy_distal, healthy = two_points("healthy", {})
    stretch = {"from": 0.12, "to": 0.16}
    block_distal, block = two_points("block", {"axonConductionBlock": {"SOL": 0.5}, "axonSegment": {"SOL": stretch}})
    whole_distal, whole = two_points("whole", {"axonConductionBlock": {"SOL": 0.5}})
    _, slow = two_points("slow", {"axonSegment": {"SOL": {**stretch, "velocityFactor": 0.5}}})

    assert healthy.velocity_m_s == pytest.approx(51.4, abs=0.1)
    assert healthy.amplitude_ratio == pytest.approx(5.1340 / 5.6960, abs=1e-3)
    assert block_distal == healthy_distal
    assert block.amplitude_drop == pytest.approx(1 - 4.1754 / 5.6960, abs=1e-3)
    assert whole_distal.amplitude == pytest.approx(4.4805, abs=1e-3)
    assert whole.amplitude_ratio == pytest.approx(4.1754 / 4.4805, abs=1e-3)
    assert slow.velocity_m_s / healthy.velocity_m_s == pytest.approx(0.75, abs=0.01)


def test_a_subject_keeps_the_person_from_one_visit_to_the_next(engine, tmp_path):
    jar, java = engine
    subject = Subject(H_REFLEX, "S01", subject_seed=7)
    exams = [ExamProtocol.m_wave("SOL", window_ms=(0, 20))]
    subject.add_visit("2026-01-15", exams=exams)
    subject.add_visit("2026-02-15", exams=exams)
    subject.add_visit("2026-07-15", exams=exams, disease={"motoneuronLoss": {"SOL": 0.4}})
    first, again, after = subject.run(tmp_path, jar=jar, java=java)
    m = [v.measures["m-wave-SOL"]["m_peak_to_peak_mv"] for v in (first, again, after)]
    seeds = [v.data["results"]["m-wave-SOL"]["runs"][0]["seed"] for v in (first, again, after)]
    assert len(set(seeds)) == 3
    assert m[0] == m[1], "the same person with nothing lost: the seed of the run does not change the M wave"
    assert 0 < m[2] < m[0]
    # every axon of the pool fires in the first visit, and those of the lost motoneurons do not in the last
    fired = [sum(1 for t in v.runs("m-wave-SOL")[0].spikes("disparos-SOL").trains if len(t)) for v in (first, after)]
    assert fired[1] == pytest.approx(0.6 * fired[0], abs=1)
    assert verify_visit(after.path) == []


def test_the_threshold_of_the_node_is_tracked(engine):
    jar, java = engine
    motor = threshold_tracking("motor", temperature_c=34, jar=jar, java=java)
    sensory = threshold_tracking("sensory", temperature_c=34, jar=jar, java=java)
    # Howells et al. (2012), at 34 °C: 425 ± 23 and 561 ± 49 µs, the mean of ten people ± its standard error
    assert motor.measures["strengthDurationTimeConstant"] == pytest.approx(425, abs=3 * 23)
    assert sensory.measures["strengthDurationTimeConstant"] == pytest.approx(561, abs=3 * 49)
    assert [e.current_percent for e in motor.electrotonus] == [40, 20, -20, -40, -70, -100]
    assert len(motor.recovery[0]) == 18 and motor.engine.startswith("remoto-legacy-")
