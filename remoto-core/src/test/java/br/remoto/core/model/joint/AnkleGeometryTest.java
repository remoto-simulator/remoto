package br.remoto.core.model.joint;

import br.remoto.core.model.random.Rng;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The isometric ankle and the geometry of the musculotendons. */
class AnkleGeometryTest {

    @Test
    void isometricAnkleAddsForceTimesMomentArm() {
        Rng.seed(1);
        try {
            IsometricAnkle ankle = new IsometricAnkle(10, 0);
            assertThat(ankle.angle()).isZero(); // before the first step
            IsometricAnkle.Actuator sol = actuator(100, -0.05);
            IsometricAnkle.Actuator ta = actuator(20, 0.04);
            ankle.step(new IsometricAnkle.Actuator[] {sol, null, ta});
            assertThat(ankle.angle()).isCloseTo(Math.toRadians(10), within(1e-15));
            assertThat(ankle.torque()).isCloseTo(-5 + 0.8, within(1e-12));
        } finally {
            Rng.reset();
        }
    }

    private static IsometricAnkle.Actuator actuator(double force, double arm) {
        return new IsometricAnkle.Actuator() {
            public double force() {
                return force;
            }

            public double momentArm() {
                return arm;
            }
        };
    }

    @Test
    void geometryOfTheSoleusAtZeroDegrees() {
        MusculotendonGeometry sol = new MusculotendonGeometry("SOL");
        sol.updateLength(0, 0);
        sol.updateMomentArm(0, 0);
        assertThat(sol.length()).isEqualTo(0.32284);
        assertThat(sol.momentArm()).isEqualTo(-0.041363);
    }

    /**
     * Pins what the page of the equations, the guide and the help of the editor say of the knee: MG has
     * coefficients at 0 degrees in every joint model, and at 90 only in the two that give the angle in
     * degrees. It goes through the joints because the unit is theirs, inherited from the original.
     */
    @Test
    void gastrocnemiusHasCoefficientsAt90DegreesOnlyInThePositionTaskAndTheInvertedPendulum() {
        assertThat(lengthOfMg(new IsometricAnkle(0, 0).kneeAngle())).isEqualTo(0.46349);
        assertThat(lengthOfMg(new PositionTaskAnkle(0, 0, 0.15, 0.05).kneeAngle())).isEqualTo(0.46349);
        assertThat(lengthOfMg(new InvertedPendulumAnkle(0, 0, 0.05).kneeAngle())).isEqualTo(0.46349);

        // the imposed angle is an isometric ankle with a signal, with the same knee
        assertThat(lengthOfMg(new IsometricAnkle(0, 90).kneeAngle())).isZero();
        assertThat(lengthOfMg(new IsometricAnkle(0, 90, t -> 0).kneeAngle())).isZero();
        assertThat(lengthOfMg(new PositionTaskAnkle(0, 90, 0.15, 0.05).kneeAngle())).isEqualTo(0.42343);
        assertThat(lengthOfMg(new InvertedPendulumAnkle(0, 90, 0.05).kneeAngle())).isEqualTo(0.42343);

        assertThat(lengthOfMg(new PositionTaskAnkle(0, 45, 0.15, 0.05).kneeAngle())).isZero();
    }

    private static double lengthOfMg(double kneeAngle) {
        MusculotendonGeometry mg = new MusculotendonGeometry("MG");
        mg.updateLength(0, kneeAngle);
        return mg.length();
    }

    @Test
    void unknownMuscleHasNoLength() {
        MusculotendonGeometry other = new MusculotendonGeometry("XX");
        other.updateLength(10, 0);
        assertThat(other.length()).isZero();
    }
}
