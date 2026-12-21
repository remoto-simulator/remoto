package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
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
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The order in which each group of synapses starts the spikes it received, through the settings of a
 * scenario ("synapseQueueOrder", issue #172, engine {@code sqo1}). In the original a group keeps one
 * queue in the order the spikes were fired, so in a group with two delays a spike through the short one
 * waits for one fired before it through the long one; with "arrival" the group keeps one queue per
 * delay. Checked here: the choice is read and stays in the settings only when it is not the original's;
 * an unknown one is refused; built, only with the choice do the groups of the full model, among them
 * those with two delays on one compartment (0.3 ms and the 4.3 to 5 ms of the group II interneurons),
 * let a spike start before one fired earlier through another delay; in a group with two delays the
 * short one no longer waits; and with one delay the queues per delay give the conductance of the
 * original to the bit, where a single queue by arrival does not.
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

    @Test
    void withTwoDelaysASpikeThroughTheShortOneNoLongerWaits() {
        // a spike at 0 ms through 5 ms (a group II interneuron) and one at 1 ms through 0.3 ms
        Consumer<SynapseGroup> spikes = g -> {
            g.receiveSpike(0.0, g.synapse("slow"));
            g.receiveSpike(1.0, g.synapse("fast"));
        };
        double[] original = conductances(false, false, 6, spikes);
        double[] perDelay = conductances(true, false, 6, spikes);
        assertThat(original[at(1.5)]).isZero();
        assertThat(perDelay[at(1.5)]).isPositive();
        // and the one through 5 ms still starts at 5 ms, when both start in the original
        assertThat(original[at(4.95)]).isZero();
        assertThat(perDelay[at(5.1)]).isGreaterThan(perDelay[at(4.95)]);
    }

    @Test
    void withOneDelayTheQueuesPerDelayAreTheOriginalToTheBit() {
        // spikes of the same step delivered in the order of the neurons, not of their instants, as the
        // interneurons deliver them: at the half step 1.325 ms the second has arrived and the first not
        Consumer<SynapseGroup> spikes = g -> {
            g.receiveSpike(1.03, g.synapse("a"));
            g.receiveSpike(1.01, g.synapse("b"));
            g.receiveSpike(1.04, g.synapse("c"));
            g.receiveSpike(2.02, g.synapse("b"));
            g.receiveSpike(2.00, g.synapse("a"));
        };
        double[] original = conductances(false, true, 4, spikes);
        assertThat(conductances(true, true, 4, spikes)).containsExactly(original);
        // a single queue by arrival starts the second first, and the conductance is another
        assertThat(arrivalOrder(spikes)).isNotEqualTo(original);
    }

    // ----------------------------------------------------------------- support

    /**
     * The conductance of a group every 0.025 ms, the steps of 0.05 ms and their middles, at which the
     * Runge-Kutta asks for it, from 0 to {@code until} ms. With {@code oneDelay} three synapses at 0.3 ms ("a", "b", "c"); without,
     * one at 5 ms ("slow") and one at 0.3 ms ("fast").
     */
    private static double[] conductances(boolean perDelay, boolean oneDelay, double until, Consumer<SynapseGroup> spikes) {
        SynapseGroup group = group(oneDelay);
        if (perDelay) {
            group.queuePerDelay();
        }
        return sample(group, until, spikes);
    }

    private static double[] arrivalOrder(Consumer<SynapseGroup> spikes) {
        SynapseGroup group = group(true);
        group.orderByArrival();
        return sample(group, 4, spikes);
    }

    private static SynapseGroup group(boolean oneDelay) {
        SynapseGroup group = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
        if (oneDelay) {
            group.add("a", 0.6, 0.3, SynapticDynamics.NONE);
            group.add("b", 0.25, 0.3, SynapticDynamics.NONE);
            group.add("c", 0.9, 0.3, SynapticDynamics.NONE);
        } else {
            group.add("slow", 0.6, 5.0, SynapticDynamics.NONE);
            group.add("fast", 0.6, 0.3, SynapticDynamics.NONE);
        }
        return group;
    }

    private static double[] sample(SynapseGroup group, double until, Consumer<SynapseGroup> spikes) {
        spikes.accept(group);
        double[] out = new double[at(until) + 1];
        for (int i = 0; i < out.length; i++) {
            out[i] = group.value(i * 0.025);
        }
        return out;
    }

    private static int at(double t) {
        return (int) Math.round(t / 0.025);
    }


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
