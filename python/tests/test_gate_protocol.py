"""The protocol of the gate of the ankle model (issue #190), section 42 of the model notes.

The gate compares the frozen model with data that took no part in its tuning, so the project needs to know
which data it has already used. The inventory of section 42.1 says it, and these tests keep it whole: a new
dataset, a new source in the validity matrix or in a calibrated scenario fails here until it has its row, and
a source of the list of the gate fails here if a value was chosen with it. The gate ran on 2026-12-30, so
its sources are compared, and not never used. Section 42.6 has the list of the second gate, which did not run: its
sources are never used, and its intervals and its chances are computed again here.
"""
import json
import re
from itertools import product
from math import comb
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


def _tables(number: str) -> dict[str, list[dict[str, str]]]:
    """The tables of a section, each by its first two headers, with its rows as dictionaries."""
    tables, block = {}, []
    for line in _section(number).splitlines() + [""]:
        if line.startswith("|"):
            block.append(line)
        elif block:
            header, *rows = _rows("\n".join(block))
            tables[" / ".join(header[:2])] = [dict(zip(header, row)) for row in rows]
            block = []
    return tables


def _second_gate() -> list[dict[str, str]]:
    return _tables("42.6")["# / Group"]


def _number(cell: str) -> float:
    return float(re.match(r"\d+(?:\.\d+)?", cell)[0])


def test_the_list_of_the_second_gate_has_only_sources_never_used():
    measures = _second_gate()
    assert [m["#"] for m in measures] == [str(n) for n in range(13, 25)], "the numbers go on from the first gate"
    assert {m["Group"] for m in measures} == GROUPS
    reserves = _tables("42.6")["Group / Phenomenon"]
    assert {r["Group"] for r in reserves} <= GROUPS
    first = {key for m in _rows(_section("42.2"))[1:] if m[0].isdigit() for key in _cited(" ".join(m))}
    for m in measures + reserves:
        cited = _cited(m["Source"])
        assert cited, f"{m['Phenomenon']} names no source"
        for key in cited:
            # a source compared in the first gate, or any other with a class besides never used, cannot be in the list
            assert _classes(*key) == {"never used"}, f"{m['Phenomenon']}: {key} is not in the inventory as never used"
            assert key not in first, f"{m['Phenomenon']}: {key} is of the first gate"
    studies = [m["Source"] for m in measures]
    assert max(studies.count(s) for s in studies) <= 2, "at most two measures per study"


def test_the_intervals_of_the_second_gate_are_the_mean_and_two_thirds_of_the_sd():
    computed = 0
    for m in _second_gate():
        if "±" not in m["Mean ± SD"]:
            continue
        mean, sd = (float(x) for x in m["Mean ± SD"].split("±"))
        written = [m[c] for c in ("First quartile", "Median", "Third quartile")]
        for cell, value in zip(written, (mean - 0.67 * sd, mean, mean + 0.67 * sd)):
            digits = len((re.match(r"[\d.]+", cell)[0].split(".") + [""])[1])
            assert abs(_number(cell) - value) <= 0.5 * 10 ** -digits + 1e-9, f"measure {m['#']}: {cell} against {value:.3f}"
        computed += 1
    assert computed == 10


def test_the_near_band_of_the_second_gate_is_one_sd_and_holds_the_quartiles():
    listed = {m["#"]: m for m in _second_gate()}
    band = {r["#"]: r for r in _tables("42.6")["# / Mean ± SD between people"]}
    assert list(band) == list(listed)
    for number, row in band.items():
        given = re.match(r"([\d.]+) ± ([\d.]+)", row["Mean ± SD between people"])
        mean, sd = float(given[1]), float(given[2])
        if "±" in listed[number]["Mean ± SD"]:
            assert given[0] == listed[number]["Mean ± SD"], f"measure {number}: the two tables differ"
        for column, value in (("Near from", mean - sd), ("Near to", mean + sd)):
            digits = len((re.match(r"[\d.]+", row[column])[0].split(".") + [""])[1])
            assert abs(_number(row[column]) - value) <= 0.5 * 10 ** -digits + 1e-9, f"measure {number}: {column}"
        assert _number(row["Near from"]) < _number(listed[number]["First quartile"]), f"measure {number}"
        assert _number(listed[number]["Third quartile"]) < _number(row["Near to"]), f"measure {number}"


def test_the_hits_of_the_second_gate_are_at_least_half_and_their_chances_are_right():
    table = _tables("42.6")["Group / Measures"]
    chances = {"Chance of a person taken at random (1 in 2 each)": 0.5, "Chance of a model with 1 in 4 each": 0.25}
    counted = [m["Group"] for m in _second_gate()]
    for row in table:
        n, needed = int(row["Measures"]), int(row["Hits needed"])
        assert needed == (n + 1) // 2, f"{row['Group']}: at least half of {n}"
        if row["Group"] in GROUPS:
            assert counted.count(row["Group"]) == n, f"{row['Group']}: the list has another number of measures"
        for column, p in chances.items():
            chance = sum(comb(n, k) * p**k * (1 - p) ** (n - k) for k in range(needed, n + 1))
            assert row[column] == f"{100 * chance:.0f}%", f"{row['Group']}: {column}"
    # the nerve with two measures and the stretch reflex give their hits and no verdict
    assert {row["Group"] for row in table} & GROUPS == {"motor pool", "H reflex"}
    # measures 13 and 14, and 15 and 16, are of one study each: the two pairs as if each were one
    together = []
    for p in chances.values():
        ways = ((2 * a + 2 * b + c + d, p ** (a + b + c + d) * (1 - p) ** (4 - a - b - c - d))
                for a, b, c, d in product((0, 1), repeat=4))
        together.append(f"{100 * sum(w for hits, w in ways if hits >= 3):.0f}%")
    assert f"would be {' and '.join(together)}" in _section("42.6")


def test_each_measure_of_the_second_gate_names_a_scenario_with_what_the_table_says():
    table = _tables("42.6")["# / Scenario"]
    assert sorted(n for row in table for n in row["#"].split(", ")) == [m["#"] for m in _second_gate()]
    for row in table:
        name = re.match(r"`([^`]+)`", row["Scenario"])[1]
        legacy = json.loads((REPO / "scenarios" / f"{name}.json").read_text(encoding="utf-8"))["legacy"]
        kinds = legacy["tables"]["NEURON_TYPE"]
        active = {dict(zip(kinds["columns"], r))["CD_NEURON_TYPE"] for r in kinds["rows"]
                  if dict(zip(kinds["columns"], r))["ACTIVE"]}
        assert ("excitatory_MN" in active) == (row["Noise of each motoneuron"] == "on"), name
        assert (legacy["settings"].get("cdMuscleModel") == "hill") == (row["Muscle"] == "Hill type"), name
        # the II and the Ib fibres and gII are off in all of them
        assert not active & {"II", "Ib", "gII"}, name
