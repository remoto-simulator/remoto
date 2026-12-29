package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The menu at the left of the site (04/12/2026): site.js builds it from the menus the pages already
 * have and hides them. The top bar has four places, Documentation, Simulator, API and GitHub; the
 * menu has Documentation opened into Projeto, with the sections of the home under it when the home
 * is open, and the pages of the guide, with the sections of the open one under it; then the
 * other three places. On a guide page the pages come from nav.secoes and the sections from
 * nav.indice; on the home the sections come from nav.secoes and the pages of the guide from the list
 * DOCS in site.js. On a narrow screen the menu is a drawer behind a button in the top bar.
 *
 * <p>The menu is drawn by the browser and there is no browser in this build, so this test guards
 * what the script reads and what the style sheet needs; it is a net against removal, not a proof.
 * Checked once in a browser, on a server started from this tree: at 1280 and 1440 px the menu at the
 * left, the section being read marked while scrolling, the top bar the width of the window; at 1024
 * and 375 px the drawer, which opens with the focus on the open page, closes with Escape giving the
 * focus back to the button, and goes to a section chosen in it; on the home at 1280, 1100 and 375 px,
 * Projeto open with its sections, then the guide; in English and in Portuguese.
 */
class GuideMenuTest {

    private static final Path DOCS = Path.of("..", "docs");

    /** Every page of the guide has the two menus the script reads, in both languages. */
    @Test
    void everyPageOfTheGuideHasTheMenusTheScriptReads() throws IOException {
        for (String page : List.of("guide", "guide/scenarios", "guide/simulation", "guide/models", "guide/ankle-model", "guide/equations", "guide/validity",
                "guide/scripting", "guide/neuron", "guide/glossary", "guide/teaching", "guide/pt", "guide/pt/scenarios",
                "guide/pt/simulation", "guide/pt/models", "guide/pt/ankle-model",
                "guide/pt/equations", "guide/pt/validity", "guide/pt/scripting",
                "guide/pt/neuron", "guide/pt/glossary", "guide/pt/teaching")) {
            String html = read(DOCS.resolve(page).resolve("index.html"));
            assertThat(html).as("%s: the pages of the guide", page).contains("<nav class=\"secoes\" aria-label=\"");
            assertThat(html).as("%s: the sections of this page", page).contains("<nav class=\"indice\" aria-label=\"");
            assertThat(html).as("%s: the open page is marked", page).containsPattern(
                    "(?s)<nav class=\"secoes\".*?aria-current=\"page\".*?</nav>");
            assertThat(html).as("%s loads site.js", page).contains("assets/site.js");
            assertThat(html).as("%s: Documentation, the current place, is the one place link of the top bar", page)
                    .containsPattern("<a class=\"lugar keep\" href=\"(\\.\\./)+(pt/)?\" aria-current=\"true\">"
                            + "Documenta(tion|ção)</a>\\s*<a class=\"sim")
                    .doesNotContainPattern("(?s)<a class=\"lugar.*<a class=\"lugar");
        }
        for (String home : List.of("index.html", "pt/index.html")) {
            String html = read(DOCS.resolve(home));
            assertThat(html).as("%s: no section index, which tells the script this is not a guide page", home)
                    .doesNotContain("<nav class=\"indice\"");
            assertThat(html).as("%s: Documentation, open, then Simulator, in the top bar", home).containsPattern(
                    "<a class=\"lugar keep\" href=\"\\./\" aria-current=\"page\">Documenta(tion|ção)</a>\\s*"
                            + "<a class=\"sim keep\"");
            assertThat(html).as("%s: the sections of the home", home).contains("<nav class=\"secoes\" aria-label=\"");
            assertThat(html).as("%s loads site.js", home).contains("assets/site.js");
        }
    }

    /** The home has no bar of the guide pages; site.js lists them, and the list has to follow the guide. */
    @Test
    void theGuidePagesTheHomeListsAreThoseOfTheGuide() throws IOException {
        String js = read(DOCS.resolve("assets/site.js"));
        js = js.substring(js.indexOf("var DOCS"));
        // the guide seen from the home of each language: / → guide/, /pt/ → ../guide/pt/
        for (String[] lang : new String[][] {{"en", "guide", "guide/"}, {"pt", "guide/pt", "../guide/pt/"}}) {
            Matcher list = Pattern.compile("(?s)\\b" + lang[0] + ": \\{ project: '[^']+', guide: '"
                    + Pattern.quote(lang[2]) + "', pages: \\[(.*?)\\]\\s*\\]").matcher(js);
            assertThat(list.find()).as("DOCS.%s", lang[0]).isTrue();
            List<String> inScript = new ArrayList<>();
            Matcher item = Pattern.compile("\\['([^']*)', '([^']*)'\\]").matcher(list.group(1) + "]");
            while (item.find()) {
                inScript.add(item.group(1) + " " + item.group(2));
            }
            String bar = read(DOCS.resolve(lang[1]).resolve("index.html"));
            Matcher nav = Pattern.compile("(?s)<nav class=\"secoes\"[^>]*>(.*?)</nav>").matcher(bar);
            assertThat(nav.find()).isTrue();
            List<String> inGuide = new ArrayList<>();
            Matcher link = Pattern.compile("<a href=\"\\./([^\"]*)\"[^>]*>([^<]+)</a>").matcher(nav.group(1));
            while (link.find()) {
                inGuide.add(link.group(1) + " " + link.group(2));
            }
            assertThat(inScript).as("DOCS.%s.pages against the bar of %s", lang[0], lang[1])
                    .hasSize(11).isEqualTo(inGuide);
        }
    }

    @Test
    void theScriptBuildsTheMenuAndTheStyleSheetHidesWhatItReplaces() throws IOException {
        String js = read(DOCS.resolve("assets/site.js"));
        assertThat(js).contains("document.querySelector('nav.secoes')")
                .contains("document.querySelector('nav.indice')")
                .as("the two menus leave the page and the accessibility tree")
                .contains("bar.hidden = true;").contains("index.hidden = true;")
                .as("the drawer says whether it is open").contains("aria-expanded")
                .as("the open page toggles its section list on click").contains("sub.hidden = !expanded;")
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
