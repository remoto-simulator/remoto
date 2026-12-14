import pytest

from pyremoto import Scenario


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
