"""The reader of Crouzier et al. on small spreadsheets laid out as theirs: one sheet, a header, one
row per person, and notes on the columns below the data."""

from __future__ import annotations

import io
import zipfile
from pathlib import Path
from xml.sax.saxutils import escape

import pytest

from pyremoto.datasets import DatasetError
from pyremoto.datasets.crouzier import load_crouzier

from datasets_helpers import fake_record

NOTES = [[], [], ["FILE NAME: a note"], ["COLUMN HEADING:"], ["Subject#: the number of the person"]]


def _ref(column: int, row: int) -> str:
    letters = ""
    column += 1
    while column:
        column, rest = divmod(column - 1, 26)
        letters = chr(65 + rest) + letters
    return f"{letters}{row}"


def _xlsx(rows: list[list], sheet: str = "Feuil1") -> bytes:
    """A workbook of one sheet, its texts in the shared strings, as Excel writes them."""
    ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    strings: list[str] = []
    xml_rows = []
    for r, row in enumerate(rows, start=1):
        cells = []
        for c, v in enumerate(row):
            if v is None:
                continue
            if isinstance(v, str):
                strings.append(v)
                cells.append(f'<c r="{_ref(c, r)}" t="s"><v>{len(strings) - 1}</v></c>')
            else:
                cells.append(f'<c r="{_ref(c, r)}"><v>{v!r}</v></c>')
        xml_rows.append(f'<row r="{r}">{"".join(cells)}</row>')
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        z.writestr("xl/worksheets/sheet1.xml",
                   f'<worksheet xmlns="{ns}"><sheetData>{"".join(xml_rows)}</sheetData></worksheet>')
        z.writestr("xl/workbook.xml", f'<workbook xmlns="{ns}" xmlns:r="{rel}"><sheets>'
                                      f'<sheet name="{sheet}" sheetId="1" r:id="rId1"/></sheets></workbook>')
        z.writestr("xl/_rels/workbook.xml.rels",
                   '<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">'
                   '<Relationship Id="rId1" Target="worksheets/sheet1.xml" Type="x"/></Relationships>')
        z.writestr("xl/sharedStrings.xml",
                   f'<sst xmlns="{ns}">' + "".join(f"<si><t>{escape(s)}</t></si>" for s in strings) + "</sst>")
    return buf.getvalue()


MUSCLES = ("GM", "GL", "SOL")
RAMP = (10, 20, 70)  # the spreadsheet has every 10% from 10 to 70; three are enough here


def _activation(subject: int) -> list:
    hold = [subject + i / 10 for i in range(3)]
    ramp = [lv + subject + i / 10 for lv in RAMP for i in range(3)]
    return [float(subject), "F" if subject % 2 else "M", *hold, *ramp]


SHEETS = {
    "Dryad_Muscle_Activation.xlsx": [
        ["Subject #", "Gender", *[f"{m}_20%_hold (% max)" for m in MUSCLES],
         *[f"{m}_{lv}%_during_ramp (% max)" for lv in RAMP for m in MUSCLES]],
        _activation(1), _activation(2), _activation(3), *NOTES],
    "Dryad_EMG_Reliability.xlsx": [
        ["Subject #", "Gender", *[f"Session{s}_{m}_20%_hold (% max)" for s in (1, 2) for m in MUSCLES],
         "ICC_GM", "ICC_GL", "ICC_SOL"],
        [1.0, "F", 11.0, 12.0, 13.0, 21.0, 22.0, 23.0, 0.8, 0.8, 0.8], [2.0, "M", 1.0, 2.0, 3.0, 4.0, 5.0, 6.0],
        [3.0, "F", 1.0, 2.0, 3.0, 4.0, 5.0, 6.0], *NOTES],
    "Dryad_Torque.xlsx": [["Subject #", "Gender", "Max_torque (N.m)"], [1.0, "F", 101.5], [2.0, "M", 150.25],
                          [3.0, "F", 90.0], *NOTES],
    "Dryad_Muscle_Architecture.xlsx": [
        ["Subject #", "Gender", *[f"Volume_{m} (mm3)" for m in MUSCLES],
         *[f"Fascicle_length_{m} (cm)" for m in MUSCLES], *[f"Pennation_angle_{m} (°)" for m in MUSCLES],
         *[f"PCSA_{m} (cm2)" for m in MUSCLES]],
        [1.0, "F", 2e5, 1e5, 4e5, 5.0, 6.0, 3.0, 20.0, 12.0, 25.0, 40.0, 20.0, 100.0],
        [2.0, "M", *[1.0] * 12], [3.0, "F", *[2.0] * 12], *NOTES],
    "Dryad_Demographics.xlsx": [
        ["Subject #", "Date of inclusion", "Age", "Gender", "Weight (kg)", "Height (cm)", "Tested leg"],
        [1.0, 40000.0, 30.0, "F", 60.0, 170.0, "R"], [2.0, 40001.0, 31.0, "M", 70.0, 180.0, "R"],
        [3.0, 40002.0, 32.0, "F", 55.0, 160.0, "R"], *NOTES],
}


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


@pytest.fixture
def folder(tmp_path, monkeypatch):
    for name, rows in SHEETS.items():
        (tmp_path / name).write_bytes(_xlsx(rows))
    fake_record(monkeypatch, "crouzier", tmp_path, list(SHEETS), absent=("README_for_Dryad_Torque.rtf",))
    return tmp_path


def test_every_part_is_read_with_its_units(folder):
    people = load_crouzier(folder)
    assert [p.subject for p in people] == [1, 2, 3] and [p.sex for p in people] == ["F", "M", "F"]
    one = people[0]
    assert one.hold == {20: {"GM": 1.0, "GL": 1.1, "SOL": 1.2}}
    assert list(one.ramp) == [10, 20, 70] and one.ramp[70] == {"GM": 71.0, "GL": 71.1, "SOL": 71.2}
    assert one.sessions == ({"GM": 11.0, "GL": 12.0, "SOL": 13.0}, {"GM": 21.0, "GL": 22.0, "SOL": 23.0})
    assert one.max_torque_nm == 101.5
    assert one.volume_mm3 == {"GM": 2e5, "GL": 1e5, "SOL": 4e5} and one.pcsa_cm2["SOL"] == 100.0
    assert one.fascicle_length_cm["GL"] == 6.0 and one.pennation_deg["SOL"] == 25.0
    assert (one.age_years, one.mass_kg, one.height_cm, one.leg) == (30.0, 60.0, 170.0, "R")
    assert one.sources == list(SHEETS)


def test_only_the_parts_asked_for_are_read_and_checked(folder):
    (folder / "Dryad_Torque.xlsx").unlink()
    people = load_crouzier(folder, parts=["activation"], subjects=[2, 3])
    assert [p.subject for p in people] == [2, 3]
    assert people[0].ramp[10] == {"GM": 12.0, "GL": 12.1, "SOL": 12.2}
    assert people[0].max_torque_nm is None and people[0].sessions is None and people[0].age_years is None
    assert people[0].sources == ["Dryad_Muscle_Activation.xlsx"]
    (three,) = load_crouzier(folder, parts=["demographics"], subjects=[3])  # Gender is its fourth column
    assert three.sex == "F" and three.hold is None and three.height_cm == 160.0


def test_a_missing_spreadsheet_is_named(folder):
    (folder / "Dryad_Torque.xlsx").unlink()
    with pytest.raises(DatasetError, match="Dryad_Torque.xlsx"):
        load_crouzier(folder, parts=["torque"])
    with pytest.raises(ValueError, match="parts"):
        load_crouzier(folder, parts=["emg"])


def test_a_spreadsheet_without_its_columns_is_refused(tmp_path, monkeypatch):
    (tmp_path / "Dryad_Torque.xlsx").write_bytes(_xlsx([["Subject #", "Gender", "Torque"], [1.0, "F", 3.0]]))
    (tmp_path / "Dryad_Muscle_Activation.xlsx").write_bytes(_xlsx([["Subject", "Gender"], [1.0, "F"]]))
    fake_record(monkeypatch, "crouzier", tmp_path, ["Dryad_Torque.xlsx", "Dryad_Muscle_Activation.xlsx"])
    with pytest.raises(DatasetError, match="Max_torque"):
        load_crouzier(tmp_path, parts=["torque"])
    with pytest.raises(DatasetError, match="Subject #"):
        load_crouzier(tmp_path, parts=["activation"])
