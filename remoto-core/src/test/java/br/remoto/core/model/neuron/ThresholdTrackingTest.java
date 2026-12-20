package br.remoto.core.model.neuron;

import br.remoto.core.model.neuron.AxonNode.Kind;
import br.remoto.core.model.neuron.ThresholdTracking.Electrotonus;
import br.remoto.core.model.neuron.ThresholdTracking.Point;
import br.remoto.core.model.neuron.ThresholdTracking.Result;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The four protocols of threshold tracking on the node of Ranvier (issue #128). The people are those of
 * Howells et al. (2012), the median nerve at 34 °C, so the node is at 34 °C here.
 */
class ThresholdTrackingTest {

    private static final double STEP = 0.05;

    private static Result motor;
    private static Result sensory;

    @BeforeAll
    static void run() {
        motor = new ThresholdTracking(Kind.MOTOR, 34, STEP, 1, 3).run();
        sensory = new ThresholdTracking(Kind.SENSORY, 34, STEP, 1, 3).run();
    }

    /** Mean ± standard error of the ten people; three standard errors, the spread of what they cannot tell. */
    @Test
    void theMotorNodeAgreesWithThePeopleWhereTheNotesSayItDoes() {
        assertThat(motor.measure("strengthDurationTimeConstant")).isCloseTo(425, within(3 * 23.0));
        assertThat(motor.measure("TEd90-100")).isCloseTo(45.7, within(3 * 0.7));
        assertThat(motor.measure("restingIvSlope")).isCloseTo(0.57, within(3 * 0.02));
        assertThat(motor.measure("subexcitability")).isCloseTo(16, within(3 * 1.0));
    }

    @Test
    void soDoesTheSensoryNode() {
        assertThat(sensory.measure("strengthDurationTimeConstant")).isCloseTo(561, within(3 * 49.0));
        assertThat(sensory.measure("TEd90-100")).isCloseTo(41.3, within(3 * 1.2));
        assertThat(sensory.measure("restingIvSlope")).isCloseTo(0.75, within(3 * 0.07));
        assertThat(sensory.measure("TEh100Peak")).isCloseTo(-359, within(3 * 12.0));
        assertThat(sensory.measure("superexcitability")).isCloseTo(-16, within(3 * 2.2));
    }

    /** The one difference that is large: −22.0 ± 2.2% in the people. A change of it changes section 29. */
    @Test
    void theMotorNodeIsTooLittleSuperexcitable() {
        assertThat(motor.measure("superexcitability")).isBetween(-12.0, -9.0);
    }

    @Test
    void theSensoryAxonDiffersFromTheMotorOneAsInThePeople() {
        assertThat(sensory.measure("strengthDurationTimeConstant"))
                .isGreaterThan(motor.measure("strengthDurationTimeConstant"));
        assertThat(sensory.measure("TEd90-100")).isLessThan(motor.measure("TEd90-100"));
        assertThat(sensory.measure("restingIvSlope")).isGreaterThan(motor.measure("restingIvSlope"));
        assertThat(sensory.measure("relativeRefractoryPeriod")).isGreaterThan(motor.measure("relativeRefractoryPeriod"));
        // the accommodation to hyperpolarization: the sensory axon has more of the h current
        assertThat(sensory.measure("TEh100Peak")).isGreaterThan(motor.measure("TEh100Peak"));
        assertThat(sensory.measure("TEh100End") - sensory.measure("TEh100Peak"))
                .isGreaterThan(motor.measure("TEh100End") - motor.measure("TEh100Peak"));
    }

    @Test
    void theCurvesHaveThePointsOfTheProtocols() {
        assertThat(motor.strengthDuration()).extracting(Point::x).containsExactly(0.2, 0.4, 0.6, 0.8, 1.0);
        assertThat(motor.strengthDuration().getLast().value()).isCloseTo(1, within(1e-3)); // the control itself
        assertThat(sensory.strengthDuration()).extracting(Point::x).containsExactly(0.1, 0.2, 0.3, 0.4, 0.5);
        assertThat(motor.electrotonus()).extracting(Electrotonus::currentPercent)
                .containsExactly(40.0, 20.0, -20.0, -40.0, -70.0, -100.0);
        assertThat(motor.currentThreshold()).hasSize(16);
        assertThat(motor.currentThreshold().get(5).value()).as("no current, no change").isCloseTo(0, within(0.02));
        assertThat(motor.recovery()).hasSize(18);
        assertThat(motor.recovery().getLast().value()).as("200 ms after the pulse").isCloseTo(0, within(2.0));
    }

    @Test
    void theStepOfTheRunsIsEnough() {
        Result fine = new ThresholdTracking(Kind.MOTOR, 34, 0.01, 1, 3).run();
        assertThat(motor.measure("strengthDurationTimeConstant"))
                .isCloseTo(fine.measure("strengthDurationTimeConstant"), within(2.0));
        assertThat(motor.measure("TEd90-100")).isCloseTo(fine.measure("TEd90-100"), within(0.1));
        assertThat(motor.measure("superexcitability")).isCloseTo(fine.measure("superexcitability"), within(0.3));
    }

    /**
     * The nerve of the protocol: axons of thresholds from 5 to 15 mA, the target half of them, the
     * conditioning current a share of the stimulus that reaches the target. Its threshold reduction is
     * that of one node.
     */
    @Test
    void aPoolOfAxonsTracksAsOneOfThem() {
        int n = 21;
        double control = target(n, 0);
        for (double percent : new double[] {40, -40}) {
            double reduction = 100 * (1 - target(n, percent / 100 * control) / control);
            Electrotonus one = motor.electrotonus().stream().filter(e -> e.currentPercent() == percent)
                    .findFirst().orElseThrow();
            double expected = one.points().stream().filter(p -> p.x() == 50).findFirst().orElseThrow().value();
            assertThat(reduction).as("%s%%", percent).isCloseTo(expected, within(0.1));
        }
    }

    /** The test pulse (mA) of 1 ms, 50 ms into a current (mA), that fires more than half of the pool. */
    private static double target(int n, double current) {
        double low = 0;
        double high = 100;
        for (int k = 0; k < 24; k++) {
            double middle = (low + high) / 2;
            int fired = 0;
            for (int i = 0; i < n; i++) {
                AxonNode axon = new AxonNode(Kind.MOTOR, STEP, 5 + 10.0 * i / (n - 1), 34);
                for (int s = 0; s < 1120; s++) {
                    if (axon.step(current + (s >= 1000 && s < 1020 ? middle : 0))) {
                        fired++;
                        break;
                    }
                }
            }
            if (2 * fired > n) {
                high = middle;
            } else {
                low = middle;
            }
        }
        return high;
    }

    @Test
    void itRefusesWhatItCannotTrack() {
        assertThatThrownBy(() -> new ThresholdTracking(Kind.MOTOR, 36, STEP, 1, 1)).hasMessageContaining("conditioning");
        assertThatThrownBy(() -> new ThresholdTracking(Kind.MOTOR, 36, STEP, 3, 3)).hasMessageContaining("test pulse");
        assertThatThrownBy(() -> new ThresholdTracking(Kind.MOTOR, 36, 0.2, 1, 3)).hasMessageContaining("step");
        assertThatThrownBy(() -> new ThresholdTracking(Kind.MOTOR, 60, STEP, 1, 3)).hasMessageContaining("temperature");
    }

    /** Where no stimulus excites the axon, the curve has no value and the measures go on. */
    @Test
    void theAbsoluteRefractoryPeriodHasNoThreshold() {
        Result cold = new ThresholdTracking(Kind.SENSORY, 20, STEP, 1, 3).run();
        assertThat(cold.recovery().getFirst().value()).isNull();
        assertThat(List.of(cold.measure("superexcitability"), cold.measure("subexcitability")))
                .allSatisfy(v -> assertThat(v).isFinite());
    }
}
