package br.remoto.core.model.muscle;

/**
 * The fatigue of a motor unit, which the original did not have (scenario settings "muscleFatigue",
 * issue #105). It is the model of Potvin and Fuglevand (2017, PLoS Comput Biol 13:e1005581), with the
 * three types of unit of ReMoto in place of a fatigability that grows along the pool:
 * <ul>
 *   <li>the unit has a capacity, the fraction of its force that is left, 1 at the start;</li>
 *   <li>at each step the capacity falls by the fatigability of the type times the activation of the
 *   unit, the saturated sum of its twitches, from 0 to 1 (their Eq 10, the fatigability times the
 *   normalized force, and Eq 14, the capacity less that loss in each interval), and never below 0;</li>
 *   <li>the force of the unit is multiplied by the capacity;</li>
 *   <li>the contraction time grows with the loss, by 0.379 times the percentage lost (their Eq 11):
 *   with half the capacity left, the time to peak of the twitch is 1.19 times that of the rested
 *   unit.</li>
 * </ul>
 * There is no recovery, as in the source: a unit that rests keeps the capacity it had.
 *
 * <p>The fatigability is the fraction of the capacity lost in one second of full activation. Burke
 * et al. (1973, J Physiol 234:723) measured the fatigue index of each type of unit of the cat
 * gastrocnemius, the force of the 120th train of 13 pulses at 40 Hz, one train a second, over that of
 * the first: below 0.25 in the FF units, above 0.75 in the FR and S units.
 */
public final class Fatigue {

    /** The percentage by which the contraction time grows for each percentage of force lost (Eq 11). */
    public static final double CONTRACTION_TIME_SLOPE = 0.379;

    /** The change of the factor of the contraction time at which the twitch is computed again. */
    static final double RETIME = 1e-3;

    private final double fatigability;
    private double capacity = 1;
    private double timing = 1;

    /**
     * @param fatigability the fraction of the capacity lost in one second of full activation (1/s),
     *     more than 0
     */
    public Fatigue(double fatigability) {
        if (!(fatigability > 0) || Double.isInfinite(fatigability)) {
            throw new IllegalArgumentException("the fatigability is a number above 0: " + fatigability);
        }
        this.fatigability = fatigability;
    }

    /** The fraction of the capacity lost in one second of full activation (1/s). */
    public double fatigability() {
        return fatigability;
    }

    /** The fraction of the force of the unit that is left, from 1 at the start down to 0. */
    public double capacity() {
        return capacity;
    }

    /**
     * Spends the capacity of one step.
     *
     * @param activation the saturated sum of the twitches of the unit in the step, from 0 to 1
     * @param step the step (ms)
     */
    public void spend(double activation, double step) {
        capacity -= fatigability * activation * step / 1000;
        if (capacity < 0) {
            capacity = 0;
        }
    }

    /** The factor of the contraction time, {@code 1 + 0.379·(1 − capacity)}. */
    public double contractionFactor() {
        return 1 + CONTRACTION_TIME_SLOPE * (1 - capacity);
    }

    /**
     * Whether the factor of the contraction time moved by {@value #RETIME} or more since the twitch
     * was last computed with it; if so, it is taken as the new one.
     */
    public boolean retime() {
        double factor = contractionFactor();
        if (Math.abs(factor - timing) < RETIME) {
            return false;
        }
        timing = factor;
        return true;
    }

    /** The factor of the contraction time with which the twitch was last computed. */
    public double timing() {
        return timing;
    }
}
