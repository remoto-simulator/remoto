package br.remoto.cli;

import br.remoto.core.protocol.Measure;
import br.remoto.core.protocol.Sweep;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * The files of a sweep with repetitions ({@code remoto sweep --seeds N}): {@code sweep.csv} with
 * the seed of each run, and {@code sweep-summary.csv} with, per value and per measure, the number
 * of runs, the mean, the standard deviation, the standard error and the 95% confidence interval of
 * the mean.
 *
 * <p>Why it exists (issue #50): one run of a scenario with a random input is one sample. In the
 * stretch-reflex scenario the seed alone moves the mean force of the soleus by several percent,
 * far more than the error of the default integration step (MODEL-NOTES.md, section 2.2, with the
 * conditions of each number), and a table with one run per value did not show it.
 *
 * <p>Each value is summarized as an independent sample. The draws of a run come from one
 * sequential generator, so the same seed at two values gives the same draws only when the change
 * of value leaves the number and the order of the draws alone; a change of step, or of anything
 * that changes the spikes of a generator that draws in closed loop (the afferents), does not. A
 * paired analysis stays out until it is measured where pairing holds.
 *
 * <p>The numbers are written as {@link Sweep#writeCsv} writes them: a whole number as such,
 * anything else with six significant digits, and an empty cell where there is no number. A measure
 * that has no value in a run (an empty cell of {@code sweep.csv}) does not count in its {@code n}.
 */
final class SweepSummary {

    /** The name of the summary, beside {@code sweep.csv}. */
    static final String FILE = "sweep-summary.csv";

    /** The columns of the summary after the parameter. */
    static final String HEADER = "measure,n,mean,sd,se,ci95_low,ci95_high";

    private SweepSummary() {
    }

    /**
     * The summary of the samples of one measure at one value: the mean, the standard deviation
     * with {@code n - 1}, the standard error ({@code sd / sqrt(n)}) and the ends of the 95%
     * confidence interval of the mean with Student's t ({@code mean -+ t(0.975, n - 1) se}). NaN
     * where the number does not exist: everything with no sample, all but the mean with one.
     */
    record Stats(int n, double mean, double sd, double se, double low, double high) {

        static Stats of(double[] samples) {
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
                return new Stats(0, nan, nan, nan, nan, nan);
            }
            double mean = sum / n;
            if (n == 1) {
                // a standard deviation of one sample is not zero, it is not there
                return new Stats(1, mean, nan, nan, nan, nan);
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
            return new Stats(n, mean, sd, se, mean - half, mean + half);
        }
    }

    /**
     * {@code sweep.csv} of a sweep with repetitions: the parameter, the seed and the measures, one
     * row per run in the order they ran (the seeds of the first value, then those of the next).
     */
    static void writeRuns(Sweep sweep, List<Sweep.Row> rows, List<Long> seeds, Appendable out) throws IOException {
        out.append(csv(sweep.parameter().spec())).append(",seed");
        for (Measure m : sweep.measures()) {
            out.append(',').append(csv(m.name()));
        }
        out.append('\n');
        for (int i = 0; i < rows.size(); i++) {
            Sweep.Row row = rows.get(i);
            out.append(number(row.value())).append(',').append(Long.toString(seeds.get(i)));
            for (double v : row.measures()) {
                out.append(',').append(number(v));
            }
            out.append('\n');
        }
    }

    /**
     * {@code sweep-summary.csv}: one row per value and measure, the values in the order they ran
     * and the measures in the order they were given. {@code rows} holds {@code repetitions}
     * consecutive runs of each value, as {@link #writeRuns} writes them.
     */
    static void writeSummary(Sweep sweep, List<Sweep.Row> rows, int repetitions, Appendable out) throws IOException {
        if (repetitions < 1 || rows.size() % repetitions != 0) {
            throw new IllegalArgumentException(rows.size() + " runs are not groups of " + repetitions);
        }
        out.append(csv(sweep.parameter().spec())).append(',').append(HEADER).append('\n');
        List<Measure> measures = sweep.measures();
        for (int first = 0; first < rows.size(); first += repetitions) {
            double value = rows.get(first).value();
            for (int k = 0; k < measures.size(); k++) {
                double[] samples = new double[repetitions];
                for (int r = 0; r < repetitions; r++) {
                    samples[r] = rows.get(first + r).measures()[k];
                }
                Stats s = Stats.of(samples);
                out.append(number(value)).append(',').append(csv(measures.get(k).name())).append(',')
                        .append(Integer.toString(s.n())).append(',').append(number(s.mean())).append(',')
                        .append(number(s.sd())).append(',').append(number(s.se())).append(',')
                        .append(number(s.low())).append(',').append(number(s.high())).append('\n');
            }
        }
    }

    /** A number as {@code sweep.csv} writes it ({@code Sweep.number}). */
    static String number(double v) {
        if (Double.isNaN(v)) {
            return "";
        }
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : String.format(Locale.ROOT, "%.6g", v);
    }

    /** A cell of text as {@code sweep.csv} writes it ({@code Sweep.csv}). */
    static String csv(String text) {
        return text.contains(",") || text.contains("\"") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
    }
}
