package br.remoto.web.sim;

import br.remoto.storage.UserId;
import br.remoto.storage.run.RunRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The export to NWB without a real Python: the "Python" here is a Java program run from its source,
 * which answers the check of the packages and writes a file where pyremoto would write the NWB.
 * The real conversion is tested by the package itself (python/tests), and against this server by
 * {@code NwbExportPythonTest} when a Python with pyremoto is at hand.
 */
class NwbExportTest {

    private static final String JAVA = ProcessHandle.current().info().command().orElse("java");
    private static final Duration TIMEOUT = Duration.ofMinutes(2);

    @TempDir
    Path dir;

    private RunRepository runs;
    private Path runDir;

    /** One run, of which the export asks only where its results are. */
    @BeforeEach
    void aRun() throws IOException {
        runDir = Files.createDirectories(dir.resolve("runs").resolve("R1"));
        Files.createDirectories(runDir.resolve("results"));
        runs = (RunRepository) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{RunRepository.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("resultsDir") && "R1".equals(args[1])) {
                        return runDir.resolve("results");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void withoutACommandItIsOff() {
        NwbExport export = new NwbExport(runs, List.of(), TIMEOUT);
        assertThat(export.available()).isFalse();
        assertThatThrownBy(() -> export.file(UserId.newSession(), "R1")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aPythonThatIsNotThereLeavesItOff() {
        assertThat(new NwbExport(runs, List.of("no-such-python-for-remoto"), TIMEOUT).available()).isFalse();
    }

    @Test
    void aPythonWithoutThePackagesLeavesItOff() throws IOException {
        assertThat(new NwbExport(runs, fake(false), TIMEOUT).available()).isFalse();
    }

    @Test
    void theFileIsMadeOnceAndKeptWithTheRun() throws Exception {
        NwbExport export = new NwbExport(runs, fake(true), TIMEOUT);
        assertThat(export.available()).isTrue();

        Path file = export.file(UserId.newSession(), "R1");
        assertThat(file).isEqualTo(runDir.resolve(NwbExport.FILE));
        assertThat(Files.readString(file)).isEqualTo("NWB of " + runDir);
        assertThat(export.file(UserId.newSession(), "R1")).isEqualTo(file);
        assertThat(Files.readAllLines(runDir.resolve("calls.txt"))).hasSize(1);
    }

    @Test
    void aFailureSaysWhyAndLeavesNoFile() throws Exception {
        NwbExport export = new NwbExport(runs, fake(true), TIMEOUT);
        Files.writeString(runDir.resolve("fail"), "");

        assertThatThrownBy(() -> export.file(UserId.newSession(), "R1"))
                .isInstanceOf(IOException.class).hasMessageContaining("ValueError: boom");
        assertThat(runDir.resolve(NwbExport.FILE)).doesNotExist();
        assertThat(runDir.resolve(NwbExport.FILE + ".part")).doesNotExist();
    }

    @Test
    void aPathWithSpacesIsOneWord() throws IOException {
        Path python = Files.writeString(Files.createDirectories(dir.resolve("Program Files")).resolve("python.exe"), "");
        assertThat(NwbExport.split(python.toString())).containsExactly(python.toString());
        assertThat(NwbExport.split(" py -3 ")).containsExactly("py", "-3");
        assertThat(NwbExport.split("")).isEmpty();
    }

    /** A "Python" that has the packages or not, as a Java program run from its source. */
    private List<String> fake(boolean installed) throws IOException {
        Path source = dir.resolve(installed ? "Python.java" : "Bare.java");
        Files.writeString(source, """
                import java.nio.file.*;
                public class %s {
                    public static void main(String[] args) throws Exception {
                        if (args[0].equals("-c")) {
                            if (!%s) { System.out.println("ModuleNotFoundError: No module named 'pyremoto'"); System.exit(1); }
                            System.out.println("0.1.0 4.2.0");
                            return;
                        }
                        Path run = Path.of(args[3]);
                        if (Files.exists(run.resolve("fail"))) {
                            System.out.println("Traceback (most recent call last):");
                            System.out.println("ValueError: boom");
                            System.exit(1);
                        }
                        Files.writeString(Path.of(args[4]), "NWB of " + run);
                        Files.writeString(run.resolve("calls.txt"), "nwb\\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    }
                }
                """.formatted(installed ? "Python" : "Bare", installed));
        return List.of(JAVA, source.toString());
    }
}
