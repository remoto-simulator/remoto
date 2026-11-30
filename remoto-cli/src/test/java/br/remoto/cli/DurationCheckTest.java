package br.remoto.cli;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class DurationCheckTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @TempDir
    Path tmp;

    private static Scenario scenario(String file) {
        return new JsonCodec().read(SCENARIOS.resolve(file), Scenario.class);
    }

    @Test
    void warnsWhenTheRunOutlastsATaskThatFilledTheFile() {
        // the trap the test campaign fell into: a task that filled the file, run for longer
        Scenario s = scenario("remoto-42-jn-watanabe-and-kohn-2015.json");   // command until 15000 ms, run 15000 ms

        assertThat(DurationCheck.warning(s.withDuration(30000), s.durationMs()))
                .hasValueSatisfying(w -> assertThat(w).contains("30000 ms").contains("15000 ms").contains("TFIN"));
    }

    @Test
    void staysQuietWhileTheRunFitsInTheTask() {
        Scenario s = scenario("remoto-42-jn-watanabe-and-kohn-2015.json");

        assertThat(DurationCheck.warning(s.withDuration(15000), s.durationMs())).isEmpty();
        assertThat(DurationCheck.warning(s.withDuration(500), s.durationMs())).isEmpty();
    }

    @Test
    void staysQuietWhenTheFileAlreadyEndedTheCommandsEarly() {
        // the H reflex stimulates for 25 ms and records for 100: the gap is the author's choice
        Scenario s = scenario("ia880-h-reflex-conditioning.json");

        assertThat(DurationCheck.warning(s.withDuration(1000), s.durationMs())).isEmpty();
    }

    @Test
    void staysQuietWithoutTimeLimitedCommands() {
        Scenario s = scenario("remoto-17-default-soleus-contraction.json");

        assertThat(DurationCheck.warning(s.withDuration(60000), s.durationMs())).isEmpty();
    }

    @Test
    void theRunPrintsTheWarningAndStillCompletes() {
        Scenario s = scenario("projectfr-h-reflex-m-wave.json");   // nerve until 50 ms, run 50 ms
        assertThat(s.durationMs()).isEqualTo(50);
        Path out = tmp.resolve("out");

        PrintStream err = System.err;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        int exit;
        try {
            System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
            exit = new picocli.CommandLine(new RemotoCli()).execute("run", SCENARIOS.resolve("projectfr-h-reflex-m-wave.json")
                    .toString(), "-o", out.toString(), "--duration-ms", "60", "--threads", "1");
        } finally {
            System.setErr(err);
        }

        assertThat(exit).isZero();
        assertThat(captured.toString(StandardCharsets.UTF_8)).contains("aviso:").contains("60 ms").contains("50 ms");
    }
}
