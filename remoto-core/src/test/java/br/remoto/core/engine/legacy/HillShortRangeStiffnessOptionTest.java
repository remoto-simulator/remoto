package br.remoto.core.engine.legacy;

import br.remoto.core.model.muscle.HillMuscle;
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
 * The short-range stiffness of the Hill muscle as an option (scenario settings
 * "hillShortRangeStiffness", engine {@code srs1}, issue #144), through the engine: the setting reaches
 * the Hill muscle of its nucleus, stays in the settings, and with gamma 0 nothing changes. The force
 * itself is checked in {@code br.remoto.core.model.muscle.HillShortRangeStiffnessTest}.
 */
class HillShortRangeStiffnessOptionTest {

    /** A scenario with Hill muscles and a descending command: the soleus is active. */
    private static final String HILL = "ankle-position-perturbations";
    private static final List<Double> DE_GROOTE = List.of(280.0, 0.0057, 100.0);

    /** Gamma 0 is the original, bit for bit: 300 ms of the scenario with it and without the key. */
    @Test
    void withGammaZeroNothingChanges() throws Exception {
        Recorder missing = run(Map.of());
        Recorder zero = run(Map.of("hillShortRangeStiffness",
                Map.of("SOL", List.of(0.0, 0.0057, 100.0), "MG", List.of(0.0, 0.0057, 100.0))));
        assertThat(zero.outputs).as("gamma 0 is the original, bit for bit").isEqualTo(missing.outputs);
    }

    /**
     * The key reaches the Hill muscle of its nucleus, built as the engine builds it, and no other.
     * That it acts is checked on the muscle itself: in the first 300 ms of the scenario the soleus
     * only shortens, and in shortening the short-range stiffness gives no force.
     */
    @Test
    void theKeyReachesTheMuscleOfItsNucleus() throws Exception {
        Simulation with = simulation(Map.of("hillShortRangeStiffness", Map.of("SOL", DE_GROOTE)));
        HillMuscle sol = ((Hill) with.getMuscle(ReMoto.SOL)).muscle();
        assertThat(sol.shortRangeGamma()).isEqualTo(280);
        assertThat(sol.shortRangeCriticalStretch()).isEqualTo(0.0057);
        assertThat(sol.shortRangeRelaxationMs()).isEqualTo(100);
        assertThat(((Hill) with.getMuscle(ReMoto.MG)).muscle().shortRangeGamma()).isZero();
        assertThat(((Hill) simulation(Map.of()).getMuscle(ReMoto.SOL)).muscle().shortRangeGamma()).isZero();
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(HILL).legacy());
        LegacyConfig with = with(base, Map.of("hillShortRangeStiffness", Map.of("SOL", DE_GROOTE)));
        Configuration conf = LegacyConfigurations.load(with);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("hillShortRangeStiffness"))
                .isEqualTo(Map.of("SOL", DE_GROOTE));
        LegacyConfig zero = with(base, Map.of("hillShortRangeStiffness", Map.of("SOL", List.of(0.0, 0.0057, 100.0))));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(zero), zero).settings())
                .as("gamma 0, the default, is not stored").doesNotContainKey("hillShortRangeStiffness");
        for (Object wrong : List.of(List.of(-1.0, 0.0057, 100.0), List.of(280.0, 0.0, 100.0),
                List.of(280.0, 0.0057, 0.0), List.of(280.0, 0.0057), "280")) {
            assertThatThrownBy(() -> LegacyConfigurations.load(
                    with(base, Map.of("hillShortRangeStiffness", Map.of("SOL", wrong)))))
                    .as("%s", wrong).hasMessageContaining("rigidez de curto alcance");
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

    /** The first 300 ms of the scenario with these settings added. */
    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario(HILL);
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(),
                300.0, base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
