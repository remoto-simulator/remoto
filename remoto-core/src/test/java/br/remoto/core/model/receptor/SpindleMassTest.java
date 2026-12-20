package br.remoto.core.model.receptor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The spindle of Mileusnic et al. (2006) without the mass of its intrafusal fibers (scenario setting
 * "spindleMass", issue #154): its tension solves equation 3 of the source with M = 0, at any step,
 * and the mass matters only where the muscle accelerates.
 */
class SpindleMassTest {

    /** The constants of the source: bag1 without fusimotor drive. */
    private static final double K_SR = 10.4649;
    private static final double K_PR = 0.15;
    private static final double BETA = 0.0605;

    @Test
    void theTensionSolvesTheEquationOfTheSourceWithoutTheMass() {
        double step = 0.01;
        MileusnicSpindle spindle = spindle(step, MileusnicSpindle.Mass.NONE);
        double before = 0;
        for (int i = 0; i * step < 400; i++) {
            Stretch s = Stretch.at(i * step);
            spindle.step(i * step, s.length, s.velocity, s.acceleration);
            double tension = spindle.fiberTensions()[0];
            if (i * step > 1) {
                double velocity = s.velocity * 1000 - (tension - before) / (step / 1000) / K_SR;
                double polar = s.length - 0.04 - tension / K_SR;
                double expected = (velocity >= 0 ? 1 : 0.42) * BETA * Math.signum(velocity)
                        * Math.pow(Math.abs(velocity), 0.3) * Math.abs(polar - 0.46) + K_PR * (polar - 0.76);
                assertThat(tension).as("%s ms", i * step).isCloseTo(expected, within(2e-5));
            }
            before = tension;
        }
    }

    @Test
    void theStepOfTheRunsIsEnough() {
        double[] coarse = ia(0.05, MileusnicSpindle.Mass.NONE);
        double[] fine = ia(0.0125, MileusnicSpindle.Mass.NONE);
        for (int ms = 1; ms < 400; ms++) {
            assertThat(coarse[ms]).as("%d ms", ms).isCloseTo(fine[ms], within(0.5));
        }
    }

    @Test
    void theMassRaisesTheResponseToAFastStretchAndNotTheRateOfASteadyOne() {
        double[] with = ia(0.05, MileusnicSpindle.Mass.ORIGINAL);
        double[] without = ia(0.05, MileusnicSpindle.Mass.NONE);
        // 2 L0/s reached in 15 ms, as the soleus in the ramps of van 't Veld et al. (2021b)
        assertThat(max(with, 200, 230) - with[199]).isGreaterThan(1.4 * (max(without, 200, 230) - without[199]));
        // the end of the hold at 1.02 L0, 170 ms after the ramp
        assertThat(with[399]).isCloseTo(without[399], within(3.0));
    }

    @Test
    void withoutTheChoiceTheMassIsTheSources() {
        double[] chosen = ia(0.05, MileusnicSpindle.Mass.ORIGINAL);
        double[] untouched = ia(0.05, null);
        assertThat(untouched).isEqualTo(chosen);
    }

    /** At 0.96 L0 up to 200 ms, then a stretch that accelerates to 2 L0/s in 15 ms, stops in 15 and holds. */
    private record Stretch(double length, double velocity, double acceleration) {
        static Stretch at(double t) {
            double top = 2.0 / 1000; // L0/ms
            double a = top / 15;
            double s = t - 200;
            if (s <= 0) {
                return new Stretch(0.96, 0, 0);
            }
            if (s <= 15) {
                return new Stretch(0.96 + a * s * s / 2, a * s, a);
            }
            if (s <= 30) {
                return new Stretch(0.96 + top * 15 - a * (30 - s) * (30 - s) / 2, a * (30 - s), -a);
            }
            return new Stretch(0.96 + top * 15, 0, 0);
        }
    }

    private static MileusnicSpindle spindle(double step, MileusnicSpindle.Mass mass) {
        MileusnicSpindle spindle = new MileusnicSpindle("SOL", step, 0, 0, 7000, 3800, 3000);
        if (mass != null) {
            spindle.setMass(mass);
        }
        return spindle;
    }

    /** The Ia rate at every whole millisecond of the stretch. */
    private static double[] ia(double step, MileusnicSpindle.Mass mass) {
        MileusnicSpindle spindle = spindle(step, mass);
        double[] out = new double[400];
        int perMs = (int) Math.round(1 / step);
        for (int i = 0; i < 400 * perMs; i++) {
            Stretch s = Stretch.at(i * step);
            spindle.step(i * step, s.length, s.velocity, s.acceleration);
            if (i % perMs == 0) {
                out[i / perMs] = spindle.iaFiringRate();
            }
        }
        return out;
    }

    private static double max(double[] x, int from, int to) {
        double max = 0;
        for (int i = from; i < to; i++) {
            max = Math.max(max, x[i]);
        }
        return max;
    }
}
