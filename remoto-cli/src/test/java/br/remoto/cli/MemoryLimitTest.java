package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class MemoryLimitTest {

    private static final long MB = 1024L * 1024;
    private static final long GB = 1024 * MB;

    @TempDir
    Path tmp;

    /** A heap of 100 MB that is already 95 MB full of live data, after every collection. */
    private static final class FullHeap implements MemoryGuard.Heap {
        private long collections;

        @Override
        public long max() {
            return 100 * MB;
        }

        @Override
        public long collections() {
            return ++collections;
        }

        @Override
        public long usedAfterLastCollection() {
            return 95 * MB;
        }

        @Override
        public long collect() {
            collections++;
            return 95 * MB;
        }
    }

    /** A heap of 1000 MB whose live data the test chooses, as a run whose activity grows. */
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

    /** The two numbers the web page reads from a memory error (app.js, showFailure). */
    private static final Pattern WEB_PAGE_READS = Pattern.compile("about (\\d+) MB.*allows (\\d+) MB");

    @Test
    void aRunStoppedLateSaysWhereAndAfterHowLong() {
        // measured on 2026-12-01: a 12 s ramp of the descending drive, under -Xmx4500m, ran 8 min
        // and was stopped at 80%; the message said it "was interrupted at the beginning"
        GrowingHeap heap = new GrowingHeap();
        long[] now = {0};
        MemoryLimit limit = new MemoryLimit(new MemoryGuard(heap, MemoryLimit.FRACTION), () -> now[0]);

        // steady up to 70%, then the activity grows: 900 MB live at 80%, over the 800 MB allowed
        for (int percent = 0; percent < 80; percent += 10) {
            heap.live = (100 + percent) * MB;
            now[0] = TimeUnit.SECONDS.toNanos(6L * percent);
            limit.progress(percent / 100.0);
            assertThat(limit.exceeded()).as("at %d%%", percent).isFalse();
        }
        heap.live = 900 * MB;
        now[0] = TimeUnit.SECONDS.toNanos(8 * 60 + 3);
        limit.progress(0.8);

        assertThat(limit.exceeded()).isTrue();
        assertThat(limit.verdict().fraction()).isEqualTo(0.8);
        assertThat(limit.message())
                .contains("cerca de 900 MB").contains("usar 800 MB")
                .contains("interrompida em 80% da simulação, depois de 8 min 3 s de execução")
                .doesNotContain("no começo").contains("-Xmx2g");
        String error = limit.manifestError();
        assertThat(error).startsWith(MemoryGuard.PREFIX)
                .contains("stopped at 80% of the simulation, after 8 min 3 s");
        Matcher read = WEB_PAGE_READS.matcher(error);
        assertThat(read.find()).as("the web page still finds the two numbers").isTrue();
        assertThat(read.group(1)).isEqualTo("900");
        assertThat(read.group(2)).isEqualTo("800");
    }

    @Test
    void aNextRunCountsItsTimeFromItsOwnStart() {
        GrowingHeap heap = new GrowingHeap();
        long[] now = {0};
        MemoryLimit limit = new MemoryLimit(new MemoryGuard(heap, MemoryLimit.FRACTION), () -> now[0]);
        heap.live = 100 * MB;
        now[0] = TimeUnit.MINUTES.toNanos(30);
        limit.progress(0.99);

        // the second run of a sweep starts at minute 30 and is stopped 42 s later, at 10%
        limit.next();
        heap.live = 900 * MB;
        now[0] = TimeUnit.MINUTES.toNanos(30) + TimeUnit.SECONDS.toNanos(42);
        limit.progress(0.1);

        assertThat(limit.message()).contains("interrompida em 10% da simulação, depois de 42 s de execução");
        assertThat(limit.manifestError()).contains("stopped at 10% of the simulation, after 42 s");
    }

    @Test
    void durationsReadAsAClock() {
        assertThat(MemoryLimit.duration(TimeUnit.MILLISECONDS.toNanos(400), true)).isEqualTo("menos de 1 s");
        assertThat(MemoryLimit.duration(TimeUnit.MILLISECONDS.toNanos(400), false)).isEqualTo("less than 1 s");
        assertThat(MemoryLimit.duration(TimeUnit.SECONDS.toNanos(42), true)).isEqualTo("42 s");
        assertThat(MemoryLimit.duration(TimeUnit.SECONDS.toNanos(483), false)).isEqualTo("8 min 3 s");
        assertThat(MemoryLimit.duration(TimeUnit.SECONDS.toNanos(6330), true)).isEqualTo("1 h 45 min");
    }

    @Test
    void theSuggestedHeapLeavesTheRunItsFraction() {
        // the 30 s force task of the test campaign: 6.1 GB of live data
        long needed = (long) (6.1 * GB);
        long gigabytes = MemoryLimit.suggestedGigabytes(needed);

        assertThat(gigabytes).isEqualTo(8);
        assertThat(gigabytes * GB * MemoryLimit.FRACTION).isGreaterThanOrEqualTo(needed);
        assertThat(MemoryLimit.suggestedGigabytes(10 * MB)).as("never below 1 GB").isEqualTo(1);
    }

    @Test
    void aRunThatDoesNotFitStopsWithAMessageAndAFailedManifest() throws Exception {
        Path out = tmp.resolve("out");
        RunCommand cmd = new RunCommand();
        cmd.scenarioFile = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        cmd.out = out;
        cmd.threads = 1;
        cmd.cancellation = Cancellation.onShutdown();
        cmd.memory = new MemoryLimit(new MemoryGuard(new FullHeap(), MemoryLimit.FRACTION));

        PrintStream err = System.err;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        int exit;
        try {
            System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
            exit = cmd.call();
        } finally {
            System.setErr(err);
        }

        assertThat(exit).isEqualTo(MemoryLimit.EXIT_CODE);
        String said = captured.toString(StandardCharsets.UTF_8);
        assertThat(said).contains("memória insuficiente").contains("95 MB").contains("-Xmx")
                .doesNotContain("no começo");
        String manifest = Files.readString(out.resolve("manifest.json"));
        assertThat(manifest).contains("FAILED").contains(MemoryGuard.PREFIX);
        // the terminal and the manifest give the same fraction
        Matcher toldHere = Pattern.compile("interrompida em (\\d+)% da simulação, depois de ").matcher(said);
        Matcher recorded = Pattern.compile("stopped at (\\d+)% of the simulation, after ").matcher(manifest);
        assertThat(toldHere.find()).as(said).isTrue();
        assertThat(recorded.find()).as(manifest).isTrue();
        assertThat(recorded.group(1)).isEqualTo(toldHere.group(1));
        try (var files = Files.list(out.resolve("results"))) {
            assertThat(files).as("a stopped run writes no results").isEmpty();
        }
    }

    @Test
    void aRunThatFitsIsNotTouched() throws Exception {
        Path out = tmp.resolve("fits");
        RunCommand cmd = new RunCommand();
        cmd.scenarioFile = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
        cmd.out = out;
        cmd.threads = 1;
        cmd.durationMs = 40.0;
        cmd.cancellation = Cancellation.onShutdown();
        cmd.memory = MemoryLimit.ofJvm();

        assertThat(cmd.call()).isZero();
        assertThat(Files.readString(out.resolve("manifest.json"))).contains("DONE");
    }
}
