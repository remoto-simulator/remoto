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
import java.util.List;
import java.util.TreeSet;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * One queue per delay in a group of synapses with more than one delay (issue #172, engine
 * {@code sqo2}). In the original a group keeps one queue in the order the spikes were fired, so in a
 * group with two delays a spike through the short one waited for one fired before it through the long
 * one. Checked here: in the full model only the groups with two delays on one compartment (0.3 ms and
 * the 4.3 to 5 ms of the group II interneurons) let a spike start before one fired earlier through
 * another delay; in such a group the short one no longer waits, and the long one still starts when it
 * arrives; and a group with one delay keeps the queue of the original, which a single queue by arrival
 * would not be.
 */
class SynapseQueuePerDelayTest {

    /** A public scenario with groups of two delays: the group II interneurons on the motoneurons. */
    private static final String FULL = "legacy-full-model";

    @Test
    void onlyTheGroupsWithTwoDelaysKeepAQueuePerDelay() throws Exception {
        int mixed = 0, single = 0;
        for (SynapseGroup g : groups(build())) {
            boolean twoDelays = delays(g).size() > 1;
            assertThat(g.ordersByArrival()).as("a group with delays %s", delays(g)).isEqualTo(twoDelays);
            if (twoDelays) {
                mixed++;
            } else {
                single++;
            }
        }
        // the dendrites of the motoneurons that the group II interneurons reach, and every other group
        assertThat(mixed).isPositive();
        assertThat(single).isGreaterThan(mixed);
    }

    @Test
    void withTwoDelaysASpikeThroughTheShortOneNoLongerWaits() {
        // a spike at 0 ms through 5 ms (a group II interneuron) and one at 1 ms through 0.3 ms: in the
        // original the second started with the first, at 5 ms
        Consumer<SynapseGroup> spikes = g -> {
            g.receiveSpike(0.0, g.synapse("slow"));
            g.receiveSpike(1.0, g.synapse("fast"));
        };
        SynapseGroup group = group(false);
        assertThat(group.ordersByArrival()).isTrue();
        double[] g = sample(group, 6, spikes);
        assertThat(g[at(1.25)]).isZero();
        assertThat(g[at(1.5)]).isPositive();
        // and the one through 5 ms starts when it arrives
        assertThat(g[at(5.1)]).isGreaterThan(g[at(4.95)]);
    }

    @Test
    void withOneDelayTheGroupKeepsTheQueueOfTheOriginal() {
        SynapseGroup original = group(true);
        assertThat(original.ordersByArrival()).isFalse();
        // spikes of the same step delivered in the order of the neurons, not of their instants, as the
        // interneurons deliver them: at the half step 1.325 ms the second has arrived and the first not
        Consumer<SynapseGroup> spikes = g -> {
            g.receiveSpike(1.03, g.synapse("a"));
            g.receiveSpike(1.01, g.synapse("b"));
            g.receiveSpike(1.04, g.synapse("c"));
            g.receiveSpike(2.02, g.synapse("b"));
            g.receiveSpike(2.00, g.synapse("a"));
        };
        double[] fired = sample(original, 4, spikes);
        SynapseGroup byArrival = group(true);
        byArrival.orderByArrival();
        // a single queue by arrival starts the second first, and the conductance is another
        assertThat(sample(byArrival, 4, spikes)).isNotEqualTo(fired);
        assertThat(fired[at(1.325)]).isZero();
    }

    // ----------------------------------------------------------------- support

    /** With {@code oneDelay} three synapses at 0.3 ms ("a", "b", "c"); without, 5 ms ("slow") and 0.3 ms ("fast"). */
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

    /**
     * The conductance of a group every 0.025 ms, the steps of 0.05 ms and their middles, at which the
     * Runge-Kutta asks for it, from 0 to {@code until} ms.
     */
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

    /** The four groups of every spinal neuron of the network that have synapses, in the order of the network. */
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

    /** The network of the full model built up to its synapses, as a run builds it. */
    private static Simulation build() throws Exception {
        LegacyConfig config = LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", FULL + ".json")), Scenario.class).legacy());
        Configuration conf = LegacyConfigurations.load(config);
        conf.setTFin(10);
        conf.setStep(0.05);
        conf.setStoreResults(false);
        conf.setStoreSignals(false);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "synapse queue per delay");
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
}
