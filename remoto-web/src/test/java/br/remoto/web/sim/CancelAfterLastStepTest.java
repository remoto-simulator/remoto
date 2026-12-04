package br.remoto.web.sim;

import br.remoto.core.engine.Engines;
import br.remoto.core.engine.MemoryGuard;
import br.remoto.core.engine.RunContext;
import br.remoto.core.engine.SimulationEngine;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.UserLocks;
import br.remoto.storage.run.FileRunRepository;
import br.remoto.storage.run.RunManifest;
import br.remoto.storage.run.RunStatus;
import br.remoto.web.config.RemotoProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Interface risk 16: a cancel that does not cancel.
 *
 * <p>Cancellation is cooperative: the engine checks {@code isCancelled()} only at each progress
 * step. A cancel that arrives after the last check lets {@code run()} return normally, and the
 * service used to record that run as DONE. The person had pressed Cancel, the panel said the run
 * was cancelled, and the list later showed a completed run whose results could be taken as a
 * deliberate, finished experiment.
 */
class CancelAfterLastStepTest {

    @TempDir
    Path data;

    /** Engine that never looks at isCancelled(): it waits until released and returns normally. */
    static final class LateCancelEngine implements SimulationEngine {
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        @Override
        public String id() {
            return "legacy";
        }

        @Override
        public String version() {
            return "test";
        }

        @Override
        public void run(Scenario scenario, RunContext context) {
            started.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * A failure means a run the person cancelled is stored as DONE, i.e. presented as a finished
     * experiment although it was abandoned on purpose.
     */
    @Test
    void runCancelledAfterTheEngineLastCheckEndsAsCanceled() throws Exception {
        FileRunRepository runs = new FileRunRepository(
                new DataLayout(data, Path.of("..", "scenarios")), new JsonCodec(), new UserLocks());
        LateCancelEngine engine = new LateCancelEngine();
        RemotoProperties props = new RemotoProperties(data.toString(), "../scenarios", "../docs", "",
                List.of("en"),
                new RemotoProperties.Simulation(1, 2, 20, 20, 200, 1, 0),
                new RemotoProperties.Retention(30, 30),
                new RemotoProperties.Storage(DataSize.ofBytes(0), DataSize.ofBytes(0)),
                new RemotoProperties.Limits(0),
                new RemotoProperties.Python("", java.time.Duration.ofMinutes(10)));
        SimulationService service = new SimulationService(runs, new Engines(List.of(engine)), new ProgressHub(),
                props, new MemoryGuard(null, 0));

        Scenario scenario = new JsonCodec().read(
                Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"), Scenario.class);
        UserId owner = UserId.newSession();
        RunManifest manifest = service.submit(owner, null, scenario);

        assertTrue(engine.started.await(30, TimeUnit.SECONDS), "the fake engine never started");
        assertTrue(service.cancel(owner, manifest.runId()), "cancel refused a running run");
        engine.release.countDown();
        for (int i = 0; i < 600 && service.isActive(manifest.runId()); i++) {
            Thread.sleep(50);
        }

        RunStatus status = runs.find(owner, manifest.runId()).orElseThrow().status();
        assertEquals(RunStatus.CANCELED, status,
                "a run cancelled while the engine was in its last step was stored as " + status
                        + "; the person asked to stop it and the list must not show it as a finished run");
    }
}
