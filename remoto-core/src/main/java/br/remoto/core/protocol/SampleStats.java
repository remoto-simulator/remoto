package br.remoto.core.protocol;

/**
 * The summary of the samples of one measure: the number of samples, the mean, the standard
 * deviation with {@code n - 1}, the standard error ({@code sd / sqrt(n)}) and the ends of the 95%
 * confidence interval of the mean with Student's t ({@code mean -+ t(0.975, n - 1) se}). NaN where
 * the number does not exist: everything with no sample, all but the mean with one. A NaN sample (a
 * measure with no value in that run) does not count in {@code n}.
 *
 * <p>One code for {@code sweep-summary.csv} of {@code remoto sweep --seeds} and for the summary of
 * a batch of repetitions of the web application (issue #76), so that the two give the same bytes
 * for the same runs.
 */
public record SampleStats(int n, double mean, double sd, double se, double low, double high) {

    /** The columns of a summary after the name of the measure, as {@link #cells} writes them. */
    public static final String HEADER = "measure,n,mean,sd,se,ci95_low,ci95_high";

    /** The six numbers of the summary in CSV, from {@code n} to {@code ci95_high}. */
    public String cells() {
        return n + "," + number(mean) + "," + number(sd) + "," + number(se) + "," + number(low) + "," + number(high);
    }

    /**
     * A number as {@code sweep.csv} writes it: a whole number as such, anything else with six
     * significant digits, and nothing where there is no number.
     */
    public static String number(double v) {
        if (Double.isNaN(v)) {
            return "";
        }
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v)
                : String.format(java.util.Locale.ROOT, "%.6g", v);
    }

    /** A cell of text in CSV: between quotes when it has a comma or a quote. */
    public static String csv(String text) {
        return text.contains(",") || text.contains("\"") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }

    public static SampleStats of(double[] samples) {
        int n = 0;
        double sum = 0;
        for (double x : samples) {
            if (!Double.isNaN(x)) {
                n++;
                sum += x;
            }
        }
        double nan = Double.NaN;
        if (n == 0) {
            return new SampleStats(0, nan, nan, nan, nan, nan);
        }
        double mean = sum / n;
        if (n == 1) {
            // a standard deviation of one sample is not zero, it is not there
            return new SampleStats(1, mean, nan, nan, nan, nan);
        }
        double squares = 0;
        for (double x : samples) {
            if (!Double.isNaN(x)) {
                squares += (x - mean) * (x - mean);
            }
        }
        double sd = StrictMath.sqrt(squares / (n - 1));
        double se = sd / StrictMath.sqrt(n);
        double half = StudentT.quantile(0.975, n - 1) * se;
        return new SampleStats(n, mean, sd, se, mean - half, mean + half);
    }
}
