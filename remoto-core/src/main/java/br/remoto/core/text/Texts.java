package br.remoto.core.text;

import java.text.MessageFormat;
import java.util.Locale;

/**
 * The texts that the core gives to a person: why a scenario is refused, why a value was not
 * accepted.
 *
 * <p>They used to be written into the code in two languages, English in the value classes of the
 * configuration and Portuguese in the validator, in {@code Modulation} and in storage, so the
 * sentence that explains a refusal reached half of the users in a language they may not read
 * (interface risk 18 of the 2026-11-28 checklist). The core does not know the language of the
 * person, and should not: the web application does, per request, and the command line speaks
 * Portuguese.
 *
 * <p>So each text has a key and a default. With nothing installed, the default is used, which is
 * the Portuguese the command line has always printed. The web application installs a
 * {@link Resolver} that looks the key up in its own bundles, in the language of the request, under
 * {@code core.<key>}, and falls back to the default when a key has no translation.
 *
 * <p>Arguments are formatted by the caller, as strings, so that a number does not change its
 * grouping with the language ({@code 2000000} stays {@code 2000000}).
 */
public final class Texts {

    /** Turns a key and its arguments into the text for the person who will read it. */
    @FunctionalInterface
    public interface Resolver {

        /**
         * @param key      the key, without the {@code core.} prefix
         * @param fallback the default pattern, in {@link MessageFormat} syntax
         * @param args     the arguments, already formatted
         */
        String resolve(String key, String fallback, Object... args);
    }

    private static final Resolver DEFAULT = (key, fallback, args) -> format(fallback, args);

    private static volatile Resolver resolver = DEFAULT;

    private Texts() {
    }

    /** Installs the resolver of the host application; null goes back to the defaults. */
    public static void install(Resolver r) {
        resolver = r == null ? DEFAULT : r;
    }

    /** The text for {@code key}: from the installed resolver, or the default formatted. */
    public static String text(String key, String fallback, Object... args) {
        try {
            return resolver.resolve(key, fallback, args);
        } catch (RuntimeException e) {
            return format(fallback, args);
        }
    }

    /** The default pattern with its arguments, in {@link MessageFormat} syntax. */
    public static String format(String pattern, Object... args) {
        return args == null || args.length == 0 ? pattern : new MessageFormat(pattern, Locale.ROOT).format(args);
    }
}
