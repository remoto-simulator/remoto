package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The figure of the editor fades what a scenario leaves out (request of 03/12/2026), by the rules
 * the engine follows when it builds the model. Checked on public scenarios that differ in each rule:
 * a failure names the scenario and the element faded, or lit, by mistake.
 */
class ModelPresenceTest {

    private static final Path SCENARIOS = Path.of("..", "scenarios");

    private static Set<String> absent(String id) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIOS.resolve(id + ".json")), Scenario.class);
        return ModelPresence.absent(s);
    }

    /** The conditioned H reflex: the soleus, the Ia afferents, the Ia interneurons and the nerve. */
    @Test
    void theConditionedHReflexLeavesOutWhatItDoesNotUse() throws Exception {
        assertThat(absent("ia880-h-reflex-conditioning"))
                .as("only the soleus, Ia, the Ia interneurons and the stimulation of the nerve")
                .containsExactlyInAnyOrder("MG", "LG", "TA", "RC", "IbIn", "gII", "II", "Ib", "golgi",
                        "DT", "injected");
    }

    /** The complete model has everything on but an injected current. */
    @Test
    void theCompleteModelHasEverythingButACurrent() throws Exception {
        assertThat(absent("modelo-completo")).containsExactly("injected");
    }

    /** A current whose amplitude is in its signal (a ramp, IMAX 0) is a current. */
    @Test
    void aRampOfCurrentCountsAndNoNerveIsStimulated() throws Exception {
        assertThat(absent("demo-2-ramp-mg")).doesNotContain("injected", "MG", "MN")
                .contains("stim", "SOL", "spindle", "DT");
    }

    /** One nerve with a peak is enough, even when the other is active with a peak of zero. */
    @Test
    void aNerveWithAPeakIsAStimulation() throws Exception {
        assertThat(absent("remoto-18-neuroscience-meeting-2012")).doesNotContain("stim");
    }

    /** A current on the Renshaw cells, with no motoneuron at all. */
    @Test
    void renshawCellsAloneWithTheirCurrent() throws Exception {
        assertThat(absent("projectfr-renshaw-injected-current")).doesNotContain("RC", "IN", "injected")
                .contains("MN", "SOL", "MG", "LG", "TA", "stim");
    }

    private static Set<String> unconnected(String id) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(SCENARIOS.resolve(id + ".json")), Scenario.class);
        return ModelPresence.unconnected(s);
    }

    /**
     * The group II afferents of the position task 26 fire but reach nothing: the group II
     * interneurons, their only targets there, are off (the description of the scenario says so).
     */
    @Test
    void theGroupIIOfThePositionTaskReachNothing() throws Exception {
        assertThat(unconnected("remoto-26-position-task-iia")).containsExactlyInAnyOrder("II", "DT-IN");
    }

    /** The conditioned H reflex has every fiber it has wired: Ia onto the motoneurons and IaIn. */
    @Test
    void theConditionedHReflexIsWired() throws Exception {
        assertThat(unconnected("ia880-h-reflex-conditioning")).isEmpty();
        assertThat(unconnected("modelo-completo")).isEmpty();
    }

    /** A tract alone, with no motoneuron and no interneuron, reaches nothing. */
    @Test
    void aTractAloneReachesNothing() throws Exception {
        assertThat(unconnected("projectfr-neural-tract")).containsExactlyInAnyOrder("DT-MN", "DT-IN");
        assertThat(unconnected("remoto-17-default-soleus-contraction")).containsExactly("DT-IN");
    }

    /** A scenario of another engine, or without tables, keeps the figure all lit. */
    @Test
    void withoutTablesNothingIsFaded() {
        Scenario s = new Scenario("x", "x", "", Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, null, null);
        assertThat(ModelPresence.absent(s)).isEmpty();
    }
}
