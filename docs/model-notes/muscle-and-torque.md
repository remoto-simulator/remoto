# The muscle, the torque of the ankle and the fatigue

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- Nineteen of the twenty constants of the force–length and force–velocity relations are those of the
  published human table; the twentieth is not in it (section 7).
- The force–length relation was measured from 0.68 to 1.32 of the optimal length, and the source has a
  force that resists the compression of the fibers under 0.70, which ReMoto does not have. The Hill
  muscle stops the run where its pennation reaches 90 degrees, 0.47 in the soleus (section 7).
- With the command of A11 and A12 the maximal contraction recruits the slow units and none of the FF
  ones, and the Hill muscle of the tibialis anterior develops 0.35 of its force. So the "% MVC" of
  those scenarios is a fraction of a lower maximum (section 23.6).
- With the weight of the tract by size, the whole pool fires at rates of people: A19 in the tibialis
  anterior, A21 in the triceps surae (sections 23.7 and 23.8).
- With the forces of the source, the triceps surae gives more torque than people. A41 takes a specific
  tension of 38 N/cm², chosen for their torque; the moment arm of the model is shorter than theirs, and
  the 61 N/cm² of the other scenarios make up for it (sections 23.9 to 23.12).
- In the tibialis anterior the size of the fluctuations of the torque reproduces from 10 to 50% MVC, and
  their spectrum does not (section 23.1).
- The fatigue is an option. Each type of unit stays in the class of the units of the cat, but the fast
  ones decline too steadily, and none recovers (section 24).

**What it changes for who uses the model**

- Say which maximum a "% MVC" is of, and do not compare levels between A11 or A12 and the clones that
  fire the whole pool.
- For the torque against the angle of the ankle, use the Hill muscle: the SOCDS follows the moment arm
  alone (sections 23.4 and 23.10).
- The torque of people is that of all the muscles of the group, and that of ReMoto only of those the
  scenario has (sections 23.6 and 23.9).

## 7. The muscle and the motor unit

**Force-length** is a bell with its peak exactly at 1.0 at the optimal length, and the curve of the
fast fibres is wider than that of the slow ones.

**Force-velocity** is exactly 1.0 under isometric conditions, falls monotonically during shortening,
and **goes above 1** during lengthening, reaching about 1.58 for the slow fibres and 1.45 for the
fast ones — the eccentric potentiation. Thelen (2003, Table 1; doi:10.1115/1.1531112) takes 1.4 times
the isometric value for young adults and 1.8 for older ones: they are parameters of a model of the
muscles of the ankle, not a measured range.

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

**The Hill muscle stops where its pennation has no angle (issue #198).** The width of the muscle is
constant, so the angle is arcsin(sin α₀ / l), with α₀ the pennation at the optimal length and l the
length of the fibers over it. At l = sin α₀ the angle is 90 degrees, and under it there is none: 0.474
in the soleus (28.3°), 0.208 in the LG, 0.172 in the MG and 0.167 in the TA. Up to 4.10.0 the angle
was NaN from that step on, and with it the length, the force, the torque and every sample to the end
of the run. The run now stops at that step with an error that says the muscle, the instant and the
length, and gives no results. It does the same when the length, the velocity, the acceleration or the
force of a muscle, or the angle, the angular velocity or the torque of the ankle, is NaN or infinite. No
run that ended with numbers changes, and the engine version is the same.

- **A nucleus with afferents and no motoneuron** had such a muscle from the first step: its activation
  divided zero by zero, and the torque of the ankle was NaN in the whole run. That muscle is now
  passive, and the torque has a value.
- **The lengths that have a source.** The force–length relation comes from tetanic contractions of the
  caudofemoralis of the cat from 0.68 to 1.32 of the optimal length (read from Fig. 2 of Brown, Cheng and Loeb,
  1999), a muscle with no pennation, and *Virtual Muscle* ignores the pennation (Cheng, Brown and
  Loeb, 2000, section 4.1). Outside that range the curve is extrapolated. The curve in people is that of
  the cat scaled by the optimal length of the sarcomere, 2.7 against 2.4 µm (Appendix B of 2000).
- **What the source has and ReMoto does not** is a force that resists the compression of the thick
  filaments at short lengths, `FPE2 = −0.020·(e^(−21·(l − 0.70)) − 1)` of the maximal force under 0.70 in
  the human table of 2000. The paper of 1999 needed it under 0.75, and multiplies it by the activation,
  as the active force. With it, the two cancel at 0.54 of the optimal length, in the slow and in the
  fast fibers, so the fibers of the soleus would not reach 0.474. Without it nothing holds them: when
  the body falls in `legacy-postural-control` they shorten to 0.56 or 0.57, and to the limit with a
  stronger command (section 37.8): with twice its rate, in 12 s and with seed 1, the run stops at
  2658 ms. Adding that force would change the results of the Hill muscle, and it is not part of issue
  #198.
- **OpenSim holds the fiber instead of stopping.** In its Millard and Thelen muscles the pennation
  goes up to arccos(0.1), 84.3°, and the fiber is held at the length of that angle, or, in the Millard
  muscle, at 0.444 of the optimal length if that is longer (sources of `opensim-core`, December 2026).
  For the soleus of ReMoto that would be 0.476. ReMoto stops because a held fiber would go on giving a
  force and a torque with no source, and nothing in the results would say so. A limit can come as an
  option if a public scenario needs it.

**The saturation constant `b` of each unit is calibrated against the twitch-tetanus ratio:**
`tanh(b/2) = 1/twTet`. The criterion comes from the published parameterisation — `b` is chosen so
that an isolated twitch is worth exactly `gpeak` — and it holds for the published pairs with a
maximum error of 0.183%. Without that calibration the force table lies: `twTet` stops being the
tetanus-to-twitch ratio and becomes just a scale factor.

**The units do not tire unless a scenario asks.** The fatigue of the motor units, an option since
engine `fat1`, and how it compares with the units of the cat of Burke et al. (1973), are in section 24.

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
- **ReMoto.** The public scenarios A11 (`legacy-trapezoid-ta`) and A12
  (`legacy-trapezoid-triceps`):
  - *plateaus*: A11 as published, the rate of its tract held constant for 12 s at the value that
    gives 10, 25 and 50% of the maximal torque of the model (18.97 N·m; the calibration of section
    15, linear between its points: 121.894, 150.673 and 193.493 spikes/s); seeds 1 to 5;
  - *sinusoid*: A11 with the rate of the tract following, point by point through the same
    calibration, a target from 0 to 10, 25 and 50% at 0.2 Hz, after 2 s at the base; 22 s; seeds 1
    to 3;
  - *isokinetic*: A11 with the Hill muscle of `legacy-stretch-reflex` (`cdMuscleModel` "hill") and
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

**The clone** `maximal-contraction-ta` (A19) is A11 with:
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

**The clone** `maximal-contraction-triceps-high-tension` (A21) is A12 with:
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
- the factor of the MUAP of section 21 and the positions of the ReMoto_AIDP scenarios, since the clone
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

**The clone** `maximal-contraction-triceps` (A41) is A12 with the command of A21, the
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
  Hill muscle both would be inside one deviation of people; as published, only the torque at 0° is. Section
  23.12 changes the length with the arm, as it must: at 20° the torque is then 111 and 120 N·m, not 139 and 142.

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

### 23.12 The scale of the moment arm, and why no scenario uses it (issue #176)

**The option.** `momentArmScale`, per muscle, off by default (engine `mas1`): the moment arm times a
factor, and the change of the musculotendon length from 0° times the same factor, so that the arm stays
the derivative of the length. The length at 0° stays. A factor of 1.25 in the soleus and the
gastrocnemii gives the triceps surae a mean arm of 52.6 mm from −25° to 15°, weighed by the maximal
forces, against 42.1 without it and 52.8 ± 5.1 in Klein et al. (1996). It does not change the shape of the
curve, which still falls toward dorsiflexion.

**A41 with 1.25 in the three muscles** (seed 1, the mean of 1.5 to 2.5 s, N·m):

| angle (°) | −20 | −10 | 0 | 5 | 10 | 15 | 20 |
|---|---|---|---|---|---|---|---|
| Hill, as published | 68.9 | 86.0 | 99.2 | 103.1 | 104.2 | 100.9 | 93.8 |
| Hill, with 1.25 | 75.6 | 102 | 124.1 | 131 | 132 | 124 | 111.0 |
| SOCDS, as published | 118.1 | 117 | 113.2 | 110 | 105.9 | 101 | 96.0 |
| SOCDS, with 1.25 | 148 | 147 | 141.5 | 137 | 132 | 127 | 120 |

The numbers with one decimal are runs; the others are calculated, those of the Hill muscle by the static
equilibrium of the fiber and the tendon with the activations of the run at 0°, which gives the seven runs as
published within 0.1 N·m, and those of the SOCDS by the arms alone, since its force does not depend on the
angle.

- **At 0° the torque is exactly 1.25 times that without it**, above the 89 to 114 N·m of section 23.10.
  With the arm, the same torque would ask for 30.4 N/cm², and the forces of people give 41 to 42 (section 23.11).
- **At 20° of dorsiflexion it comes nearer people and does not reach them:** 111 and 120 N·m, against 123 to
  183 (one deviation, 88 to 90% of 171.4 ± 31.7). With the Hill muscle the gain there is 1.18 and not 1.25,
  since the muscle also stretches more per degree.
- **The soleus alone at 0°** gives 80 N·m (Hill) and 89 N·m (SOCDS), against 107 ± 7 in Maganaris et al.

**Against the perturbations of the ankle.** E18 (`ankle-perturbations`) over its whole
22 s, seeds 1 and 2, with the command changed so that the torque stays near that of the clone: 69.0283,
62 and 70.3 spikes/s. The identification is that of section 25, whose first line gives again the 39.9 and
7.85 of section 37.6.

| variant | mean torque (N·m) | K (N·m/rad) | G (N·m·s/rad) | K and G as in section 37.6 |
|---|---|---|---|---|
| as published | −7.04; −6.77 | 32.7; 26.0 | 2.5; 3.3 | 39.9; 32.9 and 7.8; 8.4 |
| the arm × 1.25 | −7.06; −6.77 | 31.4; 31.6 | 9.9; 9.3 | 38.6; 38.5 and 15.2; 14.5 |
| the arm × 1.25 and the forces of A41 | −6.46; −6.24 | 22.8; 24.7 | 6.3; 5.8 | 29.4; 31.1 and 11.2; 10.6 |
| people at −5 N·m (van 't Veld et al., 2021a) | −4.91 | 85.3 (66.2–96.4) | 7.46 (4.86–17.06) | 90.9 (75.9–105.2) and 10.94 (8.15–19.60) |

The K and the G of the middle columns are without the error that the mean of the torque adds (section 25.6).

- **The longer arm does not bring the stiffness to people.** At the same torque K is as without it, within
  the difference between the two seeds, and less than half of theirs. The same torque asks the muscle for
  less force, and with less force it is less stiff.
- **It takes the reflex gain into the range of the people.** As published E18 is below every subject; with the
  arm it is 3 to 4 times as large, above their median and inside their range, and with the forces of A41 too, inside and
  below the median. The muscle stretches 1.25 times as much per degree.

**Where it would be consistent to turn it on:**

| scenarios | on? | why |
|---|---|---|
| A41 | no | with 38 N/cm² the torque at 0° leaves the range the tension was chosen for |
| calibrated clones with the ankle fixed and the SOCDS muscle | no | the arm only multiplies the torque: spikes, forces, EMG and fractions of the maximum stay, and the absolute torque, already high with 61 N/cm², goes 25% further from people (A21) |
| E18 | no, provisional | in its favour, the reflex gain enters the range of people; against, the stiffness does not move, the gain can enter it by other paths (the strength of the Ia synapses, the mass of the spindle), and with 61 N/cm² the maximal torque of the clone, already high, would rise by 25%. The arm alone would be a fit to one measure |
| position task and clonus (E13 to E16, E19, E20, the ageing position task; E13 to E16 and E20 were withdrawn after 4.9.0, issue #195) | no | the muscles act on the joint by force times the square of the arm, 1.56 times with the 61 N/cm²; their commands and gains were found with the present arm (not run) |
| imposed ankle with the Hill muscle (E11, E12, E17, withdrawn after 4.9.0, issue #195) | no | E17 sets the stretch of the muscle by the angle, so the option would change the stretch it is compared at; E11 is of the tibialis anterior; E12 holds a torque with a command found for the present arm (not run) |
| the other public scenarios | no | they carry the arms of the works they come from |

**The choices that close the issue**, provisional as those of section 23.10 and open to revision by the
authors:

| item | choice | why | what would change it |
|---|---|---|---|
| arm and specific tension of the triceps surae | the pair of Arnold et al. stays: their arms with 61 N/cm² | the two errors make up for each other in the torque, and no pair meets every measurement: with the arm of people the torque of Stafilidis and Sickinger asks for about 30 N/cm², and the forces of Maganaris et al. and Morse et al. for 41 to 42 | the arm, the force and the torque measured in the same people |
| the 38 N/cm² | in A41 only, not in the profile of the ankle | alone they take half of the pair; in the profile they would move the force of every clone that uses it, and each command would be found again, with no measure known to come nearer people | the same |
| moment arm of the tibialis anterior | stays | Klein et al. measured 32.0 ± 6.3 mm, against a mean of 41.2 mm in the model over the same angles; the torque does not tell them apart, 26.0 to 26.3 N·m now and about 20 with their arm, both inside the 17.4 to 29.9 of people (section 23.6) | as above |

Since the forces of the profile do not change, the position tasks and the loops with afferents have
nothing to measure again.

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
the scenario `legacy-fatigue-mg`. They are of the order of the rates of Potvin and Fuglevand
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

`legacy-fatigue-mg` (B10) is that test on a pool of 20 units of the medial gastrocnemius, 10 S,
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
