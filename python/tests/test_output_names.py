"""The outputs by their English names (issue #199): the table, what the engine writes, and the reading."""

import re
from pathlib import Path

import numpy as np
import pytest

from pyremoto import Run
from pyremoto.__main__ import main
from pyremoto.execute import Client, run_local
from pyremoto.output_names import (GROUPS, KINDS, OUTPUTS, check_measures, english_kind, english_name, file_kind, file_measure,
                                   file_name, groups_without, output_group)
from pyremoto.sweep import sweep_local

REPO = Path(__file__).resolve().parents[2]
ENGINE = REPO / "remoto-core" / "src" / "main" / "java" / "br" / "remoto" / "core" / "engine" / "legacy"

#: One name for each place of the table, to write the names of a run with.
EXAMPLES = {"<M>": ["SOL", "TA"], "<pool>": ["SOL", "SOL-Ia", "IN_ext-RC", "DT-CM_ext", "DT-excitatory_RC"],
            "<tract>": ["CM_ext", "excitatory_RC"], "<type>": ["Ia", "FF"], "<n>": ["1", "851"]}


def _written(pattern: str) -> list[str]:
    names = [pattern]
    for place, values in EXAMPLES.items():
        names = [n.replace(place, v) for n in names for v in values] if place in pattern else names
    return names


def test_no_two_outputs_have_the_same_name_in_either_language():
    english, files = [e for e, _ in OUTPUTS], [f for _, f in OUTPUTS]
    assert len(set(english)) == len(english) and len(set(files)) == len(files)
    all_english = [n for e in english for n in _written(e)]
    assert len(set(all_english)) == len(all_english)
    # a name is the same in the two, or an English one is of no other file
    assert {e for e, f in OUTPUTS if e != f}.isdisjoint(files)


@pytest.mark.parametrize("english, file", OUTPUTS)
def test_each_name_leads_to_the_other_and_to_itself(english, file):
    for e, f in zip(_written(english), _written(file)):
        assert english_name(f) == e and file_name(e) == f
        assert english_name(e) == e and file_name(f) == f


def test_a_name_that_is_not_in_the_table_stays():
    for name in ("x", "force", "force-", "emg-sync", "krenn2026/emg", "forca-nova-SOL"):
        assert english_name(name) == name and file_name(name) == name
    assert english_name("krenn2026/disparos-SOL") == "krenn2026/spikes-SOL"


def test_every_output_the_engine_writes_is_in_the_table():
    # The names are written in two classes of the engine: one with a muscle, a pool or a tract in it is a
    # text that ends in a hyphen, and a fixed one is the first argument of the call that writes it. The
    # test of the public scenarios (PublicScenariosTest) looks at the names that come out of the runs.
    names = set()
    for source in ("LegacyResults.java", "LegacyOutputs.java"):
        code = (ENGINE / source).read_text(encoding="utf-8")
        names.update(re.findall(r'"([a-z][a-z-]*-)"', code))
        names.update(re.findall(r'(?:catalog\.add|sink\.\w+|jointSeries)\("([a-z][a-z-]*[a-z])"', code))
        names.update(re.findall(r'\w+\(sink, "([a-z][a-z-]*[a-z])"', code))
    files = {f.partition("<")[0] for _, f in OUTPUTS}
    unknown = names - files
    assert not unknown, f"outputs with no English name in output_names.json: {sorted(unknown)}"
    # and the table has no name that the engine does not write, but for the catalog itself
    assert files - names == {"catalogo"}, "names of output_names.json the engine does not write"


def test_the_kinds():
    assert [english_kind(file) for _, file in KINDS] == ["spikes", "series", "table"]
    assert file_kind("series") == file_kind("serie") == "serie"
    with pytest.raises(ValueError, match="'spikes', 'series', 'table'"):
        file_kind("tables")


def test_the_outputs_of_a_measure():
    assert file_measure("mean(force-SOL,1000,5000)") == "mean(forca-SOL,1000,5000)"
    assert file_measure("M = p2p( emg-raw-SOL , 5, 28)") == "M = p2p( emg-bruto-SOL , 5, 28)"
    assert file_measure("count(spikes-SOL)") == "count(disparos-SOL)"
    assert file_measure("coherence(spikes-SOL+spikes-MG,1000,11000,1,5,12)") == \
        "coherence(disparos-SOL+disparos-MG,1000,11000,1,5,12)"
    for same in ("mean(forca-SOL)", "p2p(torque,1,2)", "not a measure", "mean()", ""):
        assert file_measure(same) == same


def test_the_groups_a_run_may_leave_out():
    assert GROUPS == ("force", "emg", "membrane")
    for name, group in (("force-SOL", "force"), ("forca-um-SOL-3", "force"), ("torque", "force"), ("joint-angle", "force"),
                        ("emg-raw-SOL", "emg"), ("emg-bruto-um-SOL-3", "emg"), ("signals-SOL-S-1", "membrane"),
                        ("spikes-SOL", None), ("table-summary", None), ("not-an-output", None)):
        assert output_group(name) == group, name
    assert groups_without(None) == [] and groups_without("emg") == ["emg"]
    assert groups_without(("emg", "membrane")) == ["emg", "membrane"]


def test_what_cannot_be_left_out_is_refused_before_running():
    for call in (lambda: run_local("no-such-scenario", without="spikes"),
                 lambda: sweep_local("no-such-scenario", "seed", [1], ["count(spikes-SOL)"], without=["emgs"]),
                 lambda: Client("http://localhost:1").submit(public_scenario_id="x", without=["emgs"])):
        with pytest.raises(ValueError, match="there are force, emg, membrane; the spikes are always saved"):
            call()
    with pytest.raises(ValueError, match="needs the output 'force-SOL'.*of the group 'force'"):
        sweep_local("no-such-scenario", "seed", [1], {"f": "mean(force-SOL)"}, without="force")
    check_measures(["count(spikes-SOL)", "p2p(emg-SOL,7,25)", "not a measure"], ["force"])


# ---------------------------------------------------------------- a run


@pytest.fixture
def run(run_dir):
    with Run(run_dir) as r:
        yield r


def test_the_two_names_give_the_same_data(run):
    for output in run.outputs():
        english, file = run[output.english_name], run[output.name]
        if output.kind == "disparos":
            assert english.neurons == file.neurons and len(english.trains) == len(file.trains)
            assert all(np.array_equal(a, b) for a, b in zip(english.trains, file.trains))
        elif output.kind == "serie":
            assert np.array_equal(english.values, file.values) and english.unit == file.unit
        elif output.quantity == "signals":
            assert english.columns.keys() == file.columns.keys()
            assert all(np.array_equal(english.columns[c], file.columns[c]) for c in file.columns)
        else:
            assert english == file
        assert run.catalog[output.english_name] is run.catalog[output.name] is output
        assert output.name in run and output.english_name in run


def test_a_run_lists_the_english_names(run):
    assert list(run)[:3] == ["force-SOL", "emg-SOL", "muscle-length-normalized-SOL"]
    assert [o.english_name for o in run.outputs("spikes")] == [
        "spikes-SOL", "spikes-soma-SOL", "spikes-SOL-Ia", "spikes-DT-CM_ext", "spikes-DT-excitatory_RC"]
    assert run.outputs("spikes") == run.outputs("disparos") and run.outputs("table") == run.outputs("tabela")
    with pytest.raises(ValueError, match="no kind 'tables'"):
        run.outputs("tables")
    assert repr(run.catalog["forca-SOL"]) == \
        "Output('force-SOL', series, file='forca-SOL', unit='N', label='Muscle force')"


def test_the_catalog_keeps_the_names_of_the_files(run):
    # what a script that goes through the catalog finds is what it found
    assert list(run.catalog)[0] == "forca-SOL" and run.catalog["force-SOL"].name == "forca-SOL"
    assert run.catalog.get("force-SOL").name == "forca-SOL" and run.catalog.get("force-TA") is None
    assert "force-TA" not in run.catalog and 3 not in run.catalog


def test_an_unknown_name_says_the_closest(run):
    with pytest.raises(KeyError, match="no output 'spike-SOL' in this run; the closest are spikes-SOL"):
        run["spike-SOL"]
    with pytest.raises(KeyError, match="force-SOL"):
        run.series("forca-TA")
    with pytest.raises(FileNotFoundError, match="the closest are table-summary"):
        run.table("table-sumary")
    with pytest.raises(ValueError, match="'force-SOL' is of the kind 'series', not 'spikes'"):
        run.spikes("force-SOL")
    with pytest.raises(KeyError, match="no output 'zzz' in this run") as unlike:
        run["zzz"]
    assert "closest" not in str(unlike.value)


def test_tables_by_either_name(run):
    assert run.table("table-parameters") == run.table("tabela-parametros")
    assert run.table("catalog") == run.table("catalogo")


def test_info_shows_both_names(run_dir, capsys):
    assert main(["info", str(run_dir)]) == 0
    text = capsys.readouterr().out
    assert "spikes (5): spikes-SOL (disparos-SOL), " in text
    assert "series (4): force-SOL (forca-SOL), emg-SOL, " in text
    assert "table (3): signals-SOL-S-1 (sinais-SOL-S-1), " in text


def test_a_run_says_what_it_did_not_save(run_dir):
    import json
    manifest = json.loads((run_dir / "manifest.json").read_text(encoding="utf-8"))
    with Run(run_dir) as complete:
        assert complete.without == () and "without" not in complete.provenance()
    (run_dir / "manifest.json").write_text(json.dumps(manifest | {"without": ["emg", "membrane"]}), encoding="utf-8")
    with Run(run_dir) as r:
        assert r.without == ("emg", "membrane") and r.provenance()["without"] == "emg, membrane"
        for read in (lambda: r.series("emg-raw-TA"), lambda: r["emg-bruto-TA"], lambda: r.signals("signals-TA-S-1")):
            with pytest.raises(KeyError, match="did not save .* made without '(emg|membrane)'"):
                read()
        with pytest.raises(FileNotFoundError, match="made without 'membrane'"):
            r.table("sinais-TA-S-1")
        with pytest.raises(KeyError, match="no output 'force-TA' in this run"):
            r["force-TA"]
