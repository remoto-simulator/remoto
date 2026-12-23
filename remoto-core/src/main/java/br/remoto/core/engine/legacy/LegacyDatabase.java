package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Reads the HSQLDB database of the original ReMoto and exports configurations as JSON scenarios,
 * without HSQLDB.
 *
 * <p>The database is a text file ({@code remoto.script}) with the {@code CREATE TABLE} of each table
 * and one {@code INSERT} per row, in the order in which the database went through them. Each value
 * becomes what JDBC returned ({@code Integer}, {@code BigDecimal}, text, date and time as text), and
 * the rows of each table come out in the order of the file, as they came out of the {@code SELECT}.
 * The file is never changed, and the table USER (personal data) is never exported.
 */
public final class LegacyDatabase implements AutoCloseable {

    /** Tables shared by all the configurations. */
    static final Set<String> GLOBAL_TABLES = Set.of("CATEGORY", "NUCLEUS", "JOINTS", "MU_POSITION");
    /** Nunca exportada (dados pessoais). */
    static final Set<String> SKIPPED_TABLES = Set.of("USER");

    public record ConfigurationInfo(int id, String owner, String name, String description,
                                    double durationMs, double stepMs) {
    }

    private record Table(String name, List<String> columns, List<String> types, List<List<Object>> rows) {
    }

    /** Em ordem de nome, como o banco listava as tabelas. */
    private final Map<String, Table> tables;

    private LegacyDatabase(Map<String, Table> tables) {
        this.tables = tables;
    }

    /**
     * @param databasePath the path without the extension, for example {@code legacy-db/remoto}
     */
    public static LegacyDatabase open(Path databasePath) {
        Path script = Path.of(databasePath + ".script");
        if (!Files.isRegularFile(script)) {
            throw new IllegalArgumentException("legacy database not found: " + script);
        }
        try {
            return new LegacyDatabase(parse(Files.readAllLines(script, StandardCharsets.ISO_8859_1)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<ConfigurationInfo> configurations() {
        Table t = table("CONFIGURATION");
        List<ConfigurationInfo> list = new ArrayList<>();
        for (List<Object> row : t.rows()) {
            Map<String, Object> r = named(t, row);
            list.add(new ConfigurationInfo(((Number) r.get("ID_CONFIGURATION")).intValue(), (String) r.get("CD_USER"),
                    (String) r.get("NM_CONFIGURATION"), (String) r.get("DS_CONFIGURATION"),
                    number(r.get("TFIN")), number(r.get("STEP"))));
        }
        list.sort(Comparator.comparingInt(ConfigurationInfo::id));
        return list;
    }

    public LegacyConfig export(int idConfiguration) {
        Map<String, LegacyConfig.Table> exported = new LinkedHashMap<>();
        for (Table t : tables.values()) {
            if (SKIPPED_TABLES.contains(t.name())) {
                continue;
            }
            int id = t.columns().indexOf("ID_CONFIGURATION");
            if (!GLOBAL_TABLES.contains(t.name()) && id < 0) {
                continue; // a table that belongs to no configuration
            }
            List<List<Object>> rows = new ArrayList<>();
            for (List<Object> row : t.rows()) {
                if (GLOBAL_TABLES.contains(t.name()) || ((Number) row.get(id)).intValue() == idConfiguration) {
                    rows.add(jsonRow(row));
                }
            }
            exported.put(t.name(), new LegacyConfig.Table(t.columns(), rows));
        }
        if (!exported.containsKey("CONFIGURATION") || exported.get("CONFIGURATION").rows().isEmpty()) {
            throw new IllegalArgumentException("configuration " + idConfiguration + " is not in the legacy database");
        }
        return new LegacyConfig(LegacyConfig.FORMAT, idConfiguration, exported);
    }

    /** A scenario ready for the site or the command line, with the original duration and step. */
    public Scenario exportScenario(int idConfiguration) {
        ConfigurationInfo info = configurations().stream()
                .filter(c -> c.id() == idConfiguration)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("configuration " + idConfiguration + " does not exist"));
        String description = (info.description() == null || info.description().isBlank())
                ? "Configuração " + idConfiguration + " do ReMoto original."
                : info.description();
        return new Scenario(null, info.name(), description, Scenario.CURRENT_SCHEMA_VERSION, idConfiguration,
                info.durationMs(), info.stepMs(), Scenario.ENGINE_LEGACY,
                LegacyJson.toMap(export(idConfiguration)));
    }

    @Override
    public void close() {
        // nada a liberar: o arquivo é lido inteiro na abertura
    }

    private Table table(String name) {
        Table t = tables.get(name);
        if (t == null) {
            throw new IllegalStateException("the table " + name + " is not in the legacy database");
        }
        return t;
    }

    private static Map<String, Object> named(Table t, List<Object> row) {
        Map<String, Object> r = new LinkedHashMap<>();
        for (int i = 0; i < t.columns().size(); i++) {
            r.put(t.columns().get(i), row.get(i));
        }
        return r;
    }

    private static double number(Object value) {
        return value == null ? 0 : ((Number) value).doubleValue();
    }

    /** How the export through JDBC wrote each value in the JSON. */
    private static List<Object> jsonRow(List<Object> row) {
        List<Object> json = new ArrayList<>(row.size());
        for (Object value : row) {
            if (value instanceof BigDecimal bd) {
                json.add(bd.stripTrailingZeros().scale() <= 0 ? bd.setScale(0) : bd.stripTrailingZeros());
            } else {
                json.add(value);
            }
        }
        return json;
    }

    // ---- leitura do remoto.script ---------------------------------------------------------------

    private static Map<String, Table> parse(List<String> lines) {
        Map<String, Table> tables = new TreeMap<>();
        String create = "CREATE MEMORY TABLE ";
        String insert = "INSERT INTO ";
        for (String line : lines) {
            if (line.startsWith(create)) {
                int open = line.indexOf('(');
                String name = unqualified(line.substring(create.length(), open).trim());
                List<String> columns = new ArrayList<>();
                List<String> types = new ArrayList<>();
                for (String part : splitTopLevel(line.substring(open + 1, line.lastIndexOf(')')))) {
                    part = part.trim();
                    if (part.startsWith("PRIMARY KEY") || part.startsWith("FOREIGN KEY")
                            || part.startsWith("UNIQUE") || part.startsWith("CONSTRAINT")) {
                        continue;
                    }
                    String[] tokens = part.split("\\s+", 3);
                    columns.add(tokens[0]);
                    types.add(tokens[1].replaceAll("\\(.*", ""));
                }
                tables.put(name, new Table(name, List.copyOf(columns), List.copyOf(types), new ArrayList<>()));
            } else if (line.startsWith(insert)) {
                int values = line.indexOf(" VALUES(");
                String name = unqualified(line.substring(insert.length(), values).trim());
                Table t = tables.get(name);
                if (t == null) {
                    throw new IllegalStateException("INSERT into a table without CREATE TABLE: " + name);
                }
                List<String> tokens = values(line.substring(values + " VALUES(".length(), line.lastIndexOf(')')));
                if (tokens.size() != t.columns().size()) {
                    throw new IllegalStateException("a row of " + name + " with " + tokens.size() + " values");
                }
                List<Object> row = new ArrayList<>(tokens.size());
                for (int i = 0; i < tokens.size(); i++) {
                    row.add(value(t.types().get(i), tokens.get(i)));
                }
                t.rows().add(row);
            }
        }
        return tables;
    }

    private static String unqualified(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(dot + 1);
    }

    /** What the {@code getObject} of JDBC returned for each type of column. */
    private static Object value(String type, String token) {
        if (token.equals("NULL")) {
            return null;
        }
        if (token.startsWith("'")) {
            String text = token.substring(1, token.length() - 1).replace("''", "'");
            return type.equals("TIMESTAMP") ? Timestamp.valueOf(text).toString() : text;
        }
        return switch (type) {
            case "INTEGER", "SMALLINT", "TINYINT" -> Integer.valueOf(token);
            case "BIGINT" -> Long.valueOf(token);
            case "NUMERIC", "DECIMAL" -> new BigDecimal(token);
            case "DOUBLE", "FLOAT", "REAL" -> Double.valueOf(token);
            case "BOOLEAN" -> Boolean.valueOf(token);
            default -> token;
        };
    }

    /** The values of a VALUES(...): numbers, NULL and texts in quotes (with '' for the quote). */
    private static List<String> values(String text) {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < text.length()) {
            int start = i;
            if (text.charAt(i) == '\'') {
                i++;
                while (true) {
                    if (text.charAt(i) == '\'') {
                        if (i + 1 < text.length() && text.charAt(i + 1) == '\'') {
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    i++;
                }
            } else {
                while (i < text.length() && text.charAt(i) != ',') {
                    i++;
                }
            }
            tokens.add(text.substring(start, i).trim());
            i++; // a vírgula
        }
        return tokens;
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
