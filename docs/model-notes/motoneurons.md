# The motoneurons: recruitment, rate coding and persistent currents

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- The units are recruited early: their median threshold is a fifth of the level of the
  contraction, against a third or more in people. How much of that comes from the decomposition is
  not known (section 15).
- In the tibialis anterior the units start at 6.7 to 7.3 Hz, against 9.9 to 16.8 Hz in people, and
  no change tried corrects it within the limits of the maximal rate (sections 15.1 and
  15.2). Those levels were a third of what they say: at the level of people the units of A11 start at 8.7 to
  10.2 Hz, but fire 4 to 20 Hz faster than theirs on the plateau (section 46.4).
- In the soleus and the medial gastrocnemius the rate rises too steeply with the force, and at the level of
  people the units of A12 fire 6 to 15 Hz faster than theirs. A stronger afterhyperpolarization, in the
  clone A22, lowers that slope, and no `gKQ` allows a second discharge 10 ms later (sections 15.3, 15.4 and 46.4).
- With `gammaCa` 0, the pulse membrane has no persistent current and no ΔF. In the tables the
  calcium current turns on far below the spike, and no `gammaCa` gives one (sections 17 and 17.1).
- With `persistentCalcium` `"sustained"` and `gammaCa` 0.30, ΔF is
  about 3 spikes/s, against 4.2 in young people, and the units come in and leave at the rates of people. No
  scenario has the two yet (section 17.2).
- The equations of the continuous membrane come from the MyoGen simulator; their
  constants have no known source (section 43). At 0.05 ms its spikes are within 0.04 ms of those of NEURON (section 43.2).
- The spike thresholds come from the cat; the rheobase is 1.6 to 1.8 times that of 2008 (section 43.1).

**What it changes for who uses the model**

- Do not read ΔF, or an effect of `persistentModulation`, from a scenario with `gammaCa` 0. To have the
  current, use `persistentCalcium` `"sustained"` (the public scenarios have it), `gammaCa` 0.30
  and a command from 0.
- For the rate coding of the triceps surae, start from A22, not A12.
- Compare rates with people only over units chosen by their criterion (section 15).
- A recruitment threshold in % of the maximum depends on the maximum: section 46, in
  [Muscle and torque](muscle-and-torque.md).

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

**On isolated motoneurons.** Units 1 and 600 of the soleus of `legacy-bistability` (the smallest
S and an S two thirds of the way up the pool), built by the factory of the engine with the seed of
the scenario, `gammaCa` 0.3 and step 0.05 ms, under the same triangular ramp of current in the soma,
0 to 30 nA and back in 10 s. ΔF is the paired-unit estimate of Gorassini et al. (2002,
doi:10.1152/jn.00024.2001): the rate of the control unit, unit 1, when unit 600 is recruited minus
its rate when unit 600 is derecruited, each rate the mean over the 500 ms around the instant. Engine
`jst1`; `PersistentModulationTest` checks the direction, not the values:

| factor | ΔF (spikes/s) | current at recruitment (nA) | current at derecruitment (nA) |
|---|---|---|---|
| 0 | 0.61 | 8.98 | 8.92 |
| 0.25 | −0.98 | 7.00 | 7.35 |
| 0.5 | 1.46 | 5.34 | 5.20 |
| 0.75 | 8.73 | 4.38 | 3.02 |
| 1 | not read | 3.80 | 0.92 |

- **Until 4.11.0 this table was measured without the persistent sodium.** The current was 1e8 times
  smaller than its density asks for (engine `nap1`, `PersistentSodiumTest`), so the factor scaled the
  calcium alone. The ΔF was then −0.21, 0.40, 0.44, 6.89 and 12.74 spikes/s, and the unit left at 3.58
  and 1.80 nA with the factor at 0.75 and 1. With the current back and the old step (engine `nap1`), it was −0.21,
  0.17, 2.55 and 11.20 up to 0.75.
- **From about 0.9 on, this ramp does not give a ΔF.** With the factor at 1 the unit leaves at 0.92 nA, 153 ms
  before the ramp ends, and the 500 ms of the mean rate go past the end. The control unit leaves in the same
  quarter of a second. At 1.5 there is no derecruitment to measure: the unit fires into the last 25 ms, with
  0.13 nA left. The hysteresis of the current still reads at 1: 3.80 nA in, 0.92 nA out.
- **Up to 0.25 there is no hysteresis**: the unit leaves at the current that brought it in or a little above, and ΔF is
  within one spike per second of zero. The persistent currents still lower the current that
  recruits it, from 8.98 to 7.00 nA: they add to the input before they hold the unit on.
- **From 0.5 on, the unit leaves at a lower current than the one that recruited it**, and ΔF grows,
  to 8.7 spikes/s at 0.75.
  - It grows evenly: at 0.7, 0.75 and 0.8 it is 6.9, 8.7 and 10.3. With the old step it was 9.9, 11.2 and 9.9.
  - It hardly depends on the step: at 0.0125 ms it is 1.5 and 9.2 at 0.5 and 0.75.
- The control unit is recruited 0.61 s before the test unit at 0 and 0.26 s before at 1, and it has
  the same factor. The analyses in people ask for a longer gap, so that the current of the control
  unit is already fully on when the test unit comes in; here part of what ΔF measures may be the
  current of unit 1 still growing. Since both units get the same current, the rate of unit 1 stands
  for the input as the method assumes.

**On the scenario.** `legacy-bistability` as stored (seed 17, 8 s at 0.05 ms, `gammaCa` 0.3, the
cyclic ramp of the descending command and its withdrawal at 4 s), with `"persistentModulation":
{"SOL": f}` added and nothing else, run by `remoto run` with engine `jst1` (2026-12-26). Counted on the spikes of the soma of the 900
motoneurons of the soleus (`disparos-soma-SOL`); the rate is the mean of the units with two spikes
or more in the window, and the force is the mean of `forca-SOL` over the last second:

| factor | firing at the first peak, 0.9 to 1.1 s | at the trough, 1.9 to 2.1 s | in the last second, 7 to 8 s | force, 7 to 8 s | last spike |
|---|---|---|---|---|---|
| 0.5 | 629, at 26.8 spikes/s | 0 | 0 | 0 N | 3.72 s |
| 0.75 | 798, at 32.9 spikes/s | 56, at 6.7 spikes/s | 0 | 0 N | 3.97 s |
| 1 (as stored) | 816, at 41.2 spikes/s | 551, at 19.7 spikes/s | 491, at 18.5 spikes/s | 924.3 N | 8 s |
| 1.5 | 831, at 55.5 spikes/s | 814, at 37.7 spikes/s | 814, at 36.8 spikes/s | 2960 N | 8 s |

- **The self-sustained discharge appears between 0.75 and 1**, at this `gammaCa`. At 0.75 the pool
  recruits 798 units at the peak, keeps 56 around the trough and none after the second cycle; at 1 it
  keeps 491 firing after the command is withdrawn, which is what the description of the scenario
  reports; at 1.5 it keeps almost all of them, at twice the rate, and the force of the soleus stays
  near 3 kN with the command withdrawn.
- **Until 4.11.0, without the persistent sodium, fewer units went on firing**: 307 at 1, at 15.4 spikes/s and with 346.5 N, and 804 at 1.5.
- **The isolated units already have hysteresis at 0.75** (ΔF 8.7 spikes/s above), and the pool still
  derecruits: hysteresis on a slow ramp is not yet firing at zero input. In the pool the input is
  not a current in the soma but the 100 Poisson axons of the command, through synapses.
- **ΔF measured in the pool is not a good reading here.** On the first cycle, with unit 1 as the
  control and every unit recruited at least 250 ms after it and derecruited at least 250 ms before
  it and before 1.95 s as a test unit, the median ΔF is −0.20 spikes/s at 0.5 (252 pairs), 0.35 at
  0.75 (270), 3.31 at 1 (106; 3.31 to 4.31 over seeds 17 to 19) and 2.61 at 1.5 (12). In 4.11.0 the same calculation gives 1.39 at 1 (205 pairs). The ramp rises and falls in 1 s each, where the
  studies in people use ramps of several seconds, and the Poisson command makes the rate of the
  control unit noisy. At 1.5 only 12 units derecruit before the trough; that these are the ones with
  the least persistent current, and that this is why the median falls, is a hypothesis not tested.

## 15. Recruitment thresholds and rate coding in a trapezoidal contraction

**What is compared (issue #94), the first step of the calibration from the bottom up of issue
#103.** In a contraction whose force rises, holds and falls, a decomposition of high-density EMG
gives, for each unit it finds, the force at its first spike on the rise (its recruitment threshold),
its rate over its first three intervals (the rate at recruitment), its mean rate on the plateau and
the slope of its rate against the force on the rise. ReMoto gives the same for every unit that
fires, measured with the same functions (`trapezoid_phases` and `recruitment` of pyremoto; a unit
whose first spike falls on the plateau has no threshold and is counted apart).

**The levels of this section are in % of the torque at 250 spikes/s**, 18.97 N·m in the tibialis anterior and
180.7 N·m in the triceps surae, 0.37 and 0.52 of what the whole pools give (issue #200). Section 46.3, in
[Muscle and torque](muscle-and-torque.md), gives the level they really were at, and section 46.4 the
comparison made again at the level of people.

- **The people**, three public datasets: Caillet et al. (2023, `datasets/caillet2023.md`), the
  tibialis anterior at 30% (6 subjects) and 50% MVC (4); Avrillon et al. (2024,
  `datasets/avrillon2024.md`), the tibialis anterior of one subject from 10 to 80% MVC; Hug et al.
  (2021, `datasets/hug2021jap.md`, the raw files), the soleus and the medial and lateral
  gastrocnemius of 6 subjects at 10, 30 and 50% MVC, three contractions each. Ramps of 5% MVC/s in
  the tibialis anterior and of 5 s in the triceps surae; plateaus of 15 to 20 s (about 10 s at 70 and
  80%).
- **ReMoto**, the public scenarios A11 and A12 (`legacy-trapezoid-ta` and
  `legacy-trapezoid-triceps`) at 10, 30 and 50% of the maximal torque of the model, and the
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

**A comparison of rates needs the units chosen by the same criterion.** Studies of decomposed units keep those whose rate
lies in a range and whose intervals are regular. Watanabe, Batichotti and Duarte (2026, J Electromyogr Kinesiol 91:103219,
doi:10.1016/j.jelekin.2026.103219) show in a simulation, of 250 motor units at 20% MVC, that this choice can
reverse a result. It is another model, not ReMoto. With diabetic neuropathy:

| Units | Change of the mean rate with the neuropathy (spikes/s) |
|---|---|
| all that fire | +1.03 |
| all that meet the criterion: 5 to 15 spikes/s, CoV of the intervals up to 0.3 | −0.50 |
| 10 drawn from those, as in a study with high-density EMG | −0.48 |

The criterion does it, and not the size of the sample. So, to compare a rate of ReMoto with that of people, take from
ReMoto only the units that meet the criterion of that study. Section 26.3 does it. This section and section 46.4 do not: they
leave out the pauses, and take every unit with a threshold or those with the thresholds of the people. How much the
criterion would change their rates was not measured.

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

**The clone** `trapezoid-triceps` (A22) is A12 with the keys of A21 and six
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

### 15.4 One slow potassium conductance does not give the rate and the second discharge (issue #210)

**What is asked.** Two measures of people ask for opposite values of the `GMAX` of `gKQ` in the soleus. The rates of a contraction ask for six times that of
configuration 24, the value of the profile of the ankle (section 15.3). A second reflex 10 ms after a small first one (Bussel and Pierrot-Deseilligny, 1977) asks
for about half of it (section 45.2 of [Afferents and reflexes](afferents-and-reflexes.md)). The conductance is `GMAX·q²`, and one spike opens 35% of it. Issue
#210 asks whether a slower opening (`ALPHA`), with a larger `GMAX` to keep the rate, gives both; and whether the continuous membrane does. The answer to both is no.
Measured on the engine of release 4.13.0, with version 3 of the profile where the pool is run.

**One unit alone.** `SlowPotassiumSurveyTest` (`-Dremoto.gkq.alpha.survey=FILE`) builds the units 125, 275 and 325 of A11, the middle S, FR and FF units, as section
15.3 does, with the `ALPHA` and the `GMAX` of the three rows of `gKQ` scaled: `ALPHA` by 1, 1/2, 1/4, 1/8 and 1/16, `GMAX` by 0.5 to 32. The steady rate is read at 1.2,
2 and 3 times the rheobase. For the second discharge, a current pulse of 1 ms in the soma, 1.5 times the smallest that fires the unit at rest, is followed by a second
one: the table has the shortest interval, in steps of 0.5 ms, at which the unit fires again, for a second pulse of the same size and for one twice as large. With the
`ALPHA` of configuration 24:

| `GMAX` × | S unit: rate at 1.2, 2 and 3 × the rheobase (Hz) | shortest interval, same pulse; twice as large (ms) | FR unit: rate (Hz) | shortest interval (ms) | FF unit: rate (Hz) | shortest interval (ms) |
|---:|---|---|---|---|---|---|
| 0.5 | 21.0, 44.4, 76.8 | 16.0; 4.5 | 33.7, 81.0, 163.4 | 6.5; 4.5 | 51.8, 169.2, over 200 | 4.5; 4.5 |
| 1, configuration 24 | 17.2, 31.1, 45.5 | 29.0; 4.5 | 26.9, 52.6, 82.6 | 16.5; 4.5 | 39.1, 89.1, 169.5 | 9.0; 4.5 |
| 2 | 14.6, 23.9, 32.0 | 40.5; 15.5 | 22.4, 38.6, 53.9 | 25.0; 7.5 | 31.3, 59.2, 90.4 | 16.5; 4.5 |
| 4 | 12.6, 19.2, 24.4 | 51.5; 26.5 | 19.2, 30.3, 39.5 | 33.0; 15.5 | 26.1, 43.8, 60.2 | 23.5; 9.0 |
| 6, the profile up to version 3 | 11.7, 17.2, 21.4 | 58.0; 33.5 | 17.7, 26.8, 34.0 | 37.5; 20.5 | 23.7, 37.9, 49.9 | 27.5; 13.0 |
| 8 | 11.1, 16.1, 19.6 | 63.0; 38.0 | 16.7, 24.8, 30.9 | 41.0; 23.5 | 22.2, 34.5, 44.5 | 30.5; 16.0 |

An interval of 4.5 ms is the shortest that the pulse membrane allows after a spike, whatever the `gKQ`.

- **With the `gKQ` of the profile the S unit does not fire again before 33 ms,** even with a second pulse twice as large. At 10 ms it fires again only with the
  `GMAX` of configuration 24 or less, and then with the larger pulse alone.
- **A slower opening with a larger `GMAX` is the same conductance again.** The sets below give, in each unit, the rate at 2 times the rheobase of the first row of
  their group, the `GMAX` found by interpolation in the grid:

| unit | `ALPHA` × | `GMAX` × | rate at 1.2, 2 and 3 × the rheobase (Hz) | shortest interval, same pulse; twice as large (ms) |
|---|---:|---:|---|---|
| S | 1 | 6 | 11.7, 17.2, 21.4 | 58.0; 33.5 |
| S | 1/2 | 14.8 | 11.8, 17.2, 21.2 | 56.8; 31.8 |
| S | 1 | 4 | 12.6, 19.2, 24.4 | 51.5; 26.5 |
| S | 1/2 | 9.8 | 12.8, 19.2, 24.1 | 50.2; 25.2 |
| S | 1/4 | 29.1 | 12.9, 19.2, 23.8 | 48.9; 23.9 |
| FR | 1 | 6 | 17.6, 26.8, 34.0 | 37.5; 20.5 |
| FR | 1/2 | 14.6 | 17.8, 26.8, 33.5 | 36.5; 19.4 |
| FF | 1 | 6 | 23.7, 37.9, 49.9 | 27.5; 13.0 |
| FF | 1/2 | 13.9 | 24.1, 37.9, 48.7 | 26.1; 11.6 |

  At the same rate the shortest interval is 1 to 3 ms shorter, of 25 to 58 ms. With 1/8 and 1/16 of the `ALPHA` no `GMAX` up to 32 times brings the rate down to that of
  the profile. The reason is in the equation: the conductance after one spike and the conductance that a train holds are both `GMAX` times the square of what a spike
  opens, so a smaller opening and a larger `GMAX` cancel. `ALPHA` is therefore not moved, and the rule of version 4 (section 37.11 of
  [Calibration and person](calibration-and-person.md)) gets no range for it.

**In the pool, the recurrent protocol** (`python/examples/spinal_inhibition.py recurrent --renshaw off`, section 45.2), five seeds, with no Renshaw cell. The motoneurons
of the first reflex that fire again with the supramaximal pulse, over those of the first reflex:

| | first reflex over Mmax | its motoneurons | of them, that fire again |
|---|---|---|---|
| version 3 of the profile, step 0.05 ms | 0.09 to 0.50 | 266 to 645 | none in any seed |
| the same at 0.025 ms | 0.08 to 0.51 | 245 to 646 | none in any seed |
| with the continuous membrane (`cdMotoneuronModel` `mnModelContinuous`), 4.8 to 5.0 mA | 0.06 to 0.13 | 215 to 339 | 0 to 1% |
| with the continuous membrane, 5.1 to 10 mA | 0.17 to 0.77 | 383 to 809 | 0 to 1% |
| people | 0.08 to 0.12 | | the second reflex is 0.80 to 0.87 of the first |

- **The second reflex does not come back with the continuous membrane,** nor at half the step. With that membrane the same current gives a first reflex about
  twice as large, so three smaller currents were added.
- **No set of the parameters that exist gives both measures,** so the pool was not run with another `gKQ`: step 3 of the issue asked for it only with a set that
  passed in the unit alone.

**What is decided.** The rates prevail, as the issue recommended: more rows of the validity matrix depend on them. The `gKQ` of the triceps surae stays at six times
configuration 24, to be moved only by the search of version 4, inside its 4 to 8 times. (*2026-12-29:* the search chose 4 times, section 37.12. With 4 times, the S unit of
the table above does not fire again before 26 ms, so the cause stands.) The row of the recurrent inhibition stays *does not reproduce*, with this cause,
and the protocol still says nothing of the strength of the Renshaw cells.

**What a change of the model would need.** Two parts in the slow potassium current: one that a single spike opens little and that closes fast enough to leave the
unit free 10 ms later, and one that adds up over a train and sets the rate. That is a new equation, with new constants, and these notes have no source for them:
it would start from the afterhyperpolarization of a human or cat motoneuron after one spike and in a train, read in full. It is not proposed here as an option of the
engine; it is recorded as what the measure of the Renshaw cells waits for.

**What this does not show.** One unit of each type, with a current in the soma and no synapse: a synaptic volley in the dendrite was not tried in the unit alone,
only in the pool. The `BETA`, the closing rate, was not varied here: section 15.3 shows that it scales the whole curve, the start too. The numbers of section 45.2
with half the `GMAX` of the database were not run again. The tibialis anterior keeps the `gKQ` of configuration 24.

## 17. ΔF in a triangular contraction of the tibialis anterior

**What is compared (issue #96).** ΔF is the paired-unit estimate of the persistent inward currents
(Gorassini et al., 2002, doi:10.1152/jn.00024.2001): in a contraction whose force rises and falls in
a triangle, the smoothed rate of a low-threshold control unit when a higher-threshold test unit is
recruited minus its rate when the test unit is derecruited. A unit whose currents hold it on leaves
at a lower input than the one that brought it in, and ΔF is positive.

**The levels of this section are in % of the torque at 250 spikes/s**, 18.97 N·m, 0.37 of what the whole
pool gives (issue #200). Section 46.3, in [Muscle and torque](muscle-and-torque.md), gives the level they
really were at, and section 46.4 the comparison made again at the level of people.

- **The people**: the young adults of the open dataset OSF 3maut (`datasets/osf-3maut.md`), the
  tibialis anterior in triangular dorsiflexions to 20% MVC: 29 participants, 663 units, 244 with a
  ΔF. Their ΔF comes from the pipeline of the authors, whose criteria of pairing were not read (the
  methods are in a preprint not read beyond its abstract): the dataset holds the values of each
  unit, not its spikes, so `delta_f` cannot be run on it.
  `python/examples/persistent_inward_currents.py people` summarises those values from the published
  file, with the reader of `pyremoto.datasets`.
- **ReMoto**, the public scenario A13 (`legacy-delta-f-ta`): the 350 motoneurons of the tibialis
  anterior and the tract of A11, its rate following a series through the calibration of A11 so that
  the torque rises to 20% of the maximal torque of the model (18.97 N·m) in 10 s and comes back down
  in 10 s, after 1 s of rest. Seeds 1 to 5, as stored otherwise (`remoto sweep --design` with a
  column `seed`), step 0.05 ms, engine
  `remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1`. A seed draws
  another subject and another trial (section 12).
- **The measure**: `delta_f` of pyremoto with its defaults, the criteria of Orssatto et al. (2021,
  doi:10.1007/s11357-021-00478-z): the rate of each unit with 10 spikes or more smoothed by a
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
the values of the young. The scenario A13, seed 1, with the `gammaCa` row of `MISCELLANEOUS` raised and the rule
`"original"` of the calcium current, the only one there was (the file of today has the other: section 17.2);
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
  condition. In section 10, isolated units of another scenario (`legacy-bistability`, current
  injected into the soma, `gammaCa` 0.3) show hysteresis once the factor reaches 0.75; the units of
  this scenario were not tested in isolation, and why the pool driven by the tract shows no ΔF was
  not tested either. A hypothesis: the control unit has the same current, so its rate on the way
  down is raised for the same input, which takes away the difference that ΔF measures. Not tried:
  the persistent sodium of the continuous kinetics, which `persistentModulation` also scales
  (section 10), and a command with a lower base. Section 17.1 (issue #162) tests the three, and
  finds why the pool shows no ΔF.

**The clone with the whole pool (A20, issue #160).** `delta-f-ta` is A13 with the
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
| continuous, 0, the persistent sodium times 0 to 2 | tables | −0.15 to 0.20 | −0.5 to 1.2 | 0 |
| continuous, 0.3 | tables | 0.60 to 1.90 | 2.1 to 12.4 | 3 |
| pulse, 1 | ×0.5 | 2.04 to 5.43 | 5.8 to 9.3 | 0 |
| pulse, 0.5 | ×0.75 | 0.56 to 2.36 | 2.2 to 3.6 | 0 |
| pulse, 1 | ×0.75 | 0.92 to 3.24 | 3.2 to 4.3 | 0 |
| pulse, 2 | ×0.75 | 1.53 to 5.15 | 5.0 to 6.8 | 0 |
| pulse, 2 | ×0.9 | 0.76 to 2.64 | 2.3 to 3.4 | 0 |
| pulse, 0.25 to 2 | ×1 | −0.26 to 0.10 | −0.3 to 0.6 | 0 |

- **With the `THRESHOLDCA` of the tables, no `gammaCa` gives a graded hysteresis.** Up to 0.75 the
  units leave within 1.5 nA of the current that brought them in, more often above it than below.
  At 1, two of the five keep firing after the ramp has ended, and from 2 on all of them do.
- **The persistent sodium of the continuous kinetics gives none by itself**, even doubled by
  `persistentModulation`. It lowers the rheobase, by 17 to 18% when doubled. With the calcium current
  it adds to the hysteresis: with `gammaCa` 0.3, three of the five units keep firing after the ramp,
  against two without it. The two rows of the continuous kinetics were measured again with engine
  `jst1`; until 4.11.0 the current was 1e8 times too small, and the rows were those of a membrane without it.
- **The hypothesis of section 17 about the control unit is not what takes ΔF away.** The same pairs,
  with the control unit built with `gammaCa` 0, give a ΔF that differs from the one with the
  current by a median of 0.12 spikes/s (within 0.5 in 159 of the 181 pairs where both are
  measured). The control's own current does take part of ΔF away where the test unit has
  hysteresis, by up to 3.7 spikes/s (`THRESHOLDCA` ×0.75 and `gammaCa` 2). But where the test
  unit has none, both controls give zero.
  The zero of section 17 is in the test units.
- **With `THRESHOLDCA` at 0.75 of the threshold of the spike, every test unit has hysteresis**,
  graded with `gammaCa`, and none keeps firing after the ramp. At 0.9 there is less of it. At 1 the
  current hardly turns on: its conductance at the peak of the ramp is 0.001 to 0.005 µS, against
  0.02 to 0.05 µS at 0.75.

**In the pool.** A13, with the rule `"original"` (section 17.2), changed in up to three places:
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
| continuous kinetics, the persistent sodium ×2, `gammaCa` 0 (engine `jst1`) | 62.5 | 0.408 | 19.6 | 103 | 7 / 7 | 87 | −0.19 [−0.75, 0.52] | 6.9 / 6.3 / 18.4 |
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
- **The persistent sodium by itself gives none**, in isolation or in the pool (engine `jst1`; in the pool, one run at seed 1). The five runs of
  the search for k, with peaks of 20 to 47% of the maximal torque, have medians from −0.36 to 0.02 spikes/s. The same peak takes a k
  of 0.408, and took 0.726 until 4.11.0, when this current was 1e8 times too small. Seven units now fire at the base of the command, before and
  after the triangle, and none did. How much of the two comes from the sodium, and how much from the other changes of the engine, was not measured.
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
- **`THRESHOLDCA` as a fraction of the threshold of the spike was taken for a value without a source.**
  Section 3 of `CONSTITUTION.md` leaves such a choice to the authors of the model, and no scenario,
  default or result changed.

**Corrected by issue #186.** This section said that the original tables do not give the distance between
the two thresholds. They do. The article the current comes from, Elias, Chaud and Kohn (2012,
doi:10.1007/s10827-012-0398-4), puts the threshold of the calcium 5.20 mV below that of the spike in the
first motoneuron and 4.00 mV in the last (note b of its Table 1), and the soleus of two public scenarios,
`legacy-command-20-hz` and `legacy-command-20-hz-modulated`, follows it. The factors of 0.75 and 0.9 above
are not needed: section 17.2 has the rule of the article and its results.

**What this does not show.** One seed for each condition of the pool except the chosen one, which
has five. The secant fits the peak only. `THRESHOLDCA` is scaled per type through the tables, so each
unit draws its own about the merged value (CV 0.01) and the threshold of the spike draws apart from
it. The isolated units are S units of seed 1.

### 17.2 The calcium current by the rule of its article (issue #186)

**The option.** The setting `persistentCalcium` of a scenario is `"original"` or `"sustained"`. A file without it means
`"original"`; a new scenario has `"sustained"` (issue #222, since 4.12), and so do the public ones with the pulse membrane
(issue #226, since 4.13; see the end of this section). `"sustained"` changes two things in the pulse membrane, in every type of motoneuron and every nucleus:

- **where the current starts.** The threshold of the calcium of each motoneuron is that of its spike less 5.2 mV
  in the first S unit and 4.0 mV in the last FF unit, as in Elias, Chaud and Kohn (2012,
  doi:10.1007/s10827-012-0398-4; note b of its Table 1): linear within each type, from 5.2 to 4.4 (S), from 4.4
  to 4.2 (FR) and from 4.2 to 4.0 mV (FF). `THRESHOLDCA` of `NEURON_TYPE` is not read. The draws of the
  thresholds are the same;
- **how long it lasts.** The channel stays open while the soma is above that threshold and closes below it, with
  the rates of the `gCaP` rows of `MARKOV_TYPE`. In the original, each step above the threshold inverts the
  channel, which goes on and off once per step or two, and the current stays near half of what it would be.

The two go together. With the thresholds of the tables, a current that stays on keeps 253 of 269 units firing.
The tables have the thresholds of the calcium of the article with those of the spike raised in Watanabe et al.
(2013), so the distance between the two grew from 4 to 5 mV to 10 mV or more.

**Against the article, in isolation** (`PersistentCalciumOptionTest`; the soleus of `legacy-command-20-hz`, step
0.05 ms). In its Fig. 2 the soma is held on a triangle from −7.5 to 40 mV in 6 s and back, with `gammaCa` 0.60,
and the current that reaches it from the dendrite, less the leak, is 15.04 nA at most. The article does not say
which motoneuron it is.

| channel | thresholds of the spike | largest current of the pool (nA) |
|---|---|---:|
| article | article | 15.04 |
| `"sustained"` | article (its Table 3) | 14.9, in the last S unit |
| `"sustained"` | tables | 14.4 |
| `"original"` | tables | 5.7 |

What is left, 0.1 nA (1%), is within what one unit differs from the next. With the thresholds of the tables the
current starts at a higher potential, where the driving force is smaller. In the same figure a ramp of current
to the soma goes from 0 to 12 nA in 5 s and comes down at the same pace. An S unit of the middle of the pool, with the
threshold (7.8 mV) and the leak (0.44 nA/mV) of the figure:

| | `gammaCa` | recruited at (nA) | stops at (nA) |
|---|---:|---:|---:|
| article | 0.60 | 1.9 | −0.25 |
| `"sustained"` | 0.60 | 2.0 | −0.5 |
| `"sustained"` | 0.40 | 2.1 | 0.0 |
| `"sustained"` | 0.30 | 2.1 | 0.2 |
| `"sustained"` | 0 | 4.9 | 5.0 |

At 0.60 it goes on firing with no current, as in the article: it is bistable. At 0.30 it has the hysteresis and
is not bistable. With the thresholds of the tables, the same unit at 0.60 is recruited at 6.0 nA and stops at
4.3.

**In the pool**, the triangle of section 17 to 20% of the maximal torque, in A13 and in the clone with the whole
pool of the TA, A20 (`delta-f-ta`). The command starts from 0 and not from its base, as in section 17.1, and is
multiplied by k, found at seed 1 so that the torque peaks within 0.5 points of 20%. Seeds 1 to 5, medians
[quartiles] over the units with 10 spikes or more, engine `…-mas1-pca1`. No unit fires after the triangle in any
row.

| scenario, `gammaCa` | k | with ΔF | ΔF (spikes/s) | at recruitment | peak | at derecruitment | recruited / leaves at (% MVT) |
|---|---:|---:|---|---|---|---|---|
| young adults of OSF 3maut | – | 244 | 4.23 [3.36, 4.98] | 8.6 [7.4, 10.2] | 15.3 [13.8, 16.9] | 6.1 [4.9, 7.2] | 6.4 / 4.8 |
| A13 as published | – | 382 | −0.08 [−0.59, 0.43] | 5.5 [3.2, 7.4] | 14.3 [11.8, 16.2] | 5.1 [2.9, 6.9] | 4.2 / 4.5 |
| A13, 0, command from 0 | 1.820 | 473 | −0.18 [−0.63, 0.44] | 5.2 [2.8, 6.9] | 14.5 [12.4, 16.3] | 5.1 [3.5, 6.5] | 4.2 / 5.1 |
| A13, 0.60, `"original"` | 0.776 | 278 | −0.49 [−1.33, 0.16] | 5.4 [3.4, 7.0] | 12.2 [10.3, 13.5] | 4.0 [2.6, 5.4] | 3.6 / 4.3 |
| **A13, 0.30, `"sustained"`** | 1.078 | 464 | 2.74 [2.41, 3.03] | 8.3 [7.9, 8.6] | 11.3 [9.5, 12.6] | 5.3 [4.9, 5.7] | 5.1 / 5.3 |
| A13, 0.60, `"sustained"` | 1.002 | 402 | 3.22 [2.87, 3.51] | 12.1 [11.9, 12.4] | 14.4 [13.2, 15.4] | 8.6 [8.2, 9.1] | 4.9 / 6.2 |
| A20 as published | – | 574 | −0.03 [−0.45, 0.41] | 7.3 [4.8, 9.1] | 18.9 [16.1, 21.0] | 6.8 [4.8, 8.8] | 4.0 / 4.8 |
| **A20, 0.30, `"sustained"`** | 0.949 | 696 | 3.06 [2.66, 3.50] | 8.9 [8.4, 9.2] | 14.6 [11.7, 16.9] | 5.3 [4.7, 6.1] | 4.6 / 5.1 |
| A20, 0.60, `"sustained"` | 0.917 | 678 | 3.33 [2.93, 3.73] | 12.8 [12.5, 13.1] | 17.5 [15.3, 19.2] | 8.9 [8.3, 9.5] | 4.9 / 6.1 |

- **The pool shows ΔF, and at 0.30 it does so at the rates of people.** In A20 at 0.30 the medians of the three
  rates are inside the quartiles of the young adults. In A13 the peak rate, 11.3 spikes/s, is below them.
- **ΔF stays below that of the young adults.** The median, 2.7 to 3.3 spikes/s, is under their first quartile,
  3.36, in the four conditions, and above the median of the older adults (2.5).
- **More gain does not close the difference.** From 0.30 to 0.60 ΔF rises by 0.3 to 0.5 spikes/s, and the rate at
  recruitment by 3.8 to 3.9 and that at derecruitment by 3.3 to 3.5, out of the quartiles of the people.
- **The units are too much alike.** The quartiles of the rate at recruitment are 0.5 to 0.8 spikes/s apart,
  against 2.8 in people.
- **The torque does not follow the triangle.** In means over 500 ms it runs up to 5.0 points below it on the way up
  and up to 7.4 above it on the way down in A13 at 0.30, 5.6 and 11.1 at 0.60, and 3.6 and 4.1 in A20 at 0.30. On
  the way up the command that starts from 0 does it by itself (6.4 below in A13 at 0). On the way down it is the
  current. The people steer their force, and the command here is fixed.

**The step.** Halved, with the same k:

| `gammaCa` (A13) | step (ms) | ΔF | medians of the seeds, mean ± SD [lowest, highest] | at recruitment / peak / at derecruitment |
|---:|---:|---|---|---|
| 0.30 | 0.05 | 2.74 [2.41, 3.03] | 2.73 ± 0.06 [2.66, 2.79] | 8.3 / 11.3 / 5.3 |
| 0.30 | 0.025 | 2.63 [2.35, 2.93] | 2.64 ± 0.05 [2.56, 2.70] | 8.3 / 11.2 / 5.3 |
| 0.30 | 0.0125 | 2.74 [2.42, 3.00] | 2.73 ± 0.11 [2.56, 2.81] | 8.3 / 11.2 / 5.3 |
| 0.60 | 0.05 | 3.22 [2.87, 3.51] | 3.22 ± 0.02 [3.19, 3.24] | 12.1 / 14.4 / 8.6 |
| 0.60 | 0.025 | 3.10 [2.80, 3.40] | 3.11 ± 0.04 [3.09, 3.18] | 12.1 / 14.3 / 8.7 |

At 0.30, halving the step moves ΔF by 0.11 spikes/s, less than the seeds differ from each other (0.13), and halving it
again brings it back: there is no trend with the step. At 0.60 the seeds are closer together, 0.05, and the
step moves ΔF by more than that, 0.12 (4%); a third step was not run there. In section 17.1 the same halving took away
0.9 of 3.9 spikes/s, with the channel inverted at each step or two; that this is the reason was not tested
apart.

**In a sustained contraction of the triceps surae at 30% MVC.** The command of A28 (`coherence-triceps-30-mvc`, section 38.5: one tract
per muscle, a slow input from 1 to 5 Hz of 3% of the rate), multiplied as a whole by k so that the mean torque from 6
to 16 s is within 0.5 points of 30% of 198.35 N·m. Seeds 1 to 3, median [lowest–highest]; the slow input of seed 1 is
that of A28, those of seeds 2 and 3 were drawn again by the recipe of section 38.1, the same in the three columns.
The people are those of section 38.5 (Hug et al., 2021, JAP), median [first–third quartile; lowest–highest].

| | 0, `"original"` (A28) | 0.30, `"sustained"` | 0.60, `"sustained"` | people |
|---|---|---|---|---|
| k | 1 | 0.6746 | 0.6212 | – |
| torque SD (% MVC) | 0.54 [0.54–0.56] | 0.24 [0.23–0.26] | 0.17 [0.13–0.21] | 0.37 [0.30–0.42; 0.21–1.00] |
| rate SOL (spikes/s) | 12.8 [12.8–12.9] | 10.3 [10.3–10.4] | 10.9 [10.9–11.0] | 7.8 [7.4–8.5; 5.5–10.3] |
| rate GM | 12.8 [12.8–12.9] | 10.3 [10.2–10.4] | 10.9 [10.9–11.1] | 10.4 [9.0–11.2; 8.8–12.2] |
| rate GL | 12.8 [12.7–12.8] | 10.3 [9.9–10.5] | 10.9 [10.7–10.9] | 10.4 [9.2–10.8; 7.6–12.7] |
| ISI CV SOL | 0.036 [0.035–0.036] | 0.046 [0.043–0.047] | 0.034 [0.033–0.035] | 0.123 [0.102–0.155; 0.092–0.275] |
| ISI CV GM | 0.035 [0.035–0.036] | 0.045 [0.045–0.047] | 0.034 [0.034–0.034] | 0.113 [0.100–0.127; 0.080–0.172] |
| ISI CV GL | 0.037 [0.034–0.038] | 0.046 [0.045–0.046] | 0.034 [0.032–0.034] | 0.165 [0.130–0.181; 0.105–0.235] |
| coherence 1–5 Hz SOL | 0.34 [0.33–0.35] | 0.26 [0.24–0.28] | 0.29 [0.28–0.31] | 0.31 [0.26–0.38; 0.08–0.41] |
| coherence GM | 0.56 [0.46–0.56] | 0.38 [0.36–0.41] | 0.53 [0.46–0.54] | 0.60 [0.50–0.71; 0.24–0.80] |
| coherence GL | 0.32 [0.31–0.36] | 0.27 [0.24–0.27] | 0.28 [0.27–0.29] | 0.29 [0.21–0.45; 0.15–0.55] |
| coherence SOL–GM | 0.14 [0.14–0.17] | 0.13 [0.13–0.14] | 0.14 [0.13–0.15] | 0.18 [0.14–0.20; 0.10–0.28] |
| coherence SOL–GL | 0.13 [0.11–0.18] | 0.13 [0.11–0.14] | 0.12 [0.12–0.15] | 0.15 [0.13–0.16; 0.11–0.25] |
| coherence GM–GL | 0.16 [0.14–0.20] | 0.12 [0.12–0.19] | 0.14 [0.13–0.16] | 0.20 [0.19–0.27; 0.14–0.32] |

- **The rates fall**, by 2.5 spikes/s at 0.30: into the quartiles of the people in the GM and the GL, and to the
  fastest person in the SOL.
- **The torque varies half as much.** At 0.30 its SD goes from above the third quartile of the people to below the
  first, inside their range; at 0.60 it is below every person.
- **The units stay too regular.** The ISI CV rises by 0.01 at 0.30 and falls at 0.60, and is below every person in
  every muscle and condition. The option does not answer the regularity of section 38.6.
- **The coherence within a muscle falls** at 0.30, with the same relative depth of the slow input: it stays inside
  the range of the people in the three muscles, below their first quartile in the GM. Between the GM and the GL it is
  below every person. The depth of the slow input was not calibrated again: there is room for a deeper one, since the
  torque SD is below that of people.

**What was chosen** (issue #186): `gammaCa` 0.30 with `"sustained"` for the calibrated scenarios, by ΔF and the
rates together. No scenario has the two yet: making the clones again is issue #194. The scenarios keep `gammaCa` 0.

**What this does not show.** The rule of the article is for the soleus, and was taken for every nucleus. k fits the
peak of the torque only. The persistent sodium is not part of it: the pulse membrane has none. The older adults
were not simulated with the option.

**The rule in the public files (issue #226).** Until 4.12 no public file had the setting, so raising `gammaCa` in one of
them, for the command line or `pyremoto`, gave the rule `"original"`, while a copy of the same scenario made on the site
gave `"sustained"`. Since 4.13 the 80 public scenarios with the pulse membrane have `"sustained"` written. In all of them
`gammaCa` is 0, the rule is read only where it is above 0, and their results are the same, bit for bit, over their whole
duration. Of the 10 with the continuous membrane, which does not read the rule, three clones have that of their source.

- **To repeat a result of sections 17, 17.1 or 28 with `gammaCa` above 0** from a public file of today, write
  `"original"`: they were measured with it.
- **A file without the setting still means `"original"`.** The command line and `pyremoto` say, as the *Motoneurons*
  screen does, that the result of a run with that rule and the current on depends on the integration step.

## 43. Where the continuous membrane comes from (issue #191)

**Its equations come from two mechanisms of the MyoGen simulator, and some of its values from the
parameter set that MyoGen calls NERLab.** MyoGen (Sîmpetru et al., 2026,
doi:10.1038/s41467-026-79273-3; https://github.com/NsquaredLab/MyoGen) models the motoneuron in NEURON.
The class `ContinuousMotoneuronMembrane` has the equations of `napp.mod` and of `caL.mod`, whose use the
NER Lab authorized (issue #11). No file of MyoGen is in this repository.

**What was compared,** on 23/12/2026, line by line, each file at the last commit that had changed it:

| File of MyoGen | Commit | What ReMoto has of it |
|---|---|---|
| `myogen/simulator/nmodl_files/napp.mod` | ab3016750a (27/11/2025) | the gates of the soma (m, h, p, n and r), their rates and the powers in the conductances; the 27 constants of the rates, all equal; the closing rate of the slow potassium, 0.05 per ms |
| `myogen/simulator/nmodl_files/caL.mod` | 9ce9398819 (30/08/2025) | the gate L of the dendrite: its steady state, a time constant that does not depend on the potential, and the gain that multiplies the conductance (`gama` there, `gammaCa` here) |
| `myogen/config/alpha_mn_default.yaml`, the block `nerlab` | 30f9b9a363 (07/11/2026) | the ends of the persistent sodium, 0.00043 and 0.00067 S/cm²; the potentials measured from rest; the defaults of the class: E_Na 120, E_K −10 and E_Ca 140 mV, and the shift of the potential of the rates, 0 in the soma and 35 mV in the dendrite, the first value of its range |

The defaults of the two `.mod` files for the conductances and for the potentials are others, and ReMoto
does not use them. The constants of the rates, and the ends of the ranges of the block, are the same in
every version of the three files.

**What ReMoto changed.**

- *The integration.* The two potentials and the six gates advance together by 4th-order Runge-Kutta, and an action
  potential in three parts of the step (engine `jst1`, issue #223). Until 4.11.0 the gates advanced as with the method
  `cnexp` of the two mechanisms, with the potential frozen in the step, and the dendrite before the soma. The potentials
  are kept between −16 and 120 mV.
- *The cell.* The two compartments, their capacitances, their leaks and the conductance between them are
  those of the pulse membrane, from the geometry of the scenario. The leaks of the two mechanisms are not
  used.
- *The spike.* It is the upward crossing of 40 mV, outside the refractory period, and there is no other
  until the soma falls below 20 mV (engine `ap1`). MyoGen counts a spike at 50 mV by default.
- *Three values that MyoGen grades along the pool are the same in every motoneuron here:*

  | Value | MyoGen, from the first to the last | ReMoto |
  |---|---|---|
  | closing rate of the slow potassium | 0.018 to 0.063 per ms | 0.05 per ms |
  | time constant of the gate L | 90 to 47 ms | 60 ms |
  | shift of the potential of the gate L | 35 to 34 mV | 35 mV |

- *The persistent sodium* runs in a straight line along the pool (issue #79). In MyoGen, by default, it
  runs between the same ends along an exponential, which at the middle of the pool is 0.556 mS/cm²,
  against 0.550.
- *The other maximal conductances and the three equilibrium potentials* come from the tables of the
  scenario. In the ten public scenarios with this membrane the potentials are those of the block.
- *Two controls were added:* the potential of activation of the slow potassium can be edited, per type of
  motoneuron (issue #90), and one factor scales the persistent currents of a pool (issue #108, section 10).

The block also has a range for the activation of the fast sodium (`mact`, 13 to 20 mV), but the rates of
`napp.mod` do not read it: they take 15 mV for every motoneuron, as ReMoto does.

**What is not known.**

- *Where the constants come from.* The header of `napp.mod` is that of the mechanism `hh.mod` of NEURON,
  about the giant axon of the squid; the comment of `caL.mod` is empty; and the block `nerlab` gives no
  source. The list of sources of MyoGen (`docs/literature.md`) names the set only to give its ΔF, 0.2
  spikes/s, next to the 4.80 of people in Beauchamp et al. (2023, doi:10.1088/1741-2552/acb1d7).
- *Which version was read* when the class was written, on 26/11/2026. It was not recorded.
- *Where the 60 ms of the gate L come from.* It is a value inside the range of MyoGen, and it is in none
  of the three files. It was not recorded either.

No equation, constant, result or default changes with this section.

### 43.1 Where the thresholds of the spike come from

**The thresholds of the soma in the original tables, 12.35 to 20.9 mV above rest, come from those measured in the
cat by Gustafsson and Pinter (1984, J Physiol 357:453, doi:10.1113/jphysiol.1984.sp015511).** Watanabe
(2012, dissertation, section 4.3.4 and table 4.7, doi:10.11606/D.3.2012.tde-30032012-123747) put them in, and
Watanabe et al. (2013, table 1, doi:10.1152/jn.00073.2013) published them. Read on 25/12/2026: the
article of 1984 and the parts of the other two on the thresholds.

| Type | Depolarization at threshold in the cat, mean ± SD (motoneurons) | Threshold in the tables, first to last unit |
|---|---|---|
| S | 14.4 ± 3.7 mV (46) | 12.35 to 16.45 mV |
| FR | 18.5 ± 3.5 mV (38) | 16.45 to 19.30 mV |
| FF | 20.1 ± 2.4 mV (44) | 19.30 to 20.90 mV |

The four numbers follow from the three means: 16.45 and 19.30 are the midpoints between neighbors, and 12.35
and 20.90 are as far from the mean of their type as the limit on its other side. The two texts name the source;
the arithmetic was found here.

**What they replaced.** Cisi and Kohn (2008) gave the rheobase of each type, and the threshold was the
rheobase times the input resistance. The dissertation reports that the units were then not recruited in the
order of their size, and that the thresholds did not look like those of the cat.

**What it costs: the rheobase is above that of the article of 2008.** From the geometry of the soleus in
`legacy-soleus-contraction`:

| Type | Rheobase of the model: range (mean) | Table 2 of 2008: range (middle) |
|---|---|---|
| S | 5.6 to 13.8 nA (9.2) | 3.5 to 6.5 nA (5.0) |
| FR | 13.8 to 27.6 nA (20.0) | 6.5 to 17.5 nA (12.0) |
| FF | 27.6 to 40.6 nA (33.5) | 17.5 to 25.1 nA (21.3) |

The article of 1984 has two reasons for a gap of this kind:

- *The membrane is not linear below the threshold.* In the cat, the depolarization at threshold is larger than the
  rheobase times the input resistance, by 4.7, 3.4 and 2.1 mV on average in the groups that correspond to S, FR and FF, that
  is, 1.48, 1.23 and 1.12 times. They attribute it to a rectification. The pulse membrane has none: it is linear until the spike.
- *The input resistances are of another sample.* Their rheobases agree with those of Fleshman et al. (1981), they say, but
  their input resistances are higher. ReMoto takes the threshold from them, and keeps the input resistances that the article
  of 2008 matched to other measurements (1.6, 0.9 and 0.6 MΩ, its table 5).

By these means the first reason gives 1.48, 1.23 and 1.12 of the ratio of 1.84, 1.67 and 1.57, and the rest, 1.2 to
1.4, is the difference between the samples. No run tested it: a rectification in the soma was not tried.

**Where they are.** 81 of the 90 public scenarios have these thresholds in the four pools. The other nine, of the
identification and force studies, start the S units of the soleus lower, at 10.5 mV.

**What it changes for who uses the model.** Give an injected current as a multiple of the rheobase of the
unit, and not in nA taken from an experiment. The spike of the continuous membrane does not read these thresholds since
the engine `ap1`. No equation, constant, result or default changes with this section.

### 43.2 The continuous membrane against NEURON

**At the default step an isolated motoneuron fires the same spikes as in NEURON, each within 0.04 ms of its instant. Until engine
`jst1` they moved away by up to 20 ms in 2 s.**

*What was compared* (issues #221 and #223, 2026-12-25). Units 1 and 401 (S) and 900 (FF) of the soleus of `legacy-bistability`, with the
values the factory of the engine gives them, each alone, with `gammaCa` 0 or 0.3. The input is a constant current of 2 to 35 nA
in the soma for 2 s, or 100 regular axons on the dendrite for 1 s and 1 s more without input. In NEURON 9.0.2 the same
equations, with a variable step (tolerance 1e-8, 0.5 ms at most). The densities of the two sodium currents are those of the tables
and the areas those of NEURON; the other conductances, the capacitances and the coupling are the values of ReMoto. A spike is the
crossing of 40 mV. Of the 28 cases, 6 are silent in both. In the other 22:

| engine and step | constant current: largest difference of a case | cases with another number of spikes | synaptic input: largest difference of a case | cases with another number of spikes |
|---|---|---|---|---|
| before `jst1`, 0.05 ms | 0.5 to 20 ms | 5 of 12 | 0.2 to 14 ms | 1 of 10 |
| `jst1`, 0.05 ms | 0.010 to 0.036 ms | none | 0.004 to 0.017 ms | none |
| `jst1`, 0.0125 ms | 0.002 to 0.003 ms | none | 0.002 to 0.004 ms | none |

- **The cause was the order of the step.** The dendrite, the gates and the soma took turns, each with the others frozen (section
  43). During an action potential that put each spike a little off its time, and the errors added up. ReMoto fired one
  spike less in the cases with another number: 154 against 155 in the case of the 20 ms (unit 401, 12 nA, `gammaCa` 0.3).
- **The persistent sodium was not the cause.** Without it the instants also differed, by up to 12.5 ms at 0.05 ms.
- **It also checks the unit of the persistent sodium** (engine `nap1`). Density times area in NEURON gives the maximal
  conductance of the factory in the 8 digits written: 0.08113752, 0.10793553 and 0.26639724 µS.
- **What it does not cover:** the other units and the network. The files of this comparison are not in the repository; the one
  of the pulse membrane is in `python/neuron` (section 2.3). `ContinuousMembraneAgainstNeuronTest` keeps the spikes of
  six of the cases, and `ContinuousMembraneStepTest` compares the default step with a fine one.

**In the network** the correction shows in the instants of the spikes, and little in the force. Two public scenarios ran for 2 s at 0.05 ms,
seed of the scenario, against the same run with every step of this membrane in six parts; the input is the same, spike by spike.

| | `constant-command-triceps-20-mvc-continuous`, before | with `jst1` | `legacy-bistability`, before | with `jst1` |
|---|---|---|---|---|
| mean torque, 0.5 to 2 s | −0.11% | the same to 6 digits | −0.05% | the same to 6 digits |
| spikes of the soleus | −0.28% | the same | −0.36% | 1 more in 41,883 |
| difference of a spike, median | 0.33 ms | 0.001 ms | 1.5 ms | 0.003 ms |
| difference of a spike, 95% of them | up to 7.2 ms | up to 0.01 ms | up to 10 ms | up to 0.02 ms |

An isolated motoneuron takes about 1.5 times as long to simulate. A whole simulation takes about 12% longer (elapsed time, median of 12
pairs of runs of these two scenarios, far apart from one another, on a notebook with other work).

**A random injected current is drawn once per step** (engine `inj1`, issue #224), and keeps that value during the step, in the
two membranes of the motoneurons and in the interneurons. The random numbers of a run come from one sequence, so two runs with the same seed and
another parameter keep the same noise only if every neuron draws the same amount. Until 4.11.0 the current was drawn at each evaluation, 4 per step.
The new method of the pulse membrane (`evt1`) evaluates it 3 times. In the continuous membrane, with `jst1` alone it would be 4, or 12 in a step
divided in three, and the noise itself divides the step: a silent unit under a noise of 20 nA drew 11.2 times per step.

The noise that reaches the potential changes with the number of draws, because those of one step average out. Unit 401, `gammaCa` 0, a random
current in the soma with a peak of 20 nA, mean of seeds 1 to 3, at 0.05 ms (2026-12-26). The standard deviation is that of the soma over 3.8 s with a mean
current of 0, without spikes; the rate and the coefficient of variation (CV) of the intervals are those of 9.5 s with a mean current of 12 nA:

| engine | draws per step | pulse membrane: soma (mV) | rate (spikes/s), CV | continuous membrane: soma (mV) | rate (spikes/s), CV |
|---|---|---|---|---|---|
| 4.11.0 | 4 | 1.01 | 23.4, 3.9% | 1.01 | 42.5, 4.0% |
| `evt1`, not released | 3 (pulse), 4 (continuous) | 1.35 | 24.1, 4.4% | 1.01 | 42.5, 4.0% |
| `evt1` and `jst1`, not released | 3 (pulse), 11.2 (continuous) | 1.35 | 24.1, 4.4% | 0.64 | 45.0, 2.3% |
| `inj1` | 1 | 1.91 | 25.9, 5.4% | 1.92 | 47.2, 6.9% |

- **`evt1` changes only the pulse membrane, and `jst1` only the continuous one.** Without `inj1` the noise would also differ from that of 4.11.0:
  34% stronger in the first and 37% weaker in the second, in the conditions of the table.
- **With the same peak the noise is 1.9 times that of 4.11.0**, at any step: √(36/10), from the weights of the Runge-Kutta. A peak 0.53 times as large,
  with the amplitude raised to keep the mean, gives back the old one.
- **A limit: it depends on the step.** One draw per step is a noise whose power is proportional to the step, before and after `inj1`: from 0.1 to
  0.0125 ms the soma goes from 2.67 to 0.96 mV. Two runs with different steps do not have the same noise.
- No public scenario injects a random current, so none changes. `RandomInjectedCurrentTest` counts the draws of a motoneuron that fires and of one
  that does not.
