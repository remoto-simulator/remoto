package br.remoto.cli;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The convergence check: it exists so that nobody publishes a number that is sensitive to the step
 * without knowing that it is, so what matters is the verdict and the reason, not the format.
 */
class ConvergeCommandTest {

    private static final Path SCENARIO =
            Path.of("..", "scenarios", "legacy-soleus-contraction.json");

    @Test
    void comparesTheStepsAndGivesAVerdict() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1");

        // 0 = stable, 3 = sensitive: both are answers, and what cannot happen is an error
        assertThat(r.code).isIn(0, 3);
        assertThat(r.out).contains("scenario", "ms simulated", "seed");
        assertThat(r.out).contains("muscle", "force (coarse)", "force (fine)");
        assertThat(r.out).containsAnyOf("STABLE", "SENSITIVE TO THE STEP");
    }

    @Test
    void oneStepAloneLeavesNothingToCompare() throws Exception {
        Result r = run("--refinements", "1");

        assertThat(r.code).isEqualTo(2);
        assertThat(r.err).contains("at least 2");
    }

    /**
     * The noise floor is the difference between the tool saying something true and something false.
     *
     * <p>Refining the step doubles the draws of the stochastic generators and changes the realization,
     * so part of the change between two steps is the draw and not the discretization. Measured on
     * 2026-11-29: in a scenario with a fixed realization the convergence is of order 1.01 and the error
     * at the default step is 0.15%; in the same scenario with Poisson and afferents the first halving
     * gives 1.71% ± 1.20. Without the floor, this tool called the second one "sensitive to the step".
     */
    @Test
    void theNoiseFloorIsInTheReport() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--seeds", "2");

        assertThat(r.out)
                .as("the floor has to come with how many seeds and at which step it was measured")
                .contains("noise floor: 2 seeds at the step");
    }

    @Test
    void withASingleSeedTheCommandSaysThatItDidNotTellTheDrawFromTheStep() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--seeds", "1");

        assertThat(r.out)
                .as("without the noise floor the verdict does not tell the draw from the discretization, and "
                        + "that has to be said when the verdict is of sensitivity")
                .doesNotContain("noise floor:");
        if (r.code == 3) {
            assertThat(r.out).contains("--seeds 1 turned the noise floor off");
        }
    }

    @Test
    void theToleranceIsInTheReport() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1",
                "--tolerance", "0.25");

        assertThat(r.out).contains("0.25%");
    }

    // ----------------------------------------------------------------- the measurement window

    private static final Path H_REFLEX = Path.of("..", "scenarios", "legacy-h-reflex-conditioned.json");
    private static final Path WATANABE = Path.of("..", "scenarios", "legacy-command-20-hz-modulated.json");

    /**
     * The measures are taken in the scenario's own window: from the start of its first timed input
     * to the end of the run. Until December 2026 it was the whole run for every scenario (and, in
     * Phase 2, a fixed first second), so a scenario with a late input was measured over the
     * silence before it. Here both nerves are stimulated from 20 ms in a 100 ms run.
     */
    @Test
    void theWindowStartsWhereTheScenariosFirstInputStarts() throws Exception {
        Result r = runWith(H_REFLEX, "--refinements", "2", "--threads", "1", "--seeds", "1");

        assertThat(r.code).as(r.err).isIn(0, 3);
        assertThat(r.out).as("the report says where it measured, and why there")
                .contains("measurement window: 20 to 100 ms", "the first timed input starts at 20 ms");
    }

    /**
     * Phase 2 measured scenario 42 over its first second, and its descending command starts at
     * 3 s: two empty windows compared, and a verdict about nothing. Now the tool refuses, before
     * simulating, and says what to do.
     */
    @Test
    void aRunThatEndsBeforeTheScenarioStartsIsRefused() throws Exception {
        Result r = runWith(WATANABE, "--duration-ms", "1000", "--refinements", "2", "--threads", "1");

        assertThat(r.code).as("an error of use, not a verdict").isEqualTo(2);
        assertThat(r.err).contains("starts at 3000 ms", "ends at 1000 ms", "nothing to measure");
        assertThat(r.out).as("nothing was simulated").doesNotContain("wall clock");
    }

    @Test
    void aScenarioWithoutTimedInputsIsMeasuredOverTheWholeRun() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1", "--seeds", "1");

        assertThat(r.out).contains("measurement window: 0 to 30 ms", "the whole run");
    }

    @Test
    void theWindowCanBeGivenByHand() throws Exception {
        Result r = run("--duration-ms", "30", "--refinements", "2", "--threads", "1", "--seeds", "1",
                "--window-ms", "10:");

        assertThat(r.out).contains("measurement window: 10 to 30 ms (given in --window-ms)");
    }

    @Test
    void aMalformedWindowIsRefusedWithTheReason() throws Exception {
        assertThat(run("--duration-ms", "30", "--window-ms", "abc").err).contains("START:END");
        assertThat(run("--duration-ms", "30", "--window-ms", "20:10").err).contains("after the start");
        assertThat(run("--duration-ms", "30", "--window-ms", "10:40").err).contains("after the end of the run");
        assertThat(run("--duration-ms", "30", "--window-ms", "10:40").code).isEqualTo(2);
    }

    /** Half open, [from, to): a sample at the end of one window is not counted in the next one too. */
    @Test
    void theWindowIncludesItsStartAndExcludesItsEnd() {
        ConvergeCommand.Window w = new ConvergeCommand.Window(20, 100, "");
        assertThat(w.contains(20)).isTrue();
        assertThat(w.contains(19.95)).isFalse();
        assertThat(w.contains(99.95)).isTrue();
        assertThat(w.contains(100)).isFalse();
    }

    private record Result(int code, String out, String err) {
    }

    private static Result run(String... options) throws Exception {
        return runWith(SCENARIO, options);
    }

    private static Result runWith(Path scenario, String... options) throws Exception {
        String[] args = new String[options.length + 1];
        args[0] = scenario.toString();
        System.arraycopy(options, 0, args, 1, options.length);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        PrintStream formerOut = System.out;
        PrintStream formerErr = System.err;
        int code;
        try {
            System.setOut(new PrintStream(out, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
            code = new CommandLine(new RemotoCli()).execute(withCommand(args));
        } finally {
            System.setOut(formerOut);
            System.setErr(formerErr);
        }
        return new Result(code, out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
    }

    private static String[] withCommand(String[] args) {
        String[] all = new String[args.length + 1];
        all[0] = "converge";
        System.arraycopy(args, 0, all, 1, args.length);
        return all;
    }
}
