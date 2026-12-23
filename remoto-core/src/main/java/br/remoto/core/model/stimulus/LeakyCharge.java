package br.remoto.core.model.stimulus;

/**
 * Threshold by charge with a leak, for the stimulus of the nerve: the axon integrates the intensity
 * with a time constant {@code tau} (the membrane near the electrode, as an RC circuit) and fires when
 * the integral passes the threshold. From that comes the strength-duration curve of Lapicque: a pulse
 * of duration {@code d} needs {@code I_rheobase / (1 - exp(-d / tau))}, and the chronaxie is
 * {@code tau ln 2}. Short pulses need more current; long ones, little more than the rheobase.
 *
 * <p>The threshold of the configuration (that of the original, in current) still holds for a pulse of
 * {@link NerveStimulation#PULSE_WIDTH} ms: the integral is divided by
 * {@code 1 - exp(-PULSE_WIDTH / tau)}, and that is the value the axon compares with its threshold. The
 * integration is exact for an intensity that is constant within each step; at the step of 0.05 ms, the
 * pulse of 1 ms of the original lasts 21 steps, and the effective threshold is about 1% below the
 * nominal one.
 */
public final class LeakyCharge {

    private final double decay;
    private final double normalization;
    private double charge;

    /**
     * @param tau strength-duration time constant of the axon (ms), greater than zero
     * @param step integration step (ms)
     */
    public LeakyCharge(double tau, double step) {
        if (!(tau > 0)) {
            throw new IllegalArgumentException("the time constant has to be greater than zero: " + tau);
        }
        this.decay = StrictMath.exp(-step / tau);
        this.normalization = 1 - StrictMath.exp(-NerveStimulation.PULSE_WIDTH / tau);
    }

    /**
     * Integrates the intensity of one step.
     *
     * @return the equivalent intensity, to compare with the threshold of the axon (the current of a pulse
     *     of 1 ms that would lead to the same charge)
     */
    public double step(double intensity) {
        charge = intensity + (charge - intensity) * decay;
        return charge / normalization;
    }

    /**
     * The theoretical threshold of a rectangular pulse of {@code duration} ms, for an axon whose threshold
     * with a pulse of 1 ms is {@code threshold1ms}.
     */
    public static double threshold(double threshold1ms, double duration, double tau) {
        return threshold1ms * (1 - StrictMath.exp(-NerveStimulation.PULSE_WIDTH / tau)) / (1 - StrictMath.exp(-duration / tau));
    }
}
