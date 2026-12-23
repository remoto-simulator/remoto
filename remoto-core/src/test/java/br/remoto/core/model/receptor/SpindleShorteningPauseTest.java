package br.remoto.core.model.receptor;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Fig. 4 of Mileusnic et al. (2006) on the spindle of ReMoto in <b>open loop</b>: the rate of the Ia
 * during a triangular stretch imposed from 0.90 to 1.08 L0 at ±0.18 L0/s on a spindle alone, with no
 * reflex, no muscle and no motoneuron, without fusimotor drive and with the dynamic or the static
 * one at 35, 70 and 200 pps.
 *
 * <p><b>What the source says</b> of the shortening: the primary afferent <i>"was silenced when
 * influenced by dynamic fusimotor stimulation or was maintained when under static fusimotor
 * stimulation"</i>. The spindle does it with and without the chain fiber (issue #197).
 *
 * <p><b>The size of the response</b> tells the two apart. In the figure the model of the source peaks
 * at {@link #PEAKS_OF_THE_SOURCE}. With the gains of its Table 1 the spindle of ReMoto gives them
 * with the chain fiber, and without it only those of the dynamic drive: with the static one the bag2
 * and the chain share the response, and half of it is missing. The gains of a scenario that sets none
 * (7000, 3800 and 3000) are 0.35, 0.38 and 0.41 of those of the source, so the same holds for them at
 * about a third of the size. The numbers and the fit to the recorded afferents are in section 6 of
 * {@code MODEL-NOTES.md}.
 *
 * <p>A scenario in closed loop is another matter: its muscle does not shorten steadily, and the
 * spindle answers to what the muscle does (the same section).
 */
class SpindleShorteningPauseTest {

    private static final double STEP = 0.05;
    private static final double L_MIN = 0.90;
    private static final double L_MAX = 1.08;
    /** 0.18 L0/s, in L0 per ms: the unit that {@code step} expects. */
    private static final double V = 0.18 / 1000.0;
    private static final double RISE_MS = (L_MAX - L_MIN) / V;

    /** The gains of the bag1, and of the bag2 and the chain in the Ia and in the II, spikes/s over L0. */
    private static final double[] REMOTO = {7000, 3800, 3000};
    /** Those of Table 1 of the source. */
    private static final double[] SOURCE = {20000, 10000, 7250};

    /** The drives of the figure, in pps. */
    private static final double[] DRIVES = {35, 70, 200};
    /** The peaks of the lines of the model in Fig. 4, read from the figure (±3 pps): A to C, dynamic; D to F, static. */
    private static final double[] PEAKS_OF_THE_SOURCE = {142, 218, 290, 125, 156, 206};

    /** The rate of the Ia in the triangle: its peak in lengthening, its mean and its minimum in shortening. */
    private record Response(double peak, double mean, double minimum) { }

    private static Response triangle(double[] gains, MileusnicSpindle.Chain chain, double dynamic, double fixed,
            double step) {
        MileusnicSpindle spindle = new MileusnicSpindle("SOL", step, dynamic, fixed, gains[0], gains[1], gains[2]);
        spindle.setChain(chain);
        double rest = 1500; // for the activation of the bag fibers to settle
        double peak = 0;
        double sum = 0;
        double minimum = Double.MAX_VALUE;
        int n = 0;
        for (long i = 0; i < Math.round((rest + 2 * RISE_MS) / step); i++) {
            double t = i * step - rest;
            double velocity = t < 0 ? 0 : t < RISE_MS ? V : -V;
            double length = t < 0 ? L_MIN : t < RISE_MS ? L_MIN + t * V : L_MAX - (t - RISE_MS) * V;
            spindle.step(i * step, length, velocity, 0);
            double ia = spindle.iaFiringRate();
            if (t >= 0 && t < RISE_MS) {
                peak = Math.max(peak, ia);
            }
            // the corner of the triangle has a transient; the source looks at the phase, not at the corner
            if (t >= RISE_MS + 50) {
                sum += ia;
                minimum = Math.min(minimum, ia);
                n++;
            }
        }
        return new Response(peak, sum / n, minimum);
    }

    private static Response triangle(MileusnicSpindle.Chain chain, double dynamic, double fixed) {
        return triangle(REMOTO, chain, dynamic, fixed, STEP);
    }

    @Test
    void withoutStaticDriveTheIaPausesInShortening() {
        for (MileusnicSpindle.Chain chain : MileusnicSpindle.Chain.values()) {
            for (double dynamic : new double[] {0, 35, 70, 200}) {
                Response r = triangle(chain, dynamic, 0);
                assertThat(r.mean()).as("mean in shortening, dynamic %.0f, chain %s", dynamic, chain).isLessThan(1.5);
                assertThat(r.minimum()).as("minimum in shortening, dynamic %.0f, chain %s", dynamic, chain).isZero();
            }
        }
    }

    @Test
    void withStaticDriveTheIaIsMaintainedInShortening() {
        for (MileusnicSpindle.Chain chain : MileusnicSpindle.Chain.values()) {
            for (double fixed : new double[] {70, 200}) {
                Response r = triangle(chain, 0, fixed);
                assertThat(r.mean()).as("mean in shortening, static %.0f, chain %s", fixed, chain).isGreaterThan(8);
                assertThat(r.minimum()).as("minimum in shortening, static %.0f, chain %s", fixed, chain).isGreaterThan(5);
            }
            // 35 pps is the edge: the mean is above that without drive, and the rate still touches zero
            assertThat(triangle(chain, 0, 35).mean()).isGreaterThan(3);
        }
    }

    @Test
    void thePeakInLengtheningGrowsWithTheDynamicDrive() {
        double before = 0;
        for (double dynamic : new double[] {0, 35, 70, 200}) {
            double peak = triangle(MileusnicSpindle.Chain.ORIGINAL, dynamic, 0).peak();
            assertThat(peak).as("dynamic %.0f", dynamic).isGreaterThan(before);
            before = peak;
        }
        assertThat(before).isBetween(80.0, 120.0);
    }

    @Test
    void withTheChainAndTheGainsOfTheSourceThePeaksAreThoseOfItsFigure() {
        for (double step : new double[] {0.05, 0.025}) {
            for (int i = 0; i < 6; i++) {
                double peak = peak(SOURCE, MileusnicSpindle.Chain.SOURCE, i, step);
                assertThat(peak / PEAKS_OF_THE_SOURCE[i]).as("Fig. 4%s, step %s ms", "ABCDEF".charAt(i), step)
                        .isCloseTo(1, within(0.08));
            }
        }
    }

    @Test
    void withoutTheChainHalfOfTheResponseToTheStaticDriveIsMissing() {
        for (int i = 0; i < 3; i++) {
            assertThat(peak(SOURCE, MileusnicSpindle.Chain.ORIGINAL, i, STEP) / PEAKS_OF_THE_SOURCE[i])
                    .as("dynamic %.0f", DRIVES[i]).isCloseTo(1, within(0.08));
            assertThat(peak(SOURCE, MileusnicSpindle.Chain.ORIGINAL, i + 3, STEP) / PEAKS_OF_THE_SOURCE[i + 3])
                    .as("static %.0f", DRIVES[i]).isLessThan(0.67);
        }
    }

    /** The peak of a panel of the figure: 0 to 2 for A to C, 3 to 5 for D to F. */
    private static double peak(double[] gains, MileusnicSpindle.Chain chain, int panel, double step) {
        double drive = DRIVES[panel % 3];
        return triangle(gains, chain, panel < 3 ? drive : 0, panel < 3 ? 0 : drive, step).peak();
    }
}
