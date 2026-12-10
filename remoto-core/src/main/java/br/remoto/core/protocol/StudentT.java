package br.remoto.core.protocol;

/**
 * Quantiles of Student's t distribution, for the confidence interval of a mean in
 * {@code sweep-summary.csv} of the command line and in the summary of a batch of the web
 * application ({@link SampleStats}).
 *
 * <p>The project has no library of statistics and needs only this. For a whole number of
 * degrees of freedom the probability of {@code |T| <= t} has a closed form in the angle
 * {@code theta = atan(t / sqrt(df))}, a finite sum of powers of its cosine (Abramowitz and Stegun,
 * <i>Handbook of Mathematical Functions</i>, 26.7.3 and 26.7.4). The angle lies between 0 and
 * pi/2, so the quantile is found by bisection on it, down to adjacent doubles, with no bracket to
 * guess. {@link StrictMath}, as in the engine, so that the summary has the same bytes on every
 * machine.
 */
public final class StudentT {

    private StudentT() {
    }

    /**
     * The quantile of order {@code p} with {@code df} degrees of freedom: the t below which a
     * fraction {@code p} of the distribution lies. {@code quantile(0.975, n - 1)} is the factor of
     * the standard error in the two-sided 95% interval of the mean of {@code n} samples.
     */
    public static double quantile(double p, int df) {
        if (df < 1) {
            throw new IllegalArgumentException("degrees of freedom must be 1 or more: " + df);
        }
        if (!(p > 0 && p < 1)) {
            throw new IllegalArgumentException("the order of a quantile is between 0 and 1: " + p);
        }
        if (p == 0.5) {
            return 0;
        }
        if (p < 0.5) {
            return -quantile(1 - p, df);
        }
        double target = 2 * p - 1;
        double lo = 0;
        double hi = StrictMath.PI / 2;
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            if (mid <= lo || mid >= hi) {
                break;
            }
            if (central(mid, df) < target) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return StrictMath.sqrt(df) * StrictMath.tan((lo + hi) / 2);
    }

    /**
     * The probability of {@code |T| <= sqrt(df) tan(theta)}, with {@code df} degrees of freedom
     * (Abramowitz and Stegun 26.7.3 for odd {@code df}, 26.7.4 for even). Every term of the sums is
     * positive and each is smaller than the one before, so nothing cancels.
     */
    static double central(double theta, int df) {
        double sin = StrictMath.sin(theta);
        double cos = StrictMath.cos(theta);
        double cos2 = cos * cos;
        if (df % 2 == 0) {
            // sin(theta) (1 + 1/2 cos^2 + 1*3/(2*4) cos^4 + ... + 1*3...(df-3)/(2*4...(df-2)) cos^(df-2))
            double term = 1;
            double sum = 1;
            for (int k = 2; k <= df - 2; k += 2) {
                term *= cos2 * (k - 1) / k;
                sum += term;
            }
            return sin * sum;
        }
        // 2/pi (theta + sin(theta) (cos + 2/3 cos^3 + ... + 2*4...(df-3)/(1*3...(df-2)) cos^(df-2)));
        // with one degree of freedom, 2 theta / pi
        double sum = 0;
        if (df > 1) {
            double term = cos;
            sum = term;
            for (int k = 3; k <= df - 2; k += 2) {
                term *= cos2 * (k - 1) / k;
                sum += term;
            }
        }
        return 2 / StrictMath.PI * (theta + sin * sum);
    }
}
