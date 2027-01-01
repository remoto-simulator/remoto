package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Phase 5 of the interface plan, end to end: a run opens on the graphic its scenario is about,
 * leads back to that scenario, runs again with the same configuration, and can be kept from the
 * automatic cleanup; the page says what is kept and offers to export or erase all of it.
 *
 * <p>The scenario is the public H reflex and M wave (50 ms, the posterior tibial nerve stimulated),
 * short enough to run whole in a test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ResearchLoopIntegrationTest {

    private static final String SCENARIO = "legacy-h-reflex-m-wave";

    /** 60 s of simulated time: minutes of work, so it is still going when a test acts on it. */
    private static final String LONG_SCENARIO = "legacy-fatigue-mg";

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    /**
     * The list of runs names its rows from the public scenarios, which the application keeps read for as
     * long as it is up (issue #257). With their configurations they held some 85 MB of the heap, which the
     * simulations and the memory guard then go without, on the server and in each application that the
     * tests start. A failure means the pages keep the configurations again.
     */
    @Test
    void theListOfRunsKeepsThePublicScenariosWithoutTheirConfiguration(@Autowired ApplicationContext application) throws Exception {
        body(new MockHttpSession(), "/ui/runs");
        Object kept = ReflectionTestUtils.getField(application.getBean("pageController"), "lastPublicRead");
        assertThat(kept).as("what the list of runs read of the public scenarios").isNotNull();
        List<Scenario> scenarios = ReflectionTestUtils.invokeMethod(kept, "scenarios");
        assertThat(scenarios).as("the public scenarios, by which the rows are named")
                .extracting(Scenario::id).contains(SCENARIO);
        assertThat(scenarios.stream().filter(s -> !s.legacy().isEmpty()).map(Scenario::id))
                .as("the scenarios kept with their configuration, which no row uses").isEmpty();
    }

    @Test
    void aRunLeadsBackToItsScenarioRunsAgainAndCanBeKept() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String runId = submit(session, post("/ui/runs").param("publicScenarioId", SCENARIO));
        assertThat(waitUntilFinished(session, runId)).as("the H reflex scenario runs to the end").isEqualTo("DONE");

        // the first 60 seconds: the screen opens on the EMG of a muscle the stimulated nerve reaches,
        // not on "Muscle Velocity", a flat line in this isometric run
        String menu = body(session, "/api/runs/" + runId + "/menu");
        assertThat((String) JsonPath.read(menu, "$.initial.graphic"))
                .as("a nerve stimulus scenario opens on the EMG, where the M wave and the H reflex are").isEqualTo("EMG");
        assertThat(List.of("SOL", "MG", "LG")).as("the posterior tibial nerve reaches the triceps surae")
                .contains((String) JsonPath.read(menu, "$.initial.nucleus"));

        // the menu and the chart in Portuguese on a page in Portuguese; the codes the page sends back
        // stay as they are (Phase 5: the server built them in English only)
        var ptMenu = mvc.perform(get("/api/runs/" + runId + "/menu").session(session).header("Accept-Language", "pt-BR"))
                .andReturn().getResponse();
        ptMenu.setCharacterEncoding("UTF-8");
        String pt = ptMenu.getContentAsString();
        assertThat((List<String>) JsonPath.read(pt, "$.types[*].label")).as("the types of graphic, translated")
                .contains("Elementos biomecânicos");
        assertThat((List<String>) JsonPath.read(pt, "$.types[*].value")).as("their values are the same codes")
                .contains("biomechanical");
        assertThat((List<String>) JsonPath.read(pt, "$.muscles[*].label")).contains("Sóleo");
        var ptView = mvc.perform(get("/api/runs/" + runId + "/view").session(session).header("Accept-Language", "pt-BR")
                .param("type", "biomechanical").param("nucleus", "SOL").param("graphic", "EMG")).andReturn().getResponse();
        ptView.setCharacterEncoding("UTF-8");
        assertThat((String) JsonPath.read(ptView.getContentAsString(), "$.xLabel")).as("the time axis")
                .isEqualTo("Tempo [ms]");

        // the run is shown under the Portuguese name of its scenario, as the scenario list shows it;
        // the manifest keeps the name it ran under, which is provenance
        var ptRun = mvc.perform(get("/api/runs/" + runId).session(session).header("Accept-Language", "pt-BR"))
                .andReturn().getResponse();
        ptRun.setCharacterEncoding("UTF-8");
        String ptRunJson = ptRun.getContentAsString();
        assertThat((String) JsonPath.read(ptRunJson, "$.displayName")).as("the name the page shows, with the capital of every title")
                .isEqualTo("Curva do reflexo H e da onda M");
        assertThat((String) JsonPath.read(ptRunJson, "$.run.scenarioName")).as("the name stored in the run")
                .isEqualTo("H-reflex and M-wave curve");
        var ptList = mvc.perform(get("/ui/runs").session(session).header("Accept-Language", "pt-BR"))
                .andReturn().getResponse();
        ptList.setCharacterEncoding("UTF-8");
        assertThat(ptList.getContentAsString()).as("the list of runs, in the language of the page")
                .contains("Curva do reflexo H e da onda M")
                .doesNotContain("H-reflex and M-wave curve");
        // under the name, how much time the run simulates, as the card of the scenario says it
        // (01/12/2026: the list showed only how long the run took)
        assertThat(ptList.getContentAsString()).as("the simulated time of the run, in the name of the run")
                .containsPattern("class=\"nome-execucao\" role=\"cell\"><span class=\"nome\"><span\\s+class=\"codigo-cenario\">B1</span>"
                        + "<span\\s+class=\"nome-texto\">Curva do reflexo H e da onda M</span></span>"
                        + "\\s*<span class=\"meta duracao-simulada\">50 ms simulados</span>");
        // the row says which scenario made the run, so that its card shows the run (06/12/2026)
        assertThat(ptList.getContentAsString()).as("the run names its scenario, its origin, its code and its group")
                .contains("data-scenario=\"legacy-h-reflex-m-wave\"").contains("data-origem=\"public\"")
                .contains("data-codigo=\"B1\"").contains("data-tema=\"B. Reflexos e estimulação do nervo\"")
                .doesNotContain("data-copia=");
        // B1 is legacy, with six calibrated versions: its results say so (issue #169). B11 is kept to
        // compare, and is not one of them (issue #194)
        assertThat(ptList.getContentAsString()).as("a run of a legacy scenario, and its calibrated versions")
                .contains("data-legado=\"true\"").contains("data-calibradas=\"B12, B13, B14, B15, B16, B17\"");
        String enList = mvc.perform(get("/ui/runs").session(session)).andReturn().getResponse().getContentAsString();
        assertThat(enList).as("in English too").contains("<span class=\"meta duracao-simulada\">50 ms simulated</span>");
        // an eye opens the run, and says what a click gives by its state (04/12/2026: nothing showed it)
        assertThat(ptList.getContentAsString()).as("a finished run offers its results, and names the run for a reader")
                .contains("aria-label=\"Ver resultados: Curva do reflexo H e da onda M\" title=\"Ver resultados\">");
        assertThat(enList).as("in English").contains("title=\"View results\">");

        // who comes back finds the run on the home page, a click from its results (01/12/2026)
        var ptHome = mvc.perform(get("/").session(session).header("Accept-Language", "pt-BR")).andReturn().getResponse();
        ptHome.setCharacterEncoding("UTF-8");
        String home = ptHome.getContentAsString();
        assertThat(home.substring(home.indexOf("class=\"recentes\""), home.indexOf("id=\"detalhe\"")))
                .as("\"Continue de onde parou\", with the run, what it is in one line, and all of them a click away")
                .contains("Continue de onde parou")
                .contains("data-abrir-run=\"" + runId + "\"")
                .contains("<strong><span class=\"codigo-cenario\">B1</span>Curva do reflexo H e da onda M</strong>")
                .contains("concluída").contains("50 ms simulados").contains("executado em ")
                .contains("data-ver-simulacoes").contains("Ver todas as simulações (1)</a>");

        // the research loop: from the run to its scenario
        String view = body(session, "/api/runs/" + runId);
        assertThat((String) JsonPath.read(view, "$.scenarioOrigin"))
                .as("a run of a public scenario names it as public, so the page links to it in the list").isEqualTo("public");
        assertThat((Object) JsonPath.read(view, "$.queue")).as("a run that has ended waits in no queue").isNull();

        // ... and to the same run again: the stored configuration, seed included, gives the same results
        String again = submit(session, post("/ui/runs/" + runId + "/rerun"));
        assertThat(again).as("running again makes a new simulation").isNotEqualTo(runId);
        assertThat(waitUntilFinished(session, again)).isEqualTo("DONE");
        assertThat(body(session, "/api/runs/" + again + "/config"))
                .as("the new run has the configuration of the first, seed included")
                .isEqualTo(body(session, "/api/runs/" + runId + "/config"));
        assertThat(body(session, "/api/runs/" + again + "/results/emg-bruto-SOL.csv"))
                .as("same configuration and seed: the same EMG, sample by sample")
                .isEqualTo(body(session, "/api/runs/" + runId + "/results/emg-bruto-SOL.csv"));

        // ... and to another sample: the same configuration with the seed plus one (issue #76)
        String next = submit(session, post("/ui/runs/" + runId + "/rerun-next-seed"));
        assertThat(waitUntilFinished(session, next)).isEqualTo("DONE");
        long seed = ((Number) JsonPath.read(body(session, "/api/runs/" + runId), "$.run.seed")).longValue();
        assertThat(((Number) JsonPath.read(body(session, "/api/runs/" + next), "$.run.seed")).longValue())
                .as("the next seed is the seed of the run plus one").isEqualTo(seed + 1);
        String anySeed = "\"seed\"\\s*:\\s*-?\\d+";
        assertThat(body(session, "/api/runs/" + next + "/config").replaceFirst(anySeed, "\"seed\":S"))
                .as("the seed is all that changes in the configuration")
                .isEqualTo(body(session, "/api/runs/" + runId + "/config").replaceFirst(anySeed, "\"seed\":S"));
        assertThat(body(session, "/api/runs/" + next + "/results/emg-bruto-SOL.csv"))
                .as("another seed: another sample, another EMG")
                .isNotEqualTo(body(session, "/api/runs/" + runId + "/results/emg-bruto-SOL.csv"));

        // the life of the work: the pin keeps a run from the automatic cleanup, and the list shows it
        String list = mvc.perform(post("/ui/runs/" + runId + "/pin").param("pinned", "true").session(session).with(csrf()))
                .andReturn().getResponse().getContentAsString();
        assertThat((Boolean) JsonPath.read(body(session, "/api/runs/" + runId), "$.run.pinned"))
                .as("the pin is stored in the run, where the retention reads it").isTrue();
        assertThat(list).as("the list shows the kept run with its pin pressed").contains("guardada", "aria-pressed=\"true\"");
        mvc.perform(post("/ui/runs/" + runId + "/pin").param("pinned", "false").session(session).with(csrf()));
        assertThat((Boolean) JsonPath.read(body(session, "/api/runs/" + runId), "$.run.pinned"))
                .as("the pin can be taken back").isFalse();
    }

    /**
     * A copy of a public scenario keeps the stored name of that scenario, in English; the list of
     * one's own scenarios, first in the list, shows it in the language of the page with whose copy it
     * is, and so does a run of it (06/12/2026: "H-reflex and M-wave curve" with an id was all that
     * said where a copy came from). A failure names what the copy or its run lost.
     */
    @Test
    void aCopyShowsTheNameOfItsOriginalAndWhoseCopyItIs() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String first = pt(session, post("/ui/scenarios/copy").param("publicScenarioId", SCENARIO).with(csrf()));
        var revealed = java.util.regex.Pattern.compile("data-revelar=\"([0-9A-Z]+)\"").matcher(first);
        assertThat(revealed.find()).as("the list comes back with the copy just made, to show it").isTrue();
        String id = revealed.group(1);
        assertThat(first).as("one's own scenarios are the first group, open, before the themes")
                .containsPattern("<details class=\"grupo grupo-meus\" data-grupo=\"meus\" open")
                .as("the copy shows the name of its original in Portuguese, and whose copy it is")
                .contains("Curva do reflexo H e da onda M<span")
                .contains("class=\"selo-copia\" title=\"Cópia do cenário público B1, Curva do reflexo H e da onda M.")
                .contains(">cópia de B1</span>");
        assertThat(first.indexOf("data-grupo=\"meus\"")).as("above group A")
                .isLessThan(first.indexOf("data-grupo=\"contraction\""));
        assertThat(pt(session, get("/ui/scenarios")))
                .as("the list opened again, with the copy in it, starts with its own scenarios closed")
                .containsPattern("<details class=\"grupo grupo-meus\" data-grupo=\"meus\">");
        String second = pt(session, post("/ui/scenarios/copy").param("publicScenarioId", SCENARIO).with(csrf()));
        assertThat(second).as("a later copy, with the date in its name, is still shown as a copy")
                .containsPattern("Curva do reflexo H e da onda M \\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}<span");

        String runId = submit(session, post("/ui/runs").param("scenarioId", id));
        assertThat(waitUntilFinished(session, runId)).isEqualTo("DONE");
        String runs = pt(session, get("/ui/runs"));
        assertThat(runs).as("the run of the copy says whose copy it is, in the language of the page")
                .contains("data-origem=\"mine\"").contains("data-copia=\"B1\"")
                .contains("<span class=\"nome-texto\">Curva do reflexo H e da onda M</span>")
                .doesNotContain("data-codigo=");
    }

    /**
     * One's own scenario deleted, its run leads back to editing it (07/12/2026): the run keeps the
     * scenario as it ran, and "Deleted scenario - edit a copy" makes a copy of that in "Meus
     * cenários" and opens it in the editor. A failure names the step that broke.
     */
    @Test
    void aRunOfADeletedScenarioEditsACopyOfIt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String list = pt(session, post("/ui/scenarios/copy").param("publicScenarioId", SCENARIO).with(csrf()));
        var revealed = java.util.regex.Pattern.compile("data-revelar=\"([0-9A-Z]+)\"").matcher(list);
        assertThat(revealed.find()).isTrue();
        String mine = revealed.group(1);
        String runId = submit(session, post("/ui/runs").param("scenarioId", mine));
        assertThat(waitUntilFinished(session, runId)).isEqualTo("DONE");

        mvc.perform(post("/ui/scenarios/" + mine + "/delete").session(session).with(csrf()));
        assertThat((String) JsonPath.read(body(session, "/api/runs/" + runId), "$.scenarioOrigin"))
                .as("the scenario of the run is gone from the list").isNotIn("mine", "public");

        var response = mvc.perform(post("/ui/runs/" + runId + "/edit-copy").session(session).with(csrf())
                .header("HX-Request", "true")).andReturn().getResponse();
        String to = response.getHeader("HX-Redirect");
        assertThat(to).as("the page goes to the editor of the copy").isNotNull().contains("/editor/");
        String copy = to.substring(to.lastIndexOf('/') + 1).replaceFirst("[?].*$", "");
        assertThat(copy).as("a new scenario, not the deleted one").isNotEqualTo(mine);
        // a second click opens the same copy, not edited since, instead of making another with the
        // same name (issue #72, S34 and S38)
        String second = mvc.perform(post("/ui/runs/" + runId + "/edit-copy").session(session).with(csrf())
                .header("HX-Request", "true")).andReturn().getResponse().getHeader("HX-Redirect");
        assertThat(second).as("the same copy").isEqualTo(to);
        assertThat(JsonPath.<List<?>>read(body(session, "/api/scenarios"), "$")).as("one copy").hasSize(1);
        assertThat(mvc.perform(post("/ui/runs/NO-SUCH-RUN/edit-copy").session(session).with(csrf())
                .header("HX-Request", "true")).andReturn().getResponse().getStatus())
                .as("a run that is gone is a 404, which the page says as such").isEqualTo(404);
        assertThat(pt(session, get("/ui/scenarios"))).as("the copy is in the list of one's own scenarios")
                .contains("data-scenario-id=\"" + copy + "\"");
        mvc.perform(get("/editor/" + copy).session(session))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        String again = submit(session, post("/ui/runs").param("scenarioId", copy));
        assertThat(waitUntilFinished(session, again)).isEqualTo("DONE");
        assertThat(body(session, "/api/runs/" + again + "/results/emg-bruto-SOL.csv"))
                .as("the copy is the scenario as the run ran it, seed included: the same EMG")
                .isEqualTo(body(session, "/api/runs/" + runId + "/results/emg-bruto-SOL.csv"));
    }

    /**
     * "Cancelar" beside the progress of the results stops a run that is running or waiting, which
     * stays in the list as cancelled; on a run that has ended it does nothing, where the ✕ of its row
     * would delete it (06/12/2026). A failure names which of the two it broke.
     */
    @Test
    void cancelStopsARunAndNeverDeletesOne() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String done = submit(session, post("/ui/runs").param("publicScenarioId", SCENARIO));
        assertThat(waitUntilFinished(session, done)).isEqualTo("DONE");
        mvc.perform(post("/ui/runs/" + done + "/cancel").session(session).with(csrf()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        assertThat((String) JsonPath.read(body(session, "/api/runs/" + done), "$.run.status"))
                .as("a run that has ended is left as it is, not deleted").isEqualTo("DONE");

        // a run of five simulated seconds, long enough to be cancelled while it runs or waits
        br.remoto.storage.JsonCodec codec = new br.remoto.storage.JsonCodec();
        br.remoto.core.scenario.Scenario soleus = codec.read(Path.of("..", "scenarios",
                "legacy-soleus-contraction.json"), br.remoto.core.scenario.Scenario.class).withDuration(5000);
        String created = mvc.perform(post("/api/runs").session(session).with(csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":" + new String(codec.toBytes(soleus), java.nio.charset.StandardCharsets.UTF_8) + "}"))
                .andReturn().getResponse().getContentAsString();
        String running = JsonPath.read(created, "$.runId");
        mvc.perform(post("/ui/runs/" + running + "/cancel").session(session).with(csrf()));
        assertThat(waitUntilFinished(session, running)).as("the run is stopped").isEqualTo("CANCELED");
        for (int i = 0; i < 600 && simulations.isActive(running); i++) {
            Thread.sleep(50);   // the worker leaves before the temporary folder is deleted (QuotaIntegrationTest)
        }
        assertThat(pt(session, get("/ui/runs"))).as("and stays in the list, as cancelled")
                .contains("data-run-id=\"" + running + "\"").contains("cancelada");
    }

    @Autowired
    br.remoto.web.sim.SimulationService simulations;

    private String pt(MockHttpSession session,
                      org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        var response = mvc.perform(request.session(session).header("Accept-Language", "pt-BR")).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        return response.getContentAsString();
    }

    /**
     * The page says what expires and when, with both numbers (the old notice said everything lasted
     * while the area was in use, but a finished run goes some days after it ends whatever the use),
     * and offers to export or erase all the data of the browser, which the API had and no page used.
     */
    @Test
    void thePageSaysWhatIsKeptAndOffersToExportOrEraseIt() throws Exception {
        String page = mvc.perform(get("/").session(new MockHttpSession()).header("Accept-Language", "en"))
                .andReturn().getResponse().getContentAsString();

        assertThat(page).as("the notice names the pin that keeps a run").contains("unless you keep it with the pin");
        assertThat(page).as("the export of everything is offered on the page").contains("/api/me/export");
        assertThat(page).as("the erase of everything is offered, with a confirmation").contains("data-apagar-area",
                "This cannot be undone");
    }

    /**
     * "My data" deletes only the finished runs, or only one's own scenarios (issue #245): the other
     * kind stays, a run still going stays, and an id of another browser's area does nothing.
     */
    @Test
    void theRunsAndTheScenariosAreDeletedEachOnTheirOwn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockHttpSession other = new MockHttpSession();
        assertThat(pt(session, get("/"))).contains("data-apagar-lista=\"execucoes\"", "data-apagar-lista=\"cenarios\"");
        String mine = copy(session);
        String second = copy(session);
        String others = copy(other);
        String done = submit(session, post("/ui/runs").param("scenarioId", mine));
        String othersRun = submit(other, post("/ui/runs").param("publicScenarioId", SCENARIO));
        assertThat(waitUntilFinished(session, done)).isEqualTo("DONE");
        assertThat(waitUntilFinished(other, othersRun)).isEqualTo("DONE");
        // still going when the runs are deleted
        String longOne = submit(session, post("/ui/runs").param("publicScenarioId", LONG_SCENARIO));

        String list = pt(session, post("/ui/runs/delete").param("ids", done + "," + longOne + "," + othersRun).with(csrf()));
        assertThat(list).as("the finished run went, the one going stays")
                .doesNotContain("data-run-id=\"" + done).contains("data-run-id=\"" + longOne);
        assertThat(pt(other, get("/ui/runs"))).as("the run of another area stays").contains(othersRun);
        assertThat(pt(session, get("/ui/scenarios"))).as("the scenarios stay").contains(mine, second);

        String scenarios = pt(session, post("/ui/scenarios/delete")
                .param("ids", mine + "," + second + "," + others + "," + SCENARIO).with(csrf()));
        assertThat(scenarios).as("one's own went, the public ones stay").doesNotContain(mine, second)
                .contains("data-scenario-id=\"" + SCENARIO + "\"");
        assertThat(pt(other, get("/ui/scenarios"))).as("the scenario of another area stays").contains(others);
        assertThat(pt(session, get("/ui/runs"))).as("the runs stay").contains(longOne);
        mvc.perform(post("/ui/runs/" + longOne + "/cancel").session(session).with(csrf()));
        waitUntilFinished(session, longOne);
    }

    /** A copy of the public scenario, in the area of this browser. */
    private String copy(MockHttpSession session) throws Exception {
        String list = pt(session, post("/ui/scenarios/copy").param("publicScenarioId", SCENARIO).with(csrf()));
        var revealed = java.util.regex.Pattern.compile("data-revelar=\"([0-9A-Z]+)\"").matcher(list);
        assertThat(revealed.find()).isTrue();
        return revealed.group(1);
    }

    private String submit(MockHttpSession session,
                          org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
        String trigger = mvc.perform(request.session(session).with(csrf())).andReturn().getResponse().getHeader("HX-Trigger");
        assertThat(trigger).as("the page opens the new run through the HX-Trigger header").isNotNull();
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
