package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.OptionalDouble;

import static org.assertj.core.api.Assertions.assertThat;

class LegacyCommandWindowsTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private Scenario scenario(String file) throws IOException {
        return mapper.readValue(Files.readAllBytes(SCENARIOS.resolve(file)), Scenario.class);
    }

    @Test
    void aScenarioDrivenOnlyByTractsHasNoWindow() throws IOException {
        // the descending commands of scenario 17 are all "none": the tracts fire for the whole run
        assertThat(LegacyCommandWindows.lastEnd(scenario("remoto-17-default-soleus-contraction.json"))).isEmpty();
    }

    @Test
    void aDescendingCommandEndsAtItsTfin() throws IOException {
        assertThat(LegacyCommandWindows.lastEnd(scenario("remoto-42-jn-watanabe-and-kohn-2015.json")))
                .isEqualTo(OptionalDouble.of(15000));
    }

    @Test
    void anActiveInjectedCurrentEndsAtItsTfin() throws IOException {
        assertThat(LegacyCommandWindows.lastEnd(scenario("demo-2-ramp-mg.json"))).isEqualTo(OptionalDouble.of(6000));
    }

    @Test
    void anActiveNerveEndsAtItsStop() throws IOException {
        // the conditioning stimulus of the H reflex: 25 ms of stimulation in a 100 ms run
        assertThat(LegacyCommandWindows.lastEnd(scenario("ia880-h-reflex-conditioning.json")))
                .isEqualTo(OptionalDouble.of(25));
    }

    @Test
    void aJointAngleSignalInTheSettingsEndsAtItsTfin() throws IOException {
        assertThat(LegacyCommandWindows.lastEnd(scenario("estiramento-tornozelo.json")))
                .isEqualTo(OptionalDouble.of(1000));
    }

    @Test
    void aScenarioWithoutTheLegacyConfigurationHasNoWindow() throws IOException {
        Scenario s = scenario("remoto-42-jn-watanabe-and-kohn-2015.json");
        Scenario bare = new Scenario(s.id(), s.name(), s.description(), s.schemaVersion(), s.seed(), s.durationMs(),
                s.stepMs(), s.engine(), null);
        assertThat(LegacyCommandWindows.lastEnd(bare)).isEmpty();
    }

    /**
     * Where the timed inputs start: what the convergence tool measures from. In Phase 2 it measured
     * the first second of every scenario, and scenario 42 has no command before 3 s: it compared
     * two empty windows. The expected values are read off the tables of each scenario file.
     */
    @Test
    void theFirstStartIsTheEarliestOfTheTimedInputs() throws IOException {
        assertThat(LegacyCommandWindows.firstStart(scenario("remoto-42-jn-watanabe-and-kohn-2015.json")))
                .as("the AM descending command CM_ext: TINI 3000").isEqualTo(OptionalDouble.of(3000));
        assertThat(LegacyCommandWindows.firstStart(scenario("ia880-h-reflex-conditioning.json")))
                .as("both nerves: START 20").isEqualTo(OptionalDouble.of(20));
        assertThat(LegacyCommandWindows.firstStart(scenario("estiramento-tornozelo.json")))
                .as("the joint-angle signal of the settings: tini 700").isEqualTo(OptionalDouble.of(700));
        assertThat(LegacyCommandWindows.firstStart(scenario("demo-2-ramp-mg.json")))
                .as("the injected ramp: TINI 0").isEqualTo(OptionalDouble.of(0));
        assertThat(LegacyCommandWindows.firstStart(scenario("remoto-17-default-soleus-contraction.json")))
                .as("no timed input, no start").isEmpty();
    }
}
