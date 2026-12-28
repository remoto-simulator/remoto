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
    /** The instant of {@link #value} while the state is the one it was computed with; NaN otherwise. */
    private double valueAt = Double.NaN;

    protected PulseChannel(double gmax, double e, double pulseDuration) {
        this.gmax = gmax;
        this.e = e;
        this.pulseDuration = pulseDuration;
    }

    /** Corrente (nA) com o potencial de membrana {@code v} (mV) no instante {@code t} (ms). */
    public final double current(double t, double v) {
        return value(t) * (e - v);
    }

    /** The reversal potential (mV). */
    public final double reversal() {
        return e;
    }

    /**
     * Conductance (µS) at the time {@code t}. The pulse ends by itself, at the end of its duration and not at
     * the evaluation that finds it over: that one comes up to half a step later, and each spike would pass the
     * delay on to the next (issue #219).
     */
    public final double value(double t) {
        if (t == valueAt) {
            return value;     // the end of a step is the start of the next one, in two steps out of three
        }
        endPulse(t);
        double computed = conductance(t, inPulse);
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
        valueAt = t;
        return value;
    }

    /** A spike at {@code t}, which can be before the last evaluation: the pulse starts there. */
    public final void start(double t) {
        endPulse(t);
        moveGates(t);
        changeState(t);
    }

    /**
     * Opens the channel if it is closed and closes it if it is open, with the gates as the last evaluation left
     * them: the persistent calcium current of the original, which does this at each step or two while the soma is
     * above its threshold.
     */
    public final void invert(double t) {
        changeState(t);
    }

    /**
     * Keeps the channel open while {@code open} and closed otherwise, whatever the duration of its
     * pulse: the gates rise from where they are when it opens, and decay when it closes. A call that
     * does not change the state does nothing, unlike {@link #invert}.
     *
     * @return whether the channel opened in this call
     */
    public final boolean hold(double t, boolean open) {
        boolean opens = open && !inPulse;
        if (open != inPulse) {
            moveGates(t);
            changeState(t);
        }
        held = open;
        return opens;
    }

    /** The last conductance computed (µS). */
    public final double lastValue() {
        return value;
    }

    /**
     * Whether the channel is closed and stays so, with a conductance of exactly 0, until the next change of its
     * state: whoever asks for its value may then leave it out (issue #254).
     */
    public final boolean atRest() {
        return value == 0 && !inPulse && !Double.isNaN(valueAt) && gatesAtRest();
    }

    /** Whether the gates that close the channel are at 0 and stay there while it does not open. */
    abstract boolean gatesAtRest();

    /** Back to a channel just made: the instant of the last run too, from which {@link #start} moves the gates. */
    public final void reset() {
        value = 0.0;
        valueAt = Double.NaN;
        inPulse = false;
        held = false;
        t0 = 0.0;
        resetGates();
    }

    private void endPulse(double t) {
        if (inPulse && !held && t - t0 > pulseDuration) {
            double end = t0 + pulseDuration;
            moveGates(end);
            changeState(end);
        }
    }

    /** Leaves in the gates their values at {@code t}, or at the last change of state when that came after. */
    private void moveGates(double t) {
        conductance(StrictMath.max(t, t0), inPulse);
    }

    private void changeState(double t) {
        inPulse = !inPulse;
        t0 = t;
        valueAt = Double.NaN;
        changeGates(t);
    }

    /** gmax times the product of the gates, with them rising ({@code rising}) or decaying. */
    abstract double conductance(double t, boolean rising);

    abstract void changeGates(double t);

    abstract void resetGates();
}
