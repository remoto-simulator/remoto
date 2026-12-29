"""The calibrated scenarios are their original and their diff, and nothing else (issue #139).

Each scenario with a file of differences is written by ``scripts/calibrated-scenarios.py`` from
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
# (legacy-ankle-impedance, issue #170: one point of its imposed angle is -0.000254, which the printer
# writes -2.54E-4)
WRITTEN_ELSEWHERE = {"legacy-bistability", "legacy-ankle-impedance"}


def _text(path: Path) -> str:
    return path.read_text(encoding="utf-8").replace("\r\n", "\n")


def test_there_are_the_clones_of_the_first_batch():
    assert [p.name[: -len(calibrated.SUFFIX)] for p in DIFFS] == [
        "ankle-perturbations",
        "clonus",
        "coherence-ta-20-mvc",
        "coherence-triceps-30-mvc-noise",
        "coherence-triceps-30-mvc",
        "constant-command-triceps-10-mvc-continuous",
        "constant-command-triceps-10-mvc",
        "constant-command-triceps-20-mvc-continuous",
        "constant-command-triceps-20-mvc",
        "constant-command-triceps-5-mvc-continuous",
        "constant-command-triceps-5-mvc",
        "delta-f-ta-ageing",
        "delta-f-ta",
        "force-variability-10-mvc",
        "force-variability-30-mvc",
        "force-variability-5-mvc-ageing",
        "h-reflex-depression",
        "h-reflex-m-wave-published-ia",
        "h-reflex-m-wave",
        "maximal-contraction-ta",
        "maximal-contraction-triceps-high-tension",
        "maximal-contraction-triceps",
        "position-task-ageing",
        "posterior-root-reflexes",
        "trapezoid-triceps",
    ]


@pytest.mark.parametrize("diff", DIFFS, ids=lambda p: p.name)
def test_the_clone_is_its_original_with_its_diff(diff):
    path, text = calibrated.build(diff)
    assert path.exists(), f"run python scripts/calibrated-scenarios.py to write {path.name}"
    assert _text(path) == text, f"{path.name} is not what {diff.name} gives: run python scripts/calibrated-scenarios.py"


def test_every_calibrated_scenario_has_its_diff():
    # the three scenarios of the teaching tasks have the parameters of B11 and B12, and no diff of their own
    teaching = {"m-wave-supramaximal.json", "m-wave-motoneuron-loss.json", "h-reflex-spasticity.json"}
    clones = {p.name for p in SCENARIOS.glob("*.json") if not p.name.startswith("legacy-")} - teaching
    assert clones == {calibrated.build(d)[0].name for d in DIFFS}


@pytest.mark.parametrize("diff", DIFFS, ids=lambda p: p.name)
def test_every_change_says_where_it_comes_from(diff):
    data = json.loads(diff.read_text(encoding="utf-8"))
    assert data["from"].startswith("legacy-"), "a clone of a clone"
    for change in data.get("tables", []):
        assert change.get("why"), f"{diff.name}: a change of {change['table']} without its source"
    assert sorted(data.get("why", {})) == sorted(data.get("settings", {})), f"{diff.name}: a setting without its source"
    assert "DRAFT" not in data["description"]


@pytest.mark.parametrize("original", sorted({json.loads(d.read_text(encoding="utf-8"))["from"] for d in DIFFS}))
def test_the_writer_gives_back_the_original_as_the_server_wrote_it(original):
    # the clone is written as the other public scenarios are, by the printer of the server: the
    # same writer gives back each original byte for byte, but for those written by another
    # printer (legacy-bistability, issue #17, and legacy-ankle-impedance), whose data it gives back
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
    diff = {"from": "legacy-force-variability", "origin": {"source": "ReMoto 4"}, "name": "x", "description": "x",
            "tables": [{"table": "DESCENDING_COMMANDS", "where": {"CD_NUCLEUS": "DT"}, "set": {"AMP": 1.0},
                        "rows": 1, "why": "a test"}]}
    path = tmp_path / "x.diff.json"
    path.write_text(json.dumps(diff), encoding="utf-8")
    with pytest.raises(ValueError, match="matched 6 rows, not 1"):
        calibrated.build(path)
    del diff["origin"]
    with pytest.raises(KeyError, match="no origin"):
        calibrated.build_text(diff, "x")


PROFILES = sorted(calibrated.PROFILES.glob(f"*{calibrated.PROFILE_SUFFIX}"))


def test_there_are_the_four_versions_of_the_profile_of_the_ankle():
    # the last version has the name alone, which the gate reads; version 1 stays for the scenarios that use it, and
    # versions 2 and 3 for the results of the notes
    assert [p.name for p in PROFILES] == ["ankle-1.profile.json", "ankle-2.profile.json", "ankle-3.profile.json", "ankle.profile.json"]
    assert [calibrated.profile(n)["version"] for n in ("ankle-1", "ankle-2", "ankle-3", "ankle")] == [1, 2, 3, 4]


def test_version_3_is_version_2_with_more_axons():
    # issue #230: 360 axons on each motoneuron, an effective number for the whole descending command, and nothing else
    two, three = calibrated.profile("ankle-2"), calibrated.profile("ankle-3")
    assert three["settings"] == two["settings"] and three["tables"][:-2] == two["tables"]
    connectivity = {"CM_ext": 30, "CM_flex": 20}
    for change, (tract, axons) in zip(three["tables"][-2:], (("CM_ext", 1200), ("CM_flex", 1800))):
        assert (change["table"], change["where"]) == ("NEURON_TYPE", {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": tract})
        assert change["set"] == {"QUANTITY": axons} and axons * connectivity[tract] / 100 == 360
        assert "not an anatomical count" in change["why"] and "cortex, brain stem and interneurons" in change["why"]


def test_version_4_is_version_3_with_another_slow_potassium_in_the_triceps():
    # issue #237: 4 times the GMAX of configuration 24 in place of 6, in the three types, and nothing else
    three, four = calibrated.profile("ankle-3"), calibrated.profile("ankle")
    assert four["settings"] == three["settings"] and len(four["tables"]) == len(three["tables"])
    changed = {}
    for old, new in zip(three["tables"], four["tables"]):
        if (old["where"], old["set"]) != (new["where"], new["set"]):
            assert old["table"] == new["table"] == "MARKOV_TYPE" and old["where"] == new["where"]
            assert new["where"]["CD_NUCLEUS"] == ["SOL", "MG", "LG"] and set(new["set"]) == {"GMAX"}
            changed[new["where"]["CD_MARKOV_TYPE"]] = (old["set"]["GMAX"], new["set"]["GMAX"])
    assert changed == {f"gKQ-{t}": (6 * g, 4 * g) for t, g in (("S", 17), ("FR", 37.5), ("FF", 8))}


@pytest.mark.parametrize("name", ["ankle-2", "ankle-3", "ankle"])
def test_every_value_from_version_2_on_has_a_class(name):
    data = calibrated.profile(name)
    assert sorted(data["class"]) == sorted(data["settings"])
    for change in data["tables"]:
        assert change.get("class") in calibrated.CLASSES, f"{change['table']} {change['where']}"


def test_a_class_that_does_not_exist_is_refused(tmp_path, monkeypatch):
    data = json.loads((calibrated.PROFILES / "ankle.profile.json").read_text(encoding="utf-8"))
    data["class"]["muapModel"] = "guessed"
    (tmp_path / "x.profile.json").write_text(json.dumps(data), encoding="utf-8")
    monkeypatch.setattr(calibrated, "PROFILES", tmp_path)
    with pytest.raises(KeyError, match="unknown class 'guessed'"):
        calibrated.profile("x")


def test_no_public_scenario_takes_a_later_version_yet():
    # the scenarios of version 1 are as they were published; those of the last version come with issue #194
    named = {d.name: json.loads(d.read_text(encoding="utf-8")).get("profile") for d in DIFFS}
    assert {n: p for n, p in named.items() if p} == {
        f"{n}.diff.json": "ankle-1" for n in ("ankle-perturbations", "clonus", "maximal-contraction-triceps")}


@pytest.mark.parametrize("profile", PROFILES, ids=lambda p: p.name)
def test_every_value_of_a_profile_says_where_it_comes_from(profile):
    name = profile.name[: -len(calibrated.PROFILE_SUFFIX)]
    data = calibrated.profile(name)  # no unknown key, and no count of rows
    assert data["description"]
    for change in data.get("tables", []):
        assert change.get("why"), f"{profile.name}: a change of {change['table']} without its source"
    assert sorted(data.get("why", {})) == sorted(data.get("settings", {})), f"{profile.name}: a setting without its source"


def test_every_value_of_version_1_is_that_of_a_calibrated_clone():
    # the profile gathers the values of the clones (issue #170): each of its changes is one of a
    # diff, with the same where and set (the Ia afferents of the TA without their ACTIVE, which is
    # the protocol of scenario B14), and each of its settings is merged from the diffs, but for those
    # the authors chose with the profile, which say so
    data = calibrated.profile("ankle-1")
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


# The values of each version of each model (issue #189). A change of a value is a new version: raise
# "version" in the profile and add its digest here; the digest of a version never changes.
VERSIONS = {"ankle-1": {1: "2644b09a1b080ca6d751faf3e99f37b6c68bc119aa110f1f332e1115121abe8f"},
            "ankle-2": {2: "a82dbd8046a1bed109ab09079ee9f3d660d302f21b7ca3992a81588628aa5098"},
            "ankle-3": {3: "20fe319c926ecd87e7f4263cb93fc2902ac3d5df16861416b2b04df94c162c3b"},
            "ankle": {2: "a82dbd8046a1bed109ab09079ee9f3d660d302f21b7ca3992a81588628aa5098",
                      3: "20fe319c926ecd87e7f4263cb93fc2902ac3d5df16861416b2b04df94c162c3b",
                      4: "6cb2e28ec1cde219a97eaffe83933f6ea0b804a207230275d19dd4b2dccd516d"}}


@pytest.mark.parametrize("path", PROFILES, ids=lambda p: p.name)
def test_a_value_does_not_change_without_the_version(path):
    name = path.name[: -len(calibrated.PROFILE_SUFFIX)]
    data = calibrated.profile(name)
    versions = VERSIONS[name]
    assert data["version"] == max(versions), f"{path.name}: the digest of version {data['version']} goes in VERSIONS"
    assert calibrated.digest(data) == versions[data["version"]], (
        f"{path.name}: a value changed, so the model is version {data['version'] + 1}: "
        f"its digest is {calibrated.digest(data)}")


def test_the_digest_sees_the_values_and_not_the_texts():
    data = calibrated.profile("ankle")
    digest = calibrated.digest(data)
    assert calibrated.digest(dict(data, description="x", why={}, status="x")) == digest
    changed = json.loads(json.dumps(data))
    changed["settings"]["recurrentDischarge"]["SOL"] = 0.01
    assert calibrated.digest(changed) != digest
    changed = json.loads(json.dumps(data))
    changed["tables"][0]["set"]["AMP_EMG1"] = 0.02
    assert calibrated.digest(changed) != digest


def test_a_scenario_says_which_version_of_the_model_it_uses():
    using = []
    for path in DIFFS:
        diff = json.loads(path.read_text(encoding="utf-8"))
        origin = json.loads(calibrated.build(path)[1])["origin"]
        if "profile" in diff:
            data = calibrated.profile(diff["profile"])
            assert origin["model"] == {k: data[k] for k in ("name", "version", "status")}, path.name
            using.append(path.name)
        else:
            assert "model" not in origin, path.name
    assert using


def test_a_diff_with_a_profile_takes_the_profile_and_then_its_own_changes():
    diff = json.loads((calibrated.DIFFS / "posterior-root-reflexes.diff.json").read_text(encoding="utf-8"))
    alone = json.loads(calibrated.build_text(diff, "root"))["legacy"]
    with_profile = json.loads(calibrated.build_text(dict(diff, profile="ankle"), "root"))["legacy"]
    # the time constant of the roots of the diff wins over that of the nerve of the profile
    assert with_profile["settings"]["nerveStimulus"]["PTN"]["tauSensory"] == 0.3
    assert alone["settings"]["nerveStimulus"] == with_profile["settings"]["nerveStimulus"]
    # and the profile brings what the diff does not have: the slow potassium of A22
    markov = with_profile["tables"]["MARKOV_TYPE"]
    cols = markov["columns"]
    gkq = {(r[cols.index("CD_NUCLEUS")], r[cols.index("CD_MARKOV_TYPE")]): r[cols.index("GMAX")] for r in markov["rows"]}
    assert gkq[("SOL", "gKQ-S")] == 68 and gkq[("MG", "gKQ-FR")] == 150.0 and gkq[("LG", "gKQ-FF")] == 32


def test_a_profile_that_counts_its_rows_is_refused(tmp_path, monkeypatch):
    monkeypatch.setattr(calibrated, "PROFILES", tmp_path)
    (tmp_path / "x.profile.json").write_text(json.dumps({
        "name": "x", "version": 1, "status": "x", "description": "x", "tables": [{"table": "CONFIGURATION", "where": {}, "set": {"TFIN": 1.0},
                                         "rows": 1, "why": "a test"}]}), encoding="utf-8")
    with pytest.raises(KeyError, match="does not count"):
        calibrated.profile("x")


def test_a_profile_chooses_only_values_it_has(tmp_path, monkeypatch):
    monkeypatch.setattr(calibrated, "PROFILES", tmp_path)
    (tmp_path / "x.profile.json").write_text(json.dumps({
        "name": "x", "version": 1, "status": "x", "description": "x", "settings": {"recurrentDischarge": {"SOL": 0.01}},
        "chosen": {"recurrentDischarge": {"TA": "a test"}}}), encoding="utf-8")
    with pytest.raises(KeyError, match="not in its settings"):
        calibrated.profile("x")
