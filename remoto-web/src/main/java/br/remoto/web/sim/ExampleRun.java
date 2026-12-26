package br.remoto.web.sim;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.Hashing;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.area.AreaRepository;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.storage.run.RunStatus;
import br.remoto.storage.scenario.PublicScenarioCatalog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

/**
 * A finished run of one public scenario, kept ready, so the first visit can see results at once
 * (Phase 5, "the first 60 seconds": the screen offered only to pick a scenario and wait for it).
 *
 * <p>Why it is computed by the server rather than stored in the repository: a result stored once
 * would have to be redone at every change of the engine, and a stale one would show what the
 * simulator no longer computes. Here the copy is named after the hashes of the engine version and of
 * the scenario, so a new engine or an edited scenario file makes a new one, computed in the
 * background after start-up ({@code remoto.example.warm-up}), and the old ones are removed.
 *
 * <p>The copy is an exported run ({@link RunRepository#exportZip}); a person who asks for it gets it
 * through {@link RunRepository#importZip}, as a run of their own that they can open, export, pin or
 * delete like any other. While there is no copy yet (the first seconds after start-up, or a warm-up
 * that failed), the scenario simply runs, as the "Run" button would.
 */
@Service
public class ExampleRun {

    private static final Logger log = LoggerFactory.getLogger(ExampleRun.class);

    /** The area a warm-up was computing in, so one interrupted by a stop can be removed at the next start. */
    private static final String BUILDING = ".building";

    private final PublicScenarioCatalog catalog;
    private final RunRepository runs;
    private final AreaRepository areas;
    private final Engines engines;
    private final JsonCodec json;
    private final Path dir;
    private final String scenarioId;
    private final boolean warmUp;
    private final AtomicBoolean preparing = new AtomicBoolean();

    ExampleRun(PublicScenarioCatalog catalog, RunRepository runs, AreaRepository areas, Engines engines,
               JsonCodec json, DataLayout layout,
               @Value("${remoto.example.scenario-id:h-reflex-m-wave}") String scenarioId,
               @Value("${remoto.example.warm-up:true}") boolean warmUp) {
        this.catalog = catalog;
        this.runs = runs;
        this.areas = areas;
        this.engines = engines;
        this.json = json;
        this.dir = layout.root().resolve("examples");
        this.scenarioId = scenarioId == null ? "" : scenarioId.trim();
        this.warmUp = warmUp;
    }

    /** The scenario of the example, if one is configured and exists. */
    public Optional<Scenario> scenario() {
        return scenarioId.isEmpty() ? Optional.empty() : catalog.find(scenarioId);
    }

    @EventListener(ApplicationReadyEvent.class)
    void warmUpAfterStart() {
        if (warmUp && scenario().isPresent()) {
            prepareInBackground();
        }
    }

    /** Computes the copy in a thread of its own, unless it exists or is being computed. */
    public void prepareInBackground() {
        if (ready().isEmpty() && preparing.compareAndSet(false, true)) {
            Thread.ofVirtual().name("example-run").start(() -> {
                try {
                    prepare();
                } catch (RuntimeException e) {
                    log.warn("The example run could not be prepared: {}", e.toString());
                } finally {
                    preparing.set(false);
                }
            });
        }
    }

    /**
     * A copy of the example in the area of {@code owner}, as a run of its own; empty if there is
     * no copy yet.
     */
    public Optional<RunManifest> copyTo(UserId owner) {
        Optional<Path> file = ready();
        if (file.isEmpty()) {
            return Optional.empty();
        }
        try (InputStream in = Files.newInputStream(file.get())) {
            return Optional.of(runs.importZip(owner, in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The copy of the example already in the area of {@code owner}, if there is one: brought in from
     * a .zip, finished, of this scenario as it is now and of this engine. "Open an example" opens it
     * again, instead of a new copy, with the same date and time, at every click (issue #72, S14).
     */
    public Optional<RunManifest> copyIn(UserId owner) {
        Optional<Scenario> found = scenario();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Scenario scenario = found.get();
        String engine = engines.forScenario(scenario).version();
        String sha = Hashing.sha256Hex(json.toBytes(scenario));
        return runs.list(owner).stream()
                .filter(m -> m.wasImported() && m.status() == RunStatus.DONE && scenario.id().equals(m.scenarioId())
                        && engine.equals(m.engineVersion()) && sha.equals(m.scenarioSha256()))
                .findFirst();
    }

    /** The copy for the current engine and scenario, if it was computed. */
    Optional<Path> ready() {
        return scenario().map(this::file).filter(Files::isRegularFile);
    }

    /** Computes the copy now, in this thread, if it does not exist. */
    public synchronized Optional<Path> prepare() {
        Optional<Scenario> found = scenario();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Scenario scenario = found.get();
        Path target = file(scenario);
        if (Files.isRegularFile(target)) {
            return Optional.of(target);
        }
        removeInterruptedBuild();
        SimulationEngine engine = engines.forScenario(scenario);
        UserId area = UserId.newSession();
        long start = System.nanoTime();
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(BUILDING), area.value(), StandardCharsets.UTF_8);
            RunManifest m = runs.create(area, scenario, engine.version()).running(Instant.now());
            runs.save(area, m);
            ResultSink sink = new CsvGzResultSink(runs.resultsDir(area, m.runId()));
            engine.run(scenario, new RunContext() {
                @Override
                public void progress(double fraction) {
                }

                @Override
                public boolean isCancelled() {
                    return false;
                }

                @Override
                public ResultSink results() {
                    return sink;
                }

                @Override
                public int threadBudget() {
                    return 1; // in the background, beside the runs people asked for
                }
            });
            runs.save(area, runs.find(area, m.runId()).orElseThrow().finished(RunStatus.DONE, Instant.now(), null));
            Path partial = dir.resolve(target.getFileName() + ".part");
            try (OutputStream out = Files.newOutputStream(partial)) {
                runs.exportZip(area, m.runId(), out);
            }
            Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            removeOtherCopies(target);
            log.info("Example run of {} ready for engine {} in {} ms", scenario.id(), engine.version(),
                    (System.nanoTime() - start) / 1_000_000);
            return Optional.of(target);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            areas.delete(area);
            try {
                Files.deleteIfExists(dir.resolve(BUILDING));
            } catch (IOException e) {
                log.debug("Could not remove {}", dir.resolve(BUILDING), e);
            }
        }
    }

    /**
     * Named after the scenario, the hash of the engine version and that of the scenario: a change of either makes another.
     * The version itself grows with each suffix, and with {@code inj1} the name passed the 255 bytes a file name can have.
     */
    private Path file(Scenario scenario) {
        String engine = Hashing.sha256Hex(engines.forScenario(scenario).version().getBytes(StandardCharsets.UTF_8)).substring(0, 12);
        String hash = Hashing.sha256Hex(json.toBytes(scenario)).substring(0, 12);
        return dir.resolve(scenario.id() + "--" + engine + "--" + hash + ".zip");
    }

    private void removeOtherCopies(Path keep) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.filter(p -> p.getFileName().toString().endsWith(".zip") && !p.equals(keep)).toList()) {
                Files.deleteIfExists(p);
            }
        }
    }

    /** A warm-up stopped halfway (the server was stopped) leaves its area: it goes before the next one. */
    private void removeInterruptedBuild() {
        Path building = dir.resolve(BUILDING);
        if (!Files.isRegularFile(building)) {
            return;
        }
        try {
            areas.delete(new UserId(Files.readString(building, StandardCharsets.UTF_8).trim()));
        } catch (IOException | IllegalArgumentException e) {
            log.debug("Could not remove the area of an interrupted example run", e);
        }
    }
}
