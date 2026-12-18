package br.remoto.core.model.joint;

import br.remoto.core.model.random.Rng;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The joint of the position task with an external torque and the mechanics given (issue #109): with
 * neither it is the original's, bit for bit; a constant torque deflects the foot by torque over
 * stiffness; and with no viscosity a push makes the foot oscillate at the natural frequency of its
 * inertia and stiffness.
 */
class PositionTaskAnkleTest {

    private static final double STEP_MS = 0.05;

    @BeforeEach
    void seed() {
        Rng.seed(1);
    }

    @AfterEach
    void reset() {
        Rng.reset();
    }

    /** A muscle whose torque changes in time, so that the foot moves. */
    private static final class Muscle implements IsometricAnkle.Actuator {
        double t;

        public double force() {
            return 40 + 30 * Math.sin(2 * Math.PI * 3 * t / 1000);
        }

        public double momentArm() {
            return -0.05;
        }
    }

    private static List<double[]> run(PositionTaskAnkle ankle, double untilMs) {
        Muscle m = new Muscle();
        IsometricAnkle.Actuator[] actuators = {m, null};
        List<double[]> out = new ArrayList<>();
        int steps = (int) Math.round(untilMs / STEP_MS);
        for (int i = 0; i <= steps; i++) {
            double t = i * STEP_MS;
            m.t = t;
            ankle.prepare(t);
            ankle.advance(t, actuators);
            out.add(new double[] {ankle.angle(), ankle.velocity(), ankle.jointTorque(), ankle.passiveTorque(),
                    ankle.centerPressure()});
        }
        return out;
    }

    @Test
    void withTheOriginalMechanicsAndNoTorqueItIsTheOriginalBitForBit() {
        List<double[]> original = run(new PositionTaskAnkle(5, 0, 0.1, STEP_MS), 1500);
        Rng.seed(1);
        List<double[]> given = run(new PositionTaskAnkle(5, 0, 0.1, STEP_MS, null,
                PositionTaskAnkle.ORIGINAL_JOINT_ELASTICITY, PositionTaskAnkle.ORIGINAL_JOINT_VISCOSITY,
                PositionTaskAnkle.ORIGINAL_FOOT_INERTIA), 1500);
        assertThat(original).hasSameSizeAs(given);
        for (int i = 0; i < original.size(); i++) {
            assertThat(given.get(i)).as("step %d", i).containsExactly(original.get(i));
        }
        assertThat(original.get(original.size() - 1)[0]).as("the foot moved").isNotEqualTo(5 * Math.PI / 180);
    }

    @Test
    void theOriginalConstantsAreThoseOfTheCode() {
        assertThat(PositionTaskAnkle.ORIGINAL_JOINT_ELASTICITY).isEqualTo(320);
        assertThat(PositionTaskAnkle.ORIGINAL_JOINT_VISCOSITY).isEqualTo(1.1);
        assertThat(PositionTaskAnkle.ORIGINAL_FOOT_INERTIA).isCloseTo(0.0072467, within(1e-7));
    }

    /** No muscle, no load: a constant 2 N·m on a joint of 20 N·m/rad holds the foot at 0.1 rad. */
    @Test
    void aConstantTorqueDeflectsTheFootByTorqueOverStiffness() {
        PositionTaskAnkle ankle = new PositionTaskAnkle(0, 0, 0, STEP_MS, t -> 2.0, 20, 1.1, 0.02);
        IsometricAnkle.Actuator[] none = {null};
        for (int i = 0; i <= 80_000; i++) {
            ankle.prepare(i * STEP_MS);
            ankle.advance(i * STEP_MS, none);
        }
        assertThat(ankle.angle()).isCloseTo(0.1, within(1e-6));
        assertThat(ankle.externalTorque()).isEqualTo(2.0);
        assertThat(ankle.hasExternalTorque()).isTrue();
    }

    /**
     * No viscosity: after a push of 20 ms the foot swings with the period 2π·√(I/K), 0.199 s for
     * 0.02 kg·m² on 20 N·m/rad. The original's integration, the torques of every stage at the start
     * of the step, gives it within 0.5%.
     */
    @Test
    void withNoViscosityAPushSwingsTheFootAtItsNaturalFrequency() {
        PositionTaskAnkle ankle = new PositionTaskAnkle(0, 0, 0, STEP_MS,
                t -> t >= 1100 && t < 1120 ? 1.0 : 0.0, 20, 0, 0.02);
        IsometricAnkle.Actuator[] none = {null};
        List<Double> upward = new ArrayList<>();
        double previous = 0;
        for (int i = 0; i <= 60_000; i++) {
            double t = i * STEP_MS;
            ankle.prepare(t);
            ankle.advance(t, none);
            if (t > 1200 && previous < 0 && ankle.angle() >= 0) {
                upward.add(t);
            }
            previous = ankle.angle();
        }
        assertThat(upward).hasSizeGreaterThan(5);
        double period = (upward.get(upward.size() - 1) - upward.get(0)) / (upward.size() - 1) / 1000;
        assertThat(period).isCloseTo(2 * Math.PI * Math.sqrt(0.02 / 20), within(0.001));
    }
}
