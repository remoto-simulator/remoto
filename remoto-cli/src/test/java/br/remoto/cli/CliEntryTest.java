package br.remoto.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the command line does before and around the commands (issue #73): a file that cannot be
 * read is invalid input (G23), the help of a subcommand is help (G30), and the output outside a
 * console is UTF-8 (G24).
 */
class CliEntryTest {

    @TempDir
    Path tmp;

    /** A missing file or a broken JSON gave a Java stack trace and exit code 1; it is invalid input, 2. */
    @Test
    void aScenarioThatCannotBeReadIsInvalidInput() throws Exception {
        Path missing = tmp.resolve("missing.json");
        Path broken = tmp.resolve("broken.json");
        Files.writeString(broken, "{\"name\": \"cut in the mid");
        for (Path file : List.of(missing, broken)) {
            assertThat(RemotoCli.commandLine().execute("run", file.toString(), "-o", tmp.resolve("out").toString()))
                    .as("run " + file.getFileName()).isEqualTo(2);
            assertThat(RemotoCli.commandLine().execute("sweep", file.toString(), "--protocol", "hm",
                    "--values", "0,40", "-o", tmp.resolve("sweep").toString()))
                    .as("sweep " + file.getFileName()).isEqualTo(2);
            assertThat(RemotoCli.commandLine().execute("converge", file.toString()))
                    .as("converge " + file.getFileName()).isEqualTo(2);
        }
        assertThat(tmp.resolve("out")).doesNotExist();
    }

    /**
     * A folder with the files of an earlier run mixed them with the new ones (G22): run refuses a
     * folder that is not empty, before running, and takes an empty one.
     */
    @Test
    void runRefusesAFolderThatIsNotEmpty() throws Exception {
        Path scenario = Path.of("..", "scenarios", "legacy-soleus-contraction.json");
        Path used = Files.createDirectories(tmp.resolve("used"));
        Files.writeString(used.resolve("manifest.json"), "{}");
        assertThat(RemotoCli.commandLine().execute("run", scenario.toString(), "-o", used.toString(),
                "--duration-ms", "5")).isEqualTo(2);
        assertThat(used.resolve("results")).doesNotExist();
        assertThat(RunCommand.empty(Files.createDirectories(tmp.resolve("empty")))).isTrue();
        assertThat(RunCommand.empty(tmp.resolve("not-there"))).isTrue();
        assertThat(RunCommand.empty(used)).isFalse();
    }

    /** "remoto sweep --help" began with "Unknown option: '--help'" and exited with 2. */
    @Test
    void theHelpOfEverySubcommandIsHelp() {
        for (String command : List.of("run", "sweep", "converge", "validate", "export-legacy", "emg-noise")) {
            StringWriter out = new StringWriter();
            StringWriter err = new StringWriter();
            CommandLine cli = RemotoCli.commandLine();
            cli.setOut(new PrintWriter(out));
            cli.setErr(new PrintWriter(err));
            cli.setColorScheme(CommandLine.Help.defaultColorScheme(CommandLine.Help.Ansi.OFF));
            assertThat(cli.execute(command, "--help")).as(command + " --help").isZero();
            assertThat(err.toString()).as(command + " --help writes no error").isEmpty();
            assertThat(out.toString()).as(command + " --help prints the usage").contains("Usage: remoto " + command);
        }
    }

    /** The former name of a scenario that was renamed (issue #193) is answered with the new one. */
    @Test
    void theFormerNameOfAScenarioSaysTheNewOne() {
        assertThat(RemotoCli.former(Path.of("..", "scenarios", "aidp-force-task-s1.json")))
                .isEqualTo("the scenario aidp-force-task-s1 (G2) is now called legacy-force-task-demyelinated. The last"
                        + " release with the old name is 4.9.0.");
        assertThat(RemotoCli.former(Path.of("..", "scenarios", "legacy-force-task-demyelinated.json"))).isNull();
    }

    /**
     * A public scenario that left (issue #195): the file is not there, and every command that reads one
     * says what to use instead, and not only that it could not read it. A copy kept from an earlier
     * release is there, and is read.
     */
    @Test
    void theFileOfAScenarioThatLeftSaysWhatToUseInstead() throws Exception {
        String file = Path.of("..", "scenarios", "remoto-16-recruitment-calibrated.json").toString();
        String notice = "the scenario remoto-16-recruitment-calibrated (A32) was withdrawn. Use legacy-recruitment-ramp"
                + " instead. The last release that has it is 4.9.0.";
        for (List<String> command : List.of(List.of("run", file, "-o", tmp.resolve("r").toString()),
                List.of("sweep", file, "--param", "seed", "--values", "1,2", "-o", tmp.resolve("s").toString()),
                List.of("converge", file), List.of("validate", file))) {
            java.io.PrintStream out = System.out;
            java.io.PrintStream err = System.err;
            ByteArrayOutputStream said = new ByteArrayOutputStream();
            int exit;
            try (var stream = new java.io.PrintStream(said, true, StandardCharsets.UTF_8)) {
                System.setOut(stream);
                System.setErr(stream);
                exit = RemotoCli.commandLine().execute(command.toArray(String[]::new));
            } finally {
                System.setOut(out);
                System.setErr(err);
            }
            assertThat(exit).as(command.getFirst()).isEqualTo(2);
            assertThat(said.toString(StandardCharsets.UTF_8)).as(command.getFirst()).contains(notice);
        }
        Path kept = Files.copy(Path.of("..", "scenarios", "legacy-recruitment-ramp.json"),
                tmp.resolve("remoto-16-recruitment-calibrated.json"));
        assertThat(RemotoCli.commandLine().execute("validate", kept.toString())).as("a copy that someone kept").isZero();
    }

    @Test
    void aConsoleKeepsItsCodePageAndAnythingElseIsUtf8() {
        assertThat(RemotoCli.charset("Cp850", "Cp1252").name()).as("a Windows console").isEqualTo("IBM850");
        assertThat(RemotoCli.charset("Cp1252", "Cp1252")).as("a pipe or a file on Windows").isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset("UTF-8", "UTF-8")).as("Linux, macOS").isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset(null, "Cp1252")).isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset("no-such-charset", "Cp1252")).isEqualTo(StandardCharsets.UTF_8);
    }

    /**
     * Through a pipe, as pyremoto and Git Bash read it, what is not ASCII arrives in UTF-8. On Windows
     * it arrived in cp1252 and was read as '?' (G24); on Linux and macOS this held already.
     */
    @Test
    void throughAPipeTheOutputIsUtf8() throws Exception {
        Path bad = tmp.resolve("bad.json");
        Files.writeString(bad, "{\"name\":\"x\",\"schemaVersion\":1,\"seed\":1,\"durationMs\":10,\"stepMs\":0.05,"
                + "\"engine\":\"µ\"}");
        Output r = remoto(List.of(), "validate", bad.toString());
        assertThat(r.code()).isEqualTo(2);
        assertThat(r.text()).contains("invalid").contains("unknown engine \"µ\"");
    }

    /**
     * On a system in Portuguese {@code converge} wrote "0,1 s" in the middle of English text, and the
     * decimal mark of the files and of the options is the point (issue #181).
     */
    @Test
    void onASystemInPortugueseTheDecimalMarkIsThePoint() throws Exception {
        Output r = remoto(List.of("-Duser.language=pt", "-Duser.country=BR"), "converge",
                Path.of("..", "scenarios", "legacy-soleus-contraction.json").toString(), "--duration-ms", "5",
                "--refinements", "2", "--seeds", "1", "--threads", "1");
        assertThat(r.code()).as(r.text()).isIn(0, 3);
        assertThat(r.text()).containsPattern("step 0\\.05 +\\d+\\.\\d s of wall clock").doesNotContainPattern("\\d,\\d");
    }

    private record Output(int code, String text) {
    }

    /** The command line as a program, in a JVM of its own, with what it writes read through a pipe. */
    private static Output remoto(List<String> jvm, String... args) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.addAll(jvm);
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), RemotoCli.class.getName()));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        try (InputStream in = p.getInputStream()) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return new Output(p.waitFor(), text);
        }
    }
}
