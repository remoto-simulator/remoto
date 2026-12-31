package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.util.SpillScope;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs the original models of ReMoto (motoneurons, interneurons, synapses, muscle, spindle, GTO,
 * joint) inside the present platform.
 *
 * <p>The numerical code is that of the old site, with two differences: the randomness, now derived
 * from the seed of the scenario ({@link Rng}), which makes each run reproducible; and the correction
 * of the decay of the synaptic conductances (today {@code SynapseGroup}, in remoto-core), which since
 * 2016 stayed frozen between one event and the next.
 *
 * <p>The neurons of each step can be updated by several threads ({@code NeuronUpdater} in the
 * model), with exactly the same result as the sequential loop.
 */
public final class LegacyEngine implements SimulationEngine {

    /**
     * The identity of the engine, written into the provenance of every run. <b>Results of
     * different versions are not comparable</b>, which is why every correction that changes a
     * result adds a suffix:
     *
     * <ul>
     *   <li>{@code 2b5}: the original code, "remoto2b5";</li>
     *   <li>{@code rng1}: the seeded random source, in place of {@code Math.random()} and of
     *   {@code new Random()} without a seed;</li>
     *   <li>{@code syn1}: the correction of the synaptic decay, which went back to the closed-form
     *   solution of Lytton (1996) in place of the integration step in {@code t − t0};</li>
     *   <li>{@code syn2}: synaptic events in the same step no longer lose charge: the aggregation
     *   in {@code SynapseGroup} accumulates the contributions instead of overwriting them. It
     *   changed the force by +17.3% at the default step;</li>
     *   <li>{@code int1}: the spike instant is interpolated inside the step, instead of being
     *   rounded to the grid;</li>
     *   <li>{@code strict1}: transcendental functions go through {@code StrictMath}, so that the
     *   output is the same on every architecture. It moved the output on x86-64 as well: eleven
     *   golden-master references had to be regenerated.</li>
     *   <li>{@code nrv1}: the signal that modulates the frequency of a nerve stimulation takes the
     *   modulating columns of the configuration, not the window, amplitude and frequency of the
     *   stimulus. Before it, a nerve with a modulation shape stimulated at its frequency plus its
     *   amplitude in mA, and the declared modulation never acted. Of the public scenarios, only
     *   {@code legacy-antidromic-stimulation} has one: 80 Hz before, now 60 Hz and 120 Hz from
     *   200 ms, as its description says.</li>
     *   <li>{@code hill1}: the Hill muscle advances by semi-implicit Euler, with the slope of the
     *   force-velocity relation taken implicitly. It advanced by explicit Euler, which is unstable
     *   when that slope, acting as a damper on the muscle mass, makes λ·dt pass 2: in the soleus,
     *   at the default step of 0.05 ms, from about 43% activation. The muscle then oscillated with
     *   a period of two steps, its exported force alternating by ±20% and its acceleration by
     *   ±800 m/s², and the Mileusnic spindle answered that acceleration with Ia bursts of 450 Hz.
     *   The exported force and acceleration are now those of the state, not of a trial point.</li>
     *   <li>{@code gam1}: a gamma order that is not a whole number is a gamma process of that
     *   order. The draw of the threshold ({@code Draws.gamma}) ran only the whole part of the
     *   order with the scale of the whole of it, so a tract of order 2.5 fired 1.25 times as fast
     *   as its mean interval declares, with the variation of order 2, and an order between 0 and 1
     *   fired on every step. A whole order draws the same numbers as before, and no public
     *   scenario has another, so no reference changed. Order 0 is still the mute tract of the
     *   original.</li>
     *   <li>{@code ap1}: in the continuous-kinetics membrane of the motoneuron a spike is an action
     *   potential, the upward crossing of 40 mV above rest. It was any step with the soma above
     *   the threshold of the pulse model and outside the refractory period, so a soma held above
     *   that threshold by a plateau reported 200 spikes per second with no action potential: 45%
     *   of the spikes of {@code legacy-bistability}, the only public scenario with that
     *   membrane and the only reference that changed. The pulse membrane is untouched.</li>
     *   <li>{@code trc1}: a synapse from a descending tract to the Renshaw cells is built when its
     *   line in the table of synapses is on (issue #78). The original built none, whatever the line
     *   said. The six lines are off in every public scenario, and the new loop draws a random number
     *   only for a line that is on, so no reference changed; a scenario that turns one on now gets
     *   that pathway. Its values (gmax 600 nS, E +70 mV for CM and RBE, 500 nS and −16 mV for RBI,
     *   75% connectivity) are those of the table, provisional until the authors of the model check
     *   them.</li>
     *   <li>{@code gnp1}: the persistent sodium of the continuous-kinetics membrane runs along the
     *   pool by default, from 0.43 mS/cm² at its first motoneuron to 0.67 at its last, as in the
     *   parameter set that the MyoGen simulator calls NERLab (issue #79). It ran over that whole range
     *   in each type, from the first to the last of the S, then again in the FR and in the FF, so
     *   the largest S had 0.67 and the smallest FR, with the same soma, 0.43. Only the
     *   continuous membrane reads it; of the public scenarios, only {@code legacy-bistability}
     *   has it, and its references changed (one unit fewer firing at the trough, 325 instead of
     *   326). The ends of the old default, written in the settings ("persistentSodium", 0.43 to
     *   0.67 in each type), give the results of before, bit for bit.</li>
     *   <li>{@code rate1}: when the signal of a descending tract adds to its rate ({@code MOD_TYPE}
     *   "rate"), a rate that goes negative gets the interval of a rate of zero, 2000 ms. The
     *   original took the reciprocal of the negative rate, a negative interval that the 0.5 ms floor
     *   turned into 2 kHz: a sine of 40 Hz on a plateau of 20 Hz made one fibre fire 681 times in
     *   1 s, against about 25 now. No public scenario reaches a negative rate (their sines stay
     *   above 36 Hz), so no reference changed.</li>
     *   <li>{@code fw1}: the F wave, as an option (scenario settings "recurrentDischarge", issue
     *   #125): an antidromic invasion of the soma sends, with the probability given for the pool, a
     *   discharge back down the axon, 1 ms after the invasion, with the collisions of a spike of the
     *   soma. Each motoneuron draws from a generator of its own, derived from the seed of the run
     *   ({@code Rng.independent(String, int)}), so no other draw changes. Without the setting the
     *   invasion stops at the soma, as in the original, and no reference changed.</li>
     *   <li>{@code fat1}: the fatigue of the motor units, as an option (scenario settings
     *   "muscleFatigue", issue #105): the model of Potvin and Fuglevand (2017) with a fatigability
     *   per type of unit; the capacity of a unit falls with its activation, its force is multiplied
     *   by the capacity, and its twitch slows by 0.379 times the percentage lost. Without the setting
     *   no unit tires, as in the original, and no reference changed.</li>
     *   <li>{@code srs1}: the short-range stiffness of the Hill muscle, as an option (scenario settings
     *   "hillShortRangeStiffness", issue #144): a force in parallel with the active element, gamma
     *   times the active force times the stretch from a reference length, after De Groote, Allen and
     *   Ting (2017), none in shortening and constant past a critical stretch, the reference following
     *   the fiber with a time constant. Without the setting the Hill muscle has none, as in the original, and no reference
     *   changed.</li>
     *   <li>{@code jnt1}: the joint of the position task, as an option (scenario settings
     *   "jointTorqueSignal" and "positionJoint", issue #109): an external torque on the foot, the hand
     *   of an examiner, added to the torque of the muscles, and the stiffness and viscosity of the
     *   joint and the inertia of the foot, which the original fixed at 320 N·m/rad, 1.1 N·m·s/rad and
     *   0.0072 kg·m². Without the settings the joint is the original's, operation by operation, and no
     *   reference changed.</li>
     *   <li>{@code pls1}: the same number of steps for every pulse of a nerve, as an option (scenario
     *   settings "nerveStimulus", {@code pulseSteps}, issue #156). In the original a pulse that starts
     *   between two steps lasts one step less than the first of its train (20 and 21 of 0.05 ms, for 1
     *   ms), so a train whose period is not a whole number of steps gives its first pulse more charge.
     *   Without the setting the pulses are the original's, and no reference changed.</li>
     *   <li>{@code fsc1}: fasciculations, as an option (scenario settings "fasciculationRate" and
     *   "fasciculationOrigin", issue #129): ectopic discharges of each motoneuron, a Poisson process at
     *   the rate given for the pool, at the terminal of the axon, whence they reach the muscle and go up
     *   to the soma with the collisions of a spike of the stimulus, or at the soma end of the axon, where
     *   they fire the soma. Each motoneuron draws from a generator of its own, derived from the seed of
     *   the run ({@code Rng.independent(String, int)}), so no other draw changes. Without the setting
     *   there is no ectopic discharge, as in the original, and no reference changed.</li>
     *   <li>{@code flt1}: the fluctuation of the threshold of each axon from one stimulus to the next, as
     *   an option (scenario settings "nerveStimulus", {@code thresholdFluctuation}, issue #127). Each
     *   axon of the nerve draws from a generator of its own, derived from the seed of the run
     *   ({@code Rng.independent(String, int)}), so no other draw changes. Without the setting an axon
     *   keeps one threshold for the whole run, as in the original, and no reference changed.</li>
     *   <li>{@code spm1}: the spindle of Mileusnic et al. (2006) without the mass of its intrafusal
     *   fibers, as an option (scenario settings "spindleMass", issue #154). The source adds the mass
     *   after the fit, for numerical stability; with it a fiber has a natural frequency of 36 Hz, and
     *   on the fast stretches of a reflex the acceleration of the muscle drives the Ia. Without the
     *   setting the mass is the source's, and no reference changed.</li>
     *   <li>{@code xtk1}: the crosstalk of the surface EMG between muscles, as an option (scenario
     *   setting "emgCrosstalk", issue #111): the electrode over a muscle picks up a constant fraction
     *   of the sum of the MUAPs of each other muscle, in the outputs {@code emg-eletrodo-bruto-<muscle>}
     *   and {@code emg-eletrodo-<muscle>}, the latter with the noise and the filter of
     *   {@code emg-<muscle>}. Nothing else changes; without the setting there is no electrode output,
     *   and no reference changed.</li>
     *   <li>{@code tsw1}: the synapses of the descending tracts weighed by the size of the
     *   motoneuron, as an option (scenario setting "tractSizeWeight", issue #159): on the FR and FF
     *   units of a pool a synapse of a tract weighs (Rn of the last S unit / Rn)^k, so the whole pool
     *   can be recruited at human rates. Without the setting every synapse weighs 1, as in the
     *   original, and no reference changed.</li>
     *   <li>{@code tsw2}: the weight of {@code tsw1} computed with {@link StrictMath#pow} in place of
     *   {@link Math#pow}, which gave a different last bit on x86-64 and on arm64 in about one weight in
     *   ten. The five public scenarios with the setting changed their references, on every machine;
     *   the others did not.</li>
     *   <li>{@code mfo1}: the fraction of the units whose MUAP has the first-order curve of
     *   Hermite-Rodriguez, as an option (scenario setting "muapFirstOrderFraction", issue #158):
     *   one half in the original, by the parity of the index, and in the Fortran by a draw. It
     *   changes the EMG and no spike or force; without the setting no reference changed.</li>
     *   <li>{@code fdp1}: a second, fast component of the depression of the depressing synapses, as
     *   an option (scenario settings "fastDepressionTau" and "fastDepressionVariation", issue #163):
     *   a factor that each spike lowers and that recovers on its own, multiplied with the slow one.
     *   Without the settings no reference changed.</li>
     *   <li>{@code tsd1}: the delays of the synapses of a descending tract on the motoneurons drawn one
     *   by one, as an option (scenario setting "tractSynapticDelay", issue #166): the delay of the type
     *   plus a number uniform from 0 to the spread, drawn once per synapse from a generator of its
     *   own, and the spikes of such a group taken in the order of their arrival. Without the setting
     *   no reference changed.</li>
     *   <li>{@code sqo2}: one queue per delay in a group of synapses with more than one delay (issue
     *   #172). In the original a group has one queue in the order the spikes were fired, so a spike
     *   through a short delay waited for one fired before it through a long delay on the same
     *   compartment (0.3 ms of the afferents and the tracts, 4.3 to 5 ms of the group II interneurons
     *   on the dendrites of the motoneurons); now it waits only for those of its own delay. A group with
     *   one delay keeps the queue of the original. The two public scenarios with such groups,
     *   legacy-full-model and legacy-postural-control, changed their references; the others did not.
     *   ({@code sqo1}, the same queues as an option of the scenario, was never released.)</li>
     *   <li>{@code nsw1}: each synaptic noise reaches the neuron it was made for (issue #168). The
     *   original gave the motoneuron at each place of a nucleus the noise at that place among the
     *   noises of every nucleus: with more than one nucleus the motoneurons of the second and later
     *   nuclei shared the noises of the first with its motoneurons, and the noises made for them
     *   reached no one; with both noises of the motoneurons on, each took one noise only, made for
     *   another. A Renshaw cell took every noise with its index, so with two nuclei of interneurons
     *   it had its own spontaneous firing and that of the cell of the other nucleus. Each noise now
     *   reaches the neuron of its own nucleus with its index, as in the Fortran of the model, and no
     *   draw moves. With one nucleus and one noise nothing changes; the references of the public
     *   scenarios with more than one changed (see the CHANGELOG).</li>
     *   <li>{@code mas1}: the moment arm of a muscle at the ankle times a factor, as an option (scenario
     *   setting "momentArmScale", issue #176), with the change of the musculotendon length from 0° times
     *   the same factor, since the arm is its derivative. Without the setting no reference changed.</li>
     *   <li>{@code pca1}: the persistent calcium current of the pulse membrane that starts 5.2 to 4 mV
     *   below the threshold of the spike and stays on while the soma is above that, as an option
     *   (scenario setting "persistentCalcium", issue #186). In the original it starts at the thresholds
     *   of the tables, and above them the channel is inverted at every step or two. Without the setting
     *   no reference changed.</li>
     *   <li>{@code gto1}: the filter of the Golgi tendon organ takes the time in seconds, as in its
     *   source (issue #196). The original gave it the step in ms, so the rate of the Ib fibers came
     *   down after a rise of the force in 0.5 and 5 ms, in place of 0.5 and 5 s; the steady rate is the
     *   same. It changes the runs with Ib fibers that reach a synapse, and the output of the tendon
     *   organ in the others with Ib fibers.</li>
     *   <li>{@code chn1}: the chain fiber of the spindle with the gains of the bag2, as in its source, as
     *   an option (scenario setting "spindleChain", issue #197). In the original its gains are never set,
     *   and it gives nothing to the Ia and II fibers. Without the setting no reference changed.</li>
     *   <li>{@code scp1}: a second pulse after each pulse of the stimulus of a nerve, with its interval and
     *   intensity, as an option (scenario settings "nerveStimulus", {@code secondPulseInterval} and
     *   {@code secondPulsePeak}, issue #201). The original had the train of second pulses in its code and no
     *   way to ask for it; after a single pulse, at 0 Hz, it gave none. Without the setting no reference
     *   changed.</li>
     *   <li>{@code cmp1}: the force that resists the compression of the thick filaments of the Hill muscle
     *   at short lengths, as an option (scenario settings "hillCompression", issue #209). It is in the
     *   source of the active force, and the original left it out. Without the setting no reference
     *   changed.</li>
     *   <li>{@code dec1}: with a step above 0.05 ms, the series of the muscles, the tendons, the receptors
     *   and the joint have a sample per step. The original thins them to 20 kHz by the whole part of a
     *   ratio of frequencies, which is 0 at those steps, and kept only the first sample of each. It
     *   changes what is written, not the simulation, and nothing at 0.05 ms or less: no reference
     *   changed.</li>
     *   <li>{@code evt1}: the pulses of the channels and of the synapses start and end at their own instants, and
     *   the sustained calcium current turns on and off where the soma crosses its threshold (issue #219). The
     *   original did each of these at the first evaluation that found it due, up to half a step later. In place of
     *   the Runge-Kutta, an implicit method of the same order moves the two compartments of the pulse membrane
     *   ({@link br.remoto.core.model.neuron.SpinalMembrane}): with the parameters of the ankle profile the
     *   Runge-Kutta was unstable at 0.05 ms after each spike of the FR units. The spikes a synapse receives start
     *   in the order of their arrival in every group, which replaces the queues of {@code sqo2}, and one that extends
     *   the pulse of its synapse no longer holds the end of the pulses started after it, which gave up to 11% too much
     *   conductance with a command of 300 spikes/s per axon, at any step. Against the same
     *   motoneuron in NEURON the difference at 0.05 ms went from 2 to 9 ms in 1 s to about 0.1 ms or less. It
     *   changes every run with spinal neurons.</li>
     *   <li>{@code aff1}: the afferent fibre keeps the spike at the receptor apart from its passage at the
     *   electrode ({@link br.remoto.core.model.neuron.AfferentFiber}, issue #220). The original kept one
     *   instant for the two, so after each spike of the receptor the fibre waited for its refractory period
     *   and also for the spike to travel to the electrode, and a stimulus given in the meantime was ignored.
     *   Now only the refractory period counts, and that stimulus fires the axon and annihilates the spike on
     *   its way, as in the motor axon. It changes the runs in which a spindle or a tendon organ makes a fibre
     *   fire; the others keep their results.</li>
     *   <li>{@code nap1}: the persistent sodium of the continuous-kinetics membrane has the conductance its
     *   density asks for. The area of the soma is in cm², and it was multiplied as if it were in µm², so
     *   the current was 1e8 times too small, that is, absent, in every release with that membrane
     *   (4.1.0 to 4.11.0; issue #221). Only that membrane has the current: the ten public scenarios with it
     *   changed, with their references, and nine of them, whose command had been calibrated without the
     *   current, have a new command. The pulse membrane, and every scenario with it, is untouched.</li>
     *   <li>{@code jst1}: the two potentials and the six gates of the continuous-kinetics membrane advance together, and
     *   an action potential in three parts of the step (issue #223). They took turns, the dendrite, the gates and the
     *   soma, each with the others frozen, so each action potential came a little off its time and the errors added
     *   up: at 0.05 ms, up to 20 ms in 2 s in an isolated motoneuron, against 0.04 ms now. The mean force changes by
     *   about 0.1%. It changes the same ten public scenarios as {@code nap1}, and no other.</li>
     *   <li>{@code inj1}: a random current injected in a neuron takes one draw per step, held during it (issue #224). It was
     *   drawn at each evaluation, and since {@code jst1} the number of evaluations depends on the state of the motoneuron, so
     *   a spike shifted the draws of the whole network. With the same peak the noise in the potential is 1.9 times that of
     *   4.11.0. It changes only the runs with such a current, which no public scenario has.</li>
     *   <li>{@code hfv1}: the force-velocity relation of the Hill type muscle switches from the formula of the shortening
     *   to that of the lengthening at 0, as its sources do, and not at 0.1 L0/s (issue #240). A fibre that lengthened
     *   slowly had too little force, the force jumped at 0.1 and the muscle oscillated there. It changes the public
     *   scenarios with the Hill type muscle in which a muscle is active, 24 of the 26, and no other.</li>
     *   <li>{@code wno1}: the white noise of the filtered EMG has zero mean and the size that {@code noiseEMG} says (issue
     *   #241). It was drawn from 0 to that value, so most of it was a constant level that the filter removes, and a quarter
     *   of the noise was left. It changes {@code emg-<muscle>} and {@code emg-eletrodo-<muscle>}, and no other output. The
     *   public scenarios went from 0.7 to 0.175, which keeps the size that their noise had after the filter.</li>
     *   <li>{@code one1}: a type with one motoneuron or one motor unit has the middle of each of its ranges, and not the
     *   first value (issue #242). It changes the two public scenarios of the identification of the soleus, whose lateral
     *   gastrocnemius has one unit S.</li>
     *   <li>{@code exp1}: the exponentials of the channels of the motoneurons and of the synapses are those of
     *   {@link br.remoto.core.model.Exponential}, which takes a quarter of the time of {@code StrictMath.exp}, the powers of
     *   the gates are multiplications, and the end of a step is exactly the start of the next (issue #253). No equation
     *   changes, only the rounding of the last bit, and with it the last digits of 86 of the 90 public scenarios.</li>
     *   <li>{@code num1}: a value of the tables of a scenario keeps 10 decimals, and not 4 (issue #264). One pulse every
     *   15 s, 0.06667 Hz, ran at 0.0667 Hz. No public scenario has a value with more than 4, and none changes.</li>
     * </ul>
     *
     * <p><b>Whoever changes the behaviour of the engine adds the suffix in the same commit.</b>
     * The last three corrections went in without it and the field was left lying: runs that
     * produced different numbers were labelled {@code syn1}, and the label goes into the manifest
     * and into the provenance of the exported CSV files. The suffix is what makes one number
     * comparable to another.
     */
    public static final String VERSION = "remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1-dec1-evt1-aff1-nap1-jst1-inj1-hfv1-wno1-one1-exp1-num1";

    private static final long PROGRESS_INTERVAL_MS = 250;

    private final int threads;

    /** Whether the stored series go to a file during the run; off only in the test that compares both. */
    private final boolean spillSeries;

    /** One thread per CPU core to update the neurons of each run. */
    public LegacyEngine() {
        this(Runtime.getRuntime().availableProcessors());
    }

    /**
     * @param threads threads to update the neurons of each run; 1 keeps the original sequential loop.
     *                The result is the same, bit for bit, with any value.
     */
    public LegacyEngine(int threads) {
        this(threads, true);
    }

    /**
     * @param spillSeries false keeps the stored series in memory, as before: only for the test that
     *                    checks that both ways give the same bits ({@code SpilledSeriesTest})
     */
    LegacyEngine(int threads, boolean spillSeries) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads has to be at least 1: " + threads);
        }
        this.threads = threads;
        this.spillSeries = spillSeries;
    }

    public int threads() {
        return threads;
    }

    /**
     * The threads of this run: the budget that the host gave, if it gave one, or else the number the
     * engine was built with. The result is the same with any value; only the wait changes.
     */
    private int threadsFor(RunContext context) {
        int budget = context.threadBudget();
        return budget > 0 ? budget : threads;
    }

    @Override
    public String id() {
        return Scenario.ENGINE_LEGACY;
    }

    @Override
    public String version() {
        return VERSION;
    }

    @Override
    public void run(Scenario scenario, RunContext context) {
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        run(conf, scenario.seed(), scenario.durationMs(), scenario.stepMs(), context);
    }

    /** Also used in the tests to run a Configuration read straight from the original database. */
    void run(Configuration conf, long seed, double durationMs, double stepMs, RunContext context) {
        conf.setTFin(durationMs);
        conf.setStep(stepMs);
        conf.setStoreResults(false);
        conf.setStoreSignals(true);    // needed to keep force, torque and spikes
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);

        // the stored series go to a file while the run lasts, not to memory: the model, created
        // inside this scope, writes its full blocks there, and the results are read from it before
        // the file is deleted (SpillScope)
        if (!spillSeries) {
            runInScope(conf, seed, context);
            return;
        }
        try (SpillScope spill = SpillScope.open(context.scratchDir(), discarded(context.leftOut()))) {
            runInScope(conf, seed, context);
        }
    }

    /** The stored series that no saved output reads: the run does not keep them (issue #255). */
    private static Set<SpillScope.Kind> discarded(Set<OutputGroup> leftOut) {
        Set<SpillScope.Kind> kinds = EnumSet.noneOf(SpillScope.Kind.class);
        if (leftOut.contains(OutputGroup.FORCE)) {
            kinds.add(SpillScope.Kind.MECHANICS);
        }
        if (leftOut.contains(OutputGroup.MEMBRANE)) {
            kinds.add(SpillScope.Kind.MEMBRANE);
        }
        return kinds;
    }

    private void runInScope(Configuration conf, long seed, RunContext context) {
        String cdSimulation = "remoto-" + UUID.randomUUID();
        Simulation sim = new Simulation(conf, cdSimulation);
        sim.setThreads(threadsFor(context));
        AtomicBoolean finished = new AtomicBoolean();
        Thread watcher = Thread.ofVirtual().name("progresso-" + cdSimulation).start(() -> {
            while (!finished.get()) {
                context.progress(Math.min(0.99, sim.getProgress()));
                if (context.isCancelled()) {
                    sim.finishSimulation();
                }
                try {
                    Thread.sleep(PROGRESS_INTERVAL_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });

        Rng.seed(seed);
        if (conf.getSubjectSeed() != null) {
            Rng.subjectSeed(conf.getSubjectSeed());
        }
        try {
            sim.run();
        } finally {
            finished.set(true);
            watcher.interrupt();
            Rng.reset();
        }
        if (context.isCancelled()) {
            throw new SimulationCancelledException();
        }
        NamedSink sink = new NamedSink(context.results());
        Set<OutputGroup> leftOut = context.leftOut();
        LegacyOutputs.write(sim, conf, seed, sink, leftOut);
        LegacyResults.write(sim, conf, sink, sink.names, leftOut);
        context.progress(1.0);
    }

    /** Passes the results on and takes note of the names written, for the catalogue. */
    private static final class NamedSink implements ResultSink {
        private final ResultSink target;
        private final java.util.Set<String> names = new java.util.LinkedHashSet<>();

        NamedSink(ResultSink target) {
            this.target = target;
        }

        @Override
        public void series(String name, String unit, double[] timeMs, double[] values) {
            names.add(name);
            target.series(name, unit, timeMs, values);
        }

        @Override
        public void spikes(String name, int[] units, double[] timeMs) {
            names.add(name);
            target.spikes(name, units, timeMs);
        }

        @Override
        public void table(String name, java.util.List<Column> columns) {
            names.add(name);
            target.table(name, columns);
        }
    }
}
