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
 *   <li>on a series, an evoked response (an M wave, an H reflex) in the window: {@code latency}, from
 *   the stimulus to the instant the response leaves the baseline, and {@code duration}, from that
 *   instant to the first crossing of the baseline after the first peak, both in ms (see
 *   {@link #ONSET_FRACTION}); {@code amp}, from the baseline to the peak of that first phase, in the
 *   unit of the series, and {@code area}, the area of the first phase from its start to its end, in
 *   that unit times ms (issue #120). These need the window, and take a fourth argument, the instant
 *   of the stimulus in ms ({@code latency(emg-bruto-SOL,25,50,5)}); without it, the stimulus is the
 *   start of the window;</li>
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
 * @param maxIsiMs   for the unit-by-unit functions, the longest interval that counts (ms);
 *                   {@code Double.POSITIVE_INFINITY} for no limit
 * @param reference  for a coverage, the reference values of its quantity; null until
 *                   {@link #withReference} gives them
 * @param stimulusMs for {@code latency}, {@code duration}, {@code amp} and {@code area}, the instant of the
 *                   stimulus (ms);
 *                   NaN when the stimulus is the start of the window
 */
public record Measure(String name, Function function, String output, double from, double to, double maxIsiMs,
                      List<Double> reference, double stimulusMs) {

    /**
     * The fraction of the largest excursion from the baseline in the window that marks the start of
     * an evoked response. The latency of Cardoso de Oliveira et al. (2022) runs from the stimulus to
     * the moment the response leaves the baseline, and neither that study nor the clinical
     * definitions consulted give a number for "leaves"; on a series without noise any threshold above zero
     * finds the response, and this one keeps the far tails of the first potentials out of it.
     */
    public static final double ONSET_FRACTION = 0.05;

    /** How the values of the units become one number. */
    public enum Summary { MEDIAN, MEAN, SD, COVERAGE }

    /** The functions, by their name in the text. */
    public enum Function {
        P2P(false), MAX(false), MIN(false), MEAN(false), SD(false), CV(false), LATENCY(false), DURATION(false),
        AMP(false), AREA(false),
        COUNT(true), UNITS(true),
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

        /**
         * Whether the function measures an evoked response in the window: a time in ms ({@code latency},
         * {@code duration}) or the size of its first phase ({@code amp}, {@code area}).
         */
        public boolean response() {
            return this == LATENCY || this == DURATION || this == AMP || this == AREA;
        }
    }

    /** A measure with every interval counting and no reference: every function but the unit-by-unit ones needs no more. */
    public Measure(String name, Function function, String output, double from, double to) {
        this(name, function, output, from, to, Double.POSITIVE_INFINITY, null, Double.NaN);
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
        double stimulus = Double.NaN;
        if (function.response() && m.group(4) == null) {
            throw new IllegalArgumentException(function.text() + " precisa da janela da resposta: " + text
                    + " (por exemplo latency(emg-bruto-SOL,25,50,5), com o estímulo em 5 ms)");
        }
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
        if (m.group(6) != null && function.response()) {
            try {
                stimulus = Double.parseDouble(m.group(6));
            } catch (NumberFormatException e) {
                stimulus = Double.NaN;
            }
            if (!Double.isFinite(stimulus) || stimulus > from) {
                throw new IllegalArgumentException("instante do estímulo inválido em " + text
                        + " (ms, no começo da janela ou antes dele)");
            }
        } else if (m.group(6) != null) {
            if (function.quantity() == null) {
                throw new IllegalArgumentException("o quarto argumento só vale para rate, isicv e cv2 (o maior"
                        + " intervalo entre disparos) e para latency, duration, amp e area (o instante do estímulo): "
                        + text);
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
        return new Measure(name, function, m.group(3), from, to, maxIsi, null, stimulus);
    }

    /** Whether the measure is a coverage, which needs the reference values of its quantity. */
    public boolean needsReference() {
        return function.summary() == Summary.COVERAGE;
    }

    /** The same measure with the reference distribution its coverage compares the units with. */
    public Measure withReference(double[] values) {
        return new Measure(name, function, output, from, to, maxIsiMs,
                Arrays.stream(values).boxed().toList(), stimulusMs);
    }

    /** The value of the measure on a series; NaN when the window has no points. */
    public double ofSeries(double[] timeMs, double[] values) {
        if (function.response()) {
            return ofResponse(timeMs, values);
        }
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

    /**
     * The latency, the duration, the amplitude or the area of an evoked response in the window, as
     * Cardoso de Oliveira et al. (2022) measure the CMAP: the latency from the stimulus to the moment
     * the response leaves the baseline, the duration from that moment to the first crossing of the
     * baseline after the first peak. The baseline is the mean of the series before the stimulus
     * (without a point there, the first point of the window); the response leaves it where its
     * distance from the baseline first reaches {@link #ONSET_FRACTION} of the largest distance in the
     * window, and both instants are interpolated linearly between the points on either side.
     *
     * <p>The amplitude and the area are those of the reports and of the criteria of conduction block
     * (issue #120): from the baseline to the peak of the first phase, and the area between the first
     * phase and the baseline from its start to its end (trapezoids between the points, the two
     * interpolated instants included). Both are sizes, whatever the sign of the phase: the electrodes
     * decide whether the first phase of a CMAP goes up or down, and on the EMG of ReMoto it goes down,
     * the negative phase of the clinical montage, with the active electrode over the motor point.
     *
     * <p>NaN when there is no response (the series does not leave the baseline in the window), when
     * the series is already away from the baseline at the start of the window (the response began
     * before it), and, for all but the latency, when the first phase does not come back to the
     * baseline inside the window.
     */
    private double ofResponse(double[] timeMs, double[] values) {
        double stimulus = Double.isNaN(stimulusMs) ? from : stimulusMs;
        double sum = 0;
        int before = 0;
        int first = -1;
        int last = -1;
        for (int i = 0; i < timeMs.length; i++) {
            if (timeMs[i] < stimulus) {
                sum += values[i];
                before++;
            }
            if (timeMs[i] >= from && timeMs[i] <= to) {
                if (first < 0) {
                    first = i;
                }
                last = i;
            }
        }
        if (first < 0) {
            return Double.NaN;
        }
        double baseline = before > 0 ? sum / before : values[first];
        double largest = 0;
        for (int i = first; i <= last; i++) {
            largest = Math.max(largest, Math.abs(values[i] - baseline));
        }
        double threshold = ONSET_FRACTION * largest;
        if (!(largest > 0) || Math.abs(values[first] - baseline) >= threshold) {
            return Double.NaN;
        }
        int up = first + 1;
        while (Math.abs(values[up] - baseline) < threshold) {
            up++;
        }
        double below = Math.abs(values[up - 1] - baseline);
        double above = Math.abs(values[up] - baseline);
        double onset = timeMs[up - 1] + (threshold - below) / (above - below) * (timeMs[up] - timeMs[up - 1]);
        if (function == Function.LATENCY) {
            return onset - stimulus;
        }
        double sign = Math.signum(values[up] - baseline);
        // the distance at the onset is the threshold, as interpolated
        double peak = above;
        double area = (threshold + above) / 2 * (timeMs[up] - onset);
        for (int j = up + 1; j <= last; j++) {
            double now = sign * (values[j] - baseline);
            double then = sign * (values[j - 1] - baseline);
            if (now <= 0) {
                double end = timeMs[j - 1] + then / (then - now) * (timeMs[j] - timeMs[j - 1]);
                area += then / 2 * (end - timeMs[j - 1]);
                return switch (function) {
                    case DURATION -> end - onset;
                    case AMP -> peak;
                    case AREA -> area;
                    default -> throw new IllegalStateException(function + " não é de uma resposta");
                };
            }
            peak = Math.max(peak, now);
            area += (then + now) / 2 * (timeMs[j] - timeMs[j - 1]);
        }
        return Double.NaN;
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
