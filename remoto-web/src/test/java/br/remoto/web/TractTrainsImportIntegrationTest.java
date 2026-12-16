package br.remoto.web;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.LegacySettings;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The spike trains of a descending tract imported in the editor from a CSV file, and downloaded
 * as one (issue #138). The files and what each must give are those of
 * {@code python/tests/data/tract_trains}, which the tests of pyremoto read through
 * {@code Scenario.set_tract_trains}: the browser gives a tract the same trains, to the last bit,
 * and the same number of axons.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class TractTrainsImportIntegrationTest {

    private static final Path FILES = Path.of("..", "python", "tests", "data", "tract_trains");
    private static final String TRACT = "DT:CM_ext";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    private final JsonCodec json = new JsonCodec();

    @Test
    @SuppressWarnings("unchecked")
    void theBrowserGivesTheTrainsAndAxonsThatPyremotoGives() throws Exception {
        String id = copyAs("ana");
        Map<String, Object> doc = json.fromBytes(Files.readAllBytes(FILES.resolve("cases.json")), Map.class);
        int imported = 0;
        for (Map<String, Object> c : (List<Map<String, Object>>) doc.get("cases")) {
            String file = (String) c.get("file");
            String axons = c.get("axons") == null ? "" : c.get("axons").toString();
            String before = etag("ana", id);
            MvcResult r = importFile(id, file, Files.readAllBytes(FILES.resolve(file)), axons, before);
            if (c.containsKey("error")) {
                // back to the screen, at the card of the import, with the reason
                assertThat(r.getResponse().getRedirectedUrl()).as(file).contains("screen=input").endsWith("#trens");
                assertThat((List<String>) r.getFlashMap().get("trainErrors")).as(file).singleElement().asString()
                        .contains(file + " was not imported");
                assertThat(etag("ana", id)).as(file + ": the scenario is as it was").isEqualTo(before);
                continue;
            }
            assertThat(r.getResponse().getRedirectedUrl()).as(file).contains("screen=input").endsWith("#trens");
            Scenario s = scenario("ana", id);
            List<List<Double>> expected = ((List<List<Number>>) c.get("trains")).stream()
                    .map(t -> t.stream().map(Number::doubleValue).toList()).toList();
            assertThat(trains(s)).as(file).isEqualTo(expected);
            assertThat(quantity(s)).as(file).isEqualTo(((List<?>) c.get("trains")).size());
            imported++;
        }
        assertThat(imported).isEqualTo(8);
    }

    @Test
    void theDownloadedFileImportsBackAsTheSameTrains() throws Exception {
        String id = copyAs("bia");
        byte[] csv = "axon,time_ms\n3,0.1\n0,12.5\n0,0.30000000000000004\n".getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/editor/" + id + "/trains").file(file("mine.csv", csv)).session(session("bia"))
                        .param("tract", TRACT).param("axons", "6").param("etag", etag("bia", id)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                // the axons given keep the two at the end without spikes
                .andExpect(flash().attribute("importedTrains", containsString("6 spike trains, 3 spikes")));
        List<List<Double>> first = trains(scenario("bia", id));
        assertThat(first).hasSize(6);

        MvcResult download = mvc.perform(get("/editor/" + id + "/trains.csv").param("tract", TRACT)
                        .session(session("bia")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("spike-trains-CM_ext.csv")))
                .andReturn();
        assertThat(download.getResponse().getContentType()).startsWith("text/csv");
        byte[] again = download.getResponse().getContentAsByteArray();
        assertThat(new String(again, StandardCharsets.UTF_8))
                .isEqualTo("axon,time_ms\n0,0.30000000000000004\n0,12.5\n3,0.1\n");

        importFile(id, "spike-trains-CM_ext.csv", again, "6", etag("bia", id));
        assertThat(trains(scenario("bia", id))).isEqualTo(first);
    }

    @Test
    void theImportSaysWhatTheRunWillNotReachAndWhatChanged() throws Exception {
        String id = copyAs("caio");
        Scenario before = scenario("caio", id);
        byte[] csv = ("0,1\n1,2\n1," + (before.durationMs() + 1) + "\n").getBytes(StandardCharsets.UTF_8);
        mvc.perform(multipart("/editor/" + id + "/trains").file(file("late.csv", csv)).session(session("caio"))
                        .param("tract", "DT:CM_flex").param("etag", etag("caio", id)).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("trainNotes", hasItem(containsString("from 100 to 2"))))
                .andExpect(flash().attribute("trainNotes", hasItem(containsString("1 of the 3 spikes"))))
                // CM_flex is not active in this scenario: the trains are kept, and the page says so
                .andExpect(flash().attribute("trainNotes", hasItem(containsString("is not active"))));

        mvc.perform(get("/editor/" + id).param("screen", "input").session(session("caio")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"trens\"")))
                .andExpect(content().string(containsString("trains.csv?tract=DT:CM_flex")))
                .andExpect(content().string(containsString("2 trains, 3 spikes")));
    }

    @Test
    void anotherAreaCannotImportIntoTheScenarioNorDownloadIt() throws Exception {
        String id = copyAs("dani");
        mvc.perform(multipart("/editor/" + id + "/trains").file(file("x.csv", "0,1\n".getBytes(StandardCharsets.UTF_8)))
                        .session(session("eva")).param("tract", TRACT).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/editor/" + id + "/trains.csv").param("tract", TRACT).session(session("dani")))
                .andExpect(status().isNotFound());
    }

    private MvcResult importFile(String id, String name, byte[] content, String axons, String etag) throws Exception {
        return mvc.perform(multipart("/editor/" + id + "/trains").file(file(name, content)).session(session("ana"))
                        .param("tract", TRACT).param("axons", axons).param("etag", etag).with(csrf()))
                .andReturn();
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "text/csv", content);
    }

    private String copyAs(String username) throws Exception {
        MvcResult r = mvc.perform(post("/api/scenarios/public/remoto-17-default-soleus-contraction/copy")
                        .session(session(username)).with(csrf()))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    private String etag(String username, String id) throws Exception {
        String header = mvc.perform(get("/api/scenarios/" + id).session(session(username)))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return header == null ? null : header.replace("\"", "");
    }

    private Scenario scenario(String username, String id) throws Exception {
        byte[] body = mvc.perform(get("/api/scenarios/" + id).session(session(username)))
                .andReturn().getResponse().getContentAsByteArray();
        return json.fromBytes(body, Scenario.class);
    }

    /** The trains of CM_ext in the settings, as numbers. */
    private static List<List<Double>> trains(Scenario s) {
        Object all = LegacyJson.toConfig(s.legacy()).settings().get(LegacySettings.TRACT_SPIKE_TRAINS);
        List<?> tract = (List<?>) ((Map<?, ?>) all).get(TRACT);
        return tract.stream()
                .map(train -> ((List<?>) train).stream().map(t -> ((Number) t).doubleValue()).toList())
                .toList();
    }

    private static int quantity(Scenario s) {
        LegacyConfig.Table t = LegacyJson.toConfig(s.legacy()).tables().get("NEURON_TYPE");
        int n = t.columns().indexOf("CD_NUCLEUS");
        int ty = t.columns().indexOf("CD_NEURON_TYPE");
        int q = t.columns().indexOf("QUANTITY");
        return t.rows().stream().filter(r -> "DT".equals(r.get(n)) && "CM_ext".equals(r.get(ty)))
                .map(r -> ((Number) r.get(q)).intValue()).findFirst().orElseThrow();
    }

    /** Uma sessão do navegador por nome, como se cada pessoa usasse o seu (não há login). */
    private final java.util.Map<String, MockHttpSession> sessions = new java.util.HashMap<>();

    private MockHttpSession session(String who) {
        return sessions.computeIfAbsent(who, k -> new MockHttpSession());
    }
}
