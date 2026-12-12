package br.remoto.web.editor;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.ui.ScenarioTexts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    /** One entry per screen, with its introduction and notes, one per field of it, and one per public scenario. */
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
                for (LegacyScreen.Part part : screen.parts()) {
                    String partTitle = part.title() == null ? "" : EditorTexts.t(part.title());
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
