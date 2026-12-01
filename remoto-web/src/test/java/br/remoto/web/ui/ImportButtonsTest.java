package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The two "Importar…" of the sidebar are in the same place: beside the heading of their card,
 * "Minhas simulações" and "Cenários" (asked by the user, 01/12/2026: the one of the scenarios was
 * inside the tab "Meus cenários", under the search box). The layout is the browser's, so this test
 * guards the templates and the script against the change being undone; it was checked once in a
 * browser, in both languages.
 */
class ImportButtonsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * Each card has its heading and its import form in the same {@code titulo-bloco}. A failure names
     * the card whose import left its heading, or the import that went back into the tab.
     */
    @Test
    void bothImportsAreBesideTheHeadingOfTheirCard() throws IOException {
        String index = read(RESOURCES.resolve(Path.of("templates", "index.html")));
        for (String[] card : new String[][] {
                {"index.runs.heading", "/ui/runs/import"}, {"index.scenarios.heading", "/ui/scenarios/import"}}) {
            // the heading is the button that folds the card, with the name of the card in it
            Matcher block = Pattern.compile("<div class=\"titulo-bloco\">\\s*<h2>(?:(?!</h2>).)*th:text=\"#\\{"
                    + Pattern.quote(card[0]) + "\\}\".*?</div>", Pattern.DOTALL).matcher(index);
            assertThat(block.find()).as("the heading of %s in a titulo-bloco", card[0]).isTrue();
            assertThat(block.group()).as("with its import").contains("th:hx-post=\"@{" + card[1] + "}\"")
                    .contains("class=\"botao secundario pequeno\"").contains("type=\"file\"");
        }
        String fragments = read(RESOURCES.resolve(Path.of("templates", "fragments.html")));
        assertThat(fragments).as("the tab \"Meus cenários\" no longer has an import of its own")
                .doesNotContain("/ui/scenarios/import");
    }

    /**
     * The headings are not drawn again by htmx, so the form is emptied after each import: otherwise
     * the same file chosen again changes nothing, and nothing is sent.
     */
    @Test
    void theFormIsEmptiedAfterEachImport() throws IOException {
        String app = read(RESOURCES.resolve(Path.of("static", "js", "app.js")));
        int at = app.indexOf("if (form instanceof HTMLFormElement && form.querySelector('input[type=\"file\"]')) {");
        assertThat(at).as("app.js looks after the forms that send a file").isNotNegative();
        assertThat(app.substring(at, app.indexOf('}', at))).contains("form.reset();");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
