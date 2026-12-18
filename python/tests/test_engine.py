"""The package against the real engine: short runs of a public scenario with ``remoto run`` and
``remoto sweep``.

Skipped when ``remoto-cli.jar`` or Java 25 is not at hand (``REMOTO_JAR``, ``REMOTO_JAVA`` or
``JAVA_HOME``); the CI builds the jar and runs it.
"""

from pathlib import Path

import numpy as np
import pytest

from pyremoto import (Scenario, calibrate, cumulative_coherence, discharge_statistics, evoked_response,
                      run_local, set_common_modulation, set_descending_command, sweep_local, to_neo,
                      two_point_conduction, write_nwb)
from pyremoto.execute import _find_jar, _find_java

REPO = Path(__file__).resolve().parents[2]
SOLEUS = REPO / "scenarios" / "remoto-17-default-soleus-contraction.json"
H_REFLEX = REPO / "scenarios" / "projectfr-h-reflex-m-wave.json"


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


def test_a_rate_that_is_not_a_whole_interval_runs_at_that_rate(engine):
    """Until #153, 80 spikes/s was written as a MEAN of 12.5 ms and ran at 1000/12 = 83.3."""
    jar, java = engine
    count = {"n": "count(disparos-DT-CM_ext,500,3000)"}

    def spikes(scenario):
        return sweep_local(scenario, "seed", [1], count, duration_ms=3000, jar=jar, java=java)[0]["n"]

    scenario = set_descending_command(Scenario.load(SOLEUS), rate_hz=80)
    axons = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")[0]["QUANTITY"]
    assert spikes(scenario) / axons / 2.5 == pytest.approx(80, rel=0.015)
    # the constant signal runs the tract as the mean interval does: 125 spikes/s either way
    in_mean = set_descending_command(Scenario.load(SOLEUS), rate_hz=125)
    in_signal = set_descending_command(set_descending_command(Scenario.load(SOLEUS), rate_hz=80), rate_hz=125)
    assert spikes(in_mean) == spikes(in_signal)


def _kept(trains, a, b):
    """The units a decomposition would keep (section 26.3): 4 to 35 spikes/s, a CoV below 0.4."""
    out = []
    for t in trains:
        t = t[(t >= a) & (t < b)]
        isi = np.diff(t)
        isi = isi[isi < 250.0]
        if 4 <= 1000.0 * t.size / (b - a) <= 35 and isi.size > 5 and np.std(isi) / np.mean(isi) < 0.4:
            out.append(t)
    return out


def test_the_coherence_of_the_sweep_is_that_of_pyremoto(engine, tmp_path):
    """Issue #153: coh and coh_kept of remoto sweep against cumulative_coherence on the spikes of the
    same run. The draws of the two are not the same, so they agree to the spread of a mean over 100
    draws, which the seeds of pyremoto show (on this run, 0.01 at most from 1 to 5 Hz)."""
    jar, java = engine
    measures = {"low": "coh(disparos-SOL,0,2000,1,5)", "beta": "coh(disparos-SOL,0,2000,15,30,5)",
                "kept": "coh_kept(disparos-SOL,0,2000,1,5)", "few": "coh(disparos-SOL,0,2000,1,5,100000)"}
    row = sweep_local(SOLEUS, "seed", [1], measures, duration_ms=2000, jar=jar, java=java)[0]
    trains = run_local(SOLEUS, tmp_path / "run", duration_ms=2000, seed=1, jar=jar, java=java).spikes(
        "disparos-SOL").trains
    kept = _kept(trains, 0, 2000)
    assert 0 < len(kept) < sum(1 for t in trains if np.any((t >= 0) & (t < 2000)))
    for name, ours in (("low", cumulative_coherence(trains, 0, 2000).mean(1, 5)),
                       ("beta", cumulative_coherence(trains, 0, 2000, units=5).mean(15, 30)),
                       ("kept", cumulative_coherence(kept, 0, 2000).mean(1, 5))):
        assert 0 < row[name] < 1 and row[name] == pytest.approx(ours, abs=0.03), name
    assert np.isnan(row["few"])  # more units per group than the run has: it does not exist, it is not zero


def test_a_modulated_command_runs_on_the_engine(engine, tmp_path):
    """The common modulation as the engine runs it: a slow one raises the coherence from 1 to 5 Hz
    (seed 1, 2 s: 0.79 without it, 0.99 with 10%)."""
    pytest.importorskip("scipy")
    jar, java = engine
    measure = {"low": "coh_kept(disparos-SOL,0,2000,1,5)"}
    plain = Scenario.load(SOLEUS)  # its tract at a MEAN of 3 ms, 333 spikes/s
    plain.duration_ms = 2000
    slow = set_common_modulation(plain.copy(), slow=0.1, seed=1)
    a = sweep_local(plain, "seed", [1], measure, jar=jar, java=java)[0]["low"]
    b = sweep_local(slow, "seed", [1], measure, jar=jar, java=java)[0]["low"]
    assert b > a + 0.1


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
