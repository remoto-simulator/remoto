package br.remoto.core.model.neuron;

import br.remoto.core.model.neuron.AxonNode.Kind;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The temperature of the limb (issue #124): the velocities by the skin temperature and the node of
 * Ranvier by the Q10 of its kinetics and conductances.
 */
class TemperatureTest {

    private static final double STEP = 0.01;
    private static final double THRESHOLD = 10; // mA, of a 1 ms pulse at 36 °C

    @Test
    void theVelocityChangesByTheAmountPerDegreeOfSkin() {
        // Halar et al. (1980): 1.1 m/s per °C in the tibial motor, 1.7 in the sural sensory, from 32 °C
        assertThat(Temperature.velocity(50, 32, true)).isEqualTo(50);
        assertThat(Temperature.velocity(50, 28, true)).isCloseTo(45.6, within(1e-12));
        assertThat(Temperature.velocity(65, 36, false)).isCloseTo(71.8, within(1e-12));
        assertThat(Temperature.velocity(0, 40, true)).isZero(); // a blocked axon stays blocked
        assertThat(Temperature.velocity(5, 15, false)).isZero(); // and a velocity cannot cross zero
    }

    @Test
    void temperaturesOutOfTheRangeAreRefused() {
        assertThat(Temperature.check("t", 15)).isEqualTo(15);
        assertThat(Temperature.check("t", 45)).isEqualTo(45);
        for (double t : new double[] {14.9, 45.1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThatThrownBy(() -> Temperature.check("t", t)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("t must be a temperature from 15 to 45 °C");
            assertThatThrownBy(() -> new AxonNode(Kind.MOTOR, STEP, THRESHOLD, t))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** At 36 °C the node is the node without a temperature, bit for bit, through spikes and recovery. */
    @Test
    void atTheReferenceItIsTheNodeOfBefore() {
        for (Kind kind : Kind.values()) {
            AxonNode before = new AxonNode(kind, STEP, THRESHOLD);
            AxonNode at36 = new AxonNode(kind, STEP, THRESHOLD, 36);
            for (int i = 0; i < 20_000; i++) { // 200 ms: a train of 1 ms pulses at 1.5 thresholds, 50 Hz
                double stimulus = i % 2000 < 100 ? 1.5 * THRESHOLD : 0;
                assertThat(at36.step(stimulus)).isEqualTo(before.step(stimulus));
                assertThat(at36.potential()).as("%s at %d", kind, i).isEqualTo(before.potential());
                assertThat(at36.internodePotential()).isEqualTo(before.internodePotential());
            }
            assertThat(at36.temperature()).isEqualTo(36);
        }
    }

    /** The pumps hold the resting potentials of the article at any temperature. */
    @Test
    void theNodeRestsWhereItRestedAt36() {
        for (double t : new double[] {20, 30, 42}) {
            AxonNode motor = new AxonNode(Kind.MOTOR, STEP, THRESHOLD, t);
            AxonNode sensory = new AxonNode(Kind.SENSORY, STEP, THRESHOLD, t);
            for (int i = 0; i < 1000; i++) {
                motor.step(i < 100 ? 2 * THRESHOLD : 0);
                sensory.step(i < 100 ? 2 * THRESHOLD : 0);
            }
            for (int i = 0; i < 200_000; i++) { // 2 s to recover
                motor.step(0);
                sensory.step(0);
            }
            assertThat(motor.potential()).as("motor at %s °C", t).isCloseTo(-84.4, within(1e-3));
            assertThat(sensory.potential()).as("sensory at %s °C", t).isCloseTo(-80.3, within(1e-3));
        }
    }

    /**
     * Cold slows the node and heat quickens it, as in human axons (Kiernan, Cikurel and Bostock 2001,
     * Brain 124:816-825: the refractory period lengthens on cooling): the action potential lasts
     * longer and the refractory period is longer at 30 °C than at 36 °C, and shorter at 42 °C.
     */
    @Test
    void coldSlowsTheNodeAndHeatQuickensIt() {
        double[] temperatures = {30, 36, 42};
        double[] duration = new double[3];
        double[] refractory = new double[3];
        for (int i = 0; i < 3; i++) {
            duration[i] = spikeDuration(temperatures[i]);
            refractory[i] = refractoryPeriod(temperatures[i]);
        }
        System.out.printf("node at 30/36/42 °C: spike above -60 mV %.3f/%.3f/%.3f ms, refractory %.2f/%.2f/%.2f ms,"
                + " threshold of 1 ms %.3f/%.3f/%.3f mA%n", duration[0], duration[1], duration[2],
                refractory[0], refractory[1], refractory[2], threshold(30, 100), threshold(36, 100), threshold(42, 100));
        assertThat(duration[0]).isGreaterThan(duration[1]);
        assertThat(duration[1]).isGreaterThan(duration[2]);
        assertThat(refractory[0]).isGreaterThan(refractory[1]);
        assertThat(refractory[1]).isGreaterThan(refractory[2]);
    }

    /** The threshold of the configuration is that of 36 °C; at another temperature it moves. */
    @Test
    void theThresholdOfTheConfigurationIsThatOf36() {
        assertThat(threshold(36, 100)).isCloseTo(THRESHOLD, within(THRESHOLD * 0.01));
        assertThat(Math.abs(threshold(30, 100) - THRESHOLD)).isGreaterThan(THRESHOLD * 0.01);
        assertThat(Math.abs(threshold(42, 100) - THRESHOLD)).isGreaterThan(THRESHOLD * 0.01);
    }

    /** How long (ms) the node stays above -60 mV in the spike of a 0.1 ms pulse at twice the threshold. */
    private static double spikeDuration(double celsius) {
        AxonNode node = new AxonNode(Kind.MOTOR, STEP, THRESHOLD, celsius);
        double strong = 2 * threshold(celsius, 10);
        int above = 0;
        for (int i = 0; i < 1000; i++) {
            node.step(i < 10 ? strong : 0);
            if (node.potential() > -60) {
                above++;
            }
        }
        return above * STEP;
    }

    /** The shortest interval (ms) at which a second 0.1 ms pulse at twice the threshold fires again. */
    private static double refractoryPeriod(double celsius) {
        double strong = 2 * threshold(celsius, 10);
        for (int gap = 10; gap < 2000; gap++) {
            AxonNode node = new AxonNode(Kind.MOTOR, STEP, THRESHOLD, celsius);
            int spikes = 0;
            for (int i = 0; i < gap + 500; i++) {
                boolean on = i < 10 || (i >= gap && i < gap + 10);
                if (node.step(on ? strong : 0)) {
                    spikes++;
                }
            }
            if (spikes == 2) {
                return gap * STEP;
            }
        }
        throw new AssertionError("no second spike in 20 ms");
    }

    /** The smallest intensity (mA) of a pulse of {@code steps} steps that makes the node fire. */
    private static double threshold(double celsius, int steps) {
        double lo = 0;
        double hi = 1000;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            AxonNode node = new AxonNode(Kind.MOTOR, STEP, THRESHOLD, celsius);
            boolean fired = false;
            for (int j = 0; j < steps + 500 && !fired; j++) {
                fired = node.step(j < steps ? mid : 0);
            }
            if (fired) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        return hi;
    }
}
