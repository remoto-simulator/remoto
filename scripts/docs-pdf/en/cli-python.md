# The command line and Python, step by step

This chapter takes someone who has never run ReMoto outside the browser from nothing to a script that
runs simulations and reads their results, explaining each step, and it has the reference of every option
of the command line. The next chapter, *Outside the browser*, goes deeper into the use of each command;
*Analysis recipes in Python* shows how to take measures and figures out of the results.

## Why leave the browser

The simulator in the browser runs one simulation at a time, in a shared queue, with a limit on the
duration. Outside it, the same scenario file runs on your machine, with no queue and no limit other than
memory and disk, and gives the same numbers, bit for bit. There are three ways, and they combine:

| Way | What it is | When to use it |
|---|---|---|
| **Command line** (`remoto`) | A Java program, a single file `remoto-cli.jar`, run in a terminal | Long simulations, sweeps of a parameter, repetitions with several seeds, shell scripts and clusters |
| **Python** (`pyremoto`) | A Python package that edits scenarios, calls the command line and reads the results as numpy arrays | Analysis, plots, calibration, export to Neo and NWB |
| **REST API** | HTTP requests to a ReMoto server | Integrating with another language, or using the machine of a server |

The Python package **has no second engine**: to simulate, it calls the same `remoto-cli.jar`, which comes
inside it, as does Java. Someone who will only use Python can go straight to *Python: installing pyremoto*;
the next two sections are for the command line.

## What to install

| Program | What for | How to check |
|---|---|---|
| **Git** | Getting the code | `git --version` |
| **JDK 25** (Java 25 or newer; for instance Eclipse Temurin, from adoptium.net) | Building and running the command line | `java -version` must say 25 or more |
| **Python 3.10** or newer (optional) | The `pyremoto` package | `python --version` |

Maven need not be installed: the repository has the *wrapper* (`mvnw`, and `mvnw.cmd` on Windows), which
downloads the right version the first time. If `java -version` shows an old version, the terminal is
finding another Java: set the variable `JAVA_HOME` to the folder of the JDK 25 and put `JAVA_HOME/bin` at
the start of the `PATH`.

The commands of this chapter are given for two terminals: **bash** (Linux, macOS and Git Bash on
Windows) and **PowerShell** (the default terminal of Windows). When only one form is given, it works in
both.

## Building the command line

```
git clone https://github.com/remoto-simulator/remoto.git
cd remoto
```

Then, in bash:

```
./mvnw -pl remoto-cli -am package -DskipTests
```

or in PowerShell (the `.\` is required: PowerShell does not run programs from the current folder
without it):

```
.\mvnw -pl remoto-cli -am package -DskipTests
```

What each part says: `-pl remoto-cli` builds the module of the command line; `-am` also builds the
modules it depends on (the engine); `package` makes the JAR; `-DskipTests` skips the tests, which take
much longer than the build. The first time downloads Maven and the libraries and takes a few minutes; the
next ones, under a minute. The result is **`remoto-cli/target/remoto-cli.jar`**, a single file that can
be copied to any machine with Java 25 (a server, a cluster node) without the rest of the repository.

Check it:

```
java -jar remoto-cli/target/remoto-cli.jar --version
```

The first line is the version of the code; the second, the **engine version** (`remoto-legacy-2b5-…`).
Two results compare number for number only when the engine version is the same.

### A shortcut: the `remoto` command

Typing `java -jar remoto-cli/target/remoto-cli.jar` every time gets tiring. The rest of this chapter
writes `remoto` in its place. For the shortcut to work, create it with the full path of the JAR on your
machine.

In bash, add this line to `~/.bashrc` (or `~/.zshrc` on macOS) and open a new terminal:

```
alias remoto='java -jar ~/remoto/remoto-cli/target/remoto-cli.jar'
```

In PowerShell, open your profile with `notepad $PROFILE` (create the file if Notepad asks), paste the
function below and open a new terminal:

```
function remoto {
  $OFS = ','
  $a = @($args | ForEach-Object { if ($_ -is [array]) { "$_" } else { $_ } })
  java -jar C:\remoto\remoto-cli\target\remoto-cli.jar @a
}
```

The function is longer than a plain alias because of commas: PowerShell reads `--values 5,15,30` as a
list of three items and would pass Java three separate arguments. The function joins back what had
commas. If PowerShell refuses the profile because of the script execution policy, run
`Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` once.

## The first simulation

From the folder of the repository (where the folder `scenarios/` is, with the public scenarios):

```
remoto run scenarios/legacy-soleus-contraction.json --duration-ms 300 -o results/soleus
```

In words: run (`run`) the scenario of the soleus contraction, for 300 ms of simulated time
(`--duration-ms 300`, in place of the duration stored in the scenario), and write everything to the
folder `results/soleus` (`-o`, for *output*). The folder must be new or empty; if it already has files,
the command stops and says so, so that two simulations never mix.

While it runs, the terminal shows the progress every 10 % and, at the end, the full path of the folder:

```
    0%
   10%
   ...
  100%
C:\remoto\results\soleus
```

On the machine this text was written on (Windows 11, all threads), these 300 simulated ms took about
10 s, counting the start of Java. The time grows in proportion to the simulated duration and to the
number of neurons of the scenario.

### What is in the folder

```
results/soleus/
  manifest.json      the seed, the engine version, the hash of the scenario, the state (DONE, CANCELED, FAILED)
  config.json        the scenario exactly as it ran, with --seed and --duration-ms applied
  results/
    catalogo.csv.gz  what each output is: kind, nucleus, quantity, unit, description in English
    forca-SOL.csv.gz       the force of the soleus, in N
    disparos-SOL.csv.gz    the spike times of the motoneurons
    emg-SOL.csv.gz         the filtered EMG, in mV
    ...              (in this simulation, 47 outputs besides the catalog)
```

Each output is a CSV compressed with gzip. Excel, LibreOffice, R and pandas open it once uncompressed (in
bash, `gzip -dc file.csv.gz > file.csv`; on Windows, 7-Zip). The names of the outputs are in Portuguese
(`forca` is force, `disparos` spikes, `tabela` table, `sinais` signals). There are three kinds:

| Kind | Columns | Example |
|---|---|---|
| **series** (`serie`) | `t_ms` and the value, with the unit in the header (`valor[N]`); one line per integration step | `forca-SOL`, `emg-SOL`, `torque`, `articulacao-angulo` |
| **spikes** (`disparos`) | `t_ms` and `unidade` (the number of the neuron); one line per spike | `disparos-SOL`, `disparos-SOL-Ia` |
| **table** (`tabela`) | the properties of each neuron, or the signals of a recorded neuron | `tabela-motoneuronios-SOL`, `sinais-SOL-S-1` |

To know what each output is, read `catalogo.csv.gz`; with Python installed (further on),
`python -m pyremoto info results/soleus` lists everything at once.

## How to read a command

Every command has the same form:

```
remoto <command> <scenario file> [options]
```

- The **command** is one of seven: `run`, `sweep`, `converge`, `validate`, `emg-noise`, `threshold-tracking`
  and `export-legacy`.
- **Options** start with `--` (or `-` in the short form, like `-o`). The value comes after a space or an
  `=`: `--seed 3` and `--seed=3` are the same. The order of the options does not matter.
- A value with spaces, parentheses or quotes goes **in quotes**: `--measure "H=p2p(emg-SOL,25,55)"`.
- A long command can be broken over several lines: with `\` at the end of the line in bash; with the
  backtick `` ` `` in PowerShell. Or write it on one line.
- `remoto --help` lists the commands, and `remoto <command> --help` explains every option of one of
  them.

In a pipe or redirected to a file, the messages of the commands are written in UTF-8; an old Windows
console may show a symbol such as µ wrongly, which does not affect the files written.

## Reference of the commands

### remoto run — one simulation

| Option | What it does | Default |
|---|---|---|
| `<file>` | the scenario, a JSON file | required |
| `-o`, `--out` | the folder of the results, new or empty | `./resultados/<id>` |
| `--duration-ms` | the simulated duration, in ms, in place of the scenario's | the scenario's |
| `--seed` | the seed of the random draws, in place of the scenario's | the scenario's |
| `--threads` | how many threads the engine uses; the result is the same with any value | all cores |

If the duration asked for goes past the end of the last command of the scenario (the descending tract,
the stimulus), the command warns: after that instant nothing acts on the system any more. To extend the
task, also raise the end of the command in the scenario.

### remoto sweep — a sweep

Runs the scenario once for each value of a parameter and writes, to `sweep.csv`, one line per value with
the measures asked for. There are two ways to say what varies and what is measured.

**The ready protocols** (`--protocol`):

| Protocol | What varies | What is measured | Its own options (default) |
|---|---|---|---|
| `hm` | the intensity of the nerve stimulus, in mA | the peak-to-peak EMG and how many motoneurons fired in the windows of the M wave and of the H reflex | `--nerve` (PTN), `--muscle` (SOL), `--m-window` (2:20), `--h-window` (20:50) |
| `ct` | the conditioning-test interval, in ms | the same as `hm`, in windows tied to the test pulse | `--nerve` (PTN), `--cond-nerve` (CPN), `--cond-peak` (the scenario's), `--muscle`, `--m-window`, `--h-window` |
| `force` | the mean interval of the spikes of a descending tract, in ms | the mean, standard deviation and coefficient of variation of the force, and how many motoneurons fired | `--tract` (CM_ext), `--muscle` (SOL), `--from` (half the simulation), `--to` (the end) |

**Or any parameter** (`--param`), with measures you write (`--measure`). The parameter is one of:

| Form | Example | What changes |
|---|---|---|
| `TABLE:KEY=VALUE[,KEY=VALUE]:COLUMN` | `NERVE:CD_NERVE=PTN:PEAK` | a cell of the tables of the scenario (here, the intensity of the PTN nerve) |
| `settings.path` | `settings.nerveStimulus.PTN.pulseWidth` | a value of the *settings* of the scenario |
| `seed` | `--param seed --range 1:20:1` | the seed: repetitions of the same scenario |
| `durationMs` | `--param durationMs --values 500,1000` | the duration |

The values come from `--values 5,10,20` (a list) or from `--range 5:40:1` (from 5 to 40, in steps of 1).

Each **measure** is `[name=]function(output[,from,to])`: the function, the name of the output (the file
name without `.csv.gz`) and, optionally, a window in ms. The name before the `=` becomes the header of the
column.

| Function | Applies to | What it gives |
|---|---|---|
| `mean`, `sd`, `cv` | series | the mean, standard deviation and coefficient of variation in the window |
| `max`, `min`, `p2p` | series | the maximum, the minimum and the peak-to-peak |
| `latency`, `duration` | series | from the stimulus to the start of an evoked response, and from there to the end of its first phase (ms); the fourth argument is the instant of the stimulus |
| `amp`, `area` | series | from the baseline to the peak of the first phase of an evoked response, and the area of that phase (the unit of the series, and that unit times ms); the same fourth argument |
| `count` | spikes | how many spikes there were in the window |
| `units` | spikes | how many neurons fired at least once |
| `rate` | spikes | the firing rate of each unit (Hz); the number is the median across units |
| `isicv` | spikes | the coefficient of variation of the interspike intervals, unit by unit |
| `cv2` | spikes | the CV2 of the intervals, unit by unit |
| `rate_mean`, `rate_sd` (and the same for `isicv` and `cv2`) | spikes | the mean and standard deviation across units, in place of the median |
| `rate_coverage` (and `isicv_`, `cv2_`) | spikes | the coverage, in %, of a recorded distribution, given with `--reference` |
| `coherence` | spikes, of one nucleus or two | the mean coherence, in a band of frequencies, between the spike trains of two groups of units: `coherence(disparos-TA,2000,32000,1,5,12)`, from 1 to 5 Hz, between two groups of 12 units; with `disparos-SOL+disparos-MG`, one group from each nucleus. The window has 2 s or more, and without the last argument each group has half of the units that fire |

`rate`, `isicv` and `cv2` only count a unit with three intervals or more, and take a fourth argument, the
longest interval that counts, in ms (above it is a pause): `cv2(disparos-SOL,2000,5000,300)`. A measure
that does not exist in a simulation (no unit fired regularly) is left blank, never zero.

Other options of `sweep`:

| Option | What it does | Default |
|---|---|---|
| `-o`, `--out` | the folder for `sweep.csv` and the rest | `./varredura` |
| `--seeds N` | runs each value with N seeds (the scenario's, plus 1, plus 2...) and also writes `sweep-summary.csv`, with n, mean, standard deviation, standard error and 95 % confidence interval of each measure | no repetition |
| `--design FILE.csv` | a design instead of one parameter: one row per simulation, one column per parameter (the address of `--param` in the header, between double quotes when it has commas) and an optional column `seed`; each row runs as its scenario would run alone, and `sweep.csv` has the parameters as the file writes them, the seed, the engine (`engineVersion`) and the measures; with `--keep-runs`, `run-k/` has the `manifest.json` and the `config.json` of a run. A column holds a number (not a text, a series or a new row). Not with `--protocol`, `--param`, `--values`, `--range` or `--seeds` | — |
| `--keep-runs` | also keeps the full folder of each simulation (`run-1/`, `run-2/`...) | not kept |
| `--reference QUANTITY=FILE[:COLUMN]` | the recorded distribution for the `_coverage` measures | — |
| `--seed`, `--duration-ms`, `--threads` | as in `run` | the scenario's |

The simulations of a sweep run one after the other: the total time is that of one times the number of
values (times N, with `--seeds N`).

### remoto converge — does the integration step matter?

Runs the scenario with the step of the file, with half of it and with a quarter, and compares, for each
nucleus, the mean force, the number of spikes and the time of the first spike. Before that, it measures
the **noise floor**: the variation between seeds at the coarsest step, because changing the step also
changes the random draws. A difference below the floor is chance, not the step.

| Option | What it does | Default |
|---|---|---|
| `--refinements` | how many steps to compare, each half the one before | 3 |
| `--tolerance` | the variation accepted between two steps, in % | 1 |
| `--seeds` | how many seeds measure the noise floor (1 turns it off) | 3 |
| `--window-ms START:END` | the window compared, in ms (`2000:` goes to the end) | from the first windowed input of the scenario to the end |
| `--seed`, `--duration-ms`, `--threads` | as in `run` | the scenario's |

Each halving of the step doubles the time: three steps cost seven simulations, plus those of the floor.

### remoto validate — check before running

`remoto validate a.json b.json ...` says of each file `ok` or `invalid` with the errors. It is
the cheap test before spending hours of machine time on a scenario edited by hand.

### remoto emg-noise — the noise of a real recording

Reads an EMG recording (text or CSV, one sample per line) and measures the noise in the stretches of rest,
giving the levels that the EMG screen of the simulator takes. Options: `--fs` (the sampling rate, in Hz,
required), `--column` (the column of the signal, from 1; default, the last), `--unit` (uV, mV or V;
default uV), `--rest START:END` (a stretch of rest, in s, of at least 1 s; repeat for several; default,
the whole recording), `--mains` (the mains frequency; default, detected between 50 and 60 Hz), `--up-to`
(the low-pass of the amplifier; default, half the sampling rate) and `--ac-coupling` (default 10 Hz).

### remoto threshold-tracking — the excitability of the nerve

Runs on the node of Ranvier of the model the four clinical protocols of threshold tracking:
strength–duration, threshold electrotonus, current–threshold and recovery cycle. It needs no scenario file.
It prints the measures, and `-o tracking.json` writes the curves too. Options: `--axon motor`, `sensory` or
`both` (the default), `--temperature` (of the node, in °C; default 36, that of the parameters, while an exam
is at the temperature of the skin), `--test-width` (the test pulse; default 1 ms), `--conditioning` (the
pulse that starts the recovery cycle, in thresholds; default 3) and `--step` (default 0.05 ms).

### remoto export-legacy — from the database of the old site

Converts the configurations of the database of the original ReMoto (`--db legacy-db/remoto`, which comes
with the repository) into JSON scenarios. `--list` only lists; `--id 17,24,42` picks which; `--owner
guest`, those of one user of the old site; `--out`, the folder (default `./exported`); `--force`
overwrites files that already exist.

### Exit codes

A script knows what happened from the code the command ends with (`$?` in bash, `$LASTEXITCODE` in
PowerShell):

| Code | Meaning |
|---|---|
| 0 | it worked |
| 2 | an error in the request: invalid scenario, a file that does not exist or is not JSON, a wrong option, an output folder that is not empty |
| 3 | the simulation does not fit in the memory given to Java (the message says which `-Xmx` to use); in `converge`, it also means the result is not stable |
| 130 | interrupted with Ctrl+C (the manifest says `CANCELED`) |

## Recipes

**The recruitment curve of the H reflex and the M wave**, at three intensities:

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --values 12,13,20 -o results/hm-curve
```

The table is shown on screen and written to `results/hm-curve/sweep.csv`.

**A measure of your own at each intensity**, from 5 to 40 mA:

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --param NERVE:CD_NERVE=PTN:PEAK --range 5:40:1 --measure "M=p2p(emg-SOL,7,25)" --measure "H=p2p(emg-SOL,25,55)" -o results/batch
```

**Five seeds at each level of the descending command**, with the mean and the confidence interval:

```
remoto sweep scenarios/legacy-soleus-contraction.json --protocol force --values 3,4 --seeds 5 --duration-ms 1000 -o results/force-seeds
```

The summary is in `results/force-seeds/sweep-summary.csv`.

**Several simulations at the same time** (each one a process, with its own folder), in bash:

```
for s in 1 2 3 4; do
  java -Xmx2g -jar remoto-cli.jar run scenario.json --seed $s --threads 2 -o res/seed-$s &
done
wait
```

`-Xmx2g` (before `-jar`) gives Java 2 GB of memory. A common simulation needs much less; a 30 s task
reaches about 850 MB while writing its results. The chapter *Outside the browser* has the example for
clusters with SLURM.

## Python: installing pyremoto

`pip install pyremoto` installs all that a simulation needs: the package, the engine, the public scenarios
and Java 25. It asks for Python 3.10 or newer, and neither the repository nor a JDK. Use a virtual
environment, so as not to mix it with other projects. In bash:

```
python -m venv .venv
source .venv/bin/activate
pip install "pyremoto[neo,nwb]"
```

or in PowerShell:

```
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install "pyremoto[neo,nwb]"
```

The brackets are the **extras**, the optional parts. With none, the package runs simulations,
edits scenarios, reads results and talks to a server.

| Extra | Adds | For |
|---|---|---|
| `neo` | neo, quantities | `to_neo`: the result as a `neo.Block`, for Elephant and SpikeInterface |
| `nwb` | pynwb | `to_nwb`, `write_nwb`: the Neurodata Without Borders file |
| `calibrate` | optuna, scipy | `calibrate`: finding the descending command that gives a rate, a force or a coherence |
| `analysis` | scipy | `steady`, `emg_spectrum` and `emg_periodogram`: the filters and the spectrum to measure a contraction as an experiment does |
| `datasets` | scipy, h5py | `pyremoto.datasets`: the readers of the public datasets (MAT files, version 7.3 included) |

Check it with `python -m pyremoto version`, which shows the versions of the package and of the engine, and
which JAR and which Java it uses.

Java comes with the package on Linux and macOS (x86-64 and arm64) and on Windows (x86-64). On another
machine, such as Windows on ARM, install the JDK 25 apart. To use the code of a clone of the repository,
run `pip install "./python[neo,nwb]"` in its folder, and build the JAR as in the beginning of this chapter.

### Where pyremoto finds Java and the JAR

To simulate, `pyremoto` calls `remoto-cli.jar`. It looks for the JAR in this order: in the argument
`jar=` of the function; in the environment variable `REMOTO_JAR`; at `remoto-cli/target/remoto-cli.jar`
under the current folder; and inside the package. So whoever installed it with `pip install pyremoto` has
nothing to say, and a script that runs in the folder of the repository uses the JAR built there. To use
that JAR from another folder, set the variable (in bash, `export
REMOTO_JAR=~/remoto/remoto-cli/target/remoto-cli.jar`; in PowerShell, `$env:REMOTO_JAR =
"C:\remoto\remoto-cli\target\remoto-cli.jar"`, or `setx REMOTO_JAR ...` to keep it).

Java comes from `java=`, `REMOTO_JAVA`, `JAVA_HOME`, the `PATH` or the package, in that order. In
`JAVA_HOME` and on the `PATH`, one older than 25 is passed over.

## Python: the first script

Save it as `first.py`, in any folder, and run it with `python first.py`:

```
from pyremoto import Scenario, run_local

scenario = Scenario.load("legacy-soleus-contraction")
scenario.seed = 3                                  # changes the seed, only in this copy in memory

run = run_local(scenario, "results/py-soleus", duration_ms=300)

force = run.series("force-SOL")                    # a series: times_ms, values, unit
late = force.times_ms >= 150                       # the second half
print("mean force:", force.values[late].mean(), force.unit)

mns = run.spikes("spikes-SOL")                     # one spike train (ms) per motoneuron
active = sum(1 for train in mns.trains if len(train) > 0)
print(active, "of", len(mns.trains), "motoneurons fired")
```

Line by line: `Scenario.load` reads the scenario, by the id of a public one or by the path of a file
(`public_scenario_ids()` lists the public ones); changing `scenario.seed` does not change the file, only
the copy in memory. `run_local` writes that copy to a temporary file, runs `remoto run` with it, waits for
the end and returns the result already open (a `Run`). `run.series` returns a series with two numpy
arrays, `times_ms` and `values`, and the unit; `run.spikes` returns the spike trains, one per neuron,
including those that did not fire. If the simulation fails, `run_local` raises `RunFailed` with the
message of the command.

To open a result that already exists, without running again, use `Run`: it takes the folder of
`remoto run` or the `.zip` of *Export (ZIP)* on the site.

```
from pyremoto import Run

run = Run("results/soleus")
print(run.provenance())          # seed, engine version, hash of the scenario, step, duration
print([o.english_name for o in run.outputs("series")])
```

And in a terminal, without writing code: `python -m pyremoto info results/soleus` shows the provenance and
lists the outputs of each kind; `python -m pyremoto nwb results/soleus soleus.nwb` writes the NWB file.

## Python: reference of the package

| Name | What it is |
|---|---|
| `public_scenario_ids()` | the ids of the public scenarios, which `Scenario.load`, `run_local` and `sweep_local` take in place of a path |
| `Scenario.load(path)` | reads a scenario, by the path of a file or the id of a public one; `.seed`, `.duration_ms`, `.step_ms` and `.name` read and change; `.tables` lists the tables; `.table(name)` gives a `Table`; `.settings` is a dict; `.copy()` and `.save(path)` |
| `Table` | `.rows(KEY=value)` reads the matching rows; `.set({"COLUMN": value}, KEY=value)` changes those rows and says how many it changed |
| `run_local(scenario, folder, duration_ms=, seed=, threads=, jar=, java=)` | runs with the command line and returns a `Run`; without a folder, uses a temporary one |
| `Run(folder or zip)` | a result: `.provenance()`, `.outputs(kind)` (with what the catalog says of each output), `run["force-SOL"]` (any output by its name, in English or that of the file), `.series(name)`, `.spikes(name)`, `.signals(name)`, `.table(name)`, `.neurons` |
| `Series` | `times_ms`, `values` (numpy arrays) and `unit` |
| `SpikeOutput` | `trains` (an array of times, in ms, per neuron), `neurons` (nucleus, type and name of each) and `count`, the total number of spikes |
| `Signals` | the signals of a recorded neuron: `columns["Vs"]`, with the units in `units` |
| `sweep_local(scenario, parameter, values, measures, folder, seeds=, design=, ...)` | `remoto sweep` called from Python; returns one line (a dict) per simulation, and `.summary` with `seeds`; with `design=` (a CSV file or a list of dicts), one line per row of the design |
| `Client(address)` | a ReMoto server: `.run(...)`, `.run_batch(...)`, `.submit`, `.wait`, `.download`, `.public_scenarios()`, `.scenarios()` |
| `calibrate(scenario, targets, ...)`, `rate_targets(...)`, `set_descending_command(...)`, `common_modulation(...)` | searching for or setting the descending command, of one tract or several, with a common modulation when asked for (extra `calibrate`) |
| `maximal_contraction(scenario, muscles, tract=, seeds=, from_hz=, to_hz=, parallel=)` | the maximal contraction of the whole pool, with its command and the rates of the units; `.percent(torque)` gives a level in % of it. In a terminal: `python -m pyremoto maximal` |
| `steady(series, from, to, ...)`, `discharge_statistics(...)`, `power_law(...)`, `emg_spectrum(...)`, `emg_periodogram(...)`, `population_synchrony(...)`, `cumulative_coherence(...)`, `evoked_response(...)`, `parallel_cascade(...)` | measuring a contraction as an experiment does (extra `analysis`) |
| `threshold_tracking("motor", temperature_c=34)` | the four protocols of the excitability of nerves on the node of Ranvier, as a `ThresholdTracking`: the curves and, by name, the `measures`, their `units` and `how` each is taken |
| `cmap_scan(scenario, nerve, output, intensities, ...)`, `incremental_mune(scan)`, `staircase_mune(scan)`, `munix(m_wave, contractions)` | the number of motor units as the clinic estimates it: the CMAP scan, the incremental method, the staircase and the index (`munix` needs the extra `analysis`) |
| `morris_design(...)`, `morris(...)`, `sobol_design(...)`, `sobol(...)`, in `pyremoto.sensitivity` | which parameter moves which measure: the screening of Morris and the Sobol indices, from the runs of a design |
| `prior_design(...)`, `fit_surrogate(...)`, `Bank(...).posterior(...)`, `recovery(...)`, in `pyremoto.inference` | the parameters from the measures of an exam, with their uncertainty: a surrogate of ReMoto, the posterior with the noise of the exam, and the recovery test |
| `load_hug2021(folder)`, `load_caillet2023(folder)` and one function more per dataset, in `pyremoto.datasets` | a public dataset the user downloaded, its files checked against its record in `datasets/`, read into the objects of a run (extra `datasets`) |
| `read_exam(file)`, `read_edf(file)`, `read_otb(file)` | the exam of a person in EDF, EDF+, BDF or OTB+, as an `Exam`: a `Series` per channel, the `Annotation`s, `.stimuli(...)`, `.sweep(...)` and `.to_neo()` (NumPy alone; Neo for `to_neo`) |
| `Subject(scenario, name, subject_seed=, height_m=)`, with `add_visit(date, exams=, disease=)`, `run(folder)`, `measures(folder)` and `Subject.load(folder)` | one simulated subject over several visits: each `Visit` with its disease and its exams (`ExamProtocol.m_wave`, `.h_reflex`, `.f_wave`), a `VisitRecord` with the seeds, the hashes and the measures, and `verify_visit(folder)` |
| `to_neo(run)`, `to_nwb(run)`, `write_nwb(run, file)` | export (extras `neo` and `nwb`) |

Every function has its documentation, which Python shows with `help(name)`, for instance
`help(run_local)`. The `README.md` of the folder `python/` and the chapter *Outside the browser* have
examples of sweeps, calibration, servers and export.

## When something goes wrong

| What appears | Cause and fix |
|---|---|
| `java` is not recognized as a command | Java is not installed or not on the `PATH`. Install the JDK 25 and open a new terminal |
| `UnsupportedClassVersionError` | The Java found is older than 25. Check `java -version` and fix `JAVA_HOME` and the `PATH` |
| `mvnw` is not recognized (PowerShell) | Type `.\mvnw`, with the dot and the backslash |
| `Unable to access jarfile` | The path of the JAR is wrong, or the build did not finish. Check that `remoto-cli/target/remoto-cli.jar` exists |
| `the output folder already exists and is not empty` | Use another folder in `-o`, or delete the old one |
| `--values 5,15,30` becomes three arguments (PowerShell) | Use the `remoto` function of *A shortcut*, or quote the value: `--values "5,15,30"` |
| The simulation stops saying how much memory it would need | Give Java more memory with `-Xmx`, before `-jar`, with the value the message suggests |
| `FileNotFoundError: remoto-cli.jar not found` in Python | The package was installed from a clone, which has no JAR inside. Build it, or install with `pip install pyremoto` (see *Where pyremoto finds Java and the JAR*) |
| `ModuleNotFoundError: No module named 'pyremoto'` | The virtual environment is not active, or the package was installed in another Python. Activate `.venv` and run `pip install` again |
| Wrong accents in the Windows console | Only the display: the files are written correctly. `chcp 65001` switches the console to UTF-8 |
