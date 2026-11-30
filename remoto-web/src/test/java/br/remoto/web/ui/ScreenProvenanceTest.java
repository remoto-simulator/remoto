package br.remoto.web.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Interface risk 5, the screen half: the provenance of a run must leave the screen with it.
 *
 * <p>Seed, engine version and the scenario SHA-256 are in the manifest, and since {@code 9f240be}
 * in the CSV. The results panel showed only the run id, and the PNG was always {@code chart.png}
 * with nothing but the plot area: a figure saved from the page could not be traced back to the run
 * that produced it, and two figures of two runs overwrote each other in the downloads folder.
 *
 * <p>Both behaviours run in the browser and there is no JavaScript engine in this build, so this
 * test guards the sources against the provenance being dropped in a rewrite: it is a net against
 * removal, not a proof that the canvas is drawn right (that was checked by hand in the browser).
 */
class ScreenProvenanceTest {

    private static final Path STATIC = Path.of("src", "main", "resources", "static", "js");
    private static final Path TEMPLATES = Path.of("src", "main", "resources", "templates");

    private static String read(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    /** A failure means the results panel no longer shows how to reproduce the run. */
    @Test
    void thePanelShowsSeedEngineAndScenarioSha() throws IOException {
        assertThat(read(TEMPLATES.resolve("index.html")))
                .as("the panel needs a place for the provenance, filled by app.js")
                .contains("data-campo=\"proveniencia\"");
        String app = read(STATIC.resolve("app.js"));
        assertThat(app)
                .as("app.js must fill the panel from the RunManifest it already fetches")
                .contains("showProvenance(run.run)")
                .contains("m.seed")
                .contains("m.engineVersion")
                .contains("m.scenarioSha256");
        assertThat(app)
                .as("and hand the manifest to the results page, which stamps it on the PNG")
                .contains("ReMotoResults.show(runId, field('resultados'), run.run)");
    }

    /**
     * A failure means the exported figure is again anonymous: named {@code chart.png}, or without
     * the run, seed and engine drawn on it.
     */
    @Test
    void thePngIsNamedAfterTheRunAndCarriesItsProvenance() throws IOException {
        String results = read(STATIC.resolve("results.js"));
        assertThat(results)
                .as("every figure was called chart.png, and the second download overwrote the first")
                .doesNotContain("download: 'chart.png'")
                .contains("`${graphic.replace(/[^A-Za-z0-9_-]/g, '_')}-${runId}.png`");
        assertThat(results)
                .as("the image itself must carry run, seed and engine: a file name is lost on the first rename")
                .contains("ReMoto run ${state.runId}")
                .contains("seed ${m.seed")
                .contains("engine ${m.engineVersion")
                .contains("write(provenanceLine()");
    }
}
