# The programs of the gate of the ankle model

This folder has the two gates: the first one, which ran on 2026-12-30, and [the second one](#the-second-gate), which has not run.

The gate compares one frozen model of the ankle with twelve measures of people that took no part in its tuning.
Its protocol, with the values of the people, the rules and the dated notes, is section 42 of
[`docs/model-notes/calibration-and-person.md`](../../docs/model-notes/calibration-and-person.md). This folder has the
code of the analysis, which the protocol asks to be written before the tag. It is not part of the `pyremoto` package.

**Nobody runs the measures on ReMoto before the tag of the gate** (section 42.3). The tests of this code
(`python/tests/test_gate_analysis.py`) use made-up data whose answer is known, and a made-up engine.

| File | What it has |
|---|---|
| `conditions.py` | the scenario of each measure and what the experiment sets on it: the angle, the command, the stimulus, the turn |
| `measures.py` | the calculation of each measure, on arrays |
| `lab.py` | the runs of the engine, kept in a folder so that none is made twice |
| `experiment.py` | the order of each measure: the maximal torque, the command of the level, the threshold, the runs, the value |
| `predict.py` | the program that runs the two models and writes the predictions. It has no value of people |
| `compare.py` | the program that compares the deposited predictions with people, by the rules |

**The gate ran on 2026-12-30,** on the tag `v4.14.0`, and no group of measures passes. The result is the last note of section 42.5, and the predictions are
[doi:10.5281/zenodo.25788777](https://doi.org/10.5281/zenodo.25788777). What follows is kept to repeat it.

## On the day of the gate

It needs Java 25, Python 3.10 or newer with `pip install "./python[analysis]"`, about 60 GB of free disk, and a clone at
the tag with no change in it. The folder of the runs stays outside the clone.

```sh
git switch --detach TAG        # the tag of the gate, named in a dated note of section 42.5
./mvnw -pl remoto-cli -am clean package -DskipTests
export JAVA_TOOL_OPTIONS=-Xmx2g

python python/gate/predict.py plan                               # what runs, the time, and whether the model is one
python python/gate/predict.py check                              # are the scenarios valid? Nothing is simulated
python python/gate/predict.py run --out ../gate-runs --jobs 5    # it can be stopped and run again
python python/gate/predict.py write --out ../gate-runs           # predictions.json and its SHA-256
```

`predictions.json` is then deposited in a public repository kept by a third party (section 42.5). Only after that:

```sh
python python/gate/compare.py ../gate-runs/predictions.json --deposited https://doi.org/... --sha256 ...
```

Two machines can share the work, both with the jar of the release of that tag (`--jar remoto-cli-VERSION.jar`), since a jar built on each
would have another SHA-256. Each one does `run` and `write` with its own `--measures`, and the parts make one file:

```sh
python python/gate/predict.py write --out ../gate-runs --measures 2 3 6 --jar ../remoto-cli-VERSION.jar   # predictions-part-2-3-6.json
python python/gate/predict.py join PART PART --out ../gate --jar ../remoto-cli-VERSION.jar                # predictions.json
```

`join` refuses parts of another version, a value that is missing and one that is there twice. Measure 5 reads the runs of 4, and
9 and 11 those of 7: they go together.

`compare.py` writes `comparison.json` and `comparison.md`: the value of each model in each measure, the hits, the verdict of each
group, the distances in interquartile ranges, and in how many measures the calibrated model is closer.

`plan` counts about 7,800 simulated seconds, with half a step counted twice: up to some 13 hours with five runs together on a
desktop computer of 2024. Every run is kept as it ends, so that a run that is stopped goes
on from there, with any number of jobs. `run` accepts `--measures 7 9 11`, to do a part at a time. `run` and `write` refuse a checkout with
changes or without a tag, a folder with the runs of another version, and any version of the profile but the one that the
gate tests, version 3. The runs that the model itself stops, and the levels that it does not reach, are kept with the
reason, as values that the model does not give; any other failure is an error, to be mended before going on. In measure 12
the search of the command needs the five seeds, so a run of it that the model stops takes the value from all of them. A
calculation that fails does not hold the file: its value is missing with the reason "defect of the analysis", and `write`
says it.

## What the protocol left open, and what this code does

These readings are in the dated notes of section 42.5 (2026-12-24 to 2026-12-27), as provisional: the authors can
change them, there and here, until the tag. None of them comes from a result of the model, but that on the maximal torque of the
comparator: it was chosen after seeing the rates that its whole pool needs.

| Measure | What is open | What the code does |
|---|---|---|
| all | the scenarios of the list have to be built with one version of the profile | it builds them: the original, the changes of the task (the command, the stimulus, the duration, which neurons are on), and then the profile. The files of `scenarios/` do not change. The tasks are in `tasks/`, as release 4.14.0 had them, since the public scenarios were made again after the gate (issue #194). It refuses any version but 3 |
| all | the axons of version 3 of the profile (section 37.10). The profile names one tract for each group of muscles | in the scenario of measures 4 and 5 the tracts of the gastrocnemii are copies of that of the soleus, and get as many axons. The steps of the search of a command are of the same input, so with more axons they are of a lower rate |
| 6 | the slow part of the common input, which the task had for the tract of 400 axons | 1.25 times as deep in the calibrated model, chosen again in the scenario of section 37.10; the comparator keeps its own |
| all | how many seeds may give no value | the median needs 3 of the 5; with fewer, the model gives no value |
| 1 to 6, 12 | the level "to within 1% of the maximal torque" | in seed 1 first, and then in the mean of the five seeds |
| 1 to 6, 12 | the maximal torque of the comparator | that at 250 spikes/s, the rate of its publications (section 42.5, the note of 2026-12-27). Nothing is looked for, and the whole pool does not fire there: the predictions and the comparison say so |
| 1 to 6, 12 | the maximal torque of a pool of the calibrated model that no command fires whole | the grid goes to 2000 spikes/s. If no rate up to there fires the whole pool, it is the torque at 2000, and the predictions and the comparison say so |
| 1 to 6, 12 | "the same command" at half the step | the maximal torque and the command are found at the step of the scenario, and used at both |
| 7 to 11 | the current at half the step | a multiple of a threshold, or a size of the reflex: it is found again at each step by the same rule |
| 1 | which units count, and where their controls come from. The K largest units that fire of a whole pool come in last and almost together, so none of them has a control that starts 1 s before: there would be no value in any model that recruits by size | the 12 largest units that have a ΔF, each with its controls among all the units that fire |
| 1 | the numbers of the support vector regression | those of Beauchamp et al. (2022, [doi:10.1088/1741-2552/ac4594](https://doi.org/10.1088/1741-2552/ac4594)): kernel of 1.6 s, regularization 370, margin of 1/11 of the interquartile range, the five rates at each end with five times the weight |
| 1 | the command of the triangle | made as that of `delta-f-ta` (section 17): the torque of constant commands every 20 spikes/s (in a tract of 400 axons), so that the torque and not the command is a triangle, from the 40 spikes/s of the scenario |
| 1 to 3 | the base of the triangle with a persistent calcium current that lasts, if the profile has it | zero, before and after. At the base of the scenario that current keeps units firing (sections 17 and 17.1). The comparator keeps its base |
| 1 to 3 | the level of a triangle | the largest mean torque over 500 ms |
| 1 to 5 | when a unit fires | 10 spikes in the triangle, the least that the regression takes; 3 intervals in the 6 s of the hold |
| 1 to 5 | whom the K largest units stand for. In a whole pool that recruits by size they are the last to come in, near the level of the contraction, and a recording has units from all of the range below it | what the rule says, except in 1. The result with every unit that fires is beside it, and does not count |
| 3 | the torque at the first spike | with no filter. A unit that starts after the peak of the torque keeps its place among the 18 and has no value |
| 4 and 5 | the maximal torque of a scenario with a tract for each muscle | the three tracts at the same rate, and the noise of the scenario |
| 4 to 6 | the slow input in the ramp | it multiplies the command from the start of the ramp |
| 6 | the 11 to 14 s of the source | counted from the start of the ramp |
| 7, 9 to 11 | the EMG and the windows | the EMG without the noise of the recording; the M wave from 2 to 20 ms and the H reflex from 20 to 50 ms after the start of the pulse, as in `remoto sweep --protocol hm` |
| 8 | the gastrocnemii are off in `legacy-h-reflex-m-wave` | they are on, in both models: the twitch is that of the three muscles |
| 10 | 10 pairs every 15 s are 135 s, and a run has at most 2 million steps: 50 s at half the step | 4 pairs, 15 s apart |
| 10 | the two equal pulses | the same number of steps in both (`pulseSteps` `width`), also in the curve that gives the current |
| 12 | 20 turns 10 to 20 s apart, by the same limit | 20 turns in one run, 2.3 s apart, the first at 4 s; the plate is held until 500 ms after the start of the turn and comes back in 700 ms |
| 11 | the start of the reflex | that of `evoked_response`: 5% of the largest distance from the baseline between 20 and 50 ms. If the end of the M wave is still above that at 20 ms, there is no value |
| 12 | the EMG | without the noise of the recording and with no filter, every 0.5 ms, as the recordings of the source |
| 12 | the ankle at 79° | 11° of dorsiflexion from the 90° between leg and foot |
| 12 | the torque of 10% | that of the ankle, with the passive one, from 4 to 6 s of a run with no turn |

## The second gate

It tests version 5 of the profile, as release 4.15.0 has it, with twelve other measures of people (13 to 24). Its list and its rules are
section 42.6 of the same notes, accepted on 2027-01-02. **Nobody runs these measures before its tag.** The tests
(`python/tests/test_second_gate.py`) use made-up data and a made-up engine.

| File | What it has |
|---|---|
| `second_conditions.py` | the scenario of each measure and what the experiment sets on it |
| `second_measures.py` | the calculations that the first gate did not have, and the potential of each unit on the skin |
| `second_experiment.py` | the order of each measure, on the searches of `experiment.py`, and the lab that keeps the potentials |
| `second_predict.py` | the program that runs the models and writes the predictions. It has no value of people |
| `second_compare.py` | the program that compares the deposited predictions with people: hit, near or far, and the verdicts |

The commands are those of the first gate, with these two programs, and with the runner of release 4.15.0 and not one built from the tag:

```sh
python python/gate/second_predict.py plan
python python/gate/second_predict.py check --jar ../remoto-cli-4.15.0.jar
python python/gate/second_predict.py prove --jar ../remoto-cli-4.15.0.jar
python python/gate/second_predict.py run --out ../second-gate-runs --jobs 5 --jar ../remoto-cli-4.15.0.jar
python python/gate/second_predict.py write --out ../second-gate-runs --jar ../remoto-cli-4.15.0.jar
python python/gate/second_compare.py ../second-gate-runs/predictions.json --deposited https://doi.org/... --sha256 ...
```

- It refuses another runner, and scenarios or a profile whose values are not those of the tag `v4.15.0`. So the clone needs that tag.
- A third model, `fibres-on`, is the calibrated one with the sensory fibres on. It runs 13 to 18 only, and does not count.
- Several machines can share the work with `--measures` and `--models`, and `join` makes one file of the parts. Measures 13 and 14 read the
  same runs, and so do 15 and 16: they go together.
- `plan` gives the hours of each measure and model: some 12 in all, with five runs together at the pace of the first gate. Two halves that do
  not read each other's runs are `--measures 13 14 15 16 17 18` and `--measures 19 20 21 22 23 24`.
- Before they share the work, run `prove` on each machine. It makes short runs of two scenarios outside the list, and prints the SHA-256 of
  the code and one for all that the runs give. The two have to be the same. It needs no tag.
- What the list left open, and what the code does, is in the part *What the code had to settle* of section 42.6.
