package br.remoto.core.engine.legacy;

import br.remoto.core.model.config.LegacyTablesReader;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.ConfigurationAssembler;
import br.remoto.core.text.Texts;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Converts between the {@code legacy} field of a scenario (the generic map read from the JSON) and
 * {@link LegacyConfig}.
 *
 * <p>Decimal numbers become {@code BigDecimal}, through the same {@code BigDecimal.valueOf} the
 * JSON reader used; integers, texts and nulls stay as they are. So saving a scenario that was not
 * edited gives back the same JSON.
 */
public final class LegacyJson {

    private static final Set<String> KEYS = Set.of("format", "idConfiguration", "tables", "settings");
    private static final Set<String> TABLE_KEYS = Set.of("columns", "rows");

    private LegacyJson() {
    }

    /** @throws IllegalArgumentException if the field is missing, has another format or is malformed */
    public static LegacyConfig toConfig(Map<String, Object> legacy) {
        if (legacy == null) {
            throw new IllegalArgumentException("the scenario has no field legacy");
        }
        unknownKeys(legacy, KEYS, "legacy");
        Object format = legacy.get("format");
        if (!LegacyConfig.FORMAT.equals(format)) {
            throw new IllegalArgumentException("unsupported format of legacy: " + format);
        }
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : map(legacy.get("tables"), "legacy.tables").entrySet()) {
            tables.put(e.getKey(), table(e.getKey(), e.getValue()));
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        map(legacy.get("settings"), "legacy.settings").forEach((k, v) -> settings.put(k, value(v)));
        return new LegacyConfig(LegacyConfig.FORMAT, integer(legacy.get("idConfiguration")), tables, settings);
    }

    /**
     * What is wrong with the names and the shape of the {@code legacy} field of a scenario, each
     * problem with the path where it is, such as {@code legacy.tables.NEURON_TYP},
     * {@code legacy.tables.CONDUCTANCE_TYPE.columns[4]} or {@code legacy.settings.cdJointModle}.
     * Empty when there is nothing to report, or when the field is missing (the validator reports
     * that on its own).
     *
     * <p>It exists because the engine ignores, without a word, what it does not know: a table or a
     * column with a name it does not read when the table is empty, a key of the settings it does
     * not read, a field of a signal or of a nerve stimulus, a map of the settings that is not an
     * object, an entry of such a map ("nucleus:type", a nerve) that matches nothing in the tables
     * of the scenario. A misspelled name in a hand-written scenario then runs with the default value and
     * reports success (Constitution, section 9). The names come from what the engine reads, in
     * {@link br.remoto.core.model.config.LegacyTablesReader#knownColumns()} and
     * {@link LegacySettings#fieldsAt(List)}.
     *
     * <p>{@link #toConfig} stays lenient with these names, so that a saved scenario with a
     * misspelled setting still opens in the editor, whose save writes back only the keys
     * {@link LegacySettings} reads; the validator, which every run goes through, is what refuses
     * it. (An unknown table with rows, or a table that cannot be read, is also refused by the table
     * reader whenever the scenario is loaded.)
     */
    public static List<String> problems(Map<String, Object> legacy) {
        List<String> problems = new ArrayList<>();
        if (legacy == null) {
            return problems;
        }
        unknownNames(legacy.keySet(), KEYS, "legacy", problems);
        if (legacy.containsKey("format") && !LegacyConfig.FORMAT.equals(legacy.get("format"))) {
            problems.add(Texts.text("legacy.format", "{0}: unsupported format \"{1}\" (expected {2})",
                    "legacy.format", String.valueOf(legacy.get("format")), LegacyConfig.FORMAT));
        } else if (!legacy.containsKey("format")) {
            problems.add(Texts.text("legacy.format.missing", "{0}: required ({1})", "legacy.format",
                    LegacyConfig.FORMAT));
        }
        if (object(legacy.get("tables"), "legacy.tables", problems) instanceof Map<?, ?> tables) {
            tableProblems(tables, problems);
        }
        Map<?, ?> settings = Map.of();
        if (object(legacy.get("settings"), "legacy.settings", problems) instanceof Map<?, ?> s) {
            settings = s;
            settingsProblems(settings, new ArrayList<>(), "legacy.settings", problems);
            problems.addAll(LegacyChoices.problems(settings));
        }
        if (problems.isEmpty()) {
            assemblyProblems(legacy, settings, problems);
        }
        return problems;
    }

    /**
     * What only shows when the network is assembled as the engine does, so it runs only when the names
     * are right: a table that cannot be read, such as one with an empty cell in its primary key
     * (issue #208), and the entries of the maps of the settings ("nucleus:type", a nerve...) that
     * match nothing in the tables of this scenario.
     */
    private static void assemblyProblems(Map<String, Object> legacy, Map<?, ?> settings, List<String> problems) {
        Configuration assembled;
        try {
            assembled = ConfigurationAssembler.assemble(LegacyConfigurations.modelConfig(toConfig(legacy)));
        } catch (RuntimeException e) {
            problems.add("legacy.tables: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
            return;
        }
        if (settings.values().stream().noneMatch(v -> v instanceof Map<?, ?> m && !m.isEmpty())) {
            return;
        }
        LegacySettings.entries(assembled).forEach((key, known) -> {
            if (settings.get(key) instanceof Map<?, ?> map) {
                for (Object entry : map.keySet()) {
                    String name = String.valueOf(entry);
                    if (!known.contains(name)) {
                        problems.add(Texts.text("legacy.entry.unknown", "{0}: not in this scenario",
                                "legacy.settings." + key + "." + name) + suggestion(name, known));
                    }
                }
            }
        });
    }

    private static void tableProblems(Map<?, ?> tables, List<String> problems) {
        Map<String, List<String>> known = LegacyTablesReader.knownColumns();
        for (Map.Entry<?, ?> e : tables.entrySet()) {
            String name = String.valueOf(e.getKey());
            String path = "legacy.tables." + name;
            if (!known.containsKey(name)) {
                problems.add(Texts.text("legacy.table.unknown", "{0}: unknown table", path)
                        + suggestion(name, known.keySet()));
                continue;
            }
            if (!(object(e.getValue(), path, problems) instanceof Map<?, ?> table)) {
                continue;
            }
            unknownNames(table.keySet(), TABLE_KEYS, path, problems);
            Object rows = list(table.get("rows"), path + ".rows", problems);
            if (list(table.get("columns"), path + ".columns", problems) instanceof List<?> columns) {
                List<String> knownColumns = known.get(name);
                for (int i = 0; i < columns.size(); i++) {
                    String column = String.valueOf(columns.get(i));
                    if (!knownColumns.contains(column)) {
                        problems.add(Texts.text("legacy.column.unknown", "{0}: unknown column \"{1}\"",
                                path + ".columns[" + i + "]", column) + suggestion(column, knownColumns));
                    } else if (rows instanceof List<?> r) {
                        LegacyChoices.columnProblems(name, column, i, r, problems);
                    }
                }
            }
        }
    }

    /** Walks the settings with the names {@link LegacySettings#apply} reads at each level. */
    private static void settingsProblems(Map<?, ?> node, List<String> at, String path, List<String> problems) {
        Set<String> fields = LegacySettings.fieldsAt(at);
        for (Map.Entry<?, ?> e : node.entrySet()) {
            String key = String.valueOf(e.getKey());
            String childPath = path + "." + key;
            if (fields != null && !fields.contains(key)) {
                problems.add(Texts.text("legacy.key.unknown", "{0}: unknown key", childPath)
                        + suggestion(key, fields));
                continue;
            }
            List<String> child = new ArrayList<>(at);
            child.add(key);
            if (LegacySettings.objectAt(child)
                    && object(e.getValue(), childPath, problems) instanceof Map<?, ?> m) {
                settingsProblems(m, child, childPath, problems);
            }
        }
    }

    private static void unknownNames(Set<?> names, Set<String> known, String path, List<String> problems) {
        for (Object n : names) {
            String name = String.valueOf(n);
            if (!known.contains(name)) {
                problems.add(Texts.text("legacy.key.unknown", "{0}: unknown key", path + "." + name)
                        + suggestion(name, known));
            }
        }
    }

    /** The value when it is an object or missing; otherwise null, with the problem reported. */
    private static Object object(Object value, String path, List<String> problems) {
        if (value != null && !(value instanceof Map<?, ?>)) {
            problems.add(Texts.text("legacy.object", "{0}: must be an object", path));
            return null;
        }
        return value;
    }

    /** The value when it is a list or missing; otherwise null, with the problem reported. */
    private static Object list(Object value, String path, List<String> problems) {
        if (value != null && !(value instanceof List<?>)) {
            problems.add(Texts.text("legacy.list", "{0}: must be a list", path));
            return null;
        }
        return value;
    }

    /**
     * " (did you mean X?)" with the known name closest to a misspelled one, or nothing when none
     * is close: a typo is a letter or two away, and a name far from all of them is better left
     * without a guess. Case is ignored, so {@code neuron_type} points to {@code NEURON_TYPE}.
     */
    static String suggestion(String name, Collection<String> known) {
        String lower = name.toLowerCase(Locale.ROOT);
        int limit = lower.length() <= 4 ? 1 : lower.length() <= 8 ? 2 : 3;
        String best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (String candidate : new TreeSet<>(known)) {
            int d = distance(lower, candidate.toLowerCase(Locale.ROOT));
            if (d < bestDistance) {
                best = candidate;
                bestDistance = d;
            }
        }
        return best == null || bestDistance > limit ? ""
                : " " + Texts.text("legacy.didYouMean", "(did you mean {0}?)", best);
    }

    /** Edit distance in which swapping two neighbouring letters counts as one edit. */
    private static int distance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }

    /** The {@code legacy} field of the scenario; {@code settings} appears only when it is not empty. */
    public static Map<String, Object> toMap(LegacyConfig config) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("format", config.format());
        map.put("idConfiguration", config.idConfiguration());
        Map<String, Object> tables = new LinkedHashMap<>();
        config.tables().forEach((name, t) -> {
            Map<String, Object> table = new LinkedHashMap<>();
            table.put("columns", new ArrayList<>(t.columns()));
            List<Object> rows = new ArrayList<>(t.rows().size());
            t.rows().forEach(r -> rows.add(value(r)));
            table.put("rows", rows);
            tables.put(name, table);
        });
        map.put("tables", tables);
        if (!config.settings().isEmpty()) {
            Map<String, Object> settings = new LinkedHashMap<>();
            config.settings().forEach((k, v) -> settings.put(k, value(v)));
            map.put("settings", settings);
        }
        return map;
    }

    private static LegacyConfig.Table table(String name, Object raw) {
        Map<String, Object> t = map(raw, "legacy.tables." + name);
        unknownKeys(t, TABLE_KEYS, "legacy.tables." + name);
        List<String> columns = new ArrayList<>();
        for (Object c : list(t.get("columns"), "the columns of " + name)) {
            columns.add(c == null ? null : c.toString());
        }
        List<List<Object>> rows = new ArrayList<>();
        for (Object r : list(t.get("rows"), "the rows of " + name)) {
            List<Object> row = new ArrayList<>();
            for (Object v : list(r, "a row of " + name)) {
                row.add(value(v));
            }
            rows.add(row);
        }
        return new LegacyConfig.Table(columns, rows);
    }

    /** A decimal becomes a BigDecimal; lists and maps are copied with the same rule. */
    private static Object value(Object v) {
        if (v instanceof Double || v instanceof Float) {
            return BigDecimal.valueOf(((Number) v).doubleValue());
        }
        if (v instanceof List<?> l) {
            List<Object> copy = new ArrayList<>(l.size());
            l.forEach(x -> copy.add(value(x)));
            return copy;
        }
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> copy = new LinkedHashMap<>();
            m.forEach((k, x) -> copy.put(String.valueOf(k), value(x)));
            return copy;
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object v, String what) {
        if (v == null) {
            return Map.of();
        }
        if (!(v instanceof Map<?, ?>)) {
            throw new IllegalArgumentException(what + " should be an object");
        }
        return (Map<String, Object>) v;
    }

    private static List<?> list(Object v, String what) {
        if (v == null) {
            return List.of();
        }
        if (!(v instanceof List<?> l)) {
            throw new IllegalArgumentException(what + " should be a list");
        }
        return l;
    }

    private static int integer(Object v) {
        if (v == null) {
            return 0;
        }
        try {
            return v instanceof Number n ? new BigDecimal(n.toString()).intValueExact()
                    : Integer.parseInt(v.toString().trim());
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException(Texts.text("legacy.idConfiguration",
                    "invalid idConfiguration: {0}", String.valueOf(v)), e);
        }
    }

    private static void unknownKeys(Map<String, Object> m, Set<String> known, String what) {
        for (String key : m.keySet()) {
            if (!known.contains(key)) {
                throw new IllegalArgumentException("unknown key in " + what + ": " + key);
            }
        }
    }
}
