package br.remoto.web;

import br.remoto.web.editor.LegacyScreens;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
    private static final Pattern SCREEN = Pattern.compile("^simulator/editor/\\{scenario}\\?screen=([^&]+)&lang=(en|pt)(?:#parte-(\\d+))?$");
    private static final Pattern SCENARIO = Pattern.compile("^simulator/(en|pt)/\\?scenario=(.+)$");
    private static final Pattern ROW_OF_THE_MATRIX = Pattern.compile("<li class=\"vm-row\" id=\"([^\"]+)\"");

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

    /**
     * The validity matrix has more than a hundred rows, and as the text of one section the index
     * would keep the first seven of them (an entry holds 6000 characters). So each row is an entry of
     * its own, linked to the row in the page ({@code scripts/validity-rows.mjs} says how a row is
     * written, for the script of the page and for that of the index).
     *
     * <p>The release builds the page and the index together, and the index in the repository is that
     * of the last release: while it is older than the page of the matrix it has no row, and this
     * says nothing. From the release that indexes the matrix on, a page built again without the
     * index, or the index without the page, fails here: build both, or neither.
     */
    @Test
    void fromTheReleaseThatIndexesTheMatrixEveryRowOfItHasItsEntry() throws Exception {
        for (String lang : List.of("en", "pt")) {
            String page = lang.equals("pt") ? "guide/pt/validity/" : "guide/validity/";
            List<String> written = new ArrayList<>();
            Matcher row = ROW_OF_THE_MATRIX.matcher(
                    Files.readString(DOCS.resolve(page + "index.html"), StandardCharsets.UTF_8));
            while (row.find()) {
                written.add(page + "#" + row.group(1));
            }
            List<String> indexed = new ArrayList<>();
            Path file = DOCS.resolve("assets/search/" + lang + ".json");
            for (JsonNode e : JSON.readTree(Files.readString(file, StandardCharsets.UTF_8)).path("entries")) {
                String url = e.path("u").asString();
                if (url.startsWith(page + "#row-")) {
                    assertThat(e.path("x").asString()).as("what the row %s says", url).isNotBlank();
                    indexed.add(url);
                }
            }
            if (indexed.isEmpty()) {
                continue; // the index of a release older than the page of the matrix
            }
            assertThat(indexed).as("the rows of the matrix in the index in %s are those of %s, each once", lang, page)
                    .containsExactlyElementsOf(written);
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
