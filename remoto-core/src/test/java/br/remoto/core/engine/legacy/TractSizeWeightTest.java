package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The synapses of the descending tracts weighed by the size of the motoneuron, through the settings
 * of a scenario ("tractSizeWeight", issue #159, engine {@code tsw1}).
 *
 * <p>A synapse of a tract on a motoneuron of input resistance Rn weighs max(1, (Rn0 / Rn)^k), with
 * Rn0 that of the last S unit of the pool. Checked here: the setting is read per pool and stays in
 * the settings only when it is on; out of its range it is refused; built, the S units keep the
 * conductance of the original and every FR and FF unit gets exactly its weight, with the same
 * synapses drawn. Also the clone {@code recruitment-ta-maximal-calibrated}, which uses it: its pool
 * of the TA sums 674 N of {@code gpeak · twTet}, the maximal force of the Hill muscle.
 */
class TractSizeWeightTest {

    /** The trapezoid of the TA: 350 motoneurons that receive the 400 axons of the tract CM_flex. */
    private static final String TA = "recruitment-ta-trapezoid";

    private static final String CLONE = "recruitment-ta-maximal-calibrated";

    @Test
    void theExponentIsReadPerPoolAndStaysInTheSettingsOnlyWhenOn() throws Exception {
        LegacyConfig base = config(TA);
        for (NeuronVO mn : motoneurons(LegacyConfigurations.load(base))) {
            assertThat(mn.getTractSizeWeight()).isZero();
        }
        assertThat(stored(base)).doesNotContainKey(LegacySettings.TRACT_SIZE_WEIGHT);

        LegacyConfig on = with(base, Map.of("TA", 1.75));
        List<NeuronVO> mns = motoneurons(LegacyConfigurations.load(on));
        assertThat(mns).hasSize(3);
        for (NeuronVO mn : mns) {
            assertThat(mn.getTractSizeWeight()).isEqualTo(1.75);
        }
        assertThat(stored(on)).containsEntry(LegacySettings.TRACT_SIZE_WEIGHT, Map.of("TA", 1.75));
    }

    @Test
    void anExponentOutOfItsRangeIsRefused() throws Exception {
        LegacyConfig base = config(TA);
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("TA", 5.0))))
                .hasStackTraceContaining("o expoente do peso do trato pelo tamanho vai de 0");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("TA", -1.0))))
                .hasStackTraceContaining("o expoente do peso do trato pelo tamanho vai de 0");
    }

    @Test
    void theSUnitsKeepTheirSynapsesAndTheFastUnitsGetTheirWeight() throws Exception {
        double k = 1.75;
        List<Motoneuron> before = pool(build(config(TA)));
        List<Motoneuron> after = pool(build(with(config(TA), Map.of("TA", k))));
        assertThat(after).hasSameSizeAs(before).hasSize(350);

        double rn0 = before.stream().filter(m -> ReMoto.S.equals(m.getType()))
                .mapToDouble(Motoneuron::getRn).min().orElseThrow();
        int heavier = 0;
        for (int i = 0; i < before.size(); i++) {
            Motoneuron b = before.get(i), a = after.get(i);
            assertThat(a.getRn()).isEqualTo(b.getRn());
            double weight = Math.max(1.0, Math.pow(rn0 / b.getRn(), k));
            double gBefore = b.getDendExcitSynapses().gMaxTotal();
            assertThat(gBefore).as("unit %d receives the tract", i).isPositive();
            assertThat(a.getDendExcitSynapses().gMaxTotal())
                    .as("unit %d (%s), weight %.4f", i, b.getType(), weight)
                    .isCloseTo(gBefore * weight, within(1e-9 * gBefore * weight));
            if (ReMoto.S.equals(b.getType())) {
                assertThat(weight).isEqualTo(1.0);
            } else if (weight > 1) {
                heavier++;
            }
        }
        // the first FR unit has the resistance of the last S unit, as the pool merges the types
        assertThat(heavier).isEqualTo(99);
        // the largest FF unit, whose resistance is 0.43 of that of the last S unit, weighs 4.36
        double rnLargest = before.stream().mapToDouble(Motoneuron::getRn).min().orElseThrow();
        assertThat(Math.pow(rn0 / rnLargest, k)).isCloseTo(4.36, within(0.01));
    }

    @Test
    void theCloneSums674NewtonsOfTheTibialisAnterior() throws Exception {
        Simulation sim = build(config(CLONE));
        MotorUnit[] units = sim.getMuscle(ReMoto.TA).getMotorunits();
        assertThat(units).hasSize(350);
        double sum = 0;
        for (MotorUnit u : units) {
            sum += u.unit().gpeak() * u.unit().twTet();
        }
        assertThat(sum).isCloseTo(674.0, within(0.01));
        assertThat(motoneurons(LegacyConfigurations.load(config(CLONE))))
                .allSatisfy(mn -> assertThat(mn.getTractSizeWeight()).isEqualTo(1.75));
    }

    // ----------------------------------------------------------------- support

    private static List<NeuronVO> motoneurons(Configuration conf) {
        List<NeuronVO> out = new ArrayList<>();
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory()) && ReMoto.TA.equals(neu.getCdNucleus())) {
                out.add(neu);
            }
        }
        return out;
    }

    private static List<Motoneuron> pool(Simulation sim) {
        List<Motoneuron> out = new ArrayList<>();
        for (Neuron[] pool : sim.getNeurons()) {
            for (int j = 0; pool != null && j < pool.length; j++) {
                if (pool[j] instanceof Motoneuron m && ReMoto.TA.equals(m.getCdNucleus())) {
                    out.add(m);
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
        Simulation sim = new Simulation(conf, "tract size weight");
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

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class).legacy());
    }

    private static LegacyConfig with(LegacyConfig base, Map<String, Object> exponents) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put(LegacySettings.TRACT_SIZE_WEIGHT, exponents);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
