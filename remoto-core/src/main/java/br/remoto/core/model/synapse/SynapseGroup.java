package br.remoto.core.model.synapse;

import java.util.AbstractQueue;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;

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
 * <p>The arithmetic follows the {@code MultSynapticConductance} of the original ReMoto, operation by
 * operation, with two corrections of the engine: since {@code syn1} the decay is the closed-form
 * solution, and since {@code syn2} events of the same step add up instead of overwriting each other.
 * The result is therefore no longer the original's bit for bit; see
 * {@link br.remoto.core.engine.legacy.LegacyEngine#VERSION}.
 *
 * <p>The spikes received wait in one queue in the order they were fired, as in the original and in the
 * Fortran (projectFR), and only the first one is looked at: right while every synapse of the group has
 * the same delay. In a group with delays of different types of synapse (0.3 ms of a tract and 5 ms of a
 * group II interneuron on the same dendrite) a spike through the short delay then waits for one fired
 * before it through the long one. Two ways out:
 * <ul>
 *   <li>a group whose synapses have delays drawn one by one (those of a tract, issue #166) is told so by
 *   {@link #orderByArrival()}, and its spikes wait in a queue ordered by the instant of arrival, those of
 *   the same instant in the order they were fired;</li>
 *   <li>when the scenario asks for it (setting "synapseQueueOrder" "arrival", issue #172) every group is
 *   told so by {@link #queuePerDelay()}, and keeps one queue per delay, each in the order the spikes were
 *   fired, from which the head that arrives first starts: a spike waits only for those fired before it
 *   through the same delay. With one delay this is the queue of the original, spike for spike. A single
 *   queue by arrival would not be: interneurons fire at instants interpolated within the step and their
 *   spikes are delivered in the order of the neurons, so the order of arrival changes the order of the
 *   sums of a group even with one delay, and with it the last bits of the runs.</li>
 * </ul>
 */
public final class SynapseGroup {

    /** Tolerance for comparing the instants of events with the simulation time (ms). */
    private static final double T_TOLERANCE = 0.001;

    private final double e;
    private final double pulseDuration;
    private final double rInf;
    private final double tauOn;
    private final double tauOff;
    private final double expFinish;

    private boolean active;
    private final Map<String, Synapse> synapses = new HashMap<>();
    private final ArrayDeque<Synapse> pulsing = new ArrayDeque<>();
    private Queue<Received> received = new ArrayDeque<>();
    private long fired;
    private int spikesReceived;
    private double gMaxTot;

    private double non;
    private double sumOn;
    private double sumOff;
    private double ron;
    private double roff;
    private double t0;

    // the value at the last instant asked for, kept only when that call neither started nor ended
    // a pulse: stages k2 and k3 of the Runge-Kutta ask for the same instant twice in a row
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

    /**
     * The spikes received start in the order of their arrival and not in that of their firing, for a
     * group with delays drawn one by one (issue #166) or for every group when the scenario asks for it
     * (issue #172). Called while the synapses are built, before any spike.
     */
    public void orderByArrival() {
        if (!(received instanceof PriorityQueue)) {
            received = new PriorityQueue<>(ARRIVAL);
        }
    }

    /**
     * One queue per delay, from which the head that arrives first starts, for every group when the
     * scenario asks for it (issue #172): a spike waits only for the ones fired before it through the
     * same delay. A group already ordered by arrival ({@link #orderByArrival()}) stays so. Called while
     * the synapses are built, before any spike.
     */
    public void queuePerDelay() {
        if (received instanceof ArrayDeque) {
            received = new DelayQueues();
        }
    }

    /**
     * Whether a spike received can start before one fired earlier through another delay (see
     * {@link #orderByArrival()} and {@link #queuePerDelay()}); false in the single queue of the original.
     */
    public boolean ordersByArrival() {
        return !(received instanceof ArrayDeque);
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
        received.add(new Received(t + synapse.delay, fired++, synapse));
        cachedT = Double.NaN;
    }

    /** Synaptic current (nA) at the potential {@code v} (mV) and the instant {@code t} (ms). */
    public double current(double t, double v) {
        if (gMaxTot <= 0) {
            return 0;
        }
        return value(t) * (e - v);
    }

    /** Conductance (µS) at the instant {@code t}, after starting and ending the pulses that are due. */
    public double value(double t) {
        if (!active) {
            return 0;
        }
        if (t == cachedT) {
            return cachedValue;
        }

        boolean changed = false;

        // closed-form solution since the last event (Lytton, 1996)
        sumOn = non * rInf + (ron - non * rInf) * StrictMath.exp(-(t - t0) / tauOn);
        sumOff = roff * StrictMath.exp(-(t - t0) / tauOff);

        while (!received.isEmpty()) {
            Received spike = received.peek();
            if (t > spike.time() - T_TOLERANCE) {
                start(t, spike.synapse());
                changed = true;
                received.poll();
            } else {
                break;
            }
        }

        while (!pulsing.isEmpty()) {
            Synapse g = pulsing.peekFirst();
            if (t > g.endOfPulse - T_TOLERANCE) {
                stop(t, g);
                changed = true;
                pulsing.pollFirst();
                g.on = false;
            } else {
                break;
            }
        }

        double value = gMaxTot * (sumOn + sumOff);

        if (changed) {
            cachedT = Double.NaN;
        } else {
            cachedT = t;
            cachedValue = value;
        }
        return value;
    }

    /** The last conductance computed (µS). */
    public double lastValue() {
        if (gMaxTot <= 0) {
            return 0;
        }
        return gMaxTot * (sumOn + sumOff);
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

        // a spike during the pulse only extends the pulse
        if (!g.on) {
            // presynaptic inhibition (issue #92): the release of the whole pulse, read at its start
            if (g.presynaptic != null) {
                g.pulseFactor = g.presynaptic.factor(t);
                synContrib *= g.pulseFactor;
            }
            double ri = g.ri * StrictMath.exp(-(t - g.t - pulseDuration) / tauOff);

            g.ri = ri;
            g.t = t;
            sumOn = sumOn + ri * synContrib;
            sumOff = sumOff - ri * synContrib;
            ron = sumOn;
            roff = sumOff;
            non += synContrib;

            t0 = t;

            pulsing.addLast(g);
            g.on = true;
        }

        g.endOfPulse = t + pulseDuration;
    }

    /**
     * One queue per delay, each in the order the spikes were fired; the next spike is the head that
     * arrives first, those of the same instant in the order they were fired (issue #172). With a single
     * delay it is the one queue of the original.
     */
    private static final class DelayQueues extends AbstractQueue<Received> {

        private final List<Double> delays = new ArrayList<>();
        private final List<ArrayDeque<Received>> queues = new ArrayList<>();
        private int size;

        @Override
        public boolean offer(Received spike) {
            int i = delays.indexOf(spike.synapse().delay);
            if (i < 0) {
                delays.add(spike.synapse().delay);
                queues.add(new ArrayDeque<>());
                i = queues.size() - 1;
            }
            queues.get(i).addLast(spike);
            size++;
            return true;
        }

        /** The queue whose head arrives first, or null when all are empty. */
        private ArrayDeque<Received> first() {
            ArrayDeque<Received> first = null;
            for (ArrayDeque<Received> q : queues) {
                if (!q.isEmpty() && (first == null || ARRIVAL.compare(q.peekFirst(), first.peekFirst()) < 0)) {
                    first = q;
                }
            }
            return first;
        }

        @Override
        public Received peek() {
            ArrayDeque<Received> q = first();
            return q == null ? null : q.peekFirst();
        }

        @Override
        public Received poll() {
            ArrayDeque<Received> q = first();
            if (q == null) {
                return null;
            }
            size--;
            return q.pollFirst();
        }

        @Override
        public int size() {
            return size;
        }

        @Override
        public void clear() {
            for (ArrayDeque<Received> q : queues) {
                q.clear();
            }
            size = 0;
        }

        @Override
        public Iterator<Received> iterator() {
            List<Received> all = new ArrayList<>(size);
            for (ArrayDeque<Received> q : queues) {
                all.addAll(q);
            }
            return all.iterator();
        }
    }

    /** Ends the pulse of a synapse: its fraction moves from Ron to Roff. */
    private void stop(double t, Synapse g) {
        double synContrib;

        if (g.dynamics.kind() == SynapticDynamics.Kind.NONE) {
            synContrib = g.gmax / gMaxTot;
        } else {
            double gMax = g.gmax;
            if (g.lastSpike > 0) {
                gMax = g.lastGmax;
            }
            synContrib = gMax / gMaxTot;
            // the fast component of the last start (issue #163), so the pulse takes out what it put in
            if (g.dynamics.fast()) {
                synContrib *= g.lastFast;
            }
        }

        if (g.presynaptic != null) {
            synContrib *= g.pulseFactor;
        }

        double ri = rInf + (g.ri - rInf) * expFinish;

        g.ri = ri;

        t0 = t;
        sumOn = sumOn - ri * synContrib;
        sumOff = sumOff + ri * synContrib;
        ron = sumOn;
        roff = sumOff;
        non -= synContrib;
    }
}
