# The scenario file

A scenario is a JSON file, a text that any editor opens. It is the same file everywhere: the one the
editor in the browser saves, the one *Export* downloads, the one `remoto run` runs and the one
`Scenario.load` reads. Normally you do not need to open it: the editor in the browser changes everything.
This chapter is for whoever is going to change scenarios by program (sweeps, optimization, generating many
scenarios) and needs to know where each thing is.

## The structure

```json
{
  "name": "Soleus contraction",
  "description": "...",
  "schemaVersion": 1,
  "seed": 17,
  "durationMs": 5000,
  "stepMs": 0.05,
  "engine": "legacy",
  "legacy": {
    "format": "remoto-legacy-db/1",
    "idConfiguration": 17,
    "tables": { "NEURON_TYPE": { "columns": [...], "rows": [[...], [...]] }, "...": {} },
    "settings": { "cdMuscleModel": "hill" }
  }
}
```

| Field | What it is |
|---|---|
| `name`, `description` | The name and the description, as they appear in the list |
| `origin` | Only in the public scenarios: where each one came from and the name it had until release 4.9.0. The simulation does not read it |
| `schemaVersion` | The version of the format: 1 |
| `seed` | The seed of the random draws, a whole number |
| `durationMs` | The simulated duration, in ms |
| `stepMs` | The integration step, in ms |
| `engine` | The engine: `"legacy"`, the published models of ReMoto |
| `legacy.tables` | The configuration of the model, in tables: the same ones as the database of the original ReMoto |
| `legacy.settings` | The options added in ReMoto 4 (muscle and joint models, pulse width, series...). Missing or empty: everything as in the original |

Each table has `columns`, the list of the column names, and `rows`, a list of rows, each row a list of
values in the order of the columns.

## The tables and the screens of the editor

| Table | What it holds | Screen of the editor |
|---|---|---|
| `NEURON_TYPE` | One row per neuron type of each pool: motoneurons (S, FR, FF), afferents (Ia, II, Ib), interneurons (RC, IaIn, IbIn, gII) and tracts (pool `DT`). Quantity, active, thresholds, axon, geometry; in the tracts, the distribution and the mean interval | Neural Elements; Motoneurons; Sensory Fibers; Interneurons; Descending Commands |
| `DESCENDING_COMMANDS` | The signal that modulates each tract | Descending Commands |
| `CONDUCTANCE_TYPE` | One row per synaptic pathway: maximum conductance, connectivity, delay, compartment, active | Synapses - connections |
| `MARKOV_TYPE` | The kinetics of the synapses of each cell type and the voltage-dependent channels (`gNaM-S`, `gKQ-FF`...) | Synapses - kinetics; Conductances |
| `SYNAPTIC_DYNAMICS` | Depression and facilitation of each pathway | Synapses - dynamics |
| `INJECTED_CURRENT` | The current injected into each neuron type | Injected Current |
| `NERVE` | The stimulus of each nerve (PTN, CPN) | Nerve Stimulation |
| `MOTORUNIT_TYPE` | The twitch and the MUAP of each type of motor unit | Muscles and EMG; Muscles and Tendons |
| `HILL_TYPE_MUSCULOTENDON_PARAMETERS` | The parameters of the Hill muscle, by muscle | Muscles and Tendons |
| `MU_POSITION` | The position of each motor unit in the section of the muscle | Muscles and EMG |
| `MISCELLANEOUS` | General properties, one per row (`PROPERTY`, `VALUE`): refractory periods, spreads, thicknesses, positions of the pools, noise of the EMG | The "all pools" sections of several screens |
| `CONFIGURATION`, `NUCLEUS`, `CATEGORY`, `JOINTS`, `INTERFACE_PARAMETERS`, `SCENARIO_MODELS`, `NOTHING` | Support tables of the original database. They do not need to be changed | — |

### The columns that are changed most

| Table | How to find the row | Columns |
|---|---|---|
| `NEURON_TYPE` | `CD_NUCLEUS` (`SOL`, `MG`, `LG`, `TA`, `IN_ext`, `IN_flex`, `DT`) and `CD_NEURON_TYPE` (`S`, `FR`, `FF`, `Ia`, `II`, `Ib`, `RC`, `IaIn`, `IbIn`, `gII`, `CM_ext`...) | `QUANTITY`, `ACTIVE` (1 or 0); `THRESHOLD1` and `THRESHOLD2` (the threshold, "from" and "to", in mV); `AXON_VELOCITY1/2` (m/s); `AXON_THRESHOLD1/2` (mA). In the tracts: `DISTRIBUTION`, `MEAN` (the ISI mean, in ms), `STD` |
| `NERVE` | `CD_NERVE` (`PTN` or `CPN`) | `ACTIVE`, `START`, `STOP` (ms), `PEAK` (mA), `FREQUENCY` (Hz), `STIMULUS_SPINAL_ENTRY`, `STIMULUS_END_PLATE` (m) |
| `CONDUCTANCE_TYPE` | `CD_NUCLEUS` (the target), `CD_NUCLEUS_PRE` (the origin) and `CD_CONDUCTANCE_TYPE` (`AF Ia-MN S`, `TR CM_ext-MN FF`, `IN RC-MN S`, `MN S-IN RC`...) | `GMAX` (nS), `CONNECTIVITY` (%), `DELAY` (ms), `COMPARTMENT` (`S` soma, `D` dendrite), `ACTIVE` |
| `INJECTED_CURRENT` | `CD_NUCLEUS` and `CD_NEURON_TYPE` | `ACTIVE`, `IMAX` (nA), `COMPARTMENT`, `CD_SIGNAL`, `TINI`, `TFIN`, `AMP`, `FREQ`, `WIDTH`, `DELAY` |
| `DESCENDING_COMMANDS` | `CD_NEURON_TYPE` (the tract) | `CD_SIGNAL` (the shape), `MOD_TYPE` (`ISI` or rate), `TINI`, `TFIN`, `AMP`, `FREQ`, `WIDTH`, `DELAY` |
| `MISCELLANEOUS` | `PROPERTY` | `VALUE` |

With `MOD_TYPE` `rate`, the rate of each axon of a tract is `1000/MEAN` (the `MEAN` of its row of
`NEURON_TYPE`, in ms: the plateau, in spikes/s) plus the value of the signal of `DESCENDING_COMMANDS`;
with `MEAN` 0 it is the signal alone. The engine reads `MEAN` as a whole number of ms, as the
original database stored it (7.06 runs as 7 ms, 142.9 spikes/s), so a plateau of `MEAN` is 1000/n
spikes/s; any other plateau goes into the signal, with `MEAN` 0. A plateau with an oscillation on
it is therefore a `MEAN` and a
`sine` or `AM` signal, as in C4, C5, C8 and C1; a sum below zero gets the interval
of a rate of zero, 2000 ms (engine `rate1`). A tract has one row in `DESCENDING_COMMANDS`, so one
signal, and the plateau holds from the start of the run: an oscillation on a ramp or on a series
(the ReMoto_AIDP scenarios) has to be written into the series (`tractSeries`), with points dense enough
for its frequency, since the series is interpolated linearly between them.

In the files, the indirect tracts have their internal names: `RBE_ext` and `RBE_flex` (on the screen,
ExcINs) and `RBI_ext` and `RBI_flex` (InhINs).

The safest way to find out where a field is: change it in the editor in the browser, export the scenario
before and after, and compare the two files.

### The options of ReMoto 4 (`settings`)

| Key | What it is |
|---|---|
| `cdJointModel` | The joint model (isometric, inverted pendulum, position task, imposed angle) |
| `cdMuscleModel` | The muscle model (for example `"hill"`) |
| `cdSpindleModel`, `cdGtoModel`, `cdEMGModel`, `cdMotoneuronModel` | The models of the spindle, of the tendon organ, of the MUAP and of the membrane of the motoneuron |
| `jointAngle`, `kneeAngle`, `percentageOfMVC` | The initial angle of the ankle, the knee angle and the load of the position task |
| `gammaDynamic`, `gammaStatic` and the gains of the spindle | The fusimotor drive |
| `spindleMass` | The mass of the intrafusal fibers of the Mileusnic spindle: `"original"` (the default), that of the source, or `"none"` |
| `spindleChain` | What the chain fiber of the Mileusnic spindle gives to the afferents: `"original"` (the default), nothing, so `primaryBag2AndChainGain` and `secondaryBag2AndChainGain` reach bag2 only, or `"source"`, a part of its own with the same two gains, as in Mileusnic et al. (2006) |
| `persistentCalcium` | The persistent calcium current of the pulse membrane: `"sustained"`, 5.2 to 4 mV below the threshold of the spike and on while the soma is above it, as in Elias, Chaud and Kohn (2012), or `"original"`, at the threshold of the tables, whose result depends on the integration step. A new scenario and the public ones with that membrane have `"sustained"`, and the editor always writes the key. A file without it means `"original"`, wherever it is read, and `remoto` warns when a scenario runs with that rule. It needs `gammaCa` above 0 |
| `fastDepressionTau`, `fastDepressionVariation` | A second, fast component of the depression of the synapses with `"D"` in `SYNAPTIC_DYNAMICS`: each spike lowers a factor by `fastDepressionVariation` percent (0 to less than 100), which recovers towards 1 with `fastDepressionTau` ms, multiplied with the slow depression. 0, the default, is none (issue #163) |
| `jointAngleSignal`, `gammaDynamicSignal`, `gammaStaticSignal`, `jointTorqueSignal` | Signals over time: `shape`, `tini`, `tfin`, `amp`, `freq`, `width`, `delay`, `modFreq`, `modFactor` and, in the series, `points`. `jointTorqueSignal` is an external torque on the foot in the position task (N·m, positive into dorsiflexion), the hand of an examiner, added to the torque of the muscles |
| `positionJoint` | The mechanics of the foot in the position task: `stiffness` (N·m/rad) and `viscosity` (N·m·s/rad) of the joint and `inertia` (kg·m²) of the foot about the ankle; any may be left out. Without them, those of the original: 320, 1.1 and 0.0072 |
| `nerveStimulus` | Per nerve: `pulseWidth` (ms), `thresholdModel` and the time constants `tauMotor` and `tauSensory`; with `thresholdModel` `"node"`, the `temperature` of the nodes of Ranvier (°C, 15 to 45; 36 without it), their rates and conductances by their Q10; `pulseSteps`, how many steps each pulse lasts: `"original"` (the default), `"first"`, as many as the first pulse of the train, or `"width"`, the pulse width over the step; `thresholdFluctuation`, the coefficient of variation of the threshold of each axon from one stimulus to the next (0, the default, is one threshold for the whole run; 0.0165 in human motor axons, Hales et al., 2004); `secondPulseInterval` (ms), a second pulse on the same nerve that long after the start of each pulse, and `secondPulsePeak` (mA), its intensity, that of the first without it. The second pulse is given only if it starts by the end of the stimulus (`STOP`) |
| `tractSeries` | The points of the series modulation of each tract |
| `tractOrderSeries` | The order of the gamma process of each tract over time, as pairs `[time (ms), order]`; each order holds until the next, and `tractStd` before the first |
| `tractSpikeTrains` | Spike trains in place of the gamma process of a tract (`"DT:CM_ext": [[12.5, 30.1], [], ...]`): one list of times (ms) per axon, from 0 and only going forward, as many lists as the quantity of the tract. Each spike reaches the synapses at the step nearest its time, and two spikes of an axon nearer than a step reach them together, in the same step. The generator still takes its draws, so the rest of the run is the same realization of the seed; its rate, order and modulation no longer reach the synapses, but they still set how many numbers it draws, and changing them gives another realization. In Python, `Scenario.set_tract_trains` reads them from a CSV file of lines `axon,time_ms`, and the editor, on the *Descending Commands* screen, reads the same file by the same rules and downloads the trains of a tract as such a file |
| `storedNeurons` | Which neurons store signals |
| `axonConductionBlock` | The blocked fraction of each pool |
| `axonSegment` | A stretch of the motor axons of each pool, in m from the end plate (`from`, `to`), where the blocked ones are blocked and every one conducts at `velocityFactor` times its velocity; without it, the block holds along the whole axon |
| `axonVelocityDistribution` | The conduction velocities drawn from a truncated Gaussian, as in ReMoto_AIDP: per pool (`"SOL"`) or afferent (`"SOL:Ia"`), `mean`, `sd`, `min` and `max` in m/s; sorted, the slowest to the first S unit |
| `subjectSeed` | The seed of the subject, a whole number: the draws that build the subject (the thresholds and velocities of the axons, the thresholds of the neurons, the random positions of the motor units, the connections, the MUAP of the Fortran and the velocities of the truncated Gaussian) follow it, and the `seed` of the scenario keeps the rest. One subject with two seeds gives two trials of the same person |
| `skinTemperature` | The temperature of the skin of the limb (°C, 15 to 45): every motor axon changes its velocity by 1.1 m/s and every afferent by 1.7 m/s per degree from 32 °C, after every draw. Without it, the velocities of the tables |
| `hillActivation` | The activation of each Hill muscle: `"raikova"` (`"SOL": "raikova"`) for that of ReMoto_AIDP, with the twitch of Raikova of each unit in place of that of second order |
| `hillAcceleration` | The acceleration of each Hill muscle: `"fortran"` (`"SOL": "fortran"`) for that of ReMoto_AIDP, (F_T − F·cos α)/(m·cos α), in place of (F_T·cos α − F·cos² α)/m; the equilibrium is the same, the effective inertia is m·cos α instead of m/cos α |
| `momentArmScale` | The moment arm of each muscle at the ankle times a factor (`"SOL": 1.25`), more than 0 and up to 3, and the change of its musculotendon length from 0° times the same factor; the length at 0° stays. 1, or no key, is the arm of the original |
| `hillShortRangeStiffness` | The short-range stiffness of the cross-bridges in each Hill muscle, which the original did not have: `[gamma, criticalStretch, relaxationMs]` (`"SOL": [280, 0.0057, 100]`), a force in parallel with the active element, gamma times the active force at the length of the fiber times its stretch from a reference length over the optimal length, none in shortening and constant past the critical stretch (De Groote, Allen and Ting, 2017, Eq. 3, with their gamma and critical stretch); the reference length, which the source does not define, follows the fiber with the time constant in ms, never above it and never more than the critical stretch below it; gamma 0, or no key, is the original |
| `hillCompression` | The force that resists the compression of the fibers in each Hill muscle at short lengths, which is in the source of the model and the original did not have: `[strength, rate, length]` (`"SOL": [0.020, 21, 0.70]`, the values of the source for human muscle). With the fibers under `length`, over the optimal length, the activation times strength·(e^(rate·(length − l)) − 1) of the maximal force is taken from the force of the muscle (Cheng, Brown and Loeb, 2000, Table 1); strength 0, or no key, is the original |
| `muapModel` | The MUAP of each muscle: `"fortran"` (`"SOL": "fortran"`) for that of the Fortran ReMoto, with curves of peak 0.51 and 0.69 of the amplitude factor and 5% of dispersion per unit |
| `muapFirstOrderFraction` | The fraction of the units of each muscle whose MUAP has the first-order curve of Hermite-Rodriguez (`"SOL": 0.9`), from 0 to 1: with the MUAP of the original they are spread evenly along the pool, with that of the Fortran each unit draws it; 0.5, or no key, is the original, which gives each curve to half of the units |
| `motoneuronLoss` | The lost fraction of each pool (`"SOL": 0.3`), counted from the largest motoneuron down; the lost ones never fire |
| `afferentLoss` | The lost fraction of each type of afferent (`"SOL:Ia": 0.2`), counted from the largest fiber down; the lost ones fire neither from their receptor nor from a stimulus |
| `presynapticInhibition` | Per type of afferent and motoneuron pool (`"Ia>SOL"`, the Ia terminals on the soleus motoneurons): `source` (`"TA:Ia"`), `gain` (0 to 1), `latency` and `tau` (ms), all four needed; the spikes of the source scale down the release of those terminals |
| `reinnervation` | The fraction of the fibers of the lost motoneurons of each pool that the ones that stay adopt (`"SOL": 1`); the twitch and the MUAP of each unit that stays grow by the same factor, and with 1 the pool recovers the maximum force of the whole pool |
| `reinnervationRule` | How those fibers are shared, per pool: `"uniform"` (the default, the same factor for every unit) or `"neighbors"` (`"SOL": "neighbors"`), the rule of Sleutjes et al. (2023), where the fibers of each lost unit go to eight units that stay, drawn at random and ranked by size; the fibers adopted in all are the same |
| `recurrentDischarge` | The F wave, per pool: the probability, from 0 to 1, that an antidromic invasion of a soma sends a discharge back down the axon, 1 ms later (`"SOL": 0.01`); each invasion draws on its own, from a generator of each motoneuron. Without it, 0: the invasion stops at the soma, as in the original |
| `fasciculationRate` | Fasciculations, per pool: the mean rate, in Hz, from 0 to 100, of the ectopic discharges of each motoneuron (`"SOL": 0.001`), at random, as a Poisson process, from a generator of each motoneuron. Without it, 0: no fasciculation, as in the original |
| `fasciculationOrigin` | Where those discharges start, per pool: `"distal"` (the default), at the terminal of the axon, whence they reach the muscle at once and go up the whole axon to the soma, colliding with the spikes coming down, as the spike of a nerve stimulus does; or `"proximal"` (`"SOL": "proximal"`), at the soma end of the axon, where they fire the soma and go down the axon as a spike of the soma does |
| `tractSizeWeight` | The weight of the synapses of the descending tracts by the size of the motoneuron, per pool (`"TA": 1.75`): an exponent k from 0 (the default, the original) to 4. A synapse of a tract on a motoneuron of input resistance Rn weighs max(1, (Rn0 / Rn)^k), Rn0 that of the S unit of lowest input resistance, so the S units keep the conductance of the original and the FR and FF units get more; the synapses of the afferents and of the interneurons do not change |
| `tractSynapticDelay` | The spread of the delays of the synapses of a descending tract on the motoneurons, per tract (`"DT:CM_ext": 10`), in ms, from 0 to 20. Each of those synapses gets the delay of its type plus a number drawn once for it, uniform from 0 to the spread, from a generator of its own (that of the subject when there is one), so the connections, the conductances and every other draw stay those of the run without the key. A spike of an axon then reaches the motoneurons it contacts at different instants, which widens the peak of the short-term synchrony between them (section 21.4 of `MODEL-NOTES.md`). Without it, 0: every synapse has the delay of its type, as in the original |
| `emgCrosstalk` | The crosstalk of the surface EMG, per pair of muscles "source>electrode" (`"MG>SOL": 0.1`): the fraction, from 0 to 1, of the EMG of the source that the electrode over the other muscle picks up. A muscle with a fraction onto it gets the outputs `emg-eletrodo-bruto-<muscle>` and `emg-eletrodo-<muscle>`, its own EMG plus those fractions, raw and with the noise and the filter of `emg-<muscle>`; its own EMG does not change. Without it, 0: no electrode output, as in the original |
| `muscleFatigue` | The fatigue of the motor units, per type (`"MG:FF": 0.0186`): the fraction of its force a unit loses for each second of full activation, and the time to peak of its twitch grows by 0.379 times the percentage lost, with no recovery (Potvin and Fuglevand, 2017). Without it, or with 0, the units never tire |
| `persistentModulation` | The factor of the persistent currents of each pool (`"SOL": 1.5`), 0 or more: it scales together the gain of the calcium current of the dendrite and, in the continuous kinetics, the persistent sodium of the soma; 1 leaves them as they are |
| `persistentSodium` | Per type of motoneuron (`"SOL:S"`): `from` and `to`, the persistent sodium conductance of the continuous-kinetics membrane at the first and the last motoneuron of the type, in mS/cm². Without it, the conductance runs along the pool, from 0.43 to 0.67 |
| `slowPotassiumActivation` | Per type of motoneuron (`"SOL:S"`): `from` and `to`, the potential at which the slow potassium of the continuous-kinetics membrane activates (the half-activation of the opening rate of the gate) at the first and the last motoneuron of the type, in mV from rest. Without it, 55 in every type |
| `afferentGammaOrder`, `synapseDistanceDecay`, `muDistribution` | The gamma order of the afferents, the decay of the synapses with distance and the distribution of the motor units |

A missing key takes the default, which is always the behavior of the original ReMoto.

## Changing by program

In Python, `Scenario` opens the file and `table` gives access to each table:

```python
from pyremoto import Scenario

s = Scenario.load("legacy-h-reflex-m-wave")
print(s.name, s.seed, s.duration_ms, s.step_ms)
print(s.tables)                                        # the names of the tables

print(s.table("NERVE").rows(CD_NERVE="PTN"))           # the rows that match the filter
s.table("NERVE").set({"PEAK": 20}, CD_NERVE="PTN")     # the intensity of the pulse, 20 mA
s.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")

s.seed = 3
s.duration_ms = 100
s.name = "H reflex, 20 mA"
s.save("reflexo-h-20mA.json")
```

`rows(...)` returns the rows as dictionaries; `set(values, filter)` changes the given columns in every row
that matches the filter and returns how many it changed. Check that it changed the ones you expected.
`s.settings` is the dictionary of the options of ReMoto 4, and can be changed directly:
`s.settings["cdMuscleModel"] = "hill"`.

On the command line, `remoto sweep --param` points to a cell with the same logic,
`TABLE:KEY=VALUE:COLUMN`, or to an option, `settings.path`:

```
remoto sweep scenario.json --param NERVE:CD_NERVE=PTN:PEAK --range 9:25:1 --measure "p2p(emg-SOL,25,50)"
remoto sweep scenario.json --param settings.nerveStimulus.PTN.pulseWidth --values 0.2,0.5,1 --measure "p2p(emg-SOL,25,50)"
```

## Checking a file

A scenario changed by hand can end up inconsistent. Before running a campaign:

```
remoto validate my-scenario.json
```

The command reads the file as the engine would read it and says what is wrong (a missing table, a signal
whose window does not fit the shape, a duration that exceeds the limit of steps). The *Import…* of the
browser does the same check.
