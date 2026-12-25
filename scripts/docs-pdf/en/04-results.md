# The results screen

Opening a finished simulation shows it in the **Results** tab: at the top, what the simulation is
and what to do with it; below, the menus that choose a graphic; and the graphic. This chapter goes through
the panel from top to bottom and lists every graphic there is. The analysis tools on the same screen (EMG
filter, statistics, FFT, subplots) are in the next chapter.

## Which simulation, and compared with which

Two menus come first. **Open simulation** lists all of yours, by scenario and seed, and changes the one in
view. **Compare with** lists the others that have ended and simulate the same time, and draws the one you
choose on the same axes, with the same options: each curve carries the name of its simulation, the lines of
the second one are dashed, and the statistics have a column for each. A graphic that the second simulation does not have on
the same axes stays with the open one only, and the page says so. *Download CSV* and *Export* take only the
open simulation.

## The header: what this simulation is

The first line says where the scenario comes from (*Public scenario · B. Reflexes and nerve stimulation*,
*My scenario · copy of B1*, *Deleted scenario* or *Run imported from a .zip*), its code and name, when the
simulation was made and how much time it simulates.

| Button | What it does |
|---|---|
| **Run again** | Runs the same configuration again with the same seed, as a new simulation. The results are the same, bit for bit |
| **Next seed** | Runs the same configuration with the next seed (the seed of this simulation plus one): another sample of the same experiment |
| **Several seeds** | Asks how many simulations to run and opens a batch of repetitions, with the statistical summary across them (chapter *Repetitions with several seeds*) |
| **See the batch** | Appears when the simulation belongs to a batch: opens the page of the batch |
| **Edit a copy** | On a public scenario: creates a copy of your own of the scenario, exactly as it ran in this simulation, and opens it in the editor |
| **Edit** | On a scenario of yours: opens it in the editor |
| **Show the scenario** | Shows the text of the scenario, and its place in the list |
| **Runs of this scenario (n)** | Opens *My simulations* with only the runs of this scenario |
| **Print** | Shows the sheet before printing it: the charts, the options they were drawn with, the statistics and the provenance, with no buttons. The print window of the browser also saves it as PDF |

When the scenario is no longer in your list, the edit button becomes *Deleted scenario - edit a copy*; on
an imported simulation, *Imported run - edit a copy of the scenario*. Both recreate the scenario as it ran
in that simulation. In other words: **a simulation you kept always lets you recover the scenario that
produced it**.

Under the graphics of a finished simulation, a note reminds you that **a run is a sample**: what the scenario draws (the
spikes of the descending tracts, of the afferents, the noise) comes from the seed, and another seed gives
other numbers. To compare two conditions, run each one with several seeds.

### Provenance and export

Under the graphics, *Where the result came from, and files* opens the provenance and the files; the exports are
among the buttons at the top. The provenance identifies the simulation without ambiguity: the code of the **run** and that of the
**scenario**, the **Scenario SHA-256** (the fingerprint of the configuration file), the **seed**, the
**engine version** and the instant it finished. Write down the engine version together with any number you
are going to publish (chapter *Reproducibility*).

| Button | What it takes |
|---|---|
| **Export (ZIP)** | The whole simulation: the manifest, the configuration used and every result in CSV. It is the file that the *Import…* of *My simulations* takes back, and that the Python package opens |
| **Export (NWB)** | The simulation in a *Neurodata Without Borders* file, for the tools that analyze recordings. It only appears on the servers that have the converter installed; the first download of a long simulation may take minutes |
| **Use in Python** | Shows the commands to open this simulation in Python, as an NWB file or a Neo block |
| **Configuration (JSON)** | The exact scenario of this simulation, ready to run on the command line |
| **files (n results in CSV)** | The list of every output written, each one with its CSV |

## The menus: choosing a graphic

Each scenario opens directly on the graphic that suits its experiment (the EMG in a reflex scenario, the
force in a contraction). To see another, choose in the menus above the graphic and click **Plot**. The
first menu, **Type**, decides which ones follow:

| Type | Menus that follow | What it shows |
|---|---|---|
| **Biomechanical Elements** | Muscle, Graphic, Motor units | Muscle, tendon, EMG, motor units and joint |
| **Neural Elements** | Neural element (Motoneurons, Afferent Fibers, Descending Tracts, Interneurons), Pool (the group or nucleus), the neuron or type, Graphic, Specification | Spikes, rates, intervals, potentials, conductances and properties of the cells |
| **Properties** | Table | The properties drawn for each cell and motor unit |
| **Summary** | — | One row per neuron: how many spikes, rates, conductances received |
| **Spikes MNs, Spikes Ias, Forces, Lengths, General, General for Soleus...** | — | Ready-made layouts: several graphics at once, one per subplot |

**Only what the simulation has appears.** A scenario without afferents does not show *Afferent Fibers*; a
muscle with the twitch model does not show the tendon length, which only the Hill model computes; the
graphics of the joint depend on the joint model. If a graphic you expect is not in the menu, the element
has yet to be switched on or the model chosen in the scenario (chapter *The scenario editor*).

The neuron menu chooses **whose** graphic it is: *All MNs*, *All MNs S* (or FR, FF), or a **stored
neuron**, such as *MN S 1*. The graphics of potential, conductance and current exist only for the stored
neurons, that is, those whose intracellular signals the scenario asked to be recorded (in the editor,
*Parameters → Motoneurons* or *Interneurons*, field *Index of MNs that will have signals stored*). By
default, they are the first and the middle one of each type of motoneuron and the first of each type of
interneuron.

### Reading, zooming and downloading

- **Values under the cursor:** move the mouse over a graphic, or tap it, and the values are written below
  it, with their units. With two curves or more, each has a check box that hides and shows it.
- **Zoom:** drag the mouse over a stretch of the graphic to enlarge it; a double click goes back to the
  whole view. Against time, only the time is enlarged; in the other graphics, the box you draw. With
  several subplots, they share the time axis and the cursor: zooming into one zooms into all.
- **Preview:** for a long series, the screen draws a reduced preview, as a min/max envelope that keeps the
  peaks, and says how many points it shows of how many there are. The CSV always has every point.
- **Download CSV** takes the numbers of the graphic on the screen, with the options chosen (for example,
  the EMG already filtered). **Download PNG** takes the picture.
- The tables (*Properties*, *Summary*) show the first rows; the CSV has all of them.

## Graphics of the biomechanical elements

Choose the **Muscle** (Soleus, Medial Gastrocnemius, Lateral Gastrocnemius, Tibialis Anterior) and the
**Graphic**.

| Graphic | Unit | What it shows |
|---|---|---|
| **Muscle Force** | N | The total force of the muscle over time: the sum of the twitches of every motor unit |
| **EMG** | mV | The surface electromyogram: the sum of the action potentials of the units, with filter, noise and attenuation (next chapter) |
| Muscle Activation - S Type, F Type; Total Muscle Activation | normalized | The activation of the slow units, of the fast ones and of the whole muscle (Hill model) |
| Muscle S Type Active Force, Muscle F Type Active Force; Muscle Parallel Element Force; Muscle Viscous Element Force | normalized | The parts of the force in the Hill model, divided by the maximum force of the muscle |
| Muscle Length, Muscle Velocity, Muscle Acceleration | m, m/s, m/s² | The kinematics of the fascicle |
| Muscle Normalized Length | normalized | The length divided by the optimal length |
| Pennation angle | deg | The angle of the fibers relative to the tendon |
| Tendon Length, Tendon Force | m, N | The tendon of the muscle |
| Normalized Musculotendon Force | % MVC | The force as a percentage of the maximal voluntary contraction of the muscle |
| Musculotendon Length, Musculotendon Moment Arm | m | The geometry of the muscle-tendon unit relative to the ankle |
| MT Length VS Tendon Force; Tendon Length VS Tendon Force; Muscle Length VS Tendon Force | — | One quantity against the other (work loops) |
| **Joint Torque** | N·m | The total torque at the ankle. **Sign:** negative is plantar flexion (soleus and gastrocnemii), positive is dorsiflexion (tibialis anterior) |
| Joint Muscle Torque, Gravitational Torque, Passive Joint Torque | N·m | The parts of the torque |
| **Joint Angle** | deg | The ankle angle: 0° is the foot at 90° to the leg; positive is dorsiflexion |
| Joint Angular Velocity | deg/s | The velocity of the ankle |
| Center of Mass, Center of Pressure | mm | In the inverted pendulum (upright stance) |
| Disturbance | N·m | The disturbance torque applied |
| Joint Angle VS Joint Torque; Joint Angle VS Angular Velocity | — | Hysteresis loops and phase plane of the joint |
| Twitch Peak, Contraction Time, Half-relaxation time, MUAP Amplitude | N, ms, ms, mV | One point per motor unit, in the order of recruitment: the properties of each one |
| Motor Unit Position | mm | Where each unit lies in the cross-section of the muscle (width × depth), which decides the attenuation of its potential in the EMG |

The **Motor units** menu chooses whose graphic it is: the whole muscle (*All MUs*); only one type, in the
graphics of properties (*All MUs S*, *FR* or *FF*); or a stored unit (*MU S 1*), to see the force of one
unit alone and its potential in the EMG. The stored units are those of the stored motoneurons.

## Graphics of the neural elements

### Motoneurons

Choose the nucleus (the muscle) and whose graphic it is: all, one type or a stored neuron.

| Graphic | What it shows |
|---|---|
| **Spike Times** | The *raster*: one dot per spike, the time on the horizontal axis and the index of the motoneuron on the vertical one (those of lowest threshold at the bottom). The **Specification** chooses where the spike is counted: *at Terminal* (at the end plate, which is what the muscle receives) or *at Soma* |
| **Instantaneous Firing Rate (IFR)** | The inverse of each interspike interval, in Hz, over time |
| **Interspike Interval (ISI)** | Each interval, in ms, over time |
| **ISI Histogram** | The distribution of the intervals, with the number of intervals and the width of the bins |
| **Mean Discharge Rate per Unit** | One point per unit: its mean rate in a window (next chapter) |
| **ISI CV per Unit** | One point per unit: the coefficient of variation of its intervals |
| **ISI CV₂ per Unit** | One point per unit: the local variability, between neighboring intervals |
| **Soma potential**, **Dendrite potential** | The membrane potential of a stored neuron, in mV, relative to rest |
| **Conductance** | One conductance of a stored neuron, in nS. The Specification chooses which: gNa, gKf, gKs (the channels of the soma), gCa and gNap (of the dendrite), gExc-dend, gInib-dend, gExc-soma, gInib-soma (the synaptic ones, excitatory and inhibitory, in each compartment) |
| **Injected Current** | The current the scenario injects into that neuron, in nA |
| **Vs x Vdot** | The phase plane of the soma |
| Recruitment Threshold, Rheobase, Somatic Input Resistance | One point per motoneuron: the electrical properties, in the order of the index |
| Axon Conduction Velocity, Axon Thresholds | One point per motoneuron: the axon |
| Neuron Positions | Where each one lies along the spinal cord |
| Threshold VS Input Conductance | One property against the other |
| Normalized Stimulus Rate; Stimulus Rate VS Force | The firing rate of a unit multiplied by its contraction time, and how that relates to the force: how fused the unit is |

### Afferent fibers

For each muscle, *All Ia afferents*, *II* or *Ib*.

| Graphic | What it shows |
|---|---|
| **Mean Firing Rate** | The output of the receptor: the rate that the spindle (Ia, II) or the tendon organ (Ib) commands for the fibers of that muscle. It is one curve per muscle, not the firing of one fiber |
| **Spike Times** | The raster of the fibers: *at Terminal* (arriving at the spinal cord) or *at Stimulus Point* (what the electrical pulse excited) |
| IFR, ISI, ISI histogram, mean rate, CV and CV₂ per unit | As for the motoneurons |
| Axon Conduction Velocity, Axon Thresholds, Recruitment Threshold | The properties of each fiber |

### Descending tracts

One tract at a time: CM_ext, CM_flex, ExcINs_ext, ExcINs_flex, InhINs_ext, InhINs_flex and the synaptic
noises.

| Graphic | What it shows |
|---|---|
| **Mean ISI** | The mean interval the scenario commands for the tract over time: the shape of the command (constant, ramp, sine...) |
| **Spike Times** | The raster of the axons of the tract |
| IFR, ISI, ISI histogram, mean rate, CV and CV₂ per unit | The statistics of the spikes of each axon: it is where you check whether the command has the regularity asked for |

### Interneurons

For each side (extensors or flexor): *All Renshaw cells*, *All IaIns*, *IbIns* or *gIIs*, or a stored
interneuron.

| Graphic | What it shows |
|---|---|
| **Spike Times**, IFR, ISI, histogram, statistics per unit | As for the motoneurons |
| **Soma potential**, **Conductance**, **Injected Current** | Of a stored interneuron. The interneuron has a single compartment |
| Recruitment Threshold, input resistance, rheobase, Threshold VS Input Conductance | The properties of each cell |

## Properties and Summary

**Properties** shows the tables with the values each cell received in that simulation: motoneurons
(threshold, axon threshold, axon velocity, input resistance, rheobase, position), motor units (twitch peak,
contraction time, half-relaxation time, MUAP amplitude, position y and z, widening and attenuation),
afferent fibers and interneurons, one table per nucleus.

**Summary** has one row per neuron with what happened to it: the nucleus, the category, the type, the code,
how many **spikes** it fired, the rate of the first interval and the steady-state rate, the maximum
excitatory and inhibitory conductances it received on the dendrite, how many excitatory and inhibitory
presynaptic spikes reached it, the threshold and the input resistance. It is the quickest way to answer
"how many motoneurons fired?" and "which ones did not fire?".

## The ready-made layouts

The last items of the *Type* menu set up several subplots at once, aligned in time:

| Layout | Subplots |
|---|---|
| **Spikes MNs** | The raster of the motoneurons of each muscle |
| **Spikes Ias** | The raster and the rate of the Ia afferents of each muscle |
| **Forces** | The force of each muscle |
| **Lengths** | The length of the muscle and that of the tendon, for each muscle |
| **General** | The EMG of the plantar flexors, the torque and the angle |
| **General for Soleus** (or MG, LG, TA) | Everything about one muscle: EMG, spikes of the motoneurons, spikes and rate of the Ia afferents, length, force, torque and angle |

*General for* one muscle is the best first view of an experiment: it shows, on the same timeline, what
comes in (afferents), what the spinal cord does (motoneurons) and what comes out (EMG, force, movement).

## Old simulations

A simulation made before the full results screen has only force, spikes, torque and EMG, and the screen
says so. *Run again* redoes the simulation with every graphic.
