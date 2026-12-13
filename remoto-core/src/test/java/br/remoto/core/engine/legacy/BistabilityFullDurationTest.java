package br.remoto.core.engine.legacy;

import br.remoto.core.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the documentation says about the scenario {@code bistability-spasticity}, checked on the
 * whole 8 s of it (issue #46).
 *
 * <p>The scenario is a cyclic command to the soleus pool with the continuous-kinetics membrane:
 * two ramps up and down of 2 s each, and no command from 4 s to the end. Its description, the
 * guide and {@code MODEL-NOTES.md} (section 2.1) make two claims, one for each neuromodulation
 * level:
 * <ul>
 * <li>with {@code gammaCa} = 0.3, as stored, motoneurons are still firing at the trough between
 * the two cycles and keep firing to the end, with no command;</li>
 * <li>with {@code gammaCa} = 0.05, the only change, the pool is recruited at each peak, nobody
 * fires at the trough and nobody fires after the command is withdrawn.</li>
 * </ul>
 *
 * <p>The 40 ms of {@link PublicScenariosTest} hold the configuration and none of this: in that
 * window the ramp has not recruited anybody. The claims here are categorical, so they have no
 * tolerance and do not move when an engine correction changes the counts (811, 326 and 310 units
 * with engine {@code ap1}, seed 17; 811, 325 and 310 with {@code gnp1}); the counts themselves are
 * held by the hash of
 * {@link FullDurationScenariosTest}, as a regression reference and not as a statement that they
 * are right. Each condition is 8 simulated seconds, minutes of machine time, so the test runs only
 * with {@code -Dremoto.full=true}, in the scheduled workflow {@code full-duration.yml}.
 */
@EnabledIfSystemProperty(named = "remoto.full", matches = "true")
class BistabilityFullDurationTest {

    private static final Path SCENARIO = Path.of("..", "scenarios", "bistability-spasticity.json");

    /** The spikes of the soleus motoneurons at the soma. */
    private static final String SPIKES = "disparos-soma-SOL";

    private static final double STORED_LEVEL = 0.3;
    private static final double LOW_LEVEL = 0.05;

    /** Around the first peak of the command, at 1 s. */
    private static final double[] FIRST_PEAK_MS = {900, 1100};
    /** Around the zero of the command between the two cycles, at 2 s. */
    private static final double[] TROUGH_MS = {1950, 2050};
    /** The command ends at 4 s; the scenario at 8 s. */
    private static final double COMMAND_END_MS = 4000;
    private static final double END_MS = 8000;

    @Test
    void withTheStoredLevelMotoneuronsFireAtTheTroughAndKeepFiringWithoutCommand() throws Exception {
        Scenario scenario = scenario();
        assertThat(MiscellaneousTable.value(scenario, "gammaCa"))
                .as("the scenario is documented as stored with gammaCa = 0.3; if the stored level "
                        + "changed, its description, the guide and this test change with it")
                .isEqualTo(STORED_LEVEL);

        DigestRecorder run = run(scenario);

        assertThat(run.unitsFiring(SPIKES, FIRST_PEAK_MS[0], FIRST_PEAK_MS[1]))
                .as("with gammaCa = 0.3 the command has to recruit the pool at its first peak; "
                        + "with nobody firing there the rest of this test says nothing")
                .isPositive();
        assertThat(run.unitsFiring(SPIKES, TROUGH_MS[0], TROUGH_MS[1]))
                .as("with gammaCa = 0.3 motoneurons are still firing at the trough between the two "
                        + "cycles, when the command is zero: the loss of derecruitment the scenario "
                        + "is documented to show. Zero here means the persistent current no longer "
                        + "sustains the discharge")
                .isPositive();
        assertThat(run.unitsFiring(SPIKES, END_MS - 1000, END_MS))
                .as("with gammaCa = 0.3 motoneurons keep firing in the last second, four seconds "
                        + "after the command was withdrawn: the self-sustained discharge. Zero here "
                        + "means the firing dies out without the command")
                .isPositive();
    }

    @Test
    void withTheLowLevelNobodyFiresAtTheTroughNorAfterTheCommand() throws Exception {
        DigestRecorder run = run(MiscellaneousTable.with(scenario(), "gammaCa", LOW_LEVEL));

        assertThat(run.unitsFiring(SPIKES, FIRST_PEAK_MS[0], FIRST_PEAK_MS[1]))
                .as("with gammaCa = 0.05 the command still recruits motoneurons at its first peak; "
                        + "with nobody firing there, silence afterwards would show nothing")
                .isPositive();
        assertThat(run.unitsFiring(SPIKES, TROUGH_MS[0], TROUGH_MS[1]))
                .as("with gammaCa = 0.05 every motoneuron is derecruited at the trough between the "
                        + "two cycles; one firing there means the low level no longer gives the "
                        + "control condition the documentation describes")
                .isZero();
        assertThat(run.unitsFiring(SPIKES, COMMAND_END_MS, END_MS + 1))
                .as("with gammaCa = 0.05 no motoneuron fires after the command is withdrawn, at 4 s; "
                        + "one firing there is discharge without command in the condition that is "
                        + "documented as having none")
                .isZero();
    }

    private static Scenario scenario() throws Exception {
        return JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build()
                .readValue(Files.readAllBytes(SCENARIO), Scenario.class);
    }

    private static DigestRecorder run(Scenario scenario) {
        DigestRecorder run = new DigestRecorder(FullDurationScenariosTest.threads(), null);
        new LegacyEngine(FullDurationScenariosTest.threads()).run(scenario, run);
        return run;
    }
}
