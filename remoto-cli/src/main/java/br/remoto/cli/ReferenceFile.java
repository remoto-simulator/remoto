package br.remoto.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The reference distribution of a coverage measure, read from one column of a CSV file: the values
 * of a quantity (mean discharge rate, ISI CV, ISI CV2) across recorded units, one per line.
 *
 * <p>The file is plain: one value per line and column, separated by comma, semicolon or tab; lines
 * that start with {@code #} and blank lines are skipped, and so are empty cells (a unit that has no
 * value of that quantity). A first line that is not all numbers is the header.
 *
 * @param file   the file read
 * @param column the column taken: its name in the header, or its number (from 1) without one
 * @param values the values, in the order of the file
 */
record ReferenceFile(Path file, String column, double[] values) {

    /**
     * Reads {@code FILE[:COLUMN]}. The column is a name of the header or a number from 1; without
     * it, the only column of the file or the one named as {@code quantity}.
     *
     * @param spec     the file and, after the last colon, the column
     * @param quantity the name of the quantity the reference is of, the default column name
     * @throws IllegalArgumentException when the file cannot be read or has no such column
     */
    static ReferenceFile read(String spec, String quantity) {
        Path file = path(spec);
        String column = null;
        // The whole text is tried first, so that C:\data\ref.csv is a file and not the column
        // \data\ref.csv of the file C.
        if (file == null || !Files.isRegularFile(file)) {
            int colon = spec.lastIndexOf(':');
            Path before = colon > 0 ? path(spec.substring(0, colon)) : null;
            if (before == null || !Files.isRegularFile(before)) {
                throw new IllegalArgumentException("arquivo de referência não encontrado: " + spec);
            }
            file = before;
            column = spec.substring(colon + 1).trim();
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("não foi possível ler " + file + " (CSV em UTF-8): " + e.getMessage());
        }
        List<String[]> rows = new ArrayList<>();
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = i == 0 ? lines.get(i).replace("\uFEFF", "") : lines.get(i);
            if (line.isBlank() || line.stripLeading().startsWith("#")) {
                continue;
            }
            String separator = line.contains("\t") ? "\t" : line.contains(";") ? ";" : ",";
            String[] cells = line.split(separator, -1);
            for (int c = 0; c < cells.length; c++) {
                cells[c] = cells[c].trim().replaceAll("^\"|\"$", "");
            }
            rows.add(cells);
            numbers.add(i + 1);
        }
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("o arquivo de referência " + file + " está vazio");
        }
        String[] header = isHeader(rows.get(0)) ? rows.get(0) : null;
        int index = column(header, rows.get(0).length, column, quantity, file);
        String name = header != null ? header[index] : Integer.toString(index + 1);
        List<Double> values = new ArrayList<>();
        for (int r = header != null ? 1 : 0; r < rows.size(); r++) {
            String[] cells = rows.get(r);
            if (index >= cells.length || cells[index].isEmpty()) {
                continue;
            }
            try {
                double v = Double.parseDouble(cells[index]);
                if (Double.isFinite(v)) {
                    values.add(v);
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(file + ", linha " + numbers.get(r) + ": \"" + cells[index]
                        + "\" não é um número (coluna " + name + "; decimal com ponto)");
            }
        }
        if (values.size() < 2) {
            throw new IllegalArgumentException("a coluna " + name + " de " + file + " tem " + values.size()
                    + " valor(es): uma distribuição de referência precisa de pelo menos dois");
        }
        return new ReferenceFile(file, name, values.stream().mapToDouble(Double::doubleValue).toArray());
    }

    private static Path path(String text) {
        try {
            return Path.of(text.trim());
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** A first line is a header unless every cell of it is a number (or empty). */
    private static boolean isHeader(String[] cells) {
        for (String cell : cells) {
            if (cell.isEmpty()) {
                continue;
            }
            try {
                Double.parseDouble(cell);
            } catch (NumberFormatException e) {
                return true;
            }
        }
        return false;
    }

    private static int column(String[] header, int width, String column, String quantity, Path file) {
        String columns = header != null ? String.join(", ", header) : "1 a " + width;
        if (column == null || column.isEmpty()) {
            if (width == 1) {
                return 0;
            }
            int byQuantity = find(header, quantity);
            if (byQuantity >= 0) {
                return byQuantity;
            }
            throw new IllegalArgumentException(file + " tem " + width + " colunas (" + columns + "): diga qual com "
                    + file.getFileName() + ":COLUNA");
        }
        int byName = find(header, column);
        if (byName >= 0) {
            return byName;
        }
        try {
            int number = Integer.parseInt(column);
            if (number >= 1 && number <= width) {
                return number - 1;
            }
        } catch (NumberFormatException e) {
            // not a number: an unknown name, reported below
        }
        throw new IllegalArgumentException(file + " não tem a coluna " + column + " (há " + columns + ")");
    }

    private static int find(String[] header, String name) {
        if (header == null || name == null) {
            return -1;
        }
        for (int i = 0; i < header.length; i++) {
            if (header[i].toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT))) {
                return i;
            }
        }
        return -1;
    }
}
