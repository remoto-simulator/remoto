package br.remoto.core.model.synapse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A synapse of the original model, driven the way the neuron drives it: at the start, the middle and the end
 * of each integration step.
 *
 * <p>The kinetic scheme is Destexhe et al. (1994) with the aggregation of Lytton (1996): during
 * the transmitter pulse the bound fraction rises towards r∞ with time constant τon, and after it
 * decays with τoff. Both have closed forms, so the integrated conductance can be compared
 * against them point by point.
 */
class SynapseGroupTest {

    private static final double STEP = 0.05;      // ms
    private static final double ALPHA = 1.1;      // 1/(mM ms)
    private static final double BETA = 0.19;      // 1/ms
    private static final double TMAX = 1.0;       // mM
    private static final double PULSE = 1.0;      // ms (tpeak: duration of the transmitter pulse)
    private static final double GMAX_NS = 10.0;   // nS
    private static final double SPIKE_AT = 5.0;   // ms

    @Test
    void a_single_spike_rises_during_the_pulse_and_decays_after_it() {
        double[] g = simulate(40.0);

        double gMax = GMAX_NS / 1000.0;           // uS, as the model stores it
        double rInf = ALPHA * TMAX / (ALPHA * TMAX + BETA);
        double tauOn = 1.0 / (ALPHA * TMAX + BETA);
        double tauOff = 1.0 / BETA;
        double rEnd = rInf * (1 - Math.exp(-PULSE / tauOn));

        for (int n = 0; n < g.length; n++) {
            double t = n * STEP;
            double expected;
            if (t <= SPIKE_AT) {
                expected = 0;
            } else if (t <= SPIKE_AT + PULSE) {
                expected = gMax * rInf * (1 - Math.exp(-(t - SPIKE_AT) / tauOn));
            } else {
                expected = gMax * rEnd * Math.exp(-(t - SPIKE_AT - PULSE) / tauOff);
            }
            assertThat(g[n]).as("g(t = %.2f ms)", t).isCloseTo(expected, within(1e-12));
        }
    }

    @Test
    void theConductanceDoesNotDependOnTheInstantsAskedFor() {
        // issue #219: arrivals and ends of pulses off the grid, one of them during a pulse
        SynapticDynamics depressing = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 100, 20);
        double[] spikes = {5.013, 5.391, 5.427, 9.202, 9.733};
        SynapseGroup coarse = twoSynapses(depressing, spikes);
        SynapseGroup fine = twoSynapses(depressing, spikes);
        for (double t = 0; t < 12; t += 0.001) {
            fine.value(t);
        }
        for (double t = 0; t < 12; t += STEP) {
            coarse.value(t);
        }
        for (double t = 12; t < 30; t += 0.9) {
            assertThat(coarse.value(t)).as("at %s ms", t).isPositive().isCloseTo(fine.value(t), within(1e-14));
        }
    }

    @Test
    void aSpikeDuringThePulseMakesItLastAWholeDurationMore() {
        SynapseGroup group = new SynapseGroup(70, PULSE, TMAX, ALPHA, BETA, true);
        Synapse one = group.add("one", 0.01, 0, SynapticDynamics.NONE);
        Synapse other = group.add("other", 0.01, 0, SynapticDynamics.NONE);
        group.receiveSpike(5.0, one);
        group.receiveSpike(5.3, other);
        group.receiveSpike(5.6, one);

        // the pulse of the first goes to 6.6 ms, and does not hold that of the second, which ends at 6.3
        double rInf = ALPHA * TMAX / (ALPHA * TMAX + BETA);
        double tauOn = 1.0 / (ALPHA * TMAX + BETA);
        double first = rInf * (1 - Math.exp(-1.6 / tauOn)) * Math.exp(-BETA * 3.4);
        double second = rInf * (1 - Math.exp(-1.0 / tauOn)) * Math.exp(-BETA * 3.7);
        assertThat(group.value(10)).isCloseTo(0.01 * (first + second), within(1e-14));
    }

    @Test
    void theGroupIsTheSumOfItsSynapsesInAFastCommand() {
        // the axons of a motoneuron in the maximal contraction: Poisson trains of 300 spikes/s, in which one spike in
        // seventeen falls in the pulse of the one before. In the original each of those also held the end of the
        // pulses started after it, and the conductance came out 11% too high (section 8.2 of the model notes)
        int axons = 120;
        java.util.Random random = new java.util.Random(219);
        SynapseGroup group = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, true);
        Synapse[] synapses = new Synapse[axons];
        SynapseGroup[] alone = new SynapseGroup[axons];
        Synapse[] its = new Synapse[axons];
        for (int i = 0; i < axons; i++) {
            synapses[i] = group.add("axon " + i, 0.6, 0.3, SynapticDynamics.NONE);
            alone[i] = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, true);
            its[i] = alone[i].add("axon", 0.6, 0.3, SynapticDynamics.NONE);
        }
        for (int step = 0; step < 4000; step++) {
            double t = step * STEP;
            double sum = 0;
            for (int i = 0; i < axons; i++) {
                if (random.nextDouble() < 300 * STEP / 1000) {
                    group.receiveSpike(t, synapses[i]);
                    alone[i].receiveSpike(t, its[i]);
                }
                sum += alone[i].value(t);
            }
            assertThat(group.value(t)).as("at %s ms", t).isCloseTo(sum, within(1e-10));
        }
    }

    @Test
    void theSpikesStartInTheOrderOfTheirArrival() {
        // through 5 ms and through 0.3 ms: the second does not wait for the first (issue #172)
        SynapseGroup delays = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
        Synapse slow = delays.add("slow", 0.6, 5.0, SynapticDynamics.NONE);
        Synapse fast = delays.add("fast", 0.6, 0.3, SynapticDynamics.NONE);
        delays.receiveSpike(0.0, slow);
        delays.receiveSpike(1.0, fast);
        assertThat(delays.value(1.29)).isZero();
        double peak = delays.value(1.5);
        assertThat(peak).isPositive();
        assertThat(delays.value(4.99)).isLessThan(0.01 * peak);
        assertThat(delays.value(5.2)).isCloseTo(peak, within(0.01 * peak));

        // and through one delay the order in which the neurons of a step deliver them does not matter
        SynapseGroup forward = twoSynapses(SynapticDynamics.NONE, 1.01, 1.03, 1.04);
        SynapseGroup backward = twoSynapses(SynapticDynamics.NONE, 1.04, 1.03, 1.01);
        assertThat(backward.value(1.02)).isPositive();
        forward.value(1.02);
        for (double t = 1.05; t < 5; t += 0.3) {
            assertThat(backward.value(t)).isCloseTo(forward.value(t), within(1e-14));
        }
    }

    /** Spikes given in turns to two synapses of the same conductance and no delay. */
    private static SynapseGroup twoSynapses(SynapticDynamics dynamics, double... spikes) {
        SynapseGroup group = new SynapseGroup(70, PULSE, TMAX, ALPHA, BETA, true);
        Synapse[] synapses = {group.add("a", 0.01, 0, dynamics), group.add("b", 0.01, 0, dynamics)};
        for (int i = 0; i < spikes.length; i++) {
            group.receiveSpike(spikes[i], synapses[i % 2]);
        }
        return group;
    }

    @Test
    void the_conductance_does_not_stay_frozen_between_spikes() {
        double[] g = simulate(40.0);
        double peak = 0;
        for (double v : g) {
            peak = Math.max(peak, v);
        }
        double afterFiveTau = g[(int) Math.round((SPIKE_AT + PULSE + 5 / BETA) / STEP)];
        assertThat(peak).isPositive();
        assertThat(afterFiveTau).isLessThan(0.01 * peak);
    }

    @Test
    void comDepressaoOSegundoDisparoProximoAbreMenos() {
        SynapticDynamics depressing = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 100, 50);
        double[] g = simulate(60.0, depressing, SPIKE_AT, SPIKE_AT + 30);
        double first = max(g, SPIKE_AT, SPIKE_AT + 10);
        double second = max(g, SPIKE_AT + 30, SPIKE_AT + 40);

        // o primeiro disparo não tem anterior: a condutância é a máxima
        assertThat(first).isCloseTo(max(simulate(40.0), SPIKE_AT, SPIKE_AT + 10), within(1e-15));
        assertThat(second).isLessThan(0.8 * first);
    }

    @Test
    void theFastComponentMultipliesTheSlowOneAndRecoversOnItsOwn() {
        // issue #163: the slow pair of the calibrated clones and a fast one, two spikes 200 ms apart
        SynapticDynamics both = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 4500, 1.7, 300, 15);
        double[] g = simulate(240.0, both, SPIKE_AT, SPIKE_AT + 200);
        double first = max(g, SPIKE_AT, SPIKE_AT + 10);
        double second = max(g, SPIKE_AT + 200, SPIKE_AT + 210);

        double slow = 0.983 + (1 - 0.983) * (1 - Math.exp(-200.0 / 4500));
        double fast = 0.85 + (1 - 0.85) * (1 - Math.exp(-200.0 / 300));
        assertThat(first).isCloseTo(max(simulate(40.0), SPIKE_AT, SPIKE_AT + 10), within(1e-15));
        assertThat(second / first).isCloseTo(slow * fast, within(1e-9));
    }

    @Test
    void eachPulseTakesOutWhatItPutInWithTheFastComponent() {
        // three spikes: the end of each pulse removes the contribution its start added, so the
        // conductance never goes below zero and the third peak is the product of the two factors
        SynapticDynamics both = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 4500, 1.7, 300, 15);
        double[] g = simulate(460.0, both, SPIKE_AT, SPIKE_AT + 200, SPIKE_AT + 400);
        double first = max(g, SPIKE_AT, SPIKE_AT + 10);
        double third = max(g, SPIKE_AT + 400, SPIKE_AT + 410);
        double slow2 = 0.983 + (1 - 0.983) * (1 - Math.exp(-200.0 / 4500));
        double fast2 = 0.85 + (1 - 0.85) * (1 - Math.exp(-200.0 / 300));
        double slow3 = slow2 * 0.983 + (1 - slow2 * 0.983) * (1 - Math.exp(-200.0 / 4500));
        double fast3 = fast2 * 0.85 + (1 - fast2 * 0.85) * (1 - Math.exp(-200.0 / 300));

        assertThat(third / first).isCloseTo(slow3 * fast3, within(1e-9));
        for (int n = 0; n < g.length; n++) {
            assertThat(g[n]).as("g(t = %.2f ms)", n * STEP).isGreaterThanOrEqualTo(-1e-15);
        }
        double beforeThird = g[(int) Math.round((SPIKE_AT + 400) / STEP) - 1];
        assertThat(beforeThird).isLessThan(1e-6 * first);
    }

    @Test
    void withoutTheFastFractionTheSynapseIsTheSlowOneBitForBit() {
        SynapticDynamics slow = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 4500, 1.7);
        SynapticDynamics zero = new SynapticDynamics(SynapticDynamics.Kind.DEPRESSING, 4500, 1.7, 300, 0);
        assertThat(zero.fast()).isFalse();
        assertThat(simulate(240.0, zero, SPIKE_AT, SPIKE_AT + 20, SPIKE_AT + 200))
                .isEqualTo(simulate(240.0, slow, SPIKE_AT, SPIKE_AT + 20, SPIKE_AT + 200));
        // a facilitating synapse has no fast component
        assertThat(new SynapticDynamics(SynapticDynamics.Kind.FACILITATING, 100, 10, 300, 15).fast()).isFalse();
    }

    private static double max(double[] g, double from, double to) {
        double m = 0;
        for (int n = (int) Math.round(from / STEP); n < Math.round(to / STEP); n++) {
            m = Math.max(m, g[n]);
        }
        return m;
    }

    /** Conductance (uS) at the start of each step, one presynaptic spike at {@link #SPIKE_AT}. */
    static double[] simulate(double durationMs) {
        return simulate(durationMs, SynapticDynamics.NONE, SPIKE_AT);
    }

    static double[] simulate(double durationMs, SynapticDynamics dynamics, double... spikes) {
        SynapseGroup group = new SynapseGroup(70, PULSE, TMAX, ALPHA, BETA, true);
        Synapse pre = group.add("pre", GMAX_NS / 1000.0, 0, dynamics);
        for (double spike : spikes) {
            group.receiveSpike(spike, pre);
        }

        int steps = (int) Math.round(durationMs / STEP);
        double[] g = new double[steps];
        for (int n = 0; n < steps; n++) {
            double t = n * STEP;
            g[n] = group.value(t);
            group.value(t + STEP / 2);
            group.value(t + STEP);
        }
        return g;
    }
}
