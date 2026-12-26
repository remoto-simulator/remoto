package br.remoto.web.editor;

import br.remoto.core.engine.legacy.LegacyConfig;
import br.remoto.core.scenario.Scenario;
import br.remoto.storage.JsonCodec;
import br.remoto.web.i18n.Messages;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Everything a scenario is made of, to be read and compared (issue #225): the table of the page of the
 * scenarios in the guide. Nothing here is written by hand: the values come through the screens of the
 * editor, so they have its names, units and translations, and its rule for a field that the engine
 * does not read with the choices of the scenario.
 *
 * <p>Two scenarios are compared by the {@code key} of each parameter. It has no translated text but the
 * name of the item, so it is the same for two scenarios read in the same language.
 *
 * @param summary the parameters that the articles print, in one table ({@link ParameterSummary})
 * @param screens every parameter, by screen of the editor, in the order of its menu
 */
public record ScenarioParameters(String id, String name, long seed, List<Topic> summary, List<Screen> screens) {

    /** A part of the summary: the simulation, the motoneurons, the muscle... */
    public record Topic(String key, String title, List<Line> lines) {
    }

    /**
     * A line of the summary.
     *
     * @param symbol as in the articles, with what is subscript after an underscore ("g_Na"); may be empty
     * @param value  the value, or the range from the smallest motor unit to the largest; empty when the
     *               parameter does not count in this scenario
     */
    public record Line(String key, String symbol, String name, String unit, String value) {
    }

    /** A screen of the editor. */
    public record Screen(String id, String group, String title, List<Block> blocks) {
    }

    /**
     * A block of a screen, for one choice of its selectors.
     *
     * @param place what the selectors of the screen choose ("SOL", or "SOL" and "S"); empty when the
     *              block is of the whole scenario
     * @param off   the scenario has no cells, or no current, in this place
     */
    public record Block(String key, String title, List<String> place, boolean off, List<Parameter> parameters) {
    }

    /**
     * One parameter.
     *
     * @param item  what it is of, in a list (a synapse, a nerve, a tract); empty in the others
     * @param value the value with a decimal point; one for each type of unit when they differ
     *              ("S 44 – 51, FR 51 – 52, FF 52 – 53")
     * @param idle  why the engine does not read it in this scenario, or {@code null} when it counts
     * @param idleIn the types of unit that {@code idle} is of ("Ia"), when it is not of all in the row
     */
    public record Parameter(String key, String item, String name, String unit, String value, String idle,
                            String idleIn) {
    }

    /** "Soma threshold [mV]": the unit is what is between the brackets at the end. */
    private static final Pattern UNIT = Pattern.compile("(.*\\S)\\s*\\[([^\\[\\]]+)]");
    private static final String ALL = "all";
    private static final String RANGE = " – ";

    /** The parameters of a scenario, in the language of the request. */
    public static ScenarioParameters of(Scenario scenario, JsonCodec json) {
        LegacyConfig config = json.fromBytes(json.toBytes(scenario.legacy()), LegacyConfig.class);
        LegacyEditor editor = LegacyEditor.open(config, scenario.durationMs(), scenario.stepMs());
        List<Screen> screens = new ArrayList<>();
        for (LegacyScreens.MenuGroup group : LegacyScreens.menu()) {
            for (LegacyScreens.MenuItem item : group.items()) {
                List<Block> blocks = new ArrayList<>();
                read(editor, item.id(), 0, new LinkedHashMap<>(), blocks);
                editor.onlyInTheFile(item.id()).ifPresent(view -> {
                    for (int p = 0; p < view.sections().size(); p++) {
                        blocks.add(new Block(item.id() + "/file/p" + p, view.sections().get(p).title(), List.of(),
                                false, parameters(view.sections().get(p))));
                    }
                });
                if (item.id().equals("start")) {
                    // the page of the scenario has the seed, beside its name, and not a screen
                    blocks.add(new Block("start/seed", null, List.of(), false, List.of(new Parameter("seed", "",
                            Messages.msg("parameters.seed"), "", Long.toString(scenario.seed()), null, null))));
                }
                screens.add(new Screen(item.id(), group.title(), item.title(), blocks));
            }
        }
        return new ScenarioParameters(scenario.id(), scenario.name(), scenario.seed(),
                new ParameterSummary(editor, scenario).topics(), screens);
    }

    /** The blocks of a screen for each choice of its selectors, from the {@code depth}-th on. */
    private static void read(LegacyEditor editor, String screen, int depth, Map<String, String> chosen,
                             List<Block> blocks) {
        ScreenView view = editor.view(screen, chosen);
        if (depth < view.selectors().size()) {
            ScreenView.Selector selector = view.selectors().get(depth);
            // "active" and "all" are two readings of the same list: only the whole one is read
            boolean whole = selector.options().stream().anyMatch(o -> o.value().equals(ALL));
            for (Field.Option option : selector.options()) {
                if (!whole || option.value().equals(ALL)) {
                    Map<String, String> next = new LinkedHashMap<>(chosen);
                    next.put(selector.name(), option.value());
                    read(editor, screen, depth + 1, next, blocks);
                }
            }
            return;
        }
        List<String> place = new ArrayList<>();
        boolean off = false;
        boolean first = true;
        for (ScreenView.Selector selector : view.selectors()) {
            if (selector.selected().equals(ALL)) {
                continue;
            }
            place.add(selector.options().stream().filter(o -> o.value().equals(selector.selected()))
                    .map(Field.Option::label).findFirst().orElse(selector.selected()));
            off |= selector.mark() != null && !selector.marked().contains(selector.selected());
            first &= selector.options().get(0).value().equals(selector.selected());
        }
        for (int p = 0; p < view.sections().size(); p++) {
            boolean shared = LegacyScreens.find(screen).orElseThrow().shared(p);
            List<Parameter> parameters = parameters(view.sections().get(p));
            // a block that says "all pools" is on the screen of every pool, and here once
            if (parameters.isEmpty() || shared && !first) {
                continue;
            }
            blocks.add(new Block(screen + "/" + (shared ? "" : String.join("/", chosen.values())) + "/p" + p,
                    view.sections().get(p).title(), shared ? List.of() : place, off && !shared, parameters));
        }
    }

    private static List<Parameter> parameters(ScreenView.Section section) {
        List<Parameter> parameters = new ArrayList<>();
        String group = "";
        for (ScreenView.Row row : section.rows()) {
            if (row.header()) {
                group = row.label();
            } else if (section.layout() == ScreenView.Layout.MATRIX) {
                String key = accessor(row.cells().get(0));
                parameters.add(parameter(key, "", row.label(), values(section.headers(), row.cells()),
                        idle(row.cells()), idleIn(section.headers(), row.cells())));
            } else {
                // the pools of the list of cells are only in the titles of its groups. In the other
                // lists the group is a value of the item (the compartment of a synapse), already there
                String item = group.isEmpty() || section.groupProperty() != null ? row.label()
                        : group + ": " + row.label();
                // in the order of the screen, which leaves out a column with nothing to choose
                for (int c : section.order()) {
                    ScreenView.Cell cell = row.cells().get(c);
                    // a list with the single column "Value" has the name of the parameter in the row
                    boolean named = row.cells().size() == 1 && accessor(cell).equals("value");
                    parameters.add(parameter(item + "/" + accessor(cell), named ? "" : item,
                            named ? row.label() : section.headers().get(c), text(cell), cell.idle(), null));
                }
            }
        }
        return parameters;
    }

    private static Parameter parameter(String key, String item, String label, String value, String idle,
                                       String idleIn) {
        // the asterisk of the old site called a note at the foot of the screen, which is not here
        String name = label.replaceFirst("^\\* ", "").replace("* [", " [");
        Matcher unit = UNIT.matcher(name);
        return unit.matches() ? new Parameter(key, item, unit.group(1), unit.group(2), value, idle, idleIn)
                : new Parameter(key, item, name, "", value, idle, idleIn);
    }

    /** Why a row does not count, by its first cell that does not. */
    private static String idle(List<ScreenView.Cell> cells) {
        return cells.stream().map(ScreenView.Cell::idle).filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    /** The types of a row that do not count, when the others do: only the Ia fibers may have the Gaussian. */
    private static String idleIn(List<String> types, List<ScreenView.Cell> cells) {
        int each = cells.size() / types.size();
        List<String> idle = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            if (cells.get(i * each).idle() != null) {
                idle.add(types.get(i));
            }
        }
        return idle.isEmpty() || idle.size() == types.size() ? null : String.join(", ", idle);
    }

    /** The values of a row, one for each type of unit, or one alone when they are the same. */
    private static String values(List<String> types, List<ScreenView.Cell> cells) {
        int each = cells.size() / types.size();
        List<String> values = new ArrayList<>();
        for (int i = 0; i < types.size(); i++) {
            String from = text(cells.get(i * each));
            String to = text(cells.get(i * each + each - 1));
            values.add(from.equals(to) ? from : from + RANGE + to);
        }
        return byName(types, values, ", ");
    }

    /** "S 1, FR 2" for values that differ, and the value alone when they are the same. */
    static String byName(List<String> names, List<String> values, String separator) {
        if (values.stream().distinct().count() <= 1) {
            return values.isEmpty() ? "" : values.get(0);
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            parts.add(names.get(i) + " " + (values.get(i).isEmpty() ? "—" : values.get(i)));
        }
        return String.join(separator, parts);
    }

    /** The property a cell edits: "threshold" for {@code p1.i0.threshold1}. */
    static String accessor(ScreenView.Cell cell) {
        return cell.name().substring(cell.name().lastIndexOf('.') + 1);
    }

    /** A value as a person reads it: the name of the option, yes or no, or the number without ".0". */
    static String text(ScreenView.Cell cell) {
        return switch (cell.kind()) {
            case BOOLEAN -> Messages.msg(cell.checked() ? "js.r.yes" : "js.r.no");
            case CHOICE -> cell.options().stream().filter(o -> o.value().equals(cell.selected()))
                    .map(Field.Option::label).findFirst().orElse(cell.selected());
            default -> number(cell.value());
        };
    }

    static String number(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        try {
            BigDecimal plain = new BigDecimal(value.trim());
            return plain.signum() == 0 ? "0" : plain.stripTrailingZeros().toPlainString();
        } catch (NumberFormatException e) {
            return value;
        }
    }
}
