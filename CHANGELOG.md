# Changelog

What changed between releases of ReMoto, written for someone deciding whether two results can be
compared.

The section that matters most is **Results changed**. Every run records the engine version that
produced it, and two runs are comparable only when that string is the same. A change that can
alter one bit of the output therefore does two things in the same commit: it changes the engine
version, and it gets a line here saying what moved and by how much. A fix that does not touch the
output goes under **Fixed**.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Every release is
tagged; the releases archived on Zenodo carry their DOI below (see `RELEASING.md`). The commit
identifiers below are those of `master`.

## Unreleased

To be released as 4.16.0. Software version on `master`: `4.16.0-SNAPSHOT`.
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1-num1`.

### Added

- **The list and the rules of a second test of the ankle profile with new data are in the model notes** (issue #280; section 42.6), accepted before any run: twelve measures of ten studies that were never used, how each one is measured and with which motor units, and how many hits are enough. Each measure will be given as a hit, near or far, and the verdict counts only the hits. The inventory of the data already used (section 42.1) has the sources that were missing. A thirteenth measure, with open data, was refused by its own rule, written before the data were opened. No simulation was run, and no result of the simulator changes.
- **The code of the analysis of that second test** (`python/gate/second_*.py`, issue #280): the conditions, the calculations, the program that will run them and the one that will compare them with people. It was tested with made-up data and a made-up engine. The first gate gives the same results as before, and a test holds it. No measure was run, and no result of the simulator changes.

### Fixed

- **The EMG of a grid of electrodes in `pyremoto` works for every unit of a wide pool** (issue #280). With a unit at the edge of the muscle whose fibres lay more than 1 mm beyond it, `grid_emg` stopped with an error, or, on the other side, took the potential at a wrong place. Where no fibre lay so far, the result is the same. The engine does not change.
- **The examples of the page on the command line are those of 4.15.0.** They showed the outputs of earlier releases, and the version as 4.3.0-SNAPSHOT. Their simulations were run again: the first spikes of the soleus contraction, the M wave and the H reflex at three intensities and the report
  of `remoto converge` have other numbers, and the tables of the force and of the design have the same ones. In the Portuguese page, the folders of the example of `--parallel` are those of the commands before it. No result of the simulator changes.
- **The page of the ankle model ends its results in the language of the page.** The Portuguese page showed two rows of the validity matrix in English, long and with the marks of other tables. The two pages now say in short what version 5 won and lost against version 3, and each part leads to
  its row. The script that builds the page stops if a row has no such words, or if a number in them is not in the row. No value, no scenario and no result of the simulator changes.

### Changed

- **The set of values for the ankle is called the ankle profile** ("perfil do tornozelo"), and no longer the ankle model, in the site, in the simulator and in the files of the scenarios. It is a set of values, each with its source, for simulating the muscles that move the ankle of a healthy adult; the equations are those of ReMoto. The home, the page of the scenarios, the glossary and the simulator now say so. The page of the profile begins with what it is, what it reproduces and what it does not, and the test with new data comes after the results. The address of the page, the names `ankle-1` to `ankle-5`, their values and every result stay the same; the field `name` of their files is now "ReMoto ankle profile".

## 4.15.0 (2027-01-02, 9:03 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25897517](https://doi.org/10.5281/zenodo.25897517).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1-num1`.

### Added

- **The site and the manual say that ReMoto does not make a diagnosis** (issue #279). In the manual and at the opening of the group of the demyelinating diseases: it helps to reason about the mechanism behind a clinical sign or a nerve test, in research and in
  teaching, and it must not guide the care of a patient. The home page has the same in one line.
- **The editor says what each parameter is** (issue #265). One or two short sentences open on the name of the parameter, with the mouse, a click or a touch, and with the keyboard on the ƒ beside it, on every screen and on
  *All parameters*, in English and in Portuguese. So do the names that are codes, as `gKQ`, `FR` and `RC`. The names of the conductances stay on one line. No value, no scenario and no result of the simulator changes.
- **A run can save less: `--without force,emg,membrane`** (issue #255, first step). It leaves out of the results the forces with the rest of the muscle, the receptors and the joint; the EMG; or the signals of the stored neurons, in `remoto run`,
  `remoto sweep`, pyremoto (`without=`), the API (`"without"`) and the simulator (*What to save*). The spikes and the tables are always saved. Everything is computed all the same, so what is saved is byte for byte that of the complete run and the engine version does not change.
  The manifest has the list in `without`, absent in a complete run, and whoever asks for an output that was left out is told so. The soleus contraction at 1000 ms goes from 7.3 to 0.35 MB of results with only the spikes and the tables. No result of the simulator changes.

### Changed

- **The public scenarios are in four layers, and the list opens with those to start from** (issue #189). The twelve of *Start here* are experiments in a healthy person on version 5 of the ankle model, and a new study starts from them. The *variants* change something in the person, and the page says what:
  the loss of motoneurons, spasticity and ageing. The *other experiments on the current model* do not reproduce the measure that they are for, and the page says which. The *legacy* ones have the values of the model as published. The model is under test. The lists are in `scenarios/calibrated/layers.json`.
  A test holds each of the twelve to the values of the model, but for those of its experiment, and each variant to the changes that it declares. The codes, the scenarios and the results do not change.
- **`force-variability-5-mvc-ageing` (A23) is now `force-variability-triceps-5-mvc-ageing`** (issue #194): it was the only contraction without its muscle in the name. Asking for the old name answers with the new one.
- **The titles of the calibrated scenarios no longer say *(calibrated)*** (issue #194), which the mark beside them says, and eight of them are shorter or say the task. A copy or a run made under an old title is still shown as that of its scenario. The configurations and the results do not change.
- **`h-reflex-m-wave-published-ia` (B11) is no longer called calibrated** (issue #194). It keeps, on purpose, the published thresholds and synapses of the Ia fibres, which the calibration replaced, so that the comparisons made with it can be repeated.
  The list shows it with the legacy scenarios, under the mark *kept to compare*, and a new study starts from `h-reflex-m-wave` (B12). The scenario and its results do not change.
- **The calibrated profile of the ankle has a version 5, and `ankle` is now that version** (issue #269; sections 37.14 and 37.15 of the model notes). `ankle-5` is version 3 with a pulse of the nerve that lasts exactly its width, thresholds of the axons spread by 15% in place of 5 with Ia synapses of 360 nS
  in place of 330, synapses of the descending tract on the soleus of 390 nS in place of 600 with 1800 axons in place of 1200, and a slow potassium that closes 2.7 times faster in the last slow unit than in the first, in place of 1.5. With five seeds that had not chosen it, 105 of 129 lines are inside people, against 96.
  Its maximal torque, 119.5 N·m, is above the 114 of people, and nine of its fourteen gains are smaller than the variation of the seeds. The gains were measured with the afferents off. With them on it is no better than version 3: 9 of 16 lines of a contraction are inside people, against 10. The maintainer adopted it, and it has not been through the gate, which tested version 3: its status is *under test*.
  **Who wrote `"profile": "ankle"` gets other values from now on, and has to find the command of a contraction again; `"ankle-3"` gives those of before.** The gate and the examples of pyremoto whose numbers are in the model notes now name `ankle-3`. No result of the simulator changes with it; the public scenarios made again on it are in *Results changed* (issue #194).
- **Descending Commands says in each card whether the spikes of the tract are made by ReMoto or imported from a file** (issue #275). The imported trains replace the spikes made in that tract, and the screen only said so in the notes, with the fields as if they still drove the tract.
  The card now says how many trains the tract fires and dims the fields that no longer drive its spikes, which keep their values when the scenario is saved, and a button takes the trains out, after pointing to their download. The import of trains opens with what it replaces.
  *Save* comes right after the cards, then the import, and the notes at the end; the other screens keep the notes above *Save*. No value, no scenario and no result of the simulator changes.
- **`scripts/calibrated-scenarios.py` can write a calibrated scenario again on the current version of the profile** (issue #194, preparation). `remade` keeps the task of the scenario and what it has of its own on purpose, as the loss of motoneurons with age and the
  thresholds of the roots, takes the rest from the profile, and refuses a scenario that would lose something else. The three scenarios of the teaching tasks (issue #113) are
  made from `h-reflex-m-wave` with what their lessons are about: the strong pulse, the loss of motoneurons and the doubled Ia gain. A test lists the calibrated scenarios and these three as waiting, and holds each one that leaves the list to the profile, to a reason for each value of its own and to
  100 spikes/s on each axon. No scenario and no result of the simulator changes.
- **The parameters that exist do not give the Ib inhibition of the soleus at rest the time of people, and no value changes** (issue #215; section 45.6 of the model notes). In the model a pulse at the motor threshold gives no Ib inhibition,
  and in people it takes 11 to 13% of the reflex. Of 96 sets of the thresholds of the Ib fibres, their synapse and the thresholds of the interneurons, chosen by a rule written before, 32 give the curve of people by the strength. In the three
  ahead the inhibition is largest at 2 ms or before, and in people at 5 to 7 ms. The example `ib_strength.py` repeats the search. No scenario and no result of the simulator changes.
- **Wider spreads along the soleus pool bring the start of the H reflex nearer to people and make other measures worse, and no value changes** (issue #249; section 14.9 of the model notes). Spreads of the threshold, of the Ia synapse and of the MUAP, taken from sources of the cat and of
  the 2008 model by a rule written before, were tried alone and together. The three together put three of the three points of the curve inside people, against one, but a tenth of the Ia fibres still gives no reflex. The threshold of the reflex falls below people at every width of the pulse, the depression
  at 1 Hz goes from 45 to 20% (people 57%), the maximal torque from 112 to 116 N·m, the rate of the soleus at 50% of the maximum from 12.6 to 14.3 spikes/s (people 8.0), and 27 lines of the voluntary contraction are inside people in place of 30. No value of the profile, no scenario and no result of the simulator changes.
- **Why the units of the soleus start at the same rate at every force, and what brings them to people** (issue #260; sections 41.10 and 41.11 of the model notes). In people the later units start faster; in the profile they do not, because their excitation grows more slowly, for its size, in a ramp. A `gKQ` that closes 2.7 times faster
  in the last slow unit than in the first, in place of 1.5, puts the six rates at recruitment of the SOL and the GM inside people, against three, by a rule written before. The maximal torque goes from 111 to 116 N·m and the plateau of the soleus at 50% from 8.7 to 10.3 spikes/s, both just above people. It is a candidate for the next version of the profile (issue #269).
  No value of the profile, no scenario and no result of the simulator changes.
- **Why the soleus fires too fast at high force: one cause found, and it is a part** (issue #268; sections 41.8 and 41.9 of the model notes). At half of the maximal torque the soleus of the profile fires at 13.3 spikes/s, and people at 8.0. Six changes were run one at a time, by a rule written before: the spread of the
  recruitment, wider and narrower, the duration of the twitches, the `gKQ` of the S units, and the command to the soleus at 80 and 65%. Only the last goes half of the way to the fastest person, to 11.7 spikes/s, and brings the gastrocnemius medialis to 13.3, beside 13.0 in people; it is not enough alone.
  No value of the profile, no scenario and no result of the simulator changes.
- **The constitution and the guide say which public scenarios may change** (issue #269; section 8 of `CONSTITUTION.md`). The 41 published before 4.0.0 keep their values: 19 of the original database, 16 of projectFR and 6 of ReMoto_AIDP. Those added in 4.0.0
  or after it may get other values, because ReMoto 4 has not been formally announced yet, and this file names each one whose results change. The field `origin.source` of the scenario tells the two apart, and not the prefix `legacy-`. No scenario and no result of the simulator changes.
- **The model notes have a second source in people for the reciprocal inhibition of the soleus, and the thresholds of the tibialis anterior at the roots** (issue #270, part 1; section 45.7 of the model notes). At rest the inhibition begins
  at 0.6 to 0.7 of the motor threshold in three studies, a group of twelve grows up to the threshold as the one person of section 45.4, and two studies of the time course agree at 2 and 3 ms and not at 4 ms. In four studies the reflex of the roots begins in the tibialis anterior at 0.99 to 1.12 times the current of the
  triceps surae, as in `posterior-root-reflexes`. The files of today can give the nerve and the roots different thresholds. No value of the profile, no scenario and no result of the simulator changes.
- **The model notes have the rule of version 5 of the calibrated profile of the ankle** (issue #269; section 37.13), accepted by the maintainer before any run of it. The base is version 3 with the exact duration of the nerve pulse. Three changes are tried over it, in six sets: the spread of the
  thresholds of the axons with larger Ia synapses, a smaller share of the command to the soleus, and a `gKQ` that closes faster along the slow units. A set enters only if it wins two lines more and loses none. A point added on 2026-12-31, before the results, lets one set between those six run after them: a formula written beforehand names it, and it counts only if one run with other seeds confirms it.
  No profile, no scenario and no result of the simulator changes.
- **The parameters that exist do not make the reciprocal inhibition of the soleus grow with the pulse as in people, and no value changes** (issue #211; sections 45.4 and 45.5 of the model notes). In the model a pulse from 0.35 of the motor threshold on fires all the Ia
  interneurons; in the one person of Crone et al. (1987) the inhibition grows from 0.6 to beyond the threshold. Of 169 sets of the synapses, the thresholds and the current of the interneurons and of the thresholds of the Ia fibres, chosen by a rule written before,
  21 make the number of interneurons gradual, and the three ahead lose the time course of the inhibition at 3 and 4 ms. The example `reciprocal_strength.py` repeats the search. No scenario and no result of the simulator changes.
- **A noise of the motoneurons that follows the level, and a lower `gKQ`, were tried, and neither takes the place of the present values** (issue #266; sections 41.6 and 41.7 of the model notes). Two forms of the noise that grow with the command have no more
  measures inside people at 10 and 50% of the maximum than the present one. With 5 times the original `gKQ` in the triceps surae, and not 6, nothing is won or lost; with 4 times, the rate of the soleus at 30% and the maximal torque go above people, and the ΔF of the soleus goes from 0.66 to 0.88 spikes/s,
  with the lowest person at 1.82. No value of the profile, no scenario and no result of the simulator changes.
- **A set for the growth of the M wave, searched as a candidate, which version 5 of the profile has** (issue #267; section 14.8 of the model notes). With the thresholds of the axons spread by 15% in place of 5%, and the Ia synapses of the triceps surae at 360 nS in place of 330, the M wave
  of the soleus grows with the current as in people, and the reflex that is left at half of the M wave falls from 0.89 to 0.64 of its maximum. Five of the five lines that choose are inside people, against two in version 3; one of them is at the edge. The F wave of the soleus
  is rarer, 0.71 of the stimuli against 0.85, measures 7 and 9 of the gate go from one side of people to the other, and the lines with a voluntary contraction were not measured in this search. They were in the test of version 5 (issue #269; section 37.15). The search itself changes no value of the profile, no scenario and no result of the simulator.
- **The model notes say where each error of the gate comes from** (issue #263; section 42.5 of the model notes, last note of 2026-12-30). A table gives, for each of the twelve measures, the cause, how it was shown, and whether it is of the model, of the scenario or of the way of measuring: ten have a cause found, whole or in
  part, the time of the twitch has none, and the latency of the H reflex was inside people. A list of options for the next version says what each would mend and what it would make worse. No value of the profile, no scenario, no verdict and no result of the simulator changes.
- **The gate of the ankle model ran, and version 3 passes in none of the four groups of measures** (issue #187; section 42.5 of the model notes, note of 2026-12-30). It hits 1 of the 12 measures, the latency of the H reflex: 0 of 6 in the motor pool, 0 of 2 in
  the nerve, 1 of 3 in the H reflex and 0 of 1 in the stretch reflex. The model before the calibration hits the same one, and is closer to people in 7 of the 12. The runs are of release 4.14.0, and the predictions were deposited before the comparison
  ([10.5281/zenodo.25788777](https://doi.org/10.5281/zenodo.25788777)). The twelve measures enter the validity matrix, their nine sources go from *never used* to *compared* in section 42.1, and the page of the ankle model and the status of `ankle-3` say that it did not pass.
  No value of the profile, no scenario and no result of the simulator changes.
- **The page of the ankle model is about version 3, the current one, and is in the menu of the guide** (issue #189). It was about version 1. It has every value of version 3 with its source and its kind, a table of the main measures
  against people, read from section 37.12 of the model notes, and the history of the versions. The title is *ReMoto ankle model*, without the version. No scenario and no result changes.
- **In the editor, choosing a reference of the F wave fills the probability at once** (issue #256). *Reference of the probability* now comes before *Probability of the recurrent discharge*, a number typed moves the mark to the reference it is the
  value of or to *Another value*, and a reference with no value for the muscle is disabled, with the reason. What is saved is what the screen shows. The values, the scenarios and the results do not change.
- **The search finds phrases between quotes and the parts of the editor screens** (issue #259). `"F wave"` gives only what has the phrase whole, without accents or case; the rest of what is typed is searched as before. Each part of a screen
  of the editor that has a name, as *F wave*, *Fasciculations* and *Conduction block*, is a result of its own and opens the screen at that part. The button *+ N more* shows the rest of the group, where it used to close the list. No result of the simulator changes.
- **The simulator holds about 85 MB less memory** (issue #257). The home page and the lists of runs kept every public scenario read whole, when they only use the names; now they keep the names. What the pages show does not change, and neither does any result.
- **Where each muscle of the triceps surae has a tract of its own, a sentence above the cards of *Descending Commands* says what the code after the name is** (issue #276): the name of the tract in ReMoto, which does not say whether it excites or inhibits. *Descending command of the
  lateral gastrocnemius (InhINs_ext)*, for one, excites its muscle. Of the public scenarios, `coherence-triceps-30-mvc-noise` shows it, since it is on version 5 of the model (issue #194). No value, no scenario and no result changes.
- **The tracts of the calibrated scenarios have the names of their muscles** (issues #239 and #274). `CM_ext` and `CM_flex` read *Direct corticomotor*, as in the original. Where the tract gives each motoneuron more than the 140 axons that the direct connections from the
  cortex can explain and has the weight by size of the calibrated scenarios, that is, from version 3 of the profile of the ankle, with about 360, they now read *Descending command of the triceps surae (CM_ext)* and *Descending command of the tibialis anterior (CM_flex)*, in
  the editor, in the import of spike trains and in the results. Where each muscle of the triceps surae has a tract of its own, the name is that of the muscle, in the indirect tracts too. Where no such name would be right, a note beside *Direct corticomotor* says that the
  axons stand for the whole descending command. The public scenarios on version 5 of the model have these names (issue #194), and the legacy scenarios keep those of the original. No scenario and no result changes.
- **Every row of the validity matrix says what its data had already served for** (issue #187). The new column *Origin* tells a fit from a prediction: *chosen* (a value was chosen with this measure), *source already used* (its source chose another value,
  or guides a choice) or *only compared* (no value was chosen with the source). The page of the matrix shows it in each row and has a filter for it beside the one of the status. Of the 61 rows that reproduce something, 31 have a chosen part and 12 are of a source
  only compared, at least in part. The check of the rows corrected the first version of section 47 of the model notes and the class of four sources in section 42.1. No row changes its result or its status, and no scenario and no result of the simulator changes.

### Removed

- **Eight calibrated scenarios** (issue #194). Another one shows the same with values nearer to people, or there is nothing calibrated for them to show. What to use instead:
  `coherence-triceps-30-mvc-noise` (A42) for `force-variability-10-mvc`, `force-variability-30-mvc` and `coherence-triceps-30-mvc` (A14, A15 and A28): its units are as irregular as in people, and theirs are not;
  `maximal-contraction-triceps` (A41) for `maximal-contraction-triceps-high-tension` (A21), whose torque is almost twice that of people; `constant-command-triceps-5-mvc`, `-10-mvc` and `-20-mvc` (A16 to A18) for the three
  with the continuous membrane (A25 to A27), which the editor turns on in any scenario; and `legacy-clonus` (E9) for `clonus` (E19), which gave no clonus: the clonus of the ankle is outside the validity of the model.
  Release 4.14.0 is the last one that has the eight, and the model notes and the validity matrix keep their measurements. 82 public scenarios, 17 of them with a list of changes. Their codes are not given to other scenarios, a copy that someone has keeps running, and no result of the simulator changes.

### Fixed

- **Three calibrated scenarios say that no row of the validity matrix compares them with people** (issue #194): `m-wave-motoneuron-loss` (B16), `h-reflex-spasticity` (B17) and `position-task-ageing` (G13) have the mark *updated, not compared* in the list. The page of the ankle model said that they
  have a row, and said it of `m-wave-supramaximal` (B15) too, whose M wave has the row that was made with B11. A test holds the marks to the matrix. The guide of the scenarios also says why the themes C, D, F and H have no calibrated scenario. No scenario and no result changes.
- **The run times of the quick guide, of the manual and of the editor are of this engine** (issue #279). They were of an engine of long ago: 19 to 42 seconds of clock for one simulated second, with four threads. They are now 12 to 27, on a laptop with fewer cores,
  so the two sets do not compare one to one. The quick guide and the manual also say that the longest scenario has 60 s, and not 30. A test keeps the numbers the same in the six texts.
- **The links of the PDF manual use the permanent address of the project, and its example of an engine version is the one of the release** (issue #279). 152 links of each manual led to the host of today, where the cover already had the address
  that redirects to wherever the simulator is. And the chapter on reproducibility showed the name of an engine written by hand, two suffixes behind. The generator now takes the version of the engine and that of the program from the code, and a test
  keeps the chapters from writing them. No result of the simulator changes.
- **`python/examples/spinal_inhibition.py` finds a motor threshold below 10 mA** (issue #270). It looked from 10 mA up, and in version 5 of the ankle profile the M wave of the tibialis anterior is already there at 10 mA, so the strengths were counted from a threshold that was too high. The results with version 3 are the same.
- **The manual has the recruitment curve of the H reflex as `h-reflex-m-wave` (B12) gives it now** (issue #194). Its table, its text and the title of the scenario were those from before version 5 of the ankle model. The M wave begins at 6.5 to 8 mA, and not at 11, and ends its growth at about 25 mA.
- **The range of people of the reflex gain of the ankle in three tables of the model notes** (issue #194; sections 37.10, 37.12 and 37.15). It is 4.9 to 17.1 N·m·s/rad, with a median of 7.5, and not 8.2 to 19.6, with a median of 10.9. Both come from the
  data of van 't Veld et al. (2021a); the old one was measured without taking the mean of the torque out first, as section 25.6 asks for and as the gain of the model was. With either range the model is below every person, and none of the 129 lines compared
  with a range of people changes side, in version 3 with the exact pulse or in version 5. No value, no scenario and no result of the simulator changes.
- **The user manual says that a tract takes at most 5,000 axons from a CSV file of spike trains**, the limit since 4.13.0 (issue #230). It still said 1,000. A test now holds the manual to the limits of the code.
- **The knee angle of the gastrocnemii is said as the program has it** (issue #271). The page of the equations, the help of the parameter in the editor and the comment of the code said that the geometry exists with the knee at 0° only. MG and LG have it at 0° in the four joint models,
  and at 90° in the position task and the inverted pendulum, as the guide and the figure of the editor already said; SOL and TA do not depend on the knee. A test pins it through the joint models. No result of the simulator changes.
- **The model notes give the velocities that the fibres of the Hill type muscle reach in the public scenarios** (issue #271; section 7 of the model notes). They said that these stay within ±1 L0/s, from one scenario. Read at every step of the 26 with this muscle, an active fibre
  shortens at 2.6 L0/s at most, a third of the velocity beyond which the formula of the force turns negative. Only a muscle at rest passes it, at the start of some runs, where there is no active force. No scenario and no result of the simulator changes.

### Results changed

- **Nine calibrated scenarios were made again on version 5 of the ankle model, and their results are others** (issue #194; section 37.15 of the model notes). Each one keeps its task and its name. In place of a calibration of its own it now has the values of `ankle-5`, and a command found again for them, in which no axon fires above
  the 100 spikes/s that a descending neuron is known to keep up; in seven of the nine one did. The triceps surae and the tibialis anterior now have 1800 axons in their tract, and not 400. Highest rate of an axon in release 4.14.0 and now, and what the scenario gives:
  `constant-command-triceps-5-mvc` (A16), 74.9 and 15.2 spikes/s, 4.9% of the maximal torque of the model; `constant-command-triceps-10-mvc` (A17), 86.4 and 19.0, 9.9%; `constant-command-triceps-20-mvc` (A18), 103.8 and 24.8, 19.8%;
  `maximal-contraction-ta` (A19), 400 and 100, 27.1 N·m; `delta-f-ta` (A20), 197.5 and 27.9, a peak of 20%; `trapezoid-triceps` (A22), 144.0 and 29.1, 28.8% on the plateau; `coherence-ta-20-mvc` (A29), 240.1 and 32.1, 19.8%;
  `maximal-contraction-triceps` (A41), 300 and 100, 119.5 N·m, above the 89 to 114 of people; and `coherence-triceps-30-mvc-noise` (A42), 139.7 and 29.1, 30.1%.
  The sensory fibres are off in the nine, and version 5 has not been through the gate. The engine does not change: a copy made before keeps its values and its results, and release 4.14.0 has the nine as they were.
- **Six more calibrated scenarios, of the H reflex, the M wave and the posterior roots, were made again on version 5 of the ankle model, and their results are others** (issue #194; section 37.15 of the model notes). Each one keeps its task and its name. None has a descending command. In release 4.14.0 and now, at seed 1:
  `h-reflex-m-wave` (B12), the example of the home screen, an M wave of 3.31 and 5.17 mV and an H reflex of 8.13 and 7.70 mV; `h-reflex-depression` (B13), a pulse of 5.55 and 5.75 mA, and a depression at 1 Hz of 20.5 (seeds 1 to 3) and 38 to 46% (seeds 1 to 5), where people have 57%;
  `posterior-root-reflexes` (B14), 5.8 and 6 mA, a second reflex of the soleus of 1.74 and 0.06 mV, which now almost disappears, as in people, while that of the tibialis anterior still does not; `m-wave-supramaximal` (B15), 25 and 30 mA, a CMAP of 11.43 mV in both and a twitch of 1027 and 446 N;
  `m-wave-motoneuron-loss` (B16), 25 and 30 mA, a CMAP of 9.86 and 9.83 mV and a twitch of 979 and 425 N; and `h-reflex-spasticity` (B17), Hmax/Mmax 0.77 in both, where B12 has 0.48 and 0.59. The pulse is stronger in B15 and B16 because the last motor axon now fires at 24 to 25.5 mA.
  Tasks 3, 5 and 6 of the teaching guide have the new numbers, and the values to choose in the class are others. The engine does not change, and release 4.14.0 has the six as they were.
- **`ankle-perturbations` (E18) and `position-task-ageing` (G13) were made again on version 5 of the ankle model, and their results are others** (issue #194; section 37.15 of the model notes). Each one keeps its task and its name, with the Ia fibres on, and its command was searched again. In release 4.14.0 and now:
  E18, 69.0 and 14.3 spikes/s for the same mean torque of −7.0 N·m, a stiffness of 25.2 and 21.4 N·m/rad and a reflex gain of 4.0 and −1.5 N·m·s/rad, both below the 10 people and farther from them than before; G13, 68.1 and 16.6 spikes/s, an SD of the angle of 0.092 and 0.027°, 1.65 and 2.2 times that of the young ankle with the same parameters.
  The engine does not change, and release 4.14.0 has the two as they were.
- **`force-variability-triceps-5-mvc-ageing` (A23) and `delta-f-ta-ageing` (A24) were made again on version 5 of the ankle model, and their results are others** (issue #194; section 37.15 of the model notes). Each one keeps its task, its name and the changes of age, and its command was found for the maximal torque of the old ankle. In release 4.14.0 and now:
  A23, 72.8 and 13.0 spikes/s in the fastest axon, and a CV of the torque of 3.28 and 2.12% (seeds 1 to 5), 2.78 and 4.6 times that of the young ankle with the same parameters, each at 5% of its own maximum, where people have 1.44; A24, 132.5 and 19.5 spikes/s, and a ΔF of 0.14 and 2.24 spikes/s, where the older adults have 2.29.
  With these, no calibrated scenario drives an axon above 100 spikes/s, and all of them are on version 5 but `h-reflex-m-wave-published-ia` (B11), kept to compare. The engine does not change, and release 4.14.0 has the two as they were.
- **A value of a table with more than 4 decimals is no longer rounded to 4** (engine suffix `num1`, issue #264). The columns of the original database had 4 decimals, and reading a scenario or saving it in the editor went on rounding to them without notice: one pulse
  every 15 s, written as 0.06667 Hz, ran at 0.0667 Hz, one every 14 992.5 ms, and 0.00005 was 0. Now 10 decimals are kept, enough for what somebody writes and few enough for the remainder of an account not to come in: 0.30000000000000004, as a sweep may write it,
  still gives the result of 0.3.
  - **No public scenario changes, bit for bit:** no value of the tables of the 90 scenarios nor of the profiles has more than 4 decimals.
  - **A scenario of one's own changes if a value of its tables was written with more than 4 decimals,** in the file, by pyremoto or by a sweep. What the editor saved before has 4 already.

## 4.14.0 (2026-12-29, 5:49 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25769213](https://doi.org/10.5281/zenodo.25769213).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1`.

### Added

- **Delete all the simulations, or all of one's own scenarios, at once** (issue #245). *My data*, at the foot of the simulator, has a button for each beside
  *Erase all*, which removes both. The question says how many go. The simulations waiting or running stay, and so do the public scenarios. No result of the simulator changes.

- **Each version of the calibrated profile of the ankle has a name with its number, whose values never change** (issue #189): `ankle-1`, `ankle-2`, `ankle-3` and `ankle-4`. `ankle` is a shortcut to the current version, which is 3,
  so whoever wrote it gets the same values as before. `ankle-4` is the version that the search of issue #237 tried and did not adopt, kept so that the search can be repeated. The page of the ankle model has a short history of the versions. No scenario and no result of the simulator changes.

### Changed

- **The model notes have the rule of version 4 of the calibrated profile of the ankle** (issue #237; section 37.11), written before any run of it and accepted by the maintainer on 2026-12-27:
  which constants may move and how far, the tolerance of each measure, the order of the steps, and what is done when two measures cannot both be met. No result of the simulator changes.
- **The calibrated profile of the ankle stays in version 3** (issue #237; section 37.12 of the model notes). The search by that rule tried 29 sets of two constants of the motoneurons of the triceps surae. The best one brings three rates at recruitment into the range of people and takes three other lines out of it,
  and the maintainer kept version 3. The gate of the ankle model tests version 3, with the tag of this release. What the model lacks, a rate at recruitment that grows more with the force, is issue #260. No profile, scenario or result of the simulator changes.
  Section 37.12 has every line of version 3 against people, measured on the engine of this release: the medians of the contractions are those of the engine of the search (`hfv1`), and the nerve and the reflexes keep the side that they had.
- **The rows of the validity matrix made with the Hill type muscle are measured again on the engine of this release** (issue #237; sections 25.9 and 28.2 of the model notes): the stiffness and the reflex gain of the ankle, the M1 and M2 reflexes, the clonus and the EMG of the position task. Two verdicts change, and both come nearer to people:
  the reflex gain with the Ia synapses at half strength, and the size of the M2 of the soleus with the group II afferents on. The clonus swings the foot 5.3° in `legacy-clonus`, and not 2.9, still below people. The loop of the stretch reflex stays outside the validity of the model.
  The likely cause of the second is the correction of the queue of the synapses in `sqo2` (issue #172). The entry of that correction says that no row of the validity matrix uses groups with two delays; that was wrong for this row, whose runs turn on the interneurons of the group II afferents in a variant of a public scenario.
  The texts of the scenarios E8, E9, E10, E18 and E19 and the teaching guide give the new numbers.
- **The model notes say why the soleus has no second reflex 10 ms after a first one** (issue #210; section 15.4). In the motoneuron one slow potassium conductance
  sets both the firing rate of a contraction and the time before a second discharge. A slower opening with a larger conductance gives the same rate and the same
  time, in an S, an FR and an FF unit alone. The second reflex is absent with the continuous membrane and at half the step as well. The firing rates prevail: the profile
  of the ankle keeps its conductance, and the row of the recurrent inhibition stays *does not reproduce*. `SlowPotassiumSurveyTest` writes the grid. No result of the simulator changes.
- **The model notes compare the amplitude of the surface MUAP of the triceps surae with people** (issue #217; section 21.6). In the calibrated profile, half of the units that
  fire at 5% MVC have a surface MUAP as large as those decomposed in people, with the same median, so its first units are not too small. The EMG of a weak contraction is
  too large instead, 2.6 to 6.8 times the median of people in the soleus and the medial gastrocnemius, and no set of amplitudes gives it together with the maximal M wave.
  The profile and the scenarios keep their amplitudes, and the validity matrix has two new rows. `python/examples/muap_amplitude.py` and `MuapSurveyTest` replicate it.
  No result of the simulator changes.
- **The texts of the scenarios give the level in % of the whole pool, and say how to read a fast descending command** (issue #243). A14 and A15 said that the force
  fluctuates as in people; at the level of people it fluctuates less, as the validity matrix already said. A11 to A18 and A25 to A27 open with their level in % of the
  maximum of the whole pool, and the 30 scenarios whose tract goes above 100 spikes/s say what that rate stands for. No parameter and no result of the simulator changes.
- **The editor shows its messages first in the page, before the menu of the screens** (issue #244). The notice of a tract above 100 spikes/s was below the first table,
  out of sight after a save, and in a phone "Saved." was out of sight too. The notice of the persistent calcium current stays by its choice, and a line at the top leads
  to it. No result of the simulator changes.
- **The screen Descending Commands has one card for each tract** (issue #246). A tract that is off takes one line. A card shows only the fields that its choices use,
  and the highest rate that its command asks of each axon, by the rule of the notice of 100 spikes/s, as the person types. The Std of a gamma process is called its
  order. A field out of sight keeps its value on a save, and *All parameters* still has every field side by side. The scenarios, their files and the results do not change.
- **The model notes compare the input-output curve of the H reflex of the soleus at rest with people** (issue #212; section 14.6). In the calibrated profile the first
  motoneuron answers when 46% of the Ia fibres fire, and in relaxed people a tenth of the fibres gives a tenth of the reflex. A constant current that brings the pool near
  its threshold, 3 nA at most, moves the start of the curve to 20 to 30% of the fibres and not its width, and no conductance of the Ia synapses from 300 to 360 nS brings
  the curve to that of people. The profile keeps its Ia synapses and gets no background; the validity matrix has a new row, *does not reproduce*.
  `python/examples/h_reflex_input_output.py` replicates it. No result of the simulator changes.
- **The model notes compare the depression of the H reflex by pairs of pulses 1 to 5 s apart with people** (issue #213; section 14.7). No pair of values
  of `TAU` and `VARIATION` gives the pairs of pulses and the trains at 1 Hz together, because in the engine the losses of a train add up and in people
  they hardly do. The notes have the pair of values nearest to each protocol, and `python/examples/h_reflex_depression.py` replicates it. The calibrated
  profile of the ankle keeps 2500 ms and 7.5%. No result of the simulator changes.
- **The engine leaves out the exponentials whose result it already knows** (issue #252): those of a channel that is closed and stays closed, such as every channel of a motoneuron
  that has not fired, and those of an instant that was already computed. A synapse looks at the spikes it received only when one is due. The results are the same, bit for bit, so
  the engine keeps its version. `PulseChannelShortcutsTest` and `SynapseGroupShortcutsTest` compare each part with the plain formulas over random sequences of spikes.
- **The motoneurons of pulse channels stand side by side in one array** (issue #254), potentials and synapses, in the order they are updated. Most of the time of a large pool went into
  waiting for the memory of the next motoneuron, and not into its equations. One that has only its membrane to update no longer goes through its axon and its options at each step.
  The results are the same, bit for bit, so the engine keeps its version. `MotoneuronRowTest` compares the array with the classes it replaces, and `NeuronLoopTest` the new loop with
  the update of each neuron, over random pools and inputs.

### Results changed

- **The channels of the motoneurons and the synapses take their exponentials from the core, and not from `StrictMath`** (engine suffix `exp1`, issue #253; section 1 of the
  model notes). `Exponential` is plain Java, a table and a polynomial: a quarter of the time of `StrictMath.exp`, a smaller error (0.51 ulp at most, against 0.85) and the same bits
  on Linux, Windows and macOS arm64. The powers of the gates are multiplications, and the end of a step is exactly the start of the next. No equation and no parameter changes.
  - **The force, the torque, the EMG and the angle are the same, bit for bit,** in the 90 public scenarios at their full duration. What changes is the last digits of the
    signals of the stored neurons and of the instants of the spikes, and in seven scenarios of the rates of the summary. No spike of 70 million appears or vanishes. The largest difference in the instant of one is 0.00001 ms,
    with the continuous membrane, and 0.00000002 ms without it; no signal changes by more than 1.3 millionths of its maximum.
  - **Two runs compared byte by byte differ in 86 of the 90 scenarios.** `legacy-ankle-impedance`, `legacy-descending-axon`, `legacy-descending-tract` and `legacy-spindle-ramp-stretch`
    give the same files.
  - **Time, with one thread:** on top of issue #254, 21% less in the contraction of the soleus (300 ms; 13 to 24% in four pairs of runs), 11% less with the continuous membrane at
    10% MVC (50 ms; 9 to 13%, four pairs) and 3% less in the first 150 ms of the force task (2 to 4%, two pairs), in which no motoneuron fires yet. With all 8 threads the gain of this
    change alone is not clear: 13% in the soleus, 3% in the contraction of four muscles and none in the force task, with more noise than gain in the last two. Partial measures, on a
    notebook in use (Intel Core i5-10210U, Windows 11, Java 25.0.2).
  - `ExponentialTest` holds the error and the exact bits, and `MembraneSettingsTest` the instants of the steps. The references that change are new.
- **The white noise of the filtered EMG has the size that its setting says** (engine suffix `wno1`, issue #241; section 21 of the model notes). *Noise/EMG relation* is the mean
  absolute value of the noise over that of the EMG. The engine, like the original program, drew the noise from 0 to that value: most of it was a constant level that the
  band-pass filter removes, and a quarter of the noise was left. It now has zero mean and the size asked for, in the engine and on the results screen.
  - **The 90 public scenarios now say 0.175, and not 0.7,** which gives after the filter the noise that they had. Their `emg-<muscle>` changes in the first milliseconds of a run,
    and after 20 ms by a constant of less than 0.002 mV in the two scenarios compared. The curve of the H reflex and the M wave of the guides moves by 0.01 mV at most.
  - **A scenario of your own that says 0.7 has four times the noise of before in `emg-<muscle>`.** To keep the noise that it had, set the relation to 0.175
    (*Noise/EMG relation* in the editor, `noiseEMG` in the file).
  - **A run stored by an earlier version** keeps on the results screen the noise that it had; the engine version of its manifest says which it is.
  - **Nothing else changes:** the raw EMG, the force, the torque and the spikes are the same, bit for bit. Checked in the 90 public scenarios at their full duration, output
    by output, apart from the two of the next item.
- **A type with one motoneuron or one motor unit has the middle of each of its ranges, and not the first value** (engine suffix `one1`, issue #242), as Cisi (2007) describes.
  Of the public scenarios it changes two, `legacy-identification-soleus` and `legacy-identification-soleus-renshaw`: the only unit of their lateral gastrocnemius, of type S, has a
  peak twitch of 0.86 N, and not of 0.015 N. The soleus, which they study, has 900 units. In the other 88 no active type has one unit and a range.
- **The Hill type muscle switches from the formula of the shortening to that of the lengthening at 0, and not at 0.1 L0/s** (engine suffix `hfv1`, issue #240;
  `MODEL-NOTES.md`, section 7). Its sources, Cheng, Brown and Loeb (2000) and Elias (2013), switch at 0, where the two formulas meet. The engine, like the Fortran
  ReMoto_AIDP, kept the formula of the shortening up to 0.1.
  - **A fibre that lengthens slowly has more force:** at 0.05 L0/s and the optimal length, 1.079 of the isometric force in the slow fibres, and not 1.045. The jump of up to
    10% at 0.1 L0/s is gone, and with it an oscillation of the muscle from one step to the next (131 m/s² in the soleus stretched at 0.02 m/s; now 0.59).
  - **After a small stretch the force of an active muscle takes about twice as long to relax:** 100 ms after 0.1 mm in 5 ms, the soleus at 5% of activation holds 17.3 N/mm,
    and not 5.6. The static value is the same, 4.3 N/mm.
  - **Only the runs with the Hill type muscle (`"cdMuscleModel": "hill"`) and an active muscle change.** The 64 public scenarios without it give the same results, bit for bit.
  - **Of the 26 public scenarios with it, at their full duration, 24 change.** `legacy-ankle-impedance` and `legacy-spindle-ramp-stretch` do not: their muscles are never
    activated.
    - In eight no spike changes: the six force tasks, `legacy-hill-muscle` and `legacy-spindle-sinusoidal-stretch`. The mean force of a tendon changes by 0.5% or less.
    - In sixteen the spikes change, and the network diverges from there on: the mean force of a tendon changes by 2.7% or less and the spikes of the motoneurons by
      1.5% or less, except in the three scenarios of clonus (up to 4.2% of the spikes) and in the 2 s of `legacy-full-model` (the force of the soleus, −6.3%; the spikes, −10.7%).
      Section 7 has the table, one run before and one after each.
  - **The comparisons with people made in these scenarios were not run again:** the rows of the validity matrix on the ankle perturbations, the clonus and the position and
    force tasks keep the numbers of the engine that ran them. They are measured again once, on the engine of release 4.14.0, before the final
    version of the calibrated profile (issue #237).
  - `HillForceVelocitySwitchTest` holds the values of the sources and the slow ramp. Six references of 40 ms and 24 of the full duration are new.

## 4.13.0 (2026-12-27, 5:45 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25698060](https://doi.org/10.5281/zenodo.25698060).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1`.

### Added

- **The editor has a page with every parameter of a scenario and a single *Save*** (issue #227; *All parameters*, at the top of its menu).
  The parameters are in twelve functional blocks, each with one box, even where two screens show the same value. A search finds them by name,
  muscle or unit, and a list says what changes before the save. If one value is refused nothing is saved.
  - The fields without effect in the scenario are hidden until asked for. In a copy of the full model, 2,904 of the 3,305 fields count.
  - When the scenario was changed in another tab, nothing is written over it: the page shows the new values with one's own changes on them.
  - *Print* opens a sheet with the values as text, for the printer or a PDF, and *Export (CSV)* downloads every field in a table. Both
    open with the name of the scenario, the code of the public scenario it was copied from, its id and the version of ReMoto.
- **The guide has every equation of the simulator and every parameter of a scenario** (issue #228; *Equations and parameters*, in English and
  Portuguese). Each block has its equations as the engine computes them, their source, and a table of its parameters: symbol, name in the editor,
  key in the scenario file, value in the *Full model*, unit and condition of use. In the editor the sign *ƒ* beside a field opens its
  row. The tables come from the code, and a test compares them. The page says which version of the engine its equations were checked against,
  and a test fails when the engine has another one.

- **The editor and `pyremoto` say when a descending tract fires faster than any axon is known to sustain** (issue #230). The screen *Descending Commands* names each tract
  above 100 spikes/s over 100 ms, and `maximal_contraction` (`python -m pyremoto maximal`) warns when its command is above that. Neither stops a run or changes a result.
- **The screen *Descending Commands* and the guide say what the axons of `CM_ext` and `CM_flex` stand for:** the whole descending command, that is, cortex, brain stem and interneurons, in an effective number
  and not an anatomical count (issue #230).
- **The guide has a page for people who use NEURON** (issue #233; *For NEURON users*, in English and Portuguese): which key of a scenario file is each
  of its terms, in which units, what has no counterpart, when to use each program, and a script that builds the passive cell of a scenario in NEURON.
  The site, the README and `CONTRIBUTING.md` now point to the [Discussions](https://github.com/remoto-simulator/remoto/discussions) of the repository, the place for questions.

### Changed

- **Version 3 of the calibrated profile of the ankle** (issue #230; section 37.10 of the model notes). The tracts have 1200 axons in the triceps surae and 1800 in the tibialis anterior, instead of 400: 360 on each motoneuron, an effective number,
  chosen for the model to reach its maximal force with each axon at 100 spikes/s and not at 300 and 450. The maximal torques stay (111 and 27 N·m). Two comparisons with people are lost by little, and the
  notes say which.
  - **What uses version 3:** `"profile": "ankle"` in a diff of `scenarios/calibrated/`, and the code of the gate of the ankle model (`python/gate`), with a dated note in section 42.5. The gate does not run on this release.
  - **What stays in version 2:** the results of section 37.9 and the comparison with NEURON. It is now `"profile": "ankle-2"`, with the same bytes. A diff of one's own that named `"ankle"` has to name `"ankle-2"` to give the same scenario.
  - **What does not change:** the engine, the original model and every published scenario. Those with a calibrated profile, E18, E19 and A41, stay in version 1.
- **The public scenarios with the pulse membrane have the rule of the persistent calcium current written, `"sustained"`** (issue #226;
  `MODEL-NOTES.md`, section 17.2). They are 80 of the 90, and their results are the same, bit for bit: the current is off in all of them.
  - It matters to whoever takes one of these files directly, for the command line or `pyremoto`, and raises the *Neuromodulation level*
    (`gammaCa`): the run now has the current of the article, as a copy made on the site, and not that of the original program. To have the
    current of before, write `"persistentCalcium": "original"` in the settings.
  - A file without the setting goes on meaning `"original"`, with the results it had. `remoto run`, `sweep` and `converge` now warn when a
    scenario runs with that rule and the current on, because the result depends on the integration step.
  - In `pyremoto`, the warnings of the runner now come as a `RuntimeWarning`. Before, `run_local` and `sweep_local` dropped them.
- **The model notes set a limit for the rate of a descending axon** (issue #230; section 26.4): 100 spikes/s in a contraction that is held, the rate of the
  fastest neurons recorded in monkeys. Many published scenarios are above it, and none was changed.
- **The gate of the ankle model waits for the rate of the descending axons** (issues #187 and #230; section 42.5 of the model notes). Its run on 4.12.0 was
  stopped before any prediction was written or compared with people. It runs again after the release of 4.14.0, on the version of the profile that issue #237 leaves, and not on this release. No result of the simulator changes.
- **The model notes say what a second reading of the engine against its sources found** (issue #238): the EMG, the muscle, the joint, the spindle, the tendon organ,
  the presynaptic inhibition and the node of Ranvier. Three findings have issues and are not corrected yet: the noise of the filtered EMG (issue #241), a type with one motor unit (issue #242), and one that comes before the gate: the Hill type muscle switches its force-velocity
  relation at 0.1 L0/s, and its sources do at 0 (issue #240). Section 42.5 now says what happens with a defect of the engine found after the gate. No result of the simulator changes.
- **In the gate, the maximal contraction of the model before the calibration is at 250 spikes/s, the rate of its publications** (issue #230; section 42.5 of the
  model notes, note of 2026-12-27; `python/gate`). It is no longer looked for up to 2000 spikes/s, where no axon fires. The calibrated model keeps the definition of section 46.1.

### Fixed

- **Three examples of `pyremoto` give the levels they name again** (issue #229): `ankle_torque.py`, `ankle_emg_spectrum.py` and `corticomuscular_coherence.py`. They had the maximal
  torques and the commands of the engines until 4.11.0. Now they have those of the engine of 4.12.0, and each level is within 1% of the maximum. No result of the simulator changes.
  - In the triceps surae the 100% is 355.21 N·m. In the tibialis anterior it is 48.42 N·m, the torque at 2000 spikes/s, which is not a maximum with all the units: 38 to 44 of the 50 FF
    units fire there. With `--maximum 250` it is 173.31 and 17.46 N·m.
  - They stop at a record of an engine before 4.12.0, instead of mixing it with the new ones.
  - The numbers of these examples in section 46.4 of the model notes and in the validity matrix were measured again. One verdict is lost: the EMG of the soleus, in % of that of the maximal contraction,
    is above every person from 10 to 40% of the torque. The CV of the force of the tibialis anterior is now at the edge of the people at 15 and 30%, and still below them at 20 and 25%.
- **The editor no longer cuts a descending tract to 1000 axons when it saves** (issue #230). The limit is 5000 axons for each tract, also in a file of imported spike trains; that of the neurons of a type stays at 1000.
- **Three labels of the editor said something else than the engine computes** (issue #231). In the tendon of the Hill-type muscle the names of
  two parameters were swapped: `K_T` is the *Toe curvature*, in L0T, and `C_T` the *Tendon Stiffness*, in F0/L0T. The constant of the MUAP
  amplitude attenuation is a length, in mm, not 1/mm. No key, value or result changes, in the public scenarios or in saved ones.

## 4.12.0 (2026-12-26, 6:21 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25668876](https://doi.org/10.5281/zenodo.25668876).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1`.

### Results changed

- **The noise of a random injected current is 1.9 times that of 4.11.0, with the same *Peak*** (engine suffix `inj1`, issue #224;
  `MODEL-NOTES.md`, section 43.2). For the noise of 4.11.0, multiply the *Peak* by 0.53; to keep the mean too, in a signal that lasts the whole
  run, add 0.24 times the old *Peak* to the *Amplitude*. Both hold at any step, in the two membranes of the motoneurons.
  - Only the runs with an injected current whose modulating signal is *random* (or *stochastic*, which the editor does not offer there) change.
    No public scenario has one: the 90 give the same results, bit for bit.
  - The current is now drawn once per step, between 0 and the *Peak*, and keeps that value for the whole step. It was drawn at each evaluation of
    the current, 4 per step in 4.11.0, and the draws of a step averaged out.
  - It also keeps the noise of one neuron apart from the spikes of the others. With `jst1` the number of evaluations depends on the state of the
    motoneuron, so the noise of the whole network would change when one motoneuron fired.
  - Without `inj1` this version would change that noise all the same: 34% stronger in the pulse membrane, because of `evt1`, and 37% weaker in
    the continuous one, because of `jst1` (0.05 ms, a peak of 20 nA, unit 401 of the soleus).
  - It still depends on the integration step, as it always did: half the step gives a noise 1.4 times weaker. Compare runs with the same step.
- **The pulses of the channels and of the synapses start and end at their own instants, and the soma no longer oscillates after a spike**
  (engine suffix `evt1`, issue #219; `MODEL-NOTES.md`, sections 2.3 and 8.2). The comparison with the NEURON simulator led to three errors.
  Every run with spinal neurons changes, and has to be repeated to be compared with new ones.
  - **With a fast command the synapses gave too much conductance.** Two spikes of an axon within the pulse of its synapse held open the
    others that had started after it, as in the original. So the runs of earlier versions with a strong command have too much force. The
    excess of conductance is under 1% up to 100 spikes/s per axon and 11% at 300, at any step (120 axons in Poisson processes on a
    motoneuron, 2 s). In `maximal-contraction-triceps`, with the same command (seed 1, 0.5 to 1.5 s), the force falls 3.4% in the soleus,
    5.6% in the medial gastrocnemius and 5.3% in the lateral, with all of `evt1`. In a submaximal contraction the fall depends on the
    rate of each axon. In `legacy-soleus-contraction` (seeds 17 to 21, 0.5 to 1 s) the force goes from 340 to 287 N (−15.5%) at 333 spikes/s and
    from 63 to 52 N (−18.5%) at 250. In the ankle profile, at 45 and 60 spikes/s, the torque falls 1.6 and 0.3% (seed 1). A fast command
    calibrated to a force has to be calibrated again.
  - With the pulse membrane, three units of the soleus now fire the same spikes as in NEURON at the default step, each within 0.1 ms in 1 s. Before,
    they fired up to 0.9% faster, and the spikes were up to 9 ms away.
  - In part of the FR units of the ankle profile the potential alternated from step to step after each spike, and the afterhyperpolarization of the unit 825
    came out 23% too deep. An implicit method of the same order replaces the Runge-Kutta in the pulse membrane, and is stable at any step.
  - The rule `"sustained"` of the persistent calcium current turns it on and off where the soma crosses the threshold, and not at the end of the step.
  - The synapses receive their spikes in the order of arrival in every group. In the continuous membrane the synapses are what changes.
  - In the maximal contraction half the step now changes the force by less than 0.1%; it was 0.6 to 0.9%.
  - In A12 the torque at 250 spikes/s, the 100% of the levels of `constant-command-triceps-*-mvc`, goes from 180.7 to 173.3 N·m (seeds 1 to 3, all
    the engines of this version). The commands stay, and the three torques are now 4.4, 10.0 and 20.6% of it.
  - The maximal contraction of the whole pool (`MODEL-NOTES.md`, section 46.2) needs a faster tract in the pools as published. In A12 it is 355.2 N·m at
    1650 spikes/s, and it was 346.9 at 600; in A25, with the continuous membrane, 354.6 at 675, and it was 349.6 at 475. The pool of A11 does not fire whole
    even at 1500 (seed 1), and it did at 850. `pyremoto maximal` looks up to 1000 if not told otherwise: use `--to-hz 2000`.
  - Three examples of `pyremoto`, `ankle_torque.py`, `ankle_emg_spectrum.py` and `corticomuscular_coherence.py`, still have the maximal torques and the
    commands found with the engines until 4.11.0, so their levels in % are no longer the ones they name (issue #229).
- **The Ia, Ib and II fibres driven by the spindle or the tendon organ fire at a rate that no longer depends on where the
  electrode is** (engine suffix `aff1`, issue #220; `MODEL-NOTES.md`, section 5). After each spike the fibre waited for its refractory
  period and also for the spike to travel from the muscle to the electrode, as in the original program.
  - A fibre alone fires faster: at 50 Hz of the receptor, 12% in the Ia, 13% in the Ib and 25% in the group II; at 20 Hz, 6% in the Ia.
  - A stimulus given while a spike is on its way now fires the axon, and the two spikes that meet annihilate.
  - Only the scenarios in which a receptor makes a fibre fire change, 28 of the 90 public ones: `ankle-perturbations`, `clonus`,
    their two originals and `legacy-clonus-healthy-gain`; the six of `legacy-force-task`, the ten of `legacy-position-task` and
    `position-task-ageing`; `legacy-full-model`, `legacy-ia-feedback`, `legacy-postural-control`, `legacy-spindle-ramp-stretch`,
    `legacy-spindle-sinusoidal-stretch` and `legacy-stretch-reflex`. The other 62 are the same as with `evt1` alone, bit for bit.
  - In `legacy-stretch-reflex` the soleus has 13% more Ia spikes before the stretch and its motoneurons fire 4.6% more in it (five
    seeds). In `legacy-position-task` its motoneurons fire 42% more from 0.3 to 1.2 s, with 7.6% more force (four seeds).
- **The motoneuron membrane with continuous kinetics has its persistent sodium current** (engine suffix `nap1`, issue #221;
  `MODEL-NOTES.md`, sections 2.1, 10 and 17.1). Its conductance was 1e8 times too small, so the current was absent from 4.1.0 to 4.11.0.
  The pulse membrane, the default, does not have this current, and every scenario with it is the same.
  - Every run with `cdMotoneuronModel` `mnModelContinuous` changes, and has to be repeated to be compared with new ones. Ten of the
    90 public scenarios have it: `legacy-bistability`, the three `constant-command-triceps-*-mvc-continuous`, and
    `legacy-force-task` and `legacy-position-task` in their three `-continuous` versions.
  - The motoneurons fire more under the same input: units 1 and 401 of the soleus of `legacy-bistability`, alone, under 2 nA with
    `gammaCa` 0.3, go from 35 to 38 and from 25 to 29 spikes/s. A command calibrated with this membrane has to be calibrated again.
  - Nine of the ten scenarios have a new command, found again, with `jst1` too, for the mean torque or angle of the same scenario with
    the pulse membrane (seed 1). In spikes/s per descending axon:
    - `constant-command-triceps-5-mvc-continuous`: 67.386 → 59.766;
    - `constant-command-triceps-10-mvc-continuous`: 75.219 → 66.678;
    - `constant-command-triceps-20-mvc-continuous`: 86.354 → 76.276;
    - the three `legacy-force-task` with the membrane: 180.5 → 150.959;
    - `legacy-position-task-continuous` and `legacy-position-task-demyelinated-continuous`: 61.391 → 51.99;
    - `legacy-position-task-conduction-block-continuous`: 96.66 → 81.173.
  - Two conclusions about these scenarios change, over five seeds. In the force task the standard deviation of the torque is now 1.4 times that
    of the pulse membrane, and no longer the same. In the position task of S1 the foot stays 0.09° lower than with the pulse membrane.
  - In `legacy-bistability`, whose command did not change, 494 of the 900 motoneurons of the soleus go on firing after the command is withdrawn, and
    not 310, and the mean force of the last second is 924 N, and not 347 (seed 17, this release against 4.11.0).
- **The spikes of the membrane with continuous kinetics no longer drift with the step** (engine suffix `jst1`, issue #223;
  `MODEL-NOTES.md`, sections 2.1 and 43.2). The dendrite, the gates and the soma took turns in each step, and each action potential came
  a little off its time. Now they advance together, and an action potential in three parts of the step.
  - Against the NEURON simulator, at the default step, three motoneurons fire the same number of spikes in 28 cases of 2 s, each spike within
    0.04 ms. Before, a spike could be 20 ms away.
  - It changes the same ten public scenarios as `nap1`, and no other. In a whole simulation the mean torque changes by about 0.1% and the number
    of spikes by 0.2 to 0.4%, so what it corrects is the instants of the spikes.
  - In this membrane a step above 0.05 ms is taken in parts of 0.05 ms or less. A coarser step no longer gives other rates.
  - A simulation with this membrane takes about 12% longer (elapsed time, median of 12 pairs of runs far apart from one another, on a notebook),
    with the same memory.
- **With a step above 0.05 ms, the force, the torque, the joint angle and the other series of the muscles, the tendons, the
  receptors and the joint have a sample per step** (engine suffix `dec1`). They came out with the first sample only, and the
  run ended with success: in `legacy-force-task` at 0.1 ms, 62 of its 108 series.
  - At 0.05 ms or less, the step of every public scenario, nothing changes, bit for bit, and no reference was made again.
  - The spikes, the EMG and the stored signals of those runs were right. A run with a coarser step has to be repeated for
    the series above and for what was computed from them: without a window, `mean(torque)` in `remoto sweep` gave the value of
    the first sample, and with a window after it, no value.

### Added

- **The guide shows every parameter of a public scenario, and compares up to four of them side by side** (issue #225; page
  *Scenarios*, section *Parameters*). Each parameter has its name, unit and value, read from the scenario by the screens of the editor.
  The comparison opens with what differs, says which values the engine does not use in that scenario and why, has an address of its own
  to share, and is saved as CSV. The same table is at `GET /api/scenarios/public/{id}/parameters`.
  - It also shows what no screen of the editor has, and only the file of the scenario keeps: the foot and the external torque of the
    position task, which the three scenarios of clonus use, and the modulation of the stimulus of a nerve.
- **The motoneuron with the pulse membrane as a cell of the NEURON simulator, and the comparison of the two** (issue #218;
  `python/neuron`; `MODEL-NOTES.md`, section 2.3). The rheobase and the input resistance are the same. What
  differed came from the step of ReMoto, and is corrected in this release (engine suffix `evt1`, above).
  - A test compares ReMoto with the stored output of NEURON, which does not have to be installed.

### Changed

- **`scenarios/calibrated/profiles/ankle.profile.json` is now version 2 of the profile of the ankle; to repeat an earlier result, use
  `ankle-1`** (issue #202; `MODEL-NOTES.md`, section 37.9). Version 2 is chosen as a whole. It takes the chain fibre and the persistent
  calcium current of their articles, a maximal force of the triceps surae that gives the torque of people, the depression of the Ia
  synapses fitted to the table read the right way round, a longer MUAP in the tibialis anterior and a weaker reciprocal inhibition. Each value
  has its source and its class: measured in people, from another model, or tuned here.
  - The notes say which values each group of measures depends on. Five hold most of the comparisons: the recurrent discharge of the
    soleus and that of the tibialis anterior, the Ia synapses of the triceps surae, their depression, and `gammaCa`.
  - The three public scenarios made with version 1 name `ankle-1` and give the same outputs, bit for bit.
  - With it these come into the range of people: the plateau rate and the slope of the rate of the soleus, the median frequency of the EMG of the
    tibialis anterior, the reciprocal inhibition, the second posterior root reflex of the soleus at 50 and 200 ms, and the fall of the H reflex at 2 Hz.
  - These leave it, by little: the rate at recruitment of the soleus at 30% MVC and of the medial gastrocnemius at 50%, the slope of its rate, and
    the coherence between the two gastrocnemii. The cause is the persistent calcium current. The reflex gain and the stiffness of the ankle are
    as far from people as before.
- **No passive spring of the joint is added to the ankle, and the notes say why the reflex goes with a stiff fibre** (issue #214;
  `MODEL-NOTES.md`, section 25.8). In a slow movement at rest ReMoto has 16.5 N·m/rad at 0°, inside the spread of 23 people
  (Riemann et al., 2001), and no source was found that separates the joint from the muscles. The curve is too flat: too stiff at −10° and
  too soft at +10°. With the short-range stiffness of a fibre the spindle reads less of the stretch, and the Ia rate rises 0.45 as
  much. The validity matrix has two new rows.
  - The stiffness, the reflex gain and the clonus of the ankle stay outside the validity of the model.
  - No result changes.
- **The trains of Floeter and Kohn (1997) are compared through the article, now read, and not through the thesis that described the
  model** (`MODEL-NOTES.md`, section 14.1, and two rows of the validity matrix). The fall of the smaller H reflex is 75%, not 74%, and
  the plateau comes at the fourth pulse, not after five or six. No result and no verdict changes.
- **The code of the gate builds its calibrated scenarios with the profile of the ankle** (`MODEL-NOTES.md`, section 42.5, note of
  2026-12-25; `python/gate`): the original, the changes of the task, and then the profile. It waits for version 2 of the profile
  and refuses any other. No published scenario changes, and no measure was run on ReMoto.

- **The gate of the ankle model has a new target date, 2027-01-15, and a rule for a pool that never fires whole** (issues #187 and #190;
  `MODEL-NOTES.md`, section 42.5, two notes of 2026-12-26). The date was 2027-03-26. The maximal contraction is looked for up to 2000 spikes/s and,
  if no rate fires the whole pool, the torque at 2000 is taken and the result says so. No measure of the list was run.
- **The notes say where the thresholds of the spike come from** (`MODEL-NOTES.md`, section 43.1, and the page of the models). The 12.35
  to 20.9 mV of the original tables are those of motoneurons of the cat (Gustafsson and Pinter, 1984), put in by Watanabe et al.
  (2013). With them the rheobase is 1.6 to 1.8 times that of the article of 2008. No result changes.
- **The notes say how to choose the units when a firing rate is compared with people** (`MODEL-NOTES.md`, section 15): by the criterion of
  the study, which can reverse a result (Watanabe, Batichotti and Duarte, 2026). No result changes.
- **The list of publications has the theses, two more papers of the group and three studies that used the simulator or its models**
  (Kuck et al., 2017; Nakajima et al., 2017; Batista-Ferreira et al., 2022).

- **A new scenario has the persistent calcium current of its article, and the file says so** (issue #222; `MODEL-NOTES.md`, sections 2.1 and
  17.2). The setting `persistentCalcium` of the pulse membrane is now `"sustained"` in a copy of a public scenario, made on the site or by the
  API, and in one made by the new `Scenario.new` of `pyremoto`. With `"original"` the result depends on the integration step.
  - **No result changes in a scenario already saved.** A file without the setting goes on meaning `"original"`, in the editor, the command
    line, the API and `pyremoto`, and the editor writes that on the next save. The public files are the same, with the same outputs, bit for bit.
  - It matters to whoever raises the *Neuromodulation level* (`gammaCa`) of a new scenario: the current starts nearer the threshold of the spike and
    lasts longer than before. The command has to be adjusted again, and one with a base rate has to start from 0. To have the current of the
    original program, choose *At the threshold of the table (original)*.
  - `remoto run` and `Scenario.load` read the public files as they are. To raise `gammaCa` from one of them, write the setting too, or start from
    `Scenario.new`.
  - The *Motoneurons* screen says that the result depends on the step while the pulse membrane, the original rule and a level above 0 are together.
- **The list of scenarios opens with the calibrated ones**, and the buttons are now *Calibrated*, *Legacy* and *All*, each with a
  tip that says what it means. A line at the foot says how many themes have only legacy scenarios, and shows them. The search
  looks in all the scenarios, whichever button is chosen, and *My scenarios* is always in view.

### Fixed

- **The editor says that the velocity of the axons by type has no effect when the pool has the truncated Gaussian** (issue #225). The
  engine draws the velocities from the Gaussian, and the fields by type looked as if they counted. No result changes.
- **The editor has the square signal for the modulation of the stimulus of a nerve** (issue #225), which the engine always had: in
  `legacy-fatigue-mg`, which uses it, the screen showed a dash.
- **A link to a page of the site keeps what was chosen in it when the page opens in the other language** (issue #225), such as the
  filter of the validity matrix.
- **`maximal_contraction` of `pyremoto` with more than one simulation at a time** could end with an error where one at a time gives the
  maximum: it also makes runs at commands above that one, and a run that the model stopped there ended the search. Its results are the same,
  with fewer runs: the last seeds run only at the commands where they can still make most of them. With the new argument `make`, a program can keep the runs of a search and go on from them.
- **The exports of `pyremoto` to Neo and NWB took the integration step as the sampling interval of every series**, and the
  engine keeps the force, the torque, the joint angle and the other series of the muscles and the joint at about 20 kHz. With a
  step below 0.05 ms those series came out with a time axis too short, and no warning: half as long at 0.025 ms, a tenth in
  `legacy-node-axons` (0.005 ms). The interval now comes from the times of each series.
  - At 0.05 ms the files are the same, with one exception: the mean interval of a tract with Gaussian intervals has one sample
    per interval drawn, and is now an `IrregularlySampledSignal` in Neo and a `TimeSeries` with `timestamps` in NWB.
  - The runs, their CSV files and the EMG and stored signals in the exports were right. A file exported from a run with a finer
    step should be made again; no run has to be repeated.

## 4.11.0 (2026-12-24, 5:29 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25613984](https://doi.org/10.5281/zenodo.25613984).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1`.

### Results changed

- **The Golgi tendon organ adapts in seconds, as in its source** (issue #196; `MODEL-NOTES.md`, section 44; engine
  suffix `gto1`). The filter of the tendon organ took the step in ms, as in the original program, and its equation
  is in seconds. After a step of force the Ib rate starts at 1.7 times the steady one; it now comes down with time
  constants of 0.5 and 5 s, and before it did so in 0.5 and 5 ms. The steady rate is the same. There is no option.
  - Only the scenarios with Ib fibers change: `legacy-full-model`, `legacy-postural-control` and
    `legacy-position-task-ia-ib`, whose references were made again. The other 87 are the same, bit for bit.
  - The Ib inhibition is stronger in the first seconds of a contraction and fades after them. In
    `legacy-position-task-ia-ib` the soleus gives 14 to 18% less force from 0 to 2 s and 3 to 4% less from 2 to 10 s
    (three seeds); over 2 to 30 s the mean angle and the mean force stay within 1% (one seed).
  - In `legacy-postural-control` the Ib interneurons fire 80% more in the first 3 s, the motoneurons of the soleus 3
    to 10% less, and the body falls 14 to 17 ms later (three seeds). In `legacy-full-model` those of the MG
    fire less in every seed, and the others change in both directions.
  - A measure of the steady Ib rate should leave out the first 5 to 10 s: a run starts with the organ at rest.

### Added

- **One definition of the maximal contraction, and a command that measures it** (issue #200; `MODEL-NOTES.md`,
  section 46). A level in % MVC of A11 and A12 was a level in % of the torque at 250 spikes/s, at which most
  of the fast units are silent: 0.37 of what the whole pool of the tibialis anterior gives, and 0.52 of that
  of the triceps surae. So a "20% MVC" was at 7 and at 10%.
  - `python -m pyremoto maximal`, or `maximal_contraction`, gives the mean torque at the lowest rate of the
    tract at which every motoneuron is active in most of the seeds 1 to 5, with the rates of the units.
  - Every row of the validity matrix with a level in % MVC now says which maximum it uses, and at which level
    of the whole pool it is.
  - The comparisons with people were made again at their level: A11 and A12 fire faster there and hold the
    force more steadily than people, and rows on the rates, on the fluctuation of the force, on the synchrony
    and on the EMG that said "reproduces" no longer do. The level of the EMG of the medial gastrocnemius now
    does. Without the weight of the tract by size the force of the triceps surae is as steady as with it,
    against what section 37.2 said.
  - The programs `ankle_torque.py`, `ankle_emg_spectrum.py`, `corticomuscular_coherence.py` and
    `force_variability.py` of `python/examples` run at those levels.
  - The maximal force of each muscle for version 2 of the ankle profile is chosen, with its source. That of
    the triceps surae is tuned to the torque of people. The profile of today does not change.
  - No scenario changes its command or its results; the text of 13 of them now says the level of the whole
    pool.
- **The chain fiber of the spindle can contribute to the Ia and II afferents, as an option of the scenario** (issue
  #197; `MODEL-NOTES.md`, section 6.1). The original program never sets the gains of this fiber, so the gains "of
  bag 2 and chain" reach bag2 only. With `spindleChain` at `"source"`, or *Chain fiber* on the *Proprioceptors*
  screen of the editor, the chain has the same two gains, as in Mileusnic et al. (2006). It is off by default
  (`"original"`), and only the Mileusnic spindle uses it. The engine version gains `chn1`; without the setting no
  result changes, bit for bit.
  - Against the figures of the article, with its gains, the error over 16 panels goes from 46 to 19 pps, and the six
    peaks of the triangular stretches come within 7% of its own. With the gains of ReMoto and one scale for every
    panel, it goes from 40 to 17 pps.
  - In the scenarios the rate of the II about doubles, the Ia gains 4 to 56% at rest and on a plateau,
    and in the stretch of `legacy-stretch-reflex` the soleus fires 23% more with no fusimotor drive and 4% more
    with it.
  - Section 6 of the notes no longer says that the peak of the spindle, about 100 pps, is that of the article for the
    same stretch: the article gives 125 to 290 pps there, with gains about 2.6 times those of ReMoto.
- **Three inhibitions of the soleus against people at rest: the reciprocal, the recurrent and the Ib** (issue #201;
  `MODEL-NOTES.md`, section 45). `python/examples/spinal_inhibition.py` runs one protocol of people for each, and the
  validity matrix has a row for each. Nothing was fit, and none of the three has the size it has in people:
  - Reciprocal: 2 to 5 ms after a pulse at the motor threshold the reflex is at 0.00, 0.07, 0.27 and 0.43 of the test, against
    0.85 to 0.89 in people. All the interneurons fire, and their synapse on the motoneurons is too strong.
  - Recurrent: the second reflex, 10 ms after the first, does not come back, with or without the Renshaw cells, since the slow
    potassium current of the motoneurons stops it. In people it is 80 to 87% of a small first reflex. The rates of the same
    motoneurons in a contraction ask for a stronger current, and this reflex for a weaker one.
  - Ib: a pulse at the motor threshold fires few of the Ib fibers and no interneuron, so the reflex does not change. In people it
    falls by about 11%.
- **A second pulse on the same nerve, as an option of the scenario** (issue #201): `nerveStimulus`, with
  `secondPulseInterval` (ms) and `secondPulsePeak` (mA). The engine version gains `scp1`; without the setting no
  result changes, bit for bit. The original had this train in its code, and no way to ask for it.
- **Two simulations on the same axes, and the results on paper.** In the *Results* tab, *Compare with* draws another
  simulation of the same duration with the same options, and the statistics have a column for each. *Print* shows the
  sheet before printing it: the charts, the options they were drawn with and where the result came from.
- **The values under the cursor, in the charts of the results.** Below each chart, the time and the value where the
  mouse is, with their units. The legend shows the stroke of each curve instead of a hollow square that looked like a
  check box, and has real check boxes, to hide and show, only where there are two curves or more: a click on the name
  used to take the only curve away, with the axes. In the charts against time a drag zooms into the time only: it
  zoomed into the height too, and a drag a little off the horizontal left the curve out of view.
- **The force that resists the compression of the fibers in the Hill muscle, as an option of the scenario** (issue
  #209; `MODEL-NOTES.md`, section 7): `hillCompression`, by muscle, with a strength, a rate and a length. It is in
  the source of the active force (Cheng, Brown and Loeb, 2000), under 0.70 of the optimal length, and the original
  left it out. The engine version gains `cmp1`; without the setting no result changes, bit for bit. Of the 26
  public scenarios with this muscle, only `legacy-postural-control` goes under 0.70. With twice the rate of its
  command the run stops at 2.7 to 4.3 s, and with the force it goes to the end, with the fibers held at 0.537 (three
  seeds).
- **The code of the analysis of the gate** (`MODEL-NOTES.md`, section 42; `python/gate`): the conditions and the
  calculations of the twelve measures, the program that writes the predictions of the calibrated model and of the one
  before the calibration, and the one that compares them with people. The protocol asks for it in the tag that the
  gate runs. It was tested on made-up data only, and no measure was run on ReMoto. How it reads
  what the protocol left open is in a dated note of section 42.5, as provisional.
- **In `pyremoto`, for the same analysis:** `delta_f` smooths the rates by support vector regression too
  (`smoothing="svr"`, Beauchamp et al., 2022) and takes how long the test unit fires (`min_duration_ms`) and how long
  before the control it stops (`min_end_lag_ms`); `maximal_contraction` and `set_constant_command` take several tracts,
  and a muscle in which no motoneuron fires counts as silent, where it stopped with an error. The numbers given before
  are the same.

### Fixed

- **The depression of the H reflex in people was read the wrong way round** (issues #98, #151 and #188;
  `MODEL-NOTES.md`, sections 2.1, 14.1 and 14.5). Ceñal Cisneros et al. (2026) give 29.5 and 29.7% of the first
  reflex as what is left of it on the plateau in the legs, a depression of about 70%, and the notes took it as a
  depression of 29.5%. No result changes: the scenarios give the same output, bit for bit.
  - The pair of `h-reflex-depression`, `posterior-root-reflexes` and the profile of the ankle (4500 ms and 1.7%)
    was fitted to the wrong curve. It gives 20.5% at 1 Hz and 31.8% at 5 Hz, against 57.0 and 70.2%, and its row
    of the validity matrix goes from "reproduces" to "does not reproduce".
  - The fast component of the depression (issue #163) was compared with the same value. With the right one, two of
    the four values run give the trains at 5 Hz, and still none gives the trains and the pairs of pulses together.
- **The torque of the ankle at rest was wrong by 0.32 N·m in the notes** (issue #188; `MODEL-NOTES.md`, section 25). The
  passive torque at 0° with no command is −2.470 N·m, and the notes had −2.789, a mean that held the end of the burst
  at the start of the run. The torques "from rest" of sections 25 to 25.6 are 0.32 N·m more negative than written, and
  `legacy-ankle-perturbations` holds 4.62 N·m and not 4.30. No result changes.
- **An error in a table of the scenario stops the run, and no longer shortens the network** (issue #208). The assembly
  of the network wrote the error to the terminal and went on with the rows read before it. With an empty name in one
  row of the descending commands, a scenario ran with no neurons and ended as done. An empty cell in the primary key
  of a table is now refused, as the original database did, and so is an integer with more than 32 bits. The validation
  says it before the run, with the table and the column, and also any other table that cannot be read. An empty cell
  anywhere else is still read as 0 or as no name. No public scenario changes, bit for bit.
- **The second pulse of a nerve is given after a single pulse too** (issue #201). At 0 Hz its start was zero times
  infinity, not a number, and it never came. No scenario could ask for it before, so no result changes.
- **A simulation that leaves the range of the Hill muscle stops and says why** (issue #198; `MODEL-NOTES.md`, section
  7). As the fibers shorten their pennation grows, and at 0.47 of the optimal length in the soleus it reaches 90
  degrees, where the model has no value. The simulation went on to the end and gave NaN as if it were a result, for
  example when the body falls in a postural control with a strong command. It now stops at that step, with the
  muscle, the instant and the length, and gives no results.
  - The same holds for any other state of a muscle or of the ankle that is not finite.
  - The site says the reason in both languages; the API and the manifest have it in `error`; `remoto run`, `sweep` and
    `converge` print it and exit with 4, a new code; `run_local` raises `RunFailed` with it.
  - A sweep goes on with its other simulations. The measures of the one that stopped are empty, and the end of the
    output (in pyremoto, a `RuntimeWarning`) says which ones and why.
  - A Hill muscle of a nucleus with afferents and no motoneuron is passive. It gave NaN, in the torque of the ankle too.
  - `remoto run` leaves the manifest as `FAILED` after any error of the engine; it stayed `RUNNING`.
  - The guide says from which to which length the force has a source: 0.68 to 1.32 of the optimal length.
  - No simulation that ended with finite numbers changes: the 90 public scenarios are the same, bit for bit, and the
    engine version too.

### Changed

- **The stiffness, the reflex gain and the clonus of the ankle are declared outside the validity of the model** (issue
  #188; `MODEL-NOTES.md`, section 25.7). A search by a rule written before the runs, over 18 combinations of the
  short-range stiffness, the mass of the spindle and the fusimotor drive, found none with the stiffness and the reflex gain
  of people together.
  - The validity matrix has three new rows, two of them for `ankle-perturbations` (E18) and `clonus` (E19), which until
    now were not compared with people. The scenarios that show these measures say it in their text.
  - For version 2 of the ankle profile the short-range stiffness stays off, the spindle keeps its mass, and the Ia synapses
    keep 330, with a depression of 2500 ms and 7.5% (section 14.1), fitted to the H reflex read the right way. The
    profile of today does not change.
  - No result changes.
- **"Use in Python", in the results of a simulation, installs pyremoto from PyPI** (issue #182):
  `pip install "pyremoto[neo,nwb]==X.Y.Z"`, with the version of the site, in the place of the address of the
  repository.
- **The page of the simulator has three tabs, each with the whole width**: *Scenarios*, *My simulations* and
  *Results*. The text of a scenario is beside the list, in its parts: what it simulates, what to look at, what to
  change, and the details and sources, closed. The list shows all the scenarios, only the calibrated or only the
  legacy ones, and the teaching scenarios are under their tasks. The address says what is open, so the *Back* button
  of the browser works. In the options of a graphic each check box is beside its label, all in one row.

## 4.10.0 (2026-12-23, 6:33 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25582249](https://doi.org/10.5281/zenodo.25582249).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1`.

### Added

- **The persistent calcium current of the pulse membrane by the rule of its article, as an option of the
  scenario** (issue #186; `MODEL-NOTES.md`, section 17.2). With `persistentCalcium` at `"sustained"`, the
  threshold of the calcium of each motoneuron is that of its spike less 5.2 to 4 mV, as in Elias, Chaud and
  Kohn (2012), in every type and nucleus, and the current stays on while the soma is above it. In the tables of
  almost every scenario the current starts at 0.2 to 0.4 of the threshold of the spike, and above it the
  original inverts the channel at every step or two. The choice is on the motoneuron screen of the editor. It is
  off by default (`"original"`) and has no effect with `gammaCa` 0. The engine version gains `pca1`; without the
  setting no result changes, bit for bit.
  - Against the article: the largest current of its Fig. 2 is 14.9 nA here and 15.04 there, and a motoneuron of the
    soleus keeps firing with no injected current, as there.
  - In the triangle of the tibialis anterior, with `gammaCa` 0.30, ΔF is 2.7 spikes/s in A13 and 3.1 in A20, against
    4.2 in young adults and −0.1 to 0 without the current, and in A20 the units are recruited, peak and leave at the
    rates of people. With 0.60 ΔF is 3.2 to 3.3 and the units start too fast. 0.30 is the value chosen for the
    calibrated scenarios; none has it yet (issue #194).
  - In the triceps surae at 30% MVC, with 0.30, the rates fall from 12.8 to 10.3 spikes/s and the SD of the torque from
    0.54 to 0.24% MVC. The units stay more regular than those of people.
  - Section 17.1 of the notes said that the original tables do not give the distance between the thresholds of the
    calcium and of the spike. The article does, and two public scenarios follow it: corrected.

- **The page of the validity matrix ends with the works its rows cite, in full**: authors, year, title, journal,
  volume, pages and DOI, with the open data set where the comparison used one. Each citation of a row leads to its
  reference. The list is in `MODEL-NOTES.md`, after the table, and a row that cites a work without its reference does
  not pass the tests. No value, comparison or status of the matrix changes. The paired-unit criteria in section 17 of
  the model notes had the wrong DOI for Orssatto et al. (2021), which is corrected.
  The row of the force of the muscle while it lengthens now names its source, Thelen (2003); no value
  or status changes.

- **For teachers: how to run the tasks with a class** (issue #204). The teaching guide, in both languages, gives the time
  of one run of each task and of one run for each of 30 students, on 2 processors of a notebook, and says what fits in
  a lesson, how to hand out a ready result, how to shorten a run and how to use a computer of the room as the server.
  The guide said that tasks 3 and 4 take about 1 s; on that notebook one run takes 11 to 13 s.
  - `scripts/class-rehearsal.py` plays a class on your own server: N browsers behind one address press *Run* almost
    together, and the report says how many were refused and how long the last one waited.
- **`pip install pyremoto` is enough to run a simulation** (issue #182). The package carries the command line of
  ReMoto, the 90 public scenarios and the licences of the libraries, and brings Java 25 through `jdk4py`: neither a
  copy of the repository nor a JDK is needed. It works on Linux and macOS (x86-64 and arm64) and on Windows (x86-64);
  on another machine, Java 25 is installed apart. The results are those of the command line of the same version, bit
  for bit, and the CI checks it on a machine with no Java, for one scenario of 500 ms. The package is on PyPI from
  4.10.0 on.
  - A public scenario goes by its id: `run_local("legacy-soleus-contraction")`. The path of a file works as before, and
    a file with that name comes first. `public_scenario_ids()` lists them.
  - The runner of the package is the last one looked for, after `jar=`, `REMOTO_JAR` and `remoto-cli/target/`, so a
    build of one's own is still used; and Java the same, after `java=`, `REMOTO_JAVA`, `JAVA_HOME` and the `PATH`.
  - `python -m pyremoto version` shows the versions of pyremoto and of the engine, and which runner and Java it uses.
  - **pyremoto has the version of ReMoto from now on**: after 0.13.0, which was in the repository at 4.9.0, comes
    4.10.0, and `pip install pyremoto==4.10.0` installs ReMoto 4.10.0. The Python interface may still change in a
    minor release, and this file says so.
- **The files of a release on GitHub** (issue #182): the web program, the command line, the package of pyremoto, the
  licences of the libraries with the source code of JFreeChart, and the SHA-256 of each file. It is for the releases
  that get a DOI, which are the ones published there.

- **The protocol of the gate of the ankle model, and the inventory of the data already used** (issue #190;
  `MODEL-NOTES.md`, section 42). On 2027-03-26 one frozen model of the ankle is compared with people who took no
  part in its tuning (issue #187). The section says beforehand which sources the project has already used, each one
  tuned, compared or never used; which twelve measures are compared, all of sources never used: six of the motor
  pool, two of the nerve, three of the H reflex and one of the stretch reflex; and what counts as a hit. Five
  decisions are marked as provisional. The sources of the list and its reserves are not compared with ReMoto until
  the gate. A test of pyremoto fails when a source of the validity matrix, of `datasets/`, of the profile or of a
  calibrated scenario is not in the inventory. No parameter, result, reference or default changes.
  - Section 42.5 has the first dated notes, after a second reading of the sources: the course of the stretch in
    measure 12, the temperature in measure 8, the first reflex in measure 10, and the values of five reserves. The
    interval of measure 12 is now 40.4 to 43.3 ms, from the recorded files of its source, in the place of 41.8 to
    44.6 ms; the values of the other eleven do not change, and those of measure 4
    were calculated again from the table of its source. Nothing of ReMoto was compared with them.
  - The records of `popesco2026a`, `popesco2026b`, `grison2025`, `caillet2022` and `takahashi2024` in `datasets/`
    said what the data were downloaded for as if they had been used. They say now that no comparison was made.
  - Seven public datasets, 38 articles and nine theses on the ankle were added to the inventory (issue #205), for
    the calibration of version 2 of the profile: torque and twitch of the muscles and of single units, rates, ΔF and
    thresholds, velocities of the axons, maximal M waves, the inhibitions of the spinal cord and the stiffness of the
    ankle. The datasets are `luu2021`, `mesquita2022`, `lacourpaille2017`, `jakubowski2024`, `kishimoto2021`,
    `hussain2016` and `pascualvaldunciel2025` in `datasets/`. The article of `kishimoto2021` could be read only in
    its abstract. No value of them is used yet.
  - Three additions to the protocol, in a dated note of section 42.5: the model before the calibration is measured by the
    same code, as a comparator; the predictions go to a repository of a third party before they are compared with
    people; and sources published after the tag make a group apart. The measures and the verdict do not change.
  - How the code of the analysis reads what the protocol left open, in another dated note: the units of the ΔF and their
    controls, seeds with no value, 4 pairs of pulses and 20 turns in one run, and others. All of it is provisional.

- **The model of the ankle has a name, a version and a page: "ReMoto ankle model, version 1, under test"** (issue
  #189, first stage). The page (`/guide/ankle-model/`, in English and Portuguese) has every value of the profile of
  the ankle with its source, the scenarios that use it, the rows of the validity matrix measured with it and the
  verdict of each group of measures of the gate, none run yet. `scripts/model-page.mjs` builds it from the profile
  and from the page of the matrix, and the release runs it. The three public scenarios that use the model
  (`ankle-perturbations`, `clonus` and `maximal-contraction-triceps`) say so in `origin.model` of the file, in the
  list of the simulator and in the guide. A test fails if a value of the model changes and the version does not. No
  parameter or result changes.

- **The outputs of a run have English names in pyremoto** (issue #199). `run["force-SOL"]` is `run["forca-SOL"]`,
  `run["spikes-SOL"]` is `run["disparos-SOL"]`, and so on for every output the engine writes; the table is in the
  guide, in both languages, and in `output_names.json`. pyremoto takes either name in `run[...]` (new, it
  opens an output of any kind), in the readers, in the exports to Neo and NWB and in the measures of `sweep_local`,
  `calibrate`, `cmap_scan` and the batches of a server; the kinds are `series`, `spikes` and `table`. The lists show
  the English name with that of the file beside it, and an unknown name is an error that says the closest ones. The
  examples, the README, the guide and the manual use the English names in Python. The names of the files, of their
  columns, of the site and of the command line do not change, and a script written with them runs as it is. Two
  decisions are provisional: the names themselves, and that those of the files work through version 4 with no warning.

### Changed

- **The README starts with who uses ReMoto** (issue #207): five ways to start, a first result in Python and the same
  one in MATLAB, where the model fails, and how to cite. The part for who works on the code is the same, further down.
- **A server accepts 60 simulations from one address, and not 20** (issue #204; `remoto.simulation.max-per-origin`).
  A class in a computer room reaches the server from one address: with 20, in a rehearsal with 30 browsers that
  pressed *Run* on task 3 within 10 seconds, 22 were refused at least once; with 60, none. It is the default, for who
  did not set the value; the queue of the whole server is still 200.
- **pyremoto no longer goes on with another runner or Java when the one asked for is not there** (issue #182). A
  `jar=` or `REMOTO_JAR` that does not exist, and a `java=` or `REMOTO_JAVA` that does not run or is older than 25, are
  errors that say so. A Java older than 25 in `JAVA_HOME` or on the `PATH` is passed over.
- **87 of the 90 public scenarios have a new name, which says what they do** (issue #193). The name says the task,
  then the muscle or the level when there is more than one, then the condition when it is not a healthy person; the
  origin, the number in the original database and `-calibrated` are not in it any more. `legacy-` at the start marks
  the 62 scenarios with the parameters of the model as published: `remoto-17-default-soleus-contraction` is now
  `legacy-soleus-contraction`, `aidp-force-task-s1` is `legacy-force-task-demyelinated`, and
  `projectfr-h-reflex-m-wave-ia-calibrated` is `h-reflex-m-wave`. The other 28 have calibrated parameters. The table
  of the names is in the scenario guide, in English and in Portuguese. No parameter, result, reference, code or
  default changes; the entries of the releases below keep the names they were written with.
  - **Scripts that name a scenario have to change the name.** Asking for an old one says the new one: the API
    answers 410, with `reason` (`renamed` or `withdrawn`), `use` and `lastRelease`; the command line and pyremoto say
    it for a file that is not there; and so does the page, for a link to one. No old name was given to another
    scenario: `ankle-clonus` is `legacy-clonus`, and its calibrated clone is `clonus`.
  - A run made under an old name is still of its scenario: the list and the results show its code and lead to it.
    `GET /api/runs/{id}` has the name of now in `scenarioId`, and `run.scenarioId` keeps the one it ran under.
  - Each scenario file says where it came from in the field `origin`: the source, the number in the original
    database, the name and the title it had, and the scenario a calibrated one is written from. The card shows it,
    and the search finds a scenario by the old name. The simulation does not read the field, and a run does not
    keep it.
  - Twelve titles that said the origin say the task: A8, A9, B2 to B4, C1, C4 to C8 and D4. A copy made under the old
    title is still recognized as a copy.
  - B15, B16 and B17 are not under *Legacy* any more: they have the parameters of B11 and B12, which are calibrated.

- **The command line speaks English** (issue #181): the help, the progress, the warnings and the errors of every command
  of `remoto`, and the report of `remoto converge`, were in Portuguese. A script that looked for one of those texts
  (`aviso:`, `erro:`, `inválido`, `SENSÍVEL AO PASSO`) has to look for the English one (`warning:`, `error:`, `invalid`,
  `SENSITIVE TO THE STEP`); the exit codes, the options, the default folders (`./resultados`, `./varredura`), the names
  of the outputs and every value written are the same. The manifest of a cancelled run says `cancelled` in `error`,
  which was `cancelada`. On the site, the messages of the simulator are in the language of the page, as before, and
  some that were always in Portuguese follow it now: a measure written wrong on the page of a batch, and a value of the
  tables or of the settings that an imported file has wrong.

- **The continuous membrane says where its equations come from** (issue #191; `MODEL-NOTES.md`, section 43). They came
  from two mechanisms of the MyoGen simulator, `napp.mod` and `caL.mod`, whose use the NER Lab authorized (issue #11),
  and some of the values from the parameter set that MyoGen calls NERLab. Only a comment of issue #11 said so. Now the
  code, the editor, the guide and the notes do, and the notes list what ReMoto changed and what is not known: MyoGen
  gives no source for the constants. The entry of release 4.8.0 on the EMG by MyoGen (issue #133) says that nothing of
  MyoGen is in the repository: what holds is that no file of it is. No equation, result, reference or default changes.

- **The CI keeps all the libraries of Maven between runs, and has a second address for them** (issue #206). It kept 15
  MB of 74 and downloaded the rest every time, and one download that Maven Central refused stopped the run. The
  second address is the copy of Maven Central that Google keeps. No result, page or option changes, nor the build on
  one's own computer.

### Removed

- **35 calibrated clones that were never compared with people** (issue #195). The original of each is what to use
  instead: A1 to A11 for A30 to A40; B2, B4 to B7, B9 and B15 to B17 for B18 to B26; D1 to D4 for D5 to D8; E1 to E7
  for E11 to E17, and E10 for E20; F1 to F3 for F4 to F6. The values of the ankle profile they carried change before
  its version 2, and issue #194 makes again the ones that are worth it. E18 and E19 stay, because issue #188 uses
  them. Release 4.9.0 is the last one that has the 35, and section 37 of `MODEL-NOTES.md` keeps their measurements.
  90 public scenarios, 25 of them calibrated. No other scenario, reference or default changes, and the codes of the 35
  are not given to other scenarios.
  - Asking for one by its id says what to use instead and the last release that has it: the API answers 410, with
    `use` and `lastRelease`; `remoto run`, `sweep`, `converge` and `validate` say it for a file that is not there; and
    so do `Scenario.load`, `run_local`, `sweep_local` and `Client` in pyremoto, and the page, for a link to one.
  - A clone that someone saved, copied or imported has its own configuration and keeps running.

### Fixed

- `remoto converge` wrote its numbers with a comma on a system in Portuguese (`1,900 ms`), and the files, the options and
  the other commands have the point: the point is the decimal mark of the command line on any system (issue #181).

### Security

- **Spring Boot 4.1.4, from 4.1.2** (issue #203). Two libraries of 4.9.0 have a critical advisory, and ReMoto uses
  neither of the affected parts: CVE-2026-59414 is about the matchers of `EndpointRequest` and `PathRequest` of Spring
  Boot, and CVE-2026-118028 about the `RewriteValve` of Tomcat. With the new version, no library of ReMoto has a known
  advisory (2026-12-23, osv.dev). A job looks them up every week from now on. No result, page or option changes.

## 4.9.0 (2026-12-23, 10:52 AM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1`.

### Added

- **Release 4.8.0 has the programs ready to run** (issue #192): the simulator, the same file that runs on
  the public server, the command line, the licences of the libraries inside them, and the SHA-256 of
  each file. The text of the release and the README say how to run them with Java 25, without building.
- **pyremoto: `parallel_cascade(..., center=True)`** takes the mean of the torque out before the high-pass of
  0.033 Hz, whose start added to the stiffness and to the reflex gain an amount proportional to that mean. The
  default keeps the numbers of before. Section 25.6 of the model notes measures the people of van 't Veld et
  al. (2021a) and ReMoto again: the stiffness stays below people and the gain of E8 above, E18 passes to below them,
  and four rows of the validity matrix change their numbers.
- **The scale of the moment arm at the ankle, as an option** (issue #176, engine suffix `mas1`). The new
  setting `momentArmScale`, per muscle, and the field *Scale of the moment arm* of the *Muscles and Tendons*
  screen: the arm of the muscle times a factor, and the change of its length from 0° times the same factor.
  With 1.25 the triceps surae has the mean arm of Klein et al. (1996). No scenario uses it: in A41 the
  torque at 0° goes from 99 to 124 N·m (Hill) and from 113 to 141 (SOCDS), above the target of the clone, and
  in E18, at the same torque, the reflex gain rises into the range of people and the stiffness does not (section 23.12 of the model notes). No reference changed.
- **Public scenario A42, `recruitment-triceps-coherence-noise-30-calibrated`** (issue #179): the
  triceps surae of A28 at 30% MVC with a noise of each motoneuron of its own (125 inputs/s, `GMAX`
  9000) and a slow input of 7% of the rate, three quarters of it common to the three muscles. In
  seeds 1 to 3 the ISI CV (0.110 to 0.127), the coherence from 1 to 5 Hz within and between the
  muscles and the torque SD (0.82 to 0.96% MVC) are all inside the range of the people of Hug et al.
  (2021), where the units of A28 are more regular than every person. The noise, the depth and the
  shared fraction were chosen for these measures by a rule written before the last runs: a
  calibration, not a validation (section 41 of `MODEL-NOTES.md`). The same command does not
  reproduce the people at 10 and 50%. A28 and every other scenario, reference and default stay as
  they are.
- **The forces of the triceps surae of A41 against two measurements in people** (issue #176, section
  23.11 of `MODEL-NOTES.md`). The forces of the soleus (Maganaris et al., 2001) and of the lateral
  gastrocnemius (Morse et al., 2005), over the areas of the model, are 41 and 42 N/cm², near the 38
  chosen by the torque. The torque is below theirs, 71 N·m against 107 in the soleus alone at 0° and 96
  against an estimated 120 to 154 at 20° of dorsiflexion: the moment arm of the model is shorter,
  41 to 44 mm at 0° against 52.8 ± 5.1 in Klein et al. (1996), whose arms give the triceps surae 88 to
  90% of the torque. The arms of the model are fits to the leg model of Arnold et al. (2010), which
  compares them with measurements at the knee only. Two rows more in the validity matrix; no scenario, reference or default changes.
- **Why a weaker noise of each motoneuron of its own does not give the irregularity, the coherence
  and the force of people together in every seed** (issue #178): section 40 of `MODEL-NOTES.md`
  measures the excitatory noise of 125 inputs/s with `GMAX` 3000 to 9000 at the level, with the
  commands of the clones A28 and A29 and deeper slow inputs. In the triceps surae at 30% MVC, `GMAX`
  9000 with a slow input of 7% puts the ten measures inside the range of people in one seed of
  three; in the other two the coherence between the GM and the GL is below the lowest person (0.128
  and 0.124, against 0.138), and with a deeper input the torque SD of one seed is above the most
  variable person. In the TA at 20% the coherence of the lowest person comes with a force CV above
  every person. Two new rows of the validity matrix. No default, no public scenario and no clone
  changes.
- **Public scenario A41, `recruitment-triceps-maximal-torque-calibrated`** (issue #176): the maximal
  contraction of the triceps surae of A21 with the calibrated profile of the ankle and the torque of
  people. The specific tension is 38 N/cm² in place of the 61 of Arnold et al. (2010), and the twitch
  tensions take the cosine of the pennation, which the SOCDS muscle does not have. At 0° it gives 112.9
  to 113.2 N·m, and 99.1 to 99.2 N·m with the Hill muscle (seeds 1 to 3), against 219 and 173 in A21 and an
  estimated 89 to 114 N·m of the triceps surae in people. The tension was chosen for that torque: a
  calibration, not a validation, and a provisional choice (section 23.10 of `MODEL-NOTES.md`). No other
  scenario, reference or default changes, the profile included.
- **Why the noise of each motoneuron of its own does not give the irregularity of people with their
  coherence** (issue #174). Section 39 of `MODEL-NOTES.md`, on the commands of A28 and A29 at their
  levels, with the excitatory noise of the engine (one Poisson train per motoneuron) and with an
  excitatory and an inhibitory one together.
  - An excitatory noise of 125 inputs/s per motoneuron, with a synapse twice that of the tables (`GMAX`
    12000) and the rate of the tract lowered to keep the level, gives the irregularity of people: ISI
    CV 0.13 to 0.14 in the triceps surae at 30% MVC and CoV 0.19 in the TA at 20% (seeds 1 to 3),
    with slower units (10.8 to 10.9 and 15.6 spikes/s).
  - With the command of the clones, the coherence then falls to chance (0.10 to 0.12 within a muscle,
    0.06 to 0.07 in the TA), while the force keeps the slow input. The rate of each unit follows the
    slow input as much as without the noise; a few trains no longer show it.
  - A slow input three times as deep does not bring the coherence from 1 to 5 Hz to the people's
    first quartile, and the force comes near that of the most variable person (triceps surae) or
    passes it (TA).
  - No default, no public scenario and no clone changes.
- **Nine public clones of theme B with the calibrated profile of the ankle, not yet compared** (issue
  #170, B18 to B26). B2, B4 to B7, B9 and B15 to B17 have a clone each, whose diff names the profile
  of 4.8.0. Their task is a stimulus, brought to the same response where the profile changes it: with
  the profile the H reflex of the soleus comes from 5 mA, before the M wave (11 mA), and the M wave
  doubles. The test pulses of B6 and B7 go from 13 to 5.85 and 5.8 mA, for the same fraction of the
  maximal M wave on the rising limb, and their conditioning pulses from 19 and 15 to 6.65 and 5.25 mA,
  for the same number of Ia afferents of the tibialis anterior; B9 goes from 14 to 9 mA, where its own
  rule puts it. The supramaximal pulses of B2, B15 and B16 stay, and so do B4 and B5, which have no
  command, and B17, whose curve is the same value by value. The inhibition of B7 keeps its course 1 ms
  earlier, so the reflex at its interval of 0 ms is abolished, and the twitch of B15 and B16 falls to
  0.79 with the tensions of the profile (section 37.5 of `MODEL-NOTES.md`). Their diffs say
  `"compared": false`, and the tab of scenarios marks them *updated, not compared*. No other scenario
  or reference changes; the nine have references of their own. 106 public scenarios.
- **Ten public clones of theme E with the calibrated profile of the ankle, not yet compared** (issue
  #170, E11 to E20). Each of E1 to E10 has a clone whose diff names the profile. Where a command holds
  the task it is found again for the same task: E2 at 103.8336 spikes/s for the same torque, E3 at
  116.6625 spikes/s for the same angle of the ankle, with E4 to E6 on the command of E3 so that the four
  still differ only in their afferents, and E8 at 69.0283 spikes/s, in place of 53, for the same torque.
  The intervals of E2 to E6 become constant rates in the same process, because the interval is an
  integer number of ms. E1 and E7, the spindle alone, have nothing to find again. E9 keeps its Ia gain
  double that of E10, now over the profile, 660 nS, and E10 takes the 330 nS of the profile: with the
  depression of the Ia synapses of the profile, the push gives two volleys of the soleus and no clonus
  in the clone of E9, and none in that of E10 (section 37.6 of `MODEL-NOTES.md`). Their diffs say
  `"compared": false`. No other scenario or reference changes; the ten have references of their own.
  116 public scenarios.
- **Four public clones of theme D with the calibrated profile of the ankle, not yet compared** (issue
  #170, D5 to D8). Each of D1 to D4 has a clone whose diff names the profile. The command of D1 and of
  D4 is found again for the same force of the soleus, 89.2419 spikes/s for D1 and 186.9331 for D4, as
  constant rates in the same process, because the interval is an integer number of ms: for the same
  force more motoneurons fire, each slower, and the Renshaw cells fire as before. Without the Renshaw
  cells the force of the clone of D4 is still higher and less smooth, but its ripple grows by 3%,
  against 22% in D4. The pulses of D2 stay supramaximal; its last pulse, cut to one step at the end
  of the train, no longer reaches the threshold by charge. D3, the Renshaw cells alone, has nothing of
  the profile (section 37.7 of `MODEL-NOTES.md`). Their diffs say `"compared": false`. No other
  scenario or reference changes; the four have references of their own.
- **Three public clones of theme F with the calibrated profile of the ankle, not yet compared** (issue
  #170, F4 to F6). Each of F1 to F3 has a clone whose diff names the profile. The command of F1 is found
  again for the same time to fall, 72.6705 spikes/s in place of 50, and its clone lasts 3 s in place
  of 12: with any command found again, the soleus of the Hill model has no finite value after about 3 s,
  once the body has fallen. The command of F3 is found again for the same mean force of the soleus,
  84.9683 spikes/s in place of 83.33. F2, the impedance of the ankle with the muscles passive, has
  nothing of the profile (section 37.8 of `MODEL-NOTES.md`). Their diffs say `"compared": false`. No
  other scenario or reference changes; the three have references of their own.
- **The validity matrix as a page of the site** (issue #175). What ReMoto reproduces and what it
  does not was only in `MODEL-NOTES.md`, as a table of seven columns at the top of a file of nine
  thousand lines. The guide now has the page *Validity matrix* (`guide/validity/`, in English and in
  Portuguese): one block per row, a filter by status and by text that is kept in the address, and
  the record of each row linked to its section of `MODEL-NOTES.md`, its issue or its file. The home,
  the guide of the scenarios and the first chapter of the manual point to it. The page is not
  written by hand: `scripts/validity-page.mjs` builds it from that section at each release, with the
  links going to the tag, so the matrix is still written in one place. Its rows stay in English in
  both languages; the opening, the names of the columns and of the statuses are translated
  (`scripts/validity-page-pt.json`). `ValidityMatrixTest` and the step of the CI that runs the
  script with `--check` fail at the commit that leaves a row out of the shape the page is built
  from: seven columns, a status that names one of the five, a record that names a section that
  exists, an issue, a test or a file.
  - **Each row is a result of the search of the site.** A row has an address of its own in the page
    (`#row-` and its measure, the same in both languages) and an entry of its own in the unified
    search, linked to it: the row opens just under the top bar, marked. As the text of one section
    the index, which keeps 6000 characters per entry, held the first seven rows of 125. The index
    of each language grows by about 105 KB. `scripts/validity-rows.mjs` says how a row is written,
    for the script of the page and for that of the index, and the page is read back with it before
    it is written.

### Changed

- **The example of the home screen and task 3 of the teaching guide are now a calibrated scenario**
  (issues #180 and #185): B12, `projectfr-h-reflex-m-wave-ia-calibrated`, in place of B1. In B1 the H
  reflex needs more current than the M wave, the opposite of most people with a pulse of 1 ms; in B12
  the H reflex appears at about 5 mA and the M wave at 11 mA. At the 12 mA of the example the soleus
  shows an M wave of 3.1 mV and an H reflex of 7.6 mV (peak to peak, `emg-SOL`, seed 1), where B1 shows
  1.6 and 0.6 mV. The drawing of the home screen, the quick guide, the teaching guide and the manual follow
  the new scenario, and the curve of task 3 starts at 4 mA. A server that sets
  `REMOTO_EXAMPLE_SCENARIO_ID` keeps its own example. A test refuses a legacy scenario as the default
  example. B1 stays among the public scenarios, and no engine, scenario or reference changes.
- **Every scenario opens with what it shows and what to look at** (issue #177, step 1). The text of
  each public scenario, in the guide and in the list of the simulator, in English and in Portuguese,
  now opens with two sentences of at most 50 words together, for a reader who does not follow the
  issues. The parameters, the measurements, the comparisons and the sources come after them. The
  calibrated clones say the task they simulate, where they opened with the scenario they were copied
  from. A test refuses an entry without this opening. No engine, scenario or reference changes.
- **Shorter technical documentation, and counts that no longer held** (issue #177, step 2). No engine,
  scenario or reference changes.
  - `docs/current-version.md` no longer repeats the scenario guide: its section of the public
    scenarios keeps where the files come from, what writes them and what was changed on the way. The
    record of the modernization moves to `docs/modernization.md`. The feature list of the README is
    shorter, and its roadmap, all done but one item, gives way to a link to that record.
  - `MODEL-NOTES.md` spoke of 81 and 95 public scenarios where there are 106. Each count was made
    again: 22 scenarios, not 2, now have the depression of the Ia synapses on every row, those with
    the calibrated profile of the ankle among them. That the older configurations never have it on the
    S units of the soleus holds only for the Ia afferents of the soleus itself: in 14 of the 15, those
    of the gastrocnemii have it.
  - The guide of the scenarios said 81 in its opening, and sent the reader of A28 to section 36 of
    `MODEL-NOTES.md`, which is section 38.
  - The site, the user manual, the README, `CONTRIBUTING.md`, the template of pull requests and the
    comments of the code no longer give the number of public scenarios, which grows.
- **The model notes are one file per theme** (issue #177, step 3). The 40 sections of `MODEL-NOTES.md`,
  9828 lines, are now nine files in `docs/model-notes/`, each opening with what was found and what it
  changes for who uses the model. No text of a section and no number changed. `MODEL-NOTES.md` keeps
  the validity matrix and has an index from each number to its file, so "section 15.2 of
  `MODEL-NOTES.md`" in the code, in a scenario or in an older release still leads there, and so does a
  link to the old address of a section. A test checks that every section the repository cites exists.
  The page of the validity matrix links the new files from the next release on. No engine, scenario or
  reference changes.
- **The CI runs what a push can affect, on more machines at once.** No test was removed. A change of
  text only no longer runs the engine on two systems, nor the tests of `pyremoto`
  (`scripts/ci-scope.sh` has the rules, and compares with the last green run, so that a cancelled one
  leaves nothing untested). The tests of `remoto-core`, 15 min on one machine, are split in three
  jobs, and the two classes that sweep the screens of the editor have one of their own
  (`scripts/ci-tests.sh`). On Windows a push runs the engine only; the interface and the command line
  run there on release tags, once a week and on demand. A release tag runs everything, as before.

### Fixed

- **Four links of the site led to the server of the original ReMoto, which no longer answers** (issue
  #184). The Muscle Spindle Simulator keeps the credit to its authors and now links to the page of the
  spindle models; the quick guide links to the manual of this version in place of the PDF of the old one,
  which it said was online. The new links use the permanent address of the project,
  <https://remoto-simulator.github.io/remoto/>, and the README says when to use it. A test refuses a page
  that links to the old server. A link to a section now keeps it when the site changes the page to the
  language of the browser; it opened the top of the page.
- **A wrong name of a model is refused, instead of running another model.** `cdMuscleModel` `"Hill"`,
  for `"hill"`, passed the validation and ran the second-order twitch; an unknown membrane of the
  motoneuron ran the pulse model, and an unknown shape of a signal left the signal out. The
  validation now checks the name in every setting that takes one (the models of the joint, muscle,
  spindle, tendon organ, motoneuron and EMG, the shapes of the signals, and the rules set by nerve,
  muscle or pool) and in six columns of the tables (`CD_SIGNAL`, `MOD_TYPE`, `DISTRIBUTION` and
  `DYNAMIC_TYPE`), and answers with the accepted names. It holds in the site, the API, the import,
  `remoto run`, `sweep` and `validate`, and the engine refuses the settings too. No public scenario
  had a wrong name, and no result changes (issue #183).
- **The page of scenarios no longer promises a clone for every legacy scenario.** It also said that
  themes D and F have no calibrated scenario, and they do. Only C and H have none (issue #194).
- **B19 and B20 have a descending command.** The guide, the list of the simulator and section 37.5 of
  `MODEL-NOTES.md` said that these two calibrated clones have none and that their motoneurons fire by
  the spindles alone. They keep the command of B4 and B5, 400 axons with a mean interval of 12 ms:
  without it the soleus does not fire in B19, and fires a third of its spikes in B20 (700 ms). The
  files of the scenarios, their descriptions included, did not change.
- **A place of the site reached by its link, on a phone.** At 640 px and under, the search has a
  line of its own in the top bar, which is then 138 px tall, and the pages left 74 px for it: a
  section opened by its link, or by a result of the search, stopped with its first lines behind the
  bar. The pages now leave room for the whole bar at that width.

### Known limits

What this release does not do well, for whoever compares its results with people. The corrections are
planned in the epic (issue #187).

- **Persistent inward current:** with it on, the pool still shows no ΔF, because the calcium threshold of
  the tables is far below the firing threshold (issue #186). The public scenarios with the pulse
  membrane have it off.
- **Golgi tendon organ:** its filter takes the step in ms where the source writes it in seconds, as in the
  original program. The steady rate is right, but the adaptation after a change of force takes
  milliseconds in place of seconds. It counts in the scenarios with Ib synapses.
- **Muscle spindle:** the chain fiber has no gain, as in the original program, so it adds nothing to the Ia
  and II afferents (section 6.1 of the model notes).
- **Clones marked *updated, not compared*:** 37 calibrated clones use the profile of the ankle and were
  never compared with people. The next release should withdraw most of them (issue #195).

## 4.8.0 (2026-12-22, 9:55 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25527217](https://doi.org/10.5281/zenodo.25527217).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`.

### Results changed

- **The weight of the tract by size has the same bits on every machine** (engine `tsw2`, issue
  #171). The setting `tractSizeWeight` (issue #159, below) computed its weights with `Math.pow`,
  whose last bit on x86-64 differs from that of `StrictMath.pow` in about one weight in ten, so the
  five public scenarios with it (A19 to A22 and A24) gave other results on macOS arm64 than on Linux
  and Windows. The weight now goes through `StrictMath.pow`, as every other transcendental function
  of the core since `strict1`, and the references of the five were made again; no other scenario
  changed. Those five came in after 4.7.0, so no released result moves. `StrictMathOnlyTest` fails
  on any call of `Math.pow`, `Math.exp`, `Math.log` and their kin in the core. Measured again by the
  commands of their campaigns, the numbers the notes and the descriptions give for A19 to A22 and
  A24 hold, but for three in their last figure: 24.46 instead of 24.47 N·m in the force–length table
  of A19, 26.796 instead of 26.797 N·m for its mean torque in the table of the two membranes, and
  219.1 to 219.7 instead of 219.8 N·m in A21 (section 1 of MODEL-NOTES.md).
- **Each synaptic noise reaches the neuron it was made for** (engine `nsw1`, issue #168). The engine
  makes one noise generator of each type that is on for each motoneuron (`excitatory_MN`,
  `inhibitory_MN`) and for each Renshaw cell (its spontaneous firing, `excitatory_RC`,
  `inhibitory_RC`), but it wired a motoneuron to the generator at its own place in its nucleus,
  counted among the generators of every nucleus, and a Renshaw cell to every generator with its
  index. With more than one nucleus, the motoneurons of the MG and of the LG took generators of the
  soleus, which still reached their own motoneurons of the soleus (in the first 260 places one
  generator reached a unit of each of the three muscles), and the 860 generators made for the MG and
  the LG reached no one. The Renshaw cells of each side had their own spontaneous firing and that of
  the cell with their index on the other side. With both noises of the motoneurons on, each
  motoneuron took one generator only, made for another. Each generator now reaches the neuron of its
  own nucleus with its index, as the Fortran of the model connects noise unit i to unit i of its own
  pool. No draw moves, and with one nucleus and one noise nothing changes. `NoiseWiringTest` fails
  on the engine before and passes now. Four public scenarios change, and their references at 40 ms
  and at full duration were regenerated; `remoto-41` and `-42`, with the noise on the soleus alone,
  and the other 78 do not, and no row of the validity matrix uses the four. Seeds 1 to 3, step
  0.05 ms, the engine of `187ff33e` against `nsw1`, on Windows with 12 processors:
  - **`remoto-39-isometrictaskam`** (the triceps surae with the excitatory noise; 1 to 8 s). The
    soleus is the same in every seed, to the last spike. The pairs of units of two muscles that
    shared a generator fired within ±1 ms of each other 3.6 to 6.3 times as often as by chance (109
    to 110 active pairs of SOL and MG, 67 to 73 of MG and LG, 17 to 23 of SOL and LG), and now 0.8 to
    1.7 times, as pairs of neighbouring units do (0.8 to 2.2 before, 0.9 to 1.7 now). In a seed, the
    active units of the MG and of the LG move by at most 4, their mean rates by at most 0.43
    spikes/s, and the mean torque by at most 0.04 N·m. The coherence between the cumulative spike
    trains of two muscles moves by −0.15 to +0.09 in the bands from 1 to 200 Hz, with 7 windows of
    1 s, where one estimate exceeds 0.39 by chance with probability 0.05. A hypothesis, not tested:
    a generator joined one pair of units, while the descending command joins them all.
  - **`remoto-34-identification-sol-mg`** (the same with the 20 Hz command; 2 to 15 s). The soleus
    is again the same in every seed; its 900 units fire at 18.6 spikes/s. The pairs that shared a
    generator fired together 3.1 times as often as by chance between SOL and MG (142 to 148 active
    pairs), 1.4 to 1.5 times between SOL and LG and 1.0 to 1.1 times between MG and LG, and now 1.8
    to 1.9, 1.3 and 0.9 times, as the neighbouring pairs do (1.8, 1.3 to 1.4 and 0.8 to 0.9, before
    and after). The amplitude of the torque at 20 Hz stays at 0.32 N·m and the coherence between
    two muscles at 20 Hz at 0.995 to 0.999; in the bands from 1 to 200 Hz it moves by −0.08 to +0.07
    in a seed (13 windows: 0.22 by chance). The active units of the MG and of the LG move by at most
    2, their mean rates by at most 0.24 spikes/s, and the mean torque by at most 0.03 N·m.
    `remoto-36` is its first 1.5 s.
  - **`modelo-completo`** (the Renshaw cells of both sides, with a spontaneous firing of 7 Hz each).
    From 0.2 to 1 s the Renshaw cells fired at 157 to 159 spikes/s, and now at 80 to 83. With less
    recurrent inhibition, after the pulse at 1 s, 94 to 241 units of the soleus fire against 54 to
    62, and its mean force from 1 to 2 s goes from 68 to 71 N to 74 to 102 N.
- **A spike through a short delay no longer waits for one fired before it through a long delay**
  (engine `sqo2`, issue #172). The synapses of one compartment of a neuron share one queue of the
  spikes received, which the original takes out in the order they were fired, looking only at the
  first: where the delays of a group differ, a spike through the short delay waited for one fired
  before it through the long one, and started with it. A group with more than one delay now keeps one
  queue per delay, each in the order of firing, and starts the head that arrives first; a group with
  one delay keeps the queue of the original, spike for spike (`SynapseQueuePerDelayTest`). A single
  queue by arrival, tried first, also reordered the sums of groups with one delay, because
  interneurons fire at instants interpolated within the step, and changed five public scenarios at
  40 ms. projectFR has the same queue, but every delay there is 0.3 ms, so it never acts. Of the
  public scenarios only `modelo-completo` and `projectfr-postural-control` have groups with two
  delays, where the group II interneurons (5 ms, 4.3 in the TA) meet the Ia afferents, the noise and
  the tracts (0.3 ms) on the dendrites of the motoneurons. Their references at 40 ms and at full
  duration were regenerated; the other 82 do not change. Neither is compared with people, and no
  row of the validity matrix uses them. Seeds 1 to 3, step 0.05 ms (section 21.5 of
  `MODEL-NOTES.md`):
  - **`projectfr-postural-control`** (3 of its 12 s): the triceps surae fires less in every seed
    (the soleus 1 to 2%, the MG 5.5 to 13%, the LG 11 to 19%), the force of the soleus falls 1.5 to
    2.8%, of the MG 6 to 11% and of the LG 11 to 15%, and the body passes −5° 17 to 36 ms later, at
    about 1.7 s. The defect made spikes that waited for an interneuron start together with it.
  - **`modelo-completo`** (its 2 s, on `nsw1`): the changes go both ways with the seed, within the
    spread of the seeds. The soleus fires −5 to +6% (2285 to 2442 spikes before), its mean force
    moves −2.7 to +4.7%, and the body passes −5° from 40 ms earlier to 20 ms later (1716 to 1798 ms
    before). The units of the soleus that fire 20 to 60 ms after the pulse at 1 s go from 42, 191
    and 45 to 129, 215 and 0; the M waves are the same.
  - **The choice of the authors:** a correction in the engine, not an option. The setting
    `synapseQueueOrder` (`sqo1`), with which it was measured, was never released and is gone.

### Added

- **The descending command that gives the coherence of people, in two calibrated clones** (issue #167,
  the fourth layer of issue #152). On the pools of the third layer (A22 in the triceps surae, A11 with
  the keys of A19 in the TA), each structure of the command the engine already has was measured alone
  and together against the coherence between the units of people (section 38 of `MODEL-NOTES.md`): the
  slow input is the only one that brings the coherence from 1 to 5 Hz to that of people, and the force
  moves with it; β sets that from 15 to 30 Hz; the gamma order and a tract of fewer, larger synapses
  make the units as irregular as the people's but, with the slow input, halve the coherence; one tract
  per muscle alone changes nothing.
  - **`recruitment-triceps-coherence-30-calibrated` (A28):** A22 at 30% with one tract per muscle and a
    slow input from 1 to 5 Hz of 3% of the rate, half of it common to the three muscles. In seeds 1 to
    3 the coherence within each muscle (0.35 to 0.56) and between two (0.12 to 0.21) is that of the
    people of Hug et al. (2021); the torque SD, 0.45 to 0.56% MVC, is above their third quartile.
    The same command at 10 and 50% keeps the coherence and puts the torque SD above every person at
    10%.
  - **`recruitment-ta-coherence-20-calibrated` (A29):** A11 with the keys of A19 at 20% and its tract at
    197.506 spikes/s times 1 + 0.02·s(t) + 0.05·β(t), s from 1 to 5 Hz and β from 15 to 30 Hz. In
    seeds 1 to 3 the coherence between groups of units from 1 to 5 Hz (0.55 to 0.57) and from 15 to 30
    Hz (0.32 to 0.35) is inside the quartiles of the people of Zicher et al. (2025); the force CV,
    2.62 to 3.12%, is above every person. The same command at 15, 25 and 30% keeps both coherences in
    the range of the people.
  - **What none of them gives:** the regularity of the units (ISI CV and CoV below every person), the
    rates (above the people in the soleus and in the TA), and a force that fluctuates as little as
    the people's for their coherence (2.4 to 3.2 times their torque SD from 1 to 5 Hz in the triceps
    surae, a force CV above their third quartile at every level in the TA).
  - **The choice of the authors:** the coherence before the force, a depth of 3% in the triceps surae
    and 2% in the TA.
  - No default changes, and the references of the other public scenarios are the same. 86 public
    scenarios.

- **The calibrated profile of the ankle** (issue #170). The calibration of issue #152 put each value
  into the clone whose row it measured; `scenarios/calibrated/profiles/ankle.profile.json` gathers
  those that hold for a muscle or a nucleus in any task (the MUAP, the conduction velocities drawn,
  the threshold by charge, the Ia afferents and their synapses and depression, the recurrent
  discharge of the soleus and of the tibialis anterior, the weight of the tract by size, the twitch
  tensions of Arnold et al. and the `gKQ` × 6 of the triceps surae), each copied from the diff of its
  clone with its source, but for the values the authors chose with the profile, which its `chosen`
  names. A diff names it with `"profile": "ankle"`, and `scripts/calibrated-scenarios.py` applies it
  before the diff's own changes, so the diff wins where both give a value.
  - **The values together.** Copies of nine clones with the whole profile keep the rows of seven
    (A19, A20, A22, A24, B12, B13 and B14, whose pairs of pulses move at 50 and 100 ms but did not
    reproduce before either), give A21 the rate of the soleus of people (S units at 19 Hz), and take
    from B11 the persistence of the F wave of the soleus (0.99 against 0.86 and 0.83): the Ia
    synapses of B12 leave more somas to the antidromic spike. With their command found again for the
    same fraction of the maximum, the copies of A16 to A18 and A25 to A27 keep the median frequency
    of the soleus and the lateral gastrocnemius, but the medial gastrocnemius goes out at 5% (149 and
    151 Hz, against 122.9 ± 20.9), and A14 and A15 lose the SD of the force (0.122 and 0.233% of the
    maximum, against 0.15 [0.14; 0.17] and 0.37 [0.30; 0.42]). Both are taken by the weight of the
    tract by size, which stays: without it A14 gives 0.163 and the medial gastrocnemius of A16 140 Hz,
    but the tract no longer recruits the pool whole, and the rows of A19 to A22 and A24 were measured
    with it (section 37 of `MODEL-NOTES.md`).
  - **The values chosen with the profile.** By the rule the authors chose (the value that keeps more
    rows prevails, and one fit to a single row is fit again with the whole profile), the recurrent
    discharge of the soleus goes from the 0.023 of B11 to 0.009, which gives back the persistence of
    Fisher (1978), 0.86 from 20 µV; its amplitude stays under people's, as in B11 (175 µV, against
    370 ± 169). The tibialis anterior takes 0.002, which B11 names and leaves out (0.33 against 0.32
    and 0.33). B11 to B14 keep their 0.023, where the diff wins.
  - **Eleven public clones with the profile, not yet compared** (A30 to A40). Each of A1 to A11 has
    a clone, `<id>-calibrated`, whose diff names the profile and whose command is found again for
    the mean torque of the original in seed 1; A12 and A13 have A22 and A20. A1, A2, A8 and A9 go
    from a mean interval of whole milliseconds to a constant rate in the same Poisson process, and
    A10 keeps its self-sustained firing. Their diffs say `"compared": false`, and the tab of
    scenarios marks them *updated, not compared* until a row of the validity matrix measures them.
    No other scenario or reference changes; the eleven have references of their own.

- **A fast component of the depression of the synapses, as an option, and what the model has against
  the depression by a pair of pulses** (issue #163, engine suffix `fdp1`). Each switched on alone in
  `projectfr-h-reflex-m-wave-root-calibrated`, the Ib and group II afferents and the Renshaw cells of
  configuration 24, and the presynaptic inhibition of section 28, do not bring the second reflex of the
  soleus at 200 and 400 ms down to that of people (0.64 and 0.52 of the first; the clone 0.93 and 0.93):
  the afferents move it by at most 0.04, the presynaptic inhibition deepens it only up to 100 ms, and the
  Renshaw cells, as stored, abolish the reflex at rest (section 14.5 of `MODEL-NOTES.md`, seeds 1 to 3).
  - **The new settings `fastDepressionTau` and `fastDepressionVariation`** (in the scenario; no field
    in the editor) give each synapse with `"D"` in `SYNAPTIC_DYNAMICS` a second factor, multiplied with
    the first, that each spike lowers by the fall in percent and that recovers towards 1 with the time
    constant in ms, as the two depressions of Varela et al. (1997).
  - **The choices of the authors:** no value is chosen and no clone uses it. With a fall of 10% and
    τ 1000 ms the soleus is at 0.67 and 0.72 of the first reflex at 200 and 400 ms, within the quartiles
    of people, but the trains at 5 Hz of section 14.2 are depressed 88.1%, against 18.5 to 40.5%;
    with 3% and τ 300 ms the trains stay within (38.6%) and the pairs barely move (0.86 and 0.88).
  - Off by default: no default changes, and the references of the public scenarios are the same.
- **The EMG of a grid of electrodes from a run, and the accuracy of the decomposition against the
  true discharges** (issue #165). pyremoto 0.13.0 has `grid_emg` and `GridEMG`: the monopolar EMG of a
  grid of 13 × 5 electrodes, 4 mm apart, over a muscle of a finished run, made from the discharges of its
  units and their places in the section of the muscle. Each fibre carries the intracellular action
  potential of Rosenfalck (1969) from its end plate to the tendons, through the planar volume conductor
  of Farina and Merletti (2001), muscle, subcutaneous tissue and skin, with the values of Farina et al.
  (2008); the units have fibres in proportion to their twitch. `python/examples/grid_emg_decomposition.py`
  decomposes that EMG with `decompose` and scores it: on A19 at 10, 30 and 50% MVC (seed 1, 10 s), one
  grid keeps 12 to 18 units, 7 to 9 of them true with white noise 20 dB below the EMG and 13 to 16 with
  30 dB, with a median RoA of 0.97 to 1.00 and a median precision of 1.00; they are the units with the
  largest MUAPs, within 5.5 mm of the skin. On the four grids of the people of section 33 the same
  decomposition keeps 94 to 117 units, and the authors edited 18 to 22 per grid (section 36 of
  `MODEL-NOTES.md`). The surface EMG of the engine does not change, and no scenario uses it.
- **High-density EMG of a run, by MyoGen** (issue #133). `python/examples/myogen_hdemg.py` gives the
  discharges of a run of A11 and the twitch of each unit to MyoGen 0.13.0, which simulates the surface EMG
  of a grid of 64 electrodes over a cylinder of the area and the fibre length of the tibialis anterior,
  and decomposes that EMG with `decompose`. In seeds 1 to 3, of the 138 to 146 units that discharge on
  the plateau of 30% MVC, 13 to 15 are kept and 11 to 13 of them are true units, with a median RoA of 0.98
  to 1.00; the units found lie within 12.4 mm of the middle of the grid, and their thresholds, 0.28 to
  0.43 of the level, stay below the people's 0.51. MyoGen is AGPL-3.0-or-later: it is not a dependency of
  pyremoto and nothing of it is in the repository; the example imports it when installed apart (section
  34 of `MODEL-NOTES.md`, with the interface, the geometry and the limits). No change to the model.
- **The share of the first-order curve of the MUAP, as an option** (issue #158, engine suffix `mfo1`).
  The engine gives the first-order Hermite–Rodriguez curve to half of the units of a muscle (the
  parity of the index in the original, a draw with the MUAP of the Fortran), and no text read gives
  a source for the half: the thesis took the first order for the biphasic MUAPs and the second for
  the triphasic, with no share. In the surface MUAPs of people the first order fits better 85 to 89%
  of them (de Freitas and Kohn, 2024, bipolar) and 81 to 100% in the grids of Hug et al. (2021) and
  Caillet et al. (2023), at 4 to 20 mm along and across the fibres, in the four muscles of the ankle
  (section 21.3 of `MODEL-NOTES.md`).
  - **The new setting `muapFirstOrderFraction`**, per muscle, and the field *Share of the
    first-order curve* of the *Muscles and EMG* screen of the editor, give that curve to a fraction
    of the units from 0 to 1: with the MUAP of the original, floor(N · fraction) units spread evenly
    along the pool; with that of the Fortran, each unit draws it from the same draw as before, so
    its amplitude and duration do not change. It changes the EMG and no spike or force.
  - **The choices of the authors:** the half stays the default, as a choice of the model with no
    source; the share of people is the option, off by default. With the first order in every unit
    the MDF of the EMG falls 23 to 39 Hz, so the `DUR_EMG` of a clone that uses it, and the factor
    1.4 of the TA, are chosen with it in the batch of issue #152.
  - Off by default: no default changes, and the references of the public scenarios are the same.
- **The delays of the synapses of a tract drawn one by one, as an option** (issue #166, engine
  suffix `tsd1`). In the original every synapse of a descending tract on the motoneurons has the
  delay of its type (0.3 ms in the scenarios), so a spike of an axon reaches every motoneuron it
  contacts at the same instant, and its conductance lasts 0.4 ms. That is where the narrow peak of
  the synchrony of section 21.2 comes from: in A12 at 5% MVC 77% of the synchrony within ±4.9 ms
  lies within ±1 ms (people: 8 to 53%), and the coherency of the pairs from 100 to 200 Hz is 0.016
  (people: within 0.01 of 0). The afferents, the interneurons and the Renshaw cells, the third
  candidate of the issue, are off in A12 (section 21.4 of `MODEL-NOTES.md`).
  - **The new setting `tractSynapticDelay`**, per tract (`"DT:CM_ext": 10`), and the field
    *Spread of the delays* of the *Descending Commands* screen of the editor, add to each synapse of
    the tract on the motoneurons a delay drawn once for it, uniform from 0 to the spread (0 to 20
    ms), from a generator of its own, so the connections and every other draw stay those of the run
    without the key. Those groups take the spikes in the order of their arrival.
  - **What it does**, in A12 at 5% MVC (seeds 1 and 2): with a spread of 5 ms, 38 to 43% of the
    synchrony lies within ±1 ms and the coherency from 100 to 200 Hz is 0.001 to 0.002; with 10 ms,
    27 to 31% and 0.000, also at 20% and in the TA. The units, their rates and the torque stay within
    2%. The MDF of the soleus rises 6 to 18 Hz with 5 ms and 15 to 29 with 10 ms, to 22 Hz above the
    people, as section 21.2 had found from the rebuilt EMG; that of the MG 9 to 18 Hz. A slower
    synaptic conductance (τ 5 ms, already a parameter of `MARKOV_TYPE`) widens the peak as much, but
    the same command then recruits a quarter fewer units. No measurement gives the spread: it is
    chosen against the trains of people.
  - **A defect found on the way**: the synapses of one compartment took the spikes in the order
    they were fired, not in that of their arrival, which is wrong where their delays differ; of the
    public scenarios, only `modelo-completo` and `projectfr-postural-control` have such groups (the
    group II interneurons at 4.3 to 5 ms on the dendrite of the motoneurons). It is fixed in engine
    `sqo2` (issue #172, under *Results changed*).
  - **Left to the authors** (section 3 of the CONSTITUTION): the option is off by default and no
    clone uses it; whether one does, and with which spread, is their choice. The public scenarios and
    their references do not change.
- **The short-term synchrony between the units of a pool, against people** (issue #155). Per pair
  of units of the triceps surae, the synchrony of ReMoto (A12 with a constant command, 5 to 20%
  MVC) lies within ±1 ms, where that of people (the raw files of Hug et al., 2021, 10 to 50% MVC)
  spreads over ±5 ms. From 100 to 200 Hz the coherency between the trains of people is near 0, and
  that of ReMoto 0.012 to 0.016. In the soleus there is 1.7 to 3.4 times as much synchrony as in people at
  10% MVC; in the gastrocnemii, as much or less. In the rebuilt EMG, the coherency of people in the
  cross terms raises the MDF of the soleus 22 to 27 Hz, to 17 to 27 Hz above the people, and that of
  the MG 7 to 9 Hz (section 21.2 of `MODEL-NOTES.md`). The agreement of the soleus with the MUAP keys
  of the `aidp-*` scenarios thus rests on that synchrony. Why it is so narrow is issue #166. A new
  row in the validity matrix; no change to the model.
- **The decomposition of high-density EMG** (issue #116). pyremoto 0.12.0 has `decompose`, the
  convolutive blind source separation of Negro et al. (2016) with the settings of MUedit, written from
  the description of the method with NumPy and SciPy under the MIT license (the code of MUedit is
  GPL-3.0), so that the EMG of grids of electrodes of people and, later, that of the model go through
  the same processing; `agreement` and `rate_of_agreement`, the rate of agreement of two decompositions;
  and `datasets.load_avrillon2024_grids`, the raw EMG of each grid of Avrillon et al. (2024) with its
  edited and automatic discharges. `python/examples/hdemg_decomposition.py` decomposes their 32 grids
  again: 585 of the 633 edited units are found (RoA of 0.3 or more), 532 with a RoA of 0.9 or more, with
  a median RoA of 0.991 (section 33 of `MODEL-NOTES.md`, with its limits: one subject, and a reference
  that is itself a decomposition). The EMG of a grid simulated by the model, to measure the accuracy
  against true discharges, is issue #165. No change to the model.
- **The estimates of the number of motor units, and a threshold that changes from one stimulus to the
  next** (issue #127, engine suffix `flt1`). In the original the same stimulus always fires the same axons.
  The new key `thresholdFluctuation` of the setting `nerveStimulus`, and the field *Threshold fluctuation*
  of the editor, give the threshold of each axon of a nerve a coefficient of variation from one pulse to the
  next, 0.0165 in single human motor axons (Hales, Lin and Bostock, 2004), so that the units alternate near
  it. Off by default: no default changes, and the references of the public scenarios are the same. pyremoto
  0.10.0 runs the CMAP scan (`cmap_scan`) and has the incremental method (`incremental_mune`), the staircase
  of Chen et al. (`staircase_mune`) and the MUNIX (`munix`); `python/examples/motor_unit_number.py` sets each
  of them against the number of units of the model, with known losses and reinnervation, and section 31 of
  `MODEL-NOTES.md` has the results.
- **The steps of each pulse of a train, as an option** (issue #156, engine suffix `pls1`). In the
  original a pulse of 1 ms lasts 21 steps of 0.05 ms when it starts on a step and 20 when it starts
  between two, so in a train whose period is not a whole number of steps (0.3, 3, 30, 60 Hz) the first
  pulse carries more charge than most of the others, and with the threshold by charge a response on a
  steep part of its curve falls from the first pulse to the second for that alone: 3.64 to 2.60 mV of H
  reflex at 3 Hz and 5.55 mA (section 14.3 of `MODEL-NOTES.md`). The new key `pulseSteps` of the setting
  `nerveStimulus`, and the field *Steps of each pulse* of the editor, give every pulse the steps of the
  first one (`"first"`) or `round(pulseWidth / step)` of them (`"width"`). Off by default
  (`"original"`): no default changes, and the references of the public scenarios are the same.
- **Reading the exams of people in pyremoto** (issue #134). `read_exam` reads EDF and EDF+, the format
  that most electromyographs export, BDF and OTB+, the file of the amplifiers of OT Bioelettronica,
  into an `Exam`: a `Series` per channel in mV and ms, the annotations of the file and, from them or
  from a channel of trigger, the instants of the stimuli, and `to_neo` for a `neo.Block`. The measures
  of pyremoto take its channels as they take those of a run, and also a channel of a Neo signal. NumPy
  alone, nothing leaves the machine, and the fields that identify the person are not read (those of
  an EDF only with `identification=True`). On an OTB+ of Caillet et al. (2023) the 256 channels
  correlate above 0.996 with the EMG in mV that the authors published. `m_wave_exam.py` measures the
  M wave of the soleus with the same call on the people of Krenn et al. (2026), on
  `projectfr-h-reflex-m-wave-calibrated` and on an exam.
- **One simulated subject over several visits in pyremoto** (issue #130). A `Subject` is a base
  scenario, the seed of the subject and the size of the person; each `Visit` has a date, the disease
  at that date, in the settings of the scenario, and its exams, an `ExamProtocol` each: the M wave, the
  recruitment curve of the H reflex or a series of F waves. `Subject.run` simulates every stimulus in a
  run of its own and writes a folder per visit, with the seed and the SHA-256 of every scenario and the
  measures in `visit.json`; a run already there is not run again, `verify_visit` checks the files and
  `Subject.load` gives the subject back. The seed of each run comes from the subject, the date, the exam
  and the stimulus, so adding a visit changes no other. `python/examples/subject_visits.py` follows one
  subject before and after a loss of motoneurons with reinnervation. pyremoto is now 0.9.0.
- **The M2 reflex with the group II afferents on** (issue #146). Section 25.4 of `MODEL-NOTES.md`
  runs the ramps of the twelve trials of section 25.3 again, with the group II afferents of the four
  muscles and their interneurons on, with the synapses of configuration 24 that E8 carries, and in
  one trial with those of `projectfr-postural-control`.
  - They add a second burst 35 to 40 ms after the onset of M1, inside the window of M2.
  - With the synapses of configuration 24, M2 is above every subject in the soleus and the two
    gastrocnemii (11.7, 18.6 and 26.9 times the background above it, against at most 6.2, 3.1 and
    3.9). With those of postural control the soleus is inside the people, but the gastrocnemii are
    still above every subject. In ReMoto the soleus has the smallest M2 of the three, where in the
    people it has the largest.
  - The gastrocnemii now follow the acceleration, the velocity and the duration of the ramp as the
    people do. The M2 of the soleus follows the duration and loses the velocity: in the first trial
    its second burst comes only where the group II volley meets a second rise of the Ia afferents,
    which only the long ramps give.

  So the group II afferents do not close the gap by themselves. The section says, as text, what a
  loop through the cortex would ask of the model. The example `ankle_perturbations.py` has the new
  parts `group2` and `group2-postural`. The validity matrix has a new row, and two rows point to it.
  No default changes, no public scenario changes, and no result changes.
- **Threshold tracking: the excitability of the nerve** (issue #128). `remoto threshold-tracking` and
  `threshold_tracking`, in pyremoto, run on the node of Ranvier the four clinical protocols (strength–duration,
  threshold electrotonus, current–threshold and recovery cycle) and give their measures, each with how it
  is taken. At 34 °C, the temperature of the recordings, the node gives back the people of Howells et al.
  (2012), whose parameters it has, in what they measure below threshold (strength–duration time constant
  430 and 584 µs in the motor and the sensory axon, against 425 ± 23 and 561 ± 49), and its motor axon is too
  little superexcitable (−10.6%, against −22.0 ± 2.2). Most of the difference between the pump currents of
  the node and those of the article is the temperature. Section 29 of `MODEL-NOTES.md`, two rows of the
  validity matrix and the example `threshold_tracking.py`. Nothing in the engine changes.
- **Fasciculations, as an option** (issue #129, engine suffix `fsc1`). The new settings
  `fasciculationRate` and `fasciculationOrigin`, per pool, and the part *Fasciculations* of the
  Motoneurons screen of the editor, make each motoneuron discharge at random at rest, a Poisson
  process at a mean rate in Hz, from a generator of its own. The discharge starts at the terminal of
  the axon (`"distal"`, the default, where 80% or more of the fasciculations start: Roth, 1982 and
  1984), reaches the muscle at once and goes up the whole axon to the soma, with the collisions of a
  spike of a nerve stimulus and, with the F wave, its recurrent discharge; or at the soma end of the
  axon (`"proximal"`), where it fires the soma and goes down. In `projectfr-h-reflex-m-wave` at rest,
  0.001 Hz in the 900 motoneurons of the soleus gives 51.5 potentials a minute on the EMG, against
  54.0 programmed (section 30 of `MODEL-NOTES.md`). Off by default (0): no default changes, and the
  references of the public scenarios are the same.
- **A calibrated clone for the posterior root reflexes, and the answer of issue #110** (issue
  #110). `projectfr-h-reflex-m-wave-root-calibrated` (B14) holds the keys of
  `projectfr-h-reflex-m-wave-depression-calibrated`, written again from the original, and stimulates
  the posterior roots in place of the nerve: the Ia afferents of the soleus, of the two gastrocnemii
  and of the tibialis anterior together, 2 cm from their entry into the cord, with `tauSensory`
  0.3 ms, and the motor axons out of reach. It stores a pair of pulses of 5.8 mA, 50 ms apart.
  - **The choices of the authors:** the 12 people of Krenn et al. (2026), with their figshare file
    and the raw files of the pairs of their OSF project (`datasets/osf-ykhmj.md`, new); the base B13;
    only the Ia afferents; 0.3 ms for the roots; the site 2 cm from the cord; the pair at 50 ms.
  - **What reproduces:** the onset of the reflex (19.0 to 19.15 ms, against 20.3, quartiles 18.4 to
    21.5), its maximum over Mmax (0.52 to 0.54, against 0.64, 0.52 to 0.74) and, with 0.3 ms, its
    strength-duration curve (chronaxie 344 to 345 µs, against 320, 279 to 354).
  - **What does not:** the depression by a second pulse (0.43 of the first at 50 ms and 0.89 at
    100 ms, against 0.02 and 0.14), and the recruitment from 300 µs (I90/I10 1.22 to 1.26 at every
    width, against 1.41 at 1000 µs). With the 1.0 ms of the nerve the chronaxie is three times that
    of the people.
  - **The answer:** the Ia afferents are enough for the latency and the size of the reflex, not for
    its depression. Section 14.4 of `MODEL-NOTES.md` lists what the model would need for it.

  The public scenarios are now 70; the references of the clone are new, and those of the other 69 do
  not change.
- **The mass of the intrafusal fibers of the spindle, as an option** (issue #154, engine suffix `spm1`).
  Mileusnic et al. (2006) added a mass to the fibers of their spindle after fitting it, for numerical
  stability, and it makes each fiber an oscillator of 36 Hz that answers to the acceleration of the
  muscle. The new setting `spindleMass`, and the field *Mass of the intrafusal fibers* of the editor,
  take `"none"` to leave it out. On the 49 ramps of van 't Veld et al. (2021b) that brings the M1 of the
  soleus from 33 to 9 times the background above it, and its dependence on the velocity from 0.60 ± 0.07
  to 0.23 ± 0.11 per rad/s: both above every person with the mass, and inside their range without it.
  The reflex gain of the ankle falls from 25.5 to 11.7 N·m·s/rad at −5 N·m, against 10.94 (8.15–19.60).
  M1 still starts and peaks later than in any of them. From the terminals to the EMG, the dependence on
  the velocity nearly doubles because a larger volley recruits larger units. Sections 6.2, 22 and 25.5 of
  `MODEL-NOTES.md`. Off by default (`"original"`): no default changes, and the references of the public
  scenarios are the same.
- **What sets the rate at recruitment of the tibialis anterior** (issue #160, the first step).
  Section 15.1 of `MODEL-NOTES.md` measures it in five S units of A11 alone (the new measurement
  test `RecruitmentRateSurveyTest`) and in the pool with the tract, at 30% and 50%.
  - With `MERGE` 1 the slow potassium conductance (`gKQ`) of the S units changes along the pool. So
    alone a later unit starts faster, 7.8 to 11.0 Hz, mostly from that gradient. In the pool the
    place hardly counts: 7.2 to 7.6 Hz at 30%.
  - Twice the closing rate of `gKQ` brings the start inside the people at 30% (9.6 Hz), but almost
    doubles the plateau rate and the slope.
  - A tract with half the noise raises the start by about 1 Hz.

  No default changes, no public scenario changes, and no result changes.
- **Why issue #160 makes no correction to the rate at recruitment** (issue #160). Section 15.2 of
  `MODEL-NOTES.md` tests the two hypotheses of section 15.1, and `gKQ` held under the ceiling of
  issue #159, in A11 at 30% and 50%.
  - With the S units at or below about 34 Hz at the maximal contraction, `gKQ` brings the start at
    30% only to 8.3 Hz, against 9.9 in the people, and gains under 1 Hz at 50%.
  - A quieter tract, or a faster rise, starts the units without the pause that keeps a third of them
    out of the measure (in the people, 98% are measured). But the noise also sets the variability of
    the force, which reproduces, and the rise is that of the people.
  - None makes a later unit start faster, and in all of them the start falls from 30% to 50%. What
    is left, not tested, is the persistent inward current, which is off in A11 and A13 (issue #162).
  - The row of the validity matrix for the tibialis anterior is measured again with the keys of A19,
    its levels calibrated again from 10 to 80%. The units start at 7.6 to 8.5 Hz from 30% on, against
    9.9 to 16.8. The plateau rate comes within 1 to 3 Hz of the people from 50 to 80%, but is above
    them at 30%.

  No default changes, no public scenario changes, and no result changes.
- **Why the pool shows no ΔF with the dendritic persistent current on, and what gives it** (issue
  #162). Section 17.1 of `MODEL-NOTES.md`, with units of A13 in isolation and A13 in the pool.
  - In the pulse membrane the calcium current turns on when the soma is 2.5 to 8.5 mV above rest
    (`THRESHOLDCA`), 0.2 to 0.4 of the threshold of the spike. On a slow ramp it is on before the
    first spike and after the last one, so it lowers the threshold without hysteresis. Stronger, it
    keeps the unit firing with no input.
  - The control unit is not what takes ΔF away. The persistent sodium of the continuous kinetics,
    even doubled, and a base of the command at 0 give no ΔF.
  - With `THRESHOLDCA` at 0.75 of the threshold of the spike, `gammaCa` 2 and the base at 0, A13
    gives a ΔF of 4.07 spikes/s over seeds 1 to 5, against 4.23 in the young adults of OSF 3maut,
    and 2.5 with `gammaCa` 1, that of the older adults.
  - It is not made a clone: ΔF falls to 3.0 at step 0.025 ms, the units start at 15.8 spikes/s
    against 8.6, the torque leaves the triangle by up to 11 points, and the fraction is a value the
    original tables do not give, for the authors to decide. A row in the validity matrix.

  No default changes, no public scenario changes, and no result changes.
- **The calibrated clones with the continuous membrane: three public scenarios, and why not the
  others** (issue #143). Section 2.1 of `MODEL-NOTES.md` and the rows of the validity matrix.
  - **`recruitment-triceps-constant-5-continuous-calibrated`, `-10-continuous-calibrated` and
    `-20-continuous-calibrated` (A25 to A27)** are A16 to A18 with `cdMotoneuronModel`
    `"mnModelContinuous"` and the constant command recalibrated to the mean torque of each clone with
    pulses: 67.386, 75.219 and 86.354 spikes/s, against 74.863, 86.43 and 103.807. Over seeds 1 to 5
    the median frequency of the EMG of the soleus and of the lateral gastrocnemius stays within one
    standard deviation of the people of de Freitas and Kohn (2024), and that of the medial
    gastrocnemius beyond it at 10% only, as with pulses. At step 0.025 ms (seeds 1 to 3) the mean
    median frequency of each muscle moves by 3.9 Hz at most, and the mean torque by 1.0% at most.
  - **The other clones that depend on the membrane lose rows with it, and have no such copy.** The
    H reflex of B12 grows above the people (Hmax/Mmax 0.70 to 0.79), and leaves fewer somas to the F
    wave of the soleus in B11 (persistence 0.74, against 0.86 and 0.83). In B14 the maximal root
    reflex moves to the third quartile of the people and its recruitment keeps the quartiles at
    50 µs only. In B13 the depression comes within 6.2 points of the Hill curve, against 3.5. The
    force of A14 and A15 varies more than in people (0.195 and 0.449% of the MVC, above the third
    quartile). The S units of A19 fire at 45.6 to 47.0 Hz at the maximal contraction, and the rates at
    recruitment and on the plateau of A22 rise above every person. The M wave does not depend on the
    membrane; A20 and A21 reproduce no row with pulses.

  No default changes, and the references of the other public scenarios are the same. 84 public
  scenarios.
- **The coherence between groups of motor units as a measure of `remoto sweep`, and a `calibrate` that
  searches several tracts and a common modulation** (issue #153).
  `coherence(disparos-TA,2000,32000,1,5,12)` is the mean coherence from 1 to 5 Hz between the cumulative
  spike trains of two groups of 12 units, with the definition of `cumulative_coherence` of pyremoto
  (section 26.2 of `MODEL-NOTES.md`), and `disparos-SOL+disparos-MG` takes one group from each muscle. It
  goes with `--seeds`, in the batches of the site and, in pyremoto, as a target of `calibrate`. There,
  `tract=` takes a list, with the properties of each tract by its name (`"CM_ext.rate_hz"`);
  `"slow_depth"` and `"beta_depth"` search the depth of the two common modulations of section 26.3, drawn
  again for each seed (`common_modulation`); `weights=` gives each target a weight, 1 without one; and
  the result says when the cost stopped falling (`last_drop`) and which candidates are near the best
  (`near`). The calls of before give the same search: one tract, no modulation, every weight 1. Section
  26.3 has a trial of it beside the 24 runs of the grid of that section. pyremoto is now 0.11.0.
- **Crosstalk of the surface EMG between muscles, as an option** (issue #111, engine suffix `xtk1`).
  The new setting `emgCrosstalk`, per pair of muscles "source>electrode", and the part *Crosstalk at
  the electrode* of the Muscles and EMG screen of the editor, give the fraction, from 0 to 1, of the EMG
  of one muscle that the electrode over another picks up. A muscle with a fraction onto it gets the
  outputs `emg-eletrodo-bruto-<muscle>`, its own sum of the MUAPs plus those fractions of the others,
  and `emg-eletrodo-<muscle>`, that sum with the noise and the filter of `emg-<muscle>`; the EMG of each
  muscle and every other output stay as they were. Section 32 of `MODEL-NOTES.md` has the values
  measured in people, from 3 to 8% of the M wave of the tibialis anterior, peak to peak, at the soleus
  (De Luca and Merletti, 1988) to the crosstalk within the triceps surae as a share of the EMG of the
  muscle under the electrode (Germer et al., 2021), and how to convert one into the other. Off by default
  (0): no default changes, and the references of the public scenarios are the same.
- **The frequency of the ankle clonus against the gain, the stiffness and the viscosity** (issue #157).
  Section 28.1 of `MODEL-NOTES.md` measures the twitch of the whole triceps of E9 against that of
  people: its contraction time is theirs, 118.5 ms, and its half relaxation, 145 ms, is three standard
  deviations too long. With the relaxation in their range, 18 points of the gain of the Ia afferents,
  the stiffness and the viscosity of the joint give a clonus of 2.42 to 2.87 Hz, and those of a
  chronically paralysed muscle 3.0 to 3.4 Hz, against 4.5 to 7.0 Hz in people. Only the gastrocnemii,
  alone in the reflex, beat at 4.4 to 4.8 Hz. So the loop alone does not reach the frequency of people
  while the slow soleus makes the bursts. The stiffness, the viscosity and the load move it by less than
  0.5 Hz. Every run is a variation of E9 in its settings: no default and no public scenario changes.
  The reflex gain of section 25.5 now has three seeds.
- **The whole pool of the tibialis anterior at the rates of people, as an option and a calibrated
  clone** (issue #159, engine suffix `tsw1`). In the original every synapse of a descending tract has
  the same conductance whatever the size of the motoneuron. The command that recruits the whole pool
  of the TA, 800 spikes/s, then makes its S units fire at 65 Hz, two to three times the rates of
  people (section 23.6 of `MODEL-NOTES.md`). Section 23.7 decomposes it: the size of the motoneurons,
  through their input resistance, sets that command; the threshold and the afterhyperpolarization
  do not.
  - **The new setting `tractSizeWeight`**, per pool, and the field *Exponent of the weight of the
    tracts by size* of the Motoneurons screen of the editor, give each synapse of a tract on a
    motoneuron the weight max(1, (Rn0 / Rn)^k), with Rn its input resistance and Rn0 that of the S
    unit of lowest resistance; k goes from 0 (the default, the original) to 4. The S units keep the
    conductance of the original.
  - **The calibrated clone `recruitment-ta-maximal-calibrated` (A19)** is A11 with the tract in a
    Poisson process at a constant 400 spikes/s for 2.5 s, the exponent 1.75 in the TA, and the twitch
    tensions of its pool times 0.531. The sum of `gpeak · twTet` is then 674 N, the maximal force of
    the Hill muscle of the TA (issue #150), in place of 1269.5 N.
  - **The choices of the authors:** the weight by size with a floor of 1, the exponent 1.75 and the
    scale to 674 N. The afterhyperpolarization is left to issue #160.
  - **What reproduces:** all 350 units fire, the median S unit at 34 Hz and the FR and FF units at
    32 to 35 Hz, against 28.1 ± 5.8 Hz at the MVC (Rubinstein and Kamen, 2005). The torque at 15° of
    plantar flexion is 24.1 to 24.5 N·m with the Hill muscle and 24.3 to 24.8 N·m with the SOCDS,
    inside the share of the TA in the six people of Bradford et al. (2023), 17.4 to 29.9 N·m.
  - **What does not:** the force–velocity at 30 and 90 °/s, 0.81 and 0.60 of the maximal torque,
    above every person, as with the whole pool of A11.

  The public scenarios are now 71; the references of the clone are new, and those of the other 70 do
  not change. Off by default: no default changes.
- **Three teaching tasks in health and disease, and four public scenarios for them** (issue #113). The
  teaching guide, in English and Portuguese, gains tasks 5 to 7, each with a healthy and a diseased
  scenario side by side, questions for the students with their expected answers (seed 1, step 0.05 ms)
  and variations.
  - **Task 5, the loss of motoneurons:** `m-wave-supramaximal` (B15) is the supramaximal M wave and the
    twitch of the soleus of `projectfr-h-reflex-m-wave-calibrated`, at 25 mA and 200 ms, and
    `m-wave-motoneuron-loss` (B16) the same after the loss of half the motoneurons, from the largest,
    with 0.65 of their fibres reinnervated: at seed 1 a CMAP of 9.86 mV against 11.43, and 2.57 mV without
    the reinnervation. The healthy CMAP changes with the seed (10.73 and 8.73 mV at seeds 2 and 3) and the
    one after the loss hardly does (9.83 and 9.89 mV), so their ratio holds at seed 1 only; the twitch
    hardly changes in either.
  - **Task 6, spasticity:** `ankle-clonus-healthy` (E10) is the test of clonus of E9 with the Ia gain of
    S0, where the foot comes back to rest after the push, and `h-reflex-spasticity` (B17) is B12 with the
    Ia→motoneuron conductance of the triceps surae doubled: Hmax/Mmax 0.77 against 0.48 at seed 1. Spasticity as
    the doubled Ia gain alone is a choice of the guide and a hypothesis, not a fit to patients.
  - **Task 7, demyelination:** the force tasks of S0, S1 and S2 (G1 to G3), and the M wave of task 5
    with the velocities of S1 and S2: the CMAP falls by temporal dispersion with every unit firing.
  - **An AI tutor:** the ReMoto Gemini Notebook, already at the foot of the guide, is the tutor the guide
    points to. It runs on Google, outside the simulator, and its answers are to be checked against the
    guide and the runs.

  The group *I. Teaching scenarios* has 13 scenarios. The public scenarios are now 75; the references of
  the four are new, and those of the other 71 do not change. No default changes.
- **The triangular contraction of the tibialis anterior with the whole pool, as a calibrated clone**
  (issue #160). `delta-f-ta-triangle-calibrated` (A20) is A13 with the keys of A19: `tractSizeWeight`
  1.75 in the TA and the twitch tensions times 0.531. Its maximal torque, in the calibration of A13,
  is 26.49 N·m instead of 18.97, so the series of the tract was calibrated again: 197.5 spikes/s at
  20%, against 141.6. In seeds 1 to 5 the torque peaks at 19.4 to 20.7% of the maximal one, 179 to
  185 units fire, against 109 to 122 in A13, and ΔF stays at zero (−0.03 spikes/s). The median unit
  is recruited at 7.3 spikes/s and peaks at 18.9, against 5.5 and 14.3 in A13 and 8.6 and 15.3 in the
  young adults of OSF 3maut (section 17 of `MODEL-NOTES.md`).

  The public scenarios are now 76; the references of the clone are new, and those of the other 75 do
  not change. No default changes.
- **The whole triceps surae at the maximal contraction, as a calibrated clone** (issue #164). Section
  23.6 of `MODEL-NOTES.md` had found the triceps surae of A12 in the state of the TA before issue
  #159: at 250 spikes/s no FF unit of the soleus or of the gastrocnemii fires, and the whole nuclei
  need 1000 spikes/s. Section 23.8 takes the three nuclei through the steps of section 23.7.
  - **The calibrated clone `recruitment-triceps-maximal-calibrated` (A21)** is A12 with the tract in a
    Poisson process at a constant 300 spikes/s for 2.5 s, `tractSizeWeight` 1.75 in the soleus and
    in both gastrocnemii, and the twitch tensions of each muscle times 0.792, 0.452 and 0.484. The
    sums of `gpeak · twTet` are then 3586, 1306 and 606 N, the forces of the Hill muscle (Arnold et
    al., 2010), in place of 4526, 2890 and 1253 N.
  - **The choices of the authors:** the exponent of the TA in the three nuclei and the forces of
    Arnold et al. 300 spikes/s is the lowest rate of the grid of 25 at which every unit fires in seeds
    1 to 3. With the exponents 1.5 and 2, a sensitivity, the nuclei fire whole from 325 and 225
    spikes/s.
  - **What it gives:** all 1760 units fire, the median S unit at 36 to 37 Hz; the torque at 0° is
    219.1 to 219.7 N·m with the SOCDS, 1.21 times the 180.7 N·m of section 15, and 173.2 to 173.3
    N·m with the Hill muscle.
  - **What does not reproduce:** the torque is above the 126.7 ± 29.4 N·m of plantar flexion of 14
    men (Stafilidis and Sickinger, 2019), whose torque includes the other plantar flexors, and the S
    units fire at about twice the 19.9 ± 7.3 Hz of the soleus of people at the MVC (Kallio et al.,
    2013), left to issue #161. The levels of sections 15, 21 and 23.5 keep A12 and its maximum.

  The public scenarios are now 77; the references of the clone are new, and those of the other 76 do
  not change. No default changes.
- **The rate–force slope of the triceps surae, with a stronger afterhyperpolarization** (issue #161).
  In A12 the units of the soleus and of the medial gastrocnemius start at the rate of the people but
  raise it with the force 1.3 to 2 times as steeply, and fire above every subject on the plateau.
  Section 15.3 of `MODEL-NOTES.md` measures what sets that slope and proposes a `gKQ` of its own for
  the triceps surae.
  - **In an S unit alone** (`TricepsGkqSurveyTest`, run with `-Dremoto.triceps.gkq.survey=FILE`), the
    `GMAX` of `gKQ` sets the slope of the rate against the current and moves the start little: four
    times it halves the slope and lowers the start by 1.5 Hz. The `BETA` scales every rate together,
    the start too.
  - **In the pool**, A12 at 10, 30 and 50% with the keys of A21, its levels calibrated again to the
    maximal torque of each variant, seeds 1 to 5. The keys alone raise the slope 1.1 to 1.3 times. On
    top of them, six times the `GMAX` in the three nuclei brings the medial gastrocnemius inside the
    range of the people in the start, the slope and the plateau rate, except the plateau at 10% (0.5
    Hz above). In the soleus the plateau stays 1.2 to 1.6 Hz above every subject, against 3.2 to 4.5
    Hz in A12. At the maximal contraction the S units fire at 19 Hz (seeds 1 to 3), within the 19.9 ± 7.3 Hz
    of the soleus of people (Kallio et al., 2013).
  - **The calibrated clone `recruitment-triceps-trapezoid-calibrated` (A22)** is A12 with the keys of
    A21, six times the `GMAX` of `gKQ` in the S, FR and FF rows of the soleus and both gastrocnemii,
    and its trapezoid rising to 144.0 spikes/s, 30% of its maximal torque of 198.3 N·m. The factor is
    a choice: the larger of the two run (4 and 6), and the closer to the people in every measure. With
    a step of 0.025 ms (seeds 1 to 3) no measure moves beyond the spread between seeds.

  The public scenarios are now 78; the references of the clone are new, and those of the other 77 do
  not change. No default changes.
- **The ageing ankle: loss, reinnervation, neuromodulation and the command** (issue #114). Section 35
  of `MODEL-NOTES.md` puts four changes the model already has into an ankle of about 70 years and asks
  how much of the instability of the force and of the angle comes from each: 40% of each pool lost from
  the largest units down (`motoneuronLoss`; the MUNE of the TA of men at 65, McNeil et al. 2005), the
  units that stay 1.32 times stronger and larger (`reinnervation`; the MUAPs of the older and the young
  adults of OSF 3maut), `persistentModulation` 0.54 (their ΔF) and a slow common input of depth 0.0055
  on the command (section 26.3).
  - **The force at 5% MVC, `projectfr-force-variability-ageing-calibrated` (A23).** The CV of the
    torque is 2.94 and 3.50% in seeds 1 and 2, 1.59 times the 2.03% of the young model, against 1.44
    in the people of Tracy (2007). Of the increase of the CV squared, 55% comes from the loss, only
    through the level: the units lost are never recruited below 10% of the young MVC (the torque is the
    same bit for bit), and 5% of a smaller maximal torque is a lower torque, where the CV is higher.
    45% comes from the slow input, whose depth was fitted to the ratio of Tracy. The reinnervation is
    a pure gain and the neuromodulation does nothing with `gammaCa` 0, both bit for bit. The loss gives
    a ratio of about 1.33 at every level, where people show none at 10%.
  - **The triangle of the TA, `delta-f-ta-triangle-ageing-calibrated` (A24).** The pool of A20 keeps 40%
    of its maximal torque, 10.60 against 26.49 N·m, where McNeil et al. found the strength of the TA of
    men kept at 65. The median rates at recruitment and at the peak fall from 7.7 and 19.2 to 4.8 and
    13.3 spikes/s, the direction of the older adults of OSF 3maut and more than twice as much. ΔF stays
    at zero.
  - **The position task, `aidp-position-task-s0-ageing-calibrated` (G13).** The changes in the triceps
    surae, the TA left as it is (it does not fire in this task), and the plateau of the command lowered
    from 72.46 to 67.06 spikes/s so that the stronger triceps holds about the angle of G4. The SD of the
    angle is 0.092°, 1.65 times the 0.056° of G4 (seed 1, 4 to 10 s). The loss alone changes nothing,
    bit for bit; about two thirds of the increase comes from the same torque made by units 1.32 times
    stronger at a command 7% lower, and the rest from the slow input. No open data give the SD of the
    angle of older adults (issue #117): it is a prediction.

  The public scenarios are now 81; the references of the three clones are new, and those of the other
  78 do not change. No default changes.

### Changed

- **The calibrated scenarios come first, and the others are in "Legacy"** (issue #169). In each theme of
  the list of the simulator and of the scenario guide, the calibrated scenarios, those with a file of
  differences in `scenarios/calibrated/`, come first in the order of their codes. The others are in
  *Legacy*, closed, with how many there are and a sentence that says what they are for: they keep the
  parameters of the model as published, to validate the published work that used them, and a new study
  starts from the calibrated ones. The search still finds them, and opens *Legacy* when it finds one
  there.
  - A calibrated card names its original ("calibrated · from A7"), and an original its calibrated
    versions ("Calibrated versions: A14, A15, A23"), each a click from it in the list.
  - The teaching group keeps the order of the tasks, with no subdivision: each card is marked calibrated
    or legacy.
  - The results of a run of a legacy scenario say so, with its calibrated versions, if it has any.
  - The classification comes from the folder: a new clone goes to the top by itself, and a new scenario
    written with the values of the model is legacy, however new.

  No code of a scenario changes, and no scenario, default or result.

### Fixed

- **The rate that `set_descending_command` writes is the rate that runs** (issue #153). In a tract with no
  signal on it, the rate went to `MEAN` as 1000/rate, and the engine reads `MEAN` as a whole number of ms:
  141.6 spikes/s, 7.06 ms, ran as 7 ms, 142.9 spikes/s, and `calibrate` searched a staircase of rates. A
  rate whose interval is not a whole number of ms now goes to a constant signal on the rate, which runs as
  written. A scenario saved by an earlier `set_descending_command` or `calibrate` keeps what it had, and
  runs as it ran; a tract with a constant signal was never affected. The engine did not change.

## 4.7.0 (2026-12-20, 9:05 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25450304](https://doi.org/10.5281/zenodo.25450304).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1`.

### Added

- **The perturbations of the ankle: the spacing of the points, twelve trials of ramps and the EMG
  of 2021a** (issue #147). Section 25.3 of `MODEL-NOTES.md` closes three points that section 25
  left open:
  - K does not depend on the spacing of the points of the imposed position, from 0.5 to 4 ms. Over
    seeds 1 to 3 it varies by 5.3 N·m/rad from seed to seed, and the 41.0 and 37.1 N·m/rad of
    section 25 are seed 1 at 1 and at 2 ms. G and the torque fall at 4 ms. E8 keeps its point every
    2 ms, and a K of ReMoto needs several seeds.
  - The M1 and M2 of the soleus over the 49 ramps of each of the twelve trials of subject 1 agree
    with the one trial of section 25, and they resolve the dependence of M2 on the acceleration. In
    ReMoto M2 grows with it in the soleus (0.19 ± 0.05 per unit) and falls with it in the
    gastrocnemii; in the people it does neither.
  - The EMG of 2021a, brought to the clock of the device by a port of the synchronisation of the
    group, gives on the pulse-step perturbations an M1 of the soleus and the medial gastrocnemius
    above every subject, and an onset later than every one, as G and the ramps do.

  New in pyremoto: `parallel_cascade`, the identification of the device in its batch form
  (`JointImpedance`), and the readers `load_vantveld2021a` and `load_vantveld2021b`. The new example
  `ankle_perturbations.py` makes the measures of section 25.3 and those of the people in section 25.
  The validity matrix has a new row and four updated ones. No default changes, and no result
  changes. pyremoto is now 0.8.0.

- **Six calibrated public scenarios, clones with what the calibration already reproduces** (issue
  #139). Each `*-calibrated` is a public scenario with the keys that a row of the validity matrix
  reproduces with, and the original stays as it is: `projectfr-force-variability-10-calibrated` and
  `-30-calibrated` (A14 and A15, the commands of 2013 at which the standard deviation of the torque
  reproduces, section 11 of `MODEL-NOTES.md`), `recruitment-triceps-constant-5-calibrated`,
  `-10-calibrated` and `-20-calibrated` (A16 to A18, a constant command and the MUAP keys of the
  `aidp-*`, at which the median frequency of the EMG of the soleus and the lateral gastrocnemius
  reproduces, section 21) and `projectfr-h-reflex-m-wave-calibrated` (B11, the pools of the TA and
  the gastrocnemii on with the MUAP keys of the `aidp-*`, the threshold by charge on the posterior
  tibial nerve and the recurrent discharge of the soleus at 0.023, at which the persistence of the F
  wave from 20 µV is that of Fisher, 1978: the 0.03 of section 20 gives more with the larger MUAP).
  Each clone is written by `scripts/calibrated-scenarios.py` from its original and
  `scenarios/calibrated/<id>.diff.json`, which gives the source of each change, and
  `python/tests/test_calibrated_scenarios.py` fails when a clone is not what they give. The public
  scenarios are now 66; the references of the six are new, and those of the other 60 do not change.
- **A calibrated clone for the H reflex of Krenn et al.** (issue #148).
  `projectfr-h-reflex-m-wave-ia-calibrated` (B12) holds the keys of
  `projectfr-h-reflex-m-wave-calibrated`, written again from the original, since a clone is not made
  from a clone. On top of them it carries the set of section 14.2 of `MODEL-NOTES.md`, with
  `tauSensory` 1.0 ms, the value the authors chose: the thresholds of the Ia afferents of the
  posterior tibial nerve times 0.35 and the Ia synapses on the motoneurons of the triceps surae times
  0.55. The curves were measured again in the clone over eight widths, seeds 1 to 3:
  - the threshold of the H reflex is 0.69 to 0.72 times that of the M wave at 50 µs and 0.37 to 0.38
    at 2000 µs;
  - Hmax/Mmax is 0.48 to 0.58;
  - the chronaxies are 512 to 518 µs and 1023 to 1029 µs.

  All three are inside the quartiles of the 12 people. The M wave at Hmax is inside them at 13 of the
  24 widths and seeds. The F wave was not measured in it. The matrix rows of section 14.2 name the
  clone. The public scenarios are now 67; the references of the clone are new, and those of the other
  66 do not change.
- **A calibrated clone for the depression of the H reflex with the rate of the pulses** (issue
  #151). `projectfr-h-reflex-m-wave-depression-calibrated` (B13) holds the keys of
  `projectfr-h-reflex-m-wave-ia-calibrated`, written again from the original. It switches on the
  depression of the Ia synapses on the motoneurons: "D" in the 30 Ia→motoneuron rows, with 4500 ms
  and 1.7% in place of "N". It stores a train of 10 pulses of 5.55 mA at 1 Hz, an H reflex of about
  half of Hmax.
  - **The choices of the authors:** fit to the 21 people of Ceñal Cisneros et al. (2026), check
    against Floeter and Kohn (1997), and one pair of the depression the engine already has.
  - **What reproduces:** in trains from 0.1 to 5 Hz, seeds 1 to 3, the depression comes within 3.5
    points of the curve rebuilt from the article: 20.5% at 1 Hz and 31.8% at 5 Hz, against 24.0% and
    29.6%.
  - **What does not:** the levelling of the people from 1 Hz, and the trains of Floeter and Kohn
    (17.7% and 12.4% against 74% and 56%).
  - **A pulse one step short at 0.3 Hz.** Section 14.1 of `MODEL-NOTES.md` records why the period
    of 0.3 Hz, which is not a multiple of the step, gives every pulse after the first a step less
    (1.00 ms instead of 1.05). On the steep rise of the H reflex of this base that is a drop of a
    third, which is not a depression.

  The public scenarios are now 68; the references of the clone are new, and those of the other 67 do
  not change.
- **The reference of the recurrent discharge in the editor** (issue #139). Beside the *Probability
  of the recurrent discharge* of the *Motoneurons* screen, the *Reference of the probability*, as
  radio buttons: Fisher (1978), Liu et al. (2020) or another value. Choosing a reference writes the
  value measured for the pool in `projectfr-h-reflex-m-wave-calibrated` (0.023 in the soleus and
  0.002 in the tibialis anterior for Fisher, 0.0085 in the tibialis anterior for Liu et al.);
  posting back the reference shown, or another value, keeps the number typed, and a reference with
  no value for the pool is refused. The reference is not stored: the screen shows the one whose
  value the probability has.

- **Spike trains of a tract imported in the editor from a CSV file, and downloaded as one**
  (issue #138). Below the *Descending Commands* screen, *Spike trains from a CSV file* gives the
  tract chosen the trains of a file of lines `axon,time_ms` and saves the scenario, by the rules of
  `Scenario.set_tract_trains` of pyremoto (issue #106): the axons counted from 0, in any order, a
  header line allowed, extra columns ignored, the times of each axon sorted, finite, from 0 ms and
  never twice. The tract gets as many axons as the highest axon plus one, or the number given. A
  file that breaks a rule is refused with the number of its line (and, for a file with semicolons,
  that the separator is the comma), and the scenario stays as it was. Two limits apply here and
  not in pyremoto: at most 1,000 axons, the limit of a type in the editor, and 1,000,000 spikes per
  tract, since the trains go into the scenario; and a file with no spike is refused, where pyremoto
  gives the tract zero axons. The page says when the axons of the tract changed, how many spikes
  come after the end of the simulation, which do not reach the synapses, and when the tract is not
  active. Each tract with trains can be downloaded as such a file, which imports back as the same
  trains, to the last bit: the times are written with the fewest digits that read back as the same
  number, which is what Python writes too (the file of the trains of C9 is the same byte for byte).
  The files of `python/tests/data/tract_trains` and what each must give are read by the tests of
  both, `TractTrainsCsvTest` and `test_tract_trains_csv_as_the_editor_reads_it`, and by
  `TractTrainsImportIntegrationTest` through the browser, so the same file gives the same trains and
  the same number of axons in both. No result changes.
- **Public scenario E7, the muscle spindle on the passive stretches of the cat** (issue #99):
  `spindle-passive-stretch` is the spindle of the soleus with no fusimotor drive, the ankle angle
  imposed so that its fascicle follows two trials of the cat of Blum et al. (2017, CC0), a ramp held
  for 1 s and five triangles, their 3.1 mm taken as 0.10 of the optimal length, and the
  Ia→motoneuron synapses of the soleus off. Section 22 of `MODEL-NOTES.md` compares the spindle,
  in that scenario and its variants, with the Ia afferents of the cat and of the rat (Blum et al.
  2020, CC0; `datasets/blum2020.md`), in shape. The shape of a ramp, a plateau and the release
  reproduces: the mean rate over the release is 0.16 of the end of the plateau, against 0.21 (0.05
  to 0.29) in 5 afferents of the cat, and in the middle of a ramp the rate grows as v^0.18, against
  v^0.30 (0.17 to 0.46) in 9. The dependence on the history of the stretch is absent: the first of
  the five triangles gives 1.005 times the others, against 1.08 (1.05 to 1.57) in 8 afferents of the
  cat and 1.49 (0.95 to 1.68) in 7 of the rat, and the second of a pair of triangles gives 0.99 to
  1.00 times the first from 0 to 10 s apart, against 0.70 to 0.98 in 3 of the rat. The rates are
  three to five times lower than those of the cat (16 against 77 spikes/s on the plateau), which
  depends on the species. Seed 1, step 0.05 ms. The public scenarios are now 58; the references of
  the other 57 are untouched.
- **The torque of the ankle against open data** (issue #100). Section 23 of `MODEL-NOTES.md`
  compares five measures of ReMoto with the people of Bradford, Tweedell and Leahy (2023; six
  people, CC0) and of Crouzier et al. (twenty people, CC0), and
  `python/examples/ankle_torque.py` replicates the comparison: it runs A11 and A12 (87 runs),
  measures the people with the same code from the downloaded datasets and regenerates the tables.
  The CV and the SD of the torque of the tibialis anterior on plateaus at 10, 25 and 50% MVC are
  inside the range of the people; its spectrum is not, nor is the delay of the torque on the EMG
  in a sinusoid, about half that of three of the four people with a usable wire. With the Hill
  muscle and an imposed angle the isokinetic torque over the maximal is inside the people's range
  at 90 °/s and above it at 30 °/s; the maximal torque of the model, 8.86 N·m with the Hill muscle
  and 17.34 N·m with that of the scenario, is below every person (30.5 to 52.5 N·m). In the triceps surae the
  order of the RMS of the three heads, in % of that of the maximal contraction, is that of the twenty
  people from 10 to 50% MVC, but the RMS of ReMoto rises nearly in proportion to its torque, and that
  of the lateral gastrocnemius is above every person from 10 to 40%.
  The force–length relation could not be compared: the open files of AnkleImage (CC BY 4.0,
  `datasets/ankleimage2024.md`) hold the guided ramps at each angle, not the maximal contractions,
  so the torque against the angle of the model is reported alone. The validity matrix has a row
  per measure in place of the one for issue #100. No result changes.
- **The editor of the site has a field for each setting that only the file and pyremoto reached**
  (issue #140).
  - The *Scenario* screen has *Seed of the subject* beside *Seed* (issue #123). A whole number from
    −2^53 to 2^53 goes to `settings.subjectSeed`; an empty field takes it out.
  - The *Nerve Stimulation* screen has a new part, *The limb: skin temperature and size* (issue
    #124). *Skin temperature* (°C, 15 to 45) is `skinTemperature`; it shows 32 °C, the temperature
    of the velocities of the tables, when the scenario has none. *Size of the person relative to
    the subject of the scenario* is a factor, 1.0 when shown, applied once on saving to both
    distances of every nerve, as `Scenario.scale_nerves` does. The message after saving gives the
    new distances, and the factor is not kept.
  - **The subject of the scenarios is declared 1.70 m tall**, a convention of ReMoto 4: the
    thesis that gives the distances of the nerves does not state the height. The field and its
    note say so, and `Scenario.scale_nerves(size=...)` of pyremoto takes it as `reference` when
    none is given (`Scenario.SUBJECT_HEIGHT_M`); a size outside 0.5 to 2.5 m then needs its own
    reference. With `reference` given, the result is the same as before.
  - The pulse part of that screen has a column *Temperature of the nodes*, which is
    `nerveStimulus.<nerve>.temperature`, and shows 36 °C when the scenario has none. Only the axon
    threshold *Node of Ranvier* reads it. Under another threshold the engine refuses the file, so
    the screen does not keep the value, and the message after saving says so.
  - *Muscles and EMG* has *Curves of the MUAP*, `muapModel` (issue #87): those of the original or
    those of the Fortran ReMoto, one choice for the muscle.
  - *Muscles and Tendons* has *Activation* and *Acceleration* of the Hill-type model,
    `hillActivation` and `hillAcceleration` (issues #88 and #118), one of each for the muscle. With
    the Raikova-Aladjov activation the Hill muscle reads the Raikova-Aladjov parameters of that
    screen, which the screen dimmed under the Hill muscle; it now dims them only with the activation
    of the original.
  - *Descending Commands* has *Order of the gamma process over time*, `tractOrderSeries` (issue
    #89): pairs of a time and an order for each tract, written as the series of the rate.
  - *Motoneurons* and *Sensory Fibers* have *Axon velocities from a truncated Gaussian*,
    `axonVelocityDistribution` (issue #86): the mean, the standard deviation, the minimum and the
    maximum in m/s, one for the pool of motoneurons and one for each type of fiber.
  - An empty field, the default a field shows, or the option of the original takes the key out of
    the settings, and a screen saved without these fields writes the scenario as it was. The engine does not change, and no
    result changes.
- **The joint of the position task, as an option** (engine `jnt1`, issue #109): two keys of the
  scenario settings for the `position` joint model. `jointTorqueSignal` is an external torque on the
  foot, in N·m, positive into dorsiflexion, with the shapes of the other signals; a `series` gives
  any time course, such as a quick push followed by a held torque, the hand of the examiner in the
  test of clonus. It enters the equation of the foot when the angle starts to be integrated, at 1 s.
  `positionJoint` replaces the `stiffness` (N·m/rad), the `viscosity` (N·m·s/rad) and the `inertia`
  (kg·m²) of the joint, 320, 1.1 and 0.0072 in the original (Maurer and Peterka, 2005); a field left
  out keeps its value. Without the keys the joint is the original: the public scenarios print the
  40 ms hashes they had, and `aidp-position-task-s0` gives the same outputs at its 12 s, bit for bit.
  `PositionTaskAnkleTest` and `PositionJointOptionTest` check it. They are set in the scenario file;
  the editor does not show them, and keeps them when it saves.
- **Public scenario E9, ankle clonus** (issue #109): `ankle-clonus`, the position task of S0 at rest
  with a joint of 20 N·m/rad and 0.02 kg·m², the Ia→motoneuron gain of the triceps surae doubled
  (0.6 µS), and the clinical test of clonus: 6 N·m into dorsiflexion for 40 ms at 2 s and 2 N·m held
  afterwards. The foot does not come back to rest: the soleus fires a burst every 407 ms (2.46 Hz)
  and the ankle swings 2.9° from peak to peak (seed 1, step 0.05 ms, from 3 to 6 s), as long as the
  torque is held and also at half the step; people with a spinal cord injury beat at 5.4 ± 0.9 Hz
  with 10 ± 3° (Wallace, Ross and Thomas, 2012). Section 28 of `MODEL-NOTES.md` gives the window of
  gain in which the loop sustains it, what the persistent current, the two inhibitions, the push, the
  held torque and the joint change, and the hypothesis on the frequency. Its 40 ms and full-duration
  references come with it.
- **The short-range stiffness of the Hill muscle, as an option** (engine `srs1`, issue #144):
  `hillShortRangeStiffness`, per muscle (`"SOL": [280, 0.0057, 100]`), adds to the Hill muscle a
  force in parallel with the active element: γ times the active force at the length of the fiber,
  with no force–velocity, times the stretch of the fiber over the optimal length, none in shortening
  and constant past the critical stretch. It is Eq. 3 of De Groote, Allen and Ting (2017), whose
  γ = 280 and critical stretch 0.0057 come from Getz, Cooke and Lehman (1998). The stretch is counted
  from a reference length that the source does not define: it follows the fiber with the time
  constant given, in ms, never above it and never more than the critical stretch below it. Without
  the key, or with γ 0, the muscle is the original: the 59 public scenarios print the 40 ms hashes
  they had, and the run of E8 of 22 s with a point every 1 ms gives the same outputs, bit for bit.
  Section 25.1 of `MODEL-NOTES.md` tests the hypothesis of the issue: 100 ms after a fast stretch
  with no reflex the Hill muscle keeps only its static stiffness, 13 N·m/rad at the ankle, that of its
  force–length relations, parallel elements and tendons; with the option, 83 to 158. In E8 at the
  same torque the option takes K from 41.0 to 89.7, 116.5 and 128.4 N·m/rad with time constants of
  30, 100 and 300 ms, against 90.9 (75.9–105.2) in the people at −5 N·m, and the reflex gain from
  25.6 to 3.6 to 8.1 N·m·s/rad, below the people (10.94, 8.15–19.60); at the same command the torque
  falls by about half, and at rest nothing changes. The time constant has no source.
  `HillShortRangeStiffnessTest` and `HillShortRangeStiffnessOptionTest` check it. It is set in the
  scenario file; the editor does not have it.
- **The fatigue of the motor units, as an option** (engine `fat1`, issue #105): `muscleFatigue`,
  per type of unit (`"MG:FF": 0.0186`), is the fraction of its force a unit loses for each second
  of full activation, the model of Potvin and Fuglevand (2017) with a fatigability per type. The
  capacity of the unit falls with its saturated activation, its force is multiplied by the
  capacity, and the time to peak of its twitch grows by 0.379 times the percentage lost; there is
  no recovery. It acts on the force and the twitch of the SOCDS muscle and on the activation of the
  Hill muscle; with the twitch of Raikova only the force falls, and the muscle of the distribution
  moments does not read it. Without the key, or with 0, no unit tires, as in the original, and the
  58 public scenarios that came before are the same, bit for bit. The editor has it under *Muscles
  and EMG*, *Fatigue*. The new public scenario B10, `fatigue-mg-stimulation`, is the fatigue test
  of Burke et al. (1973), trains of 13 pulses at 40 Hz on the posterior tibial nerve, one a second,
  on 20 units of the medial gastrocnemius for 60 s, with the fatigabilities calibrated so that the
  middle unit of each type ends the 2 min of the test with an index of 0.995 (S), 0.90 (FR) and
  0.10 (FF); in the 60 s the muscle keeps 80% of its force. Section 24 of `MODEL-NOTES.md`
  compares it with the units of Burke et al.: every unit stays in its class of fatigue index, but
  the FF units decline in a nearly straight line, where theirs held for about 30 trains and then
  fell steeply, and with no recovery the S and FR units tire more over minutes than in the cat.
  `FatigueTest` and `MuscleFatigueTest` check it. The public scenarios are now 59.
- **Public scenario E8, the perturbations of the position of the ankle of van 't Veld et al.**
  (issue #102): `ankle-position-perturbations` is `projectfr-ankle-impedance` with the Ia afferents
  of the four muscles on, no fusimotor drive, the CM_ext tract at 53 spikes/s and the ankle angle
  following, after 2 s at rest, 20 s of the pulse-step perturbation of 2° measured in subject 6 of
  van 't Veld et al. (2021a, CC BY 4.0; `datasets/vantveld2021a.md`), a point every 2 ms. Section 25
  of `MODEL-NOTES.md` compares ReMoto with the people of that study through the same identification,
  the parallel cascade of Ludvig and Kearney (2007) ported from the code of the study: at −4.30 N·m
  from rest the intrinsic stiffness is 37.1 N·m/rad, below every subject (90.9, 75.9 to 105.2, in
  the medians of the ten at −5 N·m), and the reflex gain 25.5 N·m·s/rad, above every subject (10.94,
  8.15 to 19.60); with the Ia→motoneuron conductances off the gain falls to 1.87, its value at rest.
  With the 49 ramp-and-hold perturbations of a trial of van 't Veld et al. (2021b, CC BY 4.0;
  `datasets/vantveld2021b.md`) imposed at −2.99 N·m, the M1 of the soleus starts at 49.8 ms, against
  45.7 (36.1 to 47.9) in the ten people, rises 32.8 times the background above it, against 6.5 (3.3
  to 24.7), and grows with the velocity of the ramp instead of its acceleration; M2 rises 1.0 times
  the background above it, against 3.0 (1.3 to 6.2), and grows with the velocity and the duration as
  in the people. Seed 1, step 0.05 ms, engine before `fat1`, whose results are the same with no
  fatigue. The public scenarios are now 60; the references of the other 59 are untouched.

- **The descending command against corticomuscular coherence and pyramidal tract neurons** (issue
  #101). Section 26 of `MODEL-NOTES.md` treats the command as a latent input and compares it with
  two open datasets, and two new examples replicate it.
  - `python/examples/pyramidal_tract_isi.py` measures the intervals of the pyramidal tract neurons
    of DANDI:001636 (Turner, Pasquereau and DeLong; two monkeys, the wrist and the elbow; CC BY 4.0,
    `datasets/turner2026.md`) in the hold before each movement. Before MPTP, the order of a gamma
    process with the same local variation of the intervals is 4.5 [3.3–7.6] across 97 neurons, that
    of the tract of A11 is 4; with the same coefficient of variation it is 1.5 [0.9–2.3].
  - `python/examples/corticomuscular_coherence.py` decomposes the HD-EMG of the tibialis anterior of
    Zicher et al. (seven people, 15 to 30% MVC, with EEG; CC BY 4.0, `datasets/zicher2025.md`), which
    has no decomposed units, and measures in the people and in A11, with the same code, the
    coherence of the EEG (in ReMoto, of the oscillation itself) with the cumulative spike train of
    the units, the coherence between two groups of units and the CV of the force. A11 runs with a
    slow common modulation (d) and an oscillation from 15 to 30 Hz (b) added to the rate of its
    tract, at three gamma orders. The command as published gives the force CV of the people and
    coherences between groups below every one of them. An oscillation of 2.5% of the rate gives the
    beta coherence of the people, but no slow modulation brings their coherence from 1 to 5 Hz to
    their middle half without putting the force CV above every person, and the one command within
    their range at 20% with seed 1 (d = 1%, b = 2.5%, order 4) is within it in 1 of 12 runs at 15 to
    30% with seeds 1 to 3: no command of the grid reproduces the three measures together.
  - The guide and the manual describe a plateau with an oscillation on it (`MEAN` and a signal on
    the rate), the one signal of a tract, and that the engine reads `MEAN` as a whole number of ms,
    as the original database stored it: 7.06 ms runs as 7, so a plateau of `MEAN` is 1000/n spikes/s
    and any other goes into the signal, with `MEAN` 0.

  The validity matrix has a row per measure in place of the one for issue #101. No default changes,
  and no result changes.

- **The thresholds of the Ia afferents, the sensory time constant and the Ia synapse against the
  H/M curves of Krenn et al.** (issue #148). Section 14.2 of `MODEL-NOTES.md` searches 1078 sets
  of the three, with the time constant of the motor axons, in `projectfr-h-reflex-m-wave` with the
  keys of the clone of issue #139. A map of the H reflex and the M wave against the two intensities
  equivalent to a pulse of 1 ms, one for the motor axons and one for the Ia, predicts the curves of
  the eight widths of every set. Direct sweeps of the best set, seeds 1 to 3, confirm the
  prediction. That set is the Ia thresholds of the PTN times 0.35, `tauSensory` 1.0 ms and the
  conductance of the Ia synapses on the motoneurons times 0.55. With it, the H reflex comes before
  the M wave at every width: the ratio of the thresholds goes from 0.69–0.72 at 50 µs to 0.37–0.38
  at 2000 µs. Hmax/Mmax is 0.48 to 0.58 at every width, and the two chronaxies are 512–518 and
  1023–1029 µs. All of these are inside the quartiles of the 12 people. The M wave at Hmax is
  inside them at 13 of the 24 widths and seeds. Section 14 now says that configuration 24 spreads
  every axon threshold by a noise of 5%. The validity matrix has five rows for the set. No default
  changes, and no result changes; which set a scenario carries is for the authors to decide.
- **The reflex gain and the M1 of E8, stage by stage** (issue #145). Section 25.2 of
  `MODEL-NOTES.md` tests the hypothesis of section 25, that G is large because the activation of E8
  is itself reflex rather than because of the strength of the Ia→motoneuron synapses. It does not
  hold. At the torque of E8, with the command raised to keep it, G follows the strength of those
  synapses. At 0.55 and 0.5 of it, G is 12.1 and 9.6 N·m·s/rad, in the range of the people (10.94,
  8.15 to 19.60), and at 0.25 it is 4.85. With the synapses as they are and 0.30 to 0.43 of the
  torque from the command, G is 16.0 to 24.1. The run of the 49 ramps, followed from the fibre to
  the EMG, shows where the M1 differs from the people:
  - over its first 10 ms, M1 grows with the acceleration of the ramp as in the people (0.34 ± 0.08,
    against 0.27, 0.16 to 0.43), and far more with the velocity (0.71 ± 0.10, against −0.02, −0.07
    to 0.29);
  - over 20 ms the velocity hides the acceleration, because the output of the spindle follows the
    velocity of the fibre to its peak.

  The delay of M1 is split into its parts: 13.0 ms until the fibre lengthens, 4.4 for the spindle
  and its endings, 11.6 of Ia conduction, 2.5 at the synapse, 18.0 of motor conduction and 3.0 to
  the surface EMG. The validity matrix has a new row and three updated ones. No default changes,
  and no result changes.

- **Why the maximal torque of the TA is low** (issue #150). Section 23.6 of `MODEL-NOTES.md`
  decomposes it. The maximal contraction of sections 15 and 23, the tract in a Poisson process at
  250 spikes/s, recruits only the S units of the TA: none of the 50 FF fire, and 2 to 5 of the 50
  FR. The S units hold 0.402 of the force of the pool, so both muscle models develop 0.35 of their
  maximum. The whole pool needs the tract at 800 to 1000 spikes/s, where the S units fire at 65 to
  78 Hz, against 28 to 33 Hz in people at the MVC. With the whole pool the Hill muscle gives 26.0
  to 26.3 N·m at 15° of plantar flexion (its 674 N are those of Arnold et al., 2010) and the SOCDS
  49.3 to 50.0 N·m (the sum of `gpeak · twTet`, 1268 N). The people's 30.5 to 52.5 N·m hold the
  other dorsiflexors, and the TA has 57% of their area (Ward et al., 2009). The triceps surae of
  A12 is in the same state. With the fast fibres, the force–velocity at 90 °/s no longer
  reproduces, and the torque of the TA is highest at −10° in place of −5°. The validity matrix has
  four rows. No default changes and no result changes. The authors decided:
  - **The maximal contraction** of the scenarios stays the command of 250 spikes/s. The target is
    the whole pool at human rates, which is a calibration of the pool (layer 3 of issue #152).
  - **The maximal force of the TA** is 674 N, that of the TA alone in Arnold et al. The people's
    torque is compared through the share of the TA, 57%, an estimate. Against it the Hill muscle
    with the whole pool reproduces, and the 1268 N of the SOCDS, which have no source, are not
    taken.

  The clone with the maximal torque corrected waits for that calibration.
- **A reader per public dataset in pyremoto** (issue #142). `pyremoto.datasets` reads the eleven
  datasets that the validity matrix compares with, one function per record of `datasets/`:
  `load_caillet2023`, `load_avrillon2024`, `load_hug2021`, `load_osf_3maut`, `load_krenn2026`,
  `load_defreitas2024`, `load_blum2017`, `load_blum2020`, `load_bradford2023`, `load_crouzier` and
  `load_ankleimage2024`. Each takes the folder where the dataset was downloaded, checks the files
  it reads against the record (their size and their hash, cached) and says which is missing or
  changed, and returns the recordings as a run's objects (a `Recording` with a `SpikeOutput` and
  `Series`), so that the measures of pyremoto read the people as they read a run. The zips are read
  in place, with their member names checked; a `.npy` of Python objects is refused. The tables of
  files of the records are in `registry.json`, generated by `python -m pyremoto.datasets datasets`
  and checked by a test. New extra `datasets` (SciPy, h5py); the xlsx files are read with the
  standard library. The examples measure the people of the matrix with them in a stage `people`:
  new `motor_unit_recruitment.py` (section 15), `triceps_coherence.py` (section 11),
  `persistent_inward_currents.py` (section 17), `h_reflex_pulse_width.py` (sections 14 and 14.2) and
  `spindle_stretch.py` (section 22); `ankle_emg_spectrum.py` gains one (section 21), and that of
  `ankle_torque.py` (section 23) reads through the readers. None of the data is in the repository.
  The tests use small files laid out as each dataset. No result of ReMoto changes. pyremoto is now
  0.7.0.

- **`remoto sweep --parallel P`, the runs of a batch side by side** (issue #77). Up to P runs of a
  batch go at once, with the values, `--seeds`, the ready protocols and `--design`; without
  `--threads`, each gets the cores divided by P (or by the runs of the batch, if fewer). The files
  are those of the runs one after another, byte for byte: run k is still row k of `sweep.csv` and
  `run-k/`, whatever the order in which the runs end. Ctrl+C stops all of them, and a run that
  fails stops the others; with `--design --keep-runs` each row that started keeps its manifest.
  While more than one runs, the memory guard applies only its ceiling, as in the web application,
  and projects the growth of a run again once it is alone. Four at once took 42 to 44% less than
  one at a time in a batch of 48 H reflexes of 50 ms (`projectfr-h-reflex-m-wave`, 20.9 to 21.0 s
  against 11.9 to 12.1 s) and in one of eight force runs of 2 s (`projectfr-force-variability`,
  121.7 to 124.3 s against 68.6 to 71.5 s); six were slower than four in the long batch (three
  rounds, each batch with no other Java or Python running, one JVM with `-Xmx8g`, an AMD Ryzen 5
  7500X3D with 12 logical processors, Windows 11, Java 25.0.5). The help and the scripting guide,
  in English and Portuguese, say how the cores are divided and what P runs ask of memory and of
  the temporary disk. Without the option the sweep is that of before.

- **Why the EMG of the TA starts above that of the soleus with the same MUAP** (issue #149).
  Section 21.1 of `MODEL-NOTES.md` tests the two causes section 21 left open, with the MUAP keys of
  the `aidp-*` scenarios. The EMG of a run, rebuilt unit by unit with the draws of the engine, gives
  its median frequency to within 0.002 Hz. Without the cross terms between the units the TA is 0.5
  and 6.2 Hz above the soleus at 5 and 20% MVC, against 21.7 and 31.8 Hz in the runs (seeds 1 to 3):
  the firing the units of a pool share takes 21.6 to 31.8 Hz from the soleus, with 238 to 456 units
  active, and 0.1 to 13.5 Hz from the other three. The soleus with the 250 S units of the TA comes
  level with the TA (145.5 and 150.1 Hz); the TA with the positions of the soleus, or with positions
  drawn in each seed, stays 11 to 23 Hz above the soleus. With the positions drawn the medial
  gastrocnemius is lower in all nine runs and inside the spread of the people at every level, so its
  excess comes from its preset points. In people the MUAP of the TA lasts 1.20 times that of the
  triceps surae and has 0.72 times its median frequency; × 1.2 on `DUR_EMG` reproduces the first
  ratio and × 1.4 the second, and the first-order Hermite–Rodriguez curve, which the engine draws
  for half the units, lowers the spectrum at nearly the same duration (× 1.2 with it alone: 99.5 and
  107.0 Hz in the rebuilt EMG, people 96.5 and 99.8). Fitted to the 294 MUAPs of the people, the
  curves say that the TA has the shape of the triceps surae (the first order fits better in 88 and
  87% of them) and a time constant 1.42 times longer (1.26 to 1.64 with the people drawn again), so
  the authors decided × 1.4 for the TA; the clone goes into the batch of issue #152. In the four
  muscles most MUAPs of the people are of the first order, which the engine gives to half the units:
  a question left open (issue #158). `python/examples/ankle_emg_spectrum.py --muaps aidp-drawn` runs
  the positions drawn. The validity matrix has three rows more. No default changes and no result
  changes.

- **Conduction at two points, and a block in a stretch of the axon** (issue #126). The new setting
  `axonSegment` gives, per motoneuron pool, a stretch of the nerve in m from the end plate (`from`,
  `to`, on the axis of `STIMULUS_END_PLATE`) and `velocityFactor`, the velocity inside it over that
  of each axon (above 0 to 1, 1 without it). The blocked axons of `axonConductionBlock` are blocked
  only there and conduct at their own velocity elsewhere, so a stimulus below the stretch gives the
  whole M wave and one above it does not; every axon of the pool conducts at `velocityFactor` times
  its velocity inside it. A simulation first confirmed the reading of the code: the block along the
  whole axon takes the same axons out of the M wave at every point (half of the soleus pool blocked
  leaves 0.79 of the amplitude 0.12 m below the popliteal fossa and 0.81 at it, with a pulse of
  40 mA on `projectfr-h-reflex-m-wave`). With the stretch between the two points, the distal run is
  that of no block, bit for bit, and the proximal amplitude is 0.73 of the distal, against 0.90
  without a block; half the velocity in the stretch lowers the velocity between the points to 0.75
  of it (`AxonSegmentOptionTest`). In pyremoto, `Scenario.move_stimulus` moves the point of the
  stimulus along a nerve and keeps its length, and `two_point_conduction` gives, from the
  `evoked_response` at each point, the ratios proximal over distal of the amplitude, the area and
  the duration and the velocity between the points (`TwoPointConduction`). The models and scripting
  guides, in English and Portuguese, and section 27 of `MODEL-NOTES.md` explain it, with the
  criteria of conduction block and of temporal dispersion of the 2021 guideline of the EAN/PNS as
  two articles that apply it report them (the guideline itself was not read). Without the setting
  nothing changes, bit for bit, and the engine version is the same.

### Changed

- **A field of real numbers shows a decimal place on the screens of the editor** (issue #141), in
  its value and in its limits: "0.0" and "valid: 0.0 to 1.0" ("válido: de 0.0 a 1.0"), where it
  showed "0" and "valid: 0 to 1" as a field of integers does. A field of integers keeps "400" and
  "valid: 0 to 1000". A number is real when it is stored as a double; one stored as an integer
  takes only integers. Nothing saved changes.

### Fixed

- **The people of the validity matrix, measured again from the public files** (issue #142). With
  the readers above, the examples give again every number of the people of sections 11, 14, 14.2,
  15, 17, 21, 22 and 23 of `MODEL-NOTES.md`; nearly all are the same, and each section says why one
  changes. Section 11: the quartiles of the force SD at 10, 30 and 50% MVC are those of NumPy,
  [0.14, 0.17], [0.30, 0.42] and [0.48, 0.69] (the rule (n + 1)p gave [0.13, 0.17], [0.30, 0.43]
  and [0.48, 0.70]). Section 14.2: the rheobases of the people are in a ratio of 0.47, not 0.46 (the
  ratio of the rounded values). Section 15: two values rounded twice (0.21, not 0.22; −0.07, not
  −0.08) and a unit of the soleus at 10% MVC that a rounded quartile had left out. Section 21: the
  MUAPs are of 20 people, 10 per muscle, not of 10; the means of the MUAPs agree with the paper to
  0.004 Hz, not 0.003; the first 10 s move the means by up to +3.2 Hz, not +3.3. Section 22: the
  first triangle of the rat is 1.54 (1.04–2.01) times the others, in 161 series of triangles, where
  the 52 chosen before by the spikes at the start of the second rise gave 1.49 (0.95–1.68); the
  rate of the cat is the mean of the instantaneous rates, as measured, not a count; and the pairs of
  the rat reach 19 mm/s, not 12. No status of the matrix changes. In `datasets/`, the record of
  AnkleImage gives the rate of each file (10 kHz in those of A03 that carry it, and very likely in
  those of 110,001 samples, not 1 kHz), and `ankle_torque.py people` filters each file at its rate:
  the peaks of the trials change by 0.023 V at most, and nothing of section 23. The record of
  Bradford et al. says that `S07_DFMVC.csv` is at 100 Hz.
- **`Scenario.set_tract_trains` reads a CSV file that starts with a mark of byte order** (issue
  #138). A spreadsheet that saves a CSV as UTF-8 writes one at the start; read as plain UTF-8, it
  stayed in the first field, the first line failed to read as numbers and was taken for a header,
  and the first spike of a file without a header was dropped in silence. It is read now as
  `utf-8-sig`, as the editor does. No result changes.
- **The article of de Freitas and Kohn (2024) is PLOS ONE 19(4):e0302632** (issue #97). Section 21
  of `MODEL-NOTES.md`, the docstring of `emg_periodogram` and that of
  `python/examples/ankle_emg_spectrum.py` gave e0301263, an article by other authors, and 4.6.0
  went out with it. No result changes.
- **The guide says where all 57 public scenarios come from.** Its page of the public scenarios, in
  English and in Portuguese, counted 13 built for this version and left out A11 to A13 (issues #94
  and #96), so its groups added up to 54. They are 16, three more on top of configuration 24. No
  result changes.
- **`MODEL-NOTES.md` counts the 57 public scenarios.** Section 3 and the note on the gamma order
  still said 53, and section 14.1 counted the synaptic dynamics of the Ia→motoneuron rows over the
  53. Counted again over the 57: the 42 of configurations 24 to 28 have "N" in all those rows, the
  15 of the older configurations are unchanged, and every row still has `TAU` = 1500 ms and
  `VARIATION` = 11%; the 25 scenarios with an active gamma tract all carry its order in
  `tractStd`. No result changes.
- **The README of pyremoto has every public function.** `evoked_response`, `trapezoid_phases`,
  `recruitment`, `delta_f` and `to_nwb`, with the `EvokedResponse`, `Trapezoid`, `Recruitment` and
  `DeltaF` they return and the `Calibration` and `Trial` of `calibrate`, were in `__all__` and on the
  scripting page of the guide but not in `python/README.md`. It has them now: two sections, an
  evoked response on `projectfr-h-reflex-m-wave` and the recruitment and ΔF on A11 and A13, and the
  choice of outputs of the export. Their examples were run as written. No code changes.
- **`datasets/bradford2023.md` named the wrong muscle** (issue #100). It said that the fine wires
  were in the soleus and that no file gave N·m; the article puts the four fine wires in the tibialis
  anterior, just proximal to the grid (the HD-EMG files add two channels named for the soleus), and
  the maximal and isokinetic files give the torque in N·m. The record now covers the fine-wire files of all six
  people and lists the problems of the files that the comparison of section 23 met. No result
  changes.

## 4.6.0 (2026-12-16, 3:23 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25303094](https://doi.org/10.5281/zenodo.25303094).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`.

### Added

- **The spectrum of an EMG by one periodogram in pyremoto** (issue #97), the processing of
  de Freitas and Kohn (2024), who measured the median frequency of the EMG of the soleus, the two
  gastrocnemii and the tibialis anterior at 5, 10 and 20% of the maximal force. `emg_periodogram`
  passes the whole series through a zero-phase Butterworth band-pass of 20 to 1000 Hz (`order=4` by
  default, which neither the study nor its code gives) and through optional zero-phase notches
  (`notch_hz`; `DE_FREITAS_NOTCHES_HZ` holds theirs, 60 Hz and its odd harmonics up to 900 Hz), and
  estimates the spectrum of the window by one periodogram with a symmetric Hamming window, as the
  code the study published does. `Spectrum.median_frequency` takes `centred=True` for the rule of
  `medfreq` of MATLAB, which spreads the power of each frequency over half a resolution on either
  side of it; on the EMG the study published (OSF, CC BY 4.0) this gives its mean median frequency
  of every muscle and level to within 0.0005 Hz and its SD to within 0.002 Hz (apart from one SD
  the paper misprints), and the mean median frequency of the MUAPs of each muscle to within 0.003
  Hz. `MODEL-NOTES.md`, section 21, compares ReMoto with the study, and
  `python/examples/ankle_emg_spectrum.py` replicates the comparison: it runs A11 and A12 with a
  constant command at 5, 10 and 20% MVC with three MUAPs and regenerates the tables of that section.
  pyremoto is now 0.6.0.
- **The coherence between cumulative spike trains in pyremoto** (issue #95), the measure of the
  input that motor units share. `cumulative_coherence` counts the spikes of a group of units in
  bins of 1 ms (its cumulative spike train) and estimates the coherence between two groups by
  Welch's method: the active units of a muscle split at random into two equal halves, or, with
  `other=`, as many units from each of two muscles, averaged over 100 draws. The defaults are the
  processing of Negro, Yavuz and Farina (2016): windows of 1 s without overlap, and the mean of the
  band (`.mean(1, 5)`); the taper (Hann), the window, the overlap and the subtraction of the bias
  of the Fisher transform can be changed to those of another study. It returns a `Coherence`, with
  the spectrum, its Fisher transform, the level one estimate exceeds by chance, and the mean and
  the area of a band. pyremoto is now 0.5.0.
- **Spike trains made outside ReMoto as a descending command** (issue #106): the
  `tractSpikeTrains` key of the scenario settings, "DT:type" → one list of spike times in ms per
  axon, gives a descending tract trains that were measured, decomposed from an EMG or made by
  another model. They reach the synapses in place of the point process of the tract, each spike at
  the step nearest its time. The generator still runs and takes its draws, so the rest of the run
  is the same realization of the seed, and the trains, inside the scenario, enter its hash. There
  must be one train per axon, as many as the quantity of the tract; `Scenario.set_tract_trains` of
  pyremoto reads them from lists or a CSV file of lines `axon,time_ms` and sets the quantity. The
  spikes the generator fires, given back as trains, give every output of the motoneurons, the
  muscles and the joint the same, character by character; only the outputs of the tract change:
  its spikes lose the record of the reset at 0 ms (so its first interval in the summary table is
  the first between two spikes given), and its mean interval is no longer an output. The rate,
  order and modulation of a tract with trains no longer reach its synapses, but they still set how
  many numbers its generator draws, so changing them gives another realization of the rest of the
  run, as another seed would; two spikes of an axon nearer than a step reach the synapses in the
  same step.
  On the *Descending Commands* screen, the section *Imported spike trains* lists each tract that
  has them and removes them, and the number of axons of such a tract is refused unless it is that
  of its trains, since the engine refuses a scenario with another number; saving such a
  configuration is refused too. Off by default: without the key, the public scenarios give the same outputs, bit for bit.
- **Public scenario C9, `descending-command-common-input`** (issue #106): A5
  (`projectfr-descending-command`) with the 400 axons given trains made by
  `python/examples/tract_trains.py`, a gamma process of order 10 of each axon plus 5% of the spikes
  of a common Poisson source at 20 spikes/s. At seed 1, from 300 to 1000 ms, the population
  synchrony index of the soleus is 10.1 against 1.7 in A5, at the same median rate of its units
  (8.1 and 8.2 spikes/s). The public scenarios are now 49; the references of the other 48 are
  untouched.
- **A seed of the subject** (issue #123): the `subjectSeed` key of the scenario settings, a whole
  number, moves the draws that build the subject to a generator of their own: the thresholds and
  the velocities of the axons, the thresholds of the motoneurons and interneurons, the random
  positions of the motor units, the connections of the synapses, the MUAP of the Fortran and the
  velocities of the truncated Gaussian. The `seed` of the scenario keeps the descending command, the
  afferents, the disturbance of the joint and every draw during the run, so one subject with two
  seeds gives two trials of the same person, with the same tables of neurons and motor units and
  other spikes; a lesion is taken after the draws and keeps them. A protocol can go through subjects
  with `settings.subjectSeed`, and the manifest of a run, its exported provenance and
  `Run.subject_seed` of pyremoto name the seed of the subject (absent without one). Without the key
  nothing changes, bit for bit, and the engine version is the same. The inventory of the draws, which are of the subject and which of the trial, is in
  `MODEL-NOTES.md`, section 12.
- **The size of the person and the temperature of the limb** (issue #124). `Scenario.scale_nerves`
  of pyremoto multiplies the two distances of each nerve in `NERVE` (from the stimulus to the spinal
  entry and to the end plate) by a factor, or by the height or the length of the leg of a person
  over that of the subject of the scenario, and takes the distances measured in the exam in place
  of the scaled ones; it writes only to the scenario it receives. Two settings of the scenario, off
  by default, give the temperature: `skinTemperature` (°C) changes the velocity of every motor axon
  by 1.1 m/s and that of every afferent by 1.7 m/s per degree from 32 °C (Halar et al. 1980, the
  tibial motor and the sural sensory), after every draw, so the subject is the same; and
  `nerveStimulus.<nerve>.temperature` (°C), with the threshold model "node", puts the nodes of
  Ranvier of that nerve at that temperature, their rates and conductances by the Q10 of Howells et
  al. (2013), with the thresholds of the tables still those of 36 °C. Both accept 15 to 45 °C. At
  36 °C the node is the node without a temperature, bit for bit, and without the settings nothing
  changes, bit for bit, and the engine version is the same. The rules, the references and the
  choices are in `MODEL-NOTES.md`, section 13.
- **Public scenario G8, `aidp-position-task-s1-continuous`** (issue #119): the position task of
  S1 with the continuous-kinetics motoneurons (`cdMotoneuronModel` = `mnModelContinuous`) and the
  command of `aidp-position-task-s0-continuous`, 61.391 spikes/s after the rest, since in the
  program S1 has the command of S0. In five seeds, over 4 to 10 s, the mean angle was that of the
  pulse membrane (a paired difference of −0.034°, 95% interval −0.075 to +0.007), and the
  demyelination of S1 raised the standard deviation of the angle 1.59 times with this membrane
  against 1.45 times with the pulse one (their ratio 1.11, 95% interval 0.88 to 1.34;
  MODEL-NOTES.md, section 2.1). At seed 1 the mean angle is −0.188° against −0.165° in
  `aidp-position-task-s1` and its standard deviation 0.184° against 0.092°. The public scenarios
  are now 50; the references of the other 49 are untouched.
- **Public scenario G9, `aidp-position-task-s2-continuous`** (issue #119): the position task of
  S2 with the continuous-kinetics motoneurons and a command found for them by a search, 96.66
  spikes/s after the rest, the plateau that gives them the mean angle of `aidp-position-task-s2`
  at seed 1 (−0.166° against −0.162°). Carrying the ratio of the commands of the article to this
  membrane, 111.47 spikes/s, takes the foot to −1.21° in five seeds instead of −0.04°; which rule
  S2 follows is still open in issue #119. In five seeds, over 4 to 10 s, the mean angle was that
  of the pulse membrane (a paired difference of −0.026°, 95% interval −0.075 to +0.024), and S2
  raised the standard deviation of the angle 1.98 times with this membrane against 2.05 times
  with the pulse one (their ratio 0.98, 95% interval 0.89 to 1.06; MODEL-NOTES.md, section 2.1).
  At seed 1 the standard deviation of the angle is 0.262° against 0.131° in
  `aidp-position-task-s2`. The public scenarios are now 51; the references of the other 50 are
  untouched.
- **A design for `remoto sweep`** (issue #121): `--design FILE.csv` runs a table with one row per
  simulation and one column per parameter, with the address `--param` takes in the header, and an
  optional column `seed`, as simulation-based inference (issue #112) and a sensitivity analysis
  (issue #131) need. Each row runs as the scenario with its parameters and its seed would run
  alone: the SHA-256 of each output, decompressed, is that of `remoto run`. `sweep.csv` has the
  parameters as the file writes them, the seed, the engine (`engineVersion`) and the measures, in
  the order of the file; with `--keep-runs`, `run-k/` is row k as `remoto run` writes a run, with
  `manifest.json` and `config.json`. Every row is built, checked and loaded before the first one
  runs. A column holds a number: a text, a series of points or a new row of a table is not a
  column. `sweep_local(design=...)` of pyremoto takes the file or a list of dicts. In
  `projectfr-h-reflex-m-wave` (50 ms, seeds 1 to 20, three rounds, an AMD Ryzen 5 7500X3D,
  Windows 11, Java 25.0.5, 12 engine threads), twenty processes, one per seed, took 23.1 to
  23.3 s, and a design of the same twenty rows 7.7 to 7.8 s: of the 1.16 s of a simulation run on
  its own, 0.23 s are starting Java and 0.57 s loading and assembling the scenario for the first
  time, and in a design each further row costs 0.35 s. Without `--design` the sweep is that of
  before, byte for byte.
- **The amplitude and the area of an evoked response, as the reports measure them** (issue #120):
  the measures `amp`, from the baseline to the peak of the first phase of the response, and
  `area`, the area of that phase from its start to its end, in `remoto sweep --measure`, in the
  batch page of the simulator and in `evoked_response` of pyremoto (`amplitude`, `area`). They
  take the baseline, the start and the end of the first phase of `latency` and `duration`, and are
  sizes whatever the sign of the phase: on the EMG of ReMoto the first phase of the M wave and of
  the H reflex goes down, the negative phase of the clinical montage. In
  `projectfr-h-reflex-m-wave` (seed 1) the M wave has 1.03 mV from the baseline to its peak and
  1.21 mV·ms of area. A test checks that the runner and pyremoto give the same on that run, others
  the two on a triangle and a half sine of known area.
- **The recruitment of each unit in a trapezoidal contraction, in pyremoto** (issue #94), the
  measure that the decompositions of high-density EMG report. `trapezoid_phases` reads the rise,
  the plateau and the fall from a target or a force, and `recruitment` gives, for each unit, the
  force at its first spike on the rise (its recruitment threshold) and at its last on the fall,
  the rate of its first three intervals, its rate on the plateau and the slope of its rate against
  the force on the rise; a unit whose first spike falls on the plateau has no threshold and is
  counted apart. `Recruitment.summary()` adds the quartiles and the line of the rate on the
  plateau against the threshold.
- **Public scenarios A11 and A12, `recruitment-ta-trapezoid` and `recruitment-triceps-trapezoid`**
  (issue #94): the trapezoidal contraction of those recordings, in the tibialis anterior and in the
  triceps surae. The rate of the 400 axons of the tract starts at a base at which the pool is
  silent (62.5 and 40 spikes/s) and rises to the rate that gives 30% of the maximal torque of the
  model with a constant command (159.8 and 117.9 spikes/s), with ramps of 6 s (5% of the maximal
  torque per second, as in the recordings of the tibialis anterior) and of 5 s (as in those of the
  triceps surae), a plateau of the same length and a second of rest at each end. At seed 1 the
  median recruitment threshold is 5.9% of the maximal torque in the tibialis anterior and 5.1 to
  5.6% in the three muscles of the triceps surae. The level is a column of a design of
  `remoto sweep`. The public scenarios are now 53; the references of the other 51 are untouched.
- **Global sensitivity analysis in pyremoto** (issue #131), with numpy alone. `pyremoto.sensitivity`
  builds the designs and computes the indices of the screening of Morris (1991; `morris_design` and
  `morris`: the mean, the mean of the absolute values and the standard deviation of the elementary
  effects) and of Sobol (`sobol_design` and `sobol`: the first-order index of Saltelli et al., 2010,
  and the total one of Jansen, 1999, with bootstrap intervals). The rows of a design go to
  `sweep_local(design=...)`; in the Sobol design the seed of each run is one more factor, whose total
  index is the share of the variance that comes from the draws of the run. Tests check the indices
  against the Ishigami function. `python/examples/disease_sensitivity.py` is the study of the issue,
  five parameters of a neuropathy against the M waves of the soleus and the tibialis anterior and the
  H reflex of the soleus, and section 16 of `MODEL-NOTES.md` its result: the latencies see the mean
  velocity and the loss, the size of the responses the reinnervation first, the conduction block
  little (a total index of 0.10 at most) and the seed of the run almost nothing (0.05, in the
  duration of the H reflex).
- **ΔF of each unit in a triangular contraction, in pyremoto** (issue #96), the paired-unit
  estimate of the persistent inward currents (Gorassini et al., 2002). `delta_f` smooths the
  instantaneous rate of each unit by a polynomial of degree 5 (or a Hanning window of 2 s) and
  takes, for each test unit, the rate of each control unit at its recruitment minus the rate at its
  derecruitment, over the pairs that meet the criteria of Orssatto et al. (2021): the test unit
  recruited 1 s or more after the control, a correlation of 0.7 or more between the two rates, and
  a control that still speeds up by more than 0.5 spikes/s. `DeltaF` keeps every pair, the mean of
  each test unit and the rates at recruitment, at derecruitment and at the peak; every criterion is
  an argument. On a control whose rate follows a triangle exactly, the polynomial overestimates ΔF
  by 0.35 spikes/s.
- **Public scenario A13, `delta-f-ta-triangle`** (issue #96): the triangular contraction with which
  ΔF is measured in people, the torque rising to 20% of the maximal one in 10 s and coming back
  down in 10 s, in the tibialis anterior of A11. The rate of the tract follows a series through
  the calibration of A11, so that the torque, not the rate, is the triangle. At seed 1 the torque
  peaks at 19.7% of the maximal one and stays within 1.2 points of the triangle, and the median ΔF
  of the 74 units that have one is −0.14 spikes/s, where the young adults of the open dataset
  OSF 3maut have 4.2. The public scenarios are now 54; the references of the other 53 are
  untouched.
- **Simulation-based inference in pyremoto** (issue #112), with numpy alone. `pyremoto.inference`
  trains a surrogate of ReMoto (`fit_surrogate`: a multilayer perceptron on the logarithm of the
  measures, trained by Adam, with its error measured on runs it did not train on) and gives the
  posterior of the parameters for the measures of an exam (`Bank.posterior`: a bank of draws of a
  uniform prior reweighted by a normal likelihood on the logarithm of each measure, whose variance
  is that of the exam plus the error of the surrogate). `prior_design` draws the rows for
  `sweep_local(design=...)`, `add_noise` gives a measure the noise of an exam, and `recovery` is the
  recovery test: the coverage of the central intervals against a binomial band, the contraction and
  the error of each parameter. `python/examples/disease_inference.py` is the study of the issue: the
  five parameters of a neuropathy of issue #131, 2,000 runs to train and 400 to test in each exam
  of the ankle, the latencies and amplitudes of the M waves and the latency of the H reflex with the
  test-retest noise of Kong, Lesser and Gozani (2009). Section 18 of `MODEL-NOTES.md` is its
  result: the intervals are right for all five parameters; the mean velocity is recovered
  (contraction 0.88), the reinnervation in part (0.60) and the loss less (0.36); the spread of the
  velocities and the block are not (0.04).
- **Unequal reinnervation** (issue #122): `reinnervationRule`, per pool, is `"uniform"` (the
  default, the rule of #91) or `"neighbors"`, the rule of the model of motor unit loss and
  collateral reinnervation of Sleutjes et al. (2023): the fibers of each lost unit go to eight units
  that stay, drawn at random and ranked from the largest to the smallest, which take 0.35, 0.35,
  0.1, 0.1, 0.03, 0.03, 0.02 and 0.02 of them. The fibers adopted in all are those of the uniform
  rule, also with fewer than eight units that stay, and the draws come from a generator of the
  subject of their own, so no other draw changes; without the key, or with `"uniform"`, the public
  scenarios are the same, bit for bit. The editor has the choice next to the reinnervated fraction.
  `python/examples/reinnervation_sizes.py` measures the sizes of the units that stay, and section
  19 of `MODEL-NOTES.md` gives them: in the soleus, with 10% lost, 42% of the units that stay adopt
  nothing and the largest grows 4 to 9 times; with 75% lost the factors go from 3.6 to 32 (with the
  fraction 0.65), where the uniform rule gives 14.5 to every unit, and the units smaller than the
  median of the healthy pool are 19% of those that stay, against 10%.
- **The F wave, as an option** (engine `fw1`, issue #125): `recurrentDischarge`, per pool, is the
  probability that an antidromic invasion of a soma sends a discharge back down the axon. The
  discharge leaves the soma 1 ms after the invasion and goes down as a spike of the soma does, with
  the same collisions, so it reaches the muscle after twice the way to the spinal cord, collides
  with the next volley of a train faster than the way back, and a soma that the reflex fired before
  the volley arrived is not invaded and gives no F wave. Each invasion draws on its own, with the
  same probability in every motoneuron of the pool, as about 1% of the motoneurons activated
  antidromically discharge again whatever their excitability or conduction (Kimura et al., 1984);
  each motoneuron draws from a generator of its own, so no other draw changes. Without the key, or
  with 0, every output is the one of `rate1`, bit for bit (the 55 public scenarios and
  `FWaveAbsenceTest`), so runs of the two versions without the key can be compared although the
  string differs. The editor has the probability in a part of its own, *F wave*, on the screen of
  the motoneurons. `python/examples/f_waves.py` measures the F waves of the soleus and of the
  tibialis anterior, and section 20 of `MODEL-NOTES.md` gives them: in the
  tibialis anterior, with 0.01, the share of the literature, the minimum latency (29.90 ms), the
  amplitude (76 µV) and the F/M reproduce those of people, and the persistence is above that of
  Fisher (1978; 0.70 against 0.32, from 20 µV) and below that of Liu et al. (2020; 0.20 against
  0.417, from 0.1 mV). In the soleus the reflex fires 831 to 835 of the 900 somas before the
  antidromic volley reaches them, so they are not invaded and the F wave has one to three units:
  the persistence of people (0.86) asks for 0.03, and the amplitude stays at 121 to 161 µV at
  every probability, against 370.
- **Public scenarios G10 to G12, the force task of S0, S1 and S2 with the continuous membrane**
  (issue #137): `aidp-force-task-s0-continuous`, `-s1-continuous` and `-s2-continuous` are the
  three force tasks with the continuous-kinetics motoneurons and the plateau of the command found
  for this membrane in issue #81, 180.5 spikes/s after the rest instead of 250. It is the same in
  the three, as the three force tasks of the program have the same command. With the random
  positions of the units it still gives the torque of `aidp-force-task-s0`: −83.27 N·m against
  −83.04 at seed 1, and 1.002 times it in five seeds. In five seeds, over 4 to 10 s, the membrane
  keeps the effect of each subject on the mean torque (S2/S0 is 0.483 against 0.484 with pulses,
  their ratio 0.999, 95% interval 0.996 to 1.002) and does not change the variability of the torque
  (in S0 a standard deviation of 0.180 against 0.185 N·m), while the soleus fires at 50 spikes/s
  instead of 31 (MODEL-NOTES.md, section 2.1). In S2, with either membrane and so also in
  `aidp-force-task-s2`, the conduction block leaves the gastrocnemii almost silent: at this command
  their recruitment stops just above the 65% of the pool that the block cuts. At 0.025 ms, in
  three seeds, the mean torque of the copies moves by under 0.2% and the rest within the spread
  between seeds. The public scenarios are now 57; the references of the other 54 are untouched.

## 4.5.0 (2026-12-14, 9:53 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25192849](https://doi.org/10.5281/zenodo.25192849).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`.

### Results changed

- **The six ReMoto_AIDP scenarios place their motor units at random** (`aidp-*`, issue #85). They
  set `muDistribution` to 2, the uniform draw over the cross-section of each muscle that
  `MUSpatialDistribution` "random" gives in the six `.rmto` files, instead of the default, the
  positions of the database (`MU_POSITION`). Those positions ignore the thickness of the muscle, so
  the 18.4 mm that the entry on the six scenarios below gave the four muscles did not reach the EMG
  until now. The positions are drawn from the main random sequence when the run is built, so every
  draw after them moves and each output of the six is another realization: the force task and the
  angle of the position task move only by that. Ten seeds of the position task, before and after
  (window 4 to 10 s, the engine of `c90c30f`; S2 with the command of the article, as in the next
  entry): the mean frequency of the EMG of the soleus goes from 132.5 to 126.9 Hz in S0, 154.5 to
  148.0 in S1 and 165.2 to 154.2 in S2, against 122.6, 146.6 and 145.3 in Table 4 of the article;
  the median from 119.4 to 115.5, 147.0 to 140.9 and 157.5 to 146.5, against 112.8, 141.4 and
  138.1; the RMS from 28.3 to 27.0 µV, 23.6 to 22.4 and 42.6 to 45.0. The SD of the angle stays
  within the spread of the seeds: 0.066° to 0.060°, 0.095° to 0.094° and 0.121° to 0.124°. The
  code does not change, so the engine version stays. The references of `PublicScenariosTest` of the
  six are regenerated; the other 41 public scenarios are untouched.
- **S2 of the position task gets the command of the article** (`aidp-position-task-s2`, issue
  #85). After the rest its descending command goes to 131.6 spikes/s, an interval of 7.6 ms, the
  command the article of 2022 reports for S2, instead of the 13.8 ms that `PositionTask.f90` gives
  the three subjects and that the entry on the six scenarios below kept. With 13.8 ms every unit
  the command recruits is among the 65% blocked: at seed 1, 232 somas of the soleus fire, the
  highest index 343 of the 585 blocked, no spike reaches a muscle, the angle stays at 0.740° and
  the EMG is zero, so the scenario could give neither Table 4 nor figure 11 of the article. With
  7.6 ms, at seed 1, 646 somas of the soleus fire and 67 reach the muscle; the mean angle is
  −0.087° and its SD 0.111°, against 0.066° in S0 (window 4 to 10 s, low-pass of 20 Hz, the engine
  of `c90c30f`). Only the command after 2000 ms changes, so the reference of `PublicScenariosTest`,
  which simulates 40 ms, stays. The name stays, and the other 45 public scenarios are untouched.
- **A descending tract whose rate goes negative no longer fires at 2 kHz** (engine `rate1`, issue
  #101). With `MOD_TYPE` "rate", the rate of a tract is `1000 / MEAN` (the plateau, in Hz) plus its
  signal, and the interval is the reciprocal. As in the original, the reciprocal was also taken when
  the sum went below zero, a negative interval that the 0.5 ms floor turned into 2 kHz. A negative
  rate now gets the interval of a rate of zero, 2000 ms, which the original already gave to a rate
  within one step of zero. One fibre, a plateau of 20 Hz, a sine of 20 Hz, 1 s at 0.05 ms, one seed:
  681 spikes before with an amplitude of 40 Hz, about 25 now; with 10 Hz, whose sum never goes
  negative, 25 before and after. No public scenario reaches a negative rate (the sines of
  `remoto-34`, `-36`, `-41` and `-42` stay above 36 Hz), so no reference changed.
- **The persistent sodium of the continuous-kinetics membrane runs along the pool** (engine `gnp1`,
  issue #79). Its maximal conductance went from 0.43 to 0.67 mS/cm² in each type of motoneuron:
  from the first to the last S, then again in the FR and in the FF, so the largest S had 0.67 and
  the smallest FR, with the same soma, 0.43. The source the membrane transcribes grades it along
  the whole pool, and so does the default now: 0.43 at the first motoneuron of the pool and 0.67 at
  the last, linear in the position. In the soleus of 800 S, 50 FR and 50 FF, the S go from 0.43 to
  0.643, the FR from 0.644 to 0.657 and the FF from 0.657 to 0.67. Only the continuous membrane
  reads it, and of the public scenarios only `bistability-spasticity` has it. At 8 s, seed 17,
  step 0.05 ms:

  | `gammaCa` | units at the first peak | at the trough | after the command | force in the last second |
  |---|---|---|---|---|
  | 0.3 (as stored), before | 811 | 326 | 310 | 346.5 N |
  | 0.3 (as stored), `gnp1` | 811 | 325 | 310 | 346.5 N |
  | 0.05, before and `gnp1` | 274 | 0 | 0 | 0 |

  With 0.05 the last spike moved from 3419.6 to 3419.8 ms. The effect is small here, and why is a
  hypothesis not tested: the units that sustain the discharge are the smallest S, where the
  conductance changed by about 2%, and the FR and the FF, which gained about 18% on average, hardly
  fire in this scenario (11 FR at the peaks, no FF). Writing the old ends in the settings
  (`persistentSodium`, 0.43 to 0.67 for each of `SOL:S`, `SOL:FR` and `SOL:FF`) gives the results
  of before, bit for bit.
- **The six scenarios of ReMoto_AIDP take the parameters and the mechanisms of the program**
  (`aidp-force-task-s0` to `-s2` and `aidp-position-task-s0` to `-s2`, issue #85). They had the
  design of the experiments, the velocity ranges and the block of the program, and the rest from
  configuration 24. They now have what the six `.rmto` files of ReMoto_AIDP give and a scenario
  can hold. The Ia→MN gain is 0.1 µS in the force task and 0.3 µS in the position one, against
  0.6. The tibialis anterior gets no Ia of its own, as in the program. The connectivities of the Ia
  of the two gastrocnemii to the FR units of the medial one were swapped in configuration 24 and
  are now 80% and 15%. The twitches, the MUAP factors of Table 6 of the dissertation of Cardoso de
  Oliveira (2021) in the four muscles, the mass and the tendon of the Hill muscles, and a
  thickness of 18.4 mm in the four muscles also come from the program. The velocities are drawn
  from the truncated Gaussian of each subject. The activation is that of Raikova, with the
  saturation of the program, and the MUAP is that of the Fortran. The order of the command is 10
  in the rest and 1 or 7 afterwards. The load of the position task is 1.2 N·m, the 10% of the
  12 N·m of the program, against 7.9 N·m. Where the article and the program differ and the authors
  have not answered, the program decides: the force task stays the maximum voluntary contraction,
  and the position task keeps a command of 13.8 ms in S2. The names stay, and the other 40 public
  scenarios give the same outputs, bit for bit. What the code does differently and no scenario
  can change is in issue #85: the gravity of the foot (about 0.66 N·m at 5° in the program, none
  here) and the initial length of the muscle. The equation of the acceleration of the muscle is
  now an option, which the six leave off (see "Added").

### Added

- **The acceleration of the Hill muscle of ReMoto_AIDP, as an option** (issue #118): the
  `hillAcceleration` key of the scenario settings, "nucleus" → `"fortran"`, gives the Hill muscle of
  that nucleus the acceleration of `MuscleHill.f90`, `(F_T − F·cos α)/(m·cos α)`, in place of that
  of the original, `(F_T·cos α − F·cos² α)/m`, which is cos² α times it. The static equilibrium is
  the same; the effective inertia is `m·cos α` against `m/cos α`. It is the one difference with the
  Fortran left in the code after issue #85 that moves the dynamics of the muscle. Off by default:
  without the key, or with `"remoto"`, the public scenarios give the same outputs, bit for bit.
  Measured on ten seeds, it moves neither the peak of the torque of the maximum voluntary
  contraction nor the ratios of the SD of the angle of the position task beyond the noise of the
  seeds, so the six ReMoto_AIDP scenarios leave it off.
- **A unified search** in the top bar of the site and of the simulator: one box that searches the
  pages of the site, the user manual (each result opens the PDF at its page), the screens and
  fields of the editor, the public scenarios and the operations of the API (each opens in the
  Swagger UI). It matches the start of words, without accents or case, and a word typed with a slip
  stands for the closest ones. The search runs in the browser, on an index of each language that
  the release builds (`scripts/search-index.mjs`, from `SearchSourcesExportTest` and the sections
  of the manual), so it describes the version online. `/` or Ctrl+K puts the cursor in the box.
- **The persistent sodium of the continuous-kinetics membrane, per type of motoneuron** (issue #79):
  the field *Soma persistent sodium conductance* (mS/cm², "from" and "to") on the *Motoneurons*
  screen, shown only with that membrane, and the `persistentSodium` key of the scenario settings
  ("nucleus:type" → `from`, `to`), which `--param` reaches as
  `settings.persistentSodium.SOL:S.from`. The engine had the range fixed in the code. Without the
  key, the default runs along the pool (see *Results changed*), and the screen shows the values of
  each type, those of where it starts and ends in the pool; the key is written only for a type
  whose values were changed, so a pool that changes size keeps the default along the new pool.
- **The activation potential of the slow potassium of the continuous-kinetics membrane, per type of
  motoneuron** (issue #90): the field *Slow potassium activation potential* (mV, "from" and "to")
  on the *Motoneurons* screen, shown only with that membrane, and the `slowPotassiumActivation` key
  of the scenario settings ("nucleus:type" → `from`, `to`), which `--param` reaches as
  `settings.slowPotassiumActivation.SOL:FF.from`. It is the potential, measured from rest, at which
  the opening rate of the gate of the slow potassium, the conductance behind the
  afterhyperpolarization, is half its maximum; the engine had it fixed in the code at 55 mV.
  Without the key it is 55 in every type and the results are the same, bit for bit; the engine
  version does not change. Only the potential is editable: the slope of the rate (4 mV) and the
  closing rate stay as they were.
- **The loss of motoneurons** (issue #80): the *Loss of motoneurons* part of the *Motoneurons*
  screen and the `motoneuronLoss` key of the scenario settings ("nucleus" → the lost fraction, from
  0 to 1), which `--param` reaches as `settings.motoneuronLoss.SOL`. The fraction is counted from
  the largest motoneuron down, the last FF first. A lost motoneuron is built like the others, with
  the same random draws, so the units that stay are the same, and it is not updated: it never fires,
  at the soma or at the axon, so it makes no force and no EMG, excites no Renshaw cell and does not
  answer the stimulus of the nerve. It is not the conduction block, which counts from the slowest
  axon and keeps the soma firing. Without the key nothing is lost, and the 46 public scenarios give
  the same outputs, bit for bit.
- **Reinnervation after the loss of motoneurons** (issue #91): the field *Reinnervated fraction of
  the fibers of the lost motoneurons* in the *Loss of motoneurons* part of the *Motoneurons* screen
  and the `reinnervation` key of the scenario settings ("nucleus" → the fraction, from 0 to 1),
  which `--param` reaches as `settings.reinnervation.SOL`. The units that stay adopt that fraction
  of the fibers of the lost ones, all in the same proportion: the twitch and the MUAP of every unit
  that stays are multiplied by the same factor, 1 + fraction × (maximum force of the lost units) /
  (maximum force of the units that stay), so with 1 the pool recovers the maximum force of the whole
  pool. The maximum force of a unit is the one its muscle model sums: the peak of the twitch times
  the twitch–tetanus ratio, those of Raikova in the Raikova muscle and in the Hill muscle with the
  activation of Raikova. The contraction time, the half-relaxation time and the duration of the
  MUAP do not change, and the maximum by which the muscles normalize stays that of the whole muscle.
  The table of the motor units shows the twitch and the MUAP with the factor. It does nothing
  without a loss, and without the key the results are the same, bit for bit; the engine version
  does not change. It does not represent the grouping of fiber types, the change of type of the
  adopted fibers, nor a share that depends on the size of the unit.
- **Presynaptic inhibition of the afferent terminals** (issue #92): the part *Presynaptic inhibition
  of the afferent terminals* of the *Synapses - connections* screen and the `presynapticInhibition`
  key of the scenario settings ("type>pool", such as `"Ia>SOL"` → `source`, `gain`, `latency`,
  `tau`), which `--param` reaches as `settings.presynapticInhibition.Ia>SOL.gain`. The spikes of the
  source group (`"TA:Ia"`, `"DT:CM_flex"`, `"IN_flex:IaIn"`) scale down the transmitter that the
  terminals of that type of afferent release on the motoneurons of that pool: each spike arrives
  after the latency and adds gain / n (n neurons in the source) to an inhibition that decays with
  the time constant, and each pulse of transmitter is multiplied by max(0, 1 − inhibition) at its
  start. It is a gain on the release, without the depolarization of the afferent; the synaptic
  depression, when on, counts the whole release, so the two act side by side. Without the key, or
  with a gain of 0, the results are the same, bit for bit; the engine version does not change.
- **The latency and the duration of an evoked response** (issue #104): the functions `latency` and
  `duration` of `--measure` (`remoto sweep`, `sweep_local` and the batches of the site) and
  `evoked_response` in `pyremoto`, with the definitions of the CMAP in Cardoso de Oliveira et al.
  (2022): the latency from the stimulus to the moment the response leaves the baseline, the
  duration from that moment to the first crossing of the baseline after the first peak. The
  baseline is the mean of the series before the stimulus, a fourth argument of the measure
  (`latency(emg-bruto-SOL,28,50,5)`; without it, the start of the window), and the response
  begins at 5 % of its largest excursion in the window, which `fraction` changes in Python. In
  `projectfr-h-reflex-m-wave` (seed 1, raw soleus EMG, pulse at 5 ms) the M wave has a latency of
  4.47 ms and a first phase of 2.22 ms, and the H reflex 28.91 ms and 2.70 ms. Measures only: no
  result changes.
- **The modulation of the persistent currents of a pool** (issue #108): the part *Modulation of the
  persistent currents* of the *Motoneurons* screen and the `persistentModulation` key of the scenario
  settings ("nucleus" → a factor, 0 or more), which `--param` reaches as
  `settings.persistentModulation.SOL`. One factor scales together the persistent currents of every
  motoneuron of the pool, as the serotonin and the noradrenaline of the brainstem do: the gain of
  the calcium current of the dendrite (with the neuromodulation level of all the pools) and, in the
  continuous kinetics, the persistent sodium of the soma. With the pulse membrane and a
  neuromodulation level of 0, as in the scenarios of the original database, it changes nothing. On
  two motoneurons of `bistability-spasticity` in isolation (units 1 and 600, a triangular ramp of
  current from 0 to 30 nA and back in 10 s), the paired-unit ΔF of Gorassini et al. (2002) is
  −0.2 spikes/s with the factor at 0, 0.4 at 0.5, 6.9 at 0.75 and 12.7 at 1; in the scenario itself
  the firing that outlasts the command appears between 0.75 and 1 (section 10 of `MODEL-NOTES.md`).
  Without the key the factor is 1 and the results are the same, bit for bit; the engine version does
  not change.
- **The loss of afferent fibers** (issue #107): the part *Loss of fibers* of the *Sensory Fibers*
  screen and the `afferentLoss` key of the scenario settings ("nucleus:type" of an afferent → the
  lost fraction, from 0 to 1), which `--param` reaches as `settings.afferentLoss.SOL:Ia`. The
  fraction is counted from the largest fiber of the type down, the fastest and the one of lowest
  threshold in the gradients of the original, the first a pulse on the nerve fires. A lost fiber is
  built and updated like the others, so the fibers that stay draw the same random numbers, and its
  spikes reach neither the synapses nor the results: it fires neither from its receptor nor from the
  stimulus. A slower conduction was already there, in the axon conduction velocity of the same
  screen. Without the key nothing is lost and the results are the same, bit for bit; the engine
  version does not change.
- **The public scenario `h-reflex-afferent-loss`** (B9, issue #107): the H reflex of
  `projectfr-h-reflex-m-wave` at 14 mA instead of 12, with 20% of the 400 Ia afferents of the soleus
  lost. With the loss going 0, 0.1, 0.2, 0.3 and 0.4 (`remoto sweep` with `--param
  settings.afferentLoss.SOL:Ia`), the H reflex is 3.31, 2.72, 1.11, 0.08 and 0 mV peak to peak
  (EMG of the soleus from 28 to 50 ms) and the M wave 5.47 mV in all five (from 5 to 28 ms). The
  public scenarios are now 47.
- **The public scenario `aidp-position-task-s0-continuous`** (G7, issue #81): the position task of
  S0 with the continuous-kinetics motoneurons (`cdMotoneuronModel` = `mnModelContinuous`) and the
  descending command recalibrated for them. With the command of the program, 72.46 spikes/s after
  the rest, that membrane gives more force and the mean angle goes to −0.93° instead of −0.11°; at
  61.4 spikes/s, found by a search on one seed, it was −0.139° at seed 1. In five seeds, over 4 to
  10 s and with the motor units in their preset positions, the mean angle was that of the pulse
  membrane (a paired difference of −0.007°, 95% interval −0.036 to +0.023) and its standard
  deviation 1.8 times as large (0.121° against 0.068°), which held at 0.025 ms (MODEL-NOTES.md,
  section 2.1). The scenario places the units at random, as the six `aidp-*` do since `d526d4c`: at
  seed 1 the mean angle is −0.126° against −0.120° in `aidp-position-task-s0` and its standard
  deviation 0.131° against 0.058°. The other scenarios are untouched; the public scenarios are now
  48.
- **Conduction velocities drawn from a truncated Gaussian** (issue #86): the
  `axonVelocityDistribution` key of the scenario settings, "nucleus" (a motoneuron pool) or
  "nucleus:type" (an afferent) → `mean`, `sd`, `min` and `max` (m/s), which `--param` reaches as
  `settings.axonVelocityDistribution.SOL.mean`. It is the draw of ReMoto_AIDP, the Fortran version
  for demyelinating diseases: each value is the mean plus the deviation times the sum of twelve
  uniforms minus six, values outside (`min`, `max`) are drawn again, and the sorted values go by the
  index, the slowest to the first S unit, so the conduction block still counts from the slowest
  axon. The generator has a seed of its own, as there: the velocities do not change with the seed
  of the scenario, and drawing them changes no other number. Without the key, the velocities of
  the original, linear along each type, and the 46 public scenarios give the same outputs, bit for
  bit. Part of issue #85, which brings the `aidp-*` scenarios closer to the published study.
- **The order of the gamma process of a tract over time** (issue #89): the `tractOrderSeries` key
  of the scenario settings, "DT:type" → a list of pairs [time (ms), order]. Each order holds from
  its time until the next, and the order of `tractStd` before the first; the threshold of each
  spike is drawn with the order of the instant the fibre fires, as in ReMoto_AIDP, whose command
  has order 10 in the first 2 s and 1 (force) or 7 (position) afterwards. Outside the gamma process
  it has no effect. Without the key, the order of `tractStd` for the whole run, and the 46 public
  scenarios give the same outputs, bit for bit. Part of issue #85.
- **The twitch of Raikova as the activation of the Hill muscle** (issue #88): the `hillActivation`
  key of the scenario settings, "nucleus" → `"raikova"`, the activation of ReMoto_AIDP, whose six
  scenarios of the study use it. Each spike adds the twitch of Raikova and Aladjov of the unit,
  `p·d^m·e^(−k·d)`, which peaks at 1 at the contraction time, while it is under 10 half
  relaxations; the sum goes through the saturation with the b of Raikova, and the activation of
  each type is the sum of the saturations times peak times twitch–tetanus ratio of Raikova, over
  the same sum of every unit. Outside the Hill muscle it has no effect. In a run of 1500 ms of
  `aidp-force-task-s0` on one machine it took 154 s, against 140 s without it. Without the key, or
  with `"socds"`, the activation of the original, and the 46 public scenarios give the same
  outputs, bit for bit. Part of issue #85.
- **The MUAP of the Fortran ReMoto** (issue #87): the `muapModel` key of the scenario settings,
  "nucleus" → `"fortran"`. Its curves of Hermite-Rodriguez are not normalized to the peak
  (`1.19·A·t·exp(−(t/λ)²)/λ` and `0.69·A·(1 − 2(t/λ)²)·exp(−(t/λ)²)`, peaks of 0.51·A and 0.69·A,
  against A in the original), the curve of each unit is drawn, and the amplitude and the duration
  of each unit get 5% of Gaussian dispersion, as in `MotorUnit.f90` of ReMoto_AIDP. The MUAP factors
  calibrated in the dissertation of Cardoso de Oliveira (2021) are for this MUAP. The draws come
  from a generator of their own, derived from the seed of the scenario, so they change the EMG and
  no spike or force. Without the key, or with `"remoto"`, the MUAP of the original, and the 46
  public scenarios give the same outputs, bit for bit. Part of issue #85.
- **The saturation of Raikova in the stored twitch**: the `motorUnitRaikova` key takes, after the
  six numbers of the twitch, four more, the b of the saturation and the twitch–tetanus ratio of
  Raikova from the first to the last unit of the type. They had no place in the scenario and came
  from constants of the code by muscle and type. ReMoto_AIDP gives the gastrocnemii those of the
  tibialis anterior (in the FF units, b 0.25 and ratio 8.04, against 1.1 to 1.0 and 2.0 to 2.2
  here), and its scenarios need to carry them. The four are written only for a type whose
  saturation was changed, or that had them stored; a key with six numbers reads as before, and the
  46 public scenarios give the same outputs, bit for bit. Part of issue #85.
- **The spectrum of the EMG and the synchrony of the units in pyremoto** (issues #83 and #84), the
  measures of the force task of Cardoso de Oliveira et al. (2022), the study of the `aidp-*`
  scenarios. `emg_spectrum` estimates the power spectrum of an EMG in a window by Welch's method and
  returns a `Spectrum`, whose `mean_frequency()` (MNF, Σ f·P ÷ Σ P) and `median_frequency()` (MDF,
  where the power summed from below reaches half) take an optional band; its defaults are the
  processing of that study (a zero-phase 1st-order Butterworth band-pass of 10 to 500 Hz on the
  whole series, a Hamming window, segments of 1 s shared by half). `population_synchrony` is the
  population synchrony index (PSI) of Yao, Fuglevand and Enoka (2000), as that article defines it:
  the spikes of all the active units counted in bins of 1 ms, and the pairs of spikes in the same
  bin against those of independent units, from the Poisson distribution of the same mean. It takes
  the spikes as `discharge_statistics` does and returns a `Synchrony`, with the index and its
  parts. The chapter on analysis in Python has the recipe, on a run of `aidp-force-task-s0`.
  pyremoto is now 0.4.0.

## 4.4.0 (2026-12-12, 5:26 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25136385](https://doi.org/10.5281/zenodo.25136385).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1`.

### Results changed

- **The synapses from the descending tracts to the Renshaw cells are built when they are on**
  (engine `trc1`, issue #78). Every scenario has six lines of them in the table of synapses
  (`TR CM-IN RC`, `TR RBE-IN RC` and `TR RBI-IN RC`, of the extensors and of the flexors), and the
  engine never read them: `SynapsesFactory` gave the Renshaw cells only the motoneurons of their pool
  and their own noise, so turning a line on changed nothing, and nothing said so. A line that is on
  is now built like the tracts over the other interneurons. **No public scenario changes:** the six
  lines are off in all of them, and the new loop draws a random number only for a line that is on
  and connects at least 1% of the cells, so a scenario with them off draws the same numbers as
  before; no golden master was regenerated. Only a scenario that turns one on gets another result.
  The values of the lines (gmax 600 nS and E +70 mV for CM and RBE, 500 nS and −16 mV for RBI, 75%
  connectivity) are those of the original table and are **provisional**, not yet validated; the
  screen *Synapses - connections* says so, and the figure of pathways now draws the six lines.

### Added

- **A user manual in PDF, in Portuguese and in English** (`docs/downloads/ReMoto-manual-pt.pdf` and
  `ReMoto-manual-en.pdf`, about 145 pages each). It is written for someone who wants to run any
  simulation ReMoto offers and analyze it, in the browser or on the command line: the screens, the
  editor, how to set up each kind of simulation, repetitions with several seeds, the public
  scenarios, the command line and pyremoto step by step, the REST API, the result files, analysis
  recipes in Python, reproducibility, the models, a teaching guide, the scenario file, common
  problems and a glossary. The Python recipes were run and print the numbers quoted. The site links
  the manual of its language from the footer of every page, from the side menu and from the top of
  the quick guide. It is built by `scripts/docs-pdf.py` (see `RELEASING.md`).
- **A link to the Gemini Notebook of ReMoto**, in the footer of every page, in the side menu and at
  the top of the quick guide. It opens on Google and asks for a Google account.

### Fixed

- **The Import of My simulations takes the folder of `remoto run` zipped as it is.** That folder
  keeps each result as `results/*.csv.gz`, and the import only counted `results/*.csv`, the form
  the Export writes, so the folder was refused with "the simulation has no results", which did not
  say why. A result now comes in either form; a compressed one counts against the 2 GB limit by
  what it unpacks to. The run may be at the top of the .zip or inside folders, which is what zipping
  a folder gives, with either path separator (Compress-Archive of Windows PowerShell writes
  backslashes), and the entries macOS adds are skipped. A .zip with more than one run in it, such as
  the export of a whole area, is refused with a message of its own instead of importing the first.
  No result changes.

### Changed

- **The side menu of the site ends the documentation with the manual and the notebook**, above the
  line, and below it keeps only the places of the top bar (Simulator, API, GitHub).
- **The footer of the home page no longer links the parent repository.** The text of the page still
  does, where it tells where the models of version 4 came from.

## 4.3.1 (2026-12-11, 4:39 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1`.

### Added

- **Batches of repetitions on the web and in the API** (issue #76). A scenario can run N times,
  with its seed plus 0, 1, ..., N − 1, the rule of `remoto sweep --seeds`: from a run, with
  **Several seeds**, or from the editor, with the **Repetitions** field beside **Run this
  scenario**. Each repetition is an ordinary run, in the queue in turns with the other areas, with
  its seed and the id of its batch in the manifest (`batchId`, absent for a run on its own); the
  batch goes in whole or not at all, and `remoto.simulation.max-repetitions` (20 by default) caps it.
  The page of a batch summarizes chosen measures across the finished runs (n, mean, standard
  deviation, standard error, 95% confidence interval of the mean with Student's t), written as in
  `--measure` and read from the stored outputs, so they can be changed without running again; the
  summary and the value of each run download as CSV with a provenance block. The API has
  `POST /api/batches`, `GET /api/batches/{id}`, `/summary`, `/summary.csv` and `/runs.csv`, and
  `pyremoto.Client` has `run_batch`, `submit_batch`, `wait_batch` and `batch_summary`. The summary
  is computed by the same code as `sweep-summary.csv` (`SampleStats` and `StudentT`, moved to
  `remoto-core`, and `Sweep.evaluate`), and `BatchIntegrationTest` checks that a batch of three seeds
  gives, line by line, the summary of the sweep for the same seeds and measures. No result changes.

### Changed

- **The editor dims every field that the continuous-kinetics membrane does not read, and says
  why.** With that membrane chosen for the motoneurons, it dimmed only the two thresholds of the
  Motoneurons screen. It now also dims:
  - on the same screen, the two constants that spread those thresholds from cell to cell;
  - on the Conductances screen, for the S, FR and FF motoneurons, the time-to-peak and the alpha
    and beta of the five channels, whose gates have rates of their own in that membrane;
  - the equilibrium potential of the slow potassium (gKQ), since both potassium currents use the
    one of the fast potassium (gKN).

  The channels of the interneurons, always on the pulse membrane, are not dimmed. Each note now
  ends with the reason the field has no effect, and the note shown while a model choice is
  changed and not yet saved reads "Once you save, the fields the new model does not use will be
  dimmed", on one line. `IdleFieldsTest` checks each new mark against the engine: changing the
  field leaves the outputs as they were under the continuous membrane and changes them under the
  pulse one. No result changes.
- **The editor dims the three fields of the sodium inactivation row (gNaH) that no membrane
  reads**: its maximum conductance, equilibrium potential and time-to-peak, on the Conductances
  screen, for every motoneuron and interneuron. The pulse sodium current takes those three from the
  activation row (gNaM) and only alpha and beta from gNaH; the continuous membrane reads none of
  that row. The note says so, whatever the scenario chooses. `IdleFieldsTest` checks the mark
  against the engine, and a control that put the same mark on gNaM made it fail. No result
  changes.

## 4.3.0 (2026-12-09, 1:15 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.25017797](https://doi.org/10.5281/zenodo.25017797).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1`.

### Changed

- **The repository moved to the organization `remoto-simulator`** (issue #3): it is now
  `github.com/remoto-simulator/remoto`, and every link of the site, the guide, the simulator and
  `CITATION.cff` points there. GitHub redirects the old address, `github.com/rogeriocisi/remoto`,
  for the web and for `git`; a clone made before can switch with
  `git remote set-url origin https://github.com/remoto-simulator/remoto.git`. The Zenodo
  archive follows the repository, under the same concept DOI. GitHub Pages is not redirected:
  the page that redirects to the site answers at `https://remoto-simulator.github.io/remoto/`, and
  `https://rogeriocisi.github.io/remoto/`, the `url` of the `CITATION.cff` of the releases up to
  4.2.1, is kept by a copy of it in the user site `rogeriocisi/rogeriocisi.github.io` (it
  returned 404 for about an hour after the move).

### Added

- **`remoto sweep --seeds N` repeats each value with N seeds and summarizes each measure** (issue
  #50). One run of a scenario with a random input is one sample, and nothing on the command line
  said so. Repetition *i*, from 0 to N − 1, runs with the seed of the scenario (or of `--seed`) plus
  *i*, so the first is the run without the option. `sweep.csv` gets the seed of each run in a new
  `seed` column, and `sweep-summary.csv` has, per value and per measure, *n*, the mean, the
  standard deviation (with *n* − 1), the standard error and the 95 % confidence interval of the
  mean with Student's t; with one run the spread is an empty cell, not zero. Each value is treated
  as an independent sample: the same seed does not pair two values when the value changes how many
  draws a run makes. It works with `--protocol hm`, `ct` and `force` too, and `--param seed` is
  refused with it. Without `--seeds`, `sweep.csv` is the same, byte for byte, and no summary is
  written. The help of `run` and of `sweep` now says that one run is a sample.
  `pyremoto.sweep_local` takes `seeds=` too: one row per run, with its seed, and the summary in
  `rows.summary`. Measured with it on the stretch-reflex scenario (its first 5 s, step 0.05 ms, ten
  seeds, this engine), the standard deviation of the mean force of the soleus between seeds is
  4.8 % of the mean, where four seeds had given 4.25 % with the engine of 4.0.0 and 3.82 % after
  `syn2`; MODEL-NOTES.md, section 2.2, has the conditions and how many seeds a comparison needs.
- **Next seed, on the results screen** (part of issue #76). Beside **Run again**, which repeats the
  seed and gives the same results, bit for bit, **Next seed** runs the same configuration with the
  seed of the run plus one: another sample, as the repetitions of `sweep --seeds`. The server works
  out the seed (`POST /ui/runs/{id}/rerun-next-seed`), so a seed past 2^53 keeps its last digits.
  Under a run that has ended, a short note says that a run is a sample, with the 4.8 % above and
  how to compare conditions over several seeds. Repetitions in a batch, with a summary on the
  screen, stay in issue #76.

### Fixed

- **A run ends whatever the engine throws.** The service ended a run as failed on an exception or
  an `OutOfMemoryError`, but any other `Error` killed the thread that ran it and left the run
  "running" for good, with its page waiting on a progress that never came. It happened on
  09/12/2026 on a local server started with `spring-boot:run`: an IDE rebuilt
  `remoto-web/target/classes` under it, and the engine hit a `NoClassDefFoundError`. Such a run now
  ends as failed, with the error in its manifest, and the thread goes on serving the queue
  (`EngineErrorEndsTheRunTest`, which fails without the change).
- **The Portuguese editor names the duration screen as its menu does** (issue #72, S10, S27 and
  S30; issue #73, G62 and G63). The note of the General screen and the three messages of a run
  stopped for memory sent the reader to *Simulation → Duration and Time Step*, which the Portuguese
  menu calls *Simulação → Duração e passo*. The labels of rows that the screen writes itself were
  not translated: the row of *Duração e passo* read *Simulation*, also in the error messages and in
  what a screen reader says of its fields, and the imposed angle of *Joint* and the fusimotor drive
  of *Proprioceptors* read *Ankle angle [deg]* and *Gamma dynamic [spikes/s]*. They now go through
  the dictionary of the editor; labels that are data (a pool, a parameter code) stay as they are.
- **The editor says its limits with the names of its screens** (issue #72, S17 and S31). A save
  past the step limit answered `durationMs/stepMs: no máximo 2000000 passos por simulação`, the
  names of the JSON file, and a bad seed `Seed: número inteiro inválido` on the Portuguese page.
  The editor now says *Duração e passo: no máximo 2.000.000 passos por simulação* (*Duration and
  Time Step: at most 2,000,000 steps*, with the grouping of each language) and *Semente*. When the
  limit is passed on *Nerve Stimulation*, which has no duration field, the message says that the
  stop time of an active nerve would lengthen the simulation and where to change the step. The API
  and the import keep the names of the JSON fields, which are those of the file.
- **The imports say what is wrong with the file** (issue #72, S15). An empty file, a `.zip` with no
  scenario in it and a file that is not a zip at all were each answered with *no file sent*, and a
  scenario sent to the import of runs with *manifest.json or config.json missing*. Each now says
  which of these it is, and the scenario sent to the runs is pointed to *Import…* under *My
  scenarios*. A scenario of another format version says that this is what the number means.
- **A copy of a public scenario shows its texts in the language of the page** (issue #72, S11,
  S33 and S39; issue #73, G61). A copy keeps the English name and description of the file, which is
  how it is recognized as a copy; the list showed the name in Portuguese but the description in
  English, and the question of a second *Edit* offered *Abrir minha cópia: Soleus contraction*.
  While the copy keeps the description it was copied with, its card and the *Description* field of
  the editor show the one of the public scenario in the language of the page, and the question
  names the copy as the list does. Saving without touching the description keeps the stored one.
  The *Name* field still holds the stored English name, and now says so and how the list shows it.
- **The results in Portuguese name the interneurons, the tables and the FFT in Portuguese** (issue
  #72, S32, S35 and S42; issue #73, G64 and G65). The pools of interneurons were offered as
  `IN_ext` and `IN_flex` and their groups as `renshaw`, `IaIN` and `IbIN`; they are now named as
  the editor names them, *Interneurons of the extensors (SOL, MG and LG)* and *All IaIns*, in both
  languages. The tables *Summary* and *Properties* kept an English title and the column names of
  the CSV on a Portuguese page; the page now shows *Resumo* and the heads in Portuguese
  (*limiar do axônio [mA]*), and the CSV keeps its columns (the API gives the heads in
  `table.labels`). The axis of the FFT read *Frequency [Hz]*, and the line under a histogram of
  intervals was fixed in Portuguese, with *bins* and a decimal point, whatever the language.
- **A run brought back from a .zip is no longer said to have a deleted scenario** (issue #72,
  S37). The run of another area, imported, showed *Deleted scenario* and *Deleted scenario - edit a
  copy*. Its manifest now records that it was imported (`"imported": true`, written only for a run
  brought in from a .zip, the example of the home page included), and the panel says *Run imported from a .zip* and offers to edit a
  copy of the scenario.
- **Editing a copy from a run opens the copy already made** (issue #72, S34 and S38). Each click of
  *Deleted scenario - edit a copy* made one more copy, all with the same name. A copy of the run
  not edited since is now opened again; when the copies there are were edited, the new one has the
  date and the time in its name, as with *Copy*. A run that no longer exists answers 404, and the
  page says that the run is gone instead of *request failed (200)*.
- **An area at its limit says so on every page** (issue #72, S36). Copying, editing a copy,
  importing a run and saving in the editor answered *Error 500 - Something went wrong* and logged a
  stack trace, where the API gave the message of the quota. They now give that message (status
  429, as the API); the editor keeps the form as typed, and an import of scenarios names the files
  that did not fit.
- **A page keeps its language when another tab changes it** (issue #72, S8). The language is
  stored in a cookie of the whole browser, and the parts a page fetched after loading (the list of
  runs, refreshed every 4 s, the scenarios, the results) followed it: a Portuguese tab turned
  partly English when another tab chose English. The scripts of a page now send its language with
  each request, and the server answers in it without storing it. The *Edit* links and the screens
  of the editor carry the language of the page they were opened from.
- **Changing the language keeps the run open** (issue #72, S9). On the home page with a run open
  (`?run=`), the language links went to the bare home page of the other language and closed the
  run; they now keep the address as the page has it.
- **The keyboard keeps its place in the list of runs** (issue #72, S40). The list is drawn again
  every 4 s, and a row or a button of it that had the focus lost it at each drawing. The row and
  its buttons now keep their ids from one drawing to the next, and the focus stays where it was.
- **Both *Import…* are reached with Tab** (issue #72, S41). Their file input was hidden from the
  keyboard as well as from the eye; it is now hidden on screen only, Tab stops on it with the
  outline around *Import…*, and Enter or Space opens the choice of files.
- **The charts follow the width of the window** (issue #72, S12). A chart kept the width of the
  last *Plot*: made narrower, the window cut its title and put a scroll bar under it; made wider,
  it left a blank band, until *Plot* was clicked again. The charts are now resized with the panel.
  In a browser at 1024 px wide, then 1400 and 800, the chart measured 488, 864 and 727 px, the
  width of its box each time.
- **The options of the results fit a phone** (issue #72, S13). At 375 px the box of the EMG options
  went 38 px past its card and the whole page scrolled sideways. It now ends with the card, and its
  filter list shrinks to fit.
- **The combos of the models show their whole choice** (issue #72, S26). In the editor, *Membrane
  model*, *Muscle model* and *Joint model* sat in a column of a type and cut the option chosen
  (*Pulse channels (origi*). The combo of a table with one column of values is now as wide as its
  longest option; the tables of the types keep their columns.
- **The notes of the editor say what the screen does, not what the old site did** (issue #72, S18
  and S20). The note of *Interneurons* said that the interneuron has one value per type, not a
  range, while the table gives the threshold a *from* and a *to*; it now says that the threshold
  goes from the first cell of a type to the last and the other three have one value per type. Notes
  of *Descending Commands*, *Synapses - connections*, *Nerve Stimulation*, *Proprioceptors*, *Joint*
  and *Muscles and EMG* cited Java classes of the old site (`InputAction`, `ConfigurationDAO`,
  `StimulationAction`) and *the original site*, as did the message of a save whose values were
  brought into range; they now say only what happens here. On the Portuguese *Interneurons* screen,
  the note on stored signals spoke of motoneurons; it now speaks of interneurons, as the English one.
- **The lines of *Synapses - kinetics* say which synapse each one is** (issue #72, S21). Each type
  had two lines with the same label, *FF* and *FF*; they are now *FF (excitatory)* and *FF
  (inhibitory)*, by the sign of the reversal potential, and the note says so. A label follows a
  change of that sign when the screen is drawn again after saving.
- **The editor says what Width, Std and Peak of a signal are** (issue #72, S19). These fields had
  no unit and no note. *Width* is now in ms on *Descending Commands*, *Injected Current*,
  *Proprioceptors* and *Joint*, and a note says what it is for each shape. On *Nerve Stimulation*
  it keeps no unit, since with the stochastic modulation it is the order of the gamma draw, and the
  note says so and that it is not the pulse width below. On *Descending Commands*, a note says that
  *Std* is the standard deviation of the interval with the Gaussian distribution, the order of the
  process with the Gamma one, and unused with Poisson, and that *Peak* is in ms with the target
  *ISI* and in spikes/s with the target *rate*.
- **The English screens say *Tibialis anterior*** (issue #72, S22). The scenarios name the TA pool
  *Tibial anterior*, the Portuguese name, and the English selectors of the editor and the menu of
  the results showed it. The screens now show *Tibialis anterior* in English; the scenarios keep the
  name they store, so no scenario and no hash changes.
- **The editor says that the Distributed-Moments muscle makes no force** (issue #72, S23). Kept
  from the original, that model computes the activation of the units but never computed force: the
  force of the muscle stays at 0, and nothing on the screen said so. The option now reads
  *Distributed-Moments Model (no force)*, and a note on *Muscles and EMG* says why.
- **The figure of the structure names the muscle model of the scenario** (issue #72, S24). Its
  muscle read *Muscle (Hill)* whatever the model; it now reads *Muscle (2nd order)*, *(Raikova)*,
  *(Hill)* or *(moments)*, by the model the scenario runs with, the second-order system when it
  stores none.
- **The blocked fraction of a pool is typed once** (issue #72, S25). *Motoneurons* had a field for
  each type (S, FR and FF) for a value the scenario keeps once per pool, so on reload the type read
  last overwrote the other two. It is now one field, and saving gives its value to the three types.
- **A value the save refuses is marked where it is** (issue #72, S28). The message above the form
  named the field, but nothing marked it, and in a wide table it was often out of view. The field
  now has the red border of a value out of range and `aria-invalid`, the page brings the first one
  into view and gives it the focus, and the mark goes once the value is changed.
- **"Open an example" opens the example already in the list** (issue #72, S14). Each click brought
  in one more copy of the finished example, all with the same date and time, the time the server
  computed it. A click now opens the copy already in the area, while it is the one of the current
  scenario and engine, and the tooltip says so.
- **The editor refuses a negative distance of the nerve stimulus** (issue #72, S16). *Nerve
  Stimulation* took a negative distance to the spinal entry or to the end plate, a negative
  intensity, frequency or width, and *Synapses - dynamics* a time constant of 0 or less and a
  negative variation, with no word; a negative distance gave a response before the stimulus. These
  fields now declare their range, which the page checks as it is typed and the save enforces.
  Zero stays a valid distance, since public scenarios store it for a nerve they do not use. The
  API and the import do not check these values yet.
- **Two copies made in the same minute have different names** (issue #72, details). A copy of a
  scenario already in the area is named with the date and the time to the minute, so a second one
  in the same minute had the same name. It now gets " (2)", " (3)"..., and is still shown as a copy
  of the scenario.
- **The Portuguese screens use one word for the run time and for the half-relaxation time**
  (issue #72, details). The home page said *rodou em 3 s* and the list of runs *Executado em 3 s*;
  the home page now says *executado em*. The results said *Tempo de meio relaxamento* and the
  editor *Tempo de meia relaxação*; the results now use the editor's term.
- **A run linked from another browser no longer says it was deleted** (issue #72, details). Opening
  `?run=` in a browser other than the one that ran it said the simulation no longer existed and had
  been deleted. Each browser has its own area, and the server cannot tell the two cases apart for
  the caller, so the message now gives both and says how to take a run to another browser (export
  there, import here).
- **The numbers of the results follow the decimal mark of the page** (issue #72, details). The
  Portuguese editor wrote *0,5* while the results wrote *0.5* in the statistics of a chart, in the
  summary and the properties tables, and in the summary and the coverage of the statistics per
  unit; the axes of the charts followed the language of the browser, not of the page, so an English
  page in a Portuguese browser wrote *0,5* on its axes. These now use the mark of the page, and so
  do the details of the lines of the synapse figure. Only the mark changes, not the digits; the CSV
  keeps the point, and the number fields of the editor still take it.
- **The figure and the preview of a table say why there are none** (issue #72, details).
  `GET /api/runs/{id}/results/{name}.png` and `.../{name}/preview` of a table or of the signals of a
  neuron, which have more than two columns, answered 400 with the message of the Java parser
  (*For input string: "SOL"*). They still answer 400, now saying that the result is not a series of
  two numeric columns and where its CSV is, in the language of the request.
- **A scenario imported again gets a name of its own** (issue #72, details). Importing the same
  file twice, or a .zip with two scenarios of the same name, gave scenarios with identical names in
  the list. The scenario still comes in, now with " (2)", " (3)"... after its name, and a public
  scenario imported again is still shown as a copy of it.
- **The English texts spell one way** (issue #72, details). Three texts used British spellings
  (*behaviour*, *realisation*, *fibre*) among American ones; they are now *behavior*,
  *realization* and *fiber*. A scan of the English labels and notes for repeated words found none.
- **Ticking *Active* in *Injected Current* no longer moves the table** (issue #72, details). The
  chip of the pool took the words *current on* and the row of pools wrapped, and a line came and
  went under the pools and under the preview, so the table moved under the pointer. The mark is now
  a dot (its words stay for screen readers and in the tooltip), and one line under the pools always
  says either the warning, that no pool has a current, or what the dot means. Checked at 1280 px:
  the table kept its place through ticking, typing an amplitude and unticking.
- **The labels of the structure figure are readable at 1280 px** (issue #72, details). Beside the
  form of the *Scenario* screen, the figure was drawn 462 px wide at a window of 1280 px, and its
  labels about 7.5 px high. It now stays beside the form only from 640 px wide, and drops below it
  otherwise; at 1280 px it is drawn 766 px wide, with labels about 12 px high.
- **A scenario file the command line cannot read is invalid input** (issue #73, G23). `run`,
  `sweep` and `converge` on a missing file or a broken JSON printed a Java stack trace and exited
  with 1. They now say in one line which file could not be read and why, and exit with 2, as the
  table of exit codes says for invalid input. Any other unexpected error prints one line
  (*erro inesperado: ...*) and exits with 1, without the stack trace.
- **The command line writes UTF-8 outside a console** (issue #73, G24). On Windows, through a pipe
  or into a file (Git Bash, pyremoto, `> log.txt`), the output was in the ANSI code page and the
  accents arrived as *?*. Outside a console it is now UTF-8; a Windows console keeps its own code
  page, which is what it shows. Measured on Windows 11 with JDK 25: `validate` of an invalid file
  read through a pipe now contains *inválido* in UTF-8.
- **`remoto <command> --help` prints the help** (issue #73, G30). Only `remoto --help` knew the
  option; `remoto sweep --help` began with *Unknown option* and exited with 2. Every subcommand now
  takes `-h`/`--help` and `-V`/`--version`, and exits with 0.
- **`remoto run -o` refuses a folder that is not empty** (issue #73, G22). Running into the folder
  of an earlier run kept that run's results next to the new ones, and nothing in the folder told
  them apart. `run` now stops before running, with exit code 2, and says to use another folder or
  delete this one. An empty folder, or one that does not exist, is taken as before.
- **The EMG hint of `emg-noise` reaches the EMG** (issue #73, G29). The query it printed for the API
  had no `type=biomechanical`, and `/api/runs/{id}/view` answered 404, *unknown graphic: EMG*. The
  hint now starts with `type=biomechanical&nucleus=SOL&graphic=EMG`, and the API, asked for a
  graphic of a muscle without that type, answers 400 saying which parameters it needs.
- **A write to the API without the CSRF token says why it was refused** (issue #73, G28). It
  answered 403 with an empty body. Under `/api/` it now answers 403 as an RFC 9457 problem
  (`application/problem+json`) whose `detail` says to `GET /api/me` first and send the
  `XSRF-TOKEN` cookie in the `X-XSRF-TOKEN` header, in English or Portuguese; the pages keep the
  answer they had. pyremoto, given an error with no explanation, now shows at least the status
  text (*403 Forbidden*).
- **The editor gives the measured time of a simulated second** (issue #73, G68). The note of
  *Duration* said that one simulated second of the public scenarios *takes minutes*; the guide
  measured 19 to 42 seconds with four threads on a laptop CPU, from the command line. The note now
  gives those numbers with their condition, and says it takes longer on a shared server.
- **config.json has the same bytes, and the same SHA-256, on Windows and on Linux** (issue #73,
  G27). Its lines ended in the line separator of the system, so the `scenarioSha256` of a run of
  the same scenario differed between Windows (CRLF) and Linux (LF). The lines now end in LF
  everywhere. On Linux and macOS the bytes and the hashes are those of before; on Windows, runs
  made from now on have the hash Linux gives. The hash still covers the identifier of the scenario,
  which the command line and the site fill differently.
- **The descriptions of five scenario files say what the scenarios do** (0b75193). In
  `projectfr-reciprocal-inhibition` the tibial pulses repeat at 1 Hz, at 2 and 1002 ms, and the
  peroneal pulse at 1001 ms conditions the second one, which keeps its M wave and loses its H
  reflex; the file spoke of one tibial pulse. The command suggested in
  `projectfr-postural-control` measured `max(articulacao-angulo)`, which was 0 for the three values
  tried, and now measures the most negative angle; the one of `projectfr-h-reflex-m-wave` gives 33
  runs, not the 35 of the original example. The commands of these and of
  `projectfr-force-variability` and `ia880-h-reflex-conditioning` now name the scenario file, so
  they run as copied. Only the
  `description` field changed: no result does.
- **The Portuguese note under a receptor curve names the spike-times graphic as the menu does**
  (2a6b44f): *Instantes dos disparos*, not *Spike Times*.

### Build

- **macOS runs in a workflow of its own** (7053d76). On 2026-12-07 a job that no macOS machine
  picked up ended cancelled and turned the run of tag `v4.2.0` red, with or without
  continue-on-error. The CI on every push, which deploys a release, now runs Linux and Windows;
  `macos.yml` runs the whole suite on macOS (arm64) on release tags, once a week and on demand. The
  macOS job passed on `v4.2.1`, still inside the CI (run 48092824230).

## 4.2.1 (2026-12-08, 12:22 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1`.

The engine is that of 4.2.0, and no result changes: this release fixes the web application, the
command line and the documentation.

### Added

- **A run of a deleted scenario can be edited as a copy.** When one's own scenario is deleted, its
  runs stay, with the scenario as they ran it, but the panel of such a run only said that the
  scenario was no longer in the list. It now offers *Deleted scenario - edit a copy* (*Cenário
  apagado - editar uma cópia*), which copies the scenario kept with the run, seed included, into
  one's own scenarios and opens it in the editor (`POST /ui/runs/{id}/edit-copy`), as *Edit a copy*
  does for the runs of a public scenario. Running the copy gives the same EMG as the run (1ddaa4a).

### Changed

- **`export-legacy` writes to `./exported` by default and keeps existing files** (issue #61). It
  wrote to `./scenarios`, where the public scenarios that came from the same configurations have
  the same file names; they were corrected after the export, so the export overwrote them without a
  word. When a file it would write exists, it now says which, writes nothing and ends with code 2,
  unless `--force` is given (6c84d73).
- **Wide tables of the editor keep their key columns in view** (issue #56). At 1280 px the table of
  *Nerve Stimulation* was twice the width of its card, and start, stop and intensity, the columns
  the guide asks the reader to change, were out of view; *Descending Commands*, the synapse cards,
  *Injected Current* and *Interneurons* lost columns the same way. In a list wider than its card the
  heads and row names now wrap, *Nerve Stimulation* shows the pulse first and the two distances
  last, and a table still wider than the card shows a shade on its right edge. The form, and so the
  results, keep the order of the original code (6a2e9a7).
- **The English scenario cards show the entries of the English scenario guide** (issue #59), as the
  Portuguese cards already did. They showed the descriptions of the scenario files, older texts
  that named screens and a tutorial that no longer exist. The four descriptions that did so now use
  the current names (5de22f4).
- **The screens are named as the current menu names them** (issue #57), in the notes of the editor,
  in the quick guide and in `docs/current-version.md` (dfb408b).
- **The documentation was checked against the current engine and interface.** The numbers of the
  H reflex were measured again (issue #52); the guide's figure 1 was regenerated and its six
  screenshots retaken (issues #63 and #64); the docs say that the port gives the original results
  save two deliberate differences (issue #65); the scenario guide, the guide of the spindle and the
  names of the scenarios and of the descending tracts follow the code and the list (issues #58, #66,
  #67 and #68); the `--param` example sweeps a nerve that is on (issue #60); the guide gives a
  PowerShell shortcut that keeps comma lists whole (issue #62); and the editor, the results and the
  scenarios are documented as translated (issue #69). The memory guidance says that the stored
  series go to disk since 4.1.0: the position task of 30 s finishes with `-Xmx1g` (a12114b). The
  README, `docs/current-version.md` and `CITATION.cff` record the lineage of the repository, whose
  fork link was detached on 2026-12-07 (issue #4; 733f89b, 3e6c33b).

### Fixed

- **Streamed .zip downloads no longer end at 30 s** (issue #51). A run, every scenario and the whole
  area are downloaded as streamed .zip files, and by default Spring ended a streamed answer after
  30 s, with status 200: a run of 106 MB downloaded at 2 MB/s stopped at 30.2 s and did not open as
  a zip. With the timeout at one hour, as `proxy_read_timeout` in the nginx example, the same
  download took 52.4 s and came whole (26314c7).
- **A refused run is said where the click was** (issue #53). *Run* on a card and *Open an example*
  replace the list of runs, which sits in the hidden side *My runs*, so a quota, a full queue or a
  scenario deleted in another tab gave a click with nothing to see. The error now goes to a
  floating notice, as for *Run again* (a761cfd).
- **The list of runs reads the public scenarios once** (issue #54). It comes back every 4 s, and
  each run of one's own scenario read the 46 public scenarios again (6.5 MB of JSON) to name its
  row. On a local server, two areas with 12 runs each answered `GET /ui/runs` in 1.1 to 1.6 s
  before and in 0.15 to 0.25 s after (160ed4c).
- **The kinetics screen shows the synapses onto the group II interneurons** (issue #55). A filter
  meant for the voltage-dependent conductances kept in the same table dropped every type starting
  with "g", `gII` included, so their kinetics could not be edited. The golden masters of the editor
  are unchanged (302eddd).

### Build

- **A macOS failure no longer turns the CI run red.** On 2026-12-07 the run of tag `v4.2.0` ended in
  failure although it deployed, only because no macOS machine took the portability job, which now
  continues on error (d63f4b2).

## 4.2.0 (2026-12-07, 9:07 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.24937859](https://doi.org/10.5281/zenodo.24937859).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1`.

### Results changed

- **In the continuous-kinetics membrane of the motoneuron, a spike is an action potential**
  (`ap1`; found by the step measurement of issue #47). The soma reported a spike on every step in
  which its potential was above the threshold of the neuron and the refractory period had passed,
  the rule of the pulse membrane, where the spike is what opens the sodium and potassium pulses. In
  the continuous membrane the action potential comes from the kinetics, and a small motoneuron
  (threshold of 12.5 mV) passes that value in a slow rise, tens of milliseconds before the action
  potential takes off, or without it taking off at all. While it stayed above it, a spike was
  reported every 5 ms, went down the axon and added a twitch. Measured on the smallest motoneuron
  of the soleus alone, at 1.1 times its rheobase with `gammaCa` 0.05: one action potential every
  65 ms and 5 to 8 reported spikes between two of them, with the soma between 12.5 and 14.7 mV;
  its rate fell when the current rose (59.8, 63.6, 69.5 and 41.3 spikes/s at 1.1, 1.5, 2 and 3
  times the rheobase; now 28.2, 31.3, 34.7 and 41.0). A spike is now the upward crossing of 40 mV
  above rest, the half-voltage of the sodium gates of the model, and the next one is reported only
  after the soma has repolarised below 20 mV; the instant is interpolated inside the step as
  before, and an action potential inside the refractory period is not reported. The thresholds of
  the soma and of the calcium channel of the dendrite are not read by this membrane, and the editor
  marks them as without effect with it. A soma held depolarised by a strong current (depolarisation
  block, from about 3 times the rheobase in the largest motoneurons) fires once and stops, where
  it read 200 spikes/s.
  **What moved**: only `bistability-spasticity`, the one public scenario with this membrane, not
  yet released. In the scenario as published (seed 17, 8 s), 45% of the 170,925 spikes of the
  soleus came exactly 5 ms after the previous one of the same unit, and 73% of those between 6
  and 8 s. With `gammaCa` = 0.3: 93,059 spikes; 811 motoneurons at the first peak (unchanged), 326
  at the trough (352), 310 from 6 to 8 s (316), firing at about 15 spikes/s (57), and a mean force
  of 347 N from 7 to 8 s (402). With 0.05: 274 at the first peak (306), none at the trough and none
  after the command, as before. The pool still goes from one behaviour to the other between 0.2
  and 0.3 (0.1 and 0.2: none firing after the command; 0.4: 729; 0.6: 820). Its reference of 40 ms
  did not change (nothing fires in that stretch), and no reference was regenerated. The pulse
  membrane and the other 45 scenarios are untouched. `MODEL-NOTES.md`, section 2.
- **A gamma order that is not a whole number is now a gamma process of that order** (`gam1`). The
  order of a descending command (the *Std* of a gamma tract, `legacy.settings.tractStd`) was read
  as a number, but the draw of each firing threshold multiplied only as many uniform draws as the
  whole part of the order, with the scale of the whole of it. A tract of order 2.5 therefore fired
  1.25 times as fast as its mean interval declares, with the variation of order 2 (in 10⁶ draws of
  the threshold, a mean of 0.800 where 1 is expected and a CV of 0.706 where 0.632 is), and a tract
  of an order between 0 and 1 had a threshold of exactly 0 and fired on every integration step.
  The fractional part of the order now adds a gamma draw of that order (Jöhnk's rejection for the
  beta variate, times an exponential), after the draws of the whole part. With mean interval 20 ms
  over 200 s, orders 0.5, 1.5, 2.5 and 2.9 give the declared interval within 4% and a CV of the
  intervals of 1/√order within 6% (`TractSpikeGeneratorTest`); `DrawsTest` checks the draw against
  the cumulative gamma distribution. **A whole order draws the same numbers in the same sequence
  as before**, the 15 public scenarios with a gamma command all have whole orders, and no reference
  changed. Outside the gamma process the *Std* is not an order, and the draw taken at the start of
  the run stays the old one: the Gaussian noise of the Renshaw cells has a fractional *Std*, and the
  references of the five public scenarios with it are what showed that. Order 0 stays as the
  original has it, a tract that never fires, and the gamma order of the afferents stays a whole
  number. The stochastic-gamma shape of a modulating signal
  (`Modulation`) uses the same draw and follows it. It is what the calibration of the descending command (issue #24) needs, since it
  searches the order as a continuous number.

### Added

- **A weekly check of every public scenario at the duration it declares** (issue #46). The CI runs
  each scenario for 40 ms on every push, and what a scenario shows only later had no net: the
  bistability, the force of a strong contraction, the end of a ramp. The workflow
  `full-duration.yml` runs the 46 scenarios for their whole duration (453 simulated seconds) once a
  week and on demand, on Linux and Windows, and compares the SHA-256 of the outputs with a
  reference of its own, `full-duration-scenarios.properties`; no existing reference was
  regenerated. It also checks, over the 8 s of `bistability-spasticity`, the two claims the
  documentation makes: with `gammaCa` = 0.3 motoneurons fire at the trough between the cycles and
  in the last second, with no command, and with 0.05 nobody fires at the trough nor after the
  command ends. Each job reports the time and the memory of each run. The workflow is apart from
  the CI and blocks no release by itself; `CONTRIBUTING.md`, section 6, has the local commands and
  what to do when it is red.

- **The editor says which parameters have no effect with the models the scenario chose** (issue
  #48). A scenario stores the parameters of every model it could choose, and the screens showed
  them all alike: with the SOCDS muscle, the ten mechanical parameters of the Hill muscle could be
  typed, saved, and change nothing. A field the engine does not read under the saved choices is now
  dimmed, with a note naming the choice that leaves it without effect and the ones that make it
  count (*no effect with “Second-order critically-damped system” (Muscle model); in effect with
  “Hill-type Model”*); it stays editable and is saved as before, so the parameters of a model can be
  prepared before switching to it. Marked: the twitch parameters and the Hill mechanics by the
  muscle model; the whole spindle block, read with the Hill muscle or with a joint that moves (the
  inverted pendulum, the position task), and within it the γ rates, the gains and the fusimotor
  drive, which are of the Mileusnic spindle; the load of the position task and the imposed angle by
  the joint model; the pulse width and the time constants of the axons by the threshold model of
  each nerve. Each mark is declared next to its field (`Field.onlyWith`) and checked against the
  engine in both directions by `IdleFieldsTest`: under the choices a field does not list, changing
  it moves no series and no spike train of a run, and under each one it lists, it does. The survey
  behind the marks found two things nobody had declared: the pulse width is not read by the
  threshold by current, and the three Raikova-Aladjov fields of *Muscle and Tendon* were not
  stored with the scenario (fixed, below). `MODEL-NOTES.md`, section 9. No scenario and no result
  changed.
- **Measures that compare simulated units with recorded ones: ISI CV₂ and geometric coverage**
  (issue #22). Three quantities are measured for each unit of a spike output in a window: the mean
  discharge rate (1000 / mean interval), the ISI CV and the ISI CV₂ of Holt et al. (1996), which
  compares each interval only with the next one and so hardly moves with a slow drift of the rate.
  A unit is measured with three intervals or more; an optional longest interval turns a longer gap
  into a pause, left out, which keeps the statistics inside the stretches of steady firing. In
  `remoto sweep` they are the functions `rate`, `isicv` and `cv2` of `--measure` (the median across
  units; `_mean` and `_sd` for the mean and the standard deviation), and `rate_coverage`,
  `isicv_coverage` and `cv2_coverage` give the geometric coverage of a reference distribution, a
  CSV column given with `--reference` (eq. 2 of Sîmpetru et al., 2026: how much of the distribution
  across recorded units the simulation reproduces, 0 to 100 %). On the result screen they are three
  graphics of every neural element with spikes, one point per unit, with the window and the longest
  interval as fields; with a reference CSV, read in the browser and not stored on the server, the
  graphic becomes the two distributions and the message gives the coverage. The API takes the same
  fields (`unitFrom`, `unitTo`, `unitMaxIsi`, `reference`), answers `/view` and `/view.csv` by POST
  too, for a reference that does not fit a URL, and carries the numbers of the message in
  `numbers`. **Two choices of the coverage are ours**, because the article states neither and the
  number depends on both: the densities are Gaussian kernel estimates with Scott's bandwidth, and
  each is divided by its own peak (the reading under which the measure is asymmetric). A coverage
  computed here is comparable with another computed here, and only approximately with published
  figures, until the authors of the measure confirm them. In scenario 17 run for 1 s with seed 1
  and measured from 300 ms on, 331 soleus motoneurons fire; those with three intervals or more
  have a median rate of 12.96 Hz and, with a longest interval of 300 ms, a median ISI CV of 0.117
  and a median CV₂ of 0.134.
- **A layered model of the EMG noise, as an option of the EMG screen** (issue #21). Under *EMG
  noise* the screen now offers a noise model: *White*, the noise of the original screen and still
  the default, or *Layered*, the noise of a recording, the same at rest and in contraction, in three
  layers added to the EMG before the filter of the screen: a broadband floor with power spectral
  density proportional to f^slope, shaped by the AC coupling of the amplifier and cut at the upper
  edge of the recording; the mains (60 or 50 Hz, with its second and third harmonics), with a
  wandering frequency and a modulated amplitude; and a 1/f^1.75 baseline drift between 0.05 and
  1 Hz. The levels are in µV RMS; by default an SNR of 20 dB scales them together, so that the floor
  is 20 dB below the RMS of the simulated EMG, whose amplitude depends on the MUAP model and is not
  that of a given electrode (its RMS goes from about 2 to about 25 µV in the public scenarios). The
  API takes the same fields (`emgNoiseModel=layered`, `emgSnrDb`, `emgFloorUv`, ...), and the CSV
  says which noise made its numbers. The constants of the layers and the defaults are choices of
  this implementation, written in the guide (*The models*); the layers follow the noise model of
  the MyoGen simulator, whose code was not used. The noise is the same, bit for bit, for the same
  seed.
- **`remoto emg-noise`**, the calibration of the layered noise from a real recording: it reads the
  recording (text or CSV), takes the rest segments given with `--rest start:end`, and writes the
  levels measured on them (floor, slope, mains and its frequency, drift), ready for the screen and
  for the API. Checked against the layered noise itself, made with a floor of 5 µV, slope −0.5,
  mains of 3 µV at 60 Hz and drift of 20 µV, at 2048 Hz, with 2 s of activity in the middle: on two
  rest segments of 4 s it gives a floor of 5.05 µV, slope −0.42, the mains at 60 Hz with 2.63 µV
  and a drift of 15 µV, and on the whole recording, activity included, a floor of 230 µV. The
  slope varies with the seed, by about ±0.06 on 8 s of rest and ±0.03 on 60 s, around −0.5; the
  drift of a 4 s segment shows only part of its slowest components. The AC coupling is given, not
  estimated.
- The engine, its outputs and the golden masters do not change: the noise is computed by the
  result screen from the raw EMG the engine already records.

- **A public scenario of bistability: *Bistability and self-sustained firing***
  (`bistability-spasticity`, issue #17), the first one that uses the motoneuron with continuous
  kinetics and a neuromodulation level above zero. The 900 motoneurons of the soleus get a cyclic
  ramp of descending command, 0 to 250 spikes/s per axon and back in 2 s, twice, and then 4 s with
  no command. Only `gammaCa` separates the two behaviours, measured with the scenario as published:

  | `gammaCa` | motoneurons firing at the first peak | at the trough, command at zero | from 6 to 8 s, no command | mean force, 7 to 8 s |
  |---|---|---|---|---|
  | 0.05 | 274 | 0 | 0 | 0 N |
  | 0.3 (as stored) | 811 | 326 | 310 | 347 N |

  With the low level the pool is recruited and derecruited in every cycle; with the high one it
  loses the derecruitment and keeps firing after the command is withdrawn. These are the three
  conditions of the example of pathological discharge of the MyoGen simulator, obtained there too
  by changing only the persistent current; the comparison is of behaviour, not of numbers (another
  pool, a triangular command, `gammaCa` alone). The numbers are those of engine `ap1` (see *Results
  changed*; the first version of this entry, with engine `gam1`, had 306, 352, 316 and 402 N). The
  table comes from one command:
  `remoto sweep scenarios/bistability-spasticity.json --param "MISCELLANEOUS:PROPERTY=gammaCa:VALUE"
  --values 0.05,0.3 --measure "peak=units(disparos-soma-SOL,900,1100)" --measure
  "trough=units(disparos-soma-SOL,1950,2050)" --measure "after=units(disparos-soma-SOL,6000,8000)"
  --measure "force=mean(forca-SOL,7000,8000)"`. The catalog now has 46 public scenarios; the other
  45 are untouched, and no result of theirs changes. The scenario has its entry in the guide of the
  scenarios, in both languages, and is in the group *Contraction and recruitment*.
- **A page of the guide on running ReMoto outside the browser** (`/guide/scripting/`, and
  `/guide/pt/scripting/` in Portuguese; *Outside the browser* in the menu). It covers the four ways
  to run the same scenario (the simulator, the command line, pyremoto and the REST API) and, in
  depth: building the CLI; `remoto run` and the folder it writes (manifest, scenario, the shapes of
  the CSVs, the catalog); `remoto sweep` with its three protocols, the forms of `--param`, every
  function of `--measure` and the reference of a coverage; `remoto converge` and how to read its
  report; `validate`, `emg-noise` and `export-legacy`; threads, memory, stopping and the exit codes
  of a campaign, with an example for SLURM; pyremoto (editing scenarios, `run_local`, reading a run,
  `python -m pyremoto`); the API with `Client` and with `curl`; NWB and Neo; and what to keep to
  reproduce a run. The outputs shown are those of real runs. `ScriptingPageTest` fails when a
  subcommand, an option, a function of `--measure`, a public name of pyremoto or a subcommand of
  `python -m pyremoto` is missing from either language. The quick guide described `converge` as a
  command that runs extra seeds until mean and CV settle; it runs the scenario at smaller and smaller
  integration steps, with a noise floor between seeds, and the quick guide now says so and points to
  the new page.

- **Calibration of the descending command, from Python** (issue #24). `pyremoto.calibrate` searches
  the properties of a descending tract that bring measures of a scenario to their targets: the
  number of axons, the probability of connection of an axon with each motoneuron, the mean rate of
  each axon and, when asked, the order of its gamma process as a continuous number (which engine
  `gam1`, above, makes possible). The search is the Tree-structured Parzen Estimator of Optuna, an
  extra of the package (`pip install "./python[calibrate]"`), and the motoneurons are not touched.
  The targets are measures of `remoto sweep`, written as on its command line; `rate_targets` writes
  the mean and the standard deviation across units of the discharge rate. The cost is the sum of
  `|target − simulated| / |target|` over the targets, the equation of the calibration published
  with MyoGen (Sîmpetru et al., 2026); a candidate whose measure does not exist costs 1000. Each
  candidate is one `remoto sweep` over the seeds given, so the measures are the runner's own, and
  `pyremoto.sweep_local` is that command from Python for any other batch. The same call tries the
  same candidates. `set_descending_command` writes a command into a scenario without searching.
  **One choice is ours**: the article says the standard deviation of the rate follows eq. 9 of
  Watanabe et al. (2013), the variability of one unit in time, while the script MyoGen publishes
  takes the standard deviation across units of their mean rates and adds two penalties; this
  follows the equation of the article with the standard deviation of the script (`rate_sd`), and
  no penalty. Any other measure can be a target instead. pyremoto is now 0.2.0.
- **The measures of an isometric experiment, from Python, and the script of the force-variability
  study** (issue #25). `remoto sweep` measures a series as the engine wrote it; an experiment on
  force variability measures the torque after a filter and after removing its drift.
  `pyremoto.steady` does that to a run: a zero-phase Butterworth low-pass filter over the whole
  series (25 Hz and 4th order by default, the torque of Watanabe et al., 2013), the window cut, and
  the regression line subtracted before the standard deviation; with `rectify=True` and 5 Hz it is
  the envelope of an EMG. `discharge_statistics` gives the mean rate, the ISI CV and the ISI CV₂ of
  each unit with the definitions of the runner, which a test compares with `remoto sweep` on the
  same run, and `power_law` the slope of one measure against another in log-log with the interval
  of a simple regression. SciPy is an extra of the package (`pip install "./python[analysis]"`).
  **One reading is ours**: "zero-phase 4th-order" is taken as a 4th-order filter run forwards and
  backwards (−6 dB at the cutoff); `order=2` gives the other reading.
  `python/examples/force_variability.py` uses them on `projectfr-force-variability`: the maximal
  contraction of the model (Poisson axons at 250 spikes/s), the eight levels with the gamma
  commands of the 2013 study (and the same rates as Poisson processes, on request), ten seeds each,
  5 s simulated and the last 3 s analysed, normalised by the simulated MVC. It keeps one record per
  run, with seed, engine version and scenario hash, resumes where it stopped, and writes the table
  per level, the slope of the torque SD against the mean torque beside the published 0.80 (0.63 to
  0.97), the recruitment and the figures; a `calibrate` stage searches the rate of each level
  against the torque of the MVC. The rates between the two ends the article gives are those of the
  ForceVariability example of projectFR. pyremoto is now 0.3.0.

### Changed

- **Five screens of the editor have plural names** (c6b5c0a, f103a0a and 5e2bcf2). *Synapse -
  connections*, *Synapse - kinetics* and *Synapse - dynamics* are now *Synapses - connections*,
  *Synapses - kinetics* and *Synapses - dynamics* (in Portuguese, *Sinapses - conexões*, *Sinapses -
  cinética* and *Sinapses - dinâmica*), and *Muscle and EMG* and *Muscle and Tendon* are *Muscles and
  EMG* and *Muscles and Tendons* (*Músculos e EMG* and *Músculos e tendões*). Only the titles changed,
  in the menu, on the screens and in the guide; the fields and what a save writes are the same. The
  five had been named in 4.1.3, replacing the *Synapses*, *Kinetic Properties*, *Synaptic Dynamics*,
  *Muscle Units*, *Electromyogram* and *Musculotendon* of the original site.
- **In the menu of the editor, *Proprioceptors* is under Parameters**, not under Structure: the
  screen has no on/off and no quantity, only the models and the constants of the spindle and of the
  Golgi tendon organ. The guide follows.
- **The top bar has four places: Documentation, Simulator, API and GitHub**, the same on the site,
  in the guide, in the simulator and on the API page. Project and Guide became one place,
  Documentation, which leads to the home.
- **One button at the top of every page of the site and the guide: Open the simulator.** The other
  buttons there (Get the code, Run it locally, Publications, the other guide pages, the project
  site, the README) were a different set on each page, and each repeated a link of the top bar or
  of the menu at the left.
- **The site has a menu at the left**, on the home and in the guide, which repeats the top bar:
  Documentation, opened into Project and the four pages of the guide, then Simulator, API and
  GitHub. Under the open page are its sections, with the one being read marked as the page
  scrolls. It takes the place of the bar under the top bar (the home's sections, the guide's
  pages) and of the guide's "On this page" line. From 1100 px it stays at the left of the page; on a
  narrower screen it is a drawer behind a button at the start of the top bar, which closes with
  Escape or a click outside. The simulator keeps its own panel. Without JavaScript the pages show the
  menus they had.
- **A scenario with a name the engine does not read is refused, with the path of the name.** A
  misspelled table (`legacy.tables.NEURON_TYP`), column
  (`legacy.tables.CONDUCTANCE_TYPE.columns[4]`) or key of the settings
  (`legacy.settings.cdJointModle`) used to pass the validation and run with the default in place of
  what it named, reporting success. The same goes for a field of a signal or of a nerve stimulus in
  the settings, a map of the settings that is not an object, an unknown key of the `legacy` field
  and a missing or wrong `format`. The entries of the maps of the settings are data, and they are
  checked against the tables of the scenario: a tract, afferent, pool, motor unit type, synapse or
  nerve the scenario does not have (`legacy.settings.tractStd.DT:CM_ex`), or a neuron of another
  kind than the map expects, was skipped without a word. The validator now reports each one, with
  the nearest known name when one is a letter or two away, so the API answers 422 with them under
  `errors`, the command line refuses to run and `remoto validate` lists them. A batch parameter
  `settings.…` with a misspelled name, or with an entry the scenario does not have, is refused too,
  instead of being created. The known names come from what the engine reads (the queries of the
  table reader, the keys of the settings), and tests hold them to the schema of the original
  database and to what the editor saves. The tables nothing reads but every scenario carries,
  `NOTHING` and `SCENARIO_MODELS`, are accepted. All 45 public scenarios and the 223 of the campaign
  packages validate as before, and no result changes.

### Fixed

- **The twitch of Raikova and Aladjov typed in the editor is saved** (found by the survey of issue
  #48). The peak, the time-to-peak and the half relaxation time on *Muscle and Tendon* edited
  properties that no save wrote: the scenario has no column for them, the loader refills them (the
  first two from the second-order twitch, the third from constants in the code), and the editor
  answered "Saved" while the values went back. They are now kept in
  `legacy.settings.motorUnitRaikova` ("nucleus:type" → peak, time-to-peak and half relaxation, from
  the first to the last unit), written only for the types of unit someone changed. A scenario
  without the key loads and runs exactly as before, and its Raikova-Aladjov peak and time-to-peak
  still follow the second-order ones; the engine is untouched. The three fields are now marked as
  the others: without effect unless the muscle model reads them.

- **`Scenario.settings` of pyremoto wrote a field the engine ignores.** It created a `settings` at
  the top of the scenario file, where the scenario has no such field, and the runner dropped it
  without a word: a model chosen with `s.settings["cdMotoneuronModel"] = "continuous"` never
  reached the engine. It now returns the settings of the original engine, `legacy.settings`,
  where every other tool reads and writes them.
- **`remoto sweep --protocol force` added its interval to the constant signal of the tract.** A
  scenario declares the interval of a descending tract in the `MEAN` column or in a modulating
  signal, and the engine adds the two. The protocol only set `MEAN`, so in
  `projectfr-force-variability`, whose tract is a constant signal of 140 spikes/s with `MEAN` at
  zero, the batch its own description suggests (`--values 10.5,9.1,...,4`, 95 to 250 spikes/s) ran
  at 235 to 390 spikes/s: with `MEAN` at 10.5 ms the 400 axons fired at 238 spikes/s (seed 1,
  100 to 400 ms). The interval of the batch now goes where the scenario declares it: into the
  constant signal when there is one, into `MEAN` otherwise, and a tract whose rate follows a
  series of points is refused, since it has no mean interval to vary; in the same window, 10.5 ms
  and 4 ms now give 94.6 and 248.2 spikes/s. The column of `sweep.csv` is named as before. Batches run with this protocol on a scenario with a constant signal are not
  comparable with the ones run now; a scenario without a signal on the tract is not affected.
- **`set_descending_command` and `calibrate` of pyremoto had the same sum.** `rate_hz` wrote the
  mean interval of the tract, which the engine adds to a constant signal: on
  `projectfr-force-variability` a candidate of 80 spikes/s would have fired at 220. The rate now
  goes into the constant signal when the tract has one (79.7 spikes/s measured there for 80, seed
  1, 100 to 400 ms), and a tract whose rate follows a signal of another shape refuses `rate_hz`.
  The calibrations of issue #24 were run on `remoto-17-default-soleus-contraction`, whose tract
  has no signal, and are not affected.

## 4.1.5 (2026-12-04, 4:22 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

### Added

- **Export (NWB) on the results screen**, on servers that have a Python with `pyremoto`
  (`REMOTO_PYTHON_COMMAND`, optional): the server makes the file with the same package, the first
  time it is asked for, one at a time, and keeps it in the folder of the run; the API has it as
  `GET /api/runs/{id}/export.nwb`. Where there is no Python, the button is **Use in Python**,
  which shows the commands that make the NWB file, or a Neo block, from the .zip of that run. A new
  step of the CI job `python` tests the export against this server. No result changes (8ce0663).

### Changed

- **Each run in *My simulations* has an eye that opens it**, beside the buttons to keep, export and
  delete. The whole row already opened the run, but nothing on it showed that. The tooltip and the
  name a screen reader gives the eye say what a click gives: "View results" on a finished run,
  "Follow" on one that runs, "See why" on one that failed, "Open" otherwise. The row still opens
  it as before. So that the card keeps the run time and the icons on one line, its label there is
  shorter, "Ran in" ("Executado em"; the column of the table keeps "Run time"), and the icons sit
  closer: the line holds up to "12 min 05 s" on a phone of 375 px. On a card narrower still, the
  buttons take a line of their own instead of covering the time.

## 4.1.4 (2026-12-04, 12:18 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

### Added

- **pyremoto, ReMoto from Python** (`python/`, issues #18, #19 and #20): run a scenario with the
  command-line runner or on a server through the API, edit it before, and read the run, from its
  folder or from the .zip of the site, as NumPy arrays: one spike train per neuron, silent ones
  included, the series and the stored signals of a neuron. A run exports to Neo (`to_neo`) and to
  Neurodata Without Borders (`write_nwb`, also `python -m pyremoto nwb`), with the seed, the engine
  version and the scenario that ran; the NWB file passes the validation of pynwb. A new CI job runs
  its tests against the runner built from the same commit. No result changes (300f37e).

### Changed

- **The tracts in the figure of *Synapse - connections* have the names of the other screens**:
  "ExcINs ext" and "InhINs ext" where it showed the codes of the rows (RBE_ext, RBI_ext), as on
  *Descending commands* and in the table below the figure; the complete name is the tooltip of the
  box. The scenarios keep their codes, and no result changes (2b7ef28).
- **An error inside the engine stops the run and says where, instead of being printed and
  skipped.** The neurons, the descending tracts, the afferents, the spindle fibres and the reset of
  the network caught every exception, printed a line on standard output and carried on, so a run
  with an error finished as if nothing had happened. Among what this hid was the guard of the pulse
  channels, which stops on a NaN conductance precisely so that a run does not end "with a number
  that looks fine". The exception now goes up with the neuron and the cause, and the run is marked
  as failed with that message. No output changes: the whole suite of the engine, golden masters
  included, passes as before, so none of the runs it covers was hiding an error.
- **Standard output of the engine is clean.** The lines "Creating Joint", "Creating Raikova
  muscle" and the like, printed on every run, are gone, and what the loader of the legacy tables
  reports goes to standard error, so that the standard output of the command line is only its own.
- **The API answers an invalid scenario with 422 and the list under `errors`**, as its OpenAPI
  description always said; it answered 400, with the list under the Portuguese key `erros`. A file
  over the upload limit gets a 413 problem with the same message as the pages.
- **The error kept in the manifest of a failed run is in English** ("internal error: ...",
  "interrupted: the server was restarted"), like the one of the memory guard; the page translates
  the restart, the old Portuguese text included.
- **A reading request without cookie or session no longer creates a session on the server.** A
  crawler or a script asking for a list got a session of 12 hours it would never use; the session
  now comes with the first write, which is when the area starts to hold something.

### Fixed

- **The coefficient of variation of a series with a mean of zero is undefined**, NaN in the CSV
  and a dash on the page, instead of Infinity, or "NaN" on the page.
- **Two concurrency details of the storage.** When the measure of the disk used by all areas
  expired, every request of that moment walked the data directory; now one does and the others
  wait for its number. And a run imported from a `.zip` while its area was being deleted could
  bring the area back with a run without results; the import now fails instead.

### Security

- **Every response of the simulator carries a strict Content-Security-Policy**, as defence in depth
  against XSS: `default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:;
  object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'`. No inline script,
  inline handler, inline style or `eval` is allowed, so the pages no longer carry any: the figures
  of the editor that follow the form and the warnings about unsaved work moved to
  `js/figuras-editor.js` and `js/editor.js`, the console note of the home page and the "Back" button
  of the error page to files, and the branding of Swagger UI to a stylesheet and a script; htmx is
  configured not to add its indicator styles nor to evaluate code. Swagger UI is drawn without its
  top bar (`springdoc.swagger-ui.layout: BaseLayout`), which was hidden anyway and whose logo is an
  SVG with a `<style>` element. `data:` images are only for the icons of Swagger UI.
- **The descriptive site at the root of the domain carries the same policy.** It is served by
  another Tomcat context, outside the filters of the simulator, so a filter on that context sets the
  header on its pages, its assets and its 404. Its pages carried inline code, now moved: the choice
  of language to `assets/lang.js` (the language of the page and the address of the other one in
  `data-*` attributes), the crosshair of the recording in Fig. 1 to `assets/recording.js` (the labels
  of the readout and the decimal separator in attributes of the figure), and the `style` attributes
  to classes of `site.css`; `scripts/pages-figure.mjs` emits the classes too. The 404 page wrote its
  `<base>` with `document.write`; it is now a plain `<base href="/">`, the value it always wrote,
  since the deploy no longer moves the site to a folder per version. The pages look as before: the
  computed styles of every element of the eleven pages are the same.

### Build

- **The tests of `remoto-web` run without Mockito**, which none of them uses: on JDK 25 it attached
  an agent to the running JVM, with a warning on every run and a fork that hangs where the attach
  is refused. The description of the module no longer mentions OIDC: the site has had no login
  since commit `1936705`.

## 4.1.3 (2026-12-03, 4:35 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

No simulation result changes: the engine and its references are those of 4.1.2. Everything below
is in the editor of scenarios and in the lists of the simulator.

### Added

- **Figures in the editor that follow the scenario**, by the rules the engine itself uses:
  - the structure of the model, on the Scenario screen, fades what the scenario leaves out and
    dashes a fiber that is there but connects to nothing;
  - *Synapse - connections* opens with the pathways of the scenario, drawn from its table: the
    groups that exist and one arrow per pair of groups with a synapse, excitatory or inhibitory,
    as thick as its connectivity, light when the engine does not make it;
  - *Nerve Stimulation*, *Injected Current* and *Joint* redraw as the table is typed: the nerve
    and where the stimulus sits; the current of each type over the scenario; the knee and the foot
    at their angles, the load of the position task and the imposed angle over time. The previews
    of the signals were checked value by value against the engine.
- **A warning on the Joint screen when the knee angle leaves the gastrocnemii without geometry**
  (any angle but 0°, and 90° in the Position Task and the Inverted Pendulum): their length and
  moment arm are zero there.
- **An Edit button on the results**, and the code of the run and of its scenario on every run,
  each a link.

### Changed

- **The editor menu**: stimulation right after the simulation, one Proprioceptors screen, one
  Muscle and EMG screen, the three Synapse screens side by side, the screens of each group in
  alphabetical order in the language of the page.
- **Selectors with few options are radio buttons**, and the pools with something on are marked
  (cells that exist, a current that is on); a screen opened without a choice opens on one of them.
- ***Neural Elements* in cards**: the motoneurons of every pool in one grid (S, FR, FF), the
  afferents in another (Ia, Ib, II), the interneurons of each side in a card of their own. The
  fields, and what a save writes, are those of the list.
- **Runs and scenarios as cards**; public groups and own scenarios in alphabetical order, runs
  newest first with their date under the name.
- **Editing from a run of a public scenario copies the scenario as that run ran it**, and the
  question about copies says what each choice does.

## 4.1.2 (2026-12-02, 12:36 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

### Added

- **The version online in the header of the site**, beside the name, as the simulator already
  shows it. The pages ask the server for it (`api/site`, which now also returns `version`), so it
  is always the version that runs, even after a rollback.

### Changed

- **The GitHub Pages mirror of the site is gone.** It followed `master`, so it described changes
  that the server did not run yet. Its address now only redirects to the site.
- **The copyright line of the site and of the guide names the ReMoto contributors** (commit `a73081f`),
  with no personal name, and the credits give "design and programming" to every author, without
  "inception". The `LICENSE` file is unchanged.

## 4.1.1 (2026-12-01, 9:03 PM UTC-03:00)

Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

No result changes since 4.1.0: the same engine, and the same output for the same scenario and seed.

### Added

- **A button to the changelog on the site** (commit `2ecbf8a`), beside the repository, the zip and
  the DOI in the section of the versions ("Registro de mudanças" in Portuguese). It was a link
  inside a paragraph.
- **ReMoto 4.1.0 in the table of versions of the site**, with its DOI on Zenodo,
  [10.5281/zenodo.24733802](https://doi.org/10.5281/zenodo.24733802), beside 4.0.0.

### Changed

- **Links that leave ReMoto open in a new tab** (commit `a0dac86`): GitHub, Zenodo, the DOIs and
  the papers, the 269 such links of the site and of the guide, with `rel="noopener"`. The simulator
  and the page of the API already opened theirs, GitHub, in a new tab. `ExternalLinksTest` keeps it.
- **Each release in this file gives the hour it was cut** (commit `4916933`), in the English way
  and with its offset, as "4.1.0 (2026-12-01, 6:49 PM UTC-03:00)"; `scripts/deploy.sh` writes it.

## 4.1.0 (2026-12-01, 6:49 PM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.24733802](https://doi.org/10.5281/zenodo.24733802).
Engine version: `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1`.

### Results changed

These five changes correct defects of implementation, not modelling choices, and for that reason
they went into the `legacy` engine instead of a new one. The parameters of the public scenarios
were fitted before them and have not been refitted. To reproduce the published behaviour of the
original models, use release 4.0.0.

- **Synaptic events that arrive in the same integration step no longer lose charge** (`syn2`,
  commit `889a890`). `SynapseGroup` overwrote the initial condition of the conductance when a
  second event started or ended in the same step, so every coincident event after the first
  delivered less than it should. Measured on an isolated synapse at the default step of 0.05 ms,
  the integral of the conductance of N coincident events fell short of N separate events by 6.53%
  (N = 2), 9.79% (N = 4) and 11.42% (N = 8). In a network the loss grows with the step, because a
  coarser step makes more arrivals coincide, and this was the cause of the output rising when the
  step was refined. In the stretch-reflex scenario (configuration 24) the mean soleus force at the
  default step rose 17.3%, averaged over four seeds. The H reflex, which is monosynaptic, is where
  it shows most: near threshold it went from absent to present. 37 of the 45 public-scenario
  references changed; the 8 that did not have no synaptic event to lose.
- **The soma spike instant is interpolated inside the step** (`int1`, commit `f34feeb`). A spike
  used to be stamped at the grid point where its condition first held, so the refractory gate could
  only open on a multiple of the step: with a 5 ms refractory period and a 0.05 ms step the
  shortest interval was 5.05 ms, a ceiling of 198.02 Hz instead of 200 Hz. Spike times, and
  everything timed from them, moved by a fraction of a step.
- **Transcendental functions go through `StrictMath`** (`strict1`, commit `f0b13ea`). `Math.pow`
  and `Math.exp` are allowed a platform-specific result, and the same scenario with the same seed
  gave different output on different architectures: before the change the engine suite matched its
  references in 59 of 59 cases on x86-64 and in 50 of 59 on arm64. The output is now identical on
  Linux, Windows and macOS arm64, at a cost of 11.8% in simulation time.
- **A nerve stimulation follows the modulation it declares** (`nrv1`). The signal that modulates
  the frequency of the train was built from the window, the amplitude and the frequency of the
  stimulus itself, not from the modulating columns of the configuration (`TINI`, `TFIN`, `AMP`,
  `FREQ`), which were read and never used. A nerve with a modulation shape therefore stimulated at
  its frequency plus its amplitude in mA, over its whole window. Of the public scenarios only
  `projectfr-antidromic-stimulation` has one: it declares 60 Hz and 20 mA, with +60 Hz from 200 to
  300 ms, and it stimulated at 80 Hz throughout, 17 pulses 12.50 ms apart. It now stimulates every
  16.67 ms until 200 ms and every 8.33 ms after, 19 pulses, and each motor unit of the soleus fires
  19 times instead of 17. Found by the test campaign. No reference changed: the public scenarios are
  checked over their first 40 ms, before this one stimulates, and no configuration of the original
  database has a modulated nerve; `NerveModulationTest` pins the behaviour.
- **The Hill muscle no longer oscillates when it is strongly activated** (`hill1`, commit
  `7741b26`). It advanced by explicit Euler — the stages of a Runge-Kutta were computed and
  discarded — and the slope of the force-velocity relation, acting as a damper on the muscle mass,
  made that unstable once λ·dt passed 2: in the soleus, at the default step of 0.05 ms, from
  about 43% activation. Above it the muscle oscillated with a period of two steps: at the
  maximal-voluntary-contraction command of `aidp-force-task-s0` the exported muscle force
  alternated by 53% from one sample to the next and the muscle acceleration reached 1040 m/s²,
  where a 0.025 ms step gives 0.002 m/s². The joint torque, which comes from the tendon, did not
  alternate; the spindle did: the Mileusnic model takes the muscle acceleration, and answered with
  Ia bursts of up to 450 Hz, which the stretch reflex turned into recruitment. The velocity now
  takes the damping implicitly, linearised, and the exported force and acceleration are those of
  the state instead of the last trial point. `HillMuscleStabilityTest` pins it. What moved, measured
  by the test campaign:
  - `estiramento-tornozelo`: the soleus was already oscillating before the stretch (activation
    0.60, now 0.27, because the reflex no longer feeds the oscillation). The Ia now **pauses on
    shortening** — spindle output 2.9 Hz against 20.3 Hz on the plateau, where it averaged 577 Hz
    with peaks of 2425 Hz — and stays under 29 Hz after the first 300 ms.
  - The bistability that `PersistentInwardCurrentBistabilityTest` pinned for invariant 11 was the
    oscillation: the active network crossed the line on the way up and the spurious Ia kept its
    units on. It now keeps 10% of the excursion, not 84%; the PIC still amplifies the response
    to the same input four times.
  - The gamma order of the afferents now does what the theory says: CV2 0.20 for order 25 and
    0.81 for Poisson, where the oscillation had brought them to 0.62 and 0.70.
  - The 13 public scenarios with a Hill muscle changed reference: the six `aidp-*`,
    `estiramento-tornozelo`, `modelo-completo`, `projectfr-ankle-impedance`,
    `projectfr-hill-muscle`, `projectfr-isometric-closed-loop`, `projectfr-muscle-spindle` and
    `projectfr-postural-control`. None of them reaches the unstable range in the 40 ms the
    references cover: there the reference moves by the difference between the two integrators.
  Not changed: the force-velocity relation switches branch at 0.1 L0/s, where the two formulas
  differ by 3% (they meet at 0); a fibre lengthening at about that speed still alternates, by up
  to ~48 m/s². The Fortran ReMoto_AIDP does the same.

Runs produced by a build between 2026-11-28 and 2026-11-29 carry the previous engine version,
`remoto-legacy-2b5-rng1-syn1`, although some or all of these changes were already in the code: the
suffixes were added to the version after the corrections, in commits `6450ad2` and the one that
follows it. For those runs the creation date in the manifest is what tells them apart.

### Added

- **The command line warns when `--duration-ms` outlasts the task of the scenario.** The option
  lengthens the run but not the commands, which act only inside their own windows (`TINI`–`TFIN`,
  or `START`–`STOP` for a nerve). A scenario whose command ended at 6 s, run for 30 s, had 24 s
  without the command, and the run still completed normally, with nothing to tell it apart. The
  test campaign lost a batch of 30 s runs to this. `run`, `sweep` and `converge` now print a warning
  when the commands lasted until the file's own duration and the new duration goes past them; a
  scenario that already ended its commands early, such as an H reflex, is left alone. The run is
  not changed.
- **The command line stops a run that will not fit in memory, at the start and with the `-Xmx` to
  use.** Memory grows with the simulated time, and a 30 s position or force task needs about 8 GB,
  more than the default heap of a 16 GB machine. Such a run printed progress for
  up to two hours and died of `OutOfMemoryError` near the end; the test campaign lost three runs
  that way, at 90%. The web application already had a guard that projects the growth and stops
  the run in its first few percent; it moved to `remoto-core` and now serves `run`, `sweep` and
  `converge` too, which exit with code 3. On the default position task, with a 768 MB heap, it
  stopped the run after 2 minutes; its straight line, 6.8 GB at 30 s, matches a measured 3 s run
  within about 2%. The guard now asks a quarter more than the line, in the web application too: the
  stores grow their arrays in steps of 50%, all series at once, and writing the results copies each
  series again, so a line through the run itself ends below what the end needs, by up to about 15%
  by that estimate and by about 11% on a 30 s force task (7849 MB live at the end, measured, against
  7055 MB on a line through the run's point at 8 s with the network's fixed cost taken from another
  run). Results do not change.
- **The provenance of a run on the results panel and in the PNG** (commit `9c8b2c1`). The panel
  shows the scenario, its SHA-256, the seed, the engine version and when the run finished; the PNG
  is named `<graphic>-<run>.png` and has the run, seed, engine and scenario hash drawn under the
  plot. Before, every figure was `chart.png`, with nothing to trace it back to its run.
- **Number fields of the editor declare their valid range** (commit `bc0ff47`): shown next to the
  label, checked while typing, and refused on save (a duration of 0, a blocked fraction above 1, a
  negative synaptic value) or, where the original handler brings the value to a limit, reported
  by the save.
- **A run opens on the graphic its scenario is about** (commit `5bb91a4`): the EMG of the muscles an
  active nerve stimulus reaches (H reflex, M wave), the joint angle of a position task or a
  pendulum, otherwise the force of the first muscle that makes one; a flat series is skipped. The
  screen used to open every run on "Muscle Velocity" of the soleus, a flat line at zero in an
  isometric run.
- **The way back from a run** (commit `5bb91a4`): a link to the scenario that made it (in the public
  list, or in the editor for one of your own) and **Run again**, which runs the stored
  configuration, seed included, as a new simulation. The address keeps `?run=<id>` while the run
  is open, so a reload or a link reopens it, and `?scenario=<id>` opens the list on that scenario.
- **Keep a run** (commit `5bb91a4`): a pin in the run list; the automatic cleanup skips a kept run.
  The page now has a "My data in this browser" block with **Export all** and **Erase all**,
  which the API had and no page offered.
- **Queue and time left** (commit `5bb91a4`): a waiting run shows the slots in use, the runs waiting
  and how many of your own come before it; a running one shows about how long is left. Both are
  read out by screen readers as they change.
- **Portuguese names and descriptions of the public scenarios** (commit `9fb02a7`), on a page in
  Portuguese; the search matches the words of either language. The descriptions are the entries
  of the Portuguese scenario guide, and a test fails when the two drift apart.
- **The page says why when a library from the CDN does not load** (commit `770e736`): uPlot (no
  graphic can be drawn; the tables and the CSV still work) or htmx (the lists cannot load).
- **The scenario guide opens each scenario in the simulator** (commit `dde396a`): every entry, in
  both languages, ends with a link to `simulator/<language>/?scenario=<id>`, which opens the list
  on that scenario. `site-publish.mjs` keeps the query when it points the GitHub Pages mirror at
  the server.
- **A finished example on the welcome panel** (commit `905d338`): **Open an example** puts a
  finished run of the H reflex and M wave scenario in your list and opens it, with no wait. The
  server computes it in the background after it starts and keeps it under `<data-dir>/examples`,
  named after the engine version and the hash of the scenario, so a new engine or an edited
  scenario makes a new one and the old one is removed. Until it is ready the button runs the
  scenario, as **Run** would. `remoto.example.scenario-id` chooses the scenario (empty: no example).
- **A group of teaching scenarios in the simulator** (commit `2b47a2a`, issue #23). The list of
  public scenarios opens with "Teaching scenarios" ("Cenários de ensino"): the four scenarios of
  a computational teaching assignment, which stay in their themes too. Since a
  scenario can now be in two groups, the groups no longer show how many scenarios they have. The
  lesson plan, a guide page per scenario for the class and the variations for the students, which
  the issue also asks for, are still open.
- **The purpose of each group of scenarios, under its name** (commits `4ebd539`, `d4c1095`). Each
  group of public scenarios says what its scenarios let one study: two lines while the group is
  closed, the whole text when it is open, in view on a phone too.
- **The simulated time of each run in "My simulations"** (commit `aaef08d`). Under the name of
  each run, the list says how much time it simulates ("50 ms simulated", "6.0 s simulated"), as
  the card of its scenario does; the run time beside it says how long the server took. It is the
  duration of the configuration the run was made with, read once per configuration. The stored
  format of runs does not change.
- **A home page for the simulator** (commits `96e72d9`, `d4c1095`). While no simulation is open,
  the page has a main action, "Open an example", with "Choose a scenario" beside it and a drawing
  of the result; four steps side by side (choose a scenario, edit a copy of it, run it, analyze and
  export), which name the buttons as keys with the labels the buttons have; and, for who comes
  back, the last three simulations, a click from their results.

### Fixed

- **The editor again says when a neuron quantity was limited on Neural Elements** (commit
  `bc6aa96`). Since the screen names the pool in the group title, the label "S — Quantity" repeats
  in every pool, and the save report skipped repeated labels: 5000 typed and 1000 saved got
  "Saved." with no warning. The report now tells the cells apart by group and names the pool.
- **Memory no longer grows with the simulated time: the stored series go to disk during the run**
  (commit `74baed7`). Every stored sample stayed in memory until the end, one object per sample
  for the signals of the stored neurons and the force of the stored motor units: about 290 objects
  per step in the default position task, 175 million in 30 s, most of the 6.5 GB such a run needed.
  The guard added in this release only stopped that run early. Each run now writes its stored
  series to one temporary file, in blocks of 4096 rows, and reads them back when the results are
  written; the file is deleted at the end. It goes in the run directory on the command line and in
  `<data>/tmp` in the web application, outside the areas and their quota. On
  `remoto-25-position-task`, 30 s, the run now finishes with `-Xmx1g`: the heap stays between 340
  and 430 MB during the simulation and peaks at 847 MB while the results are written. The cost
  moves to disk, about 3.6 GB while a 30 s run lasts. Results do not change: the bits written are
  the bits read, checked output by output on 500 ms of scenario 17.
- **`converge` measures in the scenario's own window** (commit `1934f68`). It averaged the force
  and counted the spikes over the whole run, for every scenario, so a scenario whose input starts
  late was measured over the silence before it. In the test campaign a fixed first second compared
  two empty windows for scenario 42, whose command starts at 3 s. The window now starts where the
  first timed input starts (descending command, injected current, nerve stimulation or imposed
  signal) and ends at the end of the run, because a response follows its input. A scenario with no
  timed input is measured over the whole run, as before. `--window-ms FROM:TO` sets the window by
  hand. A run that ends before its window starts is refused before simulating. The report says
  where it measured, and why.

- **Results screen: a zoomed axis no longer changes the statistics** (commit `f330207`). Limiting
  the vertical axis discarded the samples outside it before the mean, the standard deviation and
  the FFT were computed, and the FFT then ran on a series with gaps. The analysis window is now set
  by the horizontal limits only.
- **Results screen: reducing a series for display keeps its peaks** (commit `f330207`). The
  reduction took one sample per stride and could miss every peak of an EMG or of an action
  potential; each bucket now contributes its minimum and its maximum.
- **The CSV download has every point** (commit `f330207`). The screen and the API said so, and the
  file was reduced to at most 200,000 points per series.
- **Stored motor-unit forces are complete when the storage interval is larger than one step**
  (commit `ca46a2c`). All stored units shared one sampling counter, and with an interval of 2 half
  of the per-unit force curves were silently missing. The default interval of 1 was not affected.
- **The standard deviation of a sweep measure no longer cancels** (commit `4fa3e15`). It was
  computed as a difference of two large, nearly equal sums; it is now accumulated from deviations.
- **A conductance that becomes NaN stops the simulation** (commit `911fe2a`), naming the channel,
  the instant and the parameters, instead of being replaced by the last value and hidden.
- **A scenario that names an engine that does not exist is refused when it is validated** (commit
  `56d99b6`), not when it runs.
- **A triangle or trapezoid signal longer than its shape is refused.** Past `2 × width` (triangle)
  or `3 × width` (trapezoid) the fall of the shape has no floor and keeps going down until the end
  of the window: shortening only the ramp of the ankle trapezoid in `estiramento-tornozelo` to
  10 ms took the joint to −135°, and the run completed as DONE. The validator now refuses such a
  window, or a zero width, and says which `TFIN` or `width` fits. The fall is not clamped at zero:
  that would change a formula the original left unclamped, a decision for the authors. No public
  scenario changes; the one with such a shape fits.
- **The messages that explain a refusal come in the language of the interface.** The validator,
  the series parser and the import of a run answered in Portuguese, and the checks of the nerve,
  neuron and conductance values in English, whatever language the page was in. They now go through
  one table of texts in the core, which the web application translates per request; the command
  line keeps printing them in Portuguese.
- **A synapse without a row of synaptic dynamics no longer rewrites the row of another one.**
  `Configuration.getDynamicType` answers "no dynamics" for such a synapse, and wrote that answer
  into the last row of the table instead of a row of its own. While the network was built this
  happened in 34 of the 45 public scenarios, always to the row of TA Ia→MN. Counted synapse by
  synapse, no synapse received a type other than its row's, because that row is already without
  dynamics wherever it has synapses: no result changes, and the engine version stays. A scenario
  whose last row was depressing and had synapses would have lost the depression of the synapses
  built after the first miss. The editor did save the rewrite (a depressing row stored as one
  without dynamics); it was worked around in the editor in `bc0ff47` and is now fixed at the
  source.
- **Editor: saving a screen stores what was typed** (commit `bc0ff47`). Posting every screen of
  the 45 public scenarios back untouched found four rewrites nobody typed: the Synapses screen
  stored a depressing synapse as one without dynamics; the Motoneurons and Interneurons screens
  froze the default stored neuron into a fixed choice; every screen rounded values to ten
  significant digits; Injected Current stored a missing signal code as "none". An inactive nerve no
  longer lengthens the run, and after a save the page lists every value stored differently from
  what was typed, instead of a plain "Saved.".
- **Editor: a refused value no longer loses the rest of the form** (commit `bc0ff47`). The screen
  came back from the stored scenario; it now comes back with what was typed, still unsaved. Every
  screen warns, with text, before its unsaved changes are left behind, and the Run button says
  that the run uses the saved scenario.
- **Results screen: the FFT is offered only on series sampled at a constant step** (commit
  `e8525c1`). On spike times, rates, intervals and phase plots it showed frequencies that are not
  in the signal, and the sampling interval came from the first two samples only.
- **Results screen: the afferents' "Mean Firing Rate" is named after the receptor** (commit
  `4d1888c`). It is the output of the muscle spindle (or of the Golgi tendon organ), one rate per
  muscle, and was titled with the neuron chosen, so with one afferent selected it read as that
  afferent's own rate.
- **Results screen: Hold On refuses a graphic with other units** (commit `1cc70a2`), instead of
  drawing it against the axes of the first one.
- **Results screen: stacked subplots share the time axis** (commits `7d436ec`, `181f915`, `91db422`). Each one
  scaled time to its own data, so a spike at 120 ms stood above 150 ms of the force below it, and
  the cursor moved in one subplot only. The subplots against time now share the range of time, the
  cursor and the zoom, and line up to the pixel; a subplot with its own X limits keeps them. The
  current subplot, the one Download CSV and Download PNG take, is marked and named on the buttons,
  and a click on a heading picks another; a ready-made layout no longer leaves the downloads stuck
  on its first subplot.
- **Results screen: an answer that arrives late is no longer drawn** (commit `7d436ec`). Every
  change of a menu sent a request that could not be cancelled, and a slow answer arriving last was
  drawn under menus showing another choice. A new request now cancels the one before it, a late
  answer is dropped, and a subplot waiting for its answer is shown as such.
- **Results screen: the EMG filter band is checked against the sampling rate** (commits `7d436ec`,
  `2497298`). A band reaching half the sampling rate, a lower cut of 0 Hz (NaN in the "1st2nd"
  filter) or a band upside down was drawn as an EMG; the server now refuses it and says the limit
  of the run. Chart height and font size are refused out of range, and the statistics carry the
  unit of the y axis, on screen and in the CSV.
- **A deleted run no longer stays on the panel** (commit `7d436ec`). Deleting the open run left its
  graphics, downloads and provenance on screen, and opening a deleted run said "no connection". The
  panel now clears and says the run no longer exists.
- **A cancel that arrives during the engine's last step ends the run as cancelled** (commit
  `ac20382`), not as completed.
- **The notice about what is kept described the wrong rule** (commit `5bb91a4`). It said scenarios and
  simulations were deleted after 30 days without use; a finished run is deleted 30 days after it
  ends, whatever the use, unless it is kept. The notice now gives both rules.
- **Results screen in Portuguese** (commit `9fb02a7`): its labels were English in the script whatever
  the language of the page.
- **The language of the site carries into the simulator** (commit `9fb02a7`): the English pages of the
  site linked to `simulator/`, which fell back to the language of an earlier visit; they link to
  `simulator/en/`, as the Portuguese ones link to `simulator/pt/`.
- **Accessibility of the editor and the lists** (commit `9fb02a7`): the fields of the legacy screens
  have an accessible name (row and column), table headers declare their scope, and the name
  column of a wide matrix stays in view when it scrolls sideways.
- **Contrast** (commit `9fb02a7`): the "done" and "running" status pills were below 4.5:1; four colours
  of the chart palette were below 3:1, with red next to green. Every series after the first now
  also has its own dash, so series are not told apart by colour alone.
- **uPlot and htmx are served by the simulator** (commit `18610fd`), from `static/vendor`, with their
  licences and the same SRI hashes, instead of from a CDN: offline, behind a firewall that blocks
  third-party domains, or from an archived release, the page had no charts and no lists.
- **The results menu, chart titles, axes and legend in Portuguese** (commits `b48b530`, `ac57ab6`):
  they were built on the server with the English names of the original screen ("Biomechanical
  Elements", "Soleus", "Muscle Velocity", "Time [ms]") whatever the language of the page. The
  codes the page sends back and the CSV downloads are unchanged.
- **A run of a public scenario is shown under the name the scenario list gives it** (commit `9a41817`).
  On a page in Portuguese the list of runs and the heading of a run kept the English name stored
  in the run, under the Portuguese name of the same scenario in the list beside it. Only the
  display changes: the manifest, the export and the provenance keep the name the scenario ran
  under, and `GET /api/runs` adds `displayName`.
- **The simulator has the corners and shadow of the site** (commit `8feecfb`): 4px panels and 2px
  buttons, fields and tags, with the site's long, soft shadow, instead of 10px cards, 6px buttons
  and pill-shaped tags. A test reads both style sheets, so the two cannot drift apart unnoticed.
- **The time constant of the motoneuron characterization is the slow component** (commit
  `fc19df1`). `MotoneuronCharacterization.timeConstant()` returned the time to 63.2% of the steady
  state under a subthreshold step. In a single compartment that is the time constant; in the ReMoto
  motoneuron, soma and dendrite coupled with the low specific resistance soma of the step model, it
  is the fast charging of the soma. Simulated in the soleus of scenario 17 it is 0.3 to 3.3 ms,
  against the 10.4, 8.0 and 5.9 ms that Zengel et al. (1985) and Table 5 of Cisi and Kohn (2008)
  give for S, FR and FF; the slow component, now fitted on ln(V∞ − V) from 20 to 80 ms after the
  step, is 10.6–11.5, 8.1–9.5 and 6.1–6.5 ms. The old measure stays as `chargingTime63()`. No
  output changes: the class is used by its own test only.
- **"My simulations" fits its panel, with the buttons of each run always in sight** (commit
  `144de87`). In the sidebar the list was a table wider than the panel, so the keep, export and
  delete buttons were cut at its right edge or hid behind a horizontal scroll, and on a phone the
  time and the buttons were out of sight; the name broke in four or five lines. Below 40rem of its
  own width each run is now a card, with the name and its buttons on one line and the status, the
  date and the time below; wider, it stays a table with the buttons side by side. Checked from
  320 px to 1920 px, in both languages.
- **The list of runs says when a run was created with the year, and names its run time** (commit
  `8964e22`). The creation was "30/11 22:42:47", without the year; it is now the date on one line
  and the hour below, each language in its own way (30/11/2026 and 22:52:07 in Portuguese,
  11/30/2026 and 10:52:07 PM in English). The column of how long a run took, "Time", is now "Run
  time" ("Tempo de execução"), the words of the guide; not "Duration", which in ReMoto is the
  simulated time.
- **The top of the simulator fits a phone, and the example is a bold link** (commit `afd4bfc`).
  On a phone the bar of the places, GitHub and the languages was wider than the screen: the
  languages ran past the edge and the page scrolled sideways. The languages now move up beside the
  version, and the places and GitHub take a line of their own; a tablet and a desktop look as
  before. "Open an example" on the welcome panel had the look of the main action; it is now a bold
  link, which also wraps on a phone instead of running past the panel.
- **The command line says at which fraction of the simulation it stopped a run that will not fit in
  memory, and after how long** (commit `6fa2ca0`). The message said of every such run that it was
  stopped at the beginning, before spending all the time. The projection of the memory is redone
  as the run goes, so a run whose activity grows crosses the limit late: a 12 s ramp of the
  descending drive, under `-Xmx4500m`, was stopped at 80%, after 8 minutes. The terminal and the
  `error` field of the manifest now give the fraction and the time since the run started; the
  manifest says "this JVM allows" instead of "this server allows". Results do not change.
- **The progress of a running run fits a phone** (commit `b423340`). The status, the bar and the
  time left were one line of some 430 px in a panel of 317: the page scrolled sideways and the time
  left was cut. Up to 560 px they now wrap, with the bar giving way; wider, they look as before.
- **The web page, too, says at which fraction the server stopped a run for lack of memory, and
  after how long** (commits `179e902`, `1c946fc`). It said only how much memory the run needed and
  how much the server allows, so a run stopped at the start could not be told from one stopped near
  the end. The `error` field of the manifest now ends with "stopped at 80% of the simulation, after
  8 min 3 s", written by the same code for the server and the command line, and the page says it in
  its language. Runs stored before keep the old text. Results do not change.
- **`docs/current-version.md` no longer says that the afferents respond to the movement in the
  position tasks** (commit `07456cf`). With the default muscle the spindle is integrated there, but
  the muscle keeps its normalized length at 1 while the ankle moves, so the afferents fire without
  responding to the angle: measured in `remoto-25-position-task`. Results do not change.
- **The texts of scenarios 26 and 27 no longer promise what the spindle does not do** (commit
  `7bd35e4`). The guide and the Portuguese text of the simulator asked to look at the group II
  afference against the length of the muscle, and called 27 a demonstration of the Ia loop; with the
  default muscle the spindle does not see the movement, so they now say that the afference does not
  follow it and that the Ia afferents give a steady excitation. Results do not change.

### Changed

- **Production runs tagged releases only.** A push to `master` runs the tests and leaves the
  public server alone; a tag `vX.Y.Z` runs the tests and deploys. Until now every push to `master`
  went to the public server, so the simulator changed behaviour several times a day under a version
  that could not be cited. The GitHub Pages mirror of the site still follows `master`, so that the
  site can be read between releases. The procedure is in [RELEASING.md](RELEASING.md).
- **The command line reports its version from the jar**, and the engine version with it, in
  `remoto --version`. The version used to be typed into the source and had stayed at the release
  it was typed for.
- **The command-line jar is `remoto-cli/target/remoto-cli.jar`**, without the version in the file
  name, so that the commands in the documentation stay valid from one release to the next.
- **The scenarios of each group are in alphabetical order, and every title starts with a capital**
  (commit `2b47a2a`). The order is that of the titles in the language of the page, by the rules of
  that language. The two titles that started with a lower case are shown with a capital; the
  scenario files keep their names, by which copies and runs are recognized.
- **The conditioned H reflex is titled "Conditioned H reflex (reciprocal inhibition)"** (commit
  `1282e94`), without the name of a course in front, in the scenario file, the simulator, the guide
  and the site. The id stays `ia880-h-reflex-conditioning`. No output changes. A copy or a run
  saved before under the old name is still recognized as of this scenario (see below).
- **The descriptions of the scenarios, the site, the README and this file name no course**
  (commit `d23f7a1`): the teaching scenarios are said to come from "a computational teaching
  assignment". The ids and the names of the classes in the tests stay as they are. No output
  changes.
- **The titles of the scenarios no longer start with the project they came from** (commit
  `102c389`). The 24 titles that started with projectFR, ReMoto_AIDP, Demo 2 or Default ("Padrão"
  in Portuguese) lose that prefix, which said where the scenario came from and not what it is:
  "H-reflex and M-wave curve", "Force task (S0, healthy)", "Soleus contraction". The scenario
  files, the simulator, the guide, the site, `docs/current-version.md` and the README change
  together; the guide still tells where each scenario comes from, and the ids keep their names. A
  copy or a run made under the old title is still recognized as of its scenario. No output
  changes.
- **In the simulator, the logo leads to the home page of the simulator** (commit `612dba8`), in
  its home page, the editor and the page of an error; it led to the site, which stays one click
  away as "Project" in the bar. In the page of the API it still leads to the site.
- **The simulator looks like the site, and its sidebar is two tabs** (commit `d4c1095`). The top
  of every screen is the bar of the site (places as text, the languages as a switch; the version
  goes to the foot of the page), and the colours are those of the site. The sidebar is one panel
  with the tabs "Scenarios" and "My simulations", one list at a time, with the count of the
  simulations on its tab; "My data in this browser" (was "Your data") is at its foot. On a scenario
  card, "Run" is the main action and copy, export and delete are in a "⋯" menu. The page stops
  growing at 1560 px. The guide of the site has new screenshots.
- **"Import…" in the same place in both lists** (commits `c54fbd5`, `d4c1095`): at the right of
  the first line of "Scenarios" and of "My simulations"; the one of the scenarios was inside the
  tab "My scenarios". The same file can be imported again.
- **The first place of the bar is "Project"** ("Projeto"; commit `a820649`), not "The model", in
  the site, the guide, the simulator and the page of the API: the home page of the site has the
  model, its versions, the scenarios, the papers and the credits, and its own menu starts with "The
  model".
- **The editor has no "Miscellaneous" screen** (commit `f0e520d`). The loose constants of the
  original model, which it kept in one list inside Biomechanical Parameters, are now on the screen
  of what each one rules, in a part that says it holds for every pool: the refractory periods on
  Motoneurons, Interneurons and Sensory Fibers, with the spread of the thresholds, the
  neuromodulation level and the spontaneous firing of the Renshaw cells; the declining factors of
  the Renshaw loop on Synapses; the thickness of the muscles and of the skin, the attenuation of the
  MUAP and the noise on Electromyogram; the spread of the axon thresholds and velocities on Nerve
  Stimulation. Their labels are now in Portuguese too. Nothing that is saved changes, and no
  result.

## 4.0.0 (2026-11-24, 9:49 AM UTC-03:00)

Archived on Zenodo: [10.5281/zenodo.24501093](https://doi.org/10.5281/zenodo.24501093).
Engine version: `remoto-legacy-2b5-rng1-syn1`.

The files of this release report the software version `4.0.0-SNAPSHOT`, in the pom and in the
name of the jars: the tag was cut before the version was set to `4.0.0`. The archive on Zenodo
cannot be changed. It is release 4.0.0 all the same, and the engine version above is what
identifies its results.

The reference release for the published behaviour of the original models: the original numerical
code with a seeded random source (`rng1`) and with the decay of the synaptic conductances restored
to the closed-form solution that was in force when the published work was configured (`syn1`).
The second difference is large. A change made to the parent repository in December 2016 left the
synaptic conductance frozen between events; restoring the decay took the default soleus scenario
from 4490 to 3266 spikes in one simulated second, and its mean force from 436 to 302 N (commit
`980740d`).
What this release contains is described in [docs/current-version.md](docs/current-version.md).
