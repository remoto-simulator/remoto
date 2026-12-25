package br.remoto.core.simulation.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The decimation of the outputs.
 *
 * <p>{@code order = baseFrequency / frequency}: with the decimation frequency fixed at 20000 Hz, the
 * default step of 0.05 ms gives {@code order = 1} and everything is kept. Half the step gives 2, a
 * quarter gives 4.
 *
 * <p>{@link #eachSeriesHasACounterOfItsOwn} fails in the earlier version of {@code Sample}, which had
 * a single counter for all the series kept in one list. With {@code order = 2} and two series, one of
 * them was never sampled.
 *
 * <p>{@link #aStepAboveTheDefaultKeepsEveryStep} fails in the version before the engine {@code dec1}:
 * with a step above 0.05 ms the ratio is below 1 and was truncated to 0, the counter never came back
 * to it, and each series kept its first sample only.
 */
class SampleTest {

    /** Decimation at 20000 Hz with a step of 0.05 ms: base of 20000 Hz, order 1. */
    private static Sample atTheDefaultStep() {
        return new Sample(20000, 1000 / 0.05);
    }

    /** The same with half the step: base of 40000 Hz, order 2. */
    private static Sample atHalfTheStep() {
        return new Sample(20000, 1000 / 0.025);
    }

    @Test
    void theDefaultStepKeepsEverything() {
        SignalLog out = new SignalLog();
        Sample sample = atTheDefaultStep();

        for (int i = 0; i < 10; i++) {
            sample.sample(out, "1", i * 0.05, i);
        }

        assertThat(out).hasSize(10);
    }

    @Test
    void halfTheStepKeepsHalf() {
        DoubleSeries out = new DoubleSeries();
        Sample sample = atHalfTheStep();

        for (int i = 0; i < 10; i++) {
            sample.sample(out, i * 0.025, i);
        }

        assertThat(out).hasSize(5);
    }

    @Test
    void eachSeriesHasACounterOfItsOwn() {
        // six stored motor units, as in scenario 17, with half the step
        List<String> units = List.of("1", "65", "131", "163", "196", "228");
        SignalLog out = new SignalLog();
        Sample sample = atHalfTheStep();

        for (int step = 0; step < 20; step++) {
            for (String unit : units) {
                sample.sample(out, unit, step * 0.025, step);
            }
        }

        Map<String, Integer> perUnit = new LinkedHashMap<>();
        for (Object item : out) {
            perUnit.merge(((Signal) item).getType(), 1, Integer::sum);
        }

        assertThat(perUnit.keySet())
                .as("every stored unit has to be in the output; with the shared counter half of them "
                        + "were never sampled, and the series simply did not exist")
                .containsExactlyInAnyOrderElementsOf(units);
        assertThat(perUnit.values())
                .as("and all with the same count: the decimation holds per series, not among series")
                .containsOnly(10);
    }

    @Test
    void theFirstSampleOfEachSeriesIsAlwaysKept() {
        SignalLog out = new SignalLog();
        Sample sample = new Sample(20000, 1000 / 0.0125);   // order 4

        sample.sample(out, "a", 0, 1);
        sample.sample(out, "b", 0, 2);
        sample.sample(out, "c", 0, 3);

        assertThat(out).hasSize(3);
    }

    @Test
    void bothVariantsDecimateAlike() {
        SignalLog withObjects = new SignalLog();
        DoubleSeries withArrays = new DoubleSeries();
        Sample a = atHalfTheStep();
        Sample b = atHalfTheStep();

        for (int i = 0; i < 17; i++) {
            a.sample(withObjects, "1", i * 0.025, i);
            b.sample(withArrays, i * 0.025, i);
        }

        assertThat(withObjects).hasSameSizeAs(withArrays);
        for (int i = 0; i < withArrays.size(); i++) {
            Signal s = (Signal) withObjects.get(i);
            assertThat(s.getTime()).isEqualTo(withArrays.get(i).getTime());
            assertThat(s.getValue()).isEqualTo(withArrays.get(i).getValue());
        }
    }

    /**
     * At 0.1 ms the ratio is 10000 / 20000. There is nothing to thin, so every step is kept, in both
     * variants. One sample per series means that the order was truncated to 0 again.
     */
    @Test
    void aStepAboveTheDefaultKeepsEveryStep() {
        for (double step : new double[] {0.051, 0.06, 0.1, 0.2, 1}) {
            assertKeeps(step, 1);
        }
    }

    /**
     * What the steps up to 0.05 ms keep: one step in each {@code order}, from the first, with the
     * order cut to a whole number (1 at 0.04 and 0.03 ms). These are the instants and the values of
     * every release so far, and the references of the public scenarios rest on them.
     */
    @Test
    void theStepsUpToTheDefaultKeepWhatTheyKept() {
        assertKeeps(0.05, 1);
        assertKeeps(0.04, 1);
        assertKeeps(0.03, 1);
        assertKeeps(0.025, 2);
        assertKeeps(0.02, 2);
        assertKeeps(0.0125, 4);
        assertKeeps(0.005, 10);
    }

    /** Both variants keep the steps 0, order, 2·order and so on, with the instant and the value given. */
    private static void assertKeeps(double step, int order) {
        DoubleSeries withArrays = new DoubleSeries();
        SignalLog withObjects = new SignalLog();
        Sample a = new Sample(20000, 1000 / step);
        Sample b = new Sample(20000, 1000 / step);
        List<Double> times = new ArrayList<>();
        List<Double> values = new ArrayList<>();
        for (int i = 0; i < 41; i++) {
            double t = i * step;
            double y = 3 - i * 0.7;
            a.sample(withArrays, t, y);
            b.sample(withObjects, "1", t, y);
            b.sample(withObjects, "2", t, -y);
            if (i % order == 0) {
                times.add(t);
                values.add(y);
            }
        }
        List<Double> negated = values.stream().map(y -> -y).toList();
        assertThat(column(withArrays, null, Signal::getTime)).as("instants at %s ms", step).isEqualTo(times);
        assertThat(column(withArrays, null, Signal::getValue)).as("values at %s ms", step).isEqualTo(values);
        assertThat(column(withObjects, "1", Signal::getTime)).as("instants of unit 1 at %s ms", step).isEqualTo(times);
        assertThat(column(withObjects, "1", Signal::getValue)).as("values of unit 1 at %s ms", step).isEqualTo(values);
        assertThat(column(withObjects, "2", Signal::getTime)).as("instants of unit 2 at %s ms", step).isEqualTo(times);
        assertThat(column(withObjects, "2", Signal::getValue)).as("values of unit 2 at %s ms", step).isEqualTo(negated);
    }

    /** The instants or the values of a store, of one series only when {@code type} is given. */
    private static List<Double> column(List<?> store, String type, Function<Signal, Double> what) {
        List<Double> column = new ArrayList<>();
        for (Object item : store) {
            Signal s = (Signal) item;
            if (type == null || type.equals(s.getType())) {
                column.add(what.apply(s));
            }
        }
        return column;
    }
}
