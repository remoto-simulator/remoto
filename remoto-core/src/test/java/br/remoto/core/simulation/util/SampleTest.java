package br.remoto.core.simulation.util;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
}
