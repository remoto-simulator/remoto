package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.DataLayout;
import br.remoto.storage.JsonCodec;
import br.remoto.storage.UserId;
import br.remoto.storage.UserLocks;
import br.remoto.storage.run.FileRunRepository;
import br.remoto.storage.run.RunManifest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * "My simulations" shows how much time each run simulates, as the card of its scenario does (asked
 * by the user, 01/12/2026: the list showed only the run time). The duration comes from the
 * configuration the run was made with, and the list is asked again every 4 s, so it is read once per
 * configuration and kept by the hash the manifest has of it.
 */
class SimulatedDurationsTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    @TempDir
    Path data;

    /**
     * The duration of the configuration of the run, read once. A failure means the list shows a
     * duration other than the one the run simulated, or reads the configuration again every time.
     */
    @Test
    void theDurationIsTheOneOfTheConfigurationReadOnce() throws IOException {
        DataLayout layout = new DataLayout(data, SCENARIOS);
        FileRunRepository runs = new FileRunRepository(layout, new JsonCodec(), new UserLocks());
        SimulatedDurations durations = new SimulatedDurations(runs);
        UserId owner = UserId.newSession();
        Scenario scenario = scenario("projectfr-h-reflex-m-wave.json");
        RunManifest first = runs.create(owner, scenario, "test");

        assertThat(durations.of(owner, first)).as("the duration of its configuration, in ms")
                .isEqualTo(scenario.durationMs()).isEqualTo(50.0);

        // without its config.json the run still says it: the duration was kept, not read again
        Files.delete(layout.runDir(owner, first.runId()).resolve("config.json"));
        assertThat(durations.of(owner, first)).as("kept after the first read").isEqualTo(50.0);
        RunManifest second = runs.create(owner, scenario, "test");
        Files.delete(layout.runDir(owner, second.runId()).resolve("config.json"));
        assertThat(durations.of(owner, second)).as("another run of the same configuration shares it").isEqualTo(50.0);
    }

    /**
     * A run whose configuration cannot be read has no duration, and the list goes on. A failure means
     * one broken run takes the whole list down, or shows a duration it does not have.
     */
    @Test
    void aRunWhoseConfigurationCannotBeReadHasNone() throws IOException {
        DataLayout layout = new DataLayout(data, SCENARIOS);
        FileRunRepository runs = new FileRunRepository(layout, new JsonCodec(), new UserLocks());
        SimulatedDurations durations = new SimulatedDurations(runs);
        UserId owner = UserId.newSession();

        RunManifest missing = runs.create(owner, scenario("projectfr-node-axons.json"), "test");
        Files.delete(layout.runDir(owner, missing.runId()).resolve("config.json"));
        assertThat(durations.of(owner, missing)).as("no config.json").isNull();

        RunManifest broken = runs.create(owner, scenario("projectfr-renshaw-injected-current.json"), "test");
        Files.writeString(layout.runDir(owner, broken.runId()).resolve("config.json"), "{ not json");
        assertThat(durations.of(owner, broken)).as("an unreadable config.json").isNull();
    }

    private static Scenario scenario(String file) {
        return new JsonCodec().read(SCENARIOS.resolve(file), Scenario.class);
    }
}
