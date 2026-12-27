package br.remoto.cli;

import br.remoto.core.engine.legacy.CalciumRule;
import br.remoto.core.scenario.Scenario;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * The warning for a run with the persistent calcium current by the rule of the original program (issue #226). It is what the
 * Motoneurons screen says of the same scenario. The public scenarios have the other rule written, but a file saved
 * before that, or made by hand, may not have any, and that means the original one.
 *
 * <p>pyremoto gives it to Python as a warning, by the word at its start.
 */
final class CalciumCheck {

    static final String WARNING = "warning: the persistent calcium current is on (gammaCa above 0) by the rule of the original "
            + "program, and the result depends on the integration step. For the current of the article, write "
            + "\"persistentCalcium\": \"sustained\" in the settings of the scenario.";

    private CalciumCheck() {
    }

    /** The warning, if any of the scenarios of the command needs it. */
    static Optional<String> warning(Stream<Scenario> scenarios) {
        return scenarios.anyMatch(CalciumRule::runsTheOriginal) ? Optional.of(WARNING) : Optional.empty();
    }

    /** Prints the warning to standard error, once, if there is one. */
    static void warn(Stream<Scenario> scenarios) {
        try {
            warning(scenarios).ifPresent(System.err::println);
        } catch (RuntimeException e) {
            // a warning must never stop a run; a scenario the check cannot read fails, if at all, in the engine
        }
    }
}
