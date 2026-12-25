package br.remoto.core.engine.legacy;

import br.remoto.core.model.neuron.MotoneuronMembraneModel;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The modulation of the persistent currents of a motoneuron pool (scenario settings
 * "persistentModulation", issue #108): one factor that scales together the gain of the calcium
 * current of the dendrite and, in the continuous kinetics, the persistent sodium of the soma, as the
 * serotonin and the noradrenaline of the brainstem do. The scenario is the public one with the
 * continuous kinetics, {@code legacy-bistability}: the soleus with 900 motoneurons and γCa 0.3.
 *
 * <p>That 1 changes nothing is {@code PublicScenariosTest}'s: that scenario is one of the public
 * ones, and its results are the same bit for bit. What this test pins is the direction of the
 * effect, the one the issue asks for: ΔF, the estimate of the persistent currents in human motor
 * units, grows with the factor. It pins no value: the numbers are in the model notes.
 */
class PersistentModulationTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "legacy-bistability.json");
    private static final double STEP_MS = 0.05;

    /** The smallest motoneuron of the soleus, the control unit of the paired-unit analysis. */
    private static final int CONTROL = 1;
    /** A test unit recruited well after it, as the analysis asks, and derecruited well before. */
    private static final int TEST = 600;
    /** The triangular ramp of current in the soma: up to the peak in half of it, down in the other half. */
    private static final double PEAK_NA = 30;
    private static final double RAMP_MS = 10_000;
    /** Half the window of the mean rate of the control unit around an instant. */
    private static final double HALF_WINDOW_MS = 250;

    @Test
    void theFactorReachesEveryMotoneuronOfThePoolAndNoOther() throws Exception {
        Configuration conf = LegacyConfigurations.load(config(Map.of(ReMoto.SOL, 1.5)));
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())) {
                assertThat(neu.getPersistentModulation()).as("%s:%s", neu.getCdNucleus(), neu.getType())
                        .isEqualTo(ReMoto.SOL.equals(neu.getCdNucleus()) ? 1.5 : 1.0);
            }
        }
        for (String model : new String[] {ReMoto.mnModelContinuous, ReMoto.mnModelPulse}) {
            List<Motoneuron> soleus = soleus(Map.of(ReMoto.SOL, 1.5), model);
            assertThat(soleus).hasSize(900);
            assertThat(soleus).allSatisfy(mn -> assertThat(mn.membrane().persistentModulation())
                    .as("%s, unit %d", model, mn.getIndex()).isEqualTo(1.5));
        }
        assertThat(soleus(Map.of(), ReMoto.mnModelContinuous))
                .allSatisfy(mn -> assertThat(mn.membrane().persistentModulation()).isEqualTo(1.0));
    }

    /** The editor writes only a pool whose factor is not 1, and reads it back. */
    @Test
    void theSettingsKeepOnlyAPoolThatWasChanged() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(LegacyConfigurations.store(conf, original).settings())
                .as("a scenario that never touched it saves what it used to")
                .doesNotContainKey(LegacySettings.PERSISTENT_MODULATION);

        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            ((NeuronVO) o).setPersistentModulation(0.5);
        }
        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings().get(LegacySettings.PERSISTENT_MODULATION)).isEqualTo(Map.of(ReMoto.SOL, 0.5));
        for (Object o : LegacyConfigurations.load(stored).getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            assertThat(((NeuronVO) o).getPersistentModulation()).isEqualTo(0.5);
        }
    }

    @Test
    void aNegativeOrNotFiniteFactorIsRefused() {
        NeuronVO neuron = new NeuronVO();
        assertThatThrownBy(() -> neuron.setPersistentModulation(-0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setPersistentModulation(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setPersistentModulation(Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        neuron.setPersistentModulation(0);
        assertThat(neuron.getPersistentModulation()).isZero();
    }

    /**
     * ΔF (Gorassini et al. 2002): the rate of a control unit when a test unit is recruited minus
     * its rate when the test unit is derecruited, under a common input that rises and falls. The
     * input here is the same triangular ramp of current in the soma of both, in isolation; the
     * control unit fires during the whole discharge of the test unit, as the analysis asks. Without
     * the persistent currents there is no hysteresis and ΔF is about zero; with them the test unit
     * keeps firing on the way down, at a current below the one that recruited it, and ΔF grows with
     * the factor. From about 0.9 on, the test unit leaves within a quarter of a second of the control
     * one, near the end of the ramp, and the analysis has no control left to read (engine
     * {@code nap1}; before it the persistent sodium was absent and 1 could still be read).
     */
    @Test
    void deltaFGrowsWithTheFactor() throws Exception {
        double[] factors = {0, 0.25, 0.5, 0.75};
        double[] deltaF = new double[factors.length];
        double[] recruitment = new double[factors.length];
        double[] derecruitment = new double[factors.length];
        for (int i = 0; i < factors.length; i++) {
            Map<Integer, Motoneuron> mns = motoneurons(factors[i], CONTROL, TEST);
            List<Double> control = spikes(mns.get(CONTROL).membrane());
            List<Double> test = spikes(mns.get(TEST).membrane());
            assertThat(test).as("factor %.2f: the test unit fires on the ramp", factors[i]).hasSizeGreaterThan(10);
            double rec = test.get(0);
            double derec = test.get(test.size() - 1);
            assertThat(control.get(0)).as("factor %.2f: the control unit is recruited first", factors[i])
                    .isLessThan(rec - HALF_WINDOW_MS);
            assertThat(control.get(control.size() - 1)).as("factor %.2f: and derecruited last", factors[i])
                    .isGreaterThan(derec + HALF_WINDOW_MS);
            deltaF[i] = rate(control, rec) - rate(control, derec);
            recruitment[i] = current(rec);
            derecruitment[i] = current(derec);
        }

        assertThat(Math.abs(deltaF[0])).as("without the persistent currents, ΔF is about zero").isLessThan(1.0);
        assertThat(Math.abs(recruitment[0] - derecruitment[0])).as("and there is no hysteresis of the current")
                .isLessThan(0.5);
        for (int i = 2; i < factors.length; i++) {
            assertThat(deltaF[i]).as("ΔF at %.2f against ΔF at %.2f (spikes/s)", factors[i], factors[i - 1])
                    .isGreaterThan(deltaF[i - 1] + 2);
            assertThat(recruitment[i] - derecruitment[i])
                    .as("the hysteresis of the current at %.2f against the one at %.2f (nA)", factors[i], factors[i - 1])
                    .isGreaterThan(recruitment[i - 1] - derecruitment[i - 1]);
        }
        for (int i = 1; i < factors.length; i++) {
            assertThat(recruitment[i]).as("the persistent currents recruit the test unit at a lower current")
                    .isLessThan(recruitment[i - 1]);
        }
    }

    /** The mean rate of the control unit in the window around {@code at} (spikes/s). */
    private static double rate(List<Double> spikes, double at) {
        List<Double> in = spikes.stream().filter(t -> t >= at - HALF_WINDOW_MS && t <= at + HALF_WINDOW_MS).toList();
        assertThat(in).as("the control unit fires around %.0f ms", at).hasSizeGreaterThan(2);
        return 1000.0 * (in.size() - 1) / (in.get(in.size() - 1) - in.get(0));
    }

    private static double current(double t) {
        double half = RAMP_MS / 2;
        return t <= half ? PEAK_NA * t / half : Math.max(0, PEAK_NA * (RAMP_MS - t) / half);
    }

    /** The spikes of the motoneuron under the ramp, integrated as the engine does. */
    private static List<Double> spikes(MotoneuronMembraneModel membrane) {
        membrane.reset();
        membrane.setInjection(PersistentModulationTest::current, null);
        List<Double> spikes = new ArrayList<>();
        for (int i = 0; i * STEP_MS <= RAMP_MS; i++) {
            double t = i * STEP_MS;
            membrane.stepDendrite(t);
            if (membrane.stepSoma(t)) {
                membrane.fireSoma(membrane.somaSpikeTime());
                spikes.add(membrane.somaSpikeTime());
            }
            membrane.checkPersistentInwardCurrent(t);
        }
        return spikes;
    }

    private static Map<Integer, Motoneuron> motoneurons(double factor, int... units) throws Exception {
        Map<Integer, Motoneuron> found = new LinkedHashMap<>();
        for (Motoneuron mn : soleus(Map.of(ReMoto.SOL, factor), ReMoto.mnModelContinuous)) {
            for (int u : units) {
                if (mn.getIndex() == u) {
                    found.put(u, mn);
                }
            }
        }
        assertThat(found).hasSize(units.length);
        return found;
    }

    /** The motoneurons of the soleus, built by the factory of the engine from the scenario with these settings. */
    private static List<Motoneuron> soleus(Map<String, Object> modulation, String model) throws Exception {
        Configuration conf = LegacyConfigurations.load(config(modulation));
        conf.setCdMotoneuronModel(model);
        conf.setStep(STEP_MS);
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class).seed());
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
        return soleus;
    }

    private static LegacyConfig config(Map<String, Object> modulation) throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        if (modulation.isEmpty()) {
            return config;
        }
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(LegacySettings.PERSISTENT_MODULATION, modulation);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }
}
