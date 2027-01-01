package br.remoto.web;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The name of a tract whose axons stand for the whole descending command (issue #274), where it is shown: the editor, the
 * import of spike trains and the results, in the two languages. It pins that a legacy scenario with as many axons keeps the
 * name of the original, and that the note of issue #239 is only where the name does not say it. Which scenarios have each is in
 * {@code WholeCommandTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class WholeCommandIntegrationTest {

    /** A calibrated scenario with the 1200 axons of version 3 of the profile, 50 ms long. */
    private static final String CALIBRATED = "maximal-contraction-triceps";
    private static final String LEGACY = "legacy-command-20-hz";
    /** The same calibrated scenario, with CM_ext turned off. */
    private static final String OFF = "maximal-contraction-triceps-off";
    /** CM_ext to the soleus, and a tract to each gastrocnemius, all with 1200 axons. */
    private static final String ONE_EACH = "coherence-triceps-30-mvc-noise";
    /** The same, with the tract of the lateral gastrocnemius turned off. */
    private static final String NOTED = "coherence-triceps-30-mvc-noise-noted";
    private static final Map<String, String> SOURCES = Map.of(CALIBRATED, CALIBRATED, LEGACY, LEGACY, OFF, CALIBRATED,
            ONE_EACH, ONE_EACH, NOTED, ONE_EACH);
    private static final Map<String, String> TURNED_OFF = Map.of(OFF, "CM_ext", NOTED, "RBI_ext");

    private static final String TRICEPS = "Descending command of the triceps surae (CM_ext)";
    private static final String TRICEPS_PT = "Comando descendente do tríceps sural (CM_ext)";
    /** How the note of issue #239 shows on each screen, in English, and the class of its link. */
    private static final List<String> NOTES = List.of("comando-inteiro", "CM_ext: the axons stand for", "(CM_ext): stands for",
            "(CM_ext): representa o comando");

    /** Where each muscle has a tract of its own, above the cards (issue #276). */
    private static final String CODE = "In this scenario each muscle of the triceps surae has a tract of its own. The code in parentheses is only the"
            + " name of the tract in ReMoto, and does not say whether it excites or inhibits.";
    private static final String CODE_PT = "Neste cenário, cada músculo do tríceps sural tem o seu próprio trato. O código entre parênteses é só o nome"
            + " do trato no ReMoto, e não diz se ele excita ou inibe.";

    @TempDir
    static Path data;
    @TempDir
    static Path scenarios;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        for (String id : SOURCES.keySet()) {
            String file = SOURCES.get(id);
            var tree = (tools.jackson.databind.node.ObjectNode) new tools.jackson.databind.ObjectMapper()
                    .readTree(Files.readString(Path.of("..", "scenarios", file + ".json")));
            tree.put("id", id);
            tree.put("durationMs", 50.0);
            var types = tree.at("/legacy/tables/NEURON_TYPE");
            List<String> columns = new ArrayList<>();
            types.get("columns").forEach(c -> columns.add(c.asString()));
            for (var row : types.get("rows")) {
                String type = row.get(columns.indexOf("CD_NEURON_TYPE")).asString();
                var values = (tools.jackson.databind.node.ArrayNode) row;
                if (type.equals("CM_ext") || file.equals(ONE_EACH) && Set.of("RBE_ext", "RBI_ext").contains(type)) {
                    values.set(columns.indexOf("QUANTITY"), 1200);
                }
                if (type.equals(TURNED_OFF.get(id))) {
                    values.set(columns.indexOf("ACTIVE"), 0);
                }
            }
            Files.writeString(scenarios.resolve(id + ".json"), tree.toString());
        }
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> scenarios.toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void theEditorCallsTheTractTheDescendingCommandOfItsMuscles() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, CALIBRATED);
        String en = page(session, "/editor/" + id + "?screen=input", "en-US");
        assertThat(en).as("the card").contains(TRICEPS + "</h3>");
        assertThat(en).as("CM_flex still has 400 axons, 80 on a motoneuron").contains("Direct corticomotor (CM_flex)</h3>");
        assertThat(en).as("the list of the import from a CSV file").contains(TRICEPS + "</option>");
        String pt = page(session, "/editor/" + id + "?screen=input", "pt-BR");
        assertThat(pt).contains(TRICEPS_PT + "</h3>", TRICEPS_PT + "</option>");
        for (String address : List.of("?screen=input", "?screen=all", "/all/print", "?screen=synapse&pool=SOL")) {
            for (String language : List.of("en-US", "pt-BR")) {
                String html = page(session, "/editor/" + id + address, language);
                assertThat(html).as("%s in %s", address, language).contains(language.equals("en-US") ? TRICEPS : TRICEPS_PT)
                        .doesNotContain("Direct corticomotor (CM_ext)", "Corticomotor direto (CM_ext)");
                for (String note : NOTES) {
                    assertThat(count(html, note)).as("the note \"%s\" on %s: the name says it", note, address).isZero();
                }
            }
        }
    }

    /** The messages and the link of the import, with a tract turned off, and with the number of axons that the file gives. */
    @Test
    void theImportOfSpikeTrainsUsesTheNameThatTheScreenShows() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, CALIBRATED);
        String done = importTrains(session, id, "1200");
        assertThat(done).contains(TRICEPS + ": 1,200 spike trains, 2 spikes, imported from trains.csv and saved.",
                "Download the trains of " + TRICEPS + " (CSV)").doesNotContain("Direct corticomotor (CM_ext)");

        String fewer = importTrains(session, id, "400");
        assertThat(fewer).as("120 axons on a motoneuron: the name of the original is back, in the messages too")
                .contains("The axons of Direct corticomotor (CM_ext) went from 1,200 to 400, one per train.").doesNotContain(TRICEPS);
        assertThat(importTrains(session, id, "1200")).contains("The axons of " + TRICEPS + " went from 400 to 1,200, one per train.");
    }

    @Test
    void aTractThatIsOffHasTheNameInTheListOfTheImport() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, OFF);
        assertThat(page(session, "/editor/" + id + "?screen=input", "en-US")).contains(TRICEPS + " (not active)</option>");
        assertThat(page(session, "/editor/" + id + "?screen=input", "pt-BR")).contains(TRICEPS_PT + " (não ativo)</option>");
    }

    /** The name says the muscle that each tract reaches, on the screens and in the results. */
    @Test
    void aMuscleWithATractOfItsOwnIsInTheNameOfTheTract() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, ONE_EACH);
        List<String> en = List.of("Descending command of the soleus (CM_ext)", "Descending command of the medial gastrocnemius (ExcINs_ext)",
                "Descending command of the lateral gastrocnemius (InhINs_ext)");
        List<String> pt = List.of("Comando descendente do sóleo (CM_ext)", "Comando descendente do gastrocnêmio medial (ExcINs_ext)",
                "Comando descendente do gastrocnêmio lateral (InhINs_ext)");
        for (String address : List.of("?screen=input", "?screen=all", "/all/print")) {
            assertThat(page(session, "/editor/" + id + address, "en-US")).as(address).contains(en).doesNotContain("comando-inteiro",
                    "Direct corticomotor (CM_ext)", "interneurons (ExcINs_ext)", "interneurons (InhINs_ext)");
            assertThat(page(session, "/editor/" + id + address, "pt-BR")).as(address).contains(pt);
        }
        assertThat(page(session, "/editor/" + id + "?screen=synapse&pool=MG", "pt-BR")).as("the figure of the synapses").contains(pt);
        String run = run(session, ONE_EACH);
        assertThat(tracts(session, run, "en-US", "label")).containsAll(en);
        assertThat(tracts(session, run, "pt-BR", "label")).containsAll(pt);
    }

    @Test
    void aSentenceSaysWhatTheCodeIsOnlyWhereEachMuscleHasATractOfItsOwn() throws Exception {
        for (String scenario : SOURCES.keySet()) {
            MockHttpSession session = new MockHttpSession();
            String address = "/editor/" + copy(session, scenario) + "?screen=input";
            String en = page(session, address, "en-US");
            String pt = page(session, address, "pt-BR");
            if (scenario.equals(ONE_EACH)) {
                assertThat(en).as("above the cards").containsSubsequence(CODE, "Descending command of the soleus (CM_ext)</h3>");
                assertThat(pt).containsSubsequence(CODE_PT, "Comando descendente do sóleo (CM_ext)</h3>");
            } else {
                assertThat(en).as(scenario).doesNotContain("The code in parentheses");
                assertThat(pt).as(scenario).doesNotContain("O código entre parênteses");
            }
        }
    }

    /** CM_ext to the soleus, a tract to the medial gastrocnemius and none to the lateral: no name of the muscles would be right. */
    @Test
    void whereNoNameWouldBeRightTheNoteSaysIt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, NOTED);
        String en = page(session, "/editor/" + id + "?screen=input", "en-US");
        assertThat(en).as("the name of the original, and the note after it").containsSubsequence("Direct corticomotor (CM_ext)</h3>",
                "href=\"/guide/models/#tract-axons\"", "stands for the whole descending command</a>");
        assertThat(count(en, "class=\"comando-inteiro\"")).isEqualTo(1);
        assertThat(page(session, "/editor/" + id + "?screen=input", "pt-BR")).containsSubsequence("Corticomotor direto (CM_ext)</h3>",
                "href=\"/guide/pt/models/#tract-axons\"", "representa o comando descendente inteiro</a>");

        String note = "CM_ext: the axons stand for the whole descending command";
        assertThat(count(page(session, "/editor/" + id + "?screen=all", "en-US"), note)).as("under the table of the tracts, once").isEqualTo(1);
        assertThat(count(page(session, "/editor/" + id + "/all/print", "en-US"), note)).as("on the printed sheet").isEqualTo(1);
        assertThat(page(session, "/editor/" + id + "?screen=synapse&pool=SOL", "pt-BR")).as("the box of the tract in the figure of the synapses")
                .contains("Corticomotor direto (CM_ext): representa o comando descendente inteiro");
    }

    @Test
    void theResultsHaveTheNameToo() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String run = run(session, CALIBRATED);
        assertThat(tracts(session, run, "en-US", "label")).contains(TRICEPS);
        assertThat(tracts(session, run, "pt-BR", "label")).contains(TRICEPS_PT);
        assertThat(tracts(session, run, "pt-BR", "value")).as("what the page sends back is the code").contains("CM_ext");
    }

    @Test
    void aLegacyScenarioWithAsManyAxonsKeepsTheNameAlone() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, LEGACY);
        for (String address : List.of("?screen=input", "?screen=all", "?screen=synapse&pool=SOL")) {
            String html = page(session, "/editor/" + id + address, "en-US");
            assertThat(html).as("the tract on %s", address).contains("Direct corticomotor (CM_ext)").doesNotContain("Descending command of the");
            for (String note : NOTES) {
                assertThat(count(html, note)).as("the note \"%s\" on %s", note, address).isZero();
            }
        }
        assertThat(tracts(session, run(session, LEGACY), "en-US", "label")).contains("CM_ext");
    }

    /** Two spikes for CM_ext, one after the other, and the page that the browser shows after the import. */
    private String importTrains(MockHttpSession session, String id, String axons) throws Exception {
        String etag = mvc.perform(get("/api/scenarios/" + id).session(session)).andReturn().getResponse().getHeader("ETag").replace("\"", "");
        var answer = mvc.perform(multipart("/editor/" + id + "/trains")
                .file(new MockMultipartFile("file", "trains.csv", "text/csv", "0,1\n1,2\n".getBytes(StandardCharsets.UTF_8)))
                .session(session).header("Accept-Language", "en-US").param("tract", "DT:CM_ext").param("axons", axons).param("etag", etag).with(csrf()))
                .andReturn();
        assertThat(answer.getFlashMap().get("trainErrors")).isNull();
        // the messages wait in the session for this address, as in a browser
        return page(session, answer.getResponse().getRedirectedUrl(), "en-US");
    }

    private List<String> tracts(MockHttpSession session, String run, String language, String what) throws Exception {
        return JsonPath.read(page(session, "/api/runs/" + run + "/menu", language), "$.neural[?(@.value=='dts')].neurons.DT[*]." + what);
    }

    private String copy(MockHttpSession session, String id) throws Exception {
        return JsonPath.read(text(session, post("/api/scenarios/public/" + id + "/copy").with(csrf())), "$.id");
    }

    private String run(MockHttpSession session, String id) throws Exception {
        String run = JsonPath.read(text(session, post("/api/runs").with(csrf()).contentType("application/json")
                .content("{\"publicScenarioId\":\"" + id + "\"}")), "$.runId");
        for (int i = 0; i < 600; i++) {
            String status = JsonPath.read(page(session, "/api/runs/" + run, "en-US"), "$.run.status");
            if (status.equals("DONE")) {
                return run;
            }
            assertThat(status).as("the run of 50 ms").isIn("QUEUED", "RUNNING");
            Thread.sleep(100);
        }
        throw new AssertionError("the run of 50 ms did not end in a minute");
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }

    private String page(MockHttpSession session, String address, String language) throws Exception {
        return text(session, get(java.net.URI.create(address)).header("Accept-Language", language));
    }

    private String text(MockHttpSession session, MockHttpServletRequestBuilder request) throws Exception {
        var answer = mvc.perform(request.session(session)).andReturn().getResponse();
        String text = answer.getContentAsString(StandardCharsets.UTF_8);
        assertThat(answer.getStatus()).as(text.substring(0, Math.min(300, text.length()))).isBetween(200, 299);
        return text;
    }
}
