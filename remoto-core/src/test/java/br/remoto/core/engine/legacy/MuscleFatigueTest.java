package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The fatigue of the motor units as an option (scenario settings "muscleFatigue", engine
 * {@code fat1}, issue #105), through the engine: the setting reaches the units of its type, stays in
 * the settings, and without it nothing changes. The model itself, on the full protocol of Burke et
 * al. (1973), is checked in {@code br.remoto.core.model.muscle.FatigueTest}.
 */
class MuscleFatigueTest {

    private static final String FATIGUE = "fatigue-mg-stimulation";

    @Test
    void withoutTheOptionNothingChanges() throws Exception {
        Recorder missing = run("projectfr-h-reflex-m-wave", Map.of(), null);
        Recorder zero = run("projectfr-h-reflex-m-wave",
                Map.of("muscleFatigue", Map.of("SOL:S", 0.0, "SOL:FR", 0.0, "SOL:FF", 0.0)), null);
        assertThat(zero.outputs).as("0 is the original, bit for bit").isEqualTo(missing.outputs);
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario("projectfr-h-reflex-m-wave").legacy());
        LegacyConfig with = with(base, Map.of("muscleFatigue", Map.of("MG:FF", 0.0186)));
        Configuration conf = LegacyConfigurations.load(with);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("muscleFatigue"))
                .isEqualTo(Map.of("MG:FF", 0.0186));
        LegacyConfig zero = with(base, Map.of("muscleFatigue", Map.of("MG:FF", 0.0)));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(zero), zero).settings())
                .as("0, the default, is not stored").doesNotContainKey("muscleFatigue");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("muscleFatigue", Map.of("MG:FF", -0.1)))))
                .hasMessageContaining("fadigabilidade");
    }

    /**
     * The first 3 s of the example scenario, with its fatigue and without it: the trains of 13 pulses
     * at 40 Hz repeat each second, so without fatigue the peak of the third train is that of the
     * second (but for what is left of the twitches of the trains before), and with it the FF unit loses force from train to train, the S unit nearly none.
     */
    @Test
    void theFFUnitsOfTheScenarioLoseForceAndTheSUnitsDoNot() throws Exception {
        Recorder with = run(FATIGUE, Map.of(), 3000.0);
        Recorder without = run(FATIGUE, null, 3000.0);
        double ff = peak(with, "forca-um-MG-18", 2) / peak(without, "forca-um-MG-18", 2);
        double s = peak(with, "forca-um-MG-1", 2) / peak(without, "forca-um-MG-1", 2);
        System.out.printf(Locale.ROOT, "third train, with fatigue over without: FF unit 18 %.4f, S unit 1 %.6f%n", ff, s);
        assertThat(ff).as("the FF unit has lost about 2%% after two trains and a half").isBetween(0.97, 0.99);
        assertThat(s).as("the S unit nearly nothing").isBetween(0.9998, 1.0);
        assertThat(peak(without, "forca-um-MG-18", 2) / peak(without, "forca-um-MG-18", 1))
                .as("without fatigue the trains repeat, but for what is left of the twitches of the trains before")
                .isCloseTo(1, within(1e-3));
    }

    // ------------------------------------------------------------------ support

    /** The peak of {@code name} in second {@code second} (from 0). */
    private static double peak(Recorder r, String name, int second) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        return csv.lines().skip(1).map(l -> l.split(","))
                .filter(f -> Double.parseDouble(f[0]) >= second * 1000 && Double.parseDouble(f[0]) < (second + 1) * 1000)
                .mapToDouble(f -> Double.parseDouble(f[1])).max().orElseThrow();
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /**
     * The scenario with these settings added, or with its fatigue taken away when {@code added} is
     * null, for {@code durationMs} (null: its own).
     */
    private static Recorder run(String id, Map<String, Object> added, Double durationMs) throws Exception {
        Scenario base = scenario(id);
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        LegacyConfig config;
        if (added == null) {
            Map<String, Object> settings = new LinkedHashMap<>(original.settings());
            settings.remove("muscleFatigue");
            config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        } else {
            config = with(original, added);
        }
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(),
                durationMs == null ? base.durationMs() : durationMs, base.stepMs(), Scenario.ENGINE_LEGACY,
                LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
