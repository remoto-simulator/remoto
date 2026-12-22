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
# originals not written by the printer of the server: their clones are, from the same data
# (projectfr-ankle-impedance, issue #170: one point of its imposed angle is -0.000254, which the printer
# writes -2.54E-4)
WRITTEN_ELSEWHERE = {"bistability-spasticity", "projectfr-ankle-impedance"}


def _text(path: Path) -> str:
    return path.read_text(encoding="utf-8").replace("\r\n", "\n")


def test_there_are_the_clones_of_the_first_batch():
    assert [p.name[: -len(calibrated.SUFFIX)] for p in DIFFS] == [
        "aidp-position-task-s0-ageing-calibrated",
        "ankle-clonus-calibrated",
        "ankle-clonus-healthy-calibrated",
        "ankle-position-perturbations-calibrated",
        "bistability-spasticity-calibrated",
        "delta-f-ta-triangle-ageing-calibrated",
        "delta-f-ta-triangle-calibrated",
        "demo-2-ramp-mg-calibrated",
        "estiramento-tornozelo-calibrated",
        "h-reflex-afferent-loss-calibrated",
        "h-reflex-spasticity-calibrated",
        "ia880-h-reflex-conditioning-calibrated",
        "m-wave-motoneuron-loss-calibrated",
        "m-wave-supramaximal-calibrated",
        "projectfr-ankle-impedance-calibrated",
        "projectfr-antidromic-stimulation-calibrated",
        "projectfr-descending-command-calibrated",
        "projectfr-force-variability-10-calibrated",
        "projectfr-force-variability-30-calibrated",
        "projectfr-force-variability-ageing-calibrated",
        "projectfr-force-variability-calibrated",
        "projectfr-h-reflex-m-wave-calibrated",
        "projectfr-h-reflex-m-wave-depression-calibrated",
        "projectfr-h-reflex-m-wave-ia-calibrated",
        "projectfr-h-reflex-m-wave-root-calibrated",
        "projectfr-hill-muscle-calibrated",
        "projectfr-isometric-closed-loop-calibrated",
        "projectfr-mn-pool-renshaw-calibrated",
        "projectfr-motor-unit-pool-emg-calibrated",
        "projectfr-muscle-spindle-calibrated",
        "projectfr-postural-control-calibrated",
        "projectfr-reciprocal-inhibition-calibrated",
        "projectfr-renshaw-injected-current-calibrated",
        "recruitment-ta-coherence-20-calibrated",
        "recruitment-ta-maximal-calibrated",
        "recruitment-ta-trapezoid-calibrated",
        "recruitment-triceps-coherence-30-calibrated",
        "recruitment-triceps-coherence-noise-30-calibrated",
        "recruitment-triceps-constant-10-calibrated",
        "recruitment-triceps-constant-10-continuous-calibrated",
        "recruitment-triceps-constant-20-calibrated",
        "recruitment-triceps-constant-20-continuous-calibrated",
        "recruitment-triceps-constant-5-calibrated",
        "recruitment-triceps-constant-5-continuous-calibrated",
        "recruitment-triceps-maximal-calibrated",
        "recruitment-triceps-maximal-torque-calibrated",
        "recruitment-triceps-trapezoid-calibrated",
        "remoto-14-isometric-contraction-calibrated",
        "remoto-16-recruitment-calibrated",
        "remoto-17-default-soleus-contraction-calibrated",
        "remoto-18-neuroscience-meeting-2012-calibrated",
        "remoto-24-isb-2013-stretch-reflex-calibrated",
        "remoto-25-position-task-calibrated",
        "remoto-26-position-task-iia-calibrated",
        "remoto-27-position-task-iia-no-ia-calibrated",
        "remoto-28-position-task-ib-calibrated",
        "remoto-32-variability-gamma-calibrated",
        "remoto-39-isometrictaskam-calibrated",
        "remoto-44-identsolrenshaw-calibrated",
        "spindle-passive-stretch-calibrated",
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
    # same writer gives back each original byte for byte, but for those written by another
    # printer (bistability-spasticity, issue #17, and projectfr-ankle-impedance), whose data it gives back
    text = _text(SCENARIOS / f"{original}.json")
    written = calibrated.dumps(json.loads(text))
    if original in WRITTEN_ELSEWHERE:
        assert written + ("\n" if text.endswith("\n") else "") != text, f"{original} is now as the server writes it"
        assert json.loads(written) == json.loads(text)
        return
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


PROFILES = sorted(calibrated.PROFILES.glob(f"*{calibrated.PROFILE_SUFFIX}"))


def test_there_is_the_profile_of_the_ankle():
    assert [p.name for p in PROFILES] == ["ankle.profile.json"]


@pytest.mark.parametrize("profile", PROFILES, ids=lambda p: p.name)
def test_every_value_of_a_profile_says_where_it_comes_from(profile):
    name = profile.name[: -len(calibrated.PROFILE_SUFFIX)]
    data = calibrated.profile(name)  # no unknown key, and no count of rows
    assert data["description"]
    for change in data.get("tables", []):
        assert change.get("why"), f"{profile.name}: a change of {change['table']} without its source"
    assert sorted(data.get("why", {})) == sorted(data.get("settings", {})), f"{profile.name}: a setting without its source"


def test_every_value_of_the_ankle_profile_is_that_of_a_calibrated_clone():
    # the profile gathers the values of the clones (issue #170): each of its changes is one of a
    # diff, with the same where and set (the Ia afferents of the TA without their ACTIVE, which is
    # the protocol of scenario B14), and each of its settings is merged from the diffs, but for those
    # the authors chose with the profile, which say so
    data = calibrated.profile("ankle")
    changes = [c for d in DIFFS for c in json.loads(d.read_text(encoding="utf-8")).get("tables", [])]
    for change in data["tables"]:
        found = [c for c in changes if c["table"] == change["table"] and c["where"] == change["where"]
                 and all(c["set"].get(k) == v for k, v in change["set"].items())]
        assert found, f"no clone has {change['table']} {change['where']} {change['set']}"
    settings = [json.loads(d.read_text(encoding="utf-8")).get("settings", {}) for d in DIFFS]
    chosen = data.get("chosen", {})
    for key, value in data["settings"].items():
        for muscle, v in value.items():
            if muscle in chosen.get(key, {}):
                assert "MODEL-NOTES.md" in chosen[key][muscle] and "37." in chosen[key][muscle], f"{key} {muscle}: where"
                continue
            assert any(s.get(key, {}).get(muscle) == v for s in settings), f"no clone has {key} {muscle} {v}"


def test_a_diff_with_a_profile_takes_the_profile_and_then_its_own_changes():
    diff = json.loads((calibrated.DIFFS / "projectfr-h-reflex-m-wave-root-calibrated.diff.json").read_text(encoding="utf-8"))
    alone = json.loads(calibrated.build_text(diff, "root"))["legacy"]
    with_profile = json.loads(calibrated.build_text(dict(diff, profile="ankle"), "root"))["legacy"]
    # the time constant of the roots of the diff wins over that of the nerve of the profile
    assert with_profile["settings"]["nerveStimulus"]["PTN"]["tauSensory"] == 0.3
    assert alone["settings"]["nerveStimulus"] == with_profile["settings"]["nerveStimulus"]
    # and the profile brings what the diff does not have: the slow potassium of A22
    markov = with_profile["tables"]["MARKOV_TYPE"]
    cols = markov["columns"]
    gkq = {(r[cols.index("CD_NUCLEUS")], r[cols.index("CD_MARKOV_TYPE")]): r[cols.index("GMAX")] for r in markov["rows"]}
    assert gkq[("SOL", "gKQ-S")] == 102 and gkq[("MG", "gKQ-FR")] == 225.0 and gkq[("LG", "gKQ-FF")] == 48


def test_a_profile_that_counts_its_rows_is_refused(tmp_path, monkeypatch):
    monkeypatch.setattr(calibrated, "PROFILES", tmp_path)
    (tmp_path / "x.profile.json").write_text(json.dumps({
        "description": "x", "tables": [{"table": "CONFIGURATION", "where": {}, "set": {"TFIN": 1.0},
                                         "rows": 1, "why": "a test"}]}), encoding="utf-8")
    with pytest.raises(KeyError, match="does not count"):
        calibrated.profile("x")


def test_a_profile_chooses_only_values_it_has(tmp_path, monkeypatch):
    monkeypatch.setattr(calibrated, "PROFILES", tmp_path)
    (tmp_path / "x.profile.json").write_text(json.dumps({
        "description": "x", "settings": {"recurrentDischarge": {"SOL": 0.01}},
        "chosen": {"recurrentDischarge": {"TA": "a test"}}}), encoding="utf-8")
    with pytest.raises(KeyError, match="not in its settings"):
        calibrated.profile("x")
