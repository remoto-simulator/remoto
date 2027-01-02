package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import br.remoto.web.editor.LegacyScreens;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the guide and homepage against drifting back to removed 7-group editor menus, English
 * results-screen labels in the Portuguese guide (issue #40), and stale scenario counts (issues #42 and
 * #177).
 */
class GuideConsistencyTest {

    private static final Path DOCS = Path.of("..", "docs");

    private static final List<String> EN_GUIDE_PAGES = List.of(
            "guide/index.html",
            "guide/scenarios/index.html",
            "guide/simulation/index.html",
            "guide/models/index.html",
            "guide/equations/index.html",
            "guide/scripting/index.html",
            "guide/neuron/index.html",
            "guide/glossary/index.html",
            "guide/teaching/index.html");

    private static final List<String> PT_GUIDE_PAGES = List.of(
            "guide/pt/index.html",
            "guide/pt/scenarios/index.html",
            "guide/pt/simulation/index.html",
            "guide/pt/models/index.html",
            "guide/pt/equations/index.html",
            "guide/pt/scripting/index.html",
            "guide/pt/neuron/index.html",
            "guide/pt/glossary/index.html",
            "guide/pt/teaching/index.html");

    @Test
    void editorMenuStillHasTheFourCurrentGroups() {
        Locale previous = LocaleContextHolder.getLocale();
        try {
            LocaleContextHolder.setLocale(Locale.ENGLISH);
            assertThat(LegacyScreens.menu()).extracting(LegacyScreens.MenuGroup::title)
                    .containsExactly("Simulation", "Stimulation", "Structure", "Parameters");

            LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
            assertThat(LegacyScreens.menu()).extracting(LegacyScreens.MenuGroup::title)
                    .containsExactly("Simulação", "Estimulação", "Estrutura", "Parâmetros");
        } finally {
            LocaleContextHolder.setLocale(previous);
        }
    }

    @Test
    void guideDoesNotNameObsoleteEditorGroupsOrScreens() throws IOException {
        List<String> obsoleteEn = List.of(
                "Neural Parameters",
                "Biomechanical Parameters",
                "biomechanics screen",
                "Biomechanics screen",
                "Proprioceptors →");
        for (String page : EN_GUIDE_PAGES) {
            String text = plainText(DOCS.resolve(page));
            for (String old : obsoleteEn) {
                assertThat(text).as("%s should not reference obsolete editor path \"%s\"", page, old)
                        .doesNotContain(old);
            }
        }

        List<String> obsoletePt = List.of(
                "Parâmetros neurais",
                "Parâmetros biomecânicos",
                "tela de biomecânica",
                "Proprioceptores →");
        for (String page : PT_GUIDE_PAGES) {
            String text = plainText(DOCS.resolve(page));
            for (String old : obsoletePt) {
                assertThat(text).as("%s should not reference obsolete editor path \"%s\"", page, old)
                        .doesNotContain(old);
            }
        }
    }

    @Test
    void portugueseGuideUsesTranslatedResultsLabels() throws IOException {
        Pattern englishResultUiTag = Pattern.compile(
                "<(?:i|b)>(Plot|Biomechanical Elements|Neural Elements|Analysis|"
                        + "Advanced Graphic Settings|Advanced graphic settings|"
                        + "Download CSV|Download PNG|Hold On)</(?:i|b)>");
        for (String page : PT_GUIDE_PAGES) {
            String html = Files.readString(DOCS.resolve(page), StandardCharsets.UTF_8);
            Matcher m = englishResultUiTag.matcher(html);
            assertThat(m.find())
                    .as("%s should use Portuguese results-screen labels, found \"%s\"",
                            page, m.hasMatch() ? m.group(0) : "")
                    .isFalse();
        }
    }

    /**
     * The number of public scenarios grows, and each new one made every text that gave it wrong. The
     * texts had to give it, and this test compared it with the catalog; since issue #177 they do not,
     * and a text that gives the total again fails here, even if the number is right today.
     */
    @Test
    void noTextGivesTheNumberOfPublicScenarios() throws IOException {
        Pattern total = Pattern.compile(
                "\\b(?:(?:the|os|dos|from|all)\\s+\\d{2,3}\\s+(?:public\\s+|built-in\\s+)?(?:scenarios|cenários)"
                        + "|\\d{2,3}\\s+(?:(?:built-in|public)\\s+scenarios|cenários\\s+(?:públicos|prontos)))\\b",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);
        assertThat(total.matcher("starting from 106 built-in scenarios").find()
                && total.matcher("a partir de 106 cenários prontos").find()
                && total.matcher("the 106 scenarios").find()).as("the pattern finds the total").isTrue();

        List<Path> texts = new ArrayList<>(List.of(
                Path.of("..", "README.md"), Path.of("..", "CONTRIBUTING.md"),
                Path.of("..", ".github", "pull_request_template.md"),
                DOCS.resolve("index.html"), DOCS.resolve("pt/index.html")));
        Stream.concat(EN_GUIDE_PAGES.stream(), PT_GUIDE_PAGES.stream()).map(DOCS::resolve).forEach(texts::add);
        for (String lang : List.of("en", "pt")) {
            try (Stream<Path> chapters = Files.list(Path.of("..", "scripts", "docs-pdf", lang))) {
                chapters.sorted().forEach(texts::add);
            }
        }
        for (Path text : texts) {
            Matcher m = total.matcher(plainText(text));
            assertThat(m.find())
                    .as("%s gives the number of public scenarios, which the next one makes wrong: \"%s\"",
                            text, m.hasMatch() ? m.group() : "")
                    .isFalse();
        }
    }

    /**
     * Which public scenarios may change (issue #269): those published before 4.0.0 do not, and the field
     * {@code origin.source} tells them from the others. A scenario with a source of neither kind has no rule, and a
     * number that the catalog no longer gives makes the guide and the constitution promise something else.
     */
    @Test
    void theOriginOfEachScenarioSaysWhetherItMayChange() throws IOException {
        Pattern mayChange = Pattern.compile("ReMoto 4(, #\\d+)?|ReMoto_AIDP, #\\d+");
        Map<String, Integer> fixed = new TreeMap<>();
        new PublicScenarioCatalog(new DataLayout(Path.of("target"), Path.of("..", "scenarios")), new JsonCodec())
                .origins().forEach((id, origin) -> {
                    if (!mayChange.matcher(origin.source()).matches()) {
                        assertThat(origin.source()).as("the source of %s", id)
                                .matches("ReMoto|projectFR, \\S.*|ReMoto_AIDP, S[012]");
                        fixed.merge(origin.source().split(",")[0], 1, Integer::sum);
                    }
                });
        assertThat(fixed).as("the scenarios published before 4.0.0, which do not change")
                .containsExactly(Map.entry("ReMoto", 19), Map.entry("ReMoto_AIDP", 6), Map.entry("projectFR", 16));

        assertThat(plainText(DOCS.resolve("guide/scenarios/index.html"))).contains("the 19 of the original database,"
                + " the 16 of projectFR and the 6 of ReMoto_AIDP, 41 in all");
        assertThat(plainText(DOCS.resolve("guide/pt/scenarios/index.html"))).contains("os 19 do banco original,"
                + " os 16 do projectFR e os 6 do ReMoto_AIDP, 41 ao todo");
        assertThat(plainText(Path.of("..", "CONSTITUTION.md"))).contains("They are 41: 19 of the original database"
                + " (`ReMoto`), 16 of projectFR (`projectFR, ...`) and 6 of ReMoto_AIDP (`ReMoto_AIDP, S0` to `S2`)");
    }

    @Test
    void teachingGuideCoversEveryTeachingScenarioWithSimulatorLink() throws IOException {
        List<String> teachingIds = List.of(
                "legacy-current-ramp-mg",
                "legacy-soleus-contraction",
                "h-reflex-m-wave",
                "legacy-h-reflex-conditioned",
                "m-wave-supramaximal",
                "m-wave-motoneuron-loss",
                "legacy-clonus-healthy-gain",
                "legacy-clonus",
                "h-reflex-spasticity",
                "legacy-force-task",
                "legacy-force-task-demyelinated",
                "legacy-force-task-conduction-block");
        for (String[] lang : new String[][] {{"en", "guide/teaching/index.html"}, {"pt", "guide/pt/teaching/index.html"}}) {
            String html = Files.readString(DOCS.resolve(lang[1]), StandardCharsets.UTF_8);
            int previousIndex = -1;
            for (String id : teachingIds) {
                assertThat(ScenarioGroups.TEACHING_IDS).as("%s belongs to ScenarioGroups.TEACHING", id).contains(id);
                // with the closing quote, so legacy-clonus is not found in the link of legacy-clonus-healthy-gain
                String marker = "simulator/" + lang[0] + "/?scenario=" + id + "\"";
                int at = html.indexOf(marker);
                assertThat(at).as("%s links to %s", lang[1], marker).isGreaterThan(previousIndex);
                previousIndex = at;
            }
        }
    }

    /**
     * The server of the original ReMoto no longer answers, and four links of the site led to it (issue
     * #184). A failure names the page: link to a page of this site, or drop the link. The permanent address
     * of the project is in the README.
     */
    @Test
    void noPageLinksToTheServerOfTheOriginalRemoto() throws IOException {
        List<Path> pages = new ArrayList<>();
        for (Path folder : List.of(DOCS, Path.of("..", "scripts", "docs-pdf"))) {
            try (Stream<Path> files = Files.walk(folder)) {
                files.filter(f -> f.toString().matches(".*\\.(html|md|js|json)")).sorted().forEach(pages::add);
            }
        }
        assertThat(pages).as("the pages of the site and the chapters of the manual").hasSizeGreaterThan(40);
        for (Path page : pages) {
            assertThat(Files.readString(page, StandardCharsets.UTF_8).contains("remoto.leb.usp.br"))
                    .as("%s links to remoto.leb.usp.br, which no longer answers", page).isFalse();
        }
    }

    /**
     * What goes out of date with each release is written by {@code scripts/docs-pdf.py}, and not by hand in a chapter
     * (issue #279): the version of the engine, that of the program and the address of the site.
     */
    @Test
    void theChaptersOfTheManualLeaveTheVersionsAndTheAddressToTheGenerator() throws IOException {
        String generator = Files.readString(Path.of("..", "scripts", "docs-pdf.py"), StandardCharsets.UTF_8);
        assertThat(generator).contains("marks = {'site': lambda: ADDRESS, 'engine': engine, 'version': version}")
                .contains("r'String VERSION = \"(remoto-legacy-[^\"]+)\"'");
        assertThat(Files.readString(Path.of("..", "remoto-core/src/main/java/br/remoto/core/engine/legacy/LegacyEngine.java"),
                StandardCharsets.UTF_8)).as("what the generator looks for").contains("String VERSION = \"" + LegacyEngine.VERSION + "\"");
        Matcher site = Pattern.compile("SITE = 'https://([^/']+)/'").matcher(generator);
        assertThat(site.find()).as("the host of today in the generator").isTrue();
        for (String chapter : List.of("en/13-reproducibility.md", "pt/13-reprodutibilidade.md")) {
            assertThat(Files.readString(Path.of("..", "scripts", "docs-pdf").resolve(chapter), StandardCharsets.UTF_8))
                    .as("the example of an engine in %s", chapter).contains("`{{engine}}`").contains("({{version}},");
        }
        for (String lang : List.of("en", "pt")) {
            try (Stream<Path> chapters = Files.list(Path.of("..", "scripts", "docs-pdf", lang))) {
                for (Path chapter : chapters.sorted().toList()) {
                    String text = Files.readString(chapter, StandardCharsets.UTF_8);
                    assertThat(text).as("%s: write {{site}}, the address that outlives a move", chapter)
                            .doesNotContain(site.group(1));
                    assertThat(Pattern.compile("\\{\\{(\\w+)}}").matcher(text).results().map(m -> m.group(1)))
                            .as("the marks of %s", chapter).isSubsetOf("site", "engine", "version");
                }
            }
        }
    }

    /** The reader who comes from the clinic finds what ReMoto is for, and what it does not do (issue #279). */
    @Test
    void theSiteAndTheManualSayThatReMotoMakesNoDiagnosis() throws IOException {
        for (Path text : List.of(DOCS.resolve("guide/scenarios/index.html"), Path.of("..", "scripts/docs-pdf/en/01-introduction.md"))) {
            assertThat(plainText(text)).as("%s", text).contains("It does not make a diagnosis, and it must not guide the care of a patient.");
        }
        for (Path text : List.of(DOCS.resolve("guide/pt/scenarios/index.html"), Path.of("..", "scripts/docs-pdf/pt/01-apresentacao.md"))) {
            assertThat(plainText(text)).as("%s", text).contains("Ele não faz diagnóstico e não deve orientar o cuidado de um paciente.");
        }
        assertThat(plainText(DOCS.resolve("index.html"))).contains("and does not make a diagnosis.");
        assertThat(plainText(DOCS.resolve("pt/index.html"))).contains("e não faz diagnóstico.");
    }

    /**
     * The run times are in the quick guide, in the manual and in the note of the field Duration, in two languages: one
     * measurement, and the same numbers in the six places (issue #279). The longest and the shortest scenario come from the files.
     */
    @Test
    void theRunTimesAndTheDurationsAreTheSameWhereverTheyAre() throws IOException {
        List<Double> durations = new ArrayList<>();
        try (Stream<Path> files = Files.list(Path.of("..", "scenarios"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                Matcher ms = Pattern.compile("\"durationMs\"\\s*:\\s*([0-9.]+)").matcher(Files.readString(file, StandardCharsets.UTF_8));
                if (ms.find()) durations.add(Double.parseDouble(ms.group(1)));
            }
        }
        double shortest = durations.stream().mapToDouble(d -> d).min().orElseThrow();
        double longest = durations.stream().mapToDouble(d -> d).max().orElseThrow();
        String from = "%.0f ms".formatted(shortest), to = "%.0f s".formatted(longest / 1000);

        Map<String, String> manual = Map.of("en", "en/03-home-screen.md", "pt", "pt/03-tela-inicial.md");
        for (String lang : List.of("en", "pt")) {
            String guide = Files.readString(DOCS.resolve(lang.equals("en") ? "guide/index.html" : "guide/pt/index.html"), StandardCharsets.UTF_8);
            String chapter = Files.readString(Path.of("..", "scripts", "docs-pdf").resolve(manual.get(lang)), StandardCharsets.UTF_8);
            List<String> inGuide = runTimes(guide, "<td class=\"num\">(\\d+) s</td>\\s*<td class=\"num\">(\\d+) s</td>");
            assertThat(inGuide).as("the table of the quick guide, %s", lang).hasSize(3);
            assertThat(runTimes(chapter, "\\| (\\d+) s \\| (\\d+) s \\|")).as("the table of the manual, %s", lang).isEqualTo(inGuide);

            List<Integer> fourThreads = inGuide.stream().map(t -> Integer.parseInt(t.split("/")[1])).sorted().toList();
            String word = lang.equals("en") ? " to " : " a ";
            String range = fourThreads.getFirst() + word + fourThreads.getLast();
            String prose = plainText(DOCS.resolve(lang.equals("en") ? "guide/index.html" : "guide/pt/index.html"));
            assertThat(prose).as("the range in the quick guide, %s", lang).contains(range + (lang.equals("en") ? " seconds" : " segundos"));
            String note = lang.equals("en") ? Files.readString(Path.of("src/main/java/br/remoto/web/editor/LegacyScreens.java"), StandardCharsets.UTF_8)
                    : Files.readString(Path.of("src/main/resources/editor-pt.properties"), StandardCharsets.UTF_8);
            assertThat(note).as("the range in the note of the field Duration, %s", lang).contains(range + (lang.equals("en") ? " seconds" : " segundos"));
            assertThat(prose).as("the durations in the quick guide, %s", lang).contains(from + word + to);
            assertThat(chapter).as("the durations in the manual, %s", lang).contains(from + word + to);
        }
    }

    private static List<String> runTimes(String text, String row) {
        return Pattern.compile(row).matcher(text).results().map(m -> m.group(1) + "/" + m.group(2)).toList();
    }

    private static String plainText(Path file) throws IOException {
        String html = Files.readString(file, StandardCharsets.UTF_8);
        String noTags = html.replaceAll("<[^>]+>", " ");
        return HtmlUtils.htmlUnescape(noTags).replaceAll("\\s+", " ").trim();
    }
}
