package br.remoto.web.sim;

import br.remoto.storage.UserId;
import br.remoto.storage.run.RunRepository;
import br.remoto.web.config.RemotoProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Export of a run to Neurodata Without Borders, by the Python package of the repository
 * ({@code python/}, {@code pyremoto}) and not by Java: an NWB file is HDF5 with a strict schema,
 * which Java could only write through a native HDF5 library, one per platform, against the single
 * JAR the server is. pynwb writes it and validates it, and {@code pyremoto} is the same code the
 * command line and the tests of the package use, so the file the site gives is the file a script
 * would give.
 *
 * <p>It is optional. {@code remoto.python.command} (REMOTO_PYTHON_COMMAND) names a Python that has
 * {@code pyremoto[nwb]} installed; empty, the default, turns it off. At start the command is tried
 * once: a Python that is not there, or that lacks the packages, also leaves it off, with a line in
 * the log saying why, and the results screen then shows how to do the same on one's own computer.
 *
 * <p>The file is made the first time someone asks for it and kept in the folder of the run, next
 * to its results, so that it counts in the space of the area and goes away with the run. One file
 * is made at a time in the whole server, since a long run can take minutes and hundreds of
 * megabytes; a request that waits for it finds the file made, if it was of the same run.
 */
@Service
public class NwbExport {

    private static final Logger log = LoggerFactory.getLogger(NwbExport.class);
    /** The name of the file in the folder of the run. */
    public static final String FILE = "export.nwb";

    private final RunRepository runs;
    private final List<String> command;
    private final Duration timeout;
    private final boolean available;
    private final Semaphore oneAtATime = new Semaphore(1, true);

    @org.springframework.beans.factory.annotation.Autowired
    public NwbExport(RunRepository runs, RemotoProperties properties) {
        this(runs, split(properties.python().command()), properties.python().timeout());
    }

    /** With the command already split, as the tests give it. */
    NwbExport(RunRepository runs, List<String> command, Duration timeout) {
        this.runs = runs;
        this.command = List.copyOf(command);
        this.timeout = timeout;
        this.available = !this.command.isEmpty() && check();
    }

    /** Whether this server makes NWB files. */
    public boolean available() {
        return available;
    }

    /**
     * The NWB file of a finished run, made now if it does not exist yet.
     *
     * @throws IllegalStateException if the server does not make NWB files
     * @throws IOException           if Python fails or takes longer than the timeout
     */
    public Path file(UserId owner, String runId) throws IOException, InterruptedException {
        if (!available) {
            throw new IllegalStateException("NWB export is off on this server");
        }
        Path runDir = runs.resultsDir(owner, runId).getParent();
        Path target = runDir.resolve(FILE);
        if (Files.isRegularFile(target)) {
            return target;
        }
        oneAtATime.acquire();
        try {
            // a request that waited here may find the file made by the one before it
            if (Files.isRegularFile(target)) {
                return target;
            }
            Path partial = runDir.resolve(FILE + ".part");
            Files.deleteIfExists(partial);
            List<String> argv = new ArrayList<>(command);
            argv.addAll(List.of("-m", "pyremoto", "nwb", runDir.toString(), partial.toString()));
            try {
                run(argv, timeout);
                Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(partial);
            }
            return target;
        } finally {
            oneAtATime.release();
        }
    }

    private boolean check() {
        List<String> argv = new ArrayList<>(command);
        argv.addAll(List.of("-c", "import pyremoto, pynwb; print(pyremoto.__version__, pynwb.__version__)"));
        try {
            String out = run(argv, Duration.ofSeconds(60));
            log.info("NWB export on: {} has pyremoto and pynwb ({})", String.join(" ", command), out.strip());
            return true;
        } catch (IOException e) {
            log.warn("NWB export off: {} — {}", String.join(" ", command), e.getMessage());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Runs a command and returns what it wrote; an exit other than 0, or the timeout, throws. */
    private static String run(List<String> argv, Duration timeout) throws IOException, InterruptedException {
        Path output = Files.createTempFile("remoto-python-", ".txt");
        try {
            Process process = new ProcessBuilder(argv).redirectErrorStream(true)
                    .redirectOutput(output.toFile()).start();
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new IOException("Python did not finish in " + timeout.toSeconds() + " s");
            }
            String text = Files.readString(output, StandardCharsets.UTF_8);
            if (process.exitValue() != 0) {
                throw new IOException("Python exited with " + process.exitValue() + ": " + last(text));
            }
            return text;
        } finally {
            Files.deleteIfExists(output);
        }
    }

    /** The last line Python wrote, which is the error when there is one. */
    private static String last(String text) {
        String[] lines = text.strip().split("\\R");
        return lines.length == 0 ? "" : lines[lines.length - 1];
    }

    /**
     * The command as a list: a path to a file is one word, even with spaces in it
     * ({@code C:\Program Files\Python313\python.exe}); anything else is split at spaces
     * ({@code py -3}).
     */
    static List<String> split(String command) {
        String trimmed = command == null ? "" : command.strip();
        if (trimmed.isEmpty()) {
            return List.of();
        }
        try {
            if (Files.isRegularFile(Path.of(trimmed))) {
                return List.of(trimmed);
            }
        } catch (java.nio.file.InvalidPathException e) {
            // not a path: split it below
        }
        return List.of(trimmed.split("\\s+"));
    }
}
