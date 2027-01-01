# Stimulation of the nerve: the M wave, the H reflex and the F wave

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- In `legacy-h-reflex-m-wave`, as published, the H reflex reaches its criterion with the M wave,
  after it or never; in people it comes well before. Lower thresholds of the Ia afferents, a sensory
  time constant of 1.0 ms and weaker Ia synapses give the order and the Hmax/Mmax of people (section
  14.2).
- As published, the H reflex does not fall with the rate of the pulses. The depression of the
  calibrated clones was fitted to a source read the wrong way round: at 1 to 5 Hz it takes 21 to 32% of
  the reflex, and people lose 57 to 70% (section 14.1).
- The Ia afferents alone give the latency and the size of the posterior root reflex of people,
  not its depression by a pair of pulses. No fast depression tried gives the pairs and the trains
  together (sections 14.4 and 14.5).
- In the calibrated profile the first motoneuron of the soleus at rest answers when 46% of the Ia
  fibres fire; in relaxed people a tenth of the fibres gives a tenth of the reflex. A constant
  current moves the start of the curve, not its width (section 14.6).
- No pair of values of the depression gives both the pairs of pulses 1 to 5 s apart and the trains of people.
  The profile follows the trains (section 14.7).
- A wider spread of axon thresholds makes the M wave grow as in people; not adopted (section 14.8).
- Wider spreads in the pool bring that start nearer to people and make other measures worse (section 14.9).
- In a train whose period is not a whole number of steps, the first pulse of 1 ms lasts one step more
  than most of the others (section 14.3).
- There is no F wave unless `recurrentDischarge` is set. Its persistence grows with that probability
  (section 20).

**What it changes for who uses the model**

- For the H reflex, start from the clones: B12 for the order of the two waves and Hmax/Mmax, B13 for
  trains (at 1 Hz its reflex falls by 47%, and that of people by 57%), B14 for the posterior roots, B11 for the F
  wave. B12 to B14 are on version 5 of the profile since issue #194 (section 37.15); the numbers below are of the former ones.
- In a train, choose a period of whole steps, or the option `pulseSteps` (section 14.3).
- The values above were chosen to match people: a calibration, not a prediction.

## 14. The H reflex and the M wave against the width of the pulse

**With the threshold by charge, the chronaxie of the motor axons is that of people and that of the
sensory axons is shorter. And the H reflex of `legacy-h-reflex-m-wave` reaches its criterion
with the M wave, after it or never, where in people it comes well before.** The people are the raw
traces of Krenn, Gordineer and Stokic (2026) (`datasets/krenn2026.md`; issue #98): the soleus EMG
of 12 participants lying supine, for single pulses on the tibial nerve in the popliteal fossa every
5 s, 60 intensities at each of eight widths from 50 to 2000 µs. They are processed as the article
describes (its sections 2.3.1 to 2.3.3):
- the peak to peak of the M wave and of the H reflex, each in a window per participant;
- a criterion of half of the participant's maximal H reflex, averaged over the widths;
- for each width, the intensity at which each response reaches the criterion;
- the Weiss curve `S = Rh (1 + Cx / D)` fitted to those intensities by orthogonal distance, with
  the rheobase `Rh` at least 0.8 times the intensity at 2000 µs.

Two steps differ from the article, which chose the windows by eye and fitted logistic curves. Here
the windows come from the mean waveform (where its envelope passes 10% of its peak), and the
intensity at the criterion comes from the isotonic (non-decreasing) fit of the points.
`python/examples/h_reflex_pulse_width.py people` measures the people of this section and of
section 14.2 from the published file, with the reader of `pyremoto.datasets`.

| | this processing | Krenn et al. (2026), their Table 2 |
|---|---|---|
| windows (ms after the pulse) | M from 6.3 to 16.5, H from 31.1 to 42.4 | M from 5.5 to 18.1, H from 30.3 to 42.6 |
| criterion | 2.94 mV, 24.7% of Mmax | 3.0 mV, 25.5% of Mmax |
| M wave: rheobase (mA), chronaxie (µs) | 12.1 [8.2, 15.9], 568 [492, 644] | 12.5 [8.9, 16.1], 545 [488, 601] |
| H reflex: rheobase (mA), chronaxie (µs) | 5.6 [3.5, 7.7], 1180 [844, 1517] | 6.7 [4.3, 9.1], 874 [759, 990] |

Means of the 12 participants and their 95% intervals. The M wave matches. The chronaxie of the H
reflex depends on the floor of the rheobase. Without the floor, the best Weiss curve of 7 of the 12
has a rheobase below half the intensity at 2000 µs, because their H threshold keeps falling almost
as 1/D up to 2000 µs: in one of them, from 45.4 mA at 50 µs to 1.0 mA at 2000 µs.

**The threshold by charge follows one exponential per kind of axon.** With `thresholdModel` =
`charge` (section 9), every axon of a kind integrates the pulse with the same time constant. So its
threshold, and the intensity at any criterion of a response that depends on one kind of axon, is
`S = Rh / (1 − exp(−D / τ))`. Fitted to the people, that curve gives τ = 484 µs for the M wave
and 1156 µs for the H reflex (medians of the 12; quartiles 416 to 554 and 792 to 1526; their ratio,
2.4). The defaults are `tauMotor` = 0.45 ms and `tauSensory` = 0.65 ms. Put through the fit of the
article, the curve with τ = 450 µs has a chronaxie of 519 µs, inside the interval of the article.
With τ = 650 µs the chronaxie is 730 µs, below it; about 800 µs would give the 874 µs of the
article.

**The simulation.** The scenario is `legacy-h-reflex-m-wave` with this in `settings`:

```json
"nerveStimulus": {"PTN": {"thresholdModel": "charge", "pulseWidth": 0.05, "tauMotor": 0.45, "tauSensory": 0.65}}
```

At each width, `remoto sweep <scenario> --protocol hm --range FROM:TO:STEP` covers 119 to 160
intensities, from below the threshold of the H reflex to past the Mmax. It measures in the windows
of the protocol: the M wave from 2 to 20 ms and the H reflex from 20 to 50 ms after the pulse (the
run ends 45 ms after it). Seed 1, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`. The curves of the
model go through the same processing as those of the people. The intensities of the model are in
the units of the thresholds of the configuration and do not compare with the milliamperes of an
electrode on the skin; the ratios do. Three sets of parameters:
- the defaults, τ = 0.45 and 0.65 ms;
- the time constants of the people, τ = 0.484 and 1.156 ms;
- the time constants of the people with the thresholds of the Ia afferents of the nerve halved.
  This is a test of the explanation below, not a proposed value.

| width (µs) | H threshold / M threshold: people | defaults | τ of people | τ of people, Ia halved | M wave at Hmax (% of Mmax): people | defaults | τ of people | τ of people, Ia halved |
|---:|---|---:|---:|---:|---|---:|---:|---:|
| 50 | 0.80 (0.68–0.97) | – | – | 0.81 | 22 (5–33) | 93 | 99 | 12 |
| 100 | 0.74 (0.66–0.88) | – | – | 0.79 | 16 (4–30) | 92 | 99 | 9 |
| 200 | 0.65 (0.62–0.81) | 1.27 | – | 0.75 | 12 (6–29) | 88 | 98 | 5 |
| 300 | 0.60 (0.55–0.72) | 1.24 | – | 0.71 | 7 (4–34) | 84 | 96 | 3 |
| 500 | 0.54 (0.51–0.66) | 1.17 | 1.28 | 0.63 | 7 (3–24) | 74 | 87 | 1 |
| 700 | 0.49 (0.44–0.56) | 1.13 | 1.20 | 0.59 | 7 (5–18) | 66 | 76 | 10 |
| 1000 | 0.47 (0.41–0.58) | 1.06 | 1.06 | 0.52 | 8 (6–10) | 57 | 58 | 2 |
| 2000 | 0.39 (0.37–0.56) | 0.97 | 0.84 | 0.41 | 8 (3–21) | 41 | 20 | 0 |

People: median and quartiles of the 12. "H threshold / M threshold" is the ratio of the
intensities at which the H reflex and the M wave reach the criterion; below 1, the reflex comes
first. A dash: the H reflex never reaches the criterion at that width.
- **The defaults** give the M wave a chronaxie of 509 µs and the H reflex one of 664 µs, from the
  six widths where it reaches the criterion. Hmax/Mmax goes from 0.12 at 50 µs to 0.64 at
  2000 µs; in the people it is 0.47 to 0.54 at every width.
- **The time constants of the people** give chronaxies of 550 and 846 µs, near the 545 and 874 µs
  of the article. But the H reflex reaches the criterion only from 500 µs, and at 50 µs Hmax is
  0.17 mV with the M wave at 99% of Mmax.
- **With the Ia halved,** the ratio of the thresholds follows the people at all eight widths, and
  the chronaxies are 541 and 1131 µs. But Hmax/Mmax is 0.70 to 0.87.
- **In all three,** Mmax is 7.7 mV at 50 µs and 6.8 to 6.9 mV at 2000 µs. In the people, the
  median is 10.3 to 12.6 mV, and the article finds no effect of the width on the maximal M wave.

**The node of Ranvier fits worse.** `thresholdModel` = `node` gives each axon a node of Ranvier at
the stimulus site (section 9, and the scenario `legacy-node-axons`). With it, the same sweep
(119 and 120 intensities per width) gives chronaxies of 386 µs for the M wave, below the interval
of the article, and 470 µs for the H reflex (τ of the exponential: 325 and 399 µs). The H reflex
reaches the criterion at every width, but after the M wave: the ratio of the thresholds goes from
1.24 at 50 µs to 1.03 at 2000 µs, and at Hmax the M wave is at 79 to 47% of Mmax.

**The cause is in the thresholds of configuration 24.** For a pulse of 1 ms, before the noise
described in section 14.2:
- the Ia afferents of the soleus and of the lateral gastrocnemius have thresholds from 18 to 9 mA;
- the motor axons of the soleus have thresholds from 18 to 12 mA;
- the 100 fast units (FF and FR), whose potentials are the largest, are between 12.0 and 12.4 mA.

Each threshold also gets a noise of 5%, so the first motor axons fire from about 10.7 mA. Only
the Ia below that, under a fifth of them, fire before the first motor axon. Past it the M wave rises
steeply, and its antidromic volley collides with the reflex in the motor axons (`Motoneuron`). A
pulse shorter than 1 ms raises the thresholds of the sensory axons more than those of the motor
axons, because τ is longer in the sensory ones, so the overlap grows as the pulse shortens. With
the Ia halved, every Ia fires before the first motor axon. The reflex then reaches its maximum
with almost no M wave, and nothing limits it before the M wave: that limit would have to come from
the strength of the Ia synapse, which this note did not test.

**At 0.05 ms, three of the eight widths last one step more.** The pulse is on at every step whose
time `t = i · step` is within `pulseWidth` of its start, both ends included, and the charge counts
each of those steps whole. Whether the last step falls inside depends on the rounding of
`i · step`:
- at 0.05 ms, the pulses of 50, 100, 200, 300 and 700 µs last their width;
- those of 500, 1000 and 2000 µs last 550, 1050 and 2050 µs;
- at 0.005 ms, the excess is 10% at 50 µs and under 2% at the other widths.

The runs show it: the M threshold at 500 µs, over that at 1000 µs, is 1.274; the exponential
gives 1.280 with the durations that run and 1.329 with the nominal ones. On the fit of the whole
curve the effect is under 1%, because it is the long pulses that gain a step. How the reflex
depends on the integration step was not measured here. In a train the number of steps also changes
from pulse to pulse (section 14.3).

The defaults of the scenario, of the threshold by charge and of configuration 24 are unchanged;
the time constants and the factor above are measures and a test, one run each with one seed.

### 14.1 The H reflex against the rate of the pulses

**In `legacy-h-reflex-m-wave` the H reflex does not fall with the rate of the pulses. With the
depression of the Ia synapses on the motoneurons switched on, at the values stored in every row
(1500 ms and 11%), it falls about twice as much at 1 Hz as in the people of Ceñal Cisneros et al.
(2026), and less than in those of Floeter and Kohn (1997), with whose trains the thesis that
described the model compared those values. A slower and smaller depression follows the first; no
single pair follows both.**

**Two sets of people.** Ceñal Cisneros et al. (2026) report 21 participants lying prone, from their
Table 1 and their Results; the values at each frequency are only in a figure. They had pulses of 1
ms on the tibial nerve in the popliteal fossa, at an intensity that gave about half of Hmax. At each
of 0.1, 0.2, 0.3, 0.5, 1, 2 and 5 Hz there were trains of 10 pulses, three trains 30 s apart above
0.1 Hz. The H reflex of pulses 2 to 10 is taken as a percentage of the first, and the median of
those is kept; the depression is 100 minus that median. In the lower limbs:
- the reflex comes down to 29.5% of the first (right leg) and 29.7% (left leg), with 95% intervals of
  18.5 to 40.5 and 12.1 to 47.4: a depression of 70.5 and 70.3%;
- half of the depression is reached at 0.62 Hz, and 90% of it at 1.18 and 1.40 Hz;
- 1, 2 and 5 Hz do not differ.

**A correction (2026-12-24, issue #188).** Until release 4.10.0 this section read the 29.5 and 29.7%
as the depression, and they are what is left of the reflex. The article does not say it in so many
words: the column of its Table 1 is "Maximum Depression (% of H1)". Three things in it decide. Its
Methods give Hn/H1 × 100, where a lower value is a greater depression; its Discussion finds the legs
more depressed than the arms, whose values are 43.9 and 50.6%; and in its Figure 3 the reflex of the
legs is at about 41% of the first at 1 Hz and 30% at the end. The pairs of `TAU` and `VARIATION` below
were fitted to the curve read the wrong way round. The runs stand; what changes is what they are
compared with.

The article does not give the form of the sigmoid it fits. The comparison below uses, for each leg,
the Hill curve `D = Dmax f^n / (f^n + S50^n)` through those numbers, with `n = ln 9 / ln(f90 / S50)`
(3.4 and 2.7), and takes the mean of the two legs.

Floeter and Kohn (1997) gave trains of 10 pulses of 1 ms at 1 Hz, at least 1 min apart, to 8 people sitting at
rest, at two intensities. The plateau is the mean of pulses 6 to 10. An H reflex of 20% of Mmax at the first
pulse came down to 5%, and one of about 50% (or Hmax, in those who did not reach 50%) to 22%: a depression of 75%
and 56%, as the text gives them. In their Figure 2, read here to about 0.3% of Mmax:

| Pulse | 1 | 2 | 3 | 4 | 5 to 10 |
|---|---:|---:|---:|---:|---:|
| smaller reflex, % of Mmax | 18.8 | 7.0 | 5.2 | 4.5 | 4.5 |
| % of the first | 100 | 37 | 28 | 24 | 24 |
| larger reflex, % of Mmax | 42.2 | 25.9 | 21.1 | 19.9 | 19.9 |
| % of the first | 100 | 61 | 50 | 47 | 47 |

Most of the fall is there at the second pulse, and the plateau comes at the fourth. Until 2026-12-25 this section
had these trains only through the thesis that described the model (Cisi, 2007, its Table 25), which gives 19 → 5%
and 50 → 22% of Mmax, 74 and 56%, with the plateau after five or six pulses. The 74% is still in the description of
the clone B13. The thesis simulated those trains with 1500 ms and 11% and found 20.1 → 4.0% and 49.6 → 26.4% of
Mmax.

The two measures differ: the plateau against the first pulse, and the median of pulses 2 to 10 against the first.
When the plateau comes by the fifth pulse they are close: in the run at 1 Hz with 1500 ms below, 52.3% and 52.1%.

**The depression of a synapse in the engine.** In `SYNAPTIC_DYNAMICS` each synapse is "N" (none),
"D" (depression) or "F" (facilitation) (`SynapseGroup`). With "D", each spike after the first starts
its pulse with the maximal conductance of the last spike, lowered by `VARIATION` percent and then
recovered towards the full value with the time constant `TAU`. In a train of period T, the fraction
of the full conductance at pulse k + 1 is `s(k+1) = a s(k) + (1 − a s(k)) (1 − exp(−T / TAU))`, with
`a = 1 − VARIATION / 100` and `s(1) = 1`. Among the 125 public scenarios of 2026-12-22:
- 70 of configurations 24 to 28 have "N" in all their Ia→motoneuron rows;
- 40 have "D" in all 30, with 4500 ms and 1.7%: `h-reflex-depression` and
  `posterior-root-reflexes`, of configuration 24 (below, issue #151, and section
  14.4), and the 38 clones with the calibrated profile of the ankle (sections 37 and 23.10);
- 15, of the older configurations (14, 16 to 19, 32, 34 to 36, 38, 39, 41, 42 and 44), have "D" in 3
  to 29 of those rows, never in that of the Ia afferents of the soleus on its own S units, 800 of its
  900 motoneurons (`HReflexDepressionTest`);
- every Ia→motoneuron row of the 85 outside the second group has `TAU` = 1500 ms and `VARIATION` =
  11%, also where the type is "N".

**The simulation.** A train is a run of its own, starting from rest: 10 pulses on the nerve PTN of
the public scenario, the first at 5 ms, at 12.65 mA. With seed 1, that intensity gives an H reflex
of 1.57 mV: about half of the Hmax of the scenario (3.2 mV, between 13.6 and 13.9 mA), as in Ceñal
Cisneros et al., and 20% of its Mmax (7.69 mV), as at the lower intensity of Floeter and Kohn. The M
wave and the H reflex of each pulse are measured in the windows of the protocol `hm`. The 30
Ia→motoneuron rows of the scenario are set in three ways:
- "N", as in the scenario;
- "D" with 1500 ms and 11%, the values of the rows;
- "D" with 5000 ms and 2.1%, fitted below to the curve read the wrong way round.

| frequency (Hz) | Ceñal Cisneros et al. (Hill curve) | "N" | "D", 1500 ms, 11% | "D", 5000 ms, 2.1% |
|---:|---:|---:|---:|---:|
| 0.1 | 0.3 | 0.0 | 0.0 | −0.1 (−1.0 to 1.3) |
| 0.2 | 2.3 | 0.0 | −0.9 | 1.7 (−2.2 to 4.6) |
| 0.3 | 7.1 | −0.2 | −1.1 | 5.5 (1.3 to 9.2) |
| 0.5 | 24.0 | 0.1 | 15.8 | 13.0 (3.1 to 18.3) |
| 1 | 57.0 | 0.0 | 47.7 | 21.0 (11.1 to 25.3) |
| 2 | 68.3 | 0.0 | 64.4 | 24.8 (11.7 to 34.2) |
| 5 | 70.2 | 0.0 | 95.0 | 31.2 (16.8 to 42.1) |

Depression in %, 100 minus the median of Hn/H1 with n from 2 to 10. "N" and 1500 ms are seed 1. 5000
ms is the mean of seeds 1 to 3, as the article averages three trains, with the lowest and highest
seed in brackets. At 0.2 and 0.3 Hz the depression with 1500 ms is slightly negative: the
conductance is back to 98.7% or more, and the peak to peak of the EMG need not fall when a few
motoneurons drop out. Near zero, the peak to peak of `emg-SOL` is a floor of noise, which in the
legacy engine scales with the mean of |EMG| over the whole run (`LegacyOutputs`): 0.02 mV in these
trains and 0.03 mV in a run of one pulse. The M wave of every pulse stays within 0.3% of that of the
first.
- **"N"** gives no depression at any rate: the ten reflexes of a train are within 0.012 mV of each
  other.
- **1500 ms and 11%** give none up to 0.3 Hz, where the conductance is back to 98.7% or more of its
  full value after the 3.3 s or more between pulses. They give 16% at 0.5 Hz and 48% at 1 Hz, 8 and 9
  points below the Hill curve, and below the 75% of Floeter and Kohn at the same H reflex of 20% of
  Mmax. They are 4 points below the curve at 2 Hz. At 5 Hz the depression is 95%, 25 points above it,
  and the reflex of the tenth pulse is 0.02 mV. Over the seven frequencies they are the nearest of the
  three to the curve (rms 11 points).
- **5000 ms and 2.1%** come within 2 points of the Hill curve up to 0.3 Hz, and are 11 to 44 points
  below it from 0.5 Hz (rms 26). Between seeds, the depression at 5 Hz goes from 17 to 42%.

**The fit takes a short cut, checked against the runs.** Suppose the Ia afferents fire only with the
pulse, once each. Then every Ia→motoneuron synapse that the pulse reaches has the same history, and
the same fraction `s(k)` at pulse k. Without depression the reflex does not change along a train
("N" above), so nothing else in the scenario carries over from one pulse to the next at these rates.
The H reflex of pulse k is then that of a single pulse with every Ia→motoneuron conductance
multiplied by `s(k)`. That curve was measured from 0.5 to 1 in steps of 0.01, for seeds 1 to 3. It
falls steeply: the reflex halves when the conductance falls by 14, 18 and 16% (seeds 1, 2 and 3).
With it, a pair of `TAU` and `VARIATION` gives the depression at every frequency without a run. A
grid from 100 ms to 28 s and from 0.25 to 30% gives 5012 ms and 2.14%, rounded here to 5000 ms and
2.1%, as the nearest to the curve read the wrong way round, which levels off at 29.6% (rms 2.4 points over
the seven frequencies). Pairs from 3500
to 7100 ms and from 2.0 to 2.5% come within 1.5 times that error. The short cut agrees with the runs
to within 1.6 points at every frequency, for 7000 ms and 1.6% (seeds 1 to 3; an earlier fit to seed
1 alone) and for 5000 ms and 2.1%.

The depression of Ceñal Cisneros et al. levels off from 1 Hz; with 5000 ms and 2.1% it still rises,
from 21% at 1 Hz to 31% at 5 Hz. With `TAU` several times the period, little of what a pulse takes
comes back before the next, and the median of pulses 2 to 10, which is that of the sixth pulse,
depends more on the number of pulses than on the rate. A longer train would fall further at 5 Hz;
the article does not say whether the depression of people does. The pair depends on how steeply the
reflex falls with the conductance at the intensity of the test, and that depends on the thresholds
of configuration 24 discussed above and on the seed.

The defaults of the scenario and of configuration 24 are unchanged. The 5000 ms and 2.1% are a
measure, fitted at one intensity to a curve rebuilt from the summary of an article and read the wrong
way round; which set of people the depression should follow was settled by issue #151, below.

**With the thresholds of section 14.2, 4500 ms and 1.7% do not follow Ceñal Cisneros et al.: they were
fitted to the curve read the wrong way round (issues #151 and #188).** The authors chose the people of Ceñal Cisneros et al. as the target of the fit, with the
trains of Floeter and Kohn only as a check, and one pair of `TAU` and `VARIATION` in the "D" of the
engine, with no new model of depression. The base is `h-reflex-m-wave`
(section 14.2), seeds 1 to 3.
- **The test intensity.** 5.55 mA, with the stored pulse of 1 ms, gives an H reflex of 48 to 52% of
  Hmax in the three seeds (3.57 to 3.91 mV), with no M wave. In this base the reflex rises from
  nothing to Hmax between about 5.2 and 6.7 mA, so the intensity was set on a grid of 0.02 mA.
- **The short cut.** At 5.55 mA the reflex halves when every Ia→motoneuron conductance falls by 13
  to 15% (seeds 1 to 3), against 14 to 18% in the base above. On the grid of the short cut the
  pair nearest to that curve is 4467 ms and 1.70% (rms 1.9 points over the seven rates), rounded to 4500
  ms and 1.7%. Pairs from 3.2 to 7.1 s and from 1.46 to 1.99% come within 1.5 times that error. The pair of
  the base above, 5000 ms and 2.1%, gives 4.6 points here.
- **The runs.** Trains of 10 pulses at 5.55 mA with 4500 ms and 1.7% in the 30 Ia→motoneuron rows:

| frequency (Hz) | Ceñal Cisneros et al. (Hill curve) | short cut | runs: mean of seeds 1 to 3 (lowest and highest seed) |
|---:|---:|---:|---:|
| 0.1 | 0.3 | 0.5 | −0.5 (−1.1 to −0.3) |
| 0.2 | 2.3 | 2.1 | 0.9 (0.3 to 1.5) |
| 0.3125 | 7.9 | 5.4 | 6.5 (2.4 to 10.8) |
| 0.5 | 24.0 | 9.9 | 8.9 (6.6 to 13.1) |
| 1 | 57.0 | 20.5 | 20.5 (19.4 to 21.4) |
| 2 | 68.3 | 29.0 | 27.8 (24.7 to 29.5) |
| 5 | 70.2 | 32.1 | 31.8 (29.8 to 35.1) |

The runs come within 1.4 points of the Hill curve up to 0.3125 Hz, and are 15 points below it at 0.5 Hz
and 36 to 41 points below it from 1 Hz (rms 26). They are within 1.2 points of the short cut. At 1, 2
and 5 Hz they are outside the 95% intervals of the maximal depression of the article (59.5 to 81.5% in
the right leg, 52.6 to 87.9% in the left). The levelling from 1 Hz is not reproduced either: the
depression still rises from 20.5% at 1 Hz to 31.8% at 5 Hz, beyond the spread of the seeds, where the
article finds no difference among 1, 2 and 5 Hz.
- **0.3125 Hz in place of 0.3 Hz.** The period of 0.3 Hz, 3333.33 ms, is not a multiple of the
  step. The train advances one period when the time is a period or more past the start of the last
  pulse, and the pulse lasts while the time is within 1 ms of that start, inclusive
  (`NerveStimulation`, as in the original). So the first pulse lasts 21 steps, 1.05 ms; from the
  second on its start falls between two steps, and it lasts 20, 1.00 ms: 2.7% less charge with
  `tauSensory` 1.0 ms. On the steep rise of this base that is enough. Without depression the reflex
  goes from 3.64 mV at the first pulse to 2.60 mV at the others (seed 1), a step that is not a
  depression, and with 4500 ms and 1.7% the runs at 0.3 Hz give 33.2%. A period of 3200 ms, 0.3125
  Hz, falls on the steps, as do those of the other rates of the table. Since engine `pls1` the
  option `pulseSteps` gives every pulse of a train the same steps (section 14.3).
- **Without depression** the train at 1 Hz hardly changes. The reflexes of pulses 2 to 10 are 2%
  above the first (3.71 against 3.64 mV, seed 1), with one motoneuron more (460 against 459): the
  train starts from rest at 5 ms.
- **Floeter and Kohn do not follow.** With the same pair, at 1 Hz, the plateau of pulses 6 to 10 is
  17.7% below the first pulse when that reflex is 17 to 23% of Mmax (5.42 mA), and 12.4% below it
  when the reflex is 49 to 53% of Mmax (8.0 mA), against 75% and 56%. The short cut gives 18.0 and
  12.6%. The 1500 ms and 11% of the thesis give 38 and 25% on this base (short cut), against the
  80% and 47% the thesis simulated with its own model.

**The clone.** `h-reflex-depression` (B13) carries the pair, with "D"
in the 30 `AF Ia-MN *` rows, on the keys of `h-reflex-m-wave`, written again
from the original. It stores the train of 10 pulses of 5.55 mA at 1 Hz, in 9055 ms. As stored (seed
1), the reflex goes from 3.64 mV at the first pulse to 2.65 mV at the tenth (459 to 398
motoneurons), a median of 78.6% of the first over pulses 2 to 10, where the Hill curve leaves 43%. The rows
of the matrix name it. The clone and version 1 of the profile of the ankle kept the pair as published. Since issue #194 the clone is on version 5 of the profile, with the
pair below (section 37.15).

**A pair for the curve read the right way: 2500 ms and 7.5% (issue #188).** It is for version 2 of the profile
of the ankle and the later ones; the public scenarios on version 5 have it since issue #194. The target, the short cut and the rule are those of issue #151: the
smallest rms error over the seven rates, with one pair of `TAU` and `VARIATION`. The base is
`legacy-h-reflex-m-wave` with the profile of the ankle and the candidates for its version 2 (the chain fibre on, the
sustained persistent calcium with `gammaCa` 0.30 and the triceps surae at 38 N/cm², section 46.5), the Ia
synapses at 330 and the four muscles on. The intensity is that of half of Hmax in each seed, 5.547, 5.578 and 5.480 mA.
There the reflex halves when the conductance falls by about 15%.

| depression (%) at | 0.1 Hz | 0.2 | 0.3125 | 0.5 | 1 | 2 | 5 | rms |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| people (Hill curve) | 0.3 | 2.3 | 7.9 | 24.0 | 57.0 | 68.3 | 70.2 | |
| 4500 ms, 1.7% (short cut) | 1.0 | 4.2 | 7.9 | 13.4 | 21.8 | 28.8 | 32.6 | 24.9 |
| 1500 ms, 11% (short cut) | 0.1 | 2.0 | 7.4 | 18.7 | 41.9 | 67.7 | 90.2 | 9.7 |
| 2500 ms, 7.5% (short cut) | 0.7 | 5.9 | 14.2 | 27.5 | 47.7 | 66.4 | 81.4 | 6.3 |
| 2500 ms, 7.5% (runs, mean of seeds 1 to 3) | 0.7 | 4.8 | 14.4 | 27.1 | 47.6 | 65.9 | 81.5 | 6.3 |
| the same, lowest and highest seed | −0.1, 2.0 | −0.8, 10.6 | 12.0, 18.8 | 23.2, 29.3 | 47.2, 48.5 | 59.6, 70.2 | 80.4, 83.0 | |

- **The runs give the short cut** to within 1.2 points at every rate. Those of 2 and 5 Hz with seed 1 were made on two
  machines and are the same.
- **The levelling from 1 Hz is not reproduced.** The model is 9 points below the people at 1 Hz and 11 above them at 5
  Hz, inside the 95% interval of the plateau of the left leg (52.6 to 87.9%) and at the edge of that of the right (59.5 to
  81.5%). One pair whose depression grows with the rate cannot give both.
- **The minimum is shallow.** From 2500 ms with 7.5% to 3000 ms with 6.5% the error is the same to 0.2 points: a slower
  recovery makes up for a smaller fall. The pair is one of a family, and not a measure of the synapse.
- **It is tuned** to these people, and says nothing of a pair of pulses (section 14.5).

Step 0.05 ms, engine `…-cmp1`, on an AMD Ryzen 5 7500X3D with Windows 11 and Java 25.0.5.

### 14.2 The thresholds of the Ia afferents, the sensory time constant and the Ia synapse

**With the thresholds of the Ia afferents at 0.35 times those of configuration 24, `tauSensory` =
1.0 ms and the Ia synapses on the motoneurons at 0.55 times their conductance, the H reflex comes
before the M wave at every width, as in people, and Hmax/Mmax no longer depends on the width**
(issue #148). Over seeds 1 to 3:
- the ratio of the thresholds goes from 0.69–0.72 at 50 µs to 0.37–0.38 at 2000 µs, against
  medians of 0.80 to 0.39;
- Hmax/Mmax is 0.48 to 0.58, within 0.03 of itself across the widths, against medians of 0.47 to
  0.54;
- the chronaxies are 512 to 518 µs for the M wave and 1023 to 1029 µs for the H reflex, against
  medians of 575 µs (quartiles 471 to 635) and 1116 µs (815 to 1274) with this processing.

Lagerquist and Collins (2008, Muscle Nerve 37:483, doi 10.1002/mus.20957) also found Hmax/Mmax
unchanged from 50 to 1000 µs in 12 people. The M wave at Hmax reproduces at only 13 of the 24
widths and seeds (below). These are measures; the defaults are unchanged.

**The base** is `legacy-h-reflex-m-wave` with the keys that issue #139 gives its clone:
- the motoneurons of the GM, GL and TA switched on (issue #82);
- the MUAP keys of the ReMoto_AIDP scenarios in the four muscles, and their
  `axonVelocityDistribution`;
- `thresholdModel` "charge" on the PTN;
- `recurrentDischarge` 0.03 in the soleus.

Step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1`.

**Configuration 24 spreads the axon thresholds.** Every axon threshold gets a Gaussian noise with a
coefficient of variation of 5% (`axonThresholdSTD`), drawn once per axon and proportional to the
threshold. So a factor on the two thresholds of a row multiplies every threshold of that row. In
the base, with a pulse of 1 ms:
- the first motor axons fire at 10.7 to 10.75 mA (seeds 1 and 2);
- 66 to 74 have fired at 12.0 mA.

**The H reflex as a function of two intensities.** With the threshold by charge, a pulse of width
`D` and intensity `I` fires an axon whose threshold at 1 ms is `T` when `I · e(τ, D) > T`, with
`e(τ, D) = (1 − exp(−D / τ)) / (1 − exp(−1 ms / τ))` and `τ` the time constant of its kind
(`LeakyCharge`). `D` is the duration the pulse runs: one step more at 500, 1000 and 2000 µs, and
1050 µs for the "1 ms" pulse (section 14). So which axons fire depends only on two intensities
equivalent to a pulse of 1 ms, one for the motor axons and one for the Ia. H and M are then
functions of these two and of the strength of the Ia synapse. They were measured once, as a map:
- **The grid.** With a pulse of 1 ms, the intensity sets the motor axons, and a common factor on
  the thresholds of the Ia rows sets which Ia fire. That gives 15 motor intensities from 9.0 to
  21.5 mA and 16 Ia intensities from 7 to 23 mA: 240 runs per gain, by
  `remoto sweep --design`.
- **The gains.** The GMAX of every `AF Ia-MN *` row times 0.4, 0.5, 0.55, 0.6, 0.7, 0.8 and 1, seed
  1.
- **The M wave alone,** every 0.05 mA from 9 to 22 mA, seeds 1 and 2.
- **The other pools off.** The map leaves the motoneurons of the GM, GL and TA off, for speed.
  They do not reach the soleus: its M wave at 12.2 mA is 4.360 mV with them and without them.

A set of Ia thresholds (a common factor `σ`), `tauSensory`, `tauMotor` and a gain then gives the
curves of the eight widths by interpolation. They go through the processing of section 14.
Against the direct sweeps of the set below, at seed 1, the prediction gets:
- the ratio of the thresholds within 0.01 at every width;
- the chronaxies within 15 µs;
- Hmax/Mmax within 0.03.

**The search.** 1078 sets:
- `σ` from 0.25 to 1;
- `tauSensory` from 0.65 to 1.35 ms;
- `tauMotor` 0.45 and 0.484 ms;
- the seven gains.

Each set is scored over 27 measures: the ratio of the thresholds, Hmax/Mmax and the M wave at Hmax
at each width, the two chronaxies and the criterion. The score is the sum of the squared distances
to the median of the people, in half interquartile ranges.
- **The defaults** (`σ` = 1, gain 1) have 3 of the 27 inside the quartiles of the people.
- **53 sets have 26 or 27 inside.** All have `σ` from 0.325 to 0.4, `tauSensory` from 0.8 to
  1.35 ms and gain 0.55 or 0.6, with either `tauMotor`. `tauMotor` changes only the chronaxie of
  the M wave, which stays inside the quartiles (515 or 555 µs).
- **What each parameter sets.**
  - `σ` moves the reflex along the intensity, so it sets the ratio of the thresholds.
  - `tauSensory` sets how that ratio changes with the width, and the chronaxie of the H reflex.
    With the default 0.65 ms (`σ` = 0.35, gain 0.55), the ratio goes only from 0.59 to 0.43 and
    the chronaxie of the H reflex is 740 µs.
  - The gain sets Hmax/Mmax.
- **The two time constants in the literature.** Mogyoros, Kiernan and Burke (1996, Brain 119:439,
  doi 10.1093/brain/119.2.439) give a strength–duration time constant of 665 ± 182 µs from
  compound sensory potentials and 459 ± 126 µs from compound muscle potentials, near the defaults
  of 0.65 and 0.45 ms. The H reflex of the people of Krenn et al. fits an exponential with
  τ = 1156 µs (median, section 14), longer than that of those sensory potentials.

**The gain sets Hmax/Mmax.** The table has the H reflex with every Ia fired and no motor axon: a
pulse of 1 ms at 9.0 mA, with the Ia thresholds times 9/23. It is the base with the GM, GL and TA
on. Mmax is 15.8, 14.7 and 12.1 mV in seeds 1, 2 and 3.

| gain | 0.40 | 0.50 | 0.54 | 0.56 | 0.60 | 0.70 | 0.80 |
|---|---|---|---|---|---|---|---|
| H / Mmax, seeds 1, 2, 3 | 0.13, 0.14, 0.18 | 0.35, 0.41, 0.43 | 0.46, 0.49, 0.49 | 0.48, 0.54, 0.56 | 0.59, 0.64, 0.65 | 0.70, 0.72, 0.78 | 0.74, 0.73, 0.81 |
| motoneurons in the reflex, of 900 | 347 to 355 | 553 to 558 | 628 to 630 | 661 to 668 | 727 to 735 | 807 | 816 to 817 |

Between 0.4 and 0.66 the reflex grows steeply. Past 0.7 it stays at about 810 motoneurons. With
the gain of configuration 24, every Ia that fires before the M wave gives Hmax/Mmax well above that
of the people: this is the test with the Ia halved, in section 14 (0.70 to 0.87). A gain of 0.55
puts Hmax/Mmax at about 0.5.

**The set, measured directly.**
- **The values:**
  - `σ` = 0.35: the Ia of the PTN from 6.3 to 3.15 mA at 1 ms;
  - `tauSensory` = 1.0 ms;
  - `tauMotor` = 0.45 ms, the default;
  - gain 0.55: GMAX 330 in place of 600 in every `AF Ia-MN *` row.
- **The runs.** `remoto sweep --protocol hm` at each width, with 79 or 80 intensities from below
  the first Ia to past the last motor axon, seeds 1 to 3, and the processing of section 14.

| width (µs) | H threshold / M threshold: people | the set, seeds 1, 2, 3 | Hmax/Mmax: people | the set | M wave at Hmax (% of Mmax): people | the set |
|---:|---|---|---|---|---|---|
| 50 | 0.80 (0.68–0.97) | 0.71, 0.72, 0.69 | 0.50 (0.32–0.65) | 0.48, 0.52, 0.55 | 22 (5–33) | 13, 21, 21 |
| 100 | 0.74 (0.66–0.88) | 0.69, 0.70, 0.67 | 0.53 (0.29–0.66) | 0.48, 0.51, 0.55 | 16 (4–30) | 4, 20, 20 |
| 200 | 0.65 (0.62–0.81) | 0.65, 0.66, 0.63 | 0.52 (0.37–0.66) | 0.48, 0.52, 0.55 | 12 (6–29) | 14, 18, 18 |
| 300 | 0.60 (0.55–0.72) | 0.62, 0.62, 0.60 | 0.47 (0.34–0.73) | 0.48, 0.52, 0.55 | 7 (4–34) | 2, 20, 20 |
| 500 | 0.54 (0.51–0.66) | 0.55, 0.56, 0.53 | 0.49 (0.38–0.72) | 0.48, 0.52, 0.57 | 7 (3–24) | 1, 19, 20 |
| 700 | 0.49 (0.44–0.56) | 0.52, 0.52, 0.50 | 0.51 (0.35–0.74) | 0.49, 0.52, 0.57 | 7 (5–18) | 3, 0, 20 |
| 1000 | 0.47 (0.41–0.58) | 0.46, 0.46, 0.44 | 0.54 (0.35–0.72) | 0.49, 0.53, 0.58 | 8 (6–10) | 15, 1, 20 |
| 2000 | 0.39 (0.37–0.56) | 0.38, 0.38, 0.37 | 0.53 (0.34–0.75) | 0.50, 0.54, 0.57 | 8 (3–21) | 0, 2, 6 |

People: median and quartiles of the 12. Every ratio of the thresholds and every Hmax/Mmax of the
set is inside the quartiles; seed 3 at 2000 µs is at the edge (0.3670, the first quartile 0.3667). Also, in seeds 1, 2 and 3:
- **The criterion** is 24.2, 26.1 and 28.0% of Mmax, against 23.9% (quartiles 19.4 to 34.8).
- **Mmax** is 16.0 to 15.2, 14.9 to 14.2 and 12.5 to 11.8 mV, from 50 to 2000 µs: inside the
  quartiles of the people (7.6 to 16.9 mV), and 4 to 6% lower at 2000 µs than at 50 µs. The
  medians of the people are 10.8 and 10.3 mV at those widths, and the article finds no effect of
  the width.
- **The time constants of the exponential** are 451 to 456 µs for the M wave and 998 to 1008 µs
  for the H reflex, against medians of 484 and 1156 µs.
- **The rheobases** of the Weiss curve are 8.8 to 9.0 mA for the M wave and 3.3 to 3.4 mA for the H
  reflex, a ratio of 0.37 to 0.38. With this processing the people give 12.1 and 5.6 mA (0.47, the
  ratio of the means; 0.46 until issue #142, the ratio of the rounded values),
  and the article gives 12.5 and 6.7 mA.

**The M wave at Hmax does not settle.** The H reflex reaches its maximum when every Ia has fired,
at about 7 mA for a pulse of 1 ms. It stays flat until the first motor axons, at about 10.7 mA.
Where they start, the window of the reflex gains about 0.1 mV before the collisions take it down.
The maximum falls either at the start of the plateau, with the M wave under 3% of Mmax, or at that
step, near 20%. The two differ by a few hundredths of a millivolt, so the measure jumps between
them with the width and the seed: 13 of the 24 are inside the quartiles of the people. In people
the H reflex peaks with a small M wave already there. A spread of the Ia thresholds that reaches
those of the motor axons would give that, but it was not tested, and it would bring back some
dependence of Hmax on the width.

**The chronaxie of the H reflex**, with `tauSensory` = 1.0 ms, is inside the quartiles of the
people with the processing of section 14. It is above the interval of the article, 874 µs (759 to
990); section 14 explains the difference. The prediction puts 0.9 ms at 964 µs, inside both, with
the same 27 of 27 inside the quartiles (`σ` = 0.35, gain 0.55). That set was not run directly.

**The clone.** `h-reflex-m-wave` carries the set, with `tauSensory` 1.0 ms,
on the keys of `h-reflex-m-wave-published-ia` (issue #139), whose recurrent discharge of the
soleus is 0.023 in place of the 0.03 of the base above. Measured again in it with the same
processing, seeds 1 to 3, it gives the same ratios of the thresholds, chronaxies and maximal M
wave to the digits given above, Hmax/Mmax within 0.01 of them (0.48 to 0.58) and the criterion at
24.2 to 27.9% of Mmax. The M wave at Hmax moves at four widths of seed 2, where the reflex is flat
(24, 22, 23 and 19% at 100, 200, 500 and 700 µs): 0 to 24% of Mmax, inside the quartiles at 13 of
the 24 widths and seeds, as above. The rows of the matrix name it. The F wave was not measured in it: the reflex decides how many somas the
antidromic spikes invade (section 20), and the clone changes the reflex.

**What is not settled here.**
- **Which set enters a scenario** is a decision of the authors of the model (CONSTITUTION §3), with
  the scientific review of CONTRIBUTING §7. Issue #148 records it: the set with `tauSensory` 1.0 ms.
- **How far it holds.** The set is fitted to the 12 people of one study, at one integration step
  (0.05 ms). It keeps the distribution of the Ia thresholds of configuration 24: a range of 2 to 1,
  with the 5% noise. The map used one seed, and the direct sweeps three.
- **The depression of the reflex** with the rate of the pulses (section 14.1) was fitted with the
  thresholds of configuration 24 and depends on them (issue #151).

The defaults of the scenario, of the threshold by charge and of configuration 24 are unchanged.

### 14.3 How many steps each pulse of a train lasts

**In a train whose period is not a whole number of steps, the first pulse of 1 ms lasts 21 steps of
0.05 ms and most of the others 20: 4.8% less charge in the stimulus, and 1.3 to 2.8% less in an axon
that leaks with a time constant of 0.45 to 1.0 ms. The option `pulseSteps` (scenario settings
`nerveStimulus`, issue #156, engine `pls1`) gives every pulse the same number of steps; it is off by
default, and with it the H reflex at 3 Hz stops following the steps of the pulses.**

**The rule of the original.** The pulse is on at every step whose time is within `pulseWidth` of the
start of the pulse, both ends included (section 14), and the start of each pulse is the start of the
one before plus the period. A start that falls on a step gives 21 steps to a pulse of 1 ms, and one
between two steps gives 20, give or take the rounding of the times. Measured in `NerveStimulation`
alone, a train of pulses of 1 ms from 5 ms on, step 0.05 ms:

| train | pulses | steps of each pulse |
|---|---:|---|
| 0.1, 0.2, 0.3125, 0.5, 1, 2, 5, 10, 20, 25, 40, 50, 80, 100 Hz (the period is a whole number of steps) | all | 21 |
| 0.3, 3, 7, 15, 30, 33, 60, 70, 90 Hz (it is not) | the first | 21 |
| | the others | 20, but for 0 to 3 of them with 21 |
| 20 Hz modulated by a sine of ±5 Hz at 1 Hz, 60 s | 1200 | 24 of 19, 1175 of 20, 1 of 21 |
| a ramp from 1 to 20 Hz in 10 s | 107 | 1 of 19, 105 of 20, 1 of 21 |
| the second pulse of a pair (`NerveVO.setPaired`, which no scenario sets) | 1 | 20, after a first of 21 |

Off the steps, each train had 101 pulses at most. At 0.025 ms the pattern is the same with 41 and 40
steps, and at 0.005 ms with 201 and 200, so the difference of charge shrinks with the step: 4.8, 2.4
and 0.5% of the pulse. A pulse that starts just before the end of the train is cut by it.

**The option.** `"first"` gives every pulse the steps of the first one of the train (21 of them for
1 ms at 0.05 ms), and `"width"` gives every pulse `round(pulseWidth / step)` steps (20). Under both,
each pulse starts at the step where the original starts it, and one that starts by the end of the
train lasts whole. `"first"` keeps the thresholds of a scenario that was adjusted with one pulse;
`"width"` makes the pulse last its width, and with a threshold by charge it raises every threshold
of the first pulse. Which of them a scenario should have, if any, is a decision of the authors of
the model (CONSTITUTION §3); without the setting every pulse is the original's, and no reference
changed.

**What it does to the H reflex.** `h-reflex-m-wave` (threshold by charge,
`tauSensory` 1.0 ms), peak to peak of `emg-SOL` from 20 to 50 ms after each pulse, with no
depression of the Ia synapses in the scenario. At 5.55 mA, on the steep rise of the reflex, seed 1:

| train | rule | H reflex of each pulse (mV) |
|---|---|---|
| 3 Hz, 10 pulses | original | 3.64 2.60 2.60 3.71 2.59 2.59 2.59 2.60 2.60 3.71 |
| | `first` | 3.63 to 3.73 |
| | `width` | 2.59 to 2.60 |
| 3.125 Hz, 10 pulses | original, `first` (the same output) | 3.63, then 3.71 to 3.72 |
| | `width` | 2.59 to 2.60 |
| 0.3 Hz, 3 pulses | original | 3.64 2.60 2.60 |
| | `first` | 3.64 3.72 3.72 |
| | `width` | 2.59 2.60 2.60 |

The pulses of 3 Hz that give the larger reflex are those of 21 steps, the first, the fourth and the
tenth. Seeds 2 and 3, 4 pulses at 3 Hz, do the same: 3.90 2.71 2.69 3.89 and 3.57 2.58 2.59 3.58 mV
in the original, 3.89 to 3.91 and 3.57 to 3.58 with `first`, 2.67 to 2.71 and 2.58 with `width`. One
step is then worth 1.0 to 1.2 mV of reflex, 28 to 31% of it, at this intensity: a train off the
steps shows a fall from the first pulse to the second that is not a depression (section 14.1).

Where the reflex is flat the step hardly counts. At 12 mA, 3 Hz, 4 pulses, seed 1, the H reflex is
7.5 to 8.0 mV under the three rules, within 0.01 mV of each other pulse by pulse, and the M wave
3.03 to 3.09 mV, within 0.05 mV. At 10.7 mA, where the first motor axons fire, with 4 pulses at 3 Hz
and the M wave from 2 to 20 ms, the step shows in one seed of three: with seed 1 the M wave is 0.055
0.024 0.032 0.049 mV in the original, larger at its pulses of 21 steps, 0.045 to 0.055 with `first`
and 0.024 to 0.034 with `width`. With seeds 2 and 3 (0.03 to 0.04 and 0.32 to 0.33 mV) the three
rules agree within 0.002 mV, and the H reflex, 6.4 to 7.6 mV there, within 0.001 mV in the three
seeds.

**The public scenarios with a train.** Both use the threshold by current, with which an axon fires
at the first step above its threshold, so the duration cannot matter:

- `legacy-antidromic-stimulation`, 60 Hz then 120 Hz for 300 ms: 19 pulses, the first of 21
  steps, 17 of 20, and the last, which starts at the end of the train, of 1. Its 31 outputs are
  identical under the three rules (seed 1);
- `legacy-fatigue-mg`, 60 trains of 13 pulses: the 780 pulses last 21 steps. The 43 outputs of
  its first 2.5 s are identical under the three rules (seed 1).

With the threshold by charge added to them, a test and not a proposal, the outputs of the second
stay identical and 19 of the 31 of the first change, for the last pulse alone: cut to one step in
the original, it lasts whole with the option, and the soleus fires 95 spikes in place of 90.

### 14.4 The posterior roots: are the Ia afferents enough?

**A stimulus of the Ia afferents of the four muscles of the ankle alone, near their entry into the
cord, gives a posterior root reflex of the soleus with the latency and the size of that of people,
and, with a sensory time constant of 0.3 ms, their strength-duration curve. It does not give its
depression by a second pulse: 50 ms after the first, the second reflex of the people is 0.02 of the
first, that of the model 0.43** (issue #110). So the Ia afferents are enough for the latency and the
size of the reflex, and not for its depression.

**The people** are the 12 of Krenn et al. (2026), with transcutaneous spinal stimulation (TSS):
- **single pulses**: the TSS responses of their figshare file (`datasets/krenn2026.md`), eight widths
  from 50 to 2000 µs, through the processing of section 14. The window of the reflex is that of the
  mean waveform, searched from 10 to 45 ms after the pulse, and the criterion is half of the
  participant's maximal reflex averaged over the widths. The maximal reflex of a width is the largest
  median of three successive intensities; I10 and I90 are the intensities at which the isotonic fit
  reaches 10 and 90% of it. The onset of the H reflex and the Mmax are those of the same participant
  with the stimulus of the tibial nerve;
- **pairs of pulses**: the raw files of their OSF project (`datasets/osf-ykhmj.md`), pulses of
  1000 µs with the unipolar electrode, intervals of 25 to 400 ms, 12 participants in session 1 and 6
  in session 2. For each muscle and participant, the window is that of the mean response to the first
  pulse of all the pairs, from 8 to 50 ms, after the median of the 10 to 2 ms before the pulse is
  taken off. In each pair the ratio is the peak to peak of the second response over that of the
  first, in the same window counted from each pulse, in the pairs whose first response is at least
  0.1 of the participant's largest. Each participant gives the median ratio of each interval. The
  first reflex of the soleus is 0.63 of the participant's maximal reflex at 1000 µs in the figshare
  file (quartiles 0.51 to 0.86). In two people it is larger (2.4 and 5.8 times), so the two
  recordings differ.

**The model** is `posterior-root-reflexes`, the keys of
`h-reflex-depression` (section 14.1) with these changes:
- the PTN and the CPN are stimulated together, 2 cm from the entry of the afferents into the cord,
  with the 0.80 m from the cord to the end plate kept;
- the Ia afferents of the MG and of the TA are switched on, those of the TA with the thresholds of
  those of the PTN;
- the thresholds of the motor axons are 100 times those of configuration 24, out of reach;
- `nerveStimulus` has the threshold by charge on both nerves, with `tauSensory` 0.3 ms.

The interneurons are off, as in its base, and so are the Ib and group II afferents. Seeds 1 to 3,
step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1`. The
widths are run with 37 intensities each, on a grid that follows the exponential of the time
constant, and go through the processing of the people. The Mmax is that of the nerve in the base,
15.42, 14.46 and 11.97 mV (section 14.2). The pairs are run at 5.8 mA, a first reflex of 0.52 to
0.68 of the maximum. The onsets are those of one run near the maximum (9 mA; with 1.0 ms, 8 mA)
through the window of the people, and the H reflex is that of the base at 6.3 mA. The intensities
of the model, 5 to 6 mA at 1 ms, do not compare with those of the electrode on the skin, 26 to 145
mA in the pairs; the ratios do.

| | people: median (quartiles) | `tauSensory` 1.0 ms | 0.3 ms, the clone |
|---|---|---:|---:|
| onset of the reflex (ms) | 20.3 (18.4–21.5) | 19.25–19.4 | 19.0–19.15 |
| onset of the H reflex minus that of this reflex (ms) | 10.9 (9.9–12.2) | 9.35–9.45 | 9.6–9.75 |
| maximal reflex / Mmax | 0.64 (0.52–0.74) | 0.52–0.53 | 0.52–0.54 |
| chronaxie, Weiss (µs) | 320 (279–354) | 1029–1033 | 344–345 |
| τ of the exponential (µs) | 295 (259–333) | 1007–1009 | 300 |
| threshold at 50 µs / threshold at 1000 µs | 6.19 (5.48–6.76) | 13.29–13.33 | 6.28–6.29 |
| I90/I10 at 50 µs | 1.20 (1.17–1.38) | 1.22–1.25 | 1.22–1.25 |
| I90/I10 at 300 µs | 1.40 (1.25–1.51) | 1.22–1.25 | 1.22–1.25 |
| I90/I10 at 1000 µs | 1.41 (1.30–1.66) | 1.22–1.26 | 1.23–1.26 |

People: median and quartiles of the 12. Model: seeds 1 to 3. The range of the people's interval
between the two onsets is 8.5 to 13.25 ms.

| interval (ms) | soleus: people | soleus: model | TA: people | TA: model |
|---:|---|---|---|---:|
| 25 | 0.01 (0.01–0.06) | 0.24 (0.24–0.33) | 0.15 (0.07–0.17) | 0.26 |
| 50 | 0.02 (0.01–0.13) | 0.43 (0.41–0.51) | 0.18 (0.09–0.24) | 0.77 |
| 100 | 0.14 (0.07–0.53) | 0.89 (0.88–0.89) | 0.23 (0.15–0.31) | 0.98 |
| 200 | 0.64 (0.47–0.84) | 0.93 (0.89–0.93) | 0.60 (0.44–0.81) | 1.00 |
| 400 | 0.52 (0.35–0.73) | 0.93 (0.90–0.95) | 0.45 (0.35–0.68) | 1.01 |

The second reflex over the first. People: session 1, median and quartiles of 11 participants at
25 ms and 12 at the other intervals. Model: median of seeds 1 to 3 (their range for the soleus).
Session 2 gives the same in the soleus: 0.01, 0.02, 0.09, 0.52 and 0.49. The gastrocnemii of the
people follow the soleus: MG 0.05, 0.05, 0.31, 0.71 and 0.55, LG 0.05, 0.06, 0.16, 0.59 and 0.50
(session 1). Those of the model respond little at 5.8 mA (0.08 to 0.16 mV the MG, 0.02 to 0.03 mV
the LG, against 4.2 to 4.8 mV the soleus), and their ratios were not taken. Five files of `ID09`
carry an interval in their name that is not the one in the file (`datasets/osf-ykhmj.md`); the
spacing of the marks gives the interval used.

**The latency and the size reproduce.** The onset of the reflex is inside the quartiles of the
people. Its interval to the H reflex is inside their range and below their first quartile: it is the
time the Ia afferents take from the knee to the stimulated site, 0.58 m at 62 to 67 m/s here. Even
at the entry into the cord the 0.6 m of the base take 9.3 ms at the mean velocity, so the 10.9 ms of
the people leave room only for a site near the entry. A site where the roots leave the spinal canal,
some 15 cm further, would shorten the interval by about 2.3 ms. The maximal reflex over Mmax is at
the first quartile of the people.

**The strength-duration curve is that of the time constant.** Every Ia afferent of the model
integrates the pulse with the same `tauSensory`, so the thresholds of the reflex at the widths follow
one exponential with that time constant (section 14). With the 1.0 ms of the nerve (section 14.2)
the chronaxie is three times that of the people. The roots of the people integrate faster than their
nerve: the chronaxie of their H reflex is 1116 µs with the same processing. With 0.3 ms the curve is
that of the people, and nothing else in the table moves: the threshold at 1 ms goes from 5.6 to
5.8 mA in seed 1, and the maximal reflex, the onsets and the recruitment stay where they were. The
authors chose 0.3 ms for the clone. One thing the time constant does not give: the recruitment of
the people widens with the width (I90/I10 from 1.20 at 50 µs to 1.41 at 1000 µs) and that of the
model does not (1.22 to 1.26 at every width), since a width only scales the thresholds of the model.

**The depression does not reproduce.** In the people the second reflex is almost abolished up to
50 ms, still small at 100 ms, and back to about half at 200 to 400 ms, lower at 400 ms than at 200 ms
in both sessions. In the model the second reflex is smaller only through the motoneurons that fired
at the first pulse: the Ia synapses on the motoneurons fall by 1.7% per spike (section 14.1), and
there is no interneuron. It is 0.24 of the first at 25 ms, 0.43 at 50 ms and about 0.9 from 100 ms
on, above the third quartile of the people at every interval. The pair of the depression of the Ia
synapses is fitted to trains of 0.1 to 5 Hz and recovers in 4.5 s; one pair of `TAU` and `VARIATION`
was not tested against these pairs. What the model lacks for it is not settled here. The candidates:
- a depression of the Ia synapse after one spike that is deep and recovers in a few hundred ms,
  besides the slow one of section 14.1;
- the inhibition from what the roots carry besides the Ia afferents: the Ib and group II afferents,
  off here;
- the recurrent inhibition the first reflex itself sets off, with the Renshaw cells off here;
- the presynaptic inhibition of the Ia terminals.

The motor axons of the ventral roots, which a stronger stimulus over the spine can reach, are out
of reach here by construction.

**The clone.** `posterior-root-reflexes` stores a pair of pulses of 5.8 mA,
50 ms apart. Run as stored, seeds 1 to 3, the first reflex of the soleus is 4.20, 4.83 and 4.34 mV
and the second 1.74, 2.10 and 2.21 mV (0.41 to 0.51 of the first), from 494 to 516 motoneurons at
the first pulse. There is no M wave: the window from 0 to 9 ms after the pulse holds only the noise
of the EMG, up to 0.07 mV.

**What is not settled here.**
- **The site of the stimulus and the time constant** of the roots are choices of the authors
  (CONSTITUTION §3), recorded in issue #110: 2 cm, and 0.3 ms.
- **The TA** takes the Ia thresholds of the PTN and the Ia synapse of configuration 24; no data of
  this section measure its reflex against Mmax.
- **The gastrocnemii** respond little; their reflexes were not compared with those of the people,
  whose figshare file holds only the soleus.
- **The depression by a pair of pulses** needs a model change, the subject of an issue of its own.

The defaults, the public scenarios and the base clone are unchanged.

### 14.5 The depression by a pair of pulses: the mechanisms the model has, and a fast depression

**What is measured (issue #163).** The candidates of section 14.4, one at a time, on the clone of that
section (`posterior-root-reflexes`): a pair of pulses of 1000 µs and 5.8 mA over the
posterior roots, 25, 50, 100, 200 and 400 ms apart, the windows of section 14.4, seeds 1 to 3, step
0.05 ms. Each mechanism is switched on with the values that configuration 24 stores for it, since the
clone keeps its synapses, its dynamics and its miscellaneous values and only leaves its neurons off
(`ACTIVE` 0 in `NEURON_TYPE`). The presynaptic inhibition has no values in configuration 24; it takes
those of section 28 (latency 20 ms, τ 100 ms).

| interval (ms) | people | clone | Ib | II | Renshaw | presynaptic, TA Ia, 0.1 | presynaptic, TA Ia, 0.3 | presynaptic, own Ia, 0.3 |
|---:|---|---|---|---|---|---|---|---|
| 25 | 0.01 (0.01–0.06) | 0.24 (0.24–0.33) | 0.28 (0.26–0.29) | 0.21 (0.18–0.32) | 0.09 (0.08–0.10) | 0.09 (0.08–0.10) | 0.09 (0.08–0.10) | 0.09 (0.08–0.10) |
| 50 | 0.02 (0.01–0.13) | 0.43 (0.41–0.51) | 0.45 (0.42–0.47) | 0.40 (0.39–0.48) | 0.17 (0.09–0.18) | 0.29 (0.25–0.29) | 0.06 (0.06–0.07) | 0.06 (0.06–0.07) |
| 100 | 0.14 (0.07–0.53) | 0.89 (0.88–0.89) | 0.92 (0.89–0.95) | 0.86 (0.85–0.88) | 0.01 (0.01–0.04) | 0.79 (0.77–0.79) | 0.51 (0.48–0.58) | 0.51 (0.48–0.58) |
| 200 | 0.64 (0.47–0.84) | 0.93 (0.89–0.93) | 0.97 (0.94–0.97) | 0.90 (0.89–0.92) | 0.00 (0.00–0.01) | 0.86 (0.86–0.87) | 0.79 (0.77–0.81) | 0.80 (0.77–0.81) |
| 400 | 0.52 (0.35–0.73) | 0.93 (0.90–0.95) | 0.97 (0.94–0.98) | 0.91 (0.89–0.92) | 0.00 (0.00–0.00) | 0.93 (0.89–0.93) | 0.89 (0.88–0.92) | 0.89 (0.88–0.92) |

The second reflex of the soleus over the first. People: section 14.4, median and quartiles. Model:
median of the seeds, their range in brackets. Presynaptic: the source and the gain; "TA Ia" inhibits
the Ia terminals on the soleus and the gastrocnemii, "own Ia" those on all four muscles from the Ia
afferents of the soleus, the volley of the root itself.

- **The Ib afferents** (with their interneurons) remove nothing: the pulse of 5.8 mA is below their
  thresholds of 10 to 16 mA, so they fire only through the tendon organs, and the second reflex is a
  little larger than in the clone. With their thresholds at 0.35 times those (3.5 to 5.6 mA), the
  scale section 14.2 gave the thresholds of the Ia afferents, the pulse fires them with the Ia afferents
  and there is no first reflex: 0.00 mV in the soleus in the three seeds, 0.002 to 0.03 mV in the TA.
- **The group II afferents** (excitatory interneurons, thresholds of 18 to 36 mA) move the ratios by at
  most 0.03. *Added on 2026-12-29* (issue #237): this column is of an engine before `sqo2`, which corrected the queue of
  the synapses that these interneurons share with the others (section 21.5). On the engine of release 4.14.0, with the
  same pulses and seeds, it is 0.21, 0.38, 0.86, 0.90 and 0.91 in the soleus: only the value at 50 ms changes, from 0.40.
  That is at most 0.05 below the clone, and the reading is the same.
- **The Renshaw cells** take the second reflex away at every interval, but not as a depression by the
  first: with the first pulse at 300 ms the first reflex itself is 0.05 mV (seed 1). With their drive of
  configuration 24 the cells fire at about 150 to 200 spikes/s each from 100 ms on, and the first
  reflex at 5 ms comes before they reach that rate. As stored, the recurrent inhibition abolishes the
  reflex at rest, and is no candidate for the pairs.
- **The presynaptic inhibition** deepens the second reflex up to 100 ms: with a gain of 0.3 it is 0.06
  at 50 ms and 0.51 at 100 ms, within the quartiles of the people at 100 ms. It recovers with its τ of
  100 ms, so at 200 and 400 ms it is 0.79 to 0.89, above the median of the people and, at 400 ms,
  above their third quartile. The source matters little: the Ia of the TA and the volley of the soleus
  give the same ratios to 0.01.

None of the mechanisms the model has gives the depression at 200 to 400 ms, where the people are at
about half of the first reflex.

**A fast component of the depression, as an option.** The clone depresses its 30 Ia synapses with one
component, a fall of 1.7% per spike that recovers with τ 4500 ms, chosen in section 14.1 for the trains
of 0.1 to 5 Hz. Synapses can have a second, faster one (Varela et al., 1997, J Neurosci 17:7926, two
depressions with their own falls and time constants). The engine now has it as an option, off by
default (`fastDepressionTau` and `fastDepressionVariation`, engine suffix `fdp1`): each synapse with
`"D"` in `SYNAPTIC_DYNAMICS` has a second factor, multiplied with the first, that each spike lowers by
`fastDepressionVariation` percent and that recovers towards 1 with `fastDepressionTau` ms. Without the
settings nothing changes, bit for bit. It was measured on the same pairs and on the trains of section
14.2 (`h-reflex-depression`, 5.55 mA, 10 pulses at 5 Hz, the median of
H<sub>n</sub>/H<sub>1</sub> from the second pulse), seeds 1 to 3:

| τ (ms), fall | 25 ms | 50 ms | 100 ms | 200 ms | 400 ms | TA, 200 and 400 ms | depression at 5 Hz |
|---|---|---|---|---|---|---|---:|
| people | 0.01 (0.01–0.06) | 0.02 (0.01–0.13) | 0.14 (0.07–0.53) | 0.64 (0.47–0.84) | 0.52 (0.35–0.73) | 0.60, 0.45 | 70.5% (59.5–81.5) |
| none (the clone) | 0.24 (0.24–0.33) | 0.43 (0.41–0.51) | 0.89 (0.88–0.89) | 0.93 (0.89–0.93) | 0.93 (0.90–0.95) | 1.00, 1.01 | 31.8% |
| 300, 3% | 0.21 (0.18–0.24) | 0.36 (0.34–0.44) | 0.83 (0.81–0.86) | 0.86 (0.84–0.87) | 0.88 (0.87–0.89) | 0.96, 0.98 | 38.6% |
| 1000, 6% | 0.12 (0.10–0.14) | 0.29 (0.27–0.33) | 0.73 (0.69–0.77) | 0.76 (0.73–0.80) | 0.80 (0.77–0.81) | 0.85, 0.89 | 72.9% |
| 300, 15% | 0.09 (0.08–0.10) | 0.15 (0.14–0.17) | 0.56 (0.51–0.60) | 0.67 (0.59–0.71) | 0.80 (0.77–0.82) | 0.84, 0.91 | 66.7% |
| 1000, 10% | 0.09 (0.08–0.10) | 0.22 (0.18–0.24) | 0.60 (0.54–0.64) | 0.67 (0.57–0.69) | 0.72 (0.66–0.77) | 0.83, 0.85 | 88.1% |

The second reflex of the soleus over the first, as in the table above (the TA: medians). The
depression at 5 Hz: the people of section 14.1, the plateau of the right leg and its 95% interval; the
model, the median of the seeds. The TA of the people at 200 and 400 ms: section 14.4. Until release
4.10.0 the depression of the people was given here as 29.5% (18.5–40.5), which is what is left of their
reflex (section 14.1); the conclusions below are those of the right value.

- **The fast component brings the trains at 5 Hz to the people, and the pairs only near them.** With 6%
  and τ 1000 ms and with 15% and τ 300 ms the trains are depressed 72.9% and 66.7%, within the interval
  of the people, and the second reflex at 200 ms (0.76 and 0.67) is within their quartiles; at 400 ms it
  is at 0.80, above their third quartile (0.73). With 10% and τ 1000 ms the soleus is within the
  quartiles at 200 ms (0.67) and at 400 ms (0.72), and the trains are depressed 88.1%, above the interval
  of the right leg and at the edge of that of the left (87.9). With 3% and τ 300 ms the trains are
  depressed too little (38.6%) and the pairs barely move (0.86 and 0.88). No value between these was
  run, nor the trains at the other rates.
- **The order of the people is not reached.** With every fall and τ measured the second reflex grows
  with the interval, while that of the people is smaller at 400 ms (0.52) than at 200 ms (0.64), in the
  soleus and in the TA. A depression that recovers monotonically does not give that; what does was not
  tested.
- **25 and 50 ms stay above the people** (0.09 to 0.36 against 0.01 and 0.02), as with the other
  candidates. Why was not tested; a hypothesis is that in people the motoneurons have not yet recovered
  from the first reflex, which a depression of the synapse does not give.

**The choices of the authors, made by Rogerio on 21/12/2026:** the fast component stays in the engine
as an option, off by default and with no value chosen, and no clone uses it, since no fall and time
constant measured gives the pairs of the people with the trains of section 14.1 within theirs. The
choice was made with the trains of the people read the wrong way round (section 14.1); with the right
value none of the four gives both either, and two of them give the trains at 5 Hz and the pair at 200
ms. The rows of the validity matrix on the pairs point here. With the option off the trains are those of
section 14.1, bit for bit.

### 14.6 The input-output curve of the H reflex at rest: how many Ia fibres the first motoneurons need (issue #212)

**In the calibrated profile the first motoneuron of the soleus answers when 46% of the Ia fibres fire; in relaxed people 10% of the fibres
already give a tenth of the reflex. A constant current that brings the pool at rest near its threshold moves the start of the curve to 20 to
30% of the fibres, and not its width: with Hmax/Mmax kept, the curve stays far below that of people. The profile keeps its Ia synapses,
330 nS, and gets no background.** (Engine of `master` on 2026-12-27, with `hfv1`; version 3 of the profile; seeds 1 to 5.)

**The people.**

- **The curve:** McComas, de Bruin and Fu (2018, J Neurophysiol 119:887, doi:10.1152/jn.00273.2017). 16 relaxed people, prone, the ankle at a
  right angle and the knee at about 30°; pulses of 0.2 ms in the tibial nerve, at less than 0.1 Hz.
  - *The output* is the H reflex over the maximal M wave less the M wave of the same pulse, H/(Mmax − M).
  - *The input* is not counted. The article takes the Ia fibres recruited as a cumulative normal curve between the intensity of the first
    Ia fibres, found with a tendon tap, and that of the maximal H reflex.
  - *The values:* 10% of the Ia fibres give 9.7% of the pool (± 13.9; from 1 to 32% among the people), and 78% of the fibres give half of it.
    The points at 43 and 80% of the fibres, 28.1 and 51.5%, are read from its Figure 3. The article calls the pooled curve approximately linear.
- **How near its threshold a relaxed pool is:** there is a source, and it is indirect. McComas, Mirsky, Velho and Struppler (1979, J Neurol
  Neurosurg Psychiatry 42:1091, doi:10.1136/jnnp.42.12.1091) combined weak H and tendon reflexes of the soleus and estimated, with assumptions
  about the connections and the thresholds, that a motoneuron needs about 62 Ia EPSPs on average to fire. Only its abstract was read for this
  section. No direct measure of the resting distance to the threshold in people was found.

**The measure, and the criterion, written before the curves were seen.**

- *The scenario:* `legacy-h-reflex-m-wave` with the profile, one pulse of 0.2 ms, 100 ms after the start, from 10 to 60 mA.
- *The output* as in the article, on `emg-SOL`. *The input* is counted: the Ia fibres of the soleus that the pulse fired, of the 400. The output
  read with the input estimated as in the article is given beside it.
- *Lines:* the output at 10, 43 and 80% of the Ia fibres. A line is inside when the mean of the seeds is within 13.9 points of that of the
  people, the only spread the article gives. The *distance* is the sum of the three differences.
- *A background* is a hypothesis: a constant current in the soma of every motoneuron of the soleus, the largest, in steps of 0.5 nA, with
  which none fires on its own in 1 s without a pulse.
- *The choice:* without a background, the conductance from 300 to 360 nS (the range of section 37.11) with the smallest distance, if a line
  comes inside; otherwise 330 nS stays. A background enters the profile only as that section says, and the issue recommends a variant that
  is off by default.

**To replicate it:** `python/examples/h_reflex_input_output.py` (`run`, then `report`). The 2 900 runs take about 45 min on a desktop of 12
threads. It gives the table below. The eight widths, the depression, the noise and the sparser connections were run on the same scenario,
with those changes, and are not in the example.

| condition | current in the soma (nA) | Ia synapses (nS) | output at 10% of the Ia fibres | at 43% | at 80% | distance | Hmax/Mmax | Ia fibres at the first motoneuron (%) | motoneurons that fire on their own in 1 s |
|---|---|---|---|---|---|---|---|---|---|
| people, mean of 16 | | | 9.7 | 28.1 | 51.5 | | | | |
| the profile | 0 | 330 | 0.0 | 0.0 * | 23.6 (21.0–27.4) * | 65.7 | 0.50 (0.45–0.54) | 46.2 (45.8–47.2) | 0 |
| | 0 | 300 | 0.0 | 0.0 * | 15.7 (13.2–19.2) * | 73.6 | 0.39 (0.36–0.43) | 49.9 (48.5–50.5) | 0 |
| | 0 | 315 | 0.0 | 0.0 * | 19.7 (17.9–23.7) * | 69.6 | 0.46 (0.42–0.49) | 49.5 (46.5–50.5) | 0 |
| | 0 | 345 | 0.0 | 0.1 * | 28.2 (24.6–33.3) * | 61.0 | 0.56 (0.50–0.60) | 45.4 (42.2–47.2) | 0 |
| | 0 | 360 | 0.0 | 0.2 * | 33.4 (29.8–37.5) * | 55.7 | 0.62 (0.58–0.65) | 42.9 (41.5–45.8) | 0 |
| with a current | 2 | 330 | 0.0 | 5.0 (4.1–5.5) * | 48.3 (44.1–52.3) | 36.0 | 0.72 (0.69–0.79) | 29.9 (28.0–32.0) | 0 |
| | 2.5 | 330 | 0.0 | 8.1 (6.6–9.9) * | 52.9 (48.0–57.4) | 31.1 | 0.74 (0.70–0.79) | 26.8 (24.0–29.0) | 0 |
| | 3 | 330 | 0.0 | 11.9 (9.3–14.1) * | 58.6 (53.8–62.4) | 33.0 | 0.74 (0.70–0.79) | 23.2 (19.8–25.0) | 0 |
| | 3.5 | 330 | 0.2 | 16.1 (14.3–19.4) | 65.2 (60.4–70.3) | 35.3 | 0.75 (0.71–0.82) | 0.1 (0.0–0.5) | 43 (40–47) |
| 3 nA, the synapse fitted again | 3 | 240 | 0.0 | 3.3 (2.7–3.9) * | 29.1 (25.2–33.8) * | 57.0 | 0.50 (0.45–0.55) | 29.9 (28.0–32.0) | 0 |
| | 3 | 255 | 0.0 | 4.3 (3.9–4.8) * | 35.0 (31.4–39.6) * | 49.9 | 0.55 (0.50–0.58) | 28.2 (26.5–29.8) | 0 |
| | 3 | 270 | 0.0 | 5.7 (4.7–6.4) * | 40.2 (36.1–44.3) | 43.4 | 0.61 (0.56–0.65) | 27.2 (25.0–29.0) | 0 |
| | 3 | 285 | 0.0 | 7.0 (5.8–8.6) * | 44.9 (40.0–49.1) | 37.3 | 0.68 (0.63–0.74) | 26.0 (24.0–29.0) | 0 |
| | 3 | 300 | 0.0 | 8.7 (6.6–10.5) * | 49.8 (44.9–53.7) | 30.8 | 0.73 (0.69–0.79) | 23.9 (23.0–25.0) | 0 |

Output in %, mean of the seeds (lowest and highest seed); an asterisk marks a line more than 13.9 points from the people. At 10% of the fibres
every condition is "inside" only because the spread of the people reaches zero: no motoneuron answers there except with 3.5 nA.

- **The issue is confirmed in the profile.** The first motoneuron answers with 46.2% of the Ia fibres (45.8 to 47.2), and the output at 80% is
  23.6%, against 51.5%. With the input estimated as in the article the output is 0.0, 0.2 and 9.1%: further from the people, not nearer.
- **No conductance of the range brings a line inside.** From 300 to 360 nS the output at 80% goes from 15.7 to 33.4% and Hmax/Mmax from 0.39 to
  0.62. At 43% of the fibres it is zero at every value.
- **The current that the pool at rest bears is 3 nA, and not the 5.5 nA of the issue.** That number came from `h-reflex-m-wave`, without the
  profile. In the profile 3.5 nA make 40 to 47 of the 900 motoneurons fire on their own within 1 s, and 4 nA make 67 to 72 fire within
  100 ms. With 3 nA none fires in 1 s in the five seeds, nor in 3 s in seed 1.
- **The current moves the start of the curve, and the reflex grows with it.** With 3 nA the first motoneuron answers with 23.2% of the fibres,
  and the output is 0.0, 11.9 and 58.6%: the line at 80% comes inside, that at 43% does not. Hmax/Mmax goes to 0.74 (0.70 to 0.79), where it
  stops because all the 800 S units fire, against 0.47 to 0.54 in the people of section 14.2.
- **With the synapse fitted again, most of that is lost.** With 3 nA, Hmax/Mmax is that of the profile again at 240 nS, 0.40 of the original
  conductance in place of 0.55. The output is then 0.0, 3.3 and 29.1%, and the first motoneuron answers with 29.9% of the fibres: 3 and 6
  points gained at the two upper lines, at a conductance outside the range of the rule.
- **What is missing is the width.** In people the curve rises from the first fibres to about 80% of them. In the model it rises over the upper
  half of the fibres with no background and over the upper three quarters with the current, and it is convex: at 80% of the fibres 49% of the
  motoneurons have fired and the output is 24%, because the MUAP of the profile grows 61 times along the S units (section 21.6).
- **Two other ways to the width, tried in seed 1 only, do not give it.** *Synaptic noise* at 1 kHz on every motoneuron: at 1000 nS
  none fires on its own and the output is 0.0, 1.8 and 32.8%; at 2000 nS, 39 fire on their own in 1 s. *Fewer and
  stronger connections,* 10% of the Ia fibres on each motoneuron in place of 80%, with eight times the conductance: 0.0, 0.8 and 20.9%.

**The old fit, with the current and the synapse fitted again** (3 nA and 240 nS; seeds 1 to 3):

- *The eight widths of Krenn et al. (2026).* Hmax/Mmax is 0.46 to 0.53, inside the quartiles of people at the 24 widths and seeds, as in the
  profile (0.45 to 0.53). The ratio of the thresholds of the H reflex and the M wave is 0.01 to 0.02 lower at every width, 0.67 to 0.70 at 50 µs and
  0.35 to 0.37 at 2000 µs: inside the quartiles at 19 of the 24, against 23 in the profile.
- *The depression with the rate,* by the short cut of section 14.1, at half of Hmax with a pulse of 1 ms. The reflex halves when the
  conductance of the Ia synapses falls by 18 to 22%, against 13 to 14% in the profile. With the pair of the profile (2500 ms and 7.5%) the
  tenth pulse at 1 Hz loses 32% of the reflex, against 49% in the profile and 57% in people: the pair would have to be fitted again.

**What is decided.**

- **The Ia synapses of the profile stay at 330 nS,** and the range of the rule of section 37.11 stays 300 to 360 nS: no value in it brings a line
  of this curve inside, so this measure does not narrow it. Hmax/Mmax does (section 37.9).
- **The profile gets no background.** A constant current is a hypothesis without a direct source. It helps one line of three at the cost of
  Hmax/Mmax, and with the synapse fitted again it helps none. It stays as the conditions of the example, and no scenario has it.
- **No scenario and no result changes.** The row of this curve in the validity matrix is *does not reproduce*.

**What stays open.**

- **The width of the recruitment of the pool by the Ia fibres.** It depends on how the thresholds of the motoneurons and the strength of the Ia
  synapse are spread along the pool, and on the amplitude of the MUAP along it. None of the three was changed here.
- **The slope through which the reflex reads everything else.** At rest the reflex of the profile halves when the conductance falls by 13 to
  14%. A pool recruited over a wider range of the input would be less steep, as the variant shows (18 to 22%), and the comparisons of a
  depression or an inhibition of the H reflex (section 14.1; issue #213) are read through that slope.
- **The people.** The input of the article is an estimate with a normal curve, and its curve is the mean of 16 people of whom 11 were concave
  and 4 convex: one person had 1% of the pool at 10% of the fibres. The data of each person are not published, so the model is compared with
  the mean alone.

### 14.7 The depression of the H reflex by pairs of pulses and by trains: one pair of values does not give both (issue #213)

**In people the second pulse of a train at 1 Hz has most of the fall, and in the engine each pulse takes a fraction of what the last one left,
so the fall builds up along the train. No pair of `TAU` and `VARIATION` from 700 to 5000 ms and from 5.5 to 50% brings the trains of Floeter
and Kohn (1997) and the pairs of Özyurt et al. (2020) within 10 points together. The profile keeps 2500 ms and 7.5%: it follows the trains of
Ceñal Cisneros et al. (2026), and gives a fifth to two fifths of the fall that people have in pairs 1 to 2.5 s apart.** (Engine of `master` on
2026-12-27, with `hfv1`; version 3 of the profile; seeds 1 to 5.)

**The people**, all healthy, at rest. What is left of the first reflex of the soleus, in %; most of the values were read off figures, to 1 or 2 points.

- **Trains of 10 pulses at 1 Hz:** Floeter and Kohn (1997), 8 people sitting, in the original (section 14.1). A first reflex of 19% of Mmax keeps
  37% at the second pulse and 24% from the fourth or fifth on; one of 42% of Mmax, 61 and 47%.
- **Pairs of pulses:**
  - Özyurt et al. (2020), prone. Half of Hmax, 10 people: 40 ± 13% at 1 s, 56 ± 12% at 2 s, 90 ± 17% at 5 s and 109 ± 12% at 10 s. In another
    session, 11 people at 1 s: 25% with a fifth of Hmax, 32% with half of it and 59% with Hmax.
  - Field-Fote, Brown and Lindley (2006), 7 people sitting. 20% of Mmax: 52% at 2.5 s and 80% at 5 s. 40% of Mmax: 61 and 82%.
  - Stein et al. (2007), 12 people sitting, half of Hmax: 60, 76, 87 and 98% at 1, 2, 4 and 5 s. It is the study with the smallest fall.
- **They do not agree at 1 s with half of Hmax:** 32 and 40% in one study and 60% in the other. The posture differs, and the studies do not say why.
- **Left out:** the intervals below 1 s that Özyurt et al. and Stein et al. also have. One of them is a measure of the gate (section 42.5), so they
  were not compared with the model.

**The measure, and the criterion, written before the runs.**

- *The scenario:* `legacy-h-reflex-m-wave` with the profile, pulses of 1 ms. In each seed the recruitment curve gives the current of three
  sizes of the first reflex: 19% of Mmax (small), half of Hmax, and 42% of Mmax (large).
- *The fit:* four targets. The second pulse and the plateau of Floeter and Kohn with the small reflex, and the pairs of Özyurt et al. at 2 and
  5 s. The error is their rms. All the other values are predictions, the effect of the size of the reflex among them.
- *A line is inside* within 10 points, the step that section 37.11 gives to this fall.
- *The choice:* the pair of values with the smallest error in the range of section 37.11 goes to version 4 if the four targets are inside and
  the trains of Ceñal Cisneros et al. from 0.1 to 0.5 Hz stay inside. Otherwise the profile keeps its pair.
- *The short cut* of section 14.1 gives the reflex for any pair of values: that of a single pulse with the conductances of the Ia synapses
  times the fraction that is left. Whole runs check it, and those that decide a value are repeated at half the step.

**To replicate it:** `python/examples/h_reflex_depression.py` (`run`, then `report`). The 1 060 runs take about 50 min on a desktop of 12 threads.

**The runs against the short cut.** What is left of the first reflex, in %, mean of the seeds (lowest and highest seed).

| first reflex | protocol | the profile: runs | half the step | short cut | 1600 ms, 29.5%: runs | half the step | short cut |
|---|---|---:|---:|---:|---:|---:|---:|
| small | train at 1 Hz, second pulse | 80 (76–83) | 80 (75–83) | 79 | 37 (28–47) | 37 (28–47) | 37 |
| small | train at 1 Hz, plateau | 48 (42–57) | 48 (42–57) | 48 | 16 (10–21) | 16 (10–21) | 16 |
| large | train at 1 Hz, second pulse | 83 (79–88) | 83 (78–88) | 85 | 52 (49–55) | 52 (48–55) | 52 |
| large | train at 1 Hz, plateau | 62 (57–69) | 62 (57–69) | 63 | 30 (26–32) | 30 (26–33) | 30 |
| half | pair, 1 s | 83 (78–88) | – | 83 | 46 (39–51) | – | 46 |
| half | pair, 2 s | 91 (87–94) | 91 (87–94) | 90 | 72 (65–78) | 72 (65–79) | 71 |
| half | pair, 5 s | 97 (96–100) | 97 (96–100) | 97 | 95 (91–98) | 95 (91–98) | 96 |
| large | pair, 1 s | 83 (79–88) | – | 85 | 52 (49–55) | – | 52 |
| small | pair, 2.5 s | 90 (83–95) | – | 89 | 75 (71–79) | – | 74 |
| small | pair, 5 s | 96 (93–100) | – | 96 | 94 (91–98) | – | 95 |
| large | pair, 2.5 s | 92 (88–96) | – | 92 | 81 (75–84) | – | 81 |
| large | pair, 5 s | 98 (94–100) | – | 97 | 98 (94–103) | – | 96 |
| half | pair, 4 s | 94 (91–98) | – | 95 | 93 (89–96) | – | 92 |

The runs are within 2 points of the short cut. Half the step moves the means of the lines it was run on, those of the targets and of the train with the large
reflex, by less than 1 point; the lowest and the highest seed are up to 19 points apart. At half the step the width of the pulse is 1.03 ms, so that it lasts
1.05 ms at both steps (section 14.1).

**People and the short cut.** What is left of the first reflex, in %. The third column is the fraction of the conductance of the Ia synapses at
which the model has the reflex of the people, mean of the seeds.

| | people | conductance (%) | the profile: 2500 ms, 7.5% | nearest: 1600 ms, 29.5% |
|---|---:|---:|---:|---:|
| Floeter and Kohn, small, second pulse (target) | 37 | 84 | 79 * | 37 |
| the same, plateau (target) | 24 | 79 | 48 * | 16 |
| Özyurt et al., half of Hmax, 2 s (target) | 56 | 87 | 90 * | 71 * |
| the same, 5 s (target) | 90 | 97 | 97 | 96 |
| Floeter and Kohn, large, second pulse | 61 | 88 | 85 * | 52 |
| the same, plateau | 47 | 83 | 63 * | 30 * |
| Özyurt et al., half of Hmax, 1 s | 40 and 32 | 82 | 83 * | 46 |
| the same, Hmax, 1 s | 59 | 87 | 85 * | 52 |
| Field-Fote et al., small, 2.5 s | 52 | 89 | 89 * | 74 * |
| the same, 5 s | 80 | 95 | 96 * | 95 * |
| Field-Fote et al., large, 2.5 s | 61 | 88 | 92 * | 81 * |
| the same, 5 s | 82 | 94 | 97 * | 96 * |
| Stein et al., half of Hmax, 1 s | 60 | 89 | 83 * | 46 * |
| the same, 2 s | 76 | 93 | 90 * | 71 |
| the same, 4 s | 87 | 96 | 95 | 92 |
| the same, 5 s | 98 | 99 | 97 | 96 |
| Ceñal Cisneros et al., trains at 0.1, 0.2 and 0.3125 Hz | 100, 98, 92 | 100, 99, 97 | 100, 96, 91 | 100, 95, 86 |
| the same, 0.5 Hz | 76 | 93 | 80 | 63 * |
| the same, 1 Hz | 43 | 83 | 58 * | 22 * |
| the same, 2 and 5 Hz | 32, 30 | 79, 78 | 36, 21 | 0 *, 0 * |
| rms error of the four targets | | | 29.7 | 8.9 |

An asterisk marks a value more than 10 points from the people. Of the 3 960 pairs of values of the grid none has the four targets inside; the one
with the smallest largest miss, 1500 ms and 35%, misses one by 12 points.

**Which protocol each pair of values is good for.** The nearest pair for each study alone, and its rms error, in points, in the others:

| fitted to | `TAU` (ms) | `VARIATION` (%) | Floeter and Kohn, trains | Özyurt et al., pairs | Field-Fote et al., pairs | Stein et al., pairs | Ceñal Cisneros et al., trains |
|---|---:|---:|---:|---:|---:|---:|---:|
| the profile | 2500 | 7.5 | 28.1 | 31.9 | 26.5 | 14.1 | 6.8 |
| Floeter and Kohn, trains | 1200 | 33 | **4.6** | 14.8 | 24.0 | 6.7 | 16.4 |
| Özyurt et al., pairs | 2600 | 26 | 21.9 | **1.2** | 6.2 | 14.8 | 28.1 |
| Field-Fote et al., pairs | 3000 | 27 | 25.1 | 5.7 | **2.4** | 19.9 | 33.0 |
| Stein et al., pairs | 2100 | 18.5 | 9.3 | 16.0 | 18.9 | **2.9** | 17.6 |
| Ceñal Cisneros et al., trains | 3300 | 7 | 25.5 | 31.0 | 24.8 | 13.3 | **5.1** |

- **Each study alone is within reach of the engine**, with an rms error of 1 to 5 points.
- **For pairs of pulses 1 to 5 s apart, use 2600 ms and 26%.** That pair gives Özyurt et al. and Field-Fote et al. together. In a train it takes
  far too much.
- **For trains at 1 Hz with a small and a large reflex, use 1200 ms and 33%.** It recovers too fast for the pairs at 2 and 2.5 s, except those of
  Stein et al.
- **For trains from 0.1 to 5 Hz, keep 2500 ms and 7.5%.**

**Why no pair gives both.** The third column of the table of the people says it. With the small reflex of Floeter and Kohn the synapse has lost 16%
at the second pulse and 21% at the plateau: all the pulses after it add 5 points. In the engine a pulse takes a fraction of what is left, before the
synapse has recovered, and the losses add up: with 1600 ms and 29.5% they go from 16 to 25%. The recovery that the pairs ask for, 18% lost at 1 s,
13% at 2 s and 3% at 5 s, is slow, and a slow recovery makes them add up more.

**The effect of the size of the first reflex comes out in part, as a prediction.** With the nearest pair the large reflex keeps 15 points more than
the small one at the second pulse and 14 more at the plateau, against 24 and 23 in Floeter and Kohn. It comes from the slope: the small reflex halves
when the conductance falls by 12% (10 to 14), and the large one by 16% (15 to 17).

**A calculation made after seeing this, and not run: a pulse that takes the synapse to a fixed value.** If each pulse left the synapse at
1 − `VARIATION`, whatever it had before, the losses of a train would not add up, and a pair would fall as it does now. By the short cut, on the same
four targets, the nearest pair is 2300 ms and 29.5%, with an error of 4.6 points in place of 8.9. The small reflex keeps 30% at the second pulse and
at the plateau (people 37 and 24), and the pairs at 2 and 5 s keep 57 and 90% (56 and 90). All four are inside, and so are they with 184 pairs of the grid.
Those of Field-Fote et al. are within 8 points. It is not better at everything: the trains of Ceñal Cisneros et al. have an error of 11.8 points,
against 6.8 in the profile, the large reflex keeps no more at the second pulse than at the plateau (44%, against 61 and 47), and Stein et al. are missed by
up to 24. The engine does not have this rule. It was chosen after the data were seen, so it needs its own test, as an option that is off by default.

**What is decided.**

- **The profile keeps 2500 ms and 7.5%.** The criterion written before the runs is not met: the nearest pair misses the pair of
  pulses at 2 s by 15 points, and it takes the trains of Ceñal Cisneros et al. at 0.5 Hz outside.
- **No scenario and no result changes.** The row of the pairs in the validity matrix is *does not reproduce*.

**What this means for who uses the model.** With the profile, do not read the fall of the H reflex by a conditioning pulse 1 to 5 s before: it is
17% at 1 s with half of Hmax, where people have 40 to 68%. Take the pair of values of the protocol that is simulated, from the table above, and say so.

**What stays open.** Whether the rule of the fixed value holds in runs, and with the intervals below 1 s once the gate is done; and the slope of the
reflex against the conductance, which follows the width of the recruitment (section 14.6) and through which every number here is read.

### 14.8 Wider thresholds of the motor axons, together with the size of the reflex (issue #267)

#### The rule, written before the runs

Written on 2026-12-30, before any run of issue #267. In version 3 of the profile a pulse reaches almost all the motor axons of the soleus at nearly the same current, so the M wave grows too fast (section 42.5, the diagnosis of the gate, measure 7).
Wider thresholds alone take the H reflex from too small to too large there (measure 9). So the thresholds and the Ia synapses are **one choice** here. That nothing changes is a valid result.

**What had been seen when this was written.** The diagnosis, with the range of the thresholds 2 and 3 times as wide in logarithm, seeds 1 to 5: 65.6 and 49.3% of Mmax in measure 7, 39.3 and 54.7% in measure 9. Section 14.2, with the Ia synapses from 0.4 to 1 times their original size. And the curves of the people below, measured again on this day.
**So measures 7 and 9 of the gate are no longer a blind test of these values.** They choose nothing here, and the next test needs new measures.

**1. The people.** The 12 of Krenn, Gordineer and Stokic (2026, CC BY 4.0), of class *tuned* (section 42.1): the thresholds of the Ia fibres and the size of their synapses in the profile were chosen with them. **To agree with them is a fit, and not a prediction.** The processing is that of section 14, from `python/examples/h_reflex_pulse_width.py`.
Two things are added, for pulses of 1 ms. The M wave has its floor taken out (the median of the six weakest pulses, in quadrature) and the non-decreasing fit; its maximum is the median of the last five points. *I*₁₀, *I*₅₀ and *I*₉₀ are the currents that give 10, 50 and 90% of it. The H reflex is the median of three neighbouring pulses.

The five lines that choose:

| line, pulses of 1 ms | people, median [first–third quartile; lowest–highest] |
|---|---|
| *I*₅₀ / *I*₁₀ of the M wave | 1.33 [1.27–1.48; 1.24–2.68] |
| *I*₉₀ / *I*₁₀ of the M wave | 1.83 [1.60–2.55; 1.57–5.15] |
| H reflex at *I*₅₀, over Hmax | 0.51 [0.45–0.65; 0.35–0.83] |
| Hmax/Mmax | 0.53 [0.34–0.71; 0.07–0.85] |
| threshold of the H reflex over that of the M wave (section 14.2) | 0.47 [0.41–0.58] |

The third line is new. In these people the reflex has lost half of its size where half of the M wave is there. In the model the units of the reflex are the small ones, and their axons are the last that the pulse reaches.
The M wave at Hmax is told, and does not choose: in the model it does not settle (section 14.2).

**2. The grid.** Three values of the profile, 48 sets, and none added after a result is seen:

- **The range,** 1, 1.5, 2 and 3 times as wide: each threshold *T* of the motor axons of the soleus and of the two gastrocnemii becomes 12 · (*T* / 12)^*k* mA, so the largest axons stay at 12 mA and the smallest go from 18 to 22, 27 and 40.5 mA.
- **The spread of each axon around its threshold,** `axonThresholdSTD`: 5 (as it is), 10, 15 and 20%. It mixes the order of the sizes, as if the place of an axon in the nerve counted beside its diameter. That is a hypothesis of these notes, with no source read for its size.
  The setting is one for every axon, so it spreads the Ia fibres too, and the axons of the tibialis anterior. More than 20% is not tried: a threshold could come out near zero.
- **The conductance of the Ia synapses on the motoneurons** of the triceps surae: 300, 330 (as it is) and 360 nS, the range of section 37.11.

The thresholds of the Ia fibres, `tauSensory`, `tauMotor`, the depression and every other value stay as in version 3.

**3. The runs.** `h-reflex-m-wave` with version 3 of the profile, as the gate builds it; one pulse for each current, 90 currents in a geometric series from 2.5 to 70 mA for 1 ms, and the same series times the ratio of the thresholds by charge of the motor axons for the other widths. The M wave and the H reflex are peak to peak in the filtered `emg-SOL`, from 2 to 20 and from 20 to 50 ms after the pulse. The program is that of release 4.14.0, at 0.05 ms.

**4. The choice.**

- *Stage 1,* seed 1, the 48 sets. A line is *inside* when it is between the quartiles. Ahead is the set with more of the five lines inside; then the one with the smaller sum of the distances to the medians, each in halves of the distance between the quartiles.
- *Stage 2,* seeds 1 to 5, the set ahead beside the present one: the five lines, by the median of the seeds, and the eight widths of the pulse. **It replaces the present one only if it has more of the five lines inside.** If it loses one of the lines of point 5, the next set of the order is measured, up to three sets in all; the maintainer sees the three.
- *The check.* The set chosen and the present one with seeds 6 to 10, and the set chosen with seeds 1 to 5 at 0.025 ms, the five lines. A line that changes side in one group only is *at the edge*, neither won nor lost. Nothing is chosen again after that.

**5. What may not be lost.** Each is taken by the median of seeds 1 to 5, against the quartiles of the same people, and is lost when the present set has it inside and the new one does not:

- Hmax/Mmax at each of the eight widths, and the maximal M wave;
- the threshold of the H reflex over that of the M wave at each width, which also has to stay below 1 in every seed;
- the chronaxies of the M wave and of the H reflex;
- **the latency of the stretch reflex,** measure 12 of the gate, already later than in people (50 ms, against 43.3 at most). It pulls the other way: weaker Ia synapses would delay it. It is lost if it comes later in four or five of the five seeds. With the synapses at 330 nS it is the same run, because no axon is stimulated in a stretch, and it is not repeated.

For the set chosen, the other lines of the profile with a pulse in a nerve (the F wave, the M wave of the tibialis anterior, the depression of the H reflex, the inhibitions and the posterior root reflex) are measured and told too. One that leaves people goes to the maintainer with its size, and the choice is the maintainer's.

**6. When it stops.** The size of the reflex also depends on how the Ia fibres recruit the pool, whose width is wrong and has its own work (section 14.6; issue #249). If no set has Hmax/Mmax and the H reflex at *I*₅₀ inside together, the search stops, and the notes say that the grid does not fit without that width. The synapses do not make up for it.

**7. At the end,** measures 7 and 9 of the gate are calculated once, with the set chosen, and told as measures already seen. The default profile, the published scenarios and the engine do not change: a set chosen is a candidate in a branch, and the maintainer decides.

#### The result

Measured on 2026-12-30 by the rule above, which did not change. **A spread of 15% with Ia synapses at 360 nS has the five lines of people inside, where version 3 has two, and loses none of the lines of point 5.** One of the five, the H reflex at *I*₅₀, is at the edge.
**It does not mend the gate:** the M wave and the H reflex at 1.5 times the motor threshold (measures 7 and 9), which choose nothing here, go from one side of people to the other.
The profile did not change: the set is a candidate, and the maintainer decides.

**Stage 1, the 48 sets, seed 1.** The values are in the order 300, 330 and 360 nS; *inside* counts the five lines, and the distance is the sum to the medians of people, in halves of the distance between the quartiles.

| range | spread | *I*₅₀ / *I*₁₀ | *I*₉₀ / *I*₁₀ | H reflex at *I*₅₀ over Hmax: 300, 330, 360 nS | Hmax/Mmax | threshold H/M | lines inside (distance) |
|---|---|---|---|---|---|---|---|
| 1 | 5% | 1.14 | 1.42 | 0.98, 0.89, 0.80 | 0.35, 0.47, 0.59 | 0.48, 0.46, 0.44 | 2 (8.6), 2 (7.1), 2 (6.3) |
| 1 | 10% | 1.23 | 1.60 | 0.86, 0.77, 0.68 | 0.35, 0.47, 0.58 | 0.51, 0.49, 0.46 | 3 (6.4), 3 (4.6), 3 (3.6) |
| 1 | 15% | 1.33 | 1.78 | 0.78, 0.70, 0.62 | 0.35, 0.47, 0.58 | 0.57, 0.52, 0.48 | 4 (4.9), 4 (3.0), 5 (1.5) |
| 1 | 20% | 1.47 | 2.08 | 0.77, 0.70, 0.63 | 0.34, 0.45, 0.56 | 0.64, 0.56, 0.50 | 2 (7.4), 4 (5.2), 5 (3.5) |
| 1.5 | 5% | 1.18 | 1.65 | 1.00, 0.94, 0.83 | 0.35, 0.47, 0.59 | 0.48, 0.45, 0.43 | 3 (7.8), 3 (6.8), 3 (5.8) |
| 1.5 | 10% | 1.25 | 1.77–1.78 | 0.95, 0.87, 0.78 | 0.35, 0.47, 0.59 | 0.49, 0.47, 0.45 | 3 (6.6), 3 (4.9), 3 (4.2) |
| 1.5 | 15% | 1.38 | 2.00 | 0.84, 0.76, 0.67 | 0.35, 0.47, 0.59 | 0.54, 0.51, 0.46 | 4 (6.0), 4 (4.0), 4 (2.8) |
| 1.5 | 20% | 1.52 | 2.33 | 0.82, 0.76, 0.68 | 0.34, 0.46, 0.56 | 0.61, 0.55, 0.48 | 2 (8.6), 3 (6.7), 3 (4.7) |
| 2 | 5% | 1.23 | 1.92 | 0.99, 0.98, 0.85 | 0.35, 0.47, 0.59 | 0.47, 0.45, 0.43 | 3 (7.1), 3 (6.6), 3 (5.4) |
| 2 | 10% | 1.31 | 2.05 | 0.97, 0.91, 0.81 | 0.35, 0.47, 0.59 | 0.48, 0.45, 0.43 | 4 (6.4), 4 (5.3), 4 (4.5) |
| 2 | 15% | 1.40 | 2.29 | 0.93, 0.85, 0.75 | 0.35, 0.47, 0.59 | 0.53, 0.48, 0.45 | 4 (7.5), 4 (5.5), 4 (4.6) |
| 2 | 20% | 1.56 | 2.63 | 0.85, 0.80, 0.69 | 0.35, 0.46, 0.58 | 0.58, 0.52, 0.47 | 1 (9.6), 2 (7.7), 2 (6.0) |
| 3 | 5% | 1.43 | 2.70 | 0.99, 0.98, 0.81 | 0.36, 0.48, 0.60 | 0.45, 0.43, 0.41 | 3 (8.9), 3 (8.3), 3 (6.9) |
| 3 | 10% | 1.45 | 2.74 | 0.99, 0.97, 0.86 | 0.36, 0.48, 0.60 | 0.48, 0.44, 0.41 | 3 (9.0), 3 (8.4), 2 (7.6) |
| 3 | 15% | 1.54 | 3.04 | 0.98, 0.92, 0.85 | 0.36, 0.48, 0.60 | 0.50, 0.45, 0.42 | 2 (10.5), 2 (9.2), 2 (8.9) |
| 3 | 20% | 1.64 | 3.40 | 0.96, 0.90, 0.81 | 0.35, 0.48, 0.59 | 0.53, 0.48, 0.44 | 2 (12.4), 2 (10.6), 2 (10.1) |

- **Two sets of the 48 have the five lines inside:** the range as it is, with a spread of 15% or of 20%, both with the synapses at 360 nS. The present set, 5% and 330 nS, has two.
- **A wider range alone does not do it.** At a spread of 5% it widens the M wave, but the H reflex at *I*₅₀ stays between 0.80 and 1.00 of Hmax at every conductance. The spread lowers it. A reading, not tested: some small axons then fire at low currents, and their antidromic volley meets the reflex of their own units.
- **The set ahead is on two edges of the grid,** the narrowest range and the largest conductance. Nothing beyond was tried, as the rule says, so the grid does not say whether the best value is inside it.
- In this stage the thresholds of the H reflex and of the M wave come from the curve of 1 ms alone; in stage 2 they come from the eight widths, as in section 14.2.

**Stage 2 and the check.** The set ahead, a spread of 15% and synapses at 360 nS, beside the present one, 5% and 330 nS. Median of the seeds and, in parentheses, the lowest and the highest; † is outside the quartiles of people.

| line, pulses of 1 ms | people | present, seeds 1–5 | new, seeds 1–5 | new, seeds 6–10 | new, seeds 1–5, 0.025 ms |
|---|---|---|---|---|---|
| *I*₅₀ / *I*₁₀ | 1.33 [1.27–1.48] | 1.14 (1.13–1.18)† | 1.30 (1.26–1.37) | 1.28 (1.28–1.32) | 1.29 (1.27–1.36) |
| *I*₉₀ / *I*₁₀ | 1.83 [1.60–2.55] | 1.42 (1.37–1.44)† | 1.72 (1.61–1.78) | 1.64 (1.56–1.77) | 1.71 (1.60–1.77) |
| H reflex at *I*₅₀, over Hmax | 0.51 [0.45–0.65] | 0.89 (0.87–0.94)† | 0.64 (0.61–0.66) | 0.68 (0.60–0.71)† | 0.63 (0.61–0.65) |
| Hmax/Mmax | 0.53 [0.34–0.71] | 0.53 (0.47–0.54) | 0.63 (0.58–0.66) | 0.61 (0.56–0.63) | 0.63 (0.58–0.65) |
| threshold of the H reflex over that of the M wave | 0.47 [0.41–0.58] | 0.45 (0.45–0.46) | 0.46 (0.44–0.48) | 0.45 (0.44–0.49) | 0.46 (0.44–0.48) |
| lines inside | | 2 | 5 | 4 | 5 |

- **The two lines of the M wave are won,** in every group of seeds and at both steps. **The H reflex at *I*₅₀ is at the edge:** inside with seeds 1 to 5, outside with seeds 6 to 10. It falls from 0.89 to 0.64 of Hmax, the largest change of the five.
- The present set has two lines inside with seeds 6 to 10 and at 0.025 ms too. No seed changes side with the step, in any of the five lines, in either set.
- **Hmax/Mmax stays inside, but goes away from the median of people,** from 0.53 to 0.63.
- The M wave at Hmax, which does not choose, leaves people: 3.7% of Mmax (2.8–5.6), against 8.1 [5.8–9.8]. The present set gives 7.5 (0.3–15.3).
- **A correction of the check.** A pulse of 1 ms has both its ends, so it lasts 1.05 ms at a step of 0.05 ms and 1.025 at 0.025 (section 14.3). The runs at 0.025 ms had begun with that difference and were stopped after the first seed, unread; all of them were made with a pulse of 1.03 ms, which lasts 1.05 there too, as in section 14.1.

**An addition, outside the rule: the pulse of exactly 1 ms** (`pulseSteps` `"width"`, seeds 1 to 5, 0.05 ms). It became the base of version 5 of the profile (section 37.13, point 1), which has the new set too (section 37.15). The new set has four lines inside and the present one two. The new one gives 1.30, 1.71, 0.646†, 0.63 and 0.46, in the order of the table; the third quartile of the H reflex at *I*₅₀ is 0.645. So the choice does not hang on the extra step of the pulse.

**What may not be lost** (point 5), the medians of seeds 1 to 5 at the eight widths:

- Hmax/Mmax goes from 0.57 to 0.64, inside at every width (0.53 with the present set). The maximal M wave is 14.5 to 14.6 mV, inside, as in the present set.
- The threshold of the H reflex over that of the M wave goes from 0.71 at 50 µs to 0.38 at 2000 µs, inside at every width, and it is below 1 in every seed.
- The chronaxies are 510 µs for the M wave and 1017 µs for the H reflex, inside (514 and 1022).
- **The stretch reflex is not later.** Seeds 1 to 5: 50.0, 50.5, 47.5, 50.0 and 50.0 ms, against 49.5, 50.0, 49.5, 51.5 and 50.5. The median is 50.0 ms in both, and it comes later in two seeds of the five, by 0.5 ms. It is still later than in people (43.3 ms at most).

**The Ia fibres.** The spread is one for every axon. Share of the 400 Ia fibres of the soleus that a pulse of 1 ms fires, median of seeds 1 to 5:

| spread | 2.5 mA | 3 | 3.5 | 4 | 4.5 | 5 | 5.5 | 6 | 6.5 | 7 |
|---|---|---|---|---|---|---|---|---|---|---|
| 5% | 0% | 1.5% | 14.0% | 31.5% | 47.0% | 63.2% | 80.0% | 94.0% | 99.5% | 100% |
| 15% | 1.5% | 6.8% | 18.0% | 35.0% | 49.5% | 64.0% | 78.0% | 87.5% | 94.5% | 98.0% |

It widens the two ends and leaves the middle.

**The other lines with a pulse in a nerve.** Those of section 37.12, with the same programs and the same signals (the filtered EMG for the posterior root, the raw one for the rest). Medians of the seeds, with the lowest and the highest: seeds 1 to 5 for the inhibitions, 1 to 3 for the rest.

| measure | people: median (quartiles) | version 3 | new set |
|---|---|---|---|
| F wave of the SOL: persistence | 0.86 and 0.83 | 0.85 (0.83–0.85) | **0.71 (0.69–0.72)** |
| its amplitude (µV) | 370 ± 169 and 350 ± 120 | 170 (170–174) | 158 (155–158) |
| F wave of the TA: persistence; amplitude (µV) | 0.32 and 0.33; 143 ± 98 and 165 ± 60 | 0.33; 101 (98–102) | the same |
| maximal M wave of the TA to its negative peak (mV) | 4.8 ± 0.3 (SE) | 5.1 (4.9–5.5) | the same |
| posterior root reflex of the SOL: maximum over Mmax | 0.64 (0.52–0.74) | 0.52 (0.52–0.54) | 0.59 (0.59–0.61) |
| its chronaxie (µs); threshold at 50 µs over that at 1000 | 320 (279–354); 6.19 (5.48–6.76) | 344; 6.29 | 344; 6.32 |
| its recruitment, I90/I10, at 50 and at 1000 µs | 1.20, 1.41 | 1.24, 1.26 | 1.39, 1.39 |
| second posterior root reflex over the first, SOL, at 25, 50, 200 and 400 ms | 0.01 (to 0.06), 0.02 (0.01–0.13), 0.64 (0.47–0.84), 0.52 (0.35–0.73) | 0.11, 0.01, 0.76, 0.76 | 0.11, 0.01, 0.82, 0.82 |
| the same, TA | 0.15 (0.07–0.17), 0.18 (0.09–0.24), 0.60 (0.44–0.81), 0.45 (0.35–0.68) | 0.18, 0.64, 0.80 (0.76–0.91), 0.81 | 0.19, 0.65, **0.89 (0.73–0.91)**, 0.89 |
| fall of the H reflex at 0.1, 0.2, 0.3125 and 0.5 Hz (%) | 0, 2, 8, 24 | 0, 3, 14, 24 | 1, 8, 13, 22 |
| the same at 1, 2 and 5 Hz | 57, 68, 70 | 45, 66, 81 | 43, 63, 80 |
| the same at 1 Hz, pulses 6 to 10, first reflex of 19 and 50% of Mmax | 75, 56 | 49, 33 | 46, 30 |
| reciprocal inhibition: reflex over the test at 2, 3, 4 and 5 ms | 0.85, 0.85, 0.88, 0.89 | 0.83, 0.90, 0.95, 0.98 | 0.85, 0.91, 0.94, 0.95 |
| recurrent inhibition, units that fire again; Ib inhibition, reflex over the test | 6 to 87% of the first; 0.89 | 0 to 4; 1.00 | 0 to 4; 1.00 |

- **The F wave of the soleus is rarer,** 0.71 against 0.85, further from the 0.86 and 0.83 of Fisher in every seed. The larger reflex leaves fewer somas for the antidromic volley (section 20). It is more than the 0.10 by which section 37.11 counts a change, and by that rule `recurrentDischarge` of the soleus, now 0.009, would be fitted again to this line.
- **The pair at 200 ms in the TA leaves people** by the median of three seeds, 0.89 with a third quartile of 0.81. The present set is at 0.80 with the highest seed at 0.91, so it is near the limit in both.
- **The maximum of the posterior root reflex and its recruitment at 1000 µs come nearer to people,** and the recruitment at 50 µs goes away, because in the model it hardly depends on the width.
- The rest keeps its side.
- In two seeds the first reflex of 19% of Mmax falls below 5.2 mA, the lowest current of the curve of section 37.9, so four currents from 4.8 to 5.1 mA were added there.

**Measures 7 and 9 of the gate, already seen** (point 7). Calculated once, with the program of the gate, seeds 1 to 5. Both go through people and come out on the other side.

| measure, at 1.5 times the motor threshold | people, quartiles | version 3, median (seeds 1 to 5) | new set, median (seeds 1 to 5) |
|---|---|---|---|
| 7: M wave (% of Mmax) | 41.6–64.4 | 93.4 (93.4, 95.6, 86.8, 96.1, 92.4) | 32.6 (38.8, 62.3, 14.8, 29.3, 32.6) |
| 9: H reflex (% of Mmax) | 16.3–33.7 | 6.6 (6.4, 4.0, 15.0, 6.7, 6.6) | 52.8 (46.8, 38.7, 60.1, 52.8, 57.4) |

- **Measure 7 is nearer to people than before,** 9 points outside in place of 29. **Measure 9 is further,** 19 points above in place of 10 below.
- **Why the five lines and these two disagree.** Here the motor threshold is the first current with an M wave of 0.2 mV, about 1.3% of Mmax, which a few axons give. With a spread of 15% those few have thresholds far below the rest: the motor threshold falls from 10.5–11.25 mA to 7–9.25, and 1.5 times it is then
  below the current of half of the M wave. *I*₁₀, *I*₅₀ and *I*₉₀ do not see those axons. So the growth from 10 to 90% is that of people, and the first axons come too early.
- It also changes too much from one seed to another, from 14.8 to 62.3% in measure 7, because it hangs on a few axons. The spread is drawn from a normal distribution, whose tail has no source here; a tail that is shorter was not tried, and is not a value of the profile.

**What this does not say.** The synapses of the Ia fibres also act in the voluntary contractions, and the rule above has no line of them. Before the set enters a version of the profile, the lines of section 37.12 with a contraction have to be measured again. No value of the profile, no scenario and no result of the simulator changes here; the set is a candidate, and the maintainer decides.

### 14.9 What spreads the recruitment of the pool by the Ia fibres: the sources, the model as it is and the rule, written before the runs (issue #249)

Written on 2026-12-30, before any run with a change. **In the profile the median motoneuron of the soleus needs 1.7 times the Ia fibres of the
first 2% of the pool; in relaxed people an indirect estimate gives about 24 times.** The rule below tries the spreads that the sources allow. That nothing
changes is a valid result.

**1. The sources of the three spreads.** None is of the human soleus with the recruitment threshold beside it.

| spread along the pool | source | what it gives | how it was read |
|---|---|---|---|
| threshold | Gustafsson and Pinter (1984, doi:10.1113/jphysiol.1984.sp015511); cat, anaesthetized, hindlimb | rheobase of 153 motoneurons from about 2 to 32 nA; 4.5 ± 1.5, 11.7 ± 2.0 and 21.0 ± 4.0 nA in the groups that correspond to S, FR and FF. Depolarization at threshold 14.4 ± 3.7, 18.5 ± 3.5 and 20.1 ± 2.4 mV (section 43.1) | the article |
| | Zengel et al. (1985, doi:10.1152/jn.1985.53.5.1323); cat, medial gastrocnemius | mean rheobase from 5 nA (S) to 21 nA (FF); input resistance 1.6, 0.9 and 0.6 MΩ (S, FR, FF) | the article |
| strength of the Ia synapse | Heckman and Binder (1988, doi:10.1152/jn.1988.60.6.1946); cat, medial gastrocnemius, tendon vibration | the effective synaptic current is about twice as large in the motoneurons of high input resistance as in those of low, which spreads the thresholds of recruitment about twice more | the abstract |
| | Zengel et al. (1983, doi:10.1152/jn.1983.49.4.922); Harrison and Taylor (1981, doi:10.1113/jphysiol.1981.sp013638); cat, triceps surae | the Ia EPSP is largest in S, then FR, then FF; heteronymous EPSPs of 15 soleus motoneurons from 0.3 to 3.4 mV, mean 1.4 | the abstracts |
| | Awiszus and Feistner (1993, doi:10.1007/BF00229795); 36 motor units of the soleus of 6 people | an estimate of the Ia EPSP beside the conduction velocity of the axon | the abstract, whose public text stops before the result |
| amplitude of the surface MUAP | de Freitas and Kohn (2024); soleus, 10 people | 9.3 to 43.9 µV from the 10th to the 90th percentile, only of the units that stand out of the baseline, with no recruitment threshold (section 21.6) | the published files |

The measures in people that the pool should give: McComas et al. (2018), as in section 14.6; and McComas et al. (1979, doi:10.1136/jnnp.42.12.1091, now
read in full): 2.6 ± 0.7 EPSPs for the motoneurons of the smallest reflexes (under 2% of the pool, 14 legs) and 62 ± 20 for the median one (38 to
103), about 24 times. The 62 rests on assumptions: 320 Ia fibres, a ratio taken from other muscles, and a normal curve of thresholds.

**2. The model as it is.** Version 3 of the profile, the runs of section 14.6 repeated with the engine of release 4.14.0 and the motoneurons kept one by one.

| motoneurons of the soleus, by the Ia fibres that they need | % of the 400 fibres, mean of seeds 1 to 5 (range) |
|---|---|
| the first one | 46.2 (45.8–47.2) |
| the first 2% (mean of 18) | 48.9 (47.8–49.8) |
| the first 10%, 25% and 50% | 54.5 (54.0–55.0); 64.0 (63.5–64.5); 82.8 (81.5–83.8) |
| median over the first 2%; people, about 24 | 1.69 (1.64–1.74) |
| motoneurons that never answer, of 900 | 245 (244–247) |

- *Threshold.* From the geometry of section 43.1 the rheobase of the pool goes from 5.6 to 40.6 nA, 7 times, against 16 in the cat. In the S units it
  goes from 5.6 to 13.8 nA, mean 9.2, against 4.5 ± 1.5: the model has the S units higher, and not only closer together.
- *Ia synapse.* Every motoneuron of the soleus has the same conductance, 330 nS. The model has no way to grade it inside a type, and 800 of the 900
  units are S.
- *MUAP.* The amplitude grows 61 times along the S units. So the motoneurons that answer first add almost nothing to the reflex, and the curve is convex.

**3. The conditions.** Three changes, only in the soleus, alone and together: `T`, `I`, `A`, `TI`, `TA`, `IA`, `TIA`, beside the profile. One value each,
and none added after a curve is seen.

- **`T`, the threshold.** Inside each type the threshold covers the standard deviation of the cat: the mean ± √3 SD, the ends of a uniform distribution
  with that SD. S 8.0 to 20.8 mV, FR 12.4 to 24.6, FF 15.9 to 24.3, in place of 12.35 to 16.45, 16.45 to 19.30 and 19.30 to 20.90. The model
  gives the lowest threshold to the smallest unit, so all of the SD is taken as one with the size. That is the widest reading, since the SD also has the error of the measure.
- **`I`, the Ia synapse.** The conductance of the Ia synapses of the three muscles on a motoneuron of the soleus is multiplied by (*Rn* / *Rn* of the last S unit)^*k*, with *k* such that the first motoneuron
  has twice the weight of the last one. It needs an option of the engine, off by default. The article gives a current at the soma, and not a conductance: the ratio of the currents that comes out is measured and told.
- **`A`, the MUAP.** The amplitudes of Table 3 of Cisi and Kohn (2008), 0.105 to 0.125 mV (S), 0.125 to 0.30 (FR) and 0.30 to 0.50 (FF), with the curves of the
  profile: the set `profile-2008` of section 21.6. **It has no source in people for its order:** it is the other end of what these notes have, and shows how much of the misfit is the MUAP.

The conductance of the Ia synapses is found again in each condition, from 180 to 480 nS in steps of 30, as the one with Hmax/Mmax nearest to 0.50 in seed 1,
the middle of the 0.47 to 0.54 of the medians of people in section 14.2.

**4. The criterion.**

- *The fit:* the output at 10, 43 and 80% of the Ia fibres against 9.7, 28.1 and 51.5%, with the lines and the distance of section 14.6. The 10% has to be more than zero
  to be called reproduced, because the spread of the people reaches zero there.
- *The prediction:* the Ia fibres of the median motoneuron over those of the first 2% of the pool, against 24 (62/2.6). It chooses nothing. When the median one does not fire, the ratio is a lower limit.
- *Stage 1,* seed 1: the eight conditions. *Stage 2,* seeds 1 to 5: the profile, each change alone, and the combination with the smallest distance.
- *Ahead* is a condition with more lines inside than the profile, or as many and a distance at least 14 points smaller, the spread of one line. Otherwise the result is a limitation with its cause.

**5. What may not be lost,** for the condition ahead, by the median of seeds 1 to 5 against the profile: Hmax/Mmax and the threshold of the H reflex over that of the M wave at the eight widths of
section 14.2; the depression at 1 Hz (section 14.1); no motoneuron that fires on its own in 1 s; the 36 lines of the voluntary contraction of section 41.7, the maximal torque and ΔF of the soleus.
A line that leaves people goes to the maintainer with its size.

**6. When it stops, and what it does not touch.** If no condition is ahead, no other value is tried. The profile, the published scenarios and their results do not change: a condition ahead is an option or a candidate for
the next version of the profile, and the maintainer decides. The thresholds of the axons and their spread belong to issue #267, whose result may move the input of this curve. No measure of the gate is used.
The sources reserved in section 42.2 stay closed.

#### The result of the two stages

Runs of 2026-12-30, seeds 1 to 5. **The three changes together, `TIA`, are ahead of the profile: three lines inside against one, and a distance of 26 against 67. They do not reproduce the start of the curve, since with 10% of the Ia fibres
no motoneuron answers and people have a tenth of the reflex, and they take other measures out of people. So the result is a limitation with its cause, and not a set for the profile.**

| condition | Ia synapses (nS) | output at 10% of the Ia fibres | at 43% | at 80% | distance | Hmax/Mmax | Ia fibres at the first motoneuron (%) | median over the first 2% |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| people | | 9.7 | 28.1 | 51.5 | | 0.47–0.54 | | about 24 |
| the profile | 330 | 0.0 | 0.0 * | 22.3 (21.0–27.4) * | 67.0 | 0.51 (0.45–0.54) | 46.0 (45.8–47.2) | 1.70 (1.64–1.74) |
| `T` | 330 | 0.0 | 4.6 (4.0–5.2) * | 35.8 (32.2–41.1) * | 48.9 | 0.56 (0.50–0.58) | 29.0 (27.8–31.0) | 2.31 (2.12–2.38) |
| `I` | 330 | 0.0 | 2.3 (2.1–2.9) * | 34.6 (31.0–39.6) * | 52.3 | 0.56 (0.50–0.58) | 35.0 (33.2–36.5) | 1.96 (1.88–2.01) |
| `A` | 330 | 0.0 | 0.2 (0.0–0.3) * | 40.2 (35.1–47.1) | 49.1 | 0.61 (0.52–0.64) | 46.0 (45.8–47.2) | 1.70 (1.64–1.74) |
| **`TIA`** | **270** | 0.0 | **18.2 (14.7–20.1)** | **45.3 (38.7–52.2)** | **26.4** | 0.58 (0.50–0.60) | 27.8 (25.0–29.0) | 2.72 (2.65–2.82) |

Median of the seeds (lowest and highest seed); an asterisk marks a line more than 13.9 points from the people. The line at 10% is inside in every condition only because the spread of the people reaches zero, so it is not reproduced in any.
Stage 1, the distance in seed 1: `TIA` 35.9, `TA` 39.4, `TI` 44.0, `IA` 48.1, `T` 52.4, `A` 54.0, `I` 55.9 and the profile 68.3. No motoneuron fired on its own in 1 s in any condition.

- **No single change is enough,** and each one alone takes 15 to 18 points off the distance.
- **The threshold and the synapse act on who answers first; the MUAP acts only on how much the first ones weigh.** With `A` the motoneurons answer exactly as in the profile, and the output at 80% goes from 22 to 40%. That part has no source in people for its order.
- **The prediction is not met.** The median motoneuron needs 2.7 times the Ia fibres of the first 2%, against 1.7 in the profile and an indirect estimate of 24. The spreads of the cat, even at their widest reading, give a small part of it.
- **`I` goes beyond its source.** The effective current at the soma, from the geometry of the two compartments with the soma at rest, was calculated and not run. With the same conductance on every motoneuron, the first one already gets 2.1 times the current of the last FF one,
  with 100 nS open, and 1.8 times with 330: the factor of two of Heckman and Binder was in the model before the change. With `I` it is 4.0 and 3.4. So `I` counts the size twice, and `TIA` should be read as an upper limit of what these spreads can do.

**What `TIA` loses.** Median of seeds 1 to 5 (lowest and highest seed), beside the profile in the same runs.

| line | people | the profile | `TIA` |
|---|---:|---:|---:|
| threshold of the H reflex over that of the M wave, 0.05 to 2 ms, eight widths | 0.80 to 0.39, quartiles in section 14.2 | 0.69 to 0.37, inside the quartiles in the eight | **0.59 to 0.31, outside in the eight** |
| Hmax/Mmax, the eight widths | 0.47 to 0.54 | 0.53, inside in the eight | 0.58 to 0.59, inside in the eight |
| Mmax (mV), told and not a line of the rule | 10.3 to 12.6 | 14.5 to 14.6 | 5.0 to 5.1, below the first quartile in the eight |
| maximal torque of the triceps surae at 0° (N·m), at the lowest command that recruits the whole pool | 89 to 114, estimated | 111.8, at 100 spikes/s | **115.6**, at 125 spikes/s |
| depression of the H reflex by 10 pulses at 1 Hz, first reflex at half of Hmax (%) | 57 | 44.9 (43.0–47.7) | **20.1 (15.5–25.6)** |
| ΔF of the soleus, the 12 largest units, a ramp to about 20% of the maximal torque (spikes/s) | 2.11 to 3.2 between the quartiles, 1.82 the lowest | 0.70 (0.68–0.79) | 0.66 (0.59–0.81) |
| lines of the voluntary contraction at 10, 30 and 50% (section 41.7) inside the range of the people | | 30 of 36 | **27 of 36** |

- **The reflex comes too early.** The lowest thresholds go down with the spread, so the first motoneurons answer to fewer Ia fibres, and the reflex reaches its criterion at 0.31 to 0.59 of the current of the M wave. The Ia thresholds of version 3 were fitted with the narrow pool.
- **The depression at 1 Hz falls to less than half.** The first reflex is of the same size in both, 28 and 27% of Mmax in seed 1. In a pool whose thresholds are close together a small loss at the synapse silences many motoneurons; in a pool that is spread it silences few.
  The narrow pool of the profile and its depression at 1 Hz go together, and a wider pool would need a stronger depression of the synapse. That was not tried: the rule adds no value after a result is seen.
- **The soleus fires faster at every level.** Its median rate at 10, 30 and 50% is 8.4, 11.7 and 14.3 spikes/s, against 6.9, 9.9 and 12.6 in the profile and 7.0, 7.8 and 8.0 in people. About as many of its motoneurons are active
  (502, 749 and 831, against 495, 762 and 836), so the change is in how fast each one fires, and the first ones, with a lower threshold, are further above it. At 50% the profile was already above people, and `TIA` takes it further.
- **Four lines leave people and one comes in.** Out go the rate and the coefficient of variation of the soleus at 30% (11.7 spikes/s, people up to 10.3; 0.090, people from 0.092) and the rates of the two gastrocnemii at 10% (GM 5.5, people from
  6.5; GL 5.407, people from 5.410). The second and the fourth are at the edge. In comes the standard deviation of the torque at 10% (0.135, people 0.092 to 0.200; the profile 0.213).
- **The gastrocnemii were not changed.** Their rates at 10% fall because the command was found again, and the soleus with a lower threshold needs less of it.

**The conclusion.** The start of the curve needs a wider spread of who answers first than the sources allow in this model, and the spread that they do allow makes worse the order of the two waves, the depression at 1 Hz and the rate of the soleus.
The rule names `TIA` as the condition ahead, by the curve alone; by what may not be lost, it is not proposed for the next version of the profile. The curve of the profile stays a limitation, with three causes: the thresholds
of its S units are close together and high, all of them have the same Ia synapse, and the first ones to answer have the smallest MUAPs. No other value was tried. What was not tested: a stronger depression of the synapse
with the wider pool, and Ia thresholds fitted again to it.

`I` needs an option of the engine that was written for these runs and is not in the release. `T` and `A` use only values of the scenario.

## 20. The F wave: the recurrent discharge and the waves it gives

**What is asked (issue #125).** In ReMoto the antidromic invasion of the soma stopped there: the
spike was recorded at the soma and reached the Renshaw cells, but never went back down the axon,
so there was no F wave (`FWaveAbsenceTest`). The F wave is a routine measure, and with the H reflex
one of the first to change in the syndrome of Guillain–Barré. Here a rule that sends the discharge
back, its sources, and the F waves it gives in the soleus and in the tibialis anterior.

- **The mechanism.** The antidromic spike invades the initial segment and then the soma and the
  dendrites; when the spike of the soma and dendrites comes late enough, the initial segment (or
  the first node of Ranvier) has recovered and fires again, and that second impulse goes down the
  axon. In motoneurons of the cat whose soma spike was delayed by 0.5 to 0.6 ms or more, the
  re-excitation happened in practically every cell, and a small shortening of the delay abolished
  it; the shortest interval between the two impulses in the axon was 1.05 to 1.35 ms (Gogan,
  Gustafsson, Jankowska and Tyc-Dumont, 1984, J Physiol 350:81, doi:10.1113/jphysiol.1984.sp015189,
  read in full). Whether a motoneuron back-fires is then a matter of timing, which a soma slightly
  depolarized favours and one depolarized further prevents (Schiller and Stålberg, 1978, J Neurol
  Neurosurg Psychiatry 41:45, doi:10.1136/jnnp.41.1.45, read in full), not of the excitability
  alone.
- **How often.** About 1% of the motoneurons activated antidromically discharge again, whatever
  their excitability or conduction (Kimura, Yanagisawa, Yamada, Mitsudome, Sasaki and Kimura, 1984,
  Muscle Nerve 7:392, doi:10.1002/mus.880070509, the median nerve, abstract read); single motor
  units of the abductor digiti minimi gave one F response per 118 M responses in healthy subjects
  (Schiller and Stålberg, 1978, 145 units, stimuli just above the threshold of each unit), and
  single thenar axons stimulated alone, 7 of 44, after 1.7 ± 1.6% of the stimuli (Thomas,
  Johansson and Bigland-Ritchie, 2002, Muscle Nerve 25:77, doi:10.1002/mus.10005, abstract read).
  All of these are muscles of the hand, mostly with stimuli near the threshold.
- **Which units.** With submaximal stimuli, units of every size back-fire alike (Kimura et al.,
  1984; Thomas et al., 2002); some studies find a bias toward the large ones (Guiloff and
  Modarres-Sadeghi, 1991, Brain 114:1771, abstract read; Fisher, 2007, ScientificWorldJournal
  7:144, doi:10.1100/tsw.2007.49, read in full). With a supramaximal stimulus, the reflex discharge
  of a motoneuron collides with the antidromic volley in its axon, so the F wave of the soleus comes
  from the motoneurons that the reflex did not fire, those of higher threshold (Burke, 2016, Clin
  Neurophysiol Pract 1:9, doi:10.1016/j.cnp.2016.02.003, read in full, the legend of
  its figure 3;
  Espiritu, Lin and Burke, 2003, Muscle
  Nerve 27:720, doi:10.1002/mus.10388, abstract read).
- **The rule** (`recurrentDischarge`, the probability, per pool). Each antidromic invasion of a soma
  draws on its own, with the same probability in every motoneuron of the pool, and the discharge
  leaves the soma 1 ms after the invasion, the turnaround that the conduction velocity of the F wave
  subtracts (never measured in humans, Fisher, 2007), then goes down as a spike of the soma does,
  with the same collisions: with the next volley of a train, and, for a soma fired by the reflex
  before the volley arrived, with the volley itself, so that soma is never invaded. The bias toward
  the units of higher threshold with a supramaximal stimulus is not in the rule: it comes from the
  collision, which ReMoto had. Each motoneuron draws from a generator of its own, derived from the
  seed of the run (`Rng.independent(String, int)`), so no other draw changes.

**The measure** (`python/examples/f_waves.py`, with `--probabilities 0.005 0.01 0.02 0.05
--subjects 1 2 3` and then 0.03 for the soleus and 0.002 and 0.03 for the tibialis anterior). A
series of supramaximal stimuli, one pulse of 1 ms at 60 mA, on the posterior tibial nerve for the
soleus (`legacy-h-reflex-m-wave`) and on the common peroneal nerve for the tibialis anterior
(the same scenario with the pool of the tibialis anterior on and the stimulus on that nerve
instead), each stimulus a run of its own, with the seed of the run numbered by the stimulus (1 to
20), so the stimuli are as far apart as stimuli that leave nothing of the one before; EMG without
noise, step 0.05 ms. M wave: the first 15 ms; F wave: 20 to 60 ms after the stimulus; an F wave is
present with a peak to peak of 20 µV or more (Fisher's criterion) or of 0.1 mV or more (that of
Liu et al.); latencies from the stimulus to the onset of the response on the EMG, where its
absolute value reaches 10 µV.

| Muscle | Probability | Stimuli | Somas invaded | Persistence (20 µV) | Persistence (0.1 mV) | Units per F wave | F wave (µV) | F/M | Minimum latency (ms) |
|---|---|---|---|---|---|---|---|---|---|
| SOL | 0.005 | 60 | 65 to 69 | 0.27 | 0.20 | 1.0 | 132 | 1.2% | 28.40 |
| SOL | 0.01 | 60 | 65 to 69 | 0.32 | 0.20 | 1.1 | 121 | 1.0% | 28.40 |
| SOL | 0.02 | 60 | 65 to 69 | 0.65 | 0.35 | 1.8 | 126 | 1.4% | 28.40 |
| SOL | 0.03 | 60 | 65 to 69 | 0.90 | 0.42 | 2.1 | 121 | 1.4% | 28.35 |
| SOL | 0.05 | 60 | 65 to 69 | 0.95 | 0.55 | 3.1 | 161 | 1.9% | 28.35 |
| TA | 0.002 | 20 | 350 | 0.20 | 0.00 | 1.5 | 50 | 0.9% | 30.70 |
| TA | 0.005 | 20 | 350 | 0.55 | 0.10 | 2.1 | 61 | 1.3% | 30.15 |
| TA | 0.01 | 20 | 350 | 0.70 | 0.20 | 3.6 | 76 | 1.7% | 29.90 |
| TA | 0.02 | 20 | 350 | 0.90 | 0.25 | 6.9 | 100 | 2.6% | 29.65 |
| TA | 0.03 | 20 | 350 | 1.00 | 0.65 | 10.7 | 126 | 3.6% | 29.40 |
| TA | 0.05 | 20 | 350 | 1.00 | 0.80 | 17.4 | 156 | 4.5% | 29.35 |

The units per F wave and the F/M are means over the stimuli with one unit or more in the window,
the amplitude over those above 20 µV; the M wave is 8.02 mV in the soleus and 3.47 mV in the
tibialis anterior. The first unit of the F wave reaches its terminal 27.60 ms after the stimulus
in the soleus and, with 0.005 or more, 28.65 ms in the tibialis anterior, the latency of
`FWaveTest`.

- **The seeds of the subject.** The soleus has 20 stimuli for each of three seeds of the subject.
  At 60 mA every axon fires whatever its threshold, so the three give the same M wave in both
  muscles, and the same tibialis anterior, whose 350 somas are all invaded: its rows are those of
  one seed. In the soleus they change the somas the reflex leaves (65, 67 and 69), but the draws
  of the discharge come from the seed of the run, the variation from one stimulus to the next, so
  the 60 stimuli of a row share 20 sets of draws.
- **The persistence is that of the draws.** With N somas invaded, the share of the stimuli with one
  unit or more is 1 − (1 − p)^N: in the soleus, with N = 67, 0.49 with 0.01 against 0.52 measured,
  0.74 with 0.02 against 0.77, and 0.87 with 0.03 against 1.00 (each of the 20 sets of draws had a
  unit, which happens with probability 0.06). A replica of the generators in Python gives the units
  of the runs exactly, and over 3,000 seeds of the run their first draws behave as independent
  draws.
- **The reflex leaves few somas in the soleus.** Of the 900 motoneurons of the soleus, 831 to 835
  fire by the reflex before the antidromic volley reaches them and are not invaded, so the F wave of
  the soleus has one to three units. The tibialis anterior has no reflex in the scenario, and all
  its somas are invaded. That the reflex leaves fewer somas than in people is a hypothesis, not
  tested here: the people's reflex at a supramaximal stimulus is hidden by the same collision.
- **Against the people.** Fisher (1978, J Neurol Neurosurg Psychiatry 41:624,
  doi:10.1136/jnnp.41.7.624, Table 1, read in full; 18 subjects, a stimulus 25% above the
  supramaximal one at 0.5 Hz, an F wave under 20 µV counted as absent; the two sides): in the
  soleus a persistence of 0.86 and 0.83, an amplitude of 370 ± 169 and 350 ± 120 µV and a latency
  of 30.2 ± 2.7 and 30.5 ± 2.3 ms; in the tibialis anterior 0.32 and 0.33, 143 ± 98 and 165 ± 60 µV,
  30.1 ± 3.0 and 29.8 ± 5.0 ms. Liu et al. (2020, Front Neurol 11:544912,
  doi:10.3389/fneur.2020.544912, methods and results read; the 25 healthy controls, age 49.8,
  20 stimuli of 40 mA and 0.2 ms at 0.5 Hz, an F wave of 0.1 mV or more; mean ± standard error): in
  the tibialis anterior a persistence of 0.417 ± 0.033 and an F/M of 4.16 ± 0.32% (a standard
  deviation of about 1.6% across the 25).
  - **The minimum latency reproduces**: 28.35 to 28.40 ms in the soleus and 29.35 to 30.70 ms in
    the tibialis anterior, inside one standard deviation of Fisher's, with the distances of the
    scenario (0.6 and 0.66 m from the stimulus to the spinal cord), which do not change with age or
    height.
  - **The persistence of the soleus reproduces with 0.03** (0.90, against 0.86 and 0.83; with 20
    sets of draws its standard error is about 0.07), **not with 0.01** (0.32), the share of Kimura
    et al., because the reflex leaves 67 somas.
  - **The amplitude of the soleus does not reproduce**: 121 to 161 µV, more than one standard
    deviation under 370 and 350 µV, at every probability; an F wave of one to three units does not
    reach the people's.
  - **The amplitude of the tibialis anterior reproduces**: 50 to 156 µV, inside one standard
    deviation of 143 ± 98 µV; so does its F/M by the criterion of Liu et al., 3.5 to 5.1% of the M
    wave over the F waves of 0.1 mV or more from 0.005 to 0.05, against 4.16%.
  - **The persistence of the tibialis anterior is crossed, not measured, at the people's**: Fisher's
    0.32 and 0.33 lie between 0.002 (0.20) and 0.005 (0.55), and the 0.417 of Liu et al., by their
    criterion, between 0.02 (0.25) and 0.03 (0.65). With 0.01 it is 0.70 by Fisher's criterion and
    0.20 by that of Liu et al. The two references ask for probabilities ten times apart.
- **Which probability.** The rule takes the probability, and the model gives the persistence
  1 − (1 − p)^N. With the share of Kimura et al. (0.01) and of Schiller and Stålberg (1/118, 0.0085)
  the latency, the amplitude and the F/M of the tibialis anterior reproduce, and its persistence
  lies between the two references of that muscle; the persistence of the soleus asks for 0.03,
  because of the somas the reflex leaves, and its amplitude stays short at any probability. The
  default stays 0, the original.
- **What it does not represent.** The motoneurons that back-fire more often than the others (the
  repeater F waves); a probability that changes with the excitability of the soma, which Schiller
  and Stålberg relate to the delay of the spike of the soma; the slow drift that makes the F
  responses of a unit rare and grouped in time; the second impulse in the recurrent collaterals to
  the Renshaw cells.

- **In the calibrated clone** (`h-reflex-m-wave-published-ia`, issue #139). The clone puts
  together the MUAP keys of the ReMoto_AIDP scenarios, with the pools of the tibialis anterior and the
  gastrocnemii on, the threshold by charge on the posterior tibial nerve and the recurrent discharge
  of the soleus. Its M wave is 15.85 mV in the soleus and 7.49 mV in the tibialis anterior, peak to
  peak in the first 15 ms, against 8.02 and 3.47 mV above, and its tail lasts into the window of the
  F wave: by the criterion of 20 µV every stimulus had an F wave, at every probability. The F wave
  is measured there on the EMG of each stimulus minus that of the same stimulus without the
  discharge (`f_waves.py --subtract`, a run with the probability 0 and the same seeds): the draws
  of the discharge change nothing else, so the difference is the F wave alone. The soleus has 60
  stimuli, the seeds of the run 1 to 60, for each of the seeds of the subject 1 to 3; the tibialis
  anterior 60 with the seed of the subject 1.

| Muscle | Probability | Persistence (20 µV) | Persistence (0.1 mV) | Units per F wave | F wave over 20 µV (µV) |
|---|---|---|---|---|---|
| SOL | 0.02 | 0.75 | — | 1.8 | 209 |
| SOL | 0.022 | 0.81 | — | 1.8 | 217 |
| SOL | 0.023 | 0.84 | — | 1.9 | 224 |
| SOL | 0.024 | 0.87 | — | 1.9 | 224 |
| SOL | 0.025 | 0.88 | — | 2.0 | 223 |
| SOL | 0.028 | 0.94 | — | 2.1 | 232 |
| SOL | 0.03 | 0.94 | — | 2.2 | 250 |
| TA | 0.001 | 0.23 | 0.05 | 1.4 | 81 |
| TA | 0.0015 | 0.25 | 0.07 | 1.4 | 84 |
| TA | 0.002 | 0.33 | 0.07 | 1.5 | 78 |
| TA | 0.003 | 0.47 | 0.12 | 1.7 | 96 |
| TA | 0.005 | 0.65 | 0.20 | 2.2 | 108 |
| TA | 0.008 | — | 0.37 | 3.0 | — |
| TA | 0.0085 | — | 0.43 | 3.3 | — |
| TA | 0.009 | — | 0.48 | 3.4 | — |
| TA | 0.01 | 0.93 | 0.53 | 3.6 | 143 |
| TA | 0.02 | 0.98 | 0.83 | 7.1 | 238 |
| TA | 0.03 | 1.00 | 0.97 | 10.6 | 310 |

- **The somas invaded are those of the scenario above**: 67 or 68 in the soleus, all 350 in the
  tibialis anterior. With the larger MUAP nearly every F wave of one unit passes 20 µV, so the
  persistence by the criterion is near that of the units, which it was not above (0.90 by the
  criterion with 0.03 in the soleus, 1.00 by the units).
- **The persistence of the soleus reproduces Fisher's with 0.023**: 0.84 (0.82 to 0.87 over the
  seeds of the subject), against 0.86 and 0.83. That is the probability of the clone; with the
  0.03 of the scenario above it is 0.94.
- **With 60 sets of draws the persistence is above 1 − (1 − p)^N.** With N = 68 and 0.03, 0.95
  by the units against 0.87, while the mean number of units per stimulus is N·p (2.09 against
  2.04): the count of units varies less from one stimulus to the next than independent draws
  would make it. The cause was not tested.
- **The latency reproduces and the amplitude of the soleus does not**: a minimum latency of 28.35
  to 28.40 ms in the soleus and 29.50 to 31.25 ms in the tibialis anterior; an F wave of 209 to
  250 µV in the soleus, more than one standard deviation under 370 and 350 µV.
- **The tibialis anterior reproduces Fisher's persistence with 0.002** (0.33, against 0.32 and
  0.33) **and that of Liu et al. with 0.0085** (0.43, against 0.417 ± 0.033): four times apart in
  the clone, against ten above. They are the values of the *Reference of the probability* of the
  editor, and the clone ships without a recurrent discharge in the tibialis anterior.
