"""The calibrated scenarios are their original and their diff, and nothing else (issue #139).

Each scenario with a file of differences is written by ``scripts/calibrated-scenarios.py`` from
``scenarios/calibrated/<id>.diff.json``. Here every clone is built again and compared with the file
in ``scenarios/``, so a clone edited by hand, or an original fixed without running the script, fails.
"""

import importlib.util
import json
import re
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
        "coherence-ta-20-mvc",
        "coherence-triceps-30-mvc-noise",
        "constant-command-triceps-10-mvc",
        "constant-command-triceps-20-mvc",
        "constant-command-triceps-5-mvc",
        "delta-f-ta-ageing",
        "delta-f-ta",
        "force-variability-triceps-5-mvc-ageing",
        "h-reflex-depression",
        "h-reflex-m-wave-published-ia",
        "h-reflex-m-wave",
        "h-reflex-spasticity",
        "m-wave-motoneuron-loss",
        "m-wave-supramaximal",
        "maximal-contraction-ta",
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
    clones = {p.name for p in SCENARIOS.glob("*.json") if not p.name.startswith("legacy-")}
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


def test_each_version_of_the_profile_of_the_ankle_has_a_name_with_its_number():
    # issue #189: a name with a number never changes its values, and the name alone is a shortcut to the current version.
    # The gate reads the one with the number that it tests
    assert [p.name for p in PROFILES] == [f"ankle{n}.profile.json" for n in ("-1", "-2", "-3", "-4", "-5", "")]
    assert [calibrated.profile(f"ankle-{n}")["version"] for n in (1, 2, 3, 4, 5)] == [1, 2, 3, 4, 5]
    assert calibrated.profile("ankle") == calibrated.profile("ankle-5")


def test_version_4_was_tried_and_not_adopted():
    # issue #237: version 3 with the slow potassium of the triceps surae at 4 times configuration 24, and nothing else
    three, four = calibrated.profile("ankle-3"), calibrated.profile("ankle-4")
    assert four["status"] == "tried, not adopted" and "TRIED AND NOT ADOPTED" in four["description"]
    assert four["settings"] == three["settings"] and len(four["tables"]) == len(three["tables"])
    moved = [(a["set"], b["set"]) for a, b in zip(three["tables"], four["tables"]) if a["set"] != b["set"]]
    assert moved == [({"GMAX": 102}, {"GMAX": 68}), ({"GMAX": 225.0}, {"GMAX": 150.0}), ({"GMAX": 48}, {"GMAX": 32})]
    assert [(c["table"], c["where"]) for c in four["tables"]] == [(c["table"], c["where"]) for c in three["tables"]]


def test_version_3_is_version_2_with_more_axons():
    # issue #230: 360 axons on each motoneuron, an effective number for the whole descending command, and nothing else
    two, three = calibrated.profile("ankle-2"), calibrated.profile("ankle-3")
    assert three["settings"] == two["settings"] and three["tables"][:-2] == two["tables"]
    connectivity = {"CM_ext": 30, "CM_flex": 20}
    for change, (tract, axons) in zip(three["tables"][-2:], (("CM_ext", 1200), ("CM_flex", 1800))):
        assert (change["table"], change["where"]) == ("NEURON_TYPE", {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": tract})
        assert change["set"] == {"QUANTITY": axons} and axons * connectivity[tract] / 100 == 360
        assert "not an anatomical count" in change["why"] and "cortex, brain stem and interneurons" in change["why"]


def test_version_5_is_version_3_with_the_four_changes_of_issue_269():
    # adopted by the maintainer and not yet through the gate, which tested version 3: its groups have no verdict
    three, five = calibrated.profile("ankle-3"), calibrated.profile("ankle-5")
    assert five["status"] == "under test" and set(five["gate"]) == set(three["gate"]) and not any(five["gate"].values())
    assert "has not been through the gate" in five["description"]
    settings = json.loads(json.dumps(three["settings"]))
    settings["nerveStimulus"]["PTN"]["pulseSteps"] = "width"
    settings["recurrentDischarge"]["SOL"] = 0.014
    assert five["settings"] == settings

    def cells(profile):
        listed = lambda v: v if isinstance(v, list) else [v]  # noqa: E731
        return {(c["table"], muscle, kind, column): value for c in profile["tables"] for column, value in c["set"].items()
                for muscle in listed(c["where"].get("CD_NUCLEUS"))
                for kind in listed(next((v for k, v in c["where"].items() if k != "CD_NUCLEUS"), None))}

    before, after = cells(three), cells(five)
    triceps, units = ("SOL", "MG", "LG"), ("S", "FR", "FF")
    moved = {("MISCELLANEOUS", None, "axonThresholdSTD", "VALUE"): (None, 0.15),
             ("NEURON_TYPE", "DT", "CM_ext", "QUANTITY"): (1200, 1800)}
    moved |= {("CONDUCTANCE_TYPE", m, f"AF Ia-MN {u}", "GMAX"): (330, 360) for m in triceps for u in units}
    moved |= {("CONDUCTANCE_TYPE", "SOL", f"TR CM_ext-MN {u}", "GMAX"): (None, 390) for u in units}
    moved |= {("MARKOV_TYPE", m, f"gKQ-{u}", "BETA"): (None, beta) for m in triceps for u, beta in (("S", 0.0186), ("FR", 0.082))}
    assert {k: (before.get(k), after.get(k)) for k in before.keys() | after.keys() if before.get(k) != after.get(k)} == moved


@pytest.mark.parametrize("name", ["ankle-2", "ankle-3", "ankle-4", "ankle-5", "ankle"])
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


def test_a_scenario_names_the_version_of_its_profile_by_its_number():
    # the shortcut moves with each version adopted, and a scenario would change with it, with no run that says so
    named = {d.name[: -len(calibrated.SUFFIX)]: json.loads(d.read_text(encoding="utf-8")).get("profile") for d in DIFFS}
    current = f"ankle-{calibrated.profile(ADOPTED)['version']}"
    assert {n: p for n, p in named.items() if n not in WAITING and p != current} == {"h-reflex-m-wave-published-ia": None}
    assert {n: p for n, p in named.items() if n in WAITING and p} == {}


@pytest.mark.parametrize("profile", PROFILES, ids=lambda p: p.name)
def test_every_value_of_a_profile_says_where_it_comes_from(profile):
    name = profile.name[: -len(calibrated.PROFILE_SUFFIX)]
    data = calibrated.profile(name)  # no unknown key, and no count of rows
    assert data["description"]
    for change in data.get("tables", []):
        assert change.get("why"), f"{profile.name}: a change of {change['table']} without its source"
    assert sorted(data.get("why", {})) == sorted(data.get("settings", {})), f"{profile.name}: a setting without its source"


# The values of each version of each model (issue #189). A change of a value is a new version: raise
# "version" in the profile and add its digest here; the digest of a version never changes. Those of version 1 came from
# the calibrated scenarios of its day (issue #170), which release 4.14.0 is the last one to have.
VERSIONS = {"ankle-1": {1: "2644b09a1b080ca6d751faf3e99f37b6c68bc119aa110f1f332e1115121abe8f"},
            "ankle-2": {2: "a82dbd8046a1bed109ab09079ee9f3d660d302f21b7ca3992a81588628aa5098"},
            "ankle-3": {3: "20fe319c926ecd87e7f4263cb93fc2902ac3d5df16861416b2b04df94c162c3b"},
            "ankle-4": {4: "6cb2e28ec1cde219a97eaffe83933f6ea0b804a207230275d19dd4b2dccd516d"},
            "ankle-5": {5: "16d58f4b093e551652c4beac602f7cee32018719e75e6b1bffc9499385414ce4"},
            "ankle": {2: "a82dbd8046a1bed109ab09079ee9f3d660d302f21b7ca3992a81588628aa5098",
                      3: "20fe319c926ecd87e7f4263cb93fc2902ac3d5df16861416b2b04df94c162c3b",
                      5: "16d58f4b093e551652c4beac602f7cee32018719e75e6b1bffc9499385414ce4"}}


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
    # the time constant of the roots of the diff wins over that of the nerve of the profile, which gives the pulse that lasts its width
    assert with_profile["settings"]["nerveStimulus"]["PTN"] == dict(
        alone["settings"]["nerveStimulus"]["PTN"], tauSensory=0.3, pulseSteps="width")
    assert alone["settings"]["nerveStimulus"]["PTN"]["tauSensory"] == 0.3
    # and the profile brings what the diff does not have: the slow potassium of A22
    markov = with_profile["tables"]["MARKOV_TYPE"]
    cols = markov["columns"]
    gkq = {(r[cols.index("CD_NUCLEUS")], r[cols.index("CD_MARKOV_TYPE")]): r[cols.index("GMAX")] for r in markov["rows"]}
    assert gkq[("SOL", "gKQ-S")] == 102 and gkq[("MG", "gKQ-FR")] == 225.0 and gkq[("LG", "gKQ-FF")] == 48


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


# ---------------------------------------------------------------- the calibrated scenarios on the adopted profile (issue #194)

#: The calibrated scenarios, each one with its list of changes: the three of the teaching tasks have theirs since issue #194.
WITH_DIFF = [p.name[: -len(calibrated.SUFFIX)] for p in DIFFS]
NAMES = sorted({*WITH_DIFF, *calibrated.LESSONS})
ADOPTED = "ankle"  # the shortcut to the current version of the profile
AXON_LIMIT_HZ = 100.0  # the most that an axon of a tract keeps up (section 26.4 of the model notes)
#: The scenarios kept to compare, with values that the profile replaced: they are never on it.
TO_COMPARE = set(calibrated.SHOWS_ANOTHER_VALUE)
#: The scenarios that are not on the adopted profile yet: none since issue #194. A new version of the profile may put some here, and one
#: that is made again leaves this list, and the test below then holds it.
WAITING: set[str] = set()
#: What a scenario on the profile has with another value than the profile, on purpose. The reason is in the ``why`` of its diff.
ON_PURPOSE = {
    "posterior-root-reflexes": {"settings.nerveStimulus.PTN.tauSensory"},
    # the lesson is the doubled gain of these synapses
    "h-reflex-spasticity": {f"CONDUCTANCE_TYPE[AF Ia-MN {unit}/{muscle}/{of}].GMAX"
                            for unit in ("S", "FR", "FF") for muscle in ("SOL", "MG", "LG") for of in ("SOL", "MG", "LG")},
}


def _rows(legacy, table):
    return [dict(zip(legacy["tables"][table]["columns"], row)) for row in legacy["tables"][table]["rows"]]


def _leaves(value, name):
    if isinstance(value, dict) and value:
        return {k: v for key, inner in value.items() for k, v in _leaves(inner, f"{name}.{key}").items()}
    return {name: value}


def _off_profile(legacy, profile):
    """What the profile sets and this scenario has with another value: values of the settings, and cells of the tables."""
    have = _leaves(legacy["settings"], "settings")
    found = {k for k, v in _leaves(profile["settings"], "settings").items() if have.get(k) != v}
    wanted = {}  # a profile may set a cell twice, and the last one counts
    for change in profile["tables"]:
        for i, row in enumerate(_rows(legacy, change["table"])):
            if all(row[k] in (v if isinstance(v, list) else [v]) for k, v in change["where"].items()):
                wanted.update({(change["table"], i, column): value for column, value in change["set"].items()})
    return found | {f"{table}[{_label(_rows(legacy, table)[i], i)}].{column}" for (table, i, column), value in wanted.items()
                    if _rows(legacy, table)[i][column] != value}


def _label(row, i):
    """A row by its keys, as ``AF Ia-MN S/SOL/MG``, or by its number."""
    return "/".join(str(v) for k, v in row.items() if k.startswith("CD_") and isinstance(v, str)) or row.get("PROPERTY") or i


def _fastest_axon(legacy):
    """The highest rate asked of an axon of a tract that is on, in spikes/s."""
    on = {r["CD_NEURON_TYPE"] for r in _rows(legacy, "NEURON_TYPE") if r["CD_NUCLEUS"] == "DT" and r["ACTIVE"]}
    rates = [r["AMP"] for r in _rows(legacy, "DESCENDING_COMMANDS")
             if r["CD_NEURON_TYPE"] in on and r["MOD_TYPE"] == "rate" and r["CD_SIGNAL"] not in ("none", "series")]
    for tract, points in legacy["settings"].get("tractSeries", {}).items():
        if tract.split(":")[-1] in on:
            rates += [rate for _, rate in points]
    return max(rates, default=0.0)


def _problems(name, scenario, profile):
    """Why a scenario may not be called calibrated: another version, a value without a reason, or too fast a command."""
    said, legacy = [], scenario["legacy"]
    if scenario["origin"].get("model") != calibrated.model(profile):
        said.append(f"not on version {profile['version']} of the profile")
    off, own = _off_profile(legacy, profile), ON_PURPOSE.get(name, set())
    said += [f"{cell} is not that of the profile, and has no reason" for cell in sorted(off - own)]
    said += [f"{cell} is that of the profile: take it out of ON_PURPOSE" for cell in sorted(own - off)]
    if _fastest_axon(legacy) > AXON_LIMIT_HZ:
        said.append(f"a command of {_fastest_axon(legacy):g} spikes/s")
    return said


@pytest.mark.parametrize("name", NAMES)
def test_a_calibrated_scenario_is_on_the_adopted_profile(name):
    scenario = json.loads((SCENARIOS / f"{name}.json").read_text(encoding="utf-8"))
    said = _problems(name, scenario, calibrated.profile(ADOPTED))
    if name in WAITING | TO_COMPARE:
        assert said, f"{name} is on the adopted profile: take it out of the list"
    else:
        assert said == []


@pytest.mark.parametrize("name", sorted(set(NAMES) - WAITING - TO_COMPARE))
def test_the_description_has_the_axons_and_the_command_of_the_file(name):
    data = json.loads((REPO / "scenarios" / f"{name}.json").read_text(encoding="utf-8"))
    types, commands = (data["legacy"]["tables"][t] for t in ("NEURON_TYPE", "DESCENDING_COMMANDS"))
    on = {r["CD_NEURON_TYPE"]: r["QUANTITY"] for r in (dict(zip(types["columns"], row)) for row in types["rows"])
          if r["CD_NUCLEUS"] == "DT" and r["ACTIVE"] and r["CD_NEURON_TYPE"].endswith(("_ext", "_flex"))}
    if not on:  # no command: a pulse on a nerve, or on the roots, and the text has its current
        nerve = data["legacy"]["tables"]["NERVE"]
        peaks = {r["PEAK"] for r in (dict(zip(nerve["columns"], row)) for row in nerve["rows"]) if r["ACTIVE"]}
        assert peaks and peaks <= {float(n) for n in re.findall(r"(\d+(?:\.\d+)?) mA", data["description"])}
        return
    assert {int(n) for n in re.findall(r"(\d+) axons", data["description"])} == set(on.values())
    rates, series = set(), data["legacy"]["settings"].get("tractSeries", {})
    for row in (dict(zip(commands["columns"], row)) for row in commands["rows"]):
        if row["CD_NUCLEUS"] == "DT" and row["CD_NEURON_TYPE"] in on:
            points = [rate for _, rate in series.get(f"DT:{row['CD_NEURON_TYPE']}", [])] or [row["AMP"]]
            plateau = points[len(points) // 10:] if len(points) > 100 else points  # a command of a level rises in the first second
            rates |= {max(points), sum(plateau) / len(plateau)}
    assert max(rates) <= 100, "more than an axon is known to sustain (section 26.4)"
    said = re.findall(r"(\d+(?:\.\d+)?) spikes/s", data["description"])
    assert [n for n in said if any(float(n) == pytest.approx(rate, rel=1e-3) for rate in rates)], (said[:4], rates)


@pytest.fixture(scope="module")
def again():
    return {name: json.loads(calibrated.build_text(calibrated.remade(name, ADOPTED), name)) for name in NAMES
            if name not in calibrated.SHOWS_ANOTHER_VALUE}


def test_made_again_only_the_commands_are_left_to_search(again):
    # none is above the limit of an axon since issue #194. The commands of a contraction are searched again with each new
    # profile all the same, and no value here shows it
    profile = calibrated.profile(ADOPTED)
    left = {name: _problems(name, scenario, profile) for name, scenario in again.items()}
    assert all(len(said) == 1 and said[0].startswith("a command of ") for said in left.values() if said), left
    assert {name for name, said in left.items() if said} == set()


def test_made_again_it_is_the_scenario_that_the_gate_tests(monkeypatch):
    pytest.importorskip("numpy")
    monkeypatch.syspath_prepend(str(REPO / "python" / "gate"))
    import conditions
    names = sorted({name for name, _ in conditions.SCENARIOS.values() if name in NAMES})
    assert len(names) == 6
    monkeypatch.setattr(calibrated, "DIFFS", conditions.TASKS)  # the tasks that the gate keeps, with the commands of its protocol
    for name in names:
        # the gate tests one version, which may not be the adopted one
        ours = json.loads(calibrated.build_text(calibrated.remade(name, conditions.PROFILE), name))["legacy"]
        gate = json.loads(conditions._with_profile(name))["legacy"]
        if name in conditions.SLOW_INPUT:  # the gate makes the slow part of this command deeper, and the command is not made again here
            assert ours["settings"]["tractSeries"].keys() == gate["settings"]["tractSeries"].keys()
            del ours["settings"]["tractSeries"], gate["settings"]["tractSeries"]
        assert ours == gate, name


def test_made_again_it_keeps_its_task_and_what_it_has_on_purpose(again):
    assert set(calibrated.KEPT) | set(calibrated.SHOWS_ANOTHER_VALUE) <= set(WITH_DIFF) - set(calibrated.LESSONS)
    for name in again:
        if name in calibrated.LESSONS:
            continue
        old = json.loads((SCENARIOS / f"{name}.json").read_text(encoding="utf-8"))
        assert again[name]["durationMs"] == old["durationMs"], name
        for table in calibrated.TASK_TABLES:
            assert again[name]["legacy"]["tables"][table] == old["legacy"]["tables"][table], f"{name}: {table}"
        # the same neurons are on, or a stretch or a stimulus would reach other pools
        assert [r["ACTIVE"] for r in _rows(again[name]["legacy"], "NEURON_TYPE")] == [
            r["ACTIVE"] for r in _rows(old["legacy"], "NEURON_TYPE")], name
        diff, new = (json.loads((calibrated.DIFFS / f"{name}.diff.json").read_text(encoding="utf-8")), calibrated.remade(name))
        assert again[name]["legacy"]["settings"].get("cdMotoneuronModel") == old["legacy"]["settings"].get("cdMotoneuronModel")
        for key in calibrated.KEPT.get(name, {"settings": ()})["settings"]:
            # a nerve that only the scenario names also takes from the profile what the scenario does not say of it
            has, had = _leaves(new["settings"][key], key), _leaves(diff["settings"][key], key)
            assert had.items() <= has.items() and new["why"][key], f"{name}: {key}"
            assert {k.rsplit(".", 1)[-1] for k in has.keys() - had.keys()} <= {"pulseSteps"}, f"{name}: {key}"
    # stimulated at the roots: the motor axons keep their thresholds, and the Ia fibres take those of the profile
    old, new = (_rows(s["legacy"], "NEURON_TYPE") for s in (
        json.loads((SCENARIOS / "posterior-root-reflexes.json").read_text(encoding="utf-8")), again["posterior-root-reflexes"]))
    motor = [(a["AXON_THRESHOLD1"], b["AXON_THRESHOLD1"]) for a, b in zip(old, new) if a["CD_NEURON_TYPE"] in ("S", "FR", "FF")]
    assert motor and all(a == b for a, b in motor) and max(a for a, _ in motor) == 1800.0


def _differences(a, b):
    """Where two scenarios differ, the cells by the keys of their rows: ``{cell: (value of a, value of b)}``."""
    one, other = _leaves(a["legacy"]["settings"], "settings"), _leaves(b["legacy"]["settings"], "settings")
    found = {k: (one.get(k), other.get(k)) for k in one.keys() | other.keys() if one.get(k) != other.get(k)}
    for table in a["legacy"]["tables"]:
        rows, others = _rows(a["legacy"], table), _rows(b["legacy"], table)
        assert len(rows) == len(others), table
        for i, (row, against) in enumerate(zip(rows, others)):
            found.update({f"{table}[{_label(row, i)}].{c}": (row[c], against[c]) for c in row if row[c] != against[c]})
    return found


def test_a_scenario_of_a_lesson_made_again_has_what_its_lesson_is_about_and_no_more(again):
    def read(name):
        return json.loads((SCENARIOS / f"{name}.json").read_text(encoding="utf-8"))
    # each one, and the scenario that it was written from in issue #113
    written_from = {"m-wave-supramaximal": "h-reflex-m-wave-published-ia", "m-wave-motoneuron-loss": "m-wave-supramaximal",
                    "h-reflex-spasticity": "h-reflex-m-wave"}
    assert written_from.keys() == calibrated.LESSONS.keys()
    exam = {"CONFIGURATION[guest].TFIN": (50.0, 200.0), "NERVE[PTN/ankle/none].PEAK": (12.0, 30.0)}
    loss = {"settings.motoneuronLoss.SOL": (None, 0.5), "settings.reinnervation.SOL": (None, 0.65)}
    base = again["h-reflex-m-wave"]
    assert _differences(base, again["m-wave-supramaximal"]) == exam
    assert _differences(again["m-wave-supramaximal"], again["m-wave-motoneuron-loss"]) == loss
    doubled = _differences(base, again["h-reflex-spasticity"])
    assert doubled.keys() == ON_PURPOSE["h-reflex-spasticity"] and all(b == 2 * a for a, b in doubled.values())
    for name, original in written_from.items():
        old, new = read(name), again[name]
        assert (new["durationMs"], new["name"], new["description"]) == (old["durationMs"], old["name"], old["description"])
        assert new["origin"] == {**old["origin"], "from": "legacy-h-reflex-m-wave", "model": calibrated.model(calibrated.profile(ADOPTED))}
        if name in WAITING:  # what is of the lesson today is what it keeps
            today = {k: v for k, v in _differences(read(original), old).items() if k not in ON_PURPOSE.get(name, set())}
            assert today == {"m-wave-supramaximal": exam, "m-wave-motoneuron-loss": loss, "h-reflex-spasticity": {}}[name]
        diff = calibrated.remade(name)
        assert all(change["why"] for change in diff["tables"]) and diff.get("why", {}).keys() == diff.get("settings", {}).keys()


def test_a_lesson_doubles_the_gain_of_the_profile_of_the_day(monkeypatch):
    data = json.loads(json.dumps(calibrated.profile(ADOPTED)))
    gain = next(c for c in data["tables"] if "AF Ia-MN S" in c["where"].get("CD_CONDUCTANCE_TYPE", []) and "GMAX" in c["set"])
    monkeypatch.setattr(calibrated, "profile", lambda name: data)
    gain["set"]["GMAX"] = 250
    assert calibrated.remade("h-reflex-spasticity")["tables"][-1]["set"] == {"GMAX": 500}
    data["tables"].append({**gain, "where": {**gain["where"], "CD_NUCLEUS": ["SOL"]}, "set": {"GMAX": 300}})
    with pytest.raises(ValueError, match="2 conductances, and not one"):
        calibrated.remade("h-reflex-spasticity")


def test_a_value_of_its_own_needs_a_reason(again, monkeypatch):
    profile = calibrated.profile(ADOPTED)
    changed = json.loads(json.dumps(again["h-reflex-m-wave"]))
    assert _problems("h-reflex-m-wave", changed, profile) == []
    changed["legacy"]["settings"]["recurrentDischarge"]["SOL"] = 0.5
    assert _problems("h-reflex-m-wave", changed, profile) == [
        "settings.recurrentDischarge.SOL is not that of the profile, and has no reason"]
    monkeypatch.setitem(ON_PURPOSE, "posterior-root-reflexes", set())
    assert _problems("posterior-root-reflexes", again["posterior-root-reflexes"], profile) == [
        "settings.nerveStimulus.PTN.tauSensory is not that of the profile, and has no reason"]


def test_a_new_setting_of_the_nerve_reaches_the_two_nerves_of_the_roots(monkeypatch):
    # the profile names the PTN only, and the roots are stimulated through the PTN and the CPN
    data = json.loads(json.dumps(calibrated.profile(ADOPTED)))
    data["settings"]["nerveStimulus"]["PTN"]["pulseSteps"] = "width"
    monkeypatch.setattr(calibrated, "profile", lambda name: data)
    built = json.loads(calibrated.build_text(calibrated.remade("posterior-root-reflexes"), "x"))
    assert built["legacy"]["settings"]["nerveStimulus"] == {
        nerve: {"thresholdModel": "charge", "tauSensory": 0.3, "pulseSteps": "width"} for nerve in ("PTN", "CPN")}


def _in_the_matrix():
    """The scenarios that a row of the validity matrix names; ``-10-mvc`` after a name is that name with another end."""
    notes = (REPO / "MODEL-NOTES.md").read_text(encoding="utf-8")
    matrix = notes[notes.index("## The validity matrix"):notes.index("### References of the matrix")]
    named = set()
    for row in (line for line in matrix.splitlines() if line.startswith("|")):
        last = ""
        for name in re.findall(r"`(-?[a-z0-9]+(?:-[a-z0-9]+)+)`", row):
            if name.startswith("-"):
                name = "-".join(last.split("-")[:-name.count("-")]) + name
            named.add(name)
            last = name
    return named


def test_a_calibrated_scenario_has_a_row_in_the_matrix_or_says_that_it_has_none():
    # the page of the model said "has a row in the matrix" of four that have none (issue #194)
    named, said = _in_the_matrix(), {}
    for name in NAMES:
        diff = json.loads((calibrated.DIFFS / f"{name}.diff.json").read_text(encoding="utf-8"))
        said[name] = diff.get("compared", True)
    assert {name for name, compared in said.items() if compared is not True} == set(said) - named
    # B15 compares its M wave with the controls of Simon et al. (2015), and the row of that measure was made with B11
    assert {name: other for name, other in said.items() if isinstance(other, str)} == {
        "m-wave-supramaximal": "h-reflex-m-wave-published-ia"}
    assert "h-reflex-m-wave-published-ia" in named


def test_the_scenarios_kept_to_compare_are_those_that_the_page_does_not_call_calibrated():
    java = _text(REPO / "remoto-storage/src/main/java/br/remoto/storage/scenario/PublicScenarioCatalog.java")
    listed = re.search(r"TO_COMPARE = java\.util\.Set\.of\(([^)]*)\)", java).group(1)
    assert set(re.findall(r'"([a-z0-9-]+)"', listed)) == set(calibrated.SHOWS_ANOTHER_VALUE)


def test_a_scenario_that_would_lose_something_of_its_own_is_refused(monkeypatch):
    for name in calibrated.SHOWS_ANOTHER_VALUE:
        with pytest.raises(ValueError, match="which the profile replaced"):
            calibrated.remade(name)
    monkeypatch.setattr(calibrated, "TASK_SETTINGS", ("tractSeries",))
    with pytest.raises(ValueError, match="tractStd is of this scenario"):
        calibrated.remade("force-variability-triceps-5-mvc-ageing")
    monkeypatch.setattr(calibrated, "KEPT", {})
    for name, lost in (("delta-f-ta-ageing", "motoneuronLoss"), ("posterior-root-reflexes", "nerveStimulus")):
        with pytest.raises(ValueError, match=lost):
            calibrated.remade(name)


# ---------------------------------------------------------------- the layers of the public scenarios (issue #189)

LAYERS = json.loads((calibrated.DIFFS / "layers.json").read_text(encoding="utf-8"))


def _changes(name):
    """What a scenario changes in the model; one that is not on the adopted profile yet, as it will be on it."""
    if name in WAITING:
        return calibrated.changes_of_the_model(calibrated.remade(name, ADOPTED))
    return calibrated.changes_of_the_model(json.loads((calibrated.DIFFS / f"{name}{calibrated.SUFFIX}").read_text(encoding="utf-8")))


def test_every_public_scenario_is_in_one_layer():
    # main, variant, other, or legacy: with "legacy-" in the id, or kept to compare. One in two places is there twice
    legacy = {p.stem for p in SCENARIOS.glob("legacy-*.json")} | TO_COMPARE
    layers = [*LAYERS["main"], *LAYERS["variants"], *LAYERS["others"], *legacy]
    assert sorted(layers) == sorted(p.stem for p in SCENARIOS.glob("*.json"))


@pytest.mark.parametrize("name", [*LAYERS["main"], *LAYERS["others"]])
def test_a_scenario_that_changes_nothing_in_the_person_has_the_values_of_the_model(name):
    # all of them, but for those that layers.json says that it changes, and why; the numbers are compared cell by cell
    scenario, profile = json.loads((SCENARIOS / f"{name}.json").read_text(encoding="utf-8")), calibrated.profile(ADOPTED)
    assert name not in WAITING and scenario["origin"].get("model") == calibrated.model(profile)
    own = LAYERS["own"].get(name, {})
    assert _changes(name) == set(own) and all(own.values())
    off = {re.sub(r"^settings\.(\w+).*|\[.*\]", r"\1", cell) for cell in _off_profile(scenario["legacy"], profile)}
    assert off <= set(own)


@pytest.mark.parametrize("name", LAYERS["variants"])
def test_a_variant_says_all_that_it_changes_in_the_model(name):
    said = LAYERS["variants"][name]
    assert said and _changes(name) == set(said) and all(said.values())


def test_the_other_texts_of_the_layers_are_of_the_scenarios_that_need_them():
    assert all(LAYERS["others"].values()), "why it is not a main one"
    assert set(LAYERS["own"]) <= {*LAYERS["main"], *LAYERS["others"]}
