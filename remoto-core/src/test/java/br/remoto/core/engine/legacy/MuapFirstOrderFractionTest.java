package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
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
 * The fraction of the units whose MUAP has the first-order curve of Hermite-Rodriguez (scenario
 * settings "muapFirstOrderFraction", issue #158, engine {@code mfo1}). The original gives it to half
 * of the units, those of even index; the Fortran draws it with probability 0.5. Without the key, or
 * with 0.5, nothing changes.
 */
class MuapFirstOrderFractionTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";

    /** Without the key the curves alternate by the parity of the index; 0.5 is the same and is not stored. */
    @Test
    void withoutTheKeyTheCurvesAlternateAsInTheOriginal() throws Exception {
        MotorUnit[] units = build(Map.of());
        for (MotorUnit u : units) {
            assertThat(u.unit().hrType()).as("unit %d", u.unit().index())
                    .isEqualTo(u.unit().index() % 2 == 0 ? 1 : 2);
        }
        MotorUnit[] half = build(Map.of("muapFirstOrderFraction", Map.of("SOL", 0.5)));
        for (int i = 0; i < units.length; i++) {
            assertThat(half[i].unit().hrType()).isEqualTo(units[i].unit().hrType());
        }
    }

    /**
     * With the curves of the original, floor(N · fraction) units have the first order, spread evenly:
     * every 20 units in a row hold 17 of them, give or take one, with 0.85.
     */
    @Test
    void withTheOriginalTheShareIsSpreadEvenly() throws Exception {
        MotorUnit[] units = build(Map.of("muapFirstOrderFraction", Map.of("SOL", 0.85)));
        assertThat(units).hasSize(900);
        assertThat(firstOrder(units, 0, units.length)).isEqualTo((int) Math.floor(900 * 0.85));
        for (int from = 0; from + 20 <= units.length; from++) {
            assertThat(firstOrder(units, from, from + 20)).as("units %d to %d", from, from + 19).isBetween(16, 18);
        }
        assertThat(firstOrder(build(Map.of("muapFirstOrderFraction", Map.of("SOL", 1))), 0, 900)).isEqualTo(900);
        assertThat(firstOrder(build(Map.of("muapFirstOrderFraction", Map.of("SOL", 0))), 0, 900)).isZero();
    }

    /**
     * With the curves of the Fortran each unit draws its curve from the same draw as before: the
     * amplitude and the duration of every unit do not change, every unit of the first order with 0.5
     * keeps it, and the share is the fraction within four standard errors.
     */
    @Test
    void withTheFortranTheDrawIsTheSameAndOnlyTheCurveChanges() throws Exception {
        MotorUnit[] half = build(Map.of("muapModel", Map.of("SOL", "fortran")));
        MotorUnit[] more = build(Map.of("muapModel", Map.of("SOL", "fortran"),
                "muapFirstOrderFraction", Map.of("SOL", 0.85)));
        for (int i = 0; i < half.length; i++) {
            assertThat(more[i].getAmpEMG()).isEqualTo(half[i].getAmpEMG());
            assertThat(more[i].getLambdaEMG()).isEqualTo(half[i].getLambdaEMG());
            if (half[i].unit().hrType() == 1) {
                assertThat(more[i].unit().hrType()).isEqualTo(1);
            }
        }
        double share = firstOrder(more, 0, more.length) / (double) more.length;
        assertThat(share).isCloseTo(0.85, within(4 * Math.sqrt(0.85 * 0.15 / 900)));
    }

    /** The fraction changes the EMG of the muscle and nothing else, the table of the units included. */
    @Test
    void theFractionChangesTheEmgAndNothingElse() throws Exception {
        Recorder more = run(Map.of("muapFirstOrderFraction", Map.of("SOL", 0.85)));
        Recorder original = run(Map.of());
        assertThat(more.outputs.keySet()).isEqualTo(original.outputs.keySet());
        for (String name : original.outputs.keySet()) {
            if (!name.contains("emg")) {
                assertThat(more.outputs.get(name)).as(name).isEqualTo(original.outputs.get(name));
            }
        }
        assertThat(more.outputs.get("emg-bruto-SOL")).isNotEqualTo(original.outputs.get("emg-bruto-SOL"));
    }

    @Test
    void theFractionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config();
        Configuration conf = LegacyConfigurations.load(with(original, Map.of("SOL", 0.85)));
        for (Object o : conf.getMotorunitsTypes()) {
            MotorUnitVO mu = (MotorUnitVO) o;
            assertThat(mu.getMuapFirstOrderFraction()).as("%s %s", mu.getCdNucleus(), mu.getType())
                    .isEqualTo(ReMoto.SOL.equals(mu.getCdNucleus()) ? 0.85 : null);
        }
        assertThat(LegacyConfigurations.store(conf, original).settings().get("muapFirstOrderFraction"))
                .isEqualTo(Map.of("SOL", 0.85));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(with(original, Map.of("SOL", 0.5))), original)
                .settings()).as("0.5 is the original").doesNotContainKey("muapFirstOrderFraction");
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .doesNotContainKey("muapFirstOrderFraction");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(original, Map.of("SOL", 1.5))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyConfigurations.load(with(original, Map.of("SOL", -0.1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ support

    private static int firstOrder(MotorUnit[] units, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) {
            n += units[i].unit().hrType() == 1 ? 1 : 0;
        }
        return n;
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> fractions) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("muapFirstOrderFraction", fractions);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", M_WAVE + ".json")), Scenario.class);
    }

    private static LegacyConfig config() throws Exception {
        return LegacyJson.toConfig(scenario().legacy());
    }

    private static LegacyConfig added(Map<String, Object> added) throws Exception {
        LegacyConfig original = config();
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** The units of the soleus, built as the engine builds them, with seed 1. */
    private static MotorUnit[] build(Map<String, Object> added) throws Exception {
        Scenario base = scenario();
        Configuration conf = LegacyConfigurations.load(added(added));
        conf.setTFin(base.durationMs());
        conf.setStep(base.stepMs());
        conf.setStoreResults(false);
        conf.setStoreSignals(true);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "muap");
        Rng.seed(1);
        try {
            sim.createNetwork();
            sim.createJoint();
        } finally {
            Rng.reset();
        }
        return sim.getMuscle(ReMoto.SOL).getMotorunits();
    }

    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario();
        LegacyConfig config = added(added);
        config = LegacyConfigurations.store(LegacyConfigurations.load(config), config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), 1, base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
