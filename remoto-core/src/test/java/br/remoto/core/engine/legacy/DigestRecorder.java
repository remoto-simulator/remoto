package br.remoto.core.engine.legacy;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;

/**
 * A run context for long runs: each output goes through a SHA-256 as it arrives, and nothing but
 * the digest and the spike trains is kept.
 *
 * <p>{@link Recorder} keeps every output as text, which is what the 40 ms references are hashed
 * from; at the declared duration of a scenario that text is hundreds of megabytes. The text hashed
 * here is the same, output by output (same header, same number format), so the digest of one
 * output is the SHA-256 of what {@code Recorder} would hold for it.
 *
 * <p>With a directory, the same text is also written there, one gzip file per output, so that a
 * run whose hash differs can be compared file by file with another.
 */
final class DigestRecorder implements RunContext, ResultSink {

    /** Rows of text gathered before they go to the digest and to the file. */
    private static final int CHUNK = 1 << 16;

    private final int threads;
    private final Path csvDir;

    /** Output name to the SHA-256 of its text, in name order. */
    final Map<String, String> digests = new TreeMap<>();
    final Map<String, int[]> spikeUnits = new TreeMap<>();
    final Map<String, double[]> spikeTimes = new TreeMap<>();

    /** How many values of the series were NaN or infinite. */
    long nonFinite;

    /**
     * @param threads the thread budget of the run; the result is the same with any value
     * @param csvDir  where to write the outputs as text, or null to keep only the digests
     */
    DigestRecorder(int threads, Path csvDir) {
        this.threads = threads;
        this.csvDir = csvDir;
    }

    @Override
    public void progress(double fraction) {
    }

    @Override
    public boolean isCancelled() {
        return false;
    }

    @Override
    public int threadBudget() {
        return threads;
    }

    @Override
    public ResultSink results() {
        return this;
    }

    @Override
    public void series(String name, String unit, double[] timeMs, double[] values) {
        try (Output out = new Output(name)) {
            out.text.append("t_ms,valor[").append(unit).append("]\n");
            for (int i = 0; i < timeMs.length; i++) {
                if (!Double.isFinite(values[i])) {
                    nonFinite++;
                }
                out.text.append(timeMs[i]).append(',').append(values[i]).append('\n');
                out.rowDone();
            }
        }
    }

    @Override
    public void spikes(String name, int[] units, double[] timeMs) {
        spikeUnits.put(name, units.clone());
        spikeTimes.put(name, timeMs.clone());
        try (Output out = new Output(name)) {
            out.text.append("t_ms,unidade\n");
            for (int i = 0; i < timeMs.length; i++) {
                out.text.append(timeMs[i]).append(',').append(units[i]).append('\n');
                out.rowDone();
            }
        }
    }

    @Override
    public void table(String name, java.util.List<Column> columns) {
        try (Output out = new Output(name)) {
            for (int j = 0; j < columns.size(); j++) {
                out.text.append(j == 0 ? "" : ",").append(columns.get(j).name());
            }
            out.text.append('\n');
            int size = columns.isEmpty() ? 0 : columns.get(0).size();
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < columns.size(); j++) {
                    out.text.append(j == 0 ? "" : ",").append(columns.get(j).cell(i));
                }
                out.text.append('\n');
                out.rowDone();
            }
        }
    }

    /**
     * One SHA-256 for the whole run: of the lines {@code name}, {@code digest of that output}, in
     * name order. Not the hash {@link Recorder#sha256()} gives, which is taken over the texts
     * themselves and needs all of them in memory.
     */
    String sha256() {
        MessageDigest md = sha256Digest();
        digests.forEach((name, digest) ->
                md.update((name + "\n" + digest + "\n").getBytes(StandardCharsets.UTF_8)));
        return HexFormat.of().formatHex(md.digest());
    }

    /** How many different units have a spike of the train {@code name} in [fromMs, toMs). */
    int unitsFiring(String name, double fromMs, double toMs) {
        int[] units = spikeUnits.get(name);
        double[] times = spikeTimes.get(name);
        if (units == null) {
            throw new IllegalStateException("the run has no spike train " + name + "; it has " + spikeUnits.keySet());
        }
        java.util.Set<Integer> firing = new java.util.HashSet<>();
        for (int i = 0; i < times.length; i++) {
            if (times[i] >= fromMs && times[i] < toMs) {
                firing.add(units[i]);
            }
        }
        return firing.size();
    }

    private static MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The text of one output on its way to the digest and, with a directory, to its file. */
    private final class Output implements AutoCloseable {

        final StringBuilder text = new StringBuilder(CHUNK * 24);
        private final String name;
        private final MessageDigest md = sha256Digest();
        private final OutputStream file;
        private int rows;

        Output(String name) {
            this.name = name;
            try {
                if (csvDir == null) {
                    file = null;
                } else {
                    Files.createDirectories(csvDir);
                    file = new GZIPOutputStream(Files.newOutputStream(
                            csvDir.resolve(name.replaceAll("[^A-Za-z0-9._-]", "_") + ".csv.gz")), 1 << 16);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        void rowDone() {
            if (++rows % CHUNK == 0) {
                flush();
            }
        }

        private void flush() {
            byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
            text.setLength(0);
            md.update(bytes);
            if (file != null) {
                try {
                    file.write(bytes);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        @Override
        public void close() {
            flush();
            if (file != null) {
                try {
                    file.close();
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
            digests.put(name, HexFormat.of().formatHex(md.digest()));
        }
    }
}
