package br.remoto.core.model.synapse;

/**
 * Um contato pré-sináptico dentro de um {@link SynapseGroup}: a condutância máxima dele, o
 * atraso e, para a agregação de Lytton, a fração ligada no fim do último pulso.
 */
public final class Synapse {

    final double gmax;
    final double delay;
    final SynapticDynamics dynamics;

    double ri;
    double t;
    double endOfPulse;
    boolean on;
    double lastSpike;
    double lastGmax;
    // the fast component of the depression (issue #163): its factor at the last spike
    double lastFast;

    // presynaptic inhibition of the terminal (issue #92): null without it; the factor read when the
    // current pulse started, which its end removes with it
    PresynapticInhibition presynaptic;
    double pulseFactor;

    Synapse(double gmax, double delay, SynapticDynamics dynamics) {
        this.gmax = gmax;
        this.delay = delay;
        this.dynamics = dynamics;
        reset();
    }

    void reset() {
        ri = 0;
        t = 0;
        // só importa que seja negativo: "nenhum disparo ainda"
        lastSpike = Double.NEGATIVE_INFINITY;
        lastGmax = gmax;
        lastFast = 1;
        on = false;
        pulseFactor = 1;
    }

    /** Condutância máxima (µS). */
    public double gmax() {
        return gmax;
    }

    /** Atraso sináptico (ms). */
    public double delay() {
        return delay;
    }

    /**
     * The presynaptic inhibition of this terminal (issue #92): each pulse of transmitter is
     * multiplied by its factor at the start of the pulse. Null, the default, leaves the synapse as it was.
     */
    public void setPresynapticInhibition(PresynapticInhibition presynaptic) {
        this.presynaptic = presynaptic;
    }

    public PresynapticInhibition presynapticInhibition() {
        return presynaptic;
    }
}
