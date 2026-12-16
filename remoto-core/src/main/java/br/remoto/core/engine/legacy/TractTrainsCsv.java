package br.remoto.core.engine.legacy;

import br.remoto.core.simulation.ReMoto;
import br.remoto.core.text.Texts;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The spike trains of a descending tract in a CSV file, one spike per line, {@code axon,time_ms}
 * (issue #138): the file that {@code Scenario.set_tract_trains} of pyremoto reads (issue #106),
 * read here by the same rules, so that the editor of the browser and pyremoto give a tract the same
 * trains from the same file. The files of {@code python/tests/data/tract_trains}, read by the tests
 * of both, hold them to it.
 *
 * <p>The rules, those of pyremoto:
 * <ul>
 * <li>a line is {@code axon,time_ms}; columns after the second are not read, and a line with nothing
 * but separators and spaces is skipped;</li>
 * <li>the axons are counted from 0, in any order; a first line that is not two numbers is a header,
 * and any other such line is refused, with its number;</li>
 * <li>the tract gets as many axons as the highest axon plus one, or the number given;</li>
 * <li>the times of each axon are sorted; they are finite and from 0 ms, and an axon may not have the
 * same time twice.</li>
 * </ul>
 * A field between double quotes is read without them, and a mark of byte order at the start of the
 * file is not part of its first field (a CSV saved as UTF-8 by a spreadsheet starts with one).
 *
 * <p>The numbers are written as in a program: an integer axon, and a time with a decimal point and,
 * if it has one, an exponent ({@code 12.5}, {@code 1e3}). Python reads a few more spellings
 * ({@code 1_000}, digits of other scripts), which no program writes in a CSV, and Java reads others
 * ({@code 1.5f}, {@code 0x1p3}), which this class refuses as Python does.
 *
 * <p>Two limits apply here and not in pyremoto: the file must have a spike, since a tract with no
 * spike is a tract switched off, which its Active field already says; and a tract takes at most
 * {@link #MAX_AXONS} axons and {@link #MAX_SPIKES} spikes, because the trains go into the scenario,
 * which the editor reads whole at every screen.
 */
public final class TractTrainsCsv {

    /**
     * The most axons a file may give a tract: the most cells of a type that the editor accepts
     * ({@link ReMoto#maxNeuronsPerType}). The tracts of the original database have at most 400.
     */
    public static final int MAX_AXONS = ReMoto.maxNeuronsPerType;

    /**
     * The most spikes a file may give a tract. Public scenario C9 has about 24 thousand in 329 kB,
     * so this is about 14 MB of scenario.
     */
    public static final int MAX_SPIKES = 1_000_000;

    private static final Pattern AXON = Pattern.compile("[+-]?[0-9]+");
    private static final Pattern TIME = Pattern.compile("[+-]?([0-9]+(\\.[0-9]*)?|\\.[0-9]+)([eE][+-]?[0-9]+)?");
    /** What Python reads as a number that is not finite; refused afterwards, axon by axon, as there. */
    private static final Pattern NOT_FINITE = Pattern.compile("[+-]?(nan|inf|infinity)", Pattern.CASE_INSENSITIVE);

    private TractTrainsCsv() {
    }

    /**
     * Reads the trains of a file.
     *
     * @param in    the file, as text
     * @param axons the number of axons of the tract, or {@code null} for the highest axon plus one
     * @return one array of times (ms) per axon, sorted
     * @throws IllegalArgumentException when the file breaks a rule; the message says which, and the
     *                                  line when it is one line
     */
    public static double[][] read(Reader in, Integer axons) throws IOException {
        if (axons != null && (axons < 1 || axons > MAX_AXONS)) {
            throw new IllegalArgumentException(text("axons", "o número de axônios vai de 1 a {0}",
                    Integer.toString(MAX_AXONS)));
        }
        int limit = axons == null ? MAX_AXONS : axons;
        List<List<Double>> byAxon = new ArrayList<>();
        int highest = -1;
        int spikes = 0;
        BufferedReader lines = in instanceof BufferedReader b ? b : new BufferedReader(in);
        String line;
        int number = 0;
        while ((line = lines.readLine()) != null) {
            number++;
            if (number == 1 && line.startsWith("﻿")) {
                line = line.substring(1);
            }
            String[] fields = fields(line);
            if (String.join("", fields).strip().isEmpty()) {
                continue;
            }
            String axonText = fields[0].strip();
            String timeText = fields.length > 1 ? fields[1].strip() : "";
            if (!AXON.matcher(axonText).matches()
                    || !(TIME.matcher(timeText).matches() || NOT_FINITE.matcher(timeText).matches())) {
                if (number == 1) {
                    continue; // a header
                }
                String shown = line.length() > 60 ? line.substring(0, 60) + "…" : line;
                throw new IllegalArgumentException(line.contains(";")
                        ? text("line.semicolon", "linha {0}: esperado axônio,instante_ms, e veio \"{1}\"; o"
                                + " separador é a vírgula, e o decimal, o ponto", Integer.toString(number), shown)
                        : text("line", "linha {0}: esperado axônio,instante_ms, e veio \"{1}\"",
                                Integer.toString(number), shown));
            }
            long axon;
            try {
                axon = Long.parseLong(axonText);
            } catch (NumberFormatException e) { // more digits than a long: far above any limit
                axon = axonText.startsWith("-") ? -1 : Long.MAX_VALUE;
            }
            if (axon < 0) {
                throw new IllegalArgumentException(text("negative", "linha {0}: os axônios contam a partir de 0",
                        Integer.toString(number)));
            }
            if (axon >= limit) {
                throw new IllegalArgumentException(axons == null
                        ? text("axons.max", "linha {0}: o axônio {1}, mas um trato tem no máximo {2} axônios",
                                Integer.toString(number), Long.toString(axon), Integer.toString(MAX_AXONS))
                        : text("axons.given", "linha {0}: o axônio {1}, mas o trato tem {2} axônios",
                                Integer.toString(number), Long.toString(axon), Integer.toString(axons)));
            }
            if (++spikes > MAX_SPIKES) {
                throw new IllegalArgumentException(text("spikes.max", "mais de {0} disparos: o limite de um trato",
                        Integer.toString(MAX_SPIKES)));
            }
            while (byAxon.size() <= axon) {
                byAxon.add(new ArrayList<>());
            }
            byAxon.get((int) axon).add(NOT_FINITE.matcher(timeText).matches() ? Double.NaN : Double.parseDouble(timeText));
            highest = (int) Math.max(highest, axon);
        }
        if (spikes == 0) {
            throw new IllegalArgumentException(text("empty", "o arquivo não tem nenhum disparo"));
        }
        int count = axons == null ? highest + 1 : axons;
        double[][] trains = new double[count][];
        for (int axon = 0; axon < count; axon++) {
            List<Double> given = axon < byAxon.size() ? byAxon.get(axon) : List.of();
            double[] times = given.stream().mapToDouble(Double::doubleValue).toArray();
            Arrays.sort(times);
            for (int k = 0; k < times.length; k++) {
                if (!Double.isFinite(times[k]) || times[k] < 0) {
                    throw new IllegalArgumentException(text("times", "axônio {0}: os instantes são finitos e a partir"
                            + " de 0 ms", Integer.toString(axon)));
                }
                if (k > 0 && times[k] == times[k - 1]) {
                    throw new IllegalArgumentException(text("twice", "axônio {0}: o mesmo instante duas vezes",
                            Integer.toString(axon)));
                }
            }
            trains[axon] = times;
        }
        return trains;
    }

    /**
     * The trains as a file that {@link #read} gives back the same: a header, then one line per spike,
     * axon by axon. Each time is written with the fewest digits that read back as the same number.
     */
    public static String write(double[][] trains) {
        StringBuilder out = new StringBuilder("axon,time_ms\n");
        for (int axon = 0; axon < trains.length; axon++) {
            for (double t : trains[axon]) {
                out.append(axon).append(',').append(Double.toString(t)).append('\n');
            }
        }
        return out.toString();
    }

    /** How many spikes the trains have. */
    public static int spikes(double[][] trains) {
        int spikes = 0;
        for (double[] train : trains) {
            spikes += train.length;
        }
        return spikes;
    }

    /** How many spikes come after {@code durationMs}, which a run of that length does not reach. */
    public static int after(double[][] trains, double durationMs) {
        int after = 0;
        for (double[] train : trains) {
            for (double t : train) {
                if (t > durationMs) {
                    after++;
                }
            }
        }
        return after;
    }

    /** The fields of a line, split at the commas, each without the double quotes around it. */
    private static String[] fields(String line) {
        String[] fields = line.split(",", -1);
        for (int i = 0; i < fields.length; i++) {
            String f = fields[i];
            if (f.length() >= 2 && f.startsWith("\"") && f.endsWith("\"")) {
                fields[i] = f.substring(1, f.length() - 1).replace("\"\"", "\"");
            }
        }
        return fields;
    }

    private static String text(String key, String fallback, String... args) {
        return Texts.text("tractTrainsCsv." + key, fallback, (Object[]) args);
    }
}
