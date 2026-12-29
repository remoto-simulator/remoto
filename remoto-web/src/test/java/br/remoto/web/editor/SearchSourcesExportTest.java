package br.remoto.web.editor;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.ui.ScenarioTexts;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * What the simulator and its API put in the unified search of the site (scripts/search-index.mjs):
 * the screens of the editor with their fields and notes, the public scenarios, and the operations
 * of the REST API, in English and in Portuguese.
 *
 * <p>The release generates the index (scripts/deploy.sh): it runs this test with the system
 * property {@code remoto.search.out} set to a folder, where the test writes
 * {@code simulator-en.json}, {@code simulator-pt.json} and {@code api.json}. Without the property it
 * only checks that the export has what the index needs, so the CI catches a change that would leave
 * the next release without it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SearchSourcesExportTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    @Autowired
    PublicScenarioCatalog catalog;

    @Autowired
    ScenarioTexts texts;

    @Test
    void exportsTheScreensTheScenariosAndTheApi() throws Exception {
        Map<String, List<Map<String, String>>> simulator = new LinkedHashMap<>();
        for (String lang : List.of("en", "pt")) {
            LocaleContextHolder.setLocale(Locale.forLanguageTag(lang));
            try {
                simulator.put(lang, simulator());
            } finally {
                LocaleContextHolder.resetLocaleContext();
            }
        }
        List<Map<String, String>> api = api();

        for (String lang : simulator.keySet()) {
            List<Map<String, String>> entries = simulator.get(lang);
            assertThat(entries).as("screens of the editor in %s", lang)
                    .anySatisfy(e -> assertThat(e).containsEntry("kind", "screen").containsEntry("screen", "synapse"));
            assertThat(entries).as("fields of the editor in %s", lang).anySatisfy(e -> assertThat(e.get("kind")).isEqualTo("field"));
            assertThat(entries.stream().filter(e -> "scenario".equals(e.get("kind"))))
                    .as("public scenarios in %s", lang).hasSize(catalog.list().size());
        }
        assertThat(simulator.get("pt")).anySatisfy(e -> assertThat(e.get("title")).isEqualTo("Sinapses - conexões"));
        theAddressOfEveryPartIsInItsScreen(simulator);
        assertThat(api).as("operations of the API").hasSizeGreaterThan(10)
                .allSatisfy(e -> assertThat(e.get("anchor")).matches("[^/]+/[^/]+"));

        String out = System.getProperty("remoto.search.out");
        if (out != null && !out.isBlank()) {
            Path dir = Files.createDirectories(Path.of(out));
            for (String lang : simulator.keySet()) {
                Files.writeString(dir.resolve("simulator-" + lang + ".json"),
                        JSON.writerWithDefaultPrettyPrinter().writeValueAsString(simulator.get(lang)), StandardCharsets.UTF_8);
            }
            Files.writeString(dir.resolve("api.json"),
                    JSON.writerWithDefaultPrettyPrinter().writeValueAsString(api), StandardCharsets.UTF_8);
        }
    }

    /**
     * The parts of the screens have entries of their own (issue #259), each once in its screen and linked
     * to its place there. A failure is a result of the search that opens the screen at the top, or a part
     * that a screen shows no more.
     */
    private void theAddressOfEveryPartIsInItsScreen(Map<String, List<Map<String, String>>> simulator) throws Exception {
        assertThat(simulator.get("en")).anySatisfy(e -> assertThat(e).containsEntry("kind", "part")
                .containsEntry("screen", "motoneuron").containsEntry("title", "F wave").containsEntry("anchor", "parte-7"));
        assertThat(simulator.get("pt")).anySatisfy(e -> assertThat(e).containsEntry("kind", "part")
                .containsEntry("screen", "motoneuron").containsEntry("title", "Onda F").containsEntry("anchor", "parte-7"));
        MockHttpSession session = new MockHttpSession();
        String id = JsonPath.read(mvc.perform(post("/api/scenarios/public/legacy-full-model/copy").session(session).with(csrf()))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
        Map<String, List<Map<String, String>>> byScreen = simulator.get("en").stream()
                .filter(e -> "part".equals(e.get("kind"))).collect(Collectors.groupingBy(e -> e.get("screen")));
        for (Map.Entry<String, List<Map<String, String>>> screen : byScreen.entrySet()) {
            assertThat(screen.getValue()).as("the names of the parts of %s", screen.getKey())
                    .extracting(e -> e.get("title")).doesNotHaveDuplicates().noneMatch(t -> t.contains("new in ReMoto"));
            String html = mvc.perform(get("/editor/" + id).param("screen", screen.getKey()).param("lang", "en").session(session))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            for (Map<String, String> part : screen.getValue()) {
                if (part.get("anchor") != null) {
                    assertThat(html).as("%s in the screen %s", part.get("title"), screen.getKey())
                            .containsPattern("id=\"" + part.get("anchor") + "\"[^>]*>\\s*<h3>"
                                    + Pattern.quote(HtmlUtils.htmlEscape(part.get("title"), "UTF-8")));
                }
            }
        }
    }

    /**
     * One entry per screen, with its introduction and notes, one per part of it that has a name, one per
     * field, and one per public scenario.
     */
    private List<Map<String, String>> simulator() {
        List<Map<String, String>> entries = new ArrayList<>();
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            for (LegacyScreens.MenuItem item : group.items()) {
                LegacyScreen screen = LegacyScreens.find(item.id()).orElse(null);
                if (screen == null || !item.available()) {
                    continue;
                }
                String title = EditorTexts.t(screen.title());
                String section = EditorTexts.t(group.title());
                StringBuilder body = new StringBuilder(nonNull(EditorTexts.t(screen.intro())));
                for (String note : screen.notes()) {
                    body.append(' ').append(EditorTexts.t(note));
                }
                entries.add(entry("screen", item.id(), title, section, body.toString()));
                Set<String> seen = new LinkedHashSet<>();
                for (int p = 0; p < screen.parts().size(); p++) {
                    LegacyScreen.Part part = screen.parts().get(p);
                    String partTitle = part.title() == null ? "" : EditorTexts.t(part.title());
                    if (!partTitle.isBlank()) {
                        Map<String, String> e = entry("part", item.id(), named(partTitle), title, part.fields().stream()
                                .map(f -> EditorTexts.label(f.label())).filter(l -> l != null && !l.isBlank())
                                .distinct().collect(Collectors.joining(", ")));
                        if (!inCards(item.id(), p)) {
                            e.put("anchor", "parte-" + p);
                        }
                        entries.add(e);
                    }
                    for (Field field : part.fields()) {
                        String label = EditorTexts.label(field.label());
                        if (label == null || label.isBlank() || !seen.add(partTitle + "\u0000" + label)) {
                            continue;
                        }
                        StringBuilder options = new StringBuilder();
                        if (field.options() != null) {
                            for (Field.Option o : field.options()) {
                                options.append(options.isEmpty() ? "" : ", ").append(EditorTexts.t(o.label()));
                            }
                        }
                        entries.add(entry("field", item.id(), label,
                                partTitle.isBlank() ? title : title + " › " + partTitle, options.toString()));
                    }
                }
            }
        }
        for (Scenario s : catalog.list()) {
            Map<String, String> e = entry("scenario", null, texts.name(s), null, nonNull(texts.description(s)));
            e.put("scenario", s.id());
            entries.add(e);
        }
        return entries;
    }

    /** The name of a part without the release it came in: "F wave", of "F wave (new in ReMoto 4.6)". */
    private static String named(String partTitle) {
        return partTitle.replaceFirst("\\s*\\((new in|novo no) ReMoto [0-9.]+\\)$", "");
    }

    /**
     * Whether the screen has this part in cards, and not in a section of its own (editor.html): what is
     * said of the tracts, all but the synaptic noise, is in the card of each tract, from the top of the
     * screen. Such a part has no address in the screen, and its entry opens it at the top.
     */
    private static boolean inCards(String screen, int part) {
        return screen.equals("input") && part != 1;
    }

    /** One entry per operation of the OpenAPI description, with the anchor of the Swagger UI (tag/operationId). */
    private List<Map<String, String>> api() throws Exception {
        String body = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode doc = JSON.readTree(body);
        Map<String, String> tagDescriptions = new LinkedHashMap<>();
        for (JsonNode tag : doc.path("tags")) {
            tagDescriptions.put(tag.path("name").asString(), tag.path("description").asString(""));
        }
        List<Map<String, String>> entries = new ArrayList<>();
        for (Map.Entry<String, JsonNode> path : doc.path("paths").properties()) {
            for (Map.Entry<String, JsonNode> op : path.getValue().properties()) {
                JsonNode o = op.getValue();
                if (!o.has("operationId")) {
                    continue;
                }
                String tag = o.path("tags").path(0).asString("default");
                StringBuilder text = new StringBuilder(o.path("description").asString(""));
                for (JsonNode p : o.path("parameters")) {
                    text.append(' ').append(p.path("name").asString()).append(' ')
                            .append(p.path("description").asString(""));
                }
                Map<String, String> e = new LinkedHashMap<>();
                e.put("method", op.getKey().toUpperCase(Locale.ROOT));
                e.put("path", path.getKey());
                e.put("summary", o.path("summary").asString(""));
                e.put("tag", tag);
                e.put("tagDescription", tagDescriptions.getOrDefault(tag, ""));
                e.put("text", text.toString().trim());
                e.put("anchor", tag + "/" + o.path("operationId").asString());
                entries.add(e);
            }
        }
        return entries;
    }

    private static Map<String, String> entry(String kind, String screen, String title, String section, String text) {
        Map<String, String> e = new LinkedHashMap<>();
        e.put("kind", kind);
        if (screen != null) {
            e.put("screen", screen);
        }
        e.put("title", title);
        if (section != null) {
            e.put("section", section);
        }
        e.put("text", text);
        return e;
    }

    private static String nonNull(String s) {
        return s == null ? "" : s;
    }
}
