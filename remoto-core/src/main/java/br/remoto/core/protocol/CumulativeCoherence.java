package br.remoto.core.protocol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * The coherence between the cumulative spike trains (CSTs) of two groups of motor units, as
 * {@code cumulative_coherence} of pyremoto computes it and section 26.2 of {@code MODEL-NOTES.md}
 * defines it (issue #153).
 *
 * <p>Within one set of units, each draw splits the active units at random into two groups of
 * {@code units} each, with no unit in both (by default, half of the active units, rounded down);
 * with a second set (another nucleus), each draw takes {@code units} from each set (by default as
 * many as the smaller set has active). A unit is active when it fires in the window. The CST of a
 * group counts the spikes of its units in bins of 1 ms from the start of the window, which holds the
 * whole bins that fit in it. The coherence is Welch's estimate in windows of 1 s without overlap,
 * each with its mean removed and multiplied by a Hann taper (the symmetric one of NumPy), and it is
 * averaged over {@value #DRAWS} pairs of groups; the measure is its mean over the frequencies of the
 * estimate (every 1 Hz) from {@code low} to {@code high}, both included. The draws come from
 * {@link Random} with the seed {@value #SEED}, so the same spikes always give the same number; they
 * are not the draws of NumPy, so the number of pyremoto differs from this one by the spread of a
 * mean over {@value #DRAWS} draws, except where every draw gives the same groups (two sets, each
 * taken whole).
 *
 * <p>{@link #kept} picks the units that a decomposition of the surface EMG would keep, as section
 * 26.3 picks those of ReMoto: 4 to 35 spikes/s over the window and a CoV of the intervals (those
 * below 250 ms, more than five of them) below 0.4.
 */
public final class CumulativeCoherence {

    /** The bins of a CST, per second. */
    public static final double SAMPLING_HZ = 1000.0;
    /** The window of each estimate, ms: 1 s, as Negro, Yavuz and Farina (2016). */
    public static final double WINDOW_MS = 1000.0;
    /** The pairs of groups the coherence is averaged over. */
    public static final int DRAWS = 100;
    /** The seed of the draws. */
    public static final long SEED = 1;
    /** The rates a decomposition keeps, spikes/s over the window (section 26.3). */
    public static final double KEPT_LOWEST_HZ = 4.0;
    public static final double KEPT_HIGHEST_HZ = 35.0;
    /** The CoV of the intervals a decomposition keeps (below it), over the intervals below {@link #KEPT_LONGEST_ISI_MS}. */
    public static final double KEPT_COV = 0.4;
    public static final double KEPT_LONGEST_ISI_MS = 250.0;
    /** The intervals a unit needs, at least, for its CoV to count. */
    public static final int KEPT_INTERVALS = 6;

    private CumulativeCoherence() {
    }

    /** The shortest window the measure takes, ms: two windows of the estimate. */
    public static double shortestWindowMs() {
        return 2 * WINDOW_MS;
    }

    /**
     * The trains of a spike output, one per unit, in the order of the units: the times (ms) of each,
     * in the order they come.
     */
    public static List<double[]> trains(int[] units, double[] timeMs) {
        Map<Integer, List<Double>> byUnit = new TreeMap<>();
        for (int i = 0; i < units.length; i++) {
            byUnit.computeIfAbsent(units[i], u -> new ArrayList<>()).add(timeMs[i]);
        }
        List<double[]> out = new ArrayList<>(byUnit.size());
        for (List<Double> t : byUnit.values()) {
            out.add(t.stream().mapToDouble(Double::doubleValue).toArray());
        }
        return out;
    }

    /**
     * The trains, of those given, of the units that a decomposition would keep in the window
     * [{@code fromMs}, {@code toMs}): see the class.
     */
    public static List<double[]> kept(List<double[]> trains, double fromMs, double toMs) {
        List<double[]> out = new ArrayList<>();
        for (double[] train : trains) {
            double[] t = Arrays.stream(train).filter(v -> v >= fromMs && v < toMs).sorted().toArray();
            double rate = 1000.0 * t.length / (toMs - fromMs);
            if (rate < KEPT_LOWEST_HZ || rate > KEPT_HIGHEST_HZ) {
                continue;
            }
            double sum = 0;
            int n = 0;
            for (int i = 1; i < t.length; i++) {
                double isi = t[i] - t[i - 1];
                if (isi < KEPT_LONGEST_ISI_MS) {
                    sum += isi;
                    n++;
                }
            }
            if (n < KEPT_INTERVALS) {
                continue;
            }
            double mean = sum / n;
            double squares = 0;
            for (int i = 1; i < t.length; i++) {
                double isi = t[i] - t[i - 1];
                if (isi < KEPT_LONGEST_ISI_MS) {
                    squares += (isi - mean) * (isi - mean);
                }
            }
            if (Math.sqrt(squares / n) / mean < KEPT_COV) {
                out.add(train);
            }
        }
        return out;
    }

    /**
     * The mean coherence from {@code lowHz} to {@code highHz} between the CSTs of two groups: of
     * {@code first} alone, or of {@code first} and {@code second} when that is not null. NaN when the
     * coherence does not exist here: too few active units for the groups asked, or no frequency of the
     * estimate in the band with a value.
     *
     * @param units the units of each group; 0 for the default (see the class)
     * @throws IllegalArgumentException when the window holds fewer than two windows of the estimate
     */
    public static double mean(List<double[]> first, List<double[]> second, double fromMs, double toMs,
                              double lowHz, double highHz, int units) {
        int bins = (int) Math.floor((toMs - fromMs) * SAMPLING_HZ / 1000.0 + 1e-9);
        int n = (int) Math.round(WINDOW_MS * SAMPLING_HZ / 1000.0);
        int segments = bins >= n ? (bins - n) / n + 1 : 0;
        if (segments < 2) {
            throw new IllegalArgumentException("a janela de " + (toMs - fromMs) + " ms tem " + segments
                    + " janela(s) de " + WINDOW_MS + " ms; a coerência precisa de pelo menos 2");
        }
        int[] band = band(n, lowHz, highHz);
        if (band.length == 0) {
            return Double.NaN;
        }
        double[] hann = new double[n];
        for (int i = 0; i < n; i++) {
            hann[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (n - 1));
        }
        // e^{-2πi f t / n} at each frequency of the band, and the transform of the taper alone, by
        // which the mean of each window comes out: the transform of (x - mean)·w is that of x·w less
        // the mean times that of w
        double[][] cos = new double[band.length][n];
        double[][] sin = new double[band.length][n];
        double[] taperRe = new double[band.length];
        double[] taperIm = new double[band.length];
        for (int f = 0; f < band.length; f++) {
            for (int i = 0; i < n; i++) {
                double angle = 2 * Math.PI * ((long) band[f] * i % n) / n;
                cos[f][i] = Math.cos(angle);
                sin[f][i] = -Math.sin(angle);
                taperRe[f] += hann[i] * cos[f][i];
                taperIm[f] += hann[i] * sin[f][i];
            }
        }
        List<double[][]> a = spectra(first, fromMs, bins, n, segments, hann, cos, sin, taperRe, taperIm);
        List<double[][]> b = second == null ? null
                : spectra(second, fromMs, bins, n, segments, hann, cos, sin, taperRe, taperIm);
        int most = b == null ? a.size() / 2 : Math.min(a.size(), b.size());
        int size = units == 0 ? most : units;
        if (most < 1 || size < 1 || size > most) {
            return Double.NaN;
        }
        Random random = new Random(SEED);
        int[] orderA = identity(a.size());
        int[] orderB = b == null ? null : identity(b.size());
        double[] total = new double[band.length];
        int width = 2 * segments;
        double[] groupA = new double[width * band.length];
        double[] groupB = new double[width * band.length];
        for (int draw = 0; draw < DRAWS; draw++) {
            Arrays.fill(groupA, 0);
            Arrays.fill(groupB, 0);
            if (b == null) {
                shuffle(orderA, orderA.length, random);
                add(groupA, a, orderA, 0, size);
                add(groupB, a, orderA, size, 2 * size);
            } else {
                shuffle(orderA, size, random);
                shuffle(orderB, size, random);
                add(groupA, a, orderA, 0, size);
                add(groupB, b, orderB, 0, size);
            }
            for (int f = 0; f < band.length; f++) {
                double saa = 0;
                double sbb = 0;
                double re = 0;
                double im = 0;
                for (int s = 0; s < segments; s++) {
                    int at = f * width + 2 * s;
                    double ar = groupA[at];
                    double ai = groupA[at + 1];
                    double br = groupB[at];
                    double bi = groupB[at + 1];
                    saa += ar * ar + ai * ai;
                    sbb += br * br + bi * bi;
                    re += ar * br + ai * bi; // a · conj(b)
                    im += ai * br - ar * bi;
                }
                saa /= segments;
                sbb /= segments;
                re /= segments;
                im /= segments;
                double c = (re * re + im * im) / (saa * sbb);
                total[f] += Double.isNaN(c) ? Double.NaN : Math.max(0, Math.min(1, c));
            }
        }
        double sum = 0;
        int counted = 0;
        for (double t : total) {
            if (!Double.isNaN(t)) {
                sum += t / DRAWS;
                counted++;
            }
        }
        return counted == 0 ? Double.NaN : sum / counted;
    }

    /** The frequencies of the estimate (whole multiples of 1 Hz) from low to high, as indices. */
    private static int[] band(int n, double lowHz, double highHz) {
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k <= n / 2; k++) {
            double f = k * SAMPLING_HZ / n;
            if (f >= lowHz && f <= highHz) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * The transform of each active unit in each window at each frequency of the band, as
     * {@code [frequency][2·window + (0 real, 1 imaginary)]}: a CST is the sum of its units, and so is
     * its transform.
     */
    private static List<double[][]> spectra(List<double[]> trains, double fromMs, int bins, int n, int segments,
                                            double[] hann, double[][] cos, double[][] sin,
                                            double[] taperRe, double[] taperIm) {
        List<double[][]> out = new ArrayList<>();
        int frequencies = cos.length;
        for (double[] train : trains) {
            Map<Integer, Integer> count = new HashMap<>();
            for (double t : train) {
                int k = (int) Math.floor((t - fromMs) * SAMPLING_HZ / 1000.0 + 1e-9);
                if (t >= fromMs && k >= 0 && k < bins) {
                    count.merge(k, 1, Integer::sum);
                }
            }
            if (count.isEmpty()) {
                continue;
            }
            double[][] x = new double[frequencies][2 * segments];
            int[] inWindow = new int[segments];
            for (Map.Entry<Integer, Integer> e : count.entrySet()) {
                int k = e.getKey();
                int s = k / n;
                if (s >= segments) {
                    continue; // a bin after the last whole window
                }
                int i = k - s * n;
                int c = e.getValue();
                inWindow[s] += c;
                for (int f = 0; f < frequencies; f++) {
                    x[f][2 * s] += c * hann[i] * cos[f][i];
                    x[f][2 * s + 1] += c * hann[i] * sin[f][i];
                }
            }
            for (int s = 0; s < segments; s++) {
                double mean = (double) inWindow[s] / n;
                for (int f = 0; f < frequencies; f++) {
                    x[f][2 * s] -= mean * taperRe[f];
                    x[f][2 * s + 1] -= mean * taperIm[f];
                }
            }
            out.add(x);
        }
        return out;
    }

    private static int[] identity(int size) {
        int[] out = new int[size];
        for (int i = 0; i < size; i++) {
            out[i] = i;
        }
        return out;
    }

    /** Puts a random choice of {@code count} of the indices, without repetition, in their first places. */
    private static void shuffle(int[] order, int count, Random random) {
        Arrays.sort(order); // each draw starts from the same order, so that it depends only on the generator
        for (int i = 0; i < count && i < order.length - 1; i++) {
            int j = i + random.nextInt(order.length - i);
            int swap = order[i];
            order[i] = order[j];
            order[j] = swap;
        }
    }

    /** Adds the transforms of the units {@code order[from]} to {@code order[to - 1]} to those of the group. */
    private static void add(double[] group, List<double[][]> spectra, int[] order, int from, int to) {
        for (int u = from; u < to; u++) {
            double[][] x = spectra.get(order[u]);
            int width = x[0].length;
            for (int f = 0; f < x.length; f++) {
                for (int i = 0; i < width; i++) {
                    group[f * width + i] += x[f][i];
                }
            }
        }
    }
}
