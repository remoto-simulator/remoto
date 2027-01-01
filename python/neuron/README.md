# The motoneuron of ReMoto in the NEURON simulator

One motoneuron of ReMoto, the one of Cisi and Kohn (2008, [10.1007/s10827-008-0092-8](https://doi.org/10.1007/s10827-008-0092-8)),
written again as a cell of [NEURON](https://www.neuronsimulator.org/), and the comparison of the two (issues #218 and #219). The result is in
section 2.3 of [`docs/model-notes/engine.md`](../../docs/model-notes/engine.md).

It is the motoneuron alone: no pool, no afferents, no muscle, no nerve. ReMoto does not use NEURON, and this folder is
not part of the `pyremoto` package.

| File | What it has |
|---|---|
| `pulse_soma.mod` | the spike, and the sodium and potassium conductances in pulses |
| `pulse_calcium.mod` | the persistent calcium current of the dendrite, with the rule `persistentCalcium` `"sustained"` |
| `pulse_synapse.mod` | the excitatory synapse, one process per axon |
| `measure.py` | the cell, from the values of `cells.json`, and its measures |
| `cells.json` | the values of three units of the soleus, with the calcium current and without it; where they come from is below |
| `scenario.py` | the scenario that `cells.json` comes from |
| `protocol.py`, `protocol.json` | what is measured, on both sides, and the tolerances, written before the first comparison |
| `neuron.json` | the measures in NEURON; `MotoneuronAgainstNeuronTest`, of `remoto-core`, compares ReMoto with them |
| `compare.py` | the table of the differences |

## The cell in a script of your own

```python
import json
import measure                      # with this folder in the path, and the mechanisms compiled

cells = json.load(open("cells.json"))["cells"]
protocol = json.load(open("protocol.json"))
measure.variable_step()
cell = measure.Cell(cells[0], protocol)
spikes, soma = cell.run(current=8.3, until=1e9, duration=500, grid=0.05)   # nA, ms, ms, ms
```

Potentials are in mV from rest, and rest is 0. Each compartment has an area of 100 µm², in which 1 mA/cm² is 1 nA and
1 S/cm² is 1 µS: the conductances are the ones of ReMoto, and the geometry has no meaning of its own.

## Running the comparison again

NEURON 9.0.2 was used, from PyPI (`pip install neuron==9.0.2`), on Linux; its packages there are for Linux and macOS, and on
Windows it ran inside WSL. From a working folder outside the repository:

```sh
nrnivmodl REPOSITORY/python/neuron
python REPOSITORY/python/neuron/measure.py neuron.json      # some minutes; --cell 0 to 5 writes only that one, not enough for compare.py
```

The values come from the scenario `maximal-contraction-triceps` with version 2 of the profile of the ankle
(`scenarios/calibrated/profiles/ankle-2.profile.json`, issue #202), which `scenario.py` builds: the public scenario had version 1 then. Version 2 has the
calcium current of the rule `"sustained"` and `gammaCa` 0.3, as `protocol.json` does, and changes no value of these
three motoneurons. So `neuron.json` is the same with the two versions. It is not that of version 5, on which the public scenario is now (issue #194): there the
slow potassium channel of the S and FR units closes at other rates (`BETA` of `gKQ-S` and `gKQ-FR`; section 37.15 of the model notes).

The values, and the measures of ReMoto, come from two tests that only run when they are asked to write a file. From the
top of the repository, with absolute paths:

```sh
python python/neuron/scenario.py /path/scenario.json
./mvnw -pl remoto-core test -Dtest=MotoneuronCellsExportTest -Dremoto.neuron.cells=/path/cells.json -Dremoto.neuron.scenario=/path/scenario.json
./mvnw -pl remoto-core test -Dtest=MotoneuronMeasuresTest -Dremoto.neuron.measures=/path/remoto.json
python python/neuron/compare.py /path/remoto.json python/neuron/neuron.json
```

When the values change, `cells.json` and `neuron.json` are made again together, and the currents of `protocol.py` are chosen again
from the new rheobases.

## What is not here

- **The rule `persistentCalcium` `"original"`,** that of a scenario file without the setting. It inverts the calcium gate at each step or two of the
  integration while the soma is above the threshold, so what it does depends on the step, and there is no equation to write.
- **The membrane with continuous kinetics,** whose equations come from mechanisms of MyoGen that already run in NEURON (section 43 of the
  model notes).
- **The limits of the potential,** −16 and 120 mV in ReMoto. They are not reached.

The mechanisms were written for ReMoto, from the articles and from its Java code. They have the MIT license of the repository.
