package br.remoto.web;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O site sai em português ou em inglês: pelo idioma do navegador e, se a pessoa escolher no
 * seletor, pela escolha dela (cookie {@code remoto-lang}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class LanguageIntegrationTest {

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
    void oIdiomaDoNavegadorEscolheAPagina() throws Exception {
        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR,pt;q=0.9,en;q=0.8"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("lang=\"pt-BR\"")))
                .andExpect(content().string(containsString("Do cenário ao resultado")))
                .andExpect(content().string(containsString(">Documentação</a>"))); // o menu, no idioma

        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US,en;q=0.9"))
                .andExpect(content().string(containsString("lang=\"en\"")))
                .andExpect(content().string(containsString("From scenario to result")))
                .andExpect(content().string(not(containsString("Do cenário"))));

        // português de Portugal também é português
        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-PT"))
                .andExpect(content().string(containsString("Do cenário ao resultado")));

        // qualquer outro idioma, e um navegador que não diz nada: inglês
        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "fr-FR,de;q=0.8"))
                .andExpect(content().string(containsString("From scenario to result")));
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("From scenario to result")));
        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "???"))
                .andExpect(content().string(containsString("From scenario to result")));
    }

    @Test
    void oSeletorGuardaAEscolhaEManteveOndeAPessoaEsta() throws Exception {
        // ?lang=pt vale já nesta resposta e grava o cookie de um ano
        Cookie chosen = mvc.perform(get("/").param("lang", "pt").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(content().string(containsString("Do cenário ao resultado")))
                .andExpect(cookie().value("remoto-lang", "pt"))
                .andExpect(cookie().maxAge("remoto-lang", 365 * 24 * 60 * 60))
                .andExpect(cookie().httpOnly("remoto-lang", true))
                // há mais de um Set-Cookie na resposta (o da área, o do CSRF)
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        hasItem(containsString("remoto-lang=pt; Path=/; Max-Age=31536000"))))
                .andReturn().getResponse().getCookie("remoto-lang");

        // a escolha vence o idioma do navegador nas visitas seguintes
        mvc.perform(get("/").cookie(chosen).header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(content().string(containsString("Do cenário ao resultado")));
        // e o seletor leva de volta ao inglês, na mesma página, mantendo os outros parâmetros
        // (a query vai na própria URL: com .param() o MockMvc não preenche a query string)
        mvc.perform(get("/nao-existe?x=1").cookie(chosen))
                .andExpect(content().string(containsString("/nao-existe?x=1&amp;lang=en")));

        // um cookie com qualquer outra coisa não quebra nada: vale o navegador
        mvc.perform(get("/").cookie(new Cookie("remoto-lang", "../etc")).header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Do cenário ao resultado")));
        mvc.perform(get("/").param("lang", "xx").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("remoto-lang"))
                .andExpect(content().string(containsString("From scenario to result")));
    }

    /**
     * The public scenarios are listed in the language of the page, and the search finds them by
     * the words of either language (Phase 5: they existed only in English, and a search for
     * "reflexo" found nothing). A page in English is as before.
     */
    @Test
    void scenariosAreListedInTheLanguageOfThePageAndFoundInEither() throws Exception {
        String pt = mvc.perform(get("/ui/scenarios").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(pt).as("the Portuguese name of the H reflex scenario").contains("Curva do reflexo H e da onda M");
        String search = pt.substring(pt.indexOf("data-scenario-id=\"legacy-h-reflex-m-wave\""));
        search = search.substring(0, search.indexOf('>'));
        assertThat(search).as("its search text holds the Portuguese words and the English ones")
                .contains("reflexo", "h-reflex and m-wave curve");
        assertThat(search).as("and its code, so a search for b1 finds it").contains("b1 ");
        assertThat(pt).as("the code is shown before the name")
                .contains("<span class=\"codigo-cenario\">B1</span>Curva do reflexo H e da onda M");

        String en = mvc.perform(get("/ui/scenarios").header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB"))
                .andReturn().getResponse().getContentAsString();
        assertThat(en).as("a page in English keeps the English names of the scenario files, with the capital the page gives every title")
                .contains("H-reflex and M-wave curve").doesNotContain("Curva do reflexo H");
    }

    /**
     * In each theme the calibrated scenarios come first and the others are in "Legados" (issue #169); the calibrated ones
     * are the main ones, which also open the list, the variants, and the other experiments on the model (issue #189):
     * the text of each calibrated one names its original, that of each original its calibrated versions,
     * and the teaching group, split by the tasks of the guide, marks the lines of the legacy ones instead.
     */
    @Test
    void theCalibratedScenariosComeFirstAndTheOthersAreInLegacy() throws Exception {
        String pt = mvc.perform(get("/ui/scenarios").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        // the filter: the calibrated ones first and chosen, and the themes it leaves out said at the foot
        String filter = between(pt, "class=\"filtro-tipo\"", "class=\"barra-lista\"");
        assertThat(filter).containsSubsequence("data-tipo=\"calibrado\" aria-pressed=\"true\"",
                "data-tipo=\"legado\" aria-pressed=\"false\"", "data-tipo=\"todos\" aria-pressed=\"false\"");
        assertThat(pt).contains("Mais 4 temas só têm cenários legados.");
        String contraction = between(pt, "data-grupo=\"contraction\"", "data-grupo=\"reflexes\"");
        int legados = contraction.indexOf("class=\"parte legados\"");
        assertThat(legados).as("A has its legacy ones").isPositive();
        int variantes = contraction.indexOf("class=\"parte variantes\"");
        assertThat(contraction.indexOf(">A22</span>")).as("A22 above Variantes").isBetween(0, variantes);
        int outros = contraction.indexOf("class=\"parte outros\"");
        assertThat(contraction.indexOf(">A23</span>")).as("A23 in Variantes").isBetween(variantes, outros);
        assertThat(contraction.indexOf(">A20</span>")).as("A20 in the others, above Legados").isBetween(outros, legados);
        assertThat(contraction).contains("Comece por aqui (8)", "Variantes (2)", "Outros experimentos com o perfil atual (1)");
        String principais = between(pt, "data-grupo=\"principais\"", "data-grupo=\"contraction\"");
        assertThat(principais).contains(">Comece por aqui</span>").containsSubsequence(">A22</span>", ">A16</span>", ">B12</span>")
                .doesNotContain(">A23</span>", ">A1</span>");
        assertThat(card(pt, "h-reflex-spasticity")).contains("Variante do perfil do tornozelo:",
                "as sinapses das Ia nos motoneurônios do tríceps sural duas vezes mais fortes.");
        assertThat(card(pt, "delta-f-ta")).contains("Por que não é um para começar:",
                "não reproduz a medida para a qual existe");
        assertThat(card(pt, "h-reflex-m-wave")).doesNotContain("class=\"camada\"");
        assertThat(contraction.indexOf(">A1</span>")).as("A1 inside Legados").isGreaterThan(legados);
        assertThat(contraction).contains("Legados (13)", "Para uma pesquisa nova, use os cenários de &quot;Comece por aqui&quot;.");
        String a23 = card(pt, "force-variability-triceps-5-mvc-ageing");
        assertThat(a23).contains("class=\"selo-calibrado\"", "a partir de",
                "data-mostrar-cenario=\"legacy-force-variability\"");
        assertThat(card(pt, "legacy-force-variability")).contains("Versões calibradas:",
                "data-mostrar-cenario=\"force-variability-triceps-5-mvc-ageing\"");
        // no row of the validity matrix is of these three (issue #194); a test of pyremoto holds the mark to the matrix
        for (String id : java.util.List.of("m-wave-motoneuron-loss", "h-reflex-spasticity", "position-task-ageing")) {
            assertThat(card(pt, id)).as(id).contains("class=\"selo-calibrado selo-atualizado\"", "atualizado, não comparado", "a partir de");
        }
        assertThat(card(pt, "m-wave-supramaximal")).as("its text compares it").doesNotContain("selo-atualizado");
        assertThat(card(pt, "ankle-perturbations"))
                .contains("class=\"selo-calibrado\"", "a partir de", "data-mostrar-cenario=\"legacy-ankle-perturbations\"")
                .as("a clone is not the configuration of the old database").doesNotContain("banco-original");
        // where each came from, and the name and the title it had (issue #193)
        assertThat(a23).contains("Nome até a 4.9.0: projectfr-force-variability-ageing-calibrated.").doesNotContain("Origem:");
        assertThat(card(pt, "legacy-force-variability")).contains("Origem: projectFR, ForceVariability.");
        assertThat(card(pt, "legacy-isometric-contraction-noise")).contains("banco original nº 39",
                "Nome até a 4.9.0: remoto-39-isometrictaskam (IsometricTaskAM).");
        assertThat(card(pt, "m-wave-supramaximal")).as("calibrated, of a teaching task, with its list of changes since issue #194")
                .contains("class=\"selo-calibrado\"", "a partir de").doesNotContain("Nome até a 4.9.0");
        String command = between(pt, "data-grupo=\"command\"", "data-grupo=\"recurrent\"");
        assertThat(command).as("a theme with no calibrated scenario: only Legados")
                .contains("Legados (9)", "Este grupo ainda não tem cenário calibrado.");
        assertThat(command.indexOf("lista-cenarios")).as("no list above Legados")
                .isGreaterThan(command.indexOf("class=\"parte legados\""));
        String teaching = between(pt, "data-grupo=\"teaching\"", "class=\"fichas\"");
        assertThat(teaching).as("the teaching group has no subdivision").doesNotContain("class=\"parte legados\"")
                .contains("Tarefa 1: rampa de corrente", "Tarefa 7: desmielinização, 3 cenários para comparar");
        assertThat(card(teaching, "legacy-soleus-contraction")).contains("class=\"selo-legado\"");
        assertThat(card(teaching, "h-reflex-m-wave")).doesNotContain("selo-legado");
        assertThat(card(pt, "h-reflex-m-wave")).contains("class=\"selo-calibrado\"").doesNotContain("selo-legado");
        assertThat(card(pt, "h-reflex-m-wave-published-ia")).as("neither calibrated nor legacy (issue #194)")
                .contains("para comparar", "a partir de", "data-mostrar-cenario=\"legacy-h-reflex-m-wave\"").doesNotContain("selo-calibrado");

        String en = mvc.perform(get("/ui/scenarios").header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB"))
                .andReturn().getResponse().getContentAsString();
        assertThat(en).contains("Legacy (13)", "Calibrated versions:", "Start here (8)", "Variants (2)");
        assertThat(card(en, "position-task-ageing")).contains("updated, not compared", "Variant of the ankle profile:",
                "from the largest down; the units that stay 1.32 times stronger and larger; the persistent currents scaled by 0.54.");
    }

    private static String between(String page, String from, String to) {
        int start = page.indexOf(from);
        return page.substring(start, page.indexOf(to, start));
    }

    /** A scenario in a part of the page: its text, when the part is the whole page, or its line in a list. */
    private static String card(String part, String id) {
        String text = "data-ficha=\"" + id + "\"";
        String line = "data-scenario-id=\"" + id + "\"";
        boolean hasText = part.contains(text);
        int start = part.indexOf(hasText ? text : line);
        assertThat(start).as("the scenario %s", id).isNotNegative();
        int next = part.indexOf(hasText ? "data-ficha=" : "data-scenario-id=", start + 1);
        return part.substring(start, next < 0 ? part.length() : next);
    }

    @Test
    void osTextosDoNavegadorVaoNoIdiomaDaPagina() throws Exception {
        mvc.perform(get("/js/i18n.js").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/javascript"))
                .andExpect(content().string(containsString("window.ReMotoLang = \"pt\"")))
                .andExpect(content().string(containsString("\"status.DONE\": \"concluída\"")))
                .andExpect(content().string(containsString("window.T =")));

        mvc.perform(get("/js/i18n.js").header(HttpHeaders.ACCEPT_LANGUAGE, "en-GB"))
                .andExpect(content().string(containsString("\"status.DONE\": \"done\"")))
                .andExpect(content().string(not(containsString("concluída"))));
    }

    /**
     * The header shows the version in the pom, whole, which reaches the application through Maven
     * resource filtering, with the label in the language of the page.
     *
     * <p>Whole, not major.minor: the header answers "which version is running", and on a release
     * that is exactly the tag, because the CI refuses a tag that does not match the pom and refuses
     * to publish a SNAPSHOT. Outside a release it reads "4.1.0-SNAPSHOT", and the suffix is itself
     * the news that this is not a released version.
     *
     * <p>The expected number is read from the build, not written here. This test used to expect
     * "4.0" literally, and the bump of the pom to 4.1.0-SNAPSHOT turned it red for a reason that
     * had nothing to do with what it checks. What it checks is the mechanism: that the property
     * was filtered (a placeholder left as {@code @project.version@} fails the pattern below) and
     * that the header shows it under the right label.
     */
    @Test
    void theHeaderShowsTheVersion(@Value("${remoto.version}") String version) throws Exception {
        assertThat(version).as("remoto.version filtered from the pom").matches("\\d+\\.\\d+\\.\\d+.*");

        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(content().string(containsString("Versão " + version)))
                .andExpect(content().string(not(containsString("project.version"))));
        mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(content().string(containsString("Version " + version)));
    }

    /**
     * O botão do idioma padrão troca mesmo com o cookie no outro idioma. A porta do padrão é a
     * raiz, que não diz idioma nenhum: sem o {@code ?lang=}, o cookie continuaria valendo e o
     * clique não sairia do lugar.
     */
    @Test
    void oBotaoDoIdiomaPadraoTrocaMesmoComOCookieNoOutro() throws Exception {
        Cookie pt = mvc.perform(get("/pt")).andReturn().getResponse().getCookie("remoto-lang");
        assertThat(pt).isNotNull();
        assertThat(pt.getValue()).isEqualTo("pt");

        // na porta em português, o botão EN tem de pedir o inglês, e não só ir para a raiz
        mvc.perform(get("/pt").cookie(pt))
                .andExpect(content().string(containsString("Do cenário ao resultado")))
                .andExpect(content().string(containsString("href=\"/?lang=en\"")));

        // e seguir esse endereço, com o cookie em português, abre em inglês e troca o cookie
        mvc.perform(get("/?lang=en").cookie(pt))
                .andExpect(content().string(containsString("From scenario to result")))
                .andExpect(cookie().value("remoto-lang", "en"));
    }

    /**
     * The parts a page fetches after loading come in the language of the page, which its scripts
     * send, and not in that of the cookie another tab changed; the cookie is not rewritten (issue
     * #72, S8). The language links of a page opened on a run keep the run (issue #72, S9).
     */
    @Test
    void aPageKeepsItsLanguageAndItsRunWhateverTheCookie() throws Exception {
        Cookie en = new Cookie("remoto-lang", "en");
        mvc.perform(get("/ui/scenarios").cookie(en).header("X-ReMoto-Lang", "pt-BR"))
                .andExpect(content().string(containsString("Meus cenários")))
                .andExpect(cookie().doesNotExist("remoto-lang"));
        mvc.perform(get("/ui/scenarios").cookie(en))
                .andExpect(content().string(containsString("My scenarios")));

        mvc.perform(get("/pt/?run=ABC"))
                .andExpect(content().string(containsString("href=\"/?run=ABC&amp;lang=en\"")));
        mvc.perform(get("/?run=ABC&lang=en"))
                .andExpect(content().string(containsString("href=\"/pt/?run=ABC\"")));
    }

    /** A página de erro também sai traduzida, com o seletor de idioma. */
    @Test
    void aPaginaDeErroSegueOIdioma() throws Exception {
        mvc.perform(get("/nao-existe").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Not found")))
                .andExpect(content().string(containsString("lang=\"en\"")))
                .andExpect(content().string(containsString("lang=pt"))); // o seletor, para o outro idioma

        mvc.perform(get("/nao-existe").header(HttpHeaders.ACCEPT_LANGUAGE, "pt-BR"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Não encontrado")));

        // a API responde JSON, não a página
        mvc.perform(get("/api/nao-existe").header(HttpHeaders.ACCEPT_LANGUAGE, "en-US"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("route not found")));
    }
}
