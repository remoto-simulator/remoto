package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.protocol.MotoneuronCharacterization;
import br.remoto.core.simulation.ReMoto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What must not depend on the integration step in an isolated motoneuron with the
 * continuous-kinetics membrane (issue #47): the kind of discharge. The motoneurons are those of
 * the soleus of the public scenario {@code bistability-spasticity}, built by the factory of the
 * engine, under a step of current in the range in which they fire repetitively.
 *
 * <p>As {@code StepConvergenceTest}, this pins what is a defect and <b>no value</b>: the numbers
 * at each step are in {@code MODEL-NOTES.md}, section 2, measured by
 * {@link MotoneuronStepSurveyTest}, and freezing one of them as a bound would treat today's as the
 * correct one. The defect it comes from: until engine {@code ap1} a spike was any step with the
 * soma above the threshold of the pulse model, the smallest motoneuron reported spikes every
 * refractory period during the slow rise before each action potential, and its rate fell when the
 * current rose (59.8, 63.6, 69.5 and 41.3 spikes/s at 1.1, 1.5, 2 and 3 times the rheobase).
 */
class MotoneuronStepTest {

    private static final double[] FACTORS = {1.1, 1.5, 2};

    @ParameterizedTest(name = "soleus unit {0}, gammaCa {1}, step {2} ms")
    @CsvSource({"1, 0.3, 0.05", "1, 0.3, 0.0125", "1, 0.05, 0.05", "1, 0.05, 0.0125",
            "825, 0.3, 0.05", "825, 0.3, 0.0125", "900, 0.05, 0.05", "900, 0.05, 0.0125"})
    void theDischargeIsOfActionPotentialsAtEveryStep(int unit, double gammaCa, double stepMs) throws Exception {
        MotoneuronMembraneModel membrane = MotoneuronStepSurveyTest
                .motoneuron(ReMoto.mnModelContinuous, gammaCa, unit, stepMs).membrane();
        double rheobase = new MotoneuronCharacterization(() -> membrane, stepMs).rheobase(60, 0.001);
        assertThat(rheobase).as("the motoneuron fires under some current up to 60 nA").isNotNaN();

        double before = 0;
        for (double factor : FACTORS) {
            List<Double> spikes = spikes(membrane, factor * rheobase, stepMs);
            assertThat(spikes).as("at %.1f times the rheobase the motoneuron fires repetitively", factor)
                    .hasSizeGreaterThan(3);
            for (int i = 1; i < spikes.size(); i++) {
                assertThat(spikes.get(i) - spikes.get(i - 1))
                        .as("an interval of exactly the refractory period, at %.1f times the rheobase, far"
                                + " below the ceiling of 200 spikes/s: the soma above a level is being counted"
                                + " as firing, with no action potential", factor)
                        .isGreaterThan(5.0 + 1e-6);
            }
            double rate = 1000.0 * (spikes.size() - 1) / (spikes.get(spikes.size() - 1) - spikes.get(0));
            assertThat(rate).as("the rate at %.1f times the rheobase against the rate at the current before:"
                    + " in this range more current is a higher rate, at any step", factor).isGreaterThan(before);
            before = rate;
        }
    }

    /** The spikes of one second of a constant current in the soma. */
    private static List<Double> spikes(MotoneuronMembraneModel membrane, double currentNa, double stepMs) {
        membrane.reset();
        membrane.setInjection(t -> currentNa, null);
        List<Double> spikes = new ArrayList<>();
        for (int i = 0; i * stepMs <= 1000; i++) {
            double t = i * stepMs;
            membrane.stepDendrite(t);
            if (membrane.stepSoma(t)) {
                membrane.fireSoma(membrane.somaSpikeTime());
                spikes.add(membrane.somaSpikeTime());
            }
            membrane.checkPersistentInwardCurrent(t);
        }
        return spikes;
    }
}
