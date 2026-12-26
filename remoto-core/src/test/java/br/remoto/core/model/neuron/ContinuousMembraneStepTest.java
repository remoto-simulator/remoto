package br.remoto.core.model.neuron;

import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The step of the continuous membrane (engine {@code jst1}, issue #223). The potentials and the gates advance together, and an
 * action potential in parts of the step, so the default step gives the spikes of a fine one. While each variable waited for
 * the others, the unit below fired 154 times where a fine step gives 155, and the last spikes were 20 ms late. The unit is the
 * 401 of the soleus of {@code legacy-bistability}, the one in which that was largest.
 */
class ContinuousMembraneStepTest {

    private static final double DEFAULT_STEP = 0.05;
    private static final double FINE_STEP = 0.0025;
    private static final double DURATION_MS = 1000;

    @ParameterizedTest
    @ValueSource(doubles = {2, 4, 12})
    void underAConstantCurrentTheDefaultStepGivesTheSpikesOfAFineOne(double currentNa) {
        sameSpikes(spikes(DEFAULT_STEP, currentNa, 0), spikes(FINE_STEP, currentNa, 0), 0.05);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.6, 1.5})
    void underASynapticInputToo(double gmax) {
        sameSpikes(spikes(DEFAULT_STEP, 0, gmax), spikes(FINE_STEP, 0, gmax), 0.05);
    }

    /**
     * With the soma held at −13 mV the closing rate of the sodium gate is 30 per ms, and Runge-Kutta is unstable at a step above
     * 2.8 over the rate, 0.09 ms: taken in one part of 0.1 ms, the gate swung around 17 times its value.
     */
    @ParameterizedTest
    @ValueSource(doubles = {0.05, 0.1, 0.25, 0.5})
    void heldAtALowPotentialTheGatesRestAtTheirValueAtAnyStep(double step) {
        ContinuousMotoneuronMembrane fine = held(FINE_STEP);
        ContinuousMotoneuronMembrane mn = held(step);
        assertThat(fine.vs()).as("the soma is held low, above the lowest potential allowed").isBetween(-15.0, -12.0);
        assertThat(mn.vs()).as("the soma (mV)").isCloseTo(fine.vs(), within(1e-3));
        assertThat(mn.gateM() / fine.gateM()).as("the activation of the sodium over its value").isCloseTo(1, within(1e-3));
        assertThat(mn.gateP() / fine.gateP()).as("that of the persistent sodium").isCloseTo(1, within(1e-3));
    }

    /** The unit after 300 ms under a current that keeps it hyperpolarised. */
    private static ContinuousMotoneuronMembrane held(double step) {
        ContinuousMotoneuronMembrane mn = membrane(step);
        mn.setInjection(t -> -8, null);
        for (int i = 0; i * step < 300; i++) {
            mn.stepDendrite(i * step);
            assertThat(mn.stepSoma(i * step)).as("a spike at %.2f ms", i * step).isFalse();
        }
        return mn;
    }

    /** A coarser step is taken in parts of 0.05 ms or less, so it gives the spikes of a fine one too. */
    @ParameterizedTest
    @ValueSource(doubles = {0.1, 0.25, 0.5})
    void aCoarseStepGivesThemToo(double step) {
        sameSpikes(spikes(step, 12, 0), spikes(FINE_STEP, 12, 0), 0.05);
    }

    @Test
    void aTimeConstantOfTheCalciumGateTooShortForTheMethodIsRefused() {
        ContinuousMotoneuronMembrane mn = membrane(DEFAULT_STEP);
        for (double tau : new double[] {0, 0.01, -1, Double.NaN}) {
            assertThatThrownBy(() -> mn.setLTau(tau)).isInstanceOf(IllegalArgumentException.class);
        }
        mn.setLTau(0.02);
    }

    private static void sameSpikes(List<Double> found, List<Double> fine, double withinMs) {
        assertThat(fine).as("the unit fires").hasSizeGreaterThan(15);
        assertThat(found).as("as many spikes at the default step as at the fine one").hasSameSizeAs(fine);
        double largest = 0;
        for (int i = 0; i < fine.size(); i++) {
            largest = Math.max(largest, Math.abs(found.get(i) - fine.get(i)));
        }
        assertThat(largest).as("the largest difference between the instants of the two steps (ms)").isLessThan(withinMs);
    }

    /** The spikes under a current in the soma (nA) or under 100 regular axons on the dendrite, each with {@code gmax} (µS). */
    private static List<Double> spikes(double step, double currentNa, double gmax) {
        ContinuousMotoneuronMembrane mn = membrane(step);
        mn.setInjection(t -> currentNa, null);
        if (gmax > 0) {
            SynapseGroup excitation = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
            mn.setDendExcit(excitation);
            for (int axon = 0; axon < 100; axon++) {
                Synapse synapse = excitation.add("axon" + axon, gmax, 0, SynapticDynamics.NONE);
                double interval = 20 + 0.31 * axon;
                for (double t = 0.137 * axon; t < DURATION_MS; t += interval) {
                    excitation.receiveSpike(t, synapse);
                }
            }
        }
        List<Double> spikes = new ArrayList<>();
        long steps = Math.round(DURATION_MS / step);
        for (long i = 0; i < steps; i++) {
            double t = i * step;
            mn.stepDendrite(t);
            if (mn.stepSoma(t)) {
                mn.fireSoma(mn.somaSpikeTime());
                spikes.add(mn.somaSpikeTime());
            }
        }
        return spikes;
    }

    /** The unit 401 of the soleus of {@code legacy-bistability}, with {@code gammaCa} 0.3. */
    private static ContinuousMotoneuronMembrane membrane(double step) {
        ContinuousMotoneuronMembrane mn = new ContinuousMotoneuronMembrane(new MembraneSettings() {
            public double step() { return step; }
            public double stepByTwo() { return step / 2; }
            public double stepBySix() { return step / 6; }
            public double gammaCa() { return 0.3; }
            public double motoneuronSomaRefractoryPeriod() { return 5; }
        });
        mn.setCapacitanceSoma(0.20107765776);
        mn.setCapacitanceDend(10.0571871418);
        mn.setGLeakSoma(0.182808270524);
        mn.setGLeakDend(0.804724031613);
        mn.setGCoupling(0.980968034453);
        mn.setGNaBar(6.0323297328);
        mn.setGNapBar(0.107935534266);
        mn.setGKfBar(0.80431063104);
        mn.setGKsBar(4.45013294389);
        mn.setGCaLBar(0.336859126769);
        mn.reset();
        return mn;
    }
}
