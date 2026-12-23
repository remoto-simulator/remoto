package br.remoto.web.i18n;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.text.Texts;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
    void withoutAResolverTheReaderGetsTheEnglishTranslation() {
        // the English bundle repeats the defaults written in the code: with no resolver (the
        // command line) and with the resolver in English, the reader gets the same sentence
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        List<Scenario> scenarios = List.of(TOO_LONG, MISSPELLED, ALL_LEGACY_PROBLEMS, NO_FORMAT, unknownTract());
        List<String> withoutResolver = scenarios.stream().map(s -> ScenarioValidator.validate(s).toString()).toList();
        install();
        assertThat(scenarios.stream().map(s -> ScenarioValidator.validate(s).toString()).toList())
                .isEqualTo(withoutResolver);
    }

    /**
     * The same for every text of the core, including those that no scenario above gives: the default
     * in the code is the English translation of its key, word for word, and the key has a Portuguese
     * one. A text whose key is missing would reach a Portuguese reader of the site in English.
     */
    @Test
    void everyDefaultInTheCodeIsTheEnglishTranslationOfItsKey() throws IOException {
        Properties english = bundle("messages.properties");
        Properties portuguese = bundle("messages_pt.properties");
        String literal = "\"(?:[^\"\\\\]|\\\\.)*\"";
        // Texts.text(key, default...), and the two helpers that put a prefix before the key
        Pattern call = Pattern.compile("\\b(?:text|refused)\\(\\s*\"([\\w.]+)\"\\s*,\\s*(" + literal + "(?:\\s*\\+\\s*"
                + literal + ")*)");
        List<String> wrong = new ArrayList<>();
        int texts = 0;
        for (String module : List.of("remoto-core", "remoto-storage")) {
            try (var files = Files.walk(Path.of("..", module, "src", "main", "java"))) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file);
                    if (!source.contains("Texts.text(")) {
                        continue;
                    }
                    Matcher m = call.matcher(source);
                    while (m.find()) {
                        texts++;
                        String key = m.group(1);
                        String inCode = Pattern.compile(literal).matcher(m.group(2)).results()
                                .map(r -> r.group().substring(1, r.group().length() - 1))
                                .collect(Collectors.joining()).translateEscapes();
                        List<String> keys = english.stringPropertyNames().stream()
                                .filter(k -> k.equals("core." + key) || k.startsWith("core.") && k.endsWith("." + key)
                                        && !source.contains("Texts.text(\"" + key + "\"")).toList();
                        if (keys.stream().noneMatch(k -> inCode.equals(english.getProperty(k))
                                && portuguese.getProperty(k) != null)) {
                            wrong.add(file.getFileName() + ": " + key + " = " + inCode);
                        }
                    }
                }
            }
        }
        assertThat(texts).isGreaterThan(100);
        assertThat(wrong).isEmpty();
    }

    private static Properties bundle(String name) throws IOException {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(Path.of("src", "main", "resources", name))) {
            p.load(in);
        }
        return p;
    }

    @Test
    void theNamesTheEngineDoesNotKnowAreReportedInTheLanguageOfTheRequest() {
        install();
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(ScenarioValidator.validate(MISSPELLED)).containsExactly(
                "legacy.tables.CONDUCTANCE_TYPE.columns[1]: unknown column \"GMAXX\" (did you mean GMAX?)",
                "legacy.settings.cdJointModle: unknown key (did you mean cdJointModel?)");

        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        assertThat(ScenarioValidator.validate(MISSPELLED)).containsExactly(
                "legacy.tables.CONDUCTANCE_TYPE.columns[1]: coluna desconhecida \"GMAXX\" (quis dizer GMAX?)",
                "legacy.settings.cdJointModle: campo desconhecido (quis dizer cdJointModel?)");
    }

    @Test
    void anEntryOfTheSettingsThatMatchesNothingIsReportedInTheLanguageOfTheRequest() {
        install();
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertThat(ScenarioValidator.validate(unknownTract()))
                .containsExactly("legacy.settings.tractStd.DT:CM_ex: not in this scenario (did you mean DT:CM_ext?)");
    }

    /** A public scenario whose settings give the Std of a tract it does not have. */
    private static Scenario unknownTract() {
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", "legacy-soleus-contraction.json"),
                Scenario.class);
        Map<String, Object> legacy = new LinkedHashMap<>(s.legacy());
        legacy.put("settings", Map.of("tractStd", Map.of("DT:CM_ex", 2)));
        return legacy(legacy);
    }

    private static Scenario legacy(Map<String, Object> legacy) {
        return new Scenario(null, "x", null, Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, Scenario.ENGINE_LEGACY,
                legacy);
    }

    private static final Scenario MISSPELLED = legacy(ordered(
            "format", "remoto-legacy-db/1",
            "tables", Map.of("CONDUCTANCE_TYPE", ordered("columns", List.of("CD_CONDUCTANCE_TYPE", "GMAXX"),
                    "rows", List.of())),
            "settings", Map.of("cdJointModle", "imposed")));

    /** One of each message about the legacy field that a format can carry. */
    private static final Scenario ALL_LEGACY_PROBLEMS = legacy(ordered(
            "format", "remoto-legacy-db/0",
            "setings", Map.of(),
            "tables", ordered("NEURON_TYP", Map.of(), "NERVE", ordered("columns", List.of("CD_NERV"), "rows", 1)),
            "settings", ordered("tractStd", 2)));

    private static final Scenario NO_FORMAT = legacy(ordered("tables", Map.of()));

    private static Map<String, Object> ordered(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return map;
    }
}
