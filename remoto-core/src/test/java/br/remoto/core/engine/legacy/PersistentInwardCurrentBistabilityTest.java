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
 * that the input no longer explains, and a network with a passive dendrite does not.
 *
 * <p><b>The protocol.</b> Two runs that differ only in {@code gammaCa}, the neuromodulation that
 * switches on the dendritic PIC: 0 (passive) and 0.60 (active, high neuromodulation), as in the
 * article. Both start from the public {@code aidp-force-task-s0} and change what the campaign tool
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
 * excursion the network kept. The passive network gives it back, the active one keeps most of it.
 * That is a stored state, and it does not appear without the PIC.
 *
 * <p><b>What is not pinned, on purpose.</b> The difference between the rising and the falling leg
 * during the triangle. The campaign found the passive network also above on the way down, +6.7% of
 * MVC on average, where the article sees no evident hysteresis; it does not persist after the
 * triangle, so it looks like an effect of the speed of the ramp and not a stored state, but the
 * mechanism was not identified. It is a question for the authors, not a number to freeze.
 *
 * <p><b>What this test measured</b> (scenario seed 1). Passive: 11.44% of MVC and 284 units before,
 * 26.57% and 568 at the top, 12.13% and 314 after; it kept 5% of the torque and 11% of the units.
 * Active: 51.99% and 662 before, 76.02% and 816 at the top, 72.08% and 790 after; it kept 84% of
 * the torque and 83% of the units. The campaign, with an 8 s triangle and 1 s at the base after it,
 * found the same direction (passive 11.44 to 9.95%, active 51.99 to 70.22%). The tract delivered
 * 76.6 and 76.7 Hz before the triangle and 78.2 and 75.6 Hz after it: the input did come back.
 *
 * <p>Checked by mutation: with the call that activates the PIC removed from
 * {@code Motoneuron.atualizeSoma}, the active network gives exactly the passive numbers, keeps 5%,
 * and only {@link #theActiveNetworkKeepsMostOfIt()} fails.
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
    void theActiveNetworkKeepsMostOfIt() {
        double torque = kept(activeBefore.torque(), activeTop.torque(), activeAfter.torque());
        double units = kept(activeBefore.units(), activeTop.units(), activeAfter.units());

        assertThat(torque)
                .as("active dendrite (gammaCa 0.60): torque %.2f%% of MVC before, %.2f%% at the top, "
                        + "%.2f%% after, so it kept %.0f%% of the excursion. Bistability means the "
                        + "units recruited by the triangle keep firing on the same input that did not "
                        + "recruit them; below half, the PIC is not holding the state", activeBefore.torque(),
                        activeTop.torque(), activeAfter.torque(), 100 * torque)
                .isGreaterThan(0.5);
        assertThat(units)
                .as("active dendrite: %d soleus units active before, %d at the top, %d after, so it "
                        + "kept %.0f%% of the units the triangle recruited", activeBefore.units(),
                        activeTop.units(), activeAfter.units(), 100 * units)
                .isGreaterThan(0.5);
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

    /** {@code aidp-force-task-s0} with what {@code monta11.py} changes; the pair differs only in {@code gammaCa}. */
    @SuppressWarnings("unchecked")
    private static Scenario scenario(double gammaCa) throws Exception {
        Scenario s = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", "aidp-force-task-s0.json")), Scenario.class);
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
