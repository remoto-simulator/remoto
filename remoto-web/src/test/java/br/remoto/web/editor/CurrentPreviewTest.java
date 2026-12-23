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
 * The previews of the editor (the injected current, the imposed ankle angle) redo in the page, in
 * static/js/sinal.js, the shapes of Modulation; checked against it value by value on 03/12/2026. A
 * shape a screen offers and the preview does not draw would show a flat line where the engine has a
 * signal: this test names it.
 */
class CurrentPreviewTest {

    @Test
    void thePreviewDrawsEveryShapeTheScreenOffers() throws Exception {
        String preview = Files.readString(Path.of("src", "main", "resources", "static", "js", "sinal.js"));
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", "legacy-current-ramp-mg.json"), Scenario.class);
        LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
        for (String screen : new String[] {"injectedCurrent", "joint"}) {
            ScreenView view = editor.view(screen, screen.equals("joint") ? Map.of() : Map.of("pool", "MG"));
            ScreenView.Cell signal = view.sections().stream().flatMap(sec -> sec.rows().stream())
                    .filter(r -> !r.header()).flatMap(r -> r.cells().stream())
                    .filter(c -> c.name().endsWith(".cdSignal")).findFirst().orElseThrow();
            for (Field.Option o : signal.options()) {
                if (!o.value().equals("none")) {
                    assertThat(preview).as(screen + ": the preview draws the shape " + o.value())
                            .contains("case '" + o.value() + "'");
                }
            }
        }
    }
}
