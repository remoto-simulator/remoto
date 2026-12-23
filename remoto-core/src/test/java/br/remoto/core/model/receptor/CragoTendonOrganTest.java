package br.remoto.core.model.receptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The lumped Golgi tendon organ alone, against the solution of its equation (issue #196). */
class CragoTendonOrganTest {

    /** Rate of all the fibers in the steady state (Hz). */
    private static double steady(double force) {
        return 40 * 60 * Math.log(force / 4 + 1);
    }

    /**
     * The step response of (1.7 s² + 2.58 s + 0.4)/(s² + 2.2 s + 0.4), t in seconds: 1.7 at the step,
     * 1.329 at 0.5 s, 1.186 at 1 s, 1.049 at 5 s.
     */
    private static double stepResponse(double t) {
        return 1 + 17.0 / 30 * Math.exp(-2 * t) + 2.0 / 15 * Math.exp(-0.2 * t);
    }

    /** The largest error over 20 s after a step of force at 1 ms, as a fraction of the steady rate. */
    private static double largestError(double step) {
        CragoTendonOrgan organ = new CragoTendonOrgan(step, 1);
        int before = (int) Math.round(1 / step);
        for (int i = 0; i < before; i++) {
            organ.step(0);
            assertThat(organ.ibFiringRate()).isZero();
        }
        double error = 0;
        int steps = (int) Math.round(20_000 / step);
        for (int i = 0; i <= steps; i++) {
            organ.step(100);
            error = Math.max(error, Math.abs(organ.ibFiringRate() / steady(100) - stepResponse(i * step / 1000)));
        }
        return error;
    }

    @Test
    void stepOfForceFollowsTheAnalyticSolutionInSeconds() {
        double error = largestError(0.05);
        double half = largestError(0.025);
        assertThat(error).isLessThan(5e-5);
        assertThat(half).isCloseTo(error / 2, within(error * 0.01)); // the half step in which the force rises
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.05, 0.025, 0.0125})
    void steadyRateIsTheStaticCurveSharedByTheFibers(double step) {
        CragoTendonOrgan organ = new CragoTendonOrgan(step, 300);
        int steps = (int) Math.round(120_000 / step);
        for (int i = 0; i < steps; i++) {
            organ.step(12);
        }
        double expected = steady(12) / 300;
        assertThat(organ.ibFiringRate()).isCloseTo(expected, within(expected * 1e-10));
    }

    /** The second-order form of the original program, with the step in seconds. */
    @Test
    void theTwoAdaptationsAreTheFilterOfSecondOrder() {
        double h = 0.001; // s; at smaller steps the coefficients of this form lose the steady rate
        double den = 0.4 * h * h + 4.4 * h + 4;
        double a1 = (0.8 * h * h - 8) / den;
        double a2 = (0.4 * h * h - 4.4 * h + 4) / den;
        double b0 = (0.4 * h * h + 5.16 * h + 6.8) / den;
        double b1 = (0.8 * h * h - 13.6) / den;
        double b2 = (0.4 * h * h - 5.16 * h + 6.8) / den;
        // those that Williams and Constandinou (2014) print for 1 kHz
        assertThat(new double[] {b0, b1, b2, a1, a2})
                .containsExactly(new double[] {1.69942, -3.39626, 1.69684, -1.99780, 0.99780}, within(5e-6));

        CragoTendonOrgan organ = new CragoTendonOrgan(1, 1);
        organ.step(0);
        double x1 = 0;
        double x2 = 0;
        double y1 = 0;
        double y2 = 0;
        for (int i = 1; i < 10_000; i++) {
            double force = 100 + 60 * Math.sin(i * 0.003) + (i > 4000 ? 200 : 0);
            organ.step(force);
            double x = steady(force);
            double y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            assertThat(organ.ibFiringRate()).isCloseTo(y, within(1e-8 * steady(400)));
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
        }
    }

    @Test
    void firstCallDoesNotReadTheForce() {
        CragoTendonOrgan organ = new CragoTendonOrgan(0.05, 2);
        organ.step(12);
        assertThat(organ.ibFiringRate()).isZero();
        organ.step(12);
        assertThat(organ.ibFiringRate()).isCloseTo(1.7 * steady(12) / 2, within(0.1));
    }

    @Test
    void rateIsNeverNegativeAfterTheForceFalls() {
        CragoTendonOrgan organ = new CragoTendonOrgan(0.05, 1);
        for (int i = 0; i < 200_000; i++) {
            organ.step(400);
        }
        for (int i = 0; i < 20_000; i++) {
            organ.step(0);
            assertThat(organ.ibFiringRate()).isZero();
        }
        // one second later the filter still remembers the force: a new contraction starts lower
        organ.step(400);
        assertThat(organ.ibFiringRate()).isBetween(1.4 * steady(400), 1.6 * steady(400));
    }
}
