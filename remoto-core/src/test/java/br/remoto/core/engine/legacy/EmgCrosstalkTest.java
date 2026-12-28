package br.remoto.core.engine.legacy;

import br.remoto.core.engine.Seeds;
import br.remoto.core.model.emg.BandPassFilter;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The crosstalk of the surface EMG between muscles as an option (scenario setting "emgCrosstalk",
 * issue #111): the electrode over a muscle picks up its own EMG plus a constant fraction of the EMG
 * of each other muscle, in the outputs {@code emg-eletrodo-bruto-<muscle>} and
 * {@code emg-eletrodo-<muscle>}.
 *
 * <p>The runs are those of {@code legacy-h-reflex-m-wave}, with the two gastrocnemii turned on
 * besides the soleus and a pulse of 60 mA on the posterior tibial nerve, which gives an M wave in
 * the three, 30 ms.
 */
class EmgCrosstalkTest {

    private static final String M_WAVE = "legacy-h-reflex-m-wave";

    private static final Map<String, Object> CROSSTALK = Map.of("emgCrosstalk",
            Map.of("MG>SOL", 0.1, "LG>SOL", 0.2, "SOL>LG", 0.05));

    @Test
    void withoutAFractionNothingChanges() throws Exception {
        Recorder missing = run(Map.of());
        Recorder zero = run(Map.of("emgCrosstalk", Map.of("MG>SOL", 0.0, "SOL>LG", 0.0)));
        assertThat(zero.outputs).as("0 is the original, bit for bit").isEqualTo(missing.outputs);
        assertThat(missing.outputs.keySet()).as("no electrode output without a fraction")
                .noneMatch(name -> name.startsWith("emg-eletrodo-"));
    }

    /**
     * The raw EMG at the electrode is, sample by sample, the raw EMG of its muscle plus the fractions
     * of the raw EMG of the others, and the filtered one is that sum with the noise and the filter of
     * the EMG of the muscle. Nothing else changes: the other outputs are those of the run without the
     * setting, apart from the catalog, which lists the new ones.
     */
    @Test
    void theElectrodeSumsItsMuscleAndTheFractionsOfTheOthers() throws Exception {
        Recorder plain = run(Map.of());
        Recorder r = run(CROSSTALK);
        for (String m : new String[] {ReMoto.SOL, ReMoto.MG, ReMoto.LG}) {
            double[] raw = values(r, "emg-bruto-" + m);
            double peak = 0;
            for (double v : raw) {
                peak = Math.max(peak, Math.abs(v));
            }
            System.out.printf("largest |raw EMG| of %s: %.3f mV%n", m, peak);
            assertThat(peak).as("an M wave in %s", m).isGreaterThan(0.1);
        }
        for (String name : plain.outputs.keySet()) {
            if (!name.equals(LegacyResults.CATALOG)) {
                assertThat(r.outputs.get(name)).as(name).isEqualTo(plain.outputs.get(name));
            }
        }
        assertThat(r.outputs.keySet()).filteredOn(name -> name.startsWith("emg-eletrodo-"))
                .containsExactlyInAnyOrder("emg-eletrodo-SOL", "emg-eletrodo-bruto-SOL",
                        "emg-eletrodo-LG", "emg-eletrodo-bruto-LG");
        assertThat(r.outputs.get(LegacyResults.CATALOG)).contains("emg-eletrodo-SOL,", "emg-eletrodo-bruto-LG,");

        double[] sol = values(r, "emg-bruto-SOL");
        double[] mg = values(r, "emg-bruto-MG");
        double[] lg = values(r, "emg-bruto-LG");
        double[] atSol = values(r, "emg-eletrodo-bruto-SOL");
        double[] atLg = values(r, "emg-eletrodo-bruto-LG");
        double moved = 0;
        for (int i = 0; i < sol.length; i++) {
            assertThat(atSol[i]).as("SOL at %d", i).isEqualTo(sol[i] + 0.1 * mg[i] + 0.2 * lg[i]);
            assertThat(atLg[i]).as("LG at %d", i).isEqualTo(lg[i] + 0.05 * sol[i]);
            moved = Math.max(moved, Math.abs(atSol[i] - sol[i]));
        }
        System.out.printf("largest crosstalk at the electrode over SOL: %.3f mV%n", moved);
        assertThat(moved).isGreaterThan(0.01);

        for (String m : new String[] {ReMoto.SOL, ReMoto.LG}) {
            double[] at = values(r, "emg-eletrodo-bruto-" + m);
            double[] filtered = values(r, "emg-eletrodo-" + m);
            double[] expected = filtered(at, r, m);
            for (int i = 0; i < at.length; i++) {
                assertThat(filtered[i]).as("%s at %d", m, i).isCloseTo(expected[i], within(1e-12));
            }
        }
    }

    @Test
    void aFractionOutOfItsRangeIsRefused() {
        for (double fraction : new double[] {-0.1, 1.5, Double.NaN}) {
            assertThatThrownBy(() -> run(Map.of("emgCrosstalk", Map.of("MG>SOL", fraction))))
                    .as("%s", fraction).hasMessageContaining("goes from 0 (none) to 1");
        }
    }

    /** The noise and the filter of {@code emg-<muscle>}: uniform noise of zero mean and mean absolute value |EMG| × noiseEMG, 50 to 1000 Hz. */
    private static double[] filtered(double[] raw, Recorder r, String m) throws Exception {
        double step = 0.05;
        double noiseEmg = LegacyConfigurations.load(LegacyJson.toConfig(scenario(M_WAVE).legacy()))
                .getMiscellaneous(ReMoto.noiseEMG);
        double meanNoise = 0;
        for (double v : raw) {
            meanNoise += Math.abs(v);
        }
        meanNoise = meanNoise / raw.length * noiseEmg;
        BandPassFilter filter = new BandPassFilter(50, 1000, step * 1e-3);
        RandomGenerator noise = Seeds.stream(1, "emg-ruido/" + m);
        double[] y = new double[raw.length];
        for (int i = 0; i < raw.length; i++) {
            y[i] = filter.next(raw[i] + 2 * meanNoise * (2 * noise.nextDouble() - 1));
        }
        return y;
    }

    private static double[] values(Recorder r, String name) {
        String[] lines = r.outputs.get(name).split("\n");
        double[] v = new double[lines.length - 1];
        for (int i = 1; i < lines.length; i++) {
            v[i - 1] = Double.parseDouble(lines[i].substring(lines[i].indexOf(',') + 1));
        }
        return v;
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    /** The M wave of a pulse of 60 mA, these settings, seed 1, 30 ms. */
    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario(M_WAVE);
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        Configuration conf = LegacyConfigurations.load(config);
        conf.getAllNerves().forEach(n -> {
            NerveVO v = (NerveVO) n;
            if (v.isActive()) {
                v.setAmp(60);
            }
        });
        // the motoneurons and the motor units of the two gastrocnemii, off in the scenario
        for (Object o : conf.getNeuronTypes()) {
            if (o instanceof NeuronVO neu && ReMoto.MN.equals(neu.getCategory())
                    && (ReMoto.MG.equals(neu.getCdNucleus()) || ReMoto.LG.equals(neu.getCdNucleus()))) {
                neu.setActive(true);
            }
        }
        for (Object o : conf.getMotorunitsTypes()) {
            if (o instanceof MotorUnitVO mu && (ReMoto.MG.equals(mu.getCdNucleus()) || ReMoto.LG.equals(mu.getCdNucleus()))) {
                mu.setActive(true);
            }
        }
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), 1, 30,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
