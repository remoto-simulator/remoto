package br.remoto.web.editor;

import br.remoto.core.simulation.setup.Configuration;

/**
 * A choice of the scenario between models, on which the parameters the engine reads depend: the
 * muscle model, the spindle model, the joint model, how the axons of a nerve decide to fire. The
 * parameters of the model that was not chosen stay in the scenario and on the screens, and the
 * engine does not read them; a field says which choice it belongs to with {@link Field#onlyWith}.
 *
 * @param field  the field that edits the choice, with the property the engine reads; its label and
 *               its options are how the screens name the choice and each model
 * @param ofItem the choice is of the item of the row (each nerve has its threshold model), and not
 *               of the scenario as a whole
 */
public record ModelChoice(Field field, boolean ofItem) {

    /** A choice the scenario makes once, stored in the {@code Configuration}. */
    public static ModelChoice ofScenario(Field field) {
        return new ModelChoice(field, false);
    }

    /** A choice that each item of a list makes for itself. */
    public static ModelChoice ofItem(Field field) {
        return new ModelChoice(field, true);
    }

    /**
     * The model chosen in the scenario, as the engine reads it; {@code null} when the stored value is
     * none of the options and the absence does not mean one of them (nothing can be said then).
     */
    public String current(Configuration conf, Object item) {
        String value = Field.format(field.accessors().get(0).get(ofItem ? item : conf));
        boolean option = field.options().stream().anyMatch(o -> o.value().equals(value));
        return option ? value : field.missing();
    }

    /** The name of the choice, in the language of the request. */
    public String label() {
        return EditorTexts.t(field.label());
    }

    /** The name of one of the models, in the language of the request. */
    public String label(String value) {
        return field.options().stream().filter(o -> o.value().equals(value)).findFirst()
                .map(o -> EditorTexts.t(o.label())).orElse(value);
    }
}
