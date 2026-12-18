package br.remoto.core.protocol;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The coherence between the cumulative spike trains of two groups of units, as a measure of a batch
 * (issue #153), against {@code cumulative_coherence} of pyremoto.
 *
 * <p>The trains are the same here and in Python: unit {@code u} fires at {@code 8 + u} spikes/s, its
 * spikes moved by a common oscillation at 3 Hz of 10 ms and by a jitter of its own of 3 ms, on a grid
 * of 0.05 ms that never falls on the edge of a bin. Where every draw gives the same groups (two sets
 * taken whole, or two units split one and one) the numbers of pyremoto, written here, are the
 * numbers of the measure to the last digits; elsewhere the draws differ and so do the numbers, by the
 * spread of a mean over 100 draws. The numbers of pyremoto come from
 * {@code cumulative_coherence(trains, 0, 10000, ...).mean(low, high)} (pyremoto 0.7.0, NumPy).
 */
class CumulativeCoherenceTest {

    private static double[] train(int u) {
        double rate = 8.0 + u;
        List<Double> out = new ArrayList<>();
        for (int j = 1; ; j++) {
            double t = j * 1000.0 / rate + 10.0 * Math.sin(2 * Math.PI * 3.0 * j / rate) + 3.0 * Math.sin(1.7 * j + u);
            t = Math.floor(t * 20.0) / 20.0 + 0.025;
            if (t >= 10000.0) {
                break;
            }
            if (t >= 0) {
                out.add(t);
            }
        }
        return out.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static List<double[]> units(int from, int to) {
        List<double[]> out = new ArrayList<>();
        for (int u = from; u < to; u++) {
            out.add(train(u));
        }
        return out;
    }

    /** The trains of units {@code from} to {@code to - 1} as a spike output: {units, times}. */
    private static Object[] output(int from, int to) {
        List<Integer> unit = new ArrayList<>();
        List<Double> time = new ArrayList<>();
        for (int u = from; u < to; u++) {
            for (double t : train(u)) {
                unit.add(u);
                time.add(t);
            }
        }
        return new Object[] {unit.stream().mapToInt(Integer::intValue).toArray(),
                time.stream().mapToDouble(Double::doubleValue).toArray()};
    }

    @Test
    void twoSetsTakenWholeGiveTheNumbersOfPyremoto() {
        List<double[]> a = units(0, 6);
        List<double[]> b = units(6, 12);
        assertThat(CumulativeCoherence.mean(a, b, 0, 10000, 1, 5, 6)).isCloseTo(0.6239740667555185, within(1e-9));
        assertThat(CumulativeCoherence.mean(a, b, 0, 10000, 15, 30, 6)).isCloseTo(0.3273696262586577, within(1e-9));
        assertThat(CumulativeCoherence.mean(a, b, 0, 10000, 2.5, 3.5, 6)).isCloseTo(0.9880993975085585, within(1e-9));
        // as many as the smaller set has, without the number
        assertThat(CumulativeCoherence.mean(a, b, 0, 10000, 1, 5, 0)).isCloseTo(0.6239740667555185, within(1e-9));
    }

    @Test
    void twoUnitsSplitOneAndOneGiveTheNumbersOfPyremoto() {
        List<double[]> two = units(0, 2);
        assertThat(CumulativeCoherence.mean(two, null, 0, 10000, 1, 5, 1)).isCloseTo(0.7767720646074776, within(1e-9));
        assertThat(CumulativeCoherence.mean(two, null, 0, 10000, 15, 30, 0)).isCloseTo(0.6305499484294266, within(1e-9));
    }

    @Test
    void randomGroupsDifferFromPyremotoOnlyByTheirDraws() {
        List<double[]> twelve = units(0, 12);
        // pyremoto: 0.6569 and 0.5082 with groups of 6 (half), 0.6218 and 0.5224 with groups of 3
        assertThat(CumulativeCoherence.mean(twelve, null, 0, 10000, 1, 5, 0)).isCloseTo(0.6569, within(0.02));
        assertThat(CumulativeCoherence.mean(twelve, null, 0, 10000, 15, 30, 0)).isCloseTo(0.5082, within(0.02));
        assertThat(CumulativeCoherence.mean(twelve, null, 0, 10000, 1, 5, 3)).isCloseTo(0.6218, within(0.03));
        assertThat(CumulativeCoherence.mean(twelve, null, 0, 10000, 15, 30, 3)).isCloseTo(0.5224, within(0.03));
        // and the same spikes always give the same number
        assertThat(CumulativeCoherence.mean(twelve, null, 0, 10000, 1, 5, 3))
                .isEqualTo(CumulativeCoherence.mean(units(0, 12), null, 0, 10000, 1, 5, 3));
    }

    @Test
    void tooFewUnitsForTheGroupsIsNotAZero() {
        assertThat(CumulativeCoherence.mean(units(0, 1), null, 0, 10000, 1, 5, 0)).isNaN();
        assertThat(CumulativeCoherence.mean(units(0, 6), null, 0, 10000, 1, 5, 4)).isNaN();
        assertThat(CumulativeCoherence.mean(units(0, 6), List.of(), 0, 10000, 1, 5, 0)).isNaN();
        assertThatThrownBy(() -> CumulativeCoherence.mean(units(0, 6), null, 0, 1999, 1, 5, 0))
                .hasMessageContaining("pelo menos 2");
    }

    @Test
    void aDecompositionKeepsTheUnitsOfSteadyRatesOnly() {
        double[] steady = train(0); // about 8 spikes/s, CoV well below 0.4
        double[] fast = new double[400]; // 40 spikes/s
        for (int i = 0; i < fast.length; i++) {
            fast[i] = 25.0 * i + 1;
        }
        double[] irregular = new double[80]; // 8 spikes/s, intervals of 50 and 200 ms: a CoV of 0.6
        for (int i = 0; i < irregular.length; i++) {
            irregular[i] = (i / 2) * 250.0 + (i % 2) * 50.0 + 1;
        }
        double[] few = new double[40]; // 4 spikes/s, but only 5 intervals below 250 ms
        for (int i = 1; i < few.length; i++) {
            few[i] = few[i - 1] + (i <= 5 ? 100.0 : 260.0);
        }
        List<double[]> kept = CumulativeCoherence.kept(List.of(steady, fast, irregular, few), 0, 10000);
        assertThat(kept).containsExactly(steady);
    }

    @Test
    void theMeasureReadsTheTextAndOneOrTwoOutputs() {
        Measure within = Measure.parse("baixa=coh(disparos-TA,0,10000,1,5,3)");
        assertThat(within.name()).isEqualTo("baixa");
        assertThat(within.function()).isEqualTo(Measure.Function.COH);
        assertThat(within.outputs()).containsExactly("disparos-TA");
        assertThat(within.coherence()).isEqualTo(new Measure.Coherence(null, 1, 5, 3));

        Measure pair = Measure.parse("coh(disparos-SOL:disparos-MG,0,10000,1,5)");
        assertThat(pair.name()).isEqualTo("coh(disparos-SOL:disparos-MG,0,10000,1,5)");
        assertThat(pair.outputs()).containsExactly("disparos-SOL", "disparos-MG");
        assertThat(pair.coherence().units()).isZero();

        Object[] a = output(0, 6);
        Object[] b = output(6, 12);
        double[] values = Sweep.evaluate(List.of(pair, Measure.parse("coh(disparos-SOL,0,10000,15,30)"),
                        Measure.parse("coh(disparos-TA,0,10000,1,5)")),
                Map.of(), Map.of("disparos-SOL", a, "disparos-MG", b));
        assertThat(values[0]).isCloseTo(0.6239740667555185, within(1e-9));
        assertThat(values[1]).isCloseTo(CumulativeCoherence.mean(units(0, 6), null, 0, 10000, 15, 30, 0), within(1e-12));
        assertThat(values[2]).isNaN(); // a train that is not there has no units
    }

    @Test
    void theKeptCoherenceLeavesOutTheUnitsADecompositionWouldNot() {
        Object[] a = output(0, 12);
        int extra = ((int[]) a[0]).length;
        // one more unit at 40 spikes/s, which a decomposition would not keep
        int[] unitsWith = java.util.Arrays.copyOf((int[]) a[0], extra + 400);
        double[] timesWith = java.util.Arrays.copyOf((double[]) a[1], extra + 400);
        for (int i = 0; i < 400; i++) {
            unitsWith[extra + i] = 99;
            timesWith[extra + i] = 25.0 * i + 1;
        }
        Measure kept = Measure.parse("coh_kept(disparos-TA,0,10000,1,5,3)");
        Measure all = Measure.parse("coh(disparos-TA,0,10000,1,5,3)");
        assertThat(kept.ofSpikes(unitsWith, timesWith)).isEqualTo(all.ofSpikes((int[]) a[0], (double[]) a[1]));
        assertThat(all.ofSpikes(unitsWith, timesWith)).isNotEqualTo(all.ofSpikes((int[]) a[0], (double[]) a[1]));
    }

    @Test
    void theTextOfACoherenceIsCheckedWhereItIsWrong() {
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000)")).hasMessageContaining("coerência inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA)")).hasMessageContaining("coerência inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,1500,1,5)")).hasMessageContaining("janela curta");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000,5,1)")).hasMessageContaining("banda inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000,1.2,1.8)")).hasMessageContaining("banda inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000,1,600)")).hasMessageContaining("banda inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000,1,5,2.5)")).hasMessageContaining("unidades por grupo");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,10000,1,5,0)")).hasMessageContaining("unidades por grupo");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA:disparos-TA,0,10000,1,5)")).hasMessageContaining("a mesma");
        assertThatThrownBy(() -> Measure.parse("coh(a:b:c,0,10000,1,5)")).hasMessageContaining("saída inválida");
        assertThatThrownBy(() -> Measure.parse("coh(disparos-TA,0,x,1,5)")).hasMessageContaining("número inválido");
    }
}
