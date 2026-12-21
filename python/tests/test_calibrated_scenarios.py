"""The calibrated scenarios are their original and their diff, and nothing else (issue #139).

Each ``scenarios/<id>-calibrated.json`` is written by ``scripts/calibrated-scenarios.py`` from
``scenarios/calibrated/<id>.diff.json``. Here every clone is built again and compared with the file
in ``scenarios/``, so a clone edited by hand, or an original fixed without running the script, fails.
"""

import importlib.util
import json
from pathlib import Path

import pytest

REPO = Path(__file__).resolve().parents[2]
SCENARIOS = REPO / "scenarios"

_spec = importlib.util.spec_from_file_location("calibrated", REPO / "scripts" / "calibrated-scenarios.py")
calibrated = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(calibrated)

DIFFS = calibrated.diffs()


def _text(path: Path) -> str:
    return path.read_text(encoding="utf-8").replace("\r\n", "\n")


def test_there_are_the_clones_of_the_first_batch():
    assert [p.name[: -len(calibrated.SUFFIX)] for p in DIFFS] == [
        "aidp-position-task-s0-ageing-calibrated",
        "delta-f-ta-triangle-ageing-calibrated",
        "delta-f-ta-triangle-calibrated",
        "projectfr-force-variability-10-calibrated",
        "projectfr-force-variability-30-calibrated",
        "projectfr-force-variability-ageing-calibrated",
        "projectfr-h-reflex-m-wave-calibrated",
        "projectfr-h-reflex-m-wave-depression-calibrated",
        "projectfr-h-reflex-m-wave-ia-calibrated",
        "projectfr-h-reflex-m-wave-root-calibrated",
        "recruitment-ta-maximal-calibrated",
        "recruitment-triceps-constant-10-calibrated",
        "recruitment-triceps-constant-10-continuous-calibrated",
        "recruitment-triceps-constant-20-calibrated",
        "recruitment-triceps-constant-20-continuous-calibrated",
        "recruitment-triceps-constant-5-calibrated",
        "recruitment-triceps-constant-5-continuous-calibrated",
        "recruitment-triceps-maximal-calibrated",
        "recruitment-triceps-trapezoid-calibrated",
    ]


@pytest.mark.parametrize("diff", DIFFS, ids=lambda p: p.name)
def test_the_clone_is_its_original_with_its_diff(diff):
    path, text = calibrated.build(diff)
    assert path.exists(), f"run python scripts/calibrated-scenarios.py to write {path.name}"
    assert _text(path) == text, f"{path.name} is not what {diff.name} gives: run python scripts/calibrated-scenarios.py"


def test_every_calibrated_scenario_has_its_diff():
    clones = sorted(p.name for p in SCENARIOS.glob("*-calibrated.json"))
    assert clones == sorted(calibrated.build(d)[0].name for d in DIFFS)


@pytest.mark.parametrize("diff", DIFFS, ids=lambda p: p.name)
def test_every_change_says_where_it_comes_from(diff):
    data = json.loads(diff.read_text(encoding="utf-8"))
    assert not (SCENARIOS / f"{data['from']}.json").name.endswith("-calibrated.json"), "a clone of a clone"
    for change in data.get("tables", []):
        assert change.get("why"), f"{diff.name}: a change of {change['table']} without its source"
    assert sorted(data.get("why", {})) == sorted(data.get("settings", {})), f"{diff.name}: a setting without its source"
    assert "DRAFT" not in data["description"]


@pytest.mark.parametrize("original", sorted({json.loads(d.read_text(encoding="utf-8"))["from"] for d in DIFFS}))
def test_the_writer_gives_back_the_original_as_the_server_wrote_it(original):
    # the clone is written as the other public scenarios are, by the printer of the server: the
    # same writer gives back each original byte for byte
    text = _text(SCENARIOS / f"{original}.json")
    written = calibrated.dumps(json.loads(text))
    assert written + ("\n" if text.endswith("\n") else "") == text


@pytest.mark.parametrize("value, text", [
    (12000.0, "12000.0"), (0.05, "0.05"), (95.0, "95.0"), (24, "24"), (0.001, "0.001"),
    (0.000254, "2.54E-4"), (1.0e7, "1.0E7"), (-2.5e-5, "-2.5E-5"), (0.0, "0.0"), (True, "true"),
])
def test_numbers_are_written_as_java_writes_them(value, text):
    assert calibrated.dumps(value) == text


def test_a_change_that_matches_other_rows_than_it_says_is_refused(tmp_path):
    diff = {"from": "projectfr-force-variability", "name": "x", "description": "x",
            "tables": [{"table": "DESCENDING_COMMANDS", "where": {"CD_NUCLEUS": "DT"}, "set": {"AMP": 1.0},
                        "rows": 1, "why": "a test"}]}
    path = tmp_path / "x.diff.json"
    path.write_text(json.dumps(diff), encoding="utf-8")
    with pytest.raises(ValueError, match="matched 6 rows, not 1"):
        calibrated.build(path)
