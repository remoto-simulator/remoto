package br.remoto.core.model.synapse;

import br.remoto.core.model.Exponential;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The group keeps the instant of its next event and looks at its queues only then (issue #252). That must not
 * change one bit. Here it runs side by side with a group that looks at everything it received at every call, with
 * the arithmetic written again from the equations of the class.
 */
class SynapseGroupShortcutsTest {

    private static final double STEP = 0.05;
    private static final double PULSE = 0.2;
    private static final double ALPHA = 0.5;
    private static final double BETA = 2.5;

    /** The group without shortcuts, for synapses without dynamics. */
    private static final class Plain {
        static final double R_INF = ALPHA / (ALPHA + BETA);
        static final double TAU_ON = 1.0 / (ALPHA + BETA);
        static final double TAU_OFF = 1.0 / BETA;
        static final double EXP_FINISH = Exponential.exp(-PULSE / TAU_ON);

        final double[] gmax;
        final double[] ri;
        final double[] last;
        final double[] end;
        final boolean[] on;
        final List<double[]> received = new ArrayList<>();      // instant, order, synapse
        final List<Integer> pulsing = new ArrayList<>();
        double total;
        int order;
        double non;
        double sumOn;
        double sumOff;
        double ron;
        double roff;
        double t0;

        Plain(double[] gmax) {
            this.gmax = gmax;
            for (double g : gmax) {
                total += g;
            }
            ri = new double[gmax.length];
            last = new double[gmax.length];
            end = new double[gmax.length];
            on = new boolean[gmax.length];
        }

        void receive(double arrival, int synapse) {
            received.add(new double[] {arrival, order++, synapse});
        }

        double value(double t) {
            while (true) {
                double[] spike = received.stream()
                        .min(Comparator.<double[]>comparingDouble(r -> r[0]).thenComparingDouble(r -> r[1])).orElse(null);
                double arrival = spike == null ? Double.POSITIVE_INFINITY : spike[0];
                double finish = pulsing.isEmpty() ? Double.POSITIVE_INFINITY : end[pulsing.get(0)];
                if (arrival > t && finish > t) {
                    break;
                }
                if (arrival <= finish) {
                    received.remove(spike);
                    start(StrictMath.max(arrival, t0), (int) spike[2]);
                } else {
                    stop(finish, pulsing.remove(0));
                }
            }
            sums(t);
            return total * (sumOn + sumOff);
        }

        private void start(double t, int i) {
            if (on[i]) {
                pulsing.remove(Integer.valueOf(i));
                ri[i] = R_INF + (ri[i] - R_INF) * Exponential.exp(-(t - last[i]) / TAU_ON);
            } else {
                double share = gmax[i] / total;
                ri[i] = ri[i] * Exponential.exp(-(t - last[i] - PULSE) / TAU_OFF);
                sums(t);
                sumOn += ri[i] * share;
                sumOff -= ri[i] * share;
                restart(t);
                non += share;
                on[i] = true;
            }
            last[i] = t;
            end[i] = t + PULSE;
            pulsing.add(i);
        }

        private void stop(double t, int i) {
            double share = gmax[i] / total;
            ri[i] = R_INF + (ri[i] - R_INF) * EXP_FINISH;
            on[i] = false;
            sums(t);
            sumOn -= ri[i] * share;
            sumOff += ri[i] * share;
            restart(t);
            non -= share;
        }

        private void sums(double t) {
            sumOn = non * R_INF + (ron - non * R_INF) * Exponential.exp(-(t - t0) / TAU_ON);
            sumOff = roff * Exponential.exp(-(t - t0) / TAU_OFF);
        }

        private void restart(double t) {
            ron = sumOn;
            roff = sumOff;
            t0 = t;
        }
    }

    /**
     * Three instants per step, and spikes that arrive on the grid and off it, several at the same instant, during
     * the pulse of the same synapse and, through a delay shorter than the step, before an instant already computed.
     */
    @Test
    void theSpikesReceivedGiveTheBitsOfAGroupThatLooksAtEverything() {
        Random random = new Random(252);
        int events = 0;
        for (int run = 0; run < 40; run++) {
            int n = 1 + random.nextInt(12);
            double rate = (run % 4 + 1) * 0.02;       // the chance of a spike of each synapse in a step
            double[] gmax = new double[n];
            double[] delay = new double[n];
            SynapseGroup group = new SynapseGroup(70, PULSE, 1, ALPHA, BETA, false);
            Synapse[] synapses = new Synapse[n];
            for (int i = 0; i < n; i++) {
                gmax[i] = 0.01 + random.nextDouble();
                delay[i] = i % 5 == 4 ? 0.01 : i % 2 == 0 ? 1 : 0.2 + 3 * random.nextDouble();
                synapses[i] = group.add("s" + i, gmax[i], delay[i], SynapticDynamics.NONE);
            }
            Plain plain = new Plain(gmax);
            for (int step = 0; step < 1500; step++) {
                double t = STEP * step;
                for (double at : new double[] {t, t + STEP / 2, t + STEP}) {
                    double value = group.value(at);
                    double expected = plain.value(at);
                    if (Double.doubleToRawLongBits(value) != Double.doubleToRawLongBits(expected)) {
                        throw new AssertionError("run " + run + ": the group gives " + value + " at " + at + " ms, and one that "
                                + "looks at every spike " + expected + ": a shortcut changed the result, and with it every reference");
                    }
                }
                for (int i = 0; i < n; i++) {
                    if (random.nextDouble() < rate) {
                        group.receiveSpike(t, synapses[i]);
                        plain.receive(t + delay[i], i);
                        events++;
                    }
                }
            }
        }
        assertThat(events).as("spikes received in the test").isGreaterThan(5000);
    }

    /** A run after another starts with nothing due, whatever the last one left waiting. */
    @Test
    void aGroupThatWasResetIsLikeANewOne() {
        SynapseGroup used = new SynapseGroup(70, PULSE, 1, ALPHA, BETA, false);
        Synapse a = used.add("a", 1, 1, SynapticDynamics.NONE);
        used.receiveSpike(0, a);
        used.value(1.1);
        used.receiveSpike(1.1, a);
        used.reset();
        SynapseGroup fresh = new SynapseGroup(70, PULSE, 1, ALPHA, BETA, false);
        Synapse b = fresh.add("a", 1, 1, SynapticDynamics.NONE);
        used.receiveSpike(3, a);
        fresh.receiveSpike(3, b);
        for (int i = 0; i < 400; i++) {
            assertThat(used.value(STEP * i)).as("at %s ms", STEP * i).isEqualTo(fresh.value(STEP * i));
        }
    }
}
