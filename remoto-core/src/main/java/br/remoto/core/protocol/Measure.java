package br.remoto.core.protocol;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One measure of each simulation of a batch protocol, written as text:
 * {@code [name=]function(output[, from, to])}, with the window in ms (without a window, the whole
 * simulation).
 * <ul>
 *   <li>on a series (force, EMG, angle...): {@code p2p} (peak to peak), {@code max}, {@code min},
 *   {@code mean}, {@code sd} (standard deviation) and {@code cv} (standard deviation / mean);</li>
 *   <li>on a spike train: {@code count} (spikes) and {@code units} (units that fired).</li>
 * </ul>
 * For example, {@code M=p2p(emg-SOL,7,25)} is the M wave of a pulse at 5 ms.
 */
public record Measure(String name, Function function, String output, double from, double to) {

    /** The functions, by their name in the text. */
    public enum Function {
        P2P(false), MAX(false), MIN(false), MEAN(false), SD(false), CV(false), COUNT(true), UNITS(true);

        private final boolean spikes;

        Function(boolean spikes) {
            this.spikes = spikes;
        }

        /** Whether the function applies to a spike train (and not to a series). */
        public boolean spikes() {
            return spikes;
        }
    }

    private static final Pattern TEXT = Pattern.compile(
            "\\s*(?:([^=()\\s]+)\\s*=\\s*)?(\\w+)\\(\\s*([^,()\\s]+)\\s*(?:,\\s*([^,()\\s]+)\\s*,\\s*([^,()\\s]+)\\s*)?\\)\\s*");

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
            throw new IllegalArgumentException("função desconhecida: " + m.group(2)
                    + " (há p2p, max, min, mean, sd, cv, count, units)");
        }
        double from = Double.NEGATIVE_INFINITY;
        double to = Double.POSITIVE_INFINITY;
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
        String name = m.group(1) != null ? m.group(1) : text.trim();
        return new Measure(name, function, m.group(3), from, to);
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
}
