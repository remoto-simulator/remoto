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
 * A tela "Diversos" desenhada de verdade: o que {@code MiscellaneousDivisionTest} garante na
 * montagem da vista, este garante no HTML que chega ao navegador.
 *
 * <p>É o lado que nenhum teste de unidade alcança: a vista podia estar certa e o template continuar
 * engolindo a linha, porque era ele que decidia, pelo {@code r.header}, entre desenhar um campo e
 * desenhar um cabeçalho que ocupa a largura toda.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class MiscellaneousHtmlIntegrationTest {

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
    void oPeriodoRefratarioDaRenshawChegaAoNavegadorComCampo() throws Exception {
        String html = tela();

        Matcher linha = Pattern.compile(
                "<tr[^>]*>\\s*<th[^>]*>Renshaw cell absolute refractory period \\[ms\\]</th>(.*?)</tr>",
                Pattern.DOTALL).matcher(html);

        assertThat(linha.find())
                .as("era o defeito: a linha virava um cabeçalho sem campo, e o valor sumia da tela")
                .isTrue();
        assertThat(linha.group(1))
                .as("a linha tem de trazer o campo do valor, como qualquer outro parâmetro")
                .contains("<input")
                .contains("value=\"1");
    }

    @Test
    void aSeparacaoDoGrupoEhUmaMarcaNaLinhaENaoUmaLinhaAParte() throws Exception {
        String html = tela();

        assertThat(html)
                .as("o fim do grupo é desenhado como traço depois da linha, que continua editável")
                .contains("fim-de-grupo");
        assertThat(Pattern.compile("class=\"[^\"]*fim-de-grupo").matcher(html).results().count())
                .as("são oito grupos terminados na tabela MISCELLANEOUS")
                .isEqualTo(8);
    }

    private String tela() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        Scenario base = new JsonCodec()
                .read(Path.of("..", "scenarios", "remoto-24-isb-2013-stretch-reflex.json"), Scenario.class);
        String corpo = new String(new JsonCodec().toBytes(base), StandardCharsets.UTF_8);
        String resposta = mvc.perform(post("/api/scenarios").session(sessao).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(resposta, "$.id");

        return mvc.perform(get("/editor/" + id).param("screen", "miscellaneous").session(sessao))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
