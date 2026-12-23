package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Fasciculations as an option (scenario settings "fasciculationRate" and "fasciculationOrigin", issue
 * #129): ectopic discharges of each motoneuron, at random, as a Poisson process at the rate given for
 * the pool. One that starts at the terminal of the axon reaches the muscle at once and goes up the
 * whole axon to the soma; one that starts at the soma end of the axon fires the soma and goes down the
 * whole axon to the muscle.
 *
 * <p>The runs are those of {@code projectfr-h-reflex-m-wave} with the nerve off: the 900 motoneurons
 * of the soleus at rest, which never fire without the option, so the EMG is 0 and every spike is a
 * fasciculation. The axon goes 0.2 m from the end plate to the point of the stimulus and 0.6 m from
 * there to the spinal cord, and its absolute refractory period, like that of the soma, is 5 ms.
 */
class FasciculationTest {

    private static final String M_WAVE = "projectfr-h-reflex-m-wave";

    /** The distances of the posterior tibial nerve, in m: from the stimulus to the spinal cord and to the end plate. */
    private static final double STIMULUS_SPINAL_M = 0.6;
    private static final double STIMULUS_END_PLATE_M = 0.2;

    private static final double STEP_MS = 0.05;

    /** The absolute refractory periods of the motor axon and of the soma in the scenario, in ms. */
    private static final double REFRACTORY_MS = 5;

    private static final int UNITS = 900;

    /** Without the Ia afferents that the pulse also excites, whose reflex would send other spikes down the axons. */
    private static final Map<String, Object> NO_REFLEX = Map.of("afferentLoss", Map.of("SOL:Ia", 1.0, "LG:Ia", 1.0));

    @Test
    void withoutTheOptionNothingChanges() throws Exception {
        Recorder missing = rest(Map.of(), 1, 50, 1);
        Recorder zero = rest(Map.of("fasciculationRate", Map.of("SOL", 0.0),
                "fasciculationOrigin", Map.of("SOL", "proximal")), 1, 50, 1);
        assertThat(zero.outputs).as("0 is the original, bit for bit, whatever the origin").isEqualTo(missing.outputs);
        assertThat(missing.outputs).as("at rest no motoneuron fires: no spike, so no train of spikes")
                .doesNotContainKey("disparos-SOL");
    }

    /**
     * 900 motoneurons at 2 Hz for 250 ms: 450 discharges are expected, a Poisson count of standard
     * deviation 21, and the count of each motoneuron is Poisson too, its variance equal to its mean
     * (index of dispersion 1, with a standard deviation of 0.05 over 900 units). The refractory
     * period of 5 ms takes out about 1% of them, the share of the intervals shorter than it.
     */
    @Test
    void theDischargesComeAtRandomAtTheRateOfThePool() throws Exception {
        double rate = 2, durationMs = 250;
        Recorder r = rest(Map.of("fasciculationRate", Map.of("SOL", rate)), 1, durationMs, 1);
        Map<Integer, List<Double>> terminal = byUnit(r, "disparos-SOL");
        int count = terminal.values().stream().mapToInt(List::size).sum();
        double expected = UNITS * rate * durationMs / 1000;
        System.out.printf("2 Hz, 250 ms: %d discharges of 900 units, %.0f expected%n", count, expected);
        assertThat((double) count).as("the count, Poisson around %.0f", expected)
                .isBetween(expected - 4.5 * Math.sqrt(expected), expected + 4.5 * Math.sqrt(expected));

        double mean = (double) count / UNITS, squares = 0;
        for (int unit = 1; unit <= UNITS; unit++) {
            int n = terminal.getOrDefault(unit, List.of()).size();
            squares += (n - mean) * (n - mean);
        }
        double dispersion = squares / (UNITS - 1) / mean;
        System.out.printf("index of dispersion of the counts of the units: %.3f%n", dispersion);
        assertThat(dispersion).as("each unit fires as a Poisson process of its own").isBetween(0.8, 1.2);
    }

    /**
     * A discharge of the terminal is in the muscle at once and invades the soma after the whole axon,
     * the end plate to the point of the stimulus and that point to the spinal cord, each rounded to
     * the step; the soma takes it at the step after it arrives, as it takes the spike of the stimulus.
     * A discharge of the soma end goes the other way, after the same time.
     */
    @Test
    void eachOriginSendsTheDischargeAlongTheWholeAxon() throws Exception {
        double durationMs = 120;
        for (String origin : List.of("distal", "proximal")) {
            Recorder r = rest(Map.of("fasciculationRate", Map.of("SOL", 2.0),
                    "fasciculationOrigin", Map.of("SOL", origin)), 1, durationMs, 1);
            Map<Integer, Double> velocity = velocities(r);
            Map<Integer, List<Double>> terminal = byUnit(r, "disparos-SOL");
            Map<Integer, List<Double>> soma = byUnit(r, "disparos-soma-SOL");
            boolean distal = origin.equals("distal");
            int checked = 0;
            for (Map.Entry<Integer, List<Double>> e : (distal ? terminal : soma).entrySet()) {
                int unit = e.getKey();
                double axon = latency(STIMULUS_END_PLATE_M, velocity.get(unit)) + latency(STIMULUS_SPINAL_M, velocity.get(unit));
                List<Double> arrivals = (distal ? soma : terminal).getOrDefault(unit, List.of());
                assertThat(arrivals).as("unit %d, %s: nothing arrives that did not start", unit, origin)
                        .hasSizeLessThanOrEqualTo(e.getValue().size());
                for (double start : e.getValue()) {
                    if (start + axon + 2 * STEP_MS > durationMs) {
                        continue;
                    }
                    assertThat(arrivals).as("unit %d, %s: a discharge at %.2f ms arrives at the other end %.2f ms later,"
                                    + " along the axon, or a step after; it came at %s", unit, origin, start, axon, arrivals)
                            .anySatisfy(arrival -> assertThat(arrival - start - axon).isBetween(-1e-9, STEP_MS + 1e-9));
                    checked++;
                }
            }
            System.out.printf("%s: %d discharges along the axon%n", origin, checked);
            assertThat(checked).isGreaterThan(100);
        }
    }

    /**
     * A discharge of the terminal that invades the soma meets the recurrent discharge of the F wave
     * (issue #125): with probability 1 every fasciculation comes back to the muscle as its F response,
     * after twice the axon and the turnaround at the soma, which is how Roth (1984) placed the origin
     * of fasciculations below the point of the stimulus, and the second peak that Kleine et al. (2012)
     * found 32 and 35 ms after the fasciculations of the gastrocnemius. Only the fasciculations with
     * no other spike of the unit within the way there and back: another discharge of the terminal
     * meets the response on its way down, and both stop.
     */
    @Test
    void aDistalDischargeComesBackAsItsFResponse() throws Exception {
        double durationMs = 150;
        Recorder r = rest(Map.of("fasciculationRate", Map.of("SOL", 2.0), "recurrentDischarge", Map.of("SOL", 1.0)),
                1, durationMs, 1);
        Map<Integer, Double> velocity = velocities(r);
        double shortest = Double.POSITIVE_INFINITY, longest = 0;
        int checked = 0;
        for (Map.Entry<Integer, List<Double>> e : byUnit(r, "disparos-SOL").entrySet()) {
            int unit = e.getKey();
            double back = 2 * (latency(STIMULUS_END_PLATE_M, velocity.get(unit)) + latency(STIMULUS_SPINAL_M, velocity.get(unit)))
                    + br.remoto.core.simulation.neuron.Motoneuron.TURNAROUND_MS;
            List<Double> spikes = e.getValue();
            for (double spike : spikes) {
                if (spike + back + 2 * STEP_MS > durationMs) {
                    continue;
                }
                List<Double> near = spikes.stream().filter(x -> x != spike && x > spike - back - 2 * STEP_MS - 1e-9
                        && x < spike + back + 2 * STEP_MS + 1e-9).toList();
                if (!near.stream().allMatch(x -> x - spike - back > -1e-9)) {
                    continue; // another spike within the way there and back
                }
                assertThat(near).as("unit %d: the fasciculation at %.2f ms comes back %.2f ms later, or a step or two"
                        + " after; the unit has %s", unit, spike, back, spikes).hasSize(1);
                shortest = Math.min(shortest, near.get(0) - spike);
                longest = Math.max(longest, near.get(0) - spike);
                checked++;
            }
        }
        System.out.printf("%d fasciculations come back %.2f to %.2f ms later%n", checked, shortest, longest);
        assertThat(checked).isGreaterThan(100);
    }

    /**
     * At rest the EMG is 0 and every potential on it is a fasciculation: each run of the EMG away
     * from 0, after 1 ms or more at 0, starts at a discharge of the terminal, and every discharge
     * that no other preceded by 30 ms, longer than any potential, starts one. 900 motoneurons at
     * 0.03 Hz for 600 ms give some 16 discharges, 37 ms apart on average.
     */
    @Test
    void everyPotentialOfTheEmgAtRestIsADischarge() throws Exception {
        Recorder r = rest(Map.of("fasciculationRate", Map.of("SOL", 0.03)), 3, 600, 1);
        List<Double> discharges = new ArrayList<>(spikes(r, "disparos-SOL"));
        discharges.sort(null);
        List<Double> onsets = onsets(series(r, "emg-bruto-SOL"), 1e-12, 1.0);
        System.out.printf("0.03 Hz, 600 ms: %d discharges, %d potentials on the EMG%n", discharges.size(), onsets.size());
        assertThat(discharges).as("some discharges").hasSizeGreaterThan(5);
        for (double onset : onsets) {
            assertThat(discharges).as("the potential at %.2f ms starts at a discharge", onset)
                    .anySatisfy(d -> assertThat(onset - d).isBetween(-1e-9, STEP_MS + 1e-9));
        }
        int alone = 0;
        for (int i = 0; i < discharges.size(); i++) {
            if (i == 0 || discharges.get(i) - discharges.get(i - 1) > 30) {
                alone++;
            }
        }
        assertThat(onsets.size()).as("one potential per discharge, but those that overlap").isBetween(alone, discharges.size());
    }

    /**
     * The collision test of Roth (1982): a stimulus of the nerve shortly after a discharge of the
     * terminal finds it on its way up. If it has not yet passed the point of the stimulus, the spike
     * of the stimulus meets it on its way down and both stop; if it passed less than the refractory
     * period before, the axon there does not answer the start of the stimulus. Either way the unit
     * gives no spike to the M wave at its time. A discharge of the terminal while the spike of the
     * stimulus is on its way down meets it too: the muscle gets the discharge instead. A unit whose
     * last discharge passed earlier, and that does not discharge while the spike comes down, answers
     * as without fasciculations. One pulse of 1 ms at 60 mA at 5 ms, every motor axon of the soleus,
     * 20 Hz.
     */
    @Test
    void theStimulusCollidesWithADischargeOnItsWayUp() throws Exception {
        Recorder without = stimulus(Map.of(), 1);
        Recorder with = stimulus(Map.of("fasciculationRate", Map.of("SOL", 20.0)), 1);
        Map<Integer, Double> velocity = velocities(with);
        Map<Integer, List<Double>> m = byUnit(without, "disparos-SOL");
        Map<Integer, List<Double>> terminal = byUnit(with, "disparos-SOL");
        assertThat(m).as("every axon answers the stimulus").hasSize(UNITS);
        int collided = 0, refractory = 0, met = 0, answered = 0;
        for (int unit = 1; unit <= UNITS; unit++) {
            double down = latency(STIMULUS_END_PLATE_M, velocity.get(unit));
            double mSpike = m.get(unit).get(0), stimulus = mSpike - down;
            List<Double> spikes = terminal.getOrDefault(unit, List.of());
            boolean hasM = spikes.stream().anyMatch(t -> Math.abs(t - mSpike) < 1e-9);
            List<Double> before = spikes.stream().filter(t -> t <= stimulus + 1e-9).toList();
            double last = before.isEmpty() ? Double.NEGATIVE_INFINITY : before.get(before.size() - 1);
            List<Double> coming = spikes.stream().filter(t -> t > stimulus + 1e-9 && t < mSpike - 1e-9).toList();
            if (last > stimulus - down + 1e-9) {
                assertThat(hasM).as("unit %d: its discharge at %.2f ms was still below the stimulus at %.2f ms",
                        unit, last, stimulus).isFalse();
                collided++;
            } else if (last > stimulus - down - REFRACTORY_MS + STEP_MS) {
                assertThat(hasM).as("unit %d: its discharge at %.2f ms passed the stimulus less than the refractory"
                        + " period before %.2f ms", unit, last, stimulus).isFalse();
                refractory++;
            } else if (!coming.isEmpty()) {
                assertThat(hasM).as("unit %d: its discharge at %.2f ms met the spike of the stimulus on its way down",
                        unit, coming.get(0)).isFalse();
                met++;
            } else if (last < stimulus - down - REFRACTORY_MS - STEP_MS) {
                assertThat(hasM).as("unit %d: its discharges passed long before the stimulus at %.2f ms", unit, stimulus)
                        .isTrue();
                answered++;
            }
        }
        System.out.printf("20 Hz: %d units collide below the stimulus, %d are refractory there, %d meet the spike"
                + " coming down, %d answer%n", collided, refractory, met, answered);
        assertThat(collided).isPositive();
        assertThat(refractory).isPositive();
        assertThat(met).isPositive();
        assertThat(answered).isGreaterThan(UNITS / 2);
    }

    /**
     * Each motoneuron draws from a generator of its own: the same seed gives the same discharges, in
     * any order of the update, and another seed gives others.
     */
    @Test
    void theDrawsAreTheirOwn() throws Exception {
        Map<String, Object> settings = Map.of("fasciculationRate", Map.of("SOL", 2.0));
        Recorder first = rest(settings, 1, 60, 1);
        Recorder parallel = rest(settings, 1, 60, 3);
        Recorder other = rest(settings, 2, 60, 1);
        assertThat(parallel.outputs).as("the parallel update draws the same").isEqualTo(first.outputs);
        assertThat(spikes(other, "disparos-SOL")).as("another seed draws others")
                .isNotEqualTo(spikes(first, "disparos-SOL"));
    }

    /**
     * A lost motoneuron does not fasciculate, and the units that stay fasciculate as without the loss;
     * the fibers they adopt make their potentials larger (issue #122): with the same share for every
     * unit, by the same factor, so the EMG of the reinnervated pool is that of the pool without
     * reinnervation times that factor.
     */
    @Test
    void reinnervationMakesThePotentialsLarger() throws Exception {
        Map<String, Object> lost = Map.of("fasciculationRate", Map.of("SOL", 2.0), "motoneuronLoss", Map.of("SOL", 0.5));
        Map<String, Object> reinnervated = new LinkedHashMap<>(lost);
        reinnervated.put("reinnervation", Map.of("SOL", 1.0));
        Recorder whole = rest(Map.of("fasciculationRate", Map.of("SOL", 2.0)), 1, 60, 1);
        Recorder small = rest(lost, 1, 60, 1);
        Recorder grown = rest(reinnervated, 1, 60, 1);

        Map<Integer, List<Double>> before = byUnit(whole, "disparos-SOL"), after = byUnit(small, "disparos-SOL");
        assertThat(after.keySet()).as("no lost motoneuron fasciculates").allMatch(u -> u <= UNITS / 2);
        before.keySet().removeIf(u -> u > UNITS / 2);
        assertThat(after).as("the units that stay fasciculate as without the loss").isEqualTo(before);
        assertThat(spikes(grown, "disparos-SOL")).isEqualTo(spikes(small, "disparos-SOL"));

        double[] a = values(small, "emg-bruto-SOL"), b = values(grown, "emg-bruto-SOL");
        double peak = 0, factor = Double.NaN;
        for (double v : a) {
            peak = Math.max(peak, Math.abs(v));
        }
        assertThat(peak).as("the pool fasciculates").isPositive();
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i]) > 1e-6 * peak) {
                if (Double.isNaN(factor)) {
                    factor = b[i] / a[i];
                }
                assertThat(b[i] / a[i]).as("sample %d", i).isCloseTo(factor, org.assertj.core.data.Offset.offset(1e-9 * factor));
            }
        }
        System.out.printf("half the pool lost, all its fibers adopted: the potentials grow %.3f times%n", factor);
        assertThat(factor).as("the potentials grow").isGreaterThan(1.5);
    }

    @Test
    void theOptionStaysInTheSettingsAndComesBack() throws Exception {
        LegacyConfig base = LegacyJson.toConfig(scenario(M_WAVE).legacy());
        LegacyConfig with = with(base, Map.of("fasciculationRate", Map.of("SOL", 0.05), "fasciculationOrigin", Map.of("SOL", "proximal")));
        Map<String, Object> stored = LegacyConfigurations.store(LegacyConfigurations.load(with), with).settings();
        assertThat(stored.get("fasciculationRate")).isEqualTo(Map.of("SOL", 0.05));
        assertThat(stored.get("fasciculationOrigin")).isEqualTo(Map.of("SOL", "proximal"));
        LegacyConfig defaults = with(base, Map.of("fasciculationRate", Map.of("SOL", 0.0), "fasciculationOrigin", Map.of("SOL", "distal")));
        assertThat(LegacyConfigurations.store(LegacyConfigurations.load(defaults), defaults).settings())
                .as("0 and \"distal\", the defaults, are not stored")
                .doesNotContainKeys("fasciculationRate", "fasciculationOrigin");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("fasciculationRate", Map.of("SOL", -1)))))
                .hasMessageContaining("fasciculações");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("fasciculationRate", Map.of("SOL", 101)))))
                .hasMessageContaining("fasciculações");
        assertThatThrownBy(() -> LegacyConfigurations.load(with(base, Map.of("fasciculationOrigin", Map.of("SOL", "soma")))))
                .hasMessageContaining("fasciculationOrigin.SOL").hasMessageContaining("distal, proximal");
    }

    // ------------------------------------------------------------------ support

    /** The time a spike takes along {@code metres} of an axon at {@code velocity} m/s, rounded to the step as the engine does. */
    private static double latency(double metres, double velocity) {
        return Math.round(metres / velocity * 1000 / STEP_MS) * STEP_MS;
    }

    /**
     * The times at which the signal leaves {@code epsilon} or less after {@code quietMs} or more there;
     * the signal starts quiet.
     */
    private static List<Double> onsets(double[][] signal, double epsilon, double quietMs) {
        List<Double> onsets = new ArrayList<>();
        double quietSince = Double.NEGATIVE_INFINITY;
        boolean active = false;
        for (double[] sample : signal) {
            if (Math.abs(sample[1]) <= epsilon) {
                if (active) {
                    quietSince = sample[0];
                    active = false;
                }
            } else {
                if (!active && sample[0] - quietSince >= quietMs - 1e-9) {
                    onsets.add(sample[0]);
                }
                active = true;
            }
        }
        return onsets;
    }

    /** The samples of a series, each as its time and its value. */
    private static double[][] series(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        return csv.lines().skip(1).map(l -> l.split(","))
                .map(f -> new double[] {Double.parseDouble(f[0]), Double.parseDouble(f[1])}).toArray(double[][]::new);
    }

    private static double[] values(Recorder r, String name) {
        return java.util.Arrays.stream(series(r, name)).mapToDouble(s -> s[1]).toArray();
    }

    private static List<Double> spikes(Recorder r, String name) {
        String csv = r.outputs.get(name);
        assertThat(csv).as("output %s", name).isNotNull();
        return csv.lines().skip(1).map(l -> Double.parseDouble(l.split(",")[0])).toList();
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

    /** The soleus at rest: {@code projectfr-h-reflex-m-wave} with the nerve off, these settings, seed, duration and threads. */
    private static Recorder rest(Map<String, Object> added, long seed, double durationMs, int threads) throws Exception {
        return run(added, seed, durationMs, threads, false);
    }

    /** The single pulse of the M wave at 60 mA, every motor axon of the soleus, without the reflex, 50 ms. */
    private static Recorder stimulus(Map<String, Object> added, long seed) throws Exception {
        Map<String, Object> all = new LinkedHashMap<>(NO_REFLEX);
        all.putAll(added);
        return run(all, seed, 50, 1, true);
    }

    private static Recorder run(Map<String, Object> added, long seed, double durationMs, int threads, boolean nerve)
            throws Exception {
        Scenario base = scenario(M_WAVE);
        LegacyConfig config = with(LegacyJson.toConfig(base.legacy()), added);
        Configuration conf = LegacyConfigurations.load(config);
        conf.getAllNerves().forEach(n -> {
            NerveVO v = (NerveVO) n;
            if (!nerve) {
                v.setActive(false);
            } else if (v.isActive()) {
                v.setAmp(60);
            }
        });
        config = LegacyConfigurations.store(conf, config);
        Scenario scenario = new Scenario(null, base.name(), "", base.schemaVersion(), seed, durationMs,
                base.stepMs(), Scenario.ENGINE_LEGACY, LegacyJson.toMap(config));
        Recorder r = new Recorder();
        new LegacyEngine(threads).run(scenario, r);
        return r;
    }
}
