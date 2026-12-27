package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The short-range stiffness of the Hill muscle (scenario settings "hillShortRangeStiffness", engine
 * {@code srs1}, issue #144), on the soleus of configuration 24 with its tendon and the length of the
 * musculotendon imposed: a force in parallel with the active element, γ times the active force at
 * this length times the stretch from a reference length, none in shortening and constant past the
 * critical stretch, the reference following the fiber with a time constant, never above it and never
 * more than the critical stretch below it. Without it the muscle is that of the original, bit for
 * bit.
 */
class HillShortRangeStiffnessTest {

    private static final HillMuscle.Parameters SOL =
            new HillMuscle.Parameters(0.049, 28.3, 0.28, 3586, 0.526, 0.005, 5);
    private static final double STEP = 0.05;
    private static final double GAMMA = 280;
    private static final double CRITICAL = 0.0057;
    /** A time constant long enough that the reference length does not relax in the test (ms). */
    private static final double NO_RELAXATION = 1e12;
    /** The length of the musculotendon held before the stretch (m): the fiber near 1.04 l_opt. */
    private static final double MTU = 0.3229;
    /** The stretch starts at 1000 ms, after the muscle settles, and lasts 5 ms. */
    private static final double START = 1000;
    private static final double RAMP = 5;

    /** Without the option, or with gamma 0, the muscle is that of the original. */
    @Test
    void offByDefaultAndWithGammaZero() {
        Run without = run(null, 0.1e-3, 1200);
        Run zero = run(new double[] {0, CRITICAL, 100}, 0.1e-3, 1200);
        assertThat(zero.force).as("gamma 0 is the original, bit for bit").isEqualTo(without.force);
        assertThat(zero.tendon).isEqualTo(without.tendon);
        HillMuscle muscle = muscle(null, new Tendon[1]);
        assertThat(muscle.shortRangeGamma()).isZero();
        assertThat(muscle.forceShortRange()).isZero();
        assertThat(muscle.shortRangeReferenceLength()).isNaN();
    }

    /**
     * At every step the force is γ times the active force at this length, with no force–velocity,
     * times the stretch from the reference length, which stays between 0 and the critical stretch;
     * a stretch of 1 mm of the musculotendon in 5 ms goes past it.
     */
    @Test
    void theForceIsGammaTimesTheActiveForceTimesTheStretch() {
        Tendon[] tendon = new Tendon[1];
        HillMuscle muscle = muscle(new double[] {GAMMA, CRITICAL, 100}, tendon);
        int stretched = 0;
        int atTheLimit = 0;
        for (int i = 0; i * STEP <= 1500; i++) {
            double t = i * STEP;
            muscle.step(t);
            tendon[0].step(t, mtu(t, 1e-3), muscle.length(), muscle.pennationAngle());
            double stretch = muscle.lengthNorm() - muscle.shortRangeReferenceLength() / SOL.optimalLength();
            assertThat(stretch).as("between 0 and the critical stretch at %s ms", t)
                    .isBetween(-1e-12, CRITICAL + 1e-12);
            double active = muscle.activationNormSType() * HillMuscle.forceLengthS(muscle.lengthNorm())
                    + muscle.activationNormFType() * HillMuscle.forceLengthF(muscle.lengthNorm());
            assertThat(muscle.forceShortRange()).as("at %s ms", t)
                    .isCloseTo(GAMMA * active * Math.max(0, Math.min(CRITICAL, stretch)), within(1e-12));
            if (stretch > 1e-4) {
                stretched++;
            }
            if (Math.abs(stretch - CRITICAL) < 1e-12) {
                atTheLimit++;
            }
        }
        assertThat(stretched).as("the steps with a stretch").isGreaterThan(100);
        assertThat(atTheLimit).as("the steps at the critical stretch").isGreaterThan(0);
    }

    /**
     * The rise of the tendon force over a stretch of 0.1 mm of the musculotendon in 5 ms, at the end
     * of the stretch, 100 ms later and 500 ms later: without the option, the force–velocity relation at
     * the end, and the static stiffness of the force–length relation, the parallel element and the
     * tendon at 500 ms; with it, the short-range stiffness on top, which a reference that does not relax
     * keeps and a time constant of 100 ms lets go of in part.
     *
     * <p>Since the engine {@code hfv1} (issue #240) the fiber that the tendon pulls after the stretch
     * lengthens on the formula of the lengthening, whose slope at 0 is twice that of the shortening. Without
     * the option the force then takes about twice as long to relax: 100 ms later it is at 17.30 N/mm, where
     * it was at 5.62, and the static 4.32 N/mm comes by 500 ms in both.
     */
    @Test
    void theRiseOfTheTendonForceOverASmallFastStretch() {
        double stretch = 0.1e-3;
        double[] without = rise(null, stretch);
        double[] with = rise(new double[] {GAMMA, CRITICAL, NO_RELAXATION}, stretch);
        double[] relaxing = rise(new double[] {GAMMA, CRITICAL, 100}, stretch);
        System.out.printf(Locale.ROOT, "rise of the tendon force over 0.1 mm in 5 ms (N/mm), at the end, 100 ms and 500 ms later:"
                + " without %.2f %.2f %.2f, with %.2f %.2f %.2f, with tau 100 ms %.2f %.2f %.2f%n",
                without[0], without[1], without[2], with[0], with[1], with[2], relaxing[0], relaxing[1], relaxing[2]);

        assertThat(without[2]).as("without, the static stiffness in series with the tendon").isCloseTo(4.32, within(0.05));
        assertThat(without[1]).as("without, 100 ms later the force is still relaxing").isCloseTo(17.30, within(0.2));
        assertThat(with[1]).as("with, held: the short-range stiffness in series with the tendon").isCloseTo(98.92, within(1.0));
        assertThat(with[2]).as("with, still held 500 ms later").isCloseTo(98.82, within(1.0));
        assertThat(relaxing[1]).as("with a time constant of 100 ms, in part let go").isCloseTo(88.62, within(0.9));
        assertThat(without[0]).as("at the end of the stretch, without").isCloseTo(108.44, within(1.0));
        assertThat(with[0]).as("at the end of the stretch, with").isCloseTo(109.45, within(1.0));
        assertThat(relaxing[1]).isBetween(without[1], with[1]);
    }

    /** The state before the stretch, the same with the option and without it: about 5% of activation. */
    @Test
    void theStateBeforeTheStretch() {
        Tendon[] tendon = new Tendon[1];
        HillMuscle muscle = muscle(null, tendon);
        for (int i = 0; i * STEP < START; i++) {
            double t = i * STEP;
            muscle.step(t);
            tendon[0].step(t, mtu(t, 0), muscle.length(), muscle.pennationAngle());
        }
        double active = muscle.activationNormSType() * HillMuscle.forceLengthS(muscle.lengthNorm()) * SOL.maximumMuscleForce();
        System.out.printf(Locale.ROOT, "before the stretch: tendon force %.1f N, fiber %.4f l_opt, activation %.4f, active force %.1f N%n",
                tendon[0].force(), muscle.lengthNorm(), muscle.activationNormSType(), active);
        assertThat(muscle.activationNormSType()).isBetween(0.03, 0.08);
        assertThat(muscle.lengthNorm()).isBetween(1.0, 1.08);
    }

    // ------------------------------------------------------------------ support

    /** The rise of the tendon force at the end of the stretch, 100 ms and 500 ms later, over the stretch (N/mm). */
    private static double[] rise(double[] srs, double stretch) {
        Run still = run(srs, 0, START + RAMP + 500);
        Run moved = run(srs, stretch, START + RAMP + 500);
        int end = (int) Math.round((START + RAMP) / STEP);
        int later = (int) Math.round((START + RAMP + 100) / STEP);
        int last = moved.tendon.length - 1;
        return new double[] {(moved.tendon[end] - still.tendon[end]) / (stretch * 1000),
                (moved.tendon[later] - still.tendon[later]) / (stretch * 1000),
                (moved.tendon[last] - still.tendon[last]) / (stretch * 1000)};
    }

    private record Run(double[] force, double[] tendon) {
    }

    private static Run run(double[] srs, double stretch, double durationMs) {
        Tendon[] tendon = new Tendon[1];
        HillMuscle muscle = muscle(srs, tendon);
        int n = (int) Math.round(durationMs / STEP) + 1;
        double[] force = new double[n];
        double[] tendonForce = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i * STEP;
            muscle.step(t);
            tendon[0].step(t, mtu(t, stretch), muscle.length(), muscle.pennationAngle());
            force[i] = muscle.force();
            tendonForce[i] = tendon[0].force();
        }
        return new Run(force, tendonForce);
    }

    /** The musculotendon length: held, then a ramp of {@code stretch} in 5 ms from 1000 ms. */
    private static double mtu(double t, double stretch) {
        return MTU + stretch * Math.max(0, Math.min(1, (t - START) / RAMP));
    }

    /** The soleus, its tendon (of configuration 24) put in {@code tendon}, the muscle reading its force. */
    private static HillMuscle muscle(double[] srs, Tendon[] tendon) {
        tendon[0] = new Tendon(SOL.maximumMuscleForce(), SOL.slackTendonLength(), 27.8, 0.0047, 0.964);
        HillMuscle muscle = new HillMuscle("SOL", units(), SOL, STEP, STEP, () -> tendon[0].force());
        muscle.setInitialLengthNorm();
        if (srs != null) {
            muscle.setShortRangeStiffness(srs[0], srs[1], srs[2]);
        }
        return muscle;
    }

    /**
     * Eighty S units, four of them firing at 10 spikes/s from 5 ms, 25 ms apart, the others silent:
     * a steady activation of about 5%.
     */
    private static MotorUnit[] units() {
        MotorUnit[] units = new MotorUnit[80];
        for (int k = 0; k < units.length; k++) {
            int phase = k;
            boolean firing = k < 4;
            MotorUnit unit = new MotorUnit(k + 1, "S", "SOL-S-" + (k + 1), new MotorUnit.EndPlate() {
                public int size() {
                    return firing ? 30 : 0;
                }

                public double spike(int i) {
                    return 5 + 25.0 * phase + 100.0 * i;
                }
            });
            unit.setGpeak(30);
            unit.setTpeak(100);
            unit.setTwTet(2.5);
            unit.setB(1.5);
            units[k] = unit;
        }
        return units;
    }
}
