package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.synapse.SynapseGroup;

import java.util.function.DoubleUnaryOperator;

/**
 * A membrana de um neurônio espinhal: potenciais, canais de pulso, sinapses, fuga e o avanço do
 * potencial por um passo ({@link #advance}). A identidade do neurônio, os trens de disparo
 * e o axônio ficam com quem a usa.
 *
 * <p>Os potenciais são medidos a partir do repouso (mV) e saturam entre {@link #P0} e {@link #ESE}.
 *
 * <p>Esta é a formulação de canais de pulso do ReMoto original. O que a simulação pede de
 * qualquer membrana está em {@link Membrane}; os canais {@link #na}, {@link #kf} e {@link #ks}
 * são daqui, e quem precisa deles trata esta classe pelo nome.
 */
public abstract sealed class SpinalMembrane implements Membrane
        permits MotoneuronMembrane, InterneuronMembrane {

    /** Potencial de repouso, referência das fugas (mV). */
    static final double E0 = 0.0;
    /** Limite inferior do potencial (mV). */
    static final double P0 = -16.0;
    /** Limite superior do potencial (mV). */
    static final double ESE = 120.0;
    /** "Nenhum disparo ainda": o mesmo -T_MAX do original. */
    static final double NEVER = -1_000_000;

    protected final MembraneSettings settings;

    /**
     * The numbers of the membrane that a step reads and writes, in an array and not in fields, so that those of the
     * motoneurons of a nucleus can stand one after the other ({@link MotoneuronRow}, issue #254). Those of the soma
     * come first, in every membrane.
     */
    double[] s;
    /** Where the numbers of this membrane start in {@link #s}. */
    int at;

    static final int VS = 0;
    static final int CAPACITANCE_SOMA = 1;
    static final int G_LEAK_SOMA = 2;
    static final int THRESHOLD = 3;
    /** The interpolated instant of the spike that the last {@code stepSoma} reported. */
    static final int SOMA_SPIKE_TIME = 4;
    static final int T_SOMA_SPIKE = 5;
    /** How many numbers the soma takes. */
    static final int SOMA = 6;

    protected PulseChannel na;
    protected PulseChannel kf;
    protected PulseChannel ks;

    protected SynapseGroup dendExcit;
    protected SynapseGroup dendInhib;
    protected SynapseGroup somaExcit;
    protected SynapseGroup somaInhib;

    /** @param s the array of the numbers of this membrane, from its start on */
    protected SpinalMembrane(MembraneSettings settings, double[] s) {
        this.settings = settings;
        this.s = s;
    }

    /** Volta ao repouso: potencial em 0, nenhum disparo, canais fechados. */
    public void reset() {
        s[at + T_SOMA_SPIKE] = NEVER;
        s[at + VS] = 0;
        if (kf != null) {
            kf.reset();
        }
        if (ks != null) {
            ks.reset();
        }
        if (na != null) {
            na.reset();
        }
    }

    /** Um disparo do soma no instante {@code t}: abre os canais de sódio e potássio. */
    public void fireSoma(double t) {
        s[at + T_SOMA_SPIKE] = t;
        na.start(t);
        kf.start(t);
        ks.start(t);
    }

    /**
     * The potential {@code v} of a compartment one step later, from what acts on it at the start, the middle and
     * the end of the step.
     *
     * <p>None of the conductances depends on the potential, so the equation is linear in it, and an implicit method
     * takes no iteration: this is the Lobatto IIIC of three stages, of fourth order, which looks at the same three
     * instants as the Runge-Kutta of the original. The difference is that it is stable at any step. After a spike
     * the potassium of a fast motoneuron can take the soma to a time constant of 0.013 ms, and there an explicit
     * method with a step of 0.05 ms makes the potential alternate from step to step (issue #219).
     *
     * <p>The conductances (µS) and the currents (nA) come in pairs: a compartment at one instant is
     * {@code C dV/dt = current - conductance * V}, with the sum of the conductances and the current that they and the
     * injection give at the resting potential.
     *
     * @param h the step over the capacitance (ms/nF)
     */
    static double advance(double v, double h, double startConductance, double startCurrent,
                          double middleConductance, double middleCurrent, double endConductance, double endCurrent) {
        // stage i:  Vi = V + sum over j of a[i][j] (current[j] - conductance[j] Vj) h,  and the last one is the end
        double g1 = h * startConductance;
        double g2 = h * middleConductance;
        double g3 = h * endConductance;
        double i1 = h * startCurrent / 6;
        double i2 = h * middleCurrent;
        double i3 = h * endCurrent;

        double a11 = 1 + g1 / 6;
        double a12 = -g2 / 3;
        double a13 = g3 / 6;
        double b1 = v + i1 - i2 / 3 + i3 / 6;
        double f = g1 / 6 / a11;        // the first column is the same in the other two stages
        double a22 = 1 + 5 * g2 / 12 - f * a12;
        double a23 = -g3 / 12 - f * a13;
        double b2 = v + i1 + 5 * i2 / 12 - i3 / 12 - f * b1;
        double a32 = 2 * g2 / 3 - f * a12;
        double a33 = 1 + g3 / 6 - f * a13;
        double b3 = v + i1 + 2 * i2 / 3 + i3 / 6 - f * b1;
        f = a32 / a22;
        return saturate((b3 - f * b2) / (a33 - f * a23));
    }

    static double saturate(double v) {
        if (v < P0) {
            return P0;
        } else if (v > ESE) {
            return ESE;
        } else {
            return v;
        }
    }

    /** Corrente injetada no instante {@code t}, ou 0 sem injeção. */
    static double injected(DoubleUnaryOperator injection, double t) {
        return injection == null ? 0 : injection.applyAsDouble(t);
    }

    public double vs() {
        return s[at + VS];
    }

    public void setVs(double vs) {
        s[at + VS] = vs;
    }

    public double capacitanceSoma() {
        return s[at + CAPACITANCE_SOMA];
    }

    public void setCapacitanceSoma(double c) {
        s[at + CAPACITANCE_SOMA] = c;
    }

    public double gLeakSoma() {
        return s[at + G_LEAK_SOMA];
    }

    public void setGLeakSoma(double g) {
        s[at + G_LEAK_SOMA] = g;
    }

    @Override
    public double somaSpikeTime() {
        return s[at + SOMA_SPIKE_TIME];
    }

    public double threshold() {
        return s[at + THRESHOLD];
    }

    public void setThreshold(double threshold) {
        s[at + THRESHOLD] = threshold;
    }

    public double tSomaSpike() {
        return s[at + T_SOMA_SPIKE];
    }

    public void setTSomaSpike(double t) {
        s[at + T_SOMA_SPIKE] = t;
    }

    public PulseChannel na() {
        return na;
    }

    public void setNa(PulseChannel na) {
        this.na = na;
    }

    public PulseChannel kf() {
        return kf;
    }

    public void setKf(PulseChannel kf) {
        this.kf = kf;
    }

    public PulseChannel ks() {
        return ks;
    }

    public void setKs(PulseChannel ks) {
        this.ks = ks;
    }

    public SynapseGroup dendExcit() {
        return dendExcit;
    }

    public void setDendExcit(SynapseGroup g) {
        this.dendExcit = g;
    }

    public SynapseGroup dendInhib() {
        return dendInhib;
    }

    public void setDendInhib(SynapseGroup g) {
        this.dendInhib = g;
    }

    public SynapseGroup somaExcit() {
        return somaExcit;
    }

    public void setSomaExcit(SynapseGroup g) {
        this.somaExcit = g;
    }

    public SynapseGroup somaInhib() {
        return somaInhib;
    }

    public void setSomaInhib(SynapseGroup g) {
        this.somaInhib = g;
    }
}
