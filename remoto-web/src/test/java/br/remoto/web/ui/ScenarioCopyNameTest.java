package br.remoto.web.ui;

import br.remoto.web.api.ScenarioFiles;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Como a página reconhece as cópias que o usuário já tem de um cenário público, para perguntar
 * antes de criar mais uma igual. O cenário guardado não registra de onde veio: o que há é o nome,
 * que a cópia herda, com a data e a hora quando é mais de uma.
 */
class ScenarioCopyNameTest {

    @Test
    void oNomeDaCopiaEoDoCenarioComADataEaHora() {
        assertThat(PageController.copyName("Full model", LocalDateTime.of(2026, 11, 27, 9, 45)))
                .isEqualTo("Full model 2026-11-27-09-45");
    }

    @Test
    void aCopiaEoMesmoNomeOuEleComADataEaHora() {
        assertThat(PageController.isCopyName("Full model", "Full model")).isTrue();
        assertThat(PageController.isCopyName("Full model", "Full model 2026-11-27-09-45")).isTrue();
        assertThat(PageController.isCopyName("Full model",
                PageController.copyName("Full model", LocalDateTime.of(2026, 1, 2, 3, 4)))).isTrue();
    }

    /**
     * Duas cópias do mesmo minuto ficavam com o mesmo nome (issue #72, detalhes): a segunda ganha
     * " (2)", a terceira " (3)", e continuam cópias do cenário.
     */
    @Test
    void aSegundaCopiaDoMesmoMinutoGanhaUmNumero() {
        String name = PageController.copyName("Full model", LocalDateTime.of(2026, 12, 8, 10, 0));
        assertThat(ScenarioFiles.uniqueName(name, java.util.Set.of("Full model"))).isEqualTo(name);
        assertThat(ScenarioFiles.uniqueName(name, java.util.Set.of("Full model", name)))
                .isEqualTo("Full model 2026-12-08-10-00 (2)");
        assertThat(ScenarioFiles.uniqueName(name, java.util.Set.of(name, name + " (2)")))
                .isEqualTo("Full model 2026-12-08-10-00 (3)");
        assertThat(PageController.isCopyName("Full model", "Full model 2026-12-08-10-00 (2)")).isTrue();
        assertThat(PageController.isCopyName("Full model", "Full model 2026-12-08-10-00 (x)")).isFalse();
    }

    /**
     * Importar de novo o mesmo arquivo trazia um segundo cenário com o mesmo nome (issue #72,
     * detalhes): ele entra com " (2)", e o de um cenário público continua reconhecido como cópia.
     */
    @Test
    void oCenarioImportadoDeNovoGanhaUmNumero() {
        assertThat(ScenarioFiles.uniqueName("Full model", java.util.Set.of("Full model"))).isEqualTo("Full model (2)");
        assertThat(ScenarioFiles.uniqueName(null, java.util.Set.of("Full model"))).isNull();
        assertThat(PageController.isCopyName("Full model", "Full model (2)")).isTrue();
        assertThat(PageController.isCopyName("Full model", "Full model ()")).isFalse();
    }

    /**
     * "Position Task" é o começo do nome de outros três cenários públicos. O sufixo é conferido
     * pelo formato da data, e não por qualquer texto depois do nome.
     */
    @Test
    void outroCenarioQueComecaComOMesmoNomeNaoEcopia() {
        assertThat(PageController.isCopyName("Position Task", "Position Task - Ib")).isFalse();
        assertThat(PageController.isCopyName("Position Task", "Position Task - IIa no Ia")).isFalse();
        assertThat(PageController.isCopyName("Position Task", "Position Task 2026-11")).isFalse();
    }

    @Test
    void cenarioRenomeadoDeixaDeSerReconhecido() {
        assertThat(PageController.isCopyName("Full model", "Meu teste")).isFalse();
        assertThat(PageController.isCopyName("Full model", "full model")).isFalse();
    }

    /**
     * Os títulos perderam o prefixo da origem (01/12/2026: "projectFR - ", "ReMoto_AIDP - ",
     * "Demo 2 - ", "Default - " e, antes, "IA880 - "). Uma cópia feita antes guardou o nome com ele,
     * e continua cópia do mesmo cenário; um outro prefixo não vale.
     */
    @Test
    void aCopiaFeitaAntesDeOTituloPerderOPrefixoContinuaCopia() {
        assertThat(PageController.isCopyName("Soleus contraction", "Default - Soleus contraction")).isTrue();
        assertThat(PageController.isCopyName("H-reflex and M-wave curve",
                "projectFR - H-reflex and M-wave curve 2026-11-30-22-42")).isTrue();
        assertThat(PageController.isCopyName("Force task (S0, healthy)", "ReMoto_AIDP - Force task (S0, healthy)")).isTrue();
        assertThat(PageController.isCopyName("Conditioned H reflex (reciprocal inhibition)",
                "IA880 - Conditioned H reflex (reciprocal inhibition)")).isTrue();
        assertThat(PageController.isCopyName("Soleus contraction", "Meu - Soleus contraction")).isFalse();
        assertThat(ScenarioTexts.withPresentTitle("Demo 2 - Ramp activation of Medial Gastrocnemius"))
                .isEqualTo("Ramp activation of Medial Gastrocnemius");
        assertThat(ScenarioTexts.withPresentTitle("Position Task - Ib")).isEqualTo("Position Task - Ib");
    }

    /** The titles of issue #193: a copy named after the former one is still a copy of the scenario. */
    @Test
    void aCopyMadeUnderAFormerTitleIsStillACopy() {
        assertThat(PageController.isCopyName("Identification: soleus", "IdentSOL")).isTrue();
        assertThat(PageController.isCopyName("Identification: soleus", "IdentSOL 2026-12-08-10-00 (2)")).isTrue();
        assertThat(PageController.isCopyName("Identification: soleus", "identSOLRenshaw")).isFalse();
        assertThat(PageController.isCopyName("20 Hz command", "20 Hz command modulated at 1 Hz")).isFalse();
        assertThat(ScenarioTexts.withPresentTitle("IdentSOL 2026-12-08-10-00"))
                .isEqualTo("Identification: soleus 2026-12-08-10-00");
        assertThat(ScenarioTexts.withPresentTitle("IdentSOL with more noise")).isEqualTo("IdentSOL with more noise");
        assertThat(ScenarioTexts.withPresentTitle(null)).isNull();
    }
}
