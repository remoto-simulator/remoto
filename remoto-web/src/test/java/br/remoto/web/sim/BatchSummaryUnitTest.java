package br.remoto.web.sim;

import br.remoto.core.protocol.Measure;
import br.remoto.web.results.ResultCatalog;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The unit the batch page gives a measure of an evoked response (issue #120): ms for its latency
 * and its duration, the unit of the series for its amplitude, and that unit times ms for its area.
 */
class BatchSummaryUnitTest {

    @Test
    void theAmplitudeHasTheUnitOfTheSeriesAndTheAreaThatUnitTimesMs() {
        // a run without a catalog: the unit of the basic outputs comes from their names
        ResultCatalog catalog = ResultCatalog.read(Path.of("."), List.of("emg-bruto-SOL", "torque"));
        assertThat(BatchSummary.unitOf(Measure.parse("amp(emg-bruto-SOL,5,28,5)"), catalog)).isEqualTo("mV");
        assertThat(BatchSummary.unitOf(Measure.parse("area(emg-bruto-SOL,5,28,5)"), catalog)).isEqualTo("mV·ms");
        assertThat(BatchSummary.unitOf(Measure.parse("area(torque,10,40,5)"), catalog)).isEqualTo("N·m·ms");
        assertThat(BatchSummary.unitOf(Measure.parse("latency(emg-bruto-SOL,5,28,5)"), catalog)).isEqualTo("ms");
        assertThat(BatchSummary.unitOf(Measure.parse("duration(emg-bruto-SOL,5,28,5)"), catalog)).isEqualTo("ms");
        assertThat(BatchSummary.unitOf(Measure.parse("p2p(emg-bruto-SOL,5,28)"), catalog)).isEqualTo("mV");
        assertThat(BatchSummary.unitOf(Measure.parse("area(emg-bruto-SOL,5,28,5)"), null))
                .as("before any run finished there is no unit to give").isNull();
    }
}
