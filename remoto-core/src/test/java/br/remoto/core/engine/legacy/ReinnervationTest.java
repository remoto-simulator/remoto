package br.remoto.core.engine.legacy;

import br.remoto.core.model.random.Rng;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.MotorUnit;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.Simulation;
import br.remoto.core.simulation.musculotendon.ExtrafusalMuscleSuperClass;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.MotorUnitVO;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * Reinnervation after the loss of motoneurons (scenario settings "reinnervation", issue #91): the
 * units that stay adopt a fraction of the fibers of the lost ones, and every unit that stays has its
 * force and its MUAP multiplied by the same factor.
 *
 * <p>The maximum force of a pool is the sum, over its units, of the force each makes in a fused
 * tetanus: the peak of the twitch times the twitch–tetanus ratio, those of Raikova when the muscle
 * uses that twitch. The critically damped muscle keeps that sum of the whole pool as its maximum.
 * The M wave is that of {@code projectfr-h-reflex-m-wave} with a pulse of 60 mA on the tibial
 * nerve, which excites every motor axon of the soleus that stays.
 */
class ReinnervationTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final String HILL_RAIKOVA = "aidp-force-task-s0";

    /** 10% of the 900 motoneurons of the soleus: units 811 to 900. */
    private static final double FRACTION = 0.1;
    private static final int LAST_KEPT = 810;

    /** Before the H reflex: the spikes of the M wave do not depend on the muscle. */
    private static final double M_WAVE_END_MS = 15;

    /**
     * With the whole fraction the units that stay reach the maximum force of the whole pool, with
     * half of it they recover half of what was lost, and without it they keep that of issue #80; the
     * lost units keep their own, and every unit that stays has the same factor. In each muscle model,
     * with the measure of maximum that model uses.
     */
    @Test
    void theUnitsThatStayRecoverTheGivenFractionOfTheMaximumForce() throws Exception {
        record Case(String scenario, String model, boolean raikova) { }
        for (Case c : List.of(new Case(M_WAVE, null, false), new Case(M_WAVE, ReMoto.Hill, false),
                new Case(M_WAVE, ReMoto.Raikova, true), new Case(HILL_RAIKOVA, null, true))) {
            for (double r : new double[] {0, 0.5, 1}) {
                MotorUnit[] units = units(c.scenario(), Map.of("motoneuronLoss", Map.of("SOL", FRACTION),
                        "reinnervation", Map.of("SOL", r)), c.model());
                double whole = 0, lost = 0, kept = 0, recovered = 0;
                TreeSet<Double> factors = new TreeSet<>();
                for (MotorUnit mu : units) {
                    double maximum = c.raikova() ? mu.getGpeakRaikova() * mu.getTwTetRaikova() : mu.getGpeak() * mu.getTwTet();
                    whole += maximum;
                    if (mu.isLost()) {
                        lost += maximum;
                        assertThat(mu.getReinnervation()).as("a lost unit").isEqualTo(1.0);
                    } else {
                        kept += maximum;
                        recovered += maximum * mu.getReinnervation();
                        factors.add(mu.getReinnervation());
                    }
                }
                String what = c + ", reinnervation " + r;
                assertThat(units).as(what).hasSize(900);
                assertThat(lost).as(what).isPositive();
                assertThat(factors).as("one factor for every unit that stays, " + what).hasSize(1);
                assertThat(recovered).as(what).isCloseTo(kept + r * lost, within(1e-9 * whole));
                if (r == 1) {
                    assertThat(recovered).as(what).isCloseTo(whole, within(1e-9 * whole));
                }
                if (r == 0) {
                    assertThat(factors).as(what).containsExactly(1.0);
                }
            }
        }
        // the critically damped muscle keeps the maximum of the whole pool, by which it normalizes
        ExtrafusalMuscleSuperClass muscle = muscle(M_WAVE, Map.of("motoneuronLoss", Map.of("SOL", FRACTION),
                "reinnervation", Map.of("SOL", 1.0)), null);
        double whole = 0;
        double recovered = 0;
        for (MotorUnit mu : muscle.getMotorunits()) {
            whole += mu.getGpeak() * mu.getTwTet();
            recovered += mu.isLost() ? 0 : mu.getGpeak() * mu.getTwTet() * mu.getReinnervation();
        }
        assertThat(muscle.getMaximumMuscleForce()).isEqualTo(whole);
        assertThat(recovered).isCloseTo(muscle.getMaximumMuscleForce(), within(1e-9 * whole));
    }

    /**
     * The maximum M wave follows the same rule: the units that stay fire at the same instants, and
     * the M wave and the force are those without reinnervation times the factor, which the table
     * of the motor units shows in the twitch and in the MUAP of each unit that stays.
     */
    @Test
    void theMWaveAndTheForceGrowByTheFactor() throws Exception {
        Recorder none = run(Map.of("motoneuronLoss", Map.of("SOL", FRACTION)));
        Recorder whole = run(Map.of("motoneuronLoss", Map.of("SOL", FRACTION), "reinnervation", Map.of("SOL", 1.0)));

        // the pulse excites every motor axon that stays, and none of the lost ones
        assertThat(units(none, "disparos-SOL", M_WAVE_END_MS)).hasSize(LAST_KEPT).allMatch(u -> u <= LAST_KEPT);
        assertThat(spikes(whole, "disparos-SOL", M_WAVE_END_MS)).isEqualTo(spikes(none, "disparos-SOL", M_WAVE_END_MS));

        // the factor, from the table of the motor units
        List<Double> twitchNone = column(none, "tabela-unidades-motoras-SOL", "pico_abalo[N]");
        List<Double> twitchWhole = column(whole, "tabela-unidades-motoras-SOL", "pico_abalo[N]");
        List<Double> muapNone = column(none, "tabela-unidades-motoras-SOL", "amplitude_muap[mV]");
        List<Double> muapWhole = column(whole, "tabela-unidades-motoras-SOL", "amplitude_muap[mV]");
        List<Double> unit = column(none, "tabela-unidades-motoras-SOL", "unidade");
        assertThat(column(whole, "tabela-unidades-motoras-SOL", "unidade")).isEqualTo(unit).hasSize(900);
        int first = unit.indexOf(1.0);
        double factor = twitchWhole.get(first) / twitchNone.get(first);
        assertThat(factor).isGreaterThan(1);
        for (int i = 0; i < unit.size(); i++) {
            double expected = unit.get(i) <= LAST_KEPT ? factor : 1;
            assertThat(twitchWhole.get(i) / twitchNone.get(i)).as("twitch of unit %s", unit.get(i)).isCloseTo(expected, within(1e-12));
            assertThat(muapWhole.get(i) / muapNone.get(i)).as("MUAP of unit %s", unit.get(i)).isCloseTo(expected, within(1e-12));
        }

        // the M wave and the force, before the H reflex
        List<double[]> emgNone = series(none, "emg-bruto-SOL", M_WAVE_END_MS);
        List<double[]> emgWhole = series(whole, "emg-bruto-SOL", M_WAVE_END_MS);
        assertThat(peakToPeak(emgNone)).isPositive();
        assertThat(peakToPeak(emgWhole)).isCloseTo(factor * peakToPeak(emgNone), within(1e-9 * peakToPeak(emgWhole)));
        scaled(emgWhole, emgNone, factor);
        scaled(series(whole, "forca-SOL", M_WAVE_END_MS), series(none, "forca-SOL", M_WAVE_END_MS), factor);
    }

    /** Without a loss there is nothing to adopt: the outputs are those without the key, bit for bit. */
    @Test
    void withoutALossNothingChanges() throws Exception {
        Recorder without = run(Map.of());
        Recorder with = run(Map.of("reinnervation", Map.of("SOL", 1.0)));

        assertThat(with.outputs.keySet()).isEqualTo(without.outputs.keySet());
        for (String name : without.outputs.keySet()) {
            assertThat(with.outputs.get(name)).as(name).isEqualTo(without.outputs.get(name));
        }
    }

    @Test
    void theReinnervationStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config(M_WAVE);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("reinnervation", Map.of("SOL", 0.5));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            assertThat(((NeuronVO) o).getReinnervation()).as("every type of the pool").isEqualTo(0.5);
        }
        assertThat(LegacyConfigurations.store(conf, with).settings().get("reinnervation")).isEqualTo(Map.of("SOL", 0.5));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .as("without reinnervation, the settings gain nothing").doesNotContainKey("reinnervation");
    }

    @Test
    void invalidFractionsAreRefused() throws Exception {
        LegacyConfig original = config(M_WAVE);
        for (Object fraction : List.of(-0.1, 1.5)) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("reinnervation", Map.of("SOL", fraction)));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", fraction)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    /**
     * The rule of eight neighbors (scenario settings "reinnervationRule", issue #122) adopts the same
     * fibers in all as the uniform one, in each muscle model, but not in the same share: the factors
     * differ, and with 90 units lost of 900 many units that stay adopt nothing.
     */
    @Test
    void theNeighborRuleAdoptsTheSameFibersInUnequalShares() throws Exception {
        record Case(String scenario, String model, boolean raikova) { }
        for (Case c : List.of(new Case(M_WAVE, null, false), new Case(M_WAVE, ReMoto.Hill, false),
                new Case(M_WAVE, ReMoto.Raikova, true), new Case(HILL_RAIKOVA, null, true),
                new Case(M_WAVE, ReMoto.DistributionMoments, false))) {
            for (double r : new double[] {0, 0.5, 1}) {
                MotorUnit[] units = units(c.scenario(), Map.of("motoneuronLoss", Map.of("SOL", FRACTION),
                        "reinnervation", Map.of("SOL", r), "reinnervationRule", Map.of("SOL", "neighbors")), c.model());
                boolean moments = ReMoto.DistributionMoments.equals(c.model());
                double whole = 0, lost = 0, kept = 0, recovered = 0;
                TreeSet<Double> factors = new TreeSet<>();
                int unchanged = 0;
                for (MotorUnit mu : units) {
                    double maximum = moments ? 1
                            : c.raikova() ? mu.getGpeakRaikova() * mu.getTwTetRaikova() : mu.getGpeak() * mu.getTwTet();
                    whole += maximum;
                    if (mu.isLost()) {
                        lost += maximum;
                        assertThat(mu.getReinnervation()).as("a lost unit").isEqualTo(1.0);
                    } else {
                        kept += maximum;
                        recovered += maximum * mu.getReinnervation();
                        factors.add(mu.getReinnervation());
                        unchanged += mu.getReinnervation() == 1 ? 1 : 0;
                    }
                }
                String what = c + ", reinnervation " + r;
                assertThat(recovered).as(what).isCloseTo(kept + r * lost, within(1e-9 * whole));
                if (r == 0) {
                    assertThat(factors).as(what).containsExactly(1.0);
                } else {
                    assertThat(factors.size()).as("the factors differ, " + what).isGreaterThan(5);
                    assertThat(unchanged).as("units that adopt nothing, " + what).isBetween(200, 600);
                }
            }
        }
    }

    /**
     * The neighbors come from a generator of their own: the units fire at the same instants as with
     * the uniform rule, and keep their positions; only their twitch and their MUAP differ, each by its
     * own factor.
     */
    @Test
    void theNeighborRuleChangesNoOtherDraw() throws Exception {
        Recorder uniform = run(Map.of("motoneuronLoss", Map.of("SOL", FRACTION), "reinnervation", Map.of("SOL", 1.0)));
        Recorder neighbors = run(Map.of("motoneuronLoss", Map.of("SOL", FRACTION), "reinnervation", Map.of("SOL", 1.0),
                "reinnervationRule", Map.of("SOL", "neighbors")));
        Recorder none = run(Map.of("motoneuronLoss", Map.of("SOL", FRACTION)));

        assertThat(spikes(neighbors, "disparos-SOL", M_WAVE_END_MS)).isEqualTo(spikes(uniform, "disparos-SOL", M_WAVE_END_MS));
        String table = "tabela-unidades-motoras-SOL";
        List<String> header = List.of(uniform.outputs.get(table).lines().findFirst().orElseThrow().split(","));
        int twitchAt = header.indexOf("pico_abalo[N]");
        int muapAt = header.indexOf("amplitude_muap[mV]");
        assertThat(twitchAt).isNotNegative();
        assertThat(muapAt).isNotNegative();
        List<String> rowsUniform = uniform.outputs.get(table).lines().toList();
        List<String> rowsNeighbors = neighbors.outputs.get(table).lines().toList();
        assertThat(rowsNeighbors).hasSameSizeAs(rowsUniform);
        for (int i = 0; i < rowsUniform.size(); i++) {
            String[] a = rowsUniform.get(i).split(",");
            String[] b = rowsNeighbors.get(i).split(",");
            a[twitchAt] = b[twitchAt] = a[muapAt] = b[muapAt] = "";
            assertThat(b).as("row %s of the table, but the twitch and the MUAP", i).isEqualTo(a);
        }
        List<Double> unit = column(none, table, "unidade");
        List<Double> twitchNone = column(none, table, "pico_abalo[N]");
        List<Double> twitch = column(neighbors, table, "pico_abalo[N]");
        List<Double> muapNone = column(none, table, "amplitude_muap[mV]");
        List<Double> muap = column(neighbors, table, "amplitude_muap[mV]");
        TreeSet<Double> factors = new TreeSet<>();
        for (int i = 0; i < unit.size(); i++) {
            double factor = twitch.get(i) / twitchNone.get(i);
            assertThat(muap.get(i) / muapNone.get(i)).as("unit %s", unit.get(i)).isCloseTo(factor, within(1e-12));
            if (unit.get(i) > LAST_KEPT) {
                assertThat(factor).as("lost unit %s", unit.get(i)).isEqualTo(1.0);
            } else {
                factors.add(factor);
            }
        }
        assertThat(factors.first()).isEqualTo(1.0);
        assertThat(factors.last()).isGreaterThan(2);
    }

    /** "uniform" is the rule of issue #91, and without the key: the outputs are the same, bit for bit. */
    @Test
    void theUniformRuleIsTheDefault() throws Exception {
        Map<String, Object> settings = Map.of("motoneuronLoss", Map.of("SOL", FRACTION), "reinnervation", Map.of("SOL", 1.0));
        Map<String, Object> uniform = new LinkedHashMap<>(settings);
        uniform.put("reinnervationRule", Map.of("SOL", "uniform"));
        Recorder without = run(settings);
        Recorder with = run(uniform);

        assertThat(with.outputs.keySet()).isEqualTo(without.outputs.keySet());
        for (String name : without.outputs.keySet()) {
            assertThat(with.outputs.get(name)).as(name).isEqualTo(without.outputs.get(name));
        }
    }

    @Test
    void theRuleStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config(M_WAVE);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("reinnervationRule", Map.of("SOL", "neighbors"));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            assertThat(((NeuronVO) o).getReinnervationRule()).as("every type of the pool").isEqualTo("neighbors");
        }
        assertThat(LegacyConfigurations.store(conf, with).settings().get("reinnervationRule")).isEqualTo(Map.of("SOL", "neighbors"));

        settings.put("reinnervationRule", Map.of("SOL", "uniform"));
        LegacyConfig uniform = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(uniform), uniform).settings())
                .as("the uniform rule is the default, not stored").doesNotContainKey("reinnervationRule");

        LegacyConfig wrong = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                Map.of("reinnervationRule", Map.of("SOL", "nearest")));
        assertThatThrownBy(() -> LegacyConfigurations.load(wrong)).isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ support

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(scenario(id).legacy());
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** The muscle of the soleus, built as the engine builds it, with another muscle model if given. */
    private static ExtrafusalMuscleSuperClass muscle(String id, Map<String, Object> added, String model) throws Exception {
        Scenario scenario = scenario(id);
        Configuration conf = LegacyConfigurations.load(with(LegacyJson.toConfig(scenario.legacy()), added));
        if (model != null) {
            conf.setCdMuscleModel(model);
        }
        conf.setStep(scenario.stepMs());
        conf.setTFin(100);
        Rng.seed(scenario.seed());
        try {
            Simulation sim = new Simulation(conf, "reinnervation");
            sim.createNetwork();
            sim.createJoint();
            return sim.getMuscle(ReMoto.SOL);
        } finally {
            Rng.reset();
        }
    }

    private static MotorUnit[] units(String id, Map<String, Object> added, String model) throws Exception {
        return muscle(id, added, model).getMotorunits();
    }

    /** The M wave with these settings added and a pulse of 60 mA on the nerve, as stored. */
    private static Recorder run(Map<String, Object> added) throws Exception {
        Scenario base = scenario(M_WAVE);
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Configuration conf = LegacyConfigurations.load(config);
        Consumer<Configuration> supramaximal = c -> c.getAllNerves().forEach(n -> {
            if (((NerveVO) n).isActive()) {
                ((NerveVO) n).setAmp(60);
            }
        });
        supramaximal.accept(conf);
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** The lines of a spike output before {@code untilMs}, "time,unit", without the header. */
    private static List<String> spikes(Recorder r, String name, double untilMs) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        return csv.lines().skip(1).filter(l -> Double.parseDouble(l.split(",")[0]) < untilMs).toList();
    }

    private static TreeSet<Integer> units(Recorder r, String name, double untilMs) {
        TreeSet<Integer> units = new TreeSet<>();
        spikes(r, name, untilMs).forEach(l -> units.add(Integer.parseInt(l.split(",")[1])));
        return units;
    }

    /** The points of a series output before {@code untilMs}, as {time, value}. */
    private static List<double[]> series(Recorder r, String name, double untilMs) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s in %s", name, r.outputs.keySet()).isNotNull();
        List<double[]> points = new ArrayList<>();
        csv.lines().skip(1).forEach(l -> {
            String[] f = l.split(",");
            double t = Double.parseDouble(f[0]);
            if (t < untilMs) {
                points.add(new double[] {t, Double.parseDouble(f[1])});
            }
        });
        return points;
    }

    /** {@code larger} is {@code smaller} times the factor, point by point. */
    private static void scaled(List<double[]> larger, List<double[]> smaller, double factor) {
        assertThat(larger).hasSameSizeAs(smaller).isNotEmpty();
        double scale = larger.stream().mapToDouble(p -> Math.abs(p[1])).max().orElseThrow();
        assertThat(scale).isPositive();
        for (int i = 0; i < larger.size(); i++) {
            assertThat(larger.get(i)[0]).isEqualTo(smaller.get(i)[0]);
            assertThat(larger.get(i)[1]).as("at %s ms", larger.get(i)[0])
                    .isCloseTo(factor * smaller.get(i)[1], within(1e-9 * scale));
        }
    }

    /** A column of a table output, by its header. */
    private static List<Double> column(Recorder r, String name, String header) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        int k = List.of(csv.lines().findFirst().orElseThrow().split(",")).indexOf(header);
        assertThat(k).as("column %s of %s", header, name).isNotNegative();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[k])).toList();
    }

    private static double peakToPeak(List<double[]> points) {
        return points.stream().mapToDouble(p -> p[1]).max().orElseThrow()
                - points.stream().mapToDouble(p -> p[1]).min().orElseThrow();
    }
}
