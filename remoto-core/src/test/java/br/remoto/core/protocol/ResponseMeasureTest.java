package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The latency and the duration of an evoked response (issue #104), on a response of known shape:
 * a baseline at 0.5 and, after a stimulus at 10 ms, a first phase that goes down from 12 ms to 2
 * below the baseline at 14 ms and back across it at 16 ms, and a second phase up to 2 above it at
 * 18 ms and back to it at 20 ms. The threshold is 5 % of the largest distance, 0.1, which the
 * response reaches at 12.1 ms: a latency of 2.1 ms and a first phase of 3.9 ms.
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
        assertThat(Measure.Function.P2P.response()).isFalse();
    }
}
