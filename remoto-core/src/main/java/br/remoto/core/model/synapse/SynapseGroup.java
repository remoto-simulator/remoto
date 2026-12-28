package br.remoto.core.model.synapse;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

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

    private final double e;
    private final double pulseDuration;
    private final double rInf;
    private final double tauOn;
    private final double tauOff;
    private final double expFinish;

    private boolean active;
    private final Map<String, Synapse> synapses = new HashMap<>();
    private final ArrayDeque<Synapse> pulsing = new ArrayDeque<>();
    private final PriorityQueue<Received> received = new PriorityQueue<>(ARRIVAL);
    /**
     * When the first of the two queues has something to do, an arrival or the end of a pulse, or an instant before it:
     * {@link #value} looks at the queues only when something may be due (issue #252).
     */
    private double nextEvent = Double.POSITIVE_INFINITY;
    private long fired;
    private int spikesReceived;
    private double gMaxTot;

    private double non;
    private double sumOn;
    private double sumOff;
    private double ron;
    private double roff;
    private double t0;

    // the value at the last instant asked for: the end of a step is the start of the next one
    private double cachedT = Double.NaN;
    private double cachedValue;

    private record Received(double time, long order, Synapse synapse) {
    }

    private static final Comparator<Received> ARRIVAL =
            Comparator.comparingDouble(Received::time).thenComparingLong(Received::order);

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
        this.e = e;
        this.pulseDuration = pulseDuration;
        this.rInf = (alpha * tmax) / (alpha * tmax + beta);
        this.tauOn = 1.0 / (alpha * tmax + beta);
        this.tauOff = 1.0 / beta;
        this.expFinish = StrictMath.exp(-pulseDuration / tauOn);
        this.active = active;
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
        gMaxTot += gmax;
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
        active = true;
        spikesReceived++;
        double arrival = t + synapse.delay;
        received.add(new Received(arrival, fired++, synapse));
        nextEvent = StrictMath.min(nextEvent, arrival);
        cachedT = Double.NaN;
    }

    /** Synaptic current (nA) at the potential {@code v} (mV) and the instant {@code t} (ms). */
    public double current(double t, double v) {
        if (gMaxTot <= 0) {
            return 0;
        }
        return value(t) * (e - v);
    }

    /**
     * Conductance (µS) at the instant {@code t}, after starting and ending the pulses due until then, each at its
     * own instant and in the order of the instants.
     */
    public double value(double t) {
        if (!active) {
            return 0;
        }
        if (t == cachedT) {
            return cachedValue;
        }

        while (!(nextEvent > t)) {
            Received spike = received.peek();
            Synapse ending = pulsing.peekFirst();
            double arrival = spike == null ? Double.POSITIVE_INFINITY : spike.time();
            double finish = ending == null ? Double.POSITIVE_INFINITY : ending.endOfPulse;
            nextEvent = StrictMath.min(arrival, finish);
            if (nextEvent > t) {
                break;
            }
            if (arrival <= finish) {
                received.poll();
                // one that arrives before an event already dealt with, through a delay shorter than the step
                start(StrictMath.max(arrival, t0), spike.synapse());
            } else {
                pulsing.pollFirst();
                stop(finish, ending);
            }
        }
        sumsAt(t);

        cachedT = t;
        cachedValue = gMaxTot * (sumOn + sumOff);
        return cachedValue;
    }

    /** The two sums at {@code t}, by the closed-form solution since the last event (Lytton, 1996). */
    private void sumsAt(double t) {
        if (t == t0) {
            // both exponentials are 1: the same bits, without computing them for each spike of a fast command,
            // where many arrive at the same instant
            sumOn = non * rInf + (ron - non * rInf);
            sumOff = roff;
            return;
        }
        sumOn = non * rInf + (ron - non * rInf) * StrictMath.exp(-(t - t0) / tauOn);
        sumOff = roff * StrictMath.exp(-(t - t0) / tauOff);
    }

    /** The sums as they are now are the start of the solution from {@code t} on. */
    private void restart(double t) {
        ron = sumOn;
        roff = sumOff;
        t0 = t;
    }

    /** The last conductance computed (µS). */
    public double lastValue() {
        if (gMaxTot <= 0) {
            return 0;
        }
        return gMaxTot * (sumOn + sumOff);
    }

    /** The reversal potential (mV). */
    public double reversal() {
        return e;
    }

    /** The sum of the maximal conductances of the synapses of the group (µS). */
    public double gMaxTotal() {
        return gMaxTot;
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
        non = 0;
        sumOn = 0.0;
        sumOff = 0.0;
        ron = 0.0;
        roff = 0.0;
        t0 = 0.0;
        cachedT = Double.NaN;
        pulsing.clear();
        received.clear();
        nextEvent = Double.POSITIVE_INFINITY;
        spikesReceived = 0;
        for (Synapse s : synapses.values()) {
            s.reset();
        }
    }

    /** Starts the pulse of a synapse; with dynamics, its maximal conductance depends on the last spike. */
    private void start(double t, Synapse g) {
        double synContrib;

        if (g.dynamics.kind() == SynapticDynamics.Kind.NONE) {
            synContrib = g.gmax / gMaxTot;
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
                    gMax = lastGmax + (gMax - lastGmax) * (1 - StrictMath.exp(-(t - lastSpike) / tauDynamics));
                } else {
                    lastGmax = lastGmax * (1 + variation / 100);
                    gMax = lastGmax + (gMax - lastGmax) * (1 - StrictMath.exp(-(t - lastSpike) / tauDynamics));
                }
            }
            synContrib = gMax / gMaxTot;

            // the second, fast component (issue #163): a factor of its own, lowered at each spike
            // and recovering towards 1, multiplied with the first
            if (g.dynamics.fast()) {
                double fast = 1;
                if (lastSpike > 0) {
                    double lastFast = g.lastFast * (1 - g.dynamics.fastVariation() / 100);
                    fast = lastFast + (1 - lastFast) * (1 - StrictMath.exp(-(t - lastSpike) / g.dynamics.fastTau()));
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
            g.ri = rInf + (g.ri - rInf) * StrictMath.exp(-(t - g.t) / tauOn);
        } else {
            // presynaptic inhibition (issue #92): the release of the whole pulse, read at its start
            if (g.presynaptic != null) {
                synContrib *= g.presynaptic.factor(t);
            }
            g.ri = g.ri * StrictMath.exp(-(t - g.t - pulseDuration) / tauOff);
            g.contribution = synContrib;

            sumsAt(t);
            sumOn += g.ri * synContrib;
            sumOff -= g.ri * synContrib;
            restart(t);
            non += synContrib;
            g.on = true;
        }
        g.t = t;
        g.endOfPulse = t + pulseDuration;
        pulsing.addLast(g);
    }

    /** Ends the pulse of a synapse: what its start put in Ron, with the fraction it has now, moves to Roff. */
    private void stop(double t, Synapse g) {
        g.ri = rInf + (g.ri - rInf) * expFinish;
        g.on = false;

        sumsAt(t);
        sumOn -= g.ri * g.contribution;
        sumOff += g.ri * g.contribution;
        restart(t);
        non -= g.contribution;
    }
}
