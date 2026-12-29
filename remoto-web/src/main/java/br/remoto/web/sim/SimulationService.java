package br.remoto.web.sim;

import br.remoto.core.engine.MemoryGuard;
import br.remoto.core.engine.OutputGroup;
import br.remoto.core.engine.ResultSink;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationCancelledException;
import br.remoto.core.engine.Engines;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.scenario.ScenarioValidator;
import br.remoto.storage.UserId;
import br.remoto.storage.run.CsvGzResultSink;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunRepository;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.config.RemotoProperties;
import br.remoto.web.i18n.Messages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs the simulations of many users at the same time.
 *
 * <ul>
 *   <li>Up to {@code slots} simulations in parallel on the server (default: the CPU cores), each
 *       in a platform thread, because the work is CPU-bound.</li>
 *   <li>A fair queue per session ({@link FairQueue}), with limits on active and queued runs.</li>
 *   <li>With no login, opening another session is easy: there is also a limit per origin
 *       address, adding the sessions up, and a ceiling for the whole queue.</li>
 *   <li>Durable state in the manifest.json of each run; on a restart, runs that were queued or
 *       running are marked as interrupted.</li>
 *   <li>A run ends, whatever the engine throws: a failure is stored in its manifest, and the
 *       thread goes on serving the queue.</li>
 * </ul>
 */
@Service
public class SimulationService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SimulationService.class);

    /**
     * The error a run keeps in its manifest when it fails, in English like the one of the memory
     * guard ({@link MemoryGuard#PREFIX}): the manifest is a file anyone downloads with the run,
     * and the page translates the prefixes it knows (app.js, showFailure). Until 04/12/2026 these
     * two were written in Portuguese.
     */
    static final String INTERNAL = "internal error:";
    static final String RESTARTED = "interrupted: the server was restarted";

    private final RunRepository runs;
    private final Engines engines;
    private final ProgressHub progressHub;
    private final int slots;
    private final int maxActivePerUser;
    private final int maxQueuedPerUser;
    private final int maxPerOrigin;
    private final int maxQueuedTotal;
    private final ExecutorService workers;
    private final MemoryGuard memory;
    private final RemotoProperties.Simulation simulationProps;
    /** Where a run writes its stored series while it lasts (SpillScope): outside the areas and their quota. */
    private final Path scratchDir;

    private final Object lock = new Object();
    private final FairQueue<Job> queue = new FairQueue<>();
    private final Map<UserId, Integer> active = new HashMap<>();
    private final Map<String, Job> jobs = new ConcurrentHashMap<>();
    private int running;

    record Job(UserId owner, String origin, String runId, Scenario scenario, SimulationEngine engine, AtomicBoolean cancelled,
               Set<OutputGroup> leftOut) {
    }

    @org.springframework.beans.factory.annotation.Autowired
    public SimulationService(RunRepository runs, Engines engines, ProgressHub progressHub,
                             RemotoProperties props) {
        this(runs, engines, progressHub, props, MemoryGuard.ofJvm(props.simulation().memoryFraction()));
    }

    SimulationService(RunRepository runs, Engines engines, ProgressHub progressHub,
                      RemotoProperties props, MemoryGuard memory) {
        this.memory = memory;
        this.runs = runs;
        this.engines = engines;
        this.progressHub = progressHub;
        this.simulationProps = props.simulation();
        this.scratchDir = Path.of(props.dataDir()).resolve("tmp");
        removeLeftoverSeries(scratchDir);
        this.slots = props.simulation().effectiveSlots();
        this.maxActivePerUser = Math.max(1, props.simulation().maxActivePerUser());
        this.maxQueuedPerUser = Math.max(1, props.simulation().maxQueuedPerUser());
        this.maxPerOrigin = props.simulation().maxPerOrigin();
        this.maxQueuedTotal = props.simulation().maxQueuedTotal();
        this.workers = Executors.newFixedThreadPool(slots, Thread.ofPlatform().name("simulacao-", 0).factory());
        recoverInterruptedRuns();
        log.info("Fila de simulações: {} em paralelo; por sessão, até {} ativas e {} na fila; "
                + "por origem, até {} (0 = sem limite); no total, até {} na fila (0 = sem limite)",
                slots, maxActivePerUser, maxQueuedPerUser, maxPerOrigin, maxQueuedTotal);
        if (memory.enabled()) {
            log.info("Vigia de memória: uma simulação é interrompida se for passar de {} MB de heap",
                    memory.limitBytes() / (1024 * 1024));
        } else {
            log.info("Vigia de memória desligado");
        }
    }

    /**
     * @param origin endereço de quem pediu, para o limite por origem; null não conta
     */
    public RunManifest submit(UserId owner, String origin, Scenario scenario) {
        return submit(owner, origin, scenario, Set.of());
    }

    /** @param leftOut the groups of outputs that the run does not save (issue #255); none, for a complete run */
    public RunManifest submit(UserId owner, String origin, Scenario scenario, Set<OutputGroup> leftOut) {
        List<String> errors = ScenarioValidator.validate(scenario);
        if (!errors.isEmpty()) {
            throw new InvalidScenarioException(errors);
        }
        SimulationEngine engine = engines.forScenario(scenario);
        synchronized (lock) {
            if (queue.queued(owner) >= maxQueuedPerUser) {
                throw new QuotaExceededException(Messages.msg("quota.queuedPerUser", maxQueuedPerUser));
            }
            if (maxPerOrigin > 0 && origin != null
                    && jobs.values().stream().filter(j -> origin.equals(j.origin())).count() >= maxPerOrigin) {
                throw new QuotaExceededException(Messages.msg("quota.perOrigin", maxPerOrigin));
            }
            if (maxQueuedTotal > 0 && jobs.size() - running >= maxQueuedTotal) {
                throw new QuotaExceededException(Messages.msg("quota.queueFull"));
            }
            RunManifest manifest = runs.create(owner, scenario, engine.version(), null, OutputGroup.keys(leftOut));
            Job job = new Job(owner, origin, manifest.runId(), scenario, engine, new AtomicBoolean(), leftOut);
            jobs.put(job.runId(), job);
            queue.offer(owner, job);
            progressHub.publish(job.runId(), RunStatus.QUEUED, 0);
            dispatch();
            return manifest;
        }
    }

    /**
     * A batch of repetitions (issue #76): the scenario {@code repetitions} times, with the seed of
     * the scenario plus 0, 1, ..., {@code repetitions - 1}, the rule of {@code remoto sweep --seeds};
     * repetition 0 is the scenario as it is. Each repetition is a run of its own, with its seed in
     * its manifest and the id of the batch, and waits in the queue like any other, in turns with
     * the other areas. The batch goes in whole or not at all: the limits of the queue are checked
     * for all its runs before the first one is created.
     *
     * @return the manifests of the runs, in the order of their seeds
     */
    public List<RunManifest> submitBatch(UserId owner, String origin, Scenario scenario, int repetitions) {
        return submitBatch(owner, origin, scenario, repetitions, Set.of());
    }

    /** @param leftOut the groups of outputs that no run of the batch saves (issue #255) */
    public List<RunManifest> submitBatch(UserId owner, String origin, Scenario scenario, int repetitions,
                                         Set<OutputGroup> leftOut) {
        int max = Math.max(1, simulationProps.maxRepetitions());
        if (repetitions < 1 || repetitions > max) {
            throw new IllegalArgumentException(Messages.msg("batch.repetitions", max, repetitions));
        }
        if (scenario.seed() > Long.MAX_VALUE - (repetitions - 1)) {
            throw new IllegalArgumentException(Messages.msg("batch.seedOverflow", repetitions));
        }
        List<String> errors = ScenarioValidator.validate(scenario);
        if (!errors.isEmpty()) {
            throw new InvalidScenarioException(errors);
        }
        SimulationEngine engine = engines.forScenario(scenario);
        synchronized (lock) {
            if (queue.queued(owner) + repetitions > maxQueuedPerUser) {
                throw new QuotaExceededException(Messages.msg("quota.batchQueuedPerUser", maxQueuedPerUser,
                        queue.queued(owner), repetitions));
            }
            if (maxPerOrigin > 0 && origin != null
                    && jobs.values().stream().filter(j -> origin.equals(j.origin())).count() + repetitions
                    > maxPerOrigin) {
                throw new QuotaExceededException(Messages.msg("quota.perOrigin", maxPerOrigin));
            }
            if (maxQueuedTotal > 0 && jobs.size() - running + repetitions > maxQueuedTotal) {
                throw new QuotaExceededException(Messages.msg("quota.queueFull"));
            }
            String batchId = br.remoto.storage.Ids.newId();
            List<Job> created = new java.util.ArrayList<>();
            List<RunManifest> manifests = new java.util.ArrayList<>();
            try {
                for (int r = 0; r < repetitions; r++) {
                    Scenario seeded = r == 0 ? scenario : scenario.withSeed(scenario.seed() + r);
                    RunManifest manifest = runs.create(owner, seeded, engine.version(), batchId,
                            OutputGroup.keys(leftOut));
                    Job job = new Job(owner, origin, manifest.runId(), seeded, engine, new AtomicBoolean(), leftOut);
                    jobs.put(job.runId(), job);
                    queue.offer(owner, job);
                    created.add(job);
                    manifests.add(manifest);
                    progressHub.publish(job.runId(), RunStatus.QUEUED, 0);
                }
            } catch (RuntimeException e) {
                // the area ran out of room part way: none of the batch stays, not half of it
                for (Job job : created) {
                    queue.remove(owner, j -> j.runId().equals(job.runId()));
                    jobs.remove(job.runId());
                    runs.delete(owner, job.runId());
                }
                throw e;
            }
            dispatch();
            return manifests;
        }
    }

    /** The most runs a batch of repetitions may ask for on this server. */
    public int maxRepetitions() {
        return Math.max(1, simulationProps.maxRepetitions());
    }

    /** @return false se a execução não está ativa (já terminou) ou não é do usuário */
    public boolean cancel(UserId owner, String runId) {
        Job job = jobs.get(runId);
        if (job == null || !job.owner().equals(owner)) {
            return false;
        }
        job.cancelled().set(true);
        boolean wasQueued;
        synchronized (lock) {
            wasQueued = queue.remove(owner, j -> j.runId().equals(runId));
        }
        if (wasQueued) {
            jobs.remove(runId);
            finish(job, RunStatus.CANCELED, null);
        }
        return true;
    }

    public void cancelAll(UserId owner) {
        jobs.values().stream()
                .filter(j -> j.owner().equals(owner))
                .map(Job::runId)
                .toList()
                .forEach(runId -> cancel(owner, runId));
    }

    public boolean isActive(String runId) {
        return jobs.containsKey(runId);
    }

    /**
     * Where a queued run stands: how many runs of the same area wait before it, how many wait in
     * all, and how many of the server's slots are busy. The queue is shared in turns between areas
     * ({@link FairQueue}), so a position in one global line would not be true; these three numbers
     * are. Empty when the run is not waiting.
     */
    public record QueuePlace(int ownAhead, int waiting, int running, int slots) {
    }

    public Optional<QueuePlace> queuePlace(UserId owner, String runId) {
        synchronized (lock) {
            int ahead = queue.positionOf(owner, j -> j.runId().equals(runId));
            return ahead < 0 ? Optional.empty() : Optional.of(new QueuePlace(ahead, queue.size(), running, slots));
        }
    }

    public Optional<Double> liveProgress(String runId) {
        return progressHub.current(runId).map(ProgressHub.Progress::fraction);
    }

    /** Chamado com {@code lock}: ocupa as vagas livres com o próximo job de cada usuário. */
    private void dispatch() {
        while (running < slots) {
            Optional<FairQueue.Entry<Job>> next = queue.poll(u -> active.getOrDefault(u, 0), maxActivePerUser);
            if (next.isEmpty()) {
                return;
            }
            Job job = next.get().job();
            running++;
            active.merge(job.owner(), 1, Integer::sum);
            workers.execute(() -> execute(job));
        }
    }

    private void execute(Job job) {
        try {
            runJob(job);
        } catch (RuntimeException e) {
            log.error("Erro inesperado na execução {}", job.runId(), e);
            fail(job, INTERNAL + " " + e.getMessage());
        } catch (OutOfMemoryError e) {
            // O vigia de memória para a simulação antes disto; se mesmo assim faltar memória (na
            // montagem da rede, por exemplo, antes do primeiro aviso de progresso), a execução
            // termina como falha e a thread continua servindo a fila. O que a simulação ocupava
            // já não tem referência aqui, e a próxima coleta devolve.
            log.error("Faltou memória na execução {}", job.runId());
            fail(job, MemoryGuard.PREFIX + " the server ran out of memory");
        } catch (Error e) {
            // Any other Error killed the worker thread and left the run RUNNING for good, with its
            // page waiting on a progress that would never come (09/12/2026: a NoClassDefFoundError
            // after an IDE rebuilt target/classes under a server started with spring-boot:run). It
            // ends as a failure, like an unexpected exception, and the thread goes on serving.
            log.error("Run {} stopped by an error", job.runId(), e);
            fail(job, INTERNAL + " " + e);
        } finally {
            jobs.remove(job.runId());
            synchronized (lock) {
                running--;
                active.computeIfPresent(job.owner(), (u, n) -> n > 1 ? n - 1 : null);
                dispatch();
            }
        }
    }

    /** Não deixa a execução presa em QUEUED/RUNNING. */
    private void fail(Job job, String error) {
        try {
            finish(job, RunStatus.FAILED, error);
        } catch (RuntimeException | OutOfMemoryError again) {
            log.error("Não foi possível marcar a execução {} como FAILED", job.runId(), again);
        }
    }

    private void runJob(Job job) {
        if (job.cancelled().get()) {
            finish(job, RunStatus.CANCELED, null);
            return;
        }
        Optional<RunManifest> current = runs.find(job.owner(), job.runId());
        if (current.isEmpty()) {
            return; // apagada antes de começar
        }
        runs.save(job.owner(), current.get().running(Instant.now()));
        progressHub.publish(job.runId(), RunStatus.RUNNING, 0);

        // Quantas threads esta execução leva, decidido agora: sozinha na máquina ela usa tudo;
        // disputando com outras, fica com a sua fatia. 'running' já conta esta, incrementada no
        // dispatch antes de a thread chegar aqui.
        int threadBudget;
        synchronized (lock) {
            threadBudget = simulationProps.threadsFor(running);
        }

        ResultSink sink = new CsvGzResultSink(runs.resultsDir(job.owner(), job.runId()));
        MemoryGuard.Watch watch = memory.watch();
        java.util.concurrent.atomic.AtomicReference<MemoryGuard.Verdict> outOfMemory =
                new java.util.concurrent.atomic.AtomicReference<>();
        // quanto a simulação rodou até o vigia pará-la, para o manifesto dizer onde e quando
        java.util.concurrent.atomic.AtomicLong stoppedAfter = new java.util.concurrent.atomic.AtomicLong();
        long start = System.nanoTime();
        RunContext context = new RunContext() {
            @Override
            public void progress(double fraction) {
                progressHub.publish(job.runId(), RunStatus.RUNNING, fraction);
                if (outOfMemory.get() == null) {
                    boolean alone;
                    synchronized (lock) {
                        alone = running <= 1;
                    }
                    MemoryGuard.Verdict verdict = watch.check(fraction, alone);
                    if (verdict != null) {
                        stoppedAfter.set(System.nanoTime() - start);
                        outOfMemory.set(verdict);
                    }
                }
            }

            @Override
            public boolean isCancelled() {
                // sem memória para continuar, o motor para pelo mesmo caminho do cancelamento
                return job.cancelled().get() || outOfMemory.get() != null;
            }

            @Override
            public ResultSink results() {
                return sink;
            }

            @Override
            public Set<OutputGroup> leftOut() {
                return job.leftOut();
            }

            @Override
            public int threadBudget() {
                return threadBudget;
            }

            @Override
            public Path scratchDir() {
                return scratchDir;
            }
        };

        try {
            job.engine().run(job.scenario(), context);
            if (job.cancelled().get()) {
                // Cancellation is cooperative: a cancel that arrives after the engine's last
                // isCancelled() check lets run() return normally. The person asked to stop and
                // was told the run is cancelled, so it must not come back as DONE.
                finish(job, RunStatus.CANCELED, null);
                log.info("Run {} cancelled during the engine's last step", job.runId());
                return;
            }
            finish(job, RunStatus.DONE, null);
            log.info("Execução {} concluída em {} ms", job.runId(), (System.nanoTime() - start) / 1_000_000);
        } catch (SimulationCancelledException e) {
            MemoryGuard.Verdict verdict = outOfMemory.get();
            if (verdict != null && !job.cancelled().get()) {
                String error = verdict.message(stoppedAfter.get());
                log.warn("Execução {} interrompida por memória: {}", job.runId(), error);
                finish(job, RunStatus.FAILED, error);
            } else {
                finish(job, RunStatus.CANCELED, null);
            }
        } catch (RuntimeException e) {
            log.warn("Execução {} falhou: {}", job.runId(), e.toString());
            finish(job, RunStatus.FAILED, e.getMessage());
        }
    }

    private void finish(Job job, RunStatus status, String error) {
        // relê o manifesto para não perder alterações feitas durante a execução (ex.: fixar)
        runs.find(job.owner(), job.runId())
                .ifPresent(m -> runs.save(job.owner(), m.finished(status, Instant.now(), error)));
        progressHub.publish(job.runId(), status, status == RunStatus.DONE ? 1 : 0);
    }

    /**
     * The files of stored series that a process killed in the middle of a run left behind (where
     * the system does not delete them by itself): no run is in progress while the service starts.
     */
    private static void removeLeftoverSeries(Path dir) {
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (var files = Files.newDirectoryStream(dir, ".remoto-series-*.tmp")) {
            for (Path f : files) {
                Files.deleteIfExists(f);
                log.info("Removed the stored series of an interrupted run: {}", f);
            }
        } catch (IOException e) {
            log.warn("Could not clean {}: {}", dir, e.toString());
        }
    }

    private void recoverInterruptedRuns() {
        List<RunManifest> interrupted = runs.findAllByStatus(EnumSet.of(RunStatus.QUEUED, RunStatus.RUNNING));
        for (RunManifest m : interrupted) {
            runs.save(new UserId(m.ownerId()),
                    m.finished(RunStatus.FAILED, Instant.now(), RESTARTED));
        }
        if (!interrupted.isEmpty()) {
            log.warn("{} execuções interrompidas pelo reinício foram marcadas como FAILED", interrupted.size());
        }
    }

    @Override
    public void destroy() throws InterruptedException {
        jobs.values().forEach(j -> j.cancelled().set(true));
        workers.shutdown();
        if (!workers.awaitTermination(10, TimeUnit.SECONDS)) {
            workers.shutdownNow();
        }
    }
}
