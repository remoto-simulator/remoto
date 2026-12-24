package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The force that resists the compression of the thick filaments of the Hill muscle at short lengths
 * (scenario settings "hillCompression", engine {@code cmp1}, issue #209), against its source: the FPE2
 * of <i>Virtual Muscle</i>, c·(e^(k·(L − L₀)) − 1) with c = −0.020, k = −21 and L₀ = 0.70 for the slow
 * and the fast fibers of people (Cheng, Brown and Loeb, 2000, Table 1), times the activation.
 */
class HillCompressionTest {

    private static final double STEP = 0.05;
    private static final double OPTIMAL_LENGTH = 0.049;
    private static final double PENNATION = 28.3;
    private static final double SOL_LIMIT = Math.sin(Math.toRadians(PENNATION));
    private static final double[] SOURCE = {0.020, 21, 0.70};

    /** The formula of the source, worked out by hand at five lengths, over the maximal force. */
    private static final double[][] TABLE = {{0.68, -0.0104}, {0.65, -0.0372}, {0.60, -0.1433}, {0.55, -0.4467}, {0.50, -1.3137}};

    @Test
    void theForceIsThatOfTheSource() {
        HillMuscle muscle = active(SOURCE);
        double activation = muscle.activationNorm();
        assertThat(activation).as("the units are active").isGreaterThan(0.3);
        for (double[] row : TABLE) {
            muscle.calculateAcceleration(row[0] * OPTIMAL_LENGTH, 0);
            assertThat(muscle.forceCompression() / activation).as("at %s of the optimal length", row[0])
                    .isCloseTo(row[1], within(5e-5));
        }
        for (double length : new double[] {0.70, 0.71, 1, 1.3}) {
            muscle.calculateAcceleration(length * OPTIMAL_LENGTH, 0);
            assertThat(muscle.forceCompression()).as("none at %s of the optimal length", length).isZero();
        }
    }

    /** It takes part in the force of the muscle, against the active force, and in nothing else. */
    @Test
    void itPushesAgainstTheActiveForce() {
        HillMuscle with = active(SOURCE);
        HillMuscle without = active(null);
        for (double length : new double[] {0.52, 0.60, 0.68, 0.80, 1}) {
            with.calculateAcceleration(length * OPTIMAL_LENGTH, 0);
            without.calculateAcceleration(length * OPTIMAL_LENGTH, 0);
            assertThat(with.forceNorm()).as("at %s of the optimal length", length)
                    .isCloseTo(without.forceNorm() + with.forceCompression(), within(1e-15));
            assertThat(without.forceCompression()).isZero();
        }
    }

    /** With no activation there is none: in the source it is a part of the contractile element. */
    @Test
    void aMuscleAtRestHasNone() {
        HillMuscle muscle = new HillMuscle("SOL", new MotorUnit[0], parameters(), STEP, STEP, () -> 0);
        muscle.setCompression(SOURCE[0], SOURCE[1], SOURCE[2]);
        muscle.setInitialLengthNorm();
        muscle.step(0);
        muscle.calculateAcceleration(0.5 * OPTIMAL_LENGTH, 0);
        assertThat(muscle.forceCompression()).isZero();
    }

    /**
     * An active soleus with a slack tendon: without the force its fibers reach the length with no
     * pennation angle and the run stops (HillPennationLimitTest); with it they stop shortening where it
     * cancels the active force, 0.54 of the optimal length, and stay there. Half the step gives the same.
     */
    @Test
    void theFibersStopShorteningWhereItCancelsTheActiveForce() {
        double[] reached = new double[2];
        for (int half = 0; half < 2; half++) {
            double step = STEP / (1 + half);
            HillMuscle muscle = muscle(SOURCE, step);
            double shortest = 2;
            for (int i = 0; i * step < 2000; i++) {
                muscle.step(i * step);
                shortest = Math.min(shortest, muscle.lengthNorm());
            }
            assertThat(shortest).as("the shortest length").isGreaterThan(SOL_LIMIT + 0.03);
            double active = muscle.forceActiveSType() + muscle.forceActiveFType();
            assertThat(-muscle.forceCompression()).as("it cancels the active force").isCloseTo(active, within(0.01 * active));
            reached[half] = muscle.lengthNorm();
        }
        assertThat(reached[0]).isCloseTo(0.54, within(0.01));
        assertThat(reached[1]).as("half the step").isCloseTo(reached[0], within(1e-3));
    }

    // ------------------------------------------------------------------ support

    /** A soleus after 500 ms of activity at the optimal length or so, held by its tendon. */
    private static HillMuscle active(double[] compression) {
        double[] tendon = {0};
        HillMuscle muscle = new HillMuscle("SOL", units(), parameters(), STEP, STEP, () -> tendon[0]);
        if (compression != null) {
            muscle.setCompression(compression[0], compression[1], compression[2]);
        }
        muscle.setInitialLengthNorm();
        for (int i = 0; i < 10_000; i++) {
            muscle.step(i * STEP);
            tendon[0] = 2e5 * (0.97026 * OPTIMAL_LENGTH - muscle.length());
        }
        return muscle;
    }

    private static HillMuscle muscle(double[] compression, double step) {
        HillMuscle muscle = new HillMuscle("SOL", units(), parameters(), step, step, () -> 0);
        muscle.setCompression(compression[0], compression[1], compression[2]);
        muscle.setInitialLengthNorm();
        return muscle;
    }

    private static HillMuscle.Parameters parameters() {
        return new HillMuscle.Parameters(OPTIMAL_LENGTH, PENNATION, 0.28, 3586, 0.526, 0.005, 5);
    }

    /** An S unit and an FR unit that fire at 50 spikes/s from the first millisecond on. */
    private static MotorUnit[] units() {
        return new MotorUnit[] {unit(1, "S", 3, 100), unit(2, "FR", 10, 50)};
    }

    private static MotorUnit unit(int index, String type, double peak, double timeToPeak) {
        MotorUnit unit = new MotorUnit(index, type, "SOL-" + type + "-" + index, new MotorUnit.EndPlate() {
            public int size() {
                return 1000;
            }

            public double spike(int i) {
                return 1 + 20.0 * i;
            }
        });
        unit.setGpeak(peak);
        unit.setTpeak(timeToPeak);
        unit.setTwTet(2.5);
        unit.setB(1.5);
        return unit;
    }
}
