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
 * The fast component of the depression of the synapses, through the settings of a scenario
 * ("fastDepressionTau" and "fastDepressionVariation", issue #163): the choice is read, stays in the
 * settings only when it is not zero, reaches the depressing synapses, and is refused out of range.
 * The synapse itself is checked in {@code br.remoto.core.model.synapse.SynapseGroupTest}.
 */
class FastDepressionOptionTest {

    /**
     * The pair of pulses over the posterior roots, 50 ms apart, with "D" on the Ia synapses. The tibialis anterior has a
     * second reflex at that interval; the soleus has none since the scenario is on version 5 of the ankle model (issue #194).
     */
    private static final Path PAIR = Path.of("..", "scenarios", "posterior-root-reflexes.json");
    private static final double SECOND_PULSE_MS = 55;
    /** Long enough for the second reflex, whose motoneurons fire by 80 ms. */
    private static final double DURATION_MS = 100;

    @Test
    void theChoiceStaysInTheSettingsOnlyWhenItIsNotZero() throws Exception {
        LegacyConfig base = base();
        Configuration conf = LegacyConfigurations.load(base);
        assertThat(conf.getFastDepressionTau()).isZero();
        assertThat(conf.getFastDepressionVariation()).isZero();
        assertThat(stored(base)).doesNotContainKeys("fastDepressionTau", "fastDepressionVariation");

        LegacyConfig fast = with(base, 300.0, 15.0);
        conf = LegacyConfigurations.load(fast);
        assertThat(conf.getFastDepressionTau()).isEqualTo(300.0);
        assertThat(conf.getFastDepressionVariation()).isEqualTo(15.0);
        assertThat(stored(fast)).containsEntry("fastDepressionTau", 300.0).containsEntry("fastDepressionVariation", 15.0);
        assertThat(LegacySettings.KEYS).contains("fastDepressionTau", "fastDepressionVariation");
    }

    @Test
    void aValueOutOfRangeIsRefused() throws Exception {
        LegacyConfig base = base();
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, 300.0, 100.0)))
                .hasStackTraceContaining("invalid fall of the fast depression");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, -1.0, 15.0)))
                .hasStackTraceContaining("invalid time constant of the fast depression");
    }

    @Test
    void theSecondReflexRecruitsFewerMotoneuronsWithTheFastComponent() throws Exception {
        Recorder stored = run(base());
        long without = secondReflex(stored);
        long fast = secondReflex(run(with(base(), 300.0, 15.0)));
        assertThat(without).as("motoneurons of the tibialis anterior at the second pulse, as stored").isPositive();
        assertThat(fast).isLessThan(without);
        // a fraction of zero is no fast component, whatever the time constant: bit for bit
        assertThat(run(with(base(), 300.0, 0.0)).outputs).isEqualTo(stored.outputs);
    }

    private static long secondReflex(Recorder r) {
        String csv = r.outputs.get("disparos-soma-TA");
        assertThat(csv).isNotNull();
        return csv.lines().skip(1).mapToDouble(l -> Double.parseDouble(l.split(",")[0]))
                .filter(t -> t >= SECOND_PULSE_MS).count();
    }

    private static Recorder run(LegacyConfig config) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(PAIR), Scenario.class);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), DURATION_MS,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    private static Map<String, Object> stored(LegacyConfig config) throws Exception {
        return LegacyConfigurations.store(LegacyConfigurations.load(config), config).settings();
    }

    private static LegacyConfig base() throws Exception {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(Files.readAllBytes(PAIR), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig base, double tau, double variation) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put("fastDepressionTau", tau);
        settings.put("fastDepressionVariation", variation);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
