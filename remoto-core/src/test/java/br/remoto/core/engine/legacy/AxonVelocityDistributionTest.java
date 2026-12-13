package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NeuronVO;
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
 * The conduction velocities drawn from a truncated Gaussian (scenario settings
 * "axonVelocityDistribution", issue #86), as the Fortran ReMoto for demyelinating diseases draws
 * them: sorted along the pool, with a seed of their own.
 *
 * <p>The distribution is that of the soleus in S1 of the Fortran program
 * ({@code confForceTasK_S1.rmto}): mean 18 m/s, standard deviation 7.4 m/s, from 5 to 40 m/s. Cut
 * there, a Gaussian has mean 18.62 m/s and standard deviation 6.86 m/s (computed below by
 * integration). The 900 motoneurons of {@code projectfr-h-reflex-m-wave} give a sample mean with a
 * standard error of about 0.23 m/s.
 */
class AxonVelocityDistributionTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final Map<String, Object> S1 = Map.of("mean", 18.0, "sd", 7.4, "min", 5.0, "max", 40.0);
    private static final String VELOCITY = "velocidade_axonio[m/s]";

    @Test
    void theVelocitiesOfThePoolFollowTheTruncatedGaussianFromTheSlowest() throws Exception {
        Recorder r = run(M_WAVE, 1, Map.of("axonVelocityDistribution", Map.of("SOL", S1)));
        List<Double> v = byUnit(r, "tabela-motoneuronios-SOL", VELOCITY);

        assertThat(v).hasSize(900).allMatch(x -> x > 5 && x < 40);
        for (int i = 1; i < v.size(); i++) {
            assertThat(v.get(i)).as("unit %d, sorted from the slowest, the first S", i + 1)
                    .isGreaterThanOrEqualTo(v.get(i - 1));
        }
        double[] expected = truncatedMoments(18, 7.4, 5, 40);
        double mean = v.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        double sd = Math.sqrt(v.stream().mapToDouble(x -> (x - mean) * (x - mean)).sum() / (v.size() - 1));
        assertThat(expected[0]).isCloseTo(18.62, within(0.01));
        assertThat(mean).as("if this fails, the draw is not the truncated Gaussian of the Fortran")
                .isCloseTo(expected[0], within(4 * expected[1] / Math.sqrt(v.size())));
        assertThat(sd).isCloseTo(expected[1], within(0.1 * expected[1]));
    }

    /**
     * The velocities do not follow the seed of the scenario, as in the Fortran, where the ten trials
     * of a study have the same axons; and drawing them changes no other number: the thresholds of
     * the motoneurons and every column of the afferents are those of the run without the key.
     */
    @Test
    void theVelocitiesHaveASeedOfTheirOwnAndChangeNoOtherDraw() throws Exception {
        Map<String, Object> key = Map.of("axonVelocityDistribution", Map.of("SOL", S1));
        Recorder seed1 = run(M_WAVE, 1, key);
        Recorder seed2 = run(M_WAVE, 2, key);
        Recorder without = run(M_WAVE, 1, Map.of());

        assertThat(column(seed2, "tabela-motoneuronios-SOL", VELOCITY))
                .isEqualTo(column(seed1, "tabela-motoneuronios-SOL", VELOCITY));
        assertThat(column(seed2, "tabela-motoneuronios-SOL", "limiar[mV]"))
                .as("the other draws do follow the seed")
                .isNotEqualTo(column(seed1, "tabela-motoneuronios-SOL", "limiar[mV]"));
        for (String other : List.of("limiar[mV]", "resistencia_entrada[MOhm]", "limiar_axonio[mA]", "posicao")) {
            assertThat(column(seed1, "tabela-motoneuronios-SOL", other)).as(other)
                    .isEqualTo(column(without, "tabela-motoneuronios-SOL", other));
        }
        assertThat(seed1.outputs.get("tabela-aferentes-SOL")).isEqualTo(without.outputs.get("tabela-aferentes-SOL"));
    }

    /** An afferent takes its own distribution, "nucleus:type", after the draws of the original. */
    @Test
    void anAfferentTakesItsOwnDistribution() throws Exception {
        Map<String, Object> ia = Map.of("mean", 64.5, "sd", 3.3, "min", 62.0, "max", 67.0);
        Recorder r = run(M_WAVE, 1, Map.of("axonVelocityDistribution", Map.of("SOL:Ia", ia)));
        Recorder without = run(M_WAVE, 1, Map.of());

        List<String> types = texts(r, "tabela-aferentes-SOL", "tipo");
        List<Double> v = column(r, "tabela-aferentes-SOL", VELOCITY);
        List<Double> before = column(without, "tabela-aferentes-SOL", VELOCITY);
        List<Double> ias = new java.util.ArrayList<>();
        for (int i = 0; i < v.size(); i++) {
            if ("Ia".equals(types.get(i))) {
                ias.add(v.get(i));
            } else {
                assertThat(v.get(i)).as("an afferent of another type").isEqualTo(before.get(i));
            }
        }
        assertThat(ias).isNotEmpty().allMatch(x -> x > 62 && x < 67).isSorted();
        assertThat(column(r, "tabela-aferentes-SOL", "limiar_axonio[mA]"))
                .isEqualTo(column(without, "tabela-aferentes-SOL", "limiar_axonio[mA]"));
        assertThat(column(r, "tabela-motoneuronios-SOL", VELOCITY))
                .isEqualTo(column(without, "tabela-motoneuronios-SOL", VELOCITY));
    }

    @Test
    void theDistributionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config(M_WAVE);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("axonVelocityDistribution", Map.of("SOL", S1));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            assertThat(((NeuronVO) o).getVelocityDistribution()).as("every type of the pool")
                    .containsExactly(18.0, 7.4, 5.0, 40.0);
        }
        assertThat(LegacyConfigurations.store(conf, with).settings().get("axonVelocityDistribution"))
                .isEqualTo(Map.of("SOL", S1));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .as("without a distribution, the settings gain nothing").doesNotContainKey("axonVelocityDistribution");
    }

    @Test
    void distributionsThatCannotBeDrawnAreRefused() throws Exception {
        LegacyConfig original = config(M_WAVE);
        List<Map<String, Object>> bad = List.of(
                Map.of("mean", 18.0, "sd", 0.0, "min", 5.0, "max", 40.0),
                Map.of("mean", 18.0, "sd", 7.4, "min", 40.0, "max", 5.0),
                Map.of("mean", 18.0, "sd", 1.0, "min", 30.0, "max", 40.0),
                Map.of("mean", 18.0, "sd", 7.4, "min", 5.0));
        for (Map<String, Object> d : bad) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("axonVelocityDistribution", Map.of("SOL", d)));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", d)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ------------------------------------------------------------------ support

    /** Mean and standard deviation of a Gaussian cut to (min, max), by Simpson's rule. */
    static double[] truncatedMoments(double mean, double sd, double min, double max) {
        int n = 20_000;
        double h = (max - min) / n;
        double m0 = 0;
        double m1 = 0;
        double m2 = 0;
        for (int i = 0; i <= n; i++) {
            double x = min + i * h;
            double w = (i == 0 || i == n) ? 1 : (i % 2 == 1 ? 4 : 2);
            double f = w * Math.exp(-0.5 * Math.pow((x - mean) / sd, 2));
            m0 += f;
            m1 += f * x;
            m2 += f * x * x;
        }
        double mu = m1 / m0;
        return new double[] {mu, Math.sqrt(m2 / m0 - mu * mu)};
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(scenario(id).legacy());
    }

    private static Recorder run(String id, long seed, Map<String, Object> added) throws Exception {
        Scenario base = scenario(id);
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

    private static List<String> texts(Recorder r, String name, String header) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        int k = List.of(csv.lines().findFirst().orElseThrow().split(",")).indexOf(header);
        assertThat(k).as("column %s of %s", header, name).isNotNegative();
        return csv.lines().skip(1).map(l -> l.split(",")[k]).toList();
    }

    /** A column of a table, in the order of the units ("unidade"), not of the rows. */
    private static List<Double> byUnit(Recorder r, String name, String header) {
        List<Double> units = column(r, name, "unidade");
        List<Double> values = column(r, name, header);
        Double[] sorted = new Double[values.size()];
        for (int i = 0; i < values.size(); i++) {
            sorted[units.get(i).intValue() - 1] = values.get(i);
        }
        return List.of(sorted);
    }

    private static List<Double> column(Recorder r, String name, String header) {
        return texts(r, name, header).stream().map(Double::parseDouble).toList();
    }
}
