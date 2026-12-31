package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.LegacySettings;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Descending Commands screen with a tract given spike trains made outside ReMoto (issue #106):
 * public scenario C9, whose 400 axons of CM_ext have one train each. The number of axons of such a
 * tract is the number of its trains, so the screen refuses another, which would save a scenario
 * the engine refuses to load; the trains can be removed from the screen, and then the axons change.
 */
class TractSpikeTrainsEditorTest {

    private static final Path C9 = Path.of("..", "scenarios", "legacy-imported-spike-trains.json");
    private static final Path A5 = Path.of("..", "scenarios", "legacy-motor-unit-pool.json");
    private static final String TRACT = "Direct corticomotor (CM_ext)";
    private static final int INPUTS = 0;
    private static final int TRAINS = 3;

    @Test
    void anotherNumberOfAxonsForATractWithTrainsIsRefused() throws Exception {
        LegacyEditor editor = open(C9);
        ScreenView input = editor.view("input", Map.of());
        Map<String, String> form = form(input);
        form.put(cell(input, INPUTS, TRACT, "Axons").name(), "300");

        List<String> errors = editor.apply("input", Map.of(), form);

        assertThat(errors).singleElement().asString().contains("400");
        LegacyConfig saved = editor.save().config();
        assertThat(trains(saved)).hasSize(400);
        ScreenView reopened = LegacyEditor.open(saved, 1000, 0.05).view("input", Map.of());
        assertThat(cell(reopened, INPUTS, TRACT, "Axons").value()).isEqualTo("400");
    }

    @Test
    void theScreenSaysWhichTractHasTrainsAndSavingKeepsThem() throws Exception {
        LegacyConfig original = config(C9);
        LegacyEditor editor = LegacyEditor.open(original, 1000, 0.05);
        ScreenView input = editor.view("input", Map.of());

        assertThat(input.sections().get(TRAINS).rows()).singleElement()
                .satisfies(r -> assertThat(r.label()).startsWith(TRACT + ": ").contains("400"));
        assertThat(cell(input, TRAINS, TRACT, "Trains").value()).isEqualTo("kept");
        assertThat(editor.apply("input", Map.of(), form(input))).isEmpty();

        assertThat(trains(editor.save().config())).isEqualTo(trains(original));
    }

    @Test
    void theTrainsCanBeRemovedAndThenTheAxonsChange() throws Exception {
        LegacyEditor editor = open(C9);
        ScreenView input = editor.view("input", Map.of());
        Map<String, String> form = form(input);
        form.put(cell(input, TRAINS, TRACT, "Trains").name(), "removed");
        assertThat(editor.apply("input", Map.of(), form)).isEmpty();

        ScreenView after = editor.view("input", Map.of());
        assertThat(after.sections().get(TRAINS).rows()).isEmpty();
        form = form(after);
        form.put(cell(after, INPUTS, TRACT, "Axons").name(), "300");
        assertThat(editor.apply("input", Map.of(), form)).isEmpty();

        LegacyConfig saved = editor.save().config();
        assertThat(saved.settings()).doesNotContainKey(LegacySettings.TRACT_SPIKE_TRAINS);
        ScreenView reopened = LegacyEditor.open(saved, 1000, 0.05).view("input", Map.of());
        assertThat(cell(reopened, INPUTS, TRACT, "Axons").value()).isEqualTo("300");
    }

    /** The button of the card (issue #275): the trains leave, and every value of the generator stays. */
    @Test
    void takingTheTrainsOutChangesNothingElse() throws Exception {
        LegacyEditor editor = open(C9);
        Map<String, String> before = form(editor.view("input", Map.of()));
        before.remove(cell(editor.view("input", Map.of()), TRAINS, TRACT, "Trains").name());

        assertThat(editor.removeTrains("DT:CM_ext")).isEqualTo(400);
        assertThat(editor.removeTrains("DT:CM_ext")).as("there are none left").isZero();

        LegacyConfig saved = editor.save().config();
        assertThat(saved.settings()).doesNotContainKey(LegacySettings.TRACT_SPIKE_TRAINS);
        assertThat(form(LegacyEditor.open(saved, 1000, 0.05).view("input", Map.of()))).isEqualTo(before);
    }

    @Test
    void aScenarioWithoutTrainsHasNothingInTheirSection() throws Exception {
        LegacyEditor editor = open(A5);
        ScreenView input = editor.view("input", Map.of());

        assertThat(input.sections().get(TRAINS).rows()).isEmpty();
        Map<String, String> form = form(input);
        form.put(cell(input, INPUTS, TRACT, "Axons").name(), "300");
        assertThat(editor.apply("input", Map.of(), form)).isEmpty();
    }

    private static LegacyEditor open(Path scenario) throws Exception {
        return LegacyEditor.open(config(scenario), 1000, 0.05);
    }

    private static LegacyConfig config(Path scenario) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(scenario), Scenario.class);
        return LegacyJson.toConfig(s.legacy());
    }

    /** The whole form, as the browser posts it (a checkbox that is not ticked is not sent). */
    private static Map<String, String> form(ScreenView view) {
        Map<String, String> form = new HashMap<>();
        for (ScreenView.Section section : view.sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell c : row.cells()) {
                    if (c.kind() != Field.Kind.BOOLEAN || "true".equals(c.value())) {
                        form.put(c.name(), c.value());
                    }
                }
            }
        }
        return form;
    }

    private static ScreenView.Cell cell(ScreenView view, int section, String label, String header) {
        ScreenView.Section s = view.sections().get(section);
        ScreenView.Row row = s.rows().stream()
                .filter(r -> r.label().equals(label) || r.label().startsWith(label + ": "))
                .findFirst()
                .orElseThrow(() -> new AssertionError("row not found: " + label));
        return row.cells().get(s.headers().indexOf(header));
    }

    /** The trains of CM_ext in the settings, as numbers, or an empty list. */
    private static List<List<Double>> trains(LegacyConfig config) {
        Object all = config.settings().get(LegacySettings.TRACT_SPIKE_TRAINS);
        if (all == null) {
            return List.of();
        }
        List<?> tract = (List<?>) ((Map<?, ?>) all).get("DT:CM_ext");
        return tract.stream()
                .map(train -> ((List<?>) train).stream().map(t -> ((Number) t).doubleValue()).toList())
                .toList();
    }
}
