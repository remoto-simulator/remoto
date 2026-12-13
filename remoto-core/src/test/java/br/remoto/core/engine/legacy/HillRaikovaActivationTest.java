package br.remoto.core.engine.legacy;

import br.remoto.core.model.muscle.HillMuscle;
import br.remoto.core.model.muscle.MotorUnit;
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
import static org.assertj.core.api.Assertions.within;

/**
 * The activation of the Hill muscle of ReMoto_AIDP (scenario settings "hillActivation", issue #88),
 * as {@code MuscularActivation.f90} and {@code MuscleHill.f90} with {@code activationModel Raikova}:
 * each spike adds the twitch of Raikova and Aladjov {@code p·d^m·e^(−k·d)}, which peaks at 1 at the
 * contraction time Tc, while {@code d < 10·Thr}; the sum goes through
 * {@code 2/(1 + e^(−b·sum)) − 1}, and the activation of each type is the sum of the saturations
 * times peak times twitch–tetanus ratio, over the sum of peak times ratio of every unit.
 *
 * <p>The twitches of one or two units are compared with the formula written here again, and the
 * network of {@code aidp-force-task-s0}, the force task of the study, shows that the key reaches its
 * muscle.
 */
class HillRaikovaActivationTest {

    private static final HillMuscle.Parameters SOL = new HillMuscle.Parameters(0.049, 28.3, 0.28, 3586, 0.526, 0.005, 5);
    private static final double TC = 100;
    private static final double THR = 310;
    private static final double B = 1.5;

    /** One spike: at Tc the twitch is 1, and the activation the saturation of 1. */
    @Test
    void oneSpikeGivesTheSaturatedTwitch() {
        HillMuscle muscle = muscle(unit(1, "S", 2, 1.5746, 0));
        for (double t : new double[] {50, TC, 250, 1000}) {
            muscle.step(t);
            assertThat(muscle.activationNormSType()).as("t = %s ms", t)
                    .isCloseTo(2 / (1 + Math.exp(-B * twitch(t))) - 1, within(1e-12));
            assertThat(muscle.activationNormFType()).isZero();
        }
        assertThat(twitch(TC)).as("the twitch peaks at 1 at Tc").isCloseTo(1, within(1e-12));
        assertThat(twitch(TC - 1)).isLessThan(1);
        assertThat(twitch(TC + 1)).isLessThan(1);
    }

    /** The spikes add before the saturation; a spike counts while it is under 10 half relaxations. */
    @Test
    void theSpikesAddInsideTheWindow() {
        HillMuscle muscle = muscle(unit(1, "S", 2, 1.5746, 0, 50));
        muscle.step(150);
        assertThat(muscle.activationNormSType())
                .isCloseTo(2 / (1 + Math.exp(-B * (twitch(150) + twitch(100)))) - 1, within(1e-12));

        muscle.step(10 * THR - 1);
        assertThat(muscle.activationNormSType()).as("both still count")
                .isCloseTo(2 / (1 + Math.exp(-B * (twitch(10 * THR - 1) + twitch(10 * THR - 51)))) - 1, within(1e-12));
        muscle.step(10 * THR + 1);
        assertThat(muscle.activationNormSType()).as("the first left the window")
                .isCloseTo(2 / (1 + Math.exp(-B * twitch(10 * THR - 49))) - 1, within(1e-12));
        muscle.step(10 * THR + 51);
        assertThat(muscle.activationNormSType()).isZero();
    }

    /** S units go to the first type, FR and FF to the second, both over the sum of every unit. */
    @Test
    void eachTypeOverEveryUnit() {
        HillMuscle muscle = muscle(unit(1, "S", 2, 1.5, 0), unit(2, "FR", 6, 2.5));
        muscle.step(TC);
        double max = 2 * 1.5 + 6 * 2.5;
        assertThat(muscle.activationNormSType()).isCloseTo((2 / (1 + Math.exp(-B)) - 1) * 2 * 1.5 / max, within(1e-12));
        assertThat(muscle.activationNormFType()).isZero();
        assertThat(muscle.activationNorm()).isEqualTo(muscle.activationNormSType());
    }

    /**
     * The key reaches the Hill muscle of its nucleus, built as the engine builds it, and no other.
     * A run is not used: 1500 ms of {@code aidp-force-task-s0} take more than two minutes.
     */
    @Test
    void theKeyReachesTheMuscleOfItsNucleus() throws Exception {
        assertThat(hill(Map.of("hillActivation", Map.of("SOL", "raikova"))).raikovaActivation()).isTrue();
        assertThat(hill(Map.of("hillActivation", Map.of("SOL", "socds"))).raikovaActivation()).isFalse();
        assertThat(hill(Map.of()).raikovaActivation()).isFalse();
    }

    @Test
    void theActivationStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = withoutActivation(LegacyJson.toConfig(scenario().legacy()));
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("hillActivation", Map.of("SOL", "raikova"));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        assertThat(((MotorUnitVO) conf.getMotorUnitType(ReMoto.SOL, ReMoto.S)).getHillActivation()).isEqualTo("raikova");
        assertThat(LegacyConfigurations.store(conf, with).settings().get("hillActivation")).isEqualTo(Map.of("SOL", "raikova"));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .doesNotContainKey("hillActivation");

        LegacyConfig unknown = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                Map.of("hillActivation", Map.of("SOL", "raikov")));
        assertThatThrownBy(() -> LegacyConfigurations.load(unknown)).isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ support

    /** The twitch of Raikova and Aladjov written from the Fortran, with Tc and Thr of the test. */
    private static double twitch(double d) {
        double k = Math.log(2) / (-TC * Math.log(THR / TC) + THR - TC);
        double p = Math.exp(-k * TC * Math.log(TC) + k * TC);
        return p * Math.pow(d, k * TC) * Math.exp(-k * d);
    }

    private static MotorUnit unit(int index, String type, double peak, double twTet, double... spikes) {
        MotorUnit unit = new MotorUnit(index, type, "SOL-" + type + "-" + index, new MotorUnit.EndPlate() {
            public int size() {
                return spikes.length;
            }

            public double spike(int i) {
                return spikes[i];
            }
        });
        unit.setGpeakRaikova(peak);
        unit.setTwTetRaikova(twTet);
        unit.setTpeakRaikova(TC);
        unit.setTHalfRaikova(THR);
        unit.setBRaikova(B);
        return unit;
    }

    private static HillMuscle muscle(MotorUnit... units) {
        HillMuscle muscle = new HillMuscle("SOL", units, SOL, 0.05, 0.05, () -> 0);
        muscle.setInitialLengthNorm();
        muscle.setRaikovaActivation(true);
        assertThat(muscle.raikovaActivation()).isTrue();
        return muscle;
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", "aidp-force-task-s0.json")),
                Scenario.class);
    }

    /**
     * The scenario without the key: since issue #85 it has the activation of Raikova in its three
     * muscles, as ReMoto_AIDP, and these tests set the key themselves.
     */
    private static LegacyConfig withoutActivation(LegacyConfig config) {
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.remove("hillActivation");
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    private static HillMuscle hill(Map<String, Object> added) throws Exception {
        Scenario scenario = scenario();
        LegacyConfig original = withoutActivation(LegacyJson.toConfig(scenario.legacy()));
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
            return ((Hill) sim.getMuscle(ReMoto.SOL)).muscle();
        } finally {
            Rng.reset();
        }
    }

}
