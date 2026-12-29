package br.remoto.web;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.storage.JsonCodec;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Editor de cenários (telas do site antigo) de ponta a ponta. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class EditorIntegrationTest {

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
        registry.add("remoto.public-scenarios-dir", () -> Path.of("..", "scenarios").toAbsolutePath().toString());
    }

    @Autowired
    MockMvc mvc;

    private final JsonCodec json = new JsonCodec();

    @Test
    void editaAQuantidadeDeMotoneuroniosComoNoSiteAntigo() throws Exception {
        String id = copyAs("ana");
        String etag = etag("ana", id);

        mvc.perform(get("/editor/" + id).param("screen", "network").session(session("ana")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Neural Elements")))
                // The motoneurons of every pool in one card (03/12/2026): a line per pool, a column
                // per type, and the column says what the type is.
                .andExpect(content().string(containsString("Soleus (SOL)")))
                .andExpect(content().string(containsString("slow, fatigue-resistant")))
                .andExpect(content().string(containsString("name=\"p0.i0.quantity\"")));

        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .param("screen", "network").param("etag", etag)
                        .param("p0.i0.active", "true").param("p0.i0.quantity", "100"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/editor/" + id + "?*saved=1*"));

        assertThat(quantity(scenario("ana", id), "SOL", "S")).isEqualTo(100);
    }

    @Test
    void edicaoComEtagAntigoNaoSobrescreve() throws Exception {
        String id = copyAs("ana");
        String etag = etag("ana", id);
        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .param("screen", "general").param("etag", etag).param("name", "primeira").param("seed", "1"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .header("Accept-Language", "pt-BR")
                        .param("screen", "general").param("etag", etag).param("name", "segunda").param("seed", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("alterado em outra aba")));

        assertThat(scenario("ana", id).name()).isEqualTo("primeira");
    }

    @Test
    void iconesDoSite() throws Exception {
        mvc.perform(get("/favicon.ico")).andExpect(status().isOk());
        mvc.perform(get("/img/remoto-icon.svg")).andExpect(status().isOk());
    }

    @Test
    void enderecoInexistenteMostraAPaginaDeErroEAApiDevolveJson() throws Exception {
        mvc.perform(get("/nao-existe").session(session("ana")).header("Accept-Language", "pt-BR"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Não encontrado")));
        mvc.perform(get("/api/nao-existe").session(session("ana")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
    }

    /**
     * The title of the editor names a copy of a public scenario as the list of scenarios does: in
     * the language of the page. A failure in the first pair means the page in Portuguese shows the
     * English name again; in the last one, that the "Name" field stopped holding the stored name,
     * and saving the screen would rename the copy without anyone typing.
     */
    @Test
    void theTitleOfACopyIsInTheLanguageOfThePage() throws Exception {
        String id = copyAs("ana");
        String pt = mvc.perform(get("/editor/" + id).session(session("ana")).header("Accept-Language", "pt-BR"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String en = mvc.perform(get("/editor/" + id).session(session("ana")).header("Accept-Language", "en-US"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(pt).as("the title bar of the editor, page in Portuguese")
                .contains("<strong>Contração do sóleo</strong>");
        assertThat(en).as("the title bar of the editor, page in English")
                .contains("<strong>Soleus contraction</strong>");
        assertThat(pt).as("the Name field holds the name the copy is stored under")
                .contains("name=\"name\" value=\"Soleus contraction\"");
    }

    /**
     * A copy that keeps the texts of its public scenario shows them in the language of the page:
     * the question of a second "Edit", the card under My scenarios and the Description field. The
     * Name field keeps the stored English name and says so; saving without touching the
     * description keeps the stored one (issue #72, S11, S33, S39; issue #73, G61).
     */
    @Test
    void aCopyShowsTheTextsOfItsPublicScenarioInTheLanguageOfThePage() throws Exception {
        MockHttpSession quem = session("fabio");
        String publico = "legacy-soleus-contraction";
        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf()).param("publicScenarioId", publico))
                .andExpect(redirectedUrlPattern("/editor/*"));
        String pergunta = mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .header("Accept-Language", "pt-BR").param("publicScenarioId", publico))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(pergunta).contains("Abrir minha cópia: Contração do sóleo")
                .doesNotContain("Abrir minha cópia: Soleus contraction");

        java.util.Properties pt = new java.util.Properties();
        try (var in = new java.io.InputStreamReader(new java.io.FileInputStream(
                "src/main/resources/scenario-texts_pt.properties"), StandardCharsets.UTF_8)) {
            pt.load(in);
        }
        String inicio = pt.getProperty(publico + ".description").substring(0, 30);
        String id = JsonPath.read(mvc.perform(get("/api/scenarios").session(quem))
                .andReturn().getResponse().getContentAsString(), "$[0].id");
        Scenario guardado = scenario("fabio", id);
        String cartao = mvc.perform(get("/ui/scenarios").session(quem).header("Accept-Language", "pt-BR"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(cartao).contains("<p class=\"descricao\">" + inicio);

        String editor = mvc.perform(get("/editor/" + id).session(quem).header("Accept-Language", "pt-BR"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(editor).contains(inicio).contains("id=\"nome-copiado\"")
                .contains("name=\"name\" value=\"Soleus contraction\"");

        mvc.perform(post("/editor/" + id).session(quem).with(csrf()).header("Accept-Language", "pt-BR")
                        .param("screen", "general").param("etag", etag("fabio", id))
                        .param("name", guardado.name()).param("seed", "5")
                        .param("description", pt.getProperty(publico + ".description")))
                .andExpect(status().is3xxRedirection());
        Scenario salvo = scenario("fabio", id);
        assertThat(salvo.seed()).isEqualTo(5);
        assertThat(salvo.description()).isEqualTo(guardado.description());
    }

    @Test
    void outroUsuarioNaoAbreOEditor() throws Exception {
        String id = copyAs("ana");

        // o idioma vem do navegador (aqui, português); ver LanguageIntegrationTest
        mvc.perform(get("/editor/" + id).session(session("bruno")).header("Accept-Language", "pt-BR"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Não encontrado")))
                .andExpect(content().string(containsString("Voltar à página inicial")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Whitelabel"))));
        // pedido do htmx: só a mensagem, que a página mostra num aviso
        mvc.perform(get("/editor/" + id).session(session("bruno")).header("HX-Request", "true")
                        .header("Accept-Language", "pt-BR"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("cenário não encontrado")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("<html"))));
    }

    /**
     * The field whose value the save refused is marked on the page, for the eye and for a screen
     * reader, and only that one (issue #72, S28): the message named it, but nothing showed where.
     */
    @Test
    void theFieldTheSaveRefusedIsMarked() throws Exception {
        String id = copyAs("ana");
        String html = mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .param("screen", "motoneuron").param("sel.pool", "SOL").param("etag", etag("ana", id))
                        .param("p1.i0.threshold1", "abc"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int field = html.indexOf("name=\"p1.i0.threshold1\"");
        assertThat(field).isNotNegative();
        String input = html.substring(html.lastIndexOf("<input", field), html.indexOf(">", field));
        assertThat(input).contains("data-recusado=\"sim\"").contains("aria-invalid=\"true\"")
                .contains("fora-da-faixa");
        assertThat(html).containsOnlyOnce("data-recusado=");
    }

    @Test
    void numeroInvalidoMostraOErroSemGravar() throws Exception {
        String id = copyAs("ana");
        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .param("screen", "motoneuron").param("sel.pool", "SOL").param("etag", etag("ana", id))
                        // p1: a parte 0 é a escolha da membrana, e as matrizes de tipos vêm depois
                        .param("p1.i0.threshold1", "abc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Soma threshold")));
    }

    /**
     * The step limit and the seed are said with the names of the screens, not with those of the
     * JSON file, and the step count with the grouping of the language (issue #72, S17 and S31).
     */
    @Test
    void theEditorSaysTheStepLimitWithTheNamesOfItsScreens() throws Exception {
        String id = copyAs("ana");
        String pt = mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .header("Accept-Language", "pt-BR")
                        .param("screen", "start").param("etag", etag("ana", id))
                        .param("p0.i0.step", "0.05").param("p0.i0.duration", "200000"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(pt).contains("Duração e passo: no máximo 2.000.000 passos por simulação")
                .doesNotContain("durationMs");
        String en = mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .header("Accept-Language", "en-US")
                        .param("screen", "start").param("etag", etag("ana", id))
                        .param("p0.i0.step", "0.05").param("p0.i0.duration", "200000"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(en).contains("Duration and Time Step: at most 2,000,000 steps per simulation")
                .doesNotContain("durationMs");
        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .header("Accept-Language", "pt-BR")
                        .param("screen", "general").param("etag", etag("ana", id))
                        .param("name", "x").param("seed", "abc"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Semente: número inteiro inválido")));
    }

    /**
     * The combo of a model sits in a matrix of one column, marked so that app.css lets it be as wide
     * as its options (issue #72, S26); the matrices of the types keep their fixed columns. A failure
     * names the table that lost or gained the mark.
     */
    @Test
    void theComboOfAModelIsMarkedToBeAsWideAsItsOptions() throws Exception {
        String id = copyAs("ana");
        String html = mvc.perform(get("/editor/" + id).session(session("ana")).param("screen", "motoneuron"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int marked = html.indexOf("class=\"tabela tabela-editor matriz uma-coluna\"");
        assertThat(marked).as("the membrane model is in a matrix of one column").isNotNegative();
        assertThat(html.substring(marked, html.indexOf("</table>", marked))).contains("cdMotoneuronModel");
        assertThat(html).as("the matrices of the types are not")
                .contains("class=\"tabela tabela-editor matriz\"");
    }

    /**
     * The muscle of the figure of the structure is named by the model the scenario runs with, and
     * not always "Hill" (issue #72, S24): the second-order system when the scenario stores none.
     */
    @Test
    void theFigureNamesTheMuscleModelOfTheScenario() throws Exception {
        String socds = copyAs("ana");
        mvc.perform(get("/editor/" + socds).session(session("ana")).header("Accept-Language", "en-US"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Muscle (2nd order)</text>")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Muscle (Hill)"))));
        MvcResult r = mvc.perform(post("/api/scenarios/public/legacy-hill-muscle/copy")
                        .session(session("ana")).with(csrf()))
                .andExpect(status().isCreated()).andReturn();
        String hill = JsonPath.read(r.getResponse().getContentAsString(), "$.id");
        mvc.perform(get("/editor/" + hill).session(session("ana")).header("Accept-Language", "pt-BR"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">Músculo (Hill)</text>")));
    }

    /**
     * The F wave of the motoneurons (issue #256), as the page is written and as it is posted without
     * JavaScript: the references come before the probability with the number each one fills, the one with
     * no value for the pool is disabled with the reason, and on saving the reference just chosen wins over
     * the number that was in the field. A failure in the last part is a reference lost on saving.
     */
    @Test
    void theReferenceOfTheFWaveComesFirstAndWinsOnSaving() throws Exception {
        String id = copyAs("ana");
        for (String language : List.of("en", "pt-BR")) {
            String html = mvc.perform(get("/editor/" + id).param("screen", "motoneuron").param("pool", "SOL")
                            .session(session("ana")).header("Accept-Language", language))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(html).contains("src=\"/js/opcao-preenche.js\"")
                    .containsPattern("value=\"fisher\"\\s+data-campo=\"recurrentDischarge\" data-valor=\"0.023\"")
                    .containsPattern("value=\"liu\"\\s+disabled=\"disabled\"")
                    .contains(language.equals("en") ? "measured the F wave of the tibialis anterior only"
                            : "mediram a onda F só do tibial anterior");
            assertThat(html.indexOf("p7.i0.recurrentReference")).isPositive()
                    .isLessThan(html.indexOf("p7.i0.recurrentDischarge"));
        }
        mvc.perform(post("/editor/" + id).session(session("ana")).with(csrf())
                        .param("screen", "motoneuron").param("pool", "SOL").param("etag", etag("ana", id))
                        .param("p7.i0.recurrentReference", "fisher").param("p7.i0.recurrentDischarge", "0.0"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/editor/" + id).param("screen", "motoneuron").param("pool", "SOL").session(session("ana")))
                .andExpect(content().string(matchesPattern("(?s).*name=\"p7.i0.recurrentDischarge\"\\s+value=\"0.023\".*")));
    }

    @Test
    void seletoresDaTelaVemDaUrl() throws Exception {
        String id = copyAs("ana");

        mvc.perform(get("/editor/" + id).param("screen", "conductance").param("pool", "SOL").param("type", "FR")
                        .session(session("ana")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("gNaM-FR")));
    }

    @Test
    void editarUmCenarioPublicoAbreOEditorNumaCopia() throws Exception {
        // o Editar dos públicos é um formulário comum, que leva o token CSRF
        mvc.perform(get("/ui/scenarios").session(session("bruno")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/ui/scenarios/edit-copy\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));

        MvcResult r = mvc.perform(post("/ui/scenarios/edit-copy").session(session("bruno")).with(csrf())
                        .param("publicScenarioId", "legacy-soleus-contraction"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/editor/*"))
                .andReturn();
        String id = r.getResponse().getRedirectedUrl().substring("/editor/".length()).replaceFirst("[?].*$", "");

        mvc.perform(get("/editor/" + id).session(session("bruno")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Soleus contraction")));
        assertThat(scenario("bruno", id).name()).isEqualTo("Soleus contraction");

        // cenário público inexistente volta para a página inicial, sem criar nada
        mvc.perform(post("/ui/scenarios/edit-copy").session(session("bruno")).with(csrf())
                        .param("publicScenarioId", "nao-existe"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    /**
     * "Editar" num cenário público: da primeira vez abre o editor numa cópia nova; da segunda,
     * como já há uma cópia, pergunta antes, em vez de criar mais uma igual. Escolhendo começar
     * outra, ela sai com a data e a hora no nome.
     */
    @Test
    void editarUmPublicoQueJaTemCopiaPerguntaAntesDeCriarOutra() throws Exception {
        MockHttpSession quem = session("carla");

        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", "legacy-soleus-contraction"))
                .andExpect(redirectedUrlPattern("/editor/*"));

        // de novo: a página volta com a pergunta, e nenhuma cópia nova foi criada
        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", "legacy-soleus-contraction"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("pergunta-copia")));
        assertThat(nomesDe(quem)).hasSize(1);

        // escolhendo começar outra, ela vem com a data e a hora no nome
        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", "legacy-soleus-contraction")
                        .param("novo", "true"))
                .andExpect(redirectedUrlPattern("/editor/*"));
        List<String> nomes = new java.util.ArrayList<>(nomesDe(quem));
        nomes.sort(null);
        assertThat(nomes).hasSize(2);
        assertThat(nomes.get(0)).isEqualTo(nomes.get(1).replaceFirst(" \\d{4}(-\\d{2}){4}$", ""));
        assertThat(nomes.get(1)).matches(".* \\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}");
    }

    /**
     * "Editar" a partir de uma simulação de um cenário público: a cópia é o cenário como rodou
     * nela, guardado com a simulação, e não o público de agora. Com cópias já feitas, a pergunta
     * fala da simulação, e o "Criar cópia nova" leva a simulação junto.
     */
    @Test
    void editarAPartirDeUmaSimulacaoCopiaOCenarioComoRodou() throws Exception {
        MockHttpSession quem = session("elisa");
        mvc.perform(get("/api/scenarios").session(quem)).andExpect(status().isOk());
        br.remoto.storage.UserId dono = new br.remoto.storage.UserId(
                (String) quem.getAttribute(br.remoto.web.security.CallerResolver.AREA_ATTRIBUTE));
        Scenario publico = catalog.find("legacy-soleus-contraction").orElseThrow();
        Scenario comoRodou = new Scenario(publico.id(), publico.name(), publico.description(),
                publico.schemaVersion(), 4242, 123, publico.stepMs(), publico.engine(), publico.legacy());
        String runId = runs.create(dono, comoRodou, "teste").runId();

        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", publico.id()).param("runId", runId))
                .andExpect(redirectedUrlPattern("/editor/*"));
        Scenario copia = scenarios.list(dono).getFirst();
        assertThat(copia.seed()).as("a semente da simulação, não a do público").isEqualTo(4242);
        assertThat(copia.durationMs()).isEqualTo(123);
        assertThat(copia.name()).isEqualTo(publico.name());

        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", publico.id()).param("runId", runId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("the scenario this run ran")))
                .andExpect(content().string(containsString("name=\"runId\" value=\"" + runId + "\"")));

        // a simulação de outro cenário não serve de base: a cópia é a do público
        mvc.perform(post("/ui/scenarios/edit-copy").session(quem).with(csrf())
                        .param("publicScenarioId", "legacy-h-reflex-m-wave").param("runId", runId))
                .andExpect(redirectedUrlPattern("/editor/*"));
        assertThat(scenarios.list(dono)).filteredOn(x -> x.durationMs() == 123).hasSize(1);
    }

    @Autowired
    br.remoto.storage.run.RunRepository runs;

    @Autowired
    br.remoto.storage.scenario.ScenarioRepository scenarios;

    @Autowired
    br.remoto.storage.scenario.PublicScenarioCatalog catalog;

    /** Pelo navegador a lista é trocada no lugar, então quem leva ao editor é o HX-Redirect. */
    @Test
    void peloNavegadorEditarLevaAoEditorPeloCabecalho() throws Exception {
        mvc.perform(post("/ui/scenarios/edit-copy").session(session("davi")).with(csrf())
                        .header("HX-Request", "true")
                        .param("publicScenarioId", "legacy-soleus-contraction"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string("HX-Redirect", containsString("/editor/")));
    }

    /**
     * The seed of the subject sits beside the seed on the Scenario screen (issue #123): a whole number
     * goes to {@code settings.subjectSeed}, an empty field takes it out, and a save that leaves the
     * field empty writes the scenario as it was. Before, it was reachable only through the file.
     */
    @Test
    void theSeedOfTheSubjectIsBesideTheSeed() throws Exception {
        String id = copyAs("helena");
        Scenario before = scenario("helena", id);
        assertThat(before.legacy().get("settings")).as("the public scenario and its copy have no setting but the rule of the persistent calcium (#226)")
                .isEqualTo(java.util.Map.of("persistentCalcium", "sustained"));
        String page = mvc.perform(get("/editor/" + id).session(session("helena")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(page).contains("class=\"par-campos\"").contains("Seed of the subject")
                .contains("name=\"subjectSeed\" value=\"\"");

        saveGeneral("helena", id, before, "");
        assertThat(scenario("helena", id).legacy()).as("empty, the scenario as it was").isEqualTo(before.legacy());

        saveGeneral("helena", id, before, "7");
        Scenario seven = scenario("helena", id);
        assertThat(((Number) ((java.util.Map<?, ?>) seven.legacy().get("settings")).get("subjectSeed")).longValue())
                .isEqualTo(7);
        assertThat(seven.seed()).as("the seed of the run is another").isEqualTo(before.seed());
        assertThat(mvc.perform(get("/editor/" + id).session(session("helena")))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("name=\"subjectSeed\" value=\"7\"");

        saveGeneral("helena", id, before, "");
        assertThat(scenario("helena", id).legacy()).as("taken out, and the rest as it was")
                .isEqualTo(before.legacy());

        for (String invalid : List.of("1.5", "abc", "9007199254740993", "-9007199254740993")) {
            mvc.perform(post("/editor/" + id).session(session("helena")).with(csrf())
                            .header("Accept-Language", "pt-BR")
                            .param("screen", "general").param("etag", etag("helena", id))
                            .param("name", before.name()).param("seed", Long.toString(before.seed()))
                            .param("subjectSeed", invalid))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Semente do sujeito: um número inteiro")))
                    .andExpect(content().string(containsString("value=\"" + invalid + "\"")));
        }
        assertThat(scenario("helena", id).legacy()).as("nothing refused was saved").isEqualTo(before.legacy());
    }

    private void saveGeneral(String who, String id, Scenario before, String subjectSeed) throws Exception {
        mvc.perform(post("/editor/" + id).session(session(who)).with(csrf())
                        .param("screen", "general").param("etag", etag(who, id))
                        .param("name", before.name()).param("seed", Long.toString(before.seed()))
                        .param("subjectSeed", subjectSeed))
                .andExpect(status().is3xxRedirection());
    }

    private List<String> nomesDe(MockHttpSession quem) throws Exception {
        MvcResult r = mvc.perform(get("/api/scenarios").session(quem)).andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$[*].name");
    }

    private String copyAs(String username) throws Exception {
        MvcResult r = mvc.perform(post("/api/scenarios/public/legacy-soleus-contraction/copy")
                        .session(session(username)).with(csrf()))
                .andExpect(status().isCreated()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.id");
    }

    private String etag(String username, String id) throws Exception {
        String header = mvc.perform(get("/api/scenarios/" + id).session(session(username)))
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
        return header == null ? null : header.replace("\"", "");
    }

    private Scenario scenario(String username, String id) throws Exception {
        byte[] body = mvc.perform(get("/api/scenarios/" + id).session(session(username)))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8);
        return json.fromBytes(body, Scenario.class);
    }

    private static int quantity(Scenario s, String nucleus, String type) {
        LegacyConfig.Table t = LegacyJson.toConfig(s.legacy()).tables().get("NEURON_TYPE");
        int n = t.columns().indexOf("CD_NUCLEUS");
        int ty = t.columns().indexOf("CD_NEURON_TYPE");
        int q = t.columns().indexOf("QUANTITY");
        return t.rows().stream().filter(r -> nucleus.equals(r.get(n)) && type.equals(r.get(ty)))
                .map(r -> ((Number) r.get(q)).intValue()).findFirst().orElseThrow();
    }

    /** Uma sessão do navegador por nome, como se cada pessoa usasse o seu (não há login). */
    private final java.util.Map<String, MockHttpSession> sessions = new java.util.HashMap<>();

    private MockHttpSession session(String who) {
        return sessions.computeIfAbsent(who, k -> new MockHttpSession());
    }
}
