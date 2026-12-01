package br.remoto.web;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The simulator has the shapes of the site (Phase 5, "one product": only the type had been made
 * common; the simulator kept 10px cards, 6px buttons and pill tags against the 4px figures and 2px
 * buttons of the site, so passing from one to the other looked like changing product).
 *
 * <p>The values are read from both style sheets, so a change to the site that is not carried to
 * the simulator fails here.
 */
class SiteShapesTest {

    private static final Path APP_CSS = Path.of("src", "main", "resources", "static", "css", "app.css");
    private static final Path SITE_CSS = Path.of("..", "docs", "assets", "site.css");

    @Test
    void panelsAndControlsHaveTheCornersOfTheSite() throws IOException {
        String app = Files.readString(APP_CSS, StandardCharsets.UTF_8);
        String site = Files.readString(SITE_CSS, StandardCharsets.UTF_8);

        assertThat(token(app, "--raio")).as("panels: the corners of the figures of the site (.shot img)")
                .isEqualTo(property(site, ".shot img", "border-radius"));
        assertThat(token(app, "--raio-controle")).as("buttons, fields and tags: the corners of the buttons of the site (.btn)")
                .isEqualTo(property(site, ".btn {", "border-radius"));
    }

    @Test
    void panelsCastTheShadowOfTheFiguresOfTheSite() throws IOException {
        String app = Files.readString(APP_CSS, StandardCharsets.UTF_8);
        String site = Files.readString(SITE_CSS, StandardCharsets.UTF_8);

        String figureShadow = property(site, ".shot img", "box-shadow");
        assertThat(token(app, "--sombra")).as("the long, soft shadow under the figures of the site")
                .contains(figureShadow);
    }

    /** No corner is written as a number of its own: each one is one of the two shapes (or none). */
    @Test
    void everyCornerIsOneOfTheTwoShapes() throws IOException {
        String app = Files.readString(APP_CSS, StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("border-radius:\\s*([^;]+);").matcher(app);
        while (m.find()) {
            assertThat(m.group(1).trim()).as("a border-radius in app.css")
                    .isIn("var(--raio)", "var(--raio-controle)", "0");
        }
    }

    private static String token(String css, String name) {
        Matcher m = Pattern.compile(Pattern.quote(name) + ":\\s*([^;]+);").matcher(css);
        assertThat(m.find()).as("%s is declared in app.css", name).isTrue();
        return m.group(1).trim();
    }

    /** The value of a property inside the first rule whose text starts with {@code selector}. */
    private static String property(String css, String selector, String name) {
        int at = css.indexOf(selector);
        assertThat(at).as("site.css has the rule %s", selector).isNotNegative();
        String rule = css.substring(at, css.indexOf('}', at));
        Matcher m = Pattern.compile("(?<![-\\w])" + Pattern.quote(name) + ":\\s*([^;]+);").matcher(rule);
        assertThat(m.find()).as("%s sets %s", selector, name).isTrue();
        return m.group(1).trim();
    }
}
