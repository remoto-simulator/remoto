"""The comparison of a later version of the profile on the measures of the gate (python/gate/seen.py), on made-up data.

Nobody runs the twelve measures on that version before the tag whose model it is, so the engine here is the made-up one of
``test_gate_analysis.py``. The first tests hold what the gate tested as it was: the program of the comparison changes nothing of it.
"""
import hashlib
import json
import subprocess
import sys
from pathlib import Path

import pytest

GATE = Path(__file__).resolve().parents[2] / "python" / "gate"
if not GATE.is_dir():
    pytest.skip("outside the repository", allow_module_level=True)
sys.path[:0] = [str(GATE), str(Path(__file__).resolve().parent)]

import compare  # noqa: E402
import conditions as c  # noqa: E402
import experiment  # noqa: E402
import predict  # noqa: E402
import seen  # noqa: E402
from test_gate_analysis import MadeUp, _git, _made, coarse  # noqa: E402, F401

#: The 80 scenarios of ``experiment.every_condition`` with the code and the files of the tag v4.14.0, without what is only
#: read by people: the name, the description and the origin.
SCENARIOS_OF_THE_GATE = "43b99774392bfccb15e3051fc36ce574a0b726d9afe99f6654d6c5b3a1bbcbe9"


@pytest.fixture
def version_5():
    c.use("ankle-5")
    yield
    c.use("ankle-3")


def _digest(conditions):
    total = hashlib.sha256()
    for name, scenario in conditions:
        data = json.loads(json.dumps(scenario.data))
        for said in ("name", "description", "origin"):
            data.pop(said, None)
        total.update(json.dumps([name, data], sort_keys=True, ensure_ascii=False).encode("utf-8"))
    return total.hexdigest()


def test_the_scenarios_of_the_gate_are_those_of_its_tag():
    assert (c.PROFILE, c.PROFILE_VERSION) == ("ankle-3", 3) and "ankle-3" not in c.SEEN
    assert predict.one_model()["version"] == 3
    assert _digest(experiment.every_condition()) == SCENARIOS_OF_THE_GATE


def test_the_gate_comes_back_after_another_version():
    c.use("ankle-5")
    try:
        assert predict.one_model()["version"] == 5
        assert _digest(experiment.every_condition()) != SCENARIOS_OF_THE_GATE
        original = (c.COMPARATOR,)
        other = _digest(experiment.every_condition(original))
    finally:
        c.use("ankle-3")
    assert _digest(experiment.every_condition(original)) == other, "the model before the calibration has no profile"
    assert _digest(experiment.every_condition()) == SCENARIOS_OF_THE_GATE


def test_version_5_has_its_own_values_and_the_tasks_of_the_gate(version_5):
    one, four = (c.base(c.CALIBRATED, k) for k in (1, 4))
    assert c.times_the_axons(one, c.TRICEPS) == c.times_the_axons(four, c.TRICEPS) == 4.5
    assert [r["VALUE"] for r in one.table("MISCELLANEOUS").rows(PROPERTY="axonThresholdSTD")] == [0.15]
    assert one.settings["nerveStimulus"]["PTN"]["pulseSteps"] == "width"
    # the tasks: the same durations and turns, and the slow input of measure 6 as deep
    five = {name: s for name, s in experiment.every_condition((c.CALIBRATED,))}
    c.use("ankle-3")
    three = {name: s for name, s in experiment.every_condition((c.CALIBRATED,))}
    assert set(five) == set(three)
    for name in five:
        a, b = five[name], three[name]
        assert (a.duration_ms, a.step_ms, a.seed) == (b.duration_ms, b.step_ms, b.seed), name
        assert a.settings.get("jointAngleSignal") == b.settings.get("jointAngleSignal"), name
    command = "calibrated-06-x1-hold"
    assert five[command].settings["tractSeries"] == three[command].settings["tractSeries"]


def _version(**more):
    return {"profile": "ankle-5", "tag": "v0", "commit": "abc", "engine": "made up", **more}


def _values(lab):
    return json.loads(seen.write(lab, _version()).read_text(encoding="utf-8"))


def test_a_file_of_the_comparison_says_what_it_is(version_5, coarse, tmp_path):  # noqa: F811
    with pytest.raises(predict.NotReady, match="runs are missing"):
        seen.write(MadeUp(tmp_path, offline=True), _version())
    assert experiment.run(MadeUp(tmp_path, jobs=4), c.MEASURES, (c.CALIBRATED,)) == []
    assert not [p for p in tmp_path.rglob("comparator*")], "the model before the calibration does not run again"
    data = _values(MadeUp(tmp_path, offline=True))
    assert data["purpose"] == seen.PURPOSE and "not a gate" in data["purpose"]
    assert len(data["values"]) == 12 * 2 * len(c.SEEDS) and {v["model"] for v in data["values"]} == {c.CALIBRATED}
    assert (tmp_path / "seen-ankle-5.json").exists() and not (tmp_path / "predictions.json").exists()
    with pytest.raises(ValueError, match="predictions are not those of the protocol"):
        compare.compare(data)       # the program of the gate does not take it
    found = seen.compared(data, _made())
    assert [r["measure"] for r in found["measures"]] == list(c.MEASURES)


def test_the_hits_are_by_the_rule_of_the_gate_and_there_is_no_verdict():
    gate = _made()                  # version 3 on the median of people, and the original out of the quartiles
    own = [dict(v) for v in _made()["values"] if v["model"] == c.CALIBRATED]
    for v in own:
        if v["measure"] == 7 and v["step_factor"] == 0.5:
            v["value"] = 64.5       # out at half the step alone
        if v["measure"] == 11 and v["seed"] <= 3:
            v |= {"value": None, "why": "no reflex"}
    found = seen.compared({"purpose": seen.PURPOSE, "values": own}, gate)
    assert [r["measure"] for r in found["measures"] if not r[seen.NOW]["hit"]] == [7, 11]
    assert found["groups"]["nerve"] == {"of": 2, seen.NOW: 1, seen.THEN: 2, seen.ORIGINAL: 0}
    # the numbers of the gate are those of its own program
    first = compare.compare(gate)
    for row, then in zip(found["measures"], first["measures"]):
        assert row[seen.THEN] == then[c.CALIBRATED] and row[seen.ORIGINAL] == then[c.COMPARATOR]
    page = seen.text(found, {"profile": "ankle-5", "tag": "v0", "engine": "made up", "commit": "abc", "seeds": [1, 2, 3, 4, 5]})
    assert "had been seen" in page and "| all | 10 of 12 | 12 of 12 | 0 of 12 |" in page
    assert "- measure 11: no reflex" in page and "passes" not in page and "Verdict" not in page
    with pytest.raises(ValueError, match="not a file of seen.py"):
        seen.compared({"values": own}, gate)


def test_the_model_is_that_of_the_tag_and_the_programs_may_be_newer(tmp_path):
    for path in ("python/gate/a.py", "scenarios/b.json", "python/gate/tasks/c.json"):
        (tmp_path / path).parent.mkdir(parents=True, exist_ok=True)
        (tmp_path / path).write_bytes(b"1\n")
    _git(tmp_path, "init")
    _git(tmp_path, "config", "core.autocrlf", "false")
    _git(tmp_path, "add", ".")
    _git(tmp_path, "commit", "-m", "one")
    with pytest.raises(predict.NotReady):
        seen.frozen("v1", tmp_path)
    _git(tmp_path, "tag", "-a", "v1", "-m", "v1")
    (tmp_path / "python/gate/a.py").write_bytes(b"2\n")
    with pytest.raises(predict.NotReady, match="has changes"):
        seen.frozen("v1", tmp_path)
    _git(tmp_path, "commit", "-a", "-m", "two")
    said = seen.frozen("v1", tmp_path)
    assert said["tag"] == "v1" and said["commit"] != said["tag_commit"] and len(said["tag_commit"]) == 40
    for path, change in (("scenarios/b.json", lambda p: p.write_bytes(b"2\n")),
                         ("scenarios/b.json", lambda p: p.rename(tmp_path / "python/gate/b.json")),
                         ("python/gate/tasks/c.json", lambda p: p.write_bytes(b"2\n"))):
        change(tmp_path / path)
        _git(tmp_path, "add", "-A")
        _git(tmp_path, "commit", "-m", "three")
        with pytest.raises(predict.NotReady, match=f"1 files differ, such as {path}"):
            seen.frozen("v1", tmp_path)
        _git(tmp_path, "reset", "--hard", said["commit"])


def test_the_jar_is_that_of_the_tag(monkeypatch):
    monkeypatch.setattr(predict, "engine_of", lambda jar, java: "ReMoto 4.15.0 Engine one")
    assert seen.engine_of_tag(Path("x.jar"), "java", "v4.15.0") == "ReMoto 4.15.0 Engine one"
    with pytest.raises(predict.NotReady, match="not that of v4.15.1"):
        seen.engine_of_tag(Path("x.jar"), "java", "v4.15.1")


def test_the_runs_of_the_gate_again(coarse, tmp_path):  # noqa: F811
    first, label = tmp_path / "first", {**predict.one_model(), "name": "ReMoto ankle model", "status": "under test"}
    with seen.as_labelled(label):
        assert predict.one_model() == label
        experiment.run(MadeUp(first, jobs=4))
        deposited = {"values": [vars(v) for v in experiment.predictions(MadeUp(first, offline=True))]}
    assert predict.one_model() != label, "the label is that of the profile again"
    before = {p: p.stat().st_mtime_ns for p in first.rglob("*")}
    with seen.as_labelled(label):
        values = seen.values_again(seen.Reader(first), deposited)
        assert len(values) == 2 * 12 * 2 * len(c.SEEDS) and all(v["equal"] and v["same"] for v in values)
        reader = seen.Reader(first)
        for model in c.MODELS:
            for measure in c.MEASURES:
                experiment.Experiment(reader, model).value(measure, 1.0, 1)
        runs = seen.runs_again(reader, MadeUp(tmp_path / "again", jobs=4), lambda line: None)
        kinds = {r["kind"] for r in runs}
        assert kinds == {"run", "sweep"} and all(r["same"] for r in runs) and len(runs) == len(reader.asked)

        class Other(MadeUp):
            def _simulate(self, scenario, series, muscles):
                record = super()._simulate(scenario, series, muscles)
                if "series:torque" in record.arrays:
                    record.arrays["series:torque"][-1] += 1e-12 + abs(record.arrays["series:torque"][-1]) * 1e-15
                return record

        other = seen.runs_again(reader, Other(tmp_path / "other", jobs=4), lambda line: None)
        assert {r["same"] for r in other if "triangle" in r["label"] or "twitch" in r["label"]} == {False}
        assert {r["same"] for r in other if r["kind"] == "sweep"} == {True}
    assert {p: p.stat().st_mtime_ns for p in first.rglob("*")} == before, "the folder of the gate is only read"
    with pytest.raises(predict.NotReady, match="the folder has the runs of"):
        with seen.as_labelled({**label, "version": 4}):
            predict.one_model()


def test_the_deposited_file_is_the_one_of_the_notes(tmp_path):
    notes = (c.REPO / "docs" / "model-notes" / "calibration-and-person.md").read_text(encoding="utf-8")
    assert seen.DEPOSITED in notes
    (tmp_path / "predictions.json").write_text("{}", encoding="utf-8")
    with pytest.raises(predict.NotReady, match="is not the deposited file"):
        seen._deposited(tmp_path / "predictions.json")


def test_the_program_asks_for_what_a_command_needs():
    done = subprocess.run([sys.executable, str(GATE / "seen.py"), "run", "--profile", "ankle-5"], capture_output=True, text=True)
    assert done.returncode == 2 and "run needs tag, out" in done.stderr


def test_a_defect_of_the_analysis_is_said(capsys):
    values = [{"measure": 1, "seed": 2, "step_factor": 0.5, "why": why} for why in (None, "no reflex", f"{experiment.DEFECT}: KeyError: x")]
    assert seen.defects({"values": values[:2]}) == 0 and capsys.readouterr().err == ""
    assert seen.defects({"values": values}) == 1
    assert "measure 1, seed 2, step x0.5: " in capsys.readouterr().err


def test_values_of_another_analysis_are_refused(tmp_path, capsys):
    path = tmp_path / "seen-ankle-5.json"
    path.write_text(json.dumps({"purpose": seen.PURPOSE, "code_sha256": "other", "values": []}), encoding="utf-8")
    assert seen.main(["compare", str(path), "--predictions", str(path)]) == 2
    assert "another version of the analysis (other)" in capsys.readouterr().err


def test_the_folder_of_the_gate_takes_no_runs(tmp_path, monkeypatch, capsys):
    monkeypatch.setattr(seen, "_deposited", lambda path: {"values": []})
    jar = tmp_path / "x.jar"
    jar.write_bytes(b"")
    for out in (tmp_path, tmp_path / "in"):
        assert seen.main(["same", "--first", str(tmp_path), "--predictions", "p", "--out", str(out), "--jar", str(jar)]) == 2
        assert "another folder" in capsys.readouterr().err
    assert [p.name for p in tmp_path.iterdir()] == ["x.jar"]
