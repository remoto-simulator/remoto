package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.synapse.ObjectSynapseGroup;

import java.util.function.DoubleUnaryOperator;

/**
 * A copy of {@link MotoneuronMembrane}, with what it inherits, as it was before its numbers went to an array (issue
 * #254), with a field for each one: what the {@link MotoneuronRow} is compared with. It changes only if the equations do.
 */
final class ObjectMotoneuronMembrane {

    /** Potencial de repouso, referência das fugas (mV). */
    static final double E0 = 0.0;
    /** Limite inferior do potencial (mV). */
    static final double P0 = -16.0;
    /** Limite superior do potencial (mV). */
    static final double ESE = 120.0;
    /** "Nenhum disparo ainda": o mesmo -T_MAX do original. */
    static final double NEVER = -1_000_000;

    final MembraneSettings settings;

    double vs;
    double capacitanceSoma;
    double gLeakSoma;
    double threshold;

    /** Instante interpolado do disparo que o último {@code stepSoma} reportou. */
    double somaSpikeTime;
    double tSomaSpike;

    PulseChannel na;
    PulseChannel kf;
    PulseChannel ks;

    ObjectSynapseGroup dendExcit;
    ObjectSynapseGroup dendInhib;
    ObjectSynapseGroup somaExcit;
    ObjectSynapseGroup somaInhib;

    /** What acts on a compartment at the start, the middle and the end of a step; kept so as not to be made at each one. */
    final Inputs start = new Inputs();
    final Inputs middle = new Inputs();
    final Inputs end = new Inputs();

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

        void add(ObjectSynapseGroup synapses, double t) {
            if (synapses.gMaxTotal() > 0) {
                add(synapses.value(t), synapses.reversal());
            }
        }

        void add(double injected) {
            current += injected;
        }
    }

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
        read(settings.endOfStep(t), end);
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

    public ObjectSynapseGroup dendExcit() {
        return dendExcit;
    }

    public void setDendExcit(ObjectSynapseGroup g) {
        this.dendExcit = g;
    }

    public ObjectSynapseGroup dendInhib() {
        return dendInhib;
    }

    public void setDendInhib(ObjectSynapseGroup g) {
        this.dendInhib = g;
    }

    public ObjectSynapseGroup somaExcit() {
        return somaExcit;
    }

    public void setSomaExcit(ObjectSynapseGroup g) {
        this.somaExcit = g;
    }

    public ObjectSynapseGroup somaInhib() {
        return somaInhib;
    }

    public void setSomaInhib(ObjectSynapseGroup g) {
        this.somaInhib = g;
    }

    /** Intervalo mínimo entre dois inícios da PIC (ms). */
    private static final double PIC_INTERVAL = 0.05;

    private double vd;
    /** The potential of the soma at the start of the last step. */
    private double vsBefore;
    private double capacitanceDend;
    private double gLeakDend;
    private double gCoupling;
    private double thresholdCa;
    private double tDendritePIC;
    /** Scales the gain γ of the calcium current (issue #108); 1 leaves it as it is. */
    private double persistentModulation = 1.0;
    /** The calcium current stays on while the soma is above its threshold (issue #186). */
    private boolean calciumSustained;
    private PulseChannel ca;
    private DoubleUnaryOperator somaInjection;
    private DoubleUnaryOperator dendriteInjection;

    ObjectMotoneuronMembrane(MembraneSettings settings) {
        this.settings = settings;
    }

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
        tDendritePIC = NEVER;
        vd = 0;
        vsBefore = 0;
        if (ca != null) {
            ca.reset();
        }
    }

    /** Integra o dendrito por um passo, a partir de {@code t}. */
    public void stepDendrite(double t) {
        readDendrite(t, start);
        readDendrite(t + settings.stepByTwo(), middle);
        readDendrite(settings.endOfStep(t), end);
        vd = advance(vd, settings.step() / capacitanceDend, start, middle, end);
    }

    /**
     * Integra o soma por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário; quem chama registra o disparo
     *         e chama {@link #fireSoma(double)}
     */
    public boolean stepSoma(double t) {
        vsBefore = vs;
        advanceSoma(t);

        if (!(vs > threshold)) {
            return false;
        }
        double instant = Membrane.spikeInstant(t, settings.step(), vsBefore, vs, threshold,
                tSomaSpike, settings.motoneuronSomaRefractoryPeriod());
        if (instant > settings.endOfStep(t)) {
            return false;   // o refratário só expira depois deste passo
        }
        somaSpikeTime = instant;
        return true;
    }

    /**
     * After the soma: with γCa above 0, the soma above the calcium threshold starts the persistent
     * current of the dendrite.
     *
     * <p>As in the original, each call with the soma above the threshold, more than
     * {@link #PIC_INTERVAL} after the last one, <em>inverts</em> the channel
     * ({@link PulseChannel#invert}): above the threshold the current goes on and off, once per step
     * or two. With {@link #setCalciumSustained} it stays on while the soma is above the threshold and
     * decays below it (issue #186). There the change of state is at the crossing of the threshold, interpolated
     * within the step as that of the spike.
     */
    public void checkPersistentInwardCurrent(double t) {
        if (settings.gammaCa() * persistentModulation > 0) {
            if (calciumSustained) {
                boolean above = vs > thresholdCa;
                double crossing = above == (vsBefore > thresholdCa)
                        ? settings.endOfStep(t)
                        : t + settings.step() * (thresholdCa - vsBefore) / (vs - vsBefore);
                if (ca.hold(crossing, above)) {
                    tDendritePIC = t;
                }
                return;
            }
            if (vs > thresholdCa && t - tDendritePIC > PIC_INTERVAL) {
                startPersistentInwardCurrent(t);
            }
        }
    }

    public void startPersistentInwardCurrent(double t) {
        tDendritePIC = t;
        ca.invert(t);
    }

    /**
     * Whether the calcium current stays on while the soma is above its threshold (scenario setting
     * "persistentCalcium", issue #186); false, the default, is the channel of the original.
     */
    public void setCalciumSustained(boolean sustained) {
        this.calciumSustained = sustained;
    }

    private void readDendrite(double t, Inputs at) {
        at.clear();
        // with the modulation at 1, gamma is the very double of γCa
        double gamma = settings.gammaCa() * persistentModulation;
        if (gamma > 0) {
            at.add(gamma * ca.value(t), ca.reversal());
        }
        at.add(dendExcit, t);
        at.add(dendInhib, t);
        at.add(gCoupling, vs);
        at.add(gLeakDend, E0);
        at.add(injected(dendriteInjection, t));
    }

    void addInputs(double t, Inputs at) {
        at.add(somaExcit, t);
        at.add(somaInhib, t);
        at.add(gCoupling, vd);
        at.add(injected(somaInjection, t));
    }

    /** Corrente injetada no soma e no dendrito; null = nenhuma. */
    public void setInjection(DoubleUnaryOperator soma, DoubleUnaryOperator dendrite) {
        this.somaInjection = soma;
        this.dendriteInjection = dendrite;
    }

    public double vd() {
        return vd;
    }

    public void setVd(double vd) {
        this.vd = vd;
    }

    public double capacitanceDend() {
        return capacitanceDend;
    }

    public void setCapacitanceDend(double c) {
        this.capacitanceDend = c;
    }

    public double gLeakDend() {
        return gLeakDend;
    }

    public void setGLeakDend(double g) {
        this.gLeakDend = g;
    }

    public double gCoupling() {
        return gCoupling;
    }

    public void setGCoupling(double g) {
        this.gCoupling = g;
    }

    public double thresholdCa() {
        return thresholdCa;
    }

    public void setThresholdCa(double t) {
        this.thresholdCa = t;
    }

    public double tDendritePIC() {
        return tDendritePIC;
    }

    public void setTDendritePIC(double t) {
        this.tDendritePIC = t;
    }

    /**
     * O último valor do canal de pulso do cálcio (µS). Aqui o ganho γ entra na corrente, não na
     * condutância, então o valor é o do canal, como o original gravava.
     */
    public double calciumConductance() {
        return ca == null ? 0 : ca.lastValue();
    }

    public double persistentModulation() {
        return persistentModulation;
    }

    public void setPersistentModulation(double factor) {
        this.persistentModulation = factor;
    }

    public PulseChannel ca() {
        return ca;
    }

    public void setCa(PulseChannel ca) {
        this.ca = ca;
    }
}
