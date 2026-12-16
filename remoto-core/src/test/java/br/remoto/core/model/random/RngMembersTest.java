package br.remoto.core.model.random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generators of the members of one purpose, {@link Rng#independent(String, int)}: one per
 * motoneuron of a pool for the recurrent discharge of the F wave (issue #125).
 */
class RngMembersTest {

    @AfterEach
    void forget() {
        Rng.reset();
    }

    /**
     * The first draw of 900 members, over 200 seeds of the run: as many below 0.05 as a binomial of
     * 900 draws gives, 45 ± 6.5 in each seed, and as many in every tenth of the unit interval. With
     * the members numbered into the purpose, {@code Rng.independent("purpose " + member)}, the first
     * draws of the 900 crowded into less than a tenth of the interval.
     */
    @Test
    void theFirstDrawsOfTheMembersAreSpreadAsIndependentDraws() {
        int seeds = 200, members = 900;
        int[] tenths = new int[10];
        double sum = 0, sumSquares = 0;
        for (int seed = 1; seed <= seeds; seed++) {
            Rng.seed(seed);
            int below = 0;
            for (int member = 1; member <= members; member++) {
                double u = Rng.independent("recurrent discharge SOL", member).nextDouble();
                tenths[(int) (u * 10)]++;
                if (u < 0.05) {
                    below++;
                }
            }
            sum += below;
            sumSquares += (double) below * below;
        }
        double mean = sum / seeds, sd = Math.sqrt(sumSquares / seeds - mean * mean);
        // the mean of 200 binomials (900, 0.05): 45 ± 0.46; their spread, 6.54 ± 0.33
        assertThat(mean).as("members below 0.05 per seed").isBetween(43.0, 47.0);
        assertThat(sd).as("their spread across seeds").isBetween(5.3, 7.8);
        // 18,000 draws per tenth, ± 127
        for (int k = 0; k < 10; k++) {
            assertThat(tenths[k]).as("draws in tenth %d", k).isBetween(17_400, 18_600);
        }
    }

    /** Each member has its own numbers, the same for the same seed, others for another seed. */
    @Test
    void eachMemberFollowsTheSeedOfTheRun() {
        Rng.seed(7);
        long a = Rng.independent("recurrent discharge SOL", 3).nextLong();
        long b = Rng.independent("recurrent discharge SOL", 4).nextLong();
        long other = Rng.independent("recurrent discharge TA", 3).nextLong();
        Rng.seed(7);
        assertThat(Rng.independent("recurrent discharge SOL", 3).nextLong()).isEqualTo(a);
        Rng.seed(8);
        assertThat(Rng.independent("recurrent discharge SOL", 3).nextLong()).isNotEqualTo(a);
        assertThat(b).isNotEqualTo(a);
        assertThat(other).isNotEqualTo(a);
        Rng.reset();
        assertThat(Rng.independent("recurrent discharge SOL", 3)).isInstanceOf(Random.class);
    }
}
