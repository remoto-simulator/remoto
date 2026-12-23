# Repetitions with several seeds

Almost every scenario draws something at random: the spike times of the descending axons, the synaptic
noise, which neurons connect to which. These draws come from a random number generator started by the
**seed** of the scenario. With the same seed, the result is identical; with another one, it is another
sample of the same experiment, like another subject or another trial in a laboratory.

Hence the rule: **a simulation is a sample, and a number taken from a single one has no error bar.** To
state that condition A gives more force than condition B, you have to run each one with several seeds and
compare the means with their confidence intervals. The **batch of repetitions** does this without leaving
the browser.

## How to open a batch

There are two ways, and both lead to the same place:

- **On the results screen**, the button **Several seeds** asks how many simulations to run and runs the
  same configuration of that simulation with the following seeds.
- **In the editor**, beside *Run this scenario*, the field **Repetitions** says how many times to run. With
  more than one, the button opens the page of the batch instead of a simulation.

Repetition *i* (from 0 to N − 1) uses the seed of the scenario plus *i*: with seed 1 and five repetitions,
the seeds are 1, 2, 3, 4 and 5. The first repetition is therefore the simulation the scenario would give on
its own. A batch has at most 20 simulations, and they enter the queue like any others. For
larger batches, or to repeat each value of a parameter with several seeds, use `remoto sweep --seeds`
on the command line, which follows the same rule and does the same computations.

## The page of the batch

<figure>
<img src="../img/lote-en.jpg" alt="The page of a batch of five repetitions">
<figcaption><b>Figure 3.</b> The top of the page of a batch of five repetitions of the H-reflex scenario: the
identification of the batch and the summary of each measure across the seeds.</figcaption>
</figure>

The page refreshes by itself while the simulations run, and the summary includes the ones that have
finished. It has four parts.

**The header** identifies the batch: its code, the scenario, the seeds used and the engine version.

**The summary** has one line per measure:

| Column | Meaning |
|---|---|
| **Measure** and **What it is** | The measure as it was written, and the output it refers to |
| **Unit** | The unit of the measure (N, N·m, mV, Hz, spikes...) |
| **n** | How many finished simulations entered the computation |
| **Mean** | The mean across the simulations |
| **Standard deviation** | Across the simulations, with n − 1 in the denominator |
| **Standard error** | The standard deviation divided by √n |
| **95% CI of the mean** | The 95% confidence interval of the mean, by Student's t distribution |

Each simulation counts as an independent sample. *Summary (CSV)* and *Values of each run (CSV)*
download the two tables.

**The measures** are a text field, one per line, which you can change; **Compute** redoes the summary.
Nothing needs to run again: the measures are computed on the results that are already stored.

**The runs of the batch** appear one per line, with the seed, the status and the value of each measure
in that simulation. **Open** leads to the results screen of that simulation.

The batch also gets an entry of its own at the top of *My simulations* (*Batch of N repetitions*), and each
of its simulations shows the button *See the batch*.

## Writing a measure

A measure is `function(output)` or `function(output, from, to)`, with the window in milliseconds. Without a
window, it covers the whole simulation.

- `mean(forca-SOL, 1000, 5000)` is the mean force of the soleus from 1 s to 5 s.
- `p2p(emg-SOL, 20, 50)` is the peak-to-peak amplitude of the EMG of the soleus from 20 to 50 ms: the H
  reflex.
- `count(disparos-SOL)` is the number of spikes of the motoneurons of the soleus in the whole simulation.

The **output** is the name of a result file: `forca-SOL`, `emg-MG`, `torque`, `articulacao-angulo`,
`disparos-SOL`, `disparos-SOL-Ia`... The page lists the ones those simulations have, under *Outputs
available in these runs*, and the chapter *The result files* has the complete catalog. These names are the
same as on the command line and, for that reason, do not change with the language.

The functions depend on the kind of output:

| Function | Applies to | What it computes |
|---|---|---|
| `mean` | series | The mean in the window |
| `sd` | series | The standard deviation in the window |
| `cv` | series | The coefficient of variation: standard deviation divided by the mean |
| `max`, `min` | series | The largest and the smallest value |
| `p2p` | series | Peak to peak: the largest minus the smallest |
| `latency` | series | From the stimulus to the start of an evoked response (M wave, H reflex), in ms |
| `duration` | series | From the start of the response to the end of its first phase, in ms |
| `amp` | series | From the baseline to the peak of the first phase of the response, in the unit of the series |
| `area` | series | The area of the first phase, from its start to its end, in that unit times ms |
| `count` | spikes | The number of spikes in the window, adding up all the units |
| `units` | spikes | How many units fired at least once |
| `rate` | spikes | The mean discharge rate, in Hz, unit by unit; the value is the **median** across the units |
| `isicv` | spikes | The CV of the interspike intervals, unit by unit; the median |
| `cv2` | spikes | The CV₂ of the intervals, unit by unit; the median |
| `rate_mean`, `rate_sd`, `isicv_mean`, `isicv_sd`, `cv2_mean`, `cv2_sd` | spikes | The mean and the standard deviation across the units, instead of the median |
| `coherence` | spikes, of one nucleus or two | The mean coherence, in a band of frequencies, between the spike trains of two groups of units: their common input, from 0 to 1 |

`rate`, `isicv` and `cv2` only count a unit with three intervals or more in the window, and take a fourth
argument, the longest interval that counts, in ms (above it, it is a pause): `cv2(disparos-SOL, 2000, 5000,
300)`. In a reflex scenario, where each motoneuron fires only once, these three have nothing to measure
(n = 0); use `count` or `units`.

`coherence(disparos-SOL, 1000, 11000, 1, 5, 12)` is the mean coherence from 1 to 5 Hz between two groups of 12
units, from 1 to 11 s. It needs the window, of 2 s or more, and the band in Hz; the number of units per group
is optional (half of those that fire, without it). `disparos-SOL+disparos-MG` takes one group from each
nucleus. It grows with the number of units per group: compare it with a recording at the same number.

`latency` and `duration` are the measures of the CMAP in the study of the ReMoto_AIDP scenarios (Cardoso de
Oliveira et al., 2022): the response begins when it leaves the baseline, the mean of the series before the
stimulus, by 5 % of its largest excursion in the window, and its first phase ends at the first crossing of
the baseline after that. They need the window of the response, and take a fourth argument, the instant of
the stimulus in ms (without it, the start of the window): with the pulse at 5 ms,
`latency(emg-bruto-SOL, 28, 50, 5)` is the latency of the H reflex. Use `emg-bruto-SOL`, without noise: the
noise of `emg-SOL` can cross the 5 % before the response. A response that began before the window, or a
first phase that does not come back inside it, gives an empty cell.

`amp` and `area` measure that first phase as the reports and the criteria of conduction block do: the
amplitude from the baseline to its peak, and the area between it and the baseline, in mV·ms on the EMG.
Both are sizes whatever the sign of the phase, which the electrodes decide; on the EMG of ReMoto the first
phase of the M wave and of the H reflex goes down, the negative phase of the clinical montage.

The page proposes initial measures according to the scenario: the mean force of the muscles, the torque,
and the rate or the count of spikes.

## Reading the summary

The example in the figure is the H-reflex scenario with seeds 1 to 5:

| Measure | n | Mean | Standard deviation | 95% CI of the mean |
|---|---|---|---|---|
| `mean(forca-SOL)` | 5 | 43.98 N | 2.18 | 41.27 to 46.68 |
| `mean(torque)` | 5 | −1.815 N·m | 0.090 | −1.926 to −1.703 |
| `count(disparos-SOL)` | 5 | 252.2 spikes | 41.8 | 200.3 to 304.1 |

The number of spikes goes from 203 to 312 across the five seeds. Someone looking only at seed 3 (203) and
seed 5 (312) would conclude that they are two different conditions, and it is the same scenario. That is
the size of the variation that any comparison between conditions has to overcome.

Three points of care when reading:

- **The sign of the torque.** At the ankle, negative is plantar flexion (soleus and gastrocnemii) and
  positive is dorsiflexion (tibialis anterior). A mean torque of −1.8 N·m is the triceps surae pushing the
  foot down.
- **The window.** In a contraction, measure on the plateau: `mean(forca-SOL, 2000, 5000)`, and not the
  whole simulation, which includes the rise of the force.
- **The confidence interval is of the mean.** It says where the true mean should be, and shrinks with more
  seeds; the standard deviation says how much one simulation differs from another, and does not shrink.

## Comparing two conditions

1. Run a batch with the reference condition (for example, the scenario as it is), with ten seeds.
2. Edit the scenario, change **one thing only**, and run another batch with the same ten seeds.
3. Use the same measures, with the same windows, in both batches.
4. Compare the means and the confidence intervals. If the intervals do not overlap, the difference is not
   the work of the seed. For a statistical test, download *Values of each run (CSV)* from both batches.

Using the same seeds in both conditions keeps the comparison honest, but **does not pair** the samples:
changing a parameter can change how many draws the simulation makes, and from then on the two sequences of
random numbers part ways. Treat the two conditions as independent samples.
