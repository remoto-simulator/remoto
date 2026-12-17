"""The reader of Blum et al. (2020) on small files laid out as its zip."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.blum2020 import HEALTHY, load_blum2020

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")

ZIP = "spindle_data.zip"
FIELDS = ("time", "Length", "Velocity", "Force", "spiketimes")


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _trial(n: int, rate_hz: float, t0: float, spikes) -> dict:
    t = t0 + np.arange(n) / rate_hz
    length = np.linspace(0.0, 3.0, n)
    return {"time": t, "Length": length, "Velocity": np.gradient(length, t), "Force": 0.1 + 0.01 * length,
            "spiketimes": np.asarray(spikes, dtype=float)}


def _cell(items) -> np.ndarray:
    c = np.empty((1, len(items)), dtype=object)
    for i, x in enumerate(items):
        c[0, i] = x
    return c


def _mat(trials: list[dict], trial_types: list, affname: str) -> bytes:
    """A file of a healthy afferent: a 1×n struct ``proc_data`` and a struct ``info``."""
    proc = np.empty((1, len(trials)), dtype=[(f, object) for f in FIELDS])
    for i, tr in enumerate(trials):
        for f in FIELDS:
            proc[0, i][f] = np.asarray(tr[f], dtype=float).reshape(-1, 1)
    buf = io.BytesIO()
    scipy_io.savemat(buf, {"proc_data": proc, "info": {"trial_type": _cell(trial_types), "affname": affname}})
    return buf.getvalue()


@pytest.fixture
def folder(tmp_path, monkeypatch):
    with zipfile.ZipFile(tmp_path / ZIP, "w") as z:
        z.writestr("eLife_data/", b"")
        z.writestr("eLife_data/aff406_proc.mat",
                   _mat([_trial(30, 10000.0, 16.0, [16.0005, 16.002])], ["timetri"], "aff106"))
        z.writestr("eLife_data/aff004_proc.mat",
                   _mat([_trial(20, 2000.0, 8.0, [8.001]), _trial(20, 2000.0, 12.0, 12.002),
                         _trial(10, 2000.0, 20.0, [])],
                        ["triangle_series", "timetri", np.zeros((0, 0))], "aff004"))
        z.writestr("eLife_data/aff021_proc.mat",
                   _mat([_trial(10, 2000.0, 1.0, [1.001])], ["trad_series", "triangle_series"], "aff021"))
        z.writestr("eLife_data/affS01_proc.mat", b"another layout")
        z.writestr("eLife_data/README.rtf", b"{\\rtf1}")
        z.writestr("__MACOSX/eLife_data/._aff004_proc.mat", b"junk")
    fake_record(monkeypatch, "blum2020", tmp_path, [ZIP])
    return tmp_path


def test_each_trial_is_a_recording_from_its_first_sample(folder):
    recs = list(load_blum2020(folder))
    assert [(r.subject, r.condition, r.info["trial"]) for r in recs] == [
        ("aff004", "triangle_series", 0), ("aff004", "timetri", 1), ("aff004", "", 2),
        ("aff021", "trad_series", 0), ("aff406", "timetri", 0)]  # in the order of HEALTHY
    r = recs[0]
    assert r.dataset == "blum2020" and r.muscle == "TS" and r.rate_hz == 2000.0
    assert r.source == f"{ZIP}:eLife_data/aff004_proc.mat"
    assert r.info["t0_s"] == pytest.approx(8.0) and r.info["species"] == "rat" and r.info["group"] == "healthy"
    np.testing.assert_allclose(r.spikes.trains[0], [1.0])  # 8.001 s on the clock of the file
    assert (r.spikes.output.element, r.spikes.output.subtype, r.spikes.neurons[0].category) == ("aferentes", "Ia", "AF")
    np.testing.assert_allclose(r.series["length"].times_ms[:2], [0.0, 0.5])
    assert recs[1].spikes.trains[0].size == 1  # one spike, which the file squeezes to a number
    assert recs[2].spikes.trains[0].size == 0


def test_the_units_the_record_gives_and_those_it_does_not(folder):
    (r,) = load_blum2020(folder, afferents=["aff406"])
    assert {k: s.unit for k, s in r.series.items()} == {"length": "mm", "force": "", "velocity": "mm/s"}
    assert r.info["length_unit_assumed"] is True and r.info["force_unit"] is None
    assert r.rate_hz == 10000.0 and r.info["affname"] == "aff106"  # the name inside the file differs
    np.testing.assert_allclose(r.spikes.trains[0], [0.5, 2.0])
    assert r.series["length"].values.max() == pytest.approx(3.0)


def test_a_file_with_more_protocols_than_trials_is_flagged(folder):
    recs = list(load_blum2020(folder, afferents=["aff021", "aff004"]))
    assert [r.info["trial_type_certain"] for r in recs] == [True, True, True, False]


def test_the_filters_choose_the_trials(folder):
    assert [r.subject for r in load_blum2020(folder, trial_types=["timetri"])] == ["aff004", "aff406"]
    assert list(load_blum2020(folder, afferents=["aff502"])) == []  # not in this zip
    with pytest.raises(ValueError, match="axon stimulated"):
        list(load_blum2020(folder, afferents=["affS01"]))
    with pytest.raises(ValueError, match="no afferent"):
        list(load_blum2020(folder, afferents=["aff999"]))
    assert len(HEALTHY) == 11


def test_a_missing_zip_is_named(tmp_path, monkeypatch):
    fake_record(monkeypatch, "blum2020", tmp_path, [], absent=(ZIP,))
    with pytest.raises(DatasetError, match=r"missing: spindle_data\.zip"):
        list(load_blum2020(tmp_path))
