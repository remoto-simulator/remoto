package br.remoto.cli;

import br.remoto.core.protocol.ScenarioParameter;
import br.remoto.core.scenario.Scenario;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The design of a batch ({@code remoto sweep --design FILE.csv}, issue #121): one row per
 * simulation, one column per parameter, and an optional column {@code seed}. It is what
 * simulation-based inference (issue #112) and a global sensitivity analysis (issue #131) need: each
 * simulation with its own vector of parameters and its own seed, where {@code --param} varies one
 * parameter per batch.
 *
 * <p>The header names each column with the address {@code --param} takes: a cell of a table
 * ({@code NERVE:CD_NERVE=PTN:PEAK}), a path of the settings
 * ({@code settings.nerveStimulus.PTN.pulseWidth}) or {@code durationMs}; and {@code seed}, whose
 * cells are whole numbers. An address with commas goes between double quotes, as a spreadsheet
 * writes it. The separator is the comma, or the semicolon or the tab when the header has one; the
 * decimal separator is always the point. Lines that start with {@code #} and blank lines are
 * skipped, and so is a byte order mark.
 *
 * <p>Each row gives the scenario of the batch with its parameters set in the order of the columns,
 * and its seed when there is a column {@code seed}. Without one, every row runs with the seed of the
 * scenario, or that of {@code --seed}.
 *
 * @param file       the file read
 * @param names      the columns of the parameters, as the header writes them, without {@code seed}
 * @param parameters the parameter of each of those columns
 * @param seeded     whether the file has a column {@code seed}
 * @param rows       the rows, in the order of the file
 */
record DesignFile(Path file, List<String> names, List<ScenarioParameter> parameters, boolean seeded,
                  List<Row> rows) {

    /** The column of the seeds. */
    static final String SEED = "seed";

    /** The column of sweep.csv with the engine of each row, as its manifest names it. */
    static final String ENGINE = "engineVersion";

    /**
     * A number as a person or a spreadsheet writes it, with the point: not the hexadecimal, the
     * {@code NaN}, the {@code Infinity} or the trailing {@code d} and {@code f} that
     * {@link Double#parseDouble} also takes.
     */
    private static final Pattern NUMBER = Pattern.compile("[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?");

    /**
     * One row of the design.
     *
     * @param line   its line in the file, from 1
     * @param cells  the values of the parameters as the file writes them, in the order of {@link #names}
     * @param values the same values as numbers
     * @param seed   the seed of the row, or null without a column {@code seed}
     */
    record Row(int line, List<String> cells, double[] values, Long seed) {
    }

    DesignFile {
        names = List.copyOf(names);
        parameters = List.copyOf(parameters);
        rows = List.copyOf(rows);
    }

    /**
     * Reads a design.
     *
     * @throws IllegalArgumentException when the file cannot be read, a column is not a parameter, or
     *     a cell is not a number; the message names the line and the column
     */
    static DesignFile read(Path file) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("não foi possível ler o plano " + file + " (CSV em UTF-8): "
                    + e.getMessage());
        }
        List<String> header = null;
        char separator = ',';
        List<String> names = new ArrayList<>();
        List<ScenarioParameter> parameters = new ArrayList<>();
        int seedColumn = -1;
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = i == 0 ? lines.get(i).replace("﻿", "") : lines.get(i);
            if (line.isBlank() || line.stripLeading().startsWith("#")) {
                continue;
            }
            int number = i + 1;
            if (header == null) {
                separator = line.indexOf('\t') >= 0 ? '\t' : line.indexOf(';') >= 0 ? ';' : ',';
                header = split(line, separator, file, number);
                Set<String> seen = new HashSet<>();
                for (int c = 0; c < header.size(); c++) {
                    String name = header.get(c);
                    if (name.isEmpty()) {
                        throw new IllegalArgumentException(where(file, number) + ": a coluna " + (c + 1)
                                + " do cabeçalho está vazia");
                    }
                    if (!seen.add(name)) {
                        throw new IllegalArgumentException(where(file, number) + ": a coluna " + name
                                + " aparece duas vezes no cabeçalho");
                    }
                    if (name.equals(SEED)) {
                        seedColumn = c;
                        continue;
                    }
                    try {
                        parameters.add(ScenarioParameter.parse(name));
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException(where(file, number) + ", coluna " + name + ": "
                                + e.getMessage());
                    }
                    names.add(name);
                }
                continue;
            }
            List<String> cells = split(line, separator, file, number);
            if (cells.size() != header.size()) {
                throw new IllegalArgumentException(where(file, number) + ": " + cells.size() + " células, e o"
                        + " cabeçalho tem " + header.size() + " colunas"
                        + (separator == ',' ? " (o separador decimal é o ponto: 12.5, e não 12,5)" : ""));
            }
            List<String> texts = new ArrayList<>();
            double[] values = new double[names.size()];
            Long seed = null;
            int k = 0;
            for (int c = 0; c < cells.size(); c++) {
                String cell = cells.get(c);
                if (c == seedColumn) {
                    try {
                        seed = Long.parseLong(cell);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(where(file, number) + ", coluna seed: " + quoted(cell)
                                + " não é um número inteiro");
                    }
                    continue;
                }
                values[k] = number(cell, file, number, header.get(c));
                texts.add(cell);
                k++;
            }
            rows.add(new Row(number, texts, values, seed));
        }
        if (header == null) {
            throw new IllegalArgumentException("o plano " + file + " está vazio: a primeira linha é o cabeçalho, com"
                    + " uma coluna por parâmetro, e cada linha seguinte é uma simulação");
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("o plano " + file + " só tem o cabeçalho: cada linha depois dele é"
                    + " uma simulação");
        }
        return new DesignFile(file, names, parameters, seedColumn >= 0, rows);
    }

    /** The scenario of {@code row}: {@code base} with the parameters of the row, in the order of the columns, and its seed. */
    Scenario scenario(Scenario base, Row row) {
        Scenario scenario = base;
        for (int c = 0; c < parameters.size(); c++) {
            scenario = parameters.get(c).apply(scenario, row.values()[c]);
        }
        return row.seed() == null ? scenario : scenario.withSeed(row.seed());
    }

    private static double number(String cell, Path file, int line, String column) {
        if (!NUMBER.matcher(cell).matches()) {
            throw new IllegalArgumentException(where(file, line) + ", coluna " + column + ": " + quoted(cell)
                    + " não é um número (o separador decimal é o ponto: 12.5)");
        }
        double value = Double.parseDouble(cell);
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(where(file, line) + ", coluna " + column + ": " + quoted(cell)
                    + " não é um número finito");
        }
        return value;
    }

    /**
     * The cells of a line, each trimmed: a cell between double quotes keeps the separators inside
     * it, and two double quotes inside it are one.
     */
    static List<String> split(String line, char separator, Path file, int number) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    cell.append(c);
                }
            } else if (c == '"' && !quoted && cell.toString().isBlank()) {
                inQuotes = true;
                quoted = true;
                cell.setLength(0);
            } else if (c == separator) {
                cells.add(cell.toString().trim());
                cell.setLength(0);
                quoted = false;
            } else if (quoted && !Character.isWhitespace(c)) {
                throw new IllegalArgumentException(where(file, number) + ": texto depois das aspas que fecham uma"
                        + " célula");
            } else {
                cell.append(c);
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException(where(file, number) + ": aspas abertas e não fechadas");
        }
        cells.add(cell.toString().trim());
        return cells;
    }

    private static String where(Path file, int line) {
        return "plano " + file + ", linha " + line;
    }

    private static String quoted(String cell) {
        return cell.isEmpty() ? "a célula vazia" : "\"" + cell + "\"";
    }
}
