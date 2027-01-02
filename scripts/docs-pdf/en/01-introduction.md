# What ReMoto is and how to use this manual

ReMoto is a research simulator of the human spinal cord and of what it controls. It reproduces, neuron by
neuron, the motor nuclei that drive the muscles of the ankle, the sensory fibers that come back from those
muscles, the interneurons that connect them to one another, the commands that descend from the brain, the
muscles themselves and the joint. A simulation is an experiment: you choose what stimulates the system and
watch what a laboratory would measure (force, torque, electromyogram, angle) and also what a laboratory
cannot measure (the firing of each motoneuron, the membrane potential, each conductance).

This manual teaches how to use ReMoto: to run any of the simulations it offers, to build your own and to
analyze the results, in the browser or outside it. You do not need to know the code or to install anything
to start.

## What ReMoto simulates

| Part of the system | What the model has |
|---|---|
| **Motor nuclei** | The alpha motoneurons of four muscles of the leg: soleus (SOL), medial gastrocnemius (MG), lateral gastrocnemius (LG) and tibialis anterior (TA). Each nucleus has units of the types S (slow), FR (fast fatigue-resistant) and FF (fast fatigable), from 0 to 1000 cells per type, each one with a soma, a dendrite and its ion channels |
| **Descending commands** | Tracts of axons that fire as Poisson, gamma or Gaussian processes, with a rate that is constant or modulated in time (ramp, sine, series of points...) |
| **Sensory pathways** | Afferent fibers Ia and II (from the muscle spindle) and Ib (from the Golgi tendon organ), driven by the models of the receptors or by electrical stimulation |
| **Interneurons** | Renshaw cells (recurrent inhibition), Ia interneurons (reciprocal inhibition), Ib and group II interneurons |
| **Synapses** | Conductance-based, with kinetics, connectivity, delay, and short-term depression or facilitation |
| **Stimulation** | Electrical pulses on the posterior tibial nerve (PTN) and the common peroneal nerve (CPN), and current injected straight into the cells |
| **Muscles and EMG** | The force of each motor unit (three muscle models, the Hill-type one among them) and the action potential of each unit, summed into the surface electromyogram |
| **Joint** | The ankle: isometric, as an inverted pendulum (upright stance), in a position task against a load, or with the angle imposed (stretch) |

The chapters *Inside a simulation* and *The models* explain each of these elements, with the equations and
the papers they come from.

## What ReMoto reproduces, and what it does not

Every comparison of ReMoto with data from people or animals, or with published values, is a row of the
*validity matrix*: the measure, the scenario, the reference, the result, the condition of the measure and
a status. The status is what the comparison found, in that condition only: *reproduces* (inside the spread
of the people, or of the published values), *does not reproduce* (outside it), *open* (the comparison
depends on something the model does not represent), *absent* (the model has no mechanism for the measure)
or *not checked* (open data exist, but no comparison was made). The measures that do not reproduce are
listed with the others.

Each row has an origin too, which says what its data had already served for: *chosen* (a value of the model
was chosen with this measure, so it is not a validation), *source already used* (the source chose another
value, or guides a choice) or *only compared* (no value was chosen with the source, the nearest to a
prediction).

Look for the row of a measure before using it as the target of an inference: a measure that does not
reproduce, or was not checked, is not one. The matrix is not printed in this manual, because every new
comparison changes it. The one of the version online is at {{site}}guide/validity/, where it can be
filtered by status, by origin and by text.

ReMoto helps to reason about the mechanism behind a clinical sign or a nerve test, in research and in
teaching. It does not make a diagnosis, and it must not guide the care of a patient. What has been compared
with data from people so far, and with what result, is in the matrix above.

## What you can do

The table sums up the kinds of experiment ReMoto runs and where to start for each one. The codes (A1,
B1...) are those of the public scenarios, which come ready with the simulator and are described one by one
in the chapter *The public scenarios*; the chapter *How to set up each kind of simulation* says what to
change in each one.

| You want to study | Start from | What is measured |
|---|---|---|
| Recruitment and force in an isometric contraction | A1, A2, A3 | Force, EMG, spikes and rate of each motor unit |
| Force variability and the statistics of the command | A7, A8, C1 | Mean, standard deviation and CV of the force; CV of the interspike intervals |
| H reflex and M wave, and the recruitment curve | B12 | Peak-to-peak of the M wave and of the H reflex in the EMG |
| H-reflex conditioning, reciprocal inhibition | B6, B7 | The amplitude of the H reflex against the conditioning-test interval |
| Stretch reflex | B4, B5 | EMG, spikes of the Ia afferents, force, angle |
| Recurrent inhibition (Renshaw cells) | D1 to D4 | Spikes of the motoneurons with and without the loop |
| Muscle spindle, tendon organ and feedback | E1, E2 | Rate of the afferents, force in closed loop |
| Position task, with and without each afferent pathway | E3 to E6 | Ankle angle, torque, spikes |
| Upright stance (inverted pendulum), ankle impedance | F1, F2 | Center of mass, center of pressure, torque × angle |
| Mechanics of the Hill muscle | F3 | Force × length × velocity |
| Oscillatory commands and system identification | C1 to C8 | Spectra of the force and of the EMG, frequency response |
| Current injected straight into the cells, without synapses | A4, A6, D3 | Soma potential, firing rate, recruitment by current |
| Persistent current, bistability and neuromodulation | A10 | Self-sustained firing after the command ends |
| Conduction in the axon, collision, node of Ranvier | D2, B8 | Spikes at the soma and at the terminal, arrival time |
| Demyelinating diseases (slow conduction, block) | G1 to G6 | Force and position in a reference subject and in two patients |
| Seeing every graphic at once | H1 | Everything switched on at the same time |

## Three ways to use it

| Way | What you need | What for |
|---|---|---|
| **In the browser, on the public server** | Only a browser: {{site}}simulator/ | Learning, teaching, running the public scenarios and variations of them. The simulations go into a queue shared with the other users, and the machine is divided among everyone |
| **In the browser, on your machine** | Java 25 and the code of ReMoto (chapter *Keeping, moving and running on your machine*) | The same screens, with the whole machine for your simulations |
| **Outside the browser** | Java 25 for the command line; Python 3.10 or newer for the `pyremoto` package | Long simulations, sweeps of a parameter, many seeds, clusters, analysis in Python, export to Neo and NWB |

The three use the same engine and the same scenario file (a JSON): with the same scenario, the same seed
and the same engine version, the numbers are identical, bit for bit, in any of them. It is common to build
the scenario in the browser, export it and run the campaign on the command line.

## The abbreviations that appear everywhere

| Abbreviation | Meaning |
|---|---|
| SOL, MG, LG, TA | The muscles and their motor nuclei: soleus, medial gastrocnemius, lateral gastrocnemius (the three plantar flexors, the triceps surae) and tibialis anterior (dorsiflexor) |
| MN, MU | Motoneuron; motor unit (the motoneuron and the muscle fibers it drives) |
| S, FR, FF | Types of motor unit: slow, fast fatigue-resistant, fast fatigable |
| Ia, II, Ib | Afferent fibers: Ia and II come from the muscle spindle (length and velocity), Ib from the Golgi tendon organ (force) |
| RC, IaIn, IbIn, gII | Interneurons: Renshaw cell, Ia inhibitory interneuron, Ib interneuron, group II interneuron |
| CM, DT | Corticomotoneuronal tract; descending tract in general |
| PTN, CPN | Stimulated nerves: posterior tibial (SOL, MG and LG) and common peroneal (TA) |
| EMG, MUAP | Electromyogram; motor-unit action potential |
| ISI | Interspike interval |
| CV, CV₂ | Coefficient of variation; local CV of neighboring intervals |
| MVC | Maximal voluntary contraction |

The screens call the motor nucleus of a muscle its *pool* (the motoneuron pool); this manual uses the two
words for the same thing. The chapter *Glossary* has every term.

## How this manual is organized

- **Part I, first steps:** this chapter and a first simulation in three minutes.
- **Part II, the simulator in the browser:** each screen (the list of scenarios, the simulations, the
  results, the analyses, the batches of repetitions, the editor), recipes to set up each kind of experiment
  and how to keep your work.
- **Part III, the public scenarios:** one by one, what each of them simulates, what to look at and what to
  change.
- **Part IV, outside the browser:** the command line and Python, from scratch, with the reference of every
  option; then, in depth; and the REST API.
- **Part V, analyzing the results:** the files a simulation writes, the catalog of every output, analysis
  recipes in Python and what to keep so that someone can redo your result.
- **Part VI, understanding the model:** what happens inside a simulation and what each element is.
- **Part VII, teaching and reference:** a guide for classes, the glossary, the format of the scenario file
  and the most common problems, with their solution.

If you only want to run a ready-made experiment, read Parts I and II. If you are going to produce results
for a paper, read Part V as well, above all the sections on seeds and reproducibility.

## How to cite

To cite the program, use its DOI: [10.5281/zenodo.24488862](https://doi.org/10.5281/zenodo.24488862), which
always leads to the latest version. In a paper, also state the **engine version** that appears in every
simulation (chapter *Reproducibility*). The paper that describes the simulator is:

- Cisi, R. R. L.; Kohn, A. F. Simulation system of spinal cord motor nuclei and associated nerves and
  muscles, in a Web-based architecture. *Journal of Computational Neuroscience*, v. 25, n. 3, p. 520–542,
  2008. DOI: [10.1007/s10827-008-0092-8](https://doi.org/10.1007/s10827-008-0092-8).

The models added later (active dendrites, force variability, postural control, oscillatory commands,
demyelination) have their own papers, cited in the chapter *The models* and in the description of each
public scenario. Cite the paper of the model your work uses.
