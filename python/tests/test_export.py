import json

import numpy as np
import pytest

from pyremoto import Run, to_neo, to_nwb, write_nwb


@pytest.fixture
def run(run_dir):
    with Run(run_dir) as r:
        yield r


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
