package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.Synapse;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.model.synapse.SynapticDynamics;
import br.remoto.core.scenario.Scenario;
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
 * The delays of the synapses of a descending tract on the motoneurons drawn one by one, through the
 * settings of a scenario ("tractSynapticDelay", issue #166, engine {@code tsd1}).
 *
 * <p>In the original every synapse of a type has the delay of its row of CONDUCTANCE_TYPE, so a spike
 * of an axon of the tract reaches every motoneuron it contacts at the same instant. With the setting,
 * each synapse gets that delay plus a number drawn once, uniform from 0 to the spread. Checked here:
 * the setting is read per tract and stays in the settings only when it is on; out of its range it is
 * refused; built, the same synapses are drawn with the same conductances, and only the delays of the
 * tract change, inside their interval; and a group whose delays were drawn takes the spikes in the
 * order of their arrival, where the original took them in the order they were fired (since
 * {@code sqo2}, issue #172, a group with two delays keeps one queue per delay, with the same result here).
 */
class TractSynapticDelayTest {

    /** The trapezoid of the TA: 350 motoneurons that receive the 400 axons of the tract CM_flex. */
    private static final String TA = "legacy-trapezoid-ta";

    private static final String TRACT = "DT:CM_flex";

    @Test
    void theSpreadIsReadPerTractAndStaysInTheSettingsOnlyWhenOn() throws Exception {
        LegacyConfig base = config(TA);
        assertThat(tract(LegacyConfigurations.load(base)).getSynapticDelaySpread()).isZero();
        assertThat(stored(base)).doesNotContainKey(LegacySettings.TRACT_SYNAPTIC_DELAY);

        LegacyConfig on = with(base, Map.of(TRACT, 5.0));
        assertThat(tract(LegacyConfigurations.load(on)).getSynapticDelaySpread()).isEqualTo(5.0);
        assertThat(stored(on)).containsEntry(LegacySettings.TRACT_SYNAPTIC_DELAY, Map.of(TRACT, 5.0));
    }

    @Test
    void aSpreadOutOfItsRangeIsRefused() throws Exception {
        LegacyConfig base = config(TA);
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of(TRACT, 25.0))))
                .hasStackTraceContaining("the spread of the delays of the synapses of the tract goes from 0");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of(TRACT, -1.0))))
                .hasStackTraceContaining("the spread of the delays of the synapses of the tract goes from 0");
    }

    @Test
    void theSameSynapsesGetTheirDelaysDrawnInsideTheSpread() throws Exception {
        double spread = 5.0;
        Simulation off = build(config(TA));
        Simulation on = build(with(config(TA), Map.of(TRACT, spread)));
        List<Motoneuron> before = pool(off);
        List<Motoneuron> after = pool(on);
        List<Neuron> axons = axons(off);
        assertThat(after).hasSameSizeAs(before).hasSize(350);
        assertThat(axons).hasSize(400);

        int synapses = 0;
        double sum = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < before.size(); i++) {
            SynapseGroup b = before.get(i).getDendExcitSynapses();
            SynapseGroup a = after.get(i).getDendExcitSynapses();
            assertThat(a.gMaxTotal()).as("unit %d", i).isEqualTo(b.gMaxTotal());
            for (Neuron axon : axons) {
                Synapse sb = b.synapse(axon.getSynapseKey());
                Synapse sa = a.synapse(axon.getSynapseKey());
                assertThat(sa == null).as("unit %d, axon %s", i, axon.getSynapseKey()).isEqualTo(sb == null);
                if (sb == null) {
                    continue;
                }
                assertThat(sb.delay()).isEqualTo(0.3);
                double extra = sa.delay() - 0.3;
                assertThat(extra).isBetween(0.0, spread);
                synapses++;
                sum += extra;
                min = Math.min(min, extra);
                max = Math.max(max, extra);
            }
        }
        // 20% of the 400 axons on each of the 350 units
        assertThat(synapses).isBetween(26_000, 30_000);
        // uniform from 0 to 5 ms: the mean 2.5, with a standard error of 0.009 ms
        assertThat(sum / synapses).isCloseTo(spread / 2, within(0.05));
        assertThat(min).isLessThan(0.01);
        assertThat(max).isGreaterThan(spread - 0.01);
    }

    @Test
    void aGroupWithDrawnDelaysTakesTheSpikesInTheOrderOfTheirArrival() {
        // the spike fired at 1 ms through 0.3 ms starts when it arrives, at 1.3 ms, and not with the one
        // fired at 0 ms through 5 ms: in the queue by arrival of the drawn delays, and since sqo2 (issue
        // #172) in the queue per delay of any group with two delays
        assertThat(conductanceAt(1.25, true)).isZero();
        assertThat(conductanceAt(1.5, true)).isPositive();
        assertThat(conductanceAt(1.5, false)).isEqualTo(conductanceAt(1.5, true));
        assertThat(conductanceAt(5.2, true)).isEqualTo(conductanceAt(5.2, false));
    }

    // ----------------------------------------------------------------- support

    private static double conductanceAt(double t, boolean byArrival) {
        SynapseGroup group = new SynapseGroup(70, 0.2, 1, 0.5, 2.5, false);
        Synapse slow = group.add("slow", 0.6, 5.0, SynapticDynamics.NONE);
        Synapse fast = group.add("fast", 0.6, 0.3, SynapticDynamics.NONE);
        if (byArrival) {
            group.orderByArrival();
        }
        group.receiveSpike(0.0, slow);
        group.receiveSpike(1.0, fast);
        double g = 0;
        for (double s = 0; s <= t + 1e-9; s += 0.05) {
            g = group.value(s);
        }
        return g;
    }

    private static NeuronVO tract(Configuration conf) {
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.TR.equals(neu.getCategory()) && "CM_flex".equals(neu.getType())) {
                return neu;
            }
        }
        throw new AssertionError("no tract CM_flex");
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

    private static List<Neuron> axons(Simulation sim) {
        List<Neuron> out = new ArrayList<>();
        for (Neuron n : sim.getNeurons()[ReMoto.indDT]) {
            if (ReMoto.TR.equals(n.getCategory()) && "CM_flex".equals(n.getType())) {
                out.add(n);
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
        Simulation sim = new Simulation(conf, "tract synaptic delay");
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

    private static LegacyConfig with(LegacyConfig base, Map<String, Object> spreads) {
        Map<String, Object> settings = new LinkedHashMap<>(base.settings());
        settings.put(LegacySettings.TRACT_SYNAPTIC_DELAY, spreads);
        return new LegacyConfig(base.format(), base.idConfiguration(), base.tables(), settings);
    }
}
