package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Invariant 12 of Phase 3, the F wave, pinned as a <b>known absence</b> in the default: a documented
 * defect, not a correction. This test passes because ReMoto has no F wave unless the setting
 * "recurrentDischarge" turns it on (engine {@code fw1}, issue #125; see "The F wave as an option"
 * below).
 *
 * <p><b>What the F wave is.</b> A stimulus on the nerve sends an action potential down the motor
 * axon to the muscle (the M wave) and up the same axon to the soma (antidromic invasion). If the
 * invasion fires the soma, that recurrent discharge travels back down the axon and reaches the
 * muscle a second time, at {@code stimulus + 2 x L_spinal + L_end_plate}: the F wave, a routine
 * clinical measurement.
 *
 * <p><b>Why it is absent.</b> In {@code Motoneuron.atualize}, the antidromic branch (line 131 when
 * this test was written) calls {@code addSomaSpike(t)} but not {@code orthodromicSpikeTrain.add},
 * which the soma spike branch does (line 191). The invasion is recorded at the soma, and reaches the
 * Renshaw cells through the soma's synapses, but it is never sent back down the axon. Whether the
 * original authors left it out on purpose is a question for them: {@code ACHADOS-PARA-OS-AUTORES.md},
 * section 2.14, in the campaign repository (remoto-aux). Adding the line changes results, so it is
 * a modelling decision and is left alone (CONSTITUTION, section 3).
 *
 * <p><b>What is pinned.</b> Every stimulus pulse produces one spike at the terminal (the M wave)
 * and one invasion at the soma, so with no recurrent discharge the two counts are equal; with an F
 * wave the terminal would carry about twice the soma. In {@code projectfr-antidromic-stimulation},
 * whose 80 Hz train overlaps all responses in time, the count is the only robust reading: the
 * campaign measured 95 spikes at the terminal and 95 at the soma with engine {@code nrv1}. A
 * single-pulse variant, built here by changing only the STOP column of the PTN nerve, leaves the F
 * window clean (about 127 to 132 ms for these units) and shows it empty.
 *
 * <p><b>The F wave as an option.</b> Since engine {@code fw1} the scenario settings
 * "recurrentDischarge" (issue #125) send the invasion back down the axon with a probability given
 * for the pool, and {@link FWaveTest} checks it. Without the setting, as in every public scenario,
 * the invasion still stops at the soma, and this test pins exactly that: the default stays the
 * original.
 *
 * <p><b>If this test fails</b> because the terminal now has more spikes than the soma, or spikes in
 * the F window, without the setting, the recurrent discharge leaked into the default: it must stay
 * behind the option (CONSTITUTION, section 3).
 */
class FWaveAbsenceTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "projectfr-antidromic-stimulation.json");

    /** The nerve stimulus of the single-pulse variant: one pulse at START = 100 ms. */
    private static final double SINGLE_PULSE_STOP_MS = 100.5;

    /** Where the F wave of these units would land after the single pulse. */
    private static final double F_FROM_MS = 127;
    private static final double F_TO_MS = 132;

    @Test
    void theAntidromicInvasionIsNotSentBackDownTheAxon() throws Exception {
        Recorder r = run(scenario(null));

        int soma = count(r, "disparos-soma-SOL", 0, Double.MAX_VALUE);
        int terminal = count(r, "disparos-SOL", 0, Double.MAX_VALUE);

        assertThat(soma)
                .as("the stimulus train must invade the somas antidromically, or there is nothing "
                        + "to send back and the comparison below is empty")
                .isGreaterThan(50);
        assertThat(terminal)
                .as("spikes at the terminal (M wave) against invasions at the soma: %d against %d. "
                        + "Equal counts mean the invasion never travels back down the axon, the "
                        + "documented absence of the F wave. About twice the soma means the "
                        + "recurrent discharge now returns: see the class Javadoc before changing "
                        + "this assertion", terminal, soma)
                .isEqualTo(soma);
    }

    @Test
    void aSinglePulseLeavesTheFWindowEmpty() throws Exception {
        Recorder r = run(scenario(SINGLE_PULSE_STOP_MS));

        int soma = count(r, "disparos-soma-SOL", 0, Double.MAX_VALUE);
        int mWave = count(r, "disparos-SOL", 100, F_FROM_MS);

        assertThat(soma)
                .as("the single pulse must invade the somas, or the empty F window proves nothing")
                .isPositive();
        assertThat(mWave)
                .as("the single pulse must produce an M wave, one terminal spike per invaded unit")
                .isEqualTo(soma);
        assertThat(count(r, "disparos-SOL", F_FROM_MS, F_TO_MS))
                .as("terminal spikes in the F window, %.0f to %.0f ms. An F wave would put one "
                        + "here for each invaded unit; finding any means the recurrent discharge "
                        + "now returns down the axon (see the class Javadoc)", F_FROM_MS, F_TO_MS)
                .isZero();
    }

    private static Recorder run(Scenario scenario) {
        Recorder r = new Recorder();
        new LegacyEngine(1).run(scenario, r);
        return r;
    }

    /** Spikes of a spike series with {@code from <= t < to}. */
    private static int count(Recorder r, String series, double from, double to) {
        String csv = r.outputs.get(series);
        assertThat(csv).as("the series %s", series).isNotNull();
        return (int) csv.lines().skip(1)
                .mapToDouble(line -> Double.parseDouble(line.split(",")[0].trim()))
                .filter(t -> t >= from && t < to)
                .count();
    }

    /** The public scenario; with {@code stopMs}, the PTN stimulus stops there and nothing else changes. */
    private static Scenario scenario(Double stopMs) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIO), Scenario.class);
        if (stopMs == null) {
            return s;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> tables = (Map<String, Object>) s.legacy().get("tables");
        @SuppressWarnings("unchecked")
        Map<String, Object> nerves = (Map<String, Object>) tables.get("NERVE");
        @SuppressWarnings("unchecked")
        List<String> columns = (List<String>) nerves.get("columns");
        @SuppressWarnings("unchecked")
        List<List<Object>> rows = (List<List<Object>>) nerves.get("rows");

        int changed = 0;
        for (List<Object> row : rows) {
            if ("PTN".equals(String.valueOf(row.get(columns.indexOf("CD_NERVE"))))) {
                row.set(columns.indexOf("STOP"), stopMs);
                changed++;
            }
        }
        assertThat(changed).as("the scenario stimulates the posterior tibial nerve, PTN").isEqualTo(1);
        return s;
    }
}
