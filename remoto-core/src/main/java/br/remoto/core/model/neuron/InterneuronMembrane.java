package br.remoto.core.model.neuron;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.synapse.SynapseGroup;

import java.util.function.DoubleUnaryOperator;

/**
 * Interneurônio de um compartimento (célula de Renshaw, interneurônios Ia, Ib e do grupo II): soma
 * com os canais de pulso de sódio e potássio e as sinapses, que no original ficam nos grupos
 * "dendríticos" do neurônio, integrado por {@link SpinalMembrane#advance}.
 */
public final class InterneuronMembrane extends SpinalMembrane {

    private double somaRefractoryPeriod;
    private DoubleUnaryOperator injection;

    /** What acts on a compartment at the start, the middle and the end of a step; kept so as not to be made at each one. */
    private final Inputs start = new Inputs();
    private final Inputs middle = new Inputs();
    private final Inputs end = new Inputs();

    public InterneuronMembrane(MembraneSettings settings) {
        super(settings, new double[SOMA]);
    }

    /**
     * Integra o soma por um passo, a partir de {@code t}.
     *
     * @return se o soma cruzou o limiar fora do período refratário
     */
    public boolean stepSoma(double t) {
        double vsBefore = vs();
        advanceSoma(t);

        // A assimetria antiga entre esta comparação (t > último + refratário) e a do motoneurônio
        // (t − último > refratário) desapareceu junto com a grade: as duas passam a comparar o
        // mesmo instante interpolado, que é a mesma conta nos dois.
        if (!(vs() > threshold())) {
            return false;
        }
        double instant = Membrane.spikeInstant(t, settings.step(), vsBefore, vs(), threshold(),
                tSomaSpike(), somaRefractoryPeriod);
        if (instant > settings.endOfStep(t)) {
            return false;
        }
        s[at + SOMA_SPIKE_TIME] = instant;
        return true;
    }

    /**
     * A compartment at one instant, as {@code C dV/dt = current - conductance * V}: the sum of the conductances
     * (µS), and the current that they and the injection give at the resting potential (nA).
     */
    private static final class Inputs {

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

    private void read(double t, Inputs at) {
        at.clear();
        at.add(na, t);
        at.add(kf, t);
        at.add(ks, t);
        at.add(gLeakSoma(), E0);
        at.add(dendExcit, t);
        at.add(dendInhib, t);
        at.add(injected(injection, t));
    }

    /** Moves the potential of the soma from {@code t} to the end of the step. */
    private void advanceSoma(double t) {
        read(t, start);
        read(t + settings.stepByTwo(), middle);
        read(settings.endOfStep(t), end);
        s[at + VS] = advance(s[at + VS], settings.step() / s[at + CAPACITANCE_SOMA],
                start.conductance, start.current, middle.conductance, middle.current, end.conductance, end.current);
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
