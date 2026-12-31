# The scenario editor

The editor is where a scenario is built or changed: which cells exist, what stimulates them, how they
connect and with which parameters. This chapter describes how the editor works and goes through its 17
screens, field by field. The next chapter uses these screens in recipes, one for each kind of experiment.

## How the editor works

**Opening it.** The *Edit* button of a scenario, on the home screen, or *Edit a copy*, on the results
screen. A public scenario is read-only: the editor always works on a copy of your own, which is kept in
*My scenarios*.

<figure>
<img src="../../../docs/assets/guia/editor-en.jpg" alt="The scenario editor on the Nerve Stimulation screen">
<figcaption><b>Figure 4.</b> The editor, on the <i>Nerve Stimulation</i> screen: on the left the menu of
the screens, at the top the name of the scenario and the <i>Run this scenario</i> button.</figcaption>
</figure>

**The menu.** On the left, the screens in four groups:

| Group | Screens | What it decides |
|---|---|---|
| **Simulation** | Scenario; Duration and Time Step | The name, the seed, how long to simulate and with which step |
| **Stimulation** | Injected Current; Nerve Stimulation | What the experimenter applies from outside |
| **Structure** | Descending Commands; Neural Elements; Synapses - connections | Which cells exist, what comes down from the brain and who connects to whom |
| **Parameters** | Joint; Conductances; Sensory Fibers; Interneurons; Motoneurons; Muscles and EMG; Muscles and Tendons; Proprioceptors; Synapses - kinetics; Synapses - dynamics | The values of each model |

The *Scenario* screen also shows a diagram of the structure of the model, in which each part leads to the
screen that configures it; what is not in the scenario appears faded.

**Saving.** Each screen has its own **Save** button, and only it records what was changed on that screen.
Leaving a screen with unsaved changes asks for confirmation, and *Run this scenario* warns that the
simulation uses the saved scenario, without the pending changes.

**Every parameter on one page.** *All parameters*, at the top of the menu, has every field of the scenario in
twelve functional blocks, with a single **Save** for all of them. A search finds a field by its name, muscle or
unit, and a list shows what changes before the save. If one value is refused, nothing is saved. The fields without
effect in the scenario are hidden until asked for. **Print** opens a sheet with the values, for the printer or a
PDF, and **Export (CSV)** downloads them in a table.

**Values outside the limits.** Beside the field, the editor says the valid range (*valid: 0 or more*). A
value outside it is adjusted to the limit when you save, and the message shows what was typed and what was
saved (*Saved, but not exactly as typed*).

**Dimmed fields.** A field that has no effect with the current choices appears dimmed, with a note that
says which choice it depends on (for example, the parameters of the Hill muscle when the muscle model is
another one). The value stays saved, and counts again when the choice changes.

**Screens by pool.** Several screens show one pool at a time (Soleus, Medial gastrocnemius, Lateral
gastrocnemius, Tibialis anterior, Interneurons of the extensors, Interneurons of the flexor). The **Pool**
selector, at the top, switches from one to another with **Change**, and marks the ones that have active
cells in the scenario.

**"from" and "to".** Many parameters of motoneurons, fibers and motor units have two columns: the value of
the first cell of the type and that of the last. The cells in between get values between the two, in the
order of the index. This is what orders recruitment: the first S motoneuron has the lowest threshold, the
last FF has the highest.

**"new in ReMoto 4".** It marks the features added in this version. The default value of each one is always
the behavior of the original ReMoto, so that a scenario that does not touch them gives the published
results.

**Learn more.** Each screen has a help text of its own, with what the model does and where it comes from.

**The equation of a parameter.** The sign *ƒ* beside a field opens its row in *Equations and parameters*, the page
of the guide on the site with every equation of the simulator.

**Running.** *Run this scenario*, at the top, runs the saved scenario and goes back to the simulator with
the simulation open. The **Repetitions** field, beside it, runs several seeds at once (previous chapter).

## Signals over time

Injected current, nerve stimulation, descending commands, imposed angle and fusimotor drive use the same
block of fields to say how a quantity varies in time. The signal is zero outside the window between
**Start** and **Stop**.

| Modulation | Shape of the signal | Fields used |
|---|---|---|
| **none** | No signal: the quantity stays at its base value | — |
| **constant** | The value of the **Peak** from Start to Stop: a step | Start, Stop, Peak |
| **ramp** | Rises in a straight line from 0 to the Peak during the **Width** and stays at the Peak until Stop | Start, Stop, Peak, Width |
| **sine** | Peak × sin(2π × **Frequency** × (t − **Delay**)) | Start, Stop, Peak, Frequency, Delay |
| **square** | Pulses of height Peak and duration Width, repeated at the Frequency | Start, Stop, Peak, Frequency, Width |
| **triangle** | Rises to the Peak during the Width and falls during another Width | Start, Stop, Peak, Width |
| **trapezoid** | Rises during the Width, stays at the Peak during another Width and falls during the third | Start, Stop, Peak, Width |
| **random** | At each step, a value drawn between 0 and the Peak | Start, Stop, Peak |
| **AM** | An amplitude-modulated sine: Peak × sin(2π × Frequency × (t − Delay)) × (1 + **Modulating factor** × sin(2π × **Modulating frequency** × t)) | Start, Stop, Peak, Frequency, Delay, Modulating frequency, Modulating factor |
| **series** | Follows the **points** you write, with linear interpolation between them | Series points |

Two things to watch:

- **Triangle and trapezoid must fit in the window.** The interval between Start and Stop has to be at most
  2 × Width (triangle) or 3 × Width (trapezoid). A longer window is refused, with the message saying which
  Stop or which Width to use.
- **The series** is written as pairs of time (ms) and value separated by a space, with the points separated
  by semicolons and a decimal point: `0 20; 1000 40; 1000 10; 3000 10`. Two points at the same time make a
  step. The window goes from the first to the last point, and the fields Start, Stop and the others are not
  used. With the series, any profile can be imposed.

## Simulation

### Scenario

| Field | What it is |
|---|---|
| **Name** | The name that appears in the list. In a copy, renaming is what makes it yours: while the name is that of the public scenario, the list shows it as *copy of* |
| **Description** | Free text: what the scenario simulates and what you changed |
| **Seed** | The whole number that starts the random draws. The same seed always gives the same result; another one gives another realization of the same experiment |
| **Seed of the subject** (new in ReMoto 4) | Optional, beside the seed: a whole number up to 2<sup>53</sup> from which the draws that build the person come (thresholds and velocities of the axons, thresholds of the neurons, positions of the units, connections, the MUAP of the Fortran and the velocities of the Gaussian). With it, two seeds give the same person with another noise; empty, the seed draws the person too |

### Duration and Time Step

| Field | What it is | Limits |
|---|---|---|
| **Time step [ms]** | The integration step of every model and the interval at which the signals are stored. Smaller is more precise and slower. The default is 0.05 ms | 0.0001 ms or more |
| **Duration [ms]** | How much time is simulated (and not how long the run takes) | Greater than 0; the duration divided by the step does not exceed 2,000,000 steps (100,000 ms with the default step) |

An active nerve stimulus whose *Stop* is after the end of the simulation extends the duration, and the
message on saving says so.

## Stimulation

### Injected Current

Current applied directly to the cells of a pool, without going through synapses, like an intracellular
electrode in every cell of a type. One line per neuron type of the chosen pool (S, FR, FF, or the
interneuron types).

| Field | What it is |
|---|---|
| **Active** | Turns the current on for that type |
| **Neuron compartment** | Soma or dendrite (in the motoneurons; the interneuron has only one) |
| **Amplitude [nA]** | A constant current during the whole simulation, at most 1000 nA |
| **Modulating signal** and its fields | A signal added to the amplitude: none, constant, ramp, random, sine, square, trapezoid or triangle, with Start, Stop, Peak [nA], Frequency, Delay and Width |

The pool selector marks with a dot the pools that have a current on.

With the **random** signal the value drawn between 0 and the Peak holds for the whole step. The current is then a noise, and its effect on the potential depends on the time step: a step half as long
gives a noise 1.4 times weaker. Compare only runs with the same step.

### Nerve Stimulation

Electrical pulses on the two nerves of the model. This is how M waves and H reflexes are produced.

| Nerve | What it supplies |
|---|---|
| **PTN**, posterior tibial nerve | Soleus and gastrocnemii |
| **CPN**, common peroneal nerve | Tibialis anterior |

| Field | What it is |
|---|---|
| **Active** | Turns the stimulus on in that nerve |
| **Start [ms]**, **Stop [ms]** | The window in which there are pulses. The first pulse goes out at Start |
| **Intensity [mA]** | The amplitude of each pulse |
| **Frequency [Hz]** | The repetition rate of the pulses. For a single pulse, use a window shorter than the period |
| **Modulation** and **Width** | How the intensity varies from one pulse to the next: none, constant, ramp, sine, random, trapezoid, triangle or stochastic. This *Width* is that of the ramp, not that of the pulse |
| **Distance to the spinal entry [m]** | From the electrode to the spinal cord: with the conduction velocity, it decides the latency of the H reflex |
| **Distance to the end plate [m]** | From the electrode to the muscle: it decides the latency of the M wave |
| **Motor-unit recruitment order** | How the threshold of the axons is ordered |

The **Pulse and axon threshold** block (new in ReMoto 4) decides how each axon responds to the pulse:

| Field | What it is |
|---|---|
| **Pulse width [ms]** | The duration of each pulse; 1 ms in the original |
| **Axon threshold** | *By current (original)*: the axon fires when the intensity exceeds its threshold, whatever the width. *By charge, with leak*: the axon integrates the stimulus with a time constant and fires when the charge exceeds the threshold, which gives the strength-duration curve; long pulses favor the sensory axons. *Node of Ranvier*: each axon has a node with the channels of the human axon model, from which come the strength-duration curve, refractoriness, supernormality and accommodation |
| **Time constant, motor axons / sensory axons [ms]** | Only with the threshold by charge. The chronaxie is the time constant × ln 2 |
| **Steps of each pulse** | With the threshold by charge or the node of Ranvier. *By the time from its start (original)*: a pulse that starts between two time steps lasts a step less than one that starts on a step, so in a train whose period is not a whole number of steps, as at 0.3 or 60 Hz, the first pulse carries more charge than most of the others, and a response near a threshold changes along the train for that reason alone. *As many as the first pulse* and *Pulse width / time step* give every pulse the same duration |
| **Threshold fluctuation** | The coefficient of variation of the threshold of each axon from one stimulus to the next, as a fraction. With 0, the original, the same stimulus always fires the same axons; above 0, each axon draws a new threshold at each pulse, and the units near the threshold alternate. In nine human motor axons it was 0.0165 (Hales et al., 2004) |
| **Axon threshold coefficient of variation** and **Axon velocity coefficient of variation** | The spread among the axons, motor and sensory, around the values of the *Motoneurons* and *Sensory Fibers* screens |
| **Temperature of the nodes [°C]** | Only with the threshold *Node of Ranvier*, from 15 to 45, per nerve; it shows 36 °C, the value of the original, when the scenario has none. The rates and the conductances of the node follow it with the Q10 of the human axon. Under another threshold it has no effect and is not kept |

The **limb** block (new in ReMoto 4) holds what depends on the person:

| Field | What it is |
|---|---|
| **Skin temperature [°C]** | From 15 to 45. It shows 32 °C when the scenario has none: the velocities of the tables, taken as those of 32 °C. Every motor axon changes by 1.1 m/s and every afferent by 1.7 m/s per degree |
| **Size of the person relative to the subject of the scenario (1.70 m)** | A factor above 0, which shows 1.0, that multiplies the two distances of every nerve once, on saving, as `Scenario.scale_nerves` of pyremoto: the height of the person over 1.70 m, 1.80/1.70 = 1.06 for a person of 1.80 m. It is not kept, and the message after saving gives the new distances |

ReMoto declares the subject of the scenarios 1.70 m tall. It is a convention of ReMoto 4: the thesis that gives the distances of the nerves (Cisi, 2007) does not state the height of the subject modeled.

## Structure

### Descending Commands

The tracts that come down from the brain and drive the pools. Each tract is a set of independent axons;
each axon fires according to a random process whose mean rate the scenario commands.

Each tract has a card. Those that are on come first, open; one that is off takes one line, and **Turn on** opens
it. A card shows only the fields that the choices made in it use: the width, for one, comes into view with a ramp
and not with a constant command. A field out of sight keeps its value when the scenario is saved. A tract that is
off keeps its axons and its process, and not its modulation. At the top of the card is the highest rate that the
command asks of each axon, over 100 ms, which follows what is typed; it turns red above 100 spikes/s, more than
a descending neuron is known to sustain. *All parameters* has the tracts side by side, with every field.

The top of the card also says where the spikes of the tract come from (new in ReMoto 4.15): **Spikes made by
ReMoto**, by the process that the fields describe, or **Spikes imported from a file**. The imported trains replace
the spikes made in that tract, and the other tracts go on with theirs. The card then says how many trains the tract
fires, and the fields that no longer drive its spikes are dimmed; they keep their values when the scenario is saved.
**Take the imported trains out** gives the tract back to ReMoto: it says first that the trains leave the scenario,
and has the link to download them; **Take out and save** then takes them out and saves the scenario.

Below the cards are *Save*, the import of trains from a CSV file and, at the end, the notes on each field.

<figure>
<img src="../img/tratos-en.jpg" alt="The card of a tract with imported trains, on the Descending Commands screen">
<figcaption><b>Figure 5.</b> <i>Descending Commands</i>, with a tract that fires 400 imported trains: its card says
where the spikes come from, and the fields that no longer drive them are dimmed.</figcaption>
</figure>

| Tract | Who it reaches |
|---|---|
| **CM_ext**, **CM_flex** | Direct corticomotor: the motoneurons of the extensors (SOL, MG, LG) and of the flexor (TA). With the calibrated profile of the ankle, from version 3, the axons stand for the whole descending command, and the names are Descending command of the triceps surae and of the tibialis anterior; where each muscle of the triceps surae has a tract of its own, the name is that of the muscle, in the indirect tracts too, and a sentence above the cards says that the code in parentheses does not say whether the tract excites or inhibits |
| **ExcINs_ext**, **ExcINs_flex** | Indirect, through excitatory interneurons |
| **InhINs_ext**, **InhINs_flex** | Indirect, through inhibitory interneurons |
| Excitatory and inhibitory **Synaptic noise** | An independent background input, excitatory or inhibitory, on the motoneurons |

| Field | What it is |
|---|---|
| **Turn on**, **On** | Whether the tract is in the simulation |
| **Axons** | How many axons the tract has |
| **Distribution** | Of the intervals between spikes of each axon: *Poisson* (irregular, CV 1), *Gamma* (more regular the higher the order) or *Gaussian* |
| **ISI mean [ms]** | The mean interval between spikes of each axon. The rate in spikes/s is 1000 divided by it: 10 ms is 100 spikes/s, as the line under the field says |
| **Order of the gamma process**, **Standard deviation of the ISI [ms]** | One field, *Std* in *All parameters*. In the **gamma**, the order of the process (the CV of the intervals is 1/√order). In the Gaussian, the standard deviation of the interval. The Poisson does not use it |
| **Modulation** | How the command varies in time: any of the signals described above, including AM and series |
| **Target** | What the signal modulates: *ISI* (the Peak is added to the ISI mean, in ms) or *rate* (the Peak is added to the rate, in spikes/s) |
| **Start, Stop, Peak, Frequency, Delay, Width, Modulating frequency, Modulating factor** | The fields of the signal |
| **Series modulation** (new in ReMoto 4) | The points, time [ms] and value. With the target *rate* and the ISI mean at 0, the value is the rate itself: any rate profile |
| **Order of the gamma process over time** (new in ReMoto 4), in *Advanced* | For a tract with the gamma process, pairs of a time [ms] and an order, as `0 10; 2000 1`: each order holds from its time to the next, and the Std before the first. It is the command of ReMoto_AIDP, with order 10 in the first 2 s. Empty, the order of the Std for the whole run |
| **Imported spike trains** (new in ReMoto 4.6) | A tract given trains made outside ReMoto (`tractSpikeTrains`, written by **Spike trains from a CSV file**, below, or by `Scenario.set_tract_trains` of pyremoto) fires them, one per axon: its distribution, ISI mean, Std and modulation do not reach the synapses, though they still set the numbers its generator draws (changing them gives another realization of the rest of the run, as another seed would), and its **Axons** must stay the number of trains; to change them, take the trains out first. In *All parameters* the trains are taken out by *Trains*: *Kept* or *Removed* |
| **Spike trains from a CSV file** (new in ReMoto 4.7), below the screen | Gives the chosen tract the trains of a CSV file and saves the scenario at once. One spike per line, `axon,time_ms`: the axons counted from 0, in any order, and a header line allowed, by the same rules as `Scenario.set_tract_trains`, so the same file gives the same trains in both. The tract gets as many axons as the highest axon plus one, or the number in *Axons*, which keeps the axons without spikes at the end. A file that breaks a rule is refused with the number of its line, and the scenario stays as it was; a tract takes at most 5,000 axons and 1,000,000 spikes. The page says when the axons of the tract changed, when spikes come after the end of the simulation (they do not reach the synapses) and when the tract is not active. *Download the trains of …* gives the trains of each tract as such a file, which imports back as the same trains |

Mind the direction: with the target *ISI*, a **negative** Peak shortens the interval and therefore
**raises** the rate. To command in spikes/s, use the target *rate*.

What each tract delivers to each cell (the strength of the synapse, how many cells it reaches) is decided
in *Synapses - connections*.

### Neural Elements

Which cells exist, and how many. Tick a type for it to exist; the number is how many cells it has, from 0
to 1000.

| Block | Types |
|---|---|
| **Motoneurons**, by muscle (SOL, MG, LG, TA) | S (slow, fatigue-resistant), FR (fast, fatigue-resistant), FF (fast, fatigable) |
| **Sensory afferents**, by muscle | Ia (from the muscle spindle: length and velocity), II (from the muscle spindle: length), Ib (from the Golgi tendon organ: force) |
| **Interneurons of the extensors** and **of the flexor** | IaIn (reciprocal Ia inhibition), IbIn (Ib inhibition), RC (Renshaw cell, recurrent inhibition), gII (group II interneuron) |
| **Anatomical position of spinal neurons** | Where each pool starts and ends along the spinal cord, in mm |

A type that is not ticked, or has a quantity of zero, **is not built**: it costs neither time nor memory,
produces no result, and everything that depended on it loses that input. Unticking is the way to take a
pathway out of the circuit (for example, the Renshaw cells) to compare with and without it.

There is no on and off for the receptors: there is one spindle and one tendon organ per muscle, and what
they reach are the Ia, II and Ib fibers of that muscle. With none of them active, the receptor drives
nothing.

The anatomical position only changes a result where distance counts: the *Distance decay* of the synapses
and the declining factors of the Renshaw loop.

### Synapses - connections

Every connection of the circuit. Choose the **Target pool**; the synapses that reach it appear in cards by
the cell of origin (descending tracts, sensory afferents, interneurons, background noise), one line per
kind of synapse, such as *CM_ext → MN S (excitatory)* or *IN RC → MN FF (inhibitory)*. A chart at the top
of the screen shows the active connections.

| Field | What it is |
|---|---|
| **Active** | Turns that pathway on |
| **Compartment** | Where the synapse arrives on the motoneuron: dendrite or soma |
| **Maximum conductance [nS]** | The strength of each synapse |
| **Connectivity [%]** | The probability that each cell of origin connects to each target cell: 30% means that each motoneuron receives, on average, 30% of the axons |
| **Transmission delay [ms]** | The time between the presynaptic spike and the effect on the target cell |
| **Distance decay [mm²]** (new in ReMoto 4) | Each synapse gets the weight dec / (dec + d²), with d the distance between the two cells along the spinal cord. 0 is no decay |
| **Declining factor of RC-MN synapse** and **of MN-RC synapse** | The decay with distance of the Renshaw loop, when the field above is 0. It holds for all pools |

The part **Presynaptic inhibition of the afferent terminals** (new in ReMoto 4) has one line per type of
afferent (Ia, II, Ib) whose terminals reach the motoneurons of the target pool:

| Field | What it is |
|---|---|
| **Source** | The group of neurons whose spikes inhibit those terminals: the afferents of a muscle (*TA:Ia*), a descending tract (*DT:CM_flex*) or a group of interneurons (*IN_flex:IaIn*). With *none*, the default, there is no inhibition |
| **Gain** | From 0 to 1: the fraction of the release that one spike of every neuron of the source removes; the inhibitions add up to the whole release at most |
| **Latency [ms]** | The time from a spike of the source to its effect on the terminals |
| **Time constant [ms]** | How fast the inhibition decays |

It acts on the terminals on motoneurons only. The latency (5 ms) and the time constant (100 ms) shown by
default are starting values, not calibrated.

The **Incoming cell** and **Target cell** filters (active or all) reduce the list to what exists in the
scenario, or show every pathway the model has.

The pathways the model offers are these:

| Target pool | Origin | Effect |
|---|---|---|
| **Motoneurons** of a muscle | CM and ExcINs tracts of the same side | Excitatory |
| | InhINs tract of the same side | Inhibitory |
| | Ia afferents of the muscle itself and of the synergists (SOL, MG and LG among themselves) | Excitatory: the monosynaptic reflex |
| | Group II interneurons (gII) | Excitatory |
| | IaIn interneurons | Inhibitory: reciprocal inhibition |
| | IbIn interneurons | Inhibitory: the inhibition by the tendon organ |
| | Renshaw cells (RC) | Inhibitory: recurrent inhibition |
| | Excitatory and inhibitory noise | Background input |
| **Interneurons** of one side | CM, ExcINs and InhINs tracts of the same side | On the four types. The lines to the Renshaw cells (since 4.4) are off in every public scenario, and their values are provisional, not yet validated |
| | Ia afferents of the **antagonist** muscle → IaIn | Excitatory: this is how the stimulus on the nerve of the antagonist inhibits the muscle |
| | IaIn of the opposite side → IaIn | Inhibitory: the mutual inhibition between the two sides |
| | Ib afferents → IbIn | Excitatory |
| | II and Ia afferents → gII | Excitatory |
| | Motoneurons (S, FR, FF) → RC | Excitatory: the input of the Renshaw loop |
| | Excitatory and inhibitory noise → RC | Background input |

## Parameters

### Joint

| Field | What it is |
|---|---|
| **Joint model** | *Isometric*: the ankle does not move. *Inverted Pendulum*: the body standing, balanced over the ankle. *Position Task*: the foot free, against a load. *Imposed angle (perturbation)*: the ankle follows a signal that you define |
| **Ankle initial angle [deg]** | Where the ankle starts from. 0° is the foot at 90° to the leg; positive is dorsiflexion, negative is plantar flexion |
| **Knee angle [deg]** | It sets the geometry of the gastrocnemii, which cross the knee. 0° is the knee extended. The geometry of the MG and the LG is defined only for the knee at 0° (and at 90°, in the position task and the inverted pendulum): with another value, their length and torque are zero |
| **Load of the position task** | The fraction of the maximum voluntary torque (79 N·m) that the pedal opposes to the foot, from 0 to 1: 0.15 is 15%. Only in the position task |
| **Imposed ankle angle** | With the imposed angle: the signal, in degrees, added to the initial angle (a trapezoid stretch, a sine, a series of points) |

The spindles only see the movement with the Hill muscle model, which computes the fascicle length; see
*Muscles and EMG*.

### Conductances

The voltage-dependent channels of each neuron type, one pool and one type at a time: sodium (gNaM,
activation, and gNaH, inactivation), fast potassium (gKN) and slow potassium (gKQ), and the calcium current
of the dendrite (gCaP). For each one: the **maximum conductance [mS/cm²]**, the **equilibrium potential
[mV]** (with respect to resting potential), the **time-to-peak [ms]** and the **peak values of alpha and of
beta [1/ms]**, the rates of the gates.

The slow potassium is what gives the afterhyperpolarization and, with it, the relation between current and
firing rate. The calcium conductance of the dendrite is that of the persistent inward current.

### Sensory Fibers

For each muscle and each fiber type (Ia, Ib, II), with "from" and "to":

| Field | What it is |
|---|---|
| **Axon threshold [mA]** | The stimulus intensity on the nerve above which the fiber fires |
| **Axon conduction velocity [m/s]** | It decides when the spike reaches the spinal cord |
| **Gamma order** | The regularity of the firing that the receptor commands: the CV of the intervals is 1/√order. 0 keeps the orders of the original (Ia 25, Ib 30, II 400) |
| **Lost fraction of the fibers** (new in ReMoto 4) | One value per type, from 0 (none, as in the original) to 1: the fraction of the fibers counted from the largest down, the fastest and the ones of lowest threshold, the first a pulse on the nerve fires. A lost fiber fires neither from its receptor nor from the stimulus; the fibers that stay are the same as without the loss. To make the fibers slower without losing them, lower their axon conduction velocity |
| **Axon velocities from a truncated Gaussian** (new in ReMoto 4) | For each type, four numbers in m/s, the mean, the standard deviation, the minimum and the maximum (`62 3 55 70`): the velocities of the fibers are drawn from that distribution, as in the Fortran ReMoto, the slowest to the first fiber. Empty, the velocities from "from" to "to" |
| **Sensory axon absolute refractory period [ms]** | One value for all pools, of at least 1 ms |

### Interneurons

For each side (extensors or flexor) and each type (IaIn, IbIn, RC, gII):

| Field | What it is |
|---|---|
| **Threshold [mV]** ("from" and "to") | The firing threshold, from the first to the last cell of the type |
| **Membrane specific capacitance [μF/cm²]**, **Specific resistance [Ωcm²]**, **Total area [μm²]** | The interneuron has a single compartment; these three decide how it charges |
| **Index of INs that will have signals stored** | Which interneurons have potential, conductances and current recorded for the charts. By default, the first of each type |
| **Absolute refractory period** of each type [ms] | One value for all pools |
| **Spontaneous firing rate of RCs**: mean [Hz] and coefficient of variation | The background firing of the Renshaw cells |

### Motoneurons

For each pool, type by type (S, FR, FF), with "from" and "to":

| Block | Fields |
|---|---|
| **Membrane** (new in ReMoto 4) | **Membrane model**: *Pulse channels (original)*, the default, or *Continuous kinetics (persistent Na and Ca)*, which gives the persistent inward current, bistability and self-sustained firing. **Persistent calcium current**, with the pulse channels: *A little below the spike, sustained (Elias et al., 2012)*, that of a new scenario, or *At the threshold of the table (original)*, that of a scenario saved before the choice existed. With the original one and the **Neuromodulation level** above 0, the result depends on the integration step, and the screen says so |
| **General electrotonic parameters** | Dendrite and soma specific resistance [Ωcm²], soma threshold [mV], dendrite Ca⁺⁺ channel threshold [mV], axon threshold [mA], axon conduction velocity [m/s], membrane specific capacitance [µF/cm²], cytoplasm resistivity [Ωcm]; with the continuous kinetics, the **soma persistent sodium conductance** [mS/cm²] (new in ReMoto 4), which by default runs along the pool, from 0.43 at the first motoneuron to 0.67 at the last, and the **slow potassium activation potential** [mV] (new in ReMoto 4), the potential, measured from rest, at which the opening rate of the conductance behind the afterhyperpolarization is half its maximum; 55 by default, and a lower value makes it open at lower potentials |
| **Geometric parameters** | Diameter and length of the soma and of the dendrite [µm] |
| **Additional configuration** | **Index of MNs that will have signals stored** (1) and (2): which motoneurons of each type have potential, conductances and current recorded. By default, the first and the middle one |
| **Conduction block** (new in ReMoto 4) | **Blocked fraction of the pool**, from 0 to 1: the fraction of the motor axons, starting from the slowest, whose spike does not reach the muscle. It is the conduction block of the demyelinating diseases |
| **Loss of motoneurons** (new in ReMoto 4) | **Lost fraction of the pool**, from 0 to 1: the fraction of the motoneurons, starting from the largest, that never fire, at the soma or at the axon. They make no force and no EMG and excite no Renshaw cell; the ones that stay are the same as without the loss. **Reinnervated fraction of the fibers of the lost motoneurons**, from 0 to 1: the fraction of the fibers of the lost ones that the units that stay adopt, all in the same proportion; the twitch and the MUAP of each unit that stays grow by the same factor, and with 1 the pool recovers the maximum force of the whole pool |
| **Modulation of the persistent currents** (new in ReMoto 4) | **Factor of the persistent currents**, 0 or more, one value for the pool: it scales together the gain of the calcium current of the dendrite (with the neuromodulation level of all the pools) and, in the continuous kinetics, the persistent sodium of the soma, as the serotonin and the noradrenaline of the brainstem do. 1, the default, leaves them as in the original; 0 turns them off. With the pulse membrane and a neuromodulation level of 0, as in the scenarios of the original database, it changes nothing |
| **All pools** | Absolute refractory period of the motoneuron soma and of the motor axon [ms]; coefficient of variation of the motoneuron threshold and of the calcium channel threshold; **Neuromodulation level**, from 0 to 1, which in the continuous kinetics is the gain of the calcium current of the dendrite |
| **Axon velocities from a truncated Gaussian** (new in ReMoto 4) | Four numbers in m/s for the pool, the mean, the standard deviation, the minimum and the maximum (`52 6 40 64`): the velocities of the motor axons are drawn from that distribution, as the Fortran ReMoto does for demyelinating diseases, the slowest to the first unit. Empty, the velocities from "from" to "to" of each type |

The axon threshold (in mA) is what decides which units a pulse on the nerve excites directly; the
conduction velocity decides the latency of the M wave and is the parameter that demyelination changes.

### Muscles and EMG

What each motoneuron spike produces in the muscle. One muscle at a time.

| Field | What it is |
|---|---|
| **Muscle model** | *Second-order critically-damped system* (the default: each spike adds a twitch), *Raikova-Aladjov Model* (a twitch with independent rise and fall), *Hill-type Model* (with length, velocity, tendon and pennation) or *Distributed-Moments Model* (it computes the activation, but not the force) |
| **MUAP model** | The shape of the motor unit action potential: Hermite-Rodriguez |
| **Motor unit distribution in a muscle section** | Where each unit lies: preset, random or linear. It decides the attenuation of each potential in the EMG |
| **Twitch peak [N]**, **Twitch time-to-peak [ms]** | The force and the speed of the isolated twitch of each type, "from" and "to" |
| **Tetanus-to-twitch ratio**, **Saturation factor** | How many times the fused contraction exceeds the twitch, and the saturation curve between the two |
| **MUAP scale factor [mV]**, **MUAP duration factor [ms]** | The amplitude and the width of the potential of each type of unit |
| **Mean thickness** of each muscle and **Thickness of the skin layer [mm]** | The geometry of the volume conductor |
| **Constant of the MUAP amplitude attenuation [mm]** and **of the MUAP duration widening [1/mm]** | How much the potential falls and widens with the depth of the unit |
| **Noise/EMG relation** | The white noise added to the EMG, before the filter: its mean absolute value over that of the EMG |
| **Curves of the MUAP** (new in ReMoto 4) | One choice for the muscle: those of the original or those of the Fortran ReMoto, whose two curves are not normalized to the peak (about 0.51 and 0.69 of the scale factor) and whose curve, amplitude and duration are drawn for each unit. It changes the EMG and no spike or force |

**The choice of the muscle model decides what the proprioceptors see.** Only the Hill-type model computes
the fascicle length, and so only with it does the spindle see the movement of the ankle. With the twitch
models, the spindle sees no stretch; and if, besides that, the ankle is isometric or has the imposed
angle, the spindle is not even integrated, and the Ia and II afferents stay in the scenario without
firing. To study the stretch reflex and the feedback from the spindle, use the **Hill-type Model**.

### Muscles and Tendons

The parameters of the muscle model that is in use; those of the other models appear dimmed.

| Model | Fields |
|---|---|
| Second-order | Twitch peak [N] and twitch time-to-peak [ms], by type |
| Raikova-Aladjov | The same, plus the half relaxation time [ms]. The Hill-type model reads them too when its activation is that of Raikova-Aladjov |
| Hill-type | Optimal length [m], maximum muscle force [N], mass [kg], viscosity coefficient, elastic coefficient of the parallel element, pennation angle [deg], slack tendon length [m], toe curvature [L0T], tendon stiffness [F0/L0T], length at linear region onset |
| Hill-type: activation and acceleration (new in ReMoto 4) | One of each for the muscle. **Activation**: the second-order twitch of the original, or the Raikova-Aladjov twitch of ReMoto_AIDP, summed over the spikes and saturated. **Acceleration**: that of the original, or that of ReMoto_AIDP, which is the first divided by cos² of the pennation angle; the equilibrium is the same |

### Proprioceptors

| Block | Fields |
|---|---|
| **Muscle spindle** | **Model**: Mileusnic or Prochazka. **Gamma dynamic** and **Gamma static [spikes/s]**: the fusimotor drive, which decides the sensitivity of the spindle to velocity and to length. The gains of the primary afferent activity (bag1; bag2 and chain) and of the secondary one. **Chain fiber**, in the Mileusnic spindle: *Gives nothing to the afferents (original)*, and then the gains of bag2 and chain reach bag2 only, or *With the gains of bag 2*, as in the source: the rate of the group II about doubles, and the Ia responds more to the length and to the static drive. **Mass of the intrafusal fibers**, in the Mileusnic spindle: *That of the source (original)* or *No mass*. The source added it after the fit, for numerical stability; on the fast stretches of a reflex it makes the acceleration of the muscle raise the firing of the Ia afferents |
| **Fusimotor drive over time** | One signal added to the gamma dynamic and another to the gamma static (only in the Mileusnic spindle) |
| **Golgi tendon organ** | Crago's model: the force of the muscle drives the firing of the Ib fibers |

The spindle is integrated with the Hill muscle model, or with any muscle model when the joint is the
inverted pendulum or the position task.

### Synapses - kinetics

The kinetics of the synapses that reach each pool, one line per type of target cell and per sign
(excitatory or inhibitory):

| Field | What it is |
|---|---|
| **Transmitter [mM]** | The concentration of transmitter that a spike releases |
| **Time-to-peak [ms]** | How long the transmitter pulse lasts |
| **Forward rate [1/ms]**, **Backward rate [1/ms]** | How fast the receptors bind and release the transmitter: the rise and the fall of the conductance |
| **Reversal potential [mV]** | With respect to rest: positive depolarizes (excitatory), negative hyperpolarizes (inhibitory) |

### Synapses - dynamics

The short-term plasticity of each pathway, such as *SOL → SOL (AF Ia-MN S)*:

| Field | What it is |
|---|---|
| **Type** | *none* (every spike has the same conductance), *Depressing* or *Facilitating* |
| **Variation [%]** | How much the conductance falls (depressing) or rises (facilitating) at each presynaptic spike |
| **Time constant [ms]** | How fast it goes back to the resting value |

It is with a depressing Ia-motoneuron synapse that one studies the fall of the H reflex when the stimulus
is repeated (post-activation depression).
