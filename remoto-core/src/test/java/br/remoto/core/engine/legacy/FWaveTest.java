package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.neuron.Motoneuron;
import br.remoto.core.simulation.setup.Configuration;
import br.remoto.core.simulation.setup.NerveVO;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The F wave as an option (scenario settings "recurrentDischarge", issue #125): an antidromic
 * invasion of the soma sends, with the given probability, a discharge back down the axon, which
 * reaches the muscle at stimulus + 2 × latency from the stimulus to the spinal cord + the turnaround
 * at the soma + latency from the stimulus to the end plate. Without the option the invasion stops at
 * the soma, as {@link FWaveAbsenceTest} pins.
 *
 * <p>The runs are those of {@code projectfr-h-reflex-m-wave}, one pulse of 1 ms on the posterior
 * tibial nerve at 5 ms, at 60 mA: every one of the 900 motor axons of the soleus fires, so every
 * soma is invaded once, and the 50 ms of the run hold the F wave of every unit.
 */
class FWaveTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";

    /** The distance from the stimulus to the spinal cord of the posterior tibial nerve, in m. */
    private static final double STIMULUS_SPINAL_M = 0.6;

    private static final double STEP_MS = 0.05;

    /** The pulse of {@code projectfr-h-reflex-m-wave}. */
    private static final double STIMULUS_MS = 5;

    /**
     * Without the Ia afferents of the soleus and of the lateral gastrocnemius, which the pulse also
     * excites: their reflex fires most somas before the antidromic volley arrives, and the reflex
     * discharge then collides with that volley in the axon, so those somas are never invaded and
     * give no F wave (the block of the H reflex by collision, which {@link #theReflexDischargeLeavesNoRoomForTheFWave}
     * shows). Without the reflex every soma is invaded.
     */
    private static final Map<String, Object> NO_REFLEX = Map.of("afferentLoss", Map.of("SOL:Ia", 1.0, "LG:Ia", 1.0));

    @Test
    void theRecurrentDischargeArrivesAtTheLatencyOfTheFWave() throws Exception {
        Recorder without = run(NO_REFLEX, 1);
        Recorder with = run(plus(NO_REFLEX, "recurrentDischarge", Map.of("SOL", 1.0)), 1);

        Map<Integer, Double> velocity = velocities(with);
        Map<Integer, List<Double>> before = byUnit(without, "disparos-SOL");
        Map<Integer, List<Double>> after = byUnit(with, "disparos-SOL");
        assertThat(byUnit(without, "disparos-soma-SOL")).as("every soma is invaded").hasSize(900);

        int checked = 0;
        for (Map.Entry<Integer, List<Double>> e : after.entrySet()) {
            int unit = e.getKey();
            List<Double> extra = new ArrayList<>(e.getValue());
            List<Double> m = before.get(unit);
            assertThat(m).as("unit %d fires in the M wave", unit).isNotNull().hasSize(1);
            assertThat(extra.remove(m.get(0))).as("unit %d keeps its spike of the M wave", unit).isTrue();
            assertThat(extra).as("unit %d: one recurrent discharge per invasion, with probability 1", unit).hasSize(1);
            double spinal = Math.round(STIMULUS_SPINAL_M / velocity.get(unit) * 1000 / STEP_MS) * STEP_MS;
            double late = extra.get(0) - m.get(0) - 2 * spinal - Motoneuron.TURNAROUND_MS;
            assertThat(late)
                    .as("unit %d (%.0f m/s): the F wave comes 2 x %.2f ms + the turnaround of %.1f ms after the "
                                    + "M wave, within the grid of the two passages, at %.2f ms; it came at %.2f ms",
                            unit, velocity.get(unit), spinal, Motoneuron.TURNAROUND_MS,
                            m.get(0) + 2 * spinal + Motoneuron.TURNAROUND_MS, extra.get(0))
                    .isBetween(-1e-9, 3 * STEP_MS + 1e-9);
            checked++;
        }
        assertThat(checked).isEqualTo(900);
        assertThat(byUnit(with, "disparos-soma-SOL")).as("the recurrent discharge does not fire the soma again")
                .isEqualTo(byUnit(without, "disparos-soma-SOL"));
    }

    @Test
    void eachInvasionDrawsItsOwnDischarge() throws Exception {
        Map<String, Object> settings = plus(NO_REFLEX, "recurrentDischarge", Map.of("SOL", 0.05));
        Recorder first = run(settings, 1);
        Recorder again = run(settings, 1);
        Recorder other = run(settings, 2);

        TreeSet<Integer> f1 = fUnits(first), f2 = fUnits(other);
        System.out.printf("p 0.05: %d and %d units of 900 back-fire%n", f1.size(), f2.size());
        // binomial, n = 900, p = 0.05: 45 ± 6.5; 4.5 standard deviations either side
        assertThat(f1.size()).isBetween(16, 74);
        assertThat(f2.size()).isBetween(16, 74);
        assertThat(fUnits(again)).as("the same seed draws the same discharges").isEqualTo(f1);
        assertThat(f2).as("another seed draws others").isNotEqualTo(f1);
        assertThat(spikesBefore(other, "disparos-SOL", 25)).as("the M wave does not depend on the draws")
                .isEqualTo(spikesBefore(first, "disparos-SOL", 25));
    }

    @Test
    void withoutTheOptionNothingChanges() throws Exception {
        Recorder missing = run(Map.of(), 1);
        Recorder zero = run(Map.of("recurrentDischarge", Map.of("SOL", 0.0)), 1);
        assertThat(zero.outputs).as("0 is the original, bit for bit").isEqualTo(missing.outputs);
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(M_WAVE).legacy());
        LegacyConfig with = with(base, Map.of("recurrentDischarge", Map.of("SOL", 0.02)));
        Configuration conf = LegacyConfigurations.load(with);
        assertThat(LegacyConfigurations.store(conf, with).settings().get("recurrentDischarge"))
                .isEqualTo(Map.of("SOL", 0.02));
        LegacyConfig zero = with(base, Map.of("recurrentDischarge", Map.of("SOL", 0.0)));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(zero), zero).settings())
                .as("0, the default, is not stored").doesNotContainKey("recurrentDischarge");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("recurrentDischarge", Map.of("SOL", 1.5)))))
                .hasMessageContaining("descarga recorrente");
    }

    /**
     * With the reflex, which the pulse also sets off, a soma fired before the antidromic volley
     * arrives sends its discharge down the axon, where it collides with the volley: that soma is
     * never invaded and gives no F wave, and neither discharge reaches the muscle. The F wave comes
     * from the somas the volley invades, every one of them with probability 1. In this run the reflex
     * fires most somas first (the Ia volley reaches the cord before the antidromic one), the block of
     * the H reflex by collision at supramaximal intensities.
     */
    @Test
    void theReflexDischargeLeavesNoRoomForTheFWave() throws Exception {
        Recorder with = run(Map.of("recurrentDischarge", Map.of("SOL", 1.0)), 1);
        Map<Integer, Double> velocity = velocities(with);
        TreeSet<Integer> invaded = new TreeSet<>(), reflex = new TreeSet<>();
        byUnit(with, "disparos-soma-SOL").forEach((unit, times) -> {
            double spinal = Math.round(STIMULUS_SPINAL_M / velocity.get(unit) * 1000 / STEP_MS) * STEP_MS;
            (times.get(0) < STIMULUS_MS + spinal ? reflex : invaded).add(unit);
        });
        System.out.printf("with the reflex: %d somas fire before the volley arrives, %d are invaded%n",
                reflex.size(), invaded.size());
        assertThat(reflex).as("somas fired by the reflex before the volley").isNotEmpty();
        assertThat(invaded).as("somas invaded by the volley").isNotEmpty();
        assertThat(fUnits(with)).as("the units of the F wave are the somas the volley invaded").isEqualTo(invaded);
        assertThat(byUnit(with, "disparos-SOL").values().stream().mapToInt(List::size).sum())
                .as("the reflex discharges collide with the volley: one spike of the M wave per unit, and one of "
                        + "the F wave per invaded soma")
                .isEqualTo(900 + invaded.size());
    }

    /**
     * In a train faster than the way back, the recurrent discharge meets the next antidromic volley
     * in the axon and both are lost: the soma gets every other volley, and only the last discharge of
     * the train reaches the muscle. {@code projectfr-antidromic-stimulation}, 60 Hz and then 120 Hz,
     * probability 1.
     */
    @Test
    void aTrainLetsTheDischargesCollideWithTheNextVolley() throws Exception {
        Recorder without = train(0);
        Recorder with = train(1);
        Map<Integer, List<Double>> volleys = byUnit(without, "disparos-soma-SOL");
        assertThat(volleys).as("the train invades some somas").isNotEmpty();
        Map<Integer, Integer> perVolley = new TreeMap<>(), atTheTerminal = new TreeMap<>();
        volleys.forEach((unit, times) -> perVolley.put(unit, times.size()));
        byUnit(without, "disparos-SOL").forEach((unit, times) -> atTheTerminal.put(unit, times.size()));
        assertThat(atTheTerminal).as("without the option, one spike at the terminal per volley").isEqualTo(perVolley);
        Map<Integer, List<Double>> somas = byUnit(with, "disparos-soma-SOL");
        Map<Integer, List<Double>> terminal = byUnit(with, "disparos-SOL");
        for (Map.Entry<Integer, List<Double>> e : volleys.entrySet()) {
            int unit = e.getKey(), n = e.getValue().size();
            assertThat(somas.get(unit)).as("unit %d: every other of its %d volleys invades the soma", unit, n)
                    .hasSize((n + 1) / 2);
            assertThat(terminal.get(unit)).as("unit %d: its %d spikes of the M wave and the last discharge", unit, n)
                    .hasSize(n + 1);
        }
    }

    // ------------------------------------------------------------------ support

    private static Map<String, Object> plus(Map<String, Object> settings, String key, Object value) {
        Map<String, Object> all = new LinkedHashMap<>(settings);
        all.put(key, value);
        return all;
    }

    /** The train of {@code projectfr-antidromic-stimulation} with this probability for the soleus. */
    private static Recorder train(double probability) throws Exception {
        Scenario base = scenario("projectfr-antidromic-stimulation");
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()),
                probability == 0 ? Map.of() : Map.of("recurrentDischarge", Map.of("SOL", probability)));
        Scenario s = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(s, r);
        return r;
    }

    /** The units with a spike at the terminal after the M wave, the units of the F wave. */
    private static TreeSet<Integer> fUnits(Recorder r) {
        TreeSet<Integer> units = new TreeSet<>();
        r.outputs.get("disparos-SOL").lines().skip(1).map(l -> l.split(","))
                .filter(f -> Double.parseDouble(f[0]) >= 25).forEach(f -> units.add(Integer.parseInt(f[1].trim())));
        return units;
    }

    private static List<String> spikesBefore(Recorder r, String name, double untilMs) {
        return r.outputs.get(name).lines().skip(1).filter(l -> Double.parseDouble(l.split(",")[0]) < untilMs).toList();
    }

    private static Map<Integer, List<Double>> byUnit(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        Map<Integer, List<Double>> units = new TreeMap<>();
        csv.lines().skip(1).map(l -> l.split(",")).forEach(f ->
                units.computeIfAbsent(Integer.parseInt(f[1].trim()), k -> new ArrayList<>()).add(Double.parseDouble(f[0])));
        return units;
    }

    /** The conduction velocity of each motor axon of the soleus, from the table of its motoneurons. */
    private static Map<Integer, Double> velocities(Recorder r) {
        String csv = r.outputs.get("tabela-motoneuronios-SOL");
        assertThat(csv).as("the table of the motoneurons").isNotNull();
        List<String> header = List.of(csv.lines().findFirst().orElseThrow().split(","));
        int unit = header.indexOf("unidade"), velocity = header.indexOf("velocidade_axonio[m/s]");
        Map<Integer, Double> velocities = new HashMap<>();
        csv.lines().skip(1).map(l -> l.split(",")).forEach(f ->
                velocities.put(Integer.parseInt(f[unit].trim()), Double.parseDouble(f[velocity])));
        return velocities;
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
    }

    private static LegacyConfig with(LegacyConfig original, Map<String, Object> added) {
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        return new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
    }

    /** The single pulse of the M wave at 60 mA, every motor axon of the soleus, with these settings and seed. */
    private static Recorder run(Map<String, Object> added, long seed) throws Exception {
        Scenario base = scenario(M_WAVE);
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Configuration conf = LegacyConfigurations.load(config);
        conf.getAllNerves().forEach(n -> {
            if (((NerveVO) n).isActive()) {
                ((NerveVO) n).setAmp(60);
            }
        });
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed, base.durationMs(),
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
