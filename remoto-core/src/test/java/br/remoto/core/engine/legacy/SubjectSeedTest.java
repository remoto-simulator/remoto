package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The seed of the subject (scenario settings "subjectSeed", issue #123): the draws that build the
 * subject follow it, and the seed of the run keeps the rest.
 *
 * <p>The subject is read in the tables of a run: the thresholds, the input resistances and the
 * velocities of the motoneurons, interneurons and afferents; the positions and the MUAPs of the
 * motor units; and, in the summary, the excitatory and inhibitory conductance a neuron received,
 * which sums the synapses the connections gave it. The scenario is the M wave of
 * {@code projectfr-h-reflex-m-wave} (50 ms), with the random positions of the motor units
 * ({@code muDistribution} 2), the MUAP of the Fortran and the truncated Gaussian of the velocities in
 * the soleus, so that every kind of draw of the subject is taken.
 */
class SubjectSeedTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final String COMMAND = "projectfr-descending-command";

    /** Every kind of draw of the subject on: random positions, the MUAP of the Fortran, the Gaussian. */
    private static final Map<String, Object> EVERY_DRAW = Map.of(
            "muDistribution", 2,
            "muapModel", Map.of("SOL", "fortran"),
            "axonVelocityDistribution", Map.of("SOL", Map.of("mean", 18.0, "sd", 7.4, "min", 5.0, "max", 40.0)));

    private static final List<String> SUMMARY_OF_THE_SUBJECT = List.of(
            "gmax_exc_dendrito[uS]", "gmax_inib_dendrito[uS]", "limiar[mV]", "resistencia_entrada[MOhm]");

    @Test
    void theSameSubjectComesBackWhateverTheSeedOfTheRun() throws Exception {
        Recorder seed1 = run(M_WAVE, 1, 0, with(EVERY_DRAW, 7));
        Recorder seed2 = run(M_WAVE, 2, 0, with(EVERY_DRAW, 7));

        assertThat(tablesOfTheSubject(seed1)).isNotEmpty();
        for (String table : tablesOfTheSubject(seed1)) {
            assertThat(seed2.outputs.get(table)).as(table).isEqualTo(seed1.outputs.get(table));
        }
        for (String column : SUMMARY_OF_THE_SUBJECT) {
            assertThat(column(seed2, "tabela-resumo", column)).as(column)
                    .isEqualTo(column(seed1, "tabela-resumo", column));
        }
    }

    /** Without the key, the same tables follow the seed of the run, as they always did. */
    @Test
    void withoutTheKeyTheSubjectFollowsTheSeedOfTheRun() throws Exception {
        Recorder seed1 = run(M_WAVE, 1, 0, EVERY_DRAW);
        Recorder seed2 = run(M_WAVE, 2, 0, EVERY_DRAW);

        assertThat(column(seed2, "tabela-motoneuronios-SOL", "limiar[mV]"))
                .isNotEqualTo(column(seed1, "tabela-motoneuronios-SOL", "limiar[mV]"));
        assertThat(column(seed2, "tabela-unidades-motoras-SOL", "posicao_y[mm]"))
                .isNotEqualTo(column(seed1, "tabela-unidades-motoras-SOL", "posicao_y[mm]"));
        assertThat(column(seed2, "tabela-motoneuronios-SOL", "velocidade_axonio[m/s]"))
                .as("the Gaussian keeps its fixed seed")
                .isEqualTo(column(seed1, "tabela-motoneuronios-SOL", "velocidade_axonio[m/s]"));
    }

    @Test
    void anotherSubjectHasOtherDraws() throws Exception {
        Recorder subject7 = run(M_WAVE, 1, 0, with(EVERY_DRAW, 7));
        Recorder subject8 = run(M_WAVE, 1, 0, with(EVERY_DRAW, 8));

        for (String[] c : new String[][] {
                {"tabela-motoneuronios-SOL", "limiar[mV]"},
                {"tabela-motoneuronios-SOL", "limiar_axonio[mA]"},
                {"tabela-motoneuronios-SOL", "velocidade_axonio[m/s]"},
                {"tabela-aferentes-SOL", "limiar_axonio[mA]"},
                {"tabela-unidades-motoras-SOL", "posicao_y[mm]"},
                {"tabela-unidades-motoras-SOL", "amplitude_muap[mV]"},
                {"tabela-resumo", "gmax_exc_dendrito[uS]"}}) {
            assertThat(column(subject8, c[0], c[1])).as("%s %s", c[0], c[1])
                    .isNotEqualTo(column(subject7, c[0], c[1]));
        }
    }

    /**
     * The trials of one subject differ: the descending command, the afferents and the noise stay with
     * the seed of the run. The command of {@code projectfr-descending-command} is a gamma process.
     */
    @Test
    void theTrialsOfOneSubjectDiffer() throws Exception {
        Recorder seed1 = run(COMMAND, 1, 200, Map.of("subjectSeed", 7));
        Recorder seed2 = run(COMMAND, 2, 200, Map.of("subjectSeed", 7));

        for (String table : tablesOfTheSubject(seed1)) {
            assertThat(seed2.outputs.get(table)).as(table).isEqualTo(seed1.outputs.get(table));
        }
        List<String> spikes = seed1.outputs.keySet().stream().filter(n -> n.startsWith("disparos-")).toList();
        assertThat(spikes).isNotEmpty();
        assertThat(spikes).as("some spikes differ between the trials")
                .anyMatch(n -> !seed1.outputs.get(n).equals(seed2.outputs.get(n)));
    }

    /**
     * A lesion does not move the subject: the loss of motoneurons and the conduction block are taken
     * after the draws, so the units keep their thresholds and positions, as a patient keeps them from
     * one visit to the next.
     */
    @Test
    void aLesionKeepsTheDrawsOfTheSubject() throws Exception {
        Recorder healthy = run(M_WAVE, 1, 0, with(EVERY_DRAW, 7));
        Map<String, Object> lesion = new LinkedHashMap<>(with(EVERY_DRAW, 7));
        lesion.put("motoneuronLoss", Map.of("SOL", 0.3));
        lesion.put("axonConductionBlock", Map.of("SOL", 0.2));
        Recorder ill = run(M_WAVE, 3, 0, lesion);

        for (String[] c : new String[][] {
                {"tabela-motoneuronios-SOL", "limiar[mV]"},
                {"tabela-motoneuronios-SOL", "limiar_axonio[mA]"},
                {"tabela-motoneuronios-SOL", "resistencia_entrada[MOhm]"},
                {"tabela-unidades-motoras-SOL", "posicao_y[mm]"},
                {"tabela-unidades-motoras-SOL", "posicao_z[mm]"},
                {"tabela-unidades-motoras-SOL", "amplitude_muap[mV]"}}) {
            assertThat(column(ill, c[0], c[1])).as("%s %s", c[0], c[1]).isEqualTo(column(healthy, c[0], c[1]));
        }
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

    // ------------------------------------------------------------------ support

    private static Map<String, Object> with(Map<String, Object> settings, long subjectSeed) {
        Map<String, Object> all = new LinkedHashMap<>(settings);
        all.put("subjectSeed", subjectSeed);
        return all;
    }

    /** The tables that describe the subject only: the neurons, the afferents and the motor units. */
    private static List<String> tablesOfTheSubject(Recorder r) {
        return r.outputs.keySet().stream()
                .filter(n -> n.startsWith("tabela-motoneuronios-") || n.startsWith("tabela-aferentes-")
                        || n.startsWith("tabela-unidades-motoras-") || n.startsWith("tabela-interneuronios"))
                .toList();
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(scenario(id).legacy());
    }

    /** One run, with the settings added; a duration of 0 keeps that of the scenario. */
    private static Recorder run(String id, long seed, double durationMs, Map<String, Object> added) throws Exception {
        Scenario base = scenario(id);
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        config = LegacyConfigurations.store(LegacyConfigurations.load(config), config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed,
                durationMs > 0 ? durationMs : base.durationMs(), base.stepMs(), Scenario.ENGINE_LEGACY,
                LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    private static List<Double> column(Recorder r, String name, String header) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        int k = List.of(csv.lines().findFirst().orElseThrow().split(",")).indexOf(header);
        assertThat(k).as("column %s of %s", header, name).isNotNegative();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[k])).toList();
    }
}
