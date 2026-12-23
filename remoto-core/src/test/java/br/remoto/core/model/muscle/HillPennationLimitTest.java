package br.remoto.core.model.muscle;

import br.remoto.core.model.ModelStoppedException;
import org.junit.jupiter.api.Test;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.within;

/**
 * The Hill muscle stops where its pennation angle has no value (issue #198). The width of the muscle
 * is constant, so the angle is arcsin(sin α₀/l) and there is none under l = sin α₀; the original went
 * on, and from that step on the length, the force and the angle of the ankle were NaN to the end.
 */
class HillPennationLimitTest {

    private static final double STEP = 0.05;
    private static final HillMuscle.Parameters SOL =
            new HillMuscle.Parameters(0.049, 28.3, 0.28, 3586, 0.526, 0.005, 5);
    private static final double SOL_LIMIT = Math.sin(Math.toRadians(28.3));

    /**
     * An active soleus with a slack tendon, as after the fall of the body in the postural control:
     * nothing holds the fibers, and they shorten to the length with no pennation angle.
     */
    @Test
    void theSoleusStopsAtTheLengthWithNoPennationAngle() {
        HillMuscle muscle = new HillMuscle("SOL", units(), SOL, STEP, STEP, () -> 0);
        muscle.setInitialLengthNorm();
        double[] last = {0, 0};

        ModelStoppedException stop = catchThrowableOfType(ModelStoppedException.class, () -> {
            for (int i = 0; i < 40_000; i++) {
                last[0] = i * STEP;
                last[1] = muscle.lengthNorm();
                muscle.step(i * STEP);
                assertThat(muscle.length()).as("the length after %s ms", last[0]).isFinite();
                assertThat(muscle.force()).as("the force after %s ms", last[0]).isFinite();
                assertThat(muscle.pennationAngle()).as("the angle after %s ms", last[0]).isBetween(0.0, Math.PI / 2);
            }
        });

        assertThat(stop).as("the fibers reach the limit").isNotNull();
        Matcher m = Pattern.compile("model: the Hill muscle (\\S+) has no pennation angle at ([\\d.]+) ms: its fibers are "
                + "at ([\\d.]+) of the optimal length, and under ([\\d.]+) there is none")
                .matcher(stop.getMessage());
        assertThat(m.matches()).as(stop.getMessage()).isTrue();
        assertThat(m.group(1)).isEqualTo("SOL");
        assertThat(Double.parseDouble(m.group(2))).isCloseTo(last[0], within(1e-4)).isGreaterThan(0);
        assertThat(last[1]).as("the length that has no angle").isLessThan(SOL_LIMIT).isGreaterThan(SOL_LIMIT - 0.01);
        assertThat(Double.parseDouble(m.group(3))).isCloseTo(last[1], within(1e-6));
        assertThat(Double.parseDouble(m.group(4))).isEqualTo(0.474088)
                .isGreaterThan(Double.parseDouble(m.group(3)));
    }

    /** A length that is negative or NaN has no angle either, though the arcsine of some of them does. */
    @Test
    void aLengthThatIsNoLengthStopsToo() {
        for (double tendon : new double[] {Double.NaN, -1e9, 1e9}) {
            HillMuscle muscle = new HillMuscle("TA", new MotorUnit[0],
                    new HillMuscle.Parameters(0.068, 9.6, 0.241, 674, 0.153, 0.005, 5), STEP, STEP, () -> tendon);
            muscle.setInitialLengthNorm();
            if (tendon > 0) {
                // pulled by the tendon the fibers only lengthen, and the angle always has a value
                muscle.step(0);
                muscle.step(STEP);
                assertThat(muscle.pennationAngle()).isBetween(0.0, Math.PI / 2);
                continue;
            }
            ModelStoppedException stop = catchThrowableOfType(ModelStoppedException.class, () -> {
                for (int i = 0; i < 100; i++) {
                    muscle.step(i * STEP);
                }
            });
            assertThat(stop).as("a tendon of %s N", tendon).isNotNull()
                    .hasMessageStartingWith("model: the Hill muscle TA has no pennation angle at 0.05 ms: its fibers are at "
                            + (Double.isNaN(tendon) ? "NaN" : "-"));
        }
    }

    /** The angle is the arcsine of the original, down to the limit. */
    @Test
    void nothingChangesAboveTheLimit() {
        HillMuscle muscle = new HillMuscle("SOL", units(), SOL, STEP, STEP, () -> 0);
        muscle.setInitialLengthNorm();
        double sine = StrictMath.sin(28.3 * Math.PI / 180);
        for (int i = 0; muscle.lengthNorm() > SOL_LIMIT + 0.001; i++) {
            double before = muscle.lengthNorm();
            muscle.step(i * STEP);
            assertThat(muscle.pennationAngle()).isEqualTo(StrictMath.asin(sine / before));
        }
        assertThat(Math.toDegrees(muscle.pennationAngle())).as("close to 90 degrees").isGreaterThan(80);
    }

    /**
     * A muscle with no motor unit, as that of a nucleus with afferents alone, is passive: it divided
     * zero by zero, and every state was NaN from the first step.
     */
    @Test
    void aMuscleWithNoUnitIsPassive() {
        HillMuscle muscle = new HillMuscle("SOL", new MotorUnit[0], SOL, STEP, STEP, () -> 100);
        muscle.setInitialLengthNorm();
        for (int i = 0; i < 2000; i++) {
            muscle.step(i * STEP);
        }
        assertThat(muscle.activationNormSType()).isZero();
        assertThat(muscle.activationNormFType()).isZero();
        assertThat(muscle.activationNorm()).isZero();
        assertThat(muscle.lengthNorm()).as("pulled by the tendon").isGreaterThan(0.97026).isLessThan(1.5);
        assertThat(muscle.force()).isFinite();
    }

    @Test
    void theOtherStatesStopWithTheirNameAndInstant() {
        ModelStoppedException.requireFinite(-1e300, "force of the tendon", "MG", 1);
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            ModelStoppedException stop = catchThrowableOfType(ModelStoppedException.class,
                    () -> ModelStoppedException.requireFinite(bad, "force of the tendon", "MG", 2912.3500000000004));
            assertThat(stop).hasMessage("model: no finite value at 2912.35 ms: force of the tendon, MG");
        }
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
