package br.remoto.core.model.emg;

import br.remoto.core.engine.Seeds;
import org.junit.jupiter.api.Test;

import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The noise of the filtered EMG is what {@code noiseEMG} says (issue #241): zero mean, and a mean
 * absolute value of the ratio times the mean of |EMG|. Before the engine {@code wno1} it went from 0
 * to that value, and the filter left a quarter of it.
 */
class WhiteEmgNoiseTest {

    private static final int SAMPLES = 1_000_000;
    private static final double RATIO = 0.7;

    /** An EMG with a mean of |EMG| of 1.5, so the noise asked for is 1.05. */
    private static final double[] EMG = {-1, 2, -2, 1};

    @Test
    void theMeanIsZeroAndTheMeanAbsoluteValueIsTheRatio() {
        double level = WhiteEmgNoise.level(EMG, RATIO);
        assertThat(level).isCloseTo(1.5 * RATIO, within(1e-15));
        RandomGenerator random = Seeds.stream(1, "white noise");
        double sum = 0;
        double absolute = 0;
        double largest = 0;
        for (int i = 0; i < SAMPLES; i++) {
            double v = WhiteEmgNoise.next(level, random);
            sum += v;
            absolute += Math.abs(v);
            largest = Math.max(largest, Math.abs(v));
        }
        System.out.printf("mean %.5f, mean absolute value %.5f, largest %.5f%n", sum / SAMPLES, absolute / SAMPLES, largest);
        // five standard errors: the standard deviation is 2·level/√3, that of the absolute value half of it
        assertThat(sum / SAMPLES).isCloseTo(0, within(5 * 1.155 * level / 1000));
        assertThat(absolute / SAMPLES).isCloseTo(level, within(5 * 0.578 * level / 1000));
        assertThat(largest).isLessThanOrEqualTo(2 * level);
    }

    /** After the band of the engine, 50 to 1000 Hz at 0.05 ms, the numbers of issue #241: 0.210, against 0.052 before. */
    @Test
    void theFilterLeavesFourTimesTheNoiseOfBefore() {
        BandPassFilter now = new BandPassFilter(50, 1000, 0.05e-3);
        BandPassFilter before = new BandPassFilter(50, 1000, 0.05e-3);
        RandomGenerator random = Seeds.stream(1, "white noise");
        RandomGenerator same = Seeds.stream(1, "white noise");
        double sumNow = 0;
        double sumBefore = 0;
        int settled = 20_000;
        for (int i = 0; i < SAMPLES; i++) {
            double a = Math.abs(now.next(WhiteEmgNoise.next(RATIO, random)));
            double b = Math.abs(before.next(WhiteEmgNoise.nextBeforeWno1(RATIO, same)));
            if (i >= settled) {
                sumNow += a;
                sumBefore += b;
            }
        }
        double after = sumNow / (SAMPLES - settled);
        System.out.printf("after the filter: %.4f, before %.4f%n", after, sumBefore / (SAMPLES - settled));
        assertThat(after).isCloseTo(0.210, within(0.005));
        assertThat(after / (sumBefore / (SAMPLES - settled))).isCloseTo(4, within(0.01));
    }

    /**
     * What the public scenarios count on: a quarter of the ratio leaves after the filter the noise of before. The two
     * differ by a constant, the 0.8% of the level of the old noise, half of its ratio, that the filter lets through.
     */
    @Test
    void aQuarterOfTheRatioIsTheNoiseOfBefore() {
        BandPassFilter now = new BandPassFilter(50, 1000, 0.05e-3);
        BandPassFilter before = new BandPassFilter(50, 1000, 0.05e-3);
        RandomGenerator random = Seeds.stream(1, "white noise");
        RandomGenerator same = Seeds.stream(1, "white noise");
        double constant = Double.NaN;
        for (int i = 0; i < 100_000; i++) {
            double a = now.next(WhiteEmgNoise.next(RATIO / 4, random));
            double b = before.next(WhiteEmgNoise.nextBeforeWno1(RATIO, same));
            if (i == 20_000) {
                constant = a - b;
            }
            if (i >= 20_000) {
                assertThat(a - b).isCloseTo(constant, within(1e-9));
            }
        }
        assertThat(Math.abs(constant)).isLessThan(0.01 * RATIO / 2);
    }

    @Test
    void theVersionOfTheEngineSaysWhichNoiseARunHas() {
        assertThat(WhiteEmgNoise.zeroMean(br.remoto.core.engine.legacy.LegacyEngine.VERSION)).isTrue();
        assertThat(WhiteEmgNoise.zeroMean(br.remoto.core.engine.legacy.LegacyEngine.VERSION.replace("-wno1-one1", ""))).isFalse();
    }

    @Test
    void withoutSamplesOrWithARatioOfZeroThereIsNoNoise() {
        assertThat(WhiteEmgNoise.level(new double[0], RATIO)).isZero();
        assertThat(WhiteEmgNoise.next(WhiteEmgNoise.level(EMG, 0), Seeds.stream(1, "white noise"))).isZero();
    }
}
