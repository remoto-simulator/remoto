package br.remoto.core.engine.legacy;

import br.remoto.core.text.Texts;
import br.remoto.core.model.config.DescendingCommandParams;
import br.remoto.core.model.config.InjectedCurrentParams;
import br.remoto.core.model.config.ModelConfig;
import br.remoto.core.model.config.NerveParams;
import br.remoto.core.model.signal.Modulation;
import br.remoto.core.model.signal.Modulation.Shape;
import br.remoto.core.scenario.Scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Refuses a triangle or a trapezoid whose window is longer than the shape.
 *
 * <p>{@link Modulation} draws the triangle as a rise over {@code width} and a fall over the next
 * {@code width}, and the trapezoid as a rise, a plateau and a fall of {@code width} each. Neither
 * fall has a floor: past {@code 2 × width} (triangle) or {@code 3 × width} (trapezoid) the line
 * keeps going down until the end of the window. A joint-angle trapezoid of 5° with a 10 ms ramp and
 * the 300 ms window of the public stretch scenario took the ankle to −135°, and the run completed
 * as DONE (found by the test campaign on 2026-11-30, finding 2.16).
 *
 * <p>Clamping the fall at zero would change a formula the original left unclamped, which is the
 * authors' decision (CONSTITUTION.md, section 3); and it would draw another shape, a short
 * trapezoid followed by zero, while the scenario says otherwise. So the window has to fit the
 * shape: {@code tfin − tini} at most {@code 2 × width} or {@code 3 × width}, and {@code width}
 * greater than zero. Nothing that runs today changes: the one public scenario with such a shape
 * fits.
 */
public final class LegacySignalShapes {

    private LegacySignalShapes() {
    }

    /** One message per signal whose window does not fit its shape; empty when all fit. */
    public static List<String> problems(Scenario scenario) {
        List<String> problems = new ArrayList<>();
        if (scenario.legacy() == null) {
            return problems;
        }
        LegacyConfig config = LegacyJson.toConfig(scenario.legacy());
        ModelConfig model = LegacyConfigurations.modelConfig(config);
        for (DescendingCommandParams c : model.descendingCommands()) {
            check(problems, "DESCENDING_COMMANDS " + c.nucleus() + "/" + c.neuronType(),
                    c.signal(), c.tIni(), c.tFin(), c.width());
        }
        for (InjectedCurrentParams c : model.injectedCurrents()) {
            if (c.active()) {
                check(problems, "INJECTED_CURRENT " + c.nucleus() + "/" + c.neuronType(),
                        c.signal(), c.tIni(), c.tFin(), c.width());
            }
        }
        for (NerveParams n : model.nerves()) {
            if (n.active()) {
                check(problems, "NERVE " + n.cd(), n.signal(), n.tIni(), n.tFin(), n.width());
            }
        }
        Map<String, Object> settings = config.settings();
        if (settings != null) {
            for (String key : LegacySettings.SIGNALS) {
                if (settings.get(key) instanceof Map<?, ?> s && s.get("shape") != null) {
                    check(problems, "settings." + key, s.get("shape").toString(),
                            number(s.get("tini")), number(s.get("tfin")), number(s.get("width")));
                }
            }
        }
        return problems;
    }

    private static void check(List<String> problems, String where, String code, double tini, double tfin,
                              double width) {
        Shape shape = Shape.of(code);
        int widths = switch (shape) {
            case TRIANGLE -> 2;
            case TRAPEZOID -> 3;
            default -> 0;
        };
        if (widths == 0) {
            return;
        }
        if (!(width > 0)) {
            problems.add(Texts.text("shape.width.positive",
                    "{0}: the {1} signal needs a width greater than zero", where, code));
        } else if (tfin - tini > widths * width + Modulation.T_TOLERANCE) {
            problems.add(Texts.text("shape.window.long",
                    "{0}: the {1} signal goes from {2} to {3} ms, but the shape ends at {4} × width = {5} ms; "
                            + "after that its fall keeps going below zero. Use TFIN = {6} or width = {7}",
                    where, code, ms(tini), ms(tfin), Integer.toString(widths), ms(widths * width),
                    ms(tini + widths * width), ms((tfin - tini) / widths)));
        }
    }

    private static double number(Object raw) {
        if (raw == null) {
            return 0;
        }
        return raw instanceof Number n ? n.doubleValue() : Double.parseDouble(raw.toString());
    }

    private static String ms(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}
