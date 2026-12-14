package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.neuron.Miscellaneous;
import br.remoto.core.simulation.neuron.NeuralTract;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spike trains given to a descending tract in place of its gamma process (scenario settings
 * "tractSpikeTrains", issue #106). The scenario is {@code projectfr-descending-command}, cut to
 * {@link #DURATION_MS}: 400 axons of the tract CM_ext, a gamma process of order 10 at 60 Hz from 0 ms,
 * drive the motoneurons of the soleus.
 */
class TractSpikeTrainsTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "projectfr-descending-command.json");
    private static final String TRACT = "DT:CM_ext";
    private static final String TRACT_SPIKES = "disparos-DT-CM_ext";
    private static final String TRACT_MEAN = "trato-isi-medio-CM_ext";
    private static final String SUMMARY = "tabela-resumo";
    private static final int AXONS = 400;
    private static final double DURATION_MS = 300;

    /**
     * The spikes the generator fires, given back as trains, give the same run: every output of the
     * motoneurons, the muscles and the joint is the same, character by character. The train of the
     * tract loses only the first record of each axon, the one the generator makes at its reset
     * (at 0 ms here), which never reached the synapses; and the mean interval of the generator,
     * which no longer describes the spikes of the tract, is not an output.
     */
    @Test
    void theSpikesOfTheGeneratorGivenBackGiveTheSameRun() throws Exception {
        Recorder generated = run(Map.of());
        Map<Integer, List<Double>> byAxon = byAxon(spikes(generated, TRACT_SPIKES));
        assertThat(byAxon).as("every axon has at least the record of the reset").hasSize(AXONS);

        List<List<Double>> trains = new ArrayList<>();
        int total = 0;
        for (int axon = 0; axon < AXONS; axon++) {
            List<Double> times = byAxon.get(axon);
            assertThat(times.get(0)).as("the record of the reset of axon %d", axon).isEqualTo(0.0);
            List<Double> train = times.subList(1, times.size());
            trains.add(train);
            total += train.size();
        }
        assertThat(total).as("spikes the tract fired in %.0f ms", DURATION_MS).isGreaterThan(AXONS * 10);

        Recorder given = run(Map.of(TRACT, trains));

        Map<String, String> expected = new TreeMap<>(generated.outputs);
        expected.remove(TRACT_SPIKES);
        expected.remove(TRACT_MEAN);
        // the catalog of the outputs loses the line of the mean interval, and only it
        String catalog = expected.get("catalogo");
        assertThat(catalog).contains("\n" + TRACT_MEAN + ",");
        expected.put("catalogo", catalog.lines().filter(l -> !l.startsWith(TRACT_MEAN + ","))
                .map(l -> l + "\n").reduce("", String::concat));
        Map<String, String> actual = new TreeMap<>(given.outputs);
        assertThat(actual).as("the mean interval of the generator is not an output").doesNotContainKey(TRACT_MEAN);
        String givenTract = actual.remove(TRACT_SPIKES);
        assertThat(actual.keySet()).isEqualTo(expected.keySet());
        List<String> differ = expected.keySet().stream().filter(n -> !expected.get(n).equals(actual.get(n))).toList();
        assertThat(differ).as("the outputs that are not the same, character by character").containsExactly(SUMMARY);

        // the summary differs only in the rows of the tract, by the record of the reset
        String tractRow = "DT,TR,CM_ext,";
        assertThat(actual.get(SUMMARY).lines().filter(l -> !l.startsWith(tractRow)))
                .containsExactlyElementsOf(expected.get(SUMMARY).lines().filter(l -> !l.startsWith(tractRow)).toList());
        List<String> before = expected.get(SUMMARY).lines().filter(l -> l.startsWith(tractRow)).toList();
        List<String> after = actual.get(SUMMARY).lines().filter(l -> l.startsWith(tractRow)).toList();
        assertThat(after).hasSize(AXONS).hasSameSizeAs(before);
        for (int i = 0; i < AXONS; i++) {
            int spikesBefore = Integer.parseInt(before.get(i).split(",")[5]);
            int spikesAfter = Integer.parseInt(after.get(i).split(",")[5]);
            assertThat(spikesAfter).as("spikes of axon %d without the record of the reset", i).isEqualTo(spikesBefore - 1);
        }
        assertThat(expected).as("the soleus fires").containsKey("disparos-SOL");
        assertThat(spikes(generated, "disparos-SOL")).as("spikes of the soleus").isNotEmpty();

        List<double[]> withoutReset = spikes(generated, TRACT_SPIKES).stream().filter(s -> s[0] > 0).toList();
        assertThat(spikes(givenTract)).usingElementComparator(TractSpikeTrainsTest::compare)
                .as("the train of the tract is the one given").containsExactlyElementsOf(withoutReset);
    }

    /** A spike reaches the synapses at the step nearest its time; axons without spikes stay silent. */
    @Test
    void aSpikeGoesOutAtTheStepNearestItsTime() throws Exception {
        List<List<Double>> trains = new ArrayList<>();
        for (int axon = 0; axon < AXONS; axon++) {
            // axon 9: two spikes nearer than the step of 0.05 ms go out together, in the same step
            trains.add(axon == 7 ? List.of(0.0, 100.02, 100.03, 250.0)
                    : axon == 9 ? List.of(200.01, 200.02) : List.of());
        }
        List<double[]> spikes = spikes(run(Map.of(TRACT, trains)), TRACT_SPIKES);

        assertThat(spikes).usingElementComparator((a, b) -> Math.abs(a[0] - b[0]) < 1e-9 && a[1] == b[1] ? 0 : 1)
                .containsExactly(new double[] {0, 7}, new double[] {100.0, 7}, new double[] {100.05, 7},
                        new double[] {200.0, 9}, new double[] {200.0, 9}, new double[] {250.0, 7});
    }

    @Test
    void theNumberOfTrainsMustBeTheQuantityOfTheTract() throws Exception {
        List<List<Double>> trains = new ArrayList<>();
        for (int axon = 0; axon < AXONS - 1; axon++) {
            trains.add(List.of());
        }
        assertThatThrownBy(() -> LegacyConfigurations.load(config(Map.of(TRACT, trains))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(TRACT).hasMessageContaining("400").hasMessageContaining("399");

        // and when the quantity changes after the trains were read, the run says so
        NeuronVO tract = new NeuronVO();
        tract.setCategory(ReMoto.TR);
        tract.setCdNucleus(ReMoto.DT);
        tract.setType("CM_ext");
        tract.setDistribution("Gm");
        tract.setCdSignal("none");
        tract.setModType("ISI");
        tract.setMean(10);
        tract.setQuantity(3);
        tract.setSpikeTrains(new double[][] {{1}, {2}});
        Miscellaneous misc = new Miscellaneous();
        misc.setStep(0.05);
        assertThat(new NeuralTract(tract, 1, misc, true).firesGivenTrain()).isTrue();
        assertThatThrownBy(() -> new NeuralTract(tract, 2, misc, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("2 trens");
    }

    @Test
    void timesBelowZeroOrThatGoBackAreRefused() {
        NeuronVO tract = new NeuronVO();
        assertThatThrownBy(() -> tract.setSpikeTrains(new double[][] {{-0.1}})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tract.setSpikeTrains(new double[][] {{5, 3}})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tract.setSpikeTrains(new double[][] {{5, 5}})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tract.setSpikeTrains(new double[][] {{Double.NaN}})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> tract.setSpikeTrains(new double[][] {null})).isInstanceOf(IllegalArgumentException.class);
        tract.setSpikeTrains(new double[][] {{0, 1.5, 3}, {}});
        assertThat(tract.getSpikeTrainCount()).isEqualTo(2);
        assertThat(tract.getSpikeTrain(0)).containsExactly(0, 1.5, 3);
    }

    /** The editor keeps the trains it read, and writes nothing for a tract without them. */
    @Test
    void theSettingsKeepTheTrains() throws Exception {
        LegacyConfig without = config(Map.of());
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(without), without).settings())
                .doesNotContainKey(LegacySettings.TRACT_SPIKE_TRAINS);

        List<List<Double>> trains = new ArrayList<>();
        for (int axon = 0; axon < AXONS; axon++) {
            trains.add(axon % 2 == 0 ? List.of(1.0 + axon, 2.5 + axon) : List.of());
        }
        LegacyConfig with = config(Map.of(TRACT, trains));
        Configuration conf = LegacyConfigurations.load(with);
        LegacyConfig stored = LegacyConfigurations.store(conf, with);

        assertThat(stored.settings().get(LegacySettings.TRACT_SPIKE_TRAINS)).isEqualTo(Map.of(TRACT, trains));
        for (Object o : conf.getNeuronTypes(ReMoto.DT, ReMoto.TR)) {
            NeuronVO neu = (NeuronVO) o;
            assertThat(neu.hasSpikeTrains()).as(neu.getType()).isEqualTo("CM_ext".equals(neu.getType()));
        }
    }

    /**
     * Another quantity for a tract with trains is not written: load would refuse what store wrote,
     * as it did when the editor saved 300 axons with the 400 trains of C9 (review of issue #106).
     */
    @Test
    void theSettingsAreNotWrittenWithAnotherQuantityForTheTrains() throws Exception {
        List<List<Double>> trains = new ArrayList<>();
        for (int axon = 0; axon < AXONS; axon++) {
            trains.add(List.of(1.0 + axon));
        }
        LegacyConfig with = config(Map.of(TRACT, trains));
        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getNeuronTypes(ReMoto.DT, ReMoto.TR)) {
            NeuronVO neu = (NeuronVO) o;
            if (neu.hasSpikeTrains()) {
                neu.setQuantity(300);
            }
        }

        assertThatThrownBy(() -> LegacyConfigurations.store(conf, with))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(TRACT).hasMessageContaining("300").hasMessageContaining("400");
    }

    private static int compare(double[] a, double[] b) {
        return a[0] == b[0] && a[1] == b[1] ? 0 : 1;
    }

    private static Recorder run(Map<String, Object> trains) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), DURATION_MS,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config(trains)));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** The configuration of the scenario with these trains in its settings. */
    private static LegacyConfig config(Map<String, Object> trains) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        if (trains.isEmpty()) {
            return config;
        }
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(LegacySettings.TRACT_SPIKE_TRAINS, trains);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    /** The spike times of each unit of a spike output, in order. */
    private static Map<Integer, List<Double>> byAxon(List<double[]> spikes) {
        Map<Integer, List<Double>> byAxon = new TreeMap<>();
        for (double[] s : spikes) {
            byAxon.computeIfAbsent((int) s[1], k -> new ArrayList<>()).add(s[0]);
        }
        return byAxon;
    }

    private static List<double[]> spikes(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as(name).isNotNull();
        return spikes(csv);
    }

    /** The spikes of an output as {time, unit}. */
    private static List<double[]> spikes(String csv) {
        return csv.lines().skip(1).map(l -> l.split(","))
                .map(f -> new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])}).toList();
    }
}
