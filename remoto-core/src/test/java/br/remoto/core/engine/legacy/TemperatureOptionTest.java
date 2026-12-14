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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The temperature of the limb in the engine (issue #124): {@code skinTemperature} moves the
 * velocities of the peripheral axons after every draw, and {@code nerveStimulus.<nerve>.temperature}
 * puts the nodes of Ranvier of a nerve at another temperature. Without them nothing changes (the
 * golden masters cover that); at 36 °C the node is the node of before.
 */
class TemperatureOptionTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";

    /**
     * At 28 °C of skin every motor axon is 4.4 m/s slower and every afferent 6.8 m/s, the latencies
     * follow, and nothing else of the subject changes: the thresholds, the positions and the
     * velocities of the central neurons are those of 32 °C.
     */
    @Test
    void theSkinMovesThePeripheralVelocitiesAndNothingElse() throws Exception {
        Map<String, Double> base = build(Map.of());
        Map<String, Double> cold = build(Map.of("skinTemperature", 28));
        assertThat(cold.keySet()).isEqualTo(base.keySet());
        int motor = 0;
        int afferent = 0;
        int later = 0;
        for (Map.Entry<String, Double> e : base.entrySet()) {
            String key = e.getKey();
            double before = e.getValue();
            double after = cold.get(key);
            if (key.endsWith("|velocity") && before > 0 && key.contains(" " + ReMoto.MN + " ")) {
                assertThat(after).as(key).isCloseTo(before - 4.4, within(1e-9));
                motor++;
            } else if (key.endsWith("|velocity") && before > 0 && key.contains(" " + ReMoto.AF + " ")) {
                assertThat(after).as(key).isCloseTo(before - 6.8, within(1e-9));
                afferent++;
            } else if (key.endsWith("|endPlate") || key.endsWith("|spinal") || key.endsWith("|spinalEndPlate")) {
                // a slower axon is as late or later, to the step of the run
                assertThat(after).as(key).isGreaterThanOrEqualTo(before);
                if (after > before) {
                    later++;
                }
            } else {
                assertThat(after).as(key).isEqualTo(before);
            }
        }
        assertThat(motor).isGreaterThan(100);
        assertThat(afferent).isGreaterThan(100);
        assertThat(later).isGreaterThan(motor);
    }

    /** With the threshold model "node", a temperature of 36 °C is the node without one, bit for bit. */
    @Test
    void aNodeAt36IsTheNodeOfBefore() throws Exception {
        Recorder node = run(Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node"))));
        Recorder at36 = run(Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node", "temperature", 36))));
        assertThat(at36.outputs).isEqualTo(node.outputs);
    }

    /**
     * A node at 30 °C has a lower threshold for the pulse of 1 ms than at 36 °C (8.7 against 10 mA
     * in TemperatureTest), so the same stimulus recruits at least as many axons, and the run changes.
     */
    @Test
    void aColdNodeChangesTheResponse() throws Exception {
        Recorder at36 = run(Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node", "temperature", 36))));
        Recorder at30 = run(Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node", "temperature", 30))));
        assertThat(at30.outputs).isNotEqualTo(at36.outputs);
        assertThat(units(at30, "disparos-estimulo-SOL-Ia")).isGreaterThanOrEqualTo(units(at36, "disparos-estimulo-SOL-Ia"));
    }

    @Test
    void theOptionsAreKeptAndBadValuesRefused() throws Exception {
        LegacyConfig original = LegacyJson.toConfig(scenario().legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("skinTemperature", 30.5);
        settings.put("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node", "temperature", 34)));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        LegacyConfig stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with);
        assertThat(stored.settings().get("skinTemperature")).isEqualTo(30.5);
        Map<?, ?> ptn = (Map<?, ?>) ((Map<?, ?>) stored.settings().get("nerveStimulus")).get("PTN");
        assertThat(ptn.get("temperature")).isEqualTo(34.0);
        // without them the settings gain nothing
        LegacyConfig plain = LegacyConfigurations.store(LegacyConfigurations.load(original), original);
        assertThat(plain.settings()).doesNotContainKey("skinTemperature");

        for (Map<String, Object> bad : List.<Map<String, Object>>of(
                Map.of("skinTemperature", 50),
                Map.of("skinTemperature", 10),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("temperature", 30))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "charge", "temperature", 30))),
                Map.of("nerveStimulus", Map.of("PTN", Map.of("thresholdModel", "node", "temperature", 60))))) {
            Map<String, Object> s = new LinkedHashMap<>(original.settings());
            s.putAll(bad);
            LegacyConfig c = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), s);
            assertThatThrownBy(() -> LegacyConfigurations.load(c)).as("%s", bad).isInstanceOf(IllegalArgumentException.class);
        }
    }

    /**
     * The model built as the engine builds it, up to its first step: per neuron, its velocity and
     * thresholds and, for a motoneuron, its three latencies.
     */
    private static Map<String, Double> build(Map<String, Object> added) throws Exception {
        Scenario scenario = scenario(added);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setTFin(scenario.durationMs());
        conf.setStep(scenario.stepMs());
        conf.setStoreResults(false);
        conf.setStoreSignals(true);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "temperature");
        Rng.seed(scenario.seed());
        try {
            sim.createNetwork();
            sim.createJoint();
            sim.resetMuscles(scenario.stepMs());
            sim.createInputs();
            sim.createStimulation();
            sim.createSynapses();
        } finally {
            Rng.reset();
        }
        Map<String, Double> f = new TreeMap<>();
        Neuron[][] pools = sim.getNeurons();
        for (int i = 0; i < pools.length; i++) {
            for (int j = 0; pools[i] != null && j < pools[i].length; j++) {
                Neuron n = pools[i][j];
                if (n == null) {
                    continue;
                }
                String key = String.format("%02d.%05d %s %s %s", i, j, n.getCategory(), n.getCdNucleus(), n.getCd());
                f.put(key + "|velocity", n.getAxonConductionVelocity());
                f.put(key + "|axonThreshold", n.getAxonThreshold());
                f.put(key + "|position", n.getXPosition());
                if (n instanceof Motoneuron m) {
                    f.put(key + "|endPlate", m.getLatencyStimulusEndPlate());
                    f.put(key + "|spinal", m.getLatencyStimulusSpinal());
                    f.put(key + "|spinalEndPlate", m.getLatencySpinalEndPlate());
                }
            }
        }
        return f;
    }

    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario(added);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), 40,
                base.stepMs(), Scenario.ENGINE_LEGACY, base.legacy());
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** How many units have a spike in the output. */
    private static int units(Recorder r, String name) {
        String csv = r.outputs.get(name);
        if (csv == null) {
            return 0;
        }
        Set<String> units = new HashSet<>();
        csv.lines().skip(1).forEach(l -> units.add(l.split(",")[1]));
        return units.size();
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", M_WAVE + ".json")), Scenario.class);
    }

    /** The scenario with these settings added, stored as the editor stores them. */
    private static Scenario scenario(Map<String, Object> added) throws Exception {
        Scenario base = scenario();
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        config = LegacyConfigurations.store(LegacyConfigurations.load(config), config);
        return new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
    }
}
