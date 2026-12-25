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

    protected double vs;
    protected double capacitanceSoma;
    protected double gLeakSoma;
    protected double threshold;

    /** Instante interpolado do disparo que o último {@code stepSoma} reportou. */
    protected double somaSpikeTime;
    protected double tSomaSpike;

    protected PulseChannel na;
    protected PulseChannel kf;
    protected PulseChannel ks;

    protected SynapseGroup dendExcit;
    protected SynapseGroup dendInhib;
    protected SynapseGroup somaExcit;
    protected SynapseGroup somaInhib;

    /** What acts on a compartment at the start, the middle and the end of a step; kept so as not to be made at each one. */
    final Inputs start = new Inputs();
    final Inputs middle = new Inputs();
    final Inputs end = new Inputs();

    protected SpinalMembrane(MembraneSettings settings) {
        this.settings = settings;
    }

    /** Volta ao repouso: potencial em 0, nenhum disparo, canais fechados. */
    public void reset() {
        tSomaSpike = NEVER;
        vs = 0;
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
        tSomaSpike = t;
        na.start(t);
        kf.start(t);
        ks.start(t);
    }

    /**
     * A compartment at one instant, as {@code C dV/dt = current - conductance * V}: the sum of the conductances
     * (µS), and the current that they and the injection give at the resting potential (nA).
     */
    static final class Inputs {

        private double conductance;
        private double current;

        void clear() {
            conductance = 0;
            current = 0;
        }

        void add(double g, double e) {
            conductance += g;
            current += g * e;
        }

        void add(PulseChannel channel, double t) {
            add(channel.value(t), channel.reversal());
        }

        void add(SynapseGroup synapses, double t) {
            if (synapses.gMaxTotal() > 0) {
                add(synapses.value(t), synapses.reversal());
            }
        }

        void add(double injected) {
            current += injected;
        }
    }

    /** The synapses, the injected current and, in the motoneuron, the dendrite. */
    abstract void addInputs(double t, Inputs at);

    private void read(double t, Inputs at) {
        at.clear();
        at.add(na, t);
        at.add(kf, t);
        at.add(ks, t);
        at.add(gLeakSoma, E0);
        addInputs(t, at);
    }

    /** Moves the potential of the soma from {@code t} to the end of the step. */
    final void advanceSoma(double t) {
        read(t, start);
        read(t + settings.stepByTwo(), middle);
        read(t + settings.step(), end);
        vs = advance(vs, settings.step() / capacitanceSoma, start, middle, end);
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
     * @param h the step over the capacitance (ms/nF)
     */
    static double advance(double v, double h, Inputs start, Inputs middle, Inputs end) {
        // stage i:  Vi = V + sum over j of a[i][j] (current[j] - conductance[j] Vj) h,  and the last one is the end
        double g1 = h * start.conductance;
        double g2 = h * middle.conductance;
        double g3 = h * end.conductance;
        double i1 = h * start.current / 6;
        double i2 = h * middle.current;
        double i3 = h * end.current;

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
        return vs;
    }

    public void setVs(double vs) {
        this.vs = vs;
    }

    public double capacitanceSoma() {
        return capacitanceSoma;
    }

    public void setCapacitanceSoma(double c) {
        this.capacitanceSoma = c;
    }

    public double gLeakSoma() {
        return gLeakSoma;
    }

    public void setGLeakSoma(double g) {
        this.gLeakSoma = g;
    }

    @Override
    public double somaSpikeTime() {
        return somaSpikeTime;
    }

    public double threshold() {
        return threshold;
    }

    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    public double tSomaSpike() {
        return tSomaSpike;
    }

    public void setTSomaSpike(double t) {
        this.tSomaSpike = t;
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
