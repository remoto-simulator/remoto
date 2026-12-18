package br.remoto.core.model.neuron;

/**
 * A stretch of a motor axon with a conduction of its own: where a conduction block sits, and how
 * much the axons that pass it slow down there (scenario settings "axonSegment", issue #126).
 *
 * <p>Positions run along the nerve, in m, from the end plate (0) up to the spinal entry, on the
 * axis of the distances of the table NERVE: the point of the stimulus is at its
 * {@code STIMULUS_END_PLATE}, and the spinal entry at {@code STIMULUS_END_PLATE +
 * STIMULUS_SPINAL_ENTRY}. Inside {@code [from, to]} an axon conducts at {@code velocityFactor}
 * times its velocity, or not at all if it is one of the blocked axons of its pool; outside it, at
 * its own velocity. So a block between the stimulus and the spinal cord leaves the spike of the
 * stimulus free to reach the muscle, as a block proximal to the point of the stimulus does in the
 * clinic, and a block between the stimulus and the end plate stops it.
 *
 * <p>Without the setting the axon has no stretches, and the conduction block, when there is one,
 * holds along the whole axon, as in the original.
 *
 * @param from           the end of the stretch nearer the end plate, in m from it, 0 or more
 * @param to             the end nearer the spinal cord, in m from the end plate, more than {@code from}
 * @param velocityFactor the velocity inside the stretch over that of the axon, more than 0 and up to 1
 */
public record AxonSegment(double from, double to, double velocityFactor) {

    public AxonSegment {
        if (!Double.isFinite(from) || !Double.isFinite(to) || from < 0 || to <= from) {
            throw new IllegalArgumentException("the stretch runs from \"from\" to \"to\", in m from the end plate, "
                    + "with 0 <= from < to: " + from + " to " + to);
        }
        if (!(velocityFactor > 0 && velocityFactor <= 1)) {
            throw new IllegalArgumentException("velocityFactor is the velocity inside the stretch over that of the "
                    + "axon, more than 0 and up to 1: " + velocityFactor);
        }
    }

    /** The length of the stretch between the positions {@code a} and {@code b}, in m. */
    public double inside(double a, double b) {
        return Math.max(0, Math.min(Math.max(a, b), to) - Math.max(Math.min(a, b), from));
    }

    /**
     * Whether a spike of a blocked axon is stopped on its way between the positions {@code a} and
     * {@code b}: whether that way enters the stretch. A way that only touches one of its ends is not
     * stopped.
     */
    public boolean blocks(double a, double b) {
        return inside(a, b) > 0;
    }

    /**
     * The conduction time between the positions {@code a} and {@code b}, in ms, for an axon of
     * velocity {@code velocity} m/s outside the stretch: the length outside at that velocity plus the
     * length inside at {@code velocityFactor} times it. For a blocked axon it is the time the spike
     * would take, were it not stopped.
     */
    public double conductionMs(double a, double b, double velocity) {
        double inside = inside(a, b);
        double outside = Math.abs(b - a) - inside;
        return (outside / velocity + inside / (velocity * velocityFactor)) * 1000.0;
    }
}
