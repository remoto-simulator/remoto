# The muscle, the torque of the ankle and the fatigue

Part of the [model notes](../../MODEL-NOTES.md). The sections are numbered across all the files of the
notes, so a section cited here and not found here is in the
[index of the sections](../../MODEL-NOTES.md#index-of-the-sections).

## In short

**What was found**

- The maximal contraction of a pool is its torque at the lowest rate of the tract at which every unit fires.
  In A11 and A12 it was 51.3 and 346.9 N·m until 4.11.0 (A11 now has none; section 46.2). Their "% MVC" was 0.37 and 0.52 of it, at 250 spikes/s,
  where no FF unit fires: a "30% MVC" was 10 to 18% (sections 23.6 and 46).
- At the level of people the units of these pools fire faster than theirs, and the torque fluctuates less: in
  the tibialis anterior half as much at 10 and 25% and a sixth at 50% (section 46.4).
- With the weight of the tract by size, the whole pool fires at rates of people: A19 in the tibialis
  anterior and, with a stronger afterhyperpolarization, A22 and A41 in the triceps surae (section 46.2).
- With the forces of the source, the triceps surae gives more torque than people. A41 takes a specific
  tension of 38 N/cm², chosen for their torque (sections 23.9 to 23.12), and version 2 of the ankle profile
  takes it too (section 46.5).
- Nineteen of the twenty constants of the force–length and force–velocity relations are those of the
  published human table; the twentieth is not in it (section 7).
- The force–length relation was measured from 0.68 to 1.32 of the optimal length, and the source has a
  force that resists the compression of the fibers under 0.70, which ReMoto has as an option. The Hill
  muscle stops the run where its pennation reaches 90 degrees, 0.47 in the soleus (section 7).
- The fatigue is an option. Each type of unit stays in the class of the units of the cat, but the fast
  ones decline too steadily, and none recovers (section 24).

**What it changes for who uses the model**

- Give a level in % of the maximal contraction of the scenario, which `python -m pyremoto maximal` measures,
  and read the rates that come with it: in A11 and A12 no person reaches them.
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

**In the public scenarios no active fibre reaches the limit** (issue #271). The velocity was read at every step of the 26 that have this muscle, over their whole
duration, with a copy of the engine `…-one1-exp1-num1` that only reads it: the results with and without the reading are the same, byte for byte, in the
scenario compared, `legacy-hill-muscle`. In L0/s, negative in the shortening:

| fibres | shortening, the fastest | lengthening, the fastest |
|---|---|---|
| active above 1%, after the first 100 ms | −2.2: LG at 1.02 s of `legacy-full-model` and at 2.07 s of `legacy-force-task` | 1.4: SOL in `legacy-clonus` |
| active above 1%, in the first 100 ms | −2.6: TA at 63 ms of `legacy-spindle-sinusoidal-stretch` | 0.1 |
| at rest, after the first 100 ms | −4.7: SOL in `legacy-ankle-impedance` | 12.1: TA in `legacy-ankle-impedance` |
| at rest, in the first 100 ms | −9.9: TA at 5.5 ms of seven scenarios | 31.8: SOL at 1.8 ms of the two of `ankle-perturbations` |

- **An active fibre shortens at a third of the limit at most.** In the perturbations of the ankle, the stretch reflex, the postural control and the ramp of
  `legacy-hill-muscle` it stays between −0.9 and 1.2 after the first 100 ms. The fastest are the start of the contraction of the force tasks, −1.5 to
  −2.2, the response to the pulse in `legacy-full-model`, −2.2, the release of the foot in the position tasks, up to −1.9, and the bursts of the clonus, up to −1.9.
- **At the start the muscle leaves its initial length** and passes the limit in the TA, before any fibre is active. The active force is then 0, so
  nothing negative enters the result. With a muscle at rest there is no active force to be negative at any velocity.
- **It is an edge case, not a current defect.** A scenario of yours with a faster movement of an active muscle can reach it: look at the velocity of the muscle.

This section said until 2026-12-31 that the velocities stay within ±1 L0/s, from one scenario of stretch.

`MuscleMechanicsTest` pins the table of constants and the behaviour; if anyone clamps the force at zero, the assertion fails on purpose, so that the
change gets discussed. There is precedent in the source itself for clamping: it adjusted `Vmax`
precisely because what happens at the extrapolated end should be plausible, and measured that doing
so does not alter the useful range.

**The muscle mass is integrated by semi-implicit Euler (engine `hill1`).** The slope of the
force-velocity relation acts as a damper on the muscle mass, λ = F_max·cos²α/(m·L_opt)·(a·f_L·∂f_V/∂v +
damping), and explicit Euler, which the original used, is unstable once λ·dt passes 2: in the soleus,
at the default step of 0.05 ms, from about 43% activation. The velocity now takes that damping
implicitly, linearised, which is stable at any activation, and the exported force and acceleration
are those of the state. `HillMuscleStabilityTest` pins it at the maximal command.

**The force-velocity relation switches formula at 0, as its sources do** (engine `hfv1`, issue #240). The two formulas meet at 0, where both
are 1. Cheng, Brown and Loeb (2000, Table 1) and Elias (2013, equation 15) use that of the lengthening above 0. Until the engine `inj1` ReMoto used
that of the shortening up to 0.1 L0/s, as the Fortran ReMoto_AIDP does. This section called it an open question until the reading of 2026-12-27
(issue #238).

- **A slow lengthening had too little force.** Over the isometric force, before and now, which is what the sources give:

  | velocity (L0/s) | slow fibres at the optimal length: before | now | slow fibres at 1.1 of it: before | now | fast fibres at the optimal length: before | now |
  |---|---:|---:|---:|---:|---:|---:|
  | 0.02 | 1.018 | 1.034 | 1.018 | 1.049 | 1.010 | 1.015 |
  | 0.05 | 1.045 | 1.079 | 1.045 | 1.114 | 1.025 | 1.036 |
  | 0.10 | 1.094 | 1.140 | 1.094 | 1.202 | 1.051 | 1.067 |

- **The jump at 0.1 is gone.** In the slow fibres the force went from 1.094 to 1.140 there at the optimal length, and to 1.202 at 1.1 of it. Now it has no jump at any
  velocity. Its slope still changes at 0, as in the sources: in the slow fibres at the optimal length, from 0.87 to 1.80 per L0/s.
- **The muscle no longer oscillates there.** The soleus alone with its tendon, at a constant activation of 0.30 and a step of 0.05 ms, stretched at 0.02 m/s: when the
  fibre passed 0.1 L0/s the acceleration reached 131 m/s², alternating between steps. Now it stays at 0.59 or less, and does not alternate.
- **Half the step gives the same.** The semi-implicit step takes the slope of the force at the start of each step, and that slope changes at 0. In the same ramp
  at 0.025 ms the force of the tendon at the end is 1128.703 N, against 1128.708, and the largest acceleration is 0.59 m/s² at both steps.
- **After a stretch the force takes about twice as long to relax.** The tendon then pulls the fibre, which lengthens slowly, now on the steeper formula. The soleus at
  5% of activation, after a stretch of the musculotendon of 0.1 mm in 5 ms, without the short-range stiffness (section 25.1); the rise of the force of the tendon,
  in N/mm:

  | | end of the stretch | 20 ms | 50 ms | 100 ms | 200 ms | 500 ms |
  |---|---:|---:|---:|---:|---:|---:|
  | before | 103.7 | 46.1 | 15.7 | 5.6 | 4.3 | 4.3 |
  | now | 108.4 | 71.4 | 40.1 | 17.3 | 6.0 | 4.3 |

  The static value is the same. With the short-range stiffness held, the force 100 ms later is 98.9 N/mm before and now.
- **`HillForceVelocitySwitchTest`** holds the values of the sources, the absence of a jump, the slow ramp and its half step. `HillShortRangeStiffnessTest` has the new
  numbers of the small stretch.
- **In the network of one scenario the effect is small.** `legacy-stretch-reflex` with version 3 of the ankle profile, a constant command and a stretch of 10° in 50 ms, seeds
  1 to 4, the switch at 0 against that at 0.1: the force of the soleus changes by 0.3% at most in any seed, before, during and after the stretch, and
  the spikes of its motoneurons by −2.8 to +0.5% during it. No change has the same sign in the four seeds. The shift of the EMG response could not be told from the
  noise with one stretch per seed.
- **The 26 public scenarios with this muscle** were run at their full duration with the engine `inj1` and with `hfv1`, one run each, and their outputs compared file by file.
  - **Two give the same, bit for bit:** `legacy-ankle-impedance` and `legacy-spindle-ramp-stretch`. Their muscles are never activated, and the relation multiplies
    only the active force.
  - **In eight no spike changes:** the six force tasks, `legacy-hill-muscle` and `legacy-spindle-sinusoidal-stretch`. In the force tasks the force of a tendon differs
    by 0.4% at most at any instant, and the torque by 0.1%. In `legacy-hill-muscle` the mean force of the tendon of the soleus rises by 0.5%.
  - **In sixteen the spikes change,** from the first lengthening of an active fibre on. After the first changed spike the network diverges, as it does with any change
    of one bit, so one run before and one after differ by the engine and by that divergence together. The mean force of a tendon changes by 2.7% or less and
    the spikes of the motoneurons by 1.5% or less, except in the three scenarios of clonus (up to 4.2% of the spikes) and in the 2 s of `legacy-full-model` (the force of the soleus, −6.3%;
    the spikes, −10.7%). The torque is that of the muscles; the angle is its standard deviation, where the joint moves by itself; the spikes are those of the motoneurons of the four muscles:

  | scenario | s | files that change | first difference (ms) | mean torque (N·m) | SD of the angle (°) | mean force of the tendons | spikes |
  |---|---:|---:|---:|---:|---:|---|---:|
  | `legacy-stretch-reflex` | 1.5 | 108 of 195 | 33 | −38.64 → −38.94 | fixed or imposed | SOL +0.9%, MG +0.1%, LG +0.6% | 14306 → 14236 (−0.5%) |
  | `legacy-full-model` | 2 | 191 of 255 | 36 | −13.19 → −12.41 | 2.02 → 1.99 | SOL −6.3%, MG +0.1%, LG 0.0%, TA −1.0% | 2587 → 2310 (−10.7%) |
  | `legacy-ia-feedback` | 5 | 44 of 55 | 35 | −26.27 → −26.36 | fixed or imposed | SOL +0.3% | 31763 → 31828 (+0.2%) |
  | `clonus` | 6 | 125 of 200 | 228 | −1.17 → −1.14 | 2.83 → 2.66 | SOL −1.1%, MG +0.3%, LG +0.3%, TA −0.3% | 1678 → 1607 (−4.2%) |
  | `legacy-clonus` | 6 | 125 of 201 | 250 | −3.17 → −3.24 | 3.38 → 3.42 | SOL +1.4%, MG −1.3%, LG −1.4%, TA +0.6% | 6214 → 6283 (+1.1%) |
  | `legacy-clonus-healthy-gain` | 6 | 104 of 199 | 237 | 0.14 → 0.13 | 1.49 → 1.50 | SOL +0.4%, MG −0.1%, LG −0.1%, TA +0.1% | 595 → 608 (+2.2%) |
  | `position-task-ageing` | 10.5 | 115 of 203 | 236 | −0.94 → −0.99 | 1.49 → 1.49 | SOL +1.0%, MG +0.3%, LG +2.7%, TA 0.0% | 20005 → 20068 (+0.3%) |
  | `legacy-position-task` | 12 | 125 of 203 | 235 | −1.23 → −1.20 | 1.42 → 1.42 | SOL −0.8%, MG +1.0%, LG +0.5%, TA 0.0% | 32187 → 32115 (−0.2%) |
  | `legacy-position-task-conduction-block` | 12 | 105 of 201 | 2069 | −1.11 → −1.12 | 1.42 → 1.43 | SOL +0.2%, MG 0.0%, LG 0.0%, TA 0.0% | 3644 → 3676 (+0.9%) |
  | `legacy-position-task-conduction-block-continuous` | 12 | 105 of 201 | 2261 | −0.89 → −0.81 | 1.44 → 1.44 | SOL −1.8%, MG +0.1%, LG +0.1%, TA −0.1% | 3168 → 3135 (−1.0%) |
  | `legacy-position-task-continuous` | 12 | 125 of 203 | 236 | −1.75 → −1.85 | 1.43 → 1.44 | SOL +2.0%, MG +0.8%, LG +1.3%, TA +0.1% | 30378 → 30557 (+0.6%) |
  | `legacy-position-task-demyelinated` | 12 | 125 of 203 | 78 | −1.54 → −1.46 | 1.44 → 1.44 | SOL −1.7%, MG +0.3%, LG −0.9%, TA −0.1% | 33397 → 33213 (−0.6%) |
  | `legacy-position-task-demyelinated-continuous` | 12 | 125 of 203 | 72 | −2.49 → −2.47 | 1.48 → 1.48 | SOL −0.4%, MG −0.2%, LG 0.0%, TA 0.0% | 34440 → 34205 (−0.7%) |
  | `legacy-postural-control` | 12 | 175 of 233 | 36 | −19.58 → −19.58 | 42.81 → 42.82 | SOL −0.8%, MG +0.9%, LG +1.0%, TA 0.0% | 20193 → 20195 (0.0%) |
  | `ankle-perturbations` | 22 | 122 of 199 | 35 | −7.87 → −7.94 | fixed or imposed | SOL +1.1%, MG 0.0%, LG +0.1%, TA +0.1% | 51157 → 51018 (−0.3%) |
  | `legacy-ankle-perturbations` | 22 | 137 of 199 | 35 | −8.58 → −8.78 | fixed or imposed | SOL +2.6%, MG 0.0%, LG +0.1%, TA +0.5% | 39668 → 39102 (−1.4%) |

- **What was measured again** (*added on 2026-12-29*, issue #237). Issue #240 corrected the engine and compared nothing with people. The rows of the validity matrix made with this muscle were measured once more on the engine of release 4.14.0: the stiffness and the reflex gain
  of the ankle perturbations (section 25.9), the clonus (section 28.2) and the EMG of the position task, whose three subjects move by 1.5 Hz at most. No row of the matrix compares the force tasks with people.

**Read against the sources** (issue #238, 2026-12-27). The rest of the Hill type muscle and the tendon are equations 9 to 16 and Tables 4 to 6 of Elias (2013) and
Table 1 of Cheng et al. (2000). As in that thesis, the acceleration leaves out the term of a pennate muscle in the square of the velocity, `v²·tan²α/l`:
0.17 m/s² in the soleus at 3.5 L0/s. The twitch of Raikova and Aladjov is that of the dissertation of Watanabe (equation 4.13): `motorUnitRaikova` takes the
half relaxation from the spike, and not from the peak, and the scenarios store it so. The moment arms are minus the derivatives of the lengths, within the rounding
of the coefficients. The muscle of distribution moments was not read: its paper was not at hand, and no public scenario uses it.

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
- **What the source has and the original left out** is a force that resists the compression of the thick
  filaments at short lengths, `FPE2 = −0.020·(e^(−21·(l − 0.70)) − 1)` of the maximal force under 0.70 in
  the human table of 2000. The paper of 1999 needed it under 0.75, and multiplies it by the activation,
  as the active force. With it, the two cancel at 0.54 of the optimal length, in the slow and in the
  fast fibers, so the fibers of the soleus would not reach 0.474. Without it nothing holds them: when
  the body falls in `legacy-postural-control` they shorten to 0.56 or 0.57, and to the limit with a
  stronger command (section 37.8): with twice its rate, in 12 s and with seed 1, the run stops at
  2658 ms.
- **That force is an option since engine `cmp1` (issue #209):** `hillCompression`, by muscle, with the
  strength, the rate and the length, `[0.020, 21, 0.70]` for the values of the human table, the same for
  the slow and the fast fibers. It is off in every public scenario, and without it no result changes, bit
  for bit. `HillCompressionTest` holds it to the formula of the source at five lengths.
- **Only the fall goes under 0.70.** The shortest length of the fibers in each of the 26 public scenarios with the
  Hill muscle, over the optimal length, without the force (whole duration, step 0.05 ms, seed 1 alone):

  | scenario | s | SOL | MG | LG | TA |
  |---|---|---|---|---|---|
  | `legacy-postural-control` | 12 | 0.564 | 0.606 | 0.583 | 0.968 |
  | `legacy-force-task-demyelinated` | 12 | 0.793 | 0.782 | 0.724 | — |
  | `legacy-force-task-continuous` | 12 | 0.792 | 0.780 | 0.724 | — |
  | `legacy-force-task-demyelinated-continuous` | 12 | 0.793 | 0.781 | 0.724 | — |
  | `legacy-force-task` | 12 | 0.793 | 0.782 | 0.725 | — |
  | `legacy-clonus` | 6 | 0.799 | 0.881 | 0.846 | 1.239 |
  | `legacy-force-task-conduction-block-continuous` | 12 | 0.833 | 0.943 | 0.867 | — |
  | `legacy-force-task-conduction-block` | 12 | 0.833 | 0.935 | 0.864 | — |
  | `legacy-position-task-demyelinated` | 12 | 0.899 | 0.904 | 0.836 | 1.239 |
  | `legacy-position-task` | 12 | 0.903 | 0.908 | 0.839 | 1.239 |
  | `legacy-position-task-demyelinated-continuous` | 12 | 0.891 | 0.903 | 0.839 | 1.239 |
  | `legacy-position-task-continuous` | 12 | 0.894 | 0.910 | 0.843 | 1.239 |
  | `position-task-ageing` | 10.5 | 0.901 | 0.910 | 0.844 | 1.239 |
  | `clonus` | 6 | 0.870 | 0.922 | 0.871 | 1.239 |
  | `legacy-position-task-conduction-block-continuous` | 12 | 0.889 | 0.938 | 0.875 | 1.239 |
  | `legacy-position-task-conduction-block` | 12 | 0.897 | 0.940 | 0.876 | 1.239 |
  | `legacy-full-model` | 2 | 0.940 | 0.952 | 0.900 | 0.979 |
  | `legacy-spindle-sinusoidal-stretch` | 20 | — | — | — | 0.919 |
  | `legacy-stretch-reflex` | 1.5 | 0.924 | 0.977 | 0.925 | 0.982 |
  | `legacy-ia-feedback` | 5 | 0.926 | — | — | — |
  | `legacy-ankle-perturbations` | 22 | 0.935 | 1.002 | 0.965 | 0.953 |
  | `legacy-clonus-healthy-gain` | 6 | 0.964 | 1.010 | 0.942 | 1.239 |
  | `legacy-hill-muscle` | 1 | 0.948 | — | — | — |
  | `ankle-perturbations` | 22 | 0.970 | 1.010 | 0.965 | 0.954 |
  | `legacy-ankle-impedance` | 2 | 0.970 | 1.010 | 0.976 | 1.002 |
  | `legacy-spindle-ramp-stretch` | 6.5 | 0.970 | — | — | — |

  In the others the force would be zero in the whole run. The closest are the force tasks, with the LG at 0.724;
  another seed was not run.
- **In the fall as published, the force changes almost nothing** (`legacy-postural-control`, seed 1, 12 s). The body
  passes −5° at 1744 ms and −90° at 3454 ms with it and without it. The fibers go under 0.70 only after that, from
  3524 ms in the soleus, with the body at −96°, and there the shortest length of the soleus is 0.564 without the
  force and 0.567 with it. In 3 s, with seeds 1 to 3, no fiber goes under 0.75, and the lengths, the angle and the
  torque are the same. The model has no floor, so what comes after −90° is not a fall of a person.
- **With twice the rate of the command, the force keeps the run going:**

  | seed | without the force | with it | shortest fibers with it |
  |---|---|---|---|
  | 1 | stops at 2658 ms | ends its 12 s | 0.537 in the SOL, MG and LG |
  | 2 | stops at 4296 ms | ends its 5 s | 0.537 in the three |
  | 3 | stops at 2728 ms | ends its 5 s | 0.537 in the three |

  The fibers stop where the force cancels the active one, and with half the step (seed 1, 3.5 s) at the same 0.537.
  They go under 0.70 with the body at −24 to −28° (seeds 2 and 3), long before −90°, so here the option matters
  from there on. No measure of people was compared with these lengths.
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

**The levels of this section are in % of the torque at 250 spikes/s**, 18.97 N·m in the tibialis anterior and
180.7 N·m in the triceps surae, 0.37 and 0.52 of what the whole pools give (issue #200). Section 46.3
gives the level they really were at, and section 46.4 the comparisons made again at the level of people. The example
below now has the calibration of the engine of 4.12.0, and gives the last tables of section 46.4 (issue #229); those of this section need an
engine until 4.11.0 and the example of that release.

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
subject's. Section 46.4 makes the comparisons in % MVC of sections 15, 17 and 23 again at the level
of the whole pool.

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
- The commands of the levels with the weight of the tract were not searched. Sections 15, 17 and 23
  keep A11 and its maximum; section 46.4 makes their comparisons again at the level of the whole pool.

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

**The clone** `maximal-contraction-triceps-high-tension` (A21; withdrawn after release 4.14.0, issue #194) is A12 with:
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
section 15). Those sections keep A12 and its maximum; section 46.4 makes their comparisons again.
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

## 46. The maximal contraction of the model, and the levels in % of it (issue #200)

**What is asked.** People are studied at a percentage of their maximal voluntary contraction (MVC). The levels of
the model were fractions of the torque at a command chosen beforehand, 250 spikes/s in A11 and A12, at which
most of the fast units are silent (section 23.6). A "20% MVC" of those scenarios is therefore not 20% of what
their muscle can give. This section sets one definition, gives the maximum of each configuration by it, and
says at which level the comparisons with people really were.

### 46.1 The definition

**The maximal contraction of a set of muscles, in a scenario**, is the mean torque from 1.5 to 2.5 s with the
descending tract in a Poisson process at a constant rate, at the lowest rate of a grid of 25 spikes/s at which
every motoneuron of those muscles is active in most of the seeds 1 to 5. The value is the mean over the five
seeds.
- A motoneuron is active with two spikes or more in that second, as in sections 23.7 and 23.8. Those that the
  scenario takes away (`motoneuronLoss`, the ageing of A24) are not expected to fire.
- Everything else is that of the scenario: the angle of the ankle, the muscle model, the forces, the
  afferents. So the maximum belongs to a configuration and a posture, and not to a muscle: at another angle it
  is measured again.
- The rates of the units are not in the rule. They are given with the maximum and read beside those of people,
  because a pool can need rates that no person reaches to fire whole.

`python -m pyremoto maximal` measures it (`maximal_contraction`, in the guide of scripting).

**Why most of the seeds, and not all of them.** The first form of the rule asked for every unit in every seed. In
A19 that gave 400 spikes/s with the seeds 1 to 3, as in section 23.7, and 475 with the seeds 1 to 5, because one or
two of the 350 units stayed silent in the seeds 4 and 5: the torque went from 26.31 to 27.90 N·m, 6% more, and the
median S unit from 34 to 39 Hz. A rule that asks for every seed rises with their number, without a new unit in
the pool. This change was made after seeing that result, and before measuring any other configuration.

### 46.2 The maximum of each configuration

The definition at 0°, step 0.05 ms, seeds 1 to 5, the SOCDS muscle. The rows A11, A12 and A25 were measured with
the engine of 4.12.0, and the others before `evt1` (releases until 4.11.0). In a strong contraction `evt1` takes 3 to 6% of the force of
the triceps (section 8.2), and the other rows were not measured again. **The row of A11 is not a maximum of the whole pool**: no rate up to 2000
spikes/s, the end of the search, makes it fire whole:

| configuration | tract, spikes/s | maximal torque (N·m), range of the seeds | median rate of the S, FR and FF units | 100% used until now (N·m) | that is, of the whole pool |
|---|---|---|---|---|---|
| A11, tibialis anterior as published (`inj1`) | 2000, 38 to 44 of the 50 FF units | 48.42 (47.58–49.58) | 67, 63, 44 | 17.46, at 250 | 0.36 |
| A19, and the tibialis anterior with the ankle profile | 400 | 26.31 (25.95–26.80) | 34, 34, 33 | 26.49, at 400 | 1.01 |
| A24, the ageing tibialis anterior, with the S units alone | 250 | 10.17 (10.09–10.29) | 24, —, — | 10.60, at 400 | 1.04 |
| A12, triceps surae as published (`jst1`) | 1650 | 355.21 (355.00–355.47) | 74, 73, 55 | 173.3, at 250 | 0.49 |
| A23, the ageing triceps surae, S and FR units alone | 300 | 140.77 (140.69–140.85) | 38, 28, — | 137.41, at 250 | 0.98 |
| A25, triceps surae with the continuous membrane (`jst1`) | 675 | 354.58 (354.35–354.88) | 144, 118, 55 | 173.3, at 250 | 0.49 |
| A21, triceps surae with the forces of Arnold et al. | 275 | 212.85 (211.84–213.94) | 34, 34, 34 | 219.6, at 300 | 1.03 |
| A22, and the triceps surae with the ankle profile | 275 | 191.62 (190.85–192.42) | 18, 21, 22 | 198.35, at 300 | 1.04 |
| A41, the same at 38 N/cm² | 275 | 109.25 (108.81–109.71) | 18, 21, 22 | 113.1, at 300 | 1.04 |

The rates are the median over the units, then the mean over the seeds; those of the triceps surae are of the
soleus, and the two gastrocnemii are within 2 spikes/s of them; in A23 the soleus has S units alone, and the
FR are of the gastrocnemii. A7 and A14 to A18 have the pools of A12, A13 those of A11, A20 and A29 those of
A19, A28 and A42 those of A22, and A26 and A27 those of A25.

- **A11 has no maximal contraction any more (issue #229).** Until 4.11.0 its whole pool fired at 850 spikes/s, with 51.33 N·m (50.64–52.24).
  With the engine of 4.12.0, 10 of the 50 FF units fire at 1000 spikes/s and 33 at 1500 (seed 1), and at 2000 all the S and FR units and 38 to
  44 of the FF, with 48.42 N·m. The examples of `pyremoto` take that torque as their 100% (section 46.4), so a level in % of it is of less than
  the whole pool. Until 4.11.0 the torque at 250 spikes/s was 18.97 N·m.
- **A12 changed with the engine.** The whole pool fires at 1650 spikes/s, with 355.21 N·m; until 4.11.0 it did at 600, with 346.88 N·m.
  Above 1500 spikes/s the search took one rate in two of the grid, 50 spikes/s apart, found 1650, and then measured 1625, where the pool
  is whole in 2 of the five seeds. The other rates left out would change the answer only if the pool were whole at one and not at the next.
  `pyremoto maximal` stops at 1000 spikes/s if not told otherwise: this pool needs `--to-hz 2000`.
- **A25 changed too.** The whole pool fires at 675 spikes/s, with 354.58 N·m; until 4.11.0 it did at 475, with 349.56 N·m.
- **The published pools have no maximal contraction at rates of people.** Until 4.11.0 they fired whole with the S units at
  68 to 70 spikes/s, against 28.1 ± 5.8 in the tibialis anterior (Rubinstein and Kamen, 2005) and 19.9 ± 7.3
  in the soleus (Kallio et al., 2013). The number is the maximum of the rule, and not a contraction of a
  person: it says how much of the pool a level uses.
- **With the continuous membrane the torque falls beyond that command** (until 4.11.0). The S units fired at 137 spikes/s at
  475, and part of the pool fell silent above it: 319 N·m at 575 spikes/s and 53 at 1000 (seed 1). The rule
  stops before that. With the engine of 4.12.0 it still rises at 775 spikes/s, the highest rate measured: 360 N·m, with every unit active (seed 1).
- **Three calibrated pools have one**: A19 (34 spikes/s, at the edge of one deviation of the people) and A22
  and A41 (18). A21 fires whole with the S units at 34 spikes/s and A23 at 38, above one deviation of the
  soleus of people.
- **The maximum of the calibrated pools hardly moves.** It is within 1 to 4% of the 100% that their sections
  used, which came from one or three seeds and mostly from a higher step of the grid. Their levels stay as
  they are.
- **The command makes a small difference.** The tract of the levels fires in a gamma process, and that of the
  maximum in a Poisson one: at 250 spikes/s in A11 the first gives 0.89 of the torque of the second (section
  15).

### 46.3 The level that each comparison really was at

**In the scenarios without calibration, a level in % MVC was a level in % of the torque at 250 spikes/s**:
18.97 N·m in the tibialis anterior, 0.37 of the maximum of section 46.2, and 180.7 N·m in the triceps surae until 4.11.0,
0.52 of the maximum it had then (180.4 in A7, A14 and A15, whose maximum has the window of issue #25). A "20% MVC" was 7% in the
first and 10% in the second. In the calibrated ones the old and the new maximum differ by 1 to 4%, and the
level by less than 2 points. In the two rows with `jst1` the 100% at 250 spikes/s is 173.3 N·m, measured with that engine.

| scenario (engines until 4.11.0, but for the two rows with `jst1`) | the level it names | mean torque (N·m) | % of the maximum used until now | % of the whole pool |
|---|---|---|---|---|
| A7 | — | 84.5 | 46.8 | 24.4 |
| A11 (plateau, seed 1) | 30% | 5.40 | 28.5 | 10.5 |
| A12 (plateau, seed 1) | 30% | 53.7 | 29.7 | 15.5 |
| A13 (peak, seed 1) | 20% | 3.73 | 19.7 | 7.3 |
| A14 | 10% | 24.5 | 13.6 | 7.1 |
| A15 | 30% | 63.7 | 35.3 | 18.4 |
| A16; A17; A18 (`jst1`) | 5; 10; 20% | 7.7; 17.4; 35.7 | 4.4; 10.0; 20.6 | 2.2; 4.9; 10.0 |
| A20 (peak, seed 1) | 20% | 5.13 | 19.4 | 19.5 |
| A22 (plateau, by its command) | 30% | 59.5 | 30.0 | 31.1 |
| A23, of its own maximum | 5% | 6.9 | 5.0 | 4.9 |
| A24, of its own maximum (peak, seed 1) | 20% | 2.10 | 19.8 | 20.6 |
| A25; A26; A27, the continuous membrane (`jst1`) | 5; 10; 20% | 7.7; 17.5; 35.5 | 4.5; 10.1; 20.5 | 2.2; 4.9; 10.0 |
| A28 | 30% | 59.3 to 61.1 | 29.9 to 30.8 | 31.0 to 31.9 |
| A29 | 20% | 5.5 to 5.7 | 20.8 to 21.7 | 20.9 to 21.8 |
| A42 | 30% | 60.5 to 61.9 | 30.5 to 31.2 | 31.6 to 32.3 |

- **The public scenarios keep their commands and their names.** Their text now says at which level of the
  whole pool they are.
- **The ageing models were compared at two levels.** The 5% of A23 is 4.9% of the units that are left, and the
  5% of the young model beside it in section 35, 77.35 spikes/s, is 2.6% of its whole pool. Section 46.4
  compares them at the same one.
- **The copies with the ankle profile (section 37.2)** took 198.4 N·m, 1.04 of their whole pool: those of A14
  and A15 were at 14 and 37% of it, and those of A16 to A18 at 5, 10 and 21%.
- **Two comparisons mixed two processes.** The levels come from the tract in a gamma process, and the 100%
  from one in a Poisson process, which gives more torque at the same rate. The definition keeps the Poisson
  process for the maximum, as in people the intervals are most irregular there; the levels are found by the
  torque, so the mix does not move them.
- **The loads of the position tasks are not levels of this kind.** G4 to G9 and the clonus carry 1.2 N·m,
  which the engine writes as 0.0152 of 79 N·m, and E3 to E6 11.9 N·m, 0.15 of it. The 79 N·m come from the
  original program and are the maximum of no pool. In G1 to G3 the contraction called maximal is the tract at
  250 spikes/s with the Hill muscle, about 0.58 of what the whole pool gives with it (104.1 of 180.3 N·m,
  section 23.6).

### 46.4 The comparisons made again at the level of people

**What was done.** The comparisons whose level changed by more than a few points were run again, with the same
scenario, the same measures and the same people, and the command at the rate that gives the level in % of the
whole pool (51.33 N·m in the tibialis anterior and 346.88 in the triceps surae, the maxima until 4.11.0; section 46.2). Only the rate
of the tract changes, and in the triceps surae its order, as in each section. Seeds 1 to 5, step 0.05 ms,
engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1`.
The end of this section has what three of them give with the engine of 4.12.0 (issue #229). The values of the other sections stay as they are, at the level of section 46.3. The rates come from a new
grid of constant commands; at the rates it shares with the grid of section 15 it gives the same torque:

| level, % of the whole pool | 5 | 10 | 20 | 30 | 40 | 50 | 60 | 70 |
|---|---|---|---|---|---|---|---|---|
| tibialis anterior, tract of A11 (spikes/s) | 128.9 | 154.1 | 199.8 | 238.4 | 291.4 | 417.2 | 637.3 | 793.7 |
| triceps surae, tract of A12 (spikes/s) | 85.7 | 102.7 | 128.9 | 152.9 | 178.9 | 253.2 | 402.2 | 567.4 |

**What it changes.** At the level of people the published pools work much harder than the tables of the other
sections say. The rows of the validity matrix whose verdict changed:

| measure | before, at the levels of section 46.3 | at the level of people |
|---|---|---|
| rate–force slope of the tibialis anterior, 30 to 70% | reproduced | above the people |
| rate at recruitment of the soleus and the medial gastrocnemius, A12 | reproduced | above the people |
| peak rate in the triangle of the tibialis anterior, 20% | reproduced | above the people |
| torque SD in plantar flexion, 10 and 30%, and near 47% | reproduced | below the people |
| CV and SD of the torque of the tibialis anterior, 10 to 50% | reproduced | below the people |
| CV of the force of the tibialis anterior, 15 to 30% | reproduced | below the people |
| order of the two gastrocnemii in the EMG, 10 to 50% | reproduced | the lateral above the medial |
| level of the EMG of the medial gastrocnemius, 10 to 40% | above the people at 30 and 40% | reproduces |
| synchrony of the units of the medial gastrocnemius | reproduced | below the people |
| CV of the torque of older over young adults, 2.5% | not run | reproduces |
| the same, 5% | open | above the people |

The others keep theirs, with other values. **All point the same way**: at the level of people these pools have
to fire their slow units fast enough to fuse, so the rates come out too high and the torque too smooth.
Section 15.1 and issue #160 looked for what makes the units of the tibialis anterior start too slowly; at
their level the larger gap is on the plateau.

**Recruitment and rate coding in the trapezoid (section 15).** A11 and A12 at the thresholds of the people, as
in the last table of section 15. The plateau reached 28.9 to 31.0% at 30% in the tibialis anterior and 29.5 to
30.1% in the triceps surae. The 80% of the tibialis anterior was not run: it takes 861 spikes/s, more than the
command of the maximum.

| muscle, level | side | plateau rate (Hz) | rate at recruitment (Hz) | rate–force slope (Hz per % MVC) |
|---|---|---|---|---|
| TA 30% | people | 14.2 [12.8–17.4] | 9.9 [8.3–13.2] | 0.53 [0.27–0.68] |
| | section 15, at 11% | 13.4 | 7.3 | 0.56 |
| | at 30% | 18.0 [17.8–18.5] | 8.7 [8.3–9.2] | 0.71 [0.70–0.72] |
| TA 50% | people | 18.4 [15.9–21.7] | 14.3 [9.8–15.4] | 0.41 [0.17–0.50] |
| | section 15, at 18% | 14.4 | 6.9 | 0.44 |
| | at 50% | 27.0 [26.6–27.6] | 9.1 [8.8–9.6] | 0.99 [0.91–1.04] |
| TA 70% | people, one subject | 22.0 | 13.7 | 0.32 |
| | section 15, at 26% | 16.7 | 6.7 | 0.32 |
| | at 70% | 42.1 [41.3–42.5] | 10.2 [9.8–10.7] | 0.97 [0.95–1.03] |
| SOL 10% | people | 6.9 [5.6–8.6] | 6.0 [5.1–6.0] | 0.46 [0.13–0.68] |
| | section 15, at 5% | 11.8 | 6.8 | 1.09 |
| | at 10% | 14.4 [14.3–14.5] | 7.6 [7.5–7.8] | 1.40 [1.32–1.42] |
| SOL 30% | people | 7.6 [7.2–9.6] | 7.2 [6.7–7.9] | 0.28 [0.19–0.38] |
| | section 15, at 15% | 13.6 | 8.0 | 0.61 |
| | at 30% | 16.8 [16.7–17.1] | 9.2 [8.9–9.4] | 0.74 [0.68–0.80] |
| SOL 50% | people | 9.9 [7.9–10.0] | 8.3 [5.0–8.6] | 0.21 [0.15–0.45] |
| | section 15, at 26% | 14.5 | 9.0 | 0.46 |
| | at 50% | 25.2 [25.0–25.4] | 11.1 [10.9–11.4] | 0.86 [0.80–0.90] |
| GM 10% | people | 8.6 [8.0–9.2] | 6.0 [5.7–7.5] | 0.59 [0.45–0.88] |
| | section 15, at 5% | 11.5 | 7.0 | 1.09 |
| | at 10% | 14.2 [13.4–14.4] | 7.4 [7.3–7.8] | 1.37 [1.32–1.46] |
| GM 30% | people | 10.5 [9.7–11.9] | 7.7 [6.4–9.0] | 0.35 [0.26–0.45] |
| | section 15, at 15% | 13.9 | 8.4 | 0.59 |
| | at 30% | 17.4 [17.0–17.6] | 9.1 [8.9–9.5] | 0.69 [0.66–0.75] |
| GM 50% | people | 13.5 [11.1–14.6] | 9.3 [7.0–10.0] | 0.33 [0.22–0.34] |
| | section 15, at 26% | 15.9 | 9.1 | 0.43 |
| | at 50% | 26.5 [26.0–26.5] | 11.3 [11.1–11.4] | 0.73 [0.67–0.77] |

- **The tibialis anterior now fires too fast, not too slowly.** On the plateau it is 4, 9 and 20 Hz above the
  median of the people at 30, 50 and 70%, above every subject, where section 15 found it at their rate or
  below. The slope agreed only at the wrong level: it is above every subject at 30 and 50%, and three times
  that of the one subject at 70%. The start comes closer: inside the people at 30%, and still 5 and 3.5 Hz
  below their median at 50 and 70%.
- **In the triceps surae the gap grows.** The plateau is 7.5 to 15 Hz above the people in the soleus and 5.6
  to 13 Hz in the medial gastrocnemius, against 4.6 to 6.0 and 2.4 to 3.4 Hz in section 15. The slope is 2.6
  to 4.1 and 2.0 to 2.3 times theirs, and the start 1.6 to 2.8 and 1.4 to 2.0 Hz above their median.
- **The thresholds do not change.** The median threshold of all the units is 0.16 to 0.23 of the level,
  against 0.34 to 0.86. With only the K largest units it is 0.49, 0.71, 0.76 and 0.66 in the tibialis anterior
  at 10, 30, 50 and 70% (people: 0.69, 0.51, 0.66 and 0.64) and 0.70 to 0.97 in the triceps surae.
- **A22 keeps its place.** Its 100% was 198.3 N·m, 1.03 of its maximum by the definition of section 46.1, so
  its 10, 30 and 50% are 10, 31 and 52%. The comparison of section 15.3 against A12 "as published" becomes
  wider, in favour of A22.

**ΔF in the triangle (section 17).** A13 with the series of its tract through the new grid, to 20% of the
whole pool in 10 s and back in 10 s. The torque peaks at 19.3 to 20.0% over the seeds.

| | section 17, at 7% | at 20% | young adults of OSF 3maut |
|---|---|---|---|
| units with 10 spikes; with a ΔF | 524; 382 | 859; 577 | 663; 244 |
| ΔF (spikes/s) | −0.08 [−0.59, 0.43] | −0.06 [−0.48, 0.38] | 4.23 [3.36, 4.98] |
| recruitment threshold (% MVT) | 4.2 [1.3, 8.9] | 4.1 [1.1, 9.3] | 6.4 [2.1, 11.1] |
| derecruitment threshold (% MVT) | 4.5 [2.5, 9.8] | 4.8 [1.8, 10.6] | 4.8 [2.9, 8.4] |
| rate at recruitment (spikes/s) | 5.5 [3.2, 7.4] | 7.2 [4.7, 9.1] | 8.6 [7.4, 10.2] |
| rate at derecruitment (spikes/s) | 5.1 [2.9, 6.9] | 7.1 [5.0, 8.7] | 6.1 [4.9, 7.2] |
| peak rate (spikes/s) | 14.3 [11.8, 16.2] | 19.1 [16.1, 21.2] | 15.3 [13.8, 16.9] |

- **ΔF stays at zero** (medians of the seeds −0.19 to 0.03), as it must with `gammaCa` 0.
- **The peak rate no longer agrees**: it is 3.8 spikes/s above the people, over their third quartile. The rate
  at recruitment comes closer, 0.2 below their first quartile. The numbers are those of A20 (18.9 and 7.3),
  whose level always was of its whole pool.

**The fluctuation of the torque and the common input (section 11).** `legacy-force-variability` with no slow
input, at constant commands, from 6 to 16 s; the median of the five seeds and their range. The people at 10,
30 and 50% are those of Hug et al. (2021); at 46.6%, the torque is that of Watanabe et al. (2013) and the
coherence that of the heel raise.

| level | torque reached (%) | torque SD (% MVC): section 11 | at the level | people | rate SOL, GM, GL (spikes/s) | ISI CV |
|---|---|---|---|---|---|---|
| 10% | 9.6 | 0.16, at 7% | 0.10 [0.09–0.12] | 0.15 [0.14, 0.17] | 15.6, 15.4, 15.2 | 0.05 |
| 30% | 29.8 | 0.31, at 18% | 0.19 [0.17–0.21] | 0.37 [0.30, 0.42] | 21.1, 21.1, 21.3 | 0.04 |
| 46.6% | 46.9 | 0.35, at 24% | 0.06 [0.05–0.08] | 0.46 (SD 0.18) | 27.7, 27.2, 27.3 | 0.03 |
| 50% | 50.0 | 0.37, at 31% | 0.06 [0.05–0.08] | 0.62 [0.48, 0.69] | 30.7, 29.8, 29.8 | 0.03 |

The torque SD of section 11 is in % of 180.4 N·m; in % of the whole pool it is about half of it.

| level | coherence from 1 to 5 Hz, SOL (units per group): people / ReMoto / all the units | GM | GL |
|---|---|---|---|
| 10% | 0.38 (3) / 0.11 / 0.75 | 0.65 (8) / 0.13 / 0.51 | 0.46 (1), one subject / 0.10 / 0.27 |
| 30% | 0.31 (2) / 0.11 / 0.85 | 0.60 (7) / 0.15 / 0.67 | 0.29 (2) / 0.11 / 0.45 |
| 46.6% | 0.23 (3) / 0.12 / 0.91 | 0.61 (7) / 0.16 / 0.78 | 0.56 (4) / 0.13 / 0.56 |
| 50% | 0.33 (2) / 0.11 / 0.92 | 0.55 (4) / 0.14 / 0.77 | 0.36 (1) / 0.11 / 0.56 |

- **The torque without a slow input fluctuates less than that of people at every level.** Section 11 found it
  inside the people at 10 and 30% and near 47%, and that was the wrong level and the wrong 100%. At 10 and 30%
  it is now two thirds and half of their median, below their first quartile in every seed. At 46.6 and 50% it
  is about a tenth, since the fused units there leave almost nothing to fluctuate.
- **That opens room for a slow input.** The paradox of section 11, that the force of ReMoto already fluctuates
  as much as that of people without the common input the coherence asks for, does not hold at their level. The
  depths of a slow input were not run again here.
- **The coherence of a few units stays at chance**, 0.10 to 0.16 within a muscle and 0.10 to 0.14 between two,
  and the units still fire faster (15 to 31 spikes/s, against 7 to 13) and more regularly (ISI CV 0.05 to
  0.03, against 0.10 to 0.18).

**The fluctuation of the torque from 10 to 80% (issue #25).** The same scenario at constant commands, with the
gamma orders of the 2013 study, seeds 1 to 5, 2 to 5 s.

| level | tract (spikes/s), order | torque reached (%) | torque SD (% MVC) | Watanabe et al. (2013), 11 subjects | torque CV (%) | rate SOL, GM, GL (spikes/s) |
|---|---|---|---|---|---|---|
| 10% | 103, 7 | 9.6 | 0.09 ± 0.02 | 0.15 ± 0.07 | 0.96 | 14.5, 14.3, 14.6 |
| 20% | 129, 5 | 19.7 | 0.12 ± 0.03 | 0.31 ± 0.19 | 0.62 | 17.6, 17.6, 17.5 |
| 30% | 153, 4 | 29.8 | 0.20 ± 0.04 | 0.31 ± 0.16 | 0.68 | 19.8, 20.0, 19.9 |
| 40% | 179, 4 | 40.0 | 0.14 ± 0.05 | 0.50 ± 0.19 | 0.36 | 22.6, 22.3, 22.3 |
| 50% | 253, 4 | 50.0 | 0.06 ± 0.01 | 0.46 ± 0.18 | 0.12 | 30.2, 28.6, 28.5 |
| 60% | 402, 3 | 60.3 | 0.09 ± 0.02 | 0.58 ± 0.27 | 0.15 | 40.5, 37.6, 37.3 |
| 70% | 488, 2 | 69.8 | 0.28 ± 0.04 | 0.77 ± 0.40 | 0.40 | 46.0, 40.0, 39.8 |
| 80% | 558, 2 | 79.9 | 0.47 ± 0.09 | 0.83 ± 0.31 | 0.59 | 50.4, 42.0, 42.3 |

- **The SD is below the mean of the people at every level**, inside one deviation of it from 10 to 30%, and
  outside from 40% on.
- **It does not grow with the torque.** The slope of the log of the SD on that of the mean is 0.41 (95% CI
  0.11 to 0.71 over the 40 runs), against 0.80 (0.63 to 0.97) in the people. But one line does not describe
  it: the SD falls from 30 to 50%, where the units fuse, and grows again from 60% on, where the order of the
  tract goes down to 3 and 2. The 0.62 of issue #25, with each level calibrated on its torque, was of levels
  in % of the torque at 250 spikes/s, which end at 42% of the whole pool.

**The torque of the tibialis anterior and the EMG of the triceps surae (section 23).** A11 and A12 with a
constant command, seeds 1 to 5, the people of sections 23.1, 23.2 and 23.5; median and range.

| tibialis anterior, level | side | torque reached (%) | CV (%) | SD (% MVC) | power below 1 Hz | median frequency (Hz) |
|---|---|---|---|---|---|---|
| 10% | people | 10.0 | 2.84 [2.04–5.40] | 0.287 [0.204–0.536] | 0.37 [0.22–0.50] | 1.9 [1.0–4.7] |
| | section 23.1, at 3.5% | | 2.87 | 0.270 | 0.65 | 0.8 |
| | at 10% | 9.8 | 1.47 [1.42–1.81] | 0.154 [0.135–0.178] | 0.53 [0.44–0.65] | 1.2 [0.8–1.4] |
| 25% | people | 24.7 | 1.70 [1.09–2.96] | 0.423 [0.268–0.754] | 0.51 [0.35–0.71] | 0.8 [0.6–1.2] |
| | section 23.1, at 9% | | 1.64 | 0.401 | 0.60 | 1.0 |
| | at 25% | 24.7 | 0.85 [0.74–1.09] | 0.208 [0.184–0.272] | 0.56 [0.51–0.59] | 1.0 [1.0–1.4] |
| 50% | people | 49.1 | 1.77 [0.91–3.29] | 0.874 [0.453–1.582] | 0.66 [0.55–0.77] | 0.6 [0.4–0.8] |
| | section 23.1, at 18% | | 1.24 | 0.605 | 0.53 | 1.2 |
| | at 50% | 50.7 | 0.28 [0.19–0.30] | 0.144 [0.098–0.154] | 0.49 [0.31–0.58] | 1.2 [1.0–1.4] |

The SD of section 23.1 is in % of 18.97 N·m; in % of the whole pool it is 0.37 of it.

- **The size of the fluctuations does not reproduce.** Section 23.1 found it inside the people at every level.
  At their level it is half of their median at 10 and 25% and a sixth of it at 50%, below every person but for
  one seed of five at 25%.
- **The spectrum does not either, as before.** The share of the power below 1 Hz stays near a half, and that
  of the people rises with the level. At 25% both measures are inside the people; at 10% the share is above
  every person, and at 50% it is below them.
- **The delay of the torque on the EMG** in the sinusoids is 112, 98 and 82 ms at 10, 25 and 50% (107 to 119,
  89 to 114 and 80 to 86), against 187 to 243 ms in three people and 0 to 44 in the fourth: a little farther
  from the three than the 117, 113 and 107 ms of section 23.2.
- **The EMG grows with the torque as before.** The exponent of the RMS is 0.81 [0.77–0.87], against 0.69
  [0.39–1.12]; the RMS at 10 and 25% is 0.25 and 0.54 of that at 50%, against 0.34 and 0.62.

| triceps surae, RMS in % of the maximal contraction | people GM | people GL | people SOL | MG | LG | SOL |
|---|---|---|---|---|---|---|
| 10% | 6.4 [2.6–13.7] | 3.8 [1.0–5.8] | 9.3 [3.6–16.2] | 8.6 | 8.6 | 13.8 |
| 20% | 11.8 [5.7–22.7] | 6.2 [1.8–12.5] | 15.2 [6.5–26.7] | 15.0 | 15.6 | 25.3 |
| 30% | 17.4 [10.2–28.8] | 9.8 [3.9–21.9] | 20.4 [8.1–38.6] | 19.6 | 21.6 | 34.6 |
| 40% | 23.7 [16.6–37.5] | 15.3 [7.8–31.8] | 27.6 [12.4–49.8] | 25.0 | 28.4 | 42.2 |
| 50% | 32.1 [22.6–46.3] | 23.7 [11.8–41.9] | 37.1 [18.5–61.0] | 34.8 | 43.3 | 49.1 |
| 60% | 42.6 [28.4–61.1] | 32.6 [17.3–62.1] | 46.3 [24.1–65.5] | 47.5 | 54.9 | 57.0 |
| 70% | 54.1 [40.0–73.9] | 49.8 [21.4–79.8] | 55.9 [39.2–89.9] | 58.9 | 66.2 | 63.1 |

- **The level of each head comes closer, and the order is lost.** The soleus and the medial gastrocnemius are
  inside the people at every level, where section 23.5 had the medial above every person at 30 and 40%. The
  lateral is above every person at 10 and 20%, and by a little at 50%, and no longer at 30 and 40%. But the
  lateral gastrocnemius is now level with the medial at 10% and above it from 20% on, where in the medians of
  the people it is the lowest.

**The ageing triceps surae (section 35).** Section 35 has the young model at 5% of the torque at 250 spikes/s,
which is 2.6% of its whole pool, and the old one at 4.9% of its own. Here each is at the same level of its own
maximum, 346.88 and 140.77 N·m; constant commands of order 7, seeds 1 to 5, 3 to 7.8 s. The old model has the
loss and the reinnervation of A23, and not its slow input unless said.

| level | tract, young; old (spikes/s) | CV of the torque, young (%) | old (%) | old over young | Tracy (2007), the abstract |
|---|---|---|---|---|---|
| 2.5% | 76.8; 66.4 | 2.13 [1.75–2.47] | 3.33 [2.89–4.09] | 1.57 | 1.54 |
| 5% | 87.2; 71.9 | 1.18 [0.99–1.50] | 2.69 [2.38–3.05] | 2.29 | 1.44 (1.78 and 1.24%) |
| 5%, the old with the slow input of A23 | 87.2; 71.9 | 1.18 | 3.28 [2.94–3.77] | 2.78 | 1.44 |
| 10% | 103.9; 79.5 | 1.00 [0.79–1.56] | 1.78 [1.59–2.05] | 1.78 | alike |

- **The loss alone gives more than the people have**, but for 2.5%. By the power law of section 35 the ratio
  is that of the maxima without the reinnervation to the power 0.52, 1.85 with these maxima and 1.33 with
  those of section 35; the mean of the three levels is 1.88.
- **The slow input of A23 has no gap to fill.** Its depth was fitted to bring the loss, 1.35 times, to the
  1.44 of Tracy. At the same level it takes the model farther from the people. Of the increase of the CV
  squared, from 1.42 to 10.84 %², the loss is 62% and the slow input 38%, against 55 and 45% in section 35.
- **The young model has the CV of the young people at 5%**, 1.18 against 1.24%, and the old one 1.5 times that
  of the old, 2.69 against 1.78%.
- **The old model has 41% of the strength of the young**, and not 76%: the units lost are the ones the old
  100% left silent.

**The spectrum of the EMG and the synchrony of the units (section 21).** A11 and A12 with a constant command,
seeds 1 to 5, 2 to 12 s. The torque reached 4.8, 9.8 and 19.9% in the tibialis anterior and 4.8, 9.9 and 19.8%
in the triceps surae; the 5, 10 and 20% of section 21 were 2, 4 and 7% of the whole pool in the first, and 2,
5 and 10% in the second. The median frequency of the EMG (Hz), mean ± standard deviation of the seeds:

| muscle | level | people | default MUAP | ReMoto_AIDP MUAP: section 21 | at the level | with the positions drawn (section 21.1), at the level |
|---|---|---|---|---|---|---|
| SO | 5% | 121.4 ± 18.6 | 171.6 ± 2.0 | 126.9 | 122.7 ± 1.4 | 122.4 ± 2.5 |
| SO | 10% | 120.3 ± 21.2 | 175.2 ± 11.5 | 122.7 | 122.2 ± 2.6 | 122.5 ± 5.7 |
| SO | 20% | 130.3 ± 23.0 | 172.4 ± 8.1 | 121.8 | 128.1 ± 7.2 | 126.7 ± 6.7 |
| MG | 5% | 122.9 ± 20.9 | 213.8 ± 5.9 | 134.1 | 150.6 ± 8.7 | 138.5 ± 8.4 |
| MG | 10% | 124.9 ± 20.4 | 215.3 ± 6.1 | 150.2 | 150.3 ± 7.0 | 133.4 ± 9.5 |
| MG | 20% | 135.7 ± 28.0 | 213.6 ± 2.2 | 151.9 | 146.9 ± 5.0 | 136.9 ± 9.1 |
| LG | 5% | 133.5 ± 23.0 | 207.6 ± 5.6 | 149.5 | 138.5 ± 8.1 | 151.3 ± 16.6 |
| LG | 10% | 136.1 ± 25.9 | 207.6 ± 4.2 | 139.5 | 142.7 ± 7.6 | 150.8 ± 16.4 |
| LG | 20% | 141.1 ± 35.5 | 216.9 ± 5.6 | 140.1 | 151.4 ± 11.3 | 145.0 ± 10.1 |
| TA | 5% | 96.5 ± 15.2 | 211.6 ± 7.8 | 144.1 | 146.1 ± 7.3 | 142.3 ± 10.1 |
| TA | 10% | 97.6 ± 18.0 | 224.8 ± 8.6 | 140.2 | 152.3 ± 7.5 | 143.6 ± 7.4 |
| TA | 20% | 99.8 ± 19.6 | 226.0 ± 2.6 | 153.5 | 154.6 ± 3.2 | 149.5 ± 6.5 |

- **The level hardly moves the median frequency, and the verdicts stay**, but for the medial gastrocnemius at
  5% with the preset positions, which goes beyond one deviation of the people, as it did at 10%. With the MUAP
  of the ReMoto_AIDP scenarios the soleus and the lateral gastrocnemius are inside one deviation at every
  level, and the tibialis anterior, the lowest in people, is 23 to 30 Hz above the soleus.
- **The synchrony of the soleus is less far from people at the same level.** At 10% its E is 0.0065, against
  0.0038 [0.0024, 0.0057], 1.7 times and not 2.4; that of the medial gastrocnemius is 0.0062, against 0.0118
  [0.0094, 0.0183], half. In the three muscles E falls from 0.0089–0.0097 at 5% to 0.0038–0.0041 at 20%.
- **The peak is as narrow as before.** E within ±1 ms is 0.87 to 1.27 of E, against 0.08 to 0.53 in people,
  and the coherency of the pairs from 100 to 200 Hz is 0.010 to 0.014, against −0.003 to 0.009.

**The force and the common input of the tibialis anterior (section 26).** A11 with a constant command and with
the best one of the grid of section 26.3, a slow modulation (d) of 1% and an oscillation of 15 to 30 Hz (b) of
2.5% of the rate; seeds 1 to 5, 2 to 32 s, the same seven people. The 15, 20, 25 and 30% of section 26.3 were
6, 7, 9 and 11% of the whole pool. Median [range] of the seeds; in the people, of the subjects:

| level | side | force CV (%) | coherence of the groups, 1–5 Hz | 15–30 Hz | runs inside the range on all four measures |
|---|---|---|---|---|---|
| 15% | people | 1.71 [1.14–4.58] | 0.61 [0.36–0.81] | 0.28 [0.08–0.48] | |
| | constant | 1.11 [0.96–1.63] | 0.11 [0.10–0.13] | 0.041 [0.040–0.042] | 0 of 5 |
| | modulated | 1.75 [1.57–2.62] | 0.29 [0.29–0.32] | 0.152 [0.134–0.169] | 0 of 5 |
| 20% | people | 1.36 [1.16–2.57] | 0.62 [0.15–0.76] | 0.32 [0.06–0.55] | |
| | constant | 1.15 [1.01–1.27] | 0.10 [0.09–0.14] | 0.039 [0.036–0.044] | 0 of 5 |
| | modulated | 2.04 [1.61–2.19] | 0.30 [0.28–0.32] | 0.128 [0.111–0.136] | 5 of 5 |
| 25% | people | 1.56 [0.97–3.83] | 0.65 [0.33–0.75] | 0.27 [0.11–0.42] | |
| | constant | 0.90 [0.76–1.19] | 0.11 [0.10–0.12] | 0.039 [0.036–0.040] | 0 of 5 |
| | modulated | 1.74 [1.43–2.07] | 0.34 [0.27–0.34] | 0.114 [0.109–0.119] | 3 of 5 |
| 30% | people | 1.73 [0.88–4.02] | 0.66 [0.33–0.74] | 0.29 [0.07–0.38] | |
| | constant | 0.87 [0.75–1.06] | 0.10 [0.07–0.10] | 0.036 [0.034–0.037] | 0 of 5 |
| | modulated | 1.72 [1.66–2.04] | 0.27 [0.26–0.29] | 0.093 [0.089–0.103] | 0 of 5 |

- **With a constant command the force is now too steady too.** The median of its CV is just below the least
  variable person at the four levels, and 7 of the 20 runs are inside the range; at the levels of section 26.3
  the medians were inside it, 1.16 to 2.09%. Both coherences stay below every person.
- **The modulated command comes closer to people than in section 26.3.** Its force CV is inside the range in
  the 20 runs, and the four measures are in 8 of them, against 1 of 12 there. What fails is always the
  coherence from 1 to 5 Hz, below every person at 15 and 30%.
- **The two still do not meet.** With d = 2% that coherence reaches the middle half of the people, 0.49 to
  0.61, and the force CV, 2.8 to 3.2%, goes above every person at 20% (2.57%), as in section 26.3. No command
  of the grid of 24 puts the three measures in the middle half; two put them in the range with seed 1, d = 1%
  with b of 2.5 and of 5%.
- **The units are farther from people.** They fire at 17.4 to 22.6 spikes/s with a CoV of 0.03 to 0.11,
  against medians of 10.8 to 11.8 spikes/s and 0.17 to 0.23.

**The three examples with the engine of 4.12.0 (issue #229).** The tables of this section are of the engine
above, until 4.11.0. `ankle_torque.py`, `ankle_emg_spectrum.py` and `corticomuscular_coherence.py`, which made
those of the torque and the EMG of section 23, of the spectrum of the EMG and of the force with the common
input, were calibrated again and run again whole, seeds 1 to 5, step 0.05 ms, engine
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1`.
They now give the numbers below, and not those above. The other comparisons of this section were not run again.

The 100% is 355.21 N·m in the triceps surae, the whole pool at 1650 spikes/s. In the tibialis anterior it is
48.42 N·m, the torque at 2000 spikes/s, the end of the search, and **not a maximum of the whole pool**: 38 to 44
of the 50 FF units fire there (section 46.2). With `--maximum 250` it is 173.31 and 17.46 N·m.

| level, % of that 100% | 5 | 10 | 15 | 20 | 25 | 30 | 40 | 50 | 60 | 70 |
|---|---|---|---|---|---|---|---|---|---|---|
| tibialis anterior, tract of A11 (spikes/s) | 127.4 | 151.2 | 174.7 | 195.2 | 214.6 | 232.6 | | 369.9 | | |
| triceps surae, tract of A12 (spikes/s) | 86.7 | 103.4 | | 130.4 | | 154.8 | 185.4 | 269.4 | 429.2 | 605.8 |

The mean of the seeds is within 1 point of every level, with both maxima.

| measure | until 4.11.0 | engine of 4.12.0 | people |
|---|---|---|---|
| TA, CV of the torque at 10, 25 and 50% (%) | 1.47, 0.85, 0.28 | 1.59, 0.93, 0.29 | 2.84, 1.70, 1.77 |
| TA, SD of the torque (% MVC) | 0.154, 0.208, 0.144 | 0.165, 0.236, 0.144 | 0.287, 0.423, 0.874 |
| TA, power below 1 Hz | 0.53, 0.56, 0.49 | 0.60, 0.61, 0.47 | 0.37, 0.51, 0.66 |
| TA, median frequency of the torque (Hz) | 1.2, 1.0, 1.2 | 1.0, 1.0, 1.2 | 1.9, 0.8, 0.6 |
| TA, exponent of the RMS of the EMG; RMS at 10 and 25% over that at 50% | 0.81; 0.25, 0.54 | 0.82; 0.25, 0.56 | 0.69; 0.34, 0.62 |
| TA, delay of the torque on the EMG (ms) | 112, 98, 82 | 118, 100, 87 | 187 to 243 in three, 0 to 44 in one |
| SOL, RMS at 10, 20, 30, 40, 50, 60 and 70% (% of the maximal) | 13.8, 25.3, 34.6, 42.2, 49.1, 57.0, 63.1 | 16.3, 29.3, 40.1, 50.3, 56.4, 65.6, 74.9 | 9.3, 15.2, 20.4, 27.6, 37.1, 46.3, 55.9 |
| MG | 8.6, 15.0, 19.6, 25.0, 34.8, 47.5, 58.9 | 9.8, 16.4, 22.0, 28.2, 38.9, 54.5, 65.1 | 6.4, 11.8, 17.4, 23.7, 32.1, 42.6, 54.1 |
| LG | 8.6, 15.6, 21.6, 28.4, 43.3, 54.9, 66.2 | 8.7, 16.1, 22.7, 31.5, 44.1, 58.1, 68.7 | 3.8, 6.2, 9.8, 15.3, 23.7, 32.6, 49.8 |
| median frequency of the EMG at 5, 10 and 20% (Hz), MUAP of ReMoto_AIDP: SOL | 122.7, 122.2, 128.1 | 122.4, 124.5, 127.7 | 121.4, 120.3, 130.3 |
| MG | 150.6, 150.3, 146.9 | 151.9, 151.2, 144.2 | 122.9, 124.9, 135.7 |
| LG | 138.5, 142.7, 151.4 | 140.0, 142.1, 150.5 | 133.5, 136.1, 141.1 |
| TA | 146.1, 152.3, 154.6 | 143.8, 154.5, 154.0 | 96.5, 97.6, 99.8 |
| the same with the positions drawn: SOL | 122.4, 122.5, 126.7 | 122.2, 122.2, 123.6 | 121.4, 120.3, 130.3 |
| MG | 138.5, 133.4, 136.9 | 136.7, 132.9, 139.5 | 122.9, 124.9, 135.7 |
| LG | 151.3, 150.8, 145.0 | 156.0, 150.2, 145.5 | 133.5, 136.1, 141.1 |
| TA | 142.3, 143.6, 149.5 | 141.5, 144.0, 150.0 | 96.5, 97.6, 99.8 |
| TA, force CV at 15, 20, 25 and 30%, constant command (%) | 1.11, 1.15, 0.90, 0.87 | 1.19, 1.15, 0.89, 0.95 | 1.71, 1.36, 1.56, 1.73 |
| the same with the modulated command | 1.75, 2.04, 1.74, 1.72 | 2.01, 2.13, 1.64, 1.76 | 1.71, 1.36, 1.56, 1.73 |
| TA, coherence of the groups from 1 to 5 Hz, constant command | 0.11, 0.10, 0.11, 0.10 | 0.10, 0.12, 0.10, 0.10 | 0.61, 0.62, 0.65, 0.66 |
| the same with the modulated command | 0.29, 0.30, 0.34, 0.27 | 0.31, 0.32, 0.29, 0.26 | 0.61, 0.62, 0.65, 0.66 |
| TA, coherence from 15 to 30 Hz, constant command | 0.041, 0.039, 0.039, 0.036 | 0.043, 0.042, 0.038, 0.036 | 0.28, 0.32, 0.27, 0.29 |
| the same with the modulated command | 0.152, 0.128, 0.114, 0.093 | 0.153, 0.125, 0.114, 0.089 | 0.28, 0.32, 0.27, 0.29 |

Medians of the seeds and of the people; those of the median frequency of the EMG are means.

- **One verdict is lost: the EMG of the soleus.** Its RMS in % of that of the maximal contraction is 1.15 to 1.19
  times the old one at every level, and comes out above every person from 10 to 40%, and by 0.1 point at 60%; it
  was inside at all of them. That of the medial gastrocnemius is still inside at every level. The lateral is above every person
  at 10, 20, 30 and 50%, and no longer level with the medial at 10%: it is below it there, as in people, and above
  it from 30% on.
- **The torque of the tibialis anterior is still too smooth.** Every seed is below every person, now also at 25%.
  The delay on the EMG and the spectrum keep what is said above.
- **With a constant command its force CV is at the edge of the people.** The median is just inside at 15 and 30%, where
  the least variable person has 1.14 and 0.88%, and just below at 20 and 25% (1.16 and 0.97%); 10 of the 20 runs
  are inside the range, and 7 were. Both coherences stay below every person.
- **With the modulated command (d = 1%, b = 2.5%) it is inside the range in the 20 runs, as before**, and the four measures are in 6 of
  them, all 5 at 20% and one at 15%; until 4.11.0 they were in 8, and 3 of those at 25%. What fails is again always the coherence from 1 to 5 Hz.
- **The two still do not meet.** Of the grid of 24 commands at 20%, three put the force CV and the two coherences in
  the range of the people with seed 1, and two did: d = 1% with b of 2.5 and of 5% at order 4, and now also b = 5% without d
  at order 1. None puts the three in their middle half.
- **The median frequency of the EMG keeps every verdict**, with the default MUAP too: 169.7 to 224.2 Hz. The
  synchrony between the units was not measured again.
- **The other two parts of `ankle_torque.py` say the same.** With 2000 spikes/s and the Hill muscle the
  tibialis anterior gives 24.12 N·m at −15° (45.82 with that of the scenario), 0.82, 0.60 and 0.36 of it at 30, 90 and 300 °/s, and its highest
  torque at −10°, as in section 23.6 with 1000.

**What this does not show.**
- **The rates needed are those of these pools, not of people.** From 50% on in the tibialis anterior and from
  60% on in the triceps surae the tract fires above 360 spikes/s, and the units fire above every person at the
  same level. A level of 70 or 80% there is a level of torque, and says little of the units.
- **The levels are those of a constant command.** In the trapezoid, the triangle and the sinusoid the torque
  follows the command with the calibration of the constant one.
- **The scenarios are not the runs of this section.** They keep their commands: their level is in section
  46.3.
- **What only section 11, 21 or 26 measured stays at its level**: the depths of a slow input, the EMG without
  the cross terms between the units, the spread of the delays of the tract, the continuous membrane and the
  search of `calibrate`.
- **One muscle or one group.** People reach a level with all the muscles that act on the ankle, and the model
  with one or three of them.

### 46.5 The maximal forces of version 2 of the ankle profile

| muscle | maximal force along the fibers (N) | specific tension (N/cm²) | sum of the twitch tensions of the SOCDS (N) | source | class |
|---|---|---|---|---|---|
| tibialis anterior | 674 | 61 | 674 | Arnold et al. (2010), as in version 1 | taken from another model |
| soleus | 2233.9 | 38 | that force times cos 28.3° | areas of Arnold et al., tension of section 23.10, as in A41 | tuned |
| medial gastrocnemius | 813.6 | 38 | times cos 9.9° | the same | tuned |
| lateral gastrocnemius | 377.5 | 38 | times cos 12.0° | the same | tuned |

The values for the engine are those of the diff of A41. Issue #202 puts them in the profile with the others;
the profile of today, the engine and the scenarios do not change. **The torque of the triceps surae then
counts as tuned**: the profile cannot be compared with people by it. The choice is provisional, and open to
the authors.

**Why 38 N/cm² now, when section 23.12 kept the 61.** That section left it to one clone because each command
of the profile would have to be found again and no measure was known to come nearer people. Neither holds any
more:
- **A level in % of the maximum does not move with the tension.** In the SOCDS the force of every unit has the
  same factor in a muscle, so the torque and its maximum change together, by nearly the same factor in the
  three muscles. Only what is set in N·m changes: a load, a background torque, a stiffness.
- **Three samples of men with the knee straight now say the same thing at 0°.** The triceps surae as 70 to 90%
  of the torque of plantar flexion (section 23.10), against the maximum of section 46.2:

  | people | plantar flexion (N·m) | 70%; 90% of it | at 61 N/cm² | at 38 N/cm² |
  |---|---|---|---|---|
  | Stafilidis and Sickinger (2019), 14 men | 126.7 ± 29.4 | 89; 114 | 191.6 | 109.3 |
  | Yacyshyn et al. (2017), 11 men, activation of 97 to 98% | 147.8 ± 18.7 | 103; 133 | | |
  | Lacourpaille et al. (2017), 12 men | 150.2 ± 29.5 | 105; 135 | | |

  With 61 the triceps surae alone gives 1.3 to 1.5 times the whole plantar flexion of these people. With 38 it
  is inside the 70 to 90% of the three.

**What would change it.** The two new samples have more torque than the one the 38 were chosen for: at 90%
they would ask for 46 to 47 N/cm², and the forces measured in people gave 41 to 42 (section 23.11). And the
arm of the model stays short, so 38 leaves the torque below people at 20° of dorsiflexion (section 23.10).
Issue #202 chooses the values as a whole, and issue #188 measures the reflex loop at a torque in N·m: both may
move it.

**Why the tibialis anterior keeps the 674 N.** Its share of the dorsiflexion is 57% (section 23.6). At 0° that
gives 21.6 ± 6.2 N·m in 15 men (van Schaik, 1992, total torque), 23.1 ± 6.7 in 26 men (Hussain and Frey-Law,
2016) and 18.4 ± 3.1 in 14 people (Cudicio et al., 2022), against 26.3 with the 674 N: inside one deviation of
the first two, and above the third. In the six people of Bradford et al. (2023) it is inside the range
(section 23.7). At 38 N/cm² the torque would be 16.4 N·m, also inside one deviation of the three. So these
data do not choose between the two, and the value with a source of its own stays.

### 46.6 What the maximum is without the weight of the tract by size

The exponent 1.75 of the profile, which makes each axon weigh more on the larger units, has no source, and
section 37.2 blamed it for the rows of the force variability that the copies of A14 and A15 lost. This is what
the maximal contraction is with it and without it, everything else being the profile:

| pool | tract, spikes/s | maximal torque (N·m) | median rate of the S, FR and FF units |
|---|---|---|---|
| tibialis anterior, with the weight | 400 | 26.31 | 34, 34, 33 |
| without it | 850 | 27.25 (26.89–27.74) | 70, 67, 47 |
| triceps surae, with the weight | 275 | 191.62 | 18, 21, 22 |
| without it | 600 | 204.74 (204.41–205.48) | 26, 30, 26 |

- **The torque is not lost: the rates are.** Without the weight both pools can still fire whole, and give 4
  and 7% more torque, but the tract has to fire a little over twice as fast.
- **In the tibialis anterior the weight is needed.** Without it the S units fire at 70 spikes/s, more than
  twice the 28.1 ± 5.8 of people. No contraction of that pool is both whole and at human rates.
- **In the triceps surae it is not needed by this measure.** The slow potassium conductance of A22 keeps the
  rates low: the S units fire at 26 spikes/s without the weight, inside one deviation of the 19.9 ± 7.3 of the
  soleus, and the order of the types stays.
- **The 128.3 N·m of section 37.2 are not the maximum without the weight.** They are the torque at 300
  spikes/s, 0.63 of it. So the copy of A14 without the weight, at 14% of them, was at 9% of what that pool
  gives.

**The force at the same level is as steady with the weight as without it.** The triceps surae of the table at
10 and 30% of each maximum, the tract in a gamma process of order 7 and 4, as in A14 and A15; seeds 1 to 5, 6
to 16 s; mean [range] of the seeds:

| level | pool | tract, spikes/s | SD of the torque (% of the maximum) | rate of the soleus (spikes/s) | CV of its intervals |
|---|---|---|---|---|---|
| 10% | with the weight | 100.0 | 0.109 [0.100–0.125] | 10.4 | 0.036 |
| | without it | 101.3 | 0.116 [0.093–0.155] | 10.5 | 0.035 |
| 30% | with the weight | 141.8 | 0.239 [0.174–0.291] | 12.8 | 0.027 |
| | without it | 146.0 | 0.218 [0.188–0.258] | 13.0 | 0.026 |

- **So section 37.2 blamed the wrong value.** Its copy of A14 without the weight had an SD of 0.163% of 128.3
  N·m, a torque that is not the maximum of that pool. The same SD is 0.10% of the 204.74 N·m of the whole
  pool.
- **Both are below people**: the first quartile of the 17 people of Hug et al. (2021) is 0.14% at 10% and
  0.30% at 30%. What takes these rows from the copies is not the weight, and this section does not say what
  does.
- **It is no reason to take the weight out of the profile, nor a source for its exponent.** The other row that
  section 37.2 gives to it, the median frequency of the medial gastrocnemius at 5%, was compared at 3% of the
  pool without the weight, and was not run again.
