"""The reader of Avrillon et al. (2024) on small files laid out as the MUedit files of its record."""

from __future__ import annotations

import io

import numpy as np
import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.avrillon2024 import common_share, load_avrillon2024, merge_grids

from datasets_helpers import fake_record

scipy_io = pytest.importorskip("scipy.io")

RATE = 2048.0


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _name(level: int) -> str:
    return f"S1_{level}_DF.otb+_decomp.mat_edited.mat"


def _cell(items) -> np.ndarray:
    c = np.empty((1, len(items)), dtype=object)
    for i, x in enumerate(items):
        c[0, i] = x
    return c


def _units(*units) -> np.ndarray:
    return _cell([np.asarray(u, dtype=float) for u in units])


# a regular unit, seen by grid 1, and seen by grid 2 three samples later with a spike missed and one
# added (a higher CV of its intervals): the same unit, removed from grid 2
REGULAR = np.arange(1, 20001, 205)
LATE = np.sort(np.r_[REGULAR[::2] + 3, REGULAR[1::2][:-5] + 3, 777])
OTHER = np.arange(50, 20001, 160)
SPARSE = np.array([1100, 1500, 2600, 3500])  # a unit of its own, alone in its grid


def _file(level: int, grids) -> bytes:
    n = 20480
    target = np.clip(np.r_[np.linspace(0, level, n // 2), np.linspace(level, 0, n // 2)] * 2, 0, level)
    buf = io.BytesIO()
    scipy_io.savemat(buf, {
        "signal": {"fsamp": RATE, "path": target + 0.1, "target": target, "data": np.zeros((3, 8)), "ngrid": 4},
        "edition": {"Distimeclean": _cell(grids), "silval": np.zeros((1, 4))},
        "parameters": {"duplicatesthresh": 0.3, "pathname": "", "filename": ""},
    })
    return buf.getvalue()


@pytest.fixture
def folder(tmp_path, monkeypatch):
    (tmp_path / _name(10)).write_bytes(_file(10, [_units(REGULAR, OTHER), _units(LATE), _units(SPARSE),
                                                   _units()]))
    (tmp_path / _name(30)).write_bytes(_file(30, [_units(REGULAR), _units(OTHER), _units(), _units()]))
    fake_record(monkeypatch, "avrillon2024", tmp_path, [_name(10), _name(30)], absent=(_name(80),))
    return tmp_path


def test_the_units_of_the_four_grids_with_each_unit_once(folder):
    rec = next(iter(load_avrillon2024(folder, conditions=["10% MVC"])))
    assert (rec.dataset, rec.subject, rec.muscle, rec.condition) == ("avrillon2024", "S1", "TA", "10% MVC")
    assert rec.source == _name(10) and rec.rate_hz == RATE and rec.info["rate_assumed"] is False
    assert rec.info["units_per_grid"] == [2, 1, 1, 0]
    assert len(rec.spikes.trains) == 3 and list(rec.info["grid"]) == [1, 1, 3]
    ((kept, removed, share),) = rec.info["duplicates"]
    assert kept == (1, 1) and removed == (2, 1) and share > 0.9 and rec.info["duplicates_threshold"] == 0.3
    np.testing.assert_allclose(rec.spikes.trains[0], (REGULAR - 1) * 1000.0 / RATE)  # samples counted from 1
    np.testing.assert_allclose(rec.spikes.trains[2], (SPARSE - 1) * 1000.0 / RATE)
    force, target = rec.series["force"], rec.series["target"]
    assert force.unit == target.unit == "% MVC" and rec.info["force_calibrated"] is True
    assert target.values.max() == 10.0 and rec.info["level_pct"] == 10.0
    np.testing.assert_allclose(force.values - target.values, 0.1)
    np.testing.assert_allclose(force.times_ms[:2], [0.0, 1000.0 / RATE])


def test_the_duplicates_can_be_kept(folder):
    rec = next(iter(load_avrillon2024(folder, conditions=["10% MVC"], duplicates="keep")))
    assert len(rec.spikes.trains) == 4 and list(rec.info["grid"]) == [1, 1, 2, 3] and rec.info["duplicates"] == []
    with pytest.raises(ValueError):
        next(iter(load_avrillon2024(folder, conditions=["10% MVC"], duplicates="merge")))


def test_the_filters_choose_the_files_and_a_missing_one_is_named(folder):
    assert [r.condition for r in load_avrillon2024(folder, conditions=["30% MVC"])] == ["30% MVC"]
    assert list(load_avrillon2024(folder, conditions=["20% MVC"])) == []
    with pytest.raises(DatasetError, match="S1_80_DF"):
        list(load_avrillon2024(folder))  # every file of the record
    with pytest.raises(DatasetError, match="S1_80_DF"):
        list(load_avrillon2024(folder, conditions=["80% MVC"]))


def test_a_changed_file_is_named(folder):
    (folder / _name(30)).write_bytes(_file(30, [_units(REGULAR), _units(), _units(), _units()]))
    with pytest.raises(DatasetError, match="changed: S1_30_DF"):
        list(load_avrillon2024(folder, conditions=["30% MVC"]))


def test_the_share_of_common_discharges():
    a = np.arange(0, 10000, 100.0)
    assert common_share(a, a) == 1.0
    assert common_share(a, a + 7) == 1.0  # within the lags tried
    assert common_share(a, a + 50) == 0.0
    assert common_share(a, a[::4] + 1) == 1.0  # the share of the unit with fewer discharges
    assert common_share(a, np.array([])) == 0.0
    jittered = a + np.where(np.arange(a.size) % 2, 3, 0)
    assert common_share(a, jittered) == pytest.approx(0.5)


def test_merge_grids_keeps_the_regular_unit_and_leaves_a_grid_alone():
    a = np.arange(0, 10000, 100.0)
    irregular = np.sort(np.r_[a[:-3] + 1, 4321.0])
    kept, pairs = merge_grids([[irregular], [a], [np.array([50.0, 3333.0, 7777.0])]])
    assert kept == [(1, 0), (2, 0)] and pairs[0][:2] == ((1, 0), (0, 0))
    kept, pairs = merge_grids([[a, a + 1]])  # the same grid: never merged
    assert kept == [(0, 0), (0, 1)] and pairs == []
