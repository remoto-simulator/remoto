"""The reader of Blum et al. (2017) on small files laid out as its zip."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.blum2017 import load_blum2017

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")

ZIP = "PLoSCompBioData2018-09-14.zip"
README = "README_for_PLoSCompBioData2018-09-14.rtf"
FIELDS = ("Force", "Length", "Velocity", "time", "spiketimes")


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _trial(n: int, spikes, offset: float = 0.0) -> dict:
    t = np.arange(n) * 0.0005
    length = np.minimum(t, 0.01) * 300.0 + offset  # a ramp of 3 mm in 10 ms, then held
    return {"Force": 100.0 + length, "Length": length, "Velocity": np.gradient(length, t), "time": t,
            "spiketimes": np.asarray(spikes, dtype=float)}


def _mat(trials: list[dict]) -> bytes:
    """A file as the record has them: a 1×N struct ``data`` of column vectors."""
    data = np.empty((1, len(trials)), dtype=[(f, object) for f in FIELDS])
    for i, tr in enumerate(trials):
        for f in FIELDS:
            data[0, i][f] = np.asarray(tr[f], dtype=float).reshape(-1, 1)
    buf = io.BytesIO()
    scipy_io.savemat(buf, {"data": data})
    return buf.getvalue()


@pytest.fixture
def folder(tmp_path, monkeypatch):
    inner = "PLoSCompBioData2018-09-14/"
    with zipfile.ZipFile(tmp_path / ZIP, "w") as z:
        z.writestr(inner, b"")
        z.writestr(inner + "aff01_mn0_02_trad_ramp_proc.mat",
                   _mat([_trial(40, [0.001, 0.0035]), _trial(20, [0.002], offset=0.5)]))
        z.writestr(inner + "aff11_mn0_01_triangle_series_proc.mat", _mat([_trial(10, [])]))
        z.writestr(inner + ".DS_Store", b"x")
        z.writestr(inner + "README20180917.rtf", b"{\\rtf1}")
    fake_record(monkeypatch, "blum2017", tmp_path, [ZIP], absent=(README,))
    return tmp_path


def test_each_trial_is_a_recording_of_one_afferent_with_its_units(folder):
    recs = list(load_blum2017(folder))
    assert [(r.subject, r.condition, r.info["trial"]) for r in recs] == [
        ("aff01", "trad_ramp", 0), ("aff01", "trad_ramp", 1), ("aff11", "triangle_series", 0)]
    r = recs[0]
    assert r.dataset == "blum2017" and r.muscle == "TS" and r.rate_hz == 2000.0
    assert r.source == f"{ZIP}:PLoSCompBioData2018-09-14/aff01_mn0_02_trad_ramp_proc.mat"
    assert r.info["file"] == "aff01_mn0_02" and r.info["species"] == "cat" and r.info["in_fit"] is True
    assert r.info["force_scale_checked"] is False
    # the discharges of the afferent, in ms, as the Ia afferents of a run
    assert len(r.spikes.trains) == 1
    np.testing.assert_allclose(r.spikes.trains[0], [1.0, 3.5])
    out = r.spikes.output
    assert (out.element, out.subtype, out.unit) == ("aferentes", "Ia", "ms")
    assert r.spikes.neurons[0].category == "AF" and r.spikes.neurons[0].spikes == 2
    # the length in mm, the velocity in mm/s and the force in N, the times in ms
    assert {k: s.unit for k, s in r.series.items()} == {"length": "mm", "velocity": "mm/s", "force": "N"}
    np.testing.assert_allclose(r.series["length"].times_ms[:3], [0.0, 0.5, 1.0])
    assert r.series["length"].values.size == 40 and r.series["length"].values.max() == pytest.approx(3.0)
    assert recs[1].series["length"].values[0] == pytest.approx(0.5)


def test_a_file_of_one_trial_and_a_trial_with_no_spike(folder):
    (r,) = load_blum2017(folder, afferents=[11])
    assert r.info["in_fit"] is False and r.spikes.trains[0].size == 0 and r.series["force"].values.size == 10


def test_the_filters_choose_the_files(folder):
    assert [r.subject for r in load_blum2017(folder, afferents=["aff01"])] == ["aff01", "aff01"]
    assert [r.condition for r in load_blum2017(folder, trial_types=["triangle_series"])] == ["triangle_series"]
    assert list(load_blum2017(folder, afferents=[2])) == []
    with pytest.raises(ValueError, match="no trial type"):
        list(load_blum2017(folder, trial_types=["ramp"]))
    with pytest.raises(ValueError, match="not an afferent"):
        list(load_blum2017(folder, afferents=["unit 1"]))


def test_a_missing_or_changed_zip_is_named(tmp_path, monkeypatch, folder):
    fake_record(monkeypatch, "blum2017", folder, [], absent=(ZIP,))  # the record has another zip
    with pytest.raises(DatasetError, match=r"changed: PLoSCompBioData2018-09-14\.zip"):
        list(load_blum2017(folder))
    empty = tmp_path / "empty"
    empty.mkdir()
    with pytest.raises(DatasetError, match=r"missing: PLoSCompBioData2018-09-14\.zip"):
        list(load_blum2017(empty))
