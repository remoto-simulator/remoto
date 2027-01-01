# The engine: reproducibility, the integration step and what it reads

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- The same scenario, with the same seed and the same engine version, gives the same bytes on any
  architecture (section 1).
- At the default step of 0.05 ms the error of discretization of the mean force of the soleus is around
  0.15% with the input fixed. In the stretch-reflex scenario, with the input redrawn, half the step
  lowers that force by 1.3%, and its standard deviation between seeds is 3.5% (sections 2 and 2.2).
- The continuous membrane of the motoneuron needs a lower command than the pulse one in the same
  ankle task, and gives the same torque with higher rates (section 2.1).
- The same motoneuron with the pulse membrane in the NEURON simulator fires the same spikes, each within 0.1 ms in 1 s, at the default step. It took
  corrections that the comparison itself asked for: before them ReMoto fired up to 0.9% faster, and in part of the FR units of the
  ankle profile the potential was wrong for some steps after a spike (section 2.3).
- The configurations of the old database are not the public scenarios: some of them do not fire at
  all, at any duration (section 3).
- Two synaptic events in the same step used to lose charge. Counting both raised the force of the
  scenario measured by about 17% (section 8).
- With a fast command the pulses of the synapses held each other open, and the conductance came out too high (11% at 300 spikes/s per axon). Without
  that, the force of the triceps in the maximal contraction is 3 to 6% lower. In a submaximal one the fall depends on the rate of each axon:
  15 to 18% in the soleus at 333 and 250 spikes/s, and under 2% at the ankle at 45 to 60 (section 8.2).

**What it changes for who uses the model**

- Compare two conditions over several seeds, not with one run of each. `remoto converge` says whether
  a scenario depends on the step.
- Two runs are comparable only when they name the same engine version.
- A field the editor shows as *without effect* is one the engine does not read under the models
  chosen; a test checks each of these marks against the engine (section 9).

## 1. Bit-for-bit reproducibility

**The same scenario, with the same seed and the same engine version, gives byte-identical results
on any architecture.** This holds since the migration from `Math` to `StrictMath` in the core.

Before it, it did not. The language specification allows `Math.pow` and `Math.exp` an error of 1 to
2 ulp, with a platform-specific implementation: the JVM uses architecture intrinsics, which happened
to agree between Linux and Windows on x86-64 and diverged on arm64. Measured in CI, with the engine
suite running on all three platforms: 59/59 on Linux and on Windows, **50/59 on macOS arm64**. Six
of the old database configurations diverged, along with the complete outputs of two scenarios —
consistent with the cause, because 1 ulp only becomes a byte difference once the error accumulates
enough to move a spike across a step boundary.

The migration cost **11.8%** in simulation time, measured before the decision, and required
**regenerating every golden-master reference in a single commit**, because `StrictMath` differs from
the intrinsics on every platform, Linux included. After it, all three give 59/59.

The practical consequence for anyone working on the engine: a red suite after a code change is
**not** platform noise. Regenerating references is a deliberate change of bits and needs the reason
written into the reference file, as it is there.

**A relapse, and the guard against the next one** (21/12/2026). The weight of the tract by size of
issue #159 (engine `tsw1`) came in with `Math.pow`, which on x86-64 gives another last bit than
`StrictMath.pow` in about one argument in ten (197 409 of 2 000 000 at exponent 1.75, bases from
0.02 to 1). The suite passed on Linux and on Windows; on macOS arm64 the five public scenarios with
the setting (A19 to A22 and A24) gave other golden masters, and no other did. Engine `tsw2` computes
the weight with `StrictMath.pow`, and the references of those five scenarios were made again; the
other scenarios do not use the setting and kept theirs. `StrictMathOnlyTest` now fails on any
transcendental function of `Math` in the core, with the file and the line.

**An exponential of the core** (28/12/2026, engine `exp1`, issue #253). What makes a result the same on
every machine is not `StrictMath` itself, but that each operation is specified to the bit. Since Java 17
that holds for the plain arithmetic of `double` too, so a function made only of it is as portable as
`StrictMath`. The exponentials of the channels of the motoneurons and of the synapses now come from
`Exponential`: a table of 2^(j/128), each value with the remainder that the double leaves out, and a
polynomial of degree 5 for the rest, the method of Tang (1989, *ACM Trans. Math. Softw.* 15, 144–157).

| | Largest error found, against the exact value | Time of one call |
|---|---|---|
| `StrictMath.exp` | 0.85 ulp | 19 to 21 ns |
| `Exponential.exp` | 0.51 ulp | 5 to 7 ns |

The error is over 60 000 arguments from −700 to 700, a third of them from −5 to 0; the time, over 4096
arguments from −20 to 0, on a notebook with an Intel Core i5-10210U, Windows 11 and Java 25.0.2. The two
functions give the same double in 90% of 3 million arguments from −700 to 0, and never differ by more than
1 ulp. `ExponentialTest` holds the error and the exact bits, and is what allows the function in the core:
another one needs a test like it. The other functions stay in `StrictMath`, because no profile showed them.

Two changes of the same kind came with it. The powers of the gates, m³, n⁴ and q², are multiplications, and
not `StrictMath.pow`. And the end of a step is computed as (k + 1) h, exactly the start of the next one, and
not as t + h, which in 31% of the steps was another number by a rounding: the conductances at the end of a
step then serve for the start of the next, instead of being computed again.

The 90 public scenarios, at their full duration and with their own seeds, were run with the engine before and
after, and with two other seeds in the engine before:

| | Largest difference between the two engines |
|---|---|
| Spikes that appear or vanish, of 70.1 million | none |
| Instant of a spike, the 80 scenarios without the continuous membrane | 2·10⁻⁸ ms |
| Instant of a spike, the 10 with it | 1.1·10⁻⁵ ms |
| Stored series, relative to the maximum of each, without the continuous membrane | 7·10⁻⁹ |
| Stored series, with it (the sodium conductance of a unit) | 1.3·10⁻⁶ |

Of the spikes, 34 move by more than 10⁻⁶ ms, in three scenarios of the continuous membrane; the integration step is
0.05 ms. The files that change are those of the signals of the stored neurons and of the instants of the spikes, and in
seven scenarios the table of the summary, whose rates come from those instants. The force, the torque, the EMG and the angle are the same, bit for bit, in the 90 scenarios. From one seed to another
the mean forces and torques change by 2.4% in the median of the scenarios. Four scenarios give the same bytes in every file:
`legacy-ankle-impedance`, `legacy-descending-axon`, `legacy-descending-tract` and `legacy-spindle-ramp-stretch`.

The numbers that sections 2.1, 15.3, 17, 23.7, 23.8 and 35 give for A19 to A22 and A24 were measured
again with `tsw2`, by the commands of their campaigns. The runs part from those of `tsw1` only from
the fourth or fifth significant figure, and three numbers moved in the last figure they show: the
torque of A19 at 0° in the force–length table of section 23.7 (24.47 → 24.46 N·m), its mean torque
with pulses on seed 1 in the table of section 2.1 (26.797 → 26.796 N·m), and the top of the torque
of A21 at 300 spikes/s with the SOCDS muscle (219.8 → 219.7 N·m). The maximal torque of A20 is
26.4899 N·m against 26.4897, and its calibration gives the same 197.506 spikes/s at 20%. That of A22
is 198.3 N·m, with the same rates of its S, FR and FF units, its 144.0 spikes/s give 30.0% of it,
and its rows at 30% in section 15.3 came out the same. The runs of A19 with the continuous membrane
in section 2.1 gave the same numbers. The third quartile of the ΔF of A24 in section 35, 0.8247
spikes/s with either engine, read 0.83 and now reads 0.82. Not run again: the rows of A22 at 10 and
50% and those of the other variants of `gKQ` in section 15.3, the row of A22 in the table of section
2.1, and the other tables of those sections that name `tsw1` (the grids of the exponent, the
neighbours of k).

## 2. The integration step

The default step is **0.05 ms**, the value of the published work, and it should not be changed without
readjusting what was published with it. The membrane advances by a method of fourth order: the Runge-Kutta
of the original in the continuous membrane and, since engine `evt1`, an implicit one in the pulse membrane
(section 2.3).

The membrane has local error O(h⁴), and with a membrane τ in milliseconds the ODE error is orders of
magnitude smaller than the effects below. **Lowering the step "to integrate better" attacks the
wrong cause.** ReMoto is a hybrid system — continuous equations plus discrete threshold events — and
the step sensitivity comes from event detection pinned to the grid, not from the integrator (with one
exception, found later and corrected: the stability of the FR units of the ankle profile, section 2.3).
Four channels:

| channel | what it is | order |
|---|---|---|
| spike instant | the spike was stamped at the step boundary, not at the crossing | O(h) |
| spike existence | a peak that crosses the threshold between two samples does not exist | categorical |
| refractory gate | `t − last > refractory` compares instants that are already quantised | O(h), compounded |
| pulses | the pulses of the channels and of the synapses started or ended at the evaluation that found them due | O(h), compounded |

The last is fixed since engine `evt1` (section 2.3). The first and the third are **fixed**: `Membrane.somaSpikeTime()` interpolates the instant within
the step. The effect was measurable and had a sign — with a 5 ms refractory period and a 0.05 ms
step, 5 ÷ 0.05 is exactly 100, the first eligible point is the 101st, and the interval came out at
**5.05 ms**, that is 198.02 Hz instead of 200. The second channel is a modelling decision, not a
numerical fix: detecting a sub-step peak **creates spikes the original model does not have**.

`StepConvergenceTest` pins what is a defect — the **set** of output series must not depend on the
step — and deliberately does **not** pin a tolerance on values. Freezing one of today's numbers as a
bound would treat the current state as the correct one.

To measure a scenario, use `remoto converge <scenario>`: it runs with the step from the file, half of
it and a quarter of it, compares mean force, spike count and the instant of the first spike, and
returns 0 when stable and 3 when sensitive. A spike that appears or disappears is treated as
categorical, with no tolerance. The command takes `--seeds` because **part of the variation between
steps is the realisation of the random draw, not discretisation**: with a fixed realisation,
convergence is of order ≈ 1 and the error at 0.05 ms is around 0.15%. Comparing two steps with one
run each measures both things added together, and the spread across seeds is of the same order as
the difference between steps. How far the seed alone moves a result, and how many seeds a
comparison needs, is in section 2.2.

### 2.1 The two membranes of the motoneuron, step by step

The numbers above come from scenarios with the pulse membrane. The continuous-kinetics membrane
(new in ReMoto 4, chosen by scenario) was measured in the same terms for issue #47, first on
isolated motoneurons: three of the 900 of the soleus of `legacy-bistability` (the first slow
one, a fast fatigue-resistant one and the last fast one; units 1, 825 and 900), built by the
factory of the engine with each membrane and `gammaCa` 0.3 and 0.05, and characterised by
`MotoneuronCharacterization` at 0.1, 0.05, 0.025, 0.0125 and 0.00625 ms. The currents of the f–I
points are multiples of the rheobase found at the finest step, the same at every step. The continuous
membrane was measured with engine `jst1` (issue #223), and the pulse one with `evt1` (issue #219, 2026-12-25), with each
rule of its calcium current. Every measure starts from the membrane at rest, as new. `MotoneuronStepSurveyTest`
writes the whole table with `-Dremoto.step.survey=FILE`.

**Until engine `nap1` the continuous membrane had no persistent sodium (issue #221).** Its conductance was 1e8
times smaller than its density asks for: the area of the soma, in cm², was multiplied as if it were in
µm². In this section, a number of this membrane that does not name engine `nap1` or a later one was measured
without that current.

Error of the default step, 0.05 ms, against 0.00625 ms (range over the three units and the two
levels):

| quantity | pulse membrane, calcium `"original"` | pulse membrane, calcium `"sustained"` | continuous membrane |
|---|---|---|---|
| input resistance | none (0.0000%) | none (0.0000%) | none (0.0000%) |
| time constant | 0.006 to 0.014%, order 2 | the same | 0.09 to 0.19%, order 1 |
| rheobase | −2.7 to −0.04%, not converging | none: the same at every step | none: the same to the 0.0002 nA of the search |
| rate at 1.1 to 3 times the rheobase | −0.4 to +2.8%; **+4.3 and +24%** in one unit (below) | within 0.03% | 0.002% or less |
| amplitude of the afterhyperpolarisation, with the calcium current | −0.12 to +0.06% | −0.08 to +0.02% | −0.07 to −0.06% |
| duration of the afterhyperpolarisation, with the calcium current | −0.32 to +0.56% | +0.01 to +0.12% | +0.01 to +0.12% |

Before `evt1` the pulse membrane with `"original"` had −6.0 to +4.6% in the rates, and −2.7 to −1.6% and −0.34 to +0.20% in the
afterhyperpolarisation, which `MotoneuronCharacterization` then measured without the calcium current.

- **In the continuous membrane the default step gives the rates of the finest one**, since the potentials and the gates
  advance together (engine `jst1`, issue #223). While they took turns the rates were off by −0.84 to +0.10% and the
  amplitude of the afterhyperpolarisation by +1.0 to +2.3%. The comparison with NEURON is in section 43.2, in
  [Motoneurons](motoneurons.md). That "time constant" is not passive in this membrane — 58 ms in
  the smallest unit with `gammaCa` 0.3, 22 ms with 0.05, against 11.5 ms in the pulse membrane:
  the persistent currents are already open at the 0.5 nA of the probe.
- **The pulse membrane does not converge smoothly with the calcium rule `"original"`**, that of a file without the setting: the
  rheobase of the smallest unit with `gammaCa` 0.3 reads 3.459, 3.297, 3.053, 3.459 and 3.388 nA from the
  coarsest to the finest step, before and after `evt1`. At 1.1 times the last one that unit fires at 8.7, 8.6, 9.9, 7.4 and
  7.0 spikes/s, and at 1.5 times at 14.3, 14.1, 13.2, 13.6 and 13.5: the two large errors of the table. That
  rule inverts the gate at each step or two while the soma is above its threshold, so the current depends on the step; it is
  not the integrator. With `"sustained"`, the rule of the ankle profile, the same unit has the same rheobase at every step
  and its rates are within 0.03%.
- **A coarser step no longer spoils the continuous membrane.** Until `jst1`, at 0.1 ms and 3 times the rheobase, with
  `gammaCa` 0.05, unit 825 read 172 spikes/s where the finer steps read 140 to 141. Now this membrane takes a step above
  0.05 ms in parts of 0.05 ms or less, and reads 141 at every step.
- **Above the range in which they fire repetitively, the motoneurons of the continuous membrane
  stop**: at 3 times the rheobase in the largest unit (63 to 67 nA) the soma fires once and stays
  at 39 mV — depolarisation block. The pulse membrane has no such state and reads the
  ceiling of the refractory period, 200 spikes/s. Just below the block, an action potential that
  comes less than a refractory period after the last one is not reported, and the reported rate
  can fall.

**What that measurement found: a spike that was not an action potential** (fixed in engine `ap1`).
The soma of either membrane reported a spike on every step with its potential above the threshold
of the neuron and the refractory period over. In the pulse membrane that is the model: the spike
opens the pulses. In the continuous one the smallest motoneurons pass their threshold (12.5 mV) in
a slow rise, long before the action potential or without one, and reported 200 spikes per second
meanwhile. The f–I curve of unit 1 fell with the current, and 45% of the spikes of the public
scenario came exactly one refractory period after the previous one of the same unit. A spike in
that membrane is now the upward crossing of 40 mV above rest, re-armed below 20 mV
(`ContinuousMotoneuronMembrane`), and the thresholds of the neuron are not read by it. The two
levels are a choice of this version, not of a published model: between the highest potential of a
soma that is not firing (under 20 mV on a plateau, 36 to 41 mV in block) and the peak of an action
potential (55 to 85 mV), and the 40 mV is the half-voltage of the sodium gates. `MotoneuronStepTest`
pins the defect and no value: at every step, in the range of repetitive firing, no interval equal
to the refractory period and a rate that rises with the current.

**The same question on the network.** The scenario `legacy-bistability` (900 soleus
motoneurons with the continuous membrane, 8 s, seed 17, engine `ap1`) was run with
`remoto converge` at 0.05, 0.025 and 0.0125 ms, with `gammaCa` 0.3 (as stored) and 0.05, over the
whole run and over the last 2 s, when there is no command. The noise floor is the spread of three
seeds at 0.05 ms. The mean force of the soleus:

| `gammaCa` | window | 0.05 ms | 0.025 ms | 0.0125 ms | change, step to step | spread between seeds |
|---|---|---|---|---|---|---|
| 0.3 | 0 to 8 s | 1236.2 N | 1230.6 N | 1229.2 N | 0.46%, then 0.11% | 1.13% |
| 0.3 | 6 to 8 s | 347.80 N | 347.61 N | 346.41 N | 0.05%, then 0.35% | 0.09% |
| 0.05 | 0 to 8 s | 43.7 N | 39.7 N | 41.2 N | 9.1%, then 3.8% | 17.7% |
| 0.05 | 6 to 8 s | 0.00004 N | 0.00003 N | 0.00003 N | 11.7%, then 0.6% | 7.4% |

- **What the documentation says about the scenario holds at the three steps.** With 0.3 the
  motoneurons fire to the end without command: 9426, 9433 and 9438 spikes in the last 2 s. With
  0.05 there is no spike at all in the last 2 s, at any step.
- **Over the whole run the step moves the force less than the seed does**, in both conditions.
  With 0.05 the percentages are large because the pool is near its recruitment threshold for most
  of the ramp (280 units fire, 3300 to 3600 spikes in all): the spread between seeds, 17.7%, is the
  size of the effect of anything on that condition, the step included.
- **In the self-sustained discharge the step is not below the seed.** In the last 2 s with 0.3 the
  force is almost independent of the seed (0.09%: the command is off and the discharge is of the
  motoneurons alone), and halving the step from 0.025 to 0.0125 ms moves it by 0.35%, 1.2 N in 347.
  That is under the 1% the tool takes as tolerance, and it does not shrink with the step in these
  three points. Whether it converges below 0.0125 ms was not measured.
- **The one verdict of "sensitive to the step" is about a force of 0.00004 N**: the tail of the
  last twitches with 0.05, four seconds after the last spike. It says nothing about the behaviour.
- **The boundary between the two behaviours does not move with the step.** Units of the soleus
  firing at the first peak (0.9 to 1.1 s), at the trough between the cycles (1.95 to 2.05 s) and
  without command (6 to 8 s), one run of each, seed 17:

  | `gammaCa` | 0.05 ms | 0.025 ms |
  |---|---|---|
  | 0.05 | 274, 0, 0; last spike at 3.42 s | 261, 0, 0; last spike at 3.47 s |
  | 0.2 | 717, 0, 0 | 709, 0, 0 |
  | 0.3 | 811, 326, 310; 346.5 N in the last second | 811, 323, 308; 346.8 N |

  At both steps the pool goes from one behaviour to the other between 0.2 and 0.3. Where inside
  that interval was not measured, at either step, and the counts are of one seed: the number of
  units recruited at the peak with the low levels changes by about 5% with the step, which the
  spread between seeds of that condition covers.

  **Engine `gnp1` moved these numbers a little** (issue #79). The persistent sodium ran from 0.43
  to 0.67 mS/cm² in each type of motoneuron and now runs along the pool, so unit 825 of the
  isolated motoneurons above went from 0.548 to 0.650 mS/cm², and units 1 and 900 kept theirs; the
  numbers of unit 825 in this section are those of the old default. On the network, at 0.05 ms,
  seed 17: 811, 325, 310 and 346.5 N with 0.3, and 274, 0, 0 with the last spike at 3.42 s with
  0.05. The other steps and levels were not run again.

- **With the persistent sodium (engine `jst1`, 2026-12-26) the two behaviours stay, and more units keep firing.** The same
  scenario and the same windows. Seed 17:

  | `gammaCa` | step (ms) | units at the first peak, at the trough, without command | last spike | mean force, 0 to 8 s | 6 to 8 s |
  |---|---|---|---|---|---|
  | 0.3 | 0.05 | 816, 496, 494 | end | 1682.7 N | 925.5 N |
  | 0.3 | 0.025 | 815, 496, 493 | end | 1678.2 N | 924.6 N |
  | 0.25 | 0.05 | 811, 201, 187 | end | 1091.1 N | 114.2 N |
  | 0.2 | 0.05 | 789, 0, 0 | 3.89 s | 743.0 N | 0.002 N |
  | 0.2 | 0.025 | 783, 0, 0 | 3.93 s | 730.3 N | 0.002 N |
  | 0.05 | 0.05 | 364, 0, 0 | 3.57 s | 84.4 N | 0.0001 N |
  | 0.05 | 0.025 | 355, 0, 0 | 3.54 s | 79.1 N | 0.0001 N |

  - The pool goes from one behaviour to the other between 0.2 and 0.25.
  - Halving the step moves the force with 0.3 by 0.27% over the whole run and by 0.09% without command. Seeds 17, 18 and 19 at 0.05 ms
    spread over 0.45% (1682.7 to 1690.3 N) and 0.32% (922.5 to 925.5 N). With 0.05 it moves the force by 6.3%, and the seeds spread over 10%
    (78.9 to 87.0 N). The step of 0.0125 ms was not run with this engine.

The weekly workflow (`full-duration.yml`, issue #46) checks the two categorical claims on the 8 s of
the scenario at the default step.

*From here to the end of this section the numbers of the continuous membrane are of engines until 4.11.0, without the persistent sodium. The
last part has the nine scenarios with the engine of 4.12.0, and says which two conclusions changed.*

**The two membranes in the ankle tasks: the continuous one needs a lower command** (issue #81). The
six ReMoto_AIDP scenarios have the pulse membrane and the descending command of ReMoto_AIDP. With
`legacy.settings.cdMotoneuronModel` set to `mnModelContinuous` and nothing else changed, the same
command gives more force. At seed 1, 12 s, the mean over 4 to 10 s:

- in `legacy-force-task`, a torque of −93.65 N·m against −83.11 with pulses;
- in `legacy-position-task`, a mean angle of −0.929° against −0.115°.

The plateau of the command after the first 2 s (`legacy.settings.tractSeries`, `DT:CM_ext`) that
gives the continuous membrane the mean of the pulse one was found by a search on one seed:
**180.5 spikes/s in the force task instead of 250, and 61.4 in the position task instead of
72.46**. At seed 1, they give −83.44 N·m (0.4% from the pulse membrane) and −0.139°. The search
used engine `gnp1`; `rate1` changes only negative rates of the tract, which these runs do not have.
The runs of this section predate the random positions of the motor units in the six scenarios
(`muDistribution` 2, issue #85). Those positions take draws from the random sequence, so each seed
is now another realization and the numbers here do not repeat bit for bit.

- **In the force task the same torque comes from higher rates.** The median rate of the soleus,
  the medial and the lateral gastrocnemius is 50.5, 47.5 and 45.6 spikes/s with the continuous
  membrane and 31.5, 29.9 and 29.7 with pulses, with almost the same units active (828, 378 and 165
  against 831, 384 and 168). One seed.
- **In the position task, with the same mean angle, the continuous membrane fires more irregularly
  and the angle varies more.** Seeds 1 to 5, the window of 4 to 10 s; mean ± standard deviation
  between seeds, and the difference paired by seed with the 95% interval of Student's t with 4
  degrees of freedom:

  | | pulse, 72.46/s | continuous, 61.4/s | continuous − pulse |
  |---|---|---|---|
  | mean angle | −0.100 ± 0.039° | −0.106 ± 0.055° | −0.007° (−0.036 to +0.023) |
  | standard deviation of the angle | 0.068 ± 0.007° | 0.121 ± 0.014° | +0.052° (+0.035 to +0.070) |
  | median CV of the interspike interval, SOL / MG / LG | 0.19 / 0.14 / 0.11 | 0.54 / 0.38 / 0.33 | |
  | median rate of the soleus | 9.9 ± 0.3 spikes/s | 7.5 ± 0.5 spikes/s | −2.4 (−2.8 to −2.0) |

  The standard deviation of the angle is larger with the continuous membrane at every one of the
  five seeds, by 1.53 to 2.13 times, and that of the muscle torque by the same ratio. With the
  command of the program, 72.46 spikes/s, the two membranes fire with the same CV (0.16 and 0.18 in
  the soleus at seed 1): the irregularity comes with the lower command. A hypothesis, not tested:
  near its recruitment threshold the continuous membrane follows the synaptic noise more.
- **The difference is not an effect of the step.** Seeds 1 to 3 at 0.025 ms: the pulse membrane
  moves its standard deviation of the angle by 0.5% (0.0681 to 0.0677°, the mean of the three
  seeds), and the continuous one by −6% (0.125 to 0.117°), which three seeds per step cannot tell
  from the spread between seeds (Welch's t, p = 0.18). Paired by seed at 0.025 ms, the ratio of
  the standard deviations is 1.73 (1.63 to 1.83) against 1.86 (1.53 to 2.13) at 0.05 ms, the CV of
  the soleus 2.82 times against 2.76, and the mean angles stay equal. The steps are compared by
  their means, not paired: a change of step changes the draws of a seed (section 2.2).
- **The two membranes cost the same, before `jst1`** (now the continuous one takes about 12% longer, section 43.2). `legacy-position-task` at seed 1, one run at a time with
  8 threads on an otherwise idle machine (Intel Core i5-10210U, Java 25.0.2, `-Xmx8g`), twice each:
  471 and 499 s with pulses, 488 and 475 s with the continuous membrane, about 40 times real time.
  The repeated runs gave byte-identical results; their manifests differ only in the id and the
  times of the run.

A comparison between two conditions of these tasks, two subjects or two commands, has to use the
same membrane in both. Changing the membrane alone, at the same mean angle, multiplies the standard
deviation of the angle by about 1.8. The six ReMoto_AIDP scenarios of the program keep the pulse
membrane and its command; `legacy-position-task-continuous` is the position task of S0 with the
continuous membrane and the plateau of 61.4 spikes/s (61.391 in the file), at seed 1, with the
motor units at random like the six. With them, at seed 1, the mean angle is −0.126° against
−0.120° in `legacy-position-task`, and its standard deviation 0.131° against 0.058°, 2.2 times:
the mean stays calibrated and the variability stays larger. Without the random positions the
scenario repeats, byte for byte, the run of this section at seed 1.

**S1 and S2 with the continuous membrane** (issue #119). The position tasks of S1 and S2
(`legacy-position-task-demyelinated` and `-s2`) were run with `cdMotoneuronModel` set to `mnModelContinuous`,
the units at random as in the six, and only the plateau of the command changed:

- **S1** takes the command of `legacy-position-task-continuous`, 61.391 spikes/s, as its pulse
  version takes that of S0, 72.46.
- **S2** had two candidates:
  - **the ratio** of the commands of the article carried to the continuous membrane:
    131.6/72.46 × 61.391 = 111.47 spikes/s;
  - **a search**, as for S0, for the plateau that gives the continuous membrane the mean angle of S2
    with pulses at seed 1 (12 s, window 4 to 10 s): 96.66 spikes/s, −0.166° against −0.162°.

  The angle is far from linear in the command. At seed 1 it was +0.018° at 93 spikes/s, −0.120° at
  96, −0.180° at 97, −0.360° at 100, −1.03° at 111.47 and −2.22° at 122. The search used one seed,
  like that of S0.

Seeds 1 to 5, 0.05 ms, window 4 to 10 s, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`. Mean ± standard
deviation between seeds; the CV and the rate are the medians over the units of the soleus whose
spikes reach the muscle:

| condition | command (spikes/s) | mean angle | SD of the angle | CV of the ISI, SOL | rate, SOL (spikes/s) | SOL units reaching the muscle |
|---|---|---|---|---|---|---|
| S0, pulse | 72.46 | −0.095 ± 0.057° | 0.064 ± 0.007° | 0.178 | 10.0 ± 0.3 | 259 ± 13 |
| S0, continuous | 61.391 | −0.103 ± 0.059° | 0.119 ± 0.016° | 0.542 | 7.6 ± 0.7 | 272 ± 13 |
| S1, pulse | 72.46 | −0.150 ± 0.063° | 0.093 ± 0.016° | 0.215 | 9.9 ± 0.4 | 268 ± 13 |
| S1, continuous | 61.391 | −0.185 ± 0.067° | 0.189 ± 0.024° | 0.654 | 7.9 ± 0.4 | 284 ± 10 |
| S2, pulse | 131.58 | −0.043 ± 0.113° | 0.131 ± 0.023° | 0.442 | 4.4 ± 0.7 | 73 ± 9 |
| S2, continuous, search | 96.66 | −0.069 ± 0.097° | 0.235 ± 0.035° | 0.617 | 4.1 ± 0.7 | 83 ± 9 |
| S2, continuous, ratio | 111.47 | −1.213 ± 0.130° | 0.181 ± 0.055° | 0.408 | 8.9 ± 3.3 | 120 ± 15 |

The ratio of the standard deviation of the angle to that of S0 within each membrane, paired by
seed, with the 95% interval of Student's t (4 degrees of freedom), and the ratio of the two ratios:

| | pulse | continuous | continuous / pulse |
|---|---|---|---|
| S1 / S0 | 1.45 (1.27 to 1.63) | 1.59 (1.44 to 1.74) | 1.11 (0.88 to 1.34) |
| S2 / S0, search | 2.05 (1.65 to 2.45) | 1.98 (1.71 to 2.25) | 0.98 (0.89 to 1.06) |
| S2 / S0, ratio | 2.05 (1.65 to 2.45) | 1.58 (0.80 to 2.35) | 0.80 (0.38 to 1.21) |

- **With the search, the continuous membrane keeps the effect of each condition.** S1 and S2 raise
  the standard deviation of the angle over S0 in the same proportion as with pulses, and the
  interval of the ratio of the ratios contains 1. The membrane, at the same condition and mean
  angle, multiplies the standard deviation by about 2: 1.87 in S0, 2.04 in S1 and 1.82 in S2.
  With the standard deviation of the article (20 Hz low-pass, detrended) the ratios of the ratios
  are 1.02 (0.89 to 1.14) and 0.90 (0.71 to 1.08), and contain 1 too.
- **The ratio misses the target.** At 111.47 spikes/s the foot of S2 is at −1.21° against −0.04°
  with pulses, a paired difference of −1.17° (−1.39 to −0.95). More units reach the muscle (120
  against 73) and they fire faster (8.9 against 4.4 spikes/s), so its standard deviation and CV
  are those of another operating point. Which rule S2 takes is a choice of model for the authors:
  the search gives the continuous membrane the mean angle of S2 with pulses, as the command of S0
  does; the ratio keeps the proportion of the commands of the article and not the angle.
- **In S2 the blocked units fire faster at the soma with the continuous membrane.** With both
  membranes, 581 to 585 units of the soleus fire at the soma and never reach the terminal: the 585
  slowest of the axon conduction block of 0.65. With pulses they fire at 19.4 spikes/s (CV 0.06);
  with the continuous membrane at 26.0 with the search and 30.1 with the ratio (CV 0.14 and 0.06).
  None of that reaches the muscle; the CV and the rate of the table are those of the terminal.
- **No depolarisation block.** In the six motoneurons of the soleus that store their signals
  (units 1, 400, 801, 825, 851 and 875), the soma stays between 25 and 50 mV above rest:
  - for at most 1.3% of the window, in unit 1, and 0.3 to 0.9% in unit 400 in S2;
  - for at most 0.2 ms at a time, which is the passage of an action potential.

  The highest potentials are 69 to 83 mV, the peaks, in units 1 and 400. Units 801 to 875 do not
  fire and reach at most 15 mV. The block of the isolated motoneurons above holds 36 to 41 mV for
  good.

  A few more units stop with the continuous membrane in S0 and S1: they fire between 2.5 and 4 s
  and not between 10 and 12 s.
  - Per run, 6 ± 4 in S0 and 8 ± 2 in S1, against 0 ± 1 and 4 ± 5 with pulses.
  - In S2 with the search, one unit stops in the five runs.
  - They are units 115 to 361, near the top of the recruited range, as are those that stop with
    pulses (140 to 312 in S1).
  - Whether they stop by block or by falling below their threshold was not measured: none of the
    six that store signals is among them.
- **The step does not change these results.** Seeds 1 to 3 were run again at 0.025 ms. The two
  steps are compared by their means, with Welch's t, not paired: a change of step changes the draws
  of a seed (section 2.2).
  - The standard deviation of the angle moves by −6% to +11% in the seven conditions, none with
    p under 0.05, the lowest 0.08 (S0, continuous, 0.125 to 0.117°).
  - The CV and the rate of the soleus move by under 6%, none with p under 0.1.
  - The mean angle moves in one of the seven conditions: S1, continuous, from −0.194 to −0.210°
    (p = 0.03). That is one of 28 comparisons, as many as chance gives at the 5% level.
  - Paired by seed at 0.025 ms, the ratio of the ratios of the standard deviation of the angle is
    1.31 (0.77 to 1.84) for S1 and 1.10 (0.96 to 1.25) for S2 with the search. With the same three
    seeds at 0.05 ms they are 1.00 (0.73 to 1.27) and 0.99 (0.77 to 1.20).
  - The membrane, at the same condition, multiplies the standard deviation by 2.18 and 1.86
    against 1.99 and 1.97.
  - The soma of the six motoneurons stays between 25 and 50 mV for at most 1.27% of the window
    and 0.2 ms at a time, and 580 to 585 units stay blocked in the axon in S2.
  - Only the count of the units that stop moves with the draws: S1, continuous, gives 23, 2 and 9
    at 0.025 ms against 8, 7 and 7 at 0.05 ms.

**What this leaves for the scenarios.**
- **S1 at 61.391 spikes/s and S2 at 96.66 spikes/s meet what issue #119 asked of them.** They run
  to the end at both steps, and the mean angle stays with that of the pulse membrane. There is no
  depolarisation block. The effect of each condition on the variability of the angle is that of
  the pulse membrane.
- **S1 is the public scenario `legacy-position-task-demyelinated-continuous` (G8).** It is the run of seed 1
  above, with only its name and description changed: the mean angle is −0.188° against −0.165° in
  `legacy-position-task-demyelinated`, and its standard deviation 0.184° against 0.092°.
- **S2 is the public scenario `legacy-position-task-conduction-block-continuous` (G9), with the plateau of the
  search.** It is the run of seed 1 above at 96.66 spikes/s, with only its name and description
  changed: the mean angle is −0.166° against −0.162° in `legacy-position-task-conduction-block`, and its standard
  deviation 0.262° against 0.131°. With the ratio, 111.47 spikes/s, S2 does not reach the target of
  the angle. Which of the two rules S2 should follow is still open in issue #119; if it is the
  ratio, G9 changes with it.

**The force task of S0, S1 and S2 with the continuous membrane** (issue #137). The three force
tasks have the same command, a plateau of 250 spikes/s after the first 2 s: the loss of torque of
S1 and S2 under the same command is the effect itself. So the continuous membrane takes one plateau
for the three subjects, and there is no rule of S2 to choose. The plateau of 180.5 spikes/s found
above for S0 predates the random positions of the units. With them, at seed 1, 12 s, the mean
torque over 4 to 10 s is:

| plateau (spikes/s) | 176 | 180.5 | 185 | 250, pulse membrane |
|---|---|---|---|---|
| mean torque | −82.66 N·m | −83.27 N·m | −83.89 N·m | −83.04 N·m |

At 180.5 the continuous membrane is 0.29% from the pulse one, inside the 0.4% accepted above, so
the plateau stays. The copies of `legacy-force-task`, `-s1` and `-s2` change
`cdMotoneuronModel` and that plateau, and nothing else: the conduction velocities, the block of S2
and the random positions of the units are those of the scenarios.

Seeds 1 to 5, 0.05 ms, window 4 to 10 s, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`. Mean ± standard
deviation between seeds. The standard deviation and the CV of the torque are those of the article
(20 Hz low-pass, fourth-order Butterworth in zero phase, detrended). The rate and the CV of the
interspike interval are the medians over the units whose spikes reach the muscle, with at least
three intervals:

| condition | torque (N·m) | SD of the torque (N·m) | CV of the torque | rate, SOL / MG / LG (spikes/s) | CV of the ISI, SOL | units reaching the muscle, SOL / MG / LG |
|---|---|---|---|---|---|---|
| S0, pulse | −82.84 ± 0.16 | 0.185 ± 0.029 | 0.224 ± 0.035% | 31.4 / 30.0 / 29.8 | 0.055 | 828 / 387 / 168 |
| S0, continuous | −83.04 ± 0.20 | 0.180 ± 0.018 | 0.216 ± 0.023% | 50.1 / 47.1 / 46.6 | 0.074 | 826 / 376 / 163 |
| S1, pulse | −82.84 ± 0.16 | 0.204 ± 0.033 | 0.246 ± 0.039% | 31.4 / 30.0 / 29.8 | 0.056 | 828 / 386 / 168 |
| S1, continuous | −83.06 ± 0.19 | 0.192 ± 0.025 | 0.231 ± 0.030% | 50.2 / 47.2 / 46.8 | 0.074 | 825 / 376 / 164 |
| S2, pulse | −40.07 ± 0.16 | 0.140 ± 0.026 | 0.350 ± 0.064% | 26.3 / – / – | 0.067 | 244 / 4 / 2 |
| S2, continuous | −40.13 ± 0.20 | 0.121 ± 0.032 | 0.301 ± 0.080% | 38.1 / – / – | 0.094 | 240 / 1 / 1 |

In S2 the few units of the gastrocnemii that reach the muscle seldom have three intervals, so they
have no rate (–). The ratio of each subject to S0 within each membrane, paired by seed, with the
95% interval of Student's t (4 degrees of freedom), and the ratio of the two ratios:

| | pulse | continuous | continuous / pulse |
|---|---|---|---|
| mean torque, S1 / S0 | 1.000 (0.999 to 1.001) | 1.000 (1.000 to 1.001) | 1.000 (0.999 to 1.001) |
| mean torque, S2 / S0 | 0.484 (0.482 to 0.485) | 0.483 (0.481 to 0.486) | 0.999 (0.996 to 1.002) |
| SD of the torque, S1 / S0 | 1.10 (0.98 to 1.23) | 1.08 (0.88 to 1.27) | 0.98 (0.81 to 1.15) |
| SD of the torque, S2 / S0 | 0.78 (0.51 to 1.05) | 0.68 (0.42 to 0.94) | 0.88 (0.75 to 1.01) |

- **The continuous membrane keeps the effect of each subject on the mean torque**, to the
  thousandth.
- **In the force task the membrane does not change the variability of the torque.** In S0 the
  ratio of the standard deviations, continuous over pulse, is 0.99 (0.73 to 1.26). In the position
  task, at the same mean angle, the continuous membrane nearly doubles that of the angle (above).
  There the command is near the recruitment threshold; here, at the maximum voluntary contraction
  of the program, the units fire at 50 spikes/s with a CV of 0.07. That the distance to the
  threshold is the reason is a hypothesis, not tested.
- **The same torque comes from higher rates**, as the one seed above showed: 1.60 times in the
  soleus, 1.57 in the medial and 1.56 in the lateral gastrocnemius, with the CV of the interspike
  interval 1.34 to 1.37 times, and almost the same units active.
- **Five seeds do not settle whether the continuous membrane lowers the standard deviation of S2
  a little more than the pulse one.** The ratio of the ratios is 0.88 (0.75 to 1.01) with the
  standard deviation of the article and 0.85 (0.73 to 0.97) with the raw one. The CV of the torque
  of S2 over that of S0 is 1.60 (1.05 to 2.16) with pulses and 1.41 (0.88 to 1.94) with the
  continuous membrane.
- **In S2 the block silences almost all the gastrocnemii, with either membrane.** At the maximum
  voluntary contraction of the program, S0 recruits up to unit ~424 of the 600 of the medial
  gastrocnemius and ~173 of the 260 of the lateral (seed 1), just above the 65% that the block cuts
  (units 1 to 390 and 1 to 169).
  - In S2, 375 to 392 units of the medial gastrocnemius fire at the soma, and 2 to 6 reach the
    muscle with pulses, 0 to 2 with the continuous membrane. In the lateral, 162 to 171 fire, and
    0 to 4 and 0 to 2 reach it.
  - The mean force of the medial gastrocnemius falls from 200 N to 5 N, that of the lateral from
    85 N to 1.3 N, and that of the soleus from 2139 N to 1170 N. The torque of S2 is almost all of
    the soleus.
  - This holds for `legacy-force-task-conduction-block` as published. The 5 N of the medial gastrocnemius are
    constant over the window, with no unit reaching the muscle; that they are its passive force is
    a hypothesis.
- **The units of the soleus that pass the block fire as in S0.** In S2 the median rate at the
  terminal falls more with the continuous membrane (0.76 times against 0.84) and the CV rises more,
  but at the soma the rate of S2 is that of S0. In each of the ten runs, the rate and the CV at the
  terminal in S2 are those of the soma of S0 restricted to the units above 585 (the rate within
  1.2%). The units of high index fire more slowly than the median of the pool, and more so with the
  continuous membrane: the difference is which units are counted.
- **No depolarisation block**, with the high command of this task. In the six motoneurons of the
  soleus that store their signals, the soma stays between 25 and 50 mV above rest for at most 2.35%
  of the window (unit 1, continuous membrane) and for at most 0.3 ms at a time; the highest
  potentials, 63 to 76 mV, are the peaks. 0 to 4 units per run stop (they fire between 2.5 and 4 s
  and not between 10 and 12 s), with either membrane. In S2, 585 units of the soleus fire at the
  soma and never reach the terminal, in all ten runs.
- **The step does not change these results.** Seeds 1 to 3 were run again at 0.025 ms. As in the
  position task, the two steps are compared by their means, with Welch's t, not paired: a change of
  step changes the draws of a seed (section 2.2).
  - With the continuous membrane the mean torque falls in magnitude by 0.15 to 0.19% (p 0.47 to
    0.70), and its standard deviation moves by −1% to +20%, the lowest p 0.09 (S0, 0.182 to
    0.217 N·m). The median rate and the CV of the interspike interval of the soleus move by under
    2%. One of these 12 comparisons has p under 0.05, the rate of S1, from 50.26 to 50.11
    spikes/s (p = 0.04): about what chance gives at the 5% level.
  - With the pulse membrane the mean torque falls in magnitude by 0.43 to 0.48% (p 0.07 to 0.25),
    and its standard deviation moves within the spread between seeds. But the soleus fires 1.1 to
    1.2% slower at 0.025 ms (31.41 to 31.03 spikes/s in S0, p = 0.01), and the CV of its interval
    falls by 4 to 5% (0.055 to 0.053 in S0), in the three subjects. That is the event pinned to
    the grid at the start of this section, which moves the rates of this membrane with the step.
    It concerns `legacy-force-task` to `-s2` as published, not the copies.
  - Paired by seed, the effects do not move. S2/S0 of the mean torque is 0.484 with either membrane
    at either step. The membrane multiplies the rate of the soleus of S0 by 1.61 (1.60 to 1.63),
    against 1.60 (1.58 to 1.61) at 0.05 ms with the same seeds, and the torque by 1.005 against
    1.003. The ratio of the ratios of that rate in S2, continuous over pulse, is 0.90 at both
    steps. That of the standard deviation of the torque of S2 is 1.07 (−0.29 to 2.43) at 0.025 ms
    against 0.93 (0.74 to 1.12) at 0.05 ms: three seeds do not measure it at either step.
  - In S2, 585 units of the soleus fire at the soma and never reach the terminal, in the six runs.
    The soma of the six motoneurons stays between 25 and 50 mV for at most 2.25% of the window and
    0.2 ms at a time, and 0 to 3 units per run stop.

**What this leaves for the scenarios of the force task.**
- **S0, S1 and S2 at 180.5 spikes/s meet what issue #137 asked of them.** They run to the end at
  both steps, and the mean torque stays with that of the pulse membrane. There is no
  depolarisation block. The effect of each subject on the torque is that of the pulse membrane.
- **They are the public scenarios `legacy-force-task-continuous`, `-s1-continuous` and
  `-s2-continuous` (G10 to G12).** Each is the run of seed 1 above, with only its name and
  description changed. Over 4 to 10 s the mean torque is −83.27, −83.30 and −40.40 N·m, against
  −83.04, −83.07 and −40.35 N·m in `legacy-force-task`, `-s1` and `-s2`. Its standard deviation
  is 0.17, 0.16 and 0.17 N·m, against 0.15, 0.18 and 0.17 N·m.

**The calibrated clones of the first batch with the continuous membrane** (issue #143). Issue #139
made the first batch of calibrated clones (A14 to A22, B11 to B14), all with the pulse membrane.
Here each clone that depends on the membrane is run with `cdMotoneuronModel` =
`"mnModelContinuous"`, its command recalibrated to the target of the first batch (the mean torque
of the level), and the rows of the validity matrix that the clone reproduces are measured again,
with the same seeds and conditions and at 0.025 against 0.05 ms. A clone that keeps every row
would become a public scenario, as `legacy-force-task-continuous` did (issue #137). The ageing
clones of issue #114 came after this batch and are not part of it.

Engine `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw1`
(`mfo1`, which came after, is off by default and changes none of these runs), on an AMD Ryzen 5
7500X3D with 12 threads, Windows 11 and Java 25.0.5. Step 0.05 ms unless stated. The pulse values
are those of the first batch in the same conditions.

**Which clones depend on the membrane.**
- **The M wave does not.** It is the motor axons alone: in a sweep of B12 from 2 to 22 mA (seed 1)
  each intensity gives the same M wave and the same number of motor axons with either membrane.
  The Mmax and the chronaxie of the M wave stay.
- **Everything that passes through the soma does:** the rates and so the force of the clones with a
  descending command (A14 to A19, A22), and, at rest, the H reflex (B12, B13), the root reflex (B14)
  and the F wave (B11), whose antidromic spike invades a soma only if the soma is not refractory.
- **A20 and A21 reproduce no row with pulses** (A20 the ΔF and the rates of Orssatto et al.; A21
  the maximal torque and the rates of Kallio et al.). There is nothing for the continuous membrane
  to keep, and they get no continuous copy. The rate of A21 reproduces only with the `gKQ` of A22,
  which the continuous membrane does not read.

**The command.** The reflex clones are at rest and have no command; B13 needs its intensity found
again, near half of Hmax. Each clone with a command had its amplitude bisected until the mean
torque of seed 1 matched that of the pulse clone, in the window of its row. A22 keeps the three
levels of the first batch in N·m (10, 30 and 50% of the 198.35 N·m of its pulse maximum), since the
continuous maximum at 300 spikes/s is 228.15 N·m (seed 1, 2 to 5 s): the `gKQ` × 6 of A22 does not
act on the continuous membrane.

| clone | command, pulse (spikes/s) | command, continuous (spikes/s) | mean torque, pulse / continuous, seed 1 |
|---|---|---|---|
| A14 (force at 10% MVC) | 95 | 80.53 | −25.216 / −25.233 N·m (6 to 16 s) |
| A15 (force at 30% MVC) | 125 | 99.604 | −63.771 / −63.900 N·m (6 to 16 s) |
| A16 (triceps surae at 5%) | 74.863 | 67.386 | −7.679 / −7.646 N·m (2 to 12 s) |
| A17 (10%) | 86.43 | 75.219 | −17.840 / −17.850 N·m (2 to 12 s) |
| A18 (20%) | 103.807 | 86.354 | −36.592 / −36.623 N·m (2 to 12 s) |
| A19 (TA, maximal) | 400 | 241.052 | 26.796 / 26.801 N·m (1.5 to 2.5 s) |
| A22 (trapezoid at 10, 30 and 50%) | 99.338, 144.0, 177.25 | 81.694, 108.028, 121.737 | the plateau at 9.73, 29.40 and 49.49% of 198.35 N·m |

The same torque comes from fewer spikes of the command, as in issue #137.

**The rows, measured again.**

- **B12 (`h-reflex-m-wave`): the H reflex grows above the people.** Eight
  widths from 50 to 2000 µs, seeds 1 to 3, the processing of section 14.2:
  - Hmax/Mmax rises from 0.48 to 0.58 to 0.70 to 0.79, above the third quartile of the people in
    20 of the 24 widths and seeds (third quartiles 0.65 to 0.75). At 1000 µs the H reflex of seed 1
    reaches 11.3 mV with 792 motoneurons, against 7.5 mV and 644 with pulses. At 0.025 ms (seed 1),
    0.71 to 0.74.
  - The threshold of the H reflex over that of the M wave falls by 0.00 to 0.03 (0.66 to 0.69 at
    50 µs, 0.35 to 0.37 at 2000 µs). Seeds 1 and 2 stay inside the quartiles at every width; seed 3
    falls below the first quartile at 50, 100, 200 and 2000 µs (0.66, 0.64, 0.61 and 0.35, against
    0.68, 0.66, 0.62 and 0.37).
  - The chronaxies stay: 509 to 513 µs (M) and 1025 to 1028 µs (H), against 512 to 518 and 1023 to
    1029 µs.
  - The M wave at Hmax is 0.3 to 11.7% of Mmax, inside the quartiles of the people at 10 of the 24
    widths and seeds, against 13 with pulses.
  - That the larger reflex comes from the soma firing more readily to the same Ia volley is a
    hypothesis, not tested.
- **B11 (`h-reflex-m-wave-published-ia`): the F wave of the soleus falls below Fisher; that
  of the TA stays.** 60 stimuli of 1 ms at 60 mA, the F wave on the EMG minus that of the same
  stimulus without the discharge:

  | | somas invaded | persistence from 20 µV | from 0.1 mV | F wave (µV) | minimum latency, first unit / onset (ms) |
  |---|---|---|---|---|---|
  | SOL, 0.023, pulse | 67 or 68 | 0.84 (0.82 to 0.87) | | 209 to 250 (0.02 to 0.03) | 28.35 to 28.40 (onset) |
  | SOL, 0.023, continuous, three seeds of the subject | 49 or 50 | 0.74 (0.68 to 0.77) | 0.48 to 0.57 | 217 to 235 | 27.50 to 27.65 / 28.40 to 28.50 |
  | TA, 0.002, continuous | 350 | 0.33 | 0.07 | 78 | 28.95 / 31.25 |
  | TA, 0.0085, continuous | 350 | 0.85 | 0.43 | 138 | 28.75 / 30.30 |

  The soma that the H reflex fired is refractory when the antidromic spike arrives, so the larger
  reflex of the continuous membrane leaves 49 or 50 somas to invade, against 67 or 68, and with the
  `recurrentDischarge` of the clone the persistence of the soleus falls from 0.84 to 0.74, against
  0.86 and 0.83 in Fisher (1978). In the TA all 350 somas are invaded with either membrane, and the
  F wave is that of the pulse membrane (0.33 and 0.43, section 20). At 0.025 ms
  (subject 1) the soleus gives the same: 49 somas invaded, a persistence of 0.77 from 20 µV and 0.57
  from 0.1 mV, the first unit at 27.55 ms, against 49, 0.77, 0.57 and 27.50 ms at 0.05 ms.
- **B14 (`posterior-root-reflexes`): the latencies and the strength-duration curve
  stay; the maximum and the recruitment move.** Seeds 1 to 3:

  | | people | pulse | continuous |
  |---|---|---|---|
  | onset of the root reflex (ms) | 20.3 (18.4 to 21.5) | 19.0 to 19.15 | 19.45 to 19.5 |
  | onset of the H reflex minus that of the root reflex (ms) | 10.9 (9.9 to 12.2) | 9.6 to 9.75 | 9.65 to 9.75 |
  | maximal root reflex over Mmax | 0.64 (0.52 to 0.74) | 0.52 to 0.54 | 0.73, 0.74 and 0.77 |
  | chronaxie (µs) | 320 (279 to 354) | 344 to 345 | 344 to 346 |
  | threshold at 50 µs over that at 1000 µs | 6.19 (5.48 to 6.76) | 6.28 to 6.29 | 6.28 to 6.30 |
  | I90/I10 at 50 / 100 / 200 µs | 1.20 (1.17 to 1.38) / 1.25 (1.21 to 1.35) / 1.30 (1.23 to 1.49) | 1.22 to 1.25 | 1.19 to 1.21 |

  The maximum goes from the first quartile of the people to the third, seed 3 above it; the
  recruitment becomes steeper, below the first quartile at 100 µs (seed 1) and at 200 µs (all
  three), so it reproduces at 50 µs only, against up to 200 µs with pulses. The depression by a
  second pulse, which does not reproduce with pulses, was not measured. At 0.025 ms (seed 1) the
  maximum over Mmax is 0.729 (0.726 at 0.05 ms), the chronaxie 346 µs (346), the threshold ratio 6.28
  (6.30) and I90/I10 1.19 to 1.20 at every width, as at 0.05 ms.
- **B13 (`h-reflex-depression`): the depression grows, and stays far below that of people.** With the continuous membrane the keys of B12 give a larger reflex, so the intensity
  was found again on the same grid of section 14.1 (5.40 to 5.70 mA by 0.02, seeds 1 to 3): 5.52 mA
  gives 0.47, 0.46 and 0.54 of Hmax (5.55 mA and 48 to 52% with pulses). Trains of 10 pulses, the
  depression of the Ia synapses of the clone ("D", 4500 ms and 1.7%), seeds 1 to 3, the processing of
  section 14.1; the depression in %, mean of the seeds (their range):

  | rate (Hz) | Hill curve | pulse | continuous |
  |---|---|---|---|
  | 0.1 | 0.3 | −0.5 | 1.0 (−0.1 to 1.5) |
  | 0.2 | 2.3 | 0.9 | 4.3 (3.4 to 5.1) |
  | 0.3125 | 7.9 | 6.5 | 9.5 (7.6 to 11.3) |
  | 0.5 | 24.0 | 8.9 | 15.1 (12.7 to 16.1) |
  | 1 | 57.0 | 20.5 | 25.5 (24.6 to 26.1) |
  | 2 | 68.3 | 27.8 | 30.3 (28.8 to 31.4) |
  | 5 | 70.2 | 31.8 | 35.6 (33.3 to 36.9) |

  The same synaptic depression takes more from the reflex of the continuous membrane at every rate. From
  0.5 Hz both are far below the Hill curve: by up to 38 points here (rms 23) and up to 41 with pulses (rms
  26). At 1, 2 and 5 Hz both are outside the 95% intervals of the maximal depression of the article (59.5
  to 81.5% and 52.6 to 87.9%). Until release 4.10.0 this table had the curve read the wrong way round, and
  the pair 4500 ms and 1.7% was fitted to it, on the pulse membrane (section 14.1). The step was not run.
- **A14 and A15 (`force-variability-10-mvc` and `-30-mvc`): the force varies more than
  in people.** Seeds 1 to 4, 6 to 16 s, the standard deviation of the torque by the processing of
  section 11, in % of 180.40 N·m; the row compares the mean of the seeds with the quartiles of the
  17 people of Hug et al. (2021):

  | | people | pulse, seeds 1 to 4 (mean) | continuous, seeds 1 to 4 (mean) | continuous, seeds 1 to 3, 0.05 / 0.025 ms |
  |---|---|---|---|---|
  | A14 (13.0 to 14.1% MVC) | 0.15 [0.14, 0.17] | 0.143, 0.185, 0.137, 0.160 (0.156) | 0.195, 0.213, 0.166, 0.206 (0.195) | 0.191 / 0.186 |
  | A15 (34.9 to 35.9% MVC) | 0.37 [0.30, 0.42] | 0.251, 0.432, 0.245, 0.314 (0.311) | 0.370, 0.627, 0.388, 0.411 (0.449) | 0.462 / 0.469 |

  Both means pass the third quartile of the people. The median rate of the active units of the
  soleus rises from 14.3 to 14.6 to 20.4 to 21.4 spikes/s (A14) and from 18.2 to 18.4 to 26.5 to
  27.0 (A15), and the CV of their interspike interval from 0.056 to 0.058 to 0.076 to 0.082 and
  from 0.047 to 0.048 to 0.068 to 0.071. In the force task of issue #137, at the maximum of the
  program, the continuous membrane did not change the standard deviation of the torque; here, at
  13 and 35% of the MVC, it raises it in every seed, 1.15 to 1.36 times (A14) and 1.31 to 1.58 times
  (A15). Seed by seed the step moves the standard deviation by up to
  0.032 points (A14, seed 3) and 0.051 (A15, seed 2), within the spread between seeds.
- **A16 to A18 (`constant-command-triceps-5-mvc`, `-10-mvc` and `-20-mvc`): the median
  frequency of the EMG keeps the agreement it had.** Seeds 1 to 5, 2 to 12 s, the processing of
  section 21; the row compares the mean of the seeds with one standard deviation of the 20 people of
  de Freitas and Kohn (2024). The median frequency (Hz), mean ± standard deviation:

  | muscle | level | people | pulse | continuous |
  |---|---|---|---|---|
  | SO | 5% | 121.4 ± 18.6 | 126.9 ± 10.4 | 131.5 ± 8.7 |
  | SO | 10% | 120.3 ± 21.2 | 122.7 ± 2.3 | 126.2 ± 5.2 |
  | SO | 20% | 130.3 ± 23.0 | 121.8 ± 4.3 | 126.3 ± 4.7 |
  | MG | 5% | 122.9 ± 20.9 | 134.1 ± 6.5 | 139.5 ± 11.5 |
  | MG | 10% | 124.9 ± 20.4 | 150.2 ± 5.6 | 150.9 ± 9.8 |
  | MG | 20% | 135.7 ± 28.0 | 151.9 ± 8.8 | 151.0 ± 5.8 |
  | LG | 5% | 133.5 ± 23.0 | 149.5 ± 13.1 | 148.1 ± 11.8 |
  | LG | 10% | 136.1 ± 25.9 | 139.5 ± 9.6 | 139.3 ± 6.5 |
  | LG | 20% | 141.1 ± 35.5 | 140.1 ± 7.7 | 143.8 ± 9.6 |

  The soleus and the lateral gastrocnemius stay within one deviation of the people at the three
  levels, and the medial gastrocnemius stays beyond it at 10% only: the row reads as with pulses.
  The torque is −7.70, −17.50 and −35.64 N·m (4.3, 9.7 and 19.7% of 180.7 N·m, mean of the seeds),
  from faster units: the median rate of the active units of the soleus is 12.2 to 14.6, 17.8 to
  18.8 and 22.0 to 22.9 spikes/s over the seeds, against 9.8, 12.5 and 15.4 with pulses (seed 1).
  The step does not change them. Seeds 1 to 3 were run again at 0.025 ms and compared by their
  means with Welch's t, as in the force task above: the median frequency of each muscle moves by
  0.0 to 3.9 Hz (p 0.59 to 0.99), and seed by seed by up to 7.9 Hz (the LG at 5%, seed 3), within
  the spread between seeds; the mean torque grows in magnitude by 0.6 to 1.0%, and the median rate
  of the soleus moves by 0.07 spikes/s at most.
- **A19 (`maximal-contraction-ta`): the TA units fire too fast.** Seeds 1 to 3, 1.5 to
  2.5 s; with the command of 241.052 spikes/s the torque is 26.34 to 26.80 N·m (pulse 26.31 to
  26.80), and all 350 units fire. The median S unit fires at 45.6 to 47.0 Hz (pulse 34.7 to 35.0,
  the same measure), the FR at 29.9 to 31.5 and the FF at 33.4 to 36.0 Hz (pulse 28.3 to 28.9 and
  32.6 to 34.8); at 0.025 ms, 45.5 to 46.3, 29.7 to 31.5 and 31.8 to 34.7 Hz. People fire at
  28.1 ± 5.8 Hz at the MVC (Rubinstein and Kamen, 2005): the S units are about three deviations
  above. With the command of 400 spikes/s of the
  clone the continuous membrane gives 28.7 N·m and S units at 81.5 Hz (seed 1). The torque at −15°
  was not measured again, since the rate already fails.
- **A22 (`trapezoid-triceps`): the rates at recruitment and on the plateau
  rise above the people.** Seed 1, the measures of section 15.3, against the people of Hug et al.
  (2021) as the median of their individual medians [the lowest to the highest]; in parentheses, the
  median of the five seeds with pulses:

  | | rate at recruitment (Hz) | people | plateau (Hz) | people | slope (Hz per % MVC) | people |
  |---|---|---|---|---|---|---|
  | SOL 10% | 8.37 (6.33) | 6.02 [5.08 to 6.04] | 15.76 (9.79) | 6.89 [5.38 to 8.57] | 1.62 (0.78) | 0.46 [−0.14 to 0.68] |
  | GM 10% | 8.18 (6.27) | 6.00 [5.69 to 7.47] | 15.51 (9.67) | 8.60 [8.04 to 9.22] | 1.56 (0.83) | 0.59 [0.45 to 0.88] |
  | SOL 30% | 9.27 (7.52) | 7.19 [6.74 to 7.87] | 16.92 (11.24) | 7.59 [7.22 to 9.59] | 0.87 (0.40) | 0.28 [0.19 to 0.38] |
  | GM 30% | 9.27 (7.39) | 7.75 [6.37 to 9.01] | 17.42 (11.43) | 10.52 [9.70 to 11.87] | 0.90 (0.38) | 0.35 [0.26 to 0.45] |
  | SOL 50% | 9.93 (8.22) | 8.28 [5.04 to 8.57] | 13.96 (11.56) | 9.87 [7.89 to 9.97] | 0.50 (0.29) | 0.21 [0.15 to 0.45] |
  | GM 50% | 9.78 (8.19) | 9.28 [6.98 to 9.98] | 16.65 (12.46) | 13.46 [11.06 to 14.59] | 0.50 (0.28) | 0.33 [0.22 to 0.34] |

  The rate at recruitment is above every person in five of the six (the GM at 50% inside), and in
  the GM the slope at the three levels and the plateau at 30 and 50%, which reproduce with pulses,
  are above every person too. The SOL at 30 and 50% is 1.4 Hz above the people's maximum at
  recruitment and the slope of the GM 0.16 to 0.68 Hz per % above it, against a spread of 0.25 to
  0.54 Hz and 0.03 to 0.17 Hz per % between the five seeds with pulses: seeds 2 to 5 and the step
  were not run. With the continuous maximum as 100% (the levels at 8.5, 25.6 and 43.0%) the rate at
  recruitment is 8.2 to 10.0 Hz, above as well.

**What this leaves.**
- **A16 to A18 keep their row, and are the public scenarios
  `constant-command-triceps-5-mvc-continuous`, `-10-mvc-continuous` and
  `-20-mvc-continuous` (A25 to A27).** Issue #194 withdrew the three after release 4.14.0. Each is its clone with `cdMotoneuronModel`
  "mnModelContinuous" and the command of the table above, and nothing else; the runs above at
  seeds 1 to 5 are theirs.
- **The other clones that depend on the membrane lose rows with it, and get no continuous copy:**
  B12 (Hmax/Mmax), B11 (the persistence of the F wave of the soleus), A14 and A15 (the standard
  deviation of the force), A19 (the rate of the TA) and A22 (the rates at recruitment and on the
  plateau).
- **B13 and B14 lose less.** B14 keeps its latencies and its strength-duration curve, but its maximum
  moves from the first quartile of the people to the third (seed 3 above it) and its recruitment
  keeps the quartiles at 50 µs only. B13 does not reproduce the depression of people with either membrane
  (section 14.1). Both rest on the reflex of B12, which grows above the people;
  whether either is worth a copy with this membrane is for the authors to decide.
- **The same command gives faster units.** The clones with a command need 10 to 40% less of it for
  the same torque (0.60 of it in A19, 0.69 to 0.90 in the others), and their units fire faster. The
  rows that compare a rate or the variability of the force leave the people; the one that compares
  the spectrum of the EMG at a given torque does not. That the rate is the common cause is a
  hypothesis, not tested.

**The nine scenarios with this membrane, with the engine of 4.12.0** (`nap1` and `jst1`, issues #221 and #223, 2026-12-26). With the
persistent sodium the motoneurons fire more under the same command. With the command of the pulse membrane, at seed 1,
`legacy-force-task-continuous` gives −93.51 N·m, 15.3% more than the pulse one, and the foot of `legacy-position-task-continuous` goes to
−1.99° instead of −0.15°. So the command of each scenario was found again, by the rule it had: the mean torque or angle of the same scenario
with pulses at seed 1.

| scenarios | command, pulse (spikes/s) | continuous, until 4.11.0 | continuous, now | mean at seed 1, continuous / pulse |
|---|---|---|---|---|
| force task, S0, S1 and S2 | 250 | 180.5 | 150.959 | −81.02 / −81.08 N·m in S0 (4 to 10 s) |
| position task, S0 and S1 | 72.46 | 61.391 | 51.99 | −0.154 / −0.152° in S0 (4 to 10 s) |
| position task, S2 | 131.58 | 96.66 | 81.173 | −0.157 / −0.162° (4 to 10 s) |
| triceps surae at 5% (A25) | 74.863 | 67.386 | 59.766 | −7.660 / −7.669 N·m (2 to 12 s) |
| 10% (A26) | 86.43 | 75.219 | 66.678 | −17.820 / −17.819 N·m (2 to 12 s) |
| 20% (A27) | 103.807 | 86.354 | 76.276 | −36.539 / −36.556 N·m (2 to 12 s) |

Then seeds 1 to 5 of the nine and of the same nine with pulses, at 0.05 ms, engine `…-dec1-evt1-aff1-nap1-jst1`, with the measures and the
windows of the tables above. The force task:

| condition | torque (N·m) | SD of the torque (N·m) | CV of the torque | rate, SOL / MG / LG (spikes/s) | CV of the ISI, SOL | units reaching the muscle, SOL / MG / LG |
|---|---|---|---|---|---|---|
| S0, pulse | −80.77 ± 0.24 | 0.153 ± 0.030 | 0.189 ± 0.037% | 29.8 / 28.8 / 28.7 | 0.044 | 821 / 359 / 155 |
| S0, continuous | −80.66 ± 0.29 | 0.213 ± 0.029 | 0.264 ± 0.037% | 43.3 / 41.1 / 40.3 | 0.071 | 820 / 356 / 154 |
| S1, pulse | −80.80 ± 0.20 | 0.135 ± 0.028 | 0.168 ± 0.035% | 29.8 / 28.8 / 28.7 | 0.044 | 821 / 360 / 154 |
| S1, continuous | −80.63 ± 0.34 | 0.208 ± 0.026 | 0.259 ± 0.032% | 43.3 / 41.1 / 40.3 | 0.071 | 820 / 356 / 153 |
| S2, pulse | −38.92 ± 0.20 | 0.116 ± 0.016 | 0.297 ± 0.042% | 24.6 / – / – | 0.056 | 236 / 0 / 0 |
| S2, continuous | −38.91 ± 0.24 | 0.136 ± 0.009 | 0.348 ± 0.023% | 31.8 / – / – | 0.094 | 235 / 0 / 0 |

The position task:

| condition | command (spikes/s) | mean angle | SD of the angle | CV of the ISI, SOL | rate, SOL (spikes/s) | SOL units reaching the muscle |
|---|---|---|---|---|---|---|
| S0, pulse | 72.46 | −0.110 ± 0.056° | 0.066 ± 0.010° | 0.187 | 9.8 ± 0.4 | 261 ± 10 |
| S0, continuous | 51.99 | −0.136 ± 0.063° | 0.153 ± 0.015° | 0.653 | 6.2 ± 0.5 | 291 ± 13 |
| S1, pulse | 72.46 | −0.180 ± 0.052° | 0.099 ± 0.013° | 0.219 | 9.8 ± 0.4 | 275 ± 8 |
| S1, continuous | 51.99 | −0.275 ± 0.042° | 0.262 ± 0.017° | 0.774 | 7.0 ± 0.2 | 316 ± 10 |
| S2, pulse | 131.58 | −0.067 ± 0.099° | 0.135 ± 0.025° | 0.433 | 4.2 ± 0.9 | 75 ± 11 |
| S2, continuous | 81.173 | −0.073 ± 0.111° | 0.292 ± 0.030° | 0.618 | 3.6 ± 0.8 | 95 ± 12 |

The ratio of each subject to S0 within each membrane, paired by seed, with the 95% interval of Student's t (4 degrees of freedom), and the
ratio of the two ratios:

| | pulse | continuous | continuous / pulse |
|---|---|---|---|
| mean torque, S1 / S0 | 1.000 (0.999 to 1.001) | 1.000 (0.999 to 1.001) | 0.999 (0.997 to 1.001) |
| mean torque, S2 / S0 | 0.482 (0.480 to 0.484) | 0.482 (0.481 to 0.484) | 1.001 (0.999 to 1.003) |
| SD of the torque, S1 / S0 | 0.89 (0.73 to 1.06) | 0.98 (0.90 to 1.07) | 1.13 (0.81 to 1.45) |
| SD of the torque, S2 / S0 | 0.77 (0.66 to 0.87) | 0.64 (0.56 to 0.72) | 0.84 (0.78 to 0.90) |
| SD of the angle, S1 / S0 | 1.51 (1.28 to 1.73) | 1.73 (1.58 to 1.87) | 1.16 (0.93 to 1.40) |
| SD of the angle, S2 / S0 | 2.03 (1.79 to 2.27) | 1.93 (1.61 to 2.26) | 0.95 (0.87 to 1.03) |

- **Two conclusions of the runs without the sodium change.**
  - **In the force task the torque now varies more with the continuous membrane**: its standard deviation is 1.41 times that of the pulse one
    in S0 (1.20 to 1.62), 1.59 in S1 (1.13 to 2.05) and 1.18 in S2 (1.03 to 1.34). In S0 it was 0.99 (0.73 to 1.26). Between the two
    measures the pulse membrane changed too (`evt1`), and which change does it was not measured.
  - **S1 goes lower with the continuous membrane than with the pulse one**, by 0.094° (0.074 to 0.115), where it was 0.034° with zero in the
    interval. Part of it is already in S0, 0.025° (−0.002 to 0.052), because the command was fitted at one seed. Without that part, the
    demyelination of S1 lowers the foot by 0.069° more in the continuous membrane (0.037 to 0.102). In S2 the same contrast is −0.019°
    (−0.106 to 0.067). S1 keeps the command of S0, the choice of issue #119.
- **The rest stays.**
  - The effect of each subject on the mean torque is the same in the two membranes, within 0.1%, and so is that of S1 and S2 on the
    standard deviation of the angle, within the intervals. In S2 the standard deviation of the torque falls more with the continuous
    membrane, which the runs without the sodium did not settle (0.88, 0.75 to 1.01).
  - In the position task the membrane alone multiplies the standard deviation of the angle by 2.33 in S0 (1.95 to 2.70), 2.67 in S1 (2.37 to
    2.97) and 2.2 in S2 (1.84 to 2.57), against 1.87, 2.04 and 1.82 without the sodium.
  - The same torque comes from faster units, 1.45 times in the soleus of the force task, and in the position task the soleus fires more slowly
    and more irregularly than with pulses.
  - There is no depolarisation block. In the six motoneurons of the soleus that store their signals the soma stays between 25 and 50 mV
    for at most 2.0% of the window and 0.2 ms at a time.
  - In S2 no unit of the gastrocnemii reaches the muscle in the force task, with either membrane: 353 to 364 of the 600 units
    of the medial and 152 to 155 of the 260 of the lateral fire at the soma, all of them among the first 390 and 169, which the block takes.
- **The triceps surae at 5, 10 and 20% keeps its row of the validity matrix.** The median frequency of the EMG (Hz) by the processing of
  section 21, mean ± standard deviation over the five seeds:

  | muscle | level | people | pulse | continuous |
  |---|---|---|---|---|
  | SO | 5% | 121.4 ± 18.6 | 128.4 ± 10.6 | 132.5 ± 6.4 |
  | SO | 10% | 120.3 ± 21.2 | 121.8 ± 3.1 | 128.2 ± 6.9 |
  | SO | 20% | 130.3 ± 23.0 | 121.9 ± 3.9 | 125.6 ± 8.6 |
  | MG | 5% | 122.9 ± 20.9 | 133.5 ± 6.2 | 141.0 ± 13.0 |
  | MG | 10% | 124.9 ± 20.4 | 150.1 ± 6.8 | 149.4 ± 8.4 |
  | MG | 20% | 135.7 ± 28.0 | 152.2 ± 7.4 | 152.0 ± 6.9 |
  | LG | 5% | 133.5 ± 23.0 | 149.4 ± 13.2 | 147.1 ± 12.6 |
  | LG | 10% | 136.1 ± 25.9 | 140.1 ± 9.5 | 137.8 ± 7.1 |
  | LG | 20% | 141.1 ± 35.5 | 142.9 ± 9.0 | 142.5 ± 6.6 |

  As before, the medial gastrocnemius at 10% is the only one beyond one deviation of the people. The torque is −7.72, −17.53 and −35.49 N·m,
  against −7.71, −17.35 and −35.69 with pulses, and the median rate of the active units of the soleus 11.5 to 13.5, 16.4 to 17.4 and
  20.9 to 21.5 spikes/s over the seeds, against 9.7 to 10.4, 12.4 to 12.9 and 15.4 to 15.7. The 100% of these levels, the torque of the model
  with pulses at 250 spikes/s, is now 173.31 N·m (seeds 1 to 3), and was 180.74 until 4.11.0. Of it the three are 4.5, 10.1 and 20.5%, against
  4.4, 10.0 and 20.6% with pulses.
- **What was not run again:** the step of 0.025 ms in these nine, and the clones that did not become a public scenario (A14, A15, A19, A22 and
  the reflexes). Their numbers above are of a membrane without the persistent sodium.

### 2.2 One run is a sample: the spread between seeds

**In a scenario with a random input, the seed moves a result far more than the step does.** The
stretch-reflex scenario, `legacy-isometric-contraction-four-muscles` (the four ankle muscles, 400
descending axons firing as Poisson processes onto the triceps surae, and the Ia afferents of the
soleus and the gastrocnemii), was run with ten seeds, 24 to 33 (the seed of the file plus 0 to 9),
for 5 s at the default step of 0.05 ms, with engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1` (software 4.3.0-SNAPSHOT, issue #50):

```
remoto sweep scenarios/legacy-isometric-contraction-four-muscles.json --param durationMs --values 5000 \
    --seeds 10 --measure "sol_force=mean(forca-SOL)" --threads 4
```

The machine was an Intel Core i5-10210U with Java 25.0.2 and `-Xmx6g`; the numbers do not depend
on the machine nor on the threads (section 1). The measure is the mean of the force of the soleus
over the whole run, 0 to 5 s: the scenario declares 30 s, and 5 s with that measure is the
condition of the earlier numbers below, which `remoto converge` produced with `--duration-ms 5000`
when it still measured over the whole run.

| mean force of the soleus, 0 to 5 s, ten seeds | |
|---|---|
| mean | 314.0 N |
| standard deviation | 15.1 N, **4.8%** of the mean |
| standard error of the mean | 4.8 N, 1.5% of the mean |
| 95% confidence interval of the mean (Student's t, 9 degrees of freedom) | 303.2 to 324.8 N |
| smallest and largest run | 291.9 and 334.7 N, a range of 13.6% of the mean |

Ten seeds still estimate a standard deviation loosely: the 95% interval of the standard deviation
itself goes from 0.69 to 1.83 times the estimate (chi-square with 9 degrees of freedom), that is,
3.3 to 8.8% of the mean.

**Release 4.8.0 gives the same numbers.** The same command, run on 22 December 2026 with engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`
(tag `v4.8.0`), gave a mean of 314.0 N, a standard deviation of 15.1 N (4.8%) and runs from 291.9
to 334.7 N: every number of the table above. The comparison is of those numbers, since the ten
forces of the earlier run were not kept one by one. For the seed of the file there is more: the
reference of this scenario at its declared 30 s (`full-duration-scenarios.properties`) is the same
line in release 4.3.0 and in release 4.8.0, so none of the engine suffixes added in between changes
its outputs.

The fixed-realisation measurement of section 2 was repeated with the same release, on three seeds
(17, 11 and 22) and five steps, from 0.05 to 0.003125 ms, on a variant of the default scenario in
which the descending tract draws Gaussian intervals once per spike, not once per step, and the
afferents are off. The mean force of the soleus moved, from each step to its half, by:

| seed | 0.05 → 0.025 | → 0.0125 | → 0.00625 | → 0.003125 |
|---|---|---|---|---|
| 17 | −0.0827% | −0.0387% | −0.0175% | −0.0088% |
| 11 | −0.0677% | −0.0429% | −0.0215% | −0.0074% |
| 22 | −0.0736% | −0.0285% | −0.0124% | −0.0111% |

The nine ratios between successive changes give an order of convergence of 1.02. The error that
remains at 0.05 ms depends on how the remainder beyond the finest step is extrapolated: 0.14 to
0.16% taking it as first order, 0.14 to 0.22% extrapolating each seed with its own last ratio,
which is ill-conditioned for seed 22 (a last ratio of 1.12). The "around 0.15%" of section 2 stands.

**Half the step, in the same ten seeds.** The ten seeds were run again with release 4.8.0 at a step
of 0.025 ms (the scenario of the file with `stepMs` changed and nothing else), for the same 5 s and
with the same measure:

| seed | 0.05 ms | 0.025 ms | change |
|---|---|---|---|
| 24 | 321.696 N | 311.147 N | −3.28% |
| 25 | 293.571 N | 292.476 N | −0.37% |
| 26 | 334.747 N | 333.062 N | −0.50% |
| 27 | 313.525 N | 311.359 N | −0.69% |
| 28 | 326.126 N | 319.344 N | −2.08% |
| 29 | 313.235 N | 317.758 N | +1.44% |
| 30 | 291.939 N | 293.644 N | +0.58% |
| 31 | 301.032 N | 298.460 N | −0.85% |
| 32 | 311.839 N | 306.630 N | −1.67% |
| 33 | 332.529 N | 328.270 N | −1.28% |

Paired by seed, the force changed by −0.87% on average, with a standard deviation of 1.33%. The
95% confidence interval of the mean change goes from −1.82 to +0.08% (Student's t, 9 degrees of
freedom, p = 0.07), and eight of the ten changes are downward. Ten seeds therefore do not tell the
mean change from zero, and do not exclude one of up to 1.8%. A change of step changes the draws of
the input (the last paragraph of this section), so a pair shares its seed and not its input: the
forces at the two steps correlate at 0.96, and at 0.025 ms the ten give 311.2 N with a standard
deviation of 13.8 N (4.4%). **What this does not say** is how much of the change belongs to the
step and how much to the redrawn input. The −0.075% of the first halving with the realisation
fixed was measured on another scenario, without afferents, and does not bound it; that would take
this scenario with a fixed realisation, which was not run. With the engine that followed the
correction of coincident synaptic events (section 8), four seeds had given −1.71 ± 1.20% for the
same halving, which is inside that interval.

**Twenty more seeds, and the fall is real.** To settle it, seeds 34 to 53 were run at both steps,
with release 4.8.0 and the same 5 s and measure:

| seed | 0.05 ms | 0.025 ms | change |
|---|---|---|---|
| 34 | 305.551 N | 314.960 N | +3.08% |
| 35 | 320.800 N | 319.809 N | −0.31% |
| 36 | 318.550 N | 314.910 N | −1.14% |
| 37 | 309.608 N | 305.060 N | −1.47% |
| 38 | 304.564 N | 293.925 N | −3.49% |
| 39 | 325.398 N | 314.151 N | −3.46% |
| 40 | 295.259 N | 291.593 N | −1.24% |
| 41 | 309.724 N | 305.254 N | −1.44% |
| 42 | 310.925 N | 303.546 N | −2.37% |
| 43 | 311.707 N | 306.300 N | −1.73% |
| 44 | 300.000 N | 300.421 N | +0.14% |
| 45 | 312.380 N | 305.813 N | −2.10% |
| 46 | 318.610 N | 310.890 N | −2.42% |
| 47 | 306.497 N | 305.992 N | −0.16% |
| 48 | 325.877 N | 321.883 N | −1.23% |
| 49 | 301.315 N | 294.437 N | −2.28% |
| 50 | 323.469 N | 320.352 N | −0.96% |
| 51 | 314.154 N | 307.867 N | −2.00% |
| 52 | 317.687 N | 306.759 N | −3.44% |
| 53 | 317.201 N | 306.292 N | −3.44% |

Over the thirty seeds, 24 to 53, the paired change is −1.34% on average, with a standard deviation
of 1.49%. The 95% confidence interval of the mean change goes from −1.90 to −0.78% (Student's t,
29 degrees of freedom, p = 3 × 10⁻⁵), and 26 of the 30 changes are downward. The three blocks of
ten gave −0.87, −1.36 and −1.79%. In this scenario half the step therefore lowers the mean force
of the soleus by about 1.3%, eighteen times the −0.075% of the fixed realisation. At the default
step the thirty seeds give 313.0 N with a standard deviation of 11.0 N (**3.5%**; its own 95%
interval goes from 2.8 to 4.7%), and at 0.025 ms 308.8 N with 10.5 N (3.4%); the two steps
correlate at 0.91. The 3.5% of thirty seeds replaces the 4.8% of the first ten as the current
number. **What is still not known** is the route, the integration or the draws made once per step,
and whether further halvings continue the fall: were it of first order, the error at the default
step would be about twice the change, which was not measured. Unlike the spread between seeds, a
shift of this kind is not removed by averaging over seeds.

**The earlier numbers, kept as history.** With the engine of release 4.0.0 and four seeds (24, 11,
22 and 33), in the same 5 s, step and measure: mean 271.6 N, standard deviation 11.6 N (**4.25%**),
from 256.8 to 285.1 N (10.4% of the mean). After the correction of coincident synaptic events
(engine `syn2`, section 8), the same four seeds gave a standard deviation of 3.82%, with the mean at
318.5 N. With four seeds the interval of a standard deviation goes from 0.57 to 3.7 times the
estimate, so neither number differs from the one above beyond what four seeds can tell; the
ten-seed number replaces them as the current one.

**For comparison**, the error of discretization of the mean force of the soleus at the default
step is around 0.15%, measured on a variant of the default scenario with the random input fixed
(section 2 above). The scenarios differ, and the comparison is one of order of magnitude: in the
stretch-reflex scenario the seed of one run moves its mean force over twenty times as much as that
error. Measured in this scenario itself, with the input redrawn, the first halving of the step
lowers the force by 1.3% (0.8 to 1.9%, above): less than half the spread between seeds, but a shift
that more seeds do not average out.

**How many seeds.** The standard error of the mean of *n* seeds is the standard deviation over
√*n*. With the 3.5% of the thirty seeds:

| seeds | standard error of the mean |
|---|---|
| 1 | 3.5% |
| 5 | 1.6% |
| 10 | 1.1% |
| 20 | 0.8% |
| 30 | 0.6% |

To tell two conditions apart as independent samples, with a two-sided t test at 5% and a power of
80%, a difference of 5% of the mean needs 9 seeds per condition, and one of 2% needs 50 (computed
with the noncentral t distribution from the same 3.5%; the normal approximation gives one fewer).
With the 4.8% of the first ten seeds these were 16 and 92.
These hold for this measure in this scenario; another measure or scenario has its own spread, and
`remoto sweep --seeds N` measures it: `sweep-summary.csv` has, for each value of the parameter and
each measure, *n*, the mean, the standard deviation, the standard error and the 95% interval of the
mean. It treats the values as independent samples, not paired: the draws of a run come from one
sequential generator, so the same seed at two values gives the same draws only when the change of
value leaves the number and the order of the draws alone, which a change of step, or of anything
that changes the spikes of the afferents, does not.

### 2.3 The same motoneuron in the NEURON simulator

One motoneuron with the pulse membrane was written again as a cell of NEURON 9.0.2 (Hines and Carnevale, 1997,
doi:10.1162/neco.1997.9.6.1179), and measured on both sides in the same way (issues #218 and #219, 2026-12-25). The mechanisms,
the values, the output of NEURON and the commands are in [`python/neuron`](../../python/neuron/README.md). The units are the
1 (S), 825 (FR) and 900 (FF) of the soleus of `maximal-contraction-triceps`, alone: first without the calcium current
of the dendrite, then with it by the rule `"sustained"` and `gammaCa` 0.3. Their values are the same with versions 1 and 2 of the profile of
the ankle (section 37.9). The rule `"original"` depends on the step and
cannot be written there. NEURON ran with a variable step (absolute tolerance 1e-10, 0.02 ms at most).

**The comparison found errors of ReMoto that come from the step, and the engine `evt1` corrects them.** Now the two agree at the
default step of 0.05 ms: the same number of spikes in the 30 trains of 1 s, each spike within 0.1 ms.

| ReMoto | before (`dec1`), 0.05 ms | `evt1`, 0.05 ms | `evt1`, 0.00625 ms |
|---|---|---|---|
| amplitude of the AHP, units 1, 825 and 900 | −0.45, **+23.1**, −1.6% | −0.007, −0.015, −0.022% | −0.001, −0.001, −0.002% |
| duration of the AHP | −0.58, **−5.7**, −0.84% | +0.023, +0.058, +0.022% | +0.001, +0.007, +0.007% |
| rate, 24 trains of constant current | +0.25 to +0.91% | within 0.01% | within 0.01% |
| largest difference of a spike in each train, constant current, without calcium | 4.4 to 8.6 ms | 0.010 to 0.033 ms | under 0.001 ms |
| the same, with calcium | 2.4 to 8.5 ms | 0.004 to 0.081 ms | 0.000 to 0.013 ms |
| the same, 6 trains of the synaptic input | up to 179 ms | 0.024 to 0.029 ms | 0.003 to 0.004 ms |

The AHP is without calcium in the table; with it the errors are the same to 0.03%. The trains of constant current are at about 1.1,
1.5, 2 and 3 times the rheobase, and the rate is that after 200 ms; the synaptic input is 100 axons with regular trains. The rheobase
is the same to the 0.0002 nA of the search and the input resistance to 0.00001%, before and after.

**What was wrong, and what `evt1` does:**

- **The pulses of the channels ended late.** A pulse of 0.6 ms ended at the first evaluation after its duration, up to half a step
  late, and the gates decayed from the value of the evaluation before; each spike carried that error to the next. A pulse now ends at
  its own instant. The code of the original already had this rule.
- **So did those of the synapses,** which also started late. Arrivals and ends are now taken one by one, in the order of their
  instants. A spike that arrives during the pulse of its own synapse extends that pulse alone; before, it also held the pulses
  that had started after it, which is the largest change of `evt1` in a strong contraction and does not come from the step (section
  8.2). The trains of the table are regular and do not show it.
- **The sustained calcium current turned on and off at the end of the step.** It now does so where the soma crosses the threshold,
  interpolated within the step as the instant of the spike is.
- **At 0.05 ms the soma of part of the FR units was past the stability limit of the Runge-Kutta.** After an action potential the slow
  and the fast potassium together make the soma so fast that the step times its rate passes 2.785: 3.07 in the unit 825, by the
  conductances at the end of the pulse. The potential then alternated from step to step: after one spike it went to −10.6 mV instead of
  −8.6, and in a train it touched the −16 mV at which ReMoto holds it. By the same formula, of the 77 public scenarios with this
  membrane, six had units past the limit, all with the ankle profile: `ankle-perturbations`, `clonus`,
  `coherence-triceps-30-mvc`, `coherence-triceps-30-mvc-noise`, `maximal-contraction-triceps` and `trapezoid-triceps`. They are 365 of
  the 900 units of the soleus, 275 of the 600 of the medial gastrocnemius and 120 of the 260 of the lateral. In the legacy
  scenarios the largest value is 0.87.
  - `PulseMembraneStabilityTest` fires each pulse motoneuron of every public scenario alone at 0.05 ms, several times in 30 ms.
    With `dec1` 941 alternate in each of these six scenarios, of 1760 or 2110 (more than by the formula, which takes one spike), and
    none in the others; with `evt1`, none.
  - The two compartments now advance by an implicit method of the same order, the Lobatto IIIC of three stages, which reads the
    conductances at the same three instants and is stable at any step. No conductance of this membrane depends on the
    potential, so it takes no iteration.

**In the network, the step no longer weighs.** In `maximal-contraction-triceps`, seed 1, from 0.5 to 1.5 s, half the step changes the force of the
three muscles by 0.06 to 0.08% and the number of spikes by less than 0.1%. Before, it changed them by 0.6 to 0.9% and by 1.1 to 1.7%.

**What is left.** The dendrite still advances before the soma, as in the original, so what a synapse does to the dendrite reaches the soma
half a step early: the 0.024 ms of the synaptic trains, the same in every spike, which halves with the step. With
the calcium current the differences also fall in proportion to the step, and not with its square. The rule `"sustained"` compares
the soma with the threshold only at the two ends of the step: a soma that crosses it twice within one step does not open or close the current,
and the effect of that was not measured. The rule `"original"` of the calcium current, that of a file without the setting, still
inverts the gate at each step or two, and still depends on the step. The continuous membrane keeps its own integration (section
43), with the synapses corrected.

**An error on the side of NEURON.** In the first version of `pulse_calcium.mod` NEURON missed the end of the openings of the calcium current
shorter than about 1 ms. It had two conditions watched from the start; now it watches one at a time. Only the synaptic trains with calcium changed, by up
to 0.14 ms, and the differences that issue #218 had put on peaks that graze that threshold were in part this.

**The tolerances were written before the first comparison** (`protocol.json`; commit `946d1d22`), and were not changed. With `dec1` the AHP of the
unit 825 at the default step, the spikes within 0.5 ms at the finest one (18 of the 24 trains) and four of the synaptic trains were out of
them. With `evt1` one line is: in one train of the unit 825 with calcium the difference falls from 0.013 to 0.005 ms, and not to a quarter.

`MotoneuronAgainstNeuronTest` compares ReMoto at 0.05 ms with the output of NEURON kept in the repository, without NEURON.

**Time.** One second of one motoneuron under constant current at 0.05 ms takes 13 to 30% less than with `dec1` (41 to 59 ms against 58
to 73, the two in turns on a notebook with other simulations running). In issue #218, on the same notebook, NEURON took 270 ms with its
fixed step of 0.05 ms (1.1 to 1.5 ms of error in the spikes) and 120 to 185 ms with a variable step and a tolerance of 1e-6 (0.1 ms;
units 1 and 825). It is one cell, with Java on Windows and NEURON on Linux inside it: the ratios are rough, and say nothing
about a network.

## 3. The public scenarios and the old database configurations

They are **different** sets, and the difference is large. `LegacyEngineTest` runs the configurations
exported from the legacy database; `PublicScenariosTest` runs every public scenario, the files of
`scenarios/`, which are the ones people open in the interface. Two measured examples:

| scenario | old database | public | cause |
|---|---|---|---|
| 24 | **zero** spikes, at any duration | **92,074** spikes in the soleus over 30 s | `DISTRIBUTION` from `Gm` to `P` |
| 42 | **1** spike in 5 s | **21,322** | `DISTRIBUTION` from `Gm` to `P` |

The cause is in section 4 of this note: in the database, the descending tract uses a gamma process
whose order was never stored, and it does not fire. That is why the note in the golden-master
reference file, about nothing firing in scenario 24, is **not** an effect of the short duration:
that configuration does not fire at any duration.

Anyone touching recruitment, force or connectivity should check **both** sets: a public scenario can
be active where the database configuration is silent.

## 8. Coincident synaptic events

Synaptic conductance aggregation follows the Lytton scheme, with running sums per group. Two or more
events **within the same integration step** used to lose charge, because the sum was updated as if
there had been a single event. Fixed: each event's contribution now enters weighted by the number of
events in that step.

The effect on the network is not small. Measured over four seeds, the force at the default step rose
by about **17%**, and the step bias described in section 2 lost its direction — from eight positive
increments out of eight, to zero out of eight. The fix **changed references of both the engine and
the public scenarios**, regenerated in a single commit with the reason written into the reference
file. `SynapseCoincidenceTest` pins the corrected behaviour.

### 8.1 The H-reflex recruitment curve, before and after the correction

The 17% above is of a maintained contraction. In a reflex the afferent volley reaches the
motoneurons almost together, which is where events in the same step are most frequent, so the
correction was also measured on a published protocol: the recruitment curves of the H reflex and of
the M wave of the soleus (Cisi and Kohn, 2008, Fig. 14) — pulses of 1 ms on the posterior tibial
nerve, from 10 to 20 mA, and the peak-to-peak amplitude of each response.

**What was compared.** The commit of the correction (`889a890a`) and its parent (`6f64652c`):
between the two, the main code differs only in `SynapseGroup`. Both ran the same scenario
(`legacy-h-reflex`: 900 motoneurons of the soleus and 400 Ia afferents that
contact all of them) with the same ten seeds (1 to 10), through
`remoto sweep --protocol hm --range 10:20:0.5` and its default windows (M wave from 2 to 20 ms
after the stimulus, H reflex from 20 to 50 ms). A seed repeats its numbers exactly, and it draws
the network and the thresholds, not only the noise; the difference of a seed between the two
commits is therefore the correction. The intervals are those of 95% of the mean paired difference
(Student's t, 9 degrees of freedom).

**The configuration is not that of the 2008 article**, which is not among the scenarios: the
protocol is the published one, the scenario is a configuration of 2012 of the original database.
The numbers below say what the correction does to this curve, not how much the published figure
would change.

| At the step of 0.05 ms | Before | After | Paired difference (95% interval) |
|---|---|---|---|
| Hmax | 4.57 mV | 5.07 mV | +0.50 mV (+0.40 to +0.61), **+11.1%** (+8.6 to +13.5%); higher in the ten seeds |
| Intensity of Hmax | 14.5 mA | 14.0 mA | −0.5 mA in the ten seeds (grid of 0.5 mA) |
| Hmax over the largest M of the range (that of 20 mA) | 0.602 | 0.668 | +0.066 (+0.052 to +0.081) |
| Motoneurons in Hmax, of 900 | 707.8 | 755.9 | +48.1 (+42.4 to +53.8) |
| Half height of the ascending limb | 12.86 mA | 12.56 mA | −0.31 mA (−0.35 to −0.27) |
| Largest M of the range | 7.596 mV | 7.596 mV | none |

The correction acts on the **ascending limb**. From 11.5 to 13.5 mA the reflex gains 96 to 110
motoneurons at each intensity (intervals of 1 to 3 motoneurons to each side): at 13 mA the H goes
from 2.64 to 3.84 mV (+1.20 mV, +1.12 to +1.28). From 15 mA on, the same motoneurons answer in both
commits (mean difference of one motoneuron at most): there the M wave and the reflex add up to the
900 of the pool in both (898 on average at 15 mA, 900 from 16 mA on), so the reflex is limited by
the collision with the antidromic volley and not by the synaptic current. With the same
motoneurons, the H from 15 to 16 mA is 0.02 to 0.06 mV smaller after the correction; the cause was
not investigated. The M wave has the same number of motoneurons in every seed and every intensity,
and its amplitude does not differ by more than 0.006 mV.

**At half the step** the picture is the same: Hmax goes from 4.61 to 5.11 mV, +0.49 mV (+0.37 to
+0.61), +10.7%. Halving the step does not undo the loss in a volley, and it shows the step bias the
loss carried: from 11.5 to 14 mA, the run at 0.025 ms recruits **4.5 motoneurons more** per
intensity than the run at 0.05 ms before the correction (+4.0 to +5.0), and 0.1 more after it
(−0.04 to +0.24).

**What the article concluded** is that the two curves stay within the range found in experiments,
without numbers in the text. In this configuration the shape of both curves is the same before and
after: the H grows, passes through a maximum and falls while the M wave grows. The ratio between
Hmax and the largest M goes from 0.60 to 0.67; neither was compared here with the experimental
sources the article cites.

**Not measured:** the configuration and the code of 2008 (the engine of `6f64652c` is the code of
2016 ported, with the corrections of release 4.0.0); the other reflex protocols of the article (the
depression of the H reflex in a train of pulses) and of later studies (reciprocal inhibition,
conditioning); force variability in the measure of Watanabe et al. (2013); other configurations and
muscles; and the charge a volley loses in each motoneuron, since what was measured is the output
(how many fire, and the EMG).

### 8.2 A pulse that held the others (engine `evt1`)

**With a fast command the synapses gave more conductance than the sum of their pulses: 11% more at 300 spikes/s per axon, with 120
axons on a motoneuron.** Each spike opens its synapse for a
pulse (0.2 ms in the excitatory ones), and a spike that arrives during that pulse makes it last longer. The synapses in a pulse wait
in a queue for their end, and only the first one is looked at. In the original (`MultSynapticConductance`, the same in the deposits of 2014 and
2015) the synapse whose pulse was extended kept its place, so the ones that had started after it stayed open until it ended.
Found on 2026-12-25 in issue #219, when a test changed from three motoneurons to one, and corrected in `evt1`: an extended pulse goes to
the end of the queue, and each one ends at its own instant.

It takes two spikes of the same axon within 0.2 ms, so it grows with the rate of each axon and with the number of axons. For 120 axons
in Poisson processes, those of a motoneuron in the ankle scenarios (400 axons, 30% of connection), at 0.05 ms, three trains of 2 s:

| rate of each axon, spikes/s | 25 | 50 | 75 | 100 | 150 | 200 | 250 | 300 |
|---|---|---|---|---|---|---|---|---|
| mean conductance before, against `evt1` | +0.0% | +0.2% | +0.5% | +0.8% | +2.1% | +4.0% | +7.3% | +11.1% |

With 30 axons, those of a motoneuron in `legacy-soleus-contraction` (100 axons, 30% of connection), the excess is 0.2% at 100 spikes/s,
0.8% at 200, 1.3% at 250 and 2.4% at 333 (four trains of 2 s).

- **It is not an error of the step.** Before the correction, a quarter of the step gave the same excess, so `remoto converge` could
  not see it. The new conductance is that of the synapses taken one by one (`SynapseGroupTest`).
- **In the maximal contraction the force falls.** In `maximal-contraction-triceps`, with the tract at 300 spikes/s, seed 1, from 0.5 to
  1.5 s, the soleus goes from 1715 to 1657 N (−3.4%), the medial gastrocnemius from 664 to 627 N (−5.6%) and the lateral from 308
  to 291 N (−5.3%), with 5 to 8% fewer spikes. This is all of `evt1`, and not this correction alone.
- **With a fast command and only part of the motoneurons recruited it falls much more, because there the force is steep in the command.** In
  `legacy-soleus-contraction` each axon fires 250 to 333 times a second (mean force from 0.5 to 1 s, seeds 17 to 21). The fall is all of this
  correction: with only the old queue put back in `evt1`, the force returns to the old one.

  | mean interval of each axon | before | `evt1` | `evt1` with the old queue |
  |---|---|---|---|
  | 3 ms | 340.1 N | 287.4 N (−15.5%) | 341.1 N |
  | 4 ms | 63.2 N | 51.5 N (−18.5%) | 64.0 N |

  From 4 to 3 ms the mean conductance grows 31% and the force becomes 5.6 times larger, so an excess of 1 to 2% of conductance weighs
  this much. A fast command calibrated to a force with an earlier version has to be calibrated again.
- **With a slow command it hardly falls.** In the ankle profile the submaximal commands of the triceps are of 45 and 60 spikes/s per axon,
  where the excess is about 0.2%. With the same command, the total torque falls 1.6% at 45 spikes/s and 0.3% at 60, and that of the TA in two
  triangular ramps, 0.2 and 0.3% (seed 1, all of `evt1`).
- **NEURON gives the spikes of the corrected engine.** The trains of section 2.3 are regular, and no axon fires twice within a pulse.
  With 30 axons in Poisson processes of 3 ms on average, for 1 s, in 12 cases (the units 1, 825 and 900 of the soleus, without and with the
  sustained calcium current), `evt1` at 0.05 ms fires as many spikes as NEURON in all, each within 0.03 ms. The engine before fired one
  more in 8 of the 12, at 0.05 and at 0.0125 ms.
- **A single volley, as that of the H reflex at rest, does not change:** no axon fires twice within the pulse.
- With a gamma process of high order an axon hardly ever fires twice in 0.2 ms, and the excess is smaller; it was not measured.

## 9. Parameters that a model choice leaves unread

A scenario stores the parameters of every model it could choose, and the engine reads those of the
models it did choose: the twitch of one muscle model, the mechanics of the Hill muscle, the time
constants of one way of deciding when an axon fires. The editor shows the rest as **without
effect** — dimmed, still editable, with a note naming the choice that leaves the field unread and
the one that makes it count — and each mark is a claim about the engine, declared next to the field
(`Field.onlyWith`, in `LegacyScreens`).

**The engine checks every declaration, in both directions** (`IdleFieldsTest`, in `remoto-web`). On
the complete model cut down to six cells of each type and 100 ms, with both nerves stimulated and
sine signals on the fusimotor drive and on the imposed angle, each declared number is changed by a
quarter through its own screen, as the browser posts the form. Under every combination of choices
the field does not list, no series and no spike train of the run may change; under each choice it
lists, something must. The second direction is the control of the first: without it, a field the
test scenario never exercises would pass as unread. The tables of a run are left out of the
comparison, because they list parameters as given (the half relaxation time of each unit, whatever
the muscle model).

What is declared, and where it comes from in the code:

| Field (screen) | Read with |
|---|---|
| Twitch peak and time-to-peak (*Muscles and EMG*, *Muscles and Tendons*) | the SOCDS, the Hill and the Raikova-Aladjov muscle |
| Tetanus-to-twitch ratio and saturation factor (*Muscles and EMG*) | the SOCDS and the Hill muscle |
| Peak and time-to-peak of the Raikova-Aladjov twitch (*Muscles and Tendons*) | the Raikova-Aladjov muscle |
| Half relaxation time of the Raikova-Aladjov twitch (*Muscles and Tendons*) | the Raikova-Aladjov and the distributed-moments muscle |
| The ten mechanical parameters of the Hill muscle (*Muscles and Tendons*) | the Hill muscle |
| Soma threshold and threshold of the calcium channel of the dendrite (*Motoneurons*) | the pulse membrane |
| The spindle: its model, the γ rates, the three gains, the fusimotor drive over time (*Proprioceptors*) | the Hill muscle, or any muscle with the inverted pendulum or the position task; the γ rates, the gains and the drive, only the Mileusnic spindle |
| Load of the position task (*Joint*) | the position task |
| Imposed ankle angle, the whole signal (*Joint*) | the imposed-angle joint |
| Pulse width (*Nerve Stimulation*) | the threshold by charge and the node of Ranvier, nerve by nerve |
| Time constants of the motor and the sensory axons (*Nerve Stimulation*) | the threshold by charge, nerve by nerve |

**The spindle is integrated with the Hill muscle or with a joint that moves.** With the isometric
ankle, imposed angle included, `MusculotendonSuperClass.atualize` updates the spindle only in the
branch of the Hill muscle; with the inverted pendulum and the position task it updates it for every
muscle model. So the default combination, the SOCDS muscle on the isometric ankle, leaves the whole
spindle block unread.

**The Hill muscle and the Raikova-Aladjov muscle read the twitch of the SOCDS.** The Hill
activation is the same second-order twitch, with the same peak, time-to-peak, ratio and saturation
factor. The twitch of Raikova and Aladjov has a peak and a time-to-peak of its own in the
`Configuration`, but the loader fills them from the same two columns of the scenario
(`TWITCH_TENSION`, `TAU_FORCE` of `MOTORUNIT_TYPE`), so the numbers on the screen under the SOCDS
title are the ones that model runs with, until its own are set (next paragraph). The
distributed-moments muscle reads none of them.

**The Raikova-Aladjov twitch is stored once it is set.** The tables of the scenario have no column
for its peak, time-to-peak and half relaxation time. `ConfigurationAssembler` fills them on loading:
the peak and the time-to-peak from the two columns above, except the time-to-peak of the FF units,
fixed in the code (96 to 84 ms in the soleus, 55 to 25 ms in the other muscles), and the half
relaxation times from constants by muscle and type. Until the survey below, no save wrote them: a
value typed in those three fields of *Muscles and Tendons* was gone when the scenario was saved, and
changing any of them moved no output under any muscle model, the Raikova-Aladjov one included. They
now go to `legacy.settings.motorUnitRaikova`, for the types of unit whose three parameters differ
from what was loaded (`RaikovaTwitchStoreTest`); a type nobody set is not written, so its peak and
its time-to-peak go on following the SOCDS fields and a scenario without the key runs as before. The
ratio and the saturation factor of that model stay fixed in the code. The distributed-moments muscle
reads the half relaxation time as the window in which a spike still counts, ten times its value:
with the shortest at 65 ms, longer than the run of the check, which therefore verifies that
declaration in one direction only.

**What a mark does not say.** It is about the model choices only. A field that is not dimmed may
still change nothing in a given scenario: the parameters of a cell type that is off, the stop time
of a signal after the end of the run, the width of a signal whose shape has none, the time-to-peak
of the FF units under the Raikova-Aladjov muscle. And the check is made on one small scenario: the
direction "changes nothing" is as strong as the reading of the code behind each declaration, which
is why every row of the table names where the engine branches.

**The survey the marks came from** is kept in the test: `-Dremoto.idle.survey=FILE` changes every
number of those screens under each model choice, one choice away from the complete model at a time,
and writes which outputs moved. It is how the pulse width (unread by the threshold by current) and
the Raikova-Aladjov fields that were not stored were found.
