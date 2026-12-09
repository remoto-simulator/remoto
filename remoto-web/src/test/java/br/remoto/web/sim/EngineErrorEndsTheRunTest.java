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
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A run ends whatever the engine throws. On 09/12/2026 a simulation on a local server stayed
 * "running" for good: an IDE rebuilt target/classes under a server started with
 * {@code spring-boot:run}, the engine hit a {@code NoClassDefFoundError}, and the service caught
 * only exceptions and {@code OutOfMemoryError}. The Error killed the worker thread, the manifest
 * kept RUNNING, and the page waited on a progress that would never come.
 */
class EngineErrorEndsTheRunTest {

    @TempDir
    Path data;

    /** Throws an Error in its first run, and runs normally after that. */
    static final class FailsOnceEngine implements SimulationEngine {
        final AtomicInteger calls = new AtomicInteger();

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
            if (calls.getAndIncrement() == 0) {
                throw new NoClassDefFoundError("br/remoto/core/engine/legacy/Gone");
            }
        }
    }

    /**
     * A failure says what the person would see: a run left RUNNING after the engine threw an
     * Error, or a queue that stopped serving because the thread that ran it died.
     */
    @Test
    void anErrorInTheEngineEndsTheRunAsFailedAndTheQueueGoesOn() throws Exception {
        FileRunRepository runs = new FileRunRepository(
                new DataLayout(data, Path.of("..", "scenarios")), new JsonCodec(), new UserLocks());
        FailsOnceEngine engine = new FailsOnceEngine();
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

        RunManifest first = service.submit(owner, null, scenario);
        waitUntilEnded(service, first.runId());
        RunManifest stored = runs.find(owner, first.runId()).orElseThrow();
        assertThat(stored.status())
                .as("a run whose engine threw an Error must end, not stay RUNNING with its page waiting")
                .isEqualTo(RunStatus.FAILED);
        assertThat(stored.error())
                .as("the manifest says it was an internal error, and which one")
                .startsWith(SimulationService.INTERNAL).contains("NoClassDefFoundError");
        assertThat(stored.finishedAt()).as("a failed run has its end time").isNotNull();

        RunManifest second = service.submit(owner, null, scenario);
        waitUntilEnded(service, second.runId());
        assertThat(runs.find(owner, second.runId()).orElseThrow().status())
                .as("the queue goes on serving after an Error: the next run runs")
                .isEqualTo(RunStatus.DONE);
    }

    private static void waitUntilEnded(SimulationService service, String runId) throws InterruptedException {
        for (int i = 0; i < 600 && service.isActive(runId); i++) {
            Thread.sleep(50);
        }
        assertThat(service.isActive(runId)).as("the run is still active after 30 s").isFalse();
    }
}
