package br.remoto.core.model.emg;

import br.remoto.core.model.signal.Fft;

import java.util.List;

/**
 * The levels of the {@link LayeredEmgNoise} of a setup, measured on rest segments of a real
 * recording: stretches where the muscle is silent, so that what is left is the noise. Each segment
 * gives band powers, and the segments are averaged by their number of samples:
 *
 * <ul>
 *   <li><b>drift</b>: the power between 0 and 1 Hz, from the periodogram with a rectangular window
 *       (the mean of each segment removed first);</li>
 *   <li><b>mains</b>: for each of the three first harmonics, the power within a few hertz of the
 *       line, from the periodogram with a Hann window, minus the floor under the line, estimated on
 *       its two flanks; the frequency, if not given, is the one of 50 and 60 Hz with more excess;</li>
 *   <li><b>floor</b>: the power of the Hann periodogram from just above the drift band to the upper
 *       edge of the recording, minus the excess of the mains lines;</li>
 *   <li><b>slope</b>: the least-squares slope of log power against log frequency, over 24
 *       log-spaced groups between 20 Hz (or four times the AC coupling) and 70 % of the upper edge,
 *       with the mains lines left out and the response of the AC coupling divided out.</li>
 * </ul>
 *
 * <p>The AC coupling is not estimated: a rest recording shows it only below a few tens of hertz,
 * where the drift is. It is given, and it sets where the slope fit starts. The modulation of the
 * mains, the exponent of the drift and the heavy tails of real noise are not estimated either; the
 * layered model has them fixed or does not have them. Whatever is below 2 Hz counts as drift: a
 * floor with a steep slope and no AC coupling (a pink floor has a third of its power below 2 Hz)
 * comes out with less floor and more drift than it has.
 */
public final class EmgNoiseCalibration {

    /** The shortest rest segment accepted, in seconds. */
    public static final double MIN_SECONDS = 1.0;

    static final int SLOPE_GROUPS = 24;
    static final double FLANK_HZ = 5;

    private EmgNoiseCalibration() {
    }

    /**
     * @param profile       the levels and shape, ready for the result screen
     * @param segments      number of rest segments used
     * @param seconds       total length of the segments
     * @param mainsDetected whether the mains frequency was detected (false: it was given)
     * @param floorFromHz   lower edge of the band where the floor was measured (the longest segment)
     * @param slopeFromHz   lower edge of the slope fit
     * @param slopeToHz     upper edge of the slope fit
     * @param slopeFitted   false when the band was too narrow for a fit; the slope is then the default
     */
    public record Result(LayeredEmgNoise.Profile profile, int segments, double seconds, boolean mainsDetected,
                         double floorFromHz, double slopeFromHz, double slopeToHz, boolean slopeFitted) {
    }

    /** {@link #fromRest(List, double, double, double, double)} with one segment. */
    public static Result fromRest(double[] restUv, double fsHz, double mainsHz, double upToHz, double acCouplingHz) {
        return fromRest(List.of(restUv), fsHz, mainsHz, upToHz, acCouplingHz);
    }

    /**
     * @param segmentsUv   rest segments, in µV, each at least {@link #MIN_SECONDS} long
     * @param fsHz         sampling rate of the recording
     * @param mainsHz      mains frequency; NaN to detect between 50 and 60 Hz
     * @param upToHz       upper edge of the recording (its low-pass); NaN for half the sampling rate
     * @param acCouplingHz AC coupling of the amplifier, copied to the profile; 0 for none
     */
    public static Result fromRest(List<double[]> segmentsUv, double fsHz, double mainsHz, double upToHz,
                                  double acCouplingHz) {
        if (!(Double.isFinite(fsHz) && fsHz > 0)) {
            throw new IllegalArgumentException("the sampling rate must be positive: " + fsHz);
        }
        if (!(Double.isFinite(acCouplingHz) && acCouplingHz >= 0)) {
            throw new IllegalArgumentException("the AC coupling must be zero or positive: " + acCouplingHz);
        }
        if (!Double.isNaN(mainsHz) && !(Double.isFinite(mainsHz) && mainsHz > 0)) {
            throw new IllegalArgumentException("the mains frequency must be positive: " + mainsHz);
        }
        if (segmentsUv.isEmpty()) {
            throw new IllegalArgumentException("no rest segment");
        }
        double nyquist = fsHz / 2;
        double top = Double.isNaN(upToHz) ? nyquist : Math.min(upToHz, nyquist);
        if (!(top > 0)) {
            throw new IllegalArgumentException("the upper edge must be positive: " + upToHz);
        }
        Segment[] segments = new Segment[segmentsUv.size()];
        long samples = 0;
        for (int s = 0; s < segments.length; s++) {
            segments[s] = new Segment(segmentsUv.get(s), fsHz, s);
            samples += segments[s].n;
        }

        boolean detected = Double.isNaN(mainsHz);
        double f0 = mainsHz;
        if (detected) {
            double e50 = 0;
            double e60 = 0;
            for (Segment seg : segments) {
                e50 += seg.n * seg.lineExcess(50);
                e60 += seg.n * seg.lineExcess(60);
            }
            f0 = e60 >= e50 ? 60 : 50;
        }

        double drift = 0;
        double mains = 0;
        double floor = 0;
        double floorFrom = 0;
        for (Segment seg : segments) {
            double segDrift = 0;
            for (int k = 1; k * seg.df <= LayeredEmgNoise.DRIFT_HIGH_HZ && k < seg.rect.length; k++) {
                segDrift += seg.rect[k];
            }
            double from = LayeredEmgNoise.DRIFT_HIGH_HZ + Math.max(1, 6 / seg.seconds);
            floorFrom = Math.max(floorFrom, from);
            double segFloor = 0;
            for (int k = 0; k < seg.hann.length; k++) {
                double f = k * seg.df;
                if (f > from && f <= top) {
                    segFloor += seg.hann[k];
                }
            }
            double segMains = 0;
            double segMainsInFloor = 0;
            for (int h = 1; h <= LayeredEmgNoise.MAINS_HARMONICS; h++) {
                double line = h * f0;
                if (line + seg.lineWidth + FLANK_HZ >= nyquist) {
                    break;
                }
                double excess = Math.max(0, seg.lineExcess(line));
                segMains += excess;
                if (line > from && line <= top) {
                    segMainsInFloor += excess;
                }
            }
            drift += seg.n * segDrift;
            mains += seg.n * segMains;
            floor += seg.n * Math.max(0, segFloor - segMainsInFloor);
        }
        drift /= samples;
        mains /= samples;
        floor /= samples;

        double fitFrom = Math.max(20, 4 * acCouplingHz);
        double fitTo = 0.7 * top;
        double slope = LayeredEmgNoise.Profile.DEFAULT.slope();
        boolean fitted = false;
        if (fitTo >= 2 * fitFrom) {
            double[] sum = new double[SLOPE_GROUPS];
            int[] count = new int[SLOPE_GROUPS];
            double ratio = StrictMath.log(fitTo / fitFrom) / SLOPE_GROUPS;
            for (Segment seg : segments) {
                for (int k = 1; k < seg.hann.length; k++) {
                    double f = k * seg.df;
                    if (f < fitFrom || f >= fitTo || nearLine(f, f0, seg.lineWidth + 1)) {
                        continue;
                    }
                    int g = Math.min(SLOPE_GROUPS - 1, (int) (StrictMath.log(f / fitFrom) / ratio));
                    // the AC coupling is known, so its response comes out of the fit
                    double h = LayeredEmgNoise.highPass(f, acCouplingHz);
                    sum[g] += seg.hann[k] / (h * h);
                    count[g]++;
                }
            }
            double sx = 0;
            double sy = 0;
            double sxx = 0;
            double sxy = 0;
            int points = 0;
            for (int g = 0; g < SLOPE_GROUPS; g++) {
                if (count[g] == 0 || sum[g] <= 0) {
                    continue;
                }
                double x = StrictMath.log10(fitFrom) + (g + 0.5) * ratio / StrictMath.log(10);
                double y = StrictMath.log10(sum[g] / count[g]);
                sx += x;
                sy += y;
                sxx += x * x;
                sxy += x * y;
                points++;
            }
            double den = points * sxx - sx * sx;
            if (points >= 5 && den > 0) {
                slope = Math.max(-3, Math.min(3, (points * sxy - sx * sy) / den));
                fitted = true;
            }
        }
        LayeredEmgNoise.Profile profile = new LayeredEmgNoise.Profile(Math.sqrt(floor), slope, acCouplingHz, top,
                Math.sqrt(mains), f0, Math.sqrt(drift), Double.NaN);
        return new Result(profile, segments.length, samples / fsHz, detected, floorFrom, fitFrom, fitTo, fitted);
    }

    /** Within {@code halfWidth} of a harmonic of the mains. */
    private static boolean nearLine(double f, double f0, double halfWidth) {
        double h = Math.max(1, Math.rint(f / f0));
        return Math.abs(f - h * f0) <= halfWidth;
    }

    /** The one-sided periodograms of one segment, each summing to the mean square of the segment. */
    private static final class Segment {
        final int n;
        final double seconds;
        final double df;
        final double lineWidth;
        final double[] rect;
        final double[] hann;

        Segment(double[] x, double fsHz, int index) {
            n = x.length;
            seconds = n / fsHz;
            if (seconds < MIN_SECONDS) {
                throw new IllegalArgumentException(String.format(java.util.Locale.ROOT,
                        "rest segment %d has %.3f s; it takes at least %.1f s", index + 1, seconds, MIN_SECONDS));
            }
            double mean = 0;
            for (int i = 0; i < n; i++) {
                if (!Double.isFinite(x[i])) {
                    throw new IllegalArgumentException("rest segment " + (index + 1) + ": sample " + i
                            + " is not a number");
                }
                mean += x[i];
            }
            mean /= n;
            int m = Fft.size(n);
            df = fsHz / m;
            // a Hann line spreads over two bins of 1/T on each side
            lineWidth = Math.max(1.5, 4 / seconds);
            double[] centered = new double[n];
            double[] window = new double[n];
            for (int i = 0; i < n; i++) {
                centered[i] = x[i] - mean;
                window[i] = n == 1 ? 1 : 0.5 - 0.5 * StrictMath.cos(2 * Math.PI * i / (n - 1));
            }
            rect = oneSided(centered, null, m);
            hann = oneSided(centered, window, m);
        }

        /** Power within {@link #lineWidth} of {@code f}, minus the floor of its flanks under it. */
        double lineExcess(double f) {
            double in = 0;
            int inCount = 0;
            double flank = 0;
            int flankCount = 0;
            for (int k = 0; k < hann.length; k++) {
                double d = Math.abs(k * df - f);
                if (d <= lineWidth) {
                    in += hann[k];
                    inCount++;
                } else if (d <= lineWidth + FLANK_HZ) {
                    flank += hann[k];
                    flankCount++;
                }
            }
            return flankCount == 0 ? in : in - flank / flankCount * inCount;
        }

        private static double[] oneSided(double[] x, double[] window, int m) {
            double[] re = new double[m];
            double[] im = new double[m];
            double norm = 0;
            for (int i = 0; i < x.length; i++) {
                double w = window == null ? 1 : window[i];
                re[i] = x[i] * w;
                norm += w * w;
            }
            Fft.transform(re, im);
            double[] p = new double[m / 2 + 1];
            for (int k = 0; k <= m / 2; k++) {
                double v = (re[k] * re[k] + im[k] * im[k]) / (m * norm);
                p[k] = k == 0 || k == m / 2 ? v : 2 * v;
            }
            return p;
        }
    }
}
