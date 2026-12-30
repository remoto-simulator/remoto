package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.setup.Configuration;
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
 * The synapses of the Ia afferents weighed by the size of the motoneuron, through the settings of a
 * scenario ("iaSizeWeight", issue #249): (Rn / Rn of the last S unit)^k.
 */
class IaSizeWeightTest {

    private static final String SOL = "legacy-h-reflex-m-wave";

    @Test
    void theExponentStaysInTheSettingsOnlyWhenOnAndOutOfItsRangeIsRefused() throws Exception {
        LegacyConfig base = config(SOL);
        assertThat(stored(base)).doesNotContainKey(LegacySettings.IA_SIZE_WEIGHT);
        assertThat(stored(with(base, Map.of("SOL", 0.5)))).containsEntry(LegacySettings.IA_SIZE_WEIGHT, Map.of("SOL", 0.5));
        for (double k : new double[] {5.0, -1.0}) {
            assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("SOL", k))))
                    .hasStackTraceContaining("the exponent of the weight of the Ia synapses by size goes from 0");
        }
    }

    @Test
    void eachMotoneuronGetsItsWeightWithTheSameSynapsesDrawn() throws Exception {
        List<Motoneuron> before = pool(build(config(SOL)));
        double rnFirst = before.stream().mapToDouble(Motoneuron::getRn).max().orElseThrow();
        double rnLast = before.stream().mapToDouble(Motoneuron::getRn).min().orElseThrow();
        double k = Math.log(2) / Math.log(rnFirst / rnLast);
        System.out.printf(java.util.Locale.ROOT, "Rn %.6f to %.6f, k for two times %.6f%n", rnFirst, rnLast, k);
        List<Motoneuron> after = pool(build(with(config(SOL), Map.of("SOL", k))));
        assertThat(after).hasSameSizeAs(before).hasSize(900);

        double rn0 = before.stream().filter(m -> ReMoto.S.equals(m.getType()))
                .mapToDouble(Motoneuron::getRn).min().orElseThrow();
        for (int i = 0; i < before.size(); i++) {
            Motoneuron b = before.get(i), a = after.get(i);
            assertThat(a.getRn()).isEqualTo(b.getRn());
            double whole = b.getDendExcitSynapses().gMaxTotal();
            assertThat(whole).isPositive();
            double weight = Math.pow(b.getRn() / rn0, k);
            // in this scenario the pulse reaches only the Ia afferents and no other source excites the dendrite
            assertThat(a.getDendExcitSynapses().gMaxTotal()).as("unit %d, weight %.4f", i, weight)
                    .isCloseTo(whole * weight, within(1e-9 * whole * weight));
        }
        assertThat(Math.pow(rnFirst / rn0, k) / Math.pow(rnLast / rn0, k)).isCloseTo(2.0, within(1e-9));
    }

    // ----------------------------------------------------------------- support

    private static List<Motoneuron> pool(Simulation sim) {
        List<Motoneuron> out = new ArrayList<>();
        for (Neuron[] pool : sim.getNeurons()) {
            for (int j = 0; pool != null && j < pool.length; j++) {
                if (pool[j] instanceof Motoneuron m && ReMoto.SOL.equals(m.getCdNucleus())) {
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
        Simulation sim = new Simulation(conf, "Ia size weight");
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
        settings.put(LegacySettings.IA_SIZE_WEIGHT, exponents);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
