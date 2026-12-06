package br.remoto.core.protocol;

import br.remoto.core.protocol.DischargeStatistics.Quantity;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One measure of each simulation of a batch protocol, written as text:
 * {@code [name=]function(output[, from, to])}, with the window in ms (without a window, the whole
 * simulation).
 * <ul>
 *   <li>on a series (force, EMG, angle...): {@code p2p} (peak to peak), {@code max}, {@code min},
 *   {@code mean}, {@code sd} (standard deviation) and {@code cv} (standard deviation / mean);</li>
 *   <li>on a spike train: {@code count} (spikes) and {@code units} (units that fired);</li>
 *   <li>on a spike train, unit by unit ({@link DischargeStatistics}): {@code rate} (mean discharge
 *   rate, Hz), {@code isicv} (ISI CV) and {@code cv2} (ISI CV₂). Each unit gives one value and the
 *   measure summarises them: the name alone is the <b>median</b> across units, {@code _mean} and
 *   {@code _sd} are the mean and the standard deviation across units ({@code rate_mean},
 *   {@code rate_sd}...), and {@code _coverage} is the {@link GeometricCoverage} of a reference
 *   distribution of that quantity by the simulated units, in %. These take a fourth argument, after
 *   the window: the longest interval that counts, in ms ({@code cv2(disparos-SOL,2000,5000,300)});
 *   without it, every interval of the window counts.</li>
 * </ul>
 * For example, {@code M=p2p(emg-SOL,7,25)} is the M wave of a pulse at 5 ms.
 *
 * @param maxIsiMs  for the unit-by-unit functions, the longest interval that counts (ms);
 *                  {@code Double.POSITIVE_INFINITY} for no limit
 * @param reference for a coverage, the reference values of its quantity; null until
 *                  {@link #withReference} gives them
 */
public record Measure(String name, Function function, String output, double from, double to, double maxIsiMs,
                      List<Double> reference) {

    /** How the values of the units become one number. */
    public enum Summary { MEDIAN, MEAN, SD, COVERAGE }

    /** The functions, by their name in the text. */
    public enum Function {
        P2P(false), MAX(false), MIN(false), MEAN(false), SD(false), CV(false), COUNT(true), UNITS(true),
        RATE(Quantity.RATE, Summary.MEDIAN), RATE_MEAN(Quantity.RATE, Summary.MEAN),
        RATE_SD(Quantity.RATE, Summary.SD), RATE_COVERAGE(Quantity.RATE, Summary.COVERAGE),
        ISICV(Quantity.ISI_CV, Summary.MEDIAN), ISICV_MEAN(Quantity.ISI_CV, Summary.MEAN),
        ISICV_SD(Quantity.ISI_CV, Summary.SD), ISICV_COVERAGE(Quantity.ISI_CV, Summary.COVERAGE),
        CV2(Quantity.CV2, Summary.MEDIAN), CV2_MEAN(Quantity.CV2, Summary.MEAN),
        CV2_SD(Quantity.CV2, Summary.SD), CV2_COVERAGE(Quantity.CV2, Summary.COVERAGE);

        private final boolean spikes;
        private final Quantity quantity;
        private final Summary summary;

        Function(boolean spikes) {
            this.spikes = spikes;
            this.quantity = null;
            this.summary = null;
        }

        Function(Quantity quantity, Summary summary) {
            this.spikes = true;
            this.quantity = quantity;
            this.summary = summary;
        }

        /** Whether the function applies to a spike train (and not to a series). */
        public boolean spikes() {
            return spikes;
        }

        /** The quantity of each unit the function summarises; null when it is not unit by unit. */
        public Quantity quantity() {
            return quantity;
        }

        /** How the function summarises the units; null when it is not unit by unit. */
        public Summary summary() {
            return summary;
        }

        /** The name in the text of a measure. */
        public String text() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** A measure with every interval counting and no reference: every function but the unit-by-unit ones needs no more. */
    public Measure(String name, Function function, String output, double from, double to) {
        this(name, function, output, from, to, Double.POSITIVE_INFINITY, null);
    }

    public Measure {
        reference = reference == null ? null : List.copyOf(reference);
    }

    private static final Pattern TEXT = Pattern.compile(
            "\\s*(?:([^=()\\s]+)\\s*=\\s*)?(\\w+)\\(\\s*([^,()\\s]+)\\s*"
                    + "(?:,\\s*([^,()\\s]+)\\s*,\\s*([^,()\\s]+)\\s*(?:,\\s*([^,()\\s]+)\\s*)?)?\\)\\s*");

    /** @throws IllegalArgumentException when the text is not a measure */
    public static Measure parse(String text) {
        Matcher m = TEXT.matcher(text == null ? "" : text);
        if (!m.matches()) {
            throw new IllegalArgumentException("medida inválida: " + text + " (use nome=função(saída,de,até),"
                    + " por exemplo M=p2p(emg-SOL,7,25))");
        }
        Function function;
        try {
            function = Function.valueOf(m.group(2).toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("função desconhecida: " + m.group(2) + " (há "
                    + Arrays.stream(Function.values()).map(Function::text).collect(Collectors.joining(", ")) + ")");
        }
        double from = Double.NEGATIVE_INFINITY;
        double to = Double.POSITIVE_INFINITY;
        double maxIsi = Double.POSITIVE_INFINITY;
        if (m.group(4) != null) {
            try {
                from = Double.parseDouble(m.group(4));
                to = Double.parseDouble(m.group(5));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("janela inválida em " + text);
            }
            if (to < from) {
                throw new IllegalArgumentException("janela ao contrário em " + text);
            }
        }
        if (m.group(6) != null) {
            if (function.quantity() == null) {
                throw new IllegalArgumentException("o quarto argumento, o maior intervalo entre disparos, só vale"
                        + " para rate, isicv e cv2: " + text);
            }
            try {
                maxIsi = Double.parseDouble(m.group(6));
            } catch (NumberFormatException e) {
                maxIsi = Double.NaN;
            }
            if (!(maxIsi > 0)) {
                throw new IllegalArgumentException("maior intervalo entre disparos inválido em " + text
                        + " (ms, maior que zero)");
            }
        }
        String name = m.group(1) != null ? m.group(1) : text.trim();
        return new Measure(name, function, m.group(3), from, to, maxIsi, null);
    }

    /** Whether the measure is a coverage, which needs the reference values of its quantity. */
    public boolean needsReference() {
        return function.summary() == Summary.COVERAGE;
    }

    /** The same measure with the reference distribution its coverage compares the units with. */
    public Measure withReference(double[] values) {
        return new Measure(name, function, output, from, to, maxIsiMs,
                Arrays.stream(values).boxed().toList());
    }

    /** The value of the measure on a series; NaN when the window has no points. */
    public double ofSeries(double[] timeMs, double[] values) {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        // Mean and variance by Welford: the closed form (sum2 - n*mean²)/(n-1) subtracts two large
        // and nearly equal numbers on a long series around a high value (a force of 1000 N with a
        // small fluctuation, for example), and could come out negative, which the Math.max(0, ...)
        // of before hid. Here the running sum is that of the deviations, which are small, and the
        // result does not depend on the magnitude of the signal.
        double mean = 0;
        double m2 = 0;
        int n = 0;
        for (int i = 0; i < timeMs.length; i++) {
            if (timeMs[i] >= from && timeMs[i] <= to) {
                double v = values[i];
                min = Math.min(min, v);
                max = Math.max(max, v);
                n++;
                double delta = v - mean;
                mean += delta / n;
                m2 += delta * (v - mean);
            }
        }
        if (n == 0) {
            return Double.NaN;
        }
        double sd = n > 1 ? Math.sqrt(m2 / (n - 1)) : 0;
        return switch (function) {
            case P2P -> max - min;
            case MAX -> max;
            case MIN -> min;
            case MEAN -> mean;
            case SD -> sd;
            case CV -> sd / mean;
            default -> throw new IllegalStateException(function + " é de disparos");
        };
    }

    /** The value of the measure on a spike train (the spikes in (from, to]). */
    public double ofSpikes(int[] units, double[] timeMs) {
        if (function.quantity() != null) {
            return ofUnits(units, timeMs);
        }
        int count = 0;
        Set<Integer> fired = new HashSet<>();
        for (int i = 0; i < timeMs.length; i++) {
            if (timeMs[i] > from && timeMs[i] <= to) {
                count++;
                fired.add(units[i]);
            }
        }
        return switch (function) {
            case COUNT -> count;
            case UNITS -> fired.size();
            default -> throw new IllegalStateException(function + " é de séries");
        };
    }

    /**
     * The summary across units of a unit-by-unit quantity. NaN when no unit is measured (or fewer
     * than two, for the standard deviation and the coverage): the quantity does not exist there,
     * and a zero would read as a measurement.
     */
    private double ofUnits(int[] units, double[] timeMs) {
        double[] values = DischargeStatistics.values(
                DischargeStatistics.of(units, timeMs, from, to, maxIsiMs), function.quantity());
        return switch (function.summary()) {
            case MEDIAN -> DischargeStatistics.median(values);
            case MEAN -> DischargeStatistics.mean(values);
            case SD -> DischargeStatistics.sd(values);
            case COVERAGE -> {
                if (reference == null) {
                    throw new IllegalStateException("a medida " + name + " precisa da distribuição de referência");
                }
                yield GeometricCoverage.percent(reference.stream().mapToDouble(Double::doubleValue).toArray(), values);
            }
        };
    }
}
