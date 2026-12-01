package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.io.Reader;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The tip above the name of each group of public scenarios, with the purpose of the group (asked
 * by the user, 01/12/2026): it shows when the mouse rests on the name, or the keyboard reaches it,
 * and turns below the name when above it would leave the visible area.
 *
 * <p>There is no browser in this build, so the test guards the texts, the template, the style
 * sheet and the script against the tip being dropped. It is a net against removal, not a proof.
 * The behaviour was checked once in a browser, on a server started from this tree, in both
 * languages (see the commit that added this test).
 */
class ScenarioGroupTipTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * Every group has a purpose in both languages, so no tip shows a message key. A failure names
     * the group without one.
     */
    @Test
    void everyGroupHasAPurposeInBothLanguages() throws IOException {
        for (String file : List.of("messages.properties", "messages_pt.properties")) {
            Properties messages = new Properties();
            try (Reader in = Files.newBufferedReader(RESOURCES.resolve(file), StandardCharsets.UTF_8)) {
                messages.load(in);
            }
            List<String> groups = new ArrayList<>();
            for (String key : messages.stringPropertyNames()) {
                if (key.matches("scenarios\\.group\\.[a-z]+")) groups.add(key);
            }
            assertThat(groups).as("the groups in %s", file).hasSizeGreaterThanOrEqualTo(10);
            for (String group : groups) {
                assertThat(messages.getProperty(group + ".purpose")).as("the purpose of %s in %s", group, file)
                        .isNotBlank()
                        .as("the tip names no course (asked by the user, 01/12/2026)")
                        .doesNotContain("IA880").doesNotContain("FEEC").doesNotContain("UNICAMP");
            }
        }
    }

    /**
     * The name of the group keeps the label as its accessible name, and the tip is its description.
     * A failure names the piece that went missing.
     */
    @Test
    void theTipIsTheDescriptionOfTheGroup() throws IOException {
        String fragments = read(RESOURCES.resolve(Path.of("templates", "fragments.html")));
        int at = fragments.indexOf("<summary th:aria-label=\"${g.label}\"");
        assertThat(at).as("the name of the group keeps the label as its name").isNotNegative();
        String summary = fragments.substring(at, fragments.indexOf("</summary>", at));
        assertThat(summary)
                .contains("th:aria-describedby=\"|dica-grupo-${g.key}|\"")
                .contains("<span class=\"dica\" role=\"tooltip\" th:id=\"|dica-grupo-${g.key}|\" th:text=\"${g.purpose}\"");

        String css = read(RESOURCES.resolve(Path.of("static", "css", "app.css")));
        assertThat(css)
                .as("above the name")
                .contains(".grupo > summary { position: relative; }")
                .contains("bottom: calc(100% + 8px);")
                .as("hidden until wanted, but still in the document")
                .contains("visibility: hidden;")
                .as("shown by the mouse, on a screen that has one")
                .containsPattern("@media \\(hover: hover\\) \\{\\s*\\.grupo > summary:hover \\.dica \\{")
                .as("and by the keyboard")
                .contains(".grupo > summary:focus-visible .dica { visibility: visible;")
                .as("below the name when there is no room above")
                .contains(".grupo > summary.dica-abaixo .dica { bottom: auto; top: calc(100% + 8px); }");

        String js = read(RESOURCES.resolve(Path.of("static", "js", "app.js")));
        assertThat(js)
                .contains("document.addEventListener('mouseover', placeGroupTip);")
                .contains("document.addEventListener('focusin', placeGroupTip);")
                .contains("summary.classList.toggle('dica-abaixo',");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
