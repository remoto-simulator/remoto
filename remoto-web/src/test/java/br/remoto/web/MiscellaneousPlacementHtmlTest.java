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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * As constantes que eram da tela "Diversos", desenhadas de verdade na tela do que elas regulam: o
 * que {@code MiscellaneousPlacementTest} garante na montagem da vista, este garante no HTML que
 * chega ao navegador (pedido de 01/12/2026). E o menu do editor não tem mais "Diversos".
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MiscellaneousPlacementHtmlTest {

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

    /**
     * O período refratário das células de Renshaw chega ao navegador com campo, agora na tela dos
     * interneurônios, e o menu não leva mais à tela antiga. Uma falha diz qual dos dois voltou.
     */
    @Test
    void oPeriodoRefratarioDaRenshawEstaNaTelaDosInterneuronios() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        String id = cenario(sessao);
        String html = mvc.perform(get("/editor/" + id).param("screen", "interneuron").session(sessao))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        Matcher linha = Pattern.compile(
                "<tr[^>]*>\\s*<th[^>]*><span data-dica=\"constant-in-rc-soma-refractory-period\">Renshaw cell absolute refractory period \\[ms\\]</span>\\s*(?:<a [^>]*>ƒ</a>)?\\s*</th>(.*?)</tr>",
                Pattern.DOTALL).matcher(html);
        assertThat(linha.find()).as("a linha do período refratário, na tela dos interneurônios").isTrue();
        assertThat(linha.group(1)).as("com o campo do valor").contains("<input").contains("value=\"1");
        assertThat(html).as("o menu não leva mais a \"Diversos\"").doesNotContain("screen=miscellaneous");
    }

    private String cenario(MockHttpSession sessao) throws Exception {
        Scenario base = new JsonCodec()
                .read(Path.of("..", "scenarios", "legacy-isometric-contraction-four-muscles.json"), Scenario.class);
        String corpo = new String(new JsonCodec().toBytes(base), StandardCharsets.UTF_8);
        String resposta = mvc.perform(post("/api/scenarios").session(sessao).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(resposta, "$.id");
    }
}
