package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Neural Elements as cards (request of 03/12/2026) over the fields of the list: every field of the
 * list is in exactly one card, with its name, so a save writes what the list wrote. A field left out
 * would be posted as an unticked box, and the type would be switched off by the save.
 */
class NetworkCardsTest {

    private static LegacyEditor editor(String id) {
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", id + ".json"), Scenario.class);
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    @Test
    void everyFieldOfTheListIsInOneCard() {
        for (String id : List.of("legacy-full-model", "legacy-current-ramp-mg", "legacy-h-reflex-conditioned")) {
            LegacyEditor e = editor(id);
            ScreenView.Section list = e.view("network", Map.of()).sections().get(0);
            NetworkCards cards = NetworkCards.of(list, e.networkKeys());
            assertThat(cards).as(id).isNotNull();
            List<String> inCards = new ArrayList<>();
            cards.cards().forEach(c -> c.lines().forEach(l -> l.slots().stream().filter(Objects::nonNull)
                    .forEach(s -> { inCards.add(s.active().name()); inCards.add(s.quantity().name()); })));
            List<String> inList = list.rows().stream().filter(r -> !r.header())
                    .flatMap(r -> r.cells().stream()).map(ScreenView.Cell::name).toList();
            assertThat(inCards).as(id).containsExactlyInAnyOrderElementsOf(inList);
        }
    }

    /** The grids: the four pools by S, FR and FF, and by Ia, Ib and II; the interneurons by side. */
    @Test
    void theCompleteModelHasFourPoolsAndTwoSides() {
        LegacyEditor e = editor("legacy-full-model");
        NetworkCards cards = NetworkCards.of(e.view("network", Map.of()).sections().get(0), e.networkKeys());
        assertThat(cards.motoneurons().lines()).extracting(NetworkCards.Line::nucleus)
                .containsExactly("SOL", "MG", "LG", "TA");
        assertThat(cards.motoneurons().columns()).extracting(NetworkCards.Column::code).containsExactly("S", "FR", "FF");
        assertThat(cards.afferents().columns()).extracting(NetworkCards.Column::code).containsExactly("Ia", "Ib", "II");
        assertThat(cards.interneurons()).extracting(NetworkCards.Card::titleKey)
                .containsExactly("editor.network.card.IN_ext", "editor.network.card.IN_flex");
        assertThat(cards.motoneurons().lines().get(0).slots().get(0).quantity().name()).endsWith(".quantity");
    }
}
