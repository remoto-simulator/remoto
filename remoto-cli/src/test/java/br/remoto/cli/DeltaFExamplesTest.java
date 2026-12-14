package br.remoto.cli;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The triangular contraction of issue #96 ({@link DeltaFExamples}): the file of scenarios/ is what
 * the generator produces, the scenario is valid and runs, and its series is a triangle of torque. To write the files after
 * changing the generator: {@code -Dremoto.gerar.cenarios=<scenarios folder>}.
 */
class DeltaFExamplesTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @Test
    void theFilesAreWhatTheGeneratorProduces() throws Exception {
        String out = System.getProperty("remoto.gerar.cenarios");
        JsonCodec json = new JsonCodec();
        for (ScenarioEdit.Example e : DeltaFExamples.build(SCENARIOS)) {
            String generated = new String(json.toBytes(e.scenario()), StandardCharsets.UTF_8);
            if (out != null) {
                Files.writeString(Path.of(out).resolve(e.file()), generated);
                continue;
            }
            Path file = SCENARIOS.resolve(e.file());
            assertThat(file).as(e.file()).exists();
            // Git may have changed the line breaks on Windows
            assertThat(Files.readString(file).replace("\r\n", "\n")).as(e.file())
                    .isEqualTo(generated.replace("\r\n", "\n"));
        }
    }

    /**
     * The scenario is valid and runs its first 5 ms; the series starts and ends at the silent base,
     * its times rise, and it reaches the rate of 20 % at the middle.
     */
    @Test
    void eachIsValidAndRuns() {
        Set<String> files = new HashSet<>();
        for (ScenarioEdit.Example e : DeltaFExamples.build(SCENARIOS)) {
            assertThat(files.add(e.file())).as(e.file()).isTrue();
            assertThat(ScenarioValidator.validate(e.scenario())).as(e.file()).isEmpty();
            assertThat(e.scenario().durationMs()).as(e.file()).isEqualTo(DeltaFExamples.durationMs());
            Scenario shortRun = e.scenario().withDuration(5);
            new LegacyEngine(1).run(shortRun, new RunContext() {
                @Override
                public void progress(double fraction) {
                }

                @Override
                public boolean isCancelled() {
                    return false;
                }

                @Override
                public ResultSink results() {
                    return new ResultSink() {
                        @Override
                        public void series(String name, String unit, double[] timeMs, double[] values) {
                        }

                        @Override
                        public void spikes(String name, int[] units, double[] timeMs) {
                        }
                    };
                }
            });
        }
        assertThat(files).hasSize(1);
        double[] p = DeltaFExamples.series();
        assertThat(p[1]).isEqualTo(62.5);
        assertThat(p[p.length - 1]).isEqualTo(62.5);
        assertThat(p[p.length - 2]).isEqualTo(DeltaFExamples.durationMs());
        for (int i = 2; i < p.length; i += 2) {
            assertThat(p[i]).as("time %d", i / 2).isGreaterThan(p[i - 2]);
        }
        int middle = p.length / 2;
        assertThat(p[middle - 1]).isEqualTo(DeltaFExamples.REST_MS + DeltaFExamples.RAMP_MS);
        assertThat(p[middle]).isEqualTo(141.579);
        // the series is symmetric about the peak
        for (int i = 0; i < p.length / 2; i += 2) {
            assertThat(p[p.length - 2 - i] + p[i]).as("time %d", i / 2).isCloseTo(DeltaFExamples.durationMs(), within(1e-6));
            assertThat(p[p.length - 1 - i]).as("rate %d", i / 2).isEqualTo(p[i + 1]);
        }
    }
}
