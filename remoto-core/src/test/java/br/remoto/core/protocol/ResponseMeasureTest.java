package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The latency and the duration of an evoked response (issue #104), and its amplitude and area
 * (issue #120), on a response of known shape: a baseline at 0.5 and, after a stimulus at 10 ms, a
 * first phase that goes down from 12 ms to 2 below the baseline at 14 ms and back across it at
 * 16 ms, and a second phase up to 2 above it at 18 ms and back to it at 20 ms. The threshold is 5 %
 * of the largest distance, 0.1, which the response reaches at 12.1 ms: a latency of 2.1 ms and a
 * first phase of 3.9 ms, whose peak is 2 from the baseline and whose area is that of the triangle,
 * 4, less the 0.005 of its first 0.1 ms, below the threshold.
 */
class ResponseMeasureTest {

    private static final double STEP = 0.1;
    private static final double[] TIMES = new double[301];
    private static final double[] VALUES = new double[301];

    static {
        for (int i = 0; i < TIMES.length; i++) {
            double t = i * STEP;
            TIMES[i] = t;
            VALUES[i] = 0.5 + response(t);
        }
    }

    private static double response(double t) {
        if (t <= 12 || t >= 20) {
            return 0;
        }
        if (t <= 14) {
            return -(t - 12);
        }
        if (t <= 18) {
            return -2 + (t - 14);
        }
        return 2 - (t - 18);
    }

    private static double measure(String text) {
        return Measure.parse(text).ofSeries(TIMES, VALUES);
    }

    @Test
    void theLatencyRunsFromTheStimulusAndTheDurationIsTheFirstPhase() {
        assertThat(measure("latency(emg,11,30,10)")).isCloseTo(2.1, within(1e-9));
        assertThat(measure("duration(emg,11,30,10)")).isCloseTo(3.9, within(1e-9));
        assertThat(measure("latency(emg,10,30)")).as("without the fourth argument the stimulus is the start of the"
                + " window").isCloseTo(2.1, within(1e-9));
        assertThat(measure("duration(emg,10,30)")).isCloseTo(3.9, within(1e-9));
    }

    @Test
    void theAmplitudeAndTheAreaAreThoseOfTheFirstPhaseFromTheBaseline() {
        assertThat(measure("amp(emg,11,30,10)")).as("from the baseline, 0.5, to the peak of the first phase")
                .isCloseTo(2, within(1e-9));
        assertThat(measure("area(emg,11,30,10)")).as("from the start to the end of the first phase")
                .isCloseTo(3.995, within(1e-9));
        assertThat(measure("p2p(emg,11,30)")).as("not the peak to peak, which spans both phases").isCloseTo(4,
                within(1e-9));
        double[] inverted = new double[VALUES.length];
        for (int i = 0; i < VALUES.length; i++) {
            inverted[i] = 1 - VALUES[i];
        }
        assertThat(Measure.parse("amp(emg,11,30,10)").ofSeries(TIMES, inverted)).as("the same response upside down,"
                + " as another montage would record it").isCloseTo(2, within(1e-9));
        assertThat(Measure.parse("area(emg,11,30,10)").ofSeries(TIMES, inverted)).isCloseTo(3.995, within(1e-9));
    }

    @Test
    void onASmoothPhaseTheAreaIsTheIntegral() {
        // a first phase of one half sine, 3 mV and 4 ms, sampled every 0.05 ms: area 2·3·4/π
        double step = 0.05;
        int n = 601;
        double[] times = new double[n];
        double[] values = new double[n];
        for (int i = 0; i < n; i++) {
            double t = i * step;
            times[i] = t;
            values[i] = t > 10 && t < 14 ? -3 * Math.sin(Math.PI * (t - 10) / 4) : 0;
        }
        Measure amp = Measure.parse("amp(emg,6,30,5)");
        Measure area = Measure.parse("area(emg,6,30,5)");
        assertThat(amp.ofSeries(times, values)).isCloseTo(3, within(1e-9));
        // what comes before the response reaches the 5 % threshold is not in the area: the half sine
        // from 4·asin(0.05)/π ms on, 0.06 % less than the whole; the trapezoids of 0.05 ms are within
        // h²/12 of the integral of the curvature, 1e-3
        double start = Math.asin(0.05) * 4 / Math.PI;
        double inside = 3 * 4 / Math.PI * (Math.cos(Math.PI * start / 4) + 1);
        assertThat(area.ofSeries(times, values)).isCloseTo(inside, within(2e-3));
        assertThat(area.ofSeries(times, values)).isCloseTo(24 / Math.PI, within(0.02 * 24 / Math.PI));
    }

    @Test
    void theBaselineIsTheSeriesBeforeTheStimulus() {
        assertThat(measure("latency(emg,0,30)")).as("no point before the stimulus: the first point of the window,"
                + " 0.5 as well").isCloseTo(12.1, within(1e-9));
        double[] shifted = new double[VALUES.length];
        for (int i = 0; i < VALUES.length; i++) {
            shifted[i] = VALUES[i] - (TIMES[i] < 10 ? 0.25 : 0);
        }
        assertThat(Measure.parse("latency(emg,11,30,10)").ofSeries(TIMES, shifted)).as("a baseline of 0.25 before"
                + " the stimulus: 0.5 after it is already a response, and the window begins away from the baseline")
                .isNaN();
    }

    @Test
    void whereTheResponseIsNotWholeInTheWindowThereIsNoNumber() {
        assertThat(measure("latency(emg,13,30,10)")).as("the response began before the window").isNaN();
        assertThat(measure("duration(emg,13,30,10)")).isNaN();
        assertThat(measure("latency(emg,11,15.5,10)")).as("the start is in the window").isCloseTo(2.1, within(1e-9));
        assertThat(measure("duration(emg,11,15.5,10)")).as("the first phase does not come back in it").isNaN();
        assertThat(measure("amp(emg,11,15.5,10)")).as("nor its peak, nor its area").isNaN();
        assertThat(measure("area(emg,11,15.5,10)")).isNaN();
        assertThat(measure("amp(emg,13,30,10)")).as("the response began before the window").isNaN();
        assertThat(measure("area(emg,21,30,10)")).as("no response").isNaN();
        assertThat(measure("latency(emg,21,30,10)")).as("no response: the series stays on the baseline").isNaN();
        assertThat(measure("latency(emg,40,50,10)")).as("no point in the window").isNaN();
    }

    @Test
    void theTextIsCheckedWhereItIsWrong() {
        assertThatThrownBy(() -> Measure.parse("latency(emg-bruto-SOL)")).hasMessageContaining("janela");
        assertThatThrownBy(() -> Measure.parse("duration(emg-bruto-SOL,25,50,30)")).as("a stimulus inside the window")
                .hasMessageContaining("estímulo");
        assertThatThrownBy(() -> Measure.parse("latency(emg-bruto-SOL,25,50,abc)")).hasMessageContaining("estímulo");
        assertThat(Measure.parse("latency(emg-bruto-SOL,25,50,5)").stimulusMs()).isEqualTo(5);
        assertThat(Measure.parse("duration(emg-bruto-SOL,25,50)").stimulusMs()).isNaN();
        assertThat(Measure.parse("p2p(emg-bruto-SOL,25,50)").stimulusMs()).isNaN();
        assertThat(Measure.Function.LATENCY.response()).isTrue();
        assertThat(Measure.Function.AMP.response()).isTrue();
        assertThat(Measure.Function.AREA.response()).isTrue();
        assertThatThrownBy(() -> Measure.parse("amp(emg-bruto-SOL)")).hasMessageContaining("janela");
        assertThat(Measure.parse("area(emg-bruto-SOL,25,50,5)").stimulusMs()).isEqualTo(5);
        assertThat(Measure.Function.P2P.response()).isFalse();
    }
}
