package br.remoto.web.ui;

import org.junit.jupiter.api.Test;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Portuguese texts of the public scenarios (Phase 5, "bilingualism": the scenarios were
 * listed in English on a page in Portuguese, and a search in Portuguese found nothing).
 *
 * <p>The descriptions are the entries of the Portuguese scenario guide, so the two must not drift
 * apart: a scenario added to the catalog, or an entry of the guide rewritten, fails here until
 * {@code scenario-texts_pt.properties} follows.
 */
class ScenarioTextsTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final Path GUIDE = Path.of("..", "docs", "guide", "pt", "scenarios", "index.html");
    private static final Path GUIDE_EN = Path.of("..", "docs", "guide", "scenarios", "index.html");

    @Test
    void everyPublicScenarioHasAPortugueseNameAndDescription() throws IOException {
        Properties pt = ScenarioTexts.load("pt");
        for (String id : publicIds()) {
            assertThat(pt.getProperty(id + ".name")).as("Portuguese name of %s", id).isNotBlank();
            assertThat(pt.getProperty(id + ".description")).as("Portuguese description of %s", id).isNotBlank();
        }
        assertThat(new TreeSet<>(pt.stringPropertyNames()).stream().map(k -> k.substring(0, k.lastIndexOf('.'))).distinct())
                .as("no entry for a scenario that is not in the catalog any more").allMatch(publicIds()::contains);
    }

    @Test
    void theDescriptionsAreTheEntriesOfThePortugueseGuide() throws IOException {
        Properties pt = ScenarioTexts.load("pt");
        Map<String, String> guide = guideEntries(GUIDE);
        assertThat(guide).as("the guide has one entry per public scenario").hasSameSizeAs(publicIds());
        for (var entry : guide.entrySet()) {
            assertThat(pt.getProperty(entry.getKey() + ".description"))
                    .as("the description of %s is its entry in %s, as plain text", entry.getKey(), GUIDE)
                    .isEqualTo(entry.getValue());
        }
    }

    /**
     * The English list, too, shows the entries of the English guide (issue #59): it showed the
     * descriptions of the scenario files, which sent the reader to a "Broad Tutorial" and to screens
     * the menu no longer has. The names stay those of the files.
     */
    @Test
    void theEnglishDescriptionsAreTheEntriesOfTheEnglishGuide() throws IOException {
        Properties en = ScenarioTexts.load("en");
        Map<String, String> guide = guideEntries(GUIDE_EN);
        assertThat(guide.keySet()).as("the English guide has one entry per public scenario").isEqualTo(publicIds());
        for (var entry : guide.entrySet()) {
            assertThat(en.getProperty(entry.getKey() + ".description"))
                    .as("the description of %s is its entry in %s, as plain text", entry.getKey(), GUIDE_EN)
                    .isEqualTo(entry.getValue());
        }
        assertThat(en.stringPropertyNames()).as("only descriptions: the names are those of the files")
                .allMatch(k -> k.endsWith(".description"));
    }

    /**
     * The text of every entry of the scenario guide opens with two sentences, in both languages (issue
     * #177): what the scenario shows, and what to look at in the results. The entries used to open with
     * issue numbers and calibration details, and a reader could not tell what a scenario was for. The
     * list of the simulator shows only the first lines of the same text. Fifty words is the limit the
     * user chose (22/12/2026). A failure names the entry and shows its opening: shorten it, or move the
     * detail to the paragraphs after it.
     */
    @Test
    void everyEntryOpensWithWhatItShowsAndWhatToLookAt() throws IOException {
        for (var guide : Map.of(GUIDE_EN, "<b>Look at</b> ", GUIDE, "<b>Olhe</b> ").entrySet()) {
            Map<String, String> openings = guideOpenings(guide.getKey());
            assertThat(openings.keySet()).as("one opening per public scenario in %s", guide.getKey())
                    .isEqualTo(publicIds());
            for (var entry : openings.entrySet()) {
                String opening = entry.getValue();
                String[] sentences = opening.split("(?<=[.?!]) (?=<b>|\\p{Lu})");
                assertThat(sentences).as("the opening of %s in %s has two sentences: %s", entry.getKey(),
                        guide.getKey(), opening).hasSize(2);
                assertThat(sentences[1]).as("the second sentence of %s in %s says what to look at", entry.getKey(),
                        guide.getKey()).startsWith(guide.getValue());
                assertThat(opening.replaceAll("<[^>]+>", "").split(" ").length)
                        .as("words in the opening of %s in %s: %s", entry.getKey(), guide.getKey(), opening)
                        .isLessThanOrEqualTo(50);
                assertThat(opening).as("the opening of %s in %s sends the reader to no issue or note",
                        entry.getKey(), guide.getKey()).doesNotContainIgnoringCase("issue")
                        .doesNotContain("MODEL-NOTES");
            }
        }
    }

    /**
     * Each entry of the scenario guide opens with the code and the name "as they appear in the
     * simulator", and they do, in both languages (issue #68: the Portuguese guide named the
     * scenarios in English, where the list in Portuguese shows their Portuguese names). The name
     * shown is that of the Portuguese texts, or of the file in English, with a capital first letter.
     */
    @Test
    void theGuidesNameTheScenariosAsTheListDoes() throws IOException {
        Properties pt = ScenarioTexts.load("pt");
        Map<String, String> titlesPt = guideTitles(GUIDE);
        Map<String, String> titlesEn = guideTitles(GUIDE_EN);
        assertThat(titlesPt.keySet()).as("one title per public scenario in %s", GUIDE).isEqualTo(publicIds());
        assertThat(titlesEn.keySet()).as("one title per public scenario in %s", GUIDE_EN).isEqualTo(publicIds());
        for (String id : publicIds()) {
            String english = new br.remoto.storage.JsonCodec()
                    .read(SCENARIOS.resolve(id + ".json"), br.remoto.core.scenario.Scenario.class).name();
            assertThat(titlesPt.get(id)).as("the title of %s in %s", id, GUIDE)
                    .isEqualTo(ScenarioTexts.capitalized(pt.getProperty(id + ".name")));
            assertThat(titlesEn.get(id)).as("the title of %s in %s", id, GUIDE_EN)
                    .isEqualTo(ScenarioTexts.capitalized(english));
        }
    }

    /**
     * The layers of the scenarios (issue #189) in the guide are those of the list, in both languages: "Start here"
     * has the same ones in the same order, each with the sentence that its entry opens with; and each theme has the
     * main ones, the variants, the others and the legacy ones, each part under its heading, with what the list says of
     * each variant and of each of the others. A failure names the page and the scenario.
     */
    @Test
    void theGuidesShowTheLayersOfTheList(@org.junit.jupiter.api.io.TempDir Path data) throws IOException {
        var catalog = new br.remoto.storage.scenario.PublicScenarioCatalog(
                new br.remoto.storage.DataLayout(data, SCENARIOS), new br.remoto.storage.JsonCodec());
        var layers = catalog.layers();
        ScenarioTexts texts = new ScenarioTexts(catalog);
        java.util.Locale before = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            for (var guide : Map.of(GUIDE_EN, "en", GUIDE, "pt").entrySet()) {
                Path page = guide.getKey();
                org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.forLanguageTag(guide.getValue()));
                String html = Files.readString(page, StandardCharsets.UTF_8).replaceAll("\\s+", " ");
                Properties descriptions = ScenarioTexts.load(guide.getValue());

                Map<String, String> main = linked(between(html, "<section class=\"sec\" id=\"main\">", "</section>"));
                assertThat(main.keySet()).as("the main scenarios in %s", page).containsExactlyElementsOf(layers.main());
                main.forEach((id, text) -> assertThat(descriptions.getProperty(id + ".description"))
                        .as("the text of %s in %s opens its entry", id, page).startsWith(text.substring(text.indexOf(" — ") + 3)));

                Map<String, String> items = new java.util.HashMap<>();
                for (String theme : java.util.List.of("contraction", "reflexes", "command", "recurrent", "proprioception",
                        "posture", "demyelination", "complete")) {
                    // the part of each entry: the last heading before it
                    String part = null;
                    Matcher m = Pattern.compile("<h3 id=\"" + theme + "-([a-z]+)\">|<li id=\"([^\"]+)\">|<div class=\"prose\">.*?</div>")
                            .matcher(between(html, "<section class=\"sec\" id=\"" + theme + "\">", "</section>"));
                    while (m.find()) {
                        if (m.group(1) != null) {
                            part = m.group(1);
                        } else if (m.group(2) != null) {
                            String id = m.group(2);
                            assertThat(part).as("the part of %s in %s", id, page).isEqualTo(layers.main().contains(id) ? "main"
                                    : layers.variants().containsKey(id) ? "variants" : layers.others().containsKey(id) ? "others" : "legacy");
                        } else {
                            items.putAll(linked(m.group()));
                        }
                    }
                }
                Map<String, String> said = new java.util.HashMap<>(texts.others(layers));
                texts.variants(layers).forEach((id, changes) -> said.put(id, String.join("; ", changes)));
                assertThat(items.keySet()).as("the variants and the others, each with its text, in %s", page).isEqualTo(said.keySet());
                items.forEach((id, text) -> assertThat(text).as("the text of %s in %s", id, page).endsWith(": " + said.get(id) + "."));
            }
            java.util.Set<String> portuguese = ScenarioTexts.load("pt").stringPropertyNames();
            assertThat(portuguese).as("the texts in Portuguese").containsAll(layers.others().keySet().stream().map(id -> id + ".reason").toList())
                    .containsAll(layers.variants().keySet().stream().map(id -> id + ".changes").toList());
            texts.variants(layers).forEach((id, changes) -> assertThat(changes)
                    .as("a sentence in Portuguese for each change of %s", id).hasSameSizeAs(layers.variants().get(id).keySet()));
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(before);
        }
    }

    private static String between(String page, String from, String to) {
        int start = page.indexOf(from);
        assertThat(start).as(from).isNotNegative();
        return page.substring(start, page.indexOf(to, start));
    }

    /** The items of a list that link to an entry of the page: the id of the entry, and the item as plain text. */
    private static Map<String, String> linked(String list) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        Matcher item = Pattern.compile("<li>(.*?href=\"#([^\"]+)\".*?)</li>").matcher(list);
        while (item.find()) {
            out.put(item.group(2), item.group(1).replaceAll("<[^>]+>", "").replace("&mdash;", "—").replace("&middot;", "·")
                    .replace("&gt;", ">").replace("&lt;", "<").replace("&amp;", "&").strip());
        }
        return out;
    }

    /**
     * The scenario files keep their own descriptions, which the API and a copy give as they are: none
     * of them sends the reader to a screen the editor no longer has, or to the tutorial of the old site
     * (issue #59). A failure names the scenario and the old name.
     */
    @Test
    void noScenarioDescriptionNamesAnObsoleteScreen() throws IOException {
        List<String> obsolete = List.of("Neural Parameters", "Biomechanical Parameters", "Synaptic Parameters",
                "Kinetic Properties", "Muscle Spindle screen", "Golgi Tendon Organ screen", "Muscle and EMG",
                "Muscle and Tendon", "Broad Tutorial", "parameters/synapses", "Synapses screen");
        for (String id : publicIds()) {
            String description = new br.remoto.storage.JsonCodec()
                    .read(SCENARIOS.resolve(id + ".json"), br.remoto.core.scenario.Scenario.class).description();
            for (String old : obsolete) {
                assertThat(description).as("the description of %s names \"%s\"", id, old).doesNotContain(old);
            }
        }
    }

    /**
     * Every title the page shows starts with a capital letter, in both languages (01/12/2026: two of the
     * original database started with a lower case). The scenario files keep their names: a failure here
     * is the display, not the data.
     */
    @Test
    void everyTitleShownStartsWithACapital() throws IOException {
        Properties pt = ScenarioTexts.load("pt");
        assertThat(ScenarioTexts.capitalized("variability_gamma")).isEqualTo("Variability_gamma");
        assertThat(ScenarioTexts.capitalized("ácido")).isEqualTo("Ácido");
        assertThat(ScenarioTexts.capitalized("")).isEmpty();
        for (String id : publicIds()) {
            String english = new br.remoto.storage.JsonCodec()
                    .read(SCENARIOS.resolve(id + ".json"), br.remoto.core.scenario.Scenario.class).name();
            for (String shown : java.util.List.of(ScenarioTexts.capitalized(english),
                    ScenarioTexts.capitalized(pt.getProperty(id + ".name")))) {
                assertThat(Character.isUpperCase(shown.codePointAt(0)) || !Character.isLetter(shown.codePointAt(0)))
                        .as("the title of %s as shown: \"%s\"", id, shown).isTrue();
            }
        }
    }

    /**
     * No title or description of a public scenario, no page of the site, and neither the README nor
     * the CHANGELOG names the course the teaching scenarios came from (asked by the user,
     * 01/12/2026). The id of a scenario is not text, and stays as it is. A failure names the file.
     */
    @Test
    void noTextNamesTheCourse() throws IOException {
        Pattern course = Pattern.compile("IA880|FEEC|UNICAMP|Estudo Quantitativo|Quantitative Study");
        for (String id : publicIds()) {
            br.remoto.core.scenario.Scenario s = new br.remoto.storage.JsonCodec()
                    .read(SCENARIOS.resolve(id + ".json"), br.remoto.core.scenario.Scenario.class);
            assertThat(s.name() + " " + s.description()).as("the title and description of %s", id)
                    .doesNotContainPattern(course.pattern());
        }
        Path docs = Path.of("..", "docs");
        for (Path file : java.util.List.of(
                Path.of("..", "remoto-web", "src", "main", "resources", "scenario-texts_pt.properties"),
                Path.of("..", "remoto-web", "src", "main", "resources", "scenario-texts_en.properties"),
                docs.resolve("index.html"), docs.resolve(Path.of("pt", "index.html")),
                docs.resolve(Path.of("guide", "scenarios", "index.html")), GUIDE,
                docs.resolve(Path.of("guide", "glossary", "index.html")),
                docs.resolve(Path.of("guide", "pt", "glossary", "index.html")),
                docs.resolve(Path.of("guide", "teaching", "index.html")),
                docs.resolve(Path.of("guide", "pt", "teaching", "index.html")),
                docs.resolve("current-version.md"), docs.resolve("modernization.md"),
                Path.of("..", "README.md"), Path.of("..", "CHANGELOG.md"))) {
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).as("%s", file)
                    .doesNotContainPattern(course.pattern());
        }
    }

    /**
     * No title of a public scenario starts with the project or the site it came from: "projectFR",
     * "ReMoto_AIDP", "Demo 2" and "Default" ("Padrão") said little about the scenario (asked by the
     * user, 01/12/2026). The guide still tells where each one comes from, and the ids keep their
     * names. Nor does any page of the site or of the guide, docs/current-version.md or the README
     * name a scenario by its old title. A failure names the scenario or the file.
     */
    @Test
    void noTitleStartsWithThePrefixOfItsOrigin() throws IOException {
        Pattern prefixed = Pattern.compile(
                "(?<![\\w/.-])(?:(?i:projectFR)|ReMoto_AIDP|Demo 2|Default|Padrão) (?:-|&ndash;|–) (?=\\p{Lu})");
        Properties pt = ScenarioTexts.load("pt");
        for (String id : publicIds()) {
            String english = new br.remoto.storage.JsonCodec()
                    .read(SCENARIOS.resolve(id + ".json"), br.remoto.core.scenario.Scenario.class).name();
            assertThat(english + "\n" + pt.getProperty(id + ".name")).as("the titles of %s", id)
                    .doesNotContainPattern(prefixed.pattern());
        }
        java.util.List<Path> pages = new java.util.ArrayList<>();
        try (var files = Files.walk(Path.of("..", "docs"))) {
            files.filter(f -> f.toString().endsWith(".html") || f.toString().endsWith(".md")).forEach(pages::add);
        }
        assertThat(pages).as("the pages of docs/").hasSizeGreaterThan(5);
        pages.add(Path.of("..", "README.md"));
        for (Path file : pages) {
            assertThat(Files.readString(file, StandardCharsets.UTF_8)).as("%s", file)
                    .doesNotContainPattern(prefixed.pattern())
                    .as("%s names the old demonstration", file).doesNotContain("Demo 2");
        }
    }

    /**
     * A run made before the titles lost the prefix of their origin stored the old title; the list
     * shows it under the new one, in the language of the page, as any run of the same scenario. A
     * failure means old runs are listed in English, with the prefix.
     */
    @Test
    void aRunMadeUnderTheFormerTitleIsShownUnderTheNewOne(@org.junit.jupiter.api.io.TempDir Path data) {
        ScenarioTexts texts = new ScenarioTexts(new br.remoto.storage.scenario.PublicScenarioCatalog(
                new br.remoto.storage.DataLayout(data, SCENARIOS), new br.remoto.storage.JsonCodec()));
        java.util.Locale before = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.forLanguageTag("pt-BR"));
            assertThat(texts.runName(run("projectFR - H-reflex and M-wave curve")))
                    .isEqualTo("Curva do reflexo H e da onda M");
            assertThat(texts.runName(run("H-reflex and M-wave curve"))).isEqualTo("Curva do reflexo H e da onda M");
            assertThat(texts.runName(run("H reflex, before 2026"))).as("another name stays as it was stored")
                    .isEqualTo("H reflex, before 2026");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(before);
        }
    }

    /**
     * The former title of each scenario that issue #193 gave another is in its origin, and is the one that
     * {@link ScenarioTexts#FORMER_TITLES} leads from to the title it has now. A run made before, under the
     * former id and title, is shown under the new title, and the search finds the scenario by both.
     */
    @Test
    void theFormerTitlesAndIdsLeadToTheScenario(@org.junit.jupiter.api.io.TempDir Path data) {
        var catalog = new br.remoto.storage.scenario.PublicScenarioCatalog(
                new br.remoto.storage.DataLayout(data, SCENARIOS), new br.remoto.storage.JsonCodec());
        Map<String, String> titles = new java.util.TreeMap<>();
        catalog.origins().forEach((id, origin) -> {
            if (origin.title() != null) {
                titles.put(origin.title(), catalog.find(id).orElseThrow().name());
            }
        });
        assertThat(new java.util.TreeMap<>(ScenarioTexts.FORMER_TITLES)).isEqualTo(titles).hasSize(12);

        ScenarioTexts texts = new ScenarioTexts(catalog);
        java.util.Locale before = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.forLanguageTag("pt-BR"));
            assertThat(texts.runName(run("remoto-38-identsol", "IdentSOL"))).isEqualTo("Identificação: sóleo");
            assertThat(texts.runName(run("remoto-38-identsol", "IdentSOL"), catalog.list())).isEqualTo("Identificação: sóleo");
            assertThat(texts.search(catalog.find("legacy-identification-soleus").orElseThrow()))
                    .contains("legacy-identification-soleus", "remoto-38-identsol", "identsol ", "identificação: sóleo");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(before);
        }
    }

    /**
     * The titles of the calibrated scenarios until release 4.14.0 lead to those of now (issue #194), and no two
     * public scenarios have one title in a language: a copy is known by its title, and with two alike that of a
     * calibrated one would be shown as a copy of the legacy one.
     */
    @Test
    void theTitlesUntil414LeadToTheScenarioAndNoTwoAreAlike(@org.junit.jupiter.api.io.TempDir Path data) {
        var catalog = new br.remoto.storage.scenario.PublicScenarioCatalog(
                new br.remoto.storage.DataLayout(data, SCENARIOS), new br.remoto.storage.JsonCodec());
        assertThat(ScenarioTexts.TITLES_UNTIL_4_14.keySet()).allMatch(t -> t.endsWith(" (calibrated)"));
        // the three of the teaching tasks never had the word in the title
        java.util.List<String> lessons = java.util.List.of("m-wave-supramaximal", "m-wave-motoneuron-loss", "h-reflex-spasticity");
        assertThat(catalog.calibratedFrom()).containsKeys(lessons.toArray(String[]::new));
        assertThat(ScenarioTexts.TITLES_UNTIL_4_14.values()).containsExactlyInAnyOrderElementsOf(catalog.calibratedFrom()
                .keySet().stream().filter(id -> !lessons.contains(id)).map(id -> catalog.find(id).orElseThrow().name()).toList());
        assertThat(ScenarioTexts.withPresentTitle("Ankle position perturbations (calibrated) 2026-12-30-10-15"))
                .isEqualTo("Ankle position perturbations during a light contraction 2026-12-30-10-15");

        ScenarioTexts texts = new ScenarioTexts(catalog);
        java.util.Locale before = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            for (String language : java.util.List.of("en", "pt-BR")) {
                org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.forLanguageTag(language));
                assertThat(catalog.list().stream().map(texts::name)).as("the titles in %s", language).doesNotHaveDuplicates()
                        .noneMatch(t -> t.contains("(calibrat") || t.contains("(calibrad"));
                assertThat(texts.search(catalog.find("force-variability-triceps-5-mvc-ageing").orElseThrow()))
                        .as("the search finds it by each name and title it had")
                        .contains("projectfr-force-variability-ageing-calibrated ", "force-variability-5-mvc-ageing ",
                                "force variability at 5% mvc of the ageing ankle (calibrated) ");
            }
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(before);
        }
    }

    /** The names of the public scenarios are kept between the pages: a file that changes has to be read again. */
    @Test
    void aPublicScenarioThatChangesIsReadAgain(@org.junit.jupiter.api.io.TempDir Path data) throws IOException {
        Path folder = Files.createDirectories(data.resolve("public"));
        Path file = folder.resolve("legacy-h-reflex-m-wave.json");
        String json = Files.readString(SCENARIOS.resolve("legacy-h-reflex-m-wave.json"), StandardCharsets.UTF_8);
        Files.writeString(file, json, StandardCharsets.UTF_8);
        ScenarioTexts texts = new ScenarioTexts(new br.remoto.storage.scenario.PublicScenarioCatalog(
                new br.remoto.storage.DataLayout(data, folder), new br.remoto.storage.JsonCodec()));
        java.util.Locale before = org.springframework.context.i18n.LocaleContextHolder.getLocale();
        try {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.forLanguageTag("pt-BR"));
            assertThat(texts.ownName("H-reflex and M-wave curve")).isEqualTo("Curva do reflexo H e da onda M");
            Files.writeString(file, json.replace("H-reflex and M-wave curve", "Another name"), StandardCharsets.UTF_8);
            assertThat(texts.ownName("H-reflex and M-wave curve")).isEqualTo("H-reflex and M-wave curve");
            assertThat(texts.ownName("Another name")).isEqualTo("Curva do reflexo H e da onda M");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocale(before);
        }
    }

    private static br.remoto.storage.run.RunManifest run(String storedName) {
        return run("legacy-h-reflex-m-wave", storedName);
    }

    private static br.remoto.storage.run.RunManifest run(String scenarioId, String storedName) {
        return new br.remoto.storage.run.RunManifest("r1", "u", scenarioId, storedName, null, 1,
                "legacy", br.remoto.storage.run.RunStatus.DONE, java.time.Instant.now(), null, null, null, false);
    }

    private static TreeSet<String> publicIds() throws IOException {
        TreeSet<String> ids = new TreeSet<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(SCENARIOS, "*.json")) {
            for (Path f : files) {
                String name = f.getFileName().toString();
                ids.add(name.substring(0, name.length() - ".json".length()));
            }
        }
        return ids;
    }

    /** Each {@code <li id="...">} of the guide: its paragraphs, without tags, entities decoded, spaces collapsed. */
    private static Map<String, String> guideEntries(Path guide) throws IOException {
        String html = Files.readString(guide, StandardCharsets.UTF_8);
        Map<String, String> out = new LinkedHashMap<>();
        Matcher item = Pattern.compile("<li id=\"([a-z0-9-]+)\">(.*?)</li>", Pattern.DOTALL).matcher(html);
        while (item.find()) {
            StringBuilder text = new StringBuilder();
            Matcher p = Pattern.compile("<p>(.*?)</p>", Pattern.DOTALL).matcher(item.group(2));
            while (p.find()) {
                text.append(p.group(1).replaceAll("<[^>]+>", "")).append(' ');
            }
            out.put(item.group(1), HtmlUtils.htmlUnescape(text.toString()).replaceAll("\\s+", " ").strip());
        }
        return out;
    }

    /** The first paragraph of each {@code <li id="...">} of the guide, with its tags, spaces collapsed. */
    private static Map<String, String> guideOpenings(Path guide) throws IOException {
        String html = Files.readString(guide, StandardCharsets.UTF_8);
        Map<String, String> out = new java.util.TreeMap<>();
        Matcher item = Pattern.compile("<li id=\"([a-z0-9-]+)\">(.*?)</li>", Pattern.DOTALL).matcher(html);
        while (item.find()) {
            Matcher p = Pattern.compile("<p>(.*?)</p>", Pattern.DOTALL).matcher(item.group(2));
            assertThat(p.find()).as("a paragraph in %s of %s", item.group(1), guide).isTrue();
            out.put(item.group(1), HtmlUtils.htmlUnescape(p.group(1)).replaceAll("\\s+", " ").strip());
        }
        return out;
    }

    /** The name in the title of each {@code <li id="...">} of the guide, {@code <b>A1 &middot; name</b>}. */
    private static Map<String, String> guideTitles(Path guide) throws IOException {
        String html = Files.readString(guide, StandardCharsets.UTF_8);
        Map<String, String> out = new LinkedHashMap<>();
        Matcher item = Pattern.compile("<li id=\"([a-z0-9-]+)\">(.*?)</li>", Pattern.DOTALL).matcher(html);
        while (item.find()) {
            Matcher title = Pattern.compile("<b>[A-Z][0-9]+ &middot;(.*?)</b>", Pattern.DOTALL).matcher(item.group(2));
            assertThat(title.find()).as("the title of %s in %s", item.group(1), guide).isTrue();
            out.put(item.group(1), HtmlUtils.htmlUnescape(title.group(1)).replaceAll("\\s+", " ").strip());
        }
        return out;
    }
}
