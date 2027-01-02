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
- The values the calibration measured one at a time were gathered in version 1 of a profile of the
  ankle (sections 37.1 to 37.3). Version 2 is chosen as a whole: five of its values hold most of the
  comparisons with people (section 37.9). Version 3 has more descending axons, an effective number, so
  that each fires at 100 spikes/s at the maximal force (section 37.10). Version 4 was not adopted (section 37.12).
  Version 5 puts 105 of 129 lines inside people, against 96, and its maximal torque is 5.5 N·m above them (section 37.15).
- The gate tested version 3, not 5, with twelve measures of unused sources (section 42). **No group of measures passes**: 1 hit
  in 12, and the model before the calibration is closer to people in 7. Where each error comes from
  is in section 42.5.

**What it changes for who uses the model**

- For several trials of one person, keep `subjectSeed` and change `seed`; for several people, change
  `subjectSeed`.
- A new study of the ankle can start from the profile (`"profile": "ankle"` in a diff of
  `scenarios/calibrated/`) or from a public scenario that has it: those at the end of section 37.15.
- `"ankle"` is a shortcut to the current version, which is 5. In work that others will repeat, write
  `"ankle-5"`: a name with a number never changes its values. Sections 37.9, 37.10, 37.12 and 37.15 say what changed.
- The gains of version 5 were measured with the afferents off. With them on, 9 of 16 lines are inside people, against 10 in version 3 (section 37.15).
- Do not compare ReMoto with the reserved sources of section 42.2.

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
(`test_scaled_nerves_give_the_expected_latencies`, `legacy-h-reflex-m-wave`, its seed and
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
block, so the subject is the same: at 28 °C of skin, on `legacy-h-reflex-m-wave`, every motor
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
the direction and the order of magnitude compare. On `legacy-h-reflex-m-wave` with the nodes of
the tibial nerve at 30 °C the same stimulus recruits at least as many Ia as at 36 °C, and the run
changes.

## 35. The ageing ankle: loss, reinnervation, neuromodulation and the command

The question of issue #114: in an ankle of about 70 years, how much of the instability of the
force and of the angle comes from each of four changes the model already has — the loss of motor
units from the largest down (`motoneuronLoss`, issue #80), the reinnervation of their fibres by the
units that stay (`reinnervation`, issue #91), less neuromodulation (`persistentModulation`, issue
#96) and the descending command (a slow common input, section 26.3).

**The three scenarios of this section, A23, A24 and G13, are now on version 5 of the profile and give other numbers** (issue #194, section 37.15). The numbers below are
of the runs of this section, with the parameters that the scenarios had until release 4.14.0.

**The two models of this section are not at the same level (issue #200).** The 5% of the young one is 2.6%
of what its whole pool gives, and that of the old one 4.9% of what the units that are left give. At 5% of
each one's own maximum the loss and the reinnervation alone take the CV of the torque to 2.3 times that of
the young model, more than the 1.44 of Tracy (2007): the slow input, fitted here to fill a gap, has none to
fill. Section 46.4, in [Muscle and torque](muscle-and-torque.md), has the comparison made again. And in the
rows with d = 0.0055 the slow input of the run with seed 2 is the one drawn with that seed; A23 carries that
of seed 1, and with seed 2 its CV is 3.26%, not 3.50%.

**The variant.** Each change is set from a measure of people where one is open, and otherwise from
the abstract of a study:

| change | value | from |
|---|---|---|
| loss | 40% of each pool, the largest units first | the tibialis anterior of men: a MUNE of 91 at about 65 years against 150 in the young (McNeil et al. 2005, doi:10.1002/mus.20276, the abstract). Dalton et al. (2008, doi:10.1002/mus.20984, the abstract) found no significant loss in the soleus at about 75, so in the soleus 40% is an upper bound |
| reinnervation (uniform rule) | the fraction that makes every unit that stays 1.32 times stronger and larger: R = 0.1202 (SOL), 0.1467 (MG), 0.1466 (LG), 0.1245 (TA) with the twitches of the force task and of the TA of A20 (`delta-f-ta`, whose tensions are those of A13 scaled, so lost/kept is the same); 0.1346 (SOL), 0.0801 (MG) and 0.0799 (LG) with the twitches of Raikova of the position task, where the TA does not fire and is left as it is | the ratio of the median MUAP amplitudes of the old (61 to 79 years) and the young adults of OSF 3maut, 0.168 and 0.127 mV (`datasets/osf-3maut.md`) |
| neuromodulation | `persistentModulation` 0.54 | the ratio of the medians of ΔF per participant, old and young of OSF 3maut, 2.29 and 4.24 spikes/s |
| command | the rate of the tract times 1 + d·s(t), s the slow input of section 26.3 (seed 1); d = 0.0055 | d is the depth that brings the coefficient of variation of the torque at 5% MVC to 1.44 times that of the young model, the ratio of the old (73 ± 6 years) and the young of Tracy (2007, doi:10.1007/s00421-007-0538-0, the abstract) in plantarflexion, 1.78 and 1.24%; Castronovo et al. (2018, doi:10.1152/jn.00093.2018, the abstract) tie the loss of steadiness with age (R² 0.6, the TA at 20% MVC, 24 to 75 years) to more common synaptic input at low frequencies |

**The fraction that gives 1.32.** The factor of the uniform rule is 1 + R · lost/kept, with the sums
of the peak of the twitch times its twitch–tetanus ratio (Raikova's in a muscle that uses them).
The sums were read from the engine, not computed: with the same loss and the spikes the same, the
force of each muscle with R divided by that without is the factor, constant to the last digit. In
the triceps of `legacy-force-variability`, lost/kept is 2.662 in the soleus, 2.181 in the medial
and 2.183 in the lateral gastrocnemius; in the TA of `delta-f-ta`, 2.571; with the
twitches of Raikova of `legacy-position-task`, 2.377, 3.995 and 4.003, read from the activation of
each muscle in its first 10 ms (its force has a passive part), with the command at 150 spikes/s from
the start so that all three fire before the feedback parts the two runs. A first try with
R = 0.17 and 0.25, from the peaks of the twitches alone, gave factors of 1.45 to 1.55; its runs were
converted exactly (below), not repeated.

**The runs.** The triceps of `force-variability-10-mvc` (withdrawn after release 4.14.0, issue #194; isometric, the command of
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

**The position task.** `legacy-position-task` (G4): the foot free from 5° on against 1.2 N·m, the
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

**The triangle of the TA.** The pool of A20 (`delta-f-ta`, issue #160: the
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

This section and those up to 37.8 are about version 1 of the profile, which is now
`scenarios/calibrated/profiles/ankle-1.profile.json`; version 2 is in section 37.9. Each of its values is copied from
the diff of the clone it comes from, with the source of that change in front of its own, but for
those the authors chose with the profile, which its `chosen` names (section 37.3). A diff
names it with `"profile": "ankle-1"`, and `scripts/calibrated-scenarios.py` applies the profile to the
original before the changes of the diff, so where both give a value the diff wins: the 0.3 ms of
the roots of B14 over the 1.0 ms of the nerve. The 19 clones of issue #152 are as published; eleven
clones of theme A (section 37.4), nine of theme B (section 37.5), ten of theme E (section 37.6), four
of theme D (section 37.7) and three of theme F (section 37.8) were made with the profile, and so was A41
(section 23.10), with forces of its own.

**Of these 37 clones, E18 stays public.** None of the 37 was compared with people, and the profile
changes before the ones that are worth it are made again (issue #194), so issue #195 withdrew the other 35
on 2026-12-23. Release 4.9.0 is the last one that has them, and the sections below keep their measurements.
E19 stayed to be measured (issue #188), gave no clonus, and issue #194 withdrew it on 2027-01-01: release 4.14.0 is the last one that has it.

### 37.1 The inventory

**Profile** (the four muscles of the ankle unless the row says otherwise):

| value | muscles | from | issues |
|---|---|---|---|
| the MUAP: the curves of the Fortran ReMoto (`muapModel` "fortran"), `AMP_EMG` and `DUR_EMG` of the soleus of `legacy-position-task` for S, FR and FF, 18.4 mm of subcutaneous tissue | the four | B11 to B14; A16 to A18 and A25 to A27 in the triceps surae | #82, #139 |
| the conduction velocities drawn from a Gaussian: motor axons 48.5 ± 3.3 m/s (44 to 53), Ia afferents 64.5 ± 3.3 (62 to 67) | the four | B11 to B14 | #82 |
| the threshold by charge on the posterior tibial nerve, with `tauSensory` 1.0 ms | the nerve | B12, B13 | #98, #148 |
| the thresholds of the Ia afferents at 0.35 times those of configuration 24 (6.3 and 3.15 mA) | the four | B12 to B14 (the TA in B14) | #148, #110 |
| the Ia synapses on the motoneurons at 0.55 times their `GMAX` (330) | SOL, MG, LG | B12 to B14 | #148 |
| the depression of the Ia synapses on the motoneurons ("D", `TAU` 4500, `VARIATION` 1.7), fitted to a source read the wrong way round (section 14.1) | the four | B13, B14 | #151 |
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
| the fast component of the depression (`fdp1`) | none of the four values run gives the pairs and the trains of people together | 14.5 |
| the spread of the delays of the tract (`tsd1`) | no measurement gives it; the authors have not chosen one | 21.4 |
| the short-range stiffness of the Hill muscle (`srs1`), the spindle with no mass (`spm1`) | options of the muscle and the spindle that no clone uses | 25.1, 25.5 |
| the queue per delay in the groups of synapses (`synapseQueueOrder` "arrival", `sqo1`) | an option that no clone uses; whether it becomes the default is left to the authors | 21.5 |
| the group II afferents on | the M2 of the gastrocnemii above every subject | 25.4 |
| the `DUR_EMG` of the TA × 1.4 | left out by mistake: issue #149 had chosen it for the clone of the TA; version 2 has it | 21.1, 37.9 |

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
  it, and A14 and A15 lose theirs. **Section 46.6 corrects the reading of this table** (issue #200): the
  128.3 N·m are 0.63 of what the pool without the weight gives whole, and at the same level of the whole
  pool the SD is the same with the weight and without it, below people in both.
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
protocol of its task, named `<id>-calibrated` until release 4.9.0. Where the profile changes the force of the muscles, the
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

### 37.6 The clones of theme E: E11 to E20 (E18 stays)

**E11 to E17 and E20 were withdrawn on 2026-12-23 (issue #195)**, before being compared with people;
release 4.9.0 is the last one that has them. E19 was withdrawn on 2027-01-01 (issue #194), and release 4.14.0 is the last one that has it. What follows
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
  of one seed; five seeds give 26.0 and 2.9 (section 25.7), and the matrix has the row.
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
  the 12 s end in numbers. (Since issue #198 a run that gets there stops with an error, section 7.)
  The body has fallen long before, so the clone lasts 3 s, the duration of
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

### 37.9 Version 2 (issue #202)

Version 1 gathered values found one at a time. Version 2 is chosen as a whole, after the corrections of the engine
of releases 4.11.0 and 4.12.0. It is the file `ankle-2.profile.json`, `"profile": "ankle-2"` in a diff, and was `"ankle"` until version 3 (section 37.10). Version 1 is as it
was, value for value, in `ankle-1.profile.json`, `"profile": "ankle-1"`: it is the one to repeat a result of sections 37.1 to 37.8, 23 or 45.
Three public scenarios were made with it, E18, E19 and A41, and named it. Issue #194 withdrew E19 and made the other two again on version 5 (section 37.15).

**What changed from version 1:**

| value | version 1 | version 2 | why | class |
|---|---|---|---|---|
| `spindleChain` | off | `"source"` | the chain fibre of its own article (section 6.1) | from another model |
| `persistentCalcium` and `gammaCa` | the original rule, and the `gammaCa` of the scenario (0 in the original ones) | `"sustained"`, 0.30, with a command that starts from 0 | the rule of the article of the current; at 0.30 the rates stay with people and part of the ΔF is there (section 17.2) | the rule from another model, the size tuned here |
| the depression of the Ia synapses, `TAU` and `VARIATION` | 4500 ms, 1.7% | 2500 ms, 7.5% | version 1 was fitted to a table read the wrong way round (section 14.1) | tuned here |
| the maximal force of the SOL, MG and LG, and their twitch tensions | 3586, 1306 and 606 N (61 N/cm²) | 2233.9, 813.6 and 377.5 N (38 N/cm²) | the maximal torque of people (sections 23.10 and 46.5) | tuned here |
| `DUR_EMG` of the TA | that of the soleus | 1.4 times it | the MUAP of the TA of people has 1.42 times the time constant of that of the triceps surae (section 21.1); chosen in issue #149 and left out of version 1 by mistake | tuned here |
| `IN IaIn-MN` of the soleus | 500 nS, that of the scenario | 10 nS | at 500 one volley silences the H reflex (section 45.1) | tuned here |

The other values are those of version 1. From another model: the MUAP and the thickness of the tissue (ReMoto_AIDP and
the Fortran ReMoto), the conduction velocities and the force of the TA. Tuned here: the recurrent discharge, the
thresholds of the Ia afferents and the `tauSensory` of the nerve, their synapses at 330 nS, the `gKQ` of the triceps
surae and the weight of the tract by size. **No value was measured in people and taken as it is.** The file has the class of
each one, in `class`.

**The rule for a conflict**, written before the runs: when two measures ask for different values, the one with more rows of
the matrix in *reproduces* wins; with a tie, the value that has a source, and then that of version 1. A row that is
lost stays in the matrix as *does not reproduce*, with the value that causes it. It was needed once: the depression that gives
the H reflex at the rates of the pulses ends the clonus after a few volleys (section 37.6), and the depression stays.

**Sensitivity: which values each group of measures depends on.** Each tuned value went to the two ends of a range that these notes
sustain, one at a time, with seeds 1 to 3. An effect counts when the paired difference between the ends is at least a quarter
of the distance between the quartiles of people, or the fixed step in the table where a source gives a single number, with
the same sign in the three seeds. Under 0.4 of that in every measure, the value has no effect in its range. The measures are of
sources already used, and none is reserved for the gate (section 42.2). The runs are of the engine
`…-cmp1`, before `dec1`, `evt1` and `aff1` (issues #219 and #220). The base ran again on the engine of the release, and no measure
of it moved by as much as the step that counts.

| group | measure | step that counts | the base | values it depends on: range, and the measure at the two ends |
|---|---|---:|---:|---|
| motor pool | mean rate of the SOL at 10% MVC (spikes/s) | 1.0 | 7.42 | `gammaCa` 0.20 to 0.45: 6.66 to 8.21. The `gKQ` × 4 to × 8 is just under the step: 8.02 to 7.04 |
| motor pool | ΔF of the TA (spikes/s) | 0.40 | 3.10 | none of the two that reach it (`gammaCa`, the weight of the tract by size) |
| nerve | persistence of the F wave of the SOL | 0.10 | 0.85 | its recurrent discharge, 0.0077 to 0.023: 0.80 to 0.98; the Ia synapses, 300 to 360 nS: 0.90 to 0.71 |
| nerve | persistence of the F wave of the TA | 0.10 | 0.33 | its recurrent discharge, 0 to 0.0085: 0 to 0.86 |
| nerve | maximal M wave of the SOL (mV) | 2.3 | 14.9 | none |
| H reflex | Hmax/Mmax | 0.05 | 0.514 | the Ia synapses, 300 to 360 nS: 0.41 to 0.64 |
| H reflex | fall of the H reflex at 1 Hz (%) | 10 | 45.9 | the depression, `VARIATION` 5.5 to 9%: 36.4 to 50.6 |
| stretch reflex | reflex gain G (N·m·s/rad) | 3.0 | −1.61 | none |
| stretch reflex | intrinsic stiffness K (N·m/rad) | 7.6 | 20.2 | none |
| stretch reflex | clonus | lasts or not | it dies | none: it dies at both ends of the four values that reach it |

- **Five values hold the comparisons:** the two recurrent discharges, the Ia synapses of the triceps surae, their depression and `gammaCa`.
- **The two values of the F wave of the soleus do not add up.** With seeds 1 to 5, from 300 to 360 nS the persistence falls from 0.87 to
  0.64 with a recurrent discharge of 0.0077, and from 0.99 to 0.96 with 0.023. With the larger one almost every stimulus already
  has a unit in the F wave.
- **No effect in their range:** the weight of the tract by size (1.5 to 2.0), the thresholds of the Ia afferents (0.325 to 0.40 of
  the original), the `tauSensory` of the nerve (0.8 to 1.35 ms) and, on the stretch reflex, the specific tension of the triceps surae (38 to
  47 N/cm²), which the maximal torque sets.
- **No effect in the range is not a reason to drop the value,** since the defaults of the engine are far from those ranges. With the
  original thresholds of the Ia afferents the H reflex almost goes: Hmax/Mmax is 0.05 to 0.16 for pulses up to 1000 µs, and the M wave comes
  first. With `tauSensory` 0.65 ms the chronaxie of the H reflex is 719 to 725 µs, below the quartiles of people (815 to 1274 µs), and its
  threshold over that of the M wave leaves them from 50 to 300 µs (seeds 1 to 3). Both stay. Without the weight of the tract by size
  no command up to 2000 spikes/s brings every motoneuron of the TA to fire: there is no maximal contraction, and with it goes every level in
  % MVC. It stays too.
- **No value of the profile mends the stretch reflex.** G and K stay far from people at both ends of every one, as in the search of
  issue #188, and the loop of the stretch reflex is declared outside the validity of the model (section 25.7).

**The rows of the matrix with version 2.** The scenarios of the table are those of the rows, with version 2 in place of the values they had
and the command found again for each level, in % of the maximal contraction of version 2. They are not public scenarios: the
published ones do not change. Seeds 1 to 5 (1 to 3 for the posterior root, the trains and the F waves),
step 0.05 ms, engine of commit `14f6e25d`.

| measure | version 2 | people: median (quartiles) | before | with version 2 |
|---|---|---|---|---|
| threshold of the H reflex over that of the M wave, 50 to 2000 µs | 0.69–0.72 down to 0.37–0.38 | 0.80 down to 0.39 | reproduces | reproduces: inside the quartiles at the 40 widths and seeds |
| chronaxies of the M wave and of the H reflex (µs) | 512–520 and 1020–1028 | 575 (471–635) and 1116 (815–1274) | reproduces | reproduces |
| Hmax/Mmax, 50 to 2000 µs | 0.48 to 0.58 | 0.47 to 0.54 at the eight widths | reproduces | reproduces: inside the quartiles at the 40 |
| M wave at Hmax (% of Mmax) | 0.4 to 23 | 7 to 22 | inside at 13 of 24 | inside the quartiles at 22 of 40 |
| fall of the H reflex at 0.1, 0.2, 0.3125 and 0.5 Hz (%) | 1, 5, 14, 27 | 0, 2, 8, 24 (the curve of section 14.1) | reproduces to 0.3125 Hz | within 7 points |
| the same at 1, 2 and 5 Hz | 48 (47–49), 66 (60–70), 82 (80–83) | 57, 68, 70 | does not reproduce: 21, 28 and 32 | **reproduces at 2 Hz**; 9 points short at 1 Hz, 11 over at 5 Hz |
| the same at 1 Hz, pulses 6 to 10, with a first reflex of 19 and 50% of Mmax | 49 (43–55) and 32 (27–36) | 75 and 56 | does not reproduce: 18 and 12 | does not reproduce, closer |
| F wave of the SOL: persistence and amplitude (µV) | 0.83 to 0.85; 170 to 174 | 0.86 and 0.83; 370 ± 169 and 350 ± 120 | reproduces; does not reproduce | the same |
| the same, TA, on the EMG minus that of the stimulus without the discharge | 0.33; 98 to 102 | 0.32 and 0.33; 143 ± 98 and 165 ± 60 | reproduces | reproduces: the longer MUAP does not change it |
| maximal M wave of the soleus (mV) | 11.8 to 16.0 | quartiles 7.6 to 16.9 | reproduces | reproduces |
| maximal M wave of the TA, from the baseline to its negative peak (mV), and over that of the soleus | 5.0 to 5.5; 0.43 to 0.59 | 4.8 ± 0.3 (mean ± SE); 0.43 | reproduces in seed 1 | the same: the longer MUAP moves it by 1%, and seeds 2 and 3, not in the row, were at 0.51 and 0.58 before it |
| posterior root reflex: maximum over Mmax | 0.52 to 0.54 | 0.64 (0.52–0.74) | reproduces, at the first quartile | the same |
| its chronaxie (µs), and threshold at 50 µs over that at 1000 | 344–345; 6.29–6.30 | 320 (279–354); 6.19 (5.48–6.76) | reproduces | reproduces |
| its recruitment, I90/I10 | 1.22 to 1.26 | 1.20 at 50 µs, 1.41 at 1000 | up to 200 µs only | the same |
| its second reflex over the first, SOL, at 25, 50, 200 and 400 ms | 0.10–0.12, 0.01, 0.73–0.77, 0.74–0.80 | 0.01 (to 0.06), 0.02 (0.01–0.13), 0.64 (0.47–0.84), 0.52 (0.35–0.73) | does not reproduce | **inside the quartiles at 50 and 200 ms**; above them at 25 and, by a little, at 400 |
| the same, TA | 0.14–0.19, 0.62–0.65, 0.76–0.91, 0.75–0.91 | 0.15 (0.07–0.17), 0.18 (0.09–0.24), 0.60 (0.44–0.81), 0.45 (0.35–0.68) | does not reproduce | does not reproduce |
| reciprocal inhibition: reflex over the test at 2, 3, 4 and 5 ms | 0.82 (0.80–0.88), 0.88, 0.92, 0.94 | 0.85, 0.85, 0.88, 0.89 | does not reproduce | **reproduces** |
| recurrent and Ib inhibition | 0 to 4 units fire again; 1.00 of the test | 6 to 87% of the first; 0.89 of the test | does not reproduce | does not reproduce |
| median frequency of the EMG of the TA at 5, 10 and 20% MVC (Hz) | 106 (99–114), 112 (105–119), 116 (110–119) | 96.5 ± 15.2, 97.6 ± 18.0, 99.8 ± 19.6 | does not reproduce | **reproduces**, within one SD |
| maximal torque of the TA at −15° (N·m) | 24.4 (24.1–24.8) | 17.4 to 29.9 | reproduces | reproduces |
| ΔF of the TA at 20% MVC (spikes/s) | 3.01 (3.00–3.10) | 4.23 (3.36–4.98) | does not reproduce | does not reproduce: below the first quartile, from −0.03 without the persistent current |
| coherence of the TA at 20% MVC, groups of 12 units, 1–5 and 15–30 Hz | 0.46 (0.42–0.49) and 0.22 (0.20–0.24) | 0.62 (0.44–0.69) and 0.32 (0.13–0.38) | reproduces | reproduces, inside the quartiles, lower than before (0.56 and 0.34) |
| maximal torque of the triceps surae at 0° and 20° (N·m) | 109.9 (109.6–110.2) and 93.2 (93.0–93.5) | 89 to 114 and 120 to 154, estimated | reproduces; does not reproduce | the same |
| force of the soleus in that contraction (N) | 1685 (1682–1691) | 1783 ± 118 | reproduces | reproduces |
| rate of the S units of the SOL in it (spikes/s) | 18.2 | 19.9 ± 7.3 | reproduces | reproduces |
| rate of the units of the TA in its maximal contraction (spikes/s): S, FR, FF | 35.9, 30.0, 35.2 | 28.1 ± 5.8; at most 33.2 ± 14.7 in a ramp | reproduces | the same |
| rate at recruitment at 10, 30 and 50% MVC, SOL (spikes/s) | 6.0, 6.5, 6.7 | 6.0 (5.1–6.0), 7.2 (6.7–7.9), 8.3 (5.0–8.6)* | reproduces, but at 10% | inside at 10% (level with the fastest person) and 50%; **0.2 below every person at 30%** |
| the same, GM | 6.0, 6.5, 6.8 | 6.0 (5.7–7.5), 7.7 (6.4–9.0), 9.3 (7.0–10.0)* | reproduces | inside at 10 and 30%; **0.2 below every person at 50%** |
| plateau rate, SOL (spikes/s) | 7.4, 8.0, 8.7 | 6.9 (5.6–8.6), 7.6 (7.2–9.6), 9.9 (7.9–10.0)* | above every person | **reproduces at the three levels** |
| slope of the rate against the force, SOL (Hz per % MVC) | 0.47, 0.25, 0.19 | 0.46 (0.13–0.68), 0.28 (0.19–0.38), 0.21 (0.15–0.45)* | above every person at 10 and 30% | **reproduces at the three levels** |
| the same, GM | 0.44, 0.23, 0.19 | 0.59 (0.45–0.88), 0.35 (0.26–0.45), 0.33 (0.22–0.34)* | reproduces | **0.01 to 0.03 below every person at the three levels** |
| SD of the force at 10 and 30% MVC (% MVC), constant command | 0.03 and 0.09 | 0.15 (0.14–0.17) and 0.37 (0.30–0.42) | does not reproduce | does not reproduce |
| median frequency of the EMG at 5, 10 and 20% MVC, SOL (Hz) | 135, 131, 129 | 121.4 ± 18.6, 120.3 ± 21.2, 130.3 ± 23.0 | reproduces | reproduces, within one SD |
| the same, LG | 139, 145, 149 | 133.5 ± 23.0, 136.1 ± 25.9, 141.1 ± 35.5 | reproduces | reproduces |
| the same, MG | 157, 154, 150 | 122.9 ± 20.9, 124.9 ± 20.4, 135.7 ± 28.0 | reproduces at 20% only | the same |
| coherence from 1 to 5 Hz at 30% MVC, command of A28: within SOL, GM and GL | 0.26, 0.35, 0.24 | 0.31 (0.08–0.41), 0.60 (0.24–0.80), 0.29 (0.15–0.55)* | reproduces | reproduces, lower than before (0.37, 0.55, 0.36) |
| the same, between SOL–GM, SOL–GL and GM–GL | 0.120, 0.117, 0.124 | 0.18, 0.15, 0.20; the lowest 0.104, 0.115, 0.138* | reproduces | inside in the two pairs of the SOL; **GM–GL below every person** |
| SD of the force, the same runs (% MVC) | 0.22 | 0.37 (0.21–1.00)* | reproduces, above the third quartile (0.54) | reproduces, below the first |
| the command of A42: coherence within SOL, GM and GL, and between GM and GL | 0.15, 0.25, 0.15; 0.125 | as above | the ten measures reproduce | **the GL at the lowest person, GM–GL below every person** |
| the same runs: variation of the intervals, SD of the force (% MVC), rate of the SOL (spikes/s) | 0.115–0.118, 0.48, 9.8 | 0.11 to 0.17, 0.37 (0.21–1.00)*, 7.8 (to 10.3) | the rate above every person | **reproduces, the rate too** |


In the lines with *, the numbers in parentheses are the lowest and the highest person, not the quartiles.

**What is lost, and the value that causes it.** Every line that leaves people is of the triceps surae, and by little: the rate at
recruitment of the SOL at 30% MVC and of the GM at 50%, the slope of the GM at the three levels, and the coherence between the
GM and the GL with the commands of A28 and A42. The cause is the persistent calcium current, `gammaCa` 0.30. The same runs without it (seed 1,
the maximal contraction and the commands found again) give:

| measure, seed 1 | version 2 | version 2 with `gammaCa` 0 | people: lowest to highest |
|---|---:|---:|---|
| rate at recruitment of the GM at 50% (spikes/s) | 6.8 | 9.0 | 7.0–10.0 |
| slope of the GM at 30 and 50% (Hz per % MVC) | 0.22, 0.19 | 0.39, 0.27 | 0.26–0.45, 0.22–0.34 |
| coherence between GM and GL, commands of A28 and A42 | 0.17, 0.15 | 0.22, 0.21 | from 0.138 |
| rate at recruitment of the SOL at 30% (spikes/s) | 6.5 | 8.2 | 6.7–7.9 |
| the same at 50% | 6.7 | 8.8 | 5.0–8.6 |
| plateau rate of the SOL at 30 and 50% (spikes/s) | 8.1, 9.0 | 10.8, 11.2 | 7.2–9.6, 7.9–10.0 |
| slope of the SOL at 30% (Hz per % MVC) | 0.23 | 0.39 | 0.19–0.38 |
| rate of the SOL with the command of A42 (spikes/s) | 9.8 | 11.4 | to 10.3 |

- **The current stays at 0.30, by the rule above.** At 30 and 50% MVC it takes out the first three lines of the table, and
  brings in the last four. The rate at recruitment of the SOL at 30% is outside with it, below people, and without it, above them.
- **Why the coherence falls.** The current gives part of the excitation that the tract gave, so the same torque asks for two thirds of the
  command of A28, and its slow input, a fraction of the rate, falls with it. The depth of that input was chosen for the pool without
  the current (sections 38 and 41). It belongs to the task and not to the profile, and it was not chosen again.
- The coherence of the TA is that of all the units that fire. The rule of section 26.2 for the units to keep adds 0.03 to each band in A29
  as published (seed 1). Without the current the band from 15 to 30 Hz is 0.32 in seed 1, against 0.20 with it.
- In seed 1 the coherence between the GM and the GL is inside the range of people; the medians of the five seeds, in the table above, are below it.
- **Half the step.** At 0.025 ms (seed 1) no line of the trapezoids and of the coherence changes side: the rates move by at most 0.04 spikes/s, the
  slopes by 0.01 and the coherences by 0.03. The ΔF of the TA is 3.08 spikes/s at the two steps.

### 37.10 Version 3: more axons, each one slower (issue #230)

Version 3 is version 2 with more axons in the two descending tracts, and nothing else. It is the file `ankle-3.profile.json`, `"profile": "ankle-3"`
in a diff, and was `"ankle"` until version 5 (section 37.15). Version 2 is as it was, value for value, in `ankle-2.profile.json`, `"profile": "ankle-2"`, and is the one to repeat a result of section 37.9.
No public scenario uses version 2 or 3.

| tract | axons, version 2 | version 3 | connectivity | axons on each motoneuron | rate that fires the whole pool, version 2 | version 3 |
|---|---:|---:|---:|---|---:|---:|
| `CM_ext`, triceps surae | 400 | 1200 | 30% | 120, now 360 | 300 spikes/s | 100 |
| `CM_flex`, tibialis anterior | 400 | 1800 | 20% | 80, now 360 | 450 spikes/s | 100 |

**Why.** The limit of a descending axon is 100 spikes/s in a contraction that is held (section 26.4), and version 2 reached its maximal force at 3 and 4.5 times that.
The impulses that reach a motoneuron at the maximum are the same in the two versions, 36,000 per second (120 × 300, 80 × 450, 360 × 100): version 3 spreads the same
command over more axons.

**The 360 is an effective number, and not an anatomical count.** It was chosen for the model to reach its maximal force under the limit, in steps of half the number that
version 2 has: with 300 on each motoneuron of the triceps surae and 320 on each of the tibialis anterior, the pool is not whole at 100 spikes/s in the five seeds.

- **The axons represent the whole descending command:** cortex, brain stem and interneurons. The estimates of the axons that come straight from the cortex are 6 to 140
  on a motoneuron, or 10 to 50 (section 26.4). The model does not tell the pathways apart, and gives them all the same rate, statistics and synapse.
- **Less so the triceps surae.** The fast facilitation from the cortex is strong in every unit of the tibialis anterior of people, and rare and weak in the soleus and the medial gastrocnemius
  (Brouwer and Ashby, 1992, summary; 34 people). There the 360 cannot be read as axons of the cortex.
- **The size is not absurd.** A motoneuron of the cat has 50 to 140 thousand synaptic boutons (Örnung et al., 1998, summary). No source gives the number of descending axons and
  interneurons behind them.
- **The 1800 against the 1200 is no finding about the two muscles.** It comes from the connectivity of the original, 20 and 30%, and gives 360 to both. The connectivity itself is a known limit: an axon reaches 30 or 20% of
  the motoneurons, against 2 of 18 in the only neuron of the monkey tested this way (section 26.4).
- **100 spikes/s is still a high rate.** It is that of the fastest neurons, and the means of the populations recorded are 31 to 62. At 50 spikes/s neither pool of version 3 is whole; it takes 720 and
  640 axons on each motoneuron.

**How it was measured.** Versions 2 and 3 in the same scenarios, seeds 1 to 5 and engine, that of release 4.12.0, at 0.05 ms, with the command found again for each level. The numbers are medians of the five seeds. What
counts as a change, and what would stop version 3, was written before the runs. The measures reserved for the gate (section 42.2) were not calculated.

| measure | version 2 | version 3 | people |
|---|---:|---:|---|
| maximal torque of the triceps surae at 0° and 20° (N·m) | 109.9, 93.2 | 111.1, 94.2 | 89 to 114 and 120 to 154, estimated |
| maximal torque of the TA at −15° and 0° (N·m) | 24.4, 26.5 | 25.0, 27.1 | 17.4 to 29.9 at −15° |
| rate of the tract, triceps surae at 10 and 30% of the maximum (spikes/s) | 61, 98 | 20, 32 | 18 at rest in the monkey, 31 to 62 with force |
| the same, TA at 5, 10 and 20% | 71, 92, 127 | 16, 20, 27 | as above |
| rate of the S units of the SOL at 10 and 30% (spikes/s) | 7.7, 10.3 | 7.5, 10.3 | |
| rate of the S units of the TA at 5, 10 and 20% (spikes/s) | 10.1, 12.0, 14.8 | 10.1, 11.3, 14.1 | |
| variation of the intervals of the TA at 10 and 20% | 0.058, 0.047 | 0.077, 0.063 | no line; the triceps surae has 0.11 to 0.17 at 30% |
| SD of the force of the triceps surae at 10 and 30%, constant command (% MVC) | 0.03, 0.09 | 0.04, 0.11 | 0.15 (0.14–0.17), 0.37 (0.30–0.42) |
| the same at 30%, commands of A28 and A42 | 0.22, 0.48 | 0.22, 0.48 | 0.37 (0.21–1.00)* |
| coherence from 1 to 5 Hz at 30%, command of A28: within SOL, GM and GL | 0.26, 0.35, 0.24 | 0.21, 0.30, 0.19 | 0.31 (0.08–0.41), 0.60 (0.24–0.80), 0.29 (0.15–0.55)* |
| the same, between SOL–GM, SOL–GL and GM–GL | 0.120, 0.117, 0.124 | 0.115, 0.110, 0.115 | the lowest person 0.104, 0.115, 0.138* |
| the command of A42: coherence within SOL, GM and GL, and between GM and GL | 0.15, 0.25, 0.15; 0.125 | 0.15, 0.25, 0.16; 0.123 | as above |
| coherence of the TA at 20%, command of A29, 1–5 and 15–30 Hz | 0.46, 0.22 | 0.39, 0.20; with the slow part chosen again, 0.47 | 0.62 (0.44–0.69), 0.32 (0.13–0.38) |
| ΔF of the TA at 20% (spikes/s) | 3.01 | 2.73 | 4.23 (3.36–4.98) |
| rate at recruitment at 10, 30 and 50%, SOL (spikes/s) | 6.0, 6.5, 6.7 | 5.8, 6.3, 6.6 | 5.1–6.0, 6.7–7.9, 5.0–8.6* |
| the same, GM | 6.0, 6.52, 6.7 | 5.9, 6.37, 6.7 | 5.7–7.5, 6.4–9.0, 7.0–10.0* |
| plateau rate of the SOL at 10, 30 and 50% (spikes/s) | 7.3, 8.0, 8.7 | 7.1, 7.9, 8.7 | 5.6–8.6, 7.2–9.6, 7.9–10.0* |
| slope of the rate against the force at 10, 30 and 50%, SOL (Hz per % MVC) | 0.47, 0.25, 0.19 | 0.39, 0.25, 0.20 | 0.13–0.68, 0.19–0.38, 0.15–0.45* |
| median frequency of the EMG of the TA at 5, 10 and 20% (Hz) | 106.0, 112.5, 115.9 | 111.8, 112.5, 109.2 | 96.5 ± 15.2, 97.6 ± 18.0, 99.8 ± 19.6 |
| reflex gain G (N·m·s/rad) and stiffness K (N·m/rad) of the stretch reflex, 4.9 N·m above rest, seeds 1 to 3 | −1.7, 20.1 | −1.5, 21.7 | 7.5 (4.9–17.1), 85.3 (66.2–96.4) |

In the lines with *, the numbers in parentheses are the lowest and the highest person, not the quartiles.

**What is lost.** The rule written before the runs lets no line of version 2 leave people, and two leave. So version 3 did **not** pass by the rule: the maintainer accepted it on 2026-12-27, knowing the two lines, and the
rule was not changed.

- **The rate at recruitment of the GM at 30% MVC**, from 6.52 to 6.37 spikes/s, with the lowest person at 6.4. It falls in each of the five seeds, by 0.05 to 0.21: small and real.
- **The median frequency of the EMG of the TA at 5% MVC**, 111.84 Hz against a limit of 111.7 (one SD), with seeds 1 to 5, those of the rule. *Beside it,* and decided after seeing it: with seeds 6 to 10 too, the versions give 107.7 and 109.6, with a paired difference of
  +0.07 ± 2.07 (mean ± SE). The ten seeds show no effect of the axons on it, and do not change the result of the five.

**What moves without being lost:**

- **The rate at recruitment falls in the six lines of the trapezoids**, SOL and GM at 10, 30 and 50%, by 0.01 to 0.14 spikes/s in the median of the paired differences. It is small, and always the same way. People are higher in five of the six.
- The coherence between the SOL and the GL with the command of A28 goes from 0.117 to 0.110, below the lowest person (0.115), and by less than the 0.06 that counts. The ΔF of the TA falls from 3.01 to 2.73 spikes/s, farther from people, by less than the 0.40 that counts.

**The slow part of the common command, chosen again in one scenario.** With version 3 the coherence of the TA from 1 to 5 Hz falls out of the quartiles of people, from 0.46 to 0.39, in the median of the five seeds. The slow part of the
command of A29 (below 10 Hz) went from 2 to 2.5% of the rate, the first of the depths tried that gave back the value of version 2 in seed 1. Seeds 2 to 5, which chose nothing, give 0.49, 0.48, 0.46 and
0.42. So this coherence is **fitted, and not a prediction**. The depth belongs to the task and not to the profile: a study with another
command has to choose its own. The part from 15 to 30 Hz stays as it was.

**What the lower rate does not solve.** A regular tract still gives a force that is too steady. At 10% MVC, with the tract at 20 spikes/s, the SD of the force is 0.04% with the gamma process of the scenario (order 7) and 0.17% with
order 1. The regularity of the axons weighs as much as before (0.03 and 0.15% in version 2).

**The stretch reflex stays as far from people as it was.** G moves by 0.2 and K by 1.7, where 3.0 and 7.6 count as a change (section 37.9). The tract is at 45 spikes/s in version 2 and 14.7 in
version 3, for the same torque.

**What does not change.** Five scenarios of the nerve and of the reflexes, with no tract on (`h-reflex-m-wave`, `h-reflex-depression`, `posterior-root-reflexes`, `clonus` and `legacy-h-reflex-conditioned`), give the same output, bit
for bit, with the two versions. The rows of section 37.9 measured at rest hold for version 3 as they are.

Sources: Brouwer and Ashby, Exp Brain Res 89:649; Örnung et al., Exp Brain Res 118:517.

### 37.11 The rule of version 4, written before the runs (issue #237)

Written on 2026-12-27, before issue #210 chooses a value and before any run of release 4.14.0. The maintainer accepted it on 2026-12-27, as written here, and it holds from that day.

Version 4 is the profile that the gate freezes (section 42.5). It is version 3 with what the issues of release 4.14.0 decide (#210, #217, #212 and #213), on the engine with the correction of issue #240, and then one search. This rule says which values may move,
what they move for, what may not be lost, and when the search stops. `ankle.profile.json` changes only at the end, in issue #237.

*Added on 2026-12-29:* the search ended with no version 4, and the gate freezes version 3 (sections 37.12 and 42.5). The rule stays below as it was written.

**What had been seen when this was written.** Versions 2 and 3, as in sections 37.9 and 37.10, and the numbers in the texts of issues #210, #212, #213 and #217, which are of engines before that of release 4.12.0 and of versions 1 and 2 of the profile. No run of
release 4.14.0. No measure reserved for the gate (section 42.2) was calculated, and none has a part in this rule.

**The words.**

- *The base* is version 3 with the values that the four issues decided, before the search.
- *A set* is the base with one or more values of the list moved.
- *A line* is a row of the tables of sections 37.9 and 37.10 at one level: one measure, against the same people, by the same calculation. It is *inside* when the median of the seeds is in the range of people of its row, limits included.
- *The distance outside* of a line is 0 when it is inside, and otherwise how far it is from the nearest limit, in widths of that range.

**1. The values that may move: a closed list**

| value | in version 3 | range | where the range comes from | who moves it |
|---|---|---|---|---|
| `GMAX` of `gKQ` of the triceps surae, one factor for the S, FR and FF rows | 6 times configuration 24 | 4 to 8 times | the two factors run in the pool (section 15.3) and the ends of section 37.9. The ceiling of section 15.3 holds: at the maximal contraction the S units of the soleus stay in the 19.9 ± 7.3 spikes/s of people | #210, then the search |
| `ALPHA` of `gKQ` of the triceps surae | that of configuration 24 | none yet | **no source in these notes.** It moves only if #210 writes here, before its runs in the pool, a range and its source, read in full: the afterhyperpolarization of a motoneuron after one spike and in a train. With another `ALPHA`, the range of `GMAX` is the one that gives, in the S unit of the middle of the pool alone, the steady rates that 4 and 8 times give today at 1.2, 2 and 3 times the rheobase | #210 |
| `gammaCa` | 0.30 | 0.20 to 0.45 | the range of section 37.9. At the 0.60 of its article the unit is bistable, and the rates at recruitment of the tibialis anterior leave people (section 17.2). It is one value for the four muscles: one for each nucleus would be a new option of the engine | the search |
| Ia synapses on the motoneurons of the triceps surae, `GMAX` | 330 nS | 300 to 360 nS | the range of section 37.9: at its ends Hmax/Mmax is 0.41 and 0.64, against 0.47 to 0.54 in people | #212 |
| depression of the Ia synapses, `TAU` and `VARIATION` | 2500 ms, 7.5% | 700 to 5000 ms, 5.5 to 50% | the two have no source of their own: they are fitted to the H reflex of people in trains and in pairs of pulses. The range holds the pairs of values worked out in issue #213 from those people, and the lower end of section 37.9 | #213 |
| amplitude of the MUAP of the triceps surae, `AMP_EMG1` and `AMP_EMG2` | those of ReMoto_AIDP | one of the three sets of issue #217, or another whose smallest unit has a source | issue #217: Cisi and Kohn (2008), the original database and ReMoto_AIDP | #217 |

**Three values are fitted again, and only when their own line moves.** Each was fitted to one line, so it follows the profile around it (the rule of issue #170, section 37.3). They are not moved for a target.

| value | in version 3 | its line | it is fitted again when | range |
|---|---|---|---|---|
| `recurrentDischarge` of the soleus and of the tibialis anterior | 0.009 and 0.002 | the persistence of the F wave from 20 µV: 0.86 and 0.83 in the soleus, 0.32 and 0.33 in the tibialis anterior (Fisher, 1978) | the persistence of the base is 0.10 or more from those of people | 0.0077 to 0.023, and 0 to 0.0085 (section 37.9) |
| maximal forces of the soleus and of the two gastrocnemii, by one factor | 38 N/cm² | the maximal torque of the triceps surae at 0°, 89 to 114 N·m | that torque leaves 89 to 114 N·m | up to 47 N/cm², the most that the samples of section 46.5 ask for. Below 38 these notes have no source: a set that needs it goes to the maintainer |
| axons of each tract | 1200 and 1800, which are 360 on each motoneuron | each pool fires whole at 100 spikes/s (point 4) | a pool is not whole at 100 spikes/s in the five seeds | up, in the steps of section 37.10 (200 axons, which are 60 and 40 on each motoneuron), to the smallest number that is whole. At most twice those of version 3; beyond that, to the maintainer |

- **Everything else stays as in version 3:** the curves and the durations of the MUAP, the thickness of the tissue, the conduction velocities, the thresholds of the Ia afferents and the `tauSensory` of the nerve, the weight of the tract by size, the connectivity of the tracts, the chain fibre of the
  spindle, the rule of the persistent calcium current, the `gKQ` and the forces of the tibialis anterior, and the synapses of the Ia inhibitory interneurons.
- **An addition to the list** is a dated note in this section, written before the run that chooses the value, with its range, its source and the reason, and accepted by the maintainer. One of the four issues can ask for one, for its own question: the background of a pool at rest of issue #212 would be one,
  and the range of the Ia synapse is then written again in the same note. The search cannot: no value is added to bring a target in after a set was seen to miss it.
- **The commands are not values of the profile.** For each set the maximal contraction is measured again (section 46.1), and the command of each level is found again by the torque.
- **Each of the four issues chooses by its own measure,** with seeds 1 to 5, and its measure is then *fitted*. When it chooses, it writes in the notes the range of its value in which its own measure stays where it left it: the search stays inside that range. It also measures the lines that its value
  reaches, and point 3 holds for it.

**2. The targets, and their order**

They are thirteen lines, with the people and the calculation of sections 37.9 and 37.10. The six that are outside in the triceps surae are all below people.

| target | lines | people | version 3 |
|---|---|---|---|
| 1 | rate at recruitment of the GM at 30% MVC (spikes/s) | 6.4–9.0* | 6.37: the line that version 3 lost |
| 2 | rate at recruitment of the SOL at 10, 30 and 50% MVC, and of the GM at 10 and 50% | 5.1–6.0, 6.7–7.9, 5.0–8.6; 5.7–7.5, 7.0–10.0* | 5.8, 6.3, 6.6; 5.9, 6.7: the SOL at 30% and the GM at 50% are outside |
| 2 | slope of the rate against the force at 10, 30 and 50% MVC, SOL and GM (Hz per % MVC) | 0.13–0.68, 0.19–0.38, 0.15–0.45; 0.45–0.88, 0.26–0.45, 0.22–0.34* | 0.39, 0.25, 0.20, inside; 0.39, 0.24, 0.20: the three of the GM are outside |
| 3 | ΔF of the TA at 20% MVC (spikes/s) | 4.23 (3.36–4.98), quartiles | 2.73 |

In the lines with *, the range is from the lowest to the highest person.

**Between two sets, the one ahead is:**

1. the one with target 1 inside;
2. then the one with more of the twelve lines of targets 1 and 2 inside;
3. then the one with the smaller sum of the distances outside of those twelve;
4. then the one with the ΔF of the TA inside its quartiles or nearer to them, if the two differ by 0.40 spikes/s or more;
5. then the one that moves fewer values, and then the one nearer to the base.

- **Why this order.** First what version 2 had and version 3 lost. Then the lines that are outside by little: 0.03 to 0.4 spikes/s, and 0.02 to 0.06 Hz per % MVC. The ΔF comes last because it is the farthest, and the values of the list probably do not reach it: from 0.30 to 0.60 of `gammaCa` it rose by
  0.3 to 0.5 spikes/s, and the rates at recruitment of the tibialis anterior left people (section 17.2).
- **A conflict known beforehand.** The rates of the triceps surae are low because of `gammaCa`: without it the rate at recruitment is 8.2 to 9.0 spikes/s where it is 6.5 to 6.8 (section 37.9). The ΔF asks for more of it, and the engine has one `gammaCa` for the four muscles. The order decides, and the guard of
  point 3 does not let one target pay for another.
- **What is not a target.** The median frequency of the EMG of the tibialis anterior is measured again with ten seeds, and no value moves for it: nothing in version 3 points to a value to correct. The coherences, the steadiness of the force and the stretch reflex are measured, and are not targets.

**3. What may not be lost**

- **No line that is inside with version 3 leaves people.** Version 3 is measured again for this, on the engine of the search, so that a change of the engine is not taken for a change of the profile.
- **The guard.** A set is out if the ΔF of the tibialis anterior falls by 0.40 spikes/s or more from that of version 3, or if one of the twelve lines that is outside moves away from people by a quarter of the width of its range or more.
- **The other lines that are outside.** If one moves away from people by the step that counts, the table says so, and it counts against the set in a tie. The steps are those of sections 37.9 and 37.10: 1.0 spike/s in a mean rate, 0.06 in a coherence, 0.015 in the variation of the intervals, 0.0075 and 0.03%
  MVC in the SD of the force at 10 and 30% MVC, 0.10 in the persistence of an F wave, 0.05 in Hmax/Mmax, 10 points in the fall of the H reflex, 2.3 mV in the M wave of the soleus, 3.0 N·m·s/rad in G and 7.6 N·m/rad in K. A line with a range and no step has a quarter of the width of its range.
- **If a line is lost, there is no version 4 by this rule alone.** The result goes to the maintainer with the line, its size in the two groups of seeds and the value that causes it. The maintainer accepts that set knowing it, with the date in the notes, or version 4 is the next set in the order that loses
  nothing. The rule is not changed after the runs. An issue of release 4.14.0 whose value loses a line stops and asks, before the next issue builds on it.
- **Which lines are measured.** For every set that reaches the five seeds, the thirteen targets and the lines that the moved value reaches by the table of section 37.9. For the set chosen, all the lines of sections 37.9 and 37.10. A line lost there goes to the maintainer in the same way.

**4. The maximal force under the limit of the axons**

- For every set that reaches the five seeds, the two pools fire whole, by the rule of section 46.1, with a constant command of 100 spikes/s or less in each axon (section 26.4), in each of seeds 1 to 5. The set chosen does it in seeds 6 to 10 as well.
- The notes say what each pool does at 50 spikes/s. It is not a condition.
- If the base or a set is not whole, the axons go up as the list says, and that set is measured with the new number.
- The rates of the units at the maximal force are lines of section 37.9, read beside those of people as point 4 of section 26.4 asks. They cannot be lost.

**5. The effective axons stay in one tract**

Version 4 keeps the 360 axons on each motoneuron in `CM_ext` and `CM_flex`. They are not split between the direct tract and an indirect one (`ExcINs_ext`, `ExcINs_flex`).

- **A split would add values with no source.** The two tracts give the same input only if the indirect one has the same synapse onto the motoneurons, the same rate and the same command in time. Then no output changes. With other values, each one would be new, and no source of section 26.4 gives the number of
  indirect axons on a motoneuron or their rate in a contraction that is held. The limit of 100 spikes/s was measured in neurons of the cortex.
- **It would also change what the tract does and who reads it.** In the complete model `ExcINs_ext` drives the Ia inhibitory interneurons too. Every task would be written in two tracts, and the code of the gate and the search of the maximal force in pyremoto expect one tract for each group of muscles.
- **What is done in its place.** The number stays an effective one, and the label of the tract says so (issue #239).
- **When the split comes back:** if a source gives, for the indirect part, the number of axons on a motoneuron and their rate in a contraction that is held. It would be an addition to the list, with its dated note, and not a part of the search.

**6. The seeds**

- **Seeds 1 to 5 choose.** Each measure is the median of the five, as in section 37.9.
- **Seeds 6 to 10 check, once,** after the set is chosen. They run the set chosen and version 3 in the thirteen targets, in every line that changed side with seeds 1 to 5, and in the median frequency of the EMG of the tibialis anterior at 5, 10 and 20% MVC. Nothing is chosen again after them.
- **A line changed side only if it did so in the two groups.** If it did in one group only, it is *at the edge*: the table and the validity matrix say so, with the two medians, and the line is neither won nor lost.
- **Half the step.** The set chosen runs at 0.025 ms with seeds 1 to 5 and the same commands, in the thirteen targets and in the lines that changed side. A line that changes side there is at the edge too.

**7. The search, and when it stops**

1. **The base** is measured in every line, with seeds 1 to 5. If the thirteen targets are inside, version 4 is the base and there is no search.
2. **Stage 1, one value at a time.** `gammaCa` at 0.20, 0.25, 0.35, 0.40 and 0.45. The factor of `GMAX` of `gKQ` at 2/3, 5/6, 7/6 and 4/3 of that of the base, which are 4, 5, 7 and 8 times configuration 24 if issue #210 leaves the 6, and only inside its range. They are nine sets.
3. **Stage 2, the two together,** on the same grids: twenty sets more. It runs only if no set of stage 1, with five seeds, loses nothing and has the twelve lines of targets 1 and 2 inside.
4. **Stage 3, the gastrocnemii with a factor of their own,** exists only if, before the base is measured, a dated note in this section names a source, read in full, by which the afterhyperpolarization of the motoneurons of the gastrocnemii differs from that of the soleus, and says in which direction. The
   factor of the MG and LG then moves alone, on the grid of stage 1 and only in that direction, from the set that is ahead after stage 2. It runs only if stage 2 leaves one of the twelve lines outside.
5. **The screen.** Each set runs first with seed 1. It goes on to the five seeds if, in seed 1, it has target 1 inside, or more of the twelve lines inside than the base has in seed 1.
6. **The choice.** Among the sets with five seeds that lose nothing, pass the guard and pass point 4, the one ahead by the order of point 2. It is version 4 if it is ahead of the base by one of the first four steps of that order. Otherwise version 4 is the base.
7. **It stops there.** The grids run once. No finer grid, no other value and no other stage come after a result. If no set serves, version 4 is the base, and the notes say what stays outside and why.

**8. The slow part of the common command belongs to the task**

It is not a value of the profile (section 37.10), and it is not on the list. If a coherence that is inside with version 3 leaves people in the set chosen and moves by 0.06 or more, the depth of the slow part of that scenario is chosen again as in section 37.10: at 1.25, 1.5, 1.75 and 2 times its own, the first
that brings the line back in seed 1, checked with seeds 2 to 5. The line is then fitted, and is not counted as lost. If no depth serves, it is lost.

**9. What each number is, afterwards**

The table of version 4 says, for each line, whether it was fitted or came out by itself. The thirteen targets are fitted, reached or not, and so are the measures by which the four issues chose and a coherence whose slow part was chosen again. A fitted line is no longer evidence for the model, and the validity matrix
says so.

**10. What stays out**

- **The sources reserved for the gate** (section 42.2, and the reserves of section 42.5). None is compared and none chooses a value. As in issue #230, these are not calculated in the runs of this rule: in the soleus, the ΔF, and the variation of the rate and of the intervals at 10% MVC; in the medial gastrocnemius,
  the plateau rate; in the tibialis anterior, the peak rate and the recruitment threshold in the triangle to 20% MVC, and the variation of the torque at 30% MVC; and the measures of the nerve and of the reflexes of the list.
- **The stretch reflex,** whose gain and stiffness no value of the profile mends (section 37.9), and the steadiness of the force with a constant command, which depends on the regularity of the axons (section 37.10).
- **New mechanisms and changes of the equations,** and the published scenarios, which keep their values.

**The choices of this rule that have no source.** They are recommendations, for the maintainer to accept or to change before the rule holds:

- the order of the targets, with the ΔF last, and the guard of 0.40 spikes/s;
- `ALPHA` of `gKQ` moves only with a source for its range, which issue #210 has to bring;
- the gastrocnemii get a factor of their own only with a source, and only as the last stage;
- one tract for the effective axons;
- seeds 6 to 10 as the check, and *at the edge* for a line that changes side in one group only;
- the grids of the search, and that they run once.

### 37.12 The search for version 4, and why the profile stays in version 3 (issue #237)

The search of section 37.11 ran, and no set of it took the place of version 3. `ankle.profile.json` stayed version 3, value for value, until version 5 (section 37.15); `"profile": "ankle-3"` gives it.

**How the search ran.** By the rule of section 37.11, in the stages that it names, on the engine `hfv1` (that of `master` on 2026-12-27) and at 0.05 ms. The measures reserved for the gate (section 42.2) were not calculated.

- **The base** is version 3: the issues #210, #212, #213 and #217 moved no value. It has 6 of the twelve lines of targets 1 and 2 inside.
- **Stage 1,** nine sets, and **stage 2,** twenty, since no set of stage 1 lost nothing and had the twelve lines inside. The screen stopped ten: `gammaCa` 0.20 and 0.25 with 5, 6, 7 and 8 times, and 0.30 with 7 and 8.
- **Stage 3 does not exist.** It asked for a source, read in full before the base was measured, by which the afterhyperpolarization of the motoneurons of the gastrocnemii differs from that of the soleus. Two searches in PubMed on
  2026-12-28 (afterhyperpolarization, motoneurons, soleus and gastrocnemius, 73 results, the first 30 looked at; the same with human motor units, 3 results) gave two candidates in the cat, Eccles, Eccles and Lundberg (1958) and
  Foehring, Sypert and Munson (1987). Neither was read in full, so neither is used.

The sets with five seeds, in the order of the rule. The rates are at recruitment, in spikes/s; the sum is that of the distances outside of the twelve lines; the torque is that of the triceps surae at 0°.

| `gammaCa` | times `gKQ` | of the 12, inside | sum | GM at 30% (6.4–9.0) | SOL at 10% (5.1–6.0) | ΔF of the TA (3.36–4.98) | torque (89–114 N·m) | guard |
|---:|---:|---:|---:|---:|---:|---:|---:|---|
| **0.30** | **4** | **9** | **0.45** | **6.78** | **6.33** | **2.73** | **114.3** | passes |
| 0.35 | 6 | 8 | 0.97 | 6.79 | 6.26 | 2.66 | 111.2 | passes |
| 0.35 | 5 | 8 | 1.03 | 7.00 | 6.45 | 2.66 | 112.7 | passes |
| 0.35 | 4 | 8 | 1.18 | 7.25 | 6.73 | 2.66 | 114.4 | passes |
| 0.40 | 8 | 8 | 1.26 | 6.86 | 6.25 | 2.73 | 109.0 | out |
| 0.40 | 7 | 8 | 1.30 | 7.00 | 6.39 | 2.73 | 110.1 | passes |
| 0.40 | 5 | 8 | 1.53 | 7.40 | 6.76 | 2.73 | 112.8 | passes |
| 0.40 | 6 | 8 | 1.57 | 7.17 | 6.59 | 2.73 | 111.3 | passes |
| 0.45 | 8 | 8 | 1.67 | 7.10 | 6.49 | 2.79 | 109.0 | out |
| 0.40 | 4 | 8 | 1.77 | 7.68 | 7.11 | 2.73 | 114.6 | passes |
| 0.45 | 7 | 8 | 1.78 | 7.25 | 6.69 | 2.79 | 110.2 | out |
| 0.45 | 6 | 8 | 1.99 | 7.48 | 6.87 | 2.79 | 111.4 | out |
| 0.45 | 5 | 8 | 2.08 | 7.71 | 7.10 | 2.79 | 112.9 | passes |
| 0.35 | 8 | 7 | 1.07 | 6.50 | 5.98 | 2.66 | 108.9 | passes |
| 0.45 | 4 | 7 | 2.31 | 8.05 | 7.41 | 2.79 | 114.7 | passes |
| 0.30 | 5 | 6 | 0.52 | 6.54 | 6.06 | 2.73 | 112.5 | passes |
| 0.35 | 7 | 6 | 0.91 | 6.65 | 6.10 | 2.66 | 109.9 | passes |
| 0.25 | 4 | 9 | 0.65 | 6.22 | 5.78 | 2.82 | 114.1 | passes |
| 0.20 | 4 | 8 | 1.94 | 5.58 | 5.15 | 2.88 | 114.0 | out |
| 0.30 | 6 (version 3) | 6 | 0.80 | 6.37 | 5.85 | 2.73 | 111.1 | |

**Why there is a conflict.** A larger `gammaCa` and a smaller `gKQ` raise the rates of the soleus and of the GM together, and at all levels. The soleus of people starts its units 1.2 spikes/s faster at 30% than at 10% (medians of 7.2
and 6.0), and that of the model 0.5. So a set that takes the GM at 30% up to people takes the SOL at 10% above them. Only 0.35 with 8 times holds both, with 0.02 spikes/s to spare in the SOL.

**What was found, and who decided.** The set ahead in the order, 4 times `gKQ`, has 9 of the twelve lines of targets 1 and 2 inside, against 6 in version 3, and loses three lines. The rule says that a set that loses a line goes to the maintainer, or gives its place to the next that
loses nothing. That one, `gammaCa` 0.35 with 8 times `gKQ`, lost nothing in the lines of the search, and takes six of the others out. The maintainer had accepted 4 times with the first two losses below; when the third was measured, the maintainer kept version 3 (2026-12-29). The rule was not changed.

**The set with `gammaCa` 0.30 and 4 times `gKQ` is version 4, searched and not adopted.** It differs from version 3 in one constant, the `GMAX` of the slow potassium conductance `gKQ` of the motoneurons of the soleus and of the two gastrocnemii: 68 in the S units, 150 in the FR and 32 in the FF, 4 times those of configuration 24,
where version 3 has 102, 225 and 48, 6 times. Every other value is that of version 3, `gammaCa` too. It is the profile `ankle-4` (`scenarios/calibrated/profiles/ankle-4.profile.json`), tried and not adopted; it was measured from commit `d0c37b44`, on the branch `issue-237-v4-exp1`.

The three lines that 4 times `gKQ` loses, in the two groups of seeds and at half the step:

- **The rate at recruitment of the SOL at 10% MVC:** 6.33 spikes/s with seeds 1 to 5, 6.33 with seeds 6 to 10, and 6.31 at half the step, with the highest person at 6.0. It is above in each of the ten seeds.
- **The maximal torque of the triceps surae at 0°:** 114.3 N·m in the two groups of seeds, with people up to 114.
- **The rate of the SOL at 30% MVC with the command of A42:** 10.65, 10.58 and 10.63 spikes/s, against 9.84 and 9.80 in version 3, with the fastest of 14 people at 10.3. It rises in each of the ten seeds, by 0.75 to 0.84, which is less than the 1.0 that counts.

Their cause is the same: the smaller `gKQ` lets every unit fire faster, also at the maximum.

**The lines of the search.** In each cell, the median of seeds 1 to 5, that of seeds 6 to 10 and, in the two sets, that of seeds 1 to 5 at 0.025 ms.

| line | people | version 3 | 0.30 and 4 times | 0.35 and 8 times |
|---|---|---:|---:|---:|
| lines of targets 1 and 2 inside | 12 | 6; 6 | 9; 10; 9 | 7; 7; 7 |
| sum of the distances outside | 0 | 0.80; 0.83 | 0.45; 0.40; 0.44 | 1.07; 1.08; 1.03 |
| rate at recruitment of the GM at 30% | 6.4–9.0 | 6.37; 6.35 | 6.78; 6.77; 6.80 | 6.50; 6.52; 6.53 |
| the same at 50% | 7.0–10.0 | 6.67; 6.73 | 7.07; 7.10; 7.10 | 6.81; 6.79; 6.81 |
| rate at recruitment of the SOL at 30% | 6.7–7.9 | 6.35; 6.32 | 6.79; 6.75; 6.78 | 6.49; 6.45; 6.49 |
| the same at 10% | 5.1–6.0 | 5.85; 5.90 | 6.33; 6.33; 6.31 | 5.98; 5.99; 5.95 |
| slope of the GM at 10% (Hz per % MVC) | 0.45–0.88 | 0.391; 0.419 | 0.426; 0.459; 0.438 | 0.368; 0.370; 0.376 |
| the same at 30% | 0.26–0.45 | 0.242; 0.243 | 0.256; 0.263; 0.260 | 0.210; 0.213; 0.212 |
| the same at 50% | 0.22–0.34 | 0.202; 0.192 | 0.221; 0.216; 0.211 | 0.174; 0.176; 0.176 |
| ΔF of the TA at 20% | 3.36–4.98 | 2.73; 2.77 | 2.73; 2.77; 2.73 | 2.66; 2.70; 2.74 |

What 4 times `gKQ` wins, in the two groups of seeds and at half the step, is the rate at recruitment of the GM at 30 and 50% MVC and of the SOL at 30%.

**The lines that the search did not measure,** on the engine `exp1`, that of release 4.14.0. In each cell, the median of seeds 1 to 5 and that of seeds 6 to 10; 0.35 and 8 times has only seeds 1 to 5. A † is outside people. In the lines with *, the range is from the lowest to the highest person.

| line | people | version 3 | 0.30 and 4 times | 0.35 and 8 times |
|---|---|---:|---:|---:|
| rate of the SOL at 30%, command of A42 (spikes/s) | to 10.3* | 9.84; 9.80 | 10.65†; 10.58† | 9.42 |
| variation of the intervals, the same runs: SOL | 0.11–0.17 | 0.118; 0.118 | 0.125; 0.123 | 0.106† |
| the same, GM | 0.11–0.17 | 0.115; 0.116 | 0.124; 0.125 | 0.109† |
| the same, GL | 0.11–0.17 | 0.117; 0.117 | 0.127; 0.125 | 0.106† |
| coherence from 1 to 5 Hz, the same runs: GM | 0.24–0.80* | 0.250; 0.235† | 0.271; 0.263 | 0.251 |
| the same, GL | 0.15–0.55* | 0.157; 0.165 | 0.148†; 0.176 | 0.138† |
| the same, between SOL and GL | from 0.115* | 0.1193; 0.1241 | 0.1149†; 0.1361 | 0.1053† |
| the same, between GM and GL | from 0.138* | 0.123†; 0.123† | 0.122†; 0.142 | 0.123† |
| SD of the force, command of A28 (% MVC) | from 0.21* | 0.221 | 0.218 | 0.203† |
| SD of the force at 10%, tract with a gamma process of order 1 (% MVC) | 0.14–0.17 | 0.169; 0.184† | 0.135†; 0.149 | 0.167 |

At half the step, measured with the command of A42 and with order 1, 4 times `gKQ` has the same sides as with seeds 1 to 5. So the SD of the force with order 1, the coherence of the GL and that between the SOL and the GL, inside in one group of seeds only, are *at the edge*, neither won nor lost, and so are the three slopes of the GM in the table above.

**What stays open** (issue #260). In version 3 the rate at recruitment of the GM at 30% MVC is 0.03 spikes/s below every person, and those of the SOL at 30% and of the GM at 50% are below them too. The two values that the search moved raise the rates of all the levels together, and people need more
at 30% than at 10%. What the model lacks is a rate at recruitment that grows more with the force.

**The median frequency of the EMG of the TA at 5% MVC,** the other line that version 3 had lost (section 37.10), is inside: 111.4 Hz with seeds 1 to 5 and 107.2 with seeds 6 to 10, with people up to 111.7. No value moved for it.
What changed is the level: here it is 5% of the maximum of version 3 itself, and in section 37.10 it was that of version 2.

**The maximal force under the limit of the axons.** The two pools fire whole at 100 spikes/s in each of seeds 1 to 10. At 50 spikes/s 85% of the units of the triceps surae and 87% of those of the TA fire.

**Version 3 on the engine of release 4.14.0.** The search ran on `hfv1`. Every line of version 3 with a contraction, and its stiffness and reflex gain, was measured again on `exp1` with seeds 1 to 5: the medians are the same.
The next table has them, each the median of the five seeds. *Fitted* says whether a value of version 3 was chosen by that line; *target* is a target of the search for version 4 (section 37.11), which moved no value of version 3. A † is outside people, and in the lines with * the range is from the lowest to the highest person.

| line | fitted | people | version 3 |
|---|---|---|---:|
| rate at recruitment at 10, 30 and 50% MVC, SOL (spikes/s) | target 2 | 5.1–6.0, 6.7–7.9, 5.0–8.6* | 5.85, 6.35†, 6.64 |
| the same, GM | target 2; at 30%, target 1 | 5.7–7.5, 6.4–9.0, 7.0–10.0* | 5.91, 6.37†, 6.67† |
| slope of the rate against the force at 10, 30 and 50%, SOL (Hz per % MVC) | target 2 | 0.13–0.68, 0.19–0.38, 0.15–0.45* | 0.393, 0.245, 0.201 |
| the same, GM | target 2 | 0.45–0.88, 0.26–0.45, 0.22–0.34* | 0.391†, 0.242†, 0.202† |
| ΔF of the TA at 20% (spikes/s) | target 3 | 3.36–4.98 | 2.73† |
| plateau rate of the SOL at 10, 30 and 50% (spikes/s) | no | 5.6–8.6, 7.2–9.6, 7.9–10.0* | 7.1, 7.9, 8.7 |
| maximal torque of the triceps surae at 0° (N·m) | yes, in version 2; not again | 89–114, estimated | 111.1 |
| the same at 20° | no | 120–154, estimated | 94.2† |
| force of the soleus in the maximal contraction (N) | no | 1783 ± 118 | 1700 |
| rate of the S units of the SOL in it (spikes/s) | no | 19.9 ± 7.3 | 18.4 |
| rate of the tract, triceps surae at 10 and 30% (spikes/s) | no | 18 at rest in the monkey, 31 to 62 with force | 19.8, 32.0 |
| rate of the S units of the SOL at 10 and 30% (spikes/s) | no |  | 7.5, 10.3 |
| SD of the force at 10 and 30%, constant command (% MVC) | no | 0.14–0.17, 0.30–0.42 | 0.044†, 0.107† |
| the same at 10%, tract with a gamma process of order 1 | no | 0.14–0.17 | 0.169 |
| median frequency of the EMG at 5, 10 and 20%, SOL (Hz) | no | 121.4 ± 18.6, 120.3 ± 21.2, 130.3 ± 23.0 | 136.2, 133.2, 127.7 |
| the same, GM | no | 122.9 ± 20.9, 124.9 ± 20.4, 135.7 ± 28.0 | 154.3†, 154.6†, 147.1 |
| the same, GL | no | 133.5 ± 23.0, 136.1 ± 25.9, 141.1 ± 35.5 | 148.0, 143.3, 151.5 |
| coherence from 1 to 5 Hz at 30%, command of A28: within SOL, GM and GL | no | 0.08–0.41, 0.24–0.80, 0.15–0.55* | 0.21, 0.30, 0.19 |
| the same, between SOL–GM, SOL–GL and GM–GL | no | from 0.104, 0.115, 0.138* | 0.115, 0.110†, 0.115† |
| SD of the force in the same runs (% MVC) | no | 0.21–1.00* | 0.221 |
| command of A42: coherence within SOL, GM and GL | no | 0.08–0.41, 0.24–0.80, 0.15–0.55* | 0.153, 0.250, 0.157 |
| the same, between SOL–GM, SOL–GL and GM–GL | no | from 0.104, 0.115, 0.138* | 0.120, 0.119, 0.123† |
| the same runs: variation of the intervals of SOL, GM and GL | no | 0.11–0.17 | 0.118, 0.115, 0.117 |
| the same runs: SD of the force (% MVC) and rate of the SOL (spikes/s) | no | 0.21–1.00, to 10.3* | 0.48, 9.84 |
| reflex gain G (N·m·s/rad) | no | 4.9–17.1 | −1.8† |
| stiffness K (N·m/rad) | no | 66.2–96.4 | 21.9† |
| **TA:** maximal torque at −15° (N·m) | no | 17.4–29.9 | 25.0 |
| rate of the S, FR and FF units in the maximal contraction (spikes/s) | no | 28.1 ± 5.8; at most 33.2 ± 14.7 in a ramp | 36.9, 30.9, 36.7 |
| rate of the tract at 5, 10 and 20% (spikes/s) | no | as above | 16.1, 19.9, 27.3 |
| median frequency of the EMG at 5, 10 and 20% (Hz) | no | 96.5 ± 15.2, 97.6 ± 18.0, 99.8 ± 19.6 | 111.4, 113.1, 111.8 |
| coherence at 20%, command of A29, 1–5 and 15–30 Hz | no | 0.44–0.69, 0.13–0.38 | 0.39†, 0.20 |
| the same, slow part of the command 1.25 times deeper | yes, from 1 to 5 Hz (section 37.10) | 0.44–0.69, 0.13–0.38 | 0.47, 0.20 |

The nerve and the reflexes, on `exp1` too. Versions 2 and 3 give the same output there (section 37.10), so the third column is that of section 37.9. In the last one, the median and, in parentheses, the lowest and the highest seed: seeds 1 to 5 for the widths of the pulse and the
inhibitions, 1 to 3 for the rest. *Inside* counts the eight widths in each of the five seeds against the quartiles of people at that width.

| measure | people: median (quartiles) | section 37.9 | engine `exp1` |
|---|---|---|---|
| threshold of the H reflex over that of the M wave, 50 and 2000 µs | 0.80, 0.39 | 0.69–0.72, 0.37–0.38; inside at 40 of 40 | 0.70 (0.69–0.72), 0.37 (0.37–0.38); inside at 40 of 40 |
| chronaxies of the M wave and of the H reflex (µs) | 575 (471–635), 1116 (815–1274) | 512–520, 1020–1028 | 513 (511–520), 1022 (1020–1027) |
| Hmax/Mmax, 50 to 2000 µs | 0.47 to 0.54 | 0.48 to 0.58; inside at 40 of 40 | 0.48 to 0.58; inside at 40 of 40 |
| M wave at Hmax (% of Mmax) | 7 to 22 | 0.4 to 23; inside at 22 of 40 | 0.3 to 22.6; inside at 22 of 40 |
| maximal M wave of the soleus (mV) | 7.6 to 16.9 | 11.8 to 16.0 | 11.8 to 16.0 |
| fall of the H reflex at 0.1, 0.2, 0.3125 and 0.5 Hz (%) | 0, 2, 8, 24 | 1, 5, 14, 27 | 0 (0–3), 3 (3–9), 14 (10–18), 24 (24–29) |
| the same at 1, 2 and 5 Hz | 57, 68, 70 | 48 (47–49), 66 (60–70), 82 (80–83) | 45 (43–48), 66 (63–70), 81 (79–84) |
| the same at 1 Hz, pulses 6 to 10, first reflex of 19 and 50% of Mmax | 75, 56 | 49 (43–55), 32 (27–36) | 49 (45–50), 33 (22–34) |
| F wave of the SOL: persistence; amplitude (µV) | 0.86 and 0.83; 370 ± 169 and 350 ± 120 | 0.83 to 0.85; 170 to 174 | 0.83 to 0.85; 170 to 174 |
| the same, TA | 0.32 and 0.33; 143 ± 98 and 165 ± 60 | 0.33; 98 to 102 | 0.33; 98 to 102 |
| maximal M wave of the TA to its negative peak (mV), and over that of the soleus | 4.8 ± 0.3 (SE); 0.43 | 5.0 to 5.5; 0.43 to 0.59 | 4.9 to 5.5; 0.43 to 0.59 |
| posterior root reflex: maximum over Mmax | 0.64 (0.52–0.74) | 0.52 to 0.54 | 0.52 to 0.54 |
| its chronaxie (µs); threshold at 50 µs over that at 1000 | 320 (279–354); 6.19 (5.48–6.76) | 344–345; 6.29–6.30 | 344 (344–345); 6.29 (6.29–6.30) |
| its recruitment, I90/I10, 50 to 2000 µs | 1.20 at 50 µs, 1.41 at 1000 | 1.22 to 1.26 | 1.22 to 1.26 |
| second posterior root reflex over the first, SOL, at 25, 50, 200 and 400 ms | 0.01 (to 0.06), 0.02 (0.01–0.13), 0.64 (0.47–0.84), 0.52 (0.35–0.73) | 0.10–0.12, 0.01, 0.73–0.77, 0.74–0.80 | 0.11 (0.10–0.12), 0.01, 0.76 (0.73–0.77), 0.76 (0.74–0.80) |
| the same, TA | 0.15 (0.07–0.17), 0.18 (0.09–0.24), 0.60 (0.44–0.81), 0.45 (0.35–0.68) | 0.14–0.19, 0.62–0.65, 0.76–0.91, 0.75–0.91 | 0.18 (0.14–0.19), 0.64 (0.62–0.65), 0.80 (0.76–0.91), 0.80 (0.75–0.91) |
| reciprocal inhibition: reflex over the test at 2, 3, 4 and 5 ms | 0.85, 0.85, 0.88, 0.89 | 0.82 (0.80–0.88), 0.88, 0.92, 0.94 | 0.83 (0.78–0.90), 0.90 (0.87–0.95), 0.95 (0.89–0.99), 0.98 (0.91–0.99) |
| recurrent inhibition, units that fire again; Ib inhibition, reflex over the test | 6 to 87% of the first; 0.89 | 0 to 4; 1.00 | 0 to 4; 1.00 |

- **Which EMG each line reads.** The five lines of the widths of the pulse, down to the maximal M wave of the soleus, and the five of the posterior root read the filtered one, `emg-<muscle>`, as section 37.9 did. The others read the raw one, `emg-raw-<muscle>`, which has no noise; the recurrent inhibition counts units. No line mixes the two.
  Section 37.9 also read the raw one in the F wave and the M wave of the TA, but the filtered one in the trains and the inhibitions: there the two columns differ in the signal, and the side against people is the same.
- **The filtered EMG was chosen after the numbers were seen.** The first runs read the raw EMG in every line. There the threshold of the H reflex is inside at 38 of 40, the M wave at Hmax at 17 of 40, and the maximal M wave of the soleus is 13.2 to 17.1 mV, inside at 22 of 40 where the filtered one is inside at all. The reason for the change is to compare with the same
  signal as section 37.9. The maintainer decided it on 2026-12-29. The noise of the filtered EMG has the size that it had there (section 21).
- **In three pairs the side depends on the signal.** With the raw EMG the second posterior root reflex of the SOL is 0.05 (0.03–0.08) of the first at 25 ms, inside, and 0.000 at 50 ms, below the first quartile: at 50 ms no second reflex is left, and the 0.01 of the filtered EMG is not a reflex.
  That of the TA at 25 ms is 0.14 (0.14–0.20), inside.
- **Every line keeps the side that it has in section 37.9.**

Sources: Eccles, Eccles and Lundberg, J Physiol 142:275; Foehring, Sypert and Munson, J Neurophysiol 57:1227.

### 37.13 The rule of version 5 of the profile, written before the runs (issue #269)

Written on 2026-12-30 and changed on 2026-12-31, in both before any run of this issue. **The maintainer accepted on 2026-12-31 the test of the three entries N, S and G of point 2, alone and together, over the base with the exact duration of the pulse.** The rule holds from that day. On the same day, and still before any run, the maintainer accepted two additions: the step of the axons that S needs, in point 2,
and a sixth set, S and G without N. That the profile stays in version 3, with the exact duration of the pulse and nothing else, is a valid result.

*Added on 2026-12-31, after the runs of the six sets had begun and before who wrote it had read a result:* point 8, by a decision of the maintainer of that day. It changes nothing in points 1 to 7 for the six sets, which are judged as written, and adds one step after them.

**What had been seen when this was written.** Versions 2, 3 and 4 (sections 37.9 to 37.12); the gate, where version 3 hits 1 of the 12 measures (section 42.5); the search of section 14.8, with its measures of the nerve; and, for the change of 2026-12-31, the results of issues #249, #268 and #260 (sections 14.9, 41.9 and 41.11). So a part of what S and G do is known, and point 2 says it. No source reserved in section 42.2 was opened. The twelve measures of the gate were seen, so none of them is a
blind test of version 5, and none chooses a value here.

**The words** *base*, *set*, *line*, *inside*, *distance outside* and *at the edge* are those of section 37.11.

**1. The base** is version 3 with one change: the pulse of the nerve lasts exactly its width (`pulseSteps` at `"width"`, section 14.3), decided by the maintainer on 2026-12-30. At a step of 0.05 ms the pulse of 1 ms goes from 1.05 to 1.00 ms.

- Only the lines with a pulse in a nerve can change. The others are those of version 3 on the same engine, and are not measured again: one contraction, seed 1, has to come out the same, digit for digit.
- Every current in mA is expected to go up a little, by less than 5%. A line that is a ratio of two currents, or an amplitude over another, is compared with people. A current in mA is told, and is not a line.
- The thresholds of the Ia fibres stay. They are fitted again only if the threshold of the H reflex over that of the M wave leaves the quartiles of people at one of the eight widths of section 14.2.

**2. What may be added to the base.** A closed list. Each entry needs the word of the maintainer before its runs, and an entry that was not accepted is not tried.

| entry | values | where it comes from | state on 2026-12-31 |
|---|---|---|---|
| N, the nerve | `axonThresholdSTD` 15% in place of 5; Ia synapses on the motoneurons of the triceps surae at 360 nS in place of 330 | section 14.8 | accepted for the test |
| S, the share of the soleus | the synapses of the descending tract on the motoneurons of the SOL times 0.65, 390 nS in place of 600; and the axons of the tract as below | section 41.9 | accepted for the test |
| G, the `gKQ` along the pool | `BETA` of the S units of the SOL, GM and GL from 0.0186 to 0.0503 ms⁻¹, 2.7 times, in place of 0.025 to 0.0375, 1.5 times; the FR rows at 0.0820 in place of 0.05 | sections 41.10 and 41.11 | accepted for the test |

- **P, the spread of the pool, left the list.** The condition that was ahead in section 14.9 loses more than it wins, and the profile does not need `iaSizeWeight`.
- **S changes the synapses of the tract on the motoneurons of the SOL, and no other projection of it.** Those on the motoneurons of the GM and the GL stay at 600 nS, and so do those on the interneurons (Ia, Ib, Renshaw and `gII`), which are not active in these scenarios. The axons are of the tract, so with 1800 the GM and the GL also get more of them.
- **S has one value because one was run with a gain,** and no source gives the share of people. 0.80 was run too, and was below the cut of section 41.8. No value between or below is added.
- **S alone does not fire the whole soleus at 100 spikes/s,** the limit of an axon (section 26.4): 888 of the 900 units in seed 1, and the whole pool at 125. Point 4 does not let that pass. So S comes with more axons in the tract of the three muscles, `CM_ext`, by the rule that section 37.11 already has: up from 1200 in steps of 200, to the
  smallest number at which the three pools fire whole at 100 spikes/s in each of seeds 1 to 5, and at most 2400. It is found once, for the base with S, before any other run of S, and the two other sets with S keep it. Where a scenario gives each muscle a tract of its own, as the 36 lines of section 41.7 do, the three tracts have that number: with more axons in the tract of the SOL alone, the change would undo itself. If one of them is not whole with it, that set goes up by the same rule, and says so.
- **An option of the engine that is off by default may enter the profile. A change that alters the result of a published scenario may not:** it stops the issue, and goes to the maintainer. None of the three entries needs either.
- *The sets are six:* the base; the base with N; with S; with G; with S and G; and with the three. None is added after a result is seen. S and G together are there because each can pay for a loss of the other, below, and without that set a loss by N would hide it.

**What S and G can do to each other.** Known from sections 41.9 and 41.11, before the runs. The sums are accounts, and not runs.

| | base | G | S | together, what is expected |
|---|---:|---:|---:|---|
| plateau rate of the SOL in the ramp to 50% (7.9–10.0 spikes/s) | 8.7 | **10.3** | not run | **S can pay for G.** In a hold at 50%, S takes 12% off the rate of the SOL; the same part of 10.3 leaves 9.1 |
| rate of the SOL in the hold at 50% (6.4–10.4 spikes/s) | 12.6 | 12.7 | 1.6 lower by the procedure of section 41.9 | near 11, still outside |
| maximal torque at 0°, at 100 spikes/s (89–114 N·m, estimated) | 111 | **116 to 117** | 99.5 in seed 1, with 1200 axons and the SOL not whole | **S pays for G only if few axons are needed.** The axons give back the torque that S takes: with 1600, S alone is expected near 112, as the base, and the two together outside; with 1400, near 106 and 111 |
| rate of the GM in the hold at 50% (9.8–15.1 spikes/s) | 11.4 | 11.9 | 1.2 higher | both raise it, near 13, where the median of people is |

- **G alone is known to lose two lines,** the maximal torque and the plateau rate of the SOL at 50%, so the rule cannot choose it. It is in the list to say what G does, beside the two sets that have it with S. Its runs of sections 41.10 and 41.11 are not repeated if one of them, seed 1, comes out the same on the engine of this
  issue, digit for digit.
- **The forces of the muscles do not come down to pay for it.** Below 38 N/cm² these notes have no source (section 37.11).

**3. The lines, and which entry reaches them**

| lines | how many | N | S | G |
|---|---|---|---|---|
| nerve and reflex, all of the second table of section 37.12, and the five lines of section 14.8 | 25 rows | yes | no: the tract is silent at rest, and one run has to come out the same, digit for digit | yes |
| the latency of the stretch reflex; G and K | 3 | yes | yes | yes |
| **voluntary contraction of the triceps surae:** rates at recruitment, slopes, plateau rates, torque at 0° and 20°, SD of the force, median frequency of the EMG, coherences and variation of the intervals | all of section 37.12 | **yes,** by the Ia synapse | yes | yes |
| the 36 lines of section 41.7 | 36 | yes | yes | yes |
| the tibialis anterior in a contraction | 8 rows | no: one contraction has to come out the same | no | no |

The Ia synapse acts in a contraction too, because the spindles fire. So N is not a change of the nerve only, and **no set enters the profile before its contractions are measured.** The command of each level is found again by the torque, for each set.

**One maximal torque, by one procedure, for every set and for the base.** It is the mean over seeds 1 to 5 of the torque with a constant command of **100 spikes/s**, in the posture and in the window of each group of lines.

- *Not the lowest rate of the grid that fires the whole pool* (section 46.1), and not the highest torque of a grid. They can fall at another command in each set, and half of the maximum is then another contraction. The rule of the gate (section 42.3) keeps the definition of section 46.1, so a level in % of the maximum there and here may be another torque: a comparison between versions says which definition gave its levels. That happened in section 41.9, where the same model gave 12.5 and 13.3 spikes/s.
- *100 spikes/s,* because it is the limit of an axon, the pools of every set have to be whole there, and it is the command of the maxima of version 3, so its contractions stand.
- The base is measured by it in the same runs as the sets. If its torque is not that of version 3, digit for digit, on the same engine, its contractions are measured again.
- *Told, and not used:* the lowest rate of the grid of section 46.1 that fires the whole pool, and the torque at 125, 150 and 200 spikes/s in seed 1, for every set.

**4. The choice**

- *Seeds 1 to 5 choose.* Among the sets that lose nothing, the one ahead has more lines inside, over all the lines of point 3; then the smaller sum of the distances outside; then fewer values moved. It takes the place of the base only with two lines more inside, because one line can be won by chance among so many.
- *What may not be lost,* the guard and the steps that count are those of point 3 of section 37.11. These have no exception: Hmax/Mmax and the order of the two thresholds at every width; the latency of the stretch reflex, not later in four or five of the five seeds; the maximal torque; no motoneuron that fires on its own at rest;
  the two pools whole at 100 spikes/s.
- *Fitted again, and only when its own line moves:* `recurrentDischarge` of the soleus, by the persistence of the F wave, when it is 0.10 or more from people, in 0.0077 to 0.023 (section 37.11). With N it is 0.71 against 0.83 to 0.86, so it would be.
  *Written on 2026-12-31, about 11:00, with only the base complete, and accepted by the maintainer:* the six sets, and the candidate of point 8, run and enter the choice and the formula with the 0.009 of version 3. The value is fitted **once, only in the set that stays, after the choice.** The lines of the nerve of that set are then measured again.
  *Made exact on 2026-12-31, about 13:00, with the base complete and G in part, and accepted by the maintainer. After the choice* is after point 8 has ended, with its candidate confirmed or not. The new lines of the nerve take the place of the old ones, and the set that stayed goes through this point again.
  If it does not pass (it loses a line that may not be lost, breaks the guard, or no longer has two lines more inside than what it replaced: the base, or the reference in the case of the candidate), **the rule chooses none,** and the case goes to the maintainer with each loss and its size. No other set takes its place.
  The check of this point, with the other seeds and half the step, uses the fitted value in the lines of the nerve.
  Steps of 0.001, and the value whose median persistence in seeds 1 to 3 is the nearest to 0.845, the middle of 0.83 and 0.86. Before this was written four runs of the F wave had been made, in N, to fit it early: 0.69, 0.72 and 0.71 with 0.009, and 0.82 in seed 1 with 0.013. They were stopped, and no set uses them.
- *Seeds 6 to 10 and half the step check, once,* the set chosen and the base, in every line that changed side. A line that changes side in one group only is at the edge. At 0.025 ms the pulse already has the same duration, by `pulseSteps`.
- **If every set loses something,** none is chosen by the rule. The maintainer sees the set with more lines inside and each loss with its size, and accepts it or not. The rule does not change after the runs.

**5. When it stops.** The sets run once. If none is ahead of the base, version 5 is the base.

**What was fixed while the runs went on,** on 2026-12-31, and is the same for the base and for every set:

- *The axons of S* (point 2): 1400 and 1600 leave a part of the FF units of the SOL silent at 100 spikes/s, in five and in three of the five seeds. With **1800** the three pools are whole in the five. The maximal torque of S is then 114.9 N·m (114.7 to 115.0), above the 114 of people.
- *The lines that count are 129:* those with a range of people. A measure with only one point of people (the fall of the H reflex, the reciprocal inhibition, the persistence of the F wave) cannot be inside: it is told when it goes one step away. The program that judges was sent before any set was complete.
- *The eight widths of the pulse are read in the filtered EMG,* as in section 37.12, and up to 70 mA. The first program read the raw EMG. The change was made with the base seen and no other set. In this reading the maximal M wave is 1.5 to 3% larger than with the 21.5 mA of section 37.12, and the posterior root reflex over it is 0.507 in the base, against 0.52 to 0.54 there and
  0.52 in the lower quartile of people: that line is at the edge.

**6. The time.** From the runs of section 37.12, three at a time on one computer of 12 threads:

| part | one set, seeds 1 to 5 | base | N | S | G | S and G | the three |
|---|---:|---:|---:|---:|---:|---:|---:|
| the axons of S | 0.2 | | | 0.2 | | | |
| maximal contraction, commands and contractions of the triceps surae, with G and K | 2.7 | | 2.7 | 2.7 | 2.0 | 2.7 | 2.7 |
| the 36 lines of section 41.7, with their maximal contraction | 1.6 | | 1.6 | 1.6 | done | 1.6 | 1.6 |
| nerve and reflex, with the eight widths | 1.6 | 1.6 | 1.6 | one run | 1.6 | that of G: one run | 1.6 |
| latency of the stretch reflex | 1.2 | | 1.2 | 1.2 | 1.2 | 1.2 | 1.2 |
| **hours** | **7.1** | **1.6** | **7.1** | **5.7** | **4.8** | **5.5** | **7.1** |

The sum is 32 hours, and the check of the set chosen 6 to 8 more. The first and the third rows are corrected on 2026-12-31 by the hours that the runs of sections 37.12 and 41.11 took: the first text had 5.5 hours for a set, with 0.5 for the 36 lines. Sets do not depend on one another. On two computers, one with three runs at a time and one with two,
it is about 20 hours, and the check 4 to 5 more:

- *the first, three at a time:* the base, S, G, S and G, and the 36 lines of the three together, about 19 hours;
- *the second, two at a time:* N, and the rest of the three together, about 19 hours.

The fit of `recurrentDischarge` (point 4), if it is needed, is 9 to 12 runs of the F wave of 11 minutes each, about 1 hour with two or three at a time, and the nerve measured again is 1.6 hours: about 2.5 hours more, after point 8.

**7. What does not change.** Versions 1 to 4 of the profile, the published scenarios that are older than 4.0.0, the default of `pulseSteps` and the results of the engine.

**8. One set between, after the six: the formula before the results, and one run that confirms** (added on 2026-12-31)

**The decision of the maintainer, of 2026-12-31.** A value between those of the list may be tried after the six sets, and only in this way: the formula that names it is written and sent before the results, it names one set at most, and that set counts only if one run with seeds that did not choose it, 6 to 10, confirms it.
The rest of this point is the formula. Its choices are listed at the end, with their acceptance.

- **Why.** Each entry has one value, so the six sets are corners. A set can lose by little a line that a part of the entry would keep: point 2 already tells that G alone passes the maximal torque of people by 2 to 3 N·m and the plateau rate of the SOL at 50% by 0.3 spikes/s.
  Points 2 and 5 did not let a value between be tried, so that no value is fitted to a result that was seen. This point keeps that protection in another way: who sees the results does not choose the value, the formula does, and the value counts only with other seeds.
- **What had been seen when this was written.** What the top of this section lists, and the runs of the search of section 37.12, which test the forecast below. No value of a run of this issue. The runs of the six sets had begun on the morning of 2026-12-31, and this point was written and sent on that same morning, by who had read none of their results.
  So it was added after the runs began and before their results, and the reader should count it as such.
  *Added later on 2026-12-31:* two values were already known to the project when the formula was sent, though not read by who wrote it: the maximal torque of S with 1800 axons, 114.9 N·m, and that of G, 116 to 117. Both are above the 114 of people.

**The forecast.** For each line with a range of people, with *n*, *s* and *g* from 0 to 1 the part of N, of S and of G:

    y = B + n(N − B) + s(S − B) + g(G − B) + s·g·(SG − S − G + B) + n·s·g·(T − N − SG + B)

Each letter is the median of seeds 1 to 5 of that line in a set: B the base, SG the set with S and G, T the three together.

- It gives the six sets back as they were measured. Where two entries were not measured together without the third, N with S and N with G, it is the plain sum.
- A part of an entry takes each of its values that part of the way from the value of the base to that of the entry: `axonThresholdSTD` is 5 + 10*n* %, and the Ia synapse 330 + 30*n* nS; the synapse of the tract on the SOL is 600 − 210*s* nS;
  `BETA` of `gKQ` is 0.025 − 0.0064*g* in the S row and 0.05 + 0.032*g* in the FR row, in ms⁻¹.
- **The grid** has the parts 0, 1/4, 1/2, 3/4 and 1 of each entry: 125 points, six of them measured.

**The candidate, one at most.**

- Among the points that were not measured, those whose forecast loses no line (none that is inside in the base is outside in the forecast) and passes the guard (none that is outside goes a quarter of the width of its range farther).
- Among those, the first in the order of point 4: more lines inside; then the smaller sum of the distances outside; then fewer entries; then the smaller sum of the parts.
- It is the candidate only if its forecast has two lines more inside than the *reference* has, measured. The reference is the set that points 4 and 5 leave after the six: one of them, or the base. Otherwise there is no candidate, and the result of the six stands.
- **The formula runs once,** when the six sets are complete with seeds 1 to 5, as it is written here. No other grid, order or candidate comes after a result.

**The run that confirms.**

- The candidate runs once, in all the lines of point 3, with **seeds 6 to 10**. Its maximal torque is that of 100 spikes/s, the mean of seeds 6 to 10, and the command of each level is found again by the torque, in seed 6 where the six sets use seed 1.
  If it has a part of S, the axons of the tract are found again by the rule of point 2, in seeds 6 to 10. It is about 7 hours, as one set of point 6.
- **It is confirmed** if, with those seeds, it loses nothing by point 4 and has two lines more inside than the reference has. Point 4 counts here whole: the lines that are inside in the base, the guard, and what has no exception, which the forecast does not see
  (the order of the two thresholds, the latency of the stretch reflex, no motoneuron that fires on its own at rest, the pools whole at 100 spikes/s).
- **Confirmed,** it takes the place of the reference, and gets the check of point 4 with the other group of seeds, 1 to 5, and with half the step, in every line that changed side. A line that changes side in one group only is at the edge. Every line that it wins is fitted (point 9 of section 37.11).
- **Not confirmed,** the result of the six stands. No second candidate, no other part of an entry and no change of the formula.
- **What this point replaces.** "None is added after a result is seen" and "No value between or below is added", in point 2, and "The sets run once", in point 5, hold for everything but this one candidate.

**How good the forecast is, and where that is known.** In the twelve lines of the trapezoids of the search of section 37.12, from its saved runs, with `gammaCa` and `gKQ` in the place of the entries:

- *The sum of the effects of each value alone,* against the sets that have the two: the side of 72 of 72 lines in the six sets with five seeds in all of them, with a median error of 3% of the width of the range and 12% at most.
  With seed 1 alone, in the twenty sets of stage 2, the side of 232 of 240 lines; the count of lines inside is right in fifteen sets, wrong by one in four and by two in one (`gammaCa` 0.35 with 8 times: 5 forecast, 7 measured).
- *A straight line between two measured values,* against those measured between them: the side of 36 of 36 lines, with an error of 8% of the width at most.
- **For N, S and G, and for the lines of the nerve and of the coherences, it is a hypothesis.** The six sets test it before the formula runs: S with G, and the three together, are forecast by the sum and are measured. That result is told with the candidate. It does not decide: the run that confirms does.

**The clause for the next rules.** A rule of a search lets a value that is not on its list be tried after its results only if: (1) the formula that names the value is in the rule, sent before the results; (2) it names one value at most, and runs once;
(3) that value runs once, with seeds that had no part in the choice, and is judged by the criteria of the rule; (4) if it is not confirmed, nothing else is tried.

**The choices of this point that have no source.** They were recommendations. **The maintainer accepted the five as they are on 2026-12-31, before the formula ran:**

- the grid in quarters of each entry;
- the plain sum where two entries were not measured together;
- two lines more inside than the reference, in the forecast and in the run;
- that the forecast must lose no line and pass the guard, with no margin for its own error;
- the command found in seed 6.

*What had a result at that hour,* about 10:30 of 2026-12-31. Only the base was complete, and was judged: 94 of the 129 lines inside. Of G there were the lines of section 41.11, run in issue #260: the trapezoids and the 36 lines of section 41.7. Of N, its nerve in section 14.8, the 36 lines in seed 1 and a few contractions. Of S, only the maximal torque.
There was nothing of S with G, nor of the three together. No set but the base had been judged.

### 37.14 The six sets of version 5, and the candidate that was not confirmed (issue #269)

Runs of 2026-12-31 and 2027-01-01, by the rule of section 37.13. **Each of the five changed sets loses something, so the rule chooses none, and the one candidate of point 8 is not confirmed.** By points 4 and 5 what stays is the base: version 3 with the exact duration of the pulse. The rule leaves to the maintainer to accept a set with its losses.
That word came later on 2027-01-01, for the three together, after a test of its own (section 37.15). This section is as it was written before it, with no value in the profile.

**How they ran.** The engine is `exp1`, that of release 4.14.0, at 0.05 ms, with seeds 1 to 5 and `recurrentDischarge` 0.009 in every set. For the stretch reflex the base had only seed 1: seeds 2 to 5 entered on 2027-01-01, at 1:26, before the set of the three together was complete. No line is missing in any set.

**The six sets.** A *step* is that of point 3 of section 37.11. *Beyond the seeds* counts the lines that pass the limit by more than the larger range of the five seeds, of the base or of the set.

| | base | N | S | G | S and G | the three |
|---|---:|---:|---:|---:|---:|---:|
| lines inside, of 129 | 94 | 97 | 94 | 95 | 98 | 101 |
| those with the range from the lowest to the highest person, of 30 | 21 | 21 | 26 | 22 | 27 | 27 |
| the others, of 99 | 73 | 76 | 68 | 73 | 71 | 74 |
| sum of the distances outside | 16.96 | 16.34 | 16.29 | 16.40 | 17.25 | 16.61 |
| won (beyond the seeds) | | 6 (2) | 5 (2) | 6 (3) | 8 (5) | 14 (7) |
| lost (beyond the seeds) | | 3 (0) | 5 (2) | 5 (2) | 4 (1) | 7 (1) |
| lines that break the guard | | 2 | 1 | 0 | 2 | 4 |
| persistence of the F wave of the SOL (people 0.83 to 0.86) | 0.85 | 0.71 | 0.85 | 0.85 | 0.85 | 0.71 |
| maximal torque at 0°, at 100 spikes/s (89–114 N·m) | 111.1 | 111.1 | 115.0 | 116.4 | 119.7 | 119.7 |
| latency of the stretch reflex, mean of the seeds (ms) | 50.2 | 49.6 | 48.5 | 49.5 | 49.0 | 49.6 |

**Each loss.** Medians of seeds 1 to 5. The limit is the end of the range of people that is passed.

| line | set | base | the set | limit | beyond the seeds |
|---|---|---:|---:|---:|---|
| maximal torque at 0° (N·m) | S; G; S and G, and the three | 111.1 | 115.0; 116.4; 119.7 | 114 | yes |
| plateau rate of the SOL at 50% (spikes/s) | G | 8.70 | 10.34 | 10.0 | yes |
| variation of the intervals of the GM at 50%, section 41.7 | S | 0.106 | 0.089 | 0.102 | yes |
| the same | S and G, and the three | 0.106 | 0.099 | 0.102 | no |
| SD of the force at 10%, tract with a gamma process of order 1 (% MVC) | S; S and G, and the three | 0.169 | 0.122; 0.087 | 0.14 | no |
| variation of the intervals, command of A42: GM | S | 0.115 | 0.101 | 0.11 | no |
| the same, GL | S; S and G, and the three | 0.117 | 0.101; 0.108 | 0.11 | no |
| SD of the force, command of A28 (% MVC) | G | 0.221 | 0.201 | 0.21 | no |
| coherence from 1 to 5 Hz, command of A42: GL | G | 0.157 | 0.139 | 0.15 | no |
| the same, between SOL and GL | G | 0.119 | 0.113 | 0.115 | no |
| M wave at Hmax, 700 µs (% of Mmax) | N, and the three | 5.29 | 4.09 | 4.81 | no |
| the same, 1000 µs | N, and the three | 9.81 | 4.06 | 5.83 | no |
| second posterior root reflex over the first at 200 ms, TA | N, and the three | 0.806 | 0.909 | 0.81 | no |

- **The guard** breaks where a line that was already outside goes a quarter of its range farther: the second posterior root reflex of the TA at 50 and 400 ms with N; the SD of the force at 10% with a constant command with S; that one and the slope of the GM at 50% with S and G; the four with the three.
- **What is won, beyond the seeds.** N: the maximum of the posterior root reflex over Mmax, and the M wave at Hmax at 300 µs. S: the slopes of the GM at 30 and 50%. G: the rates at recruitment of the SOL and the GM at 30%, and of the GM at 50%. S and G: those three, and the slopes of the GM at 10 and 30%. The three: all of these but the slope of the GM at 50%.
- **S and G do not pay for each other in the torque,** as point 2 of the rule feared. S needs 1800 axons for the soleus to fire whole, and they give back more torque than its smaller synapses take. In the plateau rate of the SOL at 50% S does pay for G: 9.54 spikes/s together, against 10.34.
- **The maximal torque is the only loss that depends on the size of the person.** The others are ratios, percentages or rates. Its range, 89 to 114 N·m, is the mean of 14 men, 126.7 ± 29.4, times 70 to 90%, and not the spread between people: with one SD more it would be 109 to 140. The rule was written with the first range, and the verdict is by it.
- *Told, and not used:* in seed 1 no set fires the pool whole at 75 spikes/s. At 125, 150 and 200 the torque is 116.9, 119.9 and 123.1 N·m in the base and with N, 119.3, 121.7 and 124.3 with S, 121.3, 123.7 and 126.1 with G, and 123.2, 125.0 and 126.9 with S and G, and with the three.

**A correction to point 3 of the rule: N was not tested in a contraction with the Ia afferents on.** The rule says that the Ia synapse acts in a contraction because the spindles fire. In the scenarios of these lines the Ia, Ib and II afferents are off, so neither value of N can act there.
The 15 lines of the trapezoids and all the others of a voluntary contraction came out with N as in the base, but for differences in the last digits. What moves is where the Ia afferents are on: the nerve, the stretch reflex, G and K. So that N loses no line of a contraction says nothing of a contraction with the spindles working.

**What was looked at by hand.** The contraction of the tibialis anterior is the same in every set. The pools are whole at 100 spikes/s in each of the five seeds. The threshold of the H reflex is below that of the M wave at the eight widths. The stretch reflex is not later in four of the five seeds in any set.
**Not looked at:** whether a motoneuron fires on its own at rest in the changed sets. It can take a set out and not bring one in, so it does not change the verdict, and it has to be looked at before a changed set is adopted. Section 37.15 looks at it for the three together.

**The forecast of point 8.** The sum of the effects gives the three together the right side in 125 of the 129 lines, with 101 inside, as measured. For S with G it is right in 83 of the 87 lines that they can move, with a median error of 2.6% of the width of the range and 38% at most, in the slope of the GM at 50%.

**The candidate.** The formula ran once, on 2027-01-01 at 5:39, with the base as reference. Three of the 119 points that were not measured lose no line in the forecast and pass the guard. The first is **no N, a quarter of S and a quarter of G**, with 97 lines inside in the forecast: the synapse of the tract on the SOL at 547.5 nS, and `BETA` at 0.0234 in the S rows and 0.0580 in the FR rows.

**It is not confirmed.** With seeds 6 to 10 and 1200 axons, one FF motoneuron of the SOL stays silent at 100 spikes/s in seed 9. By point 2 the tract goes to 1400 axons, which fire the three pools whole in the five seeds, and the maximal torque is then **115.8 N·m** (115.6 to 116.0), above the 114 of people.
In the base it is 110.6 to 111.3 with the same seeds. That line has no exception. The forecast cannot see it: it is a straight line, and the number of axons moves in steps of 200. There is no second candidate.

**What this leaves.** Each entry still does what its own section says, and the three together have seven lines more inside than the base. What holds them back first is the maximal torque, which the rule does not let pass: G makes the later S units fire faster, and S needs more axons in the tract of the three muscles so that the last FF units of the soleus fire.

### 37.15 Version 5: the three changes together (issue #269)

Runs of 2027-01-01. **Version 5 of the profile is version 3 with the exact duration of the pulse and the three entries N, S and G of section 37.13 together.** The rule of that section chose none of its sets (section 37.14), and leaves to the maintainer to accept one with its losses. The maintainer first asked for a test of the three together with five seeds that had not chosen them,
by five conditions written before its runs, two of which were corrected before any run that they judge (below). The five hold, and the maintainer adopted the set on 2027-01-01, with the maximal torque above people.

It is the file `ankle-5.profile.json`, `"profile": "ankle-5"` in a diff, and from now on `"ankle"` is this version. Its status is *under test*, which means **adopted, and not yet through the gate**: the gate tested version 3 (section 42.5). Version 3 is as it was, value for value, in `ankle-3.profile.json`, and the gate and the examples of these notes name it by its number.
No public scenario changed with it. Nineteen were then made again on it, and they are at the end of this section.

**What changes from version 3**

| value | version 3 | version 5 | where it comes from |
|---|---:|---:|---|
| duration of a pulse of 1 ms at a step of 0.05 ms (`pulseSteps`) | 1.05 ms | 1.00 ms (`"width"`) | section 14.3 |
| N: spread of the thresholds of the axons of the nerves (`axonThresholdSTD`) | 5% | 15% | section 14.8 |
| N: Ia synapses on the motoneurons of the SOL, GM and GL | 330 nS | 360 nS | section 14.8 |
| S: synapses of the descending tract on the motoneurons of the SOL | 600 nS | 390 nS | section 41.9 |
| S: axons of the tract of the triceps surae (`CM_ext`), and those on each motoneuron | 1200, 360 | 1800, 540 | section 37.13 |
| G: `BETA` of the `gKQ` in the S and FR rows of the SOL, GM and GL (ms⁻¹) | 0.025, 0.05 | 0.0186, 0.0820 | section 41.11 |
| `recurrentDischarge` of the SOL, fitted again | 0.009 | 0.014 | sections 20 and 37.11 |

With 0.009 the persistence of the F wave of the soleus is 0.71 here. With seeds 1 to 5 it is 0.81 at 0.013, 0.85 at 0.014 and 0.87 at 0.015, and the nearest to 0.845, the middle of the two groups of people, stays.

**What to know before using it**

- **Its gains hold with the afferents off.** The 129 lines below have the Ia, Ib and II fibres off in a voluntary contraction, as in section 37.12. With them on, three of the five gains that are larger than the seeds are not there, and version 5 has 9 of 16 lines inside people against 10 in the base: it is no better than version 3 there.
- **The maximal torque of the triceps surae at 0° is 119.5 N·m, above the 114 of people.** In version 3 it is 111.1. It is the one loss that the maintainer accepted beforehand.
- **Nine of its fourteen gains are smaller than the variation of the seeds.** So the count of lines says more than each of these nine.
- **The set was chosen after its results with seeds 1 to 5 had been seen,** and checked with seeds 6 to 10. The sources are the same ones that guided its values, so this is not a test with new data. That is what the gate is for.
- **The command of a contraction has to be found again:** the same command gives another torque.

**The five conditions.** Version 5 and the base, which is version 3 with the exact pulse, both with seeds 6 to 10. The engine is `exp1`, at 0.05 ms; the command of each level is the one found with seed 1.

| condition | result |
|---|---|
| 1. more of the 129 lines inside people than in the base | **105 against 96:** 14 won and 5 lost |
| 2. no clear loss but the maximal torque, and none in the lines that may not be lost | the torque is the only one. Hmax/Mmax is inside at the eight widths; the H reflex has the lower threshold in every seed and width; the stretch reflex is later in two of the five seeds; the pools are whole at 100 spikes/s |
| 3. persistence of the F wave of the soleus less than 0.10 from 0.86 and from 0.83 | 0.84, 0.84, 0.85, 0.85 and 0.86 |
| 4. no motoneuron fires on its own at rest, with the Ia fibres on, seeds 1 to 10 | none of the four muscles fires from 1 to 10 s |
| 5. with the Ia, Ib and II fibres on, N takes no line of a contraction clearly away | the same 9 of 16 lines inside with and without N, and the same 7 outside |

A loss is *clear* when the median leaves people by more than the larger range of the five seeds, of the base or of the set. Over all the lines the sum of the distances outside goes from 17.66 to 17.01.

**What is won and what is lost,** medians of seeds 6 to 10. *At the edge* is a line that did not change side in the same way with seeds 1 to 5, or at half the step.

| line | base | version 5 | limit | larger than the seeds |
|---|---:|---:|---:|---|
| won: rate at recruitment of the SOL at 30% MVC (spikes/s) | 6.32 | 7.03 | 6.7 | **yes** |
| won: the same, GM at 30 and 50% | 6.35, 6.73 | 7.75, 7.91 | 6.4, 7.0 | **yes, both** |
| won: slope of the rate against the force, GM at 10 and 30% (Hz per % MVC) | 0.419, 0.243 | 0.621, 0.368 | 0.45, 0.26 | **yes, both** |
| won: coherence of the GM from 1 to 5 Hz, command of A42 | 0.235 | 0.355 | 0.24 | no; at the edge |
| won: the same, between GM and GL | 0.123 | 0.159 | 0.138 | no |
| won: median frequency of the EMG of the GM at 5 and 10% (Hz) | 146.2, 146.8 | 143.4, 142.3 | 143.8, 145.3 | no; at 5%, at the edge |
| won: amplitude of the F wave of the SOL (µV) | 175 | 203 | 201 | no |
| won: M wave at Hmax, 200 and 300 µs (% of Mmax) | 2.2, 2.1 | 11.7, 8.8 | 6.0, 3.6 | no |
| won: growth of the M wave with the current, *I*₅₀/*I*₁₀ and *I*₉₀/*I*₁₀ | 1.12, 1.37 | 1.28, 1.63 | 1.27, 1.60 | no |
| **lost: maximal torque at 0° (N·m)** | 111.1 | 119.5 | 114 | **yes** |
| lost: median frequency of the EMG of the SOL at 5% (Hz) | 133.6 | 142.9 | 140.0 | no; at the edge |
| lost: M wave at Hmax, 700, 1000 and 2000 µs (% of Mmax) | 8.6, 9.8, 4.2 | 3.1, 1.9, 1.9 | 4.8, 5.8, 3.2 | no; the three at the edge |

- **Four lines were already outside and go farther:** the slope of the GM at 50%, from 0.192 to 0.413 with people from 0.22 to 0.34, so from one side to the other; the SD of the force at 10% with a constant command, 0.045 to 0.036, and with a gamma process of order 1, 0.184 to 0.084, with people from 0.14 to 0.17; and the second posterior root reflex of the SOL at 25 ms, 0.105 to 0.134, with people up to 0.06.
- **The latency of the stretch reflex of condition 2 is measure 12 of the gate** (section 42.2), already seen with version 3. It was calculated in the set that became version 5 with the program of the gate, at 0.05 ms. The mean of seeds 1 to 5 is 49.6 ms, against 50.2 in the base.
  Seeds 6 to 10 give 50.0, 48.5, 48.0, 50.0 and 46.0 ms, against 48.0, 50.0, 49.0, 40.5 and 50.5. The quartiles of people are 40.4 and 43.3 ms (the note of 2026-12-23 in section 42.5), so both versions are later than people. That value is known, and no later run of it can be a blind test.
- **With seeds 1 to 5,** the nerve run again with `recurrentDischarge` at 0.014, 102 lines are inside against 94 (101 in section 37.14, with 0.009). The five gains larger than the seeds are larger than them there too, and 12 of the 14 gains and 3 of the 5 losses are on the same side.
- **At half the step** (0.025 ms, seeds 6 to 10, seeds 6 to 8 for the F wave, each level with the command found at 0.05 ms) the 19 lines of the table were run again, in the base and in version 5. Fourteen change side in the same way, among them the five gains larger than the seeds and the maximal torque, 119.5 N·m against 110.9. Five do not:
  the coherence of the GM from 1 to 5 Hz is inside in the base too (0.252); the median frequency of the GM at 5% stays outside in version 5 (145.5 Hz); and the M wave at Hmax at 700, 1000 and 2000 µs is below people in the base too (3.5, 0.4 and 0.9% of Mmax). With these 19 lines at half the step, version 5 has 104 lines inside and the base 94.

**With the afferents on.** The trapezoids with the Ia, Ib and II fibres of the triceps surae on, the Hill-type muscle, a fusimotor activity of 50 (dynamic) and 48 (static) spikes/s and the ramp from 3 s on, seeds 6 to 10, against S and G without N. The `gII` interneurons, which take the II fibres to the motoneurons, are off.
The base ran after the set was adopted, only for these notes: condition 5 asks about N alone, and does not use it.

| line | range of people | base | S and G | version 5 |
|---|---|---:|---:|---:|
| rate at recruitment of the SOL at 10, 30 and 50% | 5.1–6.0, 6.7–7.9, 5.0–8.6 | 5.60, 5.12†, 5.42 | 4.72†, 5.18†, 5.37 | 4.68†, 5.16†, 5.43 |
| rate at recruitment of the GM | 5.7–7.5, 6.4–9.0, 7.0–10.0 | 5.59†, 5.17†, 5.51† | 5.81, 6.26†, 7.50 | 5.78, 6.22†, 7.46 |
| slope of the rate of the SOL | 0.13–0.68, 0.19–0.38, 0.15–0.45 | 0.404, 0.297, 0.284 | 0.324, 0.305, 0.251 | 0.314, 0.310, 0.245 |
| slope of the rate of the GM | 0.45–0.88, 0.26–0.45, 0.22–0.34 | 0.411†, 0.290, 0.275 | 0.574, 0.505†, 0.493† | 0.570, 0.500†, 0.513† |
| rate of the SOL at the plateau | 5.6–8.6, 7.2–9.6, 7.9–10.0 | 7.51, 7.44, 7.75† | 6.01, 7.10†, 7.89† | 6.00, 6.96†, 7.79† |
| torque at 100 spikes/s | 89–114 | 92.9 | 100.4 | 100.4 |
| lines inside, of 16 | | 10 | 9 | 9 |

- **With the fibres on, version 5 is not better than version 3.** It wins three lines, each by more than the seeds: the rate at recruitment of the GM at 10 and 50%, and its slope at 10%. It loses four: the rate at recruitment of the SOL at 10%, which is clear, and, by less than the seeds, the rate of the SOL on the plateau at 30% and the slope of the GM at 30 and 50%.
  The comparison has one posture, one fusimotor activity and no `gII`.
- N costs nothing that the seeds would show. But **the rate at recruitment of the SOL and the GM at 30%, and the slope of the GM at 30%, which version 5 wins with the afferents off, are outside with them on,** with and without N.
- At 100 spikes/s one or two of the 50 FF units of the soleus stay silent in four of the five seeds, one to three with S and G, and one in a single seed of the base. With the fibres off none does.

**Found on the way,** and true of version 3 too:

- **With the muscle of summed twitches and the joint still, the spindle gets no length, and the Ia and II fibres do not fire even when they are on.** They fire with the Hill-type muscle. The first text of conditions 4 and 5 used the former and would have tested nothing. It was changed, and accepted by the maintainer, before any run of the sets in those conditions, and so was the start of the ramp:
  with the fibres on there is a volley at the start of the run, and a ramp from 1 s on left no unit to count.
- **With every afferent on, the `gII` too, and that fusimotor activity, both versions fire at rest** (issue #281). From 1 to 10 s, in seeds 1 and 2, 126 and 136 of the 900 motoneurons of the SOL fire in the base and 158 and 157 in version 5; of the 600 of the GM, 34 and 37 against 36 and 38; of the 260 of the GL, 14 and 15 against 11 and 17; and none of the TA.
  It comes from the II fibres through `gII`. With the Ia alone none fires. So condition 4 has only the Ia on, and a scenario with the II fibres and `gII` on has to check its rest.

**The lines of version 5.** Medians of seeds 6 to 10; the F wave, the roots and the trains have seeds 6 to 8. A † is outside people, and in the lines with * the range is from the lowest to the highest person. Every line was seen before the set was adopted, and the sources of the rates, the slopes, the maximal torque, the F wave and the M wave chose or guided its values (sections 14.8, 37.9 and 41.11), so none is a prediction.
The lines of the tibialis anterior are those of version 3 with seeds 1 to 5: no value of its contraction changes, and a contraction came out the same in every set (section 37.14).

| line | people | base | version 5 |
|---|---|---:|---:|
| rate at recruitment at 10, 30 and 50% MVC, SOL (spikes/s) | 5.1–6.0, 6.7–7.9, 5.0–8.6* | 5.90, 6.32†, 6.65 | 5.64, 7.03, 7.65 |
| the same, GM | 5.7–7.5, 6.4–9.0, 7.0–10.0* | 5.92, 6.35†, 6.73† | 6.88, 7.75, 7.91 |
| slope of the rate against the force at 10, 30 and 50%, SOL (Hz per % MVC) | 0.13–0.68, 0.19–0.38, 0.15–0.45* | 0.421, 0.246, 0.196 | 0.382, 0.234, 0.191 |
| the same, GM | 0.45–0.88, 0.26–0.45, 0.22–0.34* | 0.419†, 0.243†, 0.192† | 0.621, 0.368, 0.413† |
| plateau rate of the SOL at 10, 30 and 50% (spikes/s) | 5.6–8.6, 7.2–9.6, 7.9–10.0* | 7.0, 7.9, 8.7 | 6.7, 8.3, 9.4 |
| maximal torque of the triceps surae at 0° (N·m) | 89–114, estimated | 111.1 | 119.5† |
| the same at 20° | 120–154, estimated | 94.3† | 101.6† |
| force of the soleus in the maximal contraction (N) | 1783 ± 118 | 1698 | 1755 |
| rate of the S units of the SOL in it (spikes/s) | 19.9 ± 7.3 | 18.4 | 20.1 |
| SD of the force at 10 and 30%, constant command (% MVC) | 0.14–0.17, 0.30–0.42 | 0.045†, 0.103† | 0.036†, 0.175† |
| the same at 10%, tract with a gamma process of order 1 | 0.14–0.17 | 0.184† | 0.084† |
| median frequency of the EMG at 5, 10 and 20%, SOL (Hz) | 121.4 ± 18.6, 120.3 ± 21.2, 130.3 ± 23.0 | 133.6, 132.9, 122.4 | 142.9†, 136.5, 131.1 |
| the same, GM | 122.9 ± 20.9, 124.9 ± 20.4, 135.7 ± 28.0 | 146.2†, 146.8†, 142.6 | 143.4, 142.3, 139.3 |
| the same, GL | 133.5 ± 23.0, 136.1 ± 25.9, 141.1 ± 35.5 | 136.8, 145.8, 144.9 | 140.2, 143.6, 147.9 |
| coherence from 1 to 5 Hz at 30%, command of A28: within SOL, GM and GL | 0.08–0.41, 0.24–0.80, 0.15–0.55* | 0.200, 0.294, 0.196 | 0.245, 0.373, 0.234 |
| the same, between SOL–GM, SOL–GL and GM–GL | from 0.104, 0.115, 0.138* | 0.118, 0.124, 0.112† | 0.123, 0.149, 0.124† |
| SD of the force in the same runs (% MVC) | 0.21–1.00* | 0.226 | 0.369 |
| command of A42: coherence within SOL, GM and GL | 0.08–0.41, 0.24–0.80, 0.15–0.55* | 0.160, 0.235†, 0.165 | 0.142, 0.355, 0.198 |
| the same, between SOL–GM, SOL–GL and GM–GL | from 0.104, 0.115, 0.138* | 0.128, 0.124, 0.123† | 0.134, 0.136, 0.159 |
| the same runs: variation of the intervals of SOL, GM and GL | 0.11–0.17 | 0.118, 0.116, 0.117 | 0.131, 0.111, 0.111 |
| the same runs: SD of the force (% MVC) and rate of the SOL (spikes/s) | 0.21–1.00, to 10.3* | 0.47, 9.80 | 0.47, 9.19 |
| reflex gain G (N·m·s/rad) | 4.9–17.1 | −1.7† | −1.4† |
| stiffness K (N·m/rad) | 66.2–96.4 | 22.4† | 21.7† |
| ΔF of the TA at 20% (spikes/s) | 3.36–4.98 | 2.73† | 2.73† |
| **TA:** maximal torque at −15° (N·m) | 17.4–29.9 | 25.0 | 25.0 |
| median frequency of the EMG at 5, 10 and 20% (Hz) | 96.5 ± 15.2, 97.6 ± 18.0, 99.8 ± 19.6 | 111.4, 113.1, 111.8 | 111.4, 113.1, 111.8 |
| coherence at 20%, command of A29, 1–5 and 15–30 Hz | 0.44–0.69, 0.13–0.38 | 0.39†, 0.20 | 0.39†, 0.20 |
| the same, slow part of the command 1.25 times deeper | 0.44–0.69, 0.13–0.38 | 0.47, 0.20 | 0.47, 0.20 |

Of the 36 lines of section 41.7 that have a range of people, 31 are inside in both. The five outside are the same: in the hold at 10%, the coherence of the SOL (0.114, people from 0.21) and of the GM (0.234, from 0.30); in the hold at 50%, the variation of the intervals of the SOL (0.099, from 0.126) and of the GL (0.104, from 0.125), and the rate of the SOL, **11.4 spikes/s against 12.5 in the base,** with the fastest person at 10.4 (issue #268).

| measure | people: median (quartiles) | base | version 5 |
|---|---|---|---|
| threshold of the H reflex over that of the M wave, 50 and 2000 µs | 0.80, 0.39 | 0.70 (0.68–0.71), 0.38 (0.36–0.38) | 0.70 (0.68–0.74), 0.38 (0.36–0.41) |
| chronaxies of the M wave and of the H reflex (µs) | 575 (471–635), 1116 (815–1274) | 512 (509–516), 1014 (1013–1019) | 512 (504–525), 1013 (1007–1027) |
| Hmax/Mmax, 50 to 2000 µs | 0.47 to 0.54 | 0.49 to 0.51; inside at 8 of 8 | 0.55 to 0.61; inside at 8 of 8 |
| M wave at Hmax (% of Mmax) | 7 to 22 | 2.1 to 9.9; inside at 6 of 8 | 1.9 to 15.4; inside at 5 of 8 |
| maximal M wave of the soleus (mV) | 7.6 to 16.9 | 16.0 (14.4–18.3) | 16.0 (14.4–18.2) |
| growth with the current at 1 ms (section 14.8): *I*₅₀/*I*₁₀, *I*₉₀/*I*₁₀, and the H reflex at *I*₅₀ over Hmax | 1.27–1.48, 1.60–2.55, 0.45–0.65 | 1.12† (1.11–1.16), 1.37† (1.34–1.43), 0.89† (0.86–0.94) | 1.28 (1.27–1.34), 1.63 (1.56–1.78), 0.70† (0.62–0.71) |
| fall of the H reflex at 0.1, 0.2, 0.3125 and 0.5 Hz (%) | 0, 2, 8, 24 | 1 (0–3), 6 (5–6), 12 (11–13), 24 (19–25) | 1 (0–2), 7 (4–7), 15 (10–17), 24 (24–25) |
| the same at 1, 2 and 5 Hz | 57, 68, 70 | 47 (45–47), 67 (63–71), 82 (79–86) | 47 (43–48), 63 (62–70), 80 (78–83) |
| F wave of the SOL: persistence; amplitude (µV) | 0.86 and 0.83; 370 ± 169 and 350 ± 120 | 0.84 (0.83–0.86); 175† (170–175) | 0.84 (0.84–0.85); 203 (202–219) |
| the same, TA | 0.32 and 0.33; 143 ± 98 and 165 ± 60 | 0.33; 103 to 105 | 0.33; 103 to 105 |
| posterior root reflex: maximum over Mmax | 0.64 (0.52–0.74) | 0.52 (0.50–0.58) | 0.62 (0.59–0.68) |
| its chronaxie (µs); threshold at 50 µs over that at 1000 | 320 (279–354); 6.19 (5.48–6.76) | 346 (344–346); 6.26 (6.26–6.27) | 343 (343–346); 6.25 (6.25–6.27) |
| second posterior root reflex over the first, SOL, at 25, 50, 200 and 400 ms | 0.01 (to 0.06), 0.02 (0.01–0.13), 0.64 (0.47–0.84), 0.52 (0.35–0.73) | 0.10† (0.10–0.14), 0.01 (0.01–0.01), 0.79 (0.73–0.79), 0.78† (0.77–0.81) | 0.13† (0.12–0.14), 0.01 (0.01–0.01), 0.84 (0.78–0.84), 0.84† (0.79–0.85) |
| the same, TA | 0.15 (0.07–0.17), 0.18 (0.09–0.24), 0.60 (0.44–0.81), 0.45 (0.35–0.68) | 0.12 (0.11–0.17), 0.65† (0.61–0.70), 0.90† (0.77–0.90), 0.89† (0.85–0.90) | 0.15 (0.12–0.17), 0.55† (0.54–0.56), 0.90† (0.72–0.98), 0.91† (0.74–0.98) |
| reciprocal inhibition: reflex over the test at 2, 3, 4 and 5 ms | 0.85, 0.85, 0.88, 0.89 | 0.81 (0.66–0.84), 0.90 (0.84–0.96), 0.93 (0.86–0.97), 0.94 (0.89–1.00) | 0.77 (0.69–0.84), 0.87 (0.84–0.88), 0.90 (0.86–0.94), 0.92 (0.91–0.95) |
| strength of the pulse, times the motor threshold, where the reciprocal inhibition begins; where it stops growing | near 0.6; 1.25 or more | 0.30†; 0.35† | 0.40†; 0.45† |
| recurrent inhibition, units that fire again; Ib inhibition, reflex over the test | 6 to 87% of the first; 0.89 | 0 to 2% of the first; 1.00 | 0 to 2% of the first; 1.00 |

- **The threshold of the H reflex, Hmax/Mmax and the M wave at Hmax** have the lowest and the highest median of the eight widths, and how many are inside. The other lines have the median and, in parentheses, the lowest and the highest seed.
- **The maximal M wave of the soleus** is inside in the median, and one of the five seeds, 18.2 mV, is above people.
- **The strength of the pulse in the reciprocal inhibition** is from section 45.4: the mean of seeds 1 to 5, and version 3 as it is published in the column of the base. In people it begins near 0.6 in one person of Crone et al. (1987) and by the line of the twelve of Schieppati et al. (1990); above the motor threshold there is only that one person (section 45.7). Issue #270 looks for the correction.
- **In the train at 1 Hz with a first reflex of 19% of Mmax** there is no current for it in two of the three seeds: at the smallest current of the curve the reflex already has 22 and 21% of Mmax. So that line of section 37.12 is not in the table.
- **The range of people of the reflex gain was corrected on 2027-01-01**, here and in the tables of sections 37.10 and 37.12: 4.9 to 17.1 N·m·s/rad, median 7.5, and not 8.2 to 19.6, median 10.9. Both come from the data of van 't Veld et al. (2021a), 10 people at −5 N·m.
  The old one was measured without taking the mean of the torque out first, which adds to the gain (section 25.6). The gain of the model and the range of the stiffness were already without that error. With either range, versions 2, 3 and 5
  of the profile are below every person, and, counted again by program in the seeds 6 to 10, none of the 129 lines changes side: 96 are inside in the base and 105 in version 5.

**What is not known yet.** Only the lines that changed side were measured at half the step; the set that fits with the afferents on was not searched; and the gate has not been run on this version.

**The public scenarios made again on version 5 (issue #194, 2027-01-01).** Nine have a command found for it in the runs of this section. Each one keeps its task, takes every other value from `ankle-5` and lost the calibration of its own that it had. Every descending axon now stays at or below the 100 spikes/s that one is known to keep up (section 26.4): seven of the nine were above.
The highest rate is that of the command, and the level is what was measured with the seeds of the last column.

| scenario | axons of each tract | highest rate of an axon (spikes/s): 4.14.0, now | level measured | seeds |
|---|---:|---:|---|---|
| A16 `constant-command-triceps-5-mvc` | 1800 | 74.9, 15.2 | 4.9% of the maximal torque of the model | 6 to 10 |
| A17 `constant-command-triceps-10-mvc` | 1800 | 86.4, 19.0 | 9.9% | 6 to 10 |
| A18 `constant-command-triceps-20-mvc` | 1800 | 103.8, 24.8 | 19.8% | 6 to 10 |
| A19 `maximal-contraction-ta` | 1800 | 400, 100 | 27.1 N·m, every motoneuron fires | 1 to 5 |
| A20 `delta-f-ta` | 1800 | 197.5, 27.9 | 5.5 N·m at the peak, 20% | 1 to 10 |
| A22 `trapezoid-triceps` | 1800 | 144.0, 29.1 | 28.8% on the plateau | 6 to 10 |
| A29 `coherence-ta-20-mvc` | 1800 | 240.1, 32.1 | 19.8% | 1 to 5 |
| A41 `maximal-contraction-triceps` | 1800 | 300, 100 | 119.4 to 119.7 N·m, above the 89 to 114 of people; every motoneuron fires | 6 to 10 |
| A42 `coherence-triceps-30-mvc-noise` | 1800 | 139.7, 29.1 | 30.1% | 6 to 10 |

- **The sensory fibres are off in the nine,** as in the lines above, and the description of each one says so. What version 5 loses with them on is in the table of the afferents above.
- **The command of a level was searched with seed 1.** In A16 to A18 and A22 it is a constant rate, or the height of the trapezoid. In the other three it is a factor on the series of rates of release 4.14.0: 0.207 in A20, after taking out its base of 62.5 spikes/s, 0.1333 in A29 and 0.208 in A42.
- **Every command starts from 0,** because of the persistent currents of the profile (section 37.9).
- **In A29 the slow part of the command is 1.25 times as deep** as in release 4.14.0, chosen with version 3 (section 37.10).
- **The gate does not change.** It keeps the changes that made its scenarios as release 4.14.0 had them, in `python/gate/tasks/`, and builds them with version 3.
- **Release 4.14.0 has the nine with their former values,** and a copy of one keeps the values it was made with.

**Six more, of the nerve and of the roots.** They are at rest, with the Ia fibres on and no descending command, so there was no command to find: only the current of the pulse was set again, in four of them. Everything else is that of `ankle-5`, with the depression of the Ia synapses on in the six.

| scenario | pulse (mA): 4.14.0, now | what it gives now | seeds |
|---|---:|---|---|
| B12 `h-reflex-m-wave` | 12, kept | Hmax/Mmax from 0.59 to 0.67, with the M wave at 2.0 to 4.0% of Mmax there. At 12 mA and seed 1, 5.17 mV of M wave and 7.70 of H reflex | 1 to 5 |
| B13 `h-reflex-depression` | 5.55, 5.75 | a first reflex of 0.46 to 0.58 of Hmax, with no M wave, and a fall of 38 to 46% at 1 Hz (median of pulses 2 to 10) | 1 to 5 |
| B14 `posterior-root-reflexes` | 5.8, 6 | a reflex of the soleus of 5.52 to 6.10 mV and, 50 ms later, one of 0.06 to 0.07 mV with no motoneuron firing. The second one of the TA is 0.53 to 0.69 of the first | 1 to 5 |
| B15 `m-wave-supramaximal` | 25, 30 | a CMAP of 11.43, 10.74 and 8.72 mV and a twitch of 446 to 447 N | 1 to 3 |
| B16 `m-wave-motoneuron-loss` | 25, 30 | a CMAP of 9.83 to 9.91 mV and a twitch of 425 N, with half the motoneurons | 1 to 3 |
| B17 `h-reflex-spasticity` | 12, kept | Hmax/Mmax 0.77, against 0.59 in B12, with the Ia synapses at 720 nS | 1 |

- **The supramaximal pulse needs 30 mA.** With the wider thresholds of version 5 the last motor axon of the soleus fires at 24 to 25.5 mA in seeds 1 to 5. At 25 mA one axon of seed 1 does not fire.
- **The second root reflex of the soleus at 50 ms is now that of people** and the one of the TA is not, as in the table above. The former B14 had the slow potassium current of the original program in the soleus, and the stronger one of the profile is what deepens the second reflex at this interval (section 37.2).
- **The twitch of B15 is 446 N and was 1027,** because the six take the twitch tensions of the profile. It was not compared with people.
- **B15 and B16 came from B11 and now come from B12,** as B17, each with what its lesson is about and nothing else.
- **The examples `ib_strength.py` and `reciprocal_strength.py` keep the former B14,** with which the numbers of sections 45.4 to 45.6 were made.

**Two more, a light contraction and the position task, with the Ia fibres on.** Their commands were searched with seed 1, as a factor on the command of release 4.14.0.

| scenario | axons of the tract | highest rate of an axon (spikes/s): 4.14.0, now | what it gives now | seeds |
|---|---:|---:|---|---|
| E18 `ankle-perturbations` | 1800 | 69.0, 14.3 | a mean torque of −7.01 N·m, that of E8 (−7.03); stiffness 21.4 (20.1 to 25.7) N·m/rad and reflex gain −1.5 (−1.6 to −1.2) N·m·s/rad | 1 to 5 |
| G13 `position-task-ageing` | 1800 | 68.1, 16.6 | a mean angle of −0.15°, for the −0.12° of G4; the SD of the angle from 4 to 10 s, below 20 Hz, 0.027° (0.023 to 0.032) | 1 to 5 |

- **E18 is farther from people than before.** Version 1 gave 25.2 and 4.0, and the people have 66.2 to 96.4 and 4.9 to 17.1, with the mean of the torque taken out (section 25.6). The stiffness and the reflex gain stay outside the validity of the model (section 25.7).
- **In G13 the increase with age stays, and the angle fluctuates less than in release 4.14.0.** The same task without the changes of age, searched in the same way, has an SD of 0.012° (0.007 to 0.016) at 15.8 spikes/s, so the old ankle has 2.2 times that of the young one. In section 35 it was 0.092 against 0.056°, with the published parameters. Why both fell was not looked into.
- **The slow input of G13 adds nothing to its SD,** which is 0.028° without it. The loss, the reinnervation and the persistent currents at 0.54 were not taken apart.

**The last two, the ageing of the triceps surae and of the tibialis anterior.** They keep the changes of age of section 35. Each command was found for the maximal torque of the old ankle, searched again with every unit that is left firing, and the sensory fibres are off.

| scenario | axons of the tract | highest rate of an axon (spikes/s): 4.14.0, now | what it gives now | seeds |
|---|---:|---:|---|---|
| A23 `force-variability-triceps-5-mvc-ageing` | 1800 | 72.8, 13.0 | 4.9 to 5.0% of 49.7 N·m; the CV of the torque from 3 to 7.8 s, 2.12% (1.92 to 2.21) | 1 to 5 |
| A24 `delta-f-ta-ageing` | 1800 | 132.5, 19.5 | a peak of 19.0 to 20.5% of 10.6 N·m; ΔF 2.24 (2.11 to 2.29) spikes/s over 81 to 97 units | 1 to 5 |

- **The maximal torque of the old ankle** is 42% of that of the young one in the triceps surae (49.7 of 119.6 N·m) and 39% in the tibialis anterior (10.6 of 27.1 N·m). The units lost are the largest, and so the strongest.
- **In A23 the torque fluctuates 4.6 times as much as in the young model, and in people 1.44 times.** The same task without the changes of age, at 5% of its own maximum and 15.2 spikes/s, has a CV of 0.46% (0.43 to 0.53). The people of Tracy (2007, the abstract) have 1.78% in the older adults and 1.24% in the young. So the old model is a little above its people, and the young one is well below. With the former parameters, each at 5% of its own maximum, the CVs were 3.28 and 1.18%, a ratio of 2.78 (section 46.4). The 1.59 of section 35 is of two models at different levels.
- **Most of that increase is not of the slow input.** Without it the CV is 1.94% (1.84 to 2.00), 4.3 times that of the young. Its depth, 0.0055, was fitted in section 35 to the ratio of Tracy and was not fitted again: no depth brings the ratio down to that of people. The loss, the reinnervation and the persistent currents at 0.54 were not taken apart.
- **In A24 ΔF falls with age, as in people, and by less.** It is 2.77 spikes/s in A20 and 2.24 here, 19% lower, where the medians of the participants of OSF 3maut are 4.24 and 2.29, 46% lower. In release 4.14.0 it was zero in both, because the calibration of then left the persistent current of the dendrite off.
- **Every calibrated public scenario is now on version 5 of the profile, but B11,** `h-reflex-m-wave-published-ia`, which stays as it was, to compare.

## 42. The protocol of the gate of the ankle, and the data already used (issue #190)

On a date still to be set, after the release of 4.14.0 (the notes of 2026-12-27 in section 42.5), one frozen model of the ankle
is compared with data that took no part in its tuning (issue #187). This section says beforehand which data are still new, what is measured, against which people, and
what counts as a hit. The gate ran on 2026-12-30, on the tag `v4.14.0`, and its result is the last note of section 42.5. The list and the rules of the second gate, which did not run yet, are in section 42.6. The date of this section is that of the commit that put it on `master`. No number of ReMoto was
computed for it, and none is given here.

### 42.1 The data already used

One row per source, a public dataset or an article, with its class:

- **tuned:** a value of a scenario, of the profile or of the original program was chosen with it, or it
  guides a calibration that is planned (issues #186, #188, #196, #197, #200, #201, #202 and #270);
- **compared:** the validity matrix, these notes or an issue compares the model with a number of it;
- **never used:** neither of the two. The fourth column says when it was only downloaded and described.

The class belongs to the whole source, and the strongest one wins. A source that has, or may have, the
same people as a used one takes the class of that one. Other people from the same laboratory are allowed,
and the row says it. "Matrix" is [the validity matrix](../../MODEL-NOTES.md#the-validity-matrix), the
names in code letters are the records of `datasets/`, and A19, B12 and the like are the codes of the
scenarios.

| Source | People, or animals, and muscle | Measures | Where the project used it | Class |
|---|---|---|---|---|
| OSF 3maut (2026), `osf-3maut` | 79 people, 29 young, 26 old and 24 very old; TA | ΔF, peak rate, rate at recruitment, maximal torque | matrix; section 17; A24; it guides #186 | tuned |
| Hug et al. (2021, J Appl Physiol), `hug2021jap` | 17 people; SOL, MG, LG | recruitment thresholds, rates, ISI CV, coherence, force SD, surface MUAPs | matrix; sections 11, 15, 21.3 and 38 to 41; the `gKQ` of A22 (#161); the commands of A28 and A42 | tuned |
| Zicher et al. (2025), `zicher2025` | 7 men; TA | coherence of the units and with the EEG, force CV, rate, CoV | matrix; section 26; the command of A29 | tuned |
| Watanabe et al. (2013) | people of its experiment; plantar flexors | torque SD and CV at 10 to 80% MVC, slope | matrix; section 16; the commands of the 2013 study, from the model of the same article, in A14 and A15 | tuned |
| Caillet et al. (2023), `caillet2023` | 6 people; TA | recruitment thresholds, rates, surface MUAPs | matrix; sections 15 and 21.3; tests of the decomposition | compared |
| Avrillon et al. (2024), `avrillon2024` | 8 people; TA (and vastus lateralis) | recruitment thresholds, rates; the raw EMG of S1 | matrix; sections 15 and 33; tests of the decomposition | compared |
| Orssatto et al. (2021), `orssatto2021` | 42 people, 17 young and 25 old; SOL, TA | ΔF, peak rate, maximal torque | the criteria of ΔF in pyremoto; section 2.1 names its ΔF and rates beside A20 | compared |
| Kallio et al. (2013) | people; SOL | rates up to the maximal contraction | matrix; sections 2.1, 15.3, 23.8 and 23.10; A21 and A41; the ceiling of the `gKQ` of A22 (#161) | tuned |
| Rubinstein and Kamen (2005) | people; TA | rate at the maximal contraction | matrix; sections 23.6 and 23.7; the exponent of `tractSizeWeight` of A19 (#159) | tuned |
| Van Cutsem et al. (1997) | people; TA | rates in a ramp to the maximal contraction | matrix; sections 23.6 and 23.7; the same exponent | tuned |
| Hali, Zero and Rice (2020) | 10 men; SOL and the gastrocnemii | rates at the maximal contraction; variation of the intervals at 25 to 100% MVC | section 23.8; the variation guides #202, and no value of it was used yet | tuned |
| De Luca and Hostage (2010) | people; TA | recruitment range | section 23.6 | compared |
| Datta, Farmer and Stephens (1991) | people; MG and others | short-term synchrony | section 21.4 | compared |
| Caillet et al. (2022), `caillet2022` | 4 recordings of GM and TA, three of them from Hug | discharges, a rebuilt pool | only downloaded and described; the three recordings may be of people of `hug2021jap`, so it takes the class of that source | tuned |
| Grison et al. (2025), `grison2025` | 1 person; TA | raw EMG at 10 levels of force | only downloaded and described; section 33 names it as an open dataset | never used |
| Popesco et al. (2026), caffeine, `popesco2026a` | 24 people, 20 with units of the soleus; SOL, GM, TA | ΔF, brace height, peak rate | only downloaded and described; no comparison was found in the notes, the changelog, the code or #96. A reserve of the gate (section 42.2). Measures 15 and 16 of section 42.6 | never used |
| Popesco et al. (2026), cramps, `popesco2026b` | 26 people; SOL, GM | ΔF, sustained discharges | only downloaded and described; people may be those of `popesco2026a`, so the two count as one study | never used |
| McNeil et al. (2005) | young, old and very old men; TA | number of motor units, strength | matrix; section 35; the loss of 40% of A23, A24 and `position-task-ageing` | tuned |
| Dalton et al. (2008) | people of about 75 years; SOL | number of motor units | section 35; the reason of the loss in the soleus of the same three | tuned |
| Tracy (2007) | young and old adults; plantar flexors and dorsiflexors | CV of the torque | matrix; section 35; the slow input of the ageing variant | tuned |
| Castronovo et al. (2018) | young and old adults; TA | common input, steadiness | section 35; the same slow input | tuned |
| Krenn, Gordineer and Stokic (2026), `krenn2026` | 12 people; SOL and others | H and M waves and posterior root reflexes against the width of the pulse | matrix; sections 14 and 14.2 to 14.4; the thresholds and the Ia gain of B12 and of the profile | tuned |
| Krenn et al., OSF ykhmj, `osf-ykhmj` | the same 12 people; SOL, TA | posterior root reflexes by pairs of pulses | matrix; sections 14.4 and 14.5; B14 | tuned |
| McComas, de Bruin and Fu (2018); McComas et al. (1979) | 16 relaxed people, and those of the 1979 study (its abstract); SOL | the H reflex against the fraction of the Ia fibres that fire; the Ia EPSPs that fire a motoneuron | matrix; section 14.6 | compared |
| Ceñal Cisneros et al. (2026) | 21 people; SOL | depression of the H reflex from 0.1 to 5 Hz | matrix; section 14.1; the synaptic depression of B13 and of the profile | tuned |
| Floeter and Kohn (1997) | 8 people; SOL | depression of the H reflex by trains at 1 Hz, two sizes of the reflex | matrix; sections 14.1 and 14.7; until 2026-12-25 through the thesis that described the original program | tuned |
| Özyurt et al. (2020); Field-Fote, Brown and Lindley (2006); Stein et al. (2007) | 10 and 11, 7 and 12 people; SOL | depression of the H reflex by pairs of pulses 1 to 5 s apart; the intervals below 1 s of the first and the third were left out | matrix; section 14.7 | compared |
| Lagerquist and Collins (2008) | 12 people; SOL | Hmax/Mmax against the width | section 14.2 | compared |
| Mogyoros, Kiernan and Burke (1996) | people; median nerve | strength–duration time constants | section 14.2, the two time constants of `nerveStimulus` | tuned |
| Fisher (1978) | people; SOL, TA | persistence, amplitude and latency of the F wave | matrix; sections 20 and 37.3; `recurrentDischarge` of B11 and of the profile | tuned |
| Liu et al. (2020) | healthy controls; SOL, TA | persistence, amplitude and latency of the F wave | matrix; sections 20 and 37.3; `recurrentDischarge` of the TA | tuned |
| Kimura et al. (1984); Thomas et al. (2002); Guiloff and Modarres-Sadeghi (1991); Espiritu, Lin and Burke (2003); Schiller and Stålberg (1978) | people; mostly muscles of the hand | share of the units that back-fire, F responses | section 20, for the order of magnitude of `recurrentDischarge` | compared |
| Simon et al. (2015) | 22 controls; SOL, TA | maximal M wave | matrix; B11 | compared |
| Howells et al. (2012) and (2013) | 10 people; median nerve | excitability of the axon, temperature | matrix; sections 13 and 29; the parameters of the node of Ranvier | tuned |
| Kiernan et al. (2000) and (2001) | people; median nerve | threshold tracking, refractory period, temperature | sections 13 and 29 | compared |
| Hales, Lin and Bostock (2004) | 9 people; motor axons | variation of the threshold of an axon | section 31.1; the option `thresholdFluctuation` is off in every scenario | compared |
| Halar et al. (1980) | people; tibial and sural nerves | velocity against temperature | section 13; the slopes of `Temperature` | tuned |
| Todnem et al. (1989) | people; median nerve and others | velocity against temperature | section 13 | compared |
| Kong, Lesser and Gozani (2009) | 29 people; nerves of the leg | variation between sessions | section 18, the error of an exam in the inference | compared |
| van 't Veld et al. (2021a), `vantveld2021a` | 10 people; ankle | intrinsic stiffness, reflex gain | matrix; sections 25 and 25.7; the angle of `legacy-ankle-perturbations`; it was the rule of the search of #188, which found no combination | tuned |
| van 't Veld et al. (2021b), `vantveld2021b` | 10 people, which may be those of the row above; SOL, MG, LG | M1 and M2 on ramp-and-hold stretches | matrix; sections 25 and 25.7; it was in the rule of #188 | tuned |
| Wallace, Ross and Thomas (2012) | 14 people with a spinal cord injury; SOL | frequency of the clonus | matrix; sections 28 and 28.1 | compared |
| Hidler and Rymer (1999) and (2000); Beres-Jones et al. (2003) | people with a spinal cord injury; SOL | clonus against the load, its mechanism | section 28 | compared |
| Vandervoort and McComas (1983); Sale et al. (1982) | people; SOL, gastrocnemius | evoked twitch: contraction and relaxation times | sections 28 and 28.1, for the twitches of the clonus. People of the first are in the thesis of Vandervoort (1984), below, which guides #200 | tuned |
| Shields (2002) | people with a spinal cord injury; SOL | evoked twitch | section 28.1 | compared |
| Takahashi et al. (2024), `takahashi2024` | 22 people; quiet standing | co-activation, sway | only downloaded and described; section 25 says that it was not compared | never used |
| Bradford et al. (2023), `bradford2023` | 6 people; TA | maximal and isokinetic torque, torque CV, EMG by fine wires | matrix; sections 23 to 23.7; A19 | compared |
| Stafilidis and Sickinger (2019) | 14 men; plantar flexors | maximal torque at two angles | matrix; sections 23.8 to 23.12 and 37.2; the 38 N/cm² of A41 were chosen for it | tuned |
| Maganaris et al. (2001) | 6 men; SOL, TA | maximal torque and force of the soleus | matrix; sections 23.11 and 23.12 | compared |
| Maganaris et al. (1999); Maganaris (2000) | men; TA | moment arm at rest and at the maximal contraction | sections 23.6 and 23.11 | compared |
| Morse et al. (2005) | 12 young men; plantar flexors | maximal torque at 20° of dorsiflexion | matrix; sections 23.11 and 23.12 | compared |
| Klein et al. (1996) | cadavers; muscles of the ankle | moment arms | sections 23.10 to 23.12, the share of the triceps surae in the torque that chose the 38 N/cm² | tuned |
| Cresswell et al. (1995); Avancini et al. (2015) | people; plantar flexors | share of the triceps surae in the torque | section 23.9 | compared |
| McCullough et al. (2011) | 5 cadaver feet | moment arm of the Achilles tendon | section 23.9 | compared |
| Persad et al. (2024) | a systematic review; human muscles | specific tension | sections 23.10 and 23.11; the range around the 38 N/cm² of A41 | tuned |
| Arnold et al. (2010); Ward et al. (2009) | a model of the leg made from 21 cadavers; the same cadavers | maximal forces, architecture | matrix; sections 23.6 to 23.12; the forces of the Hill muscle and the twitches of A19, A22 and the profile | tuned |
| Delp et al. (1990); Rajagopal et al. (2016); Dygut and Piwowar (2024) | models of the leg | shares of the maximal force | sections 23.6 and 23.9 | compared |
| AnkleImage (Zhang et al., 2024), `ankleimage2024` | 10 people; TA, SOL, MG, LG | torque and EMG against the angle | matrix; section 23.6: the files do not hold the maximal contractions, so no number was compared | compared |
| Crouzier et al., `crouzier` | 20 people; SOL, MG, LG | EMG of each muscle in % of the maximum | matrix; sections 23 and 23.5 | compared |
| de Freitas and Kohn (2024), `defreitas2024` | 20 people; SOL, MG, LG, TA | median frequency, surface MUAPs and their amplitude, RMS of the EMG | matrix; sections 21 and 21.6; the `DUR_EMG` × 1.4 of the TA of the profile (section 37.9); the amplitudes of the MUAP of the profile were kept against it (#217) | tuned |
| Cardoso de Oliveira (2021); Cardoso de Oliveira et al. (2022) | people of the dissertation and of the article; ankle | MUAP factors, frequency of the EMG, demyelination | matrix; sections 16 and 21; the MUAPs of the ReMoto_AIDP scenarios, of B11 and of the profile | tuned |
| De Luca and Merletti (1988); De Luca et al. (2012); Germer et al. (2021); Koh and Grabiner (1993); Perry et al. (1981); Raiteri et al. (2015); Vieira et al. (2017); Farina et al. (2004) | people; muscles of the leg | crosstalk | matrix; section 32; the crosstalk option takes no default from them | compared |
| Bashford et al. (2020) | people with ALS or with benign fasciculations; gastrocnemius and biceps | rate of the fasciculations | matrix; section 30: the `fasciculationRate` of its run; the option is off in every scenario | tuned |
| Kleine et al. (2008) and (2012) | people with ALS or with benign fasciculations; gastrocnemius and others | intervals of the fasciculations, their F response | matrix; section 30 | compared |
| Tamborska et al. (2020); Conradi et al. (1982); Roth (1982) and (1984) | people with ALS and controls | fasciculations and where they start | section 30 | compared |
| Zhou, Li and Rymer (2012); Boulay et al. (2025) | people; muscles of the hand and the TA | the area of an epoch that the MUNIX asks for | matrix; section 31.2 | compared |
| Carleton and Brown (1979); Hansen and Ballantyne (1978); Wang and Delwaide (1998) | people with ALS and controls | size of the units after a loss | section 19 | compared |
| Mercan et al. (2025), with the guidelines of 2010 and 2021 | people with a neuropathy | criteria of a conduction block | section 27 | compared |
| Zengel et al. (1985) | cat, motoneurons of the MG | membrane time constant, input resistance | matrix; the motoneurons of the original program | tuned |
| Burke et al. (1973) | cat, units of the MG | twitch, fatigue | matrix; section 24; the fatigue option and `legacy-fatigue-mg` | tuned |
| Rafuse, Gordon and Orozco (1992) | cat | size of the units after a partial denervation | section 19, the rule of the reinnervation | tuned |
| Getz, Cooke and Lehman (1998) | muscle fibres of animals | short-range stiffness | sections 25.1 and 25.7, the values of `hillShortRangeStiffness` | tuned |
| Gogan et al. (1984) | cat motoneurons | delay of the recurrent discharge | section 20 | tuned |
| Varela et al. (1997) | rat cortex | two depressions of a synapse | section 14.5, the form of the fast depression | tuned |
| Blum et al. (2017), `blum2017` | cat, 12 Ia afferents | rate against length, velocity and force | matrix; section 22; `legacy-spindle-ramp-stretch` | compared |
| Blum et al. (2020), `blum2020` | rat, 20 Ia afferents | history of the stretch | matrix; section 22 | compared |
| Turner, Pasquereau and DeLong (2026), `turner2026` | two macaques, 97 pyramidal tract neurons | order of the gamma process of the intervals | matrix; section 26 | compared |
| Cisi (2007); Cisi and Kohn (2008); Watanabe and Kohn (2015); Elias et al. (2012) and (2014) | — | the original program, its configurations and its later versions | the equations and the parameters of the original program and of the options of the engine | tuned |
| Fleshman, Segev and Burke (1988); Destexhe et al. (1994); Destexhe (1997); Lytton (1996); Capek and Esplin (1977); Kohn et al. (1995); Heckman et al. (2009) | — | motoneurons and synapses | the equations and the parameters of the original program and of the options of the engine | tuned |
| Houk and Simon (1967) | cat, the soleus | step response of the Golgi tendon organ | section 44, the unit of time of the filter; its constants from a secondary source | tuned |
| Mileusnic et al. (2006); Prochazka (1999); Crago (1982); Lin and Crago (2002); Cheng (2000) | — | spindle, tendon organ and muscle | the equations and the parameters of the original program and of the options of the engine | tuned |
| Thelen (2003) | —, the parameters of a model, for young and for older adults; muscles of the ankle | force of the muscle while it lengthens, over the isometric one | matrix; section 7: the equations of the Hill muscle are compared with two of its parameters | compared |
| Raikova and Aladjov (2002); Menegaldo et al. (2004); Maurer and Peterka (2005); Potvin and Fuglevand (2017); De Groote et al. (2017) | — | twitches, geometry, joint, fatigue and short-range stiffness | the equations and the parameters of the original program and of the options of the engine | tuned |
| Fuglevand et al. (1992) and (1993); Farina and Merletti (2001); Farina et al. (2008); Rosenfalck (1969); Halatsis et al. (2026); Armstrong et al. (1988); Feinstein et al. (1955); Lo Conte et al. (1994); Zhou and Rymer (2004); Hermens et al. (1992) | — | surface EMG and its MUAPs | the equations and the parameters of the original program and of the options of the engine | tuned |
| Sleutjes et al. (2023) | — | loss of motoneurons and reinnervation | the equations and the parameters of the original program and of the options of the engine | tuned |
| Goreau et al. (2024) | 37 men; SOL, MG, TA and two muscles of the thigh | ΔF, peak rate, recruitment threshold | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5). The laboratory of `hug2021jap`; nothing says that people are shared | compared |
| Fernandes et al. (2023) | 13 runners with no injury; SOL, MG, LG | rate and its variation, torque CV | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5). Two authors of `orssatto2021`; nothing says that people are shared | compared |
| Ugliara et al. (2026) | 21 people; TA | ΔF, peak rate, recruitment threshold, brace height | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5); and a reserve, the brace height, not compared. Two authors of `orssatto2021`; nothing says that people are shared | compared |
| Raiteri et al. (2026), Sci Rep | 13 and 14 people; dorsiflexors | torque CV | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5) | compared |
| Raiteri et al. (2026), Exp Physiol | 17 people; TA | rate and its variation | found for the list and not chosen: only means with the three kinds of contraction together, and files of 16 GB, not downloaded | never used |
| Mazzocchio et al. (2001) | 40 people; SOL | sizes of the M wave and of the H reflex against the current | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5) | compared |
| Ota and Sasaki (2023) | 10 men; plantar flexors | twitch | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5). The university of `takahashi2024`, another group | compared |
| Hofstoetter et al. (2019) | 10 people; SOL | H reflex by pairs of pulses | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5) | compared |
| Pandey et al. (2024) | 784 people, 305 of 18 to 35 years; SOL | latency of the H reflex | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5) | compared |
| Fujio et al. (2016) | 12 men; SOL, TA | latency of the stretch reflex | matrix; section 42.2, the list of the gate, compared on 2026-12-30 (section 42.5). The laboratory of `takahashi2024`, eight years before | compared |
| Hamard et al. (2023) | 21 men; MG, LG | rate, common input | section 42.2, a reserve of the gate, and still one in section 42.6. The laboratory of `hug2021jap`, and none of the codes of its participants | never used |
| Contreras-Hernandez et al. (2024) | 25 people; SOL, MG, LG | rate and variation of the intervals | section 42.2, a reserve of the gate; measures 13 and 14 of section 42.6 | never used |
| Inglis et al. (2017) | 20 men and 18 women; TA | twitch | section 42.2, a reserve of the gate; measure 19 of section 42.6 | never used |
| Almokdad et al. (2023) | 37 people; TA | number of motor units, CMAP | section 42.2, a reserve of the gate | never used |
| Arora et al. (2026), with the sample of data of its repository, `kelvinejones/CMAP-Scan-MUNE-Algorithms` | 9 healthy people of one centre, 23 to 75 years; TA and hand | CMAP scans in two visits, and the number of motor units by several algorithms | closed since 2026-12-31 by the rule of the reserves of the gate (section 42.5, the note of that day). On 2027-01-02 the maintainer allowed the scans of the TA to be opened for measure 25 of section 42.6, after its rule was written. The rule refused them by the age, before any value was calculated | never used |
| Brietzke et al. (2026) | 30 people; SOL | V wave, Hmax/Mmax | section 42.2, a reserve of the gate; measure 21 of section 42.6. One author worked with the laboratory of the original program; nothing says that people are shared | never used |
| Unger et al. (2019) | 18 people; TA | Hmax/Mmax | section 42.2, a reserve of the gate, and still one in section 42.6 | never used |
| Reynolds et al. (2024) | 40 people; ankle | intrinsic stiffness, standing | section 42.2, a reserve of the gate, and still one in section 42.6 | never used |
| Thompson et al. (2019) | 9 people; SOL | size of the stretch reflex, standing | section 42.2, a reserve of the gate; measure 24 of section 42.6 | never used |
| Borzuola et al. (2023) | 17 people, 6 of them women; TA | recruitment threshold and rate of the units, trapezoids to 35, 50 and 70% | measure 17 of section 42.6, and a reserve there | never used |
| Mazara et al. (2018) | 12 men; plantar flexors | CV of the torque and of the rate | measure 18 of section 42.6 | never used |
| Zoughaib et al. (2026) | 18 people, 3 of them women; triceps surae | twitch before and after potentiation | measure 20 of section 42.6 | never used |
| Tallent et al. (2012) | 20 men; TA | Hmax/Mmax and the response to a magnetic pulse, in a contraction, on three days | measure 22 of section 42.6 | never used |
| Racinais and Cresswell (2013) | 14 people, 7 of them women; SOL, MG | Hmax/Mmax at two temperatures | measure 23 of section 42.6 | never used |
| Grosprêtre et al. (2016) | 12 people; SOL | H reflex in contractions | a reserve of section 42.6 | never used |
| Alvarado-Navarrete et al. (2023) | 19 people; SOL | depression of the H reflex in trains of 10 Hz | a reserve of section 42.6 | never used |
| Horslen et al. (2018) | 40 people; SOL, standing | latency and size of the stretch reflex | read for section 42.6 and not chosen: its latency repeats measure 12. The window of measure 24 comes from it | never used |
| Brownson-Smith et al. (2025); Bontemps et al., figshare 30385303 | 25 women; 18 people | H reflex; rates of the TA | candidates of issue #190 that did not enter the list | never used |
| Rossato et al. (2021), figshare 15273906 | 14 people in plantar flexion; SOL, MG, LG | trains of the motor units | never used by itself, but two of its people have the codes of two of `hug2021jap`, so it takes the class of that source | tuned |
| Orssatto et al. (2022) | the people of `orssatto2021`, by the article; SOL, TA | ΔF with a handgrip | never used by itself; it takes the class of `orssatto2021` | compared |
| Luu, Jones and Collins (2021), `luu2021` | 8 people, 7 of them men; TA | current for 30% of the maximal M wave, maximal M wave, maximal torque | read for the calibration of #202 and #200 (#205); no value used yet. One author of Almokdad et al. (2023), a reserve of the gate that counts motor units; the file with these values is from June 2017, and nothing says that people are shared | tuned |
| Mesquita et al. (2022), `mesquita2022` | 21 people; MG, SOL | ΔF, peak rate and thresholds of the MG, unit by unit; reciprocal inhibition in the EMG of the SOL | read for the calibration of #202 and for #201 (#205); no value used yet. Two authors of `orssatto2021`, one of them in two sources of the list; nothing says that people are shared | tuned |
| Inglis and Gabriel (2020) and (2021) | 24 women and 24 men, the same in both; TA | rate and variation of the intervals at 20 to 100% MVC, force CV | read for the calibration of #202 and #200 (#205); no value used yet. The laboratory of Inglis et al. (2017), a reserve of the gate, with another sample | tuned |
| Jenz et al. (2023) | 10 women and 10 men; TA, SOL, MG | rates at recruitment, peak and derecruitment, ΔF, to 30% MVC | read for the calibration of #202 (#205); no value used yet. One author of `popesco2026a`; nothing says that people are shared | tuned |
| Jenz et al. (2026), preprint | 40 women; TA | ΔF and peak rate at 30, 50 and 70% MVC | read for the calibration of #202 (#205); no value used yet. One author of `popesco2026a`; nothing says that people are shared | tuned |
| Lapole et al. (2024) | 20 men, those of an article of the same group of 2023; TA | ΔF, peak rate and thresholds at 20 and 50% MVC | read for the calibration of #202 (#205), in the preprint; no value used yet. One author of `popesco2026a` and one of `mesquita2022`; nothing says that people are shared | tuned |
| Dalton et al. (2009) | 6 young and 6 old men; SOL | rates at 25 to 100% MVC, per person; twitch of the triceps surae | read for the calibration of #202 and #200 (#205), in the copy of the laboratory; no value used yet. The laboratory of Dalton et al. (2008), above | tuned |
| Graham (2014), thesis | 9 men; MG, LG | rate and torque at the maximal contraction, per person | read for the calibration of #200 and #202 (#205); no value used yet. The university of Hali, Zero and Rice (2020) | tuned |
| Oya et al. (2009) | 4 men; SOL | recruitment range, rates at recruitment and derecruitment | read for the calibration of #202 and #200 (#205); no value used yet | tuned |
| Jesunathadas et al. (2012) | 10 people, 44 units; TA | threshold, rate and variation of the intervals, unit by unit | read for the calibration of #202 (#205); no value used yet | tuned |
| Gassel and Trojaborg (1964) | 24 people of 19 to 67 years; TA, SOL, gastrocnemius | velocity of the motor axons in the thigh, its slope with the temperature | read for the calibration of #202 (#205); no value used yet | tuned |
| Abbruzzese et al. (1985) | 32 people, the leg warmed; SOL | velocity of the Ia and of the motor axons, by segment | read for the calibration of #202 and #188 (#205); no value used yet | tuned |
| Zhu et al. (1992) | 7 of 10 people; SOL | velocity of the Ia and of the motor axons, per person | read for the calibration of #202 and #188 (#205); no value used yet | tuned |
| Borg et al. (1978) | 13 people, 120 units; short extensor of the toes | velocity of the axon by type of unit | read for the calibration of #202 (#205); no value used yet | tuned |
| Burke, Gandevia and McKeon (1983) | 10 people; SOL, tibial nerve | velocities of the Ia afferents, afferent volley of the tap and of the shock | read for the calibration of #202 and #188 (#205); no value used yet | tuned |
| Lin et al. (2002) | 11 people; SOL | strength–duration of the Ia and motor axons | read for the calibration of #202 (#205); no value used yet | tuned |
| Lanfranchi et al. (2026) | 13 men, those of Neyroud et al. (2013); SOL, MG, LG | maximal M wave | read for the calibration of #202 (#205); no value used yet. The laboratory of `popesco2026a`, with data of 2013 | tuned |
| Fidancı et al. (2023) | 30 people; TA | maximal M wave | read for the calibration of #202 (#205); no value used yet | tuned |
| Hultborn et al. (1987) | 7 people; SOL, vastus lateralis | velocity of the Ia afferents; time course of the Ib inhibition, one person | read for the calibration of #202 and #201 (#205); no value used yet | tuned |
| Lacourpaille et al. (2017), `lacourpaille2017` | 12 men and 12 women; plantar flexors | maximal torque at three angles, per person | read for the calibration of #200 (#205); no value used yet. One author of `hug2021jap` and of Goreau et al. (2024), a source of section 42.2, whose people were measured years later; nothing says that people are shared | tuned |
| Jakubowski et al. (2024), `jakubowski2024` | 17 young and 17 older people; plantar flexors | maximal torque; stiffness of the ankle, reflex included, to 30% MVC, per person | read for the calibration of #188 and #200 (#205); section 25.7, the stiffness at 5 N·m beside that of `vantveld2021a`; nothing fit | tuned |
| Kishimoto et al. (2021), `kishimoto2021` | 25 people; plantar flexors | activation, twitch and torque at ten levels, per person | read for the calibration of #200 (#205); no value used yet. Of the article, only the abstract was read | tuned |
| Hussain and Frey-Law (2016), `hussain2016` | 26 men and 27 women; plantar and dorsiflexors | maximal torque against angle and velocity | read for the calibration of #200 (#205); no value used yet | tuned |
| Yacyshyn et al. (2017) | 11 men; plantar flexors | maximal torque, activation and relaxation at three angles | read for the calibration of #200 (#205); no value used yet. One author of Dalton et al. (2008); nothing says that people are shared | tuned |
| Andreassen and Arendt-Nielsen (1987) | 3 people, 33 units; TA | twitch of single units; share of the TA in the torque, one person | read for the calibration of #200 (#205); no value used yet | tuned |
| Garnett et al. (1979) | 13 men, 57 units; MG | twitch and fatigue of single units, by type | read for the calibration of #200 (#205); no value used yet | tuned |
| Cudicio et al. (2022) | 14 people, 13 of them men; TA | maximal torque, torque CV and rates at three angles | read for the calibration of #200 and #202 (#205); no value used yet | tuned |
| Kouzaki and Shinohara (2010) | 20 young and 20 older men; plantar flexors | maximal force, force CV from 2.5 to 20% MVC | read for the calibration of #202 (#205); no value used yet | tuned |
| Crone et al. (1987) | 60 people; SOL | reciprocal inhibition at rest and in a contraction | matrix; section 45: compared at rest (#201), with nothing fit; it guides version 2 of the profile. Some of its people are those of Crone, Hultborn and Jespersen (1985) | tuned |
| Hirabayashi et al. (2018) | 20 men; SOL | reciprocal inhibition by interval, at rest and in co-contraction | matrix; section 45: compared at rest (#201), with nothing fit; it guides version 2 of the profile | tuned |
| Yamaguchi et al. (2018) | 10 people, 8 of them women; SOL | reciprocal inhibition at three intervals | read for the calibration of #201 (#205); no value used yet | tuned |
| Bussel and Pierrot-Deseilligny (1977) | 7 people; SOL | recurrent inhibition, conditioned against conditioning reflex | matrix; section 45: compared at rest (#201), with nothing fit; it guides version 2 of the profile. Some of its results were first in Pierrot-Deseilligny and Bussel (1975) | tuned |
| Yanagawa et al. (1991) | 17 people; SOL | Ib inhibition at rest and at the start of a contraction | matrix; section 45: compared at rest (#201), with nothing fit; it guides version 2 of the profile | tuned |
| Gritti and Schieppati (1989) | 4 people by strength, 9 by interval; SOL | Ib inhibition at rest by the strength of the pulse and by the interval | matrix; section 45.6: it guided the search of #215, which changed no value | tuned |
| Delwaide and Oliver (1988) | 6 people after a stroke, the side called normal; SOL | Ib inhibition by interval | matrix; section 45: compared at rest (#201), with nothing fit; it guides version 2 of the profile | tuned |
| Pascual-Valdunciel et al. (2025), `pascualvaldunciel2025` | 8 people by the article, 123 units; TA | duration of the inhibition of the TA from the tibial nerve | read for the calibration of #201 (#205); no value used yet. Two of its three tables are not described in the article, and are not to be used | tuned |
| Zhang et al. (2013) | 36 healthy people and 27 with spasticity; ankle | stiffness, viscosity and reflex gains, −20 to 20 N·m | read for the calibration of #188 (#205); section 25.7, the stiffness beside that of `vantveld2021a`; nothing fit | tuned |
| Mirbagheri et al. (2008) | 11 healthy people and 20 after a stroke; ankle | intrinsic stiffness and reflex gain by angle, at rest | read for the calibration of #188 (#205); section 25.7, the stiffness at rest beside that of `vantveld2021a`; nothing fit. One author of Zhang et al. (2013); nothing says that people are shared | tuned |
| Riemann et al. (2001) | 23 people; ankle | passive stiffness in a slow movement, at three angles, knee straight and bent | matrix; section 25.8: compared with the knee straight (#214), with nothing fit; with it no spring of the joint goes into version 2 of the profile | tuned |
| Loram, Maganaris and Lakie (2007), two articles | 10 people; ankle, the calf muscles relaxed | passive stiffness by the size of the movement | section 25.8, beside the slow stiffness at rest (#214); nothing fit | tuned |
| Hoang et al. (2005), abstract | 9 people; gastrocnemius | share of the fibre and the tendon in a passive lengthening | section 25.8, beside that of the model (#214); nothing fit | tuned |
| Tan et al. (2024) | 14 people; SOL | stretch reflex at three levels of background | read for the calibration of #188 (#205); no value used yet | tuned |
| Chen et al. (2020) | 20 healthy people and 24 with a spinal cord injury; plantar flexors | torque of the stretch reflex, passive stiffness | read for the calibration of #188 (#205); no value used yet | tuned |
| Kim et al. (2015) | 8 men with a spinal cord injury and 7 healthy men; plantar flexors | twitch | read for the calibration of #188 (#205); no value used yet | tuned |
| Curuk et al. (2026) | 33 people with a spinal cord injury, 19 of them with clonus; SOL, TA | frequency and bursts of the clonus, Hmax/Mmax | read for the calibration of #188 (#205); no value used yet. Three authors of Chen et al. (2020), so patients may be shared; one author of `popesco2026a`, and nothing says that people are shared | tuned |
| Pinniger et al. (2006) | rat; short flexor of the toes, 20 °C | decay of the tension after a stretch | read for the calibration of #188 (#205); no value used yet | tuned |
| De Groote et al. (2018) | a simulation of the knee | short-range stiffness; its 50 ms are an assumption | read for the calibration of #188 (#205); no value used yet | tuned |
| Cui et al. (2008) | 13 cats, six muscles of the leg, the soleus among them | short-range stiffness of the muscle and the tendon | section 25.7, a level of γ in the screening of #188 | tuned |
| Hu et al. (2011) | 5 people; elbow and arm | stiffness of the elbow and of the hand, against a model with the γ of Cui et al. (2008) | section 25.7, the support of that level in people | tuned |
| Jakubowski et al. (2022) | 7 people; triceps surae | stiffness of the triceps surae and of the ankle, to 30% MVC | section 25.7, the support of that level in the triceps surae. The laboratory of `jakubowski2024`; whether people are shared was not checked | tuned |
| de Vlugt et al. (2011) | 8 people; flexors of the wrist | elastic limit and stiffness of the first 40 ms of a stretch | section 25.7, the δ and the τ of the screening of #188 | tuned |
| Lin and Rymer (1993) | cat, the soleus | recovery of the stiffness after a stretch | section 25.7, the τ; only the abstract was read | tuned |
| Horslen et al. (2023) | rat, 11 skinned fibres of the soleus | recovery of the stiffness after a movement | section 25.7, against a single τ; no value used | tuned |
| Williams and Constandinou (2014) | a simulation, with constants of the cat | transfer function of the Golgi tendon organ | section 44, the unit of time of the filter | tuned |
| Macefield et al. (2003) | 10 people, 37 afferents; dorsiflexors, extensors of the toes, long peroneus | rate of the spindle afferents at rest | read for the choice of the chain fibre of the spindle (#197, section 6.1), which it does not decide; no value used | tuned |
| van Schaik (1992), thesis | 15 women and 15 men of 20 to 40 years; dorsiflexors | maximal torque, twitch and tetanus at ten angles, per person | read for the calibration of #200 (#205); no value used yet. The laboratory of Vandervoort and McComas (1983) and of Sale et al. (1982) | tuned |
| Behm (1990), thesis | 8 women and 8 men; dorsiflexors | torque against frequency and velocity, twitch, per person | read for the calibration of #200 (#205); no value used yet. The laboratory of Vandervoort and McComas (1983) and of Sale et al. (1982) | tuned |
| Vandervoort (1984), thesis | 111 people of 20 to 100 years; both directions, and SOL, MG and LG apart in 27 | maximal torque and twitch, by sex and age | read for the calibration of #200 (#205); no value used yet. It has people of Vandervoort and McComas (1983) | tuned |
| Alway (1985), thesis | 25 men; triceps surae, and SOL, MG and LG apart | twitch, maximal torque | read for the calibration of #200 (#205); no value used yet. The laboratory of Vandervoort and McComas (1983) and of Sale et al. (1982) | tuned |
| Fowles (1997), thesis | 6 men and 4 women; plantar flexors | maximal torque, activation and twitch at three angles, per person | read for the calibration of #200 (#205); no value used yet. The laboratory of Vandervoort and McComas (1983) and of Sale et al. (1982) | tuned |
| Pelletier (2009), thesis | 7 men with a spinal cord injury and 7 without; both directions | twitch at nine angles, per person | read for the calibration of #200 and #188 (#205); no value used yet | tuned |
| Rodrigues (2007), thesis | 9 people with a spinal cord injury and 9 without; triceps surae, TA | twitch; torque of the TA against frequency, per person | read for the calibration of #200 and #188 (#205); no value used yet. The laboratory of Pelletier (2009), and one person may be in both | tuned |
| White (1987), thesis | small groups of 5 to 13 men; triceps surae | force at 10, 20 and 50 Hz over the maximum, twitch against the temperature | read for the calibration of #200 (#205); no value used yet | tuned |
| Schieppati et al. (1990) | 12 people; SOL and TA | reciprocal inhibition against the strength of the pulse | section 45.7, read whole for the bands of the calibration of #270; no value used yet | tuned |
| Davies (1985); Bhagchandani and Schindler-Ivens (2012); Howells et al. (2020) | 7, 10 and 17 people; SOL | the reciprocal inhibition: its threshold and its time course | section 45.7, for the same bands; no value used yet. Of the first only the abstract was read | tuned |
| Gorman et al. (2024); Danner et al. (2016); Saito et al. (2019); Hofstoetter et al. (2018) | 11, 10, 39 and 10 people, the last ones with a spinal cord injury; SOL, TA | thresholds of the reflexes of the posterior roots | section 45.7: the equal thresholds of `posterior-root-reflexes` against theirs, and the reason to keep them in #270 | tuned |
| Ladenbauer et al. (2010) | a model of the field | where a pulse on the skin fires the fibres of the roots | section 45.7, in support of two sites with two thresholds; only the abstract was read | tuned |
| Kido et al. (2004) | people; SOL, in a contraction | threshold of the reciprocal inhibition | section 45.4, beside the curve of the model | compared |
| Mezzarane et al. (2015) | people; SOL | the two phases of the presynaptic inhibition, and those of Mizuno et al. (1971), which it cites | section 6, against the one phase of the model | compared |
| Jankowska, McCrea and Mackel (1981); Harrison and Jankowska (1985) | cat | the synapses of the Ib inhibition, two or three | section 45.6, the rule of its delay; only the abstracts were read | tuned |
| Gustafsson and Pinter (1984) | cat, motoneurons of the hindlimb | rheobase and depolarization at threshold, by group | sections 14.9 and 43.1, the spread of the thresholds of the pool | tuned |
| Heckman and Binder (1988); Zengel et al. (1983); Harrison and Taylor (1981) | cat, triceps surae | the strength of the Ia synapse by type of motoneuron | section 14.9, the spread of the Ia synapses; only the abstracts were read | tuned |
| Awiszus and Feistner (1993) | 6 people, 36 units; SOL | the Ia potential beside the conduction velocity | section 14.9; only the abstract was read, and it stops before the result | tuned |
| Bellemare et al. (1983); Macefield et al. (1996) | 4 people; SOL; and 13 units of the extensors of the toes | rate in the maximal contraction; force against the rate | section 41.8, beside the rates and the forces of the model; only the abstracts were read | compared |
| Binder et al. (1998); Powers et al. (1993); Bakels and Kernell (1993); Cope et al. (1986); Gossen et al. (2003); Zwaagstra and Kernell (1980) | cat and rat, and people, a muscle of the hand | the current of the command and the afterhyperpolarization along the pool | section 41.10, the changes that were thought of for the late units; the range of the last one was tried | tuned |
| de Vlugt et al. (2010); de Vlugt et al. (2012) | people after a stroke, and controls in the first; ankle | stiffness and viscosity against slow rotations | section 25, beside the stiffness and the clonus of the model; of the second only the abstract was read | compared |
| Jones et al. (2002); Moritz et al. (2005) | a model; people, the first dorsal interosseous | fluctuation of the force, variation of the intervals | section 41.6, the two changes of the noise of the command; only the abstracts were read, and they choose nothing | compared |
| Glover and Baker (2022); Cheney and Fetz (1980); Fetz and Cheney (1987); Fetz and Cheney (1990); Cheney, Fetz and Mewes (1991); Muir and Lemon (1983); Lemon and Kraskov (2019); Asanuma et al. (1979); Tapia et al. (2022) | monkeys | rate of the neurons of the pyramidal tract and of the reticular formation, and the size of the potential of one axon | section 26.4, the rate and the number of the axons of the command | compared |
| Brouwer and Ashby (1992); Örnung et al. (1998) | 34 people; cat | the potential of the command in the motoneurons | section 37.10, the size of the synapses of the command; only the abstracts were read | compared |
| Eccles, Eccles and Lundberg (1958); Foehring, Sypert and Munson (1987) | cat | afterhyperpolarization by muscle and by type | section 37.12, read for the afterhyperpolarization of the profile and not used, as neither was read whole | compared |
| Beauchamp et al. (2023) | people; TA | ΔF | the ΔF of A24 beside theirs | compared |
| de Carvalho and Swash (2013) | people with ALS and with benign fasciculations; TA | fasciculations locked in time | beside the values of the scenarios with fasciculations | compared |
| Van den Bergh et al. (2010); Van den Bergh et al. (2021); van Doorn et al. (2026) | the criteria of a guideline, and people with a neuropathy | conduction block and temporal dispersion | the criteria beside the numbers of the demyelinated nerve. The guidelines were not read: two articles that apply them were | compared |
| Watanabe, Batichotti and Duarte (2026) | a simulation of 250 motor units | rates, by the rule that chooses the units | the notes cite its conclusion, and no value | compared |

**Used only for their method, or only named**, so never used by the definition above: the paired units of
the ΔF (Gorassini et al., 2002); the measures of spike trains (Rosenberg et al., 1989; Holt et al., 1996;
Yao, Fuglevand and Enoka, 2000; Shinomoto et al., 2003; Negro et al., 2016); the estimates of the number of
motor units (McComas et al., 1971; Rashidipour and Chan, 2008; Nandedkar et al., 2010; Li, Rymer and Zhou,
2012; Bostock, 2016; Peng et al., 2016; Chen et al., 2023); the identification of the ankle (Ludvig and
Kearney, 2007); the effect of the size of a test reflex (Crone et al., 1990); two reviews of the F wave
(Burke, 2016; Fisher, 2007); the calibration of MyoGen (Sîmpetru et al., 2026); datasets that were only
named or looked at, with no comparison (Knikou and Murray, 2019; Dimitrov et al., 2023; Van Criekinge et
al., 2023; Skiadopoulos and Knikou, 2025); and the methods of statistics and of sensitivity (Morris, 1991;
Jansen, 1999; Saltelli et al., 2010; Talts et al., 2018; Schad et al., 2021).

A new comparison adds its row here or raises the class of the one that exists. `test_gate_protocol.py`, in
the tests of pyremoto, fails when a record of `datasets/`, a source of the matrix or a source named in the
profile or in a calibrated scenario has no row.

### 42.2 The list of measures

**Read it with the dated notes of section 42.5,** which correct some conditions and reserves; where the two
differ, the notes hold. "Never used" is as of the day of the list: the gate compared its nine sources on 2026-12-30.

Twelve measures, of twelve phenomena, from nine studies that were never used: six of the motor pool, two of
the nerve, three of the H reflex and one of the stretch reflex. A measure entered only if its source gives
the condition, the calculation and the spread between the participants, so that both can be repeated. The
values in people were read in the articles. Those of 1 to 6 were calculated on 2026-12-23 from the tables of the
sources: the median over the units of each person, then the quartiles over the people, by linear interpolation;
in 6 the source has one value per person. The files, by the start of their SHA-256: `data_open.csv` 35e1643f (1
and 2), `Data.xlsx` 4977b707 (3), `SOL_10-20.xlsx` 50c10f43 (4), `GM_10-20.xlsx` efe4654f (5) and `HiLo.xlsx`
383bad1b (6). None is in this repository.

| # | Group | Phenomenon | Source | People | First quartile | Median | Third quartile |
|---|---|---|---|---|---|---|---|
| 1 | motor pool | ΔF, SOL | Goreau et al. (2024) | 36 men | 2.11 | 2.79 | 3.20 pps |
| 2 | motor pool | peak rate, TA | Goreau et al. (2024) | 36 men | 14.1 | 15.3 | 16.3 pps |
| 3 | motor pool | recruitment threshold, TA | Ugliara et al. (2026) | 21, 6 of them women | 6.1 | 8.6 | 9.7% of the maximum |
| 4 | motor pool | variation of the rate, SOL | Fernandes et al. (2023) | 13, 6 of them women | 6.9 | 8.9 | 10.4% |
| 5 | motor pool | rate on the plateau, MG | Fernandes et al. (2023) | 12 of the same 13 | 7.7 | 8.8 | 9.9 pps |
| 6 | motor pool | CV of the torque, dorsiflexion | Raiteri et al. (2026) | 14, 5 of them women | 1.56 | 1.76 | 2.13% |
| 7 | nerve | M wave at 1.5 times its threshold, SOL | Mazzocchio et al. (2001) | 40 | 41.6 ᵃ | 53 ᵇ | 64.4% of Mmax ᵃ |
| 8 | nerve | time to the peak of the twitch, plantar flexors | Ota and Sasaki (2023) | 10 men | 107.7 ᵃ | 116.1 ᵇ | 124.5 ms ᵃ |
| 9 | H reflex | H reflex at 1.5 times the motor threshold, SOL | Mazzocchio et al. (2001) | 40 | 16.3 ᵃ | 25 ᵇ | 33.7% of Mmax ᵃ |
| 10 | H reflex | second H reflex over the first, 100 ms apart, SOL | Hofstoetter et al. (2019) | 10, 6 of them women | 0.20 ᵃ | 0.32 ᵇ | 0.44 ᵃ |
| 11 | H reflex | latency of the H reflex, SOL | Pandey et al. (2024) | 305 | 26.0 ᵃ | 27.5 ᵇ | 28.9 ms ᵃ |
| 12 | stretch reflex | latency of the first response, SOL | Fujio et al. (2016) | 12 men | 41.8 ᵃ | 43.2 ᵇ | 44.6 ms ᵃ |

ᵃ The mean ± 0.67 SD between participants (section 42.3). In 10 and 12 the source gives the standard error,
and the SD is the standard error times √n (0.180, and 2.1 ms). ᵇ The mean, in the place of the median.

**The condition of each one, how ReMoto measures it, and the scenario.** The changes to a scenario stay with
the code of the analysis and do not enter the catalogue. K is the number of units of the rule of section
42.3. All the voluntary contractions are isometric.

- **1, ΔF of the soleus** ([doi:10.1152/jn.00278.2023](https://doi.org/10.1152/jn.00278.2023); data
  [figshare 23715783](https://doi.org/10.6084/m9.figshare.23715783), CC BY 4.0). 37 men of 18 to 35 years, 12
  trained in endurance, 12 in strength and 13 inactive, whose ΔF did not differ. Seated, the hip at 80°, the
  knee extended, the ankle at 10° of plantar flexion; a triangle to 20% of the maximal torque, 10 s up and 10
  s down. The rates are smoothed by support vector regression. A test unit fires for 2 s or more, starts at
  least 1 s after the control unit and stops at least 1.5 s before it, with r² of 0.7 or more; the ΔF of a unit
  is the mean over its control units, and that of a person the median over the units.
  - *ReMoto:* the paired units of `delta_f` in pyremoto, with those limits and that smoothing, which it does
    not have yet; K = 12.
  - *Scenario:* `trapezoid-triceps`, with the triangle in place of the trapezoid.
- **2, peak rate of the tibialis anterior** (the same source, people and contraction, in dorsiflexion). The
  largest value of the smoothed rate of each unit, then the median over the units.
  - *ReMoto:* the same calculation; K = 17.
  - *Scenario:* `delta-f-ta`, the same triangle, as it is.
- **3, recruitment threshold of the tibialis anterior**
  ([doi:10.1113/EP092961](https://doi.org/10.1113/EP092961), CC BY 4.0; the table per unit is in the
  repository the article names, which states no licence, so only the values are here). 21 people of 18 to 40
  years, before the handgrip that the study tests. Seated, the hip at 70°, the knee extended, the ankle in the
  anatomical position; the triangle of 1 and 2. The torque at the first spike of each unit, in % of the
  maximum, then the median over the units.
  - *ReMoto:* `recruitment` in pyremoto; K = 18.
  - *Scenario:* `delta-f-ta`, as it is.
- **4, variation of the rate of the soleus**
  ([doi:10.1007/s00421-022-05089-w](https://doi.org/10.1007/s00421-022-05089-w), free to read; the repository
  it names states no licence, so only the values are here). The 13 runners with no injury of a study of the
  Achilles tendon, 34 years. Seated, the hip at 75°, the knee extended, the ankle at 90°; a hold of 10 s at 10%
  of the maximal torque, reached at 10% per second. The coefficient of variation of the rate of each unit in
  the middle 6 s, then the median over the units.
  - *ReMoto:* the SD over the mean of the instantaneous rate, 1 over each interval, in the same 6 s; K = 9. The
    article says "discharge rate" and not "interval", and the two do not give the same number.
  - *Scenario:* `coherence-triceps-30-mvc-noise`, at 10% and with that ramp.
- **5, rate on the plateau of the medial gastrocnemius** (the same source, people and contraction; one person
  had no unit in this muscle). The mean rate of each unit in the middle 6 s, then the median over the units.
  - *ReMoto:* the same calculation in the run of 4; K = 9.
- **6, CV of the torque in dorsiflexion**
  ([doi:10.1038/s41598-026-52001-z](https://doi.org/10.1038/s41598-026-52001-z), CC BY 4.0; data
  [Zenodo 19376065](https://doi.org/10.5281/zenodo.19376065), CC BY 4.0). 14 people, 26 ± 3 years, the
  reference contraction at 30% of the maximal torque. Prone, the knees extended, the ankle at 10° of plantar
  flexion; 20% per second up, then the hold. The torque without the passive one, low-pass at 20 Hz
  (Butterworth, second order, forwards and backwards), its SD over its mean from 11 to 14 s, the mean over the
  trials.
  - *ReMoto:* the same filter and window, and the mean with the two windows of 3 s that follow, in the place of
    the trials. The tibialis anterior is the only dorsiflexor of the model.
  - *Scenario:* `coherence-ta-20-mvc`, at 30% and with that ramp.
- **7, M wave of the soleus at 1.5 times its threshold**
  ([doi:10.1186/1471-2474-2-4](https://doi.org/10.1186/1471-2474-2-4), free to copy whole with its notice). The
  40 people with no back pain, 40 ± 10 years, sex not given. Prone, at rest; pulses of 1 ms on the tibial nerve
  at the knee, one every 5 to 10 s. The threshold is the smallest current that gives an M wave of 0.2 mV, and the
  sizes are peak to peak, in % of the largest M wave. Both legs were recorded, and the article does not say
  whether the SD is over people or over legs.
  - *ReMoto:* the same threshold, in steps of 0.25 mA, and the same sizes on the surface EMG.
  - *Scenario:* `h-reflex-m-wave`, with only the current changed.
- **8, time to the peak of the twitch of the plantar flexors**
  ([doi:10.14814/phy2.15802](https://doi.org/10.14814/phy2.15802), CC BY 4.0). 10 men, 25.7 ± 7.2 years, in the
  neutral temperature (muscle at 33 °C). Prone, the knee extended, the ankle at 90°; a pulse of 0.5 ms on the
  tibial nerve, 10% above the plateau of the twitch. From the pulse to the peak of the torque, low-pass at 25
  Hz (fourth order, forwards and backwards), the mean of three twitches.
  - *ReMoto:* the same calculation on the torque of the soleus and the two gastrocnemii; one twitch, because at
    rest the three are the same.
  - *Scenario:* `h-reflex-m-wave`, with that pulse, above the threshold of every motor axon, and 500 ms long.
- **9, H reflex at 1.5 times the motor threshold** (the source, the people and the runs of 7): the size of the H
  reflex, peak to peak, in % of the largest M wave.
- **10, second H reflex over the first**
  ([doi:10.1371/journal.pone.0227057](https://doi.org/10.1371/journal.pone.0227057), CC BY 4.0, its table S1).
  The 10 people with no injury, 28.6 ± 5.1 years. Supine, at rest; two equal pulses of 1 ms on the tibial nerve,
  100 ms apart, at the current of the ascending limb that gives an H reflex of 25% of Mmax; 10 pairs, 15 s
  apart. The mean size of the second over that of the first. The depression of the Ia synapses was tuned with
  trains of 0.1 to 5 Hz: this interval is outside them.
  - *ReMoto:* the same pairs and the same ratio.
  - *Scenario:* `h-reflex-depression`, with the pairs in place of the train.
- **11, latency of the H reflex** ([doi:10.7759/cureus.59083](https://doi.org/10.7759/cureus.59083), CC BY 4.0).
  The 305 healthy people of 18 to 35 years, the right leg; the sex of this group is not given. Prone, the knee
  at 20° of flexion; pulses of 1 ms on the tibial nerve at the knee, at the current of the largest H reflex.
  From the start of the pulse to the point where the H wave leaves the baseline, marked by eye. These people
  are short (166 ± 7 cm in the whole sample of 784), and samples of taller ones give 2 to 3 ms more.
  - *ReMoto:* `latency` of `evoked_response` in pyremoto, which starts the response at 5% of its first peak.
  - *Scenario:* `h-reflex-m-wave`, at the current of its largest H reflex.
- **12, latency of the first response of the soleus to a stretch**
  ([doi:10.1371/journal.pone.0158721](https://doi.org/10.1371/journal.pone.0158721), CC BY 4.0). 12 men, 25.8 ±
  3.8 years, with no cue of the perturbation. Standing; the two footplates turn 10° toes up at about 200°/s, 20
  times, 10 to 20 s apart. The first time that the mean of the rectified EMG passes that of the 100 ms before
  the stretch by 3 SD.
  - *ReMoto:* the same calculation over 20 stretches in one run.
  - *Scenario:* `legacy-stretch-reflex` with the profile: the imposed angle, 10° at a constant 200°/s, and a
    torque of plantar flexion of 10% of the maximum. The article gives neither the torque nor the acceleration.
    Six of its people had the same latency lying supine (43.3 ± 0.9 ms, mean ± standard error), so the torque is
    not expected to decide it.

**What the list does not test.** The size of the stretch reflex is not in it: no source that was never used
gives it with the condition and the calculation. The common input is not there either, for the reason given
below. Some of these measures already have a value of the model, in the description of a scenario or in these
notes, such as the latency of the H reflex and the time to the peak of the force of the soleus alone. None was
compared with people, and the choice was made by the criteria above, not by those values.

**The reserves.** If a source of the list is lost before the tag, its place goes to the first reserve of the
same group that is still unused and repeats no phenomenon left in the list.

| Group | Phenomenon | Source | Value in people | Why it is a reserve |
|---|---|---|---|---|
| motor pool | brace height, TA | Ugliara et al. (2026) | 34.6, 39.5, 44.1% (quartiles, 21 people) | like the ΔF, it measures the persistent inward current |
| motor pool | variation of the intervals, SOL, at 10% | Contreras-Hernandez et al. (2024), CC BY 4.0 | 13.4 ± 3.6% (mean ± SD, 25 people) | the number of people behind the value is not clear; in the place of 4 |
| motor pool | peak rate and brace height, SOL | Popesco et al. (2026), caffeine | 9.3, 10.2, 11.1 pps (17 people); 35.9, 43.1, 51.1% (15) | placebo before the stimulation; the article could not be read |
| motor pool | common input, MG | Hamard et al. (2023), data CC BY 4.0 | z of the coherence 3.56, 4.04, 5.22 (18 men) | the level of force, 20 to 40%, is not given per person, and the z grows with the length of the recording, which is not given |
| nerve | time to the peak of the twitch, TA | Inglis et al. (2017), CC BY 4.0 | 68.7 ± 7.5 ms (20 men) | the same phenomenon as 8; the width of the pulse is not given |
| nerve | number of motor units, TA | Almokdad et al. (2023), data CC BY 4.0 | 123, 152, 166 units (37 people) | almost an input of the model; only the abstract was read |
| H reflex | V wave in the maximal contraction, SOL | Brietzke et al. (2026), CC BY 4.0 | 0.44 ± 0.18 of the M wave (30 people) | missing points were filled with averages |
| H reflex | Hmax/Mmax, TA, at 10% | Unger et al. (2019), CC BY 4.0 | 11.2 ± 8.0% (18 people) | 10 people with no reflex to measure were left out |
| stretch reflex | intrinsic stiffness, standing | Reynolds et al. (2024), CC BY 4.0 | 4.36, 5.04, 5.87 N·m/° for the two legs (16 people) | mechanical, not a reflex; the torque is not given |
| stretch reflex | size of M1, SOL, standing | Thompson et al. (2019), CC BY 4.0 | 1.7 ± 0.6% of Mmax (9 people) | the window of the measure is not given |

**One more closed source, since 2026-12-31:** the CMAP scans of the TA of Arora et al. (2026), in the repository
`kelvinejones/CMAP-Scan-MUNE-Algorithms`. It has no row above, because no measure was taken from it. The rule of
the reserves holds for it: see the note of that day in section 42.5, and what was added to it on 2027-01-02.

**Candidates of issue #190 that did not enter.** The article of Bontemps et al. gives only the means of a
statistical model, and its files, 7.3 GB, were not downloaded. Two of the participants of Rossato et al. have
the codes of two of `hug2021jap`, which was used. The files of Brownson-Smith et al. (2025) could not be opened
on 2026-12-23, and the SD of its latency, 6.5 ms, is about three times that of the other samples.

### 42.3 The rules

- **The value of the model.** For each seed, the same calculation as for one participant, such as the
  median over the units. `subjectSeed` is not set, so each seed is another person of the model
  (section 12).
- **A hit.** The median over seeds 1 to 5 falls between the first and the third quartile of the people,
  limits included, at the step of the scenario and also at half that step, with the same seeds and the
  same command.
- **The quartiles** are of the people, never of the pooled units: first one value per participant, then
  the quartiles. Where the source gives only the mean and the SD between participants, they are the mean
  ± 0.67 SD, and the table of section 42.2 marks it; a standard error between participants gives the SD by
  √n. An SD or a standard error between units does not serve.
- **The level of force** is the same fraction of the maximal torque as in the people. The maximal torque
  of the model is measured once, in the frozen version, in the posture of the experiment, by the definition of
  section 46.1 (the first note on the maximal torque in section 42.5).
- **The stimulus** is set as in the people, as a multiple of the motor threshold or a fraction of Mmax
  or Hmax, with the same background contraction.
- **The units.** One rule for each measure, which a program can apply. By default, in each seed, the K
  largest units that fire, by the force of the twitch, K being the median number of units per person in the recording. The result
  with all the units is published too, and does not count.
- **Reserved.** From the day this section is on `master`, nobody compares ReMoto with a measure of the
  list, nor with another number of a source of the list or of the reserves, in any issue. If it happens,
  the source becomes *compared* and is replaced. The code of the analysis is tested only with synthetic
  data or with sources already used.
- **Frozen.** One tag holds the profile, the configurations, the code of the analysis and the version of
  the engine, before the first run against the data.
- **Changes.** Before the tag, only by a dated note in section 42.5 with the reason, and never because of
  a result of the model. After the tag nothing changes. A measure that cannot be run, or for which the
  model gives no value, is a miss. If a defect of the analysis is found after the run, both results are
  published.
- **Published with the count:** how far the model is from the median of the people in each measure, in
  interquartile ranges.

### 42.4 The provisional decisions

These are recommendations that were adopted to have a complete protocol. They are provisional: the
authors can change them until the tag, by a dated note.

- **The descending command.** For each level of force the command is found again by the torque alone, to
  within 1% of the maximal torque, before any other output is read. A person in the experiment does the
  same: follows a target of force. Everything else in the command (its distribution, its slow input, the
  noise of each motoneuron) stays as in the profile. Today the profile has no command (section 37.1), so it
  is that of the scenario of each measure in section 42.2; if version 2 of the profile fixes one for each
  muscle (issue #186), that one takes its place in every measure of the muscle, by a dated note.
- **Who the model stands for:** the median person. The spread of the people is already in the rule of the
  hit.
- **How many hits are enough:** in each of the four groups, at least half of its own measures: 3 of the 6 of
  the motor pool, 1 of the 2 of the nerve, 2 of the 3 of the H reflex and the one of the stretch reflex. Each
  group has its own verdict. It is a low bar. A person taken at random hits each measure about half of the
  time, so it asks the model to be a plausible person, not the median one. A model with a chance of one in four
  in each measure, and independent ones, still passes the motor pool 17% of the time, the nerve 44%, the H
  reflex 16% and the stretch reflex 25%: a pass of the nerve or of the stretch reflex says little by itself.
- **If data are missing.** The list has enough for the four groups today. If the motor pool falls below five
  measures, first a reserve, then the same phenomenon in a second muscle, from another study; with fewer than
  five even so, the gate gives the hits of the motor pool with no verdict, and what replaces it is decided
  here before the tag. If the stretch reflex loses its measure and its reserves, the loop is declared outside
  the validity (issue #187). Until then the pass of that group covers the latency only, not the size of the
  reflex.
- **The torque of measure 12**, 10% of the maximum, which its source does not give.

### 42.5 The dated notes

A change to the list or to the rules before the tag is written here, with its date and its reason.

**2026-12-23, after a second reading of the sources** (announced in issue #190). The printed values of the
twelve measures hold, but for the interval of measure 12, which now comes from its recorded files. Nothing of
ReMoto was compared with any of them, and no note comes from a result of the model. The notes marked
*provisional* are choices that the authors can change until the tag.

*The conditions.*

- **Measure 12, the stretch.** The article gives what section 42.2 says that it does not: the turn, 9.7° at
  232°/s (its S2 Table), the course of the footplate in one person (Fig. 2B), the ankle at 79° before it (S1
  Table) and the torque (S1 Fig, whose printed unit is unclear). The plate starts slowly: it reaches 1, 2 and 4°
  about 7.5, 7.5 and 5 ms after a constant 200°/s would, against an interval of the hit of 2.8 ms. *Provisional:* the
  angle imposed is the course of Fig. 2B, scaled to a peak of 9.7°, from 79°, with straight lines between these
  points and held after the last one:

  | Time (ms) | 0 | 5 | 10 | 15 | 20 | 25 | 30 | 35 | 40 | 45 | 50 | 55 | 60 | 65 |
  |---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
  | Angle (°) | 0 | 0.1 | 0.7 | 1.4 | 2.5 | 3.8 | 5.0 | 6.2 | 7.2 | 8.0 | 8.7 | 9.2 | 9.5 | 9.7 |

  It was read on the figure by its pixels, two times, with the same delay. The torque stays at 10% of the
  maximum, but the reason given for it does not hold: the six people who lay supine were asked to keep the
  soleus EMG that they had when standing. The recorded files are on Dryad
  ([doi:10.5061/dryad.r720b](https://doi.org/10.5061/dryad.r720b)) and were opened after this
  note was written: see the next one.
- **Measure 12, from the recorded files.** The files of the standing experiment were read later on the same day, in
  the copy on Zenodo ([record 4953199](https://zenodo.org/records/4953199), CC0): 20 turns toes up with no cue in
  each of the 12 people, sampled at 2 kHz. Three things follow, and they take the place of what the note above
  says. *Provisional:*
  - *The course* is the mean of the 12 people, scaled to a peak of 9.7°, because the files have no unit. It agrees
    with the figure within 0.1°:

    | Time (ms) | 0 | 5 | 10 | 15 | 20 | 25 | 30 | 35 | 40 | 45 | 50 | 55 | 60 | 65 |
    |---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
    | Angle (°) | 0 | 0.1 | 0.6 | 1.3 | 2.4 | 3.7 | 5.0 | 6.3 | 7.2 | 8.0 | 8.7 | 9.3 | 9.6 | 9.7 |

  - *The interval of the hit* is 40.4 to 43.3 ms, with a median of 41.5 ms, in the place of 41.8 to 44.6 ms and
    43.2 ms. They are the quartiles of the 12 people, which section 42.3 prefers to a mean and its standard error.
    The latency is the first time, from 40 to 60 ms after the start of the turn, that the mean of the 20 rectified
    traces passes that of the 100 ms before the turn by 3 SD of that mean trace. The leg is the left one, whose
    ratio between the turns down and up (1.15) is that of the S2 Table (1.14). The mean of this calculation is
    42.1 ± 0.6 ms (standard error) against the 43.2 ± 0.6 ms printed, and the right leg gives 42.2 ± 0.7 ms: the
    article does not say enough to find where the 1.1 ms come from. ReMoto is measured by this same calculation.
    In three people the latency is the lower limit of the window, so the first quartile depends on it.
  - *The torque* stays at 10% of the maximum. The files give it before the turn, with no unit and with no maximal
    contraction, so it cannot be a fraction of the maximum.
- **Measure 8, the temperature.** The 33 °C is the reading of a probe that, by the authors, warms the muscle by
  about 2 °C and does not give its real temperature. Between the three conditions of the article the time to the
  peak changes by 3.2 to 3.6 ms per °C, so 2 °C are about 7 ms, against 8.4 ms on each side of the interval.
  *Provisional:* the interval stays, with no correction. The twitches of the tables have no stated temperature
  and stand for a calf at rest that was neither warmed nor cooled, which is the neutral condition of the source.
- **Measure 10, the first reflex.** The 25% of Mmax was the target; the mean obtained was 20.8%, and two of the
  ten people, whose largest H reflex was 10.0 and 13.4% of Mmax, were tested at it. *Provisional:* a seed whose
  largest H reflex is below 25% of Mmax is tested at the current of that largest reflex.

*The text.*

- **Measures 3 and the brace height of the TA:** the values are those of the first contraction of the control
  condition.
- **Measure 4:** the article prints a mean of 10.2%, near the third quartile of section 42.2, which is of
  medians over the units. The calculation was repeated on the same day from the table of the source
  (`SOL_10-20.xlsx`, commit 3d925314 of its repository), and the values hold: 6.9, 8.9 and 10.4%, from 13 people
  and 120 units, with a median of 9 units per person. The 10.2% is the mean of a mixed model with the threshold
  of the units as a random slope. That model, fitted again on the table, gives the four printed means of the
  soleus (10.2 and 10.0% in the controls, 10.3 and 9.3% in the patients), so the table is the one of the article.
  Three of the 13 people have two units only; without them the quartiles are 7.4, 8.8 and 9.9%. They stay in.
- **Measures 7 and 9:** the SD seems to be over the 80 legs and not the 40 people. The regression of Fig. 1 uses
  both legs, and the printed *t* values fit only with the legs pooled. It is an inference, and the intervals stay.
  The two measures come from the same people and runs, so they are not independent.
- **Measure 11:** the sentence on the stature is withdrawn. In the article the mean goes only from 27.8 ms below
  160 cm to 28.4 ms at 170 to 179 cm, and the people of measure 7, as tall (167 cm), have a mean of 30.6 ms. The
  interval is that of one laboratory, and the result is published beside the 30.6 ms.

*The reserves.* These values take the place of those in the table of section 42.2.

| Reserve | Value | What changes |
|---|---|---|
| time to the peak of the twitch, TA (Inglis et al., 2017) | 74.9 ms, interval 68.6 to 81.2 | *provisional:* the mean of the three days, ± 0.67 times the pooled SD of one day (9.4 ms). The 68.7 ms were the first day. Counted from the start of the M wave, the ankle at 20° of plantar flexion |
| variation of the intervals, SOL (Contreras-Hernandez et al., 2024) | about 10.9, 14.7, 16.6% (23 people) | read on Fig. 4B. The 13.4 ± 3.6% is of the smaller sample of its Table 3 |
| number of motor units, TA (Almokdad et al., 2023) | about 123, 150.5, 171 units (20 people) | *provisional:* the group of 18 to 39 years, the mean of the two visits, read on a figure. The former values were the first visit of 37 people of up to 75 years |
| Hmax/Mmax, TA (Unger et al., 2019) | about 6.3, 9.5, 13.1% (18 people) | read on Fig. 1; seated. The 11.2 ± 8.0% was calculated from two subgroups, and one person makes most of its SD |
| size of M1, SOL (Thompson et al., 2019) | 2.3 ± 0.9% of Mmax, interval 1.7 to 2.9 | peak to peak, which needs no window. The 1.7 ± 0.6% is the mean rectified size |
| common input, MG (Hamard et al., 2023) | the same | the recordings have 23 ± 9 s on average: the article gives the length, but not for each person |
| V wave, SOL (Brietzke et al., 2026) | the same | over the M wave of the same contraction, not the one at rest; hip, knee and ankle at 90° |
| intrinsic stiffness (Reynolds et al., 2024) | the same | of the turns of 0.2° |

**The order of the reserves of the stretch reflex** (*provisional*). The size of M1 comes before the stiffness,
which was measured so as to leave the reflex out. Measure 12 tests the path of the reflex and not its gain, so
a pass of the group still says nothing about the size. If the size enters the list as a second measure, the
group passes only with both.

**Same people as a reserve.** The article of Contreras-Hernandez et al. in *J Physiol* (2026,
[doi:10.1113/JP287588](https://doi.org/10.1113/JP287588)) has the 25 people of the one of 2024: it cannot be used
for calibration.

**2026-12-23, the maximal torque** (issue #200, announced in issue #190). Section 42.3 asks for the maximal torque
of the model in the posture of the experiment, and did not say how to measure it. The reason of this note is that gap:
two ways of measuring it differ by 1.9 to 2.7 times in the scenarios without calibration. No measure of the
list was run.

- **The definition is that of section 46.1**, measured with `maximal_contraction` of pyremoto in the frozen version:
  the whole pool active, the tract in a Poisson process at the lowest rate that does it, 1.5 to 2.5 s, the mean of
  seeds 1 to 5. One value for the five seeds, and not one for each.
- **The posture is the angle of the ankle** of the experiment. The knee has no place in the model, whose
  gastrocnemii have the lengths of the extended knee.
- **It is measured for each configuration that a measure uses**, since a change of the forces, of the muscle or of
  the angle changes it, and before the command of any level is found (section 42.4).
- **The torque of the triceps surae becomes *tuned*** with the forces of version 2 of the profile (section 46.5). No
  measure of the list is a torque in N·m, so none loses its place.

**2026-12-24, three additions** (announced in issue #190). They answer three limits of the protocol: a count of
hits does not say whether the calibration brought the model closer to people, nobody outside the project holds
the outputs, and the values of people were in print here while the model was still being tuned. No measure of the
list was run. The twelve measures, the rule of the hit and the verdict of each group stay as they are.

- **The model before the calibration, as a comparator.** The twelve measures are also run, after the same tag and
  by the same code, on the scenario that each calibrated one was written from, the `from` of its file:
  `legacy-trapezoid-triceps` (1, 4 and 5), `legacy-delta-f-ta` (2 and 3), `legacy-trapezoid-ta` (6) and
  `legacy-h-reflex-m-wave` (7 to 11). For 12 it is `legacy-stretch-reflex` without the profile.
  - The changes that set the condition of the experiment are the same. The maximal torque, the command of each
    level, the motor threshold and Mmax are measured again in this model, by the same definitions.
  - The engine is the frozen one. What is compared is the values of the scenarios, not the program of 2008.
  - Published side by side: the distance of each model from the median of the people, in interquartile ranges, and
    in how many of the twelve measures the calibrated one is closer. Where one of them gives no value, the other is the
    closer one, and the measure is named. It has no part in the hits.
- **The predictions are deposited before they are compared.** The runs of the two models go to one file: the value
  of each measure, for each seed and each step, with the tag and the SHA-256 of the code of the analysis. The file
  goes to a public repository kept by a third party, which sets the date, before the program that compares it with
  the quartiles is run. This does not make the test blind: whoever tuned the model could read the values of people
  in section 42.2. It shows that the outputs came before the comparison. The repository is Zenodo.
- **Sources published after the tag.** They are the only ones that nobody who tuned the model could have read.
  - They enter by the criteria of section 42.2, follow the rules of section 42.3 and use the frozen version.
  - The words, the bases and the dates of the search, the measures chosen, their quartiles and the way ReMoto
    measures each one go into a dated note before any of them is run.
  - A source has the date of its first public version, a preprint included.
  - They are a group apart, with no part in the verdict of the four groups, and all of them are published, hit or miss.
    If none is found, that is what is published.
  - *Provisional:* the search closes on 2027-05-31.
  - Section 42.3 says that nothing changes after the tag. This group is the only thing that is added after it.

**2026-12-24, the points that the code of the analysis had to settle.** The code of the twelve measures is in
`python/gate`. To write it, points that sections 42.2 to 42.4 leave open had to be read in one way, and they are written
here because, after the tag, a choice could be taken for a fit to the result. The code was tested with invented
data only, no measure of the list was run, and no reading comes from a result of the model. They are the same
for the two models, and all of them are *provisional*. Where they differ from sections 42.2 and 42.3, they take their place.

*All the measures.*

- **One version of the profile.** The calibrated scenarios of the list have to be built with the version of the
  profile that is tested, before the tag. On this day only the one of measure 12 names a profile, and the code
  refuses to run until all of them name the same version.
- **Seeds with no value.** The median over the seeds needs a value in at least 3 of the 5. With fewer, the model gives
  no value, which section 42.3 counts as a miss.
- **Half the step.** The maximal torque and the command of each level are found at the step of the scenario and
  used at both steps. The current of a nerve is a multiple of a threshold or a size of a reflex, so it is found again
  at each step by the same rule.
- **The level of force** is brought to within 1% of the maximal torque in seed 1 first, and then in the mean of the
  five seeds. The level of a triangle is its largest mean torque over 500 ms.

*The contractions (1 to 6).*

- **Measure 1, which units count.** They are the 12 largest units that have a ΔF, and the controls of each one are
  looked for among all the units that fire. By the letter of section 42.3, the units would be the 12 largest that fire. In
  a whole pool that recruits by size these come in last and almost together, and a control has to start 1 s before the
  test unit. In invented pools of 100 and 200 units recruited in this way, none of the 12 had a control among the
  other 11, in any of three draws. Such a rule would give a miss to any model that recruits by size.
- **Measures 2 to 5, which units count.** The K largest units that fire, as section 42.3 says. In a whole pool they are
  those recruited close to the level of the contraction, while a recording has units from the whole range below it. The
  result with all the units is published too, and does not count.
- **When a unit fires.** It has 10 spikes or more in a triangle (1 to 3), the least that the regression takes here, or 3
  intervals or more in the 6 s of the hold (4 and 5).
- **Measures 1 and 2, the regression** has the numbers of Beauchamp et al. (2022,
  [doi:10.1088/1741-2552/ac4594](https://doi.org/10.1088/1741-2552/ac4594)): a kernel of 1.6 s, a regularization of 370, a
  margin of 1/11 of the interquartile range of the rates, and the five rates at each end with five times the weight.
- **Measure 1, the command of the triangle** is made as that of `delta-f-ta` (section 17), from the torque of constant
  commands every 20 spikes/s, so that the torque, and not the command, is a triangle. Its base is the 40 spikes/s of
  the scenario.
- **Measure 3, the torque at the first spike** is taken with no filter. A unit that starts after the peak of the torque
  keeps its place among the 18, with no value.
- **Measures 4 and 5, the maximal torque.** These scenarios have a tract for each muscle. In the maximal contraction the
  three tracts have the same rate, and the noise of the scenario is on.
- **Measures 4 to 6, the slow input** multiplies the command from the start of the ramp.
- **Measure 6, the time** of the three windows, the first from 11 to 14 s, is counted from the start of the ramp.

*The nerve and the reflexes (7 to 12).*

- **The EMG** of 7 and 9 to 12 is the one without the noise of the recording. In 7, 9 and 10 the M wave is taken from 2
  to 20 ms and the H reflex from 20 to 50 ms after the start of the pulse, as in `remoto sweep --protocol hm` (section 14).
- **Measure 8, the gastrocnemii.** They are off in `legacy-h-reflex-m-wave`, and here they are on in both models, because
  the twitch in people is that of the three muscles.
- **Measure 10, the pairs.** 4 pairs, 15 s apart, and not 10. A run has at most 2 million steps, which are 50 s at half
  the step, and 10 pairs take 135 s. The two pulses of a pair last the same number of steps, also in the curve that
  gives the current.
- **Measure 11, the start of the reflex** is that of `evoked_response` in pyremoto: the EMG goes beyond 5% of its
  largest distance from the baseline between 20 and 50 ms. If the end of the M wave is still beyond it at 20 ms, there is
  no value.
- **Measure 12, the turns.** 20 turns in one run, 2.3 s apart and not 10 to 20 s, by the same limit of steps. The first
  is at 4 s; the plate is held until 500 ms after the start of the turn and comes back in 700 ms.
- **Measure 12, the posture and the torque.** The 79° are 11° of dorsiflexion from the 90° between the leg and the foot.
  The 10% is of the torque of the ankle, with the passive one, from 4 to 6 s of a run with no turn. The EMG is read every
  0.5 ms with no filter, as in the recordings of the source.

**2026-12-25, how the calibrated scenarios get the profile.** The note of 2026-12-24 asks for calibrated scenarios
built with the version of the profile that is tested, and this one says how. It was written before version 2 existed
(issue #202). No measure of the list was run, and no reading comes from a result of the model on them. All of it is
*provisional*.

- **The code of the analysis builds them, and the published scenarios stay as they are.** Each one is the original of
  the scenario of section 42.2, then the changes of its task, and then the profile. The task is the command with its slow
  input and its noise, the stimulus, the duration, and which neurons are on. The other changes of a published scenario are the
  calibration of its day, and are not used. So a value that version 2 changes is that of version 2, and one that it gives
  up is that of the original.
- **What it changes with version 1,** the only one there is on this day: it gives the published scenarios with the profile
  over them, value by value. Of the values that the published ones had calibrated, one is another: the recurrent discharge
  of the soleus in 7 to 11, 0.009 and not 0.023 (section 37.3).
- **The version.** The code runs with version 2 of the profile and refuses any other.
- **Measures 1 to 3, the base of the triangle.** With the persistent calcium current that lasts (`persistentCalcium`
  `"sustained"`, section 17.2), if version 2 has it, the command starts from zero and comes back to it. At the base of these
  scenarios that current keeps units firing before and after the triangle, and the paired units cannot be read (sections
  17 and 17.1, on data already used). The triangle of `delta-f-ta` comes down by its base, 62.5 spikes/s, as in section
  17.2, and that of measure 1 is made from constant commands that start from zero, in the place of the 40 spikes/s of the
  note of 2026-12-24. The comparator does not have this current, and keeps the base of its scenarios.

**2026-12-26, the engine was not read by a second person.** Before the tag nobody else reads the code of the engine against its sources,
and the gate runs with this limit (the note of 2026-12-27 on the second reading completes this one). What was done is the comparison of the pulse motoneuron, alone, with the same cell in the NEURON
simulator (section 2.3), and the automated tests of the repository. No measure of the list was run.

**2026-12-26, the date of the gate.** The target goes from 2027-03-26 to 2027-01-15, because the work went faster than planned. The reason is not a
result of the model: no measure of the list was run. What sets the day is the condition, and not the calendar. The gate runs when this protocol is on
`master` and the tag of release 4.12.0 holds what section 42.3 asks to be frozen, with version 2 of the profile. If that comes later, the gate comes
later. This note changes nothing else.

**2026-12-26, how far the maximal contraction is looked for** (issue #190). The definition of section 46.1 takes the lowest rate at which
every motoneuron fires, and does not say what to do when none is found. The code looked up to 1000 spikes/s and, beyond it, gave no value.

- **What was found, before any measure of the list.** Since the correction of the synapses (engine suffix `evt1`, section 8.2) the pools
  before the calibration need stronger commands. In seed 1, 199 of the 265 FF units of the triceps surae fire at 1075 spikes/s, and 10 of the
  50 of the tibialis anterior at 1000 and 33 at 1500. The comparator would then have no value in 1 to 6 and 12, and the rule of 2026-12-24
  would count the calibrated model as the closer one in all of them.
- **The rule.** The grid goes on to 2000 spikes/s, in the same steps of 25. If no rate up to there fires the whole pool, the maximal torque is that
  at 2000 spikes/s, the mean of seeds 1 to 5, and the predictions and the comparison say so. It is the same for the two models.
- **What does not change.** In the configurations measured to choose it, version 2 of the profile fires whole at 300 spikes/s in the triceps surae
  and at 450 in the tibialis anterior, far below the old end of the grid. A pool that is whole below 1000 has the same maximum as before, so its values, the hits and the verdict of each group are those of the rule before. Outside the gate the definition of section 46.1 stays as it is.
- *Provisional,* as the readings of 2026-12-24.

**2026-12-26, the run on release 4.12.0 was stopped, and the gate waits for issue #230.** The run started on the tag `v4.12.0` at 18:35 (UTC−03:00), on two
computers, and the maintainer stopped it at about 23:30, before its end. No file of predictions was written or deposited, the program that compares
them was not run, and nothing was compared with people.

- **The reason.** The maximal contraction of the model before the calibration needs rates that no axon sustains. In the tibialis anterior the search
  had passed 1600 spikes/s in each axon, where 332 to 334 of the 350 motoneurons fire (seeds 1 to 3). The maintainer chose to look for a plausible limit, and for
  what lets the model reach its maximal force under it, before the test and not after it.
- **What was seen of the runs.** How many motoneurons fire at each rate of the search, and the rate at which the calibrated model fires whole. No value of a measure of
  the list was read. The files of the runs are kept, and do not enter the next one.
- **An exception to section 42.3**, which says that nothing changes after the tag. `v4.12.0` is no longer the frozen version. The gate starts again from the
  beginning, on a new tag, with what issue #230 decides. A rule that changes with it gets its own dated note before that tag.
- **What does not change.** The list of measures, the rule of the hit and the reserved sources, which stay unused: issue #230 does not choose with them.
- **The date.** 2027-01-15 no longer holds. The gate runs again after the release of 4.13.0, or after that of 4.14.0, still to be decided. If it is after 4.14.0, the
  issues on the model of that release (#210 to #213, #215 and #217) come before it too, and the reserved sources stay out of them.

**2026-12-27, the maximal contraction of the comparator is at 250 spikes/s** (issue #230). The maintainer chose it. In measures 1 to 6 and 12 the maximal
torque of the model before the calibration is the mean of seeds 1 to 5 at a constant command of 250 spikes/s, the rate of its publications. In that model
it takes the place of the search up to 2000 spikes/s of the note of 2026-12-26.

- **The reason.** The search asks of that model rates that no axon sustains: 1650 spikes/s in the triceps surae, and no rate up to 1500 fires the whole pool of the
  tibialis anterior. The limit of section 26.4 is 100. At that limit the model gives almost no force: 35.30 N·m in the triceps surae, a tenth of its whole pool,
  and 0.71 in the tibialis anterior. The 250 are above the limit too, but they are what the model was published and used with.
- **The two models now have different rules.** The calibrated one keeps the definition of section 46.1: the lowest rate that fires the whole pool. In the comparator
  the whole pool does not fire. With the engine of 4.12.0, at 0°, seeds 1 to 5:

  | pool of the comparator, at 250 spikes/s | units that fire | torque (N·m), range of the seeds | of the whole pool |
  |---|---|---|---|
  | triceps surae | 75% | 173.11 (172.60–173.85) | 0.49 of 355.21 |
  | tibialis anterior | 67% | 17.41 (17.08–17.70) | not known |

- **What it does to a level.** A level in % of the maximum is not the same part of the pool in the two models. In the triceps surae, 10% of the maximum is 10% of what the
  whole pool of the calibrated model gives, and 5% of what that of the comparator gives. The comparison says so beside the values.
- **When it was chosen.** With no prediction written, and nothing compared with the reserved measures. The torques above come from the runs of issue #230, and not
  from those of the run that was stopped.
- **What does not change.** The list, the rule of the hit, and the definition of section 46.1 outside the gate.

**2026-12-27, the gate tests version 3 of the profile** (issue #230, section 37.10). The next tag freezes version 3, in the place of version 2. It has 1200 and 1800 axons in the two tracts instead of 400, so that the pools fire whole at
100 spikes/s and not at 300 and 450. No measure of the list was run or read to choose it.

- **The tracts of the gastrocnemii** (measures 4 and 5). Their scenario has a tract for each muscle, copies of that of the soleus, and the profile names only that one. The copies get its 1200 axons.
- **The search of a command.** The constant commands that start it are 20 spikes/s apart in a tract of 400 axons. With 3 and 4.5 times the axons they are as many times closer, so that the steps of the input stay the same, and the
  search in the triangle of the tibialis anterior starts as many times lower. The comparator, with 400 axons, keeps its steps.
- **The slow input of measure 6.** The slow part of the common input, below 10 Hz, is 1.25 times as deep in the calibrated model (2.5% of the rate, and not 2%), the depth chosen again in section 37.10 for the coherence of the *same*
  scenario against a source already used. The comparator keeps the published one. Measures 4 and 5 keep theirs.
- **What does not change.** The list, the intervals, the rule of the hit, the definition of the maximal contraction, the reserves, and the comparator at 250 spikes/s.
- *Provisional,* as the readings of 2026-12-24.

**2026-12-27, the gate runs after the release of 4.14.0, and the tag of 4.13.0 freezes nothing.** The maintainer decided it on this day. The issues on the model
of release 4.14.0 (#210 to #213, #215 and #217) can change values of the motoneurons and of the reflex pathways, and the profile is calibrated once more after
them (issue #237): a verdict on version 3 would not hold for the model that follows.

- **What it takes the place of.** "The next tag freezes version 3", in the note above, and "still to be decided", in the note of 2026-12-26. The next tag is
  `v4.13.0`, and it is not the tag of the gate.
- **The tag of the gate.** One that holds the version of the profile that issue #237 leaves. A dated note names the tag and the version before the first run, and
  says which rules of the note above (the tracts, the search of a command, the slow input) hold for that version. Until then `python/gate` accepts only version 3.
  *Added on 2026-12-29:* the version is 3 and the tag is `v4.14.0` (last note).
- **What was seen.** No measure of the list or of the reserves was run or read to decide it.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, and the comparator at 250 spikes/s. The reserved sources stay out of the
  issues of release 4.14.0.

**2026-12-27, the reciprocal and the Ib inhibition come after the gate** (issues #211 and #215). The maintainer decided it on this day, after a review of the plan,
so that the gate waits for less. In the scenarios of the list, those of the calibrated model and those of the comparator, only motoneurons, Ia fibres and
descending tracts are on: no inhibitory interneuron and no Ib fibre. The two issues deal with pathways that are off in them, and change no measure of the list.

- **What it takes the place of.** In the note above, the issues of release 4.14.0 that come before the gate are #210, #212, #213 and #217, and #237 after them.
- **The check.** Each of the two, when it closes, shows that the scenarios of the list give the same output, bit for bit, with and without its change. If one
  does not, the notes and the validity matrix say so.
- **What was seen.** The tables of the scenarios, read on `master`. No measure of the list or of the reserves was run or read to decide it.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, and the comparator at 250 spikes/s.

**2026-12-27, a second reading of the engine, and what happens with a defect found after the run** (issue #238). It completes the note of 2026-12-26 on
the reading of the engine. The surface EMG, the muscle and the tendon, the joint, the spindle, the tendon organ, the presynaptic inhibition and the node
of Ranvier were read against their sources, and each finding was confirmed with the classes of the engine. A session of Claude read them, as in
the first reading: the limit of that note stays.

- **What reaches the list.** One finding can change measure 12: the force-velocity relation of the Hill type muscle switches at 0.1 L0/s, and
  not at 0 (section 7, issue #240). It is to be corrected before issue #237 and before the tag of the gate. Measures 1 to 11 use the
  default muscle, which does not have that relation. *Added on 2026-12-27:* it is corrected in the engine `hfv1`, on the same day and before any run of
  version 4 of the profile. Measure 12 was not computed with either engine to decide it.
- **What does not.** The other findings are in section 7 and in the notes of the EMG and of the afferents. Two have issues for after the gate (#241 and #242). The measures on the EMG use the
  raw one, without the noise.
- **What was not read.** The load of the position task against Maurer and Peterka (2005), the spindle of Prochazka and the muscle of distribution
  moments, whose papers were not at hand. No measure of the list uses them.
- **A defect of the engine found after the run** (provisional). The verdict of the frozen version stands as published. The corrected engine runs with the same
  code of the analysis and the same seeds, and both results are published. The second one does not count as a prediction.
- **What was seen.** No measure of the list or of the reserves was calculated, and nothing was compared with people. The effect in the network was read only
  as the difference between two versions of the engine, on a stretch that is not that of measure 12.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, and the comparator at 250 spikes/s.

**2026-12-27, the base of the triangle, and the rule written in the public scenarios** (issue #226). The note of 2026-12-25 makes the triangle of measures 1 to 3 start from zero
where the persistent calcium current lasts, and the code read it from the rule alone (`persistentCalcium` `"sustained"`). The public scenarios now have that rule written, with the current off.
So `python/gate` also asks for `gammaCa` above 0, and each measure keeps the triangle that it had. No measure of the list was run.

**2026-12-28, two corrections of the engine before the gate** (issues #241 and #242). The note of 2026-12-27 on the second reading left them for after the gate.
The maintainer decided on this day that they are part of release 4.14.0, so the engine that the gate freezes has them (suffixes `wno1` and `one1`).

- **What they change.** The size of the white noise of the filtered EMG (section 21), and the values of a type with one motoneuron or one motor unit.
- **What reaches the list.** Nothing. The measures on the EMG use the raw one, and no scenario of the list has a type with one unit and a range. In the public scenarios at their full duration, the raw EMG, the force and the
  spikes came out the same, bit for bit, apart from the two scenarios with such a type.
- **What was seen.** No measure of the list or of the reserves was run or read to decide it.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, and the comparator at 250 spikes/s.

**2026-12-29, the gate tests version 3 of the profile, and its tag is that of release 4.14.0** (issue #237, section 37.12). The next tag, `v4.14.0`, freezes version 3. The search for a version 4 ended with no set in its place, and the maintainer kept version 3 on this day.
`python/gate` accepts only version 3, as it did.

- **What it takes the place of.** "A verdict on version 3 would not hold for the model that follows", in the first note of 2026-12-27 on the release of 4.14.0: the model that follows has version 3.
- **Which rules of the note on version 3 hold.** The three, as written there: the tracts of the gastrocnemii, the search of a command and the slow input of measure 6.
- **What was seen.** No measure of the list or of the reserves was run or read in the search or in the decision.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, and the comparator at 250 spikes/s.

**2026-12-29, the repository of the predictions is Zenodo.** The note of 2026-12-24 on the three additions had it as provisional, and the maintainer confirmed it on this day, after the tag `v4.14.0`.

- **What was seen.** The runs of the gate on this tag had started. No value of them was read, and no file of predictions was written, deposited or compared.
- **What does not change.** The list, the intervals, the rule of the hit, the reserves, the comparator, and the order: the predictions are deposited, and then compared. The frozen commit of the gate is still that of the tag `v4.14.0` (`44e350bb`), and the runs use it: this note is not part of it.

**2026-12-30, the result of the gate: version 3 of the profile passes in none of the four groups** (issue #187). The calibrated model hits 1 of the 12 measures, the latency of the
H reflex. The model before the calibration hits the same one, and is closer to the median of the people in 7 of the 12.

| Group | Hits | Needed | Verdict | Hits before the calibration |
|---|---|---|---|---|
| motor pool | 0 of 6 | 3 | does not pass | 0 of 6 |
| nerve | 0 of 2 | 1 | does not pass | 0 of 2 |
| H reflex | 1 of 3 | 2 | does not pass | 1 of 3 |
| stretch reflex | 0 of 1 | 1 | does not pass | 0 of 1 |

- **The order.** The runs ended on 2026-12-30, on the tag `v4.14.0` (`44e350bb`), with no error. The maintainer deposited the predictions on Zenodo at 10:39 UTC
  ([doi:10.5281/zenodo.25788777](https://doi.org/10.5281/zenodo.25788777), SHA-256 `1800c182286d37a0e8a55614b4f2bfef7ad543c7b728b46800cb56cf73b629e0`). The file was then downloaded from the public record, its SHA-256 was
  the same, and `compare.py` of the tag ran on it at 10:41 UTC. No value of a prediction had been read before.
- **What is complete.** The two models give a value in the twelve measures, in the five seeds and at the two steps. No value is missing, and no calculation failed.

**The twelve measures.** The values are the medians over seeds 1 to 5, at the step of the scenario / at half of it. The people are the median, or the mean, and the first and the third quartile. The distance is that from the
median of the people, in interquartile ranges, at the step of the scenario.

| # | Measure | People | Calibrated | Hit | Distance | Before the calibration | Hit | Distance | Closer |
|---|---|---|---|---|---|---|---|---|---|
| 1 | ΔF, SOL | 2.79 (2.11 to 3.2) pps | 0.696 / 0.622 | no | 1.92 | −0.194 / −0.24 | no | 2.74 | calibrated |
| 2 | peak rate, TA | 15.3 (14.1 to 16.3) pps | 8.43 / 8.09 | no | 3.12 | 10.6 / 11.4 | no | 2.13 | comparator |
| 3 | recruitment threshold, TA | 8.6 (6.1 to 9.7) % of the maximum | 18 / 18 | no | 2.62 | 12 / 12.5 | no | 0.935 | comparator |
| 4 | variation of the rate, SOL | 8.9 (6.9 to 10.4) % | 60.6 / 69.7 | no | 14.8 | 46.5 / 47.7 | no | 10.7 | comparator |
| 5 | rate on the plateau, MG | 8.8 (7.7 to 9.9) pps | 2.52 / 2.53 | no | 2.86 | 5.08 / 3.54 | no | 1.69 | comparator |
| 6 | CV of the torque, dorsiflexion | 1.76 (1.56 to 2.13) % | 0.995 / 0.964 | no | 1.34 | 1.45 / 1.37 | no | 0.546 | comparator |
| 7 | M wave at 1.5 times its threshold, SOL | 53 (41.6 to 64.4) % of Mmax | 93.4 / 92.9 | no | 1.77 | 96.1 / 96.2 | no | 1.89 | calibrated |
| 8 | time to the peak of the twitch, plantar flexors | 116.1 (107.7 to 124.5) ms | 103 / 103 | no | 0.756 | 96.7 / 96.7 | no | 1.15 | calibrated |
| 9 | H reflex at 1.5 times the motor threshold, SOL | 25 (16.3 to 33.7) % of Mmax | 6.63 / 7.17 | no | 1.06 | 5.44 / 5.43 | no | 1.12 | calibrated |
| 10 | second H reflex over the first, 100 ms apart, SOL | 0.32 (0.2 to 0.44) | 0.542 / 0.541 | no | 0.924 | 0.953 / 0.93 | no | 2.64 | calibrated |
| 11 | latency of the H reflex, SOL | 27.5 (26 to 28.9) ms | 28.3 / 28.3 | yes | 0.281 | 27.7 / 27.7 | yes | 0.0836 | comparator |
| 12 | latency of the first response, SOL | 41.5 (40.4 to 43.3) ms | 50 / 50.5 | no | 2.93 | 43.5 / 43 | no | 0.69 | comparator |

- **The calibrated model is closer in five:** 1, 7, 8, 9 and 10. **The one before the calibration is closer in seven:** 2, 3, 4, 5, 6, 11 and 12. The count has no part in the hits (note of 2026-12-24).
- **The misses do not hang on one seed.** At the step of the scenario, in the eleven misses of the calibrated model the five seeds are outside the interval, on the same side.
- **Measure 11** is also published beside the 30.6 ms of the people of measure 7.
- **The maximal torque of the comparator.** In measures 1 to 6 and 12 it is that at 250 spikes/s, the rate of its publications, above the limit of 100 of section 26.4. The whole pool does not fire there, so a level in % of it is a
  smaller part of the pool than in the calibrated model (note of 2026-12-27). The distances of the two models in these measures are read with this limit.

**With every unit that fires, which does not count.** The rule of measures 1 to 5 takes the K largest units (section 42.3 and the note of 2026-12-24). The result with all of them is published beside it. "Inside" is the rule of the interval, at the two steps.

| # | Measure | Interval of the people | Calibrated | Inside | Before the calibration | Inside |
|---|---|---|---|---|---|---|
| 1 | ΔF, SOL | 2.11 to 3.2 pps | 0.667 / 0.667 | no | −0.126 / −0.0331 | no |
| 2 | peak rate, TA | 14.1 to 16.3 pps | 14.5 / 14.5 | yes | 14.4 / 14.5 | yes |
| 3 | recruitment threshold, TA | 6.1 to 9.7 % of the maximum | 4.68 / 4.66 | no | 4.51 / 4.17 | no |
| 4 | variation of the rate, SOL | 6.9 to 10.4 % | 17.7 / 17.5 | no | 8.52 / 8.41 | yes |
| 5 | rate on the plateau, MG | 7.7 to 9.9 pps | 7.2 / 7.2 | no | 12.5 / 12.6 | no |

By this count the calibrated model would have 1 of 6 in the motor pool (measure 2) and the one before the calibration 2 of 6 (measures 2 and 4). Measure 6 has no units and stays a miss. The group needs 3, so neither would pass.

**Hypotheses, none of them tested.** They are not part of the result, and no run was made for them.

- *Measures 2 to 5.* In a whole pool the K largest units that fire are the last recruited, near the level of the contraction: a high threshold, a low rate and long, irregular intervals. A recording has units from the whole range below it. The note of
  2026-12-24 said so before the runs. It does not account for the whole miss, since with every unit measures 3, 4 and 5 stay outside.
- *Measure 1.* The choice of units changes little here (0.667 with all of them). The strength of the persistent calcium current was chosen with the ΔF of the tibialis anterior (section 17.2), and may be too weak for the soleus.
- *Measure 6.* The common input may be too shallow at this level, or the sum of the units too smooth.
- *Measures 7 and 9.* The thresholds of the motor axons to the current may be too close together, so that at 1.5 times the threshold almost all of them fire and few are left for the reflex. The two come from the same runs.
- *Measure 8.* The model is 5 ms below the first quartile. The temperature of the muscle of the source is not known within about 2 °C, which are about 7 ms (note of 2026-12-23).
- *Measure 10.* The depression of the Ia synapses was tuned with trains of 0.1 to 5 Hz, and 100 ms is outside them (section 42.2).
- *Measure 12.* The response of the calibrated model may be smaller or rise more slowly, and pass its limit of 3 SD later.

**What it changes.** The nine sources of the list go from *never used* to *compared* in section 42.1, and the twelve measures enter the validity matrix as *only compared*. A new version of the profile that chooses a value with them cannot be tested with them again.

- **The reserves** were not run or compared, and stay reserved. One is of a source of the list, the brace height of the TA of Ugliara et al. (2026): nobody compared that number, but its source is no longer *never used*.
- **What does not change.** No value of the profile, no scenario and no rule was changed after the result was seen. The sources published after the tag stay a group apart (note of 2026-12-24).

**2026-12-30, the diagnosis of the gate: where each error comes from** (issue #263). No value of the profile, no scenario, no rule and no verdict changes here. It says, for each of the twelve measures, whether the error comes from the
model, from the scenario or from the way of measuring, and what showed it.

- **What counts as a cause.** Only what a run or a calculation moved: the thing is changed alone, and the measure moves. The rest is written as a hypothesis.
- **The runs.** Those of the gate were read as they are. The new ones use the program of the tag `v4.14.0`, with the change made in the run and not in a file of the project. They are all told here, with those that moved nothing.
- **The values of the changes are not candidates.** They are the value of the model before the calibration (the *original*, below), or a round multiple. None was looked for to bring a measure inside, and the reserves of section 42.2 were not opened.
- **The checks.** The 80 values of measures 2 to 5 were computed again from the saved runs and are the same, to the rounding. The M and H curves give measures 7 and 9 again. The base of the new runs is identical to the saved one.

**The twelve measures in one table.** *Found* is a cause that a run or a calculation moved. The last column says whether data from outside the gate can choose a value for the mend; those data are in the table of the options, at the end.

| # | Measure | Cause | How it was shown | Where it is | Can it be mended with data from outside? |
|---|---|---|---|---|---|
| 1 | ΔF, SOL | found: the slow potassium conductance (`gKQ`) of the triceps surae, six times the original | runs with the `gKQ` of the original, seeds 1 to 5 | model | in part: the rates of people leave little room to lower it (option A) |
| 2 | peak rate, TA | found: the rule takes the strongest units, which start late | the same rule with every unit, saved runs | way of measuring | yes, with a published rule of choice (option I) |
| 3 | recruitment threshold, TA | found in part: the same rule. With every unit it passes to the other side, and that rest has no cause found | the same calculation | way of measuring; the rest is open | not known for the rest |
| 4 | variation of the rate, SOL | found: the independent noise of the motoneurons, and the rule of the units | runs without the noise, seeds 1 to 5; the same calculation | scenario, and way of measuring | yes (options B and I) |
| 5 | rate on the plateau, MG | found: the `gKQ`, and the rule of the units | runs with the `gKQ` of the original, seeds 1 to 5; the same calculation | model, and way of measuring | in part (options A and I) |
| 6 | CV of the torque, dorsiflexion | found: the depth of the slow part of the common command | runs without it and with twice its depth, seed 1 | scenario | yes, but the same depth sets the coherence of the TA (option C) |
| 7 | M wave at 1.5 times its threshold | found: the thresholds of the motor axons are too close together | runs with a range 2 and 3 times as wide, seeds 1 to 5 | model | yes (option D) |
| 8 | time to the peak of the twitch | not found. The measure follows the contraction time of the units; whether that time, the temperature or another thing is wrong is not known | runs with `TAU_FORCE` 10% longer, seed 1 | open | data exist (option G); the cause comes first |
| 9 | H reflex at 1.5 times the motor threshold | found: the same thresholds, through the collision; behind it, a reflex that is too large | runs with the range widened, and with the motor axons out of reach, seeds 1 to 5 | model | yes, together with measure 7 (options D and E) |
| 10 | second H reflex, 100 ms apart | found: the depression of the Ia synapses, tuned far from this interval | runs without it and with another pair of values, seeds 1 to 5 | model, its equation | not with a value; a new equation has data (option F) |
| 11 | latency of the H reflex | none to look for: inside the people | | | |
| 12 | latency of the stretch reflex | found in part: the Ia synapses on the motoneurons, weaker than those of the original and with a depression. A rest has no cause found | runs of 6 stretches with the synapses of the two models exchanged, seeds 1 to 5 | model | in part (option H) |

**The weak contractions (measures 2 to 5)**

*The choice of the units.* The rule takes the K largest units that fire (section 42.3). In the calibrated model they start late: at 18% of the maximum in the TA, against 4.7% for all the units; at 9.8 against 1.7% in the SOL of measure 4, with 6 discharges in
the window against 42; at 9.7 against 1.9% in the MG. The calculation that moves the measures is the same rule with every unit that fires, published in the note above:

| # | Measure | People | Calibrated, the K largest | Calibrated, every unit | Where every unit falls |
|---|---|---|---|---|---|
| 2 | peak rate, TA (pps) | 14.1 to 16.3 | 8.43 | 14.5 | inside |
| 3 | recruitment threshold, TA (% of the maximum) | 6.1 to 9.7 | 18 | 4.68 | outside, on the other side |
| 4 | variation of the rate, SOL (%) | 6.9 to 10.4 | 60.6 | 17.7 | outside, nearer |
| 5 | rate on the plateau, MG (pps) | 7.7 to 9.9 | 2.52 | 7.20 | outside, nearer |

The next table only describes the pool, and proves no cause. It counts the windows of K units, neighbours in strength, whose result is inside the interval of the people at the two steps. It is not a rule, and no window is proposed.

| # | Measure | Calibrated: windows inside | Original: windows inside | Calibrated: K units at random inside |
|---|---|---|---|---|
| 2 | peak rate, TA | 7 of 34, from the 85th to the 132nd strongest | 7 of 17 | 49% |
| 3 | recruitment threshold, TA | 4 of 29, from the 48th to the 84th | 3 of 14 | 1% |
| 4 | variation of the rate, SOL | 0 of 152 | 22 of 97 | 0% |
| 5 | rate on the plateau, MG | 21 of 55, from the 102nd to the 171st | 4 of 34 | 1% |

No window gives measures 2 and 3 together. In the calibrated model the units of the TA with a threshold of 6 to 10% of the maximum peak at 12 to 13 pps; the people have 15.3 pps at a threshold of 8.6%. No cause was found for this rest.

*The changes, in measures 4 and 5.* The command was found again for each one, so that the torque stays at 9.7 to 10.2% of the maximum. Medians of seeds 1 to 5, with the lowest and the highest.

| Change | Variation of the rate, SOL, every unit (%) | with the K largest | Rate, MG, every unit (pps) | with the K largest |
|---|---|---|---|---|
| people | 6.9 to 10.4 | | 7.7 to 9.9 | |
| none | 17.7 (17.6–18.4) | 60.6 | 7.20 (7.01–7.24) | 2.52 |
| without the independent noise of each motoneuron | 10.2 (9.9–10.2) | 41.6 | 7.44 (7.27–7.59) | 3.68 |
| the slow potassium conductance (`gKQ`) of the original | 24.2 (23.7–24.4) | 53.1 | 10.1 (9.98–10.1) | 4.52 |

- **Measure 4** has two causes: the independent noise, which is of the scenario, and the choice of the units. In seed 1 the same noise put in the original takes its variation from 8.8 to 34.9%.
- **Measure 5** has two causes: the `gKQ` of the profile (below), and the choice of the units.
- **Measures 2 and 3** have the choice of the units, and the rest told above.
- **What moved little or nothing, in seed 1.** 400 descending axons and not 1200: 17.3% and 7.22 pps. The weight of the input by size taken out: the same values to the last digit, because only type S units fire at this level. The TA has no independent noise in this scenario, so that
  change was not run there. The scenario has no Renshaw cells, so taking them out tests nothing.

**One value in three measures: the slow potassium conductance (`gKQ`) of the triceps surae (measures 1, 4 and 5)**

The profile has it at six times the original in the SOL, the MG and the LG, and leaves the TA as it was. With the value of the original:

| # | Measure | People | Calibrated | With the `gKQ` of the original | Seeds |
|---|---|---|---|---|---|
| 1 | ΔF, SOL, the 12 largest (pps) | 2.11 to 3.2 | 0.70 (0.68–0.79) | 2.37 (2.33–2.45), inside | 1 to 5 |
| 1 | ΔF, SOL, every unit (pps) | 2.11 to 3.2 | 0.67 (0.66–0.68) | 2.48 (2.45–2.53), inside | 1 to 5 |
| 5 | rate, MG, every unit (pps) | 7.7 to 9.9 | 7.20 | 10.1, above the upper limit | 1 to 5 |
| 5 | rate, MG, the K largest (pps) | 7.7 to 9.9 | 2.52 | 4.52, still below | 1 to 5 |
| 4 | variation of the rate, SOL, every unit (%) | 6.9 to 10.4 | 17.7 | 24.2, worse | 1 to 5 |

**The change shows the cause and does not mend the three measures.** It brings ΔF inside, takes the rate of the MG with every unit past the people, and makes the variation of the SOL worse. The value was chosen with the rates at the maximal force (section 15.3), which are not in this table.

In measure 1 the command was multiplied by 0.88 with the `gKQ` of the original, and the torque peaks at 17.6 to 18.2% of the maximum, not at 20%. ΔF was tested in the other direction too, and with the calcium current. This table is of seed 1 only; the command was not found again, so the peak of the torque is given.

| Change | ΔF, the 12 largest (pps) | Every unit | Peak of the torque (% of the maximum) |
|---|---|---|---|
| SOL, none | 0.68 | 0.67 | |
| SOL, `gKQ` of the original, command × 0.88 | 2.37 | 2.48 | 18.2 |
| SOL, `gammaCa` 0 | 0.48 | −0.27 | 4.4 |
| SOL, `gammaCa` 0.45 and not 0.3 | 0.71 | 0.65 | 22.4 |
| TA, none | 2.80 | 2.96 | 19.9 |
| TA, 6 times its `gKQ` | 0.78 | 0.72 | 16.7 |
| TA, 6 times its `gKQ`, command × 1.15 | 0.90 | 0.74 | 22.0 |

The choice of the units is not a cause of measure 1: every unit gives 0.667. The hypothesis of the note above, a calcium current too weak for the soleus, does not hold here: half as much again leaves ΔF at 0.71.

**The M wave and the H reflex (measures 7 and 9)**

*Measure 7: the thresholds of the motor axons are too close together.* They go from 18 mA in the first unit to 12 mA in the last, with a variation of 5%. Runs of 60 ms with this range widened around 12 mA, medians of seeds 1 to 5:

| Range of the thresholds | M wave (% of Mmax) | H reflex (% of Mmax) |
|---|---|---|
| people | 41.6 to 64.4 | 16.3 to 33.7 |
| as it is | 93.4 | 6.6 |
| 2 times as wide, in logarithm | 65.6 | 39.3 |
| 3 times as wide | 49.3 | 54.7 |

The 2 and the 3 show the cause and are not candidates to a value. The measure itself moves little: with the threshold of the M wave read at 0.25 to 5% of Mmax it goes from 90 to 98%; with the same potential in every unit it is 87%, and with the order of the sizes inverted 93%.

*Data from outside the gate point to the same error, and are not a separate proof.* The curves of Krenn et al. (2026), pulses of 1 ms, are open. Their class is *tuned* (section 42.1): the thresholds of B12 and of the profile were chosen with this source. The model was given the current steps and the noise floor of each person, and the same calculation. Medians, with the first and the third quartile.

| Ratio of currents | 8 people | 12 people | Model |
|---|---|---|---|
| 50% of Mmax over the threshold of 0.2 mV | 1.77 (1.71–2.00) | 2.08 (1.74–2.87) | 1.21 (1.19–1.86) |
| 25.5% of Mmax, the criterion of the article (its Table 2), over the threshold | 1.51 (1.41–1.65) | 1.68 (1.48–2.31) | 1.13 (1.12–1.73) |
| 95% of Mmax over the threshold | 2.74 | 3.59 | 1.55 (1.53–2.40) |
| 50% over 10% of Mmax, without the threshold | | 1.35 (1.28–1.45) | 1.14 |
| 95% over 10% of Mmax, without the threshold | | 2.05 (1.86–2.47) | 1.48 |

Four people (ID02, ID04, ID05 and ID11) are out of the first column, because their noise floor is 0.2 mV or more, and so the threshold of 0.2 mV cannot be read. The upper quartile of the model comes from those four floors: with the floors below 0.1 mV its ratio in the first line is 1.14 to 1.22.

*Measure 9 has the same cause, and a second error behind it.* The motor axons that fire at this current collide with the reflex. With them out of reach of the current the H reflex goes from 4–15% to 48–57% of Mmax. **The reflex without the collision, about 54% of Mmax, is above that of the
people (25%).** This is a finding, not an adjustment: widening the thresholds alone takes the reflex from too small to too large, and its size, that of the Ia synapses, would have to be seen together.

**Measures 1, 6, 8 and 10**

- **Measure 1, ΔF of the SOL (people 2.11 to 3.2 pps): the `gKQ` of the profile**, told above with measures 4 and 5.
- **Measure 6, CV of the torque: the slow part of the common command, which is of the scenario.** Without it (below 10 Hz) the CV is 0.44%, as it is 1.03%, and with twice its depth 1.92%, with the torque at 30% each time (seed 1; people 1.56 to 2.13%). Its depth was chosen with the coherence of
  the TA (section 37.10), so another depth moves that coherence too.
- **Measure 8, time to the peak of the twitch: it follows the contraction time of the units, and why the model is fast is not known.** With `TAU_FORCE` 10% longer in the three muscles it goes from 103 to 113 ms, which is inside the people, 107.7 to 124.5 ms (seed 1). That says what moves it, and not which is wrong. What is missing is the
  temperature of the muscle in the source, about 7 ms for 2 °C, or the twitch of single units of the soleus of people.
- **Measure 10, the second H reflex: the depression of the Ia synapses, tuned far from this interval.** People have 0.20 to 0.44. Medians of seeds 1 to 5: 0.54 as it is, 0.82 without the depression, further above them, and 0.05, below them, with the 2600 ms and 26% that serve pairs 1 to 5 s apart (section 14.7). The profile was tuned with trains of 0.1 to 5 Hz. Section 14.7 already
  shows that no pair of the two values gives pairs and trains together.

*The interval of the pairs of measure 10 was not exact.* The frequency of the stimulator is stored with four decimals, so the pairs came every 14 992.5 ms and not 15 000 (issue #264), and the windows of the second to the fourth pair were 7.5 to 22.5 ms late. With the real times:

| Second H reflex over the first | Published, step of the scenario / half | With the real times |
|---|---|---|
| calibrated | 0.542 / 0.541 | 0.542 / 0.541 |
| original | 0.953 / 0.930 | 0.953 / 0.929 |

**The verdict does not change**, and no seed moves by more than 0.0012. `compare.py` and the deposited predictions stay as they are.

**The stretch reflex (measure 12)**

People have 40.4 to 43.3 ms, the calibrated model 50.0 and the original 43.5, just above them. So each thing that differs between the two was exchanged, one at a time.

- **The runs are short: the first 6 stretches of the 20.** The latency of so few is not steady: in the saved runs of the gate, without any change, the blocks of 6 stretches of the calibrated model go from 41.5 to 53 ms. So one seed proves nothing here, and only the changes repeated in seeds 1 to 5 are used as a proof.
  Each is compared with the first 6 stretches of the same seed.
- **The background torque was matched**, by the command, because more background delays the response. It is given for each change.

*The synapses of the Ia afferents on the motoneurons.* The profile has 330 nS with a depression of 2500 ms and 7.5%; the original has 600 nS and no depression. Seeds 1 to 5:

| Model and change | Latency of each seed (ms) | Median | Difference in each seed (ms) | Background torque (N·m) |
|---|---|---|---|---|
| calibrated, none | 50, 50, 53, 52, 52 | 52 | | −9.5 (seed 1) |
| calibrated, the Ia synapses of the original | 47.5, 41, 44, 46.5, 42.5 | 44 | −2.5, −9, −9, −5.5, −9.5 | −10.4 to −10.6 |
| calibrated, the same and `gammaCa` 0 | 46, 47, 46, 45, 46 | 46 | −4, −3, −7, −7, −6 | −9.9 to −10.2 |
| calibrated, `gammaCa` 0 alone | 46, 41, 53, 50.5, 50.5 | 50.5 | −4, −9, 0, −1.5, −1.5 | −9.6 to −9.7 |
| original, none | 45, 42, 43.5, 43, 42.5 | 43 | | −9.8 (seed 1) |
| original, the Ia synapses of the profile | 42.5, 48.5, 45, 46.5, 46.5 | 46.5 | −2.5, +6.5, +1.5, +3.5, +4 | −8.6 to −8.8 |
| original, the same and `gammaCa` 0.3 | 47, 49, 45, 48, 49.5 | 48 | +2, +7, +1.5, +5, +7 | −9.1 to −9.2 |

- **The Ia synapses are a cause.** With those of the original the calibrated model answers earlier in the five seeds, by 8 ms in the median, although its background is a little higher, which delays the response. In the other direction the original answers later in four of the five seeds, by 3.5 ms in the median.
- **They do not explain everything.** 44 ms is still above people, and the 3.5 ms of the other direction are less than the 9 ms between the two models. With the calcium current exchanged too, the original goes 5 ms later, in the five seeds. The calcium current alone, taken out of the calibrated model, moves the seeds by 0 to 9 ms and the median by
  1.5: it proves nothing by itself. The strength and the depression of the synapse were exchanged together in these runs, so their shares are not known.
- **What moved little, in seed 1 only, 6 stretches.** The spindle, the velocities of the axons, the `gKQ`, the EMG of the units, the number of descending axons and the strength of the muscle, exchanged one at a time without matching the torque, left the calibrated model at 48 to 52 ms against 50, and the original at 42.5 to 47.5 against 45.
  With a noise of this size, they are not excluded.
- **The background alone.** With more command the burst of the Ia afferents comes later in both models (seed 1). Less command does not take the calibrated model to the 45 ms of the original: 53, 47.5 and 50 ms at three lower commands.

**What the version 4.15.0 may change: the options.** The maintainer decides. *Shown* means that a run moved the measure. No option has a value: it would come from the data in the fifth column, which are of class *tuned* (section 42.1) unless said. The twelve measures cannot choose a value and stay a test.

| Option | Where | What it would mend | What it makes worse, or may | Data from outside the gate to choose the value | Shown or hypothesis |
|---|---|---|---|---|---|
| A. A lower `gKQ` in the triceps surae | profile | 1 and 5 | The variation of the SOL (measure 4), shown. Four times the original, in version 4, left people in the rate at recruitment of the SOL at 10%, in the maximal torque and in the rate of the SOL at 30% (section 37.12) | Rates and ΔF of the SOL and the MG: Hug et al. (2021), Jenz et al. (2023), Mesquita et al. (2022), Dalton et al. (2009) | shown, 1 and 5 |
| B. Less independent noise in the weak contractions of the triceps surae | scenario | 4, in part: 10.2% with no noise, inside the people, and 41.6% with the K largest | The coherence between the units would rise: a hypothesis. At 10% that is a gain, because there it is below every person of Hug et al. (section 41.4); at 30%, where the noise was chosen, it stays as it is if the noise follows the level | Variation of the intervals and coherence of the same people at 10, 30 and 50%: Hug et al. (2021). At 10% the model is already more irregular than every person in the GM, 0.27 to 0.29 against 0.238 at most, and at 50% more regular than every person in the SOL (section 41.4) | shown, 4 |
| C. A deeper slow part of the common command | scenario | 6 | The coherence of the TA from 1 to 5 Hz, chosen with the same depth (section 37.10) | CV of the torque of the TA: Cudicio et al. (2022); of the force of the plantar flexors: Kouzaki and Shinohara (2010) | shown, 6, in seed 1 |
| D. A wider range of the thresholds of the motor axons | profile | 7 | It takes the reflex of measure 9 above the people, shown; the threshold of the H reflex below that of the M wave and the strength–duration curves (section 14.2) would have to be measured again | Curves of Krenn et al. (2026), by person; they chose the present thresholds | shown, 7 |
| E. The size of the reflex, that of the Ia synapses, chosen together with D | profile | 9 | Hmax/Mmax is inside the quartiles of Krenn et al. today and may leave them; the size and the latency of the stretch reflex | Hmax/Mmax and the two curves of Krenn et al. (2026) | shown that the reflex is too large without the collision; the mend is a hypothesis |
| F. A depression of the Ia synapses in which each pulse takes a fixed value (section 14.7) | engine | 10 | The trains of 0.1 to 0.5 Hz, which reproduce people today. It is a new equation, off by default | Pairs 1 to 10 s apart and trains: Özyurt et al. (2020), of class *compared*, Floeter and Kohn (1997), Ceñal Cisneros et al. (2026) | the cause is shown; the mend is a hypothesis |
| G. Slower twitches in the triceps surae | profile | 8 | The torque at each rate, its CV and the clonus: a hypothesis | Twitches of the SOL and of the MG apart: Vandervoort (1984) and Alway (1985); units of the MG: Garnett et al. (1979); temperature: White (1987) | that the time follows `TAU_FORCE` is shown; that it is too short in the units is a hypothesis |
| H. Ia synapses that act more during a contraction, by their strength or by their depression | profile | 12, in part: 44 and not 52 ms, against 43.3 at most in people | The strength alone has no room: at 360 nS Hmax/Mmax is already 0.64, against 0.47 to 0.54 in people (section 37.9). It pulls against E, which asks for a smaller reflex | Hmax/Mmax: Krenn et al. (2026); the stretch reflex of the SOL: van 't Veld et al. (2021b) and Tan et al. (2024). Whether these two give a latency by the same criterion was not checked | that these synapses move 12 is shown; that a value mends it and keeps the H reflex is a hypothesis |
| I. A rule of choice of the units like that of a decomposition | way of measuring | 2, and nearer in 4 and 5 | Measure 3 passes to the other side with every unit | see below | shown, 2 to 5 |

- **They are not independent.** A and B meet in measure 4, and D and E in measure 9: each pair is one choice, not two.
- **For the next test, the rule of the units is missing its source.** A recording finds units by the size of their potential and by their depth. The next test needs a rule that takes them in the same way, from a published source, fixed before any new data are seen. ReMoto already has the grid of electrodes and
  the decomposition (`pyremoto.hdemg` and `pyremoto.decomposition`, sections 33, 34 and 36); what is missing is the source and the rule.
- **A new version needs a new test.** The nine sources of the list were seen, so the next one uses the reserves of section 42.2, still closed, or sources published later.

**2026-12-31, one more closed source: the CMAP scans of the TA of Arora et al. (2026).** The maintainer decided it on this day, for now. It is not a reserve with a place in a group of section 42.2: no measure and no value in people were taken from it. It is closed by the same rule, that of the reserves in section 42.3.

- **What it is.** The sample of data of the repository `kelvinejones/CMAP-Scan-MUNE-Algorithms`, on GitHub, under the MIT licence: 54 files of CMAP scans (`.MEM`), each the response of a muscle to some hundreds of shocks of growing strength. As read on 2026-12-31, they are of healthy people of one centre, in two visits, of the TA and of the hand. The sample goes with Arora et al. (2026, IEEE Transactions on Biomedical Engineering, doi:10.1109/TBME.2026.3728251), which by its title is on the reliability and the agreement of the algorithms that count the motor units on such scans. The article is closed with it.
- **Why.** It measures the phenomenon of a reserve, the number of motor units of the TA (Almokdad et al., 2023), which is almost an input of the model. And the people may be the same. One author is in both articles. As read on 2026-12-31 in the public records of the two deposits, the repository is of the laboratory of that study, and its files have the label of the multicentre protocol in which one group of that study was measured. That they are the same people is a hypothesis, which nobody checked.
- **The rule.** Nobody compares ReMoto with these scans, nor with a number of the article, in any issue, and no value of the model is chosen with them.
- **What was read.** The description of the repository, the list of its files and its licence; and the title, the authors and the journal of the article, in Crossref. No file was opened, and the abstract was not read.
- **What does not change.** The gate that ran on 2026-12-30, its list and its reserves. This counts for the next test (the last point of the note of 2026-12-30 on the diagnosis).
- **Until when.** The maintainer reviews it when an issue needs these scans, by a dated note here.
- *Added on 2027-01-02:* **the scans of the TA are no longer closed for one use.** The maintainer allowed them to be opened for a third measure of the nerve in the second gate (issue #280), after the whole rule was written in section 42.6. The rest stays as above: nobody compares ReMoto with these scans before that gate runs, no value is chosen with them, and the scans of the hand and the numbers of motor units stay closed. **The rule refused the measure on the same day,** because the mean age of the nine people is above its limit. Its value was not calculated, and the scans are closed again.

**2027-01-01, a peak rate of the model that was read** (issue #194). While `delta-f-ta-ageing` was made again on version 5 of the profile, the summary of `delta_f` of pyremoto wrote the peak rate and the rates at recruitment and derecruitment of the tibialis anterior of seeds 1 to 4, and the values were read. They were not compared with people. The entry of the scenario, read again a few minutes before, has rates of the older adults of the open dataset OSF 3maut, a source already used and not one of the list or of the reserves. The command had been found before, by the torque alone, and nothing was changed after. The fields were then taken out of the files of the measure, which keep the ΔF and the counts of units. Measure 2 of the list, the peak rate of this muscle in young men, is one of the twelve of the first gate, whose results are known.

### 42.6 The second gate: the list and the rules (issue #280)

Written on 2027-01-02, before any run. The *gate* is the test of the ankle profile with data that took no part in its tuning. The first one ran on version 3 (section 42.5). This section prepares the second.

**The maintainer accepted the list and its rules on 2027-01-02, and they hold from that day.** They change only by a dated note before the tag, and never for a result of the model. The acceptance came before the maintainer had seen any result of version 5 in the twelve measures of the first gate. They were still running on that day, and their result was kept closed until this list was decided. No simulation was run for it, and no number of ReMoto was compared with a source of its list. A session that did not write it reviewed it on the same day, without seeing any result of the model, and this text has its corrections.

**The version tested is 5,** with the engine and the scenarios of release 4.15.0 (tag `v4.15.0`, [doi:10.5281/zenodo.25897517](https://doi.org/10.5281/zenodo.25897517)), which is public already. Another version needs a dated note before its runs, with the data that chose it, and none of those data may be of this list or of its reserves.

**What had been seen when this was written.**

- The result of the first gate and its diagnosis (section 42.5), and the lines that chose version 5 (sections 37.13 to 37.15). Among them are the rates, the variation of the intervals and the SD of the force of the triceps surae at 10, 30 and 50% of the maximum, and the latency of the stretch reflex.
- The values of people of the list below. Without them there is no list.
- The peak rate and the rates at recruitment and derecruitment of the tibialis anterior of version 5, in `delta-f-ta-ageing` (the note of 2027-01-01).
- **Not seen:** the twelve measures of the first gate with version 5. They were running on another computer on this day, only to compare the two versions. Who wrote this section did not open their files.

**What a source needed to enter:**

1. It was never used, and nothing says that its people are those of a used source.
2. Healthy adults, with a mean age from 18 to 50 years, and at least eight of them.
3. The whole article is open to read, with the condition, the calculation and the spread between people.
4. ReMoto measures it with the present engine and scenarios, with no new equation.
5. The measure is not an input of the model, and no value of the model weighs in the choice.

Of two sources for one measure, the one with values for each person comes first, then the one with more people, then the more recent. At most two measures come from one study.

**What changed after the search.** The conditions and the phenomena to look for were written before it. No value of the model weighed in what follows:

- **The third condition is as it was first written, but for a few hours it was not.** The article of measures 15 and 16 had not been read, and its data were open. So the first version of this list changed the condition to "a text or data", and the review asked to say so. Later on the same day the maintainer got the article, which is open (CC BY 4.0), and it was read. The wider condition was not needed, and was taken out.
- **Measures 14, 17, 22 and 23 are not among the phenomena fixed before.** Those were, near them, the rise of a rate between two levels and not the rate itself (14), the recruitment threshold in the triceps surae and not in the tibialis anterior (17), and Hmax/Mmax in the soleus and not in the medial gastrocnemius (23). The H reflex of the tibialis anterior (22) was there only as a reserve. They came with the sources that the search found.

#### The reserves, one by one

None was compared with ReMoto or chose a value since 2026-12-23.

| Reserve of section 42.2 or 42.5 | The doubt that kept it out | Now |
|---|---|---|
| variation of the intervals, SOL, Contreras-Hernandez et al. (2024) | how many people are behind the value | **solved:** 23 people at 10% and 21 at 40%, by the legend of its Fig. 4. At 10% it repeats measure 4, so the 40% enters |
| peak rate and brace height, SOL, Popesco et al. (2026), caffeine | the article could not be read | **solved:** it is open (CC BY 4.0) and was read on this day, after the review of this list. Enter |
| common input, MG, Hamard et al. (2023) | the force and the length of each recording are not given | open: stays a reserve |
| brace height, TA, Ugliara et al. (2026) | like the ΔF, it measures the persistent inward current | out: its source was compared in the first gate |
| time to the peak of the twitch, TA, Inglis et al. (2017) | the width of the pulse is not given | **harmless:** a width of up to 1 ms moves the time by less than 1 ms, and the interval is 12.6 ms wide. Enters |
| number of motor units, TA, Almokdad et al. (2023) | almost an input of the model; only the abstract was read | out, by the fifth condition |
| V wave, SOL, Brietzke et al. (2026) | missing points were filled with averages | accepted: 30 people, six sessions, and the same value within 0.05 in all of them. Enters |
| Hmax/Mmax, TA, Unger et al. (2019) | people with no reflex were left out | stays a reserve: Tallent et al. (2012) have more people and no such loss |
| size of M1, SOL, Thompson et al. (2019) | the window of the measure | **fixed here,** from the people of two studies (measure 24). Enters |
| intrinsic stiffness, Reynolds et al. (2024) | mechanical, not a reflex | stays apart: it gives no verdict to the stretch reflex |
| CMAP scans of the TA, Arora et al. (2026) | closed on 2026-12-31 | the maintainer allowed it to be opened on this day, for a third measure of the nerve, after the rule of measure 25 below was written. The rule refused it, by the age of the people |

**They are not enough.** For the motor pool they give four measures of two studies, two of them on a condition, and one weak reserve. For the nerve, one. For the H reflex, two. For the stretch reflex, one. With sources read on this day the list has twelve again.

#### The list

| # | Group | Phenomenon | Source | People | Mean ± SD | First quartile | Median | Third quartile |
|---|---|---|---|---|---|---|---|---|
| 13 | motor pool | variation of the intervals, SOL, at 40% | Contreras-Hernandez et al. (2024) | 21 | 18.55 ± 3.54 | 16.2 ᵃ | 18.6 ᵇ | 20.9% ᵃ |
| 14 | motor pool | rate of units with the same threshold, SOL, MG and LG, at 40% | Contreras-Hernandez et al. (2024) | 20 or 21 ᶜ | 10.56 ± 1.52 | 9.5 ᵃ | 10.6 ᵇ | 11.6 spikes/s ᵃ |
| 15 | motor pool | peak rate, SOL | Popesco et al. (2026), caffeine | 17 | – | 9.1 | 9.8 | 11.0 spikes/s |
| 16 | motor pool | brace height, SOL | Popesco et al. (2026), caffeine | 15 | – | 35.9 | 43.1 | 51.1% |
| 17 | motor pool | recruitment threshold, TA, in a trapezoid to 50% | Borzuola et al. (2023) | 17, 6 of them women | 30.8 ± 6.9 | 26.2 ᵃ | 30.8 ᵇ | 35.4% of the maximum ᵃ |
| 18 | motor pool | CV of the torque, plantar flexion, at 20% | Mazara et al. (2018) | 12 men | 1.42 ± 0.86 | 0.84 ᵃ | 1.42 ᵇ | 2.00% ᵃ |
| 19 | nerve | time to the peak of the twitch, TA | Inglis et al. (2017) | 20 men | 74.9 ± 9.4 | 68.6 ᵃ | 74.9 ᵇ | 81.2 ms ᵃ |
| 20 | nerve | half relaxation of the twitch, triceps surae | Zoughaib et al. (2026) | 18, 3 of them women | 99 ± 13 | 90.3 ᵃ | 99.0 ᵇ | 107.7 ms ᵃ |
| 21 | H reflex | V wave in the maximal contraction, SOL | Brietzke et al. (2026) | 30, 15 of them women | 0.46 ± 0.174 | 0.34 ᵃ | 0.46 ᵇ | 0.58 of the M wave ᵃ |
| 22 | H reflex | largest H reflex in a contraction of 10 to 15%, TA | Tallent et al. (2012) | 20 men | 13.2 ± 4.4 | 10.3 ᵃ | 13.2 ᵇ | 16.1% of Mmax ᵃ |
| 23 | H reflex | largest H reflex at rest, MG | Racinais and Cresswell (2013) | 14, 7 of them women | 37.6 ± 15.8 | 27.0 ᵃ | 37.6 ᵇ | 48.2% of Mmax ᵃ |
| 24 | stretch reflex | size of the first response, SOL, standing | Thompson et al. (2019) | 9 | 2.3 ± 0.9 | 1.7 ᵃ | 2.3 ᵇ | 2.9% of Mmax ᵃ |

ᵃ The mean ± 0.67 SD between people (section 42.3). In 19, 21 and 22 the mean is that of the days or sessions of the study, and the SD the pooled one of a day; in 18 and 24 the SD is the standard error times the square root of the number of people. ᵇ The mean, in the place of the median. In 15 and 16 the quartiles are those of the values of each person, by linear interpolation, with the mean over the units. With the median they were those of section 42.2: 9.3, 10.2 and 11.1 spikes/s, and the same numbers as here in 16. ᶜ The table of the article does not say how many people are behind the value; its Fig. 4 has 20 in the LG and 21 in the other two.

**How each one is measured.** All the contractions are isometric, and ReMoto takes the angle of the ankle of the study. *Known* says which values of the model near it these notes already have. Measures 13, 14, 18 and 20 are marked **not blind**: a value of version 5 or of its scenario is known so near that the result can almost be guessed. They stay, because to take them out for what is known would be to choose by the model, and the count without them is published beside the other. The scenarios and the rule of the units are in the next parts.

- **13, variation of the intervals of the soleus** ([doi:10.1152/jn.00391.2023](https://doi.org/10.1152/jn.00391.2023), CC BY 4.0). 25 people, 8 of them women, 28.6 ± 3.9 years. Prone, the knees extended, the ankle at 0°; the torque rises by 10% of the maximum per second to 40% and holds for 10 s; two contractions. The SD over the mean of the intervals in the 10 s of the hold, those above 250 ms left out, and the mean over the units.
  - *The value* is the mean and the SD drawn in its Fig. 4B, read by their pixels: 21 people. Its Table 3 has 18.28 ± 3.40 and does not say of how many. The figure also has a point for each person, but they lie over one another: of 31 fits of 21 points, the eight best give a third quartile from 21.2 to 23.3%, so the points were not used. They give a median from 16.6 to 17.7%, below the mean of 18.6% that stands for it here. The same reading gives the two gastrocnemii within 0.13% of the table.
  - *Units:* the study compares only units of the three muscles with the same threshold, within 1% of the maximum, and above 10%. So does ReMoto, among the 12 units of the SOL, 22 of the MG and 10 of the LG that the rule takes, the mean numbers of a person there.
  - *Known, not blind:* the same variation at 30 and 50%, in the lines that chose version 5. The noise and the slow input of its scenario were chosen at 30% with this variation, the coherence and the SD of the torque of other people (sections 40 and 41).
- **14, rate of the three muscles** (the same people, contraction and units). The mean rate in the hold of the matched units of each muscle, and the mean of the three muscles, which did not differ.
  - *Known, not blind:* the rates of each muscle at 30 and 50%, in the same lines.
- **15 and 16, peak rate and brace height of the soleus** ([doi:10.1152/jn.00611.2025](https://doi.org/10.1152/jn.00611.2025), CC BY 4.0; data [Zenodo 20510676](https://doi.org/10.5281/zenodo.20510676), CC BY 4.0). 24 people: 8 women, 26 ± 3 years, and 16 men, 26 ± 6 years. Those with no unit of the soleus have no value. Seated on a stool, the knee and the ankle at 90°, the foot and the thigh strapped; the angle of the hip is not given. After the maximal contractions, a triangle from 0 to 20% of the maximum and back, 10 s up and 10 s down. The session with the placebo, before the capsule.
  - *The rate* is smoothed by support vector regression, in a version of openHDEMG changed by the authors, whose values the article does not give. ReMoto takes the regression of measure 1, with the values of Beauchamp et al. (2022), whose group made this method.
  - *The peak rate* is the largest value in the contraction. Neither the article nor the description of its data says if it is that of the smoothed rate. Here it is, as in measure 2.
  - *The brace height:* on the way up, the smoothed rate in spikes/s against the torque in % of the maximum, and a straight line from the recruitment of the unit to the peak of its rate. It is the largest distance from that line to the curve, at a right angle to it, in % of the height of the right triangle that has the line as its longest side.
  - *Where the line ends.* The article says at the peak of the torque. The method that it follows, of Beauchamp et al. (2023, [doi:10.1088/1741-2552/acb1d7](https://doi.org/10.1088/1741-2552/acb1d7)), says at the peak of the rate. The example of the article, its Figs. 2D and 2F, draws the line to the peak of the smoothed rate, at some 18 and 15% of the maximum, before the 20% of the peak of the torque. The table of the data agrees: the two slopes, the distance and the value in % of each unit fit together only if the line ends earlier than the 20%, at 17% in the median of the units of the soleus. So ReMoto takes the peak of the rate.
  - **A cut that the article does not give.** In the table of the data, the value in % is there only for units whose distance, before it is made a %, is 1 or more: none of the 660 units with a value, in the three muscles and all the moments, is below it. Of the 93 units of the soleus used here, 59 leave by this cut and five more have no value: in four of them the curve is below the line, and in the other the table has no first slope. 29 units of 15 people stay. So the measure is of the units that bend clearly, and the value of all the units would probably be lower.
  - *The same cut in ReMoto:* a unit has a brace height if the curve is above the line and the distance, with the two axes in those units, is 1 or more. The limits of Beauchamp et al. hold too: a unit leaves with fewer than ten spikes, with more than 200%, or if the peak of its rate comes after that of the torque.
  - *One person* is the mean over the units with a value. The article says so of the brace height, for its correlations, and does not say it of the peak rate, where the mean is a choice of this list. Until the article was read, this list had the median, the statistic of the first gate.
  - *Units:* those that the study found again in at least two of its three moments. Its grid is of the kind of 13, 14 and 17, on the medial part of the muscle. K = 5 in both: 93 units with a rate in 17 people, 5.5 per person, from 1 to 12. In 16 the cut comes after the K units are chosen.
  - *A difference between the article and its data.* Its Table 2 gives 73 units of the soleus to the placebo and 90 to the caffeine. The data have these two numbers in the second moment, with the names the other way round. The rates of the table are those of the data with the names as they are (here, 9.7 ± 2.5 spikes/s over the units). Before the capsule the name of the session changes the recording, and not the condition. Its Fig. 5A has the names of the brace height the other way round too: see *Which recording of Popesco et al. counts in 15 and 16*.
  - *The file:* `Data_caffeine_MUpair.csv`, SHA-256 6fb17605, which has the sheet of the units (`datasets/popesco2026a.md`).
  - *A condition that ReMoto does not have as it was:* the knee was bent, as in 18, so the gastrocnemii gave less force than in the model, which has no knee.
  - *Known:* no peak rate and no brace height of the soleus in a triangle are in these notes. The ΔF of a like contraction is measure 1.
- **17, recruitment threshold of the tibialis anterior** ([doi:10.3389/fphys.2023.1212453](https://doi.org/10.3389/fphys.2023.1212453), CC BY). 17 people, 28 ± 5 years. Seated, the hip and the knee at 90°, the ankle at 0°; the torque rises by 5% of the maximum per second to 50% and holds for 10 s. It is the condition without exercise before it, which came in a random order among the others, 10 min after the last one. The force at the first spike of each unit, in % of the maximum, and the mean over the units. The article gives one point per person in its figure, and its SD is half that of pooled units in another study of the muscle, so it is taken as the SD between people.
  - *Units:* only those found again in the four conditions, some 15 per person at each level (776 units of 17 people at 35, 50 and 70%). K = 15. The grid was on the distal part of the muscle, placed by palpation and not by distances, so ReMoto leaves it at the centre that `grid_emg` has.
  - *Known:* the thresholds of earlier models in a trapezoid (section 15), and that of version 3 in a triangle to 20%, which is measure 3.
- **18, CV of the torque in plantar flexion** ([doi:10.1016/j.jshs.2018.05.001](https://doi.org/10.1016/j.jshs.2018.05.001), open). 12 men, 25 ± 4 years. Seated, the hip at 90° and the knee at 100°, the ankle at 5° of dorsiflexion; a hold of 12 s at 20% of the maximum. The SD over the mean from 7 to 11 s, with no filter named.
  - *The value* is the mean and the standard error, 1.42 ± 0.25%, drawn in its Fig. 3B and read by their pixels. The text has no number for it. The SD comes from the value that was read, without rounding it first: 0.248 × √12 = 0.86. Four bars of the figure are at 20%: this is the one of the isometric contraction (ISO) that matched the torque (20% TC). Its SD is more than half of its mean, so the values of the people are probably skewed, and the quartiles and the median taken from the mean and the SD are rough.
  - *Two conditions that ReMoto does not have as they were.* The 20% is of the torque from 6.5 to 7 s of a maximal contraction of 12 s, and not of its peak, which is higher. And the knee was bent to take force from the gastrocnemii, while the model has no knee: its torque is that of the three muscles. ReMoto holds 20% of its maximum. The ramp is not given, and here it rises by 10% of the maximum per second.
  - *Known, not blind:* the SD of the force at 10, 30 and 50%, in the lines that chose version 5, and the slow input of the scenario, as in 13.
- **19, time to the peak of the twitch of the tibialis anterior** ([doi:10.1007/s00421-016-3495-7](https://doi.org/10.1007/s00421-016-3495-7), CC BY 4.0). 20 men, 24 ± 2.4 years. Seated, the hip and the knee at 90°, the ankle at 20° of plantar flexion; pulses on the fibular nerve above the largest response. From the start of the M wave to the peak of the torque.
  - *Two cautions.* The mean goes from 68.7 to 79.6 ms between the three days, almost the width of the interval. And the contraction time of each unit is an input of the model: the time of the whole muscle is not, but it follows them closely, so a hit says more of the values taken for the units than of the model.
  - *Known:* none for the whole muscle. The same time in the plantar flexors is measure 8.
- **20, half relaxation of the triceps surae** ([doi:10.1002/mus.70172](https://doi.org/10.1002/mus.70172), open). 27 ± 8 years. The knee extended and the ankle at 0°; eight pulses of 0.2 ms, about 1 s apart, at the plateau of the torque. Four came before any maximal contraction. The other four came after one, 10 min of rest and a twitch that checked that its effect had gone. The torque with a moving mean of 10 ms, and the time from its peak to half of it. The pads were on the muscle, and not on the nerve: at the plateau both reach every axon, so ReMoto stimulates the nerve above every threshold.
  - *Known, not blind:* the twitch of a unit in the model is a filter of the second order with one time (`TAU_FORCE`), so the time to the peak, measure 8, almost fixes the half relaxation too. Also 145 ms in the muscles of E9, which are not those of the profile, compared there with other people (section 28.1).
- **21, V wave** ([doi:10.1007/s00421-026-06485-2](https://doi.org/10.1007/s00421-026-06485-2), CC BY 4.0). Seated, the hip, the knee and the ankle at 90°; a pulse of 1 ms at 1.5 times the current of the largest M wave, above 90% of a maximal contraction. Six contractions of 5 s, 3 min apart. The largest size from peak to peak from 30 to 60 ms after the pulse, over the M wave of the same pulse. The article does not say how it joins the six contractions: their mean is a choice of this list. The value is the mean of the six sessions, which go from 0.44 to 0.49.
  - *ReMoto:* the maximal contraction of section 46.1, held for the run, and six pulses 9 s apart, the first at 2 s. The synapses of the Ia fibres lose strength at each pulse and recover with a time constant of 2.5 s, so after 9 s 97% of the loss is gone. The mean of the six.
  - *Known:* none.
- **22, largest H reflex of the tibialis anterior** ([doi:10.1371/journal.pone.0035930](https://doi.org/10.1371/journal.pone.0035930), CC BY). 24 ± 3 years. Seated, the hip at 90°, the knee at 120° and the ankle at 90°; pulses of 1 ms on the fibular nerve during a contraction of 10 to 15% of the maximum. The mean of the three largest reflexes of the curve, over the largest M wave of the curve.
  - *ReMoto:* the same curve at 12.5%, with one pulse in each run, so that no loss of strength is left from the pulse before.
  - *Known:* none.
- **23, largest H reflex of the medial gastrocnemius** ([doi:10.1002/phy2.19](https://doi.org/10.1002/phy2.19), CC BY). 29 to 34 years, at the normal temperature. Seated, at rest, the knee at 100° and the ankle at 90°; pulses of 1 ms on the tibial nerve, one in each run in ReMoto.
  - *Known:* none in this muscle. In the soleus the same ratio is a line that chose the profile, and it gave the strength of the Ia synapse, which the three muscles share.
- **24, size of the first response to a stretch** ([doi:10.1007/s00221-019-05603-1](https://doi.org/10.1007/s00221-019-05603-1), open). The nine people with no injury, 30 to 68 years, 46 ± 12. Standing; the ankle turns 6° up at 250°/s, at least 5 s apart. How many turns each person had standing is not given (10 to 15 while walking). The size from peak to peak over that of the largest M wave.
  - *The turn in ReMoto:* from 0°, as the study does not give the angle, in a straight line of 24 ms, as it gives only the size and the speed. The plate is held until 500 ms after the start and comes back in 700 ms, as in measure 12. Nine turns in one run, 5 s apart, the first at 4 s: with more, the run at half the step would pass the limit of the engine.
  - *The size:* the largest difference between two points of the mean raw EMG of the nine turns, **from 35 to 65 ms after the start of the turn**.
  - *Where the window comes from.* The study gives no window, and the reserve of section 42.2 stopped at this. Horslen et al. (2018, [doi:10.1113/JP276459](https://doi.org/10.1113/JP276459)), with 40 people standing, looked for the peak of this response from 35 to 55 ms and for its end up to 65 ms. In the nine people its centre is at 56.8 ms and that of the next response at 73.7 ms, and the middle of the two is 65 ms.
  - *The window does not move to follow the model.* Who wrote it knew that the response of version 5 is late (49.6 ms in the mean of seeds 1 to 5, against 40.4 to 43.3 ms in people, section 37.15). What comes after 65 ms is not counted. If the mean rectified EMG does not pass that of the background by 3 SD inside the window, there is no first response, and its size is zero.
  - *The background* is found by the EMG, and not by the torque, which the study does not give: the mean rectified EMG of the 50 ms that end 2 ms before the turn is 1.4% of the mean rectified EMG of the largest M wave, to within 0.1. That of the M wave is the mean over 13 ms from its start, in the same contraction. Both lengths are those of the same kind of recording in Brangaccio et al. (2025, [doi:10.1007/s00221-025-07149-x](https://doi.org/10.1007/s00221-025-07149-x)), with the M wave from 7 to 20 ms and the background from 52 to 2 ms before the pulse.
  - *Known:* the size over the background in another posture and with other stretches (section 25), and the latency.

**What the list does not test.** No measure of the twelve says which axons a current reaches: 19 and 20 follow the muscle after the nerve. That is what version 5 changed most in the nerve, and measure 7 tested it. No open source, never used, was found with the growth of the M wave against the current and its spread between people in an article. The latencies are not there, because they repeat measures 11 and 12, and neither is the coherence, but for a reserve.

#### A third measure of the nerve: the rule, written before the data were opened

Written on 2027-01-02, after the maintainer allowed the data of Arora et al. (2026) to be opened, and **before any of its files was opened**. The rule goes to the public branch in a commit of its own, and the values of the people in a later one. After the data are seen the rule does not change. If it does not serve, the measure leaves, and that is written here.

**The measure is 25, the relative range of the currents in the tibialis anterior.** The current of the pulses on the fibular nerve goes down little by little, and the M wave with it (a *CMAP scan*). S₅, S₅₀ and S₉₅ are the currents that give 5, 50 and 95% of the largest M wave. The measure is 100 × (S₉₅ − S₅) / S₅₀, in %: how far apart the currents that reach the axons are. It has no unit, so it does not depend on the skin or on the size of the electrodes as a current in mA does.

- **Where the calculation comes from.** The relative range is that of Stikvoort García et al. (2022, [doi:10.1002/mus.27469](https://doi.org/10.1002/mus.27469)). How each current is read is from Maathuis et al. (2012, [doi:10.1186/1749-7221-7-4](https://doi.org/10.1186/1749-7221-7-4)): that of the response closest to the level. Both are on other nerves and other people, and no number of theirs is used.
- **What was read of the source:** the description of the repository `kelvinejones/CMAP-Scan-MUNE-Algorithms`, the names and the sizes of its files, and its script that reads the format; the abstract of the article ([doi:10.1109/TBME.2026.3728251](https://doi.org/10.1109/TBME.2026.3728251)) and that of Sørensen et al. (2023, [doi:10.1016/j.clinph.2023.04.008](https://doi.org/10.1016/j.clinph.2023.04.008)), on the same kind of recording in the same 15 centres. They give the number of motor units, and nothing on the currents. By the size of its lists, the sample has nine people in two visits.

**The value of one scan.**

1. Only the scans that the two lists of the tibialis anterior of the repository name, `TA-1` and `TA-2`. Those of the hand are not opened.
2. The largest M wave is the mean of the responses that the file marks as before the scan, at the largest current.
3. S₅, S₅₀ and S₉₅ are the currents of the responses of the scan closest to 5, 50 and 95% of it. If two or more are equally close, the mean of their currents.

**A scan leaves** if one of these holds, and for no other reason. No scan and no person leaves for the value of the measure.

- The script of the repository finds no currents and sizes in it, or fewer than 100 responses in the scan.
- It has no response below 5% or none above 95%.
- The mean of the responses after the scan, which have only noise, is above 2.5% of the largest M wave.
- The mean of the responses at the highest 5% of the currents of the scan is more than 10% away from the largest M wave: something moved or changed on the way.

**The value of one person** is the mean of the two visits, or the one visit that stays. The quartiles are over the people, one value each, with the interpolation of the first gate (section 42.3).

**The measure is refused** if one of these holds:

- fewer than eight people have a value, or more than a third of the scans left;
- the files say that one of the people is not healthy, or the mean age is not from 18 to 50 years. The ages are those of the files. If these have none, it is the mean age that the article gives for that centre, or for all its people, and the text says so. With no age at all, it is refused;
- the width of the pulse is neither in the files nor in the article, or is not the same in all the scans;
- something shows that the people are those of a source already used.

**In ReMoto.** The scenario `h-reflex-m-wave`, at rest, the ankle at 0°, with the pulse on the fibular nerve and the width of the recordings. One pulse in each run, at currents 0.5% apart, from one that reaches no axon to one that reaches all. The size is that from peak to peak of the raw EMG from 2 to 20 ms. The same three currents and the same calculation, in the seeds and at the steps of the other measures. The comparator takes `legacy-h-reflex-m-wave`.

- *Units:* none. It is the whole muscle.
- *Known, not blind:* the spread of the thresholds of the axons, 15% of each one in all the nerves, is an input of the model. Version 5 took it from the currents that give 10, 50 and 90% of the M wave of the soleus in other people (section 14.8), and the same ratios of the model in the soleus are in these notes. So a hit says that the spread chosen in one nerve serves in another. No such value of the tibialis anterior is known.

**If it enters,** the nerve has three measures, needs two hits and has a verdict. If it is refused, the nerve keeps its two measures, with the hits and no verdict.

**The result, on the same day: the rule refuses the measure, by the age.** The 18 scans of the two lists were opened after the commit with the rule. They are of nine healthy people, each in two visits, of 23, 43, 44, 47, 53, 56, 59, 66 and 75 years. Their mean age is 51.8 years, and the limit is 50. Without those above 50 there would be four people, and the rule asks for eight.

- **So measure 25 does not enter.** The nerve keeps its two measures, with the hits and no verdict, and the list still does not say which axons a current reaches.
- **The value was not calculated,** for anyone, and the limit was not moved. To move it now would be to choose a rule after the data.
- **What was seen:** the heads of the files, with the age, the sex and the muscle; the currents at the ends of each scan and the sizes of its first responses; and, in one of the files, the three currents that its program had written. The width of the pulse was looked for and is not in them.
- **The scans are closed again,** by the rule of 2026-12-31. The 148 people of the article are of 15 centres, and the repository has those of one.

#### The scenario of each measure

One rule chose them: the scenario that the first gate used for the same muscle and the same kind of measure, now as release 4.15.0 has it, with version 5 of the profile. The experiment sets the angle, the level and the course of the contraction, the pulse and the turn, and the table says what else it switches on.

| # | Scenario | As in measure | What the experiment switches on | Noise of each motoneuron | Slow input | Muscle |
|---|---|---|---|---|---|---|
| 13, 14, 18 | `coherence-triceps-30-mvc-noise` | 4 and 5 | – | on | on | summed twitches |
| 15, 16 | `trapezoid-triceps` | 1 | – | none | none | summed twitches |
| 17 | `delta-f-ta` | 3 | – | none | none | summed twitches |
| 19 | `h-reflex-m-wave` | 8 | the pulse on the fibular nerve | none | no command | summed twitches |
| 20 | `h-reflex-m-wave` | 8 | – | none | no command | summed twitches |
| 21 | `maximal-contraction-triceps` | the maximum of 1 | the Ia fibres of the three muscles, and the pulse on the tibial nerve | none | none | summed twitches |
| 22 | `delta-f-ta`, with a constant command | 3 | the Ia fibres of the muscle, and the pulse on the fibular nerve | none | none | summed twitches |
| 23 | `h-reflex-m-wave` | 9 | the Ia fibres of the medial gastrocnemius | none | no command | summed twitches |
| 24 | `legacy-stretch-reflex` with the profile | 12 | – | none | none | Hill type |

- **The noise and the slow input are those of the scenario at every level,** with no new fit. The noise is a train of its own in each motoneuron, 125 inputs/s. The slow input goes from 1 to 5 Hz, with a depth of 7% of the command and three quarters of it common to the three muscles. Both were chosen at 30% of the maximum.
- **The sensory fibres of 21 to 24.** Only the Ia fibres are on. The II and the Ib fibres and the `gII` interneurons are off, as in those scenarios. In 21 to 23 the spindle gets no length and only the pulse makes the fibres fire, so the fusimotor activity plays no part. In 24 it is none, as in measure 12.
- **The pulse on the fibular nerve.** The profile gives the rule of the width of the pulse for the tibial nerve only. 19 and 22 take the same rule for the fibular nerve.
- **The comparator** of the first gate runs here too, on the scenario that each one was written from: `legacy-trapezoid-triceps` (13 to 16, 18 and 21), `legacy-delta-f-ta` (17 and 22), `legacy-h-reflex-m-wave` (19, 20 and 23) and `legacy-stretch-reflex` without the profile (24). It has the same fibres on, and no noise nor slow input, as in measures 4 and 5.

**13 to 18 count with the sensory fibres off.** The maintainer decided it on this day. The only reason is to keep the condition of the first gate. In people the fibres are on, and with them on version 5 is not better than version 3: 9 of 16 lines inside people, against 10 (section 37.15). So:

- the verdict of the motor pool says "with the sensory fibres off", and has beside it the count with them on, which gives no verdict;
- with them on, the Ia, Ib and II fibres of the muscles that contract are on, the muscle is of the Hill type, without which the spindle gets no length, the fusimotor activity is 50 (dynamic) and 48 (static) spikes/s, and the ramp starts at 3 s and not at 1 s. The `gII` interneurons are off, because with them on the model fires at rest (issue #281). The maximal torque and the command of each level are found again in this condition.

#### A reserve that enters

A reserve enters only before the tag, when a measure of its group leaves, by a dated note and in the order of the table. The rule of section 42.2 holds: it repeats no phenomenon of the list.

| Group | Phenomenon | Source | Value in people | Why it is a reserve |
|---|---|---|---|---|
| motor pool | common input, MG | Hamard et al. (2023) | as in section 42.2 | its doubt is open, and it enters only if the article solves it |
| motor pool | rate on the plateau, TA, in a trapezoid to 50% | Borzuola et al. (2023) | 21.8 ± 3.9 spikes/s (17 people) | rates of this muscle with version 5 were read; the second measure of that study |
| H reflex | largest H reflex in a contraction of 25%, SOL | Grosprêtre et al. (2016) | 0.38 ± 0.05 of Mmax (12 people) | fewer people than 22 and 23 |
| H reflex | Hmax/Mmax, TA, at 10% | Unger et al. (2019) | as in section 42.5 | in the place of 22 |
| H reflex | mean of reflexes 2 to 10 over the first, in a train of 10 Hz, SOL | Alvarado-Navarrete et al. (2023) | 0.26 ± 0.15 (19 people) | its second reflex is measure 10 |

- **The rate on the plateau of the TA does not count towards the five measures** that a verdict of the motor pool needs, because rates of that muscle with version 5 had been read. If it enters, it is a hit or a miss marked as not blind.
- **The stretch reflex has no reserve.** The intrinsic stiffness of Reynolds et al. (2024) is mechanical, and was measured so as to leave the reflex out. It never gives a verdict to this group, and without measure 24 there is none.

#### The rules that change

The rules of section 42.3 and the decisions of section 42.4 hold, but for these. No reason here is a result of version 5 in a measure of the list. What was known near them is said in *Known*, above.

| Rule | First gate | Second gate | Why |
|---|---|---|---|
| **The units** | the K largest units that fire, by the force of the twitch | the K units that fire in the contraction and have the largest action potential on the skin. Then the selection of the study itself (the same threshold in 13 and 14) | every study of the list found its units by decomposing the EMG of a grid of electrodes. Such a recording finds the units with the largest and most distinct potentials, and these depend on the depth too. In a whole pool the strongest units are the last recruited, and that weighed in measures 2 to 5 (the diagnosis of 2026-12-30) |
| **What may enter** | a source never used | the same, and no measure whose muscle, level and calculation the first gate had | its value in the model is known: with version 3, and soon with version 5 |
| **The seeds** | 1 to 5 | 11 to 15, for the maximal torque too | seeds 1 to 5 chose version 5, and seeds 6 to 10 checked it |
| **The value of one person** | the median over the units | the statistic of the source, which is the mean over the units in 13 to 17 | so that both sides are the same calculation |
| **The background of measure 24** | by the torque | by the EMG | the study gives the EMG, and not the torque |
| **What is said of each measure** | hit or miss, and the distance to the median of people | hit, near or far, and the same distance | a miss by little is not a miss by much. The verdict counts only the hits (decided by the maintainer on this day) |
| **The nerve** | a verdict with two measures | with two measures, the hits and no verdict | a model with a chance of one in four in each measure would pass 44% of the time, and 19 and 20 test only the twitch (decided by the maintainer on this day) |

**How many units, K.** It is the number that the study gives for one person: the mean, in 13 to 17. If fewer than K units fire, all of them enter.

**The same threshold, in 13 and 14.** The threshold of a unit is the torque at its first spike, in % of the maximum, and it is above 10%. Among the K units of each muscle, a unit stays if each of the other two muscles has one within 1% of the maximum of it. The study does not say whether one unit can serve two others. Here it can, and it counts once.

**The size of a potential on the skin** is the largest from peak to peak over the electrodes of the grid that `grid_emg` of pyremoto puts on the muscle, with no noise. `grid_emg` draws the fibres of each unit, and its `seed` is the seed of the run.

- **The grid** of 13 to 17 is that of the three studies: 13 rows by 5 columns, 8 mm apart, electrodes of 1 mm, and none in one corner. They placed it by marks on the leg, which the model does not have. Its centre stays where `grid_emg` puts it: over the middle of the muscle, 10 mm from the middle of the end plates.
- **Where the rule comes from.** Caillet et al. (2023, [doi:10.1523/ENEURO.0064-23.2023](https://doi.org/10.1523/ENEURO.0064-23.2023)) decomposed the same recordings with grids of several sizes: the smaller and the sparser the grid, the fewer units are found, and the fewer of those recruited early. In ReMoto, with the noise 30 dB below the signal, the decomposition finds 12 to 13 of the 20 units of the tibialis anterior with the largest potentials, and none after the 31st (section 36).
- **Why not the decomposition itself.** It would be closer to the study. But in ReMoto it was tested only in the tibialis anterior, its result depends on the level of the noise, and with the noise 20 dB below the signal it keeps units that do not exist (section 36). The order by the potential needs no noise and no threshold.
- **Published too, and not counted:** the result with every unit that fires, and in measure 17 the one with the units that the decomposition finds.
- **It still leans to the strong units.** `grid_emg` gives each unit a number of fibres that follows the force of its twitch, so a strong unit has a larger potential, and only the depth and the place under the grid mix the order. Recordings lean the same way. How far the two orders differ in the pools of the profile was not computed: it needs a run, and it changes nothing in the rule.
- **Its limits.** The conductor of `grid_emg` is flat, and its fibres are those of the tibialis anterior. For the soleus and the gastrocnemii the length of the fibres and the fat under the skin have to be chosen from a source, before the tag and by a dated note. It is below, in *The fibres and the fat of the triceps surae*.
- **If the rule gives no unit** in a seed, no matched units in 13 and 14, or none above the cut in 16, that seed has no value. With fewer than three seeds with a value, the measure is a miss.

**What does not change:** the median of five seeds between the quartiles, at the step of the scenario and at half of it; `subjectSeed` not set; the force as a fraction of the maximal torque of section 46.1; the command found by the torque alone, within 1%; the stimulus as in people; changes only by a dated note before the tag, and never for a result of the model; the distances to the median of people published.

**The notes of section 42.5 that hold here too:**

- the comparator, with its maximal contraction at 250 spikes/s, and its distance to people beside that of the profile (2026-12-24 and 2026-12-27);
- the predictions deposited on Zenodo before they are compared (2026-12-24 and 2026-12-29);
- half the step, with the torque and the command found at the step of the scenario, and the current found again at each step (2026-12-24);
- when a unit fires, the M wave from 2 to 20 ms and the H reflex from 20 to 50 ms, the three muscles on in the twitch of the triceps surae, and the triangle from zero (2026-12-24 and 2026-12-25). In 21 the window is that of the study;
- the maximal torque of each configuration (2026-12-23), and how far it is looked for (2026-12-26);
- a defect of the engine found after the run: the verdict stands, and both results are published (2026-12-27);
- the sources published after the tag, in a group apart. The date on which that search closes goes into the note of the tag.

**They do not hold:** the version and the tag of the first gate, its K units by the force of the twitch, and the 20 turns, 2.3 s apart, of measure 12.

**One tag, before the first run,** holds this list, its rules and the code of the analysis. The model and the engine are those of release 4.15.0.

**One size of the person:** the standard person of the model, in every measure. Issue #272 is on the size of the person, and if the model gains one before the tag, this list does not use it. The measures that a size would move most are 24, by the length of the foot and of the muscle, and 21, by the length of the nerve; 19 and 20 follow if the size changes the muscle; the others are fractions of the person's own maximum, or rates.

**Closed from this day:** nobody compares ReMoto with a number of a source of this list or of its reserves, in any issue, and no value is chosen with them. The rule is that of section 42.3.

#### How many hits are enough

The same as in the first gate: at least half in each group, each group with its own verdict. A harder bar would fail a real person too often, and a lower one would come right after a failure. The chances below suppose independent measures.

| Group | Measures | Hits needed | Chance of a person taken at random (1 in 2 each) | Chance of a model with 1 in 4 each |
|---|---|---|---|---|
| motor pool | 6 | 3 | 66% | 17% |
| motor pool, if it loses one | 5 | 3 | 50% | 10% |
| H reflex | 3 | 2 | 50% | 16% |

- **The measures of one study are not independent.** If 13 and 14 always went together, and 15 and 16 too, the chances of the motor pool would be 62% and 23%.
- **Fewer than five measures in the motor pool:** no verdict, as in section 42.4.
- **The nerve with two measures:** the hits, and no verdict.
- **The stretch reflex has no verdict that version 5 can pass, and this gate is not a blind test of it.** The note of 2026-12-23 asks for both, the latency and the size, when the size enters. The latency of version 5 is known to be later than in people (section 37.15), and it is measured again here. While it misses, the group does not pass, whatever the size. The size is published as a hit or a miss, and never as a pass.
- **Beside the count:** the count without the measures that are not blind (13, 14, 18 and 20), with no verdict.
- **The twelve measures of the first gate** are published beside the second one, marked as seen, and count in nothing.

#### Hit, near or far

Decided by the maintainer on 2027-01-02, before any run. A miss by little is not the same as a miss by much, so each measure is published with one of three words. **The verdict counts only the hits, as before.**

- **Hit:** the median of the five seeds is between the quartiles of people, at the two steps. Nothing changes here.
- **Near:** it is not a hit, and at the two steps the median is not more than one SD between people away from their mean.
- **Far:** all the rest, and also a measure with no value.

If the values of people are normal, half of them are a hit, 18% are near and 32% are far.

| # | Mean ± SD between people | Near from | Near to |
|---|---|---|---|
| 13 | 18.55 ± 3.54 | 15.0 | 22.1% |
| 14 | 10.56 ± 1.52 | 9.0 | 12.1 spikes/s |
| 15 | 9.87 ± 1.63 ᵈ | 8.2 | 11.5 spikes/s |
| 16 | 43.57 ± 10.18 ᵈ | 33.4 | 53.8% |
| 17 | 30.8 ± 6.9 | 23.9 | 37.7% of the maximum |
| 18 | 1.42 ± 0.86 | 0.56 | 2.28% |
| 19 | 74.9 ± 9.4 | 65.5 | 84.3 ms |
| 20 | 99 ± 13 | 86 | 112 ms |
| 21 | 0.46 ± 0.174 | 0.29 | 0.63 of the M wave |
| 22 | 13.2 ± 4.4 | 8.8 | 17.6% of Mmax |
| 23 | 37.6 ± 15.8 | 21.8 | 53.4% of Mmax |
| 24 | 2.3 ± 0.9 | 1.4 | 3.2% of Mmax |

ᵈ Of the values of each person, which also gave the quartiles of the list.

- **The comparator** has the same three words.
- **The first gate does not get them.** Its results are known, and a band made now would be made after them.

#### Which recording of Popesco et al. counts in 15 and 16: a rule written before the look

Written on 2027-01-02, after the maintainer accepted the list, and sent to the public repository before the data were opened again. A second reading of the values, by another session, found a doubt in the names of the two recordings before the capsule.

- **The doubt.** This list takes the units that the file calls *placebo* in the first moment: 29 units have a brace height. In Fig. 5A of the article, that reading found 29 points under *caffeine, Pre* (23.7 to 78.7%, mean 44.0, SD 14.8) and 41 or more under *placebo, Pre* (18.6 to 72.3%, mean 43.4, SD 14.2). So the figure may call caffeine what the file calls placebo, as the numbers of units of Table 2 do.
- **The test.** For each of the two recordings of the soleus in the first moment of the file, over the units that have a brace height in %: how many they are, the lowest, the highest, the mean and the SD. A recording is that of *caffeine, Pre* if it has 29 units, and the four values are within 1 point of those read. It is that of *placebo, Pre* if it has 41 units or more, and the lowest and the highest are within 1 point. The mean and the SD do not count there, as points that lie over one another were not all read.
- **The rule.** Each of the two measures takes the recording that the article calls placebo, before the capsule, in the place where the article gives that measure. For the peak rate this is Table 2, whose 9.7 ± 2.5 spikes/s are those of the units that the file calls placebo. So 15 keeps its value in every case. For the brace height it is Fig. 5A:
  1. *The names agree* (the file's placebo is the figure's placebo, and its caffeine the figure's caffeine): nothing changes.
  2. *The names are the other way round*, in both recordings: 16 takes the recording that the file calls caffeine, with the same calculation. The new quartiles go to the maintainer before they enter the list.
  3. *Anything else:* the data do not decide. 16 stays as it is, and the doubt is said beside it.
- **In the cases 2 and 3** the other recording is published beside each measure and does not count.
- **What was known when this was written.** The 29 units of the file's placebo, its quartiles, and the numbers of units and the mean ± SD of the rate of each recording, which the first examination of the file had printed. The quartiles of the other recording had not been calculated, for either measure. No result of the model in these two measures exists.
- **Why it matters little.** Before the capsule nobody had taken anything. The two recordings are of the same people, in the same task, on two days.

**The result, on the same day, after the rule was public: case 2.** The names are the other way round, in both recordings.

| Units of the soleus with a brace height, first moment | How many | Lowest | Highest | Mean ± SD over the units |
|---|---|---|---|---|
| read in Fig. 5A, *caffeine, Pre* | 29 | 23.7 | 78.7 | 44.0 ± 14.8 |
| in the file, *placebo* | 29 | 23.72 | 78.73 | 43.96 ± 14.81 |
| read in Fig. 5A, *placebo, Pre* | 41 or more | 18.6 | 72.3 | 43.4 ± 14.2 |
| in the file, *caffeine* | 42 | 18.61 | 72.24 | 43.43 ± 14.06 |

So the article does not use one set of names. Its Table 2 gives the peak rates with the names of the file. Its numbers of units there are those of the second moment, with the names the other way round (73 and 90 in the soleus, 157 and 159 in the medial gastrocnemius), and so is the brace height of Fig. 5A. Its SSD does not come out of the file with either set of names. Only its authors can say which are right.

| Measure, by person | The file's *placebo*, which counts | The file's *caffeine*, which does not |
|---|---|---|
| 15, peak rate (spikes/s) | 9.1, 9.8 and 11.0 (17 people, 93 units) | 9.5, 10.7 and 11.2 (13 people, 69 units) |
| 16, brace height (%) | 35.9, 43.1 and 51.1 (15 people, 29 units) | 38.9, 42.3 and 50.5 (13 people, 42 units) |

**The decision: the list stays as it was accepted.** The rule above, written before the quartiles of the other recording were calculated, would change the recording of 16. The maintainer preferred, on the same day, not to touch the accepted list, before any run and with the two ranges in sight. So the rule was not followed in its case 2:

- 15 and 16 keep the recording that the file calls *placebo*, with 35.9 to 51.1% in 16 and the near band from 33.4 to 53.8%;
- the result with the other recording is published beside each of the two, and does not count;
- the other opinion, which the rule followed, was to take in each measure the recording that the article calls placebo. The session that made the second reading was against it, so that no value changes after values were seen.

#### The second reading of the values

Another session read the values of the twelve measures again in their sources on 2027-01-02, those of 13, 15, 16 and 18 from the same figures and the same file as the first reading. It found no wrong number, and the doubt above. Its own sums gave the two tables above, in both recordings. Its other notes changed the text of this section on the same day, and **no value of the accepted list changed**:

- 22: without rounding first, the mean and the SD of the three days are 13.23 ± 4.38. They would give a third quartile of 16.2% and a near band from 8.9%, in the place of 16.1 and 8.8%. The list stays as it was accepted.
- 13, 15, 16, 17, 18 and 21 say more of what was read and of what is a choice of this list. None of their values changed.

#### The fibres and the fat of the triceps surae

Chosen on 2027-01-02, before any run, for the grid of electrodes that orders the units of 13 to 16. None of the sources is on the list or in a reserve. The two of the fat had never been used in ReMoto, and only these thicknesses were taken from them.

| Muscle | Length of the fibres | Fat between the skin and the muscle |
|---|---|---|
| soleus | 44 mm | 10.3 mm |
| medial gastrocnemius | 51 mm | 6.3 mm |
| lateral gastrocnemius | 59 mm | 6.3 mm, **with no source of its own** |
| tibialis anterior | 68.3 mm, as `grid_emg` has it | that of the scenario, as `grid_emg` has it |

- **The fibres** are those of Table 1 of Arnold et al. (2010, [doi:10.1007/s10439-009-9852-5](https://doi.org/10.1007/s10439-009-9852-5)): 4.4, 5.1 and 5.9 cm. They are of the cadavers of Ward et al. (2009), from which the length of the tibialis anterior comes. They are not the lengths that the Hill muscle of the scenarios has, 4.9, 5.7 and 6.4 cm, for which no source is recorded.
- **The fat over the soleus** is from Muckelt et al. (2022, [doi:10.1038/s41598-022-17507-2](https://doi.org/10.1038/s41598-022-17507-2), CC BY 4.0): 20 healthy people, 10 of them women, 29 ± 3 years, by ultrasound, at a third of the way from the Achilles tendon to the back of the knee and 3 cm to the medial side. Their Table 4 has 11.3 ± 4.3 mm, **from the top of the skin to the muscle**. The conductor of `grid_emg` has a layer of its own for the skin, of 1 mm, so that 1 mm is taken from it. The article does not give the thickness of the skin.
- **The fat over the medial gastrocnemius** is from Sung et al. (2013, [doi:10.1016/j.clinph.2012.07.013](https://doi.org/10.1016/j.clinph.2012.07.013), its open copy): 18 healthy people, 9 of them women, 19 to 83 years, by ultrasound, at the middle of the muscle. The mean is 6.28 mm, from 2 to 12 mm, and it did not follow the age (R² 0.05). The article calls it subcutaneous fat and does not say if it counts the skin; here none is taken from it.
- **The fat over the lateral gastrocnemius:** no open source with a number was found. It takes that of the medial one. This counts only in 13 and 14, where the LG has 10 units.
- **What it changes.** The fat makes every potential of a muscle smaller and wider. It changes the order of its units only by making their depth weigh less beside their size. The order is made inside each muscle, so a difference between two muscles does not matter.

#### The rates of the tibialis anterior that were read

On 2027-01-01 the peak rate and the rates at recruitment and derecruitment of this muscle, in version 5, were read by the same session that writes this list. So no rate of the tibialis anterior is on the list. The rate on the plateau at 50% is only a reserve. The recruitment threshold of measure 17 was not read.

#### What the code had to settle

Written on 2027-01-02, with the code of the analysis (`python/gate/second_*.py`) and before any run. The code was tested with made-up data only. No value of the list changes, and none of these choices comes from a result of the model. Where the first gate had a rule, it is that one.

| Measure | What the list leaves open | What the code does |
|---|---|---|
| all | the release that is tested | the program takes only the runner of `v4.15.0`, by its SHA-256, and only if the scenarios and the profile have the values that they have in that tag. Their texts may differ |
| 13 to 17 | when a unit fires | four spikes or more in the 10 s of the hold in 13 and 14, as in measure 4, and ten or more in the contraction in 15 to 17, as in measures 1 to 3 |
| 13, 14, 17 and 18 | the shape of the ramp | the command rises in a straight line, as in the first gate, and not the torque, which rises slower at the start and faster at the end than that of the people. The level of the hold is that of the list, and a threshold is read in the torque that the model has at that instant. In 15 and 16 it is the torque that goes up and down in straight lines |
| 13, 14 and 17 | the threshold of a unit that starts during the hold | the torque at its first spike, as for the others |
| 13 and 14 | a pair at the limit of 10% | the unit that counts is above 10%, and the unit of the other muscle within 1% of it may be at 10% or below |
| 15 and 16 | when the torque has its peak | at the centre of the 500 ms with the largest mean torque, which is also the peak whose level is held at 20%. In 16 a unit whose smoothed rate has its peak after that instant has no value, by the cut of the list. The predictions keep how many units go out for each reason |
| 13 to 17 | a muscle in which no motoneuron fires | it has no unit, and a measure that needs it has no value in that seed |
| 14 | the mean rate | the mean of 1 over each interval, without the intervals above 250 ms |
| 17 | the decomposition, which is only published | the noise 30 dB below the signal. A unit is found if the rate of agreement is 0.3 or more (section 36) |
| 18 | when the 12 s start | with the ramp: the window is from 7 to 11 s after its start |
| 13 to 18, with the fibres on | the discharge with which the run starts | all of the contraction comes 2 s later, and the spikes and the torque of the first 2 s count in nothing. The maximal contraction has the times that it has with the fibres off: it starts at once and its torque is read from 1.5 to 2.5 s. In a scenario outside the list (`maximal-contraction-ta`, at 100 spikes/s, one seed) the discharge ended by 0.11 s, and the torque was 0.6% above that with the command 2 s later |
| 19 | the width of the pulse, which the article does not give | 1 ms, that of the scenario. The pulse that the scenario has on the tibial nerve is off |
| 19 and 20 | a pulse above every threshold | 1.1 times the lowest current that fires every motor axon of the muscles, tried in steps of 0.25 mA |
| 21 | the current of the largest M wave | the lowest one that fires every motor axon of the soleus at rest, in the same steps. The pulse is 1.5 times it |
| 22 | the currents of the curve | those that reach every motor axon of the muscle at rest, in the same steps, each in a run of its own. The pulse comes at 2 s of a constant command. The EMG of the contraction itself is in the window of the reflex, as in people, and its size before the pulse is published |
| 23 | a current with no reflex | its size is zero if no motoneuron fires from 15 to 50 ms after the pulse, as in measure 9 |
| 24 | how the background is found | a constant command is looked for whose rectified EMG, from 4 s to 2 ms before a pulse at 6 s, is 1.4% of that of the M wave of that pulse, to within 0.1, in the mean of the five seeds. The background before the nine turns is published |
| 24 | the SD of the background | that of the mean rectified trace of the nine turns, over the same 50 ms |
| 24 | the latency, which the verdict of the group needs too | that of the same nine turns, by the calculation of measure 12, against the people of measure 12. Their turn was another one. Measure 12 itself is published with the other eleven of the first gate |
| near | the limits | the mean ± SD, without the rounding of the table |

- **The comparator** has some motoneurons off in its scenario, and they are on here: those of the gastrocnemii in 20, as in measure 8, and in 23, and those of the tibialis anterior in 19.
- **Beside the comparison,** as in the first gate: in how many measures the profile is closer to the people than the comparator, with those decided by a missing value named, and the measures in which a maximal contraction does not fire the whole pool.
- **The time.** By the count of the program, some 12 hours with five runs together, in two halves that do not read each other's runs: 13 to 18, and 19 to 24. Before two machines share the work, a command of the program makes short runs outside the list on both, which have to give the same. No pulse, current or seed is left out to save time.
- **The curve of 22 keeps every current.** Those that reach no axon give one and the same run, and one of them could stand for all. That changes no value, but it saves only some ten minutes of the 12 hours, so the code does not do it. No other current can go without a change of some value: each reaches other axons, or reaches them at another instant.

#### What is missing before the tag

1. A review of this code by another session, which did not write it.
2. The maintainer's order to run it, which is a decision apart, after the twelve measures of the first gate with version 5 are seen.

#### The choices of this section

The maintainer accepted them with the list, on 2027-01-02. The last four were decided one by one, on the same day.

| Choice | Accepted | The other way |
|---|---|---|
| a measure near a known value of the model: 13, 14, 18 and 20 | it stays, marked as not blind, and the count without them is published | only the others. The motor pool would have three, and no verdict |
| the units | the largest potentials on the skin | the decomposition of the EMG of the grid |
| measure 16, with a cut on its own value that only the data show | it stays, with the same cut in ReMoto | it leaves: the motor pool has five measures, and still needs three hits |
| the verdict of the stretch reflex | the latency and the size, by the note of 2026-12-23: version 5 cannot pass | the size alone, which would be a change made after the latency was known |
| how many hits | at least half, as in the first gate | another bar, fixed before the tag |
| the sensory fibres in 13 to 18 | **decided:** off, said in the verdict, and the count with them on beside it | on, as in people |
| the nerve with two measures | **decided:** the hits, and no verdict | at least one of two |
| a third measure of the nerve | **decided:** the data of Arora et al. (2026) were opened, after the whole rule was written here. The rule refused them | two measures, and nothing on which axons a current reaches: this is what the list has |
| a measure that misses by little | **decided:** it is published as *near*, and does not count in the verdict | hits and misses only; or a wider interval for a hit, which a worse model would pass more easily too, and which the first gate did not have |

## 47. The validity matrix by cause, and what was chosen or predicted

**What is asked.** Which causes are behind the rows that do not reproduce, and how many of those that reproduce were reached with data that had already served to choose a value (an item of the epic #187).

**How it was made.** From [the validity matrix](../../MODEL-NOTES.md#the-validity-matrix) as it was on 2026-12-29 (150 rows). No scenario was run, and no measure reserved for the gate was read. The cause of each row is a reading of its text, not a measurement. The origin of each row is in the matrix itself, in its column *Origin*; it was checked against the reason written for each value of the calibrated scenarios and of the profile, and against the sections of these notes. Both are to be corrected where wrong.

A row with more than one status or origin counts in each, so the numbers below add to more than 150: 61 rows reproduce something, 105 fail something, 14 are open, 7 absent and 3 not checked.

### 47.1 By cause

| Group | Rows | Reproduce | Do not | Open | Absent | Not checked |
|---|---:|---:|---:|---:|---:|---:|
| A. The firing rate of the motoneurons along the force | 11 | 4 | 11 | 0 | 0 | 0 |
| B. Persistent inward current (ΔF) | 7 | 2 | 7 | 0 | 0 | 0 |
| C. Variability, coherence and the descending command | 27 | 6 | 24 | 0 | 0 | 0 |
| D. Loss of motor units with age | 4 | 1 | 4 | 0 | 0 | 0 |
| E. H reflex, M wave and posterior root reflex against the stimulus | 18 | 13 | 11 | 0 | 0 | 0 |
| F. Depression of the reflexes | 6 | 0 | 6 | 0 | 1 | 0 |
| G. F wave | 6 | 5 | 3 | 0 | 1 | 0 |
| H. Spinal inhibitions | 3 | 0 | 3 | 0 | 0 | 0 |
| I. Surface EMG | 14 | 7 | 8 | 4 | 1 | 0 |
| J. Muscle, torque and fatigue | 21 | 7 | 11 | 4 | 2 | 3 |
| K. Mechanics and stretch reflex of the ankle | 15 | 5 | 13 | 1 | 0 | 0 |
| L. Sensory endings, axons, membrane, fasciculations and others | 18 | 11 | 4 | 5 | 2 | 0 |
| **Total** | 150 | 61 | 105 | 14 | 7 | 3 |

| Group | What fails | Where it is followed |
|---|---|---|
| A | The rate at recruitment grows less with the force than in people; peak rates in the triangle and the maximal contraction. | Issue #260 (first step: a measure, no change). |
| B | Off by default; on, ΔF and the rates at recruitment do not come out together, or ΔF stays under the first quartile. | Section 17.2; the gate measured it in the soleus, a miss (last note of section 42.5). |
| C | Interval variation, coherence between units and the SD of the force do not come out together without a command chosen for them. | Sections 38 to 41. The largest group. |
| D | The loss of units takes more force and rate than in older people. | Section 35. |
| E | Most failures are of the default or legacy variant; another row reproduces the same measure. The Ia recruitment along the pool is the open gap. | Issue #249. |
| F | One depression does not give pairs of pulses and trains together. | Sections 14.1, 14.5 and 14.7. |
| G | Amplitude under people; one probability does not serve every muscle and scenario. | Section 20. |
| H | All or none: reciprocal too strong, recurrent and Ib absent in the measure. | Issues #211 and #215; sections 45 and 15.4. |
| I | Median frequency of the TA, amplitude of the soleus and medial gastrocnemius, width of the synchrony. | Sections 21 and 31. |
| J | Maximal torque at other angles, force–velocity at low speeds, delay, time course of fatigue, force–length of the SOCDS muscle. | Sections 23 and 24. |
| K | K and G do not come out together; M1 and M2 too large in places. | Declared outside the validity (#188). Do not start here. |
| L | Mixed: decomposition (open), Ia afferents against the cat, excitability of the axon, roll-ups of the profile. | No common cause. |

### 47.2 Chosen or predicted

| Origin | Reproduce | Do not | Open | Absent |
|---|---:|---:|---:|---:|
| chosen | 31 | 27 | 1 | 0 |
| source already used | 32 | 72 | 6 | 1 |
| only compared | 12 | 21 | 8 | 2 |

- **Of the 61 rows that reproduce something, 31 have a part that was chosen with the same measure.** The other 30 have none. In 12 of the 61 the source, or one of the sources, was only compared. The count is of rows: in a row with two origins, the part that reproduces may be the one that was not chosen.
- **Those 12 are the nearest to a prediction, and not all of them are of people.** Two are of the cat (the Ia response to a ramp), one of the monkey (the gamma order of the tract) and one compares equations with the parameters of another model (the force while the muscle lengthens). The eight of people: the supramaximal CMAP of the TA and the SOL with the MUAPs of the ReMoto_AIDP scenarios, and its ratio; the maximal torque of dorsiflexion, in two rows, against the share of the TA; the torque in isokinetic dorsiflexion at 90 °/s; the force of the soleus alone; the EMG of the MG in % of its maximum; and the interval from a fasciculation to its F response.
- **"Source already used" does not always mean a fit.** Some of these sources only guide a choice, with no value chosen yet, as the passive stiffness of the relaxed ankle.
- The gate (section 42) is the test made to be a prediction. *Added on 2026-12-30:* it ran, and its twelve rows are in the matrix, all *only compared*: one reproduces and eleven do not. The counts of this section are from before them.

**Corrections of 2026-12-29.** The first version of this section had the origin of the rows that reproduce only, by the number of the row, with 21 chosen, 26 of a source already used and 14 only compared. The check above changed it:

- The rates of the TA and of the triceps surae at the maximal contraction were *only compared*, and are *chosen*: the exponent of `tractSizeWeight` (section 23.7) and the `gKQ` of A22 (section 15.3) were chosen with them. Their sources, and the one that chose the rate of the fasciculations, go from *compared* to *tuned* in section 42.1. None is in the list of the gate.
- Nine rows of *source already used* are *chosen*, whole or in part. They are the ΔF with the calcium current near the spike; the rates with the current by the rule of its article; the coherence with that current; the chronaxies and the M wave at Hmax in B12; the interval of the posterior root reflex; the RMS of the EMG of the triceps surae; the width of the synchrony; and the rows of the clones with version 1 of the profile.
- The F wave of the TA in the original scenario was *chosen*, and is of a *source already used*: what reproduces there is its amplitude, and no value was chosen with it.

`ValidityMatrixTest` keeps the two together: a row cannot say *only compared* of a source that section 42.1 has as *tuned*, nor *chosen* without one.

### 47.3 What would raise the count without telling more

- A value chosen to meet a row adds one of *chosen*, not of prediction.
- Some failures are of a default or legacy variant, and another row reproduces the same measure: the CMAP with the default MUAP; the threshold of the H reflex and Hmax/Mmax with the thresholds of configuration 24; the median frequency of the EMG with the default MUAP; and the maximal torques without the whole pool or with 61 N/cm². A change of their scenario is not a new capability.
- *Absent* rows that are "without the option, by default" (the F wave, the fatigue, the fasciculations and the crosstalk) describe a default.

### 47.4 The rows of each group

By their measure, as the matrix has it; the number in parentheses is of the rows with the same measure. The status and the origin are in the matrix.

| Group | Measure |
|---|---|
| A | Rate at recruitment, SOL and GM, at the people's thresholds |
| A | Rate–force slope and plateau rate, SOL and GM, at the people's thresholds |
| A | Rate–force slope, TA, at the people's thresholds |
| A | Rate at recruitment and plateau rate, TA, at the people's thresholds |
| A | Peak rate and rate at recruitment in that contraction |
| A | Peak rate and rate at recruitment in that contraction in the clone with the whole pool of the TA |
| A | Discharge rate of the TA units in a contraction that recruits the whole pool |
| A | Discharge rate of the TA units at the maximal contraction of the clone, with the whole pool |
| A | Discharge rate of the units of the triceps surae at the maximal contraction of the clone, with the whole nuclei |
| A | What version 2 of the profile of the ankle takes out of the range of people |
| A | What version 3 of the profile of the ankle, with more descending axons, takes out of the range of people |
| B | ΔF of the persistent inward currents in a triangular contraction of the TA to 20% of the maximal torque |
| B | ΔF in that contraction with the dendritic persistent current on, at the same peak torque |
| B | ΔF and the rates in that contraction with the calcium current turning on near the spike |
| B | ΔF in that contraction with the calcium current by the rule of its article |
| B | Rates at recruitment, at the peak and at derecruitment in that contraction with the calcium current by the rule of its article |
| B | ΔF in that contraction in the clone with the whole pool of the TA |
| B | ΔF in the triangle of the TA in the ageing variant |
| C | ISI CV and discharge rate of the units in a sustained plantarflexion |
| C | Coherence from 1 to 5 Hz between the cumulative spike trains of two groups of units of one muscle (SOL, GM, GL), at the people's group sizes |
| C | Coherence between two muscles, below that within each |
| C | Torque SD in a sustained plantarflexion near 47% MVC |
| C | Force SD in isometric plantarflexion at 10, 30 and 50% MVC, in the same people as the coherence |
| C | Coherence from 1 to 5 Hz within one muscle (SOL, GM, GL) at the people's group sizes, isometric plantarflexion at 10, 30 and 50% MVC |
| C | Coherence between two muscles, below that within each, isometric plantarflexion at 10, 30 and 50% MVC |
| C | ISI CV and discharge rate of the units, isometric plantarflexion at 10, 30 and 50% MVC |
| C | Force SD and coherence of a few units within one muscle together, isometric plantarflexion at 10, 30 and 50% MVC, with a slow input of each muscle's own |
| C | Coherence from 1 to 5 Hz within one muscle (SOL, GM, GL) and between two muscles, isometric plantarflexion at 10, 30 and 50% MVC, on the pool of A22 with the command of section 38 |
| C | Torque SD, ISI CV and discharge rate together with that coherence, isometric plantarflexion at 10, 30 and 50% MVC |
| C | Torque SD, ISI CV, discharge rate and coherence from 1 to 5 Hz together with the calcium current by the rule of its article, isometric plantarflexion at 30% MVC |
| C | ISI CV and coherence from 1 to 5 Hz together, with a noise of each motoneuron of its own, isometric plantarflexion at 30% MVC |
| C | ISI CV, coherence from 1 to 5 Hz and torque SD together, with a weaker noise of each motoneuron of its own, isometric plantarflexion at 30% MVC |
| C | ISI CV, coherence from 1 to 5 Hz and torque SD together, with a noise of each motoneuron of its own and a slow input three quarters common, isometric plantarflexion at 30% MVC |
| C | ISI CV, coherence from 1 to 5 Hz and torque SD together with the command of A42, isometric plantarflexion at 10 and 50% MVC |
| C | Slope of the torque SD against the mean torque, log-log, 10 to 80% MVC |
| C | Torque SD and CV across the levels, 10 to 80% MVC |
| C | CV and SD of the torque on isometric plateaus of the TA at 10, 25 and 50% MVC |
| C | Spectrum of the torque on those plateaus |
| C | Coherence between the cumulative spike trains of two groups of units of the TA, 1 to 5 and 15 to 30 Hz, isometric dorsiflexion at 15 to 30% MVC |
| C | CV of the force of the TA, isometric dorsiflexion at 15 to 30% MVC |
| C | Force CV and the two coherences between groups together, TA, 15 to 30% MVC |
| C | Coherence between two groups of units of the TA from 1 to 5 and from 15 to 30 Hz, and that of the β of the command with their trains, isometric dorsiflexion at 15 to 30% MVC, on the pool of A19 with the command of section 38 |
| C | Force CV, discharge rate and CoV together with those coherences, TA, 15 to 30% MVC |
| C | CoV and coherence of the units of the TA together, with a noise of each motoneuron of its own, isometric dorsiflexion at 20% MVC |
| C | CoV, coherence of the units of the TA and force CV together, with a weaker noise of each motoneuron of its own, isometric dorsiflexion at 20% MVC |
| D | Maximal torque of dorsiflexion, older against young adults |
| D | Peak rate and rate at recruitment in the triangle of the TA, older against young adults |
| D | CV of the torque at 5% of each one's own MVC in plantarflexion, older against young adults |
| D | Ratio of the CV of the torque of older and young adults across the levels, plantarflexion at 2.5 to 10% MVC |
| E | Supramaximal CMAP of the TA and the SOL, baseline to the negative peak, with the default MUAP |
| E | Supramaximal CMAP of the TA and the SOL, with the MUAPs of the ReMoto_AIDP scenarios |
| E | Ratio of the CMAP of the TA to that of the SOL |
| E | Maximal M wave of the soleus, peak to peak (2 rows) |
| E | Chronaxie of the M wave |
| E | Chronaxie of the H reflex |
| E | Threshold of the H reflex over that of the M wave, against the width of the pulse (2 rows) |
| E | Hmax/Mmax against the width of the pulse (2 rows) |
| E | Chronaxies of the M wave and of the H reflex |
| E | Output of the H reflex of the soleus at rest against the fraction of the Ia fibres that fire |
| E | M wave at Hmax, against the width of the pulse |
| E | Onset of the posterior root reflex of the soleus, and its interval to the H reflex |
| E | Maximal posterior root reflex of the soleus over Mmax |
| E | Strength-duration curve of the posterior root reflex: chronaxie and threshold at 50 µs over that at 1000 µs |
| E | Recruitment of the posterior root reflex, I90/I10, against the width |
| F | Depression of the H reflex with the rate of the pulses, 0.1 to 5 Hz (2 rows) |
| F | Depression of the H reflex at 1 Hz, the plateau of pulses 6 to 10 against the first, with a first reflex of 19% and of 50% of Mmax |
| F | Depression of the H reflex by a pair of pulses 1 to 5 s apart, and by trains at 1 Hz, with one pair of values of the depression |
| F | Depression of the posterior root reflex by a second pulse, 25 to 400 ms, soleus and TA |
| F | Depression of the posterior root reflex by a second pulse with a fast component of the depression, and of the H reflex by trains at 5 Hz |
| G | F wave: the minimum latency, SOL and TA |
| G | F wave: persistence and amplitude, SOL |
| G | F wave: persistence and amplitude, TA |
| G | F wave: persistence, amplitude and latency, SOL, in the calibrated clone |
| G | F wave: persistence, TA, in the calibrated clone |
| G | F wave, without the option |
| H | Reciprocal inhibition of the reflex of the soleus at rest, by a pulse on the common peroneal nerve |
| H | Recurrent inhibition of the soleus at rest: the reflex of a supramaximal pulse 10 ms after a first reflex, over the first |
| H | Ib inhibition of the soleus at rest, by a pulse on the nerve of the medial gastrocnemius |
| I | Mean and median frequency of the EMG of the soleus in the position task, subjects S0, S1 and S2 |
| I | Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the MUAP keys of the ReMoto_AIDP scenarios |
| I | Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the default MUAP |
| I | Median frequency and duration of the surface MUAPs of the four muscles of the ankle |
| I | Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the positions of the units drawn in each seed |
| I | Ratio of the median frequency of the EMG to that of the surface MUAPs, four muscles of the ankle |
| I | Share of the surface MUAPs that the first-order Hermite–Rodriguez curve fits better than the second, four muscles of the ankle |
| I | Amplitude of the surface MUAPs of the units of a weak contraction, triceps surae |
| I | RMS of the surface EMG at 5, 10 and 20% MVC, triceps surae |
| I | Short-term synchrony between pairs of units of one muscle, and their coherency at the frequencies of the EMG, triceps surae |
| I | RMS of the EMG of the TA against its torque, 10 to 50% MVC |
| I | RMS of the SOL, GM and GL in % of that of the maximal contraction, isometric plantar flexion at 10 to 70% MVC |
| I | Area of an epoch of 300 ms of the surface EMG of the TA in its strongest contraction, which the index of the number of motor units (MUNIX) asks to be above 20 mV·ms |
| I | Crosstalk of the surface EMG between muscles, without the option |
| J | Force of the muscle while it lengthens (force–velocity above 1) |
| J | Delay of the torque on the envelope of the EMG of the TA, sinusoid of 0.2 Hz from 0 to 10, 25 and 50% MVC |
| J | Maximal isometric torque of dorsiflexion at 15° of plantar flexion |
| J | Maximal isometric torque of dorsiflexion at 15° of plantar flexion, with the whole pool of the TA recruited |
| J | Isokinetic dorsiflexion: the torque at 15° of plantar flexion over the maximal isometric there (force–velocity) |
| J | Isokinetic dorsiflexion with the whole pool of the TA recruited (force–velocity) |
| J | Maximal torque against the angle of the ankle, −25 to 15° (force–length) |
| J | Maximal torque of the TA against the angle with the whole pool recruited (force–length) |
| J | Maximal isometric torque of dorsiflexion at 15° of plantar flexion in the clone with the whole pool of the TA |
| J | Maximal isometric torque of plantar flexion with the ankle at 90° in the clone with the whole triceps surae |
| J | Maximal isometric torque of plantar flexion with the ankle at 90° in the clone with the specific tension calibrated to it |
| J | Maximal force and torque of the soleus alone with the ankle at 90°, in that clone |
| J | Maximal isometric torque of plantar flexion at 20° of dorsiflexion, knee extended, in that clone |
| J | Isokinetic dorsiflexion in the clone with the whole pool (force–velocity) |
| J | Maximal torque of the TA against the angle in the clone with the whole pool (force–length) |
| J | Force–length with the muscle of the scenarios |
| J | Fatigue index of single S, FR and FF units, trains of 13 pulses at 40 Hz one a second for 2 min |
| J | Time course of the force of an FF unit in that test |
| J | Fatigue of S and FR units over minutes of that test |
| J | Slowing of the relaxation of an FF unit with fatigue |
| J | Fatigue of the muscle, without the option |
| K | Intrinsic stiffness of the ankle against perturbations of its position, at rest and at −5 N·m |
| K | Reflex gain of the ankle against perturbations of its position, at rest and at −5 N·m |
| K | Intrinsic stiffness and reflex gain of the ankle against perturbations of its position, with the short-range stiffness of the Hill muscle |
| K | Reflex gain and intrinsic stiffness of the ankle against perturbations of its position, with the Ia→motoneuron conductances scaled |
| K | Reflex gain and intrinsic stiffness of the ankle against perturbations of its position, without the mass of the intrafusal fibres |
| K | Intrinsic stiffness and reflex gain of the ankle against perturbations of its position, with version 1 of the profile of the ankle |
| K | Intrinsic stiffness and reflex gain of the ankle together, in one combination of the options |
| K | Passive stiffness of the relaxed ankle at 0° in a slow dorsiflexion |
| K | Passive stiffness of the relaxed ankle at −10 and +10° in a slow dorsiflexion |
| K | Latency and size of the M1 and M2 reflexes of the soleus on ramp-and-hold perturbations into dorsiflexion |
| K | Dependence of the M1 and M2 reflexes of the soleus on the acceleration, the velocity and the duration of the ramp |
| K | Size and dependence of the M2 reflex of the triceps surae on the ramps, with the group II afferents on |
| K | Latency and size of the M1 reflex of the triceps surae on the pulse-step perturbations at −5 N·m |
| K | Frequency and excursion of the clonus of the ankle after a quick dorsiflexion, with the foot held up |
| K | Clonus of the ankle after a quick dorsiflexion, with version 1 of the profile of the ankle |
| L | Membrane time constant of the S, FR and FF motoneurons, slow component |
| L | Recruitment threshold in a trapezoidal contraction (TA at 10 to 70% MVC; SOL, GM and GL at 10, 30 and 50%) |
| L | Units that the decomposition of one grid over the TA finds at 30% MVC, and their recruitment thresholds |
| L | Units that the decomposition of one grid over the TA finds at 10, 30 and 50% MVC, and the accuracy of their trains |
| L | Shape of the Ia response with no fusimotor drive to a ramp, a plateau and the release |
| L | Ia rate against the velocity of a ramp, 5 to 45 mm/s |
| L | Dependence of the Ia response on the history of stretch |
| L | Ia rates with no fusimotor drive, in spikes/s |
| L | Gamma order of the intervals of pyramidal tract neurons, in a hold |
| L | Coherence of the EEG with the cumulative spike train of the TA, 15 to 30 Hz |
| L | Excitability below threshold: strength–duration time constant, threshold electrotonus and current–threshold slope of the motor and sensory axons |
| L | Recovery cycle of the motor and sensory axons after a spike |
| L | Rate of the fasciculation potentials on the surface EMG at rest, SOL |
| L | Interval from a fasciculation to its F response |
| L | Fasciculations, without the option |
| L | The rows of the calibrated clones with every value of version 1 of the profile of the ankle together |
| L | F wave of the soleus with version 1 of the profile of the ankle: persistence, amplitude and latency |
| L | What version 2 of the profile of the ankle brings into the range of people |
