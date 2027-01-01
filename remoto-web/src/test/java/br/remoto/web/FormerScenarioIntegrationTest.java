package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.sim.SimulationService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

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
 * that has it. So is who asks for the former name of one that was renamed (issue #193). A copy that
 * someone has is theirs, and runs.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class FormerScenarioIntegrationTest {

    private static final String FORMER = "remoto-17-default-soleus-contraction-calibrated";
    private static final String RENAMED = "remoto-17-default-soleus-contraction";
    private static final String USE = "legacy-soleus-contraction";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    SimulationService simulations;

    private final List<String> runs = new ArrayList<>();

    /** The runs leave before the temporary folder is deleted: Windows does not delete an open file. */
    @AfterEach
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void theRunsLeave() throws InterruptedException {
        while (runs.stream().anyMatch(simulations::isActive)) {
            Thread.sleep(50);
        }
    }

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

    /** The former name of a scenario that is still here, under another name (issue #193). */
    @Test
    void theApiSaysTheNewNameOfAScenarioThatWasRenamed() throws Exception {
        mvc.perform(get("/api/scenarios/public/" + RENAMED).header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB"))
                .andExpect(status().isGone()).andExpect(jsonPath("$.reason").value("renamed"))
                .andExpect(jsonPath("$.use").value(USE)).andExpect(jsonPath("$.lastRelease").value("4.9.0"))
                .andExpect(jsonPath("$.detail").value("The scenario " + RENAMED + " (A1) is now called " + USE
                        + ". The last release with the old name is 4.9.0."));
        mvc.perform(get("/api/scenarios/public/" + RENAMED).header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(jsonPath("$.detail").value("O cenário " + RENAMED + " (A1) agora se chama " + USE
                        + ". A última versão com o nome antigo é a 4.9.0."));
    }

    /**
     * A run made under the former name is of the same scenario: its results and its row in the list lead
     * to it, and "Edit" makes a copy of what ran.
     */
    @Test
    void aRunMadeUnderTheFormerNameIsOfTheScenarioAsItIsNow() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = runUnder(RENAMED, session);

        mvc.perform(get("/api/runs/" + id).session(session)).andExpect(jsonPath("$.scenarioOrigin").value("public"))
                .andExpect(jsonPath("$.scenarioId").value(USE))
                .andExpect(jsonPath("$.run.scenarioId").value(RENAMED));
        mvc.perform(get("/ui/runs").session(session)).andExpect(content().string(containsString("data-scenario=\"" + USE + "\"")))
                .andExpect(content().string(containsString("data-codigo=\"A1\"")));
        String editor = mvc.perform(post("/ui/scenarios/edit-copy").param("publicScenarioId", USE).param("runId", id)
                        .session(session).header("HX-Request", "true").with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getHeader("HX-Redirect");
        String copy = editor.substring(editor.lastIndexOf('/') + 1, editor.indexOf('?'));
        mvc.perform(get("/api/scenarios/" + copy).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.durationMs").value(5.0));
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
        Scenario copy = json.read(Path.of("..", "scenarios", "ankle-perturbations.json"), Scenario.class).withDuration(5);
        String imported = mvc.perform(multipart("/api/scenarios/import")
                        .file(new MockMultipartFile("files", FORMER + ".json", "application/json", json.toBytes(copy)))
                        .session(session).with(csrf()))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.<List<String>>read(imported, "$.created[*].id").getFirst();
        assertThat(id).as("a copy has an id of its own").isNotEqualTo(FORMER);

        submit("{\"scenarioId\":\"" + id + "\"}", session);
    }

    /** A run made with the scenario while it was public: the results do not call it deleted. */
    @Test
    void aRunOfItSaysItIsOfAnEarlierRelease() throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/api/runs/" + runUnder(FORMER, session)).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.scenarioOrigin").value("former"));
    }

    /** Runs 5 ms of the scenario under an id that it had, as an earlier release did; the id of the run. */
    private String runUnder(String id, MockHttpSession session) throws Exception {
        Scenario before = new JsonCodec().read(Path.of("..", "scenarios", USE + ".json"), Scenario.class)
                .withDuration(5).withId(id);
        return submit("{\"scenario\":" + new String(new JsonCodec().toBytes(before),
                java.nio.charset.StandardCharsets.UTF_8) + "}", session);
    }

    private String submit(String body, MockHttpSession session) throws Exception {
        String run = mvc.perform(post("/api/runs").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(run, "$.runId");
        runs.add(id);
        return id;
    }
}
