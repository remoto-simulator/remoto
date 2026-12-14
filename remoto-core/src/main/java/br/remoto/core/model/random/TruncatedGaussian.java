package br.remoto.core.model.random;

import java.util.Arrays;
import java.util.Random;

/**
 * Values from a truncated Gaussian, drawn as the Fortran ReMoto for demyelinating diseases draws the
 * conduction velocities of the axons of a pool (ReMoto_AIDP, {@code Configuration.f90},
 * {@code parameterGauss}; M. C. de Oliveira, R. N. Watanabe and A. F. Kohn; issue #86).
 *
 * <p>The draw is the one of the Fortran, step by step:
 * <ul>
 *   <li>each value is {@code mean + sd·(u1 + … + u12 − 6)}, the sum of twelve uniforms, which
 *   approximates the normal and never leaves six standard deviations;</li>
 *   <li>a value outside the open interval ({@code min}, {@code max}) is discarded and drawn again;</li>
 *   <li>the values are sorted in ascending order, so that the first index of the pool, the first S
 *   unit, gets the slowest axon;</li>
 *   <li>the generator has a fixed seed and is not the one of the simulation. The Fortran puts the
 *   seed 0, 1, …, n−1 before the draw and gives the main sequence back afterwards, so the velocities
 *   are the same in every trial of a study, whatever its seed, and drawing them changes no other
 *   random number. Here the seed is {@link #SEED}; the values are not those of gfortran, whose
 *   generator is another, but the distribution is the same.</li>
 * </ul>
 */
public final class TruncatedGaussian {

    /** The seed of every draw: fixed, as in the Fortran, so that the values do not follow the seed of the scenario. */
    static final long SEED = 0;

    /**
     * The draws allowed per value before giving up: with a window this improbable the Fortran would
     * loop forever.
     */
    private static final long ATTEMPTS_PER_VALUE = 100_000;

    private TruncatedGaussian() {
    }

    /**
     * {@code n} values in ascending order.
     *
     * @param mean the mean of the Gaussian before the truncation
     * @param sd its standard deviation, greater than zero
     * @param min the lower limit, excluded
     * @param max the upper limit, excluded, greater than {@code min}
     * @throws IllegalArgumentException if the window is empty or so improbable that the draw does not end
     */
    public static double[] sorted(int n, double mean, double sd, double min, double max) {
        return sorted(new Random(SEED), n, mean, sd, min, max);
    }

    /**
     * {@link #sorted(int, double, double, double, double)} with a generator given by the caller in
     * place of the fixed seed: that of the subject (scenario settings "subjectSeed", issue #123).
     */
    public static double[] sorted(Random random, int n, double mean, double sd, double min, double max) {
        check(mean, sd, min, max);
        double[] values = new double[Math.max(n, 0)];
        long limit = ATTEMPTS_PER_VALUE * Math.max(n, 1);
        long attempts = 0;
        int j = 0;
        while (j < values.length) {
            if (++attempts > limit) {
                throw new IllegalArgumentException("the window from " + min + " to " + max
                        + " is too improbable for a Gaussian of mean " + mean + " and sd " + sd);
            }
            double sum = 0;
            for (int i = 0; i < 12; i++) {
                sum += random.nextDouble();
            }
            double value = mean + sd * (sum - 6);
            if (value > min && value < max) {
                values[j++] = value;
            }
        }
        Arrays.sort(values);
        return values;
    }

    /**
     * Refuses a distribution that cannot be drawn: a standard deviation that is not positive, limits
     * out of order, or a window beyond the six standard deviations the sum of twelve uniforms reaches.
     */
    public static void check(double mean, double sd, double min, double max) {
        if (!(sd > 0) || Double.isInfinite(sd) || !Double.isFinite(mean) || !Double.isFinite(min)
                || !Double.isFinite(max) || !(min < max)) {
            throw new IllegalArgumentException("a truncated Gaussian needs a positive sd and min < max");
        }
        if (!(min < mean + 6 * sd && max > mean - 6 * sd)) {
            throw new IllegalArgumentException("the window from " + min + " to " + max
                    + " is beyond six standard deviations of the mean " + mean);
        }
    }
}
