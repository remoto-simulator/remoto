package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O editor não pode perder trabalho digitado em silêncio.
 *
 * <p>A página já perguntava antes de trocar seletor, ir para outra tela, voltar para a lista ou
 * rodar o cenário — isso entrou em {@code de7fae1}. O que faltava eram os caminhos que <b>não
 * passam pelo tratador de cliques</b>, porque ele só vê links dentro da página: fechar a aba,
 * recarregar e o voltar do navegador. Nesses três o trabalho se perdia sem aviso nenhum.
 *
 * <p>O comportamento é de navegador e não dá para exercitá-lo por requisição; o que este teste
 * garante é que a página continue entregando a proteção, para que ela não desapareça numa
 * reescrita do template. É rede contra remoção, não prova de funcionamento.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class UnsavedWorkIntegrationTest {

    @org.junit.jupiter.api.io.TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir",
                () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void aTelaDoEditorAvisaAntesDePerderOQueFoiDigitado() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        String id = criaCenario(sessao);

        String html = mvc.perform(get("/editor/" + id).param("screen", "network").session(sessao))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html)
                .as("fechar a aba, recarregar e o voltar do navegador não passam pelo tratador de "
                        + "cliques: sem o beforeunload, esses três perdem o trabalho em silêncio")
                .contains("beforeunload");
        assertThat(html)
                .as("a marca de alteração tem de ser limpa quando a pessoa confirma que aceita "
                        + "descartar, senão o beforeunload abre um segundo diálogo em seguida")
                .contains("sujo = false");
        assertThat(html)
                .as("e o aviso que o seletor usa continua vindo do dicionário")
                .contains("data-aviso");
    }

    private String criaCenario(MockHttpSession sessao) throws Exception {
        Scenario base = new JsonCodec()
                .read(Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"), Scenario.class);
        String corpo = new String(new JsonCodec().toBytes(base), StandardCharsets.UTF_8);
        String resposta = mvc.perform(post("/api/scenarios").session(sessao).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(resposta, "$.id");
    }
}
