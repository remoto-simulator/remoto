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
 * The two "Importar…" of the sidebar are in the same place (asked by the user, 01/12/2026: the one of
 * the scenarios was under the search box, inside the tab "Meus cenários"). Since the sidebar became
 * two tabs, that place is the right end of the first line of each list ({@code barra-lista}): what
 * the list shows at the left, "Importar…" at the right. The layout is the browser's, so this test
 * guards the templates and the script against the change being undone; it was checked in a browser,
 * in both languages.
 */
class ImportButtonsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * Each list has its import in its first line, drawn the same way. A failure names the list whose
     * import left that line.
     */
    @Test
    void bothImportsAreAtTheRightOfTheFirstLineOfTheirList() throws IOException {
        String index = read(RESOURCES.resolve(Path.of("templates", "index.html")));
        String fragments = read(RESOURCES.resolve(Path.of("templates", "fragments.html")));
        for (String[] list : new String[][] {{"/ui/runs/import", index}, {"/ui/scenarios/import", fragments}}) {
            Matcher line = Pattern.compile("<div class=\"barra-lista\">(.*?)</form>\\s*</div>", Pattern.DOTALL).matcher(list[1]);
            assertThat(line.find()).as("the list has a first line with what it shows and its import").isTrue();
            assertThat(line.group(1)).as("the import of %s, the last thing of that line", list[0])
                    .contains("th:hx-post=\"@{" + list[0] + "}\"")
                    .contains("<label class=\"botao-texto\"").contains("type=\"file\"");
        }
        assertThat(index).as("the import of the scenarios comes with their list").doesNotContain("/ui/scenarios/import");
    }

    /**
     * Both imports are reached by the keyboard: their file input is hidden on screen only, so Tab stops
     * on it, Enter or Space opens the choice of files, and its label shows the focus. With
     * {@code hidden} the input was out of the order of Tab (issue #72, S41). A failure names the
     * template whose input went back to {@code hidden}.
     */
    @Test
    void theKeyboardReachesBothImports() throws IOException {
        for (String template : new String[] {"index.html", "fragments.html"}) {
            String html = read(RESOURCES.resolve(Path.of("templates", template)));
            Matcher input = Pattern.compile("<input type=\"file\"[^>]*>").matcher(html);
            assertThat(input.find()).as("%s has its file input", template).isTrue();
            assertThat(input.group()).as("the file input of %s", template)
                    .contains("class=\"so-leitor\"").doesNotContain(" hidden");
        }
        assertThat(read(RESOURCES.resolve(Path.of("static", "css", "app.css"))))
                .as("the label of an import shows the focus of its input").contains(".botao-texto:focus-within {");
    }

    /**
     * The first line of the simulations is not drawn again by htmx, so its form is emptied after each
     * import: otherwise the same file chosen again changes nothing, and nothing is sent.
     */
    @Test
    void theFormIsEmptiedAfterEachImport() throws IOException {
        String app = read(RESOURCES.resolve(Path.of("static", "js", "app.js")));
        assertThat(app).contains(
                "if (form instanceof HTMLFormElement && form.querySelector('input[type=\"file\"]')) form.reset();");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
