"""The reader of Krenn, Gordineer and Stokic (2026) on a small CSV laid out as that of the dataset."""

from __future__ import annotations

import numpy as np
import pytest

from pyremoto import evoked_response
from pyremoto.datasets import DatasetError
from pyremoto.datasets.krenn2026 import STIMULI, WIDTHS_US, load_krenn2026

from datasets_helpers import fake_record

FILE = "SourceData_SoleusEMG_PNS_TSS.csv"
HEADER = "ParticipantID,StimType,PulseDuration_us,StimIntensity_mA,RealTime_s,ResponseNumber,Time_ms,EMG_Soleus_uV"
TIMES = np.arange(-8, 41) * 0.25  # -2 to 10 ms, the step of the file


def _response(pid, kind, width, intensity, clock0, number, emg_uv, times=TIMES):
    return [f"{pid},{kind},{width},{intensity},{clock0 + (t + 10) / 1000:.3f},{number},{t},{v}"
            for t, v in zip(times, emg_uv)]


def _wave(peak_uv: float, at_ms: float = 5.0) -> np.ndarray:
    """A monophasic bump of ``peak_uv`` at ``at_ms`` on a flat baseline."""
    return np.round(peak_uv * np.exp(-0.5 * ((TIMES - at_ms) / 0.5) ** 2), 3)


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _write(folder, lines):
    folder.mkdir(exist_ok=True)
    (folder / FILE).write_text("\n".join([HEADER, *lines]) + "\n", encoding="utf-8")


@pytest.fixture
def folder(tmp_path, monkeypatch):
    data = tmp_path / "krenn2026"
    lines = (_response("ID01", "PNS", 50, 57.931, 7.262, 1, _wave(-2000.0))
             + _response("ID01", "PNS", 50, 30.5, 12.0, 2, _wave(-500.0))
             + _response("ID01", "PNS", 2000, 4.25, 300.0, 1, _wave(-1500.0))
             + _response("ID01", "TSS", 50, 300.0, 500.0, 1, _wave(800.0))
             + _response("ID02", "PNS", 100, 20.0, 9.0, 1, _wave(-1000.0)))
    _write(data, lines)
    fake_record(monkeypatch, "krenn2026", data, [FILE])
    return data


def test_one_recording_per_response_in_mv_on_the_clock_of_the_stimulus(folder):
    recs = list(load_krenn2026(folder))
    assert [(r.subject, r.condition, r.info["pulse_width_us"], r.info["response"]) for r in recs] == [
        ("ID01", "PNS", 50, 1), ("ID01", "PNS", 50, 2), ("ID01", "PNS", 2000, 1), ("ID01", "TSS", 50, 1),
        ("ID02", "PNS", 100, 1)]
    r = recs[0]
    assert r.dataset == "krenn2026" and r.source == FILE and r.muscle == "SOL"
    assert r.rate_hz == 4000.0 and r.info["rate_assumed"] is False
    assert r.info["intensity_ma"] == 57.931 and r.info["stimulus"] == "PNS"
    assert r.info["stimulus_site"] == STIMULI["PNS"] and r.info["stimulus_ms"] == 0.0
    assert r.info["real_time_s"] == pytest.approx(7.272)  # the clock at the sample of 0 ms
    emg = r.series["emg"]
    assert emg.unit == "mV" and r.info["emg_unit_in_file"] == "µV"
    np.testing.assert_allclose(emg.times_ms, TIMES)
    np.testing.assert_allclose(emg.values, _wave(-2000.0) / 1000.0)
    assert emg.values.min() == pytest.approx(-2.0)
    # the responses share one grid of times, which cannot be changed through one of them
    assert np.shares_memory(recs[0].series["emg"].times_ms, recs[1].series["emg"].times_ms)
    with pytest.raises(ValueError):
        emg.times_ms[0] = 1.0
    # the measures of a run read it as they read a run
    ev = evoked_response(emg, 0.0, 10.0, stimulus_ms=r.info["stimulus_ms"])
    assert ev.amplitude == pytest.approx(2.0, rel=1e-3) and 3.0 < ev.latency_ms < 4.0
    assert set(WIDTHS_US) == {50, 100, 200, 300, 500, 700, 1000, 2000}


def test_the_filters_choose_the_responses(folder):
    assert [r.condition for r in load_krenn2026(folder, stimuli=["tss"])] == ["TSS"]
    assert [(r.subject, r.info["pulse_width_us"]) for r in load_krenn2026(folder, subjects=[2])] == [("ID02", 100)]
    got = load_krenn2026(folder, stimuli=["PNS"], subjects=["ID01"], widths_us=[50])
    assert [r.info["intensity_ma"] for r in got] == [57.931, 30.5]
    assert list(load_krenn2026(folder, widths_us=[700])) == []
    with pytest.raises(ValueError, match="PNS or TSS"):
        list(load_krenn2026(folder, stimuli=["H"]))


def test_a_missing_or_changed_file_is_named(folder):
    (folder / FILE).write_text(HEADER + "\n", encoding="utf-8")
    with pytest.raises(DatasetError, match=FILE):
        list(load_krenn2026(folder))
    (folder / FILE).unlink()
    with pytest.raises(DatasetError, match=f"missing: {FILE}"):
        list(load_krenn2026(folder))


def test_the_rows_of_a_response_out_of_order_are_joined(tmp_path, monkeypatch):
    data = tmp_path / "shuffled"
    a = _response("ID03", "PNS", 300, 10.0, 1.0, 1, _wave(-100.0))
    b = _response("ID03", "PNS", 300, 11.0, 2.0, 2, _wave(-200.0))
    _write(data, a[20:] + b + a[:20])
    fake_record(monkeypatch, "krenn2026", data, [FILE])
    (r1, r2) = load_krenn2026(data)
    np.testing.assert_allclose(r1.series["emg"].times_ms, TIMES)
    np.testing.assert_allclose(r1.series["emg"].values, _wave(-100.0) / 1000.0)
    assert r2.info["intensity_ma"] == 11.0


def test_a_broken_response_is_refused(tmp_path, monkeypatch):
    data = tmp_path / "broken"
    lines = _response("ID04", "PNS", 500, 10.0, 1.0, 1, _wave(-100.0))
    lines[5] = lines[5].replace(",10.0,", ",10.5,", 1)
    _write(data, lines)
    fake_record(monkeypatch, "krenn2026", data, [FILE])
    with pytest.raises(DatasetError, match="intensity changes"):
        list(load_krenn2026(data))
    lines = _response("ID04", "PNS", 500, 10.0, 1.0, 1, _wave(-100.0))
    del lines[7]  # a sample missing: the times are no longer on a regular grid
    _write(data, lines)
    fake_record(monkeypatch, "krenn2026", data, [FILE])
    with pytest.raises(DatasetError, match="regular grid"):
        list(load_krenn2026(data))
