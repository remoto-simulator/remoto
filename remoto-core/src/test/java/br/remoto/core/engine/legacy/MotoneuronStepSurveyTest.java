package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.neuron.MotoneuronMembraneModel;
import br.remoto.core.model.random.Rng;
import br.remoto.core.protocol.MotoneuronCharacterization;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The measurement behind the step table of the two motoneuron membranes in {@code MODEL-NOTES.md},
 * section 2 (issue #47): the isolated motoneurons of the soleus of the public scenario
 * {@code legacy-bistability}, built by the factory of the engine, characterised at five
 * integration steps with each membrane, and the pulse one with each rule of its calcium current.
 *
 * <p>It asserts nothing: it writes the table to the file named by {@code -Dremoto.step.survey=FILE}
 * and is skipped without it. What is a defect is pinned by {@link MotoneuronStepTest}.
 */
@EnabledIfSystemProperty(named = "remoto.step.survey", matches = ".+")
class MotoneuronStepSurveyTest {

    static final double[] STEPS = {0.1, 0.05, 0.025, 0.0125, 0.00625};
    /** The first slow unit, a fast fatigue-resistant one in the middle of its range and the last fast one. */
    static final int[] UNITS = {1, 825, 900};
    /** The pulse membrane with the calcium rule "sustained"; without the suffix the rule is "original". */
    private static final String SUSTAINED = ", sustained";
    private static final String[] MODELS = {ReMoto.mnModelPulse, ReMoto.mnModelPulse + SUSTAINED, ReMoto.mnModelContinuous};

    @Test
    void survey() throws Exception {
        StringBuilder out = new StringBuilder();
        for (double gammaCa : new double[] {0.3, 0.05}) {
            for (int unit : UNITS) {
                for (String model : MODELS) {
                    out.append(table(model, gammaCa, unit));
                }
            }
        }
        out.append(trains());
        Files.writeString(Path.of(System.getProperty("remoto.step.survey")), out.toString());
    }

    /** The spike trains behind the rates: how many spikes, and the intervals in the measured stretch. */
    private static String trains() throws Exception {
        StringBuilder out = new StringBuilder("\n## spike trains under a 1000 ms current step, intervals after 200 ms\n");
        out.append("model | gammaCa | unit | current (nA) | step | spikes | shortest, median, longest interval (ms) | lowest and highest soma potential after 200 ms (mV)\n");
        for (double gammaCa : new double[] {0.3, 0.05}) {
            for (int unit : UNITS) {
                for (String model : MODELS) {
                    double rheobase = measure(model, gammaCa, unit, STEPS[STEPS.length - 1], Double.NaN).get("rheobase (nA)");
                    for (double factor : new double[] {1.1, 1.5, 2, 3, 5}) {
                        for (double step : STEPS) {
                            MotoneuronMembraneModel m = motoneuron(model, gammaCa, unit, step).membrane();
                            m.reset();
                            double current = factor * rheobase;
                            m.setInjection(t -> current, null);
                            List<Double> spikes = new ArrayList<>();
                            double top = Double.NEGATIVE_INFINITY;
                            double bottom = Double.POSITIVE_INFINITY;
                            for (int i = 0; i * step <= 1000; i++) {
                                double t = i * step;
                                m.stepDendrite(t);
                                if (m.stepSoma(t)) {
                                    m.fireSoma(m.somaSpikeTime());
                                    spikes.add(m.somaSpikeTime());
                                }
                                m.checkPersistentInwardCurrent(t);
                                if (t >= 200) {
                                    top = Math.max(top, m.vs());
                                    bottom = Math.min(bottom, m.vs());
                                }
                            }
                            List<Double> isi = new ArrayList<>();
                            for (int i = 1; i < spikes.size(); i++) {
                                if (spikes.get(i - 1) >= 200) {
                                    isi.add(spikes.get(i) - spikes.get(i - 1));
                                }
                            }
                            isi.sort(null);
                            out.append(String.format(Locale.ROOT, "%s | %.2f | %d | %.4f | %s | %d | %s | %.2f to %.2f%n", model, gammaCa,
                                    unit, current, step, spikes.size(), isi.isEmpty() ? "-" : String.format(Locale.ROOT,
                                            "%.3f, %.3f, %.3f", isi.get(0), isi.get(isi.size() / 2), isi.get(isi.size() - 1)), bottom, top));
                        }
                    }
                }
            }
        }
        return out.toString();
    }

    /** One motoneuron of the soleus of the scenario, with the membrane and the step given. */
    static Motoneuron motoneuron(String model, double gammaCa, int unit, double stepMs) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "legacy-bistability.json")), Scenario.class);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setCdMotoneuronModel(model.replace(SUSTAINED, ""));
        conf.setMiscellaneous(ReMoto.gammaCa, gammaCa);
        conf.setStep(stepMs);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(scenario.seed());
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        for (Neuron[] nucleus : neurons) {
            if (nucleus == null) {
                continue;
            }
            for (Neuron neuron : nucleus) {
                if (neuron instanceof Motoneuron mn && "SOL".equals(mn.getCdNucleus()) && mn.getIndex() == unit) {
                    if (model.endsWith(SUSTAINED)) {
                        ((MotoneuronMembrane) mn.membrane()).setCalciumSustained(true);
                    }
                    return mn;
                }
            }
        }
        throw new IllegalStateException("no motoneuron " + unit + " in the soleus");
    }

    /** The quantities of one motoneuron at one step; the currents are the same at every step. */
    static Map<String, Double> measure(String model, double gammaCa, int unit, double stepMs, double rheobaseRef)
            throws Exception {
        Motoneuron mn = motoneuron(model, gammaCa, unit, stepMs);
        MotoneuronMembraneModel membrane = mn.membrane();
        MotoneuronCharacterization c = new MotoneuronCharacterization(() -> membrane, stepMs);
        Map<String, Double> q = new LinkedHashMap<>();
        q.put("threshold (mV)", membrane.threshold());
        q.put("input resistance (MOhm)", c.inputResistance());
        q.put("time constant (ms)", c.timeConstant());
        q.put("rheobase (nA)", c.rheobase(60, 0.0002));
        double[] ahp = c.afterHyperpolarization(60, 1, 400);
        q.put("AHP amplitude (mV)", ahp[0]);
        q.put("AHP duration (ms)", ahp[1]);
        if (!Double.isNaN(rheobaseRef)) {
            for (double factor : new double[] {1.1, 1.5, 2, 3}) {
                q.put(String.format(Locale.ROOT, "rate at %.1f x rheobase (spikes/s)", factor),
                        c.firingRate(factor * rheobaseRef));
            }
        }
        return q;
    }

    private static String table(String model, double gammaCa, int unit) throws Exception {
        double finest = STEPS[STEPS.length - 1];
        double rheobaseRef = measure(model, gammaCa, unit, finest, Double.NaN).get("rheobase (nA)");
        List<Map<String, Double>> rows = new ArrayList<>();
        for (double step : STEPS) {
            rows.add(measure(model, gammaCa, unit, step, rheobaseRef));
        }
        StringBuilder out = new StringBuilder();
        out.append(String.format(Locale.ROOT, "%n## %s, gammaCa %.2f, soleus unit %d (currents from the rheobase at %s ms: %.4f nA)%n",
                model, gammaCa, unit, finest, rheobaseRef));
        out.append("quantity");
        for (double step : STEPS) {
            out.append(" | ").append(step);
        }
        out.append(" | order | error at 0.05 (%)\n");
        for (String name : rows.get(rows.size() - 1).keySet()) {
            out.append(name);
            double[] v = new double[STEPS.length];
            for (int i = 0; i < STEPS.length; i++) {
                v[i] = rows.get(i).get(name);
                out.append(String.format(Locale.ROOT, " | %.6f", v[i]));
            }
            // apparent order from the three finest steps; error of the default step against the finest
            double d1 = Math.abs(v[2] - v[3]);
            double d2 = Math.abs(v[3] - v[4]);
            double order = d1 > 0 && d2 > 0 ? Math.log(d1 / d2) / Math.log(2) : Double.NaN;
            double error = v[4] != 0 ? 100 * (v[1] - v[4]) / v[4] : Double.NaN;
            out.append(String.format(Locale.ROOT, " | %.2f | %.4f%n", order, error));
        }
        return out.toString();
    }
}
