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
 * The potential at which the slow potassium of the continuous-kinetics membrane activates, per type
 * of motoneuron (scenario settings "slowPotassiumActivation", issue #90). The scenario is the public
 * one with that membrane: the soleus with 800 S, 50 FR and 50 FF motoneurons.
 */
class SlowPotassiumActivationTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "bistability-spasticity.json");

    /** Without the key every motoneuron has the 55 mV the engine had in the code. */
    @Test
    void theDefaultIsTheValueTheCodeHad() throws Exception {
        Map<String, List<Double>> v = activations(Map.of());

        assertThat(v.get(ReMoto.S)).hasSize(800).containsOnly(55.0);
        assertThat(v.get(ReMoto.FR)).hasSize(50).containsOnly(55.0);
        assertThat(v.get(ReMoto.FF)).hasSize(50).containsOnly(55.0);
        assertThat(NeuronVO.SLOW_POTASSIUM_ACTIVATION).isEqualTo(ContinuousMotoneuronMembrane.R_ALPHA_V);
    }

    /** The default written out in the settings gives the very values of a scenario without them. */
    @Test
    void theDefaultWrittenOutGivesTheSameValuesBitForBit() throws Exception {
        Map<String, Object> written = Map.of("SOL:S", range(55, 55), "SOL:FR", range(55, 55), "SOL:FF", range(55, 55));

        assertThat(activations(written)).isEqualTo(activations(Map.of()));
    }

    /**
     * A type changes its own motoneurons and no other, from its first to its last; a field left out
     * keeps the default, and a value below rest stays negative.
     */
    @Test
    void aTypeChangesOnlyItsOwnMotoneurons() throws Exception {
        Map<String, List<Double>> graded = activations(Map.of("SOL:FF", range(40, 30)));
        Map<String, List<Double>> onlyTheEnd = activations(Map.of("SOL:FR", Map.of("to", -5)));

        assertThat(graded.get(ReMoto.S)).containsOnly(55.0);
        assertThat(graded.get(ReMoto.FR)).containsOnly(55.0);
        List<Double> ff = graded.get(ReMoto.FF);
        assertThat(ff.get(0)).isEqualTo(40.0);
        assertThat(ff.get(49)).isEqualTo(30.0);
        assertThat(ff.get(7)).isCloseTo(40 - 10 * 7 / 49.0, within(1e-12));
        assertThat(onlyTheEnd.get(ReMoto.FR).get(0)).isEqualTo(55.0);
        assertThat(onlyTheEnd.get(ReMoto.FR).get(49)).isEqualTo(-5.0);
    }

    /** The editor writes only a type whose values are not the default, with both ends, and reads it back. */
    @Test
    void theSettingsKeepOnlyATypeThatDepartsFromTheDefault() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(LegacyConfigurations.store(conf, original).settings())
                .as("a scenario that never touched it saves what it used to")
                .doesNotContainKey(LegacySettings.SLOW_POTASSIUM_ACTIVATION);

        motoneuron(conf, ReMoto.FF).setSlowPotassiumActivation1(35);
        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings().get(LegacySettings.SLOW_POTASSIUM_ACTIVATION))
                .isEqualTo(Map.of("SOL:FF", Map.of("from", 35.0, "to", 55.0)));
        NeuronVO ff = motoneuron(LegacyConfigurations.load(stored), ReMoto.FF);
        assertThat(List.of(ff.getSlowPotassiumActivation1(), ff.getSlowPotassiumActivation2())).containsExactly(35.0, 55.0);
    }

    @Test
    void aValueThatIsNotANumberIsRefused() {
        NeuronVO neuron = new NeuronVO();
        assertThatThrownBy(() -> neuron.setSlowPotassiumActivation1(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setSlowPotassiumActivation2(Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Map<String, Object> range(double from, double to) {
        return Map.of("from", from, "to", to);
    }

    private static NeuronVO motoneuron(Configuration conf, String type) {
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            if (type.equals(((NeuronVO) o).getType())) {
                return (NeuronVO) o;
            }
        }
        throw new IllegalStateException("no " + type + " in the soleus");
    }

    private static LegacyConfig config(Map<String, Object> activation) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        if (activation.isEmpty()) {
            return config;
        }
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(LegacySettings.SLOW_POTASSIUM_ACTIVATION, activation);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    /** The activation potential (mV) of the motoneurons of the soleus, type by type, in order. */
    private static Map<String, List<Double>> activations(Map<String, Object> activation) throws Exception {
        Configuration conf = LegacyConfigurations.load(config(activation));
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
        Map<String, List<Double>> v = new LinkedHashMap<>();
        for (Motoneuron mn : soleus) {
            v.computeIfAbsent(mn.getType(), t -> new ArrayList<>())
                    .add(((ContinuousMotoneuronMembrane) mn.membrane()).slowPotassiumActivation());
        }
        assertThat(v.keySet()).containsExactlyInAnyOrder(ReMoto.S, ReMoto.FR, ReMoto.FF);
        return v;
    }
}
