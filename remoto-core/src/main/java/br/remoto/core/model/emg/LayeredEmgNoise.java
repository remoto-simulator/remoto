package br.remoto.core.model.emg;

import br.remoto.core.model.signal.Fft;

import java.util.random.RandomGenerator;

/**
 * A layered model of the noise of an EMG recording, the option to the white noise of the original
 * result screen (issue #21). The white noise is uniform, scaled by the mean of |EMG|, so it grows
 * with the contraction and disappears at rest; a recording does the opposite, because its noise
 * comes from the electrodes, the amplifier and the room, and is there with the muscle silent. The
 * three layers here are all independent of the signal, and add to it:
 *
 * <ol>
 *   <li><b>Broadband floor</b>: Gaussian noise with power spectral density proportional to
 *       {@code f^slope} (0 is white, −1 is pink), seen through the AC coupling of the amplifier, a
 *       first-order high-pass at {@code acCouplingHz}, and band-limited at {@code floorUpToHz}, the
 *       upper edge of the recording. Shaped in the frequency domain, then scaled so that its RMS
 *       over the run is {@code floorUv} exactly.</li>
 *   <li><b>Mains interference</b>: the fundamental at {@code mainsHz} (60 Hz in Brazil, 50 Hz in
 *       most of the world) and its harmonics up to the third, harmonic k with 1/k of the amplitude
 *       of the fundamental, each with a random phase. The carrier is not stationary: its frequency
 *       wanders (Ornstein–Uhlenbeck, standard deviation 0.05 Hz, correlation time 2 s) and its
 *       amplitude is modulated (depth 0.2, Ornstein–Uhlenbeck with correlation time 0.5 s), as the
 *       coupling of the cables to the room changes. {@code mainsUv} is the RMS of the process.</li>
 *   <li><b>Baseline drift</b>: a slow wander with spectral density proportional to 1/f^1.75 between
 *       0.05 and 1 Hz, the electrode-skin interface, posture, sweat. It is a sum of 32 sinusoids
 *       with log-spaced frequencies and random phases, so it does not depend on the length of the
 *       run: a run shorter than the slowest period shows part of a cycle, as a short recording
 *       does. {@code driftUv} is the RMS of the process, and a short run can show less; it is the
 *       drift left in the recording after the AC coupling, which is why the coupling does not
 *       filter it again.</li>
 * </ol>
 *
 * <p>The levels can be absolute or relative to the simulated EMG. The amplitude of the EMG of a
 * run depends on the MUAP model, and it is not that of a given electrode: in the public scenarios its
 * RMS goes from about 2 to about 25 µV. So the screen sets, by default, a signal-to-noise ratio: with
 * {@code snrDb}, {@link Profile#atSignal} scales the three levels together, so that the floor is
 * that many decibels below the RMS of the EMG and the other two keep their proportion to it.
 * Without it (NaN), the levels are used as they are, which is what a calibration from a real
 * recording gives.
 *
 * <p>The noise does not filter the simulated EMG: the AC coupling shapes the floor, and the band
 * of the whole recording is the filter of the result screen, applied to EMG and noise together.
 * With the default band of the screen, 50 to 1000 Hz, the drift is removed and the floor below
 * 50 Hz too; it takes the unfiltered EMG, or a lower cut, to see them.
 *
 * <p>The fixed constants (harmonics and their 1/k amplitudes, the modulation of the mains, the
 * exponent and band of the drift) and the defaults of {@link Profile#DEFAULT} are choices of this
 * implementation, written in the guide; the levels of a given setup come from a rest recording,
 * with {@link EmgNoiseCalibration}. The layers follow the noise model of the MyoGen simulator
 * (colored floor, AC coupling, non-stationary mains, baseline drift, calibration from rest), whose
 * code was not used here.
 *
 * <p>Every random draw comes from the generators given, and every transcendental function from
 * {@link StrictMath}: the noise is the same bit for bit on every architecture for the same seed.
 */
public final class LayeredEmgNoise {

    /** Harmonics of the mains, the fundamental included; harmonic k has 1/k of its amplitude. */
    static final int MAINS_HARMONICS = 3;
    static final double MAINS_AM_DEPTH = 0.2;
    static final double MAINS_AM_TAU_S = 0.5;
    static final double MAINS_FM_SD_HZ = 0.05;
    static final double MAINS_FM_TAU_S = 2.0;
    static final double DRIFT_ALPHA = 1.75;
    static final double DRIFT_LOW_HZ = 0.05;
    static final double DRIFT_HIGH_HZ = 1.0;
    static final int DRIFT_COMPONENTS = 32;

    private static final double TWO_PI = 2 * Math.PI;

    private LayeredEmgNoise() {
    }

    /**
     * The levels and the shape of the noise. Levels in µV RMS; a level of zero turns its layer off.
     *
     * @param floorUv      RMS of the broadband floor
     * @param slope        exponent of the power spectral density of the floor: 0 white, −1 pink
     * @param acCouplingHz cut-off of the AC coupling, a first-order high-pass; 0 for none
     * @param floorUpToHz  upper edge of the floor (the band of the recording); above half the
     *                     sampling rate it is half the sampling rate
     * @param mainsUv      RMS of the mains interference
     * @param mainsHz      frequency of the mains
     * @param driftUv      RMS of the baseline drift
     * @param snrDb        signal-to-noise ratio of the floor to the RMS of the EMG, in dB, which scales
     *                     the three levels together ({@link #atSignal}); NaN for absolute levels
     */
    public record Profile(double floorUv, double slope, double acCouplingHz, double floorUpToHz,
                          double mainsUv, double mainsHz, double driftUv, double snrDb) {

        /**
         * Orders of magnitude for surface EMG with a good amplifier, for a first look; they are not
         * measurements. 60 Hz is the mains in Brazil. The floor 20 dB below the EMG, the others in
         * proportion: a clean recording, in which the EMG stands out.
         */
        public static final Profile DEFAULT = new Profile(5, -0.5, 10, 1000, 2, 60, 20, 20);

        public Profile {
            String bad = invalid(floorUv, slope, acCouplingHz, floorUpToHz, mainsUv, mainsHz, driftUv, snrDb);
            if (bad != null) {
                throw new IllegalArgumentException("layered EMG noise: " + bad + " out of range");
            }
        }

        /**
         * The name of the first component out of range, or null if all are valid: levels finite and
         * not negative, slope between −3 and 3, AC coupling finite and not negative, upper edge and
         * mains frequency finite and positive, the signal-to-noise ratio NaN or between −40 and 100
         * dB, and then a floor above zero, which the ratio scales.
         */
        public static String invalid(double floorUv, double slope, double acCouplingHz, double floorUpToHz,
                                     double mainsUv, double mainsHz, double driftUv, double snrDb) {
            if (!(Double.isFinite(floorUv) && floorUv >= 0)) {
                return "floorUv";
            }
            if (!(Double.isFinite(slope) && slope >= -3 && slope <= 3)) {
                return "slope";
            }
            if (!(Double.isFinite(acCouplingHz) && acCouplingHz >= 0)) {
                return "acCouplingHz";
            }
            if (!(Double.isFinite(floorUpToHz) && floorUpToHz > 0)) {
                return "floorUpToHz";
            }
            if (!(Double.isFinite(mainsUv) && mainsUv >= 0)) {
                return "mainsUv";
            }
            if (!(Double.isFinite(mainsHz) && mainsHz > 0)) {
                return "mainsHz";
            }
            if (!(Double.isFinite(driftUv) && driftUv >= 0)) {
                return "driftUv";
            }
            if (!Double.isNaN(snrDb) && !(snrDb >= -40 && snrDb <= 100)) {
                return "snrDb";
            }
            if (!Double.isNaN(snrDb) && floorUv == 0) {
                return "floorUv";
            }
            return null;
        }

        /** Whether the levels are relative to the EMG ({@link #snrDb} given). */
        public boolean relative() {
            return !Double.isNaN(snrDb);
        }

        /**
         * The absolute levels for an EMG of RMS {@code signalRmsUv}: with {@link #snrDb}, the three
         * levels times the same factor, the floor at {@code signalRmsUv / 10^(snrDb / 20)}; without
         * it, this profile. An EMG of RMS zero gives no noise.
         */
        public Profile atSignal(double signalRmsUv) {
            if (!relative()) {
                return this;
            }
            double k = signalRmsUv / StrictMath.pow(10, snrDb / 20) / floorUv;
            return new Profile(floorUv * k, slope, acCouplingHz, floorUpToHz, mainsUv * k, mainsHz, driftUv * k,
                    Double.NaN);
        }
    }

    /**
     * The noise of a run, in mV, the unit of the EMG series. The levels must be absolute: a relative
     * profile goes through {@link Profile#atSignal} first.
     *
     * @param n      number of samples
     * @param stepMs sampling step, in ms
     * @param floor  generator of the floor
     * @param mains  generator of the mains interference
     * @param drift  generator of the drift
     */
    public static double[] generateMv(Profile p, int n, double stepMs, RandomGenerator floor,
                                      RandomGenerator mains, RandomGenerator drift) {
        if (!(stepMs > 0)) {
            throw new IllegalArgumentException("step must be positive: " + stepMs);
        }
        if (p.relative()) {
            throw new IllegalArgumentException("a relative profile needs the RMS of the EMG: use atSignal first");
        }
        double dt = stepMs * 1e-3;
        double[] a = floor(p.floorUv(), p.slope(), p.acCouplingHz(), p.floorUpToHz(), n, dt, floor);
        double[] b = mains(p.mainsUv(), p.mainsHz(), n, dt, mains);
        double[] c = drift(p.driftUv(), n, dt, drift);
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            out[i] = (a[i] + b[i] + c[i]) * 1e-3;
        }
        return out;
    }

    /** The broadband floor, in µV. */
    static double[] floor(double rmsUv, double slope, double acHz, double upToHz, int n, double dt,
                          RandomGenerator rng) {
        double[] out = new double[n];
        if (rmsUv == 0 || n < 2) {
            return out;
        }
        int m = Fft.size(n);
        double[] re = new double[m];
        double[] im = new double[m];
        Gaussian g = new Gaussian(rng);
        for (int i = 0; i < m; i++) {
            re[i] = g.next();
        }
        Fft.transform(re, im);
        double fs = 1 / dt;
        double top = Math.min(upToHz, fs / 2);
        for (int k = 0; k <= m / 2; k++) {
            double f = k * fs / m;
            double gain = k == 0 || f > top ? 0 : StrictMath.pow(f, slope / 2) * highPass(f, acHz);
            re[k] *= gain;
            im[k] *= gain;
            if (k != 0 && k != m / 2) {
                re[m - k] *= gain;
                im[m - k] *= gain;
            }
        }
        Fft.inverse(re, im);
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += re[i] * re[i];
        }
        double rms = Math.sqrt(sum / n);
        if (rms == 0) {
            return out;
        }
        double scale = rmsUv / rms;
        for (int i = 0; i < n; i++) {
            out[i] = re[i] * scale;
        }
        return out;
    }

    /** Magnitude of a first-order high-pass at {@code fc}; 1 when there is none. */
    static double highPass(double f, double fc) {
        if (fc <= 0) {
            return 1;
        }
        double r = f / fc;
        return r / Math.sqrt(1 + r * r);
    }

    /** The mains interference, in µV. Harmonics at or above half the sampling rate are left out. */
    static double[] mains(double rmsUv, double f0, int n, double dt, RandomGenerator rng) {
        double[] out = new double[n];
        double nyquist = 0.5 / dt;
        int harmonics = 0;
        double sumSq = 0;
        for (int k = 1; k <= MAINS_HARMONICS && k * f0 < nyquist; k++) {
            harmonics = k;
            sumSq += 1.0 / (k * k);
        }
        if (rmsUv == 0 || n == 0 || harmonics == 0) {
            return out;
        }
        // RMS of sum_k (A/k) sin(.) with the envelope 1 + m u, u of unit variance:
        // A sqrt((1 + m^2) sumSq / 2)
        double a1 = rmsUv * Math.sqrt(2 / ((1 + MAINS_AM_DEPTH * MAINS_AM_DEPTH) * sumSq));
        double[] cosT = new double[harmonics + 1];
        double[] sinT = new double[harmonics + 1];
        for (int k = 1; k <= harmonics; k++) {
            double theta = TWO_PI * rng.nextDouble();
            cosT[k] = StrictMath.cos(theta);
            sinT[k] = StrictMath.sin(theta);
        }
        double phase = TWO_PI * rng.nextDouble();
        Gaussian g = new Gaussian(rng);
        double am = g.next();
        double fm = MAINS_FM_SD_HZ * g.next();
        double aAm = StrictMath.exp(-dt / MAINS_AM_TAU_S);
        double bAm = Math.sqrt(1 - aAm * aAm);
        double aFm = StrictMath.exp(-dt / MAINS_FM_TAU_S);
        double bFm = Math.sqrt(1 - aFm * aFm) * MAINS_FM_SD_HZ;
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                am = aAm * am + bAm * g.next();
                fm = aFm * fm + bFm * g.next();
                phase += TWO_PI * (f0 + fm) * dt;
                if (phase >= TWO_PI) {
                    phase -= TWO_PI;
                }
            }
            double s1 = StrictMath.sin(phase);
            double c1 = StrictMath.cos(phase);
            double sk = s1;
            double ck = c1;
            double sum = 0;
            for (int k = 1; k <= harmonics; k++) {
                if (k > 1) {
                    double s = sk * c1 + ck * s1;
                    ck = ck * c1 - sk * s1;
                    sk = s;
                }
                // sin(k phase + theta_k)
                sum += (sk * cosT[k] + ck * sinT[k]) / k;
            }
            out[i] = a1 * Math.max(0, 1 + MAINS_AM_DEPTH * am) * sum;
        }
        return out;
    }

    /** The baseline drift, in µV. */
    static double[] drift(double rmsUv, int n, double dt, RandomGenerator rng) {
        double[] out = new double[n];
        if (rmsUv == 0 || n == 0) {
            return out;
        }
        int count = DRIFT_COMPONENTS;
        double ratio = StrictMath.pow(DRIFT_HIGH_HZ / DRIFT_LOW_HZ, 1.0 / count);
        double[] amp = new double[count];
        double[] cos = new double[count];
        double[] sin = new double[count];
        double[] cosStep = new double[count];
        double[] sinStep = new double[count];
        double variance = 0;
        for (int k = 0; k < count; k++) {
            double lo = DRIFT_LOW_HZ * StrictMath.pow(ratio, k);
            double hi = lo * ratio;
            // a random place in the band, so that the components are not harmonics of each other
            double f = lo * StrictMath.pow(ratio, rng.nextDouble());
            // a sinusoid of amplitude a carries a^2 / 2 of power: the density times the band
            double power = StrictMath.pow(f, -DRIFT_ALPHA) * (hi - lo);
            amp[k] = Math.sqrt(2 * power);
            variance += power;
            double theta = TWO_PI * rng.nextDouble();
            cos[k] = StrictMath.cos(theta);
            sin[k] = StrictMath.sin(theta);
            double w = TWO_PI * f * dt;
            cosStep[k] = StrictMath.cos(w);
            sinStep[k] = StrictMath.sin(w);
        }
        double scale = rmsUv / Math.sqrt(variance);
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (int k = 0; k < count; k++) {
                sum += amp[k] * sin[k];
                // advance the phasor by one step: multiplications and sums only, so the same on every
                // architecture, and the rounding drifts by about 1e-16 per step
                double s = sin[k] * cosStep[k] + cos[k] * sinStep[k];
                cos[k] = cos[k] * cosStep[k] - sin[k] * sinStep[k];
                sin[k] = s;
            }
            out[i] = scale * sum;
        }
        return out;
    }

    /** Standard Gaussian draws by Box–Muller with {@link StrictMath}, two per pair of uniforms. */
    static final class Gaussian {
        private final RandomGenerator rng;
        private double spare;
        private boolean hasSpare;

        Gaussian(RandomGenerator rng) {
            this.rng = rng;
        }

        double next() {
            if (hasSpare) {
                hasSpare = false;
                return spare;
            }
            double u1;
            do {
                u1 = rng.nextDouble();
            } while (u1 == 0);
            double u2 = rng.nextDouble();
            double r = Math.sqrt(-2 * StrictMath.log(u1));
            double a = TWO_PI * u2;
            spare = r * StrictMath.sin(a);
            hasSpare = true;
            return r * StrictMath.cos(a);
        }
    }
}
