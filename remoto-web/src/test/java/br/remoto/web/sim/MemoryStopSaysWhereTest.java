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

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * When the memory guard stops a run, the page says at which fraction of the simulation and after how
 * long. The projection is redone as the run goes, so a run whose activity grows crosses the limit
 * late: on 2026-12-01 a 12 s ramp of the descending drive, under a heap of 4.5 GB, was stopped at
 * 80%, after 8 minutes, and the page said only how much memory it needed.
 *
 * <p>There is no browser in this build: the test runs the service with a heap of its own, reads the
 * manifest it writes, and applies to it the two regular expressions of {@code showFailure} in
 * {@code app.js}, which it reads from the file. The page itself was checked once in a browser (see
 * the commit that added this test).
 */
class MemoryStopSaysWhereTest {

    private static final long MB = 1024L * 1024;
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @TempDir
    Path data;

    /** A heap of 1000 MB whose live data the engine below chooses at each step. */
    static final class GrowingHeap implements MemoryGuard.Heap {
        private long collections;
        volatile long live;

        @Override
        public long max() {
            return 1000 * MB;
        }

        @Override
        public synchronized long collections() {
            return ++collections;
        }

        @Override
        public long usedAfterLastCollection() {
            return live;
        }

        @Override
        public synchronized long collect() {
            collections++;
            return live;
        }
    }

    /** Steady up to 70%, then the activity grows: 900 MB live at 80%, over the 800 MB allowed. */
    static final class RampEngine implements SimulationEngine {
        final GrowingHeap heap;

        RampEngine(GrowingHeap heap) {
            this.heap = heap;
        }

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
            for (int percent = 0; percent <= 100; percent += 10) {
                heap.live = percent < 80 ? (100 + percent) * MB : 900 * MB;
                context.progress(percent / 100.0);
                context.checkCancelled();
            }
        }
    }

    @Test
    void theManifestAndThePageSayWhereTheRunStopped() throws Exception {
        String error = runStoppedByTheGuard();

        assertThat(error).startsWith(MemoryGuard.PREFIX)
                .endsWith("stopped at 80% of the simulation, after " + MemoryGuard.duration(0));

        String app = Files.readString(RESOURCES.resolve(Path.of("static", "js", "app.js")), StandardCharsets.UTF_8);
        Matcher memory = pageRegex(app, "n").matcher(error);
        Matcher at = pageRegex(app, "at").matcher(error);
        assertThat(memory.find()).as("the page finds the memory in: %s", error).isTrue();
        assertThat(memory.group(1)).isEqualTo("900");
        assertThat(memory.group(2)).isEqualTo("800");
        assertThat(at.find()).as("the page finds where it stopped in: %s", error).isTrue();
        assertThat(at.group(1)).isEqualTo("80");
        assertThat(at.group(2)).as("a run this short took less than a second").isEqualTo("less than 1 s");
        assertThat(app).as("the page translates that one time")
                .contains("at[2] === '" + MemoryGuard.duration(0) + "' ? T('failed.underASecond')");
    }

    @Test
    void bothLanguagesSayTheFractionAndTheTime() throws IOException {
        for (String file : List.of("messages.properties", "messages_pt.properties")) {
            Properties texts = new Properties();
            try (Reader in = Files.newBufferedReader(RESOURCES.resolve(file), StandardCharsets.UTF_8)) {
                texts.load(in);
            }
            assertThat(texts.getProperty("js.failed.memoryAt")).as(file)
                    .contains("{0} MB").contains("{1} MB").contains("{2}%").contains("{3}");
            assertThat(texts.getProperty("js.failed.underASecond")).as(file).contains("1 s");
            assertThat(texts.getProperty("js.failed.memory")).as(file + ": runs stored before the fraction")
                    .contains("{0} MB").contains("{1} MB");
        }
    }

    private String runStoppedByTheGuard() throws Exception {
        FileRunRepository runs = new FileRunRepository(
                new DataLayout(data, Path.of("..", "scenarios")), new JsonCodec(), new UserLocks());
        GrowingHeap heap = new GrowingHeap();
        RemotoProperties props = new RemotoProperties(data.toString(), "../scenarios", "../docs", "",
                List.of("en"),
                new RemotoProperties.Simulation(1, 2, 20, 20, 200, 1, 0),
                new RemotoProperties.Retention(30, 30),
                new RemotoProperties.Storage(DataSize.ofBytes(0), DataSize.ofBytes(0)),
                new RemotoProperties.Limits(0),
                new RemotoProperties.Python("", java.time.Duration.ofMinutes(10)));
        SimulationService service = new SimulationService(runs, new Engines(List.of(new RampEngine(heap))),
                new ProgressHub(), props, new MemoryGuard(heap, 0.8));

        Scenario scenario = new JsonCodec().read(
                Path.of("..", "scenarios", "remoto-17-default-soleus-contraction.json"), Scenario.class);
        UserId owner = UserId.newSession();
        RunManifest submitted = service.submit(owner, null, scenario);
        RunManifest stored = submitted;
        for (int i = 0; i < 600 && !stored.status().isTerminal(); i++) {
            Thread.sleep(50);
            stored = runs.find(owner, submitted.runId()).orElseThrow();
        }
        assertThat(stored.status()).isEqualTo(RunStatus.FAILED);
        return stored.error();
    }

    /** The regular expression of {@code const <name> = /.../.exec(error)} in app.js. */
    private static Pattern pageRegex(String app, String name) {
        Matcher m = Pattern.compile("const " + name + " = /(.+?)/\\.exec\\(error\\);").matcher(app);
        assertThat(m.find()).as("app.js reads the error with const %s = /.../.exec(error)", name).isTrue();
        return Pattern.compile(m.group(1));
    }
}
