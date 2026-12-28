package br.remoto.core.model.synapse;

import br.remoto.core.model.Exponential;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * The synapses of one kind (excitatory or inhibitory) on one compartment of a neuron, summed by the
 * aggregation of Lytton (1996) over the kinetics of Destexhe et al. (1994).
 *
 * <p>Each presynaptic spike arrives after the synaptic delay and releases transmitter for a pulse of
 * fixed duration. During the pulse the bound fraction rises towards r∞ with the time constant τon;
 * afterwards it falls with τoff. Instead of integrating one equation per synapse, the group keeps two
 * sums, that of the synapses in a pulse (Ron) and that of the others (Roff), each with a closed-form
 * solution since the last event.
 *
 * <p>The arithmetic is that of the {@code MultSynapticConductance} of the original ReMoto, with corrections of
 * the engine: since {@code syn1} the decay is the closed-form solution, since {@code syn2} events of the same
 * step add up instead of overwriting each other, and since {@code evt1} (issue #219) each pulse starts and ends
 * at its own instant. In the original it did so at the first evaluation that found it due, up to half a step
 * later. The result is therefore no longer the original's bit for bit; see
 * {@link br.remoto.core.engine.legacy.LegacyEngine#VERSION}.
 *
 * <p>The spikes received wait in the order of their arrival, those of the same instant in the order they were
 * fired. In the original they waited in the order of the firing and only the first one was looked at, so that one
 * through a short delay could wait for another fired before it through a long one (issue #172).
 */
public final class SynapseGroup {

    /**
     * How many numbers the state of a group takes. They are in an array, and not in fields, so that the groups of the
     * motoneurons of a nucleus can stand one after the other in the same one, in the order they are updated: most of the
     * time of a large pool went into waiting for the memory of the next group (issue #254). A group alone has an array
     * of its own; {@link #moveTo} takes it to another.
     */
    public static final int STATE = 16;

    // where each number is in the state
    private static final int ACTIVE = 0;            // 1 from the first spike on, or from the start
    /**
     * When the first of the two queues has something to do, an arrival or the end of a pulse, or an instant before it:
     * the queues are looked at only when something may be due (issue #252).
     */
    private static final int NEXT_EVENT = 1;
    private static final int GMAX_TOT = 2;
    private static final int REVERSAL = 3;
    // the value at the last instant asked for: the end of a step is the start of the next one
    private static final int CACHED_T = 4;
    private static final int CACHED_VALUE = 5;
    private static final int NON = 6;
    private static final int RON = 7;
    private static final int ROFF = 8;
    private static final int T0 = 9;
    private static final int SUM_ON = 10;
    private static final int SUM_OFF = 11;
    private static final int R_INF = 12;
    private static final int TAU_ON = 13;
    private static final int TAU_OFF = 14;

    private double[] s = new double[STATE];
    private int at;

    private final double pulseDuration;
    private final double expFinish;

    private boolean complete;
    private final Map<String, Synapse> synapses = new HashMap<>();
    private final ArrayDeque<Synapse> pulsing = new ArrayDeque<>();
    private final Arrivals received = new Arrivals();
    private int spikesReceived;

    /**
     * @param e             reversal potential (mV)
     * @param pulseDuration duration of the transmitter pulse (ms)
     * @param tmax          transmitter concentration during the pulse (mM)
     * @param alpha         binding rate (1/(mM·ms))
     * @param beta          unbinding rate (1/ms)
     * @param active        whether the group starts active; otherwise it becomes active at the first
     *                      spike it receives
     */
    public SynapseGroup(double e, double pulseDuration, double tmax, double alpha, double beta, boolean active) {
        this.pulseDuration = pulseDuration;
        s[REVERSAL] = e;
        s[R_INF] = (alpha * tmax) / (alpha * tmax + beta);
        s[TAU_ON] = 1.0 / (alpha * tmax + beta);
        s[TAU_OFF] = 1.0 / beta;
        s[ACTIVE] = active ? 1 : 0;
        this.expFinish = Exponential.exp(-pulseDuration / s[TAU_ON]);
        reset();
    }

    /**
     * A synapse from the presynaptic neuron identified by {@code key}. If the key already exists, the
     * new synapse replaces the old one, but the conductance of both stays in the total, as in the
     * original.
     *
     * @param gmax maximal conductance (µS)
     */
    public Synapse add(String key, double gmax, double delay, SynapticDynamics dynamics) {
        if (complete) {
            throw new IllegalStateException("a synapse added to a group during the run: " + key);
        }
        s[at + GMAX_TOT] += gmax;
        Synapse s = new Synapse(gmax, delay, dynamics);
        synapses.put(key, s);
        return s;
    }

    /** The synapses of the group, one per presynaptic neuron. */
    public java.util.Collection<Synapse> synapses() {
        return java.util.Collections.unmodifiableCollection(synapses.values());
    }

    /** The synapse that the spikes of the presynaptic neuron {@code key} drive, or null. */
    public Synapse synapse(String key) {
        return synapses.get(key);
    }

    /** A presynaptic spike at the instant {@code t}; it arrives after the synaptic delay. */
    public void receiveSpike(double t, Synapse synapse) {
        s[at + ACTIVE] = 1;
        spikesReceived++;
        double arrival = t + synapse.delay;
        received.add(arrival, synapse);
        s[at + NEXT_EVENT] = StrictMath.min(s[at + NEXT_EVENT], arrival);
        if (!(arrival > s[at + CACHED_T])) {
            s[at + CACHED_T] = Double.NaN;      // only one that arrives until then changes the value already computed
        }
    }

    /** Synaptic current (nA) at the potential {@code v} (mV) and the instant {@code t} (ms). */
    public double current(double t, double v) {
        if (s[at + GMAX_TOT] <= 0) {
            return 0;
        }
        return value(t) * (s[at + REVERSAL] - v);
    }

    /**
     * Conductance (µS) at the instant {@code t}, after starting and ending the pulses due until then, each at its
     * own instant and in the order of the instants.
     */
    public double value(double t) {
        if (eventDue(s, at, t)) {
            runEvents(t);
        }
        return valueWithoutEvents(s, at, t);
    }

    /**
     * Whether the group with the state in {@code s}, from {@code at} on, has a spike to start or a pulse to end until
     * {@code t}. If it has, {@link #runEvents} comes before {@link #valueWithoutEvents}; with the two, whoever goes
     * through many groups touches the object of the group only when there is an event.
     */
    public static boolean eventDue(double[] s, int at, double t) {
        return !(s[at + NEXT_EVENT] > t);
    }

    /** Starts and ends the pulses due until {@code t}, each at its own instant and in the order of the instants. */
    public void runEvents(double t) {
        while (true) {
            Synapse ending = pulsing.peekFirst();
            double arrival = received.next();
            double finish = ending == null ? Double.POSITIVE_INFINITY : ending.endOfPulse;
            s[at + NEXT_EVENT] = StrictMath.min(arrival, finish);
            if (s[at + NEXT_EVENT] > t) {
                return;
            }
            if (arrival <= finish) {
                // one that arrives before an event already dealt with, through a delay shorter than the step
                start(StrictMath.max(arrival, s[at + T0]), received.poll());
            } else {
                pulsing.pollFirst();
                stop(finish, ending);
            }
        }
    }

    /** The conductance (µS) at {@code t} of the group with the state in {@code s}, from {@code at} on, with no event due. */
    public static double valueWithoutEvents(double[] s, int at, double t) {
        if (s[at + ACTIVE] == 0) {
            return 0;
        }
        if (t == s[at + CACHED_T]) {
            return s[at + CACHED_VALUE];
        }
        sumsAt(s, at, t);
        double value = s[at + GMAX_TOT] * (s[at + SUM_ON] + s[at + SUM_OFF]);
        s[at + CACHED_T] = t;
        s[at + CACHED_VALUE] = value;
        return value;
    }

    /** The sum of the maximal conductances (µS) of the group with the state in {@code s}, from {@code at} on. */
    public static double gMaxTotal(double[] s, int at) {
        return s[at + GMAX_TOT];
    }

    /** The reversal potential (mV) of the group with the state in {@code s}, from {@code at} on. */
    public static double reversal(double[] s, int at) {
        return s[at + REVERSAL];
    }

    /** Takes the state of this group to {@code to}, from {@code place} on, where it stays from now on. */
    public void moveTo(double[] to, int place) {
        System.arraycopy(s, at, to, place, STATE);
        s = to;
        at = place;
    }

    /** From now on no synapse can be added: whoever left the group out for having none does not look at it again. */
    public void complete() {
        complete = true;
    }

    /** The two sums at {@code t}, by the closed-form solution since the last event (Lytton, 1996). */
    private static void sumsAt(double[] s, int at, double t) {
        double nonRInf = s[at + NON] * s[at + R_INF];
        double t0 = s[at + T0];
        if (t == t0) {
            // both exponentials are 1: the same bits, without computing them for each spike of a fast command,
            // where many arrive at the same instant
            s[at + SUM_ON] = nonRInf + (s[at + RON] - nonRInf);
            s[at + SUM_OFF] = s[at + ROFF];
            return;
        }
        s[at + SUM_ON] = nonRInf + (s[at + RON] - nonRInf) * Exponential.exp(-(t - t0) / s[at + TAU_ON]);
        s[at + SUM_OFF] = s[at + ROFF] * Exponential.exp(-(t - t0) / s[at + TAU_OFF]);
    }

    /** The sums as they are now are the start of the solution from {@code t} on. */
    private void restart(double t) {
        s[at + RON] = s[at + SUM_ON];
        s[at + ROFF] = s[at + SUM_OFF];
        s[at + T0] = t;
    }

    /** The last conductance computed (µS). */
    public double lastValue() {
        if (s[at + GMAX_TOT] <= 0) {
            return 0;
        }
        return s[at + GMAX_TOT] * (s[at + SUM_ON] + s[at + SUM_OFF]);
    }

    /** The reversal potential (mV). */
    public double reversal() {
        return s[at + REVERSAL];
    }

    /** The sum of the maximal conductances of the synapses of the group (µS). */
    public double gMaxTotal() {
        return s[at + GMAX_TOT];
    }

    public int spikesReceived() {
        return spikesReceived;
    }

    /**
     * Drops the spikes received that have not started yet. A neuron that is not updated (a lost
     * motoneuron, issue #80) never asks for its conductance, which is what consumes them, so without
     * this they would pile up for the whole run.
     */
    public void discardReceived() {
        received.clear();
    }

    public void reset() {
        s[at + NON] = 0;
        s[at + SUM_ON] = 0;
        s[at + SUM_OFF] = 0;
        s[at + RON] = 0;
        s[at + ROFF] = 0;
        s[at + T0] = 0;
        s[at + CACHED_T] = Double.NaN;
        pulsing.clear();
        received.clear();
        s[at + NEXT_EVENT] = Double.POSITIVE_INFINITY;
        spikesReceived = 0;
        for (Synapse s : synapses.values()) {
            s.reset();
        }
    }

    /** Starts the pulse of a synapse; with dynamics, its maximal conductance depends on the last spike. */
    private void start(double t, Synapse g) {
        double synContrib;

        if (g.dynamics.kind() == SynapticDynamics.Kind.NONE) {
            synContrib = g.gmax / s[at + GMAX_TOT];
        } else {
            double lastSpike = g.lastSpike;
            double gMax = g.gmax;

            if (lastSpike > 0) {
                double tauDynamics = g.dynamics.tau();
                double variation = g.dynamics.variation();
                double lastGmax = g.lastGmax;

                if (g.dynamics.kind() == SynapticDynamics.Kind.DEPRESSING) {
                    // variation/100 = 1 - p in Capek and Esplin (1977) and Kohn et al. (1995)
                    lastGmax = lastGmax * (1 - variation / 100);
                    gMax = lastGmax + (gMax - lastGmax) * (1 - Exponential.exp(-(t - lastSpike) / tauDynamics));
                } else {
                    lastGmax = lastGmax * (1 + variation / 100);
                    gMax = lastGmax + (gMax - lastGmax) * (1 - Exponential.exp(-(t - lastSpike) / tauDynamics));
                }
            }
            synContrib = gMax / s[at + GMAX_TOT];

            // the second, fast component (issue #163): a factor of its own, lowered at each spike
            // and recovering towards 1, multiplied with the first
            if (g.dynamics.fast()) {
                double fast = 1;
                if (lastSpike > 0) {
                    double lastFast = g.lastFast * (1 - g.dynamics.fastVariation() / 100);
                    fast = lastFast + (1 - lastFast) * (1 - Exponential.exp(-(t - lastSpike) / g.dynamics.fastTau()));
                }
                g.lastFast = fast;
                synContrib *= fast;
            }

            g.lastSpike = t;
            g.lastGmax = gMax;
        }

        if (g.on) {
            // a spike during the pulse only makes it last longer: a whole duration from here
            pulsing.remove(g);
            g.ri = s[at + R_INF] + (g.ri - s[at + R_INF]) * Exponential.exp(-(t - g.t) / s[at + TAU_ON]);
        } else {
            // presynaptic inhibition (issue #92): the release of the whole pulse, read at its start
            if (g.presynaptic != null) {
                synContrib *= g.presynaptic.factor(t);
            }
            g.ri = g.ri * Exponential.exp(-(t - g.t - pulseDuration) / s[at + TAU_OFF]);
            g.contribution = synContrib;

            sumsAt(s, at, t);
            s[at + SUM_ON] += g.ri * synContrib;
            s[at + SUM_OFF] -= g.ri * synContrib;
            restart(t);
            s[at + NON] += synContrib;
            g.on = true;
        }
        g.t = t;
        g.endOfPulse = t + pulseDuration;
        pulsing.addLast(g);
    }

    /** Ends the pulse of a synapse: what its start put in Ron, with the fraction it has now, moves to Roff. */
    private void stop(double t, Synapse g) {
        g.ri = s[at + R_INF] + (g.ri - s[at + R_INF]) * expFinish;
        g.on = false;

        sumsAt(s, at, t);
        s[at + SUM_ON] -= g.ri * g.contribution;
        s[at + SUM_OFF] += g.ri * g.contribution;
        restart(t);
        s[at + NON] -= g.contribution;
    }
}
