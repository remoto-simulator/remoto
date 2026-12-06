package br.remoto.core.model.emg;

import br.remoto.core.engine.Seeds;
import br.remoto.core.model.emg.LayeredEmgNoise.Profile;
import br.remoto.core.model.signal.Fft;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The layered EMG noise (issue #21): each layer has the level and the spectrum it promises, the
 * noise is the same for the same seed, and the calibration recovers from a rest recording the
 * levels the generator was given. The "recording" here is the generator's own output at 2048 Hz,
 * a usual rate for surface EMG, so the round trip checks that the two agree on what each level
 * means; it does not check the model against a real recording.
 */
class LayeredEmgNoiseTest {

    private static final double FS = 2048;
    private static final double STEP_MS = 1000 / FS;

    private static RandomGenerator rng(String name) {
        return Seeds.stream(17, "test/" + name);
    }

    private static double rms(double[] x) {
        double mean = Arrays.stream(x).average().orElse(0);
        double s = 0;
        for (double v : x) {
            s += (v - mean) * (v - mean);
        }
        return Math.sqrt(s / x.length);
    }

    private static int samples(double seconds) {
        return (int) Math.round(seconds * FS);
    }

    @Test
    void theInverseFftUndoesTheForwardOne() {
        RandomGenerator r = rng("fft");
        double[] x = new double[1024];
        for (int i = 0; i < x.length; i++) {
            x[i] = r.nextDouble() - 0.5;
        }
        double[] re = x.clone();
        double[] im = new double[x.length];
        Fft.transform(re, im);
        Fft.inverse(re, im);
        for (int i = 0; i < x.length; i++) {
            assertThat(re[i]).isCloseTo(x[i], within(1e-12));
            assertThat(im[i]).isCloseTo(0, within(1e-12));
        }
    }

    @Test
    void theSameSeedGivesTheSameNoiseAndAnotherStreamAnother() {
        Profile p = Profile.DEFAULT.atSignal(10);
        double[] a = LayeredEmgNoise.generateMv(p, 4000, 0.05, rng("a"), rng("b"), rng("c"));
        double[] b = LayeredEmgNoise.generateMv(p, 4000, 0.05, rng("a"), rng("b"), rng("c"));
        double[] c = LayeredEmgNoise.generateMv(p, 4000, 0.05, rng("x"), rng("b"), rng("c"));
        assertThat(a).containsExactly(b);
        assertThat(a).isNotEqualTo(c);
    }

    @Test
    void levelsOfZeroGiveNoNoise() {
        Profile off = new Profile(0, -0.5, 10, 1000, 0, 60, 0, Double.NaN);
        double[] y = LayeredEmgNoise.generateMv(off, 2000, 0.05, rng("a"), rng("b"), rng("c"));
        assertThat(y).containsOnly(0.0);
    }

    @Test
    void valuesOutOfRangeAreRefusedWithTheNameOfTheField() {
        double nan = Double.NaN;
        assertThat(Profile.invalid(5, -0.5, 10, 1000, 2, 60, 20, nan)).isNull();
        assertThat(Profile.invalid(5, -0.5, 10, 1000, 2, 60, 20, 20)).isNull();
        assertThat(Profile.invalid(-1, -0.5, 10, 1000, 2, 60, 20, nan)).isEqualTo("floorUv");
        assertThat(Profile.invalid(5, -4, 10, 1000, 2, 60, 20, nan)).isEqualTo("slope");
        assertThat(Profile.invalid(5, -0.5, Double.NaN, 1000, 2, 60, 20, nan)).isEqualTo("acCouplingHz");
        assertThat(Profile.invalid(5, -0.5, 10, 0, 2, 60, 20, nan)).isEqualTo("floorUpToHz");
        assertThat(Profile.invalid(5, -0.5, 10, 1000, 2, 0, 20, nan)).isEqualTo("mainsHz");
        assertThat(Profile.invalid(5, -0.5, 10, 1000, 2, 60, Double.POSITIVE_INFINITY, nan)).isEqualTo("driftUv");
        assertThat(Profile.invalid(5, -0.5, 10, 1000, 2, 60, 20, 200)).isEqualTo("snrDb");
        assertThat(Profile.invalid(0, -0.5, 10, 1000, 2, 60, 20, 20)).as("a ratio scales the floor").isEqualTo("floorUv");
        assertThatThrownBy(() -> new Profile(5, -0.5, 10, 1000, -2, 60, 20, nan))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("mainsUv");
    }

    /**
     * The signal-to-noise ratio scales the three levels together: the floor that many decibels below
     * the EMG, the mains and the drift in the proportion the profile gives them.
     */
    @Test
    void aSignalToNoiseRatioScalesTheLevelsTogether() {
        Profile at50 = Profile.DEFAULT.atSignal(50);
        assertThat(at50.relative()).isFalse();
        assertThat(at50.floorUv()).isCloseTo(5, within(1e-12));
        assertThat(at50.mainsUv()).isCloseTo(2, within(1e-12));
        assertThat(at50.driftUv()).isCloseTo(20, within(1e-12));
        Profile at10 = Profile.DEFAULT.atSignal(10);
        assertThat(at10.floorUv()).isCloseTo(1, within(1e-12));
        assertThat(at10.mainsUv()).isCloseTo(0.4, within(1e-12));
        assertThat(at10.driftUv()).isCloseTo(4, within(1e-12));
        assertThat(Profile.DEFAULT.atSignal(0).floorUv()).as("an EMG of zero, no noise").isZero();
        Profile absolute = new Profile(5, -0.5, 10, 1000, 2, 60, 20, Double.NaN);
        assertThat(absolute.atSignal(50)).isSameAs(absolute);
        assertThatThrownBy(() -> LayeredEmgNoise.generateMv(Profile.DEFAULT, 100, 0.05, rng("a"), rng("b"), rng("c")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("atSignal");
    }

    @Test
    void theFloorHasExactlyItsRmsAndNothingAboveItsUpperEdge() {
        int n = samples(4);
        double[] floor = LayeredEmgNoise.floor(5, 0, 0, 300, n, 1 / FS, rng("floor"));
        double s = 0;
        for (double v : floor) {
            s += v * v;
        }
        assertThat(Math.sqrt(s / n)).isCloseTo(5, within(1e-9));
        // power above 320 Hz, in a periodogram: only the leakage of the window
        double[] re = Arrays.copyOf(floor, Fft.size(n));
        double[] im = new double[re.length];
        Fft.transform(re, im);
        double above = 0;
        double total = 0;
        for (int k = 1; k < re.length / 2; k++) {
            double p = re[k] * re[k] + im[k] * im[k];
            total += p;
            if (k * FS / re.length > 320) {
                above += p;
            }
        }
        assertThat(above / total).isLessThan(0.01);
    }

    @Test
    void theMainsHasItsRmsAndItsLineAtTheMainsFrequency() {
        int n = samples(10);
        double[] mains = LayeredEmgNoise.mains(3, 60, n, 1 / FS, rng("mains"));
        assertThat(rms(mains)).isCloseTo(3, within(0.3));
        EmgNoiseCalibration.Result r = EmgNoiseCalibration.fromRest(mains, FS, Double.NaN, Double.NaN, 10);
        assertThat(r.mainsDetected()).isTrue();
        assertThat(r.profile().mainsHz()).isEqualTo(60);
        assertThat(r.profile().mainsUv()).isCloseTo(3, within(0.3));
    }

    @Test
    void harmonicsAtOrAboveHalfTheSamplingRateAreLeftOut() {
        // at 250 Hz of sampling only the 60 Hz fundamental is below 125 Hz
        double[] mains = LayeredEmgNoise.mains(3, 60, 2500, 0.004, rng("mains"));
        assertThat(rms(mains)).isCloseTo(3, within(0.4));
        assertThat(LayeredEmgNoise.mains(3, 60, 100, 0.01, rng("mains"))).containsOnly(0.0);
    }

    @Test
    void theDriftHasItsRmsOverALongRunAndNoPowerAboveOneHertz() {
        double fs = 200;
        int n = (int) (200 * fs);
        double[] drift = LayeredEmgNoise.drift(20, n, 1 / fs, rng("drift"));
        assertThat(rms(drift)).isCloseTo(20, within(4.0));
        double[] re = Arrays.copyOf(drift, Fft.size(n));
        double[] im = new double[re.length];
        Fft.transform(re, im);
        double above = 0;
        double total = 0;
        for (int k = 1; k < re.length / 2; k++) {
            double p = re[k] * re[k] + im[k] * im[k];
            total += p;
            if (k * fs / re.length > 2) {
                above += p;
            }
        }
        assertThat(above / total).isLessThan(0.01);
    }

    @Test
    void theCalibrationRecoversTheLevelsOfARestRecording() {
        int n = samples(20);
        double dt = 1 / FS;
        double[] floor = LayeredEmgNoise.floor(5, -0.5, 10, FS / 2, n, dt, rng("floor"));
        double[] mains = LayeredEmgNoise.mains(3, 50, n, dt, rng("mains"));
        double[] drift = LayeredEmgNoise.drift(20, n, dt, rng("drift"));
        double[] rest = new double[n];
        for (int i = 0; i < n; i++) {
            rest[i] = floor[i] + mains[i] + drift[i];
        }
        EmgNoiseCalibration.Result r = EmgNoiseCalibration.fromRest(rest, FS, Double.NaN, Double.NaN, 10);
        Profile p = r.profile();
        assertThat(r.slopeFitted()).isTrue();
        assertThat(p.floorUv()).isCloseTo(5, within(0.25));
        assertThat(p.slope()).isCloseTo(-0.5, within(0.1));
        assertThat(r.mainsDetected()).isTrue();
        assertThat(p.mainsHz()).isEqualTo(50);
        assertThat(p.mainsUv()).isCloseTo(rms(mains), within(0.3));
        // over 20 s the drift shows part of its slowest components: the calibration measures the
        // drift that is in the recording, not the RMS of the process
        assertThat(p.driftUv()).isCloseTo(rms(drift), within(0.1 * rms(drift)));
        assertThat(p.acCouplingHz()).isEqualTo(10);
        assertThat(p.floorUpToHz()).isEqualTo(FS / 2);
    }

    /**
     * With the AC coupling: without it a pink floor has a third of its power below 2 Hz, which a
     * rest recording cannot tell from drift, and the calibration counts it as drift.
     */
    @Test
    void aWhiteFloorHasASlopeNearZeroAndAPinkOneNearMinusOne() {
        int n = samples(10);
        for (double slope : new double[] {0, -1}) {
            double[] floor = LayeredEmgNoise.floor(5, slope, 10, FS / 2, n, 1 / FS, rng("floor" + slope));
            EmgNoiseCalibration.Result r = EmgNoiseCalibration.fromRest(floor, FS, 60, Double.NaN, 10);
            assertThat(r.profile().slope()).as("slope %s", slope).isCloseTo(slope, within(0.1));
            assertThat(r.profile().floorUv()).as("floor with slope %s", slope).isCloseTo(5, within(0.5));
        }
    }

    @Test
    void severalRestSegmentsAreAveraged() {
        int n = samples(5);
        double[] a = LayeredEmgNoise.floor(5, -0.5, 10, FS / 2, n, 1 / FS, rng("a"));
        double[] b = LayeredEmgNoise.floor(5, -0.5, 10, FS / 2, n, 1 / FS, rng("b"));
        EmgNoiseCalibration.Result r = EmgNoiseCalibration.fromRest(List.of(a, b), FS, 60, Double.NaN, 10);
        assertThat(r.segments()).isEqualTo(2);
        assertThat(r.seconds()).isCloseTo(10, within(1e-9));
        assertThat(r.profile().floorUv()).isCloseTo(5, within(0.25));
    }

    @Test
    void aShortOrBrokenRestSegmentIsRefused() {
        assertThatThrownBy(() -> EmgNoiseCalibration.fromRest(new double[samples(0.5)], FS, 60, Double.NaN, 10))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("at least");
        double[] broken = new double[samples(2)];
        broken[10] = Double.NaN;
        assertThatThrownBy(() -> EmgNoiseCalibration.fromRest(broken, FS, 60, Double.NaN, 10))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sample 10");
    }
}
