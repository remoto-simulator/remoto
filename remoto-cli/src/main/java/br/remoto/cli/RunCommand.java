package br.remoto.cli;

import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.model.ModelStoppedException;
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
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.stream.Stream;

/**
 * {@code remoto run scenario.json -o out/} writes manifest.json, config.json and results/*.csv.gz.
 *
 * <p>One run is one sample, and the help says so (issue #50): repeating a run here would only give
 * N folders, with no measure to summarize, so the repetitions are in {@code sweep --seeds}.
 */
@Command(name = "run", description = {"Runs a scenario and writes the results (CSV.gz) with a manifest.",
        "One run is one sample: in a scenario with random input (tracts, afferents, noise), another seed gives"
                + " another result. To measure the spread between seeds, with the mean and the confidence"
                + " interval of each measure, use remoto sweep --seeds N."})
final class RunCommand implements Callable<Integer> {

    @Parameters(index = "0", description = "JSON file of the scenario")
    Path scenarioFile;

    @Option(names = {"-o", "--out"}, description = "output folder (default: ./resultados/<id>)")
    Path out;

    @Option(names = "--seed", description = "replaces the seed of the scenario")
    Long seed;

    @Option(names = "--duration-ms", description = "replaces the simulated duration (ms)")
    Double durationMs;

    @Option(names = "--threads",
            description = "threads of the engine (default: the cores of the CPU; 1 = sequential loop). "
                    + "The result is the same with any value.")
    Integer threads;

    @Option(names = "--without", split = ",", paramLabel = "GROUP", description = "leaves these groups of outputs out of the results, separated by commas: force (the forces, the"
            + " muscle, the tendon, the receptors and the joint), emg, membrane (the potentials, the conductances and the"
            + " injected current of the marked neurons). The spikes and the tables are always saved. Everything is"
            + " computed anyway, so what is saved is the same, byte for byte. It spares disk, in the results and in the"
            + " temporary file of the simulation, and the time of writing")
    List<String> without = List.of();

    /**
     * The cancellation of this run. Visible so that a test can hand over one already cancelled; in
     * normal use it is created in {@link #call()} and tied to Ctrl+C.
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
        Set<OutputGroup> leftOut;
        try {
            leftOut = OutputGroup.parse(without);
        } catch (IllegalArgumentException e) {
            System.err.println("error: --without: " + e.getMessage());
            return 2;
        }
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
            errors.forEach(e -> System.err.println("error: " + e));
            return 2;
        }
        if (durationMs != null) {
            DurationCheck.warn(scenario, fileDurationMs);
        }
        CalciumCheck.warn(Stream.of(scenario));
        // A folder of an earlier run kept its results next to the new ones, and a reader of the
        // folder could not tell them apart (issue #73, G22).
        if (out != null && !empty(out)) {
            System.err.println("error: the output folder already exists and is not empty: " + out
                    + " (its files would mix with those of this simulation; use another folder or delete this one)");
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
                null, null, br.remoto.core.engine.legacy.LegacySettings.subjectSeedOf(scenario),
                OutputGroup.keys(leftOut));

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
                public Set<OutputGroup> leftOut() {
                    return leftOut;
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
                    manifest.finished(RunStatus.CANCELED, Instant.now(), "cancelled"));
            System.err.println("simulation cancelled");
            System.out.println(dir.toAbsolutePath());
            return 130;
        } catch (OutOfMemoryError e) {
            // before the guard had two measurements, building the network for instance
            json.writeAtomically(dir.resolve("manifest.json"),
                    manifest.finished(RunStatus.FAILED, Instant.now(), "memory: ran out of memory"));
            System.err.println(MemoryLimit.outOfMemoryMessage());
            return MemoryLimit.EXIT_CODE;
        } catch (ModelStoppedException e) {
            json.writeAtomically(dir.resolve("manifest.json"),
                    manifest.finished(RunStatus.FAILED, Instant.now(), e.getMessage()));
            System.err.println("the simulation stopped: " + e.getMessage());
            return RemotoCli.MODEL_STOPPED;
        } catch (RuntimeException e) {
            // the entry point says what it was; without this the manifest stayed RUNNING
            json.writeAtomically(dir.resolve("manifest.json"),
                    manifest.finished(RunStatus.FAILED, Instant.now(), "unexpected error: " + e));
            throw e;
        } finally {
            cancel.close();
        }

        json.writeAtomically(dir.resolve("manifest.json"), manifest.finished(RunStatus.DONE, Instant.now(), null));
        System.out.println(dir.toAbsolutePath());
        return 0;
    }
}
