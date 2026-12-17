package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The temperature and the size of the limb on the Nerve Stimulation screen (issue #124): the
 * temperature of the skin and that of the nodes of each nerve, which the scenario keeps in its
 * settings, and a factor for the distances of the nerves, applied once on saving. Before, the three
 * were reachable only through the file or pyremoto ({@code Scenario.scale_nerves}). Each shows the
 * value the engine uses when the scenario has none, 32 °C, 36 °C and 1.0, and saving it writes
 * nothing (issue #140).
 */
class LimbFieldsTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "projectfr-h-reflex-m-wave.json");

    private static final Scenario H_REFLEX = new JsonCodec().read(SCENARIO, Scenario.class);

    private static LegacyEditor editor(LegacyConfig config) {
        return LegacyEditor.open(config, H_REFLEX.durationMs(), H_REFLEX.stepMs());
    }

    private static LegacyConfig original() {
        return LegacyJson.toConfig(H_REFLEX.legacy());
    }

    /** The name of the field of the screen whose name ends with {@code property}, on the row of {@code row}. */
    private static String field(LegacyConfig config, String property, String row) {
        return editor(config).view("stimulation", Map.of()).sections().stream()
                .flatMap(s -> s.rows().stream())
                .filter(r -> row == null || r.label().contains(row))
                .flatMap(r -> r.cells().stream())
                .map(ScreenView.Cell::name)
                .filter(n -> n.endsWith("." + property))
                .findFirst().orElseThrow(() -> new AssertionError("no field " + property));
    }

    private static String value(LegacyConfig config, String name) {
        return editor(config).view("stimulation", Map.of()).sections().stream()
                .flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                .filter(c -> c.name().equals(name)).findFirst().orElseThrow().value();
    }

    /** The scenario after saving the screen with these fields, and nothing else, changed. */
    private static LegacyConfig saved(LegacyConfig config, Map<String, String> form) {
        LegacyEditor editor = editor(config);
        List<String> errors = editor.apply("stimulation", Map.of(), form);
        assertThat(errors).as("the form is accepted").isEmpty();
        return editor.save().config();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> settings(LegacyConfig config) {
        Object settings = LegacyJson.toMap(config).get("settings");
        return settings == null ? Map.of() : (Map<String, Object>) settings;
    }

    /** A number of the settings, which the file keeps as a BigDecimal. */
    private static double number(Object value) {
        return ((Number) value).doubleValue();
    }

    /** STIMULUS_SPINAL_ENTRY and STIMULUS_END_PLATE of each nerve, in the order of the table. */
    private static Map<String, double[]> distances(LegacyConfig config) {
        LegacyConfig.Table nerves = config.tables().get("NERVE");
        int code = nerves.columns().indexOf("CD_NERVE");
        int spinal = nerves.columns().indexOf("STIMULUS_SPINAL_ENTRY");
        int plate = nerves.columns().indexOf("STIMULUS_END_PLATE");
        Map<String, double[]> out = new LinkedHashMap<>();
        for (List<Object> row : nerves.rows()) {
            out.put(row.get(code).toString(), new double[]{((Number) row.get(spinal)).doubleValue(),
                    ((Number) row.get(plate)).doubleValue()});
        }
        return out;
    }

    @Test
    void theSkinTemperatureIsKeptAndAnEmptyFieldTakesItOut() {
        String name = field(original(), "skinTemperature", null);
        assertThat(value(original(), name)).as("the scenario has none: the field shows 32 °C").isEqualTo("32.0");

        LegacyConfig warm = saved(original(), Map.of(name, "28"));
        assertThat(number(settings(warm).get("skinTemperature"))).isEqualTo(28.0);
        assertThat(value(warm, name)).isEqualTo("28.0");

        LegacyConfig back = saved(warm, Map.of(name, ""));
        assertThat(settings(back)).doesNotContainKey("skinTemperature");
        assertThat(value(back, name)).isEqualTo("32.0");
    }

    /** The default shown, saved as it is, keeps no value: the scenario stays as a save without changes. */
    @Test
    void theDefaultTemperatureOfTheSkinIsNotWritten() {
        String name = field(original(), "skinTemperature", null);
        for (String typed : List.of("32", "32.0", "32,0")) {
            assertThat(settings(saved(original(), Map.of(name, typed)))).as(typed)
                    .isEqualTo(settings(saved(original(), Map.of())))
                    .doesNotContainKey("skinTemperature");
        }
        LegacyConfig warm = saved(original(), Map.of(name, "28"));
        assertThat(settings(saved(warm, Map.of(name, "32.0")))).as("back to the default")
                .doesNotContainKey("skinTemperature");
    }

    @Test
    void aSkinTemperatureOutsideFifteenToFortyFiveIsRefused() {
        LegacyEditor editor = editor(original());
        List<String> errors = editor.apply("stimulation", Map.of(),
                Map.of(field(original(), "skinTemperature", null), "50"));
        assertThat(errors).singleElement().asString().contains("50").contains("15").contains("45");
    }

    @Test
    @SuppressWarnings("unchecked")
    void theTemperatureOfTheNodesIsKeptPerNerveWithTheNode() {
        String threshold = field(original(), "thresholdModel", "PTN");
        String name = field(original(), "nodeTemperature", "PTN");
        LegacyConfig node = saved(original(), Map.of(threshold, "node"));
        LegacyConfig cold = saved(node, Map.of(name, "30"));

        Map<String, Object> stimulus = (Map<String, Object>) settings(cold).get("nerveStimulus");
        assertThat(stimulus).as("only the nerve typed").containsOnlyKeys("PTN");
        Map<String, Object> ptn = (Map<String, Object>) stimulus.get("PTN");
        assertThat(number(ptn.get("temperature"))).isEqualTo(30.0);
        assertThat(ptn).containsEntry("thresholdModel", "node");

        assertThat((Map<String, Object>) ((Map<String, Object>) settings(saved(cold, Map.of(name, "")))
                .get("nerveStimulus")).get("PTN")).as("empty, 36 °C").doesNotContainKey("temperature");

        assertThat(value(node, name)).as("none: the field shows 36 °C").isEqualTo("36.0");
        assertThat((Map<String, Object>) ((Map<String, Object>) settings(saved(cold, Map.of(name, "36.0")))
                .get("nerveStimulus")).get("PTN")).as("the default, not written").doesNotContainKey("temperature");
    }

    /** The engine refuses a temperature of the nodes under another threshold, so the screen does not keep it. */
    @Test
    void underAnotherThresholdTheTemperatureOfTheNodesIsNotKept() {
        LegacyConfig current = saved(original(), Map.of(field(original(), "nodeTemperature", "PTN"), "30"));
        assertThat(settings(current)).doesNotContainKey("nerveStimulus");
        // and the scenario still loads: a temperature under the threshold "current" would be refused
        assertThat(br.remoto.core.engine.legacy.LegacyConfigurations.load(current).getNerves()).isNotEmpty();
    }

    @Test
    void theScaleMultipliesEveryDistanceOnceAndIsNotKept() {
        String scale = field(original(), "distanceScale", null);
        Map<String, double[]> before = distances(original());

        LegacyConfig taller = saved(original(), Map.of(scale, "1.25"));
        Map<String, double[]> after = distances(taller);
        assertThat(after).hasSameSizeAs(before);
        before.forEach((nerve, d) -> {
            assertThat(after.get(nerve)[0]).as("%s to the spinal entry", nerve).isCloseTo(1.25 * d[0], within(1e-12));
            assertThat(after.get(nerve)[1]).as("%s to the end plate", nerve).isCloseTo(1.25 * d[1], within(1e-12));
        });
        assertThat(value(original(), scale)).as("the field shows 1.0").isEqualTo("1.0");
        assertThat(value(taller, scale)).as("the factor is not kept: the field shows 1.0 again").isEqualTo("1.0");
        assertThat(settings(taller)).as("nor written anywhere: the settings of a save without changes")
                .isEqualTo(settings(saved(original(), Map.of())));

        // saved again with the field empty, or at 1.0 as it shows, the distances stay as the factor left them
        assertThat(distances(saved(taller, Map.of(scale, "")))).usingRecursiveComparison().isEqualTo(after);
        assertThat(distances(saved(taller, Map.of(scale, "1.0")))).usingRecursiveComparison().isEqualTo(after);
    }

    @Test
    void theScaleAppliesToTheDistancesTypedInTheSameSave() {
        String spinal = field(original(), "stimulusSpinalEntry", "PTN");
        LegacyConfig typed = saved(original(), Map.of(spinal, "0.5",
                field(original(), "distanceScale", null), "2"));
        assertThat(distances(typed).get("PTN")[0]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void aScaleOfZeroOrLessIsRefused() {
        LegacyEditor editor = editor(original());
        assertThat(editor.apply("stimulation", Map.of(), Map.of(field(original(), "distanceScale", null), "0")))
                .hasSize(1);
    }
}
