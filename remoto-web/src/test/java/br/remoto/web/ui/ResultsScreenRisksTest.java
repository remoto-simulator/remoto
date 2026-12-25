package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Interface risks 13, 14 and 17: subplots that did not share time nor say which one the downloads
 * take, answers drawn out of order, and a panel left showing a run that no longer exists.
 *
 * <p>All three live in the browser, and there is no JavaScript engine in this build, so this test
 * guards the source of results.js and app.js against the fixes being dropped. It is a net against
 * removal, not a proof of the behaviour. The behaviour was checked once in a browser, on a server
 * started from this tree (30/11/2026): see the commit that added this test.
 */
class ResultsScreenRisksTest {

    private static final Path STATIC = Path.of("src", "main", "resources", "static", "js");

    private static String read(String file) throws IOException {
        return Files.readString(STATIC.resolve(file), StandardCharsets.UTF_8);
    }

    /**
     * results.js tells the subplots against time by the unit of the x axis, because the label comes
     * in the language of the page: an x axis in ms that is not a histogram. A failure means a graphic
     * against time no longer has its x axis in ms (in English or in the Portuguese labels), or a
     * graphic against something else now has one, and would share the time axis by mistake.
     */
    @Test
    void theSharedAxisIsToldByItsUnit() throws Exception {
        assertThat(read("results.js"))
                .contains("return view.kind !== 'histograma' && /\\[ms\\]\\s*$/.test(view.xLabel || '');")
                .contains("slot.timeAxis = againstTime(first);");
        var field = br.remoto.web.results.Graphics.class.getDeclaredField("TIME");
        field.setAccessible(true);
        String time = (String) field.get(null);
        java.util.List<br.remoto.web.results.Graphics.Graphic> all = new java.util.ArrayList<>(
                br.remoto.web.results.Graphics.BIOMECHANICAL);
        br.remoto.web.results.Graphics.NEURAL.values().forEach(all::addAll);
        assertThat(all).isNotEmpty();
        for (var g : all) {
            boolean ms = g.xLabel().matches(".*\\[ms\\]\\s*$") && g.kind() != br.remoto.web.results.Graphics.Kind.HISTOGRAM;
            assertThat(ms).as("%s, x axis \"%s\"", g.code(), g.xLabel()).isEqualTo(time.equals(g.xLabel()));
        }
        java.util.Properties pt = new java.util.Properties();
        try (var in = Files.newBufferedReader(Path.of("src", "main", "resources", "result-labels_pt.properties"),
                StandardCharsets.UTF_8)) {
            pt.load(in);
        }
        assertThat(pt.getProperty(time, time)).as("the time axis in Portuguese keeps its unit").endsWith("[ms]");
    }

    /**
     * Interface risk 13. A failure means the subplots against time no longer share the range, the
     * cursor or the zoom, or the current subplot is no longer marked and named on the downloads.
     */
    @Test
    void subplotsShareTimeAndSayWhichOneTheDownloadsTake() throws IOException {
        String results = read("results.js");
        assertThat(results)
                .as("the cursor moves in every subplot against time")
                .contains("opts.cursor.sync = { key: SYNC_KEY, scales: ['x', null] };")
                .as("the zoom is of the time only: a slanted drag took the curve out of view (asked by the user, 25/12/2026)")
                .contains("opts.cursor.drag = { x: true, y: false, dist: 5 };")
                .as("a zoom in one is the zoom of all")
                .contains("if (key === 'x') followZoom(slot, u);")
                .as("they share the range of time, the union of their data")
                .contains("if (range) for (const s of group) s.chart.setScale('x', { min: range[0], max: range[1] });")
                .as("on one vertical: the same width for the y axis and for the whole subplot")
                .contains("opts.axes[1].size = Math.round(size(v, 'fontSize', 12) * 6.5);")
                .contains("if (s.chart && s.chart.width !== width) s.chart.setSize({ width, height: s.chart.height });")
                .as("the helper that picks a subplot does not shadow the one that builds a menu")
                .contains("function selectSubplot(i) {")
                .containsOnlyOnce("function select(")
                .as("the current subplot is marked")
                .contains("s.div.classList.toggle('atual', on);")
                .as("and named on the download buttons")
                .contains("T('r.csv.of', state.current + 1)")
                .contains("T('r.png.of', state.current + 1)")
                .as("the downloads take what is drawn in the current subplot, never the menus")
                .contains("if (!slot || !slot.params) { nothingToDownload(); return; }")
                .doesNotContain("slot && slot.params ? slot.params : query(v)");
    }

    /**
     * The charts follow the width of the panel (issue #72, S12): uPlot draws at the width it is
     * given, and a window made narrower or wider kept the width of the last Plot. A failure means
     * the width of the box of the subplots is no longer watched, or the watcher outlives its panel.
     */
    @Test
    void theChartsFollowTheWidthOfThePanel() throws IOException {
        assertThat(read("results.js"))
                .contains("new ResizeObserver(")
                .contains("resizeWatcher.observe(root.querySelector('[data-r=\"graficos\"]'));")
                .contains("resizeFrame = requestAnimationFrame(() => { resizeFrame = 0; resizeCharts(); });")
                .contains("if (resizeWatcher) resizeWatcher.disconnect();");
    }

    /**
     * A box of options of the results (the EMG, the units) fits a phone of 375 px (issue #72, S13):
     * a fieldset is as wide as its widest content unless told otherwise. Checked in a browser at
     * 375 px; this guards the rules.
     */
    @Test
    void theBoxesOfOptionsFitAPhone() throws IOException {
        String css = Files.readString(STATIC.resolveSibling("css").resolve("app.css"), StandardCharsets.UTF_8);
        assertThat(css)
                .contains("display: flex; flex-wrap: wrap; gap: 8px 12px; align-items: flex-end; min-width: 0;")
                .contains(".opcoes-resultado .campo-resultado { min-width: 0; max-width: 100%; }")
                .contains(".opcoes-resultado select { max-width: 100%; }");
    }

    /**
     * Asked by the user (25/12/2026): the legend of a chart looked like a check box and was not one,
     * its value under the cursor never came, and a click on it took the only curve away. A failure
     * means the legend of uPlot is back, a chart of one curve has a box to clear, or the values are
     * no longer read where the cursor is.
     */
    @Test
    void theLegendReadsTheCurveAndHasBoxesOnlyForSeveral() throws IOException {
        assertThat(read("results.js"))
                .as("the legend of the page, not the one of uPlot").contains("legend: { show: false },")
                .as("a box only where there is another curve to look at").contains("const several = curves.length > 1;")
                .contains("const box = several ? el('input', { type: 'checkbox', checked: true,")
                .as("the point under the cursor, in charts where each curve has its own x")
                .contains("cursor: { dataIdx: (u, i) => (curves[i - 1].constant ? null : pointUnder(u, curves[i - 1])) },")
                .contains("setCursor: [(u) => legend.read(u)]")
                .as("a curve hidden on the page is not in the legend of the PNG")
                .contains("(slot.legend || []).filter((c) => slot.chart.series[c.index].show)");
        assertThat(Files.readString(STATIC.resolveSibling("css").resolve("app.css"), StandardCharsets.UTF_8))
                .as("on paper, the name and the stroke of each curve, without the boxes and the reading")
                .contains(".imprimindo :is(.leitura-grafico, .valor-curva, .nome-curva input, .curva-legenda.escondida) { display: none; }");
    }

    /**
     * Interface risk 14. A failure means a request no longer cancels the one before it on the same
     * subplot, or an answer that is no longer the last one asked for is drawn again.
     */
    @Test
    void onlyTheLastAnswerAskedForIsDrawn() throws IOException {
        String results = read("results.js");
        assertThat(results)
                .contains("if (slot.controller) slot.controller.abort();")
                .contains("return state === ticket.state && state.subplots.includes(slot) && slot.gen === ticket.n;")
                .contains("if (view.aborted || !holds(slot, ticket)) return;")
                .contains("if (view.aborted || !holdsTable(ticket)) return;")
                .contains("if (ticket !== showing) return null;");
        String app = read("app.js");
        int load = app.indexOf("async function loadResults(runId) {");
        assertThat(load).isPositive();
        assertThat(app.substring(load))
                .as("a run opened while this one loaded keeps the panel")
                .contains("if (current !== runId) return;");
    }

    /**
     * Interface risk 17. A failure means a run deleted while open leaves its graphics on the panel,
     * or a run that no longer exists is reported as a lost connection again.
     */
    @Test
    void aRunThatNoLongerExistsSaysSo() throws IOException {
        String app = read("app.js");
        assertThat(app)
                .as("the panel is cleared and says the run is gone")
                .contains("function gone(runId) {")
                .contains("box.textContent = T('run.gone');")
                .as("after the list is drawn again, the open run is looked for in it")
                .contains("checkOpenRun();")
                .as("opening a deleted run says it is gone, not that the connection was lost")
                .contains("if (r.status === 404) { gone(runId); return null; }")
                .contains("send(`${API}/runs/${runId}`).then((r) => { if (r.status === 404) gone(runId); else lost(); }).catch(lost);");
    }
}
