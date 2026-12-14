import numpy as np
import pytest

from pyremoto import Run


@pytest.fixture(params=["folder", "zip"])
def run(request, run_dir, run_zip):
    with Run(run_dir if request.param == "folder" else run_zip) as r:
        yield r


def test_provenance(run):
    p = run.provenance()
    assert p["seed"] == 17 and p["engine_version"] == "remoto-legacy-test"
    assert p["scenario_name"] == "Synthetic" and p["scenario_sha256"] == "ab" * 32
    assert run.step_ms == 0.05 and run.duration_ms == 10.0 and run.status == "DONE"
    assert run.subject_seed is None and p["subject_seed"] is None


def test_subject_seed(run_dir):
    # a run of a scenario with a seed of the subject (issue #123) names it in the manifest
    import json
    manifest = json.loads((run_dir / "manifest.json").read_text(encoding="utf-8"))
    manifest["subjectSeed"] = 7
    (run_dir / "manifest.json").write_text(json.dumps(manifest), encoding="utf-8")
    with Run(run_dir) as r:
        assert r.subject_seed == 7 and r.provenance()["subject_seed"] == 7 and r.seed == 17


def test_catalog_and_kinds(run):
    assert {o.name for o in run.outputs("disparos")} == {
        "disparos-SOL", "disparos-soma-SOL", "disparos-SOL-Ia", "disparos-DT-CM_ext", "disparos-DT-excitatory_RC"}
    assert run.catalog["emg-SOL"].point == "filtrado"
    with pytest.raises(ValueError):
        run.spikes("forca-SOL")
    with pytest.raises(KeyError):
        run.series("forca-XX")


def test_every_motoneuron_has_a_train_even_when_silent(run):
    out = run.spikes("disparos-SOL")
    assert [n.name for n in out.neurons] == ["MN S 1", "MN S 2", "MN S 3", "MN FR 1", "MN FR 2", "MN FF 1"]
    assert [len(t) for t in out.trains] == [2, 1, 0, 1, 1, 0]
    assert out.count == 5
    assert np.all(np.diff(out.trains[0]) > 0)
    # the soma sees a spike the terminal did not
    assert [len(t) for t in run.spikes("disparos-soma-SOL").trains] == [2, 1, 1, 1, 1, 0]


def test_afferents_and_tracts_are_matched_by_type(run):
    assert [n.name for n in run.spikes("disparos-SOL-Ia").neurons] == ["AF Ia 1", "AF Ia 2"]
    tract = run.spikes("disparos-DT-CM_ext")
    assert [n.category for n in tract.neurons] == ["TR", "TR"]
    assert [list(t) for t in tract.trains] == [[0.0, 5.0], [0.0]]


def test_noise_of_both_sides_keeps_the_numbering_of_the_file(run):
    noise = run.spikes("disparos-DT-excitatory_RC")
    assert [n.index for n in noise.neurons] == [0, 1, 2, 3]
    assert [len(t) for t in noise.trains] == [1, 1, 1, 2]
    assert {n.category for n in noise.neurons} == {"Noise"}


def test_series_and_signals(run):
    force = run.series("forca-SOL")
    assert force.unit == "N" and len(force.times_ms) == 201
    np.testing.assert_allclose(force.values, 2.0 * force.times_ms)
    sig = run.signals("sinais-SOL-S-1")
    assert list(sig.columns) == ["Vd", "Vs", "gNa", "gExc-dend"]
    assert sig.units == {"Vd": "mV", "Vs": "mV", "gNa": "nS", "gExc-dend": "nS"}
    assert sig.columns["Vs"].max() == 2.0


def test_tables(run):
    rows = run.table("tabela-parametros")
    assert rows[0] == {"parametro": "passo", "valor": "0.05"}
    assert len(run.neurons) == 14


def test_not_a_run(tmp_path):
    (tmp_path / "x.txt").write_text("no")
    with pytest.raises(FileNotFoundError):
        Run(tmp_path / "x.txt")
