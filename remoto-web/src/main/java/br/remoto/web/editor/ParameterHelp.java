package br.remoto.web.editor;

import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What each parameter of the editor is, in one or two short sentences, which open on its name
 * (issue #265). The texts are in {@code parameter-help_<language>.properties}, by the id of the parameter
 * on the page of the equations of the guide ({@link ParameterEquations}); a row or a column that has a
 * code for a name (the channel gKQ, the type FR) has its own, by {@code code-<code>}.
 */
public final class ParameterHelp {

    private static final Map<String, Map<String, String>> TEXTS = new ConcurrentHashMap<>();
    /** A channel comes with the type of the neuron (gKQ-S, gKQ-RC), and some codes with what they are ("RC — Renshaw cell"). */
    private static final Pattern CODE = Pattern.compile("(gNaM|gNaH|gKN|gKQ|gCaP)-.+|(\\w+)(?:(?: —|:) .+)?");

    /** The seeds, which are on the screen Scenario and in no table. */
    public static final List<String> SEEDS = List.of("file-seed", "file-subject-seed");

    private ParameterHelp() {
    }

    /** The key of the text of a name that is a code, or {@code null}. */
    static String code(String name) {
        Matcher m = CODE.matcher(name == null ? "" : name.strip());
        if (!m.matches()) {
            return null;
        }
        String key = "code-" + (m.group(1) != null ? m.group(1) : m.group(2));
        return of("en").containsKey(key) ? key : null;
    }

    /** The texts that the tables of a page and its {@code other} fields need, by key, in the language of the request. */
    public static Map<String, String> of(Collection<ScreenView.Section> sections, List<String> other) {
        Map<String, String> texts = of(LocaleContextHolder.getLocale().getLanguage());
        Map<String, String> used = new TreeMap<>();
        other.forEach(k -> put(used, texts, k));
        for (ScreenView.Section section : sections) {
            section.headers().forEach(h -> put(used, texts, code(h)));
            for (ScreenView.Row row : section.rows()) {
                put(used, texts, code(row.label()));
                row.cells().forEach(c -> put(used, texts, c.equation()));
            }
        }
        return used;
    }

    private static void put(Map<String, String> used, Map<String, String> texts, String key) {
        if (key != null && texts.containsKey(key)) {
            used.put(key, texts.get(key));
        }
    }

    /** The texts of a language; English when it has none. */
    static Map<String, String> of(String language) {
        return TEXTS.computeIfAbsent("pt".equals(language) ? "pt" : "en", ParameterHelp::load);
    }

    private static Map<String, String> load(String language) {
        String file = "parameter-help_" + language + ".properties";
        try (InputStream in = ParameterHelp.class.getClassLoader().getResourceAsStream(file)) {
            Properties p = new Properties();
            p.load(new InputStreamReader(java.util.Objects.requireNonNull(in, file), StandardCharsets.UTF_8));
            Map<String, String> texts = new TreeMap<>();
            p.stringPropertyNames().forEach(k -> texts.put(k, p.getProperty(k)));
            return Map.copyOf(texts);
        } catch (IOException e) {
            throw new UncheckedIOException(file, e);
        }
    }
}
