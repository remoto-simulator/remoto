# Reproducibility

A ReMoto simulation is deterministic: three things are enough to redo it, number for number, on any
computer. This chapter says which they are, where to find them and what to write in a report or a paper so
that someone else can redo your result.

## The three things

| What | What it is | Where it is |
|---|---|---|
| **The scenario** | The whole configuration: structure, parameters, duration and step | The `.json` file of the scenario; in every simulation, the `config.json` (on screen: *Configuration (JSON)*) |
| **The seed** | The number that starts the random draws | On the *Scenario* screen of the editor; in the provenance of the simulation; in `manifest.json` |
| **The engine version** | Which version of the models did the computation | In the provenance of the simulation (*Engine version*); in `manifest.json` (`engineVersion`); in Python, `run.provenance()` |

With the three the same, the result is the same **bit for bit**: on the public server, on your machine or
on a cluster; in the browser, on the command line or through Python; with any number of threads; on
Windows, Linux or macOS; on x86-64 or arm64 processors.

## The engine version

The engine version is a name like `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1`. Each
suffix marks a change in what the engine computes (a fix, a new model). It is not the version of the
program (4.3.1, for example): several versions of the program can have the same engine, and it is the
engine that decides the numbers.

Two rules:

- **Results of different engine versions do not compare.** If a campaign started with one engine, finish
  with it, or redo everything with the new one.
- **For new work, use the most recent version.** It brings the fixes; the change log of the project says
  what each suffix changed and how much that moves the results.

## A simulation is a sample

What the seed fixes is one realization of the random draws, and not "the" result of the scenario. A number
taken from a single seed does not say how much it would change with another one. So:

- For any number that goes into a text, run **several seeds** and report the mean, the standard deviation
  and how many there were (batches of repetitions, `remoto sweep --seeds` or a loop in Python).
- To compare two conditions, compare the distributions across seeds, and not one simulation of each.
- Keep the seeds used: the rule of ReMoto is the seed of the scenario plus 0, 1, 2...

## The integration step

The default step, 0.05 ms, is that of the original ReMoto. Before trusting a new measure (above all with
fast models, such as the node of Ranvier, or with measures sensitive to the time of the spikes), check that
it does not change with a smaller step. The command line does this by itself:

```
remoto converge my-scenario.json --window-ms 1000:5000
```

The command runs the scenario with its own step, with half of it and with a quarter, and compares, for each
nucleus, the mean force, the number of spikes and the time of the first spike in the window. Before that,
it measures the variation between seeds at the original step, to separate the effect of the step from the
effect of the draw, and at the end it says whether the result is stable within the tolerance (chapter *The
command line and Python, step by step*).

## What to keep

For each result that matters:

- the **scenario** file (`.json`), or the `.zip` of the simulation, which contains it;
- the **engine version** and the **seeds**;
- the **command** or the **script** that made the simulations and the measures, with the time windows;
- if there is room, the results themselves (the `.zip` of each simulation, or the `sweep.csv`).

The `.zip` of a simulation has the three things inside, and can be reopened in the browser of any ReMoto
server with the *Import…* of *My simulations*.

## What to report in a paper

1. **The program and the engine version:** "ReMoto, engine `remoto-legacy-…`", with the DOI of the program.
2. **The scenario:** the public scenario you started from (by its code and its id, as in *B1,
   legacy-h-reflex-m-wave*) and **each change** made to it, with the name of the field and the values.
   Better still: the `.json` file as supplementary material.
3. **The simulated duration and the integration step.**
4. **The seeds:** how many and which.
5. **The measures:** the output, the function and the time window of each one (`mean(forca-SOL)` from 1 to
   5 s), and the processing of the signal (the filter and the noise of the EMG; the filter and the
   detrending of the force).
6. **The statistics:** mean, standard deviation and n across the seeds; the test used.
7. **The papers of the models** the scenario uses (chapter *The models*), besides the paper of the
   simulator.

How to cite the program and the paper of the simulator is in the first chapter. The chapter *Outside the
browser*, in the section *What to keep so that someone can redo it*, explains the SHA-256 of the scenario
and why the seed is enough.
