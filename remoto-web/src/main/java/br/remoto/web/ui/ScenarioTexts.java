package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.scenario.FormerScenarios;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The name and description of a public scenario in the language of the page.
 *
 * <p>The public scenarios have their texts in English only, in the scenario files; a page in
 * Portuguese listed them in English, and a search in Portuguese ("reflexo", "fuso") found nothing
 * (Phase 5, "bilingualism"). The texts of another language come from
 * {@code scenario-texts_<language>.properties} on the classpath, keys {@code <id>.name} and
 * {@code <id>.description}; a language without that file, or a scenario without an entry, keeps the
 * English text. The scenario files are not touched: they are the data, and a copy made in the
 * editor keeps their English name.
 *
 * <p>English has a file too, with descriptions only: the entries of the English scenario guide, as
 * Portuguese has those of the Portuguese one. The descriptions of the files were older texts that
 * sent the reader to a tutorial and to screens that no longer exist (issue #59); they stay in the
 * files, which the API gives as they are, and in the search.
 *
 * <p>The search text joins both languages, so a person can find a scenario by the words of either.
 */
@Component
public class ScenarioTexts {

    private final Map<String, Properties> byLanguage = new ConcurrentHashMap<>();
    private final PublicScenarioCatalog catalog;

    /**
     * The public scenarios as last read, without their configuration, and the
     * {@link PublicScenarioCatalog#signature()} of that reading.
     */
    private volatile Read read;

    private record Read(long signature, List<Scenario> scenarios) {
    }

    public ScenarioTexts(PublicScenarioCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * The public scenarios with their id, name and description, read again only when a file of theirs
     * changes. Every screen of the editor asks for the name and the description to show, and read the
     * whole folder for each: some two seconds of each page (issue #227). The lists of runs name their rows
     * from the same reading ({@link PageController}).
     */
    List<Scenario> titles() {
        long signature = catalog.signature();
        Read known = read;
        if (known == null || known.signature() != signature) {
            known = new Read(signature, catalog.list().stream().map(s -> new Scenario(s.id(), s.name(), s.description(),
                    s.schemaVersion(), s.seed(), s.durationMs(), s.stepMs(), s.engine(), Map.of())).toList());
            read = known;
        }
        return known.scenarios();
    }

    /** The texts of a scenario as the page shows them. */
    public record Texts(String name, String description, String search) {

        /** The description in the parts the page shows it in. */
        public ScenarioReading reading() {
            return ScenarioReading.of(description);
        }
    }

    /**
     * What each variant changes in the person (issue #189), by id, in the language of this request. English has it in
     * {@link PublicScenarioCatalog#LAYERS}; another language in {@code <id>.changes}, in the same order with a bar
     * between two, and keeps the English where it has none.
     */
    public Map<String, List<String>> variants(PublicScenarioCatalog.Layers layers) {
        Map<String, List<String>> out = new java.util.HashMap<>();
        layers.variants().forEach((id, changes) -> {
            String texts = ofThisLanguage().getProperty(id + ".changes");
            out.put(id, texts == null ? List.copyOf(changes.values()) : List.of(texts.split(" \\| ")));
        });
        return out;
    }

    /** Why each of the other experiments on the model is not a main one: {@code <id>.reason}, as above. */
    public Map<String, String> others(PublicScenarioCatalog.Layers layers) {
        Map<String, String> out = new java.util.HashMap<>();
        layers.others().forEach((id, reason) -> out.put(id, ofThisLanguage().getProperty(id + ".reason", reason)));
        return out;
    }

    private Properties ofThisLanguage() {
        return byLanguage.computeIfAbsent(LocaleContextHolder.getLocale().getLanguage(), ScenarioTexts::load);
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
     * What the titles of public scenarios had in front until 01/12/2026: where they came from, not
     * what they are (removed as asked by the user). A copy or a run made before keeps its name with
     * it, and is still recognized as of its scenario: see {@link #withPresentTitle}.
     */
    private static final java.util.List<String> FORMER_PREFIXES =
            java.util.List.of("projectFR - ", "ReMoto_AIDP - ", "Demo 2 - ", "Default - ", "IA880 - ");

    /**
     * The titles that issue #193 changed, because they said where the scenario came from and not what it
     * does, and what each is now. The former one is in the origin of the scenario too
     * ({@link PublicScenarioCatalog.Origin#title()}), and a test compares the two.
     */
    static final Map<String, String> FORMER_TITLES = Map.ofEntries(
            Map.entry("variability_gamma", "Isometric contraction with a stronger command"),
            Map.entry("IsometricTaskAM", "Isometric contraction with synaptic noise"),
            Map.entry("Neuroscience Meeting 2012", "H reflex of the soleus"),
            Map.entry("Biceps Brachii - Stim Ia", "Ia stimulation during a contraction"),
            Map.entry("ISB_2013 - Stretch Reflex", "Isometric contraction with the four ankle muscles"),
            Map.entry("JN - Watanabe and Kohn (2015)", "20 Hz command modulated at 1 Hz"),
            Map.entry("Identification_SOL_MG", "Identification: triceps surae, 20 Hz command"),
            Map.entry("Identification SOL_MG", "Identification: triceps surae, constant command"),
            Map.entry("Identification_LG", "Identification: gastrocnemii"),
            Map.entry("IdentSOL", "Identification: soleus"),
            Map.entry("AMmodRenshaw", "20 Hz command"),
            Map.entry("identSOLRenshaw", "Identification: soleus with Renshaw cells"));

    /**
     * The titles that the calibrated scenarios had until release 4.14.0, when each said so, and those of now
     * (issue #194). None of now may be that of a legacy scenario: a copy is known by its title alone.
     */
    static final Map<String, String> TITLES_UNTIL_4_14 = Map.ofEntries(
            Map.entry("Ankle position perturbations (calibrated)", "Ankle position perturbations during a light contraction"),
            Map.entry("Tibialis anterior at 20% MVC with a slow input and a beta oscillation common to its units (calibrated)", "Tibialis anterior at 20% MVC with a slow input and a beta oscillation common to its units"),
            Map.entry("Triceps surae at 30% MVC with a noise of each motoneuron of its own and a slow input three quarters common (calibrated)", "Triceps surae at 30% MVC with a common slow input and a noise of each motoneuron"),
            Map.entry("Triceps surae at 10% MVC with a constant command (calibrated)", "Triceps surae at 10% MVC with a constant command"),
            Map.entry("Triceps surae at 20% MVC with a constant command (calibrated)", "Triceps surae at 20% MVC with a constant command"),
            Map.entry("Triceps surae at 5% MVC with a constant command (calibrated)", "Triceps surae at 5% MVC with a constant command"),
            Map.entry("Triangular contraction of the tibialis anterior of the ageing ankle (calibrated)", "Triangular contraction of the tibialis anterior of the ageing ankle"),
            Map.entry("Triangular contraction of the tibialis anterior with the whole pool (calibrated)", "Triangular contraction of the tibialis anterior up to 20% MVC"),
            Map.entry("Force variability at 5% MVC of the ageing ankle (calibrated)", "Force variability at 5% MVC of the ageing ankle"),
            Map.entry("H-reflex depression at 1 Hz (calibrated)", "H-reflex depression at 1 Hz"),
            Map.entry("H-reflex and M-wave curve (calibrated)", "H reflex and M wave with the published Ia values"),
            Map.entry("H-reflex and M-wave curve, Ia afferents (calibrated)", "H reflex and M wave of the soleus"),
            Map.entry("Maximal contraction of the tibialis anterior with the whole pool (calibrated)", "Maximal contraction of the tibialis anterior"),
            Map.entry("Maximal contraction of the triceps surae at the torque of people (calibrated)", "Maximal contraction of the triceps surae"),
            Map.entry("Position task of the ageing ankle (calibrated)", "Position task of the ageing ankle"),
            Map.entry("Posterior root reflexes (calibrated)", "Posterior root reflexes"),
            Map.entry("Trapezoidal contraction of the triceps surae with a stronger afterhyperpolarization (calibrated)", "Trapezoidal contraction of the triceps surae at 30% MVC"));

    /** What follows the title in the name of a later copy: the date and the time, a number, or both. */
    private static final java.util.regex.Pattern COPY = java.util.regex.Pattern.compile(
            "(\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2} )?[(][0-9]+[)]|\\d{4}-\\d{2}-\\d{2}-\\d{2}-\\d{2}");

    /** Whether {@code name} is {@code title}, or the name of a later copy of a scenario of that title. */
    static boolean isNameOrCopy(String title, String name) {
        return name.equals(title)
                || name.startsWith(title + " ") && COPY.matcher(name.substring(title.length() + 1)).matches();
    }

    /**
     * {@code name} with the title the scenario has now: without a prefix the titles no longer have
     * ("projectFR - Neural tract" → "Neural tract"), and with the new title instead of a former one
     * ("IdentSOL" → "Identification: soleus"); any other name as it is.
     */
    static String withPresentTitle(String name) {
        if (name == null) {
            return null;
        }
        for (String prefix : FORMER_PREFIXES) {
            if (name.startsWith(prefix)) {
                return name.substring(prefix.length());
            }
        }
        for (Map<String, String> titles : java.util.List.of(FORMER_TITLES, TITLES_UNTIL_4_14)) {
            for (Map.Entry<String, String> title : titles.entrySet()) {
                if (isNameOrCopy(title.getKey(), name)) {
                    return title.getValue() + name.substring(title.getKey().length());
                }
            }
        }
        return name;
    }

    /**
     * The name as the page shows it, with a capital first letter (01/12/2026: two of the names of the
     * original database started with a lower case, among names that all start with a capital).
     * Only what is shown changes: the scenario file keeps its name, which is how a copy and a run of
     * it are recognized.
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
     * that one. A run of a copy keeps its name: a copy has an id of its own. A run made before the
     * titles lost the prefix of their origin is a run of the same scenario.
     */
    public String runName(RunManifest run) {
        if (run.scenarioId() == null) {
            return run.scenarioName();
        }
        return runName(run, catalog.find(FormerScenarios.current(run.scenarioId())));
    }

    /** {@link #runName(RunManifest)}, with the public scenarios already read by the caller. */
    public String runName(RunManifest run, List<Scenario> publicScenarios) {
        if (run.scenarioId() == null) {
            return run.scenarioName();
        }
        String id = FormerScenarios.current(run.scenarioId());
        return runName(run, publicScenarios.stream().filter(s -> id.equals(s.id())).findFirst());
    }

    private String runName(RunManifest run, Optional<Scenario> scenario) {
        return scenario
                .filter(s -> s.name() != null && s.name().equals(withPresentTitle(run.scenarioName())))
                .map(this::name)
                .orElse(run.scenarioName());
    }

    /**
     * The name to show for a scenario of one's own stored under {@code name}: a copy of a public
     * scenario has the name of that scenario in the language of the page, with the date of a later
     * copy after it, as the list of scenarios shows it; any other keeps its name. Only what is
     * shown changes: the copy keeps the English name it was stored under, which is how it is
     * recognized as a copy.
     */
    public String ownName(String name) {
        return original(name).map(p -> name(p) + withPresentTitle(name).substring(p.name().length())).orElse(name);
    }

    /**
     * The public scenario that one's own stored under {@code name} was copied from, without its
     * configuration: known, as in the list of scenarios, while the copy keeps its name.
     */
    java.util.Optional<Scenario> original(String name) {
        return name == null ? java.util.Optional.empty() : titles().stream()
                .filter(p -> p.name() != null && PageController.isCopyName(p.name(), name)).findFirst();
    }

    /**
     * The description to show for a scenario of one's own: while a copy of a public scenario keeps
     * the description it was copied with, that of the public scenario in the language of the page,
     * as its card in the public list shows it; once edited, the one stored (issue #72, S11; issue
     * #73, G61). Only what is shown changes.
     */
    public String ownDescription(Scenario own) {
        return ownDescription(own, titles());
    }

    /** {@link #ownDescription(Scenario)}, with the public scenarios already read by the caller. */
    public String ownDescription(Scenario own, List<Scenario> publicScenarios) {
        if (own.name() != null && own.description() != null) {
            for (Scenario p : publicScenarios) {
                if (p.name() != null && PageController.isCopyName(p.name(), own.name())
                        && own.description().equals(p.description())) {
                    return description(p);
                }
            }
        }
        return own.description();
    }

    /** What the search box of the list matches: id, every id and title it had (issues #193 and #194), and name and description in English and in the page language. */
    public String search(Scenario s) {
        String local = name(s) + ' ' + description(s);
        String original = s.name() + ' ' + (s.description() == null ? "" : s.description());
        String all = local.equals(original) ? original : local + ' ' + original;
        String former = FormerScenarios.all().values().stream().filter(f -> f.renamed() && f.use().equals(s.id()))
                .map(f -> f.id() + ' ').collect(java.util.stream.Collectors.joining());
        String title = java.util.stream.Stream.of(FORMER_TITLES, TITLES_UNTIL_4_14).flatMap(t -> t.entrySet().stream())
                .filter(t -> t.getValue().equals(s.name()))
                .map(t -> t.getKey() + ' ').collect(java.util.stream.Collectors.joining());
        return (s.id() + ' ' + former + title + all).toLowerCase(LocaleContextHolder.getLocale());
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
