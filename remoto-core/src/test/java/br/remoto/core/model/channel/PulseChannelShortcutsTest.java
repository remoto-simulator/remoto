package br.remoto.core.model.channel;

import br.remoto.core.model.Exponential;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * The channels leave out what they already know (issue #252): the exponential of a gate at 0, the
 * inactivation of a sodium channel that is closed, and an instant asked for twice. That must not change
 * one bit, because the references of every scenario stand on it. Here each channel runs side by side with
 * the plain formulas, computed whole at every call, as the engine did up to {@code hfv1}.
 */
class PulseChannelShortcutsTest {

    private static final double STEP = 0.05;
    private static final double PULSE = 0.6;

    /** The channel without shortcuts: one gate or, for the sodium, two. */
    private static final class Plain {
        final double gmax;
        final int exponent;             // 0 for the sodium
        final double[] alpha;
        final double[] beta;
        final double[] v0 = new double[2];
        final double[] gate = new double[2];
        boolean inPulse;
        boolean held;
        double t0;

        Plain(double gmax, int exponent, double[] alpha, double[] beta) {
            this.gmax = gmax;
            this.exponent = exponent;
            this.alpha = alpha;
            this.beta = beta;
        }

        double value(double t) {
            endPulse(t);
            return conductance(t);
        }

        void start(double t) {
            endPulse(t);
            conductance(StrictMath.max(t, t0));
            changeState(t);
        }

        void invert(double t) {
            changeState(t);
        }

        void hold(double t, boolean open) {
            if (open != inPulse) {
                conductance(StrictMath.max(t, t0));
                changeState(t);
            }
            held = open;
        }

        void reset() {
            inPulse = false;
            held = false;
            t0 = 0;
            v0[0] = 0;
            v0[1] = 0;
        }

        private void endPulse(double t) {
            if (inPulse && !held && t - t0 > PULSE) {
                double end = t0 + PULSE;
                conductance(StrictMath.max(end, t0));
                changeState(end);
            }
        }

        private void changeState(double t) {
            inPulse = !inPulse;
            t0 = t;
            v0[0] = gate[0];
            v0[1] = gate[1];
        }

        private double conductance(double t) {
            move(0, t, inPulse);
            if (exponent == 0) {
                move(1, t, !inPulse);
                return gmax * (gate[0] * gate[0] * gate[0]) * gate[1];
            }
            double square = gate[0] * gate[0];
            return gmax * (exponent == 1 ? gate[0] : exponent == 2 ? square : square * square);
        }

        private void move(int i, double t, boolean rising) {
            gate[i] = rising
                    ? 1 + (v0[i] - 1) * Exponential.exp(-alpha[i] * (t - t0))
                    : v0[i] * Exponential.exp(-beta[i] * (t - t0));
        }
    }

    private static PulseChannel channel(int exponent, double gmax, double[] alpha, double[] beta) {
        return switch (exponent) {
            case 0 -> new SodiumChannel(gmax, 120, PULSE, alpha[0], beta[0], alpha[1], beta[1]);
            case 1 -> GatedChannel.calcium(gmax, 140, PULSE, alpha[0], beta[0]);
            case 2 -> GatedChannel.slowPotassium(gmax, -10, PULSE, alpha[0], beta[0]);
            default -> GatedChannel.fastPotassium(gmax, -10, PULSE, alpha[0], beta[0]);
        };
    }

    /**
     * Driven as the soma drives them: three instants per step, the last one the start of the next step up to a
     * rounding, and spikes inside the step, known only at its end. Silences of up to 120 ms let the activation
     * of the sodium go down to 0 and come back; some spikes come during the pulse of the one before.
     */
    @Test
    void theSpikesOfAMotoneuronGiveTheBitsOfThePlainFormulas() {
        Random random = new Random(252);
        int closed = 0;
        int asked = 0;
        for (int exponent : new int[] {0, 1, 2, 4}) {
            for (int run = 0; run < 30; run++) {
                double[] alpha = {0.5 + 30 * random.nextDouble(), 0.1 + random.nextDouble()};
                double[] beta = {exponent == 0 ? 5 + 15 * random.nextDouble() : random.nextDouble(), 1 + 5 * random.nextDouble()};
                PulseChannel fast = channel(exponent, 3, alpha, beta);
                Plain plain = new Plain(3, exponent, alpha, beta);
                double next = 40 * random.nextDouble();
                for (int i = 0; i < 6000; i++) {
                    double t = STEP * i;
                    for (double at : new double[] {t, t + STEP / 2, t + STEP}) {
                        double expected = plain.value(at);
                        assertSame(exponent, at, fast.value(at), expected);
                        asked++;
                        closed += expected == 0 ? 1 : 0;
                    }
                    if (next <= t + STEP) {
                        fast.start(next);
                        plain.start(next);
                        next += random.nextInt(4) == 0 ? 0.7 * random.nextDouble() + STEP : 120 * random.nextDouble() + STEP;
                    }
                }
            }
        }
        // the test is worth something only if both sides of the shortcut were taken many times
        assertThat(closed).isBetween(asked / 20, asked * 19 / 20);
    }

    /** Every call in any order, on every channel, although the engine inverts and holds only the calcium. */
    @Test
    void anyOrderOfTheCallsGivesTheBitsOfThePlainFormulas() {
        Random random = new Random(1);
        for (int exponent : new int[] {0, 1, 2, 4}) {
            for (int run = 0; run < 200; run++) {
                double[] alpha = {30 * random.nextDouble(), random.nextInt(5) == 0 ? 0 : random.nextDouble()};
                double[] beta = {random.nextInt(5) == 0 ? 0 : 20 * random.nextDouble(), 5 * random.nextDouble()};
                PulseChannel fast = channel(exponent, 2, alpha, beta);
                Plain plain = new Plain(2, exponent, alpha, beta);
                double t = 0;
                for (int i = 0; i < 400; i++) {
                    t += random.nextInt(3) == 0 ? 0 : random.nextInt(20) == 0 ? 90 * random.nextDouble() : random.nextDouble();
                    switch (random.nextInt(12)) {
                        case 0 -> {
                            fast.start(t);
                            plain.start(t);
                        }
                        case 1 -> {
                            fast.invert(t);
                            plain.invert(t);
                        }
                        case 2 -> {
                            boolean open = random.nextBoolean();
                            fast.hold(t, open);
                            plain.hold(t, open);
                        }
                        case 3 -> {
                            if (random.nextInt(10) == 0) {
                                fast.reset();
                                plain.reset();
                                t = 0;
                            }
                        }
                        default -> assertSame(exponent, t, fast.value(t), plain.value(t));
                    }
                }
            }
        }
    }

    /** A channel at rest may be left out (issue #254): it gives 0, and goes on giving it until it opens. */
    @Test
    void aChannelIsAtRestOnlyWhileItIsClosedWithTheGatesAtZero() {
        for (int exponent : new int[] {0, 1, 2, 4}) {
            PulseChannel channel = channel(exponent, 3, new double[] {22, 0.5}, new double[] {13, 4});
            assertThat(channel.atRest()).as("before the first evaluation, which can find an impossible gmax").isFalse();
            assertThat(channel.value(0)).isZero();
            assertThat(channel.atRest()).isTrue();

            channel.start(1);
            assertThat(channel.value(1)).as("the gates only start to rise").isZero();
            assertThat(channel.atRest()).as("in the pulse, although the conductance is still 0").isFalse();
            channel.value(1 + PULSE / 2);
            assertThat(channel.atRest()).as("in the pulse").isFalse();
            channel.value(1 + 2 * PULSE);
            assertThat(channel.atRest()).as("while the gates decay").isFalse();

            double t = 2 + 2 * PULSE;
            // the power of a gate comes to 0 before the gate does, and there the channel is not at rest yet
            while (!channel.atRest() && t < 5000) {
                t += STEP;
                channel.value(t);
            }
            assertThat(channel.atRest()).as("the gates come to 0 in the end").isTrue();
            assertThat(channel.value(t + 100)).isZero();
        }
        PulseChannel impossible = channel(4, 5, new double[] {22}, new double[] {-1});
        impossible.value(0);
        assertThat(impossible.atRest()).as("the rate gives NaN in the end, and that must stop the run").isFalse();
    }

    /**
     * The plain formula of a gate with a negative rate ends in 0 times infinity, and the run stops there with an
     * error. A shortcut that gave 0 would let it go on to the end.
     */
    @Test
    void aChannelWithAnImpossibleRateStillStopsTheRun() {
        double[] good = {22, 0.5};
        double[] goodBeta = {13, 4};
        for (PulseChannel channel : new PulseChannel[] {
                channel(4, 5, good, new double[] {-1}),
                channel(4, 5, good, new double[] {Double.NaN}),
                channel(4, Double.NaN, good, goodBeta),
                channel(0, 5, good, new double[] {-1, 4}),
                channel(0, 5, new double[] {22, -0.5}, goodBeta),
                channel(0, Double.POSITIVE_INFINITY, good, goodBeta)}) {
            Throwable stop = catchThrowable(() -> {
                for (double t = 0; t < 3000; t += 1) {
                    channel.value(t);
                }
            });
            assertThat(stop).isInstanceOf(IllegalStateException.class).hasMessageStartingWith("NaN conductance in ");
        }
    }

    private static void assertSame(int exponent, double t, double value, double expected) {
        if (Double.doubleToRawLongBits(value) != Double.doubleToRawLongBits(expected)) {
            throw new AssertionError("the channel of exponent " + exponent + " (0: sodium) gives " + value + " at " + t
                    + " ms, and the plain formula " + expected + ": a shortcut changed the result, and with it every reference");
        }
    }
}
