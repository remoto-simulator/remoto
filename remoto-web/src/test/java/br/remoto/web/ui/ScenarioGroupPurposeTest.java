package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each group of public scenarios says what it is for, under its name (asked by the user,
 * 01/12/2026). It was first a tip above the name, shown by the mouse or the keyboard; since the page
 * was drawn again it is always in view, because a phone never saw the tip: two lines while the group
 * is closed, the whole text when it is open.
 *
 * <p>There is no browser in this build, so the test guards the texts, the template and the style
 * sheet against the purpose being dropped. It is a net against removal, not a proof. The behaviour
 * was checked in a browser, on a server started from this tree, in both languages.
 */
class ScenarioGroupPurposeTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * Every group has a purpose in both languages, so none shows a message key. A failure names the
     * group without one.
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
                        .as("the purpose names no course (asked by the user, 01/12/2026)")
                        .doesNotContain("IA880").doesNotContain("FEEC").doesNotContain("UNICAMP");
            }
        }
    }

    /**
     * The purpose is written under the name of the group, in view without a mouse. A failure names
     * the piece that went missing, or the tip that came back in its place.
     */
    @Test
    void thePurposeIsUnderTheNameOfTheGroupAlwaysInView() throws IOException {
        String fragments = read(RESOURCES.resolve(Path.of("templates", "fragments.html")));
        int at = fragments.indexOf("<details th:each=\"g : ${publicGroups}\" class=\"grupo\"");
        assertThat(at).as("the groups of public scenarios").isNotNegative();
        String summary = fragments.substring(fragments.indexOf("<summary>", at), fragments.indexOf("</summary>", at));
        assertThat(summary)
                .contains("<span class=\"nome-grupo\" th:text=\"${g.label}\">")
                .contains("<span class=\"proposito\" th:text=\"${g.purpose}\">")
                .as("not a tip any more").doesNotContain("role=\"tooltip\"");

        String css = read(RESOURCES.resolve(Path.of("static", "css", "app.css")));
        int rule = css.indexOf(".proposito {");
        assertThat(rule).as("app.css draws the purpose").isNotNegative();
        assertThat(css.substring(rule, css.indexOf('}', rule)))
                .as("two lines while the group is closed").contains("-webkit-line-clamp: 2;").contains("overflow: hidden;");
        assertThat(css).as("the whole text when the group is open")
                .contains(".grupo[open] > summary .proposito { display: block; }")
                .as("and no rule hides it until the mouse comes").doesNotContain(".grupo > summary .dica");
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
