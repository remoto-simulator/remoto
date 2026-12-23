package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The spindle without the mass of its intrafusal fibers, through the settings of a scenario
 * ("spindleMass", issue #154): the choice is read, stays in the settings, and without it the spindle
 * is the original's. The spindle itself is checked in
 * {@code br.remoto.core.model.receptor.SpindleMassTest}.
 */
class SpindleMassOptionTest {

    /** A public scenario that integrates the spindle: the imposed perturbation of the ankle. */
    private static final String ANKLE = "ankle-position-perturbations";

    @Test
    void theChoiceStaysInTheSettingsAndOnlyWhenItIsNotTheOriginal() throws Exception {
        LegacyConfig base = base();
        assertThat(LegacyConfigurations.load(base).getSpindleMass()).isEqualTo("original");
        assertThat(stored(base)).doesNotContainKey("spindleMass");

        LegacyConfig without = with(base, "none");
        Configuration conf = LegacyConfigurations.load(without);
        assertThat(conf.getSpindleMass()).isEqualTo("none");
        assertThat(stored(without)).containsEntry("spindleMass", "none");
    }

    @Test
    void anUnknownChoiceIsRefused() throws Exception {
        LegacyConfig base = base();
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, "zero")))
                .hasStackTraceContaining("legacy.settings.spindleMass")
                .hasStackTraceContaining("\"zero\"").hasStackTraceContaining("original, none");
        assertThat(LegacySettings.KEYS).contains("spindleMass");
    }

    private static Map<String, Object> stored(LegacyConfig config) throws Exception {
        return LegacyConfigurations.store(LegacyConfigurations.load(config), config).settings();
    }

    private static LegacyConfig base() throws Exception {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", ANKLE + ".json")), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig base, String mass) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put("spindleMass", mass);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
