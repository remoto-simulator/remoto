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

/**
 * The reference of the recurrent discharge on the Motoneurons screen (issue #139): beside the
 * probability, the choice of Fisher (1978), Liu et al. (2020) or another value. Choosing a reference
 * writes the value measured for it in the pool; posting back the reference shown leaves the number
 * typed; a reference the pool has no value for is refused. The reference is not stored: the screen
 * shows the one whose value the probability has.
 */
class FWaveReferenceTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private static Scenario scenario(String id) {
        return new JsonCodec().read(SCENARIOS.resolve(id + ".json"), Scenario.class);
    }

    private static final Scenario H_REFLEX = scenario("projectfr-h-reflex-m-wave");

    private static LegacyEditor editor(LegacyConfig config) {
        return LegacyEditor.open(config, H_REFLEX.durationMs(), H_REFLEX.stepMs());
    }

    private static LegacyConfig original() {
        return LegacyJson.toConfig(H_REFLEX.legacy());
    }

    private static List<ScreenView.Cell> cells(LegacyConfig config, String pool) {
        return editor(config).view("motoneuron", Map.of("pool", pool)).sections().stream()
                .flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream()).toList();
    }

    private static ScreenView.Cell cell(LegacyConfig config, String pool, String property) {
        return cells(config, pool).stream().filter(c -> c.name().endsWith("." + property)).findFirst()
                .orElseThrow(() -> new AssertionError("no field " + property));
    }

    /** The screen as the browser posts it, untouched, with {@code changes} on top. */
    private static Map<String, String> form(LegacyConfig config, String pool, Map<String, String> changes) {
        Map<String, String> form = new LinkedHashMap<>();
        for (ScreenView.Cell c : cells(config, pool)) {
            switch (c.kind()) {
                case CHOICE -> form.put(c.name(), c.selected());
                case BOOLEAN -> {
                    if (c.checked()) {
                        form.put(c.name(), "true");
                    }
                }
                default -> form.put(c.name(), c.value() == null ? "" : c.value());
            }
        }
        changes.forEach((property, value) -> form.put(cell(config, pool, property).name(), value));
        return form;
    }

    private static LegacyConfig saved(LegacyConfig config, String pool, Map<String, String> changes) {
        LegacyEditor editor = editor(config);
        List<String> errors = editor.apply("motoneuron", Map.of("pool", pool), form(config, pool, changes));
        assertThat(errors).as("the form is accepted").isEmpty();
        return editor.save().config();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> discharge(LegacyConfig config) {
        Object settings = LegacyJson.toMap(config).get("settings");
        Object map = settings == null ? null : ((Map<String, Object>) settings).get("recurrentDischarge");
        return map == null ? Map.of() : (Map<String, Object>) map;
    }

    private static double value(String reference, String pool) {
        return ConfAdapters.FWave.VALUES.get(reference).get(pool);
    }

    @Test
    void theChoiceIsThreeRadioButtonsAfterTheProbability() {
        List<ScreenView.Cell> cells = cells(original(), "SOL");
        ScreenView.Cell reference = cell(original(), "SOL", "recurrentReference");
        assertThat(reference.radios()).isTrue();
        assertThat(reference.options()).extracting(o -> o.value())
                .containsExactly(ConfAdapters.FWave.FISHER, ConfAdapters.FWave.LIU, ConfAdapters.FWave.OTHER);
        assertThat(cells.indexOf(reference))
                .as("after the probability, so that a reference just chosen writes over the number")
                .isGreaterThan(cells.indexOf(cell(original(), "SOL", "recurrentDischarge")));
        assertThat(reference.selected()).as("no recurrent discharge: another value")
                .isEqualTo(ConfAdapters.FWave.OTHER);
    }

    @Test
    void choosingFisherWritesItsValueForThePool() {
        LegacyConfig fisher = saved(original(), "SOL", Map.of("recurrentReference", ConfAdapters.FWave.FISHER));
        assertThat(((Number) discharge(fisher).get("SOL")).doubleValue()).isEqualTo(value("fisher", "SOL"));
        assertThat(cell(fisher, "SOL", "recurrentReference").selected()).isEqualTo(ConfAdapters.FWave.FISHER);
        assertThat(discharge(fisher)).as("only the pool on the screen").containsOnlyKeys("SOL");

        LegacyConfig ta = saved(original(), "TA", Map.of("recurrentReference", ConfAdapters.FWave.FISHER));
        assertThat(((Number) discharge(ta).get("TA")).doubleValue()).isEqualTo(value("fisher", "TA"));
        LegacyConfig liu = saved(original(), "TA", Map.of("recurrentReference", ConfAdapters.FWave.LIU));
        assertThat(((Number) discharge(liu).get("TA")).doubleValue()).isEqualTo(value("liu", "TA"));
        assertThat(cell(liu, "TA", "recurrentReference").selected()).isEqualTo(ConfAdapters.FWave.LIU);
    }

    @Test
    void aNumberTypedWithTheReferenceShownUntouchedIsKept() {
        LegacyConfig fisher = saved(original(), "SOL", Map.of("recurrentReference", ConfAdapters.FWave.FISHER));
        LegacyConfig typed = saved(fisher, "SOL", Map.of("recurrentDischarge", "0.05"));
        assertThat(((Number) discharge(typed).get("SOL")).doubleValue()).isEqualTo(0.05);
        assertThat(cell(typed, "SOL", "recurrentReference").selected()).isEqualTo(ConfAdapters.FWave.OTHER);

        LegacyConfig other = saved(fisher, "SOL", Map.of("recurrentReference", ConfAdapters.FWave.OTHER,
                "recurrentDischarge", "0.02"));
        assertThat(((Number) discharge(other).get("SOL")).doubleValue()).isEqualTo(0.02);
    }

    @Test
    void aReferenceWithNoValueForThePoolIsRefused() {
        LegacyEditor editor = editor(original());
        List<String> errors = editor.apply("motoneuron", Map.of("pool", "SOL"),
                form(original(), "SOL", Map.of("recurrentReference", ConfAdapters.FWave.LIU)));
        assertThat(errors).singleElement().asString().contains("Liu et al. (2020)");
        assertThat(discharge(editor.save().config())).doesNotContainKey("SOL");

        List<String> mg = editor(original()).apply("motoneuron", Map.of("pool", "MG"),
                form(original(), "MG", Map.of("recurrentReference", ConfAdapters.FWave.FISHER)));
        assertThat(mg).singleElement().asString().contains("Fisher (1978)");
    }

    /** The calibrated clone of the H reflex has the value of Fisher in the soleus, and keeps it on an untouched save. */
    @Test
    void theCalibratedCloneShowsFisherInTheSoleus() {
        Scenario clone = scenario("projectfr-h-reflex-m-wave-calibrated");
        LegacyConfig config = LegacyJson.toConfig(clone.legacy());
        assertThat(cell(config, "SOL", "recurrentReference").selected()).isEqualTo(ConfAdapters.FWave.FISHER);
        assertThat(discharge(saved(config, "SOL", Map.of()))).isEqualTo(discharge(config));
    }
}
