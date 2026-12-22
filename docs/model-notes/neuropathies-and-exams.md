# The neuropathies and the exams of the nerve

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- Each exam is blind to some lesions. The latencies see the mean velocity and the loss of units, the
  size of the M wave sees the reinnervation first, and the block and the spread of the velocities
  hardly show (section 16).
- From those exams the inference recovers the mean velocity, the reinnervation in part and the loss
  less. The block and the spread of the velocities are not recovered, and their intervals say so
  (section 18).
- The unequal reinnervation gives units of very different sizes, as in motor neuron disease, with
  nearly the mean size of the uniform rule (section 19).
- With a block limited to a stretch of the nerve, two points of stimulus show it as in the clinic; the
  block along the whole axon acts at every point (section 27).
- At 34 °C the node of Ranvier gives the excitability below threshold of the people it was fitted to,
  and too little superexcitability in the motor axon (section 29).
- None of the methods that estimate the number of motor units gives the number of the model, and with
  reinnervation they hide part of the loss (section 31).

**What it changes for who uses the model**

- The inference was tested on simulated exams only. It is not a diagnosis: the amplitudes of the model
  are not calibrated against those of one person (section 18).
- To compare the node with an exam, set its temperature: the parameters are written at 36 °C and the
  fit was made on nerves at 34 °C (section 29).
- The rate of the fasciculations is an input, and not a prediction (section 30).

## 16. Which parameter of a neuropathy each exam of the ankle sees

**What is asked (issue #131), before parameters are inferred from exams (issue #112).** Which
parameter of a disease moves which measure of the exams of the ankle, over the whole range of all of
them at once, and which parameter no measure sees: a measure that does not move with a parameter
cannot tell its value. The method is a global sensitivity analysis: the screening of Morris (1991)
and the variance-based indices of Sobol, from `pyremoto.sensitivity` (numpy only), on runs of
`remoto sweep --design` (issue #121). `python/examples/disease_sensitivity.py` regenerates every
number below.

- **The exams**, two scenarios built from `projectfr-h-reflex-m-wave`. `cmap`: a supramaximal pulse
  (25 mA, 1 ms) at 5 ms on the posterior tibial and on the common peroneal nerve, with the
  motoneurons of the tibialis anterior switched on, 70 ms: the M wave of the soleus and that of the
  tibialis anterior. `h`: the H reflex of the soleus alone, 20 mA on the posterior tibial nerve,
  above the threshold of every Ia afferent, with the thresholds of the motor axons of the soleus
  raised to 1000 mA, 200 ms. In ReMoto the threshold of the reflex is not below that of the M wave
  (section 14), and with slow axons the M wave would overlap the reflex; here no M wave comes with
  it. Each response is measured from the pulse to the end of the run on `emg-bruto`: `latency`,
  `duration`, `amp` and `area` of the first phase, and `p2p`.
- **The parameters**, each the same in the soleus and in the tibialis anterior:

| Parameter | Range | Source of the range |
|---|---|---|
| `loss`: the fraction of the motoneurons lost, from the largest one (`motoneuronLoss`, issue #80) | 0 to 0.9 | 0 to 100% in the model of loss and collateral reinnervation of Sleutjes et al. (2023, J Neural Eng, doi:10.1088/1741-2552/acfe9d), cut at 90% so that units remain |
| `reinnervation`: the fraction of the fibres of the lost units that the others adopt (issue #91) | 0 to 1 | the same |
| `velocity_mean` and `velocity_sd`: the truncated Gaussian of the velocities of the motor axons (issue #86), truncated at 5 and 53 m/s | 13 to 48.5 m/s; 3.3 to 7.5 m/s | from the healthy subject to the slowest of the three of the `aidp-*` scenarios (Cardoso de Oliveira, Watanabe and Kohn, 2022) |
| `block`: the fraction of the axons that remain that is blocked, from the slowest one | 0 to 0.65 | the subject with the block (`aidp-*-s2`) of the same study |

  The block is counted over the axons that remain, as an exam sees it, and the run gets
  `axonConductionBlock` = `block` × (1 − `loss`). The block of the scenario counts over the whole pool
  from the slowest axon, which is that of the smallest unit, and the loss takes the largest units, so
  over the whole pool a loss and a block that together reach 1 leave no unit: with both over the
  whole pool, 48 of the 120 runs of a first screening of Morris had no response.
- **The seed** is a factor of the Sobol design, drawn from 1 to 1,000,000, so its total index is
  the share of the variance that comes from the draws of the run.
- **The runs.** Morris: 20 trajectories of 6 runs on a grid of 4 levels, seeds 1 to 20. Sobol:
  n = 256 rows in each of the two matrices, 6 factors with the seed, 2,048 runs per exam, drawn
  pseudo-randomly from the seed 131; intervals from 1,000 bootstrap resamples. Step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from
  `f59877e8`. Every run had a response. Across the runs the latency of the M wave of the soleus went
  from 4.95 to 14.80 ms (5th to 95th percentile) and its amplitude from 0.88 to 6.54 mV; the latency
  of the H reflex from 27.8 to 66.2 ms.

**The total Sobol indices**: the share of the variance of the measure in which the parameter takes
part, alone or with others, with the 95% interval.

| Measure | loss | reinnervation | velocity mean | velocity sd | block | seed |
|---|---|---|---|---|---|---|
| M wave, soleus: latency | 0.23 [0.17, 0.30] | 0.00 [0.00, 0.00] | 0.88 [0.73, 1.04] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| M wave, soleus: duration | 0.32 [0.19, 0.50] | 0.00 [0.00, 0.00] | 0.78 [0.55, 1.09] | 0.05 [0.03, 0.08] | 0.06 [0.04, 0.09] | 0.00 [0.00, 0.00] |
| M wave, soleus: amp | 0.17 [0.13, 0.22] | 0.65 [0.53, 0.79] | 0.32 [0.25, 0.39] | 0.03 [0.02, 0.04] | 0.06 [0.04, 0.08] | 0.00 [0.00, 0.00] |
| M wave, soleus: area | 0.16 [0.13, 0.21] | 0.79 [0.66, 0.94] | 0.14 [0.11, 0.18] | 0.01 [0.01, 0.02] | 0.10 [0.08, 0.13] | 0.00 [0.00, 0.00] |
| M wave, soleus: p2p | 0.17 [0.13, 0.21] | 0.68 [0.56, 0.81] | 0.28 [0.22, 0.35] | 0.02 [0.02, 0.03] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: latency | 0.22 [0.16, 0.29] | 0.00 [0.00, 0.00] | 0.89 [0.74, 1.05] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: duration | 0.49 [0.34, 0.67] | 0.00 [0.00, 0.00] | 0.68 [0.48, 0.89] | 0.06 [0.04, 0.10] | 0.06 [0.04, 0.08] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: amp | 0.24 [0.19, 0.30] | 0.76 [0.63, 0.90] | 0.23 [0.18, 0.28] | 0.02 [0.01, 0.02] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: area | 0.22 [0.17, 0.28] | 0.88 [0.74, 1.04] | 0.08 [0.06, 0.11] | 0.01 [0.00, 0.01] | 0.10 [0.08, 0.13] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: p2p | 0.23 [0.17, 0.31] | 0.82 [0.67, 0.98] | 0.19 [0.15, 0.24] | 0.01 [0.01, 0.02] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| H reflex, soleus: latency | 0.22 [0.15, 0.29] | 0.00 [0.00, 0.00] | 0.89 [0.74, 1.06] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| H reflex, soleus: duration | 0.70 [0.55, 0.87] | 0.00 [0.00, 0.00] | 0.86 [0.71, 1.05] | 0.31 [0.22, 0.44] | 0.06 [0.04, 0.09] | 0.05 [0.00, 0.12] |
| H reflex, soleus: amp | 0.17 [0.13, 0.22] | 0.46 [0.35, 0.58] | 0.58 [0.47, 0.71] | 0.08 [0.06, 0.11] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] |
| H reflex, soleus: area | 0.15 [0.11, 0.19] | 0.55 [0.43, 0.67] | 0.54 [0.43, 0.67] | 0.06 [0.04, 0.10] | 0.03 [0.02, 0.04] | 0.00 [0.00, 0.00] |
| H reflex, soleus: p2p | 0.15 [0.12, 0.19] | 0.50 [0.38, 0.63] | 0.57 [0.46, 0.70] | 0.07 [0.05, 0.09] | 0.02 [0.01, 0.03] | 0.00 [0.00, 0.00] |

**What each measure sees.** The screening of Morris ranks the parameters in the same order (the mean
absolute elementary effect over the whole range: in the M wave of the soleus, 4.3 mV of amplitude
for the reinnervation, 2.4 for the mean velocity, 2.2 for the loss, 0.9 for the block and 0.4 for the
spread of the velocities).

1. **The latencies** of the three responses see the mean velocity (0.88 and 0.89) and the loss (0.22
   and 0.23), which takes the largest units, whose axons are the fastest. The sum above 1 is an
   interaction: how much the loss delays the response depends on how slow the axons that remain are.
   The reinnervation does not move them at all (its runs give the same latency to the last digit),
   nor does the block (0.00: it takes the slowest axons, and the latency is that of the fastest; at
   most 0.10 ms).
2. **The size of the M waves** (amplitude, area, peak to peak) sees the reinnervation first (0.65 to
   0.88), then the loss (0.16 to 0.24) and the mean velocity (0.08 to 0.32: slower and more
   dispersed potentials cancel each other in part). The block weighs little (0.06 to 0.10), because
   the axons it blocks first are those of the smallest units, whose potentials are the smallest.
   **The size of the H reflex** sees the reinnervation and the mean velocity about equally (0.46 to
   0.58), the loss less (0.15 to 0.17), and the block hardly (0.01 to 0.03).
3. **The durations** see the mean velocity and the loss. The duration of the H reflex is the only
   measure that sees the spread of the velocities (0.31 [0.22, 0.44]); elsewhere it stays at 0.08 or
   below.

**What no measure sees.**

- **The seed.** The M waves are the same with any seed, bit for bit: swapping the seed changed none of
  the 256 runs of the design. The H reflex changes with it a little: a total index of 0.00 in all
  but its duration (0.05 [0.00, 0.12]). The noise of a run hides no parameter in these exams, and a
  run per set of parameters is enough to measure them.
- **None of the five parameters is unseen by every measure, but each exam is blind to some.** The
  reinnervation is unseen by every latency and duration (exactly), the block by every latency, and
  the spread of the velocities by everything but the duration of the H reflex. The block is the
  weakest of the five: at most 0.10 in any measure, in the area of the M waves, where the
  reinnervation weighs about eight times more. With these exams, an inference (issue
  #112) can expect the mean velocity from the latencies and the reinnervation from the size of the
  responses, but will have little to say about the block and the spread of the velocities.

**What this does not show.**

- **The first-order indices are not precise at n = 256.** For the latencies and the durations, the
  interval of the first-order index of the mean velocity spans ±0.5 to ±1 and its estimate passes 1:
  the estimator of Saltelli et al. (2010) against measures with a long tail (the latency of the H
  reflex reaches 103 ms). `report.md` gives them with their intervals; the reading above rests on
  the total indices (Jansen, 1999), whose intervals are within ±0.3.
- **The block of ReMoto is along the whole axon**, not at a site, so a distal and a proximal pulse see
  the same block, and the comparison that defines a conduction block in an exam (the amplitude lost
  between the two) cannot be made. Here the block only appears as the loss of the smallest units.
- The Ia afferents keep their velocities, as in the `aidp-*` scenarios; slower afferents would delay
  the H reflex too. The reflex is that of the full Ia volley, without M wave or collision, and not
  the largest reflex of a recruitment curve. The F wave did not exist in ReMoto when this was run (it
  is an option since issue #125, section 20).
- The ranges of the velocities and of the block come from three subjects, and those of the loss and
  of the reinnervation from a model, not from patients. The sampling is pseudo-random, not a
  quasi-random sequence, which would give the same precision with fewer runs.

## 18. The parameters of a neuropathy from the exams of the ankle: inference and its recovery test

**What is asked (issue #112).** From the measures of the exam of one person, the parameters of
ReMoto that explain them, with their uncertainty. Before any real exam, the recovery test: on runs
whose parameters are known, with the noise of an exam added, the inference has to give the
parameters back, with intervals that hold the true value as often as they say. The library is
`pyremoto.inference` (numpy only); `python/examples/disease_inference.py` regenerates every number
below.

- **The method**: Bayesian inference with a surrogate of ReMoto, not neural posterior estimation.
  A neural network learns the logarithm of each measure as a function of the parameters, from runs
  of ReMoto. The posterior of an exam is a bank of draws of the prior, reweighted by the likelihood of
  its measures (importance sampling), with a uniform prior over the ranges. The likelihood is normal
  on the logarithm of each measure, with the variance of the exam, log(1 + CV²), plus the square of
  the error of the surrogate on runs it did not train on. Why this one: the surrogate answers in
  milliseconds, its error is measured and enters the likelihood, a measure can enter or leave with
  its noise without training again, and numpy is enough. The libraries of neural posterior
  estimation (`sbi`) need PyTorch. The cost: importance sampling from the prior loses efficiency
  when the posterior is narrow (the effective sample size, below), and it suits few parameters, here
  five.
- **The surrogate**: a multilayer perceptron with two hidden layers of 64 tanh units, the
  parameters scaled to [0, 1] and the logarithms of the measures standardized. It is trained by Adam
  (rate 0.003, weight decay 10⁻⁵) on the whole batch for 4,000 epochs, and keeps the weights of the
  epoch with the least error on the last fifth of the runs, held out.
- **The exams and the parameters** are those of section 16: the M waves of the soleus and of the
  tibialis anterior (`cmap`) and the H reflex of the soleus alone (`h`), and `loss`,
  `reinnervation`, `velocity_mean`, `velocity_sd` and `block` over the same ranges, the block
  counted over the axons that remain.
- **The measures and the noise of the exam.** A measure enters only with the coefficient of
  variation of repeated exams of one person, from a study of test-retest: the between-session-test
  coefficients of Kong, Lesser and Gozani (2009, *Biomed Eng Online* 8:33,
  doi:10.1186/1475-925X-8-33, Table 4). That study had 29 people, 25 with symptoms, two sessions 3
  to 7 days apart, each nerve tested twice in a session, the cursors set by the device, and the
  outliers of categories I and II removed. The noise is multiplicative and log-normal: a measure y
  becomes y·exp(σε), with σ² = log(1 + CV²) and ε standard normal.

| Measure | CV | Source (Kong et al., 2009, Table 4) | Error of the surrogate, held out |
|---|---|---|---|
| M wave, soleus: latency | 0.095 | distal motor latency, tibial nerve | 0.008 |
| M wave, soleus: amplitude | 0.236 | CMAP amplitude, tibial nerve | 0.069 |
| M wave, tibialis anterior: latency | 0.081 | distal motor latency, deep peroneal nerve | 0.011 |
| M wave, tibialis anterior: amplitude | 0.187 | CMAP amplitude, deep peroneal nerve | 0.078 |
| H reflex, soleus: latency | 0.038 | mean F-wave latency, tibial nerve, as a stand-in | 0.006 |

  The error of the surrogate is the root mean square of the error of the logarithm (0.01 is about
  1% of the measure). The latency of the H reflex takes the coefficient of the F wave of the same
  nerve, a late response along the nerve and the cord, because that study has no H reflex. The
  amplitude of the H reflex, the durations and the areas have no coefficient from such a study and
  stay out. The study recorded other muscles with another device, so these are the noise of an exam
  of that kind, not of these responses.
- **The runs.** 2,400 rows drawn from the uniform prior (seed 112), each with a seed of its own from
  1 to 1,000,000, every row in both exams: 4,800 runs, every one with all five measures. The first
  2,000 train the surrogate (1,600 trained on, 400 held out; the weights of the epoch 3,950); the
  other 400 are the test, unseen by the surrogate. Step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from
  `34becbb5`; the healthy scenarios have the SHA-256 `e1f9538d6d8a…` (`cmap`) and `639369224085…`
  (`h`) of `Scenario.to_json`, kept whole in `design.json`. The runs took 2 h 36 min, 8 sweeps at a
  time on 8 logical processors, while another campaign ran on the same machine.
- **The test.** Each of the 400 test runs gets the noise of the exam (seed 112), and its posterior
  comes from a bank of 500,000 draws of the prior (seed 112). For each parameter: the coverage of
  the central intervals of 50, 80, 90 and 95%, the share of the cases whose true value falls in
  them, against the band in which 99% of the coverages of 400 cases fall if the posterior is right
  (binomial, normal approximation); the contraction, 1 − the mean posterior variance over the prior
  variance (Schad, Betancourt and Vasishth, 2021, doi:10.1037/met0000275); and the root mean square
  error of the posterior mean, against that of the mean of the prior. The coverages are a form of
  the simulation-based calibration of Talts et al. (2018, arXiv:1804.06788).

| Parameter | Axis of the roadmap | Coverage 0.5 / 0.8 / 0.9 / 0.95 | Contraction | RMS error (prior) |
|---|---|---|---|---|
| `loss` | loss of motoneurons and reinnervation | 0.527 / 0.777 / 0.885 / 0.953 | 0.36 | 0.20 (0.26) |
| `reinnervation` | loss of motoneurons and reinnervation | 0.495 / 0.800 / 0.897 / 0.945 | 0.60 | 0.18 (0.28) |
| `velocity_mean` | demyelination and conduction block | 0.510 / 0.802 / 0.892 / 0.965 | 0.88 | 3.42 (10.1) m/s |
| `velocity_sd` | demyelination and conduction block | 0.485 / 0.795 / 0.895 / 0.927 | 0.04 | 1.20 (1.21) m/s |
| `block` | demyelination and conduction block | 0.530 / 0.830 / 0.912 / 0.958 | 0.04 | 0.18 (0.18) |

The bands of 99%: 0.436 to 0.564 at 0.5, 0.748 to 0.852 at 0.8, 0.861 to 0.939 at 0.9, 0.922 to
0.978 at 0.95.

**What the test shows.**

1. **The intervals are right for all five parameters**: every coverage is in its band, the closest
   to the edge the 95% one of `velocity_sd` (0.927, against 0.922). With the noise of the exam and
   the error of the surrogate in the likelihood, the posterior is neither too narrow nor too wide, in
   the mean over the prior.
2. **The mean velocity is recovered** (contraction 0.88; an error of 3.4 m/s, against 10.1 for the
   mean of the prior), from the three latencies, whose noise is 4 to 10%.
3. **The reinnervation in part (0.60), the loss less (0.36)**, from the amplitudes, whose noise is
   19 to 24%, and for the loss also from the latencies, since it takes the fastest axons. Both are
   better known when the loss is large: in the 118 cases with a loss of 0.6 or more the contraction
   is 0.51 for the loss and 0.75 for the reinnervation; in the 140 below 0.3, 0.26 and 0.45. The
   reinnervation acts on the fibres of the lost units, and with little loss there is little to
   adopt. In the posterior the two are hardly correlated (a median correlation of −0.07 over the
   400 cases, quartiles −0.24 and 0.08, from a bank of 200,000): the latencies see the loss apart
   from the reinnervation (section 16), and with them the two do not trade off along a line as with
   the amplitude alone (issue #112, comment of 13/12).
4. **The spread of the velocities and the block are not recovered** (contraction 0.04, an error
   equal to that of the prior). Section 16 expected it: the spread moves only the duration of the H
   reflex, and the block at most a tenth of the variance of the area of the M waves, neither of them
   among the measures, and the block weighs little in the amplitude next to its noise. The posterior
   of these two is the prior, and the coverages show that it says so.
5. **The effective sample size** of the posteriors is 15,155 in the median, of 500,000 draws; at
   least 67, in a case with a loss of 0.89 and a reinnervation of 0.03, where the posterior is
   narrow (a standard deviation of 0.03 for the loss) and few draws of the prior fall in it. Two of
   the 400 cases have fewer than 300.

**The check in ReMoto.** For the first 50 cases of the test, one row drawn from each posterior
(seed 112 + the case) was run in ReMoto (seed 1 + the case):

| Measure | surrogate − ReMoto | error held out | ReMoto − observed, in sd of the noise | within 1.645 sd |
|---|---|---|---|---|
| M wave, soleus: latency | 0.008 | 0.008 | 1.06 | 0.84 |
| M wave, soleus: amplitude | 0.091 | 0.069 | 1.01 | 0.92 |
| M wave, tibialis anterior: latency | 0.011 | 0.011 | 0.88 | 0.92 |
| M wave, tibialis anterior: amplitude | 0.128 | 0.078 | 1.15 | 0.86 |
| H reflex, soleus: latency | 0.006 | 0.006 | 1.12 | 0.84 |

The first two columns are root mean squares of the difference of the logarithms; the third, of that
difference over the standard deviation of the noise.

- **The runs of the posterior fall where the noise puts the exam**: 0.88 to 1.15 standard deviations
  of the noise, and 84 to 92% within 1.645 of them, where 90% is expected (with 50 cases, a standard
  error of 4 points).
- **The surrogate errs at these rows as on the held-out runs in the latencies, but more in the
  amplitudes**, and its error depends on the loss. On the held-out runs it is 0.03 to 0.04 with a
  loss below 0.3 and 0.10 to 0.12 with 0.6 or more; at the 50 rows drawn, 0.04 below 0.6 and 0.14
  to 0.20 at 0.6 or more (20 rows), where the units left are few and the amplitudes small. The
  likelihood takes one error per measure, too large with a small loss and too small with a large
  one: with the error of those 20 rows, the standard deviation of the likelihood of the amplitude
  of the tibialis anterior would be 0.27, not 0.20. The coverages do not show it: in the 72 cases
  whose posterior mean of the loss is 0.6 or more, every coverage of the five parameters stays in
  its band (bands of 99% for 72 cases). A surrogate whose error depends on where it is, or more runs
  with a large loss, was not tried.
- **Grouped by the true loss instead**, the intervals of the loss hold it less often when it is 0.6
  or more (0.36 / 0.68 / 0.81 / 0.92 in 118 cases, below the band at 0.5, 0.8 and 0.9) and more
  often below 0.6 (0.60 at 0.5, above its band). The coverage of a posterior is owed given the
  measures, not given the true value, and the prior ends at 0.9, near which the posterior pulls
  toward the middle. How much of it is that and how much the error of the surrogate was not
  separated.

**What this does not show.**

- **It is not yet a person.** In simulated data the person and the model are the same. The
  amplitudes of ReMoto are not calibrated against those of a person, so a real exam would enter as
  ratios to a control (issue #112, comment of 13/12), and the data of #94 and #96 are the next step.
- **The noise is borrowed**: that of another device in other muscles, and for the latency of the H
  reflex that of the F wave.
- **The coverages hold in the mean over the uniform prior**, not for each case; the prior of a
  population of patients would be another one. One test of 400 cases: of 20 coverages against bands
  of 99%, one falling out by chance alone has a probability of about 0.18.
- **The point estimate with Optuna** of the comment of 13/12 was not made; the posterior mean and
  its intervals stand in its place.
- **With more measures** the spread and the block might be recovered (the duration of the H reflex
  sees the spread), but those measures have no coefficient of variation from a study of test-retest.

## 19. Unequal reinnervation: the sizes of the units that stay

**What is asked (issue #122).** With the reinnervation of issue #91 every unit that stays adopts
the same share of the fibers of the lost ones, so the units that stay keep the spread of sizes
they had, scaled by one factor. In motor neuron disease the sprouting is unequal: with a marked
loss the units range from units of normal size to units many times larger (Sleutjes et al., 2023,
section 3.3, citing the studies of the number of motor units in ALS), and units of low voltage
persist late in the disease (Carleton and Brown, 1979, J Neurol Neurosurg Psychiatry 42:42,
doi:10.1136/jnnp.42.1.42, abstract read). Here a rule that gives that, and the sizes it gives.

- **The rule** (`reinnervationRule` = `"neighbors"`) is that of the model of motor unit loss and
  collateral reinnervation of Sleutjes, Stikvoort García, van Doorn, Goedee and van den Berg (2023,
  J Neural Eng 20:056039, doi:10.1088/1741-2552/acfe9d, open access, section 2.4, read in full):
  when a unit degenerates, its potential, times the efficacy of the reinnervation, is added to at
  most eight neighbors drawn at random among the units whose territory overlaps its own by more than
  a cut-off; the eight are ranked from the largest to the smallest and take the weights 0.35, 0.35,
  0.1, 0.1, 0.03, 0.03, 0.02 and 0.02. Against the CMAP scans of 49 patients and 22 controls
  (thenar muscles), the plausible values were a cut-off of 40% and an efficacy of 60 to 70%: with
  80%, the largest unit reached 3.6 mV and 34% of the simulations had one above 2 mV, while units
  above 1 mV, and rarely above 2 mV, are what is recorded. In ReMoto the efficacy is the
  reinnervated fraction (`reinnervation`), each lost unit hands that fraction of its maximum to
  eight units that stay, ranked by their maximum, and the draws come from a generator of the
  subject of their own (`JointFactory.adoptedByNeighbors`).
- **Three choices differ from that model.** Every unit that stays is a neighbor: the units of
  ReMoto have a position but no territory, and in that model a cut-off of 50% or more had a
  negligible effect and 40% restricted the reinnervation only once few units remained (its
  figure 4(a)). The lost units hand out their own fibers at once, where that model loses one unit at
  a time, at random, and a unit that had adopted fibers hands them on, with the efficacy again,
  when it is lost; in ReMoto the loss is a fraction, from the largest unit down (issue #80). And no
  fiber is left unadopted for want of a neighbor, so the fibers adopted in all are those of the
  uniform rule.
- **The uniform rule stays the default.** After a partial denervation of the triceps surae of the
  cat, by section of a root, "all MUs increased in size by the same factor", preserving the shape of
  the distribution of their forces (Rafuse, Gordon and Orozco, 1992, J Neurophysiol 68:1261,
  doi:10.1152/jn.1992.68.4.1261, abstract read): the uniform rule is that of a loss at once; the
  rule of the neighbors, that of a progressive disease.
- **The runs.** The soleus of `projectfr-h-reflex-m-wave` (900 motoneurons, at the positions of its
  table `MU_POSITION`, the same with every seed), a run of 1 ms for the table of its motor units,
  with the seeds of the subject 1 to 5, which draw the neighbors. For each seed, the healthy pool
  and the losses 0.1, 0.25, 0.5, 0.75 and 0.9 with the fractions 0.65 (the middle of the
  plausible efficacy of Sleutjes et al.) and 1, with each rule. Engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from the
  branch of the issue; `python/examples/reinnervation_sizes.py` regenerates the table.
- **The measures**, over the units that stay: the factor of each unit (its twitch over that of the
  same unit in the healthy pool); its size at the skin, the amplitude of its MUAP times its
  attenuation to the skin, over the median size of the healthy pool; the largest unit over the sum
  of the sizes of the units that stay, a stand-in for the largest step of a scan of the M wave over
  its maximum (without the cancellation of phases nor the thresholds of the axons); and the mean size
  over that of the healthy pool.

The mean over the five seeds, the smallest and the largest in brackets where the seeds differ (the
uniform rule draws nothing, and the positions are those of the scenario):

| Loss | Units that stay | Fraction | Rule | Adopted nothing | Factor: smallest / median / largest | Size: median / largest | Smaller than the healthy median | Largest over the sum | Mean size |
|---|---:|---|---|---|---|---|---|---|---|
| 0.1 | 810 | 0.65 | uniform | 0 | 1.35 / 1.35 / 1.35 | 1.21 / 19.4 | 0.42 | 0.010 | 1.17 |
| | | | neighbors | 0.42 [0.41, 0.43] | 1 / 1.14 / 5.2 [4.0, 6.2] | 1.09 / 28.2 [24.3, 34.3] | 0.46 | 0.015 | 1.17 |
| | | 1 | uniform | 0 | 1.54 / 1.54 / 1.54 | 1.38 / 22.1 | 0.39 | 0.010 | 1.33 |
| | | | neighbors | 0.42 [0.41, 0.43] | 1 / 1.22 / 7.4 [5.6, 9.0] | 1.19 / 37.8 [30.7, 47.2] | 0.44 | 0.018 | 1.33 |
| 0.25 | 675 | 0.65 | uniform | 0 | 1.83 / 1.83 / 1.83 | 1.43 / 22.7 | 0.40 | 0.013 | 1.32 |
| | | | neighbors | 0.07 [0.06, 0.09] | 1 / 1.57 / 8.1 [6.2, 10.8] | 1.21 / 34.0 [25.2, 52.2] | 0.44 | 0.019 | 1.31 |
| | | 1 | uniform | 0 | 2.28 / 2.28 / 2.28 | 1.78 / 28.2 | 0.32 | 0.013 | 1.64 |
| | | | neighbors | 0.07 [0.06, 0.09] | 1 / 1.88 / 11.9 [9.0, 16.0] | 1.41 / 47.4 [35.1, 74.8] | 0.40 | 0.022 | 1.63 |
| 0.5 | 450 | 0.65 | uniform | 0 | 3.83 / 3.83 / 3.83 | 1.89 / 27.8 | 0.29 | 0.017 | 1.82 |
| | | | neighbors | 0 | 1.13 / 3.19 / 13.9 [10.8, 18.1] | 1.63 / 39.5 [34.1, 43.8] | 0.36 | 0.025 | 1.78 |
| | | 1 | uniform | 0 | 5.36 / 5.36 / 5.36 | 2.64 / 38.9 | 0.18 | 0.017 | 2.54 |
| | | | neighbors | 0 | 1.19 / 4.37 / 20.9 [16.1, 27.3] | 2.22 / 57.5 [49.3, 64.6] | 0.28 | 0.026 | 2.49 |
| 0.75 | 225 | 0.65 | uniform | 0 | 14.5 / 14.5 / 14.5 | 3.75 / 61.4 | 0.10 | 0.036 | 3.84 |
| | | | neighbors | 0 | 3.6 / 11.2 / 32.0 [29.0, 36.1] | 3.15 / 89.3 [69.3, 100.4] | 0.19 | 0.055 | 3.63 |
| | | 1 | uniform | 0 | 21.7 / 21.7 / 21.7 | 5.64 / 92.2 | 0.08 | 0.036 | 5.76 |
| | | | neighbors | 0 | 5.0 / 16.8 / 48.6 [44.0, 54.9] | 4.70 / 135 [104, 152] | 0.13 | 0.056 | 5.44 |
| 0.9 | 90 | 0.65 | uniform | 0 | 80.3 / 80.3 / 80.3 | 11.2 / 117 | 0.01 | 0.065 | 10.1 |
| | | | neighbors | 0 | 24.1 / 53.7 / 161 [149, 179] | 9.58 / 189 [158, 249] | 0.07 | 0.103 | 10.3 |
| | | 1 | uniform | 0 | 123 / 123 / 123 | 17.1 / 180 | 0 | 0.065 | 15.5 |
| | | | neighbors | 0 | 36.6 / 82.1 / 248 [229, 275] | 14.6 / 290 [242, 382] | 0.02 | 0.103 | 15.8 |

**What the measure shows.**

1. **With a small loss, many units stay as they were and a few grow much.** With 10% lost, 42% of
   the units that stay adopt nothing (factor 1), where every unit grows by 1.35 or 1.54 with the
   uniform rule, and the largest factor is 4 to 9; with 25%, 7% adopt nothing. With half the pool
   lost or more every unit adopts something: each lost unit picks eight, and 450 units lost pick
   each unit that stays eight times on average.
2. **With a large loss the factors spread over an order of magnitude**: from 3.6 to 32 (0.75,
   fraction 0.65) and from 24 to 161 (0.9), around a median below the uniform factor, since the
   largest units take the largest shares. In ReMoto the loss takes the largest units first, so the
   units that stay are the small ones and every factor is large: 14.5 for every unit with the
   uniform rule at 0.75.
3. **Units of low voltage persist longer** (Carleton and Brown, 1979): the share of the units that
   stay smaller at the skin than the median unit of the healthy pool is 0.19 against 0.10 at 0.75
   and 0.07 against 0.01 at 0.9 (fraction 0.65).
4. **The largest unit** is larger: 89 times the median unit of the healthy pool against 61 at 0.75,
   189 against 117 at 0.9 (fraction 0.65), and a share of the sum of the sizes 1.5 times that of the
   uniform rule (0.055 against 0.036, 0.103 against 0.065): larger steps in a scan of the M wave.
   In the thenar muscles of the model of Sleutjes et al., where half the units are below 25 µV, the
   largest simulated unit was 1.8 mV (efficacy 60%) and 2.9 mV (70%), at least 72 and 116 times
   that median; the recorded enlarged units reach 1 mV and rarely 2 mV, 40 and 80 times. With the
   fraction 0.65, ReMoto is in that range at 0.75 with the neighbors (89) and below it with the
   uniform rule (61); at 0.9, at its upper end with the uniform rule (117) and beyond it with the
   neighbors (189).
5. **The mean size is that of the uniform rule** to within 6%, as the fibers adopted are the same
   (in force; at the skin the share of each unit depends on its depth). With the fraction 0.65 and
   75% lost it is 3.6 to 3.8 times the healthy mean; in the thenar muscles of 22 patients with ALS,
   whose number of units was 25% of that of the controls on average (67.1 ± 90.6 against
   263.3 ± 116.8), the mean surface potential was 3.75 times that of the controls
   (352.9 ± 328.4 against 94.1 ± 30.3 µV·ms, an area; Wang and Delwaide, 1998, Electroencephalogr
   Clin Neurophysiol 109:36, doi:10.1016/s0924-980x(97)00071-4, abstract read). That fits the
   efficacy of 60 to 70% of Sleutjes et al., and is a property of the fraction, not of the rule.

**What this does not show.**

- **The distribution of the sizes is compared with a model and with means, not with the units of
  patients.** The human studies that give the sizes unit by unit (Hansen and Ballantyne, 1978;
  Carleton and Brown, 1979; the scans of MScanFit) were not read beyond their abstracts, and the
  comparisons above cross muscles (thenar against soleus), measures (amplitude, area, the size at
  the skin of ReMoto) and conditions (the model loses units at random, ReMoto from the largest).
- **The size at the skin** is the amplitude of the MUAP times the attenuation of the unit, not the
  peak to peak of the potential at an electrode, and ignores the shape of the MUAP.
- **The shape of the reinnervated MUAP** (a longer duration, more phases) is another question,
  left out here: the factor scales the amplitude of the MUAP and its twitch, not its shape.
- **No time**: the sprouting is there at once, with no instability of the new end plates and no
  sequence of losses.

## 27. Conduction at two points and a block in a stretch of the axon

**In the clinic, a conduction block is found by comparing two points.** The nerve is stimulated
distally and proximally, and the compound muscle action potential (CMAP) to each is compared: a block
between the points lowers the amplitude and the area of the negative phase of the proximal one and
leaves the distal one whole, and a slowing between them delays the proximal one and lengthens it
(temporal dispersion). In ReMoto each nerve has one point of stimulus, and until now the block of
`axonConductionBlock` held along the whole axon: the velocity of a blocked axon becomes 0, which
`Motoneuron.setLatencies` takes as the minimum of 0.01 m/s, tens of seconds to the end plate.

**The simulation confirms the reading of the code: the block of before acts at every point.**
`AxonSegmentOptionTest` runs `projectfr-h-reflex-m-wave` (its seed, step 0.05 ms, 30 ms) with the
pulse at 40 mA, which recruits every motor axon of the soleus (the M wave is the same from 25 mA up),
and the stimulus at two points of the posterior tibial nerve, which runs 0.8 m from the end plate to
the spinal entry: at 0.2 m from the end plate, the point of the scenario, and at 0.08 m. The M wave is
measured on `emg-bruto-SOL` from 5 to 25 ms with the measures of the runner (`amp`, `area`,
`latency`, `duration`, issue #120). Without a
block it is 5.70 mV at the distal point and 5.13 mV at the proximal one, a ratio of 0.90 (area 0.97,
duration 1.05). With half of the pool blocked along the whole axon, counted from the slowest, it is
4.48 and 4.18 mV: 0.79 and 0.81 of the amplitude without a block. The same axons leave the M wave at
both points, as a loss of axons would. Half of the pool blocked takes only about a fifth of the
amplitude, because the block counts from the slowest axons, those of the S units, and the
potentials of the fast units are the largest (as the description of the scenario says).

**The stretch (`axonSegment`, issue #126).** Per motoneuron pool, `from` and `to` give a stretch of
the nerve in m from the end plate, on the axis of `STIMULUS_END_PLATE` (the spinal entry is at
`STIMULUS_END_PLATE + STIMULUS_SPINAL_ENTRY`), and `velocityFactor`, from above 0 to 1 (1 without it),
the velocity inside the stretch over that of each axon. With the stretch:

- **The blocked axons are blocked only there.** Outside it they conduct at their own velocity, so a
  spike of the stimulus below the stretch reaches the muscle, and one above it does not. A spike of the
  stimulus does not reach the soma across the stretch, nor the spike of the soma the muscle
  (`Motoneuron.isBlockedToSpinal`, `isBlockedToEndPlate`). A way that only touches an end of the stretch
  is not stopped; a stimulus inside it reaches neither side.
- **Every axon of the pool is slower inside the stretch**, by `velocityFactor`. Its latencies add the
  length outside at its velocity and the length inside at the velocity of the stretch, each rounded
  to the step, as before (`AxonSegment.conductionMs`). The velocity of an axon is that of the tables,
  or of `axonVelocityDistribution`, and after `skinTemperature`; the table of motoneuron properties
  shows it, the velocity outside the stretch, also for a blocked axon.
- **What stays as it was.** The afferents have no stretch, and the spike of a soma reaches its
  synapses on the Renshaw cells whatever the stretch, since they are next to the soma. There is one
  stretch per pool, the same for all its axons.

Without the setting nothing changes, bit for bit (the golden masters); the engine version is the same.
A stretch with no block and `velocityFactor` 1 also changes nothing, bit for bit, at both points.

**The two points (`Scenario.move_stimulus` and `two_point_conduction` in `pyremoto`).** The first
moves the point of the stimulus of a nerve along it and keeps its length; the second takes the
`evoked_response` to each point and the distance between them and gives the ratios proximal over
distal of the amplitude, of the area and of the duration, and the velocity between the points,
their distance over the difference of the latencies. With the stretch from 0.12 to 0.16 m, between
the two points of the test:

- **Half of the pool blocked in the stretch**: the distal run is the run without a block, bit for
  bit, and the M wave of the proximal one is that of the block of before, bit for bit, since the same
  axons are blocked and the others conduct as before. The proximal amplitude is 0.73 of the distal
  (a drop of 27%; area 0.73), against 0.90 without a block.
- **Half the velocity in the stretch, no block**: the distal M wave does not change, and the velocity
  between the points falls from 51.4 to 38.6 m/s, 0.75 of it, as `0.12 / (0.08 / v + 0.04 / (v / 2))`
  gives. The proximal amplitude falls by 3.4% (5.13 to 4.96 mV) and its duration grows from 2.71 to
  2.75 ms: with no axon blocked, the dispersion alone lowers it, by the cancellation of the phases of
  the potentials.

These two points are a demonstration on the nerve of the scenario, 0.12 m apart; they are not the
sites of a clinical montage of the soleus, which is usually stimulated at the popliteal fossa only.

**The criteria of the clinic, as reported, and what they say of these numbers.** The 2021 guideline
of the European Academy of Neurology and the Peripheral Nerve Society for chronic inflammatory
demyelinating polyradiculoneuropathy (Van den Bergh et al., 2021, *Eur J Neurol* 28:3556–3583,
also in *J Peripher Nerv Syst*) was not read here: its publisher refused the automated reading. Two
articles on PMC that apply it report its criteria. I. N. van Doorn et al. (2026, *Eur J Neurol*
33:e70726) report a conduction
block as a reduction of at least 30% of the negative-peak CMAP amplitude, proximal against distal (at
least 50% between the axilla and Erb's point), with the tibial nerve excluded; a temporal dispersion
in the tibial nerve as an increase of at least 100% of the CMAP duration, proximal against distal;
and, in the guideline of 2010 (EFNS/PNS; Van den Bergh et al., 2010, *Eur J Neurol* 17:356–363), a
partial conduction block of at least 50%. Mercan et al.
(2025, *Eur J Neurol* 32:e70450) report that the 2021 revision kept a single benchmark of a reduction
above 30%, and argue that a reduction of 30% with a marked dispersion is more likely the cancellation
of phases than a true block. The threshold of the dispersion in the other nerves was not read in a
source.

So, of the numbers above: the soleus is a muscle of the tibial nerve, which the 2021 criterion of
block leaves out; and half of the pool blocked between the points, from the slowest axon, gives a
drop of 27%, below the 30% of that criterion, because the slowest units carry little of the
amplitude; a block that reaches it would need a larger fraction of the pool (not measured here).
No default of the model was changed.

## 29. Threshold tracking: the excitability of the node of Ranvier

**What is asked (issue #128).** The node of Ranvier at the point of the stimulus (`AxonNode`,
`thresholdModel` "node") has the parameters of Howells, Trevillion, Bostock and Burke (2012, *J
Physiol* 590:1625–1640, PMC3413487), who fitted the model of the human axon of Bostock to the
recordings of the median nerve of 10 people. Two questions: does the node of ReMoto, rebuilt from the
tables and from an appendix whose equations are cut in the published version, give what those people
gave; and what does the difference of its pump currents from those of the table change?

**The protocols.** `ThresholdTracking` in the core, `remoto threshold-tracking` in the command line and
`threshold_tracking` in pyremoto run the four of the clinical examination (Kiernan et al., 2000,
*Muscle Nerve* 23:399–409) with the extensions of the article. A test pulse of 1 ms is adjusted by
bisection, to 0.01% of the control threshold, until it is the smallest that fires the node within 5 ms
of its end:

- **strength–duration:** pulses of 0.2 to 1.0 ms (motor) and 0.1 to 0.5 ms (sensory); the time
  constant is that of Weiss's law, the line of the threshold charge against the width;
- **threshold electrotonus:** a test every 10 ms during and for 100 ms after currents of ±20 and ±40%
  of the control threshold for 100 ms, −70% for 200 ms and −100% for 300 ms; the last test inside a
  current ends with it. TEd(90–100) is the mean reduction of the tests from 90 to 100 ms of +40%;
- **current–threshold:** a test 200 ms into currents from +50 to −100% in steps of 10%; the resting
  slope is that of the current against the threshold reduction from −10 to +10%;
- **recovery cycle:** a test at 18 intervals from 2 to 200 ms after a pulse of 1 ms at 3 times the
  threshold, as in the article, from start to start. The superexcitability and the late
  subexcitability are means of the three intervals around the extreme, and the relative refractory
  period the first crossing of the control, on a logarithmic axis.

Each test starts from an axon at rest, so there is no memory of the test before.

**One node is enough, and that decides how to track.** In a nerve the target is a share of the maximal
M wave. In ReMoto every axon of a kind has the same channels and its threshold scales the stimulus, so
the axon at the target sees a conditioning current as the same share of its own threshold, and the
change of threshold in percent is that of one node (`ThresholdTrackingTest` checks it on 21 axons of 5
to 15 mA, to 0.1). The engine agrees: in `projectfr-h-reflex-m-wave` with the node in the nerve PTN,
pulses of 1, 0.4 and 0.2 ms at the intensities that the tracked ratios make equal (those of 11, 12, 13,
14 and 16 mA at 1 ms; 36 °C, `pulseSteps` "width", seed 1) recruit exactly the same units of the
soleus: 4, 54, 204, 339 and 617 of 900. The M wave of the longer pulse is up to 9% smaller, since its
spikes start further apart.
The other way, a run of the engine per stimulus, would take about 15 runs per threshold and 201
thresholds per axon; the node gives the four protocols of one axon in about 5 s (step 0.05 ms, the
machine of section 28 with other runs going on).

**The result.** The people are the mean ± standard error of the article, the skin at 33.9 ± 0.2 °C
(motor) and 34.0 ± 0.2 °C (sensory); the node at 34 °C (section 13) and at the 36 °C of the parameters;
step 0.05 ms. A step of 0.01 ms changes the superexcitability by less than 0.3 and the time constant by
less than 2 µs.

| measure | people, motor | node, 34 °C | 36 °C | people, sensory | node, 34 °C | 36 °C |
|---|---|---|---|---|---|---|
| strength–duration time constant, µs | 425 ± 23 | 430 | 375 | 561 ± 49 | 584 | 524 |
| TEd(90–100), % | 45.7 ± 0.7 | 45.2 | 43.1 | 41.3 ± 1.2 | 40.8 | 38.3 |
| resting current–threshold slope | 0.57 ± 0.02 | 0.57 | 0.60 | 0.75 ± 0.07 | 0.74 | 0.78 |
| −100% for 300 ms: peak, % | | −388 at 110 ms | −377 | −359 ± 12, at 100 to 110 ms | −330 at 100 ms | −312 |
| the same: recovery from the peak to the end | | 56 | 52 | 85 ± 5 | 63 | 56 |
| relative refractory period, ms | 2.8 ± 0.1 | 2.41 | 2.33 | 3.5 ± 0.1 | 3.10 | 2.87 |
| refractoriness at 2.5 ms, % | 8.5 ± 2.9 | −2.3 | −3.6 | 31 ± 4 | 53 | 12 |
| superexcitability, % | −22.0 ± 2.2 | −10.6 | −6.5 | −16.0 ± 2.2 | −12.0 | −11.6 |
| late subexcitability, % | 16 ± 1 (the text does not say of which axon) | 15.1 | 15.1 | | 11.6 | 11.1 |

- **At the temperature of the recordings the node gives the people back** in the three measures of the
  membrane below threshold: the time constant, the electrotonus under a depolarizing current and the
  slope at rest are within one standard error, in both axons. At 36 °C the time constant and
  TEd(90–100) of both are lower. The parameters of the table are written at 36 °C and the fit was made
  on nerves at 34, so a comparison with an exam has to set the temperature of the node.
- **The long hyperpolarization is right in shape.** The threshold peaks at 100 to 110 ms and comes back
  as the h current opens, more in the sensory axon than in the motor one, as in the people. The size is
  8% smaller in the sensory axon, 2.4 standard errors, and the recovery 63 against 85 ± 5. Figure 4A
  of the article, read by eye, gives the motor axon about −395% at the peak and −335 at the end; the
  node gives −388 and −332.
- **The recovery cycle is where they differ.** The motor axon of the node is too little superexcitable,
  −10.6 against −22.0 ± 2.2%, and both axons leave the refractory period about 0.4 ms early. The late
  subexcitability agrees.
- **The conditioning pulse weighs on that difference.** With a pulse just enough for a spike (1.05
  thresholds) in place of 3, at 34 °C, the superexcitability is −16.5% in the motor axon and −14.4% in
  the sensory one, and the relative refractory period 2.99 and 3.70 ms. What such a pulse leaves in the
  node beyond the spike, for as long as it lasts, is slow and fast K⁺ channels open. In the people the
  pulse was of 3 thresholds; how the model of the article was conditioned when it was fitted is not in
  its text. So the cause of the difference is not located.

**The pumps.** `AxonNode` takes as pump currents those that hold the resting potentials of table 1: −41.2
pA in the node and −9.2 in the internode of the motor axon at 36 °C, against −33.3 and −7.9 in the table,
and −60.6 and −11.4 in the sensory one against −54.4 and −4.3. With the node at 34 °C the currents that
hold the same potentials are −35.4 and −7.5 (motor) and −53.9 and −7.7 (sensory). **So most of the
difference is the temperature:** the currents of the table are near those of the node at the temperature
of the recordings. The one that stays apart is the internode of the sensory axon. With the currents of the
table in place of those of the node (a copy of the equations outside the engine, step 0.01 ms, one test at
95 ms for TEd):

| | rest of the node, mV | time constant, µs | TEd, % | slope at rest | superexcitability, % |
|---|---|---|---|---|---|
| motor, 34 °C: those that hold the rest, then those of the table | −84.40, −84.52 | 430, 427 | 45.9, 46.3 | 0.57, 0.56 | −10.8, −11.0 |
| motor, 36 °C | −84.40, −84.92 | 375, 364 | 43.6, 45.4 | 0.60, 0.55 | −6.7, −7.7 |
| sensory, 34 °C | −80.30, −80.38 | 584, 580 | 41.8, 42.3 | 0.74, 0.73 | −12.1, −13.8 |
| sensory, 36 °C | −80.30, −80.82 | 524, 504 | 39.0, 41.1 | 0.78, 0.72 | −11.7, −13.9 |

At 34 °C the choice moves none of these of the motor axon by more than 2%, so it does not explain the
superexcitability either.

**What was not done.** The figures of the article were not digitised: the comparison is with the numbers
of its text, and by eye with its figure 4. The diseases that these exams look at (a change of a
conductance) are not an option of the node. Nothing here changes a run: the protocols are apart from the
engine, whose version is the same. `python/examples/threshold_tracking.py` makes every number of the
first table, and the command writes the curves.

## 30. Fasciculations: the ectopic discharges of the motor units at rest

**What is asked (issue #129).** A fasciculation is a spontaneous discharge of a motor unit at rest,
a single potential on the EMG. Fasciculations are frequent in amyotrophic lateral sclerosis (ALS) and
in benign fasciculation syndrome (BFS), and their rate on the surface EMG has been proposed as a
measure of ALS. In ReMoto a motoneuron fired only from its inputs, so a pool at rest gave no potential
at all. Here an option that makes the motor axons fire on their own, its sources, and the rate and
the potentials it gives on the EMG of the soleus at rest.

- **Where they start.** A nerve stimulus proximal to the recording collided with about 80% of 100
  fasciculations of patients with lesions of the lower motor neuron, so these started below the point
  of the stimulus, a share the author took as an underestimate (Roth, 1982, Ann Neurol 12:542,
  doi:10.1002/ana.410120607, abstract read). Of 201 fasciculations followed by their F response, 97%
  in controls and 89% in patients started between the muscle and the point of stimulation (Roth, 1984,
  J Neurol Sci 63:299, doi:10.1016/0022-510x(84)90152-7, abstract read). In the extensor digitorum
  brevis of 10 patients with ALS, the impulses went back up the axon and the fasciculations went on
  after a block of the nerve with lidocaine: a distal, multifocal triggering (Conradi, Grimby and
  Lundemo, 1982, Muscle Nerve 5:202, doi:10.1002/mus.880050305, abstract read). With two needles in the
  tibialis anterior, the fasciculations locked in time at both, taken as of spinal origin, were 14.3%
  (155 of 1,096) in ALS with neurogenic change, 27.3% (150 of 544) in ALS without it and 44.9% (105 of
  234) in BFS (de Carvalho and Swash, 2013, JAMA Neurol 70:1562, doi:10.1001/jamaneurol.2013.4437,
  read in full). Both kinds occur in one muscle: of 30 fasciculating units of the biceps or the vastus
  lateralis in ALS that fired more than 100 times in 15 min, 23 had a refractory period of 3 to 4 ms
  and intervals above 15 ms distributed as in a Poisson process, 5 of them with doublets about 5 ms
  apart, and 7 fired as a motoneuron does, with a preferred interval of about 80 ms (Kleine,
  Stegeman, Schelhaas and Zwarts, 2008, Neurology 70:353, doi:10.1212/01.wnl.0000300559.14806.2a,
  abstract read).
- **Their F response.** A fasciculation that starts in the axon reaches the soma and may come back as
  an F response. In the gastrocnemius, the intervals from a fasciculation to its repeat peak at 35 ms
  in ALS and at 32 ms in BFS, in 4 and 5 of 7 patients (Kleine, Boekestein, Arts, Zwarts, Schelhaas
  and Stegeman, 2012, Clin Neurophysiol 123:399, doi:10.1016/j.clinph.2011.06.032, abstract read).
- **How often.** On 30 min of high-density surface EMG in 20 patients with ALS and 5 with BFS, followed
  for up to 7 visits, the baselines are 51.8 potentials a minute in the gastrocnemius in ALS (79.7 in
  the strong muscles, 23.8 in the weak) and 15.5 in BFS, and 62.6 and 4.0 in the biceps (Bashford,
  Wickham, Iniesta, Drakakis, Boutelle, Mills and Shaw, 2020, Brain Commun 2:fcaa018,
  doi:10.1093/braincomms/fcaa018, the Results read in full). They are the intercepts of linear
  mixed-effects models, not medians. In the biceps, 30 min each, the medians are 35.2 a minute in 39
  people with ALS and 6.1 in 17 healthy people (Tamborska et al., 2020, Brain Commun 2:fcaa141,
  doi:10.1093/braincomms/fcaa141).
- **Which units.** No source found gives the fraction of the units of a muscle that fasciculate, nor
  the rate of a unit taken at random: the units of Kleine et al. (2008) were chosen for firing more
  than 100 times in 15 min, above 0.11 Hz.

**The rule** (`fasciculationRate`, in Hz, and `fasciculationOrigin`, per pool; engine `fsc1`). Each
motoneuron of the pool draws the intervals between its discharges from an exponential distribution
of mean 1/rate, a Poisson process, with the same rate in every motoneuron of the pool. The draws come
from a generator of each motoneuron, derived from the seed of the run (`Rng.independent(String, int)`,
the purpose `fasciculation` and the pool), so no other draw changes; a draw is fired at the step that
holds it.

- **At the terminal** (`"distal"`, the default, where most start). The discharge reaches the muscle at
  the step of the draw, unless a spike reached the terminal less than the refractory period of the axon
  before. If a spike of the soma or of a stimulus is on its way down below the point of the stimulus,
  the two collide: that spike never reaches the muscle, and the discharge takes its place there and
  goes no further. Otherwise the discharge goes up: it reaches the point of the stimulus after the
  latency of that stretch, leaves the axon refractory there, and goes on to the soma as the antidromic
  spike of a stimulus does, with its collisions, its invasion of the soma unless the soma is refractory,
  and, with the F wave (section 20), its recurrent discharge. A spike that comes down to the point of
  the stimulus while a discharge is on its way up below it meets it, and both stop.
- **At the soma end of the axon** (`"proximal"`). The discharge fires the soma, unless the soma is
  refractory, and goes down as a spike of the soma does.

The rule leaves out: the fraction of the units that fasciculate (every motoneuron of the pool has the
rate); the doublets and the units that fire as a motoneuron does (Kleine et al., 2008); an origin in
the middle of the axon or in the roots, and several origins in one axon; a rate that changes with
time, with the contraction or with the course of the disease; and, with the node of Ranvier at the
point of the stimulus, the refractoriness that the passage of a discharge leaves at the node.

**The tests** (`FasciculationTest`, the soleus at rest in `projectfr-h-reflex-m-wave` with the nerve
off, where its 900 motoneurons never fire and the EMG is exactly 0; seed 1, step 0.05 ms):

- a rate of 0, with either origin, gives the outputs of the scenario without the keys, bit for bit;
- at 2 Hz for 250 ms, 431 discharges, where 450 ± 21 are expected, and an index of dispersion of the
  counts of the units of 1.05, that of a Poisson process;
- each discharge of the terminal invades the soma after the whole axon (the end plate to the stimulus
  and the stimulus to the spinal cord, each rounded to the step), or a step later, and each one of the
  soma end reaches the terminal after the same time (181 discharges each, 120 ms);
- every potential of the EMG at rest starts at a discharge, one potential per discharge but those that
  overlap (0.03 Hz for 600 ms, seed 3: 19 discharges, 14 potentials);
- a pulse of 60 mA after discharges at 20 Hz: the units whose discharge was still below the point of
  the stimulus (73), had passed it less than the refractory period before (15), or left the terminal
  while the spike of the stimulus came down (65) give no spike at the time of the M wave, and the
  others answer (747), Roth's collision;
- with the recurrent discharge at 1, each fasciculation with no other spike of its unit within the way
  there and back comes back 31.35 to 37.50 ms later (169 fasciculations, 2 Hz for 150 ms), against the
  peaks of 32 and 35 ms of Kleine et al. (2012) in the gastrocnemius;
- the same seed draws the same with 1 and 3 threads, and another seed draws others;
- lost motoneurons do not fasciculate, those that stay fasciculate as without the loss, and with the
  fibres of the lost half of the pool all adopted (`reinnervation` 1, uniform) the EMG is that of the
  pool without reinnervation times 5.357;
- the keys are kept in `settings` and come back; the defaults are not stored; −1, 101 and `"soma"` are
  refused.

**The measures** (`python/examples/fasciculations.py`). The soleus at rest: `projectfr-h-reflex-m-wave`
with the nerve off, its 900 motoneurons, the seed of the subject 1, runs of 30 s with the seeds of the
run numbered from 1, step 0.05 ms, the EMG without noise (`emg-bruto-SOL`). A potential starts where
the EMG leaves 0.1 µV after 1 ms or more within it; a potential is alone with no other discharge of the
pool within 30 ms, and its peak to peak is taken on those alone. The programmed rate is the
motoneurons times the rate, a minute, with the interval that holds 95% of the Poisson counts of that
mean over the time of the runs. Engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1`;
an AMD Ryzen 5 7500X3D with Windows 11 Pro and Java 25.0.5.1 (Temurin).

| case | runs | motoneurons | programmed, a minute (95%) | discharges a minute | potentials a minute | potentials of more than one discharge | peak to peak alone, µV (median and quartiles) |
|---|---|---|---|---|---|---|---|
| the pool, 0.001 Hz | 4 (seeds 1 to 4) | 900 | 54.0 (44.0 to 64.5) | 52.0 | 51.5 | 1 of 103 | 15.9 (8.7 to 31.6) |
| half the pool lost, 0.002 Hz | 2 (seeds 1 and 2) | 450 | 54.0 (40.0 to 69.0) | 48.0 | 48.0 | 0 of 48 | 9.0 (4.0 to 22.1) |
| the same, its fibres adopted by the neighbours | 2 (seeds 1 and 2) | 450 | 54.0 (40.0 to 69.0) | 48.0 | 48.0 | 0 of 48 | 45.2 (18.5 to 126.7) |

- **The rate on the EMG is the rate programmed.** At 0.001 Hz the 900 motoneurons give 51.5 potentials
  a minute on the EMG, against 54.0 programmed, inside the 95% of the Poisson counts (44.0 to 64.5);
  the potentials are one fewer than the discharges, two of which made one potential. That is the
  order of the 51.8 a minute of the gastrocnemius in ALS of Bashford et al. (2020), by the choice of
  the rate: the rate is an input, not a prediction.
- **The potentials grow with reinnervation.** With half the pool lost (`motoneuronLoss` 0.5, the 450
  largest motoneurons) and 0.002 Hz, so that the same 54 a minute are programmed, the 450 that stay
  give 48 discharges a minute, inside 40 to 69. With all the fibres of the lost half adopted by their
  neighbours (`reinnervation` 1, `reinnervationRule` `"neighbors"`, issue #122), the same discharges,
  run by run, give potentials about five times as large at the median: 45.2 µV (18.5 to 126.7) against
  9.0 µV (4.0 to 22.1). Without the loss the 900 units give 15.9 µV: the units that stay are the
  smaller ones.
- **The rate of the whole muscle and that of a unit cannot both be matched.** With every motoneuron at
  the rate, 54 a minute make each unit fire once in about 17 min, where the units that Kleine et al.
  (2008) followed fired above 0.11 Hz, once in 9 s or less. Both would need the fraction of the units
  that fasciculate, which no source found gives; it is not in the rule.

No default of the model was changed: without the keys no motoneuron fires on its own, and the public
scenarios keep their references.

## 31. The estimates of the number of motor units

**What is asked (issue #127).** In a person nobody knows how many motor units a muscle has: the number is
estimated from the M wave and from the EMG, and each method has its own assumptions. In ReMoto the number
is a parameter, and so are the loss of motoneurons (`motoneuronLoss`, issue #80) and the fibers that the
units that stay adopt (`reinnervation`, issue #91). Here the methods, run on the signals of the model, and
how far each one is from the number it has. One thing was missing: in the original the same stimulus always
fires the same axons.

### 31.1 The threshold of the axon from one stimulus to the next

- **In people it varies.** Hales, Lin and Bostock (2004, J Physiol 559:953,
  [doi:10.1113/jphysiol.2004.068726](https://doi.org/10.1113/jphysiol.2004.068726), read in full) gave
  pulses of 0.1 ms every 0.5 s to single motor axons of nine people. The probability of a response against
  the intensity was always a cumulative Gaussian, and its SD over its mean, the relative spread, was 1.65 ±
  0.26% (mean ± SD; 1.29 to 2.12%). The slow drift of the threshold had been followed and removed.
- **The option.** `nerveStimulus.<nerve>.thresholdFluctuation` (engine `flt1`; *Threshold fluctuation* in
  the editor) is that coefficient of variation, 0 by default, the original. Above 0, each motor and sensory
  axon of the nerve draws its threshold again at each pulse, T · (1 + spread · z), with T its own threshold
  and z a standard normal draw of a generator of its own, derived from the seed of the run, so no other draw
  of the run changes. It goes with the threshold by current and with that by charge.
- **What it does.** `projectfr-h-reflex-m-wave`, one pulse of 1 ms on the PTN at 12 mA, the subject fixed
  (`subjectSeed` 1), seeds 1 to 6 of the run. Without it, the same 55 motor axons of the soleus fire in every
  run. With 0.0165, 55.7 on average (55.5 from the Gaussian and the thresholds of the axons): 34 fire in all
  six runs and 81 in at least one. At 60 mA, above every threshold, the outputs are identical with and
  without it (`ThresholdFluctuationTest`).
- **What it leaves out.** The draws are independent from one stimulus to the next and the spread is the same
  for every axon, at every width of the pulse. Hales et al. did not measure sensory axons, and the drift that
  they removed is not here.

### 31.2 The estimates

The four are functions of pyremoto; they take the M waves and the EMG as numbers, so a recording of a
person goes in as a run does.

- **The CMAP scan** (`cmap_scan`): the M wave, peak to peak, at each of hundreds of intensities, each a run
  of its own of the same subject with one seed. One run per stimulus leaves nothing of one pulse in the next.
- **The incremental method** (`incremental_mune`): the largest M wave over the mean of the first ten steps,
  as Rashidipour and Chan (2008, Can J Neurol Sci 35:153,
  [doi:10.1017/S0317167100008568](https://doi.org/10.1017/S0317167100008568), read in full) describe the
  method of McComas et al. (1971, J Neurol Neurosurg Psychiatry 34:121,
  [doi:10.1136/jnnp.34.2.121](https://doi.org/10.1136/jnnp.34.2.121), abstract read). Units that alternate
  look like new steps, and the estimate grows with them: "erroneous overestimation" is the term of Peng et
  al. (2016, [PMC4980248](https://pmc.ncbi.nlm.nih.gov/articles/PMC4980248/)).
- **The multiple point stimulation is not here.** It avoids the alternation by taking the first unit at each
  of many points of the nerve. In ReMoto the threshold belongs to the axon, not to the point, so every point
  would give the same first unit.
- **The staircase** (`staircase_mune`): the smallest number of steps whose staircase passes, on average,
  within 15 µV of every response of the scan, three times a noise of 5 µV, the criterion of the StairFit of
  Chen et al. (2023, [PMC10032645](https://pmc.ncbi.nlm.nih.gov/articles/PMC10032645/), read in full). The
  count depends on how the stairs are placed. In simulations like theirs, 500 stimuli with 20, 50, 100 and
  150 units and no alternation, they publish 17.6, 53.0, 105.2 and 149.4 units. Here stairs that start evenly
  spaced and go to the nearest minimum give 16.9, 39.8, 91.0 and 127.9 (`search="local"`, the default; means
  of 20 scans), and the stairs of the smallest distance there is, found by dynamic programming, 11.0, 27.4,
  53.0 and 77.1 (`search="exact"`). So the criterion alone is met with about half of the units, and the
  published count needs a search that stops before the minimum. Their code was not available, so that theirs
  does is a hypothesis.
- **The MScanFit is not here.** Bostock (2016, Muscle Nerve 53:889,
  [doi:10.1002/mus.24945](https://doi.org/10.1002/mus.24945), abstract read) fits a model of the units, with
  their alternation, to the scan. The articles read call the program free and give neither its license nor
  its source.
- **The MUNIX** (`munix`): an index from the largest M wave and the EMG of contractions at several forces
  (Nandedkar et al., 2010, Muscle Nerve 42:798,
  [doi:10.1002/mus.21824](https://doi.org/10.1002/mus.21824), abstract read), with the equations of Li, Rymer
  and Zhou (2012, [PMC3556460](https://pmc.ncbi.nlm.nih.gov/articles/PMC3556460/), read in full): the ideal
  count, the power of the M wave times the area of an epoch of EMG over the area of the M wave times the
  power of the epoch, fitted by a power law of the area and read at 20 mV·ms, with the criteria of Zhou, Li
  and Rymer (2012, [PMC3514832](https://pmc.ncbi.nlm.nih.gov/articles/PMC3514832/), read in full) and the
  epochs of 300 ms of Boulay et al. (2025,
  [PMC12435161](https://pmc.ncbi.nlm.nih.gov/articles/PMC12435161/), read in full). It is an index, not a
  count: in their model, 120, 90, 60 and 30 units gave 332, 250, 161 and 72. So it is compared by its
  relative fall.

### 31.3 Against the number of the model

**The runs** (`python/examples/motor_unit_number.py`). The TA of `recruitment-ta-trapezoid` (350 units; the
threshold by current), subjects 1 to 3 (`subjectSeed`). A quarter, half or three quarters of the motoneurons
are lost, the largest first, and the units that stay adopt none or all of the orphan fibers, every one the
same share (section 19 has the other rule). Step 0.05 ms, engine `remoto-legacy-…-pls1-flt1`.

- The scan: 500 pulses of 1 ms on the CPN, from 10 to 22 mA (the axons have thresholds of 10.9 to 20.1 mA in
  subject 1), the fluctuation 0.0165. Each response is the peak to peak of `emg-bruto-TA` from the pulse to
  25 ms after it, with a Gaussian noise of 5 µV added. Subject 1 also without the fluctuation.
- The contractions: each axon of the tract with a mean interval of 10, 8, 7, 6, 5 and 4 ms, whole numbers as
  the engine reads them, so from 100 to 250 spikes/s, the maximal contraction of the scenarios; 1.4 s each,
  the EMG from 0.5 s on, in 18 epochs of 300 ms, without noise.
- The case of the kept M wave needs no run of its own. Every unit that stays adopts the same share, so the
  adoption multiplies the EMG by one factor: between the runs with all the fibers adopted and those with
  none it is the same at every intensity and in every contraction, to 1 part in 100,000. The adoption that
  gives back the M wave of the subject without loss is therefore the runs without adoption times 1.48, 2.91
  and 11.2, with the noise added after it.

Each estimate of a scan is the mean over 20 draws of the noise. The table has the mean of the three subjects
and, in brackets, the smallest and the largest, where they differ:

| Loss | Fibers adopted | Units | M wave (mV) | Incremental | Staircase, local | Staircase, exact | Index at 5 mV·ms |
|---|---|---:|---:|---:|---:|---:|---:|
| 0% | none | 350 | 3.47 | 65 [50–83] | 30 [30–32] | 26 [26–27] | 40 |
| 25% | none | 263 | 2.35 | 37 [29–49] | 21 | 19 | 27 |
| 50% | none | 175 | 1.19 | 31 [28–34] | 9 | 9 [8–9] | 14 |
| 75% | none | 88 | 0.31 | 11 [11–12] | 2 | 2 | 4 [4–5] |
| 25% | keeps the M wave | 263 | 3.47 | 39 [31–54] | 30 [27–32] | 26 [25–28] | 38 [37–38] |
| 50% | keeps the M wave | 175 | 3.47 | 42 [32–49] | 23 [22–24] | 20 [20–21] | 32 [32–33] |
| 75% | keeps the M wave | 88 | 3.47 | 21 [17–27] | 18 [14–23] | 15 [13–17] | 24 [23–25] |
| 25% | all | 263 | 5.22 | 43 [33–54] | 43 [41–47] | 36 [35–38] | 52 [51–52] |
| 50% | all | 175 | 6.20 | 47 [37–52] | 40 [39–40] | 32 [31–33] | 51 [50–52] |
| 75% | all | 88 | 6.46 | 22 [17–29] | 32 [29–36] | 25 [22–28] | 37 [36–39] |

Over the same subject without loss:

| Loss | Fibers adopted | Units | M wave | Incremental | Staircase, local | Staircase, exact | Index at 5 mV·ms |
|---|---|---:|---:|---:|---:|---:|---:|
| 0% | none | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 |
| 25% | none | 0.75 | 0.68 | 0.57 [0.53–0.59] | 0.69 [0.65–0.72] | 0.73 [0.70–0.75] | 0.68 |
| 50% | none | 0.50 | 0.34 | 0.49 [0.41–0.56] | 0.30 [0.27–0.32] | 0.33 [0.30–0.35] | 0.35 [0.34–0.35] |
| 75% | none | 0.25 | 0.09 | 0.19 [0.13–0.25] | 0.07 [0.06–0.07] | 0.08 [0.07–0.08] | 0.11 [0.10–0.12] |
| 25% | keeps the M wave | 0.75 | 1.00 | 0.60 [0.55–0.65] | 0.98 [0.85–1.09] | 1.01 [0.93–1.08] | 0.95 [0.93–0.96] |
| 50% | keeps the M wave | 0.50 | 1.00 | 0.65 [0.59–0.73] | 0.75 [0.69–0.79] | 0.78 [0.76–0.82] | 0.81 [0.79–0.82] |
| 75% | keeps the M wave | 0.25 | 1.00 | 0.34 [0.20–0.44] | 0.60 [0.48–0.72] | 0.58 [0.51–0.63] | 0.60 [0.58–0.62] |
| 25% | all | 0.75 | 1.50 | 0.68 [0.55–0.84] | 1.42 [1.31–1.57] | 1.40 [1.31–1.47] | 1.29 [1.27–1.31] |
| 50% | all | 0.50 | 1.79 | 0.73 [0.61–0.86] | 1.30 [1.24–1.34] | 1.23 [1.21–1.26] | 1.28 [1.25–1.31] |
| 75% | all | 0.25 | 1.86 | 0.35 [0.21–0.48] | 1.06 [0.98–1.14] | 0.95 [0.85–1.03] | 0.93 [0.90–0.97] |

1. **None gives the number.** With 350 units the estimates go from 26 to 65. The mean unit is of 10 µV
   (3.47 mV over 350), below the 15 µV that the staircase may miss: a staircase of N even steps passes on
   average within M/(4N) of responses spread evenly over the M wave, so 58 steps are enough for 3.47 mV,
   whatever the number of units. The scan does not separate the units either: in subject 1 without the
   fluctuation, only 199 of the 499 intervals between stimuli change the response.
2. **The incremental method starts with large steps.** The axons of the largest units have the lowest
   thresholds in ReMoto, and more than one can answer the same step: the first ten are of 42 to 69 µV on
   average with 350 units. It is also the estimate that the noise moves most, with an SD over its draws of
   3.3 to 9.2 at 350 units, against at most 0.7 for the staircases. In subject 1 the fluctuation lowers it
   (50, against 62 without it) and raises the staircases (30 and 26, against 21 and 18).
3. **Without adoption the estimates of the staircase and the index follow the M wave, not the number.** The
   loss takes the largest units first: with 0.75, 0.50 and 0.25 of the units there is 0.68, 0.34 and 0.09 of
   the M wave, 0.69 to 0.73, 0.30 to 0.33 and 0.07 to 0.08 of the staircases and 0.68, 0.35 and 0.11 of the
   index.
4. **With the M wave kept, the loss of a quarter of the units goes unseen by the staircases** (0.98 and 1.01)
   and nearly so by the index (0.95). Half and three quarters lost are seen, and as less than they are: 0.75
   to 0.81 and 0.58 to 0.60. The incremental method falls at once, to 0.60, and then does not tell a quarter
   from half (0.65).
5. **With all the fibers adopted the staircases and the index rise above those of the subject without loss**
   with a quarter and half of the units lost (1.23 to 1.42), and with three quarters lost they are near it
   (0.93 to 1.06). The adoption conserves the force of the pool, and the units that stay give more EMG per
   newton than the pool: the M wave is 1.50, 1.79 and 1.86 times that without loss.
6. **The MUNIX with its published criteria has no value without loss.** In the maximal contraction of the
   scenarios (16.8 to 17.7 N·m) the area of an epoch of 300 ms reaches 10.4 to 11.8 mV·ms, and the criterion
   asks for 20. A stronger command gets there: in subject 1, 14.7, 19.2 and 34.3 mV·ms at 333, 500 and 1000
   spikes/s, the last with the 350 units firing and 51.8 N·m, a command that takes the units to rates that
   people do not reach (section 23). With the M wave kept and half or three quarters of the units lost, 6 and
   12 to 13 of the 18 epochs meet the criteria, and the index is 10.5 and 8.8, with nothing without loss to
   compare it with. Read at 5 mV·ms it exists in every case, and is compared only with itself.

**What this does not show.**

- The loss is from the largest unit, the rule of the model; a loss at random would take less of the M wave.
- One muscle, whose EMG at the skin is small, three subjects, a noise of 5 µV and one rule of reinnervation.
- None of the numbers is set against those published for the tibialis anterior of people.
- The contractions do not recruit the largest units (235 to 239 of the 350 fire at 250 spikes/s). Without
  adoption their EMG is the same with 350 and 263 units, so that loss reaches the index by the M wave alone.
