# How to set up each kind of simulation

This chapter is a cookbook. Each section deals with one kind of experiment and says which public scenario
to start from, what to change in the editor (screen → field), what to look at in the results and how to
measure. The path is always the same: **Edit** the public scenario (which creates your copy), change,
**Save** the screen, **Run this scenario**.

Three pieces of advice hold for every recipe:

- **Change one thing at a time** and note in the *Description* of the scenario what changed.
- **Try it with a short duration** (*Simulation → Duration and Time Step*) and only then run the whole
  duration.
- **A number needs several seeds.** For any comparison, use a batch of repetitions (chapter *Repetitions
  with several seeds*) or `remoto sweep --seeds` on the command line.

When the recipe asks for a whole curve (one simulation for each value of a parameter), the browser runs
one value at a time; the command line makes the curve in a single command, with `remoto sweep` (Part IV).
The commands are at the end of each recipe.

## Isometric contraction: force, EMG and recruitment

**Start from** A1 · Soleus contraction (one pool, 5 s), A2 · Isometric contraction (the triceps surae) or
A3 · Recruitment (ramp command, 20 s).

**Change** the intensity of the command in *Structure → Descending Commands*, line **CM_ext**: the **ISI
mean [ms]** is the mean interval between the spikes of each axon, and lowering it raises the command (10 ms
are 100 spikes/s; 5 ms are 200). The number of **Axons** and the **Connectivity** of the pathway *CM_ext →
MN* (in *Synapses - connections*) grade it too.

**Look at** the layout *General for Soleus*: the raster of the motoneurons, the EMG and the force on the
same time line. In the raster, the units with the lowest threshold are at the bottom; as the command grows,
new units appear from the bottom up (the size principle) and the ones already firing go faster.

**Measure** the force on the plateau with *Analysis → Basic statistical parameters* and, in *Advanced
graphic settings*, the X axis limited to the plateau (mean, standard deviation and CV of the force). The
*Summary* table says how many motoneurons fired and the rate of each one.

**For a ramp command,** on the line of CM_ext: *Modulation* ramp, *Target* rate, *Peak* the rate to add
(spikes/s), *Start* and *Stop* the window, *Width* the duration of the rise. To go up and down, use the
triangle or the trapezoid (the window has to fit in 2 or 3 widths), or the **series**, which takes any
profile: `0 0; 2000 100; 4000 100; 6000 0`.

## Force × command curve and force variability

**Start from** A7 · Force variability (gamma command of order 4) or A8 · Isometric contraction with a stronger command.

**Change,** in *Descending Commands*: the **ISI mean** (the level of force), the **Distribution** (Poisson
or Gamma) and, in the gamma, the order, in the field **Std**. With the same mean rate, a more regular
command (higher order) gives a steadier force.

**Measure** the mean, the standard deviation and the CV of the force in the **second half** of the
simulation, after the force has settled: *Analysis*, with the X axis (in *Advanced graphic settings*) from
the middle to the end, or, in a batch, `mean(forca-SOL,8000,16000)`, `sd(forca-SOL,8000,16000)` and
`cv(forca-SOL,8000,16000)`.

**The whole curve,** on the command line, with one value of mean interval for each level of force:

```
remoto sweep scenarios/legacy-force-variability.json --protocol force --tract CM_ext --values 10.5,9.1,8,7.1,6.5,5.9,5.4,5,4 --seeds 5
```

## Injected current: f-I curve and recruitment without synapses

**Start from** A4 · Ramp activation of Medial Gastrocnemius (a current ramp in the soma of every
motoneuron), A6 (constant current in the dendrite) or D3 (Renshaw cells with current).

**Change,** in *Stimulation → Injected Current*: the pool, the **Compartment**, the **Amplitude**
(constant) and the **Modulating signal** with its **Peak**, one line per type of neuron. For a current
step, a *constant* signal with Start and Stop; for the f-I curve in a single trial, a slow *ramp*.

**Look at,** in *Neural Elements → Motoneurons*, choosing a stored neuron (*MN S 1*): the *Injected
Current*, the *Soma potential* and the *Instantaneous Firing Rate (IFR)*. With three subplots, the three
are aligned in time, and the rate against the current is the f-I curve of that cell. The raster of *All
MNs* shows the order of recruitment, and *Rheobase* and *Recruitment Threshold* show why.

**To see another cell,** change the *Index of MNs that will have signals stored* in *Parameters →
Motoneurons*.

## H reflex and M wave: the recruitment curve

**Start from** B12 · H reflex and M wave of the soleus (one 1 ms pulse on the posterior tibial nerve, 50 ms).

**Change** the **Intensity [mA]** of the PTN in *Stimulation → Nerve Stimulation*. One simulation for each
intensity. In this scenario the H reflex appears first, at about 4.5 mA, because the Ia sensory fibers need less
current than the motor axons, and is near its maximum from 7 to 11 mA. The first motor axons fire at 6.5 to
8 mA, and the M wave grows until it saturates, at about 25 mA, when every motor axon fires. As it grows the
H reflex decreases, until almost nothing is left: the spikes that go up the motor axons toward the spinal
cord collide with those of the reflex, which come down.

| Intensity | M wave, peak to peak | H reflex, peak to peak | MNs in the M wave | MNs in the H reflex |
|---|---|---|---|---|
| 4 mA | 0 | 0 | 0 | 0 |
| 6 mA | 0.14 mV | 5.68 mV | 0 | 562 |
| 10 mA | 1.27 mV | 8.69 mV | 32 | 719 |
| 12 mA | 4.62 mV | 7.56 mV | 143 | 659 |
| 14 mA | 8.40 mV | 5.08 mV | 374 | 497 |
| 16 mA | 11.58 mV | 2.56 mV | 605 | 293 |
| 20 mA | 13.90 mV | 0.79 mV | 861 | 40 |

*At 6 mA no motor axon fires: what the window of the M wave shows there is not an M wave. Scenario B12
as it is, mean of three seeds (1 to 3), windows from 2 to 20 ms (M) and from 20 to 50 ms (H)
after the pulse; engine remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1-num1. The soleus has 900
motoneurons.*

**Look at** the EMG of the soleus. The latency of each response depends on the distances from the electrode
to the spinal cord and to the end plate and on the conduction velocities.

**Measure** the peak to peak of each response in its window. In scenario B12 the pulse comes at 5 ms; the M
wave is between 7 and 25 ms and the H reflex between 25 and 50 ms. In a batch: `p2p(emg-SOL,7,25)` and
`p2p(emg-SOL,25,50)`.

**The whole curve,** from 4 to 25 mA in steps of 0.5:

```
remoto sweep scenarios/h-reflex-m-wave.json --protocol hm --range 4:25:0.5
```

The file `sweep.csv` comes out with one line per intensity and the columns of the M wave and of the H
reflex; the ratio Hmax/Mmax comes from it.

**Variations.** The width of the pulse and the kind of axon threshold (*Pulse and axon threshold*): with
the threshold *By charge, with leak*, a longer pulse favors the sensory fibers and raises the H reflex in
relation to the M wave. The level of background contraction: turn on **CM_ext** in *Descending Commands* to
measure the reflex during a contraction.

## Conditioned H reflex and reciprocal inhibition

**Start from** B7 · Conditioned H reflex (reciprocal inhibition) (test pulse on the PTN and conditioning
pulse on the CPN) or B6 · Reciprocal inhibition (two responses in the same simulation, with and without
conditioning).

**Change** the instant of the conditioning pulse: *Nerve Stimulation*, field **Start** of the CPN. The
conditioning-test interval is the difference between the Start of the PTN and that of the CPN. Change the
**Intensity** of the CPN too.

**Look at** the H reflex in the EMG of the soleus, the spikes of the interneurons (*Neural Elements →
Interneurons → All IaIns*) and the soma potential of a stored motoneuron, where the inhibitory potential
shows.

**The conditioning curve,** with the interval from 0 to 20 ms:

```
remoto sweep scenarios/legacy-h-reflex-conditioned.json --protocol ct --range 0:20:1
```

**To set up another conditioning pathway,** see in *Synapses - connections* which synapses reach the
motoneurons of the soleus and the interneurons, and turn on the ones that matter: Ib (autogenic
inhibition), group II, Renshaw.

## Repetitive stimulation and synaptic depression

**Start from** B3 (pulses at 5 Hz during a contraction) or from B1.

**Change,** in *Nerve Stimulation*: the **Frequency [Hz]** and the window (**Start** and **Stop**) to have
a train of pulses, and the duration of the simulation so that the train fits. In *Parameters → Synapses -
dynamics*, choose the pool and set the pathway *SOL → SOL (AF Ia-MN)* as **Depressing**, with the
**Variation [%]** and the **Time constant [ms]**.

**Look at** the EMG pulse by pulse: with the depressing synapse, the H reflex of each pulse is smaller than
that of the one before, and the smaller the higher the frequency.

## Stretch reflex

**Start from** B5 · Ankle stretch reflex (a trapezoid stretch imposed on the ankle, with the Hill muscle).

**Change,** in *Parameters → Joint*, the **Imposed ankle angle**: the *Peak* (the amplitude, in degrees;
positive is dorsiflexion, which stretches the triceps surae), the *Width* (the duration of the rise, which
with the amplitude gives the velocity of the stretch), the *Start* and the *Stop*. In *Parameters →
Proprioceptors*, the **Gamma dynamic** and the **Gamma static**, which decide the sensitivity of the
spindle.

**Look at,** in this order: the *Muscle Length*, the *Mean Firing Rate* of the Ia afferents, the spikes of
the motoneurons, the *EMG* and the *Muscle Force*. The layout *General for Soleus* shows them all at once.
It is the whole reflex loop, with the latencies of each stage.

**Remember:** the stretch only reaches the spindle with the **Hill-type muscle model** (*Muscles and EMG*)
and with the Ia fibers on (*Neural Elements*).

## Recurrent inhibition: Renshaw cells

**Start from** D4 · Identification: soleus with Renshaw cells (the soleus with the loop), D1 (the parameters of projectFR, with decay
with distance) or D2 (the loop driven by antidromic stimulation).

**Change,** to compare with and without the loop: uncheck **RC** in *Structure → Neural Elements*
(interneurons of the extensors) and run again. In *Synapses - connections*, the conductance and the
connectivity of the pathways *MN S SOL → IN RC* (target pool: Interneurons) and *IN RC → MN S* (target
pool: the muscle), and the decay factors.

**Look at** the spikes of the Renshaw cells beside those of the motoneurons, and the force: without the
loop the force is larger and less smooth. Compare the FFT of the force in the two cases.

## Muscle spindle and tendon organ

**Start from** E1 · Muscle spindle (the receptor alone, in a slow sinusoidal stretch), E2 · Closed loop
with Ia feedback, or E6 · Position Task - Ib (the tendon organ).

**Change,** in *Proprioceptors*: the **Model** of the spindle (Mileusnic or Prochazka), the **Gamma
dynamic** and the **Gamma static**, and the fusimotor command over time. In *Joint*, the sine of the
imposed angle (amplitude and frequency).

**Look at** the *Mean Firing Rate* of the Ia and II afferents beside the *Muscle Length* and the *Muscle
Velocity*: the dynamic response of the spindle is the phase lead of the Ia in relation to the length. For
the tendon organ, the rate of the Ib against the *Tendon Force*.

**To close or open the loop,** uncheck the Ia fibers in *Neural Elements*, or turn off the pathway *AF Ia →
MN* in *Synapses - connections*, and compare.

## Position task

**Start from** E3 · Position Task (the foot against a load, 30 s) and from the variants E4, E5 and E6 (with
II fibers, without Ia, with Ib).

**Change,** in *Joint*: the **Load of the position task** (fraction of the MVC: 0.15 is 15%) and the
**Ankle initial angle**. In *Descending Commands*, the ISI mean, which has to hold the load. In *Neural
Elements*, which afferents exist.

**Look at** the *Joint Angle* over time, the *Torque* and the spikes. The variability of the angle is the
measure of the task: *Analysis → Basic statistical parameters* on the angle, after the initial transient,
and its FFT.

## Upright stance

**Start from** F1 · Postural control (the body as an inverted pendulum over the ankle, with the four
muscles, Hill muscles and every afferent pathway).

**Change** the descending command, the fusimotor commands and the afferent pathways.

**Look at** the *Center of Mass*, the *Center of Pressure*, the *Joint Angle* and the *Torque*. With the
values stored in the scenario, the body stands still for about one second and falls backward: balance
depends on the fine tuning between the command and the feedback.

**In a batch,** varying the gamma dynamic and measuring how far the body fell:

```
remoto sweep scenarios/legacy-postural-control.json --param settings.gammaDynamic --values 30,37.1,45 --measure "min(articulacao-angulo)" --duration-ms 3000
```

## Ankle impedance and muscle mechanics

**Start from** F2 · Ankle impedance (the imposed angle as the sum of many sines, passive muscles) or F3 ·
Hill muscle with imposed angle.

**Change,** in F2: turn on **CM_ext** in *Descending Commands* to measure the impedance during a
contraction. In F3: the sine of the angle and, in *Muscles and Tendons*, the parameters of the Hill model.

**Look at** *Joint Angle VS Joint Torque* (the hysteresis loop, whose slope is the stiffness), and, for the
muscle, *Muscle Force*, *Muscle Length* and *Muscle Velocity* together, or *Muscle Length VS Tendon Force*.

## Oscillatory commands and frequency response

**Start from** C1 · 20 Hz command modulated at 1 Hz (a command with a 20 Hz sine amplitude-modulated at
1 Hz), C4 (20 Hz sine) or C8.

**Change,** in *Descending Commands*, line of CM_ext: *Modulation* sine or AM, **Frequency**, **Peak** (the
amplitude of the oscillation, in spikes/s with the *rate* target), and in the AM the **Modulating
frequency** and the **Modulating factor**.

**Look at** the **FFT** of the *Muscle Force* and that of the *EMG* (*Analysis → FFT*, with the X axis of
the spectrum from 0 to 50 Hz): how much of each frequency of the command reaches each signal. In *Advanced
graphic settings*, limit the X axis of the chart to the stretch after the start of the oscillation, and
check *Periodic signal* to read the amplitudes in the unit of the signal.

**To check the command itself,** scenarios C2 and C3 have a tract on its own: the raster, the histogram of
the intervals and the CV of the intervals per unit show whether the statistics are the ones asked for.

## Persistent current, bistability and neuromodulation

**Start from** A10 · Bistability and self-sustained firing (membrane of continuous kinetics, command in
cyclic ramps that ends at 4 s).

**Change** the **Neuromodulation level**, at the end of the screen *Parameters → Motoneurons*: between 0.2
and 0.3 the pool goes from one behavior to the other. With the level high, part of the motoneurons keeps
firing after the command is over.

**Look at** the spikes of the soleus, the force and the calcium conductance of the dendrite (*Conductance*,
specification **gCa**) of a stored motoneuron, which stays open after the command.

**In another scenario,** the same thing needs the **Membrane model** *Continuous kinetics* on the screen
*Motoneurons*.

## Demyelinating diseases: slow conduction and block

**Start from** G1 to G3 (force task: healthy, demyelinated, demyelinated with block) or G4 to G6 (position
task).

**Change,** in *Parameters → Motoneurons*: the **Axon conduction velocity [m/s]** ("from" and "to", per
type), which is what demyelination reduces, and the **Blocked fraction of the pool** (0 to 1), the fraction
of the axons whose spike does not reach the muscle. In *Sensory Fibers*, the velocity of the afferents.

**Look at** the force against the spikes of the motoneurons (*Spike Times* with the specification *at Soma*
and *at Terminal*): in the block, the soma fires and the terminal does not. In the position task, the
variability of the angle.

## The axon: strength-duration curve, collision and node of Ranvier

**Start from** B8 (three motoneurons with the node of Ranvier at the point of the stimulus) or D2
(antidromic stimulation).

**Change,** in *Nerve Stimulation → Pulse and axon threshold*: the **Axon threshold** (by current, by
charge, node of Ranvier), the **Pulse width** and the **Intensity**. The strength-duration curve is built
by finding, for each width, the lowest intensity that makes the axon fire. With the node of Ranvier, raise
the **Frequency** to see refractoriness and accommodation.

**Look at** the *Spike Times* of the motoneurons *at Soma* and *at Terminal*, and those of the afferents
*at Stimulus Point* and *at Terminal*: the difference is the conduction, and the collision between spikes
that go up and that come down the same axon is explicit.

The model of the node requires a fine integration step: scenario B8 uses 0.005 ms.

The clinical protocols on the same node, **threshold tracking**, do not need a scenario: `remoto
threshold-tracking` (Part IV) gives the strength-duration curve, the threshold electrotonus, the
current-threshold relationship and the recovery cycle, with their measures.

## The EMG and the motor units

**Start from** A6 · Motor-unit pool EMG (no synapses: each unit with a constant current) or from A1.

**Change,** in *Parameters → Muscles and EMG*: the scale and duration factors of the MUAP per type, the
distribution of the units in the section of the muscle, the thicknesses of the muscle and of the skin and
the attenuation constants.

**Look at** the EMG with and without filter, noise and attenuation (block *EMG* of the results screen), the
EMG of a stored unit, the *MUAP Amplitude* and the *Motor Unit Position*. The FFT of the EMG gives the
spectrum.

**For a realistic noise,** use the model *Layered (recording)*; to calibrate it with a recording of yours,
`remoto emg-noise` (Part IV).

## Setting up a new scenario

There is no blank scenario: every scenario starts as a copy of another one. Choose the starting point by
the **structure**, not by the experiment:

- **H1 · Full model** has everything turned on. Turn off what you do not need in *Neural Elements* and in
  *Descending Commands*.
- **B4 · Isometric contraction with the four ankle muscles** has the four muscles, the Ia afferents and the command, with the
  isometric ankle, and no table missing.
- **A1** has only the soleus with a command: the simplest one to add a pathway to.

Then, in order:

1. **Simulation:** name, description, seed, duration and step.
2. **Neural Elements:** which cells exist and how many. Fewer cells, faster simulation.
3. **Descending Commands, Injected Current, Nerve Stimulation:** what drives the system.
4. **Synapses - connections:** check, for each target pool, that the pathways the experiment depends on
   are active, with conductance and connectivity greater than zero. An inactive pathway is the most common
   reason for "the cells exist but do not fire".
5. **Joint, Muscles and EMG, Proprioceptors:** the joint model and the muscle model. For anything that
   depends on the spindle, the Hill muscle.
6. **Motoneurons and Interneurons:** which neurons store signals, if you want to see potentials and
   conductances.
7. Run with a short duration, open the *Summary* table and check who fired. Then, the whole duration.

The chapter *Common problems*, at the end of the manual, lists what to check when the result is not the
expected one.
