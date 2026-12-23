package br.remoto.core.protocol;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * The coherence between the cumulative spike trains (CSTs) of two groups of motor units, averaged
 * over a frequency band: the {@code coherence} measure of a batch (issue #153). It is the definition
 * of {@code cumulative_coherence} of pyremoto with its defaults, the one of section 26.2 of
 * MODEL-NOTES.md, after Negro, Yavuz and Farina (2016):
 * <ul>
 *   <li>a unit is active when it fires in the window; each draw splits the active units of one set
 *   at random into two groups of {@code units} each, with no unit in both (half of the active ones
 *   by default), or takes {@code units} of each of two sets (by default as many as the smaller set
 *   has active);</li>
 *   <li>the CST of a group counts the spikes of its units in bins of 1 ms from the start of the
 *   window, the window holding the whole bins that fit in it;</li>
 *   <li>the coherence is Welch's estimate in windows of 1 s without overlap, each with its mean
 *   removed and multiplied by a (symmetric) Hann taper;</li>
 *   <li>it is averaged over {@link #DRAWS} pairs of groups, and then over the frequencies of the
 *   band, both ends included, in steps of 1 Hz.</li>
 * </ul>
 *
 * <p><b>The draws.</b> The groups come from {@link Random} with the seed {@link #SEED}, whose
 * sequence its specification fixes, so the same train gives the same number on any machine. They
 * are not those of NumPy: where every draw gives the same pair of groups (two units in one set, or
 * all the units of two sets) the value is that of pyremoto to the rounding, and elsewhere the two
 * differ by what the mean over 100 draws leaves.
 *
 * <p><b>How it is computed.</b> The spectrum of a CST with its mean removed is the sum of the
 * spectra of its units, each with its own mean removed, so each unit is transformed once, at the
 * frequencies of the band alone, and a draw only adds.
 */
final class CumulativeCoherence {

    /** Pairs of groups drawn. */
    static final int DRAWS = 100;

    /** Seed of the draws of the groups: the {@code seed} of {@code cumulative_coherence} by default. */
    static final long SEED = 1;

    /** Bins of 1 ms in a window of the estimate: 1 s, hence a step of 1 Hz. */
    static final int WINDOW = 1000;

    /** The highest frequency of the estimate (Hz): half of the sampling rate of the bins. */
    static final int MAX_HZ = WINDOW / 2;

    private CumulativeCoherence() {
    }

    /** How many windows of 1 s fit in the whole bins from {@code from} to {@code to} (ms). */
    static int segments(double from, double to) {
        return (int) (bins(from, to) / WINDOW);
    }

    private static long bins(double from, double to) {
        return (long) Math.floor(to - from + 1e-9);
    }

    /**
     * The mean coherence in the band between two groups of the units of one set.
     *
     * @param units how many units each group has; 0 for half of the active ones
     * @return NaN when the set has fewer than two groups of {@code units} active units
     */
    static double within(int[] unit, double[] timeMs, double from, double to, double lowHz, double highHz,
                         int units) {
        Band band = new Band(from, to, lowHz, highHz);
        List<double[]> active = band.spectra(unit, timeMs);
        int most = active.size() / 2;
        int each = units == 0 ? most : units;
        if (each < 1 || each > most) {
            return Double.NaN;
        }
        Random random = new Random(SEED);
        int[] order = indices(active.size());
        return band.mean(() -> {
            draw(order, 2 * each, random);
            return new double[][] {band.sum(active, order, 0, each), band.sum(active, order, each, 2 * each)};
        });
    }

    /**
     * The mean coherence in the band between a group of units of one set and a group of another.
     *
     * @param units how many units each group has; 0 for as many as the smaller set has active
     * @return NaN when one of the sets has fewer than {@code units} active units
     */
    static double between(int[] unit, double[] timeMs, int[] otherUnit, double[] otherTimeMs, double from, double to,
                          double lowHz, double highHz, int units) {
        Band band = new Band(from, to, lowHz, highHz);
        List<double[]> first = band.spectra(unit, timeMs);
        List<double[]> second = band.spectra(otherUnit, otherTimeMs);
        int most = Math.min(first.size(), second.size());
        int each = units == 0 ? most : units;
        if (each < 1 || each > most) {
            return Double.NaN;
        }
        Random random = new Random(SEED);
        int[] a = indices(first.size());
        int[] b = indices(second.size());
        return band.mean(() -> {
            draw(a, each, random);
            draw(b, each, random);
            return new double[][] {band.sum(first, a, 0, each), band.sum(second, b, 0, each)};
        });
    }

    private static int[] indices(int n) {
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        return order;
    }

    /** Puts in the first {@code k} places of {@code order} a random sample without repetition (Fisher-Yates). */
    private static void draw(int[] order, int k, Random random) {
        for (int i = 0; i < k; i++) {
            int j = i + random.nextInt(order.length - i);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
    }

    /** The two groups of one draw, each as its spectra: one per window and frequency. */
    private interface Draw {
        double[][] next();
    }

    /** The window of the measure and the frequencies of its band. */
    private static final class Band {

        private final double from;
        private final long bins;
        private final int segments;
        private final int low;
        private final int frequencies;
        /** {@code exp(-2πi·k/WINDOW)}, by k. */
        private final double[] cos = new double[WINDOW];
        private final double[] sin = new double[WINDOW];
        private final double[] taper = new double[WINDOW];
        /** The spectrum of the taper at the frequencies of the band, real and imaginary parts together. */
        private final double[] taperSpectrum;

        Band(double from, double to, double lowHz, double highHz) {
            this.from = from;
            this.segments = segments(from, to);
            this.bins = bins(from, to);
            this.low = (int) Math.ceil(lowHz);
            this.frequencies = (int) Math.floor(Math.min(highHz, MAX_HZ)) - low + 1;
            if (segments < 2 || frequencies < 1) {
                throw new IllegalArgumentException("coherence: no estimate for this window or band");
            }
            for (int k = 0; k < WINDOW; k++) {
                cos[k] = StrictMath.cos(2 * Math.PI * k / WINDOW);
                sin[k] = -StrictMath.sin(2 * Math.PI * k / WINDOW);
                taper[k] = 0.5 - 0.5 * StrictMath.cos(2 * Math.PI * k / (WINDOW - 1));
            }
            taperSpectrum = new double[2 * frequencies];
            for (int k = 0; k < WINDOW; k++) {
                add(taperSpectrum, 0, k);
            }
        }

        /** Adds to the spectrum that starts at {@code at} a count in the bin {@code k} of its window. */
        private void add(double[] spectrum, int at, int k) {
            for (int f = 0; f < frequencies; f++) {
                int turn = (int) ((long) k * (low + f) % WINDOW);
                spectrum[at + 2 * f] += taper[k] * cos[turn];
                spectrum[at + 2 * f + 1] += taper[k] * sin[turn];
            }
        }

        /**
         * The spectra of each active unit, window by window and, in each, frequency by frequency, with
         * the mean of the window removed. A unit that fires only after the last whole window is active,
         * as in pyremoto, and its spectra are zero.
         */
        List<double[]> spectra(int[] unit, double[] timeMs) {
            long whole = (long) segments * WINDOW;
            Map<Integer, double[]> byUnit = new TreeMap<>();
            Map<Integer, int[]> counts = new TreeMap<>();
            for (int i = 0; i < timeMs.length; i++) {
                long k = (long) Math.floor(timeMs[i] - from + 1e-9);
                if (timeMs[i] < from || k < 0 || k >= bins) {
                    continue;
                }
                double[] spectrum = byUnit.computeIfAbsent(unit[i], u -> new double[segments * 2 * frequencies]);
                if (k < whole) {
                    int segment = (int) (k / WINDOW);
                    add(spectrum, segment * 2 * frequencies, (int) (k % WINDOW));
                    counts.computeIfAbsent(unit[i], u -> new int[segments])[segment]++;
                }
            }
            counts.forEach((u, count) -> {
                double[] spectrum = byUnit.get(u);
                for (int s = 0; s < segments; s++) {
                    double mean = (double) count[s] / WINDOW;
                    for (int f = 0; f < 2 * frequencies; f++) {
                        spectrum[s * 2 * frequencies + f] -= mean * taperSpectrum[f];
                    }
                }
            });
            return new ArrayList<>(byUnit.values());
        }

        /** The spectra of the CST of a group: the sum of those of its units. */
        double[] sum(List<double[]> units, int[] order, int start, int end) {
            double[] sum = new double[segments * 2 * frequencies];
            for (int i = start; i < end; i++) {
                double[] one = units.get(order[i]);
                for (int k = 0; k < sum.length; k++) {
                    sum[k] += one[k];
                }
            }
            return sum;
        }

        /**
         * The mean over the band of the coherence averaged over the draws. A frequency where a group has
         * no power in some draw has no coherence and is left out; NaN when none has.
         */
        double mean(Draw draw) {
            double[] total = new double[frequencies];
            for (int d = 0; d < DRAWS; d++) {
                double[][] groups = draw.next();
                for (int f = 0; f < frequencies; f++) {
                    double aa = 0;
                    double bb = 0;
                    double re = 0;
                    double im = 0;
                    for (int s = 0; s < segments; s++) {
                        int at = (s * frequencies + f) * 2;
                        double aRe = groups[0][at];
                        double aIm = groups[0][at + 1];
                        double bRe = groups[1][at];
                        double bIm = groups[1][at + 1];
                        aa += aRe * aRe + aIm * aIm;
                        bb += bRe * bRe + bIm * bIm;
                        re += aRe * bRe + aIm * bIm;
                        im += aIm * bRe - aRe * bIm;
                    }
                    double power = aa * bb;
                    total[f] += power > 0 ? Math.min(1, (re * re + im * im) / power) : Double.NaN;
                }
            }
            double sum = 0;
            int n = 0;
            for (double t : total) {
                if (!Double.isNaN(t)) {
                    sum += t / DRAWS;
                    n++;
                }
            }
            return n == 0 ? Double.NaN : sum / n;
        }
    }
}
