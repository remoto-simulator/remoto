"""The reader of Bradford et al. (2023) on small files laid out as its fine-wire folders."""

from __future__ import annotations

from pathlib import Path

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.bradford2023 import load_bradford2023

from datasets_helpers import fake_record

HEAD = "Time,Torque,Angular Velocity,Position,Memory,fwEMG 1,fwEMG 2,fwEMG 3,fwEMG 4,Synch"
# A plateau at 10 kHz: the torque starts at the second row and the channels end before the last row,
# which holds only the target; no velocity, no position and no fourth wire.
PLATEAU = [HEAD,
           "0.0,,,,0.0,-0.01,0.5,0.02,,",
           "0.0001,9.5,,,0.0,-0.02,0.6,0.03,,1.0",
           "0.0002,10.5,,,10.0,0.01,0.7,0.04,,1.0",
           "0.0003,,,,10.0,,,,,"]
MVC = ["Time,Torque,Synch", "0.0,1.5,0.0", "0.001,49.6,0.0", "0.002,30.0,0.0"]
ISOK = ["Time,Torque,Angular Velocity,Position,Synch", "0.0,0.1,-0.3,-40.5,0.0", "0.001,12.0,29.5,-40.4,0.0",
        "0.002,15.0,30.1,-40.3,0.0"]


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _write(folder: Path, name: str, lines: list[str]) -> str:
    path = folder / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(("\r\n".join(lines) + "\r\n").encode("ascii"))  # the files end their lines with CR LF
    return name


@pytest.fixture
def folder(tmp_path, monkeypatch):
    names = [_write(tmp_path, "fwEMG/S01/S01_RAH_10_1.csv", PLATEAU),
             _write(tmp_path, "fwEMG/S01/S01_DFMVC.csv", MVC),
             _write(tmp_path, "fwEMG/S01/S01_ISOK_30.csv", ISOK),
             _write(tmp_path, "fwEMG/S03/S03_SINE_10_1.csv", PLATEAU),
             _write(tmp_path, "fwEMG/S05/S05_RAH_10_1.csv", [HEAD.replace("Torque", "1 %MVC"), *PLATEAU[1:]])]
    fake_record(monkeypatch, "bradford2023", tmp_path, names,
                absent=("fwEMG/S02/S02_RAH_10_1.csv", "hdEMG/S01/S01_RAH25_1.csv"))
    return tmp_path


def test_a_plateau_gives_each_channel_where_it_has_values(folder):
    (rec,) = load_bradford2023(folder, subjects=[1], tasks=["RAH"])
    assert (rec.subject, rec.muscle, rec.condition) == ("S01", "TA", "RAH 10% MVC")
    assert rec.source == "fwEMG/S01/S01_RAH_10_1.csv" and rec.rate_hz == 10000.0
    assert rec.info["level_pct"] == 10 and rec.info["trial"] == 1 and rec.info["speed_deg_s"] is None
    assert sorted(rec.series) == ["emg1", "emg2", "emg3", "synch", "target", "torque"]  # no empty column
    tq = rec.series["torque"]
    np.testing.assert_array_equal(tq.values, [9.5, 10.5])
    np.testing.assert_allclose(tq.times_ms, [0.1, 0.2])
    assert tq.unit == "% MVC" and rec.info["torque_unit"] == "% MVC"
    assert rec.series["target"].values.size == 4 and rec.series["target"].unit == "% MVC"
    emg = rec.series["emg1"]
    assert emg.unit == "mV" and emg.output.element == "emg" and emg.values.size == 3
    np.testing.assert_allclose(emg.times_ms, [0.0, 0.1, 0.2])
    assert rec.info["columns"]["emg1"] == "fwEMG 1" and rec.info["columns"]["torque"] == "Torque"


def test_the_torque_is_in_newton_metres_in_the_maximal_and_isokinetic_files(folder):
    mvc, iso = load_bradford2023(folder, subjects=["S01"], tasks=["DFMVC", "ISOK"])
    assert mvc.condition == "DFMVC" and mvc.rate_hz == 1000.0
    assert mvc.series["torque"].unit == "N·m" and sorted(mvc.series) == ["synch", "torque"]
    np.testing.assert_allclose(mvc.series["torque"].times_ms, [0.0, 1.0, 2.0])
    assert iso.condition == "ISOK 30°/s" and iso.info["speed_deg_s"] == 30 and iso.info["level_pct"] is None
    assert iso.series["velocity"].unit == "°/s" and iso.series["position"].unit == "°"
    np.testing.assert_array_equal(iso.series["velocity"].values, [-0.3, 29.5, 30.1])


def test_the_torque_named_by_its_percentage_is_the_torque(folder):
    (rec,) = load_bradford2023(folder, subjects=[5])
    assert rec.info["columns"]["torque"] == "1 %MVC"
    np.testing.assert_array_equal(rec.series["torque"].values, [9.5, 10.5])


def test_the_filters_choose_the_files_in_the_order_of_their_names(folder):
    def sources(**chosen):
        return [r.source.rsplit("/", 1)[-1] for r in load_bradford2023(folder, **chosen)]

    assert sources(subjects=["s01"]) == ["S01_DFMVC.csv", "S01_ISOK_30.csv", "S01_RAH_10_1.csv"]
    assert sources(subjects=[1, 3, 5], levels=[10]) == ["S01_RAH_10_1.csv", "S03_SINE_10_1.csv", "S05_RAH_10_1.csv"]
    assert sources(subjects=[1], speeds=[30]) == ["S01_ISOK_30.csv"]
    assert sources(subjects=[1], speeds=[90]) == []
    assert sources(subjects=[3], tasks=["sine"]) == ["S03_SINE_10_1.csv"]
    with pytest.raises(ValueError, match="tasks"):
        sources(tasks=["MVC"])


def test_a_missing_file_is_named_and_the_other_files_are_not_needed(folder):
    with pytest.raises(DatasetError, match="S02_RAH_10_1.csv"):
        list(load_bradford2023(folder, subjects=[2]))
    with pytest.raises(DatasetError, match="S02_RAH_10_1.csv"):
        list(load_bradford2023(folder, tasks=["RAH"]))
    # the HD-EMG file of the record is absent, and no reading of the fine wires needs it
    assert len(list(load_bradford2023(folder, subjects=[1, 3, 5]))) == 5


def test_a_file_that_is_not_a_table_of_numbers_is_refused(tmp_path, monkeypatch):
    names = [_write(tmp_path, "fwEMG/S01/S01_RAH_10_1.csv", [HEAD, "0.0,1.0,x,,,,,,,"]),
             _write(tmp_path, "fwEMG/S01/S01_RAH_25_1.csv", ["Time,Torque,Force", "0.0,1.0,2.0"])]
    fake_record(monkeypatch, "bradford2023", tmp_path, names)
    with pytest.raises(DatasetError, match="not a table of numbers"):
        list(load_bradford2023(tmp_path, levels=[10]))
    with pytest.raises(DatasetError, match="Force"):
        list(load_bradford2023(tmp_path, levels=[25]))
