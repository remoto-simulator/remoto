package br.remoto.core.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The simulation reached a state where the model has no value: it stops there, and no result is
 * written (issue #198). The original went on, and every sample from that instant on was NaN.
 *
 * <p>The message goes into the manifest of the run, and the hosts show it. It starts with
 * {@link #PREFIX}, and the page of the site reads the muscle, the instant and the lengths from it
 * ({@code showFailure} in {@code app.js}), so its words change together with those of the page.
 */
public class ModelStoppedException extends RuntimeException {

    /** How the message starts, in the manifest of a run that this stopped. */
    public static final String PREFIX = "model:";

    /** @param reason what has no value, where and when, after the prefix */
    public ModelStoppedException(String reason) {
        super(PREFIX + " " + reason);
    }

    private ModelStoppedException(String message, ModelStoppedException cause) {
        super(message, cause);
    }

    /** The same stop, with what tells its run from the others of a batch in front of the message. */
    public ModelStoppedException of(String run) {
        return new ModelStoppedException(run + ": " + getMessage(), this);
    }

    /**
     * The fibers of a Hill muscle are so short that the pennation angle has no value. The width of
     * the muscle is constant, {@code l·sin α = sin α₀}, so at the length {@code sin α₀} the angle is
     * 90 degrees and under it there is none.
     *
     * @param t          the instant (ms)
     * @param lengthNorm the length of the fibers, over the optimal length
     * @param limit      the length at which the angle is 90 degrees, over the optimal length
     */
    public static ModelStoppedException pennation(String cdMuscle, double t, double lengthNorm, double limit) {
        return new ModelStoppedException("the Hill muscle " + cdMuscle + " has no pennation angle at " + number(t, 4)
                + " ms: its fibers are at " + number(lengthNorm, 6) + " of the optimal length, and under "
                + number(limit, 6) + " there is none");
    }

    /**
     * Stops the simulation when a state is NaN or infinite.
     *
     * @param state what the value is, for example "force of the tendon"
     * @param owner the muscle or the joint it belongs to
     * @param t     the instant (ms)
     */
    public static void requireFinite(double value, String state, String owner, double t) {
        if (!Double.isFinite(value)) {
            throw new ModelStoppedException("no finite value at " + number(t, 4) + " ms: " + state + ", " + owner);
        }
    }

    /**
     * Up to that many decimals and no exponent: the step puts the instants at 2912.3500000000004. The
     * lengths take six, because one step goes past the limit by about 0.00002 of the optimal length.
     */
    private static String number(double value, int decimals) {
        if (!Double.isFinite(value)) {
            return String.valueOf(value);
        }
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
