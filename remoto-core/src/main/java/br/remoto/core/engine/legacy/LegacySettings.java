package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.AxonSegment;
import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.model.neuron.Temperature;
import br.remoto.core.model.receptor.MileusnicSpindle;
import br.remoto.core.model.stimulus.NerveStimulation;
import br.remoto.core.simulation.ModulatingSignal;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.EmgCrosstalkVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.core.simulation.setup.PresynapticInhibitionVO;
import br.remoto.core.text.Texts;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Properties of the {@code Configuration} that the screens of the old site edited but the original
 * {@code ConfigurationDAO} did not save: they held only during the session and went back to the
 * default on reload. In the new platform they live in the {@code settings} field of the scenario and
 * are applied after the DAO has loaded, over its defaults.
 */
public final class LegacySettings {

    /** In the order of the screens: Biomechanical Elements, Muscle Units/EMG, Stimulation, Joint, Muscle Spindle. */
    public static final List<String> PROPERTIES = List.of(
            "cdJointModel", "cdMuscleModel", "cdSpindleModel", "cdGtoModel", "cdEMGModel",
            "cdMotoneuronModel",
            "muDistribution", "recruitmentOrderFES", "jointAngle", "kneeAngle",
            "gammaDynamic", "gammaStatic", "primaryBag1Gain", "primaryBag2AndChainGain",
            "secondaryBag2AndChainGain", "spindleMass", "spindleChain", "persistentCalcium", "fastDepressionTau",
            "fastDepressionVariation");

    /**
     * The neurons that store signals, chosen on the motoneuron and interneuron screens ("Index of
     * MNs that will have signals stored"): "nucleus:type" → the two indexes; -1 is the default (the
     * first one and the middle one of the type).
     */
    public static final String STORED_NEURONS = "storedNeurons";

    /**
     * The Std of the descending tracts (Descending Commands screen): in the gamma process, the
     * order, which must be an integer; in the Gaussian one, the standard deviation of the interval
     * (ms). The original {@code ConfigurationDAO} saved another field in the STD column
     * ({@code order}, which nothing reads) and the Std was lost, leaving the gamma tracts silent
     * after t = 0. Here it lives in the settings: "DT:type" → value; without a value, the DAO's
     * holds (0).
     */
    public static final String TRACT_STD = "tractStd";

    /**
     * Signals in time, which the old site did not have: the angle imposed on the ankle (degrees,
     * added to the initial one, in the "imposed" joint model) and the dynamic and static fusimotor
     * drives (Hz, added to the constant ones), and the external torque on the ankle in the
     * "position" joint model (N·m, positive into dorsiflexion: the hand of an examiner, issue #109).
     * Each is the shape and the parameters of a modulating
     * signal; it is saved only when it has a shape ("none" is the default: the behaviour of the
     * original). In the "series" shape, the points go in {@code points}, a list of pairs
     * [time (ms), value].
     */
    public static final List<String> SIGNALS = List.of("jointAngleSignal", "gammaDynamicSignal", "gammaStaticSignal",
            "jointTorqueSignal");

    /**
     * The pulse and the threshold of the stimulus of each nerve, which the old site did not let one
     * change: nerve → {@code pulseWidth} (ms), {@code thresholdModel} ("current", the original's,
     * "charge", by leaky charge, or "node", a node of Ranvier per axon), the time constants
     * {@code tauMotor} and {@code tauSensory} (ms) and, with "node", the {@code temperature} of the
     * nodes (°C, issue #124; 36 without one, see {@link br.remoto.core.model.neuron.Temperature}); and
     * {@code pulseSteps} (issue #156), how many steps each pulse lasts: "original", "first" or "width",
     * see {@link br.remoto.core.model.stimulus.NerveStimulation.PulseSteps}; and
     * {@code thresholdFluctuation} (issue #127), the coefficient of variation of the threshold of each
     * axon from one stimulus to the next, see {@link br.remoto.core.model.neuron.ThresholdFluctuation};
     * and {@code secondPulseInterval} (ms) and {@code secondPulsePeak} (mA, that of the first pulse
     * without one), a second pulse after each pulse of the train (issue #201), which starts by the end of
     * the stimulus or is not given, and with a modulated frequency follows the frequency without the modulation.
     * Only a nerve that departs from the default (1 ms pulse, current threshold) is saved.
     */
    public static final String NERVE_STIMULUS = "nerveStimulus";

    /**
     * The order of the gamma process with which the receptor fires the afferent fibres, which in
     * the original was fixed in the code (Ia 25, Ib 30, II 400): "muscle:type" → integer order.
     * Without a value, the original's.
     */
    public static final String AFFERENT_GAMMA_ORDER = "afferentGammaOrder";

    /**
     * The decay with distance of each type of synapse, which the original had only between Renshaw
     * cells and motoneurons (on the Miscellaneous screen): "preNucleus>nucleus:type" → dec (mm²),
     * with the weight {@code dec / (dec + d²)}. Without a value, weight 1.
     */
    public static final String SYNAPSE_DISTANCE_DECAY = "synapseDistanceDecay";

    /**
     * The points of the "series" shape of the descending tracts, which the original did not have:
     * "DT:type" → list of pairs [time (ms), value]. With the "rate" target, the value adds to the
     * rate of the mean interval (Hz); with a mean interval of 0, it is the rate itself.
     */
    public static final String TRACT_SERIES = "tractSeries";

    /**
     * The order of the gamma process of a descending tract over time, which the original did not
     * have: "DT:type" → list of pairs [time (ms), order]. Each order holds from its time until the
     * next one, and the {@link #TRACT_STD} holds before the first; the threshold of each spike is
     * drawn with the order of the instant the tract fires, as in ReMoto_AIDP, whose command has
     * order 10 in the first 2 s and 1 or 7 afterwards (issue #89). Outside the gamma process it has
     * no effect. Without a value, the order of the Std for the whole run.
     */
    public static final String TRACT_ORDER_SERIES = "tractOrderSeries";

    /**
     * Spike trains given to a descending tract in place of those of its generator, which the
     * original did not have: "DT:type" → a list with one train per axon of the tract, each a list of
     * times (ms) from 0 that only go forward (issue #106). The number of trains must be the quantity
     * of the tract. Each spike reaches the synapses at the step nearest its time (at exactly half a
     * step, the earlier one). The generator still runs and takes its draws, so the rest of the run is
     * the same realization of the seed as without the trains, and trains equal to the spikes the
     * generator fires give the same run; its rate, order and series no longer reach the synapses.
     */
    public static final String TRACT_SPIKE_TRAINS = "tractSpikeTrains";

    /**
     * The model of the MUAP of a muscle, which the original did not let one choose: "nucleus" →
     * {@code "fortran"} for that of the Fortran ReMoto (issue #87), whose curves of Hermite-Rodriguez
     * are not normalized to the peak (about 0.51 and 0.69 of the amplitude factor, against 1 here),
     * whose curve is drawn for each unit and whose amplitude and duration get 5% of Gaussian
     * dispersion. The draws come from a generator of their own, derived from the seed of the
     * scenario, so they change the EMG and no spike or force. Without a value, or with
     * {@code "remoto"}, the MUAP of the original.
     */
    public static final String MUAP_MODEL = "muapModel";

    /**
     * The fraction of the units of a muscle whose MUAP has the first-order curve of
     * Hermite-Rodriguez, which the original fixed at one half: "nucleus" → a number from 0 to 1
     * (issue #158). In the MUAP of the original, floor(N · fraction) of the N units have it, spread
     * evenly along the pool (with 0.5, those of even index, as the original); in that of the Fortran
     * ({@link #MUAP_MODEL}), each unit takes it with that probability, from the same draw as before,
     * so the amplitude and the duration of every unit do not change. The other units have the
     * second-order curve. It changes the EMG and no spike or force. Without a value, or with 0.5,
     * half, as in the original.
     */
    public static final String MUAP_FIRST_ORDER_FRACTION = "muapFirstOrderFraction";

    /**
     * The activation of a Hill muscle, which the original did not let one choose: "nucleus" →
     * {@code "raikova"} for that of ReMoto_AIDP (issue #88), where each spike adds the twitch of
     * Raikova and Aladjov of the unit, inside 10 half relaxations, and the sum goes through the
     * saturation with the b and the twitch–tetanus ratio of Raikova, in place of the twitch of second
     * order. Outside the Hill muscle it has no effect. Without a value, or with {@code "socds"}, the
     * activation of the original.
     */
    public static final String HILL_ACTIVATION = "hillActivation";

    /**
     * The acceleration of a Hill muscle, which the original did not let one choose: "nucleus" →
     * {@code "fortran"} for that of ReMoto_AIDP (issue #118), {@code (F_T − F·cos α)/(m·cos α)}
     * from {@code computeAcceleration} of {@code MuscleHill.f90}, in place of that of the original,
     * {@code (F_T·cos α − F·cos² α)/m}, which is cos² α times it. The static equilibrium is the same;
     * the effective inertia is {@code m·cos α} against {@code m/cos α}. Outside the Hill muscle it has
     * no effect. Without a value, or with {@code "remoto"}, the acceleration of the original.
     */
    public static final String HILL_ACCELERATION = "hillAcceleration";

    /**
     * The short-range stiffness of a Hill muscle, which the original did not have: "nucleus" →
     * {@code [gamma, criticalStretch, relaxationMs]} (issue #144). A force in parallel with the active
     * element, {@code γ·F_act·(l − l_ref)/l_opt}, with {@code F_act} the active force at this length
     * with no force–velocity, after De Groote, Allen and Ting (2017, J Biomech 55:71, Eq. 3), whose γ is
     * 280 and critical stretch 0.0057; no force in shortening, constant past the critical stretch, and
     * the reference length (not in the source) follows the fiber with the time constant
     * {@code relaxationMs}, never above it and never more than the critical stretch below it
     * ({@link br.remoto.core.model.muscle.HillMuscle#setShortRangeStiffness}). Outside the Hill muscle
     * it has no effect. Without a value, or with gamma 0, none, as in the original.
     */
    public static final String HILL_SHORT_RANGE_STIFFNESS = "hillShortRangeStiffness";

    /**
     * The force that resists the compression of the thick filaments of a Hill muscle at short lengths:
     * "nucleus" → {@code [strength, rate, length]} (issue #209). It is the FPE2 of the source of the
     * active force (Cheng, Brown and Loeb, 2000, Table 1), which the original left out: under
     * {@code length}, over the optimal one, the activation times
     * {@code −strength·(e^(rate·(length − l)) − 1)} of the maximal force, against the active force; the
     * source has 0.020, 21 and 0.70 for the slow and the fast fibers of people
     * ({@link br.remoto.core.model.muscle.HillMuscle#setCompression}). Outside the Hill muscle it has no
     * effect. Without a value, or with strength 0, none, as in the original.
     */
    public static final String HILL_COMPRESSION = "hillCompression";

    /**
     * The scale of the moment arm of a muscle at the ankle, which the original did not have:
     * "nucleus" → a factor more than 0 and up to 3 (issue #176). The arm is the derivative of the
     * musculotendon length by the angle, so the change of length from the neutral ankle (0°) takes the
     * same factor and the length at 0° stays: the work of the muscle is that of its torque. It holds in
     * every muscle model and every joint model; the arms of the original are fits to the leg model of
     * Arnold et al. (2010), shorter in the triceps surae than those measured in people (MODEL-NOTES.md,
     * section 23.11). Without a value, or with 1, the arm of the original.
     */
    public static final String MOMENT_ARM_SCALE = "momentArmScale";

    /**
     * The conduction block of the motor axons, which the original did not have: "nucleus" → the
     * blocked fraction of the nucleus (from 0 to 1), counted from the slowest axon to the fastest.
     * It is the block of the Fortran version for demyelinating diseases (M. C. de Oliveira, R. N.
     * Watanabe and A. F. Kohn, 2022); without a value, no axon is blocked.
     */
    public static final String AXON_CONDUCTION_BLOCK = "axonConductionBlock";

    /**
     * A stretch of the motor axons of a pool with a conduction of its own, which the original did
     * not have (issue #126): "nucleus" → {@code from} and {@code to}, in m from the end plate along
     * the nerve (the axis of {@code STIMULUS_END_PLATE}, whose spinal entry is at
     * {@code STIMULUS_END_PLATE + STIMULUS_SPINAL_ENTRY}), and {@code velocityFactor}, the velocity
     * inside the stretch over that of each axon, more than 0 and up to 1 (1 without it). The
     * blocked axons of {@link #AXON_CONDUCTION_BLOCK} are blocked only there and conduct at their
     * own velocity elsewhere: a block between the stimulus and the spinal cord leaves the M wave
     * whole and stops the spike of the soma, as a block proximal to the stimulus does in the
     * clinic. The other axons slow down in the stretch. Without a value, the block holds along the
     * whole axon, as in the original ({@link br.remoto.core.model.neuron.AxonSegment}).
     */
    public static final String AXON_SEGMENT = "axonSegment";

    /**
     * The loss of motoneurons, which the original did not have: "nucleus" → the lost fraction of the
     * nucleus (from 0 to 1), counted from the largest motoneuron down (issue #80). A lost motoneuron
     * is built with the draws of the others and never fires: no twitch, no MUAP, no excitation of
     * the Renshaw cells and no answer to the stimulus of the nerve. It is not the conduction block,
     * which counts from the slowest axon and keeps the soma firing. Without a value, none is lost.
     */
    public static final String MOTONEURON_LOSS = "motoneuronLoss";

    /**
     * Reinnervation after the loss of motoneurons, which the original did not have: "nucleus" → the
     * fraction of the fibers of the lost motoneurons that the ones that stay adopt (from 0 to 1,
     * issue #91). Every unit that stays takes the same share, so its force and its MUAP grow by the
     * same factor; with 1, the units that stay reach the maximum of the whole pool. It does nothing
     * without {@link #MOTONEURON_LOSS}. Without a value, none is adopted.
     */
    public static final String REINNERVATION = "reinnervation";

    /**
     * How the fibers of the lost motoneurons are shared among the ones that stay, which the original
     * did not have: "nucleus" → {@code "neighbors"} (issue #122) for the rule of the model of
     * Sleutjes et al. (2023, J Neural Eng 20:056039): the fibers of each lost unit go to eight units
     * that stay, drawn at random and ranked from the largest to the smallest, which adopt 0.35, 0.35,
     * 0.1, 0.1, 0.03, 0.03, 0.02 and 0.02 of what that unit gives, so a few units grow much and some
     * not at all. The draws come from a generator of their own, a property of the subject, so they
     * change no other draw; the fibers adopted in all are those of {@link #REINNERVATION}. Without a
     * value, or with {@code "uniform"}, every unit that stays takes the same share (issue #91).
     */
    public static final String REINNERVATION_RULE = "reinnervationRule";

    /**
     * The F wave, which the original did not have: "nucleus" → the probability, from 0 to 1, that an
     * antidromic invasion of the soma of a motoneuron of the pool sends a discharge back down its
     * axon (issue #125). Each invasion draws on its own, with the same probability in every
     * motoneuron of the pool: about 1% of the motoneurons activated antidromically discharge again,
     * whatever their excitability or conduction (Kimura et al., 1984, Muscle Nerve 7:392), and a
     * single motor unit of the hand does so after about 1% of the stimuli (Schiller and Stålberg,
     * 1978, J Neurol Neurosurg Psychiatry 41:45). The discharge leaves the soma 1 ms after the
     * invasion and goes down the axon with the collisions of a spike of the soma, so a soma that the
     * reflex fired before the antidromic volley arrived is not invaded and gives no F wave. Each
     * motoneuron draws from a generator of its own, derived from the seed of the run, so no other
     * draw changes. Without a value, 0: the invasion stops at the soma, as in the original, and there
     * is no F wave.
     */
    public static final String RECURRENT_DISCHARGE = "recurrentDischarge";

    /**
     * Fasciculations, which the original did not have: "nucleus" → the mean rate, in Hz, from 0 to
     * 100, of the ectopic discharges of each motoneuron of the pool (issue #129). They come at random,
     * as a Poisson process, each motoneuron with intervals drawn from a generator of its own, derived
     * from the seed of the run, so no other draw changes. A discharge of the terminal of the axon (the
     * default, {@link #FASCICULATION_ORIGIN}) reaches the muscle at once and goes up the axon to the
     * soma, which it fires unless the soma is refractory; on the way it meets the spikes coming down,
     * and both stop, as the spike of the stimulus of the nerve does. Without a value, 0: no
     * fasciculation, as in the original.
     */
    public static final String FASCICULATION_RATE = "fasciculationRate";

    /**
     * Where the fasciculations of a pool start, which the original did not have: "nucleus" →
     * {@code "distal"}, at the terminal of the axon, in the muscle (the default), or
     * {@code "proximal"}, at the soma end of the axon, where the discharge fires the soma and goes
     * down the axon as a spike of the soma does (issue #129). It does nothing without
     * {@link #FASCICULATION_RATE}.
     */
    public static final String FASCICULATION_ORIGIN = "fasciculationOrigin";

    /**
     * The weight of the synapses of the descending tracts by the size of the motoneuron, which the
     * original did not have: "nucleus" → the exponent k, from 0 to 4 (issue #159). A synapse of a tract
     * on a motoneuron of input resistance Rn weighs max(1, (Rn0 / Rn)^k), where Rn0 is the input
     * resistance of the last S unit of the pool, the lowest among its S units: the S units keep the
     * weight of the original, and each FR and FF unit gets more in proportion to its size. In the
     * original every synapse of a type has the same conductance whatever the size of the motoneuron, so
     * the large units need several times the command of the small ones. The other synapses do not
     * change. Without a value, 0: every synapse weighs 1, as in the original.
     */
    public static final String TRACT_SIZE_WEIGHT = "tractSizeWeight";

    /**
     * The weight of the synapses of the Ia afferents by the size of the motoneuron, which the original
     * did not have: "nucleus" → the exponent k, from 0 to 4 (issue #249). A synapse of an Ia afferent, of
     * any muscle, on a motoneuron of input resistance Rn weighs (Rn / Rn0)^k, where Rn0 is that of the
     * last S unit of the pool: the smaller units get more and the FR and FF units less, as in the cat
     * (Heckman and Binder, 1988). The other synapses do not change. Without a value, 0: every synapse
     * weighs 1, as in the original.
     */
    public static final String IA_SIZE_WEIGHT = "iaSizeWeight";

    /**
     * The spread of the delays of the synapses of a descending tract on the motoneurons, which the
     * original did not have: "DT:type" → a width in ms, from 0 to 20 (issue #166). Each synapse of the
     * tract on a motoneuron gets the delay of its type plus a number drawn once for it, uniform from 0
     * to the width, from a generator of its own (that of the subject when there is one), so the
     * connections and every other draw stay the same. In the original every synapse of a type has the
     * same delay, so a spike of a fibre reaches all the motoneurons it contacts at the same instant.
     * The other synapses do not change. Without a value, 0: the delay of the type, as in the original.
     */
    public static final String TRACT_SYNAPTIC_DELAY = "tractSynapticDelay";

    /**
     * The modulation of the persistent currents of a motoneuron pool, which the original did not
     * have: "nucleus" → a factor, 0 or more, that scales the persistent currents of every motoneuron
     * of the pool together, the gain of the calcium current of the dendrite (with γCa, the
     * neuromodulation level of all the pools) and, in the continuous kinetics, the persistent sodium
     * of the soma. It stands for the modulation by serotonin and noradrenaline of the brainstem, which
     * the model does not have as such (issue #108). Without a value, 1: the currents as they are.
     */
    public static final String PERSISTENT_MODULATION = "persistentModulation";

    /**
     * Loss of afferent fibers, which the original did not have: "nucleus:type" of an afferent
     * ("SOL:Ia") → the fraction of the fibers of that type that was lost (from 0 to 1, issue #107),
     * counted from the last fiber of the type down, which in the gradients of the original is the
     * fastest and the one with the lowest threshold to the stimulus of the nerve: the largest. The
     * lost fiber neither excites the cord nor answers the stimulus. Without a value, none is lost.
     */
    public static final String AFFERENT_LOSS = "afferentLoss";

    /**
     * Presynaptic inhibition, which the original did not have: "type>pool" ("Ia>SOL", the Ia
     * terminals on the motoneurons of the soleus) → {@code source}, the "nucleus:type" of the neurons
     * whose spikes inhibit the terminals, {@code gain}, the fraction of the release that one spike of
     * every source neuron removes (0 to 1), {@code latency} (ms) and {@code tau}, the time constant of
     * its decay (ms); all four are needed (issue #92). Without a value, the terminals release as in
     * the original.
     */
    public static final String PRESYNAPTIC_INHIBITION = "presynapticInhibition";

    /**
     * The crosstalk of the surface EMG between muscles, which the original did not have:
     * "source>electrode" of two muscles ("MG>SOL") → the fraction of the EMG of the source muscle
     * that the electrode over the other one picks up, from 0 to 1, constant in time and in
     * frequency (issue #111). An electrode with a fraction above 0 gets the outputs
     * {@code emg-eletrodo-bruto-<muscle>}, the sum of the MUAPs of its muscle plus the fractions of
     * those of the others, and {@code emg-eletrodo-<muscle>}, that sum with the noise and the filter
     * of {@code emg-<muscle>}. Without a value, 0: no electrode output, and the EMG of each muscle
     * is its own, as in the original.
     */
    public static final String EMG_CROSSTALK = "emgCrosstalk";

    /**
     * The conduction velocities of the axons drawn from a truncated Gaussian, which the original
     * did not have: for a motoneuron pool, "nucleus" → {@code mean}, {@code sd}, {@code min} and
     * {@code max} (m/s); for an afferent, "nucleus:type" → the same. The values are drawn as in the
     * Fortran ReMoto for demyelinating diseases (issue #86, {@code TruncatedGaussian}), sorted and
     * given by the index, the slowest to the first unit, with a seed of their own, so they do not
     * change with the seed of the scenario nor change any other draw. The conduction block counts
     * from the slowest axon as before. Without a value, the velocities of the original, linear along
     * each type.
     */
    public static final String AXON_VELOCITY_DISTRIBUTION = "axonVelocityDistribution";

    /**
     * The load of the position task (the fraction of the maximum voluntary torque that the pedal
     * opposes to the foot), which the old site did not let one change. It is saved only when it
     * departs from the original's value, 0.15.
     *
     * <p>It is a FRACTION of the maximum voluntary contraction, not a percentage. The default is
     * 0.15 and the scenarios use 0.1; the saved name inherited "percentage" from the original code
     * and stays as it is, because it is data in scenarios someone may have saved.
     */
    public static final String MVC_FRACTION = "percentageOfMVC";

    /**
     * The seed of the subject, which the original did not have (issue #123): an integer from which
     * come the draws that build the subject, apart from the seed of the run. They are the thresholds
     * and the velocities of the axons, the thresholds of the motoneurons and interneurons, the
     * random positions of the motor units, the connections of the synapses, the MUAP of the Fortran
     * and the truncated Gaussian of the velocities. The seed of the run keeps the rest: the
     * descending command, the afferents, the noise of the spindles and of the joint, and every
     * other draw. With the same seed of the subject and two seeds of the run, the subject is the
     * same and the trials differ. Without a value, those draws stay in the sequence of the run, and
     * the velocities of the Gaussian keep their fixed seed: the result is the same as before, bit for
     * bit.
     */
    public static final String SUBJECT_SEED = "subjectSeed";

    /**
     * The temperature of the skin of the limb (°C), which the original did not have (issue #124):
     * the conduction velocity of every motor axon changes by 1.1 m/s and that of every afferent by
     * 1.7 m/s per degree from 32 °C, the skin temperature at which the velocities of the tables are
     * taken (see {@link br.remoto.core.model.neuron.Temperature}). The velocities change after
     * every draw, so the subject is the same; the latencies follow them. Without a value, the
     * velocities of the tables: the result is the same as before, bit for bit.
     */
    public static final String SKIN_TEMPERATURE = "skinTemperature";

    /**
     * The mechanics of the foot in the "position" joint model, which the original fixed in the code
     * of the position task (issue #109): {@code stiffness} (N·m/rad) and {@code viscosity}
     * (N·m·s/rad) of the joint, and {@code inertia} (kg·m²) of the foot about the ankle. Any may be
     * left out. Without a value, the code's: 320 N·m/rad, 1.1 N·m·s/rad and the inertia of a foot of
     * 2.01 kg at 0.052 m, (4/3)·2.01·0.052² = 0.00725 kg·m², so a scenario without the key gives the
     * same result as before, bit for bit. The other joint models do not read it.
     */
    public static final String POSITION_JOINT = "positionJoint";

    /**
     * The tetanus/twitch ratio and the saturation factor of each type of motor unit, which in the
     * original were fixed in the code of the {@code ConfigurationAssembler} and appeared on no
     * screen: "nucleus:type" → [twTet1, twTet2, b1, b2], from the first to the last of the type.
     *
     * <p>They, and not the {@code TETANIC_TENSION} column of the database, determine the maximum
     * force of the nucleus: {@code CriticallyDampedMuscle} and {@code HillMuscle} compute it as the
     * sum of {@code gpeak * twTet} over the units, and {@code b} is the factor of the saturation
     * sigmoid. The {@code TETANIC_TENSION} column is read from the database, written back to it and
     * never enters a force computation.
     *
     * <p>Without a value, the code's hold, so that a scenario without the key gives the same result
     * as before, bit for bit.
     */
    public static final String MOTOR_UNIT_FORCE = "motorUnitForce";

    /**
     * The fatigue of the motor units, which the original did not have: "nucleus:type" → the
     * fatigability of the type, the fraction of the capacity of a unit lost in one second of full
     * activation (1/s), the same in every unit of the type (issue #105). It is the model of Potvin and
     * Fuglevand (2017, PLoS Comput Biol 13:e1005581), with the three types in place of a fatigability
     * that grows along the pool: at each step the capacity of the unit, the fraction of its force that
     * is left, falls by the fatigability times the activation of the unit, the saturated sum of its
     * twitches; the force is multiplied by the capacity, and the time to peak of the twitch grows by
     * 0.379 times the percentage lost. There is no recovery, as in the source. The contraction time
     * grows in the muscles whose twitch is the alpha function, the SOCDS and the activation of the Hill
     * muscle of the original; with the twitch of Raikova only the capacity falls, and the muscle of
     * the distribution moments does not read it ({@link br.remoto.core.model.muscle.Fatigue}). Without
     * a value, 0: the unit does not tire, as in the original.
     */
    public static final String MUSCLE_FATIGUE = "muscleFatigue";

    /**
     * The twitch of Raikova and Aladjov of each type of motor unit, when someone set it:
     * "nucleus:type" → [peak1, peak2, timeToPeak1, timeToPeak2, halfRelaxation1, halfRelaxation2],
     * from the first to the last unit of the type (N, ms, ms), optionally followed by [b1, b2,
     * twitchTetanus1, twitchTetanus2], the factor of the saturation sigmoid and the twitch–tetanus
     * ratio of the same model. Without these four, the constants of the code by muscle and type
     * hold; ReMoto_AIDP gives the gastrocnemii those of the tibialis anterior, and its scenarios
     * carry them here (issue #85).
     *
     * <p>The tables have no column for them. Without a value, the {@code ConfigurationAssembler}
     * fills the peak and the time-to-peak from those of the second-order twitch
     * ({@code TWITCH_TENSION}, {@code TAU_FORCE}) and the rest from constants by muscle and type, as
     * the original did, so a scenario without the key gives the same result as before, bit for bit.
     * The key is written only for a type whose three parameters were changed
     * ({@link #capture}): until then the peak and the time-to-peak keep following the second-order
     * ones.
     */
    public static final String MOTOR_UNIT_RAIKOVA = "motorUnitRaikova";

    /**
     * The somatic persistent sodium of the continuous-kinetics membrane of the motoneurons:
     * "nucleus:type" → {@code from} and {@code to}, the maximal conductance at the first and at the
     * last motoneuron of the type (mS/cm²). Either may be left out. Without a value, the default runs
     * along the pool, from 0.43 at its first motoneuron to 0.67 at its last
     * ({@link #persistentSodiumAlongThePool}). Until engine {@code gnp1} the engine had 0.43 to 0.67 in
     * every type, fixed in the code, which started over at the first motoneuron of each type
     * (issue #79); writing those ends for the three types gives the results of before, bit for bit.
     * The pulse membrane has no persistent sodium and does not read it.
     */
    public static final String PERSISTENT_SODIUM = "persistentSodium";

    /**
     * The potential at which the slow potassium of the continuous-kinetics membrane of the
     * motoneurons activates, which the engine had fixed in the code: "nucleus:type" → {@code from}
     * and {@code to}, the half-activation of the opening rate of the gate at the first and at the
     * last motoneuron of the type (mV above the reference of the gates). Either may be left out.
     * Without a value, the code's: 55 in every type, so a scenario without the key gives the same
     * result as before, bit for bit (issue #90). The pulse membrane does not read it.
     */
    public static final String SLOW_POTASSIUM_ACTIVATION = "slowPotassiumActivation";

    /** The load of the position task in the original, set by the {@code ConfigurationAssembler}. */
    private static final double ORIGINAL_PERCENTAGE_OF_MVC = 0.15;

    private static final List<String> SIGNAL_FIELDS =
            List.of("tini", "tfin", "amp", "freq", "width", "delay", "modFreq", "modFactor");

    /** The fields of a signal in {@link #SIGNALS}: its shape, its parameters and its points. */
    private static final Set<String> SIGNAL_KEYS = Stream.of(List.of("shape"), SIGNAL_FIELDS, List.of("points"))
            .flatMap(List::stream).collect(Collectors.toUnmodifiableSet());

    /** The fields of {@link #POSITION_JOINT}. */
    private static final Set<String> POSITION_JOINT_FIELDS = Set.of("stiffness", "viscosity", "inertia");

    /** The fields of the stimulus of one nerve in {@link #NERVE_STIMULUS}. */
    private static final Set<String> NERVE_STIMULUS_FIELDS =
            Set.of("pulseWidth", "thresholdModel", "tauMotor", "tauSensory", "temperature", "pulseSteps",
                    "thresholdFluctuation", "secondPulseInterval", "secondPulsePeak");

    /** The fields of the persistent sodium of one type of motoneuron in {@link #PERSISTENT_SODIUM}. */
    private static final Set<String> PERSISTENT_SODIUM_FIELDS = Set.of("from", "to");

    /** The fields of the stretch of the axons of one pool in {@link #AXON_SEGMENT}. */
    private static final Set<String> AXON_SEGMENT_FIELDS = Set.of("from", "to", "velocityFactor");

    /** The fields of the distribution of the velocities of one pool in {@link #AXON_VELOCITY_DISTRIBUTION}. */
    private static final Set<String> VELOCITY_DISTRIBUTION_FIELDS = Set.of("mean", "sd", "min", "max");

    /** The fields of one presynaptic inhibition in {@link #PRESYNAPTIC_INHIBITION}. */
    private static final Set<String> PRESYNAPTIC_INHIBITION_FIELDS = Set.of("source", "gain", "latency", "tau");

    /**
     * The keys whose value maps a nerve, a nucleus or a type to its value. {@link #apply} reads
     * them only when the value is an object, and skips anything else without a word.
     */
    private static final Set<String> MAP_KEYS = Set.of(STORED_NEURONS, TRACT_STD, NERVE_STIMULUS,
            AFFERENT_GAMMA_ORDER, SYNAPSE_DISTANCE_DECAY, TRACT_SERIES, AXON_CONDUCTION_BLOCK, AXON_SEGMENT, MOTONEURON_LOSS, REINNERVATION,
            REINNERVATION_RULE, RECURRENT_DISCHARGE, FASCICULATION_RATE, FASCICULATION_ORIGIN, TRACT_SIZE_WEIGHT, IA_SIZE_WEIGHT, TRACT_SYNAPTIC_DELAY, PERSISTENT_MODULATION, AFFERENT_LOSS, AXON_VELOCITY_DISTRIBUTION, TRACT_ORDER_SERIES, TRACT_SPIKE_TRAINS, MUAP_MODEL, MUAP_FIRST_ORDER_FRACTION, HILL_ACTIVATION,
            HILL_ACCELERATION, HILL_SHORT_RANGE_STIFFNESS, HILL_COMPRESSION, MOMENT_ARM_SCALE, MOTOR_UNIT_FORCE, MUSCLE_FATIGUE, MOTOR_UNIT_RAIKOVA, PERSISTENT_SODIUM, SLOW_POTASSIUM_ACTIVATION, PRESYNAPTIC_INHIBITION,
            EMG_CROSSTALK);

    /**
     * Every key {@link #apply} reads at the top of the settings: the properties, the signals and
     * the maps. A key outside this set is ignored by {@link #apply}, so the scenario validator
     * refuses it: a misspelled name would otherwise run with the default and report success.
     */
    public static final Set<String> KEYS = Stream.of(PROPERTIES, SIGNALS, List.of(MVC_FRACTION, SUBJECT_SEED, SKIN_TEMPERATURE, POSITION_JOINT), List.copyOf(MAP_KEYS))
            .flatMap(List::stream).collect(Collectors.toUnmodifiableSet());

    private LegacySettings() {
    }

    /**
     * The names {@link #apply} reads inside the object at {@code path} of the settings, where the
     * empty path is the settings itself; null where the names are data rather than fields (the
     * nerves of {@link #NERVE_STIMULUS}, the "nucleus:type" of the maps) or where there is no
     * object to read. The objects with fields are a signal, the stimulus of a nerve, the velocity
     * distribution of a pool and the persistent sodium of a type of motoneuron.
     *
     * @param path the keys from the top of the settings, for example {@code ["nerveStimulus", "PTN"]}
     */
    public static Set<String> fieldsAt(List<String> path) {
        if (path.isEmpty()) {
            return KEYS;
        }
        if (path.size() == 1 && SIGNALS.contains(path.get(0))) {
            return SIGNAL_KEYS;
        }
        if (path.size() == 1 && POSITION_JOINT.equals(path.get(0))) {
            return POSITION_JOINT_FIELDS;
        }
        if (path.size() == 2 && NERVE_STIMULUS.equals(path.get(0))) {
            return NERVE_STIMULUS_FIELDS;
        }
        if (path.size() == 2 && (PERSISTENT_SODIUM.equals(path.get(0)) || SLOW_POTASSIUM_ACTIVATION.equals(path.get(0)))) {
            return PERSISTENT_SODIUM_FIELDS;
        }
        if (path.size() == 2 && AXON_VELOCITY_DISTRIBUTION.equals(path.get(0))) {
            return VELOCITY_DISTRIBUTION_FIELDS;
        }
        if (path.size() == 2 && AXON_SEGMENT.equals(path.get(0))) {
            return AXON_SEGMENT_FIELDS;
        }
        if (path.size() == 2 && PRESYNAPTIC_INHIBITION.equals(path.get(0))) {
            return PRESYNAPTIC_INHIBITION_FIELDS;
        }
        return null;
    }

    /**
     * Whether {@link #apply} reads the value at {@code path} only when it is an object: the signals,
     * the maps, the stimulus of each nerve, the velocity distribution of each pool and the persistent
     * sodium of each type of motoneuron. Any other value there is skipped without a word.
     */
    public static boolean objectAt(List<String> path) {
        return fieldsAt(path) != null || (path.size() == 1 && MAP_KEYS.contains(path.get(0)));
    }

    static void apply(Configuration conf, Map<String, Object> settings) {
        if (settings == null || settings.isEmpty()) {
            return;
        }
        List<String> unknown = LegacyChoices.problems(settings);
        if (!unknown.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", unknown));
        }
        for (String property : PROPERTIES) {
            if (!settings.containsKey(property) || settings.get(property) == null) {
                continue;
            }
            PropertyDescriptor pd = descriptor(property);
            Object raw = settings.get(property);
            Class<?> type = pd.getPropertyType();
            Object value;
            if (type == int.class) {
                value = ((Number) number(raw)).intValue();
            } else if (type == double.class) {
                value = ((Number) number(raw)).doubleValue();
            } else {
                value = raw.toString();
            }
            invoke(pd.getWriteMethod(), conf, value);
        }
        for (String key : SIGNALS) {
            if (settings.get(key) instanceof Map<?, ?> values) {
                ModulatingSignal signal = signal(conf, key);
                if (values.get("shape") != null) {
                    signal.setCdSignal(values.get("shape").toString());
                }
                for (String field : SIGNAL_FIELDS) {
                    if (values.get(field) != null) {
                        invoke(signalDescriptor(field).getWriteMethod(), signal,
                                ((Number) number(values.get(field))).doubleValue());
                    }
                }
                if (values.get("points") != null) {
                    signal.setSeries(points(values.get("points"), key));
                }
            }
        }
        if (settings.get(TRACT_STD) instanceof Map<?, ?> std) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory())
                        && std.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setStd(((Number) number(std.get(neu.getCdNucleus() + ":" + neu.getType()))).doubleValue());
                }
            }
        }
        if (settings.get(TRACT_SYNAPTIC_DELAY) instanceof Map<?, ?> spreads) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory())
                        && spreads.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setSynapticDelaySpread(((Number) number(spreads.get(neu.getCdNucleus() + ":" + neu.getType()))).doubleValue());
                }
            }
        }
        if (settings.get(AFFERENT_GAMMA_ORDER) instanceof Map<?, ?> orders) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.AF.equals(neu.getCategory())
                        && orders.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setGammaOrder(((Number) number(orders.get(neu.getCdNucleus() + ":" + neu.getType()))).intValue());
                }
            }
        }
        if (settings.get(TRACT_SERIES) instanceof Map<?, ?> series) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory())
                        && series.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setRateSeriesPoints(points(series.get(neu.getCdNucleus() + ":" + neu.getType()), TRACT_SERIES));
                }
            }
        }
        if (settings.get(TRACT_ORDER_SERIES) instanceof Map<?, ?> orderSeries) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory())
                        && orderSeries.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setOrderSeriesPoints(orderPoints(orderSeries.get(neu.getCdNucleus() + ":" + neu.getType())));
                }
            }
        }
        if (settings.get(TRACT_SPIKE_TRAINS) instanceof Map<?, ?> trains) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory())
                        && trains.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    String key = neu.getCdNucleus() + ":" + neu.getType();
                    double[][] given = spikeTrains(trains.get(key));
                    if (given.length != neu.getQuantity()) {
                        throw new IllegalArgumentException(trainCountMessage(key, neu.getQuantity(), given.length));
                    }
                    neu.setSpikeTrains(given);
                }
            }
        }
        if (settings.get(MVC_FRACTION) != null) {
            conf.setpercentageOfMVC(((Number) number(settings.get(MVC_FRACTION))).doubleValue());
        }
        if (settings.get(SUBJECT_SEED) != null) {
            conf.setSubjectSeed(subjectSeed(settings.get(SUBJECT_SEED)));
        }
        if (settings.get(SKIN_TEMPERATURE) != null) {
            conf.setSkinTemperature(Temperature.check(SKIN_TEMPERATURE,
                    ((Number) number(settings.get(SKIN_TEMPERATURE))).doubleValue()));
        }
        if (settings.get(POSITION_JOINT) instanceof Map<?, ?> joint) {
            conf.setPositionJointStiffness(positionJoint(joint, "stiffness", false));
            conf.setPositionJointViscosity(positionJoint(joint, "viscosity", false));
            conf.setPositionJointInertia(positionJoint(joint, "inertia", true));
        }
        if (settings.get(AXON_CONDUCTION_BLOCK) instanceof Map<?, ?> blocks) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && blocks.get(neu.getCdNucleus()) != null) {
                    neu.setBlockedAxons(((Number) number(blocks.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(AXON_SEGMENT) instanceof Map<?, ?> segments) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && segments.get(neu.getCdNucleus()) instanceof Map<?, ?> values) {
                    for (String field : List.of("from", "to")) {
                        if (values.get(field) == null) {
                            throw new IllegalArgumentException(AXON_SEGMENT + "." + neu.getCdNucleus()
                                    + ": from and to are both needed; " + field + " is missing");
                        }
                    }
                    Object factor = values.get("velocityFactor");
                    try {
                        neu.setAxonSegment(new AxonSegment(((Number) number(values.get("from"))).doubleValue(),
                                ((Number) number(values.get("to"))).doubleValue(),
                                factor == null ? 1.0 : ((Number) number(factor)).doubleValue()));
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException(AXON_SEGMENT + "." + neu.getCdNucleus() + ": " + e.getMessage(), e);
                    }
                }
            }
        }
        if (settings.get(MOTONEURON_LOSS) instanceof Map<?, ?> losses) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && losses.get(neu.getCdNucleus()) != null) {
                    neu.setMotoneuronLoss(((Number) number(losses.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(REINNERVATION) instanceof Map<?, ?> reinnervations) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && reinnervations.get(neu.getCdNucleus()) != null) {
                    neu.setReinnervation(((Number) number(reinnervations.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(REINNERVATION_RULE) instanceof Map<?, ?> rules) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && rules.get(neu.getCdNucleus()) != null) {
                    neu.setReinnervationRule(rules.get(neu.getCdNucleus()).toString());
                }
            }
        }
        if (settings.get(RECURRENT_DISCHARGE) instanceof Map<?, ?> discharges) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && discharges.get(neu.getCdNucleus()) != null) {
                    neu.setRecurrentDischarge(((Number) number(discharges.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(FASCICULATION_RATE) instanceof Map<?, ?> rates) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && rates.get(neu.getCdNucleus()) != null) {
                    neu.setFasciculationRate(((Number) number(rates.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(FASCICULATION_ORIGIN) instanceof Map<?, ?> origins) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && origins.get(neu.getCdNucleus()) != null) {
                    neu.setFasciculationOrigin(origins.get(neu.getCdNucleus()).toString());
                }
            }
        }
        if (settings.get(TRACT_SIZE_WEIGHT) instanceof Map<?, ?> exponents) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && exponents.get(neu.getCdNucleus()) != null) {
                    neu.setTractSizeWeight(((Number) number(exponents.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(IA_SIZE_WEIGHT) instanceof Map<?, ?> iaExponents) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && iaExponents.get(neu.getCdNucleus()) != null) {
                    neu.setIaSizeWeight(((Number) number(iaExponents.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(AFFERENT_LOSS) instanceof Map<?, ?> afferentLosses) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.AF.equals(neu.getCategory())
                        && afferentLosses.get(neu.getCdNucleus() + ":" + neu.getType()) != null) {
                    neu.setAfferentLoss(((Number) number(afferentLosses.get(neu.getCdNucleus() + ":" + neu.getType())))
                            .doubleValue());
                }
            }
        }
        if (settings.get(PERSISTENT_MODULATION) instanceof Map<?, ?> modulations) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && modulations.get(neu.getCdNucleus()) != null) {
                    neu.setPersistentModulation(((Number) number(modulations.get(neu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(AXON_VELOCITY_DISTRIBUTION) instanceof Map<?, ?> velocities) {
            for (Object o : conf.getNeuronTypes()) {
                if (!(o instanceof NeuronVO neu)) {
                    continue;
                }
                String entry = ReMoto.MN.equals(neu.getCategory()) ? neu.getCdNucleus()
                        : ReMoto.AF.equals(neu.getCategory()) ? neu.getCdNucleus() + ":" + neu.getType() : null;
                if (entry != null && velocities.get(entry) instanceof Map<?, ?> values) {
                    for (String field : List.of("mean", "sd", "min", "max")) {
                        if (values.get(field) == null) {
                            throw new IllegalArgumentException(AXON_VELOCITY_DISTRIBUTION + "." + entry
                                    + ": mean, sd, min and max are all needed; " + field + " is missing");
                        }
                    }
                    neu.setVelocityDistribution(((Number) number(values.get("mean"))).doubleValue(),
                            ((Number) number(values.get("sd"))).doubleValue(),
                            ((Number) number(values.get("min"))).doubleValue(),
                            ((Number) number(values.get("max"))).doubleValue());
                }
            }
        }
        if (settings.get(PRESYNAPTIC_INHIBITION) instanceof Map<?, ?> inhibitions) {
            Map<String, Set<String>> valid = entries(conf);
            for (String target : valid.get(PRESYNAPTIC_INHIBITION)) {
                if (!(inhibitions.get(target) instanceof Map<?, ?> values)) {
                    continue;
                }
                for (String field : List.of("source", "gain", "latency", "tau")) {
                    if (values.get(field) == null) {
                        throw new IllegalArgumentException(PRESYNAPTIC_INHIBITION + "." + target
                                + ": source, gain, latency and tau are all needed; " + field + " is missing");
                    }
                }
                String source = values.get("source").toString().trim();
                if (!valid.get(STORED_NEURONS).contains(source)) {
                    throw new IllegalArgumentException(PRESYNAPTIC_INHIBITION + "." + target + ": the source "
                            + source + " is not a \"nucleus:type\" of this scenario");
                }
                String[] parts = target.split(">", 2);
                PresynapticInhibitionVO vo = conf.getPresynapticInhibition(parts[0], parts[1]);
                vo.setSource(source);
                vo.setGain(((Number) number(values.get("gain"))).doubleValue());
                vo.setLatency(((Number) number(values.get("latency"))).doubleValue());
                vo.setTau(((Number) number(values.get("tau"))).doubleValue());
            }
        }
        if (settings.get(EMG_CROSSTALK) instanceof Map<?, ?> crosstalks) {
            for (String pair : entries(conf).get(EMG_CROSSTALK)) {
                if (crosstalks.get(pair) != null) {
                    String[] parts = pair.split(">", 2);
                    conf.getEmgCrosstalk(parts[0], parts[1])
                            .setFraction(((Number) number(crosstalks.get(pair))).doubleValue());
                }
            }
        }
        if (settings.get(SLOW_POTASSIUM_ACTIVATION) instanceof Map<?, ?> activation) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && activation.get(neu.getCdNucleus() + ":" + neu.getType()) instanceof Map<?, ?> values) {
                    if (values.get("from") != null) {
                        neu.setSlowPotassiumActivation1(((Number) number(values.get("from"))).doubleValue());
                    }
                    if (values.get("to") != null) {
                        neu.setSlowPotassiumActivation2(((Number) number(values.get("to"))).doubleValue());
                    }
                }
            }
        }
        if (settings.get(PERSISTENT_SODIUM) instanceof Map<?, ?> sodium) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                        && sodium.get(neu.getCdNucleus() + ":" + neu.getType()) instanceof Map<?, ?> values) {
                    if (values.get("from") != null) {
                        neu.setPersistentSodium1(((Number) number(values.get("from"))).doubleValue());
                    }
                    if (values.get("to") != null) {
                        neu.setPersistentSodium2(((Number) number(values.get("to"))).doubleValue());
                    }
                }
            }
        }
        if (settings.get(MOTOR_UNIT_FORCE) instanceof Map<?, ?> forces && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (!(o instanceof MotorUnitVO mu)) {
                    continue;
                }
                if (forces.get(mu.getCdNucleus() + ":" + mu.getType()) instanceof List<?> v && v.size() == 4) {
                    mu.settwTet1(((Number) number(v.get(0))).doubleValue());
                    mu.settwTet2(((Number) number(v.get(1))).doubleValue());
                    mu.setb1(((Number) number(v.get(2))).doubleValue());
                    mu.setb2(((Number) number(v.get(3))).doubleValue());
                }
            }
        }
        if (settings.get(MUSCLE_FATIGUE) instanceof Map<?, ?> fatigabilities && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && fatigabilities.get(mu.getCdNucleus() + ":" + mu.getType()) != null) {
                    mu.setFatigability(((Number) number(fatigabilities.get(mu.getCdNucleus() + ":" + mu.getType()))).doubleValue());
                }
            }
        }
        if (settings.get(MOTOR_UNIT_RAIKOVA) instanceof Map<?, ?> twitches && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu
                        && twitches.get(mu.getCdNucleus() + ":" + mu.getType()) instanceof List<?> v
                        && (v.size() == 6 || v.size() == 10)) {
                    mu.setTwitchTension1Raikova(((Number) number(v.get(0))).doubleValue());
                    mu.setTwitchTension2Raikova(((Number) number(v.get(1))).doubleValue());
                    mu.setContractionTime1Raikova(((Number) number(v.get(2))).doubleValue());
                    mu.setContractionTime2Raikova(((Number) number(v.get(3))).doubleValue());
                    mu.setHalfRelaxationTimeRaikova1(((Number) number(v.get(4))).doubleValue());
                    mu.setHalfRelaxationTimeRaikova2(((Number) number(v.get(5))).doubleValue());
                    if (v.size() == 6) {
                        continue;
                    }
                    mu.setbRaikova1(((Number) number(v.get(6))).doubleValue());
                    mu.setbRaikova2(((Number) number(v.get(7))).doubleValue());
                    mu.settwTetRaikova1(((Number) number(v.get(8))).doubleValue());
                    mu.settwTetRaikova2(((Number) number(v.get(9))).doubleValue());
                }
            }
        }
        if (settings.get(MUAP_MODEL) instanceof Map<?, ?> muaps && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && muaps.get(mu.getCdNucleus()) != null) {
                    mu.setMuapModel(muaps.get(mu.getCdNucleus()).toString());
                }
            }
        }
        if (settings.get(MUAP_FIRST_ORDER_FRACTION) instanceof Map<?, ?> fractions && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && fractions.get(mu.getCdNucleus()) != null) {
                    mu.setMuapFirstOrderFraction(((Number) number(fractions.get(mu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(HILL_ACTIVATION) instanceof Map<?, ?> activations && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && activations.get(mu.getCdNucleus()) != null) {
                    mu.setHillActivation(activations.get(mu.getCdNucleus()).toString());
                }
            }
        }
        if (settings.get(HILL_ACCELERATION) instanceof Map<?, ?> accelerations && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && accelerations.get(mu.getCdNucleus()) != null) {
                    mu.setHillAcceleration(accelerations.get(mu.getCdNucleus()).toString());
                }
            }
        }
        if (settings.get(MOMENT_ARM_SCALE) instanceof Map<?, ?> scales && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && scales.get(mu.getCdNucleus()) != null) {
                    mu.setMomentArmScale(((Number) number(scales.get(mu.getCdNucleus()))).doubleValue());
                }
            }
        }
        if (settings.get(HILL_SHORT_RANGE_STIFFNESS) instanceof Map<?, ?> stiffnesses && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && stiffnesses.get(mu.getCdNucleus()) != null) {
                    if (!(stiffnesses.get(mu.getCdNucleus()) instanceof List<?> v) || v.size() != 3) {
                        mu.setHillShortRangeStiffness(new double[0]);
                        continue;
                    }
                    mu.setHillShortRangeStiffness(new double[] {((Number) number(v.get(0))).doubleValue(),
                            ((Number) number(v.get(1))).doubleValue(), ((Number) number(v.get(2))).doubleValue()});
                }
            }
        }
        if (settings.get(HILL_COMPRESSION) instanceof Map<?, ?> compressions && conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && compressions.get(mu.getCdNucleus()) != null) {
                    if (!(compressions.get(mu.getCdNucleus()) instanceof List<?> v) || v.size() != 3) {
                        mu.setHillCompression(new double[0]);
                        continue;
                    }
                    mu.setHillCompression(new double[] {((Number) number(v.get(0))).doubleValue(),
                            ((Number) number(v.get(1))).doubleValue(), ((Number) number(v.get(2))).doubleValue()});
                }
            }
        }
        if (settings.get(SYNAPSE_DISTANCE_DECAY) instanceof Map<?, ?> decays && conf.getSynapseTypes() != null) {
            for (Object o : conf.getSynapseTypes().values()) {
                if (o instanceof ConductanceVO g && decays.get(g.settingsKey()) != null) {
                    g.setDistanceDecay(((Number) number(decays.get(g.settingsKey()))).doubleValue());
                }
            }
        }
        if (settings.get(NERVE_STIMULUS) instanceof Map<?, ?> nerves) {
            for (Object o : nerves(conf)) {
                if (o instanceof NerveVO nerve && nerves.get(nerve.getCdNerve()) instanceof Map<?, ?> values) {
                    if (values.get("pulseWidth") != null) {
                        nerve.setPulseWidth(((Number) number(values.get("pulseWidth"))).doubleValue());
                    }
                    if (values.get("thresholdModel") != null) {
                        nerve.setThresholdModel(values.get("thresholdModel").toString());
                    }
                    if (values.get("tauMotor") != null) {
                        nerve.setTauMotor(((Number) number(values.get("tauMotor"))).doubleValue());
                    }
                    if (values.get("tauSensory") != null) {
                        nerve.setTauSensory(((Number) number(values.get("tauSensory"))).doubleValue());
                    }
                    if (values.get("thresholdFluctuation") != null) {
                        nerve.setThresholdFluctuation(((Number) number(values.get("thresholdFluctuation"))).doubleValue());
                    }
                    if (values.get("secondPulseInterval") != null) {
                        nerve.setSecondPulseInterval(((Number) number(values.get("secondPulseInterval"))).doubleValue());
                    }
                    if (values.get("secondPulsePeak") != null) {
                        // without the interval there is no second pulse, and the intensity would change nothing
                        if (nerve.getSecondPulseInterval() == null) {
                            throw new IllegalArgumentException(NERVE_STIMULUS + "." + nerve.getCdNerve()
                                    + ".secondPulsePeak needs a secondPulseInterval");
                        }
                        nerve.setSecondPulsePeak(((Number) number(values.get("secondPulsePeak"))).doubleValue());
                    }
                    if (values.get("pulseSteps") != null) {
                        nerve.setPulseSteps(values.get("pulseSteps").toString());
                    }
                    if (values.get("temperature") != null) {
                        // only the node of Ranvier has a temperature: elsewhere it would change nothing
                        if (!NerveVO.NODE_THRESHOLD.equals(nerve.getThresholdModel())) {
                            throw new IllegalArgumentException(NERVE_STIMULUS + "." + nerve.getCdNerve()
                                    + ".temperature needs the thresholdModel \"" + NerveVO.NODE_THRESHOLD + "\"");
                        }
                        nerve.setNodeTemperature(((Number) number(values.get("temperature"))).doubleValue());
                    }
                }
            }
        }
        if (settings.get(STORED_NEURONS) instanceof Map<?, ?> stored) {
            for (Object o : conf.getNeuronTypes()) {
                if (o instanceof NeuronVO neu && stored.get(neu.getCdNucleus() + ":" + neu.getType()) instanceof List<?> idx) {
                    if (!idx.isEmpty()) {
                        neu.setIndexStoreVm1(((Number) number(idx.get(0))).intValue());
                    }
                    if (idx.size() > 1) {
                        neu.setIndexStoreVm2(((Number) number(idx.get(1))).intValue());
                    }
                }
            }
        }
    }

    /**
     * The entries each map of the settings can name in this configuration, matched as
     * {@link #apply} matches them: "nucleus:type" of any neuron for {@link #STORED_NEURONS}, of a
     * descending tract for {@link #TRACT_STD}, {@link #TRACT_SERIES}, {@link #TRACT_ORDER_SERIES},
     * {@link #TRACT_SPIKE_TRAINS} and {@link #TRACT_SYNAPTIC_DELAY}, of an afferent for
     * {@link #AFFERENT_GAMMA_ORDER} and {@link #AFFERENT_LOSS}, of a motoneuron for {@link #PERSISTENT_SODIUM}, of a motor unit
     * type for {@link #MOTOR_UNIT_FORCE} and {@link #MUSCLE_FATIGUE}; the muscle of a motor unit type for {@link #MUAP_MODEL}, {@link #MUAP_FIRST_ORDER_FRACTION}, {@link #HILL_ACTIVATION},
     * {@link #HILL_ACCELERATION}, {@link #HILL_SHORT_RANGE_STIFFNESS}, {@link #HILL_COMPRESSION} and {@link #MOMENT_ARM_SCALE}; the
     * nucleus of a motoneuron pool for {@link #AXON_CONDUCTION_BLOCK}, {@link #AXON_SEGMENT}, {@link #MOTONEURON_LOSS}, {@link #REINNERVATION},
     * {@link #REINNERVATION_RULE}, {@link #RECURRENT_DISCHARGE}, {@link #FASCICULATION_RATE}, {@link #FASCICULATION_ORIGIN},
     * {@link #TRACT_SIZE_WEIGHT}, {@link #IA_SIZE_WEIGHT} and {@link #PERSISTENT_MODULATION}; the nucleus
     * of a motoneuron pool or "nucleus:type" of an afferent for {@link #AXON_VELOCITY_DISTRIBUTION}; "pre>nucleus:type" of a
     * synapse for {@link #SYNAPSE_DISTANCE_DECAY}; "type>pool" of an afferent type and a motoneuron pool for
     * {@link #PRESYNAPTIC_INHIBITION}; "source>electrode" of two muscles with motor units for
     * {@link #EMG_CROSSTALK}; the code of a nerve for {@link #NERVE_STIMULUS}.
     *
     * <p>An entry outside its set matches nothing, so {@link #apply} skips it without a word; the
     * scenario validator refuses it. The filters here must stay those of {@link #apply}, right
     * above; {@code SettingsKeysTest} checks that everything the editor saves is in these sets.
     *
     * @param conf the configuration assembled from the tables, before the settings are applied
     */
    public static Map<String, Set<String>> entries(Configuration conf) {
        Map<String, Set<String>> entries = new LinkedHashMap<>();
        MAP_KEYS.forEach(k -> entries.put(k, new java.util.TreeSet<>()));
        for (Object o : conf.getNeuronTypes()) {
            if (!(o instanceof NeuronVO neu)) {
                continue;
            }
            String key = neu.getCdNucleus() + ":" + neu.getType();
            entries.get(STORED_NEURONS).add(key);
            if (ReMoto.TR.equals(neu.getCategory())) {
                entries.get(TRACT_STD).add(key);
                entries.get(TRACT_SERIES).add(key);
                entries.get(TRACT_ORDER_SERIES).add(key);
                entries.get(TRACT_SPIKE_TRAINS).add(key);
                entries.get(TRACT_SYNAPTIC_DELAY).add(key);
            } else if (ReMoto.AF.equals(neu.getCategory())) {
                entries.get(AFFERENT_GAMMA_ORDER).add(key);
                entries.get(AFFERENT_LOSS).add(key);
                entries.get(AXON_VELOCITY_DISTRIBUTION).add(key);
            } else if (ReMoto.MN.equals(neu.getCategory())) {
                entries.get(AXON_CONDUCTION_BLOCK).add(neu.getCdNucleus());
                entries.get(AXON_SEGMENT).add(neu.getCdNucleus());
                entries.get(MOTONEURON_LOSS).add(neu.getCdNucleus());
                entries.get(REINNERVATION).add(neu.getCdNucleus());
                entries.get(REINNERVATION_RULE).add(neu.getCdNucleus());
                entries.get(RECURRENT_DISCHARGE).add(neu.getCdNucleus());
                entries.get(FASCICULATION_RATE).add(neu.getCdNucleus());
                entries.get(FASCICULATION_ORIGIN).add(neu.getCdNucleus());
                entries.get(TRACT_SIZE_WEIGHT).add(neu.getCdNucleus());
                entries.get(IA_SIZE_WEIGHT).add(neu.getCdNucleus());
                entries.get(PERSISTENT_MODULATION).add(neu.getCdNucleus());
                entries.get(AXON_VELOCITY_DISTRIBUTION).add(neu.getCdNucleus());
                entries.get(PERSISTENT_SODIUM).add(key);
                entries.get(SLOW_POTASSIUM_ACTIVATION).add(key);
            }
        }
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu) {
                    entries.get(MOTOR_UNIT_FORCE).add(mu.getCdNucleus() + ":" + mu.getType());
                    entries.get(MUSCLE_FATIGUE).add(mu.getCdNucleus() + ":" + mu.getType());
                    entries.get(MOTOR_UNIT_RAIKOVA).add(mu.getCdNucleus() + ":" + mu.getType());
                    entries.get(MUAP_MODEL).add(mu.getCdNucleus());
                    entries.get(MUAP_FIRST_ORDER_FRACTION).add(mu.getCdNucleus());
                    entries.get(HILL_ACTIVATION).add(mu.getCdNucleus());
                    entries.get(HILL_ACCELERATION).add(mu.getCdNucleus());
                    entries.get(HILL_SHORT_RANGE_STIFFNESS).add(mu.getCdNucleus());
                    entries.get(HILL_COMPRESSION).add(mu.getCdNucleus());
                    entries.get(MOMENT_ARM_SCALE).add(mu.getCdNucleus());
                }
            }
        }
        if (conf.getSynapseTypes() != null) {
            for (Object o : conf.getSynapseTypes().values()) {
                if (o instanceof ConductanceVO g) {
                    entries.get(SYNAPSE_DISTANCE_DECAY).add(g.settingsKey());
                }
            }
        }
        for (Object o : nerves(conf)) {
            if (o instanceof NerveVO nerve) {
                entries.get(NERVE_STIMULUS).add(nerve.getCdNerve());
            }
        }
        // the terminals of every type of afferent on every motoneuron pool
        Set<String> afferentTypes = new java.util.TreeSet<>();
        Set<String> pools = new java.util.TreeSet<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.AF.equals(neu.getCategory())) {
                afferentTypes.add(neu.getType());
            } else if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())) {
                pools.add(neu.getCdNucleus());
            }
        }
        for (String type : afferentTypes) {
            for (String pool : pools) {
                entries.get(PRESYNAPTIC_INHIBITION).add(type + ">" + pool);
            }
        }
        // every ordered pair of two muscles with motor units: the source and the electrode
        Set<String> muscles = new java.util.TreeSet<>(entries.get(MUAP_MODEL));
        for (String source : muscles) {
            for (String electrode : muscles) {
                if (!source.equals(electrode)) {
                    entries.get(EMG_CROSSTALK).add(source + ">" + electrode);
                }
            }
        }
        return entries;
    }

    /**
     * Properties the old site did not have: they go into the {@code settings} only when they depart
     * from the default, so that a scenario that never chose them keeps saving exactly what it used
     * to. The others are always saved, as the original did.
     *
     * <p>The rule of the persistent calcium current is among the others, although it is new too: a file without it means
     * "original", and a new scenario gets "sustained" ({@link NewScenario}), so an edited one says which it has
     * (issue #222).
     */
    private static final Map<String, Object> ADDED_DEFAULTS =
            Map.of("cdMotoneuronModel", ReMoto.mnModelPulse, "spindleMass", MileusnicSpindle.Mass.ORIGINAL.code(),
                    "spindleChain", MileusnicSpindle.Chain.ORIGINAL.code(),
                    "fastDepressionTau", 0.0, "fastDepressionVariation", 0.0);

    /**
     * @param before   the scenario as it was loaded, before the editing
     * @param original its settings: what was already stored stays stored
     */
    static Map<String, Object> capture(Configuration conf, Configuration before, Map<String, Object> original) {
        Map<String, Object> settings = capture(conf);
        Map<String, Object> twitches = new LinkedHashMap<>();
        Map<?, ?> stored = original != null && original.get(MOTOR_UNIT_RAIKOVA) instanceof Map<?, ?> m ? m : Map.of();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (!(o instanceof MotorUnitVO mu)) {
                    continue;
                }
                String key = mu.getCdNucleus() + ":" + mu.getType();
                List<Double> now = raikova(mu);
                List<Double> saturation = raikovaSaturation(mu);
                // A type nobody changed and nobody had stored is not written: its peak and its
                // time-to-peak go on following those of the second-order twitch
                boolean changed = true;
                // The saturation is written only when it was changed or had been stored, so that
                // the twitches stored before it had a place keep their six numbers
                boolean saturationChanged = false;
                for (Object b : before.getMotorunitsTypes()) {
                    if (b instanceof MotorUnitVO was && key.equals(was.getCdNucleus() + ":" + was.getType())) {
                        changed = !raikova(was).equals(now);
                        saturationChanged = !raikovaSaturation(was).equals(saturation);
                    }
                }
                boolean saturationStored = stored.get(key) instanceof List<?> l && l.size() == 10;
                if (changed || saturationChanged || stored.containsKey(key)) {
                    List<Double> value = new ArrayList<>(now);
                    if (saturationChanged || saturationStored) {
                        value.addAll(saturation);
                    }
                    twitches.put(key, value);
                }
            }
        }
        if (!twitches.isEmpty()) {
            settings.put(MOTOR_UNIT_RAIKOVA, twitches);
        }
        // The same for the persistent sodium: a type nobody changed and nobody had stored is not
        // written, and its default goes on running along the pool, even if the pool changed size
        Map<String, Object> sodium = new LinkedHashMap<>();
        Map<?, ?> storedSodium = original != null && original.get(PERSISTENT_SODIUM) instanceof Map<?, ?> m ? m : Map.of();
        for (Object o : conf.getNeuronTypes()) {
            if (!(o instanceof NeuronVO neu) || !ReMoto.MN.equals(neu.getCategory())) {
                continue;
            }
            String key = neu.getCdNucleus() + ":" + neu.getType();
            boolean changed = true;
            for (Object b : before.getNeuronTypes()) {
                if (b instanceof NeuronVO was && ReMoto.MN.equals(was.getCategory())
                        && key.equals(was.getCdNucleus() + ":" + was.getType())) {
                    changed = Double.compare(was.getPersistentSodium1(), neu.getPersistentSodium1()) != 0
                            || Double.compare(was.getPersistentSodium2(), neu.getPersistentSodium2()) != 0;
                }
            }
            if (changed || storedSodium.containsKey(key)) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("from", neu.getPersistentSodium1());
                values.put("to", neu.getPersistentSodium2());
                sodium.put(key, values);
            }
        }
        if (!sodium.isEmpty()) {
            settings.put(PERSISTENT_SODIUM, sodium);
        }
        // only a type that departs from the code's default: a scenario that never touched it keeps
        // saving what it used to
        Map<String, Object> activation = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && !neu.hasDefaultSlowPotassiumActivation()) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("from", neu.getSlowPotassiumActivation1());
                values.put("to", neu.getSlowPotassiumActivation2());
                activation.put(neu.getCdNucleus() + ":" + neu.getType(), values);
            }
        }
        if (!activation.isEmpty()) {
            settings.put(SLOW_POTASSIUM_ACTIVATION, activation);
        }
        return settings;
    }

    /**
     * Puts the default persistent sodium in every end of a type of motoneuron that the settings did
     * not set: the value of {@link NeuronVO#persistentSodiumAlongThePool} where the type starts and
     * ends in its pool, so that the default runs along the pool. The loader calls it after
     * {@link #apply}, which may have set some ends; the editor shows the values and a type whose
     * values were not changed is not saved ({@link #capture(Configuration, Configuration, Map)}).
     */
    static void persistentSodiumAlongThePool(Configuration conf) {
        if (conf.getNeuronTypes() == null) {
            return;
        }
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())) {
                int s = quantity(conf, neu.getCdNucleus(), ReMoto.S);
                int fr = quantity(conf, neu.getCdNucleus(), ReMoto.FR);
                int ff = quantity(conf, neu.getCdNucleus(), ReMoto.FF);
                int first = ReMoto.FR.equals(neu.getType()) ? s : ReMoto.FF.equals(neu.getType()) ? s + fr : 0;
                neu.fillPersistentSodium(first, s + fr + ff);
            }
        }
    }

    private static int quantity(Configuration conf, String nucleus, String type) {
        NeuronVO neu = conf.getNeuronType(nucleus, type);
        return neu == null ? 0 : neu.getQuantity();
    }

    private static List<Double> raikova(MotorUnitVO mu) {
        return List.of(mu.getTwitchTension1Raikova(), mu.getTwitchTension2Raikova(), mu.getContractionTime1Raikova(),
                mu.getContractionTime2Raikova(), mu.getHalfRelaxationTimeRaikova1(), mu.getHalfRelaxationTimeRaikova2());
    }

    /** The saturation of the Raikova-Aladjov model: [b1, b2, twitchTetanus1, twitchTetanus2]. */
    private static List<Double> raikovaSaturation(MotorUnitVO mu) {
        return List.of(mu.getbRaikova1(), mu.getbRaikova2(), mu.gettwTetRaikova1(), mu.gettwTetRaikova2());
    }

    static Map<String, Object> capture(Configuration conf) {
        Map<String, Object> settings = new LinkedHashMap<>();
        for (String property : PROPERTIES) {
            Object value = invoke(descriptor(property).getReadMethod(), conf);
            if (value == null || value.equals(ADDED_DEFAULTS.get(property))) {
                continue;
            }
            settings.put(property, value);
        }
        Map<String, Object> stored = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && (ReMoto.MN.equals(neu.getCategory()) || ReMoto.IN.equals(neu.getCategory()))) {
                int[] idx = neu.storedIndexes();
                if (idx[0] != -1 || idx[1] != -1) {
                    stored.put(neu.getCdNucleus() + ":" + neu.getType(), List.of(idx[0], idx[1]));
                }
            }
        }
        if (!stored.isEmpty()) {
            settings.put(STORED_NEURONS, stored);
        }
        Map<String, Object> std = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && neu.getStd() != 0) {
                std.put(neu.getCdNucleus() + ":" + neu.getType(), neu.getStd());
            }
        }
        if (!std.isEmpty()) {
            settings.put(TRACT_STD, std);
        }
        Map<String, Object> spreads = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && neu.getSynapticDelaySpread() > 0) {
                spreads.put(neu.getCdNucleus() + ":" + neu.getType(), neu.getSynapticDelaySpread());
            }
        }
        if (!spreads.isEmpty()) {
            settings.put(TRACT_SYNAPTIC_DELAY, spreads);
        }
        Map<String, Object> orders = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.AF.equals(neu.getCategory()) && neu.getGammaOrder() > 0) {
                orders.put(neu.getCdNucleus() + ":" + neu.getType(), neu.getGammaOrder());
            }
        }
        if (!orders.isEmpty()) {
            settings.put(AFFERENT_GAMMA_ORDER, orders);
        }
        Map<String, Object> series = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && neu.getRateSeriesPoints() != null) {
                series.put(neu.getCdNucleus() + ":" + neu.getType(), pairs(neu.getRateSeriesPoints()));
            }
        }
        if (!series.isEmpty()) {
            settings.put(TRACT_SERIES, series);
        }
        Map<String, Object> orderSeries = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && neu.getOrderSeriesPoints() != null) {
                orderSeries.put(neu.getCdNucleus() + ":" + neu.getType(), pairs(neu.getOrderSeriesPoints()));
            }
        }
        if (!orderSeries.isEmpty()) {
            settings.put(TRACT_ORDER_SERIES, orderSeries);
        }
        Map<String, Object> spikeTrains = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && neu.hasSpikeTrains()) {
                List<List<Double>> trains = new ArrayList<>();
                for (double[] train : neu.getSpikeTrains()) {
                    trains.add(java.util.Arrays.stream(train).boxed().toList());
                }
                spikeTrains.put(neu.getCdNucleus() + ":" + neu.getType(), trains);
            }
        }
        if (!spikeTrains.isEmpty()) {
            settings.put(TRACT_SPIKE_TRAINS, spikeTrains);
        }
        if (conf.getpercentageOfMVC() != ORIGINAL_PERCENTAGE_OF_MVC) {
            settings.put(MVC_FRACTION, conf.getpercentageOfMVC());
        }
        if (conf.getSubjectSeed() != null) {
            settings.put(SUBJECT_SEED, conf.getSubjectSeed());
        }
        if (conf.getSkinTemperature() != null) {
            settings.put(SKIN_TEMPERATURE, conf.getSkinTemperature());
        }
        Map<String, Object> joint = new LinkedHashMap<>();
        if (conf.getPositionJointStiffness() != null) {
            joint.put("stiffness", conf.getPositionJointStiffness());
        }
        if (conf.getPositionJointViscosity() != null) {
            joint.put("viscosity", conf.getPositionJointViscosity());
        }
        if (conf.getPositionJointInertia() != null) {
            joint.put("inertia", conf.getPositionJointInertia());
        }
        if (!joint.isEmpty()) {
            settings.put(POSITION_JOINT, joint);
        }
        Map<String, Object> forces = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu) {
                    forces.put(mu.getCdNucleus() + ":" + mu.getType(),
                            List.of(mu.gettwTet1(), mu.gettwTet2(), mu.getb1(), mu.getb2()));
                }
            }
        }
        if (!forces.isEmpty()) {
            settings.put(MOTOR_UNIT_FORCE, forces);
        }
        Map<String, Object> fatigabilities = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getFatigability() > 0) {
                    fatigabilities.put(mu.getCdNucleus() + ":" + mu.getType(), mu.getFatigability());
                }
            }
        }
        if (!fatigabilities.isEmpty()) {
            settings.put(MUSCLE_FATIGUE, fatigabilities);
        }
        Map<String, Object> muaps = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getMuapModel() != null) {
                    muaps.put(mu.getCdNucleus(), mu.getMuapModel());
                }
            }
        }
        if (!muaps.isEmpty()) {
            settings.put(MUAP_MODEL, muaps);
        }
        Map<String, Object> firstOrder = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getMuapFirstOrderFraction() != null) {
                    firstOrder.put(mu.getCdNucleus(), mu.getMuapFirstOrderFraction());
                }
            }
        }
        if (!firstOrder.isEmpty()) {
            settings.put(MUAP_FIRST_ORDER_FRACTION, firstOrder);
        }
        Map<String, Object> activations = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getHillActivation() != null) {
                    activations.put(mu.getCdNucleus(), mu.getHillActivation());
                }
            }
        }
        if (!activations.isEmpty()) {
            settings.put(HILL_ACTIVATION, activations);
        }
        Map<String, Object> accelerations = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getHillAcceleration() != null) {
                    accelerations.put(mu.getCdNucleus(), mu.getHillAcceleration());
                }
            }
        }
        if (!accelerations.isEmpty()) {
            settings.put(HILL_ACCELERATION, accelerations);
        }
        Map<String, Object> armScales = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getMomentArmScale() != null) {
                    armScales.put(mu.getCdNucleus(), mu.getMomentArmScale());
                }
            }
        }
        if (!armScales.isEmpty()) {
            settings.put(MOMENT_ARM_SCALE, armScales);
        }
        Map<String, Object> stiffnesses = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getHillShortRangeStiffness() != null) {
                    double[] v = mu.getHillShortRangeStiffness();
                    stiffnesses.put(mu.getCdNucleus(), List.of(v[0], v[1], v[2]));
                }
            }
        }
        if (!stiffnesses.isEmpty()) {
            settings.put(HILL_SHORT_RANGE_STIFFNESS, stiffnesses);
        }
        Map<String, Object> compressions = new LinkedHashMap<>();
        if (conf.getMotorunitsTypes() != null) {
            for (Object o : conf.getMotorunitsTypes()) {
                if (o instanceof MotorUnitVO mu && mu.getHillCompression() != null) {
                    double[] v = mu.getHillCompression();
                    compressions.put(mu.getCdNucleus(), List.of(v[0], v[1], v[2]));
                }
            }
        }
        if (!compressions.isEmpty()) {
            settings.put(HILL_COMPRESSION, compressions);
        }
        Map<String, Object> blocks = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getBlockedAxons() > 0) {
                blocks.put(neu.getCdNucleus(), neu.getBlockedAxons());
            }
        }
        if (!blocks.isEmpty()) {
            settings.put(AXON_CONDUCTION_BLOCK, blocks);
        }
        Map<String, Object> segments = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getAxonSegment() != null) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("from", neu.getAxonSegment().from());
                values.put("to", neu.getAxonSegment().to());
                values.put("velocityFactor", neu.getAxonSegment().velocityFactor());
                segments.put(neu.getCdNucleus(), values);
            }
        }
        if (!segments.isEmpty()) {
            settings.put(AXON_SEGMENT, segments);
        }
        Map<String, Object> losses = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getMotoneuronLoss() > 0) {
                losses.put(neu.getCdNucleus(), neu.getMotoneuronLoss());
            }
        }
        if (!losses.isEmpty()) {
            settings.put(MOTONEURON_LOSS, losses);
        }
        Map<String, Object> reinnervations = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getReinnervation() > 0) {
                reinnervations.put(neu.getCdNucleus(), neu.getReinnervation());
            }
        }
        if (!reinnervations.isEmpty()) {
            settings.put(REINNERVATION, reinnervations);
        }
        Map<String, Object> rules = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getReinnervationRule() != null) {
                rules.put(neu.getCdNucleus(), neu.getReinnervationRule());
            }
        }
        if (!rules.isEmpty()) {
            settings.put(REINNERVATION_RULE, rules);
        }
        Map<String, Object> discharges = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getRecurrentDischarge() > 0) {
                discharges.put(neu.getCdNucleus(), neu.getRecurrentDischarge());
            }
        }
        if (!discharges.isEmpty()) {
            settings.put(RECURRENT_DISCHARGE, discharges);
        }
        Map<String, Object> fasciculations = new LinkedHashMap<>();
        Map<String, Object> origins = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())) {
                if (neu.getFasciculationRate() > 0) {
                    fasciculations.put(neu.getCdNucleus(), neu.getFasciculationRate());
                }
                if (neu.getFasciculationOrigin() != null) {
                    origins.put(neu.getCdNucleus(), neu.getFasciculationOrigin());
                }
            }
        }
        if (!fasciculations.isEmpty()) {
            settings.put(FASCICULATION_RATE, fasciculations);
        }
        if (!origins.isEmpty()) {
            settings.put(FASCICULATION_ORIGIN, origins);
        }
        Map<String, Object> exponents = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getTractSizeWeight() > 0) {
                exponents.put(neu.getCdNucleus(), neu.getTractSizeWeight());
            }
        }
        if (!exponents.isEmpty()) {
            settings.put(TRACT_SIZE_WEIGHT, exponents);
        }
        Map<String, Object> iaExponents = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && neu.getIaSizeWeight() > 0) {
                iaExponents.put(neu.getCdNucleus(), neu.getIaSizeWeight());
            }
        }
        if (!iaExponents.isEmpty()) {
            settings.put(IA_SIZE_WEIGHT, iaExponents);
        }
        Map<String, Object> afferentLosses = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.AF.equals(neu.getCategory()) && neu.getAfferentLoss() > 0) {
                afferentLosses.put(neu.getCdNucleus() + ":" + neu.getType(), neu.getAfferentLoss());
            }
        }
        if (!afferentLosses.isEmpty()) {
            settings.put(AFFERENT_LOSS, afferentLosses);
        }
        Map<String, Object> modulations = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                    && Double.compare(neu.getPersistentModulation(), 1.0) != 0) {
                modulations.put(neu.getCdNucleus(), neu.getPersistentModulation());
            }
        }
        if (!modulations.isEmpty()) {
            settings.put(PERSISTENT_MODULATION, modulations);
        }
        Map<String, Object> inhibitions = new LinkedHashMap<>();
        for (PresynapticInhibitionVO vo : conf.getPresynapticInhibitions()) {
            if (vo.isActive()) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("source", vo.getSource());
                values.put("gain", vo.getGain());
                values.put("latency", vo.getLatency());
                values.put("tau", vo.getTau());
                inhibitions.put(vo.settingsKey(), values);
            }
        }
        if (!inhibitions.isEmpty()) {
            settings.put(PRESYNAPTIC_INHIBITION, inhibitions);
        }
        Map<String, Object> crosstalks = new java.util.TreeMap<>();
        for (EmgCrosstalkVO vo : conf.getEmgCrosstalks()) {
            if (vo.getFraction() > 0) {
                crosstalks.put(vo.settingsKey(), vo.getFraction());
            }
        }
        if (!crosstalks.isEmpty()) {
            settings.put(EMG_CROSSTALK, crosstalks);
        }
        Map<String, Object> velocities = new LinkedHashMap<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && neu.getVelocityDistribution() != null
                    && (ReMoto.MN.equals(neu.getCategory()) || ReMoto.AF.equals(neu.getCategory()))) {
                double[] d = neu.getVelocityDistribution();
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("mean", d[0]);
                values.put("sd", d[1]);
                values.put("min", d[2]);
                values.put("max", d[3]);
                velocities.put(ReMoto.MN.equals(neu.getCategory()) ? neu.getCdNucleus()
                        : neu.getCdNucleus() + ":" + neu.getType(), values);
            }
        }
        if (!velocities.isEmpty()) {
            settings.put(AXON_VELOCITY_DISTRIBUTION, velocities);
        }
        Map<String, Object> decays = new java.util.TreeMap<>();
        if (conf.getSynapseTypes() != null) {
            for (Object o : conf.getSynapseTypes().values()) {
                if (o instanceof ConductanceVO g && g.getDistanceDecay() > 0) {
                    decays.put(g.settingsKey(), g.getDistanceDecay());
                }
            }
        }
        if (!decays.isEmpty()) {
            settings.put(SYNAPSE_DISTANCE_DECAY, decays);
        }
        Map<String, Object> nerves = new LinkedHashMap<>();
        for (Object o : nerves(conf)) {
            if (o instanceof NerveVO nerve && !nerve.hasOriginalStimulus()) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("pulseWidth", nerve.getPulseWidth());
                values.put("thresholdModel", nerve.getThresholdModel());
                values.put("tauMotor", nerve.getTauMotor());
                values.put("tauSensory", nerve.getTauSensory());
                if (nerve.getNodeTemperature() != null) {
                    values.put("temperature", nerve.getNodeTemperature());
                }
                if (!NerveStimulation.PulseSteps.ORIGINAL.code().equals(nerve.getPulseSteps())) {
                    values.put("pulseSteps", nerve.getPulseSteps());
                }
                if (nerve.getThresholdFluctuation() > 0) {
                    values.put("thresholdFluctuation", nerve.getThresholdFluctuation());
                }
                if (nerve.getSecondPulseInterval() != null) {
                    values.put("secondPulseInterval", nerve.getSecondPulseInterval());
                    if (nerve.getSecondPulsePeak() != null) {
                        values.put("secondPulsePeak", nerve.getSecondPulsePeak());
                    }
                }
                nerves.put(nerve.getCdNerve(), values);
            }
        }
        if (!nerves.isEmpty()) {
            settings.put(NERVE_STIMULUS, nerves);
        }
        for (String key : SIGNALS) {
            ModulatingSignal signal = signal(conf, key);
            if (signal != null && signal.getCdSignal() != null && !ReMoto.none.equals(signal.getCdSignal())) {
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("shape", signal.getCdSignal());
                for (String field : SIGNAL_FIELDS) {
                    values.put(field, invoke(signalDescriptor(field).getReadMethod(), signal));
                }
                if ("series".equals(signal.getCdSignal()) && signal.getSeries() != null) {
                    values.put("points", pairs(signal.getSeries()));
                }
                settings.put(key, values);
            }
        }
        return settings;
    }

    /** A list of pairs [time, value] as the flattened series (t0, v0, t1, v1...), checked. */
    private static double[] points(Object raw, String key) {
        if (!(raw instanceof List<?> points)) {
            throw new IllegalArgumentException(Texts.text("settings.points",
                    "{0}: the points are a list of pairs [time, value]", key));
        }
        double[] flat = new double[points.size() * 2];
        for (int i = 0; i < points.size(); i++) {
            if (!(points.get(i) instanceof List<?> pair) || pair.size() != 2) {
                throw new IllegalArgumentException(Texts.text("settings.point", "{0}: each point is [time, value]", key));
            }
            flat[2 * i] = ((Number) number(pair.get(0))).doubleValue();
            flat[2 * i + 1] = ((Number) number(pair.get(1))).doubleValue();
        }
        br.remoto.core.model.signal.Modulation.checkSeries(flat);
        return flat;
    }

    /** The pairs [time, order] of {@link #TRACT_ORDER_SERIES}, one or more; the NeuronVO checks them. */
    private static double[] orderPoints(Object raw) {
        if (!(raw instanceof List<?> points) || points.isEmpty()) {
            throw new IllegalArgumentException(Texts.text("settings.orderPoints",
                    "{0}: the points are a list of pairs [time, order]", TRACT_ORDER_SERIES));
        }
        double[] flat = new double[points.size() * 2];
        for (int i = 0; i < points.size(); i++) {
            if (!(points.get(i) instanceof List<?> pair) || pair.size() != 2) {
                throw new IllegalArgumentException(Texts.text("settings.orderPoint",
                        "{0}: each point is [time, order]", TRACT_ORDER_SERIES));
            }
            flat[2 * i] = ((Number) number(pair.get(0))).doubleValue();
            flat[2 * i + 1] = ((Number) number(pair.get(1))).doubleValue();
        }
        return flat;
    }

    /** The trains of {@link #TRACT_SPIKE_TRAINS}, one list of times per axon; the NeuronVO checks the times. */
    private static double[][] spikeTrains(Object raw) {
        String shape = Texts.text("settings.tractSpikeTrains.shape",
                "{0}: the trains are a list with one list of times (ms) for each axon", TRACT_SPIKE_TRAINS);
        if (!(raw instanceof List<?> trains)) {
            throw new IllegalArgumentException(shape);
        }
        double[][] given = new double[trains.size()][];
        for (int i = 0; i < trains.size(); i++) {
            if (!(trains.get(i) instanceof List<?> times)) {
                throw new IllegalArgumentException(shape);
            }
            given[i] = new double[times.size()];
            for (int k = 0; k < times.size(); k++) {
                given[i][k] = ((Number) number(times.get(k))).doubleValue();
            }
        }
        return given;
    }

    /**
     * The message for trains that do not match the axons of their tract, which the run also gives
     * when the quantity of the tract changed after the trains were read.
     */
    public static String trainCountMessage(String tract, int axons, int trains) {
        return Texts.text("settings.tractSpikeTrains.count",
                "tractSpikeTrains: the tract {0} has {1} axons and got {2} trains; give one train to each axon, "
                        + "or change the quantity of the tract",
                tract, Integer.toString(axons), Integer.toString(trains));
    }

    private static List<List<Double>> pairs(double[] flat) {
        List<List<Double>> points = new java.util.ArrayList<>();
        for (int i = 0; i < flat.length; i += 2) {
            points.add(List.of(flat[i], flat[i + 1]));
        }
        return points;
    }

    private static List<?> nerves(Configuration conf) {
        return conf.getAllNerves() == null ? List.of() : conf.getAllNerves();
    }

    /**
     * One field of {@link #POSITION_JOINT}, or null without it: not negative, and the inertia above
     * zero, since the angle is integrated as torque over inertia.
     */
    private static Double positionJoint(Map<?, ?> joint, String field, boolean positive) {
        if (joint.get(field) == null) {
            return null;
        }
        double value = ((Number) number(joint.get(field))).doubleValue();
        if (!Double.isFinite(value) || value < 0 || (positive && value == 0)) {
            throw new IllegalArgumentException(POSITION_JOINT + "." + field + " must be "
                    + (positive ? "above zero" : "zero or more") + ": " + value);
        }
        return value;
    }

    private static ModulatingSignal signal(Configuration conf, String key) {
        return switch (key) {
            case "jointAngleSignal" -> conf.getJointAngleSignal();
            case "gammaDynamicSignal" -> conf.getGammaDynamicSignal();
            case "gammaStaticSignal" -> conf.getGammaStaticSignal();
            case "jointTorqueSignal" -> conf.getJointTorqueSignal();
            default -> throw new IllegalArgumentException(key);
        };
    }

    private static PropertyDescriptor signalDescriptor(String property) {
        try {
            for (PropertyDescriptor pd : Introspector.getBeanInfo(ModulatingSignal.class).getPropertyDescriptors()) {
                if (pd.getName().equals(property) && pd.getReadMethod() != null && pd.getWriteMethod() != null) {
                    return pd;
                }
            }
        } catch (IntrospectionException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("ModulatingSignal has no property " + property);
    }

    private static Object number(Object raw) {
        return raw instanceof Number n ? n : Double.valueOf(raw.toString());
    }

    /**
     * The seed of the subject of a scenario, for the record of its run (issue #123); null without
     * one, for a scenario of another engine, and for a value the run will refuse, so that writing
     * the record never fails before the engine says what is wrong.
     */
    public static Long subjectSeedOf(br.remoto.core.scenario.Scenario scenario) {
        if (scenario == null || scenario.legacy() == null
                || !(scenario.legacy().get("settings") instanceof Map<?, ?> settings)
                || settings.get(SUBJECT_SEED) == null) {
            return null;
        }
        try {
            return subjectSeed(settings.get(SUBJECT_SEED));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The seed of the subject: a whole number, which a JSON reader may give as a double. */
    private static long subjectSeed(Object raw) {
        double value = ((Number) number(raw)).doubleValue();
        if (value != Math.rint(value) || Math.abs(value) > 1L << 53) {
            throw new IllegalArgumentException(SUBJECT_SEED + " must be a whole number up to 2^53: " + raw);
        }
        return raw instanceof Long l ? l : raw instanceof Integer i ? i : (long) value;
    }

    private static PropertyDescriptor descriptor(String property) {
        try {
            for (PropertyDescriptor pd : Introspector.getBeanInfo(Configuration.class).getPropertyDescriptors()) {
                if (pd.getName().equals(property) && pd.getReadMethod() != null && pd.getWriteMethod() != null) {
                    return pd;
                }
            }
        } catch (IntrospectionException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("Configuration has no property " + property);
    }

    private static Object invoke(java.lang.reflect.Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("failure in " + method.getName(), e);
        }
    }
}
