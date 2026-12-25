package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;

import java.util.function.DoubleUnaryOperator;

/**
 * Motoneurônio de dois compartimentos (Cisi e Kohn, 2008): o soma, com os canais de pulso de sódio
 * e potássio e as sinapses somáticas, e o dendrito, com a corrente persistente de cálcio (PIC) e
 * as sinapses dendríticas, ligados por uma condutância de acoplamento.
 *
 * <p>At each step the dendrite goes first, with the potential that the soma had, and then the soma, with the
 * dendrite already moved, as in the original; each one by {@link SpinalMembrane#advance}.
 */
public final class MotoneuronMembrane extends SpinalMembrane implements MotoneuronMembraneModel {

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

    public MotoneuronMembrane(MembraneSettings settings) {
        super(settings);
    }

    @Override
    public void reset() {
        super.reset();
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
        readDendrite(t + settings.step(), end);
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
        if (instant > t + settings.step()) {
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
                        ? t + settings.step()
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

    @Override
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
    @Override
    public double calciumConductance() {
        return ca == null ? 0 : ca.lastValue();
    }

    @Override
    public double persistentModulation() {
        return persistentModulation;
    }

    @Override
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
