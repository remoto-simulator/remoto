package br.remoto.web.results;

import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The labels of the results screen in Portuguese (Phase 5, "bilingualism": the menu, the titles
 * and the axes came from the server in English whatever the language of the page).
 */
class ResultLabelsTest {

    private final ResultLabels.Labels pt = ResultLabels.labels(Locale.forLanguageTag("pt"));
    private final ResultLabels.Labels en = ResultLabels.labels(Locale.ENGLISH);

    /** Every name, title and axis of every graphic has its Portuguese text: none is left in English by omission. */
    @Test
    void everyGraphicHasItsNameTitleAndAxesInPortuguese() {
        List<Graphics.Graphic> all = new ArrayList<>(Graphics.BIOMECHANICAL);
        Graphics.NEURAL.values().forEach(all::addAll);
        for (Graphics.Graphic g : all) {
            for (String text : List.of(g.label(), g.title(), g.xLabel(), g.yLabel())) {
                assertThat(pt.translate(text)).as("Portuguese of \"%s\" (graphic %s)", text, g.code())
                        .isNotNull().isNotSameAs(text);
            }
        }
    }

    @Test
    void theVaryingPartsOfALabelAreTranslatedInTheirTurn() {
        assertThat(pt.translate("All MUs S")).as("a type of motor unit").isEqualTo("Todas as UMs S");
        assertThat(pt.translate("General for Soleus")).as("the muscle inside a preset name")
                .isEqualTo("Geral para Sóleo");
        assertThat(pt.translate("EMG - All MUs (SOL)")).as("a chart title, part by part, the muscle code kept")
                .isEqualTo("EMG - Todas as UMs (SOL)");
        assertThat(pt.translate("Muscle force - MU FR 12 (MG)")).as("a stored motor unit")
                .isEqualTo("Força do músculo - UM FR 12 (MG)");
        assertThat(pt.translate("Spike times - All MNs - at Soma")).as("a title with the spike point")
                .isEqualTo("Instantes dos disparos - Todos os MNs - no soma");
    }

    /** What is not listed stays as it is, rather than being guessed. */
    @Test
    void anUnknownLabelStaysInEnglishAndEnglishIsUntouched() {
        assertThat(pt.translate("CM_ext")).as("a tract name of the original model").isEqualTo("CM_ext");
        assertThat(en.translate("Muscle Velocity")).as("a page in English").isEqualTo("Muscle Velocity");
    }

    /**
     * The legend is translated with the title (it said "All MUs (SOL)" under a Portuguese title),
     * but the statistics lines keep the names the page draws them by; the page shows those in its
     * own language.
     */
    @Test
    void aViewHasItsSeriesInPortugueseExceptTheStatisticsLines() {
        double[] none = {};
        var view = new ResultViews.View("EMG - All MUs (SOL)", "Time [ms]", "EMG [mV]", "linha",
                List.of(new ResultViews.Series("All MUs (SOL)", none, none),
                        new ResultViews.Series("Mean", none, none), new ResultViews.Series("Mean + SD", none, none),
                        new ResultViews.Series("All MNs (SOL) at Terminal", none, none)),
                null, null, 0, null);
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        try {
            var pt = ResultLabels.localize(view);
            assertThat(pt.title()).isEqualTo("EMG - Todas as UMs (SOL)");
            assertThat(pt.series()).extracting(ResultViews.Series::label).as("the legend")
                    .containsExactly("Todas as UMs (SOL)", "Mean", "Mean + SD", "Todos os MNs (SOL) no terminal");
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }
    }

    /**
     * The interneurons by the names the editor gives them, the axis of the FFT, and the heads of a
     * table, which keeps its columns for the CSV (issue #72, S35 and S42; issue #73, G64 and G65).
     */
    @Test
    void interneuronsFftAndTablesAreInPortuguese() {
        assertThat(pt.translate("Interneurons of the extensors (SOL, MG and LG)"))
                .isEqualTo("Interneurônios dos extensores (SOL, MG e LG)");
        assertThat(pt.translate("Spike Times - All IaIns (extensors)"))
                .isEqualTo("Instantes dos disparos - Todos os IaIn (extensores)");
        assertThat(pt.translate("Frequency [Hz]")).isEqualTo("Frequência [Hz]");
        assertThat(pt.column("axon_threshold[mA]")).isEqualTo("limiar do axônio [mA]");
        assertThat(pt.column("interval_3_rate[Hz]")).isEqualTo("taxa do intervalo 3 [Hz]");
        assertThat(pt.column("something_else")).isEqualTo("something_else");

        var table = new ResultViews.View("Properties - Interneurons of the flexor (TA)", "", "", "tabela", List.of(),
                null, new ResultViews.Table(List.of("unit", "threshold[mV]"), List.of()), 0, null);
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        try {
            var shown = ResultLabels.localize(table);
            assertThat(shown.title()).isEqualTo("Propriedades - Interneurônios do flexor (TA)");
            assertThat(shown.table().labels()).containsExactly("unidade", "limiar [mV]");
            assertThat(shown.table().columns()).as("the names of the CSV").containsExactly("unit", "threshold[mV]");
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }
    }

    /** The line under a histogram, in the language and the number format of the page (issue #72, S32). */
    @Test
    void theHistogramSummaryFollowsTheLanguage() {
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        try {
            assertThat(br.remoto.web.i18n.Messages.msg("results.histogram.summary", 1234, 20, "1,000"))
                    .isEqualTo("1.234 intervalos em 20 classes de 1,000 ms");
            assertThat(br.remoto.web.i18n.Messages.msg("results.histogram.summary", 1, 20, "1,000"))
                    .isEqualTo("1 intervalo em 20 classes de 1,000 ms");
            LocaleContextHolder.setLocale(Locale.ENGLISH);
            assertThat(br.remoto.web.i18n.Messages.msg("results.histogram.summary", 1234, 20, "1.000"))
                    .isEqualTo("1,234 intervals in 20 bins of 1.000 ms");
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }
    }
}
