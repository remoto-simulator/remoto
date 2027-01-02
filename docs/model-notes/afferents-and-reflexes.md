# The afferents, the spindle and the reflexes

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- In open loop the spindle pauses and keeps firing as its source says (section 6), but half of the response
  to the static drive is missing unless the chain fibre, an option, is on (section 6.1). Against Ia afferents
  of cats and rats, the shape of the ramp, the plateau and the release reproduces; the effect of
  the history of the stretch is absent (section 22).
- In perturbations of the ankle the stiffness is less than half that of people and the
  reflex gain 2.9 times theirs (section 25.9). No combination of the options gives both: the loop is
  outside the validity (section 25.7).
- The M1 is later, larger and more dependent on the velocity than in people. Without the mass of the
  intrafusal fibres, an option, its size in the soleus is inside their range, but not its latency (section
  25.5).
- The group II afferents give the M2 its latency, and its size only in the soleus (section 25.9).
- The stretch reflex alone sustains a clonus of the ankle, at less than half the frequency
  of people (section 28.2).
- At rest the reciprocal inhibition is far stronger than in people, and the protocols of the recurrent and
  the Ib inhibition give none (section 45).

**What it changes for who uses the model**

- `hillShortRangeStiffness`, `spindleMass` and `spindleChain` are off by default. Each one moves the
  reflex: say which you used.
- The gains "of bag 2 and chain" reach bag2 only, unless `spindleChain` is `"source"` (section 6.1).
- In a window cut out of a contraction, use `parallel_cascade` with `center=True`: without it the mean of
  the torque adds to the stiffness and the gain (section 25.6).
- Do not use the spindle for an effect of the previous stretch: the model has none.
- Before `aff1` receptor-driven afferents fired 5 to 30% too slowly; group II is as irregular as Ia (section 5).
- Before `hill1`, an Ia rate of hundreds of spikes/s came from the muscle, not the spindle (sections 6
  and 7).
- Do not compare the Ib rate, or the effect of its synapses, before and after `gto1`: the tendon organ
  adapted in milliseconds, not seconds (section 44).
- Do not take the stiffness, the reflex gain, the clonus or the size of these inhibitions from a scenario
  (sections 25.7 and 45).

## 5. The afferents

Afferent fibres fire through a gamma process over the receptor rate, with declared orders of **25**
for Ia, **30** for Ib and **400** for group II.

Two notes on what the code does with that, both faithful to the original:

- **The order 400 of group II only applies to the first interval.** `reset()` draws the initial
  threshold with the order of the fibre type, but the next draw, after each spike, uses the Ia order
  for group II as well. Since a simulation runs thousands of intervals, the constant is inert in
  practice: group II fibres end up as irregular as the Ia ones (CV 0.20) instead of four times more
  regular (CV 0.05).
- **The rate takes a Gaussian draw on every step.** The published equation adds an initial firing
  rate per fibre to the receptor rate; the code draws that term again on each step, from a Gaussian
  with mean 5 Hz and standard deviation 0.5 Hz. The measured effect on irregularity is small next to
  the variability of the gamma threshold, but the term is per step and not per fibre.

No public scenario overrides the afferent order (counted on 2026-12-22): the
`afferentGammaOrder` setting exists and none of them has it.

**The order does what the theory says.** With a stable muscle (engine `hill1`, section 7) and a
fusimotor drive of 50 and 48 pps, so that the soleus Ia fire tonically, the local CV2 of the
intervals between 500 and 2000 ms is **0.20 for order 25** (theory ~0.2) and **0.81 for Poisson**
(theory ~0.75). An earlier measurement, without fusimotor drive and on an oscillating muscle, gave
0.62 and 0.70 and suggested the order hardly mattered; the oscillation was modulating the rate, not
the generator. `NerveAndAfferentOptionsTest` pins both values.

**The loss of fibres (`afferentLoss`, issue #107).** A fraction of the fibres of a type can be lost,
counted from the largest down: the highest index, which in the gradients of the original is the
fastest fibre and the one with the lowest threshold to the stimulus (in the soleus Ia of
configuration 24, 62 to 67 m/s and 18 to 9 mA). The lost fibre is built and updated like the others,
so the draws of the fibres that stay are those of the whole type, and its spikes are dropped before
they reach a synapse or the results. On `legacy-h-reflex-m-wave` with the pulse at 14 mA instead
of 12 (seed 1, 50 ms at 0.05 ms), losing 0, 10, 20, 30 and 40% of the 400 soleus Ia leaves the pulse
firing 224, 184, 144, 104 and 64 of them, and the H reflex (peak to peak of the soleus EMG from 28
to 50 ms) is 3.31, 2.72, 1.11, 0.08 and 0 mV, while the M wave (from 5 to 28 ms) is 5.47 mV in all
five, the same samples. At the 12 mA of the scenario the reflex goes sooner: with 10% of the Ia of
both the soleus and the lateral gastrocnemius lost, the pulse fires 96 soleus Ia instead of 136 and
the H reflex falls from 0.61 to 0.001 mV. The 14 mA, which fire 224, leave room for a gradual fall.

**The rate no longer depends on where the electrode is (engine `aff1`, issue #220, 2026-12-25).** After a spike made by
the receptor, the fibre was silent for its refractory period of 5 ms and also for the time the spike takes from the
muscle to the point of the stimulus, even with no stimulus. The original wrote the spike with the instant at which it
would pass the electrode, and counted the period from there; the code of 2014 already did this. Now:

- the refractory period of the receptor counts from its own spike;
- the axon at the electrode is refractory only after a spike has passed there, so a stimulus given while a spike is on its way
  fires the axon. Before, it was ignored;
- the spike of the stimulus that goes back to the muscle and the one of the receptor that comes annihilate where they meet, as in the
  motor axon, and the spinal cord gets the one of the stimulus. With none on the way, the one of the stimulus reaches the
  receptor and leaves it refractory. It does not restart the count to the next spike of the receptor, a choice of the model.

A fibre alone, with a constant rate of the receptor and the electrode at 0.2 m, 60 s. The loss grew with the rate and with the
conduction time, so also with the length of the nerve and with cold. What is left below the rate of the receptor is the 5 ms:

| Fibre | Rate of the receptor (Hz) | Before (Hz) | `aff1` (Hz) | Change |
|---|---|---|---|---|
| Ia | 20 | 17.3 | 18.3 | +6% |
| Ia | 50 | 35.5 | 39.9 | +12% |
| Ia | 100 | 55.1 | 66.4 | +21% |
| Ib | 50 | 35.4 | 39.9 | +13% |
| II | 20 | 16.5 | 18.4 | +12% |
| II | 50 | 32.1 | 40.0 | +25% |
| II | 100 | 47.3 | 66.7 | +41% |

In the network, against the same engine with the fibre of before. Each cell is the mean change and, in parentheses, the smallest and
the largest of the seeds, from 1 on. The seeds are few and the runs short, and a change with both signs is not told apart from zero:

| Scenario, window and seeds | Ia spikes of the soleus | Spikes of its motoneurons | Its mean force |
|---|---|---|---|
| `legacy-ia-feedback`, 0.3 to 1 s, 4 | +6.4% (+6.1 to +6.7) | +1.0% (−1.4 to +2.7) | −0.5% (−1.4 to +0.5) |
| `clonus`, 0 to 1.2 s, 4 | +8.6% (+7.3 to +9.1) | +5.8% (+3.7 to +8.2) | +1.2% (+0.7 to +1.4) |
| `legacy-position-task`, 0.3 to 1.2 s, 4 | −2.8% (−11.7 to +3.9) | +42% (+27 to +90) | +7.6% (+1.3 to +12.7) |
| `legacy-postural-control`, 0.2 to 1 s, 4 | +5.1% (+4.3 to +6.3) | +4.5% (+1.9 to +7.8) | +3.0% (+1.2 to +5.6) |
| `legacy-stretch-reflex`, before the stretch, 5 | +13% (+8 to +18) | +0.7% (−2.5 to +6.8) | −2.4% (−4.4 to −1.6) |
| `legacy-stretch-reflex`, in the stretch, 5 | +3.3% (−1.7 to +5.3) | +4.6% (+0.5 to +8.1) | not measured |

- **The start of the position task changes most.** Its motoneurons fire few spikes there (149 against 212 in the window), so the reflex
  weighs much in it.
- In `legacy-postural-control` the Ib fibres of the soleus fire 13% more and the group II 5.8% more, in every seed.
- In `legacy-stretch-reflex` the force before the stretch falls in every seed, with more Ia spikes. The reason was not looked for.
- The draws of the network come from one generator, one per fibre outside its silence, so with other silences every other
  draw changes too, and one seed is not a paired comparison.
- At their full duration, 28 of the 90 public scenarios change with `aff1`, all with a receptor that makes a fibre fire; `CHANGELOG.md`
  lists them. The other 62 give the same results, bit for bit.

The measures of sections 6, 22, 25, 28, 44 and 45 come from engines before this correction, and were not made again.

`AfferentFiberTest` pins the rate at two positions of the electrode, the stimulus during a spike in transit and the collision.

## 6. The muscle spindle

The Mileusnic model is the default, and its equations are those of its source. In open loop the pause and
the maintained firing of the validation figure of the original paper are there. The size of the response
to the static fusimotor drive is that of the figure only with the chain fibre on, an option (section 6.1).

**What was measured.** With an *imposed* triangular stretch from 0.90 to 1.08 L0 at ±0.18 L0/s, on
an isolated spindle with no afferent feedback, the Ia firing rate (pps; the shortening phase ignores
the first 50 ms, which is the corner of the triangle). First as every published scenario runs, with the
chain fibre silent, and then with it on:

| condition | peak while lengthening | mean while shortening | minimum while shortening | the three with the chain on |
|---|---|---|---|---|
| no fusimotor drive | 27.8 | 0.9 | 0.0 | 36.6, 0.9, 0.0 |
| dynamic only, 35 pps | 47.2 | 0.5 | 0.0 | 49.8, 0.6, 0.0 |
| dynamic only, 70 pps | 71.8 | 0.2 | 0.0 | 74.3, 0.4, 0.0 |
| dynamic only, 200 pps | 97.4 | 0.4 | 0.0 | 99.9, 0.5, 0.0 |
| static only, 35 pps | 28.4 | 4.1 | 0.0 | 44.3, 6.8, 0.0 |
| static only, 70 pps | 30.1 | 12.1 | 7.8 | 56.1, 23.8, 15.3 |
| static only, 200 pps | 36.0 | 20.5 | 16.1 | 73.7, 49.1, 40.3 |

What the paper says of the shortening holds in both: **without static drive the activity ceases** — the
mechanism is the viscosity of the bag1 fibre, which leaves its transduction zone slack — and **with static
drive the activity is maintained** and does not reach zero.

**The sizes are not those of the figure, by the gains.** In Fig. 4 of the paper the model peaks at 142, 218
and 290 pps with the dynamic drive at 35, 70 and 200 pps, and at 125, 156 and 206 with the static one, read
from the figure to 3 pps. The gains of a scenario that sets none, 7000 for bag1 and 3800 and 3000 for the
other two, are 0.35, 0.38 and 0.41 of the 20,000, 10,000 and 7250 of its Table 1: they were lowered so that
the mean rates are those of people. Up to release 4.10.0 this section said that the peak of about 100 pps
was that of the paper. It is not: the paper gives "around 100 pps" for its small sinusoids (Fig. 6), and
not for this stretch.

**The practical consequence.** When a **closed-loop** scenario produced a spindle output far above
that — hundreds or more than a thousand hertz — the spindle model was not what changed. **The main
cause turned out to be the muscle, not the spindle:** up to engine `nrv1` the Hill muscle was
integrated by explicit Euler, which is unstable above about 43% activation at the 0.05 ms step
(section 7). Above that the muscle oscillated with a period of two steps, its acceleration
alternating by hundreds of m/s², and the spindle takes the acceleration through the `M·L̈` term of
the intrafusal fibre. In `legacy-stretch-reflex` the spindle output averaged 577 Hz while the muscle
shortened, with peaks of 2425 Hz; with the muscle stable it is 2.9 Hz, against 20.3 Hz on the
plateau — the Ia pauses — and it stays under 29 Hz once the model has settled. Three facts about the
formulation remain true, and make the model sensitive to a disturbed input, though none of them is a
coding error:

- the velocity term `|v|^0.3` has an **infinite derivative at zero**;
- within a nominal shortening phase the reflex loop makes the velocity **cross zero** many times, so
  the spindle responds to real lengthening, repeatedly, inside a window labelled as shortening;
- the output equation of the primary afferent is linear in the sensory stretch and has **no ceiling**.

All the published validation used imposed, smooth kinematics on an isolated spindle. A closed-loop
scenario operates the model outside that range, and that is where the output inflates. Two more
things worth knowing: the gains were tuned to match human **mean** rates, not transients; and the
recruitment range of the afferents was designed for rates on the order of tens of hertz, so an
output far above that puts the fibres outside the range for which the rate → spike conversion was
parameterised — the observable effect is synchrony between fibres.

`SpindleShorteningPauseTest` pins what the paper says of the shortening, with and without the chain
fibre, and the six peaks of the figure with the gains of the paper; `SpindleResponseTest` pins the behaviour inside the scenarios — the pause on
shortening, the physiological range, and the dynamic response, which shows in the spindle output
(1.15 times the plateau) but not in the afferent firing, with no fusimotor drive. Together they
separate two questions that are easily confused: whether the spindle model is wrong, and whether
what it is given is. On what has been measured, the second.

Against recorded afferents, the cat and the rat stretched as here with no fusimotor drive, the shape
of the response reproduces and its dependence on the history of the stretch is absent (section 22).
Against the stretch reflex of the soleus of people (ramps into dorsiflexion), the M1 that the
spindle drives through the Ia afferents grows with the acceleration of the stretch over its first
10 ms, as it does in them. It grows far more than in them with the velocity, and it lasts as long as
the velocity of the fibre rises, which the output of the spindle follows (sections 25 and 25.2).
Without the mass of its intrafusal fibres (section 6.2) the size of the M1 and its dependence on the
velocity come inside the range of the people, and its latency does not (section 25.5).

**Read against the sources** (issue #238, 2026-12-27). The spindle has the eight equations and the constants of Table 1 of Mileusnic et al. (2006),
but for the gains above and the chain fibre of section 6.1. The tendon organ has equations 1 to 3 of Lin and Crago (2002), and its response to a
step of force is that of the closed form, to 2 parts in 100,000 over 10 s. The spindle of Prochazka was not read: its paper was not at hand, and no
public scenario uses it.

**The presynaptic inhibition has one phase, and that of people has two.** A volley of the source removes the fraction `gain` of the release
after the latency (5 ms), at once, and the inhibition decays with one time constant (100 ms). With a gain of 0.3 the release is 0.70 at 5 ms,
0.73 at 15 ms and 0.88 at 100 ms. Mizuno and colleagues, as cited by Mezzarane et al. (2015, [doi](https://doi.org/10.1371/journal.pone.0121496)), found one
phase from 5 to 50 ms and another from 70 to 200 ms after a pulse on the common peroneal nerve; in Mezzarane et al. the two were of similar size, at 15
and 100 ms. Here that at 100 ms is 43% of that at 15 ms. With a source that fires tonically, the inhibition tends to the gain times the
rate of each neuron times the time constant, and it saturates at 1. The times are starting values and not a calibration, and no public scenario uses it.

### 6.1 The chain fibre: silent in the original, as an option

**What the original does.** The spindle has three intrafusal fibres — bag1, bag2 and chain — and the
chain's contribution to both afferents is **exactly zero**, always. The chain's constructor takes no gain,
so the gains of its afferents keep Java's default, 0. The settings `primaryBag2AndChainGain` and
`secondaryBag2AndChainGain` reach only bag2, although their names promise both. The chain's tension is
integrated all the same.

**What the source does.** In Mileusnic et al. (2006) the chain enters the Ia summed with bag2, before the
occlusion with bag1, and the II is the sum of bag2 and chain. The two were first fitted to the recordings as
one fibre, since a constant drive cannot tell them apart, with a gain of about 20,000 pps/L0 for the Ia, and
then separated: each has half of that gain in Table 1, 10,000. They differ in the drive. The chain saturates
at a higher rate, and it follows a change of the drive at once, where bag2 has a time constant of 205 ms.

**The option (issue #197, engine suffix `chn1`).** The setting `spindleChain`, and the field *Chain fiber*
of the *Proprioceptors* screen, take `"original"`, the default, or `"source"`, which gives the chain the two
gains of bag2. As with bag2, only the muscles of the ankle have them. Without the setting every result is
the same, bit for bit (`ChainFiberTest`).

**Against the figures of the paper.** The recordings in its Figs. 3, 4 and 6 are of Ia afferents of the
cat: ramps at 0.11 and 0.66 L0/s, the triangles above and sinusoids at 1 Hz, with no drive, the dynamic one,
the static one or both. The dots of 16 panels were read from the images and compared with the spindle on the
same stretches. The error is the root mean square over the panels, each with the same weight:

| gains | chain | error as it is, pps | one scale for every panel | error with it, pps |
|---|---|---|---|---|
| of the source | silent | 45.8 | × 1.18 | 42.1 |
| of the source | on | **19.4** | × 1.04 | 18.6 |
| of ReMoto | silent | — | × 3.36 | 39.7 |
| of ReMoto | on | — | × 2.89 | **17.2** |

- **With the gains of the source and the chain on, the spindle of ReMoto is the model of the paper.** Its six
  peaks in the triangles are 141, 211, 284, 117, 148 and 194 pps, within 7% of those of the figure. With
  the chain silent the three of the static drive are 80, 83 and 95.
- **The gains of ReMoto are those of the source per fibre, at about 0.38 of the size.** So the same holds for
  them: with the chain silent, no scale gives the dynamic and the static drive together. With the scale that
  fits best the rate with the static one alone is 35 to 70 pps below the recordings of the triangles.
- The step does not matter: at 0.025 ms the errors are 45.8, 42.1, 19.3, 18.6, 39.7 and 17.1 pps.
- **What stays wrong with the chain on** is what the paper says of its own model: the start of the triangle
  with the dynamic drive at 70 and 200 pps is too high.
- Reading the figures is good to a pixel: 2.4 pps in Fig. 4, 5.2 in Fig. 3 and 1.2 in Fig. 6. The ramps at
  1.55 L0/s are out, as they were out of the fit of the paper.
- The II (Figs. 3 and 5) says less: with no drive the bag2 and the chain are the same fibre, so the chain
  only doubles the rate. With the gains of the source the II peaks at 96 pps in the slower triangle
  (2 mm/s, 0.045 L0/s) with the static drive at 70 pps, against 101 in the line of the paper, and at 48 with
  the chain silent.

**What it does to the scenarios.** The rate of the spindle, in spikes/s, with the chain silent → on, at seed
1. The first scenario is `legacy-spindle-sinusoidal-stretch` (E1, once `projectfr-muscle-spindle`), which is
published with the drive at 10 and 10 spikes/s; the second is `legacy-spindle-ramp-stretch` (none):

| spindle | dynamic and static drive | Ia | II |
|---|---|---|---|
| tibialis anterior, sinusoid of 0.25 Hz, mean of a cycle | none | 4.7 → 5.9 | 4.3 → 8.7 |
| | 10 spikes/s | 5.4 → 6.9 | 4.7 → 9.2 |
| | 50 spikes/s | 17.2 → 24.3 | 9.3 → 17.9 |
| soleus, ramp of 0.10 L0 in 0.17 s, before it | none | 4.7 → 5.8 | 4.6 → 9.3 |
| | 50 spikes/s | 15.3 → 23.8 | 9.3 → 18.2 |
| the same, peak in the ramp | none | 36.9 → 49.7 | 19.7 → 39.3 |
| | 50 spikes/s | 81.4 → 85.6 | 22.8 → 45.1 |
| the same, plateau | none | 15.7 → 19.5 | 12.6 → 25.2 |
| | 50 spikes/s | 31.0 → 37.8 | 17.3 → 33.9 |

In the loop of the stretch reflex, the median of seeds 1 to 3, silent → on. `legacy-stretch-reflex` (B5) takes
the ankle 5° into dorsiflexion in 100 ms, holds it and brings it back, with no fusimotor drive;
`legacy-ia-feedback` imposes a sinusoid of 5.7° at 1 Hz, with the drive at 32 and 32 spikes/s:

| scenario | measure | no drive | with drive |
|---|---|---|---|
| `legacy-stretch-reflex`, drive at 50 spikes/s | Ia of the soleus before the stretch, spikes/s | 9.6 → 14.1 | 33.8 → 35.1 |
| | Ia, peak in the stretch | 28.4 → 37.3 | 58.2 → 59.7 |
| | Ia in the return | 0.5 → 0.5 | 7.5 → 13.2 |
| | II before the stretch; peak | 4.2 → 8.1; 14.3 → 27.3 | 8.6 → 15.7; 14.8 → 28.1 |
| | soleus motoneurons, spikes/ms before the stretch | 4.0 → 4.6 | 8.8 → 9.0 |
| | the same, 20 to 150 ms after its start | 7.0 → 8.6 | 14.4 → 14.9 |
| `legacy-ia-feedback`, drive at 32 spikes/s | soleus motoneurons, spikes/s of the pool | 4376 → 4969 | 5923 → 6194 |
| | force of the soleus, mean, N | 393 → 485 | 634 → 679 |

In every seed the soleus fires more in the stretch with the chain on, by 23% with no drive and by 4% with it,
and with no drive the Ia still pauses in the return.

- **The II about doubles, always.** The Ia gains 4 to 56% at rest and on the plateau, and 3 to 5% at the peak of a
  stretch with the dynamic drive, where bag1 is the larger part and the occlusion takes 0.156 of the rest.
- **With a constant drive the chain is almost twice the two gains:** 7600 and 6000 with the chain silent
  give rates within 1.3 spikes/s of those of the chain on, from 0.90 to 1.10 L0 with the drives at 0 to
  50 spikes/s, and the same error against the figures (17.1 pps). A scenario should use one or the other.
- **With a drive that changes it is not:** 50 ms after a step of the static drive from 0 to 70 spikes/s, at
  1.0 L0, the II has made 60% of its change with the chain on, and 7% with it silent.

**The choice.** The default of the engine stays with the chain silent, so that the published scenarios do
not change. **Version 2 of the ankle profile has the chain on**, `spindleChain` `"source"`: it is the one
that agrees with the figures of the paper, and it is also what the source says. Its two gains stay at 3800
and 3000 until the reflex gain is calibrated (issue #188), which has to start from the chain on, since the
gain of the loop changes with it.

- **The rates of people do not decide it.** The spindles of relaxed people fire at 9.6 ± 1.0 spikes/s
  (primary, 18 afferents) and 10.5 ± 0.8 (secondary, 15) in Macefield et al. (2003), in the dorsiflexors and
  other muscles of the leg, with neither the length nor the drive measured. With no drive, from 1.00 to
  1.05 L0, the Ia gives 4.5 to 9.9 with the chain silent and 5.4 to 11.7 with it on, and the II 4.5 to 8.3 and
  9.0 to 16.7: the range of the people is within reach of both.
- **Whether the chain was meant to be silent** is not written anywhere in the original program. The ratio of
  the gains suggests not: each is 0.35 to 0.41 of the value per fibre in the source, as if the chain had its
  own.

### 6.2 The mass of the intrafusal fibres, as an option

**What the mass is in the source.** Each intrafusal fibre of Mileusnic et al. (2006) carries a mass
of 0.0002, in their units, and so its tension obeys an equation of second order in time. The paper
says why: the mass is there for the computational stability of the model, it was added after the
parameters were fitted, and by its authors it has no significant influence on the output. The fit
used ramps of 0.11, 0.66 and 1.55 L0/s from 0.95 to 1.08 L0, and the paper leaves the burst at the
start of a stretch out of the model on purpose. With that mass and the stiffness of the sensory
region (10.4649 in bag1) the fibre is an oscillator of 36.4 Hz, and the acceleration of the muscle
reaches the output through the term `M·L̈`.

**The option (issue #154, engine suffix `spm1`).** The setting `spindleMass`, and the field *Mass of
the intrafusal fibers* of the editor, take `"original"` (the default, the equation of the source) or
`"none"`. With `"none"` the tension of each fibre is the solution of the same equation with the mass
at zero, an equation of first order, integrated by an implicit Euler step (an explicit one is unstable
at fast stretches). `SpindleMassTest` checks that the tension solves that equation and that the step
of 0.05 ms is enough, and `SpindleMassOptionTest` that the default does not change a run. The
equation of the source, with the mass made smaller and smaller, converges to it. Every public
scenario keeps the mass.

**What the mass changes, on an imposed stretch with no fusimotor drive:**

| stretch | measure | with the mass | without it |
|---|---|---|---|
| the ramps of the fit, 0.11, 0.66 and 1.55 L0/s, reached in 2 ms | burst, change without the mass | | −2, −34 and −48% |
| the same, reached in 30 ms | burst, change without the mass | | −4, −9 and −14% |
| the same, reached in 2 ms | middle of the ramp, change without the mass | | 0, 0 and −10% |
| `legacy-spindle-ramp-stretch` as published | burst at the start over the middle of the ramp | 1.02 | 0.73 |
| the same | background, middle, end and plateau, spikes/s | 4.5, 31.7, 34.2 and 16.0 | 4.9, 32.0, 36.1 and 16.6 |
| the same | end over plateau; release over plateau | 2.13; 0.16 | 2.17; 0.15 |
| the same | first triangle over the other four | 1.008 | 1.03 |

The first three rows are the equations of the spindle alone, the length of the fibre imposed (step
0.05 ms, gains 7000 and 3800, the burst the highest rate in the first 50 ms); the others are the
engine (seed 1, step 0.05 ms, the windows of section 22). So the mass is not neutral here: on a slow
ramp it changes 2% of the burst, and on the fast ramps of the fit, when they start in 2 ms, a third
to a half of it. How fast the ramps of the source started is not in the paper, and neither is the
size of the change that its authors call not significant. On the release the fibre with the mass
oscillates, and the spindle falls silent in five pieces; without it the silence is one piece. What
this does to the afferents of the cat is in section 22, and to the stretch reflex in section 25.5.

## 22. The spindle with no fusimotor drive against Ia afferents of the cat and the rat
**What is compared (issue #99).** Blum et al. (2017; Zenodo 4963103, CC0, `datasets/blum2017.md`)
recorded Ia afferents of the triceps surae of the cat with the muscle at rest and its length imposed
by a motor at the tendon: ramps held for 1 s and released (`trad_ramp`, 39 trials of 5 afferents;
`accel_ramp`, 170 trials of 10), ramps at 5 to 45 mm/s (`trad_series`, 232 trials of 9) and series
of five triangles (`triangle_series`, 120 trials of 8). Blum et al. (2020; Zenodo 4315453, CC0,
`datasets/blum2020.md`) recorded those of the rat, with the protocols of the history of the stretch:
series of triangles (161 trials of 7 afferents) and pairs of triangles of 3 mm 0, 1, 4 and 10 s apart
(`timetri`, 3 afferents). Neither has group II afferents or fusimotor drive, so what is compared is
the Ia output of the spindle of Mileusnic et al. (2006, section 6) with `gammaDynamic` and
`gammaStatic` at 0, and only its shape: the species, the muscle and its size change the scale.
**ReMoto.** The public scenario E7, `legacy-spindle-ramp-stretch`: the spindle of the soleus, the Hill
muscle, and the ankle angle imposed as a series of points every 5 ms (630 points) so that the
fascicle of the soleus follows the length of the cat. The angle comes from the relation between the
angle and the length of the fascicle of this muscle in ReMoto, measured with a slow ramp of the
angle from −20° to 25° in 10 s with no fusimotor drive: 0.86 L0 at −20°, 1.07 at 0° and 1.30 at 25°,
0.0105 L0 per degree at 0°. The 3.1 mm of the cat are taken as 0.10 L0, from 1.00 L0: that is an
assumption of this comparison, not a measure, and the variants below move it. The scenario reaches
1.001 to 1.101 L0. The 9 Ia→motoneuron synapses of the soleus are off and its motoneurons receive no
command, so none of them fires and the loop is open. After 2 s at rest come a ramp of 3.1 mm in 0.17
s held for 1 s (trial 0 of `aff06_mn0_19`) and, 1 s after its release, five triangles of 3.1 mm,
0.33 s each (trial 0 of `aff04_mn0_10`). The variants, each a run of its own after the same 2 s at
rest, take the ramp to 0.05 and 0.15 L0 or start it at 0.95 L0, take the eight ramps of
`aff04_mn0_58` (trials 0 to 7, 2.07 mm, so 0.067 L0, at 5.4 to 44.7 mm/s), or take the pairs of
triangles of the rat afferent `aff502`, one trial at each interval, with the recorded length
averaged over 10 ms because it is sampled at 10 kHz with noise. Seed 1, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`, on an AMD Ryzen
5 7500X3D with Windows 11 and Java 25.0.5. **How it is measured.** In ReMoto, the rate of the
spindle (`fuso-ia-SOL`), which is continuous; in the data, the rate of one afferent from its spikes:
in the cat the mean of the instantaneous rates (1/interval) of the spikes in the window, and over the
release and the last 100 ms of the plateau the count over the duration; in the rat the count over
the rise. For each measure, the median of each afferent, then the median and the range of the
afferents; `python/examples/spindle_stretch.py people` measures them from the published files, with
the readers of `pyremoto.datasets`. The windows are those of the record of the cat, the same for
both: the background in the 40 ms before the ramp; the middle of the ramp, 40 to 80% of it; the end
of the ramp, its last 20 ms; the plateau, 0.4 to 0.5 s after the ramp; the burst at the start of a
ramp, the highest rate in its first 25 ms; on the release, the longest silence over its duration,
and the mean rate over the release divided by that of the last 100 ms of the plateau.

| measure | cat (median; range of the afferents) | ReMoto |
|---|---|---|
| end of the ramp, spikes/s | 179 (77–226), `trad_ramp` | 33.7 |
| plateau, spikes/s | 77 (62–136) | 16.0 |
| end of the ramp over the plateau | 1.33 (1.22–2.32); `accel_ramp` 1.49 (1.19–2.20) | 2.10 (2.09 to 2.45 in the variants) |
| mean rate over the release, over the end of the plateau | 0.21 (0.05–0.29); `accel_ramp` 0.13 (0.00–0.40) | 0.16 (0.09 to 0.20 in the variants) |
| longest silence over the release | 0.67 (0.46–0.99); `accel_ramp` 0.86 (0.27–1.00) | the spindle below 1 spike/s for 0.27; each Ia fibre silent for 1.00 (median of 113, from 0.53) |
| middle of the ramp against velocity, exponent of v | 0.30 (0.17–0.46), 9 afferents | 0.18 |
| burst at the start over the middle of the ramp | 0.70 (0.26–1.41) at 5 to 8 mm/s; 0.50 (0.13–2.25) above 38 mm/s | 0.67 at 5.4 mm/s to 1.65 at 44.7 mm/s |
| first triangle over the other four, mean rate on the rise | 1.08 (1.05–1.57), 8 afferents; rat 1.54 (1.04–2.01), 7 afferents | 1.005 |
| burst at the start, first triangle over the second | 1.67 (1.23–4.83) | 1.013 |
| pair of triangles, second over first, at 0, 1, 4 and 10 s | rat 0.70, 0.85, 0.95 and 0.98, 3 afferents | 0.994, 0.996, 1.001 and 1.000 |

The series of triangles of the rat are those with three rises or more of the same amplitude (each
within 10% of their median), 161 of 163: a trial of two rises and one of six rises of 0.14 to
0.5 mm are left out. Until issue #142 the ratio was 1.49 (0.95–1.68), from the 52 trials in which
the afferent fired in the first 50 ms of the second rise: that choice took out the trials whose
second rise starts in silence, so it selected on the effect measured, and it kept the trial of six
rises.

**What reproduces.** The shape of a ramp, a plateau and the release: the rate rises on the ramp,
settles on the plateau above the background, and nearly stops on the release, as Mileusnic et al.
validated with a triangle (section 6). The rate over the release, relative to the plateau, is inside
the range of the cats in the ramp of the scenario and in its three variants; the end of the ramp
over the plateau is inside it too, near its top, apart from the run that starts at 0.95 L0 (2.45).
The rate on the plateau grows with the length: 11.3, 16.0 and 19.5 spikes/s after ramps of 0.05,
0.10 and 0.15 L0. In the middle of the ramp the rate grows with the velocity as v^0.18, at the
bottom of the range of the cats, which give 0.30 at the median; the velocity enters the intrafusal
fibres of the model through a term in `|v|^0.3` (section 6). **What does not.**
- **The history of the stretch is absent.** The five triangles give the same rate, 28.0 to 28.2
  spikes/s, where in the cat the first is 1.08 times the others and its burst 1.67 times that of the
  second; and the second triangle of a pair gives the rate of the first at every interval, where in
  the rat it gives 0.70 of it right after the first and recovers over about 10 s. Only the first 50
  ms of the second triangle is lower in ReMoto, 0.79 of the first at 0 s and 0.91 at 1 s, and equal
  from 4 s on. It is there in both species, so it is not one of the points below that depend on the
  species; how large it is in the human soleus is not in these data. Why the spindle lacks it is a
  hypothesis, not tested: the state of the intrafusal fibres of Mileusnic et al. is their tension
  and its rate of change (and, with fusimotor drive, the activation of the drive), with no
  cross-bridges for a stretch to leave attached, while Blum et al. attribute the burst and the
  history to the cross-bridges of the intrafusal fibres.
- **The burst at the start of the ramp grows with the velocity** in ReMoto, as v^0.62 in spikes/s,
  and over the middle of the ramp from 0.67 to 1.65; in the cat it does not grow (0.70 against
  0.50). **Most of that growth is the mass of the intrafusal fibres** (issue #154, section 6.2). The
  eight ramps, drawn as trapezoids of the velocity with the peak and the duration of the record and
  passed through the passive Hill muscle of the scenario and the spindle, outside the engine:

  | the velocity starts in | fibre | burst over the middle, 5.4 to 44.7 mm/s | burst, exponent of v | middle, exponent of v |
  |---|---|---|---|---|
  | 2 ms | with the mass | 0.75 to 1.97 | 0.54 | 0.11 |
  | 2 ms | without it | 0.69 to 0.97 | 0.34 | 0.18 |
  | 5 ms | with the mass | 0.73 to 1.97 | 0.56 | 0.11 |
  | 5 ms | without it | 0.66 to 0.96 | 0.35 | 0.18 |
  | 10 ms | with the mass | 0.67 to 1.90 | 0.59 | 0.11 |
  | 10 ms | without it | 0.61 to 0.92 | 0.37 | 0.19 |

  Without the mass the burst over the middle is inside the range of the cats at both ends (0.26 to
  1.41 at 5 to 8 mm/s, 0.13 to 2.25 above 38 mm/s), and the middle of the ramp keeps its exponent
  inside theirs (0.17 to 0.46). What remains grows by 1.4 from the slowest ramp to the fastest,
  where the median of the cats falls. The trapezoids are not the record, which starts each ramp with
  its own acceleration: with the mass they give 0.67 to 1.90 at best, against the 0.67 to 1.65 of the
  runs. The data of the cat were not at hand to repeat the runs themselves with the option.
- **At the end of the fast ramps the rate falls with the length.** In the record the length is
  already slowing down in the last 20 ms of the ramp: its velocity there is 0.79 of that of the
  middle at 5.4 mm/s and 0.08 at 44.7 mm/s. The spindle follows it: its rate there falls from 25.2
  spikes/s at 5.4 mm/s to 13.6 at 44.7 mm/s; the afferents of the cat do not. In the ramp of the
  scenario, at 21.9 mm/s, that end is 2.10 times the plateau, inside the range of the cats. **What
  depends on the species, and does not carry over to the human soleus.**
- **The rates.** In the cat they are three to five times those of ReMoto: 179 against 34 spikes/s at
  the end of the ramp, 77 against 16 on the plateau, 100 against 32 in the middle of the ramp. The
  gains of the spindle were set for the mean rates of people (section 6), so only the ratios are
  compared.
- **The scale of the length.** That 3.1 mm of the cat are 0.10 L0 of the soleus is the assumption
  above. From 0.95 L0 the background is 0 instead of 4.5 spikes/s and the end of the ramp is 2.45
  times the plateau; at 0.05 L0 the silence on the release grows from 0.27 to 0.54; the triangles
  and the history do not change.
- **The background at rest** (cat 0 (0–36) spikes/s in `trad_ramp`, 13 (0–43) in `accel_ramp`)
  depends on where the stretch starts, which the conversion fixes.
- **The rat**, its triceps surae too but of another size, triangles of up to 3 mm at up to 15 mm/s
  and pairs of 3 mm at 4 to 19 mm/s (4 to 12 until issue #142), enters only by its ratios. **The
  series of points.** Every 5 ms against every 1 ms, the rate of the spindle over the five triangles
  differs by at most 0.76 spikes/s (0.13 on average); every 10 ms, 2.0 (0.30). The scenario has a
  point every 5 ms, the angles rounded to 0.0001°, which changes none of the measures above by
  0.001.
  **Not compared.** In the rat, the protocol `amptri` (a triangle of 0 to 1 mm before a test
  triangle of 3 mm): in two of the three afferents the test triangle comes at two velocities, and no
  measure here separates them. The afferents of the rats treated with oxaliplatin and those with the
  axon stimulated, and the fits of the model of Blum et al. (`model_data.zip`, not downloaded).

## 25. Intrinsic stiffness and reflex gain against perturbations of the position of the ankle, and the M1 and M2 reflexes

**The K and the G of this section carry an error of the identification, larger with a larger mean torque:
section 25.6 measures both sides again and says what changes.**

**Correction, 2026-12-24 (issue #188): the torque at rest.** The torques "from rest" of sections 25 to 25.6
take −2.789 N·m as the torque at rest. It was the mean from 1 to 3 s of a run with the ankle still at 0° and
no command, and that window holds what is left of a burst of the reflex at the start of the run. From 2 s on
the torque is **−2.470 N·m**, the same from 2 to 4 s and from 4 to 6 s, in E8 and in E18. So those torques are
0.32 N·m less negative than they should be: E8 is at −4.62 N·m from rest and not at −4.30, and E18 at −4.57
and −4.30 (seeds 1 and 2) and not at −4.25 and −3.98. No K, G, B, M1 or latency changes, and neither does the
correction of section 25.6, which uses the whole torque.

Two things that depend on the rest do change. With no command and the perturbation on, the torque is +0.05 N·m
from rest and not +0.37. The part of the command of section 25.2 becomes 0.47, 0.52, 0.80, 0.34, 0.42 and 0.45,
in place of 0.44, 0.48, 0.78, 0.30, 0.38 and 0.43 (the rows of its table, without the first and that of the
synapses off), and what that section concludes stands. The torques of the still ankle at 47 to 70 spikes/s were
means of the same 1 to 3 s, and were not measured again.

**What is compared (issue #102).** Two studies of the group of van 't Veld, on the same device: the
subject seated, the knee at 150°, the right foot on a plate that a motor turns about the ankle. In
van 't Veld et al. (2021a; 4TU.ResearchData, collection 5281478, CC BY 4.0,
`datasets/vantveld2021a.md`) 10 adults held a mean torque of 0 or −5 N·m (plantar flexion, from the
torque at rest) for periods of 60 s, 100 periods at each, while the device moved the ankle with a
pulse-step perturbation of 2° (0.035 rad; steps and short pulses at random, with edges of 40 ms). An
online parallel cascade (Ludvig and Kearney, 2007) estimated the intrinsic stiffness K, with the
damping B and the inertia I, from a regression of the torque on the position, the velocity and the
acceleration, and the reflex gain G, the sum of the impulse response from the half-wave rectified
velocity to the rest of the torque at lags of 44 to 400 ms. The subjects saw K or G on a screen and
were free to change it, co-contracting or not, so a period is not a relaxed state. In van 't Veld et
al. (2021b; 4TU 15281625, CC BY 4.0, `datasets/vantveld2021b.md`) 10 adults held −3 N·m (the mean of
a trial is −3.29 to −4.00 N·m, median −3.63, over the 120 trials) while the device applied
ramp-and-hold perturbations into dorsiflexion, 49 per trial and 12 trials per subject, crossing a
maximal acceleration of 140 or 175 rad/s², a maximal velocity of 2 to 3 rad/s and a duration of 30
to 75 ms; the surface EMG of the soleus and the gastrocnemii shows the M1 and M2 stretch reflexes.
Of both datasets, only the position of the public scenario below is in this repository.

**ReMoto.** The public scenario E8, `legacy-ankle-perturbations`: `legacy-ankle-impedance`
(configuration 24; the soleus, the two gastrocnemii and the tibialis anterior as Hill muscles, the
angle imposed) with the Ia afferents of the four muscles on (400, 160, 160 and 280; off in that
scenario) and no fusimotor drive (`gammaDynamic` and `gammaStatic` 0, as there), the CM_ext tract at
a constant 53 spikes/s, and the ankle angle following, after 2 s at rest, 20 s of the position
measured in subject 6 (`Trial4C1R1`, the last 20 s of its second period, at −4.8 N·m, with K on the
screen), a point every 2 ms (10,001 points). Its mean torque is −4.30 N·m from the torque at rest,
which in ReMoto is the passive torque at 0° with no command and no perturbation, −2.789 N·m: the
device too takes the torque at rest at the start of a trial as its zero. The variants are runs of 22
s with a point every 1 ms: the same scenario (−4.29 N·m); no command (rest, +0.37 N·m); the 30
Ia→motoneuron conductances of the four muscles off, with the command at 53 spikes/s; and
`gammaDynamic` 50 and `gammaStatic` 48, the values of the position task, with no command, where the
reflex alone takes the torque to −5.05 N·m. For the reflexes, the 49 ramps of a trial of subject 1
of 2021b (`Trial4C1R2`), the measured position every 1 ms, each from 0.8 s before its start to 1.1 s
after (the ramp, the 0.45 s held and the return), one after the other after 2 s at rest, 95.3 s in
all, imposed on the same scenario with CM_ext at 61 spikes/s; with the ankle still, 47, 56, 59 and
70 spikes/s give −0.62, −2.15, −3.11 and −6.98 N·m from rest, and before the ramps (50 to 150 ms
before each) the run is at −2.99 N·m. Seed 1, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`, on an AMD Ryzen
5 7500X3D with Windows 11 and Java 25.0.5.

**How it is measured.** K and G: the same identification on the people and on ReMoto, a port to
Python of the online algorithm in the code of the group (`Code.zip`, MIT; read as text, not run),
now `pyremoto.parallel_cascade` (issue #147).
From the signals stored in a trial of subject 6 the port gives the online estimates stored with them
to 0.9% (K) and 1.8% (G) at the end of each of its five periods. It is used here in its batch form,
with the same filters and lags and the means taken over the window instead of through the filters of
0.033 Hz; over the 60 s of a period that form gives a median of 1.02 and 1.03 times the K of the
device, at 0 and −5 N·m, and 0.98 and 1.12 times its G. In ReMoto the window is the last 18 s of the
20 of perturbation, the first 2 s left to the filters, from the torque, the angle and its derivative
at 2048 Hz (the imposed angle comes with no velocity); in the people, the same 18 s at the end of
each period. For each subject, the median and the lowest of its 10 periods at each torque; then the
median and the range of the 10 subjects. In the article's values (`Code/Processed`, the mean of the
online estimates over each period of 60 s) K is 50.3 (29.2–79.9) and 87.2 (61.8–98.2) N·m/rad and G
6.49 (3.66–17.16) and 7.94 (5.28–18.4) N·m·s/rad, at 0 and −5 N·m. The M1 and M2: the EMG of each
perturbation from 100 ms before its start to 200 ms after, the start being the rise of the digital
channel in the people and the start of the ramp of the reference in ReMoto, both on the reference of
the device; detrended, high-passed at 5 Hz (Butterworth of order 2, causal) and rectified; in ReMoto
`emg-bruto-SOL`, `-MG` and `-LG`, filtered at the step of the run and averaged over bins of 1/2048
s. Each segment is divided by the background of the subject (or of the run), the mean of the 40 ms
before the start over all its perturbations. The onset of M1 is the first instant after 30 ms at
which the mean of the soleus of the subject stays above twice the background for 3 ms, and it serves
the gastrocnemii of the same subject; M1 is the mean over the 20 ms from it, M2 over 20 to 45 ms
after it, both minus 1. These windows are not those of the article, which was not read (its pages
refused automated access): they are fixed by that rule on the EMG itself. For each subject, the mean
of each of the 49 conditions, and a linear regression of it on the acceleration (175 against 140
rad/s²), the velocity (per rad/s) and the duration (per 10 ms), each coefficient over the mean of
the subject; in ReMoto, with one ramp per condition, the same regression with its standard error
from the residuals.

| measure | people, the same identification: median of the subjects (range); the lowest period of each subject | ReMoto |
|---|---|---|
| K at 0 N·m, N·m/rad | 51.6 (31.9–79.9); lowest 20.1–55.6 | 18.1 at rest; 18.3 with the Ia→motoneuron conductances off and CM_ext at 53 spikes/s (+0.23 N·m) |
| G at 0 N·m, N·m·s/rad | 6.11 (3.81–16.67); lowest 0.47–11.00 | 1.87 at rest; 1.87 with the Ia→motoneuron conductances off |
| K at −5 N·m, N·m/rad | 90.9 (75.9–105.2); lowest 45.7–90.3 | 37.1 at −4.30 N·m (36.8 to 54.7 over seeds 1 to 3 and four spacings of the points, section 25.3); 36.1 at −5.05 N·m with the fusimotor drive and no command |
| G at −5 N·m, N·m·s/rad | 10.94 (8.15–19.60); lowest 2.36–15.21 | 25.5 (22.4 to 26.3 over the same 12 runs); 39.4 with the fusimotor drive and no command |
| B, N·m·s/rad (median of the periods) | 0.77 at 0 N·m, 0.93 at −5 | 0.40 at rest, 0.87 at −4.30 N·m |
| I, kg·m² (median of the periods) | 0.020 and 0.019 | −0.001 and −0.003 |

| measure, soleus | people: median (range of the 10) | ReMoto |
|---|---|---|
| onset of M1, ms | 45.7 (36.1–47.9) | 49.8 |
| peak of M1, ms | 50.0 (41.0–55.2) | 62.5 |
| M1 over the background, minus 1 | 6.5 (3.3–24.7) | 32.8 |
| M2 over the background, minus 1 | 3.0 (1.3–6.2) | 1.0 |
| M1 against the acceleration, per 175 against 140 rad/s² | 0.17 (−0.01–0.35), positive in 9 | 0.01 ± 0.05 |
| M1 against the velocity, per rad/s | 0.09 (−0.05–0.34), positive in 9 | 0.57 ± 0.06 |
| M1 against the duration, per 10 ms | −0.00 (−0.04–0.03), positive in 3 | −0.00 ± 0.02 |
| M2 against the acceleration | −0.07 (−0.21–0.06), positive in 4 | 0.17 ± 0.12 |
| M2 against the velocity | 0.36 (0.12–0.78), positive in 10 | 0.64 ± 0.15 |
| M2 against the duration | 0.26 (−0.01–0.55), positive in 9 | 0.26 ± 0.05 |

**What reproduces.** In ReMoto the identification separates the two paths cleanly. With the 30
Ia→motoneuron conductances off, G falls to its value at rest, 1.87 N·m·s/rad, and K stays at that of
rest (18.3 against 18.1): with no reflex the method gives a floor of 1.87, the same with the
motoneurons silent, which comes from the muscle and is 7% of G at −4.30 N·m. K, B and G all grow
with the torque, as in the people. M2 grows with the velocity and the duration of the ramp, as in
the people: with one trial by as much (0.64 ± 0.15 and 0.26 ± 0.05 per unit, against 0.36
(0.12–0.78) and 0.26 (−0.01–0.55)), with twelve (section 25.3) by more with the velocity (0.89 ±
0.07, above every subject) and as much with the duration (0.31 ± 0.02). M1 does not grow with the
duration, in either.

**What does not.**
- **The intrinsic stiffness is less than half that of the people:** 37.1 N·m/rad at −4.30 N·m,
  against 90.9 (75.9–105.2) at −5 N·m, and below the lowest period of every subject (45.7–90.3); at
  rest, 18.1, against a lowest period of 20.1–55.6 at 0 N·m. The people at 0 N·m are not at rest,
  since they were changing K or G on purpose, so the rest of ReMoto is compared with the lowest of
  their periods, and it is still below each subject. That it comes from the Hill muscle, whose
  stiffness is that of its force–length relation and its tendon, with no short-range stiffness of
  the cross-bridges, was a hypothesis; section 25.1 tests it. The damping is near that of the people (0.87
  against 0.93 at −5 N·m); the inertia, about 0.02 kg·m² in the people (the foot and the plate), is
  absent in ReMoto, whose torque is that of the muscles alone with the angle imposed, and the fit
  gives −0.001 to −0.003.
- **The reflex gain is 2.3 times that of the people:** 25.5 N·m·s/rad, against 10.94 (8.15–19.60) at
  −5 N·m, above every subject; with the fusimotor drive of the position task and no command, 39.4 at
  −5.05 N·m. At rest ReMoto has no reflex to give: its motoneurons are silent (4 spikes/s in the
  whole soleus), where the people at 0 N·m give 6.11 (3.81–16.67). The command at 53 spikes/s alone
  barely recruits the soleus (with the Ia→motoneuron conductances off, 115 spikes/s in the pool and
  +0.23 N·m, against 1,208 and −4.30 N·m with them), so the torque of the scenario is carried by the
  Ia afference that the perturbation adds: its activation is itself reflex. That this, rather than
  the strength of the Ia→motoneuron synapses, makes G large was a hypothesis. Section 25.2 tests it,
  and it does not hold: at the same torque, G follows the strength of the synapses. It follows the
  mass of the spindle as well: without it, at −5 N·m, G is 11.4 to 12.1 (section 25.5).
- **The M1 of the soleus is late, large, and grows with the velocity instead of the acceleration.**
  It starts at 49.8 ms and peaks at 62.5, against 45.7 (36.1–47.9) and 50.0 (41.0–55.2), and it
  rises 32.8 times the background above it, against 6.5 (3.3–24.7), above every subject. In the
  people it grows with the acceleration of the ramp (0.17 from 140 to 175 rad/s², positive in 9 of
  10) and less with the velocity (0.09 per rad/s); in ReMoto not with the acceleration (0.01 ± 0.05)
  and by 0.57 ± 0.06 with the velocity, above every subject (over twelve trials, section 25.3, 0.06 ±
  0.02 and 0.59 ± 0.02). Section 25.2 follows the ramps through
  every stage of the loop. Over the first 10 ms of M1, ReMoto grows with the acceleration as the
  people do, and far more than they do with the velocity. Over 20 ms the velocity hides the
  acceleration, because the M1 of ReMoto lasts as long as the velocity of the fibre rises. The
  gastrocnemii do the same: M1 rises 18.8 and 14.6 times the background above it in the
  medial and the lateral, against 4.4 (1.3–10.6) and 3.7 (2.4–17.0), and 0.45 ± 0.07 and 0.80 ± 0.15
  per rad/s, against 0.16 (0.00–0.57) and 0.13 (−0.02–0.47). The abstract of the article reports
  that M1 depends on the acceleration alone and M2 on all three; with the windows here, M1 depends
  on the acceleration and less on the velocity, and M2 on the velocity and the duration but not the
  acceleration.
- **M2 is small:** it rises 1.0 times the background above it, against 3.0 (1.3–6.2). The group II
  afferents are off in this scenario and ReMoto has no loop through the cortex; both are proposed
  for the M2 of people. Section 25.4 turns the group II afferents on: they give M2 its latency and
  more than its size, but not its dependence on the velocity in the soleus, so they do not close the
  gap by themselves. Its dependence on the acceleration, 0.17 ± 0.12 against −0.07 (−0.21–0.06), was
  not resolved by one ramp per condition; twelve trials resolve it (section 25.3): 0.19 ± 0.05,
  above every subject, and in the gastrocnemii negative, below every subject.

**What depends on the condition.**
- **The series of points and the seed.** K does not depend on the spacing of the points from 0.5 to
  4 ms: the 41.0 with a point every 1 ms and the 37.1 every 2 (seed 1) are inside its variation from
  seed to seed, 5.3 N·m/rad (one standard deviation). G and the torque fall at 4 ms. E8 keeps a point
  every 2 ms (section 25.3).
- **The torque.** ReMoto is at −4.30 N·m from rest, the people at −4.91 (−5.47 to −4.18) N·m in the
  windows compared. For the reflexes ReMoto is at −2.99 N·m before the ramps, the people at −3.29 to
  −4.00 N·m in their trials.
- **One period and one trial.** ReMoto follows the perturbation of one period of subject 6 and the
  ramps of one trial of subject 1 (of its twelve trials in section 25.3); the people are measured on
  their own perturbations, of the same design.
- **The length of the windows.** 18 s here, 60 s in the article. In the people, the last 18 s give a
  median of 1.01 and 1.07 times the K of the 60 s, at 0 and −5 N·m, and 0.95 and 1.21 times its G,
  the 5th and 95th percentiles of the ratio for G being 0.63 and 1.36 at 0 N·m and 0.81 and 1.67 at
  −5: the people change K and G within a period.
- **The windows of M1 and M2** are those of the rule above, the same for both; those of the article
  may differ.

**Not compared.** The quiet stance of Takahashi et al. (2024, `datasets/takahashi2024.md`), which
the issue proposed only for comparison: its files hold variables derived from the recordings and
declare no licence. The shape of the impulse response of the reflex: in ReMoto it alternates in sign
from one lag to the next, and only its sum, G, is stable. The intrinsic and reflex torques over
time. The tibialis anterior. The EMG of 2021a, left out here, is compared in section 25.3.

### 25.1 The short-range stiffness of the cross-bridges

**The K and the G of this section carry an error of the identification, larger with a larger mean torque:
section 25.6 measures both sides again and says what changes.**

**The hypothesis, tested (issue #144).** That the intrinsic stiffness of ReMoto is below that of the
people because its Hill muscle has no short-range stiffness of the cross-bridges was, above, a
hypothesis. Two measures on the Hill muscle as it is confirm it. They were made with engine `srs1`
and the option off, whose outputs are those of the engine before it: the run of E8 with a point
every 1 ms gives the same 198 outputs, bit for bit, and the same K of 41.0 N·m/rad.

- **The stiffness of each element.** From the mean state of each muscle over the window of the
  identification (4 to 22 s): the stiffness of the force–length relation and of the parallel
  element, times cos² α, in series with that of the tendon, times the square of the moment arm, the
  four muscles summed. At rest this gives 17.1 N·m/rad (the parallel elements 21.5, the tendons
  86.2), against the 18.1 identified. At −4.29 N·m it gives 12.6 (the force–length relations −2.8,
  the soleus being on the descending limb at 1.037 optimal lengths; the parallel elements 17.0; the
  tendons 211.6), against the 41.0 identified. At rest the stiffness identified is that of the
  parallel elements and the tendons; under a command the static elements give less than a third of
  it, and the tendons alone would allow five times as much.
- **A small fast stretch with no reflex.** `legacy-ankle-impedance` (the Ia afferents off, as
  there), CM_ext at a constant 70 spikes/s (−6.04 N·m, −3.25 from rest), the ankle at 0° and, from
  2 s, a stretch of 2° into dorsiflexion in 40 ms and its return, a stretch of 2° in 1 s and its
  return, a stretch of 0.5° in 10 ms and its return, each held 2.46 s (19 s in all), minus a run with
  the ankle still and the same seed. The change of torque over the change of angle, resisting, at
  the end of the ramp, 100 ms, 500 ms and 1 s after it, and at the end of the hold:

| stretch | end of the ramp | 100 ms | 500 ms | 1 s | end of the hold |
|---|---|---|---|---|---|
| 2° in 40 ms | 82.1 | 13.8 | 13.2 | 13.0 | 12.8 |
| 2° in 1 s | 16.4 | 13.0 | 13.2 | 13.6 | 12.9 |
| 0.5° in 10 ms | 158.2 | 13.6 | 12.6 | 12.3 | 12.0 |

In N·m/rad; the returns give 12.1 to 13.2 from 100 ms on. The response follows the velocity of the
stretch, not its size: within 100 ms it is that of the static elements, which add up to 13.5 N·m/rad
in the state of this run (the tendons 190). Nothing keeps a force in proportion to a small stretch
beyond the force–length relation, the parallel element and the tendon. That the rest of the 41.0 of
E8 comes from the force–velocity relation in series with the tendon agrees with this and was not
tested further.

**The option.** Since engine `srs1` the scenario settings `hillShortRangeStiffness` give each Hill
muscle a short-range stiffness, off by default: "nucleus" → [γ, critical stretch, time constant in
ms]. The force is Eq. 3 of De Groote, Allen and Ting (2017): a force in parallel with the active
element, γ·F_max·(a_S·f_L,S + a_F·f_L,F)·Δl̃, the active force at the length of the fiber with no
force–velocity times the stretch of the fiber over the optimal length; none for a negative stretch,
and γ·δ times the active force past the critical stretch δ. Their γ = 280 and δ = 0.0057 come from
the ramp stretches of Getz, Cooke and Lehman (1998), 0.208 per nm per half-sarcomere and 7.7 nm, with
a sarcomere of 2.7 µm. The source simulates the initial response to a perturbation, compared at 50
and 100 ms, and does not say from which length the stretch is counted, nor how the stiffness decays.
Here the reference length starts at the length of the fiber and follows it with the time constant
τ; it never goes above the fiber (in shortening the compressed cross-bridges give no force and
others attach at the new length) and never more than δ below it (the cross-bridges stretched past it
let go and others attach). These rules and τ have no source; τ is reported here at 30, 100 and 300
ms. A first version that kept the force in shortening, down to taking all the active force, stalled
the contraction: the soleus at 5% of activation took more than 1 s to reach the force it reaches in
100 ms without it, its own shortening compressing the cross-bridges. The source has no force in
shortening, and neither has the option.

What the form brings with it:
- **It adds to the force–velocity relation.** The eccentric branch of the Hill muscle already raises
  the force in lengthening. In a stretch of the fiber faster than δ·l_opt/τ (2.8 mm/s in the soleus
  at τ = 100 ms) the stretch stays at δ, and the force at 1.6 times the active force on top of it.
- **It is never negative.** A perturbation adds a mean force, so the mean torque of a run moves with
  no change of the command.
- **It needs an active force.** At rest it gives nothing, where the people too are stiffer than
  ReMoto.

`HillShortRangeStiffnessTest` checks the force at each step against Eq. 3 and pins the soleus of
configuration 24 with its tendon at 5% of activation (the fiber at 1.035 optimal lengths, an active
force of 171 N): the tendon force held 100 ms after a stretch of the musculotendon of 0.1 mm in 5 ms
rises by 17.3 N/mm without the option, 98.9 with γ = 280 and a reference that does not relax, and 88.6
with τ = 100 ms. Without the option the force is still relaxing at 100 ms: 500 ms after the stretch the rise is 4.3 N/mm,
the static value. Before the engine `hfv1` it relaxed about twice as fast, and the three numbers were 5.6, 98.9 and 87.6
(section 7, issue #240). `HillShortRangeStiffnessOptionTest` checks that the key reaches its muscle and stays
in the settings, and that γ = 0 gives E8 bit for bit. Without the key the 59 public scenarios of the
time printed the 40 ms hashes they had.

**The small stretch with the option.** The runs above, γ = 280 and δ = 0.0057 in the four muscles
(the still runs at −6.15, −6.26 and −6.35 N·m with τ = 30, 100 and 300 ms):

| stretch | τ, ms | end of the ramp | 100 ms | 500 ms | 1 s | end of the hold |
|---|---|---|---|---|---|---|
| 2° in 40 ms | 30 | 166.7 | 83.3 | 17.0 | 12.9 | 12.7 |
| 2° in 40 ms | 100 | 177.0 | 133.4 | 61.1 | 29.7 | 12.7 |
| 2° in 40 ms | 300 | 181.6 | 158.4 | 119.6 | 83.6 | 37.4 |
| 2° in 1 s | 30 | 32.0 | 20.8 | 13.6 | 13.1 | 12.9 |
| 2° in 1 s | 100 | 75.3 | 60.5 | 34.9 | 20.8 | 12.9 |
| 2° in 1 s | 300 | 124.7 | 116.6 | 89.7 | 63.5 | 48.1 |
| 0.5° in 10 ms | 30 | 164.2 | 90.5 | 20.4 | 12.0 | 12.0 |
| 0.5° in 10 ms | 100 | 164.7 | 125.0 | 65.8 | 17.3 | 11.8 |
| 0.5° in 10 ms | 300 | 168.1 | 145.2 | 113.4 | 74.2 | 19.9 |

The stiffness 100 ms after a fast stretch is 6 to 12 times that without the option; with no
relaxation the elements would give 153.2 N·m/rad in this state, the tendons limiting it. It decays
more slowly than τ, since the fiber moves as the force falls, the tendon being in series. The return
of 2° in 40 ms gives 71.5 at the end of the ramp with τ = 100 ms, against 71.2 without: there is no
force in shortening. With τ = 300 ms the force has not decayed in the 2.46 s of the hold, and the
returns that follow carry what is left of it.

**E8 with the option.** The same identification on the same runs, γ = 280 and δ = 0.0057 in the four
muscles:

| run | τ, ms | K, N·m/rad | G, N·m·s/rad | B, N·m·s/rad | torque from rest, N·m | soleus, spikes/s |
|---|---|---|---|---|---|---|
| E8, a point every 1 ms, CM_ext 53 spikes/s | without | 41.0 | 25.6 | 0.82 | −4.29 | 1,204 |
| the same | 30 | 49.7 | 4.56 | 0.64 | −1.94 | 903 |
| the same | 100 | 63.5 | 6.24 | 0.59 | −2.13 | 833 |
| the same | 300 | 69.9 | 8.68 | 0.59 | −2.53 | 787 |
| the same with CM_ext at 59 spikes/s | 30 | 74.8 | 3.92 | 0.84 | −3.51 | 1,389 |
| CM_ext 62 spikes/s | 30 | 93.3 | 3.52 | 0.94 | −4.48 | 1,679 |
| CM_ext 57 spikes/s | 100 | 95.3 | 5.65 | 0.61 | −3.20 | 1,140 |
| CM_ext 61 spikes/s | 100 | 121.1 | 5.93 | 0.68 | −4.53 | 1,509 |
| CM_ext 56 spikes/s | 300 | 87.4 | 7.33 | 0.55 | −2.96 | 969 |
| CM_ext 59 spikes/s | 300 | 110.9 | 7.53 | 0.49 | −3.69 | 1,188 |
| CM_ext 62 spikes/s | 300 | 146.2 | 8.58 | 0.49 | −4.90 | 1,480 |
| `legacy-ankle-perturbations` as published | without | 37.1 | 25.5 | 0.87 | −4.30 | 1,208 |
| the same | 100 | 64.0 | 6.15 | 0.60 | −2.12 | 833 |
| rest, no command | 100 | 18.0 | 1.86 | 0.40 | +0.37 | 1 |
| the Ia→motoneuron conductances off, CM_ext 53 spikes/s | 100 | 20.4 | 1.79 | 0.44 | +0.19 | 109 |
| `gammaDynamic` 50 and `gammaStatic` 48, no command | 100 | 33.9 | 24.0 | 0.82 | −4.29 | 644 |

Without the option, at rest, with the conductances off and with the fusimotor drive, section 25
gives 18.1, 18.3 and 36.1 N·m/rad, and 1.87, 1.87 and 39.4 N·m·s/rad, at +0.37, +0.23 and −5.05
N·m.

The rates of the command were found by runs of 4 s and then by the runs of 22 s themselves.

**What the option changes.**
- **K reaches that of the people, by an amount that depends on τ.** At the torque of E8, −4.29 N·m,
  linear between the two runs on either side, K is 89.7, 116.5 and 128.4 N·m/rad with τ = 30, 100
  and 300 ms, against 41.0 without the option and 90.9 (75.9–105.2) in the people at −5 N·m: in
  their range with 30 ms, above it with 100 and 300 (146.2 at −4.90 N·m with 300). The stiffness that
  was missing has the size of the short-range stiffness of the source. That ReMoto with the option
  reproduces the people is not shown: τ has no source, and choosing it to match them would be a fit.
- **The reflex gain falls below that of the people.** At −4.29 N·m G is 3.60, 5.88 and 8.05
  N·m·s/rad, against 25.6 without the option and 10.94 (8.15–19.60) in the people: below every
  subject. With a stiffer fiber the tendon takes more of the imposed stretch of the musculotendon and
  the fiber, where the spindles are, less; that this is why G falls is a hypothesis, not tested. B is
  0.92, 0.67 and 0.49 N·m·s/rad, against 0.82 without the option and 0.93 in the people.
- **The torque of a command falls.** At the same 53 spikes/s the option takes the torque from −4.29
  to −1.94, −2.13 and −2.53 N·m, with fewer spikes in the soleus: the activation of the scenario is
  carried by the reflex (above), which falls with G. To reach −4.29 N·m the command rises to between
  56 and 62 spikes/s.
- **At rest it changes nothing:** 18.0 N·m/rad against 18.1, G 1.86 against 1.87. With no active
  force there is no short-range stiffness, where the people at 0 N·m give 51.6 (31.9–79.9) and the
  lowest period of each subject 20.1–55.6. With the Ia→motoneuron conductances off the soleus barely
  contracts and K moves from 18.3 to 20.4. With the fusimotor drive and no command, where the reflex
  alone makes the torque, K is 33.9 at −4.29 N·m, against 36.1 at −5.05 without the option: there
  the option does not raise K, and why was not tested.
- **The series of points matters less.** The public scenario, a point every 2 ms, gives 64.0 N·m/rad
  with τ = 100 ms at 53 spikes/s, against 63.5 with a point every 1 ms; without the option, 37.1
  against 41.0, a difference inside the variation of K between seeds (section 25.3).

All with seed 1 and step 0.05 ms, on one period of subject 6, with the same identification as above.
The option is off in every public scenario: whether to turn it on in E8, and with which τ, is the
decision of the authors.

No default of the model was changed.

### 25.2 The reflex gain and the M1, stage by stage

**The K and the G of this section carry an error of the identification, larger with a larger mean torque:
section 25.6 measures both sides again and says what changes.**

**The hypothesis of the gain, tested (issue #145).** The section above leaves a hypothesis open: G is
large because the activation of E8 is itself reflex, rather than because of the strength of the
Ia→motoneuron synapses. Issue #145 proposed to have the command carry the torque with the synapses
off, and to measure G with them on, at the same torque. That cannot be done:

- with the synapses off, 72 spikes/s give the torque that 53 give with them, −7.36 against −7.40 N·m
  over 1 to 4 s of a run of 4 s;
- with them on, the same 72 spikes/s give −13.34 N·m.

So G was measured at the torque of E8 instead, with the command found for each run, along two paths
that change how much of the torque the command carries:

- **a.** the GMAX of the `AF Ia-MN *` rows of the four muscles times 0.55, 0.5 and 0.25, or the rows
  off, with the perturbation as published;
- **b.** the perturbation times 0.5 and 0.25 about its mean, with the synapses as published.

**How the part of the command is measured.** Take the torque of the same command and perturbation
with the rows off, over the torque with them, both from rest (−2.79 N·m), in runs of 4 s. The runs
of G are those of the section above, with a point every 1 ms. Where two values are given, they are
seeds 1 and 2.

| Ia→motoneuron | perturbation | CM_ext, spikes/s | part of the command | torque from rest, N·m | K, N·m/rad | G, N·m·s/rad |
|---|---|---|---|---|---|---|
| 1 | 1 | 53 | 0 | −4.29, −4.25 | 41.0, 36.8 | 25.6, 26.2 |
| 0.55 | 1 | 66.1 | 0.44 | −4.59 | 33.1 | 12.1 |
| 0.5 | 1 | 66.6 | 0.48 | −4.42, −4.07 | 37.5, 38.0 | 10.1, 9.1 |
| 0.25 | 1 | 70.5 | 0.78 | −4.42 | 35.1 | 4.85 |
| off | 1 | 72 | 1 | −4.30 | 29.5 | 3.46 |
| 1 | 0.5 | 63.4 | 0.30 | −4.08, −3.96 | 60.6, 50.9 | 14.7, 17.3 |
| 1 | 0.25 | 64.8 | 0.38 | −4.01, −3.65 | 95.1, 98.0 | 22.8, 20.3 |
| 1 | 1 | 72 | 0.43 | −10.05 | 58.5 | 24.1 |

In the first row, 53 spikes/s with the rows off give +0.23 N·m from rest (the section above).

- **The hypothesis does not hold: G follows the strength of the synapses more than the part of the
  command.**
  - With the synapses at 0.55 of their strength and 0.44 of the torque from the command, G is 12.1.
  - At half strength and 0.48 of the torque from the command, G is 9.6 (10.1 and 9.1).
  - Both are in the range of the people, 10.94 (8.15–19.60) at −5 N·m.
  - With the synapses as published and 0.30 to 0.43 of the torque from the command, G is 16.0 to
    24.1. That holds for the smaller perturbations, and for 72 spikes/s at −10.05 N·m.
- **G falls faster than the strength of the synapses.** Above the 3.46 of the run with the rows off,
  G keeps 27% of itself at half strength (two seeds) and 6% at a quarter (one seed).
- **The size of the perturbation changes G by itself.**
  - Half the perturbation takes G to 16.0, which is about what path a gives at the same part of
    the command.
  - A quarter takes it back to 21.5.
  - K is 55.7 and 96.6 at half and a quarter, against 38.9 as published (means of the two seeds).
  - The identification is linear and the model is not, so path b does not isolate the part of the
    command. Why K rises as the perturbation shrinks, with no short-range stiffness, was not tested.
- **The factor 0.55 is that of section 14.2.** It is the factor at which the H reflex of section 14.2
  comes before the M wave at every width, and the clone `h-reflex-m-wave`
  carries it on the 27 `AF Ia-MN *` rows of the triceps surae. Here it scales the rows of the four
  muscles, but the tibialis anterior fires no spike in any of these runs. Two comparisons now place
  the strength of these synapses near half of that of configuration 24: the H reflex there, and
  this gain here. That is an observation, not a calibration. The other two values of that set, the thresholds of the Ia axons to
  the stimulus and `tauSensory`, were not applied here.
- **G barely moves with the torque.** At 72 spikes/s with the synapses, −10.05 N·m, G is 24.1,
  against 25.9 at −4.27 (one seed at −10.05). The people go from 6.11 at 0 N·m to 10.94 at −5.
- **The floor of the method rises with the activation.** With the rows off, G is 1.87 at 53 spikes/s
  (+0.23 N·m from rest) and 3.46 at 72 spikes/s (−4.30 N·m).
- **K stays below the people on path a:** 33.1 to 38.0 N·m/rad, against 90.9 (75.9–105.2).
- **The seeds move G by up to 2.7 and K by up to 9.7** (half the perturbation).

**The M1, from the fibre to the EMG.** The run of the M1 and M2 above records every stage of the
loop. That run is the 49 ramps of one trial of subject 1, with CM_ext at 61 spikes/s (−2.99 N·m),
seed 1, step 0.05 ms and one ramp per condition. The stages are:

- the velocity and the acceleration of the fibre of the soleus;
- the Ia output of its spindle (`fuso-ia-SOL`);
- the spikes of its 400 Ia afferents at the point of stimulation and at the cord
  (`disparos-estimulo-SOL-Ia`, `disparos-SOL-Ia`);
- the spikes of its 900 motoneurons at the soma and at the terminal (`disparos-soma-SOL`,
  `disparos-SOL`);
- the EMG, processed as above.

**How each stage is measured.**

- **Alignment.** Each stage is aligned to the start of the ramp of the reference, on a grid of
  0.5 ms, and averaged over the 49 ramps.
- **Onset.** The first instant at which the mean passes the background (−40 to 0 ms) plus 10% of its
  rise to the peak (0 to 100 ms), and stays above it for 2 ms.
- **The EMG on this grid.** The rule of the section above gives an onset of 50.0 ms, a peak of
  62.5 ms and an M1 of 32.7 (49.8, 62.5 and 32.8 at 2048 Hz).
- **Effects.** The regression above, on the mean of each ramp over 10 or 20 ms from the onset of the
  stage, minus its background. Each effect is relative to the mean, ± the standard error of the
  residuals.

| stage | onset, ms | peak, ms | acceleration, 10 ms | velocity, 10 ms | acceleration, 20 ms | velocity, 20 ms |
|---|---|---|---|---|---|---|
| velocity of the fibre | 13.0 | 27.5 | 0.29 ± 0.02 | 0.18 ± 0.02 | 0.10 ± 0.02 | 0.36 ± 0.02 |
| Ia output of the spindle | 14.5 | 27.5 | 0.27 ± 0.03 | 0.13 ± 0.03 | 0.05 ± 0.02 | 0.30 ± 0.02 |
| Ia spikes at the point of stimulation | 20.5 | 29.5 | 0.26 ± 0.04 | 0.30 ± 0.05 | −0.00 ± 0.03 | 0.37 ± 0.03 |
| Ia spikes at the cord | 29.0 | 39.0 | 0.30 ± 0.04 | 0.29 ± 0.05 | 0.01 ± 0.03 | 0.38 ± 0.03 |
| motoneurons, soma | 31.5 | 38.0 | 0.14 ± 0.03 | 0.30 ± 0.04 | −0.03 ± 0.03 | 0.34 ± 0.03 |
| motoneurons, terminal | 49.5 | 54.5 | 0.10 ± 0.03 | 0.34 ± 0.04 | −0.04 ± 0.03 | 0.34 ± 0.03 |
| EMG | 52.5 | 62.5 | 0.32 ± 0.08 | 0.63 ± 0.10 | 0.00 ± 0.05 | 0.57 ± 0.07 |

**The acceleration is not lost at any stage.**

- **Over the first 10 ms of each stage**, the acceleration of the ramp raises the response:
  - by 0.26 to 0.32 from the fibre to the Ia afferents at the cord;
  - by 0.14 and 0.10 at the motoneurons;
  - by 0.32 ± 0.08 in the EMG.
- **Over 20 ms it falls** to 0.10 ± 0.02 at the velocity of the fibre and 0.05 ± 0.02 at the
  spindle, and to between −0.04 and 0.01 from the Ia afferents on (0.00 ± 0.05 in the EMG). The
  velocity of the fibre rises for 14.5 ms after its onset, and the output of the spindle follows it,
  peaking at the same instant.
- **The M1 of ReMoto lasts as long as that rise.** Its Ia volley at the cord rises from 29.0 to
  39.0 ms, and the EMG from 50.0 to 62.5 ms. In the people the M1 takes 4.3 ms from onset to peak
  (45.7 to 50.0, medians).
- **Over 10 ms, ReMoto matches the people on the acceleration, not on the velocity.** The
  comparison uses the rule and the processing of the section above, with the window of M1 cut to
  its first 10 ms:

  | over the first 10 ms of M1 | acceleration | velocity |
  |---|---|---|
  | people | 0.27 (0.16–0.43), positive in all ten | −0.02 (−0.07–0.29), positive in five |
  | ReMoto | 0.34 ± 0.08 | 0.71 ± 0.10 |

  So the M1 of ReMoto is not missing its dependence on the acceleration. It has too much dependence
  on the velocity, and it lasts too long.
- **The velocity reaches every stage from the fibre on:** 0.13 to 0.34 per rad/s over 10 ms.
- **From the terminals to the EMG the effects double:** from 0.10 to 0.32 for the acceleration, and
  from 0.34 to 0.63 for the velocity, over 10 ms. The larger units, recruited by the larger volleys,
  weigh more in the EMG than in the count of spikes: section 25.5 tests it, and it holds.
- **A hypothesis:** the M1 of the people does not grow with the velocity because their Ia volley is a
  short burst at the start of the stretch, while the spindle of the model follows the velocity. In
  the model, half of that comes from the mass of the intrafusal fibres (section 25.5).

**The delay of M1.** From the start of the ramp of the reference to the onset of the EMG, 52.5 ms by
the rule of this section:

| part | ms | from |
|---|---|---|
| the fibre starts to lengthen | 13.0 | the angle imposed is the one measured, with the lag of the device; the acceleration of the fibre rises from 7.0 ms |
| the output of the spindle | 1.5 | |
| the first spikes of the Ia endings | 2.9 | the rate of the spindle integrated up to a threshold drawn for each spike |
| Ia conduction to the cord | 11.6 | 0.8 m (0.2 from the muscle to the point of stimulation and 0.6 from there to the cord, nerve PTN) at 62 to 67 m/s; 9.6 ms from the point of stimulation (median of 134,071 spikes; 9.35 to 9.70 from the 5th to the 95th percentile) |
| synapse and the rise to threshold | 2.5 | synaptic delay 0.3 ms |
| motor conduction to the terminal | 18.0 | 0.8 m at 44 to 53 m/s; median 17.9 ms (16.7 to 18.2) |
| from the terminal to the surface EMG | 3.0 | the potential of one S unit starts 1.4 to 1.6 ms after its spike reaches the terminal, and its rectified value peaks at 3.4 to 4.5 ms (units 1 and 400) |

- **The peak.** The burst of the EMG trails the burst at the terminals by 5.5 ms, the lag that best
  aligns the two mean bursts. That is near the peak of the potential of one unit.
- **The peak at 62.5 ms is noisy:** it is the peak of a mean of 49 ramps.
- **The onset against the people.** By the rule of the section above, the onset is 4.1 ms after the
  median of the people, and later than every one of the ten. These data cannot split the delay of
  the people into the same parts: they hold no recording of afferents, and no H reflex.

**Outside the question.** The output of the spindle has a second rise from 45 to 60 ms, 0.52 of the
first, before the reflex reaches the muscle. It reaches the cord at 64 to 70 ms, inside the window of
M2.

All with step 0.05 ms and the same identification as above. No default of the model was changed.
Whether E8 or a clone should carry weaker Ia→motoneuron synapses is the decision of the authors.

### 25.3 The spacing of the points, the ramps of twelve trials and the EMG of 2021a

**What is asked (issue #147).** Three points of the measures above were left open: K moved by 10%
with the spacing of the points of the imposed position (41.0 N·m/rad with a point every 1 ms, 37.1
every 2); ReMoto received one ramp per condition, so the dependence of M2 on the acceleration was
not resolved; and the EMG of 2021a was not compared, since its clock was not aligned with that of
the device. Every measure of this section is made by `python/examples/ankle_perturbations.py`, with
the readers and the identification of pyremoto (`load_vantveld2021a`, `load_vantveld2021b`,
`parallel_cascade`), and its `results.json` holds every number below. From the published files they
give the people of the tables above to their last digit. Step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1` (the
options `fat1` and `srs1` off, so E8 gives the values of section 25 to the last digit), on the
machine of section 25; no default of the model was changed. With no other run at the same time a run
of 22 s at 0.5 ms takes 275 to 278 s, and one of the ramps 1,186 to 1,539 s.

**The spacing of the points.** E8 as published, seeds 1, 2 and 3, with the position of the same
period every 0.5, 1, 2 and 4 ms (40,001 to 5,001 points); the points of 2 ms are those of E8, and
its seed 1 gives the 37.1 and 25.5 of section 25 again. K and G over the last 18 s, as above.

| points every | K, N·m/rad: seeds 1, 2 and 3 | mean | G, N·m·s/rad: seeds 1, 2 and 3 | mean | torque from rest, N·m: mean |
|---|---|---|---|---|---|
| 0.5 ms | 44.2, 40.3, 48.1 | 44.2 | 24.3, 26.3, 23.6 | 24.8 | −4.30 |
| 1 ms | 41.0, 36.8, 44.0 | 40.6 | 25.6, 26.2, 24.8 | 25.6 | −4.27 |
| 2 ms (E8) | 37.1, 38.5, 41.3 | 38.9 | 25.5, 25.5, 23.0 | 24.6 | −4.22 |
| 4 ms | 36.9, 54.7, 44.4 | 45.3 | 23.4, 22.7, 22.4 | 22.8 | −4.10 |
| 0.5 ms, the position low-passed at 100 Hz | 42.0, 39.3, 39.7 | 40.3 | 23.8, 25.7, 24.9 | 24.8 | −4.21 |

- **K does not depend on the spacing.** The line through the 12 runs without the filter rises by 0.7
  ± 1.2 N·m/rad per ms, and K varies from seed to seed by 5.3 N·m/rad (the standard deviation within
  a spacing, pooled). The 41.0 and 37.1 of section 25 are seed 1 at 1 and at 2 ms, a difference
  inside that variation; the 36.8 of section 25.2 is seed 2 at 1 ms.
- **Nor does the identification.** In the people, the position replaced by the line through its
  values every 0.5, 1, 2 and 4 ms, and the velocity by its derivative, as in ReMoto, changes K by a
  median of 0.05 to 0.39% and by 1.4% at most, and G by a median of 0.5% at most (the extremes, one
  period each at 4 ms and 0 N·m, −6.8 and +11.2%); its derivative in place of the velocity the
  device measured lowers K by 0.5 and 0.3% and G by 0.7 and 1.4%, the medians at 0 and −5 N·m. The
  filter of 100 Hz at the input of the cascade leaves out what the spacing changes.
- **G and the torque fall at 4 ms:** G is 22.8 against 24.6 to 25.6, and the torque −4.10 N·m
  against −4.22 to −4.30; over the 12 runs, G falls by 0.67 ± 0.24 N·m·s/rad per ms and the torque
  rises by 0.058 ± 0.011 N·m per ms. A line through points every Δ passes the position as a low-pass
  filter whose power falls to half near 0.32/Δ: 80 Hz at 4 ms, 160 at 2 ms. With the position at 0.5
  ms through a low-pass of 100 Hz (Butterworth of order 4, run forwards and backwards), G is 24.8,
  as at 0.5 ms without it, and the torque −4.21 N·m, against −4.30: the content of the position
  above 100 Hz carries part of the torque and none of G. That the fall of G at 4 ms comes from what
  the line attenuates below 100 Hz is a hypothesis.
- **The seeds trade one path for the other.** K and G, each less the mean of its spacing, correlate
  at −0.58 over the 12 runs: where a seed gives a higher K it gives a lower G. That the variation of
  K between seeds is reflex torque that one pass of the cascade leaves in the intrinsic path is a
  hypothesis; on a joint made of a known stiffness and a known reflex the same identification moves
  part of the reflex into K (the tests of `parallel_cascade`).
- **Which spacing.** Any from 0.5 to 2 ms gives the same K and G within the variation between seeds;
  4 ms lowers G and the torque. E8 keeps its 2 ms. A K of ReMoto needs several seeds: one run is off
  by 5.3 N·m/rad (one standard deviation), and the 12 runs go from 36.8 to 54.7. The comparison of
  section 25 does not change: every run is below the median of every subject at −5 N·m (75.9 to
  105.2).

**The ramps of twelve trials.** The 49 ramps of each of the twelve trials of subject 1 of 2021b
(`Trial4C1R1` to `R12`), imposed as in section 25: CM_ext at 61 spikes/s, the measured position
every 1 ms, each ramp from 0.8 s before its start to 1.1 s after; one run per trial, its seed the
number of the trial (the trial of section 25, `Trial4C1R2`, ran there with seed 1, here with seed
2). Before the ramps the runs are at −2.88 N·m from rest (−2.70 to −2.99 by trial). The 588 ramps
are measured as in section 25: the background and the onset from all of them, the mean of each of
the 49 conditions over its twelve ramps and the regression on it, with the standard error of its
residuals; and the same regression in each trial alone, whose twelve coefficients give a mean and a
standard error from their spread. Subject 1, whose ramps ReMoto follows, is measured the same way
over its own 588. The effects are per unit as in section 25: from 140 to 175 rad/s², per rad/s and
per 10 ms, each over the mean.

| measure, soleus | people: median (range of the 10), positive in | subject 1 | ReMoto, the 12 trials together: range of the trials, or ± the standard error of the regression | ReMoto, each trial: mean of the 12 ± its standard error, positive in |
|---|---|---|---|---|
| onset of M1, ms | 45.7 (36.1–47.9) | 38.6 | 49.8 (48.3–50.8) | |
| peak of M1, ms | 50.0 (41.0–55.2) | 41.0 | 62.5 (62.0–63.5) | |
| M1 over the background, minus 1 | 6.5 (3.3–24.7) | 4.1 | 32.5 (28.0–37.9) | |
| M2 over the background, minus 1 | 3.0 (1.3–6.2) | 1.6 | 1.1 (0.9–1.5) | |
| M1 against the acceleration | 0.17 (−0.01–0.35), 9 | −0.01 ± 0.03 | 0.06 ± 0.02 | 0.06 ± 0.02, 9 |
| M1 against the velocity | 0.09 (−0.05–0.34), 9 | 0.29 ± 0.04 | 0.59 ± 0.03 | 0.59 ± 0.02, 12 |
| M1 against the duration | −0.00 (−0.04–0.03), 3 | 0.01 ± 0.01 | 0.02 ± 0.01 | 0.02 ± 0.01, 9 |
| first 10 ms of M1 against the acceleration | 0.27 (0.16–0.43), 10 | 0.16 ± 0.04 | 0.35 ± 0.04 | 0.36 ± 0.02, 12 |
| first 10 ms of M1 against the velocity | −0.02 (−0.07–0.29), 5 | 0.04 ± 0.04 | 0.60 ± 0.05 | 0.60 ± 0.02, 12 |
| M2 against the acceleration | −0.07 (−0.21–0.06), 4 | 0.04 ± 0.09 | 0.22 ± 0.11 | 0.19 ± 0.05, 11 |
| M2 against the velocity | 0.36 (0.12–0.78), 10 | 0.28 ± 0.11 | 0.87 ± 0.14 | 0.89 ± 0.07, 12 |
| M2 against the duration | 0.26 (−0.01–0.55), 9 | 0.37 ± 0.04 | 0.32 ± 0.05 | 0.31 ± 0.02, 12 |

- **One trial was a fair sample.** Every measure of the trial of section 25 (onset 49.8 ms, M1 32.8,
  M2 1.0, and the six effects) is inside the range of the twelve trials here. The standard error of
  the regression on the twelve together shrinks less than averaging would make it (0.11 for M2
  against the acceleration, 0.12 with one trial): the 49 conditions differ by more than the three
  factors explain. The spread of the twelve trials gives the standard errors of the last column,
  used below.
- **M1 grows a little with the acceleration.** Over 20 ms, by 0.06 ± 0.02 per unit, positive in 9 of
  12 trials: below the median subject (0.17) and above subject 1, the one subject whose M1 does not
  grow with it (−0.01 ± 0.03). With the velocity it grows by 0.59 ± 0.02, above every subject. Over
  the first 10 ms, by 0.36 ± 0.02 with the acceleration, within the people (0.16 to 0.43), and by
  0.60 ± 0.02 with the velocity, above every subject (−0.07 to 0.29): the reading of section 25.2
  holds with twelve trials.
- **M2 against the acceleration: resolved, and it does not reproduce.** In the soleus of ReMoto M2
  grows with the acceleration, by 0.19 ± 0.05 per unit, positive in 11 of the 12 trials and above
  every subject (−0.21 to 0.06, positive in 4). From subject 1 alone, 0.04 ± 0.09, the twelve trials
  together (0.22 ± 0.11) differ by 1.2 standard errors of the difference, which the 588 ramps of
  that subject do not resolve. In the gastrocnemii ReMoto goes the other way: −0.60 ± 0.11 and −0.53
  ± 0.11 in the medial and the lateral, negative in all twelve trials, below every subject (−0.01,
  −0.30 to 0.16, and −0.06, −0.28 to 0.18) and below subject 1 (0.03 ± 0.07 and 0.00 ± 0.08) by 4.3
  and 3.4 standard errors. In the people M2 does not depend on the acceleration in any of the three
  muscles. Why ReMoto does, with opposite signs in the soleus and the gastrocnemii, was not tested.
  With the group II afferents on (section 25.4), the gastrocnemii come inside the people, and the
  soleus moves further above them.
- **M2 grows with the velocity more than in the people.** With one trial its 0.64 ± 0.15 per rad/s
  was within the people; with twelve it is 0.89 ± 0.07, above every subject (0.12 to 0.78). With the
  duration, 0.31 ± 0.02, within the people (−0.01 to 0.55), as before.
- **The gastrocnemii.** Their M1 rises 17.0 and 17.3 times the background above it (14.2 to 21.2 and
  11.1 to 23.9 by trial), against 4.4 (1.3–10.6) and 3.7 (2.4–17.0), and grows by 0.43 ± 0.03 and
  0.68 ± 0.04 per rad/s, against 0.16 (0.00–0.57) and 0.13 (−0.02–0.47), as section 25 found with
  one trial.

**The EMG of 2021a.** The reader brings the EMG of each trial to the clock of the device by the copy
of the measured position that the EMG system recorded ("Achilles Sync."), a port of
`synchronizePosEMG.m` of the code of the group: the copy is scaled to the levels of the position (in
each, the most frequent value of the lower three quarters and of the upper quarter of a histogram of
5000 bins), the first rise above zero of each sets the start and their last edges the end, and the
samples in between are spaced evenly. In the 41 trials the EMG has 1,017 to 1,334 samples fewer than
the device, none of them lost (the sawtooth always rises by 2), and once aligned the copy follows
the position with a correlation of 0.9999 at least, best at a lag of 0 or −1 sample.

The perturbations into dorsiflexion start at the rises of the reference of the device, as
`getStretchIndices.m` finds them (the first and the last of a trial left out), and the EMG of each
is taken from the sample nearest its start, from 100 ms before to 200 ms after; it is processed as
in section 25 (detrended, high-passed at 5 Hz, rectified) and divided by the background of the
subject, or of the run, over all its perturbations: in the people the periods at −5 N·m, 1,651 to
2,282 perturbations per subject; in ReMoto the 33 of E8 in each of seeds 1, 2 and 3. The onset is
the first instant after 30 ms at which the mean of the soleus reaches half its peak over the
background between 30 and 100 ms, and it serves the gastrocnemii of the same subject or run: with a
mean of 33 perturbations the rule of section 25 (twice the background for 3 ms) is crossed by the
background of ReMoto before its reflex. M1 is the mean over the 20 ms from the onset, and the second
window 20 to 45 ms after it, both minus 1.

| measure | people at −5 N·m: median (range of the 10) | ReMoto, E8 at −4.30 N·m: median (range of seeds 1 to 3) |
|---|---|---|
| onset, ms | 46.6 (40.5–51.8) | 52.7 (52.7–52.7) |
| peak of the soleus, ms | 52.2 (42.0–58.6) | 54.7 (54.2–58.6) |
| peak of the soleus over the background, minus 1 | 24.7 (9.9–85.9) | 71.5 (67.6–95.8) |
| M1 of the soleus | 9.1 (3.4–26.7) | 29.5 (28.6–44.0) |
| M1 of the medial gastrocnemius | 2.6 (0.3–5.4) | 14.7 (12.8–19.0) |
| M1 of the lateral gastrocnemius | 3.4 (1.1–16.9) | 16.2 (10.0–31.2) |
| soleus, 20 to 45 ms after the onset | −0.02 (−0.47–1.46) | 0.49 (0.45–1.11) |

The EMG says what G says. The M1 of the soleus of ReMoto, 29.5 times the background above it, is
above every subject; so is that of the medial gastrocnemius, 14.7, and that of the lateral, 16.2, is
above nine of the ten (the tenth 16.9). It starts at 52.7 ms, later than every subject, as M1 does
on the ramps (section 25.2 splits that delay into its parts). From 20 to 45 ms after the onset the
soleus of the people is back at its background (−0.02), that of ReMoto still half of it above
(0.49). At the other spacings the M1 of the soleus of ReMoto is 24.8 to 44.0, of the same size. That
the large M1 and the large G have one cause, the strength of the Ia→motoneuron synapses of section
25.2, is a hypothesis.

### 25.4 The M2 with the group II afferents

**What is asked (issue #146).** On the ramps, the M2 of the soleus of ReMoto rises 1.1 times the
background above it, against 3.0 (1.3–6.2) in the people (section 25.3). E8 has the group II
afferents of the four muscles and their interneurons off, though configuration 24 has them, with
their synapses:
- the afferents: 500 of the soleus, 200 of each gastrocnemius and 350 of the tibialis anterior,
  conducting at 30 to 35 m/s;
- two pools of 350 interneurons gII, `IN_ext` for the triceps surae and `IN_flex` for the tibialis
  anterior.

The group II afferents and a loop through the cortex are both proposed for the M2 of people. The
issue asked whether turning the afferents on closes the gap, and if not, what a loop through the
cortex would ask of the model.

**The runs.** The 49 ramps of each of the twelve trials of subject 1 of 2021b, imposed on E8 as in
section 25.3: CM_ext at 61 spikes/s, the seed the number of the trial. `II` and `gII` are on in
`NEURON_TYPE`, with the synapses of configuration 24 that E8 carries:
- the group II afferents of each muscle on the interneurons of its side: `GMAX` 500 for the triceps
  surae, with a connectivity of 30%; 600 for the tibialis anterior, with 40%;
- the interneurons on the motoneurons of their side: for the triceps surae `GMAX` 400, a
  connectivity of 50% and a delay of 5 ms; for the tibialis anterior 600, 20% and 4.3 ms.

The other inputs of the interneurons (the Ia afferents, the tracts) stay off, as in configuration 24,
and there is no fusimotor drive, as in E8. A second set, in the first trial only (`Trial4C1R1`, seed
1), takes the synapses of the triceps surae from the public scenario `legacy-postural-control`:
`GMAX` 450 on the interneurons, and 300 with a connectivity of 20% on the motoneurons.

Everything but the stages below is measured as in section 25.3, by
`python/examples/ankle_perturbations.py` (the parts `group2` and `group2-postural`), and its
`results.json` holds those numbers. Step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1`,
on the machine of section 25. The options that came after section 25.3 are off in E8: the first
trial without the group II afferents gives the run of section 25.3 to the bit. With two to five
runs at a time, a run took 28 to 63 minutes. No default of the model changed, and no public
scenario.

| measure, over the background, minus 1 | people: median (range of the 10), positive in | ReMoto without group II (section 25.3): the 12 trials together; trials positive | with group II: the 12 trials together (range of the trials) | with group II, each trial: mean of the 12 ± its standard error, positive in | synapses of postural control, one trial |
|---|---|---|---|---|---|
| M2 of the soleus | 3.0 (1.3–6.2) | 1.1 (0.9–1.5) | 11.7 (9.1–14.6) | | 5.3 |
| against the acceleration | −0.07 (−0.21–0.06), 4 | 0.22 ± 0.11; 11 | 0.41 ± 0.10 | 0.41 ± 0.06, 12 | 0.31 ± 0.20 |
| against the velocity | 0.36 (0.12–0.78), 10 | 0.87 ± 0.14; 12 | −0.24 ± 0.12 | −0.23 ± 0.06, 1 | −0.05 ± 0.25 |
| against the duration | 0.26 (−0.01–0.55), 9 | 0.32 ± 0.05; 12 | 0.66 ± 0.04 | 0.66 ± 0.02, 12 | 0.66 ± 0.08 |
| M2 of the medial gastrocnemius | 1.2 (0.1–3.1) | 0.7 (0.4–1.3) | 18.6 (13.2–23.3) | | 8.9 |
| against the acceleration | −0.01 (−0.30–0.16), 5 | −0.57 ± 0.12; 0 | 0.11 ± 0.05 | 0.12 ± 0.04, 9 | 0.14 ± 0.16 |
| against the velocity | 0.28 (−0.30–2.06), 8 | 0.14 ± 0.15; 6 | 0.05 ± 0.06 | 0.04 ± 0.02, 9 | −0.50 ± 0.20 |
| against the duration | 0.37 (0.12–1.88), 10 | 0.52 ± 0.05; 12 | 0.29 ± 0.02 | 0.29 ± 0.01, 12 | 0.60 ± 0.06 |
| M2 of the lateral gastrocnemius | 1.9 (0.7–3.9) | 1.5 (0.6–2.9) | 26.9 (20.5–35.8) | | 15.6 |
| against the acceleration | −0.06 (−0.28–0.18), 3 | −0.51 ± 0.12; 0 | 0.09 ± 0.03 | 0.09 ± 0.03, 9 | 0.03 ± 0.14 |
| against the velocity | 0.32 (−0.45–1.65), 9 | 0.26 ± 0.15; 9 | 0.25 ± 0.04 | 0.24 ± 0.04, 12 | −0.28 ± 0.18 |
| against the duration | 0.29 (0.12–0.50), 10 | 0.41 ± 0.05; 12 | 0.22 ± 0.01 | 0.22 ± 0.01, 12 | 0.47 ± 0.06 |

The effects are per unit, as in section 25: from 140 to 175 rad/s², per rad/s and per 10 ms, each
over the mean.
- **The torque before the ramps** is −3.31 N·m from rest, against −2.88 without the group II
  afferents. That is inside the torque of the people's trials (−3.29 to −4.00). With the synapses of
  postural control it is −3.00.
- **M1 barely moves:** 30.1 (26.3–36.1) in the soleus, against 32.5 (28.0–37.9) without the group II
  afferents, and the same onset, 49.8 ms. Its effects stay those of section 25.3: 0.04 ± 0.02 with
  the acceleration and 0.58 ± 0.02 with the velocity, the means of the twelve trials.
- **The interneurons gII are silent at rest.** From 0.5 to 2 s, before the first ramp, they fire
  0.02 spikes/s each, and 0.47 over the ramps.

**The time course.** The EMG of each muscle over its background, minus 1, the mean of all the ramps
of a set, in bins of 5 ms from the start of the ramp. The window of M2 is 69.8 to 94.8 ms.

| muscle | set | 60–65 | 70–75 | 75–80 | 80–85 | 85–90 | 90–95 | 95–100 |
|---|---|---|---|---|---|---|---|---|
| soleus | without group II | 58.0 | 1.0 | 0.9 | 0.8 | 1.2 | 1.5 | 0.6 |
| | with group II | 53.0 | 1.0 | 0.9 | 6.7 | 28.0 | 23.6 | 5.0 |
| | synapses of postural control | 54.8 | 0.9 | 0.8 | 2.2 | 13.0 | 11.3 | 2.2 |
| medial gastrocnemius | without group II | 29.2 | 2.0 | 0.0 | −0.0 | 0.3 | 0.6 | 0.1 |
| | with group II | 28.3 | 2.0 | 4.0 | 21.9 | 42.5 | 23.4 | 4.0 |
| | synapses of postural control | 35.9 | 2.6 | 0.5 | 4.5 | 22.2 | 14.8 | 1.6 |
| lateral gastrocnemius | without group II | 30.6 | 4.6 | 0.3 | −0.1 | 0.5 | 1.3 | 0.4 |
| | with group II | 26.9 | 3.3 | 8.6 | 39.1 | 55.4 | 28.4 | 4.3 |
| | synapses of postural control | 40.0 | 5.7 | 1.0 | 7.8 | 36.0 | 26.2 | 3.0 |

The group II afferents add a second burst from 80 to 95 ms after the start of the ramp. It peaks at
85 to 90 ms, 35 to 40 ms after the onset of M1, inside the window of M2. Without them, from 80 ms on,
the EMG is at most 1.5 above its background. With the synapses of configuration 24 the burst of the
gastrocnemii is higher than their M1.

**Stage by stage, in the first trial.** The run of `Trial4C1R1` with seed 1 was kept and counted as
in section 25.2. For each stage:
- the mean of the 49 ramps, on a grid of 0.5 ms;
- its onset in a window that holds the burst, by the rule of section 25.2;
- the spikes per s of each fibre or neuron over the 20 ms from that onset, less those of the 40 ms
  before the ramp: the mean over the 13 ramps of 30 to 45 ms and over the 24 of 60 to 75 ms;
- the regression of that rise in each ramp on the three factors, over its mean, ± the standard
  error of the residuals.

| stage | onset, ms | peak, ms | rise, ramps of 30–45 ms | rise, ramps of 60–75 ms | acceleration | velocity | duration |
|---|---|---|---|---|---|---|---|
| group II of the soleus, at the point of stimulation | 25.0 | 35.0 | 4.3 | 5.2 | 0.03 ± 0.06 | 0.43 ± 0.07 | 0.02 ± 0.02 |
| group II of the soleus, at the cord | 43.5 | 54.5 | 4.4 | 5.2 | 0.07 ± 0.05 | 0.44 ± 0.06 | 0.02 ± 0.02 |
| interneurons gII | 48.0 | 53.5 | 21.8 | 30.1 | −0.07 ± 0.06 | 0.70 ± 0.08 | 0.04 ± 0.03 |
| Ia of the soleus at the cord, second rise | 59.0 | 68.0 | 1.2 | 12.6 | 0.26 ± 0.08 | −0.13 ± 0.10 | 0.60 ± 0.03 |
| motoneurons of the soleus, soma, second burst | 65.5 | 68.5 | −0.2 | 16.8 | 0.17 ± 0.16 | 0.15 ± 0.19 | 0.71 ± 0.06 |
| motoneurons of the soleus, terminal, second burst | 82.0 | 85.0 | −0.2 | 17.0 | 0.15 ± 0.16 | 0.14 ± 0.19 | 0.70 ± 0.06 |
| motoneurons of the medial gastrocnemius, soma, second burst | 59.5 | 67.0 | 2.3 | 8.0 | 0.04 ± 0.10 | 0.09 ± 0.12 | 0.34 ± 0.04 |
| motoneurons of the lateral gastrocnemius, soma, second burst | 58.0 | 67.0 | 4.1 | 8.9 | 0.01 ± 0.09 | 0.34 ± 0.11 | 0.23 ± 0.04 |

**What reproduces.**
- **The latency.** With the group II afferents, the second burst of ReMoto falls where the rule of
  section 25 puts the M2 of the people, 20 to 45 ms after the onset of M1.
- **The gastrocnemii follow the ramp as the people do.** With the group II afferents, the three
  effects of each gastrocnemius are inside the range of the people, the means of the twelve trials
  as much as the twelve together. Without them, M2 fell with the acceleration below every subject
  (section 25.3).

**What does not.**
- **The size.** With the synapses of configuration 24, M2 is above every subject in all three
  muscles: 11.7, 18.6 and 26.9, against at most 6.2, 3.1 and 3.9. With those of postural control,
  in one trial, the soleus is inside the people (5.3), and the gastrocnemii are still above every
  subject (8.9 and 15.6).
- **The order between the muscles.** In the people the M2 of the soleus is the largest (3.0, against
  1.2 and 1.9, the medians). In ReMoto, with both sets, the lateral gastrocnemius has the largest
  and the soleus the smallest. All three get the same synapses from one pool of interneurons.
- **The soleus follows the duration and loses the velocity.** Its M2 grows by 0.66 ± 0.02 per 10 ms,
  above every subject (−0.01 to 0.55). It falls by 0.23 ± 0.06 per rad/s, below every subject (0.12
  to 0.78, positive in all ten), positive in 1 of the 12 trials. It grows with the acceleration by
  0.41 ± 0.06, above every subject (−0.21 to 0.06). Against subject 1 alone, whose ramps ReMoto
  follows, the twelve trials together differ by 2.7, −3.1 and 5.3 standard errors of the
  difference; the gastrocnemii by 2.1 at most.

**Why the soleus, stage by stage.**
- **The volley of the group II afferents follows the velocity.** It reaches the cord from 43.5 ms,
  and the interneurons fire from 48.0 ms, one burst in every ramp. Both grow with the velocity (0.44
  and 0.70 per rad/s), not with the duration.
- **The second burst of the motoneurons of the soleus does not follow it.** It starts at 65.5 ms at
  the soma, absent in the ramps of 30 to 45 ms (−0.2 spikes/s over the background) and 16.8 in
  those of 60 to 75 ms. It grows with the duration (0.71 per 10 ms), not with the velocity (0.15 ±
  0.19).
- **It meets the second rise of the Ia afferents.** That rise (section 25.2, "outside the
  question") reaches the cord from 59.0 ms. Only the long ramps give it: 1.2 against 12.6 spikes/s,
  0.60 per 10 ms.
- **The gastrocnemii do not need it.** Their motoneurons fire on the interneurons in the short ramps
  too (2.3 and 4.1 spikes/s), from 58 to 59.5 ms.
- **A hypothesis, not tested:** in the soleus the input of the interneurons alone does not bring the
  motoneurons to threshold. Its M2 is then where that input meets the second Ia rise, and it takes
  the dependence of that rise on the duration instead of that of the interneurons on the velocity.

**The group II afferents do not close the gap by themselves.** They give the M2 its latency, and the
gastrocnemii their dependence on the ramp. With either set of synapses of the authors they do not
give the size of M2 in all three muscles, nor its order between them. In the soleus they do not give
its dependence on the velocity.

*Added on 2026-12-29* (issue #237): on the engine of release 4.14.0 the M2 of this section is smaller, and that of the soleus is inside the range of people (section 25.9).

**What a loop through the cortex would ask of the model.** In ReMoto the afferents end in the cord,
on the motoneurons and on the interneurons of their side. The descending tracts take no input. The
rate of each is its plateau (`MEAN`) plus a signal of time: a sine, an AM, or trains read from a
file (sections 4 and 26.3). That rate is the same in every run, whatever the muscles do. A loop would
need:
- a path from the afferents of the triceps surae (Ia, group II or both) to a stage standing for the
  cortex, with the time it takes to get there;
- at that stage, a change of the rate of a tract (CM_ext) made from the volley, with a gain and a
  time course, and the time it takes to come back down to the motoneurons;
- an option, off by default and with its own suffix of the engine, so that the public scenarios stay
  the same.

None of the configurations of the database has its parameters: which afferents, the delays, the gain
and the time course. The data of this section constrain only their sum. The response would have to
start 20 to 45 ms after the onset of M1, and grow with the velocity and the duration of the ramp but
not with its acceleration. The parts of the delay would have to come from other data, which this
section does not use. Nothing of this was built: it is text, as the issue asked.

Whether E8, or a clone of it, should carry the group II afferents, and with which synapses, is the
decision of the authors.

### 25.5 Where the excess of the velocity arises, and the mass of the spindle

**The K and the G of this section carry an error of the identification, larger with a larger mean torque:
section 25.6 measures both sides again and says what changes.**

**What is asked (issue #154).** Over its first 10 ms, the M1 of ReMoto grows with the acceleration
of the ramp as in the people, and with its velocity much more than in them (sections 25.2 and 25.3).
Three hypotheses were left open:
- the larger units weigh more in the EMG than in the count of spikes (section 25.2);
- the spindle follows the velocity, where the afferents of people give a burst at the start of the
  stretch (section 25.2);
- the burst of the spindle at the start of a ramp, which grows with the velocity and in the cat does
  not, is the term `M·L̈` of the intrafusal fibres (section 22).

**The ramps.** The 49 conditions of the trial of section 25.2 (duration, velocity and acceleration),
each built from its definition: a velocity that rises at the acceleration given, stays, and falls at
the same rate; 0.45 s of hold and the way back; through a system of second order (3350 rad/s, damping
0.406) and a delay of 2.606 ms, fitted to what the device of that trial did. One ramp per condition.

- **Open loop.** The angle of each ramp on the soleus of E8, at the activation that its tonic
  discharge gives (0.0265), and then the equations of the spindle on the fibre that results. Nothing of
  the reflex comes back.
- **Closed loop.** E8 with CM_ext at 61 spikes/s, the 49 ramps 1.9 s apart in seven runs of seven,
  seeds 1 to 7 with the same subject (`subjectSeed` 1), step 0.05 ms. Once as published and once with
  `spindleMass` "none" (section 6.2), the same ramps and seeds. Engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1`,
  and the same with `-spm1` for the runs without the mass, on the machine of section 25. With three to
  six runs at a time a run of 15.5 s took 30 to 45 minutes.

The onset, the windows and the effects are those of section 25.2: each effect is per 140 to 175
rad/s² or per rad/s, over the mean, ± the standard error of the residuals.

**In open loop, the fibre already carries the velocity, and the mass adds to it.** Each cell holds the
effect of the acceleration and that of the velocity.

| stage | onset, ms | first 5 ms | first 10 ms | first 20 ms |
|---|---|---|---|---|
| velocity of the angle | 4.4 | 0.22, 0.00 | 0.22, 0.00 | 0.13, 0.17 |
| velocity of the fibre | 12.9 | 0.36, 0.02 | 0.31, 0.16 | 0.12, 0.34 |
| Ia output of the spindle | 14.0 | 0.29, 0.01 | 0.28, 0.10 | 0.08, 0.27 |
| the same, only the term `M·L̈` taken out | 12.5 | 0.18, 0.00 | 0.19, 0.01 | 0.12, 0.09 |
| the same, no mass | 11.6 | 0.23, 0.00 | 0.21, 0.03 | 0.10, 0.10 |

- **The ramp itself.** At 140 to 175 rad/s² the angle takes 11 to 21 ms to reach 2 to 3 rad/s. While
  it accelerates, its velocity does not depend on the plateau it is going to, so no stage can follow
  the velocity of the ramp in those first ms.
- **The fibre** starts 8.5 ms after the angle, and over its first 10 ms its velocity already carries
  0.16 per rad/s of that of the ramp.
- **The spindle** peaks 28.0 ms after the start with the mass, with the velocity of the fibre. Without
  it the output starts 2.4 ms earlier and rises by 32.6 spikes/s instead of 59.9, and over 20 ms the
  effect of the velocity falls from 0.27 to 0.10. Half the mass gives a rise of 43.9, and a tenth
  29.4.

**In closed loop, stage by stage, with the mass and without it:**

| stage of the soleus | onset and peak, ms | acceleration, 10 ms | velocity, 10 ms | acceleration, 20 ms | velocity, 20 ms |
|---|---|---|---|---|---|
| velocity of the fibre | 13.0, 28.5 | 0.31 ± 0.01 | 0.16 ± 0.02 | 0.12 ± 0.01 | 0.34 ± 0.01 |
| no mass | 13.0, 28.5 | 0.31 ± 0.02 | 0.17 ± 0.02 | 0.13 ± 0.01 | 0.34 ± 0.01 |
| Ia output of the spindle | 14.0, 27.5 | 0.25 ± 0.02 | 0.10 ± 0.03 | 0.05 ± 0.02 | 0.27 ± 0.02 |
| no mass | 11.5, 41.0 | 0.22 ± 0.05 | 0.11 ± 0.06 | 0.10 ± 0.03 | 0.18 ± 0.04 |
| Ia spikes at the cord | 29.0, 41.0 | 0.26 ± 0.04 | 0.25 ± 0.04 | −0.01 ± 0.02 | 0.37 ± 0.02 |
| no mass | 26.0, 44.5 | 0.08 ± 0.08 | 0.19 ± 0.10 | 0.06 ± 0.05 | 0.18 ± 0.06 |
| motoneurons, soma | 30.5, 37.0 | 0.22 ± 0.04 | 0.32 ± 0.05 | −0.01 ± 0.02 | 0.37 ± 0.03 |
| no mass | 29.0, 39.0 | 0.13 ± 0.12 | 0.09 ± 0.15 | 0.05 ± 0.05 | 0.19 ± 0.07 |
| motoneurons, terminal | 49.0, 54.5 | 0.13 ± 0.04 | 0.38 ± 0.05 | −0.02 ± 0.02 | 0.36 ± 0.03 |
| no mass | 47.5, 57.0 | 0.16 ± 0.11 | 0.13 ± 0.14 | 0.04 ± 0.05 | 0.18 ± 0.06 |
| EMG | 52.5, 63.0 | 0.19 ± 0.08 | 0.64 ± 0.09 | −0.07 ± 0.06 | 0.61 ± 0.07 |
| no mass | 52.0, 66.5 | 0.24 ± 0.13 | 0.24 ± 0.16 | 0.17 ± 0.09 | 0.24 ± 0.11 |

**The excess arises in two places: the mass of the spindle and the weight of the units in the EMG.**
- **The fibre is the same in both sets.** Over 20 ms its velocity carries 0.34 per rad/s, more than the
  M1 of the median subject (0.09). What the stages after it do with that is what differs.
- **With the mass**, the Ia volley at the cord keeps that dependence (0.37 ± 0.02), the motoneurons
  too (0.36 ± 0.03), and the EMG nearly doubles it (0.61 ± 0.07).
- **Without it**, the volley carries half as much (0.18 ± 0.06) and is smaller, 10.2 spikes/s per fibre
  over 20 ms against 25.3. The EMG ends at 0.24 ± 0.11.

**From the terminals to the EMG: the larger units weigh more, as supposed.** The EMG of the soleus was
rebuilt from the spikes at the terminals and from the potential of each unit (the rebuilt signal is the
one of the engine, correlation above 0.99999), and each step was taken apart. The effect of the
velocity, with the mass:

| from the terminals to the EMG | 10 ms | 20 ms |
|---|---|---|
| spikes at the terminals, every unit equal | 0.38 ± 0.05 | 0.36 ± 0.03 |
| the same spikes, each times the size of its unit at the skin | 0.59 ± 0.06 | 0.63 ± 0.04 |
| the potentials rectified one by one, then added | 0.58 ± 0.05 | 0.60 ± 0.04 |
| the potentials added, then rectified: the EMG | 0.63 ± 0.09 | 0.61 ± 0.07 |
| the same, the potentials of every unit of the same size | 0.51 ± 0.10 | 0.43 ± 0.07 |

- A larger volley recruits larger units: the mean size at the skin of the units that fire from 47 to
  67 ms grows from 9.35 µV at 2.0 rad/s to 11.07 at 2.5 and 12.31 at 3.0. That alone takes the effect
  to that of the EMG.
- The synchronous sum also raises it when the units are equal (0.35 ± 0.05 rectified one by one, 0.51
  ± 0.10 added first, over 10 ms), since a larger volley cancels less. On top of the sizes it adds
  nothing that these ramps resolve.

**Against the people, by the rule of section 25.** The onset is twice the background for 3 ms. M1 is
the mean of 20 ms and M2 of the 25 ms after them.

| soleus | people: median (range of the 10) | ReMoto, with the mass | ReMoto, without it |
|---|---|---|---|
| onset of M1, ms | 45.7 (36.1–47.9) | 49.0 | 51.5 |
| peak of M1, ms | 50.0 (41.0–55.2) | 63.0 | 66.5 |
| M1 over the background, minus 1 | 6.5 (3.3–24.7) | 32.9 | 8.9 |
| against the acceleration | 0.17 (−0.01–0.35) | −0.06 ± 0.06 | 0.16 ± 0.09 |
| against the velocity | 0.09 (−0.05–0.34) | 0.60 ± 0.07 | 0.23 ± 0.11 |
| first 10 ms of M1 against the acceleration | 0.27 (0.16–0.43) | 0.40 ± 0.08 | 0.24 ± 0.14 |
| first 10 ms of M1 against the velocity | −0.02 (−0.07–0.29) | 0.53 ± 0.10 | 0.24 ± 0.17 |
| M2 over the background, minus 1 | 3.0 (1.3–6.2) | 1.3 | 4.7 |
| against the acceleration | −0.07 (−0.21–0.06) | 0.12 ± 0.14 | −0.09 ± 0.12 |
| against the velocity | 0.36 (0.12–0.78) | 0.63 ± 0.17 | 0.31 ± 0.15 |
| against the duration | 0.26 (−0.01–0.55) | 0.25 ± 0.06 | 0.31 ± 0.05 |
| M1 of the medial and the lateral gastrocnemius | 4.4 (1.3–10.6), 3.7 (2.4–17.0) | 20.4, 23.4 | 6.9, 5.4 |
| M2 of the medial and the lateral gastrocnemius | 1.2 (0.1–3.1), 1.9 (0.7–3.9) | 1.6, 3.7 | 5.0, 8.0 |

With the mass, these ramps give what the twelve trials of section 25.3 give (M1 32.5; 0.59 ± 0.02
against the velocity), so building the ramps changed nothing that is compared here.

**What the mass explains.** Without it, the size of M1 and its dependence on the acceleration and on the
velocity are inside the range of the people in the soleus, and so is the size of the M1 of the two
gastrocnemii. With the mass, the M1 of the soleus is above every subject in size and in its dependence
on the velocity.

**The reflex gain, too.** K and G of E8 against the perturbation of its position, identified as in
section 25 (the last 18 s of 20 s; seed 1, and in the last row seeds 1, 2 and 3):

| | CM_ext, spikes/s | torque from rest, N·m | G, N·m·s/rad | K, N·m/rad |
|---|---|---|---|---|
| people at −5 N·m: median (range) | | −4.91 (−5.47 to −4.18) | 10.94 (8.15–19.60) | 90.9 (75.9–105.2) |
| E8, with the mass | 53 | −4.30 | 25.5 | 37.1 |
| without it, the same command | 53 | −1.88 | 8.7 | 27.3 |
| without it, the command raised to the torque of the people | 64 | −5.00, −4.73, −4.99 | 11.7, 11.4, 12.1 | 37.2, 35.1, 35.0 |

- At the torque of the people, G comes from 2.3 times their median to 1.1 (11.4 to 12.1 over three
  seeds, where E8 as published gives 23.0 to 25.5), inside their range. The
  muscle and the synapses are the same in both, so this part of the excess is the spindle.
- The same command gives less torque without the mass, −1.88 N·m, though the Ia afferents of the
  soleus fire as many spikes (1227 per s, against 1249): what changes is when they fire, not how many
  spikes there are.
- K does not change: at the same torque it stays below every subject (section 25.1).
- Section 25.2 brings G to the same place with Ia→motoneuron synapses at half their strength. Two
  changes now explain the same excess, and if they multiply, the two together take G below the people
  (not run). Which one the soleus of people asks for, these data do not say. The source of the spindle
  speaks for this one: its authors fitted it without the mass.

**What it does not.**
- **The latency and the shape.** Without the mass M1 starts 2.5 ms later by this rule, and peaks at
  66.5 ms, later than every subject in both. Its volley is spread: the EMG of the soleus over its
  background, minus 1, in bins of 5 ms from 50 to 90 ms, is 2.5, 8.0, 10.6, 11.3, 9.7, 7.3, 4.5 and 2.4,
  against 10.2, 43.6, 60.4, 17.8, 1.1, 1.0, 0.9 and 1.5 with the mass. The M1 of the people goes from its
  onset to its peak in 4.3 ms (medians).
- **M2 is not a second burst.** The window of M2 holds the tail of that one burst. Its size and its
  three effects fall inside the range of the people in the soleus, but that does not show a mechanism
  for M2; and in the two gastrocnemii it is above every subject.
- **So the afferents of people may well give a burst at the start of the stretch, as section 25.2
  supposed, and the spindle of the model does not have it without the mass:** it has an oscillator in
  its place. The source left that burst out on purpose (section 6.2). These data hold no recording of
  afferents of people, so this stays a hypothesis.

**Against the afferents of the cat** (section 22), with the muscle at rest, the burst over the middle
of the ramp rises with the velocity from 0.75 to 1.97 with the mass and from 0.69 to 0.97 without it. In
the cat it does not rise. The mass is most of the difference there too, and not all of it.

**What was not tested.** The spindle without the mass together with the group II afferents (section
25.4), with weaker Ia→motoneuron synapses (section 25.2) or with the fusimotor drive; the ramps of the
twelve trials; and the EMG of 2021a.

No default of the model was changed, and the public scenarios keep their references. Whether E8, or a
clone of it, should carry the spindle without the mass is the decision of the authors.

### 25.6 The mean of the torque in the identification: K and G of both sides measured again

**The defect.** `parallel_cascade` passes the torque through a high-pass of 0.033 Hz that starts from zero. A
torque with a mean enters it as a step, and the transient outlasts the 2 s left to the filters. The device
filters without a break and has no such start; a window of 20 s cut out of a contraction has. Every K and G of
sections 25 to 25.5 and 37.6, of the people and of ReMoto, was measured so.

**What it adds.** The identification is linear in the torque, so the error is the mean of the torque in the
window times a constant of the perturbation: with that of E8, 1.03 N·m/rad to K and 0.76 N·m·s/rad to G for each
N·m of plantar flexion. The torque of ReMoto that enters it includes the passive one, −2.79 N·m at rest: for −4.30 N·m from
rest it is −7.09, against −4.91 in the people, so the error is larger in ReMoto. With the perturbation times 0.5 and
0.25 the constants grow to 3.6 and 9.4 in K and 1.3 and 2.5 in G.

**The correction** takes the mean of the torque over the window out first (`center=True` in
`parallel_cascade`; False, the default, keeps the numbers of before).

- **On a known joint** (40 N·m/rad, a reflex gain of 10, the perturbation of E8, 20 s), G is 9.4 with a mean
  torque of 0, 13.2 at −5 and 14.8 at −7 N·m; with the correction, 9.1 in the three.
- **In the 100 periods of the people at −5 N·m**, against the same 18 s with the filters started 40 s before the window,
  where the transient is gone, G is off by a median of +2.94 without the correction and −0.41 with it, and K
  by +6.7 and +0.1. The medians of the subjects come to those of the device, 7.98 (5.28–18.40) and 87.2
  (61.8–94.1).

| people, median of the subjects (range); the lowest period of each | before | corrected |
|---|---|---|
| K at −5 N·m, N·m/rad | 90.9 (75.9–105.2); 45.7–90.3 | 85.3 (66.2–96.4); 40.2–80.3 |
| G at −5 N·m, N·m·s/rad | 10.94 (8.15–19.60); 2.36–15.21 | 7.46 (4.86–17.06); −0.9–12.9 |
| K at 0 N·m | 51.6 (31.9–79.9); 20.1–55.6 | 51.6 (32.0–80.1); 21.2–55.7 |
| G at 0 N·m | 6.11 (3.81–16.67); 0.47–11.00 | 6.09 (3.58–17.47); 0.6–10.9 |

ReMoto needs no new run: the torque of each is in the tables above. The runs of E18 were measured directly too, and agree
with the arithmetic within 0.02.

| ReMoto | torque from rest, N·m | K before → corrected | G before → corrected | G against the people at −5 N·m (4.86–17.06) |
|---|---|---|---|---|
| E8 as published | −4.30 | 37.1 → 29.8 | 25.5 → 20.1 | above every subject, 2.7 times the median |
| rest, no command | +0.37 | 18.1 → 15.6 | 1.87 → 0.03 | — |
| fusimotor drive, no command | −5.05 | 36.1 → 28.0 | 39.4 → 33.5 | above |
| short-range stiffness, τ = 30, 100, 300 ms (25.1) | −4.29 | 89.7, 116.5, 128.4 → 82.4, 109.2, 121.1 | 3.60, 5.88, 8.05 → −1.8, 0.5, 2.7 | below |
| Ia synapses × 0.55 (25.2) | −4.59 | 33.1 → 25.5 | 12.1 → 6.5 | inside |
| Ia synapses × 0.5, two seeds | −4.42, −4.07 | 37.5, 38.0 → 30.1, 30.9 | 10.1, 9.1 → 4.6, 3.9 | below, just |
| Ia synapses × 0.25 | −4.42 | 35.1 → 27.7 | 4.85 → −0.6 | below |
| Ia synapses off, 72 spikes/s | −4.30 | 29.5 → 22.2 | 3.46 → −1.9 | — |
| perturbation × 0.5, two seeds | −4.08, −3.96 | 60.6, 50.9 → 35.8, 26.5 | 14.7, 17.3 → 5.5, 8.2 | — |
| perturbation × 0.25, two seeds | −4.01, −3.65 | 95.1, 98.0 → 31.0, 37.3 | 22.8, 20.3 → 5.8, 4.2 | — |
| without the mass of the spindle, three seeds (25.5) | −5.00, −4.73, −4.99 | 37.2, 35.1, 35.0 → 29.2, 27.4, 27.0 | 11.7, 11.4, 12.1 → 5.8, 5.7, 6.2 | inside, below the median |
| E18, two seeds (37.6) | −4.25, −3.98 | 39.9, 32.9 → 32.7, 26.0 | 7.8, 8.4 → 2.5, 3.3 | below every subject |

**What stays.**
- The stiffness of ReMoto is below that of every subject, now below the lowest period of each at both
  torques: 29.8 against 40.2–80.3, and 15.6 against 21.2–55.7.
- The reflex gain of E8 is above that of every subject, and the short-range stiffness takes it below them, with K in
  the range for τ = 30 ms and above it for 100 and 300.
- Without the mass of the spindle G is inside the range, and with the synapses at 0.55.

**What changes.**
- **E18 is below every subject in G**, and not at the lower edge. The profile of the ankle takes the reflex
  gain of E8 from above the people to below them.
- **With the synapses at half strength G is just below the range**, and not inside it.
- **The floor of the method goes away.** The 1.87 of G with the motoneurons silent was the transient: it is 0.03.
  With a contraction and the synapses off it is −1.9, so a G of about ±2 is not a reflex.
- **K does not rise as the perturbation shrinks** (section 25.2 had left that open): 26 to 37 in the three
  sizes. And G does not come back at a quarter of the perturbation: it falls from 20 to between 4 and 8 in both.
- **G falls with the torque in E8**, and does not stay: 14.4 at −10.05 N·m, against 20.2 at −4.29 (one seed). In the
  people it goes from 6.09 at 0 N·m to 7.46 at −5.

What section 25.3 finds about the spacing and the seeds compares runs at nearly the same torque, whose error is nearly the
same; its K, 36.8 to 54.7, corrected is about 30 to 47, still below every subject.

### 25.7 One combination for the stiffness and the reflex gain

**What is asked (issue #188).** At −5 N·m the people of van 't Veld et al. (2021a) have a stiffness K of 85.3
(66.2–96.4) N·m/rad and a reflex gain G of 7.46 (4.86–17.06) N·m·s/rad, the median and the range of the medians of the
subjects (section 25.6). No scenario of ReMoto has both in the range. The options had been tried one at a time: the short-range
stiffness brings K into it and takes G out (section 25.1), and the mass of the spindle and the strength of the Ia synapses
move G and hardly K (sections 25.2 and 25.5). This section looks for one combination that has both, by a rule written before
the runs, and says what is done if there is none.

**In short.** No combination serves. In 18 variants at −4.7 to −5.2 N·m from rest (seed 1), K enters the range only with a γ far above that of
whole muscle, and there no reflex gain is left (−2.6 to 0.2). G is inside its range in one variant, with no short-range stiffness and a
fusimotor drive, where K is 24. **The stiffness, the reflex gain and the clonus of the ankle are outside the validity of ReMoto.**

**These data are tuning.** K and G (2021a) and the M1 (2021b) choose the combination here, so an agreement with them is a
fit and not a validation. The latency of the stretch reflex took no part in the choice, because the gate tests it
(section 42.2).

#### What the sources say of the three parameters

`hillShortRangeStiffness` takes γ (the stiffness over the active force, per optimal length), the critical stretch δ (over the
optimal length) and the time constant τ of the reference length (section 25.1).

| parameter | value | source | measured in |
|---|---|---|---|
| γ | 280 | Getz, Cooke and Lehman (1998), as used by De Groote et al. (2017) | isolated muscle fibres, ramps |
| γ | 23.4; 24.1 ± 2.4 in the cross-validation, without the long extensor of the toes | Cui et al. (2008), [PMC2488157](https://pmc.ncbi.nlm.nih.gov/articles/PMC2488157/) | whole muscles of the leg of the cat at 100 Hz, a stretch of 2 mm at 100 mm/s, the tendon taken apart as a spring in series |
| δ | 0.0057 | Getz, Cooke and Lehman (1998), as used by De Groote et al. (2017) | isolated muscle fibres |
| δ | 0.005 to 0.012, rising with the velocity | de Vlugt et al. (2011), [doi:10.1016/j.jbiomech.2011.05.022](https://doi.org/10.1016/j.jbiomech.2011.05.022) | 8 people, active flexors of the wrist, 1.3 to 3.25 rad/s |
| τ | 29.5 ± 0.8 ms, the time to the end of the stiff phase, at every velocity | de Vlugt et al. (2011) | the same people |
| τ | 30 to 40 ms, the time after a stretch in which the stiffness comes back | Lin and Rymer (1993), abstract only, [doi:10.1152/jn.1993.70.3.997](https://doi.org/10.1152/jn.1993.70.3.997) | the soleus of the cat with no reflex |

- **The γ of 280 is that of a fibre; in whole muscles it is about 23, twelve times less.** The model of Cui et al. was
  then taken to people with no new fit. With a generic tendon it gives the stiffness of the elbow within about 30% of the measured one, at 7.5
  to 30% of the maximal force (Hu et al., 2011, 5 people, [PMC3075303](https://pmc.ncbi.nlm.nih.gov/articles/PMC3075303/)). Scaled to the triceps surae, its range holds nearly all the
  stiffnesses measured with ultrasound at 0 to 30% of the maximal force (Jakubowski et al., 2022, 7 people, [PMC10077951](https://pmc.ncbi.nlm.nih.gov/articles/PMC10077951/)).
- **A τ of 30 ms has an indirect support.** With a reference that follows the fibre in 30 ms, a stretch at a constant
  velocity comes near its ceiling in about that time whatever the velocity, which is what de Vlugt et al. measured in the
  wrist. Their record holds the first 40 ms, and says nothing of the force during a hold.
- **The 100 and 300 ms of section 25.1 have no source in active muscle,** and were left out.
- **The sources do not agree on the recovery.** In skinned fibres of the soleus of the rat at 22 °C the stiffness is at about 70% 1 ms
  after a stretch and comes back in about 0.3 s (Horslen et al., 2023, [PMC10560558](https://pmc.ncbi.nlm.nih.gov/articles/PMC10560558/)), against the 30 to 40 ms of the whole muscle of the
  cat. The option has one τ. No record was found, in people, of the torque of the ankle that falls during a hold with no
  reflex.

Three levels came from this:

| level | [γ, δ, τ in ms] | what it is | largest added force, over the active force |
|---|---|---|---|
| none | — | the option off | 0 |
| fibre | [280, 0.0057, 30] | the values of the option for an isolated fibre, with the τ that has a support | 160% |
| whole muscle | [23.4, 0.012, 30] | the γ of Cui et al., the largest δ seen in people, the τ of de Vlugt et al. | 28% |

#### The method

- **Scenario and identification.** `ankle-perturbations` (E18, the ankle profile), with the perturbation of section 25 for
  22 s. K and G are those of `parallel_cascade` with `center=True` over 4 to 22 s (section 25.6).
- **Torque.** The command is found again for each variant, so that the mean torque is −4.9 N·m from rest, that of the
  people. Rest is the passive torque with the ankle still at 0° and no command: −2.470 N·m, measured here in both
  scenarios, the same from 2 to 4 s and from 4 to 6 s. The parameters of the Hill muscles are the same in the two.
- **The rest of section 25 was wrong by 0.32 N·m.** Its −2.789 N·m was a mean from 1 to 3 s, which holds what is left of a
  burst at the start of the run (section 25, note of 2026-12-24). Stage B had started with it. The five variants already
  run at −7.689 N·m were set aside and run again at −7.370, and take no part in the choice.
- **What stays fixed.** The strength of the Ia synapses (`GMAX` 330) and their depression were tuned to the H reflex, and
  are not used here to move G. The chain fibre is on (`spindleChain` `"source"`), as in version 2 of the profile (section 6.1).
- **The depression was corrected on the way.** Stage A ran with 4500 ms and 1.7%, a pair fitted to a source that had been
  read the wrong way round (section 14.1). Stages B and C have the corrected one, 2500 ms and 7.5%. The rule below did not change.
- **Conditions.** Step 0.05 ms, engine `…-cmp1`; seeds 1 to 5 in stage A, seed 1 in stage B. AMD Ryzen 5
  7500X3D, Windows 11, Java 25.0.5.

#### The rule, written before the runs

The levels, the filter and the rule were written on 2026-12-24, before the first run of this section.

**Stage B, the screening.** Twelve variants with seed 1: the three levels of short-range stiffness, the spindle with and
without its mass, and a fusimotor drive (dynamic and static) of 0 and 0 or of 50 and 48 spikes/s. A variant goes on with K
from 60 to 105 and G from 4.0 to 18, the ranges of people widened by the spread between seeds. If more than three do, the
three nearest go on, by |K − 85.3| / 30.2 + |G − 7.46| / 12.2. If none does, one round of refinement is allowed, and only
one: up to six variants with values between the levels already run or inside the interval of a source.

**Stage C, the candidates.** One serves if, at the step of the scenario and at half of it:

1. the median K of seeds 1 to 5 is between 66.2 and 96.4 N·m/rad;
2. the median G is between 4.86 and 17.06 N·m·s/rad;
3. the median torque is within 0.5 N·m of −4.9 N·m from rest;
4. the M1 of the soleus over the 49 ramps of section 25.5 is between 3.3 and 24.7, the range of the people, with the torque
   before the ramps within 0.5 N·m of −2.99 N·m from rest.

Half the step counts as converged if the medians of K and G move by less than the spread between the seeds. Among those
that serve, in this order: values with a source before values that were fitted; fewer options on; the nearest to the medians of
the people; the dependence of the M1 on the velocity nearest to theirs, 0.09.

**If none serves,** the stiffness, the reflex gain and the clonus are declared outside the validity. Version 2 of the
profile then has the chain fibre on, the short-range stiffness off, the original mass of the spindle and the Ia synapses at 330.

**The clonus is not in the rule.** It is only recorded, whatever it gives.

#### Stage A: the base measured again

The two published scenarios, with the chain fibre off and on, at the command of each. Medians of seeds 1 to 5, with the
lowest and the highest seed; the torque is the mean from 4 to 22 s.

| scenario | chain fibre | command, spikes/s | torque, N·m | from rest, N·m | K, N·m/rad | G, N·m·s/rad |
|---|---|---|---|---|---|---|
| `legacy-ankle-perturbations` (E8) | off | 53 | −6.99 (−7.09 to −6.89) | −4.52 (−4.62 to −4.42) | 34.3 (29.9–38.2) | 18.7 (17.8–20.1) |
| the same | on | 53 | −10.64 (−10.66 to −10.41) | −8.17 (−8.19 to −7.94) | 48.7 (42.8–54.7) | 34.8 (33.2–36.5) |
| `ankle-perturbations` (E18) | off | 69.0283 | −6.99 (−7.12 to −6.79) | −4.52 (−4.65 to −4.32) | 26.0 (23.9–32.7) | 2.9 (2.5–3.7) |
| the same | on | 69.0283 | −8.05 (−8.11 to −7.85) | −5.58 (−5.64 to −5.38) | 31.9 (27.1–34.8) | 7.0 (6.7–7.1) |
| people at −5 N·m | | | | −4.91 | 85.3 (66.2–96.4) | 7.46 (4.86–17.06) |

- **The numbers of section 25.6 stand with five seeds.** Seed 1 of E8 and seeds 1 and 2 of E18 give the values of that
  section again. The stiffness is below that of every subject in the four rows.
- **The chain fibre adds torque at the same command:** 3.7 N·m in E8 and 1.1 N·m in E18. So the rows with it on are not at the
  torque of the people, and their K and G are not compared with those of the rows with it off. This is why the command is
  found again in each variant of stage B.

#### Stage B: the screening

Seed 1, the depression corrected, the command found for a torque of −7.370 N·m, −4.9 from rest.

| short-range stiffness | mass of the spindle | fusimotor drive | command, spikes/s | torque from rest, N·m | K | G |
|---|---|---|---|---|---|---|
| none | original | 0, 0 | 69.458 | −4.96 | 29.2 | 4.3 |
| none | original | 50, 48 | 67.026 | −4.96 | 24.1 | 5.9 |
| none | none | 0, 0 | 71.331 | −5.04 | 29.2 | 0.4 |
| none | none | 50, 48 | 66.959 | −4.67 | 31.9 | 3.2 |
| whole muscle | original | 0, 0 | 70.548 | −5.20 | 28.6 | 2.7 |
| whole muscle | original | 50, 48 | 67.468 | −4.88 | 33.2 | 2.9 |
| whole muscle | none | 0, 0 | 70.840 | −4.97 | 35.0 | −0.7 |
| whole muscle | none | 50, 48 | 67.226 | −4.72 | 31.4 | 2.4 |
| fibre | original | 0, 0 | 69.543 | −4.87 | 76.0 | −2.6 |
| fibre | original | 50, 48 | 67.205 | −5.06 | 78.1 | −0.7 |
| fibre | none | 0, 0 | 69.893 | −5.05 | 78.2 | −2.1 |
| fibre | none | 50, 48 | 66.975 | −5.03 | 78.4 | −1.7 |
| people | | | | −4.91 | 85.3 (66.2–96.4) | 7.46 (4.86–17.06) |

No variant goes on. K passes the filter in the four with the γ of a fibre, and G in the two with no short-range stiffness and the
mass of the spindle.

**The round of refinement,** chosen and written down after the table above and before its runs. All six have the original mass and
the fusimotor drive, which left the most G, and τ = 40 ms, the end of the interval of the sources. γ goes from 23.4 to 280, and δ up to
0.025, the largest that Rack and Westbury (1974) give for the cat, as cited by de Vlugt et al. (2011).

| γ | δ | command, spikes/s | torque from rest, N·m | K | G |
|---|---|---|---|---|---|
| 23.4 | 0.025 | 67.506 | −4.97 | 37.5 | 3.5 |
| 80 | 0.012 | 67.744 | −5.05 | 54.0 | 0.5 |
| 80 | 0.025 | 67.276 | −4.85 | 51.5 | 0.3 |
| 150 | 0.025 | 67.491 | −5.14 | 65.2 | 0.2 |
| 280 | 0.0057 | 66.518 | −4.85 | 84.9 | −0.9 |
| 280 | 0.025 | 67.113 | −5.12 | 89.2 | −1.2 |

- **None goes on, so none serves,** and there is no second round. With no candidate, stage C was not run: each variant has one
  seed and one step.
- **K and G pull against each other.** As γ rises K rises and G falls, and at γ = 80, with K still below the people, G is
  already below 1. A G within about ±2 is not a reflex (section 25.6).
- **The γ of whole muscle barely moves K:** 28.6 to 37.5, against 24.1 to 31.9 without it. The value with the best support in people is not the one that
  brings the stiffness of the ankle.
- **Without its mass the spindle gives less G here,** and not a G inside the range as in E8 (section 25.6). E8 has
  neither the profile nor the depression of the synapses.
- **Why G falls with the short-range stiffness:** with a stiffer fibre the tendon takes more of the stretch, and the spindle, in
  parallel with the fibre, reads less. It was a hypothesis here, and section 25.8 tests it.

#### The M1 and the clonus of the base

The base is the first row of stage B: the profile, the chain fibre on, the corrected depression, no short-range stiffness and the original
mass. Both are recorded, and nothing was chosen by them.

- **The M1 of the soleus over the 49 ramps** of section 25.5 rises 17.1 times the background, inside the range of the people (6.5, 3.3–24.7).
  It depends on the velocity far more than theirs: 0.68 ± 0.09 against 0.09 (−0.05 to 0.34). The torque before the ramps was −2.40 N·m
  from rest, 0.59 from the −2.99 aimed at, outside the tolerance of the rule. One set of ramps, seeds 1 to 7.
- **The clonus.** With the chain fibre on, `legacy-clonus` (E9) keeps it over the 6 s of the run, at 2.35 to 2.42 Hz with seeds 1 to 3, against
  5.4 ± 0.9 Hz (4.5–7.0) in the people of Wallace, Ross and Thomas (2012). `clonus` (E19), with the corrected depression too, gives one volley and the foot
  stops at 10.4°; as published it gives two (section 37.6).

#### What is chosen

By the last clause of the rule, **the stiffness, the reflex gain and the clonus of the ankle are outside the validity of the model.** Do not
take them from a scenario as those of people. For version 2 of the profile:

| option | in version 2 | why |
|---|---|---|
| `hillShortRangeStiffness` | off | with the γ of whole muscle K stays below the people; with that of a fibre the reflex goes away |
| `spindleMass` | the original | without it G is lower in the profile, and K stays far below the people |
| Ia→motoneuron synapses | `GMAX` 330, 2500 ms and 7.5% | tuned to the H reflex (section 14.1), and not moved here |
| `spindleChain` | `"source"` | section 6.1 |

This is what version 2 starts from, and the stiffness is open to a later test. The profile of today, the engine and the results of
the public scenarios do not change.

**What this does not show.**

- The three parameters of the short-range stiffness come from a cat, from the wrist and from isolated fibres. None was
  measured in the ankle of people.
- **The stiffness at rest, where part of what is missing is.** With no active force the option gives none. ReMoto has 15.6 N·m/rad
  (section 25.6), against 51.6 (32.0–80.1) in these people at 0 N·m, who were not fully at rest, and about 30 and 41 in
  the relaxed ankle of two other samples (Zhang et al., 2013; Mirbagheri et al., 2008; read off their figures). The model has four muscles, and with the
  angle imposed no other tissue of the joint. A passive stiffness of the joint was not among the options of this section; section
  25.8 looks at it.
- **The range is that of one sample,** 10 subjects at one torque. Two others give less near it: about 56 N·m/rad at 4 N·m (Zhang et al.,
  2013) and 61 ± 8 at 5, the reflex included (Jakubowski et al., 2024). Every variant with a γ below 80 is below these too.
- One seed for each variant. Over five seeds K moves by 9 and G by 1.2 in E18 (stage A), less than what the two are short of here.

No default of the model was changed.

### 25.8 A passive stiffness of the joint, and where the reflex goes with a stiff fibre

**What is asked (issue #214).** Section 25.7 left two things open. At rest ReMoto has a third to a half of the stiffness of people,
and with the angle imposed it has no tissue of the joint besides the four muscles: should it have a passive spring there? And why does the
reflex gain go away when the short-range stiffness brings K to the people? The rules of the two tests were written on 2026-12-24, before their runs.

**In short.** No spring is added. In a slow movement the relaxed ankle of ReMoto is already as stiff at 0° as that of people, 16.5 against 23.6 ± 7.3 in men
and 18.1 ± 4.6 N·m/rad in women, and no source was found that separates the joint from the muscles. What is missing at rest belongs to small movements. The
reflex goes because the spindle is stretched less: with the γ of a fibre the muscle fibre takes 0.30 of the velocity it took, and the Ia rate rises 0.45 as much.

#### The passive stiffness

**What the sources say.** All of them are of relaxed people.

| source | people and position | movement | stiffness, N·m/rad, mean ± SD |
|---|---|---|---|
| Riemann et al. (2001), [PMC155431](https://pmc.ncbi.nlm.nih.gov/articles/PMC155431/), table 3 | 12 women and 12 men of 18 to 30 years, 23 analysed; prone, knee straight; silent EMG | 5°/s, from −23 to 13° | at −10°, 0.2 ± 3.3 in men and −0.2 ± 1.9 in women; at 0°, 23.6 ± 7.3 and 18.1 ± 4.6; at +10°, 75.4 ± 17.5 and 55.7 ± 12.4 |
| Loram, Maganaris and Lakie (2007), [PMC2277155](https://pmc.ncbi.nlm.nih.gov/articles/PMC2277155/) | 10 people strapped upright; one leg | slow ramps of 0.03 to 7° | from 321 ± 80 at 0.03° to 57 ± 23 at 7° |
| Zhang et al. (2013); Mirbagheri et al. (2008) | 36 and 11 people, seated | small and fast, about 1.5° | about 30 and 41 at 0°, read off the figures |

- **No source was found that measures, in people, the part of the joint apart from the muscles.** Riemann et al. looked for one and say they
  found none. The difference between a total and the muscles of the model is not a measure of it.
- **The stiffness of a relaxed ankle depends on the size of the movement.** In Loram et al. it falls more than five times from 0.03 to 7°. They
  place the short-range part in the muscle itself, not in the joint ([PMC2277144](https://pmc.ncbi.nlm.nih.gov/articles/PMC2277144/)).

**ReMoto in the protocol of Riemann et al.** `legacy-ankle-impedance` (the Hill muscles, no command, the Ia afferents off) with the
angle held at −23° for 2 s and then taken to 13° at 5°/s, the knee at 0°. The stiffness is the slope of a polynomial of the fourth degree
fitted from −20 to 10°, as in the source. By the rule, a point reproduces if it lies between the mean of the women less one SD and the
mean of the men plus one SD. No motoneuron fires. Seed 1; steps of 0.05 and 0.025 ms give the same values.

| angle | ReMoto | range of the rule |
|---|---|---|
| −10° | 8.7 | −2.1 to 3.5 |
| 0° | 16.5 | 13.5 to 30.9 |
| +10° | 34.8 | 43.3 to 92.9 |

- **At 0° it reproduces; the curve is too flat.** The model is too stiff in plantar flexion and too soft in dorsiflexion. A spring of one stiffness would not
  bend the curve, and makes −10° worse. The 15 to 36 N·m/rad missing under small and fast perturbations (30 to 52 in people, against 15.6) would
  take the slow stiffness at 0° to 32 to 53, above the range.
- **The two slow sources differ.** From −1.5 to 5.5° ReMoto has about 20 N·m/rad on average, below the 46 ± 17 of the long range in Loram et al.
- **The knee at 90° could not be compared.** Riemann et al. have it too, but with the angle imposed the gastrocnemii of the model have a geometry only at 0°.
- **The fibre takes too much of a slow stretch.** From −20 to 10° it takes 73% of the lengthening of the medial gastrocnemius and 76% of that of the lateral. In the relaxed
  gastrocnemius of 9 people it took 36 ± 4% (SEM), over their whole range of motion ([Hoang et al., 2005](https://media.isbweb.org/images/conf/2005/abstracts/0218.pdf), an abstract).

**Would a spring bring K and G together?** No, by arithmetic, with no run. With the angle imposed, a linear spring of the joint adds its stiffness to K and
nothing to the reflex. Of the 18 variants of section 25.7 only one has G in the range, with K at 24.1. Even with the 36 N·m/rad K is 60, below the 66.2 of the
least stiff subject. So the option was not put in the engine.

#### What the spindle reads

**The runs.** `ankle-perturbations` with the chain fibre on and the depression of 2500 ms and 7.5%, no fusimotor drive and the
original mass, for 10 s; three levels of short-range stiffness (section 25.7), each in two ways. In closed loop, with the command of section 25.7. In open
loop, with the Ia synapses on the motoneurons of the triceps surae at zero and the command at 72 spikes/s in all. The steps
are the 15 dorsiflexions of the perturbation whose peak velocity is above half of the largest. Soleus, mean of the 15; seed 1, step 0.05 ms.

**The rule.** The hypothesis is that the stiff fibre leaves the stretch to the tendon and the spindle reads less. It holds if, with the γ of a fibre, the peak velocity
of the fibre and the rise of the Ia rate fall to 0.7 or less of those without the option, in both loops. It fails if the Ia rate stays above 0.9.

| short-range stiffness | loop | torque from rest, N·m | peak velocity of the muscle–tendon, mm/s | of the fibre, mm/s | rise of the Ia rate, spikes/s | extra spikes of the motoneurons, 30 to 110 ms |
|---|---|---|---|---|---|---|
| none | open | −4.15 | 88.2 | 47.7 | 55.8 | 2 ± 6 |
| whole muscle | open | −4.19 | 88.2 | 39.5 (0.83) | 49.3 (0.88) | −1 ± 7 |
| fibre | open | −4.79 | 88.2 | 14.2 (0.30) | 23.8 (0.43) | −14 ± 4 |
| none | closed | −4.72 | 88.2 | 48.6 | 51.6 | 86 ± 6 |
| whole muscle | closed | −4.96 | 88.2 | 40.0 (0.82) | 44.7 (0.87) | 71 ± 9 (0.83) |
| fibre | closed | −4.54 | 88.2 | 14.8 (0.30) | 23.1 (0.45) | 28 ± 8 (0.33) |

In brackets, the ratio to the row with no short-range stiffness in the same loop; ± is the standard error of the 15 steps.

- **The hypothesis holds,** in both loops and also in the gastrocnemii, where the fibre falls to 0.38 to 0.41 and the Ia rate to 0.48 to 0.55. The muscle–tendon is stretched the
  same; the loss is before the spindle, and is not in the synapse or in the motoneuron.
- **It is there with the reflex cut,** so it is mechanical and not a product of the loop.
- **The γ of whole muscle takes little,** as it gives little stiffness.
- **It does not explain all of G.** G goes from 4.3 to −2.6, and the reflex spikes to a third. What takes the identified G below zero was not looked for.

**What it means.** In this model one fibre carries the stiffness and stretches the spindle, so the option trades one for the other. People have both: something here
is missing between the fibre and the spindle, or in the gain of the spindle, and these runs do not say which.

#### What version 2 of the profile takes from here

Nothing new. The table of section 25.7 stands: no short-range stiffness and no spring, and **the stiffness, the reflex gain and the clonus of the ankle stay outside the
validity.** The engine, the profile of today and the results of the public scenarios do not change.

**What this does not show.** One seed in the test of the spindle. A short-range stiffness of the relaxed muscle, which is what Loram et al. describe, is not in the model:
`hillShortRangeStiffness` follows the active force and gives nothing at rest. By the test above it would also take stretch from the spindle.

### 25.9 The stiffness and the reflex gain measured again on the engine of release 4.14.0

**Why** (issue #237, 2026-12-29). Sections 25 to 25.7 ran on engines before the correction of the force-velocity relation of the Hill type muscle (`hfv1`, section 7). The runs behind the rows of the validity matrix were made once more on the engine of release 4.14.0 (`exp1`),
with the same seeds and step and the same commands (found again for the same torque in the 18 combinations), and the identification of section 25.6 with the mean of the torque taken out. The tables of the earlier sections stay as the record of their engines.

| variant | command, spikes/s | torque from rest, N·m | K, N·m/rad | G, N·m·s/rad | before: K, G |
|---|---|---|---|---|---|
| `legacy-ankle-perturbations` (E8), seeds 1 to 5 | 53 | −4.9 (−5.1 to −4.8) | 30.2 (27.6 to 34.2) | 21.9 (21.1 to 22.8) | 34.3, 18.7 |
| short-range stiffness, τ = 30 ms | 62 | −4.8 | 84.8 | −2.3 | 82.4, −1.8 |
| the same, 100 ms | 62 | −5.2 | 116.6 | 0.5 | 109.2, 0.5 |
| the same, 300 ms | 62 | −5.2 | 135.3 | 2.6 | 121.1, 2.7 |
| Ia synapses × 0.55 | 66.1 | −4.9 | 26.6 | 6.6 | 25.5, 6.5 |
| Ia synapses × 0.5, seeds 1 and 2 | 67 | −4.7 (−4.9 to −4.6) | 24.0 (21.9 to 26.0) | 6.1 (5.9 to 6.2) | 30.5, 4.3 |
| Ia synapses × 0.25 | 70.5 | −4.7 | 25.6 | −0.9 | 27.7, −0.6 |
| without the mass of the spindle, seeds 1 to 3 | 64 | −5.1 (−5.4 to −5.1) | 28.4 (27.5 to 28.7) | 6.8 (5.2 to 7.0) | 27.4, 5.8 |
| `ankle-perturbations` (E18), seeds 1 to 5 | 69.0283 | −4.4 (−4.6 to −4.3) | 25.2 (17.3 to 28.5) | 4.0 (2.9 to 4.5) | 26.0, 2.9 |
| people at −5 N·m | | −4.91 | 85.3 (66.2–96.4) | 7.46 (4.86–17.06) | |

In the rows with more than one seed, the median and, in parentheses, the lowest and the highest seed. *Before* is what sections 25.6 and 25.7 give; the short-range stiffness was there interpolated to the torque of E8. At rest K is 15.5 with the option and without it, and G is 0.04 to 0.08.

The 18 combinations of section 25.7, seed 1, by the short-range stiffness, the mass of the spindle and the fusimotor drive (dynamic and static) or, in the round of refinement, by γ and δ:

| variant | command, spikes/s | torque from rest, N·m | K, N·m/rad | G, N·m·s/rad | before: K, G |
|---|---|---|---|---|---|
| none, original mass, 0 and 0 | 69.56 | −5.1 | 22.0 | 6.5 | 29.2, 4.3 |
| none, original mass, 50 and 48 | 67.32 | −4.9 | 26.1 | 6.0 | 24.1, 5.9 |
| none, no mass, 0 and 0 | 71.37 | −4.9 | 28.9 | 1.9 | 29.2, 0.4 |
| none, no mass, 50 and 48 | 67.64 | −4.9 | 27.4 | 5.0 | 31.9, 3.2 |
| whole muscle, original mass, 0 and 0 | 70.48 | −5.0 | 30.2 | 3.2 | 28.6, 2.7 |
| whole muscle, original mass, 50 and 48 | 67.95 | −5.1 | 34.6 | 4.1 | 33.2, 2.9 |
| whole muscle, no mass, 0 and 0 | 71.06 | −4.9 | 34.0 | 0.5 | 35.0, −0.7 |
| whole muscle, no mass, 50 and 48 | 67.43 | −4.9 | 43.9 | 2.8 | 31.4, 2.4 |
| fibre, original mass, 0 and 0 | 69.69 | −4.8 | 78.1 | −1.7 | 76.0, −2.6 |
| fibre, original mass, 50 and 48 | 67.04 | −4.8 | 77.5 | −1.6 | 78.1, −0.7 |
| fibre, no mass, 0 and 0 | 70.40 | −5.2 | 80.2 | −1.3 | 78.2, −2.1 |
| fibre, no mass, 50 and 48 | 66.87 | −4.7 | 79.5 | −2.1 | 78.4, −1.7 |
| γ 23.4, δ 0.025 | 67.73 | −5.0 | 36.4 | 4.0 | 37.5, 3.5 |
| γ 80, δ 0.012 | 68.08 | −5.1 | 49.8 | 2.0 | 54.0, 0.5 |
| γ 80, δ 0.025 | 67.96 | −5.1 | 51.9 | 1.6 | 51.5, 0.3 |
| γ 150, δ 0.025 | 67.88 | −5.2 | 68.4 | 0.8 | 65.2, 0.2 |
| γ 280, δ 0.0057 | 67.62 | −5.2 | 90.8 | −0.6 | 84.9, −0.9 |
| γ 280, δ 0.025 | 66.84 | −4.9 | 88.1 | −0.3 | 89.2, −1.2 |

- **One verdict of the matrix changes:** with the Ia synapses at half strength G is inside the range of people in the two seeds, and no longer just below it. K stays below every subject.
- **The others stand.** The stiffness of the two scenarios is below every subject, the reflex gain of E8 above every one and that of E18 below every one.
- **No combination has both.** With K inside the range, at 68.4 to 90.8 N·m/rad, G is −2.1 to 0.8; with G inside, at 5.0 to 6.5 N·m·s/rad, K is 22.0 to 27.4. So the loop of the stretch reflex stays outside the validity of the model.

**The ramps and the pulses.** The same 49 ramps in each of the twelve trials and the pulses of the identification, by the rules of sections 25.3 and 25.4. The size is what the EMG rises above the background, in times of it.

| measure | people, median (range) | now | before |
|---|---|---|---|
| ramps, M1 of the soleus | 6.5 (3.3–24.7) | 33.7 | 32.4 |
| ramps, M2 of the soleus | 3.02 (1.30–6.23) | 1.28 | 1.09 |
| with the group II afferents, M2 of the soleus | 3.02 (1.30–6.23) | 3.9 | 11.7 |
| the same, medial gastrocnemius | 1.24 (0.06–3.06) | 12.7 | 18.6 |
| the same, lateral gastrocnemius | 1.91 (0.70–3.94) | 21.9 | 26.9 |
| pulses, M1 of the soleus, seeds 1 to 3 | 9.1 (3.4–26.7) | 31.6 | 29.5 |

- **With the group II afferents the M2 of the soleus is now of the size of that of people,** about a third of what it was, when it was above every subject. The paragraph below says why. In the two gastrocnemii it stays above every subject, and in the soleus it still depends on the acceleration, the velocity and the duration of the ramp in another way than theirs.
- **The M1 stays too large and too late,** and depends too much on the velocity. The M2 of the soleus without the group II afferents is just below the lowest subject.

**Why the M2 of the group II afferents changed so much.** The lines of the table without those afferents move by less than 20%.

- **The runs are the same ones.** The scenario, field by field, differs from that of section 25.4 only in the rule of the persistent calcium current, now written in the file, and in the noise of the filtered EMG, which these measures do not use. The synapses of the group II afferents, the twelve trials, their seeds, the
  background (the 40 ms before each ramp) and the window of M2 are the same.
- **It is the M2 that falls, and not the background that rises.** The motoneurons of the soleus fire 1.91 spikes/s each before the first ramp, and 1.96 before; the M1, over the same background, is 33.0 times it, and 30.1 before. The ranges of the twelve trials do not meet: 3.0 to 4.4 now, 9.1 to 14.6 before.
- **It is not the input.** The interneurons gII fire more than before over the ramps, 0.66 spikes/s each against 0.47.
- **The likely cause is a correction of the engine,** `sqo2` (section 21.5, issue #172, 2026-12-21, one day after those runs). The interneurons reach the motoneurons through a delay of 5 ms and the other synapses of the dendrite through 0.3 ms. Before the correction the spikes through the short delay waited for one of an interneuron and
  started together with it, so the conductances added up at one instant. The burst now comes about 5 ms earlier, is lower and shorter, and only the runs with the interneurons on change so. It is a hypothesis: no run of the ramps was made with and without that correction alone.

## 28. Ankle clonus: the oscillation of the stretch reflex

**In people.** Clonus of the ankle is a rhythmic contraction of the triceps surae that a quick
dorsiflexion starts and that goes on while the examiner keeps the foot up. Wallace, Ross and Thomas
(2012, J Neurotrauma 29:915, doi:10.1089/neu.2010.1549) recorded it in 14 people with a chronic
cervical spinal cord injury: the soleus beats at 5.4 ± 0.9 Hz (4.5 to 7.0 Hz), counted on the bursts
of its EMG, and the ankle swings 10 ± 3° (published values). The frequency falls as the path of the
reflex lengthens (r = 0.97 in 5 people), which points to the loop of the stretch reflex. Two readings
of the mechanism are in the literature: the loop itself, with its long delay and an excitable pool of
motoneurons (Hidler and Rymer, 1999, IEEE Trans Rehabil Eng 7:327), and a central oscillator that the
stretch only starts (Beres-Jones et al., 2003, Exp Brain Res 149:222; not read here). ReMoto has the
loop and no central oscillator, so the question of issue #109 is whether the loop alone, with the
spindle, the Hill muscle and a free joint, sustains the oscillation.

**What the model needed: the joint of the position task as an option (engine `jnt1`).** The joint
of the position task is that of Maurer and Peterka (2005) in the original: a stiffness of
320 N·m/rad, a viscosity of 1.1 N·m·s/rad and an inertia of 0.0072 kg·m² (the foot, 2.01 kg at
0.052 m), and nothing but the muscles and the load can move the foot. Two keys of the settings change
that, and without them the joint is the original, bit for bit (the 40 ms of the public scenarios and
the 12 s of `legacy-position-task`, `PositionTaskAnkleTest` and `PositionJointOptionTest`):

- `jointTorqueSignal`, an external torque on the foot in N·m, positive into dorsiflexion, with the
  shapes of the other signals. It enters the equation of the foot from 1 s on, when the angle starts
  to be integrated.
- `positionJoint`, the `stiffness`, the `viscosity` and the `inertia` of the joint; a field left out
  keeps its value.

The joint of the original is stiffer than the ankle of people. The identification of section 25
gives the relaxed ankle of 10 people an intrinsic stiffness of 51.6 (31.9–79.9) N·m/rad and an
inertia of 0.020 kg·m², the foot with the plate, against 18.1 N·m/rad for the Hill muscles of E8 at
rest. With 320 N·m/rad for the joint alone, the foot of the position task is about six times as stiff
as that of people. The scenario takes 20 N·m/rad for the joint, which with the muscles is of the
order of people at rest (the muscles of S0 were not identified here; the static torque below gives
them about 16 N·m/rad), and the inertia of people. The viscosity stays at 1.1 N·m·s/rad.

**The scenario (E9, `legacy-clonus`).** It is `legacy-position-task` with five changes:

- **At rest.** The CM_ext tract is off, so there is no descending command; the fusimotor drive stays
  at 50 and 48 spikes/s.
- **The joint.** `positionJoint` gives a stiffness of 20 N·m/rad and an inertia of 0.02 kg·m²; the
  viscosity is that of the original. The foot starts at 7.3°, where this joint and the load of
  1.2 N·m keep it: it is still at 7.287° from 1.5 to 2 s, and no motoneuron fires from 1 to 2 s.
- **The push.** `jointTorqueSignal` gives 6 N·m for 40 ms at 2 s and 2 N·m from 2.04 s to the end.
  The push takes the foot to 13.26° in 53 ms; the held torque alone would keep it at 10.44°, 3.15°
  above rest, a static stiffness of 36.4 N·m/rad, of which 20 are the joint.
- **The gain of the reflex.** The Ia afferents of the triceps reach its motoneurons with 0.6 µS:
  the GMAX of the `AF Ia-MN *` rows from SOL, MG and LG to SOL, MG and LG is 600 in place of 300. That
  is twice the gain of S0 in ReMoto_AIDP, and the gain of configuration 24 (E8 and
  `legacy-position-task-ia`).
- **The duration** is 6 s.

**The measures.** They are taken on the angle (`articulacao-angulo`) and on the spikes of the somas
of the soleus (`disparos-soma-SOL`):

- **A cycle** goes from one maximum of the angle, smoothed over 5 ms, to the next, from 3 s to the end.
- **In each cycle:** the period; the excursion from peak to peak; the spikes of the soleus; the
  duration of the burst, from 10 to 90% of its spikes; and the time from the start of the burst (10%
  of its spikes) to the peak of the muscle torque within the next 400 ms. Each is the mean ± SD over
  the cycles.
- **Before the push:** the angle from 1.5 to 2 s, and the spikes of the four pools from 1 to 2 s.

Every run here uses seed 1 and a step of 0.05 ms unless said otherwise, with engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1`.
The machine is an Intel Core i5-10210U with Windows 11 and Java 25.0.2. The manifests of the runs say
`srs1`: they were made with the code of `jnt1` before its name entered the version. The outputs of E9
are those that `jnt1` gives, 199 of 200 by their SHA-256; the other is `catalogo`, the list of outputs.

**The foot of E9 oscillates for as long as the torque is held.**

| run | cycles | period, ms (Hz) | peak to peak, ° | spikes of the soleus per burst | burst, ms | start of the burst to the peak of the torque, ms |
|---|---|---|---|---|---|---|
| E9, 6 s | 7 | 406.8 ± 6.0 (2.46) | 2.9 ± 0.2 | 286 ± 14 | 70 ± 4 | 250 ± 12 |
| E9 run for 10 s | 16 | 409.0 ± 6.2 (2.44) | 2.8 ± 0.3 | 292 ± 17 | 73 ± 8 | 257 ± 8 |
| the same, seed 2 | 16 | 414.2 ± 10.8 (2.41) | 3.1 ± 0.7 | 305 ± 28 | 73 ± 8 | 264 ± 11 |
| E9, step 0.025 ms, 6 s | 7 | 409.2 ± 12.0 (2.44) | 2.8 ± 0.6 | 279 ± 45 | 77 ± 7 | 246 ± 26 |
| E9, step 0.025 ms, 10 s | 16 | 407.6 ± 10.9 (2.45) | 2.5 ± 0.7 | 272 ± 43 | 77 ± 7 | 253 ± 13 |

The run of 6 s is the run of 10 s cut at 6 s. The outputs that do not depend on the duration, 196 of
200, are the same line for line. The four exceptions are the processed EMG of the MG and the SOL and
two tables, which are normalized or summed over the run.

**How one cycle goes.** The first burst, in the push, is the largest: 592 spikes from 2.0 to 2.4 s.
Within two cycles the cycle settles to its rhythm. In the cycle that starts at 3.24 s, for instance:

- the burst starts about 75 ms after the foot turns into dorsiflexion, while the foot is still going up;
- its torque peaks about 250 ms after the start of the burst and turns the foot down;
- as that torque decays, the held 2 N·m bring the foot back up, and the stretch fires the next burst.

**The oscillation is not numerical.** At half the step the period is the same within 1%, the
excursion is within the spread of the cycles, and the cycle lasts the 10 s as well. That is the test
of issue #81.

**One change at a time.** Each row is E9 for 6 s with the one change it names, at seed 1.

| change from E9 | before the push | after the push |
|---|---|---|
| Ia→motoneuron 0.3 µS (S0) | still | 29 spikes of the soleus in the push and none after; the foot rests at 10.44° |
| Ia→motoneuron 0.45 µS (×1.5) | still | a burst of 363 spikes in the push and one of about 95; no spike after about 2.6 s, and the foot comes to rest at 10.44° |
| Ia→motoneuron 0.75 µS (×2.5), 10 s | the soleus fires (599 spikes of motoneurons from 1 to 2 s) and the foot oscillates, 5.7° from peak to peak from 1.5 to 2 s | 435.1 ± 9.3 ms (2.30 Hz), 6.7 ± 0.8° |
| Ia→motoneuron 0.9 µS (×3), 5 s | the same, 1051 spikes and 7.5° | 457.7 ± 10.2 ms (2.19 Hz), 10.3 ± 0.8° (4 cycles); without the push, 452.8 ± 12.4 ms and 7.8 ± 0.9° |
| `gammaCa` 0.3, the persistent current of the dendrite, with the rule `"original"` (section 17.2) | the soleus fires (756) and the foot oscillates (5.4°) | 419.7 ± 5.1 ms (2.38 Hz), 6.3 ± 0.5° |
| `gammaCa` 0.3 with 0.45 µS | still | sustained: 402.3 ± 9.5 ms (2.49 Hz), 3.4 ± 0.4° |
| reciprocal Ia inhibition: the IaIn of IN_ext and IN_flex on | still | sustained: 423.6 ± 4.4 ms (2.36 Hz), 3.2 ± 0.4° |
| presynaptic inhibition of the Ia terminals on SOL, MG and LG from `TA:Ia`, gain 0.1, latency 20 ms, τ 100 ms | still | 414 spikes in the push and 6 after 3 s; rest at 10.44° |
| the same with gain 0.3 | still | no spike; rest at 10.44° |
| the push without the held torque | still | after the burst of the push, two smaller bursts, 426 and 439 ms apart (164 and 100 spikes in their cycles), then 5 spikes; rest at 7.29° from about 3.8 s |
| the held torque without the push: a step of 2 N·m | still | sustained: 400.7 ± 9.1 ms (2.50 Hz), 2.3 ± 0.3° |
| inertia 0.0072 kg·m², the original | still | sustained: 411.7 ± 11.4 ms (2.43 Hz), 2.9 ± 0.4° |
| stiffness 60 N·m/rad, from 2.4° (rest at 3.37°) | still | one burst of 438 spikes; rest at 4.92° |
| the joint of the original, 320 N·m/rad and 0.0072 kg·m², from 0.5° (rest at 0.74°) | still | the push moves the foot 1.3° and fires nothing; rest at 1.08° |
| the same, with the push scaled to the stretch of E9: 34 N·m for 40 ms, then 18.5 N·m | still | a stretch of 6.8° and one burst of 814 spikes, whose torque reaches −27.5 N·m and turns the foot to −1.41°; rest at 3.92° |
| the activation of the original in the Hill muscle (no `hillActivation`) | still | 591 spikes in the push and 38 after 3 s; rest at 10.44° |
| the same with 0.75 µS | 90 spikes of motoneurons from 1 to 2 s | 848 spikes in the push and 693 after 3 s; the foot comes to rest near 10.4° |
| the same with 0.9 µS | 399 spikes, 1.0° | small, irregular cycles: 337.7 ± 49.1 ms (2.96 Hz), 0.9 ± 0.3° |
| the twitches of the triceps 0.6 times as long (the times to peak and to half relaxation of `motorUnitRaikova` in SOL, MG and LG) | still | sustained: 279.1 ± 3.8 ms (3.58 Hz), 3.7 ± 0.5°; the burst lasts 56 ± 4 ms |
| the same with 0.75 µS | the soleus fires (1478) and the foot oscillates (4.1°) | 290.9 ± 3.1 ms (3.44 Hz), 6.7 ± 0.4°; the torque peaks 179 ± 3 ms after the start of the burst |

**What the runs show.**

- **The loop alone sustains the oscillation, in a window of gain.** With the joint near the
  stiffness of people and the triceps at rest, the stretch reflex turns a quick stretch into bursts
  that do not decay while the foot is held up. There is no central oscillator in the model, so this
  is clonus by the loop, as Hidler and Rymer (1999) explain it. At 0.45 µS the cycle decays in two
  bursts, and at 0.6 µS it is sustained. From 0.75 µS the soleus fires before the push and the foot
  oscillates with no push at all, which is a tremor of the model rather than clonus.
- **The persistent current of the dendrite lowers the gain that is needed.** Hidler and Rymer place
  the excitability of the pool here. With `gammaCa` 0.3, 0.45 µS sustains the cycle, and 0.6 µS makes
  the soleus fire at rest.
- **The presynaptic inhibition removes the oscillation; the reciprocal inhibition does not.**
  - Both take the Ia of the TA as their source here. With the fusimotor drive of S0, those Ia fire at
    about 19 spikes/s at rest, so the presynaptic inhibition is mostly tonic.
  - At steady state the inhibition removes about gain × rate × τ of the release: 19% with a gain of
    0.1 and 57% with 0.3. That takes the effective gain to about 0.49 and 0.26 µS, below the 0.6 µS
    that sustains the cycle and near or under the 0.45 µS at which it decays.
  - The IaIn of IN_ext inhibit the triceps when the Ia of the TA fire, that is when the TA is
    stretched as the foot goes down. That is out of phase with the bursts of the soleus, which may
    be why the cycle stays. This reading was not tested.
- **The held torque sustains the cycle; the push only starts it.** This is the order of the clinical
  test. Without the hold, the foot goes back to its angle of rest and each return stretches the
  soleus less than the one before. With the hold alone, its step of 2 N·m is stretch enough to start
  the cycle.
- **The stiff joint of the original removes the oscillation, even with the same stretch.** With
  320 N·m/rad, the torque of one burst moves the foot about nine times less than with 20 N·m/rad
  (a static stiffness of about 336 N·m/rad, if the muscles and the load add the 16 N·m/rad they add
  to 20, against 36.4), and one burst is all there is. With 60 N·m/rad there is also one burst. The inertia does not matter.
- **The frequency is half that of people, and the twitches set most of it.**
  - With the twitches of S0, every run that sustains the cycle beats at 2.2 to 2.5 Hz, against
    5.4 ± 0.9 Hz (4.5–7.0) in Wallace et al. (2012).
  - The excursion near the threshold, 2.3 to 3.4°, is a third of their 10 ± 3°. At 0.9 µS it is
    10.3°, theirs, but there the foot already oscillates before the push.
  - The period is about the time from the start of a burst to the peak of its torque, 250 ms, plus
    the return of the foot. The S units of the soleus of S0 have twitches with a time to peak of 170
    to 140 ms and a half relaxation of 310 to 260 ms (`motorUnitRaikova`, from ReMoto_AIDP). The half
    relaxation counts from the start of the twitch (`RaikovaMuscle`): 140 to 120 ms after the peak.
  - With those times 0.6 times as long in the triceps, the torque peaks 180 to 190 ms after the start
    of the burst, and the cycle beats at 3.4 to 3.6 Hz. The period falls by 31 to 33%, less than the
    40% of the twitches; the part that does not shorten would be the delays of the loop, which were
    not measured apart.
  - The activation of the original in the Hill muscle also shortens the period, to 338 ms, but it
    needs 0.9 µS and its cycles are small and irregular.
  - No twitch tried here brings the clonus to the frequency of people, and shorter ones would not be
    those of people. The contraction time of the human soleus is 156.5 ± 14.7 ms (Vandervoort and
    McComas, 1983, Eur J Appl Physiol 51:435, doi:10.1007/BF00429079; the abstract, the evoked twitch
    of the whole muscle), near that of the S units of S0. The line through the two points above asks
    for twitches 0.3 times as long to reach 5.4 Hz, 43 to 52 ms to the peak in the S units: an
    extrapolation, not a measure. Section 28.1 varies the gain, the stiffness and the viscosity
    together, with the twitch of the whole muscle in the range of people (issue #157).

**What the scenario does not have.**

- The push is a torque, not a hand that follows the foot. Its 6 N·m for 40 ms and the 2 N·m held have
  no source: they were chosen to stretch the triceps quickly and keep it stretched, as the test does.
- The stiffness of 20 N·m/rad was chosen, not identified, and the muscles of S0 were not identified.
- The gain of 0.6 µS is that of configuration 24, not a measure of people with clonus.
- The variations were run with one seed.

No default of the model was changed: without the two keys the joint is the original, and the
other public scenarios keep their references.

### 28.1 The twitch of the whole muscle, and the gain, the stiffness and the viscosity together

**What is asked (issue #157).** The clonus of E9 is sustained and beats at less than half the frequency
of people. Section 28 varied one thing at a time and left two things open: whether the twitches of the
model are those of people, the same thing measured on both sides, and whether the gain, the stiffness
and the viscosity together bring the cycle to 4.5–7 Hz.

**The twitch of the whole muscle.** One pulse to the tibial nerve above every threshold (60 mA for
1 ms), in the muscles of E9 with the ankle held still, the synapses of the Ia afferents on the
motoneurons off and no fusimotor drive, so that no reflex adds to it (seed 1, step 0.05 ms). The torque
of each muscle is the force of its tendon times its moment arm. The contraction time goes from 2% of
the peak to the peak; the half relaxation from the peak to half of it.

| muscle | torque, N·m | contraction, ms | half relaxation, ms | people: contraction, ms |
|---|---|---|---|---|
| soleus, 0° | 42.3 | 139.0 | 131.5 | 156.5 ± 14.7 |
| medial gastrocnemius, 0° | 8.6 | 79.5 | 73.0 | 113.7 ± 19.6 |
| lateral gastrocnemius, 0° | 3.9 | 70.5 | 76.0 | 100.0 ± 10.8 |
| triceps, 0° | 49.7 | 118.5 | 145.0 | 112.4 ± 11.1; half relaxation 99.6 ± 14.4 |
| triceps, 7.3°, the angle of rest of E9 | 51.5 | 124.5 | 148.5 | |

The people are the values of the abstracts of Vandervoort and McComas (1983, doi:10.1007/BF00429079),
each muscle, and of Sale et al. (1982, J Appl Physiol 52:1636, doi:10.1152/jappl.1982.52.6.1636), the
triceps; neither was read in full, so the angle of the ankle and how the times were taken are not
compared here.

- **The contraction times are near those of people:** the triceps inside one standard deviation, the
  soleus 1.2 below, and the two gastrocnemii faster, by 1.7 and 2.7.
- **The relaxation of the triceps is too slow:** 145 ms against 99.6 ± 14.4, three standard
  deviations.
- **With the time from the peak to half relaxation 0.6 times as long** in every unit of the triceps
  (`motorUnitRaikova`, the times to the peak kept), the triceps relaxes in 91.5 ms, inside the people,
  and its contraction time is 120.5. The torque falls to 41.3 N·m. This is the twitch of the map below.

**The map.** E9 with the twitches above, and the gain of the Ia afferents on the motoneurons of the
triceps, the stiffness and the viscosity of the joint varied together:

- gain 0.6 and 0.9 µS at a stiffness of 20 N·m/rad, 0.9 and 1.35 at 40, 1.35 and 2.0 at 80, so that
  each stiffness has a gain near the threshold of the cycle and one above it;
- viscosity 0.3, 1.1 (that of E9) and 2.2 N·m·s/rad;
- with the muscles, the joint is 36, 56 and 96 N·m/rad. The relaxed ankle of people is 51.6
  (31.9–79.9) N·m/rad against small perturbations (section 25), and 14 and 31 N·m/rad against slow
  rotations of several degrees in controls and in people after a stroke, with a viscosity of 0.69
  and 1.14 N·m·s/rad (de Vlugt et al., 2010, J Neuroeng Rehabil 7:35, PMC2927906, at 3° of
  dorsiflexion);
- the foot rests where the joint and the load keep it, 7.3°, and the push and the held torque are
  scaled by the stiffness of the joint and the muscles together, so that the muscle gets the same
  static stretch at every stiffness.

Seed 1, step 0.05 ms, 5 s; the measures of section 28 from 3 s to the end. Each cell is the frequency
in Hz and the excursion from peak to peak in degrees; (r) marks a foot that already oscillates before
the push.

| stiffness of the joint, N·m/rad | Ia→MN, µS | viscosity 0.3 | 1.1 | 2.2 |
|---|---|---|---|---|
| 20 | 0.6 | 2.64, 11.8 | 2.59, 7.8 | 2.65, 4.5 |
| 20 | 0.9 | 2.49, 23.0 (r) | 2.42, 18.6 (r) | 2.42, 13.0 (r) |
| 40 | 0.9 | 2.69, 16.6 (r) | 2.59, 15.6 (r) | 2.59, 12.2 (r) |
| 40 | 1.35 | 2.63, 22.8 (r) | 2.55, 21.0 (r) | 2.51, 18.3 (r) |
| 80 | 1.35 | 2.87, 15.2 (r) | 2.81, 14.8 (r) | 2.73, 14.1 (r) |
| 80 | 2 | 2.86, 17.0 (r) | 2.78, 16.8 (r) | 2.75, 15.6 (r) |

- **Only three points are still before the push**, all at 0.6 µS, the gain of E9. Above it the soleus
  fires at rest and the foot oscillates with no push at all, as in section 28. At 40 and 80 N·m/rad
  the lower gain was chosen from the linear estimate below, and it was already too high.
- **The frequency barely moves:** 2.42 to 2.87 Hz in the 18 points. From 20 to 80 N·m/rad it rises
  by about 0.2 Hz, and the viscosity moves it by less than 0.1 Hz.
- **The viscosity sets the excursion:** at 0.6 µS, 11.8° at 0.3 N·m·s/rad, 7.8° at 1.1 and 4.5° at 2.2.
  The people are 10 ± 3°.
- **The soleus makes the bursts:** 80 to 100% of the spikes of the triceps in each cycle.
- **The best point holds:** 0.6 µS, 20 N·m/rad and 0.3 N·m·s/rad give 2.64 Hz and 11.8° (378 ± 3 ms);
  with seed 2, 2.64 Hz and 11.5°; with a step of 0.025 ms, 2.65 Hz and 11.8°.

**Around the map.** The same measures, E9 with the change given (5 s, seed 1). The twitches of a
paralysed muscle: the times to the peak of every unit of the triceps times 0.86 and those from the
peak to half relaxation times 0.45. The chronically paralysed soleus of people has a time to the peak
20 ms shorter, and a half relaxation 25% shorter, than that of people with an acute paralysis
(Shields, 2002, J Orthop Sports Phys Ther 32:65, PMC4693289); the people of Wallace et al. had a
chronic injury. Measured as above, the triceps then contracts in 109.0 ms and relaxes to half in 64.0
(the soleus, 97.5 and 56.0).

| change from E9 | Ia→MN, µS | stiffness, viscosity | before the push | after: Hz, ° from peak to peak | the soleus in the spikes of the triceps |
|---|---|---|---|---|---|
| twitches of a paralysed muscle | 0.6 | 20, 1.1 | oscillates, 2.8° | 3.03, 8.0 | 100% |
| the same | 0.9 | 40, 0.3 | oscillates, 15.0° | 3.16, 18.3 | 88% |
| the same | 0.9 | 80, 0.3 | oscillates, 9.7° | 3.44, 11.6 | 89% |
| the same | 1.35 | 80, 0.3 | oscillates, 14.8° | 3.40, 15.9; seed 2: 3.40, 15.9; step 0.025 ms: 3.41, 15.8 | 80% |
| the reflex in the gastrocnemii only: the Ia afferents of the triceps do not reach the motoneurons of the soleus; the relaxation of the map | 2.0 | 20, 1.1 | oscillates, 3.1° | 3.87, 4.0 | 0 |
| the same | 3.0 | 20, 0.3 | oscillates, 8.1° | 4.04, 9.2 | 0 |
| the same, with the twitches of a paralysed muscle | 1.0 | 20, 0.3 | still | no cycle: the bursts die out | |
| the same | 1.4 | 20, 0.3 | still | 4.44, 2.7 | 0 |
| the same | 2.0 | 20, 0.3 | oscillates, 4.2° | 4.53, 5.6 | 0 |
| the same | 3.0 | 40, 0.3 | oscillates, 6.1° | 4.84, 7.0 | 0 |
| the spindle without the mass of its intrafusal fibres (`spindleMass` "none", section 25.5), the twitches of E9 | 0.6 | 20, 1.1 | still | 2.42, 2.6 | 100% |
| the same | 0.9 | 20, 1.1 | still | 2.11, 11.6 | 94% |
| the push and the held torque twice as large, the relaxation of the map | 0.6 | 20, 0.3 | still | 2.64, 14.4 | 97% |

**A linear estimate, before the map.** The frequency at which the loop turns by 180°, with the twitch
of the triceps as its filter, the joint as a mass, a spring and a damper, a delay of 45 ms and a lead of
the spindle of 0 to 80°, gives 2.1 to 3.5 Hz for twitches like those of E9 and 3.1 to 5.0 Hz in the most
favourable case, a twitch of 100 ms to the peak and 75 ms of half relaxation with 150 N·m/rad and 0.3
N·m·s/rad (`linear.py` in the archive of the issue). The map agrees with its lower end.

**What the runs show.**
- **With the soleus in the loop, the loop alone does not reach the frequency of people.** In 18
  points of gain, stiffness and viscosity, with the twitch of people, it beats at 2.4 to 2.9 Hz. With the
  twitches of a chronically paralysed muscle it beats at 3.0 to 3.4 Hz, and the foot then oscillates
  before the push. People beat at 4.5 to 7.0 Hz, counted on the bursts of their soleus.
- **What sets the frequency is the twitch of the units that make the bursts.** The gastrocnemii, faster
  than the soleus (contraction 70 to 80 ms in the model, against 139), beat at 3.9 to 4.0 Hz alone,
  and at 4.4 to 4.8 Hz with the twitches of a paralysed muscle: inside the range of people. At 1.4 µS
  that cycle needs the push and is still before it, as the clinical test is. Its excursion, 2.7°, is a
  quarter of that of people.
- **The stiffness, the viscosity and the gain move the frequency by less than 0.5 Hz**, and the
  excursion by a factor of five. The combination that de Vlugt et al. (2012, J Biomech,
  doi:10.1016/j.jbiomech.2011.09.023; the abstract) found in their patients, a more excitable reflex
  with a stiffer and more viscous joint, does not change the frequency here.
- **The load does not move the frequency either.** With the push and the hold twice as large the cycle
  beats at 2.64 Hz, as before, and swings 14.4° instead of 11.8°. Hidler and Rymer (2000, IEEE Trans
  Biomed Eng 47:1565; the abstract) found the frequency of their patients correlated with the load.
- **The spindle without the mass** keeps the foot still at 0.9 µS, a gain that oscillates at rest with
  the mass, and then gives the excursion of people (11.6°) at 2.11 Hz.
- **So the frequency asks for a faster soleus than the model has, or for something outside the loop.**
  Shields (2002) describes the chronically paralysed soleus as transformed toward a fast muscle; how
  fast the soleus of the people of Wallace et al. was is not known here. A central oscillator
  (Beres-Jones et al., 2003) is the other reading. Neither is tested.

**What these runs do not have.** One seed for most points; the push and the hold have no source, as
in section 28; the twitches of a paralysed muscle are the shortening of the times of the units, not a
change of their types; the stiffness of the joint is linear, where that of people grows with the angle.

No default of the model and no public scenario changed: every run here is a variation of E9 in its
settings.

### 28.2 The clonus measured again on the engine of release 4.14.0

**Why** (issue #237, 2026-12-29). The runs of sections 28 and 28.1 are of the engines of 2026-12-18 (`jnt1`) and 2026-12-20. Those that the validity matrix cites were made once more on the engine of release 4.14.0 (`exp1`), with the same keys, seeds and steps. The frequency in Hz and the excursion in
degrees from peak to peak; the map is that of section 28.1, by the stiffness of the joint and the conductance of the Ia synapses, against the viscosity:

| stiffness, N·m/rad | Ia→MN, µS | viscosity 0.3 | 1.1 | 2.2 |
|---|---|---|---|---|
| 20 | 0.6 | 2.58, 15.0 | 2.53, 11.3 | 2.54, 7.2 |
| 20 | 0.9 | 2.45, 25.9 | 2.37, 21.7 | 2.36, 15.5 |
| 40 | 0.9 | 2.62, 19.5 | 2.56, 17.9 | 2.52, 14.4 |
| 40 | 1.35 | 2.63, 23.4 | 2.53, 22.1 | 2.49, 19.1 |
| 80 | 1.35 | 2.84, 16.0 | 2.79, 15.7 | 2.71, 14.9 |
| 80 | 2.0 | 2.84, 17.6 | 2.77, 17.2 | 2.74, 15.8 |

| run (conductance, stiffness and viscosity) | now | before |
|---|---|---|
| `legacy-clonus` (E9), seed 1 | 2.32, 5.3 | 2.46, 2.9 |
| the twitches of the triceps 0.6 times as long | 3.45, 5.4 | 3.58, 3.7 |
| twitches of a paralysed muscle, 0.6 µS, 20 and 1.1 | 2.97, 10.8 | 3.03, 8.0 |
| the same, 0.9 µS, 40 and 0.3 | 3.17, 19.6 | 3.16, 18.3 |
| the same, 0.9 µS, 80 and 0.3 | 3.42, 13.3 | 3.44, 11.6 |
| the same, 1.35 µS, 80 and 0.3 | 3.41, 16.5 | 3.40, 15.9 |
| the gastrocnemii only, 2 µS, 20 and 1.1 | 3.88, 4.5 | 3.87, 4.0 |
| the same, 3 µS, 20 and 0.3 | 4.04, 9.9 | 4.04, 9.2 |
| the gastrocnemii only, with the twitches of a paralysed muscle, 1.4 µS, 20 and 0.3 | 4.52, 3.6 | 4.44, 2.7 |
| the same, 2 µS, 20 and 0.3 | 4.48, 6.4 | 4.53, 5.6 |
| the same, 3 µS, 40 and 0.3 | 4.85, 7.9 | 4.84, 7.0 |
| without the mass of the spindle, 0.6 µS | 2.29, 5.0 | 2.42, 2.6 |
| the same, 0.9 µS | 2.04, 14.3 | 2.11, 11.6 |
| the push and the held torque twice as large | 2.54, 19.1 | 2.64, 14.4 |

- **The verdict does not change.** With the soleus in the loop it beats at 2.0 to 3.5 Hz, below the 4.5 to 7.0 Hz of people. The two measures are inside the range of people together only in the row of the gastrocnemii at 3 µS, as before.
- **The excursion is larger.** It rises in the 18 points of the map, by 0.2 to 3.5°, and in E9 from 2.9 to 5.3°. The frequency of the map falls by 0.11 Hz at most. The point that section 28.1 calls the best, 0.6 µS, 20 N·m/rad and 0.3 N·m·s/rad, gives now 2.58 Hz and 15.0° (seed 2, 15.5°; half the step, 15.4°), above the
  7 to 13° of people; at 1.1 N·m·s/rad it gives 11.3° and at 2.2, 7.2°, inside.
- **The two public scenarios.** In E9 the push fires 706 spikes of the soleus from 2.0 to 2.4 s, against 592 on `jnt1`; a burst lasts about 100 ms, against 70, and its torque peaks about 270 ms after its start, against 250. With the healthy gain (`legacy-clonus-healthy-gain`) the push fires 138 spikes of the soleus, against 29 on the engine of 2026-12-20 (`tsw1`), and none after; the foot stops at 10.44° on both.
  The two numbers count the same thing: seed 1, the same push and the same scenario but for the noise of the filtered EMG and the rule of the persistent calcium current, now written in the file, and one spike of each unit that fires, 29 units then and 138 now, all of the first 175.
  The Ia afferents of the soleus bring 771 spikes from 2.00 to 2.06 s, and 676 then. A hypothesis, not tested: so much more input at a volley near threshold takes in the next units by size, and the largest change of the Ia rate between the two engines is `aff1` (section 5). With the joint of E9 at 80 and 320 N·m/rad there is no clonus, as before.
- **Which change of the engine does it was not looked for.** It is not `exp1`: the engine before it gives the same frequency and excursion in E9. It is probably not mainly the force-velocity relation (`hfv1`), which moved the SD of the angle of E9 by 1% (section 7). No run separates the other changes between the two dates.
- **`clonus` (E19) still has none:** two volleys of the soleus as published and one with the chain fibre and the corrected depression, and the foot stops at 10.4°.

## 44. The Golgi tendon organ: a filter in seconds

**The model.** The tendon organs of a muscle are one organ, by Lin and Crago (2002, Ann Biomed Eng
30:54), with the constants that Elias, Watanabe and Kohn (2014, PLoS Comput Biol 10:e1003944) print in
their equations 10 and 11. The force F of the tendon, in N, goes through `R = 60·ln(F/4 + 1)`, in Hz, and
through the linear filter

    40 · (1.7 s² + 2.58 s + 0.4) / (s² + 2.2 s + 0.4)

and the active Ib fibres of the muscle share the rate equally. The filter is 40 times
`1 + (17/30)·s/(s + 2) + (2/15)·s/(s + 0.2)`: after a step of force the rate starts at 1.7 times the
steady one, and loses the excess in two parts, with the poles at 2 and at 0.2.

**The defect (issue #196).** The original program made the filter with the step in ms, so its poles were
2 and 0.2 per millisecond, and so did ReMoto up to release 4.10.0. The steady rate was right, but the rate
got there about 20 ms after a step of force: in practice it was the static curve.

**The unit in the sources.** Lin and Crago (2002, equations 1 to 3) have the same curve, the same constants and
the same filter, which they take from Houk and Simon (1967). Neither they nor Elias et al. (2014) print its unit
of time. Two others give it:
- Williams and Constandinou (2014, Front Neurosci, PMC4069835) print the coefficients of the same filter
  for a step of 1 ms. They come out of the equation with the time in seconds
  (`CragoTendonOrganTest`): with the step in ms the first would be 1.40, and they print 1.70.
- Houk and Simon (1967, J Neurophysiol 30:1466) measured the response of tendon organs of the soleus of the
  cat to a step of force. The two slow terms of their mean response decay at 2.17 and 0.22 1/s, next to the
  2 and 0.2 of the filter. These numbers were read in a secondary source, the page "Proprioception" of
  Wikipedia: the article itself could not be opened.

**The fix (engine suffix `gto1`).** The filter takes the step in seconds. There is no option: it is an error
of units, and the equation is the same.
- *The form.* Each of the two parts is a filter of first order, by Tustin. It is the same as Tustin on the
  filter of second order, whose coefficients at a step of 0.05 ms add up to about 10⁻⁹ and would leave the
  steady rate to their last digits.
- *The rate is never negative.* When the force falls, the filter goes below zero for seconds; the fibres
  get zero, as in Lin and Crago (2002, equation 3). They did not fire below zero before either.
- *The start.* The organ starts at rest, with no force. A run that starts with tension in the tendon gives it
  a step, and the rate is above the steady one for the first seconds: by 33% at 0.5 s, 19% at 1 s, 5% at 5 s
  and 2% at 10 s. A measure of the steady Ib rate, or of what the Ib synapses do in a contraction held,
  should leave out the first 5 to 10 s.

**The filter alone.** For a step from 0 to 100 N, in `CragoTendonOrganTest`, the rate follows the solution
of the equation over 20 s, with an error of less than 0.005% of the steady rate at a step of 0.05 ms, and of
half that at 0.025 ms: it is the half step in which the force rises.

| after the step of force | 0 | 20 ms | 0.1 s | 0.5 s | 1 s | 5 s | 10 s |
|---|---|---|---|---|---|---|---|
| rate over the steady one, `gto1` | 1.70 | 1.68 | 1.60 | 1.33 | 1.19 | 1.05 | 1.02 |
| before | 1.70 | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 |

**What it changes in the scenarios.** Three of the 90 public scenarios have Ib fibres,
`legacy-full-model`, `legacy-postural-control` and `legacy-position-task-ia-ib`, and the three have the
synapses of these fibres on interneurons that inhibit the motoneurons. The other 87 give the same outputs,
bit for bit (`PublicScenariosTest`, at 40 ms).

*The conditions.* Engine `…-pca1`, of release 4.10.0, against `…-pca1-gto1`, the same seeds in both, step
0.05 ms. `legacy-postural-control` at 3 of its 12 s and `legacy-full-model` at its 2 s, seeds 1 to 3;
`legacy-position-task-ia-ib` at 10 of its 30 s, seeds 28 (its own), 1 and 2. The changes are run by run. Java
25.0.5, AMD Ryzen 5 7500X3D; the whole durations on the Linux machine of the CI.

| from the rate in milliseconds to seconds | `legacy-postural-control` | `legacy-full-model` | `legacy-position-task-ia-ib` |
|---|---|---|---|
| rate of each Ib fibre of the SOL at the start | 20 to 200 ms: 37 → 59 spikes/s | 20 to 200 ms: 35 → 56–57 spikes/s | 0 to 2 s: 36–37 → 44–45 spikes/s |
| the same, after it | from 200 ms: 23 → 25 spikes/s | from 200 ms: 29–30 → 33–35 spikes/s | 2 to 10 s: 38 → 39–40 spikes/s |
| spikes of the Ib interneurons | +79 to +81% | extensors +127 to +148%, flexors +34 to +76% | 0 to 2 s: +35 to +40%; 2 to 10 s: +7 to +9% |
| spikes of the motoneurons, SOL | −3 to −10% (5816–5847 → 5255–5656) | −9 to +5% (2169–2554 → 2082–2495) | 0 to 2 s: −11 to −12%; 2 to 10 s: −3 to −4% |
| MG | −14 to −17% (704–768 → 597–650) | −12 to −36% (130–209 → 115–148) | 0 to 2 s: −10 to −12%; 2 to 10 s: −3 to −4% |
| LG | −18 to −26% (193–223 → 152–178) | −18 to +9% (80–102 → 73–111) | 0 to 2 s: −13%; 2 to 10 s: −3 to −5% |
| TA | −3 to −7% (1094–1177 → 1062–1093) | −30 to +41% (166–298 → 210–234) | (does not fire) |
| mean force, SOL | −2 to −8% (362–368 → 337–360 N) | −10 to +1% (365–401 → 330–379 N) | 0 to 2 s: −14 to −18%; 2 to 10 s: −3 to −4% |
| angle of the ankle | passes −5° 14 to 17 ms later (1718–1730 → 1735–1744 ms) | passes −5° 133 ms earlier to 40 ms later (1725–1805 → 1624–1765 ms) | 0 to 2 s: 0.2 to 0.3° less plantar flexion; 2 to 10 s: 0.2° less |

- **The Ib inhibition is stronger while the force is new.** In the three scenarios the contraction starts
  with the run, so the Ib rate stays above the steady one for the first seconds, the interneurons fire more
  and the motoneurons of the triceps surae fire less.
- **In a contraction held it fades.** `legacy-position-task-ia-ib` over its 30 s (seed 28): the mean angle from
  2 to 30 s is −2.41° before and −2.42° after, the force of the soleus 455 and 456 N, and from 10 to 30 s the
  Ib interneurons fire 2% more. What the text of the scenario says of the Ib inhibition holds.
- **In `legacy-postural-control` every seed goes the same way**: the triceps surae fires less and the body falls
  about 15 ms later. It still stands for about a second and falls backwards. From 3 s on, with the body
  down, the forces change by about 1% or less.
- **In `legacy-full-model`** the Ib interneurons fire more and the motoneurons of the MG less in every seed. The
  other motoneurons change in both directions, inside or near the spread of the seeds.
- **No row of the validity matrix uses these scenarios**, and no measure of people was compared here: neither the
  strength of the Ib synapses nor the time course of the Ib inhibition.

The references of the three scenarios, at 40 ms and at full duration, were made again. The full ones are of a
Linux run, and Windows gave the same.

## 45. Reciprocal, recurrent and Ib inhibition of the soleus at rest (issue #201)

The legacy scenarios have the interneurons of three inhibitions of the soleus, with the strengths of the
original program, and none had been compared with people. This section measures each with one protocol of
people at rest and the profile of the ankle (section 37). **Nothing was fit:** no strength, threshold or
number of cells changed, here or in the profile. None of the three has the size it has in people.

| Inhibition | People, at rest | ReMoto, five seeds |
|---|---|---|
| reciprocal | the reflex at 85 to 89% of the test from 2 to 5 ms | 0% at 2 ms, 7% at 3, 27% at 4 and 43% at 5 |
| recurrent | after a small H1 the second reflex, H′, is 80 to 87% of it, and it falls as H1 grows | no H′ at any H1: 0 to 4 motoneurons fire again |
| Ib | 85 to 89% at the best interval | 100% at every interval |

**The people.** All lying or sitting at rest, the reflex of the soleus from the tibial nerve.

- *Reciprocal.* Crone et al. (1987): 60 people, a pulse of 1 ms on the common peroneal nerve at the motor
  threshold of the tibialis anterior, a test reflex of 15 to 25% of the maximal M wave (an area). At the
  best interval of each person, 1.5 to 3 ms, the reflex falls by 14.9%, from 0 to 40%. Hirabayashi et al.
  (2018): 20 men, the deep peroneal nerve at the motor threshold, a test of 16.6%. The reflex is at 84.9,
  84.7, 88.0 and 89.1% at 2, 3, 4 and 5 ms, with standard errors of 1.7 to 2.3.
- *Recurrent.* Bussel and Pierrot-Deseilligny (1977), Fig. 6: a pulse on the tibial nerve gives a reflex H1
  with no M wave, and a supramaximal one follows it by 10 ms. The antidromic volley of the second pulse
  meets the reflex volley of H1 in the axons that carried it, so its reflex, H′, comes only from the
  motoneurons of H1. In four people H′ over H1 is 80 to 87% with H1 at 8 to 12% of the maximal M wave, 33 to
  88% at 25 to 30%, 18 to 87% at 35 to 40% and 6 to 52% at 50 to 56%. The article reads the fall as the
  inhibition of the Renshaw cells.
- *Ib.* Yanagawa et al. (1991): a pulse on the nerve of the medial gastrocnemius at 0.95 to 1.00 of the
  motor threshold, a test of 20 to 50%; the reflex falls by 11.5% at the best interval, 2.9 to 18.4%, in 8
  of 11 people. Delwaide and Oliver (1988), Fig. 3: 6 people after a stroke, the side called normal, 0.95 of
  the threshold, a test of 15%; 107, 97, 94, 87, 85, 92 and 102% at 2, 3, 4, 5, 6, 8 and 10 ms. The two do
  not agree on the time.

**The protocol in the model.** `python/examples/spinal_inhibition.py`, one command for each circuit, on
`legacy-h-reflex-conditioned` with version 1 of the profile (`--profile ankle-1`) and the interneurons of the circuit on. Each seed is taken as
a person, with its own motor threshold (an M wave of 0.1 mV) and its own test current (a reflex nearest to
20% of the maximal M wave). Two things the model did not have:

- **Two pulses of different size on one nerve.** The code of the original had a train of second pulses and
  no way to ask for it. `nerveStimulus.PTN.secondPulseInterval` (ms) and `secondPulsePeak` (mA) now ask for
  it, with the engine suffix `scp1`. After a single pulse (0 Hz) the start of the second was 0 × ∞, not a
  number, and it never came; corrected. No scenario had a second pulse, and none changes.
- **A nerve of the medial gastrocnemius alone.** It runs in the tibial nerve with the others. The common
  peroneal nerve stands for it: its Ib axons take the number, the velocities, the thresholds and the
  synapses of those of the medial gastrocnemius, its Ia axons are off, and it is as long as the tibial
  nerve. The Ia axons of the medial gastrocnemius have no synapse on the soleus in ReMoto, so in the model
  this pulse is the Ib pathway alone, and in people it is not.

*The conditions.* Engine `…-chn1`, the one before the suffix; seeds 1 to 5, step 0.05 ms, the EMG peak to
peak and without noise. The motor threshold is 10.4 to 11.3 mA, the test current 5.3 to 5.5 mA, the test
reflex 17 to 22% of the maximal M wave (12.3 to 16.1 mV). With half the step, seeds 1 to 3, the reciprocal
ratios change by up to 0.08 in one seed and 0.04 in the mean, and the other two results do not change; the
pulse of 1 ms lasts 1.05 ms in the first and 1.025 ms in the second (section 45.5). One
seed of each protocol run again with `…-chn1-scp1` gave the same numbers.

### 45.1 The reciprocal inhibition: all or none, and too strong

| conditioned reflex over the test | 0 ms | 1 | 2 | 3 | 4 | 5 | 6 | 8 | 10 |
|---|---|---|---|---|---|---|---|---|---|
| people, Hirabayashi et al. (2018) | | | 0.85 | 0.85 | 0.88 | 0.89 | | | |
| ReMoto, mean of five seeds | 0.00 | 0.00 | 0.00 | 0.07 | 0.27 | 0.43 | 0.54 | 0.64 | 0.71 |
| the lowest and the highest seed | 0–0 | 0–0 | 0–0 | 0.01–0.10 | 0.22–0.33 | 0.37–0.49 | 0.51–0.57 | 0.62–0.66 | 0.68–0.75 |
| with 10 nS in `IN IaIn-MN`, in place of 500 | 0.33 | 0.62 | 0.82 | 0.88 | 0.92 | 0.94 | 0.95 | 0.95 | 0.95 |

- **The pathway is all or none.** The pulse at the motor threshold fires all the 280 Ia fibres of the
  tibialis anterior and all the 350 interneurons. In seed 1 a pulse of 4.5 mA, with 125 fibres, fires the
  350 too, and the reflex is the same, so the size of the inhibition does not follow the pulse. The synapses
  of the fibres on the interneurons are of 600 nS with 80% of connection.
- **The strength of the interneurons is what makes it too large.** At 2 ms, seed 1, `IN IaIn-MN` on the
  soleus with 500, 200, 100, 50, 20 and 10 nS gives 0.00, 0.08, 0.21, 0.38, 0.63 and 0.83 of the test. With
  10 nS and five seeds the reflex is at 0.82 at 2 ms and 0.88 at 3, near the people, and it comes back a
  little sooner than theirs. Version 2 of the profile has it (section 37.9). The pathway
  is still all or none: it has one size, and not the growth with the pulse.

### 45.2 The recurrent inhibition: the second reflex does not come back, with or without the Renshaw cells

| H1 over the maximal M wave | 0.07 | 0.14 | 0.24 | 0.39 | 0.48 |
|---|---|---|---|---|---|
| motoneurons that give H1 | 238 | 345 | 458 | 565 | 634 |
| of them, that fire again: dense connections (100%, `legacy-full-model`) | 0–4 | 0–4 | 1–2 | 0–3 | 1–3 |
| sparse (4% to and 6% from the motoneurons, `legacy-recurrent-inhibition`) | 0–1 | 0–1 | 0–1 | 0–1 | 0–1 |
| without Renshaw cells | 0–1 | 0–1 | 0–1 | 0–1 | 0–1 |

The first two rows are the means of the five seeds with the dense connections; the others are the lowest and
the highest seed. H1 is that of 5.1, 5.3, 5.6, 6 and 10 mA.

- **No motoneuron of H1 gives a second reflex.** The 0 to 4 that fire again are as many as the supramaximal
  pulse makes fire alone, 1 to 4.
- **It is not the inhibition of the Renshaw cells, since without them H′ is absent too.** What stops the
  second discharge 10 ms after the first is the slow potassium current of the motoneuron, the
  afterhyperpolarisation. The profile has it six times stronger than the database (`gKQ`, sections 15.3 and
  37), but that factor is not the cause: with the conductances of the database, 17, 37.5 and 8 nS, H′ is
  absent in the five seeds as well, and every measure is that of the profile.
- **The second discharge needs a slow potassium current about half that of the database.** Without Renshaw
  cells, seed 1:

| `GMAX` of `gKQ`, S / FR / FF (nS) | H′ over H1, with H1 at 0.07 of Mmax | at 0.41 | at 0.47 | motoneurons that fire with the supramaximal pulse alone |
|---|---|---|---|---|
| 102 / 225 / 48, the profile | absent | absent | absent | 2 |
| 17 / 37.5 / 8, the database | absent | absent | absent | 2 |
| 8.5 / 18.75 / 4 | 0.78 | 0.19 | 0.17 | 2 |
| 4.25 / 9.4 / 2 | 1.03 | 0.89 | 0.82 | 2 |
| 1.7 / 3.75 / 0.8 | 0.95 | 0.96 | 0.94 | 163 |
| people, H1 at 8 to 12, 35 to 40 and 50 to 56% | 0.80 to 0.87 | 0.18 to 0.87 | 0.06 to 0.52 | |

- **With that half, H′ falls as H1 grows without any Renshaw cell.** Five seeds, `gKQ` at 8.5, 18.75 and 4
  nS, H′ over H1:

| H1 over the maximal M wave | 0.09 | 0.15 | 0.27 | 0.41 | 0.50 |
|---|---|---|---|---|---|
| without Renshaw cells | 0.69 (0.61–0.79) | 0.43 (0.39–0.46) | 0.28 (0.24–0.29) | 0.22 (0.19–0.26) | 0.19 (0.16–0.26) |
| sparse connections | 0.61 (0.50–0.78) | 0.39 (0.34–0.46) | 0.26 (0.21–0.29) | 0.19 (0.15–0.21) | 0.16 (0.14–0.20) |
| dense connections | absent | absent | absent | absent | absent |

- **In the model, then, the fall alone does not show the Renshaw cells.** The fall without them has the
  shape of that of the people: from the smallest H1 to the largest its motoneurons go from 266 to 645, and
  those that fire again only from 193 to 266. To read the strength of the cells, the runs with and without
  them have to be compared at the same H1. The sparse connections take 0.02 to 0.08 off the ratio, and the
  dense ones leave no H′ at any size.
- **That half goes against the rate of the same motoneurons.** The rate of the triceps surae in a
  contraction asked for six times the conductance of the database (section 15.3), and a second discharge at
  10 ms asks for half of it. One conductance does not give both, so the recovery after a single spike and
  the rate in a steady firing probably need separate parts in the model. That is a change of the motoneuron,
  and not of this issue. Issue #210 tried the parameters that exist, and the continuous membrane, and none gives both
  (section 15.4 of [Motoneurons](motoneurons.md)).
- **So this measure says nothing of the strength of the Renshaw cells of the profile.** In people most of
  the motoneurons of a small H1 fire again 10 ms later. The model needs that before it can be compared by
  this protocol.

### 45.3 The Ib inhibition: the pulse does not reach the interneurons

- **At the motor threshold 10 to 37 of the 120 Ib fibres fire, and none of the 350 interneurons.** The
  reflex is that of the test, in every seed and at every interval. The thresholds of the Ib axons in the
  database go from 16 to 10 mA, around that of the motor axons, 12 mA; in people a pulse just below the
  motor threshold already inhibits, so there some of these fibres answer before the motor axons.
- **With the thresholds of the Ia axons, the pathway is all or none too.** All the 120 fibres fire, and 341
  to 348 of the 350 interneurons:

| reflex over the test, mean of five seeds | 2 ms | 3 | 4 | 5 | 6 | 8 | 10 |
|---|---|---|---|---|---|---|---|
| people, Delwaide and Oliver (1988) | 1.07 | 0.97 | 0.94 | 0.87 | 0.85 | 0.92 | 1.02 |
| ReMoto, the thresholds of the Ia axons | 0.01 | 0.17 | 0.38 | 0.57 | 0.65 | 0.73 | 0.77 |
| the same, with 30 nS in `IN IbIn-MN`, in place of 500 | 0.72 | 0.88 | 0.92 | 0.94 | 0.95 | 0.96 | 0.95 |

- **A strength near that of people leaves the time wrong.** With 30 nS the inhibition is of 12% at 3 ms, the
  size of that of Yanagawa et al. (1991) at their best interval, but it is largest at 2 ms or before and
  only falls. That of Delwaide and Oliver (1988) starts at 3 ms and is largest at 6. The two values are a
  diagnosis, not a proposal for the profile.
- **The Ib pathway in a contraction was not compared**, nor was the rate of the tendon organ (section 44).
  The strengths are those of version 1 of the profile, which are those of the original.

**What it changes for who uses the model.** Do not read the size of the reciprocal, recurrent or Ib
inhibition of a scenario as that of a person. A comparison between runs with and without a circuit still
says what the circuit does in the model.

### 45.4 The reciprocal inhibition by the strength of the pulse: the model as it is, and the rule of the search (issue #211)

*Written on 2026-12-30, before any value was tried.* The question is whether the parameters that exist can make the
inhibition grow with the pulse. "Nothing changes" is a valid result.

**The model as it is.** `python/examples/spinal_inhibition.py reciprocal --strengths …`: version 3 of the profile, the
pulse on the common peroneal nerve 2 ms before the test, seeds 1 to 5, step 0.05 ms, engine `…-one1-exp1`. Strength in
times the motor threshold of the tibialis anterior (10.4 to 11.0 mA). Mean of the seeds:

| strength | 0.26 | 0.28 | 0.30 | 0.35 | 0.4 | 0.5 | 0.6 | 0.7 to 2.0 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Ia fibres of the TA that fire, of 280 | 0 | 2 | 10 | 55 | 105 | 199 | 273 | 280 |
| Ia interneurons that fire, of 350 | 0 | 0 | 86 | 350 | 350 | 350 | 350 | 350 |
| reflex over the test | 1.00 | 1.00 | 0.94 | 0.82 | 0.82 | 0.82 | 0.82 | 0.82 |

- **All or none, now from the first fibre.** The interneurons go from none to all between 0.28 and 0.35 of the motor
  threshold, with 2 to 55 fibres.
- **The fibres end where people begin.** The last fibre fires before 0.7, and in people the inhibition starts at 0.6 and
  grows to 1.25 or more. Above 0.7 nothing in the input changes, so no value of the interneurons can make the
  inhibition grow there. The list of issue #211 has only parameters of the interneurons; the search adds the thresholds
  of the Ia fibres of the tibialis anterior.
- **Version 5 of the profile has the same error** (added on 2027-01-01; the same command with `--profile ankle-5`, seeds and step). The reflex is 1.00, 0.97, 0.89, 0.82 and 0.83 of
  the test at 0.30, 0.35, 0.40, 0.45 and 0.5 of the motor threshold, and stays at 0.83 up to 2.0. The interneurons that fire are 0, 60, 159, 349 and 350. So the inhibition begins near 0.40, where
  every seed has it, and no longer grows from 0.45 on.
  - The motor threshold is lower there, 6.9 to 8.7 mA, because the thresholds of the axons are more spread (section 14.8). Until this day the example looked for it from 10 mA up, which is right for version 3 only.
  - The inhibition is still largest at 2 ms: 0.83, 0.91, 0.92 and 0.95 at 2, 3, 4 and 5 ms. Half the step gives the same fibres and interneurons at each strength, and the reflex within 0.01.
  - The table of section 37.15 has 0.77 at 2 ms because it is another cut of the same model: the median of seeds 6 to 10, and not the mean of seeds 1 to 5, on the EMG with no filter. In seeds 1 to 5 that EMG gives 0.83 too, so what differs is the seeds.

**The measure in people.** Crone et al. (1987), Fig. 1B: one person at rest, one pulse of 1 ms, the interval with the most
inhibition; the text says that three people measured in detail and ten in trials agree. The inhibition is what the reflex
loses, and its **shape** is the inhibition at each strength over that at the motor threshold:

| strength | 0.5 | 0.6 | 0.7 | 0.8 | 0.9 | 1.0 | 1.1 | 1.25 | 1.45 | 1.6 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| reflex, % of the test | 105 | 97 | 91 | 89 | 78 | 79 | 73 | 69 | 66 | 76 |
| shape | −0.24 | 0.14 | 0.43 | 0.52 | 1.05 | 1 | 1.29 | 1.48 | 1.62 | 1.14 |

Kido et al. (2004), a group, but in a contraction, put the start at 0.80. The size at the motor threshold stays that of 60
people and of 20 people at rest (table of 45.1), and not the 21% of this person.

**The bands.** The points of the figure have standard errors of 1 to 6 points, over 21, so each band is wide:

| | strength | band of the shape |
|---|---|---|
| 1 | 0.5 | at most 0.10 |
| 2 | 0.6 | at most 0.35 |
| 3 | 0.8 | 0.30 to 0.75 |
| 4 | 1.25 | 1.20 to 1.80 |

The fall at 1.6 is not asked for: it is one point of one person.

**The grid, closed.** Nothing outside it is run for the choice. In bold, the present value.

| Parameter | Values |
|---|---|
| G, synapse of the fibres on the interneurons (`AF Ia-IN IaIn`, `GMAX`, nS) | **600**, 120, 60, 40, 30, 20 |
| C, its connection (`CONNECTIVITY`, %) | **80**, 40, 20, 10 |
| T, range of thresholds of the interneurons (mV) | **10 to 20**, 5 to 20, 2 to 20, 10 to 30 |
| I, constant current in the interneurons (nA; 0.67 raises the potential by 5 mV) | **0**, 0.67, 1.2 |
| N, random current of mean zero (standard deviation of the potential, mV, by the account of the membrane) | **0**, 2, 4 |
| F, range of thresholds of the Ia fibres of the TA (mA) | **3.15 to 6.3**, 5 to 10, 5 to 15, 6 to 12, 6 to 18 |

1. **One at a time,** the others at the present value: 19 sets, seeds 1 and 2.
2. **Together:** G (120, 60, 40, 30, 20) × T (10 to 20, 5 to 20, 2 to 20) × F (all five) × N (0 and 2), with C, I at the
   present value: 150 sets, seeds 1 and 2.

Both steps read the **number of interneurons that fire** after the pulse, less those that fire without it, at the strengths
0.5, 0.6, 0.7, 0.8, 0.9, 1.0, 1.25 and 1.6, with the motoneurons off. It does not depend on the H reflex, which issues #249
and #267 may change. A set passes when its count is inside the four bands in the mean of the seeds, 30 to 90% of
the interneurons fire at the motor threshold, and at most 5% fire without a pulse.

3. **The reflex.** The three sets ahead of those that passed go on: first the fewest parameters changed, then the smallest
   sum of squares of the difference to the shape of the figure from 0.6 to 1.45. For each, `IN IaIn-MN` on the soleus takes
   the value of 10, 15, 20, 30, 40 or 60 nS that brings the reflex at the motor threshold and 2 ms nearest to 0.85 of the
   test, in the mean of seeds 1 to 5. A set is kept when, in that mean:
   - the reflex at the motor threshold and 2 ms is from 0.82 to 0.88 of the test;
   - the shape, now of the reflex, is inside the four bands;
   - at 2, 3, 4 and 5 ms the reflex is within 0.05 of Hirabayashi et al. (0.85, 0.85, 0.88 and 0.89), as it is today;
   - half the step, in seeds 1 to 3, gives the same answers.

**The end.** Of the sets that are kept, the first in the order of step 3 is proposed, and the maintainer decides. If no set
passes step 1 or 2, or none is kept, no value changes, and the notes say what was tried; a change of the interneuron is then
only a proposal. Every set is told, those that lose too. A value that wins is **provisional** until #249 and #267 close,
because its size is read through the H reflex. No profile, no published scenario and no engine changes in this issue before
that decision. The sources reserved in section 42.2 stay closed.

*Added on 2026-12-30, at 20:26, by the coordination of the issues.* It came after the result of step 1 was read, and after the
runs of step 2 had ended, at 20:26, with their result not yet opened. The grid, the bands and the order above do not change.

- **The thresholds of the Ia fibres of the TA are not free.** The profile has 6.3 and 3.15 mA because of the posterior root
  reflexes (`posterior-root-reflexes`, issue #110; section 14.4). If a set with another F is kept, the lines of those
  reflexes in the validity matrix are measured with it too, in the soleus and in the TA, by the protocol of each line, seeds
  1 to 3, beside the same lines with the present F. The notes say which of them leave the range of people, and whether the
  pulse of 5.8 mA still gives a first reflex in the TA. It is told with the set, and the maintainer weighs the two.
- **The shape is of one person.** The bands of 0.5 to 1.25 come from one curve of Crone et al. (1987), and not from the mean
  of a group. The result and its line in the validity matrix say so.

### 45.5 The search by the strength of the pulse: no value changes (issue #211)

**Of the 169 sets tried, 21 make the number of interneurons that fire grow with the pulse inside the bands of section 45.4. The three
ahead went on to the reflex, and none is kept. So no value of the profile changes.** `python/examples/reciprocal_strength.py`,
version 3 of the profile, engine `…-one1-exp1`. The people of the shape are one person of Crone et al. (1987), and not a group.

#### By the rule

**1. One at a time: none of the 19 sets passes** (seeds 1 and 2). In every one the count no longer grows from 0.7 of the motor
threshold on, so all miss at least the bands of 0.8 and 1.25. F 6 to 18 mA alone gives 0.50 at 0.6 and all the interneurons from 0.7;
a weaker synapse alone, G 20 to 40 nS, lowers the count and leaves it flat. The connection, the thresholds of the interneurons and
the current, constant or random, leave all the interneurons firing, or all but one, from 0.6 on.

**2. Together: 21 of the 150 sets pass** (seeds 1 and 2), and all of them change F and G. In each cell, the shape at 0.6, 0.8 and 1.25,
and the interneurons that fire at the motor threshold, of 350. In bold, the sets that pass. The bands are at most 0.35, 0.30 to
0.75, and 1.20 to 1.80, with 105 to 315 interneurons. The people have 0.14, 0.52 and 1.48. In "none" no interneuron fires at the motor
threshold, and where one fires the shape says nothing.

| N | T | G | F 3.15–6.3 | F 5–10 | F 5–15 | F 6–12 | F 6–18 |
|---|---|---|---|---|---|---|---|
| 0 | 10–20 | 120 | 1.00 1.00 1.00; 350 | 0.86 1.00 1.00; 350 | 0.09 1.00 1.00; 350 | 0.00 1.00 1.00; 350 | 0.00 0.46 1.00; 350 |
| 0 | 10–20 | 60 | 1.00 1.00 1.00; 350 | 0.04 1.00 1.00; 350 | 0.00 0.26 1.31; 268 | 0.00 0.47 1.00; 350 | 0.00 0.00 2.84; 110 |
| 0 | 10–20 | 40 | 0.99 1.00 1.00; 332 | 0.00 0.55 1.00; 332 | 0.00 0.00 3.07; 84 | 0.00 0.05 1.42; 234 | none; 0 |
| 0 | 10–20 | 30 | 0.97 1.00 1.00; 185 | 0.00 0.35 1.00; 185 | 0.00 0.00 123.00; 1 | 0.00 0.00 1.71; 108 | none; 0 |
| 0 | 10–20 | 20 | 0.92 1.00 1.00; 26 | 0.00 0.00 1.00; 26 | none; 0 | none; 0 | none; 0 |
| 0 | 5–20 | 120 | 1.00 1.00 1.00; 350 | 0.90 1.00 1.00; 350 | 0.39 1.00 1.00; 350 | 0.13 1.00 1.00; 350 | 0.00 0.63 1.00; 350 |
| 0 | 5–20 | 60 | 1.00 1.00 1.00; 350 | 0.35 1.00 1.00; 350 | 0.06 0.54 1.19; 294 | 0.00 0.64 1.00; 350 | **0.00 0.35 1.73; 188** |
| 0 | 5–20 | 40 | 1.00 1.00 1.00; 338 | 0.13 0.70 1.00; 338 | **0.00 0.45 1.68; 172** | **0.00 0.45 1.23; 274** | 0.00 0.12 1.98; 99 |
| 0 | 5–20 | 30 | 1.00 1.00 1.00; 237 | 0.04 0.66 1.00; 237 | 0.00 0.29 1.84; 107 | **0.00 0.35 1.25; 190** | 0.00 0.00 2.76; 46 |
| 0 | 5–20 | 20 | 0.99 1.00 1.00; 130 | 0.00 0.56 1.00; 130 | 0.00 0.00 2.92; 36 | 0.00 0.09 1.37; 95 | none; 0 |
| 0 | 2–20 | 120 | 1.00 1.00 1.00; 350 | 0.92 1.00 1.00; 350 | 0.48 1.00 1.00; 350 | 0.28 1.00 1.00; 350 | 0.08 0.71 1.00; 350 |
| 0 | 2–20 | 60 | 1.00 1.00 1.00; 350 | 0.44 1.00 1.00; 350 | 0.24 0.64 1.15; 304 | 0.09 0.71 1.00; 350 | **0.00 0.52 1.54; 216** |
| 0 | 2–20 | 40 | 1.00 1.00 1.00; 340 | 0.29 0.75 1.00; 340 | **0.17 0.61 1.49; 202** | 0.03 0.55 1.19; 286 | **0.00 0.49 1.63; 136** |
| 0 | 2–20 | 30 | 0.99 1.00 1.00; 260 | 0.25 0.73 1.00; 260 | **0.14 0.56 1.53; 146** | **0.00 0.54 1.23; 212** | 0.00 0.41 1.63; 99 |
| 0 | 2–20 | 20 | 0.99 1.00 1.00; 166 | 0.19 0.72 1.00; 166 | 0.00 0.49 1.63; 88 | **0.00 0.50 1.24; 134** | 0.00 0.30 1.91; 53 |
| 2 | 10–20 | 120 | 1.00 1.00 1.00; 350 | 0.89 1.00 1.00; 350 | 0.16 0.99 1.00; 350 | 0.01 1.00 1.00; 350 | 0.00 0.50 1.00; 349 |
| 2 | 10–20 | 60 | 1.00 1.00 1.00; 350 | 0.11 0.99 1.00; 350 | **0.00 0.31 1.23; 284** | 0.00 0.52 1.00; 350 | 0.00 0.05 2.52; 126 |
| 2 | 10–20 | 40 | 0.99 1.00 1.00; 330 | 0.01 0.60 1.00; 330 | 0.00 0.09 2.73; 102 | 0.00 0.16 1.30; 254 | 0.00 0.05 6.43; 21 |
| 2 | 10–20 | 30 | 0.99 1.00 1.00; 205 | 0.00 0.40 1.00; 205 | 0.00 0.03 4.77; 30 | 0.00 0.06 1.65; 124 | 0.00 0.50 46.50; 1 |
| 2 | 10–20 | 20 | 1.00 1.00 1.00; 53 | 0.00 0.14 1.00; 53 | 0.00 0.50 22.50; 1 | 0.00 0.06 3.12; 17 | 0.00 0.00 4.00; 0 |
| 2 | 5–20 | 120 | 1.00 1.00 1.00; 350 | 0.91 1.00 1.00; 350 | 0.43 1.00 1.00; 350 | 0.18 1.00 1.00; 350 | 0.02 0.68 1.00; 350 |
| 2 | 5–20 | 60 | 1.00 1.00 1.00; 350 | 0.38 0.99 1.00; 350 | 0.12 0.56 1.15; 304 | 0.03 0.68 1.00; 350 | **0.01 0.40 1.61; 204** |
| 2 | 5–20 | 40 | 1.00 1.00 1.00; 336 | 0.17 0.74 1.00; 336 | **0.07 0.48 1.61; 185** | 0.02 0.49 1.17; 288 | 0.00 0.29 1.94; 109 |
| 2 | 5–20 | 30 | 0.99 1.00 1.00; 255 | 0.12 0.67 1.00; 255 | **0.04 0.40 1.79; 119** | **0.01 0.39 1.27; 202** | 0.01 0.21 2.41; 61 |
| 2 | 5–20 | 20 | 0.99 1.00 1.00; 149 | 0.06 0.58 1.00; 149 | 0.03 0.25 2.21; 54 | 0.00 0.28 1.38; 108 | 0.03 0.17 3.15; 22 |
| 2 | 2–20 | 120 | 1.00 1.00 1.00; 350 | 0.93 1.00 1.00; 350 | 0.48 1.00 1.00; 350 | 0.26 1.00 1.00; 350 | 0.06 0.74 1.00; 350 |
| 2 | 2–20 | 60 | 1.00 1.00 1.00; 350 | 0.45 0.99 1.00; 350 | 0.20 0.65 1.14; 308 | 0.07 0.74 1.00; 350 | **0.03 0.49 1.47; 226** |
| 2 | 2–20 | 40 | 0.99 1.00 1.00; 340 | 0.27 0.80 1.00; 340 | **0.14 0.59 1.45; 212** | 0.04 0.54 1.16; 296 | **0.03 0.37 1.63; 147** |
| 2 | 2–20 | 30 | 0.98 1.00 1.00; 275 | 0.20 0.72 1.00; 275 | **0.12 0.50 1.55; 156** | **0.04 0.50 1.23; 226** | 0.03 0.34 1.80; 99 |
| 2 | 2–20 | 20 | 0.98 1.00 1.00; 176 | 0.15 0.69 1.00; 176 | 0.09 0.41 1.80; 90 | **0.02 0.37 1.21; 147** | 0.04 0.39 2.34; 51 |

The random current of 2 mV makes at most 12 interneurons fire without a pulse, 3%, so no set fails for that.

**3. The reflex: the three sets ahead fail in the time course.** They change F, G and T. The reflex at the motor threshold and the
shape are at 2 ms. Seeds 1 to 5 with 0.05 ms, 1 to 3 with 0.025 ms. The pulse asked for is of 1 ms and lasts one step more
(section 14.3), so 1.05 ms with 0.05 and 1.025 ms with 0.025. The rows of 0.025 ms with a pulse of 1.05 ms are a correction of this
check, made after the result:

| set | `IN IaIn-MN` (nS) | step (ms) | pulse that runs (ms) | reflex at the motor threshold | shape at 0.5, 0.6, 0.8, 1.25 | reflex at 2, 3, 4, 5 ms | outside |
|---|---:|---:|---:|---:|---|---|---|
| people | | | | 0.85 | −0.24, 0.14, 0.52, 1.48 | 0.85, 0.85, 0.88, 0.89 | |
| G 40, T 2–20, F 5–15 | 10 | 0.05 | 1.05 | 0.845 | 0.00, 0.17, 0.68, 1.32 | 0.845, 0.910, 0.937, 0.937 | 3 and 4 ms |
| | | 0.025 | 1.025 | 0.920 | 0.00, −0.05, 0.25, 2.13 | 0.920, 0.982, 0.987, 0.988 | size, 0.8, 1.25, 2 to 5 ms |
| | | 0.025 | 1.05 | 0.838 | 0.00, 0.15, 0.59, 1.34 | 0.838, 0.925, 0.951, 0.939 | 3 and 4 ms |
| G 30, T 2–20, F 5–15 | 15 | 0.05 | 1.05 | 0.835 | 0.00, 0.12, 0.69, 1.35 | 0.835, 0.911, 0.932, 0.897 | 3 and 4 ms |
| | | 0.025 | 1.025 | 0.894 | 0.00, −0.04, 0.26, 2.09 | 0.894, 0.974, 0.986, 0.959 | size, 0.8, 1.25, 3 to 5 ms |
| | | 0.025 | 1.05 | 0.821 | 0.00, 0.14, 0.64, 1.35 | 0.821, 0.928, 0.948, 0.883 | 3 and 4 ms |
| G 60, T 2–20, F 6–18 | 10 | 0.05 | 1.05 | 0.842 | 0.00, 0.00, 0.57, 1.31 | 0.842, 0.909, 0.935, 0.937 | 3 and 4 ms |
| | | 0.025 | 1.025 | 0.919 | 0.00, 0.00, 0.31, 2.11 | 0.919, 0.981, 0.987, 0.987 | size, 1.25, 2 to 5 ms |
| | | 0.025 | 1.05 | 0.833 | 0.00, 0.00, 0.43, 1.31 | 0.833, 0.926, 0.937, 0.926 | 3 and 4 ms |

- **Where the limit is.** With these parameters the curve becomes gradual, inside the bands, and has the size of people at the motor
  threshold, at 0.05 ms; but the inhibition ends too soon, at 3 and 4 ms, in the three sets.
- **With the same pulse, half the step gives the same answers.** The rule asked for half the step and said nothing of the duration of
  the pulse, which changes with it (below). As it was written, the three sets also fail this check; with 1.05 ms in both, they do not. The
  time course with 0.05 ms alone is enough for none to be kept.
- **They fail by little.** The bands of people end at 0.90 and 0.93 at 3 and 4 ms, and the sets are at 0.91 and 0.93 to 0.94. This ratio
  moves by more than that with a small change of the test (below), so these runs do not tell a set just outside from one just inside.
  The rule was written before and decides.

#### Outside the rule, after the result

None of this chose or excluded a set.

**The reflex by the time step: it is the duration of the pulse.** A pulse is on at every step within its width of its start, both ends
included (section 14.3). So one of 1 ms runs for 1.05, 1.025 and 1.0125 ms with steps of 0.05, 0.025 and 0.0125 ms, and with the
threshold by charge a shorter pulse fires fewer Ia fibres. The test reflex alone, present model, 5.5 mA, seeds 1 to 5:

| step (ms) | pulse that runs (ms) | H reflex (mV) | motoneurons that fire | maximal M wave (mV) | Ia fibres of the soleus, seed 1 |
|---:|---:|---:|---:|---:|---:|
| 0.05 | 1.05 | 3.33 | 440 | 14.32 | 322 |
| 0.025 | 1.025 | 2.88 | 414 | 14.33 | 313 |
| 0.0125 | 1.0125 | 2.67 | 397 | 14.37 | 306 |
| 0.05 | 1.00, `pulseSteps` "width" | 2.46 | 380 | | 299 |
| 0.025 | 1.00, `pulseSteps` "width" | 2.47 | 380 | | 299 |

With the same duration the same fibres fire, and the reflex differs by less than 1%. The integration is not the cause.

The conditioned reflex over the test, present model, seeds 1 to 3, at the motor threshold: mean, and lowest to highest seed. In the first
five rows each seed has the test current that it has with 0.05 ms, 5.5, 5.4 and 5.3 mA; in the last two, the one that it chooses with
that step, 5.4 to 5.6 mA:

| step (ms) | pulse that runs (ms) | test reflex of each seed (mV) | 2 ms | 3 | 4 | 5 |
|---:|---:|---|---:|---:|---:|---:|
| 0.05 | 1.05 | 3.51, 2.80, 2.15 | 0.805 (0.80–0.81) | 0.895 (0.87–0.91) | 0.937 (0.90–0.96) | 0.959 (0.93–0.99) |
| 0.025 | 1.05 | 3.52, 2.82, 2.17 | 0.802 (0.80–0.81) | 0.893 (0.87–0.91) | 0.934 (0.90–0.95) | 0.961 (0.93–0.99) |
| 0.0125 | 1.05 | 3.53, 2.83, 2.16 | 0.811 (0.80–0.84) | 0.907 (0.87–0.95) | 0.935 (0.90–0.95) | 0.961 (0.93–0.99) |
| 0.025 | 1.025 | 2.94, 2.60, 1.94 | 0.832 (0.78–0.93) | 0.903 (0.86–0.97) | 0.926 (0.90–0.98) | 0.928 (0.90–0.98) |
| 0.0125 | 1.0125 | 2.77, 2.17, 1.77 | 0.825 (0.79–0.85) | 0.932 (0.91–0.95) | 0.972 (0.96–0.99) | 0.985 (0.96–1.01) |
| 0.025 | 1.025, own current | 2.94, 2.88, 2.15 | 0.868 (0.81–0.93) | 0.979 (0.96–1.01) | 0.980 (0.95–1.01) | 0.987 (0.98–1.00) |
| 0.0125 | 1.0125, own current | 3.42, 2.74, 2.70 | 0.811 (0.79–0.82) | 0.872 (0.86–0.89) | 0.906 (0.88–0.93) | 0.933 (0.90–0.97) |

- **With the same pulse and current the three steps agree,** within 0.02 in the mean.
- **The 0.811 of the last row is not a return to 0.805 by a finer step.** Its pulse is the shortest, and each seed took a larger current
  for it. With the currents of 0.05 ms the same pulse gives 0.932 at 3 ms, and not 0.872.
- **The ratio is uneven in the size of the test.** From one row to another a seed goes from 0.78 to 0.93 at 2 ms, and the mean of three
  seeds from 0.87 to 0.98 at 3 ms. Three seeds with one test each do not measure a difference of 0.05.

**The posterior roots.** The addition to the rule asks for them only if a set with another F is kept, and none is. They were measured
all the same, in a simpler way than in the lines of the validity matrix: `posterior-root-reflexes` with version 3 of the profile, seeds
1 to 3, the peak to peak of the EMG from 11 to 35 ms after the pulse, eight currents from 4 to 20 mA. At the 5.8 mA of the scenario:

| F (mA) | first reflex of the SOL over its largest | first reflex of the TA over its largest | current at which the TA has half of its largest |
|---|---:|---:|---|
| 3.15 to 6.3, the present | 0.62 (0.52–0.68) | 0.71 (0.63–0.84) | 5 to 5.8 mA |
| 5 to 15 | 0.62 (0.52–0.68) | 0.00 | near 12 mA |
| 6 to 18 | 0.62 (0.52–0.68) | 0.00 | 12 to 16 mA |

The soleus is the same in the three. With the pulse that gives the first reflex of the soleus the TA has none, and in the people of
Krenn et al. the two muscles answer in the same recordings (section 14.4).

**The values that were rounded.** The runs are of the engine before `num1` (issue #264), which rounded a value of a table to 4
decimals. In this search only the currents of the pulse have more, by the remainder of the product, below 10⁻¹⁴ mA, and the old
and the new rounding give the same value.

**What it changes for who uses the model.** Nothing in the values: the inhibition stays all or none, with the reflex at 0.82 of the
test from 0.35 of the motor threshold on. Do not read a run with a weaker or a stronger peroneal pulse as a graded reciprocal
inhibition.

### 45.6 The Ib inhibition by the strength of the pulse: the rule of the search, and no value changes (issue #215)

**Of the 96 sets tried, 32 give the number of interneurons that fire the curve of people by the strength of the pulse. The three ahead went on
to the reflex, and none has the time of people: the inhibition is largest at 2 ms, the shortest interval run, or before, and in people at 5 to 7 ms. So no
value changes.** The
result is at the end of the section, after the rule, which was written first.

#### The rule

*Written on 2026-12-30, before any value was tried.* The question is whether the parameters that exist can give the Ib
inhibition of the soleus at rest the size and the time of people. "Nothing changes" is a valid result.

**The model as it is.** `python/examples/spinal_inhibition.py ib --profile ankle-3 --interval 5 --strengths …`: version 3 of the profile,
the common peroneal nerve in the place of the nerve of the medial gastrocnemius (section 45.3), 5 ms before the test, seeds 1 to 5, step
0.05 ms, engine `…-one1-exp1-num1`. Strength in times the motor threshold (10.4 to 11.3 mA); the test is of 5.3 to 5.5 mA. Mean of the
seeds:

| strength | 0.5 | 0.6 | 0.7 | 0.8 | 0.9 | 1.0 | 1.2 | 1.5 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Ib fibres that the pulse fires, of 120 | 0 | 0 | 0 | 0 | 4 | 18 | 61 | 115 |
| Ib interneurons that fire, of 350 | 0 | 0 | 0 | 0 | 0 | 0 | 103 | 338 |
| reflex over the test | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | 0.78 | 0.58 |

- **The pathway grows with the pulse, but too far to the right.** It is not all or none, as the reciprocal one of section 45.4: 18 fibres
  fire no interneuron, 61 fire 103 and 115 fire 338. But it only starts above the motor threshold, where in people the
  inhibition has already stopped growing.
- **It is too strong where it acts,** with `IN IbIn-MN` at 500 nS.

**The measure in people.** [Gritti and Schieppati (1989)](https://doi.org/10.1113/jphysiol.1989.sp017772): healthy people at rest, a pulse of 0.2 to 0.6 ms on the nerve of the medial
gastrocnemius, a test of 10 to 20% of the maximal M wave, points read off the figures to 1 or 2. By the strength of the pulse, 5 ms
before the test, 4 people. The **shape** is the inhibition over the mean of those at 0.9 and 1.0, which is 11.5% of the test:

| strength, times the motor threshold | 0.5 | 0.6 | 0.7 | 0.8 | 0.9 | 1.0 |
|---|---:|---:|---:|---:|---:|---:|
| reflex, % of the test | 100 | 101 | 100 | 94 | 88 | 89 |
| shape | 0.00 | −0.09 | 0.00 | 0.52 | 1.04 | 0.96 |

By the interval, reflex in % of the test:

| | strength | 2 ms | 3 | 4 | 5 | 6 | 7 | 8 | 10 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Gritti and Schieppati (1989), 9 people | 0.8 | 97 | 95 | 97 | 94 | 94 | 97 | 101 | – |
| Delwaide and Oliver (1988), 6 people after a stroke, the side called normal | 0.95 | 107 | 97 | 94 | 87 | 85 | – | 92 | 102 |
| [Hultborn et al. (1987)](https://doi.org/10.1113/jphysiol.1987.sp016680), one person | 0.9 | 89 | – | – | 68 | – | 68 (6.8 ms) | – | 94 |

- **The size** is 11 to 12% in Gritti and Schieppati (1989) and 11.5% in Yanagawa et al. (1991), and 13% in Delwaide and Oliver
  (1988) at 5 ms.
- **The time.** The three agree that the inhibition is small by 2 ms, largest at 5 to 7 ms, and nearly over by 10 ms. The one example
  of Yanagawa et al. (1991) does not: there it is over at 5 ms.
- **What the model cannot have.** People have an earlier inhibition too, largest at 0 ms, which the authors give to the Ia fibres of the
  gastrocnemius. In the model these have no path that inhibits the soleus. It is not part of this search.

**The bands** of the shape. The standard error of the points is 2 to 3 of 11.5, about 0.2:

| strength | 0.5 | 0.6 | 0.7 | 0.8 | 0.9 |
|---|---|---|---|---|---|
| band | at most 0.20 | at most 0.20 | at most 0.25 | 0.25 to 0.80 | 0.75 to 1.25 |

Above 1.0 no source has a value, so 1.2 and 1.5 are told and not judged.

**The grid, closed.** Nothing outside it is run for the choice. The present value in bold, where it is in the grid:

| Parameter | Values |
|---|---|
| F, range of thresholds of the Ib fibres (mA; today 10 to 16) | 6 to 9, 6 to 12, 7 to 9, 7 to 10, 7 to 13, 8 to 10, 8 to 11, 8 to 14 |
| G, synapse of the fibres on the interneurons (`AF Ib-IN IbIn`, `GMAX`, nS) | 600, **300**, 150, 75 |
| T, range of thresholds of the interneurons (mV) | **10 to 20**, 5 to 20, 2 to 20 |

The fibres of people begin to act between 0.7 and 0.8 of the motor threshold, 7.4 to 8.8 mA in the model, and some have to fire before
there is an effect, so F begins at 6 to 8. It does not begin lower because the test pulse, 5.3 to 5.5 mA, would fire them. The
connection, the constant current and the random current of section 45.4 are left out: alone, none of them made the count of #211 grow.

1. **The count,** F × G × T, 96 sets, seeds 1 and 2: the interneurons that fire, with the motoneurons off, which does not depend on
   the H reflex. A set passes when the shape of its count is inside the bands and at least 35 of the 350 interneurons fire at the
   motor threshold.
2. **The reflex.** The three sets ahead of those that passed go on: first the fewest parameters changed, then the smallest sum of squares
   of the difference to the shape of people. `IN IbIn-MN` takes the value of 10, 20, 30, 45, 60, 90 or 120 nS that brings the reflex
   at the motor threshold and 5 ms nearest to 0.885 of the test. In the mean of seeds 1 to 5, a set needs:
   - **size:** 0.85 to 0.92 of the test at the motor threshold and 5 ms;
   - **shape,** now of the reflex at 5 ms, inside the bands;
   - **time,** at the motor threshold, from 2 to 10 ms: the largest inhibition at 4, 5 or 6 ms, and at most half of it at 2 and at 10 ms.
3. **The delay.** A set that fails only in time is run again with 1 ms more in `AF Ib-IN IbIn` (1.3 ms, not 0.3). In the cat this pathway
   has two or three synapses ([Jankowska, McCrea and Mackel, 1981](https://doi.org/10.1113/jphysiol.1981.sp013796);
   [Harrison and Jankowska, 1985](https://doi.org/10.1113/jphysiol.1985.sp015651); only the abstracts were read), and the model has two. The 1 ms for the third is an account of this rule, and not a value of those sources. No other delay may be chosen.
4. **What it may not break.** A set that has size, shape and time is run with the Ib fibres of the soleus and of the gastrocnemii on too,
   with the same F, G and T, seeds 1 to 3. The test reflex at 5.2, 5.5 and 6 mA, and the first reflex of the soleus by a pulse of 5.8 mA
   on the posterior roots, keep at least 0.90 of what they have without these fibres.
5. **Half the step,** seeds 1 to 3, for a set that passed all the others: it is outside no band that it was inside of, and the mean
   reflex at each point differs by at most 0.02.

**How the reflex is read,** by what section 45.5 found:

- **The same pulse with both steps.** The test pulse lasts 1.05 ms with 0.05 and with 0.025 ms, as today with 0.05. The seed keeps its test
  current. The pulse on the Ib fibres is on a nerve with the threshold by current, where the duration does not matter (section 14.3).
- **Three test currents.** The ratio is uneven in the size of the test, so that of a seed is the mean of three: with its test current and
  with 0.1 mA to each side.
- **Seeds.** Five. When a condition of step 2 or 3 is met or missed by less than one standard error of the seeds, seeds 6 to 10 are run
  too, and the mean of the ten decides, whichever way it goes.

**The end.** Of the sets that pass, the first in the order of step 2 is proposed, and the maintainer decides. If none passes, no value
changes, and the notes say what was tried and what each one gives. Longer delays and another duration of the inhibition may then be run to
say what is missing, but they are a diagnosis: no source read has a value for them, and the duration in the model is of the
motoneuron, shared with the reciprocal and the recurrent inhibitions. A value that wins is **provisional** until #249, #267 and #269 close,
because they may change the motor threshold, the reflex and the duration of the pulse. The common peroneal nerve stands for the nerve
of the medial gastrocnemius, as in section 45.3. No profile, no published scenario and no engine changes in this issue before that
decision. The sources reserved in section 42.2 stay closed.

#### The result: no value changes

*2026-12-31.* `python/examples/ib_strength.py`, version 3 of the profile, engine `…-one1-exp1-num1`, step 0.05 ms.

**1. The count: 32 of the 96 sets pass** (seeds 1 and 2). By the order of the rule, the three ahead are F 7 to 10 and F 6 to 12, which change
only the thresholds of the Ib fibres, and F 7 to 9 with G 150. So the strength is within the reach of the parameters that exist: the present
thresholds, 10 to 16 mA, are too high.

**2. The reflex: the three fail in the time.** Seeds 1 to 5, and 6 to 10 too, because a condition of size or of shape was within one
standard error of its limit in each set. Mean of the ten, with the standard error:

| set | `IN IbIn-MN` (nS) | size, at 5 ms | shape at 0.6, 0.7, 0.8, 0.9 | outside |
|---|---:|---:|---|---|
| people | | 0.885 (0.85 to 0.92) | −0.09, 0.00, 0.52, 1.04 | |
| F 7–10 | 90 | 0.837 (0.012) | 0.00, 0.01, 0.45, 0.97 | size, time |
| F 6–12 | 90 | 0.856 (0.013) | 0.00, 0.01, 0.31, 0.80 | time |
| F 7–9, G 150 | 120 | 0.932 (0.008) | 0.00, 0.00, 0.36, 0.99 | size, time |

The reflex over the test, at the motor threshold, by the interval. The rule asks for the largest inhibition at 4, 5 or 6 ms, and at most half of it at 2 and
at 10 ms:

| set | delay (ms) | 2 ms | 3 | 4 | 5 | 6 | 8 | 10 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| people, Delwaide and Oliver (1988) | | 1.07 | 0.97 | 0.94 | 0.87 | 0.85 | 0.92 | 1.02 |
| F 7–10 | 0.3 | 0.42 | 0.66 | 0.79 | 0.84 | 0.86 | 0.90 | 0.92 |
| F 6–12 | 0.3 | 0.46 | 0.70 | 0.80 | 0.86 | 0.89 | 0.91 | 0.92 |
| F 7–9, G 150 | 0.3 | 0.64 | 0.83 | 0.91 | 0.93 | 0.94 | 0.95 | 0.96 |
| F 6–12 | 1.3 | 0.30 | 0.58 | 0.78 | 0.86 | 0.90 | 0.92 | 0.94 |

**3. The delay does not mend it.** F 6 to 12 is the only one that fails only in time, so it is the only one that the rule runs again with 1.3 ms. With
60 nS it has the size and the shape, 0.30 and 0.79 at 0.8 and 0.9, and the inhibition is still largest at 2 ms or before, and stronger there. With
seeds 1 to 5 the size, 0.860 (0.012), was within one standard error of the limit, so seeds 6 to 10 were run too. The values are the mean of the ten, with the size at 0.862 (0.014).

No set passes, so steps 4 and 5 do not apply.

#### Outside the rule: what is missing

None of this chose or excluded a set. F 7 to 10, seeds 1 to 3, with longer delays. For each delay `IN IbIn-MN` is the value of the list that brings the
reflex at 5 ms nearest to that of people:

| delay (ms) | `IN IbIn-MN` (nS) | 2 ms | 3 | 4 | 5 | 6 | 8 | 10 |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 2.3 | 30 | 0.30 | 0.44 | 0.72 | 0.85 | 0.90 | 0.94 | 0.96 |
| 3.3 | 10 | 1.00 | 0.49 | 0.75 | 0.88 | 0.95 | 0.98 | 0.99 |
| 4.3 | 10 | 1.00 | 1.00 | 0.49 | 0.75 | 0.88 | 0.96 | 0.99 |

- **The other two sets with 1.3 ms.** They were run too, before the ten seeds put them outside by size. With F 7 to 10 and 45 nS, and with F 7 to 9, G 150 and 120 nS, the
  reflex at 5 ms is 0.87 and 0.89 and the shape is inside the bands. At 2 ms it is 0.32 and 0.35, so they fail in the time as well (seeds 1 to 5).
- **A delay only moves the curve.** With the same 10 nS, 1 ms more gives the same values 1 ms later. The peak is at 3 ms with 3.3 ms and at 4 ms with 4.3 ms, so with the 0.3 ms of today it would be near 0 ms. With 4.3 ms the inhibition has the time that the rule asks for,
  and is too strong, 0.75 at 5 ms.
- **What is missing is an inhibition that lasts.** In the model it falls to half in 1 ms after its largest value and to a quarter in 2 ms. In the 6 people of Delwaide
  and Oliver it is largest at 6 ms and at 8 ms still has half of it. In the one person of Hultborn et al. it is the same at 5 and at 6.8 ms.
- **So the size at 5 ms hides a stronger effect.** With delays up to 2.3 ms and about the size of people at 5 ms, the reflex at 2 ms falls to 0.30 to 0.64 of the
  test, and in people it is at 0.89 to 1.07.
- **Where it could come from.** The interneurons fire once each, all within 2 ms (F 7 to 10 at 10.8 mA, seeds 1 and 2), and the inhibition is short. A longer inhibition in the motoneuron would change the reciprocal
  and the recurrent ones too. Interneurons that fire spread in time would not. Which of the two people have was not looked for, and neither is
  proposed here.

**What the Ib fibres of the triceps would do.** Step 4 is only for a set that passes, but F 7 to 10 and F 6 to 12, with the output of 90 nS, were run in it. The reflex of the soleus
over that without the Ib fibres, seeds 1 to 3:

| protocol | current (mA) | F 7–10 | F 6–12 |
|---|---:|---:|---:|
| H reflex | 5.2, 5.5, 6 | 0.99, 1.04, 1.03 | 0.99, 1.04, 1.03 |
| H reflex | 7, 8, 10, 12 | 1.02, 0.99, 0.97, 0.97 | 0.97, 0.97, 0.93, 0.93 |
| posterior roots | 5, 5.8 | 1.00, 0.98 | 1.00, 0.98 |
| posterior roots | 7, 9, 12 | 1.01, 0.54, 0.21 | 0.82, 0.44, 0.20 |

At the currents of step 4 both keep the reflexes. Above them, not: lower thresholds take most of the posterior root reflex away at 9 and 12 mA.

**What it changes for who uses the model.** Nothing in the values. A pulse at the motor threshold still gives no Ib inhibition at rest, and a stronger one gives
too much of it. Do not take the size, the threshold or the time of this inhibition from a run.

### 45.7 The reciprocal inhibition: a second source in people, and the roots of the tibialis anterior (issue #270, part 1)

*Written on 2026-12-30; Schieppati et al. (1990) read whole on 2026-12-31.* No simulation was run for this section, and no value changes. It prepares the test of the three sets that
went on to the reflex in section 45.5, which waits for issue #269.

**In short.**

- There is a second source for the strength of the pulse, twelve people, and one for the time course, both at rest. The first agrees with section
  45.4 on where the inhibition begins and on its growth up to the motor threshold, and has nothing above it. The second agrees on the size at 2 and
  3 ms, and not at 4 ms.
- The files of today can give the Ia fibres of the tibialis anterior other thresholds at the nerve than at the roots, with no change of
  the engine. In people the roots do not ask for higher ones.

#### The inhibition by the strength of the pulse

| source | people, at rest | what it gives |
|---|---|---|
| Crone et al. (1987), the source of section 45.4 | the curve of one; the text says that three in detail and ten in trials agree | inhibition from 0.6 of the motor threshold on, half of it at 0.8, and 1.5 times as much at 1.25 |
| [Schieppati et al. (1990)](https://doi.org/10.1113/jphysiol.1990.sp018334), read whole | twelve, seated; 2.5 ms before the test, pulses of 0.5 ms | with the nerve of the tibialis anterior alone, clear from 0.89 of the motor threshold on, on the average; the line through the data starts at 0.58; the largest inhibition, at 0.90 ± 0.09, leaves about 80% of the reflex |
| [Davies (1985)](https://doi.org/10.1016/0304-3940(85)90606-8), **only the abstract was read** | seven, 2 ms before the test | in six of the seven the threshold of the reflex rises from about 0.70 of the motor threshold on, as an exponential of the strength. It measures the threshold of the reflex, and not its size |

- **They agree on where it begins,** near 0.6 of the motor threshold in the first two and 0.70 in the third. In the model as it is, it begins at
  0.30 (section 45.4).
- **They agree on the growth up to the motor threshold.** The line of Schieppati et al. is `17.01 − 0.26 x`, in % of the reflex, with `x` the strength in % of
  the lowest one with a clear inhibition in each person, 0.89 of the motor threshold on the average (R² = 0.41). With that average for all, which is our
  account and not theirs:

  | strength | 0.6 | 0.7 | 0.8 | 0.9 | 1.0 |
  |---|---:|---:|---:|---:|---:|
  | inhibition by the line, % | 0.5 | 3.4 | 6.4 | 9.3 | 12.2 |
  | over that at the motor threshold | 0.04 | 0.28 | 0.52 | 0.76 | 1 |
  | the person of Crone et al. (section 45.4) | 0.14 | 0.43 | 0.52 | 1.05 | 1 |

  So bands 2 and 3 of section 45.4, at most 0.35 at 0.6 and 0.30 to 0.75 at 0.8, now have a group behind them. A straight line cannot say whether the growth
  slows down just before the motor threshold.
- **Above the motor threshold there is still one person.** No pulse of Schieppati et al. was above it. Their saturation is another thing: at the largest strengths, the
  nerves of the tibialis anterior and of the medial gastrocnemius together inhibit no more than each one alone. The band of 1.25 rests on the person of
  Crone et al. alone, and part 2 should give it less weight or none.
- **Not everyone has it.** At rest, a nerve alone gave a clear inhibition in ten of the twelve, even at the largest strength.
- **The abstract says 0.75 where the text says 0.89.** 0.75 is the strength at which the two nerves together begin to inhibit; at it, each alone does nothing (their
  Fig. 2). The first text of this section had 0.75, from the abstract.
- **What it says of the model besides the reciprocal inhibition.** The two nerves together inhibit at strengths at which neither does alone, 0.50 against 0.58 to 0.60 by the
  lines. The authors read it as one pool of interneurons with fibres of both muscles. In the model the interneurons of the
  reciprocal inhibition of the soleus take no fibre of the medial gastrocnemius.
- **In a contraction of the soleus,** 10 to 20% of the maximum, the inhibition was gone in three people, at 0.8 to 1 of the motor threshold.

#### The time course

The reflex over the test, in %, with the standard error where the source gives it:

| source | people, at rest | pulse, times the motor threshold | 2 ms | 3 ms | 4 ms | 5 ms |
|---|---|---:|---:|---:|---:|---:|
| Hirabayashi et al. (2018), the source of section 45.4 | 20 men | 1.0 | 85 | 85 | 88 | 89 |
| [Bhagchandani and Schindler-Ivens (2012)](https://doi.org/10.1016/j.clinph.2012.04.023), Table 2 | 10 | 1.2 | 86.5 (2.4) | 88.3 (4.5) | 96.1 (4.0) | not measured |
| [Howells et al. (2020)](https://doi.org/10.1016/j.clinph.2020.03.028), the authors' version | 17 | 1.4 | largest at 3 to 4 ms; no size of the reflex in the text ᵃ | | | |

ᵃ It gives the change of the threshold of the reflex, mean of 3 and 4 ms: −0.82 ± 2.5% (standard deviation), less than the spread between people. It is
not a size, so it neither confirms nor denies the other two.

- **The first two agree at 2 and 3 ms, and not at 4 ms.** In the first the inhibition lasts to 5 ms. In the second it is no longer
  different from zero at 4 ms (p = 0.36).
- **The interval depends on the electrodes.** Howells et al. put the conditioning electrode some 8 cm farther from the cord than the test
  one, and count 1 to 2 ms for it. In the model the difference is 6 cm (0.66 and 0.60 m), near 1 ms.
- **What it means for section 45.5.** The three sets gave 0.91 at 3 ms and 0.93 to 0.94 at 4 ms, and were left out because the bands, from the
  first source alone, end at 0.90 and 0.93. Those values are above the first source and, at 4 ms, below the second. The verdict stays: the rule
  was written before, and the sets ran at the motor threshold, not at 1.2 times it. The rule of part 2 has to take both sources, each at its own
  strength.

#### The thresholds at the roots and at the nerve

**The files of today can separate them.** In the model the roots are not a second site. They are the same nerve with the electrode 2 cm
from the cord, in a scenario of its own.

- **Each scenario has its own thresholds** (`NEURON_TYPE`, `AXON_THRESHOLD1` and `AXON_THRESHOLD2` of the Ia fibres). Only
  `posterior-root-reflexes` puts the pulse on the roots of the tibialis anterior, and it writes its own, 3.15 to 6.3 mA. It does not take
  the profile. If it did, the changes of a scenario come after those of its profile, and win. So a profile with other thresholds
  leaves that reflex as it is.
- **The current does the same.** The two nerves have a current each (`NERVE`, `PEAK`), and what fires a fibre is the current over its
  threshold.
- **What would need the engine:** one run with pulses at the nerve and at the roots of the same muscle, because each nerve has one site. No
  scenario does it.

**What people say of the roots.** With a pulse on the skin over the lumbar cord, the reflex of the tibialis anterior begins at nearly
the same current as that of the triceps surae:

| source | people | tibialis anterior | triceps surae | ratio |
|---|---|---:|---:|---:|
| [Gorman et al. (2024)](https://doi.org/10.3390/jcm13175008), mean of four positions of the body | 11 | 83 mA | 74 mA (soleus) | 1.12 |
| [Danner et al. (2016)](https://doi.org/10.1371/journal.pone.0147479), mean of three positions of the body ᶜ | 10 | 61.8 mA | 58.9 mA | 1.05 |
| [Saito et al. (2019)](https://doi.org/10.1371/journal.pone.0214818) ᵃ | 19 and 20 men | 38.2 mA | 35.0 mA (soleus) | 1.09 |
| [Hofstoetter et al. (2018)](https://doi.org/10.1371/journal.pone.0192013) ᵇ | 10, with a spinal cord injury | 1.33 | 1.35 | 0.99 |

ᵃ The means are not in the text. They are the error of the measure in mA over the same error in % of the mean, both of its Table 2.
ᵇ Over the lowest threshold of the four muscles of each person.
ᶜ One of the three is prone. The authors say that the responses there are mostly of motor fibres, and that the thresholds there are underestimated, because
five were not reached. So this ratio is not of the reflex alone.

- **The equal thresholds of `posterior-root-reflexes` are near people:** a ratio of 1, against 0.99 to 1.12, and the same range without Danner et al.
- **The thresholds of the three sets are not, at the roots.** With 5 to 15 or 6 to 18 mA there, the tibialis anterior has half of its largest reflex near
  12 mA or at 12 to 16 mA, against 5 to 5.8 mA today (section 45.5).
- **Two sites with two thresholds are to be expected.** The current at the electrode that fires a fibre depends on where the electrode is. In
  a model of the field, a pulse on the skin fires the fibres of the roots most easily where they enter the cord and where they leave the canal
  ([Ladenbauer et al., 2010](https://doi.org/10.1109/TNSRE.2010.2054112), only the abstract was read).

**Proposal for part 2, for the maintainer to decide.** If one of the sets wins, its thresholds go to the profile, for the nerve, and
`posterior-root-reflexes` keeps its own, with these four studies as the reason. No engine changes.

#### Where it was looked for

PubMed and Europe PMC, on 2026-12-30:

- by the abstract, the 467 articles that Europe PMC lists as citing Crone et al. (1985, 1987, 1994), Mizuno et al. (1971) or Iles (1986);
- in full, by a search for the words of the strength and of the interval, 59 open articles on the reciprocal inhibition of the soleus. None varies the
  strength of the pulse at rest;
- in full, the open articles on the reflexes of the roots that have the two muscles.

The sources reserved in section 42.2 were not opened.
