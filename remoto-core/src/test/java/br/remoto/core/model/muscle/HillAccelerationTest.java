package br.remoto.core.model.muscle;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The two accelerations of the Hill muscle (issue #118): that of the original,
 * {@code (F_T·cos α − F·cos² α)/m}, and that of ReMoto_AIDP ({@code computeAcceleration} in
 * {@code MuscleHill.f90}), {@code (F_T − F·cos α)/(m·cos α)}, which the scenario key
 * "hillAcceleration" chooses. In the same state, with the tendon force, the force of the
 * contractile element and the pennation angle known, the first is cos² α times the second, and both
 * vanish where {@code F_T = F·cos α}.
 */
class HillAccelerationTest {

    private static final HillMuscle.Parameters SOL =
            new HillMuscle.Parameters(0.049, 28.3, 0.28, 3586, 0.526, 0.005, 5);
    private static final double TENDON = 100;
    /** The steps of 0.05 ms run before each check, so that the two spikes at 1 ms are contracting. */
    private static final double RUN_MS = 20;

    /** After a step, each muscle gives the acceleration of its formula, from its own state. */
    @Test
    void eachFormulaFromItsOwnState() {
        HillMuscle original = muscle(TENDON, false);
        HillMuscle fortran = muscle(TENDON, true);
        run(original);
        run(fortran);
        assertThat(original.force()).as("a contracting muscle").isFinite().isGreaterThan(0);

        double cos = Math.cos(original.pennationAngle());
        assertThat(original.acceleration())
                .isCloseTo((TENDON * cos - original.force() * cos * cos) / SOL.muscleMass(), within(1e-9));
        cos = Math.cos(fortran.pennationAngle());
        assertThat(fortran.acceleration())
                .isCloseTo((TENDON - fortran.force() * cos) / (SOL.muscleMass() * cos), within(1e-9));
        assertThat(fortran.acceleration()).as("the step moved differently").isNotEqualTo(original.acceleration());
    }

    /** At the same length and velocity, today's acceleration is cos² α times that of the Fortran. */
    @Test
    void todaysIsCosSquaredTimesTheFortrans() {
        HillMuscle muscle = muscle(TENDON, false);
        run(muscle);
        double length = muscle.length();
        double velocity = muscle.velocity();
        double cos = Math.cos(muscle.pennationAngle());
        assertThat(cos).as("the pennation of the soleus").isBetween(0.85, 0.95);

        double original = muscle.calculateAcceleration(length, velocity);
        double force = muscle.force();
        assertThat(force).isFinite().isGreaterThan(0);
        muscle.setFortranAcceleration(true);
        double fortran = muscle.calculateAcceleration(length, velocity);

        assertThat(muscle.force()).as("the same contractile force").isEqualTo(force);
        assertThat(fortran).isCloseTo((TENDON - force * cos) / (SOL.muscleMass() * cos), within(1e-9));
        assertThat(original).isCloseTo(cos * cos * fortran, within(1e-9 * Math.abs(fortran)));
        assertThat(Math.abs(fortran)).as("the Fortran is the larger").isGreaterThan(Math.abs(original));
    }

    /** Both vanish where the tendon force is the force of the contractile element times cos α. */
    @Test
    void theSameEquilibrium() {
        double[] tendon = {TENDON};
        HillMuscle muscle = new HillMuscle("SOL", units(), SOL, 0.05, 0.05, () -> tendon[0]);
        muscle.setInitialLengthNorm();
        run(muscle);
        double length = muscle.length();
        double velocity = muscle.velocity();
        muscle.calculateAcceleration(length, velocity);
        tendon[0] = muscle.force() * Math.cos(muscle.pennationAngle());

        assertThat(muscle.calculateAcceleration(length, velocity)).isCloseTo(0, within(1e-9));
        muscle.setFortranAcceleration(true);
        assertThat(muscle.calculateAcceleration(length, velocity)).isCloseTo(0, within(1e-9));
    }

    /** The default is the acceleration of the original. */
    @Test
    void offByDefault() {
        assertThat(muscle(TENDON, false).fortranAcceleration()).isFalse();
        assertThat(muscle(TENDON, true).fortranAcceleration()).isTrue();
        assertThat(new HillMuscle("SOL", new MotorUnit[0], SOL, 0.05, 0.05, () -> 0).fortranAcceleration()).isFalse();
    }

    private static HillMuscle muscle(double tendon, boolean fortran) {
        HillMuscle muscle = new HillMuscle("SOL", units(), SOL, 0.05, 0.05, () -> tendon);
        muscle.setInitialLengthNorm();
        muscle.setFortranAcceleration(fortran);
        return muscle;
    }

    private static void run(HillMuscle muscle) {
        for (int i = 0; i * 0.05 <= RUN_MS; i++) {
            muscle.step(i * 0.05);
        }
    }

    /** An S unit and an FR unit, each with one spike at 1 ms: a muscle with a known activation. */
    private static MotorUnit[] units() {
        return new MotorUnit[] {unit(1, "S", 3, 100), unit(2, "FR", 10, 50)};
    }

    private static MotorUnit unit(int index, String type, double peak, double timeToPeak) {
        MotorUnit unit = new MotorUnit(index, type, "SOL-" + type + "-" + index, new MotorUnit.EndPlate() {
            public int size() {
                return 1;
            }

            public double spike(int i) {
                return 1;
            }
        });
        unit.setGpeak(peak);
        unit.setTpeak(timeToPeak);
        unit.setTwTet(2.5);
        unit.setB(1.5);
        return unit;
    }
}
