package br.remoto.core.model.channel;

/**
 * Sódio: ativação m e inativação h, g = gmax·m³·h. No pulso, m sobe e h cai; fora dele, o
 * contrário.
 */
public final class SodiumChannel extends PulseChannel {

    private final PulseGate m;
    private final PulseGate h;

    /** Whether the last evaluation left the inactivation out, and the instant it was for. */
    private boolean inactivationDue;
    private double dueAt;
    /** With an impossible rate the inactivation may have no finite value, and then it is never left out. */
    private final boolean finite;

    /**
     * @param gmax          condutância máxima (µS)
     * @param e             potencial de reversão (mV)
     * @param pulseDuration duração do pulso (ms)
     */
    public SodiumChannel(double gmax, double e, double pulseDuration,
                         double alphaM, double betaM, double alphaH, double betaH) {
        super(gmax, e, pulseDuration);
        this.m = new PulseGate(alphaM, betaM);
        this.h = new PulseGate(alphaH, betaH);
        this.finite = alphaH >= 0 && alphaH < Double.POSITIVE_INFINITY
                && betaH >= 0 && betaH < Double.POSITIVE_INFINITY;
        reset();
    }

    @Override
    double conductance(double t, boolean rising) {
        double valueM;
        double valueH;
        if (rising) {
            valueM = m.rising(t);
            valueH = h.decaying(t);
        } else {
            valueM = m.decaying(t);
            if (valueM == 0 && finite) {
                // closed whatever the inactivation, which only matters at the next change of state (issue #252)
                inactivationDue = true;
                dueAt = t;
                return gmax * 0.0;
            }
            valueH = h.rising(t);
        }
        inactivationDue = false;
        return gmax * (valueM * valueM * valueM) * valueH;
    }

    @Override
    boolean gatesAtRest() {
        return m.atRest() && finite;
    }

    @Override
    void changeGates(double t) {
        computeInactivation();
        m.changeState(t);
        h.changeState(t);
    }

    @Override
    void resetGates() {
        computeInactivation();
        m.reset();
        h.reset();
    }

    /** Leaves in {@code h} what the last evaluation would have left there. */
    private void computeInactivation() {
        if (inactivationDue) {
            inactivationDue = false;
            h.rising(dueAt);
        }
    }
}
