import gzip
import json

import numpy as np
import pytest

from pyremoto import Run, to_neo, to_nwb, write_nwb
from pyremoto.run import sampling_interval_ms


@pytest.fixture
def run(run_dir):
    with Run(run_dir) as r:
        yield r


@pytest.fixture
def fine_run(run_dir):
    """The run as the engine writes it with a step of 0.025 ms: the EMG and the stored signals at every
    step, the force every 0.05 ms, and the mean interval of a Gaussian tract at each interval drawn."""
    def write(name, header, times):
        rows = "".join(f"{float(t)!r},{float(t)!r}\n" for t in times)
        (run_dir / "results" / f"{name}.csv.gz").write_bytes(gzip.compress(f"{header}\n{rows}".encode()))

    (run_dir / "results" / "tabela-parametros.csv.gz").write_bytes(
        gzip.compress(b"parametro,valor\npasso,0.025\nduracao,10.0\n"))
    steps = np.arange(400)
    write("forca-SOL", "t_ms,valor[N]", steps[::2] * 0.025)
    write("emg-SOL", "t_ms,valor[mV]", steps * 0.025)
    write("sinais-SOL-S-1", "t_ms,Vs[mV]", steps * 0.025)
    write("trato-isi-medio-CM_ext", "t_ms,valor[ms]", [0.0, 3.05, 6.05, 9.075])
    with Run(run_dir) as r:
        yield r


def test_the_interval_comes_from_the_times():
    steps = np.arange(1000)
    for step, every in ((0.05, 1), (0.025, 2), (0.0125, 4), (0.005, 10), (0.02, 2), (0.03, 1), (0.1, 1)):
        times = steps[::every] * step
        assert sampling_interval_ms(times, step) == every * step  # exact, whatever the rounding of the times
        assert sampling_interval_ms(times + 7.5, step) == every * step
        assert sampling_interval_ms(np.round(times, 3), step) == every * step
    # no interval of its own: the step of the run
    assert sampling_interval_ms(np.array([]), 0.025) == sampling_interval_ms(np.array([3.0]), 0.025) == 0.025
    # a sample missing, one out of place, the same instant twice
    assert sampling_interval_ms(np.delete(steps, 500) * 0.05, 0.05) is None
    assert sampling_interval_ms(np.array([0.0, 3.05, 6.05, 9.05]), 0.05) is None
    assert sampling_interval_ms(np.array([1.0, 1.0]), 0.05) is None


def test_neo_takes_the_sampling_of_each_series(fine_run):
    pytest.importorskip("neo")
    seg = to_neo(fine_run).segments[0]
    signals = {s.name: s for s in seg.analogsignals}
    for name, period in (("forca-SOL", 0.05), ("emg-SOL", 0.025), ("sinais-SOL-S-1 Vs", 0.025)):
        s = signals[name]
        assert float(s.sampling_period.rescale("ms")) == pytest.approx(period)
        assert float(s.t_stop.rescale("ms")) == pytest.approx(10.0)
        # the values were written equal to the times
        np.testing.assert_allclose(s.times.rescale("ms").magnitude, s.magnitude[:, 0], atol=1e-9)
    (mean,) = seg.irregularlysampledsignals
    assert mean.name == "trato-isi-medio-CM_ext" and mean.annotations["subtype"] == "CM_ext"
    np.testing.assert_allclose(mean.times.rescale("ms").magnitude, [0.0, 3.05, 6.05, 9.075])


def test_nwb_takes_the_sampling_of_each_series(fine_run, tmp_path):
    pynwb = pytest.importorskip("pynwb")
    path = write_nwb(fine_run, tmp_path / "fine.nwb")
    assert not pynwb.validate(path=str(path))
    with pynwb.NWBHDF5IO(str(path), "r") as io:
        nwb = io.read()
        behavior, misc = nwb.processing["behavior"], nwb.processing["misc"]
        for s, rate in ((behavior["forca-SOL"], 20000.0), (behavior["emg-SOL"], 40000.0),
                        (misc["sinais-SOL-S-1_Vs"], 40000.0)):
            assert s.rate == pytest.approx(rate) and s.starting_time == 0.0
            assert len(s.data) / s.rate == pytest.approx(10.0e-3)
            np.testing.assert_allclose(np.arange(len(s.data)) / s.rate * 1e3, s.data[:], atol=1e-9)
        mean = misc["trato-isi-medio-CM_ext"]
        assert mean.rate is None
        np.testing.assert_allclose(mean.timestamps[:], [0.0, 3.05e-3, 6.05e-3, 9.075e-3])


def test_neo_block(run):
    pq = pytest.importorskip("quantities")
    pytest.importorskip("neo")
    block = to_neo(run)
    assert block.annotations["seed"] == 17 and block.annotations["simulated"] is True
    seg = block.segments[0]
    # 6 + 6 motoneurons, 2 afferents, 2 axons, 4 noise sources
    assert len(seg.spiketrains) == 20
    assert {g.name for g in block.groups} == {o.name for o in run.outputs("disparos")}
    terminal = next(g for g in block.groups if g.name == "disparos-SOL")
    assert [len(t) for t in terminal.spiketrains] == [2, 1, 0, 1, 1, 0]
    assert terminal.spiketrains[0].annotations["neuron_name"] == "MN S 1"
    force = next(s for s in seg.analogsignals if s.name == "forca-SOL")
    assert force.units == pq.N and force.sampling_period.rescale("ms").magnitude == pytest.approx(0.05)
    length = next(s for s in seg.analogsignals if s.name == "musculo-comprimento-normalizado-SOL")
    assert length.annotations["unit"] == "normalizado"
    assert sum(1 for s in seg.analogsignals if s.name.startswith("sinais-SOL-S-1 ")) == 4


def test_neo_selection(run):
    pytest.importorskip("neo")
    block = to_neo(run, spikes=["disparos-SOL-Ia"], series=[], signals=[])
    assert len(block.segments[0].spiketrains) == 2 and not block.segments[0].analogsignals


def test_nwb_file(run, tmp_path):
    pynwb = pytest.importorskip("pynwb")
    path = write_nwb(run, tmp_path / "run.nwb")
    assert not pynwb.validate(path=str(path))
    with pynwb.NWBHDF5IO(str(path), "r") as io:
        nwb = io.read()
        assert nwb.identifier == run.run_id
        assert json.loads(nwb.notes)["seed"] == 17
        assert json.loads(nwb.protocol)["name"] == "Synthetic"
        units = nwb.units.to_dataframe()
        assert len(units) == 20
        mn1 = units[(units.output == "disparos-SOL") & (units.neuron_name == "MN S 1")].iloc[0]
        np.testing.assert_allclose(mn1.spike_times, [2.5e-3, 7.5e-3])
        force = nwb.processing["behavior"]["forca-SOL"]
        assert force.unit == "newtons" and force.rate == pytest.approx(20000.0)
        emg = nwb.processing["behavior"]["emg-SOL"]
        assert emg.unit == "volts" and emg.conversion == pytest.approx(1e-3)
        assert "trato-isi-medio-CM_ext" in nwb.processing["misc"].data_interfaces
        assert "sinais-SOL-S-1_Vs" in nwb.processing["misc"].data_interfaces


def test_nwb_inspector_only_asks_what_a_simulation_lacks(run, tmp_path):
    pytest.importorskip("pynwb")
    inspector = pytest.importorskip("nwbinspector")
    path = write_nwb(run, tmp_path / "run.nwb")
    checks = {m.check_function_name for m in inspector.inspect_nwbfile(nwbfile_path=str(path))}
    assert checks <= {"check_experimenter_exists", "check_institution", "check_subject_age"}


def test_nwb_takes_the_depositor_fields(run):
    pytest.importorskip("pynwb")
    from pynwb.file import Subject

    nwb = to_nwb(run, experimenter=["Doe, Jane"], institution="Somewhere",
                 subject=Subject(subject_id="model", species="Homo sapiens", age="P30Y"))
    assert list(nwb.experimenter) == ["Doe, Jane"] and nwb.subject.age == "P30Y"
