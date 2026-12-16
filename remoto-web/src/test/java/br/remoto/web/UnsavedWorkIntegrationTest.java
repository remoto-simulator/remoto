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

        // the protection is in /js/editor.js since the Content-Security-Policy (SecurityConfig)
        // refuses inline scripts: the page must load it, and the file must hold it
        assertThat(html).as("the editor loads the script that protects typed work")
                .contains("src=\"/js/editor.js\"");
        String script = mvc.perform(get("/js/editor.js")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(script)
                .as("fechar a aba, recarregar e o voltar do navegador não passam pelo tratador de "
                        + "cliques: sem o beforeunload, esses três perdem o trabalho em silêncio")
                .contains("beforeunload");
        assertThat(script)
                .as("a marca de alteração tem de ser limpa quando a pessoa confirma que aceita "
                        + "descartar, senão o beforeunload abre um segundo diálogo em seguida")
                .contains("sujo = false");
        // "data-aviso" alone also matched "data-aviso-grupo", and the test passed with the warning
        // gone from the 9 screens without selectors (interface risk 6)
        assertThat(html)
                .as("the warning about unsaved work must come from the dictionary, with its text")
                .contains("data-aviso-sair=\"" + LEAVE + "\"");
    }

    private static final String LEAVE = "You changed values on this screen and have not saved them. "
            + "Leaving the screen discards them. Leave anyway?";
    private static final String RUN = "You changed values on this screen and have not saved them. "
            + "The run uses the saved scenario, without these changes. Run anyway?";

    /**
     * Interface risk 6, the screens without selectors and the Scenario screen. The warning text came
     * from the selector form, so the 9 screens without one asked an empty {@code confirm('')}; the
     * Scenario screen had no {@code #form-tela} at all, so a changed seed was run with the old one
     * and nothing warned. A failure means one of those screens lost its warning again.
     */
    @Test
    void everyScreenWarnsWithTextAndTheRunSaysTheChangesAreNotInIt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = criaCenario(session);
        for (String screen : java.util.List.of("general", "start", "network", "synapse")) {
            String html = mvc.perform(get("/editor/" + id).param("screen", screen).session(session)
                            .header("Accept-Language", "en"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(html).as("%s: the form whose changes are tracked", screen).contains("id=\"form-tela\"");
            assertThat(html).as("%s: the warning for leaving the screen", screen)
                    .contains("data-aviso-sair=\"" + LEAVE + "\"");
            assertThat(html).as("%s: Run uses the saved scenario, and its warning must say that, not "
                            + "talk about leaving a selection", screen)
                    .contains("data-aviso-rodar=\"" + RUN + "\"")
                    .contains("id=\"rodar-cenario\"");
        }
    }

    /**
     * Interface risk 11: a field did not say which values it accepts. A failure means the duration
     * field no longer shows its range next to the label, or no longer carries it for the check the
     * page makes while the person types.
     */
    @Test
    void theScreenShowsTheRangeOfAField() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = criaCenario(session);
        String html = mvc.perform(get("/editor/" + id).param("screen", "start").session(session)
                        .header("Accept-Language", "en"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).as("the range written next to the duration").contains("valid: above 0.0");
        assertThat(html).as("the range the browser checks as the person types")
                .contains("data-min=\"0.0\"").contains("data-min-exclusiva=\"sim\"").contains("src=\"/js/editor.js\"");
        // the check is in /js/editor.js since the Content-Security-Policy refuses inline scripts
        String script = mvc.perform(get("/js/editor.js")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(script).as("the script that marks a value outside the range").contains("fora-da-faixa");
    }

    /**
     * Interface risk 6(a): one invalid number re-rendered the screen from the stored scenario, and
     * every other value typed in the same form was lost. A failure means the refused form no longer
     * comes back with what was typed, or comes back marked as saved.
     */
    @Test
    void aRefusedSaveShowsWhatWasTypedAndStaysUnsaved() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = criaCenario(session);
        String page = mvc.perform(get("/editor/" + id).param("screen", "general").session(session))
                .andReturn().getResponse().getContentAsString();
        String etag = page.replaceAll("(?s).*name=\"etag\" value=\"([^\"]*)\".*", "$1");

        String html = mvc.perform(post("/editor/" + id).session(session).with(csrf())
                        .param("screen", "general").param("etag", etag)
                        .param("name", "A name typed before the mistake")
                        .param("description", "typed too")
                        .param("seed", "12x"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).as("the name typed in the same form must survive the refused seed")
                .contains("value=\"A name typed before the mistake\"");
        assertThat(html).as("and the invalid seed is shown to be fixed, not replaced").contains("value=\"12x\"");
        assertThat(html).as("the form shown again is still unsaved work").contains("data-nao-salvo=\"sim\"");
    }

    /**
     * Interface risk 6(a) on a screen of the original site: the bad number and every other value of
     * the form must come back as typed. A failure means a refused save again throws away the work.
     */
    @Test
    void aRefusedLegacyScreenShowsWhatWasTyped() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String id = criaCenario(session);
        String page = mvc.perform(get("/editor/" + id).param("screen", "network").session(session))
                .andReturn().getResponse().getContentAsString();
        String etag = page.replaceAll("(?s).*name=\"etag\" value=\"([^\"]*)\".*", "$1");
        assertThat(page).contains("name=\"p0.i0.quantity\"").contains("name=\"p1.i0.initial\"");

        String html = mvc.perform(post("/editor/" + id).session(session).with(csrf())
                        .param("screen", "network").param("etag", etag)
                        .param("p0.i0.quantity", "12 neurons")
                        .param("p1.i0.initial", "7.25"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(html).as("the refused quantity comes back as typed")
                .containsPattern("name=\"p0.i0.quantity\"\\s+value=\"12 neurons\"");
        assertThat(html).as("and the position typed in the same form is not lost")
                .containsPattern("name=\"p1.i0.initial\"\\s+value=\"7.25\"");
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
