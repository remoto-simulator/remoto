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
        Path scenario = Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json");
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

    @Test
    void aConsoleKeepsItsCodePageAndAnythingElseIsUtf8() {
        assertThat(RemotoCli.charset("Cp850", "Cp1252").name()).as("a Windows console").isEqualTo("IBM850");
        assertThat(RemotoCli.charset("Cp1252", "Cp1252")).as("a pipe or a file on Windows").isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset("UTF-8", "UTF-8")).as("Linux, macOS").isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset(null, "Cp1252")).isEqualTo(StandardCharsets.UTF_8);
        assertThat(RemotoCli.charset("no-such-charset", "Cp1252")).isEqualTo(StandardCharsets.UTF_8);
    }

    /**
     * Through a pipe, as pyremoto and Git Bash read it, the accents arrive in UTF-8. On Windows they
     * arrived in cp1252 and were read as '?' (G24); on Linux and macOS this held already.
     */
    @Test
    void throughAPipeTheOutputIsUtf8() throws Exception {
        Path bad = tmp.resolve("ruim.json");
        Files.writeString(bad, "{\"name\":\"\",\"schemaVersion\":1,\"durationMs\":-1,\"stepMs\":0.05}");
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Process p = new ProcessBuilder(java.toString(), "-cp", System.getProperty("java.class.path"),
                RemotoCli.class.getName(), "validate", bad.toString())
                .redirectErrorStream(true).start();
        byte[] out;
        try (InputStream in = p.getInputStream()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            in.transferTo(bytes);
            out = bytes.toByteArray();
        }
        assertThat(p.waitFor()).isEqualTo(2);
        assertThat(new String(out, StandardCharsets.UTF_8)).contains("inválido");
    }
}
