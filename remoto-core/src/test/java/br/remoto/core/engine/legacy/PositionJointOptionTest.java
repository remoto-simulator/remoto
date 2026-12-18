package br.remoto.core.engine.legacy;

import br.remoto.core.model.joint.PositionTaskAnkle;
import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.Simulation;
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
 * The external torque on the ankle and the mechanics of the foot in the position task, through the
 * engine (scenario settings "jointTorqueSignal" and "positionJoint", issue #109): the settings reach
 * the joint, stay in the settings, and without them the joint is the original's. The dynamics are
 * checked in {@code br.remoto.core.model.joint.PositionTaskAnkleTest}.
 */
class PositionJointOptionTest {

    /** A public scenario with the position task. */
    private static final String POSITION = "aidp-position-task-s0";

    private static final Map<String, Object> PUSH = Map.of("shape", "series", "tini", 0.0, "tfin", 5000.0,
            "points", List.of(List.of(0.0, 0.0), List.of(2500.0, 0.0), List.of(2500.05, 6.0),
                    List.of(2540.0, 6.0), List.of(2540.05, 2.0), List.of(5000.0, 2.0)));

    @Test
    void withoutTheKeysTheJointIsTheOriginal() throws Exception {
        PositionTaskAnkle ankle = ankle(Map.of());
        assertThat(ankle.jointElasticity()).isEqualTo(PositionTaskAnkle.ORIGINAL_JOINT_ELASTICITY);
        assertThat(ankle.jointViscosity()).isEqualTo(PositionTaskAnkle.ORIGINAL_JOINT_VISCOSITY);
        assertThat(ankle.footInertia()).isEqualTo(PositionTaskAnkle.ORIGINAL_FOOT_INERTIA);
        assertThat(ankle.hasExternalTorque()).isFalse();
        assertThat(ankle(Map.of("jointTorqueSignal", Map.of("shape", "none"))).hasExternalTorque())
                .as("a signal of shape none is no signal").isFalse();
    }

    @Test
    void theKeysReachTheJoint() throws Exception {
        PositionTaskAnkle ankle = ankle(Map.of("positionJoint", Map.of("stiffness", 20, "inertia", 0.02),
                "jointTorqueSignal", PUSH));
        assertThat(ankle.jointElasticity()).isEqualTo(20);
        assertThat(ankle.jointViscosity()).as("left out, the original's")
                .isEqualTo(PositionTaskAnkle.ORIGINAL_JOINT_VISCOSITY);
        assertThat(ankle.footInertia()).isEqualTo(0.02);
        assertThat(ankle.hasExternalTorque()).isTrue();
    }

    @Test
    void theKeysStayInTheSettingsAndComeBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(POSITION).legacy());
        LegacyConfig with = with(base, Map.of("positionJoint", Map.of("stiffness", 20.0, "viscosity", 0.5,
                "inertia", 0.02), "jointTorqueSignal", PUSH));
        Map<String, Object> stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with).settings();
        assertThat(stored.get("positionJoint")).isEqualTo(Map.of("stiffness", 20.0, "viscosity", 0.5, "inertia", 0.02));
        assertThat(((Map<?, ?>) stored.get("jointTorqueSignal")).get("shape")).isEqualTo("series");
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(base), base).settings())
                .doesNotContainKeys("positionJoint", "jointTorqueSignal");
    }

    @Test
    void aNegativeStiffnessOrViscosityOrANullInertiaIsRefused() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(POSITION).legacy());
        for (Map<String, Object> wrong : List.of(Map.<String, Object>of("stiffness", -1.0),
                Map.<String, Object>of("viscosity", -0.1), Map.<String, Object>of("inertia", 0.0))) {
            assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("positionJoint", wrong))))
                    .as("%s", wrong).hasMessageContaining("positionJoint." + wrong.keySet().iterator().next());
        }
    }

    @Test
    void theFieldsOfThePositionJointAreKnown() {
        assertThat(LegacySettings.fieldsAt(List.of("positionJoint")))
                .containsExactlyInAnyOrder("stiffness", "viscosity", "inertia");
        assertThat(LegacySettings.KEYS).contains("positionJoint", "jointTorqueSignal");
        assertThat(LegacySettings.fieldsAt(List.of("jointTorqueSignal"))).contains("shape", "points");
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

    /** The joint of the scenario with these settings added, built but not run. */
    private static PositionTaskAnkle ankle(Map<String, Object> added) throws Exception {
        Scenario scenario = scenario(POSITION);
        Configuration conf = LegacyConfigurations.load(with(LegacyJson.toConfig(scenario.legacy()), added));
        conf.setStep(scenario.stepMs());
        conf.setTFin(100);
        Rng.seed(scenario.seed());
        try {
            Simulation sim = new Simulation(conf, "position");
            sim.createNetwork();
            sim.createJoint();
            return sim.getJoint().getAnkleModel3().ankle();
        } finally {
            Rng.reset();
        }
    }
}
