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
 * The top of the simulator on a phone, and the example on the welcome panel (asked by the user,
 * 01/12/2026, from a print at 375 px).
 *
 * <p>On a phone the bar of the four places, GitHub and the languages was 440 px wide in a screen of
 * 375: the languages ran past the edge and the page scrolled sideways. Now the languages stay up, at
 * the right of the mark, and the places and GitHub take a line of their own. The two actions of the
 * top of the home page wrap instead of running past the edge.
 *
 * <p>The layout is drawn by the browser and there is no browser in this build, so this test guards
 * the templates and the style sheet against the change being dropped. It is a net against removal,
 * not a proof. The behaviour was checked once in a browser, on a server started from this tree:
 * nothing past the edge and no sideways scroll at 320, 360, 375, 600, 660 and 1280 px, in both
 * languages, on the simulator and on the editor (see the commit that added this test).
 */
class HomeScreenPhoneTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path APP_CSS = RESOURCES.resolve(Path.of("static", "css", "app.css"));
    private static final Path TEMPLATES = RESOURCES.resolve("templates");

    /**
     * The languages are a group of their own beside the places, and the mark a group of its own,
     * with the version in a small label beside the name, so a phone can lay them out again. A
     * failure names the group that is gone, or the rule of the phone that no longer moves them.
     */
    @Test
    void theBarFitsAPhone() throws IOException {
        String fragments = read(TEMPLATES.resolve("fragments.html"));
        String bar = fragments.substring(fragments.indexOf("th:fragment=\"lugares\""));
        bar = bar.substring(0, bar.indexOf("</th:block>\n") > 0 ? bar.indexOf("</th:block>\n") : bar.length());
        assertThat(bar).as("the bar is a group of two")
                .contains("<div class=\"barra\">")
                .contains("<nav class=\"conta lugares\"")
                .contains("<div class=\"conta idiomas\"><th:block th:replace=\"~{fragments :: idioma}\">");
        assertThat(bar.indexOf("#{nav.repository}")).as("GitHub stays with the places, below the version")
                .isBetween(bar.indexOf("<nav class=\"conta lugares\""), bar.indexOf("</nav>"));

        String index = read(TEMPLATES.resolve("index.html"));
        int mark = index.indexOf("<div class=\"identidade\">");
        assertThat(mark).as("the mark is a group of its own").isPositive();
        // The text "Versão 4.1.0" left the top for the foot of the page (01/12/2026): it took the
        // place of the navigation, and a phone had to make room for it. The version came back to the
        // top on 02/12/2026, asked by the user, as the label of the site: a few characters inside
        // the mark, so on a phone it stays on the line of the mark and the languages. The foot still
        // writes it out.
        String identity = index.substring(mark, index.indexOf("</div>", mark));
        assertThat(identity).as("the version online in a label beside the name, inside the mark")
                .contains("<span class=\"versao\" th:if=\"${appVersion}\" th:text=\"${appVersion}\"");
        assertThat(index.indexOf("class=\"versao\"", mark + identity.length())).as("and written out at the foot")
                .isGreaterThan(index.indexOf("<footer class=\"rodape\">"));
        assertThat(read(APP_CSS)).as("the label is small, as on the site").contains(".marca .versao {\n  font: 500 .68rem/1 var(--mono);");

        String css = read(APP_CSS);
        Matcher phone = Pattern.compile("@media \\(max-width: (\\d+)px\\) \\{\\s*\\.topo \\{").matcher(css);
        assertThat(phone.find()).as("app.css lays out the top again on a phone").isTrue();
        assertThat(Integer.parseInt(phone.group(1))).as("from the width where the bar no longer fits beside the version")
                .isGreaterThanOrEqualTo(480);
        String rules = block(css, phone.start());
        assertThat(rules)
                .as("the two groups give their items to the top")
                .contains(".topo .identidade, .topo .barra { display: contents; }")
                .as("the languages up, at the right of the mark")
                .contains(".topo .idiomas { order: 2; margin-left: auto; }")
                .as("the places and GitHub on a line of their own, wrapping on a narrower screen")
                .contains(".topo .lugares { order: 3; flex-basis: 100%; flex-wrap: wrap;");
    }

    /**
     * The status, bar and time left of a running run fit a phone (01/12/2026: some 430 px in a panel
     * of 317, the page scrolled sideways and the time left was cut). Checked in a browser at 320,
     * 375, 460, 600 and 1280 px with a run running. A failure names the rule that no longer wraps
     * them, or the bar that no longer gives way.
     */
    @Test
    void theProgressOfARunFitsAPhone() throws IOException {
        String css = read(APP_CSS);
        Matcher phone = Pattern.compile("@media \\(max-width: (\\d+)px\\) \\{\\s*\\.progresso \\{").matcher(css);
        assertThat(phone.find()).as("app.css wraps the progress of a run on a phone").isTrue();
        assertThat(Integer.parseInt(phone.group(1))).as("at least up to where the line does not fit (some 490 px)")
                .isGreaterThanOrEqualTo(500);
        assertThat(block(css, phone.start()))
                .contains(".progresso { flex: 1 1 100%; flex-wrap: wrap;")
                .as("the bar gives way instead of keeping 220 px")
                .contains(".progresso progress { width: auto; flex: 1 1 120px; max-width: 220px; }");
    }

    /**
     * The example is the main action of the home page, and choosing a scenario the one beside it
     * (01/12/2026; the example had been a bold link, so it would not pass for the main action, which
     * the page did not have). The two wrap on a phone instead of running past the edge of the panel.
     * A failure names what took the example out of the top, or what stopped the buttons wrapping.
     */
    @Test
    void theExampleIsTheMainActionAndWrapsOnAPhone() throws IOException {
        String index = read(TEMPLATES.resolve("index.html"));
        int top = index.indexOf("<div class=\"acoes acoes-destaque\">");
        assertThat(top).as("the actions of the top of the home page").isPositive();
        String actions = index.substring(top, index.indexOf("</div>", top));
        assertThat(actions)
                .contains("th:hx-post=\"@{/ui/runs/example}\"")
                .contains("<button type=\"submit\" class=\"grande\"")
                .as("choosing a scenario, in outline while there is an example")
                .contains("th:classappend=\"${exampleName != null} ? 'contorno'\"")
                .contains("data-escolher-cenario");
        String css = read(APP_CSS);
        assertThat(css).contains(".acoes-destaque .grande { white-space: normal; }")
                .as("44 px tall, for a finger").contains(".grande { min-height: 44px;");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** The text of the block that opens at {@code from}, up to its matching brace. */
    private static String block(String css, int from) {
        int open = css.indexOf('{', from);
        int depth = 0;
        for (int i = open; i < css.length(); i++) {
            if (css.charAt(i) == '{') depth++;
            if (css.charAt(i) == '}' && --depth == 0) return css.substring(open + 1, i);
        }
        throw new AssertionError("the block at " + from + " does not close");
    }
}
