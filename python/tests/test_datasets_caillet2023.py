"""The reader of Caillet et al. (2023) on small files laid out as its zip, or as a copy extracted from it."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.caillet2023 import ZIP, load_caillet2023

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")

INNER = "Supplementary_data/PROCESSED_256_CHANNELS/"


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


FORCE = np.concatenate([np.zeros(10), np.linspace(0.0, 1.0, 20), np.ones(10)])
SIG = np.empty((2, 1), dtype=object)
SIG[0, 0], SIG[1, 0] = np.zeros(40), np.zeros(40)
MERGED = {  # the files of Final_datasets_4_64
    "S1_30MVC.mat": _mat(MUPulses=_cell([1, 2049], [1025, 3073]), PNR=np.array([[30.0, 27.5]]), fsamp=2048.0,
                         ref_signal=FORCE, SIG=SIG),
    "S2_30MVC.mat": _mat(MUPulses=_cell([5, 7, 9]), PNR=31.0, fsamp=2048.0, ref_signal=-FORCE, SIG=SIG),
    "S1_50MVC.mat": _mat(MUPulses=_cell([3], [4], [5]), PNR=np.array([[29.0, 30.0, 31.0]]), fsamp=2048.0,
                         ref_signal=FORCE, SIG=SIG),
}
# Final_datasets_256 has files of the same names, which are other files
TOGETHER = _mat(MUPulses=_cell([11], [12], [13], [14]), PNR=np.ones((1, 4)), fsamp=2048.0, ref_signal=FORCE)


def _write_zip(folder):
    with zipfile.ZipFile(folder / ZIP, "w") as z:
        z.writestr("Supplementary_data/README.docx", b"docx")
        z.writestr("Supplementary_data/functions/plot_spike_trains.py", b"raise SystemExit('never run')")
        # the copy of Final_datasets_256 first: fake_record keeps the last member of a name
        z.writestr(INNER + "Final_datasets_256/S1_30MVC.mat", TOGETHER)
        for name, data in MERGED.items():
            z.writestr(INNER + "Final_datasets_4_64/" + name, data)
        z.writestr("__MACOSX/" + INNER + "Final_datasets_4_64/._S1_30MVC.mat", b"junk")


@pytest.fixture
def zipped(tmp_path, monkeypatch):
    _write_zip(tmp_path)
    fake_record(monkeypatch, "caillet2023", tmp_path, [ZIP, *MERGED], absent=("S3_30MVC.mat",))
    return tmp_path


def _extract(folder, names=MERGED):
    inner = folder / "Caillet_et_al_2023_supplementary_data" / "Supplementary_data" / "PROCESSED_256_CHANNELS"
    (inner / "Final_datasets_4_64").mkdir(parents=True)
    for name in names:
        (inner / "Final_datasets_4_64" / name).write_bytes(MERGED[name])
    return inner


def test_the_merged_grids_are_read_from_the_zip(zipped):
    recs = list(load_caillet2023(zipped, subjects=[1, 2]))  # the record has S3 too, not in the zip
    assert [(r.subject, r.muscle, r.condition) for r in recs] == [("S1", "TA", "30% MVC"), ("S2", "TA", "30% MVC"),
                                                                  ("S1", "TA", "50% MVC")]
    s1 = recs[0]
    assert s1.source == f"{ZIP}:{INNER}Final_datasets_4_64/S1_30MVC.mat"
    assert s1.rate_hz == 2048.0 and s1.info["rate_assumed"] is False and s1.info["folder"] == "Final_datasets_4_64"
    assert len(s1.spikes.trains) == 2  # not the four units of Final_datasets_256
    np.testing.assert_allclose(s1.spikes.trains[0], [0.0, 1000.0])  # samples counted from 1
    np.testing.assert_allclose(s1.spikes.trains[1], [500.0, 1500.0])
    np.testing.assert_allclose(s1.info["pnr_db"], [30.0, 27.5])
    force = s1.series["force"]
    assert force.unit == "a.u." and s1.info["force_calibrated"] is False and s1.info["level_pct"] == 30.0
    np.testing.assert_allclose(force.values, FORCE)
    np.testing.assert_allclose(force.times_ms[:2], [0.0, 1000.0 / 2048.0])
    s2 = recs[1]  # one unit only: squeeze_me gives its vector, which is one unit, not three
    assert len(s2.spikes.trains) == 1 and s2.spikes.trains[0].size == 3
    np.testing.assert_allclose(s2.series["force"].values, -FORCE)  # as in the file: the sign is not changed
    assert len(recs[2].spikes.trains) == 3


def test_the_filters_choose_the_files(zipped):
    assert [(r.subject, r.condition) for r in load_caillet2023(zipped, subjects=[2])] == [("S2", "30% MVC")]
    assert [(r.subject, r.condition) for r in load_caillet2023(zipped, conditions=["50% MVC"])] == [("S1", "50% MVC")]
    assert list(load_caillet2023(zipped, subjects=[1], conditions=["40% MVC"])) == []


def test_a_missing_file_is_named_and_only_what_is_read_is_checked(zipped):
    with pytest.raises(DatasetError, match="missing: S3_30MVC.mat"):
        list(load_caillet2023(zipped, subjects=[3]))
    with pytest.raises(DatasetError, match="S3_30MVC.mat"):
        list(load_caillet2023(zipped))  # every file of the record
    assert len(list(load_caillet2023(zipped, subjects=[1, 2]))) == 3


def test_an_extracted_copy_is_read_where_the_same_names_are_in_other_folders(tmp_path, monkeypatch):
    inner = _extract(tmp_path)
    fake_record(monkeypatch, "caillet2023", tmp_path, list(MERGED), absent=(ZIP,))
    (inner / "Final_datasets_256").mkdir()
    (inner / "Final_datasets_256" / "S1_30MVC.mat").write_bytes(TOGETHER)
    recs = list(load_caillet2023(tmp_path, subjects=[1], conditions=["30% MVC"]))
    assert [r.source for r in recs] == ["S1_30MVC.mat"] and len(recs[0].spikes.trains) == 2


def test_the_extracted_copy_comes_before_the_zip(tmp_path, monkeypatch):
    _write_zip(tmp_path)
    fake_record(monkeypatch, "caillet2023", tmp_path, [ZIP, *MERGED])
    _extract(tmp_path, ["S2_30MVC.mat"])
    sources = [r.source for r in load_caillet2023(tmp_path, conditions=["30% MVC"])]
    assert sources == [f"{ZIP}:{INNER}Final_datasets_4_64/S1_30MVC.mat", "S2_30MVC.mat"]


def test_a_changed_file_is_named(tmp_path, monkeypatch):
    inner = _extract(tmp_path)
    fake_record(monkeypatch, "caillet2023", tmp_path, list(MERGED))
    path = inner / "Final_datasets_4_64" / "S2_30MVC.mat"
    data = bytearray(path.read_bytes())
    data[-1] ^= 1  # the same size, another hash: found as it is read
    path.write_bytes(bytes(data))
    with pytest.raises(DatasetError, match="changed: S2_30MVC.mat"):
        list(load_caillet2023(tmp_path, subjects=[2]))
    assert len(list(load_caillet2023(tmp_path, subjects=[2], check="size"))) == 1
    path.write_bytes(bytes(data) + b"x")  # another size: found before anything is read
    with pytest.raises(DatasetError, match="changed: S2_30MVC.mat"):
        list(load_caillet2023(tmp_path, subjects=[2], check="size"))
