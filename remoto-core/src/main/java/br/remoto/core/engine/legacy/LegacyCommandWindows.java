package br.remoto.core.engine.legacy;

import br.remoto.core.model.config.DescendingCommandParams;
import br.remoto.core.model.config.InjectedCurrentParams;
import br.remoto.core.model.config.ModelConfig;
import br.remoto.core.model.config.NerveParams;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.scenario.Scenario;

import java.util.Map;
import java.util.OptionalDouble;

/**
 * When the time-limited inputs of a scenario stop acting.
 *
 * <p>Every command of the legacy model acts only inside its own window: a descending command or an
 * injected current between {@code TINI} and {@code TFIN}, a nerve stimulation between {@code START}
 * and {@code STOP}, a joint-angle or fusimotor signal between its {@code tini} and {@code tfin}.
 * Outside the window the input is zero ({@link Modulation#value(double)}), whatever the duration of
 * the simulation.
 *
 * <p>So lengthening a run, as {@code --duration-ms} does, does not lengthen the task: a command that
 * ends at 6 s leaves a 30 s run with 24 s of nothing, and the run still completes normally. This
 * class finds where the last such input ends, so that the caller can warn about it; and where the
 * first one starts, so that a measurement does not average the silence before it (the convergence
 * tool measured scenario 42, whose command starts at 3 s, over its first second: an empty window).
 */
public final class LegacyCommandWindows {

    private LegacyCommandWindows() {
    }

    /**
     * The latest end, in ms, among the inputs of the scenario that act inside a time window, or
     * empty if it has none (a scenario driven only by tracts firing for the whole run, for
     * instance) or is not a legacy scenario.
     */
    public static OptionalDouble lastEnd(Scenario scenario) {
        double[] window = window(scenario);
        return window == null ? OptionalDouble.empty() : OptionalDouble.of(window[1]);
    }

    /**
     * The earliest start, in ms, among the same inputs: before it the scenario has nothing timed
     * acting on it. Empty in the same cases as {@link #lastEnd}.
     */
    public static OptionalDouble firstStart(Scenario scenario) {
        double[] window = window(scenario);
        return window == null ? OptionalDouble.empty() : OptionalDouble.of(window[0]);
    }

    /** {first start, last end} of the timed inputs, or null if there are none. */
    private static double[] window(Scenario scenario) {
        if (scenario.legacy() == null) {
            return null;
        }
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        ModelConfig model = LegacyConfigurations.modelConfig(config);
        double first = Double.POSITIVE_INFINITY;
        double last = Double.NEGATIVE_INFINITY;
        for (DescendingCommandParams c : model.descendingCommands()) {
            if (shapes(c.signal())) {
                first = Math.min(first, c.tIni());
                last = Math.max(last, c.tFin());
            }
        }
        for (InjectedCurrentParams c : model.injectedCurrents()) {
            if (c.active() && shapes(c.signal())) {
                first = Math.min(first, c.tIni());
                last = Math.max(last, c.tFin());
            }
        }
        for (NerveParams n : model.nerves()) {
            if (n.active()) {
                first = Math.min(first, n.start());
                last = Math.max(last, n.stop());
            }
        }
        Map<String, Object> settings = config.settings();
        if (settings != null) {
            for (String key : LegacySettings.SIGNALS) {
                if (settings.get(key) instanceof Map<?, ?> signal
                        && signal.get("shape") != null && shapes(signal.get("shape").toString())
                        && signal.get("tfin") != null) {
                    last = Math.max(last, number(signal.get("tfin")));
                    first = Math.min(first, signal.get("tini") == null ? 0 : number(signal.get("tini")));
                }
            }
        }
        return last == Double.NEGATIVE_INFINITY ? null : new double[] {first, last};
    }

    /** Stored as a number, or as text by hand-written scenarios, as LegacySettings accepts. */
    private static double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : Double.parseDouble(value.toString());
    }

    /** Whether a signal code gives the input a shape at all; "none", unknown and missing codes do not. */
    private static boolean shapes(String code) {
        Modulation.Shape shape = Modulation.Shape.of(code);
        return shape != Modulation.Shape.NONE && shape != Modulation.Shape.UNDEFINED;
    }
}
