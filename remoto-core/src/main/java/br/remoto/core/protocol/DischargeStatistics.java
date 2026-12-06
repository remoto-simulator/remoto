package br.remoto.core.protocol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The discharge statistics of each unit of a spike output in a window: mean discharge rate, the
 * coefficient of variation of the interspike intervals (ISI CV) and their CV₂. They are the
 * quantities by which simulated and recorded motor units are compared, each unit a point, and the
 * ones the measures of a batch ({@link Measure}) and the result screen summarise across units.
 *
 * <p><b>The intervals of a unit.</b> The spikes of the unit in {@code (from, to]}, in time order;
 * an interval is the time between two consecutive ones. An interval longer than {@code maxIsiMs} is
 * a pause, not an interval: it is left out, and so is every pair of intervals it would join. That is
 * what keeps the statistics inside the stretches where the unit fires steadily (the plateau of a
 * contraction, each burst of a cyclic command) without anyone marking those stretches by hand.
 * Without a limit ({@code Double.POSITIVE_INFINITY}) every interval in the window counts.
 *
 * <p><b>What is computed</b>, from the intervals that count:
 * <ul>
 *   <li>mean rate: 1000 / mean interval, in Hz;</li>
 *   <li>ISI CV: standard deviation (n − 1) / mean;</li>
 *   <li>CV₂ (Holt et al., 1996): the mean of 2·|ISIₙ₊₁ − ISIₙ| / (ISIₙ₊₁ + ISIₙ) over the pairs of
 *       intervals that are consecutive in the train. It compares each interval only with the next
 *       one, so a slow drift of the rate, which inflates the CV, hardly moves it; for a renewal
 *       process at a constant rate it estimates the same irregularity (1 for a Poisson train).</li>
 * </ul>
 * All three are plain numbers, not percentages.
 *
 * <p><b>A unit is measured</b> when it has at least {@link #MIN_INTERVALS} intervals that count;
 * with fewer, its three quantities are NaN, and the summaries across units leave it out. Its CV₂
 * needs a pair of consecutive intervals besides, and is NaN without one.
 *
 * <p>The rule of the pause, the minimum of three intervals and the median across units as the
 * summary of CV₂ are the ones of the analysis published with MyoGen (Sîmpetru et al., 2026; the
 * scripts of its Fig. 9 take a pause to be an interval above 300 ms), so that the two simulators are
 * read on the same scale. The code is written from those definitions.
 */
public final class DischargeStatistics {

    /** The fewest intervals for a unit to be measured. */
    public static final int MIN_INTERVALS = 3;

    private DischargeStatistics() {
    }

    /** One of the three quantities of a unit. */
    public enum Quantity {
        /** Mean discharge rate, in Hz. */
        RATE,
        /** Coefficient of variation of the interspike intervals. */
        ISI_CV,
        /** CV₂ of the interspike intervals. */
        CV2;

        /** The quantity of a unit; NaN when the unit is not measured. */
        public double of(Unit u) {
            return switch (this) {
                case RATE -> u.rateHz();
                case ISI_CV -> u.isiCv();
                case CV2 -> u.cv2();
            };
        }
    }

    /**
     * The statistics of one unit.
     *
     * @param unit      index of the unit in the output
     * @param spikes    spikes in the window
     * @param intervals intervals that count (not longer than the limit)
     * @param rateHz    mean rate; NaN when the unit is not measured
     * @param isiMeanMs mean interval; NaN when the unit is not measured
     * @param isiSdMs   standard deviation of the intervals; NaN when the unit is not measured
     * @param isiCv     ISI CV; NaN when the unit is not measured
     * @param pairs     pairs of consecutive intervals that count
     * @param cv2       CV₂; NaN when the unit is not measured or has no pair
     */
    public record Unit(int unit, int spikes, int intervals, double rateHz, double isiMeanMs, double isiSdMs,
                       double isiCv, int pairs, double cv2) {

        /** Whether the unit has enough intervals for its rate and its ISI CV. */
        public boolean measured() {
            return intervals >= MIN_INTERVALS;
        }
    }

    /**
     * The statistics of every unit with a spike in the window, in the order of the unit index.
     *
     * @param units    the unit of each spike
     * @param timeMs   the time of each spike (ms), in any order
     * @param from     start of the window (ms), exclusive
     * @param to       end of the window (ms), inclusive
     * @param maxIsiMs the longest interval that counts (ms); {@code Double.POSITIVE_INFINITY} for no limit
     */
    public static List<Unit> of(int[] units, double[] timeMs, double from, double to, double maxIsiMs) {
        if (!(maxIsiMs > 0)) {
            throw new IllegalArgumentException("the longest interval must be positive: " + maxIsiMs);
        }
        Map<Integer, List<Double>> trains = new TreeMap<>();
        for (int i = 0; i < timeMs.length; i++) {
            if (timeMs[i] > from && timeMs[i] <= to) {
                trains.computeIfAbsent(units[i], k -> new ArrayList<>()).add(timeMs[i]);
            }
        }
        List<Unit> result = new ArrayList<>(trains.size());
        for (Map.Entry<Integer, List<Double>> e : trains.entrySet()) {
            double[] t = e.getValue().stream().mapToDouble(Double::doubleValue).toArray();
            Arrays.sort(t);
            result.add(unit(e.getKey(), t, maxIsiMs));
        }
        return result;
    }

    private static Unit unit(int index, double[] t, double maxIsiMs) {
        int intervals = 0;
        int pairs = 0;
        double mean = 0;
        double m2 = 0;
        double cv2Sum = 0;
        // the interval before, when it counts and ends where this one begins; NaN otherwise
        double previous = Double.NaN;
        for (int i = 1; i < t.length; i++) {
            double isi = t[i] - t[i - 1];
            if (!(isi > 0) || isi > maxIsiMs) {
                previous = Double.NaN;
                continue;
            }
            intervals++;
            double delta = isi - mean;
            mean += delta / intervals;
            m2 += delta * (isi - mean);
            if (!Double.isNaN(previous)) {
                cv2Sum += 2 * Math.abs(isi - previous) / (isi + previous);
                pairs++;
            }
            previous = isi;
        }
        if (intervals < MIN_INTERVALS) {
            return new Unit(index, t.length, intervals, Double.NaN, Double.NaN, Double.NaN, Double.NaN, pairs,
                    Double.NaN);
        }
        double sd = Math.sqrt(m2 / (intervals - 1));
        return new Unit(index, t.length, intervals, 1000 / mean, mean, sd, sd / mean, pairs,
                pairs > 0 ? cv2Sum / pairs : Double.NaN);
    }

    /** The quantity of the units that have it, in the order of the units. */
    public static double[] values(List<Unit> units, Quantity quantity) {
        return units.stream().mapToDouble(quantity::of).filter(v -> !Double.isNaN(v)).toArray();
    }

    /** The median; NaN of no values. */
    public static double median(double[] values) {
        if (values.length == 0) {
            return Double.NaN;
        }
        double[] v = values.clone();
        Arrays.sort(v);
        int half = v.length / 2;
        return v.length % 2 == 1 ? v[half] : (v[half - 1] + v[half]) / 2;
    }

    /** The mean; NaN of no values. */
    public static double mean(double[] values) {
        if (values.length == 0) {
            return Double.NaN;
        }
        double mean = 0;
        for (int i = 0; i < values.length; i++) {
            mean += (values[i] - mean) / (i + 1);
        }
        return mean;
    }

    /** The standard deviation (n − 1); NaN of fewer than two values. */
    public static double sd(double[] values) {
        if (values.length < 2) {
            return Double.NaN;
        }
        double mean = 0;
        double m2 = 0;
        for (int i = 0; i < values.length; i++) {
            double delta = values[i] - mean;
            mean += delta / (i + 1);
            m2 += delta * (values[i] - mean);
        }
        return Math.sqrt(m2 / (values.length - 1));
    }
}
