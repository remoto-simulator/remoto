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
 * The home page of the simulator, and its three tabs, each with the whole width (approved by the user
 * from mock-ups, 01/12/2026 and 23/12/2026). The top has the main action and a drawing of a result; four steps side by
 * side walk from choosing a scenario to taking the results away, naming the buttons as keys, with
 * the labels the buttons have; who comes back finds the last runs. The tabs are "Cenários",
 * with the list and the text of the scenario chosen, "Minhas simulações" and "Resultados", and what is
 * kept in this browser is at the foot of the page.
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
                    String mine, String run, String plot, String csv, String zip, String storage, String myData, String results, String compare,
                    String print) { }

    /**
     * The top, the four steps and the tabs, in each language. A failure names the language and the
     * part that is missing: the action of the top, a label that is not the button's, a placeholder of
     * a message left unfilled, a tab without its panel.
     */
    @Test
    void theHomePageHasItsTopItsFourStepsAndTheThreeTabs() throws Exception {
        for (Language l : List.of(
                new Language("pt-BR", "Do cenário ao resultado em quatro passos", "Escolher um cenário", "Cenários",
                        "Minhas simulações", "Editar", "Meus cenários", "Rodar", "Plotar", "Baixar CSV", "Exportar (ZIP)",
                        "tudo fica neste navegador", "Meus dados", "Resultados", "Comparar com", "Imprimir"),
                new Language("en", "From scenario to result in four steps", "Choose a scenario", "Scenarios",
                        "My simulations", "Edit", "My scenarios", "Run", "Plot", "Download CSV", "Export (ZIP)",
                        "everything stays in this browser", "My data", "Results", "Compare with", "Print"))) {
            var response = mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, l.tag()))
                    .andExpect(status().isOk()).andReturn().getResponse();
            response.setCharacterEncoding("UTF-8");
            String html = response.getContentAsString();
            String welcome = html.substring(html.indexOf("id=\"boas-vindas\""), html.indexOf("id=\"painel-simulacoes\""));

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

            assertThat(html).as("three tabs, each with its panel, in %s", l.tag())
                    .containsPattern("id=\"aba-cenarios\" data-aba=\"cenarios\"\\s+aria-controls=\"painel-cenarios\" aria-selected=\"true\"\\s*>"
                            + l.scenarios() + "</button>")
                    .containsPattern("id=\"aba-simulacoes\" data-aba=\"simulacoes\"\\s+aria-controls=\"painel-simulacoes\" aria-selected=\"false\"[^>]*><span\\s*>"
                            + l.runs() + "</span>")
                    .containsPattern("id=\"aba-resultados\" data-aba=\"resultados\"\\s+aria-controls=\"painel-resultados\" aria-selected=\"false\"[^>]*><span\\s*>"
                            + l.results() + "</span>")
                    .as("one at a time: the page starts on the scenarios")
                    .doesNotContainPattern("id=\"painel-cenarios\"[^>]*hidden")
                    .containsPattern("id=\"painel-simulacoes\"[^>]*hidden").containsPattern("id=\"painel-resultados\"[^>]*hidden")
                    .as("two runs on the same axes, and the results on paper, in %s", l.tag())
                    .contains(">" + l.compare() + "</span>").contains(">" + l.print() + "</span></button>");
            String foot = html.substring(html.indexOf("<details class=\"meus-dados\">"));
            assertThat(foot).as("what is kept in this browser, at the foot of the page")
                    .contains(l.storage()).contains(">" + l.myData() + "</span>").contains("data-apagar-area");
            assertThat(welcome).as("and said once").doesNotContain(l.storage());
            assertThat(html.substring(html.indexOf("<footer class=\"rodape\">")))
                    .as("the papers at the foot of the page").contains("publications").contains("</footer>");
        }
    }

    /**
     * The script shows one tab at a time and writes it in the address, so a reload and the Back button
     * come back to it; the top of the page leads to the list, and a recent run opens without loading the
     * page again. On one column the text of a scenario takes the place of the list. A failure names the
     * part of the behaviour that was dropped.
     */
    @Test
    void oneTabAtATimeAndTheAddressSaysWhich() throws IOException {
        String app = Files.readString(STATIC.resolve(Path.of("js", "app.js")), StandardCharsets.UTF_8);
        assertThat(app)
                .as("one panel shown, the others hidden")
                .contains("document.querySelectorAll('[data-painel]').forEach((p) => { p.hidden = p.dataset.painel !== name; });")
                .as("the address, and the Back button").contains("history.pushState(null, '', to);")
                .contains("window.addEventListener('popstate', followAddress);")
                .as("\"Escolher um cenário\"").contains("if (event.target.closest('[data-escolher-cenario]')) {")
                .as("a recent run").contains("openRun(recent.dataset.abrirRun);");
        assertThat(between(app, "function openRun(runId) {", "function markSelected"))
                .as("a run just started, or chosen, brings the results").contains("showTab('resultados');");
        assertThat(app).as("a run just started is in the list, whatever the filter was")
                .contains("(event) => openStarted(event.detail.value));").contains("if (row.hidden) showAllRuns();")
                .as("the keyboard does not stay in a panel that is hidden").contains("if (focusLost) document.querySelector(");
        assertThat(between(app, "function revealScenario(id) {", "// ---- erase"))
                .as("a scenario shown brings its list, and its text").contains("showTab('cenarios');").contains("choose(id);");
        assertThat(app).as("back to the line that was clicked, and not to its copy in \"Start here\" (issue #189)")
                .contains("chosenLine = line.closest('.cenario');").contains("const li = same ? chosenLine : cardOf(chosen);")
                .as("of two lines, the one in an open group").contains("lines.find((li) => !li.hidden && li.closest('details[open]')) || lines[0];");
        assertThat(Files.readString(STATIC.resolveSibling(Path.of("templates", "fragments.html")), StandardCharsets.UTF_8))
                .as("a scenario with no theme is not one to start from").contains("th:unless=\"${g.key == 'other'}\"");
        String css = Files.readString(STATIC.resolve(Path.of("css", "app.css")), StandardCharsets.UTF_8);
        assertThat(css)
                .as("on one column, the top of the home page before the list")
                .contains(".painel-cenarios > .boas-vindas { order: -1; }")
                .as("and the text of a scenario in the place of the list").contains(".painel-cenarios.com-ficha .lista { display: none; }")
                .as("a line of the top stops near 34 em").contains(".destaque .lead { margin: 0; max-width: 34em;")
                .as("the steps side by side while there is room")
                .contains("grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));");
    }

    /**
     * Asked by the user (23/12/2026): in the options of the results each check box is beside its label,
     * all of them in one row; and the results can be printed, without the controls. A failure names
     * what went back.
     */
    @Test
    void theCheckBoxesAreInOneRowAndTheResultsPrint() throws IOException {
        String results = Files.readString(STATIC.resolve(Path.of("js", "results.js")), StandardCharsets.UTF_8);
        assertThat(results).as("the boxes of the graphic in one row")
                .contains("const checks = el('div', { class: 'linha-caixas' });")
                .contains("checks.append(check(T('r.emgFiltering'), 'emgFiltering', filtering));")
                .contains("checks.append(check(T('r.analysis'), 'analysisOn', v.analysisOn));")
                .contains("checks.append(check(T('r.advanced'), 'advanced', v.advanced));")
                .as("a box beside its label, before it")
                .contains("el('input', { type: 'checkbox', name, checked: !!checked }), el('span', { text }));");
        String css = Files.readString(STATIC.resolve(Path.of("css", "app.css")), StandardCharsets.UTF_8);
        assertThat(css).contains(".linha-caixas { display: flex; flex-wrap: wrap;")
                .contains(".caixa-resultado { display: inline-flex; align-items: center;")
                .as("the sheet has no form").contains(".imprimindo #detalhe :is(.estado-execucao, .form-resultados,")
                .contains("@media print {");
        String app = Files.readString(STATIC.resolve(Path.of("js", "app.js")), StandardCharsets.UTF_8);
        assertThat(app).contains("window.print();").as("Ctrl+P gives the same sheet").contains("window.addEventListener('beforeprint'");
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
