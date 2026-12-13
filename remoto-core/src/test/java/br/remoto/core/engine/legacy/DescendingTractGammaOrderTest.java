package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.factory.NeuralTractFactory;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Invariant 9 of Phase 3 (force variability scaling with the mean), pinned at the one point where
 * it can be pinned: the gamma order configured for the descending tract reaches the spike
 * generator, fibre by fibre.
 *
 * <p><b>Why not the log-log slope.</b> Watanabe et al. (2013) report a slope of 0.74 (95% CI
 * 0.62–0.80) for the standard deviation of torque against mean torque with gamma inputs. The test
 * campaign measured it in ReMoto and found no slope to pin: over 10–80% of MVC there is no power
 * law at all (the deviation peaks about ten times at 75% of MVC and falls again at 82%, through
 * marginal recruitment), and below 50% of MVC the exponent depends on the analysis window — 0.635
 * with a 2 s window, 0.424 with 28 s. A tolerance around either number would freeze a measurement
 * choice, not a property of the model. See {@code ACHADOS-PARA-OS-AUTORES.md}, section 2.13, in
 * the campaign repository (remoto-aux).
 *
 * <p><b>What is pinned instead.</b> The slope only means something if the input statistics are the
 * ones configured, and a gamma process of integer order {@code n} has a coefficient of variation
 * of its inter-spike intervals equal to {@code 1/sqrt(n)}: 1 for Poisson, 0.378 for order 7. The
 * campaign measured 0.498, 0.574 and 0.704 against 0.500, 0.577 and 0.707 for orders 4, 3 and 2.
 * The order lives in {@code legacy.settings.tractStd}, not in the {@code STD} column of
 * {@code NEURON_TYPE} — a confusion the campaign itself made once — so the path from the scenario
 * file to the generator is exactly what can silently break.
 *
 * <p><b>Per fibre, never pooled.</b> The tract has 400 independent fibres, and the superposition of
 * many independent renewal processes tends to Poisson whatever each one is. A CV computed over the
 * pooled spikes comes out near 1 for any order, and would "confirm" a defect that does not exist.
 *
 * <p>The tracts are built by {@link NeuralTractFactory}, the same call the engine makes, from the
 * public scenario {@code aidp-force-task-s0} with only the order changed, and stepped on the
 * engine's time grid. The rest of the network is not needed: a tract is feedforward, and its
 * spikes do not depend on anything downstream. That keeps the test at about a second.
 */
class DescendingTractGammaOrderTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "aidp-force-task-s0.json");

    /** The tract whose order {@code tractStd} sets, as nucleus:type. */
    private static final String TRACT = "DT:CM_ext";

    /**
     * The scenario's rate series holds 40 Hz until 2000 ms, then steps up. The window stays on the
     * constant stretch and skips the first 200 ms, where the first interval of each fibre starts
     * from a threshold drawn at reset.
     */
    private static final double FROM_MS = 200;
    private static final double TO_MS = 2000;

    /** A fibre with fewer intervals than this gives no usable CV. */
    private static final int MIN_INTERVALS = 20;

    /**
     * Relative tolerance on the median CV. Each fibre has about 70 intervals in the window, so its
     * own CV has a sampling error near 10%, and the median over 400 fibres cuts that to about 1%.
     * The median of a small-sample CV also sits a little low, most for the low orders: with seed 1
     * this test measured 0.978, 0.693, 0.568, 0.495 and 0.377 for orders 1, 2, 3, 4 and 7, between
     * 0.1% and 2.2% under 1/sqrt(n). The campaign tool uses the same 5%.
     */
    private static final double TOLERANCE = 0.05;

    @ParameterizedTest(name = "gamma order {0}")
    @ValueSource(ints = {1, 2, 3, 4, 7})
    void theIntervalsOfEachFibreHaveTheCvOfTheConfiguredGammaOrder(int order) throws Exception {
        List<double[]> fibres = spikeTrains(order);

        assertThat(fibres)
                .as("the descending tract of the scenario has 400 fibres; if this changed, the "
                        + "scenario or the factory changed, and the statistics below mean something else")
                .hasSize(400);

        double expected = 1.0 / Math.sqrt(order);
        double median = medianCv(fibres);

        assertThat(median)
                .as("median CV of the inter-spike intervals, fibre by fibre, for gamma order %d: "
                        + "measured %.3f, a gamma process of that order has %.3f. If the median is "
                        + "near 1 whatever the order, the order set in legacy.settings.tractStd is not "
                        + "reaching the spike generator, the input is Poisson, and any force "
                        + "variability measured on these scenarios is an artefact of configuration",
                        order, median, expected)
                .isCloseTo(expected, within(TOLERANCE * expected));
    }

    /** Spike times of each CM_ext fibre inside the window, built and stepped as the engine does. */
    private static List<double[]> spikeTrains(int order) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> settings = (Map<String, Object>) scenario.legacy().get("settings");
        @SuppressWarnings("unchecked")
        Map<String, Object> tractStd = (Map<String, Object>) settings.get("tractStd");
        assertThat(tractStd)
                .as("the scenario sets the order of its tract in legacy.settings.tractStd")
                .containsKey(TRACT);
        tractStd.put(TRACT, order);
        // Since issue #85 the scenario switches the order of its command after the rest, as
        // ReMoto_AIDP does; this test measures what tractStd alone sets
        settings.remove("tractOrderSeries");

        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        double step = scenario.stepMs();
        conf.setStep(step);
        conf.setTFin(TO_MS);

        Rng.seed(scenario.seed());
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        new NeuralTractFactory().createNeuralTracts(conf, neurons);

        List<Neuron> tract = new ArrayList<>();
        for (Neuron n : neurons[br.remoto.core.simulation.ReMoto.indDT]) {
            if (n.getCd() != null && n.getCd().startsWith("TR CM_ext ")) {
                tract.add(n);
            }
        }

        // the engine's grid: t = step * iteration, never an accumulated sum
        int steps = (int) (TO_MS / step);
        for (int i = 0; i < steps; i++) {
            double t = step * i;
            for (Neuron n : tract) {
                n.atualize(t);
            }
        }

        List<double[]> trains = new ArrayList<>();
        for (Neuron n : tract) {
            trains.add(n.getTerminalSpikeTrain().stream()
                    .mapToDouble(o -> ((Number) o).doubleValue())
                    .filter(t -> t >= FROM_MS && t < TO_MS)
                    .sorted()
                    .toArray());
        }
        return trains;
    }

    private static double medianCv(List<double[]> fibres) {
        List<Double> cvs = new ArrayList<>();
        for (double[] t : fibres) {
            int k = t.length - 1;
            if (k < MIN_INTERVALS) {
                continue;
            }
            double sum = 0;
            for (int i = 0; i < k; i++) {
                sum += t[i + 1] - t[i];
            }
            double mean = sum / k;
            double ss = 0;
            for (int i = 0; i < k; i++) {
                double d = t[i + 1] - t[i] - mean;
                ss += d * d;
            }
            cvs.add(Math.sqrt(ss / (k - 1)) / mean);
        }
        assertThat(cvs.size())
                .as("fibres with at least %d intervals in the window: at 40 Hz over 1.8 s every "
                        + "fibre should have about 70", MIN_INTERVALS)
                .isGreaterThan(300);
        cvs.sort(null);
        return cvs.get(cvs.size() / 2);
    }
}
