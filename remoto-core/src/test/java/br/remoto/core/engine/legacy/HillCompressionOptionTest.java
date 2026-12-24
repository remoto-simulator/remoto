package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.musculotendon.Hill;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The force that resists the compression of the fibers of the Hill muscle as an option (scenario
 * settings "hillCompression", engine {@code cmp1}, issue #209), through the engine: the setting reaches
 * the Hill muscle of its nucleus, stays in the settings, and with strength 0, or with fibers that stay
 * above its length, nothing changes. The force itself is checked in
 * {@code br.remoto.core.model.muscle.HillCompressionTest}.
 */
class HillCompressionOptionTest {

    /** A scenario with Hill muscles and a descending command: the soleus is active. */
    private static final String HILL = "legacy-ankle-perturbations";
    private static final List<Double> CHENG = List.of(0.020, 21.0, 0.70);

    /**
     * 100 ms of the scenario without the key and with the values of the source: the fibers stay above
     * 0.70 of the optimal length, where the force is 0, and the two are the same, bit for bit. With a
     * length of 1.1 the same strength changes the run. Strength 0 is no key at all (below).
     */
    @Test
    void whereTheForceIsZeroNothingChanges() throws Exception {
        Recorder missing = run(Map.of());
        assertThat(run(Map.of("hillCompression", Map.of("SOL", CHENG, "MG", CHENG))).outputs)
                .isEqualTo(missing.outputs);
        assertThat(run(Map.of("hillCompression", Map.of("SOL", List.of(0.020, 21.0, 1.1)))).outputs)
                .isNotEqualTo(missing.outputs);
    }

    /** The key reaches the Hill muscle of its nucleus, built as the engine builds it, and no other. */
    @Test
    void theKeyReachesTheMuscleOfItsNucleus() throws Exception {
        Simulation with = simulation(Map.of("hillCompression", Map.of("SOL", CHENG)));
        assertThat(((Hill) with.getMuscle(ReMoto.SOL)).muscle().compression()).containsExactly(0.020, 21, 0.70);
        assertThat(((Hill) with.getMuscle(ReMoto.MG)).muscle().compression()).containsExactly(0, 0, 0);
        assertThat(((Hill) simulation(Map.of()).getMuscle(ReMoto.SOL)).muscle().compression()).containsExactly(0, 0, 0);
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(HILL).legacy());
        LegacyConfig with = with(base, Map.of("hillCompression", Map.of("SOL", CHENG)));
        Configuration conf = LegacyConfigurations.load(with);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("hillCompression"))
                .isEqualTo(Map.of("SOL", CHENG));
        LegacyConfig zero = with(base, Map.of("hillCompression", Map.of("SOL", List.of(0.0, 21.0, 0.70))));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(zero), zero).settings())
                .as("strength 0, the default, is not stored").doesNotContainKey("hillCompression");
        for (Object wrong : List.of(List.of(-0.020, 21.0, 0.70), List.of(0.020, -21.0, 0.70),
                List.of(0.020, 21.0, 0.0), List.of(0.020, 21.0), "0.020")) {
            assertThatThrownBy(() -> LegacyConfigurations.load(
                    with(base, Map.of("hillCompression", Map.of("SOL", wrong)))))
                    .as("%s", wrong).hasMessageContaining("compression of the fibers");
        }
    }

    // ------------------------------------------------------------------ support

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** The simulation of the scenario with these settings added, built but not run. */
    private static Simulation simulation(Map<String, Object> added) throws Exception {
        Scenario scenario = scenario(HILL);
        Configuration conf = LegacyConfigurations.load(with(LegacyJson.toConfig(scenario.legacy()), added));
        conf.setStep(scenario.stepMs());
        conf.setTFin(100);
        Rng.seed(scenario.seed());
        try {
            Simulation sim = new Simulation(conf, "hill");
            sim.createNetwork();
            sim.createJoint();
            return sim;
        } finally {
            Rng.reset();
        }
    }

    /** The first 100 ms of the scenario with these settings added. */
    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario(HILL);
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(),
                100.0, base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
