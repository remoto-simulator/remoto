package br.remoto.web.results;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Interface risk 8: a FFT offered on series that are not sampled at a constant time step.
 *
 * <p>A FFT assumes one sample every dt. The results page offered it on spike times, instantaneous
 * firing rates, interspike intervals and phase plots, where consecutive points are events or are
 * not in time at all: the spectrum then shows frequencies that are not in the signal, and nothing
 * on the page said so. And even on a uniform series, dt was taken from the first pair of samples
 * alone, so one rounded first pair shifted every frequency of the spectrum.
 */
class FftUniformSamplingTest {

    /**
     * A failure means the graphic flag that hides the FFT on the page is wrong: either an event
     * series is offered a FFT again, or a sampled signal lost it.
     */
    @Test
    void onlyLinesAgainstTimeAreUniform() {
        for (String code : List.of("spikeTimes", "firingRate", "ISI", "VsxVdot", "stimulusRate", "recruitmentThresholds")) {
            assertThat(Graphics.neural("mns", code).orElseThrow().uniform())
                    .as("%s has no constant time step; a FFT of it reports frequencies that are not in the signal", code)
                    .isFalse();
        }
        for (String code : List.of("somaPotential", "dendritePotential", "conductance", "injectedCurrent")) {
            assertThat(Graphics.neural("mns", code).orElseThrow().uniform())
                    .as("%s is written by the engine at a fixed step, and its FFT must stay available", code)
                    .isTrue();
        }
        assertThat(Graphics.neural("afs", "meanFiringRate").orElseThrow().uniform()).isTrue();
        assertThat(Graphics.biomechanical("muscleForce").orElseThrow().uniform()).isTrue();
        assertThat(Graphics.biomechanical("EMG").orElseThrow().uniform()).isTrue();
        assertThat(Graphics.biomechanical("jointAngleVsJointTorque").orElseThrow().uniform())
                .as("one quantity against another has no time axis").isFalse();
        assertThat(Graphics.biomechanical("twitchPeak").orElseThrow().uniform())
                .as("a value per motor-unit index has no time axis").isFalse();
    }

    /**
     * A failure means the frequency axis of the spectrum again depends on the first two samples
     * only: a first pair off by 0.2% shifts every frequency by 0.2%.
     */
    @Test
    void theSamplingRateComesFromTheWholeSeries() {
        int n = 2048;
        double dt = 0.05;
        double[] x = new double[n];
        double[] y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = i * dt;
            y[i] = Math.sin(2 * Math.PI * 100 * x[i] * 1e-3);
        }
        x[1] = 0.0499; // a rounded first pair, within the 1% the uniformity check accepts
        ResultViews.Series s = new ResultViews.Series("test", x, y);
        assertThat(ResultViews.evenlySpaced(s)).isTrue();

        ResultViews.Series spectrum = ResultViews.fft(s, fftOptions(n));
        double expectedStep = 1 / (dt * 1e-3) / n;
        assertThat(spectrum.x()[1])
                .as("the frequency step must be fs/n with fs from the mean step (%.6f Hz), not from x[1] - x[0]",
                        expectedStep)
                .isCloseTo(expectedStep, org.assertj.core.data.Offset.offset(1e-9));
    }

    /**
     * A failure means a series with a gap, or with points out of time order, is again accepted as
     * uniformly sampled and transformed.
     */
    @Test
    void aSeriesWithAGapIsNotEvenlySpaced() {
        double[] x = {0, 0.05, 0.10, 0.15, 0.40, 0.45, 0.50};
        assertThat(ResultViews.evenlySpaced(new ResultViews.Series("gap", x, new double[x.length])))
                .as("samples 0.15 -> 0.40 skip four steps").isFalse();
        double[] events = {3.1, 17.8, 18.2, 40.0, 95.5};
        assertThat(ResultViews.evenlySpaced(new ResultViews.Series("spikes", events, new double[events.length])))
                .as("spike instants are not a sampling grid").isFalse();
    }

    private static ResultViews.Options fftOptions(int points) {
        return new ResultViews.Options(null, null, null, null, null, null, null,
                ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, "fft", points, false,
                null, null, null, null, null, null, null, null, 20_000);
    }
}
