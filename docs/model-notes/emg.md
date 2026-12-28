# The surface EMG: spectrum, synchrony, crosstalk and decomposition

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- With the default MUAP, the median frequency of the EMG is 42 to 120 Hz above that of people. With the
  MUAP keys of the ReMoto_AIDP scenarios, the soleus and the lateral gastrocnemius come into their spread
  (section 21).
- The order of the muscles does not reproduce with one MUAP for the four: the tibialis anterior, the
  lowest in people, is among the highest. A longer MUAP in it alone gives their order (sections 21 and
  21.1).
- The units of the soleus fire together more often than those of people, because a spike of the tract
  reaches all its motoneurons at the same instant. The option `tractSynapticDelay` spreads it
  (sections 21.2 and 21.4).
- In the calibrated profile the surface MUAPs of a weak contraction have the size of those of people, but
  the EMG of the soleus and the medial gastrocnemius is 2.6 to 6.8 times too large. With the default MUAP
  the amplitude of that EMG is inside the range of people (section 21.6).
- By default the EMG of a muscle has none of the others in it; `emgCrosstalk` adds it (section 32).
- The decomposition of pyremoto finds 92% of the units that MUedit found and people edited (section
  33). On an EMG made from known discharges, the units it finds are few and near the surface, and most
  of their trains are right (sections 34 and 36).

**What it changes for who uses the model**

- Do not compare the spectrum of the EMG with that of people with the default MUAP: start from a
  calibrated clone (A16 to A18 in the triceps surae).
- Do not read the EMG of a contraction in µV from the calibrated profile: use it normalised, or in
  % of the maximal M wave (section 21.6).
- The EMG of the engine is one channel per muscle. For a grid of electrodes, use `pyremoto.hdemg` on a
  finished run (section 36) or the bridge to MyoGen (section 34).
- Of the units a decomposition keeps, some are false, more with more noise. The units it finds are not
  a sample of the pool (section 36).

## 21. The spectrum of the EMG and the surface MUAPs of the four muscles of the ankle

**What is compared (issue #97).** De Freitas and Kohn (2024, PLOS ONE 19(4):e0302632; data and code
OSF MXTQG, CC BY 4.0, `datasets/defreitas2024.md`) recorded the surface EMG of the soleus (SO), the
medial and the lateral gastrocnemius (MG, LG) and the tibialis anterior (TA) of 20 people in
isometric contractions of 30 s at 5, 10 and 20% MVC, and decomposed the surface MUAPs of two of the
muscles of each, so 10 people per muscle (SO 101, MG 75, LG 69, TA 49). They give the median
frequency (MDF) of the EMG by muscle and level, and the MDF and the duration of the MUAPs. In people
the TA has the lowest MDF of the four at every level, 96.5 to 99.8 Hz against 120.3 to 141.1 Hz, and
the longest MUAPs.

**The levels of this section are in % of the torque at 250 spikes/s**, 18.97 N·m in the tibialis anterior and
180.7 N·m in the triceps surae, 0.37 and 0.52 of what the whole pools give (issue #200). Section 46.3, in
[Muscle and torque](muscle-and-torque.md), gives the level they really were at, and section 46.4 the
comparison made again at the level of people. The example below now has the calibration of the engine of 4.12.0, and
gives the last tables of section 46.4 (issue #229); those of this section need an engine until 4.11.0 and the example of that release.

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
- **ReMoto**, the public scenarios A11 and A12 (`legacy-trapezoid-ta` and
  `legacy-trapezoid-triceps`) with the rate of the tract held constant for 12 s at the value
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
  four muscles); the MUAP keys of the ReMoto_AIDP scenarios in the four muscles (issue #82: the
  `AMP_EMG` and `DUR_EMG` of the soleus of `legacy-position-task`, a thickness of 18.4 mm and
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

| muscle | level | people | default MUAP | ReMoto_AIDP MUAP | ReMoto_AIDP, TA × 1.2 | ReMoto_AIDP, TA × 1.4 |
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

| muscle | people: MDF | people: duration (by hand) | default MUAP | ReMoto_AIDP MUAP | ReMoto_AIDP, TA × 1.2 | ReMoto_AIDP, TA × 1.4 |
|---|---|---|---|---|---|---|
| SO | 147.6 ± 45.6 | 10.5 ± 3.0 (14.4) | 190.0 ± 32.5; 6.5 ± 0.3 | 124.5 ± 19.1; 10.1 ± 0.4 | | |
| MG | 139.5 ± 43.0 | 10.4 ± 3.5 (14.0) | 165.4 ± 58.4; 8.2 ± 1.4 | 114.5 ± 29.4; 12.4 ± 2.3 | | |
| LG | 140.9 ± 50.8 | 11.3 ± 4.4 (14.8) | 229.5 ± 10.4; 6.5 ± 0.4 | 146.4 ± 18.0; 9.7 ± 1.2 | | |
| TA | 102.7 ± 17.6 | 12.9 ± 3.3 (17.0) | 204.2 ± 28.4; 7.4 ± 1.0 | 122.6 ± 13.7; 11.1 ± 1.7 | 104.8 ± 11.5; 13.3 ± 2.1 | 91.6 ± 10.2; 15.6 ± 2.4 |

**With the default MUAP, the MDF of ReMoto is 42 to 120 Hz above that of the people**, in every
muscle and level, and its MUAPs last 6.5 to 8.2 ms at 5% of the peak, against 10.4 to 12.9 ms.

**With the MUAP keys of the ReMoto_AIDP scenarios, the soleus and the lateral gastrocnemius come into
the spread of the people.** The soleus is 8.5 Hz below to 5.6 Hz above the mean of the people (whose
standard deviation is 19 to 23 Hz) and its MUAPs last 10.1 ms, against 10.5; the lateral
gastrocnemius is 1.1 Hz below to 16.1 Hz above. The medial gastrocnemius is 11.2 to 25.3 Hz above,
at 10% beyond one standard deviation of the people. This is the MUAP with which the soleus of the
ReMoto_AIDP scenarios reproduces the MDF of Cardoso de Oliveira et al. (2022, the validity matrix).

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
lowest MDF with both MUAPs (7 to 32 Hz below the other three with that of the ReMoto_AIDP scenarios,
25 to 48 Hz with the default). The positions, fixed by the configuration and different in each
muscle, may also differ in how close the active units lie to the electrode. Section 21.1 tests both:
it is the number of active units, through their shared firing, not the positions.
Nor was the conduction velocity of the muscle fibres: the MUAP of ReMoto is a Hermite–Rodriguez
curve that does not propagate, so its duration stands for the velocity and the length of the
fibres together, and a longer MUAP of the TA in people may come from either.

**The MUAPs compare two different samples.** Those of the study are the units a decomposition
found, which favours the large units near the electrode; those of ReMoto are the two stored units
of each muscle, at their positions. In people the MDF of the MUAPs is above that of the EMG (147.6
against 120.3 to 130.3 Hz in the soleus); in ReMoto, with the MUAP of the ReMoto_AIDP scenarios, it is
close to it in the soleus (124.5) and below it in the TA (122.6 against 140.2 to 153.5).

**The processing moves the MDF of ReMoto less than the gaps above.** Without the notches it is 0.4
to 12.3 Hz higher (they take out power at 60 Hz and its odd harmonics, in the data as in ReMoto);
with a band-pass of order 2 instead of 4, 0.9 Hz lower to 1.0 Hz higher. No default of the model
was changed.

### 21.1 Why the TA starts above the soleus: the number of active units, not the positions

**The question (issue #149).** With the same MUAP in the four muscles the EMG of the TA is 17 to 32
Hz above that of the soleus (above), and two causes were left untested: the number of active units
and the positions of the units in the section of the muscle. Both were tested with the MUAP keys of
the ReMoto_AIDP scenarios and the scenarios, levels, window and processing above, engine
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
- *Positions drawn in each seed* (`muDistribution` 2, as the ReMoto_AIDP scenarios do: a circle the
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
  28.0). So the 11 to 25 Hz by which the MG exceeds the people with the MUAP of the ReMoto_AIDP
  scenarios come from its preset points, not from its MUAP. In people the MUAPs of the MG and the
  soleus last the same (10.4 and 10.5 ms at 5% of the peak) and have nearly the same MDF (139.5 and
  147.6 Hz): they give no factor for the MG.

**What it means for the soleus.** The soleus comes into the spread of the people with the MUAP of
the ReMoto_AIDP scenarios with 21.6 to 31.8 Hz that the shared firing takes off. At 20 to 200 Hz that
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
| ReMoto_AIDP, the orders drawn (the runs) | 142.1 ± 7.1 | 151.7 ± 11.7 |
| ReMoto_AIDP, all of the first order | 117.9 ± 1.4 | 125.5 ± 7.5 |
| ReMoto_AIDP, all of the second order | 163.2 ± 2.9 | 180.4 ± 13.4 |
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
- **The `DUR_EMG` of the TA is 1.4 times that of the ReMoto_AIDP scenarios.** The source is the ratio
  of τ between the MUAPs of the TA and of the triceps surae in people, 1.42 (above): τ is what
  `DUR_EMG` multiplies.
- **The row of the TA stays a fit, not a validation**: the factor comes from the MUAPs of the same
  study as the EMG. What it leaves: the EMG of the TA 5.8 to 13.8 Hz above the means of the people,
  within one standard deviation, and a MUAP 1.45 times as long as that of the triceps surae at 5% of
  the peak, against 1.20.
- **The medial gastrocnemius gets no factor here**: its excess comes from its preset points (above).
  Whether the clones draw the positions is left to the batch of issue #152.
- **No clone then; version 2 of the profile of the ankle has it** (issue #202, section 37.9). The clone of A11 was
  to go into the batch of calibrated clones of issue #152,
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
  ReMoto_AIDP scenarios, 5, 10 and 20% MVC, seeds 1 to 5, step 0.05 ms), the spikes at the muscle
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
  people do not show.** Without it, the soleus with the MUAP keys of the ReMoto_AIDP scenarios is 17 to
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
  the MUAP keys of the ReMoto_AIDP scenarios the cross terms take 3.4 and 5.2 Hz from the TA at 5 and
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

**What was read against the sources** (issue #238, 2026-12-27). The shapes of the MUAP, its attenuation and widening with the distance, the two
filters and the sum are those of Cisi (2007, equations 31 to 39). The exponential attenuation is a proposal of that thesis: in Hermens et al.
(1992) the amplitude falls as a power of the distance. Three things to know:

- **The white noise of `emg-<muscle>` was smaller than `noiseEMG` says, up to the engine `hfv1`** (issue #241). It was uniform from 0 to `noiseEMG` times
  the mean of |EMG|, as in the original program, so most of it was a constant level that the filter removes. *Corrected on 2026-12-28, engine `wno1`,
  in every scenario:* it is uniform from −2 to 2 times that value, with zero mean, and its mean absolute value is `noiseEMG` times the mean of |EMG|.
  After the filter it is four times what it was (0.210 against 0.052 of the mean of |EMG|, at 0.7). The raw EMG has no noise.
- **The public scenarios say 0.175, and not 0.7** (the maintainer, 2026-12-28). A quarter of the ratio, with the noise of now, leaves after the filter the noise
  of before: with the same draws the two differ by a constant, of which the filter leaves 0.8%. So the filtered EMG of the public scenarios is that of before after the first
  milliseconds of a run, and the measures taken from it stand.
  - Measured in the soleus of `h-reflex-m-wave`, whose EMG has a peak of 4.0 mV: the two differ by up to 0.20 mV in the first 5 ms, 0.047 from 5 to 10 ms, 0.0084 from
    10 to 20 ms, and after that by a constant 0.0018 mV, which no peak-to-peak value sees. In 2 s of `legacy-soleus-contraction`, with a peak of 0.13 mV, by 0.0045 mV in the first 5 ms and a constant 0.00004 after 20 ms. The curve of the H reflex and
    the M wave of the guides, with three seeds and six intensities, moves by 0.01 mV at most.
  - A scenario of one's own, or one exported from the original database, that says 0.7 now has the noise that it asks for, four times that of before.
  - With 0.7, a large H reflex puts noise in the window of an M wave that does not exist, because the noise follows the mean of |EMG| of the whole run: in
    `h-reflex-m-wave` at 8 mA, with no motor axon firing, 0.69 mV from peak to peak, against 0.18 with 0.175. To find the threshold of a wave use `emg-raw-<muscle>`.
  - Neither ratio was compared with recordings of people.
- **The linear distribution of the units** (`muDistribution` 3) ends at the thickness of the muscle, and not at the thickness plus the skin,
  as the random one does. No public scenario uses it.
- **A type with one unit** (issue #242) took the first value of each of its ranges, and the thesis gives it the mean. *Corrected on 2026-12-28, engine
  `one1`:* it has the middle of each range. It happens in the lateral
  gastrocnemius of `legacy-identification-soleus` and `legacy-identification-soleus-renshaw`, which study the soleus.

### 21.4 Where the narrow peak comes from: every synapse of a fibre at the same instant

**The peak of ReMoto is narrow because a spike of a fibre of the tract reaches every motoneuron it
contacts at the same instant, 0.3 ms after it fires, through a conductance that falls with a τ of
0.4 ms. Drawing the delay of each of those synapses, uniform from 0 to 5 or 10 ms, widens the peak
to that of people at 5% MVC, with the same units, rates and torque, and raises the MDF of the
soleus by 6 to 29 Hz; a slower conductance widens it as well, but the same command then recruits
fewer units.** (Issue #166.)

**What A12 gives the motoneurons.** In the runs of section 21 (A12, `legacy-trapezoid-triceps`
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
motoneurons: `legacy-full-model` (synapses at 0.3 ms with those of the group II interneurons at 5 ms,
4.3 in the TA) and `legacy-postural-control` (0.3 and 5 ms). A group whose delays the option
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
tracts (0.3 ms): `legacy-full-model` and `legacy-postural-control`. In the second the group II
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
(its test, `SynapseQueuePerDelayTest`, is in the history). It came first as an option of the scenario,
`synapseQueueOrder` (`sqo1`, never released), to measure it. Since engine `evt1` (issue #219, section 2.3) each pulse
starts at its own instant, every group takes its spikes in the order of their arrival, and there is one queue again.
- **A single queue by arrival is not the same.** It was tried first, as the groups of section 21.4
  have it. Interneurons fire at instants interpolated within the step, and their spikes are
  delivered in the order of the neurons, so a later spike can stand first in the queue. Ordered by
  arrival, the sums of a group change order even with one delay.
- **Made the default in a copy of the repository**, the single queue changed the 40 ms references
  of five public scenarios: the two above, and `legacy-h-reflex-conditioned`,
  `legacy-recurrent-inhibition` and `legacy-identification-soleus-renshaw`, which have one delay per group. The
  queue per delay changed only the two (PublicScenariosTest), and so does `sqo2`; their references
  at 40 ms and at full duration were remade. At their full durations the other 82 stay the same by
  construction, since a group with one delay runs the code of the original.

**The effect.** Each scenario with the queue of the original and with the queue per delay (the option
`"fired"` and `"arrival"`), seeds 1 to 3, step 0.05 ms, Intel i5-10210U, Java 25.0.2:
- `legacy-postural-control` at 3 of its 12 s (the body passes −5° at about 1.7 s), on engine
  `…-tsw1-mfo1-fdp1-tsd1-sqo1`. The `tsw2` of issue #171 and the `nsw1` of issue #168 do not touch
  it (its references did not change with them), and its reference at 40 ms with `"arrival"` is the
  one of `sqo2`.
- `legacy-full-model` at its 2 s, twice: on that engine, and again on `…-tsd1-sqo1-nsw1`, since
  `nsw1` gave each Renshaw cell its own spontaneous firing and changed the scenario (section 11.1).

Changes from the queue of the original to the queue per delay, over the three seeds:

| | `legacy-full-model`, before `nsw1` | `legacy-full-model`, on `nsw1` | `legacy-postural-control` |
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

- **In `legacy-postural-control` every seed goes the same way**, beyond the spread of the seeds
  (the fall at 1694 to 1701 ms with the queue of the original). Where the group II interneurons
  fire, the fix takes away a synchrony that the defect made: spikes through 0.3 ms that wait for a
  spike of an interneuron start together with it, and their conductances add up at one instant.
- **In `legacy-full-model` the direction went away with `nsw1`.** Before it, 1945 of the 2007 spikes of
  the soleus (seed 1) came in the first 200 ms, with the burst of the group II interneurons of the
  extensors (1404 of their 1435 spikes), and the fix took 8 to 16% of the spikes of the soleus. On
  `nsw1`, with the Renshaw cells at half their former rate, the spikes of the soleus in the first
  200 ms change −6.7 to +5.5%, the group II interneurons of the extensors fire as many
  (1388–1409 → 1390–1426), and every change stays within the spread of the seeds (the soleus 2285 to
  2442 spikes, the fall at 1716 to 1798 ms). Why the direction went away is not tested.
- **The TA of `legacy-full-model`** did not move before `nsw1`, although its group II interneurons fire
  (830 spikes in seed 1); on `nsw1` its spikes change −12 to +9%. In
  `legacy-postural-control`, the TA, with its interneurons off, changes only through the
  movement of the body.
- **The reflex at 1 s.** The M waves are the same. The units of the soleus that fire 20 to 60 ms
  after the pulse change in both directions between seeds, before `nsw1` and on it: the reflex of
  this scenario varies with the seed, with or without the fix.
- **No validated row moves.** Neither scenario reproduces a measurement of people:
  `legacy-full-model` shows every element of the model, with rates chosen for that, and
  `legacy-postural-control` is one trial of the example of projectFR. No row of the matrix of
  validity uses them.

**The authors' choice** (section 3 of the CONSTITUTION; 21/12/2026). The queue per delay became the
engine's, as a correction (`sqo2`), and the option went away. The references of the two scenarios at
40 ms and at full duration were remade; the other 82 are identical.

### 21.6 The amplitude of the surface MUAP of the triceps surae, and the EMG of a weak contraction (issue #217)

**In the calibrated profile the first units of the triceps surae are not too small at the skin: of the units that fire at 5% MVC, half
have a surface MUAP as large as those decomposed in people, with the same median. What is too large is the EMG of a weak contraction,
2.6 to 6.8 times the median of people in the soleus and the medial gastrocnemius. No set of amplitudes gives that EMG together with the
maximal M wave, so the profile and the scenarios keep their amplitudes.** (Engine of release 4.13.0, version 3 of the profile, seeds 1 to 5.)

**What was asked.** In the scenarios without the profile the amplitude of the MUAP of the S units of the soleus goes from 0.003 to 0.19 mV
before the attenuation, against 0.105 to 0.125 mV in Table 3 of Cisi and Kohn (2008). The issue counted, among the first 80 units of the
soleus, four with more than 10 µV at the skin, and proposed to choose the range of amplitudes against people.

**The people.** De Freitas and Kohn (2024), the published files of section 21. The surface MUAPs are averages of at least 100 windows of the
EMG, recorded with two electrodes of 1 cm, 2 cm apart, and filtered from 20 to 1000 Hz. The contractions were "minimal" or "weak": the
article gives no level and no recruitment threshold, and it kept only the MUAPs that stood out of the baseline. The EMG is of 30 s at 5, 10
and 20% MVC, with the same electrodes. **No source was found with the amplitude of the surface MUAP against the recruitment threshold in
these muscles.** The unit of the files is not declared. They are read here as volts at the electrode: divided by the gain that each file
gives, they are 0.2 to 0.4 V, the range of a converter.

| | soleus | medial gastrocnemius | lateral gastrocnemius |
|---|---|---|---|
| surface MUAPs (people) | 101 (10) | 75 (10) | 69 (10) |
| MUAPs of one person, median (range) | 9 (4–23) | 9 (3–11) | 6 (3–13) |
| peak to peak, median (µV) | 21.6 | 35.4 | 24.0 |
| 10th to 90th percentile (µV) | 9.3 to 43.9 | 11.4 to 115.9 | 10.2 to 89.5 |
| smallest and largest (µV) | 3.9 and 95.2 | 4.9 and 205.4 | 6.6 and 149.9 |
| RMS of the EMG at 5% MVC, median (range) (µV) | 8.9 (3.0–26.7) | 3.2 (1.7–19.4) | 2.7 (1.4–29.2) |
| at 10% MVC | 14.4 (4.2–43.3) | 5.7 (3.5–23.4) | 4.3 (1.2–38.5) |
| at 20% MVC | 27.1 (10.0–80.8) | 22.1 (3.6–52.6) | 8.3 (2.5–61.0) |
| RMS at 20% over that at 5%, by person | 2.82 (1.99–5.92) | 4.18 (1.41–21.3) | 2.68 (1.35–7.10) |

**The sets.** Only the MUAP of the soleus and the two gastrocnemii changes, on version 3 of the profile. The amplitudes are `AMP_EMG1` to
`AMP_EMG2`, in mV before the attenuation, from the first to the last unit of each type.

| set | S | FR | FF | curves, durations and thickness |
|---|---|---|---|---|
| `profile`, that of the profile | 0.01 to 0.61 | 0.61 to 0.81 | 0.81 to 1.0 | those of ReMoto_AIDP (issue #82) |
| `original`, that of the scenarios without the profile | 0.003 to 0.19 (SOL); 0.0015 to 0.17 (MG, LG) | 0.19 to 0.25; 0.17 to 0.19 | 0.25 to 0.30; 0.19 to 0.215 | those of configuration 24 |
| `2008`, Table 3 of Cisi and Kohn (2008) | 0.105 to 0.125 | 0.125 to 0.30 | 0.30 to 0.50 | those of configuration 24 |
| `profile-2008` | as `2008` | | | those of ReMoto_AIDP |
| `profile-original` | as `original` | | | those of ReMoto_AIDP |

**The measures, and the criterion, written before the runs.**

- *The surface MUAP of a unit:* the curve of the engine with what the engine gives the unit (its amplitude, its time constant, the attenuation
  and the widening of its place), through the filter of the people, peak to peak. A run stores the MUAP of two units of each type only, so
  `MuapSurveyTest` writes those values for every unit.
- *A unit is active* when it fires 10 times or more from 2 to 12 s of a constant command. It is *visible* when its surface MUAP is at least
  the 10th percentile of those of people in its muscle (9.3, 11.4 and 10.2 µV).
- *Lines, at the median of the seeds:* at 5% MVC, as many visible units as the MUAPs of the median person, and their median inside the 10th to
  90th percentile of people; the RMS of the EMG at 5, 10 and 20% MVC inside the range of the 20 people, and its ratio from 5 to 20% inside the
  range of their ratios. That is 18 lines.
- *The other end, which a set may not lose* (the rule of section 37.11): the maximal M wave of the soleus, and the median frequency of the EMG
  of the soleus and the lateral gastrocnemius at the three levels, with the ranges of section 37.9. Seven lines, all inside in version 3.
- *The choice:* the set with the most of the 18 lines inside among those that keep the seven.

The contractions at 0.7 and 2% MVC were added after those at 5% were seen, because the article does not give the level of its MUAPs. The amplitude of the MUAP enters no
discharge: the spikes are the same in the five sets, which the runs confirm.

**To replicate it:** `python/examples/muap_amplitude.py` (`scenarios`, then `MuapSurveyTest` with the two properties it prints, then `run`,
`people --defreitas DIR` and `report`). The 110 runs take about 1 h 40 min on a desktop of 12 threads.

| nominal level | tract (spikes/s) | torque, % of the 111.1 N·m of section 37.10 | active units: SOL | MG | LG |
|---|---|---|---|---|---|
| 1 | 11.0 | 0.69 (0.65–0.74) | 114 (113–119) | 44 (41–46) | 19 (17–21) |
| 2 | 13.0 | 2.05 (1.94–2.07) | 200 (194–203) | 75 (74–78) | 32 (31–34) |
| 5 | 15.855 | 4.90 (4.81–5.00) | 302 (300–307) | 116 (113–117) | 50 (49–51) |
| 10 | 19.657 | 9.84 (9.64–9.85) | 419 (415–421) | 158 (154–160) | 67 (65–70) |
| 20 | 26.155 | 19.6 (19.4–19.9) | 577 (572–579) | 219 (212–220) | 94 (92–95) |

Visible units of the soleus, the medial and the lateral gastrocnemius, median of the seeds; the last column is the median surface MUAP of the visible units at 5% MVC (µV):

| set | 0.7% MVC | 2% | 5% | 10% | 20% | median at 5% |
|---|---|---|---|---|---|---|
| people, MUAPs of one person | 9; 9; 6 | | | | | 21.6; 35.4; 24.0 |
| `profile` | 30; 9; 2 | 74; 28; 8 | 148; 54; 24 | 242; 86; 38 | 390; 140; 64 | 21.6; 25.5; 23.9 |
| `original` | 15; 1; 1 | 42; 9; 5 | 85; 27; 13 | 153; 45; 25 | 260; 77; 40 | 15.5; 21.7; 14.7 |
| `2008` | 78; 22; 7 | 132; 44; 14 | 202; 71; 28 | 280; 96; 41 | 385; 131; 58 | 23.3; 28.3; 26.7 |
| `profile-2008` | 61; 17; 7 | 101; 34; 13 | 152; 54; 23 | 209; 72; 35 | 291; 94; 47 | 18.2; 20.7; 17.5 |
| `profile-original` | 4; 0; 0 | 21; 4; 1 | 43; 15; 2 | 88; 29; 11 | 172; 50; 21 | 14.1; 18.9; 22.6 |

The RMS of the EMG (µV), median of the seeds; an asterisk marks a value outside the range of the people:

| set | SOL 5% | 10% | 20% | MG 5% | 10% | 20% | LG 5% | 10% | 20% | 20% over 5%: SOL; MG; LG |
|---|---|---|---|---|---|---|---|---|---|---|
| people, range | 3.0–26.7 | 4.2–43.3 | 10.0–80.8 | 1.7–19.4 | 3.5–23.4 | 3.6–52.6 | 1.4–29.2 | 1.2–38.5 | 2.5–61.0 | 1.99–5.92; 1.41–21.3; 1.35–7.10 |
| `profile` | 31.7 * | 55.4 * | 99.6 * | 22.0 * | 35.8 * | 56.7 * | 12.0 | 20.9 | 36.5 | 3.06; 2.71; 3.05 |
| `original` | 13.8 | 23.1 | 42.1 | 8.2 | 13.5 | 22.0 | 4.5 | 8.3 | 13.9 | 3.11; 2.72; 3.06 |
| `2008` | 38.6 * | 49.5 * | 66.2 | 22.6 * | 29.5 * | 38.3 | 12.8 | 17.1 | 22.9 | 1.73 *; 1.72; 1.79 |
| `profile-2008` | 27.8 * | 36.8 | 48.8 | 16.7 | 22.2 | 27.6 | 9.6 | 12.5 | 16.9 | 1.73 *; 1.69; 1.75 |
| `profile-original` | 9.9 | 17.2 | 31.0 | 6.0 | 9.8 | 15.6 | 3.3 | 5.7 | 10.1 | 3.07; 2.73; 3.09 |

The other end: the maximal M wave of the soleus (mV) and the median frequency of the EMG (Hz), median of the seeds (range):

| set | M wave | SOL 5% | 10% | 20% | LG 5% | 10% | 20% |
|---|---|---|---|---|---|---|---|
| people | 7.6–16.9 | 102.8–140.0 | 99.1–141.5 | 107.3–153.3 | 110.5–156.5 | 110.2–162.0 | 105.6–176.6 |
| `profile` | 14.6 (12.3–16.1) | 136 | 133 | 128 | 148 | 143 | 151 |
| `original` | 7.61 (7.58–7.65) | 200 * | 202 * | 188 * | 210 * | 213 * | 221 * |
| `2008` | 8.24 (8.16–8.24) | 199 * | 197 * | 186 * | 216 * | 214 * | 216 * |
| `profile-2008` | 5.06 (4.41–5.67) * | 135 | 129 | 126 | 143 | 144 | 145 |
| `profile-original` | 4.53 (3.83–4.99) * | 136 | 133 | 128 | 148 | 143 | 152 |

| set | of the 18 lines, inside | of the 7 of the other end, kept |
|---|---|---|
| `profile` | 12 | 7 |
| `original` | 18 | 1 |
| `2008` | 13 | 1 |
| `profile-2008` | 16 | 6 |
| `profile-original` | 17 | 6 |

- **The first units of the profile are seen.** At 0.7% MVC the soleus has 30 visible units and the medial gastrocnemius 9, as many as the
  MUAPs of the median person or more; at 5% MVC half of the active units of each muscle are visible. Only the lateral gastrocnemius at 0.7% MVC
  has fewer than any person (2, against 3 to 13).
- **Those that are seen have the size of those of people.** At 5% MVC their median is 21.6, 25.5 and 23.9 µV, against 21.6, 35.4 and 24.0.
- **With the original MUAP they are fewer, and about as many as a person has from 2% MVC on:** 42, 9 and 5, against 9, 9 and 6 in the median
  person. The count of the issue holds: 5 of the first 80 S units of the soleus reach 9.3 µV. But 114 units fire at 0.7% MVC, and 15 of them
  are visible; at 5% MVC, 85, 27 and 13. Their median, 15.5, 21.7 and 14.7 µV, is inside the 10th to 90th percentile of people.
- **The EMG of the profile is too large in the soleus and the medial gastrocnemius:** 3.6 to 3.8 times the median of people in the soleus and
  2.6 to 6.8 times in the medial gastrocnemius, above every person at the three levels. The lateral gastrocnemius is inside. With the
  original MUAP the nine values are inside.
- **The EMG grows with the force as in people when the amplitude grows along the S type.** From 5 to 20% MVC it grows 2.7 to 3.1 times with the
  amplitudes of the profile and with the original ones, against 2.7 to 4.2 in the median person. With those of 2008, almost the same for
  every S unit, it grows 1.7 times, less than in any of the 20 people in the soleus.
- **Why the EMG is too large with MUAPs of the right size was not tested.** It would follow from too many units firing at a given force: in
  the model the units are recruited early (section 15), and 302 of the 900 of the soleus fire at 5% MVC. People give no count to compare.
- **The amplitudes alone move the two ends together.** Smaller amplitudes on the curves of the profile bring the EMG inside and take the
  maximal M wave to 4.5 to 5.1 mV, below the quartiles of people. The original curves keep the M wave at the lower quartile and leave the
  median frequency 33 to 60 Hz above the ranges of people, as section 21 found.

**What is decided.**

- **The profile keeps the amplitudes of ReMoto_AIDP, and version 4 takes them** (section 37.11). It is the only set that keeps the seven lines
  of the other end.
- **The scenarios without the profile keep theirs.** The issue recommended those of 2008 unless the measure contradicted them, and it does:
  with them the EMG of the soleus and the medial gastrocnemius leaves the range of people at 5 and 10% MVC and grows too little, and the
  median frequency does not move. No scenario and no result changes.
- **Which use each set is good for.** The profile: the M wave, the reflexes in % of it, the spectrum, and the surface MUAPs of a weak
  contraction; not the amplitude of the EMG of a contraction in µV, which is 2.6 to 6.8 times too large in two of the three muscles. The
  original MUAP: the amplitude of the EMG of a weak contraction; not its spectrum. The amplitudes of 2008: neither.
- **These rows are a fit, not a prediction.** The durations of the MUAP of the tibialis anterior of the profile come from this same study,
  and the amplitudes were kept after being compared with it: in section 42.1 the source is now *tuned*.

**What this does not show.**

- The level of the MUAPs of people is not known, and a decomposition keeps the MUAPs it can see. The comparison says that the model has
  units of that size at 0.7 to 5% MVC, not that the amplitude follows the recruitment threshold as in people.
- An amplitude that grew more steeply with the order of recruitment than in any of these sets would lower the EMG of a weak contraction and
  keep the M wave. It was not tried: it would be a fit to these same data, without a source for the smallest unit.
- The EMG of the model has no noise. That of people has the noise of the recording, which is part of their lowest values at 5% MVC.
- The maximal M wave of the two gastrocnemii was not measured: their motoneurons are off in the scenario of the H reflex.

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
`emg-<muscle>`: uniform noise of zero mean and mean absolute value |EMG| × `noiseEMG`, from the generator of the noise of the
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

**The tests** (`EmgCrosstalkTest`; `legacy-h-reflex-m-wave` with the two gastrocnemii turned on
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
no file of MyoGen is in the repository: pyremoto neither imports it nor lists it among its dependencies
(a test checks both), and only the example `python/examples/myogen_hdemg.py` imports it, from an
environment where it was installed apart. Whoever distributes the two together distributes a work under
the AGPL. This is about the EMG: the equations of the continuous membrane of the motoneuron came from two
mechanisms of MyoGen, whose use the NER Lab authorized (issue #11; section 43).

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

**The accuracy.** A19 (`maximal-contraction-ta`) with its tract at the constant rate of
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
