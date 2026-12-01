package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The name and description of a public scenario in the language of the page.
 *
 * <p>The 45 public scenarios have their texts in English only, in the scenario files; a page in
 * Portuguese listed them in English, and a search in Portuguese ("reflexo", "fuso") found nothing
 * (Phase 5, "bilingualism"). The texts of another language come from
 * {@code scenario-texts_<language>.properties} on the classpath, keys {@code <id>.name} and
 * {@code <id>.description}; a language without that file, or a scenario without an entry, keeps the
 * English text. The scenario files are not touched: they are the data, and a copy made in the
 * editor keeps their English name.
 *
 * <p>The search text joins both languages, so a person can find a scenario by the words of either.
 */
@Component
public class ScenarioTexts {

    private final Map<String, Properties> byLanguage = new ConcurrentHashMap<>();
    private final PublicScenarioCatalog catalog;

    public ScenarioTexts(PublicScenarioCatalog catalog) {
        this.catalog = catalog;
    }

    /** The texts of a scenario as the list shows them. */
    public record Texts(String name, String description, String search) {
    }

    /** The texts of each scenario, by id, in the language of this request. */
    public Map<String, Texts> of(java.util.List<Scenario> scenarios) {
        Map<String, Texts> out = new java.util.HashMap<>();
        for (Scenario s : scenarios) {
            out.put(s.id(), new Texts(name(s), description(s), search(s)));
        }
        return out;
    }

    /**
     * The name as the page shows it, with a capital first letter (01/12/2026: the sixteen scenarios
     * of projectFR started with "projectFR -", and two others with a lower case, among names that
     * all start with a capital). Only what is shown changes: the scenario file keeps its name,
     * which is how a copy and a run of it are recognized.
     */
    public String name(Scenario s) {
        return capitalized(text(s, "name", s.name()));
    }

    /** {@code text} with its first letter in upper case, in the language of the page. */
    static String capitalized(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        int first = text.offsetByCodePoints(0, 1);
        return text.substring(0, first).toUpperCase(LocaleContextHolder.getLocale()) + text.substring(first);
    }

    public String description(Scenario s) {
        return text(s, "description", s.description());
    }

    /**
     * The name to show for a run: the name its public scenario has in the language of the page, if
     * the run was made from a public scenario under the name that scenario still has; otherwise the
     * name the run stored. Only what is shown changes: the manifest keeps the name the scenario ran
     * under, which is provenance, and the export, the API manifest and the provenance block show
     * that one. A run of a copy keeps its name: a copy has an id of its own.
     */
    public String runName(RunManifest run) {
        if (run.scenarioId() == null) {
            return run.scenarioName();
        }
        return catalog.find(run.scenarioId())
                .filter(s -> s.name() != null && s.name().equals(run.scenarioName()))
                .map(this::name)
                .orElse(run.scenarioName());
    }

    /** What the search box of the list matches: id, and name and description in English and in the page language. */
    public String search(Scenario s) {
        String local = name(s) + ' ' + description(s);
        String original = s.name() + ' ' + (s.description() == null ? "" : s.description());
        String all = local.equals(original) ? original : local + ' ' + original;
        return (s.id() + ' ' + all).toLowerCase(LocaleContextHolder.getLocale());
    }

    private String text(Scenario s, String field, String fallback) {
        if (s.id() == null) {
            return fallback;
        }
        String value = texts(LocaleContextHolder.getLocale()).getProperty(s.id() + '.' + field);
        return value == null || value.isBlank() ? fallback : value;
    }

    private Properties texts(Locale locale) {
        return byLanguage.computeIfAbsent(locale.getLanguage(), ScenarioTexts::load);
    }

    static Properties load(String language) {
        Properties p = new Properties();
        try (InputStream in = ScenarioTexts.class.getResourceAsStream("/scenario-texts_" + language + ".properties")) {
            if (in != null) {
                p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return p;
    }
}
