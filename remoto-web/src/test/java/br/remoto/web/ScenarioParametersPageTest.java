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
 * The section of the page of the scenarios of the guide that shows and compares their parameters
 * (issue #225). The table is written by {@code docs/assets/parameters.js} with the answer of the
 * server ({@code ScenarioParametersIntegrationTest}); what is guarded here is what the script takes
 * from the page: the entries it offers, which are its list of scenarios, and the comparisons linked
 * in the text, in the two languages.
 *
 * <p>There is no browser in this build. Checked in one, on a server started from this tree
 * (26/12/2026), in English and in Portuguese, at 1024 and 375 px: one scenario, two and four; only what
 * differs and everything; the address, read and written, and kept when the page opens in the other
 * language; the CSV; the focus, which stays on the control that was used; and the text shown when the
 * server does not answer.
 */
class ScenarioParametersPageTest {

    private static final Path DOCS = Path.of("..", "docs");
    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final List<String> PAGES = List.of("guide/scenarios/index.html", "guide/pt/scenarios/index.html");
    private static final Pattern COMPARISON = Pattern.compile("href=\"\\?compare=([^\"#]*)#parameters\"");
    private static final Pattern ENTRY = Pattern.compile("<li id=\"([^\"]+)\">\\s*<b>[A-Z]\\d+ &middot; [^<]+</b>\\s*<i>");

    @Test
    void thePagesHaveThePlaceOfTheTable() throws IOException {
        for (String page : PAGES) {
            assertThat(read(page)).as(page).contains("<section class=\"sec\" id=\"parameters\">")
                    .contains("<a href=\"#parameters\">").contains("<div id=\"pm\">").contains("<noscript>")
                    .contains("assets/parameters.js\" defer></script>").contains("assets/parameters.css\">");
        }
        assertThat(read("assets/parameters.js")).contains("getElementById('pm')").contains(".cat > li[id]");
    }

    @Test
    void theComparisonsOfTheTextAreOfScenariosThatThePageOffers() throws IOException {
        List<List<String>> comparisons = new ArrayList<>();
        for (String page : PAGES) {
            String html = read(page);
            List<String> offered = all(ENTRY, html);
            assertThat(offered).as("%s: the entries, as the script reads them", page).hasSizeGreaterThan(80)
                    .allSatisfy(id -> assertThat(SCENARIOS.resolve(id + ".json")).exists());
            List<String> linked = all(COMPARISON, html);
            assertThat(linked).as("%s: the comparisons in the text", page).isNotEmpty()
                    .allSatisfy(ids -> assertThat(List.of(ids.split(","))).hasSizeBetween(2, 4).isSubsetOf(offered));
            comparisons.add(linked);
        }
        assertThat(comparisons.get(0)).as("the two languages link the same ones").isEqualTo(comparisons.get(1));
    }

    private static List<String> all(Pattern pattern, String html) {
        List<String> found = new ArrayList<>();
        Matcher matcher = pattern.matcher(html);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static String read(String file) throws IOException {
        return Files.readString(DOCS.resolve(file), StandardCharsets.UTF_8);
    }
}
