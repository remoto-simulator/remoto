package br.remoto.web.api;

import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.results.ResultViews;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The statistics of each unit as the screen and the API ask for them (issue #22): the window, the
 * longest interval and the reference, what is refused, and what the CSV says of them.
 */
class UnitStatisticsParamsTest {

    private static ResultsController.ViewParams params(Double from, Double to, Double maxIsi, String reference) {
        return new ResultsController.ViewParams("neural", "mns", "SOL", "todos", "unitCv2", "", null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, from, to, maxIsi, reference);
    }

    @Test
    void nothingAskedIsTheWholeSimulationWithoutReference() {
        assertThat(params(null, null, null, null).options().units()).isEqualTo(ResultViews.UnitWindow.WHOLE);
        assertThat(params(null, null, null, "  ").options().units().reference()).isNull();
    }

    @Test
    void theReferenceIsAListOfNumbers() {
        ResultViews.UnitWindow w = params(2000.0, 5000.0, 300.0, "0.11, 0.13 0.2\n1e-1").options().units();

        assertThat(w.from()).isEqualTo(2000);
        assertThat(w.to()).isEqualTo(5000);
        assertThat(w.maxIsiMs()).isEqualTo(300);
        assertThat(w.reference()).containsExactly(0.11, 0.13, 0.2, 0.1);
    }

    @Test
    void whatIsNotAWindowAnIntervalOrANumberIsRefused() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThatThrownBy(() -> params(5000.0, 2000.0, null, null).options())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ends before it starts");
        assertThatThrownBy(() -> params(null, null, 0.0, null).options())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("above 0 ms");
        assertThatThrownBy(() -> params(null, null, null, "0.1,abc,0.3").options())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("abc");
        assertThatThrownBy(() -> params(null, null, null, "8,5;9,2").options())
                .as("decimal commas are not read as four other values").isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("5;9");
        assertThatThrownBy(() -> params(null, null, null, "0.1,NaN").options())
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("NaN");
    }

    @Test
    void theFileSaysTheWindowThePauseRuleAndTheReference() {
        RunManifest manifest = new RunManifest("run-0001", "area-1", "remoto-17-default-soleus-contraction",
                "Default soleus contraction", "abc123", 4242, "remoto-legacy-2b5-rng1-syn1", RunStatus.DONE,
                Instant.parse("2026-12-06T10:00:00Z"), Instant.parse("2026-12-06T10:00:01Z"),
                Instant.parse("2026-12-06T10:00:42Z"), null, false);

        String block = ResultsController.proveniencia(manifest, params(2000.0, null, 300.0, "0.1,0.2,0.3").options());
        assertThat(block).as("which units are in the file depends on these, and only the block tells two files apart")
                .contains("# unit window: (2000.0 ms, end]")
                .contains("# longest interval: 300.0 ms")
                .contains("# reference: 3 values")
                .contains("3 interspike intervals or more");
        assertThat(block.lines()).as("every line of the block is a comment").allMatch(l -> l.startsWith("#"));

        String whole = ResultsController.proveniencia(manifest, params(null, null, null, null).options());
        assertThat(whole).contains("# unit window: (start, end]").contains("# longest interval: no limit")
                .doesNotContain("# reference:");

        ResultViews.Options force = new ResultViews.Options("biomechanical", "", "SOL", "todos", "muscleForce", null,
                null, ResultViews.DEFAULT_FC_LOW, ResultViews.DEFAULT_FC_HIGH, true, true, 1, null, 0, false,
                null, null, null, null, null, null, null, null, 0);
        assertThat(ResultsController.proveniencia(manifest, force)).as("another graphic says nothing of units")
                .doesNotContain("unit window");
    }

    @Test
    void theNumbersOfTheMessageGoIntoTheFileAsComments() {
        Map<String, Double> numbers = new LinkedHashMap<>();
        numbers.put("units", 331.0);
        numbers.put("measured", 320.0);
        numbers.put("median", 12.9565);
        numbers.put("coverage", 83.4832);
        ResultViews.View v = new ResultViews.View("ISI CV per unit - All MNs", "Index", "ISI CV", "pontos",
                List.of(new ResultViews.Series("All MNs", new double[] {1, 2}, new double[] {0.1, 0.2})), null, null,
                2, "message", numbers);

        List<String> lines = ResultsController.csv(v).lines().toList();
        assertThat(lines).startsWith("# units: 331", "# measured: 320", "# median: 12.9565", "# coverage: 83.4832");
        assertThat(lines.stream().filter(l -> !l.startsWith("#")).findFirst())
                .as("the header of the columns is still the first line that is not a comment")
                .hasValue("Index,All MNs - ISI CV");
    }
}
