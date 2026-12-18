package br.remoto.core.model.joint;

import br.remoto.core.model.random.Rng;

import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/**
 * Position task of the foot (Maurer and Peterka, 2005): the foot (2.01 kg at 0.052 m from the
 * ankle) against a fraction of the maximum voluntary contraction (79 N·m), with the stiffness and
 * the viscosity of the joint. The angle is integrated (fourth-order Runge-Kutta, in seconds) only
 * after 1 s.
 *
 * <p>Faithful to the original ReMoto: the weight of the foot enters multiplied by zero, the torques
 * of every stage of the Runge-Kutta use the angle and the velocity of the start of the step, and
 * every stage creates a generator derived from {@link Rng} for a disturbance of standard deviation
 * zero. The knee angle stays in degrees.
 *
 * <p>Two things the original fixed can be given (issue #109): an external torque (N·m, positive into
 * dorsiflexion, as a function of the time in ms), added to the torque of the muscles, which stands
 * for the hand of an examiner pushing the foot; and the stiffness and viscosity of the joint and the
 * inertia of the foot. Without the torque, and with the original's mechanics, every operation is the
 * original's, term by term.
 */
public final class PositionTaskAnkle {

    private static final double GRAVITY = 9.81;
    private static final double FOOT_MASS = 2.01;
    private static final double ANKLE_FOOT_DISTANCE = 0.052;
    /** The inertia of the foot about the ankle in the original (kg·m²). */
    public static final double ORIGINAL_FOOT_INERTIA = (4.0 / 3.0) * FOOT_MASS * StrictMath.pow(ANKLE_FOOT_DISTANCE, 2);
    /** The viscosity of the joint in the original (N·m·s/rad). */
    public static final double ORIGINAL_JOINT_VISCOSITY = 1.1;
    /** The stiffness of the joint in the original (N·m/rad). */
    public static final double ORIGINAL_JOINT_ELASTICITY = 320;
    private static final double MAXIMUM_VOLUNTARY_TORQUE = 79;
    private static final double LEG_ANGLE = 90 * (Math.PI / 180);
    private static final double REF_ANGLE = 0 * (Math.PI / 180);
    private static final double DISTURBANCE_STD = 0;

    private final double jointAngle;
    private final double kneeAngle;
    private final double percentageOfMVC;
    private final double step;
    private final DoubleUnaryOperator externalTorqueSignal;
    private final double footInertia;
    private final double jointViscosity;
    private final double jointElasticity;

    private double angle = 0 * (Math.PI / 180);
    private double velocity = 0;
    private double acceleration = 0;
    private double torque = 0;
    private double gravitationalTorque;
    private double passiveTorque;
    private double centerMass;
    private double centerPressure;
    private double disturbance;
    private double externalTorque;

    /**
     * The position task of the original.
     *
     * @param jointAngle initial angle of the ankle (degrees)
     * @param kneeAngle angle of the knee (degrees)
     * @param percentageOfMVC fraction of the maximum voluntary contraction
     * @param step step of the simulation (ms)
     */
    public PositionTaskAnkle(double jointAngle, double kneeAngle, double percentageOfMVC, double step) {
        this(jointAngle, kneeAngle, percentageOfMVC, step, null,
                ORIGINAL_JOINT_ELASTICITY, ORIGINAL_JOINT_VISCOSITY, ORIGINAL_FOOT_INERTIA);
    }

    /**
     * The position task with an external torque and the mechanics given.
     *
     * @param externalTorqueSignal the external torque (N·m, positive into dorsiflexion) as a function
     *     of the time (ms); {@code null} for none, as in the original
     * @param jointElasticity stiffness of the joint (N·m/rad)
     * @param jointViscosity viscosity of the joint (N·m·s/rad)
     * @param footInertia inertia of the foot about the ankle (kg·m²)
     */
    public PositionTaskAnkle(double jointAngle, double kneeAngle, double percentageOfMVC, double step,
                             DoubleUnaryOperator externalTorqueSignal, double jointElasticity,
                             double jointViscosity, double footInertia) {
        this.externalTorqueSignal = externalTorqueSignal;
        this.jointElasticity = jointElasticity;
        this.jointViscosity = jointViscosity;
        this.footInertia = footInertia;
        this.jointAngle = jointAngle;
        this.kneeAngle = kneeAngle;
        this.percentageOfMVC = percentageOfMVC;
        this.step = step / 1000;
    }

    /** At t = 0, puts the foot at the initial angle; the values stay for the sampling of the step. */
    public void prepare(double t) {
        if (t == 0) {
            angle = jointAngle * (Math.PI / 180);
            gravitationalTorque = 0 * FOOT_MASS * GRAVITY * ANKLE_FOOT_DISTANCE * StrictMath.sin(LEG_ANGLE - angle)
                    - percentageOfMVC * MAXIMUM_VOLUNTARY_TORQUE * StrictMath.cos(angle);
            passiveTorque = jointViscosity * velocity + jointElasticity * (angle - REF_ANGLE);
            centerMass = ANKLE_FOOT_DISTANCE * StrictMath.sin(angle);
            centerPressure = ANKLE_FOOT_DISTANCE * StrictMath.sin(angle);
        }
    }

    /** The resultant torque of the previous step (N·m): the acceleration times the inertia of the foot. */
    public double jointTorque() {
        return acceleration * footInertia;
    }

    /** Advances one step: the torque of the muscles and, after 1 s, the dynamics of the foot. */
    public void advance(double t, IsometricAnkle.Actuator[] actuators) {
        double resultantMuscleTorque = 0;
        for (IsometricAnkle.Actuator a : actuators) {
            if (a != null) {
                resultantMuscleTorque += a.force() * a.momentArm();
            }
        }
        torque = resultantMuscleTorque;
        if (externalTorqueSignal != null) {
            externalTorque = externalTorqueSignal.applyAsDouble(t);
        }

        if (t >= 1000.0) {
            double ts = t / 1000;
            calculateAngle(ts);
            centerMass = ANKLE_FOOT_DISTANCE * StrictMath.sin(angle);
            centerPressure = ANKLE_FOOT_DISTANCE * (StrictMath.sin(angle)
                    * (1 + (footInertia / (FOOT_MASS * GRAVITY * ANKLE_FOOT_DISTANCE)) * StrictMath.pow(velocity, 2))
                    - (footInertia / (FOOT_MASS * GRAVITY * ANKLE_FOOT_DISTANCE)) * StrictMath.cos(angle) * acceleration);
        }
    }

    private void calculateAngle(double t) {
        double k1_a = velocity;
        double k1_v = calculateAcceleration();
        double k2_a = velocity + (step / 2) * k1_v;
        double k2_v = calculateAcceleration();
        double k3_a = (velocity + (step / 2) * k2_v);
        double k3_v = calculateAcceleration();
        double k4_a = (velocity + step * k3_v);
        double k4_v = calculateAcceleration();

        angle = angle + (step * (k1_a + 2 * k2_a + 2 * k3_a + k4_a) / 6);
        velocity = velocity + (step * (k1_v + 2 * k2_v + 2 * k3_v + k4_v) / 6);
    }

    private double calculateAcceleration() {
        gravitationalTorque = 0 * FOOT_MASS * GRAVITY * ANKLE_FOOT_DISTANCE * StrictMath.sin(LEG_ANGLE - angle)
                - percentageOfMVC * MAXIMUM_VOLUNTARY_TORQUE * StrictMath.cos(angle);
        passiveTorque = (jointViscosity * velocity) + (jointElasticity * (angle - REF_ANGLE));

        Random fRandom = Rng.newRandom();
        disturbance = DISTURBANCE_STD * fRandom.nextGaussian();

        // Without an external torque, the sum of the original, with no added term (not even + 0.0)
        acceleration = externalTorqueSignal == null
                ? (torque - gravitationalTorque - passiveTorque + disturbance) / footInertia
                : (torque - gravitationalTorque - passiveTorque + disturbance + externalTorque) / footInertia;
        return acceleration;
    }

    /** Angle of the ankle (rad). */
    public double angle() {
        return angle;
    }

    /** Angle of the knee (degrees). */
    public double kneeAngle() {
        return kneeAngle;
    }

    /** Angular velocity (rad/s). */
    public double velocity() {
        return velocity;
    }

    public double acceleration() {
        return acceleration;
    }

    /** Torque of the muscles (N·m). */
    public double muscleTorque() {
        return torque;
    }

    public double gravitationalTorque() {
        return gravitationalTorque;
    }

    public double passiveTorque() {
        return passiveTorque;
    }

    public double centerMass() {
        return centerMass;
    }

    public double centerPressure() {
        return centerPressure;
    }

    public double disturbance() {
        return disturbance;
    }

    /** The external torque of the step (N·m, positive into dorsiflexion); 0 without a signal. */
    public double externalTorque() {
        return externalTorque;
    }

    /** Whether an external torque is applied. */
    public boolean hasExternalTorque() {
        return externalTorqueSignal != null;
    }

    /** Stiffness of the joint (N·m/rad). */
    public double jointElasticity() {
        return jointElasticity;
    }

    /** Viscosity of the joint (N·m·s/rad). */
    public double jointViscosity() {
        return jointViscosity;
    }

    /** Inertia of the foot about the ankle (kg·m²). */
    public double footInertia() {
        return footInertia;
    }
}
