package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.scenario.ScenarioRepository;
import br.remoto.web.security.CallerResolver;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A hand-written scenario with a misspelled table, column, setting or name of a model used to be
 * accepted, saved and run with the defaults, or with another model, in place of what it named. The
 * API now answers it as any invalid scenario: 422, with one message per name under {@code errors},
 * each saying where the name is.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MisspelledScenarioIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    private static final JsonCodec CODEC = new JsonCodec();

    @Autowired
    MockMvc mvc;

    @Autowired
    ScenarioRepository scenarios;

    private final MockHttpSession session = new MockHttpSession();

    @Test
    void savingItIsRefusedWithThePathOfEachName() throws Exception {
        mvc.perform(post("/api/scenarios").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(misspelled()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", containsInAnyOrder(
                        "legacy.tables.NEURON_TYP: unknown table (did you mean NEURON_TYPE?)",
                        "legacy.tables.CONDUCTANCE_TYPE.columns[4]: unknown column \"GMAXX\" (did you mean GMAX?)",
                        "legacy.settings.cdJointModle: unknown key (did you mean cdJointModel?)",
                        "legacy.settings.cdMuscleModel: unknown value \"Hill\" (accepted: SOCDS, raikova, hill, "
                                + "distributionMoments) (did you mean hill?)")));
    }

    /** The import answers each file with its problems, and brings nothing in (issue #183). */
    @Test
    void importingItIsRefused() throws Exception {
        mvc.perform(multipart("/api/scenarios/import").file(new MockMultipartFile("files", "typo.json",
                        "application/json", misspelled().getBytes(StandardCharsets.UTF_8))).session(session).with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[0]", allOf(startsWith("typo.json: "),
                        containsString("legacy.settings.cdMuscleModel: unknown value \"Hill\""))));
    }

    @Test
    void runningItIsRefusedInTheLanguageOfTheRequest() throws Exception {
        mvc.perform(post("/api/runs").session(session).with(csrf())
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + misspelled() + "}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", containsInAnyOrder(
                        "legacy.tables.NEURON_TYP: tabela desconhecida (quis dizer NEURON_TYPE?)",
                        "legacy.tables.CONDUCTANCE_TYPE.columns[4]: coluna desconhecida \"GMAXX\" (quis dizer GMAX?)",
                        "legacy.settings.cdJointModle: campo desconhecido (quis dizer cdJointModel?)",
                        "legacy.settings.cdMuscleModel: valor desconhecido \"Hill\" (aceitos: SOCDS, raikova, hill, "
                                + "distributionMoments) (quis dizer hill?)")));
    }

    /**
     * An empty name in a table left the network with no neurons, and the run ended as done (issue
     * #208).
     */
    @Test
    void runningATableWithAnEmptyNameIsRefused() throws Exception {
        for (String[] language : new String[][] {{"en", "cannot be empty"}, {"pt-BR", "não pode ficar vazio"}}) {
            mvc.perform(post("/api/runs").session(session).with(csrf())
                            .header(HttpHeaders.ACCEPT_LANGUAGE, language[0])
                            .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + withAnEmptyName() + "}"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors", contains(
                            "legacy.tables: DESCENDING_COMMANDS.CD_NEURON_TYPE " + language[1])));
        }
    }

    /** A public scenario with the type of neuron of one descending command empty. */
    @SuppressWarnings("unchecked")
    private static String withAnEmptyName() throws Exception {
        Map<String, Object> scenario = CODEC.fromBytes(Files.readAllBytes(
                Path.of("..", "scenarios", "legacy-stretch-reflex.json")), Map.class);
        scenario.put("durationMs", 20);
        Map<String, Object> tables = (Map<String, Object>) ((Map<String, Object>) scenario.get("legacy")).get("tables");
        Map<String, Object> commands = (Map<String, Object>) tables.get("DESCENDING_COMMANDS");
        int column = ((List<Object>) commands.get("columns")).indexOf("CD_NEURON_TYPE");
        ((List<List<Object>>) commands.get("rows")).get(1).set(column, null);
        return new String(CODEC.toBytes(scenario), StandardCharsets.UTF_8);
    }

    /**
     * A scenario saved with a wrong name before the check (issue #183): the editor cannot open it, so
     * the page says which setting is wrong and what it accepts, and the file can still be downloaded,
     * corrected and imported.
     */
    @Test
    void aScenarioSavedBeforeTheCheckSaysWhatIsWrongAndCanBeDownloaded() throws Exception {
        mvc.perform(get("/api/scenarios").session(session)).andExpect(status().isOk());
        UserId owner = new UserId((String) session.getAttribute(CallerResolver.AREA_ATTRIBUTE));
        Scenario stored = CODEC.fromBytes(Files.readAllBytes(
                Path.of("..", "scenarios", "legacy-force-task.json")), Scenario.class);
        Map<String, Object> legacy = new LinkedHashMap<>(stored.legacy());
        legacy.put("settings", Map.of("cdMuscleModel", "Hill"));
        String id = scenarios.create(owner, new Scenario(null, "old", "", stored.schemaVersion(), stored.seed(),
                stored.durationMs(), stored.stepMs(), stored.engine(), legacy)).value().id();

        mvc.perform(get("/editor/" + id).param("screen", "network").session(session))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(allOf(containsString("legacy.settings.cdMuscleModel"),
                        containsString("SOCDS, raikova, hill, distributionMoments"))));
        mvc.perform(get("/api/scenarios/" + id).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legacy.settings.cdMuscleModel").value("Hill"));
    }

    /** A public scenario with one typo of each kind. */
    @SuppressWarnings("unchecked")
    private static String misspelled() throws Exception {
        Map<String, Object> scenario = CODEC.fromBytes(Files.readAllBytes(
                Path.of("..", "scenarios", "legacy-soleus-contraction.json")), Map.class);
        scenario.put("durationMs", 20);
        Map<String, Object> legacy = (Map<String, Object>) scenario.get("legacy");
        Map<String, Object> tables = (Map<String, Object>) legacy.get("tables");
        tables.put("NEURON_TYP", tables.remove("NEURON_TYPE"));
        ((List<Object>) ((Map<String, Object>) tables.get("CONDUCTANCE_TYPE")).get("columns")).set(4, "GMAXX");
        legacy.put("settings", Map.of("cdJointModle", "imposed", "cdMuscleModel", "Hill"));
        return new String(CODEC.toBytes(scenario), StandardCharsets.UTF_8);
    }
}
