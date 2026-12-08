package br.remoto.web.editor;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Injected Current: ticking Active on a row put the mark "current on" in the chip of the pool, which
 * then wrapped the row of pools, and added a line under them and one under the preview, so the table
 * moved under the pointer (issue #72, details). Checked in the browser at 1280 px on 08/12/2026; this
 * test keeps the parts that hold the layout.
 */
class CurrentMarkKeepsTheLayoutTest {

    private static String read(String... path) throws Exception {
        return Files.readString(Path.of("src/main/resources", path));
    }

    @Test
    void theMarkIsADotAndTheLinesBelowKeepTheirPlace() throws Exception {
        String css = read("static", "css", "app.css");
        assertThat(css).as("the mark of the current is a dot, with its text kept for screen readers")
                .contains(".seletor-radios[data-corrente] .marca-opcao {")
                .as("the legend of the preview keeps its line while empty")
                .containsPattern("[.]legenda-corrente [{][^}]*min-height: 1lh");

        String js = read("static", "js", "editor.js");
        assertThat(js).as("one line under the pools: the warning, the note of no current, or the legend of the dot")
                .contains("if (nenhuma) nenhuma.hidden = outras || !!texto;")
                .contains("aviso.hidden = !texto && !outras;");

        String html = read("templates", "editor.html");
        assertThat(html).contains("data-texto-legenda=#{editor.mark.current.legend}")
                .contains("th:hidden=\"${!s.marked.isEmpty()}\"");
    }
}
