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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The guide of the home page and the cards of the sidebar (asked by the user, 01/12/2026). While no
 * run is open, the page says in one sentence where things are, with links to the three cards
 * ("Cenários", "Minhas simulações", "Meus dados neste navegador"), and walks through four steps:
 * choose a scenario, edit it (a copy in "Meus cenários"), run it, analyze and export the results.
 * The three cards fold by their heading and start folded on the first visit.
 *
 * <p>The folding is done in the browser, which this build does not have: the page is rendered here in
 * both languages, and the script is guarded against the behaviour being dropped. It was checked once
 * in a browser (see the commit that added this test).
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

    record Language(String tag, String heading, String scenarios, String runs, String dataCard, String run,
                    String edit, String mine, String plot, String zip, String storage) { }

    /**
     * Each link of the guide leads to a card that is on the page, and the buttons it names are drawn
     * with the labels the buttons have. A failure names the language and the part that is missing:
     * a link to a card that is not there, a label that is not the button's, or a placeholder of the
     * message left unfilled.
     */
    @Test
    void theGuideLinksToTheCardsAndNamesTheButtonsAsTheyAre() throws Exception {
        for (Language l : List.of(
                new Language("pt-BR", "Como usar o ReMoto", "Cenários", "Minhas simulações",
                        "Meus dados neste navegador", "Rodar", "Editar", "Meus cenários", "Plotar", "Exportar (ZIP)",
                        "tudo fica neste navegador"),
                new Language("en", "How to use ReMoto", "Scenarios", "My simulations",
                        "My data in this browser", "Run", "Edit", "My scenarios", "Plot", "Export (ZIP)",
                        "everything stays in this browser"))) {
            var response = mvc.perform(get("/").header(HttpHeaders.ACCEPT_LANGUAGE, l.tag()))
                    .andExpect(status().isOk()).andReturn().getResponse();
            response.setCharacterEncoding("UTF-8");
            String html = response.getContentAsString();
            String guide = html.substring(html.indexOf("id=\"boas-vindas\""), html.indexOf("id=\"detalhe\""));

            assertThat(guide).as("the heading in %s", l.tag()).contains(">" + l.heading() + "</h2>")
                    .as("no placeholder left unfilled").doesNotContain("{0}").doesNotContain("{7}")
                    .contains("<a href=\"#cartao-cenarios\" data-abrir-cartao=\"cenarios\">" + l.scenarios() + "</a>")
                    .contains("<a href=\"#cartao-simulacoes\" data-abrir-cartao=\"simulacoes\">" + l.runs() + "</a>")
                    .contains("<a href=\"#cartao-dados\" data-abrir-cartao=\"dados\">" + l.dataCard() + "</a>")
                    .contains("<span class=\"rotulo-botao primario\">" + l.run() + "</span>")
                    .contains("<span class=\"rotulo-botao\">" + l.edit() + "</span>")
                    .contains("<em>" + l.mine() + "</em>")
                    .contains("<span class=\"rotulo-botao\">" + l.plot() + "</span>")
                    .contains("<span class=\"rotulo-botao\">" + l.zip() + "</span>");
            assertThat(count(guide, "<li><h3>")).as("four steps").isEqualTo(4);
            for (String card : List.of("simulacoes", "cenarios", "dados")) {
                assertThat(html).as("the card %s, with its heading folding its body", card)
                        .contains("id=\"cartao-" + card + "\" data-cartao=\"" + card + "\"")
                        .contains("aria-controls=\"corpo-" + card + "\"")
                        .contains("class=\"corpo-cartao\" id=\"corpo-" + card + "\"");
            }
            assertThat(html).as("the card of the data has its new name").contains(">" + l.dataCard() + "</span>");
            assertThat(guide).as("what is kept in this browser is said once, in the card of the data")
                    .doesNotContain(l.storage());
            assertThat(html.substring(html.indexOf("id=\"corpo-dados\""))).contains(l.storage());
        }
    }

    /**
     * The script folds the cards on the first visit and keeps what the person did after that; the
     * links open the card they name; a run shown opens its card, a scenario shown opens its own. A
     * failure names the part of the behaviour that was dropped.
     */
    @Test
    void theCardsStartFoldedAndOpenWhenNeeded() throws IOException {
        String app = Files.readString(STATIC.resolve(Path.of("js", "app.js")), StandardCharsets.UTF_8);
        assertThat(app)
                .as("folded on the first visit, as left after that")
                .contains("setCard(card, savedCards ? savedCards[card.dataset.cartao] !== false : false, false)")
                .contains("localStorage.setItem(CARDS, JSON.stringify(state))")
                .as("the links of the guide").contains("openCard(link.dataset.abrirCartao, true)");
        assertThat(between(app, "function showRun(runId) {", "markSelected();"))
                .as("a run shown opens its card").contains("openCard('simulacoes')");
        assertThat(between(app, "function revealScenario(id, updateAddress) {", "const pane"))
                .as("a scenario shown opens its card").contains("openCard('cenarios')");
        String css = Files.readString(STATIC.resolve(Path.of("css", "app.css")), StandardCharsets.UTF_8);
        Matcher open = Pattern.compile("\\.recolher\\[aria-expanded=\"true\"]::before \\{([^}]*)}").matcher(css);
        assertThat(open.find()).as("the triangle of an open card turns down").isTrue();
        assertThat(open.group(1)).contains("rotate(90deg)");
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
