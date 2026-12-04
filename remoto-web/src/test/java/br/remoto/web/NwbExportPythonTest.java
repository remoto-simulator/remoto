package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * "Export (NWB)" from start to end, with a real Python: a short run through the API, and its NWB
 * file made by pyremoto. Runs only when {@code REMOTO_TEST_PYTHON} names a Python with
 * {@code pyremoto[nwb]} installed, as in the job {@code python} of the CI; the rest of the export
 * is tested without Python in {@code NwbExportTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "REMOTO_TEST_PYTHON", matches = ".+")
class NwbExportPythonTest {

    /** The first bytes of every HDF5 file, which an NWB file is. */
    private static final byte[] HDF5 = {(byte) 0x89, 'H', 'D', 'F', '\r', '\n', 0x1a, '\n'};

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.python.command", () -> System.getenv("REMOTO_TEST_PYTHON"));
    }

    @Autowired
    MockMvc mvc;

    @Test
    void aFinishedRunDownloadsAsNwb() throws Exception {
        JsonCodec codec = new JsonCodec();
        Scenario scenario = codec.read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"),
                Scenario.class).withDuration(20).withSeed(7);
        String json = new String(codec.toBytes(scenario), StandardCharsets.UTF_8);
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get("/").session(session)).andExpect(content().string(containsString("data-nwb=\"true\"")));
        String body = mvc.perform(post("/api/runs").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + json + "}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String runId = JsonPath.read(body, "$.runId");
        String state = "";
        for (int i = 0; i < 1200 && !state.equals("DONE") && !state.equals("FAILED"); i++) {
            Thread.sleep(50);
            state = JsonPath.read(mvc.perform(get("/api/runs/" + runId).session(session))
                    .andReturn().getResponse().getContentAsString(), "$.run.status");
        }
        assertThat(state).isEqualTo("DONE");

        var response = mvc.perform(get("/api/runs/" + runId + "/export.nwb").session(session))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(response.getHeader("Content-Disposition")).contains("remoto-" + runId + ".nwb");
        byte[] file = response.getContentAsByteArray();
        assertThat(Arrays.copyOf(file, HDF5.length)).isEqualTo(HDF5);
        assertThat(file.length).isGreaterThan(100_000);
    }
}
