package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.model.random.Rng;
import br.remoto.core.protocol.MotoneuronCharacterization;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * The measurement of step 1 of issue #210 ({@code MODEL-NOTES.md}, section 15.4): can the opening rate
 * ({@code ALPHA}) and the conductance ({@code GMAX}) of the slow potassium conductance {@code gKQ} give,
 * in one motoneuron, both the steady rate of a contraction and a second discharge 10 ms after the first?
 * One S, one FR and one FF unit of the public scenario A11 alone, built as in
 * {@link RecruitmentRateSurveyTest}; both factors scale the {@code gKQ-S}, {@code gKQ-FR} and
 * {@code gKQ-FF} rows of the tibialis anterior, which in configuration 24 are those of the triceps surae.
 *
 * <p>The steady rate is read at 1.2, 2 and 3 times the rheobase, as in section 15.3. The second
 * discharge: a current pulse of 1 ms in the soma, 1.5 times the smallest one that fires the unit at
 * rest, and a second pulse after an interval; the shortest interval at which the second pulse fires the
 * unit again, for a second pulse of the same size and for one twice as large.
 *
 * <p>It asserts nothing: it writes the grid to the file named by
 * {@code -Dremoto.gkq.alpha.survey=FILE} and is skipped without it.
 */
@EnabledIfSystemProperty(named = "remoto.gkq.alpha.survey", matches = ".+")
class SlowPotassiumSurveyTest {

    static final double STEP_MS = RecruitmentRateSurveyTest.STEP_MS;
    static final double[] ALPHA = {1.0, 0.5, 0.25, 0.125, 0.0625};
    static final double[] GMAX = {0.5, 1, 2, 4, 6, 8, 12, 16, 24, 32};
    /** The middle unit of each type of the tibialis anterior: 250 S, 50 FR and 50 FF. */
    static final int[] UNITS = {125, 275, 325};
    static final double[] ABOVE_RHEOBASE = {1.2, 2, 3};
    static final double PULSE_MS = 1.0;
    static final double FIRST_PULSE_AT_MS = 50;
    static final double LONGEST_INTERVAL_MS = 200;

    @Test
    void grid() throws Exception {
        StringBuilder out = new StringBuilder("# One S, one FR and one FF unit of A11 alone, ALPHA and GMAX of gKQ scaled (issue #210)\n\n");
        out.append("ALPHA x | GMAX x | unit | rheobase (nA) | rate at 1.2 x (Hz) | at 2 x | at 3 x | threshold of a 1 ms pulse (nA)"
                + " | shortest interval, second pulse the same (ms) | second pulse twice as large (ms) | AHP (mV) | AHP duration (ms)\n");
        for (double alpha : ALPHA) {
            for (double gmax : GMAX) {
                Motoneuron[] units = motoneurons(alpha, gmax);
                for (Motoneuron mn : units) {
                    MotoneuronMembraneModel m = mn.membrane();
                    MotoneuronCharacterization c = new MotoneuronCharacterization(() -> m, STEP_MS);
                    double rheobase = c.rheobase(80, 0.0002);
                    out.append(String.format(Locale.ROOT, "%.4f | %.1f | %d | %.3f", alpha, gmax, mn.getIndex(), rheobase));
                    for (double f : ABOVE_RHEOBASE) {
                        out.append(String.format(Locale.ROOT, " | %.2f", c.firingRate(f * rheobase)));
                    }
                    double threshold = pulseThreshold(m);
                    double first = 1.5 * threshold;
                    double[] ahp = c.afterHyperpolarization(first, PULSE_MS, 400);
                    out.append(String.format(Locale.ROOT, " | %.2f | %s | %s | %.2f | %.1f%n", threshold,
                            interval(shortestInterval(m, first, first)), interval(shortestInterval(m, first, 2 * first)), ahp[0], ahp[1]));
                }
            }
        }
        Files.writeString(Path.of(System.getProperty("remoto.gkq.alpha.survey")), out.toString());
    }

    private static String interval(double ms) {
        return Double.isNaN(ms) ? "none up to " + (int) LONGEST_INTERVAL_MS : String.format(Locale.ROOT, "%.1f", ms);
    }

    /** The number of spikes with a pulse at {@link #FIRST_PULSE_AT_MS} and, if {@code second} is not 0, another after {@code interval}. */
    private static int spikes(MotoneuronMembraneModel m, double first, double second, double interval) {
        m.reset();
        double t2 = FIRST_PULSE_AT_MS + interval;
        m.setInjection(t -> (t >= FIRST_PULSE_AT_MS && t < FIRST_PULSE_AT_MS + PULSE_MS ? first : 0)
                + (second != 0 && t >= t2 && t < t2 + PULSE_MS ? second : 0), null);
        int n = 0;
        double end = t2 + 30;
        for (int i = 0; i * STEP_MS <= end; i++) {
            double t = i * STEP_MS;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                m.fireSoma(m.somaSpikeTime());
                n++;
            }
            m.checkPersistentInwardCurrent(t);
        }
        m.setInjection(null, null);
        return n;
    }

    /** The smallest 1 ms pulse that fires the unit at rest, by bisection to 0.01 nA. */
    private static double pulseThreshold(MotoneuronMembraneModel m) {
        double low = 0;
        double high = 400;
        if (spikes(m, high, 0, 0) == 0) {
            return Double.NaN;
        }
        while (high - low > 0.01) {
            double mid = (low + high) / 2;
            if (spikes(m, mid, 0, 0) > 0) {
                high = mid;
            } else {
                low = mid;
            }
        }
        return high;
    }

    /** The shortest interval between the starts of the pulses, in steps of 0.5 ms from 2 ms, at which the unit fires twice. */
    private static double shortestInterval(MotoneuronMembraneModel m, double first, double second) {
        if (spikes(m, first, 0, 0) != 1) {
            return Double.NaN;
        }
        for (double interval = 2; interval <= LONGEST_INTERVAL_MS; interval += 0.5) {
            if (spikes(m, first, second, interval) >= 2) {
                return interval;
            }
        }
        return Double.NaN;
    }

    /** The motoneurons {@link #UNITS} of the tibialis anterior of A11 with the two factors on the three rows of gKQ. */
    static Motoneuron[] motoneurons(double alpha, double gmax) throws Exception {
        JsonMapper mapper = JsonMapper.builder().build();
        JsonNode root = mapper.readTree(Files.readAllBytes(Path.of("..", "scenarios", "legacy-trapezoid-ta.json")));
        JsonNode tables = root.get("legacy").get("tables");
        for (String row : new String[] {"gKQ-S", "gKQ-FR", "gKQ-FF"}) {
            RecruitmentRateSurveyTest.scale(tables, "MARKOV_TYPE", row, "ALPHA", alpha);
            RecruitmentRateSurveyTest.scale(tables, "MARKOV_TYPE", row, "GMAX", gmax);
        }
        Scenario scenario = new JsonCodec().fromBytes(mapper.writeValueAsBytes(root), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setStep(STEP_MS);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(scenario.seed());
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        Motoneuron[] found = new Motoneuron[UNITS.length];
        for (Neuron[] nucleus : neurons) {
            if (nucleus == null) {
                continue;
            }
            for (Neuron neuron : nucleus) {
                if (neuron instanceof Motoneuron mn && "TA".equals(mn.getCdNucleus())) {
                    for (int i = 0; i < UNITS.length; i++) {
                        if (mn.getIndex() == UNITS[i]) {
                            found[i] = mn;
                        }
                    }
                }
            }
        }
        for (Motoneuron mn : found) {
            if (mn == null) {
                throw new IllegalStateException("a unit of " + java.util.Arrays.toString(UNITS) + " is missing");
            }
        }
        return found;
    }
}
