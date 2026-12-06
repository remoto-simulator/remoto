package br.remoto.cli;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.legacy.LegacyEngine;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.util.List;

/**
 * ReMoto sem servidor: roda os mesmos cenários JSON do site, para scripts, cluster ou HPC.
 * Substitui os ~30 scripts {@code main()} copiados em br.remoto.teste do código legado.
 */
@Command(name = "remoto",
        mixinStandardHelpOptions = true,
        versionProvider = RemotoCli.Version.class,
        description = "Executa cenários do ReMoto sem servidor (mesmo JSON do site).",
        subcommands = {RunCommand.class, SweepCommand.class, ConvergeCommand.class,
                ValidateCommand.class, ExportLegacyCommand.class, EmgNoiseCommand.class})
public final class RemotoCli implements Runnable {

    public static void main(String[] args) {
        System.exit(new CommandLine(new RemotoCli()).execute(args));
    }

    /** Os mesmos motores do site. */
    static Engines engines() {
        return engines(null);
    }

    /** @param threads threads do motor original; null = núcleos da CPU */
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
