package br.remoto.core.protocol;

import java.util.Arrays;

/**
 * The geometric coverage of a reference distribution by a simulated one: how much of the
 * distribution of a quantity across recorded units (mean discharge rate, ISI CV...) the simulated
 * units reproduce. It is equation 2 of Sîmpetru et al. (2026), the measure with which the MyoGen
 * article compares its simulated motor units with decomposed ones:
 *
 * <pre>
 *   C = 100 · ∫ min(f_ref(x), f_sim(x)) dx / ∫ f_ref(x) dx
 * </pre>
 *
 * from 0 % (no overlap) to 100 % (the simulation covers the whole reference distribution). It is
 * asymmetric: a simulation that spans more than the reference still covers all of it, and a
 * reference wider than the simulation is not covered where the simulation has nothing.
 *
 * <p><b>Two choices the article does not spell out are made here</b>, and the number depends on
 * both, so they are stated and not hidden:
 * <ul>
 *   <li><b>The densities.</b> Each sample gets a Gaussian kernel density estimate with the bandwidth
 *       of Scott's rule, {@code h = sd · n^(−1/5)} with the standard deviation of n − 1. It is the
 *       default of {@code scipy.stats.gaussian_kde}, the estimate a Python analysis gets when it asks
 *       for one without saying more.</li>
 *   <li><b>The normalisation.</b> Each density is divided by its own peak, so both go from 0 to 1, as
 *       the marginal densities drawn in Fig. 4B of the article. This is the reading under which the
 *       measure is asymmetric and the denominator of the equation is needed. With densities of unit
 *       area the denominator would be 1 and the measure would be the symmetric overlap coefficient,
 *       which is 100 % only for two equal distributions, while the article reports 99.8 % for
 *       simulated contractions from 5 to 90 % MVC against recordings from 5 to 30 %.</li>
 * </ul>
 * The authors of the measure are the ones who can confirm both; until then a coverage computed here
 * is comparable with another computed here, and only approximately with the published figures.
 *
 * <p>The integrals are trapezoid sums on a grid that goes four bandwidths beyond both samples, with
 * a step of at most a fifth of the smaller bandwidth.
 */
public final class GeometricCoverage {

    private static final int MIN_POINTS = 512;
    private static final int MAX_POINTS = 16_384;

    private GeometricCoverage() {
    }

    /**
     * A coverage and the two curves it was computed from.
     *
     * @param percent    the coverage, in %; NaN when the simulated sample has no density (see {@link #of})
     * @param x          the grid
     * @param reference  the density of the reference at each point of the grid, with its peak at 1
     * @param simulated  the density of the simulation, with its peak at 1; empty when it has none
     */
    public record Result(double percent, double[] x, double[] reference, double[] simulated) {
    }

    /** The coverage alone, in %. */
    public static double percent(double[] reference, double[] simulated) {
        return of(reference, simulated).percent();
    }

    /**
     * The coverage of {@code reference} by {@code simulated}.
     *
     * <p>A density needs two different values at least. Without them the reference is refused: there
     * is nothing to cover. A simulation without them (one unit measured, or none) is a possible
     * outcome of a run, not an error: the coverage is NaN, undefined, and never 0, which would read
     * as "simulated and found elsewhere".
     *
     * @throws IllegalArgumentException when the reference has fewer than two different finite values
     */
    public static Result of(double[] reference, double[] simulated) {
        double[] ref = finite(reference);
        double[] sim = finite(simulated);
        double hRef = bandwidth(ref);
        if (!(hRef > 0)) {
            throw new IllegalArgumentException("the reference distribution needs at least two different values");
        }
        double hSim = bandwidth(sim);
        boolean noSim = !(hSim > 0);
        double lo = min(ref) - 4 * hRef;
        double hi = max(ref) + 4 * hRef;
        double hMin = hRef;
        if (!noSim) {
            lo = Math.min(lo, min(sim) - 4 * hSim);
            hi = Math.max(hi, max(sim) + 4 * hSim);
            hMin = Math.min(hRef, hSim);
        }
        int points = (int) Math.max(MIN_POINTS, Math.min(MAX_POINTS, Math.ceil((hi - lo) / (hMin / 5)) + 1));
        double[] x = new double[points];
        for (int i = 0; i < points; i++) {
            x[i] = lo + (hi - lo) * i / (points - 1);
        }
        double[] fRef = density(ref, hRef, x);
        if (noSim) {
            return new Result(Double.NaN, x, fRef, new double[0]);
        }
        double[] fSim = density(sim, hSim, x);
        double overlap = 0;
        double whole = 0;
        for (int i = 1; i < points; i++) {
            overlap += (Math.min(fRef[i], fSim[i]) + Math.min(fRef[i - 1], fSim[i - 1])) / 2;
            whole += (fRef[i] + fRef[i - 1]) / 2;
        }
        return new Result(100 * overlap / whole, x, fRef, fSim);
    }

    /** The bandwidth of Scott's rule; 0 without two different values. */
    static double bandwidth(double[] values) {
        if (values.length < 2) {
            return 0;
        }
        double sd = DischargeStatistics.sd(values);
        return sd * StrictMath.pow(values.length, -0.2);
    }

    /** The Gaussian kernel density of the sample on the grid, divided by its peak. */
    private static double[] density(double[] sample, double h, double[] x) {
        double[] f = new double[x.length];
        double peak = 0;
        for (int i = 0; i < x.length; i++) {
            double sum = 0;
            for (double v : sample) {
                double z = (x[i] - v) / h;
                sum += StrictMath.exp(-z * z / 2);
            }
            f[i] = sum;
            peak = Math.max(peak, sum);
        }
        for (int i = 0; i < f.length; i++) {
            f[i] /= peak;
        }
        return f;
    }

    private static double[] finite(double[] values) {
        return Arrays.stream(values).filter(Double::isFinite).toArray();
    }

    private static double min(double[] values) {
        return Arrays.stream(values).min().orElse(Double.NaN);
    }

    private static double max(double[] values) {
        return Arrays.stream(values).max().orElse(Double.NaN);
    }
}
