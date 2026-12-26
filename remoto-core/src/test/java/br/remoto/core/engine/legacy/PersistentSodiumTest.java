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
import static org.assertj.core.api.Assertions.withinPercentage;

/**
 * The somatic persistent sodium of the continuous-kinetics membrane, per type of motoneuron
 * (scenario settings "persistentSodium", issue #79). The scenario is the public one with that
 * membrane: the soleus with 800 S, 50 FR and 50 FF motoneurons.
 *
 * <p>The last motoneuron of a type and the first of the next have the same soma: the geometry of
 * the types is joined at their boundary. So the ratio of their persistent sodium conductances is the
 * ratio of the two densities, which is how these tests read the gradient without the soma area. A
 * ratio does not see a factor common to every motoneuron: {@link #theConductanceIsTheDensityTimesTheSomaArea}
 * and {@link #theFastAndThePersistentSodiumShareTheSoma} read the value itself, and fail in the engines
 * before {@code nap1}, in which every conductance was 1e8 times too small (issue #221).
 */
class PersistentSodiumTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "legacy-bistability.json");
    private static final int POOL = 900;

    /**
     * The default runs along the pool, as in the NERLab set of MyoGen (engine gnp1): from the
     * largest S to the smallest FR it goes one position further, and the values of each type are
     * those of where it starts and ends in the pool.
     */
    @Test
    void theDefaultRunsAlongThePool() throws Exception {
        Map<String, List<Double>> g = conductances(Map.of());

        assertThat(first(g, ReMoto.FR) / last(g, ReMoto.S)).isCloseTo(along(800) / along(799), within(1e-9));
        assertThat(first(g, ReMoto.FF) / last(g, ReMoto.FR)).isCloseTo(along(850) / along(849), within(1e-9));

        Configuration conf = LegacyConfigurations.load(config(Map.of()));
        assertThat(ends(motoneuron(conf, ReMoto.S))).containsExactly(0.43, along(799));
        assertThat(ends(motoneuron(conf, ReMoto.FR))).containsExactly(along(800), along(849));
        assertThat(ends(motoneuron(conf, ReMoto.FF))).containsExactly(along(850), 0.67);
    }

    /**
     * The conductance (uS) is the density (mS/cm²) times the lateral area of the soma of the table (a
     * cylinder, µm): 0.43 mS/cm² in the 77.5 by 77.5 µm of the first S is 0.081 uS.
     */
    @Test
    void theConductanceIsTheDensityTimesTheSomaArea() throws Exception {
        Map<String, List<Double>> g = conductances(Map.of());
        NeuronVO s = motoneuron(LegacyConfigurations.load(config(Map.of())), ReMoto.S);
        double um2ToCm2 = 1e-8;
        double mSToUS = 1e3;

        assertThat(first(g, ReMoto.S)).isCloseTo(
                0.43 * mSToUS * Math.PI * s.getDsoma1() * s.getLsoma1() * um2ToCm2, withinPercentage(1e-6));
        assertThat(last(g, ReMoto.S)).isCloseTo(
                along(799) * mSToUS * Math.PI * s.getDsoma2() * s.getLsoma2() * um2ToCm2, withinPercentage(1e-6));
        assertThat(first(g, ReMoto.S)).isCloseTo(0.0811, within(0.0001));
    }

    /** Both sodium currents are of the soma, so their conductances are in the ratio of their densities, 0.43 to 30 mS/cm². */
    @Test
    void theFastAndThePersistentSodiumShareTheSoma() throws Exception {
        ContinuousMotoneuronMembrane first = membranes(Map.of()).get(ReMoto.S).get(0);

        assertThat(first.gNapBar() / first.gNaBar()).isCloseTo(0.43 / 30, within(1e-9));
    }

    /** The default written out in the settings gives the very conductances of a scenario without them. */
    @Test
    void theDefaultWrittenOutGivesTheSameConductancesBitForBit() throws Exception {
        Map<String, Object> written = Map.of("SOL:S", range(0.43, along(799)), "SOL:FR", range(along(800), along(849)),
                "SOL:FF", range(along(850), 0.67));

        assertThat(conductances(written)).isEqualTo(conductances(Map.of()));
    }

    /**
     * The default of before gnp1, 0.43 to 0.67 in every type, is still there for whoever writes it:
     * it starts over at the first motoneuron of each type, the largest S with 0.67 mS/cm² and the
     * smallest FR with 0.43. Divided by 1000 those ends are the very doubles the engine had in the
     * code, 0.00043 and 0.00067, so the results of before come back bit for bit.
     */
    @Test
    void theOldDefaultWrittenOutStartsOverAtEachType() throws Exception {
        Map<String, List<Double>> g = conductances(Map.of(
                "SOL:S", range(0.43, 0.67), "SOL:FR", range(0.43, 0.67), "SOL:FF", range(0.43, 0.67)));

        assertThat(first(g, ReMoto.FR) / last(g, ReMoto.S)).isCloseTo(0.43 / 0.67, within(1e-9));
        assertThat(first(g, ReMoto.FF) / last(g, ReMoto.FR)).isCloseTo(0.43 / 0.67, within(1e-9));
        assertThat(0.43 / 1000).isEqualTo(0.00043);
        assertThat(0.67 / 1000).isEqualTo(0.00067);
    }

    /** A type changes its own motoneurons and no other; a field left out keeps the default. */
    @Test
    void aTypeChangesOnlyItsOwnMotoneurons() throws Exception {
        Map<String, List<Double>> before = conductances(Map.of());
        Map<String, List<Double>> doubled = conductances(Map.of("SOL:FR", range(2 * along(800), 2 * along(849))));
        Map<String, List<Double>> onlyTheEnd = conductances(Map.of("SOL:FR", Map.of("to", 2 * along(849))));

        assertThat(doubled.get(ReMoto.S)).isEqualTo(before.get(ReMoto.S));
        assertThat(doubled.get(ReMoto.FF)).isEqualTo(before.get(ReMoto.FF));
        assertThat(doubled.get(ReMoto.FR)).isEqualTo(before.get(ReMoto.FR).stream().map(x -> 2 * x).toList());
        assertThat(onlyTheEnd.get(ReMoto.FR).get(0)).as("the first FR keeps the default")
                .isEqualTo(before.get(ReMoto.FR).get(0));
        assertThat(last(onlyTheEnd, ReMoto.FR)).isEqualTo(last(doubled, ReMoto.FR));
    }

    /** The editor writes only a type whose values were changed, with both ends, and reads it back. */
    @Test
    void theSettingsKeepOnlyATypeThatWasChanged() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(LegacyConfigurations.store(conf, original).settings())
                .as("a scenario that never touched it saves what it used to")
                .doesNotContainKey(LegacySettings.PERSISTENT_SODIUM);

        motoneuron(conf, ReMoto.FR).setPersistentSodium2(0.8);
        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings().get(LegacySettings.PERSISTENT_SODIUM))
                .isEqualTo(Map.of("SOL:FR", Map.of("from", along(800), "to", 0.8)));
        assertThat(ends(motoneuron(LegacyConfigurations.load(stored), ReMoto.FR))).containsExactly(along(800), 0.8);
    }

    /**
     * A pool that changes size and whose persistent sodium nobody changed keeps the default along
     * the new pool: the values shown when it was loaded are not saved.
     */
    @Test
    void aPoolThatChangesSizeKeepsTheDefaultAlongTheNewPool() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        motoneuron(conf, ReMoto.S).setQuantity(700);

        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings()).doesNotContainKey(LegacySettings.PERSISTENT_SODIUM);
        NeuronVO fr = motoneuron(LegacyConfigurations.load(stored), ReMoto.FR);
        assertThat(ends(fr)).containsExactly(NeuronVO.persistentSodiumAlongThePool(700, 800),
                NeuronVO.persistentSodiumAlongThePool(749, 800));
    }

    @Test
    void aNegativeConductanceIsRefused() {
        NeuronVO neuron = new NeuronVO();
        assertThatThrownBy(() -> neuron.setPersistentSodium1(-0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setPersistentSodium2(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }

    private static double along(int position) {
        return NeuronVO.persistentSodiumAlongThePool(position, POOL);
    }

    private static List<Double> ends(NeuronVO neuron) {
        return List.of(neuron.getPersistentSodium1(), neuron.getPersistentSodium2());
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
        Map<String, List<Double>> g = new LinkedHashMap<>();
        membranes(sodium).forEach((type, membranes) ->
                g.put(type, membranes.stream().map(ContinuousMotoneuronMembrane::gNapBar).toList()));
        return g;
    }

    /** The membranes of the motoneurons of the soleus, type by type, in order. */
    private static Map<String, List<ContinuousMotoneuronMembrane>> membranes(Map<String, Object> sodium)
            throws Exception {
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
        Map<String, List<ContinuousMotoneuronMembrane>> byType = new LinkedHashMap<>();
        for (Motoneuron mn : soleus) {
            byType.computeIfAbsent(mn.getType(), t -> new ArrayList<>())
                    .add((ContinuousMotoneuronMembrane) mn.membrane());
        }
        assertThat(byType.keySet()).containsExactlyInAnyOrder(ReMoto.S, ReMoto.FR, ReMoto.FF);
        return byType;
    }
}
