package br.remoto.cli;

import br.remoto.core.model.emg.EmgNoiseCalibration;
import br.remoto.core.model.emg.LayeredEmgNoise;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

/**
 * {@code remoto emg-noise registro.csv --fs 2048 --rest 0:3}: the levels of the layered EMG noise
 * of a setup, measured on rest segments of a real recording ({@link EmgNoiseCalibration}), written
 * with the names of the fields of the result screen and of the parameters of the API (issue #21).
 * The user-facing text is in Portuguese, like the other commands.
 */
@Command(name = "emg-noise",
        description = "Measures the noise of a real EMG recording at rest and gives the levels of the layered "
                + "noise of the results screen.")
final class EmgNoiseCommand implements Callable<Integer> {

    @Spec
    CommandSpec spec;

    @Parameters(index = "0", description = "text or CSV file with the recording, one sample per line; "
            + "lines that are not numbers (header, comments with #) are skipped")
    Path file;

    @Option(names = "--fs", required = true, description = "sampling rate of the recording (Hz)")
    double fs;

    @Option(names = "--column", description = "column of the signal, counted from 1 (default: the last one)")
    Integer column;

    @Option(names = "--unit", defaultValue = "uV", description = "unit of the signal in the file: uV, mV or V "
            + "(default: uV)")
    String unit;

    @Option(names = "--rest", description = "a stretch of rest, in seconds, as start:end, of at least 1 s; "
            + "repeat the option for several stretches (default: the whole recording)")
    List<String> rest;

    @Option(names = "--mains", description = "frequency of the mains, in Hz (default: detected, 50 or 60)")
    Double mains;

    @Option(names = "--up-to", description = "upper limit of the band of the recording, the low-pass filter of "
            + "the amplifier, in Hz (default: half the sampling rate)")
    Double upTo;

    @Option(names = "--ac-coupling", defaultValue = "10", description = "AC coupling of the amplifier, in Hz; "
            + "it is not estimated from the recording (default: 10)")
    double acCoupling;

    @Override
    public Integer call() {
        PrintWriter out = spec.commandLine().getOut();
        PrintWriter err = spec.commandLine().getErr();
        try {
            double[] signal = read(file, column, factor(unit));
            List<double[]> segments = segments(signal, fs, rest);
            EmgNoiseCalibration.Result r = EmgNoiseCalibration.fromRest(segments, fs,
                    mains == null ? Double.NaN : mains, upTo == null ? Double.NaN : upTo, acCoupling);
            report(out, r);
            return 0;
        } catch (IOException e) {
            err.println("error: could not read " + file + ": " + e.getMessage());
            return 2;
        } catch (IllegalArgumentException e) {
            err.println("error: " + e.getMessage());
            return 2;
        }
    }

    private void report(PrintWriter out, EmgNoiseCalibration.Result r) {
        LayeredEmgNoise.Profile p = r.profile();
        out.printf(Locale.ROOT, "Recording: %s, %s Hz, %d stretch(es) of rest, %.1f s%n", file.getFileName(),
                n(fs), r.segments(), r.seconds());
        out.printf(Locale.ROOT, "  floor              %s µV RMS (from %s Hz to %s Hz, without the mains lines)%n",
                n(p.floorUv()), n(r.floorFromHz()), n(p.floorUpToHz()));
        out.printf(Locale.ROOT, "  slope              %s%s%n", n(p.slope()), r.slopeFitted()
                ? " (fitted from " + n(r.slopeFromHz()) + " to " + n(r.slopeToHz()) + " Hz)"
                : " (band too narrow to fit: the default)");
        out.printf(Locale.ROOT, "  AC coupling        %s Hz (given, not estimated)%n", n(p.acCouplingHz()));
        out.printf(Locale.ROOT, "  floor up to        %s Hz%n", n(p.floorUpToHz()));
        out.printf(Locale.ROOT, "  mains              %s µV RMS at %s Hz (%s)%n", n(p.mainsUv()), n(p.mainsHz()),
                r.mainsDetected() ? "frequency detected" : "frequency given");
        out.printf(Locale.ROOT, "  drift              %s µV RMS (below 1 Hz)%n", n(p.driftUv()));
        out.println();
        out.println("On the results screen: EMG, EMG noise, Noise model Layered, with the SNR field empty and these "
                + "values.");
        // the EMG is a graphic of a muscle: without type=biomechanical the API looked for it among
        // the neural graphics and answered 404 (issue #73, G29)
        out.println("By the API (/api/runs/{id}/view?...; put the muscle in place of SOL):");
        out.printf(Locale.ROOT, "type=biomechanical&nucleus=SOL&graphic=EMG&emgNoiseModel=layered&emgSnrDb=none&emgFloorUv=%s&emgSlope=%s&emgAcHz=%s"
                        + "&emgFloorUpToHz=%s&emgMainsUv=%s&emgMainsHz=%s&emgDriftUv=%s%n",
                n(p.floorUv()), n(p.slope()), n(p.acCouplingHz()), n(p.floorUpToHz()), n(p.mainsUv()),
                n(p.mainsHz()), n(p.driftUv()));
        out.flush();
    }

    /** Three significant digits at least, without trailing zeros. */
    static String n(double v) {
        String s = Math.abs(v) >= 100 || v == Math.rint(v) ? String.format(Locale.ROOT, "%.1f", v)
                : String.format(Locale.ROOT, "%.3g", v);
        if (s.contains(".") && !s.contains("e")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s;
    }

    static double factor(String unit) {
        return switch (unit.trim().toLowerCase(Locale.ROOT)) {
            case "uv", "µv" -> 1;
            case "mv" -> 1e3;
            case "v" -> 1e6;
            default -> throw new IllegalArgumentException("unknown unit: " + unit + " (use uV, mV or V)");
        };
    }

    /**
     * The signal of the file, in µV. Separators: comma or blanks; with a semicolon or a tab, the
     * comma is the decimal one. A line whose column is not a number is skipped.
     */
    static double[] read(Path file, Integer column, double factor) throws IOException {
        List<Double> values = new ArrayList<>();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String t = line.strip();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] cells = t.contains(";") || t.contains("\t")
                    ? t.replace(',', '.').split("[;\\t]+")
                    : t.split("[,\\s]+");
            int c = column == null ? cells.length - 1 : column - 1;
            if (c < 0) {
                throw new IllegalArgumentException("the column is counted from 1: " + column);
            }
            if (c >= cells.length) {
                continue;
            }
            try {
                values.add(Double.parseDouble(cells[c].strip()) * factor);
            } catch (NumberFormatException e) {
                // a header, or a cell that is not a sample
            }
        }
        if (values.isEmpty()) {
            throw new IllegalArgumentException("no sample in " + file);
        }
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** The rest segments asked for, as {@code start:end} in seconds; the whole recording if none. */
    static List<double[]> segments(double[] signal, double fs, List<String> rest) {
        if (rest == null || rest.isEmpty()) {
            return List.of(signal);
        }
        List<double[]> out = new ArrayList<>();
        for (String r : rest) {
            String[] ab = r.split(":");
            if (ab.length != 2) {
                throw new IllegalArgumentException("invalid stretch of rest: " + r + " (use start:end, in s)");
            }
            double a;
            double b;
            try {
                a = Double.parseDouble(ab[0].strip().replace(',', '.'));
                b = Double.parseDouble(ab[1].strip().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("invalid stretch of rest: " + r + " (use start:end, in s)");
            }
            int from = (int) Math.round(a * fs);
            int to = (int) Math.round(b * fs);
            if (!(a >= 0 && b > a) || to > signal.length) {
                throw new IllegalArgumentException(String.format(Locale.ROOT,
                        "the stretch of rest %s is outside the recording, which has %.3f s", r, signal.length / fs));
            }
            out.add(Arrays.copyOfRange(signal, from, to));
        }
        return out;
    }
}
