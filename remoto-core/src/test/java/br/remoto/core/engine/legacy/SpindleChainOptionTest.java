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
 * The chain fiber of the spindle with the gains of the bag2, through the settings of a scenario
 * ("spindleChain", issue #197): the choice is read, stays in the settings, and without it the spindle
 * is the original's. The spindle itself is checked in
 * {@code br.remoto.core.model.receptor.ChainFiberTest}.
 */
class SpindleChainOptionTest {

    /** A public scenario that integrates the spindle: the imposed perturbation of the ankle. */
    private static final String ANKLE = "legacy-ankle-perturbations";

    @Test
    void theChoiceStaysInTheSettingsAndOnlyWhenItIsNotTheOriginal() throws Exception {
        LegacyConfig base = base();
        assertThat(LegacyConfigurations.load(base).getSpindleChain()).isEqualTo("original");
        assertThat(stored(base)).doesNotContainKey("spindleChain");

        LegacyConfig chosen = with(base, "source");
        Configuration conf = LegacyConfigurations.load(chosen);
        assertThat(conf.getSpindleChain()).isEqualTo("source");
        assertThat(stored(chosen)).containsEntry("spindleChain", "source");
    }

    @Test
    void anUnknownChoiceIsRefused() throws Exception {
        LegacyConfig base = base();
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, "zero")))
                .hasStackTraceContaining("legacy.settings.spindleChain")
                .hasStackTraceContaining("\"zero\"").hasStackTraceContaining("original, source");
        assertThat(LegacySettings.KEYS).contains("spindleChain");
    }

    private static Map<String, Object> stored(LegacyConfig config) throws Exception {
        return LegacyConfigurations.store(LegacyConfigurations.load(config), config).settings();
    }

    private static LegacyConfig base() throws Exception {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", ANKLE + ".json")), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig base, String chain) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put("spindleChain", chain);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
