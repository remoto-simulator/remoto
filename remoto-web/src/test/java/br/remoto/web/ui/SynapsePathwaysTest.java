package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pathways drawn on "Synapse - connections" (request of 03/12/2026) follow the rules by which
 * SynapsesFactory makes the synapses. Checked on public scenarios: a failure names the arrow drawn,
 * or left out, by mistake.
 */
class SynapsePathwaysTest {

    private static SynapsePathways.Figure figure(String id) throws Exception {
        Scenario s = new JsonCodec().fromBytes(Files.readAllBytes(Path.of("..", "scenarios", id + ".json")), Scenario.class);
        return SynapsePathways.of(s);
    }

    private static List<String> on(SynapsePathways.Figure f) {
        return f.edges().stream().filter(SynapsePathways.Edge::on).map(e -> e.pre() + " > " + e.post()).toList();
    }

    /**
     * The conditioned H reflex: the Ia of the soleus onto its motoneurons, and the Ia of the
     * tibialis onto the Ia interneurons that inhibit the soleus (the reciprocal inhibition).
     */
    @Test
    void theConditionedHReflexIsTheReciprocalInhibition() throws Exception {
        SynapsePathways.Figure f = figure("ia880-h-reflex-conditioning");
        assertThat(f.nodes()).extracting(SynapsePathways.Node::id)
                .containsExactly("AF Ia SOL", "AF Ia LG", "AF Ia TA", "IN IaIn IN_ext", "MN SOL");
        assertThat(on(f)).containsExactlyInAnyOrder("AF Ia SOL > MN SOL", "AF Ia LG > MN SOL",
                "AF Ia TA > IN IaIn IN_ext", "IN IaIn IN_ext > MN SOL");
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("IN IaIn IN_ext"))
                .extracting(SynapsePathways.Edge::excitatory).containsExactly(false);
    }

    /** The group II afferents of the position task 26 reach nothing: no arrow leaves them. */
    @Test
    void theGroupIIOfThePositionTaskHasNoArrow() throws Exception {
        SynapsePathways.Figure f = figure("remoto-26-position-task-iia");
        assertThat(f.nodes()).extracting(SynapsePathways.Node::id).contains("AF II SOL", "AF II MG", "AF II LG");
        assertThat(f.edges()).noneMatch(e -> e.pre().startsWith("AF II "));
        assertThat(on(f)).contains("TR CM_ext > MN SOL", "AF Ia SOL > MN SOL");
    }

    /**
     * The complete model: the Renshaw loop goes both ways (motoneurons excite, Renshaw cells
     * inhibit), the rows of a tract onto Renshaw cells, which the factory never reads, are not
     * drawn, and a row off between groups that exist is an arrow off.
     */
    @Test
    void theCompleteModelDrawsWhatTheEngineReads() throws Exception {
        SynapsePathways.Figure f = figure("modelo-completo");
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("MN SOL") && e.post().equals("IN RC IN_ext"))
                .singleElement().satisfies(e -> assertThat(e.excitatory()).isTrue());
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("IN RC IN_ext") && e.post().equals("MN SOL"))
                .singleElement().satisfies(e -> assertThat(e.excitatory()).isFalse());
        assertThat(f.edges()).noneMatch(e -> e.pre().startsWith("TR ") && e.post().startsWith("IN RC"));
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("TR RBE_ext") && e.post().equals("MN SOL"))
                .singleElement().satisfies(e -> assertThat(e.on()).as("RBE_ext onto the MNs is inactive").isFalse());
        assertThat(f.edges()).noneMatch(e -> e.pre().startsWith("Noise") || e.post().startsWith("Noise"));
        assertThat(f.anyOff()).isTrue();
    }

    /** A tract alone: its box, and no arrow. */
    @Test
    void aTractAloneHasNoArrow() throws Exception {
        SynapsePathways.Figure f = figure("projectfr-neural-tract");
        assertThat(f.nodes()).extracting(SynapsePathways.Node::id).containsExactly("TR CM_ext");
        assertThat(f.edges()).isEmpty();
    }

    /** A scenario without tables has nothing to draw, and the screen shows no figure. */
    @Test
    void withoutTablesThereIsNoFigure() {
        Scenario s = new Scenario("x", "x", "", Scenario.CURRENT_SCHEMA_VERSION, 1, 100, 0.05, null, null);
        assertThat(SynapsePathways.of(s).empty()).isTrue();
    }
}
