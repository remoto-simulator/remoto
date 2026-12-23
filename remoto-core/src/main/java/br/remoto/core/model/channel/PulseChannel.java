package br.remoto.core.model.channel;

/**
 * Ionic conductance in the pulse model (Destexhe, 1997), as in the original ReMoto: each spike of the
 * neuron opens a pulse of fixed duration, and the gates follow closed-form solutions inside and
 * outside it, instead of the Hodgkin-Huxley equations integrated at each step.
 *
 * <p>Two families: {@link SodiumChannel}, with activation and inactivation (m³h), and
 * {@link GatedChannel}, with one gate raised to an exponent (fast potassium n⁴, slow potassium q²,
 * persistent calcium p).
 */
public abstract sealed class PulseChannel permits SodiumChannel, GatedChannel {

    /** Maximal conductance (µS). */
    protected final double gmax;
    /** Potencial de reversão (mV). */
    protected final double e;
    private final double pulseDuration;

    private boolean inPulse;
    /** While true, the pulse does not end by its duration: see {@link #hold}. */
    private boolean held;
    private double t0;
    private double value;

    protected PulseChannel(double gmax, double e, double pulseDuration) {
        this.gmax = gmax;
        this.e = e;
        this.pulseDuration = pulseDuration;
    }

    /** Corrente (nA) com o potencial de membrana {@code v} (mV) no instante {@code t} (ms). */
    public final double current(double t, double v) {
        return value(t) * (e - v);
    }

    /** Conductance (µS) at the time {@code t}; the pulse ends by itself after its duration. */
    public final double value(double t) {
        boolean rising = false;
        if (inPulse) {
            if (!held && t - t0 > pulseDuration) {
                changeState(t);
            } else {
                rising = true;
            }
        }
        double computed = conductance(t, rising);
        if (Double.isNaN(computed)) {
            // The original put the last computed value in its place and went on. That makes the only
            // point of the model that detects a numerical divergence also the one that hides it: the
            // conductance freezes and the simulation ends with a number that looks good. A NaN
            // conductance only comes from an impossible parameter (beta <= 0, or gmax 0 with the gate
            // diverging), and then the result is worth nothing: better to stop and say where.
            throw new IllegalStateException("NaN conductance in " + getClass().getSimpleName()
                    + " at " + t + " ms (gmax=" + gmax + ", e=" + e
                    + ", pulse duration=" + pulseDuration + " ms): check the parameters of the channel");
        }
        value = computed;
        return value;
    }

    /** Um disparo: começa o pulso. */
    public final void start(double t) {
        changeState(t);
    }

    /**
     * Keeps the channel open while {@code open} and closed otherwise, whatever the duration of its
     * pulse: the gates rise from where they are when it opens, and decay when it closes. A call that
     * does not change the state does nothing, unlike {@link #start}, which inverts it.
     *
     * @return whether the channel opened in this call
     */
    public final boolean hold(double t, boolean open) {
        boolean opens = open && !inPulse;
        if (open != inPulse) {
            changeState(t);
        }
        held = open;
        return opens;
    }

    /** The last conductance computed (µS). */
    public final double lastValue() {
        return value;
    }

    public final void reset() {
        value = 0.0;
        inPulse = false;
        held = false;
        resetGates();
    }

    private void changeState(double t) {
        inPulse = !inPulse;
        t0 = t;
        changeGates(t);
    }

    /** gmax times the product of the gates, with them rising ({@code rising}) or decaying. */
    abstract double conductance(double t, boolean rising);

    abstract void changeGates(double t);

    abstract void resetGates();
}
