package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Invariant 13 of Phase 3, the latencies of the stretch reflex, pinned only where the model can
 * have one: the short-latency response M1, monosynaptic Ia to motoneuron.
 *
 * <p><b>What is measured.</b> A fast imposed dorsiflexion stretches the soleus, and the response is
 * followed along the whole chain: start of the ramp, first afferent Ia volley, response at the soma
 * of the motoneurons, response at the terminal (what reaches the muscle). M1 is the interval from
 * the start of the ramp to the terminal. The test campaign measured 41.8 ms, with about 18 ms from
 * soma to terminal, which is the motor conduction of the model: 0.8 m at about 47 m/s. See
 * {@code ACHADOS-PARA-OS-AUTORES.md}, section 1.10, in the campaign repository (remoto-aux).
 *
 * <p><b>What is not tested, on purpose.</b> M2 and M3. The medium-latency path exists in the tables
 * (group II on the interneurons), but in this arrangement the second response follows a second Ia
 * volley and cannot be told apart from it without switching a pathway off, which changes the model.
 * The long-latency response is transcortical, and the model has nothing above the spinal cord: it
 * cannot exist by construction, and a test for it would only pin its absence.
 *
 * <p><b>The fast ramp, built here.</b> The public scenario {@code estiramento-tornozelo} ramps over
 * 100 ms, and with that ramp the spindle reaches threshold about 37 ms after the start: the latency
 * would measure the ramp, not the conduction and synapses. The variant changes the trapezoid of
 * {@code jointAngleSignal} to width 10 ms <b>and</b> its window to 700–730 ms. The two go together:
 * the trapezoid of {@code Modulation} is only a trapezoid when {@code tfin - tini = 3 x width}, and
 * its descending line has no floor, so width 10 in the original 300 ms window drives the ankle to
 * −135° without warning. Since commit {@code 1785001} the validator refuses that combination.
 *
 * <p><b>The bounds are physiology, not today's numbers.</b> The short-latency stretch reflex of the
 * human soleus appears roughly 30 to 50 ms after the stretch, and the motor conduction from the
 * spinal cord to the soleus takes a little under 20 ms. The test asserts those bands and the order
 * of the chain, not 41.8 ms.
 *
 * <p>Onsets follow the campaign tool {@code estiramento.py}: the first 1 ms bin after the start of
 * the ramp whose spike count exceeds ten times the background rate of the 300 ms before it, and at
 * least five. The run stops at 800 ms, well after M1; the stretch starts at 700 ms, so nothing
 * before it depends on the shorter duration. With seed 1 this test measured the ramp starting at
 * 700.15 ms, the soma at 724 ms and the terminal at 742 ms: M1 of 41.85 ms, 18 ms soma to terminal.
 *
 * <p><b>Why the afferent Ia onset is not compared.</b> The detector is relative to each series'
 * own background. The motoneurons are silent before the ramp, so five spikes in a millisecond mark
 * their response; the 400 Ia fibres fire tonically, so their threshold is ten times a high
 * background, and the Ia "onset" comes out at 726 ms, after the soma it drives. That is the
 * detector, not the model, and an ordering assertion across series with such different
 * backgrounds would test the detector.
 */
class StretchReflexLatencyTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "estiramento-tornozelo.json");

    private static final double RAMP_TINI_MS = 700;
    private static final double RAMP_WIDTH_MS = 10;
    private static final double DURATION_MS = 800;

    private static Recorder run;
    private static double rampStart;

    @BeforeAll
    static void runTheFastStretch() throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        @SuppressWarnings("unchecked")
        Map<String, Object> settings = (Map<String, Object>) s.legacy().get("settings");
        @SuppressWarnings("unchecked")
        Map<String, Object> angle = (Map<String, Object>) settings.get("jointAngleSignal");
        assertThat(angle)
                .as("the public scenario imposes the ankle angle as a trapezoid starting at %.0f ms",
                        RAMP_TINI_MS)
                .containsEntry("shape", "trapezoid")
                .containsEntry("tini", RAMP_TINI_MS);
        angle.put("width", RAMP_WIDTH_MS);
        angle.put("tfin", RAMP_TINI_MS + 3 * RAMP_WIDTH_MS);

        run = new Recorder();
        new LegacyEngine(4).run(s.withDuration(DURATION_MS), run);
        rampStart = rampStart();
    }

    @Test
    void theShortLatencyResponseReachesTheMuscleWithinThePhysiologicalBand() {
        double terminal = onset("disparos-SOL");
        double m1 = terminal - rampStart;

        assertThat(m1)
                .as("M1, from the start of the ramp (%.2f ms) to the response at the soleus "
                        + "terminal (%.0f ms): %.1f ms. The short-latency stretch reflex of the human "
                        + "soleus sits at roughly 30 to 50 ms; outside that band the chain of spindle, "
                        + "Ia conduction, synapse and motor conduction has changed somewhere",
                        rampStart, terminal, m1)
                .isBetween(30.0, 50.0);
    }

    @Test
    void theMotorLegOfTheResponseIsTheConductionTime() {
        double soma = onset("disparos-soma-SOL");
        double terminal = onset("disparos-SOL");

        assertThat(soma)
                .as("the motoneurons respond at the soma (%.0f ms) after the start of the ramp "
                        + "(%.2f ms)", soma, rampStart)
                .isGreaterThan(rampStart);
        assertThat(terminal - soma)
                .as("soma to terminal: %.0f ms. It is the motor conduction of the model, about "
                        + "0.8 m at about 47 m/s; a value outside 14 to 22 ms means the axon velocity "
                        + "or the geometry changed, or the terminal no longer follows the soma",
                        terminal - soma)
                .isBetween(14.0, 22.0);
    }

    /** First instant the ankle angle leaves its resting value by more than 1% of its range. */
    private static double rampStart() {
        String csv = run.outputs.get("articulacao-angulo");
        assertThat(csv).as("the ankle angle series").isNotNull();
        double[][] tv = csv.lines().skip(1)
                .map(line -> line.split(","))
                .map(p -> new double[] {Double.parseDouble(p[0]), Double.parseDouble(p[1])})
                .toArray(double[][]::new);
        double a0 = tv[0][1];
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double[] p : tv) {
            min = Math.min(min, p[1]);
            max = Math.max(max, p[1]);
        }
        double range = max - min;
        assertThat(range)
                .as("the imposed ramp must move the ankle; a flat angle means the trapezoid did "
                        + "not reach the joint")
                .isGreaterThan(1.0);
        for (double[] p : tv) {
            if (Math.abs(p[1] - a0) > 0.01 * range) {
                return p[0];
            }
        }
        throw new AssertionError("the angle never left its resting value");
    }

    /**
     * First 1 ms bin, from the start of the ramp, whose spike count exceeds ten times the
     * background (spikes per ms over the 300 ms before the ramp), and at least five.
     */
    private static double onset(String series) {
        String csv = run.outputs.get(series);
        assertThat(csv).as("the spike series %s", series).isNotNull();
        double[] t = csv.lines().skip(1)
                .mapToDouble(line -> Double.parseDouble(line.split(",")[0]))
                .toArray();
        int start = (int) rampStart;
        double background = 0;
        for (double x : t) {
            if (x >= start - 300 && x < start) {
                background++;
            }
        }
        double limit = Math.max(10 * background / 300, 5);
        for (int a = start; a < start + 100; a++) {
            int n = 0;
            for (double x : t) {
                if (x >= a && x < a + 1) {
                    n++;
                }
            }
            if (n > limit) {
                return a;
            }
        }
        throw new AssertionError(series + ": no response within 100 ms of the start of the ramp");
    }
}
