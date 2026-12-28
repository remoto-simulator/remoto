package br.remoto.core.model.synapse;

import java.util.Arrays;

/**
 * The spikes that a group of synapses received and that have not started yet, in the order of their arrival, those of
 * the same instant in the order they were received.
 *
 * <p>The instants are in a ring of numbers, and not in objects of a queue: a group receives hundreds of spikes per
 * second, and looking at the first one is most of what it does with them (issue #254). A spike goes in from the end,
 * past those that arrive later, which are few: only the delays of the synapses put them out of order.
 */
final class Arrivals {

    private double[] times = new double[8];     // the length is a power of 2
    private Synapse[] synapses = new Synapse[8];
    private int first;
    private int size;

    void add(double time, Synapse synapse) {
        if (size == times.length) {
            grow();
        }
        int mask = times.length - 1;
        int at = first + size++;
        while (at > first && Double.compare(times[(at - 1) & mask], time) > 0) {
            times[at & mask] = times[(at - 1) & mask];
            synapses[at & mask] = synapses[(at - 1) & mask];
            at--;
        }
        times[at & mask] = time;
        synapses[at & mask] = synapse;
    }

    /** The instant of the first one, or infinity without any. */
    double next() {
        return size == 0 ? Double.POSITIVE_INFINITY : times[first];
    }

    /** Takes the first one out. */
    Synapse poll() {
        Synapse synapse = synapses[first];
        synapses[first] = null;
        first = (first + 1) & (times.length - 1);
        size--;
        return synapse;
    }

    void clear() {
        if (size > 0) {
            Arrays.fill(synapses, null);
        }
        first = 0;
        size = 0;
    }

    private void grow() {
        int length = times.length;
        double[] moreTimes = new double[2 * length];
        Synapse[] moreSynapses = new Synapse[2 * length];
        for (int i = 0; i < size; i++) {
            moreTimes[i] = times[(first + i) & (length - 1)];
            moreSynapses[i] = synapses[(first + i) & (length - 1)];
        }
        times = moreTimes;
        synapses = moreSynapses;
        first = 0;
    }
}
