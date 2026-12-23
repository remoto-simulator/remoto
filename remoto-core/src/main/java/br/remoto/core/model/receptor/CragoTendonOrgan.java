package br.remoto.core.model.receptor;

/**
 * The Golgi tendon organs of a muscle as one, by Lin and Crago (2002), with the constants of Elias,
 * Watanabe and Kohn (2014, equations 10 and 11): the force of the tendon goes through
 * {@code R = 60·ln(F/4 + 1)}, in Hz with F in N, and through the linear filter
 *
 * <pre>40·(1.7 s² + 2.58 s + 0.4) / (s² + 2.2 s + 0.4)</pre>
 *
 * and the Ib fibers of the muscle share the rate equally.
 *
 * <p><b>The time is in seconds.</b> The filter is the gain of 40 times
 * {@code 1 + (17/30)·s/(s + 2) + (2/15)·s/(s + 0.2)}: after a step of force the rate starts at 1.7
 * times the steady one and comes down with time constants of 0.5 and 5 s, as in the tendon organs of
 * the cat (Houk and Simon, 1967: 1/2.17 and 1/0.22 s). The original program gave the filter the step
 * in ms, and the rate came down in 0.5 and 5 ms (issue #196; {@code gto1} in the version of the
 * engine). {@code docs/model-notes/afferents-and-reflexes.md} has the sources and what changed.
 *
 * <p>Each of the two terms is its own first-order filter, by Tustin at the step of the simulation.
 * It is the same as Tustin on the filter of second order, whose coefficients, at a step of 0.05 ms,
 * add up to about 10⁻⁹ and would leave the steady rate to their last digits.
 *
 * <p>The organ starts at rest, with no force: tension that is there from the start is a step to it.
 * The rate that the fibers get is never negative, although the filter goes below zero for seconds
 * after a large fall of the force. As in the original, the first call gives 0 and does not read the
 * force, and with no Ib fiber the division gives NaN or infinity, which no fiber reads and the
 * results do not show.
 */
public final class CragoTendonOrgan {

    /** Gain of the static curve (Hz). */
    private static final double GR = 60;

    /** Force of the static curve (N). */
    private static final double FN = 4;

    /** Gain of the filter at rest: from the rate of one organ to that of all of them. */
    private static final double ORGANS = 40;

    private final Adaptation fast;
    private final Adaptation slow;

    private final double afferentNumber;

    private boolean started;
    private double ibFiringRate;

    /**
     * @param step step of the simulation (ms)
     * @param afferentNumber active Ib fibers of the muscle, which share the rate
     */
    public CragoTendonOrgan(double step, double afferentNumber) {
        double seconds = step / 1000;
        fast = new Adaptation(17.0 / 30, 2, seconds);
        slow = new Adaptation(2.0 / 15, 0.2, seconds);
        this.afferentNumber = afferentNumber;
    }

    /** The rate of each Ib fiber from the force of the tendon (N) at this step. */
    public void step(double force) {
        double rate = 0;
        if (started) {
            double steady = ORGANS * (GR * StrictMath.log(force / FN + 1));
            rate = steady + fast.next(steady) + slow.next(steady);
        }
        started = true;
        ibFiringRate = Math.max(0, rate) / afferentNumber;
    }

    /** Firing rate (Hz) of each Ib fiber at the last step. */
    public double ibFiringRate() {
        return ibFiringRate;
    }

    /** {@code gain·s/(s + pole)} by Tustin: what the rate has above the steady one, and loses with time. */
    private static final class Adaptation {

        private final double rise;
        private final double decay;

        private double input;
        private double output;

        /**
         * @param pole 1/s
         * @param step s
         */
        Adaptation(double gain, double pole, double step) {
            double half = pole * step / 2;
            rise = gain / (1 + half);
            decay = (1 - half) / (1 + half);
        }

        double next(double value) {
            output = rise * (value - input) + decay * output;
            input = value;
            return output;
        }
    }
}
