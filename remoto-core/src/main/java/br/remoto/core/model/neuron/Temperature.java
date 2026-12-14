package br.remoto.core.model.neuron;

/**
 * The temperature of the limb, an option the original did not have (issue #124). It is off by
 * default, and then nothing here is used: the velocities are those of the tables and the node of
 * Ranvier is at 36 °C, as before.
 *
 * <p>Temperature acts in two places of the model, and the references measure two different things,
 * so there are two temperatures:
 * <ul>
 *   <li>the temperature of the skin (scenario settings {@code skinTemperature}), the one the
 *   laboratories measure and correct for, moves the conduction velocity of each peripheral axon by
 *   a fixed amount per degree from {@value #REFERENCE_SKIN} °C, the standard skin temperature of the
 *   clinical corrections ({@link #velocity});</li>
 *   <li>the temperature of the axons at the stimulus site ({@code nerveStimulus.<nerve>.temperature},
 *   with the threshold model "node") moves the kinetics and the conductances of the node of Ranvier,
 *   whose parameters are at {@value #REFERENCE_NODE} °C, by their Q10 ({@link AxonNode}).</li>
 * </ul>
 * In the model the velocity of an axon is a parameter, not a result of the node, so the two do not
 * follow each other: cooling a limb is setting both.
 *
 * <p>The velocities: Halar, DeLisa and Brozovich (1980, Arch Phys Med Rehabil 61:199-203) measured
 * in the leg a change of 1.1 m/s per °C of skin temperature in the motor conduction velocity of the
 * tibial nerve and 1.7 m/s per °C in the sensory one of the sural nerve, and proposed correcting
 * the velocities of the lower limb to a skin temperature of 32 °C, measured 15 cm above the medial
 * malleolus. These numbers come from the abstract of that article, as indexed; its full text was
 * not read. Two assumptions of this implementation: the velocities of the tables are those of a
 * skin at 32 °C, and the afferents (Ia, Ib, II) change as the sural sensory fibres. The rule is
 * linear, as the corrections of the laboratories; Todnem et al. (1989, J Neurol Neurosurg
 * Psychiatry 52:497-501) found the relation non-linear in the median nerve, stronger at low
 * temperatures, so far from 32 °C the rule is an approximation.
 *
 * <p>The node: Howells, Czesnik, Trevillion and Burke (2013, J Physiol 591:3063-3080) modelled the
 * same human axon as {@link AxonNode} during hyperthermia by raising the temperature of the model
 * with a Q10 of 2.2 for the activation of the Na⁺ channels, 2.9 for their inactivation, 3 for the
 * fast and slow K⁺ channels and the HCN channels, and 1.4 for every maximal conductance (the
 * voltage-gated ones, the leak and the Barrett-Barrett pathway), with the capacitances unchanged.
 * Those are the factors used here.
 */
public final class Temperature {

    /** The skin temperature (°C) at which the velocities of the tables are taken. */
    public static final double REFERENCE_SKIN = 32;

    /** The change of the velocity of a motor axon (m/s) per °C of skin: the tibial motor of Halar et al. (1980). */
    public static final double MOTOR_PER_DEGREE = 1.1;

    /** The change of the velocity of an afferent (m/s) per °C of skin: the sural sensory of Halar et al. (1980). */
    public static final double SENSORY_PER_DEGREE = 1.7;

    /** The temperature (°C) of the parameters of the node of Ranvier, Howells et al. (2012). */
    public static final double REFERENCE_NODE = 36;

    /** The Q10 of the rates of the activation of the Na⁺ channels, transient and persistent. */
    public static final double Q10_NA_ACTIVATION = 2.2;

    /** The Q10 of the rates of the inactivation of the Na⁺ channels. */
    public static final double Q10_NA_INACTIVATION = 2.9;

    /** The Q10 of the rates of the fast and slow K⁺ channels and of the HCN channels. */
    public static final double Q10_K_AND_HCN = 3;

    /** The Q10 of every maximal conductance (and of the permeability of the Na⁺ channels). */
    public static final double Q10_CONDUCTANCE = 1.4;

    /** The temperatures accepted (°C): wider than those measured in the references, refusing a typing slip. */
    public static final double MIN = 15;
    public static final double MAX = 45;

    private Temperature() {
    }

    /** The temperature, if it is a number from {@link #MIN} to {@link #MAX} °C; {@code what} names it in the error. */
    public static double check(String what, double celsius) {
        if (!(celsius >= MIN && celsius <= MAX)) {
            throw new IllegalArgumentException(what + " must be a temperature from " + (int) MIN + " to " + (int) MAX
                    + " °C: " + celsius);
        }
        return celsius;
    }

    /**
     * The conduction velocity (m/s) of a peripheral axon with the skin at {@code skin} °C, from its
     * velocity at {@value #REFERENCE_SKIN} °C. A blocked axon (velocity 0) stays blocked, and a
     * velocity that would fall to zero or below becomes 0, which the engine treats as a block.
     */
    public static double velocity(double velocity, double skin, boolean motor) {
        if (!(velocity > 0)) {
            return velocity;
        }
        return Math.max(0, velocity + (motor ? MOTOR_PER_DEGREE : SENSORY_PER_DEGREE) * (skin - REFERENCE_SKIN));
    }

    /** The factor of a rate or conductance with this Q10 at {@code celsius}, from {@value #REFERENCE_NODE} °C. */
    static double factor(double q10, double celsius) {
        return StrictMath.pow(q10, (celsius - REFERENCE_NODE) / 10);
    }
}
