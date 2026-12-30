package br.remoto.core.model.config;

import br.remoto.core.text.Texts;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The schema of the HSQLDB database of the original ReMoto ({@code legacy-schema.sql}: columns,
 * types, {@code NOT NULL} and the primary key of each table) and what the database did when it stored
 * a value.
 *
 * <p>It serves to write the tables of a scenario without the database, with the same result as an
 * {@code INSERT} followed by a {@code SELECT}: a decimal in an {@code INTEGER} column is truncated, and the
 * rows come back in the order of the primary key (or in that of insertion, in the tables without a key). Only
 * the {@code NUMERIC(128,4)} columns are kept with more decimals than there: see {@link #DECIMALS}.
 */
public final class LegacySchema {

    /**
     * The decimals of a {@code NUMERIC} column, when a scenario is read and when it is saved. The database had 4, and a
     * value with more was changed without notice: one pulse every 15 s, 0.06667 Hz, ran at 0.0667 Hz, and 0.00005 was 0
     * (issue #264). A value with up to 4 decimals is the same number with 10. There is still a limit so that the
     * remainder of an account in {@code double} does not come in: 0.30000000000000004 is 0.3, as before, and 5.6E-17
     * is 0.
     */
    static final int DECIMALS = 10;

    public enum Type { TEXT, INTEGER, BIGINT, NUMERIC, TIMESTAMP }

    public record Column(String name, Type type, boolean notNull) {
    }

    /** @param primaryKey the columns of the primary key; empty in the tables without a key */
    public record Table(String name, List<Column> columns, List<String> primaryKey) {

        public List<String> columnNames() {
            return columns.stream().map(Column::name).toList();
        }

        public int indexOf(String column) {
            for (int i = 0; i < columns.size(); i++) {
                if (columns.get(i).name().equals(column)) {
                    return i;
                }
            }
            return -1;
        }

        /** Whether the table belongs to a configuration (has ID_CONFIGURATION). */
        public boolean byConfiguration() {
            return indexOf("ID_CONFIGURATION") >= 0;
        }
    }

    private static final Map<String, Table> TABLES = load();

    private LegacySchema() {
    }

    /** The tables, in the order of their names (the order in which the export of the database listed them). */
    public static List<Table> tables() {
        return TABLES.values().stream().sorted(Comparator.comparing(Table::name)).toList();
    }

    public static Optional<Table> table(String name) {
        return Optional.ofNullable(TABLES.get(name));
    }

    /**
     * A row as the database would store it and the export would return it: the values converted to the
     * type of each column, in the form in which they go to the JSON of the scenario (text,
     * {@code Integer}, {@code Long}, {@code BigDecimal} without trailing zeros, date and time as text).
     *
     * @param values column → value; the missing columns are null, as in an INSERT without them
     * @throws IllegalArgumentException unknown column, null in a NOT NULL column or invalid value
     */
    public static List<Object> row(Table table, Map<String, ?> values) {
        for (String column : values.keySet()) {
            if (table.indexOf(column) < 0) {
                throw new IllegalArgumentException(Texts.text("tables.column", "unknown column in {0}: {1}",
                        table.name(), column));
            }
        }
        List<Object> row = new ArrayList<>(table.columns().size());
        for (Column c : table.columns()) {
            Object value = stored(table, c, values.get(c.name()));
            if (value == null && c.notNull()) {
                throw new IllegalArgumentException(Texts.text("tables.null", "{0}.{1} cannot be empty",
                        table.name(), c.name()));
            }
            row.add(value);
        }
        return row;
    }

    /**
     * The rows in the order in which the database returned them: that of the primary key, which is the
     * order of the index it goes through (text by character code, numbers by value, null first); in the
     * tables without a key, the order of insertion.
     *
     * @throws IllegalArgumentException repeated primary key, as in the INSERT
     */
    public static List<List<Object>> inStoredOrder(Table table, List<List<Object>> rows) {
        List<List<Object>> sorted = new ArrayList<>(rows);
        if (table.primaryKey().isEmpty()) {
            return sorted;
        }
        int[] key = table.primaryKey().stream().mapToInt(table::indexOf).toArray();
        Set<List<Object>> seen = new HashSet<>();
        for (List<Object> row : rows) {
            List<Object> k = new ArrayList<>(key.length);
            for (int i : key) {
                Object v = row.get(i);
                k.add(v instanceof BigDecimal d ? d.stripTrailingZeros() : v);
            }
            if (!seen.add(k)) {
                throw new IllegalArgumentException(Texts.text("tables.key", "repeated primary key in {0}: {1}",
                        table.name(), k.toString()));
            }
        }
        Comparator<List<Object>> comparator = (a, b) -> 0;
        for (int i : key) {
            comparator = comparator.thenComparing((a, b) -> compareValues(a.get(i), b.get(i)));
        }
        sorted.sort(comparator);
        return sorted;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareValues(Object a, Object b) {
        if (a == null || b == null) {
            return a == null ? (b == null ? 0 : -1) : 1;
        }
        if (a instanceof Number x && b instanceof Number y) {
            return decimal(x).compareTo(decimal(y));
        }
        return ((Comparable) a).compareTo(b);
    }

    private static Object stored(Table table, Column column, Object value) {
        if (value == null) {
            return null;
        }
        try {
            return switch (column.type()) {
                case TEXT -> value instanceof BigDecimal d ? d.toPlainString() : value.toString();
                case INTEGER -> Math.toIntExact(integral(value));
                case BIGINT -> integral(value);
                case NUMERIC -> json(numeric(decimal(value)));
                case TIMESTAMP -> timestamp(value);
            };
        } catch (ArithmeticException | IllegalArgumentException e) {
            throw new IllegalArgumentException(Texts.text("tables.value", "invalid value in {0}.{1}: {2}",
                    table.name(), column.name(), String.valueOf(value)), e);
        }
    }

    /** A value of a {@code NUMERIC} column, with {@link #DECIMALS} decimals and the half going down, as in the database. */
    static BigDecimal numeric(BigDecimal value) {
        return value.setScale(DECIMALS, RoundingMode.HALF_DOWN);
    }

    /** Decimal numa coluna inteira: truncado ({@code SQL CONVERT TRUNCATE}). */
    private static long integral(Object value) {
        if (value instanceof Boolean b) {
            return b ? 1 : 0;
        }
        return decimal(value).setScale(0, RoundingMode.DOWN).longValueExact();
    }

    /** The same value that JDBC gave to the database: {@code setDouble} goes through {@code BigDecimal.valueOf}. */
    private static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal d) {
            return d;
        }
        if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
            return BigDecimal.valueOf(((Number) value).longValue());
        }
        if (value instanceof BigInteger i) {
            return new BigDecimal(i);
        }
        if (value instanceof Double || value instanceof Float) {
            return BigDecimal.valueOf(((Number) value).doubleValue());
        }
        if (value instanceof Boolean b) {
            return b ? BigDecimal.ONE : BigDecimal.ZERO;
        }
        if (value instanceof String s) {
            return new BigDecimal(s.trim());
        }
        throw new IllegalArgumentException("not a number: " + value);
    }

    /** How the export of the database wrote a NUMERIC in the JSON: no trailing zeros, a whole number without decimals. */
    private static BigDecimal json(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        return stripped.scale() <= 0 ? value.setScale(0) : stripped;
    }

    private static String timestamp(Object value) {
        if (value instanceof LocalDateTime t) {
            return Timestamp.valueOf(t).toString();
        }
        if (value instanceof Timestamp t) {
            return t.toString();
        }
        return Timestamp.valueOf(value.toString().trim()).toString();
    }

    // ---- leitura do legacy-schema.sql -----------------------------------------------------------

    private static Map<String, Table> load() {
        String text;
        try (InputStream in = LegacySchema.class.getResourceAsStream("legacy-schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("legacy-schema.sql is missing");
            }
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Table> tables = new LinkedHashMap<>();
        for (String line : text.split("\\R")) {
            line = line.trim();
            String prefix = "CREATE MEMORY TABLE ";
            if (!line.startsWith(prefix)) {
                continue;
            }
            int open = line.indexOf('(');
            String name = line.substring(prefix.length(), open).trim();
            String body = line.substring(open + 1, line.lastIndexOf(')'));
            List<Column> columns = new ArrayList<>();
            List<String> primaryKey = new ArrayList<>();
            for (String part : splitTopLevel(body)) {
                part = part.trim();
                if (part.startsWith("PRIMARY KEY(")) {
                    for (String c : part.substring("PRIMARY KEY(".length(), part.length() - 1).split(",")) {
                        primaryKey.add(c.trim());
                    }
                    continue;
                }
                String[] tokens = part.split("\\s+", 2);
                String rest = tokens[1];
                Type type = rest.startsWith("VARCHAR") ? Type.TEXT
                        : rest.startsWith("INTEGER") ? Type.INTEGER
                        : rest.startsWith("BIGINT") ? Type.BIGINT
                        : rest.startsWith("NUMERIC") ? Type.NUMERIC
                        : rest.startsWith("TIMESTAMP") ? Type.TIMESTAMP
                        : null;
                if (type == null) {
                    throw new IllegalStateException("unknown type in " + name + ": " + part);
                }
                boolean pk = rest.contains("PRIMARY KEY");
                columns.add(new Column(tokens[0], type, rest.contains("NOT NULL") || pk));
                if (pk) {
                    primaryKey.add(tokens[0]);
                }
            }
            tables.put(name, new Table(name, List.copyOf(columns), List.copyOf(primaryKey)));
        }
        return Collections.unmodifiableMap(tables);
    }

    private static List<String> splitTopLevel(String body) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (c == ',' && depth == 0) {
                parts.add(body.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(body.substring(start));
        return parts;
    }
}
