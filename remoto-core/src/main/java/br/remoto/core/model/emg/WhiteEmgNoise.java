package br.remoto.core.model.emg;

import java.util.random.RandomGenerator;

/**
 * The white noise of the filtered EMG: uniform, of zero mean, with a mean absolute value equal to the
 * mean of |EMG| times the ratio {@code noiseEMG} of the scenario, which is what the ratio means in
 * Cisi (2007).
 *
 * <p>Before the engine {@code wno1} (issue #241) the noise was drawn from 0 to that value, as in the
 * original program. Its mean, half of the value, was a constant level that the band-pass filter removed,
 * and a quarter of the noise asked for was left.
 */
public final class WhiteEmgNoise {

    private WhiteEmgNoise() {
    }

    /** The mean absolute value of the noise of {@code emg}, in its unit; 0 with no samples. */
    public static double level(double[] emg, double ratio) {
        double sum = 0;
        for (double v : emg) {
            sum += Math.abs(v);
        }
        return emg.length == 0 ? 0 : sum / emg.length * ratio;
    }

    /** One sample, uniform from −2 to 2 times {@code level}. Takes one draw. */
    public static double next(double level, RandomGenerator random) {
        return 2 * level * (2 * random.nextDouble() - 1);
    }

    /** Whether a run of this engine version has the noise of zero mean; a run without a version counts as a new one. */
    public static boolean zeroMean(String engineVersion) {
        return engineVersion == null || engineVersion.contains("-wno1");
    }

    /** One sample of the noise of the engines before {@code wno1}, from 0 to {@code level}, to draw a run of then as it was. */
    public static double nextBeforeWno1(double level, RandomGenerator random) {
        return level * random.nextDouble();
    }
}
