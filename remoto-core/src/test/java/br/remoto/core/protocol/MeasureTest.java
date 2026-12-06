package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** The measures of a batch that go unit by unit: the text, the summaries and the coverage. */
class MeasureTest {

    /** Unit 1 at 10 Hz, unit 2 at 20 Hz, unit 3 at 40 Hz, unit 4 with three spikes only. */
    private static final int[] UNITS = new int[29];
    private static final double[] TIMES = new double[29];

    static {
        int k = 0;
        for (int i = 1; i <= 6; i++, k++) {
            UNITS[k] = 1;
            TIMES[k] = 100.0 * i;
        }
        for (int i = 1; i <= 8; i++, k++) {
            UNITS[k] = 2;
            TIMES[k] = 50.0 * i;
        }
        for (int i = 1; i <= 12; i++, k++) {
            UNITS[k] = 3;
            TIMES[k] = 25.0 * i;
        }
        for (int i = 1; i <= 3; i++, k++) {
            UNITS[k] = 4;
            TIMES[k] = 200.0 * i;
        }
    }

    @Test
    void theNameAloneIsTheMedianAcrossTheMeasuredUnits() {
        assertThat(Measure.parse("rate(disparos-SOL)").ofSpikes(UNITS, TIMES)).as("10, 20 and 40 Hz; the unit"
                + " with two intervals is not measured").isCloseTo(20, within(1e-9));
        assertThat(Measure.parse("rate_mean(disparos-SOL)").ofSpikes(UNITS, TIMES))
                .isCloseTo(70.0 / 3, within(1e-9));
        assertThat(Measure.parse("rate_sd(disparos-SOL)").ofSpikes(UNITS, TIMES)).as("across units, n − 1")
                .isCloseTo(Math.sqrt(700.0 / 3), within(1e-9));
        assertThat(Measure.parse("isicv(disparos-SOL)").ofSpikes(UNITS, TIMES)).isCloseTo(0, within(1e-9));
        assertThat(Measure.parse("cv2(disparos-SOL)").ofSpikes(UNITS, TIMES)).isCloseTo(0, within(1e-9));
    }

    @Test
    void theWindowAndTheLongestIntervalComeFromTheText() {
        Measure m = Measure.parse("taxa=rate(disparos-SOL, 0, 320, 60)");

        assertThat(m.name()).isEqualTo("taxa");
        assertThat(m.maxIsiMs()).isEqualTo(60);
        assertThat(m.ofSpikes(UNITS, TIMES)).as("up to 320 ms, with intervals of at most 60 ms: unit 2 (20 Hz) and"
                + " unit 3 (40 Hz) are measured, unit 1 has only pauses").isCloseTo(30, within(1e-9));
        assertThat(Measure.parse("rate(disparos-SOL,0,320)").maxIsiMs()).as("without the fourth argument every"
                + " interval counts").isEqualTo(Double.POSITIVE_INFINITY);
        assertThat(Measure.parse("rate(disparos-SOL,0,320)").ofSpikes(UNITS, TIMES)).as("units 2 and 3 again:"
                + " unit 1 has three spikes in the window, two intervals").isCloseTo(30, within(1e-9));
    }

    @Test
    void noUnitMeasuredIsNotAZero() {
        assertThat(Measure.parse("rate(disparos-SOL)").ofSpikes(new int[0], new double[0])).as("a train that did"
                + " not fire has no discharge rate; the cell of the table stays empty").isNaN();
        assertThat(Measure.parse("cv2(disparos-SOL,0,90)").ofSpikes(UNITS, TIMES)).isNaN();
        assertThat(Measure.parse("rate_sd(disparos-SOL,0,150,60)").ofSpikes(UNITS, TIMES)).as("one unit measured"
                + " has no standard deviation across units").isNaN();
    }

    @Test
    void aCoverageNeedsItsReference() {
        Measure coverage = Measure.parse("cob=rate_coverage(disparos-SOL)");

        assertThat(coverage.needsReference()).isTrue();
        assertThat(Measure.parse("rate(disparos-SOL)").needsReference()).isFalse();
        assertThat(Measure.parse("count(disparos-SOL)").needsReference()).isFalse();
        assertThatThrownBy(() -> coverage.ofSpikes(UNITS, TIMES)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("referência");

        Measure same = coverage.withReference(new double[] {10, 20, 40});
        assertThat(same.name()).isEqualTo("cob");
        assertThat(same.ofSpikes(UNITS, TIMES)).as("the reference is the three simulated rates")
                .isCloseTo(100, within(1e-9));
        assertThat(coverage.withReference(new double[] {110, 120, 140}).ofSpikes(UNITS, TIMES)).as("a reference far"
                + " from the simulated rates is not covered").isLessThan(1);
        assertThat(same.ofSpikes(new int[0], new double[0])).as("no unit measured: no coverage, not 0 %").isNaN();
    }

    @Test
    void aSweepRefusesACoverageWithoutReferenceBeforeRunning() {
        ScenarioParameter seed = ScenarioParameter.parse("seed");
        Measure coverage = Measure.parse("cv2_coverage(disparos-SOL,0,1000,300)");

        assertThatThrownBy(() -> new Sweep(seed, java.util.List.of(1.0), java.util.List.of(coverage)))
                .as("otherwise the batch would run to the end of the first simulation before failing")
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cv2_coverage")
                .hasMessageContaining("referência");
        assertThat(new Sweep(seed, java.util.List.of(1.0),
                java.util.List.of(coverage.withReference(new double[] {0.1, 0.2}))).measures()).hasSize(1);
    }

    @Test
    void theTextIsCheckedWhereItIsWrong() {
        assertThatThrownBy(() -> Measure.parse("p2p(emg-SOL,1,3,300)")).as("a longest interval means nothing on a"
                + " series").hasMessageContaining("quarto argumento");
        assertThatThrownBy(() -> Measure.parse("count(disparos-SOL,1,3,300)")).hasMessageContaining("quarto argumento");
        assertThatThrownBy(() -> Measure.parse("cv2(disparos-SOL,0,10,0)")).hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> Measure.parse("cv2(disparos-SOL,0,10,abc)")).hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> Measure.parse("cv3(disparos-SOL)")).as("the message lists the functions there are")
                .hasMessageContaining("função desconhecida").hasMessageContaining("cv2_coverage")
                .hasMessageContaining("p2p");
        assertThat(Measure.parse("ISICV_SD(disparos-SOL)").function()).isEqualTo(Measure.Function.ISICV_SD);
    }
}
