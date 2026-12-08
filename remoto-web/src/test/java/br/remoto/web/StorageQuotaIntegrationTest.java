package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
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

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O teto por área, com um valor pequeno de propósito: o primeiro cenário cabe, e a partir daí a
 * área não cresce mais. O que já está gravado continua a ser lido e pode ser apagado — é assim
 * que quem bateu no teto sai dele.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class StorageQuotaIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.storage.max-area-bytes", () -> "16KB");
    }

    @Autowired
    MockMvc mvc;

    @Test
    void aAreaParaDeCrescerNoTeto() throws Exception {
        MockHttpSession ana = new MockHttpSession();
        String body = scenario();

        // o primeiro cabe: a área está vazia
        mvc.perform(post("/api/scenarios").session(ana).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());

        // o cenário gravado já passa de 16 KB, então o seguinte não entra
        mvc.perform(post("/api/scenarios").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("16 KB")));

        // e nem uma simulação, que gravaria bem mais
        mvc.perform(post("/api/runs").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"scenario\":" + body + "}"))
                .andExpect(status().isTooManyRequests());

        // ler continua valendo: é como se vê o que apagar
        mvc.perform(get("/api/scenarios").session(ana)).andExpect(status().isOk());
        mvc.perform(get("/api/me").session(ana)).andExpect(status().isOk());
    }

    /**
     * The pages say the quota too: copying, editing a copy and importing a scenario answered
     * "Error 500 - Something went wrong" (issue #72, S36), and a save in the editor lost the form.
     */
    @Test
    void thePagesSayTheQuotaInsteadOfAnError500() throws Exception {
        MockHttpSession carla = new MockHttpSession();
        String body = scenario();
        String id = com.jayway.jsonpath.JsonPath.read(mvc.perform(post("/api/scenarios").session(carla).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");

        mvc.perform(post("/ui/scenarios/copy").session(carla).with(csrf()).header("HX-Request", "true")
                        .header("Accept-Language", "en-US")
                        .param("publicScenarioId", "remoto-17-default-soleus-contraction"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("16 KB")));
        // another public scenario: of this one the area already has a copy, and Edit would ask
        mvc.perform(post("/ui/scenarios/edit-copy").session(carla).with(csrf())
                        .header("Accept-Language", "en-US")
                        .param("publicScenarioId", "projectfr-h-reflex-m-wave"))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("16 KB")));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/ui/scenarios/import")
                        .file(new org.springframework.mock.web.MockMultipartFile("files", "again.json",
                                MediaType.APPLICATION_JSON_VALUE, body.getBytes(StandardCharsets.UTF_8)))
                        .header("Accept-Language", "en-US")
                        .session(carla).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("again.json: ")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("16 KB")));
        mvc.perform(post("/editor/" + id).session(carla).with(csrf()).header("Accept-Language", "en-US")
                        .param("screen", "general").param("name", "renamed while full").param("seed", "3"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("16 KB")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("value=\"renamed while full\"")));
    }

    @Test
    void outraAreaNaoHerdaOTetoDaPrimeira() throws Exception {
        MockHttpSession bruno = new MockHttpSession();
        mvc.perform(post("/api/scenarios").session(bruno).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(scenario())).andExpect(status().isCreated());
    }

    private static String scenario() throws Exception {
        JsonCodec codec = new JsonCodec();
        Scenario scenario = codec.read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"),
                Scenario.class).withDuration(5000);
        return new String(codec.toBytes(scenario), StandardCharsets.UTF_8);
    }
}
