# pyremoto

ReMoto from Python: run a scenario, read its results, and export them to
[Neo](https://neo.readthedocs.io) and to [Neurodata Without Borders](https://nwb.org), so that
simulated spike trains, EMG and force go through the same analysis tools as recordings.

The package reads and writes the files of ReMoto as they are; it does not reimplement the model.
A run comes from the command-line runner (`remoto run`), from a ReMoto server through its REST API,
or from the `.zip` of **Export** on the results screen of the site.

## Install

From the root of the repository:

```bash
pip install ./python              # reading runs, scenarios, the API client
pip install "./python[neo]"       # + export to Neo
pip install "./python[nwb]"       # + export to NWB
pip install "./python[calibrate]" # + calibration of a descending command (Optuna)
pip install "./python[analysis]"  # + filters and the measures of a steady contraction (SciPy)
pip install "./python[datasets]"  # + the readers of the public datasets (SciPy, h5py)
```

Python 3.10 or newer. Running locally also needs Java 25 and the runner, built once:

```bash
./mvnw -pl remoto-cli -am package -DskipTests    # remoto-cli/target/remoto-cli.jar
```

## Run a scenario

```python
from pyremoto import Scenario, run_local

scenario = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
scenario.seed = 3
scenario.table("NEURON_TYPE").set({"QUANTITY": 400}, CD_NUCLEUS="SOL", CD_NEURON_TYPE="S")

run = run_local(scenario, "results/soleus-400", duration_ms=500, threads=4)
```

`run_local` finds the runner in `jar=`, then in `REMOTO_JAR`, then in
`remoto-cli/target/remoto-cli.jar` under the current folder, and Java in `java=`, `REMOTO_JAVA`,
`JAVA_HOME` or the `PATH`. The number of threads never changes the result. The folder has to be
new or empty: the runner refuses one that already has files (exit code 2, raised as `RunFailed`),
so that the files of two runs do not mix; run the example again with another folder, or delete
this one. Without a folder, the run goes to a new temporary one.

On a server, through the API (the address is the simulator's, ending in `/simulator`):

```python
from pyremoto import Client

client = Client("http://localhost:8081/simulator")
run = client.run(public_scenario_id="remoto-17-default-soleus-contraction")
run = client.run(scenario)                 # a scenario of your own, edited as above
```

The server keeps scenarios and runs in an area tied to a cookie, which the client keeps while it
lives; there are no accounts. `submit`, `wait` and `download` do the three steps of `run` one at a
time.

`run_batch` runs a scenario several times on the server, with its seed plus 0, 1, ..., as
`remoto sweep --seeds`, and returns the summary the server computes with the same code
(`n`, `mean`, `sd`, `se`, `ci95Low`, `ci95High` per measure):

```python
summary = client.run_batch(public_scenario_id="remoto-17-default-soleus-contraction",
                           repetitions=10, measures=["mean(forca-SOL,1000,5000)"])
```

`submit_batch`, `wait_batch` and `batch_summary` do its steps one at a time.

## Sweep a parameter

`sweep_local` is `remoto sweep` from Python: the same scenario run once for each value of a
parameter, with the measures of each simulation computed by the runner. The parameter and the
measures are written as on the command line (`remoto sweep --help`).

```python
from pyremoto import sweep_local

rows = sweep_local("scenarios/remoto-17-default-soleus-contraction.json", "seed", [1, 2, 3],
                   {"units": "units(disparos-SOL,300,1000)", "rate": "rate(disparos-SOL,300,1000)"},
                   duration_ms=1000)
rows[0]                                    # {'seed': 1.0, 'units': 331.0, 'rate': 12.9565}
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
rows = sweep_local("scenarios/remoto-17-default-soleus-contraction.json",
                   measures={"force": "mean(forca-SOL)", "spikes": "count(disparos-SOL)"},
                   design=[{tract: 4, "durationMs": 60, "seed": 17}, {tract: 5, "durationMs": 80, "seed": 5}])
rows[1]               # {tract: 5.0, 'durationMs': 80.0, 'seed': 5, 'engineVersion': 'remoto-legacy-2b5-...-rate1',
                      #  'force': 0.0583793, 'spikes': 10.0}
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
rows = sweep_local("scenarios/projectfr-h-reflex-m-wave.json", design=design.rows,
                   measures={"M": "p2p(emg-bruto-SOL,5,28)"})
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
measures = {"amp": "amp(emg-bruto-SOL,5,70,5)", "lat": "latency(emg-bruto-SOL,5,70,5)"}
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

scenario = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
targets = rate_targets("disparos-SOL", mean_hz=10, sd_hz=2, from_ms=500, to_ms=1500)
found = calibrate(scenario, targets, duration_ms=1500, n_trials=25,
                  space={"axons": (100, 1000), "connectivity": (0, 1),
                         "rate_hz": (10, 250), "order": (1, 10)})

found.params                               # the best command: axons, connectivity, rate_hz, order
found.measures, found.cost                 # what it gave, and how far from the targets
found.scenario.save("calibrated.json")     # the scenario with that command written in
found.trials                               # every candidate, a Trial: number, params, measures, cost
found.convergence()                        # the trial of the best cost, and how many came after it
found.ranges(within=0.05)                  # each property among the candidates close to the best
```

**The targets** are measures of `remoto sweep` with the value each should have. `rate_targets`
writes the mean and the standard deviation across units of the discharge rate (`rate_mean` and
`rate_sd`: the rate of a unit is 1000 over its mean interspike interval in the window, for the
units with three intervals or more). Any other measure works the same way, a force for example:
`{"mean(forca-SOL,500,1500)": 150}`, or a coherence between groups of units:
`coh(disparos-TA,2000,32000,1,5,12)` is the mean from 1 to 5 Hz of the coherence between the
cumulative spike trains of two groups of 12 units, as `cumulative_coherence` computes it (100 draws,
windows of 1 s, Hann), `coh_kept` the same with only the units a decomposition would keep (4 to 35
spikes/s, a CoV below 0.4), and two outputs joined by `:` take one group from each. The draws of the
runner are fixed and are not those of NumPy, so its coherence and that of `cumulative_coherence` on
the same spikes differ by the spread of a mean over 100 draws.

**The cost** of a candidate is `relative_error`: the sum over the targets of
`|target − simulated| / |target|`. With the two targets of `rate_targets` it is the cost of the
calibration published with MyoGen (Sîmpetru et al., 2026, eq. 1). That article says the standard
deviation of the rate follows eq. 9 of Watanabe et al. (2013), the variability of the rate of one
unit in time; the optimization script MyoGen publishes
(`examples/02_finetune/01_optimize_dd_for_target_firing_rate.py`) takes the standard deviation
across units of their mean rates, which is `rate_sd` here, and adds two penalties that are not in
the article. This package follows the equation of the article with the standard deviation of the
script, and no penalty. A candidate whose measure does not exist (a pool that does not fire) costs
`undefined=1000`, far above any error. `weights={name: w}` multiplies the error of a target by w, a
positive number (1 for a target left out): with targets of different kinds, a rate and a coherence
say, the plain sum is already a choice of weights, and `weights` says which.

**The space.** Without `space`, 100 to 1000 axons, a probability of 0 to 1 and 10 to 250 Hz, the
ranges of that article, and the tract keeps the process the scenario gives it. `"order": (low,
high)` searches the gamma order too, a continuous number (engine `gam1` or later: before it only
the whole part of the order counted). A property left out of the space stays as it is, and
`nuclei=["SOL"]` limits the connectivity to those pools.

**Several tracts and a common modulation.** `tract=["CM_ext", "CM_flex"]` searches the tracts
together: a property alone in the space (`"rate_hz"`) is one value for all of them, and
`"CM_flex.rate_hz"` that of one tract; `nuclei` can map each tract to its pools. Three properties of
the command put a common modulation on the rates of all the tracts, that of section 26.3 of the model
notes: `"slow"` and `"beta"`, the depths of a slow modulation (Gaussian noise low-pass filtered at
5 Hz) and of a beta oscillation (Gaussian noise from 15 to 30 Hz), in fractions of the rate, so that
the rate of each axon is r · (1 + slow · s(t) + beta · β(t)); and, with several tracts, `"shared"`,
the fraction of the two that they share (1 without it). The modulation is drawn from the seed of each
run, so with any of the three in the space each seed runs as a scenario of its own. It needs SciPy.
`set_common_modulation(scenario, "CM_flex", slow=0.01, beta=0.025)` writes one without searching; for
a run of 32 s it gives, point for point, the series of the grid of section 26.3. A call with one tract
and none of the three searches as before.

```python
targets = {"mean(torque,2000,32000)": 3.79, "cv(torque,2000,32000)": 0.0136,
           "coh_kept(disparos-TA,2000,32000,1,5,12)": 0.62,
           "coh_kept(disparos-TA,2000,32000,15,30,12)": 0.32}
found = calibrate(ta, targets, tract="CM_flex", seeds=[1, 2], n_trials=40,
                  space={"rate_hz": (125, 155), "slow": (0, 0.05), "beta": (0, 0.1), "order": (1, 10)})
```

**What it costs.** Each candidate is one `remoto sweep` over `seeds=` (the seed of the scenario
alone, without it), each measure averaged across them: `n_trials` times the number of seeds in
simulations. The same call tries the same candidates (`sampler_seed`; `sampler=` takes any Optuna
sampler), and `simulate=` replaces the local runner by a function of your own, from the candidate
scenario to its measures. `set_descending_command` writes a command into a scenario without
searching.

**How the search went.** `found.convergence()` is a `Convergence`: the trial of the best cost, how
many trials came after it with no better one, and the lowest cost after each trial. A best found in
the last few trials says that more trials may still lower the cost. `found.near(within)` gives the
trials whose cost is at most `within` above the best, and `found.ranges(within)` the lowest and the
highest value of each property among them: a wide range means that, with these targets, commands far
apart in that property fit about as well. Both measure the fit, not how right the command is.

**Where the rate is written.** A scenario declares the rate of a tract as a mean interval (`MEAN`, in
ms) or as a constant modulating signal, and the engine adds the two. The engine reads `MEAN` as a
whole number of ms, the fraction cut off (7.06 runs as 7 ms, 142.9 spikes/s). `rate_hz` goes into
the constant signal when the tract has one (`projectfr-force-variability`). In a tract with no
signal it goes into `MEAN` when 1000 / rate is a whole number, and otherwise turns the signal of the
tract into a constant one on the rate, from 0 to the duration of the scenario, with `MEAN` at 0: the
rate asked is the rate that runs (up to pyremoto 4.6, 80 spikes/s was written as 12.5 ms and ran at
83.3). With `duration_ms`, `calibrate` gives each candidate that duration before writing its
command, so the signal lasts the whole run. A tract whose rate follows a ramp or a series of points
has no single rate, and `rate_hz` is refused for it.

## Read a run

```python
from pyremoto import Run

run = Run("results/soleus-400")            # or Run("01M8....zip"), the export of the site
run.provenance()                           # seed, engine version, scenario hash, step, duration
run.outputs("disparos")                    # the spike outputs; "serie" and "tabela" for the others

mns = run.spikes("disparos-SOL")           # one train (ms) per motoneuron, silent ones included
mns.neurons[0]                             # Neuron(nucleus='SOL', category='MN', type='FF', name='MN FF 1', index=451, ...)
force = run.series("forca-SOL")            # force.times_ms, force.values, force.unit == "N"
vs = run.signals("sinais-SOL-S-1")         # vs.columns["Vs"], vs.units["Vs"] == "mV"
run.table("tabela-resumo")                 # a table as rows of text
```

The names of outputs and columns are those the engine writes (in Portuguese: `disparos` are
spikes, `forca` force, `sinais` the stored signals of a neuron); `results/catalogo.csv.gz` in every
run (`catalogo.csv` in the `.zip` of the site) describes each one in English, and `Run.catalog`
reads it. The neurons of a spike output come in the order of the summary table (`tabela-resumo`),
not of size: in the run above, the 50 FF units first, then the 400 S and the 50 FR. `index` is the
number of the neuron in the spike file.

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
`ankle_emg_spectrum.py` (de Freitas and Kohn, section 21), `spindle_stretch.py` (Blum, section 22),
`ankle_torque.py` (Bradford, Crouzier and AnkleImage, section 23) and `ankle_perturbations.py` (van 't
Veld, section 25), all in `python/examples`:

```bash
python python/examples/triceps_coherence.py people --hug DIR --out results/triceps-coherence
```

None of the data is in the repository.

## Measure a steady contraction

`remoto sweep` measures a series as the engine wrote it. An experiment on force variability
measures it after a filter and after removing its drift, and `pyremoto.analysis` does the same to a
run, so that a simulated number and a published one are the same measure:

```python
from pyremoto import (DE_FREITAS_NOTCHES_HZ, Scenario, cumulative_coherence, discharge_statistics,
                      emg_periodogram, emg_spectrum, population_synchrony, power_law, run_local,
                      set_descending_command, steady)

scenario = Scenario.load("scenarios/projectfr-force-variability.json")
run = run_local(scenario, "results/contraction", duration_ms=5000)   # or Run(...) of a run you have
torque = steady(run.series("torque"), 2000, 5000)        # 25 Hz, zero phase, detrended
torque.mean, torque.sd, torque.cv                        # in the unit of the series; cv = sd / |mean|
emg = steady(run.series("emg-SOL"), 2000, 5000, cutoff_hz=5, rectify=True, remove_trend=False)

units = discharge_statistics(run.spikes("disparos-SOL"), 2000, 5000)
units.rate_hz, units.isi_cv, units.cv2                   # one value per motoneuron, nan when not measured
units.summary()                                          # active and measured units, median, mean and SD

spectrum = emg_spectrum(run.series("emg-bruto-SOL"), 2000, 5000)   # Welch, 1 Hz, band-pass of 10 to 500 Hz
spectrum.mean_frequency(), spectrum.median_frequency()  # the MNF and the MDF, in Hz
one = emg_periodogram(run.series("emg-bruto-SOL"), 2000, 5000, notch_hz=DE_FREITAS_NOTCHES_HZ)
one.median_frequency((20, 1000), centred=True)           # one periodogram, the MDF of de Freitas and Kohn
population_synchrony(run.spikes("disparos-SOL"), 2000, 5000).psi  # about 0 for independent units
coherence = cumulative_coherence(run.spikes("disparos-SOL"), 0, 5000)  # two halves, 100 draws, 5 windows of 1 s
coherence.mean(1, 5), coherence.confidence_level         # the common drive, and the level of chance
cumulative_coherence(run.spikes("disparos-SOL"), 0, 5000, other=run.spikes("disparos-MG")).mean(1, 5)

torques = []                                             # one run per level of the descending command
for rate in (50, 100, 150):
    level = set_descending_command(Scenario.load("scenarios/projectfr-force-variability.json"), rate_hz=rate)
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
  the processing of Cardoso de Oliveira et al. (2022), the study of the `aidp-*` scenarios: the whole
  series through a zero-phase 1st-order Butterworth band-pass of 10 to 500 Hz, a Hamming window and
  segments of 1 s (1 Hz of resolution) shared by half. The series to process like this is
  `emg-bruto-<M>`, the EMG without the noise and the filter of the amplifier.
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
- **`cumulative_coherence`** is the coherence between the cumulative spike trains (the spikes of a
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
the `aidp-*` scenarios and these with the MUAP of the tibialis anterior lengthened, and regenerates
the tables of section 21 of `MODEL-NOTES.md`, the values of the people beside those of ReMoto.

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
their files is in the repository); `report` regenerates the tables of section 23 of
`MODEL-NOTES.md`.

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
(the grid at 20%, and the command as published at 15 to 30% with three seeds; `--command d,b,order`
adds a command at those levels and seeds); `search` looks for the command of the grid with
`calibrate` instead (the rate, d, b and the order together, against the medians of the people at
20%, seed 1), keeps its trials in `search/` and runs the command found as the grid's are; `report`
writes the tables of section 26 of `MODEL-NOTES.md`. The rate of the tract is all in a series (`MEAN` 0), since the engine reads
`MEAN` as a whole number of ms.

```bash
python python/examples/corticomuscular_coherence.py people --out results/cmc --zicher DIR
python python/examples/corticomuscular_coherence.py run    --out results/cmc
python python/examples/corticomuscular_coherence.py run    --out results/cmc --command 0.01,0.025,4
python python/examples/corticomuscular_coherence.py search --out results/cmc --trials 48
python python/examples/corticomuscular_coherence.py report --out results/cmc
```

Both keep one record per file or run and can be stopped and started again; `run --keep
catalogo,disparos-TA,torque` keeps those outputs of each run, with the SHA-256 of all of them in
`outputs.sha256`. None of the files of the two datasets is in the repository: they are downloaded
as the two records say. What they do not do: the EEG of ReMoto is the oscillation itself, with no
noise of measurement, so its coherence with the units is an upper bound of what an EEG would give;
and the pyramidal tract neurons are those of the arm of a monkey holding still, not of the leg of a
person in a steady contraction.

### The study of force variability

`python/examples/force_variability.py` puts the pieces together for the isometric plantar flexion
of Watanabe et al. (2013), on the scenario `projectfr-force-variability`: the maximal contraction
of the model (Poisson axons at 250 spikes/s), the eight levels with the gamma commands of the study
(and, on request, the same rates as Poisson processes), ten seeds each, 5 s simulated and the last
3 s analyzed, everything in % of the simulated MVC.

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

run = run_local(Scenario.load("scenarios/projectfr-h-reflex-m-wave.json"), "results/h-reflex")
m = evoked_response(run.series("emg-bruto-SOL"), 5, 28, stimulus_ms=5)    # the M wave of a pulse at 5 ms
m.latency_ms, m.duration_ms, m.amplitude, m.area                         # ms, ms, mV and mV·ms
h = evoked_response(run.series("emg-bruto-SOL"), 28, 50, stimulus_ms=5)   # the H reflex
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
Measure `emg-bruto-<M>`, the EMG without noise: on `emg-<M>` the noise and the filter move the
baseline.

Two responses of the same muscle, to a distal and to a proximal stimulus, give the conduction
between the two points (issue #126). `Scenario.move_stimulus` moves the point of the stimulus along
the nerve and keeps its length, and `two_point_conduction` returns a `TwoPointConduction`, with the
ratios proximal over distal of the amplitude, the area and the duration and the velocity between
the points:

```python
from pyremoto import two_point_conduction

s = Scenario.load("scenarios/projectfr-h-reflex-m-wave.json")
distal = s.copy()
distal.move_stimulus("PTN", end_plate=0.08)                          # 0.12 m below the popliteal fossa
d, p = (evoked_response(run_local(x, f"results/{n}").series("emg-bruto-SOL"), 5, 25, stimulus_ms=5)
        for x, n in ((distal, "distal"), (s, "proximal")))
c = two_point_conduction(d, p, distance_m=0.12)
c.amplitude_drop, c.duration_increase, c.velocity_m_s
```

A block between the points is `settings["axonSegment"]`, a stretch in m from the end plate, with
`axonConductionBlock`; the scripting guide and section 27 of `MODEL-NOTES.md` have the rest.

## Measure the stiffness and the reflex gain of a joint

```python
import numpy as np
from pyremoto import Scenario, parallel_cascade, run_local

run = run_local(Scenario.load("scenarios/ankle-position-perturbations.json"), "results/e8")
angle, torque = run.series("articulacao-angulo"), run.series("torque")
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
after `discard_s` (2 s) instead of through the filters of 0.033 Hz of the online form. `sign=-1`
gives `K` and `G` positive for the convention of the device and of ReMoto, the torque into plantar
flexion negative. In ReMoto the angle comes with no velocity, so the velocity is its derivative; in
the people of van 't Veld et al. the derivative in place of the measured velocity lowers K by 0.3 to
0.5% and G by 0.7 to 1.4%, the medians of the periods at 0 and −5 N·m (section 25).

### The perturbations of the ankle against open data

`python/examples/ankle_perturbations.py` compares ReMoto with van 't Veld et al. (2021a and 2021b;
issues #102 and #147): K and G of the public scenario E8 with the measured position at 0.5, 1, 2
and 4 ms per point (E8 has 2), three seeds each, and at 0.5 ms with the position low-passed at
100 Hz; the M1 and M2 reflexes in the 12 trials of ramps of a subject of 2021b, one run per trial;
and the reflex EMG of the soleus and the gastrocnemii after each perturbation of E8 into
dorsiflexion. `people` measures the same in the people, from the folders of `datasets/vantveld2021a.md`
and `datasets/vantveld2021b.md` (none of their files is in the repository), with the position of
2021a also resampled at those spacings; `report` writes `results.json`, which holds every number of
sections 25 and 25.3 of `MODEL-NOTES.md` that comes from these runs.

```bash
python python/examples/ankle_perturbations.py run    --out results/ankle-perturbations \
    --vantveld2021a DIR_A --vantveld2021b DIR_B
python python/examples/ankle_perturbations.py people --out results/ankle-perturbations \
    --vantveld2021a DIR_A --vantveld2021b DIR_B
python python/examples/ankle_perturbations.py report --out results/ankle-perturbations
```

`run` builds each scenario from E8 and the published files, and checks first that its points of
2 ms are those of E8; it keeps for each run a small `.npz` of the signals it measures and a `.json`
record, deletes the run (`--keep-runs` keeps it), and can be stopped and started again; `--parts`
runs a part (`spacing`, `smooth`, `ramps`). On an AMD Ryzen 5 7500X3D with Java 25 and no other run
at the same time, a run of `spacing` or `smooth` takes about 5 minutes and one of `ramps` 20 to 26,
about five and a half hours for the 27 runs; `people` takes about 2 minutes.

## Measure the recruitment in a trapezoid and ΔF in a triangle

```python
from pyremoto import Scenario, delta_f, recruitment, run_local, trapezoid_phases

run = run_local(Scenario.load("scenarios/recruitment-ta-trapezoid.json"), "results/trapezoid")
torque = run.series("torque")
percent = (torque.times_ms, 100 * torque.values / 18.97)     # in % of the maximal torque of the model
phases = trapezoid_phases(percent)                           # a Trapezoid: rise, plateau, fall, level
units = recruitment(run.spikes("disparos-TA"), percent, phases)
units.recruitment, units.derecruitment                       # one threshold per unit, nan when not measured
units.recruitment_rate_hz, units.plateau_rate_hz, units.rate_slope
units.summary()                                              # quartiles of the thresholds, rate against threshold

run = run_local(Scenario.load("scenarios/delta-f-ta-triangle.json"), "results/triangle")
found = delta_f(run.spikes("disparos-TA"))                   # a DeltaF
found.delta_f, found.pairs                                   # per test unit: the mean over its pairs, how many
found.summary()["delta_f_median"]
```

The scenarios are A11 and A13; A12 (`recruitment-triceps-trapezoid`) is the trapezoid of the
triceps surae. 18.97 N·m is the torque of the maximal contraction of the model in the tibialis
anterior, which their descriptions give.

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
  window of 2 s instead, and every criterion is an argument. On a control whose rate follows a
  triangle exactly, the polynomial overestimates ΔF by about 0.35 spikes/s (the tests). Section 17
  of `MODEL-NOTES.md` measures ΔF in A13 against the people.

## Export

```python
from pyremoto import to_neo, to_nwb, write_nwb

block = to_neo(run)                        # a neo.Block, for Elephant, SpikeInterface, ...
nwb = to_nwb(run)                          # a pynwb.NWBFile, in memory
write_nwb(run, "soleus.nwb")               # an NWB file
write_nwb(run, "soleus-only.nwb", spikes=["disparos-SOL"], series=["forca-SOL", "emg-SOL"], signals=[])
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
