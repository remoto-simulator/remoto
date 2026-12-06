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
