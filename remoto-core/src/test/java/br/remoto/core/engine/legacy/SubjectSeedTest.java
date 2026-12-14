package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.model.synapse.SynapseGroup;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.musculotendon.ExtrafusalMuscleSuperClass;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SensoryFiber;
import br.remoto.core.simulation.neuron.SpinalNeuron;
import br.remoto.core.simulation.setup.Configuration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The seed of the subject (scenario settings "subjectSeed", issue #123): the draws that build the
 * subject follow it, and the seed of the run keeps the rest.
 *
 * <p>The subject is compared in what the build produces, read from the model the engine builds
 * before its first step, neuron by neuron and unit by unit: the threshold, the calcium threshold
 * and the input resistance of each motoneuron and interneuron; the axon threshold, the conduction
 * velocity and the position of every neuron, afferent and tract axon; the recruitment threshold of
 * each afferent; the connections, as the total conductance each neuron receives in each of its four
 * groups of synapses and the number of synapses it makes; and, for each motor unit, its position, the
 * curve, amplitude and duration of its MUAP, its attenuation and its widening. The scenario is the M
 * wave of {@code projectfr-h-reflex-m-wave}, with the random positions of the motor units
 * ({@code muDistribution} 2), the MUAP of the Fortran and the truncated Gaussian of the velocities in
 * the soleus, so that every kind of draw of the subject is taken. The trials are compared in a run,
 * where they show: its spikes.
 */
class SubjectSeedTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final String COMMAND = "projectfr-descending-command";

    /** Every kind of draw of the subject on: random positions, the MUAP of the Fortran, the Gaussian. */
    private static final Map<String, Object> EVERY_DRAW = Map.of(
            "muDistribution", 2,
            "muapModel", Map.of("SOL", "fortran"),
            "axonVelocityDistribution", Map.of("SOL", Map.of("mean", 18.0, "sd", 7.4, "min", 5.0, "max", 40.0)));

    /**
     * What each kind of draw of the subject produces; each must change with another subject. The
     * scenario has no inhibitory synapse, so the inhibitory conductances, all zero, are compared for
     * an equal build and left out here.
     */
    private static final List<String> DRAWN = List.of("threshold", "thresholdCa", "axonThreshold", "axonVelocity",
            "gDendExcit", "synapsesMade", "posY", "posZ", "muapCurve", "muapAmplitude", "muapDuration");

    @Test
    void theSameSubjectIsBuiltWhateverTheSeedOfTheRun() throws Exception {
        Map<String, Double> seed1 = build(M_WAVE, 1, with(EVERY_DRAW, 7));
        Map<String, Double> seed2 = build(M_WAVE, 2, with(EVERY_DRAW, 7));

        assertThat(seed1).hasSizeGreaterThan(1000);
        for (String quantity : DRAWN) {
            assertThat(only(seed1, quantity)).as(quantity).isNotEmpty();
        }
        assertThat(seed2).isEqualTo(seed1);
    }

    @Test
    void anotherSubjectIsAnotherBuild() throws Exception {
        Map<String, Double> subject7 = build(M_WAVE, 1, with(EVERY_DRAW, 7));
        Map<String, Double> subject8 = build(M_WAVE, 1, with(EVERY_DRAW, 8));

        for (String quantity : DRAWN) {
            assertThat(only(subject8, quantity)).as(quantity).isNotEqualTo(only(subject7, quantity));
        }
        assertThat(only(subject8, "rn")).as("the input resistance is not drawn").isEqualTo(only(subject7, "rn"));
    }

    /**
     * Without the key, the build follows the seed of the run, as it always did, and the velocities of
     * the truncated Gaussian keep their fixed seed, on purpose, as in the Fortran.
     */
    @Test
    void withoutTheKeyTheBuildFollowsTheSeedOfTheRun() throws Exception {
        Map<String, Double> seed1 = build(M_WAVE, 1, EVERY_DRAW);
        Map<String, Double> seed2 = build(M_WAVE, 2, EVERY_DRAW);

        for (String quantity : List.of("threshold", "posY", "muapAmplitude", "gDendExcit")) {
            assertThat(only(seed2, quantity)).as(quantity).isNotEqualTo(only(seed1, quantity));
        }
        Map<String, Double> gaussian = only(seed1, "axonVelocity", "MN SOL");
        assertThat(gaussian).isNotEmpty();
        assertThat(only(seed2, "axonVelocity", "MN SOL")).as("the Gaussian keeps its fixed seed").isEqualTo(gaussian);
    }

    /**
     * A lesion does not move the subject: the loss of motoneurons and the conduction block are taken
     * after the draws, so the units keep their thresholds, positions and MUAPs, as a patient keeps
     * them from one visit to the next.
     */
    @Test
    void aLesionKeepsTheDrawsOfTheSubject() throws Exception {
        Map<String, Double> healthy = build(M_WAVE, 1, with(EVERY_DRAW, 7));
        Map<String, Object> settings = new LinkedHashMap<>(with(EVERY_DRAW, 7));
        settings.put("motoneuronLoss", Map.of("SOL", 0.3));
        settings.put("axonConductionBlock", Map.of("SOL", 0.2));
        Map<String, Double> lesion = build(M_WAVE, 3, settings);

        assertThat(only(lesion, "lost").values()).as("the lesion took").contains(1.0);

        for (String quantity : List.of("threshold", "thresholdCa", "axonThreshold", "posY", "posZ", "muapCurve",
                "muapAmplitude", "muapDuration")) {
            assertThat(only(lesion, quantity)).as(quantity).isEqualTo(only(healthy, quantity));
        }
    }

    /**
     * The trials of one subject differ: the descending command, the afferents and the noise stay with
     * the seed of the run. The command of {@code projectfr-descending-command} is a gamma process. The
     * tables of the neurons and of the motor units, which the run writes from its build, are the same.
     */
    @Test
    void theTrialsOfOneSubjectDiffer() throws Exception {
        Recorder seed1 = run(COMMAND, 1, 200, Map.of("subjectSeed", 7));
        Recorder seed2 = run(COMMAND, 2, 200, Map.of("subjectSeed", 7));

        List<String> tables = seed1.outputs.keySet().stream()
                .filter(n -> n.startsWith("tabela-motoneuronios-") || n.startsWith("tabela-aferentes-")
                        || n.startsWith("tabela-unidades-motoras-") || n.startsWith("tabela-interneuronios"))
                .toList();
        assertThat(tables).isNotEmpty();
        for (String table : tables) {
            assertThat(seed2.outputs.get(table)).as(table).isEqualTo(seed1.outputs.get(table));
        }
        List<String> spikes = seed1.outputs.keySet().stream().filter(n -> n.startsWith("disparos-")).toList();
        assertThat(spikes).isNotEmpty();
        assertThat(spikes).as("some spikes differ between the trials")
                .anyMatch(n -> !seed1.outputs.get(n).equals(seed2.outputs.get(n)));
    }

    @Test
    void theSeedStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config(M_WAVE);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("subjectSeed", 7.0);
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        assertThat(LegacyConfigurations.load(with).getSubjectSeed()).as("a JSON number may come as a double")
                .isEqualTo(7L);
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(with), with).settings().get("subjectSeed"))
                .isEqualTo(7L);
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .as("without a seed of the subject, the settings gain nothing").doesNotContainKey("subjectSeed");
    }

    @Test
    void aSeedThatIsNotAWholeNumberIsRefused() throws Exception {
        LegacyConfig original = config(M_WAVE);
        for (Object bad : List.of(7.5, 1e17, "x")) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("subjectSeed", bad));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", bad)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /** The record of a run reads the seed of the subject from its scenario, and leaves a bad one to the run. */
    @Test
    void theRecordOfTheRunReadsTheSeedOfTheSubject() throws Exception {
        assertThat(LegacySettings.subjectSeedOf(scenario(M_WAVE))).isNull();
        assertThat(LegacySettings.subjectSeedOf(scenario(M_WAVE, Map.of("subjectSeed", 7.0)))).isEqualTo(7L);
        assertThat(LegacySettings.subjectSeedOf(scenario(M_WAVE, Map.of("subjectSeed", 7.5)))).isNull();
    }

    // ------------------------------------------------------------------ support

    private static Map<String, Object> with(Map<String, Object> settings, long subjectSeed) {
        Map<String, Object> all = new LinkedHashMap<>(settings);
        all.put("subjectSeed", subjectSeed);
        return all;
    }

    /** The values of one quantity, and of the neurons whose name starts with {@code prefix}, if given. */
    private static Map<String, Double> only(Map<String, Double> build, String quantity, String... prefix) {
        return build.entrySet().stream()
                .filter(e -> e.getKey().endsWith("|" + quantity))
                .filter(e -> prefix.length == 0 || e.getKey().substring(e.getKey().indexOf(' ') + 1).startsWith(prefix[0]))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
    }

    /**
     * The model built as the engine builds it ({@link LegacyEngine} and {@code Simulation.run}), up to
     * its first step, and what the build produced in it, by "neuron|quantity" and "unit|quantity".
     */
    private static Map<String, Double> build(String id, long seed, Map<String, Object> added) throws Exception {
        Scenario scenario = scenario(id, added);
        Configuration conf = LegacyConfigurations.load(LegacyJson.toConfig(scenario.legacy()));
        conf.setTFin(scenario.durationMs());
        conf.setStep(scenario.stepMs());
        conf.setStoreResults(false);
        conf.setStoreSignals(true);
        conf.setChangedConfiguration(true);
        conf.setKeepProperties(false);
        Simulation sim = new Simulation(conf, "subject");
        Rng.seed(seed);
        if (conf.getSubjectSeed() != null) {
            Rng.subjectSeed(conf.getSubjectSeed());
        }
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
                f.put(key + "|axonThreshold", n.getAxonThreshold());
                f.put(key + "|axonVelocity", n.getAxonConductionVelocity());
                f.put(key + "|position", n.getXPosition());
                f.put(key + "|synapsesMade", (double) n.getTransmittingSynapses().size());
                if (n instanceof SpinalNeuron s) {
                    f.put(key + "|threshold", s.getThreshold());
                    f.put(key + "|thresholdCa", s.getThresholdCa());
                    f.put(key + "|rn", s.getRn());
                    f.put(key + "|gDendExcit", total(s.getDendExcitSynapses()));
                    f.put(key + "|gDendInhib", total(s.getDendInhibSynapses()));
                    f.put(key + "|gSomaExcit", total(s.getSomaExcitSynapses()));
                    f.put(key + "|gSomaInhib", total(s.getSomaInhibSynapses()));
                }
                if (n instanceof SensoryFiber a) {
                    f.put(key + "|recruitmentThreshold", a.getRecruitmentThreshold());
                }
                if (n instanceof Motoneuron m) {
                    f.put(key + "|lost", m.isLost() ? 1.0 : 0.0);
                }
            }
        }
        for (String muscle : List.of(ReMoto.SOL, ReMoto.MG, ReMoto.LG, ReMoto.TA)) {
            ExtrafusalMuscleSuperClass m = sim.getMuscle(muscle);
            if (m == null) {
                continue;
            }
            MotorUnit[] units = m.getMotorunits();
            for (int k = 0; k < units.length; k++) {
                String key = String.format("unit %s %04d", muscle, k);
                f.put(key + "|posY", units[k].getPosY());
                f.put(key + "|posZ", units[k].getPosZ());
                f.put(key + "|muapCurve", (double) units[k].unit().hrType());
                f.put(key + "|muapAmplitude", units[k].getAmpEMG());
                f.put(key + "|muapDuration", units[k].getLambdaEMG());
                f.put(key + "|attenuation", units[k].getAttenuationToSkin());
                f.put(key + "|widening", units[k].getTimeWidening());
            }
        }
        return f;
    }

    private static double total(SynapseGroup group) {
        return group == null ? 0 : group.gMaxTotal();
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    /** The scenario with these settings added, stored as the editor stores them. */
    private static Scenario scenario(String id, Map<String, Object> added) throws Exception {
        Scenario base = scenario(id);
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        if (!(added.get("subjectSeed") instanceof Double d) || d == Math.rint(d)) {
            config = LegacyConfigurations.store(LegacyConfigurations.load(config), config);
        }
        return new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
    }

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(scenario(id).legacy());
    }

    /** One run, with the settings added and another seed and duration. */
    private static Recorder run(String id, long seed, double durationMs, Map<String, Object> added) throws Exception {
        Scenario base = scenario(id, added);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed, durationMs,
                base.stepMs(), Scenario.ENGINE_LEGACY, base.legacy());
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
