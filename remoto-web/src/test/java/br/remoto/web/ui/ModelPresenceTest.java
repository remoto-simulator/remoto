package br.remoto.web.ui;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
        assertThat(unconnected("remoto-26-position-task-iia")).containsExactlyInAnyOrder("II", "DT-indirect", "DT-IN");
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
        assertThat(unconnected("projectfr-neural-tract"))
                .containsExactlyInAnyOrder("DT-direct", "DT-indirect", "DT-IN");
        assertThat(unconnected("remoto-17-default-soleus-contraction"))
                .containsExactlyInAnyOrder("DT-indirect", "DT-IN");
    }

    /**
     * The indirect tracts synapse onto the motoneurons as the direct ones do, so the target cannot
     * tell the arrows apart: with only ExcINs_ext (RBE_ext) on, onto the soleus, the direct arrow has
     * nothing and the indirect one is wired (request of 06/12/2026: the direct arrow was drawn
     * as wired with no CM tract on).
     */
    @Test
    void theArrowFollowsTheTractNotItsTarget() throws Exception {
        LegacyConfig config = LegacyJson.toConfig(scenario("remoto-17-default-soleus-contraction").legacy());
        LegacyConfig onlyIndirect = withActive(config, "NEURON_TYPE", "CD_NEURON_TYPE",
                Map.of("CM_ext", 0, "RBE_ext", 1));

        assertThat(ModelPresence.unconnected(onlyIndirect)).containsExactlyInAnyOrder("DT-direct", "DT-IN");
    }

    /**
     * The tracts also synapse onto the interneurons IaIn, IbIn and gII (SynapsesFactory, "DTs over
     * Ins"): the complete model has ExcINs_ext onto the Ia interneurons, and the arrow to the
     * interneurons loses its line when that synapse is turned off (request of 06/12/2026).
     */
    @Test
    void aTractOntoTheInterneuronsHasItsOwnArrow() throws Exception {
        LegacyConfig config = LegacyJson.toConfig(scenario("modelo-completo").legacy());
        assertThat(ModelPresence.unconnected(config)).doesNotContain("DT-IN");

        LegacyConfig without = withActive(config, "CONDUCTANCE_TYPE", "CD_CONDUCTANCE_TYPE",
                Map.of("TR RBE_ext-IN IaIn", 0));
        assertThat(ModelPresence.unconnected(without)).containsExactly("DT-IN");
    }

    /** The configuration with ACTIVE set on the rows of a table whose key column has a given value. */
    private static LegacyConfig withActive(LegacyConfig config, String table, String keyColumn,
                                           Map<String, Integer> active) {
        LegacyConfig.Table t = config.tables().get(table);
        int key = t.columns().indexOf(keyColumn);
        int flag = t.columns().indexOf("ACTIVE");
        List<List<Object>> rows = new ArrayList<>();
        for (List<Object> row : t.rows()) {
            List<Object> r = new ArrayList<>(row);
            Integer value = active.get(String.valueOf(r.get(key)));
            if (value != null) {
                r.set(flag, value);
            }
            rows.add(r);
        }
        Map<String, LegacyConfig.Table> tables = new HashMap<>(config.tables());
        tables.put(table, new LegacyConfig.Table(t.columns(), rows));
        return new LegacyConfig(config.format(), config.idConfiguration(), tables, config.settings());
    }

    /**
     * The sketch of the nerve stimulation: the conditioned H reflex has the Ia path and the M wave
     * on the tibial nerve (soleus), and only the Ia of the tibialis on the peroneal nerve; the ramp
     * of the MG has motoneurons and no Ia on the tibial nerve, and nothing on the peroneal one.
     */
    @Test
    void whatEachNerveReaches() throws Exception {
        assertThat(ModelPresence.nerveReach(scenario("ia880-h-reflex-conditioning")))
                .containsEntry("PTN", Set.of("Ia", "MN")).containsEntry("CPN", Set.of("Ia"));
        assertThat(ModelPresence.nerveReach(scenario("demo-2-ramp-mg")))
                .containsEntry("PTN", Set.of("MN")).containsEntry("CPN", Set.of());
    }

    private static Scenario scenario(String id) throws Exception {
        return new JsonCodec().fromBytes(Files.readAllBytes(SCENARIOS.resolve(id + ".json")), Scenario.class);
    }

    /** A scenario of another engine, or without tables, keeps the figure all lit. */
    @Test
    void withoutTablesNothingIsFaded() {
        Scenario s = new Scenario("x", "x", "", Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, null, null);
        assertThat(ModelPresence.absent(s)).isEmpty();
    }
}
