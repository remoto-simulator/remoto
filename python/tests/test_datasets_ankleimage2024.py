"""The reader of AnkleImage on small MAT files laid out as tasks 1 and 2 of the archive."""

from __future__ import annotations

import io
from pathlib import Path

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.ankleimage2024 import load_ankleimage2024

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _mat(path: Path, **variables) -> str:
    path.parent.mkdir(parents=True, exist_ok=True)
    buf = io.BytesIO()
    scipy_io.savemat(buf, variables, do_compression=True)
    path.write_bytes(buf.getvalue())
    return path.as_posix()


def _channels(n: int, *, target: bool = False) -> dict:
    ramp = np.linspace(0.0, 2.0, n)[:, None]
    return {"emg_1": np.full((n, 1), 0.01), "emg_2": np.full((n, 1), -0.01), "loadcell_left": np.zeros((n, 1)),
            "loadcell_right": np.hstack([ramp, np.full((n, 1), 1.2)]) if target else ramp,
            "trig": np.zeros((n, 1), dtype=np.uint8)}


@pytest.fixture
def folder(tmp_path, monkeypatch):
    root = tmp_path / "ScientificData"
    names = [
        # task 1, A01: 7 s at 1 kHz, with its time; the underscore makes the angle negative
        _mat(root / "Task 1/Sub_A01/angle_5_trial1.mat", **_channels(7001), time=np.arange(7001) / 1000.0,
             PA_ima1=np.ones((3, 1))),
        _mat(root / "Task 1/Sub_A01/angle5_trial1.mat", **_channels(7001), time=np.arange(7001) / 1000.0),
        # task 1, A02: no time, 10 s at the rate assumed
        _mat(root / "Task 1/Sub_A02/A02_angle_0_trial2_dorsiflex.mat", **_channels(10001)),
        # task 2: 110,001 samples, no time, a second column of the load cell (the target)
        _mat(root / "Task 2/Sub_A03/angle10_trial3.mat", **_channels(110001, target=True)),
        _mat(root / "Task 2/Sub_A03/nonisometric.mat", **_channels(110001, target=True)),
    ]
    names = [n.split("ScientificData/", 1)[1] for n in names]
    fake_record(monkeypatch, "ankleimage2024", root, names,
                absent=("Task 2/Sub_A04/angle0_trial1.mat",
                        "Task 1/Manual labeling/A01_results_PA and normalization.xlsx"))
    return tmp_path


def test_a_trial_gives_the_load_cells_and_the_emg_in_volts(folder):
    (rec,) = load_ankleimage2024(folder, tasks=[1], subjects=["A01"], angles=[-5])
    assert (rec.subject, rec.muscle, rec.condition) == ("A01", "TA", "dorsiflexion -5°")
    assert rec.source == "Task 1/Sub_A01/angle_5_trial1.mat"
    assert rec.info["angle_deg"] == -5 and rec.info["trial"] == 1 and rec.info["suffix"] is None
    assert rec.rate_hz == 1000.0 and rec.info["rate_assumed"] is False and rec.info["samples"] == 7001
    assert sorted(rec.series) == ["emg1", "emg2", "loadcell_left", "loadcell_right", "trig"]
    cell = rec.series["loadcell_right"]
    assert cell.unit == "V" and cell.values.size == 7001 and cell.values[-1] == 2.0
    np.testing.assert_allclose(cell.times_ms[[0, 1, -1]], [0.0, 1.0, 7000.0])
    assert rec.series["emg1"].unit == "V" and rec.series["emg1"].output.element == "emg"
    assert rec.series["trig"].unit == ""


def test_the_rate_is_assumed_where_the_file_has_no_time(folder):
    a02, = load_ankleimage2024(folder, subjects=[2])
    assert a02.info["angle_deg"] == 0 and a02.info["trial"] == 2 and a02.condition == "dorsiflexion +0°"
    assert a02.rate_hz == 1000.0 and a02.info["rate_assumed"] is True
    long, _ = load_ankleimage2024(folder, tasks=[2], subjects=[3])
    assert long.muscle == "triceps surae" and long.condition == "plantar flexion +10°"
    assert long.rate_hz == 10000.0 and long.info["rate_assumed"] is True
    np.testing.assert_allclose(long.series["loadcell_right"].times_ms[-1], 11000.0)
    np.testing.assert_array_equal(long.series["target"].values[:3], [1.2, 1.2, 1.2])


def test_the_filters_choose_the_files_in_the_order_of_their_names(folder):
    def files(**chosen):
        return [r.info["file"] for r in load_ankleimage2024(folder, **chosen)]

    assert files(tasks=[1], subjects=[1]) == ["angle5_trial1.mat", "angle_5_trial1.mat"]
    assert files(tasks=[1], angles=[0, 5]) == ["angle5_trial1.mat", "A02_angle_0_trial2_dorsiflex.mat"]
    assert files(subjects=["a03"]) == ["angle10_trial3.mat", "nonisometric.mat"]
    assert files(subjects=["A03"], angles=[10]) == ["angle10_trial3.mat"]  # the file without an angle is left out
    (non,) = [r for r in load_ankleimage2024(folder, subjects=[3]) if r.info["angle_deg"] is None]
    assert non.condition == "plantar flexion, not isometric"


def test_a_missing_file_is_named(folder):
    with pytest.raises(DatasetError, match="Sub_A04/angle0_trial1.mat"):
        list(load_ankleimage2024(folder, tasks=[2]))
    assert len(list(load_ankleimage2024(folder, tasks=[1]))) == 3  # the spreadsheet of results is not needed
