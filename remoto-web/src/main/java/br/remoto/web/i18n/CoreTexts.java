package br.remoto.web.i18n;

import br.remoto.core.text.Texts;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

/**
 * Puts the texts of the core in the language of the request.
 *
 * <p>The validator, the value classes of the configuration, the series parser and the import of a
 * run speak to the user through {@link Texts}, which on its own gives the English that the command
 * line prints. Here the application installs a resolver that looks each key up as
 * {@code core.<key>} in {@code messages.properties} and {@code messages_pt.properties}, in the
 * language of the current request, so that the sentence that explains why a scenario was refused
 * reaches an English reader in English (interface risk 18). A key without a translation falls back
 * to the default of the core rather than failing the request.
 *
 * <p>It is never uninstalled: Spring keeps test contexts cached, and closing one would take the
 * translations away from another that is still running. Every context installs the same lookup.
 */
@Component
public final class CoreTexts {

    CoreTexts(MessageSource messages) {
        Texts.install((key, fallback, args) -> {
            String text = messages.getMessage("core." + key, args, null, LocaleContextHolder.getLocale());
            return text != null ? text : Texts.format(fallback, args);
        });
    }
}
