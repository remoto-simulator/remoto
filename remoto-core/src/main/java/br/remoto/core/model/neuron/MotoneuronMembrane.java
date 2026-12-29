package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.synapse.SynapseGroup;

import java.util.function.DoubleUnaryOperator;

import static br.remoto.core.model.neuron.MotoneuronRow.CAPACITANCE_DEND;
import static br.remoto.core.model.neuron.MotoneuronRow.G_COUPLING;
import static br.remoto.core.model.neuron.MotoneuronRow.G_LEAK_DEND;
import static br.remoto.core.model.neuron.MotoneuronRow.PERSISTENT_MODULATION;
import static br.remoto.core.model.neuron.MotoneuronRow.THRESHOLD_CA;
import static br.remoto.core.model.neuron.MotoneuronRow.T_DENDRITE_PIC;
import static br.remoto.core.model.neuron.MotoneuronRow.VD;
import static br.remoto.core.model.neuron.MotoneuronRow.VS_BEFORE;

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

    /** Where the numbers of this motoneuron are: the row, of one until {@link MotoneuronRow#gather}, and the place in it. */
    MotoneuronRow row;
    int index;

    /** The calcium current stays on while the soma is above its threshold (issue #186). */
    private boolean calciumSustained;
    private PulseChannel ca;
    private DoubleUnaryOperator somaInjection;
    private DoubleUnaryOperator dendriteInjection;

    public MotoneuronMembrane(MembraneSettings settings) {
        super(settings, null);
        MotoneuronRow alone = MotoneuronRow.of(this);
        place(alone, 0, alone.numbers(), 0);
        s[at + PERSISTENT_MODULATION] = 1.0;
        lookAtChannels();
    }

    /** From now on the numbers of this membrane are those of the {@code index}-th of {@code row}. */
    void place(MotoneuronRow row, int index, double[] s, int at) {
        this.row = row;
        this.index = index;
        this.s = s;
        this.at = at;
    }

    /** The next step looks at every channel, and leaves out from there on those at rest. */
    private void lookAtChannels() {
        row.mark(index, MotoneuronRow.CHANNELS, true);
    }

    @Override
    public void reset() {
        super.reset();
        s[at + T_DENDRITE_PIC] = NEVER;
        s[at + VD] = 0;
        s[at + VS_BEFORE] = 0;
        if (ca != null) {
            ca.reset();
        }
        lookAtChannels();
    }

    @Override
    public void fireSoma(double t) {
        super.fireSoma(t);
        lookAtChannels();
    }

    /** Integra o dendrito por um passo, a partir de {@code t}. */
    public void stepDendrite(double t) {
        row.stepDendrite(index, t);
    }

    /**
     * Integra o soma por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário; quem chama registra o disparo
     *         e chama {@link #fireSoma(double)}
     */
    public boolean stepSoma(double t) {
        return row.stepSoma(index, t);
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
        row.checkPersistentInwardCurrent(index, t);
    }

    /** The change of state of the calcium channel, if there is one, with the potentials of the soma around the step. */
    void persistentInwardCurrent(double t, double vs, double vsBefore, double thresholdCa) {
        if (calciumSustained) {
            boolean above = vs > thresholdCa;
            double crossing = above == (vsBefore > thresholdCa)
                    ? settings.endOfStep(t)
                    : t + settings.step() * (thresholdCa - vsBefore) / (vs - vsBefore);
            if (ca.hold(crossing, above)) {
                setTDendritePIC(t);
                row.mark(index, MotoneuronRow.CA_OPEN, true);
            }
        } else if (vs > thresholdCa && t - tDendritePIC() > PIC_INTERVAL) {
            startPersistentInwardCurrent(t);
        }
    }

    public void startPersistentInwardCurrent(double t) {
        setTDendritePIC(t);
        ca.invert(t);
        row.mark(index, MotoneuronRow.CA_OPEN, true);
    }

    /**
     * Whether the calcium current stays on while the soma is above its threshold (scenario setting
     * "persistentCalcium", issue #186); false, the default, is the channel of the original.
     */
    public void setCalciumSustained(boolean sustained) {
        this.calciumSustained = sustained;
    }

    /** The channel of the soma with this mark in the row. */
    PulseChannel channel(int mark) {
        return mark == MotoneuronRow.NA_OPEN ? na : mark == MotoneuronRow.KF_OPEN ? kf : ks;
    }

    double somaInjection(double t) {
        return somaInjection.applyAsDouble(t);
    }

    double dendriteInjection(double t) {
        return dendriteInjection.applyAsDouble(t);
    }

    /** Corrente injetada no soma e no dendrito; null = nenhuma. */
    public void setInjection(DoubleUnaryOperator soma, DoubleUnaryOperator dendrite) {
        this.somaInjection = soma;
        this.dendriteInjection = dendrite;
        row.mark(index, MotoneuronRow.SOMA_INJECTION, soma != null);
        row.mark(index, MotoneuronRow.DENDRITE_INJECTION, dendrite != null);
    }

    public double vd() {
        return s[at + VD];
    }

    public void setVd(double vd) {
        s[at + VD] = vd;
    }

    public double capacitanceDend() {
        return s[at + CAPACITANCE_DEND];
    }

    public void setCapacitanceDend(double c) {
        s[at + CAPACITANCE_DEND] = c;
    }

    public double gLeakDend() {
        return s[at + G_LEAK_DEND];
    }

    public void setGLeakDend(double g) {
        s[at + G_LEAK_DEND] = g;
    }

    public double gCoupling() {
        return s[at + G_COUPLING];
    }

    public void setGCoupling(double g) {
        s[at + G_COUPLING] = g;
    }

    public double thresholdCa() {
        return s[at + THRESHOLD_CA];
    }

    public void setThresholdCa(double t) {
        s[at + THRESHOLD_CA] = t;
    }

    public double tDendritePIC() {
        return s[at + T_DENDRITE_PIC];
    }

    public void setTDendritePIC(double t) {
        s[at + T_DENDRITE_PIC] = t;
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
        return s[at + PERSISTENT_MODULATION];
    }

    @Override
    public void setPersistentModulation(double factor) {
        s[at + PERSISTENT_MODULATION] = factor;
    }

    public PulseChannel ca() {
        return ca;
    }

    public void setCa(PulseChannel ca) {
        this.ca = ca;
        lookAtChannels();
    }

    @Override
    public void setNa(PulseChannel na) {
        super.setNa(na);
        lookAtChannels();
    }

    @Override
    public void setKf(PulseChannel kf) {
        super.setKf(kf);
        lookAtChannels();
    }

    @Override
    public void setKs(PulseChannel ks) {
        super.setKs(ks);
        lookAtChannels();
    }

    @Override
    public void setDendExcit(SynapseGroup g) {
        super.setDendExcit(g);
        row.setGroup(index, MotoneuronRow.DEND_EXCIT, g);
    }

    @Override
    public void setDendInhib(SynapseGroup g) {
        super.setDendInhib(g);
        row.setGroup(index, MotoneuronRow.DEND_INHIB, g);
    }

    @Override
    public void setSomaExcit(SynapseGroup g) {
        super.setSomaExcit(g);
        row.setGroup(index, MotoneuronRow.SOMA_EXCIT, g);
    }

    @Override
    public void setSomaInhib(SynapseGroup g) {
        super.setSomaInhib(g);
        row.setGroup(index, MotoneuronRow.SOMA_INHIB, g);
    }
}
