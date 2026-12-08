package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "My simulations" fits its panel. In the sidebar (360 to 440 px) the list was a table of five
 * columns wider than the panel: the buttons of each run were cut at its right edge, or hid behind
 * a horizontal scroll, and the name broke in four or five lines (30/11/2026, from a print of the
 * user). Now the list measures its own width and, below the width of the table, each run is a card:
 * the name and its buttons on one line, the status, the date and the time below, wrapping.
 *
 * <p>The layout is drawn by the browser and there is no browser in this build, so this test guards
 * the template and the style sheet against the fix being dropped. It is a net against removal, not
 * a proof. The behaviour was checked once in a browser, on a server started from this tree: no
 * button outside the panel, no horizontal scroll in the list and every button under its own click,
 * at 320, 375, 460, 610, 690, 700, 1280 and 1920 px, in English and in Portuguese, also with a name
 * of 90 characters without a space (see the commit that added this test).
 */
class RunListFitsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path APP_CSS = RESOURCES.resolve(Path.of("static", "css", "app.css"));
    private static final Path FRAGMENTS = RESOURCES.resolve(Path.of("templates", "fragments.html"));

    /**
     * The list is never a scroll of its own. A failure means it went back into the wrapper that
     * scrolls wide tables sideways, where the buttons of a run were out of sight.
     */
    @Test
    void theListDoesNotScrollSideways() throws IOException {
        String runs = runsFragment();
        assertThat(runs).as("the list is measured as a container").contains("class=\"lista-execucoes\"")
                .as("and not scrolled sideways").doesNotContain("tabela-rolavel");
        String css = read(APP_CSS);
        assertThat(rule(css, ".lista-execucoes")).as("the list is a container by its width, named for its query")
                .contains("container: execucoes / inline-size;");
        assertThat(rule(css, ".nome-execucao")).as("a long name without spaces breaks instead of widening the list")
                .contains("overflow-wrap: anywhere;");
        assertThat(rule(css, ".tabela-simulacoes .acoes"))
                .as("the buttons side by side: one above the other made every row three buttons tall")
                .doesNotContain("flex-direction: column")
                .contains("flex-wrap: nowrap;");
    }

    /**
     * Below the width of the table each run is a card that wraps. A failure means the cards are gone,
     * or no longer wrap, or the sidebar is now wider than the width where the table comes back (the
     * table did not fit in the sidebar: status, date, time and buttons alone take some 370 px).
     */
    @Test
    void belowTheWidthOfTheTableEachRunIsACardThatWraps() throws IOException {
        String css = read(APP_CSS);
        Matcher query = Pattern.compile("@container execucoes \\(width < ([\\d.]+)rem\\) \\{").matcher(css);
        assertThat(query.find()).as("app.css has the query of the list by its own width").isTrue();
        double breakPx = Double.parseDouble(query.group(1)) * 16;
        String cards = block(css, query.start());

        Matcher sidebar = Pattern.compile("grid-template-columns: minmax\\((\\d+)px, (\\d+)px\\)")
                .matcher(rule(css, ".area"));
        assertThat(sidebar.find()).as("the sidebar of the page has a width between two limits").isTrue();
        assertThat(Integer.parseInt(sidebar.group(2))).as("in the sidebar, at its widest, the list is cards")
                .isLessThan((int) breakPx);
        assertThat(breakPx).as("the table comes back only where status, date, time, buttons and a name fit")
                .isGreaterThanOrEqualTo(560);

        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao"))
                .as("a run is a line that wraps").contains("display: flex;").contains("flex-wrap: wrap;");
        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao > .nome-execucao"))
                .as("the parts of the name cell join the line of the card").contains("display: contents;");
        assertThat(rule(cards, ".tabela-simulacoes .nome-execucao > .nome"))
                .as("the name has a line of its own").contains("flex-basis: 100%;");
        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao > td.tempo-execucao"))
                .as("the run time takes what the buttons leave, on their line, but never less than its words:"
                        + " with the button that opens the run, the time shrank under the buttons")
                .contains("flex: 1 0 auto;").doesNotContain("min-width: 0;");
        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao > .celula-acoes"))
                .as("when they do not fit beside the time, the buttons go to a line of their own, on the right")
                .contains("margin-left: auto;");
        // four icons and "Executado em 2 min 05 s" broke the line of a card in the sidebar (04/12/2026,
        // from a print of the user): the icons close together and a little narrower on a card
        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao .acoes"))
                .as("on a card the icons have no gap between them").contains("gap: 0;");
        assertThat(rule(cards, ".tabela-simulacoes .linha-execucao .icone"))
                .as("and are 28 px wide, not 30").contains("width: 28px;");
        assertThat(rule(cards, ".tabela-simulacoes .nome-execucao > .duracao-simulada"))
                .as("the simulated time has a line of its own, the last").contains("flex-basis: 100%;");
        // the list filtered to the runs of one scenario hides the others with the attribute, which the
        // display of a card would undo (06/12/2026); the ids of the run and of its scenario left the
        // card for the provenance of the results
        assertThat(rule(read(APP_CSS), ".linha-execucao[hidden]"))
                .as("a run hidden by the filter stays hidden on a card").contains("display: none !important;");
        assertThat(rule(cards, ".tabela-simulacoes thead"))
                .as("the heads of the columns are hidden from the eye, not from a screen reader")
                .contains("position: absolute;").doesNotContain("display: none");
        assertThat(rule(cards, ".tabela-simulacoes .tempo-execucao::before"))
                .as("without the heads, the time says what it is, and the reader is not told twice")
                .contains("content: attr(data-rotulo) \" \" / \"\";");
    }

    /**
     * Every button of a run has a name for a screen reader, in each language, and the table stays a
     * table for it when the CSS lays the rows out as cards. A failure names the control without a
     * name, the message missing, or the element that lost its role.
     */
    @Test
    void everyButtonHasANameAndTheTableKeepsItsRoles() throws IOException {
        String runs = runsFragment();
        Matcher control = Pattern.compile("<(button|a)\\b[^>]*>").matcher(runs);
        int controls = 0;
        while (control.find()) {
            controls++;
            assertThat(control.group()).as("a control of a run is named").contains("th:aria-label=\"");
        }
        // the links of the codes of the scenario left the row on 06/12/2026: its results have "Mostrar o
        // cenário" and the editing, and its card the last runs
        assertThat(controls).as("open, keep, export and delete (or cancel)").isEqualTo(4);
        for (String file : List.of("messages.properties", "messages_pt.properties")) {
            Properties texts = new Properties();
            try (Reader in = Files.newBufferedReader(RESOURCES.resolve(file), StandardCharsets.UTF_8)) {
                texts.load(in);
            }
            for (String key : List.of("runs.open.done", "runs.open.active", "runs.open.failed", "runs.open.other",
                    "runs.pin", "runs.export", "runs.delete", "runs.cancel", "runs.col.time", "runs.card.time")) {
                assertThat(texts.getProperty(key, "")).as("%s in %s", key, file).isNotBlank();
            }
        }
        assertThat(runs)
                .contains("<table class=\"tabela tabela-simulacoes\" role=\"table\">")
                .contains("<thead role=\"rowgroup\">")
                .contains("<tbody role=\"rowgroup\">")
                .contains("class=\"linha-execucao\" role=\"row\"")
                .contains("th:attr=\"data-rotulo=#{runs.card.time}\"");
        assertThat(count(runs, "<th ")).as("every head of a column keeps its role")
                .isEqualTo(count(runs, "role=\"columnheader\""));
        assertThat(count(runs, "<td ")).as("every cell keeps its role").isEqualTo(count(runs, "role=\"cell\""));
    }

    /**
     * When a run was created: the date with the year on one line and the hour below, each language
     * in its own way, and the column of how long it took is "Tempo de execução" / "Run time" (asked
     * by the user, 30/11/2026); on a card, where the label goes before the time on the line of the
     * buttons, the shorter "Executado em" / "Ran in" (asked by the user, 04/12/2026, so that the line
     * does not break). Not "Duração": in ReMoto the duration is the simulated time (the
     * editor's "Duration and Time Step", {@code --duration-ms}), and a run of 300 simulated seconds
     * that took 4 s would read as 4 s simulated. The server writes both lines and app.js writes them
     * again in the hour of the viewer, so both are checked. A failure names the place that went
     * back to one line, lost the year, or the name of the column.
     */
    @Test
    void theDateTakesTwoLinesAndTheColumnIsTheRunTime() throws IOException {
        String runs = runsFragment();
        assertThat(runs).as("the server writes the date and the hour apart")
                .contains("class=\"data\" th:text=\"${r.createdDate}\">")
                .contains("class=\"hora\" th:text=\"${r.createdTime}\">");
        assertThat(rule(read(APP_CSS), ".tabela-simulacoes .hora-local > span"))
                .as("one above the other").contains("display: block;");
        String app = read(RESOURCES.resolve(Path.of("static", "js", "app.js")));
        assertThat(app).as("the hour of the viewer, in the same two lines, with the year, in the way of the language")
                .contains("const day = { day: 'numeric', month: 'numeric', year: 'numeric' };")
                .contains("const hour = { hour: clock12 ? 'numeric' : '2-digit', minute: '2-digit', second: '2-digit' };")
                .contains("el.replaceChildren(part('data', date.toLocaleDateString(lang, day)), ' ',")
                .contains("part('hora', date.toLocaleTimeString(lang, hour)));");
        // English in the English way (11/30/2026, 10:52:07 PM), Portuguese in the Portuguese way
        record Expected(String file, String date, String hour, String duration, String card) { }
        for (var e : List.of(new Expected("messages.properties", "M/d/yyyy", "h:mm:ss a", "Run time", "Ran in"),
                new Expected("messages_pt.properties", "dd/MM/yyyy", "HH:mm:ss", "Tempo de execução", "Executado em"))) {
            Properties texts = new Properties();
            try (Reader in = Files.newBufferedReader(RESOURCES.resolve(e.file()), StandardCharsets.UTF_8)) {
                texts.load(in);
            }
            assertThat(texts.getProperty("runs.created.date.pattern")).as("the date in %s", e.file()).isEqualTo(e.date());
            assertThat(texts.getProperty("runs.created.time.pattern")).as("the hour in %s", e.file()).isEqualTo(e.hour());
            assertThat(texts.getProperty("runs.col.time")).as("the column in %s", e.file()).isEqualTo(e.duration());
            assertThat(texts.getProperty("runs.card.time")).as("the label on a card in %s", e.file()).isEqualTo(e.card());
        }
    }

    /**
     * Under the name of each run, how much time it simulates, written by the same fragment as the
     * card of a scenario ("6,0 s simulados"; asked by the user, 01/12/2026). On its own line and in the
     * weight of the text, not of the name. A failure names the part that was dropped.
     */
    @Test
    void underTheNameTheSimulatedTimeAsOnTheCardOfAScenario() throws IOException {
        String runs = runsFragment();
        assertThat(runs).as("in the cell of the name, when the configuration of the run could be read")
                .contains("<span th:if=\"${r.durationMs != null}\" class=\"meta duracao-simulada\"")
                .contains("th:insert=\"~{fragments :: duracao(${r.durationMs})}\"");
        assertThat(rule(read(APP_CSS), ".nome-execucao .duracao-simulada"))
                .as("on its own line, not bold as the name").contains("display: block;").contains("font-weight: 400;");
    }

    /**
     * Each run has a button that opens it: the whole row did, but nothing on it showed that (asked by
     * the user, 04/12/2026). An eye, like the icons beside it: in words ("Ver resultados") it broke
     * the line of the card, from a print of the user. Its tooltip and its name follow the state: the
     * results of a finished run, the progress of one that runs, the reason of one that failed. The
     * page opens the run from the button as from the row, while the other buttons of the row still
     * do only their own thing. A failure names the part that was dropped.
     *
     * <p>Checked once in a browser, on a server started from this tree: the eye opens the run, and it
     * sits on the line of the run time, in the sidebar (1024 px), in the table (768 and 860 px) and on
     * a phone (375 px), with no horizontal scroll; "Acompanhar" on a run that was running and "Ver
     * resultados" when it ended.
     */
    @Test
    void eachRunHasAButtonThatSaysWhatAClickGives() throws IOException {
        String runs = runsFragment();
        Matcher open = Pattern.compile("<button[^>]*data-abrir-execucao[^>]*>").matcher(runs);
        assertThat(open.find()).as("the list has the button that opens the run").isTrue();
        assertThat(open.group()).as("an icon, as wide as the others, not words that break the line of a card")
                .contains("class=\"secundario icone abrir-execucao\"").doesNotContain("th:text")
                .as("its tooltip by the state of the run")
                .contains("#{runs.open.done}").contains("#{runs.open.active}")
                .contains("#{runs.open.failed}").contains("#{runs.open.other}").contains("th:title=\"${label}\"")
                .as("and, for a screen reader, which run it opens").contains("th:aria-label=\"|${label}: ${r.scenarioName}|\"");
        String app = read(RESOURCES.resolve(Path.of("static", "js", "app.js")));
        int handler = app.indexOf("if (event.target.closest('[data-abrir-execucao]')) showRun(row.dataset.runId);");
        assertThat(handler).as("app.js opens the run from the button").isNotNegative();
        assertThat(app.indexOf("else if (!event.target.closest('a, button, form, input, label')) showRun(row.dataset.runId);"))
                .as("before it leaves the other buttons of the row alone").isGreaterThan(handler);
    }

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    /**
     * The list is drawn again every 4 s, and htmx gives the focus back after a swap only to an element
     * with the id of the one that had it: the row and each of its controls have an id made of the run
     * (issue #72, S40). A failure names the control without one.
     */
    @Test
    void theKeyboardKeepsItsPlaceWhenTheListIsDrawnAgain() throws IOException {
        String runs = runsFragment();
        assertThat(runs).contains("th:id=\"|execucao-${r.runId}|\"");
        Matcher control = Pattern.compile("<(button|a) [^>]*>").matcher(runs);
        while (control.find()) {
            assertThat(control.group()).as("a control of a run keeps its id").containsPattern(
                    "th:id=\"[|]execucao-[$][{]r[.]runId[}]-[a-z]+[|]\"");
        }
    }

    /** The fragment of the list of runs, as written in fragments.html. */
    private static String runsFragment() throws IOException {
        String html = read(FRAGMENTS);
        int at = html.indexOf("th:fragment=\"runs\"");
        assertThat(at).as("fragments.html has the list of runs").isNotNegative();
        return html.substring(at, html.indexOf("</th:block>", at));
    }

    /** The body of the first rule whose selector, at the start of a line, is exactly {@code selector}. */
    private static String rule(String css, String selector) {
        Matcher m = Pattern.compile("(?m)^\\s*" + Pattern.quote(selector) + "\\s*\\{").matcher(css);
        assertThat(m.find()).as("app.css has the rule %s", selector).isTrue();
        return css.substring(m.end(), css.indexOf('}', m.end()));
    }

    /** The text of the block that opens at {@code from}, up to its matching brace. */
    private static String block(String css, int from) {
        int open = css.indexOf('{', from);
        int depth = 0;
        for (int i = open; i < css.length(); i++) {
            if (css.charAt(i) == '{') depth++;
            if (css.charAt(i) == '}' && --depth == 0) return css.substring(open + 1, i);
        }
        throw new AssertionError("the block at " + from + " does not close");
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
