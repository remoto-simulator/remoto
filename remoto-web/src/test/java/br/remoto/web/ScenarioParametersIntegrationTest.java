package br.remoto.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The address that the page of the scenarios of the guide reads (issue #225). What the table holds is in
 * {@code ScenarioParametersTest}; here, that anybody can read it, in the language of the page that asks
 * whatever the browser prefers, and that a scenario that left says what to use instead.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ScenarioParametersIntegrationTest {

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
    void theParametersComeInTheLanguageOfThePage() throws Exception {
        mvc.perform(get(address("legacy-force-task")).header("X-ReMoto-Lang", "en").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("legacy-force-task"))
                .andExpect(jsonPath("$.summary[*].lines[*].name").value(hasItem("Specific membrane capacitance")))
                .andExpect(jsonPath("$.screens[*].blocks[*].parameters[*].name").value(hasItem("Soma threshold")))
                .andExpect(header().string(HttpHeaders.VARY, containsString("X-ReMoto-Lang")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("max-age")));
        mvc.perform(get(address("legacy-force-task")).header("X-ReMoto-Lang", "pt").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(jsonPath("$.summary[*].lines[*].name").value(hasItem("Capacitância específica da membrana")));
    }

    @Test
    void aScenarioThatIsNotThereSaysSo() throws Exception {
        mvc.perform(get(address("no-such-scenario"))).andExpect(status().isNotFound());
        mvc.perform(get(address("remoto-17-default-soleus-contraction"))).andExpect(status().isGone())
                .andExpect(jsonPath("$.use").value("legacy-soleus-contraction"));
    }

    private static String address(String id) {
        return "/api/scenarios/public/" + id + "/parameters";
    }
}
