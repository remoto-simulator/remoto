package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The statistics of each unit through the API (issue #22), on scenario 17 for 700 ms: the three
 * graphics are in the menu, a view with a reference is asked by POST because the reference may not
 * fit a URL, and that POST is a read: it keeps the CSRF check of every POST and does not spend the
 * writes of the address.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class UnitStatisticsIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.limits.api-writes-per-minute", () -> "2");
    }

    @Autowired
    MockMvc mvc;

    /**
     * The address that reads and then writes. The simulation is asked from another one: the limit
     * gives a write back every 30 s, and a run slower than that would let the third write through.
     */
    private static final RequestPostProcessor READER = request -> {
        request.setRemoteAddr("10.1.0.1");
        return request;
    };

    @Test
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    void aViewWithAReferenceIsAskedByPostAndIsARead() throws Exception {
        JsonCodec codec = new JsonCodec();
        Scenario base = codec.read(Path.of("..", "scenarios", "legacy-soleus-contraction.json"),
                Scenario.class);
        String scenario = new String(codec.toBytes(new Scenario(null, "units", "", Scenario.CURRENT_SCHEMA_VERSION,
                base.seed(), 700, base.stepMs(), base.engine(), base.legacy())), StandardCharsets.UTF_8);
        MockHttpSession session = new MockHttpSession();
        String body = mvc.perform(post("/api/runs").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + scenario + "}"))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
        String runId = JsonPath.read(body, "$.runId");
        assertThat(waitUntilFinished(session, runId)).isEqualTo("DONE");
        String view = "/api/runs/" + runId + "/view";

        mvc.perform(get("/api/runs/" + runId + "/menu").session(session))
                .andExpect(jsonPath("$.neural[?(@.value=='mns')].graphics.SOL[*].value",
                        hasItem("unitRate")))
                .andExpect(jsonPath("$.neural[?(@.value=='mns')].graphics.SOL[*].value", hasItem("unitIsiCv")))
                .andExpect(jsonPath("$.neural[?(@.value=='mns')].graphics.SOL[*].value", hasItem("unitCv2")));

        mvc.perform(get(view).session(session).param("type", "neural").param("element", "mns")
                        .param("nucleus", "SOL").param("neuron", "todos").param("graphic", "unitRate")
                        .param("unitFrom", "200").param("unitMaxIsi", "300"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("pontos"))
                .andExpect(jsonPath("$.numbers.measured", greaterThan(10.0)))
                .andExpect(jsonPath("$.numbers.median", greaterThan(3.0)));

        // More reads by POST than the two writes a minute this address has: each change of a menu
        // asks for one, and none of them writes.
        for (int i = 0; i < 5; i++) {
            mvc.perform(post(view).session(session).with(csrf()).with(READER)
                            .param("type", "neural").param("element", "mns")
                            .param("nucleus", "SOL").param("neuron", "todos").param("graphic", "unitRate")
                            .param("unitFrom", "200").param("reference", "6.5,7.2,8,8.8,9.5,10.4,11.6,13"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.kind").value("linha"))
                    .andExpect(jsonPath("$.series", hasSize(2)))
                    .andExpect(jsonPath("$.numbers.referenceValues").value(8.0))
                    .andExpect(jsonPath("$.numbers.coverage", greaterThan(0.0)));
        }

        mvc.perform(post(view + ".csv").session(session).with(csrf()).with(READER)
                        .param("type", "neural").param("element", "mns")
                        .param("nucleus", "SOL").param("neuron", "todos").param("graphic", "unitRate")
                        .param("unitFrom", "200").param("reference", "6.5,7.2,8,8.8,9.5,10.4,11.6,13"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("# unit window: (200.0 ms, end]")))
                .andExpect(content().string(containsString("# reference: 8 values")))
                .andExpect(content().string(containsString("# coverage: ")))
                .andExpect(content().string(containsString("Reference (n=8) - Density (peak = 1)")));

        mvc.perform(post(view).session(session).param("type", "neural").param("element", "mns")
                        .param("nucleus", "SOL").param("neuron", "todos").param("graphic", "unitRate")
                        .param("reference", "6.5,7.2"))
                .andExpect(status().isForbidden());

        mvc.perform(get(view).session(session).param("type", "neural").param("element", "mns")
                        .param("nucleus", "SOL").param("neuron", "todos").param("graphic", "unitRate")
                        .param("reference", "6.5,6.5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("two different values")));

        // the writes of the address are still two: the third one does not pass
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/scenarios").session(session).with(csrf()).with(READER)
                    .contentType(MediaType.APPLICATION_JSON).content(scenario)).andExpect(status().isCreated());
        }
        mvc.perform(post("/api/scenarios").session(session).with(csrf()).with(READER)
                .contentType(MediaType.APPLICATION_JSON).content(scenario)).andExpect(status().isTooManyRequests());
    }

    /** Waits as long as the simulation takes: only the time limit of the test cuts it. */
    private String waitUntilFinished(MockHttpSession session, String runId) throws Exception {
        while (true) {
            String body = mvc.perform(get("/api/runs/" + runId).session(session)).andReturn().getResponse()
                    .getContentAsString();
            String status = JsonPath.read(body, "$.run.status");
            if (Set.of("DONE", "FAILED", "CANCELED").contains(status)) {
                return status;
            }
            Thread.sleep(50);
        }
    }
}
