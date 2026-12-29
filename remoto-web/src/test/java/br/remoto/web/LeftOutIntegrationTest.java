package br.remoto.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * "What to save" on the web (issue #255), end to end: a run from the page and from the API leaves out the
 * groups it is told to, its manifest and its pages say so, an output that is not there is explained instead of
 * just missing, and the run again keeps the choice or, on request, saves everything.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class LeftOutIntegrationTest {

    /** 50 ms, with force, EMG and marked neurons. */
    private static final String SCENARIO = "legacy-h-reflex-m-wave";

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
    void theBoxesOfThePageDecideWhatIsSavedAndTheRunSaysIt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String complete = started(session, post("/ui/runs").param("publicScenarioId", SCENARIO));
        String all = started(session, post("/ui/runs").param("publicScenarioId", SCENARIO).param("choice", "true")
                .param("saved", "force", "emg", "membrane"));
        String onlyEmg = started(session, post("/ui/runs").param("publicScenarioId", SCENARIO).param("choice", "true")
                .param("saved", "emg"));
        String none = started(session, post("/ui/runs").param("publicScenarioId", SCENARIO).param("choice", "true"));

        String whole = finished(session, complete);
        assertThat(whole).as("a request without the boxes saves everything").doesNotContain("\"without\"");
        assertThat(finished(session, all)).as("every box ticked is the complete run").doesNotContain("\"without\"");
        List<String> names = JsonPath.read(whole, "$.results");
        String partial = finished(session, onlyEmg);
        assertThat((List<String>) JsonPath.read(partial, "$.run.without")).containsExactly("force", "membrane");
        assertThat((List<String>) JsonPath.read(partial, "$.results")).containsExactlyInAnyOrderElementsOf(names.stream()
                .filter(n -> !n.matches("(forca|musculo|tendao|mt|fuso|otg|articulacao|sinais)-.*|torque")).toList());
        assertThat(text(session, get("/api/runs/" + onlyEmg + "/results/emg-SOL.csv")))
                .as("what is saved is the same").isEqualTo(text(session, get("/api/runs/" + complete + "/results/emg-SOL.csv")));
        assertThat((List<String>) JsonPath.read(finished(session, none), "$.run.without"))
                .as("every box cleared: the spikes and the tables").containsExactly("force", "emg", "membrane");

        // the menu has only what the run has, and still opens on something
        String menu = text(session, get("/api/runs/" + onlyEmg + "/menu"));
        assertThat((String) JsonPath.read(menu, "$.initial.graphic")).isEqualTo("EMG");
        String least = text(session, get("/api/runs/" + none + "/menu"));
        assertThat((List<String>) JsonPath.read(least, "$.types[*].value")).contains("neural", "properties", "summary");
        assertThat(least).as("of the muscle, only what is in the table of the motor units").contains("\"twitchPeak\"")
                .doesNotContain("\"EMG\"").doesNotContain("\"muscleForce\"");

        // an output that was left out says why, in the language of the page
        MockHttpServletResponse csv = answer(session, get("/api/runs/" + onlyEmg + "/results/forca-SOL.csv")
                .header("Accept-Language", "pt-BR"));
        assertThat(csv.getStatus()).isEqualTo(404);
        assertThat(csv.getContentAsString()).contains("rodou sem salvar").contains("força");
        MockHttpServletResponse view = answer(session, get("/api/runs/" + none + "/view").param("type", "biomechanical")
                .param("nucleus", "SOL").param("graphic", "EMG"));
        assertThat(view.getContentAsString()).contains("run without saving this group: EMG");
        assertThat(text(session, get("/api/runs/" + onlyEmg + "/view.csv").param("type", "biomechanical")
                .param("nucleus", "SOL").param("graphic", "EMG"))).contains("# not saved by the run: force, membrane");

        // again: with the same choice, or complete
        assertThat((List<String>) JsonPath.read(finished(session, started(session, post("/ui/runs/" + onlyEmg + "/rerun"))),
                "$.run.without")).containsExactly("force", "membrane");
        assertThat(finished(session, started(session, post("/ui/runs/" + onlyEmg + "/rerun").param("complete", "true"))))
                .doesNotContain("\"without\"");
    }

    @Test
    void aBatchLeavesOutTheSameInEveryRunAndItsPageSaysIt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String batch = text(session, post("/api/batches").contentType("application/json").content(
                "{\"publicScenarioId\":\"" + SCENARIO + "\",\"repetitions\":2,\"without\":[\"force\"]}"));
        String id = JsonPath.read(batch, "$.batchId");
        List<String> runs = JsonPath.read(batch, "$.runs[*].runId");
        for (String run : runs) {
            assertThat((List<String>) JsonPath.read(finished(session, run), "$.run.without")).containsExactly("force");
        }
        String page = text(session, get("/batches/" + id));
        assertThat(page).contains("Not saved in these simulations, by choice: force, muscle, receptors and joint.")
                .as("the measures proposed are of what there is").doesNotContain("<code>mean(forca-SOL)</code>")
                .doesNotContain("<code>forca-SOL</code>").contains("<code>disparos-SOL</code>").contains("<code>emg-SOL</code>");
        MockHttpServletResponse measure = answer(session, get("/api/batches/" + id + "/summary").param("measure",
                "mean(forca-SOL)"));
        assertThat(measure.getStatus()).isEqualTo(400);
        assertThat(measure.getContentAsString()).contains("run without saving this group");

        // "Several seeds" from a run: its own choice without the boxes, and that of the boxes with them
        String own = answer(session, post("/ui/runs/" + runs.get(0) + "/batch").param("repetitions", "2"))
                .getHeader("HX-Redirect");
        assertThat((List<List<String>>) JsonPath.read(text(session, get("/api" + own)), "$.runs[*].without"))
                .containsOnly(List.of("force"));
        String boxes = answer(session, post("/ui/runs/" + runs.get(0) + "/batch").param("repetitions", "2")
                .param("choice", "true").param("saved", "force", "membrane")).getHeader("HX-Redirect");
        assertThat((List<List<String>>) JsonPath.read(text(session, get("/api" + boxes)), "$.runs[*].without"))
                .containsOnly(List.of("emg"));
    }

    @Test
    void anUnknownGroupIsRefusedAndThePagesHaveTheBoxes() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletResponse unknown = answer(session, post("/api/runs").contentType("application/json")
                .content("{\"publicScenarioId\":\"" + SCENARIO + "\",\"without\":[\"spikes\"]}"));
        assertThat(unknown.getStatus()).isEqualTo(400);
        assertThat(unknown.getContentAsString()).contains("force, emg, membrane");
        assertThat(answer(session, post("/api/runs").contentType("application/json").content(
                "{\"publicScenarioId\":\"" + SCENARIO + "\",\"without\":[null]}")).getStatus()).as("a null in the list").isEqualTo(400);
        assertThat((List<?>) JsonPath.read(text(session, get("/api/runs")), "$")).as("nothing was submitted").isEmpty();

        String list = text(session, get("/ui/scenarios"));
        String form = list.substring(list.indexOf("name=\"publicScenarioId\" value=\"" + SCENARIO + "\""));
        form = form.substring(0, form.indexOf("</form>"));
        assertThat(form).as("the form that runs a scenario: closed, every box ticked").contains("<details class=\"o-que-salvar\">")
                .contains("name=\"choice\" value=\"true\"");
        for (String group : List.of("force", "emg", "membrane")) {
            assertThat(form).containsPattern("name=\"saved\" value=\"" + group + "\" checked");
        }
        assertThat(form).as("the page says that the muscle is computed all the same")
                .contains("Everything is computed in any case, the muscle included");
    }

    private String started(MockHttpSession session, MockHttpServletRequestBuilder request) throws Exception {
        String trigger = answer(session, request).getHeader("HX-Trigger");
        assertThat(trigger).as("the run started").isNotNull();
        return JsonPath.read(trigger, "$.abrir-execucao");
    }

    /** The view of the run once it is done. */
    private String finished(MockHttpSession session, String runId) throws Exception {
        for (int i = 0; i < 2400; i++) {
            String view = text(session, get("/api/runs/" + runId));
            String status = JsonPath.read(view, "$.run.status");
            if (List.of("DONE", "FAILED", "CANCELED").contains(status)) {
                assertThat(status).as(view).isEqualTo("DONE");
                return view;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("the run " + runId + " did not end");
    }

    private String text(MockHttpSession session, MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response = answer(session, request);
        assertThat(response.getStatus()).as(response.getContentAsString()).isBetween(200, 299);
        return response.getContentAsString();
    }

    private MockHttpServletResponse answer(MockHttpSession session, MockHttpServletRequestBuilder request) throws Exception {
        MockHttpServletResponse response = mvc.perform(request.session(session).with(csrf())).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return response;
    }
}
