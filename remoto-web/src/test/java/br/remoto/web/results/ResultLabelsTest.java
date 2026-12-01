package br.remoto.web.results;

import org.junit.jupiter.api.Test;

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
}
