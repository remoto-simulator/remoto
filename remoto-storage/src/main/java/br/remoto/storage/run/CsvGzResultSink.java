package br.remoto.storage.run;

import br.remoto.core.engine.ResultSink;
import br.remoto.storage.StorageFiles;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/**
 * Writes each result as {@code results/<name>.csv.gz}. Compressed CSV opens directly in Python
 * (pandas), MATLAB and R. It does not create the folder: if the run was deleted during the
 * simulation, the write fails instead of bringing the folder back.
 */
public final class CsvGzResultSink implements ResultSink {

    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,63}$");

    private final Path dir;

    public CsvGzResultSink(Path dir) {
        this.dir = dir;
    }

    @Override
    public void series(String name, String unit, double[] timeMs, double[] values) {
        if (timeMs.length != values.length) {
            throw new IllegalArgumentException("time and values of different sizes");
        }
        write(name, "t_ms,valor[" + unit + "]", w -> {
            for (int i = 0; i < timeMs.length; i++) {
                w.append(Double.toString(timeMs[i])).append(',').append(Double.toString(values[i])).append('\n');
            }
        });
    }

    @Override
    public void spikes(String name, int[] units, double[] timeMs) {
        if (timeMs.length != units.length) {
            throw new IllegalArgumentException("time and units of different sizes");
        }
        write(name, "t_ms,unidade", w -> {
            for (int i = 0; i < timeMs.length; i++) {
                w.append(Double.toString(timeMs[i])).append(',').append(Integer.toString(units[i])).append('\n');
            }
        });
    }

    @Override
    public void table(String name, List<Column> columns) {
        if (columns.isEmpty()) {
            throw new IllegalArgumentException("a table without columns: " + name);
        }
        int size = columns.get(0).size();
        StringBuilder header = new StringBuilder();
        for (Column c : columns) {
            if (c.size() != size) {
                throw new IllegalArgumentException("columns of different sizes in " + name);
            }
            if (c.name().indexOf(',') >= 0 || c.name().indexOf('\n') >= 0) {
                throw new IllegalArgumentException("invalid column name: " + c.name());
            }
            header.append(header.isEmpty() ? "" : ",").append(c.name());
        }
        write(name, header.toString(), w -> {
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < columns.size(); j++) {
                    if (j > 0) {
                        w.append(',');
                    }
                    w.append(csv(columns.get(j).cell(i)));
                }
                w.append('\n');
            }
        });
    }

    /** Text with a comma, quotes or a line break goes between quotes (RFC 4180). */
    private static String csv(String cell) {
        if (cell.indexOf(',') < 0 && cell.indexOf('"') < 0 && cell.indexOf('\n') < 0) {
            return cell;
        }
        return '"' + cell.replace("\"", "\"\"") + '"';
    }

    private void write(String name, String header, Rows rows) {
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("invalid result name: " + name);
        }
        try {
            Path tmp = Files.createTempFile(dir, "." + name, ".tmp");
            try {
                try (Writer w = new BufferedWriter(new OutputStreamWriter(
                        new GZIPOutputStream(Files.newOutputStream(tmp)), StandardCharsets.UTF_8))) {
                    w.append(header).append('\n');
                    rows.write(w);
                }
                StorageFiles.moveAtomically(tmp, dir.resolve(name + ".csv.gz"));
            } finally {
                Files.deleteIfExists(tmp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @FunctionalInterface
    private interface Rows {
        void write(Writer w) throws IOException;
    }
}
