package br.remoto.core.simulation.factory;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The shares of the rule {@code "neighbors"} of the reinnervation (issue #122), on pools built
 * here: each lost unit hands the fraction of its fibers to eight units that stay, ranked by size,
 * with the weights of Sleutjes et al. (2023), and the fibers adopted in all are those of the
 * uniform rule.
 */
class NeighborReinnervationTest {

    private static final double[] WEIGHTS = {0.35, 0.35, 0.1, 0.1, 0.03, 0.03, 0.02, 0.02};

    /** In pools of every size, with any loss, the units that stay adopt the fraction of what was lost. */
    @Test
    void theFibersAdoptedInAllAreTheFractionOfTheLostOnes() {
        Random pools = new Random(122);
        for (int units : new int[] {2, 9, 50, 300, 900}) {
            for (double loss : new double[] {0.1, 0.5, 0.9, 0.99}) {
                for (double fraction : new double[] {0.3, 0.65, 1}) {
                    double[] maxima = pools.doubles(units, 0.1, 10).toArray();
                    boolean[] lost = new boolean[units];
                    int nLost = Math.min(units - 1, Math.max(1, (int) Math.round(loss * units)));
                    for (int n = units - nLost; n < units; n++) {
                        lost[n] = true;
                    }
                    double[] adopted = JointFactory.adoptedByNeighbors(maxima, lost, fraction, new Random(units));
                    double given = 0;
                    for (int n = 0; n < units; n++) {
                        if (lost[n]) {
                            given += fraction * maxima[n];
                            assertThat(adopted[n]).as("a lost unit adopts nothing").isZero();
                        } else {
                            assertThat(adopted[n]).isNotNegative();
                        }
                    }
                    String what = units + " units, " + nLost + " lost, fraction " + fraction;
                    assertThat(Arrays.stream(adopted).sum()).as(what).isCloseTo(given, within(1e-12 * given));
                }
            }
        }
    }

    /**
     * One lost unit: eight units that stay take its fibers, the largest two 0.35 each, the next two
     * 0.1, then 0.03 and 0.02; with fewer than eight, all of them, with the weights scaled to 1.
     */
    @Test
    void eightNeighborsRankedFromTheLargestTakeTheWeightsOfTheModel() {
        double[] maxima = IntStream.rangeClosed(1, 40).mapToDouble(n -> n).toArray();
        boolean[] lost = new boolean[40];
        lost[39] = true;
        for (long seed = 1; seed <= 20; seed++) {
            double[] adopted = JointFactory.adoptedByNeighbors(maxima, lost, 0.5, new Random(seed));
            int[] neighbors = IntStream.range(0, 40).filter(n -> adopted[n] > 0)
                    .boxed().sorted((a, b) -> Double.compare(maxima[b], maxima[a])).mapToInt(Integer::intValue).toArray();
            assertThat(neighbors).as("seed %s", seed).hasSize(8);
            for (int k = 0; k < 8; k++) {
                assertThat(adopted[neighbors[k]]).as("seed %s, rank %s", seed, k + 1)
                        .isCloseTo(0.5 * 40 * WEIGHTS[k], within(1e-12));
            }
        }

        double[] few = {5, 3, 1, 10};
        double[] adopted = JointFactory.adoptedByNeighbors(few, new boolean[] {false, false, false, true}, 1, new Random(1));
        double scale = WEIGHTS[0] + WEIGHTS[1] + WEIGHTS[2];
        assertThat(adopted[0]).isCloseTo(10 * WEIGHTS[0] / scale, within(1e-12));
        assertThat(adopted[1]).isCloseTo(10 * WEIGHTS[1] / scale, within(1e-12));
        assertThat(adopted[2]).isCloseTo(10 * WEIGHTS[2] / scale, within(1e-12));
        assertThat(adopted[3]).isZero();
    }

    /** The neighbors are drawn: another generator gives other shares, the same one the same. */
    @Test
    void theSharesFollowTheGenerator() {
        double[] maxima = IntStream.rangeClosed(1, 300).mapToDouble(n -> Math.exp(n / 100.0)).toArray();
        boolean[] lost = new boolean[300];
        Arrays.fill(lost, 270, 300, true);
        double[] one = JointFactory.adoptedByNeighbors(maxima, lost, 1, new Random(7));
        assertThat(JointFactory.adoptedByNeighbors(maxima, lost, 1, new Random(7))).isEqualTo(one);
        assertThat(JointFactory.adoptedByNeighbors(maxima, lost, 1, new Random(8))).isNotEqualTo(one);
        // 30 lost units, eight neighbors each, among 270: many units adopt nothing
        long none = IntStream.range(0, 270).filter(n -> one[n] == 0).count();
        assertThat(none).isBetween(60L, 200L);
    }
}
