"""The package against the real engine: a short run of a public scenario with ``remoto run``.

Skipped when ``remoto-cli.jar`` or Java 25 is not at hand (``REMOTO_JAR``, ``REMOTO_JAVA`` or
``JAVA_HOME``); the CI builds the jar and runs it.
"""

from pathlib import Path

import numpy as np
import pytest

from pyremoto import Scenario, run_local, to_neo, write_nwb
from pyremoto.execute import _find_jar, _find_java

REPO = Path(__file__).resolve().parents[2]
SOLEUS = REPO / "scenarios" / "remoto-17-default-soleus-contraction.json"


def _engine():
    try:
        return _find_jar(REPO / "remoto-cli" / "target" / "remoto-cli.jar"), _find_java(None)
    except FileNotFoundError as e:
        pytest.skip(str(e))


@pytest.fixture(scope="module")
def engine():
    return _engine()


@pytest.fixture(scope="module")
def soleus_run(engine, tmp_path_factory):
    jar, java = engine
    scenario = Scenario.load(SOLEUS)
    return run_local(scenario, tmp_path_factory.mktemp("run"), duration_ms=60, jar=jar, java=java)


def test_the_run_reads_back(soleus_run):
    run = soleus_run
    assert run.status == "DONE" and run.duration_ms == 60 and run.seed == Scenario.load(SOLEUS).seed
    mns = run.spikes("disparos-SOL")
    assert len(mns.neurons) == sum(1 for n in run.neurons if n.nucleus == "SOL" and n.category == "MN")
    assert mns.count == sum(n.spikes for n in mns.neurons) > 0
    force = run.series("forca-SOL")
    assert len(force.times_ms) == pytest.approx(60 / run.step_ms + 1, abs=1)


def test_same_seed_same_spikes_whatever_the_threads(engine, soleus_run, tmp_path):
    jar, java = engine
    again = run_local(SOLEUS, tmp_path / "again", duration_ms=60, threads=1, jar=jar, java=java)
    a, b = soleus_run.spikes("disparos-SOL"), again.spikes("disparos-SOL")
    assert all(np.array_equal(x, y) for x, y in zip(a.trains, b.trains))
    np.testing.assert_array_equal(soleus_run.series("forca-SOL").values, again.series("forca-SOL").values)


def test_exports_of_a_real_run(soleus_run, tmp_path):
    pytest.importorskip("neo")
    pynwb = pytest.importorskip("pynwb")
    block = to_neo(soleus_run)
    assert block.annotations["engine_version"] == soleus_run.engine_version
    path = write_nwb(soleus_run, tmp_path / "soleus.nwb")
    assert not pynwb.validate(path=str(path))


def test_a_changed_scenario_changes_the_run(engine, tmp_path):
    jar, java = engine
    scenario = Scenario.load(SOLEUS)
    assert scenario.table("NEURON_TYPE").set({"QUANTITY": 10}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S") == 1
    run = run_local(scenario, tmp_path / "changed", duration_ms=5, jar=jar, java=java)
    assert sum(1 for n in run.neurons if n.nucleus == "SOL" and n.type == "S") == 10
    # the run keeps the scenario that ran, with the change
    assert run.scenario["legacy"]["tables"]["NEURON_TYPE"] == scenario.data["legacy"]["tables"]["NEURON_TYPE"]
