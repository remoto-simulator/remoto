package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.core.simulation.ReMoto;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Synapses - connections as cards by origin (requests of 06/12/2026) over the rows of the list: every
 * field of the list is in exactly one card, with its name, so a save writes what the list wrote (a
 * box left out would be posted unticked and switch the synapse off); the descending tracts come
 * first, and in each card the dendrite comes before the soma.
 */
class SynapseCardsTest {

    private static LegacyEditor editor(String id) {
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", id + ".json"), Scenario.class);
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    private static Map<String, String> shown(ScreenView view) {
        Map<String, String> sel = new LinkedHashMap<>();
        view.selectors().forEach(s -> sel.put(s.name(), s.selected()));
        return sel;
    }

    private static SynapseCards cards(LegacyEditor e, ScreenView view) {
        return SynapseCards.of(view.sections().get(0), e.synapseKeys(shown(view)));
    }

    @Test
    void everyFieldOfTheListIsInOneCard() {
        for (String id : List.of("legacy-full-model", "legacy-current-ramp-mg", "legacy-h-reflex-conditioned")) {
            LegacyEditor e = editor(id);
            for (String pool : List.of(ReMoto.SOL, ReMoto.TA, ReMoto.IN_ext, ReMoto.IN_flex)) {
                for (String filter : List.of(ReMoto.ALL, ReMoto.ACTIVE)) {
                    ScreenView view = e.view("synapse", Map.of("pool", pool, "typePre", filter, "typePos", filter));
                    ScreenView.Section list = view.sections().get(0);
                    List<String> inList = list.rows().stream().filter(r -> !r.header())
                            .flatMap(r -> r.cells().stream()).map(ScreenView.Cell::name).toList();
                    SynapseCards cards = cards(e, view);
                    if (inList.isEmpty()) {
                        assertThat(cards).as("%s %s %s", id, pool, filter).isNull();
                        continue;
                    }
                    assertThat(cards).as("%s %s %s", id, pool, filter).isNotNull();
                    List<String> inCards = new ArrayList<>();
                    cards.cards().forEach(c -> c.parts().forEach(p -> p.rows()
                            .forEach(r -> r.cells().forEach(cell -> inCards.add(cell.name())))));
                    assertThat(inCards).as("%s %s %s", id, pool, filter).containsExactlyInAnyOrderElementsOf(inList);
                }
            }
        }
    }

    /** In the soleus of the complete model: the tracts first, and the dendrite before the soma. */
    @Test
    void theTractsComeFirstAndTheDendriteBeforeTheSoma() {
        LegacyEditor e = editor("legacy-full-model");
        ScreenView view = e.view("synapse", Map.of("pool", ReMoto.SOL, "typePre", ReMoto.ALL, "typePos", ReMoto.ALL));
        SynapseCards cards = cards(e, view);
        assertThat(cards.cards()).extracting(SynapseCards.Card::titleKey).containsExactly(
                "editor.synapse.card.TR", "editor.synapse.card.AF", "editor.synapse.card.IN",
                "editor.synapse.card.Noise");
        SynapseCards.Card tracts = cards.cards().get(0);
        assertThat(tracts.parts()).extracting(SynapseCards.Part::title)
                .containsExactly("Synapses on the dendrite", "Synapses on the soma");
        assertThat(tracts.parts().get(0).rows()).extracting(ScreenView.Row::label)
                .allMatch(l -> l.startsWith("CM_ext") || l.startsWith("ExcINs_ext"));
        assertThat(tracts.parts().get(1).rows()).extracting(ScreenView.Row::label)
                .allMatch(l -> l.startsWith("InhINs_ext"));
        for (SynapseCards.Card card : cards.cards()) {
            List<String> titles = card.parts().stream().map(SynapseCards.Part::title).toList();
            assertThat(titles).as(card.titleKey()).isSubsetOf("Synapses on the dendrite", "Synapses on the soma");
            if (titles.size() == 2) {
                assertThat(titles).as(card.titleKey()).containsExactly("Synapses on the dendrite", "Synapses on the soma");
            }
        }
    }

    /** An interneuron has a single compartment: no column to choose it, and no part titles. */
    @Test
    void onAnInterneuronTheCardsHaveNoCompartments() {
        LegacyEditor e = editor("legacy-full-model");
        ScreenView view = e.view("synapse", Map.of("pool", ReMoto.IN_ext, "typePre", ReMoto.ALL, "typePos", ReMoto.ALL));
        SynapseCards cards = cards(e, view);
        assertThat(cards).isNotNull();
        assertThat(cards.cards().get(0).titleKey()).isEqualTo("editor.synapse.card.TR");
        assertThat(cards.cards()).allSatisfy(c -> assertThat(c.parts()).singleElement()
                .satisfies(p -> assertThat(p.title()).isNull()));
    }
}
