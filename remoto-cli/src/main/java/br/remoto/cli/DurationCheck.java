package br.remoto.cli;

import br.remoto.core.engine.legacy.LegacyCommandWindows;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.scenario.Scenario;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * The warning for a {@code --duration-ms} that outlasts the commands of the scenario.
 *
 * <p>The option changes how long the simulation runs, not when its commands stop: a scenario whose
 * descending command ends at 6 s, run for 30 s, has 24 s without that command. The run completes
 * normally (progress to 100%, exit 0, status DONE), so nothing else tells the user.
 *
 * <p>It warns only when the commands of the file lasted until the file's own duration, that is, when
 * the scenario describes a task that fills the run and the new duration cuts it short. Ending the
 * commands before the run is often deliberate: an H-reflex scenario stimulates for 25 ms and records
 * for 100 ms, and lengthening it changes nothing that the author did not already choose. And it is a
 * warning, not an error, because a user may want the relaxation after the task, too.
 */
final class DurationCheck {

    private DurationCheck() {
    }

    /**
     * The warning for {@code scenario}, whose duration came from {@code --duration-ms}, if it needs
     * one; {@code fileDurationMs} is the duration written in the scenario file.
     */
    static Optional<String> warning(Scenario scenario, double fileDurationMs) {
        OptionalDouble last = LegacyCommandWindows.lastEnd(scenario);
        if (last.isEmpty()) {
            return Optional.empty();
        }
        double end = last.getAsDouble();
        boolean taskFilledTheFile = end >= fileDurationMs - Modulation.T_TOLERANCE;
        boolean runOutlastsTask = scenario.durationMs() > end + Modulation.T_TOLERANCE;
        if (!taskFilledTheFile || !runOutlastsTask) {
            return Optional.empty();
        }
        return Optional.of(String.format(Locale.ROOT,
                "warning: the simulation goes to %s ms, but the last command of the scenario ends at %s ms and has no "
                        + "effect after that. To extend the task, raise TFIN (or the STOP of the nerve) in the "
                        + "scenario too.",
                ms(scenario.durationMs()), ms(end)));
    }

    /** Prints the warning to standard error, if there is one. */
    static void warn(Scenario scenario, double fileDurationMs) {
        try {
            warning(scenario, fileDurationMs).ifPresent(System.err::println);
        } catch (RuntimeException e) {
            // a warning must never stop a run; a scenario the check cannot read fails, if at all, in the engine
        }
    }

    private static String ms(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}
