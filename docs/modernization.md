# State at the end of the modernization

The documentation of the version in use is in [current-version.md](current-version.md). This page was
the plan of the modernization, *Next steps*, and is now its closing record: what was done, what stays open and whose decision each open thing is. The work is closed by issue #49
of the repository. Closed does not mean that every decision was taken: it means that each one that
is still pending is written down with what holds until it comes.

## What was done

1. **The models, ported and cleaned up** into `remoto-core` (records, a `sealed interface` for the
   families of models), in phases, each one with outputs identical bit for bit to the original
   engine:
   1. **Typed configuration, with no HSQLDB at run time.** Done: `br.remoto.core.model.config`.
   2. **The numerical core, slice by slice**: each family of models goes into `remoto-core` and the
      original engine starts using it at once, instead of a new engine in parallel that would only
      be comparable at the end (the three public scenarios load the same 83 classes). At each
      slice, the golden master, 1 × 4 threads and 1 s of the three scenarios check bit for bit.
      Done: pulse ion channels (`br.remoto.core.model.channel`: `SodiumChannel` m³h and
      `GatedChannel` for fast K n⁴, slow K q² and persistent Ca p) and synapses
      (`br.remoto.core.model.synapse`: `SynapseGroup`, Lytton's aggregation, `Synapse` and
      `SynapticDynamics`); randomness (`br.remoto.core.model.random`: `Rng`, `Draws` with the
      Gaussian draw from 12 uniforms, the gamma and the uniform ones, and `Gradient`, the
      interpolation of a parameter along the pool); the twitch of the motor unit
      (`muscle.AlphaTwitch`, the alpha function as a 2nd-order IIR, used by SOCDS and by Hill); and
      the EMG band-pass (`emg.BandPassFilter`). The original filter zeroed the first two samples of
      the raw EMG it received; that is now explicit in `LegacyOutputs`. The
      `ButterworthBilinear`, built in the joint models and never used, left them. And the membrane
      of the spinal neurons (`br.remoto.core.model.neuron`: `MotoneuronMembrane`, two compartments
      with the PIC in the dendrite, and `InterneuronMembrane`, one compartment): potentials,
      channels, synapses, leaks and the Runge-Kutta. The `Motoneuron` and `Interneuron` classes of
      the original were left as a shell, with the identity, the spike trains and the axon
      (latencies and antidromic collision). Two asymmetries of the original were kept: the order of
      the sum of the currents and the refractory test (`t − last > refractory` in the motoneuron,
      `t > last + refractory` in the interneuron), which in floating point are not equivalent. The
      "VsxVdot" recording at every stage of the Runge-Kutta is gone, a leftover of debugging that
      stored the injected current and reached no output. The modulating signals
      (`br.remoto.core.model.signal.Modulation`: constant, sinusoid, AM, square, ramp, triangle,
      trapezoid, random, gamma and `custom`) and the spikes of the descending tracts and of the
      noises (`br.remoto.core.model.tract.TractSpikeGenerator`: Poisson, gamma of whole order and
      Gaussian intervals, with the mean modulated on the interval or on the rate) went too.
      `ModulatingSignal` remains as the object the editor fills in and saves, and computes the
      values through `Modulation`; `NeuralTract` was left as a shell. The particularities of the
      original were kept: the sinusoid loses 7 after 120 s, the threshold of the gamma process is
      drawn at every reset, the reset records in the train an initial spike that reaches no
      synapse, and the integral of the rate of the gamma process does not go back to zero. The
      `custom` shape no longer stores in the signal the amplitude it uses (12.35 and then 13.75);
      the computed value is the same. The signal's `isActive(t)` and the tract's `setSignal`, which
      nobody called, are gone. The injected current
      (`br.remoto.core.model.stimulus.InjectedCurrent`, the fixed amplitude plus the signal) and
      the nerve stimulation (`stimulus.NerveStimulation`: 1 ms pulses with the period modulated by
      the signal, which adds to the frequency, and the paired train) went too. `Current` and
      `Nerve` were left as a shell; from `Nerve` went the test fields and methods nothing used. The
      nerve's signal is assembled with the start, the end, the amplitude and the frequency of the
      stimulus itself, and the paired train always uses the nerve's frequency (that of the paired
      one is not copied from the configuration): both things are the original's and were kept. None
      of the three public scenarios turns on a nerve or a current; the equivalence was checked with
      variants of 17 that do.
   3. **Afferents, motor units, muscles, proprioceptors and joint.** Done, with the same checking
      and eight more variants of 17 that swap the models through the scenario's `settings` field
      (Hill, Raikova, *DistributionMoments*, pendulum, position task, Prochazka spindle, linear and
      pre-defined distribution of the units). The models are fixed by the `ConfigurationDAO`
      (SOCDS, isometric ankle, Mileusnic spindle, Crago GTO), but the editor swaps them through the
      `settings`; with SOCDS and the isometric ankle the spindle is not even integrated.
      - `br.remoto.core.model.neuron.AfferentFiber`: the Ia, II and Ib fibers (nerve stimulus,
        firing from the receptor in a gamma process, conduction). The reset draws the thresholds of
        the three types, and the II fiber starts drawing with the order of the Ia after the first
        spike, as in the original.
      - `muscle.MotorUnit` (twitch parameters, the state the muscles advance, the
        Hermite-Rodriguez MUAP of the EMG and the position in the cross-section),
        `CriticallyDampedMuscle` (SOCDS), `HillMuscle` and `Tendon`, `RaikovaMuscle` and
        `DistributionMomentsMuscle` (which never computed force: it stays at 0). Hill computes the
        four stages of the Runge-Kutta and advances by Euler, and creates at every step a derived
        generator it does not use; both were kept, because they change the force and the sequence
        of randomness.
      - `receptor.MileusnicSpindle` (bag1, bag2 and chain fibers, with the bodies copied from the
        original by script; the chain gains are never assigned and stay at 0, unless the scenario asks
        for them with `spindleChain`, issue #197), `ProchazkaSpindle`
        and `CragoTendonOrgan`.
      - `joint.IsometricAnkle`, `InvertedPendulumAnkle`, `PositionTaskAnkle` and
        `MusculotendonGeometry` (the polynomials of length and moment arm, copied by script). In the
        isometric ankle the knee arrives in radians and is compared with 0 and 90, so that MG and LG
        only have coefficients with the knee extended; in the pendulum and in the position task it
        is in degrees. The last two compute the torques of the Runge-Kutta stages with the angle at
        the start of the step and draw the disturbance at every stage.

      Gone, unused: `Vestibular`, the spindle simulator of the old servlets
      (`br.remoto.servlet`, `br.remoto.spindle_simulator`) and the `javax.servlet` dependency. The
      classes of the original that remain in those packages keep only the sampling of the signals.
   4. **The engine runs on `remoto-core` alone, the editor saves without a database and
      `remoto-legacy-model` ceases to exist.** Done. What was left of the original (the
      `Simulation`, the `NeuronUpdater`, the factories, the classes of each element, the
      `Configuration` and the VOs) went to `br.remoto.core.simulation`, in UTF-8 and without the
      commented-out and dead code (the writing of the `.sim`, the static registry of simulations,
      the configuration of the old results screen, the `BasicDAO` and the `User`). Of the
      `ConfigurationDAO`, the reading was kept as `ConfigurationAssembler` and the writing as
      `ConfigurationTables`; the export of the old database reads `remoto.script` as text. HSQLDB
      left the dependencies. Before taking the original code out, the three public scenarios with
      1 s, the 30 configurations of the database with 100 ms and 18 variants of 17 (the muscle,
      joint and spindle models, the distribution of the units, the nerve, the injected current and
      the signals and distributions of the tracts) gave outputs identical, bit for bit, to those of
      the original code; the editor's saves (without editing, editing every screen and reopening)
      gave the same tables in the 33 configurations; and the export without HSQLDB gave identical
      files in the 30. The tests that compared with the DAO through HSQLDB became golden masters
      generated by it. The UML diagrams of the original code are in `docs/uml-original/`.

      Afterwards, the `remoto-legacy` module, which had been left as an adaptation only, was
      dissolved: the engine (`LegacyEngine` and the conversion of the scenario) and the reading of
      the old database (`LegacyDatabase`) went to `br.remoto.core.engine.legacy`, and the editor to
      `br.remoto.web.editor`, its only user. The conversion of the scenario's `legacy` field
      stopped using Jackson, and `remoto-core` is still free of dependencies. The names recorded in
      the scenarios (`"engine": "legacy"`, the `remoto-legacy-db/1` format and the engine version)
      did not change, and the result is still the same, bit for bit.
2. **Performance of the original engine.** Done: see "Performance" in
   [Original engine](current-version.md#original-engine-legacy).
3. **Python client, export to Neo and NWB.** Done: the package `pyremoto`, in `python/` (see its
   README).
4. **License of the project.** Done: MIT, in `LICENSE`.
5. **A results screen with everything the old site's had.** Done: see
   [Results screen](current-version.md#results-screen).
6. **A single engine and more experiment scenarios.** Done: the provisional engine left, and
   `scenarios/` gained four experiments from the old database (14, 16, 18 and 19) and
   `legacy-full-model`; 24 and 42 now have their tracts in Poisson. See
   [Public scenarios](current-version.md#public-scenarios).
7. **No login, with export and import of scenarios.** Done: see
   [No login and no database](current-version.md#no-login-and-no-database). Gone are the OIDC login (ORCID, GitHub),
   the test users, the profiles, account deletion and the sharing links (the exported file plays
   that part); and in came the limit of simulations per origin address and the ceiling of the
   queue.
8. **Order of the gamma process of the tracts.** Done: the editor stores the *Std* of the tracts in
   the `settings` (`tractStd`), and a gamma tract with an order fires; see
   [Scenario editor](current-version.md#scenario-editor).
9. **More configurations from the old database.** Done: those that had gamma tracts (25 to 28, 32,
   34 to 36, 38, 39, 41 and 44) were published with Poisson, and the *Position Task* ones with the
   ankle in position task; see [Public scenarios](current-version.md#public-scenarios).
10. **Data that survives restarts.** Done: the area stopped depending on the session (which lived
    only in the server's memory and, on stopping, erased the areas) and came to be identified by a
    30-day cookie; see [Areas and the cookie](current-version.md#areas-and-the-cookie).
11. **A site in two languages.** Done: English and Portuguese in the application and in the
    presentation, from the browser's language and with a selector on every page; see
    [Languages](current-version.md#languages).
12. **What the Fortran versions have, brought here.**
    [projectFR](https://github.com/rnwatanabe/projectFR) (R. N. Watanabe, last commit in December
    2019) is a version of ReMoto in Fortran. The core of the models coincides with that of this
    version (the Hill muscle of *Virtual Muscle* with type I and II fibers, SOCDS with saturation,
    the Mileusnic spindle, the GTO of Lin and Crago, the Hermite-Rodriguez EMG with attenuation and
    widening, synapses with dynamics, gamma tracts, antidromic collision, interneurons, inverted
    pendulum); here there is, in addition, the active dendrite with the PIC (there it is passive),
    the Raikova and distribution-moments muscles, the Prochazka spindle and the position task.

    [ReMoto_AIDP](https://github.com/oliveiramarina/ReMoto_AIDP) (M. C. de Oliveira, with R. N.
    Watanabe and A. F. Kohn, last commit in September 2022) starts from projectFR and adapts it to
    the study of demyelinating diseases (Oliveira, Watanabe and Kohn, 2022, *Journal of Neural
    Engineering* 19:056022). It takes to Fortran precisely three things this version already had —
    the position task (`jointAnklePositionTask.f90`, with the same inertia of the foot, (4/3)·m·d²,
    as `PositionTaskAnkle.java`), the twitch of Raikova and Aladjov (2002) as an activation model
    and the fix of the force-velocity of the Hill muscle, in which projectFR had lost the
    multiplication of the numerator by the velocity and its unit — and adds two things that were
    not here: the conduction velocity of each axon drawn from a truncated Gaussian (here the
    distribution along the nucleus is the original's ramp, with an optional coefficient of
    variation; the draw from there became an option, `axonVelocityDistribution`, issue #86) and the
    conduction block of a fraction of the motor nucleus. The force and position
    tasks from there, with the three subjects, are the ReMoto_AIDP scenarios. What was missing here:
    - [x] **Imposed ankle angle**: the angle follows a given trajectory (a perturbation), and the
      length of the muscles and the spindles follow it (the *ImpedanceAnkle* example from there).
      Done: the *Imposed angle* joint model and the signal of the *Joint* screen; an example in the
      `legacy-stretch-reflex` scenario.
    - [x] **Fusimotor drive varying over time**: the dynamic and static γ firing as signals, and
      not constants (the *PosturalControl* example from there varies them as a ramp). Done: the
      signals of the *Proprioceptors* screen (the old *Muscle Spindle*).
    - [x] **Nerve stimulus with a configurable pulse width** and a leaky-charge threshold (the
      intensity-duration curve), as an option; the default is still the original's (a 1 ms pulse, a
      current threshold). Done: the new part of the *Nerve Stimulation* screen.
    - [x] **Configurable gamma order of the afferents** per type (Ia, Ib, II) and muscle; here it
      was fixed in the code (25, 30 and 400). Done: the new part of the sensory fibers screen.
    - [x] **Axon with nodes of Ranvier** for motoneurons and afferents: internodes and nodes with
      fast and persistent sodium, fast and slow potassium, h current and an ionic pump; here the
      axon was a conduction delay with a threshold. Done at the stimulus point, with Bostock's
      model and the parameters of Howells et al. (2012): the *Node of Ranvier* threshold option, on
      the *Nerve Stimulation* screen. Conduction is still a delay (there, a chain of nodes can
      replace it), and the spikes from the soma and from the receptor do not pass through the node.
    - [x] **Connections that weaken with distance** in any pathway (the weight
      `dec / (dec + distance²)`); here it was only between motoneurons and Renshaw cells. Done: the
      *Distance decay* column of the *Synapses - connections* screen, with positions for afferents and
      tracts.
    - [x] **Batch protocols**: sweeping a parameter over several simulations, such as the
      recruitment curve of the H reflex and the M wave (stimulus intensity), the conditioning of
      the H reflex (conditioning-test interval) and force variability (descending command). Done on
      the command line: `remoto sweep`, with the three ready protocols
      and arbitrary batches (see [Batch protocols](current-version.md#batch-protocols)); the site does not have them
      yet.
    - [x] **Tract command as an arbitrary rate series**, besides the ready-made shapes (sinusoid,
      AM, ramp...). Done: the *series* modulation of the *Descending Commands* screen.
    - [x] **Conduction block** of a fraction of the motor axons of the nucleus, counting from the
      slowest (ReMoto_AIDP sets the velocity of the blocked ones to zero, and subject S2 of the
      tasks blocks 65%). Done: the *Conduction block* part of the motoneuron screen
      (`axonConductionBlock`), with the `legacy-force-task-conduction-block` and `legacy-position-task-conduction-block` scenarios.

    Those that change the model live in the `settings` (see *Fields the original DAO did not store*,
    in the Editor), and without them the simulations are the same as before. Two things those
    versions have were not brought: see *What stays open*, below.

    projectFR and ReMoto_AIDP are GPL-3 and this version is MIT. Both come from the same research
    group as this version, and on 2026-12-12 Rogerio decided that their code may be brought here
    when needed; the formulas of the options of issue #85 come from the sources of ReMoto_AIDP.
13. **The scientific additions of ReMoto 4**, each one an option that the published scenarios do
    not turn on, so that none of them changed:
    - the motoneuron with continuous channel kinetics, and the neuromodulation level that scales
      its persistent calcium current (issues #10 to #13), with the scenario of bistability and
      self-sustained discharge built on it (#17);
    - the calibration of the descending command for a target force (#24) and the script of the
      recruitment and variability curves per level of maximal contraction (#25);
    - the EMG noise in layers, the measures CV₂ and geometric coverage, and the guide page on using
      ReMoto outside the browser (#21 to #23).
14. **The checks that hold all of it**, besides the golden masters of
    [Guarantees](current-version.md#guarantees-tests-in-brremotocoreenginelegacy-those-of-the-editor-in-remoto-web):
    every public scenario for 40 ms on each push, with sanity checks (#45), and for its whole
    duration once a week, with the two documented conditions of the bistability (#46); the two
    membranes of the motoneuron against the integration step (#47, `MODEL-NOTES.md`, section 2.1);
    and the editor marking, checked against the engine, each parameter that the model choices of
    the scenario leave unread (#48).

## What stays open

Not done, and nobody's decision but the maintainers'. None of these was started:

- **Parameter sweeps in the web application.** The command line has them (`remoto sweep`, see
  [Batch protocols](current-version.md#batch-protocols)); the site repeats a scenario over several
  seeds (issue #76), and nothing else.
- **The muscle force off the simulation's thread**, separating what draws at random (spindle,
  disturbances) from what does not: the next gain in [Performance](current-version.md#performance).
- **An integrate-and-fire motoneuron** (without ion channels), for fast simulations, as projectFR
  has.
- **Requiring pull requests on `master`**, which is what lets the project receive outside
  contributors. Issue #5 closed on 2026-12-07 with a lighter protection: repository rules forbid
  force pushes to `master` and its deletion, and moving or deleting a `v*` tag. Work still goes
  straight to `master` while there is a single developer; pull requests become required with the
  first outside contributor. Each release is made by tag when the maintainers decide
  ([RELEASING.md](../RELEASING.md)).

## What waits for other people

No option is preferred here and there is no deadline. Each line says what holds until the decision
comes, and nothing changes in the code without it.

| Subject | Where | What holds meanwhile |
|---|---|---|
| A second owner of the GitHub organization | issue #3 | The repository moved on 2026-12-09 to the organization [remoto-simulator](https://github.com/remoto-simulator), which has one owner so far. |
| A second machine, to separate test from production | issue #8 | There is one instance, production, updated by tag. |
| The final address of the site | issue #8 | The repository is at its final address, `github.com/remoto-simulator/remoto`; the address of the site is still provisional, and a paper should not fix it before that decision. |
| Gamma process orders of the original works | the publications | The scenarios that had gamma tracts are published with Poisson. If the orders are recovered, they can go back to gamma, with the `tractStd` (see [Scenario editor](current-version.md#scenario-editor)). |
| Constants and defaults of the EMG noise in layers | issue #21 | They are choices of the implementation, documented, waiting for the review of the authors of the model. |
| The two choices of the geometric coverage (Scott's rule for the band; each density divided by its own peak) | issue #22 | They stay as they are, described in the CHANGELOG, until the authors of the measure confirm them. |
| Modeling questions: every behavior of the engine that was measured and left as a question | [MODEL-NOTES.md](../MODEL-NOTES.md) | The engine stays as it is, each number with the condition it was measured under, and no published scenario changes without an answer. |
| The first scientific review recorded in a pull request | [CONTRIBUTING.md](../CONTRIBUTING.md), section 7 | The protocol exists; no pull request had a recorded scientific review so far. |
