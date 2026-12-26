package br.remoto.web.editor;

import br.remoto.core.model.neuron.PersistentCalcium;
import br.remoto.core.simulation.ReMoto;

import java.util.Objects;

/**
 * The notice of the Motoneurons screen that the result depends on the integration step (issue #222): the pulse membrane, the
 * persistent calcium current by the rule of the original, and a neuromodulation level above 0, which turns that current on.
 * The page shows it when the screen opens and follows the three fields as they change, before the save (editor.js).
 *
 * @param shown     whether the three hold with the values of the screen
 * @param model     the name in the form of the field of the membrane model
 * @param rule      that of the rule of the current
 * @param level     that of the neuromodulation level
 * @param sustained the name of the other rule, in the language of the request, for the text of the notice
 */
public record CalciumNotice(boolean shown, String model, String rule, String level, String sustained) {

    /** The membrane that the notice is about, as its field gives it. */
    public String noticedModel() {
        return ReMoto.mnModelPulse;
    }

    /** The rule that the notice is about, as its field gives it. */
    public String noticedRule() {
        return PersistentCalcium.ORIGINAL.code();
    }

    static CalciumNotice of(ScreenView view, String model, String rule, String level) {
        ScreenView.Cell ruleCell = cell(view, rule);
        boolean shown = ReMoto.mnModelPulse.equals(cell(view, model).selected())
                && PersistentCalcium.ORIGINAL.code().equals(ruleCell.selected())
                && number(cell(view, level).value()) > 0;
        String sustained = ruleCell.options().stream().filter(o -> PersistentCalcium.SUSTAINED.code().equals(o.value()))
                .findFirst().orElseThrow().label();
        return new CalciumNotice(shown, model, rule, level, sustained);
    }

    private static ScreenView.Cell cell(ScreenView view, String name) {
        return view.sections().stream().flatMap(s -> s.rows().stream()).flatMap(r -> r.cells().stream())
                .filter(c -> Objects.equals(name, c.name())).findFirst().orElseThrow();
    }

    /** The number typed, which may have a comma; 0 for what is not a number, as the page reads it. */
    private static double number(String typed) {
        try {
            return typed == null ? 0 : Double.parseDouble(typed.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
