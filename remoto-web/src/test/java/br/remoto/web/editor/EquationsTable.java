package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.storage.JsonCodec;
import br.remoto.web.i18n.Messages;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What the page of the equations of the guide (guide/equations/, issue #228) says of each parameter,
 * read from the code: its name and unit in the editor, its key in the file of a scenario, its value in
 * the reference scenario and the choices under which the engine reads it.
 *
 * <p>The key is found by changing the field as a person does and looking at what the save wrote.
 */
final class EquationsTable {

    static final Path SCENARIOS = Path.of("..", "scenarios");
    /**
     * The scenario the values are of. It is read without its settings, so that a choice kept outside
     * the tables of the original has the value of a file that does not say it.
     */
    static final String REFERENCE = "legacy-full-model";

    /** A scenario with spike trains imported from a file, whose field only such a scenario has. */
    private static final String TRAINS = "legacy-imported-spike-trains";

    /** A parameter of the page; {@code file} when no screen edits it. */
    record Row(String id, String name, String unit, String key, String value, String condition, boolean file) {
    }

    /** A field of a scenario, with the item it edits. */
    private record Place(ScreenView.Cell cell, Field field, Object item, String name, String type, boolean file) {
    }

    private static final JsonCodec JSON = new JsonCodec();
    private static final String NONE = "—";
    /** The keys already found: they are the same in every language. */
    private static final Map<String, String> KEYS = new java.util.concurrent.ConcurrentHashMap<>();

    private EquationsTable() {
    }

    /** Every parameter, by id, in a language. */
    static Map<String, Row> of(Locale language) throws IOException {
        LocaleContextHolder.setLocale(language);
        try {
            Scenario reference = JSON.read(SCENARIOS.resolve(REFERENCE + ".json"), Scenario.class);
            Map<String, Row> rows = new TreeMap<>(rows(reference, true, Set.of()));
            // what the reference does not have: the spike trains imported from a file
            rows(JSON.read(SCENARIOS.resolve(TRAINS + ".json"), Scenario.class), false, rows.keySet()).forEach(rows::putIfAbsent);
            return rows;
        } finally {
            LocaleContextHolder.resetLocaleContext();
        }
    }

    private static Map<String, Row> rows(Scenario scenario, boolean reference, Set<String> known) {
        LegacyConfig config = JSON.fromBytes(JSON.toBytes(scenario.legacy()), LegacyConfig.class);
        if (reference) {
            config = new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), Map.of());
        }
        LegacyEditor editor = LegacyEditor.open(config, scenario.durationMs(), scenario.stepMs());
        Map<String, List<Place>> places = places(editor);
        List<ScreenView.Cell> choices = places.values().stream().flatMap(List::stream).map(Place::cell)
                .filter(c -> c.kind() == Field.Kind.CHOICE).toList();
        places.keySet().removeAll(known);
        Map<String, Row> rows = new TreeMap<>();
        LegacyConfig start = config;
        places.forEach((id, of) -> {
            String[] name = name(of);
            rows.put(id, new Row(id, name[0], name[1], KEYS.computeIfAbsent(id, k -> keys(start, scenario, of, choices)), reference ? value(of) : NONE,
                    condition(id, of), of.stream().allMatch(Place::file)));
        });
        return rows;
    }

    /** Every field of the page with all the parameters, by the id of its parameter. */
    private static Map<String, List<Place>> places(LegacyEditor editor) {
        Map<String, List<Place>> places = new LinkedHashMap<>();
        Configuration conf = editor.configuration();
        for (AllParameters.Topic topic : AllParameters.of(editor).topics()) {
            for (AllParameters.Place place : topic.places()) {
                for (AllParameters.Group group : place.groups()) {
                    ScreenView.Section section = group.section();
                    LegacyScreen screen = group.fixed() ? LegacyScreens.onlyInTheFile(group.screen()).orElseThrow()
                            : LegacyScreens.find(group.screen()).orElseThrow();
                    for (ScreenView.Row row : section.rows()) {
                        if (row.header()) {
                            continue;
                        }
                        boolean list = section.layout() == ScreenView.Layout.LIST;
                        for (int c = 0; c < row.cells().size(); c++) {
                            if (list && !section.order().contains(c)) {
                                continue;
                            }
                            ScreenView.Cell cell = row.cells().get(c);
                            String[] at = cell.name().substring(cell.name().lastIndexOf('/') + 1).split("\\.");
                            LegacyScreen.Part part = screen.parts().get(Integer.parseInt(at[0].substring(1)));
                            Object item = part.items().apply(conf, group.chosen()).get(Integer.parseInt(at[1].substring(1)));
                            Field field = part.fields().stream().filter(f -> f.accessors().stream()
                                    .anyMatch(a -> a.name().equals(at[2]))).findFirst().orElseThrow();
                            boolean constant = item instanceof ConfAdapters.MiscValue;
                            int each = list ? 1 : row.cells().size() / section.headers().size();
                            places.computeIfAbsent(cell.equation(), k -> new ArrayList<>()).add(new Place(cell, field, item,
                                    constant || !list ? row.label() : section.headers().get(c),
                                    list || section.headers().size() == 1 ? "" : section.headers().get(c / each), group.fixed()));
                        }
                    }
                }
            }
        }
        return places;
    }

    /** The name and the unit; the names, when the screens give a parameter more than one. */
    private static String[] name(List<Place> of) {
        Set<String> names = new LinkedHashSet<>();
        Set<String> units = new LinkedHashSet<>();
        for (Place place : of) {
            // without the marks of the screen: the asterisk of a note, and since which version it has the field
            String label = place.name().replaceFirst("^\\* ", "").replace("*", "")
                    .replaceFirst(" \\((new in|novo no|nova no|novos no|novas no) ReMoto [0-9.]+\\)", "");
            int unit = label.endsWith("]") ? label.lastIndexOf(" [") : -1;
            names.add(unit < 0 ? label : label.substring(0, unit));
            if (unit >= 0) {
                units.add(label.substring(unit + 2, label.length() - 1));
            }
        }
        return new String[] {String.join(" / ", names), units.isEmpty() ? NONE : String.join(", ", units)};
    }

    /**
     * The value: by type of unit in the first pool that has the parameter, or the smallest and the
     * largest of the items of a list, or the options in use.
     */
    private static String value(List<Place> of) {
        Place first = of.get(0);
        if (!first.type().isEmpty()) {
            String pool = first.cell().name().substring(0, first.cell().name().lastIndexOf('/'));
            Map<String, List<String>> types = new LinkedHashMap<>();
            of.stream().filter(p -> p.cell().name().startsWith(pool + "/"))
                    .forEach(p -> types.computeIfAbsent(p.type(), k -> new ArrayList<>()).add(text(p)));
            List<String> values = types.values().stream().map(v -> v.get(0).equals(v.get(v.size() - 1)) ? v.get(0)
                    : v.get(0) + " – " + v.get(v.size() - 1)).toList();
            return blank(ScenarioParameters.byName(List.copyOf(types.keySet()), values, "; "));
        }
        Set<String> values = new LinkedHashSet<>();
        of.forEach(p -> values.add(text(p)));
        values.remove("");
        if (values.size() > 1 && first.field().kind() != Field.Kind.CHOICE && first.field().kind() != Field.Kind.BOOLEAN) {
            try {
                TreeSet<BigDecimal> numbers = new TreeSet<>();
                values.forEach(v -> numbers.add(new BigDecimal(v)));
                return numbers.first().toPlainString() + " – " + numbers.last().toPlainString();
            } catch (NumberFormatException e) {
                return portuguese() ? "um por item" : "one for each item";
            }
        }
        return blank(String.join(", ", values));
    }

    /** The value as the editor has it, with at most four significant digits when it was calculated. */
    private static String text(Place place) {
        String text = ScenarioParameters.text(place.cell());
        return !text.matches("-?[0-9.]{8,}") ? text
                : new BigDecimal(text).round(new java.math.MathContext(4)).stripTrailingZeros().toPlainString();
    }

    private static String blank(String value) {
        return value.isBlank() ? NONE : value;
    }

    /**
     * The conditions that the fields do not declare as a choice of model, in English and in Portuguese:
     * read in the engine, so that the page does not say "always" of them.
     */
    private static final Map<String, String[]> OWN = own();

    private static Map<String, String[]> own() {
        Map<String, String[]> own = new java.util.HashMap<>();
        String[] sodium = {"Except in the row of the sodium inactivation (gNaH)", "Exceto na linha da inativação do sódio (gNaH)"};
        for (String id : List.of("conductance-gmax", "conductance-e", "conductance-tpeak")) {
            own.put(id, sodium);
        }
        String[] linear = {"Without a truncated Gaussian for the velocities", "Sem a gaussiana truncada das velocidades"};
        own.put("motoneuron-axon-velocity", linear);
        own.put("sensory-axon-velocity", linear);
        String[] depression = {"Type: Depressing", "Tipo: Depressora"};
        own.put("dynamics-tau", depression);
        own.put("dynamics-variation", depression);
        String[] source = {"With a source", "Com uma origem"};
        for (String id : List.of("synapse-gain", "synapse-latency", "synapse-tau")) {
            own.put(id, source);
        }
        own.put("input-order-series", new String[] {"Distribution: Gamma", "Distribuição: Gama"});
        own.put("input-std", new String[] {"Distribution: Gamma or Gaussian", "Distribuição: Gama ou Gaussiano"});
        own.put("input-trains", new String[] {"With imported trains", "Com trens importados"});
        own.put("signal-shape", new String[] {"Where what it modulates is used", "Onde o que ela modula é usado"});
        String[] signal = {"With the shapes whose equation has it", "Com as formas cuja equação o tem"};
        for (String id : List.of("peak", "frequency", "delay", "width", "modulating-frequency", "modulating-factor")) {
            own.put("signal-" + id, signal);
        }
        String[] shape = {"With any shape but none", "Com qualquer forma, menos nenhum"};
        own.put("signal-start", shape);
        own.put("signal-stop", shape);
        own.put("signal-points", new String[] {"With the series", "Com a série"});
        return own;
    }

    /**
     * The choices under which the engine reads the parameter, as its fields declare them: those of every
     * field, and then those of some of them, said to be so.
     */
    private static String condition(String id, List<Place> of) {
        Set<String> every = null;
        Set<String> some = new LinkedHashSet<>();
        for (Place place : of) {
            Set<String> own = new LinkedHashSet<>();
            for (Field.Need need : place.field().needs()) {
                if (need.never() != null) {
                    if (!OWN.containsKey(id)) {
                        throw new IllegalStateException("a condition that is not a choice of model, to say in OWN: " + id);
                    }
                    continue;
                }
                List<String> alternatives = new ArrayList<>();
                for (Field.Among among : need.alternatives()) {
                    if (among.choice().appliesTo().test(place.item())) {
                        alternatives.add(among.choice().label() + ": " + String.join(" " + Messages.msg("editor.idle.or") + " ",
                                among.values().stream().map(among.choice()::label).toList()));
                    }
                }
                if (!alternatives.isEmpty()) {
                    own.add(String.join("; " + Messages.msg("editor.idle.or") + " ", alternatives));
                }
            }
            some.addAll(own);
            every = every == null ? own : every;
            every.retainAll(own);
        }
        some.removeAll(every);
        List<String> said = new ArrayList<>(every);
        // a signal counts where what it modulates does, which the text of the page says
        if (!some.isEmpty() && !id.startsWith("signal-")) {
            said.add((portuguese() ? "Em parte dos casos: " : "In some cases: ") + String.join("; ", some));
        }
        if (OWN.containsKey(id)) {
            said.add(OWN.get(id)[portuguese() ? 1 : 0]);
        }
        return said.isEmpty() ? portuguese() ? "Sempre" : "Always" : String.join(". ", said);
    }

    private static boolean portuguese() {
        return LocaleContextHolder.getLocale().getLanguage().equals("pt");
    }

    // ---------------------------------------------------------------- the key in the file

    /** What no screen edits, by where the engine reads it ({@code NERVE}, {@code LegacySettings}). */
    private static final Map<String, String> IN_THE_FILE = Map.ofEntries(
            Map.entry("joint/positionJointStiffness", "settings.positionJoint.stiffness"),
            Map.entry("joint/positionJointViscosity", "settings.positionJoint.viscosity"),
            Map.entry("joint/positionJointInertia", "settings.positionJoint.inertia"),
            Map.entry("stimulation/modulating_tini", "NERVE.TINI"), Map.entry("stimulation/modulating_tfin", "NERVE.TFIN"),
            Map.entry("stimulation/modulating_amp", "NERVE.AMP"), Map.entry("stimulation/modulating_freq", "NERVE.FREQ"),
            Map.entry("stimulation/delay", "NERVE.DELAY"));

    /** Where a save writes the parameter: change it, save, and see what is no longer the same. */
    private static String keys(LegacyConfig config, Scenario scenario, List<Place> of,
                               List<ScreenView.Cell> choices) {
        Set<String> keys = new LinkedHashSet<>();
        Set<String> properties = new HashSet<>();
        for (Place place : of) {
            String accessor = ScenarioParameters.accessor(place.cell());
            String name = place.cell().name();
            String screen = name.replaceFirst("^file/", "").replaceFirst("/.*", "");
            String part = name.substring(name.lastIndexOf('/') + 1).replaceFirst("\\..*", "");
            // one field of each property: the first and the last cell of a type are two columns
            // and one of each fusimotor drive, which is a signal of its own
            String drive = screen.equals("proprioceptors") && part.equals("p1") ? name.replaceFirst(".*\\.(i\\d+)\\..*", "$1") : "";
            if (!properties.add(place.file() + screen + part + drive + accessor + (place.item() instanceof ConfAdapters.MiscValue v ? v.property() : ""))) {
                continue;
            }
            if (place.file()) {
                String key = IN_THE_FILE.getOrDefault(screen + "/" + accessor, screen.equals("joint")
                        ? "settings.jointTorqueSignal." + (accessor.equals("cdSignal") ? "shape"
                        : accessor.equals("seriesText") ? "points" : accessor) : null);
                keys.add(Objects.requireNonNull(key, () -> "no key for " + name));
                continue;
            }
            Set<String> found = found(config, scenario, place, Map.of());
            // some fields are saved only with a choice of the same row, as the gain of an inhibition with a source
            String row = name.substring(0, name.lastIndexOf('.') + 1);
            for (ScreenView.Cell choice : choices) {
                if (found.isEmpty() && choice.name().startsWith(row) && choice != place.cell()) {
                    for (Field.Option option : choice.options()) {
                        if (found.isEmpty() && !option.value().equals(choice.selected())) {
                            found = found(config, scenario, place, Map.of(choice.name(), option.value()));
                        }
                    }
                }
            }
            // a setting with more than one value is written whole
            String own = "." + (accessor.equals("cdSignal") ? "shape" : accessor);
            Set<String> mine = found.stream().filter(k -> k.endsWith(own)).collect(java.util.stream.Collectors.toCollection(TreeSet::new));
            keys.addAll(!mine.isEmpty() ? mine : found.size() < 4 ? found
                    : Set.of(found.iterator().next().replaceFirst("\\.[^.]*$", "")));
        }
        return keys.isEmpty() ? NONE : String.join(", ", keys);
    }

    private static Set<String> found(LegacyConfig config, Scenario scenario, Place place, Map<String, String> with) {
        LegacyEditor before = LegacyEditor.open(config, scenario.durationMs(), scenario.stepMs());
        LegacyEditor after = LegacyEditor.open(config, scenario.durationMs(), scenario.stepMs());
        Map<String, String> refused = new LinkedHashMap<>();
        Map<String, String> changes = new HashMap<>(with);
        changes.put(place.cell().name(), same(place.cell()));
        AllParameters.apply(before, changes, refused);
        changes.put(place.cell().name(), another(place));
        AllParameters.apply(after, changes, refused);
        return refused.isEmpty() ? differences(before.save(), after.save()) : new LinkedHashSet<>();
    }

    private static String same(ScreenView.Cell cell) {
        return switch (cell.kind()) {
            case BOOLEAN -> cell.checked() ? "true" : "";
            case CHOICE -> cell.selected() == null ? Field.KEEP : cell.selected();
            default -> cell.value() == null ? "" : cell.value();
        };
    }

    private static String another(Place place) {
        ScreenView.Cell cell = place.cell();
        return switch (cell.kind()) {
            case BOOLEAN -> cell.checked() ? "" : "true";
            case CHOICE -> cell.options().stream().map(Field.Option::value)
                    .filter(v -> !v.equals(cell.selected()) && !v.equals(Field.KEEP)).findFirst().orElse(cell.selected());
            case TEXT -> ScenarioParameters.accessor(cell).equals("velocityGaussian") ? "50, 3, 44, 55" : "0 1; 100 2";
            default -> {
                double value = cell.value() == null || cell.value().isBlank() ? 0 : Double.parseDouble(cell.value());
                Field.Range range = cell.range();
                double other = value + 1;
                yield Field.formatNumber(range == null || range.contains(other) ? other
                        : range.contains(value / 2) && value != 0 ? value / 2 : 0.5);
            }
        };
    }

    private static Set<String> differences(LegacyEditor.Saved before, LegacyEditor.Saved after) {
        Set<String> found = new LinkedHashSet<>();
        if (before.durationMs() != after.durationMs()) {
            found.add("durationMs");
        }
        if (before.stepMs() != after.stepMs()) {
            found.add("stepMs");
        }
        after.config().tables().forEach((name, table) -> {
            LegacyConfig.Table old = before.config().tables().get(name);
            if (old == null || old.rows().size() != table.rows().size()) {
                found.add(name + " (rows)");
                return;
            }
            for (int r = 0; r < table.rows().size(); r++) {
                for (int c = 0; c < table.columns().size(); c++) {
                    if (!Objects.equals(old.rows().get(r).get(c), table.rows().get(r).get(c))) {
                        found.add(name + "." + (name.equals("MISCELLANEOUS")
                                ? String.valueOf(table.rows().get(r).get(table.columns().indexOf("PROPERTY")))
                                .replaceFirst("^(xIni|xEnd|thickness).*", "$1*") : table.columns().get(c)));
                        found.remove("CONFIGURATION.DT_CONFIGURATION"); // the date of the save
                    }
                }
            }
        });
        Map<String, Object> old = new TreeMap<>();
        Map<String, Object> now = new TreeMap<>();
        flat("settings", before.config().settings(), old);
        flat("settings", after.config().settings(), now);
        Set<String> paths = new TreeSet<>(old.keySet());
        paths.addAll(now.keySet());
        for (String path : paths) {
            if (!Objects.equals(now.get(path), old.get(path))) {
                // settings.reinnervation.SOL: the setting has a value for each muscle, type, nerve or synapse
                String[] at = path.split("\\.", 3);
                boolean each = at.length > 2 && at[2].matches("(IN_|[A-Z]).*");
                String last = path.substring(path.lastIndexOf('.') + 1);
                found.add(!each ? path : at[0] + "." + at[1] + ".*" + (last.matches("[a-z][A-Za-z0-9]*") ? "." + last : ""));
            }
        }
        return found;
    }

    private static void flat(String path, Object value, Map<String, Object> into) {
        if (value instanceof Map<?, ?> map) {
            map.forEach((k, v) -> flat(path + "." + k, v, into));
        } else {
            into.put(path, String.valueOf(value));
        }
    }
}
