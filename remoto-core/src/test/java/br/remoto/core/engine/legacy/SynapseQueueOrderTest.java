package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The order in which each group of synapses starts the spikes it received, through the settings of a
 * scenario ("synapseQueueOrder", issue #172, engine {@code sqo1}). In the original a group starts them
 * in the order they were fired, so in a group with two delays a spike through the short one waits for
 * one fired before it through the long one. Checked here: the choice is read and stays in the settings
 * only when it is not the original's; an unknown one is refused; and, built, the groups of the full
 * model with two delays on one compartment (0.3 ms and the 4.3 to 5 ms of the group II interneurons)
 * take the spikes in the order of their arrival only with the choice. The queue itself is checked in
 * {@link TractSynapticDelayTest}.
 */
class SynapseQueueOrderTest {

    /** A public scenario with groups of two delays: the group II interneurons on the motoneurons. */
    private static final String FULL = "modelo-completo";

    @Test
    void theChoiceStaysInTheSettingsOnlyWhenItIsNotTheOriginal() throws Exception {
        LegacyConfig base = config();
        assertThat(LegacyConfigurations.load(base).getSynapseQueueOrder()).isEqualTo("fired");
        assertThat(stored(base)).doesNotContainKey("synapseQueueOrder");

        LegacyConfig arrival = with(base, "arrival");
        assertThat(LegacyConfigurations.load(arrival).getSynapseQueueOrder()).isEqualTo("arrival");
        assertThat(stored(arrival)).containsEntry("synapseQueueOrder", "arrival");

        LegacyConfig fired = with(base, "fired");
        assertThat(stored(fired)).doesNotContainKey("synapseQueueOrder");
    }

    @Test
    void anUnknownChoiceIsRefused() throws Exception {
        assertThatThrownBy(() -> LegacyConfigurations.load(with(config(), "spike")))
                .hasStackTraceContaining("ordem desconhecida da fila das sinapses: spike");
        assertThat(LegacySettings.KEYS).contains("synapseQueueOrder");
    }

    @Test
    void onlyWithTheChoiceDoTheGroupsWithTwoDelaysTakeTheSpikesAsTheyArrive() throws Exception {
        List<SynapseGroup> original = groups(build(config()));
        List<SynapseGroup> arrival = groups(build(with(config(), "arrival")));
        assertThat(arrival).hasSameSizeAs(original);

        int mixed = 0;
        for (int i = 0; i < original.size(); i++) {
            if (delays(original.get(i)).size() > 1) {
                mixed++;
            }
            assertThat(original.get(i).ordersByArrival()).as("group %d", i).isFalse();
            assertThat(arrival.get(i).ordersByArrival()).as("group %d", i).isTrue();
        }
        // the dendrites of the motoneurons of the four muscles that the group II interneurons reach
        assertThat(mixed).isPositive();
    }

    // ----------------------------------------------------------------- support

    private static TreeSet<Double> delays(SynapseGroup group) {
        TreeSet<Double> out = new TreeSet<>();
        for (Synapse s : group.synapses()) {
            out.add(s.delay());
        }
        return out;
    }

    /** The four groups of every spinal neuron of the network, in the order of the network. */
    private static List<SynapseGroup> groups(Simulation sim) {
        List<SynapseGroup> out = new ArrayList<>();
        for (Neuron[] pool : sim.getNeurons()) {
            for (int j = 0; pool != null && j < pool.length; j++) {
                if (pool[j] instanceof SpinalNeuron n) {
                    for (SynapseGroup g : new SynapseGroup[] {n.getDendExcitSynapses(), n.getDendInhibSynapses(),
                            n.getSomaExcitSynapses(), n.getSomaInhibSynapses()}) {
                        if (g != null && !g.synapses().isEmpty()) {
                            out.add(g);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** The network of the scenario built up to its synapses, as a run builds it. */
    private static Simulation build(LegacyConfig config) throws Exception {
        Configuration conf = LegacyConfigurations.load(config);
        conf.setTFin(10);
        conf.setStep(0.05);
        conf.setStoreResults(false);
        conf.setStoreSignals(false);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "synapse queue order");
        Rng.seed(1);
        try {
            sim.createNetwork();
            sim.createJoint();
            sim.resetMuscles(0.05);
            sim.createInputs();
            sim.createStimulation();
            sim.createSynapses();
        } finally {
            Rng.reset();
        }
        return sim;
    }

    private static Map<String, Object> stored(LegacyConfig config) throws Exception {
        return LegacyConfigurations.store(LegacyConfigurations.load(config), config).settings();
    }

    private static LegacyConfig config() throws Exception {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", FULL + ".json")), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig base, String order) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put("synapseQueueOrder", order);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
