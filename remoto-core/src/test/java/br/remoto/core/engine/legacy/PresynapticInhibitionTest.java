package br.remoto.core.engine.legacy;

import br.remoto.core.model.synapse.PresynapticInhibition;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.PresynapticInhibitionVO;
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
 * Presynaptic inhibition of the Ia terminals (scenario settings "presynapticInhibition", issue #92).
 *
 * <p>The scenario is {@code legacy-h-reflex-conditioned}: a test pulse on the tibial nerve at 20 ms
 * gives the M wave and the H reflex of the soleus, and a conditioning pulse on the common peroneal
 * nerve fires 191 of the Ia afferents of the tibialis anterior. Here the conditioning pulse comes
 * 10 ms before the test pulse, as in the D1 inhibition, and those afferents also inhibit the Ia
 * terminals on the motoneurons of the soleus, after a latency of 1 ms, so the inhibition is there
 * when the test volley reaches the motoneurons.
 */
class PresynapticInhibitionTest {

    private static final String SCENARIO = "legacy-h-reflex-conditioned";

    /** How long (ms) the conditioning pulse comes before the test pulse. */
    private static final double CONDITIONING_MS = 10;

    /** The M wave comes before this instant (ms); the H reflex, after it. */
    private static final double H_FROM_MS = 30;

    @Test
    void withAGainOfZeroNothingChanges() throws Exception {
        Recorder without = run(Map.of(), 1);
        Recorder zero = run(inhibition(0), 1);

        assertThat(zero.outputs.keySet()).isEqualTo(without.outputs.keySet());
        for (String name : without.outputs.keySet()) {
            assertThat(zero.outputs.get(name)).as(name).isEqualTo(without.outputs.get(name));
        }
    }

    /** The H reflex falls as the gain grows, and the M wave, which does not cross the cord, stays. */
    @Test
    void theHReflexFallsWithTheGainAndTheMWaveStays() throws Exception {
        Recorder none = run(Map.of(), 1);
        Recorder half = run(inhibition(0.5), 1);
        Recorder whole = run(inhibition(1), 1);

        double h0 = peakToPeak(series(none, "emg-bruto-SOL", H_FROM_MS, Double.MAX_VALUE));
        double hHalf = peakToPeak(series(half, "emg-bruto-SOL", H_FROM_MS, Double.MAX_VALUE));
        double hWhole = peakToPeak(series(whole, "emg-bruto-SOL", H_FROM_MS, Double.MAX_VALUE));
        System.out.printf("H reflex: %.4f, %.4f, %.4f mV; H spikes %d, %d, %d%n", h0, hHalf, hWhole,
                spikes(none, H_FROM_MS).size(), spikes(half, H_FROM_MS).size(), spikes(whole, H_FROM_MS).size());
        assertThat(h0).isPositive();
        assertThat(hHalf).isLessThan(h0);
        assertThat(hWhole).isLessThan(hHalf);
        assertThat(spikes(whole, H_FROM_MS).size()).isLessThan(spikes(none, H_FROM_MS).size());

        // the M wave: the same spikes and the same EMG before the H reflex
        assertThat(spikesBefore(whole, H_FROM_MS)).isEqualTo(spikesBefore(none, H_FROM_MS)).isNotEmpty();
        assertThat(series(whole, "emg-bruto-SOL", 0, H_FROM_MS)).isNotEmpty()
                .usingRecursiveFieldByFieldElementComparator()
                .isEqualTo(series(none, "emg-bruto-SOL", 0, H_FROM_MS));
    }

    /** With several threads the inhibition gives the same results as the sequential loop, bit for bit. */
    @Test
    void severalThreadsGiveTheSameResults() throws Exception {
        Recorder one = run(inhibition(0.5), 1);
        Recorder four = run(inhibition(0.5), 4);

        for (String name : one.outputs.keySet()) {
            assertThat(four.outputs.get(name)).as(name).isEqualTo(one.outputs.get(name));
        }
    }

    @Test
    void theInhibitionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config();
        LegacyConfig with = with(original, inhibition(0.5));

        Configuration conf = LegacyConfigurations.load(with);
        PresynapticInhibitionVO vo = conf.getPresynapticInhibition(ReMoto.Ia, ReMoto.SOL);
        assertThat(vo.getSource()).isEqualTo("TA:Ia");
        assertThat(vo.getGain()).isEqualTo(0.5);
        assertThat(vo.getLatency()).isEqualTo(1.0);
        assertThat(vo.getTau()).isEqualTo(100.0);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("presynapticInhibition"))
                .isEqualTo(inhibition(0.5).get("presynapticInhibition"));

        // a configuration that only looked at it gains nothing
        Configuration looked = LegacyConfigurations.load(original);
        looked.getPresynapticInhibition(ReMoto.Ia, ReMoto.SOL);
        assertThat(LegacyConfigurations.store(looked, original).settings()).doesNotContainKey("presynapticInhibition");
    }

    @Test
    void invalidValuesAreRefused() throws Exception {
        LegacyConfig original = config();
        List<Map<String, Object>> invalid = List.of(
                Map.of("source", "TA:Ia", "gain", 1.5, "latency", 1, "tau", 100),
                Map.of("source", "TA:Ia", "gain", 0.5, "latency", 0, "tau", 100),
                Map.of("source", "TA:Ia", "gain", 0.5, "latency", 1, "tau", -1),
                Map.of("source", "TA:Iax", "gain", 0.5, "latency", 1, "tau", 100),
                Map.of("source", "TA:Ia", "gain", 0.5, "tau", 100));
        for (Map<String, Object> values : invalid) {
            LegacyConfig with = with(original, Map.of("presynapticInhibition", Map.of("Ia>SOL", values)));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", values)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** The factor of the terminals: one volley of every source neuron removes the gain, which decays. */
    @Test
    void theFactorFollowsTheSpikesOfTheSource() {
        PresynapticInhibition inhibition = new PresynapticInhibition(0.6, 3, 2, 10);
        assertThat(inhibition.factor(100)).isEqualTo(1.0);
        for (int n = 0; n < 3; n++) {
            inhibition.receiveSpike(10);
        }
        assertThat(inhibition.factor(11.99)).as("before the latency").isEqualTo(1.0);
        assertThat(inhibition.factor(12)).isCloseTo(0.4, within(1e-12));
        assertThat(inhibition.factor(22)).isCloseTo(1 - 0.6 * Math.exp(-1), within(1e-12));
        // more spikes than the release: the factor stops at 0
        for (int n = 0; n < 6; n++) {
            inhibition.receiveSpike(12);
        }
        assertThat(inhibition.factor(14)).isEqualTo(0.0);
        // reading is the same at any moment, before or after more spikes come in
        double before = inhibition.factor(15);
        inhibition.receiveSpike(20);
        assertThat(inhibition.factor(15)).isEqualTo(before);
        assertThat(new PresynapticInhibition(0, 5, 1, 10).factor(0)).isEqualTo(1.0);
    }

    // ------------------------------------------------------------------ support

    private static Map<String, Object> inhibition(double gain) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("source", "TA:Ia");
        values.put("gain", gain);
        values.put("latency", 1.0);
        values.put("tau", 100.0);
        return Map.of("presynapticInhibition", Map.of("Ia>SOL", values));
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", SCENARIO + ".json")), Scenario.class);
    }

    private static LegacyConfig config() throws Exception {
        return LegacyJson.toConfig(scenario().legacy());
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** The scenario with these settings and the conditioning pulse 10 ms before the test pulse. */
    private static Recorder run(Map<String, Object> added, int threads) throws Exception {
        Scenario base = scenario();
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Configuration conf = LegacyConfigurations.load(config);
        for (Object o : conf.getAllNerves()) {
            if (o instanceof NerveVO nerve && "CPN".equals(nerve.getCdNerve())) {
                nerve.setTini(nerve.getTini() - CONDITIONING_MS);
            }
        }
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(threads).run(scenario, r);
        return r;
    }

    /** The spikes of the soleus at the terminal after {@code fromMs}, as "time,unit". */
    private static List<String> spikes(Recorder r, double fromMs) {
        return lines(r).stream().filter(l -> Double.parseDouble(l.split(",")[0]) >= fromMs).toList();
    }

    private static List<String> spikesBefore(Recorder r, double untilMs) {
        return lines(r).stream().filter(l -> Double.parseDouble(l.split(",")[0]) < untilMs).toList();
    }

    private static List<String> lines(Recorder r) {
        String csv = r.outputs.get("disparos-SOL");
        assertThat(csv).as("disparos-SOL").isNotNull();
        return csv.lines().skip(1).toList();
    }

    /** The points of a series output in [fromMs, untilMs), as {time, value}. */
    private static List<double[]> series(Recorder r, String name, double fromMs, double untilMs) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        List<double[]> points = new ArrayList<>();
        csv.lines().skip(1).forEach(l -> {
            String[] f = l.split(",");
            double t = Double.parseDouble(f[0]);
            if (t >= fromMs && t < untilMs) {
                points.add(new double[] {t, Double.parseDouble(f[1])});
            }
        });
        return points;
    }

    private static double peakToPeak(List<double[]> points) {
        return points.stream().mapToDouble(p -> p[1]).max().orElseThrow()
                - points.stream().mapToDouble(p -> p[1]).min().orElseThrow();
    }
}
