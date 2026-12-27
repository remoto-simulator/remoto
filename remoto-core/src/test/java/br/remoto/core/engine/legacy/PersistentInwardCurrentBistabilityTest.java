package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Invariant 11 of Phase 3, bistability by persistent inward current (PIC), with the criterion of
 * Elias, Chaud and Kohn (2012): a network whose motoneurons have an active dendrite keeps a state
 * that the input no longer explains, and a network with a passive dendrite does not. <b>Since
 * engine {@code hill1} the model does not meet it in this protocol</b>, and this test pins that,
 * together with what the PIC does do: amplify the response to the same input.
 *
 * <p><b>The protocol.</b> Two runs that differ only in {@code gammaCa}, the neuromodulation that
 * switches on the dendritic PIC: 0 (passive) and 0.60 (active, high neuromodulation), as in the
 * article. Both start from the public {@code legacy-force-task} and change what the campaign tool
 * {@code monta11.py} changes (remoto-aux, {@code campanha/fase3}): the descending tract at a base
 * of 72 Hz per fibre with a triangle up to 122 Hz on top, and Ia to motoneuron at 100 nS, the gain
 * of the force-task protocol (at the public 600 nS the stretch loop dominates and the test would
 * measure the loop, not the PIC: {@code ACHADOS-PARA-OS-AUTORES.md}, section 2.17). The rates are
 * not the article's 15 Hz, which belong to its own units: they were calibrated against the
 * force-to-rate curve of ReMoto, about 5% and 38% of maximal voluntary contraction (MVC) in the
 * passive network.
 *
 * <p><b>What is pinned: the same input before and after.</b> The tract is at its base rate for one
 * second, rises and falls back over one second, and stays at the base for another second. The
 * torque and the soleus units active in the last half second are compared with the half second
 * before the triangle, as a fraction of what the triangle added at its top: the share of the
 * excursion the network kept. <b>Since engine {@code hill1}, neither network keeps it</b>: the PIC
 * amplifies the response to the same input — four times the torque of the passive network — but
 * does not store a state. This test pins both facts.
 *
 * <p><b>What it pinned before, and why it changed.</b> Up to engine {@code nrv1} the active
 * network kept 84% of the torque and 83% of the units, and this test pinned that as bistability.
 * It was not. The Hill muscle was integrated by explicit Euler, which is unstable above ~43%
 * activation at the 0.05 ms step; the active network starts at 52% of MVC and crossed that line on
 * the way up. From there the muscle oscillated with a period of two steps, the spindle answered the
 * spurious acceleration with Ia bursts of 50 to 210 Hz, and the stretch reflex kept the units on
 * after the triangle. The passive network never crossed the line, and gave the excursion back then
 * as now. With the muscle stable, the active network keeps 10% of the torque and 7% of the units.
 * Two pairs with a lower base, to be sure it was not a matter of operating point, keep no more:
 * 44 to 84 Hz, 7% of the torque and 2% of the units; 50 to 90 Hz, 0% and 4%.
 *
 * <p><b>What is not pinned, on purpose.</b> The difference between the rising and the falling leg
 * during the triangle. The campaign found the passive network also above on the way down, +6.7% of
 * MVC on average, where the article sees no evident hysteresis; it does not persist after the
 * triangle, so it looks like an effect of the speed of the ramp and not a stored state, but the
 * mechanism was not identified. It is a question for the authors, not a number to freeze.
 *
 * <p><b>What this test measures</b> (engine {@code hill1}, scenario seed 1). Passive: 12.11% of MVC
 * and 285 units before, 27.54% and 591 at the top, 11.41% and 296 after; it kept −5% of the torque
 * and 4% of the units. Active: 52.13% and 662 before, 74.54% and 801 at the top, 54.41% and 672
 * after; it kept 10% of the torque and 7% of the units. The tract delivered 76.6 and 77.4 Hz
 * before the triangle and 76.8 and 77.6 Hz after it: the input did come back.
 *
 * <p>Up to {@code nrv1}, removing the call that activates the PIC from
 * {@code Motoneuron.atualizeSoma} made the active network give exactly the passive numbers; that is
 * what {@link #theSameInputDrivesTheActiveNetworkHarder()} now catches. The campaign's own protocol,
 * with an 8 s triangle, was measured only on {@code nrv1}, where the active network crossed the
 * instability too; it was not run again.
 *
 * <p>Two runs of 3 s of the three-muscle network at the 0.05 ms step make this test the slowest of
 * the module: about 100 s on a free machine, 170 s with another build running.
 */
class PersistentInwardCurrentBistabilityTest {

    /** The reference of the other Phase 3 measurements, in N.m. */
    private static final double MVC_NM = -103.2081;

    private static final double BASE_HZ = 72;
    private static final double PEAK_HZ = 122;
    private static final double TINI_MS = 1000;
    private static final double RISE_MS = 500;
    private static final double TFIN_MS = TINI_MS + 2 * RISE_MS;
    private static final double DURATION_MS = TFIN_MS + 1000;

    /** Half a second of base before the triangle (the first half second is the start-up), and the last half second. */
    private static final double WINDOW_MS = 500;

    /** The tract has 400 fibres. */
    private static final int TRACT_FIBRES = 400;

    private static Window passiveBefore, passiveTop, passiveAfter;
    private static Window activeBefore, activeTop, activeAfter;

    @BeforeAll
    static void runThePair() throws Exception {
        Recorder passive = run(0.0);
        passiveBefore = window(passive, TINI_MS - WINDOW_MS, TINI_MS);
        passiveTop = window(passive, TINI_MS + RISE_MS - 100, TINI_MS + RISE_MS + 100);
        passiveAfter = window(passive, DURATION_MS - WINDOW_MS, DURATION_MS);

        Recorder active = run(0.60);
        activeBefore = window(active, TINI_MS - WINDOW_MS, TINI_MS);
        activeTop = window(active, TINI_MS + RISE_MS - 100, TINI_MS + RISE_MS + 100);
        activeAfter = window(active, DURATION_MS - WINDOW_MS, DURATION_MS);
    }

    @Test
    void theInputComesBackToItsBase() {
        for (Window[] w : new Window[][] {{passiveBefore, passiveAfter}, {activeBefore, activeAfter}}) {
            assertThat(w[1].tractHz())
                    .as("tract rate delivered after the triangle, %.1f Hz, against %.1f Hz before it. "
                            + "If they differ, the network is not seeing the same input and the "
                            + "comparison below says nothing about a stored state", w[1].tractHz(),
                            w[0].tractHz())
                    .isCloseTo(w[0].tractHz(), within(0.10 * w[0].tractHz()));
            assertThat(w[0].tractHz())
                    .as("the tract must deliver its base rate, %.0f Hz, before the triangle; far "
                            + "from it, the scenario did not reach the generator", BASE_HZ)
                    .isCloseTo(BASE_HZ, within(0.25 * BASE_HZ));
        }
    }

    @Test
    void thePassiveNetworkGivesBackWhatTheTriangleAdded() {
        double torque = kept(passiveBefore.torque(), passiveTop.torque(), passiveAfter.torque());
        double units = kept(passiveBefore.units(), passiveTop.units(), passiveAfter.units());

        assertThat(torque)
                .as("passive dendrite (gammaCa 0): torque %.2f%% of MVC before, %.2f%% at the top, "
                        + "%.2f%% after, so it kept %.0f%% of the excursion. Without the PIC there is "
                        + "nothing to hold the units, and the network must come back", passiveBefore.torque(),
                        passiveTop.torque(), passiveAfter.torque(), 100 * torque)
                .isLessThan(0.25);
        assertThat(units)
                .as("passive dendrite: %d soleus units active before, %d at the top, %d after, so it "
                        + "kept %.0f%% of the units the triangle recruited", passiveBefore.units(),
                        passiveTop.units(), passiveAfter.units(), 100 * units)
                .isLessThan(0.25);
    }

    @Test
    void theSameInputDrivesTheActiveNetworkHarder() {
        assertThat(activeBefore.torque())
                .as("on the same base input, the active network gives %.2f%% of MVC and the passive "
                        + "one %.2f%% (on hill1, 52.13 and 12.11). The PIC amplifies the response; "
                        + "without it the two networks are the same", activeBefore.torque(),
                        passiveBefore.torque())
                .isGreaterThan(3 * passiveBefore.torque());
        assertThat(activeBefore.units())
                .as("soleus units active on the base input: %d with the PIC, %d without (on hill1, "
                        + "662 and 285)", activeBefore.units(), passiveBefore.units())
                .isGreaterThan(2 * passiveBefore.units());
    }

    @Test
    void theActiveNetworkDoesNotKeepTheStateEither() {
        double torque = kept(activeBefore.torque(), activeTop.torque(), activeAfter.torque());
        double units = kept(activeBefore.units(), activeTop.units(), activeAfter.units());

        assertThat(torque)
                .as("active dendrite (gammaCa 0.60): torque %.2f%% of MVC before, %.2f%% at the top, "
                        + "%.2f%% after, so it kept %.0f%% of the excursion (on hill1, 10%%). Up to "
                        + "nrv1 it kept 84%%, and that was the Hill muscle oscillating, not the PIC. "
                        + "If this fails because the network now keeps the state, bistability "
                        + "appeared: that is for a conversation, not for updating the test",
                        activeBefore.torque(), activeTop.torque(), activeAfter.torque(), 100 * torque)
                .isLessThan(0.25);
        assertThat(units)
                .as("active dendrite: %d soleus units active before, %d at the top, %d after, so it "
                        + "kept %.0f%% of the units the triangle recruited (on hill1, 7%%)",
                        activeBefore.units(), activeTop.units(), activeAfter.units(), 100 * units)
                .isLessThan(0.25);
    }

    // ------------------------------------------------------------------ support

    /** Share of the excursion from before to the top that is still there after. */
    private static double kept(double before, double top, double after) {
        assertThat(top - before)
                .as("the triangle must raise the response, or there is no excursion to keep: %.2f "
                        + "before, %.2f at the top", before, top)
                .isPositive();
        return (after - before) / (top - before);
    }

    private record Window(double torque, int units, double tractHz) {
    }

    /** Mean torque in % of MVC, soleus units with a terminal spike, and tract rate per fibre in Hz. */
    private static Window window(Recorder r, double from, double to) {
        double sum = 0;
        int n = 0;
        for (String line : r.outputs.get("torque").lines().skip(1).toList()) {
            String[] p = line.split(",");
            double t = Double.parseDouble(p[0]);
            if (t >= from && t < to) {
                sum += Double.parseDouble(p[1]);
                n++;
            }
        }
        assertThat(n).as("torque samples between %.0f and %.0f ms", from, to).isPositive();

        Set<Integer> units = new HashSet<>();
        series(r, "disparos-SOL").lines().skip(1).forEach(line -> {
            String[] p = line.split(",");
            double t = Double.parseDouble(p[0]);
            if (t >= from && t < to) {
                units.add(Integer.parseInt(p[1].trim()));
            }
        });

        long tract = series(r, "disparos-DT-CM_ext").lines().skip(1)
                .mapToDouble(line -> Double.parseDouble(line.split(",")[0]))
                .filter(t -> t >= from && t < to)
                .count();

        return new Window(sum / n / MVC_NM * 100, units.size(),
                tract / (double) TRACT_FIBRES / ((to - from) / 1000));
    }

    private static String series(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("the series %s", name).isNotNull();
        return csv;
    }

    private static Recorder run(double gammaCa) throws Exception {
        Recorder r = new Recorder();
        new LegacyEngine(4).run(scenario(gammaCa), r);
        return r;
    }

    /** {@code legacy-force-task} with what {@code monta11.py} changes; the pair differs only in {@code gammaCa}. */
    @SuppressWarnings("unchecked")
    private static Scenario scenario(double gammaCa) throws Exception {
        Scenario s = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "legacy-force-task.json")), Scenario.class);
        Map<String, Object> tables = (Map<String, Object>) s.legacy().get("tables");

        int commands = 0;
        for (List<Object> r : rows(tables, "DESCENDING_COMMANDS")) {
            if ("CM_ext".equals(r.get(column(tables, "DESCENDING_COMMANDS", "CD_NEURON_TYPE")))) {
                set(tables, "DESCENDING_COMMANDS", r, "CD_SIGNAL", "triangle");
                set(tables, "DESCENDING_COMMANDS", r, "MOD_TYPE", "rate");
                set(tables, "DESCENDING_COMMANDS", r, "TINI", TINI_MS);
                // a triangle is only a triangle when TFIN - TINI = 2 x WIDTH (ACHADOS 2.16)
                set(tables, "DESCENDING_COMMANDS", r, "TFIN", TFIN_MS);
                set(tables, "DESCENDING_COMMANDS", r, "AMP", PEAK_HZ - BASE_HZ);
                set(tables, "DESCENDING_COMMANDS", r, "FREQ", 0.0);
                set(tables, "DESCENDING_COMMANDS", r, "WIDTH", RISE_MS);
                set(tables, "DESCENDING_COMMANDS", r, "DELAY", 0.0);
                commands++;
            }
        }
        assertThat(commands).as("the scenario commands the CM_ext tract").isEqualTo(1);

        for (List<Object> r : rows(tables, "NEURON_TYPE")) {
            if ("TR".equals(r.get(column(tables, "NEURON_TYPE", "CD_CATEGORY")))
                    && "CM_ext".equals(r.get(column(tables, "NEURON_TYPE", "CD_NEURON_TYPE")))) {
                // Poisson at the base rate: MEAN is the mean interval, and the generator adds 1000/MEAN
                // to the modulation; an unknown DISTRIBUTION code leaves the tract silent without error
                set(tables, "NEURON_TYPE", r, "DISTRIBUTION", "P");
                set(tables, "NEURON_TYPE", r, "MEAN", 1000.0 / BASE_HZ);
                set(tables, "NEURON_TYPE", r, "STD", 0);
            }
        }
        Map<String, Object> settings = (Map<String, Object>) s.legacy().get("settings");
        settings.remove("tractStd");
        settings.remove("tractSeries");
        // the values below were measured with it, when the public file had no rule (issue #226)
        settings.put("persistentCalcium", "original");

        for (List<Object> r : rows(tables, "CONDUCTANCE_TYPE")) {
            if (String.valueOf(r.get(0)).startsWith("AF Ia-MN")) {
                set(tables, "CONDUCTANCE_TYPE", r, "GMAX", 100);
            }
        }

        int found = 0;
        for (List<Object> r : rows(tables, "MISCELLANEOUS")) {
            if ("gammaCa".equals(r.get(column(tables, "MISCELLANEOUS", "PROPERTY")))) {
                set(tables, "MISCELLANEOUS", r, "VALUE", gammaCa);
                found++;
            }
        }
        assertThat(found).as("the scenario has the gammaCa property").isEqualTo(1);

        return s.withDuration(DURATION_MS);
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> rows(Map<String, Object> tables, String table) {
        return (List<List<Object>>) ((Map<String, Object>) tables.get(table)).get("rows");
    }

    @SuppressWarnings("unchecked")
    private static int column(Map<String, Object> tables, String table, String name) {
        int i = ((List<String>) ((Map<String, Object>) tables.get(table)).get("columns")).indexOf(name);
        assertThat(i).as("column %s of %s", name, table).isNotNegative();
        return i;
    }

    private static void set(Map<String, Object> tables, String table, List<Object> row, String name, Object value) {
        row.set(column(tables, table, name), value);
    }
}
