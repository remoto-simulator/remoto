# Model notes

Technical context for anyone reading the code and the tests: what the engine does, what has been
measured about it, and what is deliberate. The `remoto-core` tests point here when the *why* of an
assertion does not fit in a Javadoc. Every note is verifiable with the tools and the tests it
names.

This does not replace the published work, which is listed under
[How to cite](README.md#how-to-cite). Where the model surprises you, the note says whether it is
fidelity to the original ReMoto or a consequence of the modernisation.

## The validity matrix

What ReMoto reproduces and what it does not, one row per measure: the data it was checked against,
the result, the condition of the measure and where the comparison is recorded, with its numbers and
its engine. This table decides which measures can be the target of an inference (issue #112). A
measure that does not reproduce, or was not checked, is not one. Every new comparison adds or
updates a row ([CONTRIBUTING.md](CONTRIBUTING.md)).

The status is what the comparison found, in its condition only:
- **reproduces**: inside the spread of the people, or of the published values;
- **does not reproduce**: outside it;
- **open**: the comparison was made, but what it shows depends on something the model does not
  represent;
- **absent**: the model has no mechanism for the measure;
- **not checked**: open data exist and an issue names them, but no comparison has been made.

"As published" is the public scenario unchanged; a row of a variant names what was changed.

| Measure | Scenario | Reference (licence) | Result: ReMoto against the reference | Condition | Status | Record |
|---|---|---|---|---|---|---|
| Membrane time constant of the S, FR and FF motoneurons, slow component | configuration 17, soleus | Zengel et al. (1985); Cisi and Kohn (2008), Table 5 (published values) | 10.6–11.5, 8.1–9.5 and 6.1–6.5 ms, against 10.4, 8.0 and 5.9 ms | a subthreshold step of current; `ln(V∞ − V)` fitted from 20 to 80 ms after it | reproduces | `CHANGELOG.md`, the time constant of the motoneuron characterization |
| Recruitment threshold in a trapezoidal contraction (TA at 10 to 80% MVC; SOL, GM and GL at 10, 30 and 50%) | A11 and A12 as published | Caillet et al. (2023), Avrillon et al. (2024), Hug et al. (2021, JAP) (CC BY 4.0) | median 0.19 to 0.23 of the level, against 0.34 to 0.86; 0.31 to 0.89 with only the K largest units that fire, K the number the people's decompositions found | seeds 1 to 5, step 0.05 ms | open: which units a decomposition finds (in MyoGen's EMG, one grid finds the units near the surface, with thresholds of 0.28 to 0.43 of the level) | sections 15 and 34 |
| Units that the decomposition of one grid over the TA finds at 30% MVC, and their recruitment thresholds | A11 as published, its discharges made into the EMG of a grid of 64 electrodes by MyoGen 0.13.0 (`myogen_hdemg.py`: a cylinder of the area and the fibre length of the TA, with MyoGen's tissues of a hand muscle) | Avrillon et al. (2024), S1, decomposed by pyremoto (CC BY 4.0); the people of section 15 | 13 to 15 units kept on the grid, 11 to 13 of them true units (median RoA 0.98 to 1.00), all within 12.4 mm of the middle of the grid, against 117 kept on four grids and 16 to 31 edited units per grid; the units found have thresholds of 0.28 to 0.43 of the level (all the units that discharge, 0.24 to 0.26), against 0.51 (0.47 to 0.73) | seeds 1 to 3, step 0.05 ms; a tenth of the fibres (with a fifth, seed 1: 16 kept, 13 true); white noise 20 dB below the EMG; the plateau | open: the volume conductor and its tissues are MyoGen's, not measured in the TA | section 34 |
| Units that the decomposition of one grid over the TA finds at 10, 30 and 50% MVC, and the accuracy of their trains | A19 at the levels of section 15.2, its discharges made into the EMG of a grid of 64 electrodes by `pyremoto.hdemg` (issue #165: the planar conductor of Farina and Merletti, 2001, with the values of Farina et al., 2008) | Avrillon et al. (2024), S1, decomposed by pyremoto (CC BY 4.0) | 12 to 18 units kept on one grid; 7 to 9 of them true with the noise 20 dB below the EMG and 13 to 16 with 30 dB (median RoA 0.97 to 1.00, median precision 1.00), all within 5.5 mm of the skin; against 94 to 117 kept on four grids and 71 to 88 edited, 18 to 22 per grid | seed 1, step 0.05 ms; 10 s; white noise 20 and 30 dB below the EMG | open: the noise of the people's grids and the amplitude of the MUAPs were not compared | section 36 |
| Rate at recruitment, SOL and GM, at the people's thresholds | A12 as published; A22 (`recruitment-triceps-trapezoid-calibrated`) | Hug et al. (2021, JAP) (CC BY 4.0) | A12: within 1 Hz of the people, 6.8 to 9.1 Hz against 6.0 to 9.3 Hz. A22: 6.3 to 8.2 Hz, inside the range of the people except the SOL at 10% (6.3 Hz, against 5.1 to 6.0 Hz). A22 with the continuous membrane (issue #143), its command at the same torques, seed 1: 8.2 to 9.9 Hz, above every person except the GM at 50% | seeds 1 to 5, step 0.05 ms; A22 at 10, 30 and 50% of its own maximal torque | reproduces; does not reproduce with the continuous membrane | sections 15, 15.3 and 2.1 |
| Rate–force slope and plateau rate, SOL and GM, at the people's thresholds | A12 as published; A22 (`recruitment-triceps-trapezoid-calibrated`) | Hug et al. (2021, JAP) (CC BY 4.0) | A12: slope about twice that of the people in the SOL and 1.3 to 1.9 times in the GM; plateau 4.6 to 6.0 Hz (SOL) and 2.4 to 3.4 Hz (GM) faster than the people, above every subject. A22: in the GM the slope at the three levels and the plateau at 30 and 50% inside the range of the people, the plateau at 10% 0.5 Hz above every subject; in the SOL the slope inside at 50% and up to 0.10 Hz per % MVC above at 10 and 30%, the plateau 1.7 to 3.6 Hz faster than the people, above every subject. With the continuous membrane (issue #143), seed 1, in the GM the slope 0.50 to 1.56 Hz per % MVC and the plateau 15.5 to 17.4 Hz, above every subject at every level | seeds 1 to 5, step 0.05 ms; A22 at 10, 30 and 50% of its own maximal torque | does not reproduce (A12; A22 in the SOL; A22 with the continuous membrane); reproduces (A22 in the GM, except the plateau at 10%) | sections 15, 15.3 and 2.1 |
| Rate–force slope, TA, at the people's thresholds | A11 as published | Caillet et al. (2023), Avrillon et al. (2024) (CC BY 4.0) | 0.56, 0.44 and 0.32 Hz per % MVC at 30, 50 and 70%, against 0.53, 0.41 and 0.32; 0.30 at 80%, against 0.48 (70 and 80%: one subject) | seeds 1 to 5, step 0.05 ms | reproduces (30 to 70%) | section 15 |
| Rate at recruitment and plateau rate, TA, at the people's thresholds | A11 as published; A11 with the keys of A19 (issue #159), its levels calibrated again | Caillet et al. (2023), Avrillon et al. (2024) (CC BY 4.0) | A11: the units start at 6.7 to 7.3 Hz, against 9.9 to 16.8 Hz, and from 50 to 80% fire 4 to 10 Hz below the people on the plateau (70 and 80%: one subject). With the keys of A19: they start at 7.6 to 8.5 Hz, and on the plateau fire 1 to 3 Hz below the people from 50 to 80% and 3.5 Hz above them at 30% | seeds 1 to 5, step 0.05 ms; 30 to 80% MVC | does not reproduce | sections 15 and 15.2 |
| ISI CV and discharge rate of the units in a sustained plantarflexion | `projectfr-force-variability` as published (46.8% MVC) | Hug et al. (2021, JAP), the standing heel raise (CC BY 4.0) | ISI CV 0.04, against 0.14 to 0.21; about 20 spikes/s, against 8 to 10 | seed 1, 6 to 16 s; the tasks differ | does not reproduce | section 11 |
| ΔF of the persistent inward currents in a triangular contraction of the TA to 20% of the maximal torque | A13 as published | OSF 3maut, the young adults (CC BY 4.0) | −0.08 [−0.59, 0.43] spikes/s over 382 units (medians of the seeds −0.24 to 0.04), against 4.23 [3.36, 4.98]: the dendritic persistent current is off (`gammaCa` 0). Two motoneurons of `bistability-spasticity` in isolation give −0.2 to 12.7 spikes/s as its modulation factor goes from 0 to 1 (a triangular ramp of current, 0 to 30 nA and back in 10 s) | seeds 1 to 5, step 0.05 ms; paired units with the criteria of Orssatto et al. (2021) | does not reproduce | section 17; section 10 |
| ΔF in that contraction with the dendritic persistent current on, at the same peak torque | A13 with `gammaCa` 0.1 to 0.25 and the command scaled about its base | OSF 3maut, the young and the older adults (CC BY 4.0) | −0.39 to 0.01 spikes/s, against 4.23 (young) and 2.5 (older); from 0.1 on, the base of the command recruits units by itself | seed 1 | does not reproduce | sections 17 and 17.1 |
| ΔF and the rates in that contraction with the calcium current turning on near the spike | A13 with `THRESHOLDCA` of the TA at 0.75 of the threshold of the spike, `gammaCa` 2 and the base of the command at 0, the command scaled to the same peak torque (not a scenario) | OSF 3maut, the young adults (CC BY 4.0) | ΔF 4.07 [3.66, 4.50] spikes/s over 410 units, against 4.23 [3.36, 4.98], but 3.0 at step 0.025 ms (seed 1); at recruitment 15.8 [15.2, 16.4] spikes/s, against 8.6 [7.4, 10.2]; at derecruitment 11.3, against 6.1; peak 17.6, against 15.3; the torque up to 11 points off the triangle | seeds 1 to 5, step 0.05 ms | reproduces (ΔF, not converged in the step); does not reproduce (the rates) | section 17.1 |
| Peak rate and rate at recruitment in that contraction | A13 as published | OSF 3maut, the young adults (CC BY 4.0) | peak 14.3 [11.8, 16.2] spikes/s, against 15.3 [13.8, 16.9]; at recruitment 5.5 [3.2, 7.4], against 8.6 [7.4, 10.2] | seeds 1 to 5, step 0.05 ms | reproduces (peak); does not reproduce (at recruitment) | section 17 |
| ΔF in that contraction in the clone with the whole pool of the TA | A20 (`delta-f-ta-triangle-calibrated`) as published | OSF 3maut, the young adults (CC BY 4.0) | −0.03 [−0.45, 0.41] spikes/s over 574 units (medians of the seeds −0.10 to 0.04), against 4.23 [3.36, 4.98]: the dendritic persistent current is off (`gammaCa` 0) | seeds 1 to 5, step 0.05 ms; paired units with the criteria of Orssatto et al. (2021) | does not reproduce | section 17 |
| Peak rate and rate at recruitment in that contraction in the clone with the whole pool of the TA | A20 as published | OSF 3maut, the young adults (CC BY 4.0) | peak 18.9 [16.1, 21.0] spikes/s, against 15.3 [13.8, 16.9]; at recruitment 7.3 [4.8, 9.1], against 8.6 [7.4, 10.2], with the median 0.1 spikes/s below the first quartile of the people (5.5 in A13) | seeds 1 to 5, step 0.05 ms | does not reproduce (peak, at recruitment) | section 17 |
| Maximal torque of dorsiflexion, older against young adults | A24 (`delta-f-ta-triangle-ageing-calibrated`) with the tract in a Poisson process at 400 spikes/s, against A20 | McNeil et al. (2005), the abstract | 40% of the young model, 10.60 against 26.49 N·m: the largest 40% of the units hold 72% of the twitches, and the units that stay are 1.32 times stronger; the people keep their strength at about 65, with a MUNE 39% lower | seed 1, 5 s, the mean from 2 to 4.9 s, step 0.05 ms | does not reproduce | section 35 |
| Peak rate and rate at recruitment in the triangle of the TA, older against young adults | A24 as published, against A20 | OSF 3maut, the young and the older adults (CC BY 4.0) | medians from 7.7 to 4.8 spikes/s at recruitment and from 19.2 to 13.3 at the peak (−38 and −31%), against from 8.6 to 7.2 and from 15.3 to 13.4 (−16 and −13%): the direction of people, more than twice as much | seed 1, step 0.05 ms | does not reproduce | section 35 |
| ΔF in the triangle of the TA in the ageing variant | A24 as published | OSF 3maut, the older adults (CC BY 4.0) | 0.14 [−0.44, 0.82] spikes/s over 70 units, against 2.51 (units) and 2.29 (participants): the dendritic persistent current is off, as in A20; section 17.1 gives what turns it on | seed 1, step 0.05 ms; paired units with the criteria of Orssatto et al. (2021) | does not reproduce | section 35 |
| Coherence from 1 to 5 Hz between the cumulative spike trains of two groups of units of one muscle (SOL, GM, GL), at the people's group sizes | `projectfr-force-variability` as published | Hug et al. (2021, JAP) (CC BY 4.0) | 0.11 to 0.17 in every run, near the chance level of about 0.10, against medians of 0.23, 0.61 and 0.56 | seeds 1 to 4, 6 to 16 s, ten windows of 1 s, 100 draws of the groups | does not reproduce | section 11 |
| Coherence between two muscles, below that within each | `projectfr-force-variability` as published | Hug et al. (2021, JAP) (CC BY 4.0) | about that within each muscle, since one tract drives the three pools (with all their units, 0.85 between the SOL and the GM, against 0.88 within the SOL); the people are below it in 32 of 33 pairs. A tract per muscle, each with a slow input of its own (not the default), puts it below in 24 of 24 | seeds 1 to 4, 6 to 16 s | does not reproduce | section 11 |
| Torque SD in a sustained plantarflexion near 47% MVC | `projectfr-force-variability` as published | Watanabe et al. (2013), Table 3 (published values) | 0.35% MVC (0.27 to 0.47 over the seeds), against 0.46% (SD 0.18, 11 subjects) | seeds 1 to 4, 6 to 16 s | reproduces | section 11 |
| Force SD in isometric plantarflexion at 10, 30 and 50% MVC, in the same people as the coherence | `projectfr-force-variability-10-calibrated` and `projectfr-force-variability-30-calibrated`: `projectfr-force-variability` with the commands of the 2013 study for 10 and 30% (no slow input); 50% with that of 50%, no clone | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | 0.16, 0.31 and 0.37% MVC (at 13.6, 35.3 and 59.3% MVC), against medians of 0.15 [0.14, 0.17], 0.37 [0.30, 0.42] and 0.62 [0.48, 0.69]. With the continuous membrane and the commands recalibrated to the same torque (issue #143), 0.195 and 0.449% (0.166 to 0.213 and 0.370 to 0.627 over the seeds), above the third quartile | seeds 1 to 4, 6 to 16 s; people: 10 s of each plateau, the force not calibrated and taken as the level named | reproduces (10 and 30%); does not reproduce (50%; 10 and 30% with the continuous membrane) | sections 11 and 2.1 |
| Coherence from 1 to 5 Hz within one muscle (SOL, GM, GL) at the people's group sizes, isometric plantarflexion at 10, 30 and 50% MVC | as the row above | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | 0.10 to 0.16 at every level, against medians of 0.29 to 0.65 | seeds 1 to 4, 6 to 16 s, ten windows of 1 s, 100 draws | does not reproduce | section 11 |
| Coherence between two muscles, below that within each, isometric plantarflexion at 10, 30 and 50% MVC | as the row above | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | at the people's sizes (1 to 3 units per group) at chance both between and within (0.10 to 0.12); the people are at 0.14 to 0.21 between (0.12 in the two pairs of one subject at 10%), below both within in 149 of 176 contractions. With one tract per muscle and a slow input of each muscle's own of 2 or 5% (not the default), between at chance (0.09 to 0.11) and below both within in 72 of 72 seeds and pairs | seeds 1 to 4, 6 to 16 s | does not reproduce | section 11 |
| ISI CV and discharge rate of the units, isometric plantarflexion at 10, 30 and 50% MVC | as the row above | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | ISI CV 0.06, 0.05 and 0.04, against 0.10 to 0.18; 14, 18 and 21 spikes/s, against 7 to 13 | seeds 1 to 4, 6 to 16 s | does not reproduce | section 11 |
| Force SD and coherence of a few units within one muscle together, isometric plantarflexion at 10, 30 and 50% MVC, with a slow input of each muscle's own | `projectfr-force-variability` with the commands of the 2013 study for 10, 30 and 50%, one tract per muscle, each with a slow input of its own of 2 or 5% (not the default) | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | at 2%, coherence 0.19 to 0.54, below the people's medians in every muscle and level, with a torque SD of 0.39, 0.62 and 0.86% MVC, 2.6, 1.7 and 1.4 times the people's medians and above their third quartile in every seed; at 5%, coherence above the people's third quartile in the 8 muscles and levels with more than one subject, and torque SD 3.1 to 6.1 times their medians | seeds 1 to 4, 6 to 16 s; people as the rows above | does not reproduce | section 11 |
| Coherence from 1 to 5 Hz within one muscle (SOL, GM, GL) and between two muscles, isometric plantarflexion at 10, 30 and 50% MVC, on the pool of A22 with the command of section 38 | A28 (`recruitment-triceps-coherence-30-calibrated`) at 30%; its command at the rates of A22 for 10 and 50% (not scenarios): one tract per muscle, a slow input from 1 to 5 Hz of 3% of the rate, half of it common | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | within, medians of the seeds 0.33, 0.51 and 0.20 at 10%, 0.37, 0.55 and 0.36 at 30%, 0.42, 0.43 and 0.27 at 50% (SOL, GM, GL), against medians of 0.38, 0.65 and 0.46, of 0.31, 0.60 and 0.29, and of 0.33, 0.55 and 0.36; between, 0.11 to 0.18, against 0.12 to 0.21. 15 of the 18 muscles, pairs and levels inside the range of the people, 10 inside their quartiles; the three outside are compared with one person (the GL and its two pairs at 10%) | seeds 1 to 3, 6 to 16 s, step 0.05 ms; seed 1 at 0.025 ms within 0.03 | reproduces (the depth of the slow input chosen to meet it) | section 38 |
| Torque SD, ISI CV and discharge rate together with that coherence, isometric plantarflexion at 10, 30 and 50% MVC | as the row above | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | torque SD 0.27, 0.54 and 1.05% MVC (medians of the seeds), against medians of 0.15, 0.37 and 0.62: above every person at 10% (0.20 at most), above the third quartile at 30 and 50%; from 1 to 5 Hz, 2.4 to 3.2 times the people's. ISI CV 0.03 to 0.07, below every person at every level; 10.0 to 14.3 spikes/s, above every person in the SOL at every level and in the GM at 30%, at the fastest person in the GM at 10% and the GL at 10 and 30%, inside the range of the people at 50% | seeds 1 to 3, 6 to 16 s, step 0.05 ms | does not reproduce (the torque SD at 10%, the ISI CV, the rates); reproduces (the torque SD at 30 and 50%, above the third quartile) | section 38 |
| ISI CV and coherence from 1 to 5 Hz together, with a noise of each motoneuron of its own, isometric plantarflexion at 30% MVC | the command of A28 with an excitatory noise of 125 inputs/s per motoneuron (`GMAX` 12000) and the rate of the tract at 99.5 spikes/s (not a scenario) | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | ISI CV 0.13 to 0.14 (medians of the seeds), against medians of 0.11 to 0.17; coherence within 0.10 to 0.12 and between 0.10, at chance, against medians of 0.29 to 0.60 and of 0.15 to 0.20. With a slow input of 9% of the rate, within 0.17 to 0.36, below the first quartile of the people in the three muscles, with a torque SD of 0.98% MVC (0.37 in the median person, 1.00 at most) | seeds 1 to 3, 6 to 16 s, step 0.05 ms; seed 1 at 0.025 ms within 0.02 | does not reproduce (the two together) | section 39 |
| ISI CV, coherence from 1 to 5 Hz and torque SD together, with a weaker noise of each motoneuron of its own, isometric plantarflexion at 30% MVC | the command of A28 with an excitatory noise of 125 inputs/s per motoneuron (`GMAX` 9000), a slow input of 7% of the rate and the rate of the tract at 114 spikes/s (not a scenario) | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | ISI CV 0.113 to 0.118 (medians of the seeds), against medians of 0.11 to 0.17; coherence within 0.22 to 0.42, at or below the first quartile of the people, and between 0.13 to 0.15; torque SD 0.89% MVC (0.37 in the median person, 1.00 at most). The coherence between the GM and the GL is 0.128 and 0.124 in two seeds of three, below the lowest person (0.138); with a slow input of 8%, the torque SD of seed 1 is 1.04% MVC | seeds 1 to 3, 6 to 16 s, step 0.05 ms; seed 1 at 0.025 ms within 0.025 | does not reproduce (the three together in every seed) | section 40 |
| Slope of the torque SD against the mean torque, log-log, 10 to 80% MVC | `projectfr-force-variability` with the commands of the 2013 study | Watanabe et al. (2013) (published values) | 0.38 (95% CI 0.26 to 0.50), against 0.80 (0.63 to 0.97); 0.62 (0.51 to 0.72) with the rate of each level calibrated on its torque | ten seeds per level, 5 s simulated and the last 3 s analysed | does not reproduce | issue #25 |
| Torque SD and CV across the levels, 10 to 80% MVC | `projectfr-force-variability` with the commands of the 2013 study | Watanabe et al. (2013) (published values) | the SD rises up to 60% and falls at 70 and 80%, and the CV falls from 1.0 to 0.26%; in the people the SD rises to the end and the CV stays near 1.3% | ten seeds per level, 5 s simulated and the last 3 s analysed | does not reproduce | issue #25 |
| CV of the torque at 5% of each one's own MVC in plantarflexion, older against young adults | A23 (`projectfr-force-variability-ageing-calibrated`) as published, against A14 with its command at 77.35 spikes/s | Tracy (2007), the abstract | 1.59 times the young (2.94 and 3.50%, against 1.82 and 2.24%), against 1.44 (1.78 and 1.24%). The depth of the slow input was fitted to that ratio, so only the part of the loss, 1.35 times, is a result | seeds 1 and 2, 8 s, 3 to 7.8 s, step 0.05 ms | open | section 35 |
| Ratio of the CV of the torque of older and young adults across the levels, plantarflexion at 2.5 to 10% MVC | A14 with the loss and the reinnervation of A23, at constant commands | Tracy (2007), the abstract | about 1.33 at every level (1.32 at 5%, 1.36 at 10%): the ratio is that of the MVCs to the power 0.52, from the power law of the SD; people have 1.54 at 2.5%, 1.44 at 5% and none at 10% | seed 1, 5 s, 2 to 4.9 s, interpolated in log between 72, 80 and 88 spikes/s | does not reproduce (at 10%) | section 35 |
| Force of the muscle while it lengthens (force–velocity above 1) | the Hill muscle | the range of the literature, 1.4 to 1.8 times the isometric force | 1.58 in the slow fibres and 1.45 in the fast ones | the equations, not a run | reproduces | section 7 |
| Mean and median frequency of the EMG of the soleus in the position task, subjects S0, S1 and S2 | `aidp-position-task-s0` to `-s2` as published | Cardoso de Oliveira et al. (2022), Table 4 (published values) | mean 126.9, 148.0 and 154.2 Hz, against 122.6, 146.6 and 145.3 Hz; median 115.5, 140.9 and 146.5 Hz, against 112.8, 141.4 and 138.1 Hz | ten seeds, 4 to 10 s | reproduces (S2 6% above) | `CHANGELOG.md`, the ReMoto_AIDP scenarios place their units at random (issue #85) |
| Supramaximal CMAP of the TA and the SOL, baseline to the negative peak, with the default MUAP | `projectfr-h-reflex-m-wave` with the TA, GM and GL pools switched on | Simon et al. (2015), 22 controls (published values) | 2.28 and 5.13 mV, against 4.8 ± 0.3 and 11.3 ± 0.7 mV (mean ± SE): about 0.46 of both | 25 mA on the CPN or the PTN, seed 1, `emg-bruto`, 2 to 20 ms after the pulse | does not reproduce | issue #82 |
| Supramaximal CMAP of the TA and the SOL, with the MUAPs of the `aidp-*` scenarios | `projectfr-h-reflex-m-wave-calibrated`: as above, with the MUAP keys of the `aidp-*` scenarios, their velocities and the threshold by charge on the PTN | Simon et al. (2015), 22 controls (published values) | 4.89 and 11.30 to 11.52 mV (11.60 mV with the MUAP keys alone, issue #82), against 4.8 ± 0.3 and 11.3 ± 0.7 mV | 20 to 40 mA, seed 1, `emg-bruto`, 2 to 20 ms after the pulse | reproduces | issues #82 and #139 |
| Ratio of the CMAP of the TA to that of the SOL | the two rows above | Simon et al. (2015), 22 controls (published values) | 0.44 with the default MUAP and 0.43 in `projectfr-h-reflex-m-wave-calibrated` (0.42 with the MUAP keys alone), against 0.43 | the two rows above, 25 mA | reproduces | issues #82 and #139 |
| Maximal M wave of the soleus, peak to peak | `projectfr-h-reflex-m-wave` with `thresholdModel` "charge"; `projectfr-h-reflex-m-wave-calibrated` (the MUAP keys of the `aidp-*` scenarios) | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 7.7 mV at 50 µs and 6.8 to 6.9 mV at 2000 µs, against medians of 10.3 to 12.6 mV and no effect of the width; in the clone 16.1 mV at 50 µs and 15.4 mV at 2000 µs, inside the quartiles of the people (7.6 to 16.9 mV) and above their medians | eight widths from 50 to 2000 µs, seed 1, step 0.05 ms | does not reproduce (`projectfr-h-reflex-m-wave`); reproduces (the clone) | sections 14 and 14.2; issue #139 |
| Chronaxie of the M wave | `projectfr-h-reflex-m-wave` with `thresholdModel` "charge", default time constants; `projectfr-h-reflex-m-wave-calibrated` | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 509 µs, and 511 µs in the clone, against 545 µs (95% CI 488 to 601); 386 µs with `thresholdModel` "node" | eight widths from 50 to 2000 µs, seed 1, step 0.05 ms | reproduces ("charge", the clone); does not reproduce ("node") | section 14; issue #139 |
| Chronaxie of the H reflex | `projectfr-h-reflex-m-wave` with `thresholdModel` "charge", default time constants; `projectfr-h-reflex-m-wave-calibrated` | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 664 µs, and 709 µs in the clone, against 874 µs (95% CI 759 to 990) | eight widths from 50 to 2000 µs, seed 1, step 0.05 ms | does not reproduce | section 14 |
| Threshold of the H reflex over that of the M wave, against the width of the pulse | `projectfr-h-reflex-m-wave` with `thresholdModel` "charge", default time constants; `projectfr-h-reflex-m-wave-calibrated` | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 0.97 to 1.27, or the reflex never reaches the criterion (0.97 to 1.32 in the clone, never at 50 µs), against medians of 0.39 to 0.80: in people the reflex comes first | eight widths from 50 to 2000 µs, seed 1, step 0.05 ms | does not reproduce | section 14 |
| Hmax/Mmax against the width of the pulse | `projectfr-h-reflex-m-wave` with `thresholdModel` "charge", default time constants; `projectfr-h-reflex-m-wave-calibrated` | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 0.12 at 50 µs to 0.64 at 2000 µs (0.11 to 0.50 in the clone), against 0.47 to 0.54 at every width | eight widths from 50 to 2000 µs, seed 1, step 0.05 ms | does not reproduce | section 14 |
| Threshold of the H reflex over that of the M wave, against the width of the pulse | `projectfr-h-reflex-m-wave-ia-calibrated`: the keys of `projectfr-h-reflex-m-wave-calibrated` with the Ia thresholds of the PTN times 0.35, `tauSensory` 1.0 ms and the GMAX of the `AF Ia-MN *` rows of the triceps surae times 0.55 | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 0.69 to 0.72 at 50 µs down to 0.37 to 0.38 at 2000 µs, inside the quartiles of the people at every width (medians 0.80 to 0.39). With the continuous membrane (issue #143), 0.66 to 0.69 down to 0.35 to 0.37, seed 3 below the first quartile at 50, 100, 200 and 2000 µs | eight widths from 50 to 2000 µs, seeds 1 to 3, step 0.05 ms | reproduces; with the continuous membrane, not in seed 3 | sections 14.2 and 2.1 |
| Chronaxies of the M wave and of the H reflex | the same | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 512 to 518 µs and 1023 to 1029 µs, against medians of 575 µs (quartiles 471 to 635) and 1116 µs (815 to 1274) with the processing of section 14; the article gives 545 µs (95% CI 488 to 601) and 874 µs (759 to 990). With the continuous membrane (issue #143), 509 to 513 µs and 1025 to 1028 µs | eight widths from 50 to 2000 µs, seeds 1 to 3, step 0.05 ms | reproduces, with either membrane; the H reflex is above the interval of the article | sections 14.2 and 2.1 |
| Hmax/Mmax against the width of the pulse | the same | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 0.48 to 0.58, within 0.03 across the widths in each seed, against medians of 0.47 to 0.54 at every width. With the continuous membrane (issue #143), 0.70 to 0.79, above the third quartile of the people at 20 of the 24 widths and seeds (0.71 to 0.74 at step 0.025 ms) | eight widths from 50 to 2000 µs, seeds 1 to 3, step 0.05 ms | reproduces; does not reproduce with the continuous membrane | sections 14.2 and 2.1 |
| M wave at Hmax, against the width of the pulse | the same | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 0 to 24% of Mmax, either near 0 or near 20% (the H reflex is flat from the last Ia to the first motor axon), against medians of 7 to 22%. With the continuous membrane (issue #143), 0.3 to 11.7%, inside the quartiles at 10 of the 24 | eight widths from 50 to 2000 µs, seeds 1 to 3, step 0.05 ms | reproduces at 13 of the 24 widths and seeds (10 with the continuous membrane); does not reproduce at the others | sections 14.2 and 2.1 |
| Maximal M wave of the soleus, peak to peak | the same (the MUAP keys of the `aidp-*` scenarios) | Krenn, Gordineer and Stokic (2026) (CC BY 4.0) | 11.8 to 16.0 mV over the seeds, inside the quartiles of the people (7.6 to 16.9 mV); 4 to 6% lower at 2000 µs than at 50 µs, as the medians of the people (10.8 and 10.3 mV), and the article finds no effect of the width. The same with the continuous membrane, which does not change the M wave (issue #143) | eight widths from 50 to 2000 µs, seeds 1 to 3, step 0.05 ms | reproduces, with either membrane | sections 14.2 and 2.1 |
| Depression of the H reflex with the rate of the pulses, 0.1 to 5 Hz | `projectfr-h-reflex-m-wave` as published | Ceñal Cisneros et al. (2026) (CC BY; published values); Floeter and Kohn (1997), through the thesis that described the model | none at any rate, since the Ia→motoneuron synapses have no dynamics ("N"), against 24% at 1 Hz. With the depression stored in the rows (1500 ms, 11%) switched on: 48% at 1 Hz, against 24% and 74% | trains of 10 pulses at 12.65 mA, seed 1 | absent (as published); does not reproduce (stored depression) | section 14.1 |
| Depression of the H reflex with the rate of the pulses, 0.1 to 5 Hz | `projectfr-h-reflex-m-wave-depression-calibrated`: the keys of `projectfr-h-reflex-m-wave-ia-calibrated` with "D" in the 30 Ia→motoneuron rows, 4500 ms and 1.7% | Ceñal Cisneros et al. (2026) (CC BY; published values) | 20.5% at 1 Hz, 27.8% at 2 Hz and 31.8% at 5 Hz, against 24.0, 28.8 and 29.6% of the Hill curve; within 3.5 points of it from 0.1 to 5 Hz (rms 2.1). The depression still rises from 1 to 5 Hz, where the article finds no difference. With the continuous membrane (issue #143), at 5.52 mA (46 to 54% of Hmax), 25.5, 30.3 and 35.6%, within 6.2 points of the curve (rms 4.1) and inside the 95% intervals of the article at 1, 2 and 5 Hz | trains of 10 pulses at 5.55 mA (48 to 52% of Hmax), seeds 1 to 3; 0.3125 Hz in place of 0.3 Hz, whose period is not a multiple of the step | reproduces (the depression at each rate, within 3.5 points; with the continuous membrane only inside the intervals of the article); does not reproduce (the levelling from 1 Hz) | sections 14.1 and 2.1 |
| Depression of the H reflex at 1 Hz, the plateau of pulses 6 to 10 against the first, with a first reflex of 19% and of 50% of Mmax | the same | Floeter and Kohn (1997), through the thesis that described the model | 17.7% and 12.4%, against 74% and 56% | trains of 10 pulses at 1 Hz at 5.42 and 8.0 mA (a first reflex of 17 to 23% and of 49 to 53% of Mmax), seeds 1 to 3 | does not reproduce | section 14.1 |
| Onset of the posterior root reflex of the soleus, and its interval to the H reflex | `projectfr-h-reflex-m-wave-root-calibrated`: the keys of `projectfr-h-reflex-m-wave-depression-calibrated` with the Ia afferents of the four muscles of the ankle stimulated 2 cm from the cord, `tauSensory` 0.3 ms and the motor axons out of reach | Krenn, Gordineer and Stokic (2026), the responses to TSS (CC BY 4.0) | 19.0 to 19.15 ms, against 20.3 (quartiles 18.4 to 21.5); 9.6 to 9.75 ms, against 10.9 (9.9 to 12.2, range 8.5 to 13.25). With the continuous membrane (issue #143), 19.45 to 19.5 ms and 9.65 to 9.75 ms | one pulse of 1 ms near the maximum, seeds 1 to 3; the onset where the envelope passes 10% of its peak; the H reflex from the base at 6.3 mA | reproduces, with either membrane (the interval inside the range of the 12, below their first quartile) | sections 14.4 and 2.1 |
| Maximal posterior root reflex of the soleus over Mmax | the same | Krenn, Gordineer and Stokic (2026), the responses to TSS (CC BY 4.0) | 0.52 to 0.54, against 0.64 (0.52 to 0.74). With the continuous membrane (issue #143), 0.73, 0.74 and 0.77 | 1000 µs, seeds 1 to 3; the Mmax of the nerve in the base | reproduces (at the first quartile); with the continuous membrane at the third, seed 3 above it | sections 14.4 and 2.1 |
| Strength-duration curve of the posterior root reflex: chronaxie and threshold at 50 µs over that at 1000 µs | the same; and with `tauSensory` 1.0 ms, that of the nerve | Krenn, Gordineer and Stokic (2026), the responses to TSS (CC BY 4.0) | 344 to 345 µs and 6.28 to 6.29, against 320 µs (279 to 354) and 6.19 (5.48 to 6.76); with 1.0 ms, 1029 to 1033 µs and 13.3. With the continuous membrane (issue #143), 344 to 346 µs and 6.28 to 6.30 | eight widths from 50 to 2000 µs, 37 intensities each, seeds 1 to 3, the processing of section 14 | reproduces (0.3 ms, the value of the clone, with either membrane); does not reproduce (1.0 ms) | sections 14.4 and 2.1 |
| Recruitment of the posterior root reflex, I90/I10, against the width | the same | Krenn, Gordineer and Stokic (2026), the responses to TSS (CC BY 4.0) | 1.22 to 1.26 at every width, against 1.20 (1.17 to 1.38) at 50 µs, 1.40 (1.25 to 1.51) at 300 µs and 1.41 (1.30 to 1.66) at 1000 µs. With the continuous membrane (issue #143), 1.19 to 1.21, below the first quartile at 100 µs (seed 1) and 200 µs | the same | reproduces (up to 200 µs; at 50 µs only with the continuous membrane); does not reproduce (from 300 µs, below the quartiles) | sections 14.4 and 2.1 |
| Depression of the posterior root reflex by a second pulse, 25 to 400 ms, soleus and TA | the same, a pair of pulses of 5.8 mA | Krenn et al., OSF ykhmj, the raw files of the pairs of 1000 µs (CC BY 4.0) | soleus 0.24, 0.43, 0.89, 0.93 and 0.93 of the first at 25, 50, 100, 200 and 400 ms, against 0.01, 0.02, 0.14, 0.64 and 0.52 (third quartiles 0.06, 0.13, 0.53, 0.84 and 0.73); TA 0.26, 0.77, 0.98, 1.00 and 1.01, against 0.15, 0.18, 0.23, 0.60 and 0.45 | pulses of 1000 µs, a first reflex of 0.52 to 0.68 of the maximum (people 0.63); seeds 1 to 3; people of session 1, 11 or 12 | does not reproduce: neither the Ib or group II afferents, the Renshaw cells nor the presynaptic inhibition give it (section 14.5) | sections 14.4 and 14.5 |
| Depression of the posterior root reflex by a second pulse with a fast component of the depression, and of the H reflex by trains at 5 Hz | `projectfr-h-reflex-m-wave-root-calibrated` (pairs) and `projectfr-h-reflex-m-wave-depression-calibrated` (trains, 5.55 mA) with the option `fastDepressionTau` and `fastDepressionVariation` (issue #163), off by default | Krenn et al., OSF ykhmj (CC BY 4.0); the trains of section 14.2 | soleus at 200 and 400 ms: 0.86 and 0.88 with 3% and τ 300 ms, 0.67 and 0.72 with 10% and τ 1000 ms, against 0.64 and 0.52 (quartiles 0.47–0.84 and 0.35–0.73); the trains at 5 Hz depressed 38.6% and 88.1%, against 29.5% (18.5–40.5); the second reflex grows from 200 to 400 ms with every value, that of the people falls | seeds 1 to 3, step 0.05 ms; pulses of 1000 µs (pairs, 5.8 mA) and 10 pulses (trains) | does not reproduce: no value gives the pairs with the trains within; no clone (the choice of the authors) | section 14.5 |
| F wave: the minimum latency, SOL and TA | `projectfr-h-reflex-m-wave`, 60 mA on the PTN (SOL) or the CPN (TA, its pool on); `recurrentDischarge` 0.002 to 0.05 | Fisher (1978), Table 1 (published values) | 28.35 to 28.40 ms (SOL) and 29.35 to 30.70 ms (TA), against 30.2 ± 2.7 and 30.5 ± 2.3 ms, and 30.1 ± 3.0 and 29.8 ± 5.0 ms | 20 stimuli of 1 ms, one run each (SOL: three seeds of the subject); onset at 10 µV; the distances of the scenario | reproduces | section 20; `FWaveTest` |
| F wave: persistence and amplitude, SOL | the same | Fisher (1978), Table 1 (published values) | persistence 0.32, 0.65, 0.90 and 0.95 with 0.01, 0.02, 0.03 and 0.05, against 0.86 and 0.83; amplitude 121 to 161 µV, against 370 ± 169 and 350 ± 120 µV | the same; an F wave from 20 µV; the reflex leaves 65 to 69 of the 900 somas to invade | reproduces (persistence with 0.03); does not reproduce (persistence with 0.01; amplitude) | section 20 |
| F wave: persistence and amplitude, TA | the same | Fisher (1978), Table 1; Liu et al. (2020), the healthy controls (published values) | persistence 0.20, 0.55 and 0.70 with 0.002, 0.005 and 0.01 from 20 µV, against 0.32 and 0.33; 0.20, 0.25 and 0.65 with 0.01, 0.02 and 0.03 from 0.1 mV, against 0.417 ± 0.033 (SE); amplitude 50 to 156 µV, against 143 ± 98 and 165 ± 60 µV; F/M from 0.1 mV 3.5 to 5.1%, against 4.16 ± 0.32% (SE) | the same; all 350 somas invaded; 20 stimuli | reproduces (amplitude; F/M); does not reproduce (persistence at the probabilities measured: Fisher's lies between 0.002 and 0.005, that of Liu et al. between 0.02 and 0.03) | section 20 |
| F wave: persistence, amplitude and latency, SOL, in the calibrated clone | `projectfr-h-reflex-m-wave-calibrated` (the MUAP keys of the `aidp-*` scenarios, the threshold by charge), 60 mA on the PTN; `recurrentDischarge` 0.02 to 0.03 | Fisher (1978), Table 1 (published values) | persistence 0.75, 0.81, 0.84, 0.87, 0.88, 0.94 and 0.94 with 0.02, 0.022, 0.023, 0.024, 0.025, 0.028 and 0.03, against 0.86 and 0.83; amplitude 209 to 250 µV, against 370 ± 169 and 350 ± 120 µV; minimum latency 28.35 to 28.40 ms, against 30.2 ± 2.7 and 30.5 ± 2.3 ms. With the continuous membrane (issue #143), the larger H reflex leaves 49 or 50 somas to invade, and the persistence with 0.023 is 0.74 (0.68 to 0.77); amplitude 217 to 235 µV; onset 28.40 to 28.50 ms | 60 stimuli for each of three seeds of the subject; the F wave on the EMG minus that of the same stimulus without the discharge; an F wave from 20 µV, onset at 10 µV; 67 or 68 somas invaded | reproduces (persistence with 0.023, the value of the clone; latency); does not reproduce (amplitude; the persistence with the continuous membrane) | sections 20 and 2.1 |
| F wave: persistence, TA, in the calibrated clone | the same, 60 mA on the CPN; `recurrentDischarge` 0.001 to 0.03 | Fisher (1978), Table 1; Liu et al. (2020), the healthy controls (published values) | from 20 µV, 0.25, 0.33 and 0.47 with 0.0015, 0.002 and 0.003, against 0.32 and 0.33; from 0.1 mV, 0.37, 0.43 and 0.48 with 0.008, 0.0085 and 0.009, against 0.417 ± 0.033 (SE). With the continuous membrane (issue #143), 0.33 from 20 µV with 0.002 and 0.43 from 0.1 mV with 0.0085 | 60 stimuli, one seed of the subject; the F wave as in the row above; all 350 somas invaded | reproduces, with either membrane (Fisher's with 0.002, that of Liu et al. with 0.0085: the values of the editor) | sections 20 and 2.1 |
| F wave, without the option | `projectfr-antidromic-stimulation` | — | the antidromic invasion of the soma is not sent back down the axon | `recurrentDischarge` absent or 0, the default | absent (by default) | `FWaveAbsenceTest`; issue #125 |
| Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the MUAP keys of the `aidp-*` scenarios | `recruitment-triceps-constant-5-calibrated`, `-10-calibrated` and `-20-calibrated`: A12 with a constant command and the MUAP keys of the `aidp-*` scenarios; the TA, A11 so: its clone, with `DUR_EMG` × 1.4, waits for the batch of issue #152 | de Freitas and Kohn (2024), 20 people (CC BY 4.0; data and code) | soleus 121.8 to 126.9 Hz, against 120.3 to 130.3; MG 134.1 to 151.9, against 122.9 to 135.7; LG 139.5 to 149.5, against 133.5 to 141.1; TA 140.2 to 153.5, against 96.5 to 99.8: the TA, the lowest in people, is level with the gastrocnemii and 17 to 32 Hz above the soleus, because fewer of its units fire: without the cross terms between the units it is 0.5 and 6.2 Hz above at 5 and 20% (seeds 1 to 3), and the soleus with the 250 S units of the TA is level with it; with the positions of the soleus it stays 11 to 23 Hz above. The soleus owes its agreement to a synchrony of its units that people do not show: with the coherency between the trains of people in its cross terms it would be 142.5 to 146.8 Hz (seeds 1 to 3). With the continuous membrane and the commands recalibrated to the same torque (issue #143; `recruitment-triceps-constant-5-continuous-calibrated`, `-10-` and `-20-continuous-calibrated`), soleus 126.2 to 131.5 Hz, MG 139.5 to 151.0, LG 139.3 to 148.1: the same verdicts. With the delays of the synapses of the tract spread over 10 ms, which gives the synchrony the width of people's (section 21.4), the soleus at 5% is 143.9 ± 7.9 Hz (seeds 1 and 2), 22 Hz above the people, and at 20% 149.0 (seed 1) | 5, 10 and 20% MVC, seeds 1 to 5, step 0.05 ms, 2 to 12 s of `emg-bruto` | reproduces (SOL, LG, with either membrane); does not reproduce (MG at 10%, TA, the order of the muscles; SOL with the width of the synchrony of people) | sections 21, 21.1, 21.2, 21.4 and 2.1 |
| Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the default MUAP | A11 and A12 with a constant command | de Freitas and Kohn (2024), 20 people (CC BY 4.0; data and code) | 170.2 to 220.8 Hz, against 96.5 to 141.1: 42 to 120 Hz above | as above | does not reproduce | section 21 |
| Median frequency and duration of the surface MUAPs of the four muscles of the ankle | as the two rows above, the two stored units of each muscle | de Freitas and Kohn (2024), 294 MUAPs of 20 people, 10 per muscle (CC BY 4.0; data and code) | with the MUAP keys of the `aidp-*` scenarios, 114.5 to 146.4 Hz and 9.7 to 12.4 ms at 5% of the peak, against 102.7 to 147.6 Hz and 10.4 to 12.9 ms; the TA is not the longest (11.1 ms; the MG, 12.5). With the default MUAP, 165.4 to 229.5 Hz and 6.5 to 8.2 ms | the runs at 20% MVC above | open: the units a decomposition finds are not those the model stores | section 21 |
| Median frequency of the EMG at 5 to 20% MVC in the four muscles of the ankle, with the positions of the units drawn in each seed | A11 and A12 with a constant command, the MUAP keys and the drawn positions (`muDistribution` 2) of the `aidp-*` scenarios (`ankle_emg_spectrum.py --muaps aidp-drawn`) | de Freitas and Kohn (2024), 20 people (CC BY 4.0; data and code) | at 5, 10 and 20%: soleus 123.6, 121.9 and 120.1 Hz, against 121.4, 120.3 and 130.3; MG 134.0, 134.2 and 130.6, against 122.9, 124.9 and 135.7; LG 147.3, 158.5 and 142.5, against 133.5, 136.1 and 141.1; TA 139.1, 143.8 and 142.6, against 96.5 to 99.8. The MG is lower than with the preset points in all nine runs, by 1.4 to 43.2 Hz | the triceps surae seeds 1 to 3, the TA seeds 1 to 5; step 0.05 ms, 2 to 12 s of `emg-bruto` | reproduces (SOL, MG, LG); does not reproduce (TA, the order of the muscles) | section 21.1 |
| Ratio of the median frequency of the EMG to that of the surface MUAPs, four muscles of the ankle | A11 and A12 with a constant command and the MUAP keys of the `aidp-*` scenarios; the EMG rebuilt unit by unit without the cross terms between the units | de Freitas and Kohn (2024), 20 people, and 294 MUAPs of 20 people, 10 per muscle (CC BY 4.0; data and code) | the run over the EMG without the cross terms: soleus 0.79 to 0.85, MG 0.91 to 0.96, LG 0.93 to 1.00, TA 0.93 to 0.99; people, the EMG over the MUAPs: 0.82 to 0.88, 0.88 to 0.97, 0.95 to 1.00 and 0.94 to 0.97. The same order, the soleus the lowest | 5 and 20% MVC, seeds 1 to 3 | open: it takes the MUAPs a decomposition finds to stand for the EMG without the cross terms, which was not tested | section 21.1 |
| Share of the surface MUAPs that the first-order Hermite–Rodriguez curve fits better than the second, four muscles of the ankle | A11 and A12 with a constant command and the MUAP keys of the `aidp-*` scenarios: the orders the engine gives the active units; `muapFirstOrderFraction` gives any share (issue #158) | de Freitas and Kohn (2024), 294 MUAPs of 20 people, 10 per muscle (CC BY 4.0; data and code); from grids, Hug et al. (2021, JAP), 860 MUAPs of 17 people (SOL, MG, LG), and Caillet et al. (2023), 720 MUAPs of 6 people (TA) (CC BY 4.0) | 42 to 59% of the active units, from the half the engine gives by default (the parity of the index, or a draw with the MUAP of the Fortran), which has no source, against 85 to 89% (bipolar, 20 mm) and 81 to 100% (grids, 4 to 20 mm apart, along and across the fibres); with the first order in all the units the rebuilt EMG falls 23 to 39 Hz | 5 and 20% MVC, seeds 1 to 3; people at 10 to 50% MVC | does not reproduce (the default); the share of people is an option, whose `DUR_EMG` was not chosen (issue #152); whether the averages of a decomposition stand for the MUAPs of the whole EMG was not tested | sections 21.1 and 21.3 |
| Short-term synchrony between pairs of units of one muscle, and their coherency at the frequencies of the EMG, triceps surae | the runs of the row of the MDF with the MUAP keys of the `aidp-*` scenarios: A12 with a constant command, the spikes at the muscle | Hug et al. (2021, JAP), the raw files (CC BY 4.0) | E (the spikes above chance within ±4.9 ms over those of the pair): soleus 0.0063 to 0.0128, against 0.0038 to 0.0059; MG 0.0058 to 0.0125, against 0.0082 to 0.0141; LG 0.0060 to 0.0115, against 0.0154 to 0.0157. In ReMoto 77 to 111% of it lies within ±1 ms, against 8 to 53%, and the mean coherency of the pairs from 100 to 200 Hz is 0.012 to 0.016, against −0.003 to 0.009. With the coherency of people in the cross terms the MDF of the soleus would rise 22 to 27 Hz, that of the MG 7 to 9. The peak is narrow because every synapse of a fibre of the tract has the same delay: with the option `tractSynapticDelay` (off by default) of 5 or 10 ms, E±1 is 0.27 to 0.43 of E and the coherency from 100 to 200 Hz 0.000 to 0.002 at 5% MVC (seeds 1 and 2; at 20%, seed 1, 0.29 to 0.34 and 0.000 to 0.001), with the same units and torque | ReMoto at 5, 10 and 20% MVC, units at 10 to 16 Hz, seeds 1 to 5, 2 to 12 s; people at 10, 30 and 50% MVC, units at 7 to 13 Hz, 10 s of each plateau, 8 to 17 people; both on a grid of 2048 Hz | does not reproduce (the soleus; the width of the peak and the coherency from 100 to 200 Hz in the three muscles); reproduces (E in the MG; the width and the coherency with the option of section 21.4) | sections 21.2 and 21.4; issues #155 and #166 |
| Shape of the Ia response with no fusimotor drive to a ramp, a plateau and the release | `spindle-passive-stretch` as published, and the ramp to 0.05 and 0.15 L0 and from 0.95 L0 | Blum et al. (2017), cat (CC0) | rises on the ramp, settles on the plateau and nearly stops on the release: the mean rate over the release is 0.16 of the end of the plateau, against 0.21 (0.05–0.29), and the end of the ramp 2.10 times the plateau, against 1.33 (1.22–2.32) | seed 1, step 0.05 ms; 3.1 mm of the cat taken as 0.10 L0 | reproduces | section 22 |
| Ia rate against the velocity of a ramp, 5 to 45 mm/s | eight ramps of 2.07 mm (0.067 L0) in the scenario of the row above | Blum et al. (2017), cat (CC0) | in the middle of the ramp v^0.18, against v^0.30 (0.17–0.46); the burst at its start over the middle rises from 0.67 to 1.65 with the velocity, against 0.70 at 5 to 8 mm/s and 0.50 above 38 mm/s (without the mass of the intrafusal fibres, 0.69 to 0.97, outside the engine); at the end of the fast ramps the rate falls with the length, which is already slowing down, where in the cat it does not | the same | reproduces (middle of the ramp); does not reproduce (start and end of the ramp) | section 22 |
| Dependence of the Ia response on the history of stretch | `spindle-passive-stretch` as published (five triangles), and pairs of triangles 0, 1, 4 and 10 s apart | Blum et al. (2017), cat; Blum et al. (2020), rat (CC0) | the first triangle 1.005 times the other four, against 1.08 (1.05–1.57) in the cat and 1.54 (1.04–2.01) in the rat; the second of a pair 0.99 to 1.00 times the first at every interval, against 0.70, 0.85, 0.95 and 0.98 in the rat | the same | absent | section 22 |
| Ia rates with no fusimotor drive, in spikes/s | `spindle-passive-stretch` as published | Blum et al. (2017), cat (CC0) | 34 at the end of the ramp and 16 on the plateau, against 179 (77–226) and 77 (62–136) | the same | open: the species and the scale of the length | section 22 |
| CV and SD of the torque on isometric plateaus of the TA at 10, 25 and 50% MVC | A11 with a constant command | Bradford et al. (2023), 6 people (CC0) | CV 2.87, 1.64 and 1.24%, against 2.84 [2.04–5.40], 1.70 [1.09–2.96] and 1.77 [0.91–3.29]; SD 0.27, 0.40 and 0.61% MVC, against 0.29, 0.42 and 0.87: inside the range at each level | seeds 1 to 5, step 0.05 ms, 2 to 12 s, `steady`; the people, the middle 10 s of a plateau of 20 s, tracking a target | reproduces | section 23 |
| Spectrum of the torque on those plateaus | as above | as above | power below 1 Hz 0.65, 0.60 and 0.53, against 0.37, 0.51 and 0.66; median frequency 0.8, 1.0 and 1.2 Hz, against 1.9, 0.8 and 0.6 Hz: opposite trends with the level | as above; Welch, segments of 5 s | does not reproduce | section 23 |
| RMS of the EMG of the TA against its torque, 10 to 50% MVC | as above, the surface EMG | Bradford et al. (2023), fine wires, 4 people (CC0) | exponent 0.88 [0.76–0.91], against 0.69 [0.39–1.12]; RMS at 10 and 25% over that at 50%, 0.26 and 0.56, against 0.34 and 0.62 | as above, band-pass of 20 to 2000 Hz | open: ReMoto has no intramuscular EMG | section 23 |
| Delay of the torque on the envelope of the EMG of the TA, sinusoid of 0.2 Hz from 0 to 10, 25 and 50% MVC | A11 with the command following the target through the calibration | Bradford et al. (2023), fine wires, 4 people (CC0) | 95 to 128 ms, against 187 to 243 ms in three people and 0 to 44 ms in the fourth | seeds 1 to 3, 7 to 22 s | does not reproduce | section 23 |
| Maximal isometric torque of dorsiflexion at 15° of plantar flexion | A11 with the tract in a Poisson process at 250 spikes/s, with the Hill muscle and with that of the scenario | Bradford et al. (2023), 6 people (CC0) | 8.86 N·m (Hill) and 17.34 N·m (SOCDS), against 30.5 to 52.5 N·m | seed 1, mean of 1.5 to 2.5 s | does not reproduce | section 23 |
| Maximal isometric torque of dorsiflexion at 15° of plantar flexion, with the whole pool of the TA recruited | A11 with the tract in a Poisson process at 1000 and 2000 spikes/s, with the Hill muscle and with that of the scenario | Bradford et al. (2023), 6 people (CC0); the share of the TA in the dorsiflexors from Ward et al. (2009) | 26.0 to 26.3 N·m (Hill) and 49.3 to 50.0 N·m (SOCDS), against 30.5 to 52.5 N·m for all the dorsiflexors and an estimated 17.4 to 29.9 N·m for the TA (57% of it) | seeds 1 to 3, mean of 1.5 to 2.5 s | against the share of the TA, the comparison the authors chose (an estimate): reproduces with the Hill muscle; does not reproduce with that of the scenario (twice it). The S units fire at rates people do not reach (row below) | section 23.6 |
| Discharge rate of the TA units in a contraction that recruits the whole pool | A11 with the tract in a Poisson process at 800 to 1000 spikes/s | Rubinstein and Kamen (2005); Van Cutsem et al. (1997) (published values) | median S unit 65 to 78 Hz and FF unit 42 to 65 Hz, against 28.1 ± 5.8 Hz at the MVC and at most 33.2 ± 14.7 Hz in a ramp to it; with 250 spikes/s the S units fire at 22 to 23 Hz and no FF unit fires | seed 1, 1.5 to 2.5 s | does not reproduce | section 23.6 |
| Isokinetic dorsiflexion: the torque at 15° of plantar flexion over the maximal isometric there (force–velocity) | A11 with the Hill muscle and `cdJointModel` "imposed", Poisson 250 spikes/s | Bradford et al. (2023), 6 people (CC0) | 0.78 at 30 °/s, against 0.66 [0.52–0.75]; 0.55 at 90 °/s, against 0.50 [0.39–0.57]; 0.23 at 300 °/s, against 0.40 [0.31–0.47] at a speed the files do not give (it passes 127 °/s) | seed 1, 10° after the start of the movement | reproduces (90 °/s); does not reproduce (30 °/s); open (300 °/s) | section 23 |
| Isokinetic dorsiflexion with the whole pool of the TA recruited (force–velocity) | A11 with the Hill muscle and `cdJointModel` "imposed", Poisson 1000 spikes/s | Bradford et al. (2023), 6 people (CC0) | 0.82 at 30 °/s and 0.61 at 90 °/s, above every person (0.52–0.75 and 0.39–0.57); 0.40 at 300 °/s, against 0.40 [0.31–0.47] at a speed the files do not give | seed 1, 10° after the start of the movement | does not reproduce (30 and 90 °/s); open (300 °/s) | section 23.6 |
| Maximal torque against the angle of the ankle, −25 to 15° (force–length) | A11 and A12 with the Hill muscle, Poisson 250 spikes/s | AnkleImage (Zhang et al., 2024) (CC BY 4.0): its files hold the guided ramps at each angle, not the maximal contractions | TA: highest at −5°, 0.78 of it at −25° and 0.84 at 15°; triceps surae: highest at 5°, 0.60 of it at −25° and 0.91 at 15° | seed 1, mean of 1.5 to 2.5 s | not checked | section 23 |
| Maximal torque of the TA against the angle with the whole pool recruited (force–length) | A11 with the Hill muscle, Poisson 1000 spikes/s | AnkleImage (Zhang et al., 2024) (CC BY 4.0): no maximal contractions in its files | highest at −10° (26.6 N·m), 0.86 of it at −25° and 0.82 at 15° | seed 1, mean of 1.5 to 2.5 s | not checked | section 23.6 |
| Maximal isometric torque of dorsiflexion at 15° of plantar flexion in the clone with the whole pool of the TA | A19 (`recruitment-ta-maximal-calibrated`) at −15°, with the Hill muscle and with that of the scenario | Bradford et al. (2023), 6 people (CC0); the share of the TA in the dorsiflexors from Ward et al. (2009) | 24.10 to 24.54 N·m (Hill) and 24.31 to 24.76 N·m (SOCDS), against an estimated 17.4 to 29.9 N·m for the TA (57% of the 30.5 to 52.5 N·m of all the dorsiflexors). With the continuous membrane not measured again (issue #143: the rate already fails) | seeds 1 to 3, mean of 1.5 to 2.5 s | against the share of the TA, the comparison the authors chose (an estimate): reproduces with both muscles | sections 23.7 and 2.1 |
| Discharge rate of the TA units at the maximal contraction of the clone, with the whole pool | A19 as published | Rubinstein and Kamen (2005); Van Cutsem et al. (1997) (published values) | all 350 units fire; median S unit 34 Hz, FR and FF units 32 to 35 Hz, against 28.1 ± 5.8 Hz at the MVC and at most 33.2 ± 14.7 Hz in a ramp to it. With the continuous membrane (issue #143), at 241 spikes/s for the same torque, the S units at 45.6 to 47.0 Hz | seeds 1 to 3, 1.5 to 2.5 s | reproduces; does not reproduce with the continuous membrane | sections 23.7 and 2.1 |
| Maximal isometric torque of plantar flexion with the ankle at 90° in the clone with the whole triceps surae | A21 (`recruitment-triceps-maximal-calibrated`) at 0°, with the muscle of the scenario and with the Hill muscle | Stafilidis and Sickinger (2019), 14 men with the knee extended (published values) | 219.1 to 219.7 N·m (SOCDS) and 173.2 to 173.3 N·m (Hill), against 126.7 ± 29.4 N·m (corrected for the position of the ankle), and above the 115 to 161 N·m the authors cite; the torque of people includes the other plantar flexors, 32% of their peak force in Arnold et al. (2010); at 70 to 90% of the torque, the triceps surae of the people alone gives 89 to 114 N·m | seeds 1 to 3, mean of 1.5 to 2.5 s | does not reproduce | sections 23.8 and 23.9 |
| Maximal isometric torque of plantar flexion with the ankle at 90° in the clone with the specific tension calibrated to it | A41 (`recruitment-triceps-maximal-torque-calibrated`) at 0°, with the muscle of the scenario and with the Hill muscle | Stafilidis and Sickinger (2019), 14 men with the knee extended (published values), 70 to 90% of their torque for the triceps surae alone | 112.9 to 113.2 N·m (SOCDS) and 99.1 to 99.2 N·m (Hill), against an estimated 89 to 114 N·m; the specific tension is 38 N/cm², in place of 61 | seeds 1 to 3, mean of 1.5 to 2.5 s, step 0.05 ms | reproduces (by calibration: the specific tension was chosen for this torque, so the row is not a validation) | section 23.10 |
| Maximal force and torque of the soleus alone with the ankle at 90°, in that clone | A41 as published, and with the Hill muscle | Maganaris et al. (2001), 6 men, the soleus stimulated at 100 Hz with the knee at 60° (published values) | force of the tendon 1721 N (SOCDS) and 1547 N (Hill), against 1783 ± 118 N; torque 71 and 64 N·m, against 107 ± 7 N·m: the moment arm is 4.1 cm, against 6.0 ± 0.3 cm in the contraction | seed 1, mean of 1.5 to 2.5 s, step 0.05 ms | reproduces (the force, SOCDS); does not reproduce (the force with the Hill muscle; the torque) | section 23.11 |
| Maximal isometric torque of plantar flexion at 20° of dorsiflexion, knee extended, in that clone | A41 at 20°, with the muscle of the scenario and with the Hill muscle | Morse et al. (2005), 12 young men (published values), 70 to 90% of their torque for the triceps surae alone | 96 N·m (SOCDS) and 94 N·m (Hill), against an estimated 120 to 154 N·m (171.4 ± 31.7 N·m of all the plantar flexors) | seed 1, mean of 1.5 to 2.5 s, step 0.05 ms | does not reproduce | section 23.11 |
| Discharge rate of the units of the triceps surae at the maximal contraction of the clone, with the whole nuclei | A21 as published; A21 with the `gKQ` of A22; A41 (`recruitment-triceps-maximal-torque-calibrated`) as published | Kallio et al. (2013), soleus, table 1 (published values) | all 1760 units fire; median S unit 36 to 37 Hz, FR and FF units 37 to 43 Hz, against 19.9 ± 7.3 Hz (8 units of 5 men). With the `gKQ` of A22: S 19 Hz, FR and FF 22 to 25 Hz; A41, which has it, the same | seeds 1 to 3, 1.5 to 2.5 s | does not reproduce (A21); reproduces (with the `gKQ` of A22, and A41) | sections 23.8, 15.3 and 23.10 |
| Isokinetic dorsiflexion in the clone with the whole pool (force–velocity) | the keys of A19 on A11, with the Hill muscle and `cdJointModel` "imposed" | Bradford et al. (2023), 6 people (CC0) | 0.81 at 30 °/s and 0.60 at 90 °/s, above every person (0.52–0.75 and 0.39–0.57); 0.37 at 300 °/s, against 0.40 [0.31–0.47] at a speed the files do not give | seed 1, 10° after the start of the movement | does not reproduce (30 and 90 °/s); open (300 °/s) | section 23.7 |
| Maximal torque of the TA against the angle in the clone with the whole pool (force–length) | the keys of A19 on A11, with the Hill muscle | AnkleImage (Zhang et al., 2024) (CC BY 4.0): no maximal contractions in its files | highest at −10° (25.1 N·m), 0.85 of it at −25° and 0.83 at 15° | seed 1, mean of 1.5 to 2.5 s | not checked | section 23.7 |
| Force–length with the muscle of the scenarios | A11 and A12 as published (SOCDS) | — | the force does not depend on the angle; the torque follows the moment arms alone (TA 16.10 N·m at −25° to 19.39 N·m at 15°; triceps surae 188.5 N·m at −20° to 160.5 N·m at 15°) | as above | absent | section 23 |
| RMS of the SOL, GM and GL in % of that of the maximal contraction, isometric plantar flexion at 10 to 70% MVC | A12 with a constant command | Crouzier et al., 20 people (CC0; summary values) | the order SOL > MG > LG from 10 to 50%, as in people; the LG at 10.1, 19.2, 28.4 and 34.8% from 10 to 40%, above every person (1.0–5.8, 1.8–12.5, 3.9–21.9 and 7.8–31.8), the MG above every person at 30 and 40%; from 50% the three inside the range | seeds 1 to 3, 2 to 5 s, band-pass of 20 to 1000 Hz | reproduces (the order, 10 to 50%; the level, 50 to 70%); does not reproduce (the level, 10 to 40%) | section 23 |
| Fatigue index of single S, FR and FF units, trains of 13 pulses at 40 Hz one a second for 2 min | the trains of `fatigue-mg-stimulation` on the first, the middle and the last unit of each type of its pool (`FatigueTest`) | Burke et al. (1973), Table 1 (published values) | 0.994 to 0.996 (S), 0.882 to 0.923 (FR) and 0.001 to 0.205 (FF), against above 0.75, above 0.75 and below 0.25; the middle units by calibration | `muscleFatigue` of the scenario, step 0.05 ms | reproduces | section 24 |
| Time course of the force of an FF unit in that test | as above, the middle FF unit | Burke et al. (1973), Text-fig. 1 (published figure) | nearly a straight line, 0.81 at 30 s, 0.59 at 1 min and 0.10 at 2 min, against a decline that began about the 30th train and was profound at 1 min | as above | does not reproduce | section 24 |
| Fatigue of S and FR units over minutes of that test | as above, the middle S and FR units, 60 and 6 min | Burke et al. (1973), Text-figs. 2 and 3 (published figures) | S 0.85 at 60 min, against no change; FR 0.69 at 6 min, against about 0.77 | as above; no recovery in the model | does not reproduce | section 24 |
| Slowing of the relaxation of an FF unit with fatigue | as above, the middle FF unit | Burke et al. (1973), Text-fig. 1 (published figure) | from the peak of a train to half of it, 147 ms in the first and 218 ms in the 120th, against a marked slowing, mostly of the falling phase, with no number | as above | open: no number to compare, and the model slows the rise with the fall | section 24 |
| Fatigue of the muscle, without the option | every public scenario but `fatigue-mg-stimulation` | — | a unit gives the same twitch at every spike | `muscleFatigue` absent or 0, the default | absent (by default) | `MuscleFatigueTest`; issue #105 |
| Gamma order of the intervals of pyramidal tract neurons, in a hold | the tract of A11 (gamma of order 4) | Turner, Pasquereau and DeLong (2026), DANDI:001636, 97 neurons of two monkeys (CC BY 4.0) | order from the LV 4.5 [3.3–7.6] (3.8 and 4.8 by monkey), against 4; from the CV 1.5 [0.9–2.3] | before MPTP; the hold before each movement of the wrist or the elbow, at least 100 intervals a neuron; the arm of a monkey, not the leg of a person | reproduces (by the LV) | section 26 |
| Coherence between the cumulative spike trains of two groups of units of the TA, 1 to 5 and 15 to 30 Hz, isometric dorsiflexion at 15 to 30% MVC | A11 as published | Zicher et al. (2025), 7 people, decomposed here (CC BY 4.0) | 0.07 to 0.15 and 0.038 to 0.056, against medians of 0.61 to 0.66 and 0.28 to 0.32: below every person at every level | seeds 1 to 3, 2 to 32 s, as many units a group as the median of the people (10 to 13) | does not reproduce | section 26 |
| CV of the force of the TA, isometric dorsiflexion at 15 to 30% MVC | A11 as published | Zicher et al. (2025), 7 people (CC BY 4.0) | medians of the seeds 1.16 to 2.09%, against medians of the people of 1.36 to 1.73% (range 0.88 to 4.58%); one seed of three at 20% above the range (2.78% against 2.57%) | seeds 1 to 3, 2 to 32 s; the people about 55 s of the hold | reproduces | section 26 |
| Coherence of the EEG with the cumulative spike train of the TA, 15 to 30 Hz | A11 with an oscillation of 15 to 30 Hz added to the rate of its tract | Zicher et al. (2025), 7 people (CC BY 4.0) | that of the oscillation itself 0.39 to 0.45 at 2.5% of the rate, against medians of the EEG of 0.049 to 0.086 (27 of the 56 contractions above the chance level of 0.053) | grid at 20%, seed 1 | open: ReMoto has no EEG, and its oscillation bounds the coherence from above, the EEG of the people from below | section 26 |
| Force CV and the two coherences between groups together, TA, 15 to 30% MVC | A11 with a slow common modulation (d) and a beta oscillation (b) added to the rate of its tract, gamma orders 1, 4 and 10 | Zicher et al. (2025), 7 people (CC BY 4.0) | none of the 24 of a grid, and none of 24 more of a search, puts the three in the middle half of the people at 20%; one of the grid (d = 1%, b = 2.5%, order 4) puts the force CV and both coherences in their range at 20% with seed 1, and does so in 1 of 12 runs at 15 to 30% with seeds 1 to 3 (the coherence from 1 to 5 Hz below every person at 15, 25 and 30%; the force CV above every person with two seeds at 20%) | grid of 24 commands at 20%, seed 1; the best one at 15 to 30%, seeds 1 to 3; the search of `calibrate`, 24 commands at 20%, seed 1 | does not reproduce | section 26 |
| Coherence between two groups of units of the TA from 1 to 5 and from 15 to 30 Hz, and that of the β of the command with their trains, isometric dorsiflexion at 15 to 30% MVC, on the pool of A19 with the command of section 38 | A29 (`recruitment-ta-coherence-20-calibrated`) at 20%; its command at the rates of 15, 25 and 30% of A19 (not scenarios): a slow input from 1 to 5 Hz of 2% of the rate and a β from 15 to 30 Hz of 5% | Zicher et al. (2025), 7 people (CC BY 4.0) | from 1 to 5 Hz, medians of the seeds 0.55, 0.56, 0.57 and 0.49 at 15, 20, 25 and 30%, against medians of 0.61 to 0.66: inside the quartiles of the people at 15 to 25%, inside their range at 30%; from 15 to 30 Hz, 0.38, 0.34, 0.33 and 0.26, against 0.28, 0.32, 0.28 and 0.29: inside the quartiles at 20 and 30%, above them and inside the range at 15 and 25%. β with the trains, 0.58 to 0.68, above the EEG of every person (0.37 at most), one-sided as in section 26.3 | seeds 1 to 3, 2 to 32 s, step 0.05 ms; seed 1 at 0.025 ms within 0.04 | reproduces (the depths of the slow input and of β chosen to meet it) | section 38 |
| Force CV, discharge rate and CoV together with those coherences, TA, 15 to 30% MVC | as the row above | Zicher et al. (2025), 7 people (CC BY 4.0) | force CV 2.68, 2.85, 3.39 and 3.63% (medians of the seeds), above the third quartile of the people at every level and above every person at 20% (2.57 at most); 17.8 to 21.8 spikes/s with a CoV of 0.054 to 0.069, against 10.0 to 16.1 and 0.134 at least: faster and more regular than every person. The β raises the mean torque 0.9 to 2.0 points above the level (medians of the seeds) | seeds 1 to 3, 2 to 32 s, step 0.05 ms | does not reproduce | section 38 |
| CoV and coherence of the units of the TA together, with a noise of each motoneuron of its own, isometric dorsiflexion at 20% MVC | the command of A29 with an excitatory noise of 125 inputs/s per motoneuron (`GMAX` 12000) and the rate of the tract at 129 spikes/s (not a scenario) | Zicher et al. (2025), 7 people (CC BY 4.0) | CoV 0.189 (median of the seeds), against a median of 0.170; coherence between two groups of units 0.06 from 1 to 5 Hz and 0.07 from 15 to 30 Hz, at chance, against medians of 0.62 and 0.32. With the slow input and β three times as deep, 0.40 and 0.41, below the first quartile and above the third, with a force CV of 4.58% (2.57 at most in the people) | seeds 1 to 3, 2 to 32 s, step 0.05 ms; seed 1 at 0.025 ms within 0.02 | does not reproduce (the two together) | section 39 |
| CoV, coherence of the units of the TA and force CV together, with a weaker noise of each motoneuron of its own, isometric dorsiflexion at 20% MVC | the command of A29 with an excitatory noise of 125 inputs/s per motoneuron (`GMAX` 9000), the slow input at 2.25% of the rate and β at 5.625%, and the rate of the tract at 149 spikes/s (not a scenario) | Zicher et al. (2025), 7 people (CC BY 4.0) | CoV 0.147 (median of the seeds), against a median of 0.170; coherence between two groups of units from 1 to 5 Hz 0.151, below the lowest person (0.155), with a force CV of 2.45% (2.57 at most in the people). With the slow input at 2.5% and β at 6.25%, 0.197, inside the range of people, with a force CV of 2.68%, above every person | seeds 1 to 3, 2 to 32 s, step 0.05 ms | does not reproduce (the three together) | section 40 |
| Intrinsic stiffness of the ankle against perturbations of its position, at rest and at −5 N·m | `ankle-position-perturbations` as published (−4.30 N·m) and with no command (rest) | van 't Veld et al. (2021a), 10 people (CC BY 4.0) | 37.1 N·m/rad at −4.30 N·m and 18.1 at rest, against medians of 90.9 (75.9–105.2) at −5 N·m and 51.6 (31.9–79.9) at 0 N·m; below the lowest period of every subject (45.7–90.3 and 20.1–55.6); 36.8 to 54.7 over seeds 1 to 3 and a point every 0.5 to 4 ms, with no trend in the spacing, every run below the median of every subject | seed 1 (seeds 1 to 3 in section 25.3), step 0.05 ms, the last 18 s of 20 s of perturbation, the same identification on both | does not reproduce | section 25; the spacing of the points and the seeds, section 25.3 |
| Reflex gain of the ankle against perturbations of its position, at rest and at −5 N·m | as above, and with the Ia→motoneuron conductances off | van 't Veld et al. (2021a), 10 people (CC BY 4.0) | 25.5 N·m·s/rad at −4.30 N·m (22.4 to 26.3 over the runs of section 25.3), 2.3 times 10.94 (8.15–19.60) at −5 N·m; 1.87 at rest and with the conductances off, the floor of the method, against 6.11 (3.81–16.67) at 0 N·m | as above | does not reproduce | section 25; what sets it, sections 25.2 and 25.5 |
| Intrinsic stiffness and reflex gain of the ankle against perturbations of its position, with the short-range stiffness of the Hill muscle | the variant of `ankle-position-perturbations` with a point every 1 ms, with `hillShortRangeStiffness` [280, 0.0057, τ] in the four muscles, τ = 30, 100 and 300 ms, and the command raised to keep the torque (56 to 62 spikes/s) | van 't Veld et al. (2021a), 10 people (CC BY 4.0) | at −4.29 N·m K 89.7, 116.5 and 128.4 N·m/rad, against 90.9 (75.9–105.2) at −5 N·m: in the range with 30 ms, above it with 100 and 300; G 3.60, 5.88 and 8.05 N·m·s/rad, against 10.94 (8.15–19.60): below every subject; at rest unchanged (18.0) | seed 1, step 0.05 ms, the same identification, linear between two runs on either side of −4.29 N·m; τ has no source | open: K in the range for one τ of three, G below the range for all three | section 25.1 |
| Reflex gain and intrinsic stiffness of the ankle against perturbations of its position, with the Ia→motoneuron conductances scaled | the variant of `ankle-position-perturbations` with a point every 1 ms, with the GMAX of the `AF Ia-MN *` rows of the four muscles times 0.55, 0.5 and 0.25, and the command raised to keep the torque (66.1 to 70.5 spikes/s) | van 't Veld et al. (2021a), 10 people (CC BY 4.0) | at −4.07 to −4.59 N·m G 12.1, 9.6 (10.1 and 9.1) and 4.85 N·m·s/rad, against 10.94 (8.15–19.60) at −5 N·m: in the range at 0.55 and 0.5, below it at 0.25; K 33.1 to 38.0 N·m/rad, against 90.9 (75.9–105.2) | seeds 1 and 2 at 0.5, seed 1 otherwise; step 0.05 ms; the same identification; the factor is a measure, not a calibration | reproduces (G at 0.55 and 0.5); does not reproduce (G at 0.25; K) | section 25.2 |
| Reflex gain and intrinsic stiffness of the ankle against perturbations of its position, without the mass of the intrafusal fibres | `ankle-position-perturbations` with `spindleMass` "none" and the command raised to 64 spikes/s | van 't Veld et al. (2021a), 10 people (CC BY 4.0) | at −4.73 to −5.00 N·m G 11.4 to 12.1 N·m·s/rad, against 10.94 (8.15–19.60) at −5 N·m, where the scenario as published gives 23.0 to 25.5; K 35.0 to 37.2 N·m/rad, against 90.9 (75.9–105.2) | seeds 1 to 3, step 0.05 ms, the same identification | reproduces (G); does not reproduce (K) | section 25.5 |
| Latency and size of the M1 and M2 reflexes of the soleus on ramp-and-hold perturbations into dorsiflexion | the 49 ramps of each of the twelve trials of subject 1 imposed on `ankle-position-perturbations`, CM_ext at 61 spikes/s (−2.88 N·m), one run per trial | van 't Veld et al. (2021b), 10 people (CC BY 4.0) | M1 from 49.8 ms (48.3–50.8 by trial), peak at 62.5, against 45.7 (36.1–47.9) and 50.0 (41.0–55.2); M1 rises 32.5 (28.0–37.9) and M2 1.1 (0.9–1.5) times the background above it, against 6.5 (3.3–24.7) and 3.0 (1.3–6.2); one trial gave 49.8 ms, 32.8 and 1.0 | seeds 1 to 12, step 0.05 ms, the windows by the rule of section 25 | does not reproduce | section 25 (one trial) and 25.3 (twelve); the delay of M1, part by part, in section 25.2; with the group II afferents, section 25.4; without the mass of the spindle (`spindleMass` "none", off by default), M1 8.9 and M2 4.7, inside the people, from 51.5 ms and with its peak at 66.5, later than every subject (section 25.5) |
| Dependence of the M1 and M2 reflexes of the soleus on the acceleration, the velocity and the duration of the ramp | as above | van 't Veld et al. (2021b), 10 people (CC BY 4.0) | M1 against the acceleration 0.06 ± 0.02 and the velocity 0.59 ± 0.02, against 0.17 (−0.01–0.35) and 0.09 (−0.05–0.34); over the first 10 ms of M1, 0.36 ± 0.02 and 0.60 ± 0.02, against 0.27 (0.16–0.43) and −0.02 (−0.07–0.29); M2 against the acceleration 0.19 ± 0.05, the velocity 0.89 ± 0.07 and the duration 0.31 ± 0.02, against −0.07 (−0.21–0.06), 0.36 (0.12–0.78) and 0.26 (−0.01–0.55); M2 of the gastrocnemii against the acceleration −0.60 ± 0.11 and −0.53 ± 0.11, below every subject | as above, the mean of the coefficients of the twelve trials ± its standard error | does not reproduce (M1, except against the acceleration over its first 10 ms; M2 against the acceleration and the velocity); reproduces (M2 against the duration) | sections 25, 25.2 and 25.3; with the group II afferents, section 25.4; without the mass of the spindle (`spindleMass` "none", off by default), M1 against the acceleration 0.16 ± 0.09 and the velocity 0.23 ± 0.11, and M2 against the three, inside the people (section 25.5) |
| Size and dependence of the M2 reflex of the triceps surae on the ramps, with the group II afferents on | the runs of the two rows above with the group II afferents of the four muscles and the interneurons gII on (`II` and `gII` in `NEURON_TYPE`), with the synapses of configuration 24 that E8 carries; in one trial, those of the triceps surae from `projectfr-postural-control` | van 't Veld et al. (2021b), 10 people (CC BY 4.0) | a second burst at 85 to 90 ms, 35 to 40 ms after the onset of M1, inside the window of M2; M2 of the soleus, the medial and the lateral gastrocnemius 11.7, 18.6 and 26.9 times the background above it, against 3.0 (1.3–6.2), 1.2 (0.1–3.1) and 1.9 (0.7–3.9), and with the synapses of postural control (one trial) 5.3, 8.9 and 15.6; M2 of the soleus against the acceleration 0.41 ± 0.06, the velocity −0.23 ± 0.06 and the duration 0.66 ± 0.02, against −0.07 (−0.21–0.06), 0.36 (0.12–0.78) and 0.26 (−0.01–0.55); the three effects of each gastrocnemius inside the range of the people | seeds 1 to 12, step 0.05 ms, the windows by the rule of section 25, the mean of the coefficients of the twelve trials ± its standard error | does not reproduce (the size, its order between the muscles, and the soleus against the three factors); reproduces (the latency, and the gastrocnemii against the three factors) | section 25.4 |
| Latency and size of the M1 reflex of the triceps surae on the pulse-step perturbations at −5 N·m | `ankle-position-perturbations` as published (−4.30 N·m), its 33 perturbations into dorsiflexion | van 't Veld et al. (2021a), 10 people (CC BY 4.0), the EMG brought to the clock of the device | onset 52.7 ms against 46.6 (40.5–51.8); M1 of the soleus 29.5 (28.6–44.0) times the background above it, against 9.1 (3.4–26.7); of the medial and the lateral gastrocnemius 14.7 and 16.2, against 2.6 (0.3–5.4) and 3.4 (1.1–16.9) | seeds 1 to 3, step 0.05 ms, the onset at half the peak of the soleus | does not reproduce | section 25.3 |
| Frequency and excursion of the clonus of the ankle after a quick dorsiflexion, with the foot held up | `ankle-clonus` (E9) as published | Wallace, Ross and Thomas (2012), 14 people with a chronic cervical spinal cord injury (published values) | 2.46 Hz and 2.9° from peak to peak, sustained while the torque is held, against 5.4 ± 0.9 Hz (4.5–7.0) and 10 ± 3°; 3.58 Hz with the twitches of the triceps 0.6 times as long; with the twitch of the whole triceps in the range of people, 2.42 to 2.87 Hz over 18 points of gain (0.6 to 2.0 µS), stiffness of the joint (20 to 80 N·m/rad) and viscosity (0.3 to 2.2 N·m·s/rad); 3.0 to 3.4 Hz with the twitches of a chronically paralysed muscle; 4.4 to 4.8 Hz only with the reflex in the gastrocnemii alone and those twitches | seeds 1 and 2, step 0.05 and 0.025 ms, 6 and 10 s, the cycles from 3 s; the map of section 28.1, seed 1, 5 s, its best point also with seed 2 and a step of 0.025 ms | does not reproduce | sections 28 and 28.1 |
| Excitability below threshold: strength–duration time constant, threshold electrotonus and current–threshold slope of the motor and sensory axons | the node of Ranvier at 34 °C, `remoto threshold-tracking` | Howells et al. (2012), median nerve of 10 people (published values) | time constant 430 and 584 µs, against 425 ± 23 and 561 ± 49; TEd(90–100) 45.2 and 40.8%, against 45.7 ± 0.7 and 41.3 ± 1.2; slope at rest 0.57 and 0.74, against 0.57 ± 0.02 and 0.75 ± 0.07; peak of −100% for 300 ms in the sensory axon −330%, against −359 ± 12 | test pulse of 1 ms, step 0.05 ms; mean ± standard error in the people, whose data the parameters were fitted to | reproduces (but for the peak under −100%, 2.4 standard errors short) | section 29 |
| Recovery cycle of the motor and sensory axons after a spike | as above | Howells et al. (2012), median nerve of 10 people (published values) | superexcitability −10.6 and −12.0%, against −22.0 ± 2.2 and −16.0 ± 2.2; relative refractory period 2.41 and 3.10 ms, against 2.8 ± 0.1 and 3.5 ± 0.1; late subexcitability 15.1% in the motor axon, against 16 ± 1 | conditioning pulse of 1 ms at 3 thresholds; at 1.05, −16.5 and −14.4%, 2.99 and 3.70 ms | does not reproduce (superexcitability of the motor axon and the refractory periods); reproduces (late subexcitability) | section 29 |
| Rate of the fasciculation potentials on the surface EMG at rest, SOL | `projectfr-h-reflex-m-wave` with the nerve off; `fasciculationRate` 0.001 | Bashford et al. (2020), the gastrocnemius in ALS (published values) | 51.5 potentials a minute, against a baseline of 51.8 (strong muscles 79.7, weak 23.8; BFS 15.5); 54.0 programmed, the 95% of the Poisson counts 44.0 to 64.5 | runs of 30 s, seeds 1 to 4, subject 1, step 0.05 ms; EMG without noise, a potential from 0.1 µV | reproduces, by the choice of the rate: the rate is an input, and the EMG gives back the rate programmed | section 30; `FasciculationTest` |
| Interval from a fasciculation to its F response | the same, `fasciculationRate` 2 and `recurrentDischarge` 1 | Kleine et al. (2012), the gastrocnemius in ALS and in BFS (published values) | 31.35 to 37.50 ms in the soleus, against peaks at 35 (ALS) and 32 ms (BFS) | 150 ms, seed 1, step 0.05 ms; the fasciculations with no other spike of their unit within the way there and back; another muscle of the same nerve | reproduces | section 30; `FasciculationTest` |
| Fasciculations, without the option | every public scenario | — | no motoneuron fires on its own | `fasciculationRate` absent or 0, the default | absent (by default) | `FasciculationTest`; issue #129 |
| Area of an epoch of 300 ms of the surface EMG of the TA in its strongest contraction, which the index of the number of motor units (MUNIX) asks to be above 20 mV·ms | `recruitment-ta-trapezoid` with the tract constant at 250 spikes/s, the maximal contraction of the scenarios, and at 1000 | the criterion of Zhou, Li and Rymer (2012) (published value) | 10.4 to 11.8 mV·ms at 250 spikes/s, so no epoch passes; 34.3 at 1000, with the whole pool firing | subjects 1 to 3 at 250 and 1 at 1000, seed 1, step 0.05 ms, the EMG without noise | does not reproduce | section 31 |
| Crosstalk of the surface EMG between muscles, without the option | every public scenario | De Luca and Merletti (1988), Germer et al. (2021) and others, section 32 (published values) | the EMG of each muscle has none of the others in it | `emgCrosstalk` absent or 0, the default | absent (by default) | `EmgCrosstalkTest`; issue #111 |
| The rows of the calibrated clones with every value of the profile of the ankle together | copies of A14 to A22, A24 to A27 and B11 to B14 whose diff names `"profile": "ankle"` (not public scenarios); the command of A14 to A18 and A25 to A27 found again for the same fraction of the maximal contraction of the copy | the references of the rows of each clone | the rows of A19, A20, A22, A24, B12, B13 and B14 as in the clones, but for the pairs of B14 (the soleus at 50 ms 0.01 of the first, against 0.43; still out at the other intervals); A21: S units at 19 Hz against 19.9 ± 7.3 Hz, torque 159.1 to 159.3 N·m (Hill) and 197.9 to 198.5 N·m (SOCDS) against 126.7 ± 29.4 N·m; B11: persistence of the F wave of the soleus 0.99 against 0.86 and 0.83, amplitude 342 µV against 370 ± 169 and 350 ± 120 µV; SD of the force 0.122 and 0.233% of the maximum in A14 and A15, against 0.15 [0.14; 0.17] and 0.37 [0.30; 0.42]; MDF of the medial gastrocnemius at 5% 149.2 and 150.8 Hz (A16, A25), against 122.9 ± 20.9 Hz; the other MDF as in the clones | the protocol of each clone; seeds as in each row | reproduces (the rate of A21; the rows of seven; the MDF of the soleus and the lateral gastrocnemius in A16 to A18 and A25 to A27); does not reproduce (the persistence of the F wave of the soleus in B11 at 0.023, taken by the Ia synapses of B12 and given back by 0.009, section 37.3; the torque of A21; the SD of the force in A14 and A15 and the MDF of the medial gastrocnemius at 5%, both taken by the weight of the tract by size) | section 37.2 |
| F wave of the soleus with the profile of the ankle: persistence, amplitude and latency | copies of B11 whose diff names `"profile": "ankle"` (not public scenarios), 60 mA on the PTN; `recurrentDischarge` 0.0077 to 0.013 and 0.023 | Fisher (1978), Table 1 (published values) | persistence from 20 µV 0.79, 0.82, 0.86, 0.89 and 0.92 with 0.0077, 0.0085, 0.009, 0.010 and 0.013, 0.99 with 0.023, against 0.86 and 0.83; amplitude 175 µV with 0.009 (233 µV from 0.013), against 370 ± 169 and 350 ± 120 µV; onset 28.75 ms, against 30.2 ± 2.7 and 30.5 ± 2.3 ms | 60 stimuli for each of three seeds of the subject; the F wave on the EMG minus that of the same stimulus without the discharge; an F wave from 20 µV | reproduces (the persistence and the latency with 0.009, the value of the profile); does not reproduce (the amplitude, as in B11) | section 37.3 |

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

The default step is **0.05 ms**, with **fourth-order Runge-Kutta** on the membrane. That is the
value of the published work, and it should not be changed without readjusting what was published
with it.

The membrane has local error O(h⁴), and with a membrane τ in milliseconds the ODE error is orders of
magnitude smaller than the effects below. **Lowering the step "to integrate better" attacks the
wrong cause.** ReMoto is a hybrid system — continuous equations plus discrete threshold events — and
the step sensitivity comes from event detection pinned to the grid, not from the integrator. Three
channels:

| channel | what it is | order |
|---|---|---|
| spike instant | the spike was stamped at the step boundary, not at the crossing | O(h) |
| spike existence | a peak that crosses the threshold between two samples does not exist | categorical |
| refractory gate | `t − last > refractory` compares instants that are already quantised | O(h), compounded |

The first and the third are **fixed**: `Membrane.somaSpikeTime()` interpolates the instant within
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
isolated motoneurons: three of the 900 of the soleus of `bistability-spasticity` (the first slow
one, a fast fatigue-resistant one and the last fast one; units 1, 825 and 900), built by the
factory of the engine with each membrane and `gammaCa` 0.3 and 0.05, and characterised by
`MotoneuronCharacterization` at 0.1, 0.05, 0.025, 0.0125 and 0.00625 ms. The currents of the f–I
points are multiples of the rheobase found at the finest step, the same at every step. Engine
`ap1`; `MotoneuronStepSurveyTest` writes the whole table with `-Dremoto.step.survey=FILE`.

Error of the default step, 0.05 ms, against 0.00625 ms (range over the three units and the two
levels):

| quantity | pulse membrane | continuous membrane |
|---|---|---|
| input resistance | none (0.0000%) | none (0.0000%) |
| time constant | 0.006 to 0.014%, order 2 | 0.09 to 0.18%, order 1 |
| rheobase | −2.7 to −0.04%, not converging | none: the same to the 0.0002 nA of the search |
| rate at 1.1 to 3 times the rheobase | −6.0 to +4.6% | −0.41 to +0.49% |
| amplitude of the afterhyperpolarisation | −2.7 to −1.6% | −1.8 to +2.3% |
| duration of the afterhyperpolarisation | −0.34 to +0.20% | −0.01 to +0.16% |

- **The continuous membrane converges, with an apparent order near 2 in the rates** (1.2 to 2.2
  between the three finest steps in most points), and its error at the default step is under 0.5%.
  The time constant converges with order 1: the gates advance by exponential Euler with the
  potential frozen in the step. That "time constant" is not passive in this membrane — 57 ms in
  the smallest unit with `gammaCa` 0.3, 22 ms with 0.05, against 11.5 ms in the pulse membrane:
  the persistent currents are already open at the 0.5 nA of the probe.
- **The pulse membrane does not converge smoothly**: the rheobase of the smallest unit with
  `gammaCa` 0.3 reads 3.459, 3.297, 3.053, 3.459 and 3.388 nA from the coarsest to the finest step,
  and the rates near the rheobase move by several percent. That is the grid-pinned event of the
  table above (the start of a pulse, of the calcium current here), not the integrator; it is
  larger near the rheobase, where one event more or less changes the interval.
- **0.1 ms is too coarse for the continuous membrane**: at 3 times the rheobase a fast unit reads
  103 spikes/s where the finer steps read 94.5 to 94.9, and another 125 where they read 180.
- **Above the range in which they fire repetitively, the motoneurons of the continuous membrane
  stop**: at about 3 times the rheobase in the largest unit (69 nA) the soma fires once and stays
  between 36 and 41 mV — depolarisation block. The pulse membrane has no such state and reads the
  ceiling of the refractory period, 200 spikes/s. Just below the block, an action potential that
  comes less than a refractory period after the last one is not reported, and the reported rate
  can fall (unit 825 with `gammaCa` 0.3 reads 94.5 spikes/s at 3 times its rheobase and 111, at
  intervals of exactly 9.0 ms, at 5 times).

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

**The same question on the network.** The scenario `bistability-spasticity` (900 soleus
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

The weekly workflow (`full-duration.yml`, issue #46) checks the two categorical claims on the 8 s of
the scenario at the default step.

**The two membranes in the ankle tasks: the continuous one needs a lower command** (issue #81). The
six `aidp-*` scenarios have the pulse membrane and the descending command of ReMoto_AIDP. With
`legacy.settings.cdMotoneuronModel` set to `mnModelContinuous` and nothing else changed, the same
command gives more force. At seed 1, 12 s, the mean over 4 to 10 s:

- in `aidp-force-task-s0`, a torque of −93.65 N·m against −83.11 with pulses;
- in `aidp-position-task-s0`, a mean angle of −0.929° against −0.115°.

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
- **The two membranes cost the same.** `aidp-position-task-s0` at seed 1, one run at a time with
  8 threads on an otherwise idle machine (Intel Core i5-10210U, Java 25.0.2, `-Xmx8g`), twice each:
  471 and 499 s with pulses, 488 and 475 s with the continuous membrane, about 40 times real time.
  The repeated runs gave byte-identical results; their manifests differ only in the id and the
  times of the run.

A comparison between two conditions of these tasks, two subjects or two commands, has to use the
same membrane in both. Changing the membrane alone, at the same mean angle, multiplies the standard
deviation of the angle by about 1.8. The six `aidp-*` scenarios of the program keep the pulse
membrane and its command; `aidp-position-task-s0-continuous` is the position task of S0 with the
continuous membrane and the plateau of 61.4 spikes/s (61.391 in the file), at seed 1, with the
motor units at random like the six. With them, at seed 1, the mean angle is −0.126° against
−0.120° in `aidp-position-task-s0`, and its standard deviation 0.131° against 0.058°, 2.2 times:
the mean stays calibrated and the variability stays larger. Without the random positions the
scenario repeats, byte for byte, the run of this section at seed 1.

**S1 and S2 with the continuous membrane** (issue #119). The position tasks of S1 and S2
(`aidp-position-task-s1` and `-s2`) were run with `cdMotoneuronModel` set to `mnModelContinuous`,
the units at random as in the six, and only the plateau of the command changed:

- **S1** takes the command of `aidp-position-task-s0-continuous`, 61.391 spikes/s, as its pulse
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
- **S1 is the public scenario `aidp-position-task-s1-continuous` (G8).** It is the run of seed 1
  above, with only its name and description changed: the mean angle is −0.188° against −0.165° in
  `aidp-position-task-s1`, and its standard deviation 0.184° against 0.092°.
- **S2 is the public scenario `aidp-position-task-s2-continuous` (G9), with the plateau of the
  search.** It is the run of seed 1 above at 96.66 spikes/s, with only its name and description
  changed: the mean angle is −0.166° against −0.162° in `aidp-position-task-s2`, and its standard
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
the plateau stays. The copies of `aidp-force-task-s0`, `-s1` and `-s2` change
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
  - This holds for `aidp-force-task-s2` as published. The 5 N of the medial gastrocnemius are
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
    It concerns `aidp-force-task-s0` to `-s2` as published, not the copies.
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
- **They are the public scenarios `aidp-force-task-s0-continuous`, `-s1-continuous` and
  `-s2-continuous` (G10 to G12).** Each is the run of seed 1 above, with only its name and
  description changed. Over 4 to 10 s the mean torque is −83.27, −83.30 and −40.40 N·m, against
  −83.04, −83.07 and −40.35 N·m in `aidp-force-task-s0`, `-s1` and `-s2`. Its standard deviation
  is 0.17, 0.16 and 0.17 N·m, against 0.15, 0.18 and 0.17 N·m.

**The calibrated clones of the first batch with the continuous membrane** (issue #143). Issue #139
made the first batch of calibrated clones (A14 to A22, B11 to B14), all with the pulse membrane.
Here each clone that depends on the membrane is run with `cdMotoneuronModel` =
`"mnModelContinuous"`, its command recalibrated to the target of the first batch (the mean torque
of the level), and the rows of the validity matrix that the clone reproduces are measured again,
with the same seeds and conditions and at 0.025 against 0.05 ms. A clone that keeps every row
would become a public scenario, as `aidp-force-task-s0-continuous` did (issue #137). The ageing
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

- **B12 (`projectfr-h-reflex-m-wave-ia-calibrated`): the H reflex grows above the people.** Eight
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
- **B11 (`projectfr-h-reflex-m-wave-calibrated`): the F wave of the soleus falls below Fisher; that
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
- **B14 (`projectfr-h-reflex-m-wave-root-calibrated`): the latencies and the strength-duration curve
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
- **B13 (`projectfr-h-reflex-m-wave-depression-calibrated`): the depression moves away from the
  Hill curve.** With the continuous membrane the keys of B12 give a larger reflex, so the intensity
  was found again on the same grid of section 14.1 (5.40 to 5.70 mA by 0.02, seeds 1 to 3): 5.52 mA
  gives 0.47, 0.46 and 0.54 of Hmax (5.55 mA and 48 to 52% with pulses). Trains of 10 pulses, the
  depression of the Ia synapses of the clone ("D", 4500 ms and 1.7%), seeds 1 to 3, the processing of
  section 14.1; the depression in %, mean of the seeds (their range):

  | rate (Hz) | Hill curve | pulse | continuous |
  |---|---|---|---|
  | 0.1 | 0.1 | −0.5 | 1.0 (−0.1 to 1.5) |
  | 0.2 | 1.0 | 0.9 | 4.3 (3.4 to 5.1) |
  | 0.3125 | 3.3 | 6.5 | 9.5 (7.6 to 11.3) |
  | 0.5 | 10.1 | 8.9 | 15.1 (12.7 to 16.1) |
  | 1 | 24.0 | 20.5 | 25.5 (24.6 to 26.1) |
  | 2 | 28.8 | 27.8 | 30.3 (28.8 to 31.4) |
  | 5 | 29.6 | 31.8 | 35.6 (33.3 to 36.9) |

  The continuous membrane comes within 6.2 points of the Hill curve (rms 4.1), against 3.5 (rms 2.1)
  with pulses: the same synaptic depression takes more from its reflex at every rate from 0.2 Hz. At
  1, 2 and 5 Hz it stays inside the 95% intervals of the maximal depression of the article (18.5 to
  40.5% and 12.1 to 47.4%), and the levelling from 1 Hz is still not reproduced (25.5 to 35.6%). The
  pair 4500 ms and 1.7% was fitted on the pulse membrane; fitting it again on this one would be
  another choice of the model. The step was not run.
- **A14 and A15 (`projectfr-force-variability-10-` and `-30-calibrated`): the force varies more than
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
- **A16 to A18 (`recruitment-triceps-constant-5-`, `-10-` and `-20-calibrated`): the median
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
- **A19 (`recruitment-ta-maximal-calibrated`): the TA units fire too fast.** Seeds 1 to 3, 1.5 to
  2.5 s; with the command of 241.052 spikes/s the torque is 26.34 to 26.80 N·m (pulse 26.31 to
  26.80), and all 350 units fire. The median S unit fires at 45.6 to 47.0 Hz (pulse 34.7 to 35.0,
  the same measure), the FR at 29.9 to 31.5 and the FF at 33.4 to 36.0 Hz (pulse 28.3 to 28.9 and
  32.6 to 34.8); at 0.025 ms, 45.5 to 46.3, 29.7 to 31.5 and 31.8 to 34.7 Hz. People fire at
  28.1 ± 5.8 Hz at the MVC (Rubinstein and Kamen, 2005): the S units are about three deviations
  above. With the command of 400 spikes/s of the
  clone the continuous membrane gives 28.7 N·m and S units at 81.5 Hz (seed 1). The torque at −15°
  was not measured again, since the rate already fails.
- **A22 (`recruitment-triceps-trapezoid-calibrated`): the rates at recruitment and on the plateau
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
  `recruitment-triceps-constant-5-continuous-calibrated`, `-10-continuous-calibrated` and
  `-20-continuous-calibrated` (A25 to A27).** Each is its clone with `cdMotoneuronModel`
  "mnModelContinuous" and the command of the table above, and nothing else; the runs above at
  seeds 1 to 5 are theirs.
- **The other clones that depend on the membrane lose rows with it, and get no continuous copy:**
  B12 (Hmax/Mmax), B11 (the persistence of the F wave of the soleus), A14 and A15 (the standard
  deviation of the force), A19 (the rate of the TA) and A22 (the rates at recruitment and on the
  plateau).
- **B13 and B14 lose less.** B14 keeps its latencies and its strength-duration curve, but its maximum
  moves from the first quartile of the people to the third (seed 3 above it) and its recruitment
  keeps the quartiles at 50 µs only. B13 stays inside the intervals of the article at 1, 2 and 5 Hz
  but twice as far from the Hill curve. Both rest on the reflex of B12, which grows above the people;
  whether either is worth a copy with this membrane is for the authors to decide.
- **The same command gives faster units.** The clones with a command need 10 to 40% less of it for
  the same torque (0.60 of it in A19, 0.69 to 0.90 in the others), and their units fire faster. The
  rows that compare a rate or the variability of the force leave the people; the one that compares
  the spectrum of the EMG at a given torque does not. That the rate is the common cause is a
  hypothesis, not tested.

### 2.2 One run is a sample: the spread between seeds

**In a scenario with a random input, the seed moves a result far more than the step does.** The
stretch-reflex scenario, `remoto-24-isb-2013-stretch-reflex` (the four ankle muscles, 400
descending axons firing as Poisson processes onto the triceps surae, and the Ia afferents of the
soleus and the gastrocnemii), was run with ten seeds, 24 to 33 (the seed of the file plus 0 to 9),
for 5 s at the default step of 0.05 ms, with engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1` (software 4.3.0-SNAPSHOT, issue #50):

```
remoto sweep scenarios/remoto-24-isb-2013-stretch-reflex.json --param durationMs --values 5000 \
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
stretch-reflex scenario the seed of one run moves its mean force about thirty times as much as the
step does.

**How many seeds.** The standard error of the mean of *n* seeds is the standard deviation over
√*n*. With the 4.8% above:

| seeds | standard error of the mean |
|---|---|
| 1 | 4.8% |
| 5 | 2.2% |
| 10 | 1.5% |
| 20 | 1.1% |
| 30 | 0.9% |

To tell two conditions apart as independent samples, with a two-sided t test at 5% and a power of
80%, a difference of 5% of the mean needs 16 seeds per condition, and one of 2% needs 92 (computed
with the noncentral t distribution from the same 4.8%; the normal approximation gives one fewer).
These hold for this measure in this scenario; another measure or scenario has its own spread, and
`remoto sweep --seeds N` measures it: `sweep-summary.csv` has, for each value of the parameter and
each measure, *n*, the mean, the standard deviation, the standard error and the 95% interval of the
mean. It treats the values as independent samples, not paired: the draws of a run come from one
sequential generator, so the same seed at two values gives the same draws only when the change of
value leaves the number and the order of the draws alone, which a change of step, or of anything
that changes the spikes of the afferents, does not.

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

## 4. The gamma process of the descending command

`NEURON_TYPE.DISTRIBUTION = 'Gm'` selects gamma intervals for the tract, and the **order** of the
process is a separate parameter. In the old database it was never stored: the `Gm` rows all have
`STD = 0`. ReMoto 4 does store it, in the `legacy.settings.tractStd` map, one entry per tract, which
the assembler applies on top of the table. The `STD` column stays 0 in the files because the writer
only emits the entry when the value differs from zero — **anyone looking for the order has to look
at the map, not at the column.**

**Order 0 leaves the tract silent, with no error at all.** The threshold is
`Draws.gamma(1/order, order)`, which multiplies `order` uniform draws and returns
`−(1/order)·log(product)`. With order 0 the loop does not run, the product stays 1, the logarithm is
0, and the result is `−Infinity · 0 = NaN`; since `yInt >= NaN` is always false, the tract records
the initial spike from `reset()` and never fires again. Measured: a tract of 400 fibres adds up to
exactly 400 spikes over a whole run, the pool stays silent, and the simulation completes and reports
success.

This is fidelity to the original, which does the same arithmetic with the same result, and it is the
state of the database configurations. The public scenarios escape it because the conversions
brought the order explicitly: every gamma tract that is on in them has one (counted on 2026-12-22).
`TractSpikeGeneratorTest` pins it so that it is not discovered by accident again.

**An order that is not a whole number is a gamma process of that order since engine `gam1`.** The
loop of `Draws.gamma` runs as many times as the whole part of the order, and until `gam1` that was
all: an order of 2.5 drew the product of two uniforms with the scale 1/2.5, a threshold of mean 0.8
instead of 1, so the tract fired 1.25 times as fast as declared with the variation of order 2, and
an order between 0 and 1 gave a threshold of exactly 0 and a spike **on every step**. Now the
fractional part adds a gamma draw of that order, drawn after the whole part, so a whole order draws
exactly what it drew before. Nobody would choose the old arithmetic, and the orders of the published
work are whole numbers, so this is a correction and not a modelling decision; the order to give
each force level still is one (below).

**A rate that goes negative gets the interval of a rate of zero since engine `rate1`.** With
`MOD_TYPE = 'rate'`, the rate of the tract is `1000 / MEAN` (the plateau, in Hz) plus the value of
the signal, and the interval is its reciprocal, held between 0.5 and 2000 ms. A plateau with an
oscillation on it is therefore a `MEAN` and a `sine` or `AM` signal, as in `remoto-34`, `-36`, `-41`
and `-42`; a tract has one signal, so the plateau holds from the start of the run. The original took
the reciprocal also when the sum went below zero, a negative interval that the 0.5 ms floor turned
into 2 kHz: one fibre, a plateau of 20 Hz and a sine of 20 Hz with an amplitude of 40 Hz fired 681
times in 1 s, against 25 with an amplitude of 10 Hz. A rate within one step of zero already got
2000 ms, and a negative one now gets the same, so the correction makes no new choice. Whether a rate
of zero should silence the tract, instead of leaving each fibre at 0.5 Hz, is a question for the
authors. No public scenario reaches a negative rate.

**The order is not a constant of the model: it is a function of the force level.** In the group's
literature it runs from 7 at 10% of maximum voluntary contraction down to 2 at 80%, with 5 at 20%
and 4 between 30 and 50%; the MVC itself uses order 1, which is the exponential case, equivalent to
Poisson. The coefficient of variation of the intervals of a gamma process of order *k* is `1/√k`,
and that is why the order **falls** as the force rises. The generator delivers that CV, measured for
orders from 1 to 25.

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
they reach a synapse or the results. On `projectfr-h-reflex-m-wave` with the pulse at 14 mA instead
of 12 (seed 1, 50 ms at 0.05 ms), losing 0, 10, 20, 30 and 40% of the 400 soleus Ia leaves the pulse
firing 224, 184, 144, 104 and 64 of them, and the H reflex (peak to peak of the soleus EMG from 28
to 50 ms) is 3.31, 2.72, 1.11, 0.08 and 0 mV, while the M wave (from 5 to 28 ms) is 5.47 mV in all
five, the same samples. At the 12 mA of the scenario the reflex goes sooner: with 10% of the Ia of
both the soleus and the lateral gastrocnemius lost, the pulse fires 96 soleus Ia instead of 136 and
the H reflex falls from 0.61 to 0.001 mV. The 14 mA, which fire 224, leave room for a gradual fall.

## 6. The muscle spindle

The Mileusnic model is the default, and it is **faithful to its source**: in open loop it reproduces
the validation figure of the original paper.

**What was measured.** With an *imposed* triangular stretch from 0.90 to 1.08 L0 at ±0.18 L0/s, on
an isolated spindle with no afferent feedback, the Ia firing rate (pps; the shortening phase ignores
the first 50 ms, which is the corner of the triangle):

| condition | peak while lengthening | mean while shortening | minimum while shortening |
|---|---|---|---|
| no fusimotor drive | 27.76 | 0.86 | 0.00 |
| dynamic only, 35 pps | 47.25 | 0.54 | 0.00 |
| dynamic only, 70 pps | 71.76 | 0.21 | 0.00 |
| dynamic only, 200 pps | 97.36 | 0.38 | 0.00 |
| static only, 35 pps | 28.44 | 4.09 | 0.00 |
| static only, 70 pps | 30.11 | 12.08 | 7.78 |
| static only, 200 pps | 35.96 | 20.53 | 16.11 |

All three criteria of the paper hold: **without static drive the activity ceases during
shortening** — the mechanism is the viscosity of the bag1 fibre, which leaves its transduction zone
slack; **with static drive the activity is maintained** and does not reach zero; and the **peak
stays around 100 pps**, which is the range in which the paper's validation was done.

**The practical consequence.** When a **closed-loop** scenario produced a spindle output far above
that — hundreds or more than a thousand hertz — the spindle model was not what changed. **The main
cause turned out to be the muscle, not the spindle:** up to engine `nrv1` the Hill muscle was
integrated by explicit Euler, which is unstable above about 43% activation at the 0.05 ms step
(section 7). Above that the muscle oscillated with a period of two steps, its acceleration
alternating by hundreds of m/s², and the spindle takes the acceleration through the `M·L̈` term of
the intrafusal fibre. In `estiramento-tornozelo` the spindle output averaged 577 Hz while the muscle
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

`SpindleShorteningPauseTest` pins the reproduction of the figure, with the table above and the
paper's criterion; `SpindleResponseTest` pins the behaviour inside the scenarios — the pause on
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

### 6.1 The chain fibre is integrated and contributes nothing

The spindle has three intrafusal fibres — bag1, bag2 and chain — and the chain's contribution to
both afferents is **exactly zero**, always. `ChainFiber.calculatePrimaryAfferentActivity` computes
`G_primary_bag2_and_chain * ((tension/K_SR) − (L_SR_N − L_SR_0))`, and the chain's constructor,
`ChainFiber(cdMuscle, step, gamma_dyn, gamma_static)`, **takes no gain argument at all**. The three
gains the spindle accepts go to bag1 and bag2; the chain keeps Java's default field value, 0. So the
product is zero whatever the stretch, the velocity or the fusimotor drive. This is faithful to the
original, which does the same, and the code has always said so — the class Javadoc and
`docs/modernization.md` both record it. What was missing was the measurement of the consequence.

Measured: the chain's tension does move, so the integration cost is paid at every step, and both of
its afferent contributions are identically zero over a 0.90 → 1.10 L0 ramp with the fusimotor drive
on. `ChainFiberSilentTest` pins this.

It matters for two reasons. First, in Mileusnic et al. (2006) the chain **does** contribute: it
enters the Ia occlusion summed with bag2, and the II is the sum of bag2 and chain. Here the Ia is
the occlusion between bag1 and bag2 alone, and the II is bag2 alone — a divergence from the source,
not a rounding difference. Second, it makes the agreement with the paper's validation figure above
**more** remarkable rather than less: the model reproduces the figure with one of its three fibres
mute. Whether the chain was meant to contribute and the gain was left out, or whether it is in the
model only for its tension, is a question for the authors.

Note also that the parameter is named `primaryBag2AndChainGain` and reaches only bag2, which is how
this stayed invisible: the name promises a fibre the value never reaches.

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
| `spindle-passive-stretch` as published | burst at the start over the middle of the ramp | 1.02 | 0.73 |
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

## 7. The muscle and the motor unit

**Force-length** is a bell with its peak exactly at 1.0 at the optimal length, and the curve of the
fast fibres is wider than that of the slow ones.

**Force-velocity** is exactly 1.0 under isometric conditions, falls monotonically during shortening,
and **goes above 1** during lengthening, reaching about 1.58 for the slow fibres and 1.45 for the
fast ones — the eccentric potentiation, which the literature puts between 1.4 and 1.8 times the
isometric value.

**The provenance of the constants is verified by execution.** Nineteen of the twenty force-velocity
and force-length constants are those of the published human parameter table, and the nineteen match
exactly: `Vmax` −7.88 and −9.15; `cv0` 5.88 and −5.70; `cv1` 0 and 9.18; `av0`, `av1`, `av2` equal
to −4.70, 8.41, −5.34 and to −1.53, 0, 0; `bv` 0.35; and ω, β, ρ equal to 1.12, 2.30, 1.62 and to
0.75, 1.55, 2.12. The form of the equations is the published one too, literally. The twentieth, the
`bv` of the fast fibres, is **not tabulated in the source** — the slow-fibre block has four
parameters and the fast one has three, and the source says to obtain that value by scaling or from
the software package that accompanies it. The value in use, 0.69, is inherited from the previous
version of the simulator, and where it came from cannot be settled with what is verified.

**The force-velocity relation is not clamped at zero.** Beyond `MAXIMUM_VELOCITY` it returns
**negative** force, crossing exactly at −7.88 L0/s for the slow fibres and −9.15 for the fast ones,
which are the values of the constants. **This is not a departure from the source, and the reason is
in the source:** the published fit was made on data for *slow to moderate* shortening velocities, it
was not constrained by a realistic `Vmax`, and the authors **fixed `Vmax` by hand** at a plausible
value precisely because the free fit put it somewhere implausible — recording that the change had a
negligible effect within the fitted range. `Vmax` is therefore **an extrapolated crossing and not a
measured value**, and the region beyond it is outside the fit by construction. The negative force
there is the arithmetic of a rational function continued past its root, not a claim of the model.

The velocities the scenarios exercise stay within ±1 L0/s, almost an order of magnitude below the
limit: it is an edge case, not a current defect. `MuscleMechanicsTest` pins the table of constants
and the behaviour; if anyone clamps the force at zero, the assertion fails on purpose, so that the
change gets discussed. There is precedent in the source itself for clamping: it adjusted `Vmax`
precisely because what happens at the extrapolated end should be plausible, and measured that doing
so does not alter the useful range.

**The muscle mass is integrated by semi-implicit Euler (engine `hill1`).** The slope of the
force-velocity relation acts as a damper on the muscle mass, λ = F_max·cos²α/(m·L_opt)·(a·f_L·∂f_V/∂v +
damping), and explicit Euler, which the original used, is unstable once λ·dt passes 2: in the soleus,
at the default step of 0.05 ms, from about 43% activation. The velocity now takes that damping
implicitly, linearised, which is stable at any activation, and the exported force and acceleration
are those of the state. `HillMuscleStabilityTest` pins it at the maximal command.

**The force-velocity relation switches branch at 0.1 L0/s, not at 0.** The two formulas meet at 0,
where both are 1, and differ by 3% at 0.1 (1.094 and 1.127 for the slow fibres). A fibre lengthening
at about 0.1 L0/s therefore jumps between branches, and the muscle alternates by up to ~48 m/s² of
acceleration even with the stable integration. The Fortran ReMoto_AIDP switches at the same point;
whether 0.1 is deliberate is an open question.

**The saturation constant `b` of each unit is calibrated against the twitch-tetanus ratio:**
`tanh(b/2) = 1/twTet`. The criterion comes from the published parameterisation — `b` is chosen so
that an isolated twitch is worth exactly `gpeak` — and it holds for the published pairs with a
maximum error of 0.183%. Without that calibration the force table lies: `twTet` stops being the
tetanus-to-twitch ratio and becomes just a scale factor.

**The units do not tire unless a scenario asks.** The fatigue of the motor units, an option since
engine `fat1`, and how it compares with the units of the cat of Burke et al. (1973), are in section 24.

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
(`remoto-18-neuroscience-meeting-2012`: 900 motoneurons of the soleus and 400 Ia afferents that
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

## 10. The modulation of the persistent currents

**One factor per pool scales the persistent currents together, and ΔF grows with it.** The factor
(`persistentModulation`, the *Modulation of the persistent currents* part of the *Motoneurons*
screen, issue #108) multiplies the gain of the calcium current of the dendrite, which is already
multiplied by `gammaCa`, and, in the continuous kinetics, the maximal conductance of the persistent
sodium of the soma. It stands for the serotonin and the noradrenaline of the brainstem, which act on
both currents (Heckman et al., 2009, doi:10.1016/j.clinph.2009.08.009). At 1 every product is the
same double as without the factor, and `PublicScenariosTest` held the 47 public scenarios of the time
bit for bit; with the pulse membrane the factor scales only the calcium, so with `gammaCa` at 0, as
in the scenarios of the original database, it does nothing.

**On isolated motoneurons.** Units 1 and 600 of the soleus of `bistability-spasticity` (the smallest
S and an S two thirds of the way up the pool), built by the factory of the engine with the seed of
the scenario, `gammaCa` 0.3 and step 0.05 ms, under the same triangular ramp of current in the soma,
0 to 30 nA and back in 10 s. ΔF is the paired-unit estimate of Gorassini et al. (2002,
doi:10.1152/jn.00024.2001): the rate of the control unit, unit 1, when unit 600 is recruited minus
its rate when unit 600 is derecruited, each rate the mean over the 500 ms around the instant. Engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`;
`PersistentModulationTest` checks the direction, not the values:

| factor | ΔF (spikes/s) | current at recruitment (nA) | current at derecruitment (nA) |
|---|---|---|---|
| 0 | −0.21 | 8.98 | 9.16 |
| 0.25 | 0.40 | 7.21 | 7.26 |
| 0.5 | 0.44 | 5.59 | 5.65 |
| 0.75 | 6.89 | 4.57 | 3.58 |
| 1 | 12.74 | 3.95 | 1.80 |

- **Up to 0.5 there is no hysteresis**: the unit leaves at the current that brought it in, and ΔF is
  within half a spike per second of zero. The persistent currents still lower the current that
  recruits it, from 8.98 to 5.59 nA: they add to the input before they hold the unit on.
- **From 0.75 on, the unit leaves at a lower current than the one that recruited it**, and ΔF grows,
  to 12.7 spikes/s at 1. Above 1 there is no derecruitment to measure on this ramp: in an earlier
  pass over units 100, 300 and 500 with peaks of 10 and 20 nA, at 1.5 and at 2 the test units fired
  into the last 20 ms of the ramp, with less than 0.1 nA left.
- The control unit is recruited 0.61 s before the test unit at 0 and 0.27 s before at 1, and it has
  the same factor. The analyses in people ask for a longer gap, so that the current of the control
  unit is already fully on when the test unit comes in; here part of what ΔF measures may be the
  current of unit 1 still growing. Since both units get the same current, the rate of unit 1 stands
  for the input as the method assumes.

**On the scenario.** `bistability-spasticity` as stored (seed 17, 8 s at 0.05 ms, `gammaCa` 0.3, the
cyclic ramp of the descending command and its withdrawal at 4 s), with `"persistentModulation":
{"SOL": f}` added and nothing else, run by `remoto run` with the jar built from this change (the
same engine version), Java 25.0.2, 5 threads. Counted on the spikes of the soma of the 900
motoneurons of the soleus (`disparos-soma-SOL`); the rate is the mean of the units with two spikes
or more in the window, and the force is the mean of `forca-SOL` over the last second:

| factor | firing at the first peak, 0.9 to 1.1 s | at the trough, 1.9 to 2.1 s | in the last second, 7 to 8 s | force, 7 to 8 s | last spike |
|---|---|---|---|---|---|
| 0.5 | 585, at 25.7 spikes/s | 0 | 0 | 0 N | 3.69 s |
| 0.75 | 763, at 30.7 spikes/s | 1 | 0 | 0 N | 3.90 s |
| 1 (as stored) | 811, at 38.0 spikes/s | 373, at 16.6 spikes/s | 307, at 15.4 spikes/s | 346.5 N | 8 s |
| 1.5 | 825, at 52.0 spikes/s | 806, at 32.6 spikes/s | 804, at 31.6 spikes/s | 2842 N | 8 s |

- **The self-sustained discharge appears between 0.75 and 1**, at this `gammaCa`. At 0.75 the pool
  recruits 763 units at the peak, keeps one at the trough and none after the second cycle; at 1 it
  keeps 307 firing after the command is withdrawn, which is what the description of the scenario
  reports; at 1.5 it keeps almost all of them, at twice the rate, and the force of the soleus stays
  near 2.8 kN with the command withdrawn.
- **The isolated units already have hysteresis at 0.75** (ΔF 6.9 spikes/s above), and the pool still
  derecruits: hysteresis on a slow ramp is not yet firing at zero input. In the pool the input is
  not a current in the soma but the 100 Poisson axons of the command, through synapses.
- **ΔF measured in the pool is not a good reading here.** On the first cycle, with unit 1 as the
  control and every unit recruited at least 250 ms after it and derecruited at least 250 ms before
  it and before 1.95 s as a test unit, the median ΔF is −0.41 spikes/s at 0.5 (149 pairs), −0.20 at
  0.75 (212), 1.66 at 1 (193) and 0.93 at 1.5 (11). The ramp rises and falls in 1 s each, where the
  studies in people use ramps of several seconds, and the Poisson command makes the rate of the
  control unit noisy. At 1.5 only 11 units derecruit before the trough; that these are the ones with
  the least persistent current, and that this is why the median falls, is a hypothesis not tested.

## 11. The common input to the motor units: coherence between cumulative spike trains

**With as many units per group as an experiment decomposes, the coherence of ReMoto from 1 to 5 Hz
is near chance, and that of people is not.** The cumulative spike train of a group of units is the
count of their spikes in bins of 1 ms, and the coherence between those of two groups of one muscle
measures the input the groups share (`cumulative_coherence` of pyremoto, issue #95). The people are
the trains that Hug et al. (2021) published for their coherence within each muscle
(`datasets/hug2021jap.md`): the standing heel raise, 2 to 16 units per group. ReMoto is one run of
`projectfr-force-variability`, seed 1, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, from 6 to 16 s, with
the spikes at the muscle (`disparos-<M>`) and, for each subject, the same number of units per group
as that subject. Both sides: two groups of half of the active units, 100 draws, windows of 1 s with a
Hann taper and no overlap; the people at the assumed 2048 Hz, in their first 10 s (the same 10
windows as the run) and over the whole plateau.

| muscle | subjects | units per group, median (range) | people, 10 s: median (range) | people, whole plateau | ReMoto, 10 s: median (range) |
|---|---:|---|---|---|---|
| SOL | 10 | 3 (2–6) | 0.23 (0.09–0.42) | 0.22 | 0.13 (0.12–0.15) |
| GM | 17 | 7 (2–16) | 0.61 (0.18–0.80) | 0.64 | 0.15 (0.12–0.22) |
| GL | 11 | 4 (2–5) | 0.56 (0.29–0.74) | 0.58 | 0.13 (0.13–0.13) |

The mean coherence from 1 to 5 Hz. With 10 windows, independent groups give about 0.10, and one
estimate passes 0.28 by chance 5% of the time. In the beta band (15 to 30 Hz) and from 100 to
250 Hz, both stay near chance in 10 s (medians of 0.09 to 0.15 for the people, 0.10 to 0.11 for
ReMoto); over the whole plateau, with 20 to 85 windows, the medians of the people are 0.03 to 0.08
in beta and 0.02 from 100 to 250 Hz.

**The run and the people are not in the same condition.** The task differs (the heel raise against
an isometric plantarflexion driven by one tract of 400 gamma axons at 140 spikes/s, 46.8% of the
MVC of issue #25), and so does the rate: about 20 spikes/s in the run, about 10 in the
gastrocnemii and 8 in the soleus of the people, at the assumed rate of sampling. The levels of force
of that study (10, 30 and 50% MVC) are only in its raw files, 20 GB, not downloaded at first; the
comparison by level is at the end of this section. The comparison between muscles is below.

**With all the units, ReMoto is coherent at every frequency.** Two halves of 328 units of the soleus
in the same run give 0.88 from 1 to 5 Hz, but also more than 0.5 at 72% of the frequencies from 25
to 200 Hz, with a dip at 20 Hz, the rate of the units, down to 0.14 at 400 Hz. The measure is not
the cause: with one half shifted 3.3 s in time, the mean from 1 to 499 Hz is 0.10, the chance of 10
windows. And the coherence between the soleus and the medial gastrocnemius, 249 units from each,
is 0.85 from 1 to 5 Hz, almost that within the soleus, since one tract drives the three pools; the
abstract of Hug et al. (2021) concludes the opposite for the human triceps surae.

A hypothesis not tested: the only input the motoneurons of the run share is the spikes of the axons
of the tract that reach several of them, each axon an independent renewal process at a constant
rate. That input is weak for each unit and broad in frequency, so a few units barely show it and
hundreds show it everywhere; the drive of people has a strong common part below 5 Hz that the
command does not have. The test is item 3 of issue #95: give the tract a slow common modulation
(its rate series, or the trains of `tractSpikeTrains`) and see whether the coherence of a few units
reaches the measured values, and what it does to the variability of the force.

**The test (14/12): a slow common modulation of the command brings the coherence of a few units to
the values of people, but the torque then fluctuates two to six times as much as in the
experiment.** The same scenario, seed and 16 s, with the rate of `CM_ext` made `140·(1 + d·s(t))`
spikes/s: `s` is Gaussian noise low-pass filtered at 5 Hz (4th-order Butterworth, forward and
backward), with unit SD, drawn once with seed 95 and given as the rate series of the tract, one point
every 10 ms; `d` is the SD of the rate as a fraction of its mean. Nothing else changes. Measured from
6 to 16 s as above, the torque low-pass filtered at 25 Hz with its trend removed, in % of the MVC of
issue #25 (180.40 N·m); the coherence from 1 to 5 Hz with the median number of units per group of
the people (3 in SOL, 7 in GM, 4 in GL).

| d | mean torque (% MVC) | torque SD (% MVC) | SOL, 3 per group | GM, 7 | GL, 4 | between muscles, 4 from each | ISI CV (median) |
|---|---|---|---|---|---|---|---|
| 0 | 46.8 | 0.33 | 0.13 | 0.15 | 0.13 | 0.12–0.13 | 0.04 |
| 1% | 47.0 | 0.57 | 0.18 | 0.28 | 0.21 | 0.21–0.22 | 0.04–0.05 |
| 2% | 47.2 | 1.04 | 0.34 | 0.51 | 0.39 | 0.38–0.40 | 0.05 |
| 5% | 48.2 | 2.65 | 0.66 | 0.79 | 0.67 | 0.68–0.69 | 0.07 |
| 10% | 50.7 | 5.31 | 0.78 | 0.89 | 0.82 | 0.81–0.82 | 0.15 |
| people | | 0.46 (SD 0.18) | 0.23 | 0.61 | 0.56 | | 0.14–0.21 |

The people: the torque of Watanabe et al. (2013, Table 3) at the level whose mean torque is closest,
46.6% of the MVC (mean and SD across 11 subjects); the coherence and the ISI CV of Hug et al. (2021)
in the first 10 s of the heel raise (medians across subjects; the ISI CV is the median of the units
of each subject, then the median by muscle). The ISI CV of the model is the median of the units of
each muscle, 0.04 in all three without modulation.

- The coherence of a few units rises with `d` and crosses the human median between 1 and 2% in the
  soleus and between 2 and 5% in the gastrocnemii; the spectrum of the medial gastrocnemius gains a
  peak below 5 Hz like the human one. With all the units it goes from 0.51–0.88 without modulation
  to 0.87–0.98 at 2% and 0.96–0.99 at 5%.
- The torque SD rises faster: at 1% it is inside the experimental range, where the coherence of the
  gastrocnemii is less than half the human one; at 2 and 5%, where the coherence reaches the human
  values, it is 2.3 and 5.8 times the experimental mean. No depth matches both.
- Between muscles the coherence rises as much as within them, since the modulation reaches the three
  through the one tract.

So the test supports the hypothesis above in direction: the command lacks a slow common input, and
giving it one makes a few units as coherent as in people. It does not match both measurements with
one parameter, and the two references come from different tasks and subjects, each against one run,
with one seed and one realisation of `s`. Not tested as causes of the excess of torque: the
regularity of the units (ISI CV 0.04 against 0.14–0.21) and their rate (20 spikes/s against 8–10),
which change how much of the force noise is independent; a common input that reaches every axon and
every muscle alike, with no slow input of their own; the band and the shape of `s`. The form of the
common drive is a modelling decision. Each scenario of the test is the published one with
`CD_SIGNAL` set to `series` for `DT/CM_ext` and the points of `140·(1 + d·s(t))` in `tractSeries`;
the raw files of Hug et al., with the levels of force, were not yet downloaded (see the end of this
section).

**Between muscles, people are near chance where ReMoto equals its coherence within each muscle.**
Hug et al. (2021) published, for the coherence between muscles, the discharges of two muscles of a
subject over the same interval (`Inter_COH_*`, `datasets/hug2021jap.md`): the medial gastrocnemius
with the soleus in 11 subjects, with the lateral gastrocnemius in 13, the lateral gastrocnemius with
the soleus in 11. In each case every group had the same number of units, half those of the smaller
muscle, between the two muscles and within each, so that the two compare at one size; the first
10 s, 100 draws, 1 to 5 Hz, as above.

| pair | cases | units per group, median | people, between | people, within (each muscle) | ReMoto 0%, between / within | ReMoto 2% | ReMoto 5% |
|---|---:|---|---|---|---|---|---|
| GM–SOL | 11 | 2 | 0.15 (0.08–0.18) | 0.38 / 0.28 | 0.12 / 0.12 | 0.27 / 0.27–0.29 | 0.58 / 0.57–0.59 |
| GM–GL | 13 | 4 | 0.14 (0.07–0.46) | 0.45 / 0.53 | 0.12 / 0.13 | 0.39 / 0.39–0.41 | 0.68 / 0.67–0.69 |
| GL–SOL | 9 | 2 | 0.13 (0.07–0.22) | 0.42 / 0.23 | 0.11 / 0.12–0.13 | 0.27 / 0.27 | 0.57 / 0.56–0.59 |

The people: medians (range) across the cases; two subjects of GL–SOL have one unit of the lateral
gastrocnemius and are left out. ReMoto: the runs above, at the median number of units of the
people for the pair. In people the coherence between two muscles is below the coherence within both
of them in 32 of 33 cases. With all the units of the smaller muscle on each side (medians of 5, 8
and 3), the medians of the people are 0.13 to 0.15 in the first 10 s and 0.06 to 0.13 over the whole
recording (15 to 73 windows). In ReMoto the coherence between two muscles equals that within each
muscle at every depth, 0 to 10%, as one tract drives the three pools.

So the slow input of the people is largely specific to each muscle, which agrees with the title of
Hug et al. (2021), and a modulation common to the whole tract cannot reproduce it at any depth.

**One tract per muscle, each with a slow input of its own: chance between muscles, as in people,
and a fifth to a quarter less fluctuation of the torque.** In a copy of the scenario, `DT:CM_ext`
keeps only the soleus, and the two extensor tracts the scenario leaves inactive become copies of it
that reach one gastrocnemius each: in `NEURON_TYPE`, `RBE_ext` and `RBI_ext` take the values of
`CM_ext` (`Gm`, 400 axons, active) and `tractStd` 4; in `DESCENDING_COMMANDS`, its command (rate,
140 spikes/s, 0 to 16 s); in `CONDUCTANCE_TYPE`, the rows `TR <tract>-MN S/FR/FF` take the GMAX,
E, connectivity, delay and compartment of `TR CM_ext-MN` for the one muscle of the tract (soleus
for `CM_ext`, MG for `RBE_ext`, LG for `RBI_ext`) and are switched off for the other two, and every
`TR <tract>-IN` row of the three tracts is off. Each motoneuron receives the same input as before,
and no axon reaches two muscles; the names are only labels. Each tract was then given the rate
series of the sense test, `140·(1 + d·s_m(t))`, with `s_m` drawn as above with seed 95 (soleus),
96 (MG) and 97 (LG); over 6 to 16 s their correlations are −0.04 to 0.08. A control gave the three
tracts the same `s` (seed 95). Seed 1, 16 s, the engine above, the same measures (people's group
sizes; between muscles, the matched size):

| command | depth | torque mean / SD (% MVC) | within SOL / GM / GL | between GM–SOL / GM–GL / GL–SOL (mean within the two) |
|---|---|---|---|---|
| one tract | 0 | 46.8 / 0.33 | 0.13 / 0.15 / 0.13 | 0.12 (0.12) / 0.12 (0.13) / 0.11 (0.12) |
| one tract, common signal | 2% | 47.2 / 1.04 | 0.34 / 0.51 / 0.39 | 0.27 (0.28) / 0.39 (0.40) / 0.27 (0.27) |
| one tract, common signal | 5% | 48.2 / 2.65 | 0.66 / 0.79 / 0.67 | 0.58 (0.58) / 0.68 (0.68) / 0.57 (0.57) |
| one per muscle | 0 | 47.6 / 0.34 | 0.11 / 0.12 / 0.11 | 0.10 (0.11) / 0.10 (0.11) / 0.09 (0.11) |
| one per muscle, own signal | 2% | 47.8 / 0.83 | 0.35 / 0.51 / 0.37 | 0.13 (0.30) / 0.09 (0.39) / 0.12 (0.28) |
| one per muscle, own signal | 5% | 48.7 / 1.92 | 0.65 / 0.76 / 0.72 | 0.13 (0.57) / 0.06 (0.69) / 0.12 (0.60) |
| one per muscle, same signal | 5% | 48.8 / 2.61 | 0.64 / 0.77 / 0.70 | 0.51 (0.57) / 0.67 (0.70) / 0.54 (0.59) |

- The split alone removes the broadband coherence between muscles: with all the units of the
  smaller muscle it was 0.72 to 0.85 with one tract and is 0.07 to 0.12, so it came from the axons
  the three pools shared. The torque does not change. The coherence within each muscle with all its
  units is a little lower (0.82, 0.56 and 0.46 against 0.88, 0.68 and 0.51); a hypothesis, not
  tested: another realization of the random connections and trains, with one seed.
- With a signal of its own, the coherence within each muscle is as with the common signal at the
  same depth, and that between muscles stays near chance (0.06 to 0.13), below that within both
  muscles in all six cases: the pattern of the people.
- The torque fluctuates less, by a fifth at 2% and a quarter at 5%, but still 1.8 and 4.2 times the
  0.46% of the experiment. If the three muscles added to the torque in proportion to their maximum
  forces in the scenario (3586, 1306 and 606 N) and their fluctuations added as independent ones,
  the SD would fall to 0.70 of that with the common signal; the measured ratios are 0.80 and 0.72.
  This is an order-of-magnitude reckoning, not a measure of the moment arms.
- With the same signal in the three tracts the result is that of one tract (SD 2.61% against
  2.65%; between equal to within), so the smaller fluctuation comes from the independence of the
  signals, not from the split.

No depth matches the coherence and the torque together in this form either: at 2% the torque
fluctuates 1.8 times as in the experiment, the coherence of the soleus is above the people's median
and that of the gastrocnemii below. The regularity of the units (ISI CV 0.05 at 2%, against 0.14 to
0.21) and their rate (20 against 8 to 10 spikes/s) remain hypotheses, not tested. The numbers above
are seed 1; a fraction shared by the three muscles was not tested.

**Four seeds of the five main conditions: the spread does not change the conclusions.** One tract at
0, 2 and 5% and one tract per muscle with a signal of its own at 2 and 5% were run again with seeds
2, 3 and 4. With seed k the slow signals were drawn with the seeds above plus 10(k−1) (95 + 10(k−1)
for the common signal and the soleus, 96 + 10(k−1) for the MG, 97 + 10(k−1) for the LG), so each
seed is another subject and trial (Section 12) and another realization of the signals; over 6 to
16 s the correlations between the three independent signals are −0.17 to 0.20 across the four
seeds. Same engine, duration and measures; mean across the four seeds, with the range of the torque
SD:

| command | depth | torque SD (% MVC) | within SOL / GM / GL | between GM–SOL / GM–GL / GL–SOL (mean within the two) |
|---|---|---|---|---|
| one tract | 0 | 0.35 (0.27–0.47) | 0.12 / 0.15 / 0.13 | 0.11 (0.11) / 0.12 (0.13) / 0.11 (0.11) |
| one tract, common signal | 2% | 0.99 (0.92–1.04) | 0.34 / 0.52 / 0.38 | 0.28 (0.29) / 0.40 (0.40) / 0.27 (0.28) |
| one tract, common signal | 5% | 2.44 (2.32–2.65) | 0.67 / 0.80 / 0.70 | 0.60 (0.60) / 0.71 (0.70) / 0.59 (0.60) |
| one per muscle, own signal | 2% | 0.76 (0.61–0.83) | 0.36 / 0.54 / 0.41 | 0.10 (0.31) / 0.10 (0.43) / 0.10 (0.29) |
| one per muscle, own signal | 5% | 1.79 (1.57–1.97) | 0.67 / 0.79 / 0.71 | 0.10 (0.60) / 0.09 (0.71) / 0.09 (0.61) |

- Across the seeds, the SD of each coherence at the people's group sizes is at most 0.06, and that
  of the torque SD at most 0.18% of the MVC; the mean torque of the 20 runs is 45.9 to 49.0% of the
  MVC.
- As published, the coherence at the people's sizes is 0.11 to 0.17 in every run, near chance. At
  2% the soleus is above the people's median and the gastrocnemii below it, and at 5% all three are
  above, in every seed and in both forms.
- With a signal of its own, the coherence between muscles is 0.06 to 0.13 in every run and below
  both within values in all 24 cases of a pair, a depth and a seed. With one tract it is below both
  in 13 of 36 cases (people: 32 of 33).
- The torque with a signal of its own is lower than with the common one in every seed, with no
  overlap between the two forms: the ratio of the means is 0.77 at 2% and 0.73 at 5% (the reckoning
  above gives 0.70). Its mean is 1.7 and 3.9 times the 0.46% of the experiment; at 2% the seed with
  the lowest torque, 0.61%, falls within the spread of the subjects (SD 0.18).
- With all the units, the coherence within each muscle as published is 0.81 to 0.88, 0.61 to 0.71
  and 0.42 to 0.57 across the seeds, with 327 to 332, 119 to 124 and 52 or 53 units per group. The
  split without modulation (one run) gave 0.82, 0.56 and 0.46: inside that range for the soleus and
  the lateral gastrocnemius, below it for the medial one.
- The units stay regular and fast in every run: median ISI CV 0.04 without modulation, 0.05 at 2%
  and 0.07 at 5%, at 19 to 20 spikes/s.

The conditions at 1 and 10%, the split without modulation and the control with the same signal are
one run each (seed 1).

**By level of isometric force: in the same people and task, the force of ReMoto without a slow input
fluctuates as the people's at 10 and 30% MVC, and the coherence of a few units stays at chance where
the people's does not.** The raw files of Hug et al. (2021) (`datasets/hug2021jap.md`) hold the
discharges of the soleus and the two gastrocnemii in isometric plantar flexions at 10, 30 and 50% MVC,
three contractions per file, 17 subjects, with the force of the three muscles in one signal, not
calibrated. `fsamp` is 2048 Hz in every file, the rate assumed above. The people, per contraction:
the 10 s centred on the plateau (the force low-passed at 1 Hz above rest plus half its height for
10 s or more, rest being the median of the force and the height its 99th percentile minus rest); the
units that discharge in each of those ten seconds, half in each group; the force low-passed at 25 Hz
and detrended (`steady`), its SD in % MVC taking the mean of the window above rest as the level of
the file; each subject the mean of its contractions, then the median over subjects. ReMoto:
`projectfr-force-variability` without modulation and with the gamma command of Watanabe et al.
(2013) for the level (`COMMANDS_2013` of `python/examples/force_variability.py`: 95 spikes/s of
order 7 at 10%, 125 and 155 spikes/s of order 4 at 30 and 50%), seeds 1 to 4, from 6 to 16 s, with
the median number of units per group of the people and with all the units; the mean of the four
seeds. The coherence as above, from 1 to 5 Hz.

| level | torque of ReMoto (% MVC) | force SD, people [Q1, Q3] / torque SD, ReMoto (range) | SOL: people (units per group) / ReMoto at that size / ReMoto, all units | GM | GL | rate (spikes/s): people SOL / GM / GL; ReMoto | ISI CV: people; ReMoto |
|---|---|---|---|---|---|---|---|
| 10% | 13.6 | 0.15 [0.14, 0.17] / 0.16 (0.14–0.19) | 0.38 (3) / 0.11 / 0.72 | 0.65 (8) / 0.15 / 0.53 | 0.46 (1), one subject / 0.10 / 0.32 | 7.0 / 8.4 / 7.7; 14.3 | 0.10–0.18; 0.06 |
| 30% | 35.3 | 0.37 [0.30, 0.42] / 0.31 (0.25–0.43) | 0.31 (2) / 0.11 / 0.85 | 0.60 (7) / 0.16 / 0.68 | 0.29 (2) / 0.11 / 0.47 | 7.8 / 10.4 / 10.4; 18.2 | 0.11–0.16; 0.05 |
| 50% | 59.3 | 0.62 [0.48, 0.69] / 0.37 (0.30–0.42) | 0.33 (2) / 0.11 / 0.86 | 0.55 (4) / 0.13 / 0.69 | 0.36 (1) / 0.10 / 0.46 | 8.0 / 13.0 / 11.6; 21.3 | 0.12–0.18; 0.04 |

The SDs in % MVC. The people with a coherence: 12, 13 and 10 subjects in the soleus, 16, 17 and 16
in the medial gastrocnemius, 1, 11 and 8 in the lateral one; with a force SD, 17, 17 and 16. The
quartiles are those of NumPy (linear interpolation), as those of the coherence; until issue #142 the
force SD had those of the rule (n + 1)p, [0.13, 0.17], [0.30, 0.43] and [0.48, 0.70], computed outside
the script of the measures. The medians, and what the comparison finds, do not change. The people of
this section are measured from the public files by `python/examples/triceps_coherence.py people`,
with the reader of `pyremoto.datasets`.

- **The fluctuation of the force.** At 10 and 30% the torque SD of ReMoto, with no slow input, is
  inside the spread of the people in the same task; at 50% it is 0.37 against 0.62, below three
  quarters of the subjects, though the run is at 59% MVC. The command of 2013 gives more torque than
  the level at all three (13.6, 35.3 and 59.3% MVC). The SD of the people rests on their plateau
  being at the level named, since their force is not calibrated.
- **The coherence of a few units.** In the people it is 0.29 to 0.65 at every level, well above the
  0.10 of independent groups; in ReMoto, at the same group sizes, 0.10 to 0.16 at every level, and
  each seed is within 0.04 of the mean. With all its units ReMoto is coherent (0.32 to 0.86), as at
  40%.
- **Between muscles**, with half the units of the smaller muscle in each group (medians of 1 to 3),
  the people are at 0.14 to 0.21 (0.12 in the two pairs of one subject at
  10%), and below the coherence within both muscles in 27 of 29
  contractions at 10%, 64 of 79 at 30% and 58 of 68 at 50%. At those sizes ReMoto is at chance both
  between and within (0.10 to 0.12).
- **The units of ReMoto fire faster and more regularly** at every level: 14, 18 and 21 spikes/s with
  a median ISI CV of 0.06 to 0.04, against 7 to 13 spikes/s and 0.10 to 0.18.

So the paradox of the test above holds within one set of people and one task: at 10 and 30% the
force of ReMoto already fluctuates as much as the people's without a slow input, and the people's
coherence at small group sizes is 2.6 to 4.5 times that of ReMoto, while at 40% the depths of a
common slow input that reached the people's coherence, 2 and 5%, made the torque SD 2.2 and 5.3
times the 0.46% MVC of Watanabe et al. (2013) (means of four seeds).

**With a slow input of each muscle's own at these levels, the depth at which the coherence of a few
units comes near the people's makes the force fluctuate more than theirs at every level.** The
scenarios of the table above, each split into one tract per muscle as in the test of the 40%
scenario (`RBE_ext` and `RBI_ext` copies of `CM_ext`, with the rate and the order of the level, one
muscle each), and each tract given the rate series `rate·(1 + d·s_m(t))` of that test, `s_m` drawn
with seed 95 (soleus), 96 (MG) and 97 (LG) plus 10·(k − 1) for seed k; d of 2 and 5%; seeds 1 to 4,
from 6 to 16 s; the same measures, the mean of the four seeds (range over the seeds in parentheses).
The people as in the table above.

| level | force SD, people [Q1, Q3] | torque SD, ReMoto: no slow input / own input, 2% / 5% | SOL: people / ReMoto, 2% / 5% | GM | GL | between muscles: people / ReMoto, 2% / 5% |
|---|---|---|---|---|---|---|
| 10% | 0.15 [0.14, 0.17] | 0.16 / 0.39 (0.32–0.50) / 0.92 (0.71–1.07) | 0.38 / 0.29 / 0.61 | 0.65 / 0.54 / 0.79 | 0.46, one subject / 0.19 / 0.44 | 0.12–0.21 / 0.10 / 0.09–0.11 |
| 30% | 0.37 [0.30, 0.42] | 0.31 / 0.62 (0.59–0.66) / 1.49 (1.35–1.66) | 0.31 / 0.26 / 0.58 | 0.60 / 0.49 / 0.80 | 0.29 / 0.29 / 0.56 | 0.15–0.20 / 0.09–0.10 / 0.09 |
| 50% | 0.62 [0.48, 0.69] | 0.37 / 0.86 (0.80–1.03) / 1.90 (1.72–2.16) | 0.33 / 0.32 / 0.65 | 0.55 / 0.45 / 0.76 | 0.36 / 0.24 / 0.56 | 0.14–0.21 / 0.09–0.10 / 0.09 |

The SDs in % MVC; the coherence from 1 to 5 Hz at the people's group sizes; between muscles, the
range over the three pairs (at 10%, two of them of one subject, 0.12).

- **The force.** At 2% the torque SD is 2.6, 1.7 and 1.4 times the people's median at 10, 30 and
  50%, above their third quartile in every seed at every level, and above every subject at 10%
  (the largest, 0.20; at 30 and 50%, 1.00 and 1.53). The runs are above the level named (14.2,
  35.6 and 59.9% MVC): as a fraction of the mean torque, against the people's SD over the level
  named, the ratios at 2% are 1.8, 1.4 and 1.2. At 5%, 3.1 to 6.1 times the people's median, above every
  subject.
- **The coherence of a few units.** At 2% it is below the people's median in every muscle and level;
  it is inside their interquartile range in 5 of the 8 muscles and levels with more than one
  subject, and up to 0.02 below its first quartile in the other three. At 5% it is above their third
  quartile in all 8. Each seed is within 0.07 of the mean.
- **Between muscles** the inputs of each muscle's own leave ReMoto at chance (0.09 to 0.11), below
  the coherence within both muscles in every seed and pair (36 of 36 at each depth). The people are
  at 0.14 to 0.21 in the pairs of more than one subject, above the 0.10 of independent trains.
- **The units** keep their rates (about 14, 18 and 21 spikes/s at both depths); the median ISI CV is
  0.04 to 0.07 at 2% and 0.06 to 0.13 at 5%, against 0.10 to 0.18 in people.

So at 10, 30 and 50% MVC, in one set of people and one task, a slow input of each muscle's own does
not give ReMoto the people's coherence of a few units and their fluctuation of the force together.
Both rise with the depth (0, 2 and 5%), and at 2%, with the coherence still below the people's
medians, the torque SD is already above the people's third quartile at every level. The excess is
largest at 10% and smallest at 50%, where the force without a slow input was below the people's.
Not tested: depths between 0 and 2%, an input shared in part between the muscles, and whether slower
and less regular units, as in people, let a slow input raise the coherence of a few units without
raising the fluctuation of the force.

### 11.1 The noise of the motoneurons and of the Renshaw cells: one generator per neuron (issue #168)

**Until engine `nsw1`, the synaptic noise joined motoneurons of different muscles, and Renshaw cells
of the two sides.** The engine makes one noise generator of each type that is on for each
motoneuron (`excitatory_MN`, `inhibitory_MN`) and for each Renshaw cell (its spontaneous firing,
`excitatory_RC`, `inhibitory_RC`), but it wired the motoneuron at place m of a pool to the
generator at place m among the generators of every pool, and a Renshaw cell to every generator
with its index. In the triceps surae the list begins with the 900 generators of the soleus: the
600 motoneurons of the MG and the 260 of the LG each took one of them, which still reached its own
unit of the soleus, and the 860 generators made for them reached no one. A Renshaw cell of the
extensors had its own spontaneous firing and that of the cell with its index among the flexors,
and the other way round. With both noises of the motoneurons on, each motoneuron took one generator
only, made for another. In the Fortran of the model each pool has its own noise units and unit i
reaches unit i of its own pool (`SynapsesFactory.f90` of projectFR and of ReMoto_AIDP), and the
noise goes only to interneurons. The engine now gives each generator to the neuron of its own
nucleus with its index; no draw moves, and with one nucleus and one noise nothing changes
(`NoiseWiringTest`). Of the public scenarios, `remoto-34`, `-36` and `-39` have the excitatory noise
on the three nuclei of the triceps surae, and `modelo-completo` the Renshaw cells of both sides;
`remoto-41` and `-42` have the noise on the soleus alone. No other public scenario has a noise on
more than one nucleus, so the coherence of this section, measured in `projectfr-force-variability`
and its calibrated clones, and the rows of the validity matrix do not change.

Seeds 1 to 3, step 0.05 ms, the engine before (that of `187ff33e`) and `nsw1`, on Windows with 12
processors. For each pair of muscles, the spikes of the pairs of units that shared a generator
before (the unit at place m of one pool and that at place m of the other) within ±1 ms of each
other, over those expected by chance, against pairs of neighbours (place m and m + 1); only the
pairs where both units fire:

| scenario, window | muscles | active pairs | shared, before | shared, `nsw1` | neighbours, before | neighbours, `nsw1` |
|---|---|---:|---:|---:|---:|---:|
| `remoto-39-isometrictaskam`, 1 to 8 s | SOL–MG | 109–113 | 3.6–3.9 | 1.1–1.4 | 1.1–1.4 | 1.2–1.3 |
| | SOL–LG | 17–23 | 4.0–4.5 | 0.8–1.7 | 0.8–2.2 | 0.9–1.7 |
| | MG–LG | 67–73 | 5.5–6.3 | 1.1–1.4 | 1.1–1.5 | 1.2–1.3 |
| `remoto-34-identification-sol-mg`, 2 to 15 s | SOL–MG | 142–150 | 3.1 | 1.8–1.9 | 1.8 | 1.8 |
| | SOL–LG | 160–162 | 1.4–1.5 | 1.3 | 1.3 | 1.3–1.4 |
| | MG–LG | 127–129 | 1.0–1.1 | 0.9 | 0.8–0.9 | 0.9 |

- **The soleus is the same** in every seed of both scenarios, to the last spike: its wiring did
  not change, and nothing of the MG and of the LG reaches it there.
- **The shared generator synchronised the pairs** 3.6 to 6.3 times above chance in `remoto-39`,
  and now they are where the neighbours are. In `remoto-34` the excess was smaller: 3.1 between SOL
  and MG, and 1.0 to 1.1 between MG and LG against 0.8 to 0.9 for neighbours. A hypothesis, not
  tested: there the descending command drives the units harder (the soleus at 18.6 spikes/s and the
  LG at 21.5 to 21.7, against 9.7 to 9.9 and 7.3 to 7.8 in `remoto-39`), so one generator weighs
  less in when they fire.
- **The coherence between the cumulative spike trains of two muscles** (all the active units of
  the smaller, 50 draws, windows of 1 s) moves by −0.15 to +0.09 in a seed in the bands from 1 to
  200 Hz in `remoto-39`, where one estimate of its 7 windows exceeds 0.39 by chance with
  probability 0.05, and by −0.08 to +0.07 in `remoto-34` (13 windows, 0.22), where it stays at
  0.995 to 0.999 at 20 Hz. A hypothesis, not tested: a generator joined one pair of units, while
  the command joins them all.
- **The forces.** In a seed the active units of the MG and of the LG move by at most 4, their mean
  rates by at most 0.43 spikes/s and the mean torque by at most 0.04 N·m; the amplitude of the torque
  at 20 Hz in `remoto-34` stays at 0.32 N·m.
- **The Renshaw cells of `modelo-completo`**, with a spontaneous firing of 7 Hz each, fired at 157
  to 159 spikes/s from 0.2 to 1 s, and now at 80 to 83. With less recurrent inhibition, after the
  pulse at 1 s, 94 to 241 units of the soleus fire against 54 to 62, and its mean force from 1 to
  2 s goes from 68 to 71 N to 74 to 102 N.

Not measured: the inhibitory noise of the motoneurons and the noises `excitatory_RC` and
`inhibitory_RC` of the Renshaw cells, which no public scenario turns on; `NoiseWiringTest` checks
their wiring.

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

## 14. The H reflex and the M wave against the width of the pulse

**With the threshold by charge, the chronaxie of the motor axons is that of people and that of the
sensory axons is shorter. And the H reflex of `projectfr-h-reflex-m-wave` reaches its criterion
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

**The simulation.** The scenario is `projectfr-h-reflex-m-wave` with this in `settings`:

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
the stimulus site (section 9, and the scenario `projectfr-node-axons`). With it, the same sweep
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

**In `projectfr-h-reflex-m-wave` the H reflex does not fall with the rate of the pulses. With the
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
- the depression reaches 29.5% (right leg) and 29.7% (left leg), with 95% intervals of 18.5 to 40.5
  and 12.1 to 47.4;
- half of it is reached at 0.62 Hz, and 90% of it at 1.18 and 1.40 Hz;
- 1, 2 and 5 Hz do not differ.

The article does not give the form of the sigmoid it fits. The comparison below uses, for each leg,
the Hill curve `D = Dmax f^n / (f^n + S50^n)` through those numbers, with `n = ln 9 / ln(f90 / S50)`
(3.4 and 2.7), and takes the mean of the two legs. The thesis that described the model (Cisi, 2007,
its Table 25) gives the trains of Floeter and Kohn (1997): 10 pulses at 1 Hz, with an H reflex of
19% and of 50% of Mmax at the first pulse. At the plateau, reached after five or six pulses, it was
5% and 22% of Mmax: a depression of 74% and 56%. The thesis simulated those trains with 1500 ms and
11% and found 20.1 → 4.0% and 49.6 → 26.4% of Mmax. The two measures differ: the plateau against the
first pulse, and the median of pulses 2 to 10 against the first. When the plateau comes by the fifth
pulse they are close: in the run at 1 Hz with 1500 ms below, 52.3% and 52.1%.

**The depression of a synapse in the engine.** In `SYNAPTIC_DYNAMICS` each synapse is "N" (none),
"D" (depression) or "F" (facilitation) (`SynapseGroup`). With "D", each spike after the first starts
its pulse with the maximal conductance of the last spike, lowered by `VARIATION` percent and then
recovered towards the full value with the time constant `TAU`. In a train of period T, the fraction
of the full conductance at pulse k + 1 is `s(k+1) = a s(k) + (1 − a s(k)) (1 − exp(−T / TAU))`, with
`a = 1 − VARIATION / 100` and `s(1) = 1`. Among the 121 public scenarios of 2026-12-22:
- 69 of configurations 24 to 28 have "N" in all their Ia→motoneuron rows;
- 37 have "D" in all 30, with 4500 ms and 1.7%: `projectfr-h-reflex-m-wave-depression-calibrated` and
  `projectfr-h-reflex-m-wave-root-calibrated`, of configuration 24 (below, issue #151, and section
  14.4), and the 35 clones with the calibrated profile of the ankle (sections 37 and 23.10);
- 15, of the older configurations (14, 16 to 19, 32, 34 to 36, 38, 39, 41, 42 and 44), have "D" in 3
  to 29 of those rows, never in that of the Ia afferents of the soleus on its own S units, 800 of its
  900 motoneurons (`HReflexDepressionTest`);
- every Ia→motoneuron row of the 84 outside the second group has `TAU` = 1500 ms and `VARIATION` =
  11%, also where the type is "N".

**The simulation.** A train is a run of its own, starting from rest: 10 pulses on the nerve PTN of
the public scenario, the first at 5 ms, at 12.65 mA. With seed 1, that intensity gives an H reflex
of 1.57 mV: about half of the Hmax of the scenario (3.2 mV, between 13.6 and 13.9 mA), as in Ceñal
Cisneros et al., and 20% of its Mmax (7.69 mV), as at the lower intensity of Floeter and Kohn. The M
wave and the H reflex of each pulse are measured in the windows of the protocol `hm`. The 30
Ia→motoneuron rows of the scenario are set in three ways:
- "N", as in the scenario;
- "D" with 1500 ms and 11%, the values of the rows;
- "D" with 5000 ms and 2.1%, fitted below.

| frequency (Hz) | Ceñal Cisneros et al. (Hill curve) | "N" | "D", 1500 ms, 11% | "D", 5000 ms, 2.1% |
|---:|---:|---:|---:|---:|
| 0.1 | 0.1 | 0.0 | 0.0 | −0.1 (−1.0 to 1.3) |
| 0.2 | 1.0 | 0.0 | −0.9 | 1.7 (−2.2 to 4.6) |
| 0.3 | 3.0 | −0.2 | −1.1 | 5.5 (1.3 to 9.2) |
| 0.5 | 10.1 | 0.1 | 15.8 | 13.0 (3.1 to 18.3) |
| 1 | 24.0 | 0.0 | 47.7 | 21.0 (11.1 to 25.3) |
| 2 | 28.8 | 0.0 | 64.4 | 24.8 (11.7 to 34.2) |
| 5 | 29.6 | 0.0 | 95.0 | 31.2 (16.8 to 42.1) |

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
  full value after the 3.3 s or more between pulses. They give 16% at 0.5 Hz, and 48% at 1 Hz: twice
  the 24% of the Hill curve, and below the 74% of Floeter and Kohn at the same H reflex of 20% of
  Mmax. At 5 Hz the depression is 95%, and the reflex of the tenth pulse is 0.02 mV.
- **5000 ms and 2.1%** come within 4.0 points of the Hill curve at every frequency (rms 2.5).
  Between seeds, the depression at 5 Hz goes from 17 to 42%, about the width of the 95% intervals of
  the article (12 to 47%).

**The fit takes a short cut, checked against the runs.** Suppose the Ia afferents fire only with the
pulse, once each. Then every Ia→motoneuron synapse that the pulse reaches has the same history, and
the same fraction `s(k)` at pulse k. Without depression the reflex does not change along a train
("N" above), so nothing else in the scenario carries over from one pulse to the next at these rates.
The H reflex of pulse k is then that of a single pulse with every Ia→motoneuron conductance
multiplied by `s(k)`. That curve was measured from 0.5 to 1 in steps of 0.01, for seeds 1 to 3. It
falls steeply: the reflex halves when the conductance falls by 14, 18 and 16% (seeds 1, 2 and 3).
With it, a pair of `TAU` and `VARIATION` gives the depression at every frequency without a run. A
grid from 100 ms to 28 s and from 0.25 to 30% gives 5012 ms and 2.14%, rounded here to 5000 ms and
2.1%, as the nearest to the Hill curve (rms 2.4 points over the seven frequencies). Pairs from 3500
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
measure, fitted at one intensity to a curve rebuilt from the summary of an article; which set of
people the depression should follow was settled by issue #151, below.

**With the thresholds of section 14.2, 4500 ms and 1.7% follow Ceñal Cisneros et al. (issue
#151).** The authors chose the people of Ceñal Cisneros et al. as the target of the fit, with the
trains of Floeter and Kohn only as a check, and one pair of `TAU` and `VARIATION` in the "D" of the
engine, with no new model of depression. The base is `projectfr-h-reflex-m-wave-ia-calibrated`
(section 14.2), seeds 1 to 3.
- **The test intensity.** 5.55 mA, with the stored pulse of 1 ms, gives an H reflex of 48 to 52% of
  Hmax in the three seeds (3.57 to 3.91 mV), with no M wave. In this base the reflex rises from
  nothing to Hmax between about 5.2 and 6.7 mA, so the intensity was set on a grid of 0.02 mA.
- **The short cut.** At 5.55 mA the reflex halves when every Ia→motoneuron conductance falls by 13
  to 15% (seeds 1 to 3), against 14 to 18% in the base above. On the grid of the short cut the
  nearest pair is 4467 ms and 1.70% (rms 1.9 points over the seven rates), rounded to 4500 ms and
  1.7%. Pairs from 3.2 to 7.1 s and from 1.46 to 1.99% come within 1.5 times that error. The pair of
  the base above, 5000 ms and 2.1%, gives 4.6 points here.
- **The runs.** Trains of 10 pulses at 5.55 mA with 4500 ms and 1.7% in the 30 Ia→motoneuron rows:

| frequency (Hz) | Ceñal Cisneros et al. (Hill curve) | short cut | runs: mean of seeds 1 to 3 (lowest and highest seed) |
|---:|---:|---:|---:|
| 0.1 | 0.1 | 0.5 | −0.5 (−1.1 to −0.3) |
| 0.2 | 1.0 | 2.1 | 0.9 (0.3 to 1.5) |
| 0.3125 | 3.3 | 5.4 | 6.5 (2.4 to 10.8) |
| 0.5 | 10.1 | 9.9 | 8.9 (6.6 to 13.1) |
| 1 | 24.0 | 20.5 | 20.5 (19.4 to 21.4) |
| 2 | 28.8 | 29.0 | 27.8 (24.7 to 29.5) |
| 5 | 29.6 | 32.1 | 31.8 (29.8 to 35.1) |

The runs come within 3.5 points of the Hill curve at every rate (rms 2.1), and within 1.2 points of
the short cut. At 1, 2 and 5 Hz they are inside the 95% intervals of the maximal depression of the
article (18.5 to 40.5% in the right leg, 12.1 to 47.4% in the left). The levelling from 1 Hz is not
reproduced: the depression still rises from 20.5% at 1 Hz to 31.8% at 5 Hz, beyond the spread of
the seeds, where the article finds no difference among 1, 2 and 5 Hz.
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
  when the reflex is 49 to 53% of Mmax (8.0 mA), against 74% and 56%. The short cut gives 18.0 and
  12.6%. The 1500 ms and 11% of the thesis give 38 and 25% on this base (short cut), against the
  80% and 47% the thesis simulated with its own model.

**The clone.** `projectfr-h-reflex-m-wave-depression-calibrated` (B13) carries the pair, with "D"
in the 30 `AF Ia-MN *` rows, on the keys of `projectfr-h-reflex-m-wave-ia-calibrated`, written again
from the original. It stores the train of 10 pulses of 5.55 mA at 1 Hz, in 9055 ms. As stored (seed
1), the reflex goes from 3.64 mV at the first pulse to 2.65 mV at the tenth (459 to 398
motoneurons), a median of 78.6% of the first over pulses 2 to 10. The rows of the matrix name it.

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

**The base** is `projectfr-h-reflex-m-wave` with the keys that issue #139 gives its clone:
- the motoneurons of the GM, GL and TA switched on (issue #82);
- the MUAP keys of the `aidp-*` scenarios in the four muscles, and their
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

**The clone.** `projectfr-h-reflex-m-wave-ia-calibrated` carries the set, with `tauSensory` 1.0 ms,
on the keys of `projectfr-h-reflex-m-wave-calibrated` (issue #139), whose recurrent discharge of the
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

**What it does to the H reflex.** `projectfr-h-reflex-m-wave-ia-calibrated` (threshold by charge,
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

- `projectfr-antidromic-stimulation`, 60 Hz then 120 Hz for 300 ms: 19 pulses, the first of 21
  steps, 17 of 20, and the last, which starts at the end of the train, of 1. Its 31 outputs are
  identical under the three rules (seed 1);
- `fatigue-mg-stimulation`, 60 trains of 13 pulses: the 780 pulses last 21 steps. The 43 outputs of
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

**The model** is `projectfr-h-reflex-m-wave-root-calibrated`, the keys of
`projectfr-h-reflex-m-wave-depression-calibrated` (section 14.1) with these changes:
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

**The clone.** `projectfr-h-reflex-m-wave-root-calibrated` stores a pair of pulses of 5.8 mA,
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
section (`projectfr-h-reflex-m-wave-root-calibrated`): a pair of pulses of 1000 µs and 5.8 mA over the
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
  most 0.03.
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
component, a fall of 1.7% per spike that recovers with τ 4500 ms, chosen in section 14.2 for the trains
of 0.1 to 5 Hz. Synapses can have a second, faster one (Varela et al., 1997, J Neurosci 17:7926, two
depressions with their own falls and time constants). The engine now has it as an option, off by
default (`fastDepressionTau` and `fastDepressionVariation`, engine suffix `fdp1`): each synapse with
`"D"` in `SYNAPTIC_DYNAMICS` has a second factor, multiplied with the first, that each spike lowers by
`fastDepressionVariation` percent and that recovers towards 1 with `fastDepressionTau` ms. Without the
settings nothing changes, bit for bit. It was measured on the same pairs and on the trains of section
14.2 (`projectfr-h-reflex-m-wave-depression-calibrated`, 5.55 mA, 10 pulses at 5 Hz, the median of
H<sub>n</sub>/H<sub>1</sub> from the second pulse), seeds 1 to 3:

| τ (ms), fall | 25 ms | 50 ms | 100 ms | 200 ms | 400 ms | TA, 200 and 400 ms | depression at 5 Hz |
|---|---|---|---|---|---|---|---:|
| people | 0.01 (0.01–0.06) | 0.02 (0.01–0.13) | 0.14 (0.07–0.53) | 0.64 (0.47–0.84) | 0.52 (0.35–0.73) | 0.60, 0.45 | 29.5% (18.5–40.5) |
| none (the clone) | 0.24 (0.24–0.33) | 0.43 (0.41–0.51) | 0.89 (0.88–0.89) | 0.93 (0.89–0.93) | 0.93 (0.90–0.95) | 1.00, 1.01 | 31.8% |
| 300, 3% | 0.21 (0.18–0.24) | 0.36 (0.34–0.44) | 0.83 (0.81–0.86) | 0.86 (0.84–0.87) | 0.88 (0.87–0.89) | 0.96, 0.98 | 38.6% |
| 1000, 6% | 0.12 (0.10–0.14) | 0.29 (0.27–0.33) | 0.73 (0.69–0.77) | 0.76 (0.73–0.80) | 0.80 (0.77–0.81) | 0.85, 0.89 | 72.9% |
| 300, 15% | 0.09 (0.08–0.10) | 0.15 (0.14–0.17) | 0.56 (0.51–0.60) | 0.67 (0.59–0.71) | 0.80 (0.77–0.82) | 0.84, 0.91 | 66.7% |
| 1000, 10% | 0.09 (0.08–0.10) | 0.22 (0.18–0.24) | 0.60 (0.54–0.64) | 0.67 (0.57–0.69) | 0.72 (0.66–0.77) | 0.83, 0.85 | 88.1% |

The second reflex of the soleus over the first, as in the table above (the TA: medians). The
depression at 5 Hz: the people of section 14.2, the plateau of the right leg and its 95% interval; the
model, the median of the seeds. The TA of the people at 200 and 400 ms: section 14.4.

- **A fall large enough for the pairs takes the trains out of the people.** With 10% and τ 1000 ms the
  soleus is at 0.67 at 200 ms and 0.72 at 400 ms, within the quartiles of the people, and the trains
  at 5 Hz are depressed 88.1%, against 18.5 to 40.5%. With 3% and τ 300 ms the trains stay within
  (38.6%) and the pairs barely move (0.86 and 0.88); 6% and 15% leave 400 ms above the third quartile
  of the people (0.80) and already depress the trains 72.9% and 66.7%. Both come from the same synapses,
  and each pulse of a train at 5 Hz comes 200 ms after the one before.
- **The order of the people is not reached.** With every fall and τ measured the second reflex grows
  with the interval, while that of the people is smaller at 400 ms (0.52) than at 200 ms (0.64), in the
  soleus and in the TA. A depression that recovers monotonically does not give that; what does was not
  tested.
- **25 and 50 ms stay above the people** (0.09 to 0.36 against 0.01 and 0.02), as with the other
  candidates. Why was not tested; a hypothesis is that in people the motoneurons have not yet recovered
  from the first reflex, which a depression of the synapse does not give.

**The choices of the authors, made by Rogerio on 21/12/2026:** the fast component stays in the engine
as an option, off by default and with no value chosen, and no clone uses it, since no fall and time
constant measured gives the pairs of the people with the trains of section 14.2 within theirs. The
rows of the validity matrix on the pairs point here. With the option off the trains are those of
section 14.2, bit for bit.

## 15. Recruitment thresholds and rate coding in a trapezoidal contraction

**What is compared (issue #94), the first step of the calibration from the bottom up of issue
#103.** In a contraction whose force rises, holds and falls, a decomposition of high-density EMG
gives, for each unit it finds, the force at its first spike on the rise (its recruitment threshold),
its rate over its first three intervals (the rate at recruitment), its mean rate on the plateau and
the slope of its rate against the force on the rise. ReMoto gives the same for every unit that
fires, measured with the same functions (`trapezoid_phases` and `recruitment` of pyremoto; a unit
whose first spike falls on the plateau has no threshold and is counted apart).

- **The people**, three public datasets: Caillet et al. (2023, `datasets/caillet2023.md`), the
  tibialis anterior at 30% (6 subjects) and 50% MVC (4); Avrillon et al. (2024,
  `datasets/avrillon2024.md`), the tibialis anterior of one subject from 10 to 80% MVC; Hug et al.
  (2021, `datasets/hug2021jap.md`, the raw files), the soleus and the medial and lateral
  gastrocnemius of 6 subjects at 10, 30 and 50% MVC, three contractions each. Ramps of 5% MVC/s in
  the tibialis anterior and of 5 s in the triceps surae; plateaus of 15 to 20 s (about 10 s at 70 and
  80%).
- **ReMoto**, the public scenarios A11 and A12 (`recruitment-ta-trapezoid` and
  `recruitment-triceps-trapezoid`) at 10, 30 and 50% of the maximal torque of the model, and the
  tibialis anterior also at 70 and 80% (the tract
  in a Poisson process at 250 spikes/s: 18.97 N·m in the tibialis anterior, 180.7 N·m in the triceps
  surae), seeds 1 to 5, step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, 40 runs. The rate
  of the tract rises from a base at which the pool is silent (62.5 and 40 spikes/s) to the rate that
  gives the level with a constant command, with the ramps of the recordings and a plateau as long as
  the ramp (2, 6, 10, 14 and 16 s in the tibialis anterior, 5 s in the triceps surae). The thresholds
  are read from the torque of each run, in % of the maximal torque of the model; at 30% the plateau
  reached 27.9 to 32.4% of it in the tibialis anterior and 29.0 to 30.0% in the triceps surae, at 70
  and 80% of the tibialis anterior 68.4 to 70.2% and 77.6 to 82.8%.
- **The spread.** A seed of ReMoto draws another subject and another trial (section 12), so the
  spread between seeds stands for that between subjects. Each value below is the median of one
  subject (in Hug et al., its contractions at the level together) or of one seed; the tables give the
  median of those and, in brackets, their range. A subject counts when 5 or more of its units have a
  threshold.

The tibialis anterior, every unit with a threshold:

| level | side | subjects | threshold / level | plateau rate (Hz) | rate at recruitment (Hz) | rate–force slope (Hz per % MVC) | plateau rate against threshold (Hz per % MVC) |
|---|---|---:|---|---|---|---|---|
| 10% | people | 1 | 0.69 | 12.9 | 10.0 | 0.68 | −0.07 |
| 10% | ReMoto | 5 | 0.19 [0.16–0.25] | 12.3 [12.0–12.8] | 8.6 [8.5–8.8] | 1.07 [0.91–1.16] | −1.29 [−1.39 to −1.03] |
| 30% | people | 7 | 0.51 [0.47–0.73] | 14.0 [12.6–17.2] | 10.0 [8.1–11.8] | 0.46 [0.28–0.66] | −0.13 [−0.17 to −0.07] |
| 30% | ReMoto | 5 | 0.21 [0.19–0.26] | 16.2 [15.2–16.5] | 7.4 [7.2–7.4] | 0.39 [0.33–0.45] | −0.46 [−0.47 to −0.41] |
| 50% | people | 5 | 0.66 [0.55–0.82] | 18.6 [15.4–21.3] | 13.2 [9.7–15.4] | 0.38 [0.17–0.49] | −0.25 [−0.49 to −0.04] |
| 50% | ReMoto | 5 | 0.23 [0.21–0.24] | 18.9 [18.6–19.4] | 6.8 [6.7–7.1] | 0.29 [0.29–0.31] | −0.31 [−0.32 to −0.29] |
| 70% | people | 1 | 0.64 | 21.9 | 13.4 | 0.30 | −0.29 |
| 70% | ReMoto | 5 | 0.22 [0.22–0.23] | 21.1 [20.8–21.2] | 6.7 [6.7–6.8] | 0.24 [0.22–0.25] | −0.24 [−0.26 to −0.24] |
| 80% | people | 1 | 0.60 | 27.0 | 15.3 | 0.47 | −0.29 |
| 80% | ReMoto | 5 | 0.21 [0.21–0.24] | 21.8 [21.6–22.2] | 6.7 [6.5–6.9] | 0.21 [0.20–0.23] | −0.22 [−0.23 to −0.22] |

The triceps surae at 30% (the medial and the lateral gastrocnemius of ReMoto against GM and GL):

| muscle | side | subjects | threshold / level | plateau rate (Hz) | rate at recruitment (Hz) | rate–force slope (Hz per % MVC) | plateau rate against threshold (Hz per % MVC) |
|---|---|---:|---|---|---|---|---|
| SOL | people | 5 | 0.56 [0.32–0.65] | 7.5 [6.6–9.4] | 6.4 [5.6–7.9] | 0.21 [0.20–0.42] | −0.03 [−0.11 to 0.03] |
| SOL | ReMoto | 5 | 0.19 [0.17–0.20] | 17.6 [17.6–17.6] | 8.1 [8.1–8.2] | 0.44 [0.44–0.46] | −0.50 [−0.51 to −0.49] |
| GM | people | 6 | 0.59 [0.33–0.72] | 10.7 [8.5–11.6] | 7.6 [5.7–8.6] | 0.30 [0.22–0.44] | −0.07 [−0.12 to −0.03] |
| GM | ReMoto | 5 | 0.19 [0.17–0.23] | 17.5 [16.8–17.7] | 8.2 [7.9–8.4] | 0.44 [0.43–0.47] | −0.50 [−0.52 to −0.48] |
| GL | people | 4 | 0.84 [0.60–0.85] | 9.9 [9.2–11.7] | 7.3 [6.9–7.7] | 0.37 [0.25–0.59] | −0.07 [−0.17 to 0.03] |
| GL | ReMoto | 5 | 0.21 [0.17–0.23] | 17.4 [17.2–17.8] | 8.1 [7.8–8.1] | 0.44 [0.43–0.47] | −0.50 [−0.52 to −0.49] |

**The thresholds of ReMoto are a fifth of the level; those of the people, a half or more.** In
every muscle and level, the median threshold of the units of ReMoto is 0.19 to 0.23 of the level
(0.16 to 0.28 between seeds), against medians of 0.34 to 0.86 in the people. Most of the units
that fire in ReMoto start early in the ramp, and the plateau rate falls steeply with the threshold:
−1.25 to −1.32 Hz per % MVC at 10%, −0.46 to −0.50 at 30% and −0.31 to −0.34 at 50% in the four
muscles, against −0.01 to −0.25 in the people; only at 70 and 80% in the tibialis anterior (−0.24
and −0.22) does it come close to that of the people (−0.29, one subject).

**That comparison depends on which units the decomposition finds, which is not known.** ReMoto
reports every unit that fires: in the tibialis anterior, 145 of 350 at 30% (138 to 149 between
seeds); a decomposition finds a few tens per contraction (62 per record in the tibialis anterior at
30%, 2 to 16 in the triceps surae), and the usual reading is that it favours the larger units, whose
action potentials stand out, and so the later recruited. Taking, in each seed, only the K largest
units that fire (the last in the order of the pool), with K the median number of units per record of
the people, the median threshold of ReMoto becomes 0.31, 0.58, 0.67, 0.68 and 0.74 of the level in
the tibialis anterior at 10, 30, 50, 70 and 80% (against 0.69, 0.51, 0.66, 0.64 and 0.60 in the
people) and 0.66 to 0.89 in the triceps surae (against 0.34 to 0.86). Apart from the tibialis
anterior at 10% (one subject) and the lateral gastrocnemius (0.84 and 0.86 against 0.80 and 0.82),
the people lie between all the units of ReMoto and its K largest: the sample alone could account
for most of the gap. Which units a decomposition finds was not modelled here.

**At the same thresholds, the rates of the people differ between muscles, and those of ReMoto do
not.** To compare the rate coding without depending on the sample, the table takes, on each side,
only the units whose threshold lies between the first and the third quartile of the people in that
group:

| muscle, level | thresholds (% MVC) | side | subjects | plateau rate (Hz) | rate at recruitment (Hz) | rate–force slope (Hz per % MVC) |
|---|---|---|---:|---|---|---|
| TA 30% | 9.2–22.6 | people | 7 | 14.2 [12.8–17.4] | 9.9 [8.3–13.2] | 0.53 [0.27–0.68] |
| TA 30% | 9.2–22.6 | ReMoto | 5 | 13.4 [12.9–13.6] | 7.3 [7.1–7.6] | 0.56 [0.44–0.62] |
| TA 50% | 22.8–40.8 | people | 5 | 18.4 [15.9–21.7] | 14.3 [9.8–15.4] | 0.41 [0.17–0.50] |
| TA 50% | 22.8–40.8 | ReMoto | 5 | 14.4 [13.4–14.9] | 6.9 [6.6–7.6] | 0.44 [0.39–0.54] |
| TA 70% | 28.0–51.8 | people | 1 | 22.0 | 13.7 | 0.32 |
| TA 70% | 28.0–51.8 | ReMoto | 5 | 16.7 [16.4–16.8] | 6.7 [6.2–7.0] | 0.32 [0.30–0.33] |
| TA 80% | 36.0–53.1 | people | 1 | 27.0 | 16.8 | 0.48 |
| TA 80% | 36.0–53.1 | ReMoto | 5 | 17.3 [17.1–17.6] | 7.2 [6.6–7.4] | 0.30 [0.28–0.32] |
| SOL 10% | 1.2–6.7 | people | 4 | 6.9 [5.6–8.6] | 6.0 [5.1–6.0] | 0.46 [0.13–0.68] |
| SOL 10% | 1.2–6.7 | ReMoto | 5 | 11.8 [11.6–12.2] | 6.8 [6.7–7.2] | 1.09 [1.06–1.20] |
| SOL 30% | 10.1–23.2 | people | 3 | 7.6 [7.2–9.6] | 7.2 [6.7–7.9] | 0.28 [0.19–0.38] |
| SOL 30% | 10.1–23.2 | ReMoto | 5 | 13.6 [13.4–13.8] | 8.0 [7.9–8.2] | 0.61 [0.57–0.67] |
| SOL 50% | 22.9–42.4 | people | 3 | 9.9 [7.9–10.0] | 8.3 [5.0–8.6] | 0.21 [0.15–0.45] |
| SOL 50% | 22.9–42.4 | ReMoto | 5 | 14.5 [14.2–14.8] | 9.0 [8.7–9.2] | 0.46 [0.45–0.49] |
| GM 10% | 1.4–6.7 | people | 5 | 8.6 [8.0–9.2] | 6.0 [5.7–7.5] | 0.59 [0.45–0.88] |
| GM 10% | 1.4–6.7 | ReMoto | 5 | 11.5 [11.2–11.5] | 7.0 [6.8–7.1] | 1.09 [1.01–1.27] |
| GM 30% | 8.7–22.9 | people | 6 | 10.5 [9.7–11.9] | 7.7 [6.4–9.0] | 0.35 [0.26–0.45] |
| GM 30% | 8.7–22.9 | ReMoto | 5 | 13.9 [13.9–14.5] | 8.4 [7.6–8.6] | 0.59 [0.55–0.64] |
| GM 50% | 19.0–36.4 | people | 5 | 13.5 [11.1–14.6] | 9.3 [7.0–10.0] | 0.33 [0.22–0.34] |
| GM 50% | 19.0–36.4 | ReMoto | 5 | 15.9 [15.8–16.2] | 9.1 [8.8–9.3] | 0.43 [0.40–0.46] |

- **The soleus and the medial gastrocnemius.** ReMoto starts the units at about the rate of the
  people (within 1 Hz), but raises the rate with the force about twice as steeply in the soleus and
  1.3 to 1.9 times in the medial gastrocnemius, and so fires 4.6 to 6.0 Hz faster on the plateau in
  the soleus and 2.4 to 3.4 Hz faster in the medial gastrocnemius, above every subject. (The lateral
  gastrocnemius has 1 or 2 subjects in these windows.)
- **The tibialis anterior.** The slope is within the range of the people, but ReMoto starts the
  units at 6.9 to 7.3 Hz, against 9.9 and 14.3 Hz, and at 50% stays 4 Hz below on the plateau. At
  70 and 80% (one subject) the gap grows: the units start at 6.7 and 7.2 Hz, against 13.7 and
  16.8 Hz, and fire 5 and 10 Hz below on the plateau (16.7 and 17.3 against 22.0 and 27.0 Hz). With
  all the units, the plateau rate of ReMoto stays at 21 to 22 Hz from 70 to 80%, where that of the
  subject goes from 21.9 to 27.0 Hz.
- **The same motoneurons.** In configuration 24 the rows of `NEURON_TYPE` and `MARKOV_TYPE` of the
  TA, the SOL, the MG and the LG are equal; only the twitch of the soleus differs (`MOTORUNIT_TYPE`).
  With the same command, the four pools give the same rates: on the plateau at 30%, 16.2 Hz in the
  tibialis anterior and 17.4 to 17.6 Hz in the triceps surae, against 14.0 and 7.5 to 10.7 Hz in the
  people.

**Hypotheses, not tested.** (a) The rates near recruitment and their rise with the drive are set by
the slow potassium conductance of the motoneurons, the afterhyperpolarisation (`gKQ` in
`MARKOV_TYPE`, by pool and type: for the S units, `GMAX` 17 and a closing rate `BETA` of 0.025
ms⁻¹), the same in the four pools. Values of its own for each pool are the candidates for the next
step of issue #103: a larger conductance in the soleus and the gastrocnemii, for half the slope with
the same rate at recruitment, and a faster closing in the tibialis anterior, for units that start at
10 to 14 Hz. (b) Within the S units, all of one type, the afterhyperpolarisation does not change with
the size of the motoneuron, so nothing makes a later unit start faster, as it does in the tibialis
anterior of the people: with all the units, their rate at recruitment goes from 10.0 Hz at 10 and
30% to 13.2, 13.4 and 15.3 Hz at 50, 70 and 80%, and that of ReMoto from 8.6 to 6.7 Hz. (c) If the decomposition does not favour the larger units, the gap in the
thresholds points instead to the spread of excitability of the S units (`THRESHOLD1` to
`THRESHOLD2`, 12.35 to 16.45 mV, and their sizes). Section 15.1 measures (a) and (b) (issue #160):
along the S units `gKQ` is not the same, and in the pool the closing rate of `gKQ` raises the rate at
recruitment and, more, the plateau rate. Section 15.2 tests the noise and the rise of the drive and
says why issue #160 makes no correction. Section 15.3 tests (a) in the triceps surae (issue #161).

**What this does not show.** Up to 50% the plateau of ReMoto is shorter than that of the people (2
to 10 s against 15 to 20 s); at 70 and 80% it is longer (14 and 16 s against about 10 s). The afferents are off in both scenarios: there is no reflex, which the people
have. The rate of the tract and the torque are not proportional, so a ramp of the command is not a
ramp of the torque. The forces of Caillet et al. and of Hug et al. are not calibrated: there the
plateau is taken as the nominal level. At 70 and 80% the people are one subject. The numbers of the
people come from `python/examples/motor_unit_recruitment.py people`, with the readers of
`pyremoto.datasets`; those of ReMoto from scripts outside this repository. Measured again from the
files (issue #142), three values of the people change: at 30%, the rate–force slope of the soleus
(0.2146) and the plateau rate against the threshold of the medial gastrocnemius (−0.0747) had been
rounded twice, to 0.22 and −0.08; and at the people's thresholds the soleus at 10% gains one unit
(40 instead of 39), whose threshold is the first quartile and which the quartile rounded to 0.001%
MVC had left out, so the range of its plateau rate and of its slope changes (5.4 and −0.14 before).

### 15.1 What sets the rate at recruitment of the tibialis anterior

**What is asked (issue #160).** In the people the units of the tibialis anterior start at 9.9 to
16.8 Hz, and the later units start faster; in ReMoto they start at 6.7 to 7.3 Hz, and no faster
later (section 15). Hypotheses (a) and (b) of section 15 put it on the afterhyperpolarisation
(`gKQ`). This step measures what sets that rate, in S units alone and in the pool with the tract. No
value of the model changes here: the candidates of issue #160 come after issue #159, which changes
the maximal contraction that defines the levels in % MVC.

**Along the pool, `gKQ` is not the same.** With `MERGE` 1 in `CONFIGURATION`, as in configuration 24
and in A11, each parameter of a motoneuron goes, along the units of its type, from the row of its
type to the mean of that row and the next (`ElectroCalculation.getPatternMerged`). The S units go
from the S row at the first unit to the mean of the S and FR rows at the last, and that holds for
the conductances of `MARKOV_TYPE` too. In the tibialis anterior, `gKQ` goes from `GMAX` 17 and
`BETA` 0.025 ms⁻¹ at the first S unit to 27.25 and 0.0375 ms⁻¹ at the 250th, the nominal threshold
from 12.35 to 14.4 mV. So hypothesis (b) of section 15 does not hold as written: within the S units
the afterhyperpolarisation changes along the pool, and gets shorter.

**Five S units alone.** `RecruitmentRateSurveyTest` (`-Dremoto.recruitment.survey=FILE`) builds the
units 1, 63, 125, 188 and 250 of the tibialis anterior of A11 with the factory of the engine and
drives each alone with a current in the soma: pulse membrane, step 0.05 ms, no synapse, no noise.
The rate at recruitment is that of section 15 (1000 divided by the mean of the first three
intervals, none longer than 250 ms), on a current that rises from 0.9 of the rheobase by 0.05
rheobase a second. To hold a parameter over the S units, both ends are set to the value of the first
unit, which changes the FR row too.

| variant | unit 1 | 63 | 125 | 188 | 250 | duration of the AHP, unit 1 and 250 (ms) |
|---|---:|---:|---:|---:|---:|---|
| A11 as published | 7.8 | 8.6 | 9.4 | 10.2 | 11.0 | 84, 57 |
| `gKQ` of the first unit in every S unit | 7.8 | 8.0 | 8.2 | 8.4 | 8.7 | 84, 77 |
| size of the first unit in every S unit | 7.8 | 8.4 | 9.0 | 9.5 | 10.0 | 84, 64 |
| threshold of the first unit in every S unit | 7.8 | 8.5 | 9.3 | 10.1 | 10.8 | 84, 57 |
| the three of the first unit | 7.8 | 7.8 | 7.8 | 7.8 | 7.8 | 84, 84 |
| `BETA` of `gKQ` × 2, the S and FR rows | 12.4 | 13.4 | 14.4 | 15.6 | 16.8 | 49, 33 |
| `BETA` × 0.5 | 4.5 | 5.0 | 5.4 | 6.0 | 6.4 | 153, 104 |
| `GMAX` of `gKQ` × 0.5, the S and FR rows | 8.6 | 9.4 | 10.3 | 11.2 | 12.1 | 82, 55 |
| `GMAX` × 2 | 7.1 | 7.8 | 8.6 | 9.3 | 10.1 | 91, 62 |

- **Alone, a later S unit starts faster:** 7.8 Hz at the first, 11.0 Hz at the last. Of that rise
  of 3.2 Hz, the gradient of `gKQ` makes about 2.3 Hz (0.9 Hz is left with it held), the size 1.0 Hz
  and the threshold 0.2 Hz; with the three held, nothing is left.
- **The closing rate of `gKQ` sets the level.** Twice the `BETA` starts the units at 12.4 to 16.8 Hz,
  half of it at 4.5 to 6.4 Hz; the `GMAX` changes the level less.
- **A faster ramp starts the unit faster.** At 0.1, 0.2 and 0.5 rheobase a second, the units start
  at 8.6 to 12.1, 9.6 to 13.5 and 11.3 to 15.8 Hz. The steady rate just above the rheobase (1.01
  times, a step of 1 s) is 7.5 to 11.3 Hz.

**In the pool with the tract.** A11 at 30% (the scenario as published) and at 50% (the trapezoid of
issue #94), seeds 1 to 5, step 0.05 ms. Each variant has the same command as A11, so it does not
reach the same level. The runs of A11 as published are those of section 15. Run again with the
engine `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1`,
seed 1 gives the same spikes of the tibialis anterior bit for bit at both levels. The variants are
those of the S units alone, and a tract with less noise: 1600 axons instead of 400, with the `GMAX`
of the `TR CM_flex-MN` synapses of the tibialis anterior divided by 4. That gives the same mean
conductance, with half the standard deviation of the sum. The measures are those of section 15, in
the window of the thresholds of the people, with the torque in % of the maximal torque of A11
(18.97 N·m); a script outside this repository also gives them by the position of each unit in the
pool.

| level | variant | torque of the plateau (% MVC) | rate at recruitment (Hz) | plateau rate (Hz) | rate–force slope (Hz per % MVC) |
|---|---|---|---|---|---|
| 30% | people | 30 | 9.9 [8.3–13.2] | 14.2 [12.8–17.4] | 0.53 [0.27–0.68] |
| 30% | A11 as published | 29.0 [27.9–32.4] | 7.3 [7.1–7.6] | 13.4 [12.9–13.6] | 0.56 [0.44–0.62] |
| 30% | `gKQ` of the first unit in every S unit | 28.2 [27.2–31.5] | 6.8 [6.7–6.9] | 11.9 [11.3–12.1] | 0.45 [0.41–0.55] |
| 30% | `BETA` × 2 | 30.8 [29.6–34.5] | 9.6 [8.7–10.0] | 24.4 [23.3–25.4] | 0.95 [0.83–1.25] |
| 30% | `GMAX` × 0.5 | 29.7 [28.5–33.2] | 7.8 [7.6–7.8] | 15.8 [15.1–16.0] | 0.62 [0.54–0.77] |
| 30% | tract with less noise | 24.0 [22.7–25.7] | 8.3 [8.1–8.5] | 12.7 [12.3–12.9] | 0.67 [0.60–0.81] |
| 50% | people | 50 | 14.3 [9.8–15.4] | 18.4 [15.9–21.7] | 0.41 [0.17–0.50] |
| 50% | A11 as published | 49.2 [48.7–50.6] | 6.9 [6.6–7.6] | 14.4 [13.4–14.9] | 0.44 [0.39–0.54] |
| 50% | `BETA` × 2 | 51.6 [51.0–53.6] | 8.9 [8.1–9.4] | 26.5 [24.3–28.4] | 0.88 [0.75–1.07] |
| 50% | tract with less noise | 46.1 [45.1–48.0] | 7.8 [7.7–8.2] | 13.9 [13.4–14.0] | 0.51 [0.42–0.54] |

- **In the pool the position of the unit hardly counts.** At 30%, the median rate at recruitment of
  the S units 1 to 50, 51 to 100, 101 to 150 and 151 to 200 is 7.4, 7.2, 7.3 and 7.6 Hz. Alone,
  the units at those places start at 7.8 to 10.2 Hz. At 50, 70 and 80% the S units start at 6.5 to
  7.7 Hz whatever their place; at 10%, the units 1 to 100 at 8.6 and 8.7 Hz and the units 101 to 150
  at 6.9 Hz. In the pool the units start below the slowest steady rate of the first unit alone
  (7.5 Hz). Holding `gKQ` over the S units lowers the start only 0.4 Hz at 30%.
- **`gKQ` moves the start and the plateau together.** Twice the `BETA` brings the start inside the
  people at 30% (9.6 Hz), but almost doubles the plateau rate (24.4 and 26.5 Hz, above every
  subject) and the slope (0.95 and 0.88, above every subject). In the pool it raises the start by
  2.3 Hz at 30%; alone, by 4.6 to 5.8 Hz.
- **The noise of the tract lowers the start.** With half the standard deviation, the start rises
  0.9 to 1.0 Hz, and the plateau rate and the slope change little (12.7 and 13.9 Hz, against 13.4
  and 14.4 in A11; 0.67 and 0.51, against 0.56 and 0.44). But the same command recruits fewer units
  (123 to 130 at 30%, against 138 to 149), and the torque reaches 24% and 46% instead of 29% and
  49%.
- **Neither makes a later unit start faster.** With twice the `BETA` the S units start at 8.6 to
  9.0 Hz at 50% whatever their place, and with less noise at 7.7 to 7.9 Hz. In both, the start in
  the window falls from 30% to 50% (9.6 to 8.9 Hz, 8.3 to 7.8 Hz), where in the people it rises
  (9.9 to 14.3 Hz).

**Hypotheses, tested in section 15.2.** The rise of the start along the pool of the units alone could be lost in
the pool in two ways. First, the fluctuations of the tract may fire each unit before the mean drive
reaches its rheobase, at intervals that the afterhyperpolarisation does not set. Second, the drive
rises at the same rate in nA a second for all the units, and that is a slower ramp, counted in
rheobases a second, for a larger unit. A candidate that lowers the noise of the drive, or that
changes its rise, would act on the start without the plateau, which `gKQ` does not do.

**What this does not show.** The levels are in % of the maximal torque of A11, which issue #159
changes. The variants were not calibrated to the level, so the window of the thresholds holds other
units in each. The tract with less noise is a probe of the noise and was not compared with any data.
The units alone are driven by a current, not by synapses. Other values of `BETA` and `GMAX`, other
types and the triceps surae were not measured, and A13 was not run.

### 15.2 Why issue #160 does not correct the rate at recruitment

**What is asked (issue #160).** Section 15.1 found what sets the rate at recruitment of the S units
alone, and left two hypotheses for why the pool loses it. This section tests them, and a candidate
of `gKQ` held under the ceiling of issue #159, and says why issue #160 makes no correction. The
conditions are those of section 15.1: A11 at 30% and 50%, seeds 1 to 5, step 0.05 ms, the engine
`...-pls1-fsc1`, the measures of section 15 in the window of the thresholds of the people, and the
torque in % of the maximal torque of A11 (18.97 N·m). A script outside this repository also gives
the share of the units whose rate at recruitment is measured: the units with a threshold on the
rise none of whose first three intervals is a pause of more than 250 ms. In the people of section
15 that share is 98% at 30% and at 50% (389 of 398 units, and 224 of 228). In the tables, the people
are the median of the subjects and, in brackets, their range, as in section 15 (seven subjects at
30%, five at 50%); ReMoto is the median of the seeds and their range.

**`gKQ` under the ceiling of issue #159.** The `BETA` and the `GMAX` of `gKQ` are scaled together in
the S, FR and FF rows of the tibialis anterior. Alone, the steady rate of the S unit 125 at twice its
rheobase predicts how much the rate of the S units with the whole pool changed in runs of issue
#159 (its first candidate, k = 1.5, seed 1): × 1.89 against × 1.94 with twice the `BETA`, and × 1.44
against × 1.46 with twice the `BETA` and the `GMAX`. So the maximal rates below are that ratio times
the 34 Hz of the S units of A19 (section 23.7) with `gKQ` as it is: estimates, not measures. The
people reach 28 ± 6 Hz (section 23.6), and issue #159 keeps the S units at or below about 34 Hz.

| level | `gKQ` of the tibialis anterior | rate at recruitment (Hz) | plateau rate (Hz) | rate–force slope (Hz per % MVC) | maximal rate of the S units (Hz) |
|---|---|---|---|---|---|
| 30% | people | 9.9 [8.3–13.2] | 14.2 [12.8–17.4] | 0.53 [0.27–0.68] | 28 ± 6 |
| 30% | A11 as published | 7.3 [7.1–7.6] | 13.4 | 0.56 | 34 (A19) |
| 30% | `BETA` × 1.5, `GMAX` × 3 | 7.9 [7.6–8.2] | 15.4 | 0.55 | about 33 |
| 30% | `BETA` × 1.75, `GMAX` × 5 | 8.3 [8.0–8.7] | 16.3 | 0.58 | about 33 |
| 30% | `BETA` × 2, `GMAX` × 6 | 8.7 [8.3–9.0] | 17.5 | 0.69 | about 36 |
| 50% | people | 14.3 [9.8–15.4] | 18.4 [15.9–21.7] | 0.41 [0.17–0.50] | |
| 50% | A11 as published | 6.9 [6.6–7.6] | 14.4 | 0.44 | |
| 50% | `BETA` × 1.75, `GMAX` × 5 | 7.6 [7.0–8.5] | 17.5 | 0.54 | |
| 50% | `BETA` × 2, `GMAX` × 6 | 7.8 [7.3–9.1] | 18.8 | 0.58 | |

- **In the pool the start rises about half as much as in the S unit 125 alone** (1.0 Hz against 2.1
  Hz with `BETA` × 1.75 and `GMAX` × 5).
- **Under the ceiling, the best point reaches the slowest of the people at 30%** (8.3 Hz), with
  the plateau rate and the slope inside their range. At 50% it gains 0.8 Hz and stays 6.7 Hz below the
  median of the people.

**The noise of the tract sets the start and the pauses.** The variants keep the mean conductance of
the tract and scale the standard deviation of its sum: × 2 with 100 axons and the `GMAX` of the
`TR CM_flex-MN` synapses of the tibialis anterior × 4, × 0.5 with 1600 axons and the `GMAX` / 4 (the
tract with less noise of section 15.1), × 0.25 with 6400 axons and the `GMAX` / 16. The CV of the
torque is taken from the start of the plateau plus 1 s to its end, with the linear trend removed;
that of the intervals is the median of the S units on the plateau. Neither is the measure of
sections 23 and 26: they compare the variants with A11.

| level | standard deviation of the drive | torque of the plateau (% MVC) | rate at recruitment (Hz) | units measured | plateau rate (Hz) | rate–force slope | CV of the torque | CV of the intervals, S units |
|---|---|---|---|---|---|---|---|---|
| 30% | people | 30 | 9.9 [8.3–13.2] | 98% | 14.2 | 0.53 | | |
| 30% | × 2 | 38.6 [34.4–41.3] | 6.6 [6.1–7.2] | 43% | 13.4 | 0.37 | 2.21% | 0.098 |
| 30% | × 1 (A11) | 29.0 [27.9–32.4] | 7.3 [7.1–7.6] | 73% | 13.4 | 0.56 | 1.52% | 0.054 |
| 30% | × 0.5 | 24.0 [22.7–25.7] | 8.3 [8.1–8.5] | 96% | 12.7 | 0.67 | 1.16% | 0.029 |
| 30% | × 0.25 | 23.3 [22.6–23.6] | 9.1 [8.9–9.3] | 100% | 12.5 | 0.64 | 0.63% | 0.015 |
| 50% | people | 50 | 14.3 [9.8–15.4] | 98% | 18.4 | 0.41 | | |
| 50% | × 2 | 60.5 [57.4–62.4] | 6.7 [6.2–6.9] | 27% | 13.9 | 0.33 | 1.70% | 0.082 |
| 50% | × 1 (A11) | 49.2 [48.7–50.6] | 6.9 [6.6–7.6] | 64% | 14.4 | 0.44 | 1.02% | 0.042 |
| 50% | × 0.5 | 46.1 [45.1–48.0] | 7.8 [7.7–8.2] | 91% | 13.9 | 0.51 | 0.75% | 0.023 |
| 50% | × 0.25 | 44.1 [42.4–44.5] | 8.6 [8.6–8.7] | 99% | 14.2 | 0.51 | 0.49% | 0.012 |

- **The noisier the drive, the more units start with a pause, and the slower the others start.**
  With a quarter of the noise the share is that of the people, and the start at 30% (9.1 Hz) is
  inside their range.
- **The same noise sets the variability of the plateau.** With half of it, the CV of the torque falls
  by a quarter, and that of the intervals by half. A11 as published reproduces the variability of the
  force of the tibialis anterior (sections 23 and 26), and in the triceps surae the intervals of
  ReMoto are already more regular than those of the people (section 11). So a quieter tract would trade those rows for this
  one.

**The rise of the command.** The trapezoid with half its `WIDTH` rises at 10% MVC a second instead of
5%. The start is 9.2 Hz [8.6–9.4] at 30%, with 97% of the units measured, and 8.5 Hz [8.3–9.4] at
50%, with 91%. The plateau rate (13.3 and 14.6 Hz) and the CV of the intervals (0.052 and 0.043)
stay those of A11. A unit that crosses its threshold faster spends less time firing on the
fluctuations. But the people rise at 5% MVC a second, as A11 does (the protocol read from their
force in issue #94): the rise is theirs, not a parameter of the model.

**The units alone.** The same S units as in section 15.1, with a current in the soma.
- **The same ramp in nA a second for every unit** (hypothesis 2 of section 15.1). From 0.9 of the
  rheobase at 0.25 nA/s, the units 1 to 250 start at 7.7 to 9.7 Hz, against 7.8 to 11.0 Hz at 0.05
  rheobase a second. The rise along the pool falls from 3.2 to 2.0 Hz; it does not vanish.
- **A noise in the current** (hypothesis 1). An Ornstein–Uhlenbeck current, time constant 5 ms,
  added to a ramp of 0.05 rheobase a second from 0.5 of the rheobase, 15 noise seeds. With a
  standard deviation of 0.05 rheobase or 0.25 nA, 3 to 13 of the 15 seeds have no pause in their
  first three intervals, and those start at 5.8 to 9.1 Hz (the median of each unit); with 0.1
  rheobase, 2 of 15 or fewer.

**What none of them does.** In no variant does a later unit start faster. By bins of 50 S units,
the start stays within 0.3 Hz with a quarter of the noise (8.8 to 9.1 Hz at 30%, 8.4 to 8.7 Hz at
50%) and with the fast rise (8.9 to 9.1 Hz and 8.4 to 8.6 Hz, units 1 to 200). In all of them the
start in the window falls from 30% to 50%: 9.1 to 8.6 Hz with a quarter of the noise, 9.2 to 8.5
Hz with the fast rise, 8.3 to 7.6 Hz with the best `gKQ`. In the people it rises, from 9.9 to 14.3
Hz.

**The levels with the choice of issue #159.** A11 with the keys of A19 (`tractSizeWeight` 1.75 for
the tibialis anterior and its twitch tensions, the 674 N), its levels calibrated again: the method of
issue #94, run by issue #159 with the maximal contraction of A19 (Poisson at 400 spikes/s, 26.49 N·m,
seeds 1 to 3), gives the rate of each level from a grid of constant commands in the gamma process
of the tract (10% 153.0, 30% 231.6, 50% 278.6, 70% 324.2 and 80% 357.7 spikes/s), with the rise,
the plateau and the fall of issue #94. Seeds 1 to 5, step 0.05 ms, engine `...-spm1-xtk1-tsw1`, the
torque in % of 26.49 N·m. A11 is that of section 15; at 10%, 70% and 80% the people are one subject.

| level | rate at recruitment (Hz): people | A11 | keys of A19 | units measured: people | A11 | keys of A19 | plateau rate (Hz): people | A11 | keys of A19 |
|---|---|---|---|---|---|---|---|---|---|
| 10% | 10.2 | 7.9 [7.1–8.2] | 9.8 [9.2–10.1] | 96% | 95% | 99% | 12.4 | 8.6 | 10.9 |
| 30% | 9.9 [8.3–13.2] | 7.3 [7.1–7.6] | 8.5 [8.4–8.8] | 98% | 73% | 92% | 14.2 [12.8–17.4] | 13.4 | 17.7 |
| 50% | 14.3 [9.8–15.4] | 6.9 [6.6–7.6] | 8.1 [7.6–8.2] | 98% | 64% | 81% | 18.4 [15.9–21.7] | 14.4 | 16.9 |
| 70% | 13.7 | 6.7 [6.2–7.0] | 7.6 [7.5–7.8] | 99% | 54% | 73% | 22.0 | 16.7 | 21.1 |
| 80% | 16.8 | 7.2 [6.6–7.4] | 7.7 [7.0–8.6] | 97% | 51% | 74% | 27.0 | 17.3 | 24.4 |

- **The start rises at every level, and more units start without a pause**, but from 30% on it stays
  1.3 to 9.1 Hz below the people, and it still falls with the level: from 9.8 Hz at 10% to 7.6 and
  7.7 Hz at 70 and 80%.
- **The plateau rate comes near the people from 50 to 80%** (1.5, 0.9 and 2.6 Hz below them,
  against 4.0, 5.4 and 9.7 Hz in A11), but at 30% it goes above every subject (17.7 Hz, against 12.8
  to 17.4), and so does the rate–force slope (0.75, against 0.27 to 0.68).

**Why issue #160 makes no correction.**
- **`gKQ` cannot do it under the ceiling of issue #159.** It moves the start, the plateau rate and
  the maximal rate together, and at 50% it gains under 1 Hz. The best point (`BETA` × 1.75, `GMAX`
  × 5) is described here and is not an option.
- **The noise of the tract and the rise of the command move the start, but they are not free.** The
  noise also sets the variability of the force, which reproduces; the rise is that of the people.
- **What the people show, and no variant gives,** is a unit that fires steadily from its first
  spikes, at a rate that grows with its threshold. A hypothesis, not tested: the units of the people
  start on a persistent inward current, which turns on at recruitment and carries the unit past the
  stretch of sparse spikes. The dendritic one is off in A11 and A13 (`gammaCa` 0), and ΔF, its trace
  in pairs of units, is −0.08 spikes/s in A13 against 4.23 in the people (section 17). Issue #162
  takes it up, and with it the correction of the rate at recruitment.

**What this does not show.** Except in the levels with the choice of issue #159, the levels are in
% of the maximal torque of A11, from before issue #159. The variants were not calibrated to the level, so the window holds other units in each, and
the noisier tract reaches more torque. The CV of the torque is not the measure of sections 23 and 26.
The units alone are driven by a current, not by synapses, and their noise is not that of the tract.
The fast rise was not compared with any data. The 10, 70 and 80% levels, the triceps surae and A13
were not run with these variants.

### 15.3 The rate–force slope of the triceps surae, and a stronger afterhyperpolarization

**What is asked (issue #161).** In the soleus and the medial gastrocnemius of A12 the units start
at the rate of the people, but their rate rises with the force about twice as steeply in the soleus
and 1.3 to 1.9 times in the medial gastrocnemius, and on the plateau they fire above every subject
(section 15). Hypothesis (a) of section 15 puts it on the afterhyperpolarization, the same in the
four pools of configuration 24. This section measures what sets that slope, in an S unit alone and
in the pool, and proposes a `gKQ` of its own for the triceps surae under a ceiling: at the maximal
contraction the S units should fire no faster than the soleus of people, 19.9 ± 7.3 Hz (Kallio et
al., 2013, section 23.8), about 17 to 23 Hz. Section 23.8 changes the maximal contraction that
defines the levels in % MVC, so the levels are calibrated again with the keys of its clone, A21.

**An S unit alone.** `TricepsGkqSurveyTest` (`-Dremoto.triceps.gkq.survey=FILE`) builds the S units
1, 125 and 250 of A11 as `RecruitmentRateSurveyTest` does (section 15.1). The rows of `NEURON_TYPE`
and `MARKOV_TYPE` of the soleus and the gastrocnemii are those of the tibialis anterior, so these
stand for the first, the middle and the last S unit of each. The `BETA` and the `GMAX` of `gKQ` are
scaled in the S, FR and FF rows. The start is the rate at recruitment on a ramp of 0.05 rheobase a
second, as in section 15.1. The steady rate is read at 1.2, 2 and 3 times the rheobase, and the slope
is the rise of that rate from 1.2 to 2 times the rheobase. The unit 125:

| `gKQ` | start (Hz) | at 1.2 × the rheobase (Hz) | at 2 × (Hz) | at 3 × (Hz) | slope (Hz per rheobase) |
|---|---:|---:|---:|---:|---:|
| configuration 24 | 9.4 | 17.4 | 31.4 | 46.0 | 17.5 |
| `GMAX` × 2 | 8.6 | 14.6 | 24.0 | 32.3 | 11.7 |
| `GMAX` × 4 | 7.9 | 12.7 | 19.4 | 24.6 | 8.3 |
| `GMAX` × 6 | 7.6 | 11.8 | 17.3 | 21.5 | 7.0 |
| `BETA` × 0.75 | 7.5 | 13.4 | 24.1 | 35.1 | 13.3 |
| `BETA` × 0.5 | 5.4 | 9.2 | 16.5 | 24.0 | 9.1 |
| `BETA` × 0.75, `GMAX` × 4 | 6.3 | 9.8 | 14.8 | 18.7 | 6.3 |

- **The `GMAX` sets the slope, and moves the start little.** Four times the `GMAX` halves the slope
  and lowers the start by 1.5 Hz; six times, 0.40 of the slope and 1.8 Hz. It lowers the rate more
  the stronger the drive: at 3 times the rheobase, 0.53 and 0.47 of the rate. The units 1 and 250
  move alike: with six times the `GMAX` they start at 6.3 and 8.9 Hz, against 7.8 and 11.0 Hz.
- **The `BETA` scales the whole curve.** Half the `BETA` also halves the slope, but it brings every
  rate to 0.52 to 0.58 of the original, the start too (5.4 Hz, 3.9 Hz lower). So hypothesis (a) of
  section 15 holds in the unit alone: a larger conductance lowers the slope and keeps the start; a
  slower closing does not.
- **Along the S units the slope grows**: 13.4, 17.5 and 22.3 Hz per rheobase at the units 1, 125 and
  250. That comes from the size, the threshold and the change of `gKQ` along the pool together
  (section 15.1); they were not held apart here.

**In the pool.** A12 at 10, 30 and 50% of the maximal torque of each variant, seeds 1 to 5, step
0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw1`.
The variants all carry the keys of A21: `tractSizeWeight` 1.75 in the three nuclei and the twitch
tensions scaled to the forces of Arnold et al. (section 23.8). On top of those keys, the `GMAX` of the
`gKQ-S`, `gKQ-FR` and `gKQ-FF` rows of the soleus and of both gastrocnemii is as in configuration 24,
4 times it or 6 times it; the `BETA` does not change. Each variant calibrates its levels again by the
method of issue #94, as section 15.2 did with the keys of A19:
- the maximal contraction is the tract in a Poisson process at 300 spikes/s, the command of A21,
  seeds 1 to 3, the torque from 2 to 5 s of 5 s;
- a grid of constant commands in the gamma process of the tract gives the rate of each level;
- the trapezoid of A12 rises to that rate from the base of 40 spikes/s.

The measures are those of section 15, at the thresholds of the people, with the torque in % of the
maximal torque of the variant. A12 as published is that of section 15, its levels in % of 180.7 N·m.
At the maximal contraction, the rates are those of A21 with the same `gKQ` at 300 spikes/s, from 1.5
to 2.5 s of 2.5 s (the measure of section 23.8).

| `gKQ` of the triceps surae | maximal torque (N·m) | S; FR; FF units at the maximal contraction (Hz) | rate of the tract at 10, 30 and 50% (spikes/s) |
|---|---|---|---|
| A12 as published (its tract, 250 spikes/s) | 180.7 | the FF units silent (section 23.6) | 86.4, 117.9, 143.8 |
| configuration 24, the keys of A21 | 219.6 | 36 to 37; 37 to 39; 39 to 43 | 99.7, 145.2, 178.6 |
| `GMAX` × 4 | 203.9 | 21; 24 to 25; 26.5 to 28 | 99.5, 144.3, 177.6 |
| `GMAX` × 6 | 198.3 | 19; 22 to 23; 24 to 25 | 99.3, 144.0, 177.3 |

The torques are the mean of seeds 1 to 3. The rates are the median of each type, the range over the
three nuclei: seeds 1 to 3 with the `gKQ` of configuration 24 (section 23.8) and with six times the
`GMAX`, seed 1 with four times. The plateau reached 9.6 to 10.1%, 29.1 to 30.4% and 48.9 to 50.2% of
the maximal torque of each variant.

| muscle, level | variant | rate at recruitment (Hz) | plateau rate (Hz) | rate–force slope (Hz per % MVC) |
|---|---|---|---|---|
| SOL 10% | people | 6.0 [5.1–6.0] | 6.9 [5.6–8.6] | 0.46 [0.13–0.68] |
| SOL 10% | A12 as published | 6.8 [6.7–7.2] | 11.8 [11.6–12.2] | 1.09 [1.06–1.20] |
| SOL 10% | keys of A21 | 7.4 [7.2–7.6] | 14.0 [13.8–14.1] | 1.41 [1.20–1.42] |
| SOL 10% | `GMAX` × 4 | 6.6 [6.5–6.7] | 10.6 [10.5–10.6] | 0.85 [0.78–0.90] |
| SOL 10% | `GMAX` × 6 | 6.3 [6.2–6.6] | 9.8 [9.7–9.9] | 0.78 [0.68–0.82] |
| SOL 30% | people | 7.2 [6.7–7.9] | 7.6 [7.2–9.6] | 0.28 [0.19–0.38] |
| SOL 30% | A12 as published | 8.0 [7.9–8.2] | 13.6 [13.4–13.8] | 0.61 [0.57–0.67] |
| SOL 30% | keys of A21 | 8.9 [8.7–9.1] | 16.1 [16.0–16.5] | 0.71 [0.68–0.74] |
| SOL 30% | `GMAX` × 4 | 7.8 [7.6–7.9] | 12.1 [12.0–12.2] | 0.45 [0.42–0.47] |
| SOL 30% | `GMAX` × 6 | 7.5 [7.3–7.6] | 11.2 [11.2–11.4] | 0.40 [0.39–0.42] |
| SOL 50% | people | 8.3 [5.0–8.6] | 9.9 [7.9–10.0] | 0.21 [0.15–0.45] |
| SOL 50% | A12 as published | 9.0 [8.7–9.2] | 14.5 [14.2–14.8] | 0.46 [0.45–0.49] |
| SOL 50% | keys of A21 | 9.7 [9.5–9.8] | 16.3 [16.0–16.5] | 0.51 [0.50–0.53] |
| SOL 50% | `GMAX` × 4 | 8.5 [8.4–8.6] | 12.4 [12.4–12.6] | 0.32 [0.31–0.34] |
| SOL 50% | `GMAX` × 6 | 8.2 [7.9–8.3] | 11.6 [11.5–11.8] | 0.29 [0.29–0.32] |
| GM 10% | people | 6.0 [5.7–7.5] | 8.6 [8.0–9.2] | 0.59 [0.45–0.88] |
| GM 10% | A12 as published | 7.0 [6.8–7.1] | 11.5 [11.2–11.5] | 1.09 [1.01–1.27] |
| GM 10% | keys of A21 | 7.5 [7.3–7.7] | 13.9 [12.8–14.1] | 1.37 [1.19–1.47] |
| GM 10% | `GMAX` × 4 | 6.7 [6.5–6.8] | 10.4 [9.9–10.5] | 0.85 [0.70–0.94] |
| GM 10% | `GMAX` × 6 | 6.3 [6.3–6.6] | 9.7 [9.5–9.8] | 0.83 [0.70–0.87] |
| GM 30% | people | 7.7 [6.4–9.0] | 10.5 [9.7–11.9] | 0.35 [0.26–0.45] |
| GM 30% | A12 as published | 8.4 [7.6–8.6] | 13.9 [13.9–14.5] | 0.59 [0.55–0.64] |
| GM 30% | keys of A21 | 8.9 [8.7–8.9] | 16.6 [16.5–16.7] | 0.69 [0.67–0.70] |
| GM 30% | `GMAX` × 4 | 7.9 [7.6–8.0] | 12.3 [12.2–12.4] | 0.43 [0.40–0.46] |
| GM 30% | `GMAX` × 6 | 7.4 [7.3–7.6] | 11.4 [11.4–11.5] | 0.38 [0.36–0.42] |
| GM 50% | people | 9.3 [7.0–10.0] | 13.5 [11.1–14.6] | 0.33 [0.22–0.34] |
| GM 50% | A12 as published | 9.1 [8.8–9.3] | 15.9 [15.8–16.2] | 0.43 [0.40–0.46] |
| GM 50% | keys of A21 | 9.8 [9.5–10.0] | 17.9 [17.0–18.2] | 0.50 [0.48–0.52] |
| GM 50% | `GMAX` × 4 | 8.5 [8.3–8.8] | 13.4 [13.4–13.5] | 0.32 [0.27–0.33] |
| GM 50% | `GMAX` × 6 | 8.2 [7.9–8.5] | 12.5 [12.3–12.6] | 0.28 [0.28–0.31] |

- **The keys of A21 alone make it worse.** The slope rises 1.1 to 1.3 times and the plateau rate 1.8
  to 2.7 Hz. The levels are fractions of a larger maximum (219.6 N·m, against 180.7), and each S unit
  gives less force (its twitch 0.45 to 0.79 times that of A12), so the same level takes a faster tract
  (99.7 to 178.6 spikes/s, against 86.4 to 143.8). That the slope in Hz per % MVC follows the force of
  each unit against the maximum is a reading of these numbers; it was not tested apart.
- **In the medial gastrocnemius six times the `GMAX` gives the people.** The start, the slope and the
  plateau rate are inside the range of the people at every level, except the plateau at 10% (9.7
  Hz, 0.5 Hz above every subject).
- **In the soleus it halves the gap, and no more.** The start is inside the people at 30 and 50% and
  0.3 Hz above them at 10%; the slope is inside them at 50% and 0.02 to 0.10 above them at 30 and 10%.
  But the plateau rate stays 1.2 to 1.6 Hz above every subject, against 3.2 to 4.5 Hz in A12.
- **The ceiling holds.** With six times the `GMAX` the S units fire at 19 Hz at the maximal
  contraction (seeds 1 to 3), and the FR and FF units at 22 to 25 Hz.

**Why not more.** From four to six times the `GMAX`, the unit alone loses 1.3 Hz per rheobase of
slope and 3.1 Hz of its rate at 3 times the rheobase. In the pool the plateau of the soleus loses 0.8
to 0.9 Hz, and the S units at the maximal contraction 2 Hz. Larger factors were not run. The `GMAX`
brings the plateau down together with the maximal rate. A slower
closing, `BETA` × 0.75 with four times the `GMAX`, gives a lower plateau. But it takes the rate at 3
times the rheobase from 24.6 to 18.7 Hz. By that ratio, the S units at the maximal contraction would
fire at about 16 Hz, under the ceiling. That is an estimate; it was not run in the pool. So none of
the values run reaches the plateau of the soleus of people under the ceiling. In the people the
soleus raises its rate by 0.4 to 1.6 Hz from recruitment to the plateau (the medians of the table);
with six times the `GMAX`, ReMoto raises it by 3.4 to 3.7 Hz.

**The clone** `recruitment-triceps-trapezoid-calibrated` (A22) is A12 with the keys of A21 and six
times the `GMAX` of `gKQ` in the three nuclei, its trapezoid rising to 144.0 spikes/s, 30% of 198.3
N·m. The 10 and 50% of the table are the same scenario rising to 99.3 and 177.3 spikes/s. The factor
is the larger of the two run, and the closer to the people in every measure; no measurement of the
motoneurons of the triceps surae gives it. The tibialis anterior keeps its `gKQ` (section 15.2).

**The step.** A22 at 10, 30 and 50%, seeds 1 to 3, run again with a step of 0.025 ms and the same
command. Paired by seed, the start moves by −0.30 to 0.36 Hz, the plateau rate by −0.28 to 0.17 Hz
and the slope by −0.05 to 0.06 Hz per % MVC, within the spread between seeds; the medians of the
three seeds move by 0.19 Hz, 0.09 Hz and 0.04 at most. The share of the units measured at 10% moves
by 0.06 to 0.07, down in the soleus and up in the medial gastrocnemius. No conclusion of this section
changes.

**What this does not show.** One `gKQ` for the three nuclei: the soleus may need one of its own, and
the lateral gastrocnemius, with 1 or 2 subjects in these windows, was not compared. The ceiling is the
soleus of people at the MVC (8 units of 5 men); the gastrocnemii of people at the MVC were not
compared. The thresholds, a fifth of the level in A12 (section 15), were not compared again. The
afferents are off, as in A12. The tract was not varied in the triceps surae; in the tibialis anterior
its noise moves the start more than the slope (section 15.2). The maximal torque of the clone is
still above that of people (section 23.8). Sections 11, 21 and 23.5 keep A12 and its levels. No
default of the model changes: A12 and A21 keep the `gKQ` of configuration 24.

## 16. Which parameter of a neuropathy each exam of the ankle sees

**What is asked (issue #131), before parameters are inferred from exams (issue #112).** Which
parameter of a disease moves which measure of the exams of the ankle, over the whole range of all of
them at once, and which parameter no measure sees: a measure that does not move with a parameter
cannot tell its value. The method is a global sensitivity analysis: the screening of Morris (1991)
and the variance-based indices of Sobol, from `pyremoto.sensitivity` (numpy only), on runs of
`remoto sweep --design` (issue #121). `python/examples/disease_sensitivity.py` regenerates every
number below.

- **The exams**, two scenarios built from `projectfr-h-reflex-m-wave`. `cmap`: a supramaximal pulse
  (25 mA, 1 ms) at 5 ms on the posterior tibial and on the common peroneal nerve, with the
  motoneurons of the tibialis anterior switched on, 70 ms: the M wave of the soleus and that of the
  tibialis anterior. `h`: the H reflex of the soleus alone, 20 mA on the posterior tibial nerve,
  above the threshold of every Ia afferent, with the thresholds of the motor axons of the soleus
  raised to 1000 mA, 200 ms. In ReMoto the threshold of the reflex is not below that of the M wave
  (section 14), and with slow axons the M wave would overlap the reflex; here no M wave comes with
  it. Each response is measured from the pulse to the end of the run on `emg-bruto`: `latency`,
  `duration`, `amp` and `area` of the first phase, and `p2p`.
- **The parameters**, each the same in the soleus and in the tibialis anterior:

| Parameter | Range | Source of the range |
|---|---|---|
| `loss`: the fraction of the motoneurons lost, from the largest one (`motoneuronLoss`, issue #80) | 0 to 0.9 | 0 to 100% in the model of loss and collateral reinnervation of Sleutjes et al. (2023, J Neural Eng, doi:10.1088/1741-2552/acfe9d), cut at 90% so that units remain |
| `reinnervation`: the fraction of the fibres of the lost units that the others adopt (issue #91) | 0 to 1 | the same |
| `velocity_mean` and `velocity_sd`: the truncated Gaussian of the velocities of the motor axons (issue #86), truncated at 5 and 53 m/s | 13 to 48.5 m/s; 3.3 to 7.5 m/s | from the healthy subject to the slowest of the three of the `aidp-*` scenarios (Cardoso de Oliveira, Watanabe and Kohn, 2022) |
| `block`: the fraction of the axons that remain that is blocked, from the slowest one | 0 to 0.65 | the subject with the block (`aidp-*-s2`) of the same study |

  The block is counted over the axons that remain, as an exam sees it, and the run gets
  `axonConductionBlock` = `block` × (1 − `loss`). The block of the scenario counts over the whole pool
  from the slowest axon, which is that of the smallest unit, and the loss takes the largest units, so
  over the whole pool a loss and a block that together reach 1 leave no unit: with both over the
  whole pool, 48 of the 120 runs of a first screening of Morris had no response.
- **The seed** is a factor of the Sobol design, drawn from 1 to 1,000,000, so its total index is
  the share of the variance that comes from the draws of the run.
- **The runs.** Morris: 20 trajectories of 6 runs on a grid of 4 levels, seeds 1 to 20. Sobol:
  n = 256 rows in each of the two matrices, 6 factors with the seed, 2,048 runs per exam, drawn
  pseudo-randomly from the seed 131; intervals from 1,000 bootstrap resamples. Step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from
  `f59877e8`. Every run had a response. Across the runs the latency of the M wave of the soleus went
  from 4.95 to 14.80 ms (5th to 95th percentile) and its amplitude from 0.88 to 6.54 mV; the latency
  of the H reflex from 27.8 to 66.2 ms.

**The total Sobol indices**: the share of the variance of the measure in which the parameter takes
part, alone or with others, with the 95% interval.

| Measure | loss | reinnervation | velocity mean | velocity sd | block | seed |
|---|---|---|---|---|---|---|
| M wave, soleus: latency | 0.23 [0.17, 0.30] | 0.00 [0.00, 0.00] | 0.88 [0.73, 1.04] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| M wave, soleus: duration | 0.32 [0.19, 0.50] | 0.00 [0.00, 0.00] | 0.78 [0.55, 1.09] | 0.05 [0.03, 0.08] | 0.06 [0.04, 0.09] | 0.00 [0.00, 0.00] |
| M wave, soleus: amp | 0.17 [0.13, 0.22] | 0.65 [0.53, 0.79] | 0.32 [0.25, 0.39] | 0.03 [0.02, 0.04] | 0.06 [0.04, 0.08] | 0.00 [0.00, 0.00] |
| M wave, soleus: area | 0.16 [0.13, 0.21] | 0.79 [0.66, 0.94] | 0.14 [0.11, 0.18] | 0.01 [0.01, 0.02] | 0.10 [0.08, 0.13] | 0.00 [0.00, 0.00] |
| M wave, soleus: p2p | 0.17 [0.13, 0.21] | 0.68 [0.56, 0.81] | 0.28 [0.22, 0.35] | 0.02 [0.02, 0.03] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: latency | 0.22 [0.16, 0.29] | 0.00 [0.00, 0.00] | 0.89 [0.74, 1.05] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: duration | 0.49 [0.34, 0.67] | 0.00 [0.00, 0.00] | 0.68 [0.48, 0.89] | 0.06 [0.04, 0.10] | 0.06 [0.04, 0.08] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: amp | 0.24 [0.19, 0.30] | 0.76 [0.63, 0.90] | 0.23 [0.18, 0.28] | 0.02 [0.01, 0.02] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: area | 0.22 [0.17, 0.28] | 0.88 [0.74, 1.04] | 0.08 [0.06, 0.11] | 0.01 [0.00, 0.01] | 0.10 [0.08, 0.13] | 0.00 [0.00, 0.00] |
| M wave, tibialis anterior: p2p | 0.23 [0.17, 0.31] | 0.82 [0.67, 0.98] | 0.19 [0.15, 0.24] | 0.01 [0.01, 0.02] | 0.07 [0.05, 0.09] | 0.00 [0.00, 0.00] |
| H reflex, soleus: latency | 0.22 [0.15, 0.29] | 0.00 [0.00, 0.00] | 0.89 [0.74, 1.06] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] | 0.00 [0.00, 0.00] |
| H reflex, soleus: duration | 0.70 [0.55, 0.87] | 0.00 [0.00, 0.00] | 0.86 [0.71, 1.05] | 0.31 [0.22, 0.44] | 0.06 [0.04, 0.09] | 0.05 [0.00, 0.12] |
| H reflex, soleus: amp | 0.17 [0.13, 0.22] | 0.46 [0.35, 0.58] | 0.58 [0.47, 0.71] | 0.08 [0.06, 0.11] | 0.01 [0.00, 0.01] | 0.00 [0.00, 0.00] |
| H reflex, soleus: area | 0.15 [0.11, 0.19] | 0.55 [0.43, 0.67] | 0.54 [0.43, 0.67] | 0.06 [0.04, 0.10] | 0.03 [0.02, 0.04] | 0.00 [0.00, 0.00] |
| H reflex, soleus: p2p | 0.15 [0.12, 0.19] | 0.50 [0.38, 0.63] | 0.57 [0.46, 0.70] | 0.07 [0.05, 0.09] | 0.02 [0.01, 0.03] | 0.00 [0.00, 0.00] |

**What each measure sees.** The screening of Morris ranks the parameters in the same order (the mean
absolute elementary effect over the whole range: in the M wave of the soleus, 4.3 mV of amplitude
for the reinnervation, 2.4 for the mean velocity, 2.2 for the loss, 0.9 for the block and 0.4 for the
spread of the velocities).

1. **The latencies** of the three responses see the mean velocity (0.88 and 0.89) and the loss (0.22
   and 0.23), which takes the largest units, whose axons are the fastest. The sum above 1 is an
   interaction: how much the loss delays the response depends on how slow the axons that remain are.
   The reinnervation does not move them at all (its runs give the same latency to the last digit),
   nor does the block (0.00: it takes the slowest axons, and the latency is that of the fastest; at
   most 0.10 ms).
2. **The size of the M waves** (amplitude, area, peak to peak) sees the reinnervation first (0.65 to
   0.88), then the loss (0.16 to 0.24) and the mean velocity (0.08 to 0.32: slower and more
   dispersed potentials cancel each other in part). The block weighs little (0.06 to 0.10), because
   the axons it blocks first are those of the smallest units, whose potentials are the smallest.
   **The size of the H reflex** sees the reinnervation and the mean velocity about equally (0.46 to
   0.58), the loss less (0.15 to 0.17), and the block hardly (0.01 to 0.03).
3. **The durations** see the mean velocity and the loss. The duration of the H reflex is the only
   measure that sees the spread of the velocities (0.31 [0.22, 0.44]); elsewhere it stays at 0.08 or
   below.

**What no measure sees.**

- **The seed.** The M waves are the same with any seed, bit for bit: swapping the seed changed none of
  the 256 runs of the design. The H reflex changes with it a little: a total index of 0.00 in all
  but its duration (0.05 [0.00, 0.12]). The noise of a run hides no parameter in these exams, and a
  run per set of parameters is enough to measure them.
- **None of the five parameters is unseen by every measure, but each exam is blind to some.** The
  reinnervation is unseen by every latency and duration (exactly), the block by every latency, and
  the spread of the velocities by everything but the duration of the H reflex. The block is the
  weakest of the five: at most 0.10 in any measure, in the area of the M waves, where the
  reinnervation weighs about eight times more. With these exams, an inference (issue
  #112) can expect the mean velocity from the latencies and the reinnervation from the size of the
  responses, but will have little to say about the block and the spread of the velocities.

**What this does not show.**

- **The first-order indices are not precise at n = 256.** For the latencies and the durations, the
  interval of the first-order index of the mean velocity spans ±0.5 to ±1 and its estimate passes 1:
  the estimator of Saltelli et al. (2010) against measures with a long tail (the latency of the H
  reflex reaches 103 ms). `report.md` gives them with their intervals; the reading above rests on
  the total indices (Jansen, 1999), whose intervals are within ±0.3.
- **The block of ReMoto is along the whole axon**, not at a site, so a distal and a proximal pulse see
  the same block, and the comparison that defines a conduction block in an exam (the amplitude lost
  between the two) cannot be made. Here the block only appears as the loss of the smallest units.
- The Ia afferents keep their velocities, as in the `aidp-*` scenarios; slower afferents would delay
  the H reflex too. The reflex is that of the full Ia volley, without M wave or collision, and not
  the largest reflex of a recruitment curve. The F wave did not exist in ReMoto when this was run (it
  is an option since issue #125, section 20).
- The ranges of the velocities and of the block come from three subjects, and those of the loss and
  of the reinnervation from a model, not from patients. The sampling is pseudo-random, not a
  quasi-random sequence, which would give the same precision with fewer runs.

## 17. ΔF in a triangular contraction of the tibialis anterior

**What is compared (issue #96).** ΔF is the paired-unit estimate of the persistent inward currents
(Gorassini et al., 2002, doi:10.1152/jn.00024.2001): in a contraction whose force rises and falls in
a triangle, the smoothed rate of a low-threshold control unit when a higher-threshold test unit is
recruited minus its rate when the test unit is derecruited. A unit whose currents hold it on leaves
at a lower input than the one that brought it in, and ΔF is positive.

- **The people**: the young adults of the open dataset OSF 3maut (`datasets/osf-3maut.md`), the
  tibialis anterior in triangular dorsiflexions to 20% MVC: 29 participants, 663 units, 244 with a
  ΔF. Their ΔF comes from the pipeline of the authors, whose criteria of pairing were not read (the
  methods are in a preprint not read beyond its abstract): the dataset holds the values of each
  unit, not its spikes, so `delta_f` cannot be run on it.
  `python/examples/persistent_inward_currents.py people` summarises those values from the published
  file, with the reader of `pyremoto.datasets`.
- **ReMoto**, the public scenario A13 (`delta-f-ta-triangle`): the 350 motoneurons of the tibialis
  anterior and the tract of A11, its rate following a series through the calibration of A11 so that
  the torque rises to 20% of the maximal torque of the model (18.97 N·m) in 10 s and comes back down
  in 10 s, after 1 s of rest. Seeds 1 to 5, as stored otherwise (`remoto sweep --design` with a
  column `seed`), step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`. A seed draws
  another subject and another trial (section 12).
- **The measure**: `delta_f` of pyremoto with its defaults, the criteria of Orssatto et al. (2021,
  doi:10.1007/s11357-021-00415-3): the rate of each unit with 10 spikes or more smoothed by a
  polynomial of degree 5; a pair counts when the test unit is recruited 1 s or more after the control
  and derecruited before it, the two smoothed rates correlate with r ≥ 0.7 and the control still
  speeds up by more than 0.5 spikes/s after the test unit comes in; the ΔF of a test unit is the mean
  over its pairs. The thresholds are the torque at the first and at the last spike of each unit, in %
  of the maximal torque; the rates, those of the smoothed curve at its ends and at its peak.

| seed | torque peak (% MVT) | units that fire | with ΔF | median ΔF (spikes/s) |
|---|---|---:|---:|---|
| 1 | 19.7 at 11.1 s | 111 | 74 | −0.13 |
| 2 | 20.0 at 11.3 s | 122 | 78 | 0.02 |
| 3 | 21.6 at 11.1 s | 120 | 75 | 0.04 |
| 4 | 19.8 at 11.4 s | 114 | 76 | −0.10 |
| 5 | 19.1 at 11.5 s | 109 | 79 | −0.24 |

In means over 500 ms the torque stays within 2.4 points of the triangle on the way up and 1.9 on
the way down, in the five seeds, and it peaks 0.1 to 0.5 s after the command does (at 11 s).

The five seeds together against the young adults (the median, and in brackets the quartiles, over
the units: 524 units with 10 spikes or more and 382 with a ΔF in ReMoto):

| | ReMoto | young adults of OSF 3maut |
|---|---|---|
| ΔF (spikes/s) | −0.08 [−0.59, 0.43] | 4.23 [3.36, 4.98] |
| ΔF, mean ± SD of the medians of each seed / participant | −0.08 ± 0.12 | 4.24 ± 1.21 |
| recruitment threshold (% MVT) | 4.2 [1.3, 8.9] | 6.4 [2.1, 11.1] |
| derecruitment threshold (% MVT) | 4.5 [2.5, 9.8] | 4.8 [2.9, 8.4] |
| rate at recruitment (spikes/s) | 5.5 [3.2, 7.4] | 8.6 [7.4, 10.2] |
| rate at derecruitment (spikes/s) | 5.1 [2.9, 6.9] | 6.1 [4.9, 7.2] |
| peak rate (spikes/s) | 14.3 [11.8, 16.2] | 15.3 [13.8, 16.9] |
| Pearson's r of ΔF against the recruitment threshold | 0.04 | 0.16 |

- **The default model has no ΔF, and none was expected.** The scenario keeps `gammaCa` at 0, as the
  configurations of the original database do, and with it the pulse membrane has no persistent
  current (section 10). The units leave at the input that brought them in, and the estimate reads
  that: the medians of the seeds stay within a quarter of a spike per second of zero. On two
  synthetic trains without hysteresis the same function gives −0.12 (`python/tests/test_analysis.py`).
- **The derecruitment comes later than the recruitment, in torque.** The median unit leaves at 4.5%
  of the maximal torque and comes in at 4.2%, where in the people it leaves at 4.8% and comes in at
  6.4%. In the model, with no hysteresis in the units, the torque lags the command: it peaks after
  it, and a unit that leaves at the input that recruited it finds a higher torque on the way down. In
  the people the median unit leaves 1.6 points below the force that recruited it; how much of that
  is the persistent currents and how much the lag of the force was not separated.
- **The rates.** The peak rate is within a spike per second of the people. The rate at recruitment
  is 3 spikes/s lower: the units of the model start slower.
- **The criteria of the people are not those of the model.** The young adults of OSF 3maut have
  fewer units with a ΔF per person (8 on average) than a seed of ReMoto (76), because a
  decomposition finds a part of the units and the model gives all of them. The comparison of the
  medians does not depend on that; the spread between participants (1.21) and between seeds (0.12) is
  not of the same thing.

**The ageing variant: with the persistent current turned on, ΔF stays at zero, so less
neuromodulation has nothing to take away.** In OSF 3maut the older adults have a lower ΔF and lower
peak rates than the young: medians over the units of 2.51 [1.57, 3.49] spikes/s in 26 older and
2.49 [1.65, 3.29] in 24 very old participants, against 4.23 [3.36, 4.98] in the 29 young; peak
rates of 13.4 and 13.0 against 15.3 spikes/s. The hypothesis of issue #96 is that less
neuromodulation, here less persistent current, gives that profile. The default model has none to
reduce (`gammaCa` 0), so the test ran the other way: turn the current on and see whether ΔF reaches
the values of the young. The scenario A13, seed 1, with the `gammaCa` row of `MISCELLANEOUS` raised;
`persistentModulation` of the tibialis anterior stays at 1. More current gives more torque for the
same command, so in the first table the rate of the tract was scaled about its base: every point of
`tractSeries` for `DT:CM_flex` set to 62.5 + k·(rate − 62.5) spikes/s, rounded to 0.001, with k
found by the secant method so that the torque peaks within 0.5 points of 20% of the maximal torque
(at most six runs for each `gammaCa`). Measured as above; "outside the triangle" counts, among the
units with 10 spikes or more, those that fire before 1 s and after 21 s, where the command is at its
base.

| `gammaCa` | k | torque peak (% MVT) | units with 10 spikes | outside the triangle: before / after | with ΔF | ΔF, median [Q1, Q3] | peak rate | rate at recruitment |
|---|---|---|---:|---|---:|---|---|---|
| 0 (A13) | 1 | 19.7 | 104 | 0 / 0 | 74 | −0.13 [−0.67, 0.46] | 14.3 | 5.4 |
| 0.1 | 0.835 | 19.8 | 106 | 1 / 0 | 88 | −0.39 [−0.89, 0.29] | 13.9 | 6.4 |
| 0.15 | 0.769 | 20.1 | 109 | 7 / 7 | 82 | 0.01 [−0.47, 0.43] | 13.9 | 6.5 |
| 0.2 | 0.664 | 20.1 | 109 | 13 / 11 | 87 | −0.11 [−0.40, 0.28] | 13.7 | 6.4 |
| 0.25 | 0.591 | 20.4 | 109 | 25 / 22 | 79 | −0.28 [−0.59, 0.33] | 13.7 | 6.4 |

With the command of A13 unchanged (k = 1), the same seed:

| `gammaCa` | torque peak (% MVT) | units with 10 spikes | outside the triangle: before / after | with ΔF | ΔF, median [Q1, Q3] | peak rate |
|---|---|---:|---|---:|---|---|
| 0.1 | 26.5 | 122 | 1 / 3 | 94 | 0.09 [−0.46, 0.48] | 15.4 |
| 0.25 | 40.5 | 157 | 25 / 21 | 111 | −0.22 [−0.64, 0.08] | 16.7 |
| 0.5 | 66.1 | 198 | 106 / 103 | 89 | −0.19 [−0.77, 0.13] | 18.5 |
| 0.75 | 98.1 | 240 | 168 / 155 | 63 | −0.22 [−0.49, −0.01] | 20.4 |
| 1 | 114.3 | 254 | 224 / 204 | 27 | −0.10 [−0.37, 0.14] | 23.0 |

The rates in spikes/s, medians over the units.

- **With the torque at 20%, ΔF stays within 0.4 spikes/s of zero at every `gammaCa` from 0 to
  0.25**, as in the default, and below the older adults. The peak rate falls from 14.3 to 13.7–13.9
  spikes/s; the rate at recruitment rises by about one spike per second, still two below the young.
- **With the current on, the base of the command recruits units by itself.** At the base of 62.5
  spikes/s, where the default pool is silent, units fire before the triangle starts and go on firing
  after it ends: 1 at 0.1, 7 at 0.15, 13 at 0.2, 25 at 0.25, 106 of 198 at 0.5, 224 of 254 at 1. Scaling the command keeps its
  base, so it does not change this: at 0.5 with k = 0.3 the torque peaks at 27.5%, 100 of 133 units
  fire after the triangle, and 18 have a ΔF. The paired-unit estimate cannot use these units, since
  a test unit has to be derecruited before its control.
- **So the hypothesis is not confirmed, and in this form it cannot be tested**: at no `gammaCa`
  where the triangle recruits and derecruits the pool does the model reach a ΔF like that of the
  young, from which less neuromodulation could lead to that of the older adults. One seed per
  condition. In section 10, isolated units of another scenario (`bistability-spasticity`, current
  injected into the soma, `gammaCa` 0.3) show hysteresis once the factor reaches 0.75; the units of
  this scenario were not tested in isolation, and why the pool driven by the tract shows no ΔF was
  not tested either. A hypothesis: the control unit has the same current, so its rate on the way
  down is raised for the same input, which takes away the difference that ΔF measures. Not tried:
  the persistent sodium of the continuous kinetics, which `persistentModulation` also scales
  (section 10), and a command with a lower base. Section 17.1 (issue #162) tests the three, and
  finds why the pool shows no ΔF.

**The clone with the whole pool (A20, issue #160).** `delta-f-ta-triangle-calibrated` is A13 with the
keys of A19 (section 23.7): `tractSizeWeight` 1.75 in the TA and the twitch tensions times 0.5309, so
that the maximal contraction recruits the whole pool at the rates of people. Its maximal torque, in
the protocol of the calibration of A13 (the tract in a Poisson process at 400 spikes/s, the command
of A19, constant commands of 5 s, the torque averaged from 2 to 5 s over seeds 1 to 3), is 26.49 N·m
instead of 18.97. The series of the tract was calibrated again on constant commands in the gamma
process of the tract, every 20 spikes/s from 80 to 300 and every 25 up to 400: 20% of the new maximal
torque takes 197.5 spikes/s, against 141.6. Seeds 1 to 5, the same measures, in % of 26.49 N·m:

| seed | torque peak (% MVT) | units that fire | with ΔF | median ΔF (spikes/s) |
|---|---|---:|---:|---|
| 1 | 19.4 at 11.1 s | 179 | 114 | 0.04 |
| 2 | 20.7 at 11.1 s | 185 | 115 | −0.07 |
| 3 | 19.8 at 11.1 s | 181 | 112 | −0.03 |
| 4 | 19.5 at 11.2 s | 179 | 118 | −0.10 |
| 5 | 19.6 at 11.2 s | 179 | 115 | −0.02 |

In means over 500 ms the torque stays within 1.4 points of the triangle on the way up and 1.3 on the
way down. The five seeds together (846 units with 10 spikes or more, 574 with a ΔF), against A13 and
the young adults of OSF 3maut:

| | the clone | A13 | young adults of OSF 3maut |
|---|---|---|---|
| ΔF (spikes/s) | −0.03 [−0.45, 0.41] | −0.08 [−0.59, 0.43] | 4.23 [3.36, 4.98] |
| ΔF, mean ± SD of the medians of each seed / participant | −0.04 ± 0.05 | −0.08 ± 0.12 | 4.24 ± 1.21 |
| recruitment threshold (% MVT) | 4.0 [1.1, 9.4] | 4.2 [1.3, 8.9] | 6.4 [2.1, 11.1] |
| derecruitment threshold (% MVT) | 4.8 [1.8, 10.2] | 4.5 [2.5, 9.8] | 4.8 [2.9, 8.4] |
| rate at recruitment (spikes/s) | 7.3 [4.8, 9.1] | 5.5 [3.2, 7.4] | 8.6 [7.4, 10.2] |
| rate at derecruitment (spikes/s) | 6.8 [4.8, 8.8] | 5.1 [2.9, 6.9] | 6.1 [4.9, 7.2] |
| peak rate (spikes/s) | 18.9 [16.1, 21.0] | 14.3 [11.8, 16.2] | 15.3 [13.8, 16.9] |

- **ΔF stays at zero.** The clone changes the drive and the force of the units, not their membrane,
  and `gammaCa` is still 0.
- **The rates move up.** Each unit gives 0.531 times the force it gives in A13, and 20% of the
  maximal torque is 5.30 N·m instead of 3.79, so more units fire (179 to 185, against 109 to 122),
  each one faster: the median rate at recruitment comes within 1.3 spikes/s of the young adults, and
  the median peak rate passes theirs by 3.6.

### 17.1 Why the pool shows no ΔF, and what gives it (issue #162)

**The calcium current of the pulse membrane turns on below the threshold of the spike.** In the
pulse membrane (Cisi and Kohn, 2008), the persistent calcium current of the dendrite is started at
every step in which the soma is above `THRESHOLDCA` (at most every 0.05 ms), and its gate rises and
decays with the rates of the `gCaP` rows of `MARKOV_TYPE` (for the TA, α 0.008 and β 0.014 to 0.02
per ms: 50 to 125 ms). In the tables of the TA, `THRESHOLDCA` is 2.5 to 8.5 mV and the
threshold of the spike 12.35 to 20.9 mV, both above rest, so the current turns on at 0.2 to 0.4 of
the threshold of the spike. On a ramp of seconds it can be fully on before the unit fires its first
spike, and still on after the unit fires its last one. It lowers the input that recruits the unit
and the input that derecruits it by the same amount, and leaves no hysteresis. Once it is strong
enough to hold the soma above `THRESHOLDCA` by itself, the unit does not stop at all.

**In isolation.** The control unit 5 and the test units 40, 80, 120, 160 and 200 of A13 (all S),
built by the factory of the engine with the seed of the scenario, step 0.05 ms. A triangular ramp of
current goes 10 s up and 10 s down, to 1.5 times the rheobase of the test unit on the same membrane,
injected into the soma or into the dendrite. ΔF is the rate of the control unit in the 500 ms around
the first and around the last spike of the test unit, as in section 10. The ranges are over the five
test units and the two places of injection. `THRESHOLDCA` "×f" is f times the threshold of the
spike of each unit.

| membrane, `gammaCa` | `THRESHOLDCA` | current at recruitment minus at derecruitment (nA) | ΔF (spikes/s) | units that fire after the ramp |
|---|---|---|---|---|
| pulse, 0 (A13) | tables | −0.28 to −0.03 | −0.2 to 0.2 | 0 of 5 |
| pulse, 0.25 | tables | −0.89 to 0.24 | −1.1 to 1.0 | 0 |
| pulse, 0.5 | tables | −1.43 to 0.11 | −1.1 to 0.7 | 0 |
| pulse, 0.75 | tables | −0.98 to 0.70 | −3.4 to 3.5 | 0 |
| pulse, 1 | tables | −2.53 to 2.69 | −2.7 to 5.8 | 2 |
| pulse, 2 | tables | | | 5 |
| continuous, 0, the persistent sodium times 0 to 2 | tables | −0.07 to 0.18 | −0.4 to 0.7 | 0 |
| continuous, 0.3 | tables | 0.01 to 1.48 | 0.1 to 11.6 | 2 |
| pulse, 1 | ×0.5 | 2.04 to 5.43 | 5.8 to 9.3 | 0 |
| pulse, 0.5 | ×0.75 | 0.56 to 2.36 | 2.2 to 3.6 | 0 |
| pulse, 1 | ×0.75 | 0.92 to 3.24 | 3.2 to 4.3 | 0 |
| pulse, 2 | ×0.75 | 1.53 to 5.15 | 5.0 to 6.8 | 0 |
| pulse, 2 | ×0.9 | 0.76 to 2.64 | 2.3 to 3.4 | 0 |
| pulse, 0.25 to 2 | ×1 | −0.26 to 0.10 | −0.3 to 0.6 | 0 |

- **With the `THRESHOLDCA` of the tables, no `gammaCa` gives a graded hysteresis.** Up to 0.75 the
  units leave within 1.5 nA of the current that brought them in, more often above it than below.
  At 1, two of the five keep firing after the ramp has ended, and from 2 on all of them do.
- **The persistent sodium of the continuous kinetics gives none**, even doubled by
  `persistentModulation`.
- **The hypothesis of section 17 about the control unit is not what takes ΔF away.** The same pairs,
  with the control unit built with `gammaCa` 0, give a ΔF that differs from the one with the
  current by a median of 0.09 spikes/s (within 0.5 in 162 of the 182 pairs where both are
  measured). The control's own current does take part of ΔF away where the test unit has
  hysteresis, by up to 3.7 spikes/s (`THRESHOLDCA` ×0.75 and `gammaCa` 2). But where the test
  unit has none, both controls give zero.
  The zero of section 17 is in the test units.
- **With `THRESHOLDCA` at 0.75 of the threshold of the spike, every test unit has hysteresis**,
  graded with `gammaCa`, and none keeps firing after the ramp. At 0.9 there is less of it. At 1 the
  current hardly turns on: its conductance at the peak of the ramp is 0.001 to 0.005 µS, against
  0.02 to 0.05 µS at 0.75.

**In the pool.** A13 changed in up to three places:
- `gammaCa`;
- `THRESHOLDCA1` and `THRESHOLDCA2` of the TA in `NEURON_TYPE`, set to 0.75 or 0.9 of `THRESHOLD1`
  and `THRESHOLD2`;
- the series of the tract, set to B + k·(rate − 62.5), where B is the base of the command, before and
  after the triangle.

k was found by the secant method so that the torque peaks within 0.5 points of 20% of 18.97 N·m, in
at most seven runs. Step 0.05 ms, the jar of `master` at 729658ac (engine `...-spm1-xtk1-tsw1`, the
same as now), measured as in section 17. One row is one run, seed 1:

| change | B (spikes/s) | k | torque peak (% MVT) | units with 10 spikes | before / after the triangle | with ΔF | ΔF, median [Q1, Q3] | rate at recruitment / at derecruitment / peak |
|---|---|---|---|---:|---|---:|---|---|
| none (A13, section 17) | 62.5 | 1 | 19.7 | 104 | 0 / 0 | 74 | −0.13 [−0.67, 0.46] | 5.4 / 5.2 / 14.3 |
| `gammaCa` 0.25 | 0 | 1.396 | 20.2 | 108 | 0 / 0 | 94 | −0.04 [−0.90, 0.91] | 5.1 / 4.5 / 13.8 |
| continuous kinetics, the persistent sodium ×2, `gammaCa` 0 | 62.5 | 0.726 | 20.0 | 102 | 0 / 0 | 81 | −0.14 [−0.88, 0.69] | 6.2 / 5.8 / 20.4 |
| `THRESHOLDCA` ×0.75, `gammaCa` 1 | 62.5 | 0.394 | 19.8 | 107 | 21 / 62 | 81 | 1.62 [1.32, 2.07] | 11.8 / 9.8 / 14.2 |
| `THRESHOLDCA` ×0.75, `gammaCa` 1 | 0 | 1.190 | 19.8 | 107 | 0 / 0 | 90 | 2.49 [2.20, 2.87] | 11.8 / 9.0 / 14.1 |
| `THRESHOLDCA` ×0.75, `gammaCa` 2 | 0 | 1.160 | 20.2 | 106 | 0 / 0 | 80 | 3.92 [3.70, 4.36] | 15.8 / 11.3 / 17.7 |
| `THRESHOLDCA` ×0.9, `gammaCa` 4 | 0 | 1.465 | 20.4 | 106 | 0 / 0 | 91 | 3.01 [2.48, 3.68] | 16.7 / 13.1 / 19.1 |

The last of those with `THRESHOLDCA` ×0.75 and `gammaCa` 2, at seeds 1 to 5 (k 1.160; 523 units with
10 spikes or more, 410 with a ΔF), against A13 and the young adults of OSF 3maut:

| | `THRESHOLDCA` ×0.75, `gammaCa` 2, B 0 | A13 | young adults of OSF 3maut |
|---|---|---|---|
| ΔF (spikes/s) | 4.07 [3.66, 4.50] | −0.08 [−0.59, 0.43] | 4.23 [3.36, 4.98] |
| ΔF, mean ± SD of the medians of each seed / participant | 4.08 ± 0.12 | −0.08 ± 0.12 | 4.24 ± 1.21 |
| recruitment threshold (% MVT) | 5.4 [1.7, 10.8] | 4.2 [1.3, 8.9] | 6.4 [2.1, 11.1] |
| derecruitment threshold (% MVT) | 7.2 [3.5, 13.7] | 4.5 [2.5, 9.8] | 4.8 [2.9, 8.4] |
| rate at recruitment (spikes/s) | 15.8 [15.2, 16.4] | 5.5 [3.2, 7.4] | 8.6 [7.4, 10.2] |
| rate at derecruitment (spikes/s) | 11.3 [10.7, 12.0] | 5.1 [2.9, 6.9] | 6.1 [4.9, 7.2] |
| peak rate (spikes/s) | 17.6 [16.9, 18.4] | 14.3 [11.8, 16.2] | 15.3 [13.8, 16.9] |

The torque peaks at 18.6 to 21.2% of the maximal torque, 11.4 to 12.3 s into the run. In means over
500 ms it runs up to 7.4 points below the triangle on the way up and up to 11.0 above it on the way
down, where A13 stays within 2.4. At step 0.025 ms (seed 1, the same k) ΔF is 3.03 [2.75, 3.56],
against 3.92 at 0.05 ms. The rate at recruitment is 14.7 there, the peak rate 16.8 and the torque
peak 19.7%. In isolation, halving the step moves ΔF less: 5.1 to 6.3 spikes/s with the current in
the soma and 3.5 to 5.7 in the dendrite, against 5.0 to 6.8 and 5.3 to 6.5.

- **The ΔF of the young comes with the calcium current turning on near the spike.** With
  `THRESHOLDCA` at 0.75 of the threshold of the spike, ΔF grows with `gammaCa`: 2.5 spikes/s at 1
  (the older adults of OSF 3maut have 2.5) and 4.1 at 2 (the young adults, 4.2).
- **The base of the command has to go with it.** At the base of 62.5 spikes/s the current keeps 62
  of the 107 units firing after the triangle and brings 21 in before it. At a base of 0 none do. A
  base of 0 alone, with the `THRESHOLDCA` of the tables, gives no ΔF.
- **The persistent sodium gives none**, in isolation or in the pool, where its peak rate goes to
  20.4 spikes/s.
- **Less neuromodulation, the ageing hypothesis of issue #96.** Halving `gammaCa` (2 to 1, seed 1)
  takes ΔF from 3.9 to 2.5 spikes/s and the peak rate from 17.7 to 14.1. That is the direction of
  the older adults (2.5, and 13.0 to 13.4 against 15.3), with rates that are not theirs.

**Why issue #162 makes no clone of it** (the authors' decision):
- **ΔF does not converge in the step.** It falls from 3.9 to 3.0 spikes/s when the step is halved,
  and a value fitted at 0.05 ms would not hold. Why it depends on the step was not tested.
- **The rates move away from the people.** The current lifts each unit as soon as it is recruited.
  The median unit starts at 15.8 spikes/s, against 8.6, and leaves at 11.3, against 6.1. The peak
  rate passes theirs by 2.3.
- **The torque no longer follows the triangle**, by up to 11 points, with the same series of the
  command. In torque, the unit leaves later than it came in: the derecruitment threshold, 7.2%, is
  above the recruitment threshold, 5.4%, where the people leave at 4.8% and come in at 6.4%. The
  people steer their force onto the target. Here the command is fixed, and it would have to come
  down faster than it went up.
- **`THRESHOLDCA` as a fraction of the threshold of the spike is a value the original tables do not
  give.** Section 3 of `CONSTITUTION.md` leaves such a choice to the authors of the model. The values
  stay here for that decision, and no scenario, default or result changes.

**What this does not show.** One seed for each condition of the pool except the chosen one, which
has five. The secant fits the peak only. `THRESHOLDCA` is scaled per type through the tables, so each
unit draws its own about the merged value (CV 0.01) and the threshold of the spike draws apart from
it. The isolated units are S units of seed 1.

## 18. The parameters of a neuropathy from the exams of the ankle: inference and its recovery test

**What is asked (issue #112).** From the measures of the exam of one person, the parameters of
ReMoto that explain them, with their uncertainty. Before any real exam, the recovery test: on runs
whose parameters are known, with the noise of an exam added, the inference has to give the
parameters back, with intervals that hold the true value as often as they say. The library is
`pyremoto.inference` (numpy only); `python/examples/disease_inference.py` regenerates every number
below.

- **The method**: Bayesian inference with a surrogate of ReMoto, not neural posterior estimation.
  A neural network learns the logarithm of each measure as a function of the parameters, from runs
  of ReMoto. The posterior of an exam is a bank of draws of the prior, reweighted by the likelihood of
  its measures (importance sampling), with a uniform prior over the ranges. The likelihood is normal
  on the logarithm of each measure, with the variance of the exam, log(1 + CV²), plus the square of
  the error of the surrogate on runs it did not train on. Why this one: the surrogate answers in
  milliseconds, its error is measured and enters the likelihood, a measure can enter or leave with
  its noise without training again, and numpy is enough. The libraries of neural posterior
  estimation (`sbi`) need PyTorch. The cost: importance sampling from the prior loses efficiency
  when the posterior is narrow (the effective sample size, below), and it suits few parameters, here
  five.
- **The surrogate**: a multilayer perceptron with two hidden layers of 64 tanh units, the
  parameters scaled to [0, 1] and the logarithms of the measures standardized. It is trained by Adam
  (rate 0.003, weight decay 10⁻⁵) on the whole batch for 4,000 epochs, and keeps the weights of the
  epoch with the least error on the last fifth of the runs, held out.
- **The exams and the parameters** are those of section 16: the M waves of the soleus and of the
  tibialis anterior (`cmap`) and the H reflex of the soleus alone (`h`), and `loss`,
  `reinnervation`, `velocity_mean`, `velocity_sd` and `block` over the same ranges, the block
  counted over the axons that remain.
- **The measures and the noise of the exam.** A measure enters only with the coefficient of
  variation of repeated exams of one person, from a study of test-retest: the between-session-test
  coefficients of Kong, Lesser and Gozani (2009, *Biomed Eng Online* 8:33,
  doi:10.1186/1475-925X-8-33, Table 4). That study had 29 people, 25 with symptoms, two sessions 3
  to 7 days apart, each nerve tested twice in a session, the cursors set by the device, and the
  outliers of categories I and II removed. The noise is multiplicative and log-normal: a measure y
  becomes y·exp(σε), with σ² = log(1 + CV²) and ε standard normal.

| Measure | CV | Source (Kong et al., 2009, Table 4) | Error of the surrogate, held out |
|---|---|---|---|
| M wave, soleus: latency | 0.095 | distal motor latency, tibial nerve | 0.008 |
| M wave, soleus: amplitude | 0.236 | CMAP amplitude, tibial nerve | 0.069 |
| M wave, tibialis anterior: latency | 0.081 | distal motor latency, deep peroneal nerve | 0.011 |
| M wave, tibialis anterior: amplitude | 0.187 | CMAP amplitude, deep peroneal nerve | 0.078 |
| H reflex, soleus: latency | 0.038 | mean F-wave latency, tibial nerve, as a stand-in | 0.006 |

  The error of the surrogate is the root mean square of the error of the logarithm (0.01 is about
  1% of the measure). The latency of the H reflex takes the coefficient of the F wave of the same
  nerve, a late response along the nerve and the cord, because that study has no H reflex. The
  amplitude of the H reflex, the durations and the areas have no coefficient from such a study and
  stay out. The study recorded other muscles with another device, so these are the noise of an exam
  of that kind, not of these responses.
- **The runs.** 2,400 rows drawn from the uniform prior (seed 112), each with a seed of its own from
  1 to 1,000,000, every row in both exams: 4,800 runs, every one with all five measures. The first
  2,000 train the surrogate (1,600 trained on, 400 held out; the weights of the epoch 3,950); the
  other 400 are the test, unseen by the surrogate. Step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from
  `34becbb5`; the healthy scenarios have the SHA-256 `e1f9538d6d8a…` (`cmap`) and `639369224085…`
  (`h`) of `Scenario.to_json`, kept whole in `design.json`. The runs took 2 h 36 min, 8 sweeps at a
  time on 8 logical processors, while another campaign ran on the same machine.
- **The test.** Each of the 400 test runs gets the noise of the exam (seed 112), and its posterior
  comes from a bank of 500,000 draws of the prior (seed 112). For each parameter: the coverage of
  the central intervals of 50, 80, 90 and 95%, the share of the cases whose true value falls in
  them, against the band in which 99% of the coverages of 400 cases fall if the posterior is right
  (binomial, normal approximation); the contraction, 1 − the mean posterior variance over the prior
  variance (Schad, Betancourt and Vasishth, 2021, doi:10.1037/met0000275); and the root mean square
  error of the posterior mean, against that of the mean of the prior. The coverages are a form of
  the simulation-based calibration of Talts et al. (2018, arXiv:1804.06788).

| Parameter | Axis of the roadmap | Coverage 0.5 / 0.8 / 0.9 / 0.95 | Contraction | RMS error (prior) |
|---|---|---|---|---|
| `loss` | loss of motoneurons and reinnervation | 0.527 / 0.777 / 0.885 / 0.953 | 0.36 | 0.20 (0.26) |
| `reinnervation` | loss of motoneurons and reinnervation | 0.495 / 0.800 / 0.897 / 0.945 | 0.60 | 0.18 (0.28) |
| `velocity_mean` | demyelination and conduction block | 0.510 / 0.802 / 0.892 / 0.965 | 0.88 | 3.42 (10.1) m/s |
| `velocity_sd` | demyelination and conduction block | 0.485 / 0.795 / 0.895 / 0.927 | 0.04 | 1.20 (1.21) m/s |
| `block` | demyelination and conduction block | 0.530 / 0.830 / 0.912 / 0.958 | 0.04 | 0.18 (0.18) |

The bands of 99%: 0.436 to 0.564 at 0.5, 0.748 to 0.852 at 0.8, 0.861 to 0.939 at 0.9, 0.922 to
0.978 at 0.95.

**What the test shows.**

1. **The intervals are right for all five parameters**: every coverage is in its band, the closest
   to the edge the 95% one of `velocity_sd` (0.927, against 0.922). With the noise of the exam and
   the error of the surrogate in the likelihood, the posterior is neither too narrow nor too wide, in
   the mean over the prior.
2. **The mean velocity is recovered** (contraction 0.88; an error of 3.4 m/s, against 10.1 for the
   mean of the prior), from the three latencies, whose noise is 4 to 10%.
3. **The reinnervation in part (0.60), the loss less (0.36)**, from the amplitudes, whose noise is
   19 to 24%, and for the loss also from the latencies, since it takes the fastest axons. Both are
   better known when the loss is large: in the 118 cases with a loss of 0.6 or more the contraction
   is 0.51 for the loss and 0.75 for the reinnervation; in the 140 below 0.3, 0.26 and 0.45. The
   reinnervation acts on the fibres of the lost units, and with little loss there is little to
   adopt. In the posterior the two are hardly correlated (a median correlation of −0.07 over the
   400 cases, quartiles −0.24 and 0.08, from a bank of 200,000): the latencies see the loss apart
   from the reinnervation (section 16), and with them the two do not trade off along a line as with
   the amplitude alone (issue #112, comment of 13/12).
4. **The spread of the velocities and the block are not recovered** (contraction 0.04, an error
   equal to that of the prior). Section 16 expected it: the spread moves only the duration of the H
   reflex, and the block at most a tenth of the variance of the area of the M waves, neither of them
   among the measures, and the block weighs little in the amplitude next to its noise. The posterior
   of these two is the prior, and the coverages show that it says so.
5. **The effective sample size** of the posteriors is 15,155 in the median, of 500,000 draws; at
   least 67, in a case with a loss of 0.89 and a reinnervation of 0.03, where the posterior is
   narrow (a standard deviation of 0.03 for the loss) and few draws of the prior fall in it. Two of
   the 400 cases have fewer than 300.

**The check in ReMoto.** For the first 50 cases of the test, one row drawn from each posterior
(seed 112 + the case) was run in ReMoto (seed 1 + the case):

| Measure | surrogate − ReMoto | error held out | ReMoto − observed, in sd of the noise | within 1.645 sd |
|---|---|---|---|---|
| M wave, soleus: latency | 0.008 | 0.008 | 1.06 | 0.84 |
| M wave, soleus: amplitude | 0.091 | 0.069 | 1.01 | 0.92 |
| M wave, tibialis anterior: latency | 0.011 | 0.011 | 0.88 | 0.92 |
| M wave, tibialis anterior: amplitude | 0.128 | 0.078 | 1.15 | 0.86 |
| H reflex, soleus: latency | 0.006 | 0.006 | 1.12 | 0.84 |

The first two columns are root mean squares of the difference of the logarithms; the third, of that
difference over the standard deviation of the noise.

- **The runs of the posterior fall where the noise puts the exam**: 0.88 to 1.15 standard deviations
  of the noise, and 84 to 92% within 1.645 of them, where 90% is expected (with 50 cases, a standard
  error of 4 points).
- **The surrogate errs at these rows as on the held-out runs in the latencies, but more in the
  amplitudes**, and its error depends on the loss. On the held-out runs it is 0.03 to 0.04 with a
  loss below 0.3 and 0.10 to 0.12 with 0.6 or more; at the 50 rows drawn, 0.04 below 0.6 and 0.14
  to 0.20 at 0.6 or more (20 rows), where the units left are few and the amplitudes small. The
  likelihood takes one error per measure, too large with a small loss and too small with a large
  one: with the error of those 20 rows, the standard deviation of the likelihood of the amplitude
  of the tibialis anterior would be 0.27, not 0.20. The coverages do not show it: in the 72 cases
  whose posterior mean of the loss is 0.6 or more, every coverage of the five parameters stays in
  its band (bands of 99% for 72 cases). A surrogate whose error depends on where it is, or more runs
  with a large loss, was not tried.
- **Grouped by the true loss instead**, the intervals of the loss hold it less often when it is 0.6
  or more (0.36 / 0.68 / 0.81 / 0.92 in 118 cases, below the band at 0.5, 0.8 and 0.9) and more
  often below 0.6 (0.60 at 0.5, above its band). The coverage of a posterior is owed given the
  measures, not given the true value, and the prior ends at 0.9, near which the posterior pulls
  toward the middle. How much of it is that and how much the error of the surrogate was not
  separated.

**What this does not show.**

- **It is not yet a person.** In simulated data the person and the model are the same. The
  amplitudes of ReMoto are not calibrated against those of a person, so a real exam would enter as
  ratios to a control (issue #112, comment of 13/12), and the data of #94 and #96 are the next step.
- **The noise is borrowed**: that of another device in other muscles, and for the latency of the H
  reflex that of the F wave.
- **The coverages hold in the mean over the uniform prior**, not for each case; the prior of a
  population of patients would be another one. One test of 400 cases: of 20 coverages against bands
  of 99%, one falling out by chance alone has a probability of about 0.18.
- **The point estimate with Optuna** of the comment of 13/12 was not made; the posterior mean and
  its intervals stand in its place.
- **With more measures** the spread and the block might be recovered (the duration of the H reflex
  sees the spread), but those measures have no coefficient of variation from a study of test-retest.

## 19. Unequal reinnervation: the sizes of the units that stay

**What is asked (issue #122).** With the reinnervation of issue #91 every unit that stays adopts
the same share of the fibers of the lost ones, so the units that stay keep the spread of sizes
they had, scaled by one factor. In motor neuron disease the sprouting is unequal: with a marked
loss the units range from units of normal size to units many times larger (Sleutjes et al., 2023,
section 3.3, citing the studies of the number of motor units in ALS), and units of low voltage
persist late in the disease (Carleton and Brown, 1979, J Neurol Neurosurg Psychiatry 42:42,
doi:10.1136/jnnp.42.1.42, abstract read). Here a rule that gives that, and the sizes it gives.

- **The rule** (`reinnervationRule` = `"neighbors"`) is that of the model of motor unit loss and
  collateral reinnervation of Sleutjes, Stikvoort García, van Doorn, Goedee and van den Berg (2023,
  J Neural Eng 20:056039, doi:10.1088/1741-2552/acfe9d, open access, section 2.4, read in full):
  when a unit degenerates, its potential, times the efficacy of the reinnervation, is added to at
  most eight neighbors drawn at random among the units whose territory overlaps its own by more than
  a cut-off; the eight are ranked from the largest to the smallest and take the weights 0.35, 0.35,
  0.1, 0.1, 0.03, 0.03, 0.02 and 0.02. Against the CMAP scans of 49 patients and 22 controls
  (thenar muscles), the plausible values were a cut-off of 40% and an efficacy of 60 to 70%: with
  80%, the largest unit reached 3.6 mV and 34% of the simulations had one above 2 mV, while units
  above 1 mV, and rarely above 2 mV, are what is recorded. In ReMoto the efficacy is the
  reinnervated fraction (`reinnervation`), each lost unit hands that fraction of its maximum to
  eight units that stay, ranked by their maximum, and the draws come from a generator of the
  subject of their own (`JointFactory.adoptedByNeighbors`).
- **Three choices differ from that model.** Every unit that stays is a neighbor: the units of
  ReMoto have a position but no territory, and in that model a cut-off of 50% or more had a
  negligible effect and 40% restricted the reinnervation only once few units remained (its
  figure 4(a)). The lost units hand out their own fibers at once, where that model loses one unit at
  a time, at random, and a unit that had adopted fibers hands them on, with the efficacy again,
  when it is lost; in ReMoto the loss is a fraction, from the largest unit down (issue #80). And no
  fiber is left unadopted for want of a neighbor, so the fibers adopted in all are those of the
  uniform rule.
- **The uniform rule stays the default.** After a partial denervation of the triceps surae of the
  cat, by section of a root, "all MUs increased in size by the same factor", preserving the shape of
  the distribution of their forces (Rafuse, Gordon and Orozco, 1992, J Neurophysiol 68:1261,
  doi:10.1152/jn.1992.68.4.1261, abstract read): the uniform rule is that of a loss at once; the
  rule of the neighbors, that of a progressive disease.
- **The runs.** The soleus of `projectfr-h-reflex-m-wave` (900 motoneurons, at the positions of its
  table `MU_POSITION`, the same with every seed), a run of 1 ms for the table of its motor units,
  with the seeds of the subject 1 to 5, which draw the neighbors. For each seed, the healthy pool
  and the losses 0.1, 0.25, 0.5, 0.75 and 0.9 with the fractions 0.65 (the middle of the
  plausible efficacy of Sleutjes et al.) and 1, with each rule. Engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`, built from the
  branch of the issue; `python/examples/reinnervation_sizes.py` regenerates the table.
- **The measures**, over the units that stay: the factor of each unit (its twitch over that of the
  same unit in the healthy pool); its size at the skin, the amplitude of its MUAP times its
  attenuation to the skin, over the median size of the healthy pool; the largest unit over the sum
  of the sizes of the units that stay, a stand-in for the largest step of a scan of the M wave over
  its maximum (without the cancellation of phases nor the thresholds of the axons); and the mean size
  over that of the healthy pool.

The mean over the five seeds, the smallest and the largest in brackets where the seeds differ (the
uniform rule draws nothing, and the positions are those of the scenario):

| Loss | Units that stay | Fraction | Rule | Adopted nothing | Factor: smallest / median / largest | Size: median / largest | Smaller than the healthy median | Largest over the sum | Mean size |
|---|---:|---|---|---|---|---|---|---|---|
| 0.1 | 810 | 0.65 | uniform | 0 | 1.35 / 1.35 / 1.35 | 1.21 / 19.4 | 0.42 | 0.010 | 1.17 |
| | | | neighbors | 0.42 [0.41, 0.43] | 1 / 1.14 / 5.2 [4.0, 6.2] | 1.09 / 28.2 [24.3, 34.3] | 0.46 | 0.015 | 1.17 |
| | | 1 | uniform | 0 | 1.54 / 1.54 / 1.54 | 1.38 / 22.1 | 0.39 | 0.010 | 1.33 |
| | | | neighbors | 0.42 [0.41, 0.43] | 1 / 1.22 / 7.4 [5.6, 9.0] | 1.19 / 37.8 [30.7, 47.2] | 0.44 | 0.018 | 1.33 |
| 0.25 | 675 | 0.65 | uniform | 0 | 1.83 / 1.83 / 1.83 | 1.43 / 22.7 | 0.40 | 0.013 | 1.32 |
| | | | neighbors | 0.07 [0.06, 0.09] | 1 / 1.57 / 8.1 [6.2, 10.8] | 1.21 / 34.0 [25.2, 52.2] | 0.44 | 0.019 | 1.31 |
| | | 1 | uniform | 0 | 2.28 / 2.28 / 2.28 | 1.78 / 28.2 | 0.32 | 0.013 | 1.64 |
| | | | neighbors | 0.07 [0.06, 0.09] | 1 / 1.88 / 11.9 [9.0, 16.0] | 1.41 / 47.4 [35.1, 74.8] | 0.40 | 0.022 | 1.63 |
| 0.5 | 450 | 0.65 | uniform | 0 | 3.83 / 3.83 / 3.83 | 1.89 / 27.8 | 0.29 | 0.017 | 1.82 |
| | | | neighbors | 0 | 1.13 / 3.19 / 13.9 [10.8, 18.1] | 1.63 / 39.5 [34.1, 43.8] | 0.36 | 0.025 | 1.78 |
| | | 1 | uniform | 0 | 5.36 / 5.36 / 5.36 | 2.64 / 38.9 | 0.18 | 0.017 | 2.54 |
| | | | neighbors | 0 | 1.19 / 4.37 / 20.9 [16.1, 27.3] | 2.22 / 57.5 [49.3, 64.6] | 0.28 | 0.026 | 2.49 |
| 0.75 | 225 | 0.65 | uniform | 0 | 14.5 / 14.5 / 14.5 | 3.75 / 61.4 | 0.10 | 0.036 | 3.84 |
| | | | neighbors | 0 | 3.6 / 11.2 / 32.0 [29.0, 36.1] | 3.15 / 89.3 [69.3, 100.4] | 0.19 | 0.055 | 3.63 |
| | | 1 | uniform | 0 | 21.7 / 21.7 / 21.7 | 5.64 / 92.2 | 0.08 | 0.036 | 5.76 |
| | | | neighbors | 0 | 5.0 / 16.8 / 48.6 [44.0, 54.9] | 4.70 / 135 [104, 152] | 0.13 | 0.056 | 5.44 |
| 0.9 | 90 | 0.65 | uniform | 0 | 80.3 / 80.3 / 80.3 | 11.2 / 117 | 0.01 | 0.065 | 10.1 |
| | | | neighbors | 0 | 24.1 / 53.7 / 161 [149, 179] | 9.58 / 189 [158, 249] | 0.07 | 0.103 | 10.3 |
| | | 1 | uniform | 0 | 123 / 123 / 123 | 17.1 / 180 | 0 | 0.065 | 15.5 |
| | | | neighbors | 0 | 36.6 / 82.1 / 248 [229, 275] | 14.6 / 290 [242, 382] | 0.02 | 0.103 | 15.8 |

**What the measure shows.**

1. **With a small loss, many units stay as they were and a few grow much.** With 10% lost, 42% of
   the units that stay adopt nothing (factor 1), where every unit grows by 1.35 or 1.54 with the
   uniform rule, and the largest factor is 4 to 9; with 25%, 7% adopt nothing. With half the pool
   lost or more every unit adopts something: each lost unit picks eight, and 450 units lost pick
   each unit that stays eight times on average.
2. **With a large loss the factors spread over an order of magnitude**: from 3.6 to 32 (0.75,
   fraction 0.65) and from 24 to 161 (0.9), around a median below the uniform factor, since the
   largest units take the largest shares. In ReMoto the loss takes the largest units first, so the
   units that stay are the small ones and every factor is large: 14.5 for every unit with the
   uniform rule at 0.75.
3. **Units of low voltage persist longer** (Carleton and Brown, 1979): the share of the units that
   stay smaller at the skin than the median unit of the healthy pool is 0.19 against 0.10 at 0.75
   and 0.07 against 0.01 at 0.9 (fraction 0.65).
4. **The largest unit** is larger: 89 times the median unit of the healthy pool against 61 at 0.75,
   189 against 117 at 0.9 (fraction 0.65), and a share of the sum of the sizes 1.5 times that of the
   uniform rule (0.055 against 0.036, 0.103 against 0.065): larger steps in a scan of the M wave.
   In the thenar muscles of the model of Sleutjes et al., where half the units are below 25 µV, the
   largest simulated unit was 1.8 mV (efficacy 60%) and 2.9 mV (70%), at least 72 and 116 times
   that median; the recorded enlarged units reach 1 mV and rarely 2 mV, 40 and 80 times. With the
   fraction 0.65, ReMoto is in that range at 0.75 with the neighbors (89) and below it with the
   uniform rule (61); at 0.9, at its upper end with the uniform rule (117) and beyond it with the
   neighbors (189).
5. **The mean size is that of the uniform rule** to within 6%, as the fibers adopted are the same
   (in force; at the skin the share of each unit depends on its depth). With the fraction 0.65 and
   75% lost it is 3.6 to 3.8 times the healthy mean; in the thenar muscles of 22 patients with ALS,
   whose number of units was 25% of that of the controls on average (67.1 ± 90.6 against
   263.3 ± 116.8), the mean surface potential was 3.75 times that of the controls
   (352.9 ± 328.4 against 94.1 ± 30.3 µV·ms, an area; Wang and Delwaide, 1998, Electroencephalogr
   Clin Neurophysiol 109:36, doi:10.1016/s0924-980x(97)00071-4, abstract read). That fits the
   efficacy of 60 to 70% of Sleutjes et al., and is a property of the fraction, not of the rule.

**What this does not show.**

- **The distribution of the sizes is compared with a model and with means, not with the units of
  patients.** The human studies that give the sizes unit by unit (Hansen and Ballantyne, 1978;
  Carleton and Brown, 1979; the scans of MScanFit) were not read beyond their abstracts, and the
  comparisons above cross muscles (thenar against soleus), measures (amplitude, area, the size at
  the skin of ReMoto) and conditions (the model loses units at random, ReMoto from the largest).
- **The size at the skin** is the amplitude of the MUAP times the attenuation of the unit, not the
  peak to peak of the potential at an electrode, and ignores the shape of the MUAP.
- **The shape of the reinnervated MUAP** (a longer duration, more phases) is another question,
  left out here: the factor scales the amplitude of the MUAP and its twitch, not its shape.
- **No time**: the sprouting is there at once, with no instability of the new end plates and no
  sequence of losses.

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
soleus (`projectfr-h-reflex-m-wave`) and on the common peroneal nerve for the tibialis anterior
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

- **In the calibrated clone** (`projectfr-h-reflex-m-wave-calibrated`, issue #139). The clone puts
  together the MUAP keys of the `aidp-*` scenarios, with the pools of the tibialis anterior and the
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

## 21. The spectrum of the EMG and the surface MUAPs of the four muscles of the ankle

**What is compared (issue #97).** De Freitas and Kohn (2024, PLOS ONE 19(4):e0302632; data and code
OSF MXTQG, CC BY 4.0, `datasets/defreitas2024.md`) recorded the surface EMG of the soleus (SO), the
medial and the lateral gastrocnemius (MG, LG) and the tibialis anterior (TA) of 20 people in
isometric contractions of 30 s at 5, 10 and 20% MVC, and decomposed the surface MUAPs of two of the
muscles of each, so 10 people per muscle (SO 101, MG 75, LG 69, TA 49). They give the median
frequency (MDF) of the EMG by muscle and level, and the MDF and the duration of the MUAPs. In people
the TA has the lowest MDF of the four at every level, 96.5 to 99.8 Hz against 120.3 to 141.1 Hz, and
the longest MUAPs.

**To replicate it:** `python/examples/ankle_emg_spectrum.py run --out FOLDER`, then `report --out
FOLDER`, runs the 90 runs below with the processing of the study and regenerates both tables, the
values of the people beside those of ReMoto (about 1 h 45 min one at a time on a desktop of 12
threads). `people --out FOLDER --defreitas DIR` measures the people from the published files, with
`pyremoto.datasets.load_defreitas2024`, and checks each value of the people of the tables (about a
minute).

- **The processing of the study, reproduced.** The code the authors published takes one
  periodogram of the whole 30 s with a symmetric Hamming window, without removing the mean, and the
  MDF by `medfreq` of MATLAB between 20 and 1000 Hz, on an EMG already filtered: a zero-phase
  band-pass of 20 to 1000 Hz and zero-phase notches at 60, 180, ..., 900 Hz, whose order and
  quality are given neither in the paper nor in the code. In pyremoto that is `emg_periodogram`
  with `notch_hz=DE_FREITAS_NOTCHES_HZ`, then `median_frequency((20, 1000), centred=True)`. On the
  published recordings it gives the 12 means of the MDF of the EMG to within 0.0005 Hz and the 12
  standard deviations to within 0.002 Hz, apart from that of the MG at 10% (20.428 Hz, printed
  20.248), and
  the mean MDF of the MUAPs of each muscle to within 0.004 Hz (0.0034 Hz in the TA; 0.003 until
  issue #142, which measured them again from the files). The standard deviations of the MDF
  of the MUAPs printed for SO, MG and LG (4.5, 17.6 and 6.1 Hz) are not those of the data (45.6,
  43.0 and 50.8 Hz); the 17.6 of the MG is that of the TA, which the data give. On the first 10 s
  of each recording, the length of the windows of ReMoto below, the means move by −0.8 to +3.2 Hz
  (+3.3 until issue #142; the data give +3.247).
- **The duration of the MUAPs** was measured by hand in the study (14.4, 14.0, 14.8 and 17.0 ms).
  Here it is measured by a threshold, the same in people and in ReMoto: from the first to the last
  sample whose distance to the baseline (the median of the first and of the last 5 ms) reaches a
  fraction of the peak. At 5% the data give 10.5, 10.4, 11.3 and 12.9 ms; at 1%, 12.5, 12.2, 13.1
  and 15.0 ms, the threshold closest to the hand (1.85 ms RMS). By hand and at 5% alike, the MUAP
  of the TA lasts 1.2 times the mean of the triceps surae.
- **ReMoto**, the public scenarios A11 and A12 (`recruitment-ta-trapezoid` and
  `recruitment-triceps-trapezoid`) with the rate of the tract held constant for 12 s at the value
  that gives 5, 10 and 20% of the maximal torque of the model (the calibration of section 15:
  107.568, 121.894 and 141.579 spikes/s in the TA, 74.863, 86.43 and 103.807 in the triceps surae).
  The torque from 2 to 12 s reached 4.6, 9.7 and 19.7% of the maximal torque in the TA and 4.3,
  9.6 and 19.8% in the triceps surae (mean of the seeds). Seeds 1 to 5, step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1` (`fw1`, which
  came after, changes none of these runs), 90 runs, on an AMD Ryzen 5 7500X3D with 12 threads,
  Windows 11 and Java 25.0.5. The EMG is `emg-bruto-<muscle>` from 2 to 12 s, without the noise and
  the filter of the amplifier, through a zero-phase band-pass of 20 to 1000 Hz of order 4 and
  notches of quality 30 at the frequencies of the study, then the processing of the study.
- **The MUAPs of ReMoto** are those of the units the scenarios store, two per type; at these levels
  only the S units fire, so two per muscle: the first and the middle of the S units (SOL 1 and 400,
  MG 1 and 150, LG 1 and 65, TA 1 and 125). From the runs at 20%, the first MUAP of each that
  overlaps no other is cut from 30 ms before to 45 ms after the discharge, the window of the
  spike-triggered average of the study, in a background of zeros; its MDF is taken after the
  band-pass and the notches, its duration without them (the band-pass alone lengthens the tails of
  some, as the filter rings). Seven to ten MUAPs per muscle and MUAP.
- **Four MUAPs.** The default (configuration 24: `DUR_EMG` from 0.8 to 0.5 ms, the same in the
  four muscles); the MUAP keys of the `aidp-*` scenarios in the four muscles (issue #82: the
  `AMP_EMG` and `DUR_EMG` of the soleus of `aidp-position-task-s0`, a thickness of 18.4 mm and
  `muapModel` "fortran"); and these with the `DUR_EMG` of the TA alone multiplied by 1.2 and by 1.4.
  The force does not depend on the MUAP: the torque of each seed is the same, to the last digit,
  with the four.
- **A seed is not another person here.** In these scenarios the position of each unit in the
  section of the muscle is a preset of the configuration: the tables `tabela-unidades-motoras-*` of
  the runs give the same positions in every seed (in the MG, 100 of the 600 units have no preset
  point and are drawn again, but none of them fires at these levels). A seed draws again the amplitude and the duration
  of each MUAP (5%), the thresholds and the trial, but not the geometry, which sets much of the shape
  of the EMG; the spread between seeds is smaller than that between people (2.3 to 15.8 Hz in the
  standard deviation of the MDF of the EMG, against 15.2 to 35.5 Hz).

The MDF of the EMG (Hz), mean ± standard deviation; people, 20; ReMoto, 5 seeds:

| muscle | level | people | default MUAP | `aidp-*` MUAP | `aidp-*`, TA × 1.2 | `aidp-*`, TA × 1.4 |
|---|---|---|---|---|---|---|
| SO | 5% | 121.4 ± 18.6 | 181.4 ± 8.1 | 126.9 ± 10.4 | | |
| SO | 10% | 120.3 ± 21.2 | 170.2 ± 3.0 | 122.7 ± 2.3 | | |
| SO | 20% | 130.3 ± 23.0 | 172.0 ± 8.9 | 121.8 ± 4.3 | | |
| MG | 5% | 122.9 ± 20.9 | 207.5 ± 10.5 | 134.1 ± 6.5 | | |
| MG | 10% | 124.9 ± 20.4 | 214.8 ± 7.9 | 150.2 ± 5.6 | | |
| MG | 20% | 135.7 ± 28.0 | 213.2 ± 3.9 | 151.9 ± 8.8 | | |
| LG | 5% | 133.5 ± 23.0 | 220.8 ± 11.9 | 149.5 ± 13.1 | | |
| LG | 10% | 136.1 ± 25.9 | 206.3 ± 9.6 | 139.5 ± 9.6 | | |
| LG | 20% | 141.1 ± 35.5 | 208.5 ± 3.4 | 140.1 ± 7.7 | | |
| TA | 5% | 96.5 ± 15.2 | 206.7 ± 9.0 | 144.1 ± 15.8 | 122.1 ± 13.4 | 106.2 ± 11.1 |
| TA | 10% | 97.6 ± 18.0 | 208.0 ± 10.4 | 140.2 ± 10.2 | 118.6 ± 9.1 | 103.4 ± 9.6 |
| TA | 20% | 99.8 ± 19.6 | 220.0 ± 2.7 | 153.5 ± 8.9 | 130.8 ± 7.4 | 113.6 ± 4.9 |

The MUAPs: the MDF (Hz) and the duration at 5% of the peak (ms), mean ± standard deviation:

| muscle | people: MDF | people: duration (by hand) | default MUAP | `aidp-*` MUAP | `aidp-*`, TA × 1.2 | `aidp-*`, TA × 1.4 |
|---|---|---|---|---|---|---|
| SO | 147.6 ± 45.6 | 10.5 ± 3.0 (14.4) | 190.0 ± 32.5; 6.5 ± 0.3 | 124.5 ± 19.1; 10.1 ± 0.4 | | |
| MG | 139.5 ± 43.0 | 10.4 ± 3.5 (14.0) | 165.4 ± 58.4; 8.2 ± 1.4 | 114.5 ± 29.4; 12.4 ± 2.3 | | |
| LG | 140.9 ± 50.8 | 11.3 ± 4.4 (14.8) | 229.5 ± 10.4; 6.5 ± 0.4 | 146.4 ± 18.0; 9.7 ± 1.2 | | |
| TA | 102.7 ± 17.6 | 12.9 ± 3.3 (17.0) | 204.2 ± 28.4; 7.4 ± 1.0 | 122.6 ± 13.7; 11.1 ± 1.7 | 104.8 ± 11.5; 13.3 ± 2.1 | 91.6 ± 10.2; 15.6 ± 2.4 |

**With the default MUAP, the MDF of ReMoto is 42 to 120 Hz above that of the people**, in every
muscle and level, and its MUAPs last 6.5 to 8.2 ms at 5% of the peak, against 10.4 to 12.9 ms.

**With the MUAP keys of the `aidp-*` scenarios, the soleus and the lateral gastrocnemius come into
the spread of the people.** The soleus is 8.5 Hz below to 5.6 Hz above the mean of the people (whose
standard deviation is 19 to 23 Hz) and its MUAPs last 10.1 ms, against 10.5; the lateral
gastrocnemius is 1.1 Hz below to 16.1 Hz above. The medial gastrocnemius is 11.2 to 25.3 Hz above,
at 10% beyond one standard deviation of the people. This is the MUAP with which the soleus of the
`aidp-*` scenarios reproduces the MDF of Cardoso de Oliveira et al. (2022, the validity matrix).

**The order of the muscles does not reproduce: with the same MUAP in the four, the TA is not the
lowest but among the highest**, 140.2 to 153.5 Hz, level with the gastrocnemii and 17 to 32 Hz above
the soleus, against 96.5 to 99.8 Hz in people, where it is the lowest; with the default MUAP too it
is with the gastrocnemii at the top. Its MUAPs are not the longest either: 11.1 ms, between the
soleus (10.1) and the MG (12.4).

**Lengthening the MUAP of the TA alone gives the order of the people (measured).** With its
`DUR_EMG` × 1.2, the TA comes to 118.6 to 130.8 Hz, level with the soleus; with × 1.4, to 103.4 to
113.6 Hz, the lowest of the four, 5.8 to 13.8 Hz above the people. Its MUAPs then last 13.3 and
15.6 ms at 5% of the peak (people 12.9 ms) and have an MDF of 104.8 and 91.6 Hz (people 102.7 Hz).
So the MUAP of the TA of the people, 1.2 times longer than that of the triceps surae, is matched by
the factor 1.2 in the MUAP itself, but the EMG of the TA needs 1.4 to fall below the triceps surae,
because with the same MUAP it starts 17 to 32 Hz above the soleus.

**Why the TA starts above the soleus with the same MUAP was a hypothesis here; section 21.1 tests
it.** The four
pools recruit to about the same depth of their S units at each level (the last unit that fires is
at 0.37 to 0.45 of them at 5%, 0.62 to 0.69 at 20%, in seed 1), at the same mean rates (7.9 to 8.1 Hz at 5%, 13.0 to 13.8 Hz at 20%); the
number of active units is what differs most: 456 in the soleus at 20%, 170 in the MG, 118 in the
TA, 74 in the LG. The soleus, with 2.7 to 6.2 times more active units than the other three, has the
lowest MDF with both MUAPs (7 to 32 Hz below the other three with that of the `aidp-*` scenarios,
25 to 48 Hz with the default). The positions, fixed by the configuration and different in each
muscle, may also differ in how close the active units lie to the electrode. Section 21.1 tests both:
it is the number of active units, through their shared firing, not the positions.
Nor was the conduction velocity of the muscle fibres: the MUAP of ReMoto is a Hermite–Rodriguez
curve that does not propagate, so its duration stands for the velocity and the length of the
fibres together, and a longer MUAP of the TA in people may come from either.

**The MUAPs compare two different samples.** Those of the study are the units a decomposition
found, which favours the large units near the electrode; those of ReMoto are the two stored units
of each muscle, at their positions. In people the MDF of the MUAPs is above that of the EMG (147.6
against 120.3 to 130.3 Hz in the soleus); in ReMoto, with the MUAP of the `aidp-*` scenarios, it is
close to it in the soleus (124.5) and below it in the TA (122.6 against 140.2 to 153.5).

**The processing moves the MDF of ReMoto less than the gaps above.** Without the notches it is 0.4
to 12.3 Hz higher (they take out power at 60 Hz and its odd harmonics, in the data as in ReMoto);
with a band-pass of order 2 instead of 4, 0.9 Hz lower to 1.0 Hz higher. No default of the model
was changed.

### 21.1 Why the TA starts above the soleus: the number of active units, not the positions

**The question (issue #149).** With the same MUAP in the four muscles the EMG of the TA is 17 to 32
Hz above that of the soleus (above), and two causes were left untested: the number of active units
and the positions of the units in the section of the muscle. Both were tested with the MUAP keys of
the `aidp-*` scenarios and the scenarios, levels, window and processing above, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1`, on an
Intel Core i5-10210U with 8 threads, Windows 11 and Java 25.0.2. This engine gives the MDF of the
runs of section 21 to within 3·10⁻¹² Hz (21 runs compared seed by seed: the TA at the three levels,
seeds 1 to 5, and the triceps surae at 5 and 20%, seeds 1 to 3). The positions drawn in each seed
replicate with `python/examples/ankle_emg_spectrum.py run --out FOLDER --muaps aidp-drawn`, then
`report`; the pools exchanged and the EMG rebuilt are described here, step by step.

**The EMG of a run, rebuilt unit by unit.** `emg-bruto-<muscle>` is the sum over the units of the
spike train of each convolved with its MUAP. Drawing the MUAPs as the engine does (a
`java.util.Random` seeded from the seed of the run and the name of the nucleus; for each unit, in
the order of `tabela-unidades-motoras-<muscle>`, the order of the Hermite–Rodriguez curve, then the
amplitude, then the duration), with the attenuation and the widening of that table, the rebuilt EMG
gives the MDF of the run to within 0.002 Hz in all the 47 muscles of the 25 runs where it was tried,
and with the `DUR_EMG` of the TA × 1.2 and × 1.4 it gives those of section 21 to within 0.01 Hz
(seeds 1 to 3). Two versions of it take out what the trains of the units share and keep each unit as
it is:

- *without the cross terms*: the power of the sum replaced by the sum of the powers of the units
  (the ratio of the two smoothed over 5 Hz and applied to the processed periodogram);
- *trains shifted*: every spike train moved by its own random lag within the window, which keeps
  every train and every MUAP and breaks the alignment between trains.

The two agree to within 7.5 Hz (median 2.0 Hz) in those 47.

**The number of active units: the shared firing lowers the MDF, and more with more units.** The
units of one pool are driven by the same spikes of the tract and their trains are correlated; the
cross terms add power below about 200 Hz. In the soleus at 5% (seed 1) the power with them is 4.4
times that without from 20 to 50 Hz, 3.4 times from 50 to 100 Hz, 2.5 times from 100 to 200 Hz and
1.5 times from 200 to 500 Hz; in the TA, 1.5, 1.4 and 1.2 times in the first three. The MDF (Hz),
mean ± standard deviation of seeds 1 to 3:

| muscle | level | units active | the run | without the cross terms | trains shifted |
|---|---|---|---|---|---|
| SO | 5% | 238 to 246 | 120.4 ± 3.2 | 145.0 ± 3.5 | 145.7 ± 6.1 |
| MG | 5% | 86 to 92 | 137.9 ± 5.5 | 148.4 ± 3.1 | 149.3 ± 8.8 |
| LG | 5% | 31 to 40 | 157.8 ± 5.7 | 159.1 ± 6.6 | 157.8 ± 5.8 |
| TA | 5% | 62 to 65 | 142.1 ± 7.1 | 145.5 ± 7.2 | 146.0 ± 8.1 |
| SO | 20% | 450 to 456 | 119.9 ± 4.6 | 150.7 ± 5.4 | 150.5 ± 6.3 |
| MG | 20% | 170 to 172 | 153.9 ± 10.2 | 163.2 ± 7.4 | 161.2 ± 2.8 |
| LG | 20% | 70 to 77 | 140.1 ± 7.5 | 146.9 ± 3.3 | 147.3 ± 3.8 |
| TA | 20% | 119 to 130 | 151.7 ± 11.7 | 156.9 ± 8.8 | 157.4 ± 11.2 |

Without the cross terms the TA is level with the soleus at 5% (145.5 against 145.0 Hz) and 6.2 Hz
above it at 20%, against 21.7 and 31.8 Hz in the runs of the same seeds: the shared firing makes all
of the gap at 5% and four fifths of it at 20%. The cross terms take 21.6 to 31.8 Hz from the soleus,
with 238 to 456 units active, and 0.1 to 13.5 Hz from the other three, with 31 to 172.

The test by simulation, the pools exchanged:

- **the soleus with 250 S units**, the number of the TA, in place of 800 (the first 250 of its
  preset points; the rest of A12 and the command as in section 21): 68 to 77 units fire at 5% and
  135 to 145 at 20% (the TA, 62 to 65 and 119 to 130), and its MDF is 145.5 ± 5.7 and 150.1 ± 4.5 Hz
  (seeds 1 to 3), 25.2 and 30.2 Hz above that with 800 units in the same seeds and level with the TA
  (144.1 and 153.5). The same command then gives less torque: 2.1 and 9.5% of the maximum of the
  model, in place of 4.3 and 19.8 with 800 (the mean of the seeds in section 21).
- **the TA with 800 S units** (the positions drawn, since the preset has 350 points in the TA): 190
  to 200 units fire at 5% and 377 to 382 at 20%, and its MDF is 130.5 ± 9.6 and 127.8 ± 7.6 Hz
  (seeds 1 to 3), 8.8 and 13.3 Hz below the TA of 250 units with the positions drawn in the same
  seeds (−35.9 to +9.7 Hz seed by seed), and 7 to 8 Hz above the soleus with the positions drawn.
  The cross terms take 11.2 and 16.3 Hz from it (seed 1), less than the 21.6 to 31.8 Hz of the
  soleus with as many units: the count is most of the difference, not all of it; how much two units
  of each pool share was not decomposed. The torque rises to 13.8 and 59.4%.

**The positions: not what separates the TA from the soleus.**

- *The TA with the positions of the soleus*: S unit *i* of the TA at the point of S unit ⌈800 *i* /
  250⌉ of the soleus, so that the units recruited at each level lie where those of the soleus
  recruited at that level lie (FR and FF at the point of the unit of the same number). 138.0 ± 14.2,
  140.5 ± 9.4 and 145.0 ± 10.5 Hz at 5, 10 and 20% (seeds 1 to 5), against 144.1, 140.2 and 153.5
  with its own; seed by seed −41.3 to +25.7 Hz. Still 11 to 23 Hz above the soleus.
- *Positions drawn in each seed* (`muDistribution` 2, as the `aidp-*` scenarios do: a circle the
  thickness of the muscle, drawn again in each seed, so that a seed is also another geometry): the
  TA 139.1 ± 6.1, 143.8 ± 7.6 and 142.6 ± 10.7 Hz at 5, 10 and 20% (seeds 1 to 5), the soleus 123.6
  ± 10.8, 121.9 ± 4.2 and 120.1 ± 1.4 Hz (seeds 1 to 3). The TA stays 15.5 to 22.5 Hz above.
- *Why the positions move one seed so much and the mean so little.* The depth of the active units
  has the same distribution in the four muscles and with both kinds of position (median 11.5 to 12.5
  mm at 20%, seed 1), but the power of the EMG comes from the few units nearest the electrode: the
  five with the most energy, 1.7 to 7.7 mm deep, hold 19 to 56% of the energy of the MUAPs of the
  active units (an effective number of 9 to 67 units). Which units lie there moves the MDF by tens
  of Hz from one draw to another.
- *The medial gastrocnemius* is the exception. With the positions drawn its MDF is 134.0 ± 3.8,
  134.2 ± 11.3 and 130.6 ± 11.9 Hz at 5, 10 and 20% (seeds 1 to 3), against 137.9 ± 5.5, 149.3 ± 6.1
  and 153.9 ± 10.2 with the preset points in the same seeds: lower in all nine runs, by 1.4 to 43.2
  Hz, and inside the spread of the people at every level (122.9 ± 20.9, 124.9 ± 20.4 and 135.7 ±
  28.0). So the 11 to 25 Hz by which the MG exceeds the people with the MUAP of the `aidp-*`
  scenarios come from its preset points, not from its MUAP. In people the MUAPs of the MG and the
  soleus last the same (10.4 and 10.5 ms at 5% of the peak) and have nearly the same MDF (139.5 and
  147.6 Hz): they give no factor for the MG.

**What it means for the soleus.** The soleus comes into the spread of the people with the MUAP of
the `aidp-*` scenarios with 21.6 to 31.8 Hz that the shared firing takes off. At 20 to 200 Hz that
synchrony has been compared with people only between groups of 2 to 16 units, the number a
decomposition gives, where both stay near chance (section 11, from 100 to 250 Hz) and it cannot
show; the hundreds of units whose sum makes the EMG were not compared. In people too the MDF of the
EMG is below that of the MUAPs a decomposition finds, most in the soleus and least in the lateral
gastrocnemius; the ratio of the run to the rebuilt EMG without the cross terms falls in the same
order:

| muscle | people: MDF of the EMG / MDF of the MUAPs, 5, 10 and 20% | ReMoto: the run / without the cross terms, 5%; 20% (seeds 1 to 3) |
|---|---|---|
| SO | 0.82, 0.82, 0.88 | 0.81 to 0.85; 0.79 to 0.80 |
| MG | 0.88, 0.90, 0.97 | 0.91 to 0.94; 0.93 to 0.96 |
| LG | 0.95, 0.97, 1.00 | 0.98 to 1.00; 0.93 to 0.99 |
| TA | 0.94, 0.95, 0.97 | 0.98; 0.93 to 0.99 |

If the MUAPs a decomposition finds stood for the EMG without the cross terms (not tested: both are
weighted towards the large units near the electrode), the shared firing of ReMoto would take from
each muscle about what it takes in people.

**The factor of `DUR_EMG` of the TA: two ratios of the people, and one factor reproduces only one.**
The Hermite–Rodriguez MUAP of ReMoto lengthens and lowers together: × *f* on `DUR_EMG` multiplies
its duration by *f* and its frequencies by 1/*f*. In people the MUAP of the TA lasts 1.20 times the
mean of the triceps surae (12.9 against 10.7 ms at 5% of the peak) and has 0.72 times its MDF (102.7
against 142.7 Hz), not 1/1.20 = 0.83. With the stored units of section 21:

- **× 1.2**, the ratio of the durations: 1.24 times the duration of the triceps surae of ReMoto
  (13.3 against 10.7 ms) and 0.82 times its MDF (104.8 against 128.5 Hz). The EMG of the TA, 118.6
  to 130.8 Hz, is level with the soleus; the order of the muscles does not reproduce.
- **× 1.4**, the ratio of the MDF: 0.71 times the MDF of the triceps surae (91.6 against 128.5 Hz)
  and 1.45 times its duration (15.6 ms). The EMG of the TA, 103.4 to 113.6 Hz, is the lowest of the
  four, 5.8 to 13.8 Hz above the people. The MDF of the EMG is from the same study, so with × 1.4
  the row of the TA is a fit to de Freitas and Kohn (2024), not a validation.

**The shape of the MUAP moves the MDF as much as its duration.** The engine draws the order of the
curve with probability 0.5 in every muscle (`MotorUnit.emg`, `fortran`). With the same τ the curve
of the first order lasts 0.93 to 0.94 times the curve of the second at 5% of the peak and has an MDF
1.35 to 1.45 times lower (τ of 0.8 to 2.0 ms, the curve alone). In the rebuilt EMG of the TA, seeds
1 to 3:

| MUAP of the TA | 5% | 20% |
|---|---|---|
| `aidp-*`, the orders drawn (the runs) | 142.1 ± 7.1 | 151.7 ± 11.7 |
| `aidp-*`, all of the first order | 117.9 ± 1.4 | 125.5 ± 7.5 |
| `aidp-*`, all of the second order | 163.2 ± 2.9 | 180.4 ± 13.4 |
| × 1.2, the orders drawn | 120.8 ± 6.2 | 129.3 ± 10.0 |
| × 1.2, all of the first order | 99.5 ± 1.7 | 107.0 ± 6.2 |
| × 1.4, the orders drawn | 105.0 ± 6.2 | 112.3 ± 6.5 |
| people | 96.5 ± 15.2 | 99.8 ± 19.6 |

The draw of the order is also much of the spread between seeds at 5%: with one order for all the
units, the standard deviation falls from 7.1 Hz to 1.4 to 2.9 Hz. So the TA would come near the
people with the factor of the durations if its MUAPs, and not those of the triceps surae, were
mostly of the first order. The share of the orders was a constant of the engine; it is now the
option `muapFirstOrderFraction` (section 21.3).

**The MUAPs of the people: the TA has the shape of the triceps surae, and a wider body.** Each of
the 294 surface MUAPs of de Freitas and Kohn (2024), averages of the filtered EMG triggered by the
spikes of the units a decomposition found, was measured alone: its lobes of alternate sign of at
least 10% of the peak, its duration at 5% of the peak, and the fit of each of the two curves of
ReMoto, with its amplitude, its instant and its τ free (τ from 0.3 to 6 ms in steps of 0.05 ms).

| | SOL | MG | LG | triceps surae | TA |
|---|---|---|---|---|---|
| MUAPs (people) | 101 (10) | 75 (10) | 69 (10) | 245 (20) | 49 (10) |
| two lobes; three; four | 84; 13; 3% | 83; 15; 3% | 80; 20; 0% | 82; 16; 2% | 73; 27; 0% |
| the curve of the first order fits better | 89% | 85% | 86% | 87% | 88% |
| τ of the first-order fit, median | 1.65 ms | 1.80 ms | 1.80 ms | 1.80 ms | 2.55 ms |
| duration at 5% of the peak, mean | 10.5 ms | 10.4 ms | 11.3 ms | 10.7 ms | 12.9 ms |

- **The TA has no fewer phases.** The first order fits as many of its MUAPs as of those of the
  triceps surae, and more of them have three lobes. The first order in the TA alone has no source in
  these data.
- **Its body is 1.42 times wider**, by τ of the first-order fit (medians; 1.41 with the second
  order). With the 20 people drawn again 10,000 times, the ratio is 1.26 to 1.64 (95%). In the 10
  people with MUAPs of both, the median ratio is 1.38 (0.95 to 1.98), above 1 in 8. With the same
  shape in the two, this is the ratio of the MDF (1/0.72 = 1.39) measured in time, not a second
  piece of evidence.
- **The duration at 5% of the peak gives 1.20** (1.03 to 1.40 with the people drawn again), because
  the MUAPs of the triceps surae reach farther beyond their body: 5.6 τ, against 4.7 τ in the TA
  (medians) and 4.25 τ in the curve. The 20 MUAPs with a long tail (MDF × duration above 2) are not
  the reason: without them it is 1.21. `DUR_EMG` multiplies τ, and the curve has no part beyond its
  body, so one factor cannot give both ratios.
- **In absolute value the MUAPs choose no factor**, because the answer depends on the units a
  decomposition finds. The mean MDF of the MUAPs of the TA of ReMoto (seeds 1 to 3, 5 and 20%;
  people 102.7 Hz) is 95.4 and 99.1 Hz with × 1.2 and 81.8 and 84.9 with × 1.4 over all the active
  units, but 129.1 and 148.9, and 110.6 and 127.6, over the 10 of largest surface amplitude of each
  run. The ratio to the triceps surae depends on it less: 0.77 to 0.84 with × 1.2 and 0.66 to 0.72
  with × 1.4, against 0.72.
- **The filter of the study does not make these shapes.** Through a band-pass of 20 Hz to 1 kHz
  (order 2 or 4) and notches of quality 30, both assumed here, the curves of ReMoto alone (τ of 0.8
  to 2.6 ms) keep the order that fits better, and τ within 0.05 ms.

**In the four muscles of the people most MUAPs are of the first order; the engine gives it to half
the units.** The original alternates the two orders by the parity of the index of the unit, and
`muapModel` "fortran" draws them with probability 0.5, as the Fortran ReMoto does. With the first
order in all the units the rebuilt EMG falls 23 to 39 Hz in the four muscles (seeds 1 to 3, 5 and
20%), and the soleus goes to 95.4 ± 1.0 and 97.2 ± 2.1 Hz, below the people (121.4 and 130.3). So
the share of the orders cannot change without the `DUR_EMG` of the four muscles being chosen again.
Whether these averages stand for the MUAPs of the whole EMG was not tested. It is a question of its
own (issue #158, section 21.3).

**What the authors decided** (issue #149; section 3 of the CONSTITUTION, with the scientific review
of section 7 of CONTRIBUTING):
- **The `DUR_EMG` of the TA is 1.4 times that of the `aidp-*` scenarios.** The source is the ratio
  of τ between the MUAPs of the TA and of the triceps surae in people, 1.42 (above): τ is what
  `DUR_EMG` multiplies.
- **The row of the TA stays a fit, not a validation**: the factor comes from the MUAPs of the same
  study as the EMG. What it leaves: the EMG of the TA 5.8 to 13.8 Hz above the means of the people,
  within one standard deviation, and a MUAP 1.45 times as long as that of the triceps surae at 5% of
  the peak, against 1.20.
- **The medial gastrocnemius gets no factor here**: its excess comes from its preset points (above).
  Whether the clones draw the positions is left to the batch of issue #152.
- **No clone now.** The clone of A11 goes into the new batch of calibrated clones of issue #152,
  with any correction of the maximal force from section 23.6, so that it is measured once. The test
  that pins the value comes with it. No default of the model and no public scenario changed.

### 21.2 Short-term synchrony between the units of a pool, against people

**Per pair of units, those of the soleus of ReMoto fire together 1.7 to 3.4 times as often as
those of people at 10% MVC, and six to eight times as often within ±1 ms; in the three muscles of
the triceps surae the synchrony of ReMoto lies within ±1 ms, and from 100 to 200 Hz the coherency
between the trains of people is near 0 where that of ReMoto is not.** (Issue #155.) The cross
terms of section 21.1 are this synchrony seen at the frequencies of the EMG, so the question is
whether the units of people share their firing as much.

**What was measured.**
- *People*: the raw files of Hug et al. (2021, `datasets/hug2021jap.md`, CC BY 4.0), isometric
  plantar flexion at 10, 30 and 50% MVC, the discharges the authors decomposed and edited from the
  grids over the soleus and the two gastrocnemii, sampled at 2048 Hz (one sample is 0.49 ms). Each
  contraction gives the 10 s in the middle of its plateau.
- *ReMoto*: the stored runs of section 21 (A12 with a constant command and the MUAP keys of the
  `aidp-*` scenarios, 5, 10 and 20% MVC, seeds 1 to 5, step 0.05 ms), the spikes at the muscle
  (`disparos-<muscle>`) from 2 to 12 s, their times rounded to the same grid of 2048 Hz.
- *Both*: the units that fire in every second of the window, and every pair of them (at most 3,000
  drawn in ReMoto). For each pair, the cross-correlation histogram of the discharges over ±100 ms
  in bins of one sample, and its baseline, the mean count from 60 to 100 ms on both sides. The
  index E is the count above the baseline within ±4.9 ms (10 bins) over the sum of the discharges of
  the two units; the same within ±1 ms (2 bins) is E±1. The
  coherency of a pair is the cross-spectrum of the two trains over the square root of their
  spectra (windows of 1 s with a Hann taper, no overlap); its real part, averaged exactly over all
  the pairs and then over the bands of the EMG, is what the cross terms of the EMG are made of.
  Independent synthetic trains gave −0.006 to 0.003.
- *Statistics*: per run or contraction, the mean over the pairs; people, the mean per subject and
  then the median [interquartile range] over the subjects; ReMoto, the mean over the five seeds.

| | level | units, rate | E | E±1 | coherency 20–50 Hz | 50–100 Hz | 100–200 Hz | 200–500 Hz |
|---|---|---|---|---|---|---|---|---|
| SOL ReMoto | 5% | 196, 10.5 Hz | 0.0128 | 0.0100 | 0.032 | 0.027 | 0.016 | 0.006 |
| | 10% | 296, 13.0 Hz | 0.0091 | 0.0083 | 0.025 | 0.022 | 0.014 | 0.005 |
| | 20% | 417, 15.8 Hz | 0.0063 | 0.0067 | 0.022 | 0.018 | 0.013 | 0.003 |
| SOL people | 10% | 12 people, 7, 6.8 Hz | 0.0038 [0.0024, 0.0057] | 0.0012 | 0.011 | 0.001 | −0.000 | 0.000 |
| | 30% | 13 people, 5, 7.8 Hz | 0.0053 [0.0013, 0.0104] | 0.0004 | 0.008 | −0.002 | 0.001 | −0.001 |
| | 50% | 10 people, 5, 8.0 Hz | 0.0059 [0.0031, 0.0078] | 0.0015 | 0.001 | −0.001 | −0.002 | −0.002 |
| MG ReMoto | 5% | 72, 10.8 Hz | 0.0125 | 0.0097 | 0.031 | 0.026 | 0.015 | 0.006 |
| | 10% | 111, 12.9 Hz | 0.0089 | 0.0080 | 0.024 | 0.021 | 0.014 | 0.005 |
| | 20% | 158, 15.6 Hz | 0.0058 | 0.0064 | 0.023 | 0.018 | 0.012 | 0.004 |
| MG people | 10% | 16 people, 17, 8.3 Hz | 0.0118 [0.0094, 0.0183] | 0.0030 | 0.025 | 0.003 | 0.000 | 0.000 |
| | 30% | 17 people, 15, 10.4 Hz | 0.0141 [0.0097, 0.0176] | 0.0039 | 0.025 | 0.005 | 0.000 | 0.001 |
| | 50% | 16 people, 9, 13.0 Hz | 0.0082 [0.0060, 0.0156] | 0.0034 | 0.024 | 0.003 | 0.002 | 0.000 |
| LG ReMoto | 5% | 32, 10.7 Hz | 0.0115 | 0.0095 | 0.030 | 0.024 | 0.014 | 0.006 |
| | 10% | 46, 12.8 Hz | 0.0086 | 0.0080 | 0.024 | 0.020 | 0.015 | 0.004 |
| | 20% | 68, 15.6 Hz | 0.0060 | 0.0067 | 0.021 | 0.019 | 0.013 | 0.004 |
| LG people | 30% | 11 people, 4, 10.5 Hz | 0.0157 [0.0088, 0.0246] | 0.0013 | 0.047 | 0.016 | −0.003 | 0.003 |
| | 50% | 8 people, 4, 11.6 Hz | 0.0154 [0.0120, 0.0210] | 0.0082 | 0.024 | 0.031 | 0.009 | −0.003 |

The units are those that fire through the window (ReMoto, the mean of the seeds; people, the
median per subject), and the rate their median. The lateral gastrocnemius at 10% MVC has one subject
with three units and is left out. The interquartile range of the coherency of people from 100 to 200
Hz holds 0 in every muscle and level (in the soleus at 10%, −0.002 to 0.002).

- **The soleus: more synchrony than people.** E is 0.0063 to 0.0128 in ReMoto (falling with the
  level) against 0.0038 to 0.0059 in people, and within ±1 ms 0.0067 to 0.0100 against 0.0004 to
  0.0015.
- **The gastrocnemii: as much as people over ±4.9 ms, or less.** E in the MG is 0.0058 to 0.0125
  against 0.0082 to 0.0141, and in the LG 0.0060 to 0.0115 against 0.0154 to 0.0157.
- **In all three, the synchrony of ReMoto is narrow.** E±1 is 0.77 to 1.11 of E (above 1 where the
  histogram dips beyond ±1 ms), against 0.08 to 0.53 in people. A peak that narrow is coherent up
  to the frequencies of the EMG: from 100 to 200 Hz the coherency of ReMoto is 0.012 to 0.016 in
  the nine runs of muscle and level, and that of people −0.003 to 0.009, within 0.002 of 0 in the
  soleus and the MG.
- **The precision of the decomposition does not account for it.** A Gaussian jitter on each spike
  of ReMoto, standing for an error of the decomposition, leaves E as it was, and takes the
  coherency of the soleus at 5% from 100 to 200 Hz from 0.016 to 0.013 with 0.5 ms and 0.007 with 1
  ms, still above the people.
- **Nor does the sample of units a decomposition finds**, which are the large and superficial
  ones. In the soleus (seed 1, 5 and 10%) the last third of the units recruited has a coherency
  from 100 to 200 Hz of 0.018, the first third 0.012, and the 20 of largest MUAP at the skin 0.014
  and 0.020: in ReMoto the units a decomposition would find share more, not less.
- **Where the narrow peak comes from**: each spike of a fibre of the descending tract reaches the
  motoneurons it contacts with the same delay, so the input the units share arrives at the same
  instant in all of them. Drawing those delays widens the peak to that of people (section 21.4,
  issue #166).
- **The conditions differ.** The people push at 10 to 50% MVC and their units fire at 7 to 13 Hz;
  ReMoto runs at 5 to 20% MVC with units at 10 to 16 Hz. In the soleus E rises with the level in
  these people (0.0038 to 0.0059) and falls in ReMoto (0.0128 to 0.0063), so the ratio depends on
  the levels matched: 1.1 (ReMoto at 20% against people at 50%) to 3.4 (5% against 10%). The width
  of the peak does not: E±1 is 0.0067 to 0.0100 in ReMoto against 0.0004 to 0.0015 in people, at
  every level.

**What it does to the median frequency of the EMG.** The EMG of the stored runs, rebuilt unit by
unit as in section 21.1 (seeds 1 to 3, 5 to 20% MVC), with the cross terms in each band multiplied
by the coherency of people over that of ReMoto in that band: the median of people at 10% MVC (30%
in the LG), a negative median taken as 0. With a factor of 1 in every band the rebuilt EMG gives the
run to within 3·10⁻¹⁴ Hz, and with 0 the values without the cross terms of section 21.1. The
factor treats every pair alike, which the units of ReMoto, with their different MUAPs, are not.
The MDF (Hz), mean ± standard deviation of the seeds; people, de Freitas and Kohn (2024), 20
people:

| muscle | level | the run | with the coherency of people | the most favourable | without the cross terms | people |
|---|---|---|---|---|---|---|
| SO | 5% | 120.4 ± 3.2 | 142.5 ± 3.3 | 137.2 ± 3.8 | 145.0 ± 3.5 | 121.4 ± 18.6 |
| SO | 10% | 123.0 ± 1.8 | 146.8 ± 2.7 | 140.4 ± 3.6 | 149.3 ± 3.0 | 120.3 ± 21.2 |
| SO | 20% | 119.9 ± 4.6 | 146.8 ± 5.5 | 136.3 ± 5.5 | 150.7 ± 5.4 | 130.3 ± 23.0 |
| MG | 5% | 137.9 ± 5.5 | 145.9 ± 3.1 | 143.7 ± 3.4 | 148.4 ± 3.1 | 122.9 ± 20.9 |
| MG | 10% | 149.3 ± 6.1 | 158.1 ± 5.8 | 155.7 ± 6.6 | 160.9 ± 5.2 | 124.9 ± 20.4 |
| MG | 20% | 153.9 ± 10.2 | 161.0 ± 8.4 | 159.8 ± 8.6 | 163.2 ± 7.4 | 135.7 ± 28.0 |
| LG | 5% | 157.8 ± 5.7 | 157.5 ± 6.2 | 157.8 ± 6.2 | 159.1 ± 6.6 | 133.5 ± 23.0 |
| LG | 10% | 145.1 ± 7.8 | 145.6 ± 8.3 | 145.8 ± 7.8 | 150.0 ± 6.9 | 136.1 ± 25.9 |
| LG | 20% | 140.1 ± 7.5 | 141.8 ± 6.0 | 141.8 ± 6.4 | 146.9 ± 3.3 | 141.1 ± 35.5 |

The most favourable case to ReMoto takes the third quartile of people and corrects it for a jitter
of 1 ms in their decomposition (the factor is that quartile over the coherency of ReMoto with 1 ms
of jitter, at most 1).

- **The soleus rises 22 to 27 Hz, to 142.5 to 146.8 Hz**, near its value without the cross terms
  and 17 to 27 Hz above the means of people; in the most favourable case it rises 16 to 17 Hz, to
  136.3 to 140.4. The MG rises 7 to 9 Hz, and the LG 2 Hz at most.
- **So the agreement of the soleus in row 84 of the matrix rests on a synchrony that the trains of
  people do not show.** Without it, the soleus with the MUAP keys of the `aidp-*` scenarios is 17 to
  27 Hz above the people, as the MG already is.
- **Together with the shape of the MUAP of people** (section 21.3): with the first-order curve in
  every unit (in people, 81 to 100% of the MUAPs) and the coherency of people, the soleus is
  117.8 ± 0.5, 120.7 ± 1.3 and 119.4 ± 1.2 Hz (against 121.4, 120.3 and 130.3), the MG 121.7 ± 1.0,
  125.8 ± 1.6 and 126.6 ± 3.9 (122.9, 124.9 and 135.7) and the LG 119.5 ± 6.3, 113.1 ± 2.3 and 112.0 ± 4.1 (133.5, 136.1 and 141.1). This is a
  measure on rebuilt EMG, not a change of the model; the share of the first order comes from MUAPs
  of people, those of de Freitas and Kohn among them, so against their EMG it is not an independent
  test.
- **The factor of the TA** (1.4, issue #149) comes from the τ of the MUAPs, so the synchrony does not
  enter it. What it leaves, the EMG of the TA above the people, was not measured again here: with
  the MUAP keys of the `aidp-*` scenarios the cross terms take 3.4 and 5.2 Hz from the TA at 5 and
  20% (section 21.1), so the coherency of people would raise it by about that much, while the
  soleus rises by 22 to 27 Hz.

**What the authors decided** (issue #155; section 3 of the CONSTITUTION, with the scientific review
of section 7 of CONTRIBUTING): the comparison is recorded with its conditions, and nothing in the
model changes. Why the synchrony of ReMoto is so narrow is the question of issue #166, answered in
section 21.4.

### 21.3 The order of the curve of the MUAP: where the half comes from, and the MUAPs of grids

**The engine gives the first-order curve to half of the units, and no text read here gives a source
for the half. In the MUAPs of two more studies, recorded with grids of electrodes, the first order
fits better 81 to 100% of them, as in the bipolar recordings of de Freitas and Kohn (2024).** (Issue
#158.)

**Where the half comes from.**
- The thesis that described the model (Cisi, 2007, section 3.3.3) took the curve of the first
  order for the biphasic surface MUAPs and that of the second for the triphasic, after Lo Conte,
  Merletti and Sandri (1994) and Zhou and Rymer (2004). Its recordings of the soleus and the medial
  gastrocnemius (bipolar electrodes of 8 mm, 20 mm apart, 50 Hz to 1 kHz) show biphasic, triphasic
  and polyphasic MUAPs. It gives no share.
- The Java original gives the first order to the units of even index (`MotorUnit`).
- The Fortran ReMoto (`MotorUnit.f90` of projectFR and of ReMoto_AIDP) draws it with probability
  0.5 (`hrType = int(u + 1.5)`), with no source in the code.
- Elias et al. (2014) and the abstract of Cardoso de Oliveira et al. (2022) say nothing of it.
  Cisi and Kohn (2008) and Watanabe et al. (2013, 2015) could not be read here.
- The authors record the half as a choice of the model, with no source.

**The MUAPs of grids.** Two datasets hold the EMG of grids and the discharges of the units that
their authors decomposed and edited (CC BY 4.0):
- Hug et al. (2021, `datasets/hug2021jap.md`), the raw files at 10 and 30% MVC of isometric plantar
  flexion, 17 people. The soleus has a grid of 8 by 4 electrodes 10 mm apart; the gastrocnemii,
  grids of 13 by 5 at 8 mm. The EMG is monopolar, at 2048 Hz.
- Caillet et al. (2023, `datasets/caillet2023.md`), the tibialis anterior at 30 and 50% MVC of
  isometric dorsiflexion, 6 people. Four grids of 13 by 5 electrodes 4 mm apart, each decomposed on
  its own. A unit found in two grids (30% or more of its discharges within one sample of those of a
  unit already kept) is counted once: 720 of 773.

For each unit with 50 discharges or more:
- the single differential of two electrodes of one column: adjacent, and farther apart, to about
  20 mm. The columns are taken as along the fibres, which neither dataset states in its files;
- the same across the fibres, two adjacent columns;
- a band-pass of 20 to 500 Hz (Butterworth of order 4, zero phase);
- the average from 30 ms before to 45 ms after each discharge, the window of de Freitas and Kohn,
  on the channel of largest peak to peak;
- resampled to 20 kHz and measured as in section 21.1: the fit of each of the two curves of
  ReMoto, with its amplitude, its instant and its τ free.

The signal-to-noise ratio (SNR) is the peak to peak over the median standard error of the average.

| | SOL | MG | LG | TA |
|---|---|---|---|---|
| levels | 10 and 30% MVC | 10 and 30% | 10 and 30% | 30 and 50% |
| people; MUAPs | 13 and 14; 98 and 92 | 17 and 17; 297 and 274 | 7 and 14; 11 and 88 | 6 and 4; 473 and 247 |
| the first order fits better: adjacent electrodes along the fibres | 96 and 92% (10 mm) | 93 and 92% (8 mm) | 100 and 88% (8 mm) | 95 and 89% (4 mm) |
| the same, farther apart | 95 and 96% (20 mm) | 89 and 87% (16 mm) | 100 and 91% (16 mm) | 92 and 88% (20 mm) |
| the same, across the fibres | 97 and 96% | 88 and 85% | 100 and 81% | 91 and 91% |
| the median of the people with 3 MUAPs or more | 96 to 100% | 84 to 100% | 83 to 100% | 88 to 94% |
| τ of the first-order fit, median, SNR ≥ 50, farther apart | 1.55 and 1.50 ms | 1.65 and 1.65 ms | 2.45 and 1.95 ms | 2.40 and 2.10 ms |

- **In every muscle, spacing, direction and level the first order fits 81 to 100% of the MUAPs
  better**, against 85 to 89% in de Freitas and Kohn (section 21.1), and 83 to 98% with only the
  MUAPs of an SNR of 50 or more. The share is not an effect of one montage or one filter.
- **The τ of the TA over that of the triceps surae is 1.42** at 16 to 20 mm (medians, SNR ≥ 50:
  2.35 ms in 128 MUAPs of the TA, 1.65 ms in 779 of the triceps surae; with the people drawn again
  10,000 times, 1.22 to 1.58, 95%). That is the 1.42 of de Freitas and Kohn behind the factor 1.4 of
  the TA (section 21.1), with other people, levels, grids and montages.
- **The same limit in the three studies.** The MUAPs are averages over the units a decomposition
  finds, the large and superficial ones, blurred by the jitter of their discharges. Whether they
  stand for the MUAPs of all the units in the EMG was not tested.

**What the share does to the EMG.** In the stored runs of section 21 (seeds 1 to 3), the first
order in every unit lowers the MDF of the rebuilt EMG:
- the soleus by 23 to 27 Hz, to 95.4, 95.7 and 97.2 Hz;
- the MG by 28 to 37 Hz;
- the LG by 27 to 39 Hz.

The people are at 120.3 to 141.1 Hz. With the coherency of people as well (section 21.2), the
soleus and the MG come within 11 Hz of the people, and the LG falls 14 to 29 Hz below them. So the
share cannot be changed alone: the `DUR_EMG` of the muscles would have to be chosen with it, and the
synchrony of section 21.2 moves the soleus as much.

**The option.** The setting `muapFirstOrderFraction` ("nucleus" → a fraction from 0 to 1, engine
`mfo1`) gives the first-order curve to that fraction of the units of the muscle:
- with the MUAP of the original, floor(N · fraction) of the N units, spread evenly along the pool;
- with that of the Fortran (`muapModel`), each unit takes it with that probability, from the same
  draw as before, so the amplitude and the duration of every unit do not change.

It changes the EMG and no spike or force; 0.5, or no key, is the original. The references of the
public scenarios do not change (`MuapFirstOrderFractionTest`).

**What the authors decided** (issue #158; section 3 of the CONSTITUTION, with the scientific review
of section 7 of CONTRIBUTING):
- **The half stays the default**, recorded as a choice of the model with no source.
- **The share of people is an option, off by default** (`muapFirstOrderFraction`, above), so that a
  study can use it.
- **No `DUR_EMG` is chosen again here**, and the factor 1.4 of the TA is not checked again. A clone
  that uses the option has its `DUR_EMG` and the factor of the TA chosen with it, in the batch of
  calibrated clones of issue #152.

### 21.4 Where the narrow peak comes from: every synapse of a fibre at the same instant

**The peak of ReMoto is narrow because a spike of a fibre of the tract reaches every motoneuron it
contacts at the same instant, 0.3 ms after it fires, through a conductance that falls with a τ of
0.4 ms. Drawing the delay of each of those synapses, uniform from 0 to 5 or 10 ms, widens the peak
to that of people at 5% MVC, with the same units, rates and torque, and raises the MDF of the
soleus by 6 to 29 Hz; a slower conductance widens it as well, but the same command then recruits
fewer units.** (Issue #166.)

**What A12 gives the motoneurons.** In the runs of section 21 (A12, `recruitment-triceps-trapezoid`
with a constant command, configuration 24) the only input of the motoneurons is the tract CM_ext:
400 fibres, each a gamma process of order 4 (74.9 spikes/s at 5% MVC, 103.8 at 20%), each with a
synapse on 30% of the motoneurons of each nucleus, on the dendrite, with a delay of 0.3 ms, a GMAX of 600
and the excitatory kinetics of `MARKOV_TYPE` (a pulse of 0.2 ms, then β 2.5 /ms: τ 0.4 ms). The Ia,
II and Ib afferents, the interneurons, the Renshaw cells and the synaptic noise are off (ACTIVE 0).
The units therefore share only the spikes of the fibres that contact both, and the third candidate
of the issue, the afferents of the spindle, is ruled out by the scenario itself.

**What was measured.** The measure of section 21.2, written again; on the stored runs it gives the
values of that section (the soleus at 5%, seeds 1 to 3: E 0.0127 to 0.0133, E±1 0.77 of E, coherency
from 100 to 200 Hz 0.015 to 0.016), and the run of seed 1 made again with the engine of now has the
same spikes as the stored one. Besides it, the width at half height of the mean cross-correlation
histogram of the pairs (smoothed over 3 bins of 0.49 ms). The variants, at 5% MVC with seeds 1 and
2, against the stored runs (seeds 1 to 3):
- *the kinetics*: β of the excitatory synapses of the motoneurons from 2.5 to 0.5 and 0.2 /ms (τ 2
  and 5 ms), with the GMAX of the tract divided so that one spike gives the same charge (600 to
  120.7 and 48.3);
- *the delay*: the option `tractSynapticDelay` (below) on CM_ext, with spreads of 2, 5 and 10 ms.

| muscle, variant | level | units, rate | torque (% MVC) | E | E±1 / E | coherency 100–200 Hz | width (ms) | MDF (Hz) |
|---|---|---|---|---|---|---|---|---|
| SOL, the original | 5% | 195, 10.6 Hz | 4.25 | 0.0129 | 0.77 | 0.016 | 2.0 to 2.4 | 120.4 ± 3.2 |
| SOL, τ 2 ms | 5% | 172, 10.4 Hz | 3.40 | 0.0135 | 0.60 | 0.010 | 3.4 | 129.4 ± 3.2 |
| SOL, τ 5 ms | 5% | 146, 10.3 Hz | 2.54 | 0.0135 | 0.44 | 0.005 | 3.9 to 5.4 | 139.9 ± 5.4 |
| SOL, spread 2 ms | 5% | 194, 10.7 Hz | 4.23 | 0.0126 | 0.67 | 0.011 | 2.9 to 3.4 | 125.3 ± 1.7 |
| SOL, spread 5 ms | 5% | 194, 10.7 Hz | 4.23 | 0.0118 | 0.41 | 0.002 | 5.4 to 5.9 | 133.8 ± 5.7 |
| SOL, spread 10 ms | 5% | 194, 10.6 Hz | 4.23 | 0.0078 | 0.31 | 0.000 | 8.3 to 9.8 | 143.9 ± 7.9 |
| SOL, the original | 20% | 422, 15.8 Hz | 20.25 | 0.0058 | 1.18 | 0.013 | 2.0 | 124.4 |
| SOL, spread 10 ms | 20% | 423, 15.6 Hz | 20.21 | 0.0036 | 0.32 | 0.001 | 6.8 | 149.0 |
| MG, the original | 5% | 71, 10.7 Hz | 4.25 | 0.0130 | 0.74 | 0.014 | 2.0 to 2.4 | 137.9 ± 5.5 |
| MG, τ 2 ms | 5% | 64, 10.2 Hz | 3.40 | 0.0139 | 0.58 | 0.010 | 3.4 to 3.9 | 144.1 ± 7.2 |
| MG, τ 5 ms | 5% | 53, 10.1 Hz | 2.54 | 0.0131 | 0.42 | 0.004 | 4.4 to 5.4 | 154.2 ± 6.3 |
| MG, spread 2 ms | 5% | 70, 10.7 Hz | 4.23 | 0.0128 | 0.63 | 0.010 | 3.4 | 141.9 ± 6.6 |
| MG, spread 5 ms | 5% | 70, 10.5 Hz | 4.23 | 0.0112 | 0.43 | 0.002 | 4.9 to 5.4 | 147.2 ± 6.4 |
| MG, spread 10 ms | 5% | 71, 10.4 Hz | 4.23 | 0.0086 | 0.31 | 0.000 | 5.9 to 9.3 | 153.0 ± 4.0 |
| MG, the original | 20% | 160, 15.5 Hz | 20.25 | 0.0060 | 1.12 | 0.012 | 2.0 | 145.3 |
| MG, spread 10 ms | 20% | 161, 15.5 Hz | 20.21 | 0.0043 | 0.29 | 0.000 | 7.3 | 155.1 |
| LG, the original | 5% | 31, 10.8 Hz | 4.25 | 0.0116 | 0.83 | 0.015 | 2.0 to 2.4 | 157.8 ± 5.7 |
| LG, τ 2 ms | 5% | 26, 11.5 Hz | 3.40 | 0.0137 | 0.61 | 0.009 | 3.4 | 160.6 ± 7.0 |
| LG, τ 5 ms | 5% | 22, 11.0 Hz | 2.54 | 0.0130 | 0.43 | 0.006 | 4.4 to 4.9 | 174.6 ± 12.9 |
| LG, spread 2 ms | 5% | 29, 10.9 Hz | 4.23 | 0.0102 | 0.71 | 0.010 | 2.9 to 3.4 | 155.8 ± 9.2 |
| LG, spread 5 ms | 5% | 29, 10.9 Hz | 4.23 | 0.0105 | 0.38 | 0.001 | 3.4 to 5.9 | 155.4 ± 10.0 |
| LG, spread 10 ms | 5% | 29, 11.1 Hz | 4.23 | 0.0073 | 0.27 | 0.000 | 6.8 to 9.8 | 158.4 ± 5.1 |
| LG, the original | 20% | 69, 15.6 Hz | 20.25 | 0.0070 | 0.97 | 0.011 | 2.0 | 148.4 |
| LG, spread 10 ms | 20% | 69, 15.7 Hz | 20.21 | 0.0041 | 0.34 | 0.000 | 3.9 | 148.7 |
| TA, the original | 5% | 56, 9.1 Hz | 4.85 | 0.0089 | 0.69 | 0.010 | 2.0 | 135.1 |
| TA, spread 10 ms | 5% | 57, 9.0 Hz | 4.89 | 0.0063 | 0.27 | −0.001 | 9.3 | 135.6 |
| TA, the original | 20% | 109, 14.5 Hz | 19.48 | 0.0045 | 1.01 | 0.008 | 2.0 | 143.0 |
| TA, spread 10 ms | 20% | 109, 14.5 Hz | 19.56 | 0.0039 | 0.34 | 0.001 | 6.3 | 152.2 |

The units are those that fire through the window and the rate their median; the width is that at half
height of the mean histogram of the pairs, the lowest and the highest of the seeds; the MDF, mean ±
standard deviation of the seeds. At 5% the original has seeds 1 to 3 and the variants seeds 1 and 2;
at 20% and in the TA (A11), seed 1 only, the original being the stored run of section 21.

People (section 21.2, 10 to 50% MVC): E±1 is 0.08 to 0.53 of E, and the coherency from 100 to 200
Hz −0.003 to 0.009; the MDF, de Freitas and Kohn (2024), 121.4 ± 18.6 Hz in the soleus, 122.9 ±
20.9 in the MG and 133.5 ± 23.0 in the LG at 5% MVC.

- **The spread of the delays widens the peak and leaves the rest.** With 5 ms, E±1 is 0.38 to 0.43 of
  E and the coherency from 100 to 200 Hz 0.001 to 0.002; with 10 ms, 0.27 to 0.31 and 0.000, and at
  20% 0.29 to 0.34 and 0.000 to 0.001; the TA the same (0.27 and 0.34). Both are within the people.
  The units, their rates and the torque stay within 2% of the original. 2 ms is not enough: 0.63 to
  0.71, and 0.010 to 0.011.
- **E falls as the peak widens**, part of it now beyond ±4.9 ms: with 5 ms, 0.0118 in the soleus
  (people 0.0038 to 0.0059), 0.0112 in the MG (0.0082 to 0.0141) and 0.0105 in the LG (0.0154 to
  0.0157); with 10 ms, 0.0078, 0.0086 and 0.0073. The soleus keeps more synchrony than the people in
  all; that excess is of the amount, not of the width, and the option does not touch it.
- **A slower conductance widens the peak too, but recruits fewer units.** With τ 5 ms and the same
  charge per spike E±1 is 0.42 to 0.44 of E and the coherency 0.004 to 0.006, within the people, but
  the soleus has 146 units firing instead of 195 and the torque falls from 4.25 to 2.54% MVC: the
  command would have to be calibrated again, and the MDF would move with the units recruited as well
  as with the synchrony. The kinetics is already a parameter of the scenario (`MARKOV_TYPE`), where
  it changes every excitatory synapse of the motoneuron, so it needs no option. τ 2 ms is not enough
  (0.58 to 0.61, and 0.009 to 0.010).
- **The width of the peak.** At half height, 2.0 to 2.4 ms in the original, 3.4 to 5.9 with a spread
  of 5 ms and 5.9 to 9.8 with 10 ms at 5% (3.9 to 7.3 at 20%). In people, Datta, Farmer and Stephens (1991, J Physiol 432:401,
  from the abstract) give a mean duration of the synchronization of 10.3 ms in the MG (3.5 to 21.7)
  and 13.5 in the TA (3.0 to 25.0); the abstract does not say how the duration was measured, so it
  is not the measure used here.
- **What it does to the median frequency of the EMG.** Seed by seed against the original, at 5% the
  soleus rises 6 and 18 Hz with 5 ms and 15 and 29 with 10 ms (seeds 2 and 1), the MG 9 to 11 and 13
  to 18, the LG −3.0 to 3.5; at 20% with 10 ms, the soleus 25 Hz, the MG 10 and the LG 0.3; the TA 0.5
  and 9 Hz at 5 and 20%. With 10 ms the soleus at 5% is 143.9 ± 7.9 Hz, near the 142.5 ± 3.3 that
  section 21.2 had from the EMG rebuilt with the coherency of people, and 22 Hz above the people;
  the MG, at 153.0 ± 4.0, is above the 145.9 ± 3.1 rebuilt, a gap that was not examined.
- **Where the spread comes from was not measured.** No source read gives the spread of the delays of
  the synapses of one fibre on the motoneurons. The option stands for any dispersion of the arrival
  of the input the units share, without saying where it comes from: the branches of one fibre, or
  fibres that fire close together but not at once (the fibres of the tract of ReMoto are independent
  processes). Its value is chosen against the trains of people, not measured, so against those
  trains it is not an independent test.

**The option.** `tractSynapticDelay` ("DT:type" → a spread from 0 to 20 ms; the *Spread of the
delays* field of the *Descending Commands* screen; engine `tsd1`) gives each synapse of the tract
on a motoneuron the delay of its type plus a number drawn once for it, uniform from 0 to the spread,
from a generator of its own (derived from the seed of the subject when there is one). The same
synapses are drawn with the same conductances, and every other draw is that of the run without the
key (`TractSynapticDelayTest`); 0, or no key, is the original, and the references of the public
scenarios do not change.

**A defect found on the way.** The synapses of one compartment of a neuron (excitatory or
inhibitory, on the soma or on the dendrite) share one queue of the spikes received, and the
original takes them out in the order they were fired, not in that of their arrival: right only
while all the synapses of the group have the same delay. Where they do not, a spike through the
short delay waits for one fired before it through a longer delay, and starts when that one does.
Two public scenarios (2026-12-22) have groups with different delays, all on the dendrite of the
motoneurons: `modelo-completo` (synapses at 0.3 ms with those of the group II interneurons at 5 ms,
4.3 in the TA) and `projectfr-postural-control` (0.3 and 5 ms). A group whose delays the option
draws takes the spikes in the order of their arrival. The others were fixed later, by the authors'
choice, in engine `sqo2` (section 21.5, issue #172).

**What is left to the authors** (section 3 of the CONSTITUTION): the option is off by default and
no clone uses it. Whether a clone uses it, with which spread, and the `DUR_EMG` it would then need
(the soleus moves above the people), is their choice.

### 21.5 The queue of the synapses: a spike that waits for one of another delay (issue #172)

**Fixed in engine `sqo2`**, by the authors' choice (21/12/2026): a correction, not an option.

**The defect** (section 21.4). The synapses of one compartment of a neuron share one queue of the
spikes received, taken out in the order they were fired, and only the first one is looked at. Where
the delays of a group differ, a spike through the short delay waits for one fired before it through
the long one, and starts with it. Two public scenarios (2026-12-22) have such groups, the twelve groups
of excitatory synapses on the dendrite of the S, FR and FF motoneurons of the four muscles, where the
group II interneurons (`IN gII-MN`, 5 ms; 4.3 ms in the TA) meet the Ia afferents, the noise and the
tracts (0.3 ms): `modelo-completo` and `projectfr-postural-control`. In the second the group II
interneurons of the flexors are off, so only the triceps surae has them.

**The Fortran.** projectFR has the same queue: in `Synapse.f90`, `receiveSpike` appends the synapse
to one queue per summed conductance of a compartment, and `computeConductance` takes from the head
and stops at the first spike that has not arrived. ReMoto_AIDP has the same file. In both, the 769
delays of the configuration files (`.rmto`) are 0.3 ms, the group II interneurons of the
PosturalControl example included, so there the order of firing is that of arrival and the defect
never acts. The 5 and 4.3 ms are those of configuration 24 of the database of the original ReMoto in
Java. The Fortran is therefore no numerical reference for the choice.

**The fix.** A group with more than one delay keeps one queue per delay, each in the order the spikes
were fired, and starts the head that arrives first, so a spike waits only for those fired before it
through its own delay. A group with one delay keeps the one queue of the original, spike for spike
(`SynapseQueuePerDelayTest`). It came first as an option of the scenario, `synapseQueueOrder`
(`sqo1`, never released), to measure it.
- **A single queue by arrival is not the same.** It was tried first, as the groups of section 21.4
  have it. Interneurons fire at instants interpolated within the step, and their spikes are
  delivered in the order of the neurons, so a later spike can stand first in the queue. Ordered by
  arrival, the sums of a group change order even with one delay.
- **Made the default in a copy of the repository**, the single queue changed the 40 ms references
  of five public scenarios: the two above, and `ia880-h-reflex-conditioning`,
  `projectfr-mn-pool-renshaw` and `remoto-44-identsolrenshaw`, which have one delay per group. The
  queue per delay changed only the two (PublicScenariosTest), and so does `sqo2`; their references
  at 40 ms and at full duration were remade. At their full durations the other 82 stay the same by
  construction, since a group with one delay runs the code of the original.

**The effect.** Each scenario with the queue of the original and with the queue per delay (the option
`"fired"` and `"arrival"`), seeds 1 to 3, step 0.05 ms, Intel i5-10210U, Java 25.0.2:
- `projectfr-postural-control` at 3 of its 12 s (the body passes −5° at about 1.7 s), on engine
  `…-tsw1-mfo1-fdp1-tsd1-sqo1`. The `tsw2` of issue #171 and the `nsw1` of issue #168 do not touch
  it (its references did not change with them), and its reference at 40 ms with `"arrival"` is the
  one of `sqo2`.
- `modelo-completo` at its 2 s, twice: on that engine, and again on `…-tsd1-sqo1-nsw1`, since
  `nsw1` gave each Renshaw cell its own spontaneous firing and changed the scenario (section 11.1).

Changes from the queue of the original to the queue per delay, over the three seeds:

| | `modelo-completo`, before `nsw1` | `modelo-completo`, on `nsw1` | `projectfr-postural-control` |
|---|---|---|---|
| first spike of a motoneuron that differs | at 57 to 58 ms | at 57.3 to 58.2 ms | at 57 ms |
| spikes of the motoneurons, SOL | −8 to −16% (1918–2103 → 1759–1783) | −5.1 to +6.0% (2285–2442 → 2169–2554) | −1 to −2% (5875–5958 → 5816–5847) |
| MG | −4 to +5% (108–162) | +5 to +14% (114–195 → 130–209) | −5.5 to −13% (802–854 → 704–768) |
| LG | −32 to +27% (54–76 → 52–95) | −15 to +19% (84–105 → 80–102) | −11 to −19% (237–251 → 193–223) |
| TA | the same spikes (99 to 100%) | −12 to +9% (188–287 → 166–298) | 0 to −8% (1179–1211 → 1094–1177) |
| mean force, SOL | −7 to −14% (332–355 → 304–309 N) | −2.7 to +4.7% (369–386 → 365–401 N) | −1.5 to −2.8% (372–375 → 362–368 N) |
| MG, LG, TA | 0 to +0.5%; −10 to +8.5%; −0.2 to −0.1% | +0.3 to +1.5%; −11 to +6%; −2.1 to +1.7% | −6 to −11%; −11 to −15%; −5 to −11% |
| the angle of the ankle passes −5° | 1.5 to 9 ms later (1810–1829 → 1819–1831 ms) | 40 ms earlier to 20 ms later (1716–1798 → 1758–1805 ms) | 17 to 36 ms later (1694–1701 → 1718–1730 ms) |
| M waves of the SOL, MG and LG at 1 s | the same | the same | (no stimulus) |
| motoneurons of the SOL 20 to 60 ms after the pulse | 11, 11, 0 → 0, 6, 13 | 42, 191, 45 → 129, 215, 0 | (no stimulus) |

- **In `projectfr-postural-control` every seed goes the same way**, beyond the spread of the seeds
  (the fall at 1694 to 1701 ms with the queue of the original). Where the group II interneurons
  fire, the fix takes away a synchrony that the defect made: spikes through 0.3 ms that wait for a
  spike of an interneuron start together with it, and their conductances add up at one instant.
- **In `modelo-completo` the direction went away with `nsw1`.** Before it, 1945 of the 2007 spikes of
  the soleus (seed 1) came in the first 200 ms, with the burst of the group II interneurons of the
  extensors (1404 of their 1435 spikes), and the fix took 8 to 16% of the spikes of the soleus. On
  `nsw1`, with the Renshaw cells at half their former rate, the spikes of the soleus in the first
  200 ms change −6.7 to +5.5%, the group II interneurons of the extensors fire as many
  (1388–1409 → 1390–1426), and every change stays within the spread of the seeds (the soleus 2285 to
  2442 spikes, the fall at 1716 to 1798 ms). Why the direction went away is not tested.
- **The TA of `modelo-completo`** did not move before `nsw1`, although its group II interneurons fire
  (830 spikes in seed 1); on `nsw1` its spikes change −12 to +9%. In
  `projectfr-postural-control`, the TA, with its interneurons off, changes only through the
  movement of the body.
- **The reflex at 1 s.** The M waves are the same. The units of the soleus that fire 20 to 60 ms
  after the pulse change in both directions between seeds, before `nsw1` and on it: the reflex of
  this scenario varies with the seed, with or without the fix.
- **No validated row moves.** Neither scenario reproduces a measurement of people:
  `modelo-completo` shows every element of the model, with rates chosen for that, and
  `projectfr-postural-control` is one trial of the example of projectFR. No row of the matrix of
  validity uses them.

**The authors' choice** (section 3 of the CONSTITUTION; 21/12/2026). The queue per delay became the
engine's, as a correction (`sqo2`), and the option went away. The references of the two scenarios at
40 ms and at full duration were remade; the other 82 are identical.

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
**ReMoto.** The public scenario E7, `spindle-passive-stretch`: the spindle of the soleus, the Hill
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

## 23. The torque of the ankle against open data: variability, EMG against torque, force–velocity, force–length and the share of the triceps surae

**What is compared (issue #100).** Five measures of the torque of the ankle, each against open
recordings of people: the variability of the torque of the tibialis anterior (TA) on isometric
plateaus at 10, 25 and 50% MVC; its EMG against its torque on those plateaus, and the delay of the
torque on the EMG when the torque follows a sinusoid; the torque in isokinetic dorsiflexion at 30,
90 and 300 °/s (force–velocity); the maximal torque at each angle of the ankle (force–length); and
the share of the activation among the soleus (SOL) and the two gastrocnemii (MG, LG) from 10 to 70%
MVC. The first three are compared with Bradford, Tweedell and Leahy (2023, Sci Data 10:434; OSF
9s3u6, CC0, `datasets/bradford2023.md`), the last with Crouzier et al. (Zenodo 5003879, CC0,
`datasets/crouzier.md`). The fourth was to be compared with AnkleImage (Zhang et al., 2024;
BioImage Archive S-BIAD1482, CC BY 4.0, `datasets/ankleimage2024.md`), whose files turned out not
to hold it (23.4). No file of either dataset, nor anything derived from AnkleImage, is in this
repository.

**To replicate it:** `python/examples/ankle_torque.py run --out FOLDER`, then `people --out FOLDER
--bradford DIR --crouzier DIR --ankleimage DIR`, then `report --out FOLDER`, runs the 87 runs below,
measures the people with the same code and regenerates the tables (about 1 h 10 min one at a time
on a desktop of 12 threads; `people`, about 1.5 min, with the readers of `pyremoto.datasets`).

- **The people of Bradford et al.** Six people (S01 to S05 and S07; the seventh has no file), the
  dorsiflexion of the dominant leg on a Biodex, the hip at 85° and the knee 40° below full
  extension, the ankle locked at 15° of plantar flexion for the maximal contractions and the
  plateaus. Four fine wires in the TA, at 10 kHz; the torque in % MVC on the plateaus and the
  sinusoids, in N·m in the maximal isometric (`DFMVC`) and isokinetic (`ISOK`) files, at 1 kHz. The
  plateaus last 20 s (3 to 5 a level; two files of one person named 25% hold a target of 10% and
  count at 10%, one file ends before its plateau and is left out); the sinusoid goes from 0 to the
  level at 0.2 Hz for six periods; the isokinetic movement goes from about 25° of plantar flexion to
  about 15° of dorsiflexion, five times a speed, with the foot relaxed on the way back. The people
  track a target on a screen.
- **The people of Crouzier et al.** Twenty people (10 women), isometric plantar flexion at 0°, the
  RMS of the surface EMG of the GM, GL and SOL in % of that of the maximal contraction, every 10%
  of a ramp from 10 to 70% MVC and on a plateau at 20%: summary values per person, processed by the
  study.
- **ReMoto.** The public scenarios A11 (`recruitment-ta-trapezoid`) and A12
  (`recruitment-triceps-trapezoid`):
  - *plateaus*: A11 as published, the rate of its tract held constant for 12 s at the value that
    gives 10, 25 and 50% of the maximal torque of the model (18.97 N·m; the calibration of section
    15, linear between its points: 121.894, 150.673 and 193.493 spikes/s); seeds 1 to 5;
  - *sinusoid*: A11 with the rate of the tract following, point by point through the same
    calibration, a target from 0 to 10, 25 and 50% at 0.2 Hz, after 2 s at the base; 22 s; seeds 1
    to 3;
  - *isokinetic*: A11 with the Hill muscle of `estiramento-tornozelo` (`cdMuscleModel` "hill") and
    the tract in a Poisson process at 250 spikes/s, the maximal contraction of section 15; the ankle
    held at −25° (plantar flexion) for 1 s and then taken at 30, 90 or 300 °/s to +15°
    (`cdJointModel` "imposed"); seed 1;
  - *angles*: the same maximal contraction at a fixed angle from −25 to +15° every 5°, of A11 and of
    A12 (the knee extended), each with the Hill muscle and with the muscle of the scenarios (the
    second-order system, SOCDS); 2.5 s, the mean of the last second; seed 1;
  - *triceps*: A12 as published with the tract constant at 10 to 70% of its maximal torque (180.7
    N·m; section 15) and at the maximal contraction; 5 s, from 2 to 5 s; seeds 1 to 3.

  Step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`, on an AMD
  Ryzen 5 7500X3D with 12 threads, Windows 11 and Java 25.0.5.
- **The measures, the same code for both** (`ankle_torque.py`): the torque through `steady`
  (low-pass of 25 Hz, order 4, zero phase; the regression line removed), over the middle 10 s of the
  plateau in people and from 2 to 12 s in ReMoto; its spectrum by Welch's method at 1 kHz, segments
  of 5 s with half overlap (0.2 Hz), the share of the power below 1 Hz and the median frequency
  from 0.2 to 15 Hz; the RMS of the EMG over the same window after a zero-phase band-pass of 20 to
  2000 Hz of order 4. A value of the people is the median of the trials of a person; the tables give
  the median of the people and, in brackets, their range; those of ReMoto, the median of the seeds
  and their range.
- **Few seeds.** The plateaus have five seeds, the sinusoids and the triceps three, the isokinetic
  and the angle runs one. A seed draws the thresholds, the trial and the MUAPs again but not the
  positions of the units in the muscle (section 21), so the spread of the seeds is not that of the
  people.

### 23.1 The variability of the torque on the plateaus

| level | | mean (% MVC) | CV (%) | SD (% MVC) | power below 1 Hz | median frequency (Hz) |
|---|---|---|---|---|---|---|
| 10% | people (6) | 10.0 [9.8–10.2] | 2.84 [2.04–5.40] | 0.287 [0.204–0.536] | 0.37 [0.22–0.50] | 1.9 [1.0–4.7] |
| 10% | ReMoto (5) | 9.4 [9.0–10.5] | 2.87 [2.38–3.09] | 0.270 [0.251–0.292] | 0.65 [0.59–0.68] | 0.8 [0.8–1.0] |
| 25% | people (6) | 24.7 [24.6–25.5] | 1.70 [1.09–2.96] | 0.423 [0.268–0.754] | 0.51 [0.35–0.71] | 0.8 [0.6–1.2] |
| 25% | ReMoto (5) | 25.0 [23.2–27.3] | 1.64 [1.53–1.76] | 0.401 [0.357–0.456] | 0.60 [0.47–0.69] | 1.0 [0.8–1.4] |
| 50% | people (6) | 49.1 [48.2–49.9] | 1.77 [0.91–3.29] | 0.874 [0.453–1.582] | 0.66 [0.55–0.77] | 0.6 [0.4–0.8] |
| 50% | ReMoto (5) | 49.0 [48.8–50.8] | 1.24 [0.87–1.40] | 0.605 [0.427–0.701] | 0.53 [0.47–0.65] | 1.2 [1.0–1.4] |

**The size of the fluctuations reproduces.** The CV and the SD of ReMoto are inside the range of
the six people at every level, at their median at 10 and 25% and in the lower half at 50% (CV 1.24
against a median of 1.77). From 25 to 50% the CV of ReMoto keeps falling, 1.64 to 1.24%; that of
the people stays, 1.70 to 1.77%. The mean torque is set by the calibration of section 15, made on
the model, not on these people.

**The spectrum does not.** In ReMoto the power below 1 Hz falls with the level (0.65, 0.60, 0.53)
and the median frequency rises (0.8 to 1.2 Hz); in people the share rises (0.37, 0.51, 0.66) and the
median frequency falls (1.9 to 0.6 Hz). At 10% ReMoto has more of its power below 1 Hz than any of
the six (0.59 to 0.68, against 0.22 to 0.50); at 50% its median frequency is above every one of
them (1.0 to 1.4 Hz, against 0.4 to 0.8 Hz). The people correct what they see on a screen and
ReMoto's command is a constant rate; whether those corrections put the people's power above 1 Hz at
10% is a hypothesis, not tested.

### 23.2 EMG against torque, and the delay of the torque in the sinusoid

| | n | exponent of the RMS against the torque | RMS at 10% / at 50% | RMS at 25% / at 50% |
|---|---:|---|---|---|
| people, fine wires | 4 | 0.69 [0.39–1.12] | 0.34 [0.17–0.52] | 0.62 [0.60–0.65] |
| ReMoto, surface EMG (`emg-bruto-TA`) | 5 | 0.88 [0.76–0.91] | 0.26 [0.22–0.30] | 0.56 [0.52–0.67] |

- **The exponent** is the slope of the line of the logarithms of the RMS and of the mean torque over
  the plateaus. A wire counts if its RMS on the plateaus at 10% is at least twice its RMS at rest
  (before the ramp) and it is not stuck at the end of its range (one channel of one person is a
  square wave between −5 and 5); a person gives the median of its wires. Four of the six have such
  a wire (1 to 4 wires each); in the other two no wire reaches, over their plateaus at 10%, twice
  its rest.
- **ReMoto is inside the range of the four**, but the two are not the same measure: a fine wire
  records the few units near its tip, and the surface EMG of ReMoto sums the MUAPs of all the active
  units of the muscle. ReMoto has no intramuscular EMG, so what the agreement shows is open.

The delay of the torque on the envelope of the EMG (rectified after the band-pass, low-pass of 5
Hz), the lag of the peak of their cross-correlation, from the end of the first period to the end of
the target in people and from 7 to 22 s in ReMoto; a wire counts if that peak is at least 0.5. The
last column is the delay of the torque of the people on their target, by the same cross-correlation:

| level of the sinusoid | people (ms) | n | ReMoto (ms), seeds 1 to 3 | people: the torque on the target (ms), 6 people |
|---|---|---:|---|---|
| 10% | 214 [0–243] | 4 | 117 [116–128] | 16 [−78–57] |
| 25% | 200 [44–236] | 4 | 113 [110–117] | 0 [−25–55] |
| 50% | 208 [0–234] | 4 | 107 [95–112] | −6 [−62–20] |

**The delay of ReMoto is about half that of three of the four people and above that of the fourth.**
Three people give 187 to 243 ms at every level; in the fourth the torque follows the EMG of its two
wires by 0 to 44 ms, at all three levels. In ReMoto it is 95 to 128 ms. The people's torque stays
within 80 ms of the target, ahead of it or behind, so in those three their EMG leads the target by
170 to 270 ms. Why the delay of ReMoto is shorter is a hypothesis, not tested: the twitch of its
units may rise and fall faster than that of the people's TA, or the envelope of a fine wire may lead
that of the whole muscle.

### 23.3 Force–velocity: the isokinetic dorsiflexion

The maximal isometric torque of the people, the best of their `DFMVC` file at 15° of plantar
flexion: 43.5 [30.5–52.5] N·m. That of ReMoto at −15° (the same angle): 8.86 N·m with the Hill
muscle, 17.34 N·m with the muscle of the scenario (18.97 N·m in the calibration of section 15, at
0°). Both are below every person, the Hill muscle by 3.4 to 5.9 times: at its optimal length (at
−5°) it develops 238 N, 0.35 of its maximal force (674 N), because the maximal command recruits
only its slow units (section 23.6). The ratios below are to each one's own maximal torque at that angle.

| speed set (°/s) | people: speed at the peak (°/s) | people: peak / maximal | people: 10° after the start / maximal | ReMoto: at −15° / maximal at −15° | ReMoto: velocity of the muscle at −15° (m/s) | ReMoto: peak / maximal (angle of the peak) |
|---|---|---|---|---|---|---|
| 30 | 29 [29–29] | 0.67 [0.54–0.76] | 0.66 [0.52–0.75] | 0.78 | −0.021 | 0.86 (−3.9°) |
| 90 | 85 [79–87] | 0.52 [0.39–0.58] | 0.50 [0.39–0.57] | 0.55 | −0.061 | 0.83 (−25°) |
| 300 | 114 (the channel saturates) | 0.44 [0.34–0.50] | 0.40 [0.31–0.47] | 0.23 | −0.183 | 0.76 (−25°) |

- **The torque at the same angle and speed** is the comparison: in people 10° after the footplate
  starts to move, about 15° of plantar flexion; in ReMoto at −15°, 10° after the start, where the
  imposed speed has held for 10°. The peak of ReMoto at 90 and 300 °/s is at the start of the
  movement, before the muscle shortens through its tendon, so it is not the people's peak.
- **It reproduces at 90 °/s** (0.55, inside 0.39 to 0.57) **and does not at 30 °/s**: ReMoto loses
  22% of its torque, the people 34% (25 to 48%), and 0.78 is above every person. The muscle of
  ReMoto shortens at 0.021 m/s there, 0.31 of its optimal length per second, where the
  force–velocity curve of the Hill muscle gives 0.78 of the isometric force in the slow fibres and
  0.84 in the fast ones: the loss of ReMoto is that curve. That the people lose more for a reason
  other than the muscle, such as a lower voluntary drive in the shortening contraction, is a
  hypothesis, not tested.
- **At 300 °/s it is open:** the velocity channel of the dataset saturates at about 127 °/s (126 to
  127 in the files), and the article sets that speed as "300° or maximal". The footplate of the
  people passes 127 °/s and their peak comes at 114 °/s, while it is still speeding up; how fast it
  then goes is not in the files. 0.23 at 300 °/s in ReMoto is below every person (0.31 to 0.47).

### 23.4 Force–length: the maximal torque against the angle

The maximal contraction (Poisson 250 spikes/s) at each angle, the mean of 1.5 to 2.5 s, seed 1;
the torque of the triceps surae is a plantar flexion, given here without its sign:

| angle (°) | TA, Hill (N·m; over the highest) | TA, SOCDS | triceps surae, Hill | triceps surae, SOCDS |
|---|---|---|---|---|
| −25 | 7.58; 0.78 | 16.10; 0.83 | 64.17; 0.60 | 187.14; 0.99 |
| −20 | 8.19; 0.84 | 16.74; 0.86 | 73.33; 0.68 | 188.48; 1.00 |
| −15 | 8.86; 0.91 | 17.34; 0.89 | 82.30; 0.77 | 188.37; 1.00 |
| −10 | 9.46; 0.97 | 17.88; 0.92 | 90.77; 0.85 | 186.87; 0.99 |
| −5 | 9.77; 1.00 | 18.36; 0.95 | 98.24; 0.92 | 184.03; 0.98 |
| 0 | 9.62; 0.98 | 18.76; 0.97 | 104.06; 0.97 | 179.90; 0.96 |
| 5 | 9.25; 0.95 | 19.08; 0.98 | 107.35; 1.00 | 174.57; 0.93 |
| 10 | 8.76; 0.90 | 19.30; 1.00 | 105.53; 0.98 | 168.09; 0.89 |
| 15 | 8.19; 0.84 | 19.39; 1.00 | 97.84; 0.91 | 160.54; 0.85 |

- **With the Hill muscle** the torque of the TA is highest at −5° (the muscle at 0.99 of its
  optimal length) and falls to 0.78 of that at −25° and 0.84 at 15°; that of the triceps surae is
  highest at 5° (the soleus at 0.97 of its optimal length) and falls to 0.60 at −25° and 0.91 at
  15°. The gastrocnemii of A12 have the moment arms of the knee extended only.
- **With the muscle of the scenarios** the force of each muscle is the same at every angle (440.2 N
  in the TA, 3014 N in the soleus) and the torque follows the moment arms alone: that of the TA
  rises toward dorsiflexion, that of the triceps surae is highest at −20° and falls toward
  dorsiflexion.
  The force–length relation is absent from A11 and A12 as published.

**The people's side is not in the open files.** The article of AnkleImage describes, at each of
seven angles of the pedal (−15 to 15°), three trials to the maximal contraction held 2 s and three
trials of two guided ramps; the files of tasks 1 (dorsiflexion) and 2 (plantar flexion) hold three
trials per angle. In those that carry the target of the ramps (a second column of the load cell),
it is the same at every angle of a subject (1.2 V in task 1; 1.4 to 1.6 V in task 2), and the peaks
follow it; in those that do not, the peaks hardly change with the angle (task 1, subject A01: 1.9
to 2.3 V at every angle). A maximal torque at each angle cannot be read from them, so the
force–length relation of ReMoto is reported alone, as a measure of the model; comparing it needs a
dataset with maximal contractions at several angles.

### 23.5 The share of the heads of the triceps surae

Twenty people of Crouzier et al. against A12 with a constant command, seeds 1 to 3, from 2 to 5 s:
the RMS of each muscle in % of that of the maximal contraction (in ReMoto, Poisson 250 spikes/s in
the same seed; after a band-pass of 20 to 1000 Hz of the surface EMG; the people's as the study
processed it); median [range]:

| level | people GM | people GL | people SOL | ReMoto MG | ReMoto LG | ReMoto SOL | ReMoto torque (% MVC) |
|---|---|---|---|---|---|---|---|
| 10% | 6.4 [2.6–13.7] | 3.8 [1.0–5.8] | 9.3 [3.6–16.2] | 13.1 [11.2–13.5] | 10.1 [9.4–11.2] | 14.4 [14.0–15.3] | 10.0 [9.3–10.0] |
| 20% | 11.8 [5.7–22.7] | 6.2 [1.8–12.5] | 15.2 [6.5–26.7] | 22.6 [22.6–24.6] | 19.2 [17.7–21.3] | 25.8 [24.0–27.1] | 19.8 [19.7–20.4] |
| 30% | 17.4 [10.2–28.8] | 9.8 [3.9–21.9] | 20.4 [8.1–38.6] | 31.5 [30.3–34.1] | 28.4 [26.9–28.6] | 36.8 [35.7–38.1] | 29.9 [29.7–30.2] |
| 40% | 23.7 [16.6–37.5] | 15.3 [7.8–31.8] | 27.6 [12.4–49.8] | 39.6 [39.2–42.8] | 34.8 [34.1–35.6] | 47.2 [45.2–47.3] | 39.6 [39.4–40.3] |
| 50% | 32.1 [22.6–46.3] | 23.7 [11.8–41.9] | 37.1 [18.5–61.0] | 45.8 [44.2–47.5] | 41.4 [41.0–41.6] | 56.9 [55.3–56.9] | 50.1 [49.1–51.0] |
| 60% | 42.6 [28.4–61.1] | 32.6 [17.3–62.1] | 46.3 [24.1–65.5] | 51.5 [48.7–58.5] | 50.7 [46.0–50.8] | 64.7 [62.1–65.6] | 59.9 [59.3–60.6] |
| 70% | 54.1 [40.0–73.9] | 49.8 [21.4–79.8] | 55.9 [39.2–89.9] | 58.9 [58.0–62.3] | 61.1 [55.2–61.1] | 73.2 [71.7–73.7] | 70.9 [70.6–71.2] |

- **The order of the heads reproduces from 10 to 50%:** the soleus highest and the lateral
  gastrocnemius lowest, as in the medians of the people. At 60 and 70% the two gastrocnemii of
  ReMoto come level (LG over MG 0.98 and 1.04, against 0.77 and 0.92 in the medians of the people).
- **The level of each does not, up to 40%:** the RMS of ReMoto rises nearly in proportion to its
  torque (13 to 14% of its maximum at 10% in the MG and the soleus, 59 to 73% at 70%), that of the
  people more slowly at first (6.4 and 9.3% at 10%). The LG of ReMoto is above every person from 10
  to 40% (10.1 at 10%, against 1.0 to 5.8), its MG above every one at 30 and 40%; from 50% all three
  are inside the range of the people, and the soleus is inside it at every level, in its upper part.
  Why the EMG of ReMoto rises almost in proportion to its torque was not tested. The plateau at 20%
  of the people gives nearly what their ramp gives at 20% (GM 11.0, GL 6.0, SOL 15.1).

### 23.6 Why the maximal torque of the TA is low: the command recruits only the slow units

**The maximal contraction of sections 15 and 23 recruits only the S units, and the Hill muscle
then develops 0.35 of its force** (issue #150). With the tract in a Poisson process at 250
spikes/s:
- of the TA, 243 to 246 of the 250 S units fire (median 22 to 23 Hz), 2 to 5 of the 50 FR, and
  none of the 50 FF (seeds 1 to 3);
- the S units hold 0.402 of the maximal force of the pool, their share of the sum of
  `gpeak · twTet`, and at those rates they give 0.85 of it;
- so both muscle models develop 0.347 to 0.355 of their maximum. In the Hill muscle that is the
  activation of 0.35 of section 23.3; in the SOCDS, 440 N of the 1268 N of the whole pool.

The torque of the Hill muscle at −15° then decomposes as 674 N (its maximal force) × 0.347 (the
activation) × 0.97 (the rest: force–length, pennation and the passive elements) × 3.89 cm (the moment arm, the
torque over the force) = 8.86 N·m.

**The measure.** A11 with the tract in a Poisson process at each rate, 2.5 s, the mean of 1.5 to
2.5 s, the ankle at −15°, seed 1 (seeds 1 to 3 at 250, 1000 and 2000 spikes/s, the range in
brackets). Step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1`.

A unit counts as active with one spike in that second; its rate is the median of the active
ones. The counts are those of the Hill runs; the SOCDS runs differ by at most 4 units, through the
spindles.

| tract (spikes/s) | S active (median Hz) | FR active | FF active | Hill: activation, S + F | Hill (N·m) | SOCDS (N) | SOCDS (N·m) |
|---|---|---|---|---|---|---|---|
| 250 | 243 (22) | 2 (9.5) | 0 | 0.343 + 0.004 | 8.86 [8.86–9.03] | 440 | 17.34 [17.34–17.71] |
| 400 | 250 (34) | 36 (18.5) | 0 | 0.400 + 0.114 | 13.28 | 655 | 25.78 |
| 600 | 250 (48) | 50 (39) | 27 (9) | 0.402 + 0.302 | 18.37 | 898 | 35.36 |
| 700 | 250 (57) | 50 (50) | 46 (24) | 0.402 + 0.443 | 22.19 | 1078 | 42.45 |
| 800 | 250 (65) | 50 (61) | 50 (42) | 0.402 + 0.540 | 24.81 | 1197 | 47.13 |
| 1000 | 250 (78) | 50 (78) | 50 (64.5) | 0.402 + 0.589 | 26.10 [26.00–26.10] | 1258 | 49.53 [49.33–49.53] |
| 2000 | 250 (90) | 50 (100.5) | 50 (92) | 0.402 + 0.597 | 26.33 [26.32–26.33] | 1268 | 49.95 [49.94–49.95] |

**The whole pool needs four times the rate, with S units at two to three times human rates.**
- The FF units start firing between 400 and 600 spikes/s and all fire from 800; the force reaches 0.99 of
  its maximum at 1000.
- At 800 to 1000 spikes/s the median S unit fires at 65 to 78 Hz and the median FF unit at 42 to
  65 Hz.
- In people the TA units fire at 28.1 ± 5.8 Hz at the MVC (Rubinstein and Kamen, 2005, J
  Electromyogr Kinesiol 15:536, doi 10.1016/j.jelekin.2005.04.001, 11 young adults). They reach
  at most 33.2 ± 14.7 Hz in a ramp to the MVC (Van Cutsem et al., 1997, Can J Appl Physiol 22:585,
  doi 10.1139/h97-038). The last units are recruited near 90% MVC (De Luca and Hostage, 2010,
  J Neurophysiol 104:1034, doi 10.1152/jn.01018.2009).

So in ReMoto, the drive that recruits the FF units drives the S units at two to three times the
rates of people: the pool cannot be recruited whole at human rates. At 250 spikes/s the S units
fire at 22 to 23 Hz, near people at the MVC, but the fast units stay silent.

**With the whole pool, the two muscles part.** At 1000 to 2000 spikes/s, at −15°:
- **The SOCDS** gives 1253 to 1268 N and 49.3 to 50.0 N·m. That is inside the range of the six
  people (30.5 to 52.5 N·m) and above their median (43.5).
- **The Hill muscle** gives 669 to 678 N and 26.0 to 26.3 N·m, below every person.

The two forces have different origins:
- The maximal forces of the Hill table, 674 N in the TA, 3586 in the soleus, 1306 in the medial
  and 606 in the lateral gastrocnemius, are those of Arnold et al. (2010, Ann Biomed Eng
  38:269, doi 10.1007/s10439-009-9852-5) within 2 N. There they are the physiological
  cross-sectional area times 61 N/cm²; that of the TA is 11.0 cm².
- That of the SOCDS is the sum of `gpeak · twTet` over the units, which has no source
  (`docs/current-version.md`: table 3 of Cisi and Kohn, 2008, no longer describes it). It comes
  near the sum of the four dorsiflexors of Arnold et al. (1274 N).

**The people's torque is that of all the dorsiflexors, ReMoto's that of the TA alone.** The
extensor digitorum longus and hallucis longus, and the peroneus tertius, pull with the TA:
- The TA has 57% of the cross-sectional area of the first three (10.9, 5.6 and 2.7 cm²; Ward et
  al., 2009, Clin Orthop Relat Res 467:1074, doi 10.1007/s11999-008-0594-8, 21 cadaver limbs).
- It has 51 to 58% of the maximal force of the dorsiflexors in Delp et al. (1990, IEEE Trans
  Biomed Eng 37:757, doi 10.1109/10.102791), in Arnold et al. (2010) and in Rajagopal et al.
  (2016, IEEE Trans Biomed Eng 63:2068, doi 10.1109/TBME.2016.2586891).
- At 57%, the share of the TA in the people's maximal torque is 24.8 N·m (17.4 to 29.9 over the
  six).

The Hill muscle with the whole pool, 26.0 to 26.3 N·m, is inside that range; the SOCDS gives twice
it. The share is an estimate: it takes the same moment arm and the same activation in the three
muscles, which these people's files do not have. And the moment arm of ReMoto, 3.9 cm at −15°,
does not change with the contraction. In people that of the TA is 0.9 to 1.5 cm longer at the MVC
than at rest (Maganaris, Baltzopoulos and Sargeant, 1999, Clin Biomech 14:661, doi
10.1016/S0268-0033(99)00018-2; Maganaris, 2000, J Biomech 33:375, doi
10.1016/S0021-9290(99)00188-8).

**The triceps surae is in the same state.** In A12 at 0° with 250 spikes/s, all the S units fire
and none of the FF units, in the soleus and in both gastrocnemii (FR: 24 to 26 of 50, 81 to 84 of
150 and 37 of 65). At 1000 spikes/s all fire:
- the SOCDS goes from 179.9 to 365.5 N·m;
- the Hill muscle goes from 104.1 to 180.3 N·m.

The 180.7 N·m of section 15 is therefore not the maximum of the triceps surae either. No
dataset of plantar flexion in N·m was compared.

**Force–velocity and force–length with the whole pool.** The isokinetic dorsiflexion and the
maximal torque at each angle of section 23.3 and 23.4, with the tract at 1000 spikes/s (the Hill
muscle, seed 1):

| speed set (°/s) | people: 10° after the start / maximal | ReMoto, 250 spikes/s | ReMoto, 1000 spikes/s | velocity of the muscle at −15° (m/s), 250 and 1000 |
|---|---|---|---|---|
| 30 | 0.66 [0.52–0.75] | 0.78 | 0.82 | −0.021 and −0.021 |
| 90 | 0.50 [0.39–0.57] | 0.55 | 0.61 | −0.061 and −0.056 |
| 300 | 0.40 [0.31–0.47] | 0.23 | 0.40 | −0.183 and −0.115 |

- **The fast fibres change the force–velocity.** With them the loss at 30 and 90 °/s is smaller,
  and both ratios are above every person. The agreement at 90 °/s of section 23.3 came from a
  muscle of slow fibres. At 300 °/s the ratio is at the people's median, but the speed of the
  people there is not in the files (section 23.3).
- **The optimal angle moves.** The maximal torque is highest at −10° (26.60 N·m) and falls to 0.86
  of it at −25° and 0.82 at 15°. With the slow units it was highest at −5°. The larger force
  stretches the tendon, so the muscle is shorter at each angle: 1.01 of its optimal length at −15°,
  against 1.10.

**The % MVC of the model.** The maximal torque of sections 15 and 23 is 0.35 of what the whole
pool gives: in the TA, 18.97 N·m. Their levels of 10 to 80% MVC are therefore 3.5 to 28% of the
whole pool, while the levels of people are fractions of a contraction of the whole TA. This
agrees with section 15, where at 70 and 80% the units of ReMoto fire 5 and 10 Hz below the
subject's. What it changes in the comparisons in % MVC of sections 15, 17 and 23 was not
measured.

**What the authors decided, and where the correction goes** (issue #150; section 3 of the
CONSTITUTION, with the scientific review of section 7 of CONTRIBUTING):
- **The maximal contraction of the scenarios stays the command of 250 spikes/s; the target is the
  whole pool at human rates.** In people the maximal contraction recruits the whole pool, the last
  units near 90% MVC, and the units fire at 28 to 33 Hz (the sources above). The model does not do
  both today. At 250 spikes/s the S units fire at human rates and the fast units stay silent; at
  800 to 1000 spikes/s the whole pool fires, with the S units at 65 to 78 Hz. A maximal contraction
  at 1000 spikes/s would give the torque through rates that people do not reach, and would move
  every level in % MVC of sections 15, 17 and 23. The correction is the recruitment along the
  pool: the thresholds, and the input of the tract along it. That is layer 3 of the recalibration
  (issue #152), with the rate of the TA at recruitment of section 15 (6.7 to 7.3 Hz, against 9.9
  to 16.8 Hz).
- **The maximal force of the TA is 674 N, that of the TA alone in Arnold et al. (2010).**
  - It has a source, 11.0 cm² times 61 N/cm², the same as the forces of the soleus and the
    gastrocnemii in the table of the Hill muscle.
  - It keeps the force of each unit that of a unit of the TA, the muscle whose EMG the model
    simulates.
  - Against the people's torque the model is compared through the share of the TA, 57% (Ward et
    al., 2009; 51 to 58% in Delp et al., Arnold et al. and Rajagopal et al.), an estimate. With the
    whole pool the Hill muscle gives 26.0 to 26.3 N·m, inside the share of the six people (17.4 to
    29.9).
  - The 1268 N of the SOCDS, without a source, are not taken. In the calibration of the pool the
    sum of `gpeak · twTet` aims at 674 N too, in a clone or an option.
- **What it costs.** In the tasks with an external load of dorsiflexion (the position task of
  issue #102, the perturbations of the ankle, the intrinsic stiffness of issue #144), the TA of the
  model carries alone what in people it shares with the other dorsiflexors: about 1/0.57 = 1.75
  times. Those comparisons need the load scaled by the share, or a note. That is a decision apart,
  not taken here.
- **No clone now.** With the pool as it is, the whole pool fires only at rates people do not reach
  (above), so a clone with the maximal torque corrected waits for the calibration of the pool. The
  clone or option, and its rows of the matrix, pass to layer 3 of issue #152.

No default of the model was changed.

### 23.7 The whole pool at the rates of people: the weight of the tract by size, and 674 N

**What makes the FF units need four times the command** (issue #159). Section 23.6 left the
correction to layer 3 of issue #152. Each variant below changes one factor of configuration 24, in
the TA only:
- **threshold**: the FR and FF units get the threshold of the last S unit;
- **size**: the FR and FF units get the soma, the dendrite and the membrane resistivities of the
  last S unit, so its input resistance;
- **weight by type**: the GMAX of the synapses of the tract, 600 nS in the three types, is raised
  in the FR and FF units;
- **`gKQ` × 2**: the GMAX of the afterhyperpolarization is doubled in the three types;
- **weight by size**: the synapses of the tract on each motoneuron are multiplied by
  (Rn0 / Rn)^k, with Rn its input resistance and Rn0 that of the last S unit. This is done on all
  the units, or with a floor of 1, which leaves the S units as they are ("floor" below).

**The measure.** A11 with the tract in a Poisson process at each rate of a grid of 25 spikes/s,
the Hill muscle at −15°, 2.5 s, the rates of 1.5 to 2.5 s, seed 1, step 0.05 ms. A unit counts as
active with 2 spikes or more in that second.
- The command is the lowest rate from which every unit fires.
- The first FR, the last S, the first FF and the last FF columns give where those units start, in
  % of that command.
- ρ is the rank correlation between the place of the unit in the pool and the rate at which it
  starts.

| variant | command (spikes/s) | median S (Hz) | Hill (N·m) | first FR | last S | first FF | last FF | ρ | FR before the last S | FF before the last FR |
|---|---|---|---|---|---|---|---|---|---|---|
| A11 as published | 800 | 65 | 24.81 | 31 | 31 | 66 | 88 | 0.980 | 1 | 0 |
| threshold | 675 | 55 | 24.24 | 37 | 37 | 70 | 85 | 0.980 | 1 | 3 |
| size | 375 | 32 | 22.46 | 67 | 67 | 87 | 80 | 0.968 | 3 | 1 |
| weight by type, 600/960/1380 nS | 500 | 41 | 23.56 | 35 | 50 | 65 | 95 | 0.957 | 19 | 10 |
| weight by type, 600/1200/1800 nS | 450 | 37 | 24.32 | 28 | 56 | 56 | 89 | 0.910 | 36 | 15 |
| `gKQ` × 2 | 800 | 42 | 24.20 | 31 | 31 | 66 | 88 | 0.980 | 1 | 0 |
| weight by size, k = 1, all the units | 375 | 39 | 24.44 | 40 | 33 | 60 | 80 | 0.921 | 0 | 0 |
| weight by size, k = 1, floor | 525 | 42 | 23.32 | 48 | 48 | 71 | 90 | 0.978 | 1 | 3 |
| weight by size, k = 1.5, floor | 425 | 35 | 23.54 | 59 | 59 | 76 | 88 | 0.971 | 6 | 2 |
| weight by size, k = 1.75, floor | 375 | 32 | 23.64 | 67 | 67 | 73 | 80 | 0.960 | 9 | 3 |
| weight by size, k = 2, floor | 325 | 28 | 23.46 | 77 | 77 | 77 | 85 | 0.927 | 22 | 4 |

- **The size sets the command.** With the input resistance of the last S unit, the FR and FF units
  all fire from 375 spikes/s, with the S units at 32 Hz. The threshold alone takes the command only
  from 800 to 675.
- **The afterhyperpolarization lowers the rates, not the command.** With `gKQ` doubled the S units
  fire at 42 Hz, at the same 800 spikes/s.
- **One weight per type mixes the types.** 19 to 36 FR units start before the last S unit. The
  first FR unit has the size of the last S unit, so one weight for the whole type gives it far more
  input than its neighbour.
- **A weight by size on all the units squeezes the S units.** Their weight is below 1, so the
  smallest start later: the whole S range starts between 27 and 33% of the command.
- **With the floor**, the S units keep the input of the original and all start by 250 spikes/s, as
  in A11. The F units get (Rn0 / Rn)^k. As k rises, the command and the rate of the S units fall,
  and the types overlap more. At k = 2 the first FR and the first FF units start together, at 77%
  of the command, in a burst, and 22 FR units start before the last S unit.

**What the authors chose** (issue #159; section 3 of the CONSTITUTION):
- **The weight by size with the floor, k = 1.75.** It is the option `tractSizeWeight`, off by
  default (engine `tsw1`, `docs/current-version.md`). The S units, which fire at the rates of people
  at 250 spikes/s, are left as they are. With k = 1.75 they fire at 32 to 34 Hz when the whole pool
  fires, in seeds 1 to 3; with 1.5, at 35 to 37 Hz.
- **No measurement gives the exponent**, nor the weight of the input of a tract by the size of the
  motoneuron: it is the choice of the authors among those measured.
- **The afterhyperpolarization is left to issue #160**, the rate of the TA at recruitment. That
  issue has to keep the S units at or below about 34 Hz at the maximal contraction.

**The force: 674 N.** In the SOCDS muscle the maximal force is the sum of `gpeak · twTet` over the
units: 1269.5 N in the TA of configuration 24 (the 1268 N of section 23.6 is the force at 2000
spikes/s).
- The clone takes the twitch tensions of the three types times 674 / 1269.54 = 0.5309, so the sum
  is 674 N, the force of the Hill muscle (section 23.6). They are stored with the 4 places that the
  columns of the original database keep and that the reader of the scenarios rounds to (0.008 to
  1.1414); the sum stays within 0.01 N of 674.
- In the Hill muscle the activation is the output of the units over Σ `gpeak · twTet`
  (`HillMuscle`), so a scale common to every unit does not change it.

**The clone** `recruitment-ta-maximal-calibrated` (A19) is A11 with:
- the tract in a Poisson process at a constant 400 spikes/s for 2.5 s;
- `tractSizeWeight` 1.75 in the TA;
- the twitch tensions times 0.5309.

It keeps the muscle of A11, the SOCDS, at 0°. 400 spikes/s is the lowest rate of the grid at which
every unit fires in seeds 1 to 3, with both muscles. Seeds 1 to 3, 1.5 to 2.5 s, the active units
counted as above, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw1`:

| tract (spikes/s) | active units of 350: Hill; SOCDS | median S; FR; FF (Hz) | Hill at −15°: activation | Hill at −15° (N·m) | SOCDS (N) | SOCDS at 0° (N·m) |
|---|---|---|---|---|---|---|
| 375 | 350, 349, 350; 350, 349, 348 | 32 to 33; 30 to 31.5; 27 to 30 | 0.875 to 0.899 | 23.03 to 23.64 | 589 to 606 | 25.10 to 25.83 |
| 400 | 350 in every run | 34; 32 to 35; 32 to 35 | 0.916 to 0.932 | 24.10 to 24.54 | 617 to 629 | 26.31 to 26.80 |
| 425 | 350 in every run | 35 to 36; 36 to 37.5; 37.5 to 40 | 0.943 to 0.955 | 24.83 to 25.14 | 636 to 644 | 27.09 to 27.43 |

**Against people:**
- **The rates.** The median S unit fires at 34 Hz and the FR and FF units at 32 to 35 Hz. People
  fire at 28.1 ± 5.8 Hz at the MVC (Rubinstein and Kamen, 2005), so this is one deviation above
  their mean, and at most at 33.2 ± 14.7 Hz in a ramp to it (Van Cutsem et al., 1997). In A11 the
  whole pool needs 800 spikes/s, with the S units at 65 Hz.
- **The torque.** At −15°, the angle of the people, the clone gives 24.10 to 24.54 N·m with the
  Hill muscle and 24.31 to 24.76 N·m with the SOCDS (617 to 629 N). Both are inside the share of
  the TA in the six people of Bradford et al. (2023), 17.4 to 29.9 N·m (57%, section 23.6).
- **The two muscles now agree.** At 400 spikes/s the SOCDS force over 674 N equals the Hill
  activation within 0.001. With the whole pool of A11, the SOCDS gave twice the Hill muscle (49.3 to
  50.0 N·m).
- **Not compared:** where in the force the last units start. In people that is near 90% MVC (De
  Luca and Hostage, 2010).

**Force–velocity and force–length in the clone.** The protocol of sections 23.3 and 23.4, with the
keys of the clone on A11 and the Hill muscle, at 400 spikes/s, seed 1:

| speed set (°/s) | people: 10° after the start / maximal | A11, 250 spikes/s | A11, 1000 spikes/s | clone | velocity of the muscle at −15° in the clone (m/s) |
|---|---|---|---|---|---|
| 30 | 0.66 [0.52–0.75] | 0.78 | 0.82 | 0.81 | −0.021 |
| 90 | 0.50 [0.39–0.57] | 0.55 | 0.61 | 0.60 | −0.057 |
| 300 | 0.40 [0.31–0.47] | 0.23 | 0.40 | 0.37 | −0.123 |

| angle (°) | −25 | −20 | −15 | −10 | −5 | 0 | 5 | 10 | 15 |
|---|---|---|---|---|---|---|---|---|---|
| Hill (N·m) | 21.41 | 23.23 | 24.54 | 25.10 | 25.02 | 24.46 | 23.52 | 22.24 | 20.72 |
| over the highest | 0.85 | 0.93 | 0.98 | 1.00 | 1.00 | 0.97 | 0.94 | 0.89 | 0.83 |
| length of the muscle over its optimal | 1.12 | 1.07 | 1.02 | 0.97 | 0.92 | 0.87 | 0.82 | 0.78 | 0.73 |

- **Both follow the whole pool of A11 at 1000 spikes/s**, within 0.03.
- **At 30 and 90 °/s the loss stays smaller than in every person.** At 300 °/s the ratio is inside
  their range, at a speed the files do not give (section 23.3).
- **The maximal torque is highest at −10°**, as with the whole pool of A11.

**The levels in % MVC.** The levels of sections 15, 17 and 23 are fractions of 18.97 N·m, A11 at
250 spikes/s at 0°.
- The maximum of the clone at 0° is 26.31 to 26.80 N·m, 1.39 to 1.41 times that, with a pool of
  674 N.
- The commands of the levels with the weight of the tract were not searched. The comparisons in %
  MVC of sections 15, 17 and 23 were not made again: they keep A11 and its maximum.

**Not in the clone:**
- the triceps surae of A12 (point 5 of issue #159), not measured with the option;
- the factor of the MUAP of the TA of section 21, since the clone stores the maximal contraction,
  not the levels of that section;
- the afterhyperpolarization, left to issue #160.

No default of the model was changed. The public scenarios keep their references; the clone is new.

### 23.8 The whole triceps surae at the maximal contraction, and the forces of Arnold et al.

**What is asked (issue #164).** Section 23.6 found the triceps surae of A12 in the state of the TA
before issue #159: at 250 spikes/s every S unit of the soleus and of both gastrocnemii fires and no
FF unit does, and the 180.7 N·m of section 15 is not the maximum of the model. This section takes
the triceps through the same steps as section 23.7: the weight of the tract by size in each of its
three nuclei, the maximal force of each muscle, and a clone of the maximal contraction.

**The measure.** A12 with the tract in a Poisson process at a constant rate for 2.5 s, the rates
of 1.5 to 2.5 s, the force of each muscle and the torque averaged over that second, at 0°. A unit
counts as active with 2 spikes or more in that second. Step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw1`.

**The weight of the tract with k = 1.75 in the three nuclei** (`tractSizeWeight`, the exponent the
authors chose for the TA in issue #159 and for the three muscles here), the twitch tensions of
configuration 24, seed 1, the SOCDS muscle:

| tract (spikes/s) | FF active, SOL / MG / LG | median S (Hz) | torque (N·m) |
|---|---|---|---|
| 200 | 26 / 78 / 38 of 50 / 150 / 65 | 27 | 241.3 |
| 250 | 47 / 146 / 65 | 32 | 316.2 |
| 300 | all | 36 to 37 | 347.6 |
| 400 | all | 46 | 362.1 |
| 1000 | all | 93 to 94 | 365.8 |

- **The three nuclei follow the TA.** With the weight of the tract by size they fire whole from 300
  spikes/s, with the S units at 36 to 37 Hz; with the tract of A12 they need 1000 spikes/s (section
  23.6). The rows of `NEURON_TYPE` and `MARKOV_TYPE` of the four pools are the same (section 15), so
  the same exponent does in the triceps what it does in the TA.
- **The neighbours of k, as a sensitivity** (with the forces below, seed 1): with k = 1.5 the three
  nuclei fire whole from 325 spikes/s, the S units at 39 Hz; with k = 2, from 225 spikes/s, at 29 Hz.
  The authors kept 1.75, the exponent of the TA; no measurement gives it.

**The maximal force of each muscle.** In the SOCDS muscle it is the sum of `gpeak · twTet` over the
units of the muscle: 4526.20 N in the soleus, 2890.27 N in the medial gastrocnemius and 1252.55 N in
the lateral one in configuration 24, without a source. Those of the Hill muscle are those of Arnold
et al. (2010, Ann Biomed Eng 38:269, doi 10.1007/s10439-009-9852-5, table 1, read in full): 3586,
1306 and 606 N, the physiological cross-sectional area times 61 N/cm² (3585.9, 1308.0 and 606.4 N
in their table). As in the TA, the clone takes the twitch tensions of the three types of each muscle
times its force over its sum (0.7923, 0.4519 and 0.4838), with the 4 places of the columns of the
original database; the sums come within 0.01 N of 3586, 1306 and 606 N. The Hill muscle divides by
the same sum and does not change.

**The clone** `recruitment-triceps-maximal-calibrated` (A21) is A12 with:
- the tract in a Poisson process at a constant 300 spikes/s for 2.5 s;
- `tractSizeWeight` 1.75 in the soleus and in both gastrocnemii;
- the twitch tensions scaled to the forces of Arnold et al.

It keeps the muscle of A12, the SOCDS, at 0°. 300 spikes/s is the lowest rate of the grid of 25
spikes/s at which every unit of the three nuclei fires in seeds 1 to 3: at 275, 2 of the 150 FF units
of the medial gastrocnemius stay silent in seed 2. Seeds 1 to 3:

| tract (spikes/s) | median S; FR; FF (Hz) | SOCDS: force over the maximal, SOL / MG / LG | SOCDS at 0° (N·m) | Hill at 0°: force over the maximal, SOL / MG / LG | Hill at 0° (N·m) |
|---|---|---|---|---|---|
| 275 | 34; 33 to 35; 33 to 35 | 0.93 / 0.90 to 0.91 / 0.90 to 0.91 | 211.8 to 212.9 | 0.87 / 0.76 to 0.77 / 0.73 to 0.74 | 168.5 to 168.9 |
| 300 | 36 to 37; 37 to 39; 39 to 43 | 0.96 / 0.94 / 0.94 to 0.95 | 219.1 to 219.7 | 0.89 / 0.79 / 0.75 to 0.76 | 173.2 to 173.3 |
| 325 | 38 to 39; 40.5 to 42; 45 to 49 | 0.97 / 0.96 to 0.97 / 0.96 to 0.97 | 223.2 to 223.5 | 0.90 / 0.81 / 0.77 | 175.6 to 175.8 |

The rates are those of the SOCDS runs; with the Hill muscle they differ by 1.5 Hz at most. With the
forces of configuration 24 the same command gives 347.6 N·m (seed 1, the SOCDS).
- **The two muscles do not agree here.** In the SOCDS each muscle gives 0.94 to 0.96 of its
  maximal force at 300 spikes/s; in the Hill muscle at 0° the soleus gives 0.89 and the
  gastrocnemii 0.75 to 0.79, and the sum of the three forces is 0.89 of that of the SOCDS. The
  torque over that sum is also lower, 3.71 cm against 4.20 cm, so the torque of the Hill muscle is
  0.79 of that of the SOCDS. In the TA the force over 674 N and the activation agreed within 0.001 at
  −15° (section 23.7). Why was not tested; the length of each muscle at 0° in the Hill muscle and
  the moment arms of the two muscle models are the candidates (section 23.4 has the triceps highest
  at 5°). Section 23.9 tests them: the moment arms are the same, and the length and the pennation
  make the difference.

**Against people:**
- **The torque.** In 14 men seated with the knee extended and the ankle at 90°, the maximal
  isometric plantar flexion moment was 126.7 ± 29.4 N·m, corrected for the position of the ankle
  against the axis of the dynamometer (118.0 ± 30.4 N·m as measured), and the authors cite 115 to
  161 N·m for healthy men (Stafilidis and Sickinger, 2019, PLoS ONE 14:e0219840, doi
  10.1371/journal.pone.0219840, read in full). The clone gives 173.2 to 173.3 N·m with the Hill
  muscle and 219.1 to 219.7 N·m with the SOCDS, above the mean and one deviation of those men (156.1
  N·m) and above the range they cite. The torque of the people is that of all the plantar flexors; in
  Arnold et al. the tibialis posterior, the long flexors of the toes and the peronei hold 32% of the
  peak force of the plantar flexors (2576 of 8076 N). The triceps of ReMoto alone gives more than the
  whole of those men. Why was not tested: the moment arm of the model, the 61 N/cm² of Arnold et al.
  and the knee, which the model does not have, are candidates. Section 23.9 takes it up.
- **The rates.** The S units fire at 36 to 37 Hz and the FF units at 39 to 43 Hz. In the soleus of
  people, 8 units of 5 of 11 men fired at 19.9 ± 7.3 Hz at the MVC, the knee extended (Kallio et al.,
  2013, PLoS ONE 8:e53425, doi 10.1371/journal.pone.0053425, table 1, read in full). Hali, Zero and
  Rice (2020, Physiol Rep 8:e14680, doi 10.14814/phy2.14680, read in full) give the rates of the
  soleus and of both gastrocnemii at the MVC only in a figure. The S units of the clone fire about
  twice as fast as the soleus of people, as the units of the triceps already do below the maximum
  (section 15). Section 15.3 takes it up: with six times the `GMAX` of `gKQ` in the three nuclei, the
  same command gives S units at 19 Hz (seeds 1 to 3).

**The levels in % MVC** (point 5 of issue #164). The levels of sections 15, 21 and 23.5 are
fractions of 180.7 N·m, A12 at 250 spikes/s, which the whole nuclei raise to 219.1 to 219.7 N·m with
the forces of Arnold et al. (1.21 times; the window and the duration differ: 2 to 5 s of 5 s in
section 15). Those sections keep A12 and its maximum: their comparisons were not made again here.
Section 15.3 calibrates the levels of A12 again with the keys of this clone, for issue #161.

**Not in the clone:**
- the afterhyperpolarization of the three nuclei, which A22 changes (section 15.3);
- force–velocity and force–length (sections 23.3 and 23.4), not measured with the keys of the clone;
- the factor of the MUAP of section 21 and the positions of the `aidp-*` scenarios, since the clone
  stores the maximal contraction, not the levels of those sections.

No default of the model was changed. The public scenarios keep their references; the clone is new.

### 23.9 Why the two muscles differ, and what the torque of people is to be compared with (issue #173)

**What is asked.** Section 23.8 left two differences without a cause: the Hill muscle gives 0.79 of
the torque of the SOCDS with the same command, and both give more than people.

**The measure.** A21 at 0°, seed 1, the mean of 1.5 to 2.5 s, step 0.05 ms, engine
`…-tsd1-sqo2-nsw1`, with the muscle of the scenario and with `cdMuscleModel` "hill". The two runs give
the torques of section 23.8 (219.60 and 173.28 N·m). The torque below is the sum of force times moment
arm over the three muscles.

**The moment arm is not the cause.** Both muscles read it from the same polynomials
(`MusculotendonGeometry`): 4.14 cm in the soleus, 4.29 in the medial and 4.37 in the lateral
gastrocnemius at 0°, the slope of the polynomials of the musculotendon length within 0.01 mm. The
3.71 cm of section 23.8 is not a moment arm: it divides the torque, which takes the force of the
*tendon*, by the sum of the forces of the *fibers*.

**The cause is the length of the fibers and their pennation, about half each:**

| step | torque (N·m) | what it takes |
|---|---|---|
| SOCDS | 219.6 | |
| Hill: activation × maximal force | 219.6 | the activation is the same (0.955, 0.945 and 0.948) |
| Hill: force of the fibers | 195.9 | 23.7: the fibers are shorter than their optimal length |
| Hill: force of the tendons | 173.3 | 22.6: the cosine of the pennation |

| muscle | fiber over its optimal length | force over activation × maximal | pennation (°) | tendon over fiber |
|---|---|---|---|---|
| soleus | 0.879 | 0.928 | 32.6 | 0.842 |
| medial gastrocnemius | 0.781 | 0.841 | 12.7 | 0.975 |
| lateral gastrocnemius | 0.748 | 0.800 | 16.1 | 0.961 |

The SOCDS has neither: it puts the whole force of the fibers on the tendon, at any length. Its maximal
force from Arnold et al. is a force along the fibers (the cross-sectional area times 61 N/cm²), so with
these forces the SOCDS leaves the pennation out.

**The lengths of the triceps surae in the scenario are not those of Arnold et al.** The maximal
forces and the pennations are those of their table 1, and so are the lengths of the TA; the lengths of
the three muscles of the triceps surae are others, and no source is recorded for them:

| muscle | optimal length, scenario; Arnold (cm) | slack length of the tendon, scenario; Arnold (cm) |
|---|---|---|
| soleus | 4.9; 4.4 | 28.0; 28.2 |
| medial gastrocnemius | 5.7; 5.1 | 41.0; 40.1 |
| lateral gastrocnemius | 6.4; 5.9 | 40.0; 38.2 |

With the lengths of their table the fibers work at 0.905, 1.000 and 1.066 of the optimal length, and
the Hill muscle gives 191.4 to 191.7 N·m (seeds 1 to 3), 0.87 of the SOCDS. The loss from the length falls from 23.7
to 6.7 N·m, and that of the pennation stays (21.3 N·m). With the profile of the ankle (section 37, seed 1)
the torque goes from 159.3 to 173.9 N·m. So the lengths of the source bring the two muscles closer and
take the torque farther from people.

**The excess over people is already in the source.** The model of Arnold et al. has a peak of 215 N·m
of plantar flexion, at 7° of dorsiflexion with the knee at 80° and all the muscles at full activation,
against peaks of 156 and 170 N·m in the measurements they cite; they call it the largest deviation of
all the muscle groups. Their 61 N/cm² is, in their words, above the 11 to 47 N/cm² reported before, and
was kept because it is the value of the earlier model of Delp. The torque of ReMoto, with either
muscle, is proportional to it.

**What the triceps surae alone gives in people.** The share of force (68%) is not a share of torque,
since the other plantar flexors have shorter moment arms. Two published figures, neither a direct
measurement that was checked here:
- about 70% of the plantar flexion torque, as Avancini et al. (2015, PLoS ONE 10:e0126888, doi
  10.1371/journal.pone.0126888) state after Cresswell et al. (1995, Exp Brain Res 105:283, doi
  10.1007/BF00240964). Only the abstract of the latter was read, and it gives the share of the
  gastrocnemius (at least 40% with the knee extended), not the 70%;
- about 90% (592 of 656 N·m, summed here) in the table 1 of Dygut and Piwowar (2024, Sci Rep 14:7525,
  doi 10.1038/s41598-024-57698-4), a model with nominal moment arms. Those arms (1.0 to 2.5 cm) with the
  forces of Arnold et al. for the other five muscles and the arms of ReMoto for the triceps surae give 86%.

With 70 to 90%, the 126.7 N·m of Stafilidis and Sickinger are 89 to 114 N·m of the triceps surae, and
one deviation above their mean is 109 to 140 N·m. Every configuration measured is above it. The
specific tension that would give the mean, everything else as it is, is:

| configuration | torque (N·m) | specific tension for 89 to 114 N·m (N/cm²) |
|---|---|---|
| A21, SOCDS | 219.6 | 25 to 32 |
| A21, Hill | 173.3 | 31 to 40 |
| A21 with the profile, SOCDS | 198.3 | 27 to 35 |
| A21 with the profile, Hill | 159.3 | 34 to 44 |

All are inside the 11 to 47 N/cm² that Arnold et al. report from others. This is arithmetic on the
proportion above, not a fit, and it blames the specific tension alone.

**What this does not say.**
- That the specific tension is the cause. The people may not reach full activation, their
  antagonists take from the torque measured, and their muscles are not those of the 21 cadavers of the
  source. None was measured here.
- Anything about the moment arm of people. The mean arm of the Achilles tendon in five feet was 5.3 cm
  (McCullough et al., 2011, Foot Ankle Int 32:300, doi 10.3113/FAI.2011.0300, abstract only), longer than
  the 4.1 to 4.4 cm of the model, so a longer arm would raise the torque, not lower it.
- Anything about the knee. The gastrocnemii have the lengths of the extended knee, as the people of
  Stafilidis and Sickinger.

**The choices are of the authors** (CONSTITUTION, section 3), and none was made: the specific tension
of the triceps surae, the source of its lengths in the Hill muscle, and whether the SOCDS should take
the pennation. No default, no scenario and no reference changed. Section 23.10 records provisional
choices, in a clone of their own.

### 23.10 The triceps surae at the torque of people (issue #176)

**What is asked.** Section 23.9 left three choices to the authors: the specific tension of the triceps
surae, the source of its lengths in the Hill muscle, and whether the SOCDS should take the pennation.
This section records provisional choices, made by one of the authors on 2026-12-22 and open to
revision by the others, and the clone that carries them. They hold in this clone only: the engine, the
other scenarios and the profile of section 37 keep the forces of Arnold et al.

| item | choice | what would change it |
|---|---|---|
| share of the triceps surae in the torque of plantar flexion | 70 to 90%, 86% as the central value: 89 to 114 N·m, 109 in the middle | a measurement of the share itself; the arms of Klein et al. (1996) give 88 to 90% (section 23.11) |
| lengths of the triceps surae | those of configuration 24, kept | a source for them, or a torque–angle curve of people with the knee extended |
| pennation in the SOCDS | the twitch tensions times the cosine of the pennation (0.880, 0.985 and 0.978 in the SOL, MG and LG) | — |
| specific tension | 38 N/cm², in place of 61, on the areas of Arnold et al. | a better measurement in people |

**Why the lengths stay.** The old database has rows of the soleus with exactly the lengths of Arnold
et al. (17) and more with the present ones (165), and two configurations hold both. The change looks
deliberate; its reason is not recorded.

**Why 38 N/cm², and what it is.** The systematic review of Persad et al. (2024, J Appl Physiol 137:945,
doi 10.1152/japplphysiol.00296.2024, read in full) gives a weighted median of 26.8 N/cm² in people,
with an interquartile range of 20 to 43, over muscles, sexes and ages. In the plantar flexors the
median is 10.4. None can simply take the place of the 61: a specific tension holds with the area it was
computed with, there from the volume in resonance images and here from cadavers with a mean age of 82
years. With 26.8 the proportion gives 70 N·m (Hill) and 80 N·m (SOCDS), below people. So the tension
was **calibrated to the torque**: 38 N/cm² is a whole number that leaves the two muscles inside 89 to
114 N·m. Those tensions of people come mostly from the torque of the maximal contraction too, so taking
one from there would not have made the comparison independent.

**The clone** `recruitment-triceps-maximal-torque-calibrated` (A41) is A12 with the command of A21, the
profile of the ankle (section 37, which brings the weight of the tract by size and the `gKQ` × 6), and:
- the maximal forces of the Hill muscle at 2233.9, 813.6 and 377.5 N (3586, 1306 and 606 times 38/61);
- the twitch tensions, with 4 places, scaled so that each muscle sums that force times the cosine of
  its pennation.

**The measure.** The mean of 1.5 to 2.5 s, step 0.05 ms, engine `…-tsd1-sqo2-nsw1`, at 0°:

| muscle model | torque, seeds 1 to 3 (N·m) | over the 109 N·m |
|---|---|---|
| SOCDS (that of the scenario) | 113.16; 113.22; 112.88 | 1.04 |
| Hill | 99.24; 99.24; 99.14 | 0.91 |

- **The two muscles are closer:** the Hill gives 0.88 of the SOCDS, against 0.79 in A21. What is left
  is the length of the fibers (0.89, 0.80 and 0.76 of the optimal length at 0°) and their pennation,
  larger in the contraction than at the optimal length (32° against 28.3° in the soleus).
- **The rates are those of the profile.** All 1760 motoneurons fire in every seed, the median S unit at
  19 Hz, the FR at 22 to 23 and the FF at 24 to 25 Hz, against 19.9 ± 7.3 Hz in the soleus of people
  (Kallio et al., 2013). They do not depend on the forces, and were already so in section 15.3.

**The torque against the angle** (seed 1, dorsiflexion positive, N·m):

| angle (°) | −20 | −10 | 0 | 5 | 10 | 15 | 20 |
|---|---|---|---|---|---|---|---|
| Hill | 68.9 | 86.0 | 99.2 | 103.1 | 104.2 | 100.9 | 93.8 |
| Hill, over the highest | 0.66 | 0.83 | 0.95 | 0.99 | 1.00 | 0.97 | 0.90 |
| SOCDS | 118.1 | — | 113.2 | — | 105.9 | — | 96.0 |

With the Hill muscle the torque is highest at 10° of dorsiflexion, where the static calculation of
the choice of the lengths had it. The SOCDS follows the moment arms alone, as in section 23.4: its
torque falls toward dorsiflexion, so a study of the angle needs the Hill muscle.

**What this does not say.**
- That the specific tension is the cause of the excess of A21. It carries here whatever the model
  leaves out: an incomplete activation, the antagonists, the size of the muscles.
- That the torque was validated: it was the target. The curve against the angle was not a target, and
  was not compared with people with the knee extended.
- Anything about the levels of the other clones, which are fractions of maxima with the forces of
  Arnold et al.

### 23.11 The forces of the triceps surae against two measurements in people (issue #176)

**What is asked.** Section 23.10 chose 38 N/cm² by the torque of one group of men. Two articles measure
the force of one muscle of the triceps surae with its area, both read in full: Maganaris et al. (2001, J
Appl Physiol 90:865, doi 10.1152/jappl.2001.90.3.865), the soleus of 6 men, and Morse et al. (2005, J
Appl Physiol 99:1050, doi 10.1152/japplphysiol.01186.2004), the lateral gastrocnemius of 12 young men.
Nothing was run again: the numbers of the model are those of A41 in section 23.10 (seed 1).

**The specific tension, on the area of the model.** Their 15.0 and 13.1 N/cm² go with areas of 161.7 and
32.3 cm², from the volume in resonance images and the fascicles in contraction, against 58.8 and 9.9 cm²
in Arnold et al. The force does not depend on that definition, so it can be divided by the area of the
model:

| muscle | force of the fibers in people (N) | over the area of Arnold et al. (N/cm²) | A41 |
|---|---|---|---|
| soleus (100 Hz stimulation) | 2427 ± 170 | 41 (38 to 44) | 38 |
| lateral gastrocnemius (maximal contraction and doublet) | 416 ± 56 | 42 (36 to 48) | 38 |

The range is one deviation of the force. **Both give about 41 to 42 N/cm², near the 38 chosen by the
torque and far from the 61.** The force of the gastrocnemius is not a separate measurement: the authors
share the force of the Achilles tendon by the areas of the muscles. The 10.4 N/cm² that the review of
Persad et al. gives for the soleus in the same article comes from resting and cadaveric geometry, and
its authors call it unrealistic.

**The torque is another matter:**

| measure | people | A41, SOCDS; Hill |
|---|---|---|
| soleus alone at 0°: force of the tendon (N) | 1783 ± 118 | 1721; 1547 |
| soleus alone at 0°: torque (N·m) | 107 ± 7 | 71; 64 |
| plantar flexion at 20° of dorsiflexion, knee extended (N·m) | 171.4 ± 31.7, so 120 to 154 at 70 to 90% | 96; 94 |

- **The force of the soleus is near that of people, and its torque is 0.60 to 0.67 of theirs.** The
  difference is the moment arm: 6.0 ± 0.3 cm in the contraction and 4.9 ± 0.4 at rest, against 4.14 in the
  model. In Morse et al. the arm at rest is 5.2 ± 0.4 cm; the triceps surae of the model has 3.6 cm at 20° of
  dorsiflexion (torque over the force of the tendons).
- **At 20° of dorsiflexion A41 is below people.** With the arm of 5.2 cm the same forces would give 137
  (Hill) and 140 N·m (SOCDS), inside 120 to 154. This is arithmetic, not a run.
- **The 61 N/cm² make up for the short arm.** By proportion they give 103 to 114 N·m in the soleus and 151
  to 154 N·m at 20°, both near people, with forces of the soleus 1.4 to 1.5 times theirs. The two errors compensate.
- **The people do not agree among themselves.** The soleus alone of Maganaris et al. (107 N·m) gives as
  much as the whole triceps surae estimated from Stafilidis and Sickinger (89 to 114 N·m), the target of
  section 23.10.

**What this does not say.**
- That the arm of the model is wrong at 0°: the arms of people were measured in resonance images about
  the talocrural joint, by the method of Reuleaux, and those of the model come from polynomials of
  another source (Arnold et al., below). The two were not compared by the same method.
- That the conditions are the same: the soleus was measured with the knee at 60°, by a stimulation that
  may not reach all its fibers, as its authors say.

**The choices of section 23.10 stay**, as provisional: these forces support the 38 N/cm². The moment
arm of the triceps surae is a new question to the authors, and it comes before moving the 38 N/cm² to the
profile of the ankle.

**The arms of Klein et al.** (1996, J Biomech 29:21, doi 10.1016/0021-9290(95)00025-9, read in full: the
tendon excursion at the talocrural joint alone, 10 embalmed preparations of donors over 60 years, from 25°
of plantar flexion to 15° of dorsiflexion), means over the range with the deviation between specimens:

| muscle | arm (mm) |
|---|---|
| triceps surae | 52.8 ± 5.1 |
| flexor hallucis longus | 26.6 ± 4.4 |
| peroneus longus; brevis | 12.8 ± 2.9; 9.9 ± 2.4 |
| tibialis posterior | 8.0 ± 3.6 |

- **The arm of the model is short by this method too:** 41 to 44 mm at 0°, more than one deviation below.
  Its shape differs as well: in the preparations the arm changes little with the angle (0.7 mm of
  deviation over the range), and in the soleus of the model it falls from 44 mm at 20° of plantar flexion
  to 36 at 15° of dorsiflexion.
- **The share of the triceps surae is 88 to 90%** with these arms and the forces of Arnold et al., the
  flexor digitorum longus, which they did not measure, between 8.0 and 26.6 mm. It is a calculation, with
  the areas of Arnold et al. and one specific tension for all, and not a measurement of the share. It
  stays inside the 70 to 90% of section 23.10, at the top.
- **What a constant arm of 52.8 mm would do to A41** (arithmetic, not a run), with the Hill muscle and the
  SOCDS: 125 and 142 N·m at 0°, against 111 to 114 N·m (88 to 90% of 126.7 ± 29.4 N·m; one deviation, 86 to
  140), and 139 and 142 N·m at 20° of dorsiflexion, against 151 to 154 (one deviation, 123 to 183). With the
  Hill muscle both would be inside one deviation of people; as published, only the torque at 0° is.

**Where the arms of the model come from.** The polynomials are fits to the leg model of Arnold et al.
(2010, Ann Biomed Eng 38:269, doi 10.1007/s10439-009-9852-5), the source of the forces of the ankle profile too:

- The Java source of 2014 (figshare 1029085) has the same coefficients under the comment "Polynomial fit
  from the data reported in Arnold et al. (2010) -- [L.A.E. 31/05/2012]", which the current file lost. The
  thesis of Elias prints them, rounded, in its table 6, as least-squares fits to the inverse kinematics of that
  model with the knee extended, by a procedure similar to that of Menegaldo et al. (2004, J Biomech
  37:1447). The thesis of Watanabe has the same coefficients (table A.4) and the same source.
- The constant arms of Elias et al. (2012) and Watanabe et al. (2013), 4.13, 4.18 and 4.29 cm, are cited from
  Menegaldo et al. itself, whose equations were fitted to an earlier model of the leg (IEEE Trans Biomed Eng
  37:757, 1990). They are also those of a model, and not a measurement.
- **Arnold et al. compare the arms of their model with measurements at the knee only** (their figure 4). For
  the ankle the article shows no such comparison, and it says that the plantar flexion torque, with a peak of
  215 N·m against 156 and 170 in people, is the one that departs most from the experiments.
- **The arm and the length are one curve.** The arm is the derivative of the musculotendon length by the
  angle, within 0.05 mm in the four muscles from −25° to 20°. A new arm needs a new length polynomial, or
  the Hill muscle would not conserve energy. The arithmetic above leaves this out: with a longer arm the
  muscle also stretches more per degree, which changes its force away from 0°.

So the short arm is not a slip of ReMoto: it was carried faithfully from Arnold et al., and with it the
61 N/cm² that make up for it. Taking the 38 N/cm² and keeping the arm uses half of that pair.

## 24. The fatigue of the motor units against the units of the cat of Burke et al. (1973)

The original has no fatigue: a unit gives the same twitch at its thousandth spike as at its first.
Since engine `fat1` (issue #105) the scenario settings `muscleFatigue` give each type of unit,
`"MG:FF"`, a fatigability, and without them nothing changes: the 58 public scenarios that came
before print the hashes they had (`PublicScenariosTest`), and the key at 0 gives the original bit
for bit (`MuscleFatigueTest`).

**The form** is the model of Potvin and Fuglevand (2017, PLoS Comput Biol 13:e1005581, CC BY 4.0),
with the three types of ReMoto in place of a fatigability that grows along the pool:
- each unit has a capacity c, the fraction of its force that is left, 1 at the start;
- at each step c falls by φ·a·dt, where φ is the fatigability of the type (1/s) and a the activation
  of the unit, the saturated sum of its twitches, from 0 to 1, which in the SOCDS muscle is the force
  of the unit over its maximum (their Eq 10, the fatigability times the normalized force, and Eq 14,
  the capacity less that loss in each interval); c never goes below 0;
- the force of the unit is multiplied by c;
- the time to peak of its twitch grows by 0.379 times the percentage lost (their Eq 11): with half
  the capacity left, it is 1.19 times that of the rested unit;
- there is no recovery, as in the source.

Three reasons for it: it acts on what ReMoto already computes (the saturated activation of each
unit), it slows the twitch as the force falls, which is what Burke et al. saw, and it is calibrated
by the measure of fatigue of single units that Potvin and Fuglevand used, the fatigue index of Burke
et al. The variant with the loss proportional to the capacity left, φ·a·c, was considered: it fronts
the decline even more, away from the units of Burke (below). Models with recovery have parameters of
the whole muscle, not of a type of unit, and were left out; a unit that rests keeps the capacity it
had.

**Where it acts.** In the SOCDS muscle, the force and the twitch; in the Hill muscle with the
activation of the original, the activation and its twitch. The twitch is the second-order filter of
the unit, computed again with the new time to peak whenever the factor moves by 0.001, keeping what
it holds, so the twitches in course go on with the new time. With the twitch of Raikova (the Raikova
muscle and the Hill muscle with `hillActivation` "raikova") only the force falls: its times are kept.
The muscle of the distribution moments does not read it.

### 24.1 The calibration

Burke et al. (1973, J Physiol 234:723) stimulated single motor units of the gastrocnemius of the cat
with trains of 13 pulses at 40 Hz, each lasting 330 ms, one a second, and took as the fatigue index
the peak force of the 120th train, after 2 min, over that of the first. Of 117 units, the 51 FF had
an index below 0.25, the 32 FR and the 31 S above 0.75, and 3 fell between (their Table 1). Potvin
and Fuglevand read from their Fig. 5 an index of 0.995 for the weakest unit and 0.10 for the
strongest. Those two are the targets of the S and the FF units here; for the FR, 0.90, inside the
class and near the FR unit of their Text-fig. 2, nearly unchanged after 2 min.

The protocol was run on one unit of each type of the medial gastrocnemius of the public scenarios,
the middle unit of the type with the contraction time, the saturation and the twitch–tetanus ratio
as `JointFactory` merges them at the borders of the types, and φ found by bisection so that its index
is the target: **S 0.000065, FR 0.00169 and FF 0.0186 per second of full activation**, the values of
the scenario `fatigue-mg-stimulation`. They are of the order of the rates of Potvin and Fuglevand
for a continuous contraction, 0.000125 to 0.0225 per second, though theirs are per second of
normalized force and include the factor of 3 of Looft for a continuous contraction.

### 24.2 Against the units of Burke et al.

`FatigueTest` runs the 120 trains on the first, the middle and the last unit of each type:

| type | index after 2 min (first, middle, last unit) | Burke et al. |
|---|---|---|
| S | 0.994, 0.995, 0.996 | above 0.75; the S unit of their Text-fig. 3 did not change in 60 min |
| FR | 0.882, 0.900, 0.923 | above 0.75; the unit of their Text-fig. 2 nearly unchanged after 2 min |
| FF | 0.001, 0.099, 0.205 | below 0.25; the unit of their Text-fig. 1 below 10% after 2 min |

- **Every unit stays in its class.** That the middle units hit the target is the calibration; that
  the first and the last of each type stay in the class of Burke is not: the slower units of a type
  sum their twitches more, so they spend more of their capacity in each train.
- **The time course of the FF units does not reproduce.** The force of the middle FF unit falls
  nearly in a straight line, 0.94 at 10 s, 0.81 at 30 s, 0.59 at 1 min and 0.36 at 90 s, since each
  train costs about the same. In the FF unit of Burke et al. the decline began only about the 30th
  train and was profound at 1 min: a delay, then a steep fall. The model has neither the delay nor
  the potentiation that hides the first losses.
- **Over minutes the S units tire and the FR units tire faster than in the cat.** With no recovery
  the loss of the calibrated 2 min repeats: the middle S unit keeps 0.92 of its force at 30 min and
  0.85 at 60 min, where the S unit of Burke et al. did not change in 60 min; the middle FR unit keeps
  0.69 at 6 min, where theirs fell from about 30 to about 23 g, 0.77 as read from the figure.
- **The relaxation slows.** The time from the peak of a train to half of it, in the middle FF unit,
  goes from 147 ms in the first train to 218 ms in the 120th; Burke et al. saw a marked slowing,
  particularly of the falling phase. They give no number, and the model slows the rise with the fall.

### 24.3 The scenario

`fatigue-mg-stimulation` (B10) is that test on a pool of 20 units of the medial gastrocnemius, 10 S,
5 FR and 5 FF, with nothing else active: the posterior tibial nerve at 60 mA, which fires every motor
axon of the pool, 13 pulses a train (the nerve at 40 Hz and a square signal of −40 Hz from 310 to
1000 ms of each second, which gives exactly 13 pulses, 25 ms apart, from 5 ms). In its 60 s the
middle FF unit keeps 0.59 of its force, the FF units 0.54 to 0.64, the FR 0.94 to 0.96, the S 0.997
to 0.998, and the force of the muscle 0.80 of that of the first train: the same numbers as the units
alone, since the engine runs the same model.

It lasts 60 s, not the 2 min of the index: a run may have at most 2 million steps
(`ScenarioValidator`), 100 s at 0.05 ms, and the engine keeps every output in memory, 1.4 GB of heap
for the 60 s (113 s of wall time with the outputs written, `FullDurationScenariosTest`). The index is
measured by the tests of the model. A step of 0.1 ms, which would fit the 2 min, was tried and left:
the force of the muscle came out with one sample, which was not investigated.

**What it does not do.** The units do not recover, the MUAP does not change with fatigue (the EMG of
a tired unit is that of a rested one), the motoneuron does not tire (issue #93), and the fatigability
is the same in every unit of a type.

## 25. Intrinsic stiffness and reflex gain against perturbations of the position of the ankle, and the M1 and M2 reflexes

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

**ReMoto.** The public scenario E8, `ankle-position-perturbations`: `projectfr-ankle-impedance`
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
- **A small fast stretch with no reflex.** `projectfr-ankle-impedance` (the Ia afferents off, as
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
rises by 5.6 N/mm without the option, 98.9 with γ = 280 and a reference that does not relax, and 87.6
with τ = 100 ms. `HillShortRangeStiffnessOptionTest` checks that the key reaches its muscle and stays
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
| `ankle-position-perturbations` as published | without | 37.1 | 25.5 | 0.87 | −4.30 | 1,208 |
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
  comes before the M wave at every width, and the clone `projectfr-h-reflex-m-wave-ia-calibrated`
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
1), takes the synapses of the triceps surae from the public scenario `projectfr-postural-control`:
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

## 26. The descending command as a latent input: corticomuscular coherence and the intervals of pyramidal tract neurons

**What is compared (issue #101).** No descending spike train of a person is open, so the command of
ReMoto can be judged only by what it leaves in the motor units and by recordings of animals. Two
open datasets: the intervals of the pyramidal tract neurons (PTNs) of the motor cortex of two
monkeys (Turner, Pasquereau and DeLong, DANDI:001636, CC BY 4.0, `datasets/turner2026.md`), against
the gamma order of the axons of a tract (26.1); and the EEG with the HD-EMG of the tibialis anterior
(TA) of seven people at 15 to 30% MVC (Zicher et al., DKUM 96397, CC BY 4.0,
`datasets/zicher2025.md`), from which three measures of the input that the motoneurons share come:
the coherence between the EEG and the cumulative spike train (CST) of the decomposed units in the
beta band, the coherence between the CSTs of two groups of units (section 11) and the CV of the
force (26.2). ReMoto runs A11 with an oscillation in the beta band and a slow common modulation
added to its command, at three gamma orders of the tract, against the same three measures (26.3). No
file of either dataset is in this repository. On the way, the work found that the engine reads the
mean interval of a tract (`MEAN`) as a whole number of ms (26.3); the guide of the scenario format
now says so, with the sum of a plateau and an oscillation and the one signal of a tract.

**To replicate it:** `python/examples/pyramidal_tract_isi.py --dandi DIR --lindi DIR --out FOLDER`
(about a minute); `python/examples/corticomuscular_coherence.py people --out FOLDER --zicher DIR`
(the decomposition of the 56 contractions, about 40 min), `run --out FOLDER` and `run --out FOLDER
--command 0.01,0.025,4` (the 46 runs, about 3 min each, one at a time on a desktop of 12 threads)
and `report --out FOLDER`. Engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1`, step 0.05 ms, on
an AMD Ryzen 5 7500X3D with Windows 11 and Java 25.0.5; the `fat1` that came after it leaves A11 the
same, bit for bit, since A11 has no `muscleFatigue`.

### 26.1 The intervals of the pyramidal tract neurons

The units of DANDI:001636 whose `neuron_projection_type` starts with `pyramidal_tract` (164 in the
439 files: 159 PTNs, 3 also corticostriatal, one also thalamic and one also subthalamic). In each
trial, the window runs from 0.25 s after the last instant, between the appearance of the centre
target and the go signal (the appearance of the lateral target), at which the joint moved faster
than 10°/s (0.25 s after the appearance, if it did not move) to the go signal, and counts if it
lasts at least 1 s; a trial with a torque perturbation in the window is left out. Only the intervals
inside a window count. The rate is the number of spikes over the time of the windows; the CV is that
of the intervals, the LV that of Shinomoto et al. (2003); the order of a gamma process with the same
CV is 1/CV², with the same LV (3/LV − 1)/2. A PTN counts with at least 100 intervals: 160 of the
164, with a median of 25.5 windows and 55 s of hold (14 to 185 s). Median [interquartile range;
range] across the PTNs:

| monkey (joint) | MPTP | PTNs measured / recorded | rate (spikes/s) | CV | order from the CV | LV | order from the LV |
|---|---|---|---|---|---|---|---|
| Leu (wrist) | before | 20 / 20 | 18.5 [14.7–22.5; 2.0–36.9] | 0.98 [0.76–1.13; 0.61–1.48] | 1.0 [0.8–1.8; 0.5–2.7] | 0.35 [0.20–0.46; 0.13–1.12] | 3.8 [2.8–7.2; 0.8–10.9] |
| Venus (elbow) | before | 77 / 77 | 17.6 [13.2–23.5; 2.6–43.5] | 0.80 [0.65–1.04; 0.32–2.39] | 1.6 [0.9–2.4; 0.2–9.8] | 0.28 [0.18–0.39; 0.08–0.90] | 4.8 [3.4–7.8; 1.2–18.9] |
| both | before | 97 / 97 | 18.0 [13.2–23.5; 2.0–43.5] | 0.83 [0.66–1.06; 0.32–2.39] | 1.5 [0.9–2.3; 0.2–9.8] | 0.30 [0.19–0.39; 0.08–1.12] | 4.5 [3.3–7.6; 0.8–18.9] |
| Leu (wrist) | after | 9 / 10 | 11.9 [10.0–17.2; 2.1–25.8] | 0.98 [0.72–1.24; 0.68–2.06] | 1.0 [0.6–1.9; 0.2–2.2] | 0.41 [0.30–0.46; 0.17–0.67] | 3.2 [2.8–4.4; 1.7–8.5] |
| Venus (elbow) | after | 54 / 57 | 12.6 [7.0–18.1; 1.4–44.4] | 0.99 [0.67–1.20; 0.33–1.92] | 1.0 [0.7–2.3; 0.3–9.1] | 0.36 [0.23–0.46; 0.09–0.76] | 3.7 [2.7–5.9; 1.5–15.9] |
| both | after | 63 / 67 | 12.6 [7.1–18.0; 1.4–44.4] | 0.98 [0.69–1.21; 0.33–2.06] | 1.0 [0.7–2.1; 0.2–9.1] | 0.37 [0.24–0.46; 0.09–0.76] | 3.6 [2.8–5.8; 1.5–15.9] |

- **The order of the tract is inside the range of the PTNs, by the LV.** Before MPTP, the order from
  the LV is 4.5 [3.3–7.6] across 97 PTNs (3.8 in Leu, 4.8 in Venus); the tract `CM_flex` of A11 has
  order 4. The order from the CV is lower, 1.5 [0.9–2.3]. In a train of constant rate the two give
  the same order; the LV is insensitive to slow changes of rate and the CV is not (Shinomoto et al.,
  2003), and the window joins holds of several trials. That the difference here comes from the rate
  changing between and within the holds is that property read into these numbers, not tested. A
  tract of ReMoto has a constant rate in each axon, the case in which both give it.
- **The rate is not that of the tract.** The PTNs fire at 18 spikes/s during the hold (13 to 24 in
  the middle half); an axon of the tract of A11 fires at 122 to 193 spikes/s for 10 to 50% MVC
  (section 23). Matching the order does not match the rate, and how many neurons an axon of a tract
  stands for is a choice of the model, not checked here.
- **After MPTP** the rate falls to 12.6 spikes/s and the order from the LV to 3.6, in 63 PTNs.
- **The condition.** Two monkeys, the arm (the wrist of Leu, the elbow of Venus), the hold before a
  movement, with no load that the files give (the torque of Leu is NaN in every file before MPTP):
  not the leg, not a person, not a steady contraction. The search of issue #101 found open pyramidal
  tract neurons only of the arm or the face: that those of the leg fire with the same statistics is
  a hypothesis that no open dataset decides. The issue asked for the periods of sustained torque;
  the task has none, and the hold in the centre target is the steady part of a trial.

### 26.2 The people: coherence with the EEG, between groups of units, and the force

- **The people.** Seven men, the right TA, sitting with the knee at 75° and the foot at 30° of
  plantar flexion, two series of trapezoids at 15, 20, 25 and 30% MVC (10 s up, 60 s held, 10 s
  down), tracking the target on a screen: 56 contractions. Four grids of 64 electrodes (256 channels
  at 2048 Hz) and 31 EEG channels at 1 kHz, joined by a common trigger.
- **The plateau.** From the protocol: the force, low-pass filtered at 1 Hz, crosses half of the way
  from rest (the median of the first 5 s) to its 95th percentile in the middle of each ramp of 10 s,
  so the hold runs from 5 s after the first crossing to 5 s before the last; 2 s more are left out
  at each end (about 55 s).
- **The decomposition** (the dataset has none; after Negro et al., 2016). The channels whose SD is
  below 0.3 or above 3 times the median are left out (1 to 13 of the 256 per contraction), the rest
  band-passed from 20 to 500 Hz (order 2, zero phase), extended with delays to 1000 rows and
  whitened (the eigenvalues above the mean of the lower half). Over the middle 20 s of the plateau,
  from up to 200 starting points drawn among the samples of high activity: FastICA (the contrast
  x³/3, kept orthogonal to every vector already found), then the mean of the whitened data at the
  spikes, while the silhouette (SIL) rises. A spike is a peak of y·|y| at least 10 ms after the
  last, in the upper of two k-means clusters of the peaks; a unit counts with a SIL (squared
  distances) of at least 0.9, 4 to 35 spikes/s and a CoV of the intervals below 0.4. Each vector is
  then applied to the whole plateau and the spikes found again there by the same rules; two units
  with more than 30% of their spikes within 0.5 ms of each other, at some lag up to 10 ms, are one,
  and the one of higher SIL stays. The decomposition was not checked against another decomposition
  of these files (there is none open), nor against intramuscular recordings.
- **The EEG.** The Laplacian of Cz (Cz less the mean of FC1, FC2, CP1 and CP2), put on the clock of
  the EMG by a straight line through the triggers that the two systems share (13 to 18 pulses a
  contraction in all but one, which has 6; the residual of the line is below 1.2 ms in every one).
  In two pairs of files, S3 at 20% and S4 at 30%, the EEG of the two contractions is swapped between
  the files: each EMG is paired with the EEG whose trigger matches (`datasets/zicher2025.md`). A
  window of 1 s whose RMS is above 3 times the median would be left out; none was.
- **The measures** (`corticomuscular_coherence.py`, the same code for ReMoto): the CV of the force
  less the rest, through `steady` (25 Hz, detrended), over the plateau; the median rate of the units
  and the median CoV of their intervals (those below 250 ms); the coherence between the CSTs of two
  groups of half of the units (`cumulative_coherence`: 100 draws, windows of 1 s with a Hann taper
  and no overlap), its mean from 1 to 5 Hz and from 15 to 30 Hz; and the coherence of the EEG with
  the CST of all the units in the same windows, its mean from 15 to 30 Hz, against the level that
  one estimate passes by chance 5% of the time, 1 − 0.05^(1/(L − 1)) for L windows (L is 54 to 57
  here, the level 0.053). A value of a person is the mean of the two contractions at the level; the
  table gives the median of the seven, the first and third quartiles and the range.
- **A control of the decomposition.** The coherence between the CSTs of the two groups from 100 to
  250 Hz, where motor units are not expected to be coherent and where duplicated or merged units
  would raise it, against its mean for independent groups, 1/L.

| level | units | units per group | rate (spikes/s) | CoV | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | EEG–CST coh. 15–30 Hz | contractions above the chance level |
|---|---|---|---|---|---|---|---|---|---|
| 15% | 26 [12–38] | 13 [6–18] | 10.8 [10.0–13.4] | 0.17 [0.15–0.21] | 1.71 [1.54–1.87; 1.14–4.58] | 0.61 [0.45–0.70; 0.36–0.81] | 0.28 [0.17–0.30; 0.08–0.48] | 0.049 [0.037–0.109; 0.029–0.219] | 7 of 14 |
| 20% | 26 [10–36] | 12 [5–18] | 11.2 [10.4–13.3] | 0.17 [0.13–0.22] | 1.36 [1.30–2.00; 1.16–2.57] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | 0.086 [0.024–0.153; 0.022–0.253] | 8 of 14 |
| 25% | 24 [13–40] | 12 [6–20] | 11.5 [10.9–13.8] | 0.19 [0.15–0.25] | 1.56 [1.47–2.03; 0.97–3.83] | 0.65 [0.54–0.71; 0.33–0.75] | 0.28 [0.12–0.32; 0.11–0.42] | 0.056 [0.031–0.069; 0.031–0.291] | 7 of 14 |
| 30% | 20 [12–38] | 10 [6–18] | 11.8 [11.2–16.1] | 0.23 [0.16–0.31] | 1.73 [1.40–2.70; 0.88–4.02] | 0.66 [0.50–0.67; 0.33–0.74] | 0.29 [0.13–0.35; 0.07–0.38] | 0.063 [0.025–0.089; 0.022–0.372] | 5 of 14 |

Seven people each; the first five measures, median [range], the next four median [first–third
quartile; range]. The chance level of one contraction is 0.053 or 0.054.

- **The decomposition gives 1327 units in the 56 contractions** (9 to 42 a contraction, fewer at 30%
  than at 15% in four of the seven people), the medians of the people at 10.0 to 16.1 spikes/s and a
  CoV of 0.13 to 0.31, all with a SIL of at least 0.9. The CST coherence from 100 to 250 Hz is 0.018
  to 0.027 per person, against 0.018 for independent groups: the groups are nearly independent
  there, which duplicated units would not give.
- **The CSTs are coherent at low frequency and less in the beta band**: 0.61 to 0.66 from 1 to 5 Hz
  (medians of the levels) and 0.28 to 0.32 from 15 to 30 Hz, with 10 to 13 units per group. Neither
  changes much with the level; the range across the people is wide (0.06 to 0.55 in the beta band at
  20%).
- **The EEG is coherent with the CST in some people and not in others.** The median across the seven
  is 0.049 to 0.086, about the chance level of a contraction (0.053); 27 of the 56 contractions pass
  it. By person: all 8 contractions of one (0.21 to 0.42), 7 of 8 of two others, 4 of 8 of one, 1 of
  8 of one and none of the last two. The EEG is a surface Laplacian of the scalp, with noise and
  with the activity of the rest of the cortex: its coherence with the CST is a lower bound of that
  of the descending drive.
- **The force CV is 1.4 to 1.7% (medians of the levels).** It is the force of the pedal less the
  rest, over about 55 s of each hold, with the target on a screen.

### 26.3 ReMoto: a beta oscillation and a slow modulation added to the command

- **The runs.** A11 (`recruitment-ta-trapezoid`; 350 units of the TA, its tract `CM_flex` of 400
  axons, gamma of order 4), with the tract at a constant rate r, the one that gives the level by the
  calibration of section 15 (141.6 spikes/s at 20%; 18.97 N·m is 100%), and a common modulation on
  it, all of it a `series` signal on the rate (`MOD_TYPE` `rate`, `MEAN` 0) of points every 2 ms:
  rate(t) = r · (1 + d · s(t) + b · β(t)), where s is Gaussian noise low-pass filtered at 5 Hz and β
  Gaussian noise band-pass filtered from 15 to 30 Hz (4th-order Butterworth, zero phase), each with
  unit SD over the run and drawn from the seed of the run (1 s longer at each end, and cut); all 400
  axons follow the same rate. d is the depth of the slow common modulation of section 11 and b that
  of the beta oscillation, in fractions of the plateau; `tractStd` sets the gamma order. 32 s,
  measured from 2 to 32 s.
- **The plateau is in the series, not in `MEAN`,** because the engine reads `MEAN` as a whole number
  of ms, the fraction cut off, as the original database stored it: a `MEAN` of 1000/141.6 = 7.06 ms
  runs as 7 ms, so every rate from 125 to 142.9 spikes/s runs at 142.9, and every rate above that up
  to 166.7 at 166.7 (seed 1, 6 s: 141.6 and 143.3 spikes/s gave 20.1 and 33.5% MVC, and 143.3, 146
  and 150 the same torque, sample for sample). A first grid made with the plateau in `MEAN` ran at
  those rates and was discarded; the guide of the scenario format now says so.
- **The level.** A modulation, or another order, moves the mean torque at a given rate, so the rate
  of such a run comes from two short runs of 6 s (the torque from 2 to 6 s): one at the calibrated
  rate, the rate moved by the difference between the calibrated rates of the level and of the torque
  it gave, and, if a second one at that rate still misses the level by more than 1% MVC, moved once
  more in the same way.
- **The grid**, at 20% with seed 1: d of 0, 1, 2 and 5% by b of 0, 2.5, 5 and 10% at order 4, and
  orders 1 and 10 at d of 0 and 2% and b of 0 and 5% (24 runs). The command as published (d = b = 0,
  order 4) and the best command of the grid also ran at 15, 20, 25 and 30% with seeds 1 to 3 (at
  20% with seed 1, the run of the grid): 46 runs.
- **The units of ReMoto** are the ones a decomposition would keep: 4 to 35 spikes/s and a CoV below
  0.4 over the window. The CST coherence of ReMoto is read at the median number of units per group
  of the people at the level nearest its torque (from the coherence at 3, 5, 7, 10, 14 and 20 units
  per group, interpolated), and so is the coherence of β with the CST of as many units as the people
  have. β stands for the EEG: it is the oscillation itself, with no noise of measurement and nothing
  else of the cortex, so its coherence with the CST is an upper bound of what an EEG of the model
  would give, and that of the people a lower bound of that of their descending drive. The criterion
  is that the force CV and the two CST coherences fall within the range of the seven people at the
  level, and the coherence with β at least the median of the people with the EEG.

The grid, at 20% with seed 1, against the people at 20% (force CV 1.36 [1.30–2.00; 1.16–2.57]%, CST
coherence 0.62 [0.44–0.69; 0.15–0.76] from 1 to 5 Hz and 0.32 [0.13–0.38; 0.06–0.55] from 15 to 30
Hz, EEG–CST coherence 0.086 [0.024–0.153; 0.022–0.253]; median [first–third quartile; range]). The
CST coherence of ReMoto is at 12 units per group, the median of the people; *in the range* says
whether the force CV, the CST coherence from 1 to 5 Hz and that from 15 to 30 Hz are each within the
range of the seven, and whether the coherence of β is at least the median of the people with the
EEG; *in the middle half*, whether the first three are within the first and third quartiles:

| d | b | order | rate (spikes/s) | torque (% MVC) | force CV (%) | units | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | in the range | in the middle half |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 0% | 0% | 4 | 141.6 | 19.5 | 1.53 | 107 | 14.6 | 0.061 | 0.13 | 0.048 | 0.034 | y··· | y·· |
| 0% | 2.5% | 4 | 141.7 | 19.9 | 1.53 | 109 | 14.6 | 0.065 | 0.12 | 0.166 | 0.419 | y·yy | y·y |
| 0% | 5% | 4 | 140.8 | 20.2 | 2.09 | 109 | 14.5 | 0.080 | 0.15 | 0.423 | 0.695 | y·yy | ··· |
| 0% | 10% | 4 | 136.0 | 20.5 | 4.80 | 110 | 13.8 | 0.114 | 0.30 | 0.702 | 0.855 | ·y·y | ··· |
| 1% | 0% | 4 | 142.5 | 19.8 | 2.12 | 107 | 14.7 | 0.063 | 0.32 | 0.051 | 0.032 | yy·· | ··· |
| 1% | 2.5% | 4 | 142.1 | 20.0 | 2.06 | 109 | 14.7 | 0.068 | 0.26 | 0.193 | 0.445 | yyyy | ··y |
| 1% | 5% | 4 | 140.7 | 20.2 | 2.64 | 109 | 14.5 | 0.084 | 0.29 | 0.425 | 0.706 | ·yyy | ··· |
| 1% | 10% | 4 | 136.5 | 20.7 | 5.04 | 110 | 13.9 | 0.115 | 0.39 | 0.707 | 0.849 | ·y·y | ··· |
| 2% | 0% | 4 | 142.2 | 19.8 | 3.11 | 108 | 14.7 | 0.068 | 0.58 | 0.046 | 0.029 | ·y·· | ·y· |
| 2% | 2.5% | 4 | 141.8 | 20.0 | 3.42 | 108 | 14.6 | 0.074 | 0.57 | 0.169 | 0.433 | ·yyy | ·yy |
| 2% | 5% | 4 | 140.2 | 20.1 | 3.67 | 109 | 14.3 | 0.086 | 0.49 | 0.439 | 0.698 | ·yyy | ·y· |
| 2% | 10% | 4 | 135.8 | 20.5 | 6.01 | 110 | 13.8 | 0.119 | 0.55 | 0.695 | 0.855 | ·y·y | ·y· |
| 5% | 0% | 4 | 141.5 | 20.1 | 8.08 | 108 | 14.5 | 0.106 | 0.86 | 0.049 | 0.035 | ···· | ··· |
| 5% | 2.5% | 4 | 141.1 | 20.2 | 7.77 | 109 | 14.4 | 0.110 | 0.85 | 0.154 | 0.389 | ··yy | ··y |
| 5% | 5% | 4 | 139.5 | 20.4 | 8.46 | 109 | 14.1 | 0.123 | 0.84 | 0.409 | 0.685 | ··yy | ··· |
| 5% | 10% | 4 | 134.8 | 20.6 | 10.27 | 109 | 13.6 | 0.149 | 0.80 | 0.689 | 0.831 | ···y | ··· |
| 0% | 0% | 1 | 136.1 | 20.6 | 2.98 | 111 | 13.5 | 0.123 | 0.20 | 0.105 | 0.035 | ·yy· | ··· |
| 0% | 5% | 1 | 134.0 | 20.4 | 3.49 | 111 | 13.2 | 0.133 | 0.20 | 0.388 | 0.555 | ·yyy | ··· |
| 2% | 0% | 1 | 136.0 | 20.6 | 4.48 | 111 | 13.5 | 0.129 | 0.42 | 0.098 | 0.033 | ·yy· | ··· |
| 2% | 5% | 1 | 134.0 | 20.5 | 5.17 | 111 | 13.2 | 0.139 | 0.45 | 0.379 | 0.564 | ·yyy | ·yy |
| 0% | 0% | 10 | 144.6 | 19.4 | 0.91 | 105 | 15.4 | 0.042 | 0.08 | 0.037 | 0.034 | ···· | ··· |
| 0% | 5% | 10 | 142.8 | 19.9 | 2.16 | 107 | 15.1 | 0.065 | 0.07 | 0.465 | 0.747 | y·yy | ··· |
| 2% | 0% | 10 | 144.4 | 19.5 | 2.69 | 106 | 15.3 | 0.051 | 0.68 | 0.036 | 0.034 | ·y·· | ·y· |
| 2% | 5% | 10 | 142.6 | 20.1 | 4.04 | 107 | 15.0 | 0.073 | 0.55 | 0.452 | 0.740 | ·yyy | ·y· |

The command as published (order 4, no modulation) and the best one of the grid (d = 1%, b = 2.5%,
order 4), three seeds a level, against the people of each level:

| command | level | seeds | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | runs in the range on all four |
|---|---|---|---|---|---|---|---|---|
| d 0%, b 0%, order 4 | 15% | 3 | 14.4 [13.5–15.7] | 2.09 [1.92–2.93] | 0.11 [0.10–0.14] | 0.055 [0.054–0.056] | 0.031 [0.028–0.039] | 0 of 3 |
| d 0%, b 0%, order 4 | 20% | 3 | 19.5 [19.2–21.3] | 2.09 [1.53–2.78] | 0.12 [0.10–0.13] | 0.048 [0.046–0.055] | 0.034 [0.033–0.037] | 0 of 3 |
| d 0%, b 0%, order 4 | 25% | 3 | 25.1 [23.2–27.3] | 1.55 [1.47–1.68] | 0.11 [0.09–0.15] | 0.049 [0.044–0.050] | 0.033 [0.030–0.038] | 0 of 3 |
| d 0%, b 0%, order 4 | 30% | 3 | 29.1 [28.6–32.4] | 1.16 [1.13–1.90] | 0.09 [0.07–0.10] | 0.040 [0.038–0.042] | 0.033 [0.031–0.036] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 15% | 3 | 15.1 [14.6–15.2] | 4.02 [3.29–4.44] | 0.27 [0.22–0.34] | 0.198 [0.197–0.206] | 0.440 [0.412–0.442] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 20% | 3 | 20.0 [19.2–20.3] | 4.07 [2.06–4.10] | 0.27 [0.26–0.31] | 0.183 [0.181–0.193] | 0.416 [0.382–0.445] | 1 of 3 |
| d 1%, b 2.5%, order 4 | 25% | 3 | 25.1 [24.6–25.2] | 2.79 [2.28–2.85] | 0.28 [0.27–0.29] | 0.186 [0.176–0.187] | 0.421 [0.418–0.425] | 0 of 3 |
| d 1%, b 2.5%, order 4 | 30% | 3 | 30.1 [30.1–30.3] | 2.13 [1.87–2.78] | 0.22 [0.21–0.23] | 0.132 [0.122–0.136] | 0.334 [0.332–0.381] | 0 of 3 |

- **The command as published gives the force but not the common input.** Its force CV is inside the
  range of the people at every level (medians of the seeds 1.16 to 2.09%; one seed of the three at
  20%, 2.78%, is above it). Both CST coherences are below every person at every level: 0.07 to 0.15
  from 1 to 5 Hz (the lowest person 0.15 to 0.36, the medians 0.61 to 0.66) and 0.038 to 0.056 from
  15 to 30 Hz (the lowest person 0.06 to 0.11). In A11 the input that the motoneurons share is the
  trains of the axons of the tract, each motoneuron receiving part of them (section 11).
- **b sets the beta coherence, nearly alone.** The CST coherence from 15 to 30 Hz is 0.15 to 0.19 at
  b = 2.5%, 0.38 to 0.47 at 5% and 0.69 to 0.71 at 10%, whatever d and the order: b = 2.5% puts it
  in the middle half of the people, 5% above their third quartile and 10% above every person. The
  coherence of β itself with the CST is 0.39 to 0.45 at b = 2.5%, against the 0.086 of the EEG of
  the people: β has no noise of measurement and nothing else of the cortex, and the EEG of the
  people is a Laplacian of the scalp, so the two bound the coherence of a descending drive from
  either side and the criterion is one-sided. Up to 2.5% the oscillation adds nothing to the force
  CV (1.53% with and without it, at d = 0); at 10% it triples it.
- **d sets the low-frequency coherence, and with it the force CV.** From 1 to 5 Hz the CST coherence
  is 0.26 to 0.32 at d = 1%, 0.49 to 0.58 at 2% and 0.80 to 0.86 at 5% (order 4, b up to 5%); the
  force CV 2.1 to 2.6%, 3.1 to 3.7% and 7.8 to 8.5%. The two do not meet in the people: the d that
  brings the coherence to their middle half, 2%, puts the force CV above every person (2.57% at
  most), and the d that keeps the force CV inside their range with this seed, 1%, leaves the
  coherence below their first quartile (0.44). Section 11 found the same in the triceps surae of other people, where the
  slow input that gives their coherence makes the torque fluctuate more than measured; here it holds
  in the tibialis anterior, with the force of the same people whose units give the coherence.
- **The order changes both, and does not separate them.** At order 10 the force CV falls (0.91%
  without modulation, below every person; 2.69% with d = 2%, just above the highest) and the CST
  coherence from 1 to 5 Hz rises (0.68 at d = 2%); at order 1 the force CV rises (2.98% without
  modulation) and so do both coherences (0.20 and 0.105 without modulation). No order tried puts the
  force CV of d = 2% inside the range of the people.
- **The units fire faster and more regularly than the people's** in every run: 13.2 to 16.7 spikes/s
  with a CoV of 0.04 to 0.15, against medians of 10.8 to 11.8 spikes/s (10.0 to 16.1 across the
  people) and a CoV of 0.13 to 0.31. Order 1 and b = 10% bring the CoV nearest. Sections 11 and 15
  found the same, and a coherence between groups depends on it.
- **The modulation raises the torque at a given rate**, more with b than with d: at order 4 the rate
  that gives 20% falls from 141.6 to 136 spikes/s at b = 10%; with the two short runs the grid stays
  within 19.4 and 20.7% MVC.
- **The one command within the range at 20% does not hold across levels and seeds.** d = 1%, b =
  2.5%, order 4, with three seeds at each level (the run of the grid is seed 1 at 20%), is within
  the range on all four criteria in 1 of the 12 runs, that of the grid. At 15, 25 and 30% its CST
  coherence from 1 to 5 Hz, 0.21 to 0.34, is below every person (the lowest 0.33 to 0.36; at 20% the
  lowest is 0.15, one person); at 20% the force CV of seeds 2 and 3, 4.10 and 4.07%, is above every
  person (2.57%), against 2.06% with seed 1. Its CST coherence from 15 to 30 Hz (0.12 to 0.21) and
  the coherence of β (0.33 to 0.45) stay within the range, and above the median of the EEG, at every
  level. The force CV of the command as published also varies with the seed at 20% (1.53, 2.09 and
  2.78%), and seed 1 gives the lowest of both: the grid, on that seed, favoured a slow modulation.
- **So no command of the grid reproduces the three measures together**: none puts them in the
  middle half of the people at 20%, and the one that puts them in their range at 20% with seed 1
  leaves it at the other levels and with the other seeds.

**A trial of `calibrate` on the same case** (issue #153). It tries the tool; it does not choose a command.
`calibrate` of pyremoto searched the rate (130 to 150 spikes/s), the gamma order (1 to 10), d (0 to 5%) and
b (0 to 10%) with 24 runs of 32 s, as many as the grid, all with seed 1. The cost is the sum of the relative
errors against the medians of the people at 20% (force CV 1.36%, CST coherence 0.62 and 0.32) and against a
torque of 20% MVC, the last with a weight of 5, so that 1% MVC off costs 0.25. The best trial then ran with
seeds 2 and 3. The part `search` of `corticomuscular_coherence.py` makes it; step 0.05 ms, engine
`remoto-legacy-…-srs1-jnt1`. The costs of the table are all from the measures of the tables above, so those
of the search are beside those of the grid:

| run | seed | d | b | order | rate (spikes/s) | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | cost | in the range |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| grid, lowest cost | 1 | 0% | 2.5% | 4 | 141.7 | 19.9 | 1.53 | 0.12 | 0.166 | 0.419 | 1.44 | y·yy |
| grid, in the range on all four | 1 | 1% | 2.5% | 4 | 142.1 | 20.0 | 2.06 | 0.26 | 0.193 | 0.445 | 1.49 | yyyy |
| search, lowest cost (trial 19) | 1 | 0.12% | 2.99% | 4.9 | 144.0 | 20.9 | 2.38 | 0.10 | 0.229 | 0.501 | 2.11 | y·yy |
| the same command | 2 | 0.12% | 2.99% | 4.9 | 144.0 | 21.2 | 2.27 | 0.12 | 0.243 | 0.532 | 2.03 | y·yy |
| the same command | 3 | 0.12% | 2.99% | 4.9 | 144.0 | 23.7 | 2.34 | 0.12 | 0.233 | 0.503 | 2.72 | y·yy |
| search, in the range on all four (trial 20) | 1 | 0.98% | 1.81% | 4.6 | 143.3 | 20.9 | 2.27 | 0.28 | 0.107 | 0.313 | 2.11 | yyyy |

- **With as many runs of 32 s, the search found no better command than the grid.** Its lowest cost is 2.11,
  against 1.44, and nine of the 24 runs of the grid are below 2.11. The two did not have the same task: the
  grid took the rate of each command from one or two short runs of 6 s, and the search had to find it among
  the 24. The level is 0.2 to 0.4 of the cost in the six best trials.
- **It did not settle on one command.** The sampler draws its first 10 trials at random; the lowest cost that
  the search saw fell from 3.01 in them to 2.20 at trial 19 (counted from 0), and not in the four after it.
  Five trials are within 0.1 of it, with the order from 2.4 to 4.9, d from 0.12 to 0.98% and b from 1.3 to 4.2%.
- **The seed moves the cost more than the choice among those five:** the best command gives 2.03 to 2.72
  over three seeds. One seed for each candidate does not rank them; `seeds=` of `calibrate` runs several.
- **Both point to the same place.** One trial is in the range of the people on all four criteria, and it is
  near the only one of the grid that is. The cost puts it first in neither: the sum of the distances to the
  medians is not the criterion of the ranges. No trial puts the three measures in the middle half of the
  people, as no run of the grid does.

No default of the model was changed. The grid is a search on one level and one seed, and the check
of its best command at four levels and three seeds is against the same people: a fit, not a test on
data held out of it.

## 27. Conduction at two points and a block in a stretch of the axon

**In the clinic, a conduction block is found by comparing two points.** The nerve is stimulated
distally and proximally, and the compound muscle action potential (CMAP) to each is compared: a block
between the points lowers the amplitude and the area of the negative phase of the proximal one and
leaves the distal one whole, and a slowing between them delays the proximal one and lengthens it
(temporal dispersion). In ReMoto each nerve has one point of stimulus, and until now the block of
`axonConductionBlock` held along the whole axon: the velocity of a blocked axon becomes 0, which
`Motoneuron.setLatencies` takes as the minimum of 0.01 m/s, tens of seconds to the end plate.

**The simulation confirms the reading of the code: the block of before acts at every point.**
`AxonSegmentOptionTest` runs `projectfr-h-reflex-m-wave` (its seed, step 0.05 ms, 30 ms) with the
pulse at 40 mA, which recruits every motor axon of the soleus (the M wave is the same from 25 mA up),
and the stimulus at two points of the posterior tibial nerve, which runs 0.8 m from the end plate to
the spinal entry: at 0.2 m from the end plate, the point of the scenario, and at 0.08 m. The M wave is
measured on `emg-bruto-SOL` from 5 to 25 ms with the measures of the runner (`amp`, `area`,
`latency`, `duration`, issue #120). Without a
block it is 5.70 mV at the distal point and 5.13 mV at the proximal one, a ratio of 0.90 (area 0.97,
duration 1.05). With half of the pool blocked along the whole axon, counted from the slowest, it is
4.48 and 4.18 mV: 0.79 and 0.81 of the amplitude without a block. The same axons leave the M wave at
both points, as a loss of axons would. Half of the pool blocked takes only about a fifth of the
amplitude, because the block counts from the slowest axons, those of the S units, and the
potentials of the fast units are the largest (as the description of the scenario says).

**The stretch (`axonSegment`, issue #126).** Per motoneuron pool, `from` and `to` give a stretch of
the nerve in m from the end plate, on the axis of `STIMULUS_END_PLATE` (the spinal entry is at
`STIMULUS_END_PLATE + STIMULUS_SPINAL_ENTRY`), and `velocityFactor`, from above 0 to 1 (1 without it),
the velocity inside the stretch over that of each axon. With the stretch:

- **The blocked axons are blocked only there.** Outside it they conduct at their own velocity, so a
  spike of the stimulus below the stretch reaches the muscle, and one above it does not. A spike of the
  stimulus does not reach the soma across the stretch, nor the spike of the soma the muscle
  (`Motoneuron.isBlockedToSpinal`, `isBlockedToEndPlate`). A way that only touches an end of the stretch
  is not stopped; a stimulus inside it reaches neither side.
- **Every axon of the pool is slower inside the stretch**, by `velocityFactor`. Its latencies add the
  length outside at its velocity and the length inside at the velocity of the stretch, each rounded
  to the step, as before (`AxonSegment.conductionMs`). The velocity of an axon is that of the tables,
  or of `axonVelocityDistribution`, and after `skinTemperature`; the table of motoneuron properties
  shows it, the velocity outside the stretch, also for a blocked axon.
- **What stays as it was.** The afferents have no stretch, and the spike of a soma reaches its
  synapses on the Renshaw cells whatever the stretch, since they are next to the soma. There is one
  stretch per pool, the same for all its axons.

Without the setting nothing changes, bit for bit (the golden masters); the engine version is the same.
A stretch with no block and `velocityFactor` 1 also changes nothing, bit for bit, at both points.

**The two points (`Scenario.move_stimulus` and `two_point_conduction` in `pyremoto`).** The first
moves the point of the stimulus of a nerve along it and keeps its length; the second takes the
`evoked_response` to each point and the distance between them and gives the ratios proximal over
distal of the amplitude, of the area and of the duration, and the velocity between the points,
their distance over the difference of the latencies. With the stretch from 0.12 to 0.16 m, between
the two points of the test:

- **Half of the pool blocked in the stretch**: the distal run is the run without a block, bit for
  bit, and the M wave of the proximal one is that of the block of before, bit for bit, since the same
  axons are blocked and the others conduct as before. The proximal amplitude is 0.73 of the distal
  (a drop of 27%; area 0.73), against 0.90 without a block.
- **Half the velocity in the stretch, no block**: the distal M wave does not change, and the velocity
  between the points falls from 51.4 to 38.6 m/s, 0.75 of it, as `0.12 / (0.08 / v + 0.04 / (v / 2))`
  gives. The proximal amplitude falls by 3.4% (5.13 to 4.96 mV) and its duration grows from 2.71 to
  2.75 ms: with no axon blocked, the dispersion alone lowers it, by the cancellation of the phases of
  the potentials.

These two points are a demonstration on the nerve of the scenario, 0.12 m apart; they are not the
sites of a clinical montage of the soleus, which is usually stimulated at the popliteal fossa only.

**The criteria of the clinic, as reported, and what they say of these numbers.** The 2021 guideline
of the European Academy of Neurology and the Peripheral Nerve Society for chronic inflammatory
demyelinating polyradiculoneuropathy (Van den Bergh et al., 2021, *Eur J Neurol* 28:3556–3583,
also in *J Peripher Nerv Syst*) was not read here: its publisher refused the automated reading. Two
articles on PMC that apply it report its criteria. I. N. van Doorn et al. (2026, *Eur J Neurol*
33:e70726) report a conduction
block as a reduction of at least 30% of the negative-peak CMAP amplitude, proximal against distal (at
least 50% between the axilla and Erb's point), with the tibial nerve excluded; a temporal dispersion
in the tibial nerve as an increase of at least 100% of the CMAP duration, proximal against distal;
and, in the guideline of 2010 (EFNS/PNS; Van den Bergh et al., 2010, *Eur J Neurol* 17:356–363), a
partial conduction block of at least 50%. Mercan et al.
(2025, *Eur J Neurol* 32:e70450) report that the 2021 revision kept a single benchmark of a reduction
above 30%, and argue that a reduction of 30% with a marked dispersion is more likely the cancellation
of phases than a true block. The threshold of the dispersion in the other nerves was not read in a
source.

So, of the numbers above: the soleus is a muscle of the tibial nerve, which the 2021 criterion of
block leaves out; and half of the pool blocked between the points, from the slowest axon, gives a
drop of 27%, below the 30% of that criterion, because the slowest units carry little of the
amplitude; a block that reaches it would need a larger fraction of the pool (not measured here).
No default of the model was changed.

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
the 12 s of `aidp-position-task-s0`, `PositionTaskAnkleTest` and `PositionJointOptionTest`):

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

**The scenario (E9, `ankle-clonus`).** It is `aidp-position-task-s0` with five changes:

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
  `remoto-25-position-task`).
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
| `gammaCa` 0.3, the persistent current of the dendrite | the soleus fires (756) and the foot oscillates (5.4°) | 419.7 ± 5.1 ms (2.38 Hz), 6.3 ± 0.5° |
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

## 29. Threshold tracking: the excitability of the node of Ranvier

**What is asked (issue #128).** The node of Ranvier at the point of the stimulus (`AxonNode`,
`thresholdModel` "node") has the parameters of Howells, Trevillion, Bostock and Burke (2012, *J
Physiol* 590:1625–1640, PMC3413487), who fitted the model of the human axon of Bostock to the
recordings of the median nerve of 10 people. Two questions: does the node of ReMoto, rebuilt from the
tables and from an appendix whose equations are cut in the published version, give what those people
gave; and what does the difference of its pump currents from those of the table change?

**The protocols.** `ThresholdTracking` in the core, `remoto threshold-tracking` in the command line and
`threshold_tracking` in pyremoto run the four of the clinical examination (Kiernan et al., 2000,
*Muscle Nerve* 23:399–409) with the extensions of the article. A test pulse of 1 ms is adjusted by
bisection, to 0.01% of the control threshold, until it is the smallest that fires the node within 5 ms
of its end:

- **strength–duration:** pulses of 0.2 to 1.0 ms (motor) and 0.1 to 0.5 ms (sensory); the time
  constant is that of Weiss's law, the line of the threshold charge against the width;
- **threshold electrotonus:** a test every 10 ms during and for 100 ms after currents of ±20 and ±40%
  of the control threshold for 100 ms, −70% for 200 ms and −100% for 300 ms; the last test inside a
  current ends with it. TEd(90–100) is the mean reduction of the tests from 90 to 100 ms of +40%;
- **current–threshold:** a test 200 ms into currents from +50 to −100% in steps of 10%; the resting
  slope is that of the current against the threshold reduction from −10 to +10%;
- **recovery cycle:** a test at 18 intervals from 2 to 200 ms after a pulse of 1 ms at 3 times the
  threshold, as in the article, from start to start. The superexcitability and the late
  subexcitability are means of the three intervals around the extreme, and the relative refractory
  period the first crossing of the control, on a logarithmic axis.

Each test starts from an axon at rest, so there is no memory of the test before.

**One node is enough, and that decides how to track.** In a nerve the target is a share of the maximal
M wave. In ReMoto every axon of a kind has the same channels and its threshold scales the stimulus, so
the axon at the target sees a conditioning current as the same share of its own threshold, and the
change of threshold in percent is that of one node (`ThresholdTrackingTest` checks it on 21 axons of 5
to 15 mA, to 0.1). The engine agrees: in `projectfr-h-reflex-m-wave` with the node in the nerve PTN,
pulses of 1, 0.4 and 0.2 ms at the intensities that the tracked ratios make equal (those of 11, 12, 13,
14 and 16 mA at 1 ms; 36 °C, `pulseSteps` "width", seed 1) recruit exactly the same units of the
soleus: 4, 54, 204, 339 and 617 of 900. The M wave of the longer pulse is up to 9% smaller, since its
spikes start further apart.
The other way, a run of the engine per stimulus, would take about 15 runs per threshold and 201
thresholds per axon; the node gives the four protocols of one axon in about 5 s (step 0.05 ms, the
machine of section 28 with other runs going on).

**The result.** The people are the mean ± standard error of the article, the skin at 33.9 ± 0.2 °C
(motor) and 34.0 ± 0.2 °C (sensory); the node at 34 °C (section 13) and at the 36 °C of the parameters;
step 0.05 ms. A step of 0.01 ms changes the superexcitability by less than 0.3 and the time constant by
less than 2 µs.

| measure | people, motor | node, 34 °C | 36 °C | people, sensory | node, 34 °C | 36 °C |
|---|---|---|---|---|---|---|
| strength–duration time constant, µs | 425 ± 23 | 430 | 375 | 561 ± 49 | 584 | 524 |
| TEd(90–100), % | 45.7 ± 0.7 | 45.2 | 43.1 | 41.3 ± 1.2 | 40.8 | 38.3 |
| resting current–threshold slope | 0.57 ± 0.02 | 0.57 | 0.60 | 0.75 ± 0.07 | 0.74 | 0.78 |
| −100% for 300 ms: peak, % | | −388 at 110 ms | −377 | −359 ± 12, at 100 to 110 ms | −330 at 100 ms | −312 |
| the same: recovery from the peak to the end | | 56 | 52 | 85 ± 5 | 63 | 56 |
| relative refractory period, ms | 2.8 ± 0.1 | 2.41 | 2.33 | 3.5 ± 0.1 | 3.10 | 2.87 |
| refractoriness at 2.5 ms, % | 8.5 ± 2.9 | −2.3 | −3.6 | 31 ± 4 | 53 | 12 |
| superexcitability, % | −22.0 ± 2.2 | −10.6 | −6.5 | −16.0 ± 2.2 | −12.0 | −11.6 |
| late subexcitability, % | 16 ± 1 (the text does not say of which axon) | 15.1 | 15.1 | | 11.6 | 11.1 |

- **At the temperature of the recordings the node gives the people back** in the three measures of the
  membrane below threshold: the time constant, the electrotonus under a depolarizing current and the
  slope at rest are within one standard error, in both axons. At 36 °C the time constant and
  TEd(90–100) of both are lower. The parameters of the table are written at 36 °C and the fit was made
  on nerves at 34, so a comparison with an exam has to set the temperature of the node.
- **The long hyperpolarization is right in shape.** The threshold peaks at 100 to 110 ms and comes back
  as the h current opens, more in the sensory axon than in the motor one, as in the people. The size is
  8% smaller in the sensory axon, 2.4 standard errors, and the recovery 63 against 85 ± 5. Figure 4A
  of the article, read by eye, gives the motor axon about −395% at the peak and −335 at the end; the
  node gives −388 and −332.
- **The recovery cycle is where they differ.** The motor axon of the node is too little superexcitable,
  −10.6 against −22.0 ± 2.2%, and both axons leave the refractory period about 0.4 ms early. The late
  subexcitability agrees.
- **The conditioning pulse weighs on that difference.** With a pulse just enough for a spike (1.05
  thresholds) in place of 3, at 34 °C, the superexcitability is −16.5% in the motor axon and −14.4% in
  the sensory one, and the relative refractory period 2.99 and 3.70 ms. What such a pulse leaves in the
  node beyond the spike, for as long as it lasts, is slow and fast K⁺ channels open. In the people the
  pulse was of 3 thresholds; how the model of the article was conditioned when it was fitted is not in
  its text. So the cause of the difference is not located.

**The pumps.** `AxonNode` takes as pump currents those that hold the resting potentials of table 1: −41.2
pA in the node and −9.2 in the internode of the motor axon at 36 °C, against −33.3 and −7.9 in the table,
and −60.6 and −11.4 in the sensory one against −54.4 and −4.3. With the node at 34 °C the currents that
hold the same potentials are −35.4 and −7.5 (motor) and −53.9 and −7.7 (sensory). **So most of the
difference is the temperature:** the currents of the table are near those of the node at the temperature
of the recordings. The one that stays apart is the internode of the sensory axon. With the currents of the
table in place of those of the node (a copy of the equations outside the engine, step 0.01 ms, one test at
95 ms for TEd):

| | rest of the node, mV | time constant, µs | TEd, % | slope at rest | superexcitability, % |
|---|---|---|---|---|---|
| motor, 34 °C: those that hold the rest, then those of the table | −84.40, −84.52 | 430, 427 | 45.9, 46.3 | 0.57, 0.56 | −10.8, −11.0 |
| motor, 36 °C | −84.40, −84.92 | 375, 364 | 43.6, 45.4 | 0.60, 0.55 | −6.7, −7.7 |
| sensory, 34 °C | −80.30, −80.38 | 584, 580 | 41.8, 42.3 | 0.74, 0.73 | −12.1, −13.8 |
| sensory, 36 °C | −80.30, −80.82 | 524, 504 | 39.0, 41.1 | 0.78, 0.72 | −11.7, −13.9 |

At 34 °C the choice moves none of these of the motor axon by more than 2%, so it does not explain the
superexcitability either.

**What was not done.** The figures of the article were not digitised: the comparison is with the numbers
of its text, and by eye with its figure 4. The diseases that these exams look at (a change of a
conductance) are not an option of the node. Nothing here changes a run: the protocols are apart from the
engine, whose version is the same. `python/examples/threshold_tracking.py` makes every number of the
first table, and the command writes the curves.

## 30. Fasciculations: the ectopic discharges of the motor units at rest

**What is asked (issue #129).** A fasciculation is a spontaneous discharge of a motor unit at rest,
a single potential on the EMG. Fasciculations are frequent in amyotrophic lateral sclerosis (ALS) and
in benign fasciculation syndrome (BFS), and their rate on the surface EMG has been proposed as a
measure of ALS. In ReMoto a motoneuron fired only from its inputs, so a pool at rest gave no potential
at all. Here an option that makes the motor axons fire on their own, its sources, and the rate and
the potentials it gives on the EMG of the soleus at rest.

- **Where they start.** A nerve stimulus proximal to the recording collided with about 80% of 100
  fasciculations of patients with lesions of the lower motor neuron, so these started below the point
  of the stimulus, a share the author took as an underestimate (Roth, 1982, Ann Neurol 12:542,
  doi:10.1002/ana.410120607, abstract read). Of 201 fasciculations followed by their F response, 97%
  in controls and 89% in patients started between the muscle and the point of stimulation (Roth, 1984,
  J Neurol Sci 63:299, doi:10.1016/0022-510x(84)90152-7, abstract read). In the extensor digitorum
  brevis of 10 patients with ALS, the impulses went back up the axon and the fasciculations went on
  after a block of the nerve with lidocaine: a distal, multifocal triggering (Conradi, Grimby and
  Lundemo, 1982, Muscle Nerve 5:202, doi:10.1002/mus.880050305, abstract read). With two needles in the
  tibialis anterior, the fasciculations locked in time at both, taken as of spinal origin, were 14.3%
  (155 of 1,096) in ALS with neurogenic change, 27.3% (150 of 544) in ALS without it and 44.9% (105 of
  234) in BFS (de Carvalho and Swash, 2013, JAMA Neurol 70:1562, doi:10.1001/jamaneurol.2013.4437,
  read in full). Both kinds occur in one muscle: of 30 fasciculating units of the biceps or the vastus
  lateralis in ALS that fired more than 100 times in 15 min, 23 had a refractory period of 3 to 4 ms
  and intervals above 15 ms distributed as in a Poisson process, 5 of them with doublets about 5 ms
  apart, and 7 fired as a motoneuron does, with a preferred interval of about 80 ms (Kleine,
  Stegeman, Schelhaas and Zwarts, 2008, Neurology 70:353, doi:10.1212/01.wnl.0000300559.14806.2a,
  abstract read).
- **Their F response.** A fasciculation that starts in the axon reaches the soma and may come back as
  an F response. In the gastrocnemius, the intervals from a fasciculation to its repeat peak at 35 ms
  in ALS and at 32 ms in BFS, in 4 and 5 of 7 patients (Kleine, Boekestein, Arts, Zwarts, Schelhaas
  and Stegeman, 2012, Clin Neurophysiol 123:399, doi:10.1016/j.clinph.2011.06.032, abstract read).
- **How often.** On 30 min of high-density surface EMG in 20 patients with ALS and 5 with BFS, followed
  for up to 7 visits, the baselines are 51.8 potentials a minute in the gastrocnemius in ALS (79.7 in
  the strong muscles, 23.8 in the weak) and 15.5 in BFS, and 62.6 and 4.0 in the biceps (Bashford,
  Wickham, Iniesta, Drakakis, Boutelle, Mills and Shaw, 2020, Brain Commun 2:fcaa018,
  doi:10.1093/braincomms/fcaa018, the Results read in full). They are the intercepts of linear
  mixed-effects models, not medians. In the biceps, 30 min each, the medians are 35.2 a minute in 39
  people with ALS and 6.1 in 17 healthy people (Tamborska et al., 2020, Brain Commun 2:fcaa141,
  doi:10.1093/braincomms/fcaa141).
- **Which units.** No source found gives the fraction of the units of a muscle that fasciculate, nor
  the rate of a unit taken at random: the units of Kleine et al. (2008) were chosen for firing more
  than 100 times in 15 min, above 0.11 Hz.

**The rule** (`fasciculationRate`, in Hz, and `fasciculationOrigin`, per pool; engine `fsc1`). Each
motoneuron of the pool draws the intervals between its discharges from an exponential distribution
of mean 1/rate, a Poisson process, with the same rate in every motoneuron of the pool. The draws come
from a generator of each motoneuron, derived from the seed of the run (`Rng.independent(String, int)`,
the purpose `fasciculation` and the pool), so no other draw changes; a draw is fired at the step that
holds it.

- **At the terminal** (`"distal"`, the default, where most start). The discharge reaches the muscle at
  the step of the draw, unless a spike reached the terminal less than the refractory period of the axon
  before. If a spike of the soma or of a stimulus is on its way down below the point of the stimulus,
  the two collide: that spike never reaches the muscle, and the discharge takes its place there and
  goes no further. Otherwise the discharge goes up: it reaches the point of the stimulus after the
  latency of that stretch, leaves the axon refractory there, and goes on to the soma as the antidromic
  spike of a stimulus does, with its collisions, its invasion of the soma unless the soma is refractory,
  and, with the F wave (section 20), its recurrent discharge. A spike that comes down to the point of
  the stimulus while a discharge is on its way up below it meets it, and both stop.
- **At the soma end of the axon** (`"proximal"`). The discharge fires the soma, unless the soma is
  refractory, and goes down as a spike of the soma does.

The rule leaves out: the fraction of the units that fasciculate (every motoneuron of the pool has the
rate); the doublets and the units that fire as a motoneuron does (Kleine et al., 2008); an origin in
the middle of the axon or in the roots, and several origins in one axon; a rate that changes with
time, with the contraction or with the course of the disease; and, with the node of Ranvier at the
point of the stimulus, the refractoriness that the passage of a discharge leaves at the node.

**The tests** (`FasciculationTest`, the soleus at rest in `projectfr-h-reflex-m-wave` with the nerve
off, where its 900 motoneurons never fire and the EMG is exactly 0; seed 1, step 0.05 ms):

- a rate of 0, with either origin, gives the outputs of the scenario without the keys, bit for bit;
- at 2 Hz for 250 ms, 431 discharges, where 450 ± 21 are expected, and an index of dispersion of the
  counts of the units of 1.05, that of a Poisson process;
- each discharge of the terminal invades the soma after the whole axon (the end plate to the stimulus
  and the stimulus to the spinal cord, each rounded to the step), or a step later, and each one of the
  soma end reaches the terminal after the same time (181 discharges each, 120 ms);
- every potential of the EMG at rest starts at a discharge, one potential per discharge but those that
  overlap (0.03 Hz for 600 ms, seed 3: 19 discharges, 14 potentials);
- a pulse of 60 mA after discharges at 20 Hz: the units whose discharge was still below the point of
  the stimulus (73), had passed it less than the refractory period before (15), or left the terminal
  while the spike of the stimulus came down (65) give no spike at the time of the M wave, and the
  others answer (747), Roth's collision;
- with the recurrent discharge at 1, each fasciculation with no other spike of its unit within the way
  there and back comes back 31.35 to 37.50 ms later (169 fasciculations, 2 Hz for 150 ms), against the
  peaks of 32 and 35 ms of Kleine et al. (2012) in the gastrocnemius;
- the same seed draws the same with 1 and 3 threads, and another seed draws others;
- lost motoneurons do not fasciculate, those that stay fasciculate as without the loss, and with the
  fibres of the lost half of the pool all adopted (`reinnervation` 1, uniform) the EMG is that of the
  pool without reinnervation times 5.357;
- the keys are kept in `settings` and come back; the defaults are not stored; −1, 101 and `"soma"` are
  refused.

**The measures** (`python/examples/fasciculations.py`). The soleus at rest: `projectfr-h-reflex-m-wave`
with the nerve off, its 900 motoneurons, the seed of the subject 1, runs of 30 s with the seeds of the
run numbered from 1, step 0.05 ms, the EMG without noise (`emg-bruto-SOL`). A potential starts where
the EMG leaves 0.1 µV after 1 ms or more within it; a potential is alone with no other discharge of the
pool within 30 ms, and its peak to peak is taken on those alone. The programmed rate is the
motoneurons times the rate, a minute, with the interval that holds 95% of the Poisson counts of that
mean over the time of the runs. Engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1`;
an AMD Ryzen 5 7500X3D with Windows 11 Pro and Java 25.0.5.1 (Temurin).

| case | runs | motoneurons | programmed, a minute (95%) | discharges a minute | potentials a minute | potentials of more than one discharge | peak to peak alone, µV (median and quartiles) |
|---|---|---|---|---|---|---|---|
| the pool, 0.001 Hz | 4 (seeds 1 to 4) | 900 | 54.0 (44.0 to 64.5) | 52.0 | 51.5 | 1 of 103 | 15.9 (8.7 to 31.6) |
| half the pool lost, 0.002 Hz | 2 (seeds 1 and 2) | 450 | 54.0 (40.0 to 69.0) | 48.0 | 48.0 | 0 of 48 | 9.0 (4.0 to 22.1) |
| the same, its fibres adopted by the neighbours | 2 (seeds 1 and 2) | 450 | 54.0 (40.0 to 69.0) | 48.0 | 48.0 | 0 of 48 | 45.2 (18.5 to 126.7) |

- **The rate on the EMG is the rate programmed.** At 0.001 Hz the 900 motoneurons give 51.5 potentials
  a minute on the EMG, against 54.0 programmed, inside the 95% of the Poisson counts (44.0 to 64.5);
  the potentials are one fewer than the discharges, two of which made one potential. That is the
  order of the 51.8 a minute of the gastrocnemius in ALS of Bashford et al. (2020), by the choice of
  the rate: the rate is an input, not a prediction.
- **The potentials grow with reinnervation.** With half the pool lost (`motoneuronLoss` 0.5, the 450
  largest motoneurons) and 0.002 Hz, so that the same 54 a minute are programmed, the 450 that stay
  give 48 discharges a minute, inside 40 to 69. With all the fibres of the lost half adopted by their
  neighbours (`reinnervation` 1, `reinnervationRule` `"neighbors"`, issue #122), the same discharges,
  run by run, give potentials about five times as large at the median: 45.2 µV (18.5 to 126.7) against
  9.0 µV (4.0 to 22.1). Without the loss the 900 units give 15.9 µV: the units that stay are the
  smaller ones.
- **The rate of the whole muscle and that of a unit cannot both be matched.** With every motoneuron at
  the rate, 54 a minute make each unit fire once in about 17 min, where the units that Kleine et al.
  (2008) followed fired above 0.11 Hz, once in 9 s or less. Both would need the fraction of the units
  that fasciculate, which no source found gives; it is not in the rule.

No default of the model was changed: without the keys no motoneuron fires on its own, and the public
scenarios keep their references.

## 31. The estimates of the number of motor units

**What is asked (issue #127).** In a person nobody knows how many motor units a muscle has: the number is
estimated from the M wave and from the EMG, and each method has its own assumptions. In ReMoto the number
is a parameter, and so are the loss of motoneurons (`motoneuronLoss`, issue #80) and the fibers that the
units that stay adopt (`reinnervation`, issue #91). Here the methods, run on the signals of the model, and
how far each one is from the number it has. One thing was missing: in the original the same stimulus always
fires the same axons.

### 31.1 The threshold of the axon from one stimulus to the next

- **In people it varies.** Hales, Lin and Bostock (2004, J Physiol 559:953,
  [doi:10.1113/jphysiol.2004.068726](https://doi.org/10.1113/jphysiol.2004.068726), read in full) gave
  pulses of 0.1 ms every 0.5 s to single motor axons of nine people. The probability of a response against
  the intensity was always a cumulative Gaussian, and its SD over its mean, the relative spread, was 1.65 ±
  0.26% (mean ± SD; 1.29 to 2.12%). The slow drift of the threshold had been followed and removed.
- **The option.** `nerveStimulus.<nerve>.thresholdFluctuation` (engine `flt1`; *Threshold fluctuation* in
  the editor) is that coefficient of variation, 0 by default, the original. Above 0, each motor and sensory
  axon of the nerve draws its threshold again at each pulse, T · (1 + spread · z), with T its own threshold
  and z a standard normal draw of a generator of its own, derived from the seed of the run, so no other draw
  of the run changes. It goes with the threshold by current and with that by charge.
- **What it does.** `projectfr-h-reflex-m-wave`, one pulse of 1 ms on the PTN at 12 mA, the subject fixed
  (`subjectSeed` 1), seeds 1 to 6 of the run. Without it, the same 55 motor axons of the soleus fire in every
  run. With 0.0165, 55.7 on average (55.5 from the Gaussian and the thresholds of the axons): 34 fire in all
  six runs and 81 in at least one. At 60 mA, above every threshold, the outputs are identical with and
  without it (`ThresholdFluctuationTest`).
- **What it leaves out.** The draws are independent from one stimulus to the next and the spread is the same
  for every axon, at every width of the pulse. Hales et al. did not measure sensory axons, and the drift that
  they removed is not here.

### 31.2 The estimates

The four are functions of pyremoto; they take the M waves and the EMG as numbers, so a recording of a
person goes in as a run does.

- **The CMAP scan** (`cmap_scan`): the M wave, peak to peak, at each of hundreds of intensities, each a run
  of its own of the same subject with one seed. One run per stimulus leaves nothing of one pulse in the next.
- **The incremental method** (`incremental_mune`): the largest M wave over the mean of the first ten steps,
  as Rashidipour and Chan (2008, Can J Neurol Sci 35:153,
  [doi:10.1017/S0317167100008568](https://doi.org/10.1017/S0317167100008568), read in full) describe the
  method of McComas et al. (1971, J Neurol Neurosurg Psychiatry 34:121,
  [doi:10.1136/jnnp.34.2.121](https://doi.org/10.1136/jnnp.34.2.121), abstract read). Units that alternate
  look like new steps, and the estimate grows with them: "erroneous overestimation" is the term of Peng et
  al. (2016, [PMC4980248](https://pmc.ncbi.nlm.nih.gov/articles/PMC4980248/)).
- **The multiple point stimulation is not here.** It avoids the alternation by taking the first unit at each
  of many points of the nerve. In ReMoto the threshold belongs to the axon, not to the point, so every point
  would give the same first unit.
- **The staircase** (`staircase_mune`): the smallest number of steps whose staircase passes, on average,
  within 15 µV of every response of the scan, three times a noise of 5 µV, the criterion of the StairFit of
  Chen et al. (2023, [PMC10032645](https://pmc.ncbi.nlm.nih.gov/articles/PMC10032645/), read in full). The
  count depends on how the stairs are placed. In simulations like theirs, 500 stimuli with 20, 50, 100 and
  150 units and no alternation, they publish 17.6, 53.0, 105.2 and 149.4 units. Here stairs that start evenly
  spaced and go to the nearest minimum give 16.9, 39.8, 91.0 and 127.9 (`search="local"`, the default; means
  of 20 scans), and the stairs of the smallest distance there is, found by dynamic programming, 11.0, 27.4,
  53.0 and 77.1 (`search="exact"`). So the criterion alone is met with about half of the units, and the
  published count needs a search that stops before the minimum. Their code was not available, so that theirs
  does is a hypothesis.
- **The MScanFit is not here.** Bostock (2016, Muscle Nerve 53:889,
  [doi:10.1002/mus.24945](https://doi.org/10.1002/mus.24945), abstract read) fits a model of the units, with
  their alternation, to the scan. The articles read call the program free and give neither its license nor
  its source.
- **The MUNIX** (`munix`): an index from the largest M wave and the EMG of contractions at several forces
  (Nandedkar et al., 2010, Muscle Nerve 42:798,
  [doi:10.1002/mus.21824](https://doi.org/10.1002/mus.21824), abstract read), with the equations of Li, Rymer
  and Zhou (2012, [PMC3556460](https://pmc.ncbi.nlm.nih.gov/articles/PMC3556460/), read in full): the ideal
  count, the power of the M wave times the area of an epoch of EMG over the area of the M wave times the
  power of the epoch, fitted by a power law of the area and read at 20 mV·ms, with the criteria of Zhou, Li
  and Rymer (2012, [PMC3514832](https://pmc.ncbi.nlm.nih.gov/articles/PMC3514832/), read in full) and the
  epochs of 300 ms of Boulay et al. (2025,
  [PMC12435161](https://pmc.ncbi.nlm.nih.gov/articles/PMC12435161/), read in full). It is an index, not a
  count: in their model, 120, 90, 60 and 30 units gave 332, 250, 161 and 72. So it is compared by its
  relative fall.

### 31.3 Against the number of the model

**The runs** (`python/examples/motor_unit_number.py`). The TA of `recruitment-ta-trapezoid` (350 units; the
threshold by current), subjects 1 to 3 (`subjectSeed`). A quarter, half or three quarters of the motoneurons
are lost, the largest first, and the units that stay adopt none or all of the orphan fibers, every one the
same share (section 19 has the other rule). Step 0.05 ms, engine `remoto-legacy-…-pls1-flt1`.

- The scan: 500 pulses of 1 ms on the CPN, from 10 to 22 mA (the axons have thresholds of 10.9 to 20.1 mA in
  subject 1), the fluctuation 0.0165. Each response is the peak to peak of `emg-bruto-TA` from the pulse to
  25 ms after it, with a Gaussian noise of 5 µV added. Subject 1 also without the fluctuation.
- The contractions: each axon of the tract with a mean interval of 10, 8, 7, 6, 5 and 4 ms, whole numbers as
  the engine reads them, so from 100 to 250 spikes/s, the maximal contraction of the scenarios; 1.4 s each,
  the EMG from 0.5 s on, in 18 epochs of 300 ms, without noise.
- The case of the kept M wave needs no run of its own. Every unit that stays adopts the same share, so the
  adoption multiplies the EMG by one factor: between the runs with all the fibers adopted and those with
  none it is the same at every intensity and in every contraction, to 1 part in 100,000. The adoption that
  gives back the M wave of the subject without loss is therefore the runs without adoption times 1.48, 2.91
  and 11.2, with the noise added after it.

Each estimate of a scan is the mean over 20 draws of the noise. The table has the mean of the three subjects
and, in brackets, the smallest and the largest, where they differ:

| Loss | Fibers adopted | Units | M wave (mV) | Incremental | Staircase, local | Staircase, exact | Index at 5 mV·ms |
|---|---|---:|---:|---:|---:|---:|---:|
| 0% | none | 350 | 3.47 | 65 [50–83] | 30 [30–32] | 26 [26–27] | 40 |
| 25% | none | 263 | 2.35 | 37 [29–49] | 21 | 19 | 27 |
| 50% | none | 175 | 1.19 | 31 [28–34] | 9 | 9 [8–9] | 14 |
| 75% | none | 88 | 0.31 | 11 [11–12] | 2 | 2 | 4 [4–5] |
| 25% | keeps the M wave | 263 | 3.47 | 39 [31–54] | 30 [27–32] | 26 [25–28] | 38 [37–38] |
| 50% | keeps the M wave | 175 | 3.47 | 42 [32–49] | 23 [22–24] | 20 [20–21] | 32 [32–33] |
| 75% | keeps the M wave | 88 | 3.47 | 21 [17–27] | 18 [14–23] | 15 [13–17] | 24 [23–25] |
| 25% | all | 263 | 5.22 | 43 [33–54] | 43 [41–47] | 36 [35–38] | 52 [51–52] |
| 50% | all | 175 | 6.20 | 47 [37–52] | 40 [39–40] | 32 [31–33] | 51 [50–52] |
| 75% | all | 88 | 6.46 | 22 [17–29] | 32 [29–36] | 25 [22–28] | 37 [36–39] |

Over the same subject without loss:

| Loss | Fibers adopted | Units | M wave | Incremental | Staircase, local | Staircase, exact | Index at 5 mV·ms |
|---|---|---:|---:|---:|---:|---:|---:|
| 0% | none | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 |
| 25% | none | 0.75 | 0.68 | 0.57 [0.53–0.59] | 0.69 [0.65–0.72] | 0.73 [0.70–0.75] | 0.68 |
| 50% | none | 0.50 | 0.34 | 0.49 [0.41–0.56] | 0.30 [0.27–0.32] | 0.33 [0.30–0.35] | 0.35 [0.34–0.35] |
| 75% | none | 0.25 | 0.09 | 0.19 [0.13–0.25] | 0.07 [0.06–0.07] | 0.08 [0.07–0.08] | 0.11 [0.10–0.12] |
| 25% | keeps the M wave | 0.75 | 1.00 | 0.60 [0.55–0.65] | 0.98 [0.85–1.09] | 1.01 [0.93–1.08] | 0.95 [0.93–0.96] |
| 50% | keeps the M wave | 0.50 | 1.00 | 0.65 [0.59–0.73] | 0.75 [0.69–0.79] | 0.78 [0.76–0.82] | 0.81 [0.79–0.82] |
| 75% | keeps the M wave | 0.25 | 1.00 | 0.34 [0.20–0.44] | 0.60 [0.48–0.72] | 0.58 [0.51–0.63] | 0.60 [0.58–0.62] |
| 25% | all | 0.75 | 1.50 | 0.68 [0.55–0.84] | 1.42 [1.31–1.57] | 1.40 [1.31–1.47] | 1.29 [1.27–1.31] |
| 50% | all | 0.50 | 1.79 | 0.73 [0.61–0.86] | 1.30 [1.24–1.34] | 1.23 [1.21–1.26] | 1.28 [1.25–1.31] |
| 75% | all | 0.25 | 1.86 | 0.35 [0.21–0.48] | 1.06 [0.98–1.14] | 0.95 [0.85–1.03] | 0.93 [0.90–0.97] |

1. **None gives the number.** With 350 units the estimates go from 26 to 65. The mean unit is of 10 µV
   (3.47 mV over 350), below the 15 µV that the staircase may miss: a staircase of N even steps passes on
   average within M/(4N) of responses spread evenly over the M wave, so 58 steps are enough for 3.47 mV,
   whatever the number of units. The scan does not separate the units either: in subject 1 without the
   fluctuation, only 199 of the 499 intervals between stimuli change the response.
2. **The incremental method starts with large steps.** The axons of the largest units have the lowest
   thresholds in ReMoto, and more than one can answer the same step: the first ten are of 42 to 69 µV on
   average with 350 units. It is also the estimate that the noise moves most, with an SD over its draws of
   3.3 to 9.2 at 350 units, against at most 0.7 for the staircases. In subject 1 the fluctuation lowers it
   (50, against 62 without it) and raises the staircases (30 and 26, against 21 and 18).
3. **Without adoption the estimates of the staircase and the index follow the M wave, not the number.** The
   loss takes the largest units first: with 0.75, 0.50 and 0.25 of the units there is 0.68, 0.34 and 0.09 of
   the M wave, 0.69 to 0.73, 0.30 to 0.33 and 0.07 to 0.08 of the staircases and 0.68, 0.35 and 0.11 of the
   index.
4. **With the M wave kept, the loss of a quarter of the units goes unseen by the staircases** (0.98 and 1.01)
   and nearly so by the index (0.95). Half and three quarters lost are seen, and as less than they are: 0.75
   to 0.81 and 0.58 to 0.60. The incremental method falls at once, to 0.60, and then does not tell a quarter
   from half (0.65).
5. **With all the fibers adopted the staircases and the index rise above those of the subject without loss**
   with a quarter and half of the units lost (1.23 to 1.42), and with three quarters lost they are near it
   (0.93 to 1.06). The adoption conserves the force of the pool, and the units that stay give more EMG per
   newton than the pool: the M wave is 1.50, 1.79 and 1.86 times that without loss.
6. **The MUNIX with its published criteria has no value without loss.** In the maximal contraction of the
   scenarios (16.8 to 17.7 N·m) the area of an epoch of 300 ms reaches 10.4 to 11.8 mV·ms, and the criterion
   asks for 20. A stronger command gets there: in subject 1, 14.7, 19.2 and 34.3 mV·ms at 333, 500 and 1000
   spikes/s, the last with the 350 units firing and 51.8 N·m, a command that takes the units to rates that
   people do not reach (section 23). With the M wave kept and half or three quarters of the units lost, 6 and
   12 to 13 of the 18 epochs meet the criteria, and the index is 10.5 and 8.8, with nothing without loss to
   compare it with. Read at 5 mV·ms it exists in every case, and is compared only with itself.

**What this does not show.**

- The loss is from the largest unit, the rule of the model; a loss at random would take less of the M wave.
- One muscle, whose EMG at the skin is small, three subjects, a noise of 5 µV and one rule of reinnervation.
- None of the numbers is set against those published for the tibialis anterior of people.
- The contractions do not recruit the largest units (235 to 239 of the 350 fire at 250 spikes/s). Without
  adoption their EMG is the same with 350 and 263 units, so that loss reaches the index by the M wave alone.

## 32. Crosstalk: the EMG of the other muscles at the electrode over a muscle

**What is asked (issue #111).** The surface EMG over a muscle picks up part of the potentials of the
muscles around it: crosstalk, by volume conduction. In ReMoto the EMG of each muscle was its own, with
none of the others in it, so comparing the EMG of the soleus of the model with that of people
overstated how apart the muscles are. Here an option that adds to the EMG at the electrode over a
muscle a constant fraction of the EMG of each other muscle, and the values measured in people.

**Two ways of giving it.** A study gives the crosstalk from a source muscle j at the electrode over a
muscle i either as a fraction of the signal of j at its own electrode, which is the fraction of the
setting, c, or as a fraction of the EMG of i at its electrode, r, which is how most studies give it.
The two differ by the ratio of the amplitudes of the two muscles in the task:
c = r × A<sub>i</sub> / A<sub>j</sub>, with A the amplitude of the EMG of each muscle at its own
electrode. A value of r summed over several sources cannot be split by source without the share of
each.

**What was measured in people.**

- **Tibialis anterior to soleus, as a fraction of the source (c).** Under a selective maximal
  electrical stimulation of the tibialis anterior in 12 people, the M wave detected over the soleus was
  3.0 to 8.0% of that detected over the tibialis anterior peak to peak, 3.4 to 9.1% in average rectified
  value and 2.0 to 9.8% in RMS; over the peroneus brevis, 4.0 to 20.0, 3.5 to 10.0 and 3.0 to 10.0%.
  The authors conclude that a signal over a leg muscle of up to 16.6% of that over a neighbour, peak to
  peak, may be crosstalk (De Luca and Merletti, 1988, Electroencephalogr Clin Neurophysiol 69:568,
  doi:10.1016/0013-4694(88)90169-1, abstract read; it does not give the electrodes).
- **Triceps surae to tibialis anterior, as a fraction of the target (r).** With the triceps surae
  excited through the tibial nerve at the level of its maximal voluntary effort, the crosstalk in the
  EMG of the tibialis anterior averaged 12.2 and 10.2% MVE (of the maximal voluntary effort, as the
  abstract gives it) with single differential electrodes at a large and a small spacing, and about 5% with double
  differential and branched electrodes (Koh and Grabiner, 1993, J Biomech 26 Suppl 1:151,
  doi:10.1016/0021-9290(93)90086-t, abstract read). In isometric contractions of 10 people, the ratio of
  the crosstalk to the signal of the tibialis anterior approached a mean of 50% with a single
  differential spacing of 40 mm, the triceps surae at 80% MVC and the tibialis anterior at 10% MVC, and
  was smallest at 10 mm; in the walking of 8 people it reached 23% with a single differential disk at
  22 mm, 17% with a single differential bar at 10 mm and 8% with a double differential bar at 10 mm
  (De Luca, Kuznetsov, Gilmore and Roy, 2012, J Biomech 45:555, doi:10.1016/j.jbiomech.2011.11.010,
  read in full).
- **Within the triceps surae, as a fraction of the target (r).** In isometric plantar flexion at 30%
  MVC in 9 men, with grids over the medial and the lateral gastrocnemius (8 mm between electrodes) and
  the soleus (10 mm), the crosstalk rebuilt from the decomposed motor units of the measured neighbours,
  its RMS summed and divided by the RMS of the EMG of the muscle, was about 27% in the lateral
  gastrocnemius, 15% in the medial and 29% in the soleus, and 41% and 44% in the lateral gastrocnemius
  and the soleus in monopolar recordings; the authors write that nearly 40% of the signal over the
  lateral gastrocnemius is crosstalk of the medial. About 46, 54 and 25% of the motor units of the
  lateral gastrocnemius, the medial and the soleus gave significant crosstalk. Spatial filtering
  reduced it; it had a small effect on the power spectrum and overestimated the correlation between
  the EMG of two muscles (Germer, Farina, Elias, Nuccio, Hug and Del Vecchio, 2021, J Appl Physiol
  131:808, doi:10.1152/japplphysiol.01041.2020, accepted manuscript read in full). In 5 people
  standing, the action potentials of 35 units of the soleus on the surface over the gastrocnemius were
  6% of the amplitude of those of 31 units of the gastrocnemius, and did not get smaller with the
  electrodes closer than 4 cm (Vieira, Botter, Muceli and Farina, 2017, Sci Rep 7:13300,
  doi:10.1038/s41598-017-13369-1, abstract read).
- **Shares of the surface signal.** In 11 people doing manual muscle tests, the integrated surface EMG,
  normalised, regressed on the EMG of wires in the muscles: over the soleus 0.36 of the soleus, 0.31 of
  the gastrocnemius, 0.22 of the tibialis posterior and 0.11 of a term the abstract does not define;
  over the gastrocnemius 0.60 of it ("60" in the abstract), 0.19 of the soleus, 0.13 of the tibialis
  posterior and 0.08 of that term (Perry, Easterday and Antonelli, 1981, Phys Ther 61:7,
  doi:10.1093/ptj/61.1.7, abstract read).
- **Antagonists.** In maximal isometric plantar flexion and dorsiflexion of 8 people, the EMG of the
  tibialis anterior and of the three heads of the triceps surae as antagonists was 7 to 23% of its
  maximum, while ultrasound showed their fascicles did not shorten, and it was larger with 4 cm than
  with 2 cm between the electrodes: the authors take it as crosstalk (Raiteri, Cresswell and Lichtwark,
  2015, J Appl Physiol 118:1193, doi:10.1152/japplphysiol.00825.2014, abstract read).

Only De Luca and Merletti (1988) give the fraction of the setting itself: 0.02 to 0.10 from the
tibialis anterior to the soleus, under a maximal stimulation. The others depend on how strongly each
muscle contracts, on the electrodes (single or double differential, the spacing) and on where they
sit. No default value is taken from them: the matrix stays at 0, and a scenario that uses it writes
the fractions of the recording it is compared with, converted with the amplitudes of its own run.

**The rule** (`emgCrosstalk`, "source>electrode" of two muscles with motor units → a fraction from 0
to 1; engine `xtk1`). For each muscle with a fraction above 0 onto it, the run writes
`emg-eletrodo-bruto-<muscle>`, the sum of the MUAPs of that muscle (with the attenuation, as
`emg-bruto-<muscle>`) plus, for each other muscle, the fraction times the sum of the MUAPs of that
muscle, sample by sample; and `emg-eletrodo-<muscle>`, that sum with the noise and the filter of
`emg-<muscle>`: uniform noise of mean |EMG| × `noiseEMG`, from the generator of the noise of the
muscle under the electrode, and the band-pass of 50 to 1000 Hz. A muscle whose EMG is not written,
because it has no active unit, adds nothing. The EMG of each muscle, its force and every other output
do not change.

The rule leaves out the change of the waveform of the potentials of another muscle on their way to
the electrode, which depends on the distance and on the unit: the fraction is the same at every
frequency and for every unit, so what reaches the electrode is a scaled copy of the EMG of the source,
which may overstate the correlation between two electrodes compared with people (not tested). It
leaves out the muscles that ReMoto does not have (the peronei, the tibialis posterior, the flexors of
the toes), a fraction that changes with the angle of the ankle or with the contraction, and the
electrodes themselves: one fraction per pair stands for one way of recording.

**The tests** (`EmgCrosstalkTest`; `projectfr-h-reflex-m-wave` with the two gastrocnemii turned on
besides the soleus and a pulse of 60 mA on the posterior tibial nerve, 30 ms, seed 1, step 0.05 ms):

- fractions of 0 give the outputs of the scenario without the key, bit for bit, and no electrode
  output;
- with 0.1 from the medial gastrocnemius and 0.2 from the lateral to the soleus, and 0.05 from the
  soleus to the lateral gastrocnemius, the raw EMG at the electrode over the soleus is, at every
  sample, `emg-bruto-SOL` + 0.1 × `emg-bruto-MG` + 0.2 × `emg-bruto-LG`, and that over the lateral
  gastrocnemius `emg-bruto-LG` + 0.05 × `emg-bruto-SOL`, to the last bit; the filtered one is that sum
  with the noise and the filter of the muscle, to 1e-12 mV; every other output is that of the run
  without the key, and the catalog lists the four new ones. The largest raw EMG of the M wave is 5.134
  mV in the soleus, 4.406 in the medial gastrocnemius and 2.088 in the lateral, and the crosstalk adds
  up to 0.838 mV at the electrode over the soleus;
- a fraction of −0.1, 1.5 or NaN is refused; "SOL>SOL" and a muscle that is not in the scenario are
  refused by the validator (`ScenarioValidatorTest`); the editor writes the fractions above 0, reads
  them back and refuses 1.5 (`LegacyEditorTest`).

No default of the model was changed: without the key there is no electrode output, and the public
scenarios keep their references.

## 33. The decomposition of high-density EMG

**What is asked (issue #116).** Several open datasets give only the raw EMG of grids of electrodes
(Grison et al. 2025, Bradford et al. 2023, Dimitrov et al. 2023), and those that give the discharges
of motor units used different programs (DEMUSE, MUedit). The issue asks for one flow of decomposition,
the same for the data of people and for the EMG that the model may one day simulate, the choice of the
tool with its license, and the agreement of the flow with the edited discharges of a public dataset.

**The tool.** `pyremoto.decomposition` (pyremoto 0.12.0), written for this issue with NumPy and SciPy,
under the MIT license of ReMoto: the convolutive blind source separation of Negro, Muceli, Castronovo,
Holobar and Farina (2016, J Neural Eng 13:026027, doi:10.1088/1741-2560/13/2/026027), the method of
MUedit (Avrillon, Hug, Baker, Gibbs and Farina, 2024, J Electromyogr Kinesiol 77:102886,
doi:10.1016/j.jelekin.2024.102886, as the README of MUedit cites it), written from the description of
the method and not from the code of MUedit, which is MATLAB and whose repository declares the GPL-3.0
license. A version of MUedit in Python and JavaScript, MUedit2, was not examined. The choice is the
authors' (20/12/2026). The steps, given in the docstring of the module: a band-pass of 20 to 500 Hz;
the channels extended with delayed copies of themselves to 1000 rows (16 copies of 64 electrodes);
whitening with the eigenvalues below the mean of the smaller half left out; one source per iteration,
from the instant of largest activity not yet used, by the fixed-point iteration of FastICA with
`log cosh` and deflation; the discharges as the higher of two classes (k-means) of the peaks of
`s |s|`, at least 20 ms apart; the separation vector refined as the mean of the whitened channels at the
discharges as long as that lowers the CoV of the intervals; a unit kept from a silhouette (SIL) of
0.88; and, of two units that share 0.3 of the discharges of the one with fewer, the one with the lower
CoV. The number of extended channels, the iterations, the contrast, the SIL and the share of the
duplicates are those that MUedit stored with each file of Avrillon et al. (`parameters`); the band,
the 20 ms, the stops of the iterations and the lag of the comparisons are this module's. Peel-off and
the manual editing of MUedit are not there, and each grid is decomposed on its own.

**The agreement.** Two trains are compared by their rate of agreement (RoA), as Negro et al. use it:
the discharges of one that have a discharge of the other within one sample, over all the discharges
of the two counted once, at the lag of up to 15 ms either way (the span of a MUAP) that gives the most.
The units found and those of a reference are paired one to one, the pairing that maximises the sum of
the RoA (the Hungarian assignment), and a pair is a match from a RoA of 0.3, the share of the
duplicates of the files.

**On known sources.** In one mixture (one seed) of 6 trains of 8 to 14 Hz with a CV of 10% of their
intervals, each through a MUAP of 30 samples of its own on each of 16 channels, 20 s at 2048 Hz, with
white noise 20 dB below, decomposed with 160 extended channels and 40 iterations, the 6 units come back
once each, with a RoA of 1.0, a SIL of 0.99 or more and the CV of the intervals of their trains
(`python/tests/test_decomposition.py`). This checks the method, not its accuracy in people.

**Against Avrillon et al. (2024).** The tibialis anterior of subject S1 at 10 to 80% MVC, under four
grids of 64 electrodes at 2048 Hz (`datasets/avrillon2024.md`). Each grid of each file was decomposed
again in the window where the target is at least 0.8 of its largest value (15.6 to 23.2 s), with the
settings of the file, and compared with the two references of the file, both cut to the window: the
discharges of MUedit after editing (`edition.Distimeclean`), the units that the authors kept, and those
of its automatic decomposition before editing (`signal.Dischargetimes`). `python/examples/hdemg_decomposition.py`
gives these numbers:

| % MVC | edited units | matched | RoA ≥ 0.9 | automatic units | matched | units kept | minutes |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 10 | 71 | 64 | 62 | 81 | 64 | 94 | 4.1 |
| 20 | 80 | 75 | 73 | 87 | 75 | 106 | 4.4 |
| 30 | 88 | 81 | 74 | 120 | 105 | 117 | 5.2 |
| 40 | 84 | 83 | 77 | 87 | 82 | 115 | 5.6 |
| 50 | 78 | 70 | 62 | 85 | 73 | 103 | 7.6 |
| 60 | 100 | 93 | 85 | 111 | 95 | 106 | 7.4 |
| 70 | 72 | 67 | 59 | 95 | 69 | 97 | 4.4 |
| 80 | 60 | 52 | 40 | 93 | 53 | 76 | 5.8 |
| all | 633 | 585 | 532 | 759 | 616 | 814 | 44.5 |

The units of the four grids are counted apart, so a unit found by two grids counts twice (the
reader of the dataset finds 22 such pairs among the edited units of the whole files, 1 at 40% and 21
at 60% MVC). The minutes are
those of one run on an AMD Ryzen 5 7500X3D with other jobs running, 54 to 153 s per grid. That run
was made before the last change of the code, which only chooses among the lags that give the same
count; run again with the code as it is, the four grids at 10% MVC give the same numbers, unit by unit,
and the lags of their matches go from −8 to 15 samples (−4 to 7 ms).

- **The edited units:** 585 of 633 (92%) are found again, 532 (84%) with a RoA of 0.9 or more, and the
  median RoA of the matches is 0.991. 48 are not found, 1 to 8 per file.
- **The automatic units:** 616 of 759 (81%) are found again, with a median RoA of 0.906. For scale,
  the automatic decomposition of MUedit against its own edited units matches 629 of 633, with a
  median RoA of 0.905: editing changed about a tenth of the discharges of a unit.
- So the decomposition of pyremoto misses more of the edited units than MUedit itself did (48 against
  4), but the units it finds are closer to their edited trains than the automatic ones of MUedit
  were. Why was not tested; a hypothesis is that editing in MUedit computes each separation vector
  again from the discharges kept, which is what the refinement by the CoV does here.
- **The units without an edited pair:** of the 814 units kept, 229 have no edited unit with a RoA of
  0.3 or more. Whether they are units that the authors removed, units found by two grids or false
  units was not tested.

**Limits.** One subject, one muscle and one laboratory. The reference is itself a decomposition by
MUedit, edited by people: agreeing with it is not being right, and the accuracy against true
discharges needs the EMG of a grid simulated by the model (issue #165). The window is this flow's
choice, since the files do not keep that of MUedit.

No default of the model changes: this is a tool of pyremoto, and no scenario uses it.

## 34. High-density EMG from MyoGen

**What is asked (issue #133).** A bridge from the discharges of ReMoto to MyoGen, which simulates the
surface EMG of a grid of electrodes: the license and the interface of MyoGen checked and recorded, an
example that makes the high-density EMG of a run of ReMoto, and that EMG decomposed by
`pyremoto.decomposition` (section 33) and measured against the discharges that made it.

**MyoGen and its license.** MyoGen (Sîmpetru, Molinari and others, https://github.com/NsquaredLab/MyoGen;
version 0.13.0 on PyPI, of 28/10/2026) simulates the surface EMG of a muscle as a cylinder of bone,
muscle, fat and skin (the volume conductor of Farina, Mesin, Martina and Merletti, 2004, IEEE Trans
Biomed Eng 51:415, doi:10.1109/TBME.2003.820998, as its documentation cites it), its fibres given to
motor units by territories whose areas grow with the recruitment threshold given to each unit. It
declares the license AGPL-3.0-or-later; ReMoto and pyremoto are MIT. So, as with MUedit in section 33,
nothing of MyoGen is in the repository: pyremoto neither imports it nor lists it among its dependencies
(a test checks both), and only the example `python/examples/myogen_hdemg.py` imports it, from an
environment where it was installed apart. Whoever distributes the two together distributes a work under
the AGPL.

**Installing it.** Its wheels on PyPI are for Linux and macOS; the source builds extensions in Cython and
the NMODL mechanisms of NEURON, and on Windows its README asks for the C++ build tools of Microsoft and
the NEURON 8.2.7 installer. The surface EMG needs neither: here it ran on Windows from the source on the
path of a Python 3.13 of its own, with its dependencies from their wheels. Its package imports NEURON
when it loads (`myogen.utils.continuous_saver` imports `neuron.h`), so where NEURON is not installed the
example puts a stand-in module on the path that fails if anything calls it.

**The interface.** MyoGen takes discharges from outside. `SurfaceEMG.simulate_surface_emg` reads a
`neo.Block` with one `Segment` per pool and one `SpikeTrain` per motor unit, in the order of the
thresholds given to `Muscle`; it bins each train at its `sampling_period` and convolves it with the
motor unit action potential (MUAP) of the unit at each electrode, centred on the discharge. Two traps
were found: Neo has no `sampling_period` argument (it is kept as an annotation, and the period stays
1 s, which leaves two bins in 2 s), so the period has to come from `sampling_rate`; and the MUAPs of
the default route of `simulate_muaps` take seconds per fibre, while its `ExecutionPolicy` route, which
prepares the volume conductor once, takes 0.064 s per fibre (one unit of 205 fibres, 13.2 s, on an
AMD Ryzen 5 7500X3D).

**The bridge.** A run of A11 (the tibialis anterior in a trapezoid to 30% MVC: 1 s of rest, 6 s up,
6 s of plateau and 6 s down) gives the discharges of each motoneuron at its terminal (`disparos-TA`)
and the peak of the twitch of each unit (`pico_abalo` of `tabela-unidades-motoras-TA`), its threshold
in MyoGen over the largest: the territory of a unit, and the number of its fibres, grow with its force,
the largest unit over a quarter of the area of the muscle (MyoGen's default). The muscle is a cylinder
of the physiological cross-sectional area and the fibre length of the tibialis anterior, 10.9 cm² and
6.83 cm (Ward, Eng, Smallwood and Lieber, 2009, Clin Orthop Relat Res 467:1074, table 3): a radius of
18.6 mm and a length of 68.3 mm. The fat (0.3 mm), the skin (1.29 mm), the conductivities and the
conduction velocity (4.2 m/s) are the defaults of MyoGen, set for the first dorsal interosseous. The grid
is one of the four of Avrillon et al. (2024) over the tibialis anterior: 13 by 5 electrodes 4 mm apart
(`GR04MM1305`, read from the files), rows along the fibres, over the middle of the fibres, monopolar,
at 2048 Hz, one corner left out (64 electrodes); the radius of an electrode, 0.5 mm, is the example's.
White Gaussian noise 20 dB below each channel on the plateau is added. The fibres are drawn at 35 per
mm² (38,150 in the muscle) and the EMG multiplied by 10, so that each fibre drawn stands for the 10 of
MyoGen's density of 350 per mm² (all of them would take about ten times as long; see the fibres below).
Only the units that discharge in the window get their MUAPs, the others add nothing to the EMG.

**The decomposition.** `decompose` with its defaults (those of MUedit), in the window where the force
of the muscle, averaged over 100 ms, is at least 0.8 of its largest value (6.72 to 13.64 s in seed 1),
as `hdemg_decomposition.py` does with the people. The true trains are those of the units that discharge
twice or more in the window, in the sample where MyoGen bins each discharge; a unit found and a true one
are paired one to one by `agreement`, a match from a RoA of 0.3. A threshold is that of section 15, read
from the force of the muscle: the force low-passed at 10 Hz at the first discharge on the rise, over its
mean on the plateau.

**The three seeds** (seeds 1 to 3 of A11 and of the example, 35 fibres per mm², engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw1`).
MyoGen places the territories the same way for the same thresholds, so the three share the territories;
they differ in the discharges, the draw of the fibres and the noise. Every unit that discharges on the
plateau is an S unit:

| seed | units that discharge | units kept | matched (RoA ≥ 0.3) | RoA ≥ 0.9 | median RoA of the matches | false units | threshold / level: units found, all units |
|---:|---:|---:|---:|---:|---:|---:|---|
| 1 | 142 | 14 | 11 | 11 | 1.000 | 3 | 0.28, 0.26 |
| 2 | 138 | 13 | 13 | 10 | 1.000 | 0 | 0.43, 0.24 |
| 3 | 146 | 15 | 11 | 10 | 0.979 | 4 | 0.33, 0.26 |

The windows go from 6.54 to 6.72 s to 13.64 to 13.91 s. A run took 108 to 152 s for the muscle, 589 to
610 s for the MUAPs, 10 s for the EMG and 8 to 11 s for the decomposition, on an AMD Ryzen 5 7500X3D.

- **What is found is right.** 11 to 13 of the 13 to 15 units kept are true units, 10 or 11 of them with
  a RoA of 0.9 or more, and the median RoA of the matches is 0.98 to 1.00; 0 to 4 per seed are false. The
  lags of the matches go from −1 to 24 samples, within the 31 that `agreement` tries (section 33).
- **Little is found, and depth decides what.** 11 to 13 of the 138 to 146 units that discharge (8 to 9%).
  With the distance of the centre of a territory from the point of the surface of the muscle under the
  middle of the grid: in every seed 9 of the 18 or 19 units within 10 mm are found, 2 to 4 of the 21 to 23
  from 10 to 15 mm, and none of the 99 to 104 beyond.
- **Against the people.** On the subject of Avrillon et al. at 30% MVC the same decomposition keeps 117
  units on four grids (section 33), and the edited units are 16 to 31 per grid; one grid over the model
  gives 13 to 15.
- **The fibres.** With twice the fibres (70 per mm², seed 1) 16 units are kept and 13 are true units,
  all with a RoA of 0.9 or more: 10 of the 11 found with 35 per mm² and 3 more, all within 11.9 mm of
  the middle of the grid, with the same median threshold, 0.28 of the level, and 3 false units. So the
  tenth of the fibres changes the count by a unit or two, not which units are found. The MUAPs took
  1135 s.
- **Which units.** The units found have a median threshold of 0.28 to 0.43 of the level, against 0.24 to
  0.26 for all the units that discharge: higher in each seed, but far from the people's 0.51 (0.47 to
  0.73; section 15). In this EMG, the units that a decomposition finds do not bring the thresholds of the
  model to those of the people (the row "Recruitment threshold in a trapezoidal contraction" of the
  matrix: open, which units a decomposition finds), because what decides is the depth, and where MyoGen
  places a territory hardly goes with the size of its unit (a Spearman correlation of −0.14 between the
  twitch and the distance of the units that discharge, seed 1).

**Limits.** The volume conductor is MyoGen's, not ReMoto's: the MUAPs of the units are not those of
the EMG of the model (section 21), and the fat, the skin and the conduction velocity are those of a hand
muscle. A cylinder with its fibres parallel to its axis, not a pennate muscle. The territories are placed
by MyoGen, whatever the position ReMoto gives each unit. One grid, white noise, no other muscle under the
grid. The fibres are a sample of a tenth. The amplitude of the EMG was not compared with the people's:
the files of Avrillon et al. do not say in what unit their EMG is.

No default of the model changes, and no scenario uses MyoGen.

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

## 36. The EMG of a grid of electrodes, and the accuracy of the decomposition

**What is asked (issue #165).** Section 33 measured the decomposition of pyremoto against the
discharges that MUedit found and people edited: agreeing with them is not being right. In a run the
discharges of every unit are known, so the issue asks for the EMG of a grid of electrodes made from
them, with a published model of the volume conductor, and for the accuracy of the decomposition
against those true discharges at several forces.

**The tool.** `pyremoto.hdemg` (pyremoto 0.13.0), `grid_emg`: it reads a finished run, the
discharges of each unit at its end plate (`disparos-<muscle>`) and its place in the section of the
muscle (`tabela-unidades-motoras-<muscle>`), and returns the monopolar EMG of each electrode, the true
discharges in samples and the MUAP of each unit on each electrode. Nothing of the engine changes; the
surface EMG of the engine (section 21) is not used. The choices, all in the docstring of the module:
- **The volume conductor** is the planar one of Farina and Merletti (2001, IEEE Trans Biomed Eng
  48:637-646, doi:10.1109/10.923782): the muscle a half-space, anisotropic, under the subcutaneous
  tissue and the skin, with the air above. The potential of a point source is solved in the domain of
  the spatial frequencies, with the potential and the normal current continuous at each interface and
  no current into the air; the transfer function was derived for this module and is checked in the
  tests against two closed forms, to 1%: twice the potential of the infinite anisotropic muscle when
  there are no layers (the image in the surface), and the homogeneous half-space when all the
  conductivities are equal. A circular electrode averages it over its area. The inverse transform is
  taken on a grid of 0.5 mm, once per depth.
- **The values** are those of the simulations of Farina, Negro, Gazzoni and Enoka (2008, J
  Neurophysiol 100:1223-1233, doi:10.1152/jn.90219.2008, after Farina et al. 2004): the conductivity
  of the muscle 0.1 S/m across the fibres and 0.5 along them, of the subcutaneous tissue 0.05 and of
  the skin 0.1, the skin 1 mm thick; 20 fibres per mm² in the circular territory of a unit (after
  Armstrong et al. 1988) and 200 per mm² in the muscle; the end plates and the ends at the tendons
  spread over 5 mm each; a conduction velocity of 4.0 ± 0.35 m/s, from 3.2 to 5.0 m/s, the slowest
  the smallest unit. Their model is cylindrical; the planar one here has no bone and no curvature.
- **The source** is the intracellular action potential of Rosenfalck (1969), `96 s³ e^(−s)` mV with
  `s` in mm behind the front, starting at the end plate and running to both tendons; the membrane
  current is `σi π a²` times its second derivative along the fibre, with `σi` 1 S/m and `a` 50 µm as
  Halatsis et al. (2026, arXiv:2609.17216, section 3.5) give them. The current is generated at the end
  plate and extinguished at the tendons, and sums to zero along the fibre.
- **The run gives** the depth and the side of each unit, as the engine draws them (section 21), and
  the depth of the muscle below the skin (`skinLayer`, 1.5 mm), so the subcutaneous layer is 0.5 mm
  under the skin of 1 mm. The fibres of the muscle are those of a circular section as wide as its
  thickness (`thicknessTA` 18.8 mm in A19, 55,518 fibres), shared among the units in proportion to
  their twitch, as Fuglevand et al. (1993) make the number of fibres follow the force: 2 to 294 fibres
  per unit in A19. The section of the tibialis anterior is larger (10.9 cm²; Ward et al., 2009) and its
  fibres more (292,500 in 445 units; Feinstein et al., 1955): the fibres here are those of the part of
  the muscle the engine places its units in. The fibres are 68.3 mm long, those of the tibialis anterior
  of Ward et al. (2009, Clin Orthop Relat Res 467:1074, Table 3), with the end plates in the middle.
  Each unit is simulated by at most 30 fibres drawn in its territory, each weighing the share of the
  unit it stands for.
- **The grid** has 13 rows along the fibres and 5 across, 4 mm apart, 64 electrodes of 1 mm with the
  corner of the first row empty, as those of Avrillon et al. (2024), centred over the middle of the
  muscle and 10 mm from the end plates along the fibres. The EMG is made at 10240 Hz and decimated to
  2048 Hz; the noise is white and Gaussian, independent between electrodes, 20 dB below the mean power
  of the EMG.

**The accuracy.** A19 (`recruitment-ta-maximal-calibrated`) with its tract at the constant rate of
each level of section 15.2 (10% 153.0, 30% 231.6 and 50% 278.6 spikes/s), seed 1, 12 s; the EMG from 2
to 12 s, decomposed with the settings of section 33, with white noise 20 and 30 dB below the EMG.
`python/examples/grid_emg_decomposition.py` gives these numbers:

| % MVC | noise below the EMG | units that fire | units kept | true units (RoA ≥ 0.3) | RoA ≥ 0.9 | median RoA (sensitivity) | median precision | kept with no unit of the run |
|---:|---|---:|---:|---:|---:|---:|---:|---:|
| 10 | 20 dB (81 µV) | 157 | 12 | 7 | 6 | 0.974 | 1.000 | 5 |
| 10 | 30 dB (26 µV) | 157 | 14 | 13 | 11 | 0.994 | 1.000 | 1 |
| 30 | 20 dB (186 µV) | 272 | 14 | 8 | 6 | 1.000 | 1.000 | 6 |
| 30 | 30 dB (59 µV) | 272 | 18 | 16 | 11 | 0.985 | 1.000 | 2 |
| 50 | 20 dB (263 µV) | 332 | 18 | 9 | 7 | 0.995 | 1.000 | 9 |
| 50 | 30 dB (83 µV) | 332 | 16 | 15 | 10 | 0.978 | 1.000 | 1 |

The units that fire: at least two discharges in the window. The noise: its RMS on each electrode.

- **The units found have the largest MUAPs, near the surface.** The centres of their territories are
  1.75 to 5.5 mm below the skin (the muscle starts at 1.5 mm), they have 42 to 275 fibres and MUAPs of
  1.4 to 12 mV peak to peak; with the noise 30 dB below, 12 or 13 of the 20 units with the largest
  MUAPs are found, and none after the 31st.
- **Their trains are right.** The median RoA of the true units is 0.97 to 1.00 and their median
  precision 1.00: 51 of the 68 have a RoA of 0.9 or more. The lowest sensitivity is 0.34 (one unit at
  50%, 30 dB) and the lowest precision 0.64.
- **The noise sets how many are found, and how many are false.** 20 dB below, 7 to 9 true units and 5 to
  9 kept with no unit of the run; 30 dB below, 13 to 16 and 1 or 2. Of those 24, 20 fire at 1.5 to 8.5 Hz
  with a CoV of their intervals of 0.65 to 1.32 and a SIL of 0.88 to 0.93, just above the 0.88 that keeps
  a unit; one fires at 12.1 Hz with a CoV of 0.18; three, at 10 and 30% MVC, fire at 36.3 to 36.6 Hz with
  a CoV of 0.21 to 0.22 and a SIL of 1.00. None agrees with a unit of the run (RoA 0.04 to 0.18 with the
  closest), so none is a unit found twice. Neither the EMG nor the summed trains of the run at 10% have
  a line near 36 Hz; what those three are was not tested.
- **Against people (section 33).** In the four grids of Avrillon et al. (2024) over the TA of S1, the same
  decomposition keeps 94, 117 and 103 units at 10, 30 and 50% MVC, and the authors edited 71, 88 and 78,
  about 18 to 22 per grid (16 to 31 per grid at 30%, section 34). One grid over the model keeps 12 to 18,
  7 to 16 of them true. Why fewer was not tested; the noise of the people's grids is not known, and the
  muscle of the model is the part the engine places its units in, 350 units in a circle 18.8 mm across.
- **Against MyoGen (section 34).** With the conductor of MyoGen, A11 at 30% MVC and the noise 20 dB below,
  one grid keeps 13 to 15 units and 11 to 13 are true (seeds 1 to 3). Here A19 at 30% gives 14 and 8 with
  the same noise. The runs and the scenarios differ, so this does not measure the conductors: one run
  through both was not made.
- **The amplitude was not compared with people.** The EMG at 10% MVC has an RMS of 0.81 mV per
  electrode. The noise is set against the EMG, so its scale (the radius of the fibres enters squared)
  does not change the decomposition; the share of each unit in it does.

**Limits.** One seed and one muscle, 10 s per level. The conductor is planar, with no bone and no
curvature, and the fibres run parallel to the skin and to the grid. The noise is white and independent
between electrodes. The EMG of 10 s of the TA at 10% MVC took 72 s, and each decomposition 2 to 4
minutes, on an Intel i5-10210U with other runs going.

No default of the model changes: this is a tool of pyremoto, and no scenario uses it.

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
public clones of theme A (section 37.4), nine of theme B (section 37.5), ten of theme E (section
37.6) and four of theme D (section 37.7) use the profile, and so does A41 (section 23.10), with forces of its own.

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

### 37.4 The public clones with the profile: A30 to A40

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

### 37.5 The public clones of theme B: B18 to B26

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

### 37.6 The public clones of theme E: E11 to E20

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
  below the median of the people and just below their range, and K stays below it. This is one run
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

### 37.7 The public clones of theme D: D5 to D8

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

## 38. The descending command on the calibrated pools: the coherence of people

Issue #167, the fourth layer of the calibration from the bottom up (issue #152). Sections 11 and 26
measured the coherence between the units of people and found the published scenarios at chance; here
the pools are those the first three layers left (A22 in the triceps surae, A11 with the keys of A19
in the TA), and the question is which structures of the command that the engine already has give
that coherence, at what cost in the other measures, and what none of them gives.

### 38.1 The runs and the measures

- **The triceps surae:** the keys of A22 (`recruitment-triceps-trapezoid-calibrated`: the tract
  weighted by size, the twitches of Arnold et al. (2010) and gKQ × 6), with the trapezoid replaced by
  a constant rate from the start, 16 s, measured from 6 to 16 s as in section 11. The rate of each
  level is that of the calibration of issue #161: 99.338, 144.0 and 177.25 spikes/s for 10, 30 and
  50% of 198.35 N·m. The measures are those of section 11 against the raw files of Hug et al. (2021,
  JAP): the torque SD in % of 198.35 N·m, the coherence from 1 to 5 Hz between the cumulative spike
  trains of two groups of units of one muscle and between two muscles at the group sizes of the
  people (1 to 8 units), the discharge rate and the ISI CV. The people are the 151 contractions of
  section 11, averaged per person and then summarised over the people (median [first–third quartile;
  lowest–highest]).
- **The tibialis anterior:** A11 (`recruitment-ta-trapezoid`) with the keys of A19 (the tract
  weighted by size, 1.75, and the twitches × 674/1269.54), the rate constant from the start, 32 s,
  measured from 2 to 32 s as in section 26.3, the rate of each level from the calibration of issue
  #160 with those keys (26.49 N·m is 100%). The measures are those of section 26.3 against the seven
  people of Zicher et al. (2025): the force CV, the coherence between the cumulative spike trains of
  two groups of units at the people's median size, from 1 to 5 and from 15 to 30 Hz, and the
  coherence of β with the cumulative spike train of as many units as the people have, against the
  coherence of their EEG (one-sided, as there).
- **The command:** the rate of the tract is a series of points every 2 ms (`tractSeries`, with
  `MEAN` 0), rate(t) = r · (1 + d · s_m(t) + b · β(t)), where s_m = √c · s_common + √(1 − c) · s_own,m
  is Gaussian noise of unit SD, low-pass at 5 Hz or band-pass from 1 to 5 Hz, common to the muscles
  in the fraction c of its variance, and β Gaussian noise from 15 to 30 Hz (4th-order Butterworth
  filters applied forward and backward, numpy `default_rng` seeds 1000 · seed + 1 to 5). One tract
  per muscle is the split of section 11 (CM_ext to the soleus, RBE_ext to the MG, RBI_ext to the LG,
  the synapses of CM_ext, no interneurons). The "coarse" tract has 100 axons with GMAX × 4 instead of
  400, the same mean conductance from fewer, larger inputs.
- Seed 1 for the structures, seeds 1 to 3 for the command chosen, all at 0.05 ms, and seed 1 of the
  command chosen at 0.025 ms. Engine `…-xtk1-tsw1-mfo1` (commit 187ff33e); the levels of the two
  clones were run again with `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1` (section 38.7).
- In the TA, "units" is the count of units of ReMoto that fire; the decomposition of the people found
  19.5 to 26.5 per contraction (medians per level), a part of theirs, so the two are not compared.

### 38.2 The pools of the third layer with a constant command

| level | torque SD (% MVC) | rate SOL / GM / GL (spikes/s) | ISI CV | coherence 1–5 Hz SOL / GM / GL | between |
|---|---|---|---|---|---|
| 10% | 0.129 | 10.2 / 10.0 / 10.1 | 0.044–0.046 | 0.12 / 0.16 / 0.11 | 0.10–0.12 |
| 30% | 0.220 | 12.9 / 13.0 / 12.9 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| 50% | 0.389 | 14.3 / 13.9 / 13.7 | 0.021–0.025 | 0.11 / 0.11 / 0.10 | 0.11 |
| people, medians | 0.15, 0.37, 0.62 | 7.0–13.0 | 0.10–0.18 | 0.29 to 0.65 | 0.14–0.21 |

| level | force CV (%) | units | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| 15% | 1.14 | 154 | 18.2 | 0.045 | 0.09 | 0.041 | 0.032 |
| 20% | 1.13 | 173 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| 25% | 1.23 | 194 | 20.8 | 0.037 | 0.10 | 0.036 | 0.035 |
| 30% | 1.20 | 211 | 21.5 | 0.036 | 0.10 | 0.036 | 0.034 |
| people, medians | 1.37–1.73 | – | 10.8–11.8 | 0.17–0.23 | 0.61–0.66 | 0.28–0.32 | EEG 0.05–0.09 |

The keys of A22 lower the rates of the triceps surae (section 15.3), still above the people in the
soleus, and the coherence stays at chance, as in sections 11 and 26: with a constant rate, what the
motoneurons share is the trains of the axons of the tract they have in common. The units are more
regular than with the published pool (ISI CV 0.04 to 0.06 in section 11). The TA with the keys of
A19 fires near 20 spikes/s, faster than the people; issue #160 left its afterhyperpolarization as
published, and a stronger one, which lowered the rates of the triceps surae in issue #161, was not
tried in the TA.

### 38.3 Each structure alone

Seed 1; the triceps surae at 30%, the TA at 20% (with the rate of the level, unless said).

| triceps surae, 30% | torque (% MVC) | torque SD | rate (spikes/s) | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| one tract, constant | 30.0 | 0.220 | 12.9–13.0 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| gamma order 1 | 34.0 | 0.519 | 12.6–12.7 | 0.050–0.054 | 0.11 / 0.14 / 0.11 | 0.11–0.12 |
| gamma order 10 | 29.1 | 0.172 | 13.0 | 0.019–0.020 | 0.10 / 0.10 / 0.10 | 0.10–0.11 |
| coarse tract | 36.9 | 0.724 | 12.3–12.6 | 0.050–0.058 | 0.11 / 0.12 / 0.11 | 0.11–0.12 |
| coarse tract, order 1 | 43.0 | 1.105 | 11.0–12.2 | 0.092–0.146 | 0.11 / 0.14 / 0.10 | 0.11–0.12 |
| one tract per muscle | 30.4 | 0.211 | 12.8–12.9 | 0.026–0.027 | 0.11 / 0.12 / 0.11 | 0.10–0.11 |
| per muscle, own d 1%, 0–5 Hz | 30.4 | 0.316 | 12.8–12.9 | 0.027–0.029 | 0.12 / 0.20 / 0.13 | 0.10–0.11 |
| per muscle, own d 2%, 0–5 Hz | 30.4 | 0.629 | 12.8–12.9 | 0.029–0.031 | 0.21 / 0.35 / 0.19 | 0.09–0.10 |
| per muscle, d 2%, c 0.25, 0–5 Hz | 30.4 | 0.653 | 12.8–12.9 | 0.030–0.031 | 0.22 / 0.37 / 0.17 | 0.10–0.12 |
| per muscle, own d 2%, 1–5 Hz | 30.5 | 0.337 | 12.8–12.9 | 0.030–0.031 | 0.21 / 0.40 / 0.17 | 0.10 |

| TA, 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| constant | 19.6 | 1.13 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| gamma order 1 | 22.7 | 2.22 | 19.5 | 0.076 | 0.17 | 0.058 | 0.026 |
| gamma order 10 | 18.4 | 0.72 | 20.0 | 0.029 | 0.10 | 0.034 | 0.033 |
| coarse tract | 26.9 | 2.05 | 19.2 | 0.077 | 0.16 | 0.053 | 0.032 |
| coarse tract, order 1 | 31.6 | 3.38 | 18.7 | 0.133 | 0.27 | 0.090 | 0.030 |
| d 1%, 0–5 Hz | 19.6 | 1.83 | 19.8 | 0.041 | 0.37 | 0.037 | 0.035 |
| d 2%, 0–5 Hz | 19.8 | 3.04 | 19.8 | 0.045 | 0.63 | 0.039 | 0.036 |
| b 2.5% | 20.0 | 1.40 | 19.6 | 0.045 | 0.09 | 0.115 | 0.348 |

- **The slow input is the only structure that brings the coherence from 1 to 5 Hz to that of
  people**, and it moves the force with it: in the TA, d = 2% gives the people's median coherence
  (0.63) with a force CV of 3.04%, above every person at 20% (2.57%). Of the others, only the coarse
  tract of order 1 in the TA moves it by more than 0.05, to 0.27, below the first quartile of the
  people (0.44), with the torque 12 points higher.
- **Limited to 1 to 5 Hz** it keeps the coherence and halves the torque SD that the part below 1 Hz
  adds (0.337 against 0.629 at d = 2%), because the coherence is measured from 1 to 5 Hz. The people's
  force has as large a share below 1 Hz as that of ReMoto (65 to 74% of the variance of the torque in
  the raw files of section 11, 58 to 64% in the runs of section 11 with no slow input), so it is not
  the band below 1 Hz that makes the difference.
- **The shared fraction moves the coherence between muscles only when the coherence within is
  high**: with c = 0.25 at d = 2% it stays at chance (0.10 to 0.12).
- **The order and the coarse tract make the units irregular**, and move the coherence little: with
  both, the ISI CV is 0.09 to 0.15 in the triceps surae and the CoV 0.13 in the TA, near the people,
  but the torque at the same rate rises by 13 points in the triceps surae and 12 in the TA, and the
  force with it.
- **β sets the coherence from 15 to 30 Hz** and adds little force at 2.5% (1.40 against 1.13%).
- **One tract per muscle alone changes nothing** (the same input statistics in each pool).

### 38.4 Together

Seed 1. The slow input in 1 to 5 Hz, half of it common (c = 0.5), in the triceps surae; d = 2% in 1
to 5 Hz and b = 2.5% in the TA; and the same with the coarse tract of order 1 at two lower rates.

| triceps surae, 30% | torque (% MVC) | torque SD | rate (spikes/s) | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| d 2% | 30.5 | 0.364 | 12.8–12.9 | 0.031 | 0.25 / 0.43 / 0.25 | 0.12–0.14 |
| d 3% | 30.7 | 0.559 | 12.8–12.9 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| d 3%, coarse tract, order 1, 115 spikes/s | 26.0 | 0.797 | 10.2–10.6 | 0.132–0.164 | 0.14 / 0.25 / 0.12 | 0.10–0.11 |
| d 3%, coarse tract, order 1, 128 spikes/s | 33.7 | 0.822 | 10.1–11.4 | 0.112–0.173 | 0.13 / 0.26 / 0.13 | 0.10–0.11 |

| TA, 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| d 2%, b 2.5% | 20.1 | 2.37 | 19.4 | 0.050 | 0.63 | 0.110 | 0.360 |
| d 3%, b 2.5% | 20.2 | 3.01 | 19.5 | 0.056 | 0.78 | 0.102 | 0.351 |
| d 2%, b 2.5%, coarse tract, order 1, 160 spikes/s | 19.4 | 4.02 | 15.7 | 0.172 | 0.35 | 0.131 | 0.139 |
| d 2%, b 2.5%, coarse tract, order 1, 175 spikes/s | 24.1 | 4.24 | 16.9 | 0.155 | 0.38 | 0.142 | 0.156 |

- **The coherences come together, the force does not.** At d = 3% with half of it common, the three
  muscles and the three pairs are at the coherence of people (medians 0.31, 0.60 and 0.29 within,
  0.15 to 0.20 between), with a torque SD of 0.559%, above their third quartile (0.42%).
- **The irregularity the coarse tract gives takes the coherence away**: with the people's ISI CV,
  the coherence falls by half at the same d, and the force fluctuates more. Why is a hypothesis that
  was not tested: the noise each motoneuron gets from fewer, larger synapses is broadband and its
  own, so it would dilute the common input in each train, while the force, the sum of many trains,
  keeps it.
- No combination tried gives the regularity of people with their coherence.

### 38.5 The command chosen, at every level

The depth is a choice of the authors: the coherence before the force, d = 3% in the triceps surae
and 2% in the TA. The common half in the triceps surae and β in the TA come from the calibration
above. Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people
(median [first–third quartile; lowest–highest]):

| level | | torque SD (% MVC) | coh. SOL | coh. GM | coh. GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|---|
| 10% | seeds 1–3 | 0.274 [0.272–0.282] | 0.33 [0.30–0.34] | 0.51 [0.50–0.51] | 0.20 [0.19–0.20] | 0.16 [0.14–0.17] | 0.14 [0.12–0.14] | 0.11 [0.10–0.15] |
| | 0.025 ms | 0.303 | 0.32 | 0.53 | 0.20 | 0.16 | 0.14 | 0.15 |
| | people | 0.151 [0.144–0.169; 0.092–0.200] | 0.38 [0.31–0.39; 0.21–0.53] | 0.65 [0.50–0.70; 0.30–0.78] | 0.46 (one person) | 0.21 [0.13–0.25; 0.08–0.26] | 0.12 (one person) | 0.12 (one person) |
| 30% | seeds 1–3 | 0.544 [0.445–0.559] | 0.37 [0.35–0.38] | 0.55 [0.47–0.56] | 0.36 [0.36–0.40] | 0.17 [0.15–0.18] | 0.18 [0.12–0.21] | 0.15 [0.14–0.20] |
| | 0.025 ms | 0.551 | 0.34 | 0.54 | 0.37 | 0.16 | 0.19 | 0.19 |
| | people | 0.370 [0.301–0.422; 0.209–1.001] | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | 0.18 [0.14–0.20; 0.10–0.28] | 0.15 [0.13–0.16; 0.11–0.25] | 0.20 [0.19–0.27; 0.14–0.32] |
| 50% | seeds 1–3 | 1.050 [0.980–1.147] | 0.42 [0.39–0.43] | 0.43 [0.42–0.46] | 0.27 [0.26–0.29] | 0.17 [0.15–0.17] | 0.17 [0.13–0.19] | 0.16 [0.11–0.19] |
| | 0.025 ms | 0.991 | 0.42 | 0.45 | 0.28 | 0.16 | 0.17 | 0.17 |
| | people | 0.619 [0.479–0.694; 0.303–1.532] | 0.33 [0.25–0.36; 0.15–0.49] | 0.55 [0.38–0.66; 0.14–0.79] | 0.36 [0.25–0.53; 0.17–0.64] | 0.17 [0.14–0.21; 0.12–0.26] | 0.14 [0.12–0.16; 0.08–0.26] | 0.21 [0.18–0.22; 0.08–0.40] |

| level | | torque (% MVC) | rate SOL | rate GM | rate GL | ISI CV SOL | ISI CV GM | ISI CV GL |
|---|---|---|---|---|---|---|---|---|
| 10% | seeds 1–3 | 10.4 [10.3–10.6] | 10.0 [10.0–10.0] | 10.1 [9.8–10.3] | 10.3 [10.3–10.3] | 0.060 [0.060–0.062] | 0.064 [0.056–0.069] | 0.058 [0.056–0.059] |
| | people | – | 7.0 [6.1–7.3; 5.9–8.6] | 8.4 [7.9–8.8; 6.5–10.1] | 7.7 [7.1–8.6; 5.4–10.3] | 0.105 [0.096–0.126; 0.074–0.298] | 0.104 [0.096–0.145; 0.080–0.238] | 0.179 [0.153–0.316; 0.099–0.517] |
| 30% | seeds 1–3 | 30.7 [29.9–30.8] | 12.8 [12.8–12.9] | 12.8 [12.7–12.9] | 12.8 [12.7–12.8] | 0.036 [0.035–0.036] | 0.036 [0.035–0.037] | 0.037 [0.035–0.040] |
| | people | – | 7.8 [7.4–8.5; 5.5–10.3] | 10.4 [9.0–11.2; 8.8–12.2] | 10.4 [9.2–10.8; 7.6–12.7] | 0.123 [0.102–0.155; 0.092–0.275] | 0.113 [0.100–0.127; 0.080–0.172] | 0.165 [0.130–0.181; 0.105–0.235] |
| 50% | seeds 1–3 | 49.6 [49.0–50.5] | 14.3 [14.3–14.3] | 13.5 [13.5–13.6] | 13.3 [13.2–13.8] | 0.028 [0.027–0.029] | 0.038 [0.038–0.041] | 0.042 [0.038–0.047] |
| | people | – | 8.0 [7.7–9.3; 6.4–10.4] | 13.0 [11.8–13.4; 9.8–15.1] | 11.6 [10.4–12.6; 9.8–14.7] | 0.182 [0.140–0.226; 0.126–0.338] | 0.124 [0.107–0.145; 0.102–0.170] | 0.182 [0.162–0.222; 0.125–0.888] |

The coherence is that of people. Within each muscle the medians of the seeds are inside the quartiles
of the people in 7 of the 9 muscles and levels and inside their range in 8; the exception is the GL
at 10%, compared with one person whose groups have one unit (0.20 against 0.46). The soleus at 50% is
above the third quartile (0.42 against 0.36). Between two muscles, 7 of the 9 pairs and levels are
inside the range of people, and the two outside are compared with one person. The torque is not that
of people: its SD is above every person at 10% (0.27 against 0.20 at most) and above the third
quartile at 30 and 50%. At 0.025 ms (seed 1) the coherences move by 0.03 at most and the torque SD by
0.03 at most.

In the TA, b = 2.5% of section 38.4 gives a coherence from 15 to 30 Hz of 0.09 to 0.16 at 15 to 30%
(seeds 1 to 3), below the people's medians of 0.28 to 0.32. At 20%, seed 1, with d = 2% from 1 to 5
Hz:

| b | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|
| 2.5% | 20.1 | 2.37 | 0.63 | 0.11 | 0.36 |
| 4% | 20.5 | 2.62 | 0.59 | 0.24 | 0.57 |
| 5% | 20.8 | 2.85 | 0.56 | 0.32 | 0.65 |

b = 5% puts it at the median of the people at 20% (0.32), and is the one taken:

| level | | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. (people: EEG–CST) |
|---|---|---|---|---|---|---|
| 15% | seeds 1–3 | 16.0 [15.6–16.0] | 2.68 [2.64–3.70] | 0.55 [0.53–0.59] | 0.38 [0.37–0.39] | 0.67 [0.66–0.67] |
| | 0.025 ms | 16.0 | 2.61 | 0.55 | 0.37 | 0.68 |
| | people | – | 1.71 [1.54–1.87; 1.14–4.58] | 0.61 [0.45–0.70; 0.36–0.81] | 0.28 [0.17–0.30; 0.08–0.48] | 0.05 [0.04–0.11; 0.03–0.22] |
| 20% | seeds 1–3 | 20.9 [20.8–21.7] | 2.85 [2.62–3.12] | 0.56 [0.55–0.57] | 0.34 [0.32–0.35] | 0.66 [0.65–0.66] |
| | 0.025 ms | 20.9 | 2.75 | 0.55 | 0.33 | 0.64 |
| | people | – | 1.36 [1.30–2.00; 1.16–2.57] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | 0.09 [0.02–0.15; 0.02–0.25] |
| 25% | seeds 1–3 | 26.4 [26.4–27.3] | 3.39 [3.22–3.47] | 0.57 [0.54–0.59] | 0.33 [0.30–0.33] | 0.64 [0.62–0.64] |
| | 0.025 ms | 26.5 | 3.37 | 0.54 | 0.30 | 0.63 |
| | people | – | 1.56 [1.47–2.03; 0.97–3.83] | 0.65 [0.54–0.71; 0.33–0.75] | 0.28 [0.12–0.32; 0.11–0.42] | 0.06 [0.03–0.07; 0.03–0.29] |
| 30% | seeds 1–3 | 32.0 [31.3–33.2] | 3.63 [3.50–3.68] | 0.49 [0.48–0.51] | 0.26 [0.25–0.28] | 0.59 [0.58–0.60] |
| | 0.025 ms | 32.4 | 3.62 | 0.50 | 0.25 | 0.59 |
| | people | – | 1.73 [1.40–2.70; 0.88–4.02] | 0.66 [0.50–0.67; 0.33–0.74] | 0.29 [0.13–0.35; 0.07–0.38] | 0.06 [0.03–0.09; 0.02–0.37] |

| level | | units | their rate (spikes/s) | CoV |
|---|---|---|---|---|
| 15% | seeds 1–3 | 155 [154–158] | 17.8 [17.8–18.0] | 0.068 [0.068–0.069] |
| | people | – | 10.8 [10.3–11.7; 10.0–13.4] | 0.170 [0.166–0.178; 0.154–0.205] |
| 20% | seeds 1–3 | 179 [178–185] | 19.3 [18.9–19.5] | 0.062 [0.060–0.065] |
| | people | – | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] |
| 25% | seeds 1–3 | 202 [200–202] | 20.4 [20.4–20.7] | 0.057 [0.056–0.060] |
| | people | – | 11.5 [11.2–11.9; 10.9–13.8] | 0.191 [0.167–0.219; 0.154–0.253] |
| 30% | seeds 1–3 | 215 [214–222] | 21.3 [21.2–21.8] | 0.056 [0.054–0.056] |
| | people | – | 11.8 [11.5–12.6; 11.2–16.1] | 0.230 [0.207–0.250; 0.164–0.307] |

The coherences are those of people. From 1 to 5 Hz the medians of the seeds are inside the quartiles
of the people at 15 to 25% and inside their range at 30% (0.49 against a first quartile of 0.50);
from 15 to 30 Hz inside the quartiles at 20 and 30%, and above them but inside the range at 15%
(0.38 against 0.30) and 25% (0.33 against 0.32). The coherence of β with the trains, 0.58 to 0.68,
is above the EEG–CST coherence of every person (0.37 at most), as it must be: β is the command
itself, of which the EEG sees a part (the comparison is one-sided, section 26.3). The force is not
that of people: its CV is above their third quartile at every level and above every person at 20%
(2.62 to 3.12 against 2.57 at most). The β raises the mean torque, from 0.9 to 2.0 points above the
level (medians of the seeds), since the rates are those of a constant command. At 0.025 ms (seed 1)
the coherences move by 0.04 at most and the force CV by 0.10.

### 38.6 What the command does not give

- **The regularity of the units.** The ISI CV is 0.03 to 0.07 in the triceps surae and the CoV 0.05
  to 0.07 in the TA, below every person, at every level, with the command chosen. The structures
  that raise it (section 38.3) lower the coherence.
- **The rates.** The triceps surae fires at 10.0 to 14.3 spikes/s: above every person in the soleus
  at every level (10.4 spikes/s at most) and in the GM at 30%, at the fastest person in the GM at 10%
  and the GL at 10 and 30%, and inside the range of the people at 50%. The TA fires at 17.8 to 21.8
  spikes/s, against 10.0 to 16.1 across the people. None of the structures tried lowers the rate at
  the same force.
- **The force for a coherence.** In the people of section 11 the torque SD from 1 to 5 Hz is 0.071,
  0.189 and 0.308% MVC at 10, 30 and 50%; with the command chosen 0.20, 0.45 and 0.97 (medians of the
  seeds), 2.4 to 3.2 times that, at their coherence. At 10% the pool with a constant command already
  gives 0.111. In the published pool (section 11, one tract per muscle, own d = 2%, 10%, seed 2) the
  gain of a unit's rate to the slow input rises with its threshold, from 0.02 in the fifth of the
  units with the lowest thresholds to 0.22 to 0.27 in that with the highest, and the two highest
  fifths make 53 to 68% of the 1 to 5 Hz force of a sum of their twitches: the force of ReMoto
  follows the common input mostly through the units recruited last, which fire slowly (7 to 9
  spikes/s, against 17 in the lowest fifth). Why their rates follow it ten times as much is a
  hypothesis (the input of a unit near its threshold moves its rate more) that was not tested, and
  whether the people's units recruited last are as sensitive was not measured. That sum of twitches
  is not the force of the muscle of ReMoto (it has 4 to 22 times its power from 1 to 5 Hz): how the
  muscle model filters it was not resolved.

**What this does not say.**

- Fitting the coherence is a measure of what the command must be for the model to give it, not a
  validation: the depth is chosen to meet the target.
- Three seeds per level, and one for the structures and the combinations; between seeds the
  coherence moves by up to 0.09 and the torque SD by up to 0.17% MVC.
- The people's coherence was computed at their group sizes, 1 to 8 units; some muscles and levels
  have one person (the LG at 10% and 50%, the pairs with the LG at 10%).
- The fine synchrony of the units (section 21.2) is issue #166 and was not touched.
- The noise the engine can add to each motoneuron (`excitatory_MN`) was not used: in the engine of
  this campaign it reached motoneurons of different muscles with the same generator (issue #168,
  corrected since by engine `nsw1`). Section 39 measures a noise of each motoneuron of its own with
  this command: it gives the irregularity of people and takes the coherence away.
- No default and no public scenario changes. The command is in two clones, A28 and A29 (section
  38.7).

### 38.7 The clones

- **A28, `recruitment-triceps-coherence-30-calibrated`:** A12 with the keys of A22 and the command
  of section 38.5 at 30% for 16 s. One tract per muscle is `QUANTITY` 400 and the synapses of
  `CM_ext` in the rows of `RBE_ext` and `RBI_ext`, the gamma order 4 of the three in `tractStd`, and
  the rates of the three in `tractSeries`.
- **A29, `recruitment-ta-coherence-20-calibrated`:** A11 with the keys of A19 and the command of
  section 38.5 at 20% for 32 s.

Each carries the series of seed 1: another seed changes the trains of the tracts, not the slow input
or β. Written by `scripts/calibrated-scenarios.py` from their diffs and run with the engine of the
campaign, each gives the outputs of the run of seed 1 it came from, bit for bit (125 and 45
outputs). With the engine of `master` when they came in, `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`, whose
weight of the tract by size can have other last bits (issue #171), the levels of the two were run
again with seeds 1 to 3, by the same commands. In the six runs the spikes, the forces and the torque
are the same, bit for bit, and so is every measure of this section at those levels. The outputs that
differ are the summary table, which names the engine, and, in seed 2 of the triceps surae, the state
signals recorded from one FF unit of the MG, whose spikes are the same. The other levels and the
structures were not run again.

## 39. The noise of each motoneuron of its own, with the command of section 38

Issue #174. With the commands of section 38 the coherence is that of people and the units are more
regular than every person (section 38.6), and the structures of the command that make them irregular
take the coherence away (section 38.4). The engine has a noise of each motoneuron of its own: for
each type that is on (`excitatory_MN`, `inhibitory_MN`, category `Noise`), one Poisson train per
motoneuron, of mean interval `MEAN` ms, that reaches that motoneuron alone through the synapse
`Noise <type>-MN <S|FR|FF>` of its nucleus (since engine `nsw1`, section 11.1). It is off in A28 and
A29, whose tables give the excitatory synapse `GMAX` 6000 with E 70 mV and the inhibitory one 5000
with E −16 mV (both from rest), against 600 for a synapse of the tract. The question is whether it
gives the irregularity of people without taking their coherence away, and at what cost in force.

### 39.1 The runs

- The commands of section 38.5 at the levels of the clones, the triceps surae at 30% and the TA at
  20%, with the measures and the people of section 38.1. Engine `…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`
  (commit 89fcb588), step 0.05 ms; seed 1 for the scans, seeds 1 to 3 for the rows that answer the
  question, and seed 1 of two of them at 0.025 ms.
- The noise reaches the pools of the muscle measured only. A noise is written as its rate in
  inputs/s per motoneuron and the `GMAX` of its synapse.
- The excitatory noise adds force, so the rate of the tract is lowered to bring the torque back to
  the level: 99.5 spikes/s in the triceps surae (144 in A28) and 129 in the TA (197.5 in A29), by
  linear interpolation between two runs.
- Without noise, the rows with the command of the clones are those of section 38.7, with the same
  engine; those without a slow input are those of section 38.2, with the engine of its campaign
  (`…-tsw1-mfo1`).

### 39.2 The excitatory noise at the rate of the clones

Seed 1.

| noise | triceps 30%: torque (% MVC) | torque SD | ISI CV | coherence SOL / GM / GL | TA 20%: torque (% MVC) | CoV | CST coh. 1–5 Hz |
|---|---|---|---|---|---|---|---|
| none | 30.7 | 0.559 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 20.8 | 0.060 | 0.56 |
| 125/s, 6000 | 39.3 | 0.498 | 0.048–0.052 | 0.19 / 0.30 / 0.18 | 28.4 | 0.082 | 0.31 |
| 250/s, 6000 | 45.5 | 0.506 | 0.053–0.064 | 0.14 / 0.25 / 0.14 | 34.8 | 0.094 | 0.21 |
| 500/s, 6000 | 54.7 | 0.476 | 0.053–0.065 | 0.13 / 0.23 / 0.13 | 44.3 | 0.096 | 0.17 |
| 125/s, 12000 | 49.3 | 0.483 | 0.072–0.093 | 0.12 / 0.17 / 0.11 | 38.8 | 0.127 | 0.12 |

The torque rises by 9 to 24 points in the triceps surae and by 8 to 24 in the TA, while the median
rate of the units of each muscle moves by −0.1 to +1.9 spikes/s in the triceps surae; more units are
active (SOL 797 to 844 against 709 in the first row, GM 336 to 433 against 266). The irregularity
rises little and the coherence falls; at these forces the two do not compare with the clones.

### 39.3 At the level

Seed 1, the rate of the tract at the level unless said.

| triceps 30% | torque (% MVC) | torque SD (1–5 Hz) | rate SOL / GM / GL | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| no noise, no slow input (section 38.2) | 30.0 | 0.220 (0.111) | 12.9 / 13.0 / 12.9 | 0.026–0.027 | 0.12 / 0.12 / 0.11 | 0.11 |
| no noise, d 3% (A28) | 30.7 | 0.559 (0.449) | 12.8 / 12.9 / 12.8 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| 125/s, 12000, no slow input | 29.9 | 0.232 (0.131) | 11.0 / 10.9 / 10.9 | 0.128–0.132 | 0.09 / 0.10 / 0.10 | 0.10 |
| 125/s, 12000, d 3% | 29.9 | 0.398 (0.325) | 10.9 / 10.9 / 10.8 | 0.131–0.139 | 0.11 / 0.12 / 0.09 | 0.10–0.11 |
| 125/s, 12000, d 6% | 30.2 | 0.658 (0.571) | 10.9 / 10.8 / 10.5 | 0.144–0.159 | 0.15 / 0.23 / 0.13 | 0.10–0.12 |
| 125/s, 12000, d 9% | 30.3 | 0.976 (0.896) | 10.8 / 10.7 / 10.6 | 0.163–0.172 | 0.21 / 0.40 / 0.19 | 0.12–0.13 |
| excitatory 250/s, 6000, inhibitory 250/s, 14000, d 3%, rate 144 | 26.2 | 0.477 (0.393) | 9.6 / 9.5 / 9.4 | 0.234–0.236 | 0.11 / 0.13 / 0.11 | 0.10 |
| excitatory 250/s, 12000, inhibitory 250/s, 28000, d 3%, rate 144 | 31.7 | 0.469 (0.423) | 9.1 / 7.6 / 8.1 | 0.315–0.379 | 0.10 / 0.10 / 0.10 | 0.10–0.11 |
| people, medians | – | 0.370 (0.189) | 7.8 / 10.4 / 10.4 | 0.113–0.165 | 0.31 / 0.60 / 0.29 | 0.15–0.20 |

| TA 20% | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| no noise, no slow input (section 38.2) | 19.6 | 1.13 | 19.8 | 0.040 | 0.12 | 0.040 | 0.034 |
| no noise, d 2%, b 5% (A29) | 20.8 | 2.85 | 19.5 | 0.060 | 0.56 | 0.321 | 0.652 |
| 125/s, 12000, no slow input, no β | 19.9 | 1.79 | 15.9 | 0.181 | 0.03 | 0.033 | 0.033 |
| 125/s, 12000, d 2%, b 5% | 20.0 | 2.36 | 15.9 | 0.187 | 0.06 | 0.061 | 0.304 |
| 125/s, 12000, d 4%, b 10% | 20.5 | 3.32 | 16.1 | 0.190 | 0.22 | 0.231 | 0.601 |
| 125/s, 12000, d 6%, b 15% | 21.3 | 4.35 | 16.3 | 0.197 | 0.38 | 0.408 | 0.740 |
| excitatory 250/s, 6000, inhibitory 250/s, 14000, d 2%, b 5%, rate 197.5 | 18.0 | 3.01 | 14.4 | 0.284 | 0.06 | 0.074 | 0.325 |
| excitatory 250/s, 12000, inhibitory 250/s, 28000, d 2%, b 5%, rate 197.5 | 23.4 | 2.96 | 15.0 | 0.335 | 0.03 | 0.043 | 0.202 |
| people, medians | – | 1.36 | 11.2 | 0.170 | 0.62 | 0.32 | EEG 0.09 |

- **The excitatory noise of 125/s with `GMAX` 12000 gives the irregularity of people at the level.**
  The ISI CV is 0.13 to 0.14 in the triceps surae, against medians of 0.11 to 0.17 at 30%, and the
  CoV 0.19 in the TA, against 0.17 at 20%. The rates come down, from 12.8–12.9 to 10.8–10.9 spikes/s
  in the triceps surae and from 19.5 to 15.9 in the TA: inside the range of people in the GM and the
  GL, still above every person in the soleus and the TA (10.3 and 13.3 spikes/s at most).
- **With the inhibitory noise as well, the rates of the triceps surae come down to those of
  people**: 9.4 to 9.6 spikes/s at 26% MVC and 7.6 to 9.1 at 32%, inside the range of people but for
  the GM at 32% (7.6, against 8.8 at least). The units are then more irregular than the people's
  medians (ISI CV 0.23 to 0.38), and in the GM than every person (0.17 at most).
- **With every noise of these tables and the command of the clones (d = 3%, or 2% with b = 5%), the
  coherence falls to chance**: 0.09 to 0.13 within a muscle and 0.10 to 0.11 between two in the
  triceps surae, 0.03 to 0.08 from 1 to 5 Hz in the TA.
- **The force keeps the slow input.** In the triceps surae the torque SD from 1 to 5 Hz is 0.325%
  MVC with the noise and d = 3%, against 0.449 without the noise and 0.131 with the noise and no
  slow input; in the TA the force CV is 2.36% with the noise and the command of A29, against 2.85%
  without the noise and 1.79% with the noise and no command.
- **To bring the coherence back, the slow input must be more than three times as deep, and the force
  comes near that of the most variable person or passes it.** In the triceps surae, d = 9% gives
  0.21, 0.40 and 0.19, below the first quartile of people in the three muscles (0.26, 0.50 and
  0.21), with a torque SD of 0.976% MVC, against 1.001% in the most variable person; from 1 to 5 Hz
  0.896, against a median of 0.189. In the TA, d = 6% with b = 15% gives 0.38 from 1 to 5 Hz, below
  the first quartile (0.44), and 0.41 from 15 to 30 Hz, with a force CV of 4.35%, against 2.57% in
  the most variable person.

### 39.4 The answer, with seeds 1 to 3

Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people (median
[first–third quartile; lowest–highest]). The noise is the excitatory one of 125/s with `GMAX` 12000,
at the level.

| triceps 30% | | torque SD (1–5 Hz) | ISI CV SOL / GM / GL | coh. SOL | coh. GM | coh. GL | between |
|---|---|---|---|---|---|---|---|
| no noise, d 3% (A28) | seeds 1–3 | 0.544 [0.445–0.559] (0.449 [0.389–0.492]) | 0.036 / 0.036 / 0.037 | 0.37 [0.35–0.38] | 0.55 [0.47–0.56] | 0.36 [0.36–0.40] | 0.12–0.21 |
| noise, d 3% | seeds 1–3 | 0.394 [0.382–0.398] (0.328 [0.325–0.363]) | 0.134 / 0.135 / 0.139 | 0.11 [0.10–0.11] | 0.12 [0.11–0.12] | 0.10 [0.09–0.11] | 0.09–0.11 |
| | 0.025 ms | 0.370 (0.290) | 0.132 / 0.137 / 0.148 | 0.10 | 0.11 | 0.10 | 0.10–0.11 |
| noise, d 9% | seeds 1–3 | 0.976 [0.819–0.986] (0.896 [0.750–1.000]) | 0.163 / 0.169 / 0.172 | 0.20 [0.18–0.21] | 0.36 [0.35–0.40] | 0.17 [0.17–0.19] | 0.11–0.14 |
| people | | 0.370 [0.301–0.422; 0.209–1.001] (0.189) | 0.123 / 0.113 / 0.165 | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | medians 0.15–0.20 |

| TA 20% | | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| no noise, d 2%, b 5% (A29) | seeds 1–3 | 2.85 [2.62–3.12] | 19.3 [18.9–19.5] | 0.062 [0.060–0.065] | 0.56 [0.55–0.57] | 0.34 [0.32–0.35] | 0.66 [0.65–0.66] |
| noise, d 2%, b 5% | seeds 1–3 | 2.36 [2.25–2.38] | 15.6 [15.1–15.9] | 0.189 [0.187–0.199] | 0.06 [0.06–0.07] | 0.07 [0.06–0.07] | 0.30 [0.29–0.31] |
| | 0.025 ms | 2.53 | 15.9 | 0.187 | 0.06 | 0.06 | 0.29 |
| noise, d 6%, b 15% | seeds 1–3 | 4.58 [4.35–4.59] | 15.8 [15.6–16.3] | 0.204 [0.197–0.208] | 0.40 [0.38–0.43] | 0.41 [0.40–0.42] | 0.74 [0.74–0.74] |
| people | | 1.36 [1.30–2.00; 1.16–2.57] | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] | 0.62 [0.44–0.69; 0.15–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | EEG 0.09 [0.02–0.15; 0.02–0.25] |

- **The three seeds give the answer of seed 1.** With the noise at the level and the command of the
  clones, every coherence between units is at chance in every seed (0.09 to 0.12 in the triceps
  surae, 0.06 to 0.07 in the TA), and the units are as irregular as people (ISI CV 0.13 to 0.15, CoV
  0.19 to 0.20).
- **With the slow input three times as deep, the coherence from 1 to 5 Hz is still below that of
  people, and the force is above their third quartile:**
  - in the triceps surae, the three muscles are below the first quartile of people in every seed,
    inside their range; between two muscles it is 0.11 to 0.14, against medians of 0.15 to 0.20;
  - the torque SD is above the people's third quartile in every seed and near their most variable
    person (0.82 to 0.99% MVC, against 1.00), and from 1 to 5 Hz it is 4.0 to 5.3 times their
    median;
  - in the TA the coherence from 1 to 5 Hz is below the first quartile of people in every seed (0.38
    to 0.43, against 0.44), that from 15 to 30 Hz above the third quartile (0.40 to 0.42, against
    0.38), and the force CV above every person (4.35 to 4.59%).
- **At 0.025 ms (seed 1)** the coherences move by 0.02 at most, the ISI CV and the CoV by 0.01 at
  most, the torque SD by 0.03% MVC and the force CV by 0.17.

### 39.5 Why: the gain of each unit and the coherence of a few

The units of each muscle in fifths by their index (their size), as in section 38.6, in the runs with
d = 3% with and without the noise of 125/s with `GMAX` 12000 (seed 1): the gain of the rate of a
fifth to the series of its tract (|S_cst,s| / S_ss over its mean rate, from 1 to 5 Hz), and the
coherence from 1 to 5 Hz of three units drawn in that fifth (50 draws).

| muscle | | gain, fifths 1 to 4 | gain, fifth 5 | coherence of 3 units | rate of fifth 5 (spikes/s) |
|---|---|---|---|---|---|
| SOL | no noise | 0.015–0.052 | 0.212 | 0.46–0.50 | 8.3 |
| | noise | 0.016–0.062 | 0.154 | 0.10–0.11 | 4.9 |
| GM | no noise | 0.017–0.052 | 0.309 | 0.50–0.56 | 6.9 |
| | noise | 0.018–0.064 | 0.178 | 0.11–0.12 | 5.0 |
| GL | no noise | 0.015–0.055 | 0.172 | 0.46–0.49 | 9.0 |
| | noise | 0.016–0.050 | 0.163 | 0.10–0.13 | 5.9 |

- **The rates follow the slow input as much as without the noise, or a little more**, in the four
  fifths with the lowest thresholds, and the coherence of three units falls to chance. Each train
  still carries the slow input, with a noise of its own large enough that a few trains do not show
  it; the force, the sum of hundreds of trains, keeps the slow input and loses most of the noise
  (0.131% MVC from 1 to 5 Hz with the noise alone, against 0.111 with neither). This is what section
  38.4 supposed of the tract of fewer, larger synapses; here it is measured with a noise of each
  motoneuron alone, and the tract of the clones.
- **The noise lowers the gain of the units recruited last**, as issue #174 supposed (0.21 to 0.15 in
  the soleus, 0.31 to 0.18 in the GM, 0.17 to 0.16 in the GL), and their share of the 1 to 5 Hz
  force of the sum of their twitches (0.29 to 0.22, 0.39 to 0.28, 0.33 to 0.29). The torque from 1
  to 5 Hz falls by more than a quarter at the same d (0.449 to 0.325), but the coherence falls more,
  so the force for a coherence rises. With the noise more units fire (section 39.2), so a fifth does
  not hold the same units with and without it.

**What this does not say.**

- Four excitatory noises and two pairs of an excitatory and an inhibitory one; a noise of many small
  synapses for each motoneuron, which the engine does not have, was not tried. Section 40 measures
  the noises weaker than these at the level, between no noise and the people's irregularity.
- Only the levels of the clones; the other levels of section 38.5 were not run with the noise. Three
  seeds for the rows of section 39.4, one for the scans and for section 39.5.
- The noise was put on the command chosen in section 38; another command (a slow input of other
  bands, or shared by fewer units) was not tried with it.
- No default, no public scenario and no clone changes: none of the noises tried gives the
  irregularity and the coherence of people together.

## 40. Weaker noises of each motoneuron of its own, at the level

Issue #178. Section 39 measured the two ends at the level. Without the noise, the coherence is that
of people and the units are more regular than every person; with the noise that gives their
irregularity, the coherence is at chance. Here the noises between the two are measured, with the
commands of section 38.5, the measures and the people of section 38.1 and the engine of section 39
(`…-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1`, which did not change from commit 89fcb588 to c8604920), at 0.05
ms. The question is whether a weaker noise gives a part of the irregularity and a part of the
coherence inside the range of people together, and with what force. The most regular person at 30%
has an ISI CV of 0.092 in the soleus, 0.080 in the GM and 0.105 in the GL, and at 20% a CoV of 0.134
in the TA.

### 40.1 The runs

- **The noise:** the excitatory noise of 125 inputs/s per motoneuron, with `GMAX` 3000, 6000 and
  9000 (12000 in section 39).
- **The level:** the rate of the tract is lowered by the torque each noise adds at the rate of the
  clones, by linear interpolation between two runs as in section 39.1: 134.5, 124.5 and 114 spikes/s
  in the triceps surae, 184, 168.5 and 149 in the TA. The torque came at 29.5 to 31.3% MVC in the
  triceps surae and 20.0 to 20.8% in the TA.
- **The seeds:** seed 1 for the scans; seeds 1 to 3 for the points at the edge of the range; seed 1
  at 0.025 ms for one of them.
- **The rule of the choice**, written before the last two scans: the point where every measure of
  irregularity, coherence and force is inside the range of people, with the most of them inside
  their quartiles; on a tie, the lower force. In the triceps surae the measures are ten (the torque
  SD, the ISI CV and the coherence of each of the three muscles, and the coherence of each of the
  three pairs); in the TA four (the force CV, the CoV, and the coherence from 1 to 5 Hz and from 15
  to 30 Hz).

### 40.2 The scans

Seed 1; d is the depth of the slow input (3% in A28), b that of β (5% in A29).

| triceps 30%, noise `GMAX` | d | torque (% MVC) | torque SD | ISI CV | coherence SOL / GM / GL | between |
|---|---|---|---|---|---|---|
| none (A28) | 3% | 30.7 | 0.559 | 0.035–0.037 | 0.35 / 0.56 / 0.36 | 0.17–0.20 |
| 3000 | 3% | 29.5 | 0.487 | 0.041–0.042 | 0.28 / 0.47 / 0.27 | 0.14–0.17 |
| 6000 | 3% | 29.9 | 0.483 | 0.058–0.062 | 0.15 / 0.25 / 0.15 | 0.12–0.13 |
| 9000 | 3% | 30.8 | 0.441 | 0.089–0.095 | 0.11 / 0.16 / 0.12 | 0.10–0.11 |
| 12000 (section 39) | 3% | 29.9 | 0.398 | 0.131–0.139 | 0.11 / 0.12 / 0.09 | 0.10–0.11 |
| 6000 | 4.5% | 30.0 | 0.652 | 0.066–0.071 | 0.22 / 0.41 / 0.21 | 0.13–0.16 |
| 6000 | 6% | 30.3 | 0.857 | 0.080–0.083 | 0.28 / 0.56 / 0.33 | 0.16–0.18 |
| 9000 | 5% | 30.9 | 0.660 | 0.098–0.101 | 0.17 / 0.32 / 0.16 | 0.11–0.13 |
| 9000 | 6% | 30.9 | 0.766 | 0.106–0.118 | 0.21 / 0.39 / 0.21 | 0.14–0.15 |
| 9000 | 7% | 31.1 | 0.922 | 0.113–0.118 | 0.24 / 0.46 / 0.22 | 0.14–0.15 |
| 9000 | 8% | 31.2 | 1.042 | 0.121–0.135 | 0.28 / 0.53 / 0.23 | 0.15–0.19 |
| people, medians | | – | 0.370 | 0.113–0.165 | 0.31 / 0.60 / 0.29 | 0.15–0.20 |
| people, lowest | | – | 0.209 | 0.080–0.105 | 0.08 / 0.24 / 0.15 | 0.10–0.14 |
| people, highest | | – | 1.001 | 0.172–0.275 | 0.41 / 0.80 / 0.55 | 0.25–0.32 |

| TA 20%, noise `GMAX` | d, b | torque (% MVC) | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz |
|---|---|---|---|---|---|---|---|
| none (A29) | 2%, 5% | 20.8 | 2.85 | 19.5 | 0.060 | 0.56 | 0.32 |
| 3000 | 2%, 5% | 20.1 | 2.67 | 19.0 | 0.068 | 0.44 | 0.28 |
| 6000 | 2%, 5% | 20.2 | 2.21 | 18.3 | 0.096 | 0.27 | 0.20 |
| 9000 | 2%, 5% | 20.0 | 2.29 | 17.1 | 0.137 | 0.13 | 0.11 |
| 12000 (section 39) | 2%, 5% | 20.0 | 2.36 | 15.9 | 0.187 | 0.06 | 0.06 |
| 6000 | 3%, 7.5% | 20.7 | 3.53 | 18.1 | 0.104 | 0.44 | 0.37 |
| 9000 | 2.25%, 5.625% | 20.0 | 2.45 | 17.2 | 0.136 | 0.14 | 0.14 |
| 9000 | 2.5%, 6.25% | 20.2 | 2.58 | 17.1 | 0.137 | 0.20 | 0.18 |
| 9000 | 3%, 7.5% | 20.3 | 2.78 | 17.2 | 0.142 | 0.26 | 0.24 |
| 9000 | 4%, 10% | 20.8 | 3.73 | 17.2 | 0.146 | 0.36 | 0.36 |
| people, medians | | – | 1.36 | 11.2 | 0.170 | 0.62 | 0.32 |
| people, lowest | | – | 1.16 | 10.4 | 0.134 | 0.155 | 0.06 |
| people, highest | | – | 2.57 | 13.3 | 0.225 | 0.76 | 0.55 |

- **The coherence falls faster than the irregularity rises.** With `GMAX` 6000 and the command of
  the clones the ISI CV is 0.06, and the coherence is already 0.15, 0.25 and 0.15. Only `GMAX` 9000
  brings the units to the most regular person: an ISI CV of 0.089 to 0.095, and a CoV of 0.137. Its
  coherence is then at chance in the triceps surae, and below the lowest person in the TA.
- **A deeper slow input brings the coherence back, makes the units less regular, and moves the force
  more than either.** With `GMAX` 9000 in the triceps surae, d from 3 to 8% takes the ISI CV from
  0.09 to 0.12–0.14, the coherence from 0.11–0.16 to 0.23–0.53, and the torque SD from 0.44 to 1.04%
  MVC. The slow input moves the rate of every unit, and the ISI CV counts that too.
- **In the triceps surae the rule takes `GMAX` 9000 with d = 7%.** With seed 1 its ten measures are
  inside the range of people, five of them inside the quartiles. The ISI CV is inside the quartiles
  in the soleus and the GM and below them in the GL; the coherence is below the first quartile in
  the soleus and the GM and inside the quartiles in the GL; the torque SD is above the third
  quartile (0.922% MVC, against 0.422, and 1.001 at most). With `GMAX` 9000 and d = 6% the ten are
  inside too, three inside the quartiles.
- **In the TA no scan meets the rule.** Where the coherence from 1 to 5 Hz is inside the range of
  people, the force CV is above every person (2.58 to 3.73%).

### 40.3 The edge, with seeds 1 to 3

Seeds 1 to 3 at 0.05 ms (median [lowest–highest]), seed 1 at 0.025 ms, and the people (median
[first–third quartile; lowest–highest]).

| triceps 30%, `GMAX` 9000 | | torque SD | ISI CV SOL / GM / GL | coh. SOL | coh. GM | coh. GL | SOL–GM | SOL–GL | GM–GL |
|---|---|---|---|---|---|---|---|---|---|
| d 7% | seeds 1–3 | 0.887 [0.774–0.922] | 0.113 / 0.115 / 0.118 | 0.24 [0.23–0.25] | 0.42 [0.39–0.46] | 0.22 [0.21–0.22] | 0.141 [0.122–0.149] | 0.152 [0.125–0.168] | 0.128 [0.124–0.152] |
| | seed 1, 0.025 ms | 0.912 | 0.113 / 0.113 / 0.127 | 0.23 | 0.43 | 0.24 | 0.149 | 0.153 | 0.159 |
| d 8% | seeds 1–3 | 1.000 [0.890–1.042] | 0.124 / 0.129 / 0.135 | 0.27 [0.25–0.28] | 0.49 [0.44–0.53] | 0.23 [0.23–0.26] | 0.152 [0.124–0.154] | 0.171 [0.133–0.177] | 0.134 [0.117–0.191] |
| people | | 0.370 [0.301–0.422; 0.209–1.001] | 0.123 / 0.113 / 0.165 | 0.31 [0.26–0.38; 0.08–0.41] | 0.60 [0.50–0.71; 0.24–0.80] | 0.29 [0.21–0.45; 0.15–0.55] | 0.185 [0.139–0.203; 0.104–0.275] | 0.148 [0.135–0.159; 0.115–0.253] | 0.196 [0.189–0.271; 0.138–0.319] |

| TA 20%, `GMAX` 9000 | | force CV (%) | their rate (spikes/s) | CoV | CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. |
|---|---|---|---|---|---|---|---|
| d 2.25%, b 5.625% | seeds 1–3 | 2.45 [2.24–2.53] | 16.5 [16.4–17.2] | 0.147 [0.136–0.150] | 0.151 [0.141–0.152] | 0.15 [0.14–0.15] | 0.47 [0.47–0.49] |
| d 2.5%, b 6.25% | seeds 1–3 | 2.68 [2.58–2.70] | 16.6 [16.4–17.1] | 0.146 [0.137–0.151] | 0.197 [0.187–0.202] | 0.18 [0.18–0.20] | 0.54 [0.52–0.54] |
| people | | 1.36 [1.30–2.00; 1.16–2.57] | 11.2 [11.2–11.6; 10.4–13.3] | 0.170 [0.155–0.188; 0.134–0.225] | 0.62 [0.44–0.69; 0.155–0.76] | 0.32 [0.13–0.38; 0.06–0.55] | EEG 0.09 [0.02–0.15; 0.02–0.25] |

- **In the triceps surae the point of the rule does not hold in the other seeds.** At d = 7%, seeds
  2 and 3 give a coherence between the GM and the GL of 0.128 and 0.124, below the lowest person
  (0.138); their other nine measures are inside the range of people.
- **At d = 8% both edges fail.** That coherence is still below the lowest person in seeds 2 and 3
  (0.134 and 0.117), and in seed 1 the torque SD, 1.042% MVC, is above the most variable person
  (1.001). In that seed every other measure is inside the people's quartiles but the SOL–GL pair,
  between the third quartile and the highest person.
- **In the TA the window is empty in every seed.** At d = 2.25% with b = 5.625%, the coherence from
  1 to 5 Hz is 0.141 to 0.152, below the lowest person (0.155), while the force CV is inside the
  range. At d = 2.5% with b = 6.25%, the coherence is inside the range (0.187 to 0.202) and the
  force CV above every person (2.58 to 2.70%, against 2.57).
- **At 0.025 ms** (seed 1, triceps surae, d = 7%) the coherences move by 0.025 at most, the ISI CV
  by 0.009 and the torque SD by 0.010% MVC.
- **The rates stay above every person** in the soleus (11.5 to 11.7 spikes/s, against 10.3 at most)
  and in the TA (16.4 to 17.2, against 13.3), with every noise here.

### 40.4 The answer

- **A weaker noise gives a part of each together only at the edges of the range of people, and not
  in every seed:** an irregularity near or below the people's median, a coherence within each muscle
  at or below their first quartile, and a force above their third quartile, at 0.77 to 0.92% MVC
  against 1.00 in the most variable person.
- **No point holds in every seed.** In the triceps surae one of the ten measures leaves the range in
  two seeds of three: the coherence between the GM and the GL, or with a deeper slow input the
  force. In the TA the coherence of the lowest person comes with a force CV above every person.
- **That the force runs out first is a hypothesis, not tested here:** without the noise the force
  for a coherence is already 2.4 to 3.2 times that of people (section 38.6), and the noise raises it
  (section 39.5).
- **No clone.** Since no point holds in every seed, the other levels of section 38.5 were not run.

**What this does not say.**

- One form of the noise was varied: 125 inputs/s, with its `GMAX`. A slower train with larger
  synapses, or a faster one with smaller ones, was not tried at the level.
- Only the levels of the clones. Three seeds for the rows of section 40.3, one for the scans.
- The share of the slow input common to the three muscles (c = 0.5, section 38.4) and other commands
  were not tried with the noise. The measure that fails in the triceps surae is a coherence between
  two muscles, which a larger share might raise; that is untested.
- No default, no public scenario and no clone changes.
