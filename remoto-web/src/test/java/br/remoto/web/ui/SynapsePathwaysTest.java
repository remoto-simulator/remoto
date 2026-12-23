package br.remoto.web.ui;

import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The pathways drawn on "Synapses - connections" (request of 03/12/2026) follow the rules by which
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
        SynapsePathways.Figure f = figure("legacy-h-reflex-conditioned");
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
        SynapsePathways.Figure f = figure("legacy-position-task-ia-ii");
        assertThat(f.nodes()).extracting(SynapsePathways.Node::id).contains("AF II SOL", "AF II MG", "AF II LG");
        assertThat(f.edges()).noneMatch(e -> e.pre().startsWith("AF II "));
        assertThat(on(f)).contains("TR CM_ext > MN SOL", "AF Ia SOL > MN SOL");
    }

    /**
     * The complete model: the Renshaw loop goes both ways (motoneurons excite, Renshaw cells
     * inhibit), the rows of a tract onto Renshaw cells, which the engine builds since 4.4 when they
     * are on (issue #78), are arrows off, as they are off in the scenario, and a row off between
     * groups that exist is an arrow off.
     */
    @Test
    void theCompleteModelDrawsWhatTheEngineReads() throws Exception {
        SynapsePathways.Figure f = figure("legacy-full-model");
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("MN SOL") && e.post().equals("IN RC IN_ext"))
                .singleElement().satisfies(e -> assertThat(e.excitatory()).isTrue());
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("IN RC IN_ext") && e.post().equals("MN SOL"))
                .singleElement().satisfies(e -> assertThat(e.excitatory()).isFalse());
        assertThat(f.edges()).filteredOn(e -> e.pre().startsWith("TR ") && e.post().startsWith("IN RC"))
                .hasSize(6).noneMatch(SynapsePathways.Edge::on);
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("TR RBE_ext") && e.post().equals("MN SOL"))
                .singleElement().satisfies(e -> assertThat(e.on()).as("RBE_ext onto the MNs is inactive").isFalse());
        assertThat(f.edges()).noneMatch(e -> e.pre().startsWith("Noise") || e.post().startsWith("Noise"));
        assertThat(f.anyOff()).isTrue();
    }

    /**
     * The tracts carry the names of the screen of descending commands and of the table below the
     * figure, not the codes of the rows: RBE_ext is "ExcINs ext", and the complete name is the
     * tooltip of the box.
     */
    @Test
    void theTractsHaveTheNamesOfTheDescendingCommands() throws Exception {
        // the complete name is in the language of the request, and a test that ran before on the
        // same thread could leave Portuguese there: the whole suite failed here on 04/12/2026,
        // while the class alone passed
        org.springframework.context.i18n.LocaleContext before =
                org.springframework.context.i18n.LocaleContextHolder.getLocaleContext();
        org.springframework.context.i18n.LocaleContextHolder.setLocale(java.util.Locale.ENGLISH);
        SynapsePathways.Figure f;
        try {
            f = figure("legacy-full-model");
        } finally {
            org.springframework.context.i18n.LocaleContextHolder.setLocaleContext(before);
        }
        assertThat(f.nodes()).filteredOn(n -> n.id().startsWith("TR ")).extracting(SynapsePathways.Node::label)
                .containsExactly("CM ext", "CM flex", "ExcINs ext", "ExcINs flex", "InhINs ext", "InhINs flex");
        assertThat(f.nodes()).filteredOn(n -> n.id().equals("TR RBE_ext")).singleElement()
                .satisfies(n -> assertThat(n.title()).isEqualTo("Indirect through excitatory interneurons (ExcINs_ext)"));
        assertThat(f.nodes()).filteredOn(n -> n.id().equals("MN SOL")).singleElement()
                .satisfies(n -> assertThat(n.title()).isEmpty());
        assertThat(f.edges()).filteredOn(e -> e.pre().equals("TR RBE_ext")).extracting(SynapsePathways.Edge::preLabel)
                .containsOnly("ExcINs ext");
    }

    /** A tract alone: its box, and no arrow. */
    @Test
    void aTractAloneHasNoArrow() throws Exception {
        SynapsePathways.Figure f = figure("legacy-descending-tract");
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
