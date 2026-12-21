package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.protocol.MotoneuronCharacterization;
import br.remoto.core.simulation.neuron.Motoneuron;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * The measurement behind the S unit alone of section 15.3 of {@code MODEL-NOTES.md} (issue #161):
 * how the closing rate ({@code BETA}) and the conductance ({@code GMAX}) of the slow potassium
 * conductance {@code gKQ} set the rate at which a slow motoneuron starts and how steeply its rate
 * rises with the current. The units are the S units 1, 125 and 250 of the public scenario A11, built
 * as in {@link RecruitmentRateSurveyTest}; in configuration 24 the rows of {@code NEURON_TYPE} and
 * {@code MARKOV_TYPE} of the soleus and the gastrocnemii are those of the tibialis anterior. Both
 * factors scale the {@code gKQ-S}, {@code gKQ-FR} and {@code gKQ-FF} rows of the tibialis anterior.
 *
 * <p>It asserts nothing: it writes the grid to the file named by
 * {@code -Dremoto.triceps.gkq.survey=FILE} and is skipped without it.
 */
@EnabledIfSystemProperty(named = "remoto.triceps.gkq.survey", matches = ".+")
class TricepsGkqSurveyTest {

    static final double[] BETA = {1.0, 0.75, 0.5};
    static final double[] GMAX = {1, 2, 3, 4, 6};
    static final int[] UNITS = {1, 125, 250};
    /** The steady rate is read at these multiples of the rheobase. */
    static final double[] ABOVE_RHEOBASE = {1.01, 1.2, 1.5, 2, 3};

    @Test
    void grid() throws Exception {
        StringBuilder out = new StringBuilder("# S units of A11 alone, gKQ scaled (issue #161)\n\n");
        out.append(String.format(Locale.ROOT, "Step %s ms, current in the soma, no synapse. Start: the rate at recruitment "
                + "on a ramp of 0.05 rheobase a second from 0.9 rheobase (%s). Steady rate: 1000 ms step, the spikes after 200 ms.%n%n",
                RecruitmentRateSurveyTest.STEP_MS, "RecruitmentRateSurveyTest.ramp"));
        out.append("BETA x | GMAX x | unit | rheobase (nA) | start (Hz), first intervals (ms), current at the first spike (x rheobase)");
        for (double f : ABOVE_RHEOBASE) {
            out.append(String.format(Locale.ROOT, " | rate at %.2f x (Hz)", f));
        }
        out.append('\n');
        for (double beta : BETA) {
            for (double gmax : GMAX) {
                RecruitmentRateSurveyTest.Variant v = new RecruitmentRateSurveyTest.Variant("gKQ", tables -> {
                    for (String row : new String[] {"gKQ-S", "gKQ-FR", "gKQ-FF"}) {
                        RecruitmentRateSurveyTest.scale(tables, "MARKOV_TYPE", row, "BETA", beta);
                        RecruitmentRateSurveyTest.scale(tables, "MARKOV_TYPE", row, "GMAX", gmax);
                    }
                });
                List<Motoneuron> units = RecruitmentRateSurveyTest.motoneurons(v);
                for (int index : UNITS) {
                    Motoneuron mn = units.stream().filter(u -> u.getIndex() == index).findFirst().orElseThrow();
                    MotoneuronMembraneModel m = mn.membrane();
                    MotoneuronCharacterization c = new MotoneuronCharacterization(() -> m, RecruitmentRateSurveyTest.STEP_MS);
                    double rheobase = c.rheobase(60, 0.0002);
                    out.append(String.format(Locale.ROOT, "%.2f | %.2f | %d | %.3f | %s", beta, gmax, index, rheobase,
                            RecruitmentRateSurveyTest.ramp(m, rheobase, 0.05)));
                    for (double f : ABOVE_RHEOBASE) {
                        out.append(String.format(Locale.ROOT, " | %.3f", c.firingRate(f * rheobase)));
                    }
                    out.append('\n');
                }
            }
        }
        Files.writeString(Path.of(System.getProperty("remoto.triceps.gkq.survey")), out.toString());
    }
}
