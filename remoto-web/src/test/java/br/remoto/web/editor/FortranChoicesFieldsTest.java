package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyConfigurations;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NeuronVO;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The settings of the Fortran ReMoto and of ReMoto_AIDP that had no field on the site and were
 * reachable only through the file or pyremoto: the curves of the MUAP (issue #87) and the share of
 * its first-order curve (issue #158), the activation
 * and the acceleration of the Hill muscle (issues #88 and #118), the order of the gamma process of
 * a tract over time (issue #89) and the velocities of the axons drawn from a truncated Gaussian
 * (issue #86).
 */
class FortranChoicesFieldsTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "legacy-full-model.json");

    private static final Scenario COMPLETE = new JsonCodec().read(SCENARIO, Scenario.class);

    private static LegacyEditor editor(LegacyConfig config) {
        return LegacyEditor.open(config, COMPLETE.durationMs(), COMPLETE.stepMs());
    }

    private static LegacyConfig original() {
        return LegacyJson.toConfig(COMPLETE.legacy());
    }

    /** The cell of the screen whose name ends with {@code property}, on the first row whose label has {@code row}. */
    private static ScreenView.Cell cell(LegacyConfig config, String screen, String property, String row) {
        return editor(config).view(screen, Map.of()).sections().stream()
                .flatMap(s -> s.rows().stream())
                .filter(r -> row == null || r.label().contains(row))
                .flatMap(r -> r.cells().stream())
                .filter(c -> c.name().endsWith("." + property))
                .findFirst().orElseThrow(() -> new AssertionError(screen + ": no field " + property));
    }

    private static String field(LegacyConfig config, String screen, String property) {
        return cell(config, screen, property, null).name();
    }

    /** The pool the screen opens on. */
    private static String pool(String screen) {
        return editor(original()).view(screen, Map.of()).selectors().get(0).selected();
    }

    private static List<String> errors(LegacyConfig config, String screen, Map<String, String> form) {
        return editor(config).apply(screen, Map.of(), form);
    }

    /** The scenario after saving the screen with these fields, and nothing else, changed. */
    private static LegacyConfig saved(LegacyConfig config, String screen, Map<String, String> form) {
        LegacyEditor editor = editor(config);
        assertThat(editor.apply(screen, Map.of(), form)).as("the form is accepted").isEmpty();
        return editor.save().config();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> settings(LegacyConfig config) {
        Object settings = LegacyJson.toMap(config).get("settings");
        return settings == null ? Map.of() : (Map<String, Object>) settings;
    }

    private static List<MotorUnitVO> motorUnits(LegacyConfig config, String pool) {
        @SuppressWarnings("unchecked")
        List<MotorUnitVO> types = LegacyConfigurations.load(config).getMotorUnitTypes(pool);
        return types;
    }

    @Test
    void theCurvesOfTheMuapAreOneChoiceForTheMuscle() {
        String name = field(original(), "motorunit", "muapModel");
        assertThat(cell(original(), "motorunit", "muapModel", null).selected()).as("those of the original")
                .isEqualTo(MotorUnitVO.MUAP_REMOTO);

        LegacyConfig fortran = saved(original(), "motorunit", Map.of(name, MotorUnitVO.MUAP_FORTRAN));
        assertThat(settings(fortran)).containsEntry("muapModel", Map.of(pool("motorunit"), "fortran"));
        assertThat(motorUnits(fortran, pool("motorunit"))).as("every type of the muscle").hasSize(3)
                .allSatisfy(mu -> assertThat(mu.getMuapModel()).isEqualTo(MotorUnitVO.MUAP_FORTRAN));
        assertThat(cell(fortran, "motorunit", "muapModel", null).selected()).isEqualTo(MotorUnitVO.MUAP_FORTRAN);

        assertThat(settings(saved(fortran, "motorunit", Map.of(name, MotorUnitVO.MUAP_REMOTO))))
                .doesNotContainKey("muapModel");
    }

    /**
     * The share of the first-order curve of the MUAP is one number for the muscle (issue #158):
     * untouched it shows 0.5, the original, and stores nothing; saved, every type of the muscle gets
     * it; 0.5 stores nothing again, and a share above 1 is refused.
     */
    @Test
    void theShareOfTheFirstOrderCurveIsOneNumberForTheMuscle() {
        String name = field(original(), "motorunit", "muapFirstOrderFraction");
        assertThat(cell(original(), "motorunit", "muapFirstOrderFraction", null).value()).as("the original")
                .isEqualTo("0.5");

        LegacyConfig more = saved(original(), "motorunit", Map.of(name, "0.9"));
        @SuppressWarnings("unchecked")
        Map<String, Object> fractions = (Map<String, Object>) settings(more).get("muapFirstOrderFraction");
        assertThat(fractions).as("only the muscle of the screen").containsOnlyKeys(pool("motorunit"));
        assertThat(((Number) fractions.get(pool("motorunit"))).doubleValue()).isEqualTo(0.9);
        assertThat(motorUnits(more, pool("motorunit"))).as("every type of the muscle").hasSize(3)
                .allSatisfy(mu -> assertThat(mu.getMuapFirstOrderFraction()).isEqualTo(0.9));
        assertThat(cell(more, "motorunit", "muapFirstOrderFraction", null).value()).isEqualTo("0.9");

        assertThat(settings(saved(more, "motorunit", Map.of(name, "0.5")))).doesNotContainKey("muapFirstOrderFraction");
        assertThat(errors(original(), "motorunit", Map.of(name, "1.5"))).singleElement().asString()
                .contains("Share of the first-order curve");
    }

    @Test
    void theActivationAndTheAccelerationOfTheHillMuscleAreOneChoiceForTheMuscle() {
        String muscle = pool("musculotendon");
        LegacyConfig aidp = saved(original(), "musculotendon", Map.of(
                field(original(), "musculotendon", "hillActivation"), MotorUnitVO.HILL_RAIKOVA,
                field(original(), "musculotendon", "hillAcceleration"), MotorUnitVO.HILL_ACCELERATION_FORTRAN));
        assertThat(settings(aidp)).containsEntry("hillActivation", Map.of(muscle, "raikova"))
                .containsEntry("hillAcceleration", Map.of(muscle, "fortran"));
        assertThat(motorUnits(aidp, muscle)).hasSize(3).allSatisfy(mu -> {
            assertThat(mu.getHillActivation()).isEqualTo(MotorUnitVO.HILL_RAIKOVA);
            assertThat(mu.getHillAcceleration()).isEqualTo(MotorUnitVO.HILL_ACCELERATION_FORTRAN);
        });

        LegacyConfig back = saved(aidp, "musculotendon", Map.of(
                field(original(), "musculotendon", "hillActivation"), MotorUnitVO.HILL_SOCDS,
                field(original(), "musculotendon", "hillAcceleration"), MotorUnitVO.HILL_ACCELERATION_REMOTO));
        assertThat(settings(back)).doesNotContainKeys("hillActivation", "hillAcceleration");
    }

    /** Issue #176: the scale of the moment arm is one number for the muscle, and 1 leaves the settings as they were. */
    @Test
    void theScaleOfTheMomentArmIsOneNumberForTheMuscle() {
        String muscle = pool("musculotendon");
        String name = field(original(), "musculotendon", "momentArmScale");
        assertThat(cell(original(), "musculotendon", "momentArmScale", null).value()).as("the original")
                .isIn("1", "1.0");
        LegacyConfig longer = saved(original(), "musculotendon", Map.of(name, "1.25"));
        assertThat(settings(longer).get("momentArmScale")).as("only the muscle of the screen")
                .hasToString("{" + muscle + "=1.25}");
        assertThat(motorUnits(longer, muscle)).hasSize(3)
                .allSatisfy(mu -> assertThat(mu.getMomentArmScale()).isEqualTo(1.25));
        assertThat(settings(saved(longer, "musculotendon", Map.of(name, "1")))).doesNotContainKey("momentArmScale");
        assertThat(settings(saved(original(), "musculotendon", Map.of()))).doesNotContainKey("momentArmScale");
    }

    /** The Hill muscle with the activation of ReMoto_AIDP reads the Raikova-Aladjov twitch, so the screen does not dim it. */
    @Test
    void underTheHillMuscleTheRaikovaTwitchCountsOnlyWithTheRaikovaActivation() {
        LegacyConfig hill = saved(original(), "motorunit", Map.of(field(original(), "motorunit", "cdMuscleModel"), ReMoto.Hill));
        assertThat(cell(hill, "musculotendon", "twitchTension1Raikova", null).idle())
                .as("with the activation of the original").isNotNull();

        LegacyConfig raikova = saved(hill, "musculotendon",
                Map.of(field(hill, "musculotendon", "hillActivation"), MotorUnitVO.HILL_RAIKOVA));
        for (String property : List.of("twitchTension1Raikova", "contractionTime1Raikova", "halfRelaxationTimeRaikova1")) {
            assertThat(cell(raikova, "musculotendon", property, null).idle()).as(property).isNull();
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void theOrderOfATractOverTimeIsKeptAsPairs() {
        String name = field(original(), "input", "orderSeries");
        assertThat(cell(original(), "input", "orderSeries", null).value()).as("the order of the Std").isEmpty();

        LegacyConfig ordered = saved(original(), "input", Map.of(name, "0 10; 2000 1"));
        Map<String, Object> series = (Map<String, Object>) settings(ordered).get("tractOrderSeries");
        assertThat(series).as("only the tract typed").hasSize(1);
        List<List<Number>> points = (List<List<Number>>) series.values().iterator().next();
        assertThat(points.stream().map(p -> p.stream().map(Number::doubleValue).toList()).toList())
                .containsExactly(List.of(0.0, 10.0), List.of(2000.0, 1.0));
        assertThat(cell(ordered, "input", "orderSeries", null).value()).isEqualTo("0 10; 2000 1");

        assertThat(settings(saved(ordered, "input", Map.of(name, "")))).doesNotContainKey("tractOrderSeries");
    }

    @Test
    void anOrderThatIsNotPositiveOrATimeThatGoesBackIsRefused() {
        String name = field(original(), "input", "orderSeries");
        assertThat(errors(original(), "input", Map.of(name, "0 -1"))).hasSize(1);
        assertThat(errors(original(), "input", Map.of(name, "1000 5; 0 2"))).hasSize(1);
        assertThat(errors(original(), "input", Map.of(name, "0 ten"))).hasSize(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void theVelocitiesOfAPoolComeFromOneGaussian() {
        String pool = pool("motoneuron");
        String name = field(original(), "motoneuron", "velocityGaussian");
        LegacyConfig drawn = saved(original(), "motoneuron", Map.of(name, "52 6 40 64"));

        Map<String, Object> velocities = (Map<String, Object>) settings(drawn).get("axonVelocityDistribution");
        assertThat(velocities).containsOnlyKeys(pool);
        Map<String, Object> values = (Map<String, Object>) velocities.get(pool);
        assertThat(List.of("mean", "sd", "min", "max").stream().map(k -> ((Number) values.get(k)).doubleValue()).toList())
                .containsExactly(52.0, 6.0, 40.0, 64.0);
        Configuration conf = LegacyConfigurations.load(drawn);
        assertThat((List<NeuronVO>) conf.getNeuronTypes(pool, ReMoto.MN)).as("every type of the pool")
                .allSatisfy(n -> assertThat(n.getVelocityDistribution()).containsExactly(52, 6, 40, 64));
        assertThat(cell(drawn, "motoneuron", "velocityGaussian", null).value()).isEqualTo("52 6 40 64");

        assertThat(settings(saved(drawn, "motoneuron", Map.of(name, "")))).doesNotContainKey("axonVelocityDistribution");
    }

    @Test
    void aGaussianWithoutFourNumbersOrWithANegativeDeviationIsRefused() {
        String name = field(original(), "motoneuron", "velocityGaussian");
        assertThat(errors(original(), "motoneuron", Map.of(name, "52 6 40"))).singleElement().asString()
                .contains("52 6 40 64");
        assertThat(errors(original(), "motoneuron", Map.of(name, "52 -6 40 64"))).hasSize(1);
        assertThat(errors(original(), "motoneuron", Map.of(name, "52 6 64 40"))).as("the minimum above the maximum")
                .hasSize(1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void eachTypeOfSensoryFiberHasItsOwnGaussian() {
        String pool = pool("sensory");
        String name = cell(original(), "sensory", "velocityGaussian", "Ia").name();
        LegacyConfig drawn = saved(original(), "sensory", Map.of(name, "62 3 55 70"));
        assertThat((Map<String, Object>) settings(drawn).get("axonVelocityDistribution"))
                .containsOnlyKeys(pool + ":Ia");
    }
}
