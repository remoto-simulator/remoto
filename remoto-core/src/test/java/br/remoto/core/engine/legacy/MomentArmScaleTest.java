package br.remoto.core.engine.legacy;

import br.remoto.core.model.joint.MusculotendonGeometry;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The scale of the moment arm of a muscle at the ankle, an option of a scenario ("momentArmScale",
 * issue #176, engine {@code mas1}): the arm and the change of length from 0 degrees take the factor.
 */
class MomentArmScaleTest {

    @Test
    void theArmTakesTheFactorAndTheLengthAtNeutralStays() {
        for (String muscle : new String[] {"SOL", "MG", "LG", "TA"}) {
            for (double knee : new double[] {0, 90}) {
                MusculotendonGeometry original = new MusculotendonGeometry(muscle);
                MusculotendonGeometry scaled = new MusculotendonGeometry(muscle, 1.25);
                original.updateLength(0, knee);
                double neutral = original.length();
                for (double angle = -25; angle <= 20; angle += 5) {
                    original.updateLength(angle, knee);
                    original.updateMomentArm(angle, knee);
                    scaled.updateLength(angle, knee);
                    scaled.updateMomentArm(angle, knee);
                    assertThat(scaled.momentArm()).isEqualTo(1.25 * original.momentArm());
                    assertThat(scaled.length() - neutral).isCloseTo(1.25 * (original.length() - neutral), within(1e-15));
                }
                scaled.updateLength(0, knee);
                assertThat(scaled.length()).as("%s at 0 degrees", muscle).isEqualTo(neutral);
            }
        }
    }

    /** The virtual work: the arm of the plantar flexors is minus the slope of the length, scaled or not. */
    @Test
    void theArmStaysTheDerivativeOfTheLength() {
        for (String muscle : new String[] {"SOL", "MG", "LG", "TA"}) {
            for (double scale : new double[] {1, 1.25}) {
                MusculotendonGeometry g = new MusculotendonGeometry(muscle, scale);
                for (double angle = -25; angle <= 20; angle += 5) {
                    g.updateLength(angle + 0.01, 0);
                    double after = g.length();
                    g.updateLength(angle - 0.01, 0);
                    double slope = (after - g.length()) / Math.toRadians(0.02);
                    g.updateMomentArm(angle, 0);
                    assertThat(-g.momentArm()).as("%s at %s degrees", muscle, angle).isCloseTo(slope, within(1e-4));
                }
            }
        }
    }

    @Test
    void theScaleStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = LegacyJson.toConfig(scenario().legacy());
        LegacyConfig with = with(original, Map.of("SOL", 1.25));

        Configuration conf = LegacyConfigurations.load(with);
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.SOL, ReMoto.S)).getMomentArmScale()).isEqualTo(1.25);
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.MG, ReMoto.S)).getMomentArmScale()).isNull();
        assertThat(LegacyConfigurations.store(conf, with).settings().get("momentArmScale")).isEqualTo(Map.of("SOL", 1.25));
        LegacyConfig one = with(original, Map.of("SOL", 1));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(one), one).settings())
                .as("1 is the original").doesNotContainKey("momentArmScale");
        for (Object wrong : new Object[] {0, -1, 3.5}) {
            assertThatThrownBy(() -> LegacyConfigurations.load(with(original, Map.of("SOL", wrong))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** With the SOCDS muscle and a fixed ankle, the spikes and the force stay and the torque takes the factor. */
    @Test
    void theTorqueOfTheIsometricTaskTakesTheFactor() throws Exception {
        Recorder original = run(Map.of());
        Recorder scaled = run(Map.of("SOL", 1.25, "MG", 1.25, "LG", 1.25, "TA", 1.25));
        assertThat(scaled.outputs.get("forca-SOL")).isEqualTo(original.outputs.get("forca-SOL"));
        assertThat(scaled.outputs.get("disparos-SOL")).isEqualTo(original.outputs.get("disparos-SOL"));
        double[] before = values(original.outputs.get("torque"));
        double[] after = values(scaled.outputs.get("torque"));
        assertThat(after).hasSameSizeAs(before);
        double largest = 0;
        for (int i = 0; i < before.length; i++) {
            assertThat(after[i]).isCloseTo(1.25 * before[i], within(1e-9));
            largest = Math.max(largest, Math.abs(before[i]));
        }
        assertThat(largest).as("there is a torque to compare").isGreaterThan(0.1);
    }

    // ------------------------------------------------------------------ support

    private static double[] values(String csv) {
        return csv.lines().skip(1).mapToDouble(l -> Double.parseDouble(l.substring(l.indexOf(',') + 1))).toArray();
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", "projectfr-h-reflex-m-wave.json")),
                Scenario.class);
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> scales) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        if (!scales.isEmpty()) {
            settings.put("momentArmScale", scales);
        }
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    private static Recorder run(Map<String, Object> scales) throws Exception {
        Scenario base = scenario();
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), scales);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), 1, base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine().run(scenario, r);
        return r;
    }
}
