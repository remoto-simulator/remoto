package br.remoto.web.editor;

import br.remoto.core.simulation.setup.Configuration;
import br.remoto.web.i18n.Messages;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Uma tela do editor, equivalente a um par JSP + Action do site antigo.
 *
 * <p>Os itens editados são os mesmos objetos que o Action original colocava no formulário
 * ({@code NeuronVO}, {@code ConductanceVO}, {@code NerveVO}...), obtidos pelos mesmos métodos da
 * {@code Configuration}; ao salvar, o {@link Saver} repete o {@code setConfProperties} do Action
 * (limites, listas devolvidas à configuração).
 */
public final class LegacyScreen {

    /** Seletores do topo da tela (ex.: "Pool"). */
    public record SelectorDef(String name, String label,
                              BiFunction<Configuration, Map<String, String>, List<Field.Option>> options,
                              String defaultValue,
                              BiFunction<Configuration, Map<String, String>, java.util.Set<String>> marked,
                              String mark, String opensOn) {

        public SelectorDef(String name, String label,
                           BiFunction<Configuration, Map<String, String>, List<Field.Option>> options,
                           String defaultValue,
                           BiFunction<Configuration, Map<String, String>, java.util.Set<String>> marked,
                           String mark) {
            this(name, label, options, defaultValue, marked, mark, null);
        }

        public SelectorDef(String name, String label,
                           BiFunction<Configuration, Map<String, String>, List<Field.Option>> options,
                           String defaultValue) {
            this(name, label, options, defaultValue, (conf, selection) -> java.util.Set.of(), null);
        }

        /** Seletor cujas opções não dependem dos seletores anteriores. */
        public SelectorDef(String name, String label, Function<Configuration, List<Field.Option>> options,
                           String defaultValue) {
            this(name, label, (conf, selection) -> options.apply(conf), defaultValue);
        }

        /**
         * The options that have something on in the scenario, marked with the message {@code mark};
         * a page opened with no option asked for opens on the default if it is marked, else on the
         * first marked one ({@link #opening}; request of 03/12/2026: the screen of the injected
         * current opened on the soleus, all off, and hid the current of the medial gastrocnemius).
         */
        public SelectorDef marking(BiFunction<Configuration, Map<String, String>, java.util.Set<String>> which,
                                   String messageKey) {
            return new SelectorDef(name, label, options, defaultValue, which, messageKey, opensOn);
        }

        /**
         * The option a page shows when it does not name this selector, other than the default: the
         * default stays what an edit with no selection changes (and what the golden masters of the
         * editor save), while the page opens on {@code value} (request of 06/12/2026: Synapse -
         * connections opens on "all" cells).
         */
        public SelectorDef opensOn(String value) {
            return new SelectorDef(name, label, options, defaultValue, marked, mark, value);
        }
    }

    /**
     * Grupos de uma lista: a lista entra na ordem que a {@code Configuration} devolve, e quando
     * essa ordem é a de um campo editável (o compartimento, nas sinapses) o grupo mostra por que a
     * linha muda de lugar depois de gravar.
     *
     * @param property a propriedade que decide o grupo
     * @param label    o título do grupo de um item
     */
    /**
     * @param numbered numerar os títulos de grupo ("Grupo 1: soma"), que é o que a tela de
     *                 sinapses faz: lá o título é só o nome do compartimento, e o número dá o que
     *                 citar. Onde o título já diz o que o grupo é, o número só repete.
     */
    public record Grouping(String property, Function<Object, String> label, boolean numbered) {

        public Grouping(String property, Function<Object, String> label) {
            this(property, label, true);
        }
    }

    /**
     * Um bloco da tela: uma lista de itens e os campos de cada item.
     *
     * @param grouping    LIST: os grupos da lista, ou {@code null} para uma lista corrida
     * @param firstColumns LIST: the labels of the fields shown in front, in this order, the others
     *                     after them in the order of the fields; {@code null} for the order of the
     *                     fields. Only the screen changes: {@code fields} stays in the order of the
     *                     original Action, which is that of the form (and of the golden masters).
     * @param ofScenario  the values are of the whole scenario, whatever the selectors of the screen
     *                    choose: the model of the muscle is one for every muscle ({@link #shared})
     */
    public record Part(String title, ScreenView.Layout layout,
                       BiFunction<Configuration, Map<String, String>, List<?>> items,
                       Function<Object, String> itemLabel, List<Field> fields,
                       Grouping grouping, List<String> firstColumns, boolean ofScenario) {

        public Part(String title, ScreenView.Layout layout,
                    BiFunction<Configuration, Map<String, String>, List<?>> items,
                    Function<Object, String> itemLabel, List<Field> fields,
                    Grouping grouping, List<String> firstColumns) {
            this(title, layout, items, itemLabel, fields, grouping, firstColumns, false);
        }

        public Part(String title, ScreenView.Layout layout,
                    BiFunction<Configuration, Map<String, String>, List<?>> items,
                    Function<Object, String> itemLabel, List<Field> fields) {
            this(title, layout, items, itemLabel, fields, null, null);
        }

        /**
         * This block, with every field read by the engine only under {@code values} of
         * {@code choice}: the parameters of one model among those the scenario chooses from
         * ({@link Field#onlyWith}).
         */
        public Part onlyWith(ModelChoice choice, String... values) {
            return new Part(title, layout, items, itemLabel,
                    fields.stream().map(f -> f.onlyWith(choice, values)).toList(), grouping, firstColumns,
                    ofScenario);
        }

        /** This block, with an alternative to the last condition of every field ({@link Field#or}). */
        public Part or(ModelChoice choice, String... values) {
            return new Part(title, layout, items, itemLabel,
                    fields.stream().map(f -> f.or(choice, values)).toList(), grouping, firstColumns,
                    ofScenario);
        }

        /**
         * This block, with the fields of these labels shown in front, in this order: the columns
         * a reader changes most come into view on a narrow screen without reordering the form.
         */
        public Part showingFirst(String... labels) {
            return new Part(title, layout, items, itemLabel, fields, grouping, List.of(labels), ofScenario);
        }

        /**
         * The label of an item in the language of the request. Most labels are data (a pool, a
         * parameter code) and have no entry in the dictionary, so they stay as they are; those the
         * screen writes ("Simulation", "Ankle angle [deg]") are translated, unit kept.
         */
        public String labelOf(Object item) {
            return EditorTexts.label(itemLabel.apply(item));
        }
    }

    @FunctionalInterface
    public interface Saver {
        /** @param items para cada parte, os itens já com os valores do formulário */
        void save(Configuration conf, Map<String, String> selection, List<List<?>> items);
    }

    private final String id;
    private final String title;
    private final String intro;
    private final List<SelectorDef> selectors;
    private final List<Part> parts;
    private final Saver saver;
    private final List<String> notes;

    /**
     * @param intro uma ou duas frases logo abaixo do título, dizendo o que a tela configura e
     *              onde isso entra no modelo; o detalhe de cada campo fica nas {@code notes},
     *              para onde a tela leva pelo "saiba mais"
     * @param notes o que convém saber antes de salvar: o que cada parâmetro significa, os
     *              limites e o que é daqui e não existia no site original
     */
    public LegacyScreen(String id, String title, String intro, List<SelectorDef> selectors, List<Part> parts,
                        Saver saver, List<String> notes) {
        this.id = id;
        this.title = title;
        this.intro = intro;
        this.selectors = selectors;
        this.parts = parts;
        this.saver = saver;
        this.notes = notes;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public String intro() {
        return intro;
    }

    /** The blocks of the screen, for the test that checks against the engine what each field declares. */
    List<Part> parts() {
        return parts;
    }

    /** The notes of the screen, in English, for the export of the search index. */
    List<String> notes() {
        return notes;
    }

    /**
     * Whether a block of a screen with a selector of pools is of all of them: its title says so, or
     * it has choices of the whole scenario (the membrane, the models of the muscle and of the EMG),
     * and the screen of every pool shows and edits the same values.
     */
    boolean shared(int part) {
        String title = parts.get(part).title();
        return !selectors.isEmpty() && parts.get(part).ofScenario()
                || title != null && (title.endsWith("(all pools)") || title.endsWith("(all muscles)"));
    }

    /** The selectors of the screen, in their order. */
    List<SelectorDef> selectors() {
        return selectors;
    }

    /** Seleção efetiva: o que veio do pedido, se for uma opção válida, ou o padrão do Action original. */
    public Map<String, String> selection(Configuration conf, Map<String, String> requested) {
        Map<String, String> selection = new LinkedHashMap<>();
        for (SelectorDef s : selectors) {
            List<Field.Option> options = s.options().apply(conf, selection);
            String wanted = requested.get(s.name());
            boolean valid = options.stream().anyMatch(o -> o.value().equals(wanted));
            String value = valid ? wanted
                    : options.stream().anyMatch(o -> o.value().equals(s.defaultValue())) ? s.defaultValue()
                    : options.isEmpty() ? "" : options.get(0).value();
            selection.put(s.name(), value);
        }
        return selection;
    }

    /**
     * What a page opened with no option asked for shows: for each selector, the default when it is
     * marked or nothing is, else the first marked option. Only the page uses it: the selection of
     * {@link #selection} (and so what an edit with no selection changes) stays the default.
     */
    public Map<String, String> opening(Configuration conf) {
        Map<String, String> chosen = new LinkedHashMap<>();
        for (SelectorDef s : selectors) {
            Map<String, String> sofar = selection(conf, chosen);
            java.util.Set<String> marked = s.marked().apply(conf, sofar);
            String current = sofar.get(s.name());
            if (!marked.isEmpty() && !marked.contains(current)) {
                s.options().apply(conf, sofar).stream().map(Field.Option::value).filter(marked::contains)
                        .findFirst().ifPresent(v -> chosen.put(s.name(), v));
            }
            if (s.opensOn() != null) {
                chosen.put(s.name(), s.opensOn());
            }
        }
        return chosen;
    }

    /**
     * What a page shows: the opening when it names no selector, else what it names, with the
     * selectors that open on a value of their own ({@link SelectorDef#opensOn}) on that value when
     * it leaves them out (a link with only the pool).
     */
    public Map<String, String> shown(Configuration conf, Map<String, String> requested) {
        if (requested.isEmpty()) {
            return opening(conf);
        }
        Map<String, String> shown = new LinkedHashMap<>(requested);
        for (SelectorDef s : selectors) {
            if (s.opensOn() != null) {
                shown.putIfAbsent(s.name(), s.opensOn());
            }
        }
        return shown;
    }

    public ScreenView view(Configuration conf, Map<String, String> requested) {
        return view(conf, requested, null);
    }

    /**
     * @param typed the form that was posted, to show again what the person typed when the save is
     *              refused; {@code null} shows the stored values. Without this, one invalid number
     *              re-rendered the screen from the stored scenario and every other value typed in
     *              the same form was lost (interface risk 6).
     */
    public ScreenView view(Configuration conf, Map<String, String> requested, Map<String, String> typed) {
        Map<String, String> selection = selection(conf, requested);
        List<ScreenView.Selector> selectorViews = new ArrayList<>();
        for (SelectorDef s : selectors) {
            selectorViews.add(new ScreenView.Selector(s.name(), EditorTexts.t(s.label()),
                    translated(s.options().apply(conf, selection)), selection.get(s.name()),
                    s.marked().apply(conf, selection), s.mark()));
        }
        List<ScreenView.Section> sections = new ArrayList<>();
        for (int p = 0; p < parts.size(); p++) {
            Part part = parts.get(p);
            List<?> items = part.items().apply(conf, selection);
            sections.add(deciding(part.layout() == ScreenView.Layout.MATRIX ? matrix(conf, p, part, items, typed)
                    : list(conf, p, part, items, typed)));
        }
        return new ScreenView(id, EditorTexts.t(title), EditorTexts.t(intro), selectorViews, sections,
                notes.stream().map(EditorTexts::t).toList());
    }

    /**
     * Aplica o formulário: grava cada campo no item correspondente e chama o Saver.
     *
     * @return erros de validação ("rótulo: mensagem"); vazio se tudo foi aplicado
     */
    public List<String> apply(Configuration conf, Map<String, String> requested, Map<String, String> form) {
        return apply(conf, requested, form, new java.util.HashSet<>());
    }

    /**
     * As {@link #apply(Configuration, Map, Map)}, and adds to {@code refused} the name of each field
     * whose value was refused, so that the page marks it (issue #72, S28).
     */
    public List<String> apply(Configuration conf, Map<String, String> requested, Map<String, String> form,
                              java.util.Set<String> refused) {
        Map<String, String> why = refusals(conf, requested, form);
        refused.addAll(why.keySet());
        return new ArrayList<>(why.values());
    }

    /**
     * As {@link #apply(Configuration, Map, Map)}, and gives why each value was refused by the name of
     * its field, in the order of the form; empty when everything was applied.
     */
    Map<String, String> refusals(Configuration conf, Map<String, String> requested, Map<String, String> form) {
        Map<String, String> selection = selection(conf, requested);
        Map<String, String> errors = new LinkedHashMap<>();
        List<List<?>> allItems = new ArrayList<>();
        for (int p = 0; p < parts.size(); p++) {
            Part part = parts.get(p);
            List<?> items = part.items().apply(conf, selection);
            for (int i = 0; i < items.size(); i++) {
                Object item = items.get(i);
                for (Field field : part.fields()) {
                    for (Field.Accessor accessor : field.accessors()) {
                        String name = name(p, i, accessor);
                        String raw = form.get(name);
                        if (raw == null && field.kind() != Field.Kind.BOOLEAN) {
                            continue; // campo não enviado: mantém o valor
                        }
                        if (field.kind() == Field.Kind.CHOICE && Field.KEEP.equals(raw)) {
                            continue; // escolha sem valor atual, não mexida: mantém o valor
                        }
                        if (field.kind() == Field.Kind.CHOICE && raw != null && raw.equals(field.missing())
                                && !isOption(field.options(), Field.format(accessor.get(item)))) {
                            // The screen shows the missing value as this option; posting it back
                            // unchanged must not write it (null became "none" on every injected
                            // current, interface risk 4).
                            continue;
                        }
                        try {
                            Field.Range range = field.range() == null ? null
                                    : field.range().forReal(field.real(accessor, item));
                            if (range != null && !range.clamped() && raw != null && !raw.isBlank()) {
                                double value = (Double) Field.convert(raw, double.class, field.kind());
                                if (!range.contains(value)) {
                                    throw new IllegalArgumentException(Messages.msg("field.outOfRange",
                                            raw.trim(), range.text()));
                                }
                            }
                            Double byDefault = field.defaultValue();
                            if (byDefault != null && raw != null && !raw.isBlank()
                                    && (Double) Field.convert(raw, double.class, field.kind()) == byDefault.doubleValue()) {
                                raw = ""; // the default, which the scenario keeps as no value (issue #140)
                            }
                            accessor.set(item, raw, field.kind());
                        } catch (IllegalArgumentException e) {
                            errors.put(name, part.labelOf(item) + " — " + EditorTexts.t(field.label())
                                    + ": " + e.getMessage());
                        }
                    }
                }
            }
            allItems.add(items);
        }
        if (errors.isEmpty()) {
            saver.save(conf, selection, allItems);
        }
        return errors;
    }

    private ScreenView.Section matrix(Configuration conf, int p, Part part, List<?> items,
                                      Map<String, String> typed) {
        boolean paired = part.fields().stream().anyMatch(Field::paired);
        List<String> headers = items.stream().map(part::labelOf).toList();
        List<ScreenView.Row> rows = new ArrayList<>();
        for (Field field : part.fields()) {
            List<ScreenView.Cell> cells = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                for (Field.Accessor accessor : field.accessors()) {
                    cells.add(cell(conf, p, i, items.get(i), part, field, accessor,
                            paired && !field.paired() ? 2 : 1, typed));
                }
            }
            rows.add(new ScreenView.Row(field.labelWithUnit(), false, cells));
        }
        return new ScreenView.Section(EditorTexts.t(part.title()), ScreenView.Layout.MATRIX, headers, paired,
                rows, List.of(), null, null);
    }

    private ScreenView.Section list(Configuration conf, int p, Part part, List<?> items,
                                    Map<String, String> typed) {
        List<String> headers = part.fields().stream().map(Field::labelWithUnit).toList();
        List<ScreenView.Row> rows = new ArrayList<>();
        List<Integer> groupRows = new ArrayList<>();
        String group = null;
        for (int i = 0; i < items.size(); i++) {
            Object item = items.get(i);
            if (part.grouping() != null) {
                String g = part.grouping().label().apply(item);
                if (!g.equals(group)) {
                    group = g;
                    groupRows.add(rows.size());
                    rows.add(new ScreenView.Row(EditorTexts.t(g), true, List.of()));
                }
            }
            List<ScreenView.Cell> cells = new ArrayList<>();
            for (Field field : part.fields()) {
                for (Field.Accessor accessor : field.accessors()) {
                    cells.add(cell(conf, p, i, item, part, field, accessor, 1, typed));
                }
            }
            rows.add(new ScreenView.Row(part.labelOf(item), false, isDivision(item), cells));
        }
        List<Integer> order = columnOrder(part, headers.size());
        String groupProperty = part.grouping() == null ? null : part.grouping().property();
        String rowHeader = null;

        // Um grupo só, e nenhum item com valor no campo que agrupa: o campo não tem o que
        // escolher (o compartimento de uma sinapse sobre um interneurônio, que tem um só). A
        // coluna sairia com "—" em todas as linhas, então ela sai inteira e o título do grupo
        // passa a ser o da primeira coluna. O campo não vai no formulário e fica como está.
        int grouping = groupRows.size() != 1 ? -1 : columnOf(part, groupProperty);
        if (grouping >= 0 && semValorEmTodas(rows, groupProperty)) {
            rowHeader = rows.get(groupRows.get(0)).label();
            rows.remove(groupRows.get(0).intValue());
            order = new ArrayList<>(order);
            order.remove(Integer.valueOf(grouping));
            groupProperty = null;
        } else if (groupRows.size() > 1 && part.grouping().numbered()) {
            // Os grupos são numerados na ordem em que aparecem; com um grupo só o número não
            // diria nada.
            for (int n = 0; n < groupRows.size(); n++) {
                ScreenView.Row r = rows.get(groupRows.get(n));
                rows.set(groupRows.get(n),
                        new ScreenView.Row(EditorTexts.t("Group") + " " + (n + 1) + ": " + r.label(), true,
                                r.cells()));
            }
        }
        return new ScreenView.Section(EditorTexts.t(part.title()), ScreenView.Layout.LIST, headers, false, rows,
                order, groupProperty, EditorTexts.t(rowHeader));
    }

    /** As opções de um seletor, com os rótulos no idioma da requisição. */
    private static List<Field.Option> translated(List<Field.Option> options) {
        return options.stream().map(Field.Option::translated).toList();
    }

    /** O índice da coluna de uma propriedade numa lista, ou -1. */
    private static int columnOf(Part part, String property) {
        if (property == null || part.fields().stream().anyMatch(Field::paired)) {
            return -1;
        }
        for (int i = 0; i < part.fields().size(); i++) {
            List<Field.Accessor> accessors = part.fields().get(i).accessors();
            if (accessors.size() == 1 && accessors.get(0).name().equals(property)) {
                return i;
            }
        }
        return -1;
    }

    /** Nenhuma linha tem valor guardado nesta propriedade (a escolha mostra "—"). */
    private static boolean semValorEmTodas(List<ScreenView.Row> rows, String property) {
        return rows.stream().filter(r -> !r.header())
                .flatMap(r -> r.cells().stream())
                .filter(c -> c.name().endsWith("." + property))
                .allMatch(c -> Field.KEEP.equals(c.selected()));
    }

    /**
     * The order of the columns on the screen: the fields of {@link Part#firstColumns()} in front, in
     * that order, the others after them in the order they were declared. In a list each field is
     * one column (none has paired parameters, which belong to MATRIX), so the index serves the
     * head and the cell alike.
     */
    private static List<Integer> columnOrder(Part part, int columns) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < columns; i++) {
            order.add(i);
        }
        if (part.firstColumns() == null || part.fields().size() != columns
                || part.fields().stream().anyMatch(Field::paired)) {
            return order;
        }
        List<Integer> front = new ArrayList<>();
        for (String label : part.firstColumns()) {
            int first = -1;
            for (int i = 0; i < part.fields().size(); i++) {
                if (part.fields().get(i).label().equals(label)) {
                    first = i;
                }
            }
            if (first < 0) {
                throw new IllegalStateException("unknown column to show first: " + label);
            }
            front.add(first);
        }
        order.removeAll(front);
        order.addAll(0, front);
        return order;
    }

    private ScreenView.Cell cell(Configuration conf, int p, int i, Object item, Part part, Field field,
                                        Field.Accessor accessor, int span, Map<String, String> typed) {
        String name = name(p, i, accessor);
        // a field of real numbers shows a whole value with a decimal place, "0.0", and so do its limits
        boolean real = field.real(accessor, item);
        // a number with no value in the scenario shows the value the engine uses then (issue #140)
        Object stored = accessor.get(item);
        Object shown = stored == null && field.defaultValue() != null ? field.defaultValue() : stored;
        String value = real ? Field.formatReal(shown) : Field.format(shown);
        if (typed != null) {
            if (field.kind() == Field.Kind.BOOLEAN) {
                value = Boolean.toString(typed.containsKey(name));
            } else if (typed.get(name) != null && !Field.KEEP.equals(typed.get(name))) {
                value = typed.get(name);
            }
        }
        List<Field.Option> options = field.options();
        if (item instanceof Field.ItemOptions its) {
            options = options.stream().map(o -> its.option(accessor.name(), o)).toList();
        }
        String selected = value;
        if (field.kind() == Field.Kind.CHOICE && !isOption(options, value)) {
            // Nenhuma opção é o valor guardado. Se a ausência significa uma delas, o combo mostra
            // essa; se não significa nada (o compartimento de uma sinapse sobre um interneurônio),
            // mostra "—", em vez de fingir que o valor é a primeira opção e gravá-la ao salvar.
            selected = isOption(options, field.missing()) ? field.missing() : Field.KEEP;
            if (Field.KEEP.equals(selected)) {
                options = new ArrayList<>(options);
                options.add(0, new Field.Option(Field.KEEP, Field.KEEP_LABEL));
            }
        }
        String suffix = field.paired()
                ? " (" + br.remoto.web.i18n.Messages.msg(accessor == field.accessors().get(0)
                        ? "editor.matrix.from" : "editor.matrix.to") + ")" : "";
        String label = part.labelOf(item) + " — " + field.labelWithUnit() + suffix;
        return new ScreenView.Cell(name, value, selected, field.kind(), translated(options), span, label,
                field.range() == null ? null : field.range().forReal(real), idle(conf, item, field), false,
                live(conf, p, i, item, field), field.radios(), ParameterEquations.id(id, item, accessor.name()));
    }

    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder().build();

    /**
     * The conditions of {@link #idle} for the page to evaluate them again as a choice changes on the
     * screen (editor.js), as JSON: a list with one object per condition. A condition on choices has
     * {@code a}, its alternatives, each with the property of the choice ({@code k}), the row the
     * choice is of when each item makes its own ({@code row}, the name prefix of its field), the
     * values that make the field count ({@code v}) with their names ({@code w}), the name of the
     * choice ({@code l}) and, for a choice the page does not show, the saved value ({@code s}) and
     * its name ({@code sl}); and {@code r}, the reason, when there is one. A row the engine reads
     * under no choice has only {@code n}, its note. {@code null} when the field has no condition.
     */
    static String live(Configuration conf, int p, int i, Object item, Field field) {
        if (field.needs().isEmpty()) {
            return null;
        }
        List<Map<String, Object>> needs = new ArrayList<>();
        for (Field.Need need : field.needs()) {
            Map<String, Object> n = new java.util.LinkedHashMap<>();
            if (need.never() != null) {
                if (need.never().test(item)) {
                    n.put("n", Messages.msg("editor.idle.never", Messages.msg(need.reason())));
                    needs.add(n);
                }
                continue;
            }
            List<Map<String, Object>> alternatives = new ArrayList<>();
            for (Field.Among among : need.alternatives()) {
                ModelChoice choice = among.choice();
                Map<String, Object> a = new java.util.LinkedHashMap<>();
                a.put("k", choice.field().accessors().get(0).name());
                if (choice.ofItem()) {
                    a.put("row", "p" + p + ".i" + i + ".");
                }
                a.put("v", among.values());
                a.put("w", among.values().stream().map(choice::label).toList());
                a.put("l", choice.label());
                String current = choice.current(conf, item);
                a.put("s", current);
                a.put("sl", current == null ? null : choice.label(current));
                // a choice that does not concern this item says nothing, whatever the combo shows
                a.put("any", !choice.appliesTo().test(item));
                alternatives.add(a);
            }
            n.put("a", alternatives);
            if (need.reason() != null) {
                n.put("r", Messages.msg(need.reason()));
            }
            needs.add(n);
        }
        return needs.isEmpty() ? null : JSON.writeValueAsString(needs);
    }

    /**
     * The messages of the notes of {@link #idle} with their slots still open ({0}, {1}), for the page
     * to write the notes again when a choice changes (editor.js), as JSON.
     */
    public static String idleMessages() {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put("idle", Messages.msg("editor.idle", "{0}", "{1}"));
        m.put("and", Messages.msg("editor.idle.and"));
        m.put("or", Messages.msg("editor.idle.or"));
        m.put("because", Messages.msg("editor.idle.because", "{0}", "{1}"));
        m.put("block", Messages.msg("editor.idle.block", "{0}"));
        m.put("fields", Messages.msg("editor.idle.fields", "{0}"));
        m.put("marked", Messages.msg("editor.idle.marked", "{0}", "{1}"));
        return JSON.writeValueAsString(m);
    }

    /** The section, with the model choices that fields of this screen depend on marked as such. */
    private ScreenView.Section deciding(ScreenView.Section section) {
        java.util.Set<String> choices = new java.util.HashSet<>();
        for (Part part : parts) {
            for (Field field : part.fields()) {
                field.needs().forEach(n -> n.alternatives()
                        .forEach(a -> choices.add(a.choice().field().accessors().get(0).name())));
            }
        }
        if (choices.isEmpty()) {
            return section;
        }
        List<ScreenView.Row> rows = new ArrayList<>();
        for (ScreenView.Row row : section.rows()) {
            List<ScreenView.Cell> cells = new ArrayList<>();
            for (ScreenView.Cell c : row.cells()) {
                boolean decides = c.kind() == Field.Kind.CHOICE
                        && choices.contains(c.name().substring(c.name().lastIndexOf('.') + 1));
                cells.add(decides ? c.deciding() : c);
            }
            rows.add(new ScreenView.Row(row.label(), row.header(), row.endsGroup(), cells));
        }
        return new ScreenView.Section(section.title(), section.layout(), section.headers(), section.paired(), rows,
                section.order(), section.groupProperty(), section.rowHeader());
    }

    /**
     * Why the engine does not read a field in this scenario, or {@code null} when it counts: for each
     * condition that fails, the models chosen that leave the field without effect and the ones that
     * would make it count. It follows the stored scenario, not what is being typed: the mark changes
     * when the choice is saved. A choice with no value the screen knows says nothing, and the field
     * is shown as any other. A field that no choice makes count ({@link Field#neverReadFor}) is
     * dimmed on its rows whatever the scenario chooses.
     */
    private static String idle(Configuration conf, Object item, Field field) {
        List<String> notes = new ArrayList<>();
        for (Field.Need need : field.needs()) {
            if (need.never() != null) {
                if (need.never().test(item)) {
                    notes.add(Messages.msg("editor.idle.never", Messages.msg(need.reason())));
                }
                continue;
            }
            List<String> chosen = new ArrayList<>();
            List<String> wanted = new ArrayList<>();
            boolean holds = false;
            for (Field.Among among : need.alternatives()) {
                String current = among.choice().current(conf, item);
                holds |= current == null || among.values().contains(current);
                String of = " (" + among.choice().label() + ")";
                chosen.add(quoted(among.choice().label(current)) + of);
                wanted.add(String.join(" " + Messages.msg("editor.idle.or") + " ",
                        among.values().stream().map(v -> quoted(among.choice().label(v))).toList())
                        + (need.alternatives().size() > 1 ? of : ""));
            }
            if (!holds) {
                String note = Messages.msg("editor.idle",
                        String.join(" " + Messages.msg("editor.idle.and") + " ", chosen),
                        String.join(" " + Messages.msg("editor.idle.or") + " ", wanted));
                notes.add(need.reason() == null ? note
                        : Messages.msg("editor.idle.because", note, Messages.msg(need.reason())));
            }
        }
        return notes.isEmpty() ? null : String.join("; ", notes);
    }

    private static String quoted(String text) {
        return "“" + text + "”";
    }

    private static boolean isOption(List<Field.Option> options, String value) {
        return value != null && options.stream().anyMatch(o -> o.value().equals(value));
    }

    /** The name in the form of the field {@code property} of the first item that passes {@code which}; null without such an item. */
    String fieldName(Configuration conf, Map<String, String> requested, java.util.function.Predicate<Object> which,
                     String property) {
        Map<String, String> selection = selection(conf, requested);
        for (int p = 0; p < parts.size(); p++) {
            List<?> items = parts.get(p).items().apply(conf, selection);
            for (int i = 0; i < items.size(); i++) {
                if (which.test(items.get(i))) {
                    for (Field field : parts.get(p).fields()) {
                        for (Field.Accessor accessor : field.accessors()) {
                            if (property.equals(accessor.name())) {
                                return name(p, i, accessor);
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    static String name(int part, int item, Field.Accessor accessor) {
        return "p" + part + ".i" + item + "." + accessor.name();
    }

    /**
     * Last row of a group of the constants of {@code MISCELLANEOUS} ({@code MiscellaneousVO} with
     * {@code division = true}).
     *
     * <p>The column {@code DIVISION} of {@code MISCELLANEOUS} marks <b>where the group ends</b>, so
     * that the screen draws a line after the row. ReMoto 4 used to read it as "this row is a title"
     * and replaced the whole row with a heading without a field, which hid eight parameters in every
     * public scenario — among them the refractory period of the Renshaw cell, the MN→RC decay factor
     * and the coefficient of variation of the axon velocity, none of which could be edited in another
     * screen then. And the text in bold was the description of the parameter itself, which appeared
     * above the next group as if it were its title.
     */
    private static boolean isDivision(Object item) {
        return item instanceof br.remoto.core.simulation.setup.MiscellaneousVO m && m.isDivision();
    }
}
