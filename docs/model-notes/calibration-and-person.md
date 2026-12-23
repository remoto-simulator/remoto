# The calibrated profile and the person: seed, size, temperature and age

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- Without `subjectSeed`, one seed draws the person and the trial together, so a second seed is a second
  person (section 12).
- The length of the nerves follows the size of the person. The temperature of the skin and that of the
  node of Ranvier are two options, and neither changes the other (section 13).
- In the ageing ankle at 5% MVC, the force is less steady through the loss of units, by the higher
  level that a smaller maximum asks for, and through the slow input of the command. The loss alone
  changes nothing at a low level, and with `gammaCa` 0 the neuromodulation changes nothing (section
  35).
- The values the calibration measured one at a time are gathered in one profile of the ankle. With all
  of them together most of the comparisons with people hold, and some are lost (sections 37.1 to
  37.3).

**What it changes for who uses the model**

- For several trials of one person, keep `subjectSeed` and change `seed`; for several people, change
  `subjectSeed`.
- A new study of the ankle can start from the profile (`"profile": "ankle"` in a diff of
  `scenarios/calibrated/`) or from a public clone that has it: E18, E19 (section 37.6) or A41
  (section 23.10).
- Section 37.1 says which values the profile leaves out, and why.

## 12. The subject and the trial: the seed of the subject

**Without `subjectSeed`, one seed draws the person and the trial together.** Every draw of a run
comes from one sequence, seeded by the `seed` of the scenario, apart from two generators of their
own. So a second seed is a second subject, with other thresholds, positions and connections, and not
a second trial of the same one. The setting `subjectSeed` (issue #123) moves the draws that build
the subject to a generator of their own, derived from it; the `seed` keeps the rest. Without the
key nothing below changes, bit for bit: the reference hashes of the public scenarios and of the
configurations of the original database are the same, and so is the engine version.

The inventory, taken from the code on 2026-12-14. "Sequence" is the sequence of the `seed` of the
scenario, in the order of the draws; "derived from `seed`" is a generator of its own, made from the
`seed` and a name; "subject" is a generator made from `subjectSeed` and a name.

| Draw | Where in the code | When | Generator without `subjectSeed` | Generator with it |
|---|---|---|---|---|
| Axon threshold and velocity of each afferent | `NeuronFactory.create` | build | sequence | subject |
| Axon threshold and velocity of each motoneuron | `ElectroCalculation.getPattern`, `getPatternMerged` | build | sequence | subject |
| Threshold and calcium threshold of each motoneuron and interneuron (`thresholdCv`, `thresholdCaCv`) | `NeuronFactory.create` | build | sequence | subject |
| Velocities of the truncated Gaussian (`axonVelocityDistribution`, #86) | `NeuronFactory.velocities`, `TruncatedGaussian.sorted` | build | fixed seed (0) | subject |
| Random position of each motor unit (`muDistribution` 2, or a preset unit without a point) | `MotorUnit.randomSpatialDistribution` | build | sequence | subject |
| MUAP of the Fortran: curve, amplitude and duration of each unit (`muapModel`, #87) | `JointFactory.configureMotorUnits` | build | derived from `seed` ("muap" and the pool) | subject ("muap" and the pool) |
| Connections of the synapses: tracts, interneurons, Renshaw cells and afferents | `SynapsesFactory.createSynapses` | build | sequence | subject |
| Initial threshold of the gamma process of each afferent | `AfferentFiber.reset` | build | sequence | sequence |
| Initial threshold and first spike of each tract axon | `TractSpikeGenerator.reset` | build | sequence | sequence |
| A draw the original takes and discards (isometric ankle) | `IsometricAnkle` constructor | build | sequence | sequence |
| Spikes of the afferents and of the tracts; the `random` and stochastic gamma signals | `AfferentFiber`, `TractSpikeGenerator`, `Modulation` | run | sequence | sequence |
| Disturbance of the joint (inverted pendulum, position task) and of the spindle (its deviation is 0) | `InvertedPendulumAnkle`, `PositionTaskAnkle`, `MileusnicSpindle` | run, every step | sequence | sequence |
| A draw the original takes and discards at every step of the Hill muscle | `HillMuscle.calculateVelocityAndLength` | run | sequence | sequence |

**The velocities of the truncated Gaussian stay fixed without the option, on purpose.** They are
drawn as in the Fortran ReMoto_AIDP, from a fixed seed, so a scenario with `axonVelocityDistribution`
gives the same velocities whatever its `seed`, as it always did. With `subjectSeed` they follow the
subject, like every other draw of the build, still sorted, the slowest to the first S unit.

**Three draws of the build stay with the run.** The initial thresholds of the gamma processes of the
afferents and of the tracts, and the first spike of each tract axon, are the state the point
processes start from: they are part of the trial, not of the person. The draw of the isometric
ankle is discarded, and stays where the original takes it.

**A lesion keeps the subject.** The loss of motoneurons (#80) and of afferents (#107) builds the lost
cells with the draws of the others, and the conduction block (#85) replaces the velocity after it is
drawn. So, with one `subjectSeed`, a lesion keeps the thresholds, positions, MUAPs and connections
of the units, as one patient keeps them from one visit to the next.

**Two subjects with the same `seed` do not share the whole trial.** By reading of the code, not
measured: the draws of the trial taken at the build are the same in number for every subject, but
the afferents draw at their spikes, which depend on the subject, so the two sequences part at the
first afferent spike that differs.

**The record of the run names the subject.** With the key, the manifest of the run carries
`subjectSeed` next to `seed` (and the exported provenance a line `subject seed`), so two runs of
different subjects are told apart without opening the scenario; without it, the manifest is written
as before.

**How it is checked.** `SubjectSeedTest` builds the model as the engine does, without running it,
and compares what the build produced, neuron by neuron and unit by unit: thresholds, input
resistance, axon thresholds and velocities, positions, the total conductance each neuron receives
and the number of synapses it makes, and the curve, amplitude and duration of each MUAP. Same
`subjectSeed` and seeds 1 and 2: the same build, and other spikes in a run. Another `subjectSeed`:
another build. `RngSubjectTest` checks that, without a seed of the subject, every new call returns
exactly the draw the old one did.

## 13. The size of the person and the temperature of the limb

**The latencies come from two distances per nerve and one velocity per axon.** The table `NERVE`
gives, per nerve, the distance from the point of the stimulus to the spinal entry
(`STIMULUS_SPINAL_ENTRY`) and to the end plate (`STIMULUS_END_PLATE`), in m. A motoneuron takes
`d_spinal / v`, `d_end_plate / v` and `(d_spinal + d_end_plate) / v` as its three latencies
(stimulus to spinal entry, stimulus to end plate, spinal entry to end plate), and an afferent the
first two, each rounded to the step (`Motoneuron.setLatencies`, `AfferentFiber.setLatency`). Most
public scenarios keep the distances of the thesis of the original model (Cisi, 2007, sections
3.2.1 and 3.6.1): 0.6 m to the spinal entry and 0.2 m to the end plate for the tibial nerve
stimulated at the popliteal fossa, and 0.66 and 0.14 m for the common fibular; a few set other
values. The thesis calls them values *a priori*, to be set by the size of the subject modeled, and
does not state that size.

**Scaling to a person (`Scenario.scale_nerves`, issue #124).** Every distance is multiplied by
`factor`, or by `size / reference`: the height, or the length of the leg, of the person over that
of the subject of the scenario, in the same measure. The thesis does not give the size of its
subject; ReMoto declares it 1.70 m tall (`Scenario.SUBJECT_HEIGHT_M`, issue #140), a convention
taken as `reference` when none is given, so that `size` alone is a height in m. Another measure,
the length of the leg, needs its own reference. Distances measured in the exam take the place of the
scaled ones, per nerve. The rule is a proportion: a person 10% taller gets nerves 10% longer, which
is what a uniform scaling of the limb gives, and not more than that. The test against the engine
(`test_scaled_nerves_give_the_expected_latencies`, `projectfr-h-reflex-m-wave`, its seed and
duration, step 0.05 ms, distances × 1.25) found, when it was written: 54 motor units in the M wave,
each later by exactly `latency(1.25 d, v) − latency(d, v)` to the step (the largest difference
1.3e-15 ms); 218 in the H reflex, later by 6.55 to 6.85 ms (median 6.70), of which the motor axon
accounts for a median of 4.45 ms and the Ia volley for the rest, within the delays of the slowest
and the fastest Ia (62 and 67 m/s) with two steps of margin.

**Two temperatures, because the model has two places where temperature acts.** The velocity of an
axon is a parameter of the tables, not a result of the node of Ranvier, so the two options do not
follow each other: cooling a limb is setting both. Both are off by default, and without them
nothing changes, bit for bit; the engine version is the same.

*The skin (`skinTemperature`).* The conduction velocity of every motor axon changes by 1.1 m/s and
that of every afferent by 1.7 m/s per °C from 32 °C (`Temperature.velocity`). These are the tibial
motor and the sural sensory of Halar, DeLisa and Brozovich (1980, *Arch Phys Med Rehabil*
61:199–203), who measured skin, subcutaneous and intramuscular temperatures in the leg and proposed
correcting the lower limb to a skin of 32 °C; the numbers were taken from the abstract of the
article, and its full text was not read. Three assumptions of this implementation: the velocities
of the tables are those of a skin at 32 °C; the afferents (Ia, Ib, II) change as the sural sensory
fibres, which are cutaneous; and the rule is linear, as the corrections of the laboratories are,
while Todnem et al. (1989, *J Neurol Neurosurg Psychiatry* 52:497–501) found the relation in the
median nerve non-linear, stronger at low skin temperatures. Far from 32 °C the rule is an
approximation. The velocities change in `NeuronFactory` after every draw and after the conduction
block, so the subject is the same: at 28 °C of skin, on `projectfr-h-reflex-m-wave`, every motor
velocity is 4.4 m/s lower and every afferent one 6.8 m/s, and the thresholds, the positions and
the central neurons are as they were (`TemperatureOptionTest`). A blocked axon stays blocked, and a
velocity that would cross zero becomes a block. The temperature is one for the whole limb; the
muscle fibres, the neuromuscular junction and the synapses do not change with it.

*The nodes of Ranvier (`nerveStimulus.<nerve>.temperature`, with `thresholdModel` "node").* The
parameters of `AxonNode` are those of Howells, Trevillion, Bostock and Burke (2012) at 36 °C.
Howells, Czesnik, Trevillion and Burke (2013, *J Physiol* 591:3063–3080) modelled the same axon in
hyperthermia by raising its temperature with a Q10 of 2.2 for the activation of the Na⁺ channels,
2.9 for their inactivation, 3 for the fast and slow K⁺ channels and the HCN channels, and 1.4 for
every maximal conductance (the voltage-gated ones, the leak and the Barrett-Barrett pathway), with
the capacitances unchanged. Those are the factors here, `Q10^((T − 36)/10)` on the rates of each
gate and on each conductance (the permeability of the Na⁺ channels included), and RT/F follows the
temperature in the Goldman-Hodgkin-Katz current and in the reversal potentials. Three choices of
this implementation: the persistent Na⁺ channels take the Q10 of the activation of the transient
ones; the pumps are still the currents that hold the resting potentials of the article, so the
node rests where it rested at 36 °C (Howells et al. 2013 also needed a hyperpolarization and a
shift of the voltage dependence of I_h to fit their recordings; neither is here); and the scale of
the stimulus is calibrated at 36 °C, so the thresholds of the tables are those of 36 °C and the
same stimulus finds another threshold at another temperature. At 36 °C the node is the node without
a temperature, bit for bit, through a train of spikes (`TemperatureTest`), and so is a whole run
(`TemperatureOptionTest`).

Measured in `TemperatureTest` (motor node, step 0.01 ms, threshold of 10 mA for 1 ms at 36 °C),
at 30, 36 and 42 °C: the threshold of a 1 ms pulse is 8.69, 10.00 and 12.27 mA; the spike of a
0.1 ms pulse at twice its threshold stays above −60 mV for 1.82, 0.93 and 0.51 ms; and the shortest
interval at which a second such pulse fires again is 2.57, 1.40 and 0.84 ms. Kiernan, Cikurel and
Bostock (2001, *Brain* 124:816–825) measured, in the median nerve with the wrist at 35, 32 and
29 °C, a relative refractory period 7.8% longer per °C of cooling. The interval here grows by about
11% per °C from 36 to 30 °C; it is not the same measure (theirs is by threshold tracking), so only
the direction and the order of magnitude compare. On `projectfr-h-reflex-m-wave` with the nodes of
the tibial nerve at 30 °C the same stimulus recruits at least as many Ia as at 36 °C, and the run
changes.

## 35. The ageing ankle: loss, reinnervation, neuromodulation and the command

The question of issue #114: in an ankle of about 70 years, how much of the instability of the
force and of the angle comes from each of four changes the model already has — the loss of motor
units from the largest down (`motoneuronLoss`, issue #80), the reinnervation of their fibres by the
units that stay (`reinnervation`, issue #91), less neuromodulation (`persistentModulation`, issue
#96) and the descending command (a slow common input, section 26.3).

**The variant.** Each change is set from a measure of people where one is open, and otherwise from
the abstract of a study:

| change | value | from |
|---|---|---|
| loss | 40% of each pool, the largest units first | the tibialis anterior of men: a MUNE of 91 at about 65 years against 150 in the young (McNeil et al. 2005, doi:10.1002/mus.20276, the abstract). Dalton et al. (2008, doi:10.1002/mus.20984, the abstract) found no significant loss in the soleus at about 75, so in the soleus 40% is an upper bound |
| reinnervation (uniform rule) | the fraction that makes every unit that stays 1.32 times stronger and larger: R = 0.1202 (SOL), 0.1467 (MG), 0.1466 (LG), 0.1245 (TA) with the twitches of the force task and of the TA of A20 (`delta-f-ta-triangle-calibrated`, whose tensions are those of A13 scaled, so lost/kept is the same); 0.1346 (SOL), 0.0801 (MG) and 0.0799 (LG) with the twitches of Raikova of the position task, where the TA does not fire and is left as it is | the ratio of the median MUAP amplitudes of the old (61 to 79 years) and the young adults of OSF 3maut, 0.168 and 0.127 mV (`datasets/osf-3maut.md`) |
| neuromodulation | `persistentModulation` 0.54 | the ratio of the medians of ΔF per participant, old and young of OSF 3maut, 2.29 and 4.24 spikes/s |
| command | the rate of the tract times 1 + d·s(t), s the slow input of section 26.3 (seed 1); d = 0.0055 | d is the depth that brings the coefficient of variation of the torque at 5% MVC to 1.44 times that of the young model, the ratio of the old (73 ± 6 years) and the young of Tracy (2007, doi:10.1007/s00421-007-0538-0, the abstract) in plantarflexion, 1.78 and 1.24%; Castronovo et al. (2018, doi:10.1152/jn.00093.2018, the abstract) tie the loss of steadiness with age (R² 0.6, the TA at 20% MVC, 24 to 75 years) to more common synaptic input at low frequencies |

**The fraction that gives 1.32.** The factor of the uniform rule is 1 + R · lost/kept, with the sums
of the peak of the twitch times its twitch–tetanus ratio (Raikova's in a muscle that uses them).
The sums were read from the engine, not computed: with the same loss and the spikes the same, the
force of each muscle with R divided by that without is the factor, constant to the last digit. In
the triceps of `projectfr-force-variability`, lost/kept is 2.662 in the soleus, 2.181 in the medial
and 2.183 in the lateral gastrocnemius; in the TA of `delta-f-ta-triangle-calibrated`, 2.571; with the
twitches of Raikova of `aidp-position-task-s0`, 2.377, 3.995 and 4.003, read from the activation of
each muscle in its first 10 ms (its force has a passive part), with the command at 150 spikes/s from
the start so that all three fire before the feedback parts the two runs. A first try with
R = 0.17 and 0.25, from the peaks of the twitches alone, gave factors of 1.45 to 1.55; its runs were
converted exactly (below), not repeated.

**The runs.** The triceps of `projectfr-force-variability-10-calibrated` (isometric, the command of
Watanabe et al. 2013 in a gamma process of order 7), seed 1 unless said, step 0.05 ms. The runs at
constant commands, and those of the young model and of the first try at 5% MVC, used the engine
`remoto-legacy-2b5-…-spm1-xtk1` (master 8a17bfa0); the rest used `…-xtk1-tsw1` (729658ac, issue #159,
whose key only A24 sets). The first second of the young run at 5% MVC is the same in both, torque,
forces and spikes, bit for bit. The maximal torque is that of section 15: the tract in a Poisson
process at 250 spikes/s, 5 s, the mean from 2 to 4.9 s. The torque at a constant command: 5 s, the
mean and the detrended SD from 2 to 4.9 s, filtered at 25 Hz (`steady`). The force at 5% MVC: 8 s,
3 to 7.8 s.

**The loss of the largest units changes nothing below 10% of the young MVC, bit for bit.** At 72, 80
and 88 spikes/s (3.0, 6.2 and 10.2% of the young MVC) the torque with 40% of each pool lost is the
torque without the loss, sample for sample: the units lost are never recruited there, and the loss
draws nothing. It lowers the maximal torque from 180.15 to 104.09 N·m (58%), and with it the level
that a fraction of the MVC asks for.

**The uniform reinnervation is a pure gain.** With the spikes unchanged (bit for bit, the triceps has
no feedback here) the force of each muscle is multiplied by its factor, and the torque is the sum of
the three forces times arms that do not move (0.0414, 0.0428 and 0.0436 m, fitted on the young run at
72 spikes/s; residual 0.001 N·m against an SD of 0.17). With 1.32 in every muscle, the maximal torque
and every submaximal torque grow 1.32 times: 137.41 N·m (76% of the young), and at each command the
same level in % of the own MVC as with the loss alone (5.17, 10.75 and 17.65%). So at 5% of its own
MVC the old triceps is the triceps with the loss at 71.69 spikes/s, times 1.32, with the same CV. The
same arithmetic converts the runs of the first try: the torque plus Σ arm · (1.32/f − 1) · force of
each muscle. Converted back to a factor of 1, a run of the first try gives the run with the loss alone
within 5·10⁻⁴ N·m.

**The neuromodulation does nothing here.** `gammaCa` is 0 in the three scenarios, as in the original
database; with it the pulse membrane has no persistent current, and `persistentModulation` scales
only that current (section 10). At 0.54 the torque and the spikes of the triceps are the same, bit for
bit (1 s, seed 1). It stays in the variant as its declared intent; ΔF in the model stays at zero with
or without it (section 17), and section 17.1 shows the change it stands for, with the current on.

**The force at 5% MVC.** Each model at 5% of its own maximal torque, 8 s, measured from 3 to 7.8 s
(`steady`: 25 Hz, detrended):

| | command (spikes/s) | torque (N·m) | CV of the torque (%) | Tracy (2007), plantarflexion at 5% |
|---|---|---|---|---|
| young | 77.35 | 8.98 and 8.86 | 1.82 and 2.24 (seeds 1 and 2) | 1.24 |
| the loss alone | 71.69 | 5.18 | 2.81 (seed 1) | |
| the loss and the reinnervation | 71.85 | 6.93 and 6.95 | 2.96 and 2.48 (seeds 1 and 2; the runs of the first try, converted) | |
| all changes, d = 0.0055 | 71.69 | 6.91 and 6.85 | 2.94 and 3.50 (seeds 1 and 2) | 1.78 |
| the command alone, d = 0.0055 | 77.35 | 8.96 | 2.85 (seed 1) | |

The loss, through the level alone, takes the mean CV from 2.03 to 2.75%, 1.35 times; Tracy's old
adults have 1.44 times that of the young. The slow input fills the rest: with d = 0.01 the CV of the
old model at seed 1 goes from 2.96 to 3.45%, and summing in quadrature, d = 0.0055 brings the mean to
1.44 times 2.03, 2.91%. Run with it, all changes give 2.94 and 3.50%, a mean of 3.22, 1.59 times the
young: in seed 1 the slow input left the CV where the loss put it (2.96 without it), in seed 2 it took
it from 2.48 to 3.50. The CV moves by 0.4 between two seeds of the young model, and d is poorly
determined: a mean CV of the old 0.2 lower or higher gives d from about 0.008 to 0. Alone, in the
young model at seed 1, the same input takes the CV from 1.82 to 2.85%. The input is slow (below 5 Hz)
and the window is 4.8 s: its covariance with the slow fluctuation the model has without it is large in
one window, so it adds a different amount to each seed, and a run without it at another rate (2.96%,
at 71.85 spikes/s) is not a paired control.

**The decomposition of the force.** In the variance of the torque relative to its mean (CV², mean of
the seeds of each row above), from the young model (4.16 %²) to all changes (10.45 %²):

| change | CV² added (%²) | share of the increase | how it was measured |
|---|---|---|---|
| loss of the largest units | 3.43 | 55% | through the level alone: the young CV at the lower command of 5% of a smaller MVC (3 runs, 2 seeds) |
| reinnervation (uniform rule) | 0 | 0 | exactly: a gain of 1.32 on every force, the spikes the same bit for bit |
| neuromodulation | 0 | 0 | exactly: no persistent current with `gammaCa` 0, the runs the same bit for bit |
| the command, d = 0.0055 | 2.85 | 45% | all changes against the loss and the reinnervation (2 seeds each); d fitted to Tracy's ratio, so this share is the remainder, not a prediction |

The two shares that are not zero carry the spread of two seeds: the CV of one seed moves by about
0.4 percentage points.

**Why the loss gives 1.33 at every level.** At a constant command the SD of the torque grows as its
mean to the power 0.48 [0.25, 0.71] (`power_law`, 72, 80 and 88 spikes/s, seed 1, 2 to 4.9 s): the
same exponent in the three models, since the loss changes nothing there and the reinnervation
multiplies both. The old model at a given % of its own MVC runs at the command at which the young one
gives that % of 104.09 N·m, the MVC with the loss alone; its CV is that of the young at that command.
So the ratio of the CVs is (180.15/104.09)^0.52 = 1.33, whatever the level: 1.32 at 5% and 1.36 at
10% in those runs (interpolated in log, seed 1, the shorter window). Tracy's people show the effect
at 2.5 and 5% (1.54 and 1.44) and not at 10% (the CVs alike) or above; the model does not have that
dependence on the level. Whether the slow input, proportional to the rate, changes that was not
measured at 10%.

**The position task.** `aidp-position-task-s0` (G4): the foot free from 5° on against 1.2 N·m, the
tract at 72.46 spikes/s from 2 s on, with the feedback of the task. Runs of 10.5 s, seed 1, the angle
low-passed at 20 Hz and its mean and SD from 4 to 10 s (`steady`). The TA does not fire in this task,
so the changes are put in the triceps only, with the R of the twitches of Raikova. The load is a
torque, not a fraction of the MVC, and at the plateau of the young the stronger old triceps pulls the
foot further: the plateau was lowered by a secant on the mean angle until the old model held about the
angle of the young.

| | plateau (spikes/s) | mean angle | SD of the angle |
|---|---|---|---|
| young (G4) | 72.46 | −0.120° | 0.0559° |
| the loss alone | 72.46 | the same, bit for bit | the same |
| the loss and the reinnervation | 72.46 | −0.355° | 0.0665° |
| | 69.40 | −0.198° | 0.0817° |
| | 67.878 | −0.148° | 0.0968° |
| | 67.06 | −0.061° | 0.0819° |
| all changes, d = 0.0055 (G13) | 67.06 | −0.079° | 0.0923° |
| the command alone, d = 0.0055 | 72.46 | −0.137° | 0.0614° |

The secant stopped at its fourth step, 67.06 spikes/s. The mean angle of one seed moves by about
0.03° around the line through the four steps (residuals −0.025 to +0.020°), and that line puts the
angle of the young at 67.8 spikes/s. The SD does not follow the plateau there: 0.082 to 0.097° at the
three lower ones, all above the 0.056° of the young.

**The decomposition of the angle.** In the variance of the angle (SD², seed 1), from the young
(0.00312 deg²) to all changes (0.00852 deg²):

| change | SD² added (deg²) | share of the increase | how it was measured |
|---|---|---|---|
| loss of the largest units | 0 | 0 | exactly: the units lost are not recruited in this task, and the run is the same bit for bit |
| reinnervation, at the plateau that holds the angle | 0.00359 | 66% | the loss and the reinnervation at 67.06 spikes/s against the young; 0.00355 and 0.00625 at 69.40 and 67.878 |
| neuromodulation | 0 | 0 | no persistent current in the pulse membrane with `gammaCa` 0 |
| the command, d = 0.0055 | 0.00181 | 34% | all changes against the loss and the reinnervation at 67.06; alone, in the young, 0.00064 |

Here the share is that of the reinnervation and not that of the loss, unlike the force at 5% MVC.
The load is the same torque in both models, and the units that stay, 1.32 times stronger, make it at
a command 7% lower; in the force task the target is a fraction of each one's own MVC, and the
reinnervation multiplies the torque and its SD together. With one seed, the SD of the loss and the
reinnervation at the three lower plateaus spans 0.082 to 0.097°, and at 67.878 spikes/s it is above
that of all changes at 67.06: the share of the slow input, a third, is inside the spread of one seed.
No open data give the SD of the angle of older adults at the ankle (issue #117), so G13 is a prediction
of the model.

**The triangle of the TA.** The pool of A20 (`delta-f-ta-triangle-calibrated`, issue #160: the
whole pool at the rates of people) with all changes: lost/kept is 2.571 there too (the twitch
tensions of A20 are those of A13 scaled), so R = 0.1245. **The old TA keeps 40% of its strength**:
10.60 N·m against 26.49 (the tract in a Poisson process at 400 spikes/s, 5 s, 2 to 4.9 s, seed 1). In
the whole pool the largest 40% of the units hold 72% of the sum of the twitches, and units 1.32 times
stronger give back little of it. McNeil et al. (2005, the abstract) found the strength of the TA not
reduced before 80, with a MUNE 39% lower at 65: in the model the loss of the largest units and the
growth of the MUAP of people cannot go with a strength that stays; the survivors would have to grow
3.57 times (R = 1) to give it back. The triangle of the old TA is that of A20 rescaled to 20% of its
own maximal torque: every 100 ms the rate that the calibration of A20 gives to 5.717/20 of its torque
(found in one step: a peak of 2.136 N·m against 2.120 in 11.6 s), with the slow input of the command
(d = 0.0055) and `persistentModulation` 0.54. Seed 1, 22 s, `delta_f` with its defaults (section 17):

| | young (A20) | old | OSF 3maut, young → old (61 to 79) |
|---|---|---|---|
| peak of the torque | 19.3% of 26.49 N·m at 11.1 s | 19.8% of 10.60 N·m at 11.2 s | 20% MVC |
| units that fire | 179 | 103 | |
| ΔF, median [quartiles] (spikes/s) | 0.04 [−0.38, 0.52], 114 units | 0.14 [−0.44, 0.82], 70 units | 4.23 → 2.51 (units); 4.24 → 2.29 (participants) |
| rate at recruitment, median | 7.7 | 4.8 | 8.6 → 7.2 |
| rate at derecruitment, median | 6.8 | 3.8 | 6.2 → 6.4 (participants) |
| peak rate, median | 19.2 | 13.3 | 15.3 → 13.4 |

The rates fall with age in the model as in people, more than twice as much: −38% at recruitment and −31%
at the peak, against −16% and −13%. At 20% of an MVC that is 40% of the young one, the old TA works
at 2.1 N·m, 8% of the young MVC, and its command is that much lower. ΔF stays at zero in both: with
`gammaCa` 0 the dendritic current is off, so the change of people, half the ΔF of the young, is not
there. Section 17.1 (issue #162) gives the ΔF of the young with `THRESHOLDCA` at 0.75 of the threshold
of the spike and `gammaCa` 2, and halving `gammaCa` brings it to that of the older adults; that setup
has no clone, by the decision of the authors, so the ageing of ΔF is in that section and not in these
scenarios.

**The decomposition, in one line.** At 5% MVC, the instability of the force grows through the loss,
by the level that a smaller MVC asks for (55% of the CV² added), and through the slow input of the
command (45%, fitted). In the position task it grows through the reinnervation, by the lower command
that stronger units need for the same load (66%), and through the slow input (34%). The loss alone
changes neither, bit for bit, and the neuromodulation does nothing with `gammaCa` 0. In the TA the
loss, which the reinnervation cannot make up for, sets the maximal torque (40% of the young) and with
it the rates of the triangle (−38% at recruitment).

**What this does not say.**

- The parameters come from abstracts (McNeil, Dalton, Tracy, Castronovo) and from the open values
  of OSF 3maut; the loss is that of the TA, put in all four pools.
- There is no open target of the steadiness of the torque or of the deviation of the angle of older
  adults at the ankle (issue #117): d is fitted to a ratio from an abstract, so the share of the
  command is the remainder, not a prediction.
- Two seeds in the force at 5% MVC, one in the position task and in the TA; the CV of the torque
  moves by 0.4 points and the mean angle by about 0.03° from one seed to the next.
- The EMG of gait of Van Criekinge et al. (2023, CC0) is not used: the model has no gait.
- Orssatto et al. (2021) is cited for the method of ΔF only; its values carry no licence.

## 37. The calibrated profile of the ankle (issue #170)

The calibration of issue #152 put each value it measured into the clone whose row it reproduced:
the forces into A19 to A22, the afterhyperpolarization of the triceps surae into A22, the Ia
afferents into B12 to B14. A new study cannot start from all of them together, and no run had
them together: the `gKQ` of A22 had never run with the Ia afferents of B12. This section gathers
them. Each value goes into one of three classes:

- **profile:** a value of a muscle or of a nucleus, in any task;
- **protocol:** a value of a task (its command, its stimulus, its duration, the nuclei that are on)
  or of a variant of the subject (the ageing of section 35). It stays in the diff of each clone;
- **out:** left out by a decision recorded in its section.

The profile is `scenarios/calibrated/profiles/ankle.profile.json`. Each of its values is copied from
the diff of the clone it comes from, with the source of that change in front of its own, but for
those the authors chose with the profile, which its `chosen` names (section 37.3). A diff
names it with `"profile": "ankle"`, and `scripts/calibrated-scenarios.py` applies the profile to the
original before the changes of the diff, so where both give a value the diff wins: the 0.3 ms of
the roots of B14 over the 1.0 ms of the nerve. The 19 clones of issue #152 are as published; eleven
clones of theme A (section 37.4), nine of theme B (section 37.5), ten of theme E (section 37.6), four
of theme D (section 37.7) and three of theme F (section 37.8) were made with the profile, and so was A41
(section 23.10), with forces of its own.

**Of these 37 clones, E18 and E19 stay public.** None of the 37 was compared with people, and the profile
changes before the ones that are worth it are made again (issue #194), so issue #195 withdrew the other 35
on 2026-12-23. Release 4.9.0 is the last one that has them, and the sections below keep their measurements.

### 37.1 The inventory

**Profile** (the four muscles of the ankle unless the row says otherwise):

| value | muscles | from | issues |
|---|---|---|---|
| the MUAP: the curves of the Fortran ReMoto (`muapModel` "fortran"), `AMP_EMG` and `DUR_EMG` of the soleus of `aidp-position-task-s0` for S, FR and FF, 18.4 mm of subcutaneous tissue | the four | B11 to B14; A16 to A18 and A25 to A27 in the triceps surae | #82, #139 |
| the conduction velocities drawn from a Gaussian: motor axons 48.5 ± 3.3 m/s (44 to 53), Ia afferents 64.5 ± 3.3 (62 to 67) | the four | B11 to B14 | #82 |
| the threshold by charge on the posterior tibial nerve, with `tauSensory` 1.0 ms | the nerve | B12, B13 | #98, #148 |
| the thresholds of the Ia afferents at 0.35 times those of configuration 24 (6.3 and 3.15 mA) | the four | B12 to B14 (the TA in B14) | #148, #110 |
| the Ia synapses on the motoneurons at 0.55 times their `GMAX` (330) | SOL, MG, LG | B12 to B14 | #148 |
| the depression of the Ia synapses on the motoneurons ("D", `TAU` 4500, `VARIATION` 1.7) | the four | B13, B14 | #151 |
| the recurrent discharge, 0.009, fit again with the profile (section 37.3; 0.023 in B11 to B14) | SOL | — | #139, #170 |
| the recurrent discharge, 0.002, chosen with the profile (section 37.3) | TA | — | #170 |
| the weight of the tract by size, exponent 1.75 | the four | A19 to A22, A24 | #159, #164 |
| the twitch tensions scaled to the forces of Arnold et al. (2010): 674 N in the TA, 3586, 1306 and 606 N in the SOL, MG and LG | the four | A19, A20, A24; A21, A22 | #159, #164 |
| the `GMAX` of the slow potassium conductance × 6 (102, 225 and 48 in S, FR and FF) | SOL, MG, LG | A22 | #161 |

**Protocol:** the command of each clone (its rate or series, its distribution, the gamma order of
A14 and A23); the stimulus (intensity, train, nerve, and the roots of B14 with their `tauSensory` of
0.3 ms); which motoneurons and afferents are on (B11 to B14), and the motor axons out of reach of the
stimulus in B14; the duration; and the ageing of A23, A24 and the ageing position task (the loss, the
reinnervation and `persistentModulation`), a variant of the subject and not of the muscle.

**Out:**

| value | why | section |
|---|---|---|
| the continuous membrane | it keeps the rows of A16 to A18 only (A25 to A27); the other clones lose theirs | 2.1 |
| the share of the first-order curve of people (`muapFirstOrderFraction`, `mfo1`) | the authors kept the half as the default; a clone with the option chooses its `DUR_EMG` with it | 21.3 |
| the dendritic persistent current (`THRESHOLDCA` × 0.75, `gammaCa` 2) | it gives the ΔF of people, but the runs do not converge in the step | 17.1 |
| the fast component of the depression (`fdp1`) | no value gives the pairs and the trains of people together | 14.5 |
| the spread of the delays of the tract (`tsd1`) | no measurement gives it; the authors have not chosen one | 21.4 |
| the short-range stiffness of the Hill muscle (`srs1`), the spindle with no mass (`spm1`) | options of the muscle and the spindle that no clone uses | 25.1, 25.5 |
| the queue per delay in the groups of synapses (`synapseQueueOrder` "arrival", `sqo1`) | an option that no clone uses; whether it becomes the default is left to the authors | 21.5 |
| the group II afferents on | the M2 of the gastrocnemii above every subject | 25.4 |
| the `DUR_EMG` of the TA × 1.2 or × 1.4 | measured in section 21 and not chosen; it goes with the option above | 21, 21.3 |

Not in the profile because nothing measured it: the threshold by charge on the common peroneal
nerve outside the roots of B14.

### 37.2 The values together: copies of the clones (in part)

Each clone ran again as a copy whose diff names the profile, its protocol as in the clone, by the
commands of the campaign of its row, on the engine of `tsw2` (the `sqo1` and `nsw1` that came after
change no reference of a clone, at 40 ms or at full duration). Where the profile changes the force
of the muscles and the row is taken at a level of the maximum, the command has to be found again for
the same torque, as issue #143 did with the continuous membrane: A14, A15, A16 to A18 and A25 to A27
(the maximum of the triceps surae with the profile is 198.4 N·m, against 180.4 in A14 and 180.7 in
A16 to A18); they come after the nine clones that keep their command. A23 and the ageing position
task were not copied: the row of A23 is open (section 35), and the position task has none.

| clone | the copy against the clone (seed of the scenario) | rows |
|---|---|---|
| A19 | the same spikes at the somas (29634); only the conduction to the terminals moves (the velocities drawn); mean torque 25.7995 against 25.7979 N·m | as in the clone |
| A20 | the same spikes at the somas (36436); ΔF median 0.0408 against 0.0405, quartiles −0.3753 and 0.5171; the rates at recruitment and at the peak the same (7.73 and 19.22 Hz) | as in the clone |
| A24 | the same spikes at the somas (13906); ΔF median 0.1361 against 0.1364, third quartile 0.8246 against 0.8247 | as in the clone |
| A22 | the same spikes at the somas of the three nuclei (71770, 27127 and 11661); the torque within 0.006 N·m | as in the clone |
| A21 | the `gKQ` × 6 of A22: about half the spikes; at 300 spikes/s, seeds 1 to 3, S units at 19 Hz, FR at 22 to 23 Hz, FF at 24 to 25 Hz; torque 197.9 to 198.5 N·m with the SOCDS muscle and 159.1 to 159.3 N·m with the Hill muscle | the rate reproduces (section 15.3); the torque does not: above the mean and one deviation of Stafilidis and Sickinger (156.1 N·m), the Hill muscle now inside the 115 to 161 N·m they cite (section 23.8) |
| B12 | the same spikes in every output; only the torque moves (the twitch tensions) | as in the clone |
| B13 | the same | as in the clone |
| B14 | the `gKQ` × 6: the soleus 494 spikes against 817; the afferents, the MG, the LG and the TA the same | the latencies, the strength-duration curve and the maximum the same, seeds 1 to 3: onset of the PRR 19.0 to 19.15 ms, H after PRR 9.6 to 9.75 ms, PRRmax/Mmax 0.52 to 0.54, chronaxie 344 to 345 µs, thresholds at 50 over 1000 µs 6.28 to 6.29, I90/I10 at 1000 µs 1.23 to 1.26. The pairs of pulses of the soleus: 0.24, 0.01, 0.80, 0.93 and 0.93 of the first at 25, 50, 100, 200 and 400 ms, against 0.24, 0.43, 0.89, 0.93 and 0.93 in the clone; the TA the same. Still does not reproduce: 50 ms is now with people (0.02, third quartile 0.13), the other four intervals are not |
| B11 | the Ia afferents of B12 (thresholds 6.3 and 3.15 mA, the synapses at 330): the soleus 713 spikes against 331, its afferents 400 against 145 | the M wave and the F wave of the TA the same (with 0.002 and 0.0085: 0.33 and 0.85 from 20 µV, 78 and 138 µV, 28.95 and 28.75 ms to the first unit). The F wave of the soleus, three seeds of the subject: 248 somas invaded against 67 or 68, persistence 0.99 from 20 µV against 0.84, against 0.86 and 0.83 in Fisher (1978): **lost**. Its amplitude, 342 µV, now meets Fisher's 370 ± 169 and 350 ± 120 µV |

**Which value takes the row of B11.** Copies of B11 with one value of the profile put back to that
of B11 (subject 1, 60 stimuli):

| value put back | somas invaded | persistence from 20 µV |
|---|---|---|
| the Ia synapses on the motoneurons at 600 | 68 | 0.87 |
| the thresholds of the Ia afferents at 18 and 9 mA | 247 | 0.98 |
| the `gKQ` of B11 | 247 | 0.98 |

The Ia synapses of B12 take it. At 60 mA the weaker synapse fires fewer somas in the H reflex, and a
soma that did not fire is open to the antidromic spike: the mechanism of section 2.1 the other way
round, where the larger reflex of the continuous membrane left 49 or 50 somas to invade. With 248
somas, `1 − (1 − p)^248` = 0.85 asks for p near 0.0077; with 0.0077 the soleus gives 0.79 from 20 µV
(three seeds of the subject) and 162 µV, so the persistence of Fisher lies between 0.0077 and 0.023.
What prevails when a value of the profile takes a row of another clone is a decision of the
authors (issue #170); with it the probability of the soleus was fit again (section 37.3).

**Which value moves the pairs of B14.** With the `gKQ` of B14 the copy gives the pairs of the clone,
interval for interval; the stronger afterhyperpolarization of A22 deepens the second reflex at 50
and 100 ms only.

The profile keeps the rows of seven of the nine (A19, A20, A22, A24, B12, B13 and B14; the pairs of
B14 move, but they did not reproduce before either), gives A21 its rate, and takes from B11 the
persistence of the F wave of the soleus at 0.023, which the probability of section 37.3 gives back.

**The clones whose command is found again.** The maximal contraction of each copy (the tract at 300
spikes/s), the command of each level of it found by the secant in seed 1, as issue #143 did, and the
seeds of the row with that command:
- A14 and A15: a maximum of 198.361 N·m, and 109.369 and 153.982 spikes/s, in place of 95 and 125,
  for 13.98 and 35.35% of it;
- A16 to A18: a maximum of 198.345 N·m, and 83.98, 99.433 and 122.792 spikes/s for 5, 10 and 20% of
  it;
- A25 to A27: 72.959, 82.232 and 96.433 spikes/s for the torque of each copy with pulses in seed 1.

| row | people | the clone | the copy |
|---|---|---|---|
| SD of the force, A14 (% of the maximum, seeds 1 to 4) | 0.15 [0.14; 0.17] | 0.156 | 0.122, 0.130, 0.110, 0.126 (0.122) |
| SD of the force, A15 | 0.37 [0.30; 0.42] | 0.311 | 0.252, 0.274, 0.192, 0.214 (0.233) |
| MDF, SOL at 5, 10 and 20% (Hz, seeds 1 to 5), pulses | 121.4 ± 18.6, 120.3 ± 21.2, 130.3 ± 23.0 | 126.9, 122.7, 121.8 | 128.4 ± 3.1, 127.9 ± 5.9, 132.2 ± 4.1 |
| MDF, MG, pulses | 122.9 ± 20.9, 124.9 ± 20.4, 135.7 ± 28.0 | 134.1, 150.2, 151.9 | 149.2 ± 7.5, 154.3 ± 5.6, 151.2 ± 7.6 |
| MDF, LG, pulses | 133.5 ± 23.0, 136.1 ± 25.9, 141.1 ± 35.5 | 149.5, 139.5, 140.1 | 140.0 ± 9.8, 144.8 ± 9.7, 150.4 ± 12.1 |
| MDF, SOL, continuous membrane | as above | 131.5, 126.2, 126.3 | 128.2 ± 5.4, 127.2 ± 5.5, 126.6 ± 5.4 |
| MDF, MG, continuous membrane | as above | 139.5, 150.9, 151.0 | 150.8 ± 10.6, 154.4 ± 5.5, 149.4 ± 6.1 |
| MDF, LG, continuous membrane | as above | 148.1, 139.3, 143.8 | 138.2 ± 6.9, 141.6 ± 4.9, 148.7 ± 11.8 |

- **The SD of the force is lost in A14 and A15**: both means fall under the first quartile of
  people. The units fire slower and more regularly: the soleus at 11.0 and 13.3 spikes/s with a CV
  of the interval of 0.030 and 0.025, against 14.3 and 18.4 spikes/s and 0.057 and 0.047 in the
  clones. **It is the weight of the tract by size.** Copies of A14 with one value of the profile put
  back to that of the clone (seeds 1 to 4):

  | value put back | maximum (N·m) | SD of the force (% of it) | soleus: rate, CV of the interval |
  |---|---|---|---|
  | none (the profile) | 198.4 | 0.122, 0.130, 0.110, 0.126 (0.122) | 11.0 spikes/s, 0.030 |
  | the `gKQ` of the clone | 219.6 | 0.096, 0.130, 0.116, 0.119 (0.115) | 16.5 spikes/s, 0.046 |
  | the twitch tensions of the clone | 312.1 | 0.098, 0.126, 0.122, 0.114 (0.115) | 11.3 spikes/s, 0.029 |
  | no weight of the tract by size | 128.3 | 0.175, 0.193, 0.137, 0.146 (0.163) | 10.1 spikes/s, 0.037 |

  Without the weight the row reproduces, but the tract at 300 spikes/s no longer recruits the pool
  whole, and the maximum falls to 128.3 N·m. With the `gKQ` of the clone A15 gives 0.240. By the rule
  of section 37.3 the weight stays in the profile: the rows of A19 to A22 and A24 were measured with
  it, and A14 and A15 lose theirs.
- **The MDF keeps its rows** in the soleus and the lateral gastrocnemius at the three levels, with
  either membrane, and the medial gastrocnemius at 10% stays out, as in the clones; **the medial
  gastrocnemius at 5% goes out** (149.2 and 150.8 Hz, against 134.1 and 139.5 in the clones). The
  soleus fires at 8.7 to 8.9, 10.2 to 10.3 and 11.7 to 11.8 spikes/s with pulses, against 9.8, 12.5
  and 15.4 in the clones (seed 1). The weight of the tract by size takes this row too: without it
  the copy of A16 (a maximum of 128.2 N·m, 77.329 spikes/s for 5% of it) gives 131.9 ± 10.2,
  140.3 ± 7.5 and 141.9 ± 9.4 Hz in the soleus and the medial and lateral gastrocnemii (seeds 1 to
  5), and the medial gastrocnemius comes back in. The weight stays, as for A14 and A15.

### 37.3 The values chosen with the profile

The authors chose the rule (issue #170): where two values of the profile meet, the one that keeps
more rows prevails, and a value fit to one row alone is fit again with the whole profile. The
profile names such values in `chosen`, with where they come from; every other value is that of a
clone, and a test checks both.

**The recurrent discharge of the soleus: 0.009.** B11 fit 0.023 to the persistence of the F wave of
Fisher (1978) with its own Ia afferents (issue #139, section 20); with those of B12 the H reflex at 60
mA leaves 248 somas to invade, against 67 or 68, and 0.023 gives 0.99 (section 37.2). Copies of B11
with the profile, three seeds of the subject, 60 stimuli each (`python/examples/f_waves.py`, the F
wave on the EMG minus that of the same stimulus without the discharge):

| probability | persistence: units / from 20 µV | amplitude over 20 µV (µV) | first unit / onset (ms) |
|---|---|---|---|
| 0.0077 | 0.81 / 0.79 | 162 | 27.65 / 28.75 |
| 0.008 | 0.81 / 0.79 | 172 | 27.65 / 28.75 |
| 0.0085 | 0.84 / 0.82 | 175 | 27.65 / 28.75 |
| **0.009** | **0.86 / 0.86** | 175 | 27.65 / 28.75 |
| 0.010 | 0.89 / 0.89 | 195 | 27.65 / 28.75 |
| 0.011 | 0.89 / 0.89 | 213 | 27.65 / 28.70 |
| 0.012 | 0.91 / 0.91 | 228 | 27.65 / 28.70 |
| 0.013 | 0.93 / 0.92 | 233 | 27.65 / 28.70 |
| 0.023 | 1.00 / 0.99 | 342 | 27.50 / 28.40 |

Fisher's people give 0.86 and 0.83, an amplitude of 370 ± 169 and 350 ± 120 µV and a latency of
30.2 ± 2.7 and 30.5 ± 2.3 ms. With the rule of issue #139 (the persistence from 20 µV between the two
sides), 0.009 gives 0.86 and 0.0085 gives 0.82: the profile takes 0.009.
- **The persistence and the latency reproduce**, as in B11.
- **The amplitude does not**: 175 µV, more than one standard deviation under both sides, as in B11
  (224 µV). It reaches both from 0.013 (233 µV), where the persistence is 0.92. No probability
  gives the two rows together, and 0.009 keeps the row the value was fit to, the one B11 reproduces.

**The recurrent discharge of the tibialis anterior: 0.002.** No clone has it: B11 names it and ships
without it (section 20). In B11 it is the probability at which the persistence of the F wave of the
tibialis anterior from 20 µV is Fisher's, 0.33 against 0.32 and 0.33, the source of the soleus; the
0.0085 of Liu et al. (2020), with their criterion of 0.1 mV, stays out. With the profile 0.002 gives
the same, 0.33 from 20 µV, 78 µV against 143 ± 98 µV and 28.95 ms to the first unit (section 37.2),
and 0.0085 gives 0.85.

B11 to B14 keep 0.023 in their diffs, where the diff wins over the profile, so their rows do not
move; a new clone with the profile takes 0.009 and 0.002.

### 37.4 The clones of theme A with the profile: A30 to A40 (withdrawn)

**Withdrawn on 2026-12-23 (issue #195).** A30 to A40 left before being compared with people; release 4.9.0 is the last
one that has them. What follows is the record of how they were made and of what was measured.

Each legacy scenario of theme A has a clone whose diff names the profile and holds only the
protocol of its task, `<id>-calibrated`. Where the profile changes the force of the muscles, the
command is found again so that the task is the same: the value that gives the mean torque of the
original over the window of its task in seed 1, by the secant on a factor of the command, to 1%,
kept to four decimals, those the editor keeps (the outputs are the same as with the six of the
secant, bit for bit). A12 and A13 have no such clone: A22 and A20 are their calibrated versions.

| clone | original | command: original → clone | window | torque: clone / original (N·m) |
|---|---|---|---|---|
| A30 | A1 | 100 axons, a mean interval of 3 ms → 360.337 spikes/s | 1 to 5 s | −14.891 / −14.930 |
| A31 | A2 | 400 axons, 11 ms → 102.165 spikes/s | 1 to 5 s | −26.211 / −26.286 |
| A32 | A3 | the interval in a ramp from 20 to 4 ms → from 20 to 3.369 ms | 0 to 20 s | −69.722 / −69.748 |
| A33 | A4 | a ramp of current to 20 nA in the soma → to 35.454 nA | 0 to 6 s | −22.814 / −22.926 |
| A34 | A5 | 60 → 61.832 spikes/s, gamma of order 10 | 0.2 to 1 s | −0.489 / −0.475 |
| A35 | A6 | 20 → 22.425 nA in the dendrite | 1 to 5 s | −52.620 / −52.498 |
| A36 | A7 | 140 → 165.648 spikes/s, gamma of order 4 | 6 to 16 s | −84.175 / −84.474 |
| A37 | A8 | 400 axons, 3 ms → 374.127 spikes/s | 1 to 5 s | −208.867 / −209.731 |
| A38 | A9 | 400 axons, 15 ms → 79.341 spikes/s | 2 to 8 s | −21.882 / −21.922 |
| A39 | A10 | two bursts of 250 → of 463.371 spikes/s | 0 to 8 s | −51.307 / −51.484 |
| A40 | A11 | the trapezoid 97.268 → 137.527 spikes/s above its base of 62.5 | 7 to 13 s | 5.358 / 5.399 |

- **The interval of a tract is a whole number of milliseconds.** The column `MEAN` of `NEURON_TYPE`
  is an integer in the legacy schema, so a factor on it moves the torque by steps: 2 ms in A1 gives
  −42.4 N·m, and 10 and 9 ms in A2 give −24.4 and −34.0. A30, A31, A37 and A38 take a constant
  rate in the same Poisson process instead, as A19 does with A11. A32 keeps the interval and
  deepens its ramp, which is not stored as an integer.
- **A34 stops at 3%.** Near the threshold the torque does not follow the rate smoothly: 61.45, 61.59,
  61.75 and 61.83 spikes/s give −0.423, −0.447, −0.490 and −0.489 N·m.
- **A39 keeps the self-sustained firing.** After the command ends the torque over 7 to 8 s is
  −10.9 N·m, with the bursts at 250 or at 463 spikes/s, against −14.4 N·m in A10.
- **In the seed of the original.** Each clone keeps the seed of its original, and the torque in it
  stays close to that of the original: A30 −14.098 against −14.397 N·m (seed 17), A31 −25.556
  against −25.329 (14), A32 −69.678 against −70.173 (16), A37 −209.026 against −210.017 (32) and
  A38 −22.207 against −21.625 (39); the others have seed 1.
- **Not compared with people.** Their diffs say `"compared": false`, and the tab of scenarios marks
  them *updated, not compared* until a row of the validity matrix measures them. Their references
  are in `public-scenarios.properties` (40 ms) and `full-duration-scenarios.properties` (their
  whole duration).

### 37.5 The clones of theme B: B18 to B26 (withdrawn)

**Withdrawn on 2026-12-23 (issue #195).** B18 to B26 left before being compared with people; release 4.9.0 is the last
one that has them. What follows is the record of how they were made and of what was measured.

The legacy scenarios of theme B get the same kind of clone, but for B1, whose calibrated version is
B11, and B3, B8 and B10, which the issue leaves out (the biceps, three motoneurons with nodes of
Ranvier, the fatigue of twenty units of the medial gastrocnemius). Their task is a stimulus, not a
command, and the rule of the issue is that the stimulus is brought to the same response where the
profile changes it. Each clone keeps the seed of its original (18 in B18, 24 in B19, 1 in the
others), and the response was measured in it.

**What the profile does to the curve.** The recruitment curves of the original and of a copy with
the profile (`remoto sweep --protocol hm`, the M wave from 0 to 23 ms after the pulse and the H
reflex from 23 to 45, seed 1, 0.5 mA steps from 1 to 30 mA), in B6:

| | B6 | copy with the profile |
|---|---|---|
| first H reflex (0.5 mV) | 12 mA | 5 mA |
| first M wave (5% of the maximum) | 11.5 mA | 11 mA |
| maximal M wave | 7.67 mV | 16.02 mV |
| maximal H reflex | 3.19 mV at 14 mA | 7.59 mV, 7.4 to 7.6 from 6.5 to 12 mA |
| Ia afferents of the TA on the CPN (of 280) | from 8.5 mA, all at 20 | from 3 mA, all at 7 |

The threshold by charge and the Ia afferents of the profile (an axon threshold of 6.3 in the PTN
and in the TA, against 18) bring the Ia afferents far below the motor axons, as in people, and its
MUAP doubles the M wave (B15 to B17 have both already, from B11 and B12).

**The rule, clone by clone.** For a test reflex, the response kept is its fraction of the maximal
M wave, on the rising limb, as conditioning experiments keep it, because what a test reflex shows
of an inhibition or a facilitation depends on its size (Crone et al. 1990, Exp Brain Res 81:35);
this choice is of issue #170, not of the authors of the originals. For a conditioning volley, the
number of Ia afferents of the TA it fires, counted at the point of the stimulus. For B9, the rule
its own text gives: the intensity where the H reflex with every afferent is largest. A pulse above
every motor axon stays where it is still above them. The intensities are found in 0.05 mA steps
where the curve is steep.

| clone | original | stimulus: original → clone | response kept | clone / original (seed of the original) |
|---|---|---|---|---|
| B18 | B2 | PTN 50 mA, kept | every motor axon (900) | M 15.12 / 7.66 mV, H 0.62 / 0.09 mV |
| B19 | B4 | none | (the command of B4, kept) | SOL 2502 / 3457 spikes/s, torque -11.92 / -18.48 N·m (1 to 30 s) |
| B20 | B5 | none (the imposed stretch) | (the command of B5, kept) | SOL 2880 / 4043 spikes/s before the stretch, 3910 / 7070 from 700 to 800 ms |
| B21 | B6 | PTN 13 → 5.85 mA, CPN 19 → 6.65 mA | H/Mmax 0.329 / 0.327; 277 Ia of the TA | first H 5.26 / 2.48 mV, conditioned 0.15 / 0.01 mV |
| B22 | B7 | PTN 13 → 5.8 mA, CPN 15 → 5.25 mA | H/Mmax 0.320 / 0.323; 191 Ia of the TA | H at the interval of 0 ms: 0 / 0.84 of the test reflex |
| B23 | B9 | PTN 14 → 9 mA | the largest H with every afferent | H 3.59 / 1.03 mV, Ia fired 320 / 144 |
| B24 | B15 | PTN 25 mA, kept | every motor axon | CMAP 11.43 / 11.43 mV, twitch 816 / 1027 N |
| B25 | B16 | PTN 25 mA, kept | every motor axon left | CMAP 9.86 / 9.86 mV, twitch 776 / 979 N |
| B26 | B17 | PTN 12 mA and the Ia gain of 660 nS, kept | (the curve is the same) | the hm curve the same, value by value, 1 to 30 mA |

- **The H reflex without the M wave.** At their new intensities the test reflexes of B21 and B22
  come with no motor axon fired (an M wave of 0.01 mV), and 546 and 535 motoneurons in the reflex,
  against 475 in B6 and B7, where 48% of the motor axons fired at 13 mA and their antidromic spikes
  took part of the reflex.
- **B21 keeps the abolition, nearly.** The conditioned reflex is 0.15 mV, with 76 motoneurons:
  0.03 of the test reflex, against 0.004 in B6.
- **B22: the inhibition 1 ms earlier.** The curve of the conditioning-test interval
  (`--protocol ct`, -5 to 20 ms, seed 1), as a fraction of the test reflex alone (2.47 mV in B7,
  5.14 in the clone):

  | interval (ms) | -1 | 0 | 1 | 2 | 3 | 4 | 6 | 10 | 20 |
  |---|---|---|---|---|---|---|---|---|---|
  | B7 | 1.00 | 0.84 | 0.01 | 0.01 | 0.02 | 0.21 | 0.49 | 0.63 | 0.85 |
  | B22 | 0.96 | 0 | 0 | 0.02 | 0.17 | 0.41 | 0.64 | 0.70 | 0.94 |

  The course is the same, one millisecond earlier, so at the interval the scenario keeps, 0 ms,
  the reflex of the clone is abolished. Which value of the profile moves it was not looked for.
- **B23: a plateau.** With every afferent the reflex of the copy is within 7.18 and 7.29 mV from 7
  to 12 mA; the rule takes the largest of the grid, 9 mA. There every Ia afferent fires, so the 80
  lost take the reflex to 0.49 of the whole one (3.59 of 7.29 mV), against 0.33 in B9 (1.03 of
  3.13 mV at 14 mA, where 224 of the 400 fire).
- **B24 and B25: the twitch.** The tensions of the profile (Arnold et al. 2010) take the twitch of
  the soleus to 0.79 in both, with the time of its peak and the CMAP the same (135.5 and 160.5 ms
  after the pulse), so the pair keeps its ratio, 0.95.
- **B19 and B20: the command of the originals, kept.** Both keep the tract of configuration 24, 400
  axons with a mean interval of 12 ms, and it was not found again for the profile. (This note said
  until 22/12/2026 that they have no command and fire by the spindles alone. Without the synapses of
  the tract, in 700 ms, the spikes of the soleus go from 1813 to none in B19 and from 3321 to 1077 in
  B20.) In B19 the ankle is still and the Ia afferents do not fire: the same 392 motoneurons of the
  soleus fire by the command, more slowly than in B4. In B20 they fire by the command and by the Ia
  afferents, whose synapses go from the 600 nS of configuration 24 to the 330 of B12, and the stretch
  raises the firing by 36%, against 75% in B5.
- **B26.** B17 is B12 with the Ia gain doubled, and B12 already had the Ia afferents of the
  profile; the clone differs from B17 only in what the curve does not see (the recurrent discharge,
  the tensions, the `gKQ` and the Ia afferents of the TA).
- **Not compared with people.** Their diffs say `"compared": false`, as A30 to A40. Their references
  are in `public-scenarios.properties` (40 ms) and `full-duration-scenarios.properties` (their
  whole duration).

### 37.6 The clones of theme E: E11 to E20 (E18 and E19 stay)

**E11 to E17 and E20 were withdrawn on 2026-12-23 (issue #195)**, before being compared with people;
release 4.9.0 is the last one that has them. E18 and E19 stay, because issue #188 uses them. What follows
is the record of how the ten were made and of what was measured.

Every legacy scenario of theme E gets a clone; the issue leaves none out. Each keeps the seed of its
original (25 to 28 in the position task, 1 in the others), and what its text points at was measured
in it, over its whole duration. Where a command holds the task, the command is found again for the
same task by the secant, as for A30 to A40: the mean torque in E12 (1 to 5 s) and E18 (2 to 22 s),
and the mean angle of the ankle in E13 (2 to 30 s), the position the foot holds against its load,
which with the same load and the same joint is the same torque of the muscles. The interval of the
tract is an integer number of ms in the legacy tables, so where the command is an interval (E12 to
E16) it becomes a constant rate in the same process, as A30 to A33 did.

| clone | original | protocol: original → clone | what is kept | clone / original (seed of the original) |
|---|---|---|---|---|
| E11 | E1 | none (the imposed angle) | (no command) | Ia of the TA 6146 / 6148 spikes, the same receptor |
| E12 | E2 | interval 12 ms (gamma, order 10) → 103.8336 spikes/s | mean torque, 1 to 5 s | -22.76 / -22.90 N·m; -12.77 with the profile alone |
| E13 | E3 | interval 10 ms (Poisson) → 116.6625 spikes/s | mean angle, 2 to 30 s | -5.05 / -5.07°; -2.30 with the profile alone |
| E14 | E4 | as E13 | the command of E13 | -5.15 / -5.09° |
| E15 | E5 | as E13 | the command of E13 | -4.89 / -4.82° |
| E16 | E6 | as E13 | the command of E13 | -3.10 / -2.41° |
| E17 | E7 | none (the imposed stretch) | (no command) | Ia of the SOL 6549 / 6517 spikes, the same receptor |
| E18 | E8 | 53 → 69.0283 spikes/s | mean torque, 2 to 22 s | -7.04 / -7.03 N·m; -3.29 with the profile alone |
| E19 | E9 | the Ia gain of the triceps surae 600 → 660 nS, double that of E20 | (the push is kept) | 2 / 10 volleys of the soleus after the push |
| E20 | E10 | the Ia gain 300 → 330 nS, that of the profile | (the push is kept) | 0 / 29 spikes of the soleus after the push |

- **E11 and E17: the spindle alone.** No value of the profile is of the spindle, so the receptor
  gives the same rate (its peak, 382.7 in E11 and 84.1 in E17, the same in both). The spikes of the
  Ia afferents move by a few, as do those of the motoneurons of the TA that they fire in E11, 408
  against 414.
- **E12: the closed loop.** For the same command the soleus gives 351 N against 634, with the
  twitch tensions and the slow potassium conductance of the profile. At 103.8336 spikes/s it gives
  629 N, with 543 motoneurons firing against 572, and its force ranges over 467 N in the cycle of
  the sine against 560.
- **E13 to E16: one command for four.** E4 to E6 are E3 with afferents switched on or off, and
  their clones keep the command of E13, so that they still differ only in the afferents; a search
  for each would put the effect of the afferents into the command. This choice is of issue #170,
  not of the authors of the originals. With the same angle, the twitch tensions of the profile share
  the force otherwise: the soleus 794 N against 708, the medial gastrocnemius 99 against 160 and the
  lateral 45 against 69, and the standard deviation of the angle is 0.15° against 0.20°. The Ia
  afferents give 0.16° of plantar flexion (E13 against E15), against 0.25° (E3 against E5), with the
  depression of their synapses and the 330 nS of the profile; the seeds differ, and E14, whose group
  II afferents reach no motoneuron, is 0.10° from E13. The Ib inhibition takes 1.95° from E13,
  against 2.66° from E3.
- **E18: stiffness and reflex gain.** The identification of section 25 (the last 18 s of the 20 of
  perturbation, at 2048 Hz, seed 1) gives an intrinsic stiffness K of 39.9 N·m/rad and a reflex gain
  G of 7.85 N·m·s/rad, against 37.1 and 25.5 in E8; the people of van 't Veld et al. (2021a) have
  90.9 (75.9–105.2) and 10.94 (8.15–19.60) at −5 N·m. With the profile G falls to 0.31 of that of E8,
  below the median of the people and just below their range, and K stays below it. Without the error that
  the mean of the torque adds (section 25.6) K is 32.7 and G 2.5, below every subject (4.86–17.06). This is one run
  of one seed, and no row of the matrix measures the clone yet (step 5 of the issue).
- **E19: the depression of the Ia synapses takes the clonus.** Copies of E9 with the 660 nS and one
  value of the profile put back to that of E9 (seed 1):

  | value put back | volleys of the soleus after the push | spikes of the soleus at rest, 1 to 2 s |
  |---|---|---|
  | none (E19) | 2 (455 and 84 spikes), the foot stops at 10.4° | 0 |
  | the depression of the Ia synapses | 10, every 0.40 s | 0 |
  | the slow potassium conductance | 2 (453 and 100 spikes) | 0 |
  | the twitch tensions | as E19, spike by spike | 0 |
  | all, with 600 nS | as E9, spike by spike (3332 spikes, 10 volleys) | 0 |

  The twitch tensions do not reach E9, which has the twitches of Raikova of subject S0
  (`motorUnitRaikova`). With the whole profile, a larger gain gives 3 volleys at 770 nS, 4 at 825
  (5 spikes at rest) and 5 at 880 (241 at rest), and a clonus that does not die out from 935 nS, where
  the soleus already fires at rest, 496 spikes from 1 to 2 s, and from 990 nS moves the foot before
  the push. With the depression of the profile no gain leaves the foot at rest and keeps the clonus.
  The depression keeps the rows of B13 and B14, and the clonus of E9 has none, so by the rule of the
  issue the profile prevails; the clone is left to the authors.
- **E20: the healthy gain.** The 300 nS of S0 give way to the 330 of the profile, by the same rule.
  The single volley of E10, 29 spikes, goes, and the foot stops where it stops in E10, 10.44°, as
  that volley did not move it.
- **Not compared with people.** Their diffs say `"compared": false`, as A30 to A40 and B18 to B26.
  Their references are in `public-scenarios.properties` (40 ms) and
  `full-duration-scenarios.properties` (their whole duration).

### 37.7 The clones of theme D: D5 to D8 (withdrawn)

**Withdrawn on 2026-12-23 (issue #195).** D5 to D8 left before being compared with people; release 4.9.0 is the last
one that has them. What follows is the record of how they were made and of what was measured.

The four legacy scenarios of theme D, recurrent inhibition, get a clone each. Each keeps the seed of
its original (44 in D4, 1 in the others), and what its text points at was measured in it, over its
whole duration. Where the command holds a contraction, it is found again by the secant for the same
mean force of the soleus, the rule of the issue, in place of the rate of the motoneurons that the
text of D1 looks at: the force is what the command of both is set by. The interval of the tract is
an integer number of ms in the legacy tables, so it becomes a constant rate in the same process, as
in E12 and E13.

| clone | original | protocol: original → clone | what is kept | clone / original (seed of the original) |
|---|---|---|---|---|
| D5 | D1 | interval 12 ms (gamma, order 10) → 89.2419 spikes/s | mean force of the soleus, 1 to 5 s | 235 / 234 N; 169 with the profile alone |
| D6 | D2 | none (the pulses of 20 mA) | (the train is kept) | 18 / 19 antidromic spikes per motoneuron |
| D7 | D3 | none (the current of the Renshaw cells) | (no motoneuron) | the same 6333 spikes of the Renshaw cells |
| D8 | D4 | interval 6 ms (Poisson) → 186.9331 spikes/s | mean force of the soleus, 0.5 to 1.5 s | 1971 / 1968 N; 1490 with the profile alone |

- **D5 and D8: more motoneurons, slower.** For the same force, with the profile, more motoneurons
  fire, each less: 321 at 8.2 spikes/s on average against 275 at 10.4 in D5, and 839 of the soleus at 13.1
  against 737 at 19.8 in D8. The Renshaw cells change little: 91.5 spikes/s against 92.5 in D5, 407
  against 425 in D8. Their rate follows their noise more than the motoneurons: in the copy of D1
  with the profile alone, with the motoneurons at 7.5 spikes/s, they fire at 89.9.
- **D8: the recurrent pathway still smooths, by less.** The text of D4 says that without the Renshaw
  cells the force is higher and less smooth. Switched off in the original and in the clone (seed 44):

  | | force, 0.5 to 1.5 s (N) | ripple (N) |
  |---|---|---|
  | D4 | 1968 | 0.66 |
  | D4 without the Renshaw cells | 2030 (+3.1%) | 0.81 (+22%) |
  | D8 | 1971 | 1.29 |
  | D8 without the Renshaw cells | 2051 (+4.1%) | 1.33 (+3%) |

  The ripple is the standard deviation of the force less its mean over 50 ms. The standard deviation
  of the force itself is larger with the cells in both, 16.5 N against 12.3 in D4, because the force
  still rises over that second, and rises more with them. With the profile the force is higher without
  the cells, as in D4, and less smooth, but only just, and its ripple is double that of D4 with them:
  each motoneuron fires slower, and the train of its twitches is less fused.
- **D6: the last pulse of the train.** The threshold by charge of the profile keeps 20 mA above the
  threshold of the five motor axons at every pulse at 60 and 120 Hz, and during the train the soma and
  the terminals fire as in D2 (30 and 55, 30 and 60 spikes), with the Renshaw cells at 31 and 15
  spikes against 32 and 14. The pulse that starts at the end of the train lasts one step of 0.05 ms
  (section 14.3), enough for the threshold by current of D2 and not for that by charge, so each
  motoneuron gets 18 antidromic spikes in place of 19. With the conduction velocities of the profile
  the antidromic spikes reach the soma 0.8 to 2 ms later. With the recurrent discharge of the profile
  the terminals still fire once per pulse, no more.
- **D7: nothing of the profile.** The Renshaw cells are alone, and no value of the profile is of them:
  the clone fires as D3, spike by spike.
- **Not compared with people.** Their diffs say `"compared": false`, as A30 to A40, B18 to B26 and
  E11 to E20. Their references are in `public-scenarios.properties` (40 ms) and
  `full-duration-scenarios.properties` (their whole duration).

### 37.8 The clones of theme F: F4 to F6 (withdrawn)

**Withdrawn on 2026-12-23 (issue #195).** F4 to F6 left before being compared with people; release 4.9.0 is the last
one that has them. What follows is the record of how they were made and of what was measured.

The three legacy scenarios of theme F, posture and biomechanics, get a clone each, with the seed 1
of their originals, and what their texts point at was measured in them. Where the command drives a
contraction, it is found again by the secant, and the interval of the tract becomes a constant rate
in the same gamma process, as in D5 and D8.

| clone | original | protocol: original → clone | what is kept | clone / original (seed 1) |
|---|---|---|---|---|
| F4 | F1 | interval 20 ms (gamma, order 25) → 72.6705 spikes/s; 12 s → 3 s | time at which the ankle passes -5° | 1731 / 1730 ms; 2066 with the profile alone |
| F5 | F2 | none (the angle is imposed, the muscles passive) | (no command) | the same torque, sample by sample |
| F6 | F3 | interval 12 ms (gamma, order 10) → 84.9683 spikes/s | mean force of the soleus over the second of the run | 246.4 / 246.9 N; 225.6 with the profile alone |

- **F4: the time to fall.** F1 holds the ankle still for the first second and then lets the body go,
  and it falls backwards. The example of projectFR it comes from records the time to fall, and the
  command is found again for it, chosen by the authors on 22/12/2026. The torque the muscles hold the
  ankle with in that second would not keep the task: in F1 it falls from -60 N·m at 0.25 to 0.5 s to
  -15 at 0.75 to 1 s, and with the profile it falls less, so the command that gives the same torque
  from 0.5 to 1 s, 92.0 spikes/s, leaves more torque at the release, and the body passes -5° at 1538
  ms. With 72.67 spikes/s the muscles hold -16.3 N·m from 0.5 to 1 s, against -23.5 in F1 and -11.0
  with the profile alone, and the soleus fires 3356 spikes in that second, against 5288.
- **F4: 3 s in place of 12.** With every command found again, from 1.45 to 2 times the rate of F1,
  the run of 12 s has no finite value from 2.9 to 3.4 s on (from 7.4 s at 1.5 times): once the body
  has fallen past -90°, the fibres of the soleus, more active, shorten to half their optimal length,
  and their pennation reaches 90°, where the Hill model has no number. In F1 and in the copy with the
  profile alone they stop at 0.56 and 0.57 of the optimal length, with a pennation of 57° at most, and
  the 12 s end in numbers. The body has fallen long before, so the clone lasts 3 s, the duration of
  the sweep in the text of F1; in them the pennation of the soleus reaches 70° and the body -56°,
  against 39° and -52° in F1. The run of 3 s is not the start of that of 12 s (the angle differs by
  up to 0.4°), and in it the body passes -5° at 1731 ms. The description in the file of F1 says that
  the angle passes -5° at about 1.3 s; with the engine of this version it passes at 1730 ms in seed 1.
- **F5: nothing of the profile.** The angle is imposed and the four muscles stay passive: no
  motoneuron fires, and no value of the profile acts on a passive muscle. The torque, the angle, the
  forces and the EMG are those of F2, sample by sample.
- **F6: the same force from slower motoneurons.** The 800 motoneurons of the soleus are all of type S,
  with the twitch tensions of the profile, 0.0238 to 1.5053 in place of 0.03 to 1.9. For the same mean
  force, 276 fire at 8.4 spikes/s on average from 0.2 to 1 s, against 263 at 11.6 in F3, and the
  force goes between 209 and 440 N after the first 0.2 s, against 210 and 444; the length and the
  velocity of the muscle follow the imposed angle, as in F3. The force is steep in the rate here: from
  0.99 to 1.02 times the rate of F3 the mean force goes from 219 to 246 N, and at 1.1 times to 330.
- **Not compared with people.** Their diffs say `"compared": false`, as A30 to A40, B18 to B26, E11 to
  E20 and D5 to D8. Their references are in `public-scenarios.properties` (40 ms) and
  `full-duration-scenarios.properties` (their whole duration).
