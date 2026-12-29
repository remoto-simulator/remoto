package br.remoto.web.editor;

import br.remoto.web.i18n.Messages;
import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.beans.PropertyDescriptor;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Um campo de uma tela do editor: rótulo e unidade iguais aos do JSP original, e uma ou duas
 * propriedades do objeto editado (por exemplo {@code threshold1}/{@code threshold2}, as colunas
 * "from"/"to" do site antigo).
 *
 * @param missing CHOICE: a opção que a tela mostra quando o valor guardado não é nenhuma das
 *                opções, porque na configuração a ausência tem esse significado (uma corrente
 *                injetada sem código de sinal não modula, como "none"). {@code null} = a ausência
 *                não significa nenhuma das opções, e a tela mostra {@link #KEEP_LABEL}.
 * @param needs   the model choices under which the engine reads this field; under any other the
 *                screen shows it as without effect ({@link #onlyWith}). Empty for a field that
 *                counts whatever the scenario chooses.
 * @param radios  CHOICE: the screen shows the options as radio buttons, all in sight, instead of a
 *                list that opens ({@link #asRadios})
 */
public record Field(String label, String unit, Kind kind, List<Option> options, List<Accessor> accessors,
                    String missing, Range range, List<Need> needs, boolean radios) {

    public enum Kind { NUMBER, INTEGER, BOOLEAN, CHOICE, TEXT }

    public Field(String label, String unit, Kind kind, List<Option> options, List<Accessor> accessors,
                 String missing) {
        this(label, unit, kind, options, accessors, missing, null, List.of(), false);
    }

    /**
     * One condition for the engine to read a field: at least one of the alternatives holds in the
     * scenario. Most conditions have one alternative (the muscle model is this or that one); the
     * spindle has two, because it is integrated with the Hill muscle or with a joint that moves.
     *
     * @param reason message key of why the engine does not read the field when the condition fails
     *               ({@link #because}), shown with the note on the screen; {@code null} = the note
     *               only names the choices
     * @param never  the items of the row whose field the engine reads under no choice at all
     *               ({@link #neverReadFor}), with no alternatives; {@code null} for a condition on
     *               choices
     */
    public record Need(List<Among> alternatives, String reason, java.util.function.Predicate<Object> never) {

        public Need(List<Among> alternatives) {
            this(alternatives, null, null);
        }

        public Need(List<Among> alternatives, String reason) {
            this(alternatives, reason, null);
        }
    }

    /** A model choice of the scenario with one of these values. */
    public record Among(ModelChoice choice, List<String> values) {
    }

    /**
     * This field, read by the engine only when the scenario has one of {@code values} in
     * {@code choice}. Under any other value the screen shows the field dimmed, with a note saying
     * which choice leaves it without effect and which one makes it count; the field stays editable
     * and a save writes it as always. Declared twice, both conditions must hold; {@link #or} adds
     * an alternative to the last condition.
     *
     * <p>Each declaration is checked against the engine by {@code IdleFieldsTest}: under values
     * that are not listed, changing the field must leave the outputs of a simulation as they were,
     * and under each listed one it must change them.
     */
    public Field onlyWith(ModelChoice choice, String... values) {
        List<Need> all = new java.util.ArrayList<>(needs);
        all.add(new Need(List.of(new Among(choice, List.of(values)))));
        return new Field(label, unit, kind, options, accessors, missing, range, List.copyOf(all), radios);
    }

    /**
     * This field, whose last condition ({@link #onlyWith}) also holds when the scenario has one of
     * {@code values} in {@code choice}: the engine reads the field under either.
     */
    public Field or(ModelChoice choice, String... values) {
        if (needs.isEmpty()) {
            throw new IllegalStateException(label + ": or() comes after onlyWith()");
        }
        List<Need> all = new java.util.ArrayList<>(needs);
        Need last = all.remove(all.size() - 1);
        List<Among> alternatives = new java.util.ArrayList<>(last.alternatives());
        alternatives.add(new Among(choice, List.of(values)));
        all.add(new Need(List.copyOf(alternatives), last.reason()));
        return new Field(label, unit, kind, options, accessors, missing, range, List.copyOf(all), radios);
    }

    /**
     * This field, which the engine reads under no model choice for the items that pass {@code items}:
     * the screen shows it dimmed on those rows, whatever the scenario chooses, with the text of
     * {@code reasonKey}. The field stays editable and a save writes it as always.
     *
     * <p>{@code IdleFieldsTest} checks it against the engine: changing the field on such a row must
     * leave the outputs of a simulation as they were.
     */
    public Field neverReadFor(java.util.function.Predicate<Object> items, String reasonKey) {
        List<Need> all = new java.util.ArrayList<>(needs);
        all.add(new Need(List.of(), reasonKey, items));
        return new Field(label, unit, kind, options, accessors, missing, range, List.copyOf(all), radios);
    }

    /**
     * This field, whose last condition ({@link #onlyWith}) says why the engine does not read it when
     * the condition fails: {@code reasonKey} is a message key, and the note of the screen adds the
     * text to the choices it names.
     */
    public Field because(String reasonKey) {
        if (needs.isEmpty()) {
            throw new IllegalStateException(label + ": because() comes after onlyWith()");
        }
        List<Need> all = new java.util.ArrayList<>(needs);
        Need last = all.remove(all.size() - 1);
        if (last.never() != null) {
            throw new IllegalStateException(label + ": because() comes after onlyWith()");
        }
        all.add(new Need(last.alternatives(), reasonKey));
        return new Field(label, unit, kind, options, accessors, missing, range, List.copyOf(all), radios);
    }

    /**
     * The values a number field accepts, declared on the screen next to the field (interface risk
     * 11: no field said which values are valid, and the limits lived only in prose notes or in the
     * handlers that applied them in silence).
     *
     * @param min          lower limit, or {@code null}
     * @param max          upper limit, or {@code null}
     * @param minExclusive the lower limit itself is not valid (a duration must be above 0)
     * @param clamped      the handler of the screen brings a value outside the range to the limit,
     *                     as the original site did, and the save message reports it; otherwise a
     *                     value outside the range is refused
     * @param real         the field takes a real number, so the limits are written with a decimal
     *                     place ("0.0 to 1.0"), as its value is ({@link #formatReal}); the limits of
     *                     a field that takes an integer are written without one
     */
    public record Range(Double min, Double max, boolean minExclusive, boolean clamped, boolean real) {

        public Range(Double min, Double max, boolean minExclusive, boolean clamped) {
            this(min, max, minExclusive, clamped, false);
        }

        /** This range, written for a field of real numbers or of integers. */
        public Range forReal(boolean real) {
            return real == this.real ? this : new Range(min, max, minExclusive, clamped, real);
        }

        public boolean contains(double v) {
            return (min == null || (minExclusive ? v > min : v >= min)) && (max == null || v <= max);
        }

        /** The range as the screen shows it, in the language of the request. */
        public String text() {
            if (min != null && max != null) {
                return Messages.msg("field.range.between", limit(min), limit(max));
            }
            if (min != null) {
                return Messages.msg(minExclusive ? "field.range.above" : "field.range.atLeast", limit(min));
            }
            return Messages.msg("field.range.atMost", limit(max));
        }

        private String limit(Double value) {
            return real ? formatReal(value) : format(value);
        }
    }

    /** This field, with the values it accepts; outside them the save is refused. */
    public Field between(Double min, Double max) {
        return new Field(label, unit, kind, options, accessors, missing, new Range(min, max, false, false), needs, radios);
    }

    /** This field, accepting only values above {@code min}; the save refuses the others. */
    public Field above(double min) {
        return new Field(label, unit, kind, options, accessors, missing, new Range(min, null, true, false), needs, radios);
    }

    /** This field, whose screen handler brings a value outside the range to its limit. */
    public Field clampedTo(Double min, Double max) {
        return new Field(label, unit, kind, options, accessors, missing, new Range(min, max, false, true), needs, radios);
    }

    /**
     * Valor da opção que um {@link Kind#CHOICE} ganha quando o valor guardado não é nenhuma das
     * opções — por exemplo o compartimento de uma sinapse sobre um interneurônio, que tem um
     * compartimento só e por isso não tem compartimento escolhido. Sem ela o navegador mostraria a
     * primeira opção como se fosse o valor atual e a gravaria no primeiro "Salvar"; com ela, a tela
     * mostra {@link #KEEP_LABEL} e gravar não muda o campo.
     */
    public static final String KEEP = "__keep__";

    /** O que a opção {@link #KEEP} mostra: nenhum valor escolhido. */
    public static final String KEEP_LABEL = "—";

    /**
     * @param fill        the number that the option gives to another field of the same item, which the
     *                    page writes there as the option is chosen; {@code null} for one that gives none
     * @param unavailable why the item on the screen cannot have this option: it is shown, disabled, with
     *                    the reason; {@code null} for one that can be chosen
     */
    public record Option(String value, String label, Fill fill, String unavailable) {

        public Option(String value, String label) {
            this(value, label, null, null);
        }

        Option filling(String property, double number) {
            return new Option(value, label, new Fill(property, formatReal(number)), null);
        }

        Option withheld(String why) {
            return new Option(value, label, null, why);
        }

        /** This option with its label in the language of the request. */
        Option translated() {
            return new Option(value, EditorTexts.t(label), fill, unavailable);
        }
    }

    /** The number an option writes in another field of the same item, as the form shows it. */
    public record Fill(String property, String value) {
    }

    /** An item for which the options of a choice are not the same as for the others (the F wave of a pool). */
    interface ItemOptions {

        /** {@code option} of the choice of that property, as it is for this item. */
        Option option(String property, Option option);
    }

    /** Lê e grava um valor de um item (objeto do modelo original ou adaptador). */
    public interface Accessor {
        String name();

        Object get(Object item);

        /** @param raw texto vindo do formulário; {@code null} para checkbox desmarcado */
        void set(Object item, String raw, Kind kind);

        /** The type of the value in that item, or {@code null} when the accessor does not know it. */
        default Class<?> type(Object item) {
            return null;
        }
    }

    /**
     * Whether this field, read by that accessor in that item, takes a real number: a
     * {@link Kind#NUMBER} stored as a {@code double}. A number stored as an integer takes only
     * integers, whatever the kind of the field says, since the form rounds what it gets.
     */
    public boolean real(Accessor accessor, Object item) {
        if (kind != Kind.NUMBER) {
            return false;
        }
        Class<?> type = accessor.type(item);
        if (type != null) {
            return type == double.class || type == Double.class || type == float.class || type == Float.class;
        }
        Object value = accessor.get(item);
        return value == null || value instanceof Double || value instanceof Float;
    }

    public boolean paired() {
        return accessors.size() == 2;
    }

    /** O rótulo no idioma da requisição, com a unidade, que é símbolo e não se traduz. */
    public String labelWithUnit() {
        String text = EditorTexts.t(label);
        return unit == null || unit.isBlank() ? text : text + " [" + unit + "]";
    }

    public static Field number(String label, String unit, String... properties) {
        return new Field(label, unit, Kind.NUMBER, List.of(), beans(properties), null);
    }

    public static Field integer(String label, String unit, String... properties) {
        return new Field(label, unit, Kind.INTEGER, List.of(), beans(properties), null);
    }

    public static Field bool(String label, String property) {
        return new Field(label, null, Kind.BOOLEAN, List.of(), beans(property), null);
    }

    public static Field text(String label, String property) {
        return new Field(label, null, Kind.TEXT, List.of(), beans(property), null);
    }

    /** @param options pares valor, rótulo, valor, rótulo... (os mesmos do html:select original) */
    public static Field choice(String label, String property, String... options) {
        Option[] list = new Option[options.length / 2];
        for (int i = 0; i < list.length; i++) {
            list[i] = new Option(options[2 * i], options[2 * i + 1]);
        }
        return new Field(label, null, Kind.CHOICE, List.of(list), beans(property), null);
    }

    /**
     * Esta escolha, com o significado da ausência de valor: a configuração pode não ter código
     * nenhum no campo, e a tela mostra esta opção em vez de "—".
     */
    public Field whenMissing(String option) {
        return new Field(label, unit, kind, options, accessors, option, range, needs, radios);
    }

    /**
     * This number field, with the value the engine uses when the scenario has none (issue #140): a
     * field with no value shows it, and saving it, or saving the field empty, writes no value, so
     * the scenario keeps no key for the default. Kept in {@code missing}, as the option a choice
     * shows for an absent value.
     */
    public Field byDefault(double value) {
        if (kind != Kind.NUMBER) {
            throw new IllegalStateException(label + ": byDefault() is for a number field");
        }
        return new Field(label, unit, kind, options, accessors, format(value), range, needs, radios);
    }

    /**
     * This choice, shown as radio buttons, for a few options that are better read side by side, as
     * the references of the recurrent discharge (issue #139). It is posted and saved as any choice.
     */
    public Field asRadios() {
        if (kind != Kind.CHOICE) {
            throw new IllegalStateException(label + ": asRadios() is for a choice");
        }
        return new Field(label, unit, kind, options, accessors, missing, range, needs, true);
    }

    /** The value a number field shows when the scenario has none ({@link #byDefault}), or {@code null}. */
    public Double defaultValue() {
        return kind == Kind.NUMBER && missing != null ? Double.valueOf(missing) : null;
    }

    private static List<Accessor> beans(String... properties) {
        return Arrays.stream(properties).map(p -> (Accessor) new BeanAccessor(p)).toList();
    }

    /** Propriedade JavaBean, como o Struts fazia ao preencher os VOs a partir do formulário. */
    record BeanAccessor(String name) implements Accessor {

        @Override
        public Object get(Object item) {
            try {
                return descriptor(item).getReadMethod().invoke(item);
            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new IllegalStateException("não foi possível ler " + name, e);
            }
        }

        @Override
        public void set(Object item, String raw, Kind kind) {
            PropertyDescriptor pd = descriptor(item);
            if (pd.getWriteMethod() == null) {
                throw new IllegalStateException("propriedade somente leitura: " + name);
            }
            Class<?> type = pd.getPropertyType();
            Object value = convert(raw, type, kind);
            try {
                pd.getWriteMethod().invoke(item, value);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof IllegalArgumentException invalid) {
                    throw invalid; // o setter recusou o valor: um erro do campo, como um número inválido
                }
                throw new IllegalStateException("não foi possível gravar " + name, e);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("não foi possível gravar " + name, e);
            }
        }

        @Override
        public Class<?> type(Object item) {
            return descriptor(item).getPropertyType();
        }

        private PropertyDescriptor descriptor(Object item) {
            try {
                for (PropertyDescriptor pd : Introspector.getBeanInfo(item.getClass()).getPropertyDescriptors()) {
                    if (pd.getName().equals(name) && pd.getReadMethod() != null) {
                        return pd;
                    }
                }
            } catch (IntrospectionException e) {
                throw new IllegalStateException(e);
            }
            throw new IllegalStateException(item.getClass().getSimpleName() + " não tem a propriedade " + name);
        }
    }

    static Object convert(String raw, Class<?> type, Kind kind) {
        if (type == boolean.class || type == Boolean.class) {
            return raw != null && !raw.isBlank() && !"false".equalsIgnoreCase(raw);
        }
        String text = raw == null ? "" : raw.trim();
        if (type == String.class) {
            return text;
        }
        if (text.isEmpty()) {
            // A property of an object type may be absent, and empty is how the screen says so: the
            // seed of the subject, the temperature of the skin and that of the nodes of a nerve,
            // whose absence is the original behaviour (issues #123 and #124). Every other property
            // the screens edit is a primitive, and an empty field is an error.
            if (type == Double.class || type == Long.class || type == Integer.class) {
                return null;
            }
            throw new IllegalArgumentException(Messages.msg("field.required"));
        }
        String normalized = text.replace(',', '.');
        try {
            if (type == int.class || type == Integer.class) {
                return (int) Math.round(Double.parseDouble(normalized));
            }
            if (type == long.class || type == Long.class) {
                return Math.round(Double.parseDouble(normalized));
            }
            if (type == double.class || type == Double.class) {
                double d = Double.parseDouble(normalized);
                if (!Double.isFinite(d)) {
                    throw new NumberFormatException();
                }
                return d;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Messages.msg("field.invalidNumber", text));
        }
        throw new IllegalStateException("tipo não suportado: " + type);
    }

    /** A number as the editor shows it, for messages that quote a stored value. */
    public static String formatNumber(double value) {
        return format(value);
    }

    /**
     * The value of a field of real numbers as the form shows it: as {@link #format}, but a whole
     * number keeps one decimal place ("0.0", "1.0"), so that the field says it takes a fraction.
     */
    static String formatReal(Object value) {
        if (value instanceof Number n && (value instanceof Double || value instanceof Float)) {
            double d = n.doubleValue();
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return (long) d + ".0";
            }
        }
        return format(value);
    }

    /** Valor como texto para o formulário (números sem notação científica desnecessária). */
    static String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Double d) {
            if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                return String.valueOf(d.longValue());
            }
            String s = String.format(Locale.ROOT, "%.10g", d).replaceAll("\\.?0+(e|$)", "$1");
            // Ten significant digits are not always the stored value (5.729577951308233 showed as
            // 5.729577951), and posting the form back saved the rounded one without anyone typing
            // it (interface risk 4). The short form is used only when it reads back exactly.
            return s.contains("e") || Double.parseDouble(s) != d ? String.valueOf(d) : s;
        }
        return value.toString();
    }
}
