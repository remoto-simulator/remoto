package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import br.remoto.core.simulation.setup.NeuronVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The loss of motoneurons (scenario settings "motoneuronLoss", issue #80): a fraction of the pool,
 * counted from the largest motoneuron down, that never fires and leaves the others as they were.
 *
 * <p>The M wave of {@code projectfr-h-reflex-m-wave} shows it: at 12 mA the pulse on the tibial
 * nerve excites about 54 of the 900 motor axons of the soleus, most of them of fast units, the
 * largest. The Renshaw cells of {@code projectfr-antidromic-stimulation} show the recurrent
 * pathway: 5 motoneurons, fired antidromically, excite 2 Renshaw cells.
 */
class MotoneuronLossTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final String ANTIDROMIC = "projectfr-antidromic-stimulation";

    /** 10% of the 900 motoneurons of the soleus: units 811 to 900. */
    private static final double FRACTION = 0.1;
    private static final int LAST_KEPT = 810;

    /**
     * The lost units fire neither at the axon (the M wave) nor at the soma (the antidromic spike and
     * the H reflex), and the units that stay make the same M wave, spike for spike.
     */
    @Test
    void theLargestUnitsAreSilentAndTheOthersFireAsBefore() throws Exception {
        Recorder none = run(M_WAVE, Map.of(), c -> { });
        Recorder lost = run(M_WAVE, Map.of("motoneuronLoss", Map.of("SOL", FRACTION)), c -> { });

        assertThat(above(spikes(none, "disparos-SOL"))).as("without the loss, large units are in the M wave")
                .isNotEmpty();
        assertThat(above(spikes(lost, "disparos-SOL"))).as("terminal spikes of the lost units").isEmpty();
        assertThat(above(spikes(lost, "disparos-soma-SOL"))).as("soma spikes of the lost units").isEmpty();

        // the M wave, before the H reflex: the units that stay fire at the same instants
        assertThat(kept(lost, "disparos-SOL", 15)).isEqualTo(kept(none, "disparos-SOL", 15)).isNotEmpty();
    }

    /** The lost units make no force and no EMG: the stored ones are flat, and the muscle's EMG shrinks. */
    @Test
    void theLostUnitsMakeNoForceAndNoEmg() throws Exception {
        Recorder none = run(M_WAVE, Map.of(), c -> { });
        Recorder lost = run(M_WAVE, Map.of("motoneuronLoss", Map.of("SOL", FRACTION)), c -> { });

        for (String series : List.of("forca-um-SOL-851", "forca-um-SOL-875", "emg-bruto-um-SOL-851",
                "emg-bruto-um-SOL-875")) {
            assertThat(values(lost, series)).as(series).isNotEmpty().allMatch(v -> v == 0);
        }
        assertThat(peakToPeak(lost, "emg-bruto-SOL")).as("the M wave without its largest units")
                .isLessThan(peakToPeak(none, "emg-bruto-SOL"));

        // a lost motoneuron that stores its signals stays at rest, with every column of the others
        List<String> header = List.of(lost.outputs.get("sinais-SOL-FF-851").lines().findFirst().orElseThrow().split(","));
        assertThat(header).isEqualTo(List.of(none.outputs.get("sinais-SOL-FF-851").lines().findFirst().orElseThrow().split(",")));
        assertThat(column(lost, "sinais-SOL-FF-851", "Vs[mV]")).as("the soma of a lost motoneuron")
                .isNotEmpty().allMatch(v -> v.equals(column(lost, "sinais-SOL-FF-851", "Vs[mV]").get(0)));
        assertThat(column(none, "sinais-SOL-FF-851", "Vs[mV]").stream().distinct().count()).isGreaterThan(1);
    }

    /**
     * The units that stay keep every property, because the lost ones are built with the same draws:
     * the tables of the motoneurons and of the motor units are the same, row by row.
     */
    @Test
    void theUnitsThatStayKeepTheirProperties() throws Exception {
        Recorder none = run(M_WAVE, Map.of(), c -> { });
        Recorder lost = run(M_WAVE, Map.of("motoneuronLoss", Map.of("SOL", FRACTION)), c -> { });

        // the tables of properties: the summary counts spikes, and the lost units have none
        List<String> tables = none.outputs.keySet().stream()
                .filter(n -> n.startsWith("tabela-") && !n.equals("tabela-resumo")).toList();
        assertThat(tables).contains("tabela-motoneuronios-SOL", "tabela-unidades-motoras-SOL");
        for (String table : tables) {
            assertThat(lost.outputs.get(table)).as(table).isEqualTo(none.outputs.get(table));
        }
    }

    /**
     * Lost motoneurons excite no Renshaw cell: with the whole pool lost, the Renshaw cells fire as
     * they do when the nerve is not stimulated and no motoneuron fires, spike for spike; with the
     * pool, the antidromic spikes make them fire more.
     */
    @Test
    void lostMotoneuronsExciteNoRenshawCell() throws Exception {
        Recorder pool = run(ANTIDROMIC, Map.of(), c -> { });
        Recorder lost = run(ANTIDROMIC, Map.of("motoneuronLoss", Map.of("SOL", 1.0)), c -> { });
        Recorder unstimulated = run(ANTIDROMIC, Map.of(), c -> c.getAllNerves().forEach(n -> ((NerveVO) n).setActive(false)));

        assertThat(spikes(pool, "disparos-soma-SOL")).as("the motoneurons fire antidromically").isNotEmpty();
        assertThat(spikes(lost, "disparos-soma-SOL")).isEmpty();
        assertThat(spikes(unstimulated, "disparos-soma-SOL")).isEmpty();
        assertThat(lines(lost, "disparos-IN_ext-RC")).as("the Renshaw cells, from their spontaneous drive only")
                .isNotEmpty().isEqualTo(lines(unstimulated, "disparos-IN_ext-RC"));
        assertThat(lines(pool, "disparos-IN_ext-RC").size()).isGreaterThan(lines(lost, "disparos-IN_ext-RC").size());
    }

    @Test
    void theLossStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig original = config(M_WAVE);
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("motoneuronLoss", Map.of("SOL", 0.25));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);

        Configuration conf = LegacyConfigurations.load(with);
        for (Object o : conf.getNeuronTypes(ReMoto.SOL, ReMoto.MN)) {
            assertThat(((NeuronVO) o).getMotoneuronLoss()).as("every type of the pool").isEqualTo(0.25);
        }
        assertThat(LegacyConfigurations.store(conf, with).settings().get("motoneuronLoss"))
                .isEqualTo(Map.of("SOL", 0.25));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(original), original).settings())
                .as("without a loss, the settings gain nothing").doesNotContainKey("motoneuronLoss");
    }

    @Test
    void invalidFractionsAreRefused() throws Exception {
        LegacyConfig original = config(M_WAVE);
        for (Object fraction : List.of(-0.1, 1.5)) {
            LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(),
                    Map.of("motoneuronLoss", Map.of("SOL", fraction)));
            assertThatThrownBy(() -> LegacyConfigurations.load(with)).as("%s", fraction)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ------------------------------------------------------------------ support

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig config(String id) throws Exception {
        return LegacyJson.toConfig(scenario(id).legacy());
    }

    /** The scenario with these settings added and the configuration changed by {@code change}, as stored. */
    private static Recorder run(String id, Map<String, Object> added, Consumer<Configuration> change) throws Exception {
        Scenario base = scenario(id);
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        Configuration conf = LegacyConfigurations.load(config);
        change.accept(conf);
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** The lines of a spike output, "time,unit", without the header. */
    private static List<String> lines(Recorder r, String name) {
        String csv = r.outputs.get(name);
        return csv == null ? List.of() : csv.lines().skip(1).toList();
    }

    /** The units with some spike in a spike output. */
    private static TreeSet<Integer> spikes(Recorder r, String name) {
        TreeSet<Integer> units = new TreeSet<>();
        lines(r, name).forEach(l -> units.add(Integer.parseInt(l.split(",")[1])));
        return units;
    }

    private static TreeSet<Integer> above(TreeSet<Integer> units) {
        return new TreeSet<>(units.tailSet(LAST_KEPT, false));
    }

    /** The spikes of the units that stay, before {@code untilMs}, as "time,unit". */
    private static List<String> kept(Recorder r, String name, double untilMs) {
        return lines(r, name).stream().filter(l -> {
            String[] f = l.split(",");
            return Double.parseDouble(f[0]) < untilMs && Integer.parseInt(f[1]) <= LAST_KEPT;
        }).toList();
    }

    /** The values of a series output, "time,value". */
    private static List<Double> values(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s in %s", name, r.outputs.keySet()).isNotNull();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[1])).toList();
    }

    /** A column of a table output, by its header. */
    private static List<Double> column(Recorder r, String name, String header) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        int k = List.of(csv.lines().findFirst().orElseThrow().split(",")).indexOf(header);
        assertThat(k).as("column %s of %s", header, name).isNotNegative();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[k])).toList();
    }

    private static double peakToPeak(Recorder r, String name) {
        List<Double> v = values(r, name);
        return v.stream().mapToDouble(Double::doubleValue).max().orElseThrow()
                - v.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
    }
}
