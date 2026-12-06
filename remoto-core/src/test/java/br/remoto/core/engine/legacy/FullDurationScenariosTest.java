package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The public scenarios at the duration each one declares (issue #46).
 *
 * <p>{@link PublicScenariosTest} runs every scenario for 40 ms, on every push. What a scenario
 * shows only later has no net there: the bistability, the force of a strong contraction, the end
 * of a ramp. This test runs each scenario for its whole duration and compares the SHA-256 of its
 * outputs with {@code full-duration-scenarios.properties}. The catalog is 453 simulated seconds,
 * hours of machine time, so the test is off unless asked for, and the scheduled workflow
 * {@code full-duration.yml} runs it once a week, split in shards.
 *
 * <p>System properties:
 * <ul>
 * <li>{@code remoto.full=true} switches the runs on;</li>
 * <li>{@code remoto.full.shard=i/n} runs the i-th of n parts of the catalog (parts of about the
 * same simulated time);</li>
 * <li>{@code remoto.full.only=id,id} runs only these scenarios;</li>
 * <li>{@code remoto.full.print=true} writes the hashes instead of comparing them, to record a
 * reference;</li>
 * <li>{@code remoto.full.keep=true} keeps the outputs of every run as text; without it only those
 * of a run whose hash differs are kept;</li>
 * <li>{@code remoto.full.threads=n} sets the threads of each run (default: one per processor).
 * The result is the same with any value.</li>
 * </ul>
 *
 * <p>Everything is written under {@code target/full-duration}: the cost of each run
 * ({@code cost.csv}, and {@code cost.md} for the summary of the workflow), the hash of each output
 * ({@code outputs/}), the outputs themselves ({@code csv/}) and, in print mode,
 * {@code references.properties}.
 *
 * <p>The reference follows the rule of the 40 ms one: it is generated on Linux, checked on the
 * other systems, and changes only in the commit of an engine correction that changes results on
 * purpose, with the new engine version and the line under <i>Results changed</i> in the CHANGELOG.
 * A hash says that the outputs are the ones recorded, not that they are right; what the
 * documentation claims about a scenario is checked apart ({@link BistabilityFullDurationTest}).
 */
class FullDurationScenariosTest {

    private static final String REFERENCES = "full-duration-scenarios.properties";
    private static final Path SCENARIOS = Path.of("..", "scenarios");
    static final Path OUT = Path.of("target", "full-duration");

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static boolean started;

    /** A public scenario and the duration it declares. */
    record Entry(String id, double durationMs) {
        @Override
        public String toString() {
            return id;
        }
    }

    static List<Entry> catalog() throws IOException {
        List<Entry> entries = new ArrayList<>();
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            for (Path file : files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList()) {
                Scenario scenario = MAPPER.readValue(Files.readAllBytes(file), Scenario.class);
                entries.add(new Entry(file.getFileName().toString().replace(".json", ""), scenario.durationMs()));
            }
        }
        return entries;
    }

    /**
     * The catalog in {@code parts} parts of about the same simulated time: the longest scenario
     * first, each one to the part that has the least so far.
     */
    static List<List<Entry>> shards(List<Entry> catalog, int parts) {
        List<List<Entry>> shards = new ArrayList<>();
        double[] load = new double[parts];
        for (int i = 0; i < parts; i++) {
            shards.add(new ArrayList<>());
        }
        List<Entry> longestFirst = new ArrayList<>(catalog);
        longestFirst.sort(Comparator.comparingDouble(Entry::durationMs).reversed().thenComparing(Entry::id));
        for (Entry entry : longestFirst) {
            int lightest = 0;
            for (int i = 1; i < parts; i++) {
                if (load[i] < load[lightest]) {
                    lightest = i;
                }
            }
            shards.get(lightest).add(entry);
            load[lightest] += entry.durationMs();
        }
        return shards;
    }

    static List<Entry> selected() throws IOException {
        List<Entry> entries = catalog();
        String shard = System.getProperty("remoto.full.shard", "").strip();
        if (!shard.isEmpty()) {
            String[] parts = shard.split("/");
            entries = shards(entries, Integer.parseInt(parts[1])).get(Integer.parseInt(parts[0]) - 1);
        }
        String only = System.getProperty("remoto.full.only", "").strip();
        if (!only.isEmpty()) {
            List<String> ids = Arrays.stream(only.split(",")).map(String::strip).toList();
            entries = entries.stream().filter(e -> ids.contains(e.id())).toList();
        }
        return entries;
    }

    @ParameterizedTest(name = "{0}", allowZeroInvocations = true)
    @MethodSource("selected")
    @EnabledIfSystemProperty(named = "remoto.full", matches = "true")
    void eachScenarioRunsItsDeclaredDurationAndGivesTheRecordedOutputs(Entry entry) throws Exception {
        String id = entry.id();
        Scenario scenario = MAPPER.readValue(Files.readAllBytes(SCENARIOS.resolve(id + ".json")), Scenario.class);
        start();

        Path csv = OUT.resolve("csv").resolve(id);
        DigestRecorder run = new DigestRecorder(threads(), csv);
        ManagementFactory.getMemoryPoolMXBeans().forEach(MemoryPoolMXBean::resetPeakUsage);
        long t0 = System.nanoTime();
        new LegacyEngine(threads()).run(scenario, run);
        double wallS = (System.nanoTime() - t0) / 1e9;
        long peakMb = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(p -> p.getType() == MemoryType.HEAP)
                .mapToLong(p -> p.getPeakUsage().getUsed()).sum() >> 20;

        String hash = run.sha256();
        StringBuilder perOutput = new StringBuilder();
        run.digests.forEach((name, digest) -> perOutput.append(digest).append("  ").append(name).append('\n'));
        Files.createDirectories(OUT.resolve("outputs"));
        Files.writeString(OUT.resolve("outputs").resolve(id + ".sha256"), perOutput);

        double simulatedS = scenario.durationMs() / 1000;
        append("cost.csv", String.format(Locale.ROOT, "%s,%.3f,%.1f,%d,%d,%d,%s%n",
                id, simulatedS, wallS, peakMb, run.digests.size(), run.nonFinite, hash));
        append("cost.md", String.format(Locale.ROOT, "| `%s` | %.2f | %.0f | %.1f | %d | %d | %d |%n",
                id, simulatedS, wallS, wallS / simulatedS, peakMb, run.digests.size(), run.nonFinite));

        assertThat(run.digests).as("scenario %s gave no output at all", id).isNotEmpty();

        if (Boolean.getBoolean("remoto.full.print")) {
            append("references.properties", id + "=" + hash + System.lineSeparator());
            System.out.printf("%s=%s%n", id, hash);
            return;
        }

        String expected = references().getProperty(id);
        boolean same = hash.equals(expected);
        if (same && !Boolean.getBoolean("remoto.full.keep")) {
            deleteTree(csv);
        }
        assertThat(expected)
                .as("public scenario %s has no full-duration reference in %s. Record the hash of a "
                        + "Linux run (-Dremoto.full.print=true wrote %s to references.properties) and "
                        + "say in the commit why it is new", id, REFERENCES, hash)
                .isNotNull();
        assertThat(hash)
                .as("the outputs of scenario %s at its declared duration (%.0f ms) are not the "
                        + "recorded ones, with engine %s. Either a change altered results without "
                        + "meaning to, or this system does not reproduce the Linux run bit for bit. "
                        + "The hash of each output is in %s and the outputs in %s; compare them with "
                        + "those of a run of the last green commit (-Dremoto.full.only=%s "
                        + "-Dremoto.full.keep=true). CONTRIBUTING.md, section 6, says what to do next",
                        id, scenario.durationMs(), LegacyEngine.VERSION,
                        OUT.resolve("outputs").resolve(id + ".sha256"), csv, id)
                .isEqualTo(expected);
    }

    @Test
    void theShardsTakeEveryScenarioOnce() throws Exception {
        List<Entry> catalog = catalog();
        for (int parts : new int[] {1, 4, 7}) {
            List<String> taken = shards(catalog, parts).stream().flatMap(List::stream).map(Entry::id).sorted().toList();
            assertThat(taken)
                    .as("split in %d shards, the scheduled job must run every public scenario once: "
                            + "a scenario left out is never checked at full duration, and one taken "
                            + "twice pays its hours twice", parts)
                    .isEqualTo(catalog.stream().map(Entry::id).sorted().toList());
        }
    }

    @Test
    void everyPublicScenarioHasAFullDurationReference() throws Exception {
        assertThat(references().stringPropertyNames())
                .as("every public scenario is checked at its declared duration by the weekly "
                        + "workflow, and one without a line in %s turns that workflow red a week "
                        + "later, far from the commit that added it. Record the hash of a Linux run "
                        + "(full-duration.yml with print ticked, or -Dremoto.full=true "
                        + "-Dremoto.full.only=<id> -Dremoto.full.print=true on Linux) in the commit "
                        + "that adds the scenario", REFERENCES)
                .containsAll(catalog().stream().map(Entry::id).toList());
    }

    @Test
    void everyReferenceIsOfAScenarioThatExists() throws Exception {
        List<String> ids = catalog().stream().map(Entry::id).toList();
        assertThat(references().stringPropertyNames())
                .as("%s lists a scenario that is no longer in scenarios/: the line has to go with "
                        + "the scenario, or the file ends up describing a catalog that does not exist",
                        REFERENCES)
                .isSubsetOf(ids);
    }

    // ------------------------------------------------------------------ support

    static int threads() {
        return Integer.getInteger("remoto.full.threads", Runtime.getRuntime().availableProcessors());
    }

    /** Clears what an earlier run left and writes the heads of the cost tables, once per JVM. */
    private static synchronized void start() throws IOException {
        if (started) {
            return;
        }
        started = true;
        Files.createDirectories(OUT);
        for (String name : List.of("cost.csv", "cost.md", "references.properties")) {
            Files.deleteIfExists(OUT.resolve(name));
        }
        Runtime rt = Runtime.getRuntime();
        append("cost.csv", "scenario,simulated_s,wall_s,peak_heap_mb,outputs,non_finite_values,sha256"
                + System.lineSeparator());
        append("cost.md", String.format(Locale.ROOT,
                "Engine `%s`, %s %s, Java %s, %d processors, %d threads per run, heap limit %d MB, shard `%s`.%n%n"
                        + "| Scenario | Simulated (s) | Wall (s) | Wall per simulated second (s) "
                        + "| Peak heap (MB) | Outputs | Non-finite values |%n|---|---:|---:|---:|---:|---:|---:|%n",
                LegacyEngine.VERSION, System.getProperty("os.name"), System.getProperty("os.arch"),
                System.getProperty("java.version"), rt.availableProcessors(), threads(), rt.maxMemory() >> 20,
                System.getProperty("remoto.full.shard", "all")));
    }

    private static void append(String file, String text) throws IOException {
        Files.writeString(OUT.resolve(file), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(p);
            }
        }
    }

    private static Properties references() throws IOException {
        Properties p = new Properties();
        try (InputStream in = FullDurationScenariosTest.class.getResourceAsStream(REFERENCES)) {
            if (in == null) {
                throw new IllegalStateException(REFERENCES + " is not on the classpath");
            }
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    /** Simulated seconds of each shard, for whoever changes the number of shards. */
    static Map<Integer, Double> simulatedSecondsPerShard(int parts) throws IOException {
        Map<Integer, Double> seconds = new TreeMap<>();
        List<List<Entry>> shards = shards(catalog(), parts);
        for (int i = 0; i < parts; i++) {
            seconds.put(i + 1, shards.get(i).stream().mapToDouble(Entry::durationMs).sum() / 1000);
        }
        return seconds;
    }
}
