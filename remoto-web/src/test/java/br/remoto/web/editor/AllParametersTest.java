package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The page with every parameter (issue #227) has each field that the screens edit, once, and a set of
 * changes from any of its blocks does what the same changes do screen by screen. No value of a public
 * scenario is written here: they change with the calibration.
 */
class AllParametersTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final String FULL = "legacy-full-model";
    private final JsonCodec json = new JsonCodec();

    @BeforeEach
    void english() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    @AfterEach
    void noLanguage() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void thePageHasEveryFieldOfEveryScreenOnce() throws IOException {
        List<Path> files;
        try (Stream<Path> list = Files.list(SCENARIOS)) {
            files = list.filter(f -> f.toString().endsWith(".json")).sorted().toList();
        }
        assertThat(files).as("the public scenarios").isNotEmpty();
        files.parallelStream().forEach(file -> {
            LocaleContextHolder.setLocale(Locale.ENGLISH); // the language is of the thread
            LegacyEditor editor = open(json.read(file, Scenario.class));
            // names() fails for a name that is twice in the page
            Set<String> page = AllParameters.of(editor).names();
            Set<String> screens = new HashSet<>();
            for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
                for (LegacyScreens.MenuItem item : group.items()) {
                    for (ScreenVisit visit : ScreenVisit.of(editor, item.id())) {
                        for (int p = 0; p < visit.view().sections().size(); p++) {
                            if (!visit.shared(p) || visit.first()) {
                                cells(visit.view().sections().get(p)).forEach(c -> screens.add(name(visit, c)));
                            }
                        }
                    }
                }
            }
            Set<String> left = new HashSet<>(screens);
            left.removeAll(page);
            assertThat(page).as("%s: a field that no screen has", file).isSubsetOf(screens);
            assertThat(left).as("%s: only the second-order twitch, which Muscles and EMG has", file).isNotEmpty()
                    .allMatch(name -> name.matches("musculotendon/.*\\.(twitchTension|contractionTime)[12]"));
        });
    }

    /** A value on two screens is one box in the page: the twitch of a type, and the choices of the whole scenario. */
    @Test
    void whatThePageLeavesOutIsTheSameValueOnTheScreenItKeeps() {
        LegacyEditor editor = open(scenario(FULL));
        assertThat(editor.apply("motorunit", Map.of("pool", "MG"),
                Map.of("p1.i0.twitchTension1", "0.0625", "p1.i0.contractionTime1", "77"))).isEmpty();
        assertThat(editor.view("musculotendon", Map.of("pool", "MG")).sections().stream().flatMap(s -> cells(s).stream())
                .filter(c -> c.name().matches("p\\d+\\.i0\\.(twitchTension|contractionTime)1")))
                .extracting(c -> Double.valueOf(c.value())).containsExactlyInAnyOrder(0.0625, 77.0);

        ScreenView of = editor.view("motoneuron", Map.of("pool", "SOL"));
        String membrane = cells(of.sections().get(0)).get(0).name();
        String other = cells(of.sections().get(0)).get(0).options().stream().map(Field.Option::value)
                .filter(v -> !v.equals(cells(of.sections().get(0)).get(0).selected())).findFirst().orElseThrow();
        assertThat(editor.apply("motoneuron", Map.of("pool", "SOL"), Map.of(membrane, other))).isEmpty();
        assertThat(cells(editor.view("motoneuron", Map.of("pool", "TA")).sections().get(0)).get(0).selected())
                .as("the membrane is of the whole scenario").isEqualTo(other);
    }

    /** The peak of the Raikova-Aladjov twitch follows the second-order one only until it has a value of its own. */
    @Test
    void theRaikovaTwitchIsAValueOfItsOwn() {
        String second = "motorunit/MG/p1.i0.twitchTension1";
        String raikova = "musculotendon/MG/p1.i0.twitchTension1Raikova";
        LegacyEditor editor = open(scenario(FULL));
        AllParameters.apply(editor, Map.of(second, "0.0625", raikova, "0.03125"), new LinkedHashMap<>());
        LegacyEditor.Saved saved = editor.save();
        assertThat(valuesOf(LegacyEditor.open(saved.config(), saved.durationMs(), saved.stepMs())))
                .containsEntry(second, "0.0625").containsEntry(raikova, "0.03125");
    }

    /** One number of every table of the page, all in one save: those change, and nothing else does. */
    @Test
    void changesInEveryBlockAreWrittenAtOnceAndNothingElseChanges() {
        Scenario before = scenario(FULL);
        LegacyEditor editor = open(before);
        Map<String, String> old = valuesOf(editor);
        Map<String, String> changes = oneNumberOfEachTable(editor);
        assertThat(changes.keySet().stream().map(name -> name.split("/")[0]).distinct())
                .as("every screen has a change").containsExactlyInAnyOrderElementsOf(AllParameters.APPLIED);

        Map<String, String> refused = new LinkedHashMap<>();
        AllParameters.apply(editor, changes, refused);
        assertThat(refused).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        Map<String, String> now = valuesOf(LegacyEditor.open(saved.config(), saved.durationMs(), saved.stepMs()));

        Map<String, String> wrong = new TreeMap<>();
        now.forEach((name, value) -> {
            String expected = changes.getOrDefault(name, old.get(name));
            if (!sameNumber(value, expected)) {
                wrong.put(name, value + " and not " + expected);
            }
        });
        assertThat(wrong).isEmpty();
    }

    /** The page is another way to the same screens: the same changes, one screen after the other, give the same scenario. */
    @Test
    void theSingleSaveWritesWhatTheScreensWrite() {
        Scenario before = scenario(FULL);
        LegacyEditor page = open(before);
        Map<String, String> changes = oneNumberOfEachTable(page);
        Map<String, String> refused = new LinkedHashMap<>();
        AllParameters.apply(page, changes, refused);
        assertThat(refused).isEmpty();

        LegacyEditor screens = open(before);
        Map<String, Map<String, String>> forms = new LinkedHashMap<>();
        for (String screen : AllParameters.APPLIED) {
            changes.forEach((name, value) -> {
                if (name.startsWith(screen + "/")) {
                    int at = name.lastIndexOf('/') + 1;
                    forms.computeIfAbsent(name.substring(0, at), k -> new LinkedHashMap<>()).put(name.substring(at), value);
                }
            });
        }
        forms.forEach((place, typed) -> {
            String screen = place.split("/")[0];
            ScreenVisit visit = ScreenVisit.of(screens, screen).stream().filter(v -> name(v, "").equals(place)).findFirst()
                    .orElseThrow();
            // the whole form of the screen, as the browser sends it
            Map<String, String> form = new LinkedHashMap<>();
            visit.view().sections().stream().flatMap(s -> cells(s).stream()).forEach(c -> {
                if (c.kind() != Field.Kind.BOOLEAN) {
                    form.put(c.name(), c.kind() == Field.Kind.CHOICE ? c.selected() : c.value());
                } else if (c.checked()) {
                    form.put(c.name(), "true");
                }
            });
            form.putAll(typed);
            assertThat(screens.apply(screen, visit.chosen(), form)).isEmpty();
        });
        assertThat(LegacyJson.toMap(undated(page.save().config()))).isEqualTo(LegacyJson.toMap(undated(screens.save().config())));
    }

    /** The configuration without the instant of its save, which has whole seconds: two saves can fall on either side of one. */
    private static LegacyConfig undated(LegacyConfig config) {
        LegacyConfig.Table table = config.tables().get("CONFIGURATION");
        int date = table.columns().indexOf("DT_CONFIGURATION");
        assertThat(date).as("the column of the date").isNotNegative();
        List<List<Object>> rows = new ArrayList<>();
        table.rows().forEach(row -> {
            List<Object> copy = new ArrayList<>(row);
            copy.set(date, "");
            rows.add(copy);
        });
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(config.tables());
        tables.put("CONFIGURATION", new LegacyConfig.Table(table.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    /** A box that is not ticked is not in a form: the page says it, and the other boxes of the screen stay. */
    @Test
    void aBoxIsTickedAndClearedWithoutTouchingTheOthers() {
        LegacyEditor editor = open(scenario(FULL));
        Map<String, String> old = valuesOf(editor);
        String ticked = old.entrySet().stream().filter(e -> e.getKey().startsWith("network/") && e.getValue().equals("true"))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        AllParameters.apply(editor, Map.of(ticked, "false"), new LinkedHashMap<>());
        Map<String, String> now = valuesOf(editor);
        assertThat(now.get(ticked)).isEqualTo("false");
        now.put(ticked, "true");
        assertThat(now).isEqualTo(old);
        AllParameters.apply(editor, Map.of(ticked, "true"), new LinkedHashMap<>());
        assertThat(valuesOf(editor)).isEqualTo(old);
    }

    @Test
    void everyRefusedValueIsNamedByItsFieldWithThePoolItIsOf() {
        LegacyEditor editor = open(scenario(FULL));
        Map<String, String> refused = new LinkedHashMap<>();
        AllParameters.apply(editor, Map.of("motoneuron/MG/p1.i0.threshold1", "abc", "start/p0.i0.duration", "x",
                "motoneuron/SOL/p1.i0.threshold1", "8"), refused);
        assertThat(refused).containsOnlyKeys("motoneuron/MG/p1.i0.threshold1", "start/p0.i0.duration");
        assertThat(refused.get("motoneuron/MG/p1.i0.threshold1")).startsWith("Medial gastrocnemius").contains("abc");
    }

    @Test
    void aFieldThatThePageDoesNotHaveIsRefusedAsAWhole() {
        LegacyEditor editor = open(scenario(FULL));
        for (String name : List.of("motoneuron/MG/p1.i0.nothing", "motoneuron/XX/p1.i0.threshold1", "motoneuron/p1.i0.threshold1",
                "nothing/p0.i0.threshold1", "nothing", "", "musculotendon/MG/p0.i0.twitchTension1", "file/input/p0.i0.x")) {
            assertThatThrownBy(() -> AllParameters.apply(editor, Map.of(name, "1"), new LinkedHashMap<>()))
                    .as(name).isInstanceOf(NoSuchElementException.class);
        }
    }

    /** What counts follows the cells of the scenario, and a current that is off can be turned on. */
    @Test
    void theFieldsOfCellsThatAreOffSayThatTheyHaveNoEffect() {
        LegacyEditor editor = open(scenario(FULL));
        AllParameters all = AllParameters.of(editor);
        Map<String, Integer> before = all.idle();
        assertThat(before).doesNotContainKey("motoneuron/MG/p1.i0.threshold1");
        Map<String, String> off = new LinkedHashMap<>();
        cells(all, "cells").stream().filter(c -> c.name().endsWith(".active") && c.checked() && c.label().contains("(MG)"))
                .forEach(c -> off.put(c.name(), "false"));
        assertThat(off).as("the cells of the medial gastrocnemius").isNotEmpty();
        AllParameters.apply(editor, off, new LinkedHashMap<>());
        AllParameters without = AllParameters.of(editor);
        Map<String, Integer> idle = without.idle();
        assertThat(idle).containsKey("motoneuron/MG/p1.i0.threshold1").doesNotContainKey("motoneuron/SOL/p1.i0.threshold1");
        assertThat(without.reasons().get(idle.get("motoneuron/MG/p1.i0.threshold1"))).contains("Cells of the network");
        assertThat(without.reasons()).doesNotHaveDuplicates();
        assertThat(cells(without, "synapses").stream().filter(c -> c.idle() != null).count())
                .as("the synapses that reach these cells").isGreaterThan(cells(all, "synapses").stream()
                        .filter(c -> c.idle() != null).count());
    }

    /** The controls are written by hand, for speed: what a person typed must not become markup. */
    @Test
    void theHtmlOfAFieldEscapesWhatWasTyped() {
        ScreenView.Cell text = new ScreenView.Cell("input/p2.i0.rateSeries", "\"><script>x</script>", null, Field.Kind.TEXT,
                List.of(), 1, "Rate & time <s>", null, null, false, null, false, "row");
        assertThat(FieldHtml.of(text, null, false)).isEqualTo("<input name=\"input/p2.i0.rateSeries\" autocomplete=\"off\""
                + " type=\"text\" class=\"texto\" value=\"&quot;&gt;&lt;script&gt;x&lt;/script&gt;\""
                + " aria-label=\"Rate &amp; time &lt;s&gt;\" aria-describedby=\"dica-row\">");
    }

    @Test
    void theHtmlOfAFieldSaysItsRangeItsChoiceAndWhyItDoesNotCount() {
        ScreenView.Cell number = new ScreenView.Cell("n", "3.0", null, Field.Kind.NUMBER, List.of(), 1, "Number",
                new Field.Range(0.0, 5.0, true, false), "why", false, null, false, "row");
        assertThat(FieldHtml.of(number, 4, false)).contains("data-parado=\"4\"", "data-min=\"0.0\"", "data-max=\"5.0\"",
                "data-min-exclusiva=\"sim\"", "value=\"3.0\"").doesNotContain("disabled");
        assertThat(FieldHtml.of(number, null, true)).contains(" disabled").doesNotContain("data-parado");
        ScreenView.Cell choice = new ScreenView.Cell("c", "b", "b", Field.Kind.CHOICE,
                List.of(new Field.Option("a", "First"), new Field.Option("b", "Second")), 1, "Choice", null, null, true, null, false, "row");
        assertThat(FieldHtml.of(choice, null, false)).contains("data-decide=\"sim\"", "<option value=\"a\">First</option>",
                "<option value=\"b\" selected>Second</option>");
    }

    private static Map<String, String> oneNumberOfEachTable(LegacyEditor editor) {
        Map<String, String> changes = new LinkedHashMap<>();
        for (AllParameters.Topic topic : AllParameters.of(editor).topics()) {
            for (AllParameters.Place place : topic.places()) {
                for (AllParameters.Group group : place.groups()) {
                    if (group.fixed()) {
                        continue;
                    }
                    cells(group.section()).stream().filter(c -> c.kind() == Field.Kind.NUMBER
                                    && !c.name().startsWith("start/") && !c.value().isEmpty()
                                    && (Math.abs(Double.parseDouble(c.value())) > 0.01 || c.name().endsWith(".imax"))
                                    // these reach other fields, have a floor, or are not kept without a
                                    // signal or without a source of the inhibition
                                    && !c.label().contains("refractory") && !c.name().matches("synapse/.*/p2\\..*")
                                    && !c.name().matches(".*\\.(recurrentReference|distanceScale|amp|width|frequency|delay"
                                            + "|twitchTension|contractionTime).*"))
                            .min(java.util.Comparator.comparing(c -> c.idle() != null))
                            .ifPresent(c -> changes.put(c.name(), nudged(c)));
                }
            }
        }
        changes.put("start/p0.i0.duration", Field.formatNumber(editor.save().durationMs() + 10));
        return changes;
    }

    /** The fields show a few digits of a number, and the scenario keeps them all. */
    private static boolean sameNumber(String shown, String typed) {
        if (shown.equals(typed)) {
            return true;
        }
        try {
            double a = Double.parseDouble(shown);
            double b = Double.parseDouble(typed);
            return Math.abs(a - b) <= 0.005 * Math.abs(b);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** Another value inside the range of the field, near the one it has. */
    private static String nudged(ScreenView.Cell c) {
        double v = Double.parseDouble(c.value());
        double less = v == Math.rint(v) && Math.abs(v) >= 2 ? v - 1 : v * 0.875; // some are kept whole
        boolean fits = c.range() == null || c.range().min() == null || less > c.range().min();
        return Field.formatNumber(v == 0 ? 1.5 : fits ? less : v * 1.125);
    }

    private static Map<String, String> valuesOf(LegacyEditor editor) {
        Map<String, String> values = new TreeMap<>();
        for (AllParameters.Topic topic : AllParameters.of(editor).topics()) {
            cellsOf(topic).forEach(c -> values.put(c.name(), c.kind() == Field.Kind.BOOLEAN ? String.valueOf(c.checked())
                    : c.kind() == Field.Kind.CHOICE ? c.selected() : c.kind() == Field.Kind.TEXT || c.value().isEmpty()
                    ? c.value() : Field.formatNumber(Double.parseDouble(c.value()))));
        }
        return values;
    }

    private static List<ScreenView.Cell> cells(AllParameters all, String topic) {
        return cellsOf(all.topics().stream().filter(t -> t.id().equals(topic)).findFirst().orElseThrow());
    }

    private static List<ScreenView.Cell> cellsOf(AllParameters.Topic topic) {
        List<ScreenView.Cell> cells = new ArrayList<>();
        topic.places().forEach(p -> p.groups().stream().filter(g -> !g.fixed()).forEach(g -> cells.addAll(cells(g.section()))));
        return cells;
    }

    private static List<ScreenView.Cell> cells(ScreenView.Section section) {
        return AllParameters.shown(section);
    }

    private static String name(ScreenVisit visit, ScreenView.Cell cell) {
        return name(visit, cell.name());
    }

    private static String name(ScreenVisit visit, String cell) {
        StringBuilder name = new StringBuilder(visit.screen()).append('/');
        visit.chosen().values().forEach(v -> name.append(v).append('/'));
        return name + cell;
    }

    private Scenario scenario(String id) {
        return json.read(SCENARIOS.resolve(id + ".json"), Scenario.class);
    }

    private static LegacyEditor open(Scenario scenario) {
        return LegacyEditor.open(LegacyJson.toConfig(scenario.legacy()), scenario.durationMs(), scenario.stepMs());
    }
}
