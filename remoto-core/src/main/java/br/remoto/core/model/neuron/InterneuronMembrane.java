package br.remoto.core.model.neuron;

import java.util.function.DoubleUnaryOperator;

/**
 * Interneurônio de um compartimento (célula de Renshaw, interneurônios Ia, Ib e do grupo II): soma
 * com os canais de pulso de sódio e potássio e as sinapses, que no original ficam nos grupos
 * "dendríticos" do neurônio, integrado por {@link SpinalMembrane#advance}.
 */
public final class InterneuronMembrane extends SpinalMembrane {

    private double somaRefractoryPeriod;
    private DoubleUnaryOperator injection;

    public InterneuronMembrane(MembraneSettings settings) {
        super(settings);
    }

    /**
     * Integra o soma por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário
     */
    public boolean stepSoma(double t) {
        double vsBefore = vs;
        advanceSoma(t);

        // A assimetria antiga entre esta comparação (t > último + refratário) e a do motoneurônio
        // (t − último > refratário) desapareceu junto com a grade: as duas passam a comparar o
        // mesmo instante interpolado, que é a mesma conta nos dois.
        if (!(vs > threshold)) {
            return false;
        }
        double instant = Membrane.spikeInstant(t, settings.step(), vsBefore, vs, threshold,
                tSomaSpike, somaRefractoryPeriod);
        if (instant > t + settings.step()) {
            return false;
        }
        somaSpikeTime = instant;
        return true;
    }

    @Override
    void addInputs(double t, Inputs at) {
        at.add(dendExcit, t);
        at.add(dendInhib, t);
        at.add(injected(injection, t));
    }

    /** Corrente injetada; null = nenhuma. */
    public void setInjection(DoubleUnaryOperator injection) {
        this.injection = injection;
    }

    /** Período refratário do soma deste tipo de interneurônio (ms). */
    public double somaRefractoryPeriod() {
        return somaRefractoryPeriod;
    }

    public void setSomaRefractoryPeriod(double ms) {
        this.somaRefractoryPeriod = ms;
    }
}
