# pyremoto

ReMoto from Python: run a scenario, read its results, and export them to
[Neo](https://neo.readthedocs.io) and to [Neurodata Without Borders](https://nwb.org), so that
simulated spike trains, EMG and force go through the same analysis tools as recordings.

The package reads and writes the files of ReMoto as they are; it does not reimplement the model.
A run comes from the command-line runner (`remoto run`), from a ReMoto server through its REST API,
or from the `.zip` of **Export** on the results screen of the site.

## Install

From ReMoto 4.10.0 on, the package is on PyPI. It needs Python 3.10 or newer, and brings the rest: the
runner of ReMoto, the public scenarios and, through [jdk4py](https://pypi.org/project/jdk4py/), Java 25.

```bash
pip install pyremoto                # running scenarios, reading runs, the API client
pip install "pyremoto[neo]"         # + export to Neo
pip install "pyremoto[nwb]"         # + export to NWB
pip install "pyremoto[calibrate]"   # + calibration of a descending command (Optuna, SciPy)
pip install "pyremoto[analysis]"    # + filters and the measures of a steady contraction (SciPy)
pip install "pyremoto[datasets]"    # + the readers of the public datasets (SciPy, h5py)
```

The package has the version of ReMoto: `pip install pyremoto==4.10.0` installs ReMoto 4.10.0, so a
script can name the version that made its results. The Python interface may still change in a minor
release (4.10 to 4.11), and the [changelog](https://github.com/remoto-simulator/remoto/blob/master/CHANGELOG.md) says so.

`python -m pyremoto version` says which runner and which Java it uses, and the version of the engine.
jdk4py has Java for Linux and macOS (x86-64 and arm64) and for Windows (x86-64). On another machine,
such as Windows on ARM, install Java 25 apart.

To work on ReMoto itself, install from a clone of the repository, and build the runner. This needs a
JDK 25:

```bash
pip install -e "./python[test]"
./mvnw -pl remoto-cli -am package -DskipTests    # remoto-cli/target/remoto-cli.jar
```

## Run a scenario

```python
from pyremoto import Scenario, run_local

scenario = Scenario.load("legacy-soleus-contraction")
scenario.seed = 3
scenario.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")

run = run_local(scenario, "results/soleus-400", duration_ms=500, threads=4)
```

A public scenario goes by its id, as above; `public_scenario_ids()` lists them. `Scenario.load` and
`run_local` also take the path of a file, and a file with that name comes first.

`Scenario.load` gives the file as it is. The public scenarios with the pulse membrane have
`persistentCalcium` at `"sustained"`, as a copy made on the site, so raising the persistent calcium current
(`gammaCa`) in any of them gives the current of the article. A file without that setting means `"original"`,
whose result depends on the integration step: a run with it gives a `RuntimeWarning`, and
`scenario.settings["persistentCalcium"] = "sustained"` changes it.

The other warnings of the runner come to Python in the same way, as a `RuntimeWarning`.

`run_local` finds the runner in `jar=`, then in `REMOTO_JAR`, then in
`remoto-cli/target/remoto-cli.jar` under the current folder, and then in the package. Java comes from
`java=`, `REMOTO_JAVA`, `JAVA_HOME`, the `PATH` and then jdk4py: in `JAVA_HOME` and on the `PATH`, one
older than 25 is passed over; in the first two, it is an error. The number of threads never changes the
result. The folder has to be
new or empty: the runner refuses one that already has files (exit code 2, raised as `RunFailed`),
so that the files of two runs do not mix; run the example again with another folder, or delete
this one. Without a folder, the run goes to a new temporary one.

On a server, through the API (the address is the simulator's, ending in `/simulator`):

```python
from pyremoto import Client

client = Client("http://localhost:8081/simulator")
run = client.run(public_scenario_id="legacy-soleus-contraction")
run = client.run(scenario)                 # a scenario of your own, edited as above
```

The server keeps scenarios and runs in an area tied to a cookie, which the client keeps while it
lives; there are no accounts. `submit`, `wait` and `download` do the three steps of `run` one at a
time.

`run_batch` runs a scenario several times on the server, with its seed plus 0, 1, ..., as
`remoto sweep --seeds`, and returns the summary the server computes with the same code
(`n`, `mean`, `sd`, `se`, `ci95Low`, `ci95High` per measure):

```python
summary = client.run_batch(public_scenario_id="legacy-soleus-contraction",
                           repetitions=10, measures=["mean(force-SOL,1000,5000)"])
```

`submit_batch`, `wait_batch` and `batch_summary` do its steps one at a time.

## Sweep a parameter

`sweep_local` is `remoto sweep` from Python: the same scenario run once for each value of a
parameter, with the measures of each simulation computed by the runner. The parameter and the
measures are written as on the command line (`remoto sweep --help`).

```python
from pyremoto import sweep_local

rows = sweep_local("legacy-soleus-contraction", "seed", [1, 2, 3],
                   {"units": "units(spikes-SOL,300,1000)", "rate": "rate(spikes-SOL,300,1000)"},
                   duration_ms=1000)
rows[0]                                    # {'seed': 1.0, 'units': 296.0, 'rate': 12.5578}
```

Each row is a dict with the parameter and each measure under its name. A measure that does not
exist in a simulation (no unit fired steadily, an empty window) is `nan`, never zero.
`references=` gives the reference distribution of a `_coverage` measure, `out=` keeps `sweep.csv`.

`design=` runs a table instead of one parameter, as `remoto sweep --design`: one simulation per row,
each with its own parameters and its own seed, as simulation-based inference needs. It is a CSV
file, or a list of dicts from the address of each parameter to its value, with `"seed"` for the
seed of the row. Each row runs as its scenario would run alone and comes back in the order of the
design, with its seed and the engine that ran it (`"engineVersion"`).

```python
tract = "NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN"
rows = sweep_local("legacy-soleus-contraction",
                   measures={"force": "mean(force-SOL)", "spikes": "count(spikes-SOL)"},
                   design=[{tract: 4, "durationMs": 60, "seed": 17}, {tract: 5, "durationMs": 80, "seed": 5}])
rows[1]               # {tract: 5.0, 'durationMs': 80.0, 'seed': 5, 'engineVersion': 'remoto-legacy-2b5-...-aff1',
                      #  'force': 0.0470469, 'spikes': 10.0}
```

## Sensitivity of the measures to the parameters

`pyremoto.sensitivity` tells which parameter of a scenario moves which measure, over the whole
range of every parameter at once (issue #131), with numpy alone. A design gives the rows of a
`sweep_local` design, and the measures of its runs, in its order, give the indices:

- `morris_design` and `morris`: the screening of Morris (1991), one parameter at a time along random
  trajectories through a grid. `mu_star`, the mean absolute elementary effect (per the whole range,
  in the unit of the measure), ranks the parameters; `sigma` says how much the effect depends on
  where it was taken (a curve, an interaction).
- `sobol_design` and `sobol`: the first-order and total Sobol indices (Saltelli et al., 2010; Jansen,
  1999), the share of the variance of the measure that a parameter explains alone and in any way,
  with bootstrap intervals. The seed of each run is a factor too, by default, so its total index is
  the share of the variance that comes from the draws of the run.

```python
from pyremoto import sweep_local
from pyremoto.sensitivity import sobol_design, sobol

bounds = {"settings.motoneuronLoss.SOL": (0.0, 0.9), "settings.reinnervation.SOL": (0.0, 1.0)}
design = sobol_design(bounds, 256, seed=1)          # 256 × (2 parameters + seed + 2) runs
rows = sweep_local("legacy-h-reflex-m-wave", design=design.rows,
                   measures={"M": "p2p(emg-raw-SOL,5,28)"})
indices = sobol(design, [row["M"] for row in rows])
indices["settings.motoneuronLoss.SOL"].total        # and .first, .total_ci, .first_ci
indices["seed"].total                               # the share of the draws of the run
```

A measure that does not exist in a run (`nan`) leaves out what needs it, and `n` of each index
counts what was used. `python/examples/disease_sensitivity.py` is the study of issue #131: the
parameters of a neuropathy against the M waves and the H reflex of the ankle.

## Infer the parameters from the measures of an exam

`pyremoto.inference` estimates the parameters of a scenario from the measures of one exam, with
their uncertainty (issue #112), with numpy alone. The method is emulator-based Bayesian inference:

1. `prior_design` draws runs from a uniform prior over the bounds of the parameters, each with a seed
   of its own, for `sweep_local(design=...)`.
2. `fit_surrogate` trains a small neural network on the logarithm of their measures. It answers in
   microseconds, and its error on the runs it held out is kept (`error`).
3. `Bank` holds draws of the prior with the surrogate's measures at each. `Bank.posterior` gives the
   posterior of the measures of one person, each with the coefficient of variation of its exam
   (the noise of repeated exams of one person, from a study of test-retest). The posterior is a
   reweighting of the draws; the error of the surrogate is added to the noise of the exam.
4. `Posterior` gives the mean, the standard deviation and the central `interval` of each parameter,
   the effective sample size `ess`, and `draw`, rows of the posterior to run again in ReMoto: a
   conclusion of the surrogate is checked in a run.

`recovery` is the recovery test: runs of known parameters that the surrogate did not see get the
noise of the exam (`add_noise`), and each parameter gets the coverage of its central intervals (how
often the interval of a level holds the true value, against a 99% band) and the contraction of its
posterior (0 when the measures say nothing of it, 1 when they fix it).

```python
from pyremoto import sweep_local
from pyremoto.inference import Bank, add_noise, fit_surrogate, prior_design, recovery
import numpy as np

bounds = {"settings.motoneuronLoss.SOL": (0.0, 0.9), "settings.reinnervation.SOL": (0.0, 1.0)}
measures = {"amp": "amp(emg-raw-SOL,5,70,5)", "lat": "latency(emg-raw-SOL,5,70,5)"}
noise = {"amp": 0.236, "lat": 0.095}                   # coefficients of variation of the exam
design = prior_design(bounds, 1200, seed=1)
rows = sweep_local("exam.json", measures=measures, design=design.rows)
surrogate = fit_surrogate(design.rows[:1000], rows[:1000], bounds, list(noise), seed=1)
bank = Bank(surrogate, seed=1)
posterior = bank.posterior({"amp": 3.1, "lat": 6.2}, noise)
posterior.interval(0.9)                                # {name: (low, high)}
rng = np.random.default_rng(1)
test = recovery(bank, design.rows[1000:], [add_noise(r, noise, rng) for r in rows[1000:]], noise)
test.parameters["settings.reinnervation.SOL"].coverage   # {0.5: ..., 0.8: ..., 0.9: ..., 0.95: ...}
```

Every measure must be positive (an absent response has no logarithm), and a parameter the measures do
not see keeps the prior as its posterior. `python/examples/disease_inference.py` is the study of issue
#112: the five parameters of the neuropathy of issue #131 from the M waves and the H reflex of the
ankle, with the noise of an exam (section 18 of `MODEL-NOTES.md`).

## Calibrate a descending command

`calibrate` searches the properties of a descending tract that bring the measures of a scenario to
their targets: the number of axons, the probability of connection of an axon with each motoneuron,
the mean rate of each axon and, when asked, the order of its gamma process. The search is the
Tree-structured Parzen Estimator of [Optuna](https://optuna.org); the motoneurons are not touched.
It returns a `Calibration`, and each candidate it tried is a `Trial`.

```python
from pyremoto import Scenario, calibrate, rate_targets

scenario = Scenario.load("legacy-soleus-contraction")
targets = rate_targets("spikes-SOL", mean_hz=10, sd_hz=2, from_ms=500, to_ms=1500)
found = calibrate(scenario, targets, duration_ms=1500, n_trials=25,
                  space={"axons": (100, 1000), "connectivity": (0, 1),
                         "rate_hz": (10, 250), "order": (1, 10)})

found.params                               # the best command: axons, connectivity, rate_hz, order
found.measures, found.cost                 # what it gave, and how far from the targets
found.scenario.save("calibrated.json")     # the scenario with that command written in
found.trials                               # every candidate, a Trial: number, params, measures, cost
found.last_drop, found.near(0.1)           # when the cost stopped falling, and the commands near the best
```

**The targets** are measures of `remoto sweep` with the value each should have. `rate_targets`
writes the mean and the standard deviation across units of the discharge rate (`rate_mean` and
`rate_sd`: the rate of a unit is 1000 over its mean interspike interval in the window, for the
units with three intervals or more). Any other measure works the same way, a force for example:
`{"mean(force-SOL,500,1500)": 150}`. So does the common input of the motoneurons,
`{"coherence(spikes-SOL,1000,11000,1,5,12)": 0.3}`: the mean coherence from 1 to 5 Hz between the
spike trains of two groups of 12 units, the definition of `cumulative_coherence` (below), and between
two nuclei with `spikes-SOL+spikes-MG`.

**The cost** of a candidate is `relative_error`: the sum over the targets of
`|target − simulated| / |target|`. With the two targets of `rate_targets` it is the cost of the
calibration published with MyoGen (Sîmpetru et al., 2026, eq. 1). That article says the standard
deviation of the rate follows eq. 9 of Watanabe et al. (2013), the variability of the rate of one
unit in time; the optimization script MyoGen publishes
(`examples/02_finetune/01_optimize_dd_for_target_firing_rate.py`) takes the standard deviation
across units of their mean rates, which is `rate_sd` here, and adds two penalties that are not in
the article. This package follows the equation of the article with the standard deviation of the
script, and no penalty. A candidate whose measure does not exist (a pool that does not fire) costs
`undefined=1000`, far above any error. `weights={measure: weight}` multiplies the error of a target,
1 for each one without a weight; a target of weight 0 is measured and does not count.

**The space.** Without `space`, 100 to 1000 axons, a probability of 0 to 1 and 10 to 250 Hz, the
ranges of that article, and the tract keeps the process the scenario gives it. `"order": (low,
high)` searches the gamma order too, a continuous number (engine `gam1` or later: before it only
the whole part of the order counted). A property left out of the space stays as it is, and
`nuclei=["SOL"]` limits the connectivity to those pools.

**Several tracts, and a common modulation.** `tract=["CM_ext", "RBE_ext"]` searches the properties of
each tract with its own values, and the parameters are named by the tract (`"CM_ext.rate_hz"`). A
range given for `"rate_hz"` is that of each tract, and one given for `"CM_ext.rate_hz"` that of this
one alone. Two more keys of the space modulate the rate of all the axons of all the tracts together,
as a fraction of it: `"slow_depth"`, a slow modulation (Gaussian noise below 5 Hz), and
`"beta_depth"`, an oscillation in the beta band (15 to 30 Hz), the two signals of section 26.3 of
`MODEL-NOTES.md`. `common_modulation(seed, duration_ms)` gives them. They are drawn from each seed, so
each of `seeds=` runs with a realization of its own:

```python
found = calibrate("contraction.json", {"mean(torque,2000,32000)": 3.8, "cv(torque,2000,32000)": 0.0136,
                                       "coherence(spikes-TA,2000,32000,1,5,12)": 0.62,
                                       "coherence(spikes-TA,2000,32000,15,30,12)": 0.32},
                  tract="CM_flex", weights={"mean(torque,2000,32000)": 5}, duration_ms=32000, seeds=[1, 2],
                  space={"rate_hz": (130, 150), "order": (1, 10), "slow_depth": (0, 0.05), "beta_depth": (0, 0.1)})
```

**What it costs.** Each candidate is one `remoto sweep` over `seeds=` (the seed of the scenario
alone, without it), each measure averaged across them: `n_trials` times the number of seeds in
simulations. The same call tries the same candidates (`sampler_seed`; `sampler=` takes any Optuna
sampler), and `simulate=` replaces the local runner by a function of your own, from the candidate
scenario to its measures. `set_descending_command` writes a command into a scenario without
searching, the modulation included.

**How well it found it.** `found.best_so_far` is the lowest cost up to each trial, and
`found.last_drop` the trial at which it stopped falling: one among the last trials says that the
search had not settled. `found.near(0.1)` gives the trials whose cost is within 0.1 of the lowest, and
`found.spread(0.1)` the lowest and the highest value of each parameter among them. A parameter that
goes over much of its range (`found.space`) at almost the same cost is not determined by these
targets; a narrow one may only mean that the search looked nowhere else. `found.candidate(trial, seed)`
is the scenario with the command of any trial, to run again. All of it measures the fit to the
targets, and none of it validates the command.

**Where the rate is written.** A scenario declares the rate of a tract as a mean interval or as a
constant modulating signal, and the engine adds the two. It reads the mean interval as a whole number
of ms, the fraction cut off: the 7.06 ms of 141.6 spikes/s run as 7, 142.9 spikes/s. So `rate_hz` goes
into the constant signal when the tract has one (`legacy-force-variability`), into the mean
interval when that is a whole number of ms, and otherwise into a constant signal that takes its place,
over any duration. Before pyremoto 0.9.0 the interval was written with its fraction, and the tract
ran at another rate. A tract whose rate follows a ramp or a series of points has no single rate, and
`rate_hz` is refused for it.

## Measure the maximal contraction

People are studied at a percentage of their maximal contraction. `maximal_contraction` gives that of the
model from the whole pool, for the muscles of a contraction and the tract that drives them, or the list of
the tracts when each muscle has its own:

```python
from pyremoto import maximal_contraction

found = maximal_contraction("maximal-contraction-ta", ["TA"], tract="CM_flex", from_hz=25, parallel=4)
found.command_hz, found.torque, found.rates["TA"]
found.percent(5.3)                         # the level of a torque of 5.3 N·m, in % of the maximum
```

Or from the shell: `python -m pyremoto maximal maximal-contraction-ta --muscle TA --tract CM_flex
--from-hz 25 --torque 5.3`. The maximum is the mean torque from 1.5 to 2.5 s with the tract in a Poisson process, at
the lowest rate, in steps of 25 spikes/s, at which every motoneuron fires twice or more in that second, in
most of the seeds 1 to 5 (section 46 of `MODEL-NOTES.md`). Read the rates of the units beside those of
people: a pool can need rates that no person reaches to fire whole. When the pool is already whole at the
first rate of the grid, a warning says to start lower (`from_hz`, `--from-hz`): with the axons of the
ankle profile since version 3 it is whole at 100 spikes/s, so start at 25. Another warning says when the tract of the
maximum fires above 100 spikes/s, more than a descending axon is known to sustain (section 26.4).

## Read a run

```python
from pyremoto import Run

run = Run("results/soleus-400")            # or Run("01M8....zip"), the export of the site
run.provenance()                           # seed, engine version, scenario hash, step, duration
run.outputs("spikes")                      # the spike outputs; "series" and "table" for the others

mns = run.spikes("spikes-SOL")             # one train (ms) per motoneuron, silent ones included
mns.neurons[0]                             # Neuron(nucleus='SOL', category='MN', type='FF', name='MN FF 1', index=451, ...)
force = run.series("force-SOL")            # force.times_ms, force.values, force.unit == "N"
vs = run.signals("signals-SOL-S-1")        # vs.columns["Vs"], vs.units["Vs"] == "mV"
run.table("table-summary")                 # a table as rows of text
run["force-SOL"]                           # any output by its name, in the form of its kind
```

**The names of the outputs.** The files of a run have the names the engine writes, in Portuguese
(`forca-SOL`, `disparos-soma-SOL`), and they do not change. pyremoto takes each output by an English
name too (`force-SOL`, `spikes-soma-SOL`), in `run[...]`, in every reader, in the exports and in the
measures of a sweep, a calibration or a batch: `"mean(force-SOL,1000,5000)"`. Both give the same
data, so a script written with the names of the files runs as it is (before 4.10.0 they
were the only ones), and an unknown name is an error that says the closest ones. The kinds are
`"series"`, `"spikes"` and `"table"` (`serie`, `disparos` and `tabela` in the files).
`run.outputs()` and `python -m pyremoto info` show the two names; the whole table is in [the
guide](https://remoto-simulator.github.io/remoto/guide/scripting/#output-names) and, as data, in
`src/pyremoto/output_names.json`. The names of the columns stay in Portuguese, and the site and the
command line take only the names of the files.

`results/catalogo.csv.gz` in every run (`catalogo.csv` in the `.zip` of the site) describes each
output in English, and `Run.catalog` reads it, with the names of the files as its keys. The neurons
of a spike output come in the order of the summary table (`table-summary`), not of size: in the run
above, the 50 FF units first, then the 400 S and the 50 FR. `index` is the number of the neuron in
the spike file.

## Read a public dataset

`pyremoto.datasets` reads the public datasets that the validity matrix of `MODEL-NOTES.md` compares
ReMoto with, one function per record of `datasets/` (issue #142). A reader takes the folder where the
dataset was downloaded, laid out as its source lays it out; checks the files it reads against the
record, their size and hash, and says which is missing or changed; and returns the recordings in the
objects of a run, so that the measures of pyremoto read people and a run with the same code. Nothing
is downloaded and nothing is extracted: the zips are read in place, and a member whose name could
land outside a folder is refused. The readers need the extra `datasets` (SciPy, and h5py for
MAT v7.3): `pip install "./python[datasets]"`.

```python
from pyremoto import cumulative_coherence, datasets

print(datasets.verify("hug2021jap", "data/hug2021jap", ["IntraCoH.zip"]))
# hug2021jap in data/hug2021jap: 1 of 1 files as in the record
for rec in datasets.load_hug2021("data/hug2021jap", part="coherence", muscles=["SOL"]):
    rec.subject, rec.rate_hz, rec.info["rate_assumed"]          # 'S10', 2048.0, True
    cumulative_coherence(rec.spikes.trains, 0, 10000).mean(1, 5)  # the trains in ms, as run.spikes()
```

A `Recording` has `spikes` (a `SpikeOutput`, one train in ms per unit), `series` (the force, the
EMG or the length as `Series`, the time in ms from the first sample, or from the stimulus for an
evoked response), `rate_hz`, the subject, the muscle and the condition, and `info`, which says what
the files do not: a rate assumed, a force not calibrated, a unit not declared. A dataset of values
rather than signals gives rows of its own, with units. Each reader's docstring says what its files
hold and what they leave out.

| record | reader | what it returns |
|---|---|---|
| `caillet2023` | `load_caillet2023` | the units of the tibialis anterior in trapezoids at 30 and 50% MVC, and the force, not calibrated |
| `avrillon2024` | `load_avrillon2024` | the units of the tibialis anterior of one subject from 10 to 80% MVC, four grids merged without duplicates, and the force and its target in % MVC |
| `hug2021jap` | `load_hug2021` | the units of the soleus and the gastrocnemii at 10, 30 and 50% MVC and in the heel raise, the force not calibrated (`part="raw"`); the trains of the coherence (`"coherence"`, `"pairs"`), 2048 Hz assumed |
| `osf-3maut` | `load_osf_3maut` | one `MotorUnit3maut` per unit of the tibialis anterior in a triangle, young and older adults: thresholds, rates and ΔF as the authors computed them |
| `krenn2026` | `load_krenn2026` | the EMG of the soleus after each pulse on the tibial nerve, eight widths, in mV |
| `defreitas2024` | `load_defreitas2024` | the surface EMG of the soleus, the gastrocnemii and the tibialis anterior at 5 to 20% MVC (`part="emg"`), and the 294 surface MUAPs (`"muaps"`) |
| `blum2017`, `blum2020` | `load_blum2017`, `load_blum2020` | one trial of an Ia afferent of the cat or the rat: its spikes, and the length, velocity and force of the muscle |
| `bradford2023` | `load_bradford2023` | the torque and the fine wires of the tibialis anterior in ramps, sinusoids, isokinetic and maximal contractions |
| `crouzier` | `load_crouzier` | one `CrouzierSubject` per person: the RMS of the triceps surae in % of the maximal, the maximal torque, the architecture |
| `ankleimage2024` | `load_ankleimage2024` | the load cells, the target and the surface EMG of isometric dorsiflexion and plantar flexion at seven angles |
| `vantveld2021a`, `vantveld2021b` | `load_vantveld2021a`, `load_vantveld2021b` | one trial of the perturbations of the position of the ankle: the position, the velocity, the torque and the reference of the device at 2048 Hz, the EMG of the soleus, the tibialis anterior and the gastrocnemii (on the clock of the device in 2021a), the periods and the online estimates (2021a) or the conditions and the start of each ramp (2021b) |

`DatasetFolder` is what the readers use, to open any file of a record: `path(name)` finds it under
the folder, `open(name)` opens it from the disk or from inside the zip that holds it, and `within=`
chooses between files of the same name in two folders. The `.npy` files are read only as arrays of
numbers: one of Python objects is refused, since loading it runs code. A file once checked is not
hashed again while its size and time of change stay the same (the cache is
`~/.cache/pyremoto/datasets-checked.json`, or the folder of `PYREMOTO_CACHE`); `check="size"`
compares only the sizes and `check="none"` nothing.

The people of the validity matrix are measured from these data by the examples of the comparisons,
each with a stage `people` that writes `people.json`: `motor_unit_recruitment.py` (Caillet, Avrillon
and Hug, section 15), `triceps_coherence.py` (Hug, section 11), `persistent_inward_currents.py`
(OSF 3maut, section 17), `h_reflex_pulse_width.py` (Krenn, sections 14 and 14.2),
`ankle_emg_spectrum.py` and `muap_amplitude.py` (de Freitas and Kohn, sections 21 and 21.6), `spindle_stretch.py` (Blum, section 22),
`ankle_torque.py` (Bradford, Crouzier and AnkleImage, section 23) and `ankle_perturbations.py` (van 't
Veld, section 25), all in `python/examples`:

```bash
python python/examples/triceps_coherence.py people --hug DIR --out results/triceps-coherence
```

None of the data is in the repository.

## Read the exam of a person

`read_exam` reads the file of an exam into the objects of a run (issue #134): EDF and EDF+, the
European Data Format that most electromyographs export (Kemp et al. 1992; Kemp and Olivan 2003);
BDF, its variant of 24 bits; and OTB+, the file of OTBioLab+, the software of the amplifiers of OT
Bioelettronica. It tells the format by the first bytes of the file; `read_edf` and `read_otb` read
one each. It needs only NumPy, and the file is read on the machine, where it is.

```python
from pyremoto import evoked_response, read_exam

exam = read_exam("exam.edf")                      # an Exam; or .bdf, .otb+ (also a member of a zip)
exam.channels, exam.start, exam.format            # the names, the start of the recording, "EDF+C"
for t in exam.stimuli(text="stim"):               # the onsets of the annotations with "stim", ms
    sweep = exam.sweep("EMG R SOL", t)            # 10 ms before to 100 ms after, on the exam's clock
    evoked_response(sweep, t + 4, t + 22, stimulus_ms=t)   # the M wave, as on a run
exam.stimuli(channel="AUX 2 (AUX Trigger)", threshold=2.5)  # an OTB+: the rising edges, in V
block = exam.to_neo()                             # a neo.Block, with the extra "neo"
block.segments[0].analogsignals[0][:, 3]          # a channel, which the measures also take
```

An `Exam` has `series`, one `Series` per channel, the times in ms from the start of the recording
and the voltages in mV (`millivolts=False` keeps the unit of the file); `annotations`, each an
`Annotation` with its onset and duration in ms and its text; `blocks`, the stretches recorded
without a gap; and `info`, with each channel's unit in the file, rate, filters, gain or transducer.
A label left empty is named `channel N`, one used twice gets ` (2)`.

- **EDF, EDF+ and BDF**: every signal, scaled from its digital to its physical range, at its own
  rate; the annotations of EDF+, where an electromyograph writes its stimuli; in EDF+D, a file of
  separate sweeps, the onset of each record, so the times keep the gaps and `to_neo` gives a segment
  per block. A file whose last records are missing is read as far as it goes (`info["truncated"]`).
  The fields of the header that identify the person and the recording are left out of `info` unless
  `identification=True`.
- **OTB+**: every channel of every device in the archive, converted as OT Bioelettronica converts it,
  `counts × 5 / 2^16 / gain` V: in mV on the adapters of electrodes, in V on the auxiliary inputs
  (force, trigger), in counts on the channels of control (ramp, buffer, accelerometer). A channel is
  named after its input and its place on the adapter (`MULTIPLE IN 1 7`, `AUX 1 (AUX Force)`). Only
  devices of 16 bits are read. The name and birth date that `patient.xml` holds are never read; its
  time of recording and the version of OTBioLab+ are.

The stimuli are the onsets of the annotations whose text holds `text=`, or the crossings of a
channel of trigger past `threshold=` (no default: an input left unplugged is noise), with
`refractory_ms=` against a trigger that bounces. `evoked_response` takes the mean of the series
before the stimulus as its baseline, so a response among several is measured on `exam.sweep(...)`,
not on the whole channel. The measures of pyremoto also take a channel of a Neo signal,
`signal[:, i]`.

What was checked on open files (`python/tests/test_exams.py`, with `PYREMOTO_OPEN_DATA` the folder of
the downloaded datasets): the EDF of the first run of Grison et al. (2025) at 10% MVC (131 channels at
10,240 Hz, 30 s; the requested path of the contraction, its 129th channel, holds 10.0 on its
plateau), and the OTB+ of the contraction at 30% MVC of the first subject of Caillet et al. (2023), a
Quattrocento: each of its 256 channels, after the same band-pass, correlates above 0.996 with the
one in mV that the authors published, whose values are 0.965 to 0.987 times it (their processing is
not given). Not read: OTB4 and the other formats of OT Bioelettronica, devices of 24 bits, and the
exports of other electromyographs unless they are EDF.

`python/examples/m_wave_exam.py` measures the M wave of the soleus with the same call on people, on
ReMoto and on an exam: the largest response of each of the 12 participants of Krenn et al. (2026) to
a pulse of 1000 µs, runs of `h-reflex-m-wave-published-ia` with a pulse of 1 ms at 40 mA,
and, with `--exam FILE --channel NAME --annotation TEXT` (or `--trigger CHANNEL --threshold X`), the
stimuli of an exam. No open EDF or OTB+ file with M waves was found; the people are those of the CSV
of Krenn et al.

```bash
python python/examples/m_wave_exam.py --krenn DIR --out results/m-wave
```

## Measure a steady contraction

`remoto sweep` measures a series as the engine wrote it. An experiment on force variability
measures it after a filter and after removing its drift, and `pyremoto.analysis` does the same to a
run, so that a simulated number and a published one are the same measure:

```python
from pyremoto import (DE_FREITAS_NOTCHES_HZ, Scenario, cumulative_coherence, discharge_statistics,
                      emg_periodogram, emg_spectrum, population_synchrony, power_law, run_local,
                      set_descending_command, steady)

scenario = Scenario.load("legacy-force-variability")
run = run_local(scenario, "results/contraction", duration_ms=5000)   # or Run(...) of a run you have
torque = steady(run.series("torque"), 2000, 5000)        # 25 Hz, zero phase, detrended
torque.mean, torque.sd, torque.cv                        # in the unit of the series; cv = sd / |mean|
emg = steady(run.series("emg-SOL"), 2000, 5000, cutoff_hz=5, rectify=True, remove_trend=False)

units = discharge_statistics(run.spikes("spikes-SOL"), 2000, 5000)
units.rate_hz, units.isi_cv, units.cv2                   # one value per motoneuron, nan when not measured
units.summary()                                          # active and measured units, median, mean and SD

spectrum = emg_spectrum(run.series("emg-raw-SOL"), 2000, 5000)     # Welch, 1 Hz, band-pass of 10 to 500 Hz
spectrum.mean_frequency(), spectrum.median_frequency()  # the MNF and the MDF, in Hz
one = emg_periodogram(run.series("emg-raw-SOL"), 2000, 5000, notch_hz=DE_FREITAS_NOTCHES_HZ)
one.median_frequency((20, 1000), centred=True)           # one periodogram, the MDF of de Freitas and Kohn
population_synchrony(run.spikes("spikes-SOL"), 2000, 5000).psi    # about 0 for independent units
coherence = cumulative_coherence(run.spikes("spikes-SOL"), 0, 5000)    # two halves, 100 draws, 5 windows of 1 s
coherence.mean(1, 5), coherence.confidence_level         # the common drive, and the level of chance
cumulative_coherence(run.spikes("spikes-SOL"), 0, 5000, other=run.spikes("spikes-MG")).mean(1, 5)

torques = []                                             # one run per level of the descending command
for rate in (50, 100, 150):
    level = set_descending_command(Scenario.load("legacy-force-variability"), rate_hz=rate)
    torques.append(steady(run_local(level, duration_ms=5000).series("torque"), 2000, 5000))
law = power_law([abs(t.mean) for t in torques], [t.sd for t in torques])  # the torque is negative here
law.slope, law.low, law.high                             # the slope in log-log, with its 95 % interval
```

- **`steady`** filters the whole series (a zero-phase Butterworth low-pass, `cutoff_hz=25` and
  `order=4` by default; `None` for no filter), cuts the window and, with `remove_trend`, subtracts
  the regression line before the standard deviation. It is the torque of Watanabe et al. (2013).
  `rectify=True` takes the absolute value first: with a 5 Hz cutoff, the envelope of an EMG. The
  order is that of the filter designed, which runs forwards and backwards (−6 dB at the cutoff);
  a text that means a 2nd-order filter run twice wants `order=2`. It returns a `Steady`.
- **`discharge_statistics`** gives the mean rate, the ISI CV and the ISI CV₂ of each unit, with the
  definitions of the runner (`rate`, `isicv` and `cv2` of `remoto sweep`: three intervals or more,
  spikes in `(from, to]`, an optional longest interval). It returns a `UnitStatistics`; its
  summaries are the numbers of the sweep.
- **`power_law`** fits `y = a·xᵇ` as a line in log-log and gives the slope with the confidence
  interval of a simple regression, a `PowerLaw`. It is how the scaling of the standard deviation of
  a force with its mean is reported: 1 is a constant coefficient of variation.
- **`emg_spectrum`** estimates the power spectrum of an EMG in a window by Welch's method and
  returns a `Spectrum`, with `mean_frequency()` (the MNF, Σ f·P ÷ Σ P) and `median_frequency()` (the
  MDF, where the power summed from below reaches half), each with an optional band. The defaults are
  the processing of Cardoso de Oliveira et al. (2022), the study of the ReMoto_AIDP scenarios: the whole
  series through a zero-phase 1st-order Butterworth band-pass of 10 to 500 Hz, a Hamming window and
  segments of 1 s (1 Hz of resolution) shared by half. The series to process like this is
  `emg-raw-<M>`, the EMG without the noise and the filter of the amplifier.
- **`emg_periodogram`** estimates the same spectrum by one periodogram of the whole window, the
  processing of de Freitas and Kohn (2024), who measured the four muscles of the ankle at 5, 10 and
  20% of the maximal force: a zero-phase Butterworth band-pass of 20 to 1000 Hz (`order=4` by
  default; neither the study nor its code gives it), optional zero-phase notches (`notch_hz`;
  theirs, the mains and its odd harmonics, are `DE_FREITAS_NOTCHES_HZ`) and a symmetric Hamming
  window, as in the code they published. The MDF of the study is
  `median_frequency((20, 1000), centred=True)`, the rule of `medfreq` of MATLAB (the power of each
  frequency spread over half a resolution on either side of it): on the EMG and the MUAPs they
  published (OSF, CC BY 4.0) it gives their means of every muscle and level to within 0.004 Hz,
  and the SDs of the EMG to within 0.002 Hz apart from one the paper misprints.
- **`population_synchrony`** is the population synchrony index (PSI) of Yao, Fuglevand and Enoka
  (2000): the spikes of all the active units counted in bins of 1 ms, the coincident impulses (the
  pairs within each bin) against those of independent units (the Poisson distribution of the same
  mean), `PSI = (NCI − NCI_indep) ÷ NCI_indep`. It takes the spikes as `discharge_statistics` does and
  returns a `Synchrony`, with the index and its parts. For independent units it is about zero,
  slightly below, since a unit does not fire twice in one bin.
- **`cumulative_coherence`** (the `coherence` of `remoto sweep`, with its defaults and other draws of the
  groups) is the coherence between the cumulative spike trains (the spikes of a
  group of units counted in bins of 1 ms) of two groups of units, the measure of the input they
  share. Each draw splits the active units of a muscle at random into two equal groups, or, with
  `other=`, takes as many from each of two muscles; the estimate is Welch's, in windows of 1 s that
  do not overlap with a Hann taper, and it is averaged over 100 draws (`draws=`, `seed=`). Equal
  groups, windows of 1 s and the mean over draws are the processing of Negro, Yavuz and Farina
  (2016); `window_ms`, `overlap`, `taper` and `bias_hz` change it to that of another study. It
  returns a `Coherence`, with the spectrum, its Fisher transform `z`, the level that one estimate
  exceeds by chance (`confidence_level`), `mean(low, high)` and `area(low, high)` of a band: from 0
  to 5 Hz the common drive that the force follows, from 15 to 30 Hz what is attributed to the
  cortex. For independent groups the mean coherence is about 1/L, L being the number of windows.

`pyremoto.analysis` also has the pieces: `lowpass`, `detrend` and `envelope`.

### The spectrum of the EMG of the four muscles of the ankle

`python/examples/ankle_emg_spectrum.py` replicates in ReMoto the measures of de Freitas and Kohn
(2024; data and code OSF MXTQG, CC BY 4.0, `datasets/defreitas2024.md`): the median frequency of the
surface EMG of the soleus, the two gastrocnemii and the tibialis anterior at 5, 10 and 20% MVC, and
the median frequency and the duration of their surface MUAPs, with the processing of the study
(`emg_periodogram`, `median_frequency((20, 1000), centred=True)`). It runs the public scenarios A11
and A12 with a constant command at each level, seeds 1 to 5, with the default MUAP, the MUAP keys of
the ReMoto_AIDP scenarios and these with the MUAP of the tibialis anterior lengthened, and regenerates
the tables with the values of the people beside those of ReMoto. With the engine of 4.12.0 they are the numbers at the end
of section 46.4 of `MODEL-NOTES.md`. In A12 the levels are in % of the whole pool. In A11, whose pool no command up to 2000 spikes/s
makes fire whole, they are in % of the torque at that rate, which is not a maximum with all the units. `--maximum 250` takes the
torque at 250 spikes/s as the 100%, as section 21 does, and does not give its numbers, which are of an engine until 4.11.0.

```bash
python python/examples/ankle_emg_spectrum.py run    --out results/ankle-emg-spectrum
python python/examples/ankle_emg_spectrum.py report --out results/ankle-emg-spectrum
python python/examples/ankle_emg_spectrum.py people --out results/ankle-emg-spectrum --defreitas DIR
```

`people` measures the people from the published `EMG_data.zip` with `load_defreitas2024` and says
whether each value of the tables matches (about a minute).

`run` keeps one small JSON record per run and deletes the run once measured (`--keep-runs` keeps
it); it can be stopped and started again. The 90 runs take about 1 h 45 min one at a time on a
desktop of 12 threads; `--groups`, `--muaps`, `--levels` and `--seeds` run a part. What it does not
replicate: the tibialis anterior, the lowest of the four in people, comes out the lowest only with
its MUAP 1.4 times longer (`--muaps aidp-ta-1.4`), a duration taken from these same data, so a fit
and not a validation.

### The torque of the ankle against open data

`python/examples/ankle_torque.py` compares five measures of the torque of the ankle in ReMoto with
open recordings of people (issue #100): the variability of the torque of the tibialis anterior on
plateaus at 10, 25 and 50% MVC and its spectrum, the RMS of its EMG against its torque and the delay
of the torque on the EMG in a sinusoid of 0.2 Hz, the torque in isokinetic dorsiflexion at 30, 90
and 300 °/s with the Hill muscle and an imposed angle, the maximal torque against the angle, and
the share of the RMS among the soleus and the two gastrocnemii from 10 to 70% MVC. `run` runs the
public scenarios A11 and A12; `people` measures the people, with the same code, in the folders of
Bradford, Tweedell and Leahy (2023), Crouzier et al. and AnkleImage, downloaded as
`datasets/bradford2023.md`, `datasets/crouzier.md` and `datasets/ankleimage2024.md` say (none of
their files is in the repository); `report` makes the tables. With the engine of 4.12.0 they are the numbers at the end of section
46.4 of `MODEL-NOTES.md`. In A12 the levels are in % of the whole pool, and in A11 in % of the torque at 2000 spikes/s, which is
not a maximum with all the units: 38 to 44 of its 50 FF units fire there. `--maximum 250` in `run` and `report` takes the torque at 250
spikes/s as the 100%, as section 23 does, and does not give its numbers, which are of an engine until 4.11.0.

```bash
python python/examples/ankle_torque.py run    --out results/ankle-torque
python python/examples/ankle_torque.py people --out results/ankle-torque \
    --bradford DIR --crouzier DIR --ankleimage DIR
python python/examples/ankle_torque.py report --out results/ankle-torque
```

`run` keeps one small JSON record per run and deletes the run once measured (`--keep-runs` keeps
it); it can be stopped and started again, and `--parts` and `--seeds` run a part. The 87 runs take
about 1 h 10 min one at a time on a desktop of 12 threads, and `people` about 1.5 min. What it does not do:
compare the force–length relation, since the open files of AnkleImage hold the guided ramps at each
angle and not the maximal contractions; the torque against the angle of ReMoto is reported alone.

### The amplitude of the surface MUAPs and of the EMG of the triceps surae

`python/examples/muap_amplitude.py` compares five sets of amplitudes of the MUAP of the soleus and the two gastrocnemii, on the
calibrated profile of the ankle, with the surface MUAPs and the surface EMG of de Freitas and Kohn (2024): how many of the units
that fire at 0.7 to 20% MVC have a surface MUAP as large as those of people, the RMS of the EMG at 5, 10 and 20% MVC, and, at the
other end, the maximal M wave of the soleus and the median frequency of the EMG (issue #217; section 21.6 of `MODEL-NOTES.md`).
A run stores the MUAP of two units of each type only, so the test `MuapSurveyTest` of `remoto-core` writes what the engine gives
every unit, and the example computes its MUAP at the skin from that.

```bash
python python/examples/muap_amplitude.py scenarios --out results/muap-amplitude   # prints the two properties of the test
./mvnw -pl remoto-core test -Dtest=MuapSurveyTest -Dsurefire.failIfNoSpecifiedTests=false -Dremoto.muap.survey=... "-Dremoto.muap.scenarios=..."
python python/examples/muap_amplitude.py run    --out results/muap-amplitude
python python/examples/muap_amplitude.py people --out results/muap-amplitude --defreitas DIR
python python/examples/muap_amplitude.py report --out results/muap-amplitude
```

The 110 runs take about 1 h 40 min on a desktop of 12 threads, five at a time; `run` can be stopped and started again.


### The input-output curve of the H reflex of the soleus at rest

`python/examples/h_reflex_input_output.py` measures how much of the motoneuron pool of the soleus answers for each fraction of the Ia
fibres that a pulse of 0.2 ms fires, on `legacy-h-reflex-m-wave` with version 3 of the profile of the ankle, against the 16 relaxed people of McComas,
de Bruin and Fu (2018) (issue #212; section 14.6 of `MODEL-NOTES.md`). Its conditions are the profile, the conductance of the Ia synapses
from 300 to 360 nS, a constant current in the soma of the motoneurons, and the synapses fitted again with that current. The values of
the people are published ones, so there is nothing to download.

```bash
python python/examples/h_reflex_input_output.py run    --out results/h-reflex-input-output
python python/examples/h_reflex_input_output.py report --out results/h-reflex-input-output
```

The 2 900 runs take about 45 min on a desktop of 12 threads, six at a time; `run` can be stopped and started again.


### The depression of the H reflex by pairs of pulses and by trains

`python/examples/h_reflex_depression.py` measures whether one pair of values of the depression of the Ia synapses gives what people show in trains
at 1 Hz and in pairs of pulses 1 to 5 s apart, on `legacy-h-reflex-m-wave` with version 3 of the profile of the ankle (issue #213; section 14.7 of
`MODEL-NOTES.md`). Its report has the pair of values nearest to each study. The values of the people are published ones, so there is nothing to
download.

```bash
python python/examples/h_reflex_depression.py run    --out results/h-reflex-depression
python python/examples/h_reflex_depression.py report --out results/h-reflex-depression
```

The 1 060 runs take about 50 min on a desktop of 12 threads, six at a time; `run` can be stopped and started again.

### Three inhibitions of the soleus against people at rest

`python/examples/spinal_inhibition.py` measures the reciprocal, the recurrent and the Ib inhibition of the soleus,
each with one protocol of people at rest (issue #201), on `legacy-h-reflex-conditioned` with the profile of the
ankle and the interneurons of the circuit on. Each seed has its own motor threshold and its own test current, as a
person. The values of the people are published ones, so there is nothing to download, and section 45 of
`MODEL-NOTES.md` has the tables and the conclusions.

```bash
python python/examples/spinal_inhibition.py reciprocal --out results/inhibition
python python/examples/spinal_inhibition.py recurrent  --out results/inhibition --renshaw dense
python python/examples/spinal_inhibition.py ib         --out results/inhibition
```

Each writes a CSV with one line per run and a table of the means. With `--set` any number of the scenario changes, to find
what a result depends on. `--profile ankle-1` repeats the tables of section 45, which are of version 1 of the profile, and `ankle-2` the rows of section 37.9. Five seeds take 3 to 9 minutes on a notebook of 4 cores.

`python/examples/reciprocal_strength.py` is the search of issue #211: whether the parameters that exist make the
reciprocal inhibition grow with the strength of the pulse. The rule is in section 45.4 and the result, that no value
changes, in section 45.5.

```bash
python python/examples/reciprocal_strength.py one      --out results/strength   # one parameter at a time
python python/examples/reciprocal_strength.py together --out results/strength   # 150 sets
python python/examples/reciprocal_strength.py reflex   --out results/strength   # the three sets ahead, on the H reflex
```

`roots`, `steps` and `test` are measures outside the rule: the posterior root reflexes with the thresholds of the search, and
the H reflex by the time step. With `--same-pulse` the pulse lasts the same with every step, 1.05 ms. On a notebook of 2 cores, `one` takes 3 minutes, `together` 14 and `reflex` 20.

`python/examples/ib_strength.py` is the same question for the Ib inhibition (issue #215): its size, its growth with the pulse and its time. The
rule and the result, that no value changes, are in section 45.6. `spinal_inhibition.py ib --strengths 0.5 0.8 1 1.5` gives the curve of the model as it is.

```bash
python python/examples/ib_strength.py count  --out results/ib   # 96 sets, by the interneurons that fire
python python/examples/ib_strength.py reflex --out results/ib --sets "F 7–10" "F 6–12" "F 7–9, G 150"   # the three ahead, on the H reflex
python python/examples/ib_strength.py keep   --out results/ib --sets "F 7–10" "F 6–12" --output 90       # what they do to the H reflex and to the posterior root reflex
```

On a notebook of 2 cores, `reflex` takes 25 minutes and `keep` 6.

### The descending command against EEG and pyramidal tract neurons

Two examples judge the descending command by open recordings (issue #101), since no descending
spike train of a person is open. `python/examples/pyramidal_tract_isi.py` measures the intervals of
the pyramidal tract neurons of the monkey motor cortex in DANDI:001636 (Turner, Pasquereau and
DeLong, CC BY 4.0, `datasets/turner2026.md`) while the joint is held still in the centre target:
the rate, the CV and the LV of the intervals, and the order of a gamma process with the same CV and
with the same LV. It reads the NWB files through their LINDI indexes, with NumPy and the standard
library, so it needs neither `pynwb` nor `h5py`.

```bash
python python/examples/pyramidal_tract_isi.py --dandi DIR --lindi DIR --out results/ptn
```

`python/examples/corticomuscular_coherence.py` measures three effects of the common input on the
tibialis anterior, in people and in ReMoto: the coherence between the EEG and the cumulative spike
train of the motor units in the beta band, the coherence between the cumulative spike trains of two
groups of units (`cumulative_coherence`) and the CV of the force. `people` decomposes the HD-EMG of
Zicher et al. (DKUM 96397, CC BY 4.0, `datasets/zicher2025.md`; the dataset has no decomposed
units) and measures the three with the EEG; `run` runs the public scenario A11 with an oscillation
of 15 to 30 Hz and a slow common modulation added to the rate of its tract, at three gamma orders
(the grid at 20%, and the command as published at 15 to 30% with five seeds; `--command d,b,order`
adds a command at those levels and seeds); `report` writes the tables. With
the engine of 4.12.0 they are the numbers at the end of section 46.4 of `MODEL-NOTES.md`, with the levels in % of the torque of A11 at
2000 spikes/s, which is not a maximum with all the units (38 to 44 of its 50 FF units fire). `--maximum 250` takes the torque at 250 spikes/s
as the 100%, as section 26 does, and does not give its numbers, which are of an engine until 4.11.0. The rate of the tract is all in a series (`MEAN` 0), since the engine reads
`MEAN` as a whole number of ms.

```bash
python python/examples/corticomuscular_coherence.py people --out results/cmc --zicher DIR
python python/examples/corticomuscular_coherence.py run    --out results/cmc
python python/examples/corticomuscular_coherence.py run    --out results/cmc --command 0.01,0.025,4
python python/examples/corticomuscular_coherence.py report --out results/cmc
```

Both keep one record per file or run and can be stopped and started again; `run --keep
catalog,spikes-TA,torque` keeps those outputs of each run, with the SHA-256 of all of them in
`outputs.sha256`. None of the files of the two datasets is in the repository: they are downloaded
as the two records say. What they do not do: the EEG of ReMoto is the oscillation itself, with no
noise of measurement, so its coherence with the units is an upper bound of what an EEG would give;
and the pyramidal tract neurons are those of the arm of a monkey holding still, not of the leg of a
person in a steady contraction.

### The study of force variability

`python/examples/force_variability.py` puts the pieces together for the isometric plantar flexion
of Watanabe et al. (2013), on the scenario `legacy-force-variability`: the maximal contraction
of the model (Poisson axons at 250 spikes/s), the eight levels with the gamma commands of the study
(and, on request, the same rates as Poisson processes), ten seeds each, 5 s simulated and the last
3 s analyzed, everything in % of the simulated MVC. With `run --groups mvc,whole`, in a folder of its own, the
levels are in % of the whole pool (section 46.4 of `MODEL-NOTES.md`).

```bash
python python/examples/force_variability.py run    --out results/force-variability
python python/examples/force_variability.py report --out results/force-variability
```

`run` keeps one small JSON record per run, with the seed, the engine version and the hash of the
scenario, and simulates only what has no record yet, so it can be stopped and started again.
`report` writes `table.csv`, `report.md` (the table per level, the slope of the torque SD against
the mean torque beside the published 0.80, the recruitment) and the figures, with Matplotlib.
`calibrate` searches the rate of each level against the torque of the MVC with `calibrate`, and
`run --groups calibrated` runs what it found. A run of 5 s of this scenario (1760 motoneurons)
takes minutes: `--help` has the options to run less.

## Measure an evoked response

```python
from pyremoto import Scenario, evoked_response, run_local

run = run_local(Scenario.load("legacy-h-reflex-m-wave"), "results/h-reflex")
m = evoked_response(run.series("emg-raw-SOL"), 5, 28, stimulus_ms=5)      # the M wave of a pulse at 5 ms
m.latency_ms, m.duration_ms, m.amplitude, m.area                         # ms, ms, mV and mV·ms
h = evoked_response(run.series("emg-raw-SOL"), 28, 50, stimulus_ms=5)     # the H reflex
```

`evoked_response` measures the first phase of a response in a window that holds it and nothing of
another one before it, as a CMAP is measured, and returns an `EvokedResponse`. The baseline is the
mean of the series before the stimulus; the response begins where its distance from the baseline
first reaches 5% (`fraction=`) of the largest distance in the window, and its first phase ends at
the next crossing of the baseline. The latency runs from the stimulus to the start and the duration
from the start to the end of the first phase (Cardoso de Oliveira et al., 2022); the amplitude runs
from the baseline to the peak of that phase and the area is that of the phase, both sizes whatever
the sign the montage gives it. They are `latency`, `duration`, `amp` and `area` of `remoto sweep`,
and the two agree. An instant not found in the window is `nan`, and so is what depends on it.
Measure `emg-raw-<M>`, the EMG without noise: on `emg-<M>` the noise and the filter move the
baseline.

Two responses of the same muscle, to a distal and to a proximal stimulus, give the conduction
between the two points (issue #126). `Scenario.move_stimulus` moves the point of the stimulus along
the nerve and keeps its length, and `two_point_conduction` returns a `TwoPointConduction`, with the
ratios proximal over distal of the amplitude, the area and the duration and the velocity between
the points:

```python
from pyremoto import two_point_conduction

s = Scenario.load("legacy-h-reflex-m-wave")
distal = s.copy()
distal.move_stimulus("PTN", end_plate=0.08)                          # 0.12 m below the popliteal fossa
d, p = (evoked_response(run_local(x, f"results/{n}").series("emg-raw-SOL"), 5, 25, stimulus_ms=5)
        for x, n in ((distal, "distal"), (s, "proximal")))
c = two_point_conduction(d, p, distance_m=0.12)
c.amplitude_drop, c.duration_increase, c.velocity_m_s
```

A block between the points is `settings["axonSegment"]`, a stretch in m from the end plate, with
`axonConductionBlock`; the scripting guide and section 27 of `MODEL-NOTES.md` have the rest.

## Follow a subject over visits

```python
from pyremoto import ExamProtocol, Subject, verify_visit

subject = Subject("h-reflex-m-wave-published-ia", "S01", subject_seed=7, height_m=1.80)
exams = [ExamProtocol.m_wave("SOL"), ExamProtocol.h_reflex("SOL", [14, 16, 18, 20, 24]), ExamProtocol.f_wave("SOL", 10)]
subject.add_visit("2026-01-15", exams=exams)
subject.add_visit("2026-07-15", exams=exams, disease={"motoneuronLoss": {"SOL": 0.4},
                                                      "reinnervation": {"SOL": 0.6}})
before, after = subject.run("S01", jobs=2)     # a VisitRecord per visit
after.measures["m-wave-SOL"]                   # latency, amplitude, peak to peak, duration and area
after.runs("h-reflex-SOL")                     # the runs of the exam, one per stimulus
subject.measures("S01")                        # one row per date, exam and measure
verify_visit("S01/2026-07-15")                 # [] when the files are those of the record
Subject.load("S01")                            # the same subject, with its visits
```

A `Subject` is a base scenario, the seed of the subject (issue #123) and the size of the person
(`height_m` or the measured `nerve_distances`, issue #124). Each `Visit` has a date, the disease at
that date and the exams; each stimulus of an `ExamProtocol` is a run of its own. The subject seed keeps the
person the same in every visit, and the seed of each run comes from it, the date, the name of the exam
and the number of the stimulus (`run_seed`), so adding a visit or an exam changes no other run.

`disease` takes the settings of `DISEASE_SETTINGS`, by nucleus, as in the scenario: the state at that
date, not the change since the visit before. The model has no time of its own for a disease. A nucleus
that is not named keeps what the base scenario says of it. `skin_temperature_c=` sets the temperature
of the limb at the visit.

`run` writes one folder per visit, named by its date, with a run per stimulus under `<exam>/<number>`
and a `visit.json`: the subject, the disease, the exams with their measures and, for each run, the
seed, the engine version and the SHA-256 of its scenario. A finished run with the same scenario and
the same seed is read and not run again. `runner=` takes the place of `run_local`.

The measures are taken on `emg-raw-<M>`, the EMG without noise, in windows after the stimulus. The
default windows are for the nerves and the velocities of the public scenarios: a disease that slows
the axons, or a taller subject, brings the responses later, and its exams need their own
(`window_ms=`, `m_window_ms=`, `h_window_ms=`, `f_window_ms=`). `python/examples/subject_visits.py` is
the example above, with the measures of the two visits side by side: the M wave goes from 14.3 to
16.2 mV from peak to peak, the maximal H reflex from 0.32 to 0.67 of it, and the F wave, present after
6 of 10 stimuli, is gone (in the soleus of the model it comes from the motoneurons of the highest
thresholds, section 20 of `MODEL-NOTES.md`, the first ones that the loss takes).

An `ExamProtocol` is the exam to simulate; an `Exam` is the file of an exam of a person.

## Estimate the number of motor units

In a person nobody knows how many motor units a muscle has; in ReMoto the number is a parameter, so an
estimate can be set against it (issue #127). The **CMAP scan** gives the nerve hundreds of stimuli, from
below the lowest threshold to above the highest, and keeps the size of the M wave of each. With
`thresholdFluctuation` the threshold of each axon changes from one stimulus to the next, as in single
human motor axons (a coefficient of variation of 1.65%, Hales, Lin and Bostock, 2004), so the units near
the stimulus alternate.

```python
import numpy as np
from pyremoto import Scenario, cmap_scan, incremental_mune, munix, staircase_mune

s = Scenario.load("legacy-h-reflex-m-wave")                            # one pulse at 5 ms
s.settings["subjectSeed"] = 1                                          # one person in every run
s.settings["nerveStimulus"] = {"PTN": {"thresholdFluctuation": 0.0165}}
scan = cmap_scan(s, "PTN", "emg-raw-SOL", np.linspace(10, 22, 500), window_ms=(5, 25))
scan = scan.with_noise(0.005, np.random.default_rng(1))                # 5 µV, the noise of a recording

incremental_mune(scan).units         # the largest M wave over the mean of the first 10 steps
staircase_mune(scan).units           # the fewest steps that pass within 15 µV of the scan
```

- **`cmap_scan`** runs one simulation per stimulus, with one seed each and the same subject, and returns a
  `CmapScan` (`intensities`, `responses`, `maximum`).
- **`incremental_mune`** is the method of McComas et al. (1971) as Rashidipour and Chan (2008) describe
  it. Alternating units count as new steps and raise it.
- **`staircase_mune`** is the criterion of the StairFit of Chen et al. (2023). `search="local"`, the
  default, moves the stairs from even spacing to the nearest minimum and counts 75 to 96% of what they
  publish for their simulations; `search="exact"` finds the smallest error there is, and counts about
  half of it. The MScanFit of Bostock (2016) is not here: the articles read give no license for it.
- **`munix`** is the Motor Unit Number Index (Nandedkar et al., 2010), from the largest M wave and the EMG
  of contractions at several forces, with the equations of Li, Rymer and Zhou (2012). It is an index:
  compare its relative change. It needs the extra `analysis`.

`python/examples/motor_unit_number.py` takes motoneurons out of the tibialis anterior, with and without
reinnervation, and sets each estimate against the units that stay (section 31 of `MODEL-NOTES.md`).

## Measure the stiffness and the reflex gain of a joint

```python
import numpy as np
from pyremoto import Scenario, parallel_cascade, run_local

run = run_local(Scenario.load("legacy-ankle-perturbations"), "results/e8")
angle, torque = run.series("joint-angle"), run.series("torque")
t_ms = np.arange(2000.0, 22000.0, 1000 / 2048)                 # 2048 Hz, after the 2 s at rest
pos = np.radians(np.interp(t_ms, angle.times_ms, angle.values))
r = parallel_cascade(pos, np.gradient(pos, 1 / 2048), np.interp(t_ms, torque.times_ms, torque.values),
                     step_s=0.46, sign=-1.0)
r.K, r.B, r.I, r.G                      # N·m/rad, N·m·s/rad, kg·m² and N·m·s/rad: 37.1, 0.87, −0.003, 25.5
```

`parallel_cascade` estimates the intrinsic stiffness, damping and inertia of a joint and its reflex
gain from a perturbation of its position, by the parallel cascade of Ludvig and Kearney (2007) as
van 't Veld et al. (2021a) run it on their device, a port of their code (MIT) in its batch form: the
intrinsic path is the regression of the torque on the position, the velocity and the acceleration,
and the reflex gain `G` the sum of the impulse response from the half-wave rectified velocity to the
torque left, at lags from 44 ms to the length of a step of the perturbation less 60 ms. The signals
go in at 2048 Hz, the rate of the device, with its filters; the means are taken over the window
after `discard_s` (2 s) instead of through the filters of 0.033 Hz of the online form. In a window cut
out of a contraction, as here, pass `center=True`: it takes the mean of the torque out first, which
otherwise adds to `K` and `G` through the start of the high-pass (29.8 and 20.1 in the run above). `sign=-1`
gives `K` and `G` positive for the convention of the device and of ReMoto, the torque into plantar
flexion negative. In ReMoto the angle comes with no velocity, so the velocity is its derivative; in
the people of van 't Veld et al. the derivative in place of the measured velocity lowers K by 0.3 to
0.5% and G by 0.7 to 1.4%, the medians of the periods at 0 and −5 N·m (section 25).

### The excitability of the nerve: threshold tracking

```python
from pyremoto import threshold_tracking

t = threshold_tracking("motor", temperature_c=34)      # or "sensory"; REMOTO_JAR or jar=
t.measures["strengthDurationTimeConstant"]             # 430.1
t.units["strengthDurationTimeConstant"], t.how["superexcitability"]
t.recovery                                             # the intervals (ms) and the threshold change (%)
```

`threshold_tracking` runs the four clinical protocols (strength–duration, threshold electrotonus,
current–threshold and recovery cycle) on the node of Ranvier of ReMoto, with `remoto
threshold-tracking` (issue #128); no scenario is run. 36 °C, the default, is the temperature of the
parameters, and an exam is at the temperature of the skin. `python/examples/threshold_tracking.py`
puts the measures beside those of Howells et al. (2012), and section 29 of `MODEL-NOTES.md` reads
them:

```bash
REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/threshold_tracking.py --out results/tracking
```

### The perturbations of the ankle against open data

`python/examples/ankle_perturbations.py` compares ReMoto with van 't Veld et al. (2021a and 2021b;
issues #102 and #147): K and G of the public scenario E8 with the measured position at 0.5, 1, 2
and 4 ms per point (E8 has 2), three seeds each, and at 0.5 ms with the position low-passed at
100 Hz; the M1 and M2 reflexes in the 12 trials of ramps of a subject of 2021b, one run per trial,
also with the group II afferents and their interneurons on (issue #146), with the synapses of E8 and,
in one trial, with those of `legacy-postural-control`; and the reflex EMG of the soleus and the
gastrocnemii after each perturbation of E8 into dorsiflexion. `people` measures the same in the
people, from the folders of `datasets/vantveld2021a.md` and `datasets/vantveld2021b.md` (none of
their files is in the repository), with the position of 2021a also resampled at those spacings;
`report` writes `results.json`, which holds every number of sections 25, 25.3 and 25.4 of
`MODEL-NOTES.md` that comes from these runs.

```bash
python python/examples/ankle_perturbations.py run    --out results/ankle-perturbations \
    --vantveld2021a DIR_A --vantveld2021b DIR_B
python python/examples/ankle_perturbations.py people --out results/ankle-perturbations \
    --vantveld2021a DIR_A --vantveld2021b DIR_B
python python/examples/ankle_perturbations.py run    --out results/ankle-perturbations \
    --vantveld2021b DIR_B --parts group2,group2-postural
python python/examples/ankle_perturbations.py report --out results/ankle-perturbations
```

`run` builds each scenario from E8 and the published files, and checks first that its points of
2 ms are those of E8; it keeps for each run a small `.npz` of the signals it measures and a `.json`
record, deletes the run (`--keep-runs` keeps it), and can be stopped and started again; `--parts`
runs a part (`spacing`, `smooth`, `ramps`, `group2`, `group2-postural`; the last two are not run
unless named). On an AMD Ryzen 5 7500X3D with Java 25 and no other run at the same time, a run of
`spacing` or `smooth` takes about 5 minutes and one of `ramps` 20 to 26, about five and a half hours
for the 27 runs; one of `group2` takes a few per cent longer than one of `ramps`; `people` takes about
2 minutes.

## Measure the recruitment in a trapezoid and ΔF in a triangle

```python
from pyremoto import Scenario, delta_f, recruitment, run_local, trapezoid_phases

run = run_local(Scenario.load("legacy-trapezoid-ta"), "results/trapezoid")
torque = run.series("torque")
percent = (torque.times_ms, 100 * torque.values / 17.46)     # in % of the torque at 250 spikes/s
phases = trapezoid_phases(percent)                           # a Trapezoid: rise, plateau, fall, level
units = recruitment(run.spikes("spikes-TA"), percent, phases)
units.recruitment, units.derecruitment                       # one threshold per unit, nan when not measured
units.recruitment_rate_hz, units.plateau_rate_hz, units.rate_slope
units.summary()                                              # quartiles of the thresholds, rate against threshold

run = run_local(Scenario.load("legacy-delta-f-ta"), "results/triangle")
found = delta_f(run.spikes("spikes-TA"))                     # a DeltaF
found.delta_f, found.pairs                                   # per test unit: the mean over its pairs, how many
found.summary()["delta_f_median"]
```

The scenarios are A11 and A13; A12 (`legacy-trapezoid-triceps`) is the trapezoid of the
triceps surae. 17.46 N·m is the torque of A11 with the tract at 250 spikes/s, the 100% of its levels, with the
engine of 4.12.0. It was 18.97 until 4.11.0, the number that their descriptions give, and most of the fast units are
silent there. No command up to 2000 spikes/s makes the whole pool of A11 fire (section 46.2 of `MODEL-NOTES.md`).

- **`trapezoid_phases`** reads the phases of one contraction from the target shown to the subject or
  from the force itself: with `top` its largest value, the plateau runs from the first to the last
  sample at or above 98% of it (`high=`), the rise starts at the last sample before the plateau at or
  below 2% (`low=`), and the fall ends at the first sample after it at or below 2%. It returns a
  `Trapezoid`; one written from the protocol works as well.
- **`recruitment`** gives, for each unit, the force at its first discharge of the ramp up (the
  recruitment threshold) and at its last of the ramp down, the rate of its first three intervals,
  its rate on the plateau and the slope of its rate against the force on the ramp up, in a
  `Recruitment`. The force goes in the unit wanted for the thresholds. What cannot be measured is
  `nan`, never zero: a unit that first fires on the plateau has no recruitment threshold
  (`on_plateau` says which). `summary()` gives the distribution of the thresholds and the line of the
  plateau rate against the threshold. The trains of a published decomposition go in as a list of
  arrays of spike times in ms, so that the people and the model are the same measure; section 15 of
  `MODEL-NOTES.md` compares them.
- **`delta_f`** estimates the persistent inward currents of each unit by the paired-unit method
  (Gorassini et al., 2002): ΔF is the rate of a control unit, recruited earlier, at the recruitment
  of a test unit minus its rate at the derecruitment of the test unit. The rates are smoothed by a
  polynomial of degree 5 in time, and a pair counts with the criteria of Orssatto et al. (2021): the
  test unit recruited 1 s or more after the control and derecruited no later, a correlation of 0.7
  or more between the two rates, and a control that still speeds up by more than 0.5 spikes/s after
  the test unit comes in. A `DeltaF` keeps the ΔF of every pair, the mean of each test unit and the
  rates at recruitment, at derecruitment and at the peak. `smoothing="hanning"` smooths by a Hanning
  window of 2 s instead, and `smoothing="svr"` by the support vector regression of Beauchamp et al.
  (2022, [doi:10.1088/1741-2552/ac4594](https://doi.org/10.1088/1741-2552/ac4594)). Every criterion is an
  argument, also how long the test unit fires (`min_duration_ms`) and how long before the control it
  stops (`min_end_lag_ms`). On a control whose rate follows a
  triangle exactly, the polynomial overestimates ΔF by about 0.35 spikes/s (the tests). Section 17
  of `MODEL-NOTES.md` measures ΔF in A13 against the people.

## Decompose high-density EMG

The EMG of a grid of electrodes holds the discharges of many motor units, and several open datasets
give only that EMG. `decompose` takes it apart with one method, the convolutive blind source separation
of Negro et al. (2016) with the settings of MUedit, so that the data of people and the EMG of a model
go through the same processing (issue #116). It needs the extra `analysis`.

```python
from pyremoto import agreement, decompose
from pyremoto.datasets import load_avrillon2024_grids

g = load_avrillon2024_grids("data/avrillon2024", "10% MVC")      # four grids of 64 electrodes
d = decompose(g.emg[0], g.rate_hz, window=g.window)              # the first grid, on the plateau
d.discharges, d.sil, d.cov                                       # per unit: samples, silhouette, CoV
a = agreement(d.discharges, g.edited[0], window=g.window)        # against the edited units
a.matched(0.3), a.median_roa()
```

- **`decompose`** filters each channel (20 to 500 Hz), extends the channels with delayed copies (1000
  extended channels by default, 16 copies for 64 electrodes), whitens them, and runs one iteration of
  FastICA with `log cosh` per source, from the instant of largest activity not yet used; it refines each
  source by the coefficient of variation of its intervals, keeps it from a silhouette (SIL) of 0.88, and
  removes the units found twice. The steps and their sources are in the docstring of
  `pyremoto.decomposition`. Peel-off and manual editing are not there.
- **`agreement`** pairs the units found with those of a reference one to one and gives the rate of
  agreement (RoA) of each pair: the common discharges, within one sample at the lag of up to 15 ms that
  gives the most, over all the discharges of the two.
- A grid of 64 electrodes and 20 s at 2048 Hz takes one to three minutes.

`python/examples/hdemg_decomposition.py` decomposes the 32 grids of Avrillon et al. (2024) again and
measures the agreement with the edited and with the automatic discharges of MUedit (section 33 of
`MODEL-NOTES.md`).

### The EMG of a grid from a run, by MyoGen

MyoGen (https://github.com/NsquaredLab/MyoGen) simulates the surface EMG of a grid of electrodes over
a cylindrical muscle from the discharges of its motor units. It is licensed AGPL-3.0-or-later, so it is
not a dependency of pyremoto and no file of it is in this repository:
`python/examples/myogen_hdemg.py` imports it from an environment where it was installed apart
(`pip install myogen==0.13.0`). The equations of the continuous membrane of the motoneuron came from
two mechanisms of MyoGen, whose use the NER Lab authorized (issue #11; section 43 of
`MODEL-NOTES.md`). The example gives MyoGen the discharges of a run of A11 and the twitch
of each unit (the territory of a unit grows with it), makes the EMG of a grid of 64 electrodes over the
tibialis anterior, decomposes it with `decompose` and pairs the units found with the true ones:

```bash
java -jar remoto-cli/target/remoto-cli.jar run scenarios/legacy-trapezoid-ta.json -o results/a11
python python/examples/myogen_hdemg.py --run results/a11 --out results/myogen-a11
```

It writes `units.csv` (each unit that discharges on the plateau: its twitch, fibres, distance from the
grid, threshold, and the RoA of its pair) and `summary.json`. Section 34 of `MODEL-NOTES.md` has the
interface, the geometry and the accuracy.

### The EMG of a grid over a run, with its true discharges

Agreeing with another decomposition is not being right. `grid_emg` makes the monopolar EMG of a grid
over a muscle of a finished run, from the discharges of its units at the end plate and their places in
the section of the muscle, so that the units found can be scored against the true ones (issue #165):

```python
from pyremoto import Run, agreement, decompose, grid_emg

run = Run("results/ta-30")                                       # a run of the TA
g = grid_emg(run, "TA", from_ms=2000, snr_db=20, seed=1)         # 13 x 5 electrodes, 4 mm, 2048 Hz
d = decompose(g.emg, g.rate_hz)
a = agreement(d.discharges, [g.discharges[i] for i in g.active(2)])
```

- Each unit has fibres in a circular territory around its place, in proportion to its twitch; each
  fibre carries the intracellular action potential of Rosenfalck (1969) from its end plate to the two
  tendons at the conduction velocity of its unit.
- The volume conductor is the planar one of Farina and Merletti (2001): an anisotropic muscle under the
  subcutaneous tissue and the skin, solved in the domain of the spatial frequencies, with the values of
  Farina et al. (2008). `Grid`, `Conductor` and `Fibres` in `pyremoto.hdemg` change them.
- The noise is white, at `snr_db` below the mean power of the EMG. The EMG of 10 s of the TA (350
  units) took 72 s on an Intel i5-10210U with other runs going.

`python/examples/grid_emg_decomposition.py` runs the TA at 10, 30 and 50% MVC and scores the
decomposition (section 36 of `MODEL-NOTES.md`).

## Export

```python
from pyremoto import to_neo, to_nwb, write_nwb

block = to_neo(run)                        # a neo.Block, for Elephant, SpikeInterface, ...
nwb = to_nwb(run)                          # a pynwb.NWBFile, in memory
write_nwb(run, "soleus.nwb")               # an NWB file
write_nwb(run, "soleus-only.nwb", spikes=["spikes-SOL"], series=["force-SOL", "emg-SOL"], signals=[])
```

`spikes`, `series` and `signals` pick outputs by name, in `to_neo`, `to_nwb` and `write_nwb`;
without them, every output of each kind goes in.

Or from the shell: `python -m pyremoto nwb results/soleus-400 soleus.nwb`, and
`python -m pyremoto info results/soleus-400` to see what a run holds.

A ReMoto server can make the NWB file itself: give it a Python with this package
(`REMOTO_PYTHON_COMMAND=/opt/remoto/venv/bin/python`, see `deploy/remoto.env.example`), and the
results screen gets **Export (NWB)**, and the API `GET /api/runs/{id}/export.nwb`. Without it, the
screen shows **Use in Python**, with the commands above for that run.

In **Neo**, a block with one segment: a `SpikeTrain` per neuron and point of recording (terminal,
soma, stimulus point), annotated with its nucleus, category, type and name and gathered in one
`Group` per output, and an `AnalogSignal` per time series and per stored signal. The annotations of
the block identify the run.

The sampling interval of each series, in both formats, is that of its own times, and not always the
integration step: with a step of 0.025 ms, the EMG has a sample every 0.025 ms and the force every
0.05 ms. A series without even spacing (the mean interval of a tract with Gaussian intervals) goes as
an `IrregularlySampledSignal` in Neo and with `timestamps` in NWB.

In **NWB**, the units table holds one row per neuron and point, with the columns `output`,
`nucleus`, `category`, `neuron_type`, `neuron_name`, `neuron_index` and `recording_point`; force,
EMG, joint angle and the other biomechanical series go to the processing module `behavior`, the
rest to `misc`, in their own units with the factor to SI in `conversion`. `notes` holds the
provenance and `protocol` the whole scenario, so that the file says how to run it again. Every file
says it was simulated (`data_collection`), and its subject is the model. The file passes the
validation of pynwb as it is; to deposit it on DANDI, pass `experimenter`, `institution` and a
`subject` with an age, which a simulation does not have:

```python
from pynwb.file import Subject

write_nwb(run, "soleus.nwb", experimenter=["Doe, Jane"], institution="...",
          subject=Subject(subject_id="remoto-model", species="Homo sapiens", age="P30Y"))
```

## Tests

```bash
pip install "./python[test]"
pytest python
```

The tests run on a small run written in the layout of the engine, and the search of the calibration
on a formula in place of the simulator. Eight of them run the engine itself, and are skipped when
the runner or Java is not found (`REMOTO_JAR`, `JAVA_HOME`).
