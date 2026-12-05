package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The menu at the left of the guide (04/12/2026): site.js builds it from the two menus each page of
 * the guide has, the pages (nav.secoes) and the sections of the page (nav.indice), and hides them; on
 * a narrow screen it is a drawer behind a button in the top bar.
 *
 * <p>The menu is drawn by the browser and there is no browser in this build, so this test guards
 * what the script reads and what the style sheet needs; it is a net against removal, not a proof.
 * Checked once in a browser, on a server started from this tree: at 1280 and 1440 px the menu at the
 * left, the section being read marked while scrolling, the top bar the width of the window; at 1024
 * and 375 px the drawer, which opens with the focus on the open page, closes with Escape giving the
 * focus back to the button, and goes to a section chosen in it; the home gets no menu; in English and
 * in Portuguese.
 */
class GuideMenuTest {

    private static final Path DOCS = Path.of("..", "docs");

    /** Every page of the guide has the two menus the script reads, in both languages. */
    @Test
    void everyPageOfTheGuideHasTheMenusTheScriptReads() throws IOException {
        for (String page : List.of("guide", "guide/scenarios", "guide/simulation", "guide/models",
                "guide/pt", "guide/pt/scenarios", "guide/pt/simulation", "guide/pt/models")) {
            String html = read(DOCS.resolve(page).resolve("index.html"));
            assertThat(html).as("%s: the pages of the guide", page).contains("<nav class=\"secoes\" aria-label=\"");
            assertThat(html).as("%s: the sections of this page", page).contains("<nav class=\"indice\" aria-label=\"");
            assertThat(html).as("%s: the open page is marked", page).containsPattern(
                    "(?s)<nav class=\"secoes\".*?aria-current=\"page\".*?</nav>");
            assertThat(html).as("%s loads site.js", page).contains("assets/site.js");
        }
        for (String home : List.of("index.html", "pt/index.html")) {
            assertThat(read(DOCS.resolve(home))).as("the home has no section index, and so no menu at the left")
                    .doesNotContain("<nav class=\"indice\"");
        }
    }

    @Test
    void theScriptBuildsTheMenuAndTheStyleSheetHidesWhatItReplaces() throws IOException {
        String js = read(DOCS.resolve("assets/site.js"));
        assertThat(js).contains("document.querySelector('nav.secoes')")
                .contains("document.querySelector('nav.indice')")
                .as("the two menus leave the page and the accessibility tree")
                .contains("pages.hidden = true;").contains("index.hidden = true;")
                .as("the drawer says whether it is open").contains("aria-expanded")
                .as("and closes with Escape").contains("e.key === 'Escape'");
        String css = read(DOCS.resolve("assets/site.css"));
        assertThat(css).as("hidden wins over the display of the two menus, also on a phone")
                .contains(".secoes[hidden], .indice[hidden] { display: none !important; }")
                .as("the menu at the left from 1100 px, a drawer below")
                .contains("@media (min-width: 1100px)").contains("@media (max-width: 1099px)")
                .as("closed, the drawer is out of reach of the keyboard").contains("visibility: hidden;");
        assertThat(js).as("the script and the style sheet change at the same width")
                .contains("'(max-width: 1099px)'");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
