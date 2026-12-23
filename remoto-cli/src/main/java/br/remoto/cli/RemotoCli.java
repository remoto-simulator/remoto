package br.remoto.cli;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.legacy.LegacyEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.scenario.FormerScenarios;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.ScopeType;

import java.io.BufferedOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * ReMoto without a server: it runs the same JSON scenarios of the site, for scripts, a cluster or HPC.
 * It replaces the 30 or so {@code main()} scripts copied in br.remoto.teste of the legacy code.
 */
@Command(name = "remoto",
        // -h/--help and -V/--version on every subcommand too: "remoto sweep --help" began with
        // "Unknown option" and exited with 2 (issue #73, G30)
        scope = ScopeType.INHERIT,
        mixinStandardHelpOptions = true,
        versionProvider = RemotoCli.Version.class,
        description = "Runs ReMoto scenarios without a server (the same JSON as on the site).",
        subcommands = {RunCommand.class, SweepCommand.class, ConvergeCommand.class,
                ValidateCommand.class, ExportLegacyCommand.class, EmgNoiseCommand.class,
                ThresholdTrackingCommand.class})
public final class RemotoCli implements Runnable {

    /**
     * The exit code of a simulation that reached a state where the model has no value (issue #198):
     * neither the input nor the program is wrong, and a script can go on with the next scenario.
     */
    static final int MODEL_STOPPED = 4;

    public static void main(String[] args) {
        Charset outCharset = charset(System.getProperty("stdout.encoding"), System.getProperty("native.encoding"));
        Charset errCharset = charset(System.getProperty("stderr.encoding"), System.getProperty("native.encoding"));
        System.setOut(new PrintStream(new BufferedOutputStream(new FileOutputStream(FileDescriptor.out)), true, outCharset));
        System.setErr(new PrintStream(new BufferedOutputStream(new FileOutputStream(FileDescriptor.err)), true, errCharset));
        // the point as the decimal mark on a system in any language: the texts are in English, and the
        // files and the options have it already (issue #181)
        Locale.setDefault(Locale.Category.FORMAT, Locale.ROOT);
        CommandLine cli = commandLine();
        cli.setOut(new PrintWriter(new OutputStreamWriter(System.out, outCharset), true));
        cli.setErr(new PrintWriter(new OutputStreamWriter(System.err, errCharset), true));
        System.exit(cli.execute(args));
    }

    /**
     * The command line with the handling of an unexpected error: one line on stderr and exit code 1,
     * instead of the Java stack trace (issue #73, G23). Invalid input is answered by the commands
     * themselves, with exit code 2.
     */
    static CommandLine commandLine() {
        CommandLine cli = new CommandLine(new RemotoCli());
        cli.setExecutionExceptionHandler((e, cmd, parsed) -> {
            cmd.getErr().println("unexpected error: " + e);
            cmd.getErr().flush();
            return 1;
        });
        return cli;
    }

    /**
     * The encoding of a standard stream. On Windows, outside a console (a pipe, a file, Git Bash,
     * pyremoto), Java wrote in the ANSI code page and the accents arrived as '?' (issue #73, G24): there
     * the stream is UTF-8. A stream that is a Windows console has its own code page, different from
     * the native encoding, and keeps it, since it is what the console shows.
     */
    static Charset charset(String streamEncoding, String nativeEncoding) {
        if (streamEncoding != null && !streamEncoding.equalsIgnoreCase(nativeEncoding)) {
            try {
                return Charset.forName(streamEncoding);
            } catch (RuntimeException e) {
                // an encoding this JVM does not know: UTF-8
            }
        }
        return StandardCharsets.UTF_8;
    }

    /**
     * The scenario of a file, or null after saying on stderr why it cannot be read: a missing file
     * or a broken JSON gave a Java stack trace and exit code 1 (issue #73, G23); the caller exits
     * with 2, as for any invalid input.
     */
    static Scenario readScenario(Path file) {
        String former = former(file);
        if (former != null) {
            System.err.println("error: " + former);
            return null;
        }
        try {
            return new JsonCodec().read(file, Scenario.class);
        } catch (RuntimeException e) {
            System.err.println("error: could not read " + file + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * What to say of a file that is not there and has the name of a public scenario that left
     * (issue #195) or was renamed (issue #193): what to use now and the last release that has it. Null for any other file.
     */
    static String former(Path file) {
        return FormerScenarios.missing(file).map(f -> "the scenario " + f.id() + " (" + f.code() + ") " + (f.renamed()
                ? "is now called " + f.use() + ". The last release with the old name is "
                : "was withdrawn. Use " + f.use() + " instead. The last release that has it is ")
                + f.lastRelease() + ".").orElse(null);
    }

    /** The same engines as the site. */
    static Engines engines() {
        return engines(null);
    }

    /** @param threads the threads of the engine; null = the cores of the CPU */
    static Engines engines(Integer threads) {
        LegacyEngine legacy = threads == null ? new LegacyEngine() : new LegacyEngine(threads);
        return new Engines(List.of(legacy));
    }

    @Override
    public void run() {
        CommandLine.usage(this, System.out);
    }

    /**
     * What {@code remoto --version} prints: the software version, read from the manifest of the
     * jar, and the engine version, which is what decides whether two results can be compared.
     *
     * <p>The software version used to be written here by hand, and stayed at the release it was
     * typed for while the build moved on. The manifest is written by Maven from the pom, so it
     * cannot disagree with the build. Run from compiled classes instead of a jar, as in tests or an
     * IDE, there is no manifest, and the version says so rather than guessing.
     */
    static final class Version implements CommandLine.IVersionProvider {

        static final String UNKNOWN = "unknown (not running from a packaged jar)";

        @Override
        public String[] getVersion() {
            return lines(RemotoCli.class.getPackage().getImplementationVersion());
        }

        static String[] lines(String implementationVersion) {
            String software = implementationVersion == null || implementationVersion.isBlank()
                    ? UNKNOWN : implementationVersion;
            return new String[]{"ReMoto " + software, "Engine " + LegacyEngine.VERSION};
        }
    }
}
