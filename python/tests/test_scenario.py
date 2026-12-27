import json
from pathlib import Path

import pytest

from pyremoto import Scenario, run_local, sweep_local


def test_read_edit_and_save(scenario_dict, tmp_path):
    s = Scenario(scenario_dict)
    assert s.name == "Synthetic" and s.seed == 17 and s.duration_ms == 10.0 and s.step_ms == 0.05
    s.seed, s.duration_ms = 3, 500
    t = s.table("NEURON_TYPE")
    assert t.columns == ["CD_NUCLEUS", "CD_NEURON_TYPE", "QUANTITY"] and len(t) == 4
    assert [r["CD_NEURON_TYPE"] for r in t.rows(CD_NUCLEUS="SOL")] == ["S", "FR", "FF"]
    assert t.set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S") == 1
    s.settings["cdMotoneuronModel"] = "continuous"
    again = Scenario.load(s.save(tmp_path / "s.json"))
    assert again.seed == 3 and again.duration_ms == 500.0
    assert again.table("NEURON_TYPE").rows(CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")[0]["QUANTITY"] == 400
    assert again.settings == {"cdMotoneuronModel": "continuous"}
    # where the engine reads them: beside the tables, not at the top of the file, which it ignores
    assert again.data["legacy"]["settings"] == {"cdMotoneuronModel": "continuous"} and "settings" not in again.data


def test_copy_is_independent(scenario_dict):
    s = Scenario(scenario_dict)
    c = s.copy()
    c.table("NEURON_TYPE").set({"QUANTITY": 0})
    assert all(r["QUANTITY"] > 0 for r in s.table("NEURON_TYPE"))


def test_unknown_names_are_refused(scenario_dict):
    s = Scenario(scenario_dict)
    with pytest.raises(KeyError):
        s.table("NO_SUCH_TABLE")
    with pytest.raises(KeyError):
        s.table("NEURON_TYPE").set({"QUANTTY": 1})
    with pytest.raises(ValueError):
        Scenario({"name": "x"}).tables
    with pytest.raises(ValueError):
        Scenario({"name": "x"}).settings


def _with_tract():
    return Scenario({"name": "t", "seed": 1, "durationMs": 10.0, "legacy": {"tables": {"NEURON_TYPE": {
        "columns": ["CD_NUCLEUS", "CD_NEURON_TYPE", "CD_CATEGORY", "QUANTITY"],
        "rows": [["DT", "CM_ext", "TR", 400], ["SOL", "S", "MN", 75]]}}}})


def test_set_tract_trains_from_lists(tmp_path):
    s = _with_tract()
    assert s.set_tract_trains("DT:CM_ext", [[5.0, 1.5], [], [0, 2]]) == 4
    assert s.table("NEURON_TYPE").rows(CD_NEURON_TYPE="CM_ext")[0]["QUANTITY"] == 3
    assert s.settings["tractSpikeTrains"] == {"DT:CM_ext": [[1.5, 5.0], [], [0.0, 2.0]]}
    again = Scenario.load(s.save(tmp_path / "s.json"))
    assert again.data["legacy"]["settings"]["tractSpikeTrains"]["DT:CM_ext"][0] == [1.5, 5.0]


def test_set_tract_trains_from_csv(tmp_path):
    f = tmp_path / "trains.csv"
    f.write_text("axon,time_ms\n2,7.5\n0,3\n2,1.25\n\n", encoding="utf-8")
    s = _with_tract()
    assert s.set_tract_trains("DT:CM_ext", f) == 3
    assert s.settings["tractSpikeTrains"]["DT:CM_ext"] == [[3.0], [], [1.25, 7.5]]
    assert s.set_tract_trains("DT:CM_ext", str(f), axons=5) == 3
    assert s.table("NEURON_TYPE").rows(CD_NEURON_TYPE="CM_ext")[0]["QUANTITY"] == 5
    with pytest.raises(ValueError):
        s.set_tract_trains("DT:CM_ext", f, axons=2)


def test_set_tract_trains_refuses_what_the_engine_would(tmp_path):
    s = _with_tract()
    for bad in ([[-1.0]], [[2.0, 2.0]], [[float("nan")]]):
        with pytest.raises(ValueError):
            s.set_tract_trains("DT:CM_ext", bad)
    with pytest.raises(ValueError):
        s.set_tract_trains("CM_ext", [[1.0]])
    with pytest.raises(KeyError):
        s.set_tract_trains("DT:NO_SUCH", [[1.0]])
    f = tmp_path / "bad.csv"
    f.write_text("0,1\nx,2\n", encoding="utf-8")
    with pytest.raises(ValueError):
        s.set_tract_trains("DT:CM_ext", f)
    assert "tractSpikeTrains" not in s.settings


TRAINS = Path(__file__).resolve().parent / "data" / "tract_trains"
TRAIN_CASES = json.loads((TRAINS / "cases.json").read_text(encoding="utf-8"))["cases"]


def test_a_new_scenario_has_the_rule_of_the_article():
    """The default of a new scenario (issue #222), as in the copies of the site, and that of the public ones (issue #226):
    NewScenarioTest, in Java, reads all of them."""
    published = Scenario.load(H_REFLEX)
    assert published.settings["persistentCalcium"] == "sustained"
    assert Scenario.new(H_REFLEX).data == published.data
    old = _without_the_rule()
    new = Scenario.new(old)
    assert new.settings.pop("persistentCalcium") == "sustained"
    assert new.data["legacy"]["tables"] == old.data["legacy"]["tables"], "and nothing else changes"


def _without_the_rule() -> Scenario:
    """The public scenario as it was before it had the rule."""
    base = Scenario.load(H_REFLEX)
    del base.settings["persistentCalcium"]
    return base


def test_the_original_rule_counts_with_the_pulse_membrane_and_the_current_on():
    """What the warning is about: CalciumRule, in Java, says the same (NewScenarioTest)."""
    s = _without_the_rule()
    assert not s._runs_the_original_calcium(), "the current is off"
    s.table("MISCELLANEOUS").set({"VALUE": 0.3}, PROPERTY="gammaCa")
    assert s._runs_the_original_calcium(), "a file without the rule"
    s.settings["persistentCalcium"] = "original"
    assert s._runs_the_original_calcium()
    s.settings["cdMotoneuronModel"] = "mnModelContinuous"
    assert not s._runs_the_original_calcium()
    s.settings["cdMotoneuronModel"] = "mnModelPulse"
    s.settings["persistentCalcium"] = "sustained"
    assert not s._runs_the_original_calcium()
    s.settings["persistentCalcium"] = "original"
    s.table("MISCELLANEOUS").set({"VALUE": None}, PROPERTY="gammaCa")
    assert not s._runs_the_original_calcium(), "a level it cannot read is for the simulator to refuse"
    s.data["legacy"]["tables"]["MISCELLANEOUS"] = {"rows": []}
    assert not s._runs_the_original_calcium()
    empty = Scenario({"id": "x"})
    assert not empty._runs_the_original_calcium() and empty.data == {"id": "x"}


def test_a_new_scenario_keeps_the_current_its_base_runs_with():
    base = _without_the_rule()
    base.table("MISCELLANEOUS").set({"VALUE": 0.3}, PROPERTY="gammaCa")
    assert Scenario.new(base).settings["persistentCalcium"] == "original", "a base without the rule and with the current on"
    assert "persistentCalcium" not in base.settings, "the base is not touched"
    base.settings["cdMotoneuronModel"] = "mnModelContinuous"
    assert Scenario.new(base).settings["persistentCalcium"] == "sustained", "the other membrane does not read the rule"
    base.settings["persistentCalcium"] = "original"
    assert Scenario.new(base).settings["persistentCalcium"] == "original", "a rule already there stays"


def test_a_file_without_the_rule_is_loaded_and_written_without_it(tmp_path):
    """What the simulator receives is what the file has, so it goes on meaning "original" (RemotoCliTest runs such a file)."""
    old = json.loads(Path(H_REFLEX).read_text(encoding="utf-8"))
    del old["legacy"]["settings"]["persistentCalcium"]
    rows = old["legacy"]["tables"]["MISCELLANEOUS"]
    level = next(r for r in rows["rows"] if r[rows["columns"].index("PROPERTY")] == "gammaCa")
    level[rows["columns"].index("VALUE")] = 0.3
    stored = tmp_path / "old.json"
    stored.write_text(json.dumps(old), encoding="utf-8")
    Scenario.load(stored).save(tmp_path / "again.json")
    again = json.loads((tmp_path / "again.json").read_text(encoding="utf-8"))
    assert again == old
    assert "persistentCalcium" not in again["legacy"].get("settings", {})


@pytest.mark.parametrize("case", TRAIN_CASES, ids=lambda c: f"{c['file']}-{c.get('axons')}")
def test_tract_trains_csv_as_the_editor_reads_it(case):
    # issue #138: the files that TractTrainsCsvTest of remoto-core reads for the editor of the
    # browser; the same file gives the same trains, and the same number of axons, in both
    s = _with_tract()
    if "error" in case:
        with pytest.raises(ValueError):
            s.set_tract_trains("DT:CM_ext", TRAINS / case["file"], axons=case.get("axons"))
        assert "tractSpikeTrains" not in s.settings
        return
    s.set_tract_trains("DT:CM_ext", TRAINS / case["file"], axons=case.get("axons"))
    assert s.settings["tractSpikeTrains"]["DT:CM_ext"] == case["trains"]
    assert s.table("NEURON_TYPE").rows(CD_NEURON_TYPE="CM_ext")[0]["QUANTITY"] == len(case["trains"])


H_REFLEX = Path(__file__).resolve().parents[2] / "scenarios" / "legacy-h-reflex-m-wave.json"


def _nerves(s):
    return {r["CD_NERVE"]: (r["STIMULUS_SPINAL_ENTRY"], r["STIMULUS_END_PLATE"]) for r in s.table("NERVE")}


def test_scale_nerves_by_a_factor_or_by_size():
    # issue #124: every distance of NERVE times the size of the person over that of the subject
    base = Scenario.load(H_REFLEX)
    assert _nerves(base) == {"CPN": (0.66, 0.14), "PTN": (0.6, 0.2)}
    by_factor = base.copy()
    assert by_factor.scale_nerves(1.1) == {"CPN": {"spinal_entry": 0.726, "end_plate": 0.154},
                                           "PTN": {"spinal_entry": 0.66, "end_plate": 0.22}}
    by_size = base.copy()
    by_size.scale_nerves(size=187, reference=170)
    assert _nerves(by_size) == _nerves(by_factor) == {"CPN": (0.726, 0.154), "PTN": (0.66, 0.22)}
    # nothing else of the scenario changes
    by_factor.table("NERVE").set({"STIMULUS_SPINAL_ENTRY": 0.66, "STIMULUS_END_PLATE": 0.14}, CD_NERVE="CPN")
    by_factor.table("NERVE").set({"STIMULUS_SPINAL_ENTRY": 0.6, "STIMULUS_END_PLATE": 0.2}, CD_NERVE="PTN")
    assert by_factor.data == base.data


def test_scale_nerves_takes_the_height_declared_for_the_subject():
    # issue #140: without reference, the size is a height in m against the 1.70 m of the subject
    base = Scenario.load(H_REFLEX)
    assert Scenario.SUBJECT_HEIGHT_M == 1.70
    by_height, given = base.copy(), base.copy()
    assert by_height.scale_nerves(size=1.87) == given.scale_nerves(size=1.87, reference=1.70)
    assert by_height.data == given.data
    assert _nerves(by_height) == {"CPN": (0.726, 0.154), "PTN": (0.66, 0.22)}
    for size in (187, 0.4, 3):  # cm, or not a height in m
        with pytest.raises(ValueError, match="needs reference"):
            base.copy().scale_nerves(size=size)
    assert base.copy().scale_nerves(size=99, reference=90)["PTN"] == {"spinal_entry": 0.66, "end_plate": 0.22}


def test_scale_nerves_takes_the_measured_distances():
    s = Scenario.load(H_REFLEX)
    got = s.scale_nerves(1.1, measured={"PTN": {"end_plate": 0.25}})
    assert got["PTN"] == {"spinal_entry": 0.66, "end_plate": 0.25}
    assert got["CPN"] == {"spinal_entry": 0.726, "end_plate": 0.154}
    only = Scenario.load(H_REFLEX)
    only.scale_nerves(measured={"CPN": {"spinal_entry": 0.7, "end_plate": 0.12}})
    assert _nerves(only) == {"CPN": (0.7, 0.12), "PTN": (0.6, 0.2)}


@pytest.mark.parametrize("call, error", [
    (lambda s: s.scale_nerves(size=180), ValueError),  # a height in cm needs reference
    (lambda s: s.scale_nerves(reference=170), ValueError),
    (lambda s: s.scale_nerves(1.1, size=180, reference=170), ValueError),
    (lambda s: s.scale_nerves(0), ValueError),
    (lambda s: s.scale_nerves(float("nan")), ValueError),
    (lambda s: s.scale_nerves(True), ValueError),
    (lambda s: s.scale_nerves(measured={"PTM": {"end_plate": 0.2}}), KeyError),
    (lambda s: s.scale_nerves(measured={"PTN": {"endplate": 0.2}}), KeyError),
    (lambda s: s.scale_nerves(measured={"PTN": {"end_plate": -0.1}}), ValueError),
])
def test_scale_nerves_refuses(call, error):
    s = Scenario.load(H_REFLEX)
    before = _nerves(s)
    with pytest.raises(error):
        call(s)
    assert _nerves(s) == before, "a refused call changes nothing"


def test_move_stimulus_keeps_the_length_of_the_nerve():
    # issue #126: the distal point of a study of conduction, on the same nerve
    s = Scenario.load(H_REFLEX)
    assert s.move_stimulus("PTN", end_plate=0.08) == {"spinal_entry": 0.72, "end_plate": 0.08}
    assert _nerves(s) == {"CPN": (0.66, 0.14), "PTN": (0.72, 0.08)}
    assert s.move_stimulus("PTN", 0.2) == {"spinal_entry": 0.6, "end_plate": 0.2}
    assert s.data == Scenario.load(H_REFLEX).data
    assert s.move_stimulus("CPN", 0.8) == {"spinal_entry": 0.0, "end_plate": 0.8}


@pytest.mark.parametrize("call, error", [
    (lambda s: s.move_stimulus("PTM", 0.1), KeyError),
    (lambda s: s.move_stimulus("PTN", -0.01), ValueError),
    (lambda s: s.move_stimulus("PTN", 0.81), ValueError),
    (lambda s: s.move_stimulus("PTN", True), ValueError),
    (lambda s: s.move_stimulus("PTN", "0.1"), ValueError),
])
def test_move_stimulus_refuses(call, error):
    s = Scenario.load(H_REFLEX)
    with pytest.raises(error):
        call(s)
    assert _nerves(s) == {"CPN": (0.66, 0.14), "PTN": (0.6, 0.2)}


# ---------------------------------------------------------------- public scenarios that left (issue #195)

REPO = Path(__file__).resolve().parents[2]
FORMER = REPO / "scenarios" / "remoto-16-recruitment-calibrated.json"


def test_the_table_of_former_scenarios_is_the_one_the_server_reads():
    ours = REPO / "python" / "src" / "pyremoto" / "former_scenarios.json"
    theirs = REPO / "remoto-storage/src/main/resources/br/remoto/storage/scenario/former-scenarios.json"
    assert json.loads(ours.read_text(encoding="utf-8")) == json.loads(theirs.read_text(encoding="utf-8"))


@pytest.mark.parametrize("ask", [
    Scenario.load,
    lambda path: run_local(path, jar=__file__, java=__file__),
    lambda path: sweep_local(path, "seed", [1, 2], measures={"f": "mean(forca-SOL)"}, jar=__file__, java=__file__),
], ids=["load", "run_local", "sweep_local"])
def test_a_scenario_that_left_says_what_to_use_instead(ask):
    with pytest.raises(FileNotFoundError, match=r"\(A32\) was withdrawn\. Use legacy-recruitment-ramp instead\. "
                                                r"The last release that has it is 4\.9\.0\."):
        ask(FORMER)


def test_the_former_name_of_a_scenario_says_the_new_one():
    """Issue #193: the scenario is still here, under a name that says what it does."""
    with pytest.raises(FileNotFoundError, match=r"the scenario aidp-force-task-s1 \(G2\) is now called "
                                                r"legacy-force-task-demyelinated\. The last release with the old name is 4\.9\.0\."):
        Scenario.load(REPO / "scenarios" / "aidp-force-task-s1.json")


def test_a_copy_kept_from_an_earlier_release_loads(tmp_path):
    kept = Scenario.load(REPO / "scenarios" / "legacy-recruitment-ramp.json").save(tmp_path / FORMER.name)
    assert Scenario.load(kept).seed == 16


def test_a_file_never_known_is_only_missing(tmp_path):
    with pytest.raises(FileNotFoundError) as e:
        Scenario.load(tmp_path / "other.json")
    assert "withdrawn" not in str(e.value)
