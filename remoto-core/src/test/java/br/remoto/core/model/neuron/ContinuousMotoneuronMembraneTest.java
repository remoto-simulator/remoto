package br.remoto.core.model.neuron;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A membrana de cinética contínua, sem rede em volta. Onde há solução fechada, é contra ela que
 * se compara: o decaimento passivo do potencial e a trajetória de uma comporta com o potencial
 * congelado.
 */
class ContinuousMotoneuronMembraneTest {

    private static final double STEP = 0.05;

    private static MembraneSettings settings(double gammaCa) {
        return new MembraneSettings() {
            public double step() { return STEP; }
            public double stepByTwo() { return STEP / 2; }
            public double stepBySix() { return STEP / 6; }
            public double gammaCa() { return gammaCa; }
            public double motoneuronSomaRefractoryPeriod() { return 5; }
        };
    }

    /** One step of the membrane, as the motoneuron takes it. */
    private static boolean step(ContinuousMotoneuronMembrane mn, double t) {
        mn.stepDendrite(t);
        return mn.stepSoma(t);
    }

    @Test
    void oPotencialPassivoSegueAExponencialDaSolucaoFechada() {
        // Só a fuga: dV/dt = −(g/C)·V, logo V(t) = V₀·exp(−t·g/C)
        ContinuousMotoneuronMembrane mn = new ContinuousMotoneuronMembrane(settings(0));
        mn.setCapacitanceSoma(2.0);
        mn.setGLeakSoma(0.1);
        mn.setCapacitanceDend(1.0);
        mn.setGLeakDend(0.05);
        mn.setGCoupling(0);
        mn.setThreshold(1000);
        mn.reset();
        mn.setVs(10.0);

        double tau = 2.0 / 0.1;
        for (int i = 0; i < 200; i++) {
            mn.stepSoma(i * STEP);
            double esperado = 10.0 * Math.exp(-((i + 1) * STEP) / tau);
            assertThat(mn.vs()).isCloseTo(esperado, within(1e-9));
        }
    }

    @Test
    void comPotencialCongeladoAComportaSegueAExponencialDaSolucaoFechada() {
        // Com v constante: L(t) = L∞ + (L₀ − L∞)·exp(−t/τ)
        ContinuousMotoneuronMembrane mn = passivo(0);
        mn.setLTau(25.0);
        mn.setVTraubDend(35.0);
        mn.setGCaLBar(0);          // sem corrente de cálcio o dendrito não se move
        mn.setGLeakDend(0);        // nem por fuga
        mn.setGCoupling(0);
        mn.reset();

        double lInicial = mn.gateL();
        double lFinal = 1 / (Math.exp(-((0 - 35.0) + 30.0)) + 1);
        for (int i = 0; i < 400; i++) {
            step(mn, i * STEP);
            double esperado = lFinal + (lInicial - lFinal) * Math.exp(-((i + 1) * STEP) / 25.0);
            assertThat(mn.gateL()).isCloseTo(esperado, within(1e-12));
        }
        assertThat(mn.vd()).isZero();
    }

    @Test
    void noRepousoAsComportasFicamNoEstadoEstacionario() {
        ContinuousMotoneuronMembrane mn = passivo(0);
        mn.reset();

        // Valores do estado estacionário em v = 0, pelas taxas da formulação de origem
        assertThat(mn.gateM()).isCloseTo(0.0102, within(5e-4));
        assertThat(mn.gateH()).isCloseTo(0.9987, within(5e-4));
        assertThat(mn.gateN()).isCloseTo(0.0585, within(5e-4));
        assertThat(mn.gateP()).isCloseTo(0.0709, within(5e-4));
        assertThat(mn.gateR()).isCloseTo(0.0, within(1e-3));

        // e permanecem lá enquanto o potencial não se mover
        for (int i = 0; i < 500; i++) {
            mn.stepSoma(i * STEP);
        }
        assertThat(mn.gateH()).isCloseTo(0.9987, within(5e-4));
        assertThat(mn.gateM()).isCloseTo(0.0102, within(5e-4));
    }

    @Test
    void aComportaDoCalcioAbreMeioCaminhoNoPotencialDeMeiaAtivacao() {
        ContinuousMotoneuronMembrane mn = passivo(1);
        mn.setVTraubDend(35.0);
        mn.setLTau(0.5);           // rápida o bastante para seguir o potencial imposto em 10 ms
        mn.setGCaLBar(0);
        mn.setGLeakDend(0);
        mn.setGCoupling(0);
        mn.reset();

        // meia ativação em v = vTraubDend − 30 = 5 mV acima do repouso
        mn.setVd(5.0);
        for (int i = 0; i < 200; i++) {
            step(mn, i * STEP);
        }
        assertThat(mn.gateL()).isCloseTo(0.5, within(1e-6));

        mn.setVd(15.0);
        for (int i = 0; i < 200; i++) {
            step(mn, i * STEP);
        }
        assertThat(mn.gateL()).isGreaterThan(0.99);
    }

    @Test
    void aCorrenteDeCalcioEscalaComGama() {
        ContinuousMotoneuronMembrane semGama = passivo(0);
        ContinuousMotoneuronMembrane comGama = passivo(0.5);
        semGama.setGCaLBar(1.0);
        comGama.setGCaLBar(1.0);
        semGama.reset();
        comGama.reset();

        assertThat(semGama.gCaL()).isZero();
        assertThat(comGama.gCaL()).isCloseTo(0.5 * comGama.gateL(), within(1e-12));
    }

    @Test
    void aPicNaoEEventoENadaMudaAoConsultaLa() {
        ContinuousMotoneuronMembrane mn = passivo(1);
        mn.reset();
        double antes = mn.gateL();
        mn.checkPersistentInwardCurrent(10.0);
        assertThat(mn.gateL()).isEqualTo(antes);
        assertThat(mn.tDendritePIC()).isLessThan(0);

        // o registro existe para quem acompanha de fora, e não mexe na corrente
        mn.startPersistentInwardCurrent(10.0);
        assertThat(mn.tDendritePIC()).isEqualTo(10.0);
        assertThat(mn.gateL()).isEqualTo(antes);
    }

    /**
     * The activation potential of the slow potassium (issue #90): the default is the 55 mV the code
     * had, bit for bit, and a lower one opens the conductance behind the afterhyperpolarization at
     * lower potentials, so the same current gives fewer spikes.
     */
    @Test
    void aLowerActivationOfTheSlowPotassiumSlowsTheFiring() {
        assertThat(new ContinuousMotoneuronMembrane(settings(0)).slowPotassiumActivation())
                .isEqualTo(ContinuousMotoneuronMembrane.R_ALPHA_V).isEqualTo(55.0);

        java.util.List<double[]> asBuilt = spikesUnder(2.5);
        java.util.List<double[]> written = spikesUnder(2.5, 55.0);
        java.util.List<double[]> lower = spikesUnder(2.5, 35.0);

        assertThat(asBuilt.size()).isGreaterThan(3);
        assertThat(written.stream().map(x -> x[0]).toList()).isEqualTo(asBuilt.stream().map(x -> x[0]).toList());
        assertThat(lower.size()).isLessThan(asBuilt.size());
    }

    /** The spikes of a current step: the instants reported, and the lowest potential between two of them. */
    private static java.util.List<double[]> spikesUnder(double currentNa) {
        return spikesUnder(currentNa, Double.NaN);
    }

    /**
     * The same, with the activation potential of the slow potassium set to {@code activation} (mV);
     * not a number leaves the membrane as it is built.
     */
    private static java.util.List<double[]> spikesUnder(double currentNa, double activation) {
        ContinuousMotoneuronMembrane mn = excitavel();
        if (!Double.isNaN(activation)) {
            mn.setSlowPotassiumActivation(activation);
        }
        mn.setInjection(t -> currentNa, null);
        mn.reset();
        java.util.List<double[]> spikes = new java.util.ArrayList<>();
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 20_000; i++) {
            double t = i * STEP;
            mn.stepDendrite(t);
            if (mn.stepSoma(t)) {
                spikes.add(new double[] {mn.somaSpikeTime(), lowest});
                mn.fireSoma(mn.somaSpikeTime());
                lowest = Double.POSITIVE_INFINITY;
            }
            lowest = Math.min(lowest, mn.vs());
        }
        return spikes;
    }

    @Test
    void aSpikeIsAnActionPotential() {
        java.util.List<double[]> spikes = spikesUnder(2.5);

        assertThat(spikes).as("2.5 nA makes this membrane fire repetitively").hasSizeGreaterThan(20);
        for (int i = 1; i < spikes.size(); i++) {
            assertThat(spikes.get(i)[1])
                    .as("between two reported spikes the soma must have repolarised: a spike reported with the"
                            + " soma still up is a count of the refractory period, not an action potential")
                    .isLessThan(ContinuousMotoneuronMembrane.SPIKE_LEVEL / 2);
            assertThat(spikes.get(i)[0] - spikes.get(i - 1)[0])
                    .as("the interval between spikes respects the refractory period").isGreaterThanOrEqualTo(5.0);
        }
    }

    /**
     * Until engine {@code ap1} this membrane, held at 36 mV by 15 nA, reported 200 spikes per second:
     * the soma was above the threshold of the pulse model (30 mV here) and every refractory period
     * counted as a spike. It fires once, on the way up, and stays there.
     */
    @Test
    void aSomaHeldAboveThePulseThresholdDoesNotKeepFiring() {
        java.util.List<double[]> spikes = spikesUnder(15.0);

        assertThat(spikes).as("one action potential on the way up, and no spike from the plateau that follows:"
                + " more than one means the soma above a level is being counted as firing").hasSize(1);
    }

    @Test
    void theThresholdOfThePulseModelIsNotRead() {
        ContinuousMotoneuronMembrane low = excitavel();
        ContinuousMotoneuronMembrane high = excitavel();
        low.setThreshold(5);
        high.setThreshold(1000);
        low.setInjection(t -> 2.5, null);
        high.setInjection(t -> 2.5, null);
        low.reset();
        high.reset();
        int spikes = 0;
        for (int i = 0; i < 20_000; i++) {
            double t = i * STEP;
            low.stepDendrite(t);
            high.stepDendrite(t);
            boolean a = low.stepSoma(t);
            boolean b = high.stepSoma(t);
            assertThat(a).as("the action potential comes from the kinetics, whatever the threshold: the editor"
                    + " shows the field as without effect with this membrane").isEqualTo(b);
            if (a) {
                low.fireSoma(low.somaSpikeTime());
                high.fireSoma(high.somaSpikeTime());
                spikes++;
            }
        }
        assertThat(spikes).isPositive();
    }

    @Test
    void semCorrenteNaoDispara() {
        ContinuousMotoneuronMembrane mn = excitavel();
        mn.reset();
        for (int i = 0; i < 20_000; i++) {
            double t = i * STEP;
            mn.stepDendrite(t);
            assertThat(mn.stepSoma(t)).isFalse();
        }
    }

    @Test
    void oVtrapEContinuoNoLimite() {
        // x/(exp(x/y) − 1) tende a y·(1 − x/2y) quando x → 0
        double y = 4.0;
        double perto = ContinuousMotoneuronMembrane.vtrap(1e-7, y);
        double longe = ContinuousMotoneuronMembrane.vtrap(1e-5, y);
        assertThat(perto).isCloseTo(y, within(1e-5));
        assertThat(perto).isCloseTo(longe, within(1e-4));
        assertThat(ContinuousMotoneuronMembrane.vtrap(0, y)).isCloseTo(y, within(1e-12));
    }

    /** Membrana sem condutâncias ativas: só o que o teste ligar se move. */
    private static ContinuousMotoneuronMembrane passivo(double gammaCa) {
        ContinuousMotoneuronMembrane mn = new ContinuousMotoneuronMembrane(settings(gammaCa));
        mn.setCapacitanceSoma(1.0);
        mn.setGLeakSoma(0.1);
        mn.setCapacitanceDend(1.0);
        mn.setGLeakDend(0.05);
        mn.setGCoupling(0.2);
        mn.setThreshold(1000);
        mn.setThresholdCa(1000);
        return mn;
    }

    /** Membrana com condutâncias na ordem de grandeza de um motoneurônio do ReMoto. */
    private static ContinuousMotoneuronMembrane excitavel() {
        ContinuousMotoneuronMembrane mn = new ContinuousMotoneuronMembrane(settings(0.2));
        mn.setCapacitanceSoma(1.0);
        mn.setGLeakSoma(0.1);
        mn.setCapacitanceDend(1.0);
        mn.setGLeakDend(0.05);
        mn.setGCoupling(0.2);
        mn.setGNaBar(10.0);
        mn.setGNapBar(0.05);
        mn.setGKfBar(5.0);
        mn.setGKsBar(1.0);
        mn.setGCaLBar(0.1);
        mn.setThreshold(30);
        mn.setThresholdCa(1000);
        return mn;
    }
}
