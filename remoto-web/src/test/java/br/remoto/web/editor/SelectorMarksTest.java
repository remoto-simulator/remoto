package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyJson;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The selectors of the editor mark the pools with something on in the scenario, and a page opened
 * with no pool chosen opens on one of them (request of 03/12/2026: the screen of the injected
 * current opened on the soleus, all off, and hid the ramp of the medial gastrocnemius). What an edit
 * with no selection changes stays the default, which the golden masters of EditEverything hold.
 */
class SelectorMarksTest {

    private static LegacyEditor editor(String id) {
        Scenario s = new JsonCodec().read(Path.of("..", "scenarios", id + ".json"), Scenario.class);
        return LegacyEditor.open(LegacyJson.toConfig(s.legacy()), s.durationMs(), s.stepMs());
    }

    private static ScreenView.Selector pool(ScreenView view) {
        return view.selectors().stream().filter(s -> s.name().equals("pool")).findFirst().orElseThrow();
    }

    /** The ramp of the MG: the injected current opens on the MG, the only pool marked. */
    @Test
    void theInjectedCurrentOpensOnThePoolWithTheCurrent() {
        LegacyEditor e = editor("legacy-current-ramp-mg");
        Map<String, String> opening = e.opening("injectedCurrent");
        assertThat(opening).containsEntry("pool", "MG");
        ScreenView.Selector pool = pool(e.view("injectedCurrent", opening));
        assertThat(pool.selected()).isEqualTo("MG");
        assertThat(pool.marked()).containsExactly("MG");
        assertThat(pool.mark()).isEqualTo("editor.mark.current");
        assertThat(pool.radios()).as("six pools, all in sight").isTrue();
        assertThat(pool(e.view("injectedCurrent", Map.of())).selected())
                .as("an edit with no selection still goes to the default").isEqualTo("SOL");
    }

    /** The screens of parameters mark the pools that exist, and open on the first of them. */
    @Test
    void theParametersOpenOnAPoolThatExists() {
        LegacyEditor e = editor("legacy-current-ramp-mg");
        assertThat(e.opening("motoneuron")).containsEntry("pool", "MG");
        assertThat(pool(e.view("motoneuron", Map.of())).marked()).containsExactly("MG");
    }

    /** With the default marked, or nothing marked, the page opens as it always did. */
    @Test
    void whenTheDefaultIsOnOrNothingIsNothingMoves() {
        LegacyEditor e = editor("legacy-h-reflex-conditioned");
        assertThat(e.opening("motoneuron")).as("the soleus exists").isEmpty();
        assertThat(e.opening("injectedCurrent")).as("no current at all").isEmpty();
        assertThat(pool(e.view("injectedCurrent", Map.of())).marked()).isEmpty();
    }
}
