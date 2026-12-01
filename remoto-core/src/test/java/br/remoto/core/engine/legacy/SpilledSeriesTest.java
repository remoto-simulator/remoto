package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.util.SpillScope;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A run whose stored series go to a file gives exactly the outputs of a run that keeps them in
 * memory.
 *
 * <p>Memory grew in a straight line with the simulated time: every stored sample stayed in memory
 * until the end, and a 30 s position task needed about 6.5 GB, which no default heap holds
 * (campaign, "memory"). The engine now opens a {@link SpillScope} for each run, and the series
 * write their full blocks to a file in the run's scratch directory. The golden masters run 40 ms,
 * less than one block, so they never read a block back from the file: this test runs 500 ms
 * (10 000 steps, two full blocks per series and many more for the signals of the stored neurons)
 * both ways and compares every output, the result-screen ones included.
 */
class SpilledSeriesTest {

    private static final double DURATION_MS = 500;
    private static LegacyDatabase db;

    @BeforeAll
    static void open() {
        db = LegacyDatabase.open(Path.of(System.getProperty("remoto.legacy.db")));
    }

    @AfterAll
    static void close() {
        db.close();
    }

    @Test
    void theOutputsAreTheSameWithTheSeriesOnDiskOrInMemory(@TempDir Path scratch) throws Exception {
        Scenario scenario = db.exportScenario(17).withDuration(DURATION_MS);

        Recorder inMemory = new Recorder();
        new LegacyEngine(1, false).run(scenario, inMemory);

        long[] spilledBytes = {-1};
        Path[] spilledTo = {null};
        Recorder onDisk = new Recorder() {
            @Override
            public Path scratchDir() {
                return scratch;
            }

            @Override
            public void series(String name, String unit, double[] timeMs, double[] values) {
                // the results are read while the scope of the run is still open. Its file is asked
                // through the scope, not looked up in the directory: on Linux the JDK removes the
                // name of a DELETE_ON_CLOSE file as soon as it is opened (CI failed on that)
                SpillScope scope = SpillScope.current();
                if (scope != null) {
                    spilledBytes[0] = Math.max(spilledBytes[0], scope.bytes());
                    spilledTo[0] = scope.file().getParent();
                }
                super.series(name, unit, timeMs, values);
            }
        };
        new LegacyEngine(1).run(scenario, onDisk);

        assertThat(spilledBytes[0]).as("the series were written to the file of the run").isGreaterThan(0);
        assertThat(spilledTo[0]).as("in the scratch directory the context gave").isEqualTo(scratch);
        assertThat(onDisk.outputs.keySet()).as("the same outputs").isEqualTo(inMemory.outputs.keySet());
        assertThat(onDisk.outputs.keySet())
                .as("including the series this change moves to disk: the force of a stored motor unit")
                .anyMatch(n -> n.startsWith("forca-um-"));
        for (String name : inMemory.outputs.keySet()) {
            assertThat(onDisk.outputs.get(name)).as("output %s, read back from the file", name)
                    .isEqualTo(inMemory.outputs.get(name));
        }
        assertThat(onDisk.sha256()).isEqualTo(inMemory.sha256());
        assertThat(bytesIn(scratch)).as("the file is deleted at the end of the run").isZero();
        try (Stream<Path> left = Files.list(scratch)) {
            assertThat(left).as("nothing is left in the scratch directory").isEmpty();
        }
    }

    private static long bytesIn(Path dir) {
        try (Stream<Path> files = Files.list(dir)) {
            return files.mapToLong(p -> {
                try {
                    return Files.size(p);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }).sum();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
