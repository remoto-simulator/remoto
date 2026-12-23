package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A public scenario that left (issue #195) is not "not found": whoever asks for it by its id, in a
 * script, a saved link or a page open since before, is told what to use instead and the last release
 * that has it. A copy that someone has is theirs, and runs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class FormerScenarioIntegrationTest {

    private static final String FORMER = "remoto-17-default-soleus-contraction-calibrated";
    private static final String USE = "remoto-17-default-soleus-contraction";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void theApiSaysWhatToUseInstead() throws Exception {
        List<MockHttpServletRequestBuilder> asks = List.of(
                get("/api/scenarios/public/" + FORMER),
                get("/api/scenarios/public/" + FORMER + "/export"),
                post("/api/scenarios/public/" + FORMER + "/copy").with(csrf()),
                post("/api/runs").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publicScenarioId\":\"" + FORMER + "\"}"));
        for (MockHttpServletRequestBuilder ask : asks) {
            mvc.perform(ask.header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB"))
                    .andExpect(status().isGone())
                    .andExpect(jsonPath("$.use").value(USE))
                    .andExpect(jsonPath("$.lastRelease").value("4.9.0"))
                    .andExpect(jsonPath("$.detail").value("The scenario " + FORMER + " (A30) was withdrawn. Use " + USE
                            + " instead. The last release that has it is 4.9.0."));
        }
        mvc.perform(get("/api/scenarios/public/" + FORMER).header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(jsonPath("$.detail").value("O cenário " + FORMER + " (A30) foi retirado. Use " + USE
                        + " no lugar. A última versão que o tem é a 4.9.0."));
    }

    @Test
    void anIdNeverKnownIsStillNotFound() throws Exception {
        mvc.perform(get("/api/scenarios/public/no-such-scenario")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.use").doesNotExist());
    }

    /** A list left open since before the scenario left still has its card, with Copy and Edit. */
    @Test
    void thePageSaysItToo() throws Exception {
        for (String action : List.of("/ui/scenarios/copy", "/ui/scenarios/edit-copy")) {
            mvc.perform(post(action).param("publicScenarioId", FORMER).header("HX-Request", "true")
                            .header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB").with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(content().string(containsString("Use " + USE + " instead")));
        }
    }

    /** The clone of an earlier release, imported from its file: its own configuration, so it runs. */
    @Test
    void aCopyThatSomeoneHasKeepsRunning() throws Exception {
        MockHttpSession session = new MockHttpSession();
        JsonCodec json = new JsonCodec();
        Scenario copy = json.read(Path.of("..", "scenarios", "ankle-clonus-calibrated.json"), Scenario.class).withDuration(5);
        String imported = mvc.perform(multipart("/api/scenarios/import")
                        .file(new MockMultipartFile("files", FORMER + ".json", "application/json", json.toBytes(copy)))
                        .session(session).with(csrf()))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.<List<String>>read(imported, "$.created[*].id").getFirst();
        assertThat(id).as("a copy has an id of its own").isNotEqualTo(FORMER);

        mvc.perform(post("/api/runs").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scenarioId\":\"" + id + "\"}")).andExpect(status().is2xxSuccessful());
    }

    /** A run made with the scenario while it was public: the results do not call it deleted. */
    @Test
    void aRunOfItSaysItIsOfAnEarlierRelease() throws Exception {
        MockHttpSession session = new MockHttpSession();
        Scenario before = new JsonCodec().read(Path.of("..", "scenarios", USE + ".json"), Scenario.class)
                .withDuration(5).withId(FORMER);
        String run = mvc.perform(post("/api/runs").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":" + new String(new JsonCodec().toBytes(before),
                                java.nio.charset.StandardCharsets.UTF_8) + "}"))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/runs/" + JsonPath.<String>read(run, "$.runId")).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.scenarioOrigin").value("former"));
    }
}
