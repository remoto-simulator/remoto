package br.remoto.web;

import br.remoto.storage.JsonCodec;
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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A hand-written scenario with a misspelled table, column or setting used to be accepted, saved
 * and run with the defaults in place of what it named. The API now answers it as any invalid
 * scenario: 422, with one message per name under {@code errors}, each saying where the name is.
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

    private final MockHttpSession session = new MockHttpSession();

    @Test
    void savingItIsRefusedWithThePathOfEachName() throws Exception {
        mvc.perform(post("/api/scenarios").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(misspelled()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors", containsInAnyOrder(
                        "legacy.tables.NEURON_TYP: unknown table (did you mean NEURON_TYPE?)",
                        "legacy.tables.CONDUCTANCE_TYPE.columns[4]: unknown column \"GMAXX\" (did you mean GMAX?)",
                        "legacy.settings.cdJointModle: unknown key (did you mean cdJointModel?)")));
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
                        "legacy.settings.cdJointModle: campo desconhecido (quis dizer cdJointModel?)")));
    }

    /** A public scenario with one typo of each kind. */
    @SuppressWarnings("unchecked")
    private static String misspelled() throws Exception {
        Map<String, Object> scenario = CODEC.fromBytes(Files.readAllBytes(
                Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json")), Map.class);
        scenario.put("durationMs", 20);
        Map<String, Object> legacy = (Map<String, Object>) scenario.get("legacy");
        Map<String, Object> tables = (Map<String, Object>) legacy.get("tables");
        tables.put("NEURON_TYP", tables.remove("NEURON_TYPE"));
        ((List<Object>) ((Map<String, Object>) tables.get("CONDUCTANCE_TYPE")).get("columns")).set(4, "GMAXX");
        legacy.put("settings", Map.of("cdJointModle", "imposed"));
        return new String(CODEC.toBytes(scenario), StandardCharsets.UTF_8);
    }
}
