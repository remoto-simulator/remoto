package br.remoto.cli;

import br.remoto.core.engine.MemoryGuard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
        assertThat(captured.toString(StandardCharsets.UTF_8))
                .contains("memória insuficiente").contains("95 MB").contains("-Xmx");
        String manifest = Files.readString(out.resolve("manifest.json"));
        assertThat(manifest).contains("FAILED").contains(MemoryGuard.PREFIX);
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
