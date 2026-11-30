package br.remoto.core.text;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextsTest {

    @AfterEach
    void defaults() {
        Texts.install(null);
    }

    @Test
    void withNothingInstalledTheDefaultIsFormatted() {
        assertThat(Texts.text("k", "no máximo {0} passos", "2000000")).isEqualTo("no máximo 2000000 passos");
        assertThat(Texts.text("k", "sem argumentos")).isEqualTo("sem argumentos");
    }

    @Test
    void anInstalledResolverIsUsed() {
        Texts.install((key, fallback, args) -> key + "|" + args.length);

        assertThat(Texts.text("scenario.steps.max", "ignored {0}", "1")).isEqualTo("scenario.steps.max|1");
    }

    @Test
    void aResolverThatFailsFallsBackToTheDefault() {
        Texts.install((key, fallback, args) -> {
            throw new IllegalStateException("no bundle");
        });

        assertThat(Texts.text("k", "padrão {0}", "x")).isEqualTo("padrão x");
    }

    @Test
    void uninstallingGoesBackToTheDefaults() {
        Texts.install((key, fallback, args) -> "other");
        Texts.install(null);

        assertThat(Texts.text("k", "padrão")).isEqualTo("padrão");
    }
}
