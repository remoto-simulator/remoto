package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * {@code remoto sweep --parallel P} (issue #77): up to P runs of a batch at once, with the files of
 * the runs one after another, byte for byte; Ctrl+C and the memory guard stop all of them.
 */
class SweepParallelTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
    private static final String TRACT = "NEURON_TYPE:CD_NUCLEUS=DT,CD_NEURON_TYPE=CM_ext:MEAN";
    private static final long MB = 1024L * 1024;

    @TempDir
    Path tmp;

    /**
     * Scenario 17 at 60 and 80 ms, three seeds each, kept: one run at a time, then three and six
     * at once. sweep.csv, sweep-summary.csv and every file of every run-k/ are the same bytes, and
     * run k is still row k.
     */
    @Test
    void theFilesAreTheSameWithOneAndSeveralRunsAtOnce() throws Exception {
        String[] batch = {"sweep", SCENARIO.toString(), "--param", "durationMs", "--values", "60,80", "--seeds", "3",
                "--keep-runs", "--measure", "f=mean(forca-SOL)", "--measure", "n=count(disparos-SOL)"};
        Path one = tmp.resolve("one");
        Path three = tmp.resolve("three");
        Path six = tmp.resolve("six");

        assertThat(execute(batch, "-o", one.toString())).isZero();
        assertThat(execute(batch, "--parallel", "3", "-o", three.toString())).isZero();
        assertThat(execute(batch, "--parallel", "6", "--threads", "1", "-o", six.toString())).isZero();

        assertThat(files(one)).as("sweep.csv, the summary and six folders").contains(
                Path.of("sweep.csv"), Path.of(SweepSummary.FILE), Path.of("run-6", "config.json"));
        for (Path other : List.of(three, six)) {
            assertThat(files(other)).as("the same files in %s", other.getFileName()).isEqualTo(files(one));
            for (Path file : files(one)) {
                assertThat(Files.readAllBytes(other.resolve(file))).as("%s in %s", file, other.getFileName())
                        .isEqualTo(Files.readAllBytes(one.resolve(file)));
            }
        }
        assertThat(Files.readString(three.resolve("run-5").resolve("config.json"))).as("run-5 is 80 ms, seed 18")
                .containsPattern("\"seed\"\\s*:\\s*18\\b").containsPattern("\"durationMs\"\\s*:\\s*80");
    }

    /**
     * A design kept with --keep-runs, two rows at once: the same sweep.csv, the same config.json and
     * results of each row, and a manifest of each with the same scenario, seed, engine and status
     * as the one written one row at a time; only its id and its instants differ.
     */
    @Test
    void aDesignGivesTheSameRowsAndManifests() throws Exception {
        Path plan = tmp.resolve("plan.csv");
        Files.writeString(plan, "\"" + TRACT + "\",durationMs,seed\n4,60,17\n5,80,5\n4,60,17\n6,70,9\n");
        String[] batch = {"sweep", SCENARIO.toString(), "--design", plan.toString(), "--keep-runs",
                "--measure", "f=mean(forca-SOL)", "--measure", "n=count(disparos-SOL)"};
        Path one = tmp.resolve("one");
        Path two = tmp.resolve("two");

        assertThat(execute(batch, "-o", one.toString())).isZero();
        assertThat(execute(batch, "--parallel", "2", "-o", two.toString())).isZero();

        assertThat(files(two)).isEqualTo(files(one));
        JsonCodec json = new JsonCodec();
        for (Path file : files(one)) {
            if (!file.getFileName().toString().equals("manifest.json")) {
                assertThat(Files.readAllBytes(two.resolve(file))).as("%s", file)
                        .isEqualTo(Files.readAllBytes(one.resolve(file)));
                continue;
            }
            RunManifest a = json.read(one.resolve(file), RunManifest.class);
            RunManifest b = json.read(two.resolve(file), RunManifest.class);
            assertThat(b.status()).as("%s", file).isEqualTo(RunStatus.DONE).isEqualTo(a.status());
            assertThat(b.scenarioSha256()).as("%s", file).isEqualTo(a.scenarioSha256());
            assertThat(b.seed()).isEqualTo(a.seed());
            assertThat(b.engineVersion()).isEqualTo(a.engineVersion());
        }
    }

    /** Ctrl+C during a batch of runs side by side: no table, exit code 130, every run kept cancelled. */
    @Test
    void ctrlCStopsEveryRun() throws Exception {
        Path plan = tmp.resolve("plan.csv");
        Files.writeString(plan, "durationMs,seed\n60,1\n60,2\n60,3\n60,4\n");
        Path out = tmp.resolve("cancelled");
        SweepCommand cmd = design(plan, out);
        cmd.cancellation = Cancellation.onShutdown();
        cmd.cancellation.cancel();

        String said = call(cmd, 130);

        assertThat(said).contains("varredura cancelada");
        assertThat(out.resolve("sweep.csv")).as("no table").doesNotExist();
        List<RunManifest> manifests = manifests(out);
        assertThat(manifests).as("the rows that started").isNotEmpty();
        assertThat(manifests).allMatch(m -> m.status() == RunStatus.CANCELED);
    }

    /**
     * The guard with runs side by side: a heap already over the ceiling stops the batch with exit
     * code 3 and the message of the guard; a row it stopped fails with the memory error, and a row
     * stopped because of another one is cancelled.
     */
    @Test
    void theMemoryGuardStopsEveryRun() throws Exception {
        Path plan = tmp.resolve("plan.csv");
        Files.writeString(plan, "durationMs,seed\n60,1\n60,2\n60,3\n60,4\n");
        Path out = tmp.resolve("full");
        SweepCommand cmd = design(plan, out);
        cmd.cancellation = Cancellation.onShutdown();
        cmd.memory = new MemoryLimit(new MemoryGuard(new FullHeap(), MemoryLimit.FRACTION));

        String said = call(cmd, MemoryLimit.EXIT_CODE);

        assertThat(said).contains("memória insuficiente").contains("95 MB");
        assertThat(out.resolve("sweep.csv")).doesNotExist();
        List<RunManifest> manifests = manifests(out);
        assertThat(manifests).anyMatch(m -> m.status() == RunStatus.FAILED && m.error().startsWith(MemoryGuard.PREFIX));
        assertThat(manifests).allMatch(m -> m.status() == RunStatus.FAILED || m.status() == RunStatus.CANCELED);
    }

    /**
     * The projection of the growth applies to a run only while it runs alone: two runs side by side
     * share the heap, whose growth is not that of either. A heap of 1000 MB holding 100 MB more at
     * each tenth of the run projects past the 800 MB allowed long before it gets there; alone, the
     * run would be stopped at 30%. With the other run still going, only the ceiling applies, and
     * the heap stays under it; once alone, the run is stopped by the projection, at 80%, with 800
     * MB live and 1250 MB projected.
     */
    @Test
    void theProjectionWaitsForARunAlone() {
        GrowingHeap heap = new GrowingHeap();
        MemoryLimit limit = new MemoryLimit(new MemoryGuard(heap, MemoryLimit.FRACTION));
        MemoryLimit.Run a = limit.start();
        MemoryLimit.Run b = limit.start();
        for (int tenth = 1; tenth <= 5; tenth++) {
            heap.live = 100L * tenth * MB;
            a.progress(tenth / 10.0);
            assertThat(limit.exceeded()).as("two runs, %d0%%: the ceiling only", tenth).isFalse();
        }
        limit.finish(b);
        for (int tenth = 6; tenth <= 9 && !limit.exceeded(); tenth++) {
            heap.live = 100L * tenth * MB;
            a.progress(tenth / 10.0);
        }
        assertThat(a.exceeded()).as("alone, the line through its measures goes past the limit").isTrue();
        assertThat(limit.verdict().fraction()).isEqualTo(0.8);
        assertThat(limit.verdict().neededBytes()).as("projected, not live").isCloseTo(1250 * MB, within(MB));
        assertThat(a.manifestError()).startsWith(MemoryGuard.PREFIX);
    }

    @Test
    void aParallelOfLessThanOneIsRefused() {
        Path out = tmp.resolve("zero");
        assertThat(execute(new String[] {"sweep", SCENARIO.toString(), "--param", "durationMs", "--values", "60",
                "--measure", "f=mean(forca-SOL)", "--parallel", "0"}, "-o", out.toString())).isEqualTo(2);
        assertThat(out).as("nothing ran").doesNotExist();
    }

    /** Results in the order of the batch, though the runs end in the opposite order. */
    @Test
    void theResultsComeInTheOrderOfTheBatch() {
        List<Integer> results = ParallelRuns.run(6, 3, i -> {
            sleep(10L * (6 - i));
            return i * i;
        }, new AtomicBoolean());
        assertThat(results).containsExactly(0, 1, 4, 9, 16, 25);
    }

    /** Never more than P runs at once, and P of them at once when the batch has more. */
    @Test
    void noMoreThanPRunsGoAtOnce() {
        AtomicInteger now = new AtomicInteger();
        AtomicInteger most = new AtomicInteger();
        ParallelRuns.run(12, 4, i -> {
            most.accumulateAndGet(now.incrementAndGet(), Math::max);
            sleep(20);
            now.decrementAndGet();
            return i;
        }, new AtomicBoolean());
        assertThat(most.get()).isEqualTo(4);
    }

    /**
     * The first run that fails stops the others, which read the flag as a cancellation; the call
     * returns only after every run it started has ended, and the runs not started never start. A
     * real failure is the one thrown, not the stops it caused.
     */
    @Test
    void aFailureStopsTheOthersAndIsTheOneThrown() {
        AtomicBoolean stop = new AtomicBoolean();
        AtomicInteger started = new AtomicInteger();
        AtomicInteger ended = new AtomicInteger();
        CountDownLatch othersRunning = new CountDownLatch(2);
        assertThatThrownBy(() -> ParallelRuns.run(10, 3, i -> {
            started.incrementAndGet();
            try {
                if (i == 1) {
                    await(othersRunning);
                    throw new IllegalStateException("the engine failed in run 2");
                }
                othersRunning.countDown();
                while (!stop.get()) {
                    sleep(1);
                }
                throw new SimulationCancelledException();
            } finally {
                ended.incrementAndGet();
            }
        }, stop)).isInstanceOf(IllegalStateException.class).hasMessage("the engine failed in run 2");
        assertThat(ended.get()).as("every run that started has ended").isEqualTo(started.get());
        assertThat(started.get()).as("the three of the first wave, not the ten").isEqualTo(3);
    }

    /** With one at a time, the runs go on the calling thread, and the first failure stops the batch. */
    @Test
    void oneAtATimeRunsOnTheCallingThread() {
        Thread caller = Thread.currentThread();
        List<Integer> ran = new ArrayList<>();
        assertThatThrownBy(() -> ParallelRuns.run(5, 1, i -> {
            assertThat(Thread.currentThread()).isSameAs(caller);
            ran.add(i);
            if (i == 2) {
                throw new SimulationCancelledException();
            }
            return i;
        }, new AtomicBoolean())).isInstanceOf(SimulationCancelledException.class);
        assertThat(ran).containsExactly(0, 1, 2);
    }

    private SweepCommand design(Path plan, Path out) {
        SweepCommand cmd = new SweepCommand();
        cmd.scenarioFile = SCENARIO;
        cmd.design = plan;
        cmd.measures = new ArrayList<>(List.of("n=count(disparos-SOL)"));
        cmd.keepRuns = true;
        cmd.parallel = 2;
        cmd.threads = 1;
        cmd.out = out;
        return cmd;
    }

    /** Runs the command and returns what it wrote to stderr, after checking its exit code. */
    private static String call(SweepCommand cmd, int exit) throws Exception {
        PrintStream err = System.err;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        int code;
        try {
            System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
            code = cmd.call();
        } finally {
            System.setErr(err);
        }
        String said = captured.toString(StandardCharsets.UTF_8);
        assertThat(code).as(said).isEqualTo(exit);
        return said;
    }

    private static List<RunManifest> manifests(Path out) throws IOException {
        JsonCodec json = new JsonCodec();
        List<RunManifest> found = new ArrayList<>();
        for (Path file : files(out)) {
            if (file.getFileName().toString().equals("manifest.json")) {
                found.add(json.read(out.resolve(file), RunManifest.class));
            }
        }
        return found;
    }

    /** The files under a folder, relative to it, sorted. */
    private static List<Path> files(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).map(dir::relativize).sorted().toList();
        }
    }

    private static int execute(String[] first, String... rest) {
        String[] args = Arrays.copyOf(first, first.length + rest.length);
        System.arraycopy(rest, 0, args, first.length, rest.length);
        return new CommandLine(new RemotoCli()).execute(args);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** A heap of 100 MB that is already 95 MB full of live data, after every collection. */
    private static final class FullHeap implements MemoryGuard.Heap {
        private final AtomicInteger collections = new AtomicInteger();

        @Override
        public long max() {
            return 100 * MB;
        }

        @Override
        public long collections() {
            return collections.incrementAndGet();
        }

        @Override
        public long usedAfterLastCollection() {
            return 95 * MB;
        }

        @Override
        public long collect() {
            collections.incrementAndGet();
            return 95 * MB;
        }
    }

    /** A heap of 1000 MB whose live data the test chooses. */
    private static final class GrowingHeap implements MemoryGuard.Heap {
        private long collections;
        long live;

        @Override
        public long max() {
            return 1000 * MB;
        }

        @Override
        public long collections() {
            return ++collections;
        }

        @Override
        public long usedAfterLastCollection() {
            return live;
        }

        @Override
        public long collect() {
            collections++;
            return live;
        }
    }
}
