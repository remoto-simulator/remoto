package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NeuralTractFactory;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The order of the gamma process of a descending tract over time (scenario settings
 * "tractOrderSeries", issue #89), as the command of ReMoto_AIDP: order 10 at 40 Hz for the first
 * 2 s, then order 1 at 250 Hz in the force task.
 *
 * <p>A gamma process of order {@code n} has intervals with a coefficient of variation of
 * {@code 1/sqrt(n)}: 0.316 for order 10, 1 for order 1. As in {@link DescendingTractGammaOrderTest},
 * the coefficient is measured fibre by fibre and the median taken over the 400 fibres of
 * {@code aidp-force-task-s0}, built and stepped as the engine does; the windows skip the first
 * 200 ms after the start and after the change, where an interval drawn before is still running.
 */
class TractOrderSeriesTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "aidp-force-task-s0.json");
    private static final String TRACT = "DT:CM_ext";
    private static final double TOLERANCE = 0.05;

    @Test
    void theOrderChangesWhenTheSeriesSays() throws Exception {
        List<double[]> fibres = spikeTrains(Map.of(TRACT, List.of(List.of(0, 10), List.of(2000, 1))), 4000);

        assertThat(fibres).hasSize(400);
        assertThat(medianCv(fibres, 200, 2000))
                .as("before the change, order 10 at 40 Hz; near 1, the series did not reach the generator")
                .isCloseTo(1 / Math.sqrt(10), within(TOLERANCE / Math.sqrt(10)));
        assertThat(medianCv(fibres, 2200, 4000))
                .as("after it, order 1 at 250 Hz")
                .isCloseTo(1.0, within(TOLERANCE));
    }

    /** Before the first point, the order of tractStd: here 1, until the order 10 at 1000 ms. */
    @Test
    void beforeTheFirstPointTheStdHolds() throws Exception {
        List<double[]> fibres = spikeTrains(Map.of(TRACT, List.of(List.of(1000, 10))), 2000);

        assertThat(medianCv(fibres, 0, 1000)).isCloseTo(1.0, within(TOLERANCE));
        assertThat(medianCv(fibres, 1200, 2000)).isCloseTo(1 / Math.sqrt(10), within(TOLERANCE / Math.sqrt(10)));
    }

    @Test
    void theSeriesStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig loaded = LegacyJson.toConfig(scenario().legacy());
        // Since issue #85 the scenario has the series of ReMoto_AIDP; without it, it is the
        // scenario of before
        Map<String, Object> without = new LinkedHashMap<>(loaded.settings());
        without.remove("tractOrderSeries");
        LegacyConfig original = new LegacyConfig(loaded.format(), loaded.idConfiguration(), loaded.tables(), without);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        List<List<Double>> series = List.of(List.of(0.0, 10.0), List.of(2000.0, 1.0));
        settings.put("tractOrderSeries", Map.of(TRACT, series));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        assertThat(((NeuronVO) conf.getNeuronType("DT", "CM_ext")).getOrderSeriesPoints()).containsExactly(0, 10, 2000, 1);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("tractOrderSeries"))
                .isEqualTo(Map.of(TRACT, series));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .as("without a series, the settings gain nothing").doesNotContainKey("tractOrderSeries");
    }

    @Test
    void seriesThatCannotBeFollowedAreRefused() throws Exception {
        LegacyConfig original = LegacyJson.toConfig(scenario().legacy());
        for (Object series : List.of(List.of(List.of(0, 0)), List.of(List.of(2000, 1), List.of(1000, 10)),
                List.of(), List.of(List.of(0, 1, 2)))) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("tractOrderSeries", Map.of(TRACT, series)));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", series)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ------------------------------------------------------------------ support

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
    }

    /** Spike times of each CM_ext fibre, built and stepped as the engine does, until {@code toMs}. */
    private static List<double[]> spikeTrains(Map<String, Object> orderSeries, double toMs) throws Exception {
        Scenario scenario = scenario();
        @SuppressWarnings("unchecked")
        Map<String, Object> settings = (Map<String, Object>) scenario.legacy().get("settings");
        settings.put("tractOrderSeries", orderSeries);

        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        double step = scenario.stepMs();
        conf.setStep(step);
        conf.setTFin(toMs);

        Rng.seed(scenario.seed());
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        new NeuralTractFactory().createNeuralTracts(conf, neurons);

        List<Neuron> tract = new ArrayList<>();
        for (Neuron n : neurons[ReMoto.indDT]) {
            if (n.getCd() != null && n.getCd().startsWith("TR CM_ext ")) {
                tract.add(n);
            }
        }
        int steps = (int) (toMs / step);
        for (int i = 0; i < steps; i++) {
            double t = step * i;
            for (Neuron n : tract) {
                n.atualize(t);
            }
        }
        List<double[]> trains = new ArrayList<>();
        for (Neuron n : tract) {
            trains.add(n.getTerminalSpikeTrain().stream().mapToDouble(o -> ((Number) o).doubleValue()).sorted().toArray());
        }
        Rng.reset();
        return trains;
    }

    /** The median over the fibres of the coefficient of variation of the intervals inside [from, to). */
    private static double medianCv(List<double[]> fibres, double from, double to) {
        List<Double> cvs = new ArrayList<>();
        for (double[] all : fibres) {
            double[] t = java.util.Arrays.stream(all).filter(x -> x >= from && x < to).toArray();
            int k = t.length - 1;
            if (k < 20) {
                continue;
            }
            double mean = (t[k] - t[0]) / k;
            double ss = 0;
            for (int i = 0; i < k; i++) {
                double d = t[i + 1] - t[i] - mean;
                ss += d * d;
            }
            cvs.add(Math.sqrt(ss / (k - 1)) / mean);
        }
        assertThat(cvs.size()).as("fibres with enough intervals between %s and %s ms", from, to).isGreaterThan(300);
        cvs.sort(null);
        return cvs.get(cvs.size() / 2);
    }
}
