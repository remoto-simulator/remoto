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
        description = "Mede o ruído de um registro real de EMG em trechos de repouso e dá os níveis do ruído em "
                + "camadas da tela de resultados.")
final class EmgNoiseCommand implements Callable<Integer> {

    @Spec
    CommandSpec spec;

    @Parameters(index = "0", description = "arquivo de texto ou CSV com o registro, uma amostra por linha; "
            + "linhas que não são números (cabeçalho, comentários com #) são puladas")
    Path file;

    @Option(names = "--fs", required = true, description = "frequência de amostragem do registro (Hz)")
    double fs;

    @Option(names = "--column", description = "coluna do sinal, contada a partir de 1 (padrão: a última)")
    Integer column;

    @Option(names = "--unit", defaultValue = "uV", description = "unidade do sinal no arquivo: uV, mV ou V "
            + "(padrão: uV)")
    String unit;

    @Option(names = "--rest", description = "trecho de repouso, em segundos, como início:fim, de pelo menos 1 s; "
            + "repita a opção para vários trechos (padrão: o registro inteiro)")
    List<String> rest;

    @Option(names = "--mains", description = "frequência da rede, em Hz (padrão: detectada entre 50 e 60)")
    Double mains;

    @Option(names = "--up-to", description = "limite superior da banda do registro, o passa-baixas do "
            + "amplificador, em Hz (padrão: metade da amostragem)")
    Double upTo;

    @Option(names = "--ac-coupling", defaultValue = "10", description = "acoplamento AC do amplificador, em Hz; "
            + "não é estimado do registro (padrão: 10)")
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
            err.println("erro: não foi possível ler " + file + ": " + e.getMessage());
            return 2;
        } catch (IllegalArgumentException e) {
            err.println("erro: " + e.getMessage());
            return 2;
        }
    }

    private void report(PrintWriter out, EmgNoiseCalibration.Result r) {
        LayeredEmgNoise.Profile p = r.profile();
        out.printf(Locale.ROOT, "Registro: %s, %s Hz, %d trecho(s) de repouso, %.1f s%n", file.getFileName(),
                n(fs), r.segments(), r.seconds());
        out.printf(Locale.ROOT, "  piso               %s µV RMS (de %s Hz a %s Hz, sem as linhas da rede)%n",
                n(p.floorUv()), n(r.floorFromHz()), n(p.floorUpToHz()));
        out.printf(Locale.ROOT, "  inclinação         %s%s%n", n(p.slope()), r.slopeFitted()
                ? " (ajustada de " + n(r.slopeFromHz()) + " a " + n(r.slopeToHz()) + " Hz)"
                : " (banda estreita demais para ajustar: o padrão)");
        out.printf(Locale.ROOT, "  acoplamento AC     %s Hz (dado, não estimado)%n", n(p.acCouplingHz()));
        out.printf(Locale.ROOT, "  piso até           %s Hz%n", n(p.floorUpToHz()));
        out.printf(Locale.ROOT, "  rede elétrica      %s µV RMS a %s Hz (%s)%n", n(p.mainsUv()), n(p.mainsHz()),
                r.mainsDetected() ? "frequência detectada" : "frequência dada");
        out.printf(Locale.ROOT, "  deriva             %s µV RMS (abaixo de 1 Hz)%n", n(p.driftUv()));
        out.println();
        out.println("Na tela de resultados: EMG, Ruído do EMG, Modelo Em camadas, com o campo SNR vazio e estes "
                + "valores.");
        // the EMG is a graphic of a muscle: without type=biomechanical the API looked for it among
        // the neural graphics and answered 404 (issue #73, G29)
        out.println("Pela API (/api/runs/{id}/view?...; troque SOL pelo músculo):");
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
            default -> throw new IllegalArgumentException("unidade desconhecida: " + unit + " (use uV, mV ou V)");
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
                throw new IllegalArgumentException("a coluna é contada a partir de 1: " + column);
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
            throw new IllegalArgumentException("nenhuma amostra em " + file);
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
                throw new IllegalArgumentException("trecho de repouso inválido: " + r + " (use início:fim, em s)");
            }
            double a;
            double b;
            try {
                a = Double.parseDouble(ab[0].strip().replace(',', '.'));
                b = Double.parseDouble(ab[1].strip().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("trecho de repouso inválido: " + r + " (use início:fim, em s)");
            }
            int from = (int) Math.round(a * fs);
            int to = (int) Math.round(b * fs);
            if (!(a >= 0 && b > a) || to > signal.length) {
                throw new IllegalArgumentException(String.format(Locale.ROOT,
                        "trecho de repouso %s fora do registro, que tem %.3f s", r, signal.length / fs));
            }
            out.add(Arrays.copyOfRange(signal, from, to));
        }
        return out;
    }
}
