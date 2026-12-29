package br.remoto.web.ui;

import br.remoto.core.engine.OutputGroup;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * "What to save", the boxes beside the buttons that run a scenario (issue #255). A box says what is saved and
 * comes ticked, and a form sends only the ticked ones: {@code choice} tells a form with every box cleared
 * from a request that has no boxes, which saves everything.
 */
final class SavedOutputs {

    private SavedOutputs() {
    }

    /** The groups that the run does not save; {@code otherwise} for a request without the boxes. */
    static Set<OutputGroup> leftOut(boolean choice, List<String> saved, Set<OutputGroup> otherwise) {
        if (!choice) {
            return otherwise;
        }
        Set<OutputGroup> ticked = OutputGroup.parse(saved == null ? List.of() : saved);
        return ticked.isEmpty() ? EnumSet.allOf(OutputGroup.class) : EnumSet.complementOf(EnumSet.copyOf(ticked));
    }
}
