package br.remoto.core.engine.legacy;

import br.remoto.core.model.muscle.MotorUnit;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The MUAP of the Fortran ReMoto (scenario settings "muapModel", issue #87), as in
 * {@code MotorUnit.f90} of ReMoto_AIDP: the curves of Hermite-Rodriguez with the factors 1.19 and
 * 0.69 and no normalization of the peak, the curve drawn for each unit, and 5% of Gaussian
 * dispersion on the amplitude and on the duration.
 *
 * <p>With the amplitude factor A and the duration λ, the first curve,
 * {@code 1.19·A·t·exp(−(t/λ)²)/λ}, peaks at {@code t = λ/√2} with
 * {@code 1.19·e^(−1/2)/√2·A = 0.5104·A}; the second, {@code 0.69·A·(1 − 2(t/λ)²)·exp(−(t/λ)²)},
 * peaks at {@code t = 0} with {@code 0.69·A}. The MUAP of the original normalizes both to A, so the
 * same factors make the original's MUAP 1.96 and 1.45 times larger.
 */
class FortranMuapTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final String AMPLITUDE = "amplitude_muap[mV]";

    /** The two curves of one unit, with one spike at 0 ms, A = 1 mV and λ = 1 ms. */
    @Test
    void theCurvesHaveThePeaksOfTheFortran() {
        assertThat(peak(1, true)).isCloseTo(1.19 * Math.exp(-0.5) / Math.sqrt(2), within(1e-4));
        assertThat(peak(2, true)).isCloseTo(0.69, within(1e-4));
        assertThat(peak(1, false)).as("the original, normalized to the peak").isCloseTo(1.0, within(1e-4));
        assertThat(peak(2, false)).isCloseTo(1.0, within(1e-4));
    }

    /**
     * The draws change the EMG and nothing else: every spike and every force are those of the run
     * without the key; the amplitude of each unit is the original's times 1 + 0.05·N(0, 1), the other
     * columns of the table of motor units are the same, and the EMG of the muscle changes.
     */
    @Test
    void theDrawsChangeTheEmgAndNothingElse() throws Exception {
        Recorder fortran = run(1, Map.of("muapModel", Map.of("SOL", "fortran")));
        Recorder original = run(1, Map.of());

        for (String name : original.outputs.keySet()) {
            if (!name.contains("emg") && !name.equals("tabela-unidades-motoras-SOL")) {
                assertThat(fortran.outputs.get(name)).as(name).isEqualTo(original.outputs.get(name));
            }
        }
        assertThat(fortran.outputs.get("emg-bruto-SOL")).isNotEqualTo(original.outputs.get("emg-bruto-SOL"));

        List<Double> a = column(fortran, AMPLITUDE);
        List<Double> b = column(original, AMPLITUDE);
        double[] ratio = new double[a.size()];
        for (int i = 0; i < a.size(); i++) {
            ratio[i] = a.get(i) / b.get(i);
        }
        double mean = java.util.Arrays.stream(ratio).average().orElseThrow();
        double sd = Math.sqrt(java.util.Arrays.stream(ratio).map(x -> (x - mean) * (x - mean)).sum() / (ratio.length - 1));
        assertThat(ratio).hasSize(900);
        assertThat(mean).as("the dispersion has no bias").isCloseTo(1.0, within(4 * 0.05 / Math.sqrt(900)));
        assertThat(sd).as("5%% of dispersion, measured %.4f", sd).isCloseTo(0.05, within(0.005));
        for (String other : List.of("pico_abalo[N]", "tempo_contracao[ms]", "posicao_y[mm]", "atenuacao[%]")) {
            assertThat(column(fortran, other)).as(other).isEqualTo(column(original, other));
        }
    }

    /** The draws follow the seed of the scenario, as the ten trials of the Fortran do. */
    @Test
    void theDrawsFollowTheSeed() throws Exception {
        Map<String, Object> key = Map.of("muapModel", Map.of("SOL", "fortran"));
        assertThat(column(run(2, key), AMPLITUDE)).isNotEqualTo(column(run(1, key), AMPLITUDE));
    }

    @Test
    void theModelStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config();
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("muapModel", Map.of("SOL", "fortran"));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getMotorunitsTypes()) {
            MotorUnitVO mu = (MotorUnitVO) o;
            if (ReMoto.SOL.equals(mu.getCdNucleus())) {
                assertThat(mu.getMuapModel()).as("every type of the muscle").isEqualTo("fortran");
            }
        }
        assertThat(LegacyConfigurations.store(conf, with).settings().get("muapModel")).isEqualTo(Map.of("SOL", "fortran"));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .doesNotContainKey("muapModel");

        LegacyConfig unknown = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                Map.of("muapModel", Map.of("SOL", "fortan")));
        assertThatThrownBy(() -> LegacyConfigurations.load(unknown)).isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ support

    private static double peak(int hrType, boolean fortran) {
        MotorUnit unit = new MotorUnit(1, "S", "SOL-S-1", new MotorUnit.EndPlate() {
            public int size() {
                return 1;
            }

            public double spike(int i) {
                return 0;
            }
        });
        unit.setAmpEMG(1);
        unit.setLambdaEMG(1);
        unit.setHrType(hrType);
        unit.setFortranMuap(fortran);
        unit.resetEmg(false);
        double peak = 0;
        for (int i = 0; i <= 10_000; i++) {
            peak = Math.max(peak, unit.emg(i * 0.001));
        }
        return peak;
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", M_WAVE + ".json")), Scenario.class);
    }

    private static LegacyConfig config() throws Exception {
        return LegacyJson.toConfig(scenario().legacy());
    }

    private static Recorder run(long seed, Map<String, Object> added) throws Exception {
        Scenario base = scenario();
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        config = LegacyConfigurations.store(LegacyConfigurations.load(config), config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed, base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    private static List<Double> column(Recorder r, String header) {
        String csv = r.outputs.get("tabela-unidades-motoras-SOL");
        assertThat(csv).isNotNull();
        int k = List.of(csv.lines().findFirst().orElseThrow().split(",")).indexOf(header);
        assertThat(k).as("column %s", header).isNotNegative();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[k])).toList();
    }
}
