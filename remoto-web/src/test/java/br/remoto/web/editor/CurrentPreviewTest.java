package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The preview of the injected current (figuras-editor.html, fragment "corrente") redoes in the page
 * the sum of InjectedCurrent and the shapes of Modulation; it was checked against them value by
 * value on 03/12/2026. A shape the screen offers and the preview does not draw would show a flat
 * line where the engine injects a current: this test names it.
 */
class CurrentPreviewTest {

    @Test
    void thePreviewDrawsEveryShapeTheScreenOffers() throws Exception {
        String page = Files.readString(Path.of("src", "main", "resources", "templates", "figuras-editor.html"));
        String preview = page.substring(page.indexOf("th:fragment=\"corrente\""));
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", "demo-2-ramp-mg.json"), Scenario.class);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
        ScreenView.Cell signal = editor.view("injectedCurrent", Map.of("pool", "MG")).sections().get(0).rows().stream()
                .filter(r -> !r.header()).findFirst().orElseThrow().cells().stream()
                .filter(c -> c.name().endsWith(".cdSignal")).findFirst().orElseThrow();
        for (Field.Option o : signal.options()) {
            if (!o.value().equals("none")) {
                assertThat(preview).as("the preview draws the shape " + o.value()).contains("case '" + o.value() + "'");
            }
        }
    }
}
