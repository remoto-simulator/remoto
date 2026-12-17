"""The reader of OSF 3maut on a small ``database.csv`` laid out as that of the dataset."""

from __future__ import annotations

import math

import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.osf_3maut import GROUPS, MotorUnit3maut, load_osf_3maut

from datasets_helpers import fake_record

HEADER = ("participant;group_age;sex;age;body_mass;height;bmi;mvf_ta;mvf_ta_kg;sixmwt;tug_test;mmse;steps_by_day;"
          "mu_n;brace_height;acceleration;attenuation;force_rt;force_drt;dr_rt;dr_drt;max_dr;rate_modulation;muap;"
          "delta_f;delta_fnorm")
ROWS = [
    # a unit with ΔF and no brace, one with the brace and no ΔF
    "P1;Y;F;26;58;167;20.8;38.3;0.66;;;;13908;1;;;;"
    "13.0348;11.9621;15.7755;9.0103;20.9429;5.1674;0.10416;6.2461;63.8327",
    "P1;Y;F;26;58;167;20.8;38.3;0.66;;;;13908;2;45.847;1.4514;0.1365;"
    "5.9654;6.28878;10.966;7.5839;17.2707;6.3047;0.094518;;",
    "P2;O;M;71;80;175;26.1;30.5;0.38;520;6.1;29;9000;1;;;;2.5;1.5;8;6;14;6;0.2;3.5;40",
    "P3;VO;M;84;70;170;24.2;20.0;0.29;400;8.2;27;5000;1;;;;4;3;7;5;12;5;0.15;;",
]


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


@pytest.fixture
def folder(tmp_path, monkeypatch):
    data = tmp_path / "osf-3maut"
    data.mkdir()
    (data / "database.csv").write_text("\n".join([HEADER, *ROWS]) + "\n", encoding="utf-8")
    fake_record(monkeypatch, "osf-3maut", data, ["database.csv"], absent=("R-code_PICs_aging.R", "README.txt"))
    return data


def test_one_unit_per_row_with_its_units(folder):
    units = load_osf_3maut(folder)
    assert [(u.participant, u.group, u.unit) for u in units] == [("P1", "Y", 1), ("P1", "Y", 2), ("P2", "O", 1),
                                                                  ("P3", "VO", 1)]
    first = units[0]
    assert isinstance(first, MotorUnit3maut) and first.sex == "F"
    assert first.age_years == 26.0 and first.mvt_nm == 38.3
    assert first.recruitment_threshold_pct == pytest.approx(13.0348)
    assert first.derecruitment_threshold_pct == pytest.approx(11.9621)
    assert first.recruitment_rate_hz == pytest.approx(15.7755)
    assert first.derecruitment_rate_hz == pytest.approx(9.0103)
    assert first.peak_rate_hz == pytest.approx(20.9429)
    assert first.rate_modulation_hz == pytest.approx(5.1674)
    assert first.muap_mv == pytest.approx(0.10416)
    assert first.delta_f_hz == pytest.approx(6.2461) and first.delta_f_norm_pct == pytest.approx(63.8327)
    assert first.has_delta_f and math.isnan(first.brace_height_pct)
    second = units[1]  # an empty cell is nan, never zero
    assert not second.has_delta_f and math.isnan(second.delta_f_norm_pct)
    assert second.brace_height_pct == pytest.approx(45.847)
    assert second.acceleration_hz_per_pct == pytest.approx(1.4514)
    assert second.attenuation_hz_per_pct == pytest.approx(0.1365)


def test_the_filters_choose_the_units(folder):
    assert [u.participant for u in load_osf_3maut(folder, groups=["Y"])] == ["P1", "P1"]
    assert [u.group for u in load_osf_3maut(folder, groups=["old", "very old"])] == ["O", "VO"]
    assert [u.participant for u in load_osf_3maut(folder, participants=[2, "p3"])] == ["P2", "P3"]
    assert load_osf_3maut(folder, groups=["O"], participants=["P1"]) == []
    assert set(GROUPS) == {"Y", "O", "VO"}
    with pytest.raises(ValueError, match="age group"):
        load_osf_3maut(folder, groups=["adults"])


def test_only_the_table_is_checked_and_a_change_is_named(folder):
    # the R code and the README are not under the folder, and are not needed
    assert len(load_osf_3maut(folder, check="hash")) == 4
    (folder / "database.csv").write_text(HEADER + "\n" + ROWS[0] + "\n", encoding="utf-8")
    with pytest.raises(DatasetError, match="database.csv"):
        load_osf_3maut(folder)


def test_a_missing_table_is_named(folder):
    (folder / "database.csv").unlink()
    with pytest.raises(DatasetError, match="missing: database.csv"):
        load_osf_3maut(folder)


def test_a_missing_column_is_named(tmp_path, monkeypatch):
    data = tmp_path / "other"
    data.mkdir()
    (data / "database.csv").write_text(HEADER.replace(";delta_f;", ";df;") + "\n" + ROWS[0] + "\n", encoding="utf-8")
    fake_record(monkeypatch, "osf-3maut", data, ["database.csv"])
    with pytest.raises(DatasetError, match="delta_f"):
        load_osf_3maut(data)
