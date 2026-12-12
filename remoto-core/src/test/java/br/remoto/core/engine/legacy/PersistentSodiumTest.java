package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.ContinuousMotoneuronMembrane;
import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The somatic persistent sodium of the continuous-kinetics membrane, per type of motoneuron
 * (scenario settings "persistentSodium", issue #79). The scenario is the public one with that
 * membrane: the soleus with 800 S, 50 FR and 50 FF motoneurons.
 *
 * <p>The last motoneuron of a type and the first of the next have the same soma: the geometry of
 * the types is joined at their boundary. So the ratio of their persistent sodium conductances is the
 * ratio of the two densities, which is how these tests read the gradient without the soma area.
 */
class PersistentSodiumTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "bistability-spasticity.json");

    /**
     * The default runs over the whole published range in each type, so it starts over at the first
     * motoneuron of each type: the largest S has 0.67 mS/cm², the smallest FR 0.43. This is the
     * behaviour the engine had with the range fixed in the code, kept as the default until the
     * decision of issue #79.
     */
    @Test
    void theDefaultStartsOverAtTheFirstMotoneuronOfEachType() throws Exception {
        Map<String, List<Double>> g = conductances(Map.of());

        assertThat(first(g, ReMoto.FR) / last(g, ReMoto.S)).isCloseTo(0.43 / 0.67, within(1e-9));
        assertThat(first(g, ReMoto.FF) / last(g, ReMoto.FR)).isCloseTo(0.43 / 0.67, within(1e-9));
    }

    /** Ranges that meet at the boundaries of the types make the gradient run along the pool. */
    @Test
    void rangesThatMeetAtTheBoundariesRunAlongThePool() throws Exception {
        Map<String, List<Double>> g = conductances(Map.of(
                "SOL:S", range(0.43, 0.55), "SOL:FR", range(0.55, 0.61), "SOL:FF", range(0.61, 0.67)));

        assertThat(first(g, ReMoto.FR) / last(g, ReMoto.S)).isCloseTo(1, within(1e-9));
        assertThat(first(g, ReMoto.FF) / last(g, ReMoto.FR)).isCloseTo(1, within(1e-9));
    }

    /**
     * The default written out gives the very conductances of a scenario without the setting, bit
     * for bit, and so does the engine of before: 0.43 / 1000 and 0.67 / 1000 are the doubles 0.00043
     * and 0.00067 it had in the code.
     */
    @Test
    void theDefaultWrittenOutGivesTheSameConductancesBitForBit() throws Exception {
        Map<String, Object> defaults = Map.of("SOL:S", range(0.43, 0.67), "SOL:FR", range(0.43, 0.67),
                "SOL:FF", range(0.43, 0.67));

        assertThat(conductances(defaults)).isEqualTo(conductances(Map.of()));
        assertThat(0.43 / 1000).isEqualTo(0.00043);
        assertThat(0.67 / 1000).isEqualTo(0.00067);
    }

    /** A type changes its own motoneurons and no other; a field left out keeps the default. */
    @Test
    void aTypeChangesOnlyItsOwnMotoneurons() throws Exception {
        Map<String, List<Double>> before = conductances(Map.of());
        Map<String, List<Double>> doubled = conductances(Map.of("SOL:FR", range(0.86, 1.34)));
        Map<String, List<Double>> onlyTheEnd = conductances(Map.of("SOL:FR", Map.of("to", 1.34)));

        assertThat(doubled.get(ReMoto.S)).isEqualTo(before.get(ReMoto.S));
        assertThat(doubled.get(ReMoto.FF)).isEqualTo(before.get(ReMoto.FF));
        assertThat(doubled.get(ReMoto.FR)).isEqualTo(before.get(ReMoto.FR).stream().map(x -> 2 * x).toList());
        assertThat(onlyTheEnd.get(ReMoto.FR).get(0)).as("the first FR keeps the default")
                .isEqualTo(before.get(ReMoto.FR).get(0));
        assertThat(last(onlyTheEnd, ReMoto.FR)).isEqualTo(last(doubled, ReMoto.FR));
    }

    /** The editor writes only a type that departs from the default, with both ends, and reads it back. */
    @Test
    void theSettingsKeepOnlyATypeThatDepartsFromTheDefault() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(LegacyConfigurations.store(conf, original).settings())
                .as("a scenario that never touched it saves what it used to")
                .doesNotContainKey(LegacySettings.PERSISTENT_SODIUM);

        motoneuron(conf, ReMoto.FR).setPersistentSodium2(0.8);
        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings().get(LegacySettings.PERSISTENT_SODIUM))
                .isEqualTo(Map.of("SOL:FR", Map.of("from", 0.43, "to", 0.8)));
        NeuronVO again = motoneuron(LegacyConfigurations.load(stored), ReMoto.FR);
        assertThat(again.getPersistentSodium1()).isEqualTo(0.43);
        assertThat(again.getPersistentSodium2()).isEqualTo(0.8);
    }

    @Test
    void aNegativeConductanceIsRefused() {
        NeuronVO neuron = new NeuronVO();
        assertThatThrownBy(() -> neuron.setPersistentSodium1(-0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setPersistentSodium2(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Map<String, Object> range(double from, double to) {
        return Map.of("from", from, "to", to);
    }

    private static double first(Map<String, List<Double>> g, String type) {
        return g.get(type).get(0);
    }

    private static double last(Map<String, List<Double>> g, String type) {
        return g.get(type).get(g.get(type).size() - 1);
    }

    private static NeuronVO motoneuron(Configuration conf, String type) {
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            if (type.equals(((NeuronVO) o).getType())) {
                return (NeuronVO) o;
            }
        }
        throw new IllegalStateException("no " + type + " in the soleus");
    }

    private static LegacyConfig config(Map<String, Object> sodium) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        if (sodium.isEmpty()) {
            return config;
        }
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(LegacySettings.PERSISTENT_SODIUM, sodium);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    /** The persistent sodium conductance (uS) of the motoneurons of the soleus, type by type, in order. */
    private static Map<String, List<Double>> conductances(Map<String, Object> sodium) throws Exception {
        Configuration conf = LegacyConfigurations.load(config(sodium));
        assertThat(conf.getCdMotoneuronModel()).isEqualTo(ReMoto.mnModelContinuous);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(1);
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        List<Motoneuron> soleus = new ArrayList<>();
        for (Neuron[] nucleus : neurons) {
            for (Neuron neuron : nucleus == null ? new Neuron[0] : nucleus) {
                if (neuron instanceof Motoneuron mn && ReMoto.SOL.equals(mn.getCdNucleus())) {
                    soleus.add(mn);
                }
            }
        }
        soleus.sort(Comparator.comparingInt(Neuron::getIndex));
        Map<String, List<Double>> g = new LinkedHashMap<>();
        for (Motoneuron mn : soleus) {
            g.computeIfAbsent(mn.getType(), t -> new ArrayList<>())
                    .add(((ContinuousMotoneuronMembrane) mn.membrane()).gNapBar());
        }
        assertThat(g.keySet()).containsExactlyInAnyOrder(ReMoto.S, ReMoto.FR, ReMoto.FF);
        return g;
    }
}
