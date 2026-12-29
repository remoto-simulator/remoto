package br.remoto.web;

import br.remoto.web.sim.ExampleRun;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The finished example of the welcome panel (Phase 5, "the first 60 seconds": a first visit had
 * nothing to look at before choosing a scenario and waiting for it).
 *
 * <p>It was left out at first because a result stored once would have to be redone at every change
 * of the engine. So it is computed by the server, named after the engine version and the hash of the
 * scenario: this test checks that the copy opens finished at once, that it is the run the scenario
 * gives, that an old copy goes when the new one is made, and that before there is a copy the button
 * still works, running the scenario.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ExampleRunIntegrationTest {

    private static final String SCENARIO = "legacy-h-reflex-m-wave";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.example.scenario-id", () -> SCENARIO);
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ExampleRun example;

    @Test
    void theExampleOpensFinishedAndIsTheRunOfItsScenario() throws Exception {
        MockHttpSession session = new MockHttpSession();

        String page = mvc.perform(get("/").session(session).header("Accept-Language", "pt-BR"))
                .andReturn().getResponse().getContentAsString();
        assertThat(page).as("the home page offers the example, and names it by the Portuguese name of its scenario")
                .contains("/ui/runs/example", "Abrir um exemplo", "O exemplo é Curva do reflexo H e da onda M:");

        // a copy of an older engine is in the folder: it goes when the current one is made. It is there before the
        // first click, which starts to make the current one in the background (#258)
        Path examples = data.resolve("examples");
        Files.createDirectories(examples);
        Path stale = examples.resolve(SCENARIO + "--0.0.1--000000000000.zip");
        Files.writeString(stale, "an old engine");

        // before the server has a copy, the button runs the scenario, as "Run" would
        String ran = submitExample(session);
        assertThat(waitUntilFinished(session, ran)).as("without a copy, the scenario runs").isEqualTo("DONE");

        Path copy = prepare();
        assertThat(copy.getFileName().toString()).as("named after the scenario, the engine and the scenario hash")
                .startsWith(SCENARIO + "--").endsWith(".zip");
        assertThat(copy.getFileName().toString()).as("of a fixed length, although the version of the engine grows with each suffix (#224)")
                .hasSize(SCENARIO.length() + "--000000000000--000000000000.zip".length());
        assertThat(stale).as("the copy of another engine version is removed").doesNotExist();
        assertThat(prepare()).as("an existing copy is not computed again").isEqualTo(copy);
        try (Stream<Path> areas = Files.list(data.resolve("sessions"))) {
            assertThat(areas.toList()).as("the area the copy was computed in is removed; only the visitor's stays")
                    .hasSize(1);
        }

        // with the copy, the example is a finished run of the visitor at once
        String copied = submitExample(session);
        String view = mvc.perform(get("/api/runs/" + copied).session(session)).andReturn().getResponse()
                .getContentAsString();
        assertThat((String) JsonPath.read(view, "$.run.status")).as("the example opens finished, no wait")
                .isEqualTo("DONE");
        assertThat((String) JsonPath.read(view, "$.scenarioOrigin"))
                .as("it leads back to its public scenario, like a run of it").isEqualTo("public");
        assertThat(body(session, "/api/runs/" + copied + "/results/emg-bruto-SOL.csv"))
                .as("the copy is the run the scenario gives with the current engine: same EMG, sample by sample")
                .isEqualTo(body(session, "/api/runs/" + ran + "/results/emg-bruto-SOL.csv"));

        // a second click opens the same copy: one per area, not one per click (issue #72, S14)
        assertThat(submitExample(session)).as("the copy already there opens again").isEqualTo(copied);
        String api = mvc.perform(get("/api/runs").session(session)).andReturn().getResponse().getContentAsString();
        assertThat(api).as("and no third run was made").doesNotContain("QUEUED");

        String list = mvc.perform(get("/ui/runs").session(session)).andReturn().getResponse().getContentAsString();
        assertThat(List.of(ran, copied)).as("both are runs of the visitor, in the list").allMatch(list::contains);
        assertThat(list.split("data-run-id=", -1)).as("two runs, no third").hasSize(3);
    }

    private Path prepare() {
        return example.prepare().orElseThrow();
    }

    private String submitExample(MockHttpSession session) throws Exception {
        String trigger = mvc.perform(post("/ui/runs/example").session(session).with(csrf()))
                .andReturn().getResponse().getHeader("HX-Trigger");
        assertThat(trigger).as("the page opens the example through the HX-Trigger header").isNotNull();
        return JsonPath.read(trigger, "$['abrir-execucao']");
    }

    private String body(MockHttpSession session, String path) throws Exception {
        var started = mvc.perform(get(path).session(session)).andReturn();
        var result = started.getRequest().isAsyncStarted()
                ? mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch(started)).andReturn()
                : started;
        assertThat(result.getResponse().getStatus()).as("GET " + path).isEqualTo(200);
        return result.getResponse().getContentAsString();
    }

    private String waitUntilFinished(MockHttpSession session, String runId) throws Exception {
        String status = "";
        for (int i = 0; i < 1200; i++) {
            status = JsonPath.read(body(session, "/api/runs/" + runId), "$.run.status");
            if (status.equals("DONE") || status.equals("FAILED") || status.equals("CANCELED")) {
                return status;
            }
            Thread.sleep(50);
        }
        return status;
    }

}
