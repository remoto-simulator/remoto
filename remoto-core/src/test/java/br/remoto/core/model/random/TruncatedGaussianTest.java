package br.remoto.core.model.random;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The draw of the conduction velocities of the Fortran ReMoto for demyelinating diseases (issue
 * #86): twelve uniforms, rejection outside the window, ascending order, a fixed seed.
 */
class TruncatedGaussianTest {

    @Test
    void theValuesAreInsideTheWindowAndSorted() {
        double[] v = TruncatedGaussian.sorted(5000, 13, 7.6, 5, 40);

        assertThat(v).hasSize(5000).isSorted();
        assertThat(java.util.Arrays.stream(v).allMatch(x -> x > 5 && x < 40)).as("inside the window").isTrue();
    }

    /** The seed is fixed, so the same distribution gives the same values, whatever the simulation draws. */
    @Test
    void theSameDistributionGivesTheSameValues() {
        Rng.seed(1);
        double[] a = TruncatedGaussian.sorted(900, 48.5, 3.3, 44, 53);
        Rng.seed(2);
        double[] b = TruncatedGaussian.sorted(900, 48.5, 3.3, 44, 53);
        Rng.reset();

        assertThat(b).containsExactly(a);
    }

    /**
     * The sum of twelve uniforms has the variance of the normal and never passes six standard
     * deviations: without truncation the sample has the mean and the standard deviation asked for.
     */
    @Test
    void withoutTruncationTheMomentsAreThoseAsked() {
        double[] v = TruncatedGaussian.sorted(20_000, 10, 2, 10 - 6 * 2 - 1, 10 + 6 * 2 + 1);
        double mean = java.util.Arrays.stream(v).average().orElseThrow();
        double sd = Math.sqrt(java.util.Arrays.stream(v).map(x -> (x - mean) * (x - mean)).sum() / (v.length - 1));

        assertThat(mean).isBetween(10 - 4 * 2 / Math.sqrt(v.length), 10 + 4 * 2 / Math.sqrt(v.length));
        assertThat(sd).isBetween(1.95, 2.05);
    }

    @Test
    void windowsThatCannotBeDrawnAreRefused() {
        assertThatThrownBy(() -> TruncatedGaussian.sorted(10, 18, 0, 5, 40)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TruncatedGaussian.sorted(10, 18, 7.4, 40, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TruncatedGaussian.sorted(10, 18, 1, 25, 40))
                .as("beyond six standard deviations, the Fortran would loop forever")
                .isInstanceOf(IllegalArgumentException.class);
    }
}
