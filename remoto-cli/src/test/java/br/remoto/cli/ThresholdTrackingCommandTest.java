package br.remoto.cli;

import br.remoto.core.model.neuron.AxonNode.Kind;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** {@code remoto threshold-tracking} (issue #128): the options reach the node and the file has the curves. */
class ThresholdTrackingCommandTest {

    @TempDir
    Path tmp;

    private record Run(int exit, String out, String err) {
    }

    private static Run run(String... args) {
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        CommandLine cli = RemotoCli.commandLine();
        cli.setOut(new PrintWriter(out));
        cli.setErr(new PrintWriter(err));
        int exit = cli.execute(args);
        return new Run(exit, out.toString(), err.toString());
    }

    @Test
    void itPrintsTheMeasuresAndWritesTheCurves() {
        Path file = tmp.resolve("t.json");
        Run r = run("threshold-tracking", "--axon", "motor", "--temperature", "34", "-o", file.toString());
        assertThat(r.exit()).as(r.err()).isZero();
        assertThat(r.out()).contains("Axônio motor, 34 °C").contains("strengthDurationTimeConstant")
                .doesNotContain("sensitivo");
        ThresholdTrackingCommand.Report report = new JsonCodec().read(file, ThresholdTrackingCommand.Report.class);
        assertThat(report.engine()).startsWith("remoto-legacy-");
        assertThat(report.axons()).singleElement().satisfies(a -> {
            assertThat(a.kind()).isEqualTo(Kind.MOTOR);
            assertThat(a.celsius()).isEqualTo(34);
            assertThat(a.electrotonus()).hasSize(6);
            assertThat(a.recovery()).hasSize(18);
            assertThat(a.measures()).allSatisfy(m -> assertThat(m.how()).isNotBlank());
        });
    }

    @Test
    void itRefusesAnImpossibleConditionWithOneLine() {
        Run r = run("threshold-tracking", "--axon", "motor", "--conditioning", "0.5");
        assertThat(r.exit()).isEqualTo(2);
        assertThat(r.err()).startsWith("erro:").hasLineCount(1);
        assertThat(run("threshold-tracking", "--axon", "other").exit()).isEqualTo(2);
    }
}
