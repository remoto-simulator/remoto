package br.remoto.web.ui;

import br.remoto.web.editor.LegacyScreens;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the guide and homepage against drifting back to removed 7-group editor menus, English
 * results-screen labels in the Portuguese guide (issue #40), and stale scenario counts (issue #42).
 */
class GuideConsistencyTest {

    private static final Path DOCS = Path.of("..", "docs");
    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private static final List<String> EN_GUIDE_PAGES = List.of(
            "guide/index.html",
            "guide/scenarios/index.html",
            "guide/simulation/index.html",
            "guide/models/index.html",
            "guide/scripting/index.html",
            "guide/glossary/index.html",
            "guide/teaching/index.html");

    private static final List<String> PT_GUIDE_PAGES = List.of(
            "guide/pt/index.html",
            "guide/pt/scenarios/index.html",
            "guide/pt/simulation/index.html",
            "guide/pt/models/index.html",
            "guide/pt/scripting/index.html",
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

    @Test
    void hardcodedScenarioCountsMatchThePublicCatalog() throws IOException {
        long count;
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            count = files.filter(p -> p.getFileName().toString().endsWith(".json")).count();
        }
        Pattern totalCountMention = Pattern.compile(
                "(?:\\b(?:the|os|dos|from)\\s+(\\d{2,3})\\s+(?:public\\s+|públicos\\s+|built-in\\s+)?(?:scenarios|cenários)"
                        + "|\\b(\\d{2,3})\\s+(?:built-in|public|públicos)\\s+(?:scenarios|cenários))\\b",
                Pattern.CASE_INSENSITIVE);
        for (String page : List.of(
                "index.html", "pt/index.html",
                "guide/index.html", "guide/pt/index.html",
                "guide/scenarios/index.html", "guide/pt/scenarios/index.html",
                "guide/teaching/index.html", "guide/pt/teaching/index.html",
                "guide/simulation/index.html", "guide/pt/simulation/index.html",
                "guide/models/index.html", "guide/pt/models/index.html",
                "guide/scripting/index.html", "guide/pt/scripting/index.html",
                "guide/glossary/index.html", "guide/pt/glossary/index.html")) {
            String text = plainText(DOCS.resolve(page));
            Matcher m = totalCountMention.matcher(text);
            boolean matched = false;
            while (m.find()) {
                matched = true;
                String num = m.group(1) != null ? m.group(1) : m.group(2);
                int stated = Integer.parseInt(num);
                assertThat(stated)
                        .as("scenario count \"%s\" in %s should match scenarios/*.json (%d)",
                                m.group(0), page, count)
                        .isEqualTo((int) count);
            }
            if (page.equals("index.html") || page.endsWith("scenarios/index.html")
                    || page.equals("guide/index.html") || page.equals("guide/pt/index.html")) {
                assertThat(matched).as("%s should state the catalog count", page).isTrue();
            }
        }
    }

    @Test
    void teachingGuideCoversEveryTeachingScenarioWithSimulatorLink() throws IOException {
        List<String> teachingIds = List.of(
                "demo-2-ramp-mg",
                "remoto-17-default-soleus-contraction",
                "projectfr-h-reflex-m-wave",
                "ia880-h-reflex-conditioning",
                "m-wave-supramaximal",
                "m-wave-motoneuron-loss",
                "ankle-clonus-healthy",
                "ankle-clonus",
                "projectfr-h-reflex-m-wave-ia-calibrated",
                "h-reflex-spasticity",
                "aidp-force-task-s0",
                "aidp-force-task-s1",
                "aidp-force-task-s2");
        for (String[] lang : new String[][] {{"en", "guide/teaching/index.html"}, {"pt", "guide/pt/teaching/index.html"}}) {
            String html = Files.readString(DOCS.resolve(lang[1]), StandardCharsets.UTF_8);
            int previousIndex = -1;
            for (String id : teachingIds) {
                assertThat(ScenarioGroups.groupOf(id, ScenarioGroups.TEACHING))
                        .as("%s belongs to ScenarioGroups.TEACHING", id)
                        .isEqualTo(ScenarioGroups.TEACHING);
                // with the closing quote, so ankle-clonus is not found in the link of ankle-clonus-healthy
                String marker = "simulator/" + lang[0] + "/?scenario=" + id + "\"";
                int at = html.indexOf(marker);
                assertThat(at).as("%s links to %s", lang[1], marker).isGreaterThan(previousIndex);
                previousIndex = at;
            }
        }
    }

    private static String plainText(Path file) throws IOException {
        String html = Files.readString(file, StandardCharsets.UTF_8);
        String noTags = html.replaceAll("<[^>]+>", " ");
        return HtmlUtils.htmlUnescape(noTags).replaceAll("\\s+", " ").trim();
    }
}
