package br.remoto.web.editor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every field of the editor says what it is, in both languages (issue #265): a new one needs its text in
 * {@code parameter-help_en.properties} and {@code parameter-help_pt.properties}, by the id of its row on the page
 * of the equations.
 */
class ParameterHelpTest {

    @AfterEach
    void language() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void everyFieldOfTheEditorHasItsText() throws IOException {
        Set<String> fields = new TreeSet<>(EquationsTable.of(Locale.ENGLISH).keySet());
        fields.addAll(ParameterHelp.SEEDS);
        for (String language : new String[]{"en", "pt"}) {
            Set<String> missing = new TreeSet<>(fields);
            missing.removeAll(ParameterHelp.of(language).keySet());
            assertThat(missing).as("fields without a text in parameter-help_%s.properties", language).isEmpty();
        }
    }

    @Test
    void theTwoLanguagesHaveTheSameShortTexts() {
        Map<String, String> en = ParameterHelp.of("en");
        Map<String, String> pt = ParameterHelp.of("pt");
        assertThat(pt.keySet()).isEqualTo(en.keySet());
        en.forEach((key, text) -> {
            assertThat(text).as(key).isNotBlank().endsWith(".").hasSizeLessThan(260);
            assertThat(pt.get(key)).as(key).isNotBlank().endsWith(".").hasSizeLessThan(260).isNotEqualTo(text);
        });
    }

    @Test
    void aCodeHasItsTextWithOrWithoutTheTypeOfTheNeuron() {
        assertThat(ParameterHelp.code("gKQ-S")).isEqualTo("code-gKQ");
        assertThat(ParameterHelp.code("gNaM-RC")).isEqualTo("code-gNaM");
        assertThat(ParameterHelp.code("FR")).isEqualTo("code-FR");
        assertThat(ParameterHelp.code("RC — Renshaw cell")).isEqualTo("code-RC");
        assertThat(ParameterHelp.code("Quantity")).isNull();
        assertThat(ParameterHelp.code("TR CM-IN RC")).isNull();
        assertThat(ParameterHelp.code(null)).isNull();
    }
}
