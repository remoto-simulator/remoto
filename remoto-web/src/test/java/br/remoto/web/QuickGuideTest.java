package br.remoto.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The home page of the simulator while no run is open, and its sidebar (approved by the user from a
 * mock-up, 01/12/2026). The top has the main action and a drawing of a result; four steps side by
 * side walk from choosing a scenario to taking the results away, naming the buttons as keys, with
 * the labels the buttons have; who comes back finds the last runs. The sidebar is one panel with two
 * tabs, "Cenários" and "Minhas simulações", one list at a time, and what is kept in this browser at
 * its foot.
 *
 * <p>The tabs are worked by the browser, which this build does not have: the page is rendered here in
 * both languages, and the script and the style sheet are guarded against the behaviour being
 * dropped. It was checked once in a browser, on a server started from this tree: desktop at 1440 px,
 * a phone at 375 px, both languages, the dark scheme, the editor and the page of an error (see the
 * commit that added this page). The recent runs are checked in ResearchLoopIntegrationTest, which
 * has a run to show.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class QuickGuideTest {

    private static final Path STATIC = Path.of("src", "main", "resources", "static");

    @TempDir
    static Path data;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("remoto.data-dir", () -> data.toString());
    }

    @Autowired
    MockMvc mvc;

    record Language(String tag, String title, String choose, String scenarios, String runs, String edit,
                    String mine, String run, String plot, String csv, String zip, String storage, String myData) { }

    /**
     * The top, the four steps and the sidebar, in each language. A failure names the language and the
     * part that is missing: the action of the top, a label that is not the button's, a placeholder of
     * a message left unfilled, a tab without its panel.
     */
    @Test
    void theHomePageHasItsTopItsFourStepsAndTheTwoLists() throws Exception {
        for (Language l : List.of(
                new Language("pt-BR", "Do cenário ao resultado em quatro passos", "Escolher um cenário", "Cenários",
                        "Minhas simulações", "Editar", "Meus cenários", "Rodar", "Plotar", "Baixar CSV", "Exportar (ZIP)",
                        "tudo fica neste navegador", "Meus dados"),
                new Language("en", "From scenario to result in four steps", "Choose a scenario", "Scenarios",
                        "My simulations", "Edit", "My scenarios", "Run", "Plot", "Download CSV", "Export (ZIP)",
                        "everything stays in this browser", "My data"))) {
            var response = mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, l.tag()))
                    .andExpect(status().isOk()).andReturn().getResponse();
            response.setCharacterEncoding("UTF-8");
            String html = response.getContentAsString();
            String welcome = html.substring(html.indexOf("id=\"boas-vindas\""), html.indexOf("id=\"detalhe\""));

            assertThat(welcome).as("the top in %s", l.tag())
                    .contains("<h1>" + l.title() + "</h1>")
                    .as("choosing a scenario is always offered, with or without an example")
                    .containsPattern("<button type=\"button\" class=\"grande[^\"]*\"\\s+data-escolher-cenario[^>]*>" + l.choose() + "</button>")
                    .as("a drawing of a result, which says it is one").contains("<figure class=\"ilustracao\">")
                    .containsPattern("<figcaption>[^<]*\\((?:ilustração|illustration)\\)</figcaption>")
                    .as("no placeholder left unfilled").doesNotContain("{0}").doesNotContain("{1}");
            assertThat(count(welcome, "<li class=\"cartao passo\">")).as("four steps").isEqualTo(4);
            assertThat(welcome).as("the steps name the buttons as keys, with the labels the buttons have")
                    .contains("<kbd>" + l.edit() + "</kbd>").contains(l.mine())
                    .contains("<kbd>" + l.run() + "</kbd>")
                    .contains("<kbd>" + l.plot() + "</kbd>").contains("<kbd>" + l.csv() + "</kbd>")
                    .contains("<kbd>" + l.zip() + "</kbd>")
                    .as("and never as something that looks like a button").doesNotContain("rotulo-botao");
            assertThat(welcome).as("a new visitor has no runs to go back to").doesNotContain("class=\"recentes\"");

            String side = html.substring(html.indexOf("<aside class=\"lateral\">"), html.indexOf("</aside>"));
            assertThat(side).as("two tabs, each with its panel, in %s", l.tag())
                    .containsPattern("id=\"aba-cenarios\" data-lado=\"cenarios\"\\s+aria-controls=\"lado-cenarios\" aria-selected=\"true\"\\s*>"
                            + l.scenarios() + "</button>")
                    .containsPattern("id=\"aba-simulacoes\" data-lado=\"simulacoes\"\\s+aria-controls=\"lado-simulacoes\" aria-selected=\"false\"\\s*><span\\s*>"
                            + l.runs() + "</span>")
                    .contains("id=\"lado-cenarios\" role=\"tabpanel\"")
                    .as("one list at a time: the simulations start hidden")
                    .containsPattern("id=\"lado-simulacoes\" role=\"tabpanel\"[^>]*hidden");
            String foot = side.substring(side.indexOf("<details class=\"meus-dados\">"));
            assertThat(foot).as("what is kept in this browser, at the foot of the sidebar")
                    .contains(l.storage()).contains(">" + l.myData() + "</span>").contains("data-apagar-area");
            assertThat(welcome).as("and said once").doesNotContain(l.storage());
            assertThat(html.substring(html.indexOf("<footer class=\"rodape\">")))
                    .as("the papers at the foot of the page").contains("publications").contains("</footer>");
        }
    }

    /**
     * The script shows one list at a time and keeps the choice; the top of the page leads to the
     * scenarios, a recent run opens without loading the page again, and a menu of a card closes when
     * the click is elsewhere. On one column the top of the page comes before the lists. A failure
     * names the part of the behaviour that was dropped.
     */
    @Test
    void oneListAtATimeAndTheTopLeadsToTheScenarios() throws IOException {
        String app = Files.readString(STATIC.resolve(Path.of("js", "app.js")), StandardCharsets.UTF_8);
        assertThat(app)
                .as("one panel shown, the others hidden")
                .contains("document.querySelectorAll('[data-painel-lado]').forEach((p) => { p.hidden = p.dataset.painelLado !== name; });")
                .as("the choice kept").contains("sessionStorage.setItem(SIDE, name)")
                .as("a page opened on a run starts on the simulations")
                .contains("if (new URLSearchParams(location.search).has('run')) return 'simulacoes';")
                .as("\"Escolher um cenário\"").contains("if (event.target.closest('[data-escolher-cenario]')) {")
                .contains("pointToSide('cenarios');")
                .as("a recent run").contains("showRun(recent.dataset.abrirRun);")
                .as("the menu of a card").contains("document.querySelectorAll('details.mais[open]')");
        assertThat(between(app, "function revealScenario(id, updateAddress) {", "const search"))
                .as("a scenario shown brings its list").contains("showSide('cenarios', true)");
        String css = Files.readString(STATIC.resolve(Path.of("css", "app.css")), StandardCharsets.UTF_8);
        assertThat(css)
                .as("on one column, the top of the home page before the lists")
                .contains(".area:has(#boas-vindas:not([hidden])) .trabalho { order: -1; }")
                .as("a line of the top stops near 34 em").contains(".destaque .lead { margin: 0; max-width: 34em;")
                .as("the steps side by side while there is room")
                .contains("grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));");
    }

    private static String between(String text, String from, String to) {
        int at = text.indexOf(from);
        assertThat(at).as("%s is in app.js", from).isNotNegative();
        return text.substring(at, text.indexOf(to, at));
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
