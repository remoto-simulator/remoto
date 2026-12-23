package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The {@code coherence} of a batch (issue #153) against {@code cumulative_coherence} of pyremoto
 * 0.8.0 (NumPy 2.4.4) on the same trains, the definition of section 26.2 of MODEL-NOTES.md.
 */
class CoherenceMeasureTest {

    /** A spike output: the unit and the time (ms) of each spike. */
    private record Train(int[] units, double[] times) {
    }

    /**
     * Units {@code first} to {@code first + n - 1}: unit u has intervals of 80 + 3u ms, longer and
     * shorter by 30% with a sine of 2 Hz that all share and by 25% with one of its own, from 500 ms
     * to 10.6 s.
     *
     * <p>The sines are those of {@link StrictMath}, the same bits on every machine. Each interval
     * depends on the time it starts from, and in the units of higher index the difference of one ulp
     * in a time grows from interval to interval until the trains part (one ulp more at the start of
     * unit 23 gives 72 spikes in place of 70). {@link Math#sin} may differ by an ulp from one machine
     * to another: on macOS arm64, with it, the coherence of all the units of the two dozens came out
     * 0.6459 in place of 0.6536, while that of the first two units did not change. On x86-64 the two
     * give the same trains, bit for bit, so the values that pyremoto gave stay the same.
     */
    private static Train train(int n, int first) {
        List<Integer> units = new ArrayList<>();
        List<Double> times = new ArrayList<>();
        for (int u = first; u < first + n; u++) {
            double t = 500.0 + 7.3 * u;
            while (t < 10600) {
                units.add(u);
                times.add(t);
                t += (80 + 3 * u) * (1 + 0.3 * StrictMath.sin(2 * Math.PI * 2 * t / 1000)
                        + 0.25 * StrictMath.sin(1.7 * u + 0.011 * (u + 1) * t));
            }
        }
        return new Train(units.stream().mapToInt(i -> i).toArray(), times.stream().mapToDouble(t -> t).toArray());
    }

    private static double within1(String text, Train train) {
        return Measure.parse(text).ofSpikes(train.units(), train.times());
    }

    private static double between(String text, Train a, Train b) {
        return Measure.parse(text).ofSpikes(a.units(), a.times(), b.units(), b.times());
    }

    @Test
    void itIsTheCoherenceOfPyremotoWhereTheDrawsGiveOnePairOfGroups() {
        Train two = train(2, 0);
        Train a = train(12, 0);
        Train b = train(12, 12);

        assertThat(within1("coherence(disparos-TA,600,10600,1,5)", two)).as("two units: a group of one each")
                .isCloseTo(0.2906901194287373, within(1e-10));
        assertThat(within1("coherence(disparos-TA,600,10600,15,30,1)", two))
                .isCloseTo(0.04697856930789607, within(1e-10));
        assertThat(within1("coherence(disparos-TA,600,10250.5,1,5)", two)).as("nine whole windows in 9650.5 ms")
                .isCloseTo(0.3344529183096956, within(1e-10));
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,1,5)", a, b)).as("all the units of both")
                .isCloseTo(0.6536156985843439, within(1e-10));
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,15,30,12)", a, b))
                .isCloseTo(0.07875547045200951, within(1e-10));
    }

    @Test
    void otherDrawsGiveTheSameMeanToWhatAHundredOfThemLeave() {
        Train all = train(24, 0);
        // over 40 seeds, cumulative_coherence has 0.5055 ± 0.0041 (SD) and 0.1060 ± 0.0027 within
        // the 24 units, and 0.5116 ± 0.0044 and 0.0975 ± 0.0023 between the two dozens
        assertThat(within1("coherence(disparos-TA,600,10600,1,5,6)", all)).isCloseTo(0.5055, within(0.017));
        assertThat(within1("coherence(disparos-TA,600,10600,15,30,6)", all)).isCloseTo(0.1060, within(0.011));
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,1,5,5)", train(12, 0), train(12, 12)))
                .isCloseTo(0.5116, within(0.018));
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,15,30,5)", train(12, 0), train(12, 12)))
                .isCloseTo(0.0975, within(0.0095));
        assertThat(within1("coherence(disparos-TA,600,10600,1,5,6)", all)).as("the draws have a fixed seed")
                .isEqualTo(within1("coherence(disparos-TA,600,10600,1,5,6)", all));
    }

    @Test
    void groupsThatCannotBeFilledHaveNoCoherence() {
        Train two = train(2, 0);
        Train none = new Train(new int[0], new double[0]);

        assertThat(within1("coherence(disparos-TA,600,10600,1,5,2)", two)).as("two groups of two need four units")
                .isNaN();
        assertThat(within1("coherence(disparos-TA,600,10600,1,5)", none)).as("a silent nucleus, not a zero").isNaN();
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,1,5)", two, none)).isNaN();
        assertThat(between("coherence(disparos-SOL+disparos-MG,600,10600,1,5,3)", train(12, 0), two)).isNaN();
    }

    @Test
    void theBatchReadsTheTwoTrains() {
        Train a = train(12, 0);
        Train b = train(12, 12);
        Measure m = Measure.parse("entre=coherence(disparos-SOL+disparos-MG, 600, 10600, 1, 5)");

        assertThat(m.name()).isEqualTo("entre");
        assertThat(m.outputs()).containsExactly("disparos-SOL", "disparos-MG");
        assertThat(m.function().spikes()).isTrue();
        assertThat(m.groups()).isEqualTo(new Measure.Groups("disparos-MG", 1, 5, 0));
        assertThat(Measure.parse("coherence(disparos-SOL,600,10600,1,5)").outputs()).containsExactly("disparos-SOL");
        assertThat(Measure.parse("rate(disparos-SOL)").outputs()).containsExactly("disparos-SOL");
        Map<String, Object[]> spikes = Map.of("disparos-SOL", new Object[] {a.units(), a.times()},
                "disparos-MG", new Object[] {b.units(), b.times()});
        assertThat(Sweep.evaluate(List.of(m), Map.of(), spikes)[0]).isCloseTo(0.6536156985843439, within(1e-10));
        assertThat(Sweep.evaluate(List.of(m), Map.of(), Map.of("disparos-SOL", spikes.get("disparos-SOL")))[0])
                .as("a train that did not come has no spikes").isNaN();
    }

    @Test
    void theTextIsCheckedWhereItIsWrong() {
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA)")).hasMessageContaining("the window and the frequency band")
                .hasMessageContaining("coherence(disparos-TA,2000,32000,1,5,12)");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,32000)")).hasMessageContaining("the window and the frequency band");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,3999,1,5)")).hasMessageContaining("2 s or more");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,9000,2000,1,5)")).hasMessageContaining("ends before it starts");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,x,1,5)")).hasMessageContaining("invalid window");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,9000,5,1)")).hasMessageContaining("frequency band");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,9000,1.2,1.8)")).as("between two"
                + " frequencies of the estimate").hasMessageContaining("frequency band");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,9000,501,600)")).hasMessageContaining("frequency band");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,9000,1,5,0)")).hasMessageContaining("units per group");
        assertThatThrownBy(() -> Measure.parse("coherence(disparos-TA,2000,9000,1,5,2.5)")).hasMessageContaining("units per group");
        assertThatThrownBy(() -> Measure.parse("coherence(a+b+c,2000,9000,1,5)")).hasMessageContaining("joined by +");
        assertThatThrownBy(() -> Measure.parse("coherence(a+,2000,9000,1,5)")).hasMessageContaining("joined by +");
        assertThatThrownBy(() -> Measure.parse("rate(disparos-TA,0,10,1,5)")).as("the other measures keep their"
                + " arguments").hasMessageContaining("invalid measure");
    }
}
