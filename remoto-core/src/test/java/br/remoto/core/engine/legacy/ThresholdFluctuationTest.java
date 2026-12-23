package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.ThresholdFluctuation;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The fluctuation of the threshold of each axon from one stimulus to the next (scenario settings
 * "nerveStimulus", {@code thresholdFluctuation}, issue #127; "The threshold of the axon from one
 * stimulus to the next" in MODEL-NOTES.md). The runs are those of {@code legacy-h-reflex-m-wave},
 * one pulse of 1 ms on the posterior tibial nerve at 5 ms, with the seed of the subject fixed
 * (issue #123), so the threshold of each axon is the same in every run and only the seed of the run,
 * which draws the fluctuation, changes.
 */
class ThresholdFluctuationTest {

    private static final String M_WAVE = "legacy-h-reflex-m-wave";

    /** The probability of a response against the intensity is the cumulative Gaussian of Hales et al. (2004). */
    @Test
    void theResponseFollowsTheCumulativeGaussian() {
        ThresholdFluctuation axon = new ThresholdFluctuation(ThresholdFluctuation.HALES_2004, new Random(1));
        int stimulus = 0, n = 20_000;
        for (double z : new double[] {-2, -1, 0, 1, 2}) {
            double intensity = 10 * (1 + z * ThresholdFluctuation.HALES_2004);
            int fired = 0;
            for (int i = 0; i < n; i++) {
                fired += axon.seen(intensity, ++stimulus) > 10 ? 1 : 0;
            }
            double p = cumulative(z);
            assertThat(fired / (double) n).as("at the mean threshold %+.0f SD", z)
                    .isCloseTo(p, within(4.5 * Math.sqrt(p * (1 - p) / n)));
        }
    }

    /** One threshold for the whole of a stimulus, and another for the next. */
    @Test
    void theThresholdStaysDuringAStimulus() {
        ThresholdFluctuation axon = new ThresholdFluctuation(0.0165, new Random(1));
        double first = axon.seen(10, 1);
        assertThat(axon.seen(10, 1)).isEqualTo(first);
        assertThat(axon.seen(5, 1)).isCloseTo(first / 2, within(1e-12));
        assertThat(axon.seen(10, 2)).isNotEqualTo(first);
    }

    @Test
    void withoutTheOptionNothingChanges() throws Exception {
        assertThat(run(12, 0.0, 1).outputs).as("0 is the original, bit for bit").isEqualTo(run(12, null, 1).outputs);
    }

    /** Far above every threshold no axon alternates, and the option changes no other draw. */
    @Test
    void theFluctuationChangesNoOtherDraw() throws Exception {
        assertThat(run(60, 0.0165, 1).outputs).isEqualTo(run(60, null, 1).outputs);
    }

    /** Near the thresholds the same stimulus recruits other axons at each run, as many as the Gaussian says. */
    @Test
    void theSameStimulusRecruitsOtherAxonsAtEachTime() throws Exception {
        double spread = 0.0165, intensity = 12;
        Recorder still = run(intensity, null, 1);
        assertThat(units(run(intensity, null, 2))).as("without the option, the axons of the subject do not change")
                .isEqualTo(units(still));
        Map<Integer, Double> thresholds = thresholds(still);
        double expected = 0, variance = 0;
        for (double threshold : thresholds.values()) {
            double p = cumulative((intensity - threshold) / (spread * threshold));
            expected += p;
            variance += p * (1 - p);
        }
        int seeds = 6;
        double mean = 0;
        TreeSet<Integer> first = null, always = null, ever = new TreeSet<>();
        for (int seed = 1; seed <= seeds; seed++) {
            TreeSet<Integer> units = units(run(intensity, spread, seed));
            mean += units.size() / (double) seeds;
            ever.addAll(units);
            if (always == null) {
                first = units;
                always = new TreeSet<>(units);
            } else {
                always.retainAll(units);
            }
        }
        System.out.printf("%.1f mA: %d axons without the fluctuation; %.1f with it (expected %.1f), %d always, %d ever%n",
                intensity, units(still).size(), mean, expected, always.size(), ever.size());
        assertThat(mean).isCloseTo(expected, within(4.5 * Math.sqrt(variance / seeds)));
        assertThat(ever.size()).as("some axons alternate").isGreaterThan(always.size());
        assertThat(units(run(intensity, spread, 1))).as("the same seed draws the same fluctuation").isEqualTo(first);
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario().legacy());
        LegacyConfig with = with(base, Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdFluctuation", 0.0165))));
        Map<?, ?> stored = (Map<?, ?>) LegacyConfigurations.store(LegacyConfigurations.load(with), with).settings()
                .get("nerveStimulus");
        assertThat(((Map<?, ?>) stored.get("PTN")).get("thresholdFluctuation")).isEqualTo(0.0165);
        LegacyConfig zero = with(base, Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdFluctuation", 0.0))));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(zero), zero).settings())
                .as("0, the default, is not stored").doesNotContainKey("nerveStimulus");
        for (double wrong : new double[] {-0.01, 1}) {
            assertThatThrownBy(() -> LegacyConfigurations.load(
                    with(base, Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdFluctuation", wrong))))))
                    .hasMessageContaining("fluctuation of the threshold");
        }
    }

    // ------------------------------------------------------------------ support

    /** The standard normal cumulative distribution, by the integral of the density. */
    private static double cumulative(double z) {
        if (z < -8) {
            return 0;
        }
        if (z > 8) {
            return 1;
        }
        int n = 2000;
        double h = z / n, sum = 0;
        for (int i = 0; i < n; i++) {
            double x = (i + 0.5) * h;
            sum += Math.exp(-x * x / 2) * h;
        }
        return 0.5 + sum / Math.sqrt(2 * Math.PI);
    }

    /** The units of the soleus of the M wave, which is over 25 ms after the start of the run. */
    private static TreeSet<Integer> units(Recorder r) {
        TreeSet<Integer> units = new TreeSet<>();
        r.outputs.get("disparos-SOL").lines().skip(1).map(l -> l.split(","))
                .filter(f -> Double.parseDouble(f[0]) < 25).forEach(f -> units.add(Integer.parseInt(f[1].trim())));
        return units;
    }

    private static Map<Integer, Double> thresholds(Recorder r) {
        String csv = r.outputs.get("tabela-motoneuronios-SOL");
        List<String> header = List.of(csv.lines().findFirst().orElseThrow().split(","));
        int unit = header.indexOf("unidade"), threshold = header.indexOf("limiar_axonio[mA]");
        assertThat(threshold).as("the column of the threshold in %s", header).isNotNegative();
        Map<Integer, Double> thresholds = new TreeMap<>();
        csv.lines().skip(1).map(l -> l.split(",")).forEach(f ->
                thresholds.put(Integer.parseInt(f[unit].trim()), Double.parseDouble(f[threshold])));
        return thresholds;
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", M_WAVE + ".json")), Scenario.class);
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** One pulse at this intensity on the axons of the subject of seed 1; {@code spread} null for no option. */
    private static Recorder run(double intensity, Double spread, long seed) throws Exception {
        Scenario base = scenario();
        Map<String, Object> added = new LinkedHashMap<>(Map.of("subjectSeed", 1));
        if (spread != null) {
            added.put("nerveStimulus", Map.of("PTN", Map.of("thresholdFluctuation", spread)));
        }
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Configuration conf = LegacyConfigurations.load(config);
        conf.getAllNerves().forEach(n -> {
            if (((NerveVO) n).isActive()) {
                ((NerveVO) n).setAmp(intensity);
            }
        });
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed, base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
