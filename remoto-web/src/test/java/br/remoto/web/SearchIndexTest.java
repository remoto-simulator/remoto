package br.remoto.web;

import br.remoto.web.editor.LegacyScreens;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The index of the unified search (docs/assets/search/en.json and pt.json), as the release left it
 * in the repository (scripts/search-index.mjs): it has the four sources, and what its links name
 * exists, the pages of the site, the PDFs of the manual, the screens of the editor and the public
 * scenarios. A page, a screen or a scenario that goes away breaks its results until the next
 * release builds the index again, and this test says so first.
 */
class SearchIndexTest {

    private static final Path DOCS = Path.of("..", "docs");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Pattern SCREEN = Pattern.compile("^simulator/editor/\\{scenario}\\?screen=([^&]+)&lang=(en|pt)$");
    private static final Pattern SCENARIO = Pattern.compile("^simulator/(en|pt)/\\?scenario=(.+)$");

    @Test
    void theIndexOfEachLanguageHasTheFourSourcesAndItsLinksLeadSomewhere() throws Exception {
        for (String lang : List.of("en", "pt")) {
            Path file = DOCS.resolve("assets/search/" + lang + ".json");
            assertThat(file).as("the index in %s", lang).exists();
            JsonNode index = JSON.readTree(Files.readString(file, StandardCharsets.UTF_8));
            assertThat(index.path("lang").asString()).isEqualTo(lang);
            Set<String> sources = new HashSet<>();
            for (JsonNode e : index.path("entries")) {
                String source = e.path("s").asString();
                String url = e.path("u").asString();
                sources.add(source);
                assertThat(e.path("t").asString()).as("title of %s", url).isNotBlank();
                switch (source) {
                    case "site" -> {
                        String page = url.replaceFirst("#.*", "");
                        assertThat(DOCS.resolve(page).resolve("index.html")).as("page of %s", url).exists();
                    }
                    case "manual" -> {
                        assertThat(url).matches("downloads/ReMoto-manual-" + lang + "\\.pdf#page=\\d+");
                        assertThat(DOCS.resolve(url.replaceFirst("#.*", ""))).exists();
                    }
                    case "simulator" -> {
                        Matcher screen = SCREEN.matcher(url);
                        Matcher scenario = SCENARIO.matcher(url);
                        if (screen.matches()) {
                            assertThat(screen.group(2)).isEqualTo(lang);
                            assertThat(LegacyScreens.find(URLDecoder.decode(screen.group(1), StandardCharsets.UTF_8)))
                                    .as("screen of %s", url).isPresent();
                        } else {
                            assertThat(scenario.matches()).as("link of the simulator %s", url).isTrue();
                            String id = URLDecoder.decode(scenario.group(2), StandardCharsets.UTF_8);
                            assertThat(Path.of("..", "scenarios", id + ".json")).as("scenario of %s", url).exists();
                        }
                    }
                    case "api" -> assertThat(url).matches("simulator/swagger-ui/index\\.html#/[^/]+/[^/]+");
                    default -> throw new AssertionError("unknown source " + source + " in " + file);
                }
            }
            assertThat(sources).as("sources of the index in %s", lang)
                    .containsExactlyInAnyOrder("site", "manual", "simulator", "api");
        }
    }

    @Test
    void theSiteAndTheSimulatorLoadTheSearch() throws Exception {
        assertThat(DOCS.resolve("assets/search.js")).exists();
        assertThat(DOCS.resolve("assets/search.css")).exists();
        assertThat(Files.readString(DOCS.resolve("assets/site.js"))).contains("'search.js'");
        assertThat(Files.readString(Path.of("src/main/resources/templates/fragments.html")))
                .contains("<script src=\"/assets/search.js\" defer></script>");
    }
}
