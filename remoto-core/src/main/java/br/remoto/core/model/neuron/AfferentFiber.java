package br.remoto.core.model.neuron;

import br.remoto.core.model.random.Draws;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.function.DoubleSupplier;

/**
 * Afferent fibre (Ia and II of the spindle, Ib of the Golgi tendon organ): the axon fires when the
 * stimulus of the nerve passes the threshold or when the rate of the receptor, above the recruitment
 * threshold, integrated in a gamma process of whole order, reaches the threshold drawn (algorithm of
 * Gabbiani and Cox, 2010). Each spike reaches the spinal cord after the conduction latency.
 *
 * <p>The fibre has two points where a spike can start, the receptor and the point of the stimulus, and a
 * latency between them (issue #220):
 * <ul>
 *   <li>a spike of the receptor passes the point of the stimulus after the latency. The refractory period
 *   of the receptor counts from its own spike, so its rate does not depend on where the electrode is;</li>
 *   <li>a spike of the stimulus goes to the spinal cord and also back to the receptor. If it meets a spike
 *   of the receptor on the way, the two annihilate, as in the motor axon. If not, it reaches the receptor
 *   after the latency and leaves it refractory; the integral of the rate stays as it was.</li>
 * </ul>
 * The original kept one instant for the two points, the passage at the electrode. So the receptor also
 * waited for its spike to reach the electrode, and a stimulus given in the meantime was ignored.
 *
 * <p>Faithful to the original ReMoto:
 * <ul>
 *   <li>each reset draws the thresholds of the three types (orders 25, 30 and 400), although the
 *   fibre uses only its own; the integral of the rate does not go back to zero at the reset;</li>
 *   <li>the rate gets, at each step, a Gaussian noise of mean 5 Hz and deviation 0.5 Hz;</li>
 *   <li>after the first spike, the fibre II draws its threshold with the order of the Ia (25), not
 *   with its own (400).</li>
 * </ul>
 *
 * <p>With the node of Ranvier at the point of the stimulus ({@link #useAxonNode()}), it is the model
 * of the node that decides when the stimulus makes the axon fire, with its own refractoriness.
 *
 * <p>With a chosen order (as in the ReMoto in Fortran, by type and muscle), the fibre uses that order
 * in its threshold, at the reset and after each spike; the other two draws of the reset are still
 * those of the original. A larger order makes the firing more regular: the coefficient of variation
 * of the intervals, at a constant rate, is {@code 1/sqrt(order)}.
 */
public final class AfferentFiber {

    /** O T_MAX do original (ms). */
    private static final double T_MAX = 1000000;

    private static final double GAMMA_ORDER_IA = 25;
    private static final double GAMMA_ORDER_IB = 30;
    private static final double GAMMA_ORDER_II = 400;

    /** Minimal rate (Hz) added, with noise, to the rate of the receptor. */
    private static final double MINIMAL_FIRING = 5;

    /** The types of fibre, by the codes of the configuration. */
    public enum Kind {
        IA("Ia"),
        IB("Ib"),
        II("II"),
        /** A type without a receptor: only the nerve makes it fire. */
        OTHER(null);

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }

        /** The type of a code of the configuration; an unknown code has no receptor. */
        public static Kind of(String code) {
            for (Kind kind : values()) {
                if (kind.code != null && kind.code.equals(code)) {
                    return kind;
                }
            }
            return OTHER;
        }
    }

    /** Where the spikes that reach the spinal cord go. */
    public interface Output {

        /** A spike reached the spinal cord at {@code t}: it goes on to the synapses and to the outputs. */
        void deliver(double t);
    }

    private final Kind kind;
    private final AfferentSettings settings;
    private final Output output;
    /** The order chosen for this fibre; 0 = those of the original. */
    private final int gammaOrder;

    private DoubleSupplier firingRate;
    private double axonThreshold;
    private double recruitmentThreshold;
    private double latencyStimulusSpinal;
    private double latencyStimulusEndPlate;

    /** The last spike at the point of the stimulus: started there by the stimulus, or passing from the receptor. */
    private double tAxonSpike;
    /** The last spike at the receptor: its own, or one of the stimulus that came back to it. */
    private double tReceptorSpike;
    /** Spikes of the receptor on the way to the point of the stimulus: when each one gets there. */
    private final ArrayDeque<Double> toStimulus = new ArrayDeque<>();
    /** Spikes of the stimulus on the way to the receptor: when each one gets there. */
    private final ArrayDeque<Double> toReceptor = new ArrayDeque<>();

    private double nextSpike;
    private int indexSpike;
    private double[] axonSpikes = new double[16];
    private int axonSpikeCount;

    private double thres;
    private double yInt = 0;

    /** The node of Ranvier at the point of the stimulus; null = current (or charge) threshold of the nerve. */
    private AxonNode axonNode;

    public AfferentFiber(Kind kind, AfferentSettings settings, Output output) {
        this(kind, settings, output, 0);
    }

    /**
     * @param gammaOrder the order of the gamma process of the firing by the receptor, a whole number; 0
     *     for those of the original
     */
    public AfferentFiber(Kind kind, AfferentSettings settings, Output output, int gammaOrder) {
        if (kind == null || settings == null || output == null) {
            throw new IllegalArgumentException("the kind, the parameters and the output are required");
        }
        if (gammaOrder < 0) {
            throw new IllegalArgumentException("the gamma order has to be 0 (as in the original) or positive: " + gammaOrder);
        }
        this.kind = kind;
        this.settings = settings;
        this.output = output;
        this.gammaOrder = gammaOrder;
    }

    /** Goes back to the start of the simulation: draws the thresholds and empties the axon. */
    public void reset() {
        double thresIa = Draws.gamma(1 / order(Kind.IA, GAMMA_ORDER_IA), order(Kind.IA, GAMMA_ORDER_IA));
        double thresIb = Draws.gamma(1 / order(Kind.IB, GAMMA_ORDER_IB), order(Kind.IB, GAMMA_ORDER_IB));
        double thresII = Draws.gamma(1 / order(Kind.II, GAMMA_ORDER_II), order(Kind.II, GAMMA_ORDER_II));

        thres = switch (kind) {
            case IA -> thresIa;
            case IB -> thresIb;
            case II -> thresII;
            case OTHER -> 0;
        };

        axonSpikeCount = 0;

        tAxonSpike = -T_MAX;
        tReceptorSpike = -T_MAX;
        toStimulus.clear();
        toReceptor.clear();

        nextSpike = -T_MAX;
        indexSpike = 0;
    }

    /** The spikes at the point of the stimulus of the axon (ms), in the order in which they happened. */
    public double[] axonSpikeTimes() {
        return Arrays.copyOf(axonSpikes, axonSpikeCount);
    }

    /** Reserves room for {@code size} spikes on the axon. */
    public void ensureCapacity(int size) {
        if (axonSpikes.length < size) {
            axonSpikes = Arrays.copyOf(axonSpikes, size);
        }
    }

    /** Gives the spinal cord the next spike of the axon, if its conduction ended by {@code t}. */
    public void deliver(double t) {
        if (indexSpike < axonSpikeCount) {
            nextSpike = axonSpikes[indexSpike] + latencyStimulusSpinal;

            if (t > nextSpike) {
                output.deliver(t);
                indexSpike++;
            }
        }
    }

    /**
     * Makes the spikes of the axon at {@code t}: by the stimulus of the nerve and, outside the refractory
     * period of the receptor, by its rate.
     *
     * @param stimulus the intensity of the electrical stimulus of the nerve at this step
     */
    public void generate(double t, double stimulus) {
        double refractory = settings.afferentAxonRefractoryPeriod();

        boolean stimulated = axonNode != null
                ? axonNode.step(stimulus)
                : stimulus > axonThreshold && t - tAxonSpike > refractory;
        if (stimulated) {
            addAxonSpike(t);
            if (kind != Kind.OTHER) {
                launch(toReceptor, toStimulus, t);
            }
        }

        while (arrived(toReceptor, t)) {
            tReceptorSpike = toReceptor.removeFirst();
        }

        if (kind != Kind.OTHER && t - tReceptorSpike > refractory) {
            double rate = firingRate.getAsDouble();

            if (rate > recruitmentThreshold) {
                double lambda = (rate - recruitmentThreshold) + Draws.gaussian(MINIMAL_FIRING, 0.1 * MINIMAL_FIRING);

                yInt = yInt + (lambda * (settings.step() / 1000));

                if (yInt >= thres) {
                    tReceptorSpike = t;
                    yInt = 0;
                    if (gammaOrder > 0) {
                        thres = Draws.gamma(1.0 / gammaOrder, gammaOrder);
                    } else {
                        thres = switch (kind) {
                            case IA, II -> Draws.gamma(1 / GAMMA_ORDER_IA, GAMMA_ORDER_IA);
                            default -> Draws.gamma(1 / GAMMA_ORDER_IB, GAMMA_ORDER_IB);
                        };
                    }
                    launch(toStimulus, toReceptor, t);
                }
            }
        }

        while (arrived(toStimulus, t)) {
            addAxonSpike(toStimulus.removeFirst());
        }
    }

    /**
     * A spike leaves one of the two points at {@code t} for the other one. If there is a spike coming the
     * other way, they meet between the two points and neither goes on: of those on the way, it is the
     * oldest, the first that this one finds.
     */
    private void launch(ArrayDeque<Double> way, ArrayDeque<Double> opposite, double t) {
        if (opposite.isEmpty()) {
            way.addLast(t + latencyStimulusEndPlate);
        } else {
            opposite.removeFirst();
        }
    }

    /** Whether the first spike of {@code way} has arrived by {@code t}, with half a step for the rounding. */
    private boolean arrived(ArrayDeque<Double> way, double t) {
        return !way.isEmpty() && way.peekFirst() < t + settings.step() / 2;
    }

    /** A ordem do sorteio de {@code type} no reset: a escolhida, se for o tipo desta fibra. */
    private double order(Kind type, double original) {
        return gammaOrder > 0 && type == kind ? gammaOrder : original;
    }

    /** The order chosen for this fibre; 0 = those of the original. */
    public int gammaOrder() {
        return gammaOrder;
    }

    /** A spike at the point of the stimulus at {@code t}, on its way to the spinal cord. */
    private void addAxonSpike(double t) {
        tAxonSpike = t;
        if (axonSpikeCount == axonSpikes.length) {
            axonSpikes = Arrays.copyOf(axonSpikes, axonSpikeCount * 2);
        }
        axonSpikes[axonSpikeCount++] = t;
    }

    /**
     * Conduction latencies, rounded to the step: from the point of the stimulus to the spinal cord and to
     * the end plate.
     *
     * @param axonVelocity conduction velocity (m/s); below 0.01, 0.01
     * @param stimulusSpinalDistance distance from the stimulus to the entry of the spinal cord (m)
     * @param stimulusEndPlateDistance distance from the stimulus to the end plate (m)
     */
    public void setLatency(double axonVelocity, double stimulusSpinalDistance, double stimulusEndPlateDistance) {
        if (axonVelocity < 0.01) {
            axonVelocity = 0.01;
        }

        latencyStimulusSpinal = (stimulusSpinalDistance / axonVelocity) * 1000.0;
        latencyStimulusEndPlate = (stimulusEndPlateDistance / axonVelocity) * 1000.0;

        latencyStimulusSpinal = Math.round(latencyStimulusSpinal / settings.step()) * settings.step();
        latencyStimulusEndPlate = Math.round(latencyStimulusEndPlate / settings.step()) * settings.step();
    }

    /**
     * Starts to use a node of Ranvier (of a sensory axon) at the point of the stimulus: it is the node,
     * and not the current threshold, that decides when the stimulus makes the axon fire. The threshold of
     * the axon is still the intensity of a pulse of 1 ms.
     */
    public void useAxonNode() {
        useAxonNode(Temperature.REFERENCE_NODE);
    }

    /** The node of Ranvier at {@code celsius} °C (issue #124; see {@link Temperature}). */
    public void useAxonNode(double celsius) {
        axonNode = new AxonNode(AxonNode.Kind.SENSORY, settings.step(), Math.max(axonThreshold, 1e-9), celsius);
    }

    /** The node of Ranvier at the point of the stimulus, or null. */
    public AxonNode axonNode() {
        return axonNode;
    }

    /** The firing rate (Hz) of the receptor of this fibre; null = no receptor connected. */
    public void setFiringRate(DoubleSupplier firingRate) {
        this.firingRate = firingRate;
    }

    public void setAxonThreshold(double axonThreshold) {
        this.axonThreshold = axonThreshold;
    }

    public double recruitmentThreshold() {
        return recruitmentThreshold;
    }

    public void setRecruitmentThreshold(double recruitmentThreshold) {
        this.recruitmentThreshold = recruitmentThreshold;
    }

    public double latencyStimulusSpinal() {
        return latencyStimulusSpinal;
    }

    public double latencyStimulusEndPlate() {
        return latencyStimulusEndPlate;
    }

    public Kind kind() {
        return kind;
    }

    /** Spikes written on the axon since the last reset (ms). */
    public double[] axonSpikes() {
        return Arrays.copyOf(axonSpikes, axonSpikeCount);
    }
}
