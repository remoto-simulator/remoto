package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;

import java.util.function.DoubleUnaryOperator;

/**
 * Motoneurônio de dois compartimentos (Cisi e Kohn, 2008): o soma, com os canais de pulso de sódio
 * e potássio e as sinapses somáticas, e o dendrito, com a corrente persistente de cálcio (PIC) e
 * as sinapses dendríticas, ligados por uma condutância de acoplamento.
 *
 * <p>A cada passo o dendrito é integrado primeiro, com o potencial do soma do passo anterior, e
 * depois o soma, com o dendrito já atualizado: dois Runge-Kutta de 4ª ordem em sequência, como no
 * original.
 */
public final class MotoneuronMembrane extends SpinalMembrane implements MotoneuronMembraneModel {

    /** Intervalo mínimo entre dois inícios da PIC (ms). */
    private static final double PIC_INTERVAL = 0.05;

    private double vd;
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
        if (ca != null) {
            ca.reset();
        }
    }

    /** Integra o dendrito por um passo, a partir de {@code t}. */
    public void stepDendrite(double t) {
        double k1 = dVdDt(t, saturate(vd));
        double k2 = dVdDt(t + settings.stepByTwo(), saturate(vd + settings.stepByTwo() * k1));
        double k3 = dVdDt(t + settings.stepByTwo(), saturate(vd + settings.stepByTwo() * k2));
        double k4 = dVdDt(t + settings.step(), saturate(vd + settings.step() * k3));
        vd = saturate(vd + settings.stepBySix() * (k1 + 2 * k2 + 2 * k3 + k4));
    }

    /**
     * Integra o soma por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário; quem chama registra o disparo
     *         e chama {@link #fireSoma(double)}
     */
    public boolean stepSoma(double t) {
        double vsBefore = vs;
        double k1 = dVsDt(t, saturate(vs));
        double k2 = dVsDt(t + settings.stepByTwo(), saturate(vs + settings.stepByTwo() * k1));
        double k3 = dVsDt(t + settings.stepByTwo(), saturate(vs + settings.stepByTwo() * k2));
        double k4 = dVsDt(t + settings.step(), saturate(vs + settings.step() * k3));
        vs = saturate(vs + settings.stepBySix() * (k1 + 2 * k2 + 2 * k3 + k4));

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
     * ({@link PulseChannel#start}): above the threshold the current goes on and off, once per step
     * or two. With {@link #setCalciumSustained} it stays on while the soma is above the threshold and
     * decays below it (issue #186). There the change of state is at the end of the step, where the
     * potential of the soma and the gate of the channel already are.
     */
    public void checkPersistentInwardCurrent(double t) {
        if (settings.gammaCa() * persistentModulation > 0) {
            if (calciumSustained) {
                if (ca.hold(t + settings.step(), vs > thresholdCa)) {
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
        ca.start(t);
    }

    /**
     * Whether the calcium current stays on while the soma is above its threshold (scenario setting
     * "persistentCalcium", issue #186); false, the default, is the channel of the original.
     */
    public void setCalciumSustained(boolean sustained) {
        this.calciumSustained = sustained;
    }

    private double dVdDt(double t, double v) {
        double iIonic = 0;
        double iSynaptic = 0;

        // with the modulation at 1, gamma is the very double of γCa
        double gamma = settings.gammaCa() * persistentModulation;
        if (gamma > 0) {
            iIonic += ca.current(t, v) * gamma;
        }

        iSynaptic += dendExcit.current(t, v);
        iSynaptic += dendInhib.current(t, v);

        double iSoma = gCoupling * (vs - v);
        double iLeak = gLeakDend * (E0 - v);
        double iInjected = injected(dendriteInjection, t);

        // correntes em nA, capacitância em nF
        return (iIonic + iSynaptic + iSoma + iLeak + iInjected) / capacitanceDend;
    }

    private double dVsDt(double t, double v) {
        double iIonic = 0;
        double iSynaptic = 0;

        iIonic += na.current(t, v);
        iIonic += kf.current(t, v);
        iIonic += ks.current(t, v);

        iSynaptic += somaExcit.current(t, v);
        iSynaptic += somaInhib.current(t, v);

        double iDendrite = gCoupling * (vd - v);
        double iLeak = gLeakSoma * (E0 - v);
        double iInjected = injected(somaInjection, t);

        return (iIonic + iSynaptic + iDendrite + iLeak + iInjected) / capacitanceSoma;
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
