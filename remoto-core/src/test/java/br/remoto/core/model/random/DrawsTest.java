package br.remoto.core.model.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The gamma draw of {@link Draws}, for whole and for fractional orders. */
class DrawsTest {

    private static final int DRAWS = 400_000;

    @AfterEach
    void unseed() {
        Rng.reset();
    }

    /**
     * A whole order is the product of that many uniform draws and nothing else, as in the original.
     * Every public scenario with a gamma command has a whole order, and its reference depends on
     * the draws coming out in this sequence.
     */
    @Test
    void aWholeOrderDrawsWhatItAlwaysDrew() {
        for (int order : new int[] {1, 2, 5, 10, 25}) {
            Rng.seed(7);
            double[] drawn = new double[50];
            for (int i = 0; i < drawn.length; i++) {
                drawn[i] = Draws.gamma(1.0 / order, order);
            }
            Rng.seed(7);
            for (int i = 0; i < drawn.length; i++) {
                double product = 1;
                for (int u = 0; u < order; u++) {
                    product *= Rng.random();
                }
                assertThat(drawn[i]).as("order %d, draw %d: a whole order must stay bit for bit the product of"
                        + " its uniform draws. A difference here moves the reference of every scenario with a"
                        + " gamma command", order, i).isEqualTo(-(1.0 / order) * StrictMath.log(product));
            }
        }
    }

    /**
     * With the scale 1/k the mean is 1 whatever the order, and the coefficient of variation is
     * 1/√k. Until engine gam1 the order 2.5 gave a mean of 0.8 with the variation of order 2, and
     * an order below 1 gave exactly 0.
     */
    @Test
    void aFractionalOrderKeepsTheMeanAndGivesItsOwnVariation() {
        for (double order : new double[] {0.1, 0.5, 1.5, 2.5, 2.9, 7.3}) {
            Rng.seed(17);
            double mean = 0;
            double m2 = 0;
            for (int i = 1; i <= DRAWS; i++) {
                double v = Draws.gamma(1 / order, order);
                assertThat(v).as("order %s: a gamma draw is finite and not negative", order).isBetween(0.0, 1e6);
                double delta = v - mean;
                mean += delta / i;
                m2 += delta * (v - mean);
            }
            double cv = Math.sqrt(m2 / (DRAWS - 1)) / mean;
            assertThat(mean).as("order %s: the mean of gamma(1/k, k) is 1. A mean of ⌊k⌋/k is the defect of"
                    + " before gam1, the loop running only the whole part of the order", order)
                    .isCloseTo(1, within(0.02));
            assertThat(cv).as("order %s: the coefficient of variation is 1/√k", order)
                    .isCloseTo(1 / Math.sqrt(order), within(0.02 / Math.sqrt(order)));
        }
    }

    /**
     * The mean and the variation would also come out right from another distribution. These are
     * points of the cumulative distribution of a gamma of each order and scale 1/k, from
     * {@code scipy.stats.gamma.cdf(x, k, scale=1/k)}; for order 0.5 the draw is a chi-square of one
     * degree of freedom, and P(X ≤ 1) is the 68.27 % of one standard deviation.
     */
    @Test
    void aFractionalOrderFollowsTheGammaDistribution() {
        double[][] expected = {
                // order, P(X <= 0.25), P(X <= 1), P(X <= 2.5)
                {0.1, 0.7252230712, 0.8275517596, 0.8955592439},
                {0.5, 0.3829249225, 0.6826894921, 0.8861537020},
                {1.5, 0.1386149196, 0.6083748237, 0.9424415480},
                {2.5, 0.0600084397, 0.5841198130, 0.9714568767}};
        double[] points = {0.25, 1, 2.5};
        for (double[] row : expected) {
            double order = row[0];
            Rng.seed(23);
            int[] below = new int[points.length];
            for (int i = 0; i < DRAWS; i++) {
                double v = Draws.gamma(1 / order, order);
                for (int p = 0; p < points.length; p++) {
                    if (v <= points[p]) {
                        below[p]++;
                    }
                }
            }
            for (int p = 0; p < points.length; p++) {
                assertThat((double) below[p] / DRAWS).as("order %s: the fraction of draws up to %s, against the"
                        + " cumulative distribution of the gamma. The sampling error of %d draws is below 0.001",
                        order, points[p], DRAWS).isCloseTo(row[p + 1], within(0.004));
            }
        }
    }

    /** Order 0 is left as the original had it: the tract of the old database, which never fires. */
    @Test
    void orderZeroIsStillNotANumber() {
        Rng.seed(1);

        assertThat(Draws.gamma(1 / 0.0, 0)).as("−∞ · log(1): TractSpikeGeneratorTest pins what the tract does"
                + " with it").isNaN();
    }
}
