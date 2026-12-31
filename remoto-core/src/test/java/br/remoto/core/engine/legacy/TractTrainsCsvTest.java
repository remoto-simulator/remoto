package br.remoto.core.engine.legacy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The CSV files of spike trains (issue #138) as the editor of the browser reads them. The files and
 * what each must give are those of {@code python/tests/data/tract_trains}, which the tests of
 * pyremoto read through {@code Scenario.set_tract_trains}: the same file gives the same trains, and
 * the same number of axons, in both.
 */
class TractTrainsCsvTest {

    private static final Path FILES = Path.of("..", "python", "tests", "data", "tract_trains");

    @SuppressWarnings("unchecked")
    static Stream<Map<String, Object>> cases() throws IOException {
        Map<String, Object> doc = new JsonCodec().fromBytes(Files.readAllBytes(FILES.resolve("cases.json")), Map.class);
        return ((List<Map<String, Object>>) doc.get("cases")).stream();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void theFilesGiveTheTrainsThatPyremotoGives(Map<String, Object> c) throws IOException {
        Integer axons = c.get("axons") == null ? null : ((Number) c.get("axons")).intValue();
        if (c.containsKey("error")) {
            assertThatThrownBy(() -> read((String) c.get("file"), axons)).isInstanceOf(IllegalArgumentException.class);
            return;
        }
        double[][] trains = read((String) c.get("file"), axons);
        assertThat(trains).isEqualTo(expected(c));
        // the file the editor downloads reads back as the same trains, to the last bit
        assertThat(TractTrainsCsv.read(new StringReader(TractTrainsCsv.write(trains)), trains.length)).isEqualTo(trains);
    }

    @Test
    void aDownloadedFileKeepsTheTrailingAxonsWithoutSpikesWhenTheAxonsAreGiven() throws IOException {
        double[][] trains = {{3.0}, {}, {1.25, 7.5}, {}, {}};
        String csv = TractTrainsCsv.write(trains);
        assertThat(csv).startsWith("axon,time_ms\n0,3.0\n2,1.25\n2,7.5\n");
        assertThat(TractTrainsCsv.read(new StringReader(csv), 5)).isEqualTo(trains);
    }

    @Test
    void aRefusedLineIsNamedByItsNumber() {
        assertThatThrownBy(() -> read("bad-line.csv", null)).hasMessageContaining("2").hasMessageContaining("x,2");
        assertThatThrownBy(() -> read("header-not-first.csv", null)).hasMessageContaining("2");
        // a file of a spreadsheet in Portuguese: semicolons and a decimal comma, which the message names
        assertThatThrownBy(() -> read("semicolon.csv", null)).hasMessageContaining(";");
    }

    @Test
    void aTractTakesAtMostTheCellsOfATypeAndAMillionSpikes() {
        int max = TractTrainsCsv.MAX_AXONS;
        assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader("0,1\n" + max + ",1\n"), null))
                .hasMessageContaining(Integer.toString(max));
        assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader("0,1\n"), max + 1))
                .hasMessageContaining(Integer.toString(max));
        assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader("99999999999999999999999,1\n"), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TractTrainsCsv.read(spikes(TractTrainsCsv.MAX_SPIKES + 1), null))
                .hasMessageContaining(Integer.toString(TractTrainsCsv.MAX_SPIKES));
    }

    /** The user manual says both limits, in the two languages. */
    @Test
    void theManualSaysTheLimits() throws IOException {
        Path manual = Path.of("..", "scripts", "docs-pdf");
        assertThat(Files.readString(manual.resolve(Path.of("en", "07-editor.md")))).contains(String.format(Locale.ENGLISH,
                "a tract takes at most %,d axons and %,d spikes", TractTrainsCsv.MAX_AXONS, TractTrainsCsv.MAX_SPIKES));
        assertThat(Files.readString(manual.resolve(Path.of("pt", "07-editor.md")))).contains(String.format(Locale.GERMAN,
                "um trato recebe no máximo %,d axônios e %,d de disparos", TractTrainsCsv.MAX_AXONS, TractTrainsCsv.MAX_SPIKES));
    }

    @Test
    void theCeilingItselfIsAccepted() throws IOException {
        double[][] trains = TractTrainsCsv.read(spikes(TractTrainsCsv.MAX_SPIKES), null);
        assertThat(trains.length).isEqualTo(TractTrainsCsv.MAX_AXONS);
        assertThat(TractTrainsCsv.spikes(trains)).isEqualTo(TractTrainsCsv.MAX_SPIKES);
    }

    @Test
    void aFileWithoutSpikesIsRefused() {
        // pyremoto gives such a file zero axons, which is a tract switched off: Active says that
        assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader(""), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader("axon,time_ms\n\n"), 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void javaSpellingsOfNumbersThatPythonRefusesAreRefused() {
        for (String time : List.of("1.5f", "2d", "0x1p3", "Infinity1")) {
            assertThatThrownBy(() -> TractTrainsCsv.read(new StringReader("0,1\n0," + time + "\n"), null))
                    .as(time).hasMessageContaining("2");
        }
    }

    @Test
    void theSpikesAfterTheEndOfTheRunAreCounted() {
        double[][] trains = {{0, 500, 1000, 1000.5}, {}, {2000}};
        assertThat(TractTrainsCsv.after(trains, 1000)).isEqualTo(2);
        assertThat(TractTrainsCsv.after(trains, 5000)).isZero();
    }

    private static double[][] read(String file, Integer axons) throws IOException {
        try (Reader in = Files.newBufferedReader(FILES.resolve(file), StandardCharsets.UTF_8)) {
            return TractTrainsCsv.read(in, axons);
        }
    }

    @SuppressWarnings("unchecked")
    private static double[][] expected(Map<String, Object> c) {
        return ((List<List<Number>>) c.get("trains")).stream()
                .map(t -> t.stream().mapToDouble(Number::doubleValue).toArray())
                .toArray(double[][]::new);
    }

    /** A file of {@code n} spikes spread over the most axons a tract may have. */
    private static Reader spikes(int n) {
        StringBuilder csv = new StringBuilder(n * 12);
        for (int i = 0; i < n; i++) {
            csv.append(i % TractTrainsCsv.MAX_AXONS).append(',').append(i).append('\n');
        }
        return new StringReader(csv.toString());
    }
}
