package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.factory.NetworkFactory;
import br.remoto.core.simulation.neuron.Neuron;
import br.remoto.core.simulation.neuron.SensoryFiber;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The loss of afferent fibers (scenario settings "afferentLoss", issue #107), counted from the
 * largest fiber of a type down. The scenario is {@code projectfr-h-reflex-m-wave}: a 1 ms pulse on
 * the tibial nerve at 5 ms gives the M wave of the soleus and, through the Ia afferents of the
 * soleus (400) and of the lateral gastrocnemius (160), the H reflex. The pulse is raised from 12 to
 * 14 mA, where the H reflex is larger, as in the public scenario {@code h-reflex-afferent-loss}.
 */
class AfferentLossTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "projectfr-h-reflex-m-wave.json");
    private static final double PEAK_MA = 14;

    /** The M wave comes before this instant (ms); the H reflex, after it. */
    private static final double H_FROM_MS = 28;

    @Test
    void theLossCountsFromTheLargestFiberAndTheOthersStayAsTheyWere() throws Exception {
        List<SensoryFiber> before = fibers(Map.of());
        List<SensoryFiber> after = fibers(Map.of("SOL:Ia", 0.25));

        assertThat(after).hasSameSizeAs(before);
        for (int i = 0; i < after.size(); i++) {
            SensoryFiber f = after.get(i);
            boolean largest = "SOL".equals(f.getCdNucleus()) && f.getIndex() >= 300;
            assertThat(f.isLost()).as("%s:%s %d", f.getCdNucleus(), f.getType(), f.getIndex()).isEqualTo(largest);
            assertThat(f.getAxonThreshold()).as("the draws of the others stay").isEqualTo(before.get(i).getAxonThreshold());
            assertThat(f.getAxonConductionVelocity()).isEqualTo(before.get(i).getAxonConductionVelocity());
        }
        List<SensoryFiber> soleus = after.stream().filter(f -> "SOL".equals(f.getCdNucleus())).toList();
        double lostThreshold = soleus.stream().filter(SensoryFiber::isLost)
                .mapToDouble(SensoryFiber::getAxonThreshold).average().orElseThrow();
        double keptThreshold = soleus.stream().filter(f -> !f.isLost())
                .mapToDouble(SensoryFiber::getAxonThreshold).average().orElseThrow();
        assertThat(lostThreshold).as("the lost fibers are the ones with the lowest threshold, the largest")
                .isLessThan(keptThreshold);
    }

    @Test
    void aLossOfZeroChangesNothing() throws Exception {
        Recorder without = run(Map.of());
        Recorder zero = run(Map.of("SOL:Ia", 0.0));

        assertThat(zero.outputs.keySet()).isEqualTo(without.outputs.keySet());
        for (String name : without.outputs.keySet()) {
            assertThat(zero.outputs.get(name)).as(name).isEqualTo(without.outputs.get(name));
        }
    }

    /**
     * The H reflex falls as the largest Ia fibers of the soleus are lost, and disappears, while the
     * M wave, which does not go through the afferents, stays the same, sample by sample. The fibers
     * that stay answer the stimulus as before.
     */
    @Test
    void theHReflexFallsAndDisappearsAndTheMWaveStays() throws Exception {
        double[] losses = {0, 0.1, 0.2, 0.4};
        Recorder[] runs = new Recorder[losses.length];
        for (int i = 0; i < losses.length; i++) {
            runs[i] = run(losses[i] == 0 ? Map.of() : Map.of("SOL:Ia", losses[i]));
        }

        List<double[]> m0 = series(runs[0], "emg-bruto-SOL", 0, H_FROM_MS);
        double before = Double.MAX_VALUE;
        for (int i = 0; i < losses.length; i++) {
            List<double[]> m = series(runs[i], "emg-bruto-SOL", 0, H_FROM_MS);
            assertThat(m).as("the EMG before the H reflex at a loss of %.1f", losses[i])
                    .usingElementComparator(AfferentLossTest::compare).containsExactlyElementsOf(m0);
            double h = peakToPeak(series(runs[i], "emg-bruto-SOL", H_FROM_MS, Double.MAX_VALUE));
            assertThat(h).as("the H reflex at a loss of %.1f against the one before (mV)", losses[i]).isLessThan(before);
            before = h;
        }
        assertThat(before).as("the H reflex with 40% of the Ia fibers of the soleus lost (mV): what is left is the"
                + " rounding of the tail of the M wave").isLessThan(1e-9);
        assertThat(spikes(runs[losses.length - 1], "disparos-SOL").stream().filter(s -> s[0] >= H_FROM_MS))
                .as("no motoneuron of the soleus fires in the H reflex").isEmpty();

        List<double[]> all = spikes(runs[0], "disparos-estimulo-SOL-Ia");
        List<double[]> kept = spikes(runs[2], "disparos-estimulo-SOL-Ia");
        assertThat(all).as("the pulse fires Ia fibers of the soleus").isNotEmpty();
        assertThat(kept).usingElementComparator(AfferentLossTest::compare)
                .as("with 20% lost, the stimulus fires the fibers it fired among the 320 that stay, indices 0 to 319")
                .containsExactlyElementsOf(all.stream().filter(s -> s[1] < 320).toList());
    }

    /** The editor writes only a type whose loss is not 0, and reads it back. */
    @Test
    void theSettingsKeepOnlyATypeWithALoss() throws Exception {
        LegacyConfig original = config(Map.of());
        Configuration conf = LegacyConfigurations.load(original);
        assertThat(LegacyConfigurations.store(conf, original).settings())
                .doesNotContainKey(LegacySettings.AFFERENT_LOSS);

        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.AF)) {
            if ("Ia".equals(((NeuronVO) o).getType())) {
                ((NeuronVO) o).setAfferentLoss(0.3);
            }
        }
        LegacyConfig stored = LegacyConfigurations.store(conf, original);

        assertThat(stored.settings().get(LegacySettings.AFFERENT_LOSS)).isEqualTo(Map.of("SOL:Ia", 0.3));
        for (Object o : LegacyConfigurations.load(stored).getNeuronTypes(ReMoto.SOL, ReMoto.AF)) {
            NeuronVO neu = (NeuronVO) o;
            assertThat(neu.getAfferentLoss()).as(neu.getType()).isEqualTo("Ia".equals(neu.getType()) ? 0.3 : 0.0);
        }
    }

    @Test
    void aFractionOutsideZeroToOneIsRefused() {
        NeuronVO neuron = new NeuronVO();
        assertThatThrownBy(() -> neuron.setAfferentLoss(-0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setAfferentLoss(1.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> neuron.setAfferentLoss(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
    }

    private static int compare(double[] a, double[] b) {
        return a[0] == b[0] && a[1] == b[1] ? 0 : 1;
    }

    /** The afferent fibers of the scenario, built by the factory of the engine, by nucleus, type and index. */
    private static List<SensoryFiber> fibers(Map<String, Object> loss) throws Exception {
        Configuration conf = LegacyConfigurations.load(config(loss));
        Neuron[][] neurons = new Neuron[conf.getJointVO().getNumNuclei() + 1][];
        Rng.seed(1);
        try {
            new NetworkFactory().createNeurons(conf, neurons);
        } finally {
            Rng.reset();
        }
        List<SensoryFiber> fibers = new ArrayList<>();
        for (Neuron[] nucleus : neurons) {
            for (Neuron neuron : nucleus == null ? new Neuron[0] : nucleus) {
                if (neuron instanceof SensoryFiber f) {
                    fibers.add(f);
                }
            }
        }
        fibers.sort(Comparator.comparing(Neuron::getCdNucleus).thenComparing(Neuron::getType)
                .thenComparingInt(Neuron::getIndex));
        return fibers;
    }

    private static Recorder run(Map<String, Object> loss) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = config(loss);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** The scenario with the pulse at {@link #PEAK_MA} and these losses. */
    private static LegacyConfig config(Map<String, Object> loss) throws Exception {
        Scenario base = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        LegacyConfig config = LegacyJson.toConfig(base.legacy());
        Configuration conf = LegacyConfigurations.load(config);
        for (Object o : conf.getAllNerves()) {
            if (o instanceof NerveVO nerve && "PTN".equals(nerve.getCdNerve())) {
                assertThat(nerve.getAmp()).as("the pulse of the scenario (mA)").isEqualTo(12.0);
                nerve.setAmp(PEAK_MA);
            }
        }
        config = LegacyConfigurations.store(conf, config);
        if (loss.isEmpty()) {
            return config;
        }
        Map<String, Object> settings = new LinkedHashMap<>(config.settings());
        settings.put(LegacySettings.AFFERENT_LOSS, loss);
        return new LegacyConfig(config.format(), config.idConfiguration(), config.tables(), settings);
    }

    /** The spikes of an output as {time, unit}. */
    private static List<double[]> spikes(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as(name).isNotNull();
        return csv.lines().skip(1).map(l -> l.split(","))
                .map(f -> new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])}).toList();
    }

    /** The points of a series output in [fromMs, untilMs), as {time, value}. */
    private static List<double[]> series(Recorder r, String name, double fromMs, double untilMs) {
        return spikes(r, name).stream().filter(p -> p[0] >= fromMs && p[0] < untilMs).toList();
    }

    private static double peakToPeak(List<double[]> points) {
        return points.stream().mapToDouble(p -> p[1]).max().orElseThrow()
                - points.stream().mapToDouble(p -> p[1]).min().orElseThrow();
    }
}
