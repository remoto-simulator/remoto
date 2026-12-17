"""The reader of Hug et al. (2021) on small files laid out as its zips."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto.datasets import DatasetError, load_hug2021

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _mat(**variables) -> bytes:
    buf = io.BytesIO()
    scipy_io.savemat(buf, variables)
    return buf.getvalue()


def _cell(*units) -> np.ndarray:
    c = np.empty((1, len(units)), dtype=object)
    for i, u in enumerate(units):
        c[0, i] = np.asarray(u, dtype=float)
    return c


@pytest.fixture
def raw(tmp_path, monkeypatch):
    force = np.linspace(0.0, 1.0, 50)
    with zipfile.ZipFile(tmp_path / "Raw_S1_to_S6.zip", "w") as z:
        z.writestr("S1/AB_10_GM.mat", _mat(MUPulses=_cell([1, 2049], [1025]), fsamp=2048.0, ref_signal=force,
                                            PNR=np.array([30.0, 28.5]), startSIGInt=1.0, stopSIGInt=20.0))
        z.writestr("S1/AB_10_GLl.mat", _mat(MUPulses=_cell([3, 5, 7]), fsamp=2048.0, ref_signal=force, PNR=31.0))
        z.writestr("S1/AB_ToeNeutral_SOL.mat", _mat(MUPulses=_cell([1]), fsamp=2048.0, ref_signal=force, PNR=29.0))
        z.writestr("S1/.DS_Store", b"x")
        z.writestr("__MACOSX/S1/._AB_10_GM.mat", b"junk")
    fake_record(monkeypatch, "hug2021jap", tmp_path, ["Raw_S1_to_S6.zip"],
                absent=("Raw_S7_to_S12.zip", "Raw_S13_to_S18.zip"))
    return tmp_path


def test_raw_files_give_trains_in_ms_and_the_force_not_calibrated(raw):
    recs = list(load_hug2021(raw, subjects=[1], conditions=["10% MVC"]))
    assert [(r.subject, r.muscle, r.condition) for r in recs] == [("S1", "GL", "10% MVC"), ("S1", "GM", "10% MVC")]
    gm = recs[1]
    assert gm.rate_hz == 2048.0 and gm.source == "Raw_S1_to_S6.zip:S1/AB_10_GM.mat"
    np.testing.assert_allclose(gm.spikes.trains[0], [0.0, 1000.0])
    np.testing.assert_allclose(gm.spikes.trains[1], [500.0])
    assert gm.series["force"].unit == "counts" and gm.info["force_calibrated"] is False
    np.testing.assert_allclose(gm.series["force"].times_ms[:2], [0.0, 1000.0 / 2048.0])
    np.testing.assert_allclose(gm.info["pnr_db"], [30.0, 28.5])
    assert gm.info["decomposed_s"] == (1.0, 20.0)
    gl = recs[0]  # one unit only: squeeze_me gives its vector, which is one unit, not three
    assert len(gl.spikes.trains) == 1 and gl.spikes.trains[0].size == 3


def test_the_filters_choose_the_recordings(raw):
    assert [r.condition for r in load_hug2021(raw, subjects=[1], muscles=["SOL"])] == ["ToeNeutral"]
    with pytest.raises(DatasetError, match="Raw_S13_to_S18.zip"):
        list(load_hug2021(raw))  # every subject: the three zips
    assert list(load_hug2021(raw, subjects=[1], muscles=["GM"], conditions=["30% MVC"])) == []


def test_a_missing_zip_is_named(raw):
    with pytest.raises(DatasetError, match="Raw_S7_to_S12.zip"):
        list(load_hug2021(raw, subjects=[7]))


def test_the_coherence_files_assume_the_rate(tmp_path, monkeypatch):
    firings = np.zeros((2, 4096))
    firings[0, [0, 2048]] = 1
    firings[1, 1024] = 1
    with zipfile.ZipFile(tmp_path / "IntraCoH.zip", "w") as z:
        z.writestr("S3_SOL_cleaned_ToeNeutral_intraCOH.mat", _mat(firings_new=firings, ref_signal_new=np.ones((1, 4096))))
        z.writestr("__MACOSX/._S3_SOL_cleaned_ToeNeutral_intraCOH.mat", b"junk")
    fake_record(monkeypatch, "hug2021jap", tmp_path, ["IntraCoH.zip"])
    (rec,) = load_hug2021(tmp_path, part="coherence")
    assert (rec.subject, rec.muscle, rec.condition) == ("S3", "SOL", "ToeNeutral")
    assert rec.info["rate_assumed"] is True and rec.rate_hz == 2048.0
    np.testing.assert_allclose(rec.spikes.trains[0], [0.0, 1000.0])
    assert rec.series["force"].values.size == 4096
