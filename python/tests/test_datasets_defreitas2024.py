"""The reader of de Freitas and Kohn (2024) on small files laid out as its zip."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto import DE_FREITAS_NOTCHES_HZ, emg_periodogram
from pyremoto.datasets import DatasetError
from pyremoto.datasets.defreitas2024 import load_defreitas2024

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")

RATE = 20000
EMG = "EMG_data/surface_interference_pattern_EMG"
MUAPS = "EMG_data/surface_MUAPs"


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _mat(**variables) -> bytes:
    buf = io.BytesIO()
    scipy_io.savemat(buf, variables)
    return buf.getvalue()


def _emg(muscle: str, values, gain: float) -> bytes:
    return _mat(**{f"W_{muscle}": np.asarray(values, float).reshape(-1, 1), f"G_{muscle}": 1.0 / gain,
                   "sFreq": np.uint16(RATE)})


def _sine(hz: float, seconds: float = 0.5, amplitude: float = 1e-4) -> np.ndarray:
    return amplitude * np.sin(2 * np.pi * hz * np.arange(int(seconds * RATE) + 1) / RATE)


@pytest.fixture
def data(tmp_path, monkeypatch):
    with zipfile.ZipFile(tmp_path / "EMG_data.zip", "w") as z:
        z.writestr("EMG_data/README.txt", b"Authors: ...")
        z.writestr(f"{EMG}/", b"")
        z.writestr(f"{EMG}/10/TA/5/TA_5.mat", _emg("TA", _sine(150.0), 20000.0))
        z.writestr(f"{EMG}/2/TA/20/TA_20.mat", _emg("TA", _sine(120.0), 10000.0))
        z.writestr(f"{EMG}/2/TA/5/TA_5.mat", _emg("TA", _sine(100.0), 20000.0))
        z.writestr(f"{EMG}/2/SO/10/SO_10.mat", _emg("SO", _sine(80.0), 5000.0))
        muap = np.zeros(1501)
        muap[600:640] = np.hanning(40) * 5e-5
        z.writestr(f"{MUAPS}/2/TA/MUAP_TA_1.mat", _mat(MUAPc=muap.reshape(-1, 1), sFreq=np.uint16(RATE)))
        z.writestr(f"{MUAPS}/2/TA/MUAP_TA_2.mat", _mat(MUAPc=-muap.reshape(-1, 1), sFreq=np.uint16(RATE)))
        z.writestr(f"{MUAPS}/2/LG/MUAP_LG_1.mat", _mat(MUAPc=muap.reshape(-1, 1), sFreq=np.uint16(RATE)))
    fake_record(monkeypatch, "defreitas2024", tmp_path, ["EMG_data.zip"], absent=("Processing Codes.zip",))
    return tmp_path


def test_the_interference_pattern_is_read_with_its_rate_its_gain_and_no_unit(data):
    recs = list(load_defreitas2024(data))
    assert [(r.subject, r.muscle, r.condition) for r in recs] == [
        ("2", "SO", "10% MVC"), ("2", "TA", "5% MVC"), ("2", "TA", "20% MVC"), ("10", "TA", "5% MVC")]
    ta = recs[1]
    assert ta.source == f"EMG_data.zip:{EMG}/2/TA/5/TA_5.mat" and ta.dataset == "defreitas2024"
    assert ta.rate_hz == 20000.0 and ta.info["rate_assumed"] is False
    emg = ta.series["emg"]
    assert emg.unit == "" and ta.info["unit_declared"] is False and ta.info["force_recorded"] is False
    np.testing.assert_allclose(emg.values, _sine(100.0))
    np.testing.assert_allclose(emg.times_ms[:3], [0.0, 0.05, 0.1])
    assert emg.times_ms[-1] == pytest.approx(500.0)
    assert ta.info["gain"] == pytest.approx(20000.0) and recs[0].info["gain"] == pytest.approx(5000.0)
    assert ta.info["level_pct"] == 5 and ta.info["notches_hz"] == DE_FREITAS_NOTCHES_HZ
    assert ta.info["filtered_hz"] == (20.0, 1000.0)


def test_the_median_frequency_of_the_study_runs_on_a_recording(data):
    (rec,) = load_defreitas2024(data, subjects=[2], muscles=["TA"], levels=[5])
    emg = rec.series["emg"]
    sp = emg_periodogram(emg, 0.0, emg.times_ms[-1], bandpass_hz=None)
    assert sp.median_frequency((20, 1000), centred=True) == pytest.approx(100.0, abs=1.0)


def test_the_filters_choose_the_recordings(data):
    assert [(r.subject, r.condition) for r in load_defreitas2024(data, muscles=["TA"], levels=[5])] == [
        ("2", "5% MVC"), ("10", "5% MVC")]
    assert [r.muscle for r in load_defreitas2024(data, subjects=[2], muscles=["SOL"])] == ["SO"]
    assert list(load_defreitas2024(data, subjects=[3])) == []
    with pytest.raises(ValueError, match="not a muscle"):
        list(load_defreitas2024(data, muscles=["GM"]))
    with pytest.raises(ValueError, match="levels"):
        list(load_defreitas2024(data, levels=[30]))
    with pytest.raises(ValueError, match="part"):
        list(load_defreitas2024(data, part="force"))


def test_the_muaps_are_one_recording_each_with_the_discharge_at_30_ms(data):
    recs = list(load_defreitas2024(data, part="muaps"))
    assert [(r.subject, r.muscle, r.info["muap"]) for r in recs] == [("2", "LG", 1), ("2", "TA", 1), ("2", "TA", 2)]
    ta = recs[2]
    assert ta.condition == "weak contraction" and ta.source == f"EMG_data.zip:{MUAPS}/2/TA/MUAP_TA_2.mat"
    muap = ta.series["muap"]
    assert muap.values.size == 1501 and muap.unit == "" and ta.rate_hz == 20000.0
    assert muap.times_ms[-1] == pytest.approx(75.0) and ta.info["discharge_ms"] == 30.0
    assert muap.times_ms[int(np.argmin(muap.values))] > ta.info["discharge_ms"]
    assert [r.info["muap"] for r in load_defreitas2024(data, part="muaps", muscles=["TA"])] == [1, 2]
    with pytest.raises(ValueError, match="no level"):
        list(load_defreitas2024(data, part="muaps", levels=[5]))


def test_a_missing_zip_is_named(tmp_path, monkeypatch):
    (tmp_path / "data").mkdir()
    fake_record(monkeypatch, "defreitas2024", tmp_path / "data", [], absent=("EMG_data.zip",))
    with pytest.raises(DatasetError, match="missing: EMG_data.zip"):
        list(load_defreitas2024(tmp_path / "data"))


def test_a_changed_zip_is_named(data):
    with zipfile.ZipFile(data / "EMG_data.zip", "a") as z:
        z.writestr(f"{EMG}/3/MG/5/MG_5.mat", _emg("MG", _sine(90.0), 20000.0))
    with pytest.raises(DatasetError, match="changed: EMG_data.zip"):
        list(load_defreitas2024(data))
    assert len(list(load_defreitas2024(data, check="none"))) == 5


def test_a_file_without_its_signal_is_named(tmp_path, monkeypatch):
    with zipfile.ZipFile(tmp_path / "EMG_data.zip", "w") as z:
        z.writestr(f"{EMG}/1/MG/10/MG_10.mat", _mat(G_MG=5e-5, sFreq=np.uint16(RATE)))
    fake_record(monkeypatch, "defreitas2024", tmp_path, ["EMG_data.zip"])
    with pytest.raises(DatasetError, match="MG_10.mat has no variable 'W_MG'"):
        list(load_defreitas2024(tmp_path))
