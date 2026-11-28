package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.sim.SimulationService;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sem login, abrir outra sessão é fácil: o limite por endereço de origem soma as sessões. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class QuotaIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
        registry.add("remoto.simulation.max-per-origin", () -> "1");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    SimulationService simulations;

    @Test
    void limitePorOrigemSomaAsSessoes() throws Exception {
        JsonCodec codec = new JsonCodec();
        Scenario scenario = codec.read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"),
                Scenario.class).withDuration(5000);
        String body = "{\"scenario\":" + new String(codec.toBytes(scenario), StandardCharsets.UTF_8) + "}";
        MockHttpSession ana = new MockHttpSession();
        MockHttpSession outraAbaDaAna = new MockHttpSession();
        MockHttpSession bruno = new MockHttpSession();

        String first = submit(ana, body, from("10.0.0.1")).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        submit(outraAbaDaAna, body, from("10.0.0.1")).andExpect(status().isTooManyRequests());
        String other = submit(bruno, body, from("10.0.0.2")).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();

        String runDaAna = JsonPath.read(first, "$.runId");
        String runDoBruno = JsonPath.read(other, "$.runId");
        mvc.perform(delete("/api/runs/" + runDaAna).session(ana).with(csrf()));
        mvc.perform(delete("/api/runs/" + runDoBruno).session(bruno).with(csrf()));

        aguardaSairDoServico(runDaAna, runDoBruno);
    }

    /**
     * Espera as duas execuções saírem do serviço antes de o teste terminar.
     *
     * <p>Sem isto o teste acaba com simulação ainda rodando: o cancelamento é cooperativo — o
     * motor só consulta {@code isCancelled()} a cada aviso de progresso —, e a thread de trabalho
     * ainda grava o manifesto no diretório temporário depois do DELETE. O JUnit apaga o
     * {@code @TempDir} no fim da classe, e no Windows não se apaga arquivo com descritor aberto:
     * a classe falhava de forma intermitente com "Failed to close extension context". No Linux
     * passava sempre, porque lá apagar arquivo aberto é permitido.
     *
     * <p>{@code isActive} falso é garantia suficiente: tudo o que a execução grava acontece antes
     * de o job sair do mapa, e o {@code CsvGzResultSink} abre e fecha cada arquivo numa
     * try-with-resources.
     */
    private void aguardaSairDoServico(String... runIds) throws InterruptedException {
        for (String runId : runIds) {
            for (int i = 0; i < 600 && simulations.isActive(runId); i++) {
                Thread.sleep(50);
            }
            if (simulations.isActive(runId)) {
                throw new AssertionError("a execução " + runId + " continua ativa depois de 30 s; "
                        + "o cancelamento não está chegando ao motor");
            }
        }
    }

    private org.springframework.test.web.servlet.ResultActions submit(MockHttpSession session, String body,
                                                                       RequestPostProcessor origin) throws Exception {
        return mvc.perform(post("/api/runs").session(session).with(csrf()).with(origin)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
