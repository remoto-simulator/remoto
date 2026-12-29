package br.remoto.web;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The note that the axons of a tract stand for the whole descending command (issue #239), where the name of the tract is
 * shown: the editor and the results, in the two languages. It pins that the name itself stays, and that a legacy scenario
 * with as many axons has no note. Which scenarios have it is in {@code WholeCommandTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class WholeCommandIntegrationTest {

    /** A calibrated scenario with the 1200 axons of version 3 of the profile, 50 ms long. */
    private static final String CALIBRATED = "maximal-contraction-triceps";
    private static final String LEGACY = "legacy-command-20-hz";

    @TempDir
    static Path data;
    @TempDir
    static Path scenarios;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        for (String id : List.of(CALIBRATED, LEGACY)) {
            var tree = (tools.jackson.databind.node.ObjectNode) new tools.jackson.databind.ObjectMapper()
                    .readTree(Files.readString(Path.of("..", "scenarios", id + ".json")));
            tree.put("durationMs", 50.0);
            var types = tree.at("/legacy/tables/NEURON_TYPE");
            for (var row : types.isArray() ? types : types.get("rows")) {
                if (row.isObject() && "CM_ext".equals(row.path("CD_NEURON_TYPE").asString())) {
                    ((tools.jackson.databind.node.ObjectNode) row).put("QUANTITY", 1200);
                } else if (row.isArray() && row.toString().contains("\"CM_ext\"")) {
                    int column = 0;
                    while (!"QUANTITY".equals(types.get("columns").get(column).asString())) {
                        column++;
                    }
                    ((tools.jackson.databind.node.ArrayNode) row).set(column, 1200);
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
    void theEditorSaysItBesideTheName() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, CALIBRATED);
        String en = page(session, "/editor/" + id + "?screen=input", "en-US");
        assertThat(en).as("the name stays, and the note comes after it").containsSubsequence("Direct corticomotor (CM_ext)</h3>",
                "href=\"/guide/models/#tract-axons\"", "stands for the whole descending command</a>");
        assertThat(count(en, "class=\"comando-inteiro\"")).as("CM_flex still has 400 axons, 80 on a motoneuron").isEqualTo(1);
        assertThat(page(session, "/editor/" + id + "?screen=input", "pt-BR")).containsSubsequence("Corticomotor direto (CM_ext)</h3>",
                "href=\"/guide/pt/models/#tract-axons\"", "representa o comando descendente inteiro</a>");

        String note = "CM_ext: the axons stand for the whole descending command";
        assertThat(count(page(session, "/editor/" + id + "?screen=all", "en-US"), note)).as("under the table of the tracts, once").isEqualTo(1);
        assertThat(count(page(session, "/editor/" + id + "/all/print", "en-US"), note)).as("on the printed sheet").isEqualTo(1);
        assertThat(page(session, "/editor/" + id + "?screen=synapse&pool=SOL", "pt-BR")).as("the box of the tract in the figure of the synapses")
                .contains("Corticomotor direto (CM_ext): representa o comando descendente inteiro");
    }

    @Test
    void theResultsSayItBesideTheCode() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String run = run(session, CALIBRATED);
        assertThat(tracts(session, run, "en-US", "label")).contains("CM_ext (whole descending command)");
        assertThat(tracts(session, run, "pt-BR", "label")).contains("CM_ext (comando descendente inteiro)");
        assertThat(tracts(session, run, "pt-BR", "value")).as("what the page sends back is the code").contains("CM_ext");
    }

    @Test
    void aLegacyScenarioWithAsManyAxonsKeepsTheNameAlone() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = copy(session, LEGACY);
        for (String address : List.of("?screen=input", "?screen=all", "?screen=synapse&pool=SOL")) {
            String html = page(session, "/editor/" + id + address, "en-US");
            assertThat(count(html, "(CM_ext)")).as("the tract is on %s", address).isPositive();
            for (String note : List.of("comando-inteiro", "CM_ext: the axons stand for", "(CM_ext): stands for")) {
                assertThat(count(html, note)).as("the note \"%s\" on %s", note, address).isZero();
            }
        }
        assertThat(tracts(session, run(session, LEGACY), "en-US", "label")).contains("CM_ext");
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
