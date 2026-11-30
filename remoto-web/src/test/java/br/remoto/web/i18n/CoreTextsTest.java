package br.remoto.web.i18n;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.text.Texts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The texts of the core reach the reader in the language of the request (interface risk 18): the
 * validator used to answer in Portuguese and the value classes in English, whatever the interface
 * language was.
 */
class CoreTextsTest {

    private static final Scenario TOO_LONG = new Scenario(null, "x", null, Scenario.CURRENT_SCHEMA_VERSION, 1,
            1_000_000, 0.05, "nonexistent", Map.of("a", 1));

    private static void install() {
        ResourceBundleMessageSource bundles = new ResourceBundleMessageSource();
        bundles.setBasename("messages");
        bundles.setDefaultEncoding("UTF-8");
        bundles.setFallbackToSystemLocale(false);
        new CoreTexts(bundles);
    }

    @AfterEach
    void reset() {
        Texts.install(null);
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void theValidatorAnswersInEnglishToAnEnglishRequest() {
        install();
        LocaleContextHolder.setLocale(Locale.ENGLISH);

        assertThat(ScenarioValidator.validate(TOO_LONG)).containsExactly(
                "durationMs/stepMs: at most 2000000 steps per simulation",
                "engine: unknown engine \"nonexistent\" (available: legacy)");
    }

    @Test
    void andInPortugueseToAPortugueseRequest() {
        install();
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));

        assertThat(ScenarioValidator.validate(TOO_LONG)).containsExactly(
                "durationMs/stepMs: no máximo 2000000 passos por simulação",
                "engine: motor desconhecido \"nonexistent\" (disponíveis: legacy)");
    }

    @Test
    void theValueClassesFollowTheRequestToo() {
        install();
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThatThrownBy(() -> new NerveVO().setPulseWidth(0)).hasMessage("the pulse width must be greater than zero");

        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        assertThatThrownBy(() -> new NerveVO().setPulseWidth(0)).hasMessage("a largura do pulso deve ser maior que zero");
    }

    @Test
    void everyCoreKeyHasTheSameDefaultAsItsPortugueseTranslation() {
        // the Portuguese bundle repeats the defaults written in the code: with no resolver (the
        // command line) and with the resolver in Portuguese, the reader gets the same sentence
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        String withoutResolver = ScenarioValidator.validate(TOO_LONG).toString();
        install();
        assertThat(ScenarioValidator.validate(TOO_LONG).toString()).isEqualTo(withoutResolver);
    }
}
