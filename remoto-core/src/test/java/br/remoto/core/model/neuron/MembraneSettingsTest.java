package br.remoto.core.model.neuron;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The end of a step is the start of the next one, to the bit (issue #253): what the channels and the synapses computed
 * at the end then serves for the start, instead of being computed again for an instant that differs by a rounding.
 */
class MembraneSettingsTest {

    /** The largest number of steps looked at: 1000 s at 0.05 ms, more than any run has. */
    private static final int STEPS = 20_000_000;

    @ParameterizedTest
    @ValueSource(doubles = {0.05, 0.025, 0.0125, 0.01, 0.1, 0.03, 1.0 / 30})
    void theEndOfAStepIsTheStartOfTheNext(double step) {
        MembraneSettings settings = settings(step);
        for (int k = 0; k < STEPS; k += k < 1_000_000 ? 1 : 97) {
            // the instant as Simulation.run computes it
            if (settings.endOfStep(step * k) != step * (k + 1)) {
                assertThat(settings.endOfStep(step * k)).as("end of the step %d of %s ms", k, step).isEqualTo(step * (k + 1));
            }
        }
    }

    /** Why it is not simply {@code t + h}: at the default step that is another number in about three steps out of ten. */
    @ParameterizedTest
    @ValueSource(doubles = {0.05, 0.025})
    void addingTheStepMissesTheNextInstantInThreeStepsOutOfTen(double step) {
        int missed = 0;
        for (int k = 0; k < 1_000_000; k++) {
            if (step * k + step != step * (k + 1)) {
                missed++;
            }
        }
        assertThat(missed / 1e6).isBetween(0.25, 0.35);
    }

    private static MembraneSettings settings(double step) {
        return new MembraneSettings() {
            @Override
            public double step() {
                return step;
            }

            @Override
            public double stepByTwo() {
                return step / 2;
            }

            @Override
            public double stepBySix() {
                return step / 6;
            }

            @Override
            public double gammaCa() {
                return 0;
            }

            @Override
            public double motoneuronSomaRefractoryPeriod() {
                return 5;
            }
        };
    }
}
