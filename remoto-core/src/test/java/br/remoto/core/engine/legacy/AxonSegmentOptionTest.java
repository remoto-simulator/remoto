package br.remoto.core.engine.legacy;

import br.remoto.core.protocol.Measure;
import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The conduction at two points and the block in a stretch of the axon (issue #126), on the H
 * reflex and M wave scenario with a pulse of 40 mA, which recruits every motor axon of the soleus
 * (the M wave is the same from 25 mA up: 5.13 mV at the popliteal fossa). The posterior tibial
 * nerve runs 0.8 m from the end plate to the spinal entry; the proximal point is that of the
 * scenario, 0.2 m from the end plate, and the distal one is 0.08 m from it. The stretch lies
 * between them, from 0.12 to 0.16 m. Without the setting nothing changes (the golden masters
 * cover that).
 */
class AxonSegmentOptionTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";
    private static final double DISTAL = 0.08;
    private static final double PROXIMAL = 0.2;
    private static final Map<String, Object> HALF_BLOCKED = Map.of("axonConductionBlock", Map.of("SOL", 0.5));
    private static final Map<String, Object> STRETCH = Map.of("from", 0.12, "to", 0.16);

    /**
     * The block of today, along the whole axon, takes the same axons out of the M wave at both
     * points, as the code reads: half of the pool blocked, from the slowest axon, leaves 0.79 of the
     * amplitude at the distal point and 0.81 at the proximal one (4.48 of 5.70 mV, 4.18 of 5.13 mV).
     * A block proximal to both points in the clinic would leave the distal M wave whole.
     */
    @Test
    void todaysBlockCutsTheMWaveAtBothPoints() throws Exception {
        double distal = measure(run(DISTAL, HALF_BLOCKED), "amp") / measure(run(DISTAL, Map.of()), "amp");
        double proximal = measure(run(PROXIMAL, HALF_BLOCKED), "amp") / measure(run(PROXIMAL, Map.of()), "amp");
        assertThat(distal).isCloseTo(0.79, within(0.01));
        assertThat(proximal).isCloseTo(0.81, within(0.01));
    }

    /**
     * With the block in the stretch, the distal point is below it and its M wave is that of no
     * block, bit for bit; the proximal point is above it and its M wave is that of the block of
     * today, since the same axons are blocked and the others conduct as before.
     */
    @Test
    void aBlockInTheStretchSparesTheDistalMWave() throws Exception {
        Map<String, Object> inStretch = Map.of("axonConductionBlock", Map.of("SOL", 0.5),
                "axonSegment", Map.of("SOL", STRETCH));
        assertThat(run(DISTAL, inStretch).outputs).isEqualTo(run(DISTAL, Map.of()).outputs);
        assertThat(mWave(run(PROXIMAL, inStretch))).isEqualTo(mWave(run(PROXIMAL, HALF_BLOCKED)));
        assertThat(measure(run(PROXIMAL, inStretch), "amp") / measure(run(DISTAL, inStretch), "amp"))
                .isCloseTo(4.1754 / 5.6960, within(1e-3));
    }

    /**
     * Half the velocity in 0.04 m of the 0.12 m between the points: 0.08 / v + 0.04 / (v / 2) =
     * 0.16 / v, so the velocity measured between the points, their distance over the difference of
     * the latencies, falls to 0.75 of that without the stretch (38.6 against 51.4 m/s). The distal
     * M wave does not change.
     */
    @Test
    void aSlowStretchSlowsTheConductionBetweenThePoints() throws Exception {
        Map<String, Object> slow = Map.of("axonSegment", Map.of("SOL", Map.of("from", 0.12, "to", 0.16, "velocityFactor", 0.5)));
        Recorder distal = run(DISTAL, slow);
        assertThat(mWave(distal)).isEqualTo(mWave(run(DISTAL, Map.of())));
        double before = (PROXIMAL - DISTAL) / (measure(run(PROXIMAL, Map.of()), "latency") - measure(run(DISTAL, Map.of()), "latency"));
        double after = (PROXIMAL - DISTAL) / (measure(run(PROXIMAL, slow), "latency") - measure(distal, "latency"));
        assertThat(before * 1000).isCloseTo(51.4, within(0.1));
        assertThat(after / before).isCloseTo(0.75, within(0.01));
    }

    /** A stretch with no block and the velocity of the axon changes nothing, bit for bit. */
    @Test
    void anEmptyStretchChangesNothing() throws Exception {
        Map<String, Object> empty = Map.of("axonSegment", Map.of("SOL", STRETCH));
        for (double endPlate : new double[] {DISTAL, PROXIMAL}) {
            assertThat(run(endPlate, empty).outputs).as("%s m", endPlate).isEqualTo(run(endPlate, Map.of()).outputs);
        }
    }

    @Test
    void theStretchIsKeptAndBadValuesRefused() throws Exception {
        LegacyConfig original = LegacyJson.toConfig(scenario().legacy());
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.put("axonSegment", Map.of("SOL", STRETCH));
        LegacyConfig with = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), settings);
        LegacyConfig stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with);
        assertThat(stored.settings().get("axonSegment"))
                .isEqualTo(Map.of("SOL", Map.of("from", 0.12, "to", 0.16, "velocityFactor", 1.0)));
        LegacyConfig plain = LegacyConfigurations.store(LegacyConfigurations.load(original), original);
        assertThat(plain.settings()).doesNotContainKey("axonSegment");

        for (Map<String, Object> bad : List.<Map<String, Object>>of(
                Map.of("from", 0.12),
                Map.of("to", 0.16),
                Map.of("from", -0.1, "to", 0.16),
                Map.of("from", 0.16, "to", 0.12),
                Map.of("from", 0.12, "to", 0.16, "velocityFactor", 0),
                Map.of("from", 0.12, "to", 0.16, "velocityFactor", 1.5))) {
            Map<String, Object> s = new LinkedHashMap<>(original.settings());
            s.put("axonSegment", Map.of("SOL", bad));
            LegacyConfig c = new LegacyConfig(original.format(), original.idConfiguration(), original.tables(), s);
            assertThatThrownBy(() -> LegacyConfigurations.load(c)).as("%s", bad)
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("axonSegment.SOL");
        }
        // the nerve ends at the spinal entry, 0.8 m from the end plate
        assertThatThrownBy(() -> run(PROXIMAL, Map.of("axonSegment", Map.of("SOL", Map.of("from", 0.7, "to", 0.9)))))
                .hasStackTraceContaining("past the spinal entry");
    }

    /** The EMG of the soleus up to 25 ms, where the M wave is and the H reflex is not. */
    private static String mWave(Recorder r) {
        StringBuilder sb = new StringBuilder();
        r.outputs.get("emg-bruto-SOL").lines().skip(1)
                .filter(l -> Double.parseDouble(l.split(",")[0]) <= 25)
                .forEach(l -> sb.append(l).append('\n'));
        return sb.toString();
    }

    /** A measure of the runner on the M wave of the soleus: the pulse at 5 ms, the window up to 25 ms. */
    private static double measure(Recorder r, String function) {
        List<Double> t = new ArrayList<>();
        List<Double> v = new ArrayList<>();
        r.outputs.get("emg-bruto-SOL").lines().skip(1).forEach(l -> {
            String[] p = l.split(",");
            t.add(Double.parseDouble(p[0]));
            v.add(Double.parseDouble(p[1]));
        });
        return Measure.parse(function + "(emg-bruto-SOL,5,25,5)")
                .ofSeries(t.stream().mapToDouble(d -> d).toArray(), v.stream().mapToDouble(d -> d).toArray());
    }

    private static Scenario scenario() throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", M_WAVE + ".json")), Scenario.class);
    }

    /**
     * 30 ms of the scenario with the stimulus of 40 mA at {@code endPlate} m from the end plate (the
     * length of the nerve kept, as the two points of an exam) and these settings added.
     */
    private static Recorder run(double endPlate, Map<String, Object> added) throws Exception {
        Scenario base = scenario();
        LegacyConfig original = LegacyJson.toConfig(base.legacy());
        Map<String, LegacyConfig.Table> tables = new LinkedHashMap<>(original.tables());
        LegacyConfig.Table nerve = tables.get("NERVE");
        int spinal = nerve.columns().indexOf("STIMULUS_SPINAL_ENTRY");
        int plate = nerve.columns().indexOf("STIMULUS_END_PLATE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : nerve.rows()) {
            List<Object> copy = new ArrayList<>(row);
            if ("PTN".equals(copy.get(nerve.columns().indexOf("CD_NERVE")))) {
                double length = ((Number) copy.get(spinal)).doubleValue() + ((Number) copy.get(plate)).doubleValue();
                copy.set(spinal, length - endPlate);
                copy.set(plate, endPlate);
                copy.set(nerve.columns().indexOf("PEAK"), 40.0);
            }
            rows.add(copy);
        }
        tables.put("NERVE", new LegacyConfig.Table(nerve.columns(), rows));
        Map<String, Object> settings = new LinkedHashMap<>(original.settings());
        settings.putAll(added);
        LegacyConfig config = new LegacyConfig(original.format(), original.idConfiguration(), tables, settings);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), base.seed(), 30,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }
}
