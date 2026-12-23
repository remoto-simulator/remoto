package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Invariant 10 of Phase 3, conduction block, pinned on the three public scenarios of Cardoso de
 * Oliveira, Watanabe and Kohn (2022): {@code legacy-force-task} (healthy), {@code -s1}
 * (demyelinated, no block) and {@code -s2} (demyelinated, 65% of the motor axons blocked).
 *
 * <p><b>What is pinned: the declared lesion reaches the units.</b> The scenarios differ only in
 * the axon velocities of the motoneuron table and, in S2, the setting {@code axonConductionBlock}.
 * Before any torque is compared, the campaign checks that the lesion is in the product and not
 * only in the file: in S2, the blocked axons must be the slowest 65% of each declared pool, and
 * the soleus units among them must fire at the soma and never reach the terminal; in S1, the
 * slowest axon must conduct as slowly as the table says while every unit still reaches the muscle.
 * The block is read twice, on purpose: in the motoneuron table the run exports (velocity 0), for
 * the three declared muscles, and in the spikes, for the soleus, the only muscle whose terminal
 * train the scenario records. The table alone would miss a block that is set on the neuron but not
 * used for the latency; checked by mutation, the spikes catch it. That is the first measurement of the campaign
 * tool {@code aidp.py} (remoto-aux, {@code campanha/fase3}). The mechanism itself is covered on a
 * database configuration by {@link AxonConductionBlockTest}; this test covers the scenarios that
 * publish it.
 *
 * <p><b>What is not pinned yet, on purpose.</b> The article's claims about torque: maximal
 * voluntary contraction with S1 close to S0 and S2 below it, and the coefficient of variation of
 * the torque at 10% of it (S0 1.67%, S1 about the same, S2 about twice). They take 12 s runs,
 * several seeds and the protocol of the dissertation; since issue #85 the scenarios have its Ia to
 * motoneuron gain of 100 nS, but the campaign has not validated those numbers on them, and a
 * number is not frozen before it is validated (CONSTITUTION).
 *
 * <p><b>What this test measured.</b> With the scenario seeds, 400 ms simulated and the command of
 * the maximum voluntary contraction from the start: in S2, 585 of the 900 soleus axons are
 * blocked, 390 of the 600 of the medial gastrocnemius and 169 of the 260 of the lateral one, each
 * {@code (int)(0.65 x pool)}, and soleus units 1 to 585 fire at the soma and never at the
 * terminal; in S1, no unit is mute, and the slowest axon takes 159.62 ms from soma to terminal
 * against 18.22 ms in S0, a ratio of 8.76 where the velocities drawn give 44.01 / 5.01 = 8.78.
 * Before issue #85 the velocities ran linearly along the ranges of the tables, and the ratio was
 * 8.77 for 44 / 5 = 8.8.
 *
 * <p>Two mutations were run against it: blocking one unit fewer ({@code <} for {@code <=} in
 * {@code NeuronFactory}) fails the two block tests at unit 585; a latency that ignores the axon
 * velocity fails the spike test at unit 1 and the ratio test at 1.000.
 */
class ConductionBlockScenariosTest {

    private static final double DURATION_MS = 400;

    /**
     * A unit whose first soma spike comes later than this may not have reached the terminal by the
     * end of the run in S1, where the slowest axon takes 160 ms. Earlier ones must have.
     */
    private static final double SETTLED_MS = 200;

    private static Scenario s0;
    private static Scenario s1;
    private static Scenario s2;
    private static Recorder r0;
    private static Recorder r1;
    private static Recorder r2;

    @BeforeAll
    static void runTheThreeScenarios() throws Exception {
        s0 = load("legacy-force-task");
        s1 = load("legacy-force-task-demyelinated");
        s2 = load("legacy-force-task-conduction-block");
        r0 = run(s0);
        r1 = run(s1);
        r2 = run(s2);
    }

    /**
     * Every declared pool, read from the table the run itself exports: the blocked axons are the
     * ones with conduction velocity zero, and they must be exactly the slowest declared fraction.
     */
    @Test
    void theBlockedScenarioBlocksTheSlowestDeclaredFractionOfEachPool() {
        Map<String, Object> block = declaredBlock();

        for (Map.Entry<String, Object> e : block.entrySet()) {
            String muscle = e.getKey();
            double fraction = ((Number) e.getValue()).doubleValue();
            int pool = poolSize(s2, muscle);
            int blocked = (int) (pool * fraction);

            Map<Integer, Double> velocity = axonVelocities(r2, muscle);
            assertThat(velocity)
                    .as("%s: the run exports one row per motoneuron of the pool", muscle)
                    .hasSize(pool);
            velocity.forEach((u, v) -> {
                if (u <= blocked) {
                    assertThat(v)
                            .as("%s unit %d is among the slowest %d of %d (%.0f%% declared): its axon "
                                    + "must be blocked, velocity 0", muscle, u, blocked, pool, 100 * fraction)
                            .isZero();
                } else {
                    assertThat(v)
                            .as("%s unit %d is above the blocked %d of %d: its axon must conduct. If it "
                                    + "does not, the block takes more than the scenario declares", muscle, u,
                                    blocked, pool)
                            .isPositive();
                }
            });
        }
    }

    /**
     * The same, seen in the spikes, where the scenario records them: it saves the terminal train of
     * the soleus only. Blocked units keep firing at the soma; none of their spikes reach the muscle.
     */
    @Test
    void theBlockedSoleusUnitsFireAtTheSomaAndNeverReachTheMuscle() {
        double fraction = ((Number) declaredBlock().get("SOL")).doubleValue();
        int pool = poolSize(s2, "SOL");
        int blocked = (int) (pool * fraction);

        Map<Integer, Double> soma = firstSpikes(r2, "disparos-soma-SOL");
        Map<Integer, Double> terminal = firstSpikes(r2, "disparos-SOL");

        long blockedFiring = soma.keySet().stream().filter(u -> u <= blocked).count();
        assertThat(blockedFiring)
                .as("of the %d soleus units the block should silence, %d fire at the soma. Most must, "
                        + "or the absence at the terminal below proves nothing", blocked, blockedFiring)
                .isGreaterThan((long) (0.9 * blocked));

        for (int u : soma.keySet()) {
            if (u <= blocked) {
                assertThat(terminal)
                        .as("soleus unit %d is among the slowest %d of %d (%.0f%% declared) and fires at "
                                + "the soma: its spike must never reach the terminal", u, blocked, pool,
                                100 * fraction)
                        .doesNotContainKey(u);
            } else {
                assertThat(terminal)
                        .as("soleus unit %d is above the blocked %d of %d and fires at the soma: its spike "
                                + "must reach the terminal", u, blocked, pool)
                        .containsKey(u);
            }
        }
    }

    @Test
    void demyelinationWithoutBlockSilencesNoUnit() {
        assertThat(settings(s1))
                .as("S1 is demyelination without conduction block")
                .doesNotContainKey("axonConductionBlock");

        Map<Integer, Double> soma = firstSpikes(r1, "disparos-soma-SOL");
        Map<Integer, Double> terminal = firstSpikes(r1, "disparos-SOL");
        assertThat(soma).as("soleus units firing at the soma in S1").isNotEmpty();

        soma.forEach((u, t) -> {
            if (t < SETTLED_MS) {
                assertThat(terminal)
                        .as("S1 unit %d fires at the soma at %.2f ms and has %.0f ms to reach the "
                                + "terminal: demyelination slows the axon, it must not block it", u, t,
                                DURATION_MS - t)
                        .containsKey(u);
            }
        });
    }

    @Test
    void demyelinationSlowsTheSlowestAxonByTheDeclaredFactor() {
        double v0 = slowestVelocity(r0, "SOL");
        double v1 = slowestVelocity(r1, "SOL");
        double l0 = slowestConduction(r0);
        double l1 = slowestConduction(r1);

        assertThat(v1)
                .as("S1 declares a slower slowest axon than S0")
                .isLessThan(v0);
        assertThat(l1 / l0)
                .as("the slowest soma-to-terminal time grows from %.2f ms (S0) to %.2f ms (S1), a ratio "
                        + "of %.3f. The runs give a slowest velocity of %.2f and %.2f m/s, so the "
                        + "same distance must take %.3f times as long; a different ratio means the "
                        + "declared velocities do not reach the axons", l0, l1, l1 / l0, v0, v1, v0 / v1)
                .isCloseTo(v0 / v1, within(0.02 * v0 / v1));
    }

    // ------------------------------------------------------------------ support

    /**
     * The scenario with the command of the maximum voluntary contraction from the start. Since
     * issue #85 the scenarios have the Ia gain of the program, 0.1 µS, and no soleus unit fires in
     * the first 400 ms of the rest at 40 spikes/s; at 250 spikes/s they do. The lesion under test
     * is in the axons, not in the command.
     */
    private static Scenario load(String id) throws Exception {
        Scenario s = new JsonCodec().fromBytes(
                Files.readAllBytes(Path.of("..", "scenarios", id + ".json")),
                Scenario.class);
        settings(s).put("tractSeries", Map.of("DT:CM_ext", List.of(List.of(0.0, 250.0), List.of(DURATION_MS, 250.0))));
        return s;
    }

    private static Recorder run(Scenario s) {
        Recorder r = new Recorder();
        new LegacyEngine(4).run(s.withDuration(DURATION_MS), r);
        return r;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> settings(Scenario s) {
        return (Map<String, Object>) s.legacy().get("settings");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> declaredBlock() {
        Map<String, Object> block = (Map<String, Object>) settings(s2).get("axonConductionBlock");
        assertThat(block)
                .as("S2 declares the conduction block in legacy.settings.axonConductionBlock, for the "
                        + "soleus among others")
                .isNotNull()
                .containsKey("SOL");
        return block;
    }

    /** Axon conduction velocity of each motoneuron, from the table the run exports, in m/s. */
    private static Map<Integer, Double> axonVelocities(Recorder r, String muscle) {
        String csv = r.outputs.get("tabela-motoneuronios-" + muscle);
        assertThat(csv).as("the motoneuron table of %s", muscle).isNotNull();
        List<String> header = List.of(csv.lines().findFirst().orElseThrow().split(","));
        int unit = header.indexOf("unidade");
        int velocity = header.indexOf("velocidade_axonio[m/s]");
        assertThat(velocity).as("the motoneuron table has the axon velocity column").isNotNegative();
        Map<Integer, Double> v = new TreeMap<>();
        csv.lines().skip(1).forEach(line -> {
            String[] p = line.split(",");
            v.put(Integer.parseInt(p[unit].trim()), Double.parseDouble(p[velocity].trim()));
        });
        return v;
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> motoneuronRows(Scenario s, String muscle, List<String>[] columns) {
        Map<String, Object> tables = (Map<String, Object>) s.legacy().get("tables");
        Map<String, Object> types = (Map<String, Object>) tables.get("NEURON_TYPE");
        columns[0] = (List<String>) types.get("columns");
        int nucleus = columns[0].indexOf("CD_NUCLEUS");
        int category = columns[0].indexOf("CD_CATEGORY");
        List<List<Object>> rows = ((List<List<Object>>) types.get("rows")).stream()
                .filter(r -> muscle.equals(r.get(nucleus)) && "MN".equals(r.get(category)))
                .toList();
        assertThat(rows).as("motoneuron types of %s", muscle).isNotEmpty();
        return rows;
    }

    /** Motoneurons of the pool, summed over the S, FR and FF rows. */
    @SuppressWarnings("unchecked")
    private static int poolSize(Scenario s, String muscle) {
        List<String>[] columns = new List[1];
        List<List<Object>> rows = motoneuronRows(s, muscle, columns);
        int quantity = columns[0].indexOf("QUANTITY");
        return rows.stream().mapToInt(r -> ((Number) r.get(quantity)).intValue()).sum();
    }

    /**
     * The lowest axon velocity of the pool, from the table the run exports, in m/s. Since issue
     * #85 the velocities are drawn from a truncated Gaussian, and the slowest one drawn is not the
     * lower bound of the range in the scenario.
     */
    private static double slowestVelocity(Recorder r, String muscle) {
        return axonVelocities(r, muscle).values().stream().mapToDouble(Double::doubleValue).min().orElseThrow();
    }

    /** The longest time from the first soma spike to the first terminal spike, over the soleus units. */
    private static double slowestConduction(Recorder r) {
        Map<Integer, Double> soma = firstSpikes(r, "disparos-soma-SOL");
        Map<Integer, Double> terminal = firstSpikes(r, "disparos-SOL");
        return soma.entrySet().stream()
                .filter(e -> terminal.containsKey(e.getKey()))
                .mapToDouble(e -> terminal.get(e.getKey()) - e.getValue())
                .max()
                .orElseThrow(() -> new AssertionError("no soleus unit reached the terminal"));
    }

    /** First spike of each unit in a spike series. */
    private static Map<Integer, Double> firstSpikes(Recorder r, String series) {
        String csv = r.outputs.get(series);
        assertThat(csv).as("the spike series %s", series).isNotNull();
        Map<Integer, Double> first = new TreeMap<>();
        csv.lines().skip(1).forEach(line -> {
            String[] p = line.split(",");
            first.merge(Integer.parseInt(p[1].trim()), Double.parseDouble(p[0].trim()), Math::min);
        });
        return first;
    }
}
