package br.remoto.core.model.config;

import br.remoto.core.text.Texts;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Reads the tables of the original database (the {@code legacy.tables} field of a scenario) into
 * a {@link ModelConfig}, with the same result the original {@code ConfigurationDAO} obtained from
 * HSQLDB.
 *
 * <p>So it reproduces what the database did with the values and with the order of the rows:
 * <ul>
 * <li>A {@code NUMERIC(128,4)} column rounds with the half going down, but to 10 places and not to the 4 of the
 * database, which changed values without notice ({@link LegacySchema#DECIMALS}). A decimal in an
 * {@code INTEGER} column is truncated ({@code SQL CONVERT TRUNCATE}): 2.7 becomes 2.</li>
 * <li>Null becomes 0, {@code false} or {@code null}, like {@code getDouble}, {@code getInt},
 * {@code getBoolean} and {@code getString} of JDBC.</li>
 * <li>The order is that of the {@code ORDER BY} of each query of the DAO, nulls first; ties stay in
 * the order of the primary key, which is the order in which the database walks the table, or in
 * the order of the rows when the table has no key. Text compares by character code.</li>
 * <li>An unknown column, a repeated primary key or an empty cell in a primary key is an error, as it was
 * in the {@code INSERT}.</li>
 * </ul>
 */
public final class LegacyTablesReader {

    private enum Type { TEXT, INTEGER, NUMERIC, OTHER }

    private record Order(String column, boolean descending) {
    }

    /**
     * A table of the original database: columns and types (from the schema), primary key, whether
     * the query of the DAO filters by ID_CONFIGURATION, and its ORDER BY.
     */
    private record Spec(String name, Map<String, Type> columns, List<String> primaryKey,
                        boolean byConfiguration, List<Order> orderBy) {
    }

    private LegacyTablesReader() {
    }

    public static ModelConfig read(int idConfiguration, Map<String, TableData> tables) {
        Map<String, TableData> t = tables == null ? Map.of() : tables;
        checkTableNames(t);
        return new ModelConfig(idConfiguration,
                rows(CONFIGURATION, t, idConfiguration, r -> new SimulationParams(
                        r.integer("ID_CONFIGURATION"), r.text("CD_USER"), r.text("NM_CONFIGURATION"),
                        r.text("DS_CONFIGURATION"), r.number("TFIN"), r.number("STEP"), r.flag("MERGE"),
                        r.flag("KEEP_PROPERTIES"), r.flag("STORE_RESULTS"), r.flag("STORE_SIGNALS"))),
                rows(JOINTS, t, idConfiguration, r -> new JointParams(
                        r.text("CD_JOINT"), r.text("NM_JOINT"), r.integer("NUM_NUCLEI"), r.integer("INDEX"))),
                rows(NUCLEUS, t, idConfiguration, r -> new NucleusParams(
                        r.text("CD_NUCLEUS"), r.text("NM_NUCLEUS"), r.text("LAYER"), r.integer("INDEX"),
                        r.text("JOINT"))),
                rows(CATEGORY, t, idConfiguration, r -> new CategoryParams(
                        r.text("CD_CATEGORY"), r.text("NM_CATEGORY"))),
                rows(NERVE, t, idConfiguration, r -> new NerveParams(
                        r.text("CD_NERVE"), r.text("CD_JOINT"), r.number("STIMULUS_SPINAL_ENTRY"),
                        r.number("STIMULUS_END_PLATE"), r.flag("ACTIVE"), r.integer("INDEX"), r.number("START"),
                        r.number("STOP"), r.number("PEAK"), r.number("FREQUENCY"), r.text("CD_SIGNAL"),
                        r.number("TINI"), r.number("TFIN"), r.number("AMP"), r.number("FREQ"), r.number("WIDTH"),
                        r.number("DELAY"))),
                rows(DESCENDING_COMMANDS, t, idConfiguration, r -> new DescendingCommandParams(
                        r.text("CD_NUCLEUS"), r.text("CD_NEURON_TYPE"), r.text("CD_SIGNAL"), r.text("MOD_TYPE"),
                        r.number("TINI"), r.number("TFIN"), r.number("AMP"), r.number("FREQ"), r.number("WIDTH"),
                        r.number("DELAY"))),
                rows(INJECTED_CURRENT, t, idConfiguration, r -> new InjectedCurrentParams(
                        r.text("CD_NUCLEUS"), r.text("CD_NEURON_TYPE"), r.text("COMPARTMENT"), r.number("IMAX"),
                        r.text("CD_SIGNAL"), r.number("TINI"), r.number("TFIN"), r.number("AMP"), r.number("FREQ"),
                        r.number("WIDTH"), r.flag("ACTIVE"), r.integer("INDEX"), r.number("DELAY"))),
                rows(CONDUCTANCE_TYPE, t, idConfiguration, r -> new SynapseParams(
                        r.text("CD_CONDUCTANCE_TYPE"), r.text("CD_NUCLEUS"), r.text("CD_NUCLEUS_PRE"),
                        r.number("GMAX"), r.number("E"), r.number("CONNECTIVITY"), r.number("DELAY"),
                        r.text("COMPARTMENT"), r.flag("ACTIVE"), r.integer("INDEX"))),
                rows(MARKOV_TYPE, t, idConfiguration, r -> new IonicChannelParams(
                        r.text("CD_MARKOV_TYPE"), r.text("CD_NUCLEUS"), r.number("TPEAK"), r.number("TMAX"),
                        r.number("ALPHA"), r.number("BETA"), r.number("GMAX"), r.number("E"), r.integer("INDEX"))),
                rows(SYNAPTIC_DYNAMICS, t, idConfiguration, r -> new SynapticDynamicsParams(
                        r.text("CD_NUCLEUS"), r.text("CD_NUCLEUS_PRE"), r.text("CD_CONDUCTANCE_TYPE"),
                        r.text("DYNAMIC_TYPE"), r.number("TAU"), r.number("VARIATION"))),
                rows(NEURON_TYPE, t, idConfiguration, r -> new NeuronTypeParams(
                        r.text("CD_NEURON_TYPE"), r.text("CD_NUCLEUS"), r.text("CD_NUCLEUS_PRE"),
                        r.text("CD_CATEGORY"), r.number("THRESHOLD1"), r.number("THRESHOLD2"),
                        r.number("AXON_VELOCITY1"), r.number("AXON_VELOCITY2"), r.number("AXON_THRESHOLD1"),
                        r.number("AXON_THRESHOLD2"), r.number("RM_SOMA1"), r.number("RM_SOMA2"),
                        r.number("RM_DEND1"), r.number("RM_DEND2"), r.number("D_DEND1"), r.number("D_DEND2"),
                        r.number("L_DEND1"), r.number("L_DEND2"), r.number("D_SOMA1"), r.number("D_SOMA2"),
                        r.number("L_SOMA1"), r.number("L_SOMA2"), r.number("CM"), r.number("RI"),
                        r.number("TOTAL_AREA"), r.text("DISTRIBUTION"), r.text("CD_NERVE"), r.integer("MEAN"),
                        r.integer("STD"), r.integer("QUANTITY"), r.flag("ACTIVE"), r.integer("INDEX"),
                        r.number("THRESHOLDCA1"), r.number("THRESHOLDCA2"))),
                rows(MOTORUNIT_TYPE, t, idConfiguration, r -> new MotorUnitTypeParams(
                        r.text("CD_MOTORUNIT_TYPE"), r.text("CD_NUCLEUS"), r.number("TWITCH_TENSION1"),
                        r.number("TWITCH_TENSION2"), r.number("TETANIC_TENSION1"), r.number("TETANIC_TENSION2"),
                        r.number("TAU_FORCE1"), r.number("TAU_FORCE2"), r.number("AMP_EMG1"), r.number("AMP_EMG2"),
                        r.number("DUR_EMG1"), r.number("DUR_EMG2"), r.integer("INDEX"))),
                rows(MISCELLANEOUS, t, idConfiguration, r -> new MiscellaneousParam(
                        r.text("PROPERTY"), r.text("DESCRIPTION"), r.number("VALUE"), r.integer("INDEX"),
                        r.flag("DIVISION"))),
                rows(MU_POSITION, t, idConfiguration, r -> new MotorUnitPosition(
                        r.text("CD_NUCLEUS"), r.text("CD_MU"), r.number("POSITION_Y"), r.number("POSITION_Z"))),
                rows(HILL, t, idConfiguration, r -> new HillMuscleParams(
                        r.text("CD_MUSCLE"), r.number("OPTIMAL_LENGTH"), r.number("VISCOSITY_COEFICIENT"),
                        r.number("ELASTIC_COEF_PARALLEL"), r.number("C_T"), r.number("K_T"), r.number("LR_T"),
                        r.number("PENNATION_ANGLE"), r.number("SLACK_TENDON_LENGTH"),
                        r.number("MAXIMUM_MUSCLE_FORCE"), r.number("MUSCLE_MASS"), r.integer("INDEX"))),
                rows(INTERFACE_PARAMETERS, t, idConfiguration, r -> new InterfaceParams(r.text("CD_NUCLEUS"))));
    }

    // ---- schema of the original database and queries of the ConfigurationDAO -----------------

    private static final Spec CONFIGURATION = spec("CONFIGURATION",
            "ID_CONFIGURATION:I CD_USER:S NM_CONFIGURATION:S DS_CONFIGURATION:S DT_CONFIGURATION:O TFIN:N STEP:N "
                    + "MERGE:I KEEP_PROPERTIES:I STORE_RESULTS:I STORE_SIGNALS:I",
            "ID_CONFIGURATION", true, "NM_CONFIGURATION");
    private static final Spec JOINTS = spec("JOINTS",
            "CD_JOINT:S NM_JOINT:S NUM_NUCLEI:I INDEX:I", "CD_JOINT", false, "INDEX");
    private static final Spec NUCLEUS = spec("NUCLEUS",
            "CD_NUCLEUS:S NM_NUCLEUS:S LAYER:S INDEX:I JOINT:S", "CD_NUCLEUS", false, "INDEX");
    private static final Spec CATEGORY = spec("CATEGORY",
            "CD_CATEGORY:S NM_CATEGORY:S", "CD_CATEGORY", false, "NM_CATEGORY desc");
    private static final Spec MISCELLANEOUS = spec("MISCELLANEOUS",
            "PROPERTY:S ID_CONFIGURATION:I DESCRIPTION:S VALUE:N INDEX:I DIVISION:I",
            "PROPERTY ID_CONFIGURATION", true, "INDEX");
    private static final Spec NERVE = spec("NERVE",
            "CD_NERVE:S CD_JOINT:S ID_CONFIGURATION:I STIMULUS_SPINAL_ENTRY:N STIMULUS_END_PLATE:N ACTIVE:I INDEX:I "
                    + "START:N STOP:N PEAK:N FREQUENCY:N CD_SIGNAL:S TINI:N TFIN:N AMP:N FREQ:N WIDTH:N DELAY:N",
            "CD_NERVE ID_CONFIGURATION", true, "INDEX");
    private static final Spec HILL = spec("HILL_TYPE_MUSCULOTENDON_PARAMETERS",
            "ID_CONFIGURATION:I CD_MUSCLE:S OPTIMAL_LENGTH:N VISCOSITY_COEFICIENT:N ELASTIC_COEF_PARALLEL:N C_T:N "
                    + "K_T:N LR_T:N PENNATION_ANGLE:N SLACK_TENDON_LENGTH:N MAXIMUM_MUSCLE_FORCE:N MUSCLE_MASS:N INDEX:I",
            "", true, "INDEX");
    private static final Spec CONDUCTANCE_TYPE = spec("CONDUCTANCE_TYPE",
            "CD_CONDUCTANCE_TYPE:S ID_CONFIGURATION:I CD_NUCLEUS:S CD_NUCLEUS_PRE:S GMAX:N E:N CONNECTIVITY:N "
                    + "DELAY:N COMPARTMENT:S ACTIVE:I INDEX:I",
            "CD_CONDUCTANCE_TYPE ID_CONFIGURATION CD_NUCLEUS CD_NUCLEUS_PRE", true, "COMPARTMENT INDEX");
    private static final Spec NEURON_TYPE = spec("NEURON_TYPE",
            "CD_NEURON_TYPE:S ID_CONFIGURATION:I CD_NUCLEUS:S CD_NUCLEUS_PRE:S CD_CATEGORY:S THRESHOLD1:N "
                    + "THRESHOLD2:N AXON_VELOCITY1:N AXON_VELOCITY2:N AXON_THRESHOLD1:N AXON_THRESHOLD2:N RM_SOMA1:N "
                    + "RM_SOMA2:N RM_DEND1:N RM_DEND2:N D_DEND1:N D_DEND2:N L_DEND1:N L_DEND2:N D_SOMA1:N D_SOMA2:N "
                    + "L_SOMA1:N L_SOMA2:N CM:N RI:N TOTAL_AREA:N DISTRIBUTION:S CD_NERVE:S MEAN:I STD:I QUANTITY:I "
                    + "ACTIVE:I INDEX:I THRESHOLDCA1:N THRESHOLDCA2:N",
            "CD_NEURON_TYPE ID_CONFIGURATION CD_NUCLEUS", true, "CD_NUCLEUS INDEX");
    private static final Spec MARKOV_TYPE = spec("MARKOV_TYPE",
            "CD_MARKOV_TYPE:S ID_CONFIGURATION:I CD_NUCLEUS:S TPEAK:N TMAX:N ALPHA:N BETA:N GMAX:N E:N INDEX:I",
            "CD_MARKOV_TYPE ID_CONFIGURATION CD_NUCLEUS INDEX", true, "INDEX");
    private static final Spec MOTORUNIT_TYPE = spec("MOTORUNIT_TYPE",
            "CD_MOTORUNIT_TYPE:S ID_CONFIGURATION:I CD_NUCLEUS:S TWITCH_TENSION1:N TWITCH_TENSION2:N "
                    + "TETANIC_TENSION1:N TETANIC_TENSION2:N TAU_FORCE1:N TAU_FORCE2:N AMP_EMG1:N AMP_EMG2:N "
                    + "DUR_EMG1:N DUR_EMG2:N INDEX:I",
            "CD_MOTORUNIT_TYPE ID_CONFIGURATION CD_NUCLEUS", true, "CD_MOTORUNIT_TYPE INDEX");
    private static final Spec SYNAPTIC_DYNAMICS = spec("SYNAPTIC_DYNAMICS",
            "ID_CONFIGURATION:I CD_NUCLEUS:S CD_NUCLEUS_PRE:S CD_CONDUCTANCE_TYPE:S DYNAMIC_TYPE:S TAU:N VARIATION:N",
            "ID_CONFIGURATION CD_NUCLEUS CD_NUCLEUS_PRE CD_CONDUCTANCE_TYPE", true, "");
    private static final Spec MU_POSITION = spec("MU_POSITION",
            "CD_NUCLEUS:S CD_MU:S POSITION_Y:N POSITION_Z:N", "CD_NUCLEUS CD_MU", false, "");
    private static final Spec INTERFACE_PARAMETERS = spec("INTERFACE_PARAMETERS",
            "ID_CONFIGURATION:I CD_NUCLEUS:S", "ID_CONFIGURATION", true, "");
    private static final Spec DESCENDING_COMMANDS = spec("DESCENDING_COMMANDS",
            "ID_CONFIGURATION:I CD_NUCLEUS:S CD_NEURON_TYPE:S CD_SIGNAL:S MOD_TYPE:S TINI:N TFIN:N AMP:N FREQ:N "
                    + "WIDTH:N DELAY:N",
            "ID_CONFIGURATION CD_NUCLEUS CD_NEURON_TYPE", true, "CD_NUCLEUS");
    private static final Spec INJECTED_CURRENT = spec("INJECTED_CURRENT",
            "ID_CONFIGURATION:I CD_NUCLEUS:S CD_NEURON_TYPE:S COMPARTMENT:S IMAX:N CD_SIGNAL:S TINI:N TFIN:N AMP:N "
                    + "FREQ:N WIDTH:N ACTIVE:I INDEX:I DELAY:N",
            "ID_CONFIGURATION CD_NUCLEUS CD_NEURON_TYPE", true, "CD_NUCLEUS INDEX");

    /** Tables the DAO does not read but that exist in the scenario: accepted and ignored. */
    private static final Set<String> IGNORED = Set.of("NOTHING", "SCENARIO_MODELS");

    /** The tables this reader reads, each with the columns of its query. */
    private static final List<Spec> READ = List.of(CONFIGURATION, JOINTS, NUCLEUS, CATEGORY, MISCELLANEOUS, NERVE,
            HILL, CONDUCTANCE_TYPE, NEURON_TYPE, MARKOV_TYPE, MOTORUNIT_TYPE, SYNAPTIC_DYNAMICS, MU_POSITION,
            INTERFACE_PARAMETERS, DESCENDING_COMMANDS, INJECTED_CURRENT);

    /** All the known tables, to refuse unknown names as the INSERT refused them. */
    private static final Set<String> KNOWN = new HashSet<>(READ.stream().map(Spec::name).toList());

    /**
     * The columns a table of a scenario may have, by table name: for each table this reader reads,
     * the columns its query knows, which are the ones {@link #read} accepts; for the tables it
     * accepts and ignores ({@code NOTHING}, {@code SCENARIO_MODELS}), the columns
     * {@link LegacySchema} gives them, which are the ones the editor can write back.
     *
     * <p>{@link #read} refuses an unknown table or column only when the table has rows, as the
     * {@code INSERT} did, and an empty table with a misspelled name or column is silently
     * ignored. This map lets the scenario validator refuse both whether or not the table has rows.
     * It comes from the same specifications the reader uses, so the validator cannot accept a name
     * the engine refuses, or refuse one it reads.
     */
    public static Map<String, List<String>> knownColumns() {
        Map<String, List<String>> known = new TreeMap<>();
        for (Spec spec : READ) {
            known.put(spec.name, List.copyOf(spec.columns.keySet()));
        }
        for (String name : IGNORED) {
            known.put(name, LegacySchema.table(name)
                    .orElseThrow(() -> new IllegalStateException(name + " is not in the legacy schema"))
                    .columnNames());
        }
        return Collections.unmodifiableMap(known);
    }

    /** An unknown table with rows is an error, as the INSERT was; an empty one was ignored. */
    private static void checkTableNames(Map<String, TableData> tables) {
        for (Map.Entry<String, TableData> e : tables.entrySet()) {
            String name = e.getKey();
            if (e.getValue() != null && !e.getValue().rows().isEmpty()
                    && !KNOWN.contains(name) && !IGNORED.contains(name)) {
                throw new IllegalArgumentException(Texts.text("tables.table", "unknown table: {0}", name));
            }
        }
    }

    private static Spec spec(String name, String columns, String primaryKey, boolean byConfiguration,
                             String orderBy) {
        Map<String, Type> types = new LinkedHashMap<>();
        for (String c : columns.split(" ")) {
            String[] p = c.split(":");
            types.put(p[0], switch (p[1]) {
                case "S" -> Type.TEXT;
                case "I" -> Type.INTEGER;
                case "N" -> Type.NUMERIC;
                default -> Type.OTHER;
            });
        }
        List<String> pk = primaryKey.isBlank() ? List.of() : List.of(primaryKey.split(" "));
        List<Order> order = new ArrayList<>();
        if (!orderBy.isBlank()) {
            String[] p = orderBy.split(" ");
            for (int i = 0; i < p.length; i++) {
                boolean desc = i + 1 < p.length && p[i + 1].equals("desc");
                order.add(new Order(p[i], desc));
                if (desc) {
                    i++;
                }
            }
        }
        return new Spec(name, types, pk, byConfiguration, order);
    }

    // ---- reading --------------------------------------------------------------------------------

    private static <T> List<T> rows(Spec spec, Map<String, TableData> tables, int idConfiguration,
                                    Function<Row, T> mapper) {
        TableData data = tables.get(spec.name);
        if (data == null || data.rows().isEmpty()) {
            return List.of();
        }
        for (String column : data.columns()) {
            if (!spec.columns.containsKey(column)) {
                throw new IllegalArgumentException(Texts.text("tables.column", "unknown column in {0}: {1}",
                        spec.name, column));
            }
        }

        List<Map<String, Object>> converted = new ArrayList<>(data.rows().size());
        Set<List<Object>> keys = new HashSet<>();
        for (List<Object> raw : data.rows()) {
            Map<String, Object> row = new HashMap<>();
            for (int i = 0; i < data.columns().size(); i++) {
                String column = data.columns().get(i);
                Object value = i < raw.size() ? raw.get(i) : null;
                row.put(column, convert(spec.columns.get(column), value, spec.name, column));
            }
            for (String column : spec.primaryKey) {
                if (row.get(column) == null) {
                    // the engine finds the rows by these names: without one, the network came out incomplete
                    throw new IllegalArgumentException(Texts.text("tables.null", "{0}.{1} cannot be empty",
                            spec.name, column));
                }
            }
            if (!spec.primaryKey.isEmpty()) {
                List<Object> key = spec.primaryKey.stream().map(row::get).toList();
                if (!keys.add(key)) {
                    throw new IllegalArgumentException(Texts.text("tables.key", "repeated primary key in {0}: {1}",
                            spec.name, key.toString()));
                }
            }
            converted.add(row);
        }

        // order in which the database walks the table: that of the primary key, or of insertion
        if (!spec.primaryKey.isEmpty()) {
            converted.sort(comparing(spec.primaryKey.stream().map(c -> new Order(c, false)).toList()));
        }
        if (spec.byConfiguration) {
            converted.removeIf(row -> !Long.valueOf(idConfiguration).equals(row.get("ID_CONFIGURATION")));
        }
        // ORDER BY of the query of the DAO, with the algorithm of HSQLDB: it is not stable, and the
        // order of the ties (tracts of the same nucleus, for example) decides the order in which
        // the neurons are created
        if (!spec.orderBy.isEmpty()) {
            hsqldbSort(converted, comparing(spec.orderBy));
        }

        List<T> result = new ArrayList<>(converted.size());
        for (Map<String, Object> row : converted) {
            result.add(mapper.apply(new Row(row)));
        }
        return result;
    }

    /**
     * The same algorithm as {@code org.hsqldb.lib.ArraySort.sort} (HSQLDB 2.7.3), which the
     * database uses in ORDER BY: quicksort with median of three on stretches of more than 16 rows,
     * then insertion. Ties come out in an order that depends on the algorithm, which is why it is
     * copied.
     */
    static <T> void hsqldbSort(List<T> rows, Comparator<? super T> c) {
        int n = rows.size();
        if (n < 2) {
            return;
        }
        @SuppressWarnings("unchecked")
        T[] a = (T[]) rows.toArray();
        quickSort(a, c, 0, n - 1);
        insertionSort(a, c, 0, n - 1);
        for (int i = 0; i < n; i++) {
            rows.set(i, a[i]);
        }
    }

    private static <T> void quickSort(T[] a, Comparator<? super T> c, int l, int r) {
        if (r - l <= 16) {
            return;
        }
        int i = (r + l) >>> 1;
        if (c.compare(a[i], a[l]) < 0) {
            swap(a, l, i);
        }
        if (c.compare(a[r], a[l]) < 0) {
            swap(a, l, r);
        }
        if (c.compare(a[r], a[i]) < 0) {
            swap(a, i, r);
        }
        int j = r - 1;
        swap(a, i, j);
        i = l;
        int v = j;
        while (true) {
            while (c.compare(a[++i], a[v]) < 0) {
                // advance
            }
            while (c.compare(a[v], a[--j]) < 0) {
                // step back
            }
            if (j < i) {
                break;
            }
            swap(a, i, j);
        }
        swap(a, i, r - 1);
        quickSort(a, c, l, j);
        quickSort(a, c, i + 1, r);
    }

    private static <T> void insertionSort(T[] a, Comparator<? super T> c, int lo, int hi) {
        for (int i = lo + 1; i <= hi; i++) {
            int j = i;
            while (j > lo && c.compare(a[i], a[j - 1]) < 0) {
                j--;
            }
            if (i != j) {
                T moved = a[i];
                System.arraycopy(a, j, a, j + 1, i - j);
                a[j] = moved;
            }
        }
    }

    private static <T> void swap(T[] a, int i, int j) {
        T t = a[i];
        a[i] = a[j];
        a[j] = t;
    }

    private static Comparator<Map<String, Object>> comparing(List<Order> order) {
        Comparator<Map<String, Object>> comparator = (a, b) -> 0;
        for (Order o : order) {
            Comparator<Map<String, Object>> c = (a, b) -> compareValues(a.get(o.column), b.get(o.column));
            comparator = comparator.thenComparing(o.descending ? c.reversed() : c);
        }
        return comparator;
    }

    /** Null is the smallest value; text by character code; numbers by value. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareValues(Object a, Object b) {
        if (a == null || b == null) {
            return a == null ? (b == null ? 0 : -1) : 1;
        }
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y);
        }
        return ((Comparable) a).compareTo(b);
    }

    /** Converts to the type of the column: String, Long (INTEGER, truncated) or BigDecimal (NUMERIC, 10 places). */
    private static Object convert(Type type, Object value, String table, String column) {
        if (value == null) {
            return null;
        }
        return switch (type) {
            case TEXT -> value instanceof BigDecimal d ? d.toPlainString() : value.toString();
            case INTEGER -> integer(value, table, column);
            case NUMERIC -> LegacySchema.numeric(decimal(value, table, column));
            case OTHER -> value;
        };
    }

    /** An INTEGER column has 32 bits: a larger number is refused, as in the {@code INSERT}. */
    private static long integer(Object value, String table, String column) {
        try {
            return decimal(value, table, column).setScale(0, RoundingMode.DOWN).intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(Texts.text("tables.value", "invalid value in {0}.{1}: {2}",
                    table, column, String.valueOf(value)), e);
        }
    }

    private static BigDecimal decimal(Object value, String table, String column) {
        if (value instanceof BigDecimal d) {
            return d;
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (value instanceof BigInteger i) {
            return new BigDecimal(i);
        }
        if (value instanceof Boolean b) {
            return b ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        if (value instanceof Double || value instanceof Float) {
            // the same as Jackson does when it reads a floating-point number as BigDecimal
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        if (value instanceof String s) {
            try {
                return new BigDecimal(s.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(Texts.text("tables.number", "not a number in {0}.{1}: {2}",
                        table, column, s), e);
            }
        }
        throw new IllegalArgumentException(Texts.text("tables.value", "invalid value in {0}.{1}: {2}",
                table, column, String.valueOf(value)));
    }

    /** A row already converted, read as the DAO read it: null becomes 0, false or null. */
    private record Row(Map<String, Object> values) {

        String text(String column) {
            return (String) values.get(column);
        }

        double number(String column) {
            Object v = values.get(column);
            return v == null ? 0.0 : ((BigDecimal) v).doubleValue();
        }

        int integer(String column) {
            Object v = values.get(column);
            return v == null ? 0 : Math.toIntExact((Long) v);
        }

        boolean flag(String column) {
            Object v = values.get(column);
            return v != null && (Long) v != 0;
        }
    }
}
