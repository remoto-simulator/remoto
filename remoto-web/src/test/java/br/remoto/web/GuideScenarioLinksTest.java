package br.remoto.web;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each scenario of the guide opens in the simulator (Phase 5, "research loop": the guide described
 * the public scenarios, and the reader then had to look each one up by name in the list of the
 * simulator). The link is {@code simulator/<language>/?scenario=<id>}, which the page answers by
 * opening that scenario in the list, in view.
 *
 * <p>The guide is written by hand: a scenario renamed or removed, or a new entry copied from
 * another, leaves a link that opens nothing, or the wrong scenario. This test fails first.
 */
class GuideScenarioLinksTest {

    private static final Path ROOT = Path.of("..");
    private static final Pattern ENTRY = Pattern.compile(
            "<li id=\"([^\"]+)\">\\s*<b>.*?</b>\\s*<i>(.*?)</i>", Pattern.DOTALL);
    private static final Pattern LINK = Pattern.compile("href=\"((?:\\.\\./)+)simulator/([a-z]{2})/\\?scenario=([^\"]+)\"");

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "docs/guide/scenarios/index.html,    ../../,    en",
            "docs/guide/pt/scenarios/index.html, ../../../, pt"})
    void everyScenarioOfTheGuideOpensItselfInTheSimulator(String page, String up, String language) throws IOException {
        String html = Files.readString(ROOT.resolve(page), StandardCharsets.UTF_8);
        List<String> entries = new ArrayList<>();
        Matcher e = ENTRY.matcher(html);
        while (e.find()) {
            String id = e.group(1);
            entries.add(id);
            Matcher link = LINK.matcher(e.group(2));
            assertThat(link.find()).as("%s: the entry %s has a link that opens it in the simulator", page, id).isTrue();
            assertThat(link.group(3)).as("%s: the link of %s opens that scenario, not another", page, id).isEqualTo(id);
            assertThat(link.group(2)).as("%s: the link of %s opens the simulator in the language of the page", page, id)
                    .isEqualTo(language);
            assertThat(link.group(1)).as("%s: the link of %s climbs to the root of the site, where simulator/ is",
                    page, id).isEqualTo(up);
            assertThat(ROOT.resolve("scenarios").resolve(id + ".json"))
                    .as("%s: %s is a public scenario (scenarios/%s.json), or the link opens nothing", page, id, id)
                    .exists();
        }
        try (Stream<Path> files = Files.list(ROOT.resolve("scenarios"))) {
            List<String> published = files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5)).toList();
            assertThat(entries).as("%s describes every public scenario, once", page)
                    .containsExactlyInAnyOrderElementsOf(published);
        }
    }

    /**
     * The table of names (issue #193): every former name of a public scenario has a row in the guide, in both
     * languages, with its code, a link to the scenario to use now and where that one came from. The address of
     * the row is the former name, so a link to the entry as it was still lands on it. A failure names the one
     * that is missing.
     */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "docs/guide/scenarios/index.html,    withdrawn, original database no.",
            "docs/guide/pt/scenarios/index.html, retirado,  banco original nº"})
    void everyFormerNameHasItsRowInTheTableOfTheGuide(String page, String withdrawn, String number) throws IOException {
        String html = Files.readString(ROOT.resolve(page), StandardCharsets.UTF_8);
        var origins = new br.remoto.storage.scenario.PublicScenarioCatalog(new br.remoto.storage.DataLayout(
                Path.of("target"), ROOT.resolve("scenarios")), new br.remoto.storage.JsonCodec()).origins();
        Matcher rows = Pattern.compile("<tr id=\"([^\"]+)\"><td>([^<]+)</td><td><code>([^<]+)</code></td>"
                + "<td>([^<]*)<a href=\"#([^\"]+)\"><code>([^<]+)</code></a></td><td>([^<]+)</td></tr>").matcher(html);
        List<String> named = new ArrayList<>();
        while (rows.find()) {
            String id = rows.group(1);
            var former = br.remoto.storage.scenario.FormerScenarios.find(id).orElseThrow(() ->
                    new AssertionError(page + ": " + id + " is not a former name"));
            named.add(id);
            assertThat(List.of(rows.group(2), rows.group(3), rows.group(5), rows.group(6)))
                    .as("%s: the row of %s", page, id).containsExactly(former.code(), id, former.use(), former.use());
            assertThat(rows.group(4).startsWith(withdrawn)).as("%s: %s left, or has a new name", page, id)
                    .isEqualTo(!former.renamed());
            var origin = origins.get(former.use());
            if (former.renamed()) {
                assertThat(rows.group(7)).as("%s: the origin of %s", page, id)
                        .startsWith(origin.number() == null ? origin.source() : number + " " + origin.number());
            }
        }
        assertThat(named).as("%s: the names of the table", page).containsExactlyInAnyOrderElementsOf(
                br.remoto.storage.scenario.FormerScenarios.all().keySet());
    }
}
