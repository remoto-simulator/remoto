package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.editor.ScenarioParameters.Block;
import br.remoto.web.editor.ScenarioParameters.Parameter;
import br.remoto.web.editor.ScenarioParameters.Screen;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The table of the parameters of a scenario (issue #225) is read through the screens of the editor and
 * compared by the key of each parameter. What has to hold is that nothing is left out, that a key names
 * one parameter, and that a value that changes in the scenario changes in the table, there and only
 * there. No value of a public scenario is written here: they change with the calibration.
 */
class ScenarioParametersTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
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
    void everyPublicScenarioIsReadWithOneKeyForEachParameter() throws IOException {
        List<Path> files;
        try (Stream<Path> list = Files.list(SCENARIOS)) {
            files = list.filter(f -> f.toString().endsWith(".json")).sorted().toList();
        }
        assertThat(files).as("the public scenarios").isNotEmpty();
        for (Path file : files) {
            Scenario scenario = json.read(file, Scenario.class);
            ScenarioParameters read = ScenarioParameters.of(scenario, json);
            List<String> keys = new ArrayList<>();
            for (Screen screen : read.screens()) {
                assertThat(screen.blocks()).as("%s: nothing of the screen %s", file, screen.id()).isNotEmpty();
                screen.blocks().forEach(b -> b.parameters().forEach(p -> keys.add(b.key() + "/" + p.key())));
            }
            assertThat(keys).as("%s: with a repeated key, two parameters would be compared as one", file)
                    .doesNotHaveDuplicates();
            assertThat(read.seed()).isEqualTo(scenario.seed());
            assertThat(read.summary()).flatExtracting(ScenarioParameters.Topic::lines)
                    .extracting(ScenarioParameters.Line::name).as("%s: a line without its text shows the key", file)
                    .noneMatch(name -> name.startsWith("parameters."));
        }
    }

    /** One change for each way the screens lay out their fields: by type of unit, by item, and of all pools. */
    @Test
    void aValueThatChangesInTheScenarioChangesInTheTableAndNothingElseDoes() {
        assertThat(changed("motoneuron", Map.of("pool", "MG"), "threshold1", "7.125"))
                .containsExactly("motoneuron/MG/p1/threshold1");
        assertThat(changed("synapse", Map.of("pool", "SOL", "typePre", "all", "typePos", "all"), "gmax", "123.5"))
                .hasSize(1).allMatch(k -> k.startsWith("synapse/SOL/all/all/p0/") && k.endsWith("/gmax"));
        assertThat(changed("motoneuron", Map.of("pool", "SOL"), "value", "6.5"))
                .as("a block of all pools is in the table once, and not once for each pool").hasSize(1)
                .allMatch(k -> k.startsWith("motoneuron//p"));
        // the lists of cells of the pools have the same rows, told apart by the title of the pool. The
        // number of cells also moves what depends on it on the motoneurons screen of that pool
        List<String> cells = changed("network", Map.of(), "quantity", "77");
        assertThat(cells).filteredOn(k -> k.startsWith("network/")).hasSize(1).allMatch(k -> k.endsWith("/quantity"));
        assertThat(cells).filteredOn(k -> !k.startsWith("network/")).allMatch(k -> k.startsWith("motoneuron/SOL/"));
    }

    /**
     * Whatever a public scenario keeps in its settings is in the table: each one is changed, or taken
     * out, and the table has to change. A list of numbers is changed too: the twitch of Raikova and
     * Aladjov that the legacy scenarios keep is the one the engine has without it, so that taking it out
     * changes nothing. A setting that no screen edits belongs in
     * {@link LegacyScreens#onlyInTheFile}, or two scenarios that differ in it would look the same.
     */
    @Test
    void everySettingOfThePublicScenariosIsInTheTable() throws IOException {
        Map<String, List<Setting>> settings = new java.util.TreeMap<>();
        try (Stream<Path> list = Files.list(SCENARIOS)) {
            for (Path file : list.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String id = file.getFileName().toString().replace(".json", "");
                if (legacy(id).get("settings") instanceof Map<?, ?> kept) {
                    settings(id, kept, List.of(), settings);
                }
            }
        }
        assertThat(settings).as("the settings of the public scenarios").hasSizeGreaterThan(40);
        Map<String, Map<String, String>> tables = new java.util.HashMap<>();
        List<String> hidden = new ArrayList<>();
        settings.forEach((name, found) -> {
            if (found.stream().limit(6).noneMatch(one -> inTheTable(one, tables))) {
                hidden.add(name + ", as in " + found.get(0).scenario());
            }
        });
        assertThat(hidden).as("settings that change the scenario and not the table").isEmpty();
    }

    private record Setting(String scenario, List<String> path) {
    }

    /** The settings by their path, with the pools, the nerves and the tracts under one name. */
    private static void settings(String id, Map<?, ?> kept, List<String> path, Map<String, List<Setting>> found) {
        kept.forEach((key, value) -> {
            List<String> here = new ArrayList<>(path);
            here.add(String.valueOf(key));
            if (value instanceof Map<?, ?> more && !more.isEmpty()) {
                settings(id, more, here, found);
            } else {
                String name = here.stream().map(k -> k.matches("[A-Z]{2,3}(:.*)?|IN_.*") ? "*" : k)
                        .collect(java.util.stream.Collectors.joining("."));
                found.computeIfAbsent(name, n -> new ArrayList<>()).add(new Setting(id, here));
            }
        });
    }

    @SuppressWarnings("unchecked")
    private boolean inTheTable(Setting setting, Map<String, Map<String, String>> tables) {
        Map<String, String> before = tables.computeIfAbsent(setting.scenario(), id -> values(scenario(id)));
        String last = setting.path().get(setting.path().size() - 1);
        for (double factor : new double[]{1.02, 0.98, 0}) {
            Map<String, Object> legacy = legacy(setting.scenario());
            Map<String, Object> place = (Map<String, Object>) legacy.get("settings");
            for (String key : setting.path().subList(0, setting.path().size() - 1)) {
                place = (Map<String, Object>) place.get(key);
            }
            if (factor != 0 && place.get(last) instanceof Number n && !(n instanceof Integer)) {
                place.put(last, n.doubleValue() == 0 ? 0.5 : n.doubleValue() * factor);
            } else if (factor != 0 && place.get(last) instanceof List<?> numbers && !numbers.isEmpty()
                    && numbers.stream().allMatch(Number.class::isInstance)) {
                place.put(last, numbers.stream().map(n -> ((Number) n).doubleValue() * factor).toList());
            } else {
                place.remove(last);
            }
            Scenario s = scenario(setting.scenario());
            try {
                if (!values(new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(),
                        s.durationMs(), s.stepMs(), s.engine(), legacy)).equals(before)) {
                    return true;
                }
            } catch (IllegalArgumentException refused) {
                // the engine refuses the scenario without it, or with that value: the next change says
            }
        }
        return false;
    }

    /** A copy of what the engine reads from a public scenario. */
    @SuppressWarnings("unchecked")
    private Map<String, Object> legacy(String id) {
        return json.fromBytes(json.toBytes(scenario(id).legacy()), Map.class);
    }

    /** What the table takes from the first pool is the same in the others. */
    @Test
    void aBlockOfAllPoolsHasTheSameValuesInEveryPool() {
        LegacyEditor editor = editor(scenario("legacy-full-model"));
        int checked = 0;
        for (String screen : List.of("motoneuron", "interneuron", "sensory", "motorunit", "synapse")) {
            List<ScreenView> pools = editor.view(screen, Map.of()).selectors().get(0).options().stream()
                    .map(o -> editor.view(screen, Map.of("pool", o.value()))).toList();
            for (int p = 0; p < pools.get(0).sections().size(); p++) {
                if (LegacyScreens.find(screen).orElseThrow().shared(p)) {
                    int part = p;
                    assertThat(pools).extracting(v -> v.sections().get(part).rows()).as("%s, block %d", screen, p)
                            .containsOnly(pools.get(0).sections().get(p).rows());
                    checked++;
                }
            }
        }
        assertThat(checked).as("blocks of all pools found").isGreaterThanOrEqualTo(5);
    }

    /** The healthy subject and the demyelinated one of the same task differ in the motor axons, and in no other thing. */
    @Test
    void aHealthySubjectAndADemyelinatedOneDifferOnlyInTheirMotorAxons() {
        List<String> differ = differences(values(scenario("legacy-force-task")),
                values(scenario("legacy-force-task-demyelinated")));
        assertThat(differ).isNotEmpty().allMatch(k -> k.startsWith("motoneuron/")
                && (k.endsWith("/axonVelocity1") || k.endsWith("/velocityGaussian")));
    }

    @Test
    void theSummaryGivesTheRangeOfTheUnitsOnlyWhenTheyGoOneWay() {
        List<String> types = List.of("S", "FR", "FF");
        assertThat(ParameterSummary.range(types, List.of("44", "51", "52"), List.of("51", "52", "53")))
                .isEqualTo("44 – 53");
        assertThat(ParameterSummary.range(types, List.of("18", "12.4", "12.2"), List.of("12.4", "12.2", "12")))
                .isEqualTo("18 – 12");
        assertThat(ParameterSummary.range(types, List.of("110", "73.5", "82.3"), List.of("100", "55.5", "56.9")))
                .as("the FF units begin above the end of the FR ones: 110 – 56.9 would hide it")
                .isEqualTo("S 110 – 100, FR 73.5 – 55.5, FF 82.3 – 56.9");
        assertThat(ParameterSummary.range(types, List.of("1", "1", "1"), List.of("1", "1", "1"))).isEqualTo("1");
        assertThat(ParameterSummary.gaussian("48.5 3.3 44 53")).isEqualTo("44 – 53 (48.5 ± 3.3)");
    }

    /** The name of a tract follows its number of axons (issue #274): with the name in the key, two scenarios would not be lined up. */
    @Test
    void aTractHasOneKeyWhicheverItsName() {
        Scenario scenario = scenario("maximal-contraction-triceps");
        LegacyEditor editor = editor(scenario);
        Map<String, String> form = new LinkedHashMap<>();
        editor.view("input", Map.of()).sections().forEach(s -> s.rows().forEach(r -> r.cells().forEach(c -> {
            if (c.kind() != Field.Kind.BOOLEAN || c.checked()) {
                form.put(c.name(), c.label().equals("Descending command of the triceps surae (CM_ext) — Axons") ? "400"
                        : c.selected() == null ? c.value() : c.selected());
            }
        })));
        assertThat(editor.apply("input", Map.of(), form)).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        Scenario few = new Scenario(scenario.id(), scenario.name(), scenario.description(), scenario.schemaVersion(), scenario.seed(),
                saved.durationMs(), saved.stepMs(), scenario.engine(), LegacyJson.toMap(saved.config()));
        assertThat(items(scenario)).contains("Descending command of the triceps surae (CM_ext)").doesNotContain("Direct corticomotor (CM_ext)");
        assertThat(items(few)).contains("Direct corticomotor (CM_ext)").doesNotContain("Descending command of the triceps surae (CM_ext)");
        assertThat(differences(values(scenario), values(few))).filteredOn(k -> k.startsWith("input/"))
                .containsExactly("input//p0/CM_ext/quantity");
    }

    private List<String> items(Scenario scenario) {
        return ScenarioParameters.of(scenario, json).screens().stream().filter(s -> s.id().equals("input"))
                .flatMap(s -> s.blocks().stream()).flatMap(b -> b.parameters().stream()).map(Parameter::item).distinct().toList();
    }

    /** The types without the Gaussian keep their own velocities, whichever type has it. */
    @Test
    void theSummaryGivesTheVelocitiesOfTheGaussianToTheTypeThatHasIt() {
        String before = summary(scenario("legacy-full-model"), "afferentVelocity");
        assertThat(before).doesNotContain("±").contains("Ia ").contains("Ib ").contains("II ");
        Scenario drawn = edited("sensory", Map.of("pool", "SOL"), "velocityGaussian", "50 4 40 60").after();
        String soleus = summary(drawn, "afferentVelocity").replaceFirst("; .*", "").replace("SOL: ", "");
        assertThat(soleus).startsWith("Ia 40 – 60 (50 ± 4), Ib ");
        assertThat(before).as("Ib and II are as they were").contains(soleus.substring(soleus.indexOf("Ib ")));
    }

    /** A row of the three types of afferent fiber does not say that Ib and II have no effect when only Ia has none. */
    @Test
    void aRowSaysWhichOfItsTypesHaveNoEffect() {
        Scenario drawn = edited("sensory", Map.of("pool", "SOL"), "velocityGaussian", "50 4 40 60").after();
        assertThat(velocity(drawn, "SOL").idle()).isNotNull();
        assertThat(velocity(drawn, "SOL").idleIn()).isEqualTo("Ia");
        assertThat(velocity(drawn, "MG").idle()).isNull();
        assertThat(velocity(drawn, "MG").idleIn()).isNull();
    }

    private Parameter velocity(Scenario scenario, String pool) {
        return ScenarioParameters.of(scenario, json).screens().stream().filter(s -> s.id().equals("sensory"))
                .flatMap(s -> s.blocks().stream()).filter(b -> b.key().startsWith("sensory/" + pool + "/"))
                .flatMap(b -> b.parameters().stream()).filter(p -> p.key().equals("axonVelocity1"))
                .findFirst().orElseThrow();
    }

    /** A choice whose stored value is not among its options is shown as a dash, which would hide the value. */
    @Test
    void noPublicScenarioHasASignalThatTheEditorDoesNotKnow() throws IOException {
        try (Stream<Path> list = Files.list(SCENARIOS)) {
            for (Path file : list.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                LegacyEditor editor = editor(json.read(file, Scenario.class));
                for (String screen : List.of("stimulation", "input", "injectedCurrent", "joint")) {
                    assertThat(editor.view(screen, Map.of()).sections()).as("%s, %s", file, screen)
                            .flatExtracting(ScreenView.Section::rows).flatExtracting(ScreenView.Row::cells)
                            .filteredOn(c -> ScenarioParameters.accessor(c).equals("cdSignal"))
                            .extracting(ScreenView.Cell::selected).doesNotContain(Field.KEEP);
                }
            }
        }
    }

    private String summary(Scenario scenario, String key) {
        return ScenarioParameters.of(scenario, json).summary().stream().flatMap(t -> t.lines().stream())
                .filter(l -> l.key().equals(key)).findFirst().orElseThrow().value();
    }

    @Test
    void numbersAreWrittenWithoutZerosThatSayNothing() {
        assertThat(ScenarioParameters.number("44.0")).isEqualTo("44");
        assertThat(ScenarioParameters.number("0.0")).isEqualTo("0");
        assertThat(ScenarioParameters.number("1.0E-4")).isEqualTo("0.0001");
        assertThat(ScenarioParameters.number("12000.0")).isEqualTo("12000");
        assertThat(ScenarioParameters.number("0 0; 1000 2.5")).isEqualTo("0 0; 1000 2.5");
    }

    private Scenario scenario(String id) {
        return json.read(SCENARIOS.resolve(id + ".json"), Scenario.class);
    }

    private LegacyEditor editor(Scenario scenario) {
        LegacyConfig config = json.fromBytes(json.toBytes(scenario.legacy()), LegacyConfig.class);
        return LegacyEditor.open(config, scenario.durationMs(), scenario.stepMs());
    }

    /** The keys that differ after an edit. */
    private List<String> changed(String screen, Map<String, String> selection, String property, String value) {
        Edit edit = edited(screen, selection, property, value);
        return differences(values(edit.before()), values(edit.after()));
    }

    private record Edit(Scenario before, Scenario after) {
    }

    /** The full model, and the same after the first field of a property is edited and saved on a screen. */
    @SuppressWarnings("unchecked")
    private Edit edited(String screen, Map<String, String> selection, String property, String value) {
        Scenario before = scenario("legacy-full-model");
        LegacyEditor editor = editor(before);
        Map<String, String> form = new LinkedHashMap<>();
        boolean set = false;
        for (ScreenView.Section section : editor.view(screen, selection).sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell cell : row.cells()) {
                    boolean here = !set && ScenarioParameters.accessor(cell).equals(property);
                    set |= here;
                    if (cell.kind() != Field.Kind.BOOLEAN || cell.checked()) {
                        form.put(cell.name(), here ? value : cell.selected() == null ? cell.value() : cell.selected());
                    }
                }
            }
        }
        assertThat(set).as("the screen %s has a field %s", screen, property).isTrue();
        assertThat(editor.apply(screen, selection, form)).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        Map<String, Object> legacy = json.fromBytes(json.toBytes(saved.config()), Map.class);
        Scenario after = new Scenario(before.id(), before.name(), before.description(), before.schemaVersion(),
                before.seed(), saved.durationMs(), saved.stepMs(), before.engine(), legacy);
        return new Edit(before, after);
    }

    private Map<String, String> values(Scenario scenario) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Screen screen : ScenarioParameters.of(scenario, json).screens()) {
            for (Block block : screen.blocks()) {
                for (Parameter parameter : block.parameters()) {
                    values.put(block.key() + "/" + parameter.key(), parameter.value());
                }
            }
        }
        return values;
    }

    private static List<String> differences(Map<String, String> a, Map<String, String> b) {
        TreeSet<String> keys = new TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        return keys.stream().filter(k -> !java.util.Objects.equals(a.get(k), b.get(k))).toList();
    }
}
