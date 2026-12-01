package br.remoto.core.simulation.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The stored series go to a file while the run lasts, and come back bit for bit.
 *
 * <p>Memory grew in a straight line with the simulated time because every stored sample stayed
 * in memory until the end: a 30 s position task needed about 6.5 GB (campaign, "memory"). With a
 * {@link SpillScope} open, {@link DoubleSeries} and {@link SignalLog} keep one block in memory and
 * write the others to the file. A value that came back different would change a result without
 * a trace; these tests read back every bit, including NaN payloads, signed zeros and subnormals.
 */
class SpillScopeTest {

    /** Three full blocks and a partial one: the reading crosses blocks on disk and the block in memory. */
    private static final int ROWS = 3 * SampleRows.BLOCK + 17;

    private static double tricky(int i) {
        return switch (i % 7) {
            case 0 -> Double.NaN;
            case 1 -> -0.0;
            case 2 -> Double.MIN_VALUE;
            case 3 -> Double.longBitsToDouble(0x7ff8_0000_dead_beefL); // a NaN with a payload
            case 4 -> -Double.MAX_VALUE;
            default -> Math.sin(i) * 1e-3 + i;
        };
    }

    @Test
    void aSeriesWrittenToTheFileComesBackBitForBit(@TempDir Path dir) {
        try (SpillScope scope = SpillScope.open(dir)) {
            DoubleSeries series = new DoubleSeries("force");
            for (int i = 0; i < ROWS; i++) {
                series.add(i * 0.05, tricky(i));
            }
            assertThat(scope.bytes()).as("the full blocks went to the file, not to memory")
                    .isEqualTo(3L * SampleRows.BLOCK * 2 * Double.BYTES);
            assertThat(series).hasSize(ROWS);
            double[] times = series.times();
            double[] values = series.values();
            for (int i = 0; i < ROWS; i++) {
                assertThat(Double.doubleToRawLongBits(values[i])).as("value %d, read in one array", i)
                        .isEqualTo(Double.doubleToRawLongBits(tricky(i)));
                assertThat(Double.doubleToRawLongBits(series.value(i))).as("value %d, read by index", i)
                        .isEqualTo(Double.doubleToRawLongBits(tricky(i)));
                assertThat(times[i]).as("instant %d", i).isEqualTo(i * 0.05);
                Signal s = series.get(i);
                assertThat(s.getType()).isEqualTo("force");
                assertThat(Double.doubleToRawLongBits(s.getValue())).as("value %d, read as a Signal", i)
                        .isEqualTo(Double.doubleToRawLongBits(tricky(i)));
            }
        }
    }

    @Test
    void aLogOfSeveralObservablesKeepsTheirOrderAndNames(@TempDir Path dir) {
        String[] types = {"Vs", "Vd", "gNa", "gKf", "inj"};
        try (SpillScope scope = SpillScope.open(dir)) {
            SignalLog log = new SignalLog();
            for (int i = 0; i < ROWS; i++) {
                log.add(types[i % types.length], tricky(i), i * 0.05);
            }
            assertThat(log.spills()).isTrue();
            assertThat(scope.bytes()).as("keys and two values per row, for the full blocks")
                    .isEqualTo(3L * SampleRows.BLOCK * (Integer.BYTES + 2 * Double.BYTES));
            int i = 0;
            for (Signal s : log) {
                assertThat(s.getType()).as("row %d", i).isEqualTo(types[i % types.length]);
                assertThat(Double.doubleToRawLongBits(s.getValue())).as("value of row %d", i)
                        .isEqualTo(Double.doubleToRawLongBits(tricky(i)));
                assertThat(s.getTime()).as("instant of row %d", i).isEqualTo(i * 0.05);
                i++;
            }
            assertThat(i).isEqualTo(ROWS);
        }
    }

    /** Without a scope, the model built by hand in a unit test keeps everything in memory, as before. */
    @Test
    void withoutAScopeTheSamplesStayInMemoryAndReadTheSame() {
        SignalLog log = new SignalLog();
        DoubleSeries series = new DoubleSeries();
        for (int i = 0; i < ROWS; i++) {
            log.add("x", tricky(i), i);
            series.add(i, tricky(i));
        }
        assertThat(log.spills()).isFalse();
        for (int i = 0; i < ROWS; i++) {
            assertThat(Double.doubleToRawLongBits(log.get(i).getValue()))
                    .isEqualTo(Double.doubleToRawLongBits(series.value(i)))
                    .isEqualTo(Double.doubleToRawLongBits(tricky(i)));
        }
        log.clear();
        series.clear();
        assertThat(log).isEmpty();
        assertThat(series).isEmpty();
    }

    @Test
    void closingTheScopeDeletesTheFileAndTheSeriesCanNoLongerBeRead(@TempDir Path dir) throws IOException {
        DoubleSeries series;
        try (SpillScope scope = SpillScope.open(dir)) {
            series = new DoubleSeries();
            for (int i = 0; i < ROWS; i++) {
                series.add(i, i);
            }
            // not scope.file().exists(): on Linux the name leaves the directory as soon as it is opened
            assertThat(scope.bytes()).as("the full blocks were written").isPositive();
            assertThat(scope.file().getParent()).isEqualTo(dir);
        }
        try (Stream<Path> left = Files.list(dir)) {
            assertThat(left).as("nothing of the run is left in its directory").isEmpty();
        }
        assertThatThrownBy(() -> series.value(0))
                .as("a series read after its run says so, instead of returning something else")
                .isInstanceOf(IllegalStateException.class);
        assertThat(series.value(ROWS - 1)).as("the block still in memory is still there").isEqualTo(ROWS - 1);
    }

    @Test
    void theScopeIsOnlyForTheThreadThatOpenedItAndOnlyUntilItIsClosed(@TempDir Path dir) throws Exception {
        try (SpillScope scope = SpillScope.open(dir)) {
            boolean[] other = new boolean[1];
            Thread t = new Thread(() -> other[0] = new SignalLog().spills());
            t.start();
            t.join();
            assertThat(other[0]).as("a series created on another thread does not write to this run's file")
                    .isFalse();
            assertThat(new SignalLog().spills()).isTrue();
        }
        assertThat(new SignalLog().spills()).as("after the run, the next series stay in memory").isFalse();
    }
}
