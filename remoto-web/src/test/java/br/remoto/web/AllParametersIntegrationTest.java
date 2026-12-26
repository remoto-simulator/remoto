package br.remoto.web;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.editor.LegacyEditor;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The page with every parameter of a scenario and its single save, from the browser's side (issue #227). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class AllParametersIntegrationTest {

    private static final String SOL = "motoneuron/SOL/p1.i0.threshold1";
    private static final String MG = "motoneuron/MG/p1.i0.threshold1";
    private static final Pattern FIELD = Pattern.compile("<(input|select|textarea)\\b[^>]*?\\bname=\"([^\"]+)\"[^>]*>");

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
    private final MockHttpSession session = new MockHttpSession();

    @Test
    void thePageHasTheFieldsOfTheModelEachOnceInBothLanguages() throws Exception {
        String id = copy();
        for (String lang : List.of("en", "pt")) {
            String page = page(id, lang);
            assertThat(page).as("no text without its translation").doesNotContain("??");
            Map<String, Integer> names = new TreeMap<>();
            Matcher field = FIELD.matcher(page.substring(page.indexOf("id=\"todos-valores\"")));
            while (field.find()) {
                if (!field.group().contains("type=\"radio\"")) {
                    names.merge(field.group(2), 1, Integer::sum);
                }
            }
            assertThat(names.values()).as("two controls of one value").allMatch(n -> n == 1);
            assertThat(names).containsKeys("scenario/name", "scenario/description", "scenario/seed", "scenario/subjectSeed",
                    "start/p0.i0.duration", SOL, MG, "network/p0.i0.active", "joint/p0.i0.cdJointModel");
            assertThat(names.size()).as("more fields than a form can send (max-parameter-count)").isGreaterThan(1000);
            assertThat(page).contains("data-etag=\"" + etag(id) + "\"");
        }
        assertThat(page(id, "pt")).contains("Todos os parâmetros").contains("Sinapses e vias reflexas");
    }

    @Test
    void changesOfSeveralBlocksAreWrittenByOneSave() throws Exception {
        String id = copy();
        Scenario before = scenario(id);
        String answer = send(id, etag(id), Map.of(SOL, "7,25", MG, "8.5", "scenario/name", "Outro nome", "scenario/seed", "77",
                "start/p0.i0.duration", "1234"), false);
        assertThat(JsonPath.<Boolean>read(answer, "$.saved")).as(answer).isTrue();
        assertThat(JsonPath.<List<?>>read(answer, "$.adjusted")).isEmpty();

        Scenario after = scenario(id);
        assertThat(after.name()).isEqualTo("Outro nome");
        assertThat(after.seed()).isEqualTo(77);
        assertThat(after.durationMs()).isEqualTo(1234);
        assertThat(after.description()).isEqualTo(before.description());
        assertThat(value(after, "SOL")).isEqualTo("7.25");
        assertThat(value(after, "MG")).isEqualTo("8.5");
        assertThat(value(after, "LG")).isEqualTo(value(before, "LG"));
    }

    /** Nobody typed the neuron that is recorded, but the scenario no longer has it: the answer says so. */
    @Test
    void aRecordedNeuronThatIsNoLongerThereIsSaid() throws Exception {
        String id = copy();
        String answer = send(id, etag(id), Map.of("network/p0.i0.quantity", "2"), false);
        assertThat(JsonPath.<Boolean>read(answer, "$.saved")).as(answer).isTrue();
        assertThat(JsonPath.<List<String>>read(answer, "$.adjusted")).singleElement().asString()
                .contains("Soleus", "stored (2)", "with the new number");
    }

    @Test
    void oneRefusedValueWritesNothingAndSaysEveryFieldRefused() throws Exception {
        String id = copy();
        String etag = etag(id);
        String answer = send(id, etag, Map.of(SOL, "abc", "scenario/seed", "x", MG, "8.5"), false);
        assertThat(JsonPath.<Boolean>read(answer, "$.saved")).isFalse();
        assertThat(JsonPath.<List<String>>read(answer, "$.refused[*].field")).containsExactlyInAnyOrder("scenario/seed", SOL);
        assertThat(JsonPath.<List<String>>read(answer, "$.refused[*].message")).allMatch(m -> !m.isBlank());
        assertThat(etag(id)).isEqualTo(etag);
    }

    /** What is wrong with the scenario as a whole is of no field, and it is not written either. */
    @Test
    void aScenarioThatCannotRunIsNotWritten() throws Exception {
        String id = copy();
        String etag = etag(id);
        String answer = send(id, etag, Map.of("start/p0.i0.duration", "-5"), false);
        assertThat(JsonPath.<Boolean>read(answer, "$.saved")).isFalse();
        assertThat(JsonPath.<List<?>>read(answer, "$.errors").size() + JsonPath.<List<?>>read(answer, "$.refused").size())
                .as(answer).isPositive();
        assertThat(etag(id)).isEqualTo(etag);
    }

    @Test
    void aPageOfAnOlderVersionWritesNothing() throws Exception {
        String id = copy();
        String old = etag(id);
        assertThat(JsonPath.<Boolean>read(send(id, old, Map.of(SOL, "7.25"), false), "$.saved")).isTrue();
        String answer = send(id, old, Map.of(SOL, "9.5"), false);
        assertThat(JsonPath.<Boolean>read(answer, "$.saved")).isFalse();
        assertThat(JsonPath.<Boolean>read(answer, "$.conflict")).isTrue();
        assertThat(value(scenario(id), "SOL")).isEqualTo("7.25");
    }

    /** The page asks what a choice leaves without effect before anything is saved. */
    @Test
    void aCheckSaysWhatCountsAndWritesNothing() throws Exception {
        String id = copy();
        String etag = etag(id);
        String now = send(id, etag, Map.of(), true);
        String off = "sensory/SOL/p0.i0.threshold1";
        String answer = send(id, etag, Map.of("network/p0.i0.active", "false", SOL, "abc"), true);
        Map<String, Integer> before = JsonPath.read(now, "$.idle");
        Map<String, Integer> after = JsonPath.read(answer, "$.idle");
        List<String> reasons = JsonPath.read(answer, "$.reasons");
        assertThat(after.size()).as("the synapses of the cells turned off").isGreaterThan(before.size());
        assertThat(after.values()).allMatch(place -> place < reasons.size());
        assertThat(after).doesNotContainKey(off);
        assertThat(etag(id)).isEqualTo(etag);
    }

    @Test
    void aFieldThatDoesNotExistAndAPublicScenarioAreNotFound() throws Exception {
        String id = copy();
        assertThat(sent(id, etag(id), Map.of("motoneuron/SOL/p1.i0.nothing", "1"), false).getResponse().getStatus()).isEqualTo(404);
        assertThat(sent("legacy-full-model", "x", Map.of(SOL, "1"), false).getResponse().getStatus()).isEqualTo(404);
    }

    private String copy() throws Exception {
        MvcResult copied = mvc.perform(post("/api/scenarios/public/legacy-full-model/copy").session(session).with(csrf()))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(copied.getResponse().getContentAsString(), "$.id");
    }

    private String page(String id, String lang) throws Exception {
        return mvc.perform(get("/editor/" + id).param("screen", "all").param("lang", lang).session(session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private MvcResult sent(String id, String etag, Map<String, String> changes, boolean check) throws Exception {
        return mvc.perform(post("/editor/" + id + "/all").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.toBytes(Map.of("etag", etag, "changes", changes, "check", check)))).andReturn();
    }

    private String send(String id, String etag, Map<String, String> changes, boolean check) throws Exception {
        MvcResult result = sent(id, etag, changes, check);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private String etag(String id) throws Exception {
        return mvc.perform(get("/api/scenarios/" + id).session(session)).andExpect(status().isOk()).andReturn()
                .getResponse().getHeader(HttpHeaders.ETAG).replace("\"", "");
    }

    private Scenario scenario(String id) throws Exception {
        return json.fromBytes(mvc.perform(get("/api/scenarios/" + id).session(session)).andReturn().getResponse()
                .getContentAsByteArray(), Scenario.class);
    }

    private static String value(Scenario scenario, String pool) {
        return LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs())
                .view("motoneuron", Map.of("pool", pool)).sections().stream().flatMap(s -> s.rows().stream())
                .flatMap(r -> r.cells().stream()).filter(c -> c.name().equals("p1.i0.threshold1")).findFirst().orElseThrow()
                .value();
    }
}
