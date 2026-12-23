package br.remoto.core.protocol;

import br.remoto.core.engine.legacy.LegacyDatabase;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** The batch protocols: the parameter, the measures and the two ready protocols. */
class SweepTest {

    private static LegacyDatabase db;
    private static Scenario s17;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
        s17 = db.exportScenario(17);
    }

    @AfterAll
    static void close() {
        db.close();
    }

    @Test
    void aParameterInACellOfATable() {
        ScenarioParameter peak = ScenarioParameter.parse("NERVE:CD_NERVE=PTN:PEAK");
        Scenario changed = peak.apply(s17, 12.5);
        assertThat(((Number) peak.read(changed)).doubleValue()).isEqualTo(12.5);
        assertThat(((Number) peak.read(s17)).doubleValue()).isZero(); // the original does not change
        assertThat(((Number) ScenarioParameter.parse("NERVE:CD_NERVE=CPN:PEAK").read(changed)).doubleValue()).isZero();

        ScenarioParameter mean = ScenarioParameter.parse("NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN");
        assertThat(((Number) mean.read(mean.apply(s17, 6))).doubleValue()).isEqualTo(6);
        // the integer column is still an integer
        ScenarioParameter quantity = ScenarioParameter.parse("NEURON_TYPE:CD_NUCLEUS=SOL,CD_NEURON_TYPE=S:QUANTITY");
        assertThat(quantity.read(quantity.apply(s17, 200))).isEqualTo(200);
        assertThat(ScenarioParameter.parse("NERVE:CD_NERVE=PTN:PEAK").read(peak.apply(s17, 14))).isEqualTo(14);

        assertThatThrownBy(() -> ScenarioParameter.parse("NERVO:CD_NERVE=PTN:PEAK").apply(s17, 1))
                .hasMessageContaining("unknown table");
        assertThatThrownBy(() -> ScenarioParameter.parse("NERVE:CD_NERVE=XX:PEAK").apply(s17, 1))
                .hasMessageContaining("no row");
        assertThatThrownBy(() -> ScenarioParameter.parse("NERVE:CD_NERVE=PTN:PICO").apply(s17, 1))
                .hasMessageContaining("has no column");
        assertThatThrownBy(() -> ScenarioParameter.parse("NERVE:PEAK")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aParameterInTheSettingsInTheSeedAndInTheDuration() {
        ScenarioParameter width = ScenarioParameter.parse("settings.nerveStimulus.PTN.pulseWidth");
        Scenario changed = width.apply(s17, 0.5);
        assertThat(((Number) width.read(changed)).doubleValue()).isEqualTo(0.5);
        Map<?, ?> settings = (Map<?, ?>) changed.legacy().get("settings");
        assertThat(((Map<?, ?>) settings.get("nerveStimulus")).get("PTN")).isInstanceOf(Map.class);

        assertThat(ScenarioParameter.parse("seed").apply(s17, 7).seed()).isEqualTo(7);
        assertThat(ScenarioParameter.parse("durationMs").apply(s17, 40).durationMs()).isEqualTo(40);
    }

    @Test
    void measures() {
        Measure m = Measure.parse("M=p2p(emg-SOL,1,3)");
        assertThat(m.name()).isEqualTo("M");
        assertThat(m.output()).isEqualTo("emg-SOL");
        double[] t = {0, 1, 2, 3, 4};
        double[] v = {9, 1, -2, 4, -9};
        assertThat(m.ofSeries(t, v)).isEqualTo(6);
        assertThat(Measure.parse("mean(x)").ofSeries(t, v)).isCloseTo(0.6, within(1e-12));
        assertThat(Measure.parse("mean(x)").name()).isEqualTo("mean(x)");
        assertThat(Measure.parse("sd(x,1,3)").ofSeries(t, v)).isCloseTo(3, within(1e-12)); // 1, −2 e 4
        assertThat(Measure.parse("max(x,5,6)").ofSeries(t, v)).isNaN();
        Measure units = Measure.parse("units(disparos-SOL,0,10)");
        assertThat(units.ofSpikes(new int[] {1, 1, 2, 3}, new double[] {0, 5, 6, 11})).isEqualTo(2);
        assertThat(Measure.parse("count(disparos-SOL,0,10)").ofSpikes(new int[] {1, 1, 2, 3}, new double[] {0, 5, 6, 11}))
                .isEqualTo(2);
        assertThatThrownBy(() -> Measure.parse("media(x)")).hasMessageContaining("unknown function");
        assertThatThrownBy(() -> Measure.parse("p2p(x,5,1)")).hasMessageContaining("ends before it starts");
        assertThatThrownBy(() -> Measure.parse("p2p x")).hasMessageContaining("invalid measure");
        assertThat(Sweep.range(5, 7, 0.5)).containsExactly(5.0, 5.5, 6.0, 6.5, 7.0);
    }

    /**
     * The H/M curve in configuration 17 (soleus with Ia afferents), with the stimulus of the tibial nerve
     * at 5 ms: without current, nothing; with more current, the M wave recruits more motoneurons, up to
     * all of them.
     */
    @Test
    void theRecruitmentCurve() {
        Scenario base = ScenarioParameter.parse("NERVE:CD_NERVE=PTN:START").apply(s17, 5);
        Protocols.Prepared hm = Protocols.hmCurve(base, "PTN", "SOL", List.of(0.0, 14.0, 40.0), null, null);
        assertThat(hm.scenario().durationMs()).isEqualTo(65);

        List<Sweep.Row> rows = hm.sweep().run(hm.scenario(), new LegacyEngine(1), null, null);

        assertThat(rows).extracting(Sweep.Row::value).containsExactly(0.0, 14.0, 40.0);
        double[] mUnits = rows.stream().mapToDouble(r -> r.measures()[2]).toArray();
        assertThat(mUnits[0]).isZero();
        assertThat(mUnits[1]).isGreaterThan(100);
        assertThat(mUnits[2]).isEqualTo(900);
        double[] mP2p = rows.stream().mapToDouble(r -> r.measures()[0]).toArray();
        assertThat(mP2p[2]).isGreaterThan(mP2p[1]).isGreaterThan(mP2p[0]);

        StringBuilder csv = new StringBuilder();
        try {
            hm.sweep().writeCsv(rows, csv);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        assertThat(csv.toString()).startsWith("NERVE:CD_NERVE=PTN:PEAK,M_p2p[mV],H_p2p[mV],M_motoneuronios,H_motoneuronios\n0,");
    }

    /**
     * The conditioning of the H reflex in configuration 18 (soleus with Ia afferents, Ia afferents of the
     * tibialis anterior and Ia interneurons), with the test pulse of the tibial nerve at 100 ms, lowered
     * from the 50 mA stored to 13, where there is an H reflex: what varies is the CT interval, and in the
     * scenario of each simulation the conditioning pulse of the common fibular nerve is CT ms before the
     * test. The column of the parameter is the interval, not the time.
     */
    @Test
    void theConditioningTestProtocol() {
        Scenario s18 = ScenarioParameter.parse("NERVE:CD_NERVE=PTN:PEAK").apply(db.exportScenario(18), 13);
        Protocols.Prepared ct = Protocols.conditioningTest(s18, "PTN", "CPN", "SOL", 15.0,
                List.of(0.0, 1.0, 20.0), null, null);

        assertThat(ct.scenario().durationMs()).isEqualTo(160);
        ScenarioParameter condStart = ScenarioParameter.parse("NERVE:CD_NERVE=CPN:START");
        ScenarioParameter condPeak = ScenarioParameter.parse("NERVE:CD_NERVE=CPN:PEAK");
        ScenarioParameter condActive = ScenarioParameter.parse("NERVE:CD_NERVE=CPN:ACTIVE");
        assertThat(((Number) condPeak.read(ct.scenario())).doubleValue()).isEqualTo(15);
        assertThat(((Number) condActive.read(ct.scenario())).intValue()).isEqualTo(1);
        // the conditioning pulse of each simulation: CT ms before the test, which stays at 100 ms
        for (double interval : ct.sweep().values()) {
            Scenario one = ct.sweep().parameter().apply(ct.scenario(), interval);
            assertThat(((Number) condStart.read(one)).doubleValue()).as("CT de %s ms", interval)
                    .isEqualTo(100 - interval);
            // o pulso teste não se move
            assertThat(((Number) ScenarioParameter.parse("NERVE:CD_NERVE=PTN:START").read(one)).doubleValue())
                    .isEqualTo(100);
        }

        List<Sweep.Row> rows = ct.sweep().run(ct.scenario(), new LegacyEngine(1), null, null);
        assertThat(rows).extracting(Sweep.Row::value).containsExactly(0.0, 1.0, 20.0);
        // the H reflex of the test pulse is in the three of them, and the reciprocal inhibition brings it
        // down at the interval of 1 ms, which is where the inhibitory potential meets the excitatory one
        double[] h = rows.stream().mapToDouble(r -> r.measures()[1]).toArray();
        for (double amplitude : h) {
            assertThat(amplitude).isGreaterThan(0);
        }
        assertThat(h[1]).isLessThan(h[0] / 10).isLessThan(h[2] / 10);
        // the M wave does not change: the conditioning acts on the spinal cord, not on the motor axons
        double[] m = rows.stream().mapToDouble(r -> r.measures()[0]).toArray();
        assertThat(m[1]).isCloseTo(m[0], within(m[0] / 100));
        assertThat(m[2]).isCloseTo(m[0], within(m[0] / 100));

        StringBuilder csv = new StringBuilder();
        try {
            ct.sweep().writeCsv(rows, csv);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        assertThat(csv.toString()).startsWith("CT[ms],M_p2p[mV],H_p2p[mV],M_motoneuronios,H_motoneuronios\n0,");

        // an interval longer than the time of the test pulse would put the conditioning one before zero
        assertThatThrownBy(() -> Protocols.conditioningTest(s18, "PTN", "CPN", "SOL", null, List.of(200.0), null, null))
                .hasMessageContaining("before the start of the simulation");
        assertThatThrownBy(() -> Protocols.conditioningTest(s18, "PTN", "PTN", "SOL", null, List.of(1.0), null, null))
                .hasMessageContaining("are the same");
    }

    /** With a longer mean interval of the tract, the mean force falls. */
    @Test
    void theForceVariability() {
        Scenario base = s17.withDuration(200);
        Protocols.Prepared force = Protocols.forceVariability(base, "CM_ext", "SOL", List.of(3.0, 9.0), 100.0, 200.0);
        List<Sweep.Row> rows = force.sweep().run(force.scenario(), new LegacyEngine(1), null, null);
        assertThat(rows.get(0).measures()[0]).isGreaterThan(rows.get(1).measures()[0]);
        assertThat(rows.get(0).measures()[2]).isCloseTo(rows.get(0).measures()[1] / rows.get(0).measures()[0], within(1e-9));
        assertThat(LegacyJson.toConfig(force.scenario().legacy())).isNotNull();
    }

    /**
     * The tract of the public scenario of force variability is declared by a constant signal of
     * 140 spikes/s, with the MEAN column at zero, and the engine adds the two. The batch has to put
     * its interval where the scenario declares it.
     */
    @Test
    void theForceProtocolSetsTheIntervalOfATractDeclaredByAConstantSignal() throws IOException {
        Scenario base = small(publicScenario("legacy-force-variability")).withDuration(300);
        Protocols.Prepared force = Protocols.forceVariability(base, "CM_ext", "SOL", List.of(10.0), 100.0, 300.0);
        assertThat(force.sweep().parameter().spec())
                .as("the column of the table of measures is still the mean interval of the tract")
                .isEqualTo("NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN");

        Sweep tract = new Sweep(force.sweep().parameter(), List.of(10.0),
                List.of(Measure.parse("spikes=count(disparos-DT-CM_ext,100,300)")));
        double spikes = tract.run(force.scenario(), new LegacyEngine(1), null, null).get(0).measures()[0];
        // 400 axons at 10 ms for 200 ms are 8000 spikes; adding the 140/s of the signal, 19200
        assertThat(spikes)
                .as("spikes of the 400 axons in 200 ms with the interval of the batch at 10 ms: about 8000 when the"
                        + " tract fires at that interval, about 19200 when the batch adds it to the 140 spikes/s of"
                        + " the constant signal of the scenario")
                .isBetween(7600.0, 8400.0);
    }

    /** A rate that follows a series of points has no mean interval to vary: the batch says so. */
    @Test
    void theForceProtocolRefusesATractWhoseRateFollowsASignal() throws IOException {
        Scenario series = publicScenario("legacy-force-task-demyelinated");
        assertThatThrownBy(() -> Protocols.forceVariability(series, "CM_ext", "SOL", List.of(10.0), null, null))
                .as("the tract of this scenario goes from 40 to 250 spikes/s along a series: an interval added to"
                        + " it would not be the interval of the tract")
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("has no mean interval")
                .hasMessageContaining("series");
    }

    private static Scenario publicScenario(String name) throws IOException {
        return JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build()
                .readValue(Files.readAllBytes(Path.of("..", "scenarios", name + ".json")), Scenario.class);
    }

    /** The same scenario with five motoneurons of each type, to run in a test: the tract is what is measured. */
    private static Scenario small(Scenario scenario) {
        Scenario s = scenario;
        for (String nucleus : List.of("SOL", "MG", "LG")) {
            for (String type : List.of("S", "FR", "FF")) {
                s = ScenarioParameter.parse("NEURON_TYPE:CD_NUCLEUS=" + nucleus + ",CD_NEURON_TYPE=" + type
                        + ":QUANTITY").apply(s, 5);
            }
        }
        return s;
    }
}
