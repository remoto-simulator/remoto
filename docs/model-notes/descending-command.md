# The descending command and the common input to the motor units

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- With a constant command, small groups of units have a coherence near chance from 1 to 5 Hz, and
  those of people do not (sections 11 and 26).
- A slow modulation of the command brings that coherence to the values of people, and an oscillation
  brings that from 15 to 30 Hz. The force then fluctuates more than theirs: in the triceps surae, 2.4
  to 3.2 times as much from 1 to 5 Hz, at the coherence of people (sections 26.3 and 38).
- At 15 to 30% of its maximum, the force of A11 with a constant command is as steady as that of the
  steadiest person (section 46.4).
- With those commands the units fire more regularly than those of every person (section 38.6). A
  noise of each motoneuron of its own corrects that, but takes the coherence to
  chance (section 39); a weaker one gives a part of both (section 40). With three quarters of the slow input common to the three muscles,
  the triceps surae at 30% has all three inside the range of people in every seed, but not at 10 and
  50% (section 41).
- At half of the maximum the soleus fires at 13 spikes/s, people at 8. Its share of the command is a
  part of the cause (section 41.9).
- A `gKQ` that closes faster along the slow units brings the rates at recruitment inside people, and the
  maximal torque above them (section 41.11).
- The gamma order of the tract is inside the range of the pyramidal tract neurons of monkeys (section
  26.1).
- An axon holds at most 100 spikes/s; many scenarios are above it (section 26.4).

**What it changes for who uses the model**

- To study the common input, start from A28 (triceps surae) or A29 (tibialis anterior), with the
  two differences above.
- A42 is A28 with a noise of each motoneuron of its own and units as irregular as those of people, at
  30% only (section 41).
- The order of a gamma tract is in `legacy.settings.tractStd`, not in the column `STD`. With order 0
  the tract stays silent and the run reports success (section 4).
- No descending spike train of a person is open: the command is judged by what it leaves in the motor
  units and by recordings of animals (section 26).

## 4. The gamma process of the descending command

`NEURON_TYPE.DISTRIBUTION = 'Gm'` selects gamma intervals for the tract, and the **order** of the
process is a separate parameter. In the old database it was never stored: the `Gm` rows all have
`STD = 0`. ReMoto 4 does store it, in the `legacy.settings.tractStd` map, one entry per tract, which
the assembler applies on top of the table. The `STD` column stays 0 in the files because the writer
only emits the entry when the value differs from zero — **anyone looking for the order has to look
at the map, not at the column.**

**Order 0 leaves the tract silent, with no error at all.** The threshold is
`Draws.gamma(1/order, order)`, which multiplies `order` uniform draws and returns
`−(1/order)·log(product)`. With order 0 the loop does not run, the product stays 1, the logarithm is
0, and the result is `−Infinity · 0 = NaN`; since `yInt >= NaN` is always false, the tract records
the initial spike from `reset()` and never fires again. Measured: a tract of 400 fibres adds up to
exactly 400 spikes over a whole run, the pool stays silent, and the simulation completes and reports
success.

This is fidelity to the original, which does the same arithmetic with the same result, and it is the
state of the database configurations. The public scenarios escape it because the conversions
brought the order explicitly: every gamma tract that is on in them has one (counted on 2026-12-22).
`TractSpikeGeneratorTest` pins it so that it is not discovered by accident again.

**An order that is not a whole number is a gamma process of that order since engine `gam1`.** The
loop of `Draws.gamma` runs as many times as the whole part of the order, and until `gam1` that was
all: an order of 2.5 drew the product of two uniforms with the scale 1/2.5, a threshold of mean 0.8
instead of 1, so the tract fired 1.25 times as fast as declared with the variation of order 2, and
an order between 0 and 1 gave a threshold of exactly 0 and a spike **on every step**. Now the
fractional part adds a gamma draw of that order, drawn after the whole part, so a whole order draws
exactly what it drew before. Nobody would choose the old arithmetic, and the orders of the published
work are whole numbers, so this is a correction and not a modelling decision; the order to give
each force level still is one (below).

**A rate that goes negative gets the interval of a rate of zero since engine `rate1`.** With
`MOD_TYPE = 'rate'`, the rate of the tract is `1000 / MEAN` (the plateau, in Hz) plus the value of
the signal, and the interval is its reciprocal, held between 0.5 and 2000 ms. A plateau with an
oscillation on it is therefore a `MEAN` and a `sine` or `AM` signal, as in C4, C5, C8
and C1; a tract has one signal, so the plateau holds from the start of the run. The original took
the reciprocal also when the sum went below zero, a negative interval that the 0.5 ms floor turned
into 2 kHz: one fibre, a plateau of 20 Hz and a sine of 20 Hz with an amplitude of 40 Hz fired 681
times in 1 s, against 25 with an amplitude of 10 Hz. A rate within one step of zero already got
2000 ms, and a negative one now gets the same, so the correction makes no new choice. Whether a rate
of zero should silence the tract, instead of leaving each fibre at 0.5 Hz, is a question for the
authors. No public scenario reaches a negative rate.

**The order is not a constant of the model: it is a function of the force level.** In the group's
literature it runs from 7 at 10% of maximum voluntary contraction down to 2 at 80%, with 5 at 20%
and 4 between 30 and 50%; the MVC itself uses order 1, which is the exponential case, equivalent to
Poisson. The coefficient of variation of the intervals of a gamma process of order *k* is `1/√k`,
and that is why the order **falls** as the force rises. The generator delivers that CV, measured for
orders from 1 to 25.

## 11. The common input to the motor units: coherence between cumulative spike trains

**With as many units per group as an experiment decomposes, the coherence of ReMoto from 1 to 5 Hz
is near chance, and that of people is not.** The cumulative spike train of a group of units is the
count of their spikes in bins of 1 ms, and the coherence between those of two groups of one muscle
measures the input the groups share (`cumulative_coherence` of pyremoto, issue #95). The people are
the trains that Hug et al. (2021) published for their coherence within each muscle
(`datasets/hug2021jap.md`): the standing heel raise, 2 to 16 units per group. ReMoto is one run of
`legacy-force-variability`, seed 1, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, from 6 to 16 s, with
the spikes at the muscle (`disparos-<M>`) and, for each subject, the same number of units per group
as that subject. Both sides: two groups of half of the active units, 100 draws, windows of 1 s with a
Hann taper and no overlap; the people at the assumed 2048 Hz, in their first 10 s (the same 10
windows as the run) and over the whole plateau.

**The levels of this section are in % of the torque at 250 spikes/s**, 180.40 N·m, 0.52 of what the whole
pool gives (issue #200). Section 46.3, in [Muscle and torque](muscle-and-torque.md), gives the level they
really were at, and section 46.4 the comparison made again at the level of people.

| muscle | subjects | units per group, median (range) | people, 10 s: median (range) | people, whole plateau | ReMoto, 10 s: median (range) |
|---|---:|---|---|---|---|
| SOL | 10 | 3 (2–6) | 0.23 (0.09–0.42) | 0.22 | 0.13 (0.12–0.15) |
| GM | 17 | 7 (2–16) | 0.61 (0.18–0.80) | 0.64 | 0.15 (0.12–0.22) |
| GL | 11 | 4 (2–5) | 0.56 (0.29–0.74) | 0.58 | 0.13 (0.13–0.13) |

The mean coherence from 1 to 5 Hz. With 10 windows, independent groups give about 0.10, and one
estimate passes 0.28 by chance 5% of the time. In the beta band (15 to 30 Hz) and from 100 to
250 Hz, both stay near chance in 10 s (medians of 0.09 to 0.15 for the people, 0.10 to 0.11 for
ReMoto); over the whole plateau, with 20 to 85 windows, the medians of the people are 0.03 to 0.08
in beta and 0.02 from 100 to 250 Hz.

**The run and the people are not in the same condition.** The task differs (the heel raise against
an isometric plantarflexion driven by one tract of 400 gamma axons at 140 spikes/s, 46.8% of the
MVC of issue #25), and so does the rate: about 20 spikes/s in the run, about 10 in the
gastrocnemii and 8 in the soleus of the people, at the assumed rate of sampling. The levels of force
of that study (10, 30 and 50% MVC) are only in its raw files, 20 GB, not downloaded at first; the
comparison by level is at the end of this section. The comparison between muscles is below.

**With all the units, ReMoto is coherent at every frequency.** Two halves of 328 units of the soleus
in the same run give 0.88 from 1 to 5 Hz, but also more than 0.5 at 72% of the frequencies from 25
to 200 Hz, with a dip at 20 Hz, the rate of the units, down to 0.14 at 400 Hz. The measure is not
the cause: with one half shifted 3.3 s in time, the mean from 1 to 499 Hz is 0.10, the chance of 10
windows. And the coherence between the soleus and the medial gastrocnemius, 249 units from each,
is 0.85 from 1 to 5 Hz, almost that within the soleus, since one tract drives the three pools; the
abstract of Hug et al. (2021) concludes the opposite for the human triceps surae.

A hypothesis not tested: the only input the motoneurons of the run share is the spikes of the axons
of the tract that reach several of them, each axon an independent renewal process at a constant
rate. That input is weak for each unit and broad in frequency, so a few units barely show it and
hundreds show it everywhere; the drive of people has a strong common part below 5 Hz that the
command does not have. The test is item 3 of issue #95: give the tract a slow common modulation
(its rate series, or the trains of `tractSpikeTrains`) and see whether the coherence of a few units
reaches the measured values, and what it does to the variability of the force.

**The test (14/12): a slow common modulation of the command brings the coherence of a few units to
the values of people, but the torque then fluctuates two to six times as much as in the
experiment.** The same scenario, seed and 16 s, with the rate of `CM_ext` made `140·(1 + d·s(t))`
spikes/s: `s` is Gaussian noise low-pass filtered at 5 Hz (4th-order Butterworth, forward and
backward), with unit SD, drawn once with seed 95 and given as the rate series of the tract, one point
every 10 ms; `d` is the SD of the rate as a fraction of its mean. Nothing else changes. Measured from
6 to 16 s as above, the torque low-pass filtered at 25 Hz with its trend removed, in % of the MVC of
issue #25 (180.40 N·m); the coherence from 1 to 5 Hz with the median number of units per group of
the people (3 in SOL, 7 in GM, 4 in GL).

| d | mean torque (% MVC) | torque SD (% MVC) | SOL, 3 per group | GM, 7 | GL, 4 | between muscles, 4 from each | ISI CV (median) |
|---|---|---|---|---|---|---|---|
| 0 | 46.8 | 0.33 | 0.13 | 0.15 | 0.13 | 0.12–0.13 | 0.04 |
| 1% | 47.0 | 0.57 | 0.18 | 0.28 | 0.21 | 0.21–0.22 | 0.04–0.05 |
| 2% | 47.2 | 1.04 | 0.34 | 0.51 | 0.39 | 0.38–0.40 | 0.05 |
| 5% | 48.2 | 2.65 | 0.66 | 0.79 | 0.67 | 0.68–0.69 | 0.07 |
| 10% | 50.7 | 5.31 | 0.78 | 0.89 | 0.82 | 0.81–0.82 | 0.15 |
| people | | 0.46 (SD 0.18) | 0.23 | 0.61 | 0.56 | | 0.14–0.21 |

The people: the torque of Watanabe et al. (2013, Table 3) at the level whose mean torque is closest,
46.6% of the MVC (mean and SD across 11 subjects); the coherence and the ISI CV of Hug et al. (2021)
in the first 10 s of the heel raise (medians across subjects; the ISI CV is the median of the units
of each subject, then the median by muscle). The ISI CV of the model is the median of the units of
each muscle, 0.04 in all three without modulation.

- The coherence of a few units rises with `d` and crosses the human median between 1 and 2% in the
  soleus and between 2 and 5% in the gastrocnemii; the spectrum of the medial gastrocnemius gains a
  peak below 5 Hz like the human one. With all the units it goes from 0.51–0.88 without modulation
  to 0.87–0.98 at 2% and 0.96–0.99 at 5%.
- The torque SD rises faster: at 1% it is inside the experimental range, where the coherence of the
  gastrocnemii is less than half the human one; at 2 and 5%, where the coherence reaches the human
  values, it is 2.3 and 5.8 times the experimental mean. No depth matches both.
- Between muscles the coherence rises as much as within them, since the modulation reaches the three
  through the one tract.

So the test supports the hypothesis above in direction: the command lacks a slow common input, and
giving it one makes a few units as coherent as in people. It does not match both measurements with
one parameter, and the two references come from different tasks and subjects, each against one run,
with one seed and one realisation of `s`. Not tested as causes of the excess of torque: the
regularity of the units (ISI CV 0.04 against 0.14–0.21) and their rate (20 spikes/s against 8–10),
which change how much of the force noise is independent; a common input that reaches every axon and
every muscle alike, with no slow input of their own; the band and the shape of `s`. The form of the
common drive is a modelling decision. Each scenario of the test is the published one with
`CD_SIGNAL` set to `series` for `DT/CM_ext` and the points of `140·(1 + d·s(t))` in `tractSeries`;
the raw files of Hug et al., with the levels of force, were not yet downloaded (see the end of this
section).

**Between muscles, people are near chance where ReMoto equals its coherence within each muscle.**
Hug et al. (2021) published, for the coherence between muscles, the discharges of two muscles of a
subject over the same interval (`Inter_COH_*`, `datasets/hug2021jap.md`): the medial gastrocnemius
with the soleus in 11 subjects, with the lateral gastrocnemius in 13, the lateral gastrocnemius with
the soleus in 11. In each case every group had the same number of units, half those of the smaller
muscle, between the two muscles and within each, so that the two compare at one size; the first
10 s, 100 draws, 1 to 5 Hz, as above.

| pair | cases | units per group, median | people, between | people, within (each muscle) | ReMoto 0%, between / within | ReMoto 2% | ReMoto 5% |
|---|---:|---|---|---|---|---|---|
| GM–SOL | 11 | 2 | 0.15 (0.08–0.18) | 0.38 / 0.28 | 0.12 / 0.12 | 0.27 / 0.27–0.29 | 0.58 / 0.57–0.59 |
| GM–GL | 13 | 4 | 0.14 (0.07–0.46) | 0.45 / 0.53 | 0.12 / 0.13 | 0.39 / 0.39–0.41 | 0.68 / 0.67–0.69 |
| GL–SOL | 9 | 2 | 0.13 (0.07–0.22) | 0.42 / 0.23 | 0.11 / 0.12–0.13 | 0.27 / 0.27 | 0.57 / 0.56–0.59 |

The people: medians (range) across the cases; two subjects of GL–SOL have one unit of the lateral
gastrocnemius and are left out. ReMoto: the runs above, at the median number of units of the
people for the pair. In people the coherence between two muscles is below the coherence within both
of them in 32 of 33 cases. With all the units of the smaller muscle on each side (medians of 5, 8
and 3), the medians of the people are 0.13 to 0.15 in the first 10 s and 0.06 to 0.13 over the whole
recording (15 to 73 windows). In ReMoto the coherence between two muscles equals that within each
muscle at every depth, 0 to 10%, as one tract drives the three pools.

So the slow input of the people is largely specific to each muscle, which agrees with the title of
Hug et al. (2021), and a modulation common to the whole tract cannot reproduce it at any depth.

**One tract per muscle, each with a slow input of its own: chance between muscles, as in people,
and a fifth to a quarter less fluctuation of the torque.** In a copy of the scenario, `DT:CM_ext`
keeps only the soleus, and the two extensor tracts the scenario leaves inactive become copies of it
that reach one gastrocnemius each: in `NEURON_TYPE`, `RBE_ext` and `RBI_ext` take the values of
`CM_ext` (`Gm`, 400 axons, active) and `tractStd` 4; in `DESCENDING_COMMANDS`, its command (rate,
140 spikes/s, 0 to 16 s); in `CONDUCTANCE_TYPE`, the rows `TR <tract>-MN S/FR/FF` take the GMAX,
E, connectivity, delay and compartment of `TR CM_ext-MN` for the one muscle of the tract (soleus
for `CM_ext`, MG for `RBE_ext`, LG for `RBI_ext`) and are switched off for the other two, and every
`TR <tract>-IN` row of the three tracts is off. Each motoneuron receives the same input as before,
and no axon reaches two muscles; the names are only labels. Each tract was then given the rate
series of the sense test, `140·(1 + d·s_m(t))`, with `s_m` drawn as above with seed 95 (soleus),
96 (MG) and 97 (LG); over 6 to 16 s their correlations are −0.04 to 0.08. A control gave the three
tracts the same `s` (seed 95). Seed 1, 16 s, the engine above, the same measures (people's group
sizes; between muscles, the matched size):

| command | depth | torque mean / SD (% MVC) | within SOL / GM / GL | between GM–SOL / GM–GL / GL–SOL (mean within the two) |
|---|---|---|---|---|
| one tract | 0 | 46.8 / 0.33 | 0.13 / 0.15 / 0.13 | 0.12 (0.12) / 0.12 (0.13) / 0.11 (0.12) |
| one tract, common signal | 2% | 47.2 / 1.04 | 0.34 / 0.51 / 0.39 | 0.27 (0.28) / 0.39 (0.40) / 0.27 (0.27) |
| one tract, common signal | 5% | 48.2 / 2.65 | 0.66 / 0.79 / 0.67 | 0.58 (0.58) / 0.68 (0.68) / 0.57 (0.57) |
| one per muscle | 0 | 47.6 / 0.34 | 0.11 / 0.12 / 0.11 | 0.10 (0.11) / 0.10 (0.11) / 0.09 (0.11) |
| one per muscle, own signal | 2% | 47.8 / 0.83 | 0.35 / 0.51 / 0.37 | 0.13 (0.30) / 0.09 (0.39) / 0.12 (0.28) |
| one per muscle, own signal | 5% | 48.7 / 1.92 | 0.65 / 0.76 / 0.72 | 0.13 (0.57) / 0.06 (0.69) / 0.12 (0.60) |
| one per muscle, same signal | 5% | 48.8 / 2.61 | 0.64 / 0.77 / 0.70 | 0.51 (0.57) / 0.67 (0.70) / 0.54 (0.59) |

- The split alone removes the broadband coherence between muscles: with all the units of the
  smaller muscle it was 0.72 to 0.85 with one tract and is 0.07 to 0.12, so it came from the axons
  the three pools shared. The torque does not change. The coherence within each muscle with all its
  units is a little lower (0.82, 0.56 and 0.46 against 0.88, 0.68 and 0.51); a hypothesis, not
  tested: another realization of the random connections and trains, with one seed.
- With a signal of its own, the coherence within each muscle is as with the common signal at the
  same depth, and that between muscles stays near chance (0.06 to 0.13), below that within both
  muscles in all six cases: the pattern of the people.
- The torque fluctuates less, by a fifth at 2% and a quarter at 5%, but still 1.8 and 4.2 times the
  0.46% of the experiment. If the three muscles added to the torque in proportion to their maximum
  forces in the scenario (3586, 1306 and 606 N) and their fluctuations added as independent ones,
  the SD would fall to 0.70 of that with the common signal; the measured ratios are 0.80 and 0.72.
  This is an order-of-magnitude reckoning, not a measure of the moment arms.
- With the same signal in the three tracts the result is that of one tract (SD 2.61% against
  2.65%; between equal to within), so the smaller fluctuation comes from the independence of the
  signals, not from the split.

No depth matches the coherence and the torque together in this form either: at 2% the torque
fluctuates 1.8 times as in the experiment, the coherence of the soleus is above the people's median
and that of the gastrocnemii below. The regularity of the units (ISI CV 0.05 at 2%, against 0.14 to
0.21) and their rate (20 against 8 to 10 spikes/s) remain hypotheses, not tested. The numbers above
are seed 1; a fraction shared by the three muscles was not tested.

**Four seeds of the five main conditions: the spread does not change the conclusions.** One tract at
0, 2 and 5% and one tract per muscle with a signal of its own at 2 and 5% were run again with seeds
2, 3 and 4. With seed k the slow signals were drawn with the seeds above plus 10(k−1) (95 + 10(k−1)
for the common signal and the soleus, 96 + 10(k−1) for the MG, 97 + 10(k−1) for the LG), so each
seed is another subject and trial (Section 12) and another realization of the signals; over 6 to
16 s the correlations between the three independent signals are −0.17 to 0.20 across the four
seeds. Same engine, duration and measures; mean across the four seeds, with the range of the torque
SD:

| command | depth | torque SD (% MVC) | within SOL / GM / GL | between GM–SOL / GM–GL / GL–SOL (mean within the two) |
|---|---|---|---|---|
| one tract | 0 | 0.35 (0.27–0.47) | 0.12 / 0.15 / 0.13 | 0.11 (0.11) / 0.12 (0.13) / 0.11 (0.11) |
| one tract, common signal | 2% | 0.99 (0.92–1.04) | 0.34 / 0.52 / 0.38 | 0.28 (0.29) / 0.40 (0.40) / 0.27 (0.28) |
| one tract, common signal | 5% | 2.44 (2.32–2.65) | 0.67 / 0.80 / 0.70 | 0.60 (0.60) / 0.71 (0.70) / 0.59 (0.60) |
| one per muscle, own signal | 2% | 0.76 (0.61–0.83) | 0.36 / 0.54 / 0.41 | 0.10 (0.31) / 0.10 (0.43) / 0.10 (0.29) |
| one per muscle, own signal | 5% | 1.79 (1.57–1.97) | 0.67 / 0.79 / 0.71 | 0.10 (0.60) / 0.09 (0.71) / 0.09 (0.61) |

- Across the seeds, the SD of each coherence at the people's group sizes is at most 0.06, and that
  of the torque SD at most 0.18% of the MVC; the mean torque of the 20 runs is 45.9 to 49.0% of the
  MVC.
- As published, the coherence at the people's sizes is 0.11 to 0.17 in every run, near chance. At
  2% the soleus is above the people's median and the gastrocnemii below it, and at 5% all three are
  above, in every seed and in both forms.
- With a signal of its own, the coherence between muscles is 0.06 to 0.13 in every run and below
  both within values in all 24 cases of a pair, a depth and a seed. With one tract it is below both
  in 13 of 36 cases (people: 32 of 33).
- The torque with a signal of its own is lower than with the common one in every seed, with no
  overlap between the two forms: the ratio of the means is 0.77 at 2% and 0.73 at 5% (the reckoning
  above gives 0.70). Its mean is 1.7 and 3.9 times the 0.46% of the experiment; at 2% the seed with
  the lowest torque, 0.61%, falls within the spread of the subjects (SD 0.18).
- With all the units, the coherence within each muscle as published is 0.81 to 0.88, 0.61 to 0.71
  and 0.42 to 0.57 across the seeds, with 327 to 332, 119 to 124 and 52 or 53 units per group. The
  split without modulation (one run) gave 0.82, 0.56 and 0.46: inside that range for the soleus and
  the lateral gastrocnemius, below it for the medial one.
- The units stay regular and fast in every run: median ISI CV 0.04 without modulation, 0.05 at 2%
  and 0.07 at 5%, at 19 to 20 spikes/s.

The conditions at 1 and 10%, the split without modulation and the control with the same signal are
one run each (seed 1).

**By level of isometric force: in the same people and task, the force of ReMoto without a slow input
fluctuates as the people's at 10 and 30% MVC, and the coherence of a few units stays at chance where
the people's does not.** The raw files of Hug et al. (2021) (`datasets/hug2021jap.md`) hold the
discharges of the soleus and the two gastrocnemii in isometric plantar flexions at 10, 30 and 50% MVC,
three contractions per file, 17 subjects, with the force of the three muscles in one signal, not
calibrated. `fsamp` is 2048 Hz in every file, the rate assumed above. The people, per contraction:
the 10 s centred on the plateau (the force low-passed at 1 Hz above rest plus half its height for
10 s or more, rest being the median of the force and the height its 99th percentile minus rest); the
units that discharge in each of those ten seconds, half in each group; the force low-passed at 25 Hz
and detrended (`steady`), its SD in % MVC taking the mean of the window above rest as the level of
the file; each subject the mean of its contractions, then the median over subjects. ReMoto:
`legacy-force-variability` without modulation and with the gamma command of Watanabe et al.
(2013) for the level (`COMMANDS_2013` of `python/examples/force_variability.py`: 95 spikes/s of
order 7 at 10%, 125 and 155 spikes/s of order 4 at 30 and 50%), seeds 1 to 4, from 6 to 16 s, with
the median number of units per group of the people and with all the units; the mean of the four
seeds. The coherence as above, from 1 to 5 Hz.

| level | torque of ReMoto (% MVC) | force SD, people [Q1, Q3] / torque SD, ReMoto (range) | SOL: people (units per group) / ReMoto at that size / ReMoto, all units | GM | GL | rate (spikes/s): people SOL / GM / GL; ReMoto | ISI CV: people; ReMoto |
|---|---|---|---|---|---|---|---|
| 10% | 13.6 | 0.15 [0.14, 0.17] / 0.16 (0.14–0.19) | 0.38 (3) / 0.11 / 0.72 | 0.65 (8) / 0.15 / 0.53 | 0.46 (1), one subject / 0.10 / 0.32 | 7.0 / 8.4 / 7.7; 14.3 | 0.10–0.18; 0.06 |
| 30% | 35.3 | 0.37 [0.30, 0.42] / 0.31 (0.25–0.43) | 0.31 (2) / 0.11 / 0.85 | 0.60 (7) / 0.16 / 0.68 | 0.29 (2) / 0.11 / 0.47 | 7.8 / 10.4 / 10.4; 18.2 | 0.11–0.16; 0.05 |
| 50% | 59.3 | 0.62 [0.48, 0.69] / 0.37 (0.30–0.42) | 0.33 (2) / 0.11 / 0.86 | 0.55 (4) / 0.13 / 0.69 | 0.36 (1) / 0.10 / 0.46 | 8.0 / 13.0 / 11.6; 21.3 | 0.12–0.18; 0.04 |

The SDs in % MVC. The people with a coherence: 12, 13 and 10 subjects in the soleus, 16, 17 and 16
in the medial gastrocnemius, 1, 11 and 8 in the lateral one; with a force SD, 17, 17 and 16. The
quartiles are those of NumPy (linear interpolation), as those of the coherence; until issue #142 the
force SD had those of the rule (n + 1)p, [0.13, 0.17], [0.30, 0.43] and [0.48, 0.70], computed outside
the script of the measures. The medians, and what the comparison finds, do not change. The people of
this section are measured from the public files by `python/examples/triceps_coherence.py people`,
with the reader of `pyremoto.datasets`.

- **The fluctuation of the force.** At 10 and 30% the torque SD of ReMoto, with no slow input, is
  inside the spread of the people in the same task; at 50% it is 0.37 against 0.62, below three
  quarters of the subjects, though the run is at 59% MVC. The command of 2013 gives more torque than
  the level at all three (13.6, 35.3 and 59.3% MVC). The SD of the people rests on their plateau
  being at the level named, since their force is not calibrated.
- **The coherence of a few units.** In the people it is 0.29 to 0.65 at every level, well above the
  0.10 of independent groups; in ReMoto, at the same group sizes, 0.10 to 0.16 at every level, and
  each seed is within 0.04 of the mean. With all its units ReMoto is coherent (0.32 to 0.86), as at
  40%.
- **Between muscles**, with half the units of the smaller muscle in each group (medians of 1 to 3),
  the people are at 0.14 to 0.21 (0.12 in the two pairs of one subject at
  10%), and below the coherence within both muscles in 27 of 29
  contractions at 10%, 64 of 79 at 30% and 58 of 68 at 50%. At those sizes ReMoto is at chance both
  between and within (0.10 to 0.12).
- **The units of ReMoto fire faster and more regularly** at every level: 14, 18 and 21 spikes/s with
  a median ISI CV of 0.06 to 0.04, against 7 to 13 spikes/s and 0.10 to 0.18.

So the paradox of the test above holds within one set of people and one task: at 10 and 30% the
force of ReMoto already fluctuates as much as the people's without a slow input, and the people's
coherence at small group sizes is 2.6 to 4.5 times that of ReMoto, while at 40% the depths of a
common slow input that reached the people's coherence, 2 and 5%, made the torque SD 2.2 and 5.3
times the 0.46% MVC of Watanabe et al. (2013) (means of four seeds).

**With a slow input of each muscle's own at these levels, the depth at which the coherence of a few
units comes near the people's makes the force fluctuate more than theirs at every level.** The
scenarios of the table above, each split into one tract per muscle as in the test of the 40%
scenario (`RBE_ext` and `RBI_ext` copies of `CM_ext`, with the rate and the order of the level, one
muscle each), and each tract given the rate series `rate·(1 + d·s_m(t))` of that test, `s_m` drawn
with seed 95 (soleus), 96 (MG) and 97 (LG) plus 10·(k − 1) for seed k; d of 2 and 5%; seeds 1 to 4,
from 6 to 16 s; the same measures, the mean of the four seeds (range over the seeds in parentheses).
The people as in the table above.

| level | force SD, people [Q1, Q3] | torque SD, ReMoto: no slow input / own input, 2% / 5% | SOL: people / ReMoto, 2% / 5% | GM | GL | between muscles: people / ReMoto, 2% / 5% |
|---|---|---|---|---|---|---|
| 10% | 0.15 [0.14, 0.17] | 0.16 / 0.39 (0.32–0.50) / 0.92 (0.71–1.07) | 0.38 / 0.29 / 0.61 | 0.65 / 0.54 / 0.79 | 0.46, one subject / 0.19 / 0.44 | 0.12–0.21 / 0.10 / 0.09–0.11 |
| 30% | 0.37 [0.30, 0.42] | 0.31 / 0.62 (0.59–0.66) / 1.49 (1.35–1.66) | 0.31 / 0.26 / 0.58 | 0.60 / 0.49 / 0.80 | 0.29 / 0.29 / 0.56 | 0.15–0.20 / 0.09–0.10 / 0.09 |
| 50% | 0.62 [0.48, 0.69] | 0.37 / 0.86 (0.80–1.03) / 1.90 (1.72–2.16) | 0.33 / 0.32 / 0.65 | 0.55 / 0.45 / 0.76 | 0.36 / 0.24 / 0.56 | 0.14–0.21 / 0.09–0.10 / 0.09 |

The SDs in % MVC; the coherence from 1 to 5 Hz at the people's group sizes; between muscles, the
range over the three pairs (at 10%, two of them of one subject, 0.12).

- **The force.** At 2% the torque SD is 2.6, 1.7 and 1.4 times the people's median at 10, 30 and
  50%, above their third quartile in every seed at every level, and above every subject at 10%
  (the largest, 0.20; at 30 and 50%, 1.00 and 1.53). The runs are above the level named (14.2,
  35.6 and 59.9% MVC): as a fraction of the mean torque, against the people's SD over the level
  named, the ratios at 2% are 1.8, 1.4 and 1.2. At 5%, 3.1 to 6.1 times the people's median, above every
  subject.
- **The coherence of a few units.** At 2% it is below the people's median in every muscle and level;
  it is inside their interquartile range in 5 of the 8 muscles and levels with more than one
  subject, and up to 0.02 below its first quartile in the other three. At 5% it is above their third
  quartile in all 8. Each seed is within 0.07 of the mean.
- **Between muscles** the inputs of each muscle's own leave ReMoto at chance (0.09 to 0.11), below
  the coherence within both muscles in every seed and pair (36 of 36 at each depth). The people are
  at 0.14 to 0.21 in the pairs of more than one subject, above the 0.10 of independent trains.
- **The units** keep their rates (about 14, 18 and 21 spikes/s at both depths); the median ISI CV is
  0.04 to 0.07 at 2% and 0.06 to 0.13 at 5%, against 0.10 to 0.18 in people.

So at 10, 30 and 50% MVC, in one set of people and one task, a slow input of each muscle's own does
not give ReMoto the people's coherence of a few units and their fluctuation of the force together.
Both rise with the depth (0, 2 and 5%), and at 2%, with the coherence still below the people's
medians, the torque SD is already above the people's third quartile at every level. The excess is
largest at 10% and smallest at 50%, where the force without a slow input was below the people's.
Not tested: depths between 0 and 2%, an input shared in part between the muscles, and whether slower
and less regular units, as in people, let a slow input raise the coherence of a few units without
raising the fluctuation of the force.

### 11.1 The noise of the motoneurons and of the Renshaw cells: one generator per neuron (issue #168)

**Until engine `nsw1`, the synaptic noise joined motoneurons of different muscles, and Renshaw cells
of the two sides.** The engine makes one noise generator of each type that is on for each
motoneuron (`excitatory_MN`, `inhibitory_MN`) and for each Renshaw cell (its spontaneous firing,
`excitatory_RC`, `inhibitory_RC`), but it wired the motoneuron at place m of a pool to the
generator at place m among the generators of every pool, and a Renshaw cell to every generator
with its index. In the triceps surae the list begins with the 900 generators of the soleus: the
600 motoneurons of the MG and the 260 of the LG each took one of them, which still reached its own
unit of the soleus, and the 860 generators made for them reached no one. A Renshaw cell of the
extensors had its own spontaneous firing and that of the cell with its index among the flexors,
and the other way round. With both noises of the motoneurons on, each motoneuron took one generator
only, made for another. In the Fortran of the model each pool has its own noise units and unit i
reaches unit i of its own pool (`SynapsesFactory.f90` of projectFR and of ReMoto_AIDP), and the
noise goes only to interneurons. The engine now gives each generator to the neuron of its own
nucleus with its index; no draw moves, and with one nucleus and one noise nothing changes
(`NoiseWiringTest`). Of the public scenarios, C4, C5 and A9 have the excitatory noise
on the three nuclei of the triceps surae, and `legacy-full-model` the Renshaw cells of both sides;
C8 and C1 have the noise on the soleus alone. No other public scenario has a noise on
more than one nucleus, so the coherence of this section, measured in `legacy-force-variability`
and its calibrated clones, and the rows of the validity matrix do not change.

Seeds 1 to 3, step 0.05 ms, the engine before (that of `187ff33e`) and `nsw1`, on Windows with 12
processors. For each pair of muscles, the spikes of the pairs of units that shared a generator
before (the unit at place m of one pool and that at place m of the other) within ±1 ms of each
other, over those expected by chance, against pairs of neighbours (place m and m + 1); only the
pairs where both units fire:

| scenario, window | muscles | active pairs | shared, before | shared, `nsw1` | neighbours, before | neighbours, `nsw1` |
|---|---|---:|---:|---:|---:|---:|
| `legacy-isometric-contraction-noise`, 1 to 8 s | SOL–MG | 109–113 | 3.6–3.9 | 1.1–1.4 | 1.1–1.4 | 1.2–1.3 |
| | SOL–LG | 17–23 | 4.0–4.5 | 0.8–1.7 | 0.8–2.2 | 0.9–1.7 |
| | MG–LG | 67–73 | 5.5–6.3 | 1.1–1.4 | 1.1–1.5 | 1.2–1.3 |
| `legacy-identification-triceps-20-hz`, 2 to 15 s | SOL–MG | 142–150 | 3.1 | 1.8–1.9 | 1.8 | 1.8 |
| | SOL–LG | 160–162 | 1.4–1.5 | 1.3 | 1.3 | 1.3–1.4 |
| | MG–LG | 127–129 | 1.0–1.1 | 0.9 | 0.8–0.9 | 0.9 |

- **The soleus is the same** in every seed of both scenarios, to the last spike: its wiring did
  not change, and nothing of the MG and of the LG reaches it there.
- **The shared generator synchronised the pairs** 3.6 to 6.3 times above chance in A9,
  and now they are where the neighbours are. In C4 the excess was smaller: 3.1 between SOL
  and MG, and 1.0 to 1.1 between MG and LG against 0.8 to 0.9 for neighbours. A hypothesis, not
  tested: there the descending command drives the units harder (the soleus at 18.6 spikes/s and the
  LG at 21.5 to 21.7, against 9.7 to 9.9 and 7.3 to 7.8 in A9), so one generator weighs
  less in when they fire.
- **The coherence between the cumulative spike trains of two muscles** (all the active units of
  the smaller, 50 draws, windows of 1 s) moves by −0.15 to +0.09 in a seed in the bands from 1 to
  200 Hz in A9, where one estimate of its 7 windows exceeds 0.39 by chance with
  probability 0.05, and by −0.08 to +0.07 in C4 (13 windows, 0.22), where it stays at
  0.995 to 0.999 at 20 Hz. A hypothesis, not tested: a generator joined one pair of units, while
  the command joins them all.
- **The forces.** In a seed the active units of the MG and of the LG move by at most 4, their mean
  rates by at most 0.43 spikes/s and the mean torque by at most 0.04 N·m; the amplitude of the torque
  at 20 Hz in C4 stays at 0.32 N·m.
- **The Renshaw cells of `legacy-full-model`**, with a spontaneous firing of 7 Hz each, fired at 157
  to 159 spikes/s from 0.2 to 1 s, and now at 80 to 83. With less recurrent inhibition, after the
  pulse at 1 s, 94 to 241 units of the soleus fire against 54 to 62, and its mean force from 1 to
  2 s goes from 68 to 71 N to 74 to 102 N. *Added on 2026-12-29:* both engines are from before `sqo2`, which changes
  this scenario too (section 21.5), and the comparison was not made again.

Not measured: the inhibitory noise of the motoneurons and the noises `excitatory_RC` and
`inhibitory_RC` of the Renshaw cells, which no public scenario turns on; `NoiseWiringTest` checks
their wiring.

## 26. The descending command as a latent input: corticomuscular coherence and the intervals of pyramidal tract neurons

**What is compared (issue #101).** No descending spike train of a person is open, so the command of
ReMoto can be judged only by what it leaves in the motor units and by recordings of animals. Two
open datasets: the intervals of the pyramidal tract neurons (PTNs) of the motor cortex of two
monkeys (Turner, Pasquereau and DeLong, DANDI:001636, CC BY 4.0, `datasets/turner2026.md`), against
the gamma order of the axons of a tract (26.1); and the EEG with the HD-EMG of the tibialis anterior
(TA) of seven people at 15 to 30% MVC (Zicher et al., DKUM 96397, CC BY 4.0,
`datasets/zicher2025.md`), from which three measures of the input that the motoneurons share come:
the coherence between the EEG and the cumulative spike train (CST) of the decomposed units in the
beta band, the coherence between the CSTs of two groups of units (section 11) and the CV of the
force (26.2). ReMoto runs A11 with an oscillation in the beta band and a slow common modulation
added to its command, at three gamma orders of the tract, against the same three measures (26.3). No
file of either dataset is in this repository. On the way, the work found that the engine reads the
mean interval of a tract (`MEAN`) as a whole number of ms (26.3); the guide of the scenario format
now says so, with the sum of a plateau and an oscillation and the one signal of a tract.

**To replicate it:** `python/examples/pyramidal_tract_isi.py --dandi DIR --lindi DIR --out FOLDER`
(about a minute); `python/examples/corticomuscular_coherence.py people --out FOLDER --zicher DIR`
(the decomposition of the 56 contractions, about 40 min), `run --out FOLDER` and `run --out FOLDER
--command 0.01,0.025,4` (the 46 runs, about 3 min each, one at a time on a desktop of 12 threads)
and `report --out FOLDER`. Engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`, step 0.05 ms, on
an AMD Ryzen 5 7500X3D with Windows 11 and Java 25.0.5; the `fat1` that came after it leaves A11 the
same, bit for bit, since A11 has no `muscleFatigue`.

### 26.1 The intervals of the pyramidal tract neurons

The units of DANDI:001636 whose `neuron_projection_type` starts with `pyramidal_tract` (164 in the
439 files: 159 PTNs, 3 also corticostriatal, one also thalamic and one also subthalamic). In each
trial, the window runs from 0.25 s after the last instant, between the appearance of the centre
target and the go signal (the appearance of the lateral target), at which the joint moved faster
than 10°/s (0.25 s after the appearance, if it did not move) to the go signal, and counts if it
lasts at least 1 s; a trial with a torque perturbation in the window is left out. Only the intervals
inside a window count. The rate is the number of spikes over the time of the windows; the CV is that
of the intervals, the LV that of Shinomoto et al. (2003); the order of a gamma process with the same
CV is 1/CV², with the same LV (3/LV − 1)/2. A PTN counts with at least 100 intervals: 160 of the
164, with a median of 25.5 windows and 55 s of hold (14 to 185 s). Median [interquartile range;
range] across the PTNs:

| monkey (joint) | MPTP | PTNs measured / recorded | rate (spikes/s) | CV | order from the CV | LV | order from the LV |
|---|---|---|---|---|---|---|---|
| Leu (wrist) | before | 20 / 20 | 18.5 [14.7–22.5; 2.0–36.9] | 0.98 [0.76–1.13; 0.61–1.48] | 1.0 [0.8–1.8; 0.5–2.7] | 0.35 [0.20–0.46; 0.13–1.12] | 3.8 [2.8–7.2; 0.8–10.9] |
| Venus (elbow) | before | 77 / 77 | 17.6 [13.2–23.5; 2.6–43.5] | 0.80 [0.65–1.04; 0.32–2.39] | 1.6 [0.9–2.4; 0.2–9.8] | 0.28 [0.18–0.39; 0.08–0.90] | 4.8 [3.4–7.8; 1.2–18.9] |
| both | before | 97 / 97 | 18.0 [13.2–23.5; 2.0–43.5] | 0.83 [0.66–1.06; 0.32–2.39] | 1.5 [0.9–2.3; 0.2–9.8] | 0.30 [0.19–0.39; 0.08–1.12] | 4.5 [3.3–7.6; 0.8–18.9] |
| Leu (wrist) | after | 9 / 10 | 11.9 [10.0–17.2; 2.1–25.8] | 0.98 [0.72–1.24; 0.68–2.06] | 1.0 [0.6–1.9; 0.2–2.2] | 0.41 [0.30–0.46; 0.17–0.67] | 3.2 [2.8–4.4; 1.7–8.5] |
| Venus (elbow) | after | 54 / 57 | 12.6 [7.0–18.1; 1.4–44.4] | 0.99 [0.67–1.20; 0.33–1.92] | 1.0 [0.7–2.3; 0.3–9.1] | 0.36 [0.23–0.46; 0.09–0.76] | 3.7 [2.7–5.9; 1.5–15.9] |
| both | after | 63 / 67 | 12.6 [7.1–18.0; 1.4–44.4] | 0.98 [0.69–1.21; 0.33–2.06] | 1.0 [0.7–2.1; 0.2–9.1] | 0.37 [0.24–0.46; 0.09–0.76] | 3.6 [2.8–5.8; 1.5–15.9] |

- **The order of the tract is inside the range of the PTNs, by the LV.** Before MPTP, the order from
  the LV is 4.5 [3.3–7.6] across 97 PTNs (3.8 in Leu, 4.8 in Venus); the tract `CM_flex` of A11 has
  order 4. The order from the CV is lower, 1.5 [0.9–2.3]. In a train of constant rate the two give
  the same order; the LV is insensitive to slow changes of rate and the CV is not (Shinomoto et al.,
  2003), and the window joins holds of several trials. That the difference here comes from the rate
  changing between and within the holds is that property read into these numbers, not tested. A
  tract of ReMoto has a constant rate in each axon, the case in which both give it.
- **The rate is not that of the tract.** The PTNs fire at 18 spikes/s during the hold (13 to 24 in
  the middle half); an axon of the tract of A11 fires at 122 to 193 spikes/s for 10 to 50% MVC
  (section 23). Matching the order does not match the rate, and how many neurons an axon of a tract
  stands for is a choice of the model, not checked here. Section 26.4 sets the limit of that rate.
- **After MPTP** the rate falls to 12.6 spikes/s and the order from the LV to 3.6, in 63 PTNs.
- **The condition.** Two monkeys, the arm (the wrist of Leu, the elbow of Venus), the hold before a
  movement, with no load that the files give (the torque of Leu is NaN in every file before MPTP):
  not the leg, not a person, not a steady contraction. The search of issue #101 found open pyramidal
  tract neurons only of the arm or the face: that those of the leg fire with the same statistics is
  a hypothesis that no open dataset decides. The issue asked for the periods of sustained torque;
  the task has none, and the hold in the centre target is the steady part of a trial.

### 26.2 The people: coherence with the EEG, between groups of units, and the force

- **The people.** Seven men, the right TA, sitting with the knee at 75° and the foot at 30° of
  plantar flexion, two series of trapezoids at 15, 20, 25 and 30% MVC (10 s up, 60 s held, 10 s
  down), tracking the target on a screen: 56 contractions. Four grids of 64 electrodes (256 channels
  at 2048 Hz) and 31 EEG channels at 1 kHz, joined by a common trigger.
- **The plateau.** From the protocol: the force, low-pass filtered at 1 Hz, crosses half of the way
  from rest (the median of the first 5 s) to its 95th percentile in the middle of each ramp of 10 s,
  so the hold runs from 5 s after the first crossing to 5 s before the last; 2 s more are left out
  at each end (about 55 s).
- **The decomposition** (the dataset has none; after Negro et al., 2016). The channels whose SD is
  below 0.3 or above 3 times the median are left out (1 to 13 of the 256 per contraction), the rest
  band-passed from 20 to 500 Hz (order 2, zero phase), extended with delays to 1000 rows and
  whitened (the eigenvalues above the mean of the lower half). Over the middle 20 s of the plateau,
  from up to 200 starting points drawn among the samples of high activity: FastICA (the contrast
  x³/3, kept orthogonal to every vector already found), then the mean of the whitened data at the
  spikes, while the silhouette (SIL) rises. A spike is a peak of y·|y| at least 10 ms after the
  last, in the upper of two k-means clusters of the peaks; a unit counts with a SIL (squared
  distances) of at least 0.9, 4 to 35 spikes/s and a CoV of the intervals below 0.4. Each vector is
  then applied to the whole plateau and the spikes found again there by the same rules; two units
  with more than 30% of their spikes within 0.5 ms of each other, at some lag up to 10 ms, are one,
  and the one of higher SIL stays. The decomposition was not checked against another decomposition
  of these files (there is none open), nor against intramuscular recordings.
- **The EEG.** The Laplacian of Cz (Cz less the mean of FC1, FC2, CP1 and CP2), put on the clock of
  the EMG by a straight line through the triggers that the two systems share (13 to 18 pulses a
  contraction in all but one, which has 6; the residual of the line is below 1.2 ms in every one).
  In two pairs of files, S3 at 20% and S4 at 30%, the EEG of the two contractions is swapped between
  the files: each EMG is paired with the EEG whose trigger matches (`datasets/zicher2025.md`). A
  window of 1 s whose RMS is above 3 times the median would be left out; none was.
- **The measures** (`corticomuscular_coherence.py`, the same code for ReMoto): the CV of the force
  less the rest, through `steady` (25 Hz, detrended), over the plateau; the median rate of the units
  and the median CoV of their intervals (those below 250 ms); the coherence between the CSTs of two
  groups of half of the units (`cumulative_coherence`: 100 draws, windows of 1 s with a Hann taper
  and no overlap), its mean from 1 to 5 Hz and from 15 to 30 Hz; and the coherence of the EEG with
  the CST of all the units in the same windows, its mean from 15 to 30 Hz, against the level that
  one estimate passes by chance 5% of the time, 1 − 0.05^(1/(L − 1)) for L windows (L is 54 to 57
  here, the level 0.053). A value of a person is the mean of the two contractions at the level; the
  table gives the median of the seven, the first and third quartiles and the range.
- **A control of the decomposition.** The coherence between the CSTs of the two groups from 100 to
  250 Hz, where motor units are not expected to be coherent and where duplicated or merged units
  would raise it, against its mean for independent groups, 1/L.

| level | units | units per group | rate (spikes/s) | CoV | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | EEG–CST coh. 15–30 Hz | contractions above the chance level |
|---|---|---|---|---|---|---|---|---|---|
| 15% | 26 [12–38] | 13 [6–18] | 10.8 [10.0–13.4] | 0.17 [0.15–0.21] | 1.71 [1.54–1.87; 1.14–4.58] | 0.61 [0.45–0.70; 0.36–0.81] | 0.28 [0.17–0.30; 0.08–0.48] | 0.049 [0.037–0.109; 0.029–0.219] | 7 of 14 |
| 20% | 26 [10–36] | 12 [5–18] | 11.2 [10.4–13.3] | 0.17 [0.13–0.22] | 1.36 [1.30–2.00; 1.16–2.57] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | 0.086 [0.024–0.153; 0.022–0.253] | 8 of 14 |
| 25% | 24 [13–40] | 12 [6–20] | 11.5 [10.9–13.8] | 0.19 [0.15–0.25] | 1.56 [1.47–2.03; 0.97–3.83] | 0.65 [0.54–0.71; 0.33–0.75] | 0.28 [0.12–0.32; 0.11–0.42] | 0.056 [0.031–0.069; 0.031–0.291] | 7 of 14 |
| 30% | 20 [12–38] | 10 [6–18] | 11.8 [11.2–16.1] | 0.23 [0.16–0.31] | 1.73 [1.40–2.70; 0.88–4.02] | 0.66 [0.50–0.67; 0.33–0.74] | 0.29 [0.13–0.35; 0.07–0.38] | 0.063 [0.025–0.089; 0.022–0.372] | 5 of 14 |

Seven people each; the first five measures, median [range], the next four median [first–third
quartile; range]. The chance level of one contraction is 0.053 or 0.054.

- **The decomposition gives 1327 units in the 56 contractions** (9 to 42 a contraction, fewer at 30%
  than at 15% in four of the seven people), the medians of the people at 10.0 to 16.1 spikes/s and a
  CoV of 0.13 to 0.31, all with a SIL of at least 0.9. The CST coherence from 100 to 250 Hz is 0.018
  to 0.027 per person, against 0.018 for independent groups: the groups are nearly independent
  there, which duplicated units would not give.
- **The CSTs are coherent at low frequency and less in the beta band**: 0.61 to 0.66 from 1 to 5 Hz
  (medians of the levels) and 0.28 to 0.32 from 15 to 30 Hz, with 10 to 13 units per group. Neither
  changes much with the level; the range across the people is wide (0.06 to 0.55 in the beta band at
  20%).
- **The EEG is coherent with the CST in some people and not in others.** The median across the seven
  is 0.049 to 0.086, about the chance level of a contraction (0.053); 27 of the 56 contractions pass
  it. By person: all 8 contractions of one (0.21 to 0.42), 7 of 8 of two others, 4 of 8 of one, 1 of
  8 of one and none of the last two. The EEG is a surface Laplacian of the scalp, with noise and
  with the activity of the rest of the cortex: its coherence with the CST is a lower bound of that
  of the descending drive.
- **The force CV is 1.4 to 1.7% (medians of the levels).** It is the force of the pedal less the
  rest, over about 55 s of each hold, with the target on a screen.

### 26.3 ReMoto: a beta oscillation and a slow modulation added to the command

**The levels of this section are in % of the torque at 250 spikes/s**, 18.97 N·m, 0.37 of what the whole
pool gives (issue #200). Section 46.3, in [Muscle and torque](muscle-and-torque.md), gives the level they
really were at, and section 46.4 the comparison made again at the level of people. `corticomuscular_coherence.py` now has the
calibration of the engine of 4.12.0, and gives the last tables of section 46.4 (issue #229); those of this section need an engine until
4.11.0 and the example of that release.

- **The runs.** A11 (`legacy-trapezoid-ta`; 350 units of the TA, its tract `CM_flex` of 400
  axons, gamma of order 4), with the tract at a constant rate r, the one that gives the level by the
  calibration of section 15 (141.6 spikes/s at 20%; 18.97 N·m is 100%), and a common modulation on
  it, all of it a `series` signal on the rate (`MOD_TYPE` `rate`, `MEAN` 0) of points every 2 ms:
  rate(t) = r · (1 + d · s(t) + b · β(t)), where s is Gaussian noise low-pass filtered at 5 Hz and β
  Gaussian noise band-pass filtered from 15 to 30 Hz (4th-order Butterworth, zero phase), each with
  unit SD over the run and drawn from the seed of the run (1 s longer at each end, and cut); all 400
  axons follow the same rate. d is the depth of the slow common modulation of section 11 and b that
  of the beta oscillation, in fractions of the plateau; `tractStd` sets the gamma order. 32 s,
  measured from 2 to 32 s.
- **The plateau is in the series, not in `MEAN`,** because the engine reads `MEAN` as a whole number
  of ms, the fraction cut off, as the original database stored it: a `MEAN` of 1000/141.6 = 7.06 ms
  runs as 7 ms, so every rate from 125 to 142.9 spikes/s runs at 142.9, and every rate above that up
  to 166.7 at 166.7 (seed 1, 6 s: 141.6 and 143.3 spikes/s gave 20.1 and 33.5% MVC, and 143.3, 146
  and 150 the same torque, sample for sample). A first grid made with the plateau in `MEAN` ran at
  those rates and was discarded; the guide of the scenario format now says so.
- **The level.** A modulation, or another order, moves the mean torque at a given rate, so the rate
  of such a run comes from two short runs of 6 s (the torque from 2 to 6 s): one at the calibrated
  rate, the rate moved by the difference between the calibrated rates of the level and of the torque
  it gave, and, if a second one at that rate still misses the level by more than 1% MVC, moved once
  more in the same way.
- **The grid**, at 20% with seed 1: d of 0, 1, 2 and 5% by b of 0, 2.5, 5 and 10% at order 4, and
  orders 1 and 10 at d of 0 and 2% and b of 0 and 5% (24 runs). The command as published (d = b = 0,
  order 4) and the best command of the grid also ran at 15, 20, 25 and 30% with seeds 1 to 3 (at
  20% with seed 1, the run of the grid): 46 runs.
- **The units of ReMoto** are the ones a decomposition would keep: 4 to 35 spikes/s and a CoV below
  0.4 over the window. The CST coherence of ReMoto is read at the median number of units per group
  of the people at the level nearest its torque (from the coherence at 3, 5, 7, 10, 14 and 20 units
  per group, interpolated), and so is the coherence of β with the CST of as many units as the people
  have. β stands for the EEG: it is the oscillation itself, with no noise of measurement and nothing
  else of the cortex, so its coherence with the CST is an upper bound of what an EEG of the model
  would give, and that of the people a lower bound of that of their descending drive. The criterion
  is that the force CV and the two CST coherences fall within the range of the seven people at the
  level, and the coherence with β at least the median of the people with the EEG.

The grid, at 20% with seed 1, against the people at 20% (force CV 1.36 [1.30–2.00; 1.16–2.57]%, CST
coherence 0.62 [0.44–0.69; 0.15–0.76] from 1 to 5 Hz and 0.32 [0.13–0.38; 0.06–0.55] from 15 to 30
Hz, EEG–CST coherence 0.086 [0.024–0.153; 0.022–0.253]; median [first–third quartile; range]). The
CST coherence of ReMoto is at 12 units per group, the median of the people; *in the range* says
whether the force CV, the CST coherence from 1 to 5 Hz and that from 15 to 30 Hz are each within the
range of the seven, and whether the coherence of β is at least the median of the people with the
EEG; *in the middle half*, whether the first three are within the first and third quartiles:

| d | b | order | rate (spikes/s) | torque (% MVC) | force CV (%) | units | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | in the range | in the middle half |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 0% | 0% | 4 | 141.6 | 19.5 | 1.53 | 107 | 14.6 | 0.061 | 0.13 | 0.048 | 0.034 | y··· | y·· |
| 0% | 2.5% | 4 | 141.7 | 19.9 | 1.53 | 109 | 14.6 | 0.065 | 0.12 | 0.166 | 0.419 | y·yy | y·y |
| 0% | 5% | 4 | 140.8 | 20.2 | 2.09 | 109 | 14.5 | 0.080 | 0.15 | 0.423 | 0.695 | y·yy | ··· |
| 0% | 10% | 4 | 136.0 | 20.5 | 4.80 | 110 | 13.8 | 0.114 | 0.30 | 0.702 | 0.855 | ·y·y | ··· |
| 1% | 0% | 4 | 142.5 | 19.8 | 2.12 | 107 | 14.7 | 0.063 | 0.32 | 0.051 | 0.032 | yy·· | ··· |
| 1% | 2.5% | 4 | 142.1 | 20.0 | 2.06 | 109 | 14.7 | 0.068 | 0.26 | 0.193 | 0.445 | yyyy | ··y |
| 1% | 5% | 4 | 140.7 | 20.2 | 2.64 | 109 | 14.5 | 0.084 | 0.29 | 0.425 | 0.706 | ·yyy | ··· |
| 1% | 10% | 4 | 136.5 | 20.7 | 5.04 | 110 | 13.9 | 0.115 | 0.39 | 0.707 | 0.849 | ·y·y | ··· |
| 2% | 0% | 4 | 142.2 | 19.8 | 3.11 | 108 | 14.7 | 0.068 | 0.58 | 0.046 | 0.029 | ·y·· | ·y· |
| 2% | 2.5% | 4 | 141.8 | 20.0 | 3.42 | 108 | 14.6 | 0.074 | 0.57 | 0.169 | 0.433 | ·yyy | ·yy |
| 2% | 5% | 4 | 140.2 | 20.1 | 3.67 | 109 | 14.3 | 0.086 | 0.49 | 0.439 | 0.698 | ·yyy | ·y· |
| 2% | 10% | 4 | 135.8 | 20.5 | 6.01 | 110 | 13.8 | 0.119 | 0.55 | 0.695 | 0.855 | ·y·y | ·y· |
| 5% | 0% | 4 | 141.5 | 20.1 | 8.08 | 108 | 14.5 | 0.106 | 0.86 | 0.049 | 0.035 | ···· | ··· |
| 5% | 2.5% | 4 | 141.1 | 20.2 | 7.77 | 109 | 14.4 | 0.110 | 0.85 | 0.154 | 0.389 | ··yy | ··y |
| 5% | 5% | 4 | 139.5 | 20.4 | 8.46 | 109 | 14.1 | 0.123 | 0.84 | 0.409 | 0.685 | ··yy | ··· |
| 5% | 10% | 4 | 134.8 | 20.6 | 10.27 | 109 | 13.6 | 0.149 | 0.80 | 0.689 | 0.831 | ···y | ··· |
| 0% | 0% | 1 | 136.1 | 20.6 | 2.98 | 111 | 13.5 | 0.123 | 0.20 | 0.105 | 0.035 | ·yy· | ··· |
| 0% | 5% | 1 | 134.0 | 20.4 | 3.49 | 111 | 13.2 | 0.133 | 0.20 | 0.388 | 0.555 | ·yyy | ··· |
| 2% | 0% | 1 | 136.0 | 20.6 | 4.48 | 111 | 13.5 | 0.129 | 0.42 | 0.098 | 0.033 | ·yy· | ··· |
| 2% | 5% | 1 | 134.0 | 20.5 | 5.17 | 111 | 13.2 | 0.139 | 0.45 | 0.379 | 0.564 | ·yyy | ·yy |
| 0% | 0% | 10 | 144.6 | 19.4 | 0.91 | 105 | 15.4 | 0.042 | 0.08 | 0.037 | 0.034 | ···· | ··· |
| 0% | 5% | 10 | 142.8 | 19.9 | 2.16 | 107 | 15.1 | 0.065 | 0.07 | 0.465 | 0.747 | y·yy | ··· |
| 2% | 0% | 10 | 144.4 | 19.5 | 2.69 | 106 | 15.3 | 0.051 | 0.68 | 0.036 | 0.034 | ·y·· | ·y· |
| 2% | 5% | 10 | 142.6 | 20.1 | 4.04 | 107 | 15.0 | 0.073 | 0.55 | 0.452 | 0.740 | ·yyy | ·y· |

The command as published (order 4, no modulation) and the best one of the grid (d = 1%, b = 2.5%,
order 4), three seeds a level, against the people of each level:

| command | level | seeds | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | runs in the range on all four |
|---|---|---|---|---|---|---|---|---|
| d 0%, b 0%, order 4 | 15% | 3 | 14.4 [13.5–15.7] | 2.09 [1.92–2.93] | 0.11 [0.10–0.14] | 0.055 [0.054–0.056] | 0.031 [0.028–0.039] | 0 of 3 |
| d 0%, b 0%, order 4 | 20% | 3 | 19.5 [19.2–21.3] | 2.09 [1.53–2.78] | 0.12 [0.10–0.13] | 0.048 [0.046–0.055] | 0.034 [0.033–0.037] | 0 of 3 |
| d 0%, b 0%, order 4 | 25% | 3 | 25.1 [23.2–27.3] | 1.55 [1.47–1.68] | 0.11 [0.09–0.15] | 0.049 [0.044–0.050] | 0.033 [0.030–0.038] | 0 of 3 |
| d 0%, b 0%, order 4 | 30% | 3 | 29.1 [28.6–32.4] | 1.16 [1.13–1.90] | 0.09 [0.07–0.10] | 0.040 [0.038–0.042] | 0.033 [0.031–0.036] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 15% | 3 | 15.1 [14.6–15.2] | 4.02 [3.29–4.44] | 0.27 [0.22–0.34] | 0.198 [0.197–0.206] | 0.440 [0.412–0.442] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 20% | 3 | 20.0 [19.2–20.3] | 4.07 [2.06–4.10] | 0.27 [0.26–0.31] | 0.183 [0.181–0.193] | 0.416 [0.382–0.445] | 1 of 3 |
| d 1%, b 2.5%, order 4 | 25% | 3 | 25.1 [24.6–25.2] | 2.79 [2.28–2.85] | 0.28 [0.27–0.29] | 0.186 [0.176–0.187] | 0.421 [0.418–0.425] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 30% | 3 | 30.1 [30.1–30.3] | 2.13 [1.87–2.78] | 0.22 [0.21–0.23] | 0.132 [0.122–0.136] | 0.334 [0.332–0.381] | 0 of 3 |

- **The command as published gives the force but not the common input.** Its force CV is inside the
  range of the people at every level (medians of the seeds 1.16 to 2.09%; one seed of the three at
  20%, 2.78%, is above it). Both CST coherences are below every person at every level: 0.07 to 0.15
  from 1 to 5 Hz (the lowest person 0.15 to 0.36, the medians 0.61 to 0.66) and 0.038 to 0.056 from
  15 to 30 Hz (the lowest person 0.06 to 0.11). In A11 the input that the motoneurons share is the
  trains of the axons of the tract, each motoneuron receiving part of them (section 11).
- **b sets the beta coherence, nearly alone.** The CST coherence from 15 to 30 Hz is 0.15 to 0.19 at
  b = 2.5%, 0.38 to 0.47 at 5% and 0.69 to 0.71 at 10%, whatever d and the order: b = 2.5% puts it
  in the middle half of the people, 5% above their third quartile and 10% above every person. The
  coherence of β itself with the CST is 0.39 to 0.45 at b = 2.5%, against the 0.086 of the EEG of
  the people: β has no noise of measurement and nothing else of the cortex, and the EEG of the
  people is a Laplacian of the scalp, so the two bound the coherence of a descending drive from
  either side and the criterion is one-sided. Up to 2.5% the oscillation adds nothing to the force
  CV (1.53% with and without it, at d = 0); at 10% it triples it.
- **d sets the low-frequency coherence, and with it the force CV.** From 1 to 5 Hz the CST coherence
  is 0.26 to 0.32 at d = 1%, 0.49 to 0.58 at 2% and 0.80 to 0.86 at 5% (order 4, b up to 5%); the
  force CV 2.1 to 2.6%, 3.1 to 3.7% and 7.8 to 8.5%. The two do not meet in the people: the d that
  brings the coherence to their middle half, 2%, puts the force CV above every person (2.57% at
  most), and the d that keeps the force CV inside their range with this seed, 1%, leaves the
  coherence below their first quartile (0.44). Section 11 found the same in the triceps surae of other people, where the
  slow input that gives their coherence makes the torque fluctuate more than measured; here it holds
  in the tibialis anterior, with the force of the same people whose units give the coherence.
- **The order changes both, and does not separate them.** At order 10 the force CV falls (0.91%
  without modulation, below every person; 2.69% with d = 2%, just above the highest) and the CST
  coherence from 1 to 5 Hz rises (0.68 at d = 2%); at order 1 the force CV rises (2.98% without
  modulation) and so do both coherences (0.20 and 0.105 without modulation). No order tried puts the
  force CV of d = 2% inside the range of the people.
- **The units fire faster and more regularly than the people's** in every run: 13.2 to 16.7 spikes/s
  with a CoV of 0.04 to 0.15, against medians of 10.8 to 11.8 spikes/s (10.0 to 16.1 across the
  people) and a CoV of 0.13 to 0.31. Order 1 and b = 10% bring the CoV nearest. Sections 11 and 15
  found the same, and a coherence between groups depends on it.
- **The modulation raises the torque at a given rate**, more with b than with d: at order 4 the rate
  that gives 20% falls from 141.6 to 136 spikes/s at b = 10%; with the two short runs the grid stays
  within 19.4 and 20.7% MVC.
- **The one command within the range at 20% does not hold across levels and seeds.** d = 1%, b =
  2.5%, order 4, with three seeds at each level (the run of the grid is seed 1 at 20%), is within
  the range on all four criteria in 1 of the 12 runs, that of the grid. At 15, 25 and 30% its CST
  coherence from 1 to 5 Hz, 0.21 to 0.34, is below every person (the lowest 0.33 to 0.36; at 20% the
  lowest is 0.15, one person); at 20% the force CV of seeds 2 and 3, 4.10 and 4.07%, is above every
  person (2.57%), against 2.06% with seed 1. Its CST coherence from 15 to 30 Hz (0.12 to 0.21) and
  the coherence of β (0.33 to 0.45) stay within the range, and above the median of the EEG, at every
  level. The force CV of the command as published also varies with the seed at 20% (1.53, 2.09 and
  2.78%), and seed 1 gives the lowest of both: the grid, on that seed, favoured a slow modulation.
- **So no command of the grid reproduces the three measures together**: none puts them in the
  middle half of the people at 20%, and the one that puts them in their range at 20% with seed 1
  leaves it at the other levels and with the other seeds.

**A trial of `calibrate` on the same case** (issue #153). It tries the tool; it does not choose a command.
`calibrate` of pyremoto searched the rate (130 to 150 spikes/s), the gamma order (1 to 10), d (0 to 5%) and
b (0 to 10%) with 24 runs of 32 s, as many as the grid, all with seed 1. The cost is the sum of the relative
errors against the medians of the people at 20% (force CV 1.36%, CST coherence 0.62 and 0.32) and against a
torque of 20% MVC, the last with a weight of 5, so that 1% MVC off costs 0.25. The best trial then ran with
seeds 2 and 3. The part `search` of `corticomuscular_coherence.py` makes it; step 0.05 ms, engine
`remoto-legacy-…-srs1-jnt1`. The costs of the table are all from the measures of the tables above, so those
of the search are beside those of the grid:

| run | seed | d | b | order | rate (spikes/s) | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | cost | in the range |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| grid, lowest cost | 1 | 0% | 2.5% | 4 | 141.7 | 19.9 | 1.53 | 0.12 | 0.166 | 0.419 | 1.44 | y·yy |
| grid, in the range on all four | 1 | 1% | 2.5% | 4 | 142.1 | 20.0 | 2.06 | 0.26 | 0.193 | 0.445 | 1.49 | yyyy |
| search, lowest cost (trial 19) | 1 | 0.12% | 2.99% | 4.9 | 144.0 | 20.9 | 2.38 | 0.10 | 0.229 | 0.501 | 2.11 | y·yy |
| the same command | 2 | 0.12% | 2.99% | 4.9 | 144.0 | 21.2 | 2.27 | 0.12 | 0.243 | 0.532 | 2.03 | y·yy |
| the same command | 3 | 0.12% | 2.99% | 4.9 | 144.0 | 23.7 | 2.34 | 0.12 | 0.233 | 0.503 | 2.72 | y·yy |
| search, in the range on all four (trial 20) | 1 | 0.98% | 1.81% | 4.6 | 143.3 | 20.9 | 2.27 | 0.28 | 0.107 | 0.313 | 2.11 | yyyy |

- **With as many runs of 32 s, the search found no better command than the grid.** Its lowest cost is 2.11,
  against 1.44, and nine of the 24 runs of the grid are below 2.11. The two did not have the same task: the
  grid took the rate of each command from one or two short runs of 6 s, and the search had to find it among
  the 24. The level is 0.2 to 0.4 of the cost in the six best trials.
- **It did not settle on one command.** The sampler draws its first 10 trials at random; the lowest cost that
  the search saw fell from 3.01 in them to 2.20 at trial 19 (counted from 0), and not in the four after it.
  Five trials are within 0.1 of it, with the order from 2.4 to 4.9, d from 0.12 to 0.98% and b from 1.3 to 4.2%.
- **The seed moves the cost more than the choice among those five:** the best command gives 2.03 to 2.72
  over three seeds. One seed for each candidate does not rank them; `seeds=` of `calibrate` runs several.
- **Both point to the same place.** One trial is in the range of the people on all four criteria, and it is
  near the only one of the grid that is. The cost puts it first in neither: the sum of the distances to the
  medians is not the criterion of the ranges. No trial puts the three measures in the middle half of the
  people, as no run of the grid does.

No default of the model was changed. The grid is a search on one level and one seed, and the check
of its best command at four levels and three seeds is against the same people: a fit, not a test on
data held out of it.

### 26.4 The highest rate of a descending axon: the limit of the command

Written on 2026-12-26 for issue #230, from the literature alone and **before any run of that issue**.

**The limit is 100 spikes/s in each axon of the tract, in a contraction that is held.** In a burst of some tens of milliseconds
it is 200. The maximal contraction of section 46.1 is held, so its limit is 100.

**What kind of number it is.** 100 spikes/s is the rate of the *fastest single neurons* in a hold, and not that of the population.
Every axon of a tract of ReMoto has the same mean rate, so the rate of the tract is also the mean of its population, and
the means of the populations recorded go from 31 to 62. The limit is therefore generous: above it the model has no support, and
below it the rate can still be too high. For this the runs of issue #230 also say what each pool does at **50 spikes/s**, a rate of
the grid of section 46.1 among those means.

| source | what was recorded | number | spikes/s |
|---|---|---|---|
| Glover and Baker (2022) | two monkeys pull 0.5 to 6 kg with one arm; the authors take the highest load, near the weight of the body, for probably near-maximal; brief pulls, with no hold | mean of the population, at its peak, highest load: 65 and 27 pyramidal tract neurons | 31 and 36 |
| | | the same, 34 and 16 cells of the reticular formation | 44 to 46 |
| | | peak of the mean response of one pyramidal tract neuron | most below 100, the highest 180 |
| Cheney, Fetz and Mewes (1991) | corticomotoneuronal (CM) cells of monkeys that hold a torque of the wrist | mean of the extension cells at 0.1 N·m, an intermediate load | 62 |
| Fetz and Cheney (1987), figure 4, from Cheney and Fetz (1980) | the same task, each cell at several torques | the highest rate of one cell in the hold | 92 |
| Fetz and Cheney (1990), figure 20-4 | the same task | a tonic cell in the hold | about 100 |
| Lemon and Kraskov (2019), a review | natural movements | most frequent rate of a pyramidal neuron | "typically below 100" |
| section 26.1 | two monkeys hold a position, with no load | median of 97 neurons; the highest | 18; 43.5 |

The numbers of the figures were read by eye. The reticular cells of one of the two monkeys were not recorded at 6 kg, and count at the highest load they have.

- **A stronger contraction does not need a faster cortex.** In Glover and Baker the peak rate follows the force in 43 of 92 pyramidal tract
  neurons, up in 22 and down in 21, and the mean of the population hardly changes. In the reticular formation it follows it in 21 of 46 cells,
  up in 20. Some CM cells are nearly silent in a power grip that uses their muscles more than the precision grip in which they fire (Muir and Lemon, 1983,
  in Cheney et al., 1991).
- **The burst.** 180 spikes/s is a peak smoothed over some tens of milliseconds; 200 is that, rounded up.
- **Electrical stimulation is not the limit.** It drives these neurons at about 600 spikes/s, which they rarely do in a natural
  movement (Lemon and Kraskov, 2019). The limit is what they do, and not what they can be made to do.

**How many axons reach a motoneuron, and how strong each one is.** Tapia et al. (2022) divide the potential that the whole pyramidal tract evokes in
a motoneuron of the arm of the monkey, 0.7 to 3.5 mV, by that of one axon, 25 to 120 µV (Asanuma et al., 1979): **6 to 140 corticospinal axons with
a direct connection**. Fetz and Cheney (1987), from other sizes of the same two potentials, give 10 to 50. ReMoto has about 120 in the
triceps surae (30% of 400 axons) and 80 in the tibialis anterior (20%): inside the first range, and above the second. Tapia et al. warn that the division has errors, and also find that these axons are not enough:
their own model needs 13,000 impulses/s on each motoneuron for a brief burst of EMG, and at least 60% of the drive from the reticular formation to give the
reaction times of the monkeys. At the limit a motoneuron of ReMoto receives 12,000 impulses/s in the triceps surae and 8,000 in the tibialis anterior. With version 2 of the
ankle profile both pools fire whole at 36,000 (120 × 300 and 80 × 450 spikes/s, section 42.5).

**What the runs of issue #230 have to respect**, decided before them:

1. A pool reaches its maximum under the limit if it fires whole, by the rule of section 46.1, at 100 spikes/s or less. If only at more than 50, the notes say so.
2. More than 140 axons on a motoneuron are no longer the direct corticospinal axons alone. They stand also for the reticulospinal and the other descending axons, and
   for the interneurons they drive, whose number on a motoneuron none of these sources gives.
3. A stronger synapse keeps the potential of one axon within 25 to 120 µV, measured in the model before it is used.
4. The rates of the units are read beside those of people, as in section 46.2: a pool whole at rates that no person reaches is not solved.

**What it already says of the scenarios.** The limit is not only about the maximum. The tract of A11 fires at 122 to 193 spikes/s for 10 to 50% of the maximum of
its time (section 23), and that of the triceps surae with the ankle profile at 100 and 142 for 10 and 30% (section 46.6). The published scenarios stay as they are.

**What is not known.**

- **No recording in a person.** None was found of a corticospinal neuron of a person in a strong contraction. All the numbers above are of monkeys.
- **Not the leg.** The neurons whose rates are in the table are of the arm and the hand.
- **Not a maximal contraction that is held.** The strongest one recorded is brief, and those that are held are of moderate loads.
- **The fast axons are over-represented.** Recordings find mostly the neurons with thick axons (Firmin et al., 2014, summary): the rate of the many thin ones is not known.
- *Provisional:* the round numbers 100 and 200, and 50 as the second reading.

**2026-12-27, what the 25 to 120 µV of rule 3 rest on.** Written after reading Asanuma et al. (1979) in full, when only the first runs, made to time them, had been done. Rule 3 does not change.

- **They are two motoneurons.** One fast pyramidal neuron of a monkey under anaesthesia gave 120 µV in one motoneuron, "one of the largest", and 25 µV in another. Both
  are of the leg, of the plantar division of the tibial nerve, and not of the tibialis anterior. In the whole study 5 of 20 neurons gave such a potential, each in one or two motoneurons.
- **So the count of Tapia et al. mixes the two limbs:** the potential of the whole tract is of the arm, and that of one axon is of the leg.
- **The connection was sparse.** That neuron reached 2 of the 18 motoneurons of its own nucleus that were tested, and none of 10 of the lateral gastrocnemius. An axon of ReMoto reaches 30% of
  the motoneurons of the triceps surae and 20% of those of the tibialis anterior. The authors say that the samples are too small to tell where an axon does not connect.
- **The synapse of the model is already at the top of that range, or above it.** One spike of one axon, at rest (engine of 4.12.0, the smallest unit of each type and the one in the middle), gives
  156 and 116 µV in the S units, 89 and 70 in the FR and 55 and 42 in the FF of the published pools. With version 2 of the ankle profile the FR have 89 and 112 and the FF 141 and 138, by
  the weight by size. This is a fact about the model, and no reason to change the synapse here. It leaves no room for a stronger one: that candidate is out by rule 3.

**2026-12-27, what the runs found.** The candidates ran at 0°, engine of 4.12.0, seeds 1 to 5, with a constant command. "Whole" is the rule of section 46.1 in the five seeds.

| pool | axons on each motoneuron | rate (spikes/s) | seeds whole | units that fire (%) | torque (N·m) |
|---|---:|---:|---:|---:|---:|
| triceps surae, version 2 of the profile | 120 | 100 | 0 of 5 | 63.3 | 35.4 |
| | 300 | 100 | 0 of 5 | 99.7 | 101.8 |
| | **360** | **100** | **5 of 5** | 100 | 111.1 |
| | 720 | 50 | 5 of 5 | 100 | 111.4 |
| tibialis anterior, version 2 of the profile | 80 | 100 | 0 of 5 | 43.6 | 3.6 |
| | 320 | 100 | 4 of 5 | 99.9 | 25.9 |
| | **360** | **100** | **5 of 5** | 100 | 27.1 |
| | 640 | 50 | 5 of 5 | 100 | 26.0 |
| triceps surae, published | 480 | 100 | 0 of 5 | 82.2 | 210.2 |
| tibialis anterior, published | 320 | 100 | 0 of 5 | 77.8 | 25.6 |

- **What reaches the maximum under the limit is the number of axons.** With 360 on each motoneuron the calibrated pools fire whole at 100 spikes/s, with the maximal torque of version 2 (111 and 27 N·m, against 110 and 26). It is the
  smallest number that does it in the five seeds, in steps of half of what each pool had. It became version 3 of the profile (section 37.10).
- **The published pools do not,** even with four times the axons: their FR and FF units do not have the weight of the tract by size.
- **By point 2 above, the 360 are an effective number.** They stand for the whole descending command, that is, cortex, brain stem and interneurons, and are not an anatomical count.
- **By point 1, the notes say it: neither pool is whole at 50 spikes/s** with 360. It takes about twice as many.
- **The tract at the weaker levels** fires at 20 and 32 spikes/s in the triceps surae, at 10 and 30% of the maximum, and at 16, 20 and 27 in the tibialis anterior, at 5, 10 and 20%.
- **The editor and `pyremoto maximal` say when a tract passes the limit.** Neither refuses it.

Sources: Glover and Baker, J Neurosci 42:3150; Tapia, Tohyama, Poll and Baker, J Neurosci 42:7634; Lemon and Kraskov, Brain Neurosci Adv 3 (2019);
Cheney, Fetz and Mewes, Prog Brain Res 87:213; Fetz and Cheney, in *Motor Areas of the Cerebral Cortex* (Ciba Foundation Symposium 132, 1987) and in *The Segmental
Motor System* (1990); Asanuma et al., Exp Brain Res 34:73; Firmin et al., J Neurophysiol 112:1229.

## 38. The descending command on the calibrated pools: the coherence of people

Issue #167, the fourth layer of the calibration from the bottom up (issue #152). Sections 11 and 26
measured the coherence between the units of people and found the published scenarios at chance; here
the pools are those the first three layers left (A22 in the triceps surae, A11 with the keys of A19
in the TA), and the question is which structures of the command that the engine already has give
that coherence, at what cost in the other measures, and what none of them gives.

### 38.1 The runs and the measures

- **The triceps surae:** the keys of A22 (`trapezoid-triceps`: the tract
  weighted by size, the twitches of Arnold et al. (2010) and gKQ × 6), with the trapezoid replaced by
  a constant rate from the start, 16 s, measured from 6 to 16 s as in section 11. The rate of each
  level is that of the calibration of issue #161: 99.338, 144.0 and 177.25 spikes/s for 10, 30 and
  50% of 198.35 N·m. The measures are those of section 11 against the raw files of Hug et al. (2021,
  JAP): the torque SD in % of 198.35 N·m, the coherence from 1 to 5 Hz between the cumulative spike
  trains of two groups of units of one muscle and between two muscles at the group sizes of the
  people (1 to 8 units), the discharge rate and the ISI CV. The people are the 151 contractions of
  section 11, averaged per person and then summarised over the people (median [first–third quartile;
  lowest–highest]).
- **The tibialis anterior:** A11 (`legacy-trapezoid-ta`) with the keys of A19 (the tract
  weighted by size, 1.75, and the twitches × 674/1269.54), the rate constant from the start, 32 s,
  measured from 2 to 32 s as in section 26.3, the rate of each level from the calibration of issue
  #160 with those keys (26.49 N·m is 100%). The measures are those of section 26.3 against the seven
  people of Zicher et al. (2025): the force CV, the coherence between the cumulative spike trains of
  two groups of units at the people's median size, from 1 to 5 and from 15 to 30 Hz, and the
  coherence of β with the cumulative spike train of as many units as the people have, against the
  coherence of their EEG (one-sided, as there).
- **The command:** the rate of the tract is a series of points every 2 ms (`tractSeries`, with
  `MEAN` 0), rate(t) = r · (1 + d · s_m(t) + b · β(t)), where s_m = √c · s_common + √(1 − c) · s_own,m
  is Gaussian noise of unit SD, low-pass at 5 Hz or band-pass from 1 to 5 Hz, common to the muscles
  in the fraction c of its variance, and β Gaussian noise from 15 to 30 Hz (4th-order Butterworth
  filters applied forward and backward, numpy `default_rng` seeds 1000 · seed + 1 to 5). One tract
  per muscle is the split of section 11 (CM_ext to the soleus, RBE_ext to the MG, RBI_ext to the LG,
  the synapses of CM_ext, no interneurons). The "coarse" tract has 100 axons with GMAX × 4 instead of
  400, the same mean conductance from fewer, larger inputs.
- Seed 1 for the structures, seeds 1 to 3 for the command chosen, all at 0.05 ms, and seed 1 of the
  command chosen at 0.025 ms. Engine `…-xtk1-tsw1-mfo1` (commit 187ff33e); the levels of the two
  clones were run again with `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1` (section 38.7).
- In the TA, "units" is the count of units of ReMoto that fire; the decomposition of the people found
  19.5 to 26.5 per contraction (medians per level), a part of theirs, so the two are not compared.

### 38.2 The pools of the third layer with a constant command

| level | torque SD (% MVC) | rate SOL / GM / GL (spikes/s) | ISI CV | coherence 1–5 Hz SOL / GM / GL | between |
|---|---|---|---|---|---|
| 10% | 0.129 | 10.2 / 10.0 / 10.1 | 0.044–0.046 | 0.12 / 0.16 / 0.11 | 0.10–0.12 |
| 30% | 0.220 | 12.9 / 13.0 / 12.9 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| 50% | 0.389 | 14.3 / 13.9 / 13.7 | 0.021–0.025 | 0.11 / 0.11 / 0.10 | 0.11 |
| people, medians | 0.15, 0.37, 0.62 | 7.0–13.0 | 0.10–0.18 | 0.29 to 0.65 | 0.14–0.21 |

| level | force CV (%) | units | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| 15% | 1.14 | 154 | 18.2 | 0.045 | 0.09 | 0.041 | 0.032 |
| 20% | 1.13 | 173 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| 25% | 1.23 | 194 | 20.8 | 0.037 | 0.10 | 0.036 | 0.035 |
| 30% | 1.20 | 211 | 21.5 | 0.036 | 0.10 | 0.036 | 0.034 |
| people, medians | 1.37–1.73 | – | 10.8–11.8 | 0.17–0.23 | 0.61–0.66 | 0.28–0.32 | EEG 0.05–0.09 |

The keys of A22 lower the rates of the triceps surae (section 15.3), still above the people in the
soleus, and the coherence stays at chance, as in sections 11 and 26: with a constant rate, what the
motoneurons share is the trains of the axons of the tract they have in common. The units are more
regular than with the published pool (ISI CV 0.04 to 0.06 in section 11). The TA with the keys of
A19 fires near 20 spikes/s, faster than the people; issue #160 left its afterhyperpolarization as
published, and a stronger one, which lowered the rates of the triceps surae in issue #161, was not
tried in the TA.

### 38.3 Each structure alone

Seed 1; the triceps surae at 30%, the TA at 20% (with the rate of the level, unless said).

| triceps surae, 30% | torque (% MVC) | torque SD | rate (spikes/s) | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| one tract, constant | 30.0 | 0.220 | 12.9–13.0 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| gamma order 1 | 34.0 | 0.519 | 12.6–12.7 | 0.050–0.054 | 0.11 / 0.14 / 0.11 | 0.11–0.12 |
| gamma order 10 | 29.1 | 0.172 | 13.0 | 0.019–0.020 | 0.10 / 0.10 / 0.10 | 0.10–0.11 |
| coarse tract | 36.9 | 0.724 | 12.3–12.6 | 0.050–0.058 | 0.11 / 0.12 / 0.11 | 0.11–0.12 |
| coarse tract, order 1 | 43.0 | 1.105 | 11.0–12.2 | 0.092–0.146 | 0.11 / 0.14 / 0.10 | 0.11–0.12 |
| one tract per muscle | 30.4 | 0.211 | 12.8–12.9 | 0.026–0.027 | 0.11 / 0.12 / 0.11 | 0.10–0.11 |
| per muscle, own d 1%, 0–5 Hz | 30.4 | 0.316 | 12.8–12.9 | 0.027–0.029 | 0.12 / 0.20 / 0.13 | 0.10–0.11 |
| per muscle, own d 2%, 0–5 Hz | 30.4 | 0.629 | 12.8–12.9 | 0.029–0.031 | 0.21 / 0.35 / 0.19 | 0.09–0.10 |
| per muscle, d 2%, c 0.25, 0–5 Hz | 30.4 | 0.653 | 12.8–12.9 | 0.030–0.031 | 0.22 / 0.37 / 0.17 | 0.10–0.12 |
| per muscle, own d 2%, 1–5 Hz | 30.5 | 0.337 | 12.8–12.9 | 0.030–0.031 | 0.21 / 0.40 / 0.17 | 0.10 |

| TA, 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| constant | 19.6 | 1.13 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| gamma order 1 | 22.7 | 2.22 | 19.5 | 0.076 | 0.17 | 0.058 | 0.026 |
| gamma order 10 | 18.4 | 0.72 | 20.0 | 0.029 | 0.10 | 0.034 | 0.033 |
| coarse tract | 26.9 | 2.05 | 19.2 | 0.077 | 0.16 | 0.053 | 0.032 |
| coarse tract, order 1 | 31.6 | 3.38 | 18.7 | 0.133 | 0.27 | 0.090 | 0.030 |
| d 1%, 0–5 Hz | 19.6 | 1.83 | 19.8 | 0.041 | 0.37 | 0.037 | 0.035 |
| d 2%, 0–5 Hz | 19.8 | 3.04 | 19.8 | 0.045 | 0.63 | 0.039 | 0.036 |
| b 2.5% | 20.0 | 1.40 | 19.6 | 0.045 | 0.09 | 0.115 | 0.348 |

- **The slow input is the only structure that brings the coherence from 1 to 5 Hz to that of
  people**, and it moves the force with it: in the TA, d = 2% gives the people's median coherence
  (0.63) with a force CV of 3.04%, above every person at 20% (2.57%). Of the others, only the coarse
  tract of order 1 in the TA moves it by more than 0.05, to 0.27, below the first quartile of the
  people (0.44), with the torque 12 points higher.
- **Limited to 1 to 5 Hz** it keeps the coherence and halves the torque SD that the part below 1 Hz
  adds (0.337 against 0.629 at d = 2%), because the coherence is measured from 1 to 5 Hz. The people's
  force has as large a share below 1 Hz as that of ReMoto (65 to 74% of the variance of the torque in
  the raw files of section 11, 58 to 64% in the runs of section 11 with no slow input), so it is not
  the band below 1 Hz that makes the difference.
- **The shared fraction moves the coherence between muscles only when the coherence within is
  high**: with c = 0.25 at d = 2% it stays at chance (0.10 to 0.12).
- **The order and the coarse tract make the units irregular**, and move the coherence little: with
  both, the ISI CV is 0.09 to 0.15 in the triceps surae and the CoV 0.13 in the TA, near the people,
  but the torque at the same rate rises by 13 points in the triceps surae and 12 in the TA, and the
  force with it.
- **β sets the coherence from 15 to 30 Hz** and adds little force at 2.5% (1.40 against 1.13%).
- **One tract per muscle alone changes nothing** (the same input statistics in each pool).

### 38.4 Together

Seed 1. The slow input in 1 to 5 Hz, half of it common (c = 0.5), in the triceps surae; d = 2% in 1
to 5 Hz and b = 2.5% in the TA; and the same with the coarse tract of order 1 at two lower rates.

| triceps surae, 30% | torque (% MVC) | torque SD | rate (spikes/s) | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| d 2% | 30.5 | 0.364 | 12.8–12.9 | 0.031 | 0.25 / 0.43 / 0.25 | 0.12–0.14 |
| d 3% | 30.7 | 0.559 | 12.8–12.9 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| d 3%, coarse tract, order 1, 115 spikes/s | 26.0 | 0.797 | 10.2–10.6 | 0.132–0.164 | 0.14 / 0.25 / 0.12 | 0.10–0.11 |
| d 3%, coarse tract, order 1, 128 spikes/s | 33.7 | 0.822 | 10.1–11.4 | 0.112–0.173 | 0.13 / 0.26 / 0.13 | 0.10–0.11 |

| TA, 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| d 2%, b 2.5% | 20.1 | 2.37 | 19.4 | 0.050 | 0.63 | 0.110 | 0.360 |
| d 3%, b 2.5% | 20.2 | 3.01 | 19.5 | 0.056 | 0.78 | 0.102 | 0.351 |
| d 2%, b 2.5%, coarse tract, order 1, 160 spikes/s | 19.4 | 4.02 | 15.7 | 0.172 | 0.35 | 0.131 | 0.139 |
| d 2%, b 2.5%, coarse tract, order 1, 175 spikes/s | 24.1 | 4.24 | 16.9 | 0.155 | 0.38 | 0.142 | 0.156 |

- **The coherences come together, the force does not.** At d = 3% with half of it common, the three
  muscles and the three pairs are at the coherence of people (medians 0.31, 0.60 and 0.29 within,
  0.15 to 0.20 between), with a torque SD of 0.559%, above their third quartile (0.42%).
- **The irregularity the coarse tract gives takes the coherence away**: with the people's ISI CV,
  the coherence falls by half at the same d, and the force fluctuates more. Why is a hypothesis that
  was not tested: the noise each motoneuron gets from fewer, larger synapses is broadband and its
  own, so it would dilute the common input in each train, while the force, the sum of many trains,
  keeps it.
- No combination tried gives the regularity of people with their coherence.

### 38.5 The command chosen, at every level

The depth is a choice of the authors: the coherence before the force, d = 3% in the triceps surae
and 2% in the TA. The common half in the triceps surae and β in the TA come from the calibration
above. Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people
(median [first–third quartile; lowest–highest]):

| level | | torque SD (% MVC) | coh. SOL | coh. GM | coh. GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|---|
| 10% | seeds 1–3 | 0.274 [0.272–0.282] | 0.33 [0.30–0.34] | 0.51 [0.50–0.51] | 0.20 [0.19–0.20] | 0.16 [0.14–0.17] | 0.14 [0.12–0.14] | 0.11 [0.10–0.15] |
| | 0.025 ms | 0.303 | 0.32 | 0.53 | 0.20 | 0.16 | 0.14 | 0.15 |
| | people | 0.151 [0.144–0.169; 0.092–0.200] | 0.38 [0.31–0.39; 0.21–0.53] | 0.65 [0.50–0.70; 0.30–0.78] | 0.46 (one person) | 0.21 [0.13–0.25; 0.08–0.26] | 0.12 (one person) | 0.12 (one person) |
| 30% | seeds 1–3 | 0.544 [0.445–0.559] | 0.37 [0.35–0.38] | 0.55 [0.47–0.56] | 0.36 [0.36–0.40] | 0.17 [0.15–0.18] | 0.18 [0.12–0.21] | 0.15 [0.14–0.20] |
| | 0.025 ms | 0.551 | 0.34 | 0.54 | 0.37 | 0.16 | 0.19 | 0.19 |
| | people | 0.370 [0.301–0.422; 0.209–1.001] | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | 0.18 [0.14–0.20; 0.10–0.28] | 0.15 [0.13–0.16; 0.11–0.25] | 0.20 [0.19–0.27; 0.14–0.32] |
| 50% | seeds 1–3 | 1.050 [0.980–1.147] | 0.42 [0.39–0.43] | 0.43 [0.42–0.46] | 0.27 [0.26–0.29] | 0.17 [0.15–0.17] | 0.17 [0.13–0.19] | 0.16 [0.11–0.19] |
| | 0.025 ms | 0.991 | 0.42 | 0.45 | 0.28 | 0.16 | 0.17 | 0.17 |
| | people | 0.619 [0.479–0.694; 0.303–1.532] | 0.33 [0.25–0.36; 0.15–0.49] | 0.55 [0.38–0.66; 0.14–0.79] | 0.36 [0.25–0.53; 0.17–0.64] | 0.17 [0.14–0.21; 0.12–0.26] | 0.14 [0.12–0.16; 0.08–0.26] | 0.21 [0.18–0.22; 0.08–0.40] |

| level | | torque (% MVC) | rate SOL | rate GM | rate GL | ISI CV SOL | ISI CV GM | ISI CV GL |
|---|---|---|---|---|---|---|---|---|
| 10% | seeds 1–3 | 10.4 [10.3–10.6] | 10.0 [10.0–10.0] | 10.1 [9.8–10.3] | 10.3 [10.3–10.3] | 0.060 [0.060–0.062] | 0.064 [0.056–0.069] | 0.058 [0.056–0.059] |
| | people | – | 7.0 [6.1–7.3; 5.9–8.6] | 8.4 [7.9–8.8; 6.5–10.1] | 7.7 [7.1–8.6; 5.4–10.3] | 0.105 [0.096–0.126; 0.074–0.298] | 0.104 [0.096–0.145; 0.080–0.238] | 0.179 [0.153–0.316; 0.099–0.517] |
| 30% | seeds 1–3 | 30.7 [29.9–30.8] | 12.8 [12.8–12.9] | 12.8 [12.7–12.9] | 12.8 [12.7–12.8] | 0.036 [0.035–0.036] | 0.036 [0.035–0.037] | 0.037 [0.035–0.040] |
| | people | – | 7.8 [7.4–8.5; 5.5–10.3] | 10.4 [9.0–11.2; 8.8–12.2] | 10.4 [9.2–10.8; 7.6–12.7] | 0.123 [0.102–0.155; 0.092–0.275] | 0.113 [0.100–0.127; 0.080–0.172] | 0.165 [0.130–0.181; 0.105–0.235] |
| 50% | seeds 1–3 | 49.6 [49.0–50.5] | 14.3 [14.3–14.3] | 13.5 [13.5–13.6] | 13.3 [13.2–13.8] | 0.028 [0.027–0.029] | 0.038 [0.038–0.041] | 0.042 [0.038–0.047] |
| | people | – | 8.0 [7.7–9.3; 6.4–10.4] | 13.0 [11.8–13.4; 9.8–15.1] | 11.6 [10.4–12.6; 9.8–14.7] | 0.182 [0.140–0.226; 0.126–0.338] | 0.124 [0.107–0.145; 0.102–0.170] | 0.182 [0.162–0.222; 0.125–0.888] |

The coherence is that of people. Within each muscle the medians of the seeds are inside the quartiles
of the people in 7 of the 9 muscles and levels and inside their range in 8; the exception is the GL
at 10%, compared with one person whose groups have one unit (0.20 against 0.46). The soleus at 50% is
above the third quartile (0.42 against 0.36). Between two muscles, 7 of the 9 pairs and levels are
inside the range of people, and the two outside are compared with one person. The torque is not that
of people: its SD is above every person at 10% (0.27 against 0.20 at most) and above the third
quartile at 30 and 50%. At 0.025 ms (seed 1) the coherences move by 0.03 at most and the torque SD by
0.03 at most.

In the TA, b = 2.5% of section 38.4 gives a coherence from 15 to 30 Hz of 0.09 to 0.16 at 15 to 30%
(seeds 1 to 3), below the people's medians of 0.28 to 0.32. At 20%, seed 1, with d = 2% from 1 to 5
Hz:

| b | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|
| 2.5% | 20.1 | 2.37 | 0.63 | 0.11 | 0.36 |
| 4% | 20.5 | 2.62 | 0.59 | 0.24 | 0.57 |
| 5% | 20.8 | 2.85 | 0.56 | 0.32 | 0.65 |

b = 5% puts it at the median of the people at 20% (0.32), and is the one taken:

| level | | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. (people: EEG–CST) |
|---|---|---|---|---|---|---|
| 15% | seeds 1–3 | 16.0 [15.6–16.0] | 2.68 [2.64–3.70] | 0.55 [0.53–0.59] | 0.38 [0.37–0.39] | 0.67 [0.66–0.67] |
| | 0.025 ms | 16.0 | 2.61 | 0.55 | 0.37 | 0.68 |
| | people | – | 1.71 [1.54–1.87; 1.14–4.58] | 0.61 [0.45–0.70; 0.36–0.81] | 0.28 [0.17–0.30; 0.08–0.48] | 0.05 [0.04–0.11; 0.03–0.22] |
| 20% | seeds 1–3 | 20.9 [20.8–21.7] | 2.85 [2.62–3.12] | 0.56 [0.55–0.57] | 0.34 [0.32–0.35] | 0.66 [0.65–0.66] |
| | 0.025 ms | 20.9 | 2.75 | 0.55 | 0.33 | 0.64 |
| | people | – | 1.36 [1.30–2.00; 1.16–2.57] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | 0.09 [0.02–0.15; 0.02–0.25] |
| 25% | seeds 1–3 | 26.4 [26.4–27.3] | 3.39 [3.22–3.47] | 0.57 [0.54–0.59] | 0.33 [0.30–0.33] | 0.64 [0.62–0.64] |
| | 0.025 ms | 26.5 | 3.37 | 0.54 | 0.30 | 0.63 |
| | people | – | 1.56 [1.47–2.03; 0.97–3.83] | 0.65 [0.54–0.71; 0.33–0.75] | 0.28 [0.12–0.32; 0.11–0.42] | 0.06 [0.03–0.07; 0.03–0.29] |
| 30% | seeds 1–3 | 32.0 [31.3–33.2] | 3.63 [3.50–3.68] | 0.49 [0.48–0.51] | 0.26 [0.25–0.28] | 0.59 [0.58–0.60] |
| | 0.025 ms | 32.4 | 3.62 | 0.50 | 0.25 | 0.59 |
| | people | – | 1.73 [1.40–2.70; 0.88–4.02] | 0.66 [0.50–0.67; 0.33–0.74] | 0.29 [0.13–0.35; 0.07–0.38] | 0.06 [0.03–0.09; 0.02–0.37] |

| level | | units | their rate (spikes/s) | CoV |
|---|---|---|---|---|
| 15% | seeds 1–3 | 155 [154–158] | 17.8 [17.8–18.0] | 0.068 [0.068–0.069] |
| | people | – | 10.8 [10.3–11.7; 10.0–13.4] | 0.170 [0.166–0.178; 0.154–0.205] |
| 20% | seeds 1–3 | 179 [178–185] | 19.3 [18.9–19.5] | 0.062 [0.060–0.065] |
| | people | – | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] |
| 25% | seeds 1–3 | 202 [200–202] | 20.4 [20.4–20.7] | 0.057 [0.056–0.060] |
| | people | – | 11.5 [11.2–11.9; 10.9–13.8] | 0.191 [0.167–0.219; 0.154–0.253] |
| 30% | seeds 1–3 | 215 [214–222] | 21.3 [21.2–21.8] | 0.056 [0.054–0.056] |
| | people | – | 11.8 [11.5–12.6; 11.2–16.1] | 0.230 [0.207–0.250; 0.164–0.307] |

The coherences are those of people. From 1 to 5 Hz the medians of the seeds are inside the quartiles
of the people at 15 to 25% and inside their range at 30% (0.49 against a first quartile of 0.50);
from 15 to 30 Hz inside the quartiles at 20 and 30%, and above them but inside the range at 15%
(0.38 against 0.30) and 25% (0.33 against 0.32). The coherence of β with the trains, 0.58 to 0.68,
is above the EEG–CST coherence of every person (0.37 at most), as it must be: β is the command
itself, of which the EEG sees a part (the comparison is one-sided, section 26.3). The force is not
that of people: its CV is above their third quartile at every level and above every person at 20%
(2.62 to 3.12 against 2.57 at most). The β raises the mean torque, from 0.9 to 2.0 points above the
level (medians of the seeds), since the rates are those of a constant command. At 0.025 ms (seed 1)
the coherences move by 0.04 at most and the force CV by 0.10.

### 38.6 What the command does not give

- **The regularity of the units.** The ISI CV is 0.03 to 0.07 in the triceps surae and the CoV 0.05
  to 0.07 in the TA, below every person, at every level, with the command chosen. The structures
  that raise it (section 38.3) lower the coherence.
- **The rates.** The triceps surae fires at 10.0 to 14.3 spikes/s: above every person in the soleus
  at every level (10.4 spikes/s at most) and in the GM at 30%, at the fastest person in the GM at 10%
  and the GL at 10 and 30%, and inside the range of the people at 50%. The TA fires at 17.8 to 21.8
  spikes/s, against 10.0 to 16.1 across the people. None of the structures tried lowers the rate at
  the same force.
- **The force for a coherence.** In the people of section 11 the torque SD from 1 to 5 Hz is 0.071,
  0.189 and 0.308% MVC at 10, 30 and 50%; with the command chosen 0.20, 0.45 and 0.97 (medians of the
  seeds), 2.4 to 3.2 times that, at their coherence. At 10% the pool with a constant command already
  gives 0.111. In the published pool (section 11, one tract per muscle, own d = 2%, 10%, seed 2) the
  gain of a unit's rate to the slow input rises with its threshold, from 0.02 in the fifth of the
  units with the lowest thresholds to 0.22 to 0.27 in that with the highest, and the two highest
  fifths make 53 to 68% of the 1 to 5 Hz force of a sum of their twitches: the force of ReMoto
  follows the common input mostly through the units recruited last, which fire slowly (7 to 9
  spikes/s, against 17 in the lowest fifth). Why their rates follow it ten times as much is a
  hypothesis (the input of a unit near its threshold moves its rate more) that was not tested, and
  whether the people's units recruited last are as sensitive was not measured. That sum of twitches
  is not the force of the muscle of ReMoto (it has 4 to 22 times its power from 1 to 5 Hz): how the
  muscle model filters it was not resolved.

**What this does not say.**

- Fitting the coherence is a measure of what the command must be for the model to give it, not a
  validation: the depth is chosen to meet the target.
- Three seeds per level, and one for the structures and the combinations; between seeds the
  coherence moves by up to 0.09 and the torque SD by up to 0.17% MVC.
- The people's coherence was computed at their group sizes, 1 to 8 units; some muscles and levels
  have one person (the LG at 10% and 50%, the pairs with the LG at 10%).
- The fine synchrony of the units (section 21.2) is issue #166 and was not touched.
- The noise the engine can add to each motoneuron (`excitatory_MN`) was not used: in the engine of
  this campaign it reached motoneurons of different muscles with the same generator (issue #168,
  corrected since by engine `nsw1`). Section 39 measures a noise of each motoneuron of its own with
  this command: it gives the irregularity of people and takes the coherence away.
- No default and no public scenario changes. The command is in two clones, A28 and A29 (section
  38.7).

### 38.7 The clones

- **A28, `coherence-triceps-30-mvc`** (withdrawn after release 4.14.0, issue #194): A12 with the keys of A22 and the command
  of section 38.5 at 30% for 16 s. One tract per muscle is `QUANTITY` 400 and the synapses of
  `CM_ext` in the rows of `RBE_ext` and `RBI_ext`, the gamma order 4 of the three in `tractStd`, and
  the rates of the three in `tractSeries`.
- **A29, `coherence-ta-20-mvc`:** A11 with the keys of A19 and the command of
  section 38.5 at 20% for 32 s.

Each carries the series of seed 1: another seed changes the trains of the tracts, not the slow input
or β. Written by `scripts/calibrated-scenarios.py` from their diffs and run with the engine of the
campaign, each gives the outputs of the run of seed 1 it came from, bit for bit (125 and 45
outputs). With the engine of `master` when they came in, `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`, whose
weight of the tract by size can have other last bits (issue #171), the levels of the two were run
again with seeds 1 to 3, by the same commands. In the six runs the spikes, the forces and the torque
are the same, bit for bit, and so is every measure of this section at those levels. The outputs that
differ are the summary table, which names the engine, and, in seed 2 of the triceps surae, the state
signals recorded from one FF unit of the MG, whose spikes are the same. The other levels and the
structures were not run again.

## 39. The noise of each motoneuron of its own, with the command of section 38

Issue #174. With the commands of section 38 the coherence is that of people and the units are more
regular than every person (section 38.6), and the structures of the command that make them irregular
take the coherence away (section 38.4). The engine has a noise of each motoneuron of its own: for
each type that is on (`excitatory_MN`, `inhibitory_MN`, category `Noise`), one Poisson train per
motoneuron, of mean interval `MEAN` ms, that reaches that motoneuron alone through the synapse
`Noise <type>-MN <S|FR|FF>` of its nucleus (since engine `nsw1`, section 11.1). It is off in A28 and
A29, whose tables give the excitatory synapse `GMAX` 6000 with E 70 mV and the inhibitory one 5000
with E −16 mV (both from rest), against 600 for a synapse of the tract. The question is whether it
gives the irregularity of people without taking their coherence away, and at what cost in force.

### 39.1 The runs

- The commands of section 38.5 at the levels of the clones, the triceps surae at 30% and the TA at
  20%, with the measures and the people of section 38.1. Engine `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`
  (commit 89fcb588), step 0.05 ms; seed 1 for the scans, seeds 1 to 3 for the rows that answer the
  question, and seed 1 of two of them at 0.025 ms.
- The noise reaches the pools of the muscle measured only. A noise is written as its rate in
  inputs/s per motoneuron and the `GMAX` of its synapse.
- The excitatory noise adds force, so the rate of the tract is lowered to bring the torque back to
  the level: 99.5 spikes/s in the triceps surae (144 in A28) and 129 in the TA (197.5 in A29), by
  linear interpolation between two runs.
- Without noise, the rows with the command of the clones are those of section 38.7, with the same
  engine; those without a slow input are those of section 38.2, with the engine of its campaign
  (`…-tsw1-mfo1`).

### 39.2 The excitatory noise at the rate of the clones

Seed 1.

| noise | triceps 30%: torque (% MVC) | torque SD | ISI CV | coherence SOL / GM / GL | TA 20%: torque (% MVC) | CoV | CST coh. 1–5 Hz |
|---|---|---|---|---|---|---|---|
| none | 30.7 | 0.559 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 20.8 | 0.060 | 0.56 |
| 125/s, 6000 | 39.3 | 0.498 | 0.048–0.052 | 0.19 / 0.30 / 0.18 | 28.4 | 0.082 | 0.31 |
| 250/s, 6000 | 45.5 | 0.506 | 0.053–0.064 | 0.14 / 0.25 / 0.14 | 34.8 | 0.094 | 0.21 |
| 500/s, 6000 | 54.7 | 0.476 | 0.053–0.065 | 0.13 / 0.23 / 0.13 | 44.3 | 0.096 | 0.17 |
| 125/s, 12000 | 49.3 | 0.483 | 0.072–0.093 | 0.12 / 0.17 / 0.11 | 38.8 | 0.127 | 0.12 |

The torque rises by 9 to 24 points in the triceps surae and by 8 to 24 in the TA, while the median
rate of the units of each muscle moves by −0.1 to +1.9 spikes/s in the triceps surae; more units are
active (SOL 797 to 844 against 709 in the first row, GM 336 to 433 against 266). The irregularity
rises little and the coherence falls; at these forces the two do not compare with the clones.

### 39.3 At the level

Seed 1, the rate of the tract at the level unless said.

| triceps 30% | torque (% MVC) | torque SD (1–5 Hz) | rate SOL / GM / GL | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| no noise, no slow input (section 38.2) | 30.0 | 0.220 (0.111) | 12.9 / 13.0 / 12.9 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| no noise, d 3% (A28) | 30.7 | 0.559 (0.449) | 12.8 / 12.9 / 12.8 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| 125/s, 12000, no slow input | 29.9 | 0.232 (0.131) | 11.0 / 10.9 / 10.9 | 0.128–0.132 | 0.09 / 0.10 / 0.10 | 0.10 |
| 125/s, 12000, d 3% | 29.9 | 0.398 (0.325) | 10.9 / 10.9 / 10.8 | 0.131–0.139 | 0.11 / 0.12 / 0.09 | 0.10–0.11 |
| 125/s, 12000, d 6% | 30.2 | 0.658 (0.571) | 10.9 / 10.8 / 10.5 | 0.144–0.159 | 0.15 / 0.23 / 0.13 | 0.10–0.12 |
| 125/s, 12000, d 9% | 30.3 | 0.976 (0.896) | 10.8 / 10.7 / 10.6 | 0.163–0.172 | 0.21 / 0.40 / 0.19 | 0.12–0.13 |
| excitatory 250/s, 6000, inhibitory 250/s, 14000, d 3%, rate 144 | 26.2 | 0.477 (0.393) | 9.6 / 9.5 / 9.4 | 0.234–0.236 | 0.11 / 0.13 / 0.11 | 0.10 |
| excitatory 250/s, 12000, inhibitory 250/s, 28000, d 3%, rate 144 | 31.7 | 0.469 (0.423) | 9.1 / 7.6 / 8.1 | 0.315–0.379 | 0.10 / 0.10 / 0.10 | 0.10–0.11 |
| people, medians | – | 0.370 (0.189) | 7.8 / 10.4 / 10.4 | 0.113–0.165 | 0.31 / 0.60 / 0.29 | 0.15–0.20 |

| TA 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| no noise, no slow input (section 38.2) | 19.6 | 1.13 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| no noise, d 2%, b 5% (A29) | 20.8 | 2.85 | 19.5 | 0.060 | 0.56 | 0.321 | 0.652 |
| 125/s, 12000, no slow input, no β | 19.9 | 1.79 | 15.9 | 0.181 | 0.03 | 0.033 | 0.033 |
| 125/s, 12000, d 2%, b 5% | 20.0 | 2.36 | 15.9 | 0.187 | 0.06 | 0.061 | 0.304 |
| 125/s, 12000, d 4%, b 10% | 20.5 | 3.32 | 16.1 | 0.190 | 0.22 | 0.231 | 0.601 |
| 125/s, 12000, d 6%, b 15% | 21.3 | 4.35 | 16.3 | 0.197 | 0.38 | 0.408 | 0.740 |
| excitatory 250/s, 6000, inhibitory 250/s, 14000, d 2%, b 5%, rate 197.5 | 18.0 | 3.01 | 14.4 | 0.284 | 0.06 | 0.074 | 0.325 |
| excitatory 250/s, 12000, inhibitory 250/s, 28000, d 2%, b 5%, rate 197.5 | 23.4 | 2.96 | 15.0 | 0.335 | 0.03 | 0.043 | 0.202 |
| people, medians | – | 1.36 | 11.2 | 0.170 | 0.62 | 0.32 | EEG 0.09 |

- **The excitatory noise of 125/s with `GMAX` 12000 gives the irregularity of people at the level.**
  The ISI CV is 0.13 to 0.14 in the triceps surae, against medians of 0.11 to 0.17 at 30%, and the
  CoV 0.19 in the TA, against 0.17 at 20%. The rates come down, from 12.8–12.9 to 10.8–10.9 spikes/s
  in the triceps surae and from 19.5 to 15.9 in the TA: inside the range of people in the GM and the
  GL, still above every person in the soleus and the TA (10.3 and 13.3 spikes/s at most).
- **With the inhibitory noise as well, the rates of the triceps surae come down to those of
  people**: 9.4 to 9.6 spikes/s at 26% MVC and 7.6 to 9.1 at 32%, inside the range of people but for
  the GM at 32% (7.6, against 8.8 at least). The units are then more irregular than the people's
  medians (ISI CV 0.23 to 0.38), and in the GM than every person (0.17 at most).
- **With every noise of these tables and the command of the clones (d = 3%, or 2% with b = 5%), the
  coherence falls to chance**: 0.09 to 0.13 within a muscle and 0.10 to 0.11 between two in the
  triceps surae, 0.03 to 0.08 from 1 to 5 Hz in the TA.
- **The force keeps the slow input.** In the triceps surae the torque SD from 1 to 5 Hz is 0.325%
  MVC with the noise and d = 3%, against 0.449 without the noise and 0.131 with the noise and no
  slow input; in the TA the force CV is 2.36% with the noise and the command of A29, against 2.85%
  without the noise and 1.79% with the noise and no command.
- **To bring the coherence back, the slow input must be more than three times as deep, and the force
  comes near that of the most variable person or passes it.** In the triceps surae, d = 9% gives
  0.21, 0.40 and 0.19, below the first quartile of people in the three muscles (0.26, 0.50 and
  0.21), with a torque SD of 0.976% MVC, against 1.001% in the most variable person; from 1 to 5 Hz
  0.896, against a median of 0.189. In the TA, d = 6% with b = 15% gives 0.38 from 1 to 5 Hz, below
  the first quartile (0.44), and 0.41 from 15 to 30 Hz, with a force CV of 4.35%, against 2.57% in
  the most variable person.

### 39.4 The answer, with seeds 1 to 3

Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people (median
[first–third quartile; lowest–highest]). The noise is the excitatory one of 125/s with `GMAX` 12000,
at the level.

| triceps 30% | | torque SD (1–5 Hz) | ISI CV SOL / GM / GL | coh. SOL | coh. GM | coh. GL | between |
|---|---|---|---|---|---|---|---|
| no noise, d 3% (A28) | seeds 1–3 | 0.544 [0.445–0.559] (0.449 [0.389–0.492]) | 0.036 / 0.036 / 0.037 | 0.37 [0.35–0.38] | 0.55 [0.47–0.56] | 0.36 [0.36–0.40] | 0.12–0.21 |
| noise, d 3% | seeds 1–3 | 0.394 [0.382–0.398] (0.328 [0.325–0.363]) | 0.134 / 0.135 / 0.139 | 0.11 [0.10–0.11] | 0.12 [0.11–0.12] | 0.10 [0.09–0.11] | 0.09–0.11 |
| | 0.025 ms | 0.370 (0.290) | 0.132 / 0.137 / 0.148 | 0.10 | 0.11 | 0.10 | 0.10–0.11 |
| noise, d 9% | seeds 1–3 | 0.976 [0.819–0.986] (0.896 [0.750–1.000]) | 0.163 / 0.169 / 0.172 | 0.20 [0.18–0.21] | 0.36 [0.35–0.40] | 0.17 [0.17–0.19] | 0.11–0.14 |
| people | | 0.370 [0.301–0.422; 0.209–1.001] (0.189) | 0.123 / 0.113 / 0.165 | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | medians 0.15–0.20 |

| TA 20% | | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| no noise, d 2%, b 5% (A29) | seeds 1–3 | 2.85 [2.62–3.12] | 19.3 [18.9–19.5] | 0.062 [0.060–0.065] | 0.56 [0.55–0.57] | 0.34 [0.32–0.35] | 0.66 [0.65–0.66] |
| noise, d 2%, b 5% | seeds 1–3 | 2.36 [2.25–2.38] | 15.6 [15.1–15.9] | 0.189 [0.187–0.199] | 0.06 [0.06–0.07] | 0.07 [0.06–0.07] | 0.30 [0.29–0.31] |
| | 0.025 ms | 2.53 | 15.9 | 0.187 | 0.06 | 0.06 | 0.29 |
| noise, d 6%, b 15% | seeds 1–3 | 4.58 [4.35–4.59] | 15.8 [15.6–16.3] | 0.204 [0.197–0.208] | 0.40 [0.38–0.43] | 0.41 [0.40–0.42] | 0.74 [0.74–0.74] |
| people | | 1.36 [1.30–2.00; 1.16–2.57] | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | EEG 0.09 [0.02–0.15; 0.02–0.25] |

- **The three seeds give the answer of seed 1.** With the noise at the level and the command of the
  clones, every coherence between units is at chance in every seed (0.09 to 0.12 in the triceps
  surae, 0.06 to 0.07 in the TA), and the units are as irregular as people (ISI CV 0.13 to 0.15, CoV
  0.19 to 0.20).
- **With the slow input three times as deep, the coherence from 1 to 5 Hz is still below that of
  people, and the force is above their third quartile:**
  - in the triceps surae, the three muscles are below the first quartile of people in every seed,
    inside their range; between two muscles it is 0.11 to 0.14, against medians of 0.15 to 0.20;
  - the torque SD is above the people's third quartile in every seed and near their most variable
    person (0.82 to 0.99% MVC, against 1.00), and from 1 to 5 Hz it is 4.0 to 5.3 times their
    median;
  - in the TA the coherence from 1 to 5 Hz is below the first quartile of people in every seed (0.38
    to 0.43, against 0.44), that from 15 to 30 Hz above the third quartile (0.40 to 0.42, against
    0.38), and the force CV above every person (4.35 to 4.59%).
- **At 0.025 ms (seed 1)** the coherences move by 0.02 at most, the ISI CV and the CoV by 0.01 at
  most, the torque SD by 0.03% MVC and the force CV by 0.17.

### 39.5 Why: the gain of each unit and the coherence of a few

The units of each muscle in fifths by their index (their size), as in section 38.6, in the runs with
d = 3% with and without the noise of 125/s with `GMAX` 12000 (seed 1): the gain of the rate of a
fifth to the series of its tract (|S_cst,s| / S_ss over its mean rate, from 1 to 5 Hz), and the
coherence from 1 to 5 Hz of three units drawn in that fifth (50 draws).

| muscle | | gain, fifths 1 to 4 | gain, fifth 5 | coherence of 3 units | rate of fifth 5 (spikes/s) |
|---|---|---|---|---|---|
| SOL | no noise | 0.015–0.052 | 0.212 | 0.46–0.50 | 8.3 |
| | noise | 0.016–0.062 | 0.154 | 0.10–0.11 | 4.9 |
| GM | no noise | 0.017–0.052 | 0.309 | 0.50–0.56 | 6.9 |
| | noise | 0.018–0.064 | 0.178 | 0.11–0.12 | 5.0 |
| GL | no noise | 0.015–0.055 | 0.172 | 0.46–0.49 | 9.0 |
| | noise | 0.016–0.050 | 0.163 | 0.10–0.13 | 5.9 |

- **The rates follow the slow input as much as without the noise, or a little more**, in the four
  fifths with the lowest thresholds, and the coherence of three units falls to chance. Each train
  still carries the slow input, with a noise of its own large enough that a few trains do not show
  it; the force, the sum of hundreds of trains, keeps the slow input and loses most of the noise
  (0.131% MVC from 1 to 5 Hz with the noise alone, against 0.111 with neither). This is what section
  38.4 supposed of the tract of fewer, larger synapses; here it is measured with a noise of each
  motoneuron alone, and the tract of the clones.
- **The noise lowers the gain of the units recruited last**, as issue #174 supposed (0.21 to 0.15 in
  the soleus, 0.31 to 0.18 in the GM, 0.17 to 0.16 in the GL), and their share of the 1 to 5 Hz
  force of the sum of their twitches (0.29 to 0.22, 0.39 to 0.28, 0.33 to 0.29). The torque from 1
  to 5 Hz falls by more than a quarter at the same d (0.449 to 0.325), but the coherence falls more,
  so the force for a coherence rises. With the noise more units fire (section 39.2), so a fifth does
  not hold the same units with and without it.

**What this does not say.**

- Four excitatory noises and two pairs of an excitatory and an inhibitory one; a noise of many small
  synapses for each motoneuron, which the engine does not have, was not tried. Section 40 measures
  the noises weaker than these at the level, between no noise and the people's irregularity.
- Only the levels of the clones; the other levels of section 38.5 were not run with the noise. Three
  seeds for the rows of section 39.4, one for the scans and for section 39.5.
- The noise was put on the command chosen in section 38; another command (a slow input of other
  bands, or shared by fewer units) was not tried with it.
- No default, no public scenario and no clone changes: none of the noises tried gives the
  irregularity and the coherence of people together.

## 40. Weaker noises of each motoneuron of its own, at the level

Issue #178. Section 39 measured the two ends at the level. Without the noise, the coherence is that
of people and the units are more regular than every person; with the noise that gives their
irregularity, the coherence is at chance. Here the noises between the two are measured, with the
commands of section 38.5, the measures and the people of section 38.1 and the engine of section 39
(`…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`, which did not change from commit 89fcb588 to c8604920), at 0.05
ms. The question is whether a weaker noise gives a part of the irregularity and a part of the
coherence inside the range of people together, and with what force. The most regular person at 30%
has an ISI CV of 0.092 in the soleus, 0.080 in the GM and 0.105 in the GL, and at 20% a CoV of 0.134
in the TA.

### 40.1 The runs

- **The noise:** the excitatory noise of 125 inputs/s per motoneuron, with `GMAX` 3000, 6000 and
  9000 (12000 in section 39).
- **The level:** the rate of the tract is lowered by the torque each noise adds at the rate of the
  clones, by linear interpolation between two runs as in section 39.1: 134.5, 124.5 and 114 spikes/s
  in the triceps surae, 184, 168.5 and 149 in the TA. The torque came at 29.5 to 31.3% MVC in the
  triceps surae and 20.0 to 20.8% in the TA.
- **The seeds:** seed 1 for the scans; seeds 1 to 3 for the points at the edge of the range; seed 1
  at 0.025 ms for one of them.
- **The rule of the choice**, written before the last two scans: the point where every measure of
  irregularity, coherence and force is inside the range of people, with the most of them inside
  their quartiles; on a tie, the lower force. In the triceps surae the measures are ten (the torque
  SD, the ISI CV and the coherence of each of the three muscles, and the coherence of each of the
  three pairs); in the TA four (the force CV, the CoV, and the coherence from 1 to 5 Hz and from 15
  to 30 Hz).

### 40.2 The scans

Seed 1; d is the depth of the slow input (3% in A28), b that of β (5% in A29).

| triceps 30%, noise `GMAX` | d | torque (% MVC) | torque SD | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| none (A28) | 3% | 30.7 | 0.559 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| 3000 | 3% | 29.5 | 0.487 | 0.041–0.042 | 0.28 / 0.47 / 0.27 | 0.14–0.17 |
| 6000 | 3% | 29.9 | 0.483 | 0.058–0.062 | 0.15 / 0.25 / 0.15 | 0.12–0.13 |
| 9000 | 3% | 30.8 | 0.441 | 0.089–0.095 | 0.11 / 0.16 / 0.12 | 0.10–0.11 |
| 12000 (section 39) | 3% | 29.9 | 0.398 | 0.131–0.139 | 0.11 / 0.12 / 0.09 | 0.10–0.11 |
| 6000 | 4.5% | 30.0 | 0.652 | 0.066–0.071 | 0.22 / 0.41 / 0.21 | 0.13–0.16 |
| 6000 | 6% | 30.3 | 0.857 | 0.080–0.083 | 0.28 / 0.56 / 0.33 | 0.16–0.18 |
| 9000 | 5% | 30.9 | 0.660 | 0.098–0.101 | 0.17 / 0.32 / 0.16 | 0.11–0.13 |
| 9000 | 6% | 30.9 | 0.766 | 0.106–0.118 | 0.21 / 0.39 / 0.21 | 0.14–0.15 |
| 9000 | 7% | 31.1 | 0.922 | 0.113–0.118 | 0.24 / 0.46 / 0.22 | 0.14–0.15 |
| 9000 | 8% | 31.2 | 1.042 | 0.121–0.135 | 0.28 / 0.53 / 0.23 | 0.15–0.19 |
| people, medians | | – | 0.370 | 0.113–0.165 | 0.31 / 0.60 / 0.29 | 0.15–0.20 |
| people, lowest | | – | 0.209 | 0.080–0.105 | 0.08 / 0.24 / 0.15 | 0.10–0.14 |
| people, highest | | – | 1.001 | 0.172–0.275 | 0.41 / 0.80 / 0.55 | 0.25–0.32 |

| TA 20%, noise `GMAX` | d, b | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz |
|---|---|---|---|---|---|---|---|
| none (A29) | 2%, 5% | 20.8 | 2.85 | 19.5 | 0.060 | 0.56 | 0.32 |
| 3000 | 2%, 5% | 20.1 | 2.67 | 19.0 | 0.068 | 0.44 | 0.28 |
| 6000 | 2%, 5% | 20.2 | 2.21 | 18.3 | 0.096 | 0.27 | 0.20 |
| 9000 | 2%, 5% | 20.0 | 2.29 | 17.1 | 0.137 | 0.13 | 0.11 |
| 12000 (section 39) | 2%, 5% | 20.0 | 2.36 | 15.9 | 0.187 | 0.06 | 0.06 |
| 6000 | 3%, 7.5% | 20.7 | 3.53 | 18.1 | 0.104 | 0.44 | 0.37 |
| 9000 | 2.25%, 5.625% | 20.0 | 2.45 | 17.2 | 0.136 | 0.14 | 0.14 |
| 9000 | 2.5%, 6.25% | 20.2 | 2.58 | 17.1 | 0.137 | 0.20 | 0.18 |
| 9000 | 3%, 7.5% | 20.3 | 2.78 | 17.2 | 0.142 | 0.26 | 0.24 |
| 9000 | 4%, 10% | 20.8 | 3.73 | 17.2 | 0.146 | 0.36 | 0.36 |
| people, medians | | – | 1.36 | 11.2 | 0.170 | 0.62 | 0.32 |
| people, lowest | | – | 1.16 | 10.4 | 0.134 | 0.155 | 0.06 |
| people, highest | | – | 2.57 | 13.3 | 0.225 | 0.76 | 0.55 |

- **The coherence falls faster than the irregularity rises.** With `GMAX` 6000 and the command of
  the clones the ISI CV is 0.06, and the coherence is already 0.15, 0.25 and 0.15. Only `GMAX` 9000
  brings the units to the most regular person: an ISI CV of 0.089 to 0.095, and a CoV of 0.137. Its
  coherence is then at chance in the triceps surae, and below the lowest person in the TA.
- **A deeper slow input brings the coherence back, makes the units less regular, and moves the force
  more than either.** With `GMAX` 9000 in the triceps surae, d from 3 to 8% takes the ISI CV from
  0.09 to 0.12–0.14, the coherence from 0.11–0.16 to 0.23–0.53, and the torque SD from 0.44 to 1.04%
  MVC. The slow input moves the rate of every unit, and the ISI CV counts that too.
- **In the triceps surae the rule takes `GMAX` 9000 with d = 7%.** With seed 1 its ten measures are
  inside the range of people, five of them inside the quartiles. The ISI CV is inside the quartiles
  in the soleus and the GM and below them in the GL; the coherence is below the first quartile in
  the soleus and the GM and inside the quartiles in the GL; the torque SD is above the third
  quartile (0.922% MVC, against 0.422, and 1.001 at most). With `GMAX` 9000 and d = 6% the ten are
  inside too, three inside the quartiles.
- **In the TA no scan meets the rule.** Where the coherence from 1 to 5 Hz is inside the range of
  people, the force CV is above every person (2.58 to 3.73%).

### 40.3 The edge, with seeds 1 to 3

Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people (median
[first–third quartile; lowest–highest]).

| triceps 30%, `GMAX` 9000 | | torque SD | ISI CV SOL / GM / GL | coh. SOL | coh. GM | coh. GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|---|---|
| d 7% | seeds 1–3 | 0.887 [0.774–0.922] | 0.113 / 0.115 / 0.118 | 0.24 [0.23–0.25] | 0.42 [0.39–0.46] | 0.22 [0.21–0.22] | 0.141 [0.122–0.149] | 0.152 [0.125–0.168] | 0.128 [0.124–0.152] |
| | seed 1, 0.025 ms | 0.912 | 0.113 / 0.113 / 0.127 | 0.23 | 0.43 | 0.24 | 0.149 | 0.153 | 0.159 |
| d 8% | seeds 1–3 | 1.000 [0.890–1.042] | 0.124 / 0.129 / 0.135 | 0.27 [0.25–0.28] | 0.49 [0.44–0.53] | 0.23 [0.23–0.26] | 0.152 [0.124–0.154] | 0.171 [0.133–0.177] | 0.134 [0.117–0.191] |
| people | | 0.370 [0.301–0.422; 0.209–1.001] | 0.123 / 0.113 / 0.165 | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | 0.185 [0.139–0.203; 0.104–0.275] | 0.148 [0.135–0.159; 0.115–0.253] | 0.196 [0.189–0.271; 0.138–0.319] |

| TA 20%, `GMAX` 9000 | | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| d 2.25%, b 5.625% | seeds 1–3 | 2.45 [2.24–2.53] | 16.5 [16.4–17.2] | 0.147 [0.136–0.150] | 0.151 [0.141–0.152] | 0.15 [0.14–0.15] | 0.47 [0.47–0.49] |
| d 2.5%, b 6.25% | seeds 1–3 | 2.68 [2.58–2.70] | 16.6 [16.4–17.1] | 0.146 [0.137–0.151] | 0.197 [0.187–0.202] | 0.18 [0.18–0.20] | 0.54 [0.52–0.54] |
| people | | 1.36 [1.30–2.00; 1.16–2.57] | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] | 0.62 [0.44–0.69; 0.155–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | EEG 0.09 [0.02–0.15; 0.02–0.25] |

- **In the triceps surae the point of the rule does not hold in the other seeds.** At d = 7%, seeds
  2 and 3 give a coherence between the GM and the GL of 0.128 and 0.124, below the lowest person
  (0.138); their other nine measures are inside the range of people.
- **At d = 8% both edges fail.** That coherence is still below the lowest person in seeds 2 and 3
  (0.134 and 0.117), and in seed 1 the torque SD, 1.042% MVC, is above the most variable person
  (1.001). In that seed every other measure is inside the people's quartiles but the SOL–GL pair,
  between the third quartile and the highest person.
- **In the TA the window is empty in every seed.** At d = 2.25% with b = 5.625%, the coherence from
  1 to 5 Hz is 0.141 to 0.152, below the lowest person (0.155), while the force CV is inside the
  range. At d = 2.5% with b = 6.25%, the coherence is inside the range (0.187 to 0.202) and the
  force CV above every person (2.58 to 2.70%, against 2.57).
- **At 0.025 ms** (seed 1, triceps surae, d = 7%) the coherences move by 0.025 at most, the ISI CV
  by 0.009 and the torque SD by 0.010% MVC.
- **The rates stay above every person** in the soleus (11.5 to 11.7 spikes/s, against 10.3 at most)
  and in the TA (16.4 to 17.2, against 13.3), with every noise here.

### 40.4 The answer

- **A weaker noise gives a part of each together only at the edges of the range of people, and not
  in every seed:** an irregularity near or below the people's median, a coherence within each muscle
  at or below their first quartile, and a force above their third quartile, at 0.77 to 0.92% MVC
  against 1.00 in the most variable person.
- **No point holds in every seed.** In the triceps surae one of the ten measures leaves the range in
  two seeds of three: the coherence between the GM and the GL, or with a deeper slow input the
  force. In the TA the coherence of the lowest person comes with a force CV above every person.
- **That the force runs out first is a hypothesis, not tested here:** without the noise the force
  for a coherence is already 2.4 to 3.2 times that of people (section 38.6), and the noise raises it
  (section 39.5).
- **No clone.** Since no point holds in every seed, the other levels of section 38.5 were not run.

**What this does not say.**

- One form of the noise was varied: 125 inputs/s, with its `GMAX`. A slower train with larger
  synapses, or a faster one with smaller ones, was not tried at the level.
- Only the levels of the clones. Three seeds for the rows of section 40.3, one for the scans.
- Other commands were not tried with the noise. The measure that fails in the triceps surae is a
  coherence between two muscles; section 41 raises the share of the slow input common to the three.
- No default, no public scenario and no clone changes.

## 41. A slow input three quarters common, with the noise of each motoneuron of its own (A42)

Issue #179. In section 40, the noise of 125 inputs/s with `GMAX` 9000 and a slow input of 7% put the
ten measures of the triceps surae at 30% inside the range of people in seed 1; in seeds 2 and 3 the
coherence between the GM and the GL was below the lowest person. The slow input of each muscle is
s_m = √c · s_common + √(1 − c) · s_own,m, with c = 0.5 in A28 and in section 40 (sections 38.4 and
38.5). Here c is raised, with the noise, the measures, the people and the rule of section 40.1, and
the engine of section 39, which did not change from commit 89fcb588 to 49fac425.

### 41.1 The runs

- **The shared fraction:** c = 0.75 and 1, with d = 6 and 7%, the noise of 125 inputs/s with `GMAX`
  9000 and the rate of the tract of section 40 (114 spikes/s), seed 1. The torque came at 30.9 to
  31.1% MVC.
- **The point the rule takes,** with seeds 1 to 3 and with seed 1 at 0.025 ms; c = 0.75 with d = 6%,
  with seeds 2 and 3.
- **The other levels of section 38.5,** 10 and 50%, with that command: the rate of the tract by
  linear interpolation between two runs (69 and 79 spikes/s at 10%, 140 and 155 at 50%; 99.338 and
  177.25 without the noise), then seeds 1 to 3.

### 41.2 The shared fraction at 30%

Seed 1; the torque SD from 1 to 5 Hz in brackets.

| c | d | torque SD | ISI CV | coherence SOL / GM / GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|
| 0.5 (section 40) | 6% | 0.766 (0.747) | 0.106–0.118 | 0.21 / 0.39 / 0.21 | 0.135 | 0.151 | 0.142 |
| 0.5 (section 40) | 7% | 0.922 (0.804) | 0.113–0.118 | 0.24 / 0.46 / 0.22 | 0.141 | 0.152 | 0.152 |
| 0.75 | 6% | 0.755 (0.763) | 0.105–0.114 | 0.21 / 0.40 / 0.20 | 0.151 | 0.168 | 0.168 |
| 0.75 | 7% | 0.868 (0.870) | 0.112–0.119 | 0.26 / 0.47 / 0.23 | 0.197 | 0.189 | 0.212 |
| 1 | 6% | 0.757 (0.797) | 0.103–0.111 | 0.22 / 0.39 / 0.21 | 0.218 | 0.227 | 0.207 |
| 1 | 7% | 0.931 (0.997) | 0.112–0.120 | 0.25 / 0.46 / 0.25 | 0.267 | 0.260 | 0.248 |
| people, medians | | 0.370 (0.189) | 0.113–0.165 | 0.31 / 0.60 / 0.29 | 0.185 | 0.148 | 0.196 |
| people, lowest | | 0.209 | 0.080–0.105 | 0.08 / 0.24 / 0.15 | 0.104 | 0.115 | 0.138 |
| people, highest | | 1.001 | 0.172–0.275 | 0.41 / 0.80 / 0.55 | 0.275 | 0.253 | 0.319 |

- **The shared fraction moves the coherence between the muscles, not that within them nor the
  irregularity.** At d = 7%, from c = 0.5 to 1 the coherence between the GM and the GL goes from
  0.152 to 0.248; within each muscle it moves by 0.032 at most, and the ISI CV by 0.003.
- **It moves the force little.** The torque SD from 1 to 5 Hz rises with c (0.80, 0.87 and 1.00 at
  d = 7%), as the issue supposed, but the whole torque SD does not follow it in seed 1 (0.92, 0.87
  and 0.93), and it moves as much between seeds at the same c (0.77 to 0.92 at c = 0.5, section
  40.3).
- **c = 1 takes the coherence between the soleus and the GL above the highest person** at d = 7%
  (0.260, against 0.253): in people the pairs differ (medians 0.148 to 0.196), and one c gives the
  three the same.
- **The rule takes c = 0.75 with d = 7%:** the ten measures inside the range of people, five inside
  the quartiles, as c = 0.5 at d = 7% in this seed, with a lower force.

### 41.3 Seeds 1 to 3, and 0.025 ms

Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people (median
[first–third quartile; lowest–highest]).

| c 0.75 | | torque SD | ISI CV SOL / GM / GL | coh. SOL | coh. GM | coh. GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|---|---|
| d 7% | seeds 1–3 | 0.868 [0.815–0.956] | 0.114 / 0.116 / 0.119 | 0.24 [0.24–0.26] | 0.41 [0.41–0.47] | 0.23 [0.21–0.23] | 0.185 [0.159–0.197] | 0.189 [0.175–0.197] | 0.155 [0.146–0.212] |
| | seed 1, 0.025 ms | 0.936 | 0.115 / 0.119 / 0.115 | 0.27 | 0.46 | 0.25 | 0.181 | 0.202 | 0.202 |
| d 6% | seeds 1–3 | 0.755 [0.711–0.828] | 0.105 / 0.110 / 0.114 | 0.20 [0.19–0.21] | 0.38 [0.34–0.40] | 0.19 [0.18–0.20] | 0.151 [0.139–0.165] | 0.164 [0.138–0.168] | 0.144 [0.1375–0.168] |
| people | | 0.370 [0.301–0.422; 0.209–1.001] | 0.123 / 0.113 / 0.165 | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | 0.185 [0.139–0.203; 0.104–0.275] | 0.148 [0.135–0.159; 0.115–0.253] | 0.196 [0.189–0.271; 0.1377–0.319] |

- **With c = 0.75 and d = 7% the ten measures are inside the range of people in the three seeds,**
  four or five of them inside the quartiles. The ISI CV of the soleus and the GM, and the coherence
  between the soleus and the GM, are inside the quartiles in every seed; the coherence within the
  soleus and the GM is below the first quartile in every seed.
- **Two measures are near an edge.** The torque SD reaches 0.956% MVC in seed 3, against 1.001 in
  the most variable person, and the coherence between the GM and the GL is 0.146 in seed 2, against
  0.1377 in the lowest.
- **At d = 6% the point does not hold:** the coherence between the GM and the GL is 0.1375 in seed
  2, below the lowest person, and the ISI CV of the GL 0.101 in seed 3, below the most regular
  person (0.105).
- **At 0.025 ms** (seed 1, d = 7%) the coherences move by 0.023 at most, the ISI CV by 0.007 and the
  torque SD by 0.068% MVC, to 0.936, still below the most variable person.
- **The rates are those of section 40:** 11.6 to 11.7 spikes/s in the soleus, above every person
  (10.3 at most), and 11.2 to 11.7 in the gastrocnemii, inside their range.

### 41.4 The other levels

Seeds 1 to 3 (median [lowest–highest]), with the rate of the tract at the level (66.2 spikes/s at
10%, 155 at 50%), and the people (median [first–third quartile; lowest–highest], or one person).

| level | | torque (% MVC) | torque SD | ISI CV SOL / GM / GL | coherence SOL / GM / GL | between | rate SOL / GM / GL (spikes/s) |
|---|---|---|---|---|---|---|---|
| 10% | seeds 1–3 | 10.1 [10.0–10.1] | 0.422 [0.376–0.428] | 0.284 / 0.280 / 0.269 | 0.16 / 0.25 / 0.11 | 0.10–0.13 | 7.4 / 7.4 / 7.7 |
| | people | – | 0.151 [0.144–0.169; 0.092–0.200] | 0.105 / 0.104 / 0.179, at most 0.298 / 0.238 / 0.517 | 0.38 / 0.65 / 0.46 (one person), at least 0.21 / 0.30 | SOL–GM 0.21 [0.13–0.25; 0.08–0.26]; the others one person, 0.12 | 7.0 / 8.4 / 7.7 |
| 50% | seeds 1–3 | 50.9 [50.3–51.4] | 1.490 [1.476–1.724] | 0.070 / 0.111 / 0.118 | 0.39 / 0.46 / 0.26 | 0.18–0.24 | 13.9 / 12.7 / 12.4 |
| | people | – | 0.619 [0.479–0.694; 0.303–1.532] | 0.182 / 0.124 / 0.182, at least 0.126 / 0.102 / 0.125 | 0.33 / 0.55 / 0.36 | 0.14–0.21 (medians) | 8.0 / 13.0 / 11.6 |

- **At 10% the units are more irregular than every person in the GM**, with the same noise and a
  lower rate of the tract: an ISI CV of 0.27 to 0.29, against 0.238 at most in the GM and 0.298 in
  the soleus. The coherence within the soleus and the GM is below every person (0.16, and 0.23 to
  0.28, against 0.21 and 0.30 at least), and the torque SD above every person (0.38 to 0.43% MVC,
  against 0.200). The rates are inside the range of people (7.0 to 8.1 spikes/s). That the same
  noise weighs more on each unit where the tract is slower is a hypothesis, not tested here. Section 41.7
  tested it on version 3 of the profile, where the variation at 10% is already inside people.
- **At 50% the soleus is more regular than every person** (an ISI CV of 0.066 to 0.071, against
  0.126 at least), and the GL in two seeds (0.107 and 0.118, against 0.125); the torque SD is above
  the most variable person in seed 3 (1.724% MVC, against 1.532). The coherences, within and
  between, are inside the range of people; the soleus fires at 13.8 to 13.9 spikes/s, above every
  person (10.4 at most).
- **The command holds at 30% only,** as that of A28, whose torque SD at 10% is above every person
  too (section 38.5). The clone is at 30%.

### 41.5 The clone A42

`coherence-triceps-30-mvc-noise` (A42) is A28 with this command and this noise at
30%, seed 1, written from legacy-trapezoid-triceps by scripts/calibrated-scenarios.py from its
diff: the rate of the tracts 114.0 spikes/s · (1 + 0.07 · s_m), c = 0.75, the excitatory noise of
each motoneuron of the soleus and both gastrocnemii on at 125 inputs/s (`MEAN` 8 ms) with `GMAX`
9000, and that of the TA off. Its row of the validity matrix says calibration: the noise, its
`GMAX`, the depth and the shared fraction were chosen by the rule of section 40.1 for these ten
measures. A28 does not change.

**What this does not say.**

- Two shared fractions above 0.5, and one for the three pairs: a slow input common to the two
  gastrocnemii alone, which would let the pairs differ, was not needed at 30% and was not tried.
- One form of the noise (section 40). The rates of the soleus are still above every person.
- No default and no other public scenario changes.

### 41.6 A noise that follows the level: the rule, written before the runs (issue #266)

Written on 2026-12-30, before any run of issue #266. The noise of each motoneuron of its own has one size at every level, chosen at 30% (section 41.3). Section 41.4 found the units too irregular at 10% and too regular at 50%, and supposed, without a test, that the same noise weighs more where the tract is slower.
This rule compares that noise with two that grow with the command.

**What had been seen when this was written.** Section 41.4, with the pools before the profile; the ten measures at 30% with version 3 of the profile (section 37.10); and the diagnosis of the gate (issue #263), in which the variation of the rate of the soleus at 10% goes from 17.7 to 10.2% without the noise, in five seeds.
**So measures 1, 4 and 5 of the gate pointed to the noise and to the `gKQ`, and are no longer a blind test of them.** They choose nothing here, and the next test needs new measures.

**1. The three forms.** None has a value to fit. *u* is the mean rate of the tract at the level over its mean rate at 30%, both found with that form. At 30% the three are the same.

| form | inputs/s to each motoneuron | `GMAX` of each input | variance of the input |
|---|---|---|---|
| as it is | 125 | 9000 | the same at every level |
| R, the rate follows the command | 125 *u* | 9000 | as *u* |
| S, the size follows the command | 125 | 9000 *u* | as *u*² |

- **Where they come from.** R supposes that the inputs that are not common belong to the command, so that more of them come when it grows. S gives a noise whose SD is a constant part of the command. Both are hypotheses of these notes: no source read here measures the independent input of a motoneuron against the level.
- **What the sources say, and what they do not.** Jones et al. (2002, [doi:10.1152/jn.2002.88.3.1533](https://doi.org/10.1152/jn.2002.88.3.1533)), in their model, find that the force fluctuates in proportion to its mean without a noise in the command that depends on it. Moritz et al. (2005,
  [doi:10.1152/jn.01122.2004](https://doi.org/10.1152/jn.01122.2004)) find that the variation of the intervals of a unit of the first dorsal interosseous falls from 30 to 13% as the force goes above its threshold. Of the two only the abstract was read, and neither chooses anything here.

**2. The runs.** `coherence-triceps-30-mvc-noise` with version 3 of the profile, as the gate builds it: the tracts of 1200 axons, the slow input of 7% with three quarters common, the ankle at 0°, 16 s with a constant mean rate, and the window from 6 to 16 s. The program is that of release 4.14.0, at 0.05 ms.
The maximal torque is that of the gate in this posture, 111.8 N·m. For each form and level the rate of the tract is found in seed 1, by the torque, within 3% of the level (9.7 to 10.3% at 10%), and kept for the other seeds.

**3. The measures and the people.** Those of section 41, from Hug et al. (2021), which is of class *tuned* (section 42.1): the median over the contractions of 10 s of each person, from `python/examples/triceps_coherence.py`. The groups of units of the model have the size of those of people. Median [first–third quartile; lowest–highest], and the number of people:

| measure | 10% | 30% | 50% |
|---|---|---|---|
| SD of the force (% MVC) | 0.151 [0.144–0.169; 0.092–0.200], 17 | 0.370 [0.301–0.422; 0.209–1.001], 17 | 0.619 [0.479–0.694; 0.303–1.532], 16 |
| variation of the intervals, SOL | 0.105 [0.096–0.126; 0.074–0.298], 13 | 0.123 [0.102–0.155; 0.092–0.275], 14 | 0.182 [0.140–0.226; 0.126–0.338], 13 |
| variation of the intervals, GM | 0.104 [0.096–0.145; 0.080–0.238], 17 | 0.113 [0.100–0.127; 0.080–0.172], 17 | 0.124 [0.107–0.145; 0.102–0.170], 16 |
| variation of the intervals, GL | 0.179 [0.153–0.316; 0.099–0.517], 7 | 0.165 [0.130–0.181; 0.105–0.235], 12 | 0.182 [0.162–0.222; 0.125–0.888], 8 |
| coherence from 1 to 5 Hz, SOL | 0.376 [0.311–0.391; 0.210–0.530], 12 | 0.308 [0.260–0.385; 0.083–0.411], 13 | 0.333 [0.255–0.363; 0.147–0.488], 10 |
| coherence from 1 to 5 Hz, GM | 0.652 [0.501–0.702; 0.304–0.776], 16 | 0.604 [0.496–0.705; 0.243–0.795], 17 | 0.553 [0.383–0.658; 0.139–0.794], 16 |
| coherence from 1 to 5 Hz, GL | – | 0.289 [0.209–0.453; 0.149–0.547], 11 | 0.360 [0.254–0.533; 0.170–0.644], 8 |
| coherence from 1 to 5 Hz, SOL–GM | 0.207 [0.125–0.248; 0.080–0.258], 11 | 0.185 [0.139–0.203; 0.104–0.275], 13 | 0.168 [0.138–0.212; 0.116–0.265], 10 |
| coherence from 1 to 5 Hz, SOL–GL | – | 0.148 [0.135–0.159; 0.115–0.253], 9 | 0.142 [0.119–0.161; 0.079–0.261], 8 |
| coherence from 1 to 5 Hz, GM–GL | – | 0.196 [0.189–0.271; 0.138–0.319], 11 | 0.210 [0.180–0.216; 0.081–0.399], 8 |
| rate, SOL (spikes/s) | 7.0 [6.1–7.3; 5.9–8.6], 13 | 7.8 [7.4–8.5; 5.5–10.3], 14 | 8.0 [7.7–9.3; 6.4–10.4], 13 |
| rate, GM (spikes/s) | 8.4 [7.9–8.8; 6.5–10.1], 17 | 10.4 [9.0–11.2; 8.8–12.2], 17 | 13.0 [11.8–13.4; 9.8–15.1], 16 |
| rate, GL (spikes/s) | 7.7 [7.1–8.6; 5.4–10.3], 7 | 10.4 [9.2–10.8; 7.6–12.7], 12 | 11.6 [10.4–12.6; 9.8–14.7], 8 |
| units in each group: SOL, GM, GL; the pairs | 3, 8, –; 3 | 2, 7, 2; 2 | 2, 4, 1; 1 |

A line with fewer than five people does not count: at 10%, the coherence of the GL and the two pairs with it. That leaves **36 lines**: 10 at 10%, 13 at 30% and 13 at 50%.

**4. The choice.** A line is *inside* when the median of seeds 1 to 5 is between the lowest and the highest person, limits included. Of two forms, the one ahead has more of the 23 lines of 10 and 50% inside; then more of them inside the quartiles; then the smaller sum of the distances outside, each in widths of the range from the lowest to the highest person.

- **A form replaces the present noise only if it has more lines inside.** If none does, the noise stays as it is, and the notes say so.
- **What may not be lost.** A form that takes out of people a line that the present noise has inside is not chosen by this rule: the maintainer decides, with that line and its size.
- **The check.** The form chosen and the present noise run once more with seeds 6 to 10, and the form chosen with seed 1 at 0.025 ms. A line that changes side in one group of seeds only is *at the edge*, neither won nor lost. Nothing is chosen again after that.
- **It stops there.** No other form and no other size of the noise is tried after a result is seen.

**5. The second stage, the `gKQ`.** With the noise that point 4 leaves, the `GMAX` of the `gKQ` of the triceps surae at 5 and 4 times configuration 24, against the 6 of the profile: the grid of section 37.11 from the present value down. **It chooses nothing.** It says, for each value, which of the 36 lines go in and out, beside the lines of section 37.12, and the ΔF of the soleus in the triangle to 20%.
Beside that ΔF go the 16 young adults of Orssatto et al. (2021), whose data have no licence and serve for comparison only: 2.77 spikes/s [2.24–3.15; 1.82–5.67], the mean of the units of each person. The value of the original, once and not four times, is not a candidate: at the maximal force its rates are too high (section 15.3).

**6. At the end,** measures 1, 4 and 5 of the gate are calculated once with what the two stages leave, and told as measures already seen. The default profile, the published scenarios and the engine do not change. A noise that follows the command inside a ramp would need an option of the engine, which is not written here.

### 41.7 A noise that follows the level, and a lower `gKQ`: what the runs gave (issue #266)

The runs of the rule of section 41.6, on 2026-12-30. **Neither change brings the rates and the noise into people. The noise stays as it is, and no `gKQ` is chosen.** No profile, no scenario and no part of the engine changes.

**The runs.** Seeds 1 to 5 at 0.05 ms. The contractions ran on a build of the 4.14.0 with the recording of the signals turned off, which gave the same measures as the release, digit for digit, in the same scenario. The triangles ran on the release itself, with the program of the gate.
The level is a part of the maximal torque of each `gKQ` in the posture of the runs, given below. The mean rate of the tract, in spikes/s, was found in seed 1 for each level and form:

| | 10% | 30% | 50% |
|---|---:|---:|---:|
| noise as it is, 6 times `gKQ` | 13.1 | 25.9343 | 39.0 |
| form R | 15.4861 | the same | 37.891 |
| form S | 15.7239 | the same | 37.9201 |
| 5 times `gKQ` | 13.1 | 25.9116 | 39.0 |
| 4 times `gKQ` | 13.1 | 25.8135 | 39.0 |

**1. The noise.** At 30% the three forms are the same and have the 13 lines inside. At 10 and 50%:

| form | of the 23 lines, inside | inside the quartiles | sum of the distances outside | won | lost |
|---|---:|---:|---:|---|---|
| **as it is** | **17** | 5 | 1.53 | | |
| R, the rate follows the command | 17 | 7 | 1.62 | none | none |
| S, the size follows the command | 16 | 6 | 1.26 | none | coherence of the GL at 50%: 0.140, with the lowest person at 0.170 |

No form has more lines inside than the present noise, so it stays. No form was chosen, so the check with seeds 6 to 10 and at half the step was not run.

The lines outside in at least one form, with the median of the five seeds and, in brackets, the lowest and the highest seed. A † is outside people.

| line | people, lowest–highest | as it is | R | S |
|---|---|---:|---:|---:|
| 10%, coherence of the SOL | 0.210–0.530 | 0.111† (0.104–0.122) | 0.126† (0.123–0.140) | 0.152† (0.149–0.157) |
| 10%, coherence of the GM | 0.304–0.776 | 0.160† (0.140–0.173) | 0.207† (0.171–0.233) | 0.246† (0.213–0.280) |
| 10%, SD of the force (% MVC) | 0.092–0.200 | 0.213† (0.195–0.215) | 0.229† (0.210–0.246) | 0.212† (0.203–0.222) |
| 50%, variation of the intervals, SOL | 0.126–0.338 | 0.078† (0.077–0.079) | 0.079† (0.078–0.080) | 0.092† (0.090–0.093) |
| 50%, the same, GL | 0.125–0.888 | 0.105† (0.099–0.111) | 0.103† (0.099–0.104) | 0.116† (0.112–0.120) |
| 50%, rate of the SOL (spikes/s) | 6.4–10.4 | 12.58† (12.51–12.61) | 12.94† (12.90–12.97) | 12.83† (12.77–12.85) |
| 50%, coherence of the GL | 0.170–0.644 | 0.199 (0.190–0.209) | 0.174 (0.169–0.184) | 0.140† (0.135–0.164) |

- **The problem at 10% is no longer the one of section 41.4.** With version 3 of the profile the units are not too irregular there: the variation of the intervals is 0.181, 0.182 and 0.184 in the SOL, the GM and the GL, inside people in every seed. What is still outside is the coherence, and the SD of the force.
- **Less noise at 10% does what was supposed, and too little of it.** S takes the variation of the SOL from 0.181 to 0.137 and raises the coherence of the SOL and of the GM, but both stay below every person.
- **More noise at 50% does not mend it.** S takes the variation of the SOL from 0.078 to 0.092, with the lowest person at 0.126, and takes the coherence of the GL out.
- **The soleus fires too fast at 50% with every form,** by 2.2 to 2.6 spikes/s above the fastest person. The noise does not touch that.

**2. The `gKQ` of the triceps surae.** With the noise as it is.

| times `gKQ` | of the 36 lines, inside | inside the quartiles | won | lost | maximal torque at 0° (89–114 N·m, estimated) |
|---:|---:|---:|---|---|---:|
| **6, the profile** | **30** | 11 | | | 111.8 |
| 5 | 30 | 12 | none | none | 113.3 |
| 4 | 29 | 14 | none | rate of the SOL at 30% | 115.0† |

The six lines outside with 6 times are those of the noise as it is, above, and stay outside with 5 and with 4. The lines that say the most:

| line | people, lowest–highest | 6 times | 5 times | 4 times |
|---|---|---:|---:|---:|
| 30%, rate of the SOL (spikes/s) | 5.5–10.3 | 9.93 (9.83–9.95) | 10.28 (10.16–10.32) | 10.66† (10.63–10.69) |
| 50%, rate of the SOL (spikes/s) | 6.4–10.4 | 12.58† (12.51–12.61) | 13.05† (13.03–13.11) | 13.71† (13.68–13.75) |
| 50%, variation of the intervals, SOL | 0.126–0.338 | 0.078† (0.077–0.079) | 0.081† (0.080–0.081) | 0.084† (0.084–0.085) |
| 50%, the same, GL | 0.125–0.888 | 0.105† (0.099–0.111) | 0.107† (0.100–0.111) | 0.114† (0.105–0.115) |
| 10%, SD of the force (% MVC) | 0.092–0.200 | 0.213† (0.195–0.215) | 0.206† (0.197–0.207) | 0.201† (0.187–0.208) |
| 10%, coherence of the SOL | 0.210–0.530 | 0.111† (0.104–0.122) | 0.118† (0.114–0.120) | 0.118† (0.108–0.124) |
| 10%, coherence of the GM | 0.304–0.776 | 0.160† (0.140–0.173) | 0.168† (0.147–0.177) | 0.161† (0.156–0.179) |

With 5 times the rate of the SOL at 30% is inside by 0.03 spikes/s, and outside in one seed of the five.

**The ΔF of the soleus** in the triangle to 20%, in spikes/s: the median of the five seeds, and the lowest and the highest seed. The largest units are the 12 of measure 1 of the gate.

| | the 12 largest | mean of every unit with a ΔF | median of every unit with a ΔF |
|---|---:|---:|---:|
| 6 times | 0.70 (0.68–0.79) | 0.66 (0.65–0.67) | 0.67 (0.66–0.67) |
| 5 times | 0.77 (0.63–0.85) | 0.73 (0.71–0.74) | 0.74 (0.73–0.76) |
| 4 times | 0.99 (0.85–1.03) | 0.88 (0.86–0.90) | 0.89 (0.86–0.93) |
| people | | 2.77 [2.24–3.15; 1.82–5.67] | |

The people are the 16 young adults of Orssatto et al. (2021), with the mean of the units of each one; their data serve for comparison only.
**A lower `gKQ` raises the ΔF, and by far too little.** Going from 6 to 4 times takes the mean of every unit from 0.66 to 0.88 spikes/s, with the lowest person at 1.82. With the `gKQ` of the original, once, it is 2.4 to 2.5 (section 42.5, the diagnosis), so nearly all the gain is below 4 times, where the rates at the maximal force are too high (section 15.3).
The rate of the SOL at 30% has already left people at 4 times. In these runs no value of the `gKQ` alone gives both.

**Beside the lines of section 37.12,** which were measured before with 4 times, and are not measured again here. Won: the rate at recruitment of the GM at 30 and 50% and of the SOL at 30%. Lost: that of the SOL at 10% (6.33 spikes/s, with the highest person at 6.0), the maximal torque and the rate of the SOL at 30%. These runs give the last two again.

**3. Measures 1, 4 and 5 of the gate.** The two stages leave the noise and the `gKQ` as they are, so the three measures are those that the gate published (section 42.5): 0.696 spikes/s, 60.6% and 2.52 spikes/s, all outside people. They had been seen before this rule was written, and are not a test of anything here.

**What this does not say.**

- The noise was tried in three forms without a value to fit, and the `gKQ` in two values. Other forms, other values and the two changed together were not tried, as the rule asks.
- The cause of the high rate of the soleus at 50%, and of its low coherence at 10%, is not found.
- That 5 times loses no line of the 36 does not make it a candidate: it wins none either, and the other lines of section 37.12 were not measured with it here.

### 41.8 Why the soleus fires too fast at high force: the sources, the model as it is and the rule, written before the runs (issue #268)

Written on 2026-12-30, before any run with a change. **At half of the maximal torque every S unit of the soleus already fires, at 12.5 spikes/s, and makes 96% of the force of the muscle; no FF unit fires. In people the soleus fires at 8.0 there, and at about 10.7 in a maximal effort.**
This is a diagnosis: no value is chosen, and that none of the hypotheses is the cause is a valid result.

**1. The model as it is.** Version 3 of the profile, the ankle at 0°, the contraction of section 41.6 shortened to 6 s, with the window from 2 to 6 s; the mean of seeds 1 and 2, and seed 1 at 100%. (Corrected on 2026-12-31: this said seeds 1 to 5, but the other thirteen runs had stopped for lack of memory. The five seeds are in section 41.9.) At 50% it gives the 12.5 spikes/s of the long one. The engine is that of release 4.14.0 without the recording of the signals.

| | 10% | 30% | 50% | 100% |
|---|---:|---:|---:|---:|
| units that fire: SOL (of 900) | 484 | 752 | 837 | 900 |
| the same, GM (of 600), GL (of 260) | 184, 78 | 283, 124 | 411, 177 | 600, 260 |
| rate: SOL, GM, GL (spikes/s) | 7.0, 6.9, 6.8 | 9.9, 9.8, 10.0 | 12.5, 11.5, 11.6 | 18.8, 19.1, 19.1 |
| people, the same (Hug et al., 2021) | 7.0, 8.4, 7.7 | 7.8, 10.4, 10.4 | 8.0, 13.0, 11.6 | – |
| force of the tendon: SOL, GM, GL (N) | 220, 31, 14 | 672, 95, 43 | 1046, 191, 88 | 1710, 656, 301 |
| of the maximal force of its units, SOL and GM | 0.11, 0.03 | 0.34, 0.08 | 0.53, 0.16 | 0.87, 0.61 |
| units of the SOL that fire: S, FR, FF | 60, 0, 0% | 94, 0, 0% | 100, 73, 0% | 100, 100, 100% |

- **The rate is too high at the maximum too:** 18.8 spikes/s, against 10.7 ± 2.9 in the maximal effort of Bellemare et al. The error is not of the 50% only.
- **In people the rate of the soleus hardly grows from 10 to 50%, and that of the gastrocnemii does.** In the model the three grow alike, because they have the same motoneurons and the same command.
- **The force against the rate, from the equation of the units and not from a run.** With every unit at one rate the soleus gives half of its maximum at 6.9 spikes/s and each gastrocnemius at 16.1. The S units of the soleus reach it at 3.4 to 5.8, the FR at 6.5 to 12.8 and the FF at 14.0 to 20.4.
  The 28% of the force of the soleus that is not in use at 50%, and the 59% of the GM, belong to FR and FF units.

**2. The sources.** Read in the abstract, except where a section is given.

| what | source | value |
|---|---|---|
| recruitment | Oya et al. (2009, [doi:10.1113/jphysiol.2009.175695](https://doi.org/10.1113/jphysiol.2009.175695)); 42 units of the soleus of 5 people | units are recruited up to near 95% of the maximum; those recruited later fire faster, at the start and at the peak |
| | Hali et al. (2020, [doi:10.1016/j.neuroscience.2019.12.023](https://doi.org/10.1016/j.neuroscience.2019.12.023)); 157 units, ramps up to 100% | the thresholds of the soleus are 41% below those of the GM and 54% below those of the GL |
| rate in a maximal effort | Bellemare et al. (1983, [doi:10.1152/jn.1983.50.6.1380](https://doi.org/10.1152/jn.1983.50.6.1380)); soleus, 4 people | 10.7 ± 2.9 spikes/s |
| force against the rate | Macefield et al. (1996, [doi:10.1152/jn.1996.75.6.2509](https://doi.org/10.1152/jn.1996.75.6.2509)); 13 units of the toe extensors | half of the force at 9.6 ± 0.6 (SE) Hz, lower in the slower units. No source of single units of the triceps surae was found |
| contraction time | Vandervoort and McComas (1983), section 28.1 | SOL 156.5 ± 14.7 ms, GM 113.7 ± 19.6, GL 100.0 ± 10.8; the model has 139.0, 79.5 and 70.5 |
| rates by the level | Hug et al. (2021), section 41.6 | the table above |

**3. The changes.** One at a time, on version 3, and each with a value fixed here. None is a proposal for the profile.

| change | what it does | hypothesis |
|---|---|---|
| R1.5 | the threshold of every motoneuron of the soleus, over the lowest one (12.35 mV), times 1.5: the last unit goes from 20.9 to 25.2 mV | 1, recruitment too early: predicts a lower rate |
| R0.5 | the same, times 0.5: 16.6 mV | the opposite of 1: the strong units come earlier and take the force |
| T | `TAU_FORCE` times 1.126 in the soleus, 1.430 in the GM and 1.418 in the GL, the contraction times of people over those of the model | 2, the twitches add up too little |
| D0.8, D0.65 | the synapses of the command on the soleus times 0.8 and 0.65, those on the gastrocnemii as they are | 3, the share of the command among the muscles |
| K | `gKQ` of the S units of the soleus at 9 times the original value, in place of 6 | 4, added from point 1: the S units go on speeding up after they have little force to give |

- For each change the maximal torque is found again, as the highest over the rates of the command (75 to 200 spikes/s in steps of 25, seed 1), and the command of 50% of *that* maximum, in seed 1, within 0.75 points. Then seeds 2 to 5.
- A change that needs a new equation is not tried. The ratio of the tetanus to the twitch, which sets the shape of the curve, is a constant in the engine.

**4. What decides.** The median rate of the soleus at 50% in each seed. It has to fall by 2.1 spikes/s to reach the fastest person (10.4).

- *Kept:* it falls by 1.1 or more, half of the way, in the five seeds. *Enough alone:* the median of the seeds is between 6.4 and 10.4.
- *Discarded:* it falls by less, or rises.
- Two values of one change count as one hypothesis: it is kept if one of them is.
- *Told, and not judged:* the maximal torque beside the 89 to 114 N·m estimated in people, the rate at the maximum beside 10.7, the rates of the GM and the GL beside people, and the force of each muscle.
- A hypothesis that is kept is also run at 10 and 30%, to see what it takes out of people there.

**5. When it stops.** The changes run once, and no value is added after a result is seen. If more than one is kept, they are not combined here: the combination belongs to the rule of the next version of the profile (issue #269). The profile, the published scenarios and the engine do not change.
The threshold and the synapses touch the reflex, and `gKQ` the ΔF: what each would cost there is said, and measured only if the maintainer wants the correction. The rate at which a unit starts to fire belongs to issue #260. No measure of the gate is used, and the sources reserved in section 42.2 stay closed.

### 41.9 Why the soleus fires too fast at high force: the result (issue #268)

Runs of 2026-12-31, by the rule of section 41.8, seeds 1 to 5. **One change of the six is kept: the command to the soleus times 0.65. It takes 1.6 spikes/s off the rate of the soleus at 50%, half of the way to the fastest person and a third of the way to the median, and is not enough alone. It is kept only with the correction of point 2.
A wider or a narrower recruitment changes nothing, the longer twitches almost nothing, and the stronger `gKQ` and the command times 0.8 stay below the cut.**

**1. The model as it is, in the five seeds.** The table of section 41.8 has two. With five the medians are the same within 0.1 spikes/s and 4 units: 488, 750, 834 and 900 units of the SOL
at 10, 30, 50 and 100%, at 7.0, 10.0, 12.6 and 18.8 spikes/s; 183, 281, 409 and 600 of the GM, at 7.0, 9.9, 11.5 and 19.1; 78, 122, 177 and 260 of the GL, at 6.9, 9.9, 11.6 and 19.1. Nothing said there changes.

**2. A correction to the reading of the rule.** The rule finds the maximal torque of each change again, with commands up to 200 spikes/s. The 12.5 spikes/s of the model as it is came from the maximal torque of the gate, 111.8 N·m, taken at 100 spikes/s, the lowest
command that recruits the whole pool. At 200 spikes/s it is 123.4 N·m, so half of the maximum was a harder contraction in the changes than in the model that they are compared with. The model as it is was run again by the procedure of the changes, after the first changes were seen, and gives 13.3 spikes/s.
The fall below is against it. Against the 12.5, the fall of D0.65 is 0.8 to 0.9 and no change is kept: the table has both.

| at 50% of its own maximum | rate of the SOL (spikes/s) | fall in the five seeds | the same, against 12.5 | GM, GL (spikes/s) | active: SOL, GM, GL | force of the SOL, GM, GL (N) | maximal torque (N·m); rate of the SOL there |
|---|---:|---:|---:|---:|---:|---:|---:|
| people | 8.0 (6.4–10.4) | | | 13.0, 11.6 | | | 89 to 114, estimated; 10.7 |
| the model as it is | 13.28 | | | 12.1, 12.2 | 848, 442, 191 | 1120, 228, 105 | 123.4; 23.2 |
| R1.5 | 13.33 | −0.08 to −0.03 | −0.8 | 12.6, 12.6 | 826, 477, 205 | 1039, 270, 124 | 121.7; 22.4 |
| R0.5 | 13.21 | 0.04 to 0.09 | −0.6 | 11.5, 11.5 | 876, 405, 175 | 1235, 186, 86 | 124.7; 24.0 |
| T | 13.00 | 0.23 to 0.30 | −0.4 | 11.8, 11.8 | 842, 428, 185 | 1143, 250, 115 | 127.3; 23.2 |
| D0.8 | 12.57 | 0.68 to 0.75 | 0.0 | 12.7, 12.7 | 835, 479, 208 | 1047, 277, 128 | 122.2; 21.8 |
| **D0.65** | **11.68** | **1.55 to 1.63** | 0.8 to 0.9 | 13.3, 13.3 | 822, 503, 218 | 951, 320, 147 | 120.6; 20.5 |
| K | 12.68 | 0.57 to 0.63 | −0.1 | 12.1, 12.2 | 849, 446, 195 | 1120, 236, 108 | 123.1; 21.6 |

Taken the other way, every maximum at 100 spikes/s and the rate at half of it interpolated in seed 1, D0.65 is again the furthest: 12.7 in the model as it is, 12.6 with T, 12.4 with R1.5, 12.1 with K, 11.7 with D0.8 and 10.8 with D0.65. R0.5 has no run that low.

**3. What each hypothesis leaves.**

- **1, the recruitment: discarded.** Moving the thresholds only changes who fires: with R1.5 half of the FR units go silent at 50% and with R0.5 half of the FF fire, and the command that is found again brings the rate back.
- **2, the twitches: discarded.** Longer twitches add up more, but so do those of the maximum, and half of it asks for almost the same rate. They also take the maximal torque further above people.
- **3, the share of the command: kept, and a part.** With less command the soleus gives 67% of the tendon force of the three muscles, against 77%, and the GM goes to 13.3 spikes/s, beside the 13.0 of people. At 10 and 30% the three muscles stay inside people:

| rate (spikes/s) | SOL, 10% | GM, 10% | GL, 10% | SOL, 30% | GM, 30% | GL, 30% |
|---|---:|---:|---:|---:|---:|---:|
| people, median and range | 7.0 (5.9–8.6) | 8.4 (6.5–10.1) | 7.7 (5.4–10.3) | 7.8 (5.5–10.3) | 10.4 (8.8–12.2) | 10.4 (7.6–12.7) |
| the model as it is, by the same procedure | 7.3 | 7.2 | 7.3 | 10.3 | 10.3 | 10.3 |
| D0.65 | 6.8 | 8.4 | 8.5 | 9.6 | 11.3 | 11.3 |

- **4, the `gKQ` of the S units: discarded,** at half of the cut. It is also the value that already costs ΔF (section 41.7).

**4. How much is missing.** From the equation of the units and not from a run: with the units that are active at 50%, each at 8.0/13.3 of its rate, the soleus would give 842 N in place of 1110, and the two gastrocnemii would have to give 1.7 times what they give. At 10.4 spikes/s, the
fastest person, 1.3 times. Starting from D0.65, 1.35 and 1.1 times. So the soleus of the model fires fast because, at half of the torque, too much of it is asked from the soleus and all its S units are already in. No source of the share of the torque among the three muscles in people was read here.

**5. What a correction would touch.** The share of the command is a value of the scenario: it needs no equation and no change of the engine. It does not reach the reflexes at rest. It moves every command and every line of the voluntary contraction, among them the coherence between the muscles, and it was not checked against them.
It goes to the list of the next version of the profile (issue #269) as a direction with one value tried, and not as a value (version 5 took it, with two other changes: section 37.15). D0.65 is not chosen: no value between or below was run, and the rule adds none.

### 41.10 The rate at which the units of the soleus start: what the model lacks, the sources and the rule, written before the runs (issue #260)

Written on 2026-12-31, before any run with a change. **In people the units recruited later tend to start faster, clearly in the GM and weakly in the soleus. In the model they do not. The weight of the command on each unit cannot give that in a ramp, whatever the unit; it needs a property of the unit itself.**
The rule below tries one, the afterhyperpolarization along the slow units. That it does not reach people is a valid result.

**1. The measure itself.** The units of Hug et al. (2021, section 15), and version 3 in the trapezoids of section 37.12, seeds 1 to 5, both by `pyremoto.recruitment`: the mean of the first three intervals.

| Rate at recruitment (spikes/s) by the threshold of the unit, in % of the maximum; medians, people / version 3 (units of the people) | SOL | GM |
|---|---|---|
| ramp to 10%: 0–3% | 5.0 / 5.8 (9) | 6.7 / 5.9 (65) |
| 3–5% | 5.1 / 5.9 (6) | 5.9 / 6.0 (22) |
| 5–10% | 6.5 / 5.7 (25) | 6.3 / 5.7 (65) |
| ramp to 30%: 0–3% | 6.2 / 6.4 (7) | 7.4 / 6.4 (12) |
| 3–5% | fewer than 5 units | 7.1 / 6.5 (15) |
| 5–10% | 6.2 / 6.4 (5) | 6.9 / 6.4 (35) |
| 10–15% | 6.3 / 6.4 (6) | 7.6 / 6.4 (36) |
| 15–20% | 6.9 / 6.3 (10) | 8.4 / 6.4 (49) |
| 20–25% | 6.9 / 6.1 (15) | 9.1 / 6.2 (41) |
| 25–30% | **5.7** / 5.7 (5) | 8.1 / 6.2 (26) |
| ramp to 50%: 10–15% | fewer than 5 units | **9.4** / 6.9 (8) |
| 15–20% | 6.8 / 6.8 (5) | 7.8 / 6.8 (22) |
| 20–25% | 7.9 / 6.7 (9) | 7.5 / 6.7 (13) |
| 25–30% | 7.6 / 6.7 (10) | 9.2 / 6.7 (22) |
| 30–40% | 8.2 / 6.6 (5) | 9.1 / 6.5 (37) |
| 40–50% | 8.4 / 6.1 (18) | 9.4 / 5.9 (19) |

| Slope of the rate against the threshold, within one ramp (spikes/s per %) | people: median (positive, of the people with a slope) | version 3 |
|---|---|---:|
| SOL, 10, 30 and 50% | +0.034 (3 of 3), +0.026 (**2 of 4**), +0.043 (3 of 4) | −0.017, −0.009, −0.011 |
| GM, 10, 30 and 50% | −0.017 (**1 of 5**), +0.013 (5 of 6), +0.035 (6 of 6) | −0.010, −0.007, −0.020 |

- **The growth with the threshold is a tendency of the medians, and not of every person or band.** It is clear in the GM at 30 and 50%, weak in the soleus, and absent in the GM at 10%. The bands in bold go against it.
- Six people, and few units of the soleus: the medians by band are a direction, and not a target.
- *Corrected on 2026-12-31, with no result of the runs seen:* the first text of this section (commit `d04ecf9e`) left out five bands and the ramp to 10%, among them those in bold, and said that every later unit starts faster. The conditions and what decides did not change.
- The ramp is not the cause: it lasts 5.3 to 5.6 s in the medians of the people, and 5 s in the model.
- The growth that version 3 has, from 5.8 to 6.8 spikes/s between the ramps to 10 and 50%, is in units of the same threshold: it comes from the faster ramp.
- The force of the model rises late: in the ramp to 50% it is at 8% of the maximum when half of the time is gone, and that of the people was asked to rise in a line. It is told, and not corrected here.

**2. What each unit has when it starts.** The same runs, with a copy of the engine that writes, at each spike, the conductance of the excitation on the dendrite, of `gKQ` and of the persistent calcium (means of 100 ms). It gives the same results as the runs of section 37.12, and is not in the repository. Medians of the first and of the last sixth of the units of
the SOL recruited up to 0.5 s before the end of the ramp; the GM gives the same within 6%.

| | ramp to 10% | 30% | 50% |
|---|---:|---:|---:|
| rate at recruitment (spikes/s) | 5.8 → 5.8 | 6.4 → 6.3 | 6.8 → 6.6 |
| excitation at the first spike (µS) | 0.085 → 0.138 | 0.089 → 0.217 | 0.093 → 0.293 |
| how fast it grows, in % of itself in a second | 38 → 23 | 59 → 23 | 79 → 26 |
| `gKQ` at the fourth spike (µS) | 0.42 → 0.44 | 0.51 → 0.53 | 0.59 → 0.60 |
| persistent calcium at the first spike (µS) | 0.058 → 0.081 | 0.056 → 0.100 | 0.054 → 0.117 |

- **The excitation grows three times more slowly, for its size, in the last units.** In a ramp that starts from zero, what a unit gets is *w·r·t* and it starts when that reaches its need, so the growth over the need is 1/*t*: the weight *w* is not in it. A command that is stronger on the late units recruits them earlier, and does not make them start
  faster for the same time of recruitment. This is an account of the equation, and the measured 79 and 26% are the 75 and 25% that it gives at 1.3 and 4.0 s of ramp.
- **The two things that grow along the pool hold the rate level, and no more.** `gKQ` closes faster in the later S units (`BETA` from 0.025 to 0.0375 ms⁻¹) and the persistent calcium is stronger. Alone, that made a later unit start faster (section 15.1); in the ramp the slower growth of the excitation cancels it.

**3. The sources.** Read in the abstract, found in PubMed.

| candidate | source | what it says | what is done |
|---|---|---|---|
| later units start faster | Oya et al. (2009, [doi:10.1113/jphysiol.2009.175695](https://doi.org/10.1113/jphysiol.2009.175695)); soleus, 42 units of 5 people | those recruited late start faster and reach a higher peak; the authors relate it to an intrinsic property other than the persistent inward currents | the direction |
| the command on the late units | Binder et al. (1998, [doi:10.1152/jn.1998.80.1.241](https://doi.org/10.1152/jn.1998.80.1.241)), Powers et al. (1993, [doi:10.1152/jn.1993.70.4.1460](https://doi.org/10.1152/jn.1993.70.4.1460)); cat, triceps surae | the pyramidal tract and the red nucleus give more current to the fast motoneurons than to the slow ones | **not tried:** point 2 |
| the persistent current along the pool | Oya et al. (2009) | not the cause | not tried; `gammaCa` is one value for the pool |
| the afterhyperpolarization along the pool | Bakels and Kernell (1993, [doi:10.1113/jphysiol.1993.sp019596](https://doi.org/10.1113/jphysiol.1993.sp019596)); rat; Cope et al. (1986, [doi:10.1152/jn.1986.55.6.1202](https://doi.org/10.1152/jn.1986.55.6.1202)); cat, soleus; Gossen et al. (2003, [doi:10.1113/jphysiol.2003.048132](https://doi.org/10.1113/jphysiol.2003.048132)); people, a muscle of the hand | its duration follows that of the twitch. In the S units of the soleus of the model the twitch goes from 170 to about 130 ms, 1.3 times, and `BETA` already 1.5 times | supports what the model has, and no more |
| | Zwaagstra and Kernell (1980, [doi:10.1016/0304-3940(80)90278-5](https://doi.org/10.1016/0304-3940(80)90278-5)); 76 hindlimb motoneurons of the cat | 55 to 265 ms, 4.8 times, over every type | **tried,** as the widest reading |
| the noise of the command | section 15.1 | less noise raises the start of every unit alike | not tried |
| an inhibition that grows with the force | – | no source with the size of it in the soleus of people was found | not tried |

**4. The conditions.** Only `BETA` of `gKQ` in the S, FR and FF rows of the SOL, the GM and the GL, on version 3. The S units go from *b* to *q·b*, with the same geometric mean as today (0.0306 ms⁻¹), so that the middle of the pool does not change. The FF row stays, and the FR row is the one that gives *q·b* at the last S unit: 0.0820 and 0.1202 in place of 0.05. The engine joins the types at the mean of their rows, so the FR units and the first FF ones close faster too.

| | *q* | `BETA`, first and last S unit (ms⁻¹) |
|---|---:|---:|
| version 3 | 1.5 | 0.025, 0.0375 |
| G2.7 | 2.7, the middle of the other two on a logarithmic scale | 0.0186, 0.0503 |
| G4.8 | 4.8 | 0.0140, 0.0671 |

**5. What decides.** For each condition the maximal torque and the commands of 10, 30 and 50% are found again, as in section 37.12, and the three trapezoids run with seeds 1 to 5.

- *The lines:* the six rates at recruitment of section 37.12, SOL and GM at 10, 30 and 50%. Version 3 has three inside.
- *Ahead* is a condition with more lines inside and none lost. Between two, the one with more lines; then the smaller *q*.
- *Told, and not judged:* the rate by the band of threshold beside point 1, the rate of the plateau of the SOL and the slope of the rate against the force, the maximal torque.
- *What may not be lost,* measured only for a condition ahead: the lines of the voluntary contraction of section 41.7, ΔF of the soleus, and the depression of the H reflex at 1 Hz. A line that leaves people goes to the maintainer with its size.

**6. When it stops.** The two run once. No value is added after a result is seen, and none is taken into the profile here: a condition ahead is a candidate for issue #269. If none is ahead, the limitation stays with its cause. The engine and the published scenarios do not change. The sources reserved in section 42.2 stay closed.

### 41.11 The rate at which the units of the soleus start: the result (issue #260)

Runs of 2026-12-31, by the rule of section 41.10, seeds 1 to 5: 92 minutes for the two conditions, none failed. **G2.7 is ahead: the six lines are inside the range of people, against three with version 3, and none of the lines of the rule is lost. It is a candidate for issue #269 and is not adopted here.
It has a cost outside the lines of the rule: the maximal torque and the plateau rate of the soleus at 50% leave the range of people.** G4.8 has three inside, as version 3, and loses two that version 3 has.

**1. The two conditions.** Medians of the five seeds; † is outside the range of people.

| | people, median range | version 3 | G2.7 | G4.8 |
|---|---:|---:|---:|---:|
| rate at recruitment, SOL, 10% (spikes/s) | 5.1–6.0 | 5.85 | **5.88** | 6.38 † |
| the same, 30% | 6.7–7.9 | 6.35 † | **7.25** | 8.45 † |
| the same, 50% | 5.0–8.6 | 6.64 | **7.85** | 9.41 † |
| rate at recruitment, GM, 10% | 5.7–7.5 | 5.91 | **5.95** | 6.47 |
| the same, 30% | 6.4–9.0 | 6.37 † | **7.22** | 8.39 |
| the same, 50% | 7.0–10.0 | 6.67 † | **7.83** | 9.41 |
| **lines inside, of six** | | **3** | **6** | **3** |
| plateau rate, SOL, 10, 30 and 50% | 5.6–8.6, 7.2–9.6, 7.9–10.0 | 7.09, 7.90, 8.70 | 6.85, 8.99, 10.33 † | 7.02, 10.37 †, 12.78 † |
| slope of the rate against the force, SOL, 10, 30 and 50% (spikes/s per % of the maximum) | 0.13–0.68, 0.19–0.38, 0.15–0.45 | 0.393, 0.245, 0.201 | 0.396, 0.256, 0.247 | 0.420, 0.286, 0.307 |
| the same, GM | 0.45–0.88, 0.26–0.45, 0.22–0.34 | 0.391 †, 0.242 †, 0.202 † | 0.398 †, 0.263, 0.244 | 0.399 †, 0.290, 0.298 |
| maximal torque with the command at 100 spikes/s (N·m) | 89–114 | 111.1 | 116.4 † | 120.0 † |

With G2.7 the six lines are inside in each of the five seeds.

**2. Along the pool.** The slope of the rate at recruitment against the threshold, in spikes/s per % of the maximum:

| | SOL, 10, 30 and 50% | GM, 10, 30 and 50% |
|---|---:|---:|
| people | 0.034, 0.026, 0.043 | −0.017, 0.013, 0.035 |
| version 3 | −0.017, −0.009, −0.011 | −0.010, −0.007, −0.020 |
| G2.7 | 0.178, 0.077, 0.046 | 0.188, 0.079, 0.028 |
| G4.8 | 0.332, 0.150, 0.095 | 0.329, 0.152, 0.076 |

At 50% G2.7 has the slope of people. At 10 and 30% it is three to five times theirs in the SOL, and in the GM people have almost none. So the medians are inside, but the shape is right only at the highest level. In the ramp to 50% the units of the SOL start at 6.1 spikes/s below 3% of the maximum and at 7.9 from 30 to 40%, and at 7.3 from 40 to 50%;
those of the GM at 6.1, 7.8 and 6.7. The last band comes down in every condition, version 3 among them (6.1 and 5.9 there), and why was not looked for.

**3. What may not be lost.** Measured only for G2.7, as the rule says, seeds 1 to 5.

| | people | version 3 | G2.7 |
|---|---:|---:|---:|
| lines of the voluntary contraction inside (section 41.7), of 36 | | 30 | 31 |
| the same, inside the quartiles | | 11 | 12 |
| SD of the force at 10% (% of the maximum) | 0.092–0.200 | 0.213 † | 0.195 |
| rate of the SOL at 50% of the maximum (spikes/s) | 6.4–10.4 | 12.58 † | 12.69 † |
| ΔF of the soleus, 12 largest (spikes/s) | 1.82, the lowest person | 0.70 † | 1.02 † |
| depression of the H reflex at 1 Hz (%) | 57 | 44.9 | 44.9 |
| maximal torque in the posture of those lines (N·m) | 89–114 | 111.8 | 117.0 † |

- **No line is lost and one enters,** the SD of the force at 10%. It is close to the limit: 0.177 to 0.213 in the seeds. The other five that are outside with version 3 stay outside.
- **ΔF rises a little** and stays below every person: 0.93 to 1.17 in the seeds.
- **The H reflex does not change at all.** The depression is the same in every seed, digit by digit, and so is the curve of the reflex. A unit at rest fires once for each stimulus, and `gKQ` acts only after a spike.
- **It does not help the rate of the soleus at high force** (section 41.9): 12.69 against 12.58 spikes/s.

**4. The cost.** The later S units fire faster, and the maximal torque goes up by 5 N·m, to 2 to 3 N·m above the highest person, and the plateau of the SOL at 50% goes from 8.70 to 10.33 spikes/s, against 10.0 in the fastest person. The two were told and not judged by the rule of section 41.10. The rule of issue #269 (section 37.13) does judge them,
so G2.7 alone cannot pass it. A smaller share of the command to the soleus (section 41.9) lowers both, and the two together are one of the sets of that rule. *Later:* version 5 of the profile has both, with the wider thresholds of section 14.8, and a maximal torque of 119.5 N·m (section 37.15).

**5. What this says of the cause.** The runs agree with the account of section 41.10, point 2: the later units need an afterhyperpolarization that is faster than version 3 gives them, to pay for the slower growth of their excitation. A ratio of 2.7 between the last and the first S unit pays for it at 50%, and too much at low force. The ratio is inside what was measured in animals,
and no measure of it in the soleus of people was found. No profile, no scenario and no result of the simulator changes.
