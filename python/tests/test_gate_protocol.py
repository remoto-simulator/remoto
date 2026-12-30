"""The protocol of the gate of the ankle model (issue #190), section 42 of the model notes.

The gate compares the frozen model with data that took no part in its tuning, so the project needs to know
which data it has already used. The inventory of section 42.1 says it, and these tests keep it whole: a new
dataset, a new source in the validity matrix or in a calibrated scenario fails here until it has its row, and
a source of the list of the gate fails here if a value was chosen with it. The gate ran on 2026-12-30, so
its sources are compared, and not never used.
"""
import json
import re
from pathlib import Path

import pytest

REPO = Path(__file__).resolve().parents[2]
NOTES = REPO / "docs" / "model-notes" / "calibration-and-person.md"
pytestmark = pytest.mark.skipif(not NOTES.is_file(), reason="outside the repository")

CLASSES = {"tuned", "compared", "never used"}
GROUPS = {"motor pool", "nerve", "H reflex", "stretch reflex"}

# "Hug et al. (2021", "Rubinstein and Kamen (2005", "Krenn, Gordineer and Stokic (2026", "McNeil et al. 2005",
# and one author alone only with the parenthesis: "Fisher (1978"
NAME = r"[A-ZÀ-Ý][\w’'\-]+"
CITATION = re.compile(rf"({NAME})(?:(?:(?:, {NAME})*,? and (?:[a-z]+ )?{NAME}| et al\.?),? \(?| \()((?:19|20)\d\d)")


def _section(number: str) -> str:
    text = NOTES.read_text(encoding="utf-8").replace("\r\n", "\n")
    start = re.search(rf"^#+ {re.escape(number)}\.? ", text, re.M)
    assert start, f"section {number} is not in {NOTES.name}"
    level = text[start.start():].split(" ")[0]
    rest = text[start.end():]
    end = re.search(rf"^#{{1,{len(level)}}} ", rest, re.M)
    return rest[:end.start()] if end else rest


def _rows(text: str) -> list[list[str]]:
    rows = [[c.strip() for c in line.strip().strip("|").split("|")] for line in text.splitlines() if line.startswith("|")]
    return [r for r in rows if not set("".join(r)) <= set("-: ")]


def _inventory() -> list[list[str]]:
    return _rows(_section("42.1"))[1:]


def _classes(name: str, year: str) -> set[str]:
    """The classes of the rows whose first column names the source; two sources can have one name and year."""
    named = re.compile(rf"{re.escape(name)}\b[^;]*{year}")
    return {row[-1] for row in _inventory() if named.search(row[0])}


def _cited(text: str) -> set[tuple[str, str]]:
    return {(m[1], m[2]) for m in CITATION.finditer(re.sub(r"\s+", " ", text))}


def _matrix_references() -> str:
    text = (REPO / "MODEL-NOTES.md").read_text(encoding="utf-8").split("## Index of the sections")[0]
    rows = [r for r in _rows(text) if len(r) == 8]
    assert len(rows) > 100, "the validity matrix was not read"
    return "\n".join(r[2] for r in rows[1:])


def test_every_row_has_one_of_the_three_classes():
    rows = _inventory()
    assert len(rows) > 60
    assert {r[-1] for r in rows} == CLASSES


def test_every_record_of_datasets_has_its_row():
    table = "\n".join(r[0] for r in _inventory())
    records = sorted(p.stem for p in (REPO / "datasets").glob("*.md") if p.stem.lower() != "readme")
    assert len(records) >= 22
    assert [r for r in records if f"`{r}`" not in table] == []


@pytest.mark.parametrize("where", ["matrix", "profile", "calibrated"])
def test_every_source_that_was_used_is_in_the_inventory(where):
    if where == "matrix":
        text = _matrix_references()
    else:
        folder = REPO / "scenarios" / "calibrated"
        files = folder.glob("profiles/*.json") if where == "profile" else folder.glob("*.diff.json")
        # the strings as they are read, not as JSON writes them
        text = "\n".join(json.dumps(json.loads(f.read_text(encoding="utf-8")), ensure_ascii=False) for f in files)
    cited = _cited(text)
    assert cited, f"no source was read in the {where}"
    classes = {key: _classes(*key) for key in sorted(cited)}
    assert [k for k, c in classes.items() if not c] == [], f"sources of the {where} with no row in section 42.1"
    assert [k for k, c in classes.items() if c == {"never used"}] == [], f"used in the {where}, but classed never used"


def test_the_measures_of_the_gate_are_of_sources_only_compared():
    measures = _rows(_section("42.2"))
    header, measures = measures[0], [r for r in measures[1:] if r[0].isdigit()]
    group, source = header.index("Group"), header.index("Source")
    assert {m[group] for m in measures} <= GROUPS
    for m in measures:
        cited = _cited(m[source])
        assert cited, f"measure {m[0]} names no source"
        for key in cited:
            # two sources can have one name and year, and the other one may still be never used
            assert _classes(*key) - {"never used"} == {"compared"}, f"measure {m[0]}: {key} is not in the inventory as compared"
    studies = [m[source] for m in measures]
    assert max(studies.count(s) for s in studies) <= 2, "at most two measures per study"
