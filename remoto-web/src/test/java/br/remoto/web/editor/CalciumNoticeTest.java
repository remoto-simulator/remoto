package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.NewScenario;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The notice that the result depends on the integration step (issue #222) shows with the pulse membrane, the original rule of
 * the persistent calcium current and a neuromodulation level above 0, and with no other combination.
 */
class CalciumNoticeTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final String SCREEN = "motoneuron";

    static Stream<Path> publicScenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    @ParameterizedTest
    @CsvSource({
            "mnModelPulse,      original,  0.3, true",
            "mnModelPulse,      original,  1,   true",
            "mnModelPulse,      original,  0,   false",
            // the save raises a negative level to 0
            "mnModelPulse,      original,  -1,  false",
            "mnModelPulse,      sustained, 0.3, false",
            "mnModelPulse,      sustained, 0,   false",
            "mnModelContinuous, original,  0.3, false",
            "mnModelContinuous, original,  0,   false",
            "mnModelContinuous, sustained, 0.3, false",
            "mnModelContinuous, sustained, 0,   false"})
    void onlyTheThreeConditionsTogetherShowIt(String model, String rule, String level, boolean shown) throws Exception {
        LegacyEditor editor = editor(read(SCENARIOS.resolve("legacy-soleus-contraction.json")));
        CalciumNotice fields = editor.calciumNotice(editor.view(SCREEN, Map.of()));
        Map<String, String> form = Map.of(fields.model(), model, fields.rule(), rule, fields.level(), level);

        // a save refused for another field shows the page again with what was typed
        assertThat(editor.calciumNotice(editor.view(SCREEN, Map.of(), form)).shown()).as("with the values typed").isEqualTo(shown);

        assertThat(editor.apply(SCREEN, Map.of(), form)).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        LegacyEditor opened = LegacyEditor.open(saved.config(), saved.durationMs(), saved.stepMs());
        for (String pool : new String[] {ReMoto.SOL, ReMoto.TA}) {
            assertThat(opened.calciumNotice(opened.view(SCREEN, Map.of("pool", pool))).shown())
                    .as("on opening the scenario saved, in the pool %s", pool).isEqualTo(shown);
        }
    }

    @Test
    void theLevelTypedWithACommaCounts() throws Exception {
        LegacyEditor editor = editor(read(SCENARIOS.resolve("legacy-soleus-contraction.json")));
        CalciumNotice fields = editor.calciumNotice(editor.view(SCREEN, Map.of()));
        String level = fields.level();
        Map<String, String> form = new HashMap<>(Map.of(fields.rule(), "original", level, "0,3"));
        assertThat(editor.calciumNotice(editor.view(SCREEN, Map.of(), form)).shown()).isTrue();
        form.put(level, "abc");
        assertThat(editor.calciumNotice(editor.view(SCREEN, Map.of(), form)).shown()).as("not a number").isFalse();
    }

    /** A file written by hand may leave the constant out: the screen opens as before, without the notice. */
    @Test
    void aScenarioWithoutTheLevelOpensWithoutTheNotice() throws Exception {
        Scenario s = read(SCENARIOS.resolve("legacy-soleus-contraction.json"));
        LegacyConfig config = LegacyJson.toConfig(s.legacy());
        config.tables().get("MISCELLANEOUS").rows().removeIf(row -> row.contains(ReMoto.gammaCa));
        LegacyEditor editor = LegacyEditor.open(config, s.durationMs(), s.stepMs());
        assertThat(editor.calciumNotice(editor.view(SCREEN, Map.of()))).isNull();
    }

    @ParameterizedTest
    @MethodSource("publicScenarios")
    void noPublicScenarioShowsItAsPublishedNorDoesItsCopy(Path file) throws Exception {
        Scenario published = read(file);
        for (Scenario s : new Scenario[] {published, NewScenario.from(published)}) {
            LegacyEditor editor = editor(s);
            assertThat(editor.calciumNotice(editor.view(SCREEN, Map.of())).shown()).isFalse();
        }
    }

    /**
     * The part of the page: the same rule in editor.js, on every change of the form, over the names and values the server
     * gives it ({@code CalciumNoticeHtmlTest}). Followed in the browser in both languages on 2026-12-26.
     */
    @Test
    void thePageFollowsTheThreeFieldsByTheSameRule() throws Exception {
        String js = Files.readString(Path.of("src/main/resources/static/js/editor.js")).replaceAll("\\s+", " ");
        assertThat(js)
                .contains("var vale = campoCalcio(calcio.dataset.modelo).value === calcio.dataset.modeloAviso"
                        + " && campoCalcio(calcio.dataset.regra).value === calcio.dataset.regraAviso"
                        + " && numero(campoCalcio(calcio.dataset.nivel).value) > 0;")
                .contains("form.addEventListener('input', atualizarCalcio);")
                .contains("form.addEventListener('change', atualizarCalcio);");
    }

    private static LegacyEditor editor(Scenario s) {
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    private static Scenario read(Path file) throws IOException {
        return new JsonCodec().read(file, Scenario.class);
    }
}
