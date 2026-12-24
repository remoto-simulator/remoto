package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.ConductanceVO;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link LegacySettings#KEYS} is what the scenario validator accepts at the top of the settings.
 * A key {@link LegacySettings#apply} reads but the set lacks would refuse valid scenarios; a key the
 * set has but nothing writes would let a typo of it through. These tests hold the set to both sides.
 */
class SettingsKeysTest {

    /** A new setting is a new constant: if it is not in the set, the validator refuses it. */
    @Test
    void everyConstantThatNamesASettingIsAKey() throws Exception {
        for (Field f : LegacySettings.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || f.getName().equals("KEYS")) {
                continue;
            }
            Object value = f.get(null);
            if (value instanceof String key) {
                assertThat(LegacySettings.KEYS).as(f.getName()).contains(key);
            } else if (value instanceof List<?> keys) {
                assertThat(LegacySettings.KEYS).as(f.getName()).containsAll(keys.stream().map(String::valueOf).toList());
            }
        }
    }

    /**
     * What the editor saves passes the validator, with every option out of its default so that
     * every key and every field is written: the settings of a scenario saved by the simulator never
     * trip the check of names.
     */
    @Test
    void whatTheEditorSavesWithEveryOptionValidates() throws Exception {
        Scenario scenario = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "legacy-full-model.json")), Scenario.class);
        LegacyConfig original = LegacyJson.toConfig(scenario.legacy());
        Configuration conf = LegacyConfigurations.load(original);

        conf.setCdMotoneuronModel(ReMoto.mnModelContinuous);
        conf.setpercentageOfMVC(0.2);
        conf.setSubjectSeed(7L);
        conf.setSkinTemperature(30.0);
        conf.getJointAngleSignal().setCdSignal("series");
        conf.getJointAngleSignal().setSeries(new double[] {0, 0, 10, 1});
        conf.getGammaDynamicSignal().setCdSignal(ReMoto.sine);
        conf.getGammaStaticSignal().setCdSignal(ReMoto.sine);
        conf.getJointTorqueSignal().setCdSignal("series");
        conf.getJointTorqueSignal().setSeries(new double[] {0, 0, 2500, 6});
        conf.setPositionJointStiffness(20.0);
        conf.setPositionJointViscosity(0.5);
        conf.setPositionJointInertia(0.02);
        conf.setSpindleMass("none");
        conf.setSpindleChain("source");
        conf.setPersistentCalcium("sustained");
        conf.setFastDepressionTau(300.0);
        conf.setFastDepressionVariation(15.0);
        NerveVO nerve = (NerveVO) conf.getAllNerves().get(0);
        nerve.setPulseWidth(0.5);
        nerve.setThresholdModel("node");
        nerve.setNodeTemperature(33.0);
        conf.getPresynapticInhibition(ReMoto.Ia, ReMoto.SOL).setSource("TA:Ia");
        conf.getPresynapticInhibition(ReMoto.Ia, ReMoto.SOL).setGain(0.5);
        conf.getEmgCrosstalk(ReMoto.MG, ReMoto.SOL).setFraction(0.1);
        for (Object o : conf.getNeuronTypes()) {
            NeuronVO neuron = (NeuronVO) o;
            switch (neuron.getCategory()) {
                case ReMoto.TR -> {
                    neuron.setStd(2);
                    neuron.setRateSeriesPoints(new double[] {0, 0, 10, 5});
                    neuron.setOrderSeriesPoints(new double[] {0, 10, 1000, 1});
                    neuron.setSynapticDelaySpread(3);
                    double[][] trains = new double[neuron.getQuantity()][];
                    java.util.Arrays.fill(trains, new double[] {1, 2.5});
                    neuron.setSpikeTrains(trains);
                }
                case ReMoto.AF -> {
                    neuron.setGammaOrder(10);
                    neuron.setAfferentLoss(0.2);
                    neuron.setVelocityDistribution(64.5, 3.3, 62, 67);
                }
                case ReMoto.MN -> {
                    neuron.setBlockedAxons(0.1);
                    neuron.setAxonSegment(new br.remoto.core.model.neuron.AxonSegment(0.1, 0.12, 0.8));
                    neuron.setMotoneuronLoss(0.1);
                    neuron.setReinnervation(0.5);
                    neuron.setReinnervationRule(NeuronVO.REINNERVATION_NEIGHBORS);
                    neuron.setRecurrentDischarge(0.02);
                    neuron.setFasciculationRate(0.05);
                    neuron.setFasciculationOrigin(NeuronVO.FASCICULATION_PROXIMAL);
                    neuron.setTractSizeWeight(1.75);
                    neuron.setPersistentModulation(1.5);
                    neuron.setVelocityDistribution(18, 7.4, 5, 40);
                    neuron.setIndexStoreVm1(1);
                    neuron.setPersistentSodium2(0.7);
                    neuron.setSlowPotassiumActivation1(40);
                }
                default -> {
                }
            }
        }
        ((ConductanceVO) conf.getSynapseTypes().values().iterator().next()).setDistanceDecay(1);
        // written only for a type of unit whose Raikova-Aladjov twitch was changed
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setHalfRelaxationTimeRaikova1(123);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setMuapModel(MotorUnitVO.MUAP_FORTRAN);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setMuapFirstOrderFraction(0.85);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setHillActivation(MotorUnitVO.HILL_RAIKOVA);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setHillAcceleration(MotorUnitVO.HILL_ACCELERATION_FORTRAN);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setFatigability(0.0186);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setMomentArmScale(1.25);
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setHillShortRangeStiffness(new double[] {280, 0.0057, 100});
        ((MotorUnitVO) conf.getMotorunitsTypes().get(0)).setHillCompression(new double[] {0.020, 21, 0.70});

        LegacyConfig stored = LegacyConfigurations.store(conf, original);
        Map<String, Object> legacy = LegacyJson.toMap(stored);

        assertThat(stored.settings().keySet()).containsExactlyInAnyOrderElementsOf(LegacySettings.KEYS);
        assertThat(map(map(stored.settings().get(LegacySettings.NERVE_STIMULUS)).get(nerve.getCdNerve())))
                .as("every field of a nerve stimulus is written").hasSize(5);
        assertThat(map(map(stored.settings().get(LegacySettings.PERSISTENT_SODIUM)).values().iterator().next()))
                .as("both ends of the persistent sodium of a type are written").hasSize(2);
        assertThat(map(map(stored.settings().get(LegacySettings.AXON_VELOCITY_DISTRIBUTION)).values().iterator().next()))
                .as("mean, sd, min and max of a velocity distribution are written").hasSize(4);
        assertThat(map(map(stored.settings().get(LegacySettings.AXON_SEGMENT)).values().iterator().next()))
                .as("from, to and velocityFactor of a stretch are written").hasSize(3);
        assertThat(map(stored.settings().get("jointAngleSignal")))
                .as("shape, the eight parameters and the points").hasSize(10);
        assertThat(map(stored.settings().get(LegacySettings.POSITION_JOINT)))
                .as("stiffness, viscosity and inertia").hasSize(3);
        assertThat(LegacyJson.problems(legacy)).isEmpty();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
