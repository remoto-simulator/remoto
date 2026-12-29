package br.remoto.core.model.synapse;

import br.remoto.core.model.Exponential;
import java.util.Arrays;

/**
 * Presynaptic inhibition of the terminals of a group of afferents (scenario settings
 * "presynapticInhibition", issue #92): the spikes of a source group of neurons scale down the
 * release of those terminals.
 *
 * <p>Each spike of a source neuron arrives after the latency and adds {@code gain / n}, n being
 * the number of neurons of the source, to an inhibition that decays with the time constant. The
 * release of a terminal at the instant {@code t} is multiplied by {@code max(0, 1 − inhibition(t))}:
 * one spike of every neuron of the source, at the same instant, removes the fraction {@code gain}
 * of the release at its arrival. The factor is read when a pulse of transmitter starts and
 * multiplies the conductance the pulse adds, so it changes neither the synaptic dynamics
 * (depression or facilitation) nor the timing.
 *
 * <p>The spikes are received in the order they are fired, on the simulation thread, and the factor
 * is read by the motoneurons, possibly on several threads at once: reading changes nothing. The
 * inhibition at each arrival is kept, so the factor at {@code t} comes from the last arrival not
 * after {@code t}, whatever the moment the arrivals came in. With a gain of 0 the factor is exactly
 * 1, and the conductances are those without the inhibition, bit for bit.
 */
public final class PresynapticInhibition {

    /** How long (ms) before the last spike received the arrivals are kept: far more than a step. */
    private static final double KEEP_MS = 50;

    private final double increment;
    private final double latency;
    private final double tau;

    // the arrivals (ms) and the inhibition just after each one, from index first to count - 1
    private double[] arrival = new double[16];
    private double[] level = new double[16];
    private int first;
    private int count;

    /**
     * @param gain    the fraction of the release that one spike of every source neuron removes
     *                at its arrival, from 0 to 1
     * @param sources the number of neurons of the source, at least 1
     * @param latency the time from a spike of the source to its effect on the terminals (ms)
     * @param tau     the time constant of the decay of the inhibition (ms)
     */
    public PresynapticInhibition(double gain, int sources, double latency, double tau) {
        if (!(gain >= 0 && gain <= 1)) {
            throw new IllegalArgumentException("the gain of the presynaptic inhibition goes from 0 to 1: " + gain);
        }
        if (sources < 1) {
            throw new IllegalArgumentException("the presynaptic inhibition needs at least one source neuron");
        }
        if (!(latency > 0) || !(tau > 0) || Double.isInfinite(latency) || Double.isInfinite(tau)) {
            throw new IllegalArgumentException("the latency and the time constant of the presynaptic inhibition"
                    + " must be positive: " + latency + ", " + tau);
        }
        this.increment = gain / sources;
        this.latency = latency;
        this.tau = tau;
    }

    /** The latency (ms) from a spike of the source to its effect on the terminals. */
    public double latency() {
        return latency;
    }

    /** A spike of a source neuron fired at the instant {@code t} (ms). */
    public void receiveSpike(double t) {
        // in the order received, which is that of the simulation loop
        double at = count == 0 ? t + latency : Math.max(t + latency, arrival[count - 1]);
        // the arrivals long before t no longer matter, except the last of them: the reads that
        // come after this spike are at most one step before it
        while (count - first > 1 && arrival[first + 1] <= t - KEEP_MS) {
            first++;
        }
        if (first > 0 && count == arrival.length) {
            int kept = count - first;
            System.arraycopy(arrival, first, arrival, 0, kept);
            System.arraycopy(level, first, level, 0, kept);
            first = 0;
            count = kept;
        }
        if (count == arrival.length) {
            arrival = Arrays.copyOf(arrival, 2 * count);
            level = Arrays.copyOf(level, 2 * count);
        }
        double before = count == 0 ? 0 : level[count - 1] * Exponential.exp(-(at - arrival[count - 1]) / tau);
        arrival[count] = at;
        level[count] = before + increment;
        count++;
    }

    /** The factor (0 to 1) that multiplies the release of the terminals at the instant {@code t} (ms). */
    public double factor(double t) {
        // the last arrival not after t
        int lo = first;
        int hi = count - 1;
        int last = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (arrival[mid] <= t) {
                last = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        if (last < 0) {
            return 1;
        }
        double inhibition = level[last] * Exponential.exp(-(t - arrival[last]) / tau);
        return Math.max(0, 1 - inhibition);
    }

    public void reset() {
        first = 0;
        count = 0;
    }
}
