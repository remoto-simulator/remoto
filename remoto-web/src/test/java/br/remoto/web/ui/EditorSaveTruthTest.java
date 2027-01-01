package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.editor.Field;
import br.remoto.web.editor.LegacyEditor;
import br.remoto.web.editor.LegacyScreens;
import br.remoto.web.editor.ScreenView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Interface risk 4: "the save writes what nobody typed, and answers Saved."
 *
 * <p>{@code IdleSaveTest} showed that loading and storing a scenario is an identity, but it never
 * called {@code apply(screen)}: the handlers of each screen, which repeat the {@code Action}
 * classes of the original site, were never exercised. Posting every screen of every public
 * scenario back untouched, exactly as the browser sends it, found four rewrites:
 * <ul>
 *   <li>Synapses: reading the synapses rewrote the last row of synaptic dynamics with the key of a
 *       synapse that has none (a depressing synapse saved as one without dynamics);</li>
 *   <li>Motoneurons and Interneurons: the default stored neuron (-1, "the first and the middle")
 *       was posted back as the numbers it resolves to and saved as a fixed choice;</li>
 *   <li>every screen: values with more than ten significant digits were rounded;</li>
 *   <li>Injected Current: a missing signal code was saved as "none".</li>
 * </ul>
 * And what the handlers change on purpose (limits, a longer run) was never said: the page only
 * answered "Saved.". Now {@link EditorController#adjustments} lists every value stored differently
 * from what was posted, and the page shows that list.
 */
class EditorSaveTruthTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");
    private static final Path SOLEUS = SCENARIOS.resolve("legacy-soleus-contraction.json");

    static Stream<Path> scenarios() throws IOException {
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            return files.filter(p -> p.toString().endsWith(".json")).sorted().toList().stream();
        }
    }

    /**
     * A failure names the scenario, the screen, the selection and the value that an untouched save
     * changed: the editor is again writing something nobody typed.
     */
    @ParameterizedTest
    @MethodSource("scenarios")
    void savingAnyScreenUntouchedChangesNothing(Path file) {
        Scenario scenario = new JsonCodec().read(file, Scenario.class);
        Map<String, Object> idle = LegacyJson.toMap(open(scenario).save().config());
        List<String> problems = new ArrayList<>();
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            for (LegacyScreens.MenuItem item : group.items()) {
                if (!item.available()) {
                    continue;
                }
                for (Map<String, String> selection : selections(scenario, item.id())) {
                    LegacyEditor editor = open(scenario);
                    Map<String, String> form = asPosted(editor.view(item.id(), selection));
                    List<String> errors = editor.apply(item.id(), selection, form);
                    LegacyEditor.Saved saved = editor.save();
                    String where = item.id() + " " + selection + ": ";
                    errors.forEach(e -> problems.add(where + "refused: " + e));
                    diff(idle, LegacyJson.toMap(saved.config())).forEach(d -> problems.add(where + d));
                    EditorController.adjustments(scenario, item.id(), selection, form, saved)
                            .forEach(a -> problems.add(where + "reported as changed: " + a));
                }
            }
        }
        assertThat(problems)
                .as("saving a screen of %s without typing anything changed the scenario, or said it did",
                        file.getFileName())
                .isEmpty();
    }

    /**
     * A failure means a neuron chosen for stored signals on the Motoneurons screen is lost again when
     * the Neural Elements screen is saved, as the original NetworkAction did on every save.
     */
    @Test
    void savingTheNetworkKeepsTheStoredNeuron() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        Map<String, String> pool = Map.of("pool", "SOL");
        Scenario chosen = post(scenario, "motoneuron", pool,
                Map.of("S — Index of MNs that will have signals stored (1)", "5"));
        Scenario afterNetwork = post(chosen, "network", Map.of(), Map.of());

        assertThat(storedNeurons(afterNetwork).get("SOL:S"))
                .as("the stored motoneuron 5 of the S type must survive a save of another screen")
                .isEqualTo(List.of(5, -1));
    }

    /**
     * A failure means the page again answers "Saved." while the handler stored something else
     * than what was typed: here a quantity above the 1000 neurons per type the model allows.
     */
    @Test
    void aLimitedValueIsReported() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        LegacyEditor editor = open(scenario);
        ScreenView view = editor.view("network", Map.of());
        Map<String, String> form = asPosted(view);
        form.put(cellInGroup(view, "Motoneurons of the soleus (SOL)", "S", "Quantity").name(), "5000");
        assertThat(editor.apply("network", Map.of(), form)).isEmpty();
        LegacyEditor.Saved saved = editor.save();

        assertThat(EditorController.adjustments(scenario, "network", Map.of(), form, saved))
                .as("5000 neurons were typed and 1000 were saved; the page must say so")
                .singleElement().asString().contains("5000").contains("1000")
                .as("and which pool: the row says only the type, the group says the pool").contains("(SOL)");
    }

    /**
     * The name of a tract follows its number of axons (issue #274), and the fields before and after a save are matched by
     * their labels. A failure means that a value limited by the save that changes the name goes unreported.
     */
    @Test
    void aLimitedValueIsReportedAlsoWhenTheTractChangesItsName() {
        Scenario whole = new JsonCodec().read(Path.of("..", "scenarios", "maximal-contraction-triceps.json"), Scenario.class);
        LegacyEditor fewer = open(whole);
        Map<String, String> axons = asPosted(fewer.view("input", Map.of()));
        axons.put(nameOf(fewer.view("input", Map.of()), "Descending command of the triceps surae (CM_ext) — Axons"), "400");
        assertThat(fewer.apply("input", Map.of(), axons)).isEmpty();
        LegacyEditor.Saved few = fewer.save();
        Scenario scenario = new Scenario(whole.id(), whole.name(), whole.description(), whole.schemaVersion(), whole.seed(),
                few.durationMs(), few.stepMs(), whole.engine(), LegacyJson.toMap(few.config()));
        LegacyEditor editor = open(scenario);
        ScreenView view = editor.view("input", Map.of());
        Map<String, String> form = asPosted(view);
        form.put(nameOf(view, "Direct corticomotor (CM_ext) — Axons"), "6000");
        assertThat(editor.apply("input", Map.of(), form)).isEmpty();

        assertThat(EditorController.adjustments(scenario, "input", Map.of(), form, editor.save()))
                .as("6000 axons were typed and 5000 were saved, and the tract has the name of the whole command now")
                .anySatisfy(a -> assertThat(a).contains("Descending command of the triceps surae (CM_ext)", "6000", "5000"));
    }

    /**
     * Interface risk 11: no field said which values it accepts. A failure means a duration of 0 (no
     * run at all) is saved again, or is refused without the message saying which values are valid.
     */
    @Test
    void aValueOutsideTheDeclaredRangeIsRefusedWithTheRange() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        String label = labelContaining(scenario, "start", Map.of(), "Duration");
        LegacyEditor editor = open(scenario);
        ScreenView view = editor.view("start", Map.of());
        assertThat(cell(view, label).range()).as("the duration declares its range on the screen").isNotNull();
        Map<String, String> form = asPosted(view);
        form.put(nameOf(view, label), "0");

        assertThat(editor.apply("start", Map.of(), form))
                .as("a duration of 0 must be refused, and the message must say the valid values")
                .singleElement().asString().contains("0").contains(cell(view, label).range().text());
    }

    /**
     * A failure means the connectivity of a synapse accepts a negative percentage again, or refuses
     * more than 100: the original site accepted that, the engine reads it as a probability of 1
     * (always connected), and the golden master of the editor posts 100.001.
     */
    @Test
    void connectivityIsNeverNegative() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        List<ScreenView.Cell> cells = selections(scenario, "synapse").stream()
                .flatMap(sel -> open(scenario).view("synapse", sel).sections().stream())
                .flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                .filter(c -> c.label().contains(" — Connectivity")).toList();
        assertThat(cells).as("the soleus scenario has synapses").isNotEmpty();
        assertThat(cells).allSatisfy(c -> {
            assertThat(c.range().contains(-1)).as("%s refuses a negative percentage", c.label()).isFalse();
            assertThat(c.range().contains(150)).as("%s accepts what the original accepted", c.label()).isTrue();
        });
    }

    /**
     * A failure means an inactive nerve lengthens the run again (it sends no pulse), or an active one
     * lengthens it without the page saying so.
     */
    @Test
    void onlyAnActiveNerveLengthensTheRunAndThePageSaysSo() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        String stop = labelContaining(scenario, "stimulation", Map.of(), "Stop", "PTN");
        String active = labelContaining(scenario, "stimulation", Map.of(), "Active", "PTN");
        double longer = scenario.durationMs() + 500;

        Scenario inactive = post(scenario, "stimulation", Map.of(), Map.of(stop, Field.formatNumber(longer)));
        assertThat(inactive.durationMs())
                .as("an inactive nerve sends no pulse, and its stop time must not lengthen the run")
                .isEqualTo(scenario.durationMs());

        LegacyEditor editor = open(scenario);
        ScreenView view = editor.view("stimulation", Map.of());
        Map<String, String> form = asPosted(view);
        form.put(nameOf(view, stop), Field.formatNumber(longer));
        form.put(nameOf(view, active), "true");
        assertThat(editor.apply("stimulation", Map.of(), form)).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        assertThat(saved.durationMs()).isEqualTo(longer);
        assertThat(EditorController.adjustments(scenario, "stimulation", Map.of(), form, saved))
                .as("the run went from %s to %s ms on another screen; the page must say so",
                        scenario.durationMs(), longer)
                .anySatisfy(a -> assertThat(a).contains(Field.formatNumber(longer)));
    }

    /**
     * The audit listed "the tract modulation is erased for good when Active is unchecked". Measured
     * here: DESCENDING_COMMANDS is written from every tract, active or not, so unchecking and checking
     * again keeps the signal. A failure means that changed and the modulation is lost.
     */
    @Test
    void uncheckingATractKeepsItsModulation() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        String active = labelContaining(scenario, "input", Map.of(), "Active", "CM_ext");
        String signal = labelContaining(scenario, "input", Map.of(), "Modulation", "CM_ext");
        String peak = labelContaining(scenario, "input", Map.of(), "Peak", "CM_ext");
        Scenario modulated = post(scenario, "input", Map.of(), Map.of(signal, "sine", peak, "10"));
        Scenario off = post(modulated, "input", Map.of(), Map.of(active, "false"));
        Scenario on = post(off, "input", Map.of(), Map.of(active, "true"));

        LegacyEditor editor = open(on);
        ScreenView view = editor.view("input", Map.of());
        assertThat(cell(view, signal).selected()).as("modulating signal after off and on again").isEqualTo("sine");
        assertThat(cell(view, peak).value()).as("peak after off and on again").isEqualTo("10.0");
    }

    // ------------------------------------------------------------------ support

    private static LegacyEditor open(Scenario s) {
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    /**
     * The validation refuses a name it does not know (issue #183). A failure means a screen offers a
     * name that the list of accepted ones lacks: the scenario would be saved and then refused by the
     * run. Each option of each choice is chosen once per screen, on the first item that has it.
     */
    @Test
    void everyOptionTheScreensOfferIsAcceptedByTheValidation() {
        Scenario scenario = new JsonCodec().read(SOLEUS, Scenario.class);
        List<String> problems = new ArrayList<>();
        TreeSet<String> chosen = new TreeSet<>();
        TreeSet<String> seen = new TreeSet<>();
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            for (LegacyScreens.MenuItem item : group.items()) {
                if (!item.available()) {
                    continue;
                }
                for (Map<String, String> selection : selections(scenario, item.id())) {
                    ScreenView view = open(scenario).view(item.id(), selection);
                    for (ScreenView.Cell c : view.sections().stream().flatMap(x -> x.rows().stream())
                            .flatMap(r -> r.cells().stream()).filter(c -> c.kind() == Field.Kind.CHOICE).toList()) {
                        String field = c.label().substring(c.label().lastIndexOf(" — ") + 1);
                        for (Field.Option option : c.options()) {
                            if (!seen.add(item.id() + field + "=" + option.value())) {
                                continue;
                            }
                            LegacyEditor editor = open(scenario);
                            Map<String, String> form = asPosted(view);
                            form.put(c.name(), option.value());
                            if (!editor.apply(item.id(), selection, form).isEmpty()) {
                                continue; // the screen itself asks for something else, such as the width of a pulse
                            }
                            chosen.add(option.value());
                            LegacyJson.problems(LegacyJson.toMap(editor.save().config()))
                                    .forEach(e -> problems.add(item.id() + " " + c.label() + ": " + e));
                        }
                    }
                }
            }
        }
        assertThat(problems).isEmpty();
        assertThat(chosen).as("the options were in fact chosen").contains("hill", "raikova", "distributionMoments",
                "mnModelContinuous", "spindleModelProchazka", "pendulum", "rate", "P", "F", "charge", "neighbors");
    }

    /** Posts a screen as the browser would, with some values changed (by cell label), and saves. */
    private static Scenario post(Scenario s, String screen, Map<String, String> selection,
                                 Map<String, String> changes) {
        LegacyEditor editor = open(s);
        ScreenView view = editor.view(screen, selection);
        Map<String, String> form = asPosted(view);
        changes.forEach((label, value) -> {
            String name = nameOf(view, label);
            if (cell(view, label).kind() == Field.Kind.BOOLEAN && !"true".equals(value)) {
                form.remove(name);
            } else {
                form.put(name, value);
            }
        });
        assertThat(editor.apply(screen, selection, form)).as("errors saving %s", screen).isEmpty();
        LegacyEditor.Saved saved = editor.save();
        return new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), saved.durationMs(),
                saved.stepMs(), s.engine(), LegacyJson.toMap(saved.config()));
    }

    private static ScreenView.Cell cell(ScreenView view, String label) {
        return view.sections().stream().flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                .filter(c -> c.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("no field " + label));
    }

    /**
     * The cell of one field of one item inside a titled group of a list screen. The Neural Elements
     * screen names the pool in the group title ("Motoneurons of the soleus (SOL)") since 01/12/2026,
     * not in each row, so the pool is found by the group and the type by the row.
     */
    private static ScreenView.Cell cellInGroup(ScreenView view, String group, String item, String field) {
        for (ScreenView.Section section : view.sections()) {
            String current = null;
            for (ScreenView.Row row : section.rows()) {
                if (row.header()) {
                    current = row.label();
                    continue;
                }
                if (!group.equals(current)) {
                    continue;
                }
                for (ScreenView.Cell c : row.cells()) {
                    if (c.label().startsWith(item + " ") && c.label().endsWith(" — " + field)) {
                        return c;
                    }
                }
            }
        }
        throw new AssertionError("no " + field + " of " + item + " in the group " + group);
    }
    private static String nameOf(ScreenView view, String label) {
        return cell(view, label).name();
    }

    private static String labelContaining(Scenario s, String screen, Map<String, String> selection, String field,
                                          String... item) {
        return open(s).view(screen, selection).sections().stream().flatMap(x -> x.rows().stream())
                .flatMap(r -> r.cells().stream()).map(ScreenView.Cell::label)
                .filter(l -> l.contains(" — " + field) && Stream.of(item).allMatch(l.split(" — ")[0]::contains))
                .findFirst().orElseThrow(() -> new AssertionError("no " + field + " of " + String.join(" ", item)));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> storedNeurons(Scenario s) {
        Map<String, Object> settings = (Map<String, Object>) s.legacy().get("settings");
        return settings == null ? Map.of() : (Map<String, Object>) settings.getOrDefault("storedNeurons", Map.of());
    }

    private static List<Map<String, String>> selections(Scenario s, String screen) {
        List<Map<String, String>> out = new ArrayList<>();
        expand(s, screen, new LinkedHashMap<>(), 0, out);
        return out;
    }

    private static void expand(Scenario s, String screen, Map<String, String> selection, int depth,
                               List<Map<String, String>> out) {
        ScreenView view = open(s).view(screen, selection);
        if (depth >= view.selectors().size() || out.size() > 40) {
            out.add(new LinkedHashMap<>(selection));
            return;
        }
        ScreenView.Selector selector = view.selectors().get(depth);
        if (selector.options().isEmpty()) {
            expand(s, screen, selection, depth + 1, out);
        }
        for (Field.Option option : selector.options()) {
            Map<String, String> next = new LinkedHashMap<>(selection);
            next.put(selector.name(), option.value());
            expand(s, screen, next, depth + 1, out);
        }
    }

    /** What the browser posts for a form nobody touched. */
    static Map<String, String> asPosted(ScreenView view) {
        Map<String, String> form = new LinkedHashMap<>();
        for (ScreenView.Section section : view.sections()) {
            for (ScreenView.Row row : section.rows()) {
                for (ScreenView.Cell c : row.cells()) {
                    switch (c.kind()) {
                        case BOOLEAN -> {
                            if (c.checked()) {
                                form.put(c.name(), "true");
                            }
                        }
                        case CHOICE -> form.put(c.name(), c.selected());
                        default -> form.put(c.name(), c.value());
                    }
                }
            }
        }
        return form;
    }

    @SuppressWarnings("unchecked")
    private static List<String> diff(Map<String, Object> before, Map<String, Object> after) {
        List<String> out = new ArrayList<>();
        Map<String, Object> a = (Map<String, Object>) before.get("tables");
        Map<String, Object> b = (Map<String, Object>) after.get("tables");
        for (String name : new TreeSet<>(a.keySet())) {
            List<List<Object>> ra = (List<List<Object>>) ((Map<String, Object>) a.get(name)).get("rows");
            List<List<Object>> rb = b.containsKey(name)
                    ? (List<List<Object>>) ((Map<String, Object>) b.get(name)).get("rows") : null;
            List<String> columns = (List<String>) ((Map<String, Object>) a.get(name)).get("columns");
            if (ra == null || rb == null || ra.size() != rb.size()) {
                if (!Objects.equals(ra == null ? null : ra.size(), rb == null ? null : rb.size())) {
                    out.add(name + ": rows " + (ra == null ? 0 : ra.size()) + " -> " + (rb == null ? 0 : rb.size()));
                }
                continue;
            }
            for (int i = 0; i < ra.size(); i++) {
                for (int j = 0; j < Math.min(ra.get(i).size(), rb.get(i).size()); j++) {
                    String column = columns != null && j < columns.size() ? columns.get(j) : "col" + j;
                    Object x = ra.get(i).get(j);
                    Object y = rb.get(i).get(j);
                    boolean same = x instanceof Number p && y instanceof Number q
                            ? p.doubleValue() == q.doubleValue() : Objects.equals(x, y);
                    if (!same && !"DT_CONFIGURATION".equals(column)) {
                        out.add(name + " row " + i + " " + column + ": " + x + " -> " + y);
                    }
                }
            }
        }
        Map<String, Object> sa = (Map<String, Object>) before.get("settings");
        Map<String, Object> sb = (Map<String, Object>) after.get("settings");
        if (!String.valueOf(sorted(sa)).equals(String.valueOf(sorted(sb)))) {
            out.add("settings: " + sorted(sa) + " -> " + sorted(sb));
        }
        return out;
    }

    private static Object sorted(Object o) {
        if (o instanceof Map<?, ?> m) {
            Map<String, Object> t = new TreeMap<>();
            m.forEach((k, v) -> t.put(String.valueOf(k), sorted(v)));
            return t;
        }
        return o;
    }
}
