package br.remoto.core.model.channel;

/**
 * A gate raised to an exponent, g = gmax·xᵏ, rising during the pulse and decaying outside it. It
 * covers the fast potassium (n⁴), the slow potassium (q²) and the persistent calcium (p).
 */
public final class GatedChannel extends PulseChannel {

    private final PulseGate gate;
    private final int exponent;

    private GatedChannel(double gmax, double e, double pulseDuration, double alpha, double beta, int exponent) {
        super(gmax, e, pulseDuration);
        this.gate = new PulseGate(alpha, beta);
        this.exponent = exponent;
        reset();
    }

    /** Fast potassium, the delayed rectifier: g = gmax·n⁴. */
    public static GatedChannel fastPotassium(double gmax, double e, double pulseDuration, double alpha, double beta) {
        return new GatedChannel(gmax, e, pulseDuration, alpha, beta, 4);
    }

    /** Slow potassium, of the afterhyperpolarization: g = gmax·q². */
    public static GatedChannel slowPotassium(double gmax, double e, double pulseDuration, double alpha, double beta) {
        return new GatedChannel(gmax, e, pulseDuration, alpha, beta, 2);
    }

    /** Persistent calcium of the dendrite (PIC): g = gmax·p. */
    public static GatedChannel calcium(double gmax, double e, double pulseDuration, double alpha, double beta) {
        return new GatedChannel(gmax, e, pulseDuration, alpha, beta, 1);
    }

    @Override
    double conductance(double t, boolean rising) {
        double x = rising ? gate.rising(t) : gate.decaying(t);
        if (x == 0) {
            return gmax * 0.0;    // the power of 0, without computing it; NaN with an impossible gmax
        }
        // constant exponents, as in the original; StrictMath.pow, so that the result does not depend on
        // the platform
        return switch (exponent) {
            case 4 -> gmax * StrictMath.pow(x, 4);
            case 2 -> gmax * StrictMath.pow(x, 2);
            default -> gmax * x;
        };
    }

    @Override
    boolean gatesAtRest() {
        return gate.atRest();
    }

    @Override
    void changeGates(double t) {
        gate.changeState(t);
    }

    @Override
    void resetGates() {
        gate.reset();
    }
}
