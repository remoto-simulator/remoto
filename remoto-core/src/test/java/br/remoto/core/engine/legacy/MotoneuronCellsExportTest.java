package br.remoto.core.engine.legacy;

import br.remoto.core.model.channel.PulseChannel;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The table of values that the motoneuron of ReMoto takes to the NEURON simulator (issue #218): three
 * units of the soleus of a public scenario, read from the membranes that the factory of the engine
 * builds, and not typed. {@code python/neuron/README.md} says how it is used.
 *
 * <p>It asserts nothing: it writes the file named by {@code -Dremoto.neuron.cells=FILE}, from the scenario
 * file {@code -Dremoto.neuron.scenario=FILE}, which {@code python/neuron/scenario.py} writes, and is skipped
 * without the first.
 */
@EnabledIfSystemProperty(named = "remoto.neuron.cells", matches = ".+")
class MotoneuronCellsExportTest {

    /** The first slow unit, a fast fatigue-resistant one in the middle of its range and the last fast one. */
    static final int[] UNITS = {1, 825, 900};

    @Test
    void export() throws Exception {
        byte[] file = Files.readAllBytes(Path.of(System.getProperty("remoto.neuron.scenario")));
        Scenario scenario = new JsonCodec().fromBytes(file, Scenario.class);
        JsonNode model = new ObjectMapper().readTree(file).get("origin").get("model");

        List<Map<String, Object>> cells = new ArrayList<>();
        for (String calcium : new String[] {"none", "sustained"}) {
            Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
            if ("sustained".equals(calcium)) {
                conf.setPersistentCalcium("sustained");
            }
            Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
            Rng.seed(scenario.seed());
            try {
                new NetworkFactory().createNeurons(conf, neurons);
            } finally {
                Rng.reset();
            }
            for (int unit : UNITS) {
                cells.add(cell(find(neurons, unit), unit, calcium));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scenario", "maximal-contraction-triceps");
        out.put("profile", model.get("name").asString() + ", version " + model.get("version").asInt());
        out.put("nucleus", "SOL");
        out.put("cells", cells);
        Files.write(Path.of(System.getProperty("remoto.neuron.cells")),
                new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsBytes(out));
    }

    private static Motoneuron find(Neuron[][] neurons, int unit) {
        for (Neuron[] nucleus : neurons) {
            if (nucleus == null) {
                continue;
            }
            for (Neuron neuron : nucleus) {
                if (neuron instanceof Motoneuron mn && "SOL".equals(mn.getCdNucleus()) && mn.getIndex() == unit) {
                    return mn;
                }
            }
        }
        throw new IllegalStateException("no motoneuron " + unit + " in the soleus");
    }

    private static Map<String, Object> cell(Motoneuron mn, int unit, String calcium) throws Exception {
        MotoneuronMembrane m = (MotoneuronMembrane) mn.membrane();
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("unit", unit);
        c.put("calcium", calcium);
        // potentials in mV from rest, conductances in uS, capacitances in nF, rates in 1/ms, times in ms
        c.put("threshold", m.threshold());
        c.put("capacitanceSoma", m.capacitanceSoma());
        c.put("capacitanceDend", m.capacitanceDend());
        c.put("gLeakSoma", m.gLeakSoma());
        c.put("gLeakDend", m.gLeakDend());
        c.put("gCoupling", m.gCoupling());
        c.put("sodium", channel(m.na(), "m", "h"));
        c.put("fastPotassium", channel(m.kf(), "gate"));
        c.put("slowPotassium", channel(m.ks(), "gate"));
        if (!"none".equals(calcium)) {
            c.put("thresholdCa", m.thresholdCa());
            c.put("persistentCalcium", channel(m.ca(), "gate"));
        }
        c.put("dendriticExcitation", synapse(m.dendExcit()));
        return c;
    }

    private static Map<String, Object> channel(PulseChannel channel, String... gates) throws Exception {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("gmax", read(PulseChannel.class, "gmax", channel));
        c.put("e", read(PulseChannel.class, "e", channel));
        c.put("pulse", read(PulseChannel.class, "pulseDuration", channel));
        for (String gate : gates) {
            Object g = read(channel.getClass(), gate, channel);
            String suffix = "gate".equals(gate) ? "" : gate.toUpperCase(java.util.Locale.ROOT);
            c.put("alpha" + suffix, read(g.getClass(), "alpha", g));
            c.put("beta" + suffix, read(g.getClass(), "beta", g));
        }
        return c;
    }

    /** The kinetics of the group; how strong the synapses are belongs to the protocol of the comparison. */
    private static Map<String, Object> synapse(SynapseGroup group) throws Exception {
        Map<String, Object> c = new LinkedHashMap<>();
        double tauOn = (double) read(SynapseGroup.class, "tauOn", group);
        double tauOff = (double) read(SynapseGroup.class, "tauOff", group);
        double rInf = (double) read(SynapseGroup.class, "rInf", group);
        c.put("e", read(SynapseGroup.class, "e", group));
        c.put("pulse", read(SynapseGroup.class, "pulseDuration", group));
        c.put("alphaTmax", rInf / tauOn);
        c.put("beta", 1 / tauOff);
        return c;
    }

    private static Object read(Class<?> type, String name, Object from) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }
}
