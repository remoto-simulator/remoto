package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.engine.legacy.LegacySettings;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.i18n.LocaleContextHolder;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The page of the equations of the guide (guide/equations/, issue #228) has every parameter of the
 * editor, with the name, the unit, the key and the value of the code, and every field of the editor
 * leads to its row. The equations and the symbols are written by hand; the rest of each row is not:
 *
 * <pre>./mvnw -pl remoto-web -am -Dtest=EquationsPageTest -Dsurefire.failIfNoSpecifiedTests=false \
 *     -Dremoto.equations.write=true test</pre>
 *
 * writes the cells after the symbol again. A new field needs a row, {@code <tr id="..."><td>symbol</td></tr>},
 * in the block of its equation, in both languages.
 *
 * <p>No test reads an equation from the engine. Instead the page says which version of the engine its
 * equations were checked against, and a new version fails here until someone checks them again.
 */
class EquationsPageTest {

    private static final Path GUIDE = Path.of("..", "docs", "guide");
    private static final Pattern ROW = Pattern.compile("<tr id=\"([^\"]+)\"><td>(.*?)</td>(.*?)</tr>");
    private static final Pattern MATH = Pattern.compile("(?s)<math.*?</math>");
    /** The rows of what is only in the file and that no list of the editor shows: written by hand. */
    private static final String BY_HAND = "file-";

    @ParameterizedTest
    @ValueSource(strings = {"en", "pt"})
    void theTablesAreThoseOfTheCode(String language) throws IOException {
        Map<String, EquationsTable.Row> code = EquationsTable.of(Locale.forLanguageTag(language));
        String html = page(language);
        if (Boolean.getBoolean("remoto.equations.write")) {
            html = ROW.matcher(html).replaceAll(m -> Matcher.quoteReplacement(!code.containsKey(m.group(1)) ? m.group()
                    : "<tr id=\"" + m.group(1) + "\"><td>" + m.group(2) + "</td>" + cells(code.get(m.group(1))) + "</tr>"));
            Files.writeString(file(language), html, StandardCharsets.UTF_8);
        }
        Map<String, String> rows = rows(html);
        assertThat(new TreeSet<>(rows.keySet().stream().filter(id -> !id.startsWith(BY_HAND)).toList()))
                .as("the parameters of the page and those of the editor").isEqualTo(new TreeSet<>(code.keySet()));
        code.forEach((id, row) -> assertThat(rows.get(id)).as("the row %s, which this test writes again (see the class)", id)
                .isEqualTo(cells(row)));
    }

    /** The option that writes the tables leaves this version alone: it stands for a reading of the equations. */
    @ParameterizedTest
    @ValueSource(strings = {"en", "pt"})
    void theEquationsWereCheckedAgainstThisEngine(String language) throws IOException {
        Matcher checked = Pattern.compile("<code id=\"engine-version\">([^<]+)</code>").matcher(page(language));
        assertThat(checked.find()).as("the page says the engine of its equations").isTrue();
        assertThat(checked.group(1)).as("the engine has changed: compare what changed with the equations of "
                + "guide/equations/, in both languages, correct them, and only then write the new version on the two pages")
                .isEqualTo(LegacyEngine.VERSION);
    }

    /** The table is of one scenario: a field that only another one has must have its row too. */
    @Test
    void everyFieldOfEveryPublicScenarioHasItsRow() throws IOException {
        Set<String> rows = rows(page("en")).keySet();
        List<Path> files;
        try (Stream<Path> list = Files.list(EquationsTable.SCENARIOS)) {
            files = list.filter(f -> f.toString().endsWith(".json")).toList();
        }
        Set<String> missing = new ConcurrentSkipListSet<>();
        JsonCodec json = new JsonCodec();
        files.parallelStream().forEach(file -> {
            LocaleContextHolder.setLocale(Locale.ENGLISH); // the language is of the thread
            Scenario scenario = json.read(file, Scenario.class);
            LegacyEditor editor = LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs());
            AllParameters.of(editor).topics().forEach(t -> t.places().forEach(p -> p.groups().forEach(g ->
                    AllParameters.shown(g.section()).stream().map(ScreenView.Cell::equation)
                            .filter(id -> !rows.contains(id)).forEach(missing::add))));
        });
        assertThat(missing).as("fields of the editor without a row").isEmpty();
    }

    @Test
    void theTwoLanguagesHaveTheSameRowsAndTheSameFormulas() throws IOException {
        String en = page("en");
        String pt = page("pt");
        assertThat(rows(pt).keySet()).containsExactlyElementsOf(rows(en).keySet());
        assertThat(formulas(pt)).as("the formulas, without their words").isEqualTo(formulas(en));
        for (String html : List.of(en, pt)) {
            List<String> ids = Pattern.compile("\\bid=\"([^\"]+)\"").matcher(html).results().map(m -> m.group(1)).toList();
            assertThat(ids).as("each address is of one place").doesNotHaveDuplicates();
            Pattern.compile("href=\"#([^\"]+)\"").matcher(html).results()
                    .forEach(m -> assertThat(ids).as("where a link of the page goes").contains(m.group(1)));
        }
    }

    /** The browser corrects a formula with an open element in silence, and draws another one. */
    @Test
    void everyFormulaIsWellFormed() throws Exception {
        Matcher math = MATH.matcher(page("en") + page("pt"));
        int formulas = 0;
        while (math.find()) {
            DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new ByteArrayInputStream(math.group().getBytes(StandardCharsets.UTF_8)));
            formulas++;
        }
        assertThat(formulas).isPositive();
    }

    /** What the file of a scenario can say besides its tables, with or without a field in the editor. */
    @Test
    void everySettingOfTheFileIsOnThePage() throws Exception {
        List<String> settings = new ArrayList<>(LegacySettings.PROPERTIES);
        settings.addAll(LegacySettings.SIGNALS);
        for (Field field : LegacySettings.class.getFields()) {
            if (field.getType() == String.class) {
                settings.add((String) field.get(null));
            }
        }
        // one option only, and nothing to choose: the page has the field without a key
        settings.removeAll(Arrays.asList("cdGtoModel", "cdEMGModel", "recruitmentOrderFES"));
        String html = page("en").replace("<wbr>", "");
        settings.removeIf(s -> Pattern.compile("settings\\." + Pattern.quote(s) + "\\b").matcher(html).find());
        assertThat(settings).as("settings that the page does not name").isEmpty();
    }

    @Test
    void theEditorLinksToThePageOfItsLanguage() throws IOException {
        for (String[] of : new String[][] {{"messages.properties", "en"}, {"messages_pt.properties", "pt"}}) {
            Properties messages = new Properties();
            try (InputStream in = getClass().getResourceAsStream("/" + of[0])) {
                messages.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            }
            assertThat(Path.of("..", "docs" + messages.getProperty("equations.guide.url"), "index.html").normalize())
                    .isEqualTo(file(of[1]).normalize());
        }
    }

    /** A file may bring a muscle without its units: the screen shows the names of the fields and no value. */
    @Test
    void aTableWithoutItemsHasNoLinkAndNoError() {
        ScreenView.Row row = new ScreenView.Row("Diameter", false, List.of());
        ScreenView.Section section = new ScreenView.Section("Geometry", ScreenView.Layout.MATRIX, List.of(), true,
                List.of(row), List.of(), null, null);
        assertThat(section.equation(row)).isNull();
    }

    private static Path file(String language) {
        return (language.equals("en") ? GUIDE : GUIDE.resolve(language)).resolve("equations").resolve("index.html");
    }

    private static String page(String language) throws IOException {
        return Files.readString(file(language), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    /** What each row says after its symbol, by its id. */
    private static Map<String, String> rows(String html) {
        Map<String, String> rows = new LinkedHashMap<>();
        ROW.matcher(html).results().forEach(m -> assertThat(rows.put(m.group(1), m.group(3))).as(m.group(1)).isNull());
        return rows;
    }

    private static List<String> formulas(String html) {
        return MATH.matcher(html).results().map(m -> m.group().replaceAll("<mtext>.*?</mtext>", "")).toList();
    }

    private static String cells(EquationsTable.Row row) {
        // a long key breaks after a dot, and not in the middle of a name
        String keys = row.key().equals("—") ? "—" : "<code>" + String.join("</code>, <code>", escaped(row.key()).replace(".", ".<wbr>").split(", ")) + "</code>";
        return "<th scope=\"row\">" + escaped(row.name()) + "</th><td>" + keys + "</td><td>"
                + escaped(row.value()) + "</td><td>" + escaped(row.unit()) + "</td><td>" + escaped(row.condition()) + "</td>";
    }

    private static String escaped(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
