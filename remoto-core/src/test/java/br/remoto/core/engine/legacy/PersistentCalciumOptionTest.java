package br.remoto.core.engine.legacy;

import br.remoto.core.model.channel.GatedChannel;
import br.remoto.core.model.neuron.MotoneuronMembrane;
import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NetworkFactory;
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
import java.util.function.DoubleUnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The persistent calcium current by the rule of Elias, Chaud and Kohn (2012), as an option (scenario
 * setting "persistentCalcium", issue #186): it starts 5.2 to 4 mV below the threshold of the spike and
 * stays on while the soma is above that. That a scenario without the setting gives the same results bit
 * for bit is {@code PublicScenariosTest}'s.
 */
class PersistentCalciumOptionTest {

    /** The tibialis anterior with the tables of almost every public scenario. */
    private static final Path TA = Path.of("..", "scenarios", "legacy-delta-f-ta.json");
    /** Its soleus has the thresholds of the calcium already by the rule. */
    private static final Path BY_THE_RULE = Path.of("..", "scenarios", "legacy-command-20-hz.json");
    private static final double STEP_MS = 0.05;

    @Test
    void theThresholdOfTheCalciumFollowsThatOfTheSpikeInEveryNucleus() throws Exception {
        List<Motoneuron> before = motoneurons(TA, null, 0.6);
        List<Motoneuron> after = motoneurons(TA, "sustained", 0.6);
        assertThat(after).hasSameSizeAs(before).isNotEmpty();
        for (int i = 0; i < after.size(); i++) {
            MotoneuronMembrane was = (MotoneuronMembrane) before.get(i).membrane();
            MotoneuronMembrane is = (MotoneuronMembrane) after.get(i).membrane();
            String unit = after.get(i).getCdNucleus() + " " + after.get(i).getIndex();
            assertThat(is.threshold()).as("the threshold of the spike and its draw do not move, %s", unit)
                    .isEqualTo(was.threshold());
            // both have a coefficient of variation of 1 %, up to 0.2 mV in each, and draws up to six deviations
            assertThat(is.threshold() - is.thresholdCa()).as("below the spike, %s", unit).isBetween(2.9, 6.3);
        }
        assertThat(before).as("in the tables it is far below").allSatisfy(mn ->
                assertThat(mn.membrane().thresholdCa()).isLessThan(0.5 * mn.membrane().threshold()));
    }

    /** The tables that follow the rule give the same thresholds with the option and without it. */
    @Test
    void theRuleIsThatOfTheTablesThatFollowTheArticle() throws Exception {
        List<Motoneuron> tables = soleus(motoneurons(BY_THE_RULE, null, 0.6));
        List<Motoneuron> rule = soleus(motoneurons(BY_THE_RULE, "sustained", 0.6));
        assertThat(rule).hasSize(900).hasSameSizeAs(tables);
        for (int i = 0; i < rule.size(); i++) {
            assertThat(rule.get(i).membrane().thresholdCa()).as("unit %d", i + 1)
                    .isCloseTo(tables.get(i).membrane().thresholdCa(), within(1e-9));
        }
        assertThat(PersistentCalcium.threshold(10.5, "S", 0)).as("5.20 mV in the first").isCloseTo(5.3, within(1e-12));
        assertThat(PersistentCalcium.threshold(20.9, "FF", 1)).as("4.00 mV in the last").isCloseTo(16.9, within(1e-12));
        assertThatThrownBy(() -> PersistentCalcium.threshold(10, "X", 0)).isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * The channel under a soma held above the threshold and then released. The one of the original is
     * inverted at each step or two, so it stays near half; that of the option opens up to its maximal
     * conductance with its own time constant, 1/α, and closes with 1/β.
     */
    @Test
    void theCurrentStaysOnWhileTheSomaIsAboveTheThreshold() {
        double alpha = 0.008;
        double beta = 0.014;
        GatedChannel inverted = GatedChannel.calcium(1, 140, 0.6, alpha, beta);
        GatedChannel held = GatedChannel.calcium(1, 140, 0.6, alpha, beta);
        double t = 0;
        for (int i = 0; i < 8000; i++) {
            t = i * STEP_MS;
            inverted.invert(t);
            inverted.value(t + STEP_MS);
            assertThat(held.hold(t, true)).as("it opens once").isEqualTo(i == 0);
            held.value(t + STEP_MS);
        }
        double end = t + STEP_MS;
        assertThat(held.lastValue()).isCloseTo(1 - Math.exp(-alpha * end), within(1e-9));
        assertThat(inverted.lastValue()).as("half the time each way").isCloseTo(alpha / (alpha + beta), within(0.01));

        double top = held.lastValue();
        for (int i = 0; i < 2000; i++) {
            assertThat(held.hold(end + i * STEP_MS, false)).isFalse();
            held.value(end + (i + 1) * STEP_MS);
        }
        assertThat(held.lastValue()).isCloseTo(top * Math.exp(-beta * 100), within(1e-9));
    }

    /** Without the calcium current (γCa 0) the option changes no step of the membrane. */
    @Test
    void withoutTheGainTheOptionChangesNoFiring() throws Exception {
        Motoneuron was = motoneurons(TA, null, 0).get(0);
        Motoneuron is = motoneurons(TA, "sustained", 0).get(0);
        int spikes = 0;
        for (Motoneuron mn : List.of(was, is)) {
            mn.membrane().reset();
            mn.membrane().setInjection(t -> 30, null);
        }
        for (int i = 0; i < 20_000; i++) {
            double t = i * STEP_MS;
            for (Motoneuron mn : List.of(was, is)) {
                mn.membrane().stepDendrite(t);
                if (mn.membrane().stepSoma(t)) {
                    mn.membrane().fireSoma(mn.membrane().somaSpikeTime());
                    spikes++;
                }
                mn.membrane().checkPersistentInwardCurrent(t);
            }
            assertThat(is.membrane().vs()).isEqualTo(was.membrane().vs());
        }
        assertThat(spikes).as("both fire").isGreaterThan(10);
    }

    /**
     * The voltage clamp of Fig. 2 of the article, with its thresholds (see {@link #articleThresholds}):
     * the soma on a triangle from -7.5 to 40 mV in 6 s and back, γCa 0.60, and the current that reaches
     * it from the dendrite, less the leak. The article gives a maximum of 15.04 nA and does not say
     * which motoneuron it is. Here the largest of the pool is 14.9 nA, in the last S unit. With the
     * thresholds of the tables, raised in Watanabe et al. (2013), it is 14.3 nA: the current starts at
     * a higher potential, with less driving force. The channel of the original, inverted at each step or
     * two, gives 5.7 nA with either.
     */
    @Test
    void theLargestCurrentIsThatOfTheArticle() throws Exception {
        List<Motoneuron> sustained = motoneurons(BY_THE_RULE, "sustained", 0.6);
        List<Motoneuron> original = motoneurons(BY_THE_RULE, null, 0.6);
        assertThat(largestCurrent(unit(sustained, 800))).as("the thresholds of the tables").isCloseTo(14.3, within(0.2));
        assertThat(largestCurrent(unit(original, 800))).as("the channel of the original").isCloseTo(5.7, within(0.2));

        articleThresholds(sustained);
        assertThat(largestCurrent(unit(sustained, 800))).as("the last S unit").isCloseTo(15.04, within(0.3));
        assertThat(largestCurrent(unit(sustained, 1))).as("the first S unit").isBetween(11.0, 12.5);
        assertThat(largestCurrent(unit(sustained, 900))).as("the last FF unit").isBetween(7.0, 9.0);
    }

    /**
     * The ramp of current of the same figure, on an S unit from the middle of the soleus, whose threshold
     * (7.8 mV) and leak (0.44 nA/mV) are those of the figure: 0 to 12 nA in 5 s, and down at the same pace
     * to a negative current. In the article it is recruited at 1.9 nA and stops at -0.25 nA: it keeps
     * firing with no current at all, which is the bistability. Here it is recruited at 2.0 nA and stops at
     * -0.5 nA. With γCa 0 it stops at the current that recruited it.
     */
    @Test
    void anActiveMotoneuronKeepsFiringWithNoCurrent() throws Exception {
        double[] active = ramp(unit(articleThresholds(motoneurons(BY_THE_RULE, "sustained", 0.6)), 400));
        double[] passive = ramp(unit(articleThresholds(motoneurons(BY_THE_RULE, "sustained", 0)), 400));
        assertThat(active[0]).as("recruited at (nA)").isCloseTo(1.9, within(0.3));
        assertThat(active[1]).as("stops at (nA)").isBetween(-0.8, 0.0);
        assertThat(Math.abs(passive[0] - passive[1])).as("without the current there is no hysteresis (nA)").isLessThan(0.3);
        assertThat(passive[0]).as("and more current is needed").isGreaterThan(active[0] + 2);
    }

    /**
     * The thresholds of the article in the soleus: those of the spike are the rheobase times the input
     * resistance of its Table 3 (7.7 to 8.0 mV in the S units, 7.8 to 12.2 in the FR, 12.2 to 13.0 in the
     * FF), and those of the calcium come from them by the rule, without the draws.
     */
    private static List<Motoneuron> articleThresholds(List<Motoneuron> all) {
        Map<String, double[]> spike = Map.of("S", new double[] {7.7, 8.0}, "FR", new double[] {7.8, 12.2},
                "FF", new double[] {12.2, 13.0});
        for (String type : spike.keySet()) {
            List<Motoneuron> of = soleus(all).stream().filter(mn -> type.equals(mn.getType())).toList();
            for (int i = 0; i < of.size(); i++) {
                double bias = i / (of.size() - 1.0);
                double threshold = spike.get(type)[0] + (spike.get(type)[1] - spike.get(type)[0]) * bias;
                of.get(i).membrane().setThreshold(threshold);
                of.get(i).membrane().setThresholdCa(PersistentCalcium.threshold(threshold, type, bias));
            }
        }
        return all;
    }

    /** The largest current from the dendrite to the soma less the leak, with the soma on the triangle of voltage (nA). */
    private static double largestCurrent(MotoneuronMembrane m) {
        double low = -7.5;
        double high = 40;
        double halfMs = 6000;
        m.reset();
        m.setVs(low);
        for (int i = 0; i * STEP_MS < 500; i++) {
            m.stepDendrite(-500 + i * STEP_MS);
        }
        double leak = m.gCoupling() * (low - m.vd()) / low;
        double largest = 0;
        for (int i = 0; i * STEP_MS < 2 * halfMs; i++) {
            double t = i * STEP_MS;
            double v = low + (high - low) * (1 - Math.abs(t - halfMs) / halfMs);
            m.setVs(v);
            m.stepDendrite(t);
            m.checkPersistentInwardCurrent(t);
            largest = Math.max(largest, leak * v - m.gCoupling() * (v - m.vd()));
        }
        return largest;
    }

    /** The current at the first and at the last spike (nA), on a ramp up to 12 nA in 5 s and down at the same pace. */
    private static double[] ramp(MotoneuronMembrane m) {
        DoubleUnaryOperator current = t -> 12 - 12 * Math.abs(t - 5000) / 5000;
        m.reset();
        m.setInjection(current, null);
        double first = Double.NaN;
        double last = Double.NaN;
        for (int i = 0; i * STEP_MS < 12_000; i++) {
            double t = i * STEP_MS;
            m.stepDendrite(t);
            if (m.stepSoma(t)) {
                m.fireSoma(m.somaSpikeTime());
                first = Double.isNaN(first) ? m.somaSpikeTime() : first;
                last = m.somaSpikeTime();
            }
            m.checkPersistentInwardCurrent(t);
        }
        return new double[] {current.applyAsDouble(first), current.applyAsDouble(last)};
    }

    private static MotoneuronMembrane unit(List<Motoneuron> all, int index) {
        return (MotoneuronMembrane) soleus(all).stream().filter(mn -> mn.getIndex() == index).findFirst().orElseThrow().membrane();
    }

    /** The editor always writes the setting (issue #222), and reads it back; another value is refused. */
    @Test
    void theSettingsSayWhichRuleTheScenarioHas() throws Exception {
        LegacyConfig original = config(TA, null);
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(conf.getPersistentCalcium()).isEqualTo("original");
        assertThat(LegacyConfigurations.store(conf, original).settings()).containsEntry("persistentCalcium", "original");

        conf.setPersistentCalcium("sustained");
        LegacyConfig stored = LegacyConfigurations.store(conf, original);
        assertThat(stored.settings()).containsEntry("persistentCalcium", "sustained");
        assertThat(LegacyConfigurations.load(stored).getPersistentCalcium()).isEqualTo("sustained");

        assertThatThrownBy(() -> conf.setPersistentCalcium("on")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> LegacyConfigurations.load(config(TA, "on")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("persistentCalcium");
    }

    private static List<Motoneuron> soleus(List<Motoneuron> all) {
        return all.stream().filter(mn -> ReMoto.SOL.equals(mn.getCdNucleus())).toList();
    }

    private static List<Motoneuron> motoneurons(Path scenario, String persistentCalcium, double gammaCa) throws Exception {
        Configuration conf = LegacyConfigurations.load(config(scenario, persistentCalcium));
        conf.setMiscellaneous(ReMoto.gammaCa, gammaCa);
        conf.setStep(STEP_MS);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(1);
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        List<Motoneuron> found = new ArrayList<>();
        for (Neuron[] nucleus : neurons) {
            for (Neuron neuron : nucleus == null ? new Neuron[0] : nucleus) {
                if (neuron instanceof Motoneuron mn) {
                    found.add(mn);
                }
            }
        }
        return found;
    }

    private static LegacyConfig config(Path file, String persistentCalcium) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(file), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.remove("persistentCalcium");   // the public file has it since issue #226; null is a file without it
        if (persistentCalcium != null) {
            settings.put("persistentCalcium", persistentCalcium);
        }
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }
}
