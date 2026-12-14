package br.remoto.core.engine.legacy;

import br.remoto.core.model.muscle.HillMuscle;
import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.musculotendon.Hill;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The scenario key "hillAcceleration" (issue #118): "nucleus" → "fortran" gives the Hill muscle of
 * that nucleus the acceleration of ReMoto_AIDP, and nothing else; the formula itself is in
 * {@code HillAccelerationTest}. Without the key, or with "remoto", the acceleration of the original.
 */
class HillFortranAccelerationTest {

    /**
     * The key reaches the Hill muscle of its nucleus, built as the engine builds it, and no other.
     * A run is not used: 1500 ms of {@code aidp-force-task-s0} take more than two minutes.
     */
    @Test
    void theKeyReachesTheMuscleOfItsNucleus() throws Exception {
        Simulation with = simulation(Map.of("hillAcceleration", Map.of("SOL", "fortran")));
        assertThat(hill(with, ReMoto.SOL).fortranAcceleration()).isTrue();
        assertThat(hill(with, ReMoto.MG).fortranAcceleration()).isFalse();
        assertThat(hill(simulation(Map.of("hillAcceleration", Map.of("SOL", "remoto"))), ReMoto.SOL)
                .fortranAcceleration()).isFalse();
        assertThat(hill(simulation(Map.of()), ReMoto.SOL).fortranAcceleration()).isFalse();
    }

    @Test
    void theAccelerationStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = LegacyJson.toConfig(scenario().legacy());
        assertThat(original.settings()).as("the scenario does not have the key yet").doesNotContainKey("hillAcceleration");
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("hillAcceleration", Map.of("SOL", "fortran"));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.SOL, ReMoto.S)).getHillAcceleration()).isEqualTo("fortran");
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.SOL, ReMoto.FF)).getHillAcceleration()).isEqualTo("fortran");
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.MG, ReMoto.S)).getHillAcceleration()).isNull();
        assertThat(LegacyConfigurations.store(conf, with).settings().get("hillAcceleration"))
                .isEqualTo(Map.of("SOL", "fortran"));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .doesNotContainKey("hillAcceleration");

        LegacyConfig unknown = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                Map.of("hillAcceleration", Map.of("SOL", "fortan")));
        assertThatThrownBy(() -> LegacyConfigurations.load(unknown)).isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ support

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", "aidp-force-task-s0.json")),
                Scenario.class);
    }

    private static Simulation simulation(Map<String, Object> added) throws Exception {
        Scenario scenario = scenario();
        LegacyConfig original = LegacyJson.toConfig(scenario.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        Configuration conf = LegacyConfigurations.load(
                new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings));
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

    private static HillMuscle hill(Simulation sim, String nucleus) {
        return ((Hill) sim.getMuscle(nucleus)).muscle();
    }
}
