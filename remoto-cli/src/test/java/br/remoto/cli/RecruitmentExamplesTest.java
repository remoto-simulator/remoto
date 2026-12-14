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

/**
 * The trapezoidal contractions of issue #94 ({@link RecruitmentExamples}): the files of scenarios/
 * are what the generator produces, and each scenario is valid and runs. To write the files after
 * changing the generator: {@code -Dremoto.gerar.cenarios=<scenarios folder>}.
 */
class RecruitmentExamplesTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @Test
    void theFilesAreWhatTheGeneratorProduces() throws Exception {
        String out = System.getProperty("remoto.gerar.cenarios");
        JsonCodec json = new JsonCodec();
        for (ScenarioEdit.Example e : RecruitmentExamples.build(SCENARIOS)) {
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
     * Each scenario is valid (the trapezoid fits its window: a longer window would keep the rate
     * falling below zero) and runs its first 5 ms; the names of the files do not repeat.
     */
    @Test
    void eachIsValidAndRuns() {
        Set<String> files = new HashSet<>();
        for (ScenarioEdit.Example e : RecruitmentExamples.build(SCENARIOS)) {
            assertThat(files.add(e.file())).as(e.file()).isTrue();
            assertThat(ScenarioValidator.validate(e.scenario())).as(e.file()).isEmpty();
            RecruitmentExamples.Pool pool = e.file().contains("-ta-") ? RecruitmentExamples.TIBIALIS_ANTERIOR
                    : RecruitmentExamples.TRICEPS_SURAE;
            assertThat(e.scenario().durationMs()).as(e.file()).isEqualTo(pool.durationMs());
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
        assertThat(files).hasSize(2);
    }
}
