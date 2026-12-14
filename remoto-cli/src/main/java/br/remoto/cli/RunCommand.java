package br.remoto.cli;

import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.Hashing;
import br.remoto.storage.Ids;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.StorageFiles;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * {@code remoto run scenario.json -o out/} writes manifest.json, config.json and results/*.csv.gz.
 *
 * <p>One run is one sample, and the help says so (issue #50): repeating a run here would only give
 * N folders, with no measure to summarize, so the repetitions are in {@code sweep --seeds}.
 */
@Command(name = "run", description = {"Roda um cenário e grava os resultados (CSV.gz) com manifesto.",
        "Uma execução é uma amostra: num cenário com entrada aleatória (tratos, aferentes, ruído), outra semente"
                + " dá outro resultado. Para medir a dispersão entre sementes, com a média e o intervalo de"
                + " confiança de cada medida, use remoto sweep --seeds N."})
final class RunCommand implements Callable<Integer> {

    @Parameters(index = "0", description = "arquivo JSON do cenário")
    Path scenarioFile;

    @Option(names = {"-o", "--out"}, description = "diretório de saída (padrão: ./resultados/<id>)")
    Path out;

    @Option(names = "--seed", description = "sobrescreve a seed do cenário")
    Long seed;

    @Option(names = "--duration-ms", description = "sobrescreve a duração simulada (ms)")
    Double durationMs;

    @Option(names = "--threads",
            description = "threads do motor original (padrão: núcleos da CPU; 1 = laço sequencial). "
                    + "O resultado é o mesmo com qualquer valor.")
    Integer threads;

    /**
     * O cancelamento desta execução. Fica visível para o teste poder entregar um já cancelado;
     * em uso normal é criado em {@link #call()} e ligado ao Ctrl+C.
     */
    Cancellation cancellation;

    /** The memory guard; visible so that a test can give it a heap of its own. */
    MemoryLimit memory;

    /** Whether a path is not there or is an empty folder. */
    static boolean empty(Path dir) throws java.io.IOException {
        if (!Files.exists(dir)) {
            return true;
        }
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (var entries = Files.list(dir)) {
            return entries.findAny().isEmpty();
        }
    }

    @Override
    public Integer call() throws Exception {
        JsonCodec json = new JsonCodec();
        Scenario scenario = RemotoCli.readScenario(scenarioFile);
        if (scenario == null) {
            return 2;
        }
        double fileDurationMs = scenario.durationMs();
        if (seed != null) {
            scenario = scenario.withSeed(seed);
        }
        if (durationMs != null) {
            scenario = scenario.withDuration(durationMs);
        }
        List<String> errors = ScenarioValidator.validate(scenario);
        if (!errors.isEmpty()) {
            errors.forEach(e -> System.err.println("erro: " + e));
            return 2;
        }
        if (durationMs != null) {
            DurationCheck.warn(scenario, fileDurationMs);
        }
        // A folder of an earlier run kept its results next to the new ones, and a reader of the
        // folder could not tell them apart (issue #73, G22).
        if (out != null && !empty(out)) {
            System.err.println("erro: a pasta de saída já existe e não está vazia: " + out
                    + " (os arquivos dela se misturariam aos desta simulação; use outra pasta ou apague esta)");
            return 2;
        }

        SimulationEngine engine = RemotoCli.engines(threads).forScenario(scenario);
        String runId = Ids.newId();
        Path dir = out != null ? out : Path.of("resultados", runId);
        Path results = dir.resolve("results");
        Files.createDirectories(results);

        byte[] config = json.toBytes(scenario);
        StorageFiles.writeAtomically(dir.resolve("config.json"), config);
        RunManifest manifest = new RunManifest(runId, "cli", scenario.id(), scenario.name(), Hashing.sha256Hex(config),
                scenario.seed(), engine.version(), RunStatus.RUNNING, Instant.now(), Instant.now(), null, null, false,
                null, null, br.remoto.core.engine.legacy.LegacySettings.subjectSeedOf(scenario));

        ResultSink sink = new CsvGzResultSink(results);
        int[] lastDecile = {-1};
        Cancellation cancel = cancellation != null ? cancellation : Cancellation.onShutdown();
        MemoryLimit limit = memory != null ? memory : MemoryLimit.ofJvm();
        try {
            engine.run(scenario, new RunContext() {
                @Override
                public void progress(double fraction) {
                    limit.progress(fraction);
                    int decile = (int) (fraction * 10);
                    if (decile != lastDecile[0]) {
                        lastDecile[0] = decile;
                        System.err.printf("  %3d%%%n", decile * 10);
                    }
                }

                @Override
                public boolean isCancelled() {
                    // a run that will not fit stops the same way as a Ctrl+C
                    return cancel.cancelled() || limit.exceeded();
                }

                @Override
                public ResultSink results() {
                    return sink;
                }

                @Override
                public Path scratchDir() {
                    // the stored series wait in the run's own directory, on the disk the results go to
                    return dir;
                }
            });
        } catch (SimulationCancelledException cancelled) {
            if (limit.exceeded()) {
                json.writeAtomically(dir.resolve("manifest.json"),
                        manifest.finished(RunStatus.FAILED, Instant.now(), limit.manifestError()));
                System.err.println(limit.message());
                return MemoryLimit.EXIT_CODE;
            }
            json.writeAtomically(dir.resolve("manifest.json"),
                    manifest.finished(RunStatus.CANCELED, Instant.now(), "cancelada"));
            System.err.println("simulação cancelada");
            System.out.println(dir.toAbsolutePath());
            return 130;
        } catch (OutOfMemoryError e) {
            // before the guard had two measurements, building the network for instance
            json.writeAtomically(dir.resolve("manifest.json"),
                    manifest.finished(RunStatus.FAILED, Instant.now(), "memory: ran out of memory"));
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } finally {
            cancel.close();
        }

        json.writeAtomically(dir.resolve("manifest.json"), manifest.finished(RunStatus.DONE, Instant.now(), null));
        System.out.println(dir.toAbsolutePath());
        return 0;
    }
}
